#!/usr/bin/env python3
"""The `approved-head` check of a merge queue entry: the head being merged must carry an approval that names it (#1508).

    approved_head.py --repo owner/name --ref refs/heads/gh-readonly-queue/main/pr-<n>-<sha>      # exit 0 approved, 1 not
    approved_head.py --repo owner/name --pr <n> --report-only                                    # prints the same line, exit 0

`--report-only` is what a pull request's own run uses: it reads the same data with the same token as the queue run will
and prints what the queue would decide now, plus the author's access, so a token that cannot read something shows up
on the pull request, before the queue. It never fails the pull request: a new pull request has no approval yet.

Why. Main has a merge queue, and since 2026-12-23 the repository allows auto-merge: the last approver turns it on at the
approved commit and GitHub queues the pull request when its checks pass. GitHub checks the expected head only at that
moment. A push made afterwards by anyone with write access leaves auto-merge on, so the new, unreviewed head would
queue itself and merge. Reviews here are comments (`Agent-Role: reviewer | Verdict: APPROVE (at <sha>)`), because the
reviewing agents share the authors' account, so GitHub's own "dismiss stale approvals" cannot help. This check closes
the gap inside the queue run: it reads the pull request's current head and its verdicts, and fails unless an approval
names that head.

The rule (decide):
  1. `gate:rommel` on the pull request: never approved here (it waits for the owner).
  2. Only verdicts by people with write access count: on a public repository anyone can write a verdict line in a
     comment. Write access is read per author from the repository's collaborator permission (admin, maintain or
     write), not from the comment's `author_association`: GitHub shows a member whose organisation membership is
     private as CONTRIBUTOR to any viewer who is not a member, and the workflow's token is such a viewer. The first
     five real queue entries failed on exactly that (2026-12-23), while the same pull requests passed when read with
     a member's token.
  3. Of each role, only the newest verdict counts. A role whose newest verdict is REQUEST_CHANGES (or CHANGES) blocks.
  4. A verdict covers the head when it names a commit id (7 to 40 hex characters, after "at " or "Head:") that is a
     prefix of the head. A verdict that names no commit covers nothing.
  5. Needed: `uber-tl` on a `gate:tl` pull request, and on any pull request the Uber TL has given a verdict on (a
     `gate:tl` pull request is relabelled `gate:auto` once the TL approves, before the queue runs, so the label alone
     would let a later head through on the reviewer's word); `reviewer` and `uber-tl` on `project:mebn-learning`;
     otherwise `reviewer` or `uber-tl`. A GitHub review in state APPROVED on exactly this head, by someone with write access,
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

WRITE = {"admin", "maintain", "write"}
# The role may carry a note in brackets ("Agent-Role: reviewer (Core team) | Verdict: ..."), as the org's claim tool reads it.
# Bold and code marks around any part are read like plain text: "Verdict: **APPROVE**" was not seen, and neither was a
# "Verdict: **REQUEST_CHANGES**", so an older approval of the same head went on counting (#3954).
MARKS = r"[\s*`]*"
VERDICT = re.compile(rf"Agent-Role{MARKS}:{MARKS}([\w-]+)(?:{MARKS}\([^)]*\))?{MARKS}\|{MARKS}Verdict{MARKS}:{MARKS}([A-Z][A-Z_-]*)")
NAMED = re.compile(rf"(?:\bat[\s*`]+|Head{MARKS}:{MARKS})([0-9a-f]{{7,40}})\b")
QUEUE_REF = re.compile(r"^refs/heads/gh-readonly-queue/.+/pr-(\d+)-[0-9a-f]{40}$")
APPROVERS = ("reviewer", "uber-tl")


def pr_of_ref(ref):
    """The pull request number of a merge queue entry's ref, or None when the ref is not one."""
    m = QUEUE_REF.match(ref or "")
    return int(m.group(1)) if m else None


def covers(body, head):
    """Whether the text names a commit id that is a prefix of `head`."""
    return any(head.startswith(sha) for sha in NAMED.findall(body or ""))


