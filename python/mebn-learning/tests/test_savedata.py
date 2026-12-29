"""``save-data`` (#4121): the names of the rows, the text, and what the user is told. MEBN itself reads the file in test_savedata_java.py."""

from __future__ import annotations

import json

import pytest

from mebn_learning import cli, savedata
from mebn_learning.savedata import number, row_names, symbol


@pytest.mark.parametrize(
    ("name", "written"),
    [
        ("N10156", "N10156"),
        ("9", "|9|"),
        ("1e5", "|1e5|"),
        ("ST 5", "|ST 5|"),
        ("São", "São"),
        ("São Paulo", "|São Paulo|"),
        ("Łódź", "~U0141~ód~U017A~"),
        ("😀", "~UD83D~~UDE00~"),
        ("a|b\\c", "|a\\|b\\\\c|"),
        ("~U0041~", "~U007E~U0041~"),
    ],
)
def test_a_name_is_written_as_mebn_writes_it(name, written):
    assert symbol(name) == written


@pytest.mark.parametrize(
    ("x", "written"),
    [
        (149.0, "149"),
        (-3.0, "-3"),
        (28.4, "28.4"),
        (0.0, "0"),
        (3e9, "3000000000.0"),
        (-(2.0**31), "-2147483648.0"),
        (3e-7, "3.0E-7"),
        (1.5e300, "1.5E300"),
    ],
)
def test_a_number_reads_back_as_the_same_number(x, written):
    assert number(x) == written and float(written) == x


def test_no_number_stands_for_infinity():
    with pytest.raises(ValueError, match="can't be saved"):
        number(float("inf"))


def test_a_row_keeps_its_name_unless_the_editor_would_lose_it():
    names, changed = row_names(
        {"House": ["7", "8", "type", "?x", "a#7", "Oak"], "Town": ["7", "OAK", "Oslo", "House 7", "$5", "="]}
    )
    assert names == {
        "House": ["House 7 (2)", "8", "House type", "House ?x", "House a_7", "House Oak"],
        "Town": ["Town 7", "Town OAK", "Oslo", "House 7", "Town $5", "Town ="],
    }
    assert ("House", "7", "House 7 (2)") in changed and len(changed) == 9


def test_no_two_rows_ever_get_the_same_name():
    keys = {"A": ["1", "A 1", "a 1", "A 1 (2)", "x#", "x_"], "B": ["1", "A 1", "B 1", "A x_"]}
    names, _ = row_names(keys)
    every = [n.upper() for own in names.values() for n in own]
    assert len(set(every)) == len(every) == 10


@pytest.fixture
def run(tmp_path):
    """What 'learn-data' leaves, made by hand: 4 houses in 2 towns, whose age is a number in the model and whose rent isn't."""
    learned, data = tmp_path / "run/learned", tmp_path / "run/check/data"
    learned.mkdir(parents=True)
    data.mkdir(parents=True)

    def write(file, content):
        file.write_text(content if isinstance(content, str) else json.dumps(content), encoding="utf-8")

    schema = {
        "types": ["Town", "House"],
        "fks": [{"name": "House.town", "src": "House", "dst": "Town"}],
        "attrs": [{"name": "House.Age", "etype": "House", "r": 2}, {"name": "House.Rent", "etype": "House", "r": 3}],
        "subs": {},
        "order": ["House.Age", "House.Rent"],
    }
    write(data / "schema.json", schema)
    write(data / "Town.csv", "id\n0\n1\n")
    write(data / "House.csv", "id,House.town,House.Age,House.Rent\n0,0,0,0\n1,0,1,2\n2,1,1,1\n3,1,0,0\n")
    towns, houses = [["1"], ["Łódź"]], [["1"], ["2"], ["3"], None]
    write(
        data / "keys.json", {"Town": {"columns": ["id"], "keys": towns}, "House": {"columns": ["id"], "keys": houses}}
    )
    write(data / "cells.json", {"House.Age": ["12", "28.4", "30", "0"]})
    write(
        data / "merged.json", {"House.Rent": {"state": 1, "different": 120, "rows": 1, "values": ["odd\nrent"] * 100}}
    )
    states = [{"state": "low", "is": "value", "rows": 2}, {"state": "missing", "is": "missing", "rows": 1}]
    write(
        tmp_path / "run/check/check.json",
        {"columns": [{"table": "House", "column": "Rent", "learn": True, "states": states}]},
    )
    write(learned / "learned.ubf", "")
    table = {"map": {"features": [], "gate": None, "table": [[0.5, 0.5]]}, "arcs": []}
    write(learned / "theory.json", {"schema": schema, "families": {"House.Age": table, "House.Rent": table}})
    age = {"written": "House__Age", "number": {"group": "House__Age_group", "whole": False}}
    age["states"] = [{"written": "up_to_12", "value": "up to 12"}, {"written": "above_12", "value": "over 12"}]
    rent = {"written": "House__Rent", "states": [{"written": w, "value": w} for w in ("low", "other", "missing")]}
    mapping = {"entity_types": {"Town": "Town", "House": "House"}, "relations": {"House.town": "House__town"}}
    write(learned / "mapping.json", {**mapping, "attributes": {"House.Age": age, "House.Rent": rent}})
    return tmp_path / "run"


