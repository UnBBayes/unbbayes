"""The CELL1 prior over table cells (evaluation plan 1.7, section 3.1; #2466): one imaginary case in every cell of a
family's table, in the family score and in the fitted table. The default stays BDeu with equivalent sample size 1."""

import inspect
import json
from pathlib import Path

import numpy as np
import pytest
from scipy.special import gammaln

from mebn_learning import core, learn
from mebn_learning.cli import main
from mebn_learning.core import PRIOR_BDEU1, PRIOR_CELL1, Grounder, candidate_slots, config_index, fitted_table, log_ml
from mebn_learning.dataio import read_dataset
from mebn_learning.learn import learn_theory, map_family
from mebn_learning.report import render_report

EXAMPLE = Path(__file__).resolve().parent.parent / "examples" / "example"


def _counts(y, r, cols, cards, mask=None):
    cfg, q = config_index(cols, cards, len(y))
    if mask is not None:
        cfg, q = np.where(mask, cfg, q), q + 1
    return np.bincount(cfg * r + y, minlength=q * r).reshape(q, r).astype(float)


def _dirichlet(counts, a):
    """The log marginal likelihood of a table of counts with ``a`` imaginary cases in every cell, written out."""
    r = counts.shape[1]
    return sum(gammaln(a * r) - gammaln(a * r + c.sum()) + (gammaln(a + c) - gammaln(a)).sum() for c in counts)


def _data(seed=7, n=60):
    rng = np.random.default_rng(seed)
    return rng.integers(0, 3, n), [rng.integers(0, 4, n), rng.integers(0, 2, n)], [4, 2], rng.random(n) < 0.6


def test_the_default_prior_is_bdeu_with_equivalent_sample_size_1():
    for fn in (log_ml, fitted_table, core.score_family, map_family, learn_theory):
        assert inspect.signature(fn).parameters["prior"].default == PRIOR_BDEU1, fn.__name__
    y, cols, cards, mask = _data()
    for m in (None, mask):
        cnt = _counts(y, 3, cols, cards, m)
        a = 1.0 / cnt.size  # BDeu, equivalent sample size 1, spread over every cell of the table
        assert log_ml(y, 3, cols, cards, mask=m) == pytest.approx(_dirichlet(cnt, a), abs=1e-9)
        want = (cnt + a) / (cnt.sum(axis=1, keepdims=True) + a * 3)
        np.testing.assert_allclose(fitted_table(y, 3, cols, cards, mask=m), want, rtol=0, atol=1e-15)


def test_cell1_gives_one_imaginary_case_to_every_cell_in_the_score_and_the_table():
    y, cols, cards, mask = _data()
    for m in (None, mask):
        cnt = _counts(y, 3, cols, cards, m)
        assert log_ml(y, 3, cols, cards, mask=m, prior=PRIOR_CELL1) == pytest.approx(_dirichlet(cnt, 1.0), abs=1e-9)
        # the K2 form: lgamma(r) - lgamma(r + n_j) + sum of lgamma(1 + n_jk)
        k2 = sum(gammaln(3) - gammaln(3 + c.sum()) + gammaln(1 + c).sum() for c in cnt)
        assert log_ml(y, 3, cols, cards, mask=m, prior=PRIOR_CELL1) == pytest.approx(k2, abs=1e-9)
        want = (cnt + 1.0) / (cnt.sum(axis=1, keepdims=True) + 3)
        np.testing.assert_allclose(fitted_table(y, 3, cols, cards, mask=m, prior=PRIOR_CELL1), want, rtol=0, atol=1e-15)


def test_an_unknown_prior_is_refused():
    y, cols, cards, _ = _data()
    for bad in ("cell1", "BDeu", "K2", ""):
        with pytest.raises(ValueError, match="prior must be one of"):
            log_ml(y, 3, cols, cards, prior=bad)
        with pytest.raises(ValueError, match="prior must be one of"):
            fitted_table(y, 3, cols, cards, prior=bad)
    schema, order, skel, values = read_dataset(EXAMPLE)
    with pytest.raises(ValueError, match="prior must be one of"):
        learn_theory(schema, order, skel, values, prior="cell1")


@pytest.fixture(scope="module")
def example():
    schema, order, skel, values = read_dataset(EXAMPLE)
    return schema, order, skel, values, learn_theory(schema, order, skel, values)


def test_the_default_theory_is_unchanged_and_names_no_prior(example):
    schema, order, skel, values, default = example
    assert "prior" not in default  # the output of the default learner keeps its bytes
    assert learn_theory(schema, order, skel, values, prior=PRIOR_BDEU1) == default
    assert "Prior over table cells: BDeu with equivalent sample size 1 (the default)." in render_report(default)


def test_the_cell1_theory_is_learned_with_cell1_throughout_and_says_so(example):
    schema, order, skel, values, default = example
    cell1 = learn_theory(schema, order, skel, values, prior=PRIOR_CELL1)
    assert cell1["prior"] == PRIOR_CELL1
    assert "Prior over table cells: CELL1" in render_report(cell1)
    assert cell1["subclass_shares"] == default["subclass_shares"]  # not a learned family
    g = Grounder(schema, skel)
    for i, child in enumerate(order):
        a = schema.attr(child)
        cand = candidate_slots(schema, child, 2, allowed=set(order[:i]))
        fam = cell1["families"][child]
        if not cand:
            want = fitted_table(values[child], a.r, [], [], prior=PRIOR_CELL1)
            np.testing.assert_allclose(fam["map"]["table"], want, rtol=0, atol=1e-15)
            continue
        m = map_family(schema, g, values, child, cand, prior=PRIOR_CELL1)
        # the MAP set is the argmax of the structure prior plus the CELL1 score, scored here independently of the learner
        fs = m["fs"]
        lp = core.log_prior(fs, np.full(len(cand), np.log(1.0 / len(cand))))
        mine = []
        for st, gate in zip(fs.sets, fs.gates):
            cols, cards = zip(*[g.column(a.etype, f, values) for _, f in st]) if st else ((), ())
            mask = None if gate is None else g.gate_mask(gate, a.etype)
            mine.append(_dirichlet(_counts(values[child], a.r, list(cols), list(cards), mask), 1.0))
        assert int(np.argmax(lp + np.array(mine))) == m["best"], child
        np.testing.assert_allclose(fam["map"]["table"], m["table"], rtol=0, atol=1e-15)
        counts = _counts(
            values[child],
            a.r,
            [g.column(a.etype, f, values)[0] for f in m["feats"]],
            [g.column(a.etype, f, values)[1] for f in m["feats"]],
            m["mask"],
        )
        np.testing.assert_allclose(m["table"], (counts + 1) / (counts.sum(axis=1, keepdims=True) + a.r), atol=1e-15)


def test_the_command_line_takes_the_prior_and_the_theory_records_it(tmp_path):
    assert main(["learn", str(EXAMPLE), "--out", str(tmp_path / "c"), "--prior", "CELL1"]) == 0
    assert json.loads((tmp_path / "c" / "theory.json").read_text())["prior"] == "CELL1"
    assert "Prior over table cells: CELL1" in (tmp_path / "c" / "report.md").read_text()
    assert main(["learn", str(EXAMPLE), "--out", str(tmp_path / "d")]) == 0
    assert "prior" not in json.loads((tmp_path / "d" / "theory.json").read_text())


def test_the_learner_module_exports_the_prior_names():
    assert core.PRIORS == ("BDeu1", "CELL1")
    assert learn.PRIOR_BDEU1 == PRIOR_BDEU1
