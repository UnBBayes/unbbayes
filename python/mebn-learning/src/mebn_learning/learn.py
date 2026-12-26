"""Learning a theory from a data folder: the relational Bayesian-Dirichlet score with exact posterior.

For every template the learner enumerates the parent sets over the candidate slots (paths up to length 2
to templates earlier in the given order, at most two parents, every applicable aggregator, optionally a
gating context on a subclass), scores each with the relational BD score and weighs the sets with a
uniform inclusion prior (1 / number of candidate slots per slot). The *probability of an arc* is the
posterior inclusion probability of its slot; the arcs of the reported theory are the slots of the most
probable parent set (MAP). Every arc carries its ``source``: ``data`` here (no elicited prior yet).
"""

from __future__ import annotations

import math
from collections.abc import Callable, Iterable
from contextlib import nullcontext
from dataclasses import dataclass
from functools import cached_property

import numpy as np

from . import noisy_or
from .core import (
    PRIOR_BDEU1,
    Gate,
    Grounder,
    Schema,
    Skeleton,
    Slot,
    candidate_slots,
    check_prior,
    config_index,
    describe_path,
    fitted_table,
    posterior,
    score_family,
    variants,
)
from .dataio import feature_to_dict, gate_to_dict, schema_to_dict
from .jobs import Pool

FORMAT = "mebn-learning-theory/1"
#: A table row fitted on fewer cases than this is marked in the report (pilot Experiment 6: a user must see
#: when an answer rests on few cases).
MIN_SUPPORT = 20


AGGREGATORS = ("VALUE", "ANY", "MODE")


def check_aggregators(names: Iterable[str]) -> list[str]:
    """The names of an aggregator limit, checked: a non-empty subset of VALUE, ANY and MODE."""
    names = list(names)
    bad = [n for n in names if n not in AGGREGATORS]
    if bad or not names:
        raise ValueError(f"aggregators must be a non-empty subset of {', '.join(AGGREGATORS)}, got {names}")
    return names


def candidates(schema: Schema, order: list[str], child: str, max_len: int, allowed: frozenset[str] | None) -> list:
    """The candidate parent slots of ``child``: on the columns before it in ``order``, with an aggregator to use."""
    cand = candidate_slots(schema, child, max_len, allowed=set(order[: order.index(child)]))
    return cand if allowed is None else [sl for sl in cand if variants(schema, sl, allowed)]


def candidate_gates(schema: Schema, etype: str, search_gates: bool = True) -> list[Gate | None]:
    """The gating contexts searched for the columns of ``etype``: each subclass, and not that subclass."""
    return [Gate(s, side) for s in schema.subs.get(etype, []) for side in (True, False)] if search_gates else []


@dataclass
class Work:
    """What learning any column of a dataset needs. A process that learns several columns works out each path of links once."""

    schema: Schema
    order: list[str]
    skel: Skeleton
    values: dict[str, np.ndarray]

    @cached_property
    def g(self) -> Grounder:
        return Grounder(self.schema, self.skel)

    @property
    def learning(self) -> Work:
        return self


def _learn_one(shared, item: tuple[str, dict]) -> dict:
    work, (child, kw) = shared.learning, item
    return learn_family(work.schema, work.order, work.g, work.values, child, **kw)


