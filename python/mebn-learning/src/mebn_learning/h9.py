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
from functools import partial
from pathlib import Path

import numpy as np

from . import ve
from .configs import preset
from .generate import _world, generate_config
from .learn import learn_theory, reference_rows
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


def draw_queries(w, theory: dict, order: list[str], net: ve.Net, rng, cov: dict) -> tuple[list[dict], dict] | None:
    """5 queries answered by exact variable elimination on the learner's ground network.

    One has every possible cause observed (the class A query of the first part), three have a hidden cause (when the node has a
    to-many slot with two or more instances, one of those instances is hidden) and one has evidence on a descendant besides its
    causes. ``cov`` is the coverage of the theory so far (per family: hidden-cause queries, and queries with a hidden instance of a
    slot that reaches two or more entities); families not yet covered are asked first. Returns the queries and the counts of what was
    drawn and left out, or None when the world has no such query.
    """
    values = w.values
    inner = [n for n in net.parents if net.parents[n]]
    by_template = {a: [n for n in net.parents if n[0] == a] for a in order}
    # candidate (node, evidence) of each kind; a node needs every hidden ancestor's table within the guard
    stats = {
        "candidates": 0,
        "excluded_over_2^20_cells": 0,
        "dropped_too_big": 0,
        "dropped_zero_probability_evidence": 0,
    }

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

    # 2. a hidden cause; the families without one yet first (a to-many family needs a slot of two or more entities with one hidden)
    def many_slots(node) -> list:
        return [ps for m, ps in net.slots[node] if m and len(ps) >= 2]

    def priority(node) -> tuple:
        f = cov.get(node[0])
        if f is None:
            return (3, rng.random())
        if f["to_many_family"] and f["many"] == 0 and many_slots(node):
            return (0, rng.random())
        if f["hidden"] == 0:
            return (1, rng.random())
        return (2, rng.random())

    hidden: list[dict] = []
    tried: set = set()
    while len(hidden) < 3 and len(tried) < len(pool):
        node = min((n for n in pool if n not in tried), key=priority)
        tried.add(node)
        for _ in range(2):  # two draws of the evidence per node if the first does not give a query
            anc = sorted(
                ve._ancestors(net, [node]) - {node}
            )  # sorted: a set of tuples of strings has no fixed order between runs
            ev = {a: state(a) for a in anc if rng.random() < 0.5}
            slots = many_slots(node)
            pars = slots[int(rng.integers(len(slots)))] if slots else net.parents[node]
            ev.pop(
                pars[int(rng.integers(len(pars)))], None
            )  # an instance of a to-many slot, else a direct parent, is hidden
            hid = [a for a in anc if a not in ev]
            if not ok([node, *hid]):
                continue
            to_many = any(any(p not in ev for p in ps) for ps in slots)
            try:
                q = query("hidden_cause", node, ev, {"to_many": to_many, "hidden": len(hid)})
            except ve.TooBig:
                stats["dropped_too_big"] += 1
                continue
            except ZeroDivisionError:
                stats["dropped_zero_probability_evidence"] += 1
                continue
            hidden.append(q)
            cov[node[0]]["hidden"] += 1
            cov[node[0]]["many"] += int(to_many)
            break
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
            except ve.TooBig:
                stats["dropped_too_big"] += 1
                continue
            except ZeroDivisionError:
                stats["dropped_zero_probability_evidence"] += 1
                continue
            break
    kinds = [q["kind"] for q in out]
    if kinds.count("all_causes") < 1 or kinds.count("hidden_cause") < 3 or kinds.count("descendant") < 1:
        return None
    return out, stats


def new_coverage(theory: dict) -> dict:
    """Per family with a parent: how many hidden-cause queries asked about it, and how many with a hidden instance of a to-many slot."""
    return {
        a: {
            "hidden": 0,
            "many": 0,
            "to_many_family": any(any(not st["fwd"] for st in f["path"]) for f in fam["map"]["features"]),
        }
        for a, fam in theory["families"].items()
        if fam["map"]["features"]
    }


