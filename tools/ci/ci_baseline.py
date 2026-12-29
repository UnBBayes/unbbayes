#!/usr/bin/env python3
"""Baseline timings of the Build workflow on main: per job, per shard, per module and per test class (#2609, #1508).

    tools/ci/ci_baseline.py collect [--runs 20] [--cache DIR]   fetch the last N green Builds of main that ran the Linux tests
    tools/ci/ci_baseline.py report  [--cache DIR] [--runs 20] [--top 30] [--csv FILE]   Markdown tables of the N newest cached runs
    tools/ci/ci_baseline.py fetch RUN_ID --cache DIR            one run, whatever its branch, for time_guard.py; exit 3 when it ran no test job

`collect` asks GitHub through `gh api`: one call per 100 runs listed, one per run for its jobs, and one for all logs of the
run as a zip file (roughly 45 calls for 20 runs). Everything goes into the cache folder (default .ci-baseline,
git-ignored), and a run or log already there is never fetched again, so a second `collect` only reads what is new.

Which runs count: green Builds of main from a push, the nightly schedule, or the merge queue (`merge_group`, whose
branch is gh-readonly-queue/main/...), and of those only the runs in which a Linux modules shard ran. With the merge queue
on (#2678), most push Builds of main skip the Linux tests (only compat, route and the macOS jobs run, about 5 minutes):
those runs are cached as skip runs, so their jobs are never fetched again, and left out of the report. A merge-queue run
may test only the shards its change touches, so the "runs" column of a shard or class can be lower than the run count.

`report` reads only the cache:
- the runs: wall time, runner-minutes, the number of jobs, and how many came from each event;
- per job: wall time and queue time (p50, p90), runner-minutes (p50), and how often it was the last test job to finish;
- per shard and per module: the time of their test classes (p50, p90);
- the slowest test classes (p50, p90, max, and the spread p90 - p50, which says how much of a class's time is variance);
- for each of the biggest shards, the classes that make it up;
- with --csv: class,module,shard,runs,p50,p90,max for every class, for step 4's per-class timeouts (#2611);
- with --json: the baseline of the time-budget guard (#2686): p50 and p90 per job and per test class, and of the run.

Class times are surefire's "Time elapsed" per class, read from the job logs, as tests on GitHub's runners report it. A
class run in two jobs (the core's tests run in build, headless and newer-java) is kept per job.
"""
import argparse
import csv
import io
import json
import math
import os
import re
import subprocess
import sys
import threading
import zipfile
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

REPO = "UnBBayes/unbbayes"
WORKFLOW = "build.yml"
# jobs whose logs hold surefire lines: the others (select, route, the aggregators, launchers) run no Java tests
TEST_JOBS = re.compile(r"^(build|headless|newer-java|modules shard|learning-macos|plugins)\b")
# runs whose Linux tests ran: a modules shard on ubuntu (the Mac pilot's shards end in " on Mac")
LINUX_SHARD = re.compile(r"^modules shard \(.+\)$")
# the events whose green Builds of main count, and the branch each runs on
EVENTS = {"push": "main", "schedule": "main", "merge_group": "gh-readonly-queue/main/"}

SUREFIRE_MODULE = re.compile(r"--- surefire:[^ ]+:test \([^)]*\) @ (\S+) ---")
# A program that prints at the same moment can put its message right behind the class ("...PageTestERROR: Can't use ..."): not part of it.
SUREFIRE_CLASS = re.compile(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+), "
                            r"Time elapsed: ([0-9.,]+) s(?: <<< [A-Z]+!)? -{1,2} in (\S+?)(?:[A-Z]{4,}:\S*)?(?:\s|$)")


# what says that the lines of several modules are mixed: Maven's own line for `mvn -T`, or the line of build.yml's step that
# tests one module beside the others in a second command (#3628). The log also holds the step's script, with "$BESIDE" there
PARALLEL_BUILD = re.compile(r"Using the MultiThreadedBuilder implementation|Tested side by side: [a-z]")
# the file of a whole job in the zip of a run's logs: "4_modules shard (rest).txt" (the folders hold the same, step by step)
ZIP_JOB = re.compile(r"^-?\d+_(.+)\.txt$")
_INDEX = None


