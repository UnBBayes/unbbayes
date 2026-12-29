#!/usr/bin/env python3
"""CI time-budget guard: this run's job and test-class times against main's baseline (#2686, part of #1508).

    tools/ci/time_guard.py --baseline baseline.json --run DIR [--newest DIR] [--labels a,b] [--summary FILE] [--enforce]

Rommel's budget (2026-12-23, #1508): a Build stays under 5 minutes of wall time, then 2; a test or build step that adds
wall time is made fast first or ships optional. This is the check that keeps it so. It reads

- the baseline: one JSON written nightly by `ci_baseline.py report --json` (p50 and p90 per job and per test class over
  the last 20 green main Builds that ran the tests), and
- this run: DIR/jobs.json (the run's jobs from the API, {"jobs": [...]}) and DIR/<job id>.log (a test job's log), the
  layout of ci_baseline's cache, so the same parser reads both;

and writes a Markdown table of what got slower. The thresholds are in time-guard.json beside this file and nowhere
else. The Uber TL decides them: first on #2686, changed in #3666 with the measurements there:

- a test class that main has: above main's p90 by more than 25% AND by more than 5 s, in EVERY job of the run that runs it
  (the core's classes run in two or three jobs: a real slowdown shows in all of them, a stutter of one runner in one);
- a new test class: over 10 s;
- a job: above main's p90 AND more than 20% AND more than 30 s above main's p50;
- any job over 300 s: reported; the jobs listed as known debt, and those whose p90 on main is over it too, never fail on
  this flag. A job that main's baseline doesn't have fails on it on any runner: a new job starts well below the limit.
  A shard that runs on the Mac ("... on Mac") and that main doesn't have there yet is not a new job: reported only;
- a job on a runner of unknown speed (below): over 3 times main's p90 AND over 120 s. No runner explains that much;
- the run's wall time over 300 s: reported only, until main is under it.

Before a time is compared it is divided by the speed of its runner: the median, over the classes of that job, of this run's
time by main's p50, never under 1. A job with fewer than 5 such classes has no known speed: its flags for a slower class, a slower
job and the 300 s line are only reported, except as the two rules above say. On 2026-12-24 that median went from 0.6 to 1.4. The first version of these rules compared
with p50, in any one job, without the runner's speed: it flagged 57 of 60 pull request Builds. This one flags 4 of the same
60, and 3 of those had a new slow test (#2686 has the numbers).

The second look (#2686, 2026-12-24): the baseline is made once a night, and a slow test that gets into main afterwards shows in
every later pull request. It made 7 of 50 merged pull requests look guilty. So with --newest, when a flag may fail, the guard reads
main's newest merge queue Builds that ended before this Build started: 10 that ran the flagged job. The flag may only fail when
the time, divided by the runner's speed, is also above the slowest of those by more than 25% and more than 5 s. Otherwise it
stays in the table with "main already has this". When those Builds can't be read within 2 minutes, or fewer than 5 of them ran the
job, the flag is only reported.

Report-only by default: the exit code is 0 whatever it finds. With --enforce it is 1 when a flag that may fail fired,
unless the PR carries the label ci-time:accepted (set only by the Uber TL, with the reason on the PR). Flags of the
shards in "never_fails" (markov-sbn until #2693) and the run's wall time never fail. A missing or thin baseline (a job
or class seen in fewer than "min_runs" runs) flags nothing and says so: the guard must not fail a PR on its own gap.
"""
import argparse
import importlib.util
import json
import os
import signal
import statistics
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location("ci_baseline", HERE / "ci_baseline.py")
cb = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(cb)
_spec = importlib.util.spec_from_file_location("time_notice", HERE / "time_notice.py")
notice = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(notice)


def current(run):
    """This run's figures from ci_baseline's summary of the one run: {"wall", "jobs": {name: s}, "classes": {key: s}}."""
    agg = cb.summarize([run])
    return {
        "wall": agg["runs"][0][0] if agg["runs"] else None,
        "jobs": {name: v["wall"][0] for name, v in agg["jobs"].items() if v["wall"]},
        "classes": {"|".join(k): v[0] for k, v in agg["classes"].items() if v},
    }


def _base_job(name, names):
    """The baseline's name for a job: itself, or the one entry it starts with ("newer-java" for "newer-java (25)"),
    so a job whose matrix label changed is still compared and a known-debt entry needs no version in it."""
    if name in names:
        return name
    stems = [n for n in names if name.split(" (")[0] == n.split(" (")[0]]
    return stems[0] if len(stems) == 1 else None


def _is(name, entries):
    return any(name == e or name.startswith(e + " (") for e in entries)


UNKNOWN_SPEED = " (reported only: too few test classes to know the speed of the runner)"


