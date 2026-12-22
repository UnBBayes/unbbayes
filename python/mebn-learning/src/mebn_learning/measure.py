"""Measuring hypothesis H6, part C (evaluation plan, section 5): is a count-sensitive mechanism handled when a
noisy-or is a candidate, and how often is the noisy-or wrongly chosen for a table?

Two measurements, both on generated data:

* **Benefit (G-out, noisy-or).** For each theory the child family is learned twice from the training world: A0 (the
  learner's most probable table) and A0 with the noisy-or candidate (the noisy-or where BIC chooses it, else the same
  table). Both predict the child in a test world drawn from the same theory at a larger fan-in. The statistic is the
  excess log-loss (planted log-likelihood minus model log-likelihood, per child grounding, in nats) of A0 with the
  candidate minus that of A0, so a negative number is a gain. The plan's bar: a 95% interval below -0.10 nats.
* **False selection (G-shift).** Among families whose planted mechanism is a table with a to-many parent, the share for
  which BIC chooses the noisy-or. The plan's bar: at most 5%.

Every run states its seeds. A run made by this module is a *development measurement*; the confirmation of H1, H2 and H6
is a separate run on frozen seeds (issue #1719) and is not made here.
"""

from __future__ import annotations

import math
from dataclasses import dataclass

import numpy as np

from . import noisy_or
from .configs import preset
from .core import (
    PRIOR_BDEU1,
    Grounder,
    Slot,
    Step,
    candidate_slots,
    check_prior,
    config_index,
    log_ml,
    prior_kwargs,
    variants,
)
from .generate import Generated, generate_config
from .learn import family_noisy_or, map_family


@dataclass
class Settings:
    """What a measurement run needs (all of it is printed in the report)."""

    seed0: int
    theories: int = 30
    root_entities: int = 200
    test_root_entities: int = 150
    test_fan_in: int = 12
    margin: float = noisy_or.REGISTERED_MARGIN  # the registered test; 0, 2 and 10 are reported beside it


def _bootstrap_mean(x: np.ndarray, seed: int = 0, n: int = 4000) -> tuple[float, float, float]:
    """Mean and 95% percentile bootstrap interval over theories."""
    rng = np.random.default_rng(seed)
    means = np.array([x[rng.integers(0, len(x), len(x))].mean() for _ in range(n)])
    return float(x.mean()), float(np.quantile(means, 0.025)), float(np.quantile(means, 0.975))


def _wilson(k: int, n: int) -> tuple[float, float]:
    """95% Wilson interval of a share."""
    if n == 0:
        return 0.0, 1.0
    z, p = 1.96, k / n
    d = 1 + z * z / n
    c = (p + z * z / (2 * n)) / d
    h = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d
    return c - h, c + h


def _candidates(g: Generated, child: str) -> list:
    """The learner's candidate slots for ``child``: paths up to length 2 to templates earlier in the order."""
    order = g.theory.order
    return candidate_slots(g.schema, child, 2, allowed=set(order[: order.index(child)]))


def slot_key(slot: Slot) -> str:
    """A stable text for a slot: ``fk>`` forwards, ``<fk`` backwards, then ``.attr``."""
    return "".join((f"{st.fk}>" if st.fwd else f"<{st.fk}") for st in slot.path) + "." + slot.attr


def _is_to_many(slot: Slot) -> bool:
    return any(not st.fwd for st in slot.path)


def shift_inputs(gr: Grounder, a, fam, values, m: dict) -> tuple[list, list]:
    """The inputs of :func:`training_checks` for a G-shift family (ruling R15).

    Check (1): each planted to-many parent aggregated by ``ANY(v)``, with the count of state ``v``; a family whose
    planted to-many parents are all ``MODE`` (or ``VALUE``) has none, so check (1) is null. Check (2): the to-many slots
    among the parents A0 chose; none gives null.
    """
    parents = [
        (f.slot, gr.counts(a.etype, f.slot, values)[:, f.agg[1]])
        for f in fam.features
        if _is_to_many(f.slot) and f.agg[0] == "ANY"
    ]
    return parents, [f.slot for f in m["feats"] if _is_to_many(f.slot)]


def to_many_parents(fam, a, worlds: dict) -> list[dict]:
    """R16: the planted to-many parents of a family: slot, aggregation, and the mean related instances the slot reaches
    per world (``worlds``: name -> (Grounder, values))."""
    out = []
    for f in fam.features:
        if _is_to_many(f.slot):
            reach = {w: float(g.counts(a.etype, f.slot, v).sum(axis=1).mean()) for w, (g, v) in worlds.items()}
            out.append({"slot": slot_key(f.slot), "agg": list(f.agg), "mean_related": reach})
    return out


