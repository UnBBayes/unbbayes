"""``mebn-learning check-data``: every problem listed at once, the choices applied, the user's files untouched (#3009)."""

import contextlib
import copy
import csv
import hashlib
import json
import pickle
import shutil
import sqlite3
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import mtheory, owndata, relational
from mebn_learning.cli import main
from mebn_learning.dataio import read_dataset
from mebn_learning.importer import import_database
from mebn_learning.owndata import DataCheckError, NotOurFolder, check_data, check_to_folder
from mebn_learning.relational import MAIN, OWN, RULE_SETS, _encode_numeric, load_database, preprocess

HERE = Path(__file__).parent
FIXTURES = HERE / "fixtures"
PICTURES = HERE.parent / "docs" / "evidence" / "design-0.3.0-pictures"


def folder(tmp_path, tables, links=(), keys=None, **spec):
    """A folder of CSV files; ``tables`` maps a name to its lines, and every key is ``id`` unless ``keys`` says otherwise."""
    src = tmp_path / "mine"
    src.mkdir()
    for t, lines in tables.items():
        (src / f"{t}.csv").write_text("\n".join(lines) + "\n", encoding="utf-8")
    keys = keys or {}
    spec = {
        "tables": {t: {"primary_key": keys.get(t, ["id"])} for t in tables},
        "foreign_keys": [{"table": a, "columns": [c], "references": b} for a, c, b in links],
        **spec,
    }
    (src / "database.json").write_text(json.dumps(spec), encoding="utf-8")
    return src


def pick(problem, table, columns, choice, references=None, **more):
    return {"problem": problem, "table": table, "columns": columns, "references": references, "choice": choice, **more}


def by_table(report):
    return {t["table"]: (t["kept"], t["left_out"]) for t in report["tables"]}


def counts(report):
    return {(p["problem"], p["table"], *p["columns"]): p["rows"] for p in report["problems"]}


@pytest.fixture
def spoiled(tmp_path):
    """The tables of picture 04: 12 empty and 3 unmatched keys, and 25 empty values, all in Report."""
    src = tmp_path / "vehicle-tables"
    shutil.copytree(PICTURES / "vehicle-400", src)
    shutil.copy(PICTURES / "Report-problems.csv", src / "Report.csv")
    return src


# --- the example of the design page


def test_the_example_gives_the_counts_of_picture_04(spoiled):
    r = check_data(spoiled).report
    assert r["ready"] and not r["to_settle"]
    assert counts(r) == {
        ("unmatched-key", "Report", "ReportedObject"): 3,
        ("empty-key", "Report", "ReportedRegion"): 12,
        ("empty-value", "Report", "ImageTypeReport"): 25,
    }
    assert all(p["of"] == 400 and p["by"] == "default" for p in r["problems"])
    (unmatched,) = (p for p in r["problems"] if p["problem"] == "unmatched-key")
    assert unmatched["references"] == "Object" and unmatched["examples"] == [{"value": "0:o999", "rows": 3}]
    assert by_table(r) == {
        "Region": (60, 0),
        "Object": (400, 0),
        "Report": (385, 15),
        "Object_TimeStep": (800, 0),
        "Report_TimeStep": (770, 30),
        "TimeStep": (2, 0),
    }
    (belong,) = (t["belong_to"] for t in r["tables"] if t["table"] == "Report_TimeStep")
    assert belong == {"Report": 30}


def test_the_example_compares_the_rows_left_out_with_the_rows_kept(spoiled):
    (who,) = (w for w in check_data(spoiled).report["who_is_left_out"] if w["table"] == "Report")
    assert (who["left_out"], who["kept"]) == (15, 385)
    image, gis = who["columns"]  # the column where they differ most comes first
    assert (image["column"], image["points"], image["large"]) == ("ImageTypeReport", 10.0, False)
    assert (gis["column"], gis["points"]) == ("GISReport", 4.6)

    def shares(column):
        return {s["state"]: (s["left_out"], s["kept"]) for s in column["states"]}

    assert shares(image) == {
        "NonVehicle": (6.7, 16.6),
        "Tracked": (46.7, 41.0),
        "Wheeled": (40.0, 36.1),
        "missing": (6.7, 6.2),
    }
    assert shares(gis) == {"OffRoad": (33.3, 36.1), "Road": (40.0, 41.8), "VeryRough": (26.7, 22.1)}


def test_the_example_can_be_learned_and_its_choices_given_back(spoiled, tmp_path, capsys):
    run = tmp_path / "run"
    before = {f.name: f.read_bytes() for f in spoiled.iterdir()}
    assert main(["check-data", str(spoiled), str(run)]) == 0
    said = capsys.readouterr().out
    assert "Report.ReportedRegion is empty in 12 of 400 rows. Choice: leave-rows-out." in said
    assert "45 rows left out" in said
    assert {f.name: f.read_bytes() for f in spoiled.iterdir()} == before  # the user's files don't change
    _, _, skel, _ = read_dataset(run / "data")
    assert skel.n["Report"] == 385 and skel.fk["Report_TimeStep.Report"].max() == 384
    with open(run / "left-out.csv", newline="", encoding="utf-8") as fh:
        rows = list(csv.DictReader(fh))
    assert len(rows) == 45
    why = json.loads(rows[0].pop("why"))
    assert rows[0] == {"table": "Report", "row": "5", "key": "0:p5", "reason": "ReportedRegion is empty"}
    assert why == {"code": "empty", "columns": ["ReportedRegion"]}
    assert "Who is left out of Report" in (run / "import-report.md").read_text(encoding="utf-8")
    assert main(["learn", str(run / "data")]) == 0
    first = {f.name: f.read_bytes() for f in run.iterdir() if f.is_file()}
    assert main(["check-data", str(spoiled), str(run), "--choices", str(run / "choices.json")]) == 0
    assert {f.name: f.read_bytes() for f in run.iterdir() if f.is_file()} == first


def test_keeping_the_rows_drops_the_link_and_only_that_link(spoiled):
    c = check_data(spoiled, [pick("empty-key", "Report", ["ReportedRegion"], "drop-link", "Region")])
    assert by_table(c.report)["Report"] == (397, 3) and by_table(c.report)["Report_TimeStep"] == (794, 6)
    assert [k["columns"] for k in c.report["links"] if not k["used"]] == [["ReportedRegion"]]
    assert "Report.ReportedRegion" not in {f.name for f in c.loaded.schema.fks}
    assert "Report.ReportedRegion" not in c.loaded.values  # still an identifier, not a column to learn
    (saved,) = (x for x in c.choices if x["problem"] == "empty-key")
    assert (saved["choice"], saved["by"]) == ("drop-link", "user")


# --- the evaluation's import