def learn_family(
    schema: Schema,
    order: list[str],
    g: Grounder,
    values: dict[str, np.ndarray],
    child: str,
    cand: list[Slot],
    max_parents: int,
    search_gates: bool,
    noisy_or_candidate: bool,
    noisy_or_margin: float,
    min_support: int,
    allowed: frozenset[str] | None,
    prior: str,
    mode_slots: frozenset[Slot] | None = None,
) -> dict:
    """One column of :func:`learn_theory`, as it is in the theory, with ``cand`` as its candidate parents."""
    attr = schema.attr(child)
    if not cand:
        # The first templates of the order have no candidate parent: their theory is the marginal.
        marginal = fitted_table(values[child], attr.r, [], [], prior=prior)
        family = _family_json(schema, child, [], [], None, 0.0, marginal, 0.0, "data", 1.0)
        _add_support(family, schema, g, values, child, [], None, min_support)
        family["local_distribution"] = "table"
        return family
    m = map_family(schema, g, values, child, cand, max_parents, search_gates, allowed, prior, mode_slots)
    fs, w, pip, evidence, best = m["fs"], m["w"], m["pip"], m["evidence"], m["best"]
    feats, gate, mask, table = m["feats"], m["gate"], m["mask"], m["table"]
    # Posterior probability that some gating context applies (weight of all gated sets).
    gate_p = float(w[np.array([x is not None for x in fs.gates])].sum())
    arcs = [
        {
            "path": [{"fk": s.fk, "fwd": s.fwd} for s in sl.path],
            "attr": sl.attr,
            "description": f"{sl.attr} via {describe_path(schema, attr.etype, sl.path)}",
            "probability": float(pip[j]),
            "source": "data",
        }
        for j, sl in enumerate(cand)
    ]
    arcs.sort(key=lambda a: -a["probability"])
    family = _family_json(schema, child, arcs, feats, gate, gate_p, table, evidence, "data", float(w[best]))
    _add_support(family, schema, g, values, child, feats, mask, min_support)
    if noisy_or_candidate:
        cand_no = family_noisy_or(schema, g, values, child, cand, m, noisy_or_margin, allowed)
        if cand_no is not None:
            family["noisy_or"] = _noisy_or_json(schema, child, cand_no)
    family["local_distribution"] = "noisy-or" if family.get("noisy_or", {}).get("chosen") else "table"
    return family


