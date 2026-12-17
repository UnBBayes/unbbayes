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
    monkeypatch.setattr(h9_regen_check, "_git", lambda *a: " M x" if a[0] == "status" else "abc")
    assert h9_regen_check.main(["--committed", str(tmp_path)]) == 2
    monkeypatch.setattr(h9_regen_check, "_git", lambda *a: "" if a[0] == "status" else "abc")
    assert h9_regen_check.main(["--committed", str(tmp_path / "none")]) == 2


def _run_main(tmp_path: Path, monkeypatch, committed_selection: dict, extra: list[str]) -> int:
    from mebn_learning import h9

    def fake_generate(argv):
        _write(Path(argv[0]), "h9-01", "case-00", FX)
        return 0

    monkeypatch.setattr(h9, "main", fake_generate)
    monkeypatch.setattr(h9_regen_check, "_git", lambda *a: "" if a[0] == "status" else "abc")
    _write(tmp_path / "committed", "h9-01", "case-00", {**FX, "selection": committed_selection})
    return h9_regen_check.main(["--committed", str(tmp_path / "committed"), *extra])


def test_main_exits_1_on_any_difference_unless_selection_differences_are_allowed(tmp_path: Path, monkeypatch, capsys):
    assert _run_main(tmp_path, monkeypatch, {"worlds_drawn": 1}, []) == 0  # identical
    assert _run_main(tmp_path, monkeypatch, {"worlds_drawn": 1, "x": 2}, []) == 1
    assert "bytes differ: h9-01/case-00.json" in capsys.readouterr().out
    assert _run_main(tmp_path, monkeypatch, {"worlds_drawn": 1, "x": 2}, ["--allow-selection-differences"]) == 0
