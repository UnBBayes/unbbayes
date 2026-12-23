#!/usr/bin/env python3
"""Baseline timings of the Build workflow on main: per job, per shard, per module and per test class (#2609, #1508).

    tools/ci/ci_baseline.py collect [--runs 20] [--cache DIR]   fetch the last N green push Builds of main (jobs + logs)
    tools/ci/ci_baseline.py report  [--cache DIR] [--runs 20] [--top 30] [--csv FILE]   Markdown tables of the N newest cached runs

`collect` asks GitHub through `gh api`: one call for the runs, one per run for its jobs, and one per job that runs tests
for its log, about 15 per run (roughly 320 calls for 20 runs). Everything goes into the cache folder (default
.ci-baseline, git-ignored), and a run or log already there is never fetched again, so a second `collect` only reads what
is new. Every org session shares one GitHub token: run `ghgate.py check --need 350` (agent-org) before a first collect.

`report` reads only the cache:
- per job: wall time and queue time (p50, p90), runner-minutes (p50), and how often the job was the last to finish;
- per shard and per module: the time of their test classes (p50, p90);
- the slowest test classes (p50, p90, max, and the spread p90 - p50, which says how much of a class's time is variance);
- for each of the biggest shards, the classes that make it up;
- with --csv: class,module,p50,p90,max for every class, for step 4's per-class timeouts (#2611).

Class times are surefire's "Time elapsed" per class, read from the job logs, as tests on GitHub's runners report it. A
class run in two jobs (the core's tests run in build, headless and newer-java) is kept per job.
"""
import argparse
import json
import math
import os
import re
import subprocess
import sys
from collections import defaultdict

REPO = "UnBBayes/unbbayes"
WORKFLOW = "build.yml"
# jobs whose logs hold surefire lines: the others (select, route, the aggregators, launchers) run no Java tests
TEST_JOBS = re.compile(r"^(build|headless|newer-java|modules shard|learning-macos|plugins)\b")
# jobs that only wait for the others and sum them up: always the last to end, so not counted as "last to finish"
AGGREGATORS = re.compile(r"^(modules|modules Mac pilot counts|nightly-report)$")

SUREFIRE_MODULE = re.compile(r"--- surefire:[^ ]+:test \([^)]*\) @ (\S+) ---")
SUREFIRE_CLASS = re.compile(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+), "
                            r"Time elapsed: ([0-9.,]+) s(?: <<< [A-Z]+!)? -{1,2} in (\S+)")


def parse_surefire(text):
    """[(module, class, seconds, tests)] for every test class a job log reports, in log order.

    The module is the artifactId of the surefire execution the class ran under (`--- surefire:...:test ... @ id ---`);
    "?" before any such line."""
    out = []
    module = "?"
    for line in text.splitlines():
        m = SUREFIRE_MODULE.search(line)
        if m:
            module = m.group(1)
            continue
        m = SUREFIRE_CLASS.search(line)
        if m:
            out.append((module, m.group(6), float(m.group(5).replace(",", "")), int(m.group(1))))
    return out


def percentile(values, p):
    """The p-th percentile (0..100) by linear interpolation between closest ranks; None for no values."""
    if not values:
        return None
    s = sorted(values)
    if len(s) == 1:
        return s[0]
    k = (len(s) - 1) * p / 100.0
    lo, hi = math.floor(k), math.ceil(k)
    return s[lo] + (s[hi] - s[lo]) * (k - lo)


def ts(iso):
    """Seconds since the epoch of a GitHub timestamp (2026-12-23T07:48:48Z)."""
    from datetime import datetime
    return datetime.strptime(iso, "%Y-%m-%dT%H:%M:%SZ").timestamp()


def job_times(job):
    """(queue seconds, wall seconds) of a job from the API, or None if it did not run."""
    if job.get("conclusion") in (None, "skipped") or not job.get("started_at") or not job.get("completed_at"):
        return None
    queue = max(0.0, ts(job["started_at"]) - ts(job["created_at"])) if job.get("created_at") else 0.0
    wall = max(0.0, ts(job["completed_at"]) - ts(job["started_at"]))
    return queue, wall


