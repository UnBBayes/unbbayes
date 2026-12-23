"""The RelBench (parquet) loader of H5 (issue #2425), on a tiny database written by each test.

No RelBench data are read here: the fixture is made in ``tmp_path`` from a few rows typed below. pyarrow is the
optional extra ``parquet``; CI's mebn-learning job installs it, so these tests run there and are not skipped.
"""

import json
import sys
from datetime import datetime
from pathlib import Path

import pytest

try:
    import pyarrow as pa
    import pyarrow.parquet as pq
except ImportError as e:  # not a skip (Uber TL ruling on #2425): fail, but say what to install (#2497)
    raise ImportError(
        "tests/test_relbench.py needs the optional extra 'parquet' (pyarrow): run uv run --extra parquet pytest"
    ) from e

from mebn_learning.cli import main
from mebn_learning.relational import (
    MAIN,
    _parquet,
    dry_load_report,
    load_relbench,
    parse_manifest,
    preprocess,
    read_declaration,
    read_manifest,
    render_dry_load,
    sha256_file,
)

# A manifest in RelBench's form: a link table with ``pkey: null``, a time column, a reference with an empty row.
MANIFEST = """name: tiny-rel
manifest_version: 1
description: 'A tiny database: two types, a link table.'
val_timestamp: '2001-01-01'
tables:
  team:
    pkey: teamId
    time_col: null
    fkeys: {}
  driver:
    pkey: driverId
    time_col: null
    fkeys:
      mentorId: driver
  entry:
    pkey: null
    time_col: date
    fkeys:
      driverId: driver
      teamId: team
"""

TABLES = {
    "team": {"teamId": [1, 2, 3], "name": ["Red", "Blue", "Green"], "country": ["A", "B", "A"]},
    "driver": {
        "driverId": [10, 11, 12, 13],
        "mentorId": [None, 10, 10, 11],  # empty in one row: left out as a relation (plan 2.3)
        "bio": ["a long free text about the first driver", "second", "third", "fourth"],
        "nationality": ["X", "Y", "X", "Z"],
    },
    "entry": {
        "driverId": [10, 11, 12, 13, 10, 11],
        "teamId": [1, 1, 2, 3, 2, 3],
        "points": [1.0, 2.5, 0.0, 7.0, 3.0, 4.5],
        "date": [datetime(2000, 1, d) for d in range(1, 7)],
    },
}

KINDS = {
    "team": {"columns": {"name": "id"}},
    "driver": {"columns": {"bio": "text", "nationality": "categorical"}},
    "entry": {"columns": {"date": "date"}},
}


def make_db(tmp_path):
    """Write the tiny database and its declaration; return (folder, declaration path)."""
    folder = tmp_path / "tiny-rel"
    (folder / "db").mkdir(parents=True)
    (folder / "manifest.yaml").write_text(MANIFEST)
    for t, cols in TABLES.items():
        pq.write_table(pa.table(cols), folder / "db" / f"{t}.parquet")
    files = {p.relative_to(folder).as_posix(): sha256_file(p) for p in sorted(folder.rglob("*")) if p.is_file()}
    doc = {
        f"{t}.{c}": {"source": "tests/test_relbench.py", "line": f"{t}.{c} is a {k}"}
        for t, spec in KINDS.items()
        for c, k in spec["columns"].items()
    }
    decl = {
        "name": "tiny-rel",
        "source": {"repository": "example/tiny", "revision": "0" * 12, "files": files},
        "tables": KINDS,
        "doc": doc,
    }
    path = tmp_path / "declaration.json"
    path.write_text(json.dumps(decl, indent=2))
    return folder, path


def edit_declaration(path, change):
    decl = json.loads(path.read_text())
    change(decl)
    path.write_text(json.dumps(decl))


