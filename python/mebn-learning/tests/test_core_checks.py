"""The pilot's sanity checks of the core against brute force (ported from the pilot's checks.py)."""

import itertools
import math

import numpy as np
import pytest
from scipy import integrate

from mebn_learning import counting
from mebn_learning.core import (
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
    log_ml,
    log_prior,
    posterior,
    random_schema,
    random_skeleton,
    random_theory,
    sample,
    score_family,
)
from mebn_learning.counting import STATES, Scorer
from mebn_learning.learn import map_family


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


def test_every_set_is_scored_on_its_own_columns_each_worked_out_once(monkeypatch):
    """Each score is that of the set's own parents and gate, and no Feature is hashed to find a column (#3031)."""
    rng = np.random.default_rng(3)
    schema = random_schema(rng, n_types=3, extra_fks=1)
    theory = random_theory(rng, schema, p_gate=0.5)
    skel = random_skeleton(rng, schema, {"T0": 10, "T1": 30, "T2": 90})
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    child = theory.order[-1]
    attr = schema.attr(child)
    slots = candidate_slots(schema, child, 2, allowed=set(theory.order[:-1]))[-6:]
    gate = Gate(schema.subs[attr.etype][0])
    asked = []
    column = g.column

    def counted(etype, f, values):
        asked.append(f)
        return column(etype, f, values)

    def refuse(self):
        raise AssertionError("a Feature was hashed")

    with monkeypatch.context() as m:
        m.setattr(g, "column", counted)
        m.setattr(Feature, "__hash__", refuse)
        fs = score_family(schema, g, vals, child, slots, max_parents=3, gates=[gate])
    assert len(asked) == len(set(asked)) == fs.n_var.sum()
    assert {len(s) for s in fs.sets} == {0, 1, 2, 3}
    for i, (s, gt) in enumerate(zip(fs.sets, fs.gates)):
        assert [slots[j] for j, _ in s] == [f.slot for _, f in s]
        cols, cards = zip(*[g.column(attr.etype, f, vals) for _, f in s]) if s else ((), ())
        mask = None if gt is None else g.gate_mask(gt, attr.etype)
        expected = log_ml(vals[child], attr.r, list(cols), list(cards), mask=mask)
        assert fs.logml[i] == pytest.approx(expected, rel=0, abs=1e-9)


def test_of_parent_sets_that_tie_exactly_the_first_is_chosen():
    """Two columns with the same values give the same score to the last bit; the earlier candidate wins (#3031)."""
    rng = np.random.default_rng(5)
    a = rng.integers(0, 2, 200)
    y = np.where(rng.random(200) < 0.9, a, 1 - a)
    schema = Schema(["T"], [], [Attr(n, "T", 2) for n in ("A", "B", "Y")], {})
    g = Grounder(schema, Skeleton({"T": 200}, {}, {}))
    values = {"A": a, "B": a.copy(), "Y": y}
    for names in (("A", "B"), ("B", "A")):
        m = map_family(schema, g, values, "Y", [Slot((), n) for n in names], max_parents=2)
        single = [x for s, x in zip(m["fs"].sets, m["fs"].logml) if len(s) == 1]
        assert single[0] == single[1]
        assert [f.slot.attr for f in m["feats"]] == [names[0]]


def test_sets_that_tie_have_the_same_score_however_they_are_counted():
    """The columns of each slot also come under another name, in another order and with the states' numbers swapped. So every set is there
    many times, counted in other blocks, cells and orders, and each time the score is the same to the last bit (#3031)."""
    rng = np.random.default_rng(11)
    n = 3000
    base = [rng.integers(0, r, n) for r in (2, 3, 4)]
    y = (base[0] + base[1] + (rng.random(n) < 0.3)) % 3
    cards = [2, 3, 4]
    copies = [(i, c) for i in range(3) for c in (base[i], cards[i] - 1 - base[i], base[i])]
    before = None
    for seed in range(4):
        order = np.random.default_rng(seed).permutation(len(copies))
        scorer = Scorer(y, 3, [[(copies[j][1], cards[copies[j][0]])] for j in order], lambda rows: 1.0 / (3 * rows))
        kind = [copies[j][0] for j in order]
        seen = {}
        for mask in (None, base[0] == 0):
            for i in range(len(order) - 2):
                for x, z, scores in scorer.pairs([i], i + 1, mask):
                    for a, c, score in zip(x, z, scores):
                        seen.setdefault((mask is None, *sorted((kind[i], kind[a], kind[c]))), set()).add(score)
        assert all(len(s) == 1 for s in seen.values()) and len(seen) == 20
        assert before in (None, seen)
        before = seen


