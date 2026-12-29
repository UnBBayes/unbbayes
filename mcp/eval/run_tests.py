#!/usr/bin/env python3
"""Runs every Python test of the evaluation (mcp/eval and mcp/eval/r1), and fails on a skip it does not know (#3697).

A skipped test counts as passed for unittest. The tests of the analyses of H1 and H2 skip themselves when numpy or scipy is
missing, so a green run could mean that nobody tested them. Here a test may be skipped only for a reason in ALLOWED_SKIPS: a
tool that CI does not have. Any other reason fails the run, also one that a later test brings.

Each test file runs in a process of its own, several at once, the slowest first.

    python3 mcp/eval/run_tests.py             # all files
    python3 mcp/eval/run_tests.py --jobs 2
"""
import argparse
import concurrent.futures
import json
import os
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
FOLDERS = (HERE, HERE / "r1")
# Words of the skip reasons that are fine: the tests that need these run on the Macs of the authors and reviewers.
ALLOWED_SKIPS = ("needs java", "needs pgmpy", "needs problog", "needs sandbox-exec")
# These take over half a minute each; started first, they do not hold up the end of the run.
SLOW = ("test_t1_generate", "test_analysis_h1", "test_analysis_h2", "test_power")
MARK = "run_tests-result "
FILE_SECONDS = 480      # a test file that takes longer is stopped and named, before the CI job's own limit hides which one it was
# numpy's Linux build starts one thread per processor in every process: with several files at once they fight over the
# processors, and the first CI run did not end in 15 minutes. The matrices here are small, so one thread is enough.
ONE_THREAD = {"OPENBLAS_NUM_THREADS": "1", "OMP_NUM_THREADS": "1"}

# Runs one test file and prints what happened as one JSON line after MARK.
CHILD = """
import json, sys, unittest
sys.path.insert(0, ".")
result = unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromName(sys.argv[1]))
print(%r + json.dumps({"ran": result.testsRun, "ok": result.wasSuccessful(),
                       "skipped": [[str(test), reason] for test, reason in result.skipped]}))
""" % MARK


def allowed(reason):
    return reason.lower().startswith(ALLOWED_SKIPS)


def problems(outcome):
    """Why a test file's outcome (the child's JSON, or None when it printed none) is not fine; an empty list when it is."""
    if outcome is None:
        return ["the test process ended without a result"]
    found = [] if outcome["ok"] else ["a test failed"]
    if not outcome["ran"]:
        found.append("no test ran")
    return found + ["skipped, and CI must run it: %s (%s)" % (test, reason)
                    for test, reason in outcome["skipped"] if not allowed(reason)]


def run_file(path, limit=FILE_SECONDS):
    """Runs one test file in its folder: (path, outcome or None, its output, seconds)."""
    started = time.time()
    try:
        done = subprocess.run([sys.executable, "-c", CHILD, path.stem], cwd=path.parent, text=True,
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=limit, env={**os.environ, **ONE_THREAD})
    except subprocess.TimeoutExpired as e:
        said = e.stdout.decode(errors="replace") if isinstance(e.stdout, bytes) else e.stdout or ""
        return path, None, said + "\nstopped after %g seconds" % limit, time.time() - started
    lines = done.stdout.splitlines()
    marked = [line for line in lines if line.startswith(MARK)]
    outcome = json.loads(marked[-1][len(MARK):]) if marked and done.returncode == 0 else None
    return path, outcome, "\n".join(line for line in lines if not line.startswith(MARK)), time.time() - started


def test_files(folders=FOLDERS):
    files = [path for folder in folders for path in sorted(Path(folder).glob("test_*.py"))]
    return sorted(files, key=lambda path: path.stem not in SLOW)


def main(argv=None, folders=FOLDERS):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--jobs", type=int, default=os.cpu_count() or 1, help="test files at once (default: the processors)")
    args = parser.parse_args(argv)
    failed = ran = skipped = 0
    with concurrent.futures.ThreadPoolExecutor(max(1, args.jobs)) as pool:
        for run in concurrent.futures.as_completed([pool.submit(run_file, path) for path in test_files(folders)]):
            path, outcome, output, seconds = run.result()
            found = problems(outcome)
            ran += outcome["ran"] if outcome else 0
            skipped += len(outcome["skipped"]) if outcome else 0
            print("%-4s %-26s %6.1f s  %3d tests, %d skipped" % (
                "FAIL" if found else "ok", path.stem, seconds, outcome["ran"] if outcome else 0,
                len(outcome["skipped"]) if outcome else 0), flush=True)
            if found:
                failed += 1
                print(output)
                for problem in found:
                    print("     " + problem, flush=True)
    print("%d tests, %d skipped, %d files failed" % (ran, skipped, failed))
    return 1 if failed or not ran else 0


if __name__ == "__main__":
    sys.exit(main())
