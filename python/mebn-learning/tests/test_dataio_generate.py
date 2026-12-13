"""The data folder format and the seeded generator."""

import json

import numpy as np
import pytest

from mebn_learning.dataio import read_dataset, read_truth, write_dataset
from mebn_learning.generate import generate, generate_to_folder


def _same(a, b):
    return all(np.array_equal(a[k], b[k]) for k in a) and a.keys() == b.keys()


def test_same_seed_gives_identical_data_and_truth(tmp_path):
    generate_to_folder(tmp_path / "a", seed=11, root_entities=20, p_gate=0.5)
    generate_to_folder(tmp_path / "b", seed=11, root_entities=20, p_gate=0.5)
    for f in sorted(p.name for p in (tmp_path / "a").iterdir()):
        assert (tmp_path / "a" / f).read_bytes() == (tmp_path / "b" / f).read_bytes(), f


def test_different_seeds_differ(tmp_path):
    a, b = generate(1, root_entities=30), generate(2, root_entities=30)
    assert not _same(a.values, b.values)


def test_round_trip_keeps_schema_skeleton_values_and_truth(tmp_path):
    g = generate_to_folder(tmp_path, seed=5, root_entities=15, p_gate=1.0)
    schema, order, skel, values = read_dataset(tmp_path)
    assert order == g.theory.order and schema.types == g.schema.types
    assert skel.n == g.skeleton.n and _same(values, g.values)
    assert all(np.array_equal(skel.fk[k], g.skeleton.fk[k]) for k in skel.fk)
    assert all(np.array_equal(skel.sub[k], g.skeleton.sub[k]) for k in skel.sub)
    truth = read_truth(tmp_path, schema)
    for name, fam in g.theory.families.items():
        assert truth.families[name].features == fam.features and truth.families[name].gate == fam.gate
        assert np.allclose(truth.families[name].table, fam.table)


def test_sizes_grow_by_the_fanout():
    g = generate(3, n_types=3, root_entities=10, fanout=4)
    assert [g.skeleton.n[t] for t in g.schema.types] == [10, 40, 160]


@pytest.mark.parametrize("kwargs", [{"n_types": 1}, {"root_entities": 0}, {"fanout": 0}])
def test_generate_rejects_bad_settings(kwargs):
    with pytest.raises(ValueError):
        generate(1, **kwargs)


def test_reader_names_the_file_for_a_bad_table(tmp_path):
    g = generate(4, root_entities=10)
    write_dataset(tmp_path, g.schema, g.theory.order, g.skeleton, g.values)
    t1 = tmp_path / "T1.csv"
    t1.write_text(t1.read_text().replace(",", ",99,", 1))  # shifts columns: breaks a relation or a value
    with pytest.raises(ValueError, match="T1.csv"):
        read_dataset(tmp_path)


def test_reader_reports_a_missing_table(tmp_path):
    g = generate(4, root_entities=10)
    write_dataset(tmp_path, g.schema, g.theory.order, g.skeleton, g.values)
    (tmp_path / "T0.csv").unlink()
    with pytest.raises(ValueError, match="T0.csv"):
        read_dataset(tmp_path)


def test_schema_json_lists_the_template_order(tmp_path):
    g = generate_to_folder(tmp_path, seed=6, root_entities=10)
    assert json.loads((tmp_path / "schema.json").read_text())["order"] == g.theory.order


def test_reader_names_the_file_when_the_id_column_is_missing(tmp_path):
    g = generate(4, root_entities=10)
    write_dataset(tmp_path, g.schema, g.theory.order, g.skeleton, g.values)
    t0 = tmp_path / "T0.csv"
    lines = t0.read_text().splitlines()
    t0.write_text("\n".join(",".join(line.split(",")[1:]) for line in lines) + "\n")  # drop the id column
    with pytest.raises(ValueError, match="T0.csv.*'id'"):
        read_dataset(tmp_path)
