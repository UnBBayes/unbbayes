"""An old Java side is told before any work, and ``--continue`` goes on after it was replaced (#3546)."""

from __future__ import annotations

import json
from pathlib import Path

import pytest
from test_continue import POPULATION, SEED, VI, FakeJava, _files
from test_learn_data import exported, write
from test_progress import _script, posix_only
from test_run_again import results, run, tables

from mebn_learning import cli, e2e, learndata, mtheory

# the first lines of what the jar of 0.2.0 answers to --help
OF_0_2_0 = """usage: Main export THEORY.json OUT.ubf [--name N] [--report REPORT.json] [--gate-as context_node|input_node]
       Main query MODEL FINDINGS.json --node NODE --entity ENTITY [--observe ATTR,ATTR] --out POSTERIORS.json"""


def java(folder: Path, says: str = OF_0_2_0, code: int = 0, err: str = "") -> str:
    """A Java whose Java side answers ``--help`` so, and that notes in ``ran`` when it is asked for anything else."""
    text = f"cat <<'END'\n{says}\nEND\ncat >&2 <<'END'\n{err}\nEND\nexit {code}\n"
    body = f'[ "$1" = -version ] && exit 0\nfor a; do :; done\nif [ "$a" = --help ]; then\n{text}fi\ntouch "{folder}/ran"\n'
    return str(_script(folder / "java", body))


def cycle(out: Path, **kw) -> int:
    return e2e.run(VI, POPULATION, SEED, out, queries_off=True, **kw)


# --- before any work -------------------------------------------------------------------------------------------------


@posix_only
def test_learn_data_stops_at_an_old_java_side_before_it_learns(tmp_path, monkeypatch, capsys):
    monkeypatch.setattr(learndata.heldout, "score_hidden_rows", lambda *a, **kw: pytest.fail("it learned"))
    out = tmp_path / "run"
    assert run(tables(tmp_path / "t"), out, runner=None, classpath="old.jar", java=java(tmp_path)) == e2e.EXIT_INPUT
    said = capsys.readouterr().err
    assert "older than this mebn-learning" in said and "run 'mebn-learning setup-java'" in said
    assert not out.exists() and not (tmp_path / "ran").exists()


@posix_only
def test_learn_data_stops_at_a_missing_java_side_before_it_learns(tmp_path, monkeypatch, capsys):
    monkeypatch.delenv(mtheory.CLASSPATH_ENV, raising=False)
    monkeypatch.setenv("MEBN_LEARNING_CACHE", str(tmp_path / "cache"))
    out = tmp_path / "run"
    assert run(tables(tmp_path / "t"), out, runner=None, java=java(tmp_path)) == e2e.EXIT_INPUT
    assert "run 'mebn-learning setup-java'" in capsys.readouterr().err and not out.exists()


@posix_only
def test_e2e_stops_at_an_old_one_too(tmp_path, capsys):
    assert cycle(tmp_path / "run", classpath="old.jar", java=java(tmp_path)) == e2e.EXIT_INPUT
    assert mtheory.OLD_JAVA_SIDE in capsys.readouterr().err and not (tmp_path / "run").exists()


@posix_only
def test_a_class_path_without_the_java_side_says_what_java_said(tmp_path):
    err = "Picked up JAVA_TOOL_OPTIONS: -Da=b\nError: Could not find or load main class unbbayes.learning.mebn.Main"
    with pytest.raises(mtheory.JavaSideError, match=r"start \(Could not find or load main class .*setup-java"):
        mtheory.check_java_side("no.jar", java(tmp_path, says="", code=1, err=err))


@posix_only
def test_a_java_side_that_never_answers(tmp_path, monkeypatch):
    monkeypatch.setattr(mtheory, "JAVA_ANSWERS_WITHIN", 0.2)
    with pytest.raises(mtheory.JavaSideError, match="did not answer"):
        mtheory.check_java_side("x.jar", str(_script(tmp_path / "java", "exec sleep 60\n")))


@posix_only
def test_export_and_query_say_it_when_they_need_what_an_old_one_cant_do(tmp_path, capfd):
    (tmp_path / "labels.json").write_text("{}")
    old = ["--classpath", "old.jar", "--java", java(tmp_path)]
    mapping = ["--mapping", str(tmp_path / "m.json")]
    query = ["query", "m.ubf", "f.json", "--node", "A", "--entity", "E", "--out", str(tmp_path / "o.json")]
    for argv in (["export", "t.json", "o.ubf", "--data", str(tmp_path), *mapping], [*query, *mapping]):
        assert cli.main([*argv, *old]) == 1
        assert mtheory.OLD_JAVA_SIDE in capfd.readouterr().err and not (tmp_path / "ran").exists()
    assert cli.main(["export", "t.json", "o.ubf", *old]) == 0 and (tmp_path / "ran").exists()  # it can do this


# --- going on with another Java side ---------------------------------------------------------------------------------


@pytest.fixture
def side(monkeypatch):
    """The Java side of the runs, by its fingerprint; a run then has no ``runner`` of its own."""
    now = {"sha": "a" * 64, "learndata": exported, "e2e": FakeJava()}
    for module in (learndata, e2e):
        monkeypatch.setattr(module, "java_side_sha256", lambda *a: now["sha"])
    monkeypatch.setattr(learndata, "java_runner", lambda *a: now["learndata"])
    monkeypatch.setattr(e2e, "java_runner", lambda *a: now["e2e"])
    return now