def learn_theory(
    schema: Schema,
    order: list[str],
    skel: Skeleton,
    values: dict[str, np.ndarray],
    max_len: int = 2,
    max_parents: int = 2,
    search_gates: bool = True,
    noisy_or_candidate: bool = False,
    noisy_or_margin: float = noisy_or.REGISTERED_MARGIN,
    min_support: int = MIN_SUPPORT,
    aggregators: Iterable[str] | None = None,
    prior: str = PRIOR_BDEU1,
    on_column: Callable[[str], None] | None = None,
    among: Callable[[str], Callable[[Slot], bool] | None] | None = None,
    jobs: int = 1,
    pool: Pool | None = None,
    mode_slots: frozenset[Slot] | None = None,
) -> dict:
    """Learn a theory and return it as a JSON-ready dict (see ``report.render_report`` for the reading).

    The result lists, per template, every candidate arc with its posterior probability and source, the
    MAP parent set with its aggregators and gate, the fitted probability table, and the log evidence.
    With ``noisy_or_candidate`` a family that has a many-valued candidate slot also gets a ``noisy_or`` entry: the best
    noisy-or over a count (see ``noisy_or.py``), its BIC against the best table, and whether BIC chooses it.
    The candidate is off by default (the plan's A0 is the learner without it). When on, it replaces the table only if its
    BIC is at least ``noisy_or_margin`` nats higher (default 5, the plan's registered margin; 0 = plain BIC).
    Every family's MAP table also lists its rows with the number of training cases behind each (``map.rows``), flagging
    rows under ``min_support`` cases, and the range of related instances per parent slot (``map.related``).
    ``aggregators`` limits the aggregator search to a subset of ``VALUE``, ``ANY`` and ``MODE`` (default ``None``: all
    three, the learner as registered). ``("VALUE", "ANY")`` gives a theory every family of which exports to UnBBayes as an
    exact table (``MODE`` has no exact local-distribution form there). The slots left with no aggregator are not
    candidates, and the theory then carries ``"aggregators": [...]``; without the option the output has no such key.
    ``mode_slots`` are the only slots where ``MODE`` may be used: those whose table UnBBayes can build (see ``mode.py``). The theory
    then carries ``"mode_as": "helper"``, which says how it has to be exported. The default, None, is ``MODE`` wherever
    ``aggregators`` allows it, and such a theory doesn't export.
    ``prior`` is the prior over table cells, in every family's score and fitted table: ``BDeu1`` (default; BDeu with
    equivalent sample size 1, A0's prior) or ``CELL1`` (one imaginary case per cell; evaluation plan 1.7, section 3.1).
    With ``CELL1`` the theory carries ``"prior": "CELL1"``; with the default it has no such key, so ``theory.json`` is
    the learner's as before, byte for byte (``report.md`` gains one sentence naming the prior). The subclass shares (``subclass_shares``) are not a learned family and keep
    their smoothing under either prior.
    ``among`` gives for a column which of its candidate parents it may have, or None for all (default: all, for every column).
    ``on_column`` is called with each column's name when it is learned (for progress); it changes nothing.
    ``jobs`` is how many columns are learned at once, each in a process of its own; the theory is the same, byte for byte. A program
    that asks for more than one needs ``if __name__ == "__main__":`` around its start. ``pool`` is one that is
    open already, whose shared object has these tables as its ``learning``.
    """
    check_prior(prior)
    allowed = None if aggregators is None else frozenset(check_aggregators(aggregators))
    families: dict[str, dict] = {}
    kw = {
        "max_parents": max_parents,
        "search_gates": search_gates,
        "noisy_or_candidate": noisy_or_candidate,
        "noisy_or_margin": noisy_or_margin,
        "min_support": min_support,
        "allowed": allowed,
        "prior": prior,
        "mode_slots": mode_slots,
    }

    def item(child: str) -> tuple[str, dict]:
        """``among`` is asked here: its answer is a function, which can't be sent to another process."""
        cand, stays = candidates(schema, order, child, max_len, allowed), among and among(child)
        return child, {**kw, "cand": cand if stays is None else [s for s in cand if stays(s)]}

    with Pool(jobs, Work(schema, order, skel, values)) if pool is None else nullcontext(pool) as run:
        # With several jobs the last columns first: they have the most candidate parents, so no job is left with one at the end
        children = order if run.jobs == 1 else order[::-1]
        for i, family in run.run(_learn_one, [item(child) for child in children]):
            families[children[i]] = family
            if on_column:
                on_column(children[i])
    families = {child: families[child] for child in order}
    out = {
        "format": FORMAT,
        "min_support": min_support,
        "schema": schema_to_dict(schema, order),
        # the share of each subclass among the training entities of its type, smoothed as the learner smooths a table
        # without parents ((count + 0.5) / (n + 1)): the table of the subclass node of a gate in the MTheory export
        # (UnBBayes needs one; it is no learned family and no gate is scored by it)
        "subclass_shares": {
            s: float(fitted_table(skel.sub[s].astype(np.int64), 2, [], [])[0, 1])
            for subs in schema.subs.values()
            for s in subs
        },
        "families": families,
    }
    if allowed is not None:
        out["aggregators"] = sorted(allowed)
    if mode_slots is not None and (allowed is None or "MODE" in allowed):
        out["mode_as"] = "helper"
    if prior != PRIOR_BDEU1:
        out["prior"] = prior
    return out


def _feature_state_label(schema: Schema, etype: str, f, j: int) -> str:
    """Words for state ``j`` of the aggregate column of feature ``f`` (see ``Grounder.column`` for the coding)."""
    # name the slot with its path, so two slots on the same template stay apart
    attr, kind = f"{f.slot.attr} via {describe_path(schema, etype, f.slot.path)}", f.agg[0]
    if kind == "VALUE":
        return f"{attr} = {j}"
    if kind == "ANY":
        return f"{'some' if j == 1 else 'no'} {attr} = {f.agg[1]}"
    return f"most frequent {attr} = {j}" if j < schema.attr(f.slot.attr).r else f"no {attr} instance"


