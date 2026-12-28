"""The progress events of a run (#3012): a good, a failed and a cancelled one, and a missing Java."""

from __future__ import annotations

import contextlib
import io
import json
import os
import signal
import subprocess
import sys
import time
from pathlib import Path

import numpy as np
import pytest
from test_e2e import POPULATION, SEED, VI, FakeJava

from mebn_learning import e2e, mtheory, progress
from mebn_learning.core import Attr, Schema, Skeleton
from mebn_learning.dataio import schema_to_dict

STEPS = ["check", "copy", "sample", "import", "learn", "export", "record", "compare"]
posix_only = pytest.mark.skipif(os.name != "posix", reason="a shell script stands in for Java, and signals")


def _run(out: Path, runner=None, **kw) -> tuple[int, list[dict]]:
    stream = io.StringIO()
    kw.setdefault("queries_off", True)
    code = e2e.run(VI, POPULATION, SEED, out, runner=runner, events=stream, **kw)
    return code, [json.loads(line) for line in stream.getvalue().splitlines()]


def _saved(out: Path) -> list[dict]:
    return [json.loads(line) for line in (out / "events.jsonl").read_text().splitlines()]


# a Java that has a version, and a Java side that knows the options this package needs (#3546)
ANSWERS = (
    '[ "$1" = -version ] && exit 0\nfor a; do :; done\n'
    f'[ "$a" = --help ] && echo "{" ".join(mtheory.NEW_OPTIONS)}" && exit 0\n'
)


def _script(path: Path, body: str) -> Path:
    path.write_text("#!/bin/sh\n" + body)
    path.chmod(0o755)
    return path


# --- a good run ----------------------------------------------------------------------------------------------------


def test_a_good_run_gives_each_step_running_then_done_and_ends_with_done(tmp_path):
    code, events = _run(tmp_path / "run", FakeJava())
    assert code == e2e.EXIT_OK
    assert all(e["v"] == 1 for e in events)
    assert events[-1] == {"v": 1, "event": "run", "state": "done"}
    steps = [(e["step"], e["state"]) for e in events[:-1]]
    assert steps == [(s, state) for s in STEPS for state in ("running", "done")]
    assert all(e["seconds"] >= 0 for e in events if e["state"] == "done" and e["event"] == "step")
    assert _saved(tmp_path / "run") == events  # those from before the folder existed, too


def test_a_finished_step_says_what_it_did(tmp_path):
    _, events = _run(tmp_path / "run", FakeJava())
    detail = {e["step"]: e["detail"] for e in events if "detail" in e}
    out = tmp_path / "run"
    families = json.loads((out / "learned" / "theory.json").read_text())["families"]
    counts = json.loads((out / "report.json").read_text())["structure"]["counts"]
    assert detail["sample"] == {"ground_nodes": 34, "sampled_nodes": 25}
    assert detail["import"]["columns"] == len(families) and detail["import"]["rows"] > 0
    assert detail["learn"] == {"arcs": sum(len(f["map"]["features"]) for f in families.values())}
    assert detail["compare"] == {"recovered": counts["in_both"], "of": 6}


def test_events_are_saved_but_not_shown_unless_asked(tmp_path, capsys):
    assert e2e.run(VI, POPULATION, SEED, tmp_path / "run", queries_off=True, runner=FakeJava()) == e2e.EXIT_OK
    assert capsys.readouterr().err == ""
    assert _saved(tmp_path / "run")[-1]["state"] == "done"


def test_the_events_name_no_folder(tmp_path):
    _run(tmp_path / "run", FakeJava(fail="export"))
    assert str(tmp_path) not in (tmp_path / "run" / "events.jsonl").read_text()


def test_a_reader_that_goes_away_does_not_stop_the_run(tmp_path):
    class Closed(io.StringIO):
        def write(self, s):
            raise BrokenPipeError

    code = e2e.run(VI, POPULATION, SEED, tmp_path / "run", queries_off=True, runner=FakeJava(), events=Closed())
    assert code == e2e.EXIT_OK and _saved(tmp_path / "run")[-1]["state"] == "done"


