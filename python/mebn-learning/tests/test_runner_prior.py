"""#2479: the confirmation runners run every A0 arm as A0-CELL1 when asked (plan 1.7, section 3.1).

Every learner call that belongs to A0 takes the prior; ONE and FLAT keep their registered settings; a default run is
what it was; a record made with CELL1 names the prior of every arm. Development seeds only.
"""

from __future__ import annotations

import json

import pytest

from mebn_learning import confirm, core, learn
from mebn_learning import measure as h6c_dev
from mebn_learning.core import PRIOR_BDEU1, PRIOR_CELL1
from mebn_learning.seeds import SeedPlan

DEV = SeedPlan(dev_seed0=8400000)  # never a confirmation seed
GMAIN = (DEV.base("G-main/30") + 1, 30, {"h1", "h2"})
GSHIFT = (DEV.base("G-shift/60") + 1, 60)
GOUT = (DEV.base("G-out/noisy-or/40") + 1, 40, 5.0)
GFALSE = (DEV.base("G-shift/60") + 1, 60, 5.0)


def _records(rows):
    return [r for r in rows if "world" not in r and "dropped" not in r]


def _spy(monkeypatch):
    """Record the prior of every map_family and fitted_table call the runners make (the real functions still run)."""
    calls = {"map_family": [], "fitted_table": []}
    real_map, real_fit = learn.map_family, core.fitted_table

    def map_spy(*a, prior=PRIOR_BDEU1, **k):
        calls["map_family"].append(prior)
        return real_map(*a, prior=prior, **k)

    def fit_spy(y, r, cols, cards, alpha=1.0, mask=None, prior=PRIOR_BDEU1):
        calls["fitted_table"].append(prior)
        return real_fit(y, r, cols, cards, alpha, mask, prior)

    for mod in (confirm, h6c_dev):
        monkeypatch.setattr(mod, "map_family", map_spy)
    monkeypatch.setattr(confirm, "fitted_table", fit_spy)
    return calls


def test_every_a0_learner_call_in_the_runners_honours_the_prior(monkeypatch):
    calls = _spy(monkeypatch)
    rows = _records(confirm.gmain_theory((*GMAIN, PRIOR_CELL1)))
    assert rows and calls["map_family"] and calls["fitted_table"]
    assert set(calls["map_family"]) == {PRIOR_CELL1}
    assert set(calls["fitted_table"]) == {PRIOR_CELL1}  # H2's held-out tables are A0's

    calls["map_family"].clear(), calls["fitted_table"].clear()
    rows = _records(confirm.gshift_theory((*GSHIFT, PRIOR_CELL1)))
    assert rows and set(calls["map_family"]) == {PRIOR_CELL1}
    # per family: ONE's table (BDeu1, registered) once, then A0's table once per test fan-in
    fits = calls["fitted_table"]
    assert fits.count(PRIOR_BDEU1) == len(rows)
    assert fits.count(PRIOR_CELL1) == len(rows) * len(confirm.FAN_INS)

    for fn, args in ((confirm.gout_theory, GOUT), (confirm.gshift_false_theory, GFALSE)):
        calls["map_family"].clear()
        fn((*args, PRIOR_CELL1))
        assert calls["map_family"] and set(calls["map_family"]) == {PRIOR_CELL1}, fn.__name__


def test_cell1_changes_a0s_tables():
    """The option is not inert: on the same seed A0-CELL1's held-out log-likelihoods differ from A0's."""
    a = _records(confirm.gmain_theory(GMAIN))
    b = _records(confirm.gmain_theory((*GMAIN, PRIOR_CELL1)))
    gated = [(x, y) for x, y in zip(a, b) if "ll_gate" in x]
    assert gated and any(x["ll_gate"] != y["ll_gate"] for x, y in gated)


def test_one_and_flat_give_identical_output_under_either_prior():
    a = _records(confirm.gmain_theory(GMAIN))
    b = _records(confirm.gmain_theory((*GMAIN, PRIOR_CELL1)))
    assert len(a) == len(b) > 0
    for x, y in zip(a, b):
        for k in ("one", "flat", "one_slots", "flat_slots"):
            assert x[k] == y[k], k
    a = _records(confirm.gshift_theory(GSHIFT))
    b = _records(confirm.gshift_theory((*GSHIFT, PRIOR_CELL1)))
    assert len(a) == len(b) > 0
    assert [x["ex_one"] for x in a] == [y["ex_one"] for y in b]


