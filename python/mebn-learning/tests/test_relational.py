"""The relational loaders and the plan's preprocessing, on synthetic fixtures (no downloads)."""

import json
import sqlite3
import sys
from pathlib import Path

import numpy as np
import pytest

from mebn_learning.cli import main
from mebn_learning.dataio import read_dataset
from mebn_learning.datasets import DATASETS
from mebn_learning.learn import references_left_out
from mebn_learning.relational import (
    MAIN,
    SENSITIVITY,
    ForeignKey,
    RawDatabase,
    RawTable,
    load_csv_database,
    load_database,
    load_sqlite,
    preprocess,
)

FIXTURES = Path(__file__).with_name("fixtures")

# Rows per table of each fixture: the row-count test of each database (issue #1715).
ROW_COUNTS = {
    "uw-cse-like": {"person": 40, "course": 12, "advisedBy": 25, "taughtBy": 15},
    "mutagenesis-like": {"molecule": 20, "atom": 120, "bond": 130},
    "hepatitis-like": {"dispat": 30, "Bio": 25, "indis": 40, "inf": 20, "rel11": 25, "rel12": 40, "rel13": 20},
    "financial-like": {
        "district": 15,
        "account": 30,
        "client": 36,
        "disp": 40,
        "card": 12,
        "loan": 20,
        "order": 40,
        "trans": 120,
    },
}


def load(name, rules=MAIN):
    return preprocess(load_csv_database(FIXTURES / name), rules)


@pytest.mark.parametrize("name", sorted(ROW_COUNTS))
def test_row_counts_survive_loading_and_writing(name, tmp_path):
    ld = load(name)
    assert ld.row_counts == ROW_COUNTS[name]
    assert ld.skeleton.n == ROW_COUNTS[name]
    assert main(["import", str(FIXTURES / name), str(tmp_path / "out")]) == 0
    _, _, skel, values = read_dataset(tmp_path / "out")
    assert skel.n == ROW_COUNTS[name]
    assert all(len(v) == ROW_COUNTS[name][t.split(".")[0]] for t, v in values.items())


def test_every_fixture_has_a_data_set_entry_in_the_registry():
    assert {"uw-cse", "mutagenesis", "hepatitis", "financial"} == set(DATASETS)
    assert [n.split("-")[0] for n in ROW_COUNTS] == ["uw", "mutagenesis", "hepatitis", "financial"]


@pytest.mark.parametrize("name", sorted(ROW_COUNTS))
def test_imported_folder_learns(name, tmp_path):
    assert main(["import", str(FIXTURES / name), str(tmp_path / "d")]) == 0
    assert main(["learn", str(tmp_path / "d")]) == 0
    assert "| arc | probability | source |" in (tmp_path / "d" / "learned" / "report.md").read_text()


def action(ld, table, column):
    hits = [n for n in ld.notes if n["table"] == table and n["column"] == column]
    assert len(hits) == 1, (table, column, hits)
    return hits[0]["action"], hits[0]["reason"]


def test_drop_rules_keys_constants_identifiers_text_and_dates():
    uw = load("uw-cse-like")
    assert action(uw, "person", "note")[0] == "dropped" and "one value" in action(uw, "person", "note")[1]
    assert "different value" in action(uw, "person", "name")[1]  # an identifier
    assert action(uw, "person", "p_id")[0] == "dropped"  # a primary key
    assert action(uw, "advisedBy", "p_id")[0] == "dropped"  # a foreign key
    assert "free text" in action(load("mutagenesis-like"), "molecule", "comment")[1]
    fin = load("financial-like")
    assert "dates" in action(fin, "account", "date")[1] and "account" in fin.dates and "date" in fin.dates["account"]
    assert "declared" in action(fin, "client", "birth_number")[1]  # digits only: declared an identifier
    assert not any(a.startswith(("client.birth", "account.date")) for a in fin.values)


def test_missing_values_are_a_state_of_their_own():
    uw = load("uw-cse-like")
    assert uw.labels["person.yearsInProgram"][-1] == "missing"  # a blank cell
    hep = load("hepatitis-like")
    assert hep.labels["Bio.fibros"][-1] == "missing"  # a "?" cell
    assert hep.labels["indis.got"][-1] == "missing"  # a blank numeric cell
    miss = len(hep.labels["indis.got"]) - 1
    assert (hep.values["indis.got"] == miss).any()
    assert "missing" not in uw.labels["person.professor"]  # no missing cells: no extra state