def training_checks(
    g: Grounder, a, y, m: dict, degree_slots: list, parents: list = (), prior: str = PRIOR_BDEU1
) -> dict:
    """Experiment 6's training-data checks (1) and (2) for one family (``m`` is A0's ``map_family`` result), as
    the research lead ruled them (R15). Check (3), the noisy-or's BIC gain over the best table with no parent or one
    to-many parent, is ``bic_gain_slots``.

    * ``cnt4_minus_best_one_parent`` (check 1): the log marginal likelihood of a table over a planted count binned as
      0, 1, 2, 3 or more, minus the largest log marginal likelihood of a table with one parent on the same slot over
      its aggregations (no gate on either side); for each ``(slot, count)`` of ``parents`` and the largest. ``None``
      when ``parents`` is empty.
    * ``degree_bf`` (check 2): the log Bayes factor of adding "more related instances than the median" over a slot of
      ``degree_slots`` as one more parent of A0's own table, both sides with A0's gate; the largest over the slots;
      ``None`` without a slot that varies. The median is over all groundings of the child's type.
    * ``cnt4_minus_a0``: the same count tables minus A0's own table (R15: the count table of check (1)); the largest
      over ``parents``, ``None`` when there are none.

    ``prior`` is the prior over table cells of every term (#2479): the A0 arm's (``m`` was learned under it). Every term
    follows it, the one-parent tables of check (1) included, so that a record scores all its tables under one prior and
    ``cnt4_minus_a0`` and ``cnt4_minus_best_one_parent`` share their count table. A record made with ``CELL1`` says so
    (``arm_priors["checks"]``).
    """
    kw = prior_kwargs(prior)
    one_parent, minus_a0 = None, None
    for slot, cnt in parents:
        c4 = np.minimum(np.asarray(cnt), 3).astype(np.int64)
        best_single = max(
            log_ml(y, a.r, [col], [card], **kw)
            for col, card in (g.column(a.etype, f, m["values"]) for f in variants(g.schema, slot))
        )
        count_table = log_ml(y, a.r, [c4], [4], **kw)
        v = float(count_table - best_single)
        one_parent = v if one_parent is None else max(one_parent, v)
        w = float(count_table - m["fs"].logml[m["best"]])
        minus_a0 = w if minus_a0 is None else max(minus_a0, w)
    cols, cards = zip(*[g.column(a.etype, f, m["values"]) for f in m["feats"]]) if m["feats"] else ((), ())
    cols, cards = list(cols), list(cards)
    mask = m.get("mask")
    base = log_ml(y, a.r, cols, cards, 1.0, mask, **kw)
    best = None
    for sl in degree_slots:
        d = g.counts(a.etype, sl, m["values"]).sum(axis=1)
        hi = (d > np.median(d)).astype(np.int64)
        if hi.min() == hi.max():
            continue
        bf = float(log_ml(y, a.r, cols + [hi], cards + [2], 1.0, mask, **kw) - base)
        best = bf if best is None else max(best, bf)
    return {"cnt4_minus_a0": minus_a0, "cnt4_minus_best_one_parent": one_parent, "degree_bf": best}


def _table_loglik(g_train: Generated, g_test: Generated, child: str, m: dict) -> float:
    """Mean test log-likelihood of the child under the learned table, with its gate when it has one."""
    a = g_train.schema.attr(child)
    gt = Grounder(g_test.schema, g_test.skeleton)
    cols, cards = [], []
    for f in m["feats"]:
        col, card = gt.column(a.etype, f, g_test.values)
        cols.append(col)
        cards.append(card)
    cfg, q = config_index(cols, cards, g_test.skeleton.n[a.etype])
    if m["gate"] is not None:
        cfg = np.where(gt.gate_mask(m["gate"], a.etype), cfg, q)
    return float(np.log(m["table"][cfg, g_test.values[child]]).mean())


