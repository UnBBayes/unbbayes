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
) -> dict:
    """Learn a theory and return it as a JSON-ready dict (see ``report.render_report`` for the reading).

    The result lists, per template, every candidate arc with its posterior probability and source, the
    MAP parent set with its aggregators and gate, the fitted probability table, and the log evidence.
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
            continue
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