@posix_only
def test_a_finished_run_is_done_even_if_nobody_reads_its_output(tmp_path):
    """The reader of standard output is gone before the run ends, as in ``mebn-learning e2e ... | true``."""
    code = (
        "import sys; from pathlib import Path; sys.path.insert(0, sys.argv[1]); import test_e2e as t; "
        "sys.exit(t.e2e.run(t.VI, t.POPULATION, t.SEED, Path(sys.argv[2]), queries_off=True, runner=t.FakeJava()))"
    )
    read, write = os.pipe()
    os.close(read)
    argv = [sys.executable, "-c", code, str(Path(__file__).parent), str(tmp_path / "run")]
    try:
        p = subprocess.run(argv, stdout=write, stderr=subprocess.PIPE, text=True, check=False)
    finally:
        os.close(write)
    assert (p.returncode, p.stderr) == (e2e.EXIT_OK, "")
    assert _saved(tmp_path / "run")[-1] == {"v": 1, "event": "run", "state": "done"}


# --- a failed run --------------------------------------------------------------------------------------------------


def test_a_failed_step_ends_with_failed_and_names_the_step(tmp_path):
    code, events = _run(tmp_path / "run", FakeJava(fail="export"))
    assert code == e2e.EXIT_STEP
    assert events[-1] == {
        "v": 1,
        "event": "run",
        "state": "failed",
        "step": "export",
        "exit": e2e.EXIT_STEP,
        "reason": "step-failed",
    }
    assert ("export", "done") not in [(e.get("step"), e["state"]) for e in events]
    assert _saved(tmp_path / "run") == events


def test_a_bad_input_is_told_and_writes_no_folder(tmp_path):
    stream = io.StringIO()
    code = e2e.run(tmp_path / "no.ubf", POPULATION, SEED, tmp_path / "run", runner=FakeJava(), events=stream)
    last = json.loads(stream.getvalue().splitlines()[-1])
    assert (last["state"], last["step"], last["exit"], last["reason"]) == ("failed", "check", code, "bad-input")
    assert code == e2e.EXIT_INPUT and not (tmp_path / "run").exists()


def test_a_comparison_that_fails_is_a_failed_run(tmp_path, monkeypatch):
    from mebn_learning import compare

    monkeypatch.setattr(compare, "report", lambda *a, **k: compare.EXIT_WRITE)
    code, events = _run(tmp_path / "run", FakeJava())
    assert code == events[-1]["exit"] == e2e.EXIT_WRITE
    assert (events[-1]["step"], events[-1]["reason"]) == ("compare", "cannot-write")


def test_an_error_nobody_expected_still_ends_the_events(tmp_path, monkeypatch):
    def broken(*a, **k):
        raise KeyError("x")

    monkeypatch.setattr(e2e, "build_mapping", broken)
    with pytest.raises(KeyError):
        _run(tmp_path / "run", FakeJava())
    last = _saved(tmp_path / "run")[-1]
    assert (last["state"], last["step"], last["exit"], last["reason"]) == ("failed", "record", 1, "unexpected-error")


# --- no Java -------------------------------------------------------------------------------------------------------


@pytest.fixture(params=["with a class path", "with no bridge jar either"])
def classpath(request, tmp_path, monkeypatch):
    """A computer with nothing installed has no bridge jar either, and is still told about Java first."""
    monkeypatch.delenv(mtheory.CLASSPATH_ENV, raising=False)
    monkeypatch.setenv("MEBN_LEARNING_CACHE", str(tmp_path / "cache"))
    return "x.jar" if request.param == "with a class path" else None


def _without_java(tmp_path, java, classpath):
    code, events = _run(tmp_path / "run", classpath=classpath, java=java)
    assert code == e2e.EXIT_INPUT
    assert (events[-1]["state"], events[-1]["exit"], events[-1]["reason"]) == ("failed", 2, "java-not-found")
    assert not (tmp_path / "run").exists()


def test_no_java_on_the_path_is_java_not_found(tmp_path, monkeypatch, capsys, classpath):
    monkeypatch.setenv("PATH", str(tmp_path))
    _without_java(tmp_path, None, classpath)
    assert "no 'java' on the PATH" in capsys.readouterr().err


def test_a_java_option_that_names_no_file_is_java_not_found(tmp_path, capsys, classpath):
    _without_java(tmp_path, str(tmp_path / "no" / "java"), classpath)
    err = capsys.readouterr().err
    assert f"there is no Java at {tmp_path / 'no' / 'java'}" in err and "cannot write" not in err


