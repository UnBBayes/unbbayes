"""UnBBayes is ended by force while mebn-learning works for it (#3994): the program stops too, as after a cancel."""

from __future__ import annotations

import contextlib
import json
import multiprocessing
import os
import signal
import subprocess
import sys
import time
from pathlib import Path

import pytest
from test_e2e import POPULATION, SEED, VI, FakeJava
from test_progress import ANSWERS, _saved, _script

from mebn_learning import e2e, progress
from mebn_learning.progress import ENDS_WITH_INPUT, GRACE_SECONDS

posix_only = pytest.mark.skipif(os.name != "posix", reason="a shell script stands in for Java")

# Starts a program as UnBBayes does, says its number and waits. argv: what the variable is set to, and the program
STARTER = """
import os, subprocess, sys, time
env = {k: v for k, v in os.environ.items() if k != "MEBN_LEARNING_ENDS_WITH_INPUT"}
if sys.argv[1]:
    env["MEBN_LEARNING_ENDS_WITH_INPUT"] = sys.argv[1]
p = subprocess.Popen(sys.argv[2:], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, env=env)
print(p.pid, flush=True)
time.sleep(120)
"""

# mebn-learning with a command that does what a test needs. argv: the work, a folder, the command
PROGRAM = """
import json, os, subprocess, sys, time
from pathlib import Path

from mebn_learning import cli
from mebn_learning.jobs import Pool
from mebn_learning.progress import run_program

def busy(folder, item):
    (folder / f"at-work-{item}").write_text(str(os.getpid()))
    while True:
        pass

def work(what, folder):
    if what == "alone":
        busy(folder, 0)
    if what == "several":
        with Pool(2, folder) as pool:
            list(pool.run(busy, range(2)))
    if what == "deaf":  # outside `cancellable`, and it takes every exception
        (folder / "at-work-0").write_text(str(os.getpid()))
        time.sleep(120)
    if what == "short":
        (folder / "at-work-0").write_text(str(os.getpid()))
        time.sleep(1.5)
        (folder / "result").write_text("complete")
    if what == "child":
        code = "import json, os, sys; print(json.dumps([sys.stdin.read(), os.environ.get('MEBN_LEARNING_ENDS_WITH_INPUT')]))"
        said = [run_program([sys.executable, "-c", code], capture_output=True, text=True, timeout=30).stdout]
        said.append(subprocess.run([sys.executable, "-c", code], capture_output=True, text=True, timeout=30).stdout)
        (folder / "result").write_text(json.dumps([json.loads(x) for x in said]))
    return 0

if __name__ == "__main__":
    what, folder = sys.argv[1], Path(sys.argv[2])
    cli._run_command = lambda args: work(what, folder)
    sys.exit(cli.main(sys.argv[3:]))
"""
CANCELLABLE, NOT_CANCELLABLE = ["export", "theory.json", "out.ubf"], ["datasets", "x"]


def _alive(pid: int) -> bool:
    if os.name == "nt":
        listed = subprocess.run(
            ["tasklist", "/FI", f"PID eq {pid}", "/NH"], capture_output=True, text=True, check=False
        )
        return str(pid) in listed.stdout
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return False
    # a process that has ended stays in the list until its parent asks for it; in a container nobody may do that
    state = subprocess.run(["ps", "-o", "stat=", "-p", str(pid)], capture_output=True, text=True, check=False).stdout
    return bool(state.strip()) and not state.strip().startswith("Z")


def _until(true, seconds: float) -> bool:
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if true():
            return True
        time.sleep(0.05)
    return true()


def _number(file: Path) -> int:
    assert _until(lambda: file.is_file() and file.read_text().strip(), 60), f"no {file.name}"
    return int(file.read_text())


@contextlib.contextmanager
def _started(command: list, variable: str = "1"):
    """The starter and the number of its program. At the end nothing is left, whatever the program does."""
    starter = subprocess.Popen(
        [sys.executable, "-c", STARTER, variable, *map(str, command)], stdout=subprocess.PIPE, text=True
    )
    pid = int(starter.stdout.readline())
    try:
        yield starter, pid
    finally:
        starter.kill()
        starter.communicate()
        with contextlib.suppress(OSError):
            os.kill(pid, signal.SIGTERM if os.name == "nt" else signal.SIGKILL)


