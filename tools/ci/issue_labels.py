#!/usr/bin/env python3
"""Keep issue labels honest when an issue closes or a PR leaves draft (run by .github/workflows/issue-labels.yml).

Why: closed issues kept `status:claimed`, `status:in-review`, `agent-ready` and `gate:*`, so the board showed finished work
as claimed or ready (146 such issues on 2026-12-14), and `status:in-review` was set before a PR was ready for review.

Rules, one action per event:
  * issue closed        -> remove every `status:*`, `agent-ready` and `gate:*` label from it, except `gate:rommel`.
  * PR opened (not a draft), reopened or marked ready for review -> add `status:in-review` to each OPEN issue the PR
    closes (Fixes/Closes/Resolves #n, or owner/repo#n of this repository, in its title or body). A PR from a fork is ignored.
    The same edit removes `status:claimed`: an issue is in one status column at a time, and the consistency check
    listed 11 issues as claimed and in review at once (the Chief of Staff, 2026-12-22).
  * PR converted to draft, or closed without merging -> each OPEN issue it closes that is `status:in-review` and has no other open, ready PR
    that closes it goes back to `status:claimed` (the work is still someone's, but no longer in review). A merged PR needs nothing: its issue closes.

The script only calls the GitHub API with the event's numbers and label names; it never runs code from a PR (the workflow
uses pull_request_target and does not check the PR out). Text from the event is data: it is parsed with a regular
expression and the numbers are used, nothing else.

    python3 tools/ci/issue_labels.py            # reads GITHUB_EVENT_NAME, GITHUB_EVENT_PATH, GITHUB_REPOSITORY
    python3 tools/ci/issue_labels.py --dry-run  # prints the actions instead of running them
"""
import json
import os
import re
import subprocess
import sys

CLOSES = re.compile(r"\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s*:?\s+((?:[\w.-]+/[\w.-]+)?)#(\d+)", re.I)
KEEP = "gate:rommel"      # Rommel's own gate: no tool strips it, the Chief of Staff lifts it once his answer is posted
IN_REVIEW = "status:in-review"
CLAIMED = "status:claimed"


def stale(labels):
    """Labels a closed issue must not keep."""
    return sorted(l for l in labels if (l.startswith(("status:", "gate:")) and l != KEEP) or l == "agent-ready")


def closes(text, repo=""):
    """Issue numbers a PR title or body closes, in order, once each. Only a bare #n or `repo`'s own owner/repo#n counts:
    a link to another repository's issue must not label an issue here."""
    out = []
    for owner_repo, n in CLOSES.findall(text or ""):
        if owner_repo and owner_repo.lower() != repo.lower():
            continue
        if int(n) not in out:
            out.append(int(n))
    return out


def plan(event_name, ev, repo=""):
    """The actions for one event: [("remove", issue, [labels]) | ("add", issue, [labels])]."""
    action = ev.get("action")
    if event_name == "issues" and action == "closed":
        i = ev["issue"]
        drop = stale([l["name"] for l in i.get("labels", [])])
        return [("remove", i["number"], drop)] if drop else []
    if event_name in ("pull_request", "pull_request_target") and action in ("opened", "reopened", "ready_for_review"):
        pr = ev["pull_request"]
        head_repo = ((pr.get("head") or {}).get("repo") or {}).get("full_name", "")
        if pr.get("draft") or head_repo.lower() != repo.lower():       # a fork's PR text is not ours to act on
            return []
        return [("add", n, [IN_REVIEW]) for n in closes(pr.get("title", "") + "\n" + (pr.get("body") or ""), repo)]
    if event_name in ("pull_request", "pull_request_target") and (action == "converted_to_draft" or (action == "closed" and not (ev.get("pull_request") or {}).get("merged"))):
        pr = ev["pull_request"]
        head_repo = ((pr.get("head") or {}).get("repo") or {}).get("full_name", "")
        if head_repo.lower() != repo.lower():
            return []
        return [("restore", n, [pr.get("number")]) for n in closes(pr.get("title", "") + "\n" + (pr.get("body") or ""), repo)]
    return []


def other_ready_prs(n, repo, skip):
    """Numbers of open, non-draft PRs other than `skip` whose title or body closes issue `n`."""
    p = subprocess.run(["gh", "pr", "list", "-R", repo, "--state", "open", "--limit", "200", "--json", "number,isDraft,title,body"], capture_output=True, text=True)
    try:
        prs = json.loads(p.stdout)
    except ValueError:
        return [-1]                    # cannot tell: treat as "another PR exists" so nothing is changed
    return [q["number"] for q in prs if q["number"] != skip and not q.get("isDraft") and n in closes(q.get("title", "") + "\n" + (q.get("body") or ""), repo)]


def run(actions, repo, dry=False):
    for kind, n, labels in actions:
        if kind == "restore":                           # labels = [the PR number that left review]
            p = subprocess.run(["gh", "issue", "view", str(n), "-R", repo, "--json", "state,labels"], capture_output=True, text=True)
            try:
                cur = json.loads(p.stdout)
            except ValueError:
                continue
            if cur.get("state") != "OPEN" or IN_REVIEW not in [l["name"] for l in cur.get("labels", [])] or other_ready_prs(n, repo, labels[0]):
                continue
            cmd = ["gh", "issue", "edit", str(n), "-R", repo, "--remove-label", IN_REVIEW, "--add-label", CLAIMED]
            print(("DRY " if dry else "") + " ".join(cmd))
            if not dry:
                subprocess.run(cmd, check=False)
            continue
        flag = "--remove-label" if kind == "remove" else "--add-label"
        if kind == "add":                               # only an open issue, and only if the label is not there yet
            p = subprocess.run(["gh", "issue", "view", str(n), "-R", repo, "--json", "state,labels"], capture_output=True, text=True)
            try:
                cur = json.loads(p.stdout)
            except ValueError:
                continue
            if cur.get("state") != "OPEN" or any(l["name"] in labels for l in cur.get("labels", [])):
                continue
        cmd = ["gh", "issue", "edit", str(n), "-R", repo] + [x for l in labels for x in (flag, l)]
        if kind == "add" and IN_REVIEW in labels:
            cmd += ["--remove-label", CLAIMED]          # one status at a time: a claimed issue whose PR is ready is in review, not both
        print(("DRY " if dry else "") + " ".join(cmd))
        if not dry:
            subprocess.run(cmd, check=False)


def main(argv):
    ev = json.load(open(os.environ["GITHUB_EVENT_PATH"]))
    repo = os.environ["GITHUB_REPOSITORY"]
    run(plan(os.environ["GITHUB_EVENT_NAME"], ev, repo), repo, dry="--dry-run" in argv)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
