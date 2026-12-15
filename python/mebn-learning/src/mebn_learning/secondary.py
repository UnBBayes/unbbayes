"""The plan's secondary outputs of H1 and H2, made from the run records (W5, #1823).

This module only *reads* ``records.jsonl`` and ``run.json`` of ``measure h1`` and ``measure h2``. It runs no learner and
no generator, and nothing the frozen run executes imports it. Use it as::

    python -m mebn_learning.secondary H1_RUN_DIR H2_RUN_DIR [--out FILE] [--resamples N]

The statistics follow plan section 2.1 (secondary outputs of H1 and H2) and ruling R3 (rates and F1 are pooled over the
families of the resampled theories) and R20 (the template-level structural Hamming distance). The secondary outputs
carry bars (false parents, aggregator accuracy) or none (the rest); the bars are shown next to the numbers. They give
no verdict.

Resampling: the clusters are the theories, 10,000 resamples, 95% percentile intervals (plan 1.1). The seeds come from
the run's own stream ``bootstrap/H1`` (for H2's table, ``bootstrap/H2``): the base seed of the run (its commit or its
development seed, both in ``run.json``) plus ``SEED_OFFSET[table] + size index``. The primary tests use offsets 0 to 5
of the same streams; the tables here use 100 and up, so no seed is shared with a primary test.
"""

from __future__ import annotations

import argparse
import json
from collections import defaultdict
from pathlib import Path

import numpy as np

from . import bootstrap as bs
from .seeds import SeedPlan

SIZES = (10, 20, 50, 100, 200, 500)
FALSE_PARENT_FROM = 50  # the bar "at most 5 per 100 families" starts at 50 root entities
FALSE_PARENT_BAR = 5.0
AGG_SIZE = 500
AGG_BAR = 0.95
VARIATION_BINS = (("under 5%", 0.0, 0.05), ("5 to 20%", 0.05, 0.20), ("above 20%", 0.20, 1.0000001))
SEED_OFFSET = {"false_parents": 100, "aggregators": 110, "to_many": 120, "recall": 130, "hamming": 140, "h2_f1": 150}


# ---------------------------------------------------------------- reading


def read_run(run_dir: Path) -> tuple[SeedPlan, dict, dict[int, dict[int, list[dict]]]]:
    """``(seed plan, run.json, records)``; the records are ``{size: {seed: [family records of the theory]}}`` (G-main)."""
    run = json.loads((run_dir / "run.json").read_text())
    plan = SeedPlan(commit=run["commit"], dev_seed0=run["dev_seed0"])
    by: dict[int, dict[int, list[dict]]] = defaultdict(lambda: defaultdict(list))
    with (run_dir / "records.jsonl").open() as f:
        for line in f:
            r = json.loads(line)
            if not r["dataset"].startswith("G-main/") or "dropped" in r:
                continue
            by[int(r["size"])][int(r["seed"])].append(r)
    return plan, run, {s: dict(v) for s, v in by.items()}


# ---------------------------------------------------------------- the statistics of one theory


def _split_slot(key: str) -> tuple[str, str]:
    path, _, attr = key.rpartition(".")
    return path, attr


def slot_distance(true_slots: list[str], chosen: list[str]) -> int:
    """R20: the smallest number of add, remove and correct steps between two sets of slots (slot = path + attribute).

    Equal slots cost nothing; a planted and a learned slot of the same attribute over other paths pair into one
    correction; every slot left over is one addition or one removal. The aggregation is not part of it.
    """
    t, c = set(true_slots), set(chosen)
    t_left, c_left = t - c, c - t
    corrections = 0
    for attr in {_split_slot(k)[1] for k in t_left}:
        corrections += min(
            sum(1 for k in t_left if _split_slot(k)[1] == attr), sum(1 for k in c_left if _split_slot(k)[1] == attr)
        )
    return len(t_left) + len(c_left) - corrections  # unmatched ones plus one step per pair


