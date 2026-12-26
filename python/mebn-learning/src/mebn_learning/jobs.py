"""Work done by several processes at once: columns in ``learn``, rounds and halves in ``learn-data`` (#3031).

Processes, not threads: with many parent sets most of the time is spent in Python, where only one thread runs at a time.

Not Python's own ``ProcessPoolExecutor``: its processes share one pipe for their results, and the program keeps every pipe open at both
ends. If a process is killed while it starts or in the middle of a result, the program can wait for the rest for ever. Here each process
has a pipe of its own, which ends when the process does.
"""

from __future__ import annotations

import multiprocessing
import os
import pickle
import signal
import threading
import traceback
from collections.abc import Callable, Iterator, Sequence
from contextlib import contextmanager
from multiprocessing import connection, resource_tracker
from typing import Self

from .progress import ends_with_us, uninterrupted

# One thread for the matrix products of each job, or 8 jobs on 8 cores would start 64 threads. Read when numpy is loaded
_ONE_THREAD = dict.fromkeys(
    ("OMP_NUM_THREADS", "OPENBLAS_NUM_THREADS", "MKL_NUM_THREADS", "VECLIB_MAXIMUM_THREADS"), "1"
)


class ProcessEndedError(RuntimeError):
    """A process of the pool was ended from outside, most often by a system that ran out of memory."""


class Pool:
    """Runs ``work(shared, item)`` for many items, ``jobs`` at a time. With one job there is no other process.

    Each process gets its own copy of ``shared``, once. Both can be given later, with :meth:`share`. Used with ``with``: at the end no
    process is left, whatever happened inside. The results of one :meth:`run` are all taken before the next one begins.
    """

    def __init__(self, jobs: int = 1, shared=None):
        self.share(jobs, shared)
        self._processes: dict[connection.Connection, multiprocessing.Process] = {}  # by the program's end of their pipe

    def share(self, jobs: int, shared) -> None:
        """How many jobs, and what they need: before the first work."""
        self.jobs, self.shared = max(1, jobs), shared

    def __enter__(self) -> Self:
        return self

    def run(self, work: Callable, items: Sequence) -> Iterator[tuple[int, object]]:
        """The number of each item and its result, as they are finished. The first items start first."""
        if self.jobs == 1:
            yield from ((i, work(self.shared, item)) for i, item in enumerate(items))
            return
        if not self._processes:
            self._start()
        left, working = iter(enumerate(items)), {}  # the number of the item that each process works on

        def give(pipe: connection.Connection) -> None:
            for i, item in left:
                with self._ended():
                    pipe.send((work, item))
                working[pipe] = i
                return

        for pipe in self._processes:
            give(pipe)
        while working:
            for pipe in connection.wait(list(working)):
                with self._ended():
                    good, result = pipe.recv()
                if not good:
                    raise result
                i = working.pop(pipe)
                give(pipe)
                yield i, result

    def _start(self) -> None:
        context = multiprocessing.get_context("spawn")
        # A process started here is always known to `__exit__`, because no signal gets between its start and the note of it
        with uninterrupted(), _without_ctrl_c(), _one_thread():
            for _ in range(self.jobs):
                here, there = context.Pipe()
                process = context.Process(target=_serve, args=(there,), daemon=True)
                with self._ended(BrokenPipeError):  # newer Pythons see at once that nobody reads what they send
                    process.start()
                self._processes[here] = process
                ends_with_us.add(process)
                there.close()  # on Windows the program has this end once more, until the process takes it over
        for pipe, process in self._processes.items():
            with self._ended():
                if pipe not in connection.wait([pipe, process.sentinel]):
                    raise EOFError  # only here: a process that ended before it was ready may never end its pipe
                pipe.recv()  # it is ready, so now only the process has the other end
        arrays: list[pickle.PickleBuffer] = []
        rest = pickle.dumps(self.shared, 5, buffer_callback=arrays.append)
        for pipe in self._processes:
            with self._ended():
                _send_shared(pipe, rest, [x.raw() for x in arrays])

    @contextmanager
    def _ended(self, errors=(EOFError, OSError)) -> Iterator[None]:
        """What it means when the pipe has no other end any more."""
        try:
            yield
        except errors as e:
            raise ProcessEndedError(
                f"one of the {self.jobs} processes was ended from outside, perhaps because the memory ran out; "
                "--jobs 1 needs the least"
            ) from e

    def in_order(self, work: Callable, items: Sequence) -> Iterator:
        """The results in the order of the items, each as soon as it and those before it are finished."""
        early, following = {}, 0
        for i, result in self.run(work, items):
            early[i] = result
            while following in early:
                yield early.pop(following)
                following += 1

    def __exit__(self, *_) -> None:
        """Every result has been taken, or nobody wants them any more."""
        with uninterrupted():
            for process in self._processes.values():
                ends_with_us.discard(process)
                process.kill()
            for pipe, process in self._processes.items():
                process.join()
                pipe.close()
            self._processes = {}


@contextmanager
def _without_ctrl_c() -> Iterator[None]:
    """Processes started inside never get Ctrl+C, from their first moment. Here it waits until the end. Not on Windows."""
    if not hasattr(signal, "pthread_sigmask"):
        yield
        return
    resource_tracker.ensure_running()  # it unblocks Ctrl+C when it starts, so not with the first process
    before = signal.pthread_sigmask(signal.SIG_BLOCK, {signal.SIGINT})
    try:
        yield
    finally:
        signal.pthread_sigmask(signal.SIG_SETMASK, before)


@contextmanager
def _one_thread() -> Iterator[None]:
    before = {k: os.environ.get(k) for k in _ONE_THREAD}
    os.environ.update(_ONE_THREAD)
    try:
        yield
    finally:
        for k, v in before.items():
            if v is None:
                del os.environ[k]
            else:
                os.environ[k] = v


def _send_shared(pipe: connection.Connection, rest: bytes, arrays: list[memoryview]) -> None:
    """The arrays one by one, so that neither side holds a second copy of them all."""
    pipe.send((rest, [x.nbytes for x in arrays]))
    for x in arrays:
        if x.nbytes:
            pipe.send_bytes(x)


def _received(pipe: connection.Connection):
    rest, sizes = pipe.recv()
    arrays = [bytearray(n) for n in sizes]
    for x in arrays:
        if x:
            pipe.recv_bytes_into(x)
    return pickle.loads(rest, buffers=arrays)


def _serve(pipe: connection.Connection) -> None:
    """What each process does. Ctrl+C can reach it too, but the program decides what happens then."""
    signal.signal(signal.SIGINT, signal.SIG_IGN)
    threading.Thread(target=_end_with_parent, daemon=True).start()
    try:
        pipe.send(None)  # ready
        shared = _received(pipe)
        while True:
            work, item = pipe.recv()
            try:
                answer = True, work(shared, item)
            except Exception as e:  # noqa: BLE001 (the program raises it)
                e.add_note(f"In another process:\n{traceback.format_exc()}")
                answer = False, e
            pipe.send(answer)
            del work, item, answer  # not kept while the next piece is worked on
    except (EOFError, OSError):  # the program has ended
        return


def _end_with_parent() -> None:
    """Without this, a process whose parent was killed would finish its work first."""
    multiprocessing.parent_process().join()
    os._exit(1)
