#!/usr/bin/env python3
"""The `approved-head` check of a merge queue entry: the head being merged must carry an approval that names it (#1508).

    approved_head.py --repo owner/name --ref refs/heads/gh-readonly-queue/main/pr-<n>-<sha>      # exit 0 approved, 1 not

Why. Main has a merge queue, and since 2026-12-23 the repository allows auto-merge: the last approver turns it on at the
approved commit and GitHub queues the pull request when its checks pass. GitHub checks the expected head only at that
moment. A push made afterwards by anyone with write access leaves auto-merge on, so the new, unreviewed head would
queue itself and merge. Reviews here are comments (`Agent-Role: reviewer | Verdict: APPROVE (at <sha>)`), because the
reviewing agents share the authors' account, so GitHub's own "dismiss stale approvals" cannot help. This check closes
the gap inside the queue run: it reads the pull request's current head and its verdicts, and fails unless an approval
names that head.

The rule (decide):
  1. `gate:rommel` on the pull request: never approved here (it waits for the owner).
  2. Only verdicts by people with write access count (author association OWNER, MEMBER or COLLABORATOR): on a public
     repository anyone can write a verdict line in a comment.
  3. Of each role, only the newest verdict counts. A role whose newest verdict is REQUEST_CHANGES blocks.
  4. A verdict covers the head when it names a commit id (7 to 40 hex characters, after "at " or "Head:") that is a
     prefix of the head. A verdict that names no commit covers nothing.
  5. Needed: `uber-tl` on a `gate:tl` pull request; `reviewer` and `uber-tl` on `project:mebn-learning`; otherwise
     `reviewer` or `uber-tl`. A GitHub review in state APPROVED on exactly this head, by someone with write access,
     counts as a `reviewer` approval (a person reviewing from another account).

It fails closed: an unreadable pull request, an unknown ref or an API error is "not approved", and the entry drops out
of the queue and stays open. Queue it again once the cause is fixed.

decide() and pr_of_ref() are pure, so the rule is tested without GitHub (test_approved_head.py).
"""
import argparse
import json
import re
import subprocess
import sys
import time

TRUSTED = {"OWNER", "MEMBER", "COLLABORATOR"}
VERDICT = re.compile(r"Agent-Role:\s*([\w-]+)\s*\|\s*Verdict:\s*([A-Z_-]+)")
NAMED = re.compile(r"(?:\bat\s+|Head:\s*)`?([0-9a-f]{7,40})\b")
QUEUE_REF = re.compile(r"^refs/heads/gh-readonly-queue/.+/pr-(\d+)-[0-9a-f]{40}$")
APPROVERS = ("reviewer", "uber-tl")


def pr_of_ref(ref):
    """The pull request number of a merge queue entry's ref, or None when the ref is not one."""
    m = QUEUE_REF.match(ref or "")
    return int(m.group(1)) if m else None


def covers(body, head):
    """Whether the text names a commit id that is a prefix of `head`."""
    return any(head.startswith(sha) for sha in NAMED.findall(body or ""))


def decide(head, labels, comments, reviews):
    """(approved, reason). `comments`: issue comments {body, created_at, author_association}; `reviews`: pull request
    reviews {body, submitted_at, author_association, state, commit_id}; `labels`: label names; `head`: the full head id."""
    if not re.fullmatch(r"[0-9a-f]{40}", head or ""):
        return False, f"the pull request's head {head!r} is not a full commit id"
    if "gate:rommel" in labels:
        return False, "the pull request is labelled gate:rommel: it waits for the owner"
    newest = {}                                   # role -> (time, verdict, covers this head)
    def note(role, when, verdict, ok):
        if when and (role not in newest or when >= newest[role][0]):
            newest[role] = (when, verdict, ok)
    for c in comments or []:
        m = VERDICT.search(c.get("body") or "")
        if m and c.get("author_association") in TRUSTED:
            note(m.group(1), c.get("created_at"), m.group(2), covers(c.get("body"), head))
    for r in reviews or []:
        if r.get("author_association") not in TRUSTED:
            continue
        m = VERDICT.search(r.get("body") or "")
        if m:                                     # a verdict posted as the body of a review
            note(m.group(1), r.get("submitted_at"), m.group(2), covers(r.get("body"), head))
        elif r.get("state") == "APPROVED":        # a person's GitHub approval: it is on the commit GitHub recorded
            note("reviewer", r.get("submitted_at"), "APPROVE", r.get("commit_id") == head)
        elif r.get("state") == "CHANGES_REQUESTED":
            note("reviewer", r.get("submitted_at"), "REQUEST_CHANGES", False)
    blocking = sorted(role for role, (_, v, _) in newest.items() if role in APPROVERS and v.startswith("REQUEST"))
    if blocking:
        return False, f"the newest verdict of {' and '.join(blocking)} is REQUEST_CHANGES"
    approved = {role for role, (_, v, ok) in newest.items() if role in APPROVERS and v == "APPROVE" and ok}
    if "project:mebn-learning" in labels:
        need, how = set(APPROVERS), "reviewer and uber-tl (project:mebn-learning)"
    elif "gate:tl" in labels:
        need, how = {"uber-tl"}, "uber-tl (gate:tl)"
    else:
        need, how = None, "reviewer or uber-tl"
    if (approved >= need) if need else bool(approved):
        return True, f"head {head[:12]} is approved by {' and '.join(sorted(approved))}"
    stale = sorted(role for role, (_, v, ok) in newest.items() if role in APPROVERS and v == "APPROVE" and not ok)
    hint = f"; the APPROVE of {' and '.join(stale)} names another commit (pushed after the approval?)" if stale else ""
    return False, f"head {head[:12]} has no APPROVE that names it from {how}{hint}"


def gh_lines(path, jq, tries=3):
    """The JSON lines `gh api --paginate <path> --jq <jq>` prints, parsed; raises after `tries` failures."""
    err = ""
    for attempt in range(tries):
        r = subprocess.run(["gh", "api", "--paginate", path, "--jq", jq], capture_output=True, text=True)
        if r.returncode == 0:
            return [json.loads(line) for line in r.stdout.splitlines() if line.strip()]
        err = r.stderr.strip()
        time.sleep(5 * (attempt + 1))
    raise RuntimeError(f"gh api {path}: {err}")


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--repo", required=True)
    ap.add_argument("--ref", required=True, help="the merge queue entry's ref (github.ref)")
    a = ap.parse_args(argv)
    n = pr_of_ref(a.ref)
    if n is None:
        print(f"approved-head: FAIL: {a.ref!r} is not a merge queue entry's ref")
        return 1
    try:
        pr = gh_lines(f"repos/{a.repo}/pulls/{n}", "{head: .head.sha, labels: [.labels[].name]}")[0]
        comments = gh_lines(f"repos/{a.repo}/issues/{n}/comments?per_page=100", ".[] | {body, created_at, author_association}")
        reviews = gh_lines(f"repos/{a.repo}/pulls/{n}/reviews?per_page=100",
                           ".[] | {body, submitted_at, author_association, state, commit_id}")
    except (RuntimeError, IndexError, ValueError) as e:
        print(f"approved-head: FAIL: cannot read pull request {n} ({e}); not approved")
        return 1
    ok, reason = decide(pr["head"], pr["labels"], comments, reviews)
    print(f"approved-head: {'ok' if ok else 'FAIL'}: pull request {n}: {reason}")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