def gate_distance(true_gate, pred_gate) -> int:
    """R20: a gate added or missed is one step; a gate on another subclass or with the other sign is one correction."""
    return 0 if true_gate == pred_gate else 1


def hamming(rec: dict) -> dict[str, int]:
    """The distance of one family record by arm: A0 with slots and gates, A0 with slots only, ``ONE``, ``FLAT``."""
    slots_a0 = slot_distance(rec["true_slots"], [k for k, _ in rec["a0_slots"]])
    return {
        "a0": slots_a0 + gate_distance(rec["gate_true"], rec["gate_pred"]),
        "a0_slots": slots_a0,
        "one": slot_distance(rec["true_slots"], rec["one_slots"]),
        "flat": slot_distance(rec["true_slots"], rec["flat_slots"]),
    }


def _counts(rows: list[dict], key: str) -> list[int]:
    return list(np.sum([r[key] for r in rows], axis=0))


def _false_parents(rows: list[dict]) -> tuple[int, int]:
    return sum(r["a0"][1] for r in rows), len(rows)


def _aggregators(rows: list[dict]) -> tuple[int, int]:
    rec = [x for r in rows for x in r["recovered_aggs"]]
    return sum(1 for x in rec if x["agg"] == x["planted_agg"]), len(rec)


def _recall_bins(rows: list[dict]) -> list[int]:
    """Per variation bin: (planted slots recovered, planted slots), flattened."""
    out = [0] * (2 * len(VARIATION_BINS))
    for r in rows:
        got = {k for k, _ in r["a0_slots"]}
        for key, share in r["planted_share_outside_mode"].items():
            if share is None:
                continue
            for b, (_, lo, hi) in enumerate(VARIATION_BINS):
                if lo <= share < hi:
                    out[2 * b] += key in got
                    out[2 * b + 1] += 1
                    break
    return out


# ---------------------------------------------------------------- tables


def _bar_at_most(iv: bs.Interval, bar: float) -> str:
    """Rule 5's form: met when the whole interval is at or below the bar, not met when it is above, else it crosses."""
    return "met" if iv.hi <= bar else ("not met" if iv.lo > bar else "interval crosses the bar")


def _bar_at_least(iv: bs.Interval, bar: float) -> str:
    return "met" if iv.lo >= bar else ("not met" if iv.hi < bar else "interval crosses the bar")


def _iv(data, stat, seed, resamples) -> bs.Interval:
    return bs.cluster_bootstrap(np.asarray(data, dtype=float), stat, seed, resamples)


def _fmt(iv: bs.Interval, d: int = 3, sign: bool = False) -> str:
    if np.isnan(iv.point):
        return "n/a"
    s = "+" if sign else ""
    return f"{iv.point:{s}.{d}f} [{iv.lo:{s}.{d}f}, {iv.hi:{s}.{d}f}]"


def _theories(by_size: dict[int, dict[int, list[dict]]], size: int) -> list[list[dict]]:
    return [by_size[size][s] for s in sorted(by_size[size])]


