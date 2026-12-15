"""Exact inference on the learner's ground network (#1758)."""

import itertools

import numpy as np
import pytest

from mebn_learning import ve
from mebn_learning.configs import preset
from mebn_learning.generate import generate_config
from mebn_learning.learn import learn_theory
from mebn_learning.roundtrip import expected_rows


def _world(seed):
    g = generate_config(seed, preset("G-main", root_entities=4, fan_in=2, test_root_entities=2, test_fan_ins=())).train
    order = list(g.theory.order)
    theory = learn_theory(g.schema, order, g.skeleton, g.values, aggregators=("VALUE", "ANY"))
    return g, order, theory, ve.ground(g.schema, g.skeleton, g.values, theory, order)


def test_with_every_cause_observed_the_posterior_is_the_learners_row():
    g, order, theory, net = _world(2)
    for attr in order:
        rows = expected_rows(g.schema, g.skeleton, g.values, theory, attr)
        before = order[: order.index(attr)]
        for i in range(3):
            ev = {(b, j): int(g.values[b][j]) for b in before for j in range(g.skeleton.n[g.schema.attr(b).etype])}
            assert np.allclose(ve.posterior(net, (attr, i), ev), rows[i], atol=1e-12)


def test_a_hidden_parent_is_summed_out_and_a_descendant_updates_the_parent():
    """Brute force on a tiny network: root R (2 states), child C that copies R with noise."""
    r = np.array([0.3, 0.7])
    c = np.array([[0.9, 0.1], [0.2, 0.8]])
    net = ve.Net(
        parents={("R", 0): [], ("C", 0): [("R", 0)]},
        factors={("R", 0): r, ("C", 0): c},
        states={"R": 2, "C": 2},
    )
    assert np.allclose(ve.posterior(net, ("C", 0), {}), r @ c)
    post = r * c[:, 1]
    assert np.allclose(ve.posterior(net, ("R", 0), {("C", 0): 1}), post / post.sum())


def _enumerate(net, query, evidence):
    """The posterior by summing the joint over every assignment of every node (brute force)."""
    nodes = list(net.parents)
    out = np.zeros(net.states[query[0]])
    for a in itertools.product(*[range(net.states[n[0]]) for n in nodes]):
        asg = dict(zip(nodes, a))
        if any(asg[n] != st for n, st in evidence.items()):
            continue
        p = 1.0
        for n in nodes:
            p *= net.factors[n][(*[asg[q] for q in net.parents[n]], asg[n])]
        out[asg[query]] += p
    return out / out.sum()


def test_an_any_over_three_instances_one_hidden_and_a_descendant_match_enumeration():
    """Y = ANY(C0, C1, C2) (a noisy table), the causes have a common root Z; one cause hidden, evidence on Y's child W."""
    z = np.array([0.4, 0.6])
    c = np.array([[0.7, 0.3], [0.25, 0.75]])  # P(C | Z)
    y_any = np.array([[0.9, 0.1], [0.2, 0.8]])  # row 0: no instance in state 1; row 1: some instance in state 1
    w = np.array([[0.8, 0.2], [0.3, 0.7]])  # P(W | Y)
    parents = {("Z", 0): [], ("C", 0): [("Z", 0)], ("C", 1): [("Z", 0)], ("C", 2): [("Z", 0)]}
    factors = {("Z", 0): z, ("C", 0): c, ("C", 1): c, ("C", 2): c}
    cs = [("C", i) for i in range(3)]
    parents[("Y", 0)] = cs
    table = np.zeros((2, 2, 2, 2))
    for a in itertools.product(range(2), repeat=3):
        table[a] = y_any[int(any(a))]
    factors[("Y", 0)] = table
    parents[("W", 0)] = [("Y", 0)]
    factors[("W", 0)] = w
    net = ve.Net(parents, factors, {"Z": 2, "C": 2, "Y": 2, "W": 2})
    evidence = {("C", 0): 0, ("C", 2): 0, ("W", 0): 1}  # C1 is hidden
    for q in [("Y", 0), ("C", 1), ("Z", 0)]:
        assert np.allclose(ve.posterior(net, q, evidence), _enumerate(net, q, evidence), atol=1e-12)


def test_evidence_of_probability_zero_raises():
    net = ve.Net(
        parents={("R", 0): [], ("C", 0): [("R", 0)]},
        factors={("R", 0): np.array([1.0, 0.0]), ("C", 0): np.array([[1.0, 0.0], [0.0, 1.0]])},
        states={"R": 2, "C": 2},
    )
    with pytest.raises(ZeroDivisionError):
        ve.posterior(net, ("R", 0), {("C", 0): 1})
