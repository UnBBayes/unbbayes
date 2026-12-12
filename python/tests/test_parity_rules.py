"""The parity reader's own rules: a reader that accepts everything would make the corpus
worthless, so each rule has a case that must fail. Mirrors ParityCorpusFormatTest in Java."""

from __future__ import annotations

import json
import re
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


def query(yes: float) -> dict:
    return {"action": "query", "beliefs": {"Rain": {"yes": yes, "no": 1 - yes}}}


def valid(case_id: str) -> dict:
    return {
        "format": 1,
        "id": case_id,
        "network": "testdata/parity/networks/two-components.net",
        "source": "hand",
        "ops": [{"action": "set_evidence", "args": {"evidence": {"Wet": "yes"}}}],
        "expect": query(0.2),
    }


def write(tmp_path: Path, name: str, spec: dict) -> Path:
    path = tmp_path / f"{name}.json"
    path.write_text(json.dumps(spec), encoding="utf-8")
    return path


def test_valid_case_is_read(tmp_path: Path) -> None:
    assert parity.read(write(tmp_path, "ok", valid("ok")))["id"] == "ok"


def test_expect_array_is_read(tmp_path: Path) -> None:
    utilities = {"action": "expected_utilities", "expectedUtilities": {"D": {"go": 10.0}}}
    spec = valid("ok") | {"expect": [query(0.2), utilities]}
    assert len(parity.expects(parity.read(write(tmp_path, "ok", spec)))) == 2


def test_recorded_drops_action_args_and_tolerance() -> None:
    entry = query(0.2) | {"args": {}, "tolerance": 1e-4, "probabilityOfEvidence": 1}
    assert set(parity.recorded(entry)) == {"beliefs", "probabilityOfEvidence"}


@pytest.mark.parametrize(
    ("change", "message"),
    [
        ({"opps": []}, 'unknown key "opps"'),
        ({"evidence": {}}, 'unknown key "evidence"'),
        ({"format": 2}, '"format" must be 1'),
        ({"id": "other"}, '"id" must be the file name'),
        ({"network": "testdata/parity/networks/nowhere.net"}, "no network file"),
        ({"source": "guess"}, '"source" must be one of'),
        ({"ops": {}}, '"ops" must be an array'),
        ({"ops": [{"args": {}}]}, 'ops\\[0\\]: "action" is required'),
        ({"ops": [{"action": "query", "arg": 1}]}, 'ops\\[0\\]: unknown key "arg"'),
        ({"expect": []}, "non-empty array"),
        ({"expect": query(0.2) | {"action": "get_cpt"}}, '"action" must be one of'),
        (
            {"expect": query(0.2) | {"expectedUtilities": {}}},
            'unknown key "expectedUtilities" for query',
        ),
        ({"expect": query(0.2) | {"beliefs": {}}}, '"beliefs" needs at least one entry'),
        ({"expect": query(0.2) | {"tolerance": 0}}, '"tolerance" must be a positive number'),
        ({"expect": query(0.2) | {"tolerance": True}}, '"tolerance" must be a positive number'),
    ],
)
def test_bad_case_is_refused(tmp_path: Path, change: dict, message: str) -> None:
    spec = valid("bad") | change
    with pytest.raises(parity.CorpusError, match=message):
        parity.read(write(tmp_path, "bad", spec))


@pytest.mark.parametrize("action", sorted(parity.REFUSED_OPS))
def test_writing_or_replacing_actions_are_refused_in_ops(tmp_path: Path, action: str) -> None:
    spec = valid("bad") | {"ops": [{"action": action, "args": {"path": "x.net"}}]}
    with pytest.raises(parity.CorpusError, match=f"{action} is not allowed"):
        parity.read(write(tmp_path, "bad", spec))


def test_unknown_action_is_refused_in_ops(tmp_path: Path) -> None:
    spec = valid("bad") | {"ops": [{"action": "delete_everything"}]}
    with pytest.raises(parity.CorpusError, match="unknown action delete_everything"):
        parity.read(write(tmp_path, "bad", spec))


def java_set(name: str) -> set[str]:
    """The action names in a ``static final Set<String> <name>`` of the Java runner."""
    java = parity.repo_root() / "src/test/java/unbbayes/parity/ParityCorpus.java"
    if not java.is_file():
        pytest.skip("the Java runner is not here (running from an sdist)")
    text = java.read_text(encoding="utf-8")
    body = re.search(rf"Set<String> {name} = .*?;", text, re.S)
    assert body, name
    return set(re.findall(r'"([a-z_]+)"', body.group(0)))


def test_lists_match_the_java_runner() -> None:
    # the two runners must accept and refuse the same steps
    assert java_set("REFUSED_OPS") == parity.REFUSED_OPS
    assert java_set("SESSION_ONLY") == parity.SESSION_ONLY
    assert not parity.REFUSED_OPS & parity.SESSION_ONLY


def test_readme_names_the_refused_actions() -> None:
    readme = (parity.corpus_dir() / "README.md").read_text(encoding="utf-8")
    start = readme.index("**`ops` change the session only.**")
    sentence = readme[start:].split("are refused")[0].split("replace the network:")[1]
    assert set(re.findall(r"`([a-z_]+)`", sentence)) == parity.REFUSED_OPS


def test_missing_expect_is_refused(tmp_path: Path) -> None:
    spec = valid("bad")
    del spec["expect"]
    with pytest.raises(parity.CorpusError, match='"expect" is required'):
        parity.read(write(tmp_path, "bad", spec))


def test_override_points_at_another_copy(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("UNBBAYES_PARITY_DIR", str(tmp_path / "testdata" / "parity"))
    assert parity.corpus_dir() == (tmp_path / "testdata" / "parity").resolve()
    assert parity.network_root() == tmp_path.resolve()
    with pytest.raises(FileNotFoundError, match="UNBBAYES_PARITY_DIR"):
        parity.case_files()
