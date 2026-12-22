"""The R27 harness: one JVM per H9 query under heavyrun, footprint and RSS, R23 rows, the sizes pass (#2076)."""

from __future__ import annotations

import json
from pathlib import Path

import pytest

from mebn_learning import h9_run, mtheory

GB = 2**30


def _line(difference: float = 1e-8) -> str:
    data = {
        "key": "h9-01:case-00:0",
        "kind": "all_causes",
        "difference": difference,
        "seconds": 1.5,
        "largest_clique_cells": 1000,
        "total_clique_cells": 5000,
    }
    return "noise\nH9Q " + json.dumps(data) + "\n"


def _formed_line(cmd: list[str], difference: float = 1e-8, form: str | None = None) -> str:
    """The record of a JVM started with ``cmd``: in the direct form when it was started with ``-Dh9.hubcounts=false`` (as H9Query does), else hub."""
    data = json.loads(_line(difference).splitlines()[-1][4:])
    data["form"] = form or ("direct" if "-Dh9.hubcounts=false" in cmd else "hub")
    return "H9Q " + json.dumps(data) + "\n"


def _hr(total: float, one: float | None = None) -> str:
    one = total if one is None else one
    return f"heavyrun: k: exit 0; peak total {total} GB, peak of one process {one} GB (3 processes at most), 12 s, cap 20.0 GB, jobs limit 4\n"


def test_an_answered_query_within_the_bar_and_the_limit_is_ok():
    row = h9_run.classify("k", 0, _line(), _hr(6.02), int(5.9 * GB))
    assert (
        row["status"] == "ok"
        and row["peak_footprint_gb"] == 6.02
        and row["peak_rss_gb"] == 5.9
        and row["largest_clique_cells"] == 1000
    )


def test_the_limit_is_judged_on_the_footprint_not_the_rss():
    row = h9_run.classify("k", 0, _line(), _hr(20.4), int(18.0 * GB))
    assert row["status"] == "over_limit" and row["peak_rss_gb"] == 18.0
    assert h9_run.classify("k", 0, _line(), _hr(19.99), int(21.0 * GB))["status"] == "ok"


def test_a_query_heavyrun_stopped_is_an_r23_row_with_its_size_before_inference():
    row = h9_run.classify(
        "k",
        77,
        "",
        "heavyrun: k: exit 77; peak total 20.1 GB, peak of one process 20.1 GB; STOPPED: cap\n",
        GB,
        sizes={"k": 387420489},
    )
    assert (
        row["status"] == "over_limit"
        and row["peak_footprint_gb"] == 20.1
        and row["largest_clique_before_inference"] == 387420489
    )
    assert "387,420,489" in h9_run.render([row], "19g", 20.0)


def test_a_difference_above_the_bar_is_reported_as_different():
    assert h9_run.classify("k", 0, _line(2e-6), _hr(1.0), GB)["status"] == "different"


def test_an_out_of_memory_query_is_an_r23_row_not_dropped():
    err = "Exception in thread main java.lang.OutOfMemoryError: Java heap space\n" + _hr(18.82)
    row = h9_run.classify("k", 1, "", err, int(18.5 * GB), sizes={"k": 1162261467})
    assert row["status"] == "out_of_memory" and row["peak_footprint_gb"] == 18.82 and row["difference"] is None
    md = h9_run.render([row], "19g", 20.0)
    assert "R23 rows" in md and "not measured" in md and "0 ok; 1 R23" in md and "1,162,261,467" in md


def test_another_failure_keeps_its_last_line_and_a_busy_lock_is_not_a_result():
    row = h9_run.classify("k", 1, "", "boom\nIllegalStateException: no theory\n" + _hr(1.0), GB)
    assert row["status"] == "failed" and "no theory" in row["reason"]
    assert "lock" in h9_run.classify("k", 75, "", "heavyrun: another heavy run holds the lock\n", 0)["reason"]


def test_render_has_the_columns_of_the_ruling_with_two_decimals():
    md = h9_run.render([h9_run.classify("h9-01:case-00:0", 0, _line(), _hr(8.254), int(8.1 * GB))], "19g", 20.0)
    # the ruled columns, with the two sizes of the restarts (the plain order and the kept one) in place of the one
    # R45 adds the form column; a row from before the forms (no form) shows "-" there and is judged, as before
    assert (
        "| query | form | kind | largest clique, plain order (cells) | largest clique, kept (cells) | restarts run | hub counts in the SSBN | all cliques (cells) | footprint GB | RSS GB | seconds | difference | status |"
        in md
    )
    assert (
        "| h9-01:case-00:0 | - | all_causes | not measured | 1,000 | - | - | 5,000 | 8.25 | 8.10 | 2 | 1.0e-08 | ok |"
        in md
    )


def test_parse_heavyrun_reads_the_closing_line():
    assert h9_run.parse_heavyrun("x\n" + _hr(19.33, 19.2)) == (19.33, 19.2)
    assert h9_run.parse_heavyrun("nothing") == (None, None)


def test_list_queries_orders_by_theory_case_and_index(tmp_path: Path):
    for t in ("h9-02", "h9-01"):
        (tmp_path / t).mkdir()
        for c in ("case-01", "case-00"):
            (tmp_path / t / f"{c}.json").write_text(json.dumps({"queries": [{}, {}]}))
    keys = [f"{t}:{c}:{q}" for t, c, q in h9_run.list_queries(tmp_path)]
    assert keys[0] == "h9-01:case-00:0" and keys[-1] == "h9-02:case-01:1" and len(keys) == 8
    assert h9_run.list_queries(tmp_path, ["h9-02:case-00:1"]) == [("h9-02", "case-00", 1)]


def test_the_java_command_runs_the_query_class_with_the_fixed_heap_under_heavyrun():
    jvm = mtheory.java_command(
        ["d", "t", "c", "0"], classpath="x.jar", java="java", main_class=h9_run.H9_QUERY_CLASS, jvm_options=("-Xmx19g",)
    )
    assert (
        jvm[:3] == ["java", "-Djava.awt.headless=true", "-Xmx19g"]
        and jvm[-5] == h9_run.H9_QUERY_CLASS
        and h9_run.XMX == "19g"
    )
    cmd = h9_run.heavyrun_command(Path("/o/heavyrun.py"), "k", jvm)
    assert cmd[1:3] == ["/o/heavyrun.py", "--label"] and "--max-gb" in cmd and cmd[cmd.index("--max-gb") + 1] == "20"
    assert cmd[cmd.index("--") + 1 :] == jvm