def shard_of(job_name):
    """The shard a job is ("rest" for "modules shard (rest)", "rest (Mac)" on the Mac), else the job name."""
    m = re.match(r"modules shard \((.+)\)( on Mac)?$", job_name)
    if m:
        return m.group(1) + (" (Mac)" if m.group(2) else "")
    return job_name


def summarize(runs):
    """Aggregates from the cached runs: {"jobs", "shards", "modules", "classes", "last", "runs", "n"}.

    runs: [{"id", "jobs": [api job dicts], "logs": {job id (str): log text}}]. Each value list holds one number per run
    (a class seen twice in one job's log, e.g. a re-run, counts once with the sum)."""
    jobs = defaultdict(lambda: {"queue": [], "wall": []})
    shards = defaultdict(list)
    modules = defaultdict(list)
    classes = defaultdict(list)          # (job family, module, class) -> seconds per run
    last = defaultdict(int)
    run_rows = []                         # (wall seconds from the run's creation to its last job's end, runner seconds, jobs)
    for run in runs:
        ended = []
        runner = 0.0
        first = None
        per_shard = defaultdict(float)
        per_module = defaultdict(float)
        per_class = defaultdict(float)
        for job in run["jobs"]:
            t = job_times(job)
            if t is None:
                continue
            name = job["name"]
            jobs[name]["queue"].append(t[0])
            jobs[name]["wall"].append(t[1])
            runner += t[1]
            created = ts(job["created_at"]) if job.get("created_at") else ts(job["started_at"])
            first = created if first is None else min(first, created)
            ended.append((ts(job["completed_at"]), name))
            log = run["logs"].get(str(job["id"]))
            if not log:
                continue
            family = shard_of(name)
            for module, cls, secs, _ in parse_surefire(log):
                per_shard[family] += secs
                per_module[(family, module)] += secs
                per_class[(family, module, cls)] += secs
        work = [e for e in ended if not AGGREGATORS.match(e[1])]
        if work:
            last[max(work)[1]] += 1
        if ended:
            run_rows.append((max(ended)[0] - first, runner, len(ended)))
        for k, v in per_shard.items():
            shards[k].append(v)
        for k, v in per_module.items():
            modules[k].append(v)
        for k, v in per_class.items():
            classes[k].append(v)
    return {"jobs": jobs, "shards": shards, "modules": modules, "classes": classes, "last": last, "runs": run_rows,
            "n": len(runs)}


def fmt(x):
    return "" if x is None else (f"{x:.0f}" if x >= 10 else f"{x:.1f}")


