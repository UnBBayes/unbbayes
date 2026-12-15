"""The H6 report's realised related instances and its table of means with the tests' weighting (W6, #1824).

This module only *reads* ``records.jsonl``, ``worlds.jsonl`` and ``run.json`` of ``measure h6a`` (``h6b`` writes the same
records). It runs no learner and no generator, and no module of the five commands imports it. Use it as::

    python -m mebn_learning.h6_report H6_RUN_DIR [--out FILE] [--csv FILE] [--resamples N]

* Section 2.1: "H6 is analysed against the realised numbers". The report gives, for each world (the training world and the
  four test worlds), the related instances the generator really produced: per relation (``--csv``, one line per theory,
  world and relation) and in summary (all relations; the planted to-many parents).
* Ruling R3: the tests average the excess log-loss as the mean per theory over the families the test names, then the mean
  over theories. The ``report.md`` of the run pools the families, and stays as it is. The table here gives the mean the
  tests use, with its 95% interval (theories are the clusters), next to the pooled mean.
"""

from __future__ import annotations

import argparse
import csv
import json
from collections import defaultdict
from pathlib import Path

import numpy as np

from . import bootstrap as bs
from .seeds import SeedPlan

FAN_INS = (1, 3, 6, 12)
WORLDS = ("train", "test1", "test3", "test6", "test12")
SEED_OFFSET = (
    300  # the primary tests of confirm.py use offsets up to 201 of the stream bootstrap/H6; the tables start above them
)


def read_run(run_dir: Path) -> tuple[SeedPlan, dict, list[dict], list[dict]]:
    """``(seed plan, run.json, family records, world records)`` of a run of ``measure h6a``."""
    run = json.loads((run_dir / "run.json").read_text())
    plan = SeedPlan(commit=run["commit"], dev_seed0=run["dev_seed0"])
    families = [json.loads(line) for line in (run_dir / "records.jsonl").read_text().splitlines()]
    worlds = [json.loads(line) for line in (run_dir / "worlds.jsonl").read_text().splitlines()]
    return plan, run, [r for r in families if "ex_a0" in r], worlds


def _by_theory(rows: list[dict]) -> list[list[dict]]:
    by: dict[int, list[dict]] = defaultdict(list)
    for r in rows:
        by[r["seed"]].append(r)
    return [by[s] for s in sorted(by)]


def _fmt(iv: bs.Interval, d: int = 4, sign: bool = False) -> str:
    s = "+" if sign else ""
    return f"{iv.point:{s}.{d}f} [{iv.lo:{s}.{d}f}, {iv.hi:{s}.{d}f}]"


def means_table(families: list[dict], boot: int, resamples: int) -> list[str]:
    """Mean excess log-loss (nats) by fan-in, weighted as the tests are (R3), with the pooled mean beside it."""
    th = _by_theory(families)
    out = [
        "### Mean excess log-loss (nats) by fan-in, weighted as the tests are (R3)",
        "",
        (
            "Per theory the mean over its families with a to-many parent, then the mean over theories (theories are the clusters;"
            ' 95% percentile interval). "Pooled" is the mean over all families, as `report.md` gives it; it weights a theory'
            " by its number of families."
        ),
        "",
        "| fan-in | A0 | ONE | ONE minus A0 | A0 pooled | ONE pooled |",
        "|---|---|---|---|---|---|",
    ]
    for i, k in enumerate(FAN_INS):
        per = np.array(
            [[np.mean([r["ex_a0"][str(k)] for r in t]), np.mean([r["ex_one"][str(k)] for r in t])] for t in th], float
        )
        seed = boot + SEED_OFFSET + i
        a0 = bs.cluster_bootstrap(per[:, [0]], bs.mean_stat, seed, resamples)
        one = bs.cluster_bootstrap(per[:, [1]], bs.mean_stat, seed, resamples)
        diff = bs.cluster_bootstrap(per[:, [1]] - per[:, [0]], bs.mean_stat, seed, resamples)
        pooled = [np.mean([r[f"ex_{a}"][str(k)] for r in families]) for a in ("a0", "one")]
        out.append(f"| {k} | {_fmt(a0)} | {_fmt(one)} | {_fmt(diff, 4, True)} | {pooled[0]:.4f} | {pooled[1]:.4f} |")
    return out