def test_the_peak_rss_of_a_child_of_the_command_is_measured():
    code, _out, _err, peak = h9_run.run_measured(
        [
            "python3",
            "-c",
            "import subprocess; subprocess.run(['python3','-c','x=bytearray(60*2**20); import time; time.sleep(0.6); print(1)'])",
        ],
        0.05,
    )
    assert code == 0 and peak > 40 * 2**20


def test_the_heavy_list_has_17_keys_in_the_driver_format():
    keys = h9_run.heavy_queries()
    assert len(keys) == 17 and len(set(keys)) == 17 and "h9-12:case-00:3" in keys
    assert all(k.count(":") == 2 for k in keys)


def test_the_sizes_summary_counts_the_queries_above_each_limit():
    rows = [
        {"key": "a", "largest_clique_cells": 10},
        {"key": "b", "largest_clique_cells": 2**21},
        {"key": "c", "largest_clique_cells": 3 * 10**9},
        {"key": "d", "error": "x"},
    ]
    s = h9_run.sizes_summary(rows)
    assert s["queries"] == 4 and s["sized"] == 3 and s["errors"] == 1 and s["largest"] == 3 * 10**9
    assert s["above"][str(2**20)] == 2 and s["above"][str(10**9)] == 1
    md = h9_run.render_sizes(rows, s)
    assert "| 1,048,576 | 2 | 66.7% |" in md and "error: x" in md


def test_the_references_left_out_are_listed_per_training_world(tmp_path: Path):
    (tmp_path / "h9-01").mkdir()
    (tmp_path / "h9-02").mkdir()
    refs = {
        "training_world": {"relation_rows_checked": 120, "references_left_out": 0},
        "all_worlds": {"relation_rows_checked": 1320, "references_left_out": 0},
    }
    (tmp_path / "h9-01" / "references.json").write_text(json.dumps(refs))
    md = h9_run.render_references(h9_run.load_references(tmp_path), ["h9-01", "h9-02"])
    assert "| h9-01 | 120 | 0 | 1,320 | 0 |" in md and "| h9-02 | not recorded |" in md


def _engine(
    core: bool = True,
    plugin: bool = True,
    min_fill: bool = True,
    restarts: bool = True,
    hub: bool = True,
    pruner: str = "bayes-ball",
    forced: str | None = None,
) -> dict:
    return {
        "pruner": pruner,
        "pruner_forced": forced,
        "core_source": "/repo/target/classes/",
        "core_has_2124_tolerance": core,
        "core_has_2109_min_fill": min_fill,
        "core_has_2151_restarts": restarts,
        "exporter_hub_counts_default": hub,
        "triangulation_constants": {
            "DEFAULT_TRIANGULATION_RESTARTS": 150,
            "DEFAULT_TRIANGULATION_PATIENCE": 40,
            "DEFAULT_TRIANGULATION_RESTART_SEED": 2109,
        },
        "plugin_source": "/repo/modules/unbbayes.prs.mebn/target/classes/",
        "plugin_has_2093": plugin,
        "harness_source": "/nowhere/h9.jar",
        "java": "21",
        "core_commit": "abc123+dirty",
        "plugin_commit": "abc123",
        "harness_commit": None,
        "core_sha256": None,
        "plugin_sha256": None,
        "harness_sha256": None,
    }


def test_an_engine_without_either_fix_is_refused_with_the_reason():
    assert h9_run.engine_problems(_engine()) == []
    assert "#2124" in h9_run.engine_problems(_engine(core=False))[0]
    assert "#2093" in h9_run.engine_problems(_engine(plugin=False))[0]
    assert "#2109" in h9_run.engine_problems(_engine(min_fill=False))[0]
    assert "#2151" in h9_run.engine_problems(_engine(restarts=False))[0]
    assert "#2175" in h9_run.engine_problems(_engine(hub=False))[0]
    assert len(h9_run.engine_problems(_engine(False, False, False, False, False))) == 5
    assert (
        h9_run.ENGINE_REFUSAL
        == "H9 needs a core with #2091 and #2109 (min-fill and its restarts), a MEBN plug-in with #2093 and an exporter with the hub counts (#2175)"
    )


def test_the_engine_section_names_the_code_sources_and_commits():
    md = h9_run.render_engine(_engine())
    assert (
        "`/repo/target/classes/` (abc123+dirty)" in md
        and "has #2093: True" in md
        and "minimum-fill triangulation (#2116): True" in md
        and "no commit known" in md
    )


def test_main_exits_4_and_says_why_when_the_engine_lacks_a_fix(tmp_path: Path, monkeypatch, capsys):
    (tmp_path / "heavyrun.py").write_text("")
    monkeypatch.setattr(h9_run, "engine_info", lambda cp=None, java=None: _engine(core=False))
    assert h9_run.main([str(tmp_path), "--out", str(tmp_path / "o"), "--heavyrun", str(tmp_path / "heavyrun.py")]) == 4
    assert h9_run.ENGINE_REFUSAL in capsys.readouterr().err
    assert not (tmp_path / "o").exists()


def test_the_size_cap_report_is_copied_into_the_memory_report(tmp_path: Path):
    from mebn_learning import h9

    assert h9_run.render_size_cap(tmp_path) == ""
    log = {
        "cases": 10,
        "queries_kept": 49,
        "redrawn": [
            {
                "theory": "h9-01",
                "case": 3,
                "kind": "hidden_cause",
                "attr": "A2",
                "entity": "T1x0",
                "largest_clique_cells": 10**9,
            }
        ],
        "not_drawn": [],
    }
    (tmp_path / "size-cap.json").write_text(json.dumps(h9.size_report(400_000_000, 20, log)))
    md = h9_run.render_size_cap(tmp_path)
    assert (
        md.startswith("## H9 size cap")
        and "L = 400,000,000 cells" in md
        and "| h9-01 | 3 | hidden_cause | A2(T1x0) | 1,000,000,000 |" in md
    )
    assert "### Not drawn" in md and "\n## " not in md