@pytest.mark.parametrize(
    ("source", "rules", "digest"),
    [
        ("uw-cse-like", "main", "96611b135dfd73c0a262dc9f826d6e0dd57512ade43f50c3447e4939ae5c02e8"),
        ("uw-cse-like", "sensitivity", "c0590940e3f0d27d944bbab614b0f493f40714e9c8be39b9a6522abe060f2abc"),
        ("financial-like", "main", "5d18208fdb100f9b020cd6b594e46713d08510563bea38b84643e687ff7b6e1a"),
        ("financial-like", "sensitivity", "31f8025deb3f89bf8c48b09f8654fce31ae1e9a7d6e0b5a9651fa19949903332"),
        ("hepatitis-like", "main", "908d845278c3d60e1eb1b882e418b7be65a1524e67d480d2cffa081bd8f26d11"),
        ("hepatitis-like", "sensitivity", "57a4737f6a9f45c81599dd485a47707db756a0f58ebf39c002ed7d2ca627efd7"),
        ("mutagenesis-like", "main", "7e3810852326c40309c81fab86e49d687ff69b22d42a510fa9dba2015c0d2532"),
        ("mutagenesis-like", "sensitivity", "a8397572ab7bc82e82868bf19d77736582b24bff68797cb321d1dd707bf9c5f2"),
        ("vehicle-400", "main", "e3650ba7c89d6d9227a4bc3c01dd377a85fa4c009e7eba302e817391f303817b"),
        ("vehicle-400", "sensitivity", "847f0c61b17255c676dc8a4d3d2a95c88e2b55f662464d0591ae173da9753497"),
    ],
)
def test_the_evaluations_import_gives_the_same_bytes_as_before(source, rules, digest, tmp_path):
    """The digests are of what main's code wrote at a9db55b6d, before this command existed."""
    src = FIXTURES / source if (FIXTURES / source).is_dir() else PICTURES / source
    import_database(src, tmp_path / "out", RULE_SETS[rules])
    h = hashlib.sha256()
    for f in sorted((tmp_path / "out").iterdir()):
        h.update(f.name.encode() + b"\0" + f.read_bytes().replace(b"\r\n", b"\n") + b"\0")
    assert h.hexdigest() == digest


@pytest.mark.parametrize("name", ["vehicle-400", "vehicle-60"])
def test_tables_without_problems_give_the_same_data_as_the_evaluations_import(name, tmp_path):
    import_database(PICTURES / name, tmp_path / "eval")
    done = check_to_folder(PICTURES / name, tmp_path / "run")
    assert done.report["problems"] == [] and done.left_out == []
    files = {f.name for f in (tmp_path / "eval").iterdir()} - {"import-report.md"}
    assert {f.name for f in (tmp_path / "run" / "data").iterdir()} == files | {owndata.KEYS_FILE}  # not for the learner
    for f in files:
        assert (tmp_path / "run" / "data" / f).read_bytes() == (tmp_path / "eval" / f).read_bytes(), f


# --- keys


def test_rows_go_with_the_rows_they_belong_to_through_several_tables(tmp_path):
    src = folder(
        tmp_path,
        {
            "A": ["id,x", "a1,u", "a2,v", "a3,u"],
            "B": ["id,a,y", "b1,a1,u", "b2,,v", "b3,a3,u", "b4,a2,v"],
            "C": ["id,b,z", "c1,b2,u", "c2,b1,v", "c3,b3,u"],
            "D": ["id,c,w", "d1,c1,u", "d2,c2,v", "d3,c3,u"],
        },
        [("B", "a", "A"), ("C", "b", "B"), ("D", "c", "C")],
    )
    c = check_data(src)
    assert by_table(c.report) == {"A": (3, 0), "B": (3, 1), "C": (2, 1), "D": (2, 1)}
    assert [(x["table"], x["key"]) for x in c.left_out] == [("B", "b2"), ("C", "c1"), ("D", "d1")]
    assert c.loaded.skeleton.fk["D.c"].tolist() == [0, 1]  # d2 and d3 point at the kept rows c2 and c3


def test_a_table_that_points_at_itself_and_a_circle_of_tables_end(tmp_path):
    src = folder(
        tmp_path,
        {
            "P": ["id,boss,q,x", "p1,p1,q1,u", "p2,p1,q2,v", "p3,p9,q1,u", "p4,p3,q2,v", "p5,p4,q1,u"],
            "Q": ["id,p,y", "q1,p1,u", "q2,p2,v", "q3,p5,u"],
        },
        [("P", "boss", "P"), ("P", "q", "Q"), ("Q", "p", "P")],
    )
    r = check_data(src).report
    assert by_table(r) == {"P": (2, 3), "Q": (2, 1)}  # p3 names nobody; p4, p5 and q3 follow


def test_the_words_for_missing_are_empty_keys_unless_a_row_has_that_key(tmp_path):
    lines = ["id,land,x", "1,NA,u", "2,BR,v", "3,n/a,u", "4, ,v", "5,XX,u"]
    r = check_data(
        folder(tmp_path, {"Land": ["id,y", "NA,u", "BR,v"], "City": lines}, [("City", "land", "Land")])
    ).report
    assert counts(r) == {("empty-key", "City", "land"): 2, ("unmatched-key", "City", "land"): 1}
    (empty,) = (p for p in r["problems"] if p["problem"] == "empty-key")
    assert empty["written_as"] == [{"value": "", "rows": 1}, {"value": "n/a", "rows": 1}]
    assert "Counted as empty: n/a." in owndata.problem_text(empty)


def test_keys_are_compared_as_text(tmp_path):
    big = 12345678901234567
    tables = {
        "A": ["id,x", "007,u", "7,v", f"{big},u", f"{big + 1},v"],
        "B": ["id,a,y", "1,7.0,u", "2,007,v", f"3,{big + 1},u", "4, 7 ,v"],
    }
    c = check_data(folder(tmp_path, tables, [("B", "a", "A")]))
    assert c.report["problems"] == []
    assert c.loaded.skeleton.fk["B.a"].tolist() == [1, 0, 3, 1]


def test_unmatched_keys_that_would_match_as_numbers_are_said_and_nothing_else_changes(tmp_path):
    tables = {
        "A": ["id,x", "007,u", "0008.50,v", "x9,u", "10,v"],
        "B": ["id,a,y", "1,7,u", "2,7,v", "3,+8.5,u", "4,9,v", "5,-10,u", "6,x09,v", "7,10,u", "8,007,v"],
    }
    c = check_data(folder(tmp_path, tables, [("B", "a", "A")]))
    (p,) = c.report["problems"]
    assert (p["rows"], p["different"]) == (6, 5)
    assert p["as_numbers"] == {"rows": 3, "value": "7", "key": "007"}
    assert owndata.problem_text(p).endswith(" 3 of them would match if 007 and 7 were the same key.")
    assert by_table(c.report)["B"] == (2, 6)  # still unmatched


def test_long_keys_that_differ_only_at_the_end_never_match_as_numbers(tmp_path):
    long = "9" * 5000
    tables = {"A": ["id,x", f"{long}1,u", "a,v"], "B": ["id,a,y", f"1,{long}2,u", "2,a,v", "3,b,u"]}
    (p,) = check_data(folder(tmp_path, tables, [("B", "a", "A")])).report["problems"]
    assert p["rows"] == 2 and "as_numbers" not in p


def test_a_row_without_its_own_key_is_left_out_and_counted(tmp_path):
    tables = {"A": ["id,x", "a1,u", ",v", "a3,u"], "B": ["id,a,y", "1,a1,u", "2,a3,v"]}
    c = check_data(folder(tmp_path, tables, [("B", "a", "A")]))
    assert counts(c.report) == {("empty-row-key", "A", "id"): 1}
    why = {"code": "empty-key", "columns": ["id"]}
    assert c.left_out == [{"table": "A", "row": 2, "key": "", "reason": "its key id is empty", "why": why}]