def report(agg, top=30, focus=("optimizer", "rest", "markov-sbn", "sbn-cli")):
    """The Markdown tables of the module docstring."""
    n = agg["n"]
    out = [f"Baseline over {n} green push Builds of main (seconds unless noted). p50/p90 over the runs a row ran in.", ""]
    rows = agg.get("runs") or []
    if rows:
        walls, runner, count = [r[0] for r in rows], [r[1] / 60 for r in rows], [r[2] for r in rows]
        out += ["### Runs", "", "| | p50 | p90 | min | max |", "|---|---|---|---|---|",
                f"| wall, first job queued to last job done (min) | {fmt(percentile(walls, 50) / 60)} | {fmt(percentile(walls, 90) / 60)} | "
                f"{fmt(min(walls) / 60)} | {fmt(max(walls) / 60)} |",
                f"| runner-minutes (sum of job wall times) | {fmt(percentile(runner, 50))} | {fmt(percentile(runner, 90))} | "
                f"{fmt(min(runner))} | {fmt(max(runner))} |",
                f"| jobs that ran | {fmt(percentile(count, 50))} | {fmt(percentile(count, 90))} | {min(count)} | {max(count)} |", ""]
    out += ["### Jobs", "", "\"last to finish\": how many runs this job ended last in, the aggregator jobs aside.", "",
            "| job | runs | wall p50 | wall p90 | queue p50 | queue p90 | runner-min p50 | last to finish |",
            "|---|---|---|---|---|---|---|---|"]
    for name, v in sorted(agg["jobs"].items(), key=lambda kv: -(percentile(kv[1]["wall"], 50) or 0)):
        out.append(f"| {name} | {len(v['wall'])} | {fmt(percentile(v['wall'], 50))} | {fmt(percentile(v['wall'], 90))} | "
                   f"{fmt(percentile(v['queue'], 50))} | {fmt(percentile(v['queue'], 90))} | "
                   f"{fmt((percentile(v['wall'], 50) or 0) / 60)} | {agg['last'].get(name, 0)} |")
    out += ["", "### Test time per shard (sum of its classes)", "", "| shard | runs | p50 | p90 | p90 - p50 |", "|---|---|---|---|---|"]
    for k, v in sorted(agg["shards"].items(), key=lambda kv: -(percentile(kv[1], 50) or 0)):
        p50, p90 = percentile(v, 50), percentile(v, 90)
        out.append(f"| {k} | {len(v)} | {fmt(p50)} | {fmt(p90)} | {fmt(p90 - p50)} |")
    out += ["", "### Test time per module", "", "| shard | module | runs | p50 | p90 |", "|---|---|---|---|---|"]
    for (shard, module), v in sorted(agg["modules"].items(), key=lambda kv: -(percentile(kv[1], 50) or 0)):
        out.append(f"| {shard} | {module} | {len(v)} | {fmt(percentile(v, 50))} | {fmt(percentile(v, 90))} |")
    out += ["", f"### The {top} slowest test classes (by p50)", "",
            "| class | module | shard | runs | p50 | p90 | max | p90 - p50 |", "|---|---|---|---|---|---|---|---|"]
    ranked = sorted(agg["classes"].items(), key=lambda kv: -(percentile(kv[1], 50) or 0))
    for (shard, module, cls), v in ranked[:top]:
        p50, p90 = percentile(v, 50), percentile(v, 90)
        out.append(f"| {cls.rsplit('.', 1)[-1]} | {module} | {shard} | {len(v)} | {fmt(p50)} | {fmt(p90)} | {fmt(max(v))} | {fmt(p90 - p50)} |")
    for shard in focus:
        # the shard as it is now: a class that ran in it in under half of its runs belongs to an older layout
        # (the MEBN Learning module ran in rest before it had shards of its own)
        runs_of_shard = len(agg["shards"].get(shard, []))
        rows = [(k, v) for k, v in ranked if k[0] == shard and 2 * len(v) >= runs_of_shard]
        if not rows:
            continue
        total = sum(percentile(v, 50) for _, v in rows)
        dropped = len([k for k, v in ranked if k[0] == shard and 2 * len(v) < runs_of_shard])
        out += ["", f"### What makes up shard {shard} (p50 sum of classes {fmt(total)} s)", ""]
        if dropped:
            out += [f"{dropped} class(es) that ran in this shard in under half of its {runs_of_shard} runs (an older layout) are left out.", ""]
        out += ["| class | module | runs | p50 | share | p90 - p50 |", "|---|---|---|---|---|---|"]
        for (_, module, cls), v in rows[:10]:
            p50, p90 = percentile(v, 50), percentile(v, 90)
            out.append(f"| {cls.rsplit('.', 1)[-1]} | {module} | {len(v)} | {fmt(p50)} | {100 * p50 / total:.0f}% | {fmt(p90 - p50)} |")
    return "\n".join(out) + "\n"


def write_csv(agg, path):
    """class,module,shard,runs,p50,p90,max for every class, slowest first."""
    with open(path, "w", encoding="utf-8") as f:
        f.write("class,module,shard,runs,p50,p90,max\n")
        for (shard, module, cls), v in sorted(agg["classes"].items(), key=lambda kv: -(percentile(kv[1], 50) or 0)):
            f.write(f"{cls},{module},{shard},{len(v)},{percentile(v, 50):.3f},{percentile(v, 90):.3f},{max(v):.3f}\n")


