"""The cases of H9, the export bar (#1758): ``python -m mebn_learning.h9 OUTDIR``.

20 theories, each learned (``VALUE`` and ``ANY`` only, so that every family exports exactly) from a small G-main world on a
development seed (the first seeds from 1 whose theory has a parent), and for each theory 10 cases and 5 queries per case. A *case* is
a fresh world drawn from the same planted theory with at most 8 related instances per entity; a *query* asks for the posterior of
one node of one entity given some evidence: at most 1 with every possible cause observed, at least 3 with a hidden cause (a to-many
slot with an instance hidden when there is one), at least 1 with evidence on a descendant. The reference is exact variable
elimination on the learner's ground network (``ve``), which uses nothing of the exporter. Queries whose tables exceed the exporter's
guard (2**20 cells) are left out and counted in each case's ``selection``.

Written as ``OUTDIR/h9-NN/theory.json`` and ``OUTDIR/h9-NN/case-MM.json`` (the findings format of ``roundtrip``). The Java test
``H9Test`` of the module ``unbbayes.learning.mebn`` runs them through the engine: ``-Dh9.dir=OUTDIR``. Development seeds only
(a confirmatory seed is a SHA-256 value, never a small integer). New code that no frozen command imports.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np

from . import ve
from .configs import preset
from .generate import _world, generate_config
from .learn import learn_theory
from .roundtrip import entity_name, related_counts, roundtrip_fixture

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


def node_cells(net: ve.Net, node: ve.Node) -> int:
    """The cells of a node's table in UnBBayes: its states times the states of every parent instance."""
    n = net.states[node[0]]
    for p in net.parents[node]:
        n *= net.states[p[0]]
    return n


def _evidence_list(world, ev: dict) -> list[dict]:
    return [
        {"attr": a, "entity": entity_name(world.schema.attr(a).etype, i), "state": int(st)}
        for (a, i), st in sorted(ev.items())
    ]


def draw_queries(w, theory: dict, order: list[str], net: ve.Net, rng, fx: dict) -> tuple[list[dict], dict] | None:
    """5 queries answered by exact variable elimination on the learner's ground network.

    One has every possible cause observed (the class A query of the first part), three have a hidden cause (when the node has a
    to-many slot with two or more instances, one of those instances is hidden) and one has evidence on a descendant besides its
    causes. Returns the queries and the counts of what was drawn and left out, or None when the world has no such query.
    """
    values = w.values
    inner = [n for n in net.parents if net.parents[n]]
    by_template = {a: [n for n in net.parents if n[0] == a] for a in order}
    # candidate (node, evidence) of each kind; a node needs every hidden ancestor's table within the guard
    stats = {"candidates": 0, "excluded_over_2^20_cells": 0}

    def ok(nodes) -> bool:
        stats["candidates"] += 1
        if any(node_cells(net, n) > MAX_CELLS for n in nodes):
            stats["excluded_over_2^20_cells"] += 1
            return False
        return True

    def causes(node) -> list:
        return [n for a in order[: order.index(node[0])] for n in by_template[a]]

    def state(n):
        return int(values[n[0]][n[1]])

    def query(kind: str, node, ev: dict, extra: dict) -> dict:
        et = w.schema.attr(node[0]).etype
        related = related_counts(w.schema, w.skeleton, values, theory, node[0])
        row = ve.posterior(net, node, ev)
        return {
            "kind": kind,
            "attr": node[0],
            "entity": entity_name(et, node[1]),
            "states": w.schema.attr(node[0]).r,
            "expected": [float(x) for x in row],
            "related": [{"attr": r["attr"], "states": r["states"], "count": r["counts"][node[1]]} for r in related],
            "evidence": _evidence_list(w, ev),
            **extra,
        }

    out: list[dict] = []
    # 1. every possible cause observed
    pool = [n for n in inner]
    rng.shuffle(pool)
    for node in pool:
        if ok([node]):
            out.append(query("all_causes", node, {c: state(c) for c in causes(node)}, {}))
            break

    # 2. a hidden cause, to-many first
    def many(node) -> list:
        # direct parents of the node that belong to a feature reaching two or more instances
        return net.parents[node] if len(net.parents[node]) >= 2 else []

    hidden: list[dict] = []
    for want_many in (True, False, False, False):
        for node in pool:
            if len(hidden) >= 3 or (want_many and not many(node)):
                continue
            anc = ve._ancestors(net, [node]) - {node}
            ev = {a: state(a) for a in anc if rng.random() < 0.5}
            pars = many(node) if want_many else net.parents[node]
            ev.pop(
                pars[int(rng.integers(len(pars)))], None
            )  # one direct parent (an instance of a to-many slot) is hidden
            hid = [a for a in anc if a not in ev]
            if not ok([node, *hid]):
                continue
            try:
                q = query("hidden_cause", node, ev, {"to_many": bool(many(node)), "hidden": len(hid)})
            except (ve.TooBig, ZeroDivisionError):
                continue
            if q not in hidden:
                hidden.append(q)
    out += hidden
    # 3. evidence on a descendant
    kids = [(n, c) for c in net.parents for n in net.parents[c]]
    rng.shuffle(kids)
    for node, kid in kids:
        ev = {c: state(c) for c in causes(node)}
        ev[kid] = state(kid)
        if ok([node, kid]):
            try:
                out.append(query("descendant", node, ev, {}))
            except (ve.TooBig, ZeroDivisionError):
                continue
            break
    kinds = [q["kind"] for q in out]
    if kinds.count("all_causes") < 1 or kinds.count("hidden_cause") < 3 or kinds.count("descendant") < 1:
        return None
    return out, stats