def test_a_query_whose_triangulation_hit_the_safety_net_is_a_failed_query_and_both_sizes_are_in_the_row():
    data = json.loads(_line().splitlines()[-1][4:])
    tri = {
        "first_largest_clique_cells": 143327232,
        "chosen_largest_clique_cells": 1000,
        "restarts_run": 150,
        "safety_net_fired": False,
    }
    ok = h9_run.classify("k", 0, "H9Q " + json.dumps({**data, "triangulation": tri}), _hr(1.0), 1 * GB)
    assert ok["status"] == "ok" and ok["first_order_largest_clique"] == 143327232 and ok["restarts_run"] == 150
    md = h9_run.render([ok], "19g", 20.0)
    assert "143,327,232" in md and "largest clique, plain order" in md
    fired = h9_run.classify(
        "k", 0, "H9Q " + json.dumps({**data, "triangulation": {**tri, "safety_net_fired": True}}), _hr(1.0), 1 * GB
    )
    assert fired["status"] == "failed" and "safety net" in fired["reason"]


def _world(root, name: str, states: int, observed: int | None = None) -> None:
    folder = root / name
    folder.mkdir()
    attrs = [{"name": "A", "etype": "T", "r": states}]
    theory = {"schema": {"attrs": attrs}, "families": {"A": {"states": states}}}
    (folder / "theory.json").write_text(json.dumps(theory))
    values = {"A": [0, observed if observed is not None else 1]}
    (folder / "case-00.json").write_text(json.dumps({"states": {"values": values}}))


def test_the_largest_number_of_states_is_read_from_every_theory_and_case(tmp_path):
    _world(tmp_path, "h9-01", 3)
    _world(tmp_path, "h9-02", 4, observed=3)
    assert h9_run.largest_states(tmp_path) == (4, "h9-02:A")


def test_a_world_with_eleven_states_is_refused_and_the_normal_case_is_not(tmp_path, capsys):
    _world(tmp_path, "h9-01", 4)
    assert h9_run.largest_states(tmp_path)[0] <= h9_run.STATES_LIMIT
    _world(tmp_path, "h9-02", 11)
    assert h9_run.largest_states(tmp_path) == (11, "h9-02:A")
    for extra in ([], ["--cliques-only"]):
        assert h9_run.main([str(tmp_path), "--out", str(tmp_path / "o"), *extra]) == 5
        assert h9_run.STATES_REFUSAL in capsys.readouterr().err
    assert not (tmp_path / "o").exists()  # nothing was dropped or written: it refused before the run


def test_an_observed_state_beyond_the_declared_ones_is_found_too(tmp_path):
    _world(tmp_path, "h9-01", 4, observed=10)  # state index 10 = the 11th state
    assert h9_run.largest_states(tmp_path)[0] == 11


def test_the_sizes_pass_and_the_cap_refuse_an_engine_without_the_restarts(tmp_path, monkeypatch, capsys):
    _world(tmp_path, "h9-01", 4)
    monkeypatch.setattr(h9_run, "engine_info", lambda classpath=None, java=None: _engine(restarts=False))
    assert h9_run.main([str(tmp_path), "--out", str(tmp_path / "o"), "--cliques-only"]) == 4
    assert h9_run.ENGINE_REFUSAL in capsys.readouterr().err
    assert not (tmp_path / "o").exists()
    engine, code = h9_run.check_engine()
    assert code == 4 and engine["core_has_2151_restarts"] is False


def test_the_sizes_report_names_the_engine_and_counts_a_fired_safety_net_as_an_error(tmp_path, monkeypatch):
    _world(tmp_path, "h9-01", 4)
    rows = [
        'H9S {"key":"h9-01:case-00:0","kind":"all_causes","largest_clique_cells":12,"triangulation":{"safety_net_fired":false}}',
        'H9S {"key":"h9-01:case-00:1","kind":"all_causes","largest_clique_cells":99,"triangulation":{"safety_net_fired":true}}',
    ]

    class Done:
        returncode = 0
        stdout = "\n".join(rows)
        stderr = ""

    monkeypatch.setattr(h9_run.subprocess, "run", lambda *a, **k: Done())
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda *a, **k: ["java"])
    out = tmp_path / "o"
    got = h9_run.run_sizes(tmp_path, out, engine=_engine())
    assert got[1]["largest_clique_cells"] is None and "safety net" in got[1]["error"]
    data = json.loads((out / "h9-sizes.json").read_text())
    assert data["summary"]["sized"] == 1 and data["summary"]["errors"] == 1 and data["engine"]["core_has_2151_restarts"]
    assert "## Engine used" in (out / "h9-sizes.md").read_text()


def test_the_code_sources_in_a_report_do_not_carry_the_home_folder():
    home = str(h9_run.Path.home())
    assert h9_run._private(home + "/Developer/x/target/classes/") == "~/Developer/x/target/classes/"
    assert h9_run._private("/opt/repo/target/classes/") == "/opt/repo/target/classes/"


def test_an_old_core_is_refused_unless_the_comparison_flag_is_given_and_then_it_is_recorded(monkeypatch, capsys):
    monkeypatch.setattr(
        h9_run, "engine_info", lambda classpath=None, java=None: _engine(min_fill=False, restarts=False)
    )
    assert h9_run.check_engine()[1] == 4
    engine, code = h9_run.check_engine(allow_old_core=True)
    assert code == 0 and engine["allow_old_core"] is True
    assert "--allow-old-core" in capsys.readouterr().err
    assert "OLD CORE ALLOWED" in h9_run.render_engine(
        {**engine, "core_commit": "x", "plugin_commit": "x", "harness_commit": "x"}
    )
    # only the triangulation is waived: a core without #2124 is refused even then
    monkeypatch.setattr(h9_run, "engine_info", lambda classpath=None, java=None: _engine(core=False, restarts=False))
    assert h9_run.check_engine(allow_old_core=True)[1] == 4


def test_the_heavy_run_refuses_the_old_core_flag(tmp_path, capsys):
    import pytest

    with pytest.raises(SystemExit) as e:
        h9_run.main([str(tmp_path), "--out", str(tmp_path / "o"), "--heavy", "--allow-old-core"])
    assert e.value.code == 2 and "--allow-old-core" in capsys.readouterr().err