NEW_JOB = " (main's baseline doesn't have this job yet: a new job starts below the limit)"


NEW_ON_MAC = " (reported only: a shard that moved to the Mac, and main's baseline doesn't have it there yet)"


def shown(name):
    """A class's key for a table cell: GitHub ends the cell at a "|", even inside backticks."""
    return name.replace("|", " · ")


def factors(cur, base_classes, thin):
    """{shard: its classes' times against main's p50, as one number (the median ratio)}; 1.0 is as usual, 1.4 is 40% slower.
    A shard with fewer than 5 classes to measure by is not in it."""
    ratios = {}
    for key, now in cur["classes"].items():
        b = base_classes.get(key)
        if b and b["n"] >= thin and b["p50"] >= 0.5:      # shorter ones are mostly rounding and start-up
            ratios.setdefault(key.split("|", 1)[0], []).append(now / b["p50"])
    return {shard: statistics.median(v) for shard, v in ratios.items() if len(v) >= 5}


def speeds(cur, base_classes, thin):
    """{shard: how much slower than usual its runner was}, at least 1. The flags of a shard that is not in it never fail."""
    return {shard: max(1.0, f) for shard, f in factors(cur, base_classes, thin).items()}


def class_flags(cur, base_classes, speed, t):
    """One flag per slow or new class, naming the job where it is slowest."""
    quiet, thin, c, flags = t.get("never_fails", []), t.get("min_runs", 10), t["class"], []
    known = {k.split("|", 1)[1] for k in base_classes}
    seen = {}
    for key, now in cur["classes"].items():
        shard, cls = key.split("|", 1)
        b = base_classes.get(key)
        if b is None:
            # a class main has in no job; one that only moved to another job is not new, and without a baseline nothing is
            if base_classes and cls not in known and now > t["new_class_seconds"]:
                flags.append({"kind": "new-class", "name": key, "now": now, "p50": None, "p90": None, "fails": shard not in quiet,
                              "why": f"a new test class over {t['new_class_seconds']} s"})
        elif b["n"] >= thin:
            fair = now / speed.get(shard, 1.0)
            slow = fair > b["p90"] * c["over_p90_ratio"] and fair > b["p90"] + c["over_p90_seconds"]
            seen.setdefault(cls, []).append((slow, now - b["p90"], key, now, b))
    for rows in seen.values():
        if all(r[0] for r in rows):
            _, _, key, now, b = max(rows, key=lambda r: r[1])
            known_speed = any(r[2].split("|", 1)[0] in speed for r in rows)
            flags.append({"kind": "class", "name": key, "now": now, "p50": b["p50"], "p90": b["p90"],
                          "fails": key.split("|", 1)[0] not in quiet and known_speed,
                          "why": f"more than {round((c['over_p90_ratio'] - 1) * 100)}% and {c['over_p90_seconds']} s above main's p90"
                                 + (f", in all {len(rows)} jobs that run it" if len(rows) > 1 else "")
                                 + ("" if known_speed else UNKNOWN_SPEED)})
    return flags


def compare(baseline, cur, t):
    """The flags, slowest excess first: [{"kind", "name", "now", "p50", "p90", "why", "fails"}].

    kind: class | new-class | job | job-far-over | job-limit | run. "fails" says whether the flag may fail the check when it enforces.
    Pure: no clock, no network."""
    base_classes = (baseline or {}).get("classes") or {}
    base_jobs = (baseline or {}).get("jobs") or {}
    quiet = t.get("never_fails", [])
    thin = t.get("min_runs", 10)
    speed = speeds(cur, base_classes, thin)
    flags = class_flags(cur, base_classes, speed, t)

    for name, now in cur["jobs"].items():
        shard = cb.shard_of(name)
        may_fail = shard not in quiet
        b = base_jobs.get(_base_job(name, base_jobs))
        if b is not None and b["n"] >= thin:
            j = t["job"]
            fair = now / speed.get(shard, 1.0)
            if fair > b["p90"] and fair > b["p50"] * j["over_p50_ratio"] and fair > b["p50"] + j["over_p50_seconds"]:
                flags.append({"kind": "job", "name": name, "now": now, "p50": b["p50"], "p90": b["p90"],
                              "fails": may_fail and shard in speed,
                              "why": f"above main's p90, and more than {round((j['over_p50_ratio'] - 1) * 100)}% and "
                                     f"{j['over_p50_seconds']} s above its p50"
                                     + ("" if shard in speed else UNKNOWN_SPEED)})
            u = t["job_unknown_speed"]
            if shard not in speed and now > b["p90"] * u["over_p90_times"] and now > u["over_seconds"]:
                flags.append({"kind": "job-far-over", "name": name, "now": now, "p50": b["p50"], "p90": b["p90"], "fails": may_fail,
                              "why": f"more than {u['over_p90_times']} times main's p90 and over {u['over_seconds']} s: "
                                     "more than a slow runner explains"})
        if now > t["job_limit_seconds"]:
            moved = bool(base_jobs) and b is None and name.endswith(" on Mac")
            new = bool(base_jobs) and b is None and not moved         # without any baseline no job is known to be new
            debt = _is(name, t.get("known_debt_jobs", [])) or bool(b and b["p90"] > t["job_limit_seconds"])
            flags.append({"kind": "job-limit", "name": name, "now": now, "new_job": new, "p50": b["p50"] if b else None,
                          "p90": b["p90"] if b else None, "fails": may_fail and not debt and not moved and (new or shard in speed),
                          "why": f"over {t['job_limit_seconds']} s" + (" (known debt: reported, never fails here)" if debt else
                                                                      NEW_ON_MAC if moved else NEW_JOB if new else "" if shard in speed else UNKNOWN_SPEED)})

    if cur.get("wall") is not None and cur["wall"] > t["run_wall_seconds"]:
        w = (baseline or {}).get("wall") or {}
        flags.append({"kind": "run", "name": "wall time of the run", "now": cur["wall"], "p50": w.get("p50"),
                      "p90": w.get("p90"), "fails": bool(t.get("run_wall_fails")),
                      "why": f"over the {t['run_wall_seconds']} s budget"
                             + ("" if t.get("run_wall_fails") else " (reported only until main is under it)")})
    flags.sort(key=lambda f: -(f["now"] - (f["p50"] or 0)))
    return flags


