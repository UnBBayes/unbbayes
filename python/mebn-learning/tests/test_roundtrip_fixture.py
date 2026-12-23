"""The round-trip fixture of the MTheory export (#1756): the learner's own row for every entity."""

from pathlib import Path

import numpy as np
import pytest

from mebn_learning.dataio import read_dataset
from mebn_learning.learn import learn_theory
from mebn_learning.roundtrip import entity_name, expected_rows, roundtrip_fixture

EXAMPLE = Path(__file__).resolve().parent.parent / "examples" / "example"


@pytest.fixture(scope="module")
def world():
    schema, order, skel, values = read_dataset(EXAMPLE)
    return schema, order, skel, values, learn_theory(schema, order, skel, values)


def test_every_row_is_a_distribution_and_a_marginal_family_gives_the_same_row_to_every_entity(world):
    schema, order, skel, values, theory = world
    for attr in order:
        rows = expected_rows(schema, skel, values, theory, attr)
        assert rows.shape == (skel.n[schema.attr(attr).etype], schema.attr(attr).r)
        assert np.allclose(rows.sum(axis=1), 1.0)
        if not theory["families"][attr]["map"]["features"]:
            assert np.allclose(rows, np.asarray(theory["families"][attr]["map"]["table"])[0])


def test_a_gated_family_gives_the_default_row_outside_its_gate(world):
    schema, order, skel, values, theory = world
    gated = [a for a in order if theory["families"][a]["map"]["gate"]]
    for attr in gated:
        g = theory["families"][attr]["map"]["gate"]
        inside = skel.sub[g["sub"]] if g["positive"] else ~skel.sub[g["sub"]]
        default = np.asarray(theory["families"][attr]["map"]["table"])[-1]
        rows = expected_rows(schema, skel, values, theory, attr)
        assert np.allclose(rows[~inside], default)


def test_the_fixture_has_the_data_as_findings_and_the_queries(world):
    schema, order, skel, values, theory = world
    fx = roundtrip_fixture(schema, order, skel, values, theory, queries_per_template=2, seed=3)
    assert fx["entities"][schema.types[0]][0] == entity_name(schema.types[0], 0)
    assert set(fx["relations"]) == {f.name for f in schema.fks}
    assert len(fx["queries"]) == 2 * len(order)
    q = fx["queries"][0]
    assert q["attr"] == order[0] and abs(sum(q["expected"]) - 1.0) < 1e-9
    assert fx["states"]["order"] == order