def draw_case(g, theory: dict, seed: int, case: int) -> dict:
    """A fresh world of the planted theory with at most 8 related instances per entity and 5 queries answered by exact inference."""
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
            w.schema, order, w.skeleton, w.values, theory, queries_per_template=1, seed=seed * 100 + case
        )
        try:
            net = ve.ground(w.schema, w.skeleton, w.values, theory, order)
        except ve.TooBig:
            continue
        try:
            drawn = draw_queries(w, theory, order, net, rng, fx)
        except ve.TooBig:
            continue
        if drawn is None:
            continue
        queries, stats = drawn
        fx["queries"] = queries
        fx["selection"] = {"worlds_drawn": attempt + 1, **stats}
        return fx
    raise RuntimeError(f"seed {seed} case {case}: no world within the limits after 1000 draws")


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("out", type=Path, help="the folder to write the 20 theories and their cases to")
    p.add_argument(
        "--seeds",
        type=int,
        nargs="*",
        default=None,
        help="development seeds (default: the first 20 from 1 whose theory has a parent)",
    )
    args = p.parse_args(argv)
    seeds = args.seeds if args.seeds is not None else iter(range(1, 1000))
    done, skipped = 0, []
    for seed in seeds:
        if args.seeds is None and done == 20:
            break
        cfg = preset("G-main", root_entities=ROOTS, fan_in=FAN_IN, test_root_entities=2, test_fan_ins=())
        g = generate_config(seed, cfg).train
        theory = learn_theory(g.schema, list(g.theory.order), g.skeleton, g.values, aggregators=("VALUE", "ANY"))
        if not any(f["map"]["features"] for f in theory["families"].values()):
            skipped.append(seed)  # nothing learned has a parent: no hidden cause to ask about
            continue
        d = args.out / f"h9-{seed:02d}"
        d.mkdir(parents=True, exist_ok=True)
        (d / "theory.json").write_text(json.dumps(theory, indent=1) + "\n")
        for case in range(CASES):
            fx = draw_case(g, theory, seed, case)
            (d / f"case-{case:02d}.json").write_text(json.dumps(fx) + "\n")
        done += 1
        print(f"h9-{seed:02d}: {CASES} cases of {QUERIES} queries")
    (args.out / "seeds.json").write_text(json.dumps({"skipped_without_a_parent": skipped}) + "\n")
    print("seeds skipped (the learned theory has no parent):", skipped)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
