#!/usr/bin/env python3
"""Write the class-timeout budgets from the CI baseline of test class times (UnBBayes#2611).

The class-timeout agent (tools/ci/class-timeout-agent) stops a test class that runs past its
budget. This script turns the baseline that Org · tools measures from the last main runs (one row
per test class: ``class,job,samples,tests,p50_s,p90_s,max_s``, seconds; the older
names ``runs`` and ``p90`` are read too) into the agent's budgets file:

    class.<fully.qualified.Class>=<seconds>

with ``seconds = max(floor, ceil(k * p90))``. A class seen in several jobs (a module split across
shards) keeps its largest p90. Classes with fewer than ``--min-runs`` runs are left out, so they get
the agent's floor. The header records the source, k, the floor and the date, so a reviewer can tell
how the numbers were made.

Run: python3 tools/ci/class_timeouts.py BASELINE.csv [--k 3] [--floor 900] [--min-runs 3] [--p90 CLASS=S]
         [-o tools/ci/class-timeouts.properties]
Test: python3 -m unittest tools/ci/test_class_timeouts.py
"""
import argparse
import csv
import datetime
import math
import pathlib
import sys

DEFAULT_OUT = pathlib.Path(__file__).resolve().parent / "class-timeouts.properties"


def _field(row, *names):
    """Return the first of the columns ``names`` the row has (the baseline's names changed once)."""
    for n in names:
        if row.get(n) not in (None, ""):
            return row[n]
    raise KeyError(names[0])


def _rows(f):
    """Yield the CSV's rows as dicts, mending rows whose job or shard name held an unquoted comma.

    ci_baseline.py writes names such as ``newer-java (25, 27)`` without quotes, so such a row has
    more fields than the header. The extra fields belong to that name column: every column to its
    right is read from the end of the row instead.
    """
    reader = csv.reader(f)
    header = next(reader, None)
    if header is None:
        return
    text = next((i for i, h in enumerate(header) if h in ("shard", "job")), None)
    for fields in reader:
        extra = len(fields) - len(header)
        if extra > 0 and text is not None:
            fields = fields[:text] + [",".join(fields[text:text + extra + 1])] + fields[text + extra + 1:]
        yield dict(zip(header, fields))


def read_baseline(path):
    """Return {class: (p90, runs)} from the baseline CSV, keeping each class's largest p90.

    Rows with a missing or unparseable p90 or runs are skipped with a warning on stderr.
    """
    out = {}
    with open(path, newline="") as f:
        for row in _rows(f):
            name = (row.get("class") or "").strip()
            try:
                p90 = float(_field(row, "p90", "p90_s"))
                runs = int(float(_field(row, "runs", "samples")))
            except (KeyError, TypeError, ValueError):
                print(f"class_timeouts: skipping row without a number: {row}", file=sys.stderr)
                continue
            if not name:
                continue
            old = out.get(name)
            if old is None or p90 > old[0]:
                out[name] = (p90, max(runs, old[1]) if old else runs)
            else:
                out[name] = (old[0], max(runs, old[1]))
    return out


def budgets(baseline, k, floor, min_runs):
    """Return {class: seconds} for the classes with at least ``min_runs`` runs."""
    return {
        name: max(int(math.ceil(floor)), int(math.ceil(k * p90)))
        for name, (p90, runs) in baseline.items()
        if runs >= min_runs
    }


def apply_overrides(baseline, overrides):
    """Replace the p90 of classes whose baseline row is known to be stale (``CLASS=SECONDS``).

    An override counts as enough runs: its class always gets a budget.
    """
    out = dict(baseline)
    for item in overrides:
        name, sep, secs = item.partition("=")
        if not sep or not name.strip():
            raise ValueError(f"--p90 wants CLASS=SECONDS, got {item!r}")
        out[name.strip()] = (float(secs), 10**9)
    return out


def render(table, source, k, floor, min_runs, today=None, overrides=()):
    """Return the budgets file text, sorted by class name, with its provenance header."""
    today = today or datetime.date.today().isoformat()
    lines = [
        "# Class-timeout budgets for tools/ci/class-timeout-agent (UnBBayes#2611). Generated; do not edit by hand.",
        f"# Source: {source}",
        f"# Rule: seconds = max(floor, ceil(k * p90)), k = {k:g}, floor = {floor:g} s; classes with fewer than",
        f"#       {min_runs} runs are left out and get the agent's floor. Generated {today} by tools/ci/class_timeouts.py.",
        "# The agent multiplies every value by unbbayes.test.timeout.scale (default 1.0).",
    ]
    lines += [f"# p90 override (baseline row stale): {o}" for o in overrides]
    lines += [f"class.{name}={table[name]}" for name in sorted(table)]
    return "\n".join(lines) + "\n"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("baseline", help="CSV with class, job, samples (or runs) and p90_s (or p90), in seconds")
    ap.add_argument("--k", type=float, default=3.0, help="multiple of p90 (default 3)")
    ap.add_argument("--floor", type=float, default=900.0, help="smallest budget in seconds (default 900)")
    ap.add_argument("--min-runs", type=int, default=3, help="runs a class needs to get its own budget (default 3)")
    ap.add_argument("-o", "--out", default=str(DEFAULT_OUT), help="output file (default tools/ci/class-timeouts.properties)")
    ap.add_argument("--p90", action="append", default=[], metavar="CLASS=SECONDS",
                    help="use this p90 for a class whose baseline row is stale (repeatable)")
    ap.add_argument("--source", help="text for the Source line (default: the baseline's file name)")
    a = ap.parse_args(argv)
    if a.k <= 0 or a.floor <= 0 or a.min_runs < 1:
        ap.error("--k and --floor must be positive and --min-runs at least 1")
    try:
        baseline = apply_overrides(read_baseline(a.baseline), a.p90)
    except ValueError as e:
        ap.error(str(e))
    table = budgets(baseline, a.k, a.floor, a.min_runs)
    text = render(table, a.source or pathlib.Path(a.baseline).name, a.k, a.floor, a.min_runs, overrides=a.p90)
    pathlib.Path(a.out).write_text(text)
    print(f"class_timeouts: wrote {len(table)} budgets to {a.out}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
