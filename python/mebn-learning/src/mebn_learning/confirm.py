"""The confirmatory measures H1, H2, H6 A and H6 B of the evaluation plan (sections 3.1, 4 and 5), ported from the pilot.

What is measured (plan section 5) and how it is decided (section 1, rules 4 to 6):

* **H1** (G-main at 100, 200 and 500 root entities): slot F1 of A0 minus the one-row baseline ``ONE``, the same
  theories; ``FLAT`` (the join-flattened table) is a secondary. Supported if the interval lies above +0.05 at each size,
  refuted if it reaches 0 at any.
* **H2** (G-main): (a) exact recovery of a planted gate at 200 and false gates on families with parents and no planted
  gate at 50, 100, 200 and 500; (b) held-out log-likelihood on gated families at 100, 200 and 500 of A0 with gate
  search against A0 without it (interval above 0 at each size) and against the context used as an ordinary parent
  (pooled over the three sizes, interval above -0.005 nats).
* **H6 A and B** (G-shift at 200 root entities, trained at fan-in 3, tested at 1, 3, 6 and 12; families whose planted
  table has a to-many parent): A, excess log-loss of ``ONE`` minus that of A0 at fan-in 1, 6 and 12 (each interval
  above 0); B, excess of A0 at fan-in 6 and at 12 minus its excess at 3 (each interval below +0.01 nats).

The learner is the package's own (``learn.map_family``, which is what ``learn`` runs, with gate search); the candidate
slots of a family are all typed paths of length up to 2 to earlier templates, not the pilot's planted slots plus four
distractors. Every data set comes from ``generate.generate_config`` with the seed given by :class:`seeds.SeedPlan`:
item *i* of data set ``G-main/200`` uses the base seed of that name plus *i*. The intervals are uncorrected; the share
of resamples on the wrong side of each threshold is printed for Holm's correction in the study report.
"""

from __future__ import annotations

import datetime
import itertools
import json
import math
import os
import platform
import sys
from concurrent.futures import ProcessPoolExecutor
from dataclasses import asdict, dataclass
from pathlib import Path

import numpy as np
from scipy.special import gammaln

from . import bootstrap as bs
from . import measure as h6c_dev
from .configs import preset
from .core import (
    PRIOR_BDEU1,
    Gate,
    Grounder,
    Slot,
    candidate_slots,
    check_prior,
    config_index,
    fitted_table,
    log_ml,
    prior_kwargs,
)
from .generate import Generated, generate_config
from .learn import family_noisy_or, map_family
from .measure import shift_inputs, slot_key, to_many_parents, training_checks
from .noisy_or import REGISTERED_MARGIN
from .seeds import SeedPlan

GMAIN_SIZES = (10, 20, 50, 100, 200, 500)  # the six G-main sizes of plan sections 2.1 and 8
H1_SIZES = GMAIN_SIZES  # H1 is measured at all six; only the primary sizes carry a test
H1_TEST_SIZES = (100, 200, 500)  # H1's primary tests
H2_FALSE_GATE_FROM = 50  # H2 false gates are tested from 50; 10 and 20 are rows for the curves
H2_GAIN_SIZES = (100, 200, 500)
H2_RECOVERY_SIZE = 200
SHIFT_SIZE = 200
FAN_INS = (1, 3, 6, 12)
H6C_SIZE = 200  # G-out/noisy-or/200 and G-shift/200 root entities for training
H6C_TEST_SIZE = 150  # root entities of the test world (fan-in 12), as in the development measure
THEORIES = 200  # theories per data set in the plan (section 2.1)


# ----------------------------------------------------------------------------------------------
# Pieces shared by the measures
# ----------------------------------------------------------------------------------------------


def _candidates(g: Generated, child: str) -> list[Slot]:
    order = g.theory.order
    return candidate_slots(g.schema, child, 2, allowed=set(order[: order.index(child)]))


def _one_columns(rng: np.random.Generator, gr: Grounder, etype: str, slots: list[Slot], values) -> tuple[list, list]:
    """ONE: for every slot, the state of one random related instance (state ``r`` means "no instance")."""
    cols, cards = [], []
    for s in slots:
        c = gr.counts(etype, s, values)
        d = c.sum(axis=1)
        rs = c.shape[1]
        u = rng.random(len(d)) * np.maximum(d, 1)
        pick = (c.cumsum(axis=1) <= u[:, None]).sum(axis=1).clip(max=rs - 1)
        pick[d == 0] = rs
        cols.append(pick)
        cards.append(rs + 1)
    return cols, cards


def _best_one_set(y, r, cols, cards, base) -> tuple[int, ...]:
    """The parent set (at most two slots) with the best BDeu marginal likelihood plus the uniform prior, ONE's score."""
    best, best_val = (), -np.inf
    for k in range(3):
        for combo in itertools.combinations(range(len(cols)), k):
            val = log_ml(y, r, [cols[j] for j in combo], [cards[j] for j in combo]) + k * base
            if val > best_val:
                best, best_val = combo, val
    return best


def _flat_logml(y, r, count_mats, weights, alpha=1.0) -> float:
    """BDeu on the join-flattened table, from influence counts (as in the pilot)."""
    n = len(y)
    joint = weights.astype(float)[:, None]
    for c in count_mats:
        joint = (joint[:, :, None] * c[:, None, :]).reshape(n, -1)
    q = joint.shape[1]
    counts = np.zeros((q, r))
    for v in range(r):
        counts[:, v] = joint[y == v].sum(axis=0)
    a = alpha / (q * r)
    nj = counts.sum(axis=1)
    return float((gammaln(a * r) - gammaln(a * r + nj)).sum() + (gammaln(a + counts) - gammaln(a)).sum())


def _best_flat_set(gr, etype, y, r, cand, values, base) -> tuple[int, ...]:
    cmats = [gr.counts(etype, s, values) for s in cand]
    degs = [c.sum(axis=1) for c in cmats]
    best, best_val = (), -np.inf
    for k in range(3):
        for combo in itertools.combinations(range(len(cand)), k):
            wgt = np.ones(len(y))
            for j in range(len(cand)):
                if j not in combo:
                    wgt = wgt * degs[j]
            val = _flat_logml(y, r, [cmats[j] for j in combo], wgt) + k * base
            if val > best_val:
                best, best_val = combo, val
    return best