def _statements(file):
    return [x for x in file.read_text(encoding="utf-8").split("\n") if x.startswith("(ASSERT")]


def test_the_file_has_every_row_link_and_value(run, tmp_path):
    savedata.save_data(run, tmp_path / "rows.plm")
    assert _statements(tmp_path / "rows.plm") == [
        "(ASSERT (Town_label |Town 1|))",
        "(ASSERT (Town_label ~U0141~ód~U017A~))",
        "(ASSERT (House_label |House 1|))",
        "(ASSERT (House_label |2|))",
        "(ASSERT (House_label |3|))",
        "(ASSERT (House_label |House row 4|))",
        "(ASSERT (= (House__town |House 1|) |Town 1|))",
        "(ASSERT (= (House__town |2|) |Town 1|))",
        "(ASSERT (= (House__town |3|) ~U0141~ód~U017A~))",
        "(ASSERT (= (House__town |House row 4|) ~U0141~ód~U017A~))",
        "(ASSERT (= (House__Age |House 1|) 12))",
        "(ASSERT (= (House__Age |2|) 28.4))",
        "(ASSERT (= (House__Age |3|) 30))",
        "(ASSERT (= (House__Age |House row 4|) 0))",
        "(ASSERT (= (House__Rent |House 1|) low))",
        "(ASSERT (= (House__Rent |2|) missing))",
        "(ASSERT (= (House__Rent |3|) other))",
        "(ASSERT (= (House__Rent |House row 4|) low))",
    ]


def test_a_model_without_numbers_gets_the_groups(run, tmp_path):
    """A run of 0.4.0, or a model whose column stayed a category."""
    file = run / "learned/mapping.json"
    mapping = json.loads(file.read_text())
    del mapping["attributes"]["House.Age"]["number"]
    file.write_text(json.dumps(mapping))
    savedata.save_data(run, tmp_path / "rows.plm")
    assert "(ASSERT (= (House__Age |2|) above_12))" in _statements(tmp_path / "rows.plm")


def test_the_first_lines_say_what_the_file_is(run, tmp_path, capsys):
    assert cli.main(["save-data", str(run), str(tmp_path / "rows.plm")]) == 0
    said = capsys.readouterr().out
    assert "rows.plm gets 6 rows: 4 of House, 2 of Town, with their keys and the 2 columns you learned." in said
    assert "These are your rows. Look through the file before you share it." in said
    assert "2 rows have their table before their name, such as Town 1:" in said
    assert "need the MEBN plug-in 1.26.0 or later" in said
    head = (tmp_path / "rows.plm").read_text(encoding="utf-8").split("\n\n")[0].split("\n")
    assert all(x.startswith("; ") for x in head)
    text = "\n".join(head)
    assert "These are your rows." in text and "Empty cells: 1 in House.Rent." in text
    assert '"other" in House.Rent is one of 120 values: odd rent, ' in text and "and 20 more." in text
    assert "1 is Town 1, 1 is House 1." in text


def test_too_many_rows_are_said_and_can_be_written_all_the_same(run, tmp_path, monkeypatch, capsys):
    monkeypatch.setattr(savedata, "MAX_ROWS", 5)
    out = tmp_path / "rows.plm"
    assert cli.main(["save-data", str(run), str(out)]) != 0
    error = capsys.readouterr().err
    assert "6 rows" in error and "--all-rows" in error and "mebn-learning ask" in error and not out.exists()
    assert cli.main(["save-data", str(run), str(out), "--all-rows"]) == 0
    assert "With more than 5 rows" in capsys.readouterr().out and len(_statements(out)) == 18


def test_a_save_that_fails_keeps_the_old_file(run, tmp_path, monkeypatch):
    out = tmp_path / "rows.plm"
    out.write_text("old")

    def full(*_):
        raise OSError(28, "No space left on device")

    monkeypatch.setattr(savedata.os, "replace", full)
    with pytest.raises(OSError, match="No space"):
        savedata.save_data(run, out)
    assert out.read_text() == "old" and [f.name for f in tmp_path.glob("*.plm")] == ["rows.plm"]
    assert not list(tmp_path.glob(".*.plm"))


def test_only_a_finished_run_can_be_saved(run, tmp_path, capsys):
    assert cli.main(["save-data", str(run), str(tmp_path / "rows.txt")]) != 0
    assert "ends in .plm" in capsys.readouterr().err
    (run / "learned/learned.ubf").unlink()
    assert cli.main(["save-data", str(run), str(tmp_path / "rows.plm")]) != 0
    assert "learned.ubf is missing" in capsys.readouterr().err