def _program(tmp_path: Path, what: str, command: list[str]) -> list:
    file = tmp_path / "program.py"
    file.write_text(PROGRAM)
    return [sys.executable, file, what, tmp_path, *command]


@posix_only
def test_a_run_that_waits_for_java_stops_with_it_and_can_go_on(tmp_path):
    java = _script(tmp_path / "java", f'{ANSWERS}echo $$ > "{tmp_path / "java-pid"}"\nexec sleep 120\n')
    out = tmp_path / "run"
    argv = ["e2e", "--mtheory", VI, "--population", POPULATION, "--seed", SEED, "--out", out, "--no-queries"]
    argv += ["--classpath", "x.jar", "--java", java, "--progress", "json"]
    main = "import sys; from mebn_learning.cli import main; sys.exit(main(sys.argv[1:]))"
    with _started([sys.executable, "-c", main, *argv]) as (starter, pid):
        its_java = _number(tmp_path / "java-pid")
        starter.kill()
        assert _until(lambda: not _alive(pid) and not _alive(its_java), GRACE_SECONDS - 1), (
            "it stops at once, not by force"
        )
    assert _saved(out)[-1] == {"v": 1, "event": "run", "state": "cancelled", "step": "sample"}

    assert e2e.run(VI, POPULATION, SEED, out, runner=FakeJava(), queries_off=True, go_on=True) == e2e.EXIT_OK
    steps = [(e.get("step"), e["state"]) for e in _saved(out)]
    assert ("copy", "kept") in steps and steps[-1] == (None, "done")


@pytest.mark.parametrize(("what", "processes"), [("alone", 1), ("several", 2)])
def test_a_run_that_is_busy_in_python_stops(tmp_path, what, processes):
    with _started(_program(tmp_path, what, CANCELLABLE)) as (starter, pid):
        workers = [_number(tmp_path / f"at-work-{i}") for i in range(processes)]
        starter.kill()
        assert _until(lambda: not any(map(_alive, [pid, *workers])), GRACE_SECONDS - 1), (
            "it stops at once, not by force"
        )


def test_a_command_that_takes_no_cancel_is_ended_by_force(tmp_path):
    with _started(_program(tmp_path, "deaf", NOT_CANCELLABLE)) as (starter, pid):
        _number(tmp_path / "at-work-0")
        starter.kill()
        assert _until(lambda: not _alive(pid), GRACE_SECONDS + 10)


def test_without_the_variable_a_run_goes_on_when_its_starter_is_gone(tmp_path):
    """A terminal that is closed, or a program that started it and doesn't know the variable."""
    with _started(_program(tmp_path, "short", CANCELLABLE), variable="") as (starter, _):
        _number(tmp_path / "at-work-0")
        starter.kill()
        assert _until((tmp_path / "result").is_file, 30)


def test_without_the_variable_a_run_goes_on_when_its_input_ends(tmp_path):
    """``echo | mebn-learning ...``, or a run in the background."""
    env = {k: v for k, v in os.environ.items() if k != ENDS_WITH_INPUT}
    done = subprocess.run(
        _program(tmp_path, "short", CANCELLABLE), input="\n", text=True, env=env, timeout=60, check=False
    )
    assert (done.returncode, (tmp_path / "result").read_text()) == (0, "complete")


def test_programs_that_it_starts_get_an_empty_input_and_no_variable(tmp_path):
    with _started(_program(tmp_path, "child", NOT_CANCELLABLE)):
        assert _until((tmp_path / "result").is_file, 60)
        assert _until(lambda: (tmp_path / "result").read_text() != "", 5)
        assert json.loads((tmp_path / "result").read_text()) == [["", None], ["", None]]


def test_a_process_that_was_just_closed_does_not_keep_the_others_running(monkeypatch):
    """The main thread closes a pool's process while the watcher ends them all: `kill` raises a ValueError then."""
    closed = multiprocessing.get_context("spawn").Process(target=int)
    closed.close()
    with pytest.raises(ValueError):
        closed.kill()
    with subprocess.Popen([sys.executable, "-c", "import time; time.sleep(60)"]) as running:
        monkeypatch.setattr(progress, "ends_with_us", [closed, running])  # in this order; a set has none
        try:
            progress._end_running()
            assert running.wait(10) != 0
        finally:
            running.kill()