def _planted_loglik(fam, gt: Grounder, a, tvals, child) -> float:
    """Mean log-likelihood of the child under the planted family on a (test) world."""
    cols, cards = zip(*[gt.column(a.etype, f, tvals) for f in fam.features]) if fam.features else ((), ())
    cfg, _ = config_index(list(cols), list(cards), gt.skel.n[a.etype])
    p = fam.table[cfg]
    if fam.gate is not None:
        p = np.where(gt.gate_mask(fam.gate, a.etype)[:, None], p, fam.default[None, :])
    return float(np.log(p[np.arange(len(cfg)), tvals[child]]).mean())


def _planted_ll_vec(fam, gt: Grounder, a, tvals, child) -> np.ndarray:
    """Log-likelihood of the child under the planted family, per grounding of a (test) world."""
    cols, cards = zip(*[gt.column(a.etype, f, tvals) for f in fam.features]) if fam.features else ((), ())
    cfg, _ = config_index(list(cols), list(cards), gt.skel.n[a.etype])
    p = fam.table[cfg]
    if fam.gate is not None:
        p = np.where(gt.gate_mask(fam.gate, a.etype)[:, None], p, fam.default[None, :])
    return np.log(p[np.arange(len(cfg)), tvals[child]])


def _a0_ll_rows(train: Generated, test: Generated, child: str, feats, gate, prior: str = PRIOR_BDEU1):
    """A0's table on a test world: the log-likelihood per test grounding, the table row of each, and the training
    groundings behind each row (the default row of a gated table is one more row). ``prior`` is A0's prior over table
    cells (``BDeu1``, as registered, or ``CELL1`` for A0-``CELL1``; plan 1.7, section 3.1)."""
    a = train.schema.attr(child)
    g = Grounder(train.schema, train.skeleton)
    gt = Grounder(test.schema, test.skeleton)
    cols, cards = zip(*[g.column(a.etype, f, train.values) for f in feats]) if feats else ((), ())
    cols, cards = list(cols), list(cards)
    mask = None if gate is None else g.gate_mask(gate, a.etype)
    table = fitted_table(train.values[child], a.r, cols, cards, 1.0, mask, **prior_kwargs(prior))
    tcols = [gt.column(a.etype, f, test.values)[0] for f in feats]
    tcfg, q = config_index(tcols, cards, test.skeleton.n[a.etype])
    cfg, _ = config_index(cols, cards, train.skeleton.n[a.etype])
    if gate is not None:
        tcfg = np.where(gt.gate_mask(gate, a.etype), tcfg, q)
        cfg = np.where(mask, cfg, q)
    cases = np.bincount(cfg, minlength=len(table))
    return np.log(table[tcfg, test.values[child]]), tcfg, cases


LOW_SUPPORT = 20  # H6 secondary: rows fitted on fewer training groundings than this


def _heldout(
    train: Generated, test: Generated, child: str, feats, gate, extra_subs=(), prior: str = PRIOR_BDEU1
) -> float:
    """Mean held-out log-likelihood of a table (parents ``feats``, optional ``gate``, optional extra context columns),
    fitted under ``prior`` (the prior of the A0 arm the table belongs to)."""
    a = train.schema.attr(child)
    g = Grounder(train.schema, train.skeleton)
    gt = Grounder(test.schema, test.skeleton)
    cols, cards = zip(*[g.column(a.etype, f, train.values) for f in feats]) if feats else ((), ())
    cols, cards = list(cols), list(cards)
    tcols = [gt.column(a.etype, f, test.values)[0] for f in feats]
    for s in extra_subs:  # the context as an ordinary parent: its 0/1 column
        cols.append(train.skeleton.sub[s].astype(np.int64))
        cards.append(2)
        tcols.append(test.skeleton.sub[s].astype(np.int64))
    mask = None if gate is None else g.gate_mask(gate, a.etype)
    table = fitted_table(train.values[child], a.r, cols, cards, 1.0, mask, **prior_kwargs(prior))
    cfg, q = config_index(tcols, cards, test.skeleton.n[a.etype])
    if gate is not None:
        cfg = np.where(gt.gate_mask(gate, a.etype), cfg, q)
    return float(np.log(table[cfg, test.values[child]]).mean())


_slot_key = slot_key


def _chosen(feats) -> list:
    """R20: the slots of a learned family with their aggregation, sorted by slot key so that the bytes are stable."""
    return sorted(([_slot_key(f.slot), list(f.agg)] for f in feats), key=lambda x: x[0])


def _planted_facts(fam, learned_feats, gr: Grounder, etype: str, values) -> dict:
    """What the records carry for W5: the aggregator of each recovered planted slot, whether a planted parent is to-many,
    and for each planted parent (with its planted aggregator) the share of child groundings whose aggregated column
    is outside its most frequent value (plan section 2.1)."""
    planted = {f.slot: f for f in fam.features}
    recovered = [
        {"slot": _slot_key(f.slot), "agg": list(f.agg), "planted_agg": list(planted[f.slot].agg)}
        for f in learned_feats
        if f.slot in planted
    ]
    outside = {}
    for f in fam.features:
        col, card = gr.column(etype, f, values)  # the aggregated column: one value per child grounding
        n = len(col)
        outside[_slot_key(f.slot)] = float(1.0 - np.bincount(col, minlength=card).max() / n) if n else None
    return {
        "recovered_aggs": recovered,
        "planted_to_many": bool(any(not st.fwd for f in fam.features for st in f.slot.path)),
        "planted_share_outside_mode": outside,
    }


WORLDS = "#worlds"  # suffix of the key of a data set's world records (realised related instances)


def _world_rows(seed: int, size: int, gs) -> list[dict]:
    """One marker per world of a theory with its realised related instances per relation (``generate.world_stats``)."""
    worlds = {"train": gs.train, **{f"test{k}": t for k, t in gs.tests.items()}}
    return [{"seed": seed, "size": size, "world": w, "stats": g.stats} for w, g in worlds.items()]


def _gate_key(gate: Gate | None):
    return None if gate is None else [gate.sub, bool(gate.positive)]


