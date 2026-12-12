#!/usr/bin/env python3
"""Weekly metrics for the agent-team pilot (#529).

Reads GitHub through the `gh` CLI and prints a Markdown table for a date range:
merged PRs per agent role, time to merge, reverts, reviews by verdict, bot-found
issues, and failed Build runs on main.

    python3 tools/agent-metrics/agent_metrics.py --since 2026-11-27 --until 2026-12-04

Requires `gh` logged in with read access to the repository.
"""
import argparse
import json
import re
import statistics
import subprocess
from collections import Counter
from datetime import datetime

REPO = "UnBBayes/unbbayes"
ROLE = re.compile(r"Agent-Role:\s*([a-z-]+)", re.I)
VERDICT = re.compile(r"\b(APPROVE|REQUEST_CHANGES|ESCALATE)\b")


def gh(path):
    out = subprocess.run(["gh", "api", "--paginate", "--slurp", path],
                         check=True, capture_output=True, text=True).stdout
    pages = json.loads(out)
    items = []
    for page in pages:
        if isinstance(page, dict):
            items.extend(page.get("items", page.get("workflow_runs", [])))
        else:
            items.extend(page)
    return items


def ts(s):
    return datetime.fromisoformat(s.replace("Z", "+00:00"))


def search(query):
    return gh(f"search/issues?q={query.replace(' ', '+')}&per_page=100")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--since", required=True, help="YYYY-MM-DD, inclusive")
    ap.add_argument("--until", required=True, help="YYYY-MM-DD, inclusive")
    a = ap.parse_args()
    rng = f"{a.since}..{a.until}"

    merged = search(f"repo:{REPO} is:pr is:merged merged:{rng}")
    roles, hours, reverts = Counter(), [], 0
    for pr in merged:
        m = ROLE.search(pr.get("body") or "")
        roles[m.group(1).lower() if m else "none"] += 1
        hours.append((ts(pr["closed_at"]) - ts(pr["created_at"])).total_seconds() / 3600)
        if pr["title"].lower().startswith("revert"):
            reverts += 1

    verdicts = Counter()
    for c in gh(f"repos/{REPO}/issues/comments?since={a.since}T00:00:00Z&per_page=100"):
        body = c.get("body") or ""
        is_review = "Agent-Role: reviewer" in body or "Agent-Role: uber-tl" in body
        if is_review and c["created_at"][:10] <= a.until:
            v = VERDICT.search(body)
            role = "uber-tl" if "Agent-Role: uber-tl" in body else "reviewer"
            verdicts[f"{role} {v.group(1) if v else '?'}"] += 1

    found = search(f"repo:{REPO} is:issue label:bot-found created:{rng}")
    fixed = [i for i in found if i["state"] == "closed" and i.get("state_reason") == "completed"]

    runs = gh(f"repos/{REPO}/actions/runs?branch=main&created={rng}&per_page=100")
    builds = [r for r in runs if r["name"] == "Build" and r["status"] == "completed"]
    red = [r for r in builds if r["conclusion"] == "failure"]

    print(f"## Agent-team metrics, {a.since} to {a.until}\n")
    print("| Metric | Value |\n|---|---|")
    print(f"| PRs merged | {len(merged)} |")
    for role, n in sorted(roles.items()):
        print(f"| … with Agent-Role `{role}` | {n} |")
    if hours:
        print(f"| Hours from open to merge (median / p90) | {statistics.median(hours):.1f} / "
              f"{sorted(hours)[int(0.9 * (len(hours) - 1))]:.1f} |")
    print(f"| Reverts merged | {reverts} |")
    for k, n in sorted(verdicts.items()):
        print(f"| Reviews: {k} | {n} |")
    print(f"| bot-found issues opened / fixed | {len(found)} / {len(fixed)} |")
    print(f"| Build runs on main: failed / total | {len(red)} / {len(builds)} |")
    print("\nNot measured automatically: Rommel's review minutes per PR, reverts done "
          "without a 'Revert' title, bugs found by people after a merge. Record those by hand.")


if __name__ == "__main__":
    main()