def h1_tables(by_size: dict[int, dict[int, list[dict]]], boot: int, resamples: int) -> list[str]:
    """The H1 secondary outputs of plan section 2.1 as markdown lines."""
    sizes = [s for s in SIZES if s in by_size]
    out: list[str] = []

    out += [
        "### False parents per 100 families (A0)",
        "",
        (
            f"Bar: at most {FALSE_PARENT_BAR:g} from {FALSE_PARENT_FROM} root entities up. A false parent is any chosen slot that is not"
            " a planted slot, so a planted attribute reached over another path counts. Rule 5's form: met when the whole 95% interval is at"
            " or below the bar, not met when it is above, otherwise the interval crosses the bar. Sizes below the bar's start have none."
        ),
        "",
        "| root entities | families | false parents per 100 families | 95% interval | bar |",
        "|---|---|---|---|---|",
    ]
    for i, size in enumerate(sizes):
        th = _theories(by_size, size)
        data = [[*_false_parents(t)] for t in th]
        iv = _iv(data, lambda x: 100 * bs.ratio_stat(x), boot + SEED_OFFSET["false_parents"] + i, resamples)
        bar = "—" if size < FALSE_PARENT_FROM else _bar_at_most(iv, FALSE_PARENT_BAR)
        out.append(f"| {size} | {sum(len(t) for t in th)} | {iv.point:.2f} | [{iv.lo:.2f}, {iv.hi:.2f}] | {bar} |")

    out += [
        "",
        "### Aggregator accuracy (A0)",
        "",
        f"Among the recovered planted slots, the share with the planted aggregator. Bar: at least {AGG_BAR:g} at {AGG_SIZE}, in rule 5's form (met when the whole interval is at or above it, not met when below, otherwise the interval crosses the bar).",
        "",
        "| root entities | recovered planted slots | accuracy [95% interval] | bar |",
        "|---|---|---|---|",
    ]
    for i, size in enumerate(sizes):
        th = _theories(by_size, size)
        data = [[*_aggregators(t)] for t in th]
        iv = _iv(data, bs.ratio_stat, boot + SEED_OFFSET["aggregators"] + i, resamples)
        bar = "—" if size != AGG_SIZE else _bar_at_least(iv, AGG_BAR)
        out.append(f"| {size} | {int(np.sum(data, axis=0)[1])} | {_fmt(iv)} | {bar} |")

    out += [
        "",
        "### Families with a to-many parent, apart from the rest: slot F1",
        "",
        (
            "Pooled over the families of each group (R3). A family is in the first group when a planted parent is reached"
            " through a to-many relation. No bar."
        ),
        "",
        "| root entities | group | families | F1 A0 | F1 ONE | F1 FLAT |",
        "|---|---|---|---|---|---|",
    ]
    for i, size in enumerate(sizes):
        th = _theories(by_size, size)
        for label, want in (("with a to-many parent", True), ("without", False)):
            sel = [[r for r in t if bool(r["planted_to_many"]) is want] for t in th]
            cells = []
            for j, key in enumerate(("a0", "one", "flat")):
                data = [_counts(t, key) if t else [0, 0, 0] for t in sel]
                iv = _iv(data, bs.f1_stat, boot + SEED_OFFSET["to_many"] + i, resamples)
                cells.append(_fmt(iv))
            out.append(f"| {size} | {label} | {sum(len(t) for t in sel)} | " + " | ".join(cells) + " |")

    out += [
        "",
        "### Recall of planted parents by how much the parent's column varies",
        "",
        (
            "The variation is the share of groundings outside the most frequent value of the parent's aggregated column in the"
            " training world. Recall: the share of planted slots that A0 recovers. No bar."
        ),
        "",
        "| root entities | " + " | ".join(f"{n}: slots / recall" for n, _, _ in VARIATION_BINS) + " |",
        "|---|" + "---|" * len(VARIATION_BINS),
    ]
    for i, size in enumerate(sizes):
        th = _theories(by_size, size)
        data = np.array([_recall_bins(t) for t in th], dtype=float)
        cells = []
        for b in range(len(VARIATION_BINS)):
            iv = _iv(data[:, 2 * b : 2 * b + 2], bs.ratio_stat, boot + SEED_OFFSET["recall"] + i, resamples)
            cells.append(f"{int(data[:, 2 * b + 1].sum())} / {_fmt(iv)}")
        out.append(f"| {size} | " + " | ".join(cells) + " |")

    out += [
        "",
        "### Template-level structural Hamming distance (R20)",
        "",
        (
            "The smallest number of steps (add, remove, correct) that turn the learned family into the planted one; the distance of a"
            " theory is the sum over its families; the table gives the mean over theories. A0 counts slots and gates;"
            " `ONE` and `FLAT` state no gate and count slots only; A0's distance over slots alone is also given. The last column"
            " is A0 (slots and gates) minus `FLAT`, paired on the same theories. Secondary, no verdict."
        ),
        "",
        "| root entities | theories | A0 (slots and gates) | A0 (slots only) | ONE | FLAT | A0 minus FLAT |",
        "|---|---|---|---|---|---|---|",
    ]
    for i, size in enumerate(sizes):
        th = _theories(by_size, size)
        per = np.array([[sum(hamming(r)[k] for r in t) for k in ("a0", "a0_slots", "one", "flat")] for t in th], float)
        seed = boot + SEED_OFFSET["hamming"] + i
        cells = [_fmt(_iv(per[:, [j]], bs.mean_stat, seed, resamples), 2) for j in range(4)]
        diff = _iv((per[:, [0]] - per[:, [3]]), bs.mean_stat, seed, resamples)
        out.append(f"| {size} | {len(th)} | " + " | ".join(cells) + f" | {_fmt(diff, 2, True)} |")
    return out


