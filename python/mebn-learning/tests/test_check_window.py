"""What the window's Data page reads from a check, and hears while it runs (#3019)."""

import json

import pytest
from test_keys import FLIGHT, PARTS, WEATHER, flights, sqlite
from test_owndata import folder, pick

from mebn_learning import owndata
from mebn_learning.cli import EXIT_CANCELLED, main
from mebn_learning.owndata import check_data
from mebn_learning.progress import Cancelled


def table(c, name):
    return next(t for t in c.report["tables"] if t["table"] == name)


def events(err):
    return [json.loads(line) for line in err.splitlines() if line.startswith("{")]


@pytest.mark.parametrize("made", [flights, sqlite])
def test_the_first_rows_are_shown_as_they_were_read(tmp_path, made):
    src = made(tmp_path, flight=[*FLIGHT[:2], "2,,1,7," + "x" * 61, *FLIGHT[3:], "6,LGA,1,6,no", "7,LGA,1,6,no"])
    rows = table(check_data(src), "Flight")["first"]
    assert len(rows) == 5 and rows[0] == ["1", "JFK", "1", "6", "yes"]
    assert rows[1] == ["2", None, "1", "7", "x" * 59 + "\N{HORIZONTAL ELLIPSIS}"]


def test_a_table_with_fewer_rows_shows_them_all(tmp_path):
    assert len(table(check_data(flights(tmp_path)), "Weather")["first"]) == 4


@pytest.mark.parametrize("made", [flights, sqlite])
def test_each_part_of_a_link_says_how_many_of_its_values_are_found(tmp_path, made):
    c = check_data(made(tmp_path, flight=[*FLIGHT, "6,BOS,1,6,no", "7,,1,6,no", "8,na,1,9,no"]))
    (k,) = c.report["links"]
    assert k["parts"] == [
        {
            "column": "airport",
            "ref_column": "airport",
            "different": 3,
            "found": 2,
        },  # an empty cell and na are no values
        {"column": "day", "ref_column": "day", "different": 2, "found": 2},
        {"column": "hour", "ref_column": "hour", "different": 3, "found": 2},
    ]


def test_na_is_a_value_when_the_other_table_has_it(tmp_path):
    src = folder(
        tmp_path,
        {"Country": ["id,rich", "NA,no", "BR,yes"], "City": ["id,country,big", "1,NA,yes", "2,BR,no", "3,n/a,no"]},
        links=[("City", "country", "Country")],
    )
    (k,) = check_data(src).report["links"]
    assert k["parts"] == [{"column": "country", "ref_column": "id", "different": 2, "found": 2}]


def test_a_link_that_cant_be_checked_has_no_parts(tmp_path):
    weather = [*WEATHER, WEATHER[-1]]  # its key is the same twice
    (k,) = check_data(flights(tmp_path, weather=weather)).report["links"]
    assert k["match"] is None and "parts" not in k


def test_a_key_that_repeats_says_how_many_different_ones_it_has(tmp_path):
    src = flights(tmp_path, weather=[*WEATHER, WEATHER[-1]])
    stated = table(check_data(src), "Weather")
    assert stated["key"] is None and stated["tried"] == {"key": PARTS, "different_keys": 4}

    def choose(key):
        return table(check_data(src, [pick("no-key", "Weather", [], "choose-key", key=key)]), "Weather")

    assert choose(["airport"])["tried"] == {"key": ["airport"], "different_keys": 2}
    # the same for a table whose stated key is fine, and is changed
    c = check_data(src, [pick("no-key", "Flight", [], "choose-key", key=["airport", "day"])])
    assert table(c, "Flight")["tried"] == {"key": ["airport", "day"], "different_keys": 3}
    assert "tried" not in table(check_data(src), "Flight")


def test_a_row_without_a_key_isnt_one_more_different_key(tmp_path):
    src = folder(tmp_path, {"T": ["id,a", "1,x", "1,y", "2,x", ",y", ",x"]})
    assert table(check_data(src), "T")["tried"] == {"key": ["id"], "different_keys": 2}


def test_a_table_that_is_left_out_or_has_no_key_tried_none(tmp_path):
    src = flights(tmp_path, weather=[*WEATHER, WEATHER[-1]])
    c = check_data(src, [pick("no-key", "Weather", [], "leave-table-out")])
    assert "tried" not in table(c, "Weather")
    (src / "database.json").unlink()
    assert "tried" not in table(check_data(src), "Weather")


@pytest.mark.parametrize("made", [flights, sqlite])
def test_progress_names_each_table_before_it_is_read(tmp_path, made, capsys):
    src = made(tmp_path)
    assert main(["check-data", str(src), str(tmp_path / "run"), "--progress", "json"]) == 0
    said = events(capsys.readouterr().err)
    assert [e["detail"] for e in said[1:3]] == [
        {"table": "Weather", "number": 1, "of": 2},
        {"table": "Flight", "number": 2, "of": 2},
    ]
    assert said[0] == {"v": 1, "event": "step", "step": "check", "state": "running"}
    assert said[3]["state"] == "done" and said[3]["detail"] == {"tables": 2, "rows": 9, "ready": True}
    assert said[4] == {"v": 1, "event": "run", "state": "done"} and len(said) == 5
    assert not (tmp_path / "run" / "events.jsonl").exists()


def test_progress_ends_also_when_something_is_left_to_settle_or_wrong(tmp_path, capsys):
    src = flights(tmp_path, weather=[*WEATHER, WEATHER[-1]])
    run = ["check-data", str(src), str(tmp_path / "run"), "--progress", "json"]
    assert main(run) == 2
    said = events(capsys.readouterr().err)
    assert said[-2]["detail"]["ready"] is False and said[-1]["state"] == "done"
    assert main([*run, "--choices", str(tmp_path / "no.json")]) == 2
    assert events(capsys.readouterr().err)[-1] == {
        "v": 1, "event": "run", "state": "failed", "step": "check", "exit": 2, "reason": "bad-input",
    }  # fmt: skip
    assert main(["check-data", str(src), str(src / "run"), "--progress", "json"]) == 3
    assert events(capsys.readouterr().err)[-1]["reason"] == "cannot-write"


def test_only_the_folder_of_a_check_has_the_first_rows(tmp_path):
    src = flights(tmp_path)
    owndata.check_to_folder(src, tmp_path / "own")
    owndata.write_check(check_data(src), tmp_path / "shared")
    own, shared = (json.loads((tmp_path / f / "check.json").read_text()) for f in ("own", "shared"))
    assert all(len(t.pop("first")) >= 4 for t in own["tables"]) and own == shared


@pytest.mark.parametrize(("raised", "code", "last"), [
    (Cancelled, EXIT_CANCELLED, {"state": "cancelled"}),
    (KeyError, 1, {"state": "failed", "exit": 1, "reason": "unexpected-error"}),
])  # fmt: skip
def test_a_cancel_and_an_error_in_the_program_are_the_last_event(tmp_path, monkeypatch, capsys, raised, code, last):
    def stop(*_):
        raise raised

    monkeypatch.setattr(owndata, "render_check", stop)
    run = ["check-data", str(flights(tmp_path)), str(tmp_path / "run"), "--progress", "json"]
    assert main(run) == code
    assert events(capsys.readouterr().err)[-1] == {"v": 1, "event": "run", "step": "check", **last}


def test_without_the_option_nothing_is_shown(tmp_path, capsys):
    assert main(["check-data", str(flights(tmp_path)), str(tmp_path / "run")]) == 0
    assert events(capsys.readouterr().err) == []
