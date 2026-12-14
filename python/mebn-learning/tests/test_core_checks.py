"""The pilot's sanity checks of the core against brute force (ported from the pilot's checks.py)."""

import math

import numpy as np
import pytest
from scipy import integrate

from mebn_learning.core import (
    Grounder,
    Slot,
    Step,
    candidate_slots,
    config_index,
    log_ml,
    log_prior,
    posterior,
    random_schema,
    random_skeleton,
    random_theory,
    sample,
    score_family,
)


def test_log_ml_equals_numerical_integral():
    """Binary child, no parents, BDeu alpha=1 means a Beta(0.5, 0.5) prior: integrate it numerically."""
    y = np.array([0, 1, 1, 1, 0, 1, 1])
    n1, n0 = int(y.sum()), int((1 - y).sum())
    f = lambda t: t**n1 * (1 - t) ** n0 * t**-0.5 * (1 - t) ** -0.5 / math.pi
    expected = math.log(integrate.quad(f, 0, 1)[0])
    assert log_ml(y, 2, [], []) == pytest.approx(expected, abs=1e-6)


def test_log_ml_with_one_parent_is_the_sum_of_row_scores():
    """With one binary parent the score is the sum of the two rows' scores at alpha/(q r) each."""
    y = np.array([0, 1, 1, 1, 0, 1, 1])
    x = np.array([0, 0, 0, 1, 1, 1, 1])

    def row(yy, a):
        k1, k0 = int(yy.sum()), int((1 - yy).sum())
        return (
            math.lgamma(2 * a)
            - math.lgamma(2 * a + k1 + k0)
            + math.lgamma(a + k1)
            + math.lgamma(a + k0)
            - 2 * math.lgamma(a)
        )

    assert log_ml(y, 2, [x], [2]) == pytest.approx(row(y[x == 0], 0.25) + row(y[x == 1], 0.25), abs=1e-9)


def test_sampler_reproduces_the_tables():
    """Empirical conditional frequencies match the planted tables within a few standard deviations."""
    rng = np.random.default_rng(0)
    schema = random_schema(rng, n_types=3, extra_fks=1)
    theory = random_theory(rng, schema, p_gate=0.5)
    skel = random_skeleton(rng, schema, {"T0": 300, "T1": 3000, "T2": 30000})
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    worst = 0.0
    for name, fam in theory.families.items():
        a = schema.attr(name)
        cols, cards = zip(*[g.column(a.etype, f, vals) for f in fam.features]) if fam.features else ((), ())
        mask = None if fam.gate is None else g.gate_mask(fam.gate, a.etype)
        cfg, q = config_index(list(cols), list(cards), skel.n[a.etype])
        for j in range(q):
            sel = (cfg == j) & (mask if mask is not None else True)
            if sel.sum() >= 400:
                emp = np.bincount(vals[name][sel], minlength=a.r) / sel.sum()
                worst = max(worst, float(np.abs(emp - fam.table[j]).max() * math.sqrt(sel.sum())))
        if mask is not None and (~mask).sum() >= 400:
            emp = np.bincount(vals[name][~mask], minlength=a.r) / (~mask).sum()
            worst = max(worst, float(np.abs(emp - fam.default).max() * math.sqrt((~mask).sum())))
    assert worst < 2.5  # |emp - p| * sqrt(n) stays within a few standard deviations (sd <= 0.5)


def test_forward_then_backward_path_reaches_siblings_only():
    rng = np.random.default_rng(0)
    schema = random_schema(rng, n_types=3, extra_fks=1)
    skel = random_skeleton(rng, schema, {"T0": 30, "T1": 300, "T2": 900})
    g = Grounder(schema, skel)
    for f in schema.fks:
        m = g.path_matrix(f.src, (Step(f.name, True), Step(f.name, False)))
        assert m.diagonal().sum() == 0  # never the entity itself
        sib = set(np.flatnonzero(skel.fk[f.name] == skel.fk[f.name][0])) - {0}
        assert set(m[0].indices) == sib


def test_prior_is_normalised_and_inclusion_probabilities_are_probabilities():
    rng = np.random.default_rng(0)
    schema = random_schema(rng, n_types=3, extra_fks=1)
    theory = random_theory(rng, schema, p_gate=0.5)
    skel = random_skeleton(rng, schema, {"T0": 100, "T1": 300, "T2": 900})
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    child = theory.order[-1]
    slots = candidate_slots(schema, child, 2, allowed=set(theory.order[:-1]))
    fs = score_family(schema, g, vals, child, slots, max_parents=2)
    lp = log_prior(fs, np.full(len(slots), -2.0))
    assert np.exp(lp).sum() == pytest.approx(1.0, abs=1e-9)
    w, pip, _ = posterior(fs, np.full(len(slots), -2.0))
    assert w.sum() == pytest.approx(1.0, abs=1e-9)
    assert (pip >= -1e-12).all() and (pip <= 1 + 1e-12).all()


def test_up_then_down_counts_equal_the_pair_matrix_counts_and_form_no_pairs():
    returns_through_another = some_reach_themselves = same_key = checked = 0
    for seed in range(20):
        rng = np.random.default_rng(seed)
        schema = random_schema(rng, n_types=4, extra_fks=3)
        skel = random_skeleton(rng, schema, {"T0": 20, "T1": 80, "T2": 300, "T3": 900})
        vals = {a.name: rng.integers(0, a.r, skel.n[a.etype]) for a in schema.attrs}
        for up in schema.fks:
            for down in schema.fks:
                if up.dst != down.dst:
                    continue
                path = (Step(up.name, True), Step(down.name, False))
                if down.src == up.src:
                    own = skel.fk[up.name] == skel.fk[down.name]
                    same_key += up.name == down.name
                    if up.name != down.name:
                        returns_through_another += 1  # back at the start type through another relation
                        some_reach_themselves += bool(0 < own.mean() < 1)
                for a in schema.attrs:
                    if a.etype != down.src:
                        continue
                    onehot = np.zeros((skel.n[a.etype], a.r), dtype=np.int32)
                    onehot[np.arange(skel.n[a.etype]), vals[a.name]] = 1
                    expected = np.asarray(Grounder(schema, skel).path_matrix(up.src, path) @ onehot)
                    g2 = Grounder(schema, skel)
                    got = g2.counts(up.src, Slot(path, a.name), vals)
                    assert got.dtype == expected.dtype == np.int32
                    assert np.array_equal(got, expected)
                    assert not g2._pm  # the pairs were never formed
                    checked += 1
    # the cases of R17 occurred: the same key, a return through another relation, and only some entities reaching themselves
    assert checked >= 40 and same_key > 0 and returns_through_another > 0 and some_reach_themselves > 0


def test_up_then_down_counts_refuse_a_negative_foreign_key_index():
    rng = np.random.default_rng(0)
    schema = random_schema(rng, n_types=3, extra_fks=1)
    skel = random_skeleton(rng, schema, {"T0": 10, "T1": 40, "T2": 120})
    f = schema.fks[0]
    skel.fk[f.name] = skel.fk[f.name].copy()
    skel.fk[f.name][0] = -1
    a = next(a for a in schema.attrs if a.etype == f.src)
    vals = {a.name: np.zeros(skel.n[a.etype], dtype=np.int64)}
    with pytest.raises(ValueError):
        Grounder(schema, skel).counts(f.src, Slot((Step(f.name, True), Step(f.name, False)), a.name), vals)
