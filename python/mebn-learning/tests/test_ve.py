"""Exact inference on the learner's ground network (#1758)."""

import numpy as np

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