def test_main_rules_bin_numbers_in_three_and_keep_five_values_and_other():
    fin = load("financial-like")
    assert fin.schema.attr("district.A4").r == 3  # three bins at the terciles
    assert fin.schema.attr("order.bank_to").r == 6  # 10 values: the 5 most frequent and "other"
    assert fin.labels["order.bank_to"][-1] == "other"
    counts = np.bincount(fin.values["district.A4"], minlength=3)
    assert counts.min() >= 3  # terciles of 15 rows are about 5 each


def test_sensitivity_rules_use_two_bins_and_three_values():
    fin = load("financial-like", SENSITIVITY)
    assert fin.schema.attr("district.A4").r == 2
    assert fin.schema.attr("order.bank_to").r == 4  # the 3 most frequent and "other"
    assert fin.rules.name == "sensitivity"


def test_few_valued_numbers_are_categorical_and_coded_categories_can_be_declared():
    hep = load("hepatitis-like")
    assert hep.schema.attr("dispat.age").r == 3 and "binned" in action(hep, "dispat", "age")[0]
    assert hep.labels["Bio.activity"] == ["0", "1", "2", "3"]  # four numeric values: one state each
    mut = load("mutagenesis-like")
    assert mut.schema.attr("atom.type").r == 6  # declared categorical: 40 codes, 5 kept and "other"
    assert mut.labels["atom.type"][-1] == "other"


def test_cut_points_use_only_the_training_rows():
    raw = RawDatabase("t", {"t": RawTable("t", ["x"], {"x": [str(v) for v in range(1, 31)]})}, [])
    everything = preprocess(raw)
    first_half = np.arange(30) < 15
    train = preprocess(raw, MAIN, {"t": first_half})
    assert everything.notes[0]["reason"] != train.notes[0]["reason"]
    assert "[5.666667, 10.333333]" in train.notes[0]["reason"]
    # rows beyond the training range all land in the top bin
    assert set(train.values["t.x"][20:]) == {2}


def test_relations_follow_foreign_keys_and_point_at_the_right_rows():
    uw = load("uw-cse-like")
    names = {f.name: (f.src, f.dst) for f in uw.schema.fks}
    assert names["advisedBy.p_id"] == ("advisedBy", "person") and names["taughtBy.course_id"] == ("taughtBy", "course")
    raw = load_csv_database(FIXTURES / "uw-cse-like")
    ids = raw.tables["person"].data["p_id"]
    assert [ids[j] for j in uw.skeleton.fk["taughtBy.p_id"]] == raw.tables["taughtBy"].data["p_id"]


def test_link_table_without_attributes_is_kept_and_noted():
    uw = load("uw-cse-like")
    assert action(uw, "advisedBy", "")[0] == "kept as entity type"
    assert sum(a.etype == "advisedBy" for a in uw.schema.attrs) == 0 and uw.row_counts["advisedBy"] == 25


def test_template_order_puts_referenced_tables_first_and_can_be_overridden(tmp_path):
    fin = load("financial-like")
    types = fin.schema.types
    assert types.index("district") < types.index("account") < types.index("disp") < types.index("card")
    first_tables = [a.split(".")[0] for a in fin.order]
    assert first_tables == sorted(first_tables, key=types.index)
    spec = json.loads((FIXTURES / "uw-cse-like" / "database.json").read_text())
    spec["order"] = ["course.courseLevel", "person.professor"]
    folder = tmp_path / "uw"
    folder.mkdir()
    for f in (FIXTURES / "uw-cse-like").glob("*.csv"):
        (folder / f.name).write_bytes(f.read_bytes())
    (folder / "database.json").write_text(json.dumps(spec))
    with pytest.raises(ValueError, match="'order' must list exactly"):
        preprocess(load_csv_database(folder))
    spec["order"] = list(reversed(load("uw-cse-like").order))
    (folder / "database.json").write_text(json.dumps(spec))
    assert preprocess(load_csv_database(folder)).order == spec["order"]


def tiny(rows_child, **kw):
    """Two tables: parent(id, a) and child(pid, b)."""
    parent = RawTable("parent", ["id", "a"], {"id": ["1", "2", "3"], "a": ["x", "y", "x"]}, ["id"])
    child = RawTable("child", ["pid", "b"], {"pid": rows_child, "b": ["u", "v", "u", "v"][: len(rows_child)]})
    return RawDatabase("tiny", {"parent": parent, "child": child}, [ForeignKey("child", ("pid",), "parent")], **kw)


def test_a_foreign_key_with_missing_values_is_skipped_with_a_note():
    ld = preprocess(tiny(["1", "", "3", "2"]))
    assert ld.schema.fks == []
    assert any(n["action"] == "relation skipped" and "1 rows have no target" in n["reason"] for n in ld.notes)