def benefit_one(seed: int, s: Settings, prior: str = PRIOR_BDEU1) -> dict | None:
    """One theory of G-out noisy-or: the excess log-loss of A0 and of A0 with the candidate; ``None`` if no template fits.

    ``prior`` is A0's prior over table cells (``BDeu1`` as registered, or ``CELL1``; plan 1.7, section 3.1). A record made
    with ``CELL1`` says so (``arm_priors``); the noisy-or candidate has no prior over table cells.
    """
    check_prior(prior)
    cfg = preset(
        "G-out", mechanism="noisy-or", root_entities=s.root_entities, test_root_entities=s.test_root_entities,
        test_fan_ins=(s.test_fan_in,),
    )  # fmt: skip
    try:
        gs = generate_config(seed, cfg)
    except ValueError:
        return None
    train, test = gs.train, gs.tests[s.test_fan_in]
    p = train.mechanism.params
    child = p["child"]
    a = train.schema.attr(child)
    gr = Grounder(train.schema, train.skeleton)
    cand = _candidates(train, child)
    m = map_family(
        train.schema, gr, train.values, child, cand, 2, True, **prior_kwargs(prior)
    )  # A0: the learner, with gate search
    m["values"] = train.values
    no = family_noisy_or(train.schema, gr, train.values, child, cand, m, s.margin)  # what learn_theory does
    # the planted probabilities in the test world
    slot = Slot((Step(p["slot"]["path"][0]["fk"], False),), p["slot"]["attr"])
    gt = Grounder(test.schema, test.skeleton)
    count = gt.counts(a.etype, slot, test.values)[:, p["on_state"]]
    true_logp = noisy_or.log_probabilities(count, p["leak"], p["q"], p["off_weights"], a.r, 1)
    y = test.values[child]
    ll_true = float(true_logp[np.arange(len(y)), y].mean())
    ll_a0 = _table_loglik(train, test, child, m)
    tr_slot = Slot((Step(p["slot"]["path"][0]["fk"], False),), p["slot"]["attr"])
    tr_count = gr.counts(a.etype, tr_slot, train.values)[:, p["on_state"]]
    checks = training_checks(gr, a, train.values[child], m, [tr_slot], [(tr_slot, tr_count)], **prior_kwargs(prior))
    worlds = {"train": (gr, train.values), f"test{s.test_fan_in}": (gt, test.values)}
    parent = {
        "slot": slot_key(tr_slot),
        "counted_state": p["on_state"],
        "mean_related": {
            w: float(g_.counts(a.etype, tr_slot, v_).sum(axis=1).mean()) for w, (g_, v_) in worlds.items()
        },
    }
    ll_no, gain, gain_slots = None, None, None
    if no is not None:
        c = gt.counts(a.etype, no["slot"], test.values)[:, no["parent_state"]]
        logp = noisy_or.log_probabilities(c, no["leak"], no["q"], no["weights"], a.r, no["on_state"])
        ll_no = float(logp[np.arange(len(y)), y].mean())  # exact log probability (ruling R21)
        gain, gain_slots = float(no["bic_gain"]), float(no["bic_gain_slots"])
    chosen = bool(no is not None and no["chosen"])
    ll_with = ll_no if chosen and ll_no is not None else ll_a0
    out = {
        "seed": seed, "child": child, "checks": checks, "planted_parents": [parent], "world_stats": {"train": train.stats, f"test{s.test_fan_in}": test.stats}, "chosen": chosen, "bic_gain": gain, "bic_gain_slots": gain_slots, "excess_a0": ll_true - ll_a0,
        "excess_no": None if ll_no is None else ll_true - ll_no, "excess_with": ll_true - ll_with,
        "difference": (ll_true - ll_with) - (ll_true - ll_a0), "test_entities": len(y),
    }  # fmt: skip
    if prior != PRIOR_BDEU1:
        out["arm_priors"] = {"a0": prior, "checks": prior}
    return out


def false_selection_one(seed: int, s: Settings, gs=None, prior: str = PRIOR_BDEU1) -> list[dict]:
    """One G-shift theory: for each family with a to-many planted parent, would BIC choose the noisy-or? ``prior`` is A0's
    prior over table cells, as in :func:`benefit_one`."""
    check_prior(prior)
    if gs is None:
        gs = generate_config(seed, preset("G-shift", root_entities=s.root_entities, test_fan_ins=()))
    g = gs.train
    gr = Grounder(g.schema, g.skeleton)
    rows = []
    for name, fam in g.theory.families.items():
        if not any(not st.fwd for f in fam.features for st in f.slot.path):
            continue  # only families whose planted table has a to-many parent
        slots = _candidates(g, name)
        if not slots:
            continue
        m = map_family(g.schema, gr, g.values, name, slots, 2, True, **prior_kwargs(prior))  # A0, with gate search
        m["values"] = g.values
        cand = family_noisy_or(g.schema, gr, g.values, name, slots, m, s.margin)  # what learn_theory does
        parents, deg = shift_inputs(gr, g.schema.attr(name), fam, g.values, m)
        dsl = (deg, parents)
        if cand is not None:
            rows.append(
                {
                    "seed": seed,
                    "family": name,
                    "chosen": bool(cand["chosen"]),
                    "gain": float(cand["bic_gain"]),
                    "gain_slots": float(cand["bic_gain_slots"]),
                    "checks": training_checks(gr, g.schema.attr(name), g.values[name], m, *dsl, **prior_kwargs(prior)),
                    "planted_parents": to_many_parents(fam, g.schema.attr(name), {"train": (gr, g.values)}),
                    **({"arm_priors": {"a0": prior, "checks": prior}} if prior != PRIOR_BDEU1 else {}),
                }
            )
    return rows


