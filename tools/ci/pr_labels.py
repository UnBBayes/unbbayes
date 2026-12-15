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

    python3 tools/ci/pr_labels.py            # reads GITHUB_EVENT_PATH (the pull_request event); exit 1 and a message when a label is missing
"""
import json
import os
import sys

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


def main(argv=None):
    with open(os.environ["GITHUB_EVENT_PATH"]) as f:
        ev = json.load(f)
    pr = ev["pull_request"]
    labels = [l["name"] for l in pr.get("labels", [])]
    user = pr.get("user") or {}
    missing = problems(labels, user.get("login", ""), user.get("type", ""))
    for m in missing:
        print(f"::error title=PR labels::{MESSAGE[m]}")
    if missing:
        print(f"PR #{pr['number']} has labels {sorted(labels) or 'none'}; add the missing one and this check re-runs by itself.")
        return 1
    print(f"PR #{pr['number']}: labels ok ({', '.join(sorted(labels))})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
