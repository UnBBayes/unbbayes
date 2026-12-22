"""The cases of H9, the export bar (#1758): ``python -m mebn_learning.h9 OUTDIR``.

20 theories, each learned (``VALUE`` and ``ANY`` only, so that every family exports exactly) from a G-main/200 world (R24) on a
development seed (the first seeds from 1 whose theory has a parent), and for each theory 10 cases and 5 queries per case. A *case* is
a fresh world of 2 root entities (R25) drawn from the same planted theory, by rejection to at most 8 related instances per entity; a *query* asks for the posterior of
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
# The size cap of the case rule (amendment 4 of the plan, #2136; decision "b" on #2076): a query whose largest clique, triangulated before
# inference, has more cells than this in either form (the direct form or the hub form, R45) is redrawn by the rule that drew it. Fixed in the run freeze from the harness measurement (about 4e8); left
# unset on purpose, so a run that asks for the cap without a value fails instead of using a guess.
SIZE_CAP_CELLS: int | None = 530000
# How many times a query of one kind may be redrawn for size in one case before it is reported as not drawn; fixed in the code before the run.
MAX_ATTEMPTS = 20
# The worlds of the registered H9 (R40, #2371): the theories are learned on ``G-main/200`` (R24, plan 2.1), 200 root entities; a query world has 2 root
# entities and is drawn by rejection until every entity has at most MAX_RELATED related instances, attempts seeded ``[seed, case, attempt]`` (R25).
TRAIN_ROOTS = 200
QUERY_ROOTS = 2
# The most worlds drawn for one case before it is reported as not drawn (R25: "a maximum number of attempts is fixed in the code before the run").
WORLD_ATTEMPTS = 1000
# Fan-in sizes a query world like its root entities (R41): the training world is G-main's own (fan-in 3, the preset default, nothing overridden); a query
# world has 2 root entities at fan-in 2, the only one at which 2 roots can meet the cap of MAX_RELATED (2 roots at fan-in 3 have 18 entities two steps down,
# so one has at least 9 related instances through a two-step slot, whatever the seed). The subclass probability is G-main's in both.
TRAIN_FAN_IN = preset("G-main").fan_in
QUERY_FAN_IN = 2
P_SUBCLASS = preset("G-main").subclass_probability
# How many draws of the evidence a candidate hidden-cause node gets before it is passed over (frozen as written, ruling on #2374).
EVIDENCE_DRAWS = 2
# The two forms of an exported query (R45 on #2076, Rommel's "B for H9"): the direct form (``h9.hubcounts=false``) is the one H9 judges, the hub form
# (count nodes over the children of a hub, the exporter's default) is reported beside it. The cap sizes both and compares the larger with L.
FORMS = ("direct", "hub")


def training_config():
    """The generator configuration of H9's training world: ``G-main/200`` (R24), the preset with only the root entities set (fan-in 3, R41)."""
    return preset("G-main", root_entities=TRAIN_ROOTS)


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