def module_index(root=None):
    """{test class name: artifactId} for the test classes under modules/, read from the source tree; a class name
    that two modules have maps to "?".

    For a job that tests several modules at a time (`mvn -T`, the rest shard since #2617): its log interleaves the
    modules, so the line before a class no longer says which module it ran in."""
    root = Path(root) if root else Path(__file__).resolve().parents[2] / "modules"
    index = {}
    for pom in sorted(root.glob("**/pom.xml")):
        tests = pom.parent / "src" / "test" / "java"
        if "target" in pom.parts or not tests.is_dir():
            continue
        text = re.sub(r"(?s)<parent>.*?</parent>", "", pom.read_text(encoding="utf-8", errors="replace"))
        m = re.search(r"<artifactId>\s*([^<\s]+)\s*</artifactId>", text)
        if not m:
            continue
        for src in tests.rglob("*.java"):
            cls = ".".join(src.relative_to(tests).with_suffix("").parts)
            index[cls] = "?" if index.get(cls, m.group(1)) != m.group(1) else m.group(1)
    return index


def parse_surefire(text, index=None):
    """[(module, class, seconds, tests)] for every test class a job log reports, in log order.

    The module is the artifactId of the surefire execution the class ran under (`--- surefire:...:test ... @ id ---`);
    "?" before any such line. In the log of a parallel build (`mvn -T`, or two commands side by side) that line is no
    guide, so from the first PARALLEL_BUILD line on the module comes from `index` (module_index(); the source tree's by default),
    "?" for a class it does not know."""
    out = []
    module = "?"
    parallel = False
    for line in text.splitlines():
        if PARALLEL_BUILD.search(line):
            parallel = True
            if index is None:
                global _INDEX
                if _INDEX is None:
                    _INDEX = module_index()
                index = _INDEX
            continue
        m = SUREFIRE_MODULE.search(line)
        if m:
            module = m.group(1)
            continue
        m = SUREFIRE_CLASS.search(line)
        if m:
            cls = m.group(6)
            out.append((index.get(cls, "?") if parallel else module, cls, float(m.group(5).replace(",", "")), int(m.group(1))))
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
        # "last to finish" among the test jobs: the aggregators only wait for the others, and a new one must not skew it
        work = [e for e in ended if TEST_JOBS.match(e[1])]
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
    events = defaultdict(int)
    for run in runs:
        events[run.get("event") or "push"] += 1
    return {"jobs": jobs, "shards": shards, "modules": modules, "classes": classes, "last": last, "runs": run_rows,
            "events": dict(events), "n": len(runs)}


def fmt(x):
    return "" if x is None else (f"{x:.0f}" if x >= 10 else f"{x:.1f}")