@pytest.mark.parametrize(
    "fn,args",
    [
        (confirm.gmain_theory, GMAIN),
        (confirm.gshift_theory, GSHIFT),
        (confirm.gout_theory, GOUT),
        (confirm.gshift_false_theory, GFALSE),
    ],
)
def test_the_default_output_is_byte_identical_and_names_no_prior(fn, args):
    """A0 as registered: the records with no prior given, with BDeu1 given, are the same bytes, with no new key."""
    plain = json.dumps(fn(args), sort_keys=True)
    assert plain == json.dumps(fn((*args, PRIOR_BDEU1)), sort_keys=True)
    assert "arm_priors" not in plain


def test_a_cell1_record_names_the_prior_of_every_arm():
    assert _records(confirm.gmain_theory((*GMAIN, PRIOR_CELL1))) and _records(
        confirm.gshift_theory((*GSHIFT, PRIOR_CELL1))
    )
    for r in _records(confirm.gmain_theory((*GMAIN, PRIOR_CELL1))):
        assert r["arm_priors"] == {"a0": PRIOR_CELL1, "one": PRIOR_BDEU1, "flat": PRIOR_BDEU1}
    for r in _records(confirm.gmain_theory((GMAIN[0], GMAIN[1], {"h2"}, PRIOR_CELL1))):
        assert r["arm_priors"] == {"a0": PRIOR_CELL1}  # no ONE or FLAT in an H2-only record
    for r in _records(confirm.gshift_theory((*GSHIFT, PRIOR_CELL1))):
        assert r["arm_priors"] == {"a0": PRIOR_CELL1, "one": PRIOR_BDEU1, "checks": PRIOR_CELL1}
    for fn, args in ((confirm.gout_theory, GOUT), (confirm.gshift_false_theory, GFALSE)):
        recs = _records(fn((*args, PRIOR_CELL1)))
        assert recs and all(r["arm_priors"] == {"a0": PRIOR_CELL1, "checks": PRIOR_CELL1} for r in recs), fn.__name__


def test_an_unknown_prior_is_refused():
    with pytest.raises(ValueError):
        confirm.gmain_theory((*GMAIN, "BDeu2"))
    with pytest.raises(ValueError):
        h6c_dev.benefit_one(GOUT[0], h6c_dev.Settings(seed0=GOUT[0], theories=1, root_entities=40), prior="nope")


def test_the_training_checks_score_every_term_under_the_arms_prior(monkeypatch):
    """Review of #2483: every log_ml call of measure.training_checks (count table, one-parent tables, A0's table with
    and without the degree parent) uses A0's prior, in all three runners that record the checks."""
    seen = []
    real = core.log_ml

    def spy(*a, prior=PRIOR_BDEU1, **k):
        seen.append(prior)
        return real(*a, prior=prior, **k)

    monkeypatch.setattr(h6c_dev, "log_ml", spy)
    for fn, args in (
        (confirm.gshift_theory, GSHIFT),
        (confirm.gout_theory, GOUT),
        (confirm.gshift_false_theory, GFALSE),
    ):
        seen.clear()
        recs = _records(fn((*args, PRIOR_CELL1)))
        assert recs and seen and set(seen) == {PRIOR_CELL1}, fn.__name__
        seen.clear()
        _records(fn(args))
        assert seen and set(seen) == {PRIOR_BDEU1}, fn.__name__


def test_the_training_checks_change_under_cell1():
    """Not inert: on the same G-shift seed, the checks of some family differ between A0 and A0-CELL1."""
    a = _records(confirm.gshift_theory(GSHIFT))
    b = _records(confirm.gshift_theory((*GSHIFT, PRIOR_CELL1)))
    assert any(x["checks"]["degree_bf"] != y["checks"]["degree_bf"] for x, y in zip(a, b))