def test_the_memory_json_records_the_engine_and_that_an_old_core_was_allowed(tmp_path, monkeypatch):
    _world(tmp_path, "h9-01", 4)
    engine = {
        **_engine(min_fill=False, restarts=False),
        "allow_old_core": True,
        "core_commit": "x",
        "plugin_commit": "x",
        "harness_commit": "x",
    }
    monkeypatch.setattr(h9_run, "list_queries", lambda *a, **k: [("h9-01", "case-00", 0)])
    monkeypatch.setattr(h9_run, "run_measured", lambda cmd: (0, _formed_line(cmd), _hr(1.0), GB))
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda *a, **k: ["java", *k.get("jvm_options", ())])
    h9_run.run_all(tmp_path, tmp_path / "o", tmp_path / "heavyrun.py", engine=engine)
    data = json.loads((tmp_path / "o" / "h9-memory.json").read_text())
    # R45: the one query is measured in both forms, the direct form first
    assert data["engine"]["allow_old_core"] is True and [r["form"] for r in data["queries"]] == ["direct", "hub"]


def test_a_row_says_how_many_hub_counts_the_query_used_and_in_how_many_families():
    data = json.loads(_line().splitlines()[-1][4:])
    row = h9_run.classify(
        "k", 0, "H9Q " + json.dumps({**data, "hub_count_nodes": 3, "hub_count_families": ["A3", "A12"]}), _hr(1.0), GB
    )
    assert row["hub_count_nodes"] == 3 and row["hub_count_families"] == ["A3", "A12"]
    assert "3 nodes, 2 families" in h9_run.render([row], "19g", 20.0)


def test_a_pruner_that_is_not_bayes_ball_or_that_is_forced_is_refused_and_only_the_comparison_flag_waives_it(
    monkeypatch, capsys
):
    for engine in (_engine(pruner="off"), _engine(pruner="routes"), _engine(forced="off")):
        monkeypatch.setattr(h9_run, "engine_info", lambda classpath=None, java=None, e=engine: dict(e))
        assert h9_run.check_engine()[1] == 4
        assert "#2069" in capsys.readouterr().err
        waived, code = h9_run.check_engine(allow_old_core=True)
        assert code == 0 and waived["allow_old_core"] is True
        capsys.readouterr()
    monkeypatch.setattr(h9_run, "engine_info", lambda classpath=None, java=None: _engine())
    assert h9_run.check_engine()[1] == 0


def _write_classes(root: Path, files: dict[str, bytes]) -> None:
    for rel, data in files.items():
        f = root / rel
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_bytes(data)


def test_the_classes_digest_is_stable_and_changes_with_one_class(tmp_path: Path):
    a, b = tmp_path / "a", tmp_path / "b"
    classes = {"x/A.class": b"one", "x/y/B.class": b"two", "C.class": b"three"}
    _write_classes(a, classes)
    _write_classes(b, dict(reversed(list(classes.items()))))  # another folder, another creation order
    first = h9_run.folder_digest(str(a))
    assert first is not None and len(first) == 64
    assert h9_run.folder_digest(str(a)) == first == h9_run.folder_digest(str(b))
    (b / "x" / "y" / "B.class").write_bytes(b"twp")  # one byte of one class
    assert h9_run.folder_digest(str(b)) != first
    (b / "x" / "y" / "B.class").write_bytes(b"two")
    assert h9_run.folder_digest(str(b)) == first
    (b / "x" / "A.class").rename(b / "x" / "Z.class")  # the same bytes under another name
    assert h9_run.folder_digest(str(b)) != first


def test_the_digest_ignores_what_is_not_a_class_and_a_file_is_not_a_folder(tmp_path: Path):
    a = tmp_path / "a"
    _write_classes(a, {"A.class": b"one"})
    first = h9_run.folder_digest(str(a))
    _write_classes(a, {"notes.txt": b"x", "META-INF/MANIFEST.MF": b"y"})
    assert h9_run.folder_digest(str(a)) == first
    assert h9_run.folder_digest(str(a / "A.class")) is None
    assert h9_run.folder_digest(str(tmp_path / "missing")) is None


def test_an_engine_is_citable_only_with_a_clean_commit_and_a_content_hash():
    ok = {
        f"{k}_{f}": v
        for k in ("core", "plugin", "harness")
        for f, v in (("commit", "abc"), ("digest", "d" * 64), ("sha256", None))
    }
    assert h9_run.not_citable(ok) == []
    dirty = {**ok, "core_commit": "abc+dirty"}
    assert any("core" in w and "dirty" in w for w in h9_run.not_citable(dirty))
    nohash = {**ok, "plugin_digest": None}
    assert any("plugin" in w and "content hash" in w for w in h9_run.not_citable(nohash))
    jar = {
        **ok,
        "harness_commit": None,
        "harness_digest": None,
        "harness_sha256": "f" * 64,
    }  # a jar has a hash and no commit
    assert any("harness" in w and "no git commit" in w for w in h9_run.not_citable(jar))
    assert not any("harness" in w and "hash" in w for w in h9_run.not_citable(jar))


def test_the_engine_section_shows_the_digest():
    md = h9_run.render_engine({**_engine(), "core_digest": "e" * 64})
    assert "classes digest " + "e" * 64 in md


def test_every_engine_says_whether_it_is_citable_and_heavy_requires_it(tmp_path: Path, monkeypatch, capsys):
    info = {**_engine(), "core_commit": "abc+dirty", "plugin_commit": "abc", "harness_commit": "abc"}
    for k in ("core", "plugin", "harness"):
        info[f"{k}_digest"] = "d" * 64
    monkeypatch.setattr(h9_run, "engine_info", lambda *a, **k: dict(info))
    engine, code = h9_run.check_engine()
    assert code == 0 and engine["citable"] is False and engine["not_citable"]
    assert "not citable" in h9_run.render_engine(engine)
    engine, code = h9_run.check_engine(require_citable=True)
    assert code == 4 and "dirty" in capsys.readouterr().err


def test_require_citable_and_allow_old_core_are_refused_together(tmp_path: Path, capsys):
    import pytest

    with pytest.raises(SystemExit) as e:
        h9_run.main([str(tmp_path), "--out", str(tmp_path), "--require-citable", "--allow-old-core"])
    assert e.value.code == 2


