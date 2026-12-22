"""The noisy-or candidate: fitting, BIC, the choice against tables, and the report line."""

import math

import numpy as np
import pytest

from mebn_learning import noisy_or
from mebn_learning.configs import preset
from mebn_learning.core import Grounder, candidate_slots
from mebn_learning.generate import generate_config
from mebn_learning.learn import learn_theory
from mebn_learning.report import render_report


def noisy_or_worlds(first_seed, n, **kw):
    """``n`` G-out noisy-or training worlds from consecutive seeds (a seed with no template to attach to is skipped)."""
    out, seed = [], first_seed
    while len(out) < n:
        try:
            out.append(generate_config(seed, preset("G-out", mechanism="noisy-or", **kw)).train)
        except ValueError:
            pass
        seed += 1
    return out


def draw(count, leak, q, weights, r, on, seed=0):
    probs = noisy_or.probabilities(count, leak, q, weights, r, on)
    u = np.random.default_rng(seed).random(len(count))
    return (probs.cumsum(axis=1) < u[:, None]).sum(axis=1).clip(max=r - 1)


def test_probabilities_are_distributions_and_grow_with_the_count():
    c = np.array([0, 1, 5, 20])
    p = noisy_or.probabilities(c, 0.05, 0.2, [0.3, 0.7], 3, 1)
    assert np.allclose(p.sum(axis=1), 1.0)
    assert np.all(np.diff(p[:, 1]) > 0)
    assert p[0, 1] == pytest.approx(0.05)  # no instance: the leak
    assert p[3, 1] == pytest.approx(1 - 0.95 * 0.8**20)
    assert np.allclose(p[:, 0] / p[:, 2], 0.3 / 0.7)  # the other states keep fixed proportions


def test_fit_recovers_the_parameters_from_plenty_of_data():
    rng = np.random.default_rng(1)
    count = rng.integers(0, 12, size=20000)
    y = draw(count, 0.08, 0.25, [0.4, 0.6], 3, 1)
    f = noisy_or.fit(y, 3, count, 1)
    assert f["leak"] == pytest.approx(0.08, abs=0.02) and f["q"] == pytest.approx(0.25, abs=0.02)
    assert f["weights"] == pytest.approx([0.4, 0.6], abs=0.02) and f["n_params"] == 3


def test_fit_with_a_constant_count_does_not_crash():
    y = np.array([0, 1, 1, 0, 1])
    f = noisy_or.fit(y, 2, np.zeros(5, dtype=int), 1)
    assert 0 < f["leak"] < 1 and np.isfinite(f["loglik"])


def test_upper_bound_never_below_the_fitted_bic():
    rng = np.random.default_rng(2)
    for seed in range(10):
        count = rng.integers(0, 6, size=300)
        y = draw(count, 0.1, 0.2, [1.0], 2, 1, seed)
        for on in (0, 1):
            f = noisy_or.fit(y, 2, count, on)
            assert noisy_or.upper_bound(y, 2, count, on) >= noisy_or.bic(f["loglik"], f["n_params"], len(y)) - 1e-9


def test_bic_table_penalises_every_row():
    y = np.array([0, 1] * 50)
    base = noisy_or.bic_table(y, 2, [], [])
    split = noisy_or.bic_table(y, 2, [np.array([0, 0, 1, 1] * 25)], [2])
    assert split < base + 1e-9  # same likelihood, twice the parameters


def test_chosen_when_the_truth_is_a_noisy_or_over_a_count():
    chosen = 0
    for g in noisy_or_worlds(7342500, 6, root_entities=120):
        child = g.mechanism.params["child"]
        slots = candidate_slots(g.schema, child, 2, allowed={a.name for a in g.schema.attrs} - {child})
        cand = noisy_or.best_candidate(g.schema, Grounder(g.schema, g.skeleton), g.values, child, slots)
        assert cand is not None and np.isfinite(cand["bic_gain"])
        chosen += cand["chosen"]
    assert chosen >= 4  # the pilot: 95% of count-sensitive runs


def test_not_chosen_for_most_families_whose_truth_is_a_table():
    chosen = total = 0
    for seed in range(7342600, 7342606):
        g = generate_config(seed, preset("G-shift", root_entities=120, test_fan_ins=())).train
        gr = Grounder(g.schema, g.skeleton)
        for name, fam in g.theory.families.items():
            slots = candidate_slots(g.schema, name, 2, allowed=set(g.theory.order[: g.theory.order.index(name)]))
            cand = noisy_or.best_candidate(g.schema, gr, g.values, name, slots)
            if cand is not None and any(len(f.slot.path) and not f.slot.path[0].fwd for f in fam.features):
                total += 1
                chosen += cand["chosen"]
    assert (
        total >= 10 and chosen / total <= 0.25
    )  # development check; the plan's bar (5%) is tested at scale by `measure`


def test_no_many_valued_slot_gives_no_candidate():
    g = generate_config(3, preset("G-main", root_entities=20)).train
    child = g.theory.order[-1]
    slots = [s for s in candidate_slots(g.schema, child, 2) if all(st.fwd for st in s.path)]
    assert noisy_or.best_candidate(g.schema, Grounder(g.schema, g.skeleton), g.values, child, slots) is None