# ----------------------------------------------------------------------------------------------
# One theory of G-main (H1 and H2) and one theory of G-shift (H6)
# ----------------------------------------------------------------------------------------------


def _with_prior(args, n: int) -> tuple:
    """A worker's argument tuple of ``n`` items, plus A0's prior over table cells: the optional last item (#2479)."""
    if len(args) == n:
        return (*args, PRIOR_BDEU1)
    if len(args) == n + 1:
        return (*args[:n], check_prior(args[n]))
    raise ValueError(f"expected {n} or {n + 1} arguments, got {len(args)}")


def _arm_priors(prior: str, baselines=()) -> dict:
    """The prior over table cells of every arm of a record: A0's, and the baselines' registered BDeu1 (plan 1.7, 3.1)."""
    return {"a0": prior, **{b: PRIOR_BDEU1 for b in baselines}}


def gmain_theory(args) -> list[dict]:
    """The records (one per family with candidate slots) of one G-main theory: H1 and H2 measures together.

    ``args`` = (seed, size, flags) with flags a set of the parts to compute: "h1" (ONE and FLAT) and "h2" (gates).
    The test world is a fresh draw from the same theory with the same number of root entities (fan-in 3).
    An optional fourth item is A0's prior over table cells (default ``BDeu1``, as registered; ``CELL1`` runs every A0
    arm as A0-``CELL1``, plan 1.7, section 3.1). ONE and FLAT keep their registered settings either way, and a record
    made with ``CELL1`` names the prior of every arm (``arm_priors``); a default record is what it was.
    """
    seed, size, flags, prior = _with_prior(args, 3)
    cfg = preset("G-main", root_entities=size, test_root_entities=size, test_fan_ins=(3,))
    try:
        gs = generate_config(seed, cfg)
    except ValueError as e:  # not expected for G-main; the theory is dropped and the report says so
        return [_dropped(seed, size, f"the generator failed: {e}")]
    train, test = gs.train, gs.tests[3]
    gr = Grounder(train.schema, train.skeleton)
    gt = Grounder(test.schema, test.skeleton)
    rng = np.random.default_rng([seed, 1])
    rows = []
    for child in train.theory.order:
        fam = train.theory.families[child]
        a = train.schema.attr(child)
        cand = _candidates(train, child)
        if not cand:
            continue
        true_slots = {f.slot for f in fam.features}
        m = map_family(
            train.schema, gr, train.values, child, cand, 2, True, **prior_kwargs(prior)
        )  # A0, with gate search
        pred = {f.slot for f in m["feats"]}
        rec = {
            "seed": seed,
            "size": size,
            "child": child,
            "n_true": len(true_slots),
            "gate_true": _gate_key(fam.gate),
            "gate_pred": _gate_key(m["gate"]),
            "a0": [len(pred & true_slots), len(pred - true_slots), len(true_slots - pred)],
            # R20: the slots each arm chose, by key in a fixed (sorted) order; for A0 with the aggregation of each
            "true_slots": sorted(_slot_key(s) for s in true_slots),
            "a0_slots": _chosen(m["feats"]),
        }
        nog = map_family(
            train.schema, gr, train.values, child, cand, 2, False, **prior_kwargs(prior)
        )  # A0 without gate search
        pred_nog = {f.slot for f in nog["feats"]}
        rec["a0_nogate"] = [len(pred_nog & true_slots), len(pred_nog - true_slots), len(true_slots - pred_nog)]
        rec["a0_nogate_slots"] = _chosen(nog["feats"])
        rec.update(_planted_facts(fam, m["feats"], gr, a.etype, train.values))
        if "h1" in flags:
            y = train.values[child]
            base = math.log(1.0 / len(cand))
            cols, cards = _one_columns(rng, gr, a.etype, cand, train.values)
            one = {cand[j] for j in _best_one_set(y, a.r, cols, cards, base)}
            flat = {cand[j] for j in _best_flat_set(gr, a.etype, y, a.r, cand, train.values, base)}
            rec["one"] = [len(one & true_slots), len(one - true_slots), len(true_slots - one)]
            rec["flat"] = [len(flat & true_slots), len(flat - true_slots), len(true_slots - flat)]
            rec["one_slots"] = sorted(_slot_key(s) for s in one)
            rec["flat_slots"] = sorted(_slot_key(s) for s in flat)
        if "h2" in flags and fam.gate is not None:
            subs = train.schema.subs.get(a.etype, [])
            rec["ll_gate"] = _heldout(train, test, child, m["feats"], m["gate"], prior=prior)
            rec["ll_nogate"] = _heldout(train, test, child, nog["feats"], None, prior=prior)
            rec["ll_asparent"] = _heldout(train, test, child, nog["feats"], None, extra_subs=subs, prior=prior)
            rec["ll_true"] = _planted_loglik(fam, gt, a, test.values, child)
        if prior != PRIOR_BDEU1:
            rec["arm_priors"] = _arm_priors(prior, ("one", "flat") if "h1" in flags else ())
        rows.append(rec)
    return (rows or [_dropped(seed, size, "no family with candidate slots")]) + _world_rows(seed, size, gs)