def test_the_engine_record_always_says_whether_an_old_core_was_allowed(monkeypatch):
    info = {f"{k}_{f}": v for k in ("core", "plugin", "harness") for f, v in (("commit", "abc"), ("digest", "d" * 64))}
    monkeypatch.setattr(h9_run, "engine_info", lambda *a, **k: {**_engine(min_fill=False), **info})
    engine, _ = h9_run.check_engine(allow_old_core=True)
    assert (
        engine["allow_old_core"] is True
        and engine["citable"] is False
        and any("R30" in w for w in engine["not_citable"])
    )
    monkeypatch.setattr(h9_run, "engine_info", lambda *a, **k: {**_engine(), **info})
    engine, _ = h9_run.check_engine()
    assert engine["allow_old_core"] is False and engine["citable"] is True and engine["not_citable"] == []
    assert h9_run.not_citable({**info, "allow_old_core": True}) != []


def _f(form: str, **kw) -> dict:
    base = {"key": "x", "form": form, "kind": "all_causes", "pruner": "bayes-ball", "seconds": 1.0}
    return h9_run.classify_form(0, "H9F " + json.dumps({**base, **kw}) + "\n", "", 0)


def _ok(form: str, cells: int, marginals: list[float]) -> dict:
    return _f(form, largest_clique_cells=cells, vs_learner=1e-8, marginals=marginals)


def _oom(form: str, cells) -> dict:
    return _f(form, largest_clique_cells=cells, error="OutOfMemoryError", error_kind="out_of_memory")


def test_compare_reports_the_measured_difference_when_both_forms_answer():
    row = h9_run.classify_compare("t:c:0", _ok("hub", 10, [0.2, 0.8]), _ok("direct", 12, [0.2 + 3e-8, 0.8 - 3e-8]))
    assert row["status"] == "compared" and abs(row["hub_vs_direct"] - 3e-8) < 1e-12
    assert "marginals" not in row and row["hub_largest_clique_cells"] == 10 and row["direct_largest_clique_cells"] == 12
    far = h9_run.classify_compare("t:c:1", _ok("hub", 1, [0.5, 0.5]), _ok("direct", 1, [0.5 + 2e-6, 0.5 - 2e-6]))
    assert far["status"] == "different"


def test_compare_lists_a_hub_only_query_as_unchecked_with_both_sizes():
    row = h9_run.classify_compare("h9-12:case-00:3", _ok("hub", 1769472, [1.0]), _oom("direct", 1162261467))
    assert (
        row["status"] == "unchecked"
        and "hub_vs_direct" not in row
        and "direct form did not fit" in row["unchecked_reason"]
    )
    ok = h9_run.classify_compare("a:b:0", _ok("hub", 1, [0.5, 0.5]), _ok("direct", 1, [0.5, 0.5]))
    s = h9_run.compare_summary([row, ok])
    assert s["compared"] == 1 and s["worst_hub_vs_direct"] == 0
    assert s["unchecked"] == [
        {
            "key": "h9-12:case-00:3",
            "reason": row["unchecked_reason"],
            "hub_largest_clique_cells": 1769472,
            "direct_largest_clique_cells": 1162261467,
        }
    ]
    md = h9_run.render_compare([row], h9_run.compare_summary([row]))
    assert "h9-12:case-00:3" in md and "1,769,472" in md and "1,162,261,467" in md


def test_compare_lists_a_query_neither_form_fits_as_unchecked_with_name_and_both_sizes():
    row = h9_run.classify_compare("t:c:7", _oom("hub", 5_000_000_000), _oom("direct", 9_000_000_000))
    assert row["status"] == "unchecked" and "neither form fit" in row["unchecked_reason"]
    entry = h9_run.compare_summary([row])["unchecked"][0]
    assert (
        entry["key"] == "t:c:7"
        and entry["hub_largest_clique_cells"] == 5_000_000_000
        and entry["direct_largest_clique_cells"] == 9_000_000_000
    )


def test_a_direct_only_query_fails_the_acceptance():
    row = h9_run.classify_compare("t:c:5", _oom("hub", 9), _ok("direct", 3, [1.0]))
    assert row["status"] == "direct_only" and "R33" in row["reason"]
    s = h9_run.compare_summary([row])
    assert [u["key"] for u in s["direct_only"]] == ["t:c:5"] and s["unchecked"] == []
    assert (
        s["direct_only"][0]["hub_largest_clique_cells"] == 9 and s["direct_only"][0]["direct_largest_clique_cells"] == 3
    )
    assert "R33" in h9_run.render_compare([row], s)


def test_a_form_that_throws_is_not_built_with_its_error_and_never_unchecked():
    thrown = _f("direct", error="java.lang.IllegalStateException: boom #2273", error_kind="not_built")
    row = h9_run.classify_compare("t:c:6", _ok("hub", 4, [1.0]), thrown)
    assert row["status"] == "not_built" and "boom #2273" in row["reason"] and "direct form" in row["reason"]
    s = h9_run.compare_summary([row])
    assert s["unchecked"] == [] and len(s["not_built"]) == 1
    both = h9_run.classify_compare("t:c:8", _oom("hub", 1), thrown)
    assert both["status"] == "not_built"  # a throw is never hidden behind "did not fit"


def test_a_jvm_without_a_record_is_out_of_memory_when_heavyrun_stopped_it_and_not_built_otherwise():
    capped = h9_run.classify_form(h9_run.HEAVYRUN_EXIT_CAP, "", "", 0)
    assert capped["error_kind"] == "out_of_memory" and "past 20.00 GB" in capped["error"]
    assert h9_run.classify_form(1, "", "Exception in thread main: boom\n", 0)["error_kind"] == "not_built"
    assert (
        h9_run.classify_form(1, "", "java.lang.OutOfMemoryError: Java heap space\n", 0)["error_kind"] == "out_of_memory"
    )


def test_each_form_runs_in_its_own_jvm_hub_first(tmp_path: Path, monkeypatch):
    calls = []

    def fake_run(cmd, interval=0.1):
        calls.append(cmd)
        form = cmd[cmd.index("--form") + 1]
        return (
            0,
            "H9F "
            + json.dumps({"key": "x", "form": form, "largest_clique_cells": 4, "vs_learner": 0, "marginals": [1.0]})
            + "\n",
            "",
            0,
        )

    monkeypatch.setattr(h9_run, "run_measured", fake_run)
    monkeypatch.setattr(h9_run, "list_queries", lambda *a, **k: [("t", "c", 0)])
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda args, *a, **k: ["java", *args])
    rows = h9_run.compare_all(tmp_path, tmp_path / "out", Path("heavyrun.py"))
    assert [c[c.index("--form") + 1] for c in calls] == ["hub", "direct"] and len(calls) == 2
    assert rows[0]["status"] == "compared" and rows[0]["hub_vs_direct"] == 0