@posix_only
def test_a_java_that_only_says_there_is_none_is_java_not_found(tmp_path, capsys, classpath):
    """macOS has a /usr/bin/java with no Java installed; it prints a message and exits with 1."""
    java = _script(tmp_path / "java", "echo 'Unable to locate a Java Runtime.' >&2\nexit 1\n")
    _without_java(tmp_path, str(java), classpath)
    assert "not a working Java" in capsys.readouterr().err


@posix_only
def test_a_java_that_never_answers_is_java_not_found(tmp_path, monkeypatch, capsys):
    monkeypatch.setattr(mtheory, "JAVA_ANSWERS_WITHIN", 0.2)
    _without_java(tmp_path, str(_script(tmp_path / "java", "exec sleep 60\n")), "x.jar")
    assert "did not answer" in capsys.readouterr().err


@posix_only
def test_no_java_side_is_another_reason(tmp_path, monkeypatch):
    monkeypatch.delenv(mtheory.CLASSPATH_ENV, raising=False)
    monkeypatch.setenv("MEBN_LEARNING_CACHE", str(tmp_path / "cache"))
    code, events = _run(tmp_path / "run", java=str(_script(tmp_path / "java", "exit 0\n")))
    assert (code, events[-1]["reason"]) == (e2e.EXIT_INPUT, "java-side-missing")


@posix_only
def test_a_damaged_bridge_jar_is_that_reason_too(tmp_path, monkeypatch, capsys):
    jar = tmp_path / "mebn-learning-bridge-9.9.9.jar"
    jar.write_text("cut short")
    (tmp_path / (jar.name + ".sha256")).write_text("0" * 64 + "\n")
    code, events = _run(tmp_path / "run", classpath=str(jar), java=str(_script(tmp_path / "java", "exit 0\n")))
    assert (code, events[-1]["reason"]) == (e2e.EXIT_INPUT, "java-side-missing")
    assert "does not match" in capsys.readouterr().err


@posix_only
def test_export_says_there_is_no_java_there(tmp_path, capsys):
    from mebn_learning import cli

    assert cli.main(["export", "t.json", "o.ubf", "--classpath", "x.jar", "--java", str(tmp_path / "no")]) == 1
    assert "there is no Java at" in capsys.readouterr().err


# --- a cancelled run -----------------------------------------------------------------------------------------------


@posix_only
@pytest.mark.parametrize("sig", [signal.SIGTERM, signal.SIGINT])
def test_a_cancelled_run_ends_with_cancelled_keeps_what_is_finished_and_stops_java(tmp_path, sig):
    pid_file = tmp_path / "pid"
    java = _script(tmp_path / "java", f'{ANSWERS}echo $$ > "{pid_file}"\nexec sleep 60\n')
    out = tmp_path / "run"
    argv = ["e2e", "--mtheory", str(VI), "--population", str(POPULATION), "--seed", str(SEED), "--out", str(out)]
    argv += ["--classpath", "x.jar", "--java", str(java), "--progress", "json"]
    p = subprocess.Popen(
        [sys.executable, "-c", "import sys; from mebn_learning.cli import main; sys.exit(main(sys.argv[1:]))", *argv],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
    )
    try:
        deadline = time.monotonic() + 30
        while not (pid_file.is_file() and pid_file.read_text().strip()):
            assert p.poll() is None and time.monotonic() < deadline, p.communicate()[1] if p.poll() is not None else ""
            time.sleep(0.02)
        p.send_signal(sig)
        _, err = p.communicate(timeout=30)
    finally:
        p.kill()
    assert p.returncode == e2e.EXIT_CANCELLED
    last = json.loads(err.splitlines()[-1])
    assert last == {"v": 1, "event": "run", "state": "cancelled", "step": "sample"}
    assert _saved(out)[-1] == last
    assert (out / "original.ubf").is_file()
    with pytest.raises(ProcessLookupError):
        os.kill(int(pid_file.read_text()), 0)


def _check(java: str, tmp_path):
    mtheory.check_java(java)


def _check_side(java: str, tmp_path):
    mtheory.check_java_side("x.jar", java)


def _step(java: str, tmp_path):
    with pytest.MonkeyPatch.context() as m:
        m.setattr(mtheory, "check_java", lambda java: None)
        m.setattr(mtheory, "check_java_side", lambda classpath, java: None)
        run = e2e.java_runner("x.jar", java)
    run("sample", [], mtheory.MAIN_CLASS, tmp_path / "logs" / "sample.log")


