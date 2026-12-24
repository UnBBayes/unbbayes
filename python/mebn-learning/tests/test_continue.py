"""A run that goes on in the folder of one that stopped (#3153), without Java: stopped at each step, killed at each step, and what is
refused. The Java steps are the fake of test_e2e.py."""

from __future__ import annotations

import io
import json
import os
import shutil
from pathlib import Path

import pytest
from test_e2e import POPULATION, SEED, VI, FakeJava

from mebn_learning import cli, e2e, progress, steps

STEPS = list(e2e.OUTPUTS)
# What differs between two runs with the same seed, continued or not.
TIMES = {"cost.json", "events.jsonl"}


def _run(out: Path, runner=None, *, seed=SEED, events=None, **kw) -> int:
    kw.setdefault("queries_off", True)
    return e2e.run(VI, POPULATION, seed, out, runner=runner or FakeJava(), events=events, **kw)


def _files(out: Path) -> dict[str, bytes]:
    return {p.relative_to(out).as_posix(): p.read_bytes() for p in sorted(out.rglob("*")) if p.is_file()}


def _results(out: Path) -> dict[str, bytes]:
    return {k: v for k, v in _files(out).items() if k not in TIMES and not k.startswith("logs/")}


def _saved(out: Path) -> list[dict]:
    return [json.loads(line) for line in (out / "events.jsonl").read_text().splitlines() if line]


class Follower(io.StringIO):
    """Gets the events of a run and does something when a step starts."""

    def __init__(self, at_start):
        super().__init__()
        self.at_start = at_start

    def write(self, line: str) -> int:
        e = json.loads(line)
        if e["event"] == "step" and e["state"] == "running" and "detail" not in e and e["step"] in STEPS:
            self.at_start(e["step"])
        return len(line)


@pytest.fixture(scope="module")
def whole(tmp_path_factory) -> tuple[Path, Path]:
    """A run without a stop, and a folder with the copies of it as it was when each step started: what a killed run leaves."""
    base = tmp_path_factory.mktemp("continue")
    out = base / "run"
    assert _run(out, events=Follower(lambda step: shutil.copytree(out, base / step))) == e2e.EXIT_OK
    return out, base


@pytest.fixture
def stopped(whole, tmp_path) -> Path:
    """The folder of a run that was killed when it began to learn."""
    return Path(shutil.copytree(whole[1] / "learn", tmp_path / "run"))


def _half_write(out: Path, step: str) -> None:
    """The step's files, begun but not finished."""
    for pattern in e2e.OUTPUTS[step]:
        path = out / pattern.replace("*", "ubf")
        if path.suffix:
            path.write_text("half")
        else:
            path.mkdir()
            (path / "schema.json").write_text("half")
            (path / "of-no-use.csv").write_text("half")


@pytest.mark.parametrize("step", STEPS)
def test_a_run_killed_in_a_step_and_continued_gives_the_same_bytes(whole, tmp_path, step):
    out = Path(shutil.copytree(whole[1] / step, tmp_path / "run"))
    _half_write(out, step)
    with open(out / "events.jsonl", "a") as fh:
        fh.write('{"v": 1, "event": "st')  # killed in the middle of a line, as Windows does
    java = FakeJava()
    assert _run(out, java, go_on=True) == e2e.EXIT_OK
    assert _results(out) == _results(whole[0])

    text = (out / "events.jsonl").read_text()
    assert text.count('"st\n') == 1  # the broken line stays, on a line of its own
    events = [json.loads(line) for line in text.splitlines() if line.endswith("}")]
    again = events[events.index({"v": 1, "event": "run", "state": "continued"}) :]
    at = STEPS.index(step)
    assert [e["step"] for e in again if e["state"] == "kept"] == STEPS[:at]
    assert [e["step"] for e in again if e["state"] == "done" and e["event"] == "step"] == ["check", *STEPS[at:]]
    assert events[-1] == {"v": 1, "event": "run", "state": "done"}
    assert [c[0] for c in java.calls] == [s for s in ("sample", "export") if STEPS.index(s) >= at]
    cost = json.loads((out / "cost.json").read_text())
    assert cost["continued"] is True and set(cost["steps"]) == set(STEPS[at:]) - {"record"}


