#!/usr/bin/env python3
"""Tells people what the CI time guard found (#3624, #2686). It stops nothing.

From 24 to 28 December 2026 the job `build` went from 4 to 10 minutes. The guard had seen two of the causes in their pull requests, but only the
summary of its own run said so. Two notices, sent by ci-time-guard.yml:

    time_notice.py pr       # one comment on the pull request whose own tests are too slow; it is updated, and says so when they are fast again
    time_notice.py measure --baseline baseline.json --good good.json    # main's `build` against the fixed goal, as one line of JSON; keeps the
                            # last night under the goal in good.json. Only reads
    time_notice.py main     # one issue while the median is over the goal: opened, updated each night, closed after three nights under it

The comment names only a test class whose file the pull request adds or changes. Of 286 branches of 25 to 28 December, 70 had a slow test, but in 48
of them it was somebody else's: a window test that stood still on that machine. The summary of the guard's run still has them all.

`pr` and `main` may write, so they get a few numbers and names from the reading job, take nothing else than names and numbers from them, and
never run or read anything of the pull request but the list of its files. Input comes from the environment: FOUND, HEAD_SHA, RUN_URL; MEASURED.
"""
import argparse
import datetime
import io
import json
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = os.environ.get("GITHUB_REPOSITORY", "UnBBayes/unbbayes")
BOT = "github-actions[bot]"
MARK = "<!-- ci-time-guard -->"
GONE = "**No slow test of this pull request is left.**"
NAMED = re.compile(r"<!-- slow: ([\w.$ ]+) -->")
TITLE = "CI: the job build on main takes over 5 minutes"
NIGHTS = re.compile(r"<!-- nights under the goal: (\d+), last (\S+) -->")
END = "\n\nWritten by the workflow *CI time guard* (`tools/ci/time_notice.py`)."


def gh(path, *args, data=None, raw=False):
    """The GitHub API: parsed JSON, or the bytes. `data`: the fields to send."""
    r = subprocess.run(["gh", "api", f"repos/{REPO}/{path}", *args, *(["--input", "-"] if data is not None else [])], check=True,
                       stdout=subprocess.PIPE, input=None if data is None else json.dumps(data).encode(), timeout=120).stdout
    return r if raw else json.loads(r or b"null")


def pages(path):
    """All entries of a list, page by page."""
    return [x for page in gh(path + "?per_page=100", "--paginate", "--slurp") for x in page]


def thresholds():
    return json.loads((HERE / "time-guard.json").read_text(encoding="utf-8"))


def _s(x):
    return f"{x:.0f} s" if x >= 10 else f"{x:.1f} s"


# ------------------------------------------------------------------------------------------------ the pull request

def handover(flags, classes, baseline, t):
    """What the reading job hands over: {"slow": the test classes that may fail, as {"new", "job", "class", "now", "p90"}, "ok": the names of those
    that were measured and are within the rule}. A class in neither is unknown: its time could not be compared, or main's newest Builds could not
    be read. New classes come first in "ok", and the list ends at 90,000 characters, because an environment variable holds 128 KB."""
    slow, seen, times, base = [], set(), {}, (baseline or {}).get("classes") or {}
    for f in flags:
        if f["kind"] in ("class", "new-class"):
            job, _, cls = f["name"].split("|")
            seen.add(cls)
            if f["fails"]:
                slow.append({"new": f["kind"] == "new-class", "job": job, "class": cls, "now": round(f["now"], 1), "p90": f["p90"]})
    for key, now in classes.items():
        times.setdefault(key.split("|")[2], []).append((key, now))
    known = {k.split("|")[2] for k in base}
    new = [c for c, at in times.items() if base and c not in known and all(now <= t["new_class_seconds"] for _, now in at)]
    old = [c for c, at in times.items() if c in known and any(k in base and base[k]["n"] >= t.get("min_runs", 10) for k, _ in at)]
    ok, size = [], 0
    for cls in [*sorted(new), *sorted(old)]:
        size += len(cls) + 4
        if size > 90000:
            break
        if cls not in seen:
            ok.append(cls)
    return {"slow": slow, "ok": ok}


NAME = re.compile(r"[\w.$]{1,200}")


def clean(found):
    """The same with names and numbers only: a class name comes from a log that the pull request's code can write to."""
    slow = [{"new": bool(f["new"]), "job": f["job"], "class": f["class"], "now": float(f["now"]),
             "p90": None if f["p90"] is None else float(f["p90"])} for f in found["slow"]
            if re.fullmatch(r"[\w ().,-]{1,80}", f["job"]) and NAME.fullmatch(f["class"])]
    return slow, {c for c in found["ok"] if NAME.fullmatch(c)}