@pytest.mark.parametrize("stated", [[], ["day"]])
def test_a_table_without_a_key_waits_for_the_user(tmp_path, stated):
    tables = {
        "Flight": ["day,no,late", "1,10,yes", "1,11,no", "2,10,no", "2,11,yes"],
        "T": ["id,x", "1,u", "2,v", "3,u"],
    }
    src = folder(tmp_path, tables, keys={"Flight": stated})
    waiting = check_data(src)
    (p,) = waiting.report["problems"]
    assert (p["problem"], p["choice"], p["unique_columns"]) == ("no-key", None, [])
    assert p["reason"] == ("the key day is the same in 4 rows" if stated else "no key is stated")
    assert not waiting.report["ready"] and waiting.loaded is None and waiting.choices == []

    named = check_data(src, [pick("no-key", "Flight", [], "choose-key", key=["day", "no"])])
    assert named.report["ready"] and named.loaded.order == ["Flight.late", "T.x"]
    wrong = check_data(src, [pick("no-key", "Flight", [], "choose-key", key=["no"])])
    assert wrong.report["to_settle"] == ["Flight: the key no is the same in 4 rows"]
    out = check_data(src, [pick("no-key", "Flight", [], "leave-table-out")])
    assert out.report["ready"] and out.loaded.schema.types == ["T"]
    assert by_table(out.report)["Flight"] == (0, 4)


def test_links_to_a_table_that_is_left_out_are_not_used_and_no_row_goes(tmp_path):
    tables = {"A": ["n,x", "a,u", "a,v"], "B": ["id,a,y", "1,a,u", "2,a,v", "3,a,u"]}
    src = folder(tmp_path, tables, [("B", "a", "A")], keys={"A": []})
    c = check_data(src, [pick("no-key", "A", [], "leave-table-out")])
    assert c.report["ready"] and by_table(c.report)["B"] == (3, 0)
    assert [(k["used"], k["reason"]) for k in c.report["links"]] == [(False, "table A is left out")]
    assert c.loaded.order == ["B.y"]  # the link's column stays an identifier


def test_nothing_is_written_to_learn_from_when_every_row_would_go(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "a,u"], "B": ["id,a,y", "1,,u", "2,z,v"]}, [("B", "a", "A")])
    done = check_to_folder(src, tmp_path / "run")
    assert done.report["to_settle"] == ["B: every row would be left out"]
    assert not (tmp_path / "run" / "data").exists()


# --- the reasons as codes, for a window in another language (#3019)


def test_the_reasons_have_a_code_with_its_values(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "a,u", "b,v"], "B": ["id,a,y", "1,,u", "2,z,v", "3,a,u", "4,b,v"], "C": ["id,b,w", "8,2,u", "9,3,v"]},
                 [("B", "a", "A"), ("C", "b", "B")])  # fmt: skip
    bad = {
        "Empty.csv": (b"", {"code": "empty-file"}),
        "Latin.csv": ("id,x\n1,é\n".encode("latin-1"), {"code": "not-utf-8"}),
        "Semi.csv": (b"id;x\n1;2\n", {"code": "no-commas"}),
        "NoName.csv": (b"id,,x\n1,2,3\n", {"code": "no-name", "column": 2}),
        "Twice.csv": (b"id,x,x\n1,2,3\n", {"code": "same-name", "name": "x"}),
        "Cells.csv": (b"id,x\n1,2,3\n", {"code": "cells", "cells": 3, "header": 2}),
        "Quote.csv": (b'id,x\n1,"a"b\n', {"code": "not-csv", "said": "',' expected after '\"'"}),
    }
    (files := tmp_path / "files").mkdir()
    for name, (text, _) in bad.items():
        (files / name).write_bytes(text)
    found = check_data(files).report["files_not_read"]
    assert {f["file"]: f["why"] for f in found} == {n: why for n, (_, why) in bad.items()}
    c = check_data(src)
    assert [(x["table"], x["row"], x["why"]) for x in c.left_out] == [
        ("B", 1, {"code": "empty", "columns": ["a"]}),
        ("B", 2, {"code": "not-there", "columns": ["a"], "value": "z", "table": "A"}),
        ("C", 1, {"code": "belongs", "table": "B"}),
    ]
    json.dumps(c.report)


def test_what_is_missing_has_a_code_too_and_a_report_can_be_copied(tmp_path):
    (empty := tmp_path / "empty").mkdir()
    (none,) = check_data(empty).report["files_not_read"]
    assert none["why"] == {"code": "no-csv"}
    src = folder(tmp_path, {"A": ["id,x", "a,u", "b,v"], "B": ["id,x", "1,u"]})
    (src / "B.csv").unlink()
    spec = json.loads((src / "database.json").read_text())
    spec["tables"]["a/b"] = {"primary_key": ["id"]}
    (src / "database.json").write_text(json.dumps(spec))
    report = check_data(src).report
    assert {f["file"]: f["why"]["code"] for f in report["files_not_read"]} == {
        "B.csv": "no-file",
        "a/b.csv": "file-name",
    }
    with contextlib.closing(sqlite3.connect(tmp_path / "none.sqlite")) as db:
        db.execute("CREATE TABLE t (x)")
        db.execute("DROP TABLE t")
        db.commit()
    (none,) = check_data(tmp_path / "none.sqlite").report["files_not_read"]
    assert none["why"] == {"code": "no-tables"}
    for again in (copy.deepcopy(report), pickle.loads(pickle.dumps(report))):
        assert again == report and again["files_not_read"][0]["reason"].why == report["files_not_read"][0]["reason"].why


def test_a_link_that_is_not_used_says_why_as_a_code(tmp_path):
    tables = {"A": ["n,x", "a,u", "a,v"], "B": ["id,a,y", "1,a,u", "2,a,v", "3,,u"]}
    src = folder(tmp_path, tables, [("B", "a", "A")], keys={"A": []})
    (link,) = check_data(src, [pick("no-key", "A", [], "leave-table-out")]).report["links"]
    assert link["why"] == {"code": "leave-table-out", "table": "A"}
    (link,) = check_data(src).report["links"]
    assert link["why"] == {"code": "no-key-yet"}
    (tmp_path / "two").mkdir()
    src = folder(tmp_path / "two", {"A": ["id,x", "a,u", "b,v"], "B": tables["B"]}, [("B", "a", "A")])
    (link,) = check_data(src, [pick("empty-key", "B", ["a"], "drop-link", "A")]).report["links"]
    assert not link["used"] and link["why"] == {"code": "drop-link"}
    (link,) = check_data(src).report["links"]
    assert link["used"] and link["reason"] is None and "why" not in link


def test_each_column_says_what_it_can_depend_on(tmp_path):
    tables = {
        "A": ["id,x,z", "a,u,p", "b,v,q", "c,u,q"],
        "B": ["id,a,y", "1,a,u", "2,b,v", "3,a,v"],
        "C": ["id,b,w", "7,1,u", "8,2,v", "9,3,v"],
        "D": ["id,c,k", "4,7,u", "5,8,v", "6,9,u"],
        "Alone": ["id,m", "1,u", "2,v", "3,u"],
    }
    c = check_data(folder(tmp_path, tables, [("B", "a", "A"), ("C", "b", "B"), ("D", "c", "C")]))
    can = {f"{f['table']}.{f['column']}": f["can_depend_on"] for f in c.report["columns"] if f["learn"]}
    assert can == {  # at most two links away, whatever the order
        "A.x": ["A.z", "B.y", "C.w"],
        "A.z": ["A.x", "B.y", "C.w"],
        "B.y": ["A.x", "A.z", "C.w", "D.k"],
        "C.w": ["A.x", "A.z", "B.y", "D.k"],
        "D.k": ["B.y", "C.w"],
        "Alone.m": [],
    }
    assert all("can_depend_on" not in f for f in c.report["columns"] if not f["learn"])


# --- who is left out


def left_out_tables(tmp_path, out_u, out_v, kept_u, kept_v):
    rows = [("", "u")] * out_u + [("", "v")] * out_v + [("a", "u")] * kept_u + [("a", "v")] * kept_v
    lines = ["id,a,y"] + [f"{i},{a},{y}" for i, (a, y) in enumerate(rows)]
    return folder(tmp_path, {"A": ["id,x", "a,u", "b,v"], "B": lines}, [("B", "a", "A")])