def test_loads_tables_keys_and_kinds(tmp_path):
    db = load_relbench(*make_db(tmp_path))
    assert db.name == "tiny-rel"
    assert {t: tb.n for t, tb in db.tables.items()} == {"driver": 4, "entry": 6, "team": 3}
    assert db.tables["team"].primary_key == ["teamId"]
    assert db.tables["entry"].primary_key == []  # pkey: null, a link table
    assert sorted((f.table, f.columns, f.references) for f in db.foreign_keys) == [
        ("driver", ("mentorId",), "driver"),
        ("entry", ("driverId",), "driver"),
        ("entry", ("teamId",), "team"),
    ]
    # a declared text column is not read; a time column comes back as ISO text, which a split can sort
    assert db.tables["driver"].data["bio"] == [None] * 4
    assert db.tables["entry"].data["date"][0].startswith("2000-01-01 00:00:00")
    assert set(db.inputs) == {"manifest.yaml", "db/team.parquet", "db/driver.parquet", "db/entry.parquet"}


def test_dry_load_report_lists_kinds_relations_left_out_and_order(tmp_path):
    db = load_relbench(*make_db(tmp_path))
    rep = dry_load_report(db, preprocess(db, MAIN))
    assert rep["tables"] == {"team": 3, "driver": 4, "entry": 6}
    assert rep["relations"] == ["entry.driverId", "entry.teamId"]
    (left,) = rep["references_left_out"]
    assert (left["table"], left["column"], left["rows"]) == ("driver", "mentorId", 1)
    actions = {(c["table"], c["column"]): (c["action"], c["reason"]) for c in rep["columns"]}
    assert actions[("team", "name")] == ("dropped", "declared in the schema file")  # no declaration given
    rep = dry_load_report(db, preprocess(db, MAIN), read_declaration(tmp_path / "declaration.json"))
    actions = {(c["table"], c["column"]): (c["action"], c["reason"]) for c in rep["columns"]}
    assert actions[("team", "name")] == ("dropped", 'declared id: "team.name is a id" (tests/test_relbench.py)')
    assert actions[("driver", "bio")][0] == "dropped"
    assert actions[("entry", "date")][0] == "dropped"
    assert actions[("entry", "points")][0] == "kept"  # six values: few-valued numbers are categorical (plan 2.3)
    # plan 2.3: referenced tables first, ties by name; a table's reference to itself does not count
    assert rep["table_order"] == ["driver", "team", "entry"]
    assert rep["template_order"] == ["driver.nationality", "team.country", "entry.points"]
    text = render_dry_load(rep)
    assert "3 templates. No learning run and no score." in text
    assert "`driver.mentorId`: 1 rows have no target" in text


def test_the_report_carries_no_data_value(tmp_path):
    """A binned column reports its number of bins, not its cut points: the report can be published (#2425)."""
    folder, decl = make_db(tmp_path)
    points = [0.5, 1.5, 2.5, 3.5, 4.5, 5.5, 6.5, 7.5]  # eight values: binned at the terciles
    entry = {
        "driverId": [10, 11, 12, 13, 10, 11, 12, 13],
        "teamId": [1, 1, 2, 3, 2, 3, 1, 2],
        "points": points,
        "date": [datetime(2000, 1, d) for d in range(1, 9)],
    }
    pq.write_table(pa.table(entry), folder / "db" / "entry.parquet")
    edit_declaration(
        decl, lambda d: d["source"]["files"].update({"db/entry.parquet": sha256_file(folder / "db" / "entry.parquet")})
    )
    db = load_relbench(folder, decl)
    loaded = preprocess(db, MAIN)
    assert any("cut points" in n["reason"] for n in loaded.notes)  # the import report keeps them
    rep = dry_load_report(db, loaded)
    (binned,) = [c for c in rep["columns"] if c["column"] == "points"]
    assert binned["reason"] == "3 bins"
    assert "cut points" not in render_dry_load(rep)


def test_a_file_whose_sha256_differs_is_refused(tmp_path):
    folder, decl = make_db(tmp_path)
    pq.write_table(pa.table({**TABLES["team"], "name": ["Red", "Blue", "Grey"]}), folder / "db" / "team.parquet")
    with pytest.raises(ValueError, match=r"team\.parquet: sha256 .* differs from its declaration"):
        load_relbench(folder, decl)


def test_a_file_missing_from_the_declaration_is_not_read(tmp_path):
    folder, decl = make_db(tmp_path)
    edit_declaration(decl, lambda d: d["source"]["files"].pop("db/entry.parquet"))
    with pytest.raises(ValueError, match="no sha256 for 'db/entry.parquet'"):
        load_relbench(folder, decl)