def test_a_dangling_foreign_key_is_an_error_naming_the_table_and_row():
    with pytest.raises(ValueError, match=r"table child: column 'pid' row 2 points at '9'"):
        preprocess(tiny(["1", "9", "3", "2"]))


def test_a_repeated_primary_key_is_an_error():
    db = tiny(["1", "2"])
    db.tables["parent"].data["id"][1] = "1"
    with pytest.raises(ValueError, match="repeats the value '1'"):
        preprocess(db)


def test_composite_keys_are_skipped_with_a_note():
    db = tiny(["1", "2"])
    db.foreign_keys = [ForeignKey("child", ("pid", "b"), "parent")]
    assert any("composite" in n["reason"] for n in preprocess(db).notes)


def test_loader_errors_name_the_file(tmp_path):
    with pytest.raises(ValueError, match=r"database.json: schema file is missing"):
        load_csv_database(tmp_path)
    folder = tmp_path / "x"
    folder.mkdir()
    (folder / "database.json").write_text(json.dumps({"tables": {"t": {}}}))
    with pytest.raises(ValueError, match=r"t.csv: table file is missing"):
        load_csv_database(folder)
    (folder / "t.csv").write_text("a,b\n1,2\n3\n")
    with pytest.raises(ValueError, match=r"t.csv: line 3 has 1 cells, the header has 2"):
        load_csv_database(folder)
    with pytest.raises(ValueError, match="expected a folder"):
        load_database(tmp_path / "nothing.txt")


def _fixture_to_sqlite(name: str, path: Path) -> None:
    """Build a SQLite file with the declared keys of a CSV fixture (untyped columns, values as text)."""
    raw = load_csv_database(FIXTURES / name)
    con = sqlite3.connect(path)
    for t, tab in raw.tables.items():
        cols = []
        for c in tab.columns:
            decl = f'"{c}"'
            cols.append(decl)
        extra = []
        if tab.primary_key:
            extra.append("PRIMARY KEY (" + ", ".join(f'"{c}"' for c in tab.primary_key) + ")")
        for f in raw.foreign_keys:
            if f.table == t:
                extra.append(f'FOREIGN KEY ("{f.columns[0]}") REFERENCES "{f.references}"')
        con.execute(f'CREATE TABLE "{t}" ({", ".join(cols + extra)})')
        rows = list(zip(*tab.data.values(), strict=True))
        con.executemany(f'INSERT INTO "{t}" VALUES ({", ".join("?" * len(tab.columns))})', rows)
    con.commit()
    con.close()


@pytest.mark.parametrize("name", ["uw-cse-like", "hepatitis-like"])
def test_sqlite_gives_the_same_data_as_csv(name, tmp_path):
    db = tmp_path / "x.sqlite"
    _fixture_to_sqlite(name, db)
    a, b = load(name), preprocess(load_sqlite(db))
    assert a.row_counts == b.row_counts == ROW_COUNTS[name]
    assert sorted(f.name for f in a.schema.fks) == sorted(f.name for f in b.schema.fks)
    assert a.labels == b.labels
    assert all(np.array_equal(a.values[k], b.values[k]) for k in a.values)
    assert all(np.array_equal(a.skeleton.fk[k], b.skeleton.fk[k]) for k in a.skeleton.fk)


def test_sqlite_file_goes_through_the_cli_and_is_read_only(tmp_path, capsys):
    db = tmp_path / "x.db"
    _fixture_to_sqlite("uw-cse-like", db)
    before = db.read_bytes()
    assert main(["import", str(db), str(tmp_path / "o"), "--rules", "sensitivity"]) == 0
    assert db.read_bytes() == before and "(rules: sensitivity)" in (tmp_path / "o" / "import-report.md").read_text()
    assert main(["import", str(tmp_path / "missing.db"), str(tmp_path / "o2")]) == 1
    assert "error" in capsys.readouterr().err


def test_datasets_command_prints_sources_and_downloads_nothing(capsys):
    assert main(["datasets"]) == 0
    out = capsys.readouterr().out
    assert "no licence found stated" in out and "Nothing was downloaded" in out and "financial" in out
    assert main(["datasets", "uw-cse"]) == 0
    assert main(["datasets", "bogus"]) == 1