def gshift_theory(args) -> list[dict]:
    """The records of one G-shift theory: for each family with a planted to-many parent, excess log-loss per fan-in.

    ``args`` = (seed, size). Excess = planted minus model mean log-likelihood on a fresh world at that fan-in, for A0
    (structure by the relational score, table fitted on the training world) and for ``ONE``. An optional third item is
    A0's prior over table cells, as in :func:`gmain_theory`; ``ONE`` keeps its registered settings.
    """
    seed, size, prior = _with_prior(args, 2)
    cfg = preset("G-shift", root_entities=size, test_fan_ins=FAN_INS)
    try:
        gs = generate_config(seed, cfg)
    except ValueError as e:
        return [_dropped(seed, size, f"the generator failed: {e}")]
    train = gs.train
    gr = Grounder(train.schema, train.skeleton)
    rng = np.random.default_rng([seed, 1])
    rows = []
    for child in train.theory.order:
        fam = train.theory.families[child]
        if not any(not st.fwd for f in fam.features for st in f.slot.path):
            continue  # the family's planted table has no to-many parent
        a = train.schema.attr(child)
        cand = _candidates(train, child)
        m = map_family(train.schema, gr, train.values, child, cand, 2, True, **prior_kwargs(prior))
        base = math.log(1.0 / len(cand))
        y = train.values[child]
        cols, cards = _one_columns(rng, gr, a.etype, cand, train.values)
        one_set = _best_one_set(y, a.r, cols, cards, base)
        one_table = fitted_table(y, a.r, [cols[j] for j in one_set], [cards[j] for j in one_set], 1.0, None)
        ex_a0, ex_one, low = {}, {}, {}
        m["values"] = train.values
        parents, deg = shift_inputs(gr, a, fam, train.values, m)
        checks = {
            **training_checks(gr, a, y, m, deg, parents, **prior_kwargs(prior)),
            "bic_gain_slots": None,
        }
        wgr = {"train": (gr, train.values)}
        wgr.update({f"test{k}": (Grounder(t.schema, t.skeleton), t.values) for k, t in gs.tests.items()})
        planted_parents = to_many_parents(fam, a, wgr)
        no = family_noisy_or(train.schema, gr, train.values, child, cand, m, REGISTERED_MARGIN)
        if no is not None:
            checks["bic_gain_slots"] = float(no["bic_gain_slots"])
        for k, test in gs.tests.items():
            gt = Grounder(test.schema, test.skeleton)
            ll_true_vec = _planted_ll_vec(fam, gt, a, test.values, child)
            ll_true = float(ll_true_vec.mean())
            ll_vec, rows_of, cases = _a0_ll_rows(train, test, child, m["feats"], m["gate"], prior)
            ll_a0 = float(ll_vec.mean())
            on_low = cases[rows_of] < LOW_SUPPORT  # test groundings whose row had few training groundings
            low[str(k)] = {
                "excess_low": float((ll_true_vec - ll_vec)[on_low].sum() / len(ll_vec)),
                "share_low": float(on_low.mean()),
            }
            ocols, _ = _one_columns(rng, gt, a.etype, [cand[j] for j in one_set], test.values)
            ocfg, _ = config_index(ocols, [cards[j] for j in one_set], test.skeleton.n[a.etype])
            ll_one = float(np.log(one_table[ocfg, test.values[child]]).mean())
            ex_a0[str(k)] = ll_true - ll_a0
            ex_one[str(k)] = ll_true - ll_one
        row = {
            "seed": seed, "size": size, "child": child, "ex_a0": ex_a0, "ex_one": ex_one,
            "low_support": low, "checks": checks, "planted_parents": planted_parents,
        }  # fmt: skip
        if prior != PRIOR_BDEU1:
            row["arm_priors"] = {**_arm_priors(prior, ("one",)), "checks": prior}
        rows.append(row)
    return (rows or [_dropped(seed, size, "no family with a planted to-many parent")]) + _world_rows(seed, size, gs)


def gout_theory(args) -> list[dict]:
    """H6 part C, benefit: one G-out noisy-or theory (the record of ``measure.benefit_one``), or a drop marker."""
    seed, size, margin, prior = _with_prior(args, 3)
    s = h6c_dev.Settings(seed0=seed, theories=1, root_entities=size, test_root_entities=H6C_TEST_SIZE, margin=margin)
    # the default call is the one made before #2479, so the registered path is unchanged
    r = h6c_dev.benefit_one(seed, s) if prior == PRIOR_BDEU1 else h6c_dev.benefit_one(seed, s, prior=prior)
    if r is None:
        return [
            _dropped(
                seed,
                size,
                "the generator could not make the theory (no template takes the mechanism, or another generator error)",
            )
        ]
    worlds = [{"seed": seed, "size": size, "world": w, "stats": st} for w, st in r.pop("world_stats").items()]
    return [r, *worlds]


def gshift_false_theory(args) -> list[dict]:
    """H6 part C, false selection: the G-shift families with a to-many planted parent that BIC gives the noisy-or."""
    seed, size, margin, prior = _with_prior(args, 3)
    s = h6c_dev.Settings(seed0=seed, theories=1, root_entities=size, margin=margin)
    try:
        gs = generate_config(seed, preset("G-shift", root_entities=size, test_fan_ins=()))
    except ValueError as e:
        return [_dropped(seed, size, f"the generator failed: {e}")]
    rows = (
        h6c_dev.false_selection_one(seed, s, gs)
        if prior == PRIOR_BDEU1
        else h6c_dev.false_selection_one(seed, s, gs, prior=prior)
    )
    return (rows or [_dropped(seed, size, "no family with a planted to-many parent and a noisy-or candidate")]) + (
        _world_rows(seed, size, gs)
    )


def _dropped(seed: int, size: int, reason: str) -> dict:
    """The marker a worker returns for a theory that gives no records; the report counts it with its reason."""
    return {"seed": seed, "size": size, "dropped": reason}


def _run(fn, jobs_args: list, jobs: int, name: str, drops: dict, records: dict) -> list[dict]:
    """Run ``fn`` over the argument tuples (in processes when ``jobs`` > 1); concatenate the records.

    Theories that gave no records are not hidden: ``drops[name]`` collects (seed, reason) for the report.
    """
    if jobs <= 1:
        out = [fn(a) for a in jobs_args]
    else:
        with ProcessPoolExecutor(max_workers=jobs) as ex:
            out = list(ex.map(fn, jobs_args, chunksize=2))
    rows = [r for part in out for r in part]
    drops[name] = [(r["seed"], r["dropped"]) for r in rows if "dropped" in r]
    records[name + WORLDS] = [r for r in rows if "world" in r]
    records[name] = [r for r in rows if "dropped" not in r and "world" not in r]
    return records[name]


# ----------------------------------------------------------------------------------------------
# Tests, intervals and verdicts
# ----------------------------------------------------------------------------------------------


# The decision rules, one per kind of primary test, each returning (supported, refuted) for rule 5 (plan section 1).
# H1 has its own refute condition; for H2 and H6 section 5 says "refuted if any of these fails", so refuted is
# "not supported". They are functions so that the boundaries can be tested.


def h1_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H1: supported if the interval lies above +0.05; refuted if it reaches 0 (lower end at or below 0)."""
    return iv.lo > 0.05, iv.lo <= 0


def recovery_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H2 (a) recovery: supported if the interval lies at or above 0.70; otherwise refuted."""
    return iv.lo >= 0.70, iv.lo < 0.70


