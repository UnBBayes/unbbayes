"""The parity reader's own rules: a reader that accepts everything would make the corpus
worthless, so each rule has a case that must fail. Mirrors ParityCorpusFormatTest in Java."""

from __future__ import annotations

import json
from pathlib import Path

import pytest

import parity


def beliefs(yes: float) -> dict:
    return {"beliefs": {"A": {"yes": yes, "no": 1 - yes}}}


def test_equal_numbers_agree() -> None:
    assert parity.compare(beliefs(0.25), beliefs(0.25), 1e-9) == []


def test_difference_above_tolerance_is_reported() -> None:
    problems = parity.compare(beliefs(0.25), beliefs(0.25 + 1e-8), 1e-9)
    assert len(problems) == 2
    assert problems[0].startswith("beliefs.A.no: expected 0.75")


def test_difference_within_tolerance_agrees() -> None:
    assert parity.compare(beliefs(0.25), beliefs(0.25 + 5e-5), 1e-4) == []


def test_large_numbers_compare_relatively() -> None:
    assert parity.compare({"u": 1000.0}, {"u": 1000.0 + 5e-7}, 1e-9) == []
    assert len(parity.compare({"u": 1000.0}, {"u": 1000.0 + 2e-6}, 1e-9)) == 1


def test_missing_key_is_reported() -> None:
    assert parity.compare(beliefs(0.25), {"beliefs": {}}, 1e-9) == ["beliefs.A: missing"]


def test_nan_and_non_numbers_never_agree() -> None:
    assert len(parity.compare({"p": 0.5}, {"p": float("nan")}, 1)) == 1
    assert len(parity.compare({"p": 0.5}, {"p": "0.5"}, 1)) == 1
    assert len(parity.compare({"p": 0.5}, {"p": True}, 1)) == 1


def test_extra_actual_keys_are_ignored() -> None:
    actual = beliefs(0.25)
    actual["beliefs"]["B"] = {"yes": 0.5}
    assert parity.compare(beliefs(0.25), actual, 1e-9) == []


def valid(case_id: str) -> dict:
    return {
        "format": 1,
        "id": case_id,
        "network": "testdata/parity/networks/two-components.net",
        "source": "hand",
        "expected": beliefs(0.2),
    }


def write(tmp_path: Path, name: str, spec: dict) -> Path:
    path = tmp_path / f"{name}.json"
    path.write_text(json.dumps(spec), encoding="utf-8")
    return path


def test_valid_case_is_read(tmp_path: Path) -> None:
    assert parity.read(write(tmp_path, "ok", valid("ok")))["id"] == "ok"


@pytest.mark.parametrize(
    ("change", "message"),
    [
        ({"tolerence": 1e-4}, 'unknown key "tolerence"'),
        ({"format": 2}, '"format" must be 1'),
        ({"id": "other"}, '"id" must be the file name'),
        ({"network": "testdata/parity/networks/nowhere.net"}, "no network file"),
        ({"source": "guess"}, '"source" must be one of'),
        ({"expected": {"beliefs": {}}}, "at least one node"),
        ({"tolerance": 0}, '"tolerance" must be a positive number'),
        ({"tolerance": True}, '"tolerance" must be a positive number'),
        ({"evidence": ["X", "yes"]}, '"evidence" must be an object'),
    ],
)
def test_bad_case_is_refused(tmp_path: Path, change: dict, message: str) -> None:
    spec = valid("bad") | change
    with pytest.raises(parity.CorpusError, match=message):
        parity.read(write(tmp_path, "bad", spec))


def test_override_points_at_another_copy(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("UNBBAYES_PARITY_DIR", str(tmp_path / "testdata" / "parity"))
    assert parity.corpus_dir() == (tmp_path / "testdata" / "parity").resolve()
    assert parity.network_root() == tmp_path.resolve()
    with pytest.raises(FileNotFoundError, match="UNBBAYES_PARITY_DIR"):
        parity.case_files()