def _add_support(
    fam: dict, schema: Schema, g: Grounder, values, child: str, feats, mask, min_support: int = MIN_SUPPORT
) -> None:
    """Add ``map.rows`` (one entry per table row: label, cases, probabilities, ``low``) and ``map.related`` to a family.

    Cases are the training child groundings whose parent summary falls in the row, counted exactly as the table is
    fitted; a gated table has one more row, the default, for the groundings outside the gate. ``map.related`` gives,
    per parent slot, the minimum, maximum and mean number of related instances over the groundings the table covers.
    """
    a = schema.attr(child)
    n = len(values[child])
    cols, cards = zip(*[g.column(a.etype, f, values) for f in feats]) if feats else ((), ())
    cfg, q = config_index(list(cols), list(cards), n)
    q_tot = q
    if mask is not None:
        cfg = np.where(mask, cfg, q)
        q_tot = q + 1
    cases = np.bincount(cfg, minlength=q_tot)
    table = np.asarray(fam["map"]["table"])
    rows = []
    for k in range(q_tot):
        if mask is not None and k == q:
            label = "outside the gate (default row)"
        else:
            # first parent is the most significant digit of the row index
            digits, rest = [], k
            for card in reversed(cards):
                digits.append(rest % card)
                rest //= card
            parts = [_feature_state_label(schema, a.etype, f, j) for f, j in zip(feats, reversed(digits))]
            label = ", ".join(parts) if parts else "all groundings"
        rows.append(
            {
                "label": label,
                "cases": int(cases[k]),
                "probabilities": table[k].tolist(),
                "low": bool(cases[k] < min_support),
            }
        )
    covered = np.ones(n, dtype=bool) if mask is None else mask
    related = []
    for f in feats:
        total = g.counts(a.etype, f.slot, values).sum(axis=1)[covered]
        related.append(
            {
                "attr": f.slot.attr,
                "path": [{"fk": s.fk, "fwd": s.fwd} for s in f.slot.path],
                "min": int(total.min()) if len(total) else 0,
                "max": int(total.max()) if len(total) else 0,
                "mean": float(total.mean()) if len(total) else 0.0,
            }
        )
    fam["map"]["rows"] = rows
    fam["map"]["related"] = related


def _family_json(
    schema: Schema,
    child: str,
    arcs: list[dict],
    feats,
    gate,
    gate_p,
    table: np.ndarray,
    evidence: float,
    source: str,
    map_weight: float,
) -> dict:
    """Assemble the JSON of one family."""
    return {
        "entity_type": schema.attr(child).etype,
        "states": schema.attr(child).r,
        "arcs": arcs,
        "map": {
            "features": [feature_to_dict(f) for f in feats],
            "gate": gate_to_dict(gate),
            "gate_probability": gate_p,
            "posterior_weight": map_weight,
            "table": np.asarray(table).tolist(),  # rows: joint summaries in column order; last row = default if gated
            "source": source,
        },
        "log_evidence": evidence,
    }


def map_family(
    schema: Schema,
    g: Grounder,
    values,
    child: str,
    cand: list,
    max_parents: int = 2,
    search_gates: bool = True,
    aggregators: frozenset[str] | None = None,
    prior: str = PRIOR_BDEU1,
    mode_slots: frozenset[Slot] | None = None,
) -> dict:
    """The exact posterior over the parent sets of ``child`` and its most probable (MAP) set with the fitted table.

    Returns ``fs`` (the scored sets), ``w`` (their posterior), ``pip`` (inclusion probability per candidate slot),
    ``evidence``, ``best`` (index of the MAP set), ``feats`` and ``gate`` of that set, ``mask`` (the gate's rows,
    ``None`` without a gate) and ``table`` (posterior-mean probabilities; the last row is the default if gated). ``prior`` is the prior over table
    cells in the scores and the table (``BDeu1``, the default, or ``CELL1``; see :func:`learn_theory`).
    """
    attr = schema.attr(child)
    gates = candidate_gates(schema, attr.etype, search_gates)
    logit = np.full(len(cand), math.log(1.0 / len(cand)))
    fs = score_family(
        schema,
        g,
        values,
        child,
        cand,
        max_parents=max_parents,
        gates=gates,
        aggregators=aggregators,
        prior=prior,
        mode_slots=mode_slots,
    )
    w, pip, evidence = posterior(fs, logit)
    best = int(np.argmax(w))
    feats = [f for _, f in fs.sets[best]]
    gate = fs.gates[best]
    mask = None if gate is None else g.gate_mask(gate, attr.etype)
    cols, cards = zip(*[g.column(attr.etype, f, values) for f in feats]) if feats else ((), ())
    table = fitted_table(values[child], attr.r, list(cols), list(cards), mask=mask, prior=prior)
    return {
        "fs": fs,
        "w": w,
        "pip": pip,
        "evidence": evidence,
        "best": best,
        "feats": feats,
        "gate": gate,
        "mask": mask,
        "table": table,
    }