@pytest.mark.parametrize("step", STEPS)
def test_a_run_cancelled_in_a_step_can_be_continued(whole, tmp_path, step):
    out = tmp_path / "run"

    def cancel(started):
        if started == step:
            raise progress.Cancelled

    assert _run(out, events=Follower(cancel)) == e2e.EXIT_CANCELLED
    assert _saved(out)[-1]["state"] == "cancelled"
    assert _run(out, go_on=True) == e2e.EXIT_OK
    assert _results(out) == _results(whole[0])


def test_a_failed_step_is_made_again_and_a_kept_one_says_what_it_did(whole, tmp_path):
    out, stream = tmp_path / "run", io.StringIO()
    assert _run(out, FakeJava(fail="export")) == e2e.EXIT_STEP
    assert _run(out, FakeJava(fail="export"), go_on=True) == e2e.EXIT_STEP  # as often as one likes
    assert _run(out, go_on=True, events=stream) == e2e.EXIT_OK
    assert _results(out) == _results(whole[0])
    events = [json.loads(line) for line in stream.getvalue().splitlines()]
    kept = {e["step"]: e.get("detail") for e in events if e["state"] == "kept"}
    assert kept["sample"] == {"ground_nodes": 34, "sampled_nodes": 25} and kept["copy"] is None
    assert [e["state"] for e in _saved(out) if e["event"] == "run"] == [
        "failed",
        "continued",
        "failed",
        "continued",
        "done",
    ]


def test_a_finished_run_stays_as_it_is(whole, tmp_path):
    out = Path(shutil.copytree(whole[0], tmp_path / "run"))
    java = FakeJava()
    assert _run(out, java, go_on=True) == e2e.EXIT_OK
    assert not java.calls and _results(out) == _results(whole[0])
    assert (out / "cost.json").read_bytes() == (whole[0] / "cost.json").read_bytes()


@pytest.mark.parametrize("before", ["nothing", "empty", "killed-at-once"])
def test_with_no_run_there_it_starts_from_the_beginning(whole, tmp_path, before):
    out = tmp_path / "run"
    if before != "nothing":
        out.mkdir()
    if before == "killed-at-once":
        (out / "state.json.part").write_text('{"sch')
    assert _run(out, go_on=True) == e2e.EXIT_OK
    assert _results(out) == _results(whole[0])
    assert "continued" not in (out / "events.jsonl").read_text() + (out / "cost.json").read_text()


# --- what is refused -----------------------------------------------------------------------------------------------


def _refused(out: Path, capsys, **kw) -> str:
    """The run is refused and nothing in the folder changes; returns the message."""
    before, stream, java = _files(out), io.StringIO(), FakeJava()
    assert _run(out, java, go_on=True, events=stream, **kw) == e2e.EXIT_INPUT
    assert _files(out) == before and not java.calls
    last = json.loads(stream.getvalue().splitlines()[-1])
    assert (last["state"], last["step"], last["reason"]) == ("failed", "check", "cannot-continue")
    return capsys.readouterr().err


def test_without_the_option_a_stopped_run_is_not_touched(stopped):
    before = _files(stopped)
    assert _run(stopped) == e2e.EXIT_INPUT
    assert _files(stopped) == before


def test_another_seed_or_setting_is_refused_and_named(stopped, capsys):
    assert "seed was 7, now 8" in _refused(stopped, capsys, seed=8)
    err = _refused(stopped, capsys, options=e2e.LearnOptions(max_parents=1), max_cells=5)
    assert "settings.max_parents was 2, now 1" in err and "settings.max_cells was null, now 5" in err