def flagged_shard(flag):
    """The job a flag is about, by the name that the classes' keys start with."""
    return flag["name"].split("|", 1)[0] if "|" in flag["name"] else cb.shard_of(flag["name"])


def second_look(flags, speed, builds, t):
    """The flags again: one that may fail stays so only when main's newest Builds don't explain it. `builds`: current() of each,
    oldest first, or None when they could not be read. Pure, like compare."""
    n, out = t["main_newest"], []
    for f in flags:
        why = None
        if f["fails"] and builds is None:
            why = " (reported only: main's newest Builds could not be read)"
        elif f["fails"]:
            shard = flagged_shard(f)
            # no Build of main can have run a job that main doesn't have; for such a one it is enough that there are Builds to look at
            ran = [b for b in builds if f.get("new_job") or shard in {cb.shard_of(j) for j in b["jobs"]}][-n["builds"]:]
            if "|" in f["name"]:
                got = [b["classes"][f["name"]] for b in ran if f["name"] in b["classes"]]
            else:
                got = [b["jobs"][j] for b in ran for j in [_base_job(f["name"], b["jobs"])] if j]
            top, fair = max(got, default=0), f["now"] / speed.get(shard, 1.0)
            if len(ran) < n["at_least"]:
                why = f" (reported only: just {len(ran)} of main's newest Builds ran this job)"
            elif got and not (fair > top * n["over_ratio"] and fair > top + n["over_seconds"]):
                why = f" (reported only: main already has this, up to {_s(top)} in its newest Builds)"
        out.append(dict(f, fails=False, why=f["why"] + why) if why else f)
    return out


def read_newest(flags, run_folder, cache, t):
    """main's newest Builds for second_look, or None when they can't be read, or not in time: the guard never fails for want of
    data. The time limit is an alarm, so it also ends a call that hangs; its own job would be stopped as failed after 5 minutes."""
    n = t["main_newest"]
    shards = {flagged_shard(f) for f in flags if f["fails"] and not f.get("new_job")}
    def late(*_):
        raise TimeoutError(f"not done after {n['time_limit_seconds']} s")
    before = signal.signal(signal.SIGALRM, late)
    signal.setitimer(signal.ITIMER_REAL, n["time_limit_seconds"])
    try:
        return [current(load_run(d)) for d in cb.newest(run_folder, sorted(shards), cache, n["builds"], n["look_back"])]
    except (subprocess.SubprocessError, zipfile.BadZipFile, OSError, ValueError, KeyError) as e:
        print(f"time_guard: main's newest Builds could not be read ({type(e).__name__}: {e})", file=sys.stderr)
        return None
    finally:
        signal.setitimer(signal.ITIMER_REAL, 0)
        signal.signal(signal.SIGALRM, before)


def verdict(flags, labels, t, enforce):
    """(exit code, one line). Report-only passes always; enforcing fails on a flag that may fail, unless accepted."""
    failing = [f for f in flags if f["fails"]]
    if not failing:
        return 0, "no flag that may fail the check"
    if t["accepted_label"] in labels:
        return 0, f"{len(failing)} flag(s) accepted by the label {t['accepted_label']}"
    if not enforce:
        return 0, f"{len(failing)} flag(s) would fail once the guard enforces (report-only now)"
    return 1, f"{len(failing)} flag(s) fail the check; fix the time, make it optional, or ask the Uber TL for {t['accepted_label']}"