def test_fixtures_match_their_generator(tmp_path):
    sys.path.insert(0, str(Path(__file__).parent))
    from make_fixtures import write_all

    write_all(tmp_path / "f")
    for f in sorted((tmp_path / "f").rglob("*")):
        if f.is_file():
            assert f.read_bytes() == (FIXTURES / f.relative_to(tmp_path / "f")).read_bytes(), f


def test_sqlite_keeps_user_tables_whose_names_start_with_sqlite(tmp_path):
    """Only SQLite's own ``sqlite_`` tables are skipped; ``SqliteOrders`` and ``sqlite1data`` are user tables."""
    db = tmp_path / "s.sqlite"
    con = sqlite3.connect(db)
    for name in ("SqliteOrders", "sqlite1data"):
        con.execute(f'CREATE TABLE "{name}" (id INTEGER PRIMARY KEY, v TEXT)')
        con.execute(f"INSERT INTO \"{name}\" VALUES (1, 'a')")
    con.execute("CREATE TABLE t (id INTEGER PRIMARY KEY, o INTEGER REFERENCES SqliteOrders(id))")
    con.execute("CREATE TABLE u (id INTEGER PRIMARY KEY AUTOINCREMENT)")  # makes SQLite's own sqlite_sequence
    con.execute("INSERT INTO u DEFAULT VALUES")
    con.commit()
    con.close()
    raw = load_sqlite(db)
    assert set(raw.tables) == {"SqliteOrders", "sqlite1data", "t", "u"}  # sqlite_sequence is skipped


def test_sqlite_table_name_with_a_double_quote_and_a_path_with_special_characters(tmp_path):
    """A quote in a table name is doubled; a path with ?, # and % opens through the read-only URI."""
    odd = tmp_path / "dir with #, ? and %25"
    odd.mkdir()
    db = odd / "a#b?c.sqlite"
    con = sqlite3.connect(db)
    con.execute('CREATE TABLE "we""ird" (id INTEGER PRIMARY KEY, kind TEXT)')
    con.executemany('INSERT INTO "we""ird" VALUES (?, ?)', [(1, "a"), (2, "b")])
    con.execute('CREATE TABLE "child" (id INTEGER PRIMARY KEY, parent INTEGER REFERENCES "we""ird"(id))')
    con.execute('INSERT INTO "child" VALUES (1, 2)')
    con.commit()
    con.close()
    before = db.read_bytes()
    raw = load_sqlite(db)
    assert set(raw.tables) == {'we"ird', "child"}
    assert raw.tables['we"ird'].data["kind"] == ["a", "b"]
    assert [(f.table, f.references) for f in raw.foreign_keys] == [("child", 'we"ird')]
    assert db.read_bytes() == before  # opened read-only


def test_table_order_is_referenced_first_with_ties_by_name_whatever_the_file_order(tmp_path):
    """Two schema files that list the same tables in different orders give the same template order."""
    import shutil

    orders = []
    for k, reverse in enumerate((False, True)):
        folder = tmp_path / f"f{k}"
        shutil.copytree(FIXTURES / "uw-cse-like", folder)
        spec = json.loads((folder / "database.json").read_text())
        spec["tables"] = dict(reversed(list(spec["tables"].items()))) if reverse else spec["tables"]
        (folder / "database.json").write_text(json.dumps(spec))
        loaded = preprocess(load_csv_database(folder))
        orders.append(loaded.order)
        tables = [a.split(".")[0] for a in loaded.order]
        first = {t: tables.index(t) for t in dict.fromkeys(tables)}
        for f in load_csv_database(folder).foreign_keys:
            if f.references != f.table and f.table in first and f.references in first:
                assert first[f.references] < first[f.table]
        # worked by hand: course and person have no references and course comes first by name; then person (both link tables
        # wait for it); then advisedBy (references person), then taughtBy (references course and person)
        from mebn_learning.relational import _table_order

        assert _table_order(load_csv_database(folder)) == ["course", "person", "advisedBy", "taughtBy"]
        assert list(first) == ["course", "person"]  # the two link tables have no attributes, so no template
    assert orders[0] == orders[1]


def _database(tables: list[str], references: list[tuple[str, str]]) -> RawDatabase:
    """Tables with one column each, listed in the given file order, and the declared foreign keys."""
    raw = {t: RawTable(t, ["x"], {"x": [1]}, primary_key=[]) for t in tables}
    return RawDatabase("t", raw, [ForeignKey(a, ("x",), b) for a, b in references])


def _order(tables, references=()):
    from mebn_learning.relational import _table_order

    return _table_order(_database(list(tables), list(references)))