def _question(java: str, tmp_path):
    from mebn_learning import compare

    compare.headless_runner("x.jar", java)(tmp_path / "model.ubf", {})


@posix_only
@pytest.mark.parametrize("sig", [signal.SIGTERM, signal.SIGINT])
@pytest.mark.parametrize("start", [_check, _check_side, _step, _question])
def test_a_cancel_while_java_is_being_started_stops_it_too(tmp_path, monkeypatch, start, sig):
    """#3416: the signal comes when Java runs already and ``Popen`` hasn't returned, so nobody holds the process yet."""
    started = []

    class Popen(subprocess.Popen):
        def __init__(self, *args, **kwargs):
            super().__init__(*args, **kwargs)
            started.append(self.pid)
            os.kill(os.getpid(), sig)
            time.sleep(0.05)

    java = str(_script(tmp_path / "java", "exec sleep 60\n"))
    monkeypatch.setattr(subprocess, "Popen", Popen)
    try:
        with pytest.raises(progress.Cancelled), progress.cancellable():
            start(java, tmp_path)
        assert len(started) == 1
        with pytest.raises(ProcessLookupError):
            os.kill(started[0], 0)
    finally:
        for pid in started:
            with contextlib.suppress(ProcessLookupError):
                os.kill(pid, signal.SIGKILL)


def _ask(tmp_path):
    from mebn_learning.dataio import write_dataset

    schema = Schema(["T"], [], [Attr("Kind", "T", 2)])
    write_dataset(tmp_path / "data", schema, ["Kind"], Skeleton({"T": 2}, {}), {"Kind": np.array([0, 1])})
    learned = {"map": {"features": [], "gate": None, "table": [[0.5, 0.5]]}}
    theory = {"schema": schema_to_dict(schema, ["Kind"]), "families": {"Kind": learned}}
    (tmp_path / "theory.json").write_text(json.dumps(theory))
    return ["ask", str(tmp_path / "data"), str(tmp_path / "theory.json"), "--node", "Kind", "--row", "1"]


def _export(tmp_path):
    return ["export", "theory.json", "out.ubf"]


def _query(tmp_path):
    return ["query", "model.ubf", "findings.json", "--node", "Kind", "--entity", "Tx1"]


def _compare(tmp_path):
    assert _run(tmp_path / "run", FakeJava())[0] == e2e.EXIT_OK
    return ["compare", str(tmp_path / "run")]


@posix_only
@pytest.mark.parametrize("sig", [signal.SIGTERM, signal.SIGINT])
@pytest.mark.parametrize("command", [_ask, _export, _query, _compare])
def test_a_command_that_is_asked_to_stop_stops_its_java(tmp_path, command, sig):
    """#3463: also the commands with no progress. Java used to go on after a SIGTERM."""
    pid_file, out = tmp_path / "pid", tmp_path / "answer.json"
    java = _script(tmp_path / "java", f'{ANSWERS}echo $$ > "{pid_file}"\nexec sleep 60\n')
    argv = [*command(tmp_path), "--classpath", "x.jar", "--java", str(java)]
    argv += ["--out", str(out)] if command in (_ask, _query) else []
    p = subprocess.Popen(
        [sys.executable, "-c", "import sys; from mebn_learning.cli import main; sys.exit(main(sys.argv[1:]))", *argv],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
    )
    pid = None
    try:
        deadline = time.monotonic() + 30
        while not (pid_file.is_file() and pid_file.read_text().strip()):
            assert p.poll() is None and time.monotonic() < deadline, p.communicate()[1] if p.poll() is not None else ""
            time.sleep(0.02)
        pid = int(pid_file.read_text())
        p.send_signal(sig)
        code = p.wait(timeout=30)
        with pytest.raises(ProcessLookupError):
            os.kill(pid, 0)
        assert (code, p.stderr.read()) == (e2e.EXIT_CANCELLED, "mebn-learning: cancelled\n")
        assert not out.exists()
    finally:
        p.kill()
        if pid is not None:
            with contextlib.suppress(ProcessLookupError):
                os.kill(pid, signal.SIGKILL)
        p.communicate()