def test_a_time_column_must_be_declared_a_date(tmp_path):
    folder, decl = make_db(tmp_path)

    def undeclare(d):
        del d["tables"]["entry"]["columns"]["date"]
        del d["doc"]["entry.date"]

    edit_declaration(decl, undeclare)
    with pytest.raises(ValueError, match="time column 'date' must be declared 'date'"):
        load_relbench(folder, decl)


def test_every_declared_kind_cites_its_documentation(tmp_path):
    _, decl = make_db(tmp_path)
    edit_declaration(decl, lambda d: d["doc"].pop("driver.bio"))
    with pytest.raises(ValueError, match=r"cite no documentation in 'doc': \['driver.bio'\]"):
        read_declaration(decl)
    edit_declaration(decl, lambda d: d["doc"].update({"driver.bio": {"source": "x", "line": ""}}))
    with pytest.raises(ValueError, match="needs a 'source' and the 'line'"):
        read_declaration(decl)
    edit_declaration(decl, lambda d: d["doc"].update({"team.country": {"source": "x", "line": "y"}}))
    with pytest.raises(ValueError, match="without a declared kind"):
        read_declaration(decl)


def test_a_declared_path_outside_the_folder_is_refused(tmp_path):
    _, decl = make_db(tmp_path)
    edit_declaration(decl, lambda d: d["source"]["files"].update({"../secret": "0" * 64}))
    with pytest.raises(ValueError, match="must be a path inside the database folder"):
        read_declaration(decl)


def test_manifest_reader_takes_the_subset_and_refuses_the_rest(tmp_path):
    p = tmp_path / "manifest.yaml"
    p.write_text(MANIFEST)
    m = read_manifest(p)
    assert m["description"] == "A tiny database: two types, a link table."
    assert m["tables"]["entry"] == {"pkey": None, "time_col": "date", "fkeys": {"driverId": "driver", "teamId": "team"}}
    assert m["tables"]["team"]["fkeys"] == {}
    for bad, why in [
        ("tables:\n  - a\n", "expected 'key: value'"),
        ("a: &anchor x\n", "outside the manifest subset"),
        ("a:\n\tb: c\n", "tab in indentation"),
        ("a: 1\na: 2\n", "repeats"),
    ]:
        p.write_text(bad)
        with pytest.raises(ValueError, match=why):
            read_manifest(p)


def test_manifest_reader_drops_inline_comments_as_yaml_does():
    """#2498 (review of #2488): a trailing ``# comment`` is not part of the value; a ``#`` inside quotes or a word is."""
    m = parse_manifest(
        "name: tiny  # the name\n"
        "tables:  # all of them\n"
        "  a:\n"
        "    pkey: id # key\n"
        "    time_col: null  # none\n"
        "    note: 'x # y'  # a quoted hash is text\n"
        "    tag: c#sharp\n"
        "    q: 'it''s' # comment\n"
        '    d: "a # b"\n'
        "  b: {}  # empty\n"
    )
    assert m == {
        "name": "tiny",
        "tables": {
            "a": {"pkey": "id", "time_col": None, "note": "x # y", "tag": "c#sharp", "q": "it's", "d": "a # b"},
            "b": {},
        },
    }
    for bad in ("a: 'x' y\n", "a: 'never closed\n", 'a: "x"y\n'):
        with pytest.raises(ValueError, match="closing quote"):
            parse_manifest(bad)


def test_each_input_is_parsed_from_the_bytes_that_were_checked(tmp_path, monkeypatch):
    """#2499 (review of #2488): each file is read once, and the bytes checked are the bytes parsed.

    Every file is overwritten on disk right after the loader reads it; the load must still give the original data.
    """
    folder, decl = make_db(tmp_path)
    before = load_relbench(folder, decl)
    reads = []
    real = Path.read_bytes

    def read_then_tamper(self):
        data = real(self)
        reads.append(self.name)
        self.write_bytes(b"tampered after the check")  # a file changed between the check and any later read
        return data

    monkeypatch.setattr(Path, "read_bytes", read_then_tamper)
    after = load_relbench(folder, decl)
    assert sorted(reads) == sorted(["manifest.yaml", *(f"{t}.parquet" for t in before.tables)])
    assert {t: tb.data for t, tb in after.tables.items()} == {t: tb.data for t, tb in before.tables.items()}
    assert after.inputs == before.inputs