def report(agg, top=30, focus=("optimizer", "rest", "markov-sbn", "sbn-cli")):
    """The Markdown tables of the module docstring."""
    n = agg["n"]
    events = ", ".join(f"{k} {v}" for k, v in sorted((agg.get("events") or {}).items()))
    out = [f"Baseline over {n} green Builds of main that ran the Linux tests ({events}; seconds unless noted). "
           "p50/p90 over the runs a row ran in.", ""]
    rows = agg.get("runs") or []
    if rows:
        walls, runner, count = [r[0] for r in rows], [r[1] / 60 for r in rows], [r[2] for r in rows]
        out += ["### Runs", "", "| | p50 | p90 | min | max |", "|---|---|---|---|---|",
                f"| wall, first job queued to last job done (min) | {fmt(percentile(walls, 50) / 60)} | {fmt(percentile(walls, 90) / 60)} | "
                f"{fmt(min(walls) / 60)} | {fmt(max(walls) / 60)} |",
                f"| runner-minutes (sum of job wall times) | {fmt(percentile(runner, 50))} | {fmt(percentile(runner, 90))} | "
                f"{fmt(min(runner))} | {fmt(max(runner))} |",
                f"| jobs that ran | {fmt(percentile(count, 50))} | {fmt(percentile(count, 90))} | {min(count)} | {max(count)} |", ""]
    out += ["### Jobs", "", "\"last to finish\": how many runs this job was the last test job to end in.", "",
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
    # csv.writer, not an f-string: a shard name can hold a comma ("newer-java (25, 27)"), and unquoted it gave those rows
    # 8 fields under a 7-column header, which misaligned every reader (302 rows of a 4-run report)
    with open(path, "w", encoding="utf-8", newline="") as f:
        out = csv.writer(f, lineterminator="\n")
        out.writerow(["class", "module", "shard", "runs", "p50", "p90", "max"])
        for (shard, module, cls), v in sorted(agg["classes"].items(), key=lambda kv: -(percentile(kv[1], 50) or 0)):
            out.writerow([cls, module, shard, len(v), f"{percentile(v, 50):.3f}", f"{percentile(v, 90):.3f}", f"{max(v):.3f}"])


def baseline(agg):
    """The timing baseline as one JSON-ready dict, for the time-budget guard (#2686, time_guard.py).

    {"runs": N, "wall": {"p50", "p90"}, "runner_minutes": {"p50"},
     "jobs": {job name: {"n", "p50", "p90"}}, "classes": {"shard|module|class": {"n", "p50", "p90"}}}; seconds, rounded
    to the millisecond. "n" is the number of runs the job or class was seen in, which the guard needs: a p90 over two
    runs is not a p90."""
    def stats(v):
        return {"n": len(v), "p50": round(percentile(v, 50), 3), "p90": round(percentile(v, 90), 3)}
    walls = [r[0] for r in agg["runs"]]
    return {
        "runs": agg["n"],
        "wall": {"p50": round(percentile(walls, 50), 3), "p90": round(percentile(walls, 90), 3)} if walls else None,
        "runner_minutes": {"p50": round(percentile([r[1] for r in agg["runs"]], 50) / 60, 1)} if walls else None,
        "jobs": {name: stats(v["wall"]) for name, v in sorted(agg["jobs"].items()) if v["wall"]},
        "classes": {"|".join(k): stats(v) for k, v in sorted(agg["classes"].items()) if v},
    }


# --- GitHub (collect) ---

AT_A_TIME = 6         # calls side by side in newest()
CALL_SECONDS = 180    # the longest that one call may take; a job log or a run's logs come in about 10 s


class GivenUp(Exception):
    """A call that didn't start, because newest() gives up."""


class Calls:
    """The `gh` calls of all threads. stop() ends those that run and lets no new one start, so that a time limit in the main thread ends the
    whole program: Python waits for its threads before it ends, and a thread waits for its call."""

    def __init__(self):
        self.lock, self.running, self.stopped = threading.Lock(), set(), False

    def run(self, args, stdout=subprocess.PIPE):
        """What `gh <args>` writes, as bytes; to the file `stdout` when one is given."""
        cmd = ["gh", *args]
        with self.lock:
            if self.stopped:
                raise GivenUp(" ".join(cmd))
            call = subprocess.Popen(cmd, stdout=stdout, stderr=subprocess.PIPE)
            self.running.add(call)
        try:
            out, err = call.communicate(timeout=CALL_SECONDS)
        except BaseException:        # also the time limit, when the main thread is the one that waits here
            call.kill()
            call.communicate()
            raise
        finally:
            with self.lock:
                self.running.discard(call)
        if call.returncode:
            raise subprocess.CalledProcessError(call.returncode, cmd, out, err)
        return out

    def stop(self):
        with self.lock:
            self.stopped = True
            for call in self.running:
                call.kill()

    def go_on(self):
        with self.lock:
            self.stopped = False


CALLS = Calls()


def gh_json(path):
    return json.loads(CALLS.run(["api", path]))


def gh_text(path):
    # job logs hold terminal colour codes, which gh refuses to print without this flag
    return CALLS.run(["api", path, "--allow-escape-sequences"]).decode("utf-8", "replace")


def gh_file(path, target):
    """Saves the answer to a call that returns a file (GitHub redirects to it). Tries twice: GitHub now and then cuts off a run's logs."""
    for last in (False, True):
        try:
            with open(target, "wb") as f:
                CALLS.run(["api", path], stdout=f)
            return
        except subprocess.CalledProcessError:
            if last:
                raise


def kept(lines):
    """The lines of a log that parse_surefire reads: a shard's log is several MB. The line that says "this build tests
    several modules at a time" is one of them: without it every class of such a shard lands in the wrong module."""
    return "".join(x.rstrip("\r\n") + "\n" for x in lines
                   if PARALLEL_BUILD.search(x) or SUREFIRE_MODULE.search(x) or SUREFIRE_CLASS.search(x))


def save_logs(run_id, jobs, folder):
    """Writes <job id>.log for every test job of the run that ran and has none yet. Returns the number of calls: one for all
    logs together, and one more for a job the zip doesn't hold under its name."""
    want = {job["id"]: job["name"] for job in jobs if job_times(job) is not None and TEST_JOBS.match(job["name"])
            and not os.path.exists(os.path.join(folder, f"{job['id']}.log"))}
    if not want:
        return 0
    path, texts = os.path.join(folder, "logs.zip"), {}
    gh_file(f"repos/{REPO}/actions/runs/{run_id}/logs", path)
    with zipfile.ZipFile(path) as z:
        for entry in z.namelist():
            m = ZIP_JOB.match(entry)
            if m and m.group(1) in want.values():
                with z.open(entry) as f:
                    texts[m.group(1)] = kept(io.TextIOWrapper(f, encoding="utf-8", errors="replace"))
    os.remove(path)
    calls = 1
    for job_id, name in want.items():
        if name not in texts:
            texts[name] = kept(gh_text(f"repos/{REPO}/actions/jobs/{job_id}/logs").splitlines())
            calls += 1
        with open(os.path.join(folder, f"{job_id}.log"), "w", encoding="utf-8") as f:
            f.write(texts[name])
    return calls


def fetch(run_id, folder):
    """One run's jobs and logs in the cache's layout, for time_guard.py. False when none of its test jobs ran."""
    jobs, _ = all_jobs(run_id)
    created = gh_json(f"repos/{REPO}/actions/runs/{run_id}")["created_at"]
    os.makedirs(folder, exist_ok=True)
    with open(os.path.join(folder, "jobs.json"), "w", encoding="utf-8") as f:
        json.dump({"run": {"id": run_id, "created_at": created}, "jobs": jobs}, f)
    if not any(job_times(j) is not None and TEST_JOBS.match(j["name"]) for j in jobs):
        return False
    save_logs(run_id, jobs, folder)
    return True


def counts(run):
    """Whether a listed run (an API workflow run dict) is a green Build of main from an event that counts."""
    want = EVENTS.get(run.get("event"))
    branch = run.get("head_branch") or ""
    return run.get("conclusion") == "success" and want is not None and (
        branch.startswith(want) if want.endswith("/") else branch == want)


def newest(run_folder, shards, cache, n=10, look_back=60):
    """Main's newest green merge queue Builds that ended before the run in `run_folder` started, for the guard's second look
    (time_guard.py): `n` that ran tests, and further back until each of `shards` has run in `n` of them, at most `look_back`
    Builds. Each is saved in the cache's layout; returns their folders, oldest first.

    A pull request's Build contains main as it was when the run was created, and what a queue Build tested is on main when it
    ends. A Build that is run again still tests that same main, so the time is the run's own, not that of the newest attempt's jobs."""
    with open(os.path.join(run_folder, "jobs.json"), encoding="utf-8") as f:
        start = json.load(f)["run"]["created_at"]
    listing = gh_json(f"repos/{REPO}/actions/workflows/{WORKFLOW}/runs?event=merge_group&status=success&per_page=100"
                      f"&created=%3C%3D{start}")["workflow_runs"]
    before = sorted((r for r in listing if counts(r) and r["updated_at"] <= start), key=lambda r: r["updated_at"], reverse=True)
    picked, have = [], {s: 0 for s in shards}
    # Side by side: one after the other, ten logs took 95 s and 60 lists of jobs 48 s, so the guard ran out of its 120 s in 44 of
    # 72 checks (2026-12-29, #3624). The choice stays the same, because the lists are looked at in their order.
    pool, done = ThreadPoolExecutor(AT_A_TIME), False
    try:
        saving = []
        for i in range(0, len(before[:look_back]), AT_A_TIME):
            block = before[:look_back][i:i + AT_A_TIME]
            if len(picked) >= n and all(v >= n for v in have.values()):
                break
            for run, (jobs, _) in zip(block, pool.map(all_jobs, [r["id"] for r in block])):
                if len(picked) >= n and all(v >= n for v in have.values()):
                    break
                ran = {shard_of(j["name"]) for j in jobs if job_times(j) is not None}
                wanted = [s for s in have if s in ran and have[s] < n]
                if not any(TEST_JOBS.match(j["name"]) and job_times(j) is not None for j in jobs) or (len(picked) >= n and not wanted):
                    continue
                folder = os.path.join(cache, str(run["id"]))
                os.makedirs(folder, exist_ok=True)
                with open(os.path.join(folder, "jobs.json"), "w", encoding="utf-8") as f:
                    json.dump({"run": {"id": run["id"]}, "jobs": jobs}, f)
                saving.append(pool.submit(save_logs, run["id"], jobs, folder))
                picked.append(folder)
                for s in wanted:
                    have[s] += 1
        for saved in saving:
            saved.result()      # an error in a thread is an error here
        done = True
    finally:
        if not done:            # an error, or the guard's time limit: end the calls that run, or their threads keep the program alive
            CALLS.stop()
        pool.shutdown(cancel_futures=True)
        CALLS.go_on()
    return picked[::-1]


def ran_linux_tests(jobs):
    """Whether a Linux modules shard ran in a run (not skipped): false for the skip runs of the merge queue."""
    return any(LINUX_SHARD.match(j["name"]) and job_times(j) is not None for j in jobs)


def all_jobs(run_id):
    """Every job of a run, page by page (a run with more than 100 jobs needs more than one), and the calls it took."""
    jobs, page = [], 1
    while True:
        got = gh_json(f"repos/{REPO}/actions/runs/{run_id}/jobs?per_page=100&page={page}")
        jobs += got["jobs"]
        if not got["jobs"] or len(jobs) >= got.get("total_count", len(jobs)):
            return jobs, page
        page += 1


def collect(cache, runs, max_pages=10):
    """Caches the newest `runs` green Builds of main that ran the Linux tests (see the module docstring)."""
    os.makedirs(cache, exist_ok=True)
    calls = done = 0
    seen = set()                          # a run that starts meanwhile moves the list, and the last of a page comes again
    for page in range(1, max_pages + 1):
        listing = gh_json(f"repos/{REPO}/actions/workflows/{WORKFLOW}/runs?status=success&per_page=100&page={page}")
        calls += 1
        for run in listing["workflow_runs"]:
            if run["id"] in seen or not counts(run):
                continue
            seen.add(run["id"])
            folder = os.path.join(cache, str(run["id"]))
            jobs_file = os.path.join(folder, "jobs.json")
            if not os.path.exists(jobs_file):
                jobs, n = all_jobs(run["id"])
                calls += n
                os.makedirs(folder, exist_ok=True)
                with open(jobs_file, "w", encoding="utf-8") as f:
                    json.dump({"run": {k: run.get(k) for k in ("id", "event", "head_branch", "head_sha", "created_at", "updated_at")},
                               "jobs": jobs}, f)
            with open(jobs_file, encoding="utf-8") as f:
                jobs = json.load(f)["jobs"]
            if not ran_linux_tests(jobs):
                continue                  # a skip run: its job list stays cached so it is not fetched again
            calls += save_logs(run["id"], jobs, folder)
            done += 1
            if done >= runs:
                print(f"collect: {done} run(s), {calls} gh call(s); cache {cache}", file=sys.stderr)
                return done
        if len(listing["workflow_runs"]) < 100:
            break
    print(f"collect: only {done} of {runs} run(s) found, {calls} gh call(s); cache {cache}", file=sys.stderr)
    return done


def load(cache, newest=None):
    """The cached runs that ran the Linux tests, oldest first; with newest=N only the N newest of them (a later collect
    adds runs, never removes them). Skip runs are in the cache too, as job lists, and are left out here."""
    runs = []
    names = sorted((n for n in os.listdir(cache) if n.isdigit()), key=int) if os.path.isdir(cache) else []
    for name in reversed(names):
        if newest and len(runs) >= newest:
            break
        jobs_file = os.path.join(cache, name, "jobs.json")
        if not os.path.exists(jobs_file):
            continue
        with open(jobs_file, encoding="utf-8") as f:
            data = json.load(f)
        if not ran_linux_tests(data["jobs"]):
            continue
        logs = {}
        for job in data["jobs"]:
            p = os.path.join(cache, name, f"{job['id']}.log")
            if os.path.exists(p):
                with open(p, encoding="utf-8") as f:
                    logs[str(job["id"])] = f.read()
        runs.append({"id": data["run"]["id"], "event": data["run"].get("event") or "push", "jobs": data["jobs"], "logs": logs})
    return runs[::-1]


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
    r.add_argument("--json", help="also write the baseline the time-budget guard reads (time_guard.py, #2686)")
    o = sub.add_parser("fetch")
    o.add_argument("run_id", type=int)
    o.add_argument("--cache", required=True, help="folder for this run's jobs.json and logs")
    a = ap.parse_args(argv)
    if a.cmd == "fetch":
        return 0 if fetch(a.run_id, a.cache) else 3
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
    if a.json:
        with open(a.json, "w", encoding="utf-8") as f:
            json.dump(baseline(agg), f, indent=1, sort_keys=True)
            f.write("\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
