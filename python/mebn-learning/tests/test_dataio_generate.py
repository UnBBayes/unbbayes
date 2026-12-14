"""The data folder format and the seeded generator."""

import json

import numpy as np
import pytest

from mebn_learning.configs import preset
from mebn_learning.dataio import read_dataset, read_truth, write_dataset
from mebn_learning.generate import generate_config, generate_to_folder


def small(**kw):
    """A G-main configuration small enough for a unit test."""
    return preset("G-main", **{"root_entities": 10, **kw})


def _same(a, b):
    return a.keys() == b.keys() and all(np.array_equal(a[k], b[k]) for k in a)


def test_same_seed_gives_identical_data_and_truth(tmp_path):
    generate_to_folder(tmp_path / "a", 11, small(p_gated_theories=1.0))
    generate_to_folder(tmp_path / "b", 11, small(p_gated_theories=1.0))
    for f in sorted(p.name for p in (tmp_path / "a").iterdir()):
        assert (tmp_path / "a" / f).read_bytes() == (tmp_path / "b" / f).read_bytes(), f


def test_different_seeds_differ():
    a, b = generate_config(1, small()), generate_config(2, small())
    assert not _same(a.train.values, b.train.values)


def test_round_trip_keeps_schema_skeleton_values_and_truth(tmp_path):
    gs = generate_to_folder(tmp_path, 5, small(p_gated_theories=1.0, p_gate=1.0))
    g = gs.train
    schema, order, skel, values = read_dataset(tmp_path)
    assert order == g.theory.order and schema.types == g.schema.types
    assert skel.n == g.skeleton.n and _same(values, g.values)
    assert all(np.array_equal(skel.fk[k], g.skeleton.fk[k]) for k in skel.fk)
    assert all(np.array_equal(skel.sub[k], g.skeleton.sub[k]) for k in skel.sub)
    truth = read_truth(tmp_path, schema)
    for name, fam in g.theory.families.items():
        assert truth.families[name].features == fam.features and truth.families[name].gate == fam.gate
        assert np.allclose(truth.families[name].table, fam.table)


def test_sizes_grow_by_the_fan_in():
    g = generate_config(3, small(n_types=3, relations=(3, 3), fan_in=4)).train
    assert [g.skeleton.n[t] for t in g.schema.types] == [10, 40, 160]


@pytest.mark.parametrize(
    "kw",
    [
        {"n_types": 1},
        {"root_entities": 0},
        {"fan_in": 0},
        {"states": (1, 3)},
        {"mechanism": "bogus"},
        {"max_parents": 4},
    ],
)
def test_bad_settings_are_rejected(kw):
    with pytest.raises(ValueError):
        preset("G-main", **kw)


def test_unknown_setting_and_unknown_set_are_rejected():
    with pytest.raises(ValueError, match="unknown settings"):
        preset("G-main", nonsense=1)
    with pytest.raises(ValueError, match="unknown configuration"):
        preset("G-huge")


def test_reader_names_the_file_for_a_bad_table(tmp_path):
    generate_to_folder(tmp_path, 4, small())
    t1 = tmp_path / "T1.csv"
    t1.write_text(t1.read_text().replace(",", ",99,", 1))  # shifts columns: breaks a relation or a value
    with pytest.raises(ValueError, match="T1.csv"):
        read_dataset(tmp_path)


def test_reader_reports_a_missing_table(tmp_path):
    generate_to_folder(tmp_path, 4, small())
    (tmp_path / "T0.csv").unlink()
    with pytest.raises(ValueError, match="T0.csv"):
        read_dataset(tmp_path)


def test_schema_json_lists_the_template_order(tmp_path):
    g = generate_to_folder(tmp_path, 6, small()).train
    assert json.loads((tmp_path / "schema.json").read_text())["order"] == g.theory.order


def test_reader_names_the_file_when_the_id_column_is_missing(tmp_path):
    generate_to_folder(tmp_path, 4, small())
    t0 = tmp_path / "T0.csv"
    lines = t0.read_text().splitlines()
    t0.write_text("\n".join(",".join(line.split(",")[1:]) for line in lines) + "\n")  # drop the id column
    with pytest.raises(ValueError, match=r"T0.csv.*'id'"):
        read_dataset(tmp_path)


def test_write_dataset_without_a_theory_writes_no_truth(tmp_path):
    g = generate_config(4, small()).train
    write_dataset(tmp_path, g.schema, g.theory.order, g.skeleton, g.values)
    assert not (tmp_path / "truth.json").exists() and read_truth(tmp_path, g.schema) is None


@pytest.mark.parametrize("bad", ["2", "-1"])
def test_reader_rejects_a_subclass_value_outside_0_1(tmp_path, bad):
    """A subclass cell other than 0 or 1 (for example a -1 'missing' marker) is an error naming file and column."""
    generate_to_folder(tmp_path, 4, small())
    schema, *_ = read_dataset(tmp_path)
    t = schema.types[0]
    sub = schema.subs[t][0]
    path = tmp_path / f"{t}.csv"
    lines = path.read_text().splitlines()
    col = lines[0].split(",").index(sub)
    cells = lines[1].split(",")
    cells[col] = bad
    lines[1] = ",".join(cells)
    path.write_text("\n".join(lines) + "\n")
    with pytest.raises(ValueError, match=rf"{t}.csv.*subclass column '{sub}'"):
        read_dataset(tmp_path)