def draw_queries(
    w,
    theory: dict,
    order: list[str],
    net: ve.Net,
    rng,
    cov: dict,
    size_of=None,
    cap: int | None = None,
    max_attempts: int = MAX_ATTEMPTS,
) -> tuple[list[dict], dict] | None:
    """5 queries answered by exact variable elimination on the learner's ground network.

    One has every possible cause observed (the class A query of the first part), three have a hidden cause (when the node has a
    to-many slot with two or more instances, one of those instances is hidden) and one has evidence on a descendant besides its
    causes. ``cov`` is the coverage of the theory so far (per family: hidden-cause queries, and queries with a hidden instance of a
    slot that reaches two or more entities); families not yet covered are asked first. Returns the queries and the counts of what was
    drawn and left out, or None when the world has no such query.

    With ``size_of`` and ``cap``: a candidate query is sized without inference (``size_of(query)``: the cells of its largest clique, triangulated
    as the engine does) before it is kept; one above ``cap`` is redrawn by the same rule, in the same world and with the same kind of evidence, from
    the seeded stream, and counted in ``stats["size_redrawn"]``. After ``max_attempts`` redraws of one kind the query is not drawn: it is listed in
    ``stats["size_not_drawn"]`` and the case goes on without it. The decision reads sizes only, never an answer.

    Both forms (R45 on #2076): ``size_of`` returns the sizes of :func:`mebn_learning.h9_run.size_case`, a dict with the largest clique of the direct
    form (the one H9 judges) and of the hub form (reported beside it) and ``largest_clique_cells``, the larger of the two. The cap compares that larger
    value with ``cap``, so a query is redrawn when **either** form is above it; a redrawn query lists ``forms_over_cap``, and a kept one carries
    both sizes. A size without both forms (a plain number, or a dict missing a form) is refused with ``ValueError``: the cap never sizes one form
    quietly (review of #2418).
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

    rejected = {"all_causes": 0, "hidden_cause": 0, "descendant": 0}
    if size_of is not None and cap is not None:
        stats["size_cap_cells"] = cap
        stats["size_redrawn"] = []
        stats["size_not_drawn"] = []

    def fits(q: dict) -> bool:
        """Whether the sized candidate is within the cap (both forms, R45); a kept query carries its sizes, a redrawn one is logged with them."""
        if size_of is None or cap is None:
            return True
        sized = size_of(q)
        missing = (
            list(FORMS)
            if not isinstance(sized, dict)
            else [f for f in FORMS if sized.get(f"{f}_largest_clique_cells") is None]
        )
        if missing:
            raise ValueError(
                f"the size cap needs the largest clique of both forms (R45), but the size of {q['kind']} {q['attr']}({q['entity']}) "
                f"has no {' or '.join(missing)} form: {sized!r}"
            )
        forms = {f: int(sized[f"{f}_largest_clique_cells"]) for f in FORMS}
        cells_ = max(int(sized.get("largest_clique_cells") or 0), *forms.values())
        per_form = {f"{f}_largest_clique_cells": c for f, c in forms.items()}
        if cells_ > cap:
            rejected[q["kind"]] += 1
            stats["size_redrawn"].append(
                {
                    "kind": q["kind"],
                    "attr": q["attr"],
                    "entity": q["entity"],
                    "largest_clique_cells": cells_,
                    **per_form,
                    "forms_over_cap": [f for f, c in forms.items() if c > cap],
                }
            )
            return False
        q["largest_clique_cells"] = cells_
        q.update(per_form)
        return True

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
        if rejected["all_causes"] >= max_attempts:
            break
        if ok([node]):
            q = query("all_causes", node, {c: state(c) for c in causes(node)}, {})
            if fits(q):
                out.append(q)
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
    while len(hidden) < 3 and len(tried) < len(pool) and rejected["hidden_cause"] < max_attempts:
        node = min((n for n in pool if n not in tried), key=priority)
        tried.add(node)
        for _ in range(EVIDENCE_DRAWS):  # a second draw of the evidence per node if the first does not give a query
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
            if not fits(q):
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
        if rejected["descendant"] >= max_attempts:
            break
        if ok([node, kid]):
            try:
                q = query("descendant", node, ev, {})
            except ve.TooBig:
                stats["dropped_too_big"] += 1
                continue
            except ZeroDivisionError:
                stats["dropped_zero_probability_evidence"] += 1
                continue
            if fits(q):
                out.append(q)
                break
    kinds = [q["kind"] for q in out]
    for kind, wanted in (("all_causes", 1), ("hidden_cause", 3), ("descendant", 1)):
        missing = wanted - kinds.count(kind)
        if missing <= 0:
            continue
        if not rejected[kind]:
            return None  # the world has no such query at all (not a matter of size): another world, as before
        stats["size_not_drawn"].append(
            {
                "kind": kind,
                "missing": missing,
                "redrawn_for_size": rejected[kind],
                "max_attempts": max_attempts,
                "not_drawn_reason": "max_attempts" if rejected[kind] >= max_attempts else "no_candidates",
            }
        )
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


def coverage_gaps(theory: str, cov: dict, removed_by_cap: set[str] | None = None) -> list[dict]:
    """The families of a theory that ended without their class B check (no hidden-cause query, or, for a to-many family, none with a hidden slot instance).

    Called for a theory in which a query was not drawn for size: the coverage table says so for that family, and no query is moved to fill the gap
    (the research lead's ruling on #2138). With ``removed_by_cap`` only the families that a hidden-cause query was redrawn or not drawn for are
    listed: a family that was never covered for another reason keeps its own reason (or none).
    """
    return [
        {
            "theory": theory,
            "family": a,
            "hidden_cause_queries": c["hidden"],
            "hidden_slot_queries": c["many"],
            "to_many_family": c["to_many_family"],
        }
        for a, c in cov.items()
        if (c["hidden"] == 0 or (c["to_many_family"] and c["many"] == 0))
        and (removed_by_cap is None or a in removed_by_cap)
    ]


def resolve_cap(arg: int | None) -> int | None:
    """``--cap`` given a value is that value (development); given without one it is :data:`SIZE_CAP_CELLS`, and fails while that is unset."""
    if arg is None:
        return None
    if arg != -1:
        return arg
    if SIZE_CAP_CELLS is None:
        raise SystemExit(
            "the size cap is not fixed: set SIZE_CAP_CELLS in h9.py at the run freeze, or pass --cap CELLS for a development run"
        )
    return SIZE_CAP_CELLS


def size_report(cap: int, max_attempts: int, log: dict, engine: dict | None = None) -> dict:
    """What the plan asks the report to give: L, how many queries were redrawn and their share (by kind of evidence), each one's largest clique, and
    the queries not drawn."""
    kept, redrawn = log["queries_kept"], log["redrawn"]
    sized = kept + len(redrawn)
    kinds: dict[str, int] = {}
    for r in redrawn:
        kinds[r["kind"]] = kinds.get(r["kind"], 0) + 1
    # R45: which form put each redrawn query above L (a size from before R45 has no forms and is counted as unknown)
    by_form = {"direct_only": 0, "hub_only": 0, "both": 0, "unknown": 0}
    for r in redrawn:
        over = r.get("forms_over_cap")
        by_form[
            "unknown"
            if over is None
            else "both"
            if set(over) == set(FORMS)
            else "direct_only"
            if over == ["direct"]
            else "hub_only"
            if over == ["hub"]
            else "unknown"
        ] += 1
    by_reason: dict[str, int] = {}
    for q in log["not_drawn"]:
        k = f"{q['kind']}: {q['not_drawn_reason']}"
        by_reason[k] = by_reason.get(k, 0) + q["missing"]
    return {
        "cap_cells": cap,
        "max_attempts": max_attempts,
        "cases": log["cases"],
        "queries_kept": kept,
        "queries_sized": sized,
        "redrawn": len(redrawn),
        "redrawn_share": len(redrawn) / sized if sized else 0.0,
        "redrawn_by_kind": kinds,
        "redrawn_by_form": by_form,
        "redrawn_queries": redrawn,
        "not_drawn": log["not_drawn"],
        "not_drawn_by_kind_and_reason": by_reason,
        "coverage_gaps": log.get("coverage_gaps", []),
        "engine": engine,
    }


def render_size_report(r: dict) -> str:
    out = [
        "# H9 size cap of the case rule",
        "",
        f"L = {r['cap_cells']:,} cells of the largest clique, triangulated before inference. Maximum attempts per kind in a case: {r['max_attempts']}.",
        "",
        (
            "Each query is sized in both forms (R45): the direct form, which H9 judges, and the hub form, reported beside it. A query is redrawn when "
            "**either** form's largest clique is above L, so every kept query has both forms within L."
        ),
        "",
        f"{r['queries_sized']} queries sized, {r['queries_kept']} kept in {r['cases']} cases; **{r['redrawn']} redrawn ({r['redrawn_share']:.2%})**.",
        "",
        "| kind of evidence | redrawn |",
        "|---|---|",
    ]
    for kind in ("all_causes", "hidden_cause", "descendant"):
        out.append(f"| {kind} | {r['redrawn_by_kind'].get(kind, 0)} |")
    bf = r.get("redrawn_by_form")
    if bf:
        out += [
            "",
            "| over L | redrawn |",
            "|---|---|",
            f"| the direct form only (the hub form within L) | {bf['direct_only']} |",
            f"| the hub form only (the direct form within L) | {bf['hub_only']} |",
            f"| both forms | {bf['both']} |",
        ]
        if bf.get("unknown"):
            out.append(f"| not known (sized in one form only) | {bf['unknown']} |")
    out += ["", "## Redrawn queries (each one's largest clique, both forms)", ""]
    if r["redrawn_queries"]:

        def form_cells(q: dict, f: str) -> str:
            v = q.get(f"{f}_largest_clique_cells")
            return "-" if v is None else f"{v:,}"

        out += [
            "| theory | case | kind | query | largest clique, larger form (cells) | direct form | hub form | over L |",
            "|---|---|---|---|---|---|---|---|",
        ]
        out += [
            f"| {q['theory']} | {q['case']} | {q['kind']} | {q['attr']}({q['entity']}) | {q['largest_clique_cells']:,} | "
            f"{form_cells(q, 'direct')} | {form_cells(q, 'hub')} | {', '.join(q.get('forms_over_cap') or ['-'])} |"
            for q in r["redrawn_queries"]
        ]
    else:
        out.append("None.")
    out += ["", "## Not drawn", ""]
    if r["not_drawn"]:
        out += [
            "| theory | case | kind | missing | redrawn for size | max attempts | reason |",
            "|---|---|---|---|---|---|---|",
        ]
        out += [
            f"| {q['theory']} | {q['case']} | {q['kind']} | {q['missing']} | {q['redrawn_for_size']} | {q['max_attempts']} | {q['not_drawn_reason']} |"
            for q in r["not_drawn"]
        ]
        out += [
            "",
            "Missing queries by kind and reason: "
            + "; ".join(f"{k} = {n}" for k, n in sorted(r["not_drawn_by_kind_and_reason"].items())),
        ]
    else:
        out.append("None: every query was drawn within the cap.")
    if r["not_drawn"]:
        out += [
            "",
            (
                "A row here means the case went on without that query: the redraws reached the maximum number of attempts, **or** the world "
                "had no more candidates of that kind after fewer redraws (`redrawn for size` below `max attempts`); `reason` says which (`max_attempts` or `no_candidates`). No new world is drawn."
            ),
        ]
    if r.get("coverage_gaps"):
        out += [
            "",
            "## Coverage: families left without their class B check by a not-drawn query",
            "",
            "No query was moved to fill the gap.",
            "",
            "| theory | family | hidden-cause queries | with a hidden slot instance | to-many family |",
            "|---|---|---|---|---|",
        ]
        out += [
            f"| {g['theory']} | {g['family']} | {g['hidden_cause_queries']} | {g['hidden_slot_queries']} | {g['to_many_family']} |"
            for g in r["coverage_gaps"]
        ]
    if r.get("engine"):
        from .h9_run import render_engine

        out += ["", render_engine(r["engine"])]
    return "\n".join(out) + "\n"


def worlds_report(rows: list[dict]) -> dict:
    """R25: per theory and in total, the share of worlds accepted and the attempts per case (mean and maximum); a case at the bound counts as not drawn."""

    def one(name: str, drawn: int, not_drawn: int, attempts: list[int]) -> dict:
        n = sum(attempts)
        return {
            "theory": name,
            "cases_drawn": drawn,
            "cases_not_drawn": not_drawn,
            "worlds_drawn": n,
            "accepted_share": (drawn / n) if n else 0.0,
            "attempts_mean": (n / len(attempts)) if attempts else 0.0,
            "attempts_max": max(attempts) if attempts else 0,
            "world_attempts_bound": WORLD_ATTEMPTS,
        }

    per = [one(r["theory"], r["cases_drawn"], r["cases_not_drawn"], r["attempts"]) for r in rows]
    every = [a for r in rows for a in r["attempts"]]
    total = one("total", sum(r["cases_drawn"] for r in rows), sum(r["cases_not_drawn"] for r in rows), every)
    return {"per_theory": per, "total": total}


def render_worlds_report(r: dict) -> str:
    out = [
        "# H9 query worlds (R25)",
        "",
        (
            f"Query worlds of {QUERY_ROOTS} root entities at fan-in {QUERY_FAN_IN}, drawn by rejection until every entity has at most {MAX_RELATED} related "
            f"instances; attempts seeded `[seed, case, attempt]`; at most {WORLD_ATTEMPTS} attempts per case, after which the case is **not drawn** "
            "(R25, an R23 outcome)."
        ),
        "",
        "| theory | cases drawn | cases not drawn | worlds drawn | share accepted | attempts per case, mean | maximum |",
        "|---|---|---|---|---|---|---|",
    ]
    for t in [*r["per_theory"], r["total"]]:
        out.append(
            f"| {t['theory']} | {t['cases_drawn']} | {t['cases_not_drawn']} | {t['worlds_drawn']} | {t['accepted_share']:.2%} | {t['attempts_mean']:.2f} | {t['attempts_max']} |"
        )
    return "\n".join(out) + "\n"


def draw_case(
    g,
    theory: dict,
    seed: int,
    case: int,
    cov: dict,
    sizer=None,
    cap: int | None = None,
    world_attempts: int | None = None,
) -> dict | None:
    """A fresh world of the planted theory with at most 8 related instances per entity and 5 queries answered by exact inference.

    With ``sizer`` and ``cap`` (the size cap of the case rule, amendment 4 of the plan and Rommel's decision "b" on #2076) a query above ``cap``
    cells is redrawn inside the world, see :func:`draw_queries`; ``sizer(fixture)`` gives the sizes of each query of a fixture, triangulated as the
    engine does and without inference, in both forms (R45; :func:`mebn_learning.h9_run.size_case`).
    """
    for attempt in range(WORLD_ATTEMPTS if world_attempts is None else world_attempts):
        rng = np.random.default_rng([seed, case, attempt])
        w = _world(rng, g.theory, g.mechanism, QUERY_ROOTS, QUERY_FAN_IN, P_SUBCLASS)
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

        def size_of(q: dict, _fx=fx) -> int:
            return sizer({**_fx, "queries": [q]})[0]

        try:
            trial = {a: dict(v) for a, v in cov.items()}
            drawn = draw_queries(
                w,
                theory,
                order,
                net,
                rng,
                trial,
                size_of if sizer is not None else None,
                cap if sizer is not None else None,
                MAX_ATTEMPTS,
            )
        except ve.TooBig:
            continue
        if drawn is None:
            continue
        queries, stats = drawn
        for a, v in trial.items():
            cov[a].update(v)
        fx["queries"] = queries
        rows, bad = reference_rows(w.schema, w.skeleton)
        assert bad == 0, f"seed {seed} case {case}: the world has {bad} relation rows with no target"
        fx["selection"] = {
            "worlds_drawn": attempt + 1,
            "relation_rows": rows,
            "relation_rows_without_target": bad,
            **stats,
        }
        return fx
    return None  # R25: a case that reaches the maximum is reported as not drawn (an R23 outcome), never skipped quietly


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
        nargs="?",
        const=-1,
        default=None,
        help="the size cap of the case rule: a query whose largest clique, triangulated before inference, has more cells than this in either form "
        "(the direct form H9 judges or the hub form beside it, R45) is redrawn "
        "(same kind, same world, seeded; MAX_ATTEMPTS then 'not drawn'). Without a value it is SIZE_CAP_CELLS, which the run freeze sets and "
        "which fails while unset; a value is for development. Needs the Java side.",
    )
    p.add_argument(
        "--classpath",
        help="with --cap: the Java class path (default: $MEBN_LEARNING_CLASSPATH or the cached bridge jar)",
    )
    p.add_argument("--java", help="with --cap: the java executable")
    p.add_argument(
        "--allow-old-core",
        action="store_true",
        help="with --cap: size with a core that lacks #2109/#2151 (logged and recorded); a freeze run never sets it",
    )
    args = p.parse_args(argv)
    if args.allow_old_core and args.cap == -1:
        p.error(
            "--allow-old-core is for a comparison with a --cap CELLS value; the cap of the freeze (--cap without a value) never uses it"
        )
    cap = resolve_cap(args.cap)
    sizer = None
    engine = None
    if cap is not None:
        # the sizes decide which queries a frozen case keeps: size them with the frozen engine or not at all (exit 4)
        from . import h9_run

        engine, refused = h9_run.check_engine(
            args.classpath, args.java, args.allow_old_core, require_citable=args.cap == -1
        )
        if refused:
            return refused
    log: dict = {"cases": 0, "queries_kept": 0, "redrawn": [], "not_drawn": [], "coverage_gaps": [], "worlds": []}
    seeds = args.seeds if args.seeds is not None else iter(range(1, 1000))
    done, skipped = 0, []
    for seed in seeds:
        if args.seeds is None and done == 20:
            break
        cfg = training_config()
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
        if cap is not None:
            name = f"h9-{seed:02d}"
            sizer = partial(h9_run.size_case, theory, name=name, classpath=args.classpath, java=args.java)
        worlds = {"theory": d.name, "cases_drawn": 0, "cases_not_drawn": 0, "attempts": []}
        log["worlds"].append(worlds)
        for case in range(CASES):
            fx = draw_case(g, theory, seed, case, cov, sizer, cap)
            if fx is None:
                worlds["cases_not_drawn"] += 1
                worlds["attempts"].append(WORLD_ATTEMPTS)
                log["not_drawn"].append(
                    {
                        "theory": d.name,
                        "case": case,
                        "kind": "case",
                        "missing": QUERIES,
                        "redrawn_for_size": 0,
                        "max_attempts": WORLD_ATTEMPTS,
                        "not_drawn_reason": "max_world_attempts",
                    }
                )
                continue
            worlds["cases_drawn"] += 1
            worlds["attempts"].append(fx["selection"]["worlds_drawn"])
            sel = fx["selection"]
            if "size_cap_cells" in sel:
                log["cases"] += 1
                log["queries_kept"] += len(fx["queries"])
                log["redrawn"] += [{"theory": f"h9-{seed:02d}", "case": case, **r} for r in sel["size_redrawn"]]
                log["not_drawn"] += [{"theory": f"h9-{seed:02d}", "case": case, **r} for r in sel["size_not_drawn"]]
            checked += fx["selection"]["relation_rows"]
            left_out += fx["selection"]["relation_rows_without_target"]
            (d / f"case-{case:02d}.json").write_text(json.dumps(fx) + "\n")
        if cap is not None and any(r["theory"] == d.name and r["kind"] == "hidden_cause" for r in log["not_drawn"]):
            # only a not-drawn hidden-cause query can leave a family without its class B check
            asked = {r["attr"] for r in log["redrawn"] if r["theory"] == d.name and r["kind"] == "hidden_cause"}
            gaps = coverage_gaps(d.name, cov, asked)
            for g in gaps:
                cov[g["family"]]["unchecked_reason"] = "size_cap"  # marked in coverage.json, and listed in size-cap.md
            log["coverage_gaps"] += gaps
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
    if cap is not None:
        report = size_report(cap, MAX_ATTEMPTS, log, engine)
        (args.out / "size-cap.json").write_text(json.dumps(report, indent=1) + "\n")
        (args.out / "size-cap.md").write_text(render_size_report(report))
        print(
            f"size cap {cap:,} cells: {report['queries_kept']} queries kept, {report['redrawn']} redrawn for size "
            f"({report['redrawn_share']:.2%} of the {report['queries_sized']} sized), {len(report['not_drawn'])} not drawn"
        )
    report_worlds = worlds_report(log["worlds"])
    (args.out / "worlds.json").write_text(json.dumps(report_worlds, indent=1) + "\n")
    (args.out / "worlds.md").write_text(render_worlds_report(report_worlds))
    print(
        f"worlds: {report_worlds['total']['cases_drawn']} cases drawn, {report_worlds['total']['cases_not_drawn']} not drawn; "
        f"{report_worlds['total']['accepted_share']:.2%} of {report_worlds['total']['worlds_drawn']} worlds accepted, attempts per case mean "
        f"{report_worlds['total']['attempts_mean']:.2f}, maximum {report_worlds['total']['attempts_max']}"
    )
    (args.out / "seeds.json").write_text(json.dumps({"skipped_without_a_parent": skipped}) + "\n")
    print("seeds skipped (the learned theory has no parent):", skipped)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