@posix_only
def test_a_cancel_while_an_answer_is_written_leaves_no_file(tmp_path, monkeypatch):
    from mebn_learning import ask

    argv = _ask(tmp_path)
    out = tmp_path / "answer.json"
    answer = {"built": True, "states": ["s0", "s1"], "exact": [0.5, 0.5], "warnings": []}
    monkeypatch.setattr(ask, "engine", lambda *a: lambda world, attr, entity: answer)
    write = Path.write_text

    def cut_short(self, text, **kw):
        write(self, text[:5], **kw)
        os.kill(os.getpid(), signal.SIGTERM)
        time.sleep(0.05)

    monkeypatch.setattr(Path, "write_text", cut_short)
    from mebn_learning.cli import main

    with progress.cancellable(), contextlib.suppress(progress.Cancelled):  # so that no signal can end the tests
        assert main([*argv, "--out", str(out)]) == e2e.EXIT_CANCELLED
    assert not out.exists()


@posix_only
def test_a_cancel_just_after_the_time_limit_stops_the_program_too(tmp_path, monkeypatch):
    """#3463: the limit has passed, and the signal comes before the clean-up has begun."""
    started, later = [], progress._Cancel.later

    class Popen(subprocess.Popen):
        def __init__(self, *args, **kwargs):
            super().__init__(*args, **kwargs)
            started.append(self.pid)

    def signal_first(self):
        if started:
            os.kill(os.getpid(), signal.SIGTERM)
            time.sleep(0.05)
        return later(self)

    monkeypatch.setattr(subprocess, "Popen", Popen)
    monkeypatch.setattr(progress._Cancel, "later", signal_first)
    try:
        with pytest.raises(progress.Cancelled), progress.cancellable():
            progress.run_program([str(_script(tmp_path / "java", "exec sleep 60\n"))], timeout=0.1)
        with pytest.raises(ProcessLookupError):
            os.kill(started[0], 0)
    finally:
        for pid in started:
            with contextlib.suppress(ProcessLookupError):
                os.kill(pid, signal.SIGKILL)


def test_the_signal_handlers_are_put_back():
    before = signal.getsignal(signal.SIGTERM), signal.getsignal(signal.SIGINT)
    with progress.cancellable():
        assert signal.getsignal(signal.SIGTERM) is not before[0]
    assert (signal.getsignal(signal.SIGTERM), signal.getsignal(signal.SIGINT)) == before


# --- report.json ---------------------------------------------------------------------------------------------------


def test_the_report_names_the_arcs_that_cannot_be_learned(tmp_path):
    _run(tmp_path / "run", FakeJava())
    s = json.loads((tmp_path / "run" / "report.json").read_text())["structure"]
    assert [(a["child"], a["parent"], a["arc"]) for a in s["unstated_arcs"]] == [
        ("MTI", "Speed", "MTI(rpt, t) <- Speed(obj, t)"),
        ("Speed", "Speed", "Speed(obj, t) <- Speed(obj, tPrev)"),
    ]
    assert s["unstated_arcs"][1]["reason"] == "on its own instances (A2)"
    assert [a["code"] for a in s["unstated_arcs"]] == ["several-chains", "own-instances"]
    assert len(s["unstated_arcs"]) == s["repair_effort"]["unstated_arcs"]


def test_the_summary_averages_what_was_compared_and_counts_what_was_not():
    from mebn_learning import compare

    params = {"A": {"tv_mean": 0.1}, "B": {"tv_mean": 0.3}, "C": {"tv_mean": None}, "D": {"no_learned_node": True}}
    questions = {"q1": {"tv": 0.25}, "q2": {"learned": {"error": {"code": "X"}}}}
    assert compare.summary(params, questions) == {
        "parameters": {"attributes": 2, "not_compared": 2, "tv_mean": pytest.approx(0.2), "tv_worst": 0.3},
        "queries": {"questions": 1, "not_compared": 1, "tv_mean": 0.25, "tv_worst": 0.25},
    }
    assert compare.summary({}, {})["queries"] == {
        "questions": 0,
        "not_compared": 0,
        "tv_mean": None,
        "tv_worst": None,
    }


def test_each_question_is_counted_before_it_is_asked():
    from types import SimpleNamespace

    from mebn_learning import compare

    q = {"question": {"node": "A", "arguments": ["a"]}}
    run = SimpleNamespace(folder=Path("."), mapping={}, links=None, queries=[{"id": "q1", **q}, {"id": "q2", **q}])
    seen = []
    compare.queries(run, lambda model, call: {"error": {"code": "X"}}, lambda k, n: seen.append((k, n)))
    assert seen == [(1, 2), (2, 2)]