@pytest.mark.parametrize(
    ("rows", "points", "large"),
    [
        ((6, 4, 4, 6), 20.0, True),
        ((3, 2, 40, 60), 20.0, True),
        ((59, 41, 40, 60), 19.0, False),
        ((5, 0, 0, 5), 100.0, True),
    ],
)
def test_twenty_points_on_any_state_is_a_large_difference(tmp_path, rows, points, large):
    (who,) = check_data(left_out_tables(tmp_path, *rows)).report["who_is_left_out"]
    assert (who["columns"][0]["points"], who["columns"][0]["large"]) == (points, large)


def test_a_large_difference_is_said_in_the_report(tmp_path):
    text = owndata.render_check(check_data(left_out_tables(tmp_path, 9, 1, 2, 8)).report)
    assert "**A large difference.**" in text and "| u | 90% | 20% |" in text


# --- empty values


def test_missing_is_a_state_on_top_of_the_six_values_or_the_column_is_not_learned(tmp_path):
    lines = ["id,x,y"] + [
        f"{i},{v},{'u' if i % 2 else 'v'}" for i, v in enumerate(["a", "b", "c", "d", "e", "f", ""] * 2)
    ]
    src = folder(tmp_path, {"T": lines})
    c = check_data(src)
    assert counts(c.report) == {("empty-value", "T", "x"): 2}
    assert c.loaded.labels["T.x"] == ["a", "b", "c", "d", "e", "f", "missing"]
    without = check_data(src, [pick("empty-value", "T", ["x"], "leave-column-out")])
    assert without.loaded.order == ["T.y"] and by_table(without.report)["T"] == (14, 0)
    assert {"it has empty values, and you chose not to learn it"} == {
        n["reason"] for n in without.loaded.notes if n["column"] == "x"
    }


def test_the_users_order_survives_a_column_that_is_left_out(tmp_path):
    src = folder(tmp_path, {"T": ["id,x,y,z", "1,a,u,p", "2,,v,q", "3,b,u,p", "4,a,v,q"]}, order=["T.z", "T.x", "T.y"])
    assert check_data(src).loaded.order == ["T.z", "T.x", "T.y"]
    assert check_data(src, [pick("empty-value", "T", ["x"], "leave-column-out")]).loaded.order == ["T.z", "T.y"]


# --- how each column will be treated (#3029)


def facts(report):
    return {(c["table"], c["column"]): c for c in report["columns"]}


def lines(**columns):
    """The lines of a CSV with an ``id`` and these columns."""
    rows = zip(*columns.values(), strict=True)
    return [",".join(["id", *columns])] + [",".join(map(str, (i, *row))) for i, row in enumerate(rows)]


def test_the_example_starts_with_the_columns_of_picture_05():
    r = check_data(PICTURES / "vehicle-400").report
    learned = [c for c in r["columns"] if c["learn"]]
    assert [(c["column"], c["table"], c["treat"], len(c["states"]), c["empty"]) for c in learned] == [
        ("TerrainType", "Region", "category", 3, 0),
        ("Weather", "Region", "category", 2, 0),
        ("ObjectType", "Object", "category", 3, 0),
        ("GISReport", "Report", "category", 3, 0),
        ("ImageTypeReport", "Report", "category", 3, 0),
        ("Speed", "Object_TimeStep", "category", 5, 0),
        ("MTI", "Report_TimeStep", "category", 4, 0),
    ]
    speed = facts(r)["Object_TimeStep", "Speed"]
    assert speed["rows"] == sum(s["rows"] for s in speed["states"]) == 800
    assert facts(r)["Report", "id"]["reason"] == "key" and facts(r)["Report", "ReportedRegion"]["reason"] == "link"


def test_a_number_has_its_groups_and_cut_points(tmp_path):
    src = folder(tmp_path, {"T": lines(delay=range(1, 31), y="ab" * 15)})
    c = check_data(src)
    f = facts(c.report)["T", "delay"]
    assert (f["treat"], f["reason"], f["learn"], f["different"]) == ("number", "numbers", True, 30)
    low, high = f["cuts"]
    assert [(s["is"], s["over"], s["up_to"], s["rows"]) for s in f["states"]] == [
        ("group", None, low, 10),
        ("group", low, high, 10),
        ("group", high, None, 10),
    ]
    assert [s["state"] for s in f["states"]] == c.loaded.labels["T.delay"]


YEARS = range(1990, 2020)


def test_groups_are_named_in_one_place_and_two_limits_never_look_the_same():
    names = owndata.group_names
    assert names([10.0, 16.5]) == ["up to 10", "10 to 16.5", "over 16.5"]
    assert names([71.6]) == ["up to 71.6", "over 71.6"] and names([]) == ["any number"]
    assert names([1.0000001, 1.0000002]) == ["up to 1.0000001", "1.0000001 to 1.0000002", "over 1.0000002"]
    assert names([1 / 3]) == ["up to 0.333333", "over 0.333333"]
    assert names([1234567.25 + 1 / 3]) == ["up to 1,234,568", "over 1,234,568"]  # and not 1.23457e+06
    # a limit that was rounded is written in full, so the words and the file say the same (#4392)
    assert names([0.123456789]) == ["up to 0.123456789", "over 0.123456789"]
    assert names([1234567.5]) == ["up to 1,234,567.5", "over 1,234,567.5"]
    assert names([-0.5, 0.0, None]) == ["up to -0.5", "-0.5 to 0", "0 to infinity", "over infinity"]
    assert owndata.group_limits([1.5]) == [{"over": None, "up_to": 1.5}, {"over": 1.5, "up_to": None}]


@pytest.mark.parametrize(
    ("column", "values", "says"),
    [
        ("year", YEARS, "up to 1999.67, 1999.67 to 2009.33, over 2009.33"),
        ("ModelYear", range(1950, 1981), "up to 1960, 1960 to 1970, over 1970"),
        ("ano_nascimento", range(1950, 1981), "up to 1960, 1960 to 1970, over 1970"),
        ("AnoNascimento", range(1950, 1981), "up to 1960, 1960 to 1970, over 1970"),
        (
            "year",
            [*range(1950, 1980), "NA"],
            "up to 1959.67, 1959.67 to 1969.33, over 1969.33",
        ),  # an empty cell says nothing
        ("NascAno", range(1950, 1981), "up to 1960, 1960 to 1970, over 1970"),
        ("seats", range(1950, 1981), "up to 1,960, 1,960 to 1,970, over 1,970"),  # a quantity in the same range
        ("plano", range(1950, 1981), "up to 1,960, 1,960 to 1,970, over 1,970"),  # ends in ano, and isn't a year
        ("cost_per_year", range(1000, 4100, 100), "up to 2,000, 2,000 to 3,000, over 3,000"),  # too large for years
        ("year", [*range(1950, 1980), 1980.5], "up to 1,960, 1,960 to 1,970, over 1,970"),  # not whole
    ],
)
def test_years_have_no_comma_and_quantities_keep_theirs(tmp_path, column, values, says):
    n = len(values)
    c = check_data(folder(tmp_path, {"T": lines(**{column: values, "y": ("ab" * n)[:n]})}))
    f = facts(c.report)["T", column]
    assert f"3 groups: {says}." in owndata.column_text(f)
    assert f.get("years", False) == ("," not in says.replace(", ", " "))
    low, high = (f"{x:g}" for x in f["cuts"])  # what is saved is the same for both, and has no comma
    assert c.loaded.labels[f"T.{column}"][:3] == [f"(-inf, {low}]", f"({low}, {high}]", f"({high}, +inf]"]