def related_tables(families: list[dict], worlds: list[dict]) -> list[str]:
    """The realised related instances of each world, in summary: all relations, and the planted to-many parents."""
    rel: dict[str, list[dict]] = defaultdict(list)
    for w in worlds:
        rel[w["world"]].extend(w["stats"].values())
    out = [
        "### Realised related instances per world",
        "",
        (
            "All relations of all theories, as the generator produced them in each world: the mean over relations of the mean"
            " related instances per source entity, the smallest and largest count seen anywhere, and the mean share of entities with"
            " none. One line per relation of each world: the `--csv` file."
        ),
        "",
        "| world | relations | mean related instances | smallest | largest | mean share with none |",
        "|---|---|---|---|---|---|",
    ]
    for w in WORLDS:
        s = rel.get(w, [])
        if s:
            out.append(
                f"| {w} | {len(s)} | {np.mean([x['mean_related'] for x in s]):.2f} | {min(x['min'] for x in s)} | "
                f"{max(x['max'] for x in s)} | {np.mean([x['share_zero'] for x in s]):.4f} |"
            )
    planted: dict[str, list[float]] = defaultdict(list)
    for r in families:
        for p in r.get("planted_parents", []):
            for w, v in p["mean_related"].items():
                planted[w].append(v)
    out += [
        "",
        "### Realised related instances of the planted to-many parents",
        "",
        (
            "For each planted to-many parent of the families in the table above, the mean number of related instances"
            " its slot reaches in each world. The test worlds are built for fan-in 1, 3, 6 and 12."
        ),
        "",
        "| world | planted parents | mean | smallest | largest |",
        "|---|---|---|---|---|",
    ]
    for w in WORLDS:
        v = planted.get(w, [])
        if v:
            out.append(f"| {w} | {len(v)} | {np.mean(v):.2f} | {min(v):.2f} | {max(v):.2f} |")
    return out


def write_csv(worlds: list[dict], path: Path) -> int:
    """One line per theory, world and relation: the realised related instances. Returns the number of lines."""
    n = 0
    with path.open("w", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["seed", "world", "relation", "source", "target", "mean_related", "min", "max", "share_zero"])
        for rec in worlds:
            for name, s in sorted(rec["stats"].items()):
                w.writerow(
                    [
                        rec["seed"],
                        rec["world"],
                        name,
                        s["source"],
                        s["target"],
                        s["mean_related"],
                        s["min"],
                        s["max"],
                        s["share_zero"],
                    ]
                )
                n += 1
    return n


def render(run_dir: Path, resamples: int = bs.RESAMPLES) -> str:
    plan, run, families, worlds = read_run(run_dir)
    what = f"commit `{plan.commit}`" if plan.commit else f"development seed {plan.dev_seed0}"
    return "\n".join(
        [
            "# The H6 report: realised related instances and the means of the tests (W6)",
            "",
            (
                f"Made from `{run_dir.name}/records.jsonl` and `worlds.jsonl` of the run at {what} ({run['platform']}, "
                f"{run['theories']} theories, {resamples:,} resamples)."
            ),
            "",
            *means_table(families, plan.base("bootstrap/H6"), resamples),
            "",
            *related_tables(families, worlds),
            "",
        ]
    )


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("run_dir", type=Path, help="output folder of `measure h6a` (or h6b)")
    ap.add_argument("--out", type=Path, help="write the report here (default: standard output)")
    ap.add_argument("--csv", type=Path, help="write the realised related instances per relation of each world here")
    ap.add_argument("--resamples", type=int, default=bs.RESAMPLES)
    args = ap.parse_args(argv)
    text = render(args.run_dir, args.resamples)
    if args.out:
        args.out.write_text(text)
    else:
        print(text)
    if args.csv:
        write_csv(read_run(args.run_dir)[3], args.csv)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