@pytest.mark.parametrize("name", ["VehicleIdentification.ubf", "VehicleIdentification.owl", "population.json"])
def test_another_input_is_refused_and_named(tmp_path, capsys, name):
    for f in (VI, VI.with_suffix(".owl")):
        shutil.copy(f, tmp_path)
    pop = Path(shutil.copy(POPULATION, tmp_path / "population.json"))
    ubf, out = tmp_path / VI.name, tmp_path / "run"
    assert e2e.run(ubf, pop, SEED, out, runner=FakeJava(fail="export"), queries_off=True) == e2e.EXIT_STEP
    with open(tmp_path / name, "a") as fh:
        fh.write("\n")
    before = _files(out)
    assert e2e.run(ubf, pop, SEED, out, runner=FakeJava(), queries_off=True, go_on=True) == e2e.EXIT_INPUT
    assert _files(out) == before
    key = {".ubf": "mtheory", ".owl": "owl", ".json": "population"}[Path(name).suffix]
    assert f"inputs.{key}.sha256 was" in capsys.readouterr().err


def test_another_version_is_refused(stopped, capsys, monkeypatch):
    monkeypatch.setattr(e2e, "__version__", "9.9.9")
    assert 'now "9.9.9"' in _refused(stopped, capsys)


def test_a_folder_that_is_no_run_or_an_older_one_is_refused(tmp_path, capsys):
    out = tmp_path / "run"
    out.mkdir()
    (out / "original.ubf").write_text("mine")
    assert "there is no state.json" in _refused(out, capsys)
    (out / "state.json").write_text('{"schema": "another"}')
    assert "damaged" in _refused(out, capsys)


def test_a_file_changed_since_is_never_written_over(stopped, capsys):
    (stopped / "original.ubf").write_text("edited in UnBBayes")
    shutil.rmtree(stopped / "data")  # also when an earlier step has to be made again
    assert "original.ubf" in _refused(stopped, capsys)


def test_a_step_whose_file_is_gone_is_made_again_with_those_after_it(whole, stopped):
    (stopped / "data" / "states.json").unlink()
    (stopped / "notes.txt").write_text("mine")
    java = FakeJava()
    assert _run(stopped, java, go_on=True) == e2e.EXIT_OK
    assert [c[0] for c in java.calls] == ["sample", "export"]
    assert (stopped / "notes.txt").read_text() == "mine"  # nobody's step wrote it
    (stopped / "notes.txt").unlink()
    assert _results(stopped) == _results(whole[0])


# --- the record ----------------------------------------------------------------------------------------------------


def test_the_state_names_no_folder_and_no_time(whole):
    text = (whole[0] / "state.json").read_text()
    assert str(whole[1]) not in text and str(VI.parent) not in text and "seconds" not in text
    assert [s["step"] for s in json.loads(text)["finished"]] == STEPS


def test_the_java_side_is_what_is_compared_not_java_itself(tmp_path, monkeypatch):
    monkeypatch.delenv(e2e.mtheory.CLASSPATH_ENV, raising=False)
    classes, lib = tmp_path / "classes" / "a", tmp_path / "lib"
    classes.mkdir(parents=True)
    lib.mkdir()
    (classes / "A.class").write_text("1")
    (lib / "core.jar").write_text("2")
    cp = os.pathsep.join([str(tmp_path / "classes"), str(lib / "*")])
    first = e2e.java_side_sha256(cp)
    assert first == e2e.java_side_sha256(cp)
    (lib / "core.jar").write_text("3")
    second = e2e.java_side_sha256(cp)
    (classes / "A.class").write_text("4")
    assert len({first, second, e2e.java_side_sha256(cp)}) == 3
    assert e2e.java_side_sha256(str(lib / "core.jar")) == steps.sha256_file(lib / "core.jar")
    assert len(e2e.java_side_sha256(os.pathsep.join([str(lib / "core.jar")] * 300))) == 64  # too long for a file name
    record = e2e.continue_record(VI, POPULATION, SEED, {}, first)
    assert "java" not in record and record["java_side"] == first


def test_the_command_has_the_option(tmp_path, monkeypatch):
    seen = {}
    monkeypatch.setattr(e2e, "run", lambda *a, **kw: seen.update(kw) or 0)
    argv = ["e2e", "--mtheory", "m.ubf", "--population", "p.json", "--seed", "1", "--out", str(tmp_path / "o")]
    assert cli.main(argv) == 0 and seen["go_on"] is False
    assert cli.main([*argv, "--continue"]) == 0 and seen["go_on"] is True