def test_a_number_of_years_is_not_a_year():
    """Its name has *year* in it, and one large value alone doesn't make the others years (#3561)."""
    assert not relational.are_years("years_employed", [*range(1, 31), 1250])
    assert relational.are_years("year_employed", [1000, 2999]) and not relational.are_years(
        "year_employed", [999, 2000]
    )


HOURS = [*[40] * 10, 10, 15, 18, 20, 22, 25, 28, 30, 34, 36]  # a cap: the last group had no row
MOSTLY_LARGEST = [*[40] * 14, 10, 15, 18, 20, 22, 25]  # one group had every row
MIDDLE = [1, 2, 3, *[40] * 8, 45, 50, 55, 60, 65, 70]  # the middle group had none


@pytest.mark.parametrize("empty", [0, 3])
@pytest.mark.parametrize(
    ("numbers", "groups"),
    [
        (HOURS, [(None, 28.6667, 7), (28.6667, None, 13)]),
        (MOSTLY_LARGEST, [(None, 25, 6), (25, None, 14)]),
        (MIDDLE, [(None, 40, 11), (40, None, 6)]),
    ],
)
def test_a_group_that_no_row_is_in_is_merged_and_the_model_has_the_same_groups(tmp_path, numbers, groups, empty):
    cells = [*numbers, *[""] * empty]
    src, run = folder(tmp_path, {"T": lines(hours=cells, y=["uv"[i % 2] for i in range(len(cells))])}), tmp_path / "run"
    f = facts(check_to_folder(src, run).report)["T", "hours"]
    said = [(s["over"], s["up_to"], s["rows"]) for s in f["states"] if s["is"] == "group"]
    assert [x[2] for x in said] == [g[2] for g in groups]
    for got, want in zip(said, groups, strict=True):
        assert got[:2] == tuple(None if x is None else pytest.approx(x, abs=1e-4) for x in want[:2])
    rows = [s["rows"] for s in f["states"]]
    assert sum(rows) == len(cells) and 0 not in rows
    assert [s["rows"] for s in f["states"] if s["is"] == "missing"] == [empty] * bool(empty)
    assert main(["learn", str(run / "data"), "--out", str(tmp_path / "out")]) == 0
    learned = json.loads((tmp_path / "out" / "theory.json").read_text())["families"]["T.hours"]["map"]["table"]
    r = len(rows)
    assert learned == [pytest.approx([(k + 1 / r) / (len(cells) + 1) for k in rows])]


def test_a_group_is_empty_by_the_learning_rows_and_a_hidden_row_still_gets_a_learned_one(tmp_path):
    """The learning rows are capped at 40. Of the hidden ones, 50 and 60 are over the cap: there was a group for them that
    no learning row was in."""
    cells = [*HOURS, 50, 60, 12]
    db = owndata.read_source(folder(tmp_path, {"T": lines(hours=cells)})).db
    ld = preprocess(db, OWN, {"T": np.arange(len(cells)) < 20})
    (f,) = (f for f in owndata.column_facts(ld, db) if f["learn"])
    assert [s["rows"] for s in f["states"]] == [8, 15]
    assert ld.values["T.hours"][20:].tolist() == [1, 1, 0]
    only_hidden = preprocess(db, OWN, {"T": np.arange(len(cells)) >= 20})  # and the other way round
    assert set(only_hidden.values["T.hours"][20:]) == set(range(len(only_hidden.labels["T.hours"])))


def test_no_group_is_ever_empty_and_the_others_keep_their_cut_points():
    rng = np.random.default_rng(3)
    merged = 0
    for _ in range(3000):
        n = int(rng.integers(2, 40))
        cells = np.minimum(rng.integers(0, 30, n), rng.integers(1, 30)).tolist()
        train = rng.random(n) < 0.8
        if len({c for c, t in zip(cells, train, strict=True) if t}) < 2:
            continue
        before, _, old = _encode_numeric(cells, train, MAIN)
        after, labels, new = _encode_numeric(cells, train, OWN)
        assert len(labels) == len(new) + 1 >= 2
        assert np.bincount(after[train], minlength=len(labels)).min() > 0
        if np.bincount(before[train], minlength=len(old) + 1).min() > 0:
            assert new == old
        else:
            merged += 1
    assert merged > 100


def test_the_evaluations_import_keeps_its_groups(tmp_path):
    src = folder(tmp_path, {"T": lines(hours=HOURS)})
    assert len(preprocess(load_database(src), MAIN).labels["T.hours"]) == 3


@pytest.mark.parametrize("empty", [0, 2])
def test_a_category_of_nine_values_keeps_five_and_says_what_goes_to_other(tmp_path, empty):
    often = {"ATL": 9, "BOS": 8, "LAX": 7, "MCO": 6, "ORD": 5, "SEA": 4, "SFO": 3, "JFK": 2, "DEN": 1}
    values = [v for v, k in often.items() for _ in range(k)] + [""] * empty
    c = check_data(folder(tmp_path, {"T": lines(dest=values)}))
    f = facts(c.report)["T", "dest"]
    assert (f["treat"], f["reason"], f["different"], f["empty"]) == ("category", "values", 9, empty)
    assert [s["state"] for s in f["states"] if s["is"] == "value"] == ["ATL", "BOS", "LAX", "MCO", "ORD"]
    assert f["other"] == {"different": 4, "rows": 10, "values": ["SEA", "SFO", "JFK", "DEN"]}
    assert [(s["is"], s["rows"]) for s in f["states"][5:]] == [("other", 10), ("missing", 2)][: 2 if empty else 1]
    said = owndata.column_text(f)
    assert 'Keeps ATL, BOS, LAX, MCO and ORD. The 4 other values, in 10 rows, become "other".' in said


def test_a_value_called_other_or_missing_is_told_apart_from_the_learners_own_state(tmp_path):
    values = ["other"] * 9 + ["missing"] * 8 + [*"aaabbbccc", "d", "e", ""]
    f = facts(check_data(folder(tmp_path, {"T": lines(x=values)})).report)["T", "x"]
    assert [(s["state"], s["is"], s["rows"]) for s in f["states"]] == [
        ("a", "value", 3),
        ("b", "value", 3),
        ("c", "value", 3),
        ("missing", "value", 8),
        ("other", "value", 9),
        ("other", "other", 2),
        ("missing", "missing", 1),
    ]


def test_every_value_in_other_is_counted_and_the_most_frequent_are_named(tmp_path):
    values = [f"v{i:03d}" for i in range(150)] + [f"v{i:03d}" for i in range(20)]
    other = facts(check_data(folder(tmp_path, {"T": lines(x=values)})).report)["T", "x"]["other"]
    assert (other["different"], other["rows"], len(other["values"])) == (145, 160, owndata.MERGED_LISTED)
    assert other["values"][:2] == ["v005", "v006"]