def h2_tables(by_size: dict[int, dict[int, list[dict]]], boot: int, resamples: int) -> list[str]:
    """H2's secondary output: slot F1 with and without gate search, over all families of each size."""
    sizes = [s for s in SIZES if s in by_size]
    out = [
        "### Slot F1 with and without gate search (A0)",
        "",
        (
            "Pooled over all families of each size (R3). The last column is the F1 with gate search minus the F1 without,"
            " paired on the same theories. Secondary, no verdict."
        ),
        "",
        "| root entities | families | F1 with gate search | F1 without | with minus without |",
        "|---|---|---|---|---|",
    ]
    for i, size in enumerate(sizes):
        th = _theories(by_size, size)
        seed = boot + SEED_OFFSET["h2_f1"] + i
        both = np.array([[*_counts(t, "a0"), *_counts(t, "a0_nogate")] for t in th], float)
        w = _iv(both[:, :3], bs.f1_stat, seed, resamples)
        wo = _iv(both[:, 3:], bs.f1_stat, seed, resamples)
        d = _iv(both, bs.f1_difference_stat, seed, resamples)
        out.append(f"| {size} | {sum(len(t) for t in th)} | {_fmt(w)} | {_fmt(wo)} | {_fmt(d, 3, True)} |")
    return out


def render(h1_dir: Path | None, h2_dir: Path | None, resamples: int = bs.RESAMPLES) -> str:
    """The whole secondary report as markdown."""
    lines = ["# Secondary outputs of H1 and H2 (W5)", ""]
    for name, run_dir, fn, stream in (
        ("H1", h1_dir, h1_tables, "bootstrap/H1"),
        ("H2", h2_dir, h2_tables, "bootstrap/H2"),
    ):
        if run_dir is None:
            continue
        plan, run, by_size = read_run(run_dir)
        what = f"commit `{plan.commit}`" if plan.commit else f"development seed {plan.dev_seed0}"
        lines += [
            f"## {name}",
            "",
            (
                f"Made from `{run_dir.name}/records.jsonl` of the run at {what} ({run['platform']}, "
                f"{run['theories']} theories, {resamples:,} resamples; theories dropped: "
                f"{sum(len(v) for v in run['dropped'].values())})."
            ),
            "",
            *fn(by_size, plan.base(stream), resamples),
            "",
        ]
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("h1_dir", type=Path, help="output folder of `measure h1`")
    ap.add_argument("h2_dir", type=Path, help="output folder of `measure h2`")
    ap.add_argument("--out", type=Path, help="write the report here (default: standard output)")
    ap.add_argument("--resamples", type=int, default=bs.RESAMPLES)
    args = ap.parse_args(argv)
    text = render(args.h1_dir, args.h2_dir, args.resamples)
    if args.out:
        args.out.write_text(text)
    else:
        print(text)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
