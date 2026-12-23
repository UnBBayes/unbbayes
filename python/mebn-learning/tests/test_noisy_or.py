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


# --- the fit cache (#2651): a speed-up that changes no number -------------------------------------------------------------


def _fit_inputs(seed: int = 3):
    rng = np.random.default_rng(seed)
    count = rng.integers(0, 6, size=400)
    p_on = 1.0 - (1.0 - 0.1) * (1.0 - 0.4) ** count
    y = np.where(rng.random(400) < p_on, 1, 0)  # on = 1, off = 0; with r = 3, state 2 is never seen
    return y, count


def test_a_cached_fit_equals_the_uncached_one_exactly():
    noisy_or._FIT_CACHE.clear()
    y, count = _fit_inputs()
    fresh = noisy_or._fit(y, 3, count, 1)
    first = noisy_or.fit(y, 3, count, 1)
    again = noisy_or.fit(y, 3, count, 1)
    assert first == fresh and again == fresh  # floats compared with ==: bit for bit
    assert len(noisy_or._FIT_CACHE) == 1


def test_changing_a_returned_fit_does_not_change_the_next_one():
    noisy_or._FIT_CACHE.clear()
    y, count = _fit_inputs()
    first = noisy_or.fit(y, 3, count, 1)
    expected = noisy_or._fit(y, 3, count, 1)
    first["leak"] = -1.0
    first["weights"].append(99.0)  # a nested list: the copy must be deep
    first["weights"][0] = -5.0
    assert noisy_or.fit(y, 3, count, 1) == expected


def test_the_cache_key_is_the_exact_input():
    noisy_or._FIT_CACHE.clear()
    y, count = _fit_inputs()
    base = noisy_or.fit(y, 3, count, 1)
    # every part of the input makes its own entry: the on-state, the number of states, a single changed value,
    # the order of the rows, and the dtype of the same values
    other_on = noisy_or.fit(y, 3, count, 0)
    other_r = noisy_or.fit(y, 2, count, 1)
    changed = count.copy()
    changed[0] = changed[0] + 1
    noisy_or.fit(y, 3, changed, 1)
    order = np.arange(len(y))[::-1]
    noisy_or.fit(y[order], 3, count[order], 1)
    noisy_or.fit(y.astype(np.int32), 3, count, 1)
    assert len(noisy_or._FIT_CACHE) == 6
    assert other_on == noisy_or._fit(y, 3, count, 0)
    assert other_r == noisy_or._fit(y, 2, count, 1)
    assert noisy_or.fit(y, 3, count, 1) == base


def test_the_cache_is_bounded(monkeypatch):
    noisy_or._FIT_CACHE.clear()
    monkeypatch.setattr(noisy_or, "_FIT_CACHE_SIZE", 2)
    y, count = _fit_inputs()
    for on in (0, 1, 2):
        noisy_or.fit(y, 3, count, on)
    assert len(noisy_or._FIT_CACHE) == 2


@pytest.mark.parametrize(
    "t", [0.0, 7.999999999, 8.0, 8.000000001, 9.5, 1e300, -8.0, -8.5, -1e300, math.inf, -math.inf, 3.25, -0.0]
)
def test_the_scalar_clip_is_numpys_clip(t):
    assert noisy_or._clip8(t) == float(np.clip(np.float64(t), -8.0, 8.0))
    assert noisy_or._clip8(np.float64(t)) == float(np.clip(np.float64(t), -8.0, 8.0))
    assert math.copysign(1.0, noisy_or._clip8(t)) == math.copysign(1.0, float(np.clip(np.float64(t), -8.0, 8.0)))


def test_the_scalar_clip_passes_nan_through_as_numpy_does():
    assert math.isnan(noisy_or._clip8(math.nan)) and math.isnan(float(np.clip(math.nan, -8.0, 8.0)))