def false_gate_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H2 (a) false gates: supported if the interval lies at or below 0.05; otherwise refuted."""
    return iv.hi <= 0.05, iv.hi > 0.05


def gain_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H2 (b) gain over no context, and H6 (A) lead over ONE: supported if the interval lies above 0; else refuted."""
    return iv.lo > 0, iv.lo <= 0


def as_parent_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H2 (b) against the context as a parent: supported if the interval lies above -0.005 nats; else refuted."""
    return iv.lo > -0.005, iv.lo <= -0.005


def benefit_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H6 (C) benefit (R1): supported if the upper end of the interval is below -0.10 nats; otherwise refuted."""
    return iv.hi < -0.10, iv.hi >= -0.10


def false_selection_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H6 (C) false selection (R2): supported if the upper end of the interval is at most 0.05; otherwise refuted."""
    return iv.hi <= 0.05, iv.hi > 0.05


def excess_rule(iv: bs.Interval) -> tuple[bool, bool]:
    """H6 (B): supported if the interval lies below +0.01 nats; otherwise refuted."""
    return iv.hi < 0.01, iv.hi >= 0.01


@dataclass
class Test:
    """One primary test: its name, the statistic with interval, the threshold and the outcome of rule 5."""

    name: str
    point: float
    lo: float
    hi: float
    claim: str  # "above" or "below"
    threshold: float
    verdict: str
    wrong_side: float
    n_clusters: int
    note: str = ""
    k: int = 0  # resamples not on the claimed side (ruling R10); with ``resamples`` it gives wrong_side exactly
    resamples: int = 0


def _per_theory(rows: list[dict], value) -> tuple[list[int], np.ndarray]:
    """Group family records by theory; ``value(rows_of_one_theory)`` gives the theory's number or None to skip."""
    by: dict[int, list[dict]] = {}
    for r in rows:
        by.setdefault(r["seed"], []).append(r)
    seeds, vals = [], []
    for s in sorted(by):
        v = value(by[s])
        if v is not None:
            seeds.append(s)
            vals.append(v)
    return seeds, np.array(vals, dtype=float)


def _test(name, iv: bs.Interval, claim, threshold, supported, refuted, n, note="", inclusive=False) -> Test:
    return Test(
        name,
        iv.point,
        iv.lo,
        iv.hi,
        claim,
        threshold,
        bs.rule5(supported, refuted),
        iv.wrong_side(threshold, claim, inclusive),
        n,
        note,
        iv.wrong_count(threshold, claim, inclusive),
        len(iv.draws),
    )


def _mean_diff(rows, key_a, key_b, select=lambda r: True):
    """Per-theory mean over selected families of ``key_a - key_b`` (key functions of a record)."""

    def value(rs):
        v = [key_a(r) - key_b(r) for r in rs if select(r)]
        return float(np.mean(v)) if v else None

    return _per_theory(rows, value)


@dataclass
class Result:
    """What a measure returns: the primary tests, extra tables and the header facts needed by the report."""

    name: str
    tests: list[Test]
    extras: list[str]
    verdict: str
    streams: list[str]
    theories: int
    resamples: int
    drops: dict | None = None  # data set -> [(seed, reason)] of theories that gave no records
    records: dict | None = None  # data set -> the family records every test was computed from


def h1(
    plan: SeedPlan,
    theories: int = THEORIES,
    sizes=H1_SIZES,
    jobs: int = 1,
    resamples: int = bs.RESAMPLES,
    test_sizes=H1_TEST_SIZES,
) -> Result:
    """H1: slot F1 of A0 minus ONE at each size (primary); FLAT as a secondary."""
    tests, extra, rows_only, streams, drops = [], [], [], ["bootstrap/H1"], {}
    records: dict = {}
    boot = plan.base("bootstrap/H1")
    for si, size in enumerate(sizes):
        name = f"G-main/{size}"
        streams.append(name)
        base = plan.base(name)
        rows = _run(gmain_theory, [(base + i, size, {"h1"}) for i in range(theories)], jobs, name, drops, records)
        _, arr = _per_theory_counts(rows, ("a0", "one", "flat"))
        for tag, cols in (("ONE", [0, 1, 2, 3, 4, 5]), ("FLAT", [0, 1, 2, 6, 7, 8])):
            iv = bs.cluster_bootstrap(arr[:, cols], bs.f1_difference_stat, boot + si, resamples)
            if tag == "ONE" and size not in test_sizes:
                rows_only.append(
                    f"| {size} | {len(arr)} | {iv.point:+.3f} | [{iv.lo:+.3f}, {iv.hi:+.3f}] | "
                    f"{bs.f1_stat(arr[:, [0, 1, 2]][None])[0]:.3f} | {bs.f1_stat(arr[:, [3, 4, 5]][None])[0]:.3f} |"
                )
            elif tag == "ONE":
                tests.append(
                    _test(
                        f"H1: slot F1, A0 minus ONE, {size} root entities",
                        iv, "above", 0.05, *h1_rule(iv), len(arr),
                    )
                )  # fmt: skip
            else:
                extra.append(
                    f"| {size} | {len(arr)} | {iv.point:+.3f} | [{iv.lo:+.3f}, {iv.hi:+.3f}] | "
                    f"{bs.f1_stat(arr[:, [0, 1, 2]][None])[0]:.3f} | {bs.f1_stat(arr[:, [6, 7, 8]][None])[0]:.3f} |"
                )
    extras = [
        "## Sizes without a test (for the report's curves)",
        "",
        "| root entities | theories | F1 A0 minus ONE | 95% interval | F1 A0 | F1 ONE |",
        "|---|---|---|---|---|---|",
        *rows_only,
        "",
        "## Secondary: against FLAT (the join-flattened table)",
        "",
        "| root entities | theories | F1 A0 minus FLAT | 95% interval | F1 A0 | F1 FLAT |",
        "|---|---|---|---|---|---|",
        *extra,
    ]
    return Result(
        "H1", tests, extras, bs.combine([t.verdict for t in tests]), streams, theories, resamples, drops, records
    )


