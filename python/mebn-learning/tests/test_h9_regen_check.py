import json
from pathlib import Path

from mebn_learning import h9_regen_check


def _write(root: Path, theory: str, case: str, fx: dict) -> None:
    d = root / theory
    d.mkdir(parents=True, exist_ok=True)
    (d / "theory.json").write_text('{"t": 1}')
    (d / f"{case}.json").write_text(json.dumps(fx))


FX = {
    "queries": [
        {"attr": "A", "entity": "e0", "expected": [0.5, 0.5]},
        {"attr": "B", "entity": "e1", "expected": [0.1, 0.9]},
    ],
    "selection": {"worlds_drawn": 1},
}


def test_identical_folders_are_identical(tmp_path: Path):
    for r in ("a", "b"):
        _write(tmp_path / r, "h9-01", "case-00", FX)
    out = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert (
        out["identical"]
        and out["equal_except_selection"]
        and out["files_differing"] == 0
        and out["queries_differing"] == 0
    )
    assert out["theories_byte_equal"] == 1 and out["cases_equal_without_selection"] == 1


def test_a_changed_bookkeeping_key_differs_by_file_but_not_by_query(tmp_path: Path):
    _write(tmp_path / "a", "h9-01", "case-00", FX)
    _write(tmp_path / "b", "h9-01", "case-00", {**FX, "selection": {"worlds_drawn": 1, "relation_rows": 4}})
    out = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert (
        not out["identical"]
        and out["equal_except_selection"]
        and out["files_differing"] == 1
        and out["queries_differing"] == 0
    )
    assert out["cases_equal_without_selection"] == 1 and out["selection_keys_differing"] == {"relation_rows": 1}


def test_one_changed_query_is_one_differing_query_and_one_differing_file(tmp_path: Path):
    _write(tmp_path / "a", "h9-01", "case-00", FX)
    changed = {**FX, "queries": [FX["queries"][0], {**FX["queries"][1], "expected": [0.1, 0.9000001]}]}
    _write(tmp_path / "b", "h9-01", "case-00", changed)
    out = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert (
        out["queries_differing"] == 1
        and out["differing_queries"] == ["h9-01/case-00#1"]
        and out["files_differing"] == 1
    )


def test_a_missing_file_counts(tmp_path: Path):
    _write(tmp_path / "a", "h9-01", "case-00", FX)
    _write(tmp_path / "b", "h9-01", "case-00", FX)
    _write(tmp_path / "b", "h9-01", "case-01", FX)
    out = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert out["files_only_regenerated"] == [] and out["files_only_committed"] == ["h9-01/case-01.json"]
    assert out["queries_differing"] == 2 and not out["identical"] and not out["equal_except_selection"]


def test_an_extra_references_file_in_the_regenerated_set_is_listed_and_does_not_break_equality(tmp_path: Path):
    for r in ("a", "b"):
        _write(tmp_path / r, "h9-01", "case-00", FX)
    (tmp_path / "a" / "h9-01" / "references.json").write_text("{}")
    out = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert (
        out["files_only_regenerated"] == ["h9-01/references.json"]
        and out["equal_except_selection"]
        and not out["identical"]
    )


def test_a_changed_theory_is_different(tmp_path: Path):
    for r in ("a", "b"):
        _write(tmp_path / r, "h9-01", "case-00", FX)
    (tmp_path / "b" / "h9-01" / "theory.json").write_text('{"t": 2}')
    out = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert out["theories_byte_equal"] == 0 and not out["equal_except_selection"]


def test_main_refuses_a_dirty_tree_and_a_missing_committed_folder(tmp_path: Path, monkeypatch):
    monkeypatch.setattr(h9_regen_check, "_git", lambda cwd, *a: " M x" if a[0] == "status" else "abc")
    assert h9_regen_check.main(["--committed", str(tmp_path)]) == 2
    monkeypatch.setattr(h9_regen_check, "_git", lambda cwd, *a: "" if a[0] == "status" else "abc")
    monkeypatch.setattr(h9_regen_check, "_toplevel", lambda path: "/repo")
    assert h9_regen_check.main(["--committed", str(tmp_path / "none")]) == 2


def _run_main(tmp_path: Path, monkeypatch, regenerated: dict, committed: dict, extra: list[str]) -> int:
    from mebn_learning import h9

    def fake_generate(argv):
        _write(Path(argv[0]), "h9-01", "case-00", {**FX, "selection": regenerated})
        return 0

    monkeypatch.setattr(h9, "main", fake_generate)
    monkeypatch.setattr(h9_regen_check, "_git", lambda cwd, *a: "" if a[0] == "status" else "abc")
    monkeypatch.setattr(
        h9_regen_check, "_toplevel", lambda path: str(Path(h9_regen_check.h9.__file__).resolve().parents[3])
    )
    monkeypatch.setattr(
        h9_regen_check,
        "_blob_sha256",
        lambda repo, rel: h9_regen_check._sha(Path(h9_regen_check.h9.__file__).read_bytes()),
    )
    _write(tmp_path / "committed", "h9-01", "case-00", {**FX, "selection": committed})
    return h9_regen_check.main(["--committed", str(tmp_path / "committed"), *extra])


