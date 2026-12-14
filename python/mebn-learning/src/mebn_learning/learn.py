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

import numpy as np

from . import noisy_or
from .core import (
    Gate,
    Grounder,
    Schema,
    Skeleton,
    candidate_slots,
    describe_path,
    fitted_table,
    posterior,
    score_family,
)
from .dataio import feature_to_dict, gate_to_dict, schema_to_dict

FORMAT = "mebn-learning-theory/1"


def learn_theory(
    schema: Schema,
    order: list[str],
    skel: Skeleton,
    values: dict[str, np.ndarray],
    max_len: int = 2,
    max_parents: int = 2,
    search_gates: bool = True,
    noisy_or_candidate: bool = False,
    noisy_or_margin: float = 0.0,
) -> dict:
    """Learn a theory and return it as a JSON-ready dict (see ``report.render_report`` for the reading).

    The result lists, per template, every candidate arc with its posterior probability and source, the
    MAP parent set with its aggregators and gate, the fitted probability table, and the log evidence.
    With ``noisy_or_candidate`` a family that has a many-valued candidate slot also gets a ``noisy_or`` entry: the best
    noisy-or over a count (see ``noisy_or.py``), its BIC against the best table, and whether BIC chooses it.
    The candidate is off by default until the research lead sets the BIC margin (``noisy_or_margin``, nats; 0 = plain BIC).
    """
    g = Grounder(schema, skel)
    families: dict[str, dict] = {}
    for i, child in enumerate(order):
        attr = schema.attr(child)
        cand = candidate_slots(schema, child, max_len, allowed=set(order[:i]))
        if not cand:
            # The first templates of the order have no candidate parent: their theory is the marginal.
            marginal = fitted_table(values[child], attr.r, [], [])
            families[child] = _family_json(schema, child, [], [], None, 0.0, marginal, 0.0, "data", 1.0)
            families[child]["local_distribution"] = "table"
            continue
        m = map_family(schema, g, values, child, cand, max_parents, search_gates)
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
        families[child] = _family_json(
            schema, child, arcs, feats, gate, gate_p, table, evidence, "data", float(w[best])
        )
        if noisy_or_candidate:
            map_bic = _map_bic(schema, g, values, child, feats, mask)
            cand_no = noisy_or.best_candidate(schema, g, values, child, cand, map_bic, noisy_or_margin)
            if cand_no is not None:
                families[child]["noisy_or"] = _noisy_or_json(schema, child, cand_no)
        families[child]["local_distribution"] = (
            "noisy-or" if families[child].get("noisy_or", {}).get("chosen") else "table"
        )
    return {"format": FORMAT, "schema": schema_to_dict(schema, order), "families": families}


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
    schema: Schema, g: Grounder, values, child: str, cand: list, max_parents: int = 2, search_gates: bool = True
) -> dict:
    """The exact posterior over the parent sets of ``child`` and its most probable (MAP) set with the fitted table.

    Returns ``fs`` (the scored sets), ``w`` (their posterior), ``pip`` (inclusion probability per candidate slot),
    ``evidence``, ``best`` (index of the MAP set), ``feats`` and ``gate`` of that set, ``mask`` (the gate's rows,
    ``None`` without a gate) and ``table`` (posterior-mean probabilities; the last row is the default if gated).
    """
    attr = schema.attr(child)
    gates: list[Gate | None] = []
    if search_gates:
        for s in schema.subs.get(attr.etype, []):
            gates += [Gate(s, True), Gate(s, False)]
    logit = np.full(len(cand), math.log(1.0 / len(cand)))
    fs = score_family(schema, g, values, child, cand, max_parents=max_parents, gates=gates)
    w, pip, evidence = posterior(fs, logit)
    best = int(np.argmax(w))
    feats = [f for _, f in fs.sets[best]]
    gate = fs.gates[best]
    mask = None if gate is None else g.gate_mask(gate, attr.etype)
    cols, cards = zip(*[g.column(attr.etype, f, values) for f in feats]) if feats else ((), ())
    table = fitted_table(values[child], attr.r, list(cols), list(cards), mask=mask)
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