def decide(head, labels, comments, reviews, trusted):
    """(approved, reason). `comments`: issue comments {body, created_at, login}; `reviews`: pull request reviews
    {body, submitted_at, login, state, commit_id}; `labels`: label names; `head`: the full head id; `trusted`: the
    logins that have write access to the repository (nobody else's verdict or review counts)."""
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
        if m and c.get("login") in trusted:
            note(m.group(1), c.get("created_at"), m.group(2), covers(c.get("body"), head))
    for r in reviews or []:
        if r.get("login") not in trusted:
            continue
        m = VERDICT.search(r.get("body") or "")
        if m:                                     # a verdict posted as the body of a review
            note(m.group(1), r.get("submitted_at"), m.group(2), covers(r.get("body"), head))
        elif r.get("state") == "APPROVED":        # a person's GitHub approval: it is on the commit GitHub recorded
            note("reviewer", r.get("submitted_at"), "APPROVE", r.get("commit_id") == head)
        elif r.get("state") == "CHANGES_REQUESTED":
            note("reviewer", r.get("submitted_at"), "REQUEST_CHANGES", False)
    blocking = sorted(role for role, (_, v, _) in newest.items() if role in APPROVERS and v.startswith(("REQUEST", "CHANGES")))
    if blocking:
        return False, f"the newest verdict of {' and '.join(blocking)} is REQUEST_CHANGES"
    approved = {role for role, (_, v, ok) in newest.items() if role in APPROVERS and v == "APPROVE" and ok}
    if "project:mebn-learning" in labels:
        need, how = set(APPROVERS), "reviewer and uber-tl (project:mebn-learning)"
    elif "gate:tl" in labels or "uber-tl" in newest:
        need, how = {"uber-tl"}, "uber-tl (gate:tl, or the Uber TL has ruled on this pull request)"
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


def authors(comments, reviews):
    """The logins that wrote a verdict line or submitted an approving or blocking review: the ones whose access matters."""
    out = set()
    for x in list(comments or []) + list(reviews or []):
        if x.get("login") and (VERDICT.search(x.get("body") or "") or x.get("state") in ("APPROVED", "CHANGES_REQUESTED")):
            out.add(x["login"])
    return out


def with_write_access(repo, logins, lines=None):
    """The subset of `logins` whose permission on `repo` is admin, maintain or write. A login GitHub will not answer
    for (a deleted account, a bot without access) is left out: its verdict does not count."""
    lines = lines or gh_lines
    out = set()
    for login in sorted(logins):
        try:
            perm = lines(f"repos/{repo}/collaborators/{login}/permission", "{permission}")[0]["permission"]
        except (RuntimeError, IndexError, KeyError, ValueError):
            continue
        if perm in WRITE:
            out.add(login)
    return out


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--repo", required=True)
    ap.add_argument("--ref", help="the merge queue entry's ref (github.ref)")
    ap.add_argument("--pr", type=int, help="with --report-only: the pull request number")
    ap.add_argument("--report-only", action="store_true", help="print the decision and exit 0")
    a = ap.parse_args(argv)
    n = a.pr if a.report_only and a.pr else pr_of_ref(a.ref)
    fail = 0 if a.report_only else 1
    if n is None:
        print(f"approved-head: FAIL: {a.ref!r} is not a merge queue entry's ref")
        return 1
    try:
        pr = gh_lines(f"repos/{a.repo}/pulls/{n}", "{head: .head.sha, labels: [.labels[].name], author: .user.login}")[0]
        comments = gh_lines(f"repos/{a.repo}/issues/{n}/comments?per_page=100", ".[] | {body, created_at, login: .user.login}")
        reviews = gh_lines(f"repos/{a.repo}/pulls/{n}/reviews?per_page=100",
                           ".[] | {body, submitted_at, login: .user.login, state, commit_id}")
    except (RuntimeError, IndexError, ValueError) as e:
        print(f"approved-head: FAIL: cannot read pull request {n} ({e}); not approved")
        return fail
    who = authors(comments, reviews) | ({pr.get("author")} if a.report_only and pr.get("author") else set())
    trusted = with_write_access(a.repo, who)
    ok, reason = decide(pr["head"], pr["labels"], comments, reviews, trusted)
    if a.report_only:
        print(f"approved-head (report only; the gate is the merge queue): looked up {sorted(who)}, write access: {sorted(trusted)}")
        print(f"approved-head: would {'pass' if ok else 'FAIL'} now: pull request {n}: {reason}")
        return 0
    print(f"approved-head: {'ok' if ok else 'FAIL'}: pull request {n}: {reason}")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