def test_learn_theory_reports_the_candidate_and_the_report_prints_it():
    g = noisy_or_worlds(7342500, 1, root_entities=120)[0]
    theory = learn_theory(g.schema, g.theory.order, g.skeleton, g.values, noisy_or_candidate=True)
    child = g.mechanism.params["child"]
    fam = theory["families"][child]
    assert fam["local_distribution"] in ("table", "noisy-or") and "noisy_or" in fam
    assert all("local_distribution" in f for f in theory["families"].values())
    assert "Noisy-or candidate:" in render_report(theory)
    off = learn_theory(g.schema, g.theory.order, g.skeleton, g.values)  # off by default
    assert all("noisy_or" not in f for f in off["families"].values())


def test_margin_can_only_unchoose_and_cli_flags_exist():
    g = noisy_or_worlds(7342500, 1, root_entities=120)[0]
    plain = learn_theory(g.schema, g.theory.order, g.skeleton, g.values, noisy_or_candidate=True, noisy_or_margin=0.0)
    huge = learn_theory(g.schema, g.theory.order, g.skeleton, g.values, noisy_or_candidate=True, noisy_or_margin=1e9)
    assert all(not f["noisy_or"]["chosen"] for f in huge["families"].values() if "noisy_or" in f)
    assert any(f["noisy_or"]["chosen"] for f in plain["families"].values() if "noisy_or" in f)
    from mebn_learning.cli import _build_parser

    ns = _build_parser().parse_args(["learn", "x", "--noisy-or", "--noisy-or-margin", "5"])
    assert ns.noisy_or and ns.noisy_or_margin == 5.0
    assert not _build_parser().parse_args(["learn", "x"]).noisy_or


def test_default_margin_is_the_registered_5_nats():
    import inspect

    from mebn_learning.cli import _build_parser

    assert noisy_or.REGISTERED_MARGIN == 5.0
    assert inspect.signature(learn_theory).parameters["noisy_or_margin"].default == 5.0
    assert _build_parser().parse_args(["learn", "x", "--noisy-or"]).noisy_or_margin == 5.0
    assert not inspect.signature(learn_theory).parameters["noisy_or_candidate"].default  # still opt-in


def test_margin_is_a_minimum_gain_and_a_larger_margin_never_chooses_more():
    g = noisy_or_worlds(7342500, 1, root_entities=120)[0]
    gr = Grounder(g.schema, g.skeleton)
    child = g.mechanism.params["child"]
    order = g.theory.order
    slots = candidate_slots(g.schema, child, 2, allowed=set(order[: order.index(child)]))
    base = noisy_or.best_candidate(g.schema, gr, g.values, child, slots, None, 0.0)
    gain = base["bic_gain"]
    assert noisy_or.best_candidate(g.schema, gr, g.values, child, slots, None, gain)["chosen"]  # at least
    assert not noisy_or.best_candidate(g.schema, gr, g.values, child, slots, None, gain + 1e-6)["chosen"]


def test_log_probabilities_stay_finite_where_one_minus_a_rounded_probability_is_zero():
    """Ruling R21: with q = 0.999 and 6 related instances, ``1 - (1 - leak) * (1 - q) ** c`` rounds to exactly 1.0, so the
    other states get probability 0 and the log of it is minus infinity; the exact value is finite."""
    leak, q, w = 0.001, 0.999, [0.25, 0.75]
    old = noisy_or.probabilities(np.array([6]), leak, q, w, 3, 1)
    assert old[0, 0] == 0.0 and old[0, 2] == 0.0  # what the first run of h6c-confirm took the log of
    with np.errstate(divide="ignore"):
        assert np.isneginf(np.log(old[0, 0]))
    new = noisy_or.log_probabilities(np.array([6]), leak, q, w, 3, 1)
    exact = math.log1p(-leak) + 6 * math.log1p(-q)  # about -41.45 nats (6 * ln 0.001 - 0.001)
    assert np.isfinite(new).all()
    assert new[0, 0] == pytest.approx(exact + math.log(0.25), abs=1e-12) and exact == pytest.approx(-41.4475, abs=1e-3)
    assert new[0, 1] == pytest.approx(math.log(-math.expm1(exact)), abs=1e-12) and abs(new[0, 1]) < 1e-17
    # the worked value of the ruling: q = 0.999 and c = 12, one other state with all the weight
    big = noisy_or.log_probabilities(np.array([12]), leak, q, [1.0], 2, 1)
    assert big[0, 0] == pytest.approx(-82.8941, abs=1e-3) and np.isfinite(big).all()


def test_log_probabilities_agree_with_the_probabilities_where_those_are_exact():
    count = np.arange(0, 9)
    for leak, q in ((0.05, 0.3), (0.2, 0.6), (0.001, 0.9)):
        p = noisy_or.probabilities(count, leak, q, [0.4, 0.6], 3, 2)
        lp = noisy_or.log_probabilities(count, leak, q, [0.4, 0.6], 3, 2)
        keep = p > 1e-9
        assert np.allclose(lp[keep], np.log(p[keep]), rtol=1e-9, atol=1e-12)