def own(cls, files):
    """Whether the pull request itself adds or changes this test class."""
    return any(p.endswith("/" + cls.split("$")[0].replace(".", "/") + ".java") for p in files)


def pr_comment(flags, run_url, t, unknown=()):
    """The comment. `unknown`: classes that an earlier Build found slow and that this one says nothing about."""
    rows = []
    for cls in dict.fromkeys(f["class"] for f in flags):
        mine = [f for f in flags if f["class"] == cls]
        rule = (f"a new test class: up to {t['new_class_seconds']} s" if mine[0]["new"] else
                f"9 of 10 Builds of main take up to {_s(mine[0]['p90'])}: not over {round((t['class']['over_p90_ratio'] - 1) * 100)}% "
                f"and {t['class']['over_p90_seconds']} s more")
        rows.append(f"| `{cls.rsplit('.', 1)[-1]}` | {', '.join(_s(f['now']) + ' in `' + f['job'] + '`' for f in mine)} | {rule} |")
    return "\n".join([MARK, "**Tests of this pull request make every Build slower.** This stops nothing; please repair it before the merge.", "",
                      "| Test class | Time | The rule |", "|---|---|---|", *rows, "",
                      *(["Slow in an earlier Build, and not compared this time: " + ", ".join(f"`{c.rsplit('.', 1)[-1]}`" for c in unknown) + ".", ""]
                        if unknown else []),
                      "**What to do, one of these:**",
                      "- Make the test faster, or run fewer rounds in each Build and all of them at night.",
                      "- Write in the description why the time is needed.", "",
                      f"Measured in [this Build]({run_url}). The comment is updated with the next one."]) + END + (
        f"\n<!-- slow: {' '.join([*dict.fromkeys(f['class'] for f in flags), *unknown])} -->")


def pr():
    (slow, ok), sha, t = clean(json.loads(os.environ["FOUND"])), os.environ["HEAD_SHA"], thresholds()
    found = [p for p in gh(f"commits/{sha}/pulls") if p["state"] == "open" and p["head"]["sha"] == sha and p["base"]["repo"]["full_name"] == REPO]
    if not found:
        return "no open pull request has this commit as its newest"
    number = found[0]["number"]
    if t["accepted_label"] in [x["name"] for x in found[0]["labels"]]:
        return f"#{number}: accepted by the label {t['accepted_label']}"
    old = next((c for c in pages(f"issues/{number}/comments") if c["user"]["login"] == BOT and c["body"].startswith(MARK)), None)
    named = NAMED.search(old["body"]) if old else None
    before = named.group(1).split() if named else []
    if not slow and not before:
        return f"#{number}: nothing to say"
    files = [f["filename"] for f in pages(f"pulls/{number}/files") if f["status"] != "removed"]
    slow = [f for f in slow if own(f["class"], files)]
    # fast enough is only what was measured and is within the rule, or is no longer in the pull request
    unknown = [c for c in before if c not in ok and own(c, files) and c not in {f["class"] for f in slow}]
    if slow:
        body = pr_comment(slow, os.environ["RUN_URL"], t, unknown)
    elif unknown:
        return f"#{number}: the comment stays, not compared: {', '.join(unknown)}"
    elif before:
        body = f"{MARK}\n{GONE} Measured in [this Build]({os.environ['RUN_URL']})." + END
    else:
        return f"#{number}: nothing to say"
    if old:
        gh(f"issues/comments/{old['id']}", "-X", "PATCH", data={"body": body})
        return f"#{number}: comment updated"
    gh(f"issues/{number}/comments", data={"body": body})
    return f"#{number}: comment written"


# ------------------------------------------------------------------------------------------------ main

def median(baseline, t):
    """The median of the job in a night's baseline, or None when too few Builds ran it."""
    job = baseline.get("jobs", {}).get(t["main_issue"]["job"])
    return job["p50"] if job and job["n"] >= t["min_runs"] else None


def last_good(t):
    """The newest night under the goal: from the file that each night hands on, else from the baselines that GitHub still has (14 days)."""
    for name in ("ci-time-good", "ci-time-baseline"):
        found = [a for a in gh(f"actions/artifacts?name={name}&per_page=30")["artifacts"] if not a["expired"]
                 and a["workflow_run"]["head_branch"] == "main" and a["workflow_run"]["head_repository_id"] == a["workflow_run"]["repository_id"]]
        for a in sorted(found, key=lambda a: a["created_at"], reverse=True):
            with zipfile.ZipFile(io.BytesIO(gh(f"actions/artifacts/{a['id']}/zip", raw=True))) as z:
                night = json.loads(z.read(z.namelist()[0]))
            now = median(night, t)
            if now is not None and now <= t["job_limit_seconds"]:
                return {"day": a["created_at"][:10], **night}
    return None


