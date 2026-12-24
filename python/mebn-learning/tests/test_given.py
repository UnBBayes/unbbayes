# SPDX-License-Identifier: GPL-3.0-or-later
"""The probability of a cell given everything else that is known (``given.py``), against the whole joint probability."""

from __future__ import annotations

import numpy as np
import pytest

from mebn_learning.core import (
    FK,
    Attr,
    Feature,
    Gate,
    Grounder,
    Schema,
    Skeleton,
    Slot,
    Step,
    candidate_slots,
    config_index,
    random_schema,
    random_skeleton,
    variants,
)
from mebn_learning.given import log_given_all


def random_models(rng, schema: Schema, order: list[str]) -> dict:
    """For each column up to three parents, also several over different links to the same column."""
    models = {}
    for i, c in enumerate(order):
        a = schema.attr(c)
        slots = candidate_slots(schema, c, 2, allowed=set(order[:i]))
        if slots and rng.random() < 0.5:  # one column, over all its links
            one = slots[rng.integers(len(slots))].attr
            slots = [s for s in slots if s.attr == one]
        feats = []
        for j in rng.permutation(len(slots))[: rng.integers(1, 4)]:
            some = variants(schema, slots[j], frozenset({"VALUE", "ANY"}))
            feats.append(some[rng.integers(len(some))])
        q = int(np.prod([schema.attr(f.slot.attr).r if f.agg[0] == "VALUE" else 2 for f in feats]))
        gate = Gate(schema.subs[a.etype][0], bool(rng.random() < 0.5)) if feats and rng.random() < 0.3 else None
        models[c] = (feats, gate, rng.dirichlet(np.ones(a.r), q + (gate is not None)))
    return models


def joint(schema, skel, models, values, known, column, row) -> float:
    """The log-probability of all known cells, with the one that is asked for."""
    g, total = Grounder(schema, skel), 0.0
    for c, (feats, gate, table) in models.items():
        t = schema.attr(c).etype
        columns = [g.column(t, f, values) for f in feats]
        config, q = config_index([x for x, _ in columns], [k for _, k in columns], skel.n[t])
        if gate is not None:
            config = np.where(g.gate_mask(gate, t), config, q)
        said = np.log(table[config, values[c]])
        counts = known[c].copy()
        if c == column:
            counts[row] = True
        total += said[counts].sum()
    return total


@pytest.mark.parametrize("seed", range(40))
def test_it_is_the_joint_probability_with_one_cell_changed(seed):
    rng = np.random.default_rng([8, seed])
    schema = random_schema(rng, 3, extra_fks=2)
    if seed % 2:  # a table that points at itself, such as employees and their managers
        schema = Schema(schema.types, [*schema.fks, FK("own", "T2", "T2")], schema.attrs, schema.subs)
    skel = random_skeleton(rng, schema, {"T0": 3, "T1": 5, "T2": 12})
    order = [a.name for a in schema.attrs]
    rng.shuffle(order)
    models = random_models(rng, schema, order)
    values = {a.name: rng.integers(a.r, size=skel.n[a.etype]) for a in schema.attrs}
    known = {a.name: rng.random(skel.n[a.etype]) < 0.8 for a in schema.attrs}
    for c in order:
        a = schema.attr(c)
        rows = np.sort(rng.permutation(skel.n[a.etype])[:4])
        found = log_given_all(Grounder(schema, skel), c, rows, models, values, known)
        for k, row in enumerate(rows):
            scores = np.zeros(a.r)
            for v in range(a.r):
                changed = {**values, c: values[c].copy()}
                changed[c][row] = v
                scores[v] = joint(schema, skel, models, changed, known, c, row)
            assert np.allclose(found[k], scores - np.logaddexp.reduce(scores), atol=1e-9)


def test_one_report_of_several_changes_alone():
    """An object is found when at least one of its reports says so. With two that say so, neither one tells anything alone."""
    schema = Schema(["O", "R"], [FK("of", "R", "O")], [Attr("Says", "R", 2), Attr("Found", "O", 2)], {})
    skel = Skeleton({"O": 2, "R": 3}, {"of": np.array([0, 0, 1])}, {})
    any_says = Feature(Slot((Step("of", False),), "Says"), ("ANY", 1))
    models = {
        "Says": ((), None, np.array([[0.5, 0.5]])),
        "Found": ([any_says], None, np.array([[0.9, 0.1], [0.2, 0.8]])),
    }
    values = {"Says": np.array([1, 1, 1]), "Found": np.array([1, 1])}
    known = {c: np.ones(len(x), bool) for c, x in values.items()}
    p = np.exp(log_given_all(Grounder(schema, skel), "Says", np.arange(3), models, values, known))
    assert np.allclose(p, [[0.5, 0.5], [0.5, 0.5], [1 / 9, 8 / 9]])


def test_rows_that_share_a_row_are_not_listed_pair_by_pair():
    """40,000 flights of 4 airports: 400 million pairs. The matrix of links would need gigabytes."""
    n, rng = 40_000, np.random.default_rng(0)
    schema = Schema(["A", "F"], [FK("to", "F", "A")], [Attr("Full", "F", 2), Attr("Late", "F", 2)], {})
    skel = Skeleton({"A": 4, "F": n}, {"to": rng.integers(4, size=n)}, {})
    any_full = Feature(Slot((Step("to", True), Step("to", False)), "Full"), ("ANY", 1))
    models = {
        "Full": ((), None, np.array([[0.9, 0.1]])),
        "Late": ([any_full], None, np.array([[0.7, 0.3], [0.4, 0.6]])),
    }
    values = {c: rng.integers(2, size=n) for c in ("Full", "Late")}
    g = Grounder(schema, skel)
    found = log_given_all(g, "Full", np.arange(n), models, values, {c: np.ones(n, bool) for c in values})
    assert not g._pm and np.allclose(np.exp(found).sum(1), 1)