def family_noisy_or(
    schema: Schema,
    g: Grounder,
    values,
    child: str,
    cand: list,
    m: dict,
    margin: float,
    aggregators: frozenset[str] | None = None,
) -> dict | None:
    """The noisy-or candidate of a family against the learner's own table (``m`` from :func:`map_family`).

    This is the choice ``learn_theory`` makes with ``noisy_or_candidate``; the confirmatory measures call it too, so that
    what they count is what the learner does.
    """
    return noisy_or.best_candidate(
        schema, g, values, child, cand, _map_bic(schema, g, values, child, m["feats"], m["mask"]), margin, aggregators
    )


def _map_bic(schema: Schema, g: Grounder, values, child: str, feats, mask) -> float:
    """BIC of the learner's own table for ``child`` (its parents and gate), fitted by maximum likelihood."""
    a = schema.attr(child)
    cols, cards = zip(*[g.column(a.etype, f, values) for f in feats]) if feats else ((), ())
    cols, cards = list(cols), list(cards)
    if mask is None:
        return noisy_or.bic_table(values[child], a.r, cols, cards)
    # a gated table: the rows where the gate holds, plus one default row for the rest
    inside = noisy_or.bic_table(values[child][mask], a.r, [c[mask] for c in cols], cards) if mask.any() else 0.0
    outside = noisy_or.bic_table(values[child][~mask], a.r, [], []) if (~mask).any() else 0.0
    return inside + outside


def _noisy_or_json(schema: Schema, child: str, c: dict) -> dict:
    """JSON of a noisy-or candidate: the slot, the two states, parameters, scores and the verdict."""
    attr = schema.attr(child)
    slot = c["slot"]
    return {
        "slot": {"path": [{"fk": s.fk, "fwd": s.fwd} for s in slot.path], "attr": slot.attr},
        "description": f"count of {slot.attr} in state {c['parent_state']} via {describe_path(schema, attr.etype, slot.path)}",
        "parent_state": c["parent_state"],
        "on_state": c["on_state"],
        "leak": c["leak"],
        "q": c["q"],
        "weights": c["weights"],
        "bic": c["bic"],
        "table_bic": c["table_bic"],
        "bic_gain": c["bic_gain"],
        "chosen": c["chosen"],
    }


def references_left_out(theory: dict) -> list[dict]:
    """The references (foreign keys) the data had but the learner never saw: ``[{table, column, action, reason, rows?}]``, one per relation.

    ``learn`` writes them as ``references_left_out`` in ``theory.json`` (the key is absent when none was left out, so the output of a clean run is
    unchanged). Plan section 2.3: a reference left out is never silent.
    """
    return list(theory.get("references_left_out", []))


def reference_rows(schema, skeleton) -> tuple[int, int]:
    """``(rows checked, rows with no target)`` over every relation of a world: a source row must point at exactly one entity of the target type.

    The check H9 makes on the worlds it uses (plan 2.3): the learner and the exporter read a null key differently (#2118), so a world must have none.
    A relation array shorter than its source type, or with an index outside the target type, counts every missing row.
    """
    checked = bad = 0
    for fk in schema.fks:
        n_src, n_dst = skeleton.n[fk.src], skeleton.n[fk.dst]
        arr = skeleton.fk[fk.name]
        checked += n_src
        bad += abs(n_src - len(arr)) + int(((arr < 0) | (arr >= n_dst)).sum())
    return checked, bad