def test_cli_dry_load_writes_the_report(tmp_path, capsys):
    folder, decl = make_db(tmp_path)
    assert main(["dry-load", str(folder), str(decl), "--out", str(tmp_path / "out")]) == 0
    rep = json.loads((tmp_path / "out" / "dry-load.json").read_text())
    assert rep["rows"] == 13 and rep["peak_rss_mb"] > 0 and rep["seconds"] >= 0
    assert "peak memory" in (tmp_path / "out" / "dry-load.md").read_text()
    # a refused file is an error message and exit code 1, not a traceback
    pq.write_table(pa.table({"teamId": [9]}), folder / "db" / "team.parquet")
    assert main(["dry-load", str(folder), str(decl)]) == 1
    assert "differs from its declaration" in capsys.readouterr().err


def test_without_the_extra_the_error_names_it(monkeypatch):
    monkeypatch.setitem(sys.modules, "pyarrow", None)  # an import of pyarrow now raises ImportError
    monkeypatch.setitem(sys.modules, "pyarrow.parquet", None)
    with pytest.raises(ImportError, match=r"optional extra 'parquet'.*mebn-learning\[parquet\]"):
        _parquet()


DECLARATIONS = Path(__file__).resolve().parents[1] / "data" / "h5"


@pytest.mark.parametrize("db", ["rel-arxiv", "rel-f1", "rel-salt", "rel-stack"])
def test_the_h5_declarations_are_complete(db):
    """The committed declarations parse, cite documentation for every kind and pin every input file (#2425)."""
    decl = read_declaration(DECLARATIONS / db / "declaration.json")
    assert decl["name"] == db
    files = decl["source"]["files"]
    assert "manifest.yaml" in files
    assert {Path(f).parent.as_posix() for f in files} == {".", "db"}
    assert set(decl["tables"]) <= {Path(f).stem for f in files if f.endswith(".parquet")}
    assert len(decl["source"]["revision"]) == 40
    for cite in decl["doc"].values():
        assert cite["source"].startswith("https://")


def test_h5_harness_runs_on_a_relbench_database_and_refuses_an_h5_one_before_reading_it(tmp_path, monkeypatch):
    """#2426: ``mebn-learning h5 --relbench`` runs the harness on a RelBench database (the tiny one, root driver, two
    folds since it has four drivers). An H5 name in the declaration is refused before ``load_relbench`` reads anything.
    """
    folder, decl = make_db(tmp_path)
    out = tmp_path / "h5"
    args = ["h5", "--relbench", str(folder), str(decl), "driver", "--folds", "2", "--resamples", "50"]
    assert main([*args, "--no-second-rule-set", "--out", str(out)]) == 0
    summary = json.loads((out / "h5.json").read_text())
    assert summary["primary"]["databases"][0]["database"] == "tiny-rel"
    assert summary["losses"][0]["split"]["root"] == "driver"
    edit_declaration(decl, lambda d: d.update(name="rel-f1"))
    import mebn_learning.relational as rel

    monkeypatch.setattr(rel, "load_relbench", lambda *a: (_ for _ in ()).throw(AssertionError("data were read")))
    assert main(args) == 1  # refused by the run freeze check, with no read of the data


def _h5_named(tmp_path, name):
    """The tiny database under an H5 name: its own folder, manifest and declaration (digests recomputed)."""
    base = tmp_path / name
    base.mkdir()
    folder, decl = make_db(base)
    (folder / "manifest.yaml").write_text(MANIFEST.replace("name: tiny-rel", f"name: {name}"))
    edit_declaration(decl, lambda d: d.update(name=name))
    edit_declaration(
        decl, lambda d: d["source"]["files"].update({"manifest.yaml": sha256_file(folder / "manifest.yaml")})
    )
    return folder, decl