def test_the_mapping_of_an_exported_model_names_what_went_to_other(tmp_path):
    """#3013: the learner's own "other" gets the values, not the one that the tables have."""
    values = ["other"] * 9 + ["missing"] * 8 + [*"aaabbbccc", "d", "d", "e", ""]
    src = folder(tmp_path, {"T": lines(x=values, y=["yes", "no"] * 15)})
    data = check_to_folder(src, tmp_path / "run").loaded and tmp_path / "run" / "data"
    labels = json.loads((data / "labels.json").read_text())
    mapping = tmp_path / "mapping.json"  # as the Java side writes it
    states = {t: {"written": t, "states": [{"written": "w", "value": v} for v in vs]} for t, vs in labels.items()}
    mapping.write_text(json.dumps({"schema": "s", "attributes": states}))
    mtheory.name_merged(data, mapping)
    got = json.loads(mapping.read_text(encoding="utf-8"))
    merged = [[s.pop("merged", None) for s in got["attributes"][t]["states"]] for t in ("T.x", "T.y")]
    assert merged == [[None] * 5 + [{"different": 2, "rows": 3, "values": ["d", "e"]}, None], [None, None]]
    assert got == {"schema": "s", "attributes": states}

    (src / "T.csv").write_text("\n".join(lines(x=["a", "b"] * 4)) + "\n")
    check_to_folder(src, tmp_path / "run")
    assert not (data / owndata.MERGED_FILE).exists()  # an earlier check's is gone
    before = mapping.read_bytes()
    mtheory.name_merged(data, mapping)
    assert mapping.read_bytes() == before


def test_an_import_into_the_folder_of_a_check_forgets_its_merged_values_and_keys(tmp_path):
    """#3013, #3239: else the mapping would name values of the earlier tables, and a row would be found by an earlier key."""
    src = folder(tmp_path, {"T": lines(x=[*"aaabbbcccdddeeefg", "h"])})
    check_to_folder(src, tmp_path / "run")
    data = tmp_path / "run" / "data"
    assert (data / owndata.MERGED_FILE).exists() and (data / owndata.KEYS_FILE).exists()
    (src / "T.csv").write_text("\n".join(lines(x=["a", "b"] * 4)) + "\n")
    import_database(src, data)
    import_database(src, tmp_path / "new")
    assert not (data / owndata.MERGED_FILE).exists() and not (data / owndata.KEYS_FILE).exists()
    assert all((data / f.name).read_bytes() == f.read_bytes() for f in (tmp_path / "new").iterdir())


@pytest.mark.parametrize(("different", "treat", "reason"), [(6, "category", "few-numbers"), (7, "number", "numbers")])
def test_six_different_whole_numbers_are_a_category_and_seven_a_number(tmp_path, different, treat, reason):
    f = facts(check_data(folder(tmp_path, {"T": lines(stops=[i % different for i in range(42)])})).report)["T", "stops"]
    assert (f["treat"], f["reason"], f["learn"]) == (treat, reason, True)
    assert len(f["states"]) == (6 if treat == "category" else 3)


def test_what_starts_unticked_has_its_reason(tmp_path):
    n = 12
    columns = {
        "code": [f"c{i}" for i in range(n)],
        "note": [f"a long remark that somebody wrote about this, {i % 7}" for i in range(n)],
        "same": ["x"] * n,
        "blank": [""] * n,
        "day": [f"2024-01-{1 + i % 7:02d}" for i in range(n)],
        "gone": ["u", "v", ""] * 4,
        "y": ["a", "b"] * 6,
    }
    src = folder(tmp_path, {"T": [line.replace("this,", "this") for line in lines(**columns)]})
    c = check_data(src, [pick("empty-value", "T", ["gone"], "leave-column-out")])
    assert {k[1]: (f["treat"], f["reason"]) for k, f in facts(c.report).items() if not f["learn"]} == {
        "id": ("leave-out", "key"),
        "code": ("leave-out", "identifier"),
        "note": ("leave-out", "free-text"),
        "same": ("leave-out", "one-value"),
        "blank": ("leave-out", "all-empty"),
        "day": ("date", "date"),
        "gone": ("leave-out", "chosen"),
    }
    assert all("states" not in f for f in c.report["columns"] if not f["learn"])
    text = owndata.render_check(c.report)
    assert "| T | code | leave out | no | Looks like an identifier: every row has a different value. |" in text


def test_the_columns_are_judged_on_the_rows_that_are_kept(tmp_path):
    """``v`` is only in the row that goes, so among the kept rows ``x`` has one value."""
    a = ["id,p,x,y", "1,1,u,a", "2,2,u,b", "3,1,u,a", "4,9,v,b"]
    src = folder(tmp_path, {"P": ["id,z", "1,a", "2,b", "3,a"], "A": a}, [("A", "p", "P")])
    f = facts(check_data(src).report)["A", "x"]
    assert (f["reason"], f["rows"], f["learn"]) == ("one-value", 3, False)


def test_the_starting_order_is_referenced_tables_first_and_then_the_file(tmp_path):
    ab = {"b": "xy" * 4, "a": "xxyy" * 2}
    child = ["id,z,m,c"] + [f"{i},{i},{i},{'pq'[i % 2]}" for i in range(8)]
    tables = {"Child": child, "Zoo": lines(**ab), "Mid": lines(**ab)}
    src = folder(tmp_path, tables, [("Child", "z", "Zoo"), ("Child", "m", "Mid")])
    c = check_data(src)
    assert c.loaded.order == ["Zoo.b", "Zoo.a", "Mid.b", "Mid.a", "Child.c"]
    assert [f"{f['table']}.{f['column']}" for f in c.report["columns"] if f["learn"]] == c.loaded.order
    # The evaluation's rule stays: by name
    import_database(src, tmp_path / "eval")
    assert read_dataset(tmp_path / "eval")[1] == ["Mid.b", "Mid.a", "Zoo.b", "Zoo.a", "Child.c"]


def test_the_users_own_order_is_the_order_of_the_columns(tmp_path):
    order = ["T.z", "T.x"]
    src = folder(tmp_path, {"T": lines(x="ab" * 4, same="s" * 8, z="aabb" * 2)}, order=order)
    shown = [f["column"] for f in check_data(src).report["columns"]]
    assert shown == ["id", "z", "same", "x"]


@pytest.mark.parametrize("name", ["uw-cse-like", "financial-like", "hepatitis-like", "mutagenesis-like"])
def test_the_facts_are_what_the_learner_reads(name, tmp_path):
    """The states, their number and their rows, against the files that ``learn`` reads."""
    no_key = [p for p in check_data(FIXTURES / name).report["problems"] if p["problem"] == "no-key"]
    choices = tmp_path / "choices.json"
    settled = [pick("no-key", p["table"], p["columns"], "leave-table-out") for p in no_key]
    choices.write_text(json.dumps({"v": 1, "choices": settled}))
    check_to_folder(FIXTURES / name, tmp_path / "run", choices)
    data = tmp_path / "run" / "data"
    schema, order, _, values = read_dataset(data)
    labels = json.loads((data / "labels.json").read_text())
    learned = [c for c in json.loads((tmp_path / "run" / "check.json").read_text())["columns"] if c["learn"]]
    assert [f"{c['table']}.{c['column']}" for c in learned] == list(order) and learned
    sizes = {a.name: a.r for a in schema.attrs}
    for c in learned:
        t = f"{c['table']}.{c['column']}"
        assert [s["state"] for s in c["states"]] == labels[t] and len(labels[t]) == sizes[t]
        assert [s["rows"] for s in c["states"]] == [int((values[t] == i).sum()) for i in range(sizes[t])]


def test_with_hidden_rows_the_groups_and_the_kept_values_come_from_the_learning_rows(tmp_path):
    n = 40
    names = ["abcde"[i % 5] for i in range(20)] + ["fghij"[i % 5] for i in range(20)]
    db = owndata.read_source(folder(tmp_path, {"T": lines(size=range(n), name=names)})).db
    ld = preprocess(db, MAIN, {"T": np.arange(n) < 20})
    size, name = (f for f in owndata.column_facts(ld, db) if f["learn"])
    assert size["cuts"][-1] < 20 and size["states"][-1]["rows"] > 20
    assert [s["state"] for s in name["states"]] == [*"abcde", "other"] and name["other"]["rows"] == 20