def draw_case(g, theory: dict, seed: int, case: int, cov: dict, sizer=None, cap: int | None = None) -> dict:
    """A fresh world of the planted theory with at most 8 related instances per entity and 5 queries answered by exact inference.

    With ``sizer`` and ``cap`` (the size cap of the run freeze, Rommel's decision "b" on #2076): before a case is kept, each of its queries is
    sized without inference (``sizer(fixture)`` gives the cells of the largest clique of each, triangulated as the engine does) and, if any is
    above ``cap``, the case is drawn again with the next world. The decision reads sizes only, never an answer. The case records how many of
    its queries were above the cap in the worlds redrawn for it.
    """
    redrawn_worlds, redrawn_queries = 0, 0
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
            trial = {a: dict(v) for a, v in cov.items()}
            drawn = draw_queries(w, theory, order, net, rng, trial)
        except ve.TooBig:
            continue
        if drawn is None:
            continue
        queries, stats = drawn
        fx["queries"] = queries
        sizes = None
        if sizer is not None and cap is not None:
            sizes = sizer(fx)
            above = sum(1 for c in sizes if c > cap)
            if above:
                redrawn_worlds += 1
                redrawn_queries += above
                continue
        for a, v in trial.items():
            cov[a].update(v)
        rows, bad = reference_rows(w.schema, w.skeleton)
        assert bad == 0, f"seed {seed} case {case}: the world has {bad} relation rows with no target"
        fx["selection"] = {
            "worlds_drawn": attempt + 1,
            "relation_rows": rows,
            "relation_rows_without_target": bad,
            **stats,
        }
        if sizes is not None:
            fx["selection"].update(
                size_cap_cells=cap,
                largest_clique_cells=sizes,
                worlds_redrawn_for_size=redrawn_worlds,
                queries_above_cap_in_redrawn_worlds=redrawn_queries,
            )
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
    p.add_argument(
        "--cap",
        type=int,
        default=None,
        help="size cap L in cells of the largest clique of a query, triangulated before inference; a case with a query above it is drawn again "
        "(fixed in the run freeze from the harness measurement; needs the Java side)",
    )
    p.add_argument(
        "--classpath",
        help="with --cap: the Java class path (default: $MEBN_LEARNING_CLASSPATH or the cached bridge jar)",
    )
    p.add_argument("--java", help="with --cap: the java executable")
    args = p.parse_args(argv)
    sizer, size_log = (
        None,
        {"cap_cells": args.cap, "cases": 0, "queries_sized": 0, "worlds_redrawn": 0, "queries_above_cap": 0},
    )
    seeds = args.seeds if args.seeds is not None else iter(range(1, 1000))
    done, skipped = 0, []
    for seed in seeds:
        if args.seeds is None and done == 20:
            break
        cfg = preset("G-main", root_entities=ROOTS, fan_in=FAN_IN, test_root_entities=2, test_fan_ins=())
        g = generate_config(seed, cfg).train
        theory = learn_theory(g.schema, list(g.theory.order), g.skeleton, g.values, aggregators=("VALUE", "ANY"))
        checked, left_out = reference_rows(g.schema, g.skeleton)  # the training world, plan 2.3
        training = {"relation_rows_checked": checked, "references_left_out": left_out}
        assert left_out == 0, f"h9-{seed:02d}: the training world has {left_out} relation rows with no target"
        if not any(f["map"]["features"] for f in theory["families"].values()):
            skipped.append(seed)  # nothing learned has a parent: no hidden cause to ask about
            continue
        d = args.out / f"h9-{seed:02d}"
        d.mkdir(parents=True, exist_ok=True)
        (d / "theory.json").write_text(json.dumps(theory, indent=1) + "\n")
        cov = new_coverage(theory)
        if args.cap is not None:
            from . import h9_run

            name = f"h9-{seed:02d}"
            sizer = partial(h9_run.size_case, theory, name=name, classpath=args.classpath, java=args.java)
        for case in range(CASES):
            fx = draw_case(g, theory, seed, case, cov, sizer, args.cap)
            sel = fx["selection"]
            if "size_cap_cells" in sel:
                size_log["cases"] += 1
                size_log["queries_sized"] += len(sel["largest_clique_cells"])
                size_log["worlds_redrawn"] += sel["worlds_redrawn_for_size"]
                size_log["queries_above_cap"] += sel["queries_above_cap_in_redrawn_worlds"]
            checked += fx["selection"]["relation_rows"]
            left_out += fx["selection"]["relation_rows_without_target"]
            (d / f"case-{case:02d}.json").write_text(json.dumps(fx) + "\n")
        (d / "coverage.json").write_text(json.dumps(cov, indent=1) + "\n")
        # what the memory run reports per training world (h9_run); the totals are the line printed below
        refs = {
            "training_world": training,
            "all_worlds": {"relation_rows_checked": checked, "references_left_out": left_out},
        }
        (d / "references.json").write_text(json.dumps(refs, indent=1) + "\n")
        done += 1
        print(
            f"h9-{seed:02d}: {CASES} cases of {QUERIES} queries; references left out: {left_out} ({checked} relation rows checked in the training world and the {CASES} case worlds)"
        )
    if args.cap is not None:
        (args.out / "size-cap.json").write_text(json.dumps(size_log, indent=1) + "\n")
        print(
            f"size cap {args.cap:,} cells: {size_log['cases']} cases kept, {size_log['worlds_redrawn']} worlds redrawn for size "
            f"({size_log['queries_above_cap']} queries above the cap in them)"
        )
    (args.out / "seeds.json").write_text(json.dumps({"skipped_without_a_parent": skipped}) + "\n")
    print("seeds skipped (the learned theory has no parent):", skipped)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