@pytest.mark.parametrize("n", [0, 1, 2, 40, 12_000])
def test_counting_many_sets_at_once_gives_each_the_score_it_has_alone(n):
    """Columns with one state or with more than there are rows, gates that hold everywhere or nowhere, and no rows at all."""
    rng = np.random.default_rng(n)
    cards = [1, 2, 2, 3, 300 if n < 100 else 5]
    cols = [rng.integers(0, r, n) for r in cards]
    y = rng.integers(0, 3, n)
    scorer = Scorer(y, 3, [[(c, r)] for c, r in zip(cols, cards)], lambda rows: 1.0 / (3 * rows))

    def alone(chosen, mask):
        return pytest.approx(
            log_ml(y, 3, [cols[i] for i in chosen], [cards[i] for i in chosen], mask=mask), rel=0, abs=1e-9
        )

    assert scorer.none() == alone([], None)
    for mask in (None, np.ones(n, dtype=bool), np.zeros(n, dtype=bool), rng.random(n) < 0.5):
        assert all(score == alone([i], mask) for i, score in enumerate(scorer.ones(mask)))
        for others in ([], [0], [1], [2]):
            found = {}
            for x, z, scores in scorer.pairs(others, others[-1] + 1 if others else 0, mask):
                found.update({(*others, a, c): s for a, c, s in zip(x.tolist(), z.tolist(), scores)})
            assert sorted(found) == [
                s for s in itertools.combinations(range(5), 2 + len(others)) if [*s[:-2]] == others
            ]
            assert all(score == alone(chosen, mask) for chosen, score in found.items())


def test_more_candidates_than_fit_in_one_block_are_all_scored():
    rng = np.random.default_rng(2)
    cols = [rng.integers(0, 3, 50) for _ in range(STATES)]  # two columns of a block each, so two blocks
    y = rng.integers(0, 2, 50)
    scorer = Scorer(y, 2, [[(c, 3)] for c in cols], lambda rows: 0.5)
    assert len(scorer.blocks) == 2
    found = {(a, c): s for x, z, scores in scorer.pairs() for a, c, s in zip(x.tolist(), z.tolist(), scores)}
    assert sorted(found) == list(itertools.combinations(range(STATES), 2))
    for a, c in [(0, 1), (3, STATES - 1), (STATES - 2, STATES - 1)]:
        assert found[a, c] == pytest.approx(log_ml(y, 2, [cols[a], cols[c]], [3, 3], alpha=9.0), rel=0, abs=1e-9)


def test_large_cells_are_counted_in_pieces(monkeypatch):
    """The rows are summed at most ``ROWS`` at a time, whatever the size of the cells."""
    rng = np.random.default_rng(4)
    cols = [rng.integers(0, r, 1000) for r in (2, 3, 2, 4)]
    y = (rng.random(1000) < 0.02).astype(np.int64)  # a large cell and a small one
    scores = []
    for rows in (counting.ROWS, 1000, 77, 1):
        monkeypatch.setattr(counting, "ROWS", rows)
        scorer = Scorer(y, 2, [[(c, r)] for c, r in zip(cols, (2, 3, 2, 4))], lambda rows: 0.5)
        scores.append(
            [
                scorer.ones().tolist(),
                *(s.tolist() for others in ([], [0]) for *_, s in scorer.pairs(others, len(others))),
            ]
        )
    assert all(s == scores[0] for s in scores[1:])