def _per_theory_counts(rows: list[dict], keys: tuple[str, ...]) -> tuple[list[int], np.ndarray]:
    """One row per theory: the summed (tp, fp, fn) of each key, concatenated."""
    by: dict[int, list[dict]] = {}
    for r in rows:
        by.setdefault(r["seed"], []).append(r)
    seeds = sorted(by)
    arr = np.array([[x for k in keys for x in np.sum([r[k] for r in by[s]], axis=0)] for s in seeds], dtype=float)
    return seeds, arr.reshape(len(seeds), 3 * len(keys))


def h2(
    plan: SeedPlan,
    theories: int = THEORIES,
    sizes=GMAIN_SIZES,
    jobs: int = 1,
    resamples: int = bs.RESAMPLES,
    recovery_size: int = H2_RECOVERY_SIZE,
    gain_sizes=H2_GAIN_SIZES,
    false_gate_from: int = H2_FALSE_GATE_FROM,
) -> Result:
    """H2: gate recovery, false gates, and the held-out gain of gate search over no context and over the context as a parent."""
    tests, streams, drops = [], ["bootstrap/H2"], {}
    records: dict = {}
    boot = plan.base("bootstrap/H2")
    recs: dict[int, list[dict]] = {}
    for size in sizes:
        streams.append(f"G-main/{size}")
        base = plan.base(f"G-main/{size}")
        recs[size] = _run(
            gmain_theory, [(base + i, size, {"h2"}) for i in range(theories)], jobs, f"G-main/{size}", drops, records
        )
    extras = [
        "## Gate recovery and false gates",
        "",
        "| root entities | gated families | recovered exactly | ungated families with parents | false gates |",
        "|---|---|---|---|---|",
    ]
    for si, size in enumerate(sizes):
        rows = recs[size]
        gated = [r for r in rows if r["gate_true"] is not None]
        ungated = [r for r in rows if r["gate_true"] is None and r["n_true"] > 0]
        rec = np.mean([r["gate_pred"] == r["gate_true"] for r in gated]) if gated else float("nan")
        fg = np.mean([r["gate_pred"] is not None for r in ungated]) if ungated else float("nan")
        extras.append(f"| {size} | {len(gated)} | {rec:.3f} | {len(ungated)} | {fg:.3f} |")
        if size == recovery_size:
            # the pooled rate (hits over gated families) is the statistic, and its interval decides (rule 5)
            _seeds, arr = _per_theory(rows, _recovery_counts)
            iv = bs.cluster_bootstrap(arr, bs.ratio_stat, boot + 1, resamples)
            tests.append(
                _test(
                    f"H2 (a): exact gate recovery, {size} root entities",
                    iv, "above", 0.70, *recovery_rule(iv), len(arr), "", True,
                )
            )  # fmt: skip
        if size >= false_gate_from:
            _seeds, arr = _per_theory(rows, _false_gate_counts)
            iv = bs.cluster_bootstrap(arr, bs.ratio_stat, boot + 30 + si, resamples)
            tests.append(
                _test(
                    f"H2 (a): false gates on ungated families, {size} root entities",
                    iv, "below", 0.05, *false_gate_rule(iv), len(arr), "", True,
                )
            )  # fmt: skip
    gain_sizes = [s for s in sizes if s in gain_sizes]
    pooled = []
    for si, size in enumerate(gain_sizes):
        rows = recs[size]
        _, arr = _mean_diff(rows, lambda r: r["ll_gate"], lambda r: r["ll_nogate"], lambda r: "ll_gate" in r)
        iv = bs.cluster_bootstrap(arr, bs.mean_stat, boot + 10 + si, resamples)
        tests.append(
            _test(
                f"H2 (b): held-out gain, gate search minus no context, {size} root entities",
                iv,
                "above",
                0.0,
                *gain_rule(iv),
                len(arr),
            )
        )
        _, arr2 = _mean_diff(rows, lambda r: r["ll_gate"], lambda r: r["ll_asparent"], lambda r: "ll_gate" in r)
        pooled.append(arr2)
    if pooled:
        # pooled over the sizes: the mean of the sizes' means, theories resampled within each size
        iv = _pooled_bootstrap(pooled, boot + 20, resamples)
        tests.append(
            _test(
                "H2 (b): gate search minus the context as an ordinary parent, pooled over sizes", iv, "above", -0.005,
                *as_parent_rule(iv), sum(len(p) for p in pooled),
            )
        )  # fmt: skip
    # plan section 5, H2: "refuted if any of the four fails": a test that is not supported is refuted
    return Result(
        "H2", tests, extras, bs.combine([t.verdict for t in tests]), streams, theories, resamples, drops, records
    )


def _is_gated(r: dict) -> bool:
    return r["gate_true"] is not None


def _is_ungated_with_parents(r: dict) -> bool:
    return r["gate_true"] is None and r["n_true"] > 0


def _recovery_counts(rows: list[dict]):
    """(hits, gated families) of one theory for gate recovery; None when the theory has no gated family."""
    chosen = [r for r in rows if _is_gated(r)]
    return [sum(r["gate_pred"] == r["gate_true"] for r in chosen), len(chosen)] if chosen else None


def _false_gate_counts(rows: list[dict]):
    """(false gates, families with parents and no planted gate) of one theory; None when it has none."""
    chosen = [r for r in rows if _is_ungated_with_parents(r)]
    return [sum(r["gate_pred"] is not None for r in chosen), len(chosen)] if chosen else None


def _pooled_bootstrap(arrays: list[np.ndarray], seed: int, resamples: int) -> bs.Interval:
    """Mean over sizes of the sizes' mean differences; theories are resampled inside each size."""
    rng = np.random.default_rng(seed)
    arrays = [np.asarray(a, dtype=float) for a in arrays if len(a)]
    if not arrays:
        nan = float("nan")
        return bs.Interval(nan, nan, nan, np.full(1, nan))
    point = float(np.mean([a.mean() for a in arrays]))
    draws = np.zeros(resamples)
    for a in arrays:
        idx = rng.integers(0, len(a), size=(resamples, len(a)))
        draws += a[idx].mean(axis=1)
    draws /= len(arrays)
    lo, hi = np.percentile(draws, [2.5, 97.5])
    return bs.Interval(point, float(lo), float(hi), draws)


