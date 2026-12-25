"""Progress events of a run (#3012): one JSON object a line, for a window or another program that follows it.

Each event has ``"v": 1``. A step gives ``running`` (again, with a ``detail``, when it can say how far it is) and then
``done``; a step that a continued run took over gives only ``kept`` (#3153). The last event is about the run: ``done``, ``failed`` (with the step, the exit code and a reason) or
``cancelled``. Events go to a stream, if one is given, and to ``events.jsonl`` in the run folder once that exists. A run
with no last event was killed. No event holds a path or a message, since a run folder is made to be shared (#2712).
See docs/events.md.
"""

from __future__ import annotations

import _thread
import json
import os
import signal
import subprocess
import sys
import threading
import time
from collections.abc import Iterator, Sequence
from contextlib import contextmanager, suppress
from pathlib import Path
from typing import TextIO

VERSION = 1
EVENTS_FILE = "events.jsonl"

# Why a run failed: a fixed list, so that a program can choose its words and what to offer.
JAVA_NOT_FOUND = "java-not-found"
JAVA_SIDE_MISSING = "java-side-missing"
BAD_INPUT = "bad-input"
CANNOT_WRITE = "cannot-write"
CANNOT_CONTINUE = "cannot-continue"
STEP_FAILED = "step-failed"
OVER_LIMIT = "over-limit"
UNEXPECTED = "unexpected-error"


class Cancelled(BaseException):
    """The run was asked to stop. Not an ``Exception``, so that no step's own handler takes it for a failure."""


class Progress:
    """Writes the events of one run. A reader that goes away never stops the run."""

    def __init__(self, stream: TextIO | None = None):
        self._stream = stream
        self._file: Path | None = None
        self._waiting: list[str] = []  # events from before the run folder exists
        self.step_name: str | None = None

    def save_in(self, folder: Path, continued: bool = False) -> None:
        """From now on the events are saved in ``folder`` too, with the ones there have been. ``continued``: after those of
        the run that stopped there, and an event says so. Raises ``OSError``."""
        path = Path(folder) / EVENTS_FILE
        before = path.read_bytes() if continued and path.is_file() else b""
        with open(path, "ab" if continued else "wb") as fh:
            if before and not before.endswith(b"\n"):  # the program was killed while it wrote a line
                fh.write(b"\n")
            fh.write("".join(self._waiting).encode())
        self._file, self._waiting = path, []
        if continued:
            self._emit({"event": "run", "state": "continued"})

    @contextmanager
    def step(self, name: str) -> Iterator[dict]:
        """A step: ``running`` on entry and, if nothing is raised, ``done`` with its seconds and what the block put in
        the dictionary it gets."""
        self.step_name = name
        self._step("running")
        t, detail = time.perf_counter(), {}
        yield detail
        self._step("done", seconds=round(time.perf_counter() - t, 3), **({"detail": detail} if detail else {}))

    def kept(self, name: str, detail: dict) -> None:
        """A step that was finished before the run was continued, with what it said then."""
        self.step_name = name
        self._step("kept", **({"detail": detail} if detail else {}))

    def update(self, **detail) -> None:
        """How far the current step is, such as ``question=3, of=5``."""
        self._step("running", detail=detail)

    def done(self) -> None:
        self._emit({"event": "run", "state": "done"})

    def failed(self, exit_code: int, reason: str) -> None:
        self._emit({"event": "run", "state": "failed", "step": self.step_name, "exit": exit_code, "reason": reason})

    def cancelled(self) -> None:
        self._emit({"event": "run", "state": "cancelled", "step": self.step_name})

    def _step(self, state: str, **more) -> None:
        self._emit({"event": "step", "step": self.step_name, "state": state, **more})

    def _emit(self, event: dict) -> None:
        line = json.dumps({"v": VERSION, **event}) + "\n"
        if self._file is None:
            self._waiting.append(line)
        else:
            try:
                with open(self._file, "a", encoding="utf-8") as fh:
                    fh.write(line)
            except OSError as e:
                print(f"mebn-learning: warning: cannot write {self._file}: {e}", file=sys.stderr)
        if self._stream is not None:
            try:
                self._stream.write(line)
                self._stream.flush()
            except (OSError, ValueError):  # the reader closed its end
                self._stream = None


@contextmanager
def cancellable() -> Iterator[None]:
    """Inside, Ctrl+C and a request to end the process (SIGTERM) raise :class:`Cancelled`, once: a second signal does
    not interrupt the clean-up. Only the main thread can do this; in another one nothing changes."""
    if threading.current_thread() is not threading.main_thread():
        yield
        return
    global _cancel
    outer, _cancel = _cancel, _Cancel()
    before = {s: signal.signal(s, _cancel.asked) for s in _SIGNALS}
    try:
        yield
    finally:
        for s, handler in before.items():
            signal.signal(s, handler if handler is not None else signal.SIG_DFL)
        _cancel = outer


_SIGNALS = (signal.SIGINT, signal.SIGTERM)


