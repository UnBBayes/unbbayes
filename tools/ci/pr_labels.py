#!/usr/bin/env python3
"""Fail a pull request that lacks a `gate:*` label or a `project:*` label (run by .github/workflows/pr-labels.yml; agent-org#282).

Why: in the org's staffing check (2026-12-14) 54 of 416 merged PRs had no gate label and were the slowest class (median 45 min to a
first review, p90 3.9 h; approval to merge p90 26 h), and 151 (36 %) had no `project:` label, so they could not be routed to a team's
reviewer. The author adds both labels when opening the PR; this check says which one is missing and what each means.

  gate:auto    merges when CI is green and the team's reviewer approves (most PRs)
  gate:tl      needs the Uber TL's approval as well (big or risky: a core change, a release, a rule)
  gate:rommel  a major direction change: waits for Rommel
  project:<p>  the project the PR belongs to, so it goes to that team's reviewer (project:core, project:web, ...)

Exempt: PRs opened by a bot (Dependabot), which carry their own labels.

The labels are read live from GitHub, not from the event (#2699). A relabel is two events (`unlabeled` gate:tl, `labeled`
gate:auto), each with its own run, and the first event's payload has no gate label: judged from the payload that run fails, and a
failed run of a required check blocks the pull request although the labels are right. So each run asks GitHub what the labels are
now; when a kind is still missing it waits RETRY_SECONDS and asks once more (the second half of a relabel is then in). When GitHub
cannot be asked (no token, an error), the event's labels are used, as before.

    python3 tools/ci/pr_labels.py            # reads GITHUB_EVENT_PATH (the pull_request event); exit 1 and a message when a label is missing
"""
import json
import os
import sys
import time
import urllib.request

RETRY_SECONDS = 10

GATES = ("gate:auto", "gate:tl", "gate:rommel")
MESSAGE = {
    "gate": "no `gate:*` label. Add one: `gate:auto` (merges when CI is green and the reviewer approves), `gate:tl` (also needs the Uber TL: "
            "big or risky changes) or `gate:rommel` (a major direction change, waits for Rommel).",
    "project": "no `project:*` label. Add the project the PR belongs to (`project:core`, `project:web`, `project:mcp`, `project:python`, ...) "
               "so it goes to that team's reviewer.",
}


def problems(labels, author="", author_type=""):
    """The list of missing label kinds ('gate', 'project'), empty when the PR is fine or exempt (a bot)."""
    if author_type == "Bot" or author.endswith("[bot]"):
        return []
    names = set(labels)
    out = []
    if not any(n in names for n in GATES):
        out.append("gate")
    if not any(n.startswith("project:") and len(n) > len("project:") for n in names):
        out.append("project")
    return out


def live_labels(number, env=os.environ, opener=urllib.request.urlopen):
    """The pull request's labels as GitHub has them now, or None when they cannot be read (no token or repository, any error)."""
    token, repo = env.get("GH_TOKEN") or env.get("GITHUB_TOKEN"), env.get("GITHUB_REPOSITORY")
    if not token or not repo:
        return None
    api = env.get("GITHUB_API_URL") or "https://api.github.com"
    request = urllib.request.Request(f"{api}/repos/{repo}/issues/{int(number)}/labels?per_page=100", headers={
        "Authorization": f"Bearer {token}", "Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28"})
    try:
        with opener(request, timeout=20) as response:
            return [label["name"] for label in json.load(response)]
    except Exception as e:  # noqa: BLE001 - whatever went wrong, the event's labels are the fallback
        print(f"could not read the live labels ({type(e).__name__}: {e}); using the event's")
        return None


def main(argv=None, read=live_labels, sleep=time.sleep):
    with open(os.environ["GITHUB_EVENT_PATH"]) as f:
        ev = json.load(f)
    pr = ev["pull_request"]
    user = pr.get("user") or {}
    login, kind = user.get("login", ""), user.get("type", "")
    live = read(pr["number"])
    labels = live if live is not None else [l["name"] for l in pr.get("labels", [])]
    missing = problems(labels, login, kind)
    if missing and live is not None:
        # perhaps the first half of a relabel: give the second half time to arrive, then judge what is there
        print(f"missing {missing} in {sorted(labels) or 'none'}; reading the labels again in {RETRY_SECONDS} s")
        sleep(RETRY_SECONDS)
        again = read(pr["number"])
        if again is not None:
            labels = again
            missing = problems(labels, login, kind)
    for m in missing:
        print(f"::error title=PR labels::{MESSAGE[m]}")
    if missing:
        print(f"PR #{pr['number']} has labels {sorted(labels) or 'none'}; add the missing one and this check re-runs by itself.")
        return 1
    print(f"PR #{pr['number']}: labels ok ({', '.join(sorted(labels))})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