def run_h6c(s: Settings) -> dict:
    """Run both measurements and return the numbers (see :func:`render`)."""
    benefit, skipped, seed = [], 0, s.seed0
    while len(benefit) < s.theories:
        r = benefit_one(seed, s)
        if r is None:
            skipped += 1
        else:
            benefit.append(r)
        seed += 1
    false_rows: list[dict] = []
    for sd in range(s.seed0, s.seed0 + s.theories):
        false_rows += false_selection_one(sd, s)
    return {"settings": s.__dict__, "benefit": benefit, "skipped_seeds": skipped, "false_selection": false_rows}


def render(res: dict) -> str:
    """Markdown report of a :func:`run_h6c` result, with the plan's bars next to the numbers."""
    s = res["settings"]
    d = np.array([r["difference"] for r in res["benefit"]])
    a0 = np.array([r["excess_a0"] for r in res["benefit"]])
    mean, lo, hi = _bootstrap_mean(d)
    chosen = sum(r["chosen"] for r in res["benefit"])
    fr = res["false_selection"]
    k, n = sum(r["chosen"] for r in fr), len(fr)
    wl, wh = _wilson(k, n)
    out = [
        "# H6 part C: noisy-or candidate scored by BIC with a margin",
        "",
        (
            f"**Development measurement, not the confirmation (#1719).** Seeds start at {s['seed0']} and run upward "
            f"({s['theories']} theories per measurement; {res['skipped_seeds']} seeds skipped because the theory had no template "
            f"for the mechanism). The registered margin is {s.get('margin', noisy_or.REGISTERED_MARGIN):g} nats of BIC. {s['root_entities']} root entities for training at fan-in 3, test worlds with "
            f"{s['test_root_entities']} root entities at fan-in {s['test_fan_in']}."
        ),
        "",
        "## Benefit on G-out, noisy-or",
        "",
        (
            "Excess log-loss per child grounding in nats (planted minus model log-likelihood, at the test fan-in); the "
            "difference is A0 with the candidate minus A0 (negative: the candidate helps)."
        ),
        "",
        "| theories | noisy-or chosen | excess of A0 (mean) | difference (mean) | 95% bootstrap interval |",
        "|---|---|---|---|---|",
        f"| {len(d)} | {chosen} ({chosen / len(d):.0%}) | {a0.mean():.3f} | {mean:+.3f} | [{lo:+.3f}, {hi:+.3f}] |",
        "",
        f"Plan bar: interval below -0.10 nats. Here: {'met' if hi < -0.10 else 'not met'}.",
        "",
        "## False selection on G-shift",
        "",
        "Families whose planted mechanism is a table with a to-many parent, and how many of them BIC gives to the noisy-or.",
        "",
        "| families | noisy-or chosen | share | 95% Wilson interval |",
        "|---|---|---|---|",
        f"| {n} | {k} | {k / n if n else float('nan'):.1%} | [{wl:.1%}, {wh:.1%}] |",
        "",
        f"Plan bar: at most 5%. Here: {'met' if n and k / n <= 0.05 else 'not met'} (point estimate).",
        "",
    ]
    out += _sweep(res)
    return "\n".join(out)


MARGINS = (0.0, 2.0, noisy_or.REGISTERED_MARGIN, 10.0)


def _sweep(res: dict) -> list[str]:
    """The same two measurements at other margins: 0, 2 and 10 nats beside the registered one (secondary outputs).

    A row of the table is the noisy-or beating every table by at least that many nats; the registered margin is marked.
    """
    out = [
        "## Other margins (secondary outputs; the registered margin is marked)",
        "",
        "| margin (nats of BIC) | noisy-or chosen on G-out | difference (mean, nats) | false selection on G-shift |",
        "|---|---|---|---|",
    ]
    s_margin = res["settings"].get("margin", noisy_or.REGISTERED_MARGIN)
    ben = [r for r in res["benefit"] if r["bic_gain"] is not None]
    fr = res["false_selection"]
    for m in MARGINS:
        diffs = [((r["excess_no"] if r["bic_gain"] >= m else r["excess_a0"]) - r["excess_a0"]) for r in ben]
        ch = sum(r["bic_gain"] >= m for r in ben)
        fs = sum(r["gain"] >= m for r in fr)
        out.append(
            f"| {m:g}{' (registered)' if m == s_margin else ''} | {ch}/{len(ben)} | {np.mean(diffs) if diffs else float('nan'):+.3f} | "
            f"{fs}/{len(fr)} ({fs / len(fr) if fr else float('nan'):.1%}) |"
        )
    return [*out, ""]