def test_the_clip_binds_when_q_goes_to_its_bound(monkeypatch):
    """Why the clip stays (research lead's condition 2): at q near 1 (ruling R21's case, 0.999 with 6 or more instances) the
    optimiser's parameter passes 8, so dropping the clip would change the fitted q."""
    count = np.repeat(np.arange(0, 9), 50)
    y = (count > 0).astype(int)  # every row with an instance is on: the maximum-likelihood q is 1
    seen: list[float] = []
    real = noisy_or._clip8

    def spy(t):
        seen.append(float(t))
        return real(t)

    monkeypatch.setattr(noisy_or, "_clip8", spy)
    f = noisy_or._fit(y, 2, count, 1)
    assert max(seen) > 8.0  # the clip binds
    assert f["q"] == pytest.approx(0.999, abs=1e-3)


# --- #2680: the fit's own Nelder-Mead returns SciPy's bits --------------------------------------------------------------


def _scipy_nm(f, x0):
    from scipy.optimize import minimize

    r = minimize(lambda t: f(t), np.array(x0, dtype=float), method="Nelder-Mead")
    return r


def _bits(v) -> bytes:
    return np.float64(v).tobytes()


_EDGE_FUNCTIONS = {
    "rosenbrock": lambda x: (1 - x[0]) ** 2 + 100 * (x[1] - x[0] ** 2) ** 2,
    "flat (every value tied)": lambda x: 1.0,
    "cusp (runs out of calls from [-3, 0])": lambda x: abs(x[0] - 0.3) ** 0.3 + abs(x[1] + 2) ** 0.3,
    "steps (ties and shrinks)": lambda x: float(math.floor(4 * x[0]) ** 2 + math.floor(4 * x[1]) ** 2),
}


@pytest.mark.parametrize("name", list(_EDGE_FUNCTIONS))
@pytest.mark.parametrize("x0", [[-2.0, -1.0], [-3.0, 0.0], [0.0, -2.0], [0.0, 0.0], [5.0, 5.0]])
def test_nelder_mead2_gives_scipys_bits_on_edge_functions(name, x0):
    f = _EDGE_FUNCTIONS[name]
    r = _scipy_nm(f, x0)
    x, fun = noisy_or._nelder_mead2(f, x0)
    assert _bits(fun) == _bits(r.fun)
    assert [_bits(v) for v in x] == [_bits(v) for v in r.x]


def test_the_edge_functions_reach_the_call_limit_ties_and_shrinks():
    """The cases above exercise the rare paths: the 400-call limit, and tied values."""
    assert _scipy_nm(_EDGE_FUNCTIONS["cusp (runs out of calls from [-3, 0])"], [-3.0, 0.0]).nfev == 400
    sim = _scipy_nm(_EDGE_FUNCTIONS["flat (every value tied)"], [0.0, -2.0]).final_simplex[1]
    assert len(set(sim.tolist())) == 1


def test_the_fit_gives_scipys_bits_on_random_likelihoods():
    """The noisy-or likelihood itself, on random counts and outcomes, from the fit's three starts."""
    rng = np.random.default_rng(2680)
    for _ in range(60):
        n = int(rng.integers(5, 400))
        count = rng.integers(0, int(rng.integers(1, 9)), size=n)
        r = int(rng.integers(2, 4))
        y = rng.integers(0, r, size=n)
        on = int(rng.integers(0, r))
        is_on = y == on
        cs, inv = np.unique(count, return_inverse=True)
        n_c = np.bincount(inv, minlength=len(cs)).astype(float)
        on_c = np.bincount(inv, weights=is_on.astype(float), minlength=len(cs))

        def nll(theta, cs=cs, n_c=n_c, on_c=on_c):
            leak, q = noisy_or._unpack(theta)
            p1 = np.clip(1.0 - (1.0 - leak) * (1.0 - q) ** cs, 1e-12, 1.0 - 1e-12)
            return -float((on_c * np.log(p1) + (n_c - on_c) * np.log1p(-p1)).sum())

        for x0 in ([-2.0, -1.0], [-3.0, 0.0], [0.0, -2.0]):
            ref = _scipy_nm(nll, x0)
            x, fun = noisy_or._nelder_mead2(nll, x0)
            assert _bits(fun) == _bits(ref.fun)
            assert [_bits(v) for v in x] == [_bits(v) for v in ref.x]