def h6(
    plan: SeedPlan, theories: int = THEORIES, size: int = SHIFT_SIZE, jobs: int = 1, resamples: int = bs.RESAMPLES
) -> tuple[Result, Result]:
    """H6 A and H6 B on G-shift (one run, two results)."""
    name = f"G-shift/{size}"
    base = plan.base(name)
    boot = plan.base("bootstrap/H6")
    drops: dict = {}
    records: dict = {}
    rows = _run(gshift_theory, [(base + i, size) for i in range(theories)], jobs, name, drops, records)
    streams = ["bootstrap/H6", name]
    a_tests, b_tests = [], []
    for k in (1, 6, 12):
        _, arr = _mean_diff(rows, lambda r, k=k: r["ex_one"][str(k)], lambda r, k=k: r["ex_a0"][str(k)])
        iv = bs.cluster_bootstrap(arr, bs.mean_stat, boot + k, resamples)
        a_tests.append(
            _test(
                f"H6 (A): excess of ONE minus excess of A0 at fan-in {k}",
                iv,
                "above",
                0.0,
                *gain_rule(iv),
                len(arr),
            )
        )
    for k in (6, 12):
        _, arr = _mean_diff(rows, lambda r, k=k: r["ex_a0"][str(k)], lambda r: r["ex_a0"]["3"])
        iv = bs.cluster_bootstrap(arr, bs.mean_stat, boot + 100 + k, resamples)
        b_tests.append(
            _test(
                f"H6 (B): excess of A0 at fan-in {k} minus its excess at 3",
                iv,
                "below",
                0.01,
                *excess_rule(iv),
                len(arr),
            )
        )
    extras = [
        "## Mean excess log-loss (nats) by fan-in, families with a to-many parent",
        "",
        "| fan-in | A0 | ONE |",
        "|---|---|---|",
    ]
    for k in FAN_INS:
        a0 = np.mean([r["ex_a0"][str(k)] for r in rows]) if rows else float("nan")
        one = np.mean([r["ex_one"][str(k)] for r in rows]) if rows else float("nan")
        extras.append(f"| {k} | {a0:.4f} | {one:.4f} |")
    return (
        Result(
            "H6 A",
            a_tests,
            extras,
            bs.combine([t.verdict for t in a_tests]),
            streams,
            theories,
            resamples,
            drops,
            records,
        ),
        Result(
            "H6 B",
            b_tests,
            extras,
            bs.combine([t.verdict for t in b_tests]),
            streams,
            theories,
            resamples,
            drops,
            records,
        ),
    )


# ----------------------------------------------------------------------------------------------
# Report
# ----------------------------------------------------------------------------------------------


def _require_finite(what: str, values: np.ndarray) -> None:
    """Ruling R21: a non-finite value in the input of a primary test stops the command instead of printing a verdict."""
    bad = int((~np.isfinite(values)).sum())
    if bad:
        raise ValueError(f"{bad} of {len(values)} values in the input of {what} are not finite; no verdict is printed")


def h6c(
    plan: SeedPlan,
    theories: int = THEORIES,
    size: int = H6C_SIZE,
    jobs: int = 1,
    resamples: int = bs.RESAMPLES,
    margin: float = REGISTERED_MARGIN,
) -> Result:
    """H6 part C in its confirmatory form (rulings R1, R2, R8): benefit and false selection of the noisy-or candidate.

    Benefit: on ``G-out/noisy-or/<size>`` the excess log-loss at fan-in 12 of A0 with the candidate minus A0, mean over
    theories; supported if the upper end of its interval is below -0.10 nats. False selection: on ``G-shift/<size>`` the
    pooled share of families with a to-many planted parent for which the candidate is chosen; supported if the upper end
    of its interval is at most 0.05. A theory that cannot take the mechanism is dropped and listed; no later seed
    replaces it.
    """
    gout, gshift = f"G-out/noisy-or/{size}", f"G-shift/{size}"
    boot = plan.base("bootstrap/H6")
    streams = ["bootstrap/H6", gout, gshift]
    drops: dict = {}
    records: dict = {}
    base = plan.base(gout)
    ben = _run(gout_theory, [(base + i, size, margin) for i in range(theories)], jobs, gout, drops, records)
    base = plan.base(gshift)
    fr = _run(gshift_false_theory, [(base + i, size, margin) for i in range(theories)], jobs, gshift, drops, records)
    diffs = np.array([r["difference"] for r in sorted(ben, key=lambda r: r["seed"])], dtype=float)
    _require_finite(f"the benefit test of H6 (C) on {gout}", diffs)
    iv = bs.cluster_bootstrap(diffs, bs.mean_stat, boot + 200, resamples)
    tests = [
        _test(
            f"H6 (C): excess log-loss at fan-in 12, A0 with the noisy-or candidate minus A0, {size} root entities",
            iv, "below", -0.10, *benefit_rule(iv), len(diffs), f"margin {margin:g} nats",
        )
    ]  # fmt: skip
    _seeds, arr = _per_theory(fr, lambda rs: [sum(r["chosen"] for r in rs), len(rs)])
    iv2 = bs.cluster_bootstrap(arr, bs.ratio_stat, boot + 201, resamples)
    tests.append(
        _test(
            f"H6 (C): false selection of the noisy-or on G-shift, {size} root entities",
            iv2, "below", 0.05, *false_selection_rule(iv2), len(arr), f"margin {margin:g} nats", True,
        )
    )  # fmt: skip
    dev = {
        "settings": {"margin": margin},
        "benefit": [r for r in ben],
        "false_selection": [{"gain": r["gain"], "chosen": r["chosen"]} for r in fr],
    }
    extras = [
        f"Margin of the registered test: {margin:g} nats of BIC; test worlds of {H6C_TEST_SIZE} root entities at fan-in 12.",
        "",
        *h6c_dev._sweep(dev),
    ]
    return Result(
        "H6 C", tests, extras, bs.combine([t.verdict for t in tests]), streams, theories, resamples, drops, records
    )


