"""The cases of H9, the export bar (#1758): ``python -m mebn_learning.h9 OUTDIR``.

20 theories, each learned (``VALUE`` and ``ANY`` only, so that every family exports exactly) from a small G-main world on a
development seed 1 to 20, and for each theory 10 cases and 5 queries per case. A *case* is a fresh world drawn from the same
planted theory (new skeleton, new values) with at most 8 related instances per entity; a *query* asks for the posterior of one
node of one entity given the states of the nodes that come before it in the theory's order (its possible causes), and its
reference answer is the learner's table row for that entity, found without anything of the exporter (``roundtrip``). Only
queries whose table is within the limit (at most 2**20 cells: the exporter's guard, not an engine limit) are drawn, and the ones left out are counted in each case's ``selection``.

Written as ``OUTDIR/h9-NN/theory.json`` and ``OUTDIR/h9-NN/case-MM.json`` (the findings format of ``roundtrip``). The Java test
``H9Test`` of the module ``unbbayes.learning.mebn`` runs them through the engine: ``-Dh9.dir=OUTDIR``. Development seeds only
(a confirmatory seed is a SHA-256 value, never a small integer). New code that no frozen command imports.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np

from .configs import preset
from .generate import _world, generate_config
from .learn import learn_theory
from .roundtrip import related_counts, roundtrip_fixture

SEEDS = range(1, 21)
CASES = 10
QUERIES = 5
MAX_RELATED = 8
MAX_CELLS = 1 << 20
ROOTS = 4
FAN_IN = 2


def cells(query: dict) -> int:
    n = int(query["states"])
    for r in query["related"]:
        n *= int(r["states"]) ** int(r["count"])
    return n


def draw_case(g, theory: dict, seed: int, case: int) -> dict:
    """A fresh world of the planted theory with at most 8 related instances per entity and 5 queries the engine can build."""
    for attempt in range(1000):
        rng = np.random.default_rng([seed, case, attempt])
        w = _world(rng, g.theory, g.mechanism, ROOTS, FAN_IN, 0.5)
        order = list(g.theory.order)
        if any(
            c > MAX_RELATED
            for attr in order
            for r in related_counts(w.schema, w.skeleton, w.values, theory, attr)
            for c in r["counts"]
        ):
            continue
        fx = roundtrip_fixture(
            w.schema, order, w.skeleton, w.values, theory, queries_per_template=QUERIES, seed=seed * 100 + case
        )
        buildable = [q for q in fx["queries"] if cells(q) <= MAX_CELLS]
        if len(buildable) < QUERIES:
            continue
        # the selections are counted, not hidden: worlds rejected for more than 8 related instances, candidate queries and the ones
        # excluded for exceeding the engine's table limit
        fx["selection"] = {
            "worlds_drawn": attempt + 1,
            "candidate_queries": len(fx["queries"]),
            "excluded_over_2^20_cells": len(fx["queries"]) - len(buildable),
        }
        picks = rng.choice(len(buildable), size=QUERIES, replace=False)
        fx["queries"] = [buildable[int(i)] for i in sorted(picks)]
        return fx
    raise RuntimeError(f"seed {seed} case {case}: no world within the limits after 1000 draws")


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("out", type=Path, help="the folder to write the 20 theories and their cases to")
    p.add_argument("--seeds", type=int, nargs="*", default=list(SEEDS), help="development seeds (default 1..20)")
    args = p.parse_args(argv)
    for seed in args.seeds:
        cfg = preset("G-main", root_entities=ROOTS, fan_in=FAN_IN, test_root_entities=2, test_fan_ins=())
        g = generate_config(seed, cfg).train
        theory = learn_theory(g.schema, list(g.theory.order), g.skeleton, g.values, aggregators=("VALUE", "ANY"))
        d = args.out / f"h9-{seed:02d}"
        d.mkdir(parents=True, exist_ok=True)
        (d / "theory.json").write_text(json.dumps(theory, indent=1) + "\n")
        for case in range(CASES):
            fx = draw_case(g, theory, seed, case)
            (d / f"case-{case:02d}.json").write_text(json.dumps(fx) + "\n")
        print(f"h9-{seed:02d}: {CASES} cases of {QUERIES} queries")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