def grown(night, good, t):
    """The test classes of the job that take most more than in the last good night: [{"class", "before", "now"}]. One that fewer than 5 of
    the Builds ran is left out: a single slow machine would put it first. The next night has it."""
    job = t["main_issue"]["job"] + "|"
    rows = [{"class": k.split("|")[2], "before": good["classes"].get(k, {}).get("p50"), "now": v["p50"]}
            for k, v in night["classes"].items() if k.startswith(job) and v["n"] >= t["main_newest"]["at_least"]]
    rows.sort(key=lambda r: (r["before"] or 0) - r["now"])
    return [r for r in rows if r["now"] > (r["before"] or 0)][:t["main_issue"]["classes"]]


def measure(night, good_file, today):
    """One night's figures for the issue; writes the last night under the goal to `good_file`."""
    t = thresholds()
    now = median(night, t)
    if now is None:
        return None
    good = {"day": today, **night} if now <= t["job_limit_seconds"] else last_good(t)
    if good:
        Path(good_file).write_text(json.dumps(good), encoding="utf-8")
    return {"day": today, "median": now, "runs": night["jobs"][t["main_issue"]["job"]]["n"], "good_day": good["day"] if good else None,
            "good_median": median(good, t) if good else None, "grown": grown(night, good, t) if good else []}


def issue_body(m, nights, t):
    goal, need = t["job_limit_seconds"], t["main_issue"]["close_after_nights"]
    out = [f"**For the Chief of Staff to route.** The job `{t['main_issue']['job']}` on `main` took **{_s(m['median'])}** in the median of the "
           f"last {m['runs']} Builds (night of {m['day']}). The goal is {goal} s (#3624).", ""]
    if nights:
        out += [f"**Under the goal for {nights} night{'s' if nights > 1 else ''}.** After {need} in a row this issue closes by itself.", ""]
    if m["grown"]:
        out += [f"**The test classes that grew most since {m['good_day']},** the last night under the goal ({_s(m['good_median'])}):", "",
                "| Test class | Then | Now |", "|---|---:|---:|"]
        out += [f"| `{r['class'].rsplit('.', 1)[-1]}` | {_s(r['before']) if r['before'] is not None else 'new'} | {_s(r['now'])} |" for r in m["grown"]]
        out.append("")
    out += ["Whoever wrote a slow test makes it faster, or runs fewer rounds in each Build and all of them at night.", "",
            f"This text is updated every night. The issue closes after {need} nights in a row under {goal} s."]
    return "\n".join(out) + END + f"\n<!-- nights under the goal: {nights}, last {m['day']} -->"


def main_issue():
    m, t = json.loads(os.environ["MEASURED"]), thresholds()
    issue = next((i for i in pages("issues") if i["title"] == TITLE and i["user"]["login"] == BOT and "pull_request" not in i), None)
    under = m["median"] <= t["job_limit_seconds"]
    if not issue:
        if under:
            return "under the goal, and no issue is open"
        made = gh("issues", data={"title": TITLE, "body": issue_body(m, 0, t), "labels": ["area:ci-speed"]})
        return f"opened #{made['number']}"
    before = NIGHTS.search(issue["body"] or "")
    nights, last = (int(before.group(1)), before.group(2)) if before else (0, "")
    nights = 0 if not under else max(nights, 1) if last == m["day"] else nights + 1    # a second run on one day is not a second night
    done = nights >= t["main_issue"]["close_after_nights"]
    gh(f"issues/{issue['number']}", "-X", "PATCH", data={"body": issue_body(m, nights, t), **({"state": "closed", "state_reason": "completed"} if done else {})})
    return f"#{issue['number']}: " + ("closed" if done else "updated")


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["pr", "measure", "main"])
    ap.add_argument("--baseline")
    ap.add_argument("--good")
    a = ap.parse_args(argv)
    if a.command == "measure":
        today = datetime.datetime.now(datetime.timezone.utc).date().isoformat()
        m = measure(json.loads(Path(a.baseline).read_text(encoding="utf-8")), a.good, today)
        print(json.dumps(m) if m else "")
    else:
        print(pr() if a.command == "pr" else main_issue())
    return 0


if __name__ == "__main__":
    sys.exit(main())