def _frozen_cli(tmp_path, monkeypatch):
    """Three tiny databases named rel-f1, rel-stack and rel-salt, a freeze of them, and the --relbench arguments."""
    from mebn_learning import h5

    dbs = {n: _h5_named(tmp_path, n) for n in h5.H5_RUN_SET}
    commit = "d" * 40
    freeze = tmp_path / "freeze.json"
    freeze.write_text(
        json.dumps(
            {
                "format": h5.FREEZE_FORMAT,
                "harness_commit": commit,
                "folds": 2,  # four drivers: two folds
                "resamples": 50,
                "databases": {
                    n: {
                        "root": "driver",
                        "time_column": None,
                        "seed_name": f"H5/{n}",
                        "declaration_sha256": sha256_file(d),
                    }
                    for n, (_, d) in dbs.items()
                },
            }
        )
    )
    monkeypatch.setattr(h5, "verify_harness_commit", lambda harness, f, *_: harness)  # the git rules: test_h5.py
    monkeypatch.setattr(h5, "verify_freeze_commit", lambda c, f, *_: commit)
    args = ["h5", "--run-freeze", str(freeze), "--freeze-commit", "c" * 40, "--folds", "2", "--resamples", "50"]
    for f, d in dbs.values():
        args += ["--relbench", str(f), str(d), "driver"]
    return args, dbs, h5


def test_h5_harness_runs_on_the_h5_databases_only_with_a_matching_freeze(tmp_path, monkeypatch):
    """#2514, #2519: a run that matches the freeze goes ahead, with each database's seed from the run-freeze merge commit;
    a run that differs in any option is refused before ``load_relbench`` reads anything."""
    from mebn_learning.seeds import base_seed

    args, _, _ = _frozen_cli(tmp_path, monkeypatch)
    out = tmp_path / "h5"
    assert main([*args, "--out", str(out)]) == 0
    summary = json.loads((out / "h5.json").read_text())
    assert sorted(d["database"] for d in summary["primary"]["databases"]) == ["rel-f1", "rel-salt", "rel-stack"]
    seeds = {r["name"]: r["split"]["seed"] for r in summary["losses"]}
    assert seeds == {n: base_seed("c" * 40, f"H5/{n}") for n in seeds}
    rec = summary["run_freeze"]  # h5.json records the freeze (research lead's ruling on #2524)
    assert (rec["freeze_commit"], rec["run_commit"], rec["harness_commit"]) == ("c" * 40, "d" * 40, "d" * 40)
    assert {n: rec["seeds"][n] for n in seeds} == seeds and rec["resamples"] == 50
    assert rec["seeds"]["bootstrap"] == base_seed("c" * 40, "H5/bootstrap")
    md = (out / "h5.md").read_text()
    assert f"Frozen run: run-freeze commit {'c' * 40}, run commit {'d' * 40}" in md and "H5/bootstrap" in md
    import mebn_learning.relational as rel

    monkeypatch.setattr(rel, "load_relbench", lambda *a: (_ for _ in ()).throw(AssertionError("data were read")))
    for extra in (
        ["--seed", "0"],
        ["--folds", "5"],
        ["--no-second-rule-set"],
        ["--generated", "1"],
        ["--root-entities", "9"],
    ):
        assert main([*args, *extra]) == 1, extra
    assert main(args[: len(args) - 4]) == 1  # one database fewer
    i = args.index("--freeze-commit")
    assert main(args[:i] + args[i + 2 :]) == 1  # no run-freeze commit: no seeds
    assert main(["h5", "--generated", "1", "--freeze-commit", "c" * 40]) == 1  # --freeze-commit goes with --run-freeze


def test_h5_frozen_run_refuses_data_that_differ_from_their_declaration(tmp_path, monkeypatch):
    """Option 5 (#2519): under --run-freeze the data files are still checked against the declaration by load_relbench."""
    args, dbs, _ = _frozen_cli(tmp_path, monkeypatch)
    folder, _ = dbs["rel-stack"]
    pq.write_table(pa.table({"teamId": [9]}), folder / "db" / "team.parquet")
    assert main(args) == 1