class _Cancel:
    """What a :func:`cancellable` block does with a signal: stop at once, or note it while :meth:`later` is on."""

    def __init__(self):
        self._later = self._noted = False

    def asked(self, signum=None, frame=None) -> None:
        if self._later:
            self._noted = True
            return
        for s in _SIGNALS:
            signal.signal(s, signal.SIG_IGN)
        raise Cancelled

    @contextmanager
    def later(self) -> Iterator[None]:
        """A signal inside raises :class:`Cancelled` at the end, not in the middle."""
        self._later = True
        try:
            yield
        finally:
            self._later = False
            if self._noted:
                self._noted = False
                self.asked()


_cancel: _Cancel | None = None  # of the block that the main thread is in


@contextmanager
def uninterrupted() -> Iterator[None]:
    """A cancel asked for inside comes at the end. Outside :func:`cancellable`, or in another thread, nothing changes."""
    if _cancel is None or threading.current_thread() is not threading.main_thread():
        yield
        return
    with _cancel.later():
        yield


def run_program(cmd: Sequence[str], timeout: float | None = None, **kwargs) -> subprocess.CompletedProcess:
    """``subprocess.run(cmd, check=False)`` that a cancel can't leave running (#3416). ``subprocess.run`` stops the program
    only once ``Popen`` has returned: a signal just before that raises :class:`Cancelled` while the program runs already and
    nobody holds it. Every program started inside :func:`cancellable` is started with this. Elsewhere it is ``subprocess.run``."""
    cancel = _cancel or (_Cancel() if _with_starter else None)
    if cancel is None or threading.current_thread() is not threading.main_thread():
        return subprocess.run(cmd, timeout=timeout, check=False, **kwargs)
    if kwargs.pop("capture_output", False):
        kwargs |= {"stdout": subprocess.PIPE, "stderr": subprocess.PIPE}
    process = None

    def stop() -> None:
        if process is not None:
            with process:  # which closes its pipes and waits for its end
                process.kill()

    try:
        try:
            with cancel.later():
                process = subprocess.Popen(cmd, **kwargs)
                ends_with_us.add(process)
            out, err = process.communicate(timeout=timeout)
        except Exception:  # the time limit
            with cancel.later():
                stop()
            raise
    except (
        Cancelled
    ):  # also one that came just before that clean-up. No second one can come: the first turns signals off
        stop()
        raise
    finally:
        ends_with_us.discard(process)
    return subprocess.CompletedProcess(cmd, process.returncode, out, err)


# --- the end of the program that started this one (#3994)

ENDS_WITH_INPUT = "MEBN_LEARNING_ENDS_WITH_INPUT"
GRACE_SECONDS = 5  # as long as UnBBayes waits after its Cancel
EXIT_WITHOUT_STARTER = 130  # nobody reads it; the same as after a cancel

_with_starter = False
ends_with_us: set = set()  # the processes the main thread may be waiting for; each has a `kill`


def end_with_starter() -> None:
    """If ``MEBN_LEARNING_ENDS_WITH_INPUT`` is 1, stop as after a cancel once the standard input ends.

    UnBBayes sets it and keeps the input open. When it is ended by force, the system closes the input: that works on every
    system, also through a launcher such as uv's. The number of the parent process would be the launcher's. Without the
    variable nothing changes, so a run in a terminal, in the background or behind a pipe never stops for this reason."""
    global _with_starter
    if os.environ.pop(ENDS_WITH_INPUT, None) != "1":  # taken out, so no program started here gets it
        return
    try:
        sign = os.dup(0)
    except OSError:  # there is no input
        return
    # The input goes to the watcher alone. Every program started here gets an empty one: on Windows, a program whose input is
    # being read by another one can wait for it when it starts
    empty = os.open(os.devnull, os.O_RDWR)
    os.dup2(empty, 0)
    os.close(empty)
    _with_starter = True
    threading.Thread(target=_stop_after, args=(sign,), name="end with starter", daemon=True).start()


def _stop_after(sign: int) -> None:
    try:
        while os.read(sign, 1024):
            pass
    except OSError:  # Windows can say it like this
        pass
    empty = os.open(os.devnull, os.O_RDWR)
    for output in (1, 2):  # nobody reads them any more, and a message must not end the clean-up
        os.dup2(empty, output)
    asked, until = False, time.monotonic() + GRACE_SECONDS
    while time.monotonic() < until:  # if the main thread ends the program meanwhile, this thread ends with it
        if not asked and _cancel is not None:
            _ask_main_thread()
            asked = True
        _end_running()  # after it was asked, or its end would look like a failure
        time.sleep(0.05)
    _end_running()
    os._exit(EXIT_WITHOUT_STARTER)


def _ask_main_thread() -> None:
    if hasattr(signal, "pthread_kill"):  # sent to that thread, it also ends its waiting
        signal.pthread_kill(threading.main_thread().ident, signal.SIGTERM)
    else:  # Windows: the thread sees it when it stops waiting for what `_end_running` ends
        _thread.interrupt_main(signal.SIGTERM)


def _end_running() -> None:
    for process in list(ends_with_us):
        with suppress(OSError, ValueError):  # it has ended, or the main thread has just closed it
            process.kill()