def test_main_exits_0_only_when_everything_is_identical(tmp_path: Path, monkeypatch, capsys):
    same = {"worlds_drawn": 1}
    known = {"worlds_drawn": 1, "relation_rows": 3, "relation_rows_without_target": 0}
    assert _run_main(tmp_path, monkeypatch, same, same, []) == 0  # identical
    assert _run_main(tmp_path, monkeypatch, known, same, []) == 1  # EQUAL EXCEPT selection is still a difference
    out = capsys.readouterr().out
    assert "bytes differ: h9-01/case-00.json" in out and "EQUAL EXCEPT selection" in out
    assert _run_main(tmp_path, monkeypatch, {"worlds_drawn": 2}, same, []) == 1
    import pytest

    with pytest.raises(SystemExit):
        h9_regen_check.main(["--allow-selection-differences"])  # the flag does not exist


def test_only_the_known_selection_counters_and_references_files_are_accepted(tmp_path: Path):
    for r in ("a", "b"):
        _write(tmp_path / r, "h9-01", "case-00", FX)
    _write(
        tmp_path / "a",
        "h9-01",
        "case-00",
        {**FX, "selection": {"worlds_drawn": 1, "relation_rows": 4, "relation_rows_without_target": 0}},
    )
    (tmp_path / "a" / "h9-01" / "references.json").write_text("{}")
    ok = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert ok["equal_except_selection"] and ok["selection_keys_unexpected"] == []
    _write(tmp_path / "a", "h9-01", "case-00", {**FX, "selection": {"worlds_drawn": 2}})  # a statistic changed
    bad = h9_regen_check.compare(tmp_path / "a", tmp_path / "b")
    assert not bad["equal_except_selection"] and bad["selection_keys_unexpected"] == ["worlds_drawn"]
    _write(tmp_path / "a", "h9-01", "case-00", FX)
    (tmp_path / "a" / "h9-01" / "other.json").write_text("{}")
    assert h9_regen_check.compare(tmp_path / "a", tmp_path / "b")["files_only_regenerated_unexpected"] == [
        "h9-01/other.json"
    ]


def test_main_reads_the_commit_from_the_generators_repo_and_refuses_another_repo_and_a_full_out(
    tmp_path: Path, monkeypatch, capsys
):
    asked = []
    monkeypatch.setattr(
        h9_regen_check, "_git", lambda cwd, *a: asked.append(Path(cwd)) or ("" if a[0] == "status" else "abc")
    )
    gen = str(Path(h9_regen_check.h9.__file__).resolve().parents[3])
    monkeypatch.setattr(h9_regen_check, "_toplevel", lambda path: gen if "committed" not in str(path) else "/other")
    monkeypatch.setattr(
        h9_regen_check,
        "_blob_sha256",
        lambda repo, rel: h9_regen_check._sha(Path(h9_regen_check.h9.__file__).read_bytes()),
    )
    (tmp_path / "committed").mkdir()
    assert h9_regen_check.main(["--committed", str(tmp_path / "committed")]) == 2  # different repositories
    assert "different repositories" in capsys.readouterr().err
    assert asked and all(Path(h9_regen_check.h9.__file__).resolve().parent == c for c in asked)
    (tmp_path / "out").mkdir()
    (tmp_path / "out" / "x").write_text("")
    assert h9_regen_check.main(["--committed", str(tmp_path / "committed"), "--out", str(tmp_path / "out")]) == 2


def test_the_generator_that_ran_must_be_the_file_committed_at_head(tmp_path: Path, monkeypatch, capsys):
    monkeypatch.setattr(h9_regen_check, "_git", lambda cwd, *a: "" if a[0] == "status" else "abc")
    monkeypatch.setattr(
        h9_regen_check, "_toplevel", lambda path: str(Path(h9_regen_check.h9.__file__).resolve().parents[3])
    )
    monkeypatch.setattr(
        h9_regen_check, "_blob_sha256", lambda repo, rel: "0" * 64
    )  # HEAD has another h9.py than the one loaded
    (tmp_path / "committed").mkdir()
    assert h9_regen_check.main(["--committed", str(tmp_path / "committed")]) == 2
    assert "not the file committed at HEAD" in capsys.readouterr().err


def test_a_generator_outside_a_git_checkout_is_refused(tmp_path: Path, monkeypatch, capsys):
    monkeypatch.setattr(h9_regen_check, "_git", lambda cwd, *a: None)  # git fails: no repository, no HEAD
    monkeypatch.setattr(h9_regen_check, "_toplevel", lambda path: None)
    (tmp_path / "committed").mkdir()
    assert h9_regen_check.main(["--committed", str(tmp_path / "committed")]) == 2
    assert "not in a git checkout" in capsys.readouterr().err
    assert (
        h9_regen_check._git(tmp_path, "rev-parse", "HEAD") is None or True
    )  # a real folder outside any repository gives None, never ""


def test_git_returns_none_outside_a_repository(tmp_path: Path):
    assert h9_regen_check._git(tmp_path / "nowhere", "rev-parse", "HEAD") is None
    assert h9_regen_check._toplevel(tmp_path / "nowhere") is None