def test_the_default_run_is_unchanged_without_the_flag(tmp_path: Path):
    import pytest

    with pytest.raises(SystemExit) as e:
        h9_run.main([str(tmp_path), "--out", str(tmp_path), "--compare-direct", "--sizes"])
    assert e.value.code == 2
    assert "unchecked" not in h9_run.render([], "19g", 20.0)


def _off(form: str, cells: int, marginals: list[float], vs: float) -> dict:
    return _f(form, largest_clique_cells=cells, vs_learner=vs, marginals=marginals)


def test_a_form_that_differs_from_the_learner_is_a_mismatch_whatever_the_other_form_did():
    row = h9_run.classify_compare("t:c:9", _off("hub", 3, [0.5, 0.5], 4e-6), _oom("direct", 7))
    assert (
        row["status"] == "learner_mismatch" and "hub form differs from the learner" in row["reason"]
    )  # a hub-only row is not unchecked
    both = h9_run.classify_compare("t:c:10", _ok("hub", 3, [0.5, 0.5]), _off("direct", 3, [0.5, 0.5], 2e-6))
    assert (
        both["status"] == "learner_mismatch" and both["hub_vs_direct"] == 0
    )  # they agree with each other, not with the learner
    s = h9_run.compare_summary([row, both])
    assert [u["key"] for u in s["learner_mismatch"]] == ["t:c:9", "t:c:10"] and s["unchecked"] == []
    assert (
        h9_run.classify_compare("t:c:11", _oom("hub", 1), _off("direct", 1, [1.0], 3e-6))["status"]
        == "learner_mismatch"
    )


def test_unchecked_rows_whose_hub_form_passes_against_the_learner_are_counted():
    rows = [
        h9_run.classify_compare("a:b:0", _ok("hub", 1, [1.0]), _oom("direct", 9)),
        h9_run.classify_compare("a:b:1", _oom("hub", 1), _oom("direct", 9)),
    ]
    s = h9_run.compare_summary(rows)
    assert len(s["unchecked"]) == 2 and s["unchecked_hub_within_bar"] == 1
    assert "1 of them have the hub form within the bar" in h9_run.render_compare(rows, s)


def test_posteriors_of_different_lengths_are_never_compared_by_truncation():
    row = h9_run.classify_compare("t:c:12", _ok("hub", 1, [0.5, 0.5]), _ok("direct", 1, [0.5, 0.25, 0.25]))
    assert row["status"] == "different" and "2 and 3 states" in row["reason"] and "hub_vs_direct" not in row


def test_a_hub_form_that_threw_where_the_direct_form_answered_is_also_listed_as_an_acceptance_failure():
    thrown = _f("hub", error="java.lang.IllegalStateException: boom", error_kind="not_built")
    row = h9_run.classify_compare("t:c:13", thrown, _ok("direct", 3, [1.0]))
    assert row["status"] == "not_built" and row["r33_direct_only"] is True  # the R34 record and its exit code stay
    s = h9_run.compare_summary([row])
    assert [u["key"] for u in s["direct_only"]] == ["t:c:13"] and len(s["not_built"]) == 1
    both = h9_run.classify_compare("t:c:14", thrown, _f("direct", error="x", error_kind="not_built"))
    assert not both["r33_direct_only"] and h9_run.compare_summary([both])["direct_only"] == []  # both threw: R34 only


def _run_main(tmp_path: Path, monkeypatch, hub: dict, direct: dict) -> int:
    monkeypatch.setattr(h9_run, "check_engine", lambda *a, **k: (dict(_engine()), 0))
    monkeypatch.setattr(h9_run, "largest_states", lambda d: (2, "x"))
    monkeypatch.setattr(h9_run, "list_queries", lambda *a, **k: [("t", "c", 0)])
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda args, *a, **k: ["java", *args])
    results = {"hub": hub, "direct": direct}

    def fake_run(cmd, interval=0.1):
        rec = results[cmd[cmd.index("--form") + 1]]
        return 0, "H9F " + json.dumps(rec) + "\n", "", 0

    monkeypatch.setattr(h9_run, "run_measured", fake_run)
    heavy = tmp_path / "heavyrun.py"
    heavy.write_text("")
    return h9_run.main([str(tmp_path), "--out", str(tmp_path / "out"), "--heavyrun", str(heavy), "--compare-direct"])


def test_the_comparison_run_is_judged_on_the_direct_form_and_the_hub_form_is_secondary(tmp_path: Path, monkeypatch):
    # R45 (#2076, "B for H9"): this test asserted exit 1 for a hub form far from the learner beside a direct form that did not fit; the hub form is
    # now secondary, so the exit code follows the direct form: no direct answer is 3 whatever the hub form did, a direct answer past the bar is 1.
    oom = {"largest_clique_cells": 9, "error": "OutOfMemoryError", "error_kind": "out_of_memory"}
    far = {"largest_clique_cells": 3, "vs_learner": 4e-3, "marginals": [0.6, 0.4]}
    close = {**far, "vs_learner": 1e-8}
    assert _run_main(tmp_path, monkeypatch, far, oom) == 3  # the direct form has no answer: an R23-like outcome
    rows = json.loads((tmp_path / "out" / "h9-compare.json").read_text())["queries"]
    assert (
        rows[0]["status"] == "learner_mismatch" and rows[0]["direct_verdict"] == "no_answer"
    )  # the hub finding stays in the row
    assert _run_main(tmp_path, monkeypatch, close, oom) == 3
    rows = json.loads((tmp_path / "out" / "h9-compare.json").read_text())["queries"]
    assert rows[0]["status"] == "unchecked"
    thrown = {"error": "boom", "error_kind": "not_built"}
    assert (
        _run_main(tmp_path, monkeypatch, thrown, close) == 0
    )  # a hub form that throws beside a good direct answer: secondary
    assert _run_main(tmp_path, monkeypatch, close, far) == 1  # the direct form past the bar: the verdict
    assert (
        _run_main(tmp_path, monkeypatch, far, close) == 0
    )  # the hub form past the bar beside a good direct answer: secondary
    text = (tmp_path / "out" / "h9-compare.md").read_text()
    assert "The direct form is judged" in text and "secondary" in text
    assert _run_main(tmp_path, monkeypatch, close, thrown) == 3  # the direct form not built: no verdict