def test_there_are_no_column_facts_before_everything_is_settled(tmp_path):
    src = folder(tmp_path, {"T": ["id,x", "1,a", "1,b"]})
    assert check_data(src).report["columns"] == []


def test_a_link_to_a_table_that_is_left_out_is_still_called_a_link(tmp_path):
    a = ["id,p,x"] + [f"{i},{i % 2},{'uv'[i % 2]}" for i in range(4)]
    src = folder(tmp_path, {"P": ["id,z", "1,a", "1,b"], "A": a}, [("A", "p", "P")])
    f = facts(check_data(src, [pick("no-key", "P", [], "leave-table-out")]).report)
    assert {k: v["reason"] for k, v in f.items()} == {("A", "id"): "key", ("A", "p"): "link", ("A", "x"): "values"}


def test_a_large_cut_point_is_written_in_full_and_an_endless_one_is_still_json(tmp_path):
    src = folder(tmp_path, {"T": lines(pay=[i * 500_000 for i in range(1, 11)], far=[*range(1, 6), *["inf"] * 5])})
    r = check_data(src).report
    assert facts(r)["T", "pay"]["treat"] == "number"
    assert "up to 2,000,000" in owndata.column_text(facts(r)["T", "pay"])
    json.dumps(r, allow_nan=False)


# --- files that can't be read


def test_every_file_that_cannot_be_read_is_listed_with_its_line_and_reason(tmp_path):
    good = ["id,x", "1,u", "2,v"]
    src = folder(tmp_path, dict.fromkeys(["Good", "Cells", "Latin", "Quote", "Empty", "Gone", "Semi", "Twice"], good))
    (src / "Cells.csv").write_text('id,x\n1,"two\nlines"\n2,v,extra\n')
    (src / "Latin.csv").write_bytes(b"\xef\xbb\xbfid,x\n1,u\n2,caf\xe9\n")
    (src / "Quote.csv").write_text('id,x\n1,u\n2,"never closed\n3,v\n')
    (src / "Empty.csv").write_text("")
    (src / "Gone.csv").unlink()
    (src / "Semi.csv").write_text("id;x\n1;u\n")
    (src / "Twice.csv").write_text("id,x,x\n1,u,u\n")
    done = check_to_folder(src, tmp_path / "run")
    lines = {f["file"]: f["line"] for f in done.report["files_not_read"]}
    assert lines == {
        "Cells.csv": 4,
        "Latin.csv": 3,
        "Quote.csv": 3,
        "Empty.csv": None,
        "Gone.csv": None,
        "Semi.csv": 1,
        "Twice.csv": 1,
    }
    assert all(f["reason"] for f in done.report["files_not_read"])
    assert not done.report["ready"] and not (tmp_path / "run" / "data").exists()


def test_a_broken_database_json_names_its_line_and_everything_wrong_in_it(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"]}, [("A", "nope", "B")], keys={"A": ["key"]})
    reasons = [f["reason"] for f in check_data(src).report["files_not_read"]]
    assert reasons == [
        "table A has no column 'key'",
        "table A has no column 'nope'",
        "the link A to B names no table 'B'",
    ]
    (src / "database.json").write_text('{"tables": {\n "A": {,}\n}}')
    (bad,) = check_data(src).report["files_not_read"]
    assert (bad["file"], bad["line"]) == ("database.json", 2)


def test_a_mark_at_the_start_blank_lines_and_a_csv_that_is_not_listed(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "", "2,v"]})
    (src / "A.csv").write_bytes(b"\xef\xbb\xbf" + (src / "A.csv").read_bytes())
    (src / "Other.csv").write_text("id\n1\n")
    r = check_data(src).report
    assert r["ready"] and by_table(r) == {"A": (2, 0)} and r["files_not_listed"] == ["Other.csv"]