def _s(x):
    return "-" if x is None else (f"{x:.0f} s" if x >= 10 else f"{x:.1f} s")


def markdown(baseline, cur, flags, line, thin=10):
    out = ["## CI time budget", ""]
    if not baseline or not baseline.get("runs"):
        out += ["No baseline to compare with (the nightly baseline file is missing or empty): nothing flagged.", ""]
    else:
        out += [f"Compared with main's last {baseline['runs']} green Builds that ran the tests.", ""]
    w = (baseline or {}).get("wall") or {}
    out += [f"- This run: wall time **{_s(cur.get('wall'))}** (main p50 {_s(w.get('p50'))}, p90 {_s(w.get('p90'))}); "
            f"longest job {_s(max(cur['jobs'].values()) if cur['jobs'] else None)}.",
            f"- Verdict: {line}."]
    speed = factors(cur, (baseline or {}).get("classes") or {}, thin)
    if speed:
        # said openly, because the comparison divides by it: a change that slows a whole job alike shows here and in no flag
        out.append("- Test times of each job against main's (1.0 = as usual; one job far above the others may be the change, "
                   "not the runner): " + ", ".join(f"{s} **{f:.1f}**" for s, f in sorted(speed.items(), key=lambda x: -x[1])) + ".")
    out.append("")
    if flags:
        out += ["| What | Name | Now | Main p50 | Main p90 | Why | May fail |", "|---|---|---|---|---|---|---|"]
        for f in flags:
            out.append(f"| {f['kind']} | `{shown(f['name'])}` | {_s(f['now'])} | {_s(f['p50'])} | {_s(f['p90'])} | {f['why']} | "
                       f"{'yes' if f['fails'] else 'no'} |")
        out.append("")
    else:
        out += ["Nothing got slower than the margins allow.", ""]
    return "\n".join(out)


def load_run(folder):
    """A run folder in ci_baseline's cache layout: jobs.json ({"jobs": [...]}) and <job id>.log files."""
    with open(os.path.join(folder, "jobs.json"), encoding="utf-8") as f:
        jobs = json.load(f)["jobs"]
    logs = {}
    for job in jobs:
        p = os.path.join(folder, f"{job['id']}.log")
        if os.path.exists(p):
            with open(p, encoding="utf-8", errors="replace") as f:
                logs[str(job["id"])] = f.read()
    return {"id": 0, "jobs": jobs, "logs": logs}


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--baseline", required=True)
    ap.add_argument("--run", required=True, help="folder with this run's jobs.json and job logs")
    ap.add_argument("--newest", metavar="DIR", help="the second look: fetch main's newest Builds into this folder when a flag may fail")
    ap.add_argument("--thresholds", default=str(HERE / "time-guard.json"))
    ap.add_argument("--labels", default="", help="the PR's labels, comma-separated")
    ap.add_argument("--summary", help="append the Markdown here too (the job summary file)")
    ap.add_argument("--found", metavar="FILE", help="append found=<JSON> here (GITHUB_OUTPUT): the slow and the good test classes, for time_notice.py")
    ap.add_argument("--enforce", action="store_true")
    a = ap.parse_args(argv)
    if a.enforce and not a.newest:
        ap.error("--enforce needs --newest: without the second look, a pull request fails for what main already has")
    with open(a.thresholds, encoding="utf-8") as f:
        t = json.load(f)
    baseline = None
    try:
        with open(a.baseline, encoding="utf-8") as f:
            baseline = json.load(f)
    except (OSError, ValueError) as e:
        print(f"time_guard: no usable baseline at {a.baseline} ({e}); nothing is compared", file=sys.stderr)
    cur = current(load_run(a.run))
    flags = compare(baseline, cur, t)
    if a.newest and any(f["fails"] for f in flags):
        speed = speeds(cur, (baseline or {}).get("classes") or {}, t.get("min_runs", 10))
        flags = second_look(flags, speed, read_newest(flags, a.run, a.newest, t), t)
    code, line = verdict(flags, [x.strip() for x in a.labels.split(",") if x.strip()], t, a.enforce)
    text = markdown(baseline, cur, flags, line, t.get("min_runs", 10))
    sys.stdout.write(text)
    if a.summary:
        with open(a.summary, "a", encoding="utf-8") as f:
            f.write(text)
    if a.found:
        with open(a.found, "a", encoding="utf-8") as f:
            f.write(f"found={json.dumps(notice.handover(flags, cur['classes'], baseline, t))}\n")
    return code


if __name__ == "__main__":
    sys.exit(main())