def render(res: Result, plan: SeedPlan) -> str:
    """Markdown report: seeds, every primary test with interval and verdict, the share on the wrong side, extras."""
    out = [
        f"# {res.name}: confirmatory measure",
        "",
        *plan.describe(res.streams),
        "",
        (
            f"{res.theories} theories per data set; cluster bootstrap over theories with {res.resamples} resamples "
            "and 95% percentile intervals (plan section 1, rule 4). **The intervals are uncorrected**; Holm's "
            "correction (rule 6) is applied in the study report from the share of resamples on the wrong side of "
            "each threshold, printed below."
        ),
        "",
        "| test | clusters | estimate | 95% interval | claim | threshold | share on the wrong side | verdict |",
        "|---|---|---|---|---|---|---|---|",
    ]
    for t in res.tests:
        out.append(
            f"| {t.name}{' (' + t.note + ')' if t.note else ''} | {t.n_clusters} | {t.point:+.4f} | [{t.lo:+.4f}, {t.hi:+.4f}] | "
            f"{t.claim} | {t.threshold:+g} | {t.wrong_side:.4f} | **{t.verdict}** |"
        )
    out += ["", f"**{res.name} overall (rule 5, all tests of the part): {res.verdict}.**", ""]
    if res.drops is not None:
        out += [
            "## Theories dropped",
            "",
            "A theory that gives no records is dropped from the analysis, never silently (plan section 1, rule 8).",
            "",
            "| data set | theories | dropped | reasons |",
            "|---|---|---|---|",
        ]
        for name, items in res.drops.items():
            reasons = "; ".join(sorted({r for _, r in items})) or "none"
            out.append(f"| {name} | {res.theories} | {len(items)} | {reasons} |")
        out.append("")
    out += res.extras
    return "\n".join(out) + "\n"


def _no_nan(x):
    """The same structure with every NaN or infinity replaced by None, so that the files are valid JSON."""
    if isinstance(x, dict):
        return {k: _no_nan(v) for k, v in x.items()}
    if isinstance(x, (list, tuple)):
        return [_no_nan(v) for v in x]
    return None if isinstance(x, float) and not math.isfinite(x) else x


def _scrub(command: str) -> str:
    """The command line without absolute or home paths (they can name the user or the machine)."""

    def one(t: str) -> str:
        if t.startswith(("/", "~")):
            return "<path>"
        if t.startswith("--") and "=" in t:  # --out=/Users/you/...
            opt, _, val = t.partition("=")
            return f"{opt}={one(val)}"
        return t

    return " ".join(one(t) for t in command.split())


# R18: the named platform that byte-exact comparisons of records refer to: the machine of the development runs and of the
# confirmation run (Apple M5 Max, CPython 3.11, numpy 2.4.6, scipy 1.17.1). A run on any other platform, or after a macOS update, is a reproduction.
REFERENCE_PLATFORM = "macOS-27.2.1-arm64-arm-64bit"
# The lock resolves other numpy and scipy from Python 3.12 on, so Python, numpy and scipy are part of the platform:
REFERENCE_PYTHON = "3.11"  # the minor version (3.11.18 on the development runs)
REFERENCE_NUMPY = "2.4.6"
REFERENCE_SCIPY = "1.17.1"


def is_reference_platform() -> bool:
    """True when the platform text, the Python minor version, numpy and scipy are the named ones (R18); elsewhere compare with
    tolerances by field."""
    import scipy

    return (
        platform.platform() == REFERENCE_PLATFORM
        and ".".join(platform.python_version_tuple()[:2]) == REFERENCE_PYTHON
        and np.__version__ == REFERENCE_NUMPY
        and scipy.__version__ == REFERENCE_SCIPY
    )


def write_records(results: list[Result], plan: SeedPlan, out: Path, command: str = "") -> list[Path]:
    """Write the records beside ``report.md`` (W3): the run record, the tests with their counts and every family record.

    * ``records.jsonl``: one line per family, with its data set (``dataset``); the exact input of every test.
    * ``tests.json``: per test the estimate, the interval, ``k`` (resamples not on the claimed side, ruling R10) and
      the number of resamples, so that the report's share on the wrong side is ``k / resamples``.
    * ``run.json``: the versions of Python, numpy and scipy, the machine, the exact platform and whether it is the named reference platform
      for byte-exact comparison (R18), the time, the commit or development seed,
      the number of theories and resamples, and the theories dropped.
    """
    import scipy

    out.mkdir(parents=True, exist_ok=True)
    records: dict = {}
    for res in results:
        for name, rows in (res.records or {}).items():
            records.setdefault(name, rows)
    rec_path = out / "records.jsonl"
    worlds_path = out / "worlds.jsonl"
    with worlds_path.open("w") as f:  # realised related instances per relation, for every world of every data set
        for name, rows in records.items():
            for r in rows if name.endswith(WORLDS) else []:
                f.write(
                    json.dumps(_no_nan({"dataset": name[: -len(WORLDS)], **r}), sort_keys=True, allow_nan=False) + "\n"
                )
    with rec_path.open("w") as f:
        for name, rows in (kv for kv in records.items() if not kv[0].endswith(WORLDS)):
            for r in rows:
                f.write(json.dumps(_no_nan({"dataset": name, **r}), sort_keys=True, allow_nan=False) + "\n")
    tests_path = out / "tests.json"
    tests_path.write_text(
        json.dumps(
            _no_nan(
                [{"part": res.name, **asdict(t), "verdict_of_part": res.verdict} for res in results for t in res.tests]
            ),
            indent=2,
            allow_nan=False,
        )
        + "\n"
    )
    run_path = out / "run.json"
    run_path.write_text(
        json.dumps(
            {
                "command": _scrub(command),
                "commit": plan.commit,
                "dev_seed0": plan.dev_seed0,
                "python": sys.version.split()[0],
                "numpy": np.__version__,
                "scipy": scipy.__version__,
                "machine": f"{platform.system()} {platform.machine()}, {os.cpu_count()} CPUs",
                "platform": platform.platform(),
                "reference_platform": is_reference_platform(),
                "time": datetime.datetime.now(datetime.UTC).isoformat(timespec="seconds"),
                "theories": results[0].theories if results else None,
                "resamples": results[0].resamples if results else None,
                "streams": results[0].streams if results else [],
                "dropped": {n: [list(x) for x in v] for n, v in ((results[0].drops or {}) if results else {}).items()},
            },
            indent=2,
        )
        + "\n"
    )
    return [rec_path, worlds_path, tests_path, run_path]