def test_a_fired_safety_net_is_an_error_and_counts_as_not_fitting():
    net = {"safety_net_fired": True}
    hub = _f("hub", largest_clique_cells=3, vs_learner=1e-9, marginals=[1.0], triangulation=net)
    assert hub["error_kind"] == "safety_net" and "marginals" not in hub and "vs_learner" not in hub
    row = h9_run.classify_compare("t:c:15", hub, _ok("direct", 3, [1.0]))
    assert (
        row["status"] == "direct_only" and "R33" in row["reason"] and "safety net" in row["reason"]
    )  # hub safety net, direct answered
    direct = _f("direct", largest_clique_cells=3, vs_learner=1e-9, marginals=[1.0], triangulation=net)
    row = h9_run.classify_compare("t:c:16", _ok("hub", 3, [1.0]), direct)
    assert (
        row["status"] == "unchecked" and "safety net" in row["unchecked_reason"]
    )  # like a direct form that did not fit
    quiet = _f(
        "hub", largest_clique_cells=3, vs_learner=1e-9, marginals=[1.0], triangulation={"safety_net_fired": False}
    )
    assert "error_kind" not in quiet and "marginals" in quiet


def test_the_double_precision_record_sits_beside_the_float32_one_and_never_replaces_it():
    """R43: every row carries double_vs_learner; a float32 miss stays a miss, and the report counts the misses that double precision would explain."""
    data = json.loads(_line().splitlines()[-1][4:])
    miss = h9_run.classify(
        "a", 0, "H9Q " + json.dumps({**data, "difference": 7.7e-7 * 2, "double_vs_learner": 5e-9}), _hr(1.0), GB
    )
    assert (
        miss["status"] == "different" and miss["double_vs_learner"] == 5e-9
    )  # judged on float32: the double record does not excuse it
    fine = h9_run.classify(
        "b", 0, "H9Q " + json.dumps({**data, "difference": 1e-8, "double_vs_learner": 2e-9}), _hr(1.0), GB
    )
    gone = h9_run.classify(
        "c",
        0,
        "H9Q " + json.dumps({**data, "difference": 1e-9, "double_vs_learner": None, "double_error": "out_of_memory"}),
        _hr(1.0),
        GB,
    )
    assert (
        fine["status"] == "ok"
        and gone["status"] == "ok"
        and gone["double_vs_learner"] is None
        and gone["double_error"] == "out_of_memory"
    )
    rec = h9_run.double_record([miss, fine, gone], "difference", "double_vs_learner")
    assert (
        rec["worst_double_vs_learner"] == 5e-9
        and rec["float_above_bar_double_within"] == ["a"]
        and rec["float_above_bar_double_above"] == []
    )
    assert rec["not_computed"] == [{"key": "c", "reason": "out_of_memory"}]
    md = h9_run.render([miss, fine, gone], "19g", 20.0)
    assert (
        "Double-precision record (R43)" in md
        and "include the double-precision pass" in md
        and "own row): 1: `a`" in md
        and "`c`: out_of_memory" in md
    )


def test_a_double_difference_above_the_bar_is_reported_as_such():
    rows = [
        {"key": "a", "difference": 2e-6, "double_vs_learner": 3e-6},
        {"key": "b", "difference": 2e-6, "double_vs_learner": None},
    ]
    rec = h9_run.double_record(rows, "difference", "double_vs_learner")
    assert (
        rec["float_above_bar_double_above"] == ["a"]
        and rec["float_above_bar_double_within"] == []
        and rec["not_computed"][0]["reason"] == "not computed"
    )


# R45 (#2076, Rommel's "B for H9"): the direct form is judged, the hub form is reported beside it.


def test_the_sizes_summary_counts_the_larger_form_against_each_limit_and_each_form_apart():
    rows = [
        {"key": "a", "largest_clique_cells": 32, "direct_largest_clique_cells": 32, "hub_largest_clique_cells": 12},
        {
            "key": "b",
            "largest_clique_cells": 2**21,
            "direct_largest_clique_cells": 2**19,
            "hub_largest_clique_cells": 2**21,
        },
        {
            "key": "c",
            "largest_clique_cells": 2**21,
            "direct_largest_clique_cells": 2**21,
            "hub_largest_clique_cells": 2**18,
        },
    ]
    s = h9_run.sizes_summary(rows, limits=(2**20,))
    assert s["above"] == {str(2**20): 2}  # b by its hub form, c by its direct form
    assert s["above_by_form"] == {"direct": {str(2**20): 1}, "hub": {str(2**20): 1}}
    assert s["largest_by_form"] == {"direct": 2**21, "hub": 2**21} and s["direct_larger"] == 2 and s["hub_larger"] == 1
    md = h9_run.render_sizes(rows, s)
    assert "| 1,048,576 | 2 | 66.7% | 1 | 1 |" in md and "| a | - | 32 | 32 | 12 | - |" in md
    assert "either form is above it" in md


class _Done:
    def __init__(self, *records):
        self.returncode = 0
        self.stdout = "".join("H9S " + json.dumps(r) + "\n" for r in records)
        self.stderr = ""


def _sized(key="h9-00:case-00:0", direct=32, hub=12, **kw):
    return {
        "key": key,
        "largest_clique_cells": max(direct, hub),
        "direct_largest_clique_cells": direct,
        "hub_largest_clique_cells": hub,
        "larger_form": "direct" if direct > hub else "hub" if hub > direct else "equal",
        "triangulation": {"safety_net_fired": False},
        "hub_triangulation": {"safety_net_fired": False},
        **kw,
    }


def test_size_case_gives_both_forms_and_the_larger_for_each_query(monkeypatch):
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda *a, **k: ["java"])
    monkeypatch.setattr(h9_run.subprocess, "run", lambda *a, **k: _Done(_sized(), _sized("h9-00:case-00:1", 8, 40)))
    got = h9_run.size_case({}, {"queries": [{}, {}]}, "h9-00")
    assert got == [
        {
            "largest_clique_cells": 32,
            "direct_largest_clique_cells": 32,
            "hub_largest_clique_cells": 12,
            "larger_form": "direct",
        },
        {
            "largest_clique_cells": 40,
            "direct_largest_clique_cells": 8,
            "hub_largest_clique_cells": 40,
            "larger_form": "hub",
        },
    ]