# --- GitHub (collect) ---

def gh_json(path):
    return json.loads(subprocess.run(["gh", "api", path], check=True, capture_output=True, text=True).stdout)


def gh_text(path):
    # job logs hold terminal colour codes, which gh refuses to print without this flag
    return subprocess.run(["gh", "api", path, "--allow-escape-sequences"], check=True, capture_output=True,
                          text=True, errors="replace").stdout


def collect(cache, runs):
    os.makedirs(cache, exist_ok=True)
    listing = gh_json(f"repos/{REPO}/actions/workflows/{WORKFLOW}/runs?branch=main&event=push&status=success&per_page={runs}")
    calls = 1
    for run in listing["workflow_runs"][:runs]:
        folder = os.path.join(cache, str(run["id"]))
        os.makedirs(folder, exist_ok=True)
        jobs_file = os.path.join(folder, "jobs.json")
        if not os.path.exists(jobs_file):
            jobs = gh_json(f"repos/{REPO}/actions/runs/{run['id']}/jobs?per_page=100")["jobs"]
            calls += 1
            with open(jobs_file, "w", encoding="utf-8") as f:
                json.dump({"run": {k: run[k] for k in ("id", "head_sha", "created_at", "updated_at")}, "jobs": jobs}, f)
        with open(jobs_file, encoding="utf-8") as f:
            jobs = json.load(f)["jobs"]
        for job in jobs:
            log_file = os.path.join(folder, f"{job['id']}.log")
            if job_times(job) is None or not TEST_JOBS.match(job["name"]) or os.path.exists(log_file):
                continue
            text = gh_text(f"repos/{REPO}/actions/jobs/{job['id']}/logs")
            calls += 1
            # keep only the lines report() reads: a shard's log is several MB
            keep = [line for line in text.splitlines() if SUREFIRE_MODULE.search(line) or SUREFIRE_CLASS.search(line)]
            with open(log_file, "w", encoding="utf-8") as f:
                f.write("\n".join(keep) + "\n")
    print(f"collect: {calls} gh call(s); cache {cache}", file=sys.stderr)


def load(cache, newest=None):
    """The cached runs, oldest first; with newest=N only the N newest (a later collect adds runs, never removes them)."""
    runs = []
    names = sorted((n for n in os.listdir(cache) if n.isdigit()), key=int) if os.path.isdir(cache) else []
    for name in names[-newest:] if newest else names:
        jobs_file = os.path.join(cache, name, "jobs.json")
        if not os.path.exists(jobs_file):
            continue
        with open(jobs_file, encoding="utf-8") as f:
            data = json.load(f)
        logs = {}
        for job in data["jobs"]:
            p = os.path.join(cache, name, f"{job['id']}.log")
            if os.path.exists(p):
                with open(p, encoding="utf-8") as f:
                    logs[str(job["id"])] = f.read()
        runs.append({"id": data["run"]["id"], "jobs": data["jobs"], "logs": logs})
    return runs


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="cmd", required=True)
    c = sub.add_parser("collect")
    c.add_argument("--runs", type=int, default=20)
    c.add_argument("--cache", default=".ci-baseline")
    r = sub.add_parser("report")
    r.add_argument("--cache", default=".ci-baseline")
    r.add_argument("--runs", type=int, default=20, help="report on the N newest runs in the cache")
    r.add_argument("--top", type=int, default=30)
    r.add_argument("--csv")
    a = ap.parse_args(argv)
    if a.cmd == "collect":
        collect(a.cache, a.runs)
        return 0
    runs = load(a.cache, a.runs)
    if not runs:
        print(f"no runs in {a.cache}: run collect first", file=sys.stderr)
        return 1
    agg = summarize(runs)
    sys.stdout.write(report(agg, a.top))
    if a.csv:
        write_csv(agg, a.csv)
    return 0


if __name__ == "__main__":
    sys.exit(main())