def test_a_folder_without_database_json_asks_for_every_key(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"], "B": ["n,y", "1,u", "1,v"]})
    (src / "database.json").unlink()
    r = check_data(src).report
    assert r["keys_from"] == "none" and not r["ready"]
    assert {p["table"]: p["unique_columns"] for p in r["problems"]} == {"A": ["id", "x"], "B": ["y"]}
    (tmp_path / "none").mkdir()
    (none,) = check_data(tmp_path / "none").report["files_not_read"]
    assert none["reason"] == "there are no CSV files in this folder"


def test_a_declared_number_that_is_text_is_named(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,3", "2,high"]})
    (src / "database.json").write_text('{"tables": {"A": {"primary_key": ["id"], "columns": {"x": "numeric"}}}}')
    (bad,) = check_data(src).report["files_not_read"]
    assert bad["reason"] == "table A: column 'x' is declared numeric, and 'high' isn't a number"


# --- SQLite


def test_sqlite_has_the_same_rules_whatever_the_case_of_a_name(tmp_path):
    db = tmp_path / "mine.sqlite"
    con = sqlite3.connect(db)
    con.execute("CREATE TABLE Region (Id INTEGER PRIMARY KEY, x TEXT)")
    con.execute("CREATE TABLE City (id INTEGER PRIMARY KEY, region INTEGER REFERENCES REGION(ID), y TEXT)")
    con.executemany("INSERT INTO Region VALUES (?, ?)", [(1, "u"), (2, "v")])
    con.executemany("INSERT INTO City VALUES (?, ?, ?)", [(1, 1, "u"), (2, None, "v"), (3, 9, "u"), (4, 2, None)])
    con.commit()
    con.close()
    before = db.read_bytes()
    r = check_data(db).report
    assert r["keys_from"] == "sqlite" and by_table(r) == {"Region": (2, 0), "City": (2, 2)}
    assert counts(r) == {
        ("empty-key", "City", "region"): 1,
        ("unmatched-key", "City", "region"): 1,
        ("empty-value", "City", "y"): 1,
    }
    assert db.read_bytes() == before


def test_a_file_that_is_not_a_database_and_a_name_that_leaves_the_folder_are_listed(tmp_path):
    fake = tmp_path / "fake.sqlite"
    fake.write_text("this is not a database, only text that is long enough to look at")
    (bad,) = check_data(fake).report["files_not_read"]
    assert bad["file"] == "fake.sqlite" and "SQLite" in bad["reason"]
    con = sqlite3.connect(tmp_path / "odd.sqlite")
    con.execute('CREATE TABLE "../out" (id INTEGER PRIMARY KEY, x TEXT)')
    con.close()
    done = check_to_folder(tmp_path / "odd.sqlite", tmp_path / "run")
    assert not done.report["ready"] and not (tmp_path / "out.csv").exists()


# --- choices and the run folder


@pytest.mark.parametrize(
    ("choice", "says"),
    [
        (pick("empty-key", "B", ["a"], "learn-missing", "A"), "empty-key offers leave-rows-out, drop-link"),
        (pick("typo", "B", ["a"], "drop-link"), "needs 'table' and a 'problem'"),
        (pick("no-key", "B", [], "choose-key"), "needs 'key'"),
    ],
)
def test_a_choice_that_does_not_exist_is_an_error(choice, says):
    with pytest.raises(DataCheckError, match=says):
        owndata.check_choices([choice])


def test_two_choices_for_one_problem_are_an_error_and_a_stale_one_is_listed(tmp_path, capsys):
    one = pick("empty-key", "B", ["a"], "drop-link", "A")
    with pytest.raises(DataCheckError, match="already has a choice"):
        owndata.check_choices([one, one])
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"]})
    (tmp_path / "c.json").write_text(json.dumps({"v": 1, "choices": [one]}))
    assert main(["check-data", str(src), str(tmp_path / "run"), "--choices", str(tmp_path / "c.json")]) == 0
    assert "WARN no such problem in these tables: empty-key in B" in capsys.readouterr().err


def test_the_run_folder_is_never_the_users_and_is_replaced_whole(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"], "B": ["n,y", "1,u", "1,v"]}, keys={"B": []})
    for run in (src, src / "run"):
        with pytest.raises(NotOurFolder, match="outside your data"):
            check_to_folder(src, run)
    (tmp_path / "other").mkdir()
    (tmp_path / "other" / "thesis.txt").write_text("mine")
    assert main(["check-data", str(src), str(tmp_path / "other")]) == 3
    assert [f.name for f in (tmp_path / "other").iterdir()] == ["thesis.txt"]

    run, choices = tmp_path / "run", tmp_path / "c.json"
    choices.write_text(json.dumps({"v": 1, "choices": [pick("no-key", "B", [], "choose-key", key=["y"])]}))
    assert main(["check-data", str(src), str(run), "--choices", str(choices)]) == 0
    assert (run / "data" / "B.csv").exists()
    assert main(["check-data", str(src), str(run)]) == 2  # without the choice there is nothing to learn from
    assert not list((run / "data").iterdir())


def test_tables_inside_the_run_folder_are_refused_and_kept(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"]})
    run = tmp_path / "run"
    check_to_folder(src, run)
    before = {f: f.read_bytes() for f in run.rglob("*") if f.is_file()}
    assert main(["check-data", str(run / "data"), str(run)]) == 3
    assert {f: f.read_bytes() for f in run.rglob("*") if f.is_file()} == before


def test_no_file_of_the_run_names_the_users_folders(spoiled, tmp_path):
    check_to_folder(spoiled, tmp_path / "run")
    for f in (tmp_path / "run").rglob("*"):
        assert f.is_dir() or str(tmp_path) not in f.read_text(encoding="utf-8")


@pytest.mark.parametrize(
    ("cut", "values", "whole", "edge"),
    [
        (12, [3, 12, 40], True, 13),
        (12, [3, 12, 13], True, 13),
        (12.5, [12, 13], True, 13),
        (0, [-3, 0, 4], True, 1),
        (-5, [-7, -5, 2], True, -4),
        (1234567, [1234567, 1300000], True, 1234570),
        (1234567, [1234567, 1234569], True, 1234568),
        (86.84198, [86.84198, 90.1], False, 86.842),
        (86.84198, [86.84198, 86.842], False, 86.84199),
        (-86.84198, [-86.84198, 3.5], False, -86.8419),
        (1.5, [1.5, 2.5], False, 1.50001),
        (72.5, [72.5, 80.0], False, 72.5001),
        (0, [-1.5, 0, 2.5], False, 0.00001),
        (3e-7, [3e-7, 1.5], False, 3.00001e-7),
    ],
)
def test_the_edge_of_a_group_is_a_round_number_that_moves_no_row(cut, values, whole, edge):
    """A cut can be a value of the user's tables, so the model has a rounded one (#3398)."""
    found = owndata.group_edges([cut], values, whole)[0]
    assert found == pytest.approx(edge, rel=1e-15) and float(f"{found:.15g}") == found
    assert all((x > cut) == (x >= found) for x in values)
    assert found not in values or whole


def test_every_row_stays_in_its_group_with_the_edges():
    rng = np.random.default_rng(3398)
    for k in range(400):
        whole = k % 2 == 0
        scale = 10.0 ** rng.integers(-6, 9)
        values = rng.normal(0, scale, 30)
        values = np.rint(values) if whole else np.round(values, int(rng.integers(0, 12)))
        for cut in (float(np.quantile(values, 1 / 3)), float(rng.choice(values))):
            edge = owndata.group_edges([cut], [float(x) for x in values], whole)[0]
            assert ((values > cut) == (values >= edge)).all(), (cut, edge)
            assert not whole or edge.is_integer()


@pytest.mark.parametrize(
    ("values", "cuts", "whole", "edges"),
    [
        ([12, 13, 14], [12, 13], True, [13, 14]),
        ([72.5, 72.50001, 72.50002], [72.5, 72.50001], False, [72.500001, 72.500011]),
    ],
)
def test_two_cuts_close_together_keep_their_order(values, cuts, whole, edges):
    found = owndata.group_edges(cuts, values, whole)
    assert found == edges and cuts[0] < found[0] <= cuts[1] < found[1]


def test_a_cut_without_a_number_has_no_edge():
    assert owndata.group_edges([1.5, float("inf")], [1.0, 2.0], False) == [1.50001, None]


@pytest.mark.parametrize(
    ("cut", "values", "whole", "limit"),
    [
        (86.84198, [86.84198, 90.0], False, 86.842),
        (86.84132, [86.84132, 90.0], False, 86.8414),  # up, also where the nearest one is below
        (-86.84198, [-86.84198, 3.0], False, -86.8419),
        (72.5, [72.5, 80.0], False, 72.5),  # short already
        (0.0, [0.0, 4.0], False, 0.0),
        (5.0, [5.0, 6.0], True, 5.0),
        (5980757.0, [5980757.0, 6000000.0], True, 5980760.0),
        (5980757.0, [5980757.0, 5980758.0], True, 5980757.0),  # nothing lies between the two
        (86.84198, [86.84198, 86.842], False, 86.84199),  # a value is on the six digits, and seven are the cut itself
        (86.84132, [86.84132, 86.84139], False, 86.84133),
        (86.84132, [86.84132, 86.84133], False, 86.841321),
        (5980757.0, [5980757.0, 5980759.0], True, 5980758.0),
        (86.841981, [86.841981, 86.842], False, 86.84199),
        (0.1234567, [0.1234567], False, 0.123457),
        (float("inf"), [1.0], False, None),
    ],
)
def test_a_limit_that_is_shared_is_rounded_and_moves_no_row(cut, values, whole, limit):
    """``report.json`` may be given to others. A group includes its limit there, so a short one stays as it is (#4392)."""
    found = owndata.shared_limits([cut], values, whole)[0]
    assert found == limit
    assert found is None or all((x > cut) == (x > found) for x in values)


def test_every_row_stays_in_its_group_with_the_limits_that_are_shared():
    """Also when the value after the limit is so close to it that six digits can't tell them apart."""
    rng = np.random.default_rng(4392)
    for k in range(400):
        whole = k % 2 == 0
        values = rng.normal(0, 10.0 ** rng.integers(-6, 9), 30)
        values = np.rint(values) if whole else np.round(values, int(rng.integers(0, 12)))
        row = float(rng.choice(values))
        near = row + 2 if whole else row + abs(row) * 3e-7
        for cut, column in ((float(np.quantile(values, 1 / 3)), values), (row, values), (row, np.append(values, near))):
            limit = owndata.shared_limits([cut], column.tolist(), whole)[0]
            assert limit >= cut and ((column > cut) == (column > limit)).all(), (cut, limit)
            if limit in column:  # a row's number: it is short, or the next whole number is a row's too
                assert float(f"{limit:.6g}") == limit or (whole and limit + 1 in column), (cut, limit)


def test_check_data_names_the_groups_by_the_limits_that_are_shared():
    column = {"learn": True, "treat": "number", "reason": "numbers", "empty": 0, "different": 9, "cuts": [86.84132]}
    column |= {"limits": [86.8414], "states": [{"state": "a", "is": "group"}, {"state": "b", "is": "group"}]}
    assert "2 groups: up to 86.8414, over 86.8414." in owndata.column_text(column)
    del column["limits"]  # a check of an older version
    assert "up to 86.84132, over 86.84132." in owndata.column_text(column)