def failing(*a) -> int:
    return 2


def kept(out: Path) -> list[str]:
    events = [json.loads(x) for x in (out / "events.jsonl").read_text().splitlines()]
    last = max(i for i, e in enumerate(events) if e.get("step") == "check" and e["state"] == "running")
    return [e["step"] for e in events[last:] if e.get("state") == "kept" and e["step"] != "estimate"]


def test_after_a_failed_export_a_new_java_side_goes_on(tmp_path, side, capsys):
    source, out, other = tables(tmp_path / "t"), tmp_path / "run", tmp_path / "other"
    side["learndata"] = failing
    assert run(source, out, runner=None) == e2e.EXIT_STEP
    side.update(sha="b" * 64, learndata=exported)
    capsys.readouterr()
    assert run(source, out, runner=None, go_on=True) == 0
    assert kept(out) == ["import", "test", "learn"] and "done again" not in capsys.readouterr().out
    assert run(source, other, runner=None) == 0
    assert results(out) == results(other)  # the same bytes as a run that had the new one from the start
    assert json.loads((out / "state.json").read_text())["record"]["java_side"] == "b" * 64


def test_a_finished_export_is_done_again_alone_and_the_run_says_so(tmp_path, side, capsys):
    source, out = tables(tmp_path / "t"), tmp_path / "run"
    assert run(source, out, runner=None) == 0
    before, calls = _files(out), []

    def newer(*a) -> int:
        calls.append(a[0])
        return exported(*a)

    side.update(sha="b" * 64, learndata=failing)
    assert run(source, out, runner=None, go_on=True) == e2e.EXIT_STEP  # stopped again, and the halves are still there
    assert "The Java part has changed since the step export finished, so it is done again." in capsys.readouterr().out
    side["learndata"] = newer
    assert run(source, out, runner=None, go_on=True) == 0
    assert calls == ["export"] and kept(out) == ["import", "test", "learn", "halves", "report"]
    after = _files(out)
    state = json.loads(after["state.json"])
    assert [s["step"] for s in state["finished"]] == list(learndata.OUTPUTS)
    old = json.loads(before["state.json"])
    old["record"]["java_side"] = "b" * 64
    assert state == old
    assert {k for k in before if before[k] != after[k]} <= {"state.json", "events.jsonl", "logs/export.log"}


def test_e2e_goes_on_before_the_sample_and_is_refused_after_it(tmp_path, side, capsys):
    out = tmp_path / "run"
    side["e2e"] = FakeJava(fail="sample")
    assert cycle(out) == e2e.EXIT_STEP
    side.update(sha="b" * 64, e2e=FakeJava(fail="export"))
    assert cycle(out, go_on=True) == e2e.EXIT_STEP and kept(out) == ["copy"]
    before = _files(out)
    side.update(sha="c" * 64, e2e=FakeJava())
    capsys.readouterr()
    assert cycle(out, go_on=True) == e2e.EXIT_INPUT and _files(out) == before
    said = capsys.readouterr().err
    assert (
        "the Java side has changed since the step 'sample' finished, and the steps after it use what it wrote" in said
    )


def test_another_seed_is_still_another_run(tmp_path, side, capsys):
    source, out = tables(tmp_path / "t"), tmp_path / "run"
    side["learndata"] = failing
    assert run(source, out, runner=None) == e2e.EXIT_STEP
    before = _files(out)
    side["sha"] = "b" * 64
    assert run(source, out, runner=None, go_on=True, seed=1) == e2e.EXIT_INPUT and _files(out) == before
    assert "settings.seed was 0, now 1" in capsys.readouterr().err


def test_an_export_that_was_edited_is_not_written_over(tmp_path, side, capsys):
    source, out = tables(tmp_path / "t"), tmp_path / "run"
    assert run(source, out, runner=None) == 0
    (out / "learned" / "learned.ubf").write_text("edited in UnBBayes")
    before = _files(out)
    side["sha"] = "b" * 64
    assert run(source, out, runner=None, go_on=True) == e2e.EXIT_INPUT and _files(out) == before
    assert "learned.ubf" in capsys.readouterr().err


# --- check-data's next command ---------------------------------------------------------------------------------------


@pytest.mark.parametrize("dates", [1, 2])
def test_the_next_command_has_the_date_when_there_are_several(tmp_path, capsys, dates):
    rows = [
        {"id": i, "Kind": "xy"[i % 2], "Late": "yn"[i % 3 == 0]}
        | {f"Day{k}": f"2024-01-{i % 28 + 1:02}" for k in range(dates)}
        for i in range(60)
    ]
    source = write(tmp_path / "t", {"T": rows}, {"T": "id"}, [])
    assert cli.main(["check-data", str(source), str(tmp_path / "check")]) == 0
    said = capsys.readouterr().out
    assert ("NEW_FOLDER --date COLUMN\n" in said) == (dates == 2)
    assert ("COLUMN is the column of dates that orders the rows: T.Day0, T.Day1. Or none" in said) == (dates == 2)