def test_the_next_table_is_the_first_by_name_among_those_whose_references_are_placed():
    """Issue #1795: written out by hand; a tie-break by any other key, or by file order, fails one of these."""
    # no references: the order is by name whatever the file order; a file-order tie-break gives ["b", "a", "c"] here
    assert _order(["b", "a", "c"]) == ["a", "b", "c"] == _order(["c", "b", "a"])
    # x waits for z; y does not: y, z are ready at the start, y is first by name, then z, then x
    assert _order(["x", "z", "y"], [("x", "z")]) == ["y", "z", "x"]
    # a greedy walk down the references (depth first) would give z, x, y; by-name readiness gives y first
    assert _order(["z", "y", "x"], [("x", "z")]) == ["y", "z", "x"]
    # a table with two references waits for both
    assert _order(["t", "a", "b", "c"], [("t", "c"), ("t", "a")]) == ["a", "b", "c", "t"]


def test_names_are_compared_by_code_point_case_sensitive_and_without_a_locale():
    assert _order(["dispat", "Bio"]) == [
        "Bio",
        "dispat",
    ]  # a case-insensitive or locale order gives Bio, dispat only by luck
    assert _order(["bio", "Dispat"]) == ["Dispat", "bio"]  # here a case-insensitive order would put bio first
    assert _order(["a", "B", "_", "9"]) == ["9", "B", "_", "a"]  # '9' < 'B' < '_' < 'a'


def test_every_declared_reference_counts_but_a_self_reference_does_not():
    # a reference that no relation would use later still makes the table wait
    assert _order(["a", "b"], [("a", "b")]) == ["b", "a"]
    # a table that references itself is ready when its other references are placed
    assert _order(["a", "b"], [("a", "a")]) == ["a", "b"]
    assert _order(["a", "b"], [("a", "a"), ("a", "b")]) == ["b", "a"]


def test_a_cycle_places_the_first_remaining_table_by_name_and_the_known_limit():
    assert _order(["b", "a"], [("a", "b"), ("b", "a")]) == ["a", "b"]  # a two-table cycle
    # known limit: A references M, M references N, N references M: the cycle M, N is entered by name, A is placed first
    assert _order(["N", "M", "A"], [("A", "M"), ("M", "N"), ("N", "M")]) == ["A", "M", "N"]


def test_a_relation_dropped_at_import_is_a_warning_in_import_learn_and_the_report(tmp_path, capsys):
    """#2118: "relation skipped: N rows have no target" is lost structure; it names the relation and the row count, in both commands and the report."""
    import shutil

    src = tmp_path / "uw"
    shutil.copytree(FIXTURES / "uw-cse-like", src)
    rows = (src / "advisedBy.csv").read_text().splitlines()
    _, cells = rows[1].split(",")
    rows[1] = f",{cells}"  # the first row has no p_id
    (src / "advisedBy.csv").write_text("\n".join(rows) + "\n")
    assert main(["import", str(src), str(tmp_path / "d")]) == 0
    err = capsys.readouterr().err
    assert "WARN relation skipped at import: advisedBy.p_id: 1 rows have no target" in err
    marker = json.loads((tmp_path / "d" / "import-warnings.json").read_text())
    assert [(n["table"], n["column"]) for n in marker] == [("advisedBy", "p_id")]
    assert "## WARNING: relations dropped" in (tmp_path / "d" / "import-report.md").read_text()
    assert main(["learn", str(tmp_path / "d")]) == 0
    assert "WARN relation skipped at import: advisedBy.p_id: 1 rows have no target" in capsys.readouterr().err
    report = (tmp_path / "d" / "learned" / "report.md").read_text()
    assert "## WARNING: references left out" in report
    assert "relation `advisedBy.p_id`: 1 rows have no target" in report
    theory = json.loads((tmp_path / "d" / "learned" / "theory.json").read_text())
    assert [(n["table"], n["column"], n["rows"]) for n in theory["references_left_out"]] == [("advisedBy", "p_id", 1)]
    assert len(references_left_out(theory)) == 1


def test_a_clean_import_has_no_warning_file_and_no_warning_section(tmp_path, capsys):
    assert main(["import", str(FIXTURES / "uw-cse-like"), str(tmp_path / "d")]) == 0
    assert "WARN" not in capsys.readouterr().err
    assert not (tmp_path / "d" / "import-warnings.json").exists()
    assert main(["learn", str(tmp_path / "d")]) == 0
    assert "WARNING" not in (tmp_path / "d" / "learned" / "report.md").read_text()
    theory = json.loads((tmp_path / "d" / "learned" / "theory.json").read_text())
    assert "references_left_out" not in theory and references_left_out(theory) == []