def test_size_case_refuses_a_size_with_one_form_or_a_hub_safety_net(monkeypatch):
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda *a, **k: ["java"])
    old = {"key": "h9-00:case-00:0", "largest_clique_cells": 5, "triangulation": None}  # a sizes pass from before #2410
    monkeypatch.setattr(h9_run.subprocess, "run", lambda *a, **k: _Done(old))
    with pytest.raises(h9_run.mtheory.JavaSideError, match="both forms"):
        h9_run.size_case({}, {"queries": [{}]}, "h9-00")
    fired = _sized(hub_triangulation={"safety_net_fired": True})
    monkeypatch.setattr(h9_run.subprocess, "run", lambda *a, **k: _Done(fired))
    with pytest.raises(h9_run.mtheory.JavaSideError, match="safety net"):
        h9_run.size_case({}, {"queries": [{}]}, "h9-00")


def _memory(
    tmp_path: Path, monkeypatch, direct_difference=1e-8, hub_difference=1e-8, hub_code=0, answer_form=None, sizes=None
):
    """The memory run on one query with a stand-in JVM: each form's record has its own difference; ``hub_code`` 77 stops the hub JVM at the cap.
    ``sizes``: the query's row of a sizes pass written to the output folder first."""
    _world(tmp_path, "h9-01", 4)
    if sizes is not None:
        (tmp_path / "o").mkdir(parents=True, exist_ok=True)
        (tmp_path / "o" / "h9-sizes.json").write_text(json.dumps({"queries": [{"key": "h9-01:case-00:0", **sizes}]}))
    monkeypatch.setattr(h9_run, "list_queries", lambda *a, **k: [("h9-01", "case-00", 0)])
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda *a, **k: ["java", *k.get("jvm_options", ())])

    def fake(cmd):
        direct = "-Dh9.hubcounts=false" in cmd
        if not direct and hub_code:
            return hub_code, "", "heavyrun: stopped\n", GB
        line = _formed_line(cmd, direct_difference if direct else hub_difference, answer_form)
        return 0, line, _hr(1.5 if direct else 2.5), GB

    monkeypatch.setattr(h9_run, "run_measured", fake)
    rows = h9_run.run_all(tmp_path, tmp_path / "o", tmp_path / "heavyrun.py", engine=_engine())
    return (
        rows,
        json.loads((tmp_path / "o" / "h9-memory.json").read_text()),
        (tmp_path / "o" / "h9-memory.md").read_text(),
    )


def test_the_memory_run_measures_both_forms_and_judges_the_direct_one(tmp_path: Path, monkeypatch):
    rows, data, md = _memory(tmp_path, monkeypatch)
    assert [(r["form"], r["primary"], r["status"]) for r in rows] == [("direct", True, "ok"), ("hub", False, "ok")]
    assert data["primary_form"] == "direct" and set(data["double_record"]) == {"direct", "hub"}
    both = data["both_forms"][0]
    assert both["both_measured"] and both["peak_footprint_gb"] == 2.5 and both["largest_clique_cells"] == 1000
    assert (
        "| h9-01:case-00:0 | direct | all_causes |" in md and "| h9-01:case-00:0 | hub (secondary) | all_causes |" in md
    )
    assert "**Direct form (judged): 1 queries; 1 ok; 0 R23 rows.**" in md
    assert "largest footprint over both forms: 2.50 GB" in md
    assert h9_run.memory_exit(rows) == 0


def test_a_direct_form_past_the_bar_fails_the_memory_run(tmp_path: Path, monkeypatch):
    rows, _data, md = _memory(tmp_path, monkeypatch, direct_difference=2e-6)
    assert h9_run.memory_exit(rows) == 1 and "## R23 rows" in md


def test_a_hub_form_past_the_bar_or_that_does_not_fit_is_secondary(tmp_path: Path, monkeypatch):
    rows, _data, md = _memory(tmp_path, monkeypatch, hub_difference=2e-6)
    assert rows[1]["status"] == "different" and h9_run.memory_exit(rows) == 0
    assert "## R23 rows" not in md and "## Hub form, secondary: not ok (a secondary finding, not a refutation)" in md
    (tmp_path / "cap").mkdir()
    rows, data, md = _memory(tmp_path / "cap", monkeypatch, hub_code=h9_run.HEAVYRUN_EXIT_CAP)
    assert rows[1]["status"] == "over_limit" and h9_run.memory_exit(rows) == 0
    assert data["both_forms"][0]["both_measured"] is False and "measured in both forms: 0" in md


def test_a_query_whose_hub_form_does_not_fit_counts_for_l_as_not_under_the_budget_at_its_size(
    tmp_path: Path, monkeypatch
):
    """Review of #2418: a query with a form that gave no answer is not dropped from L's figures; it counts as not under the budget at the larger of
    its cliques, the hub's taken from the sizes pass since that form gave none."""
    sizes = {"largest_clique_cells": 5000, "direct_largest_clique_cells": 1000, "hub_largest_clique_cells": 5000}
    rows, data, md = _memory(tmp_path, monkeypatch, hub_code=h9_run.HEAVYRUN_EXIT_CAP, sizes=sizes)
    both = data["both_forms"][0]
    assert (
        both["under_budget"] is False and both["budget_clique_cells"] == 5000 and both["largest_clique_cells"] is None
    )
    assert "queries with a form not under the budget: 1" in md
    assert "`h9-01:case-00:0`: 5,000 cells (direct ok, hub over_limit)" in md
    assert h9_run.memory_exit(rows) == 0  # still secondary for the verdict
    (tmp_path / "none").mkdir()
    _rows, data, md = _memory(tmp_path / "none", monkeypatch, hub_code=h9_run.HEAVYRUN_EXIT_CAP)
    assert data["both_forms"][0]["budget_clique_cells"] is None and "size unknown (no measured or sized clique)" in md
    (tmp_path / "fit").mkdir()
    _rows, data, md = _memory(tmp_path / "fit", monkeypatch)
    assert data["both_forms"][0]["under_budget"] is True and "queries with a form not under the budget: 0" in md


def test_a_jvm_that_answers_in_the_other_form_is_a_failed_row(tmp_path: Path, monkeypatch):
    rows, _data, _md = _memory(tmp_path, monkeypatch, answer_form="hub")
    assert rows[0]["status"] == "failed" and "not the direct form" in rows[0]["reason"]
    assert (
        h9_run.memory_exit(rows) == 3
    )  # the direct form has no measurement: an R23 row, never counted as the hub form's
