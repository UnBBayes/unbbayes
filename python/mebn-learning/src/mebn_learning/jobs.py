"""Work done by several processes at once: columns in ``learn``, rounds and halves in ``learn-data`` (#3031).

Processes, not threads: with many parent sets most of the time is spent in Python, where only one thread runs at a time.
"""

from __future__ import annotations

import multiprocessing
import os
import signal
import threading
from collections.abc import Callable, Iterator, Sequence
from concurrent.futures import ProcessPoolExecutor, as_completed
from concurrent.futures.process import BrokenProcessPool
from contextlib import contextmanager
from typing import Self

from .progress import uninterrupted

# One thread for the matrix products of each job, or 8 jobs on 8 cores would start 64 threads. Read when numpy is loaded
_ONE_THREAD = dict.fromkeys(
    ("OMP_NUM_THREADS", "OPENBLAS_NUM_THREADS", "MKL_NUM_THREADS", "VECLIB_MAXIMUM_THREADS"), "1"
)
_shared = None  # in a process of the pool: what every piece of work needs


class ProcessEndedError(RuntimeError):
    """A process of the pool was ended from outside, most often by a system that ran out of memory."""


class Pool:
    """Runs ``work(shared, item)`` for many items, ``jobs`` at a time. With one job there is no other process.

    Each process gets its own copy of ``shared``, once. Both can be given later, with :meth:`share`. Used with ``with``: at the end no process is left, whatever happened inside.
    """

    def __init__(self, jobs: int = 1, shared=None):
        self.share(jobs, shared)
        self._executor: ProcessPoolExecutor | None = None
        self._others: set = set()  # the processes that aren't this pool's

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
        # A process started here is always known to `_stop`, because no signal gets between its start and the note of it
        with uninterrupted(), _one_thread():
            if self._executor is None:
                self._others = set(multiprocessing.active_children())
                self._executor = ProcessPoolExecutor(
                    self.jobs, multiprocessing.get_context("spawn"), _begin, (self.shared,)
                )
            waiting = {self._executor.submit(_do, work, item): i for i, item in enumerate(items)}
        for done in as_completed(waiting):
            try:
                result = done.result()
            except BrokenProcessPool as e:
                raise ProcessEndedError(
                    f"one of the {self.jobs} processes was ended from outside, perhaps because the memory ran out; "
                    "--jobs 1 needs the least"
                ) from e
            yield waiting[done], result

    def in_order(self, work: Callable, items: Sequence) -> Iterator:
        """The results in the order of the items, each as soon as it and those before it are finished."""
        early, following = {}, 0
        for i, result in self.run(work, items):
            early[i] = result
            while following in early:
                yield early.pop(following)
                following += 1

    def __exit__(self, kind, *_) -> None:
        if self._executor is None:
            return
        with uninterrupted():
            if kind is not None:  # an error or a cancel: nobody wants the results any more
                for process in set(multiprocessing.active_children()) - self._others:
                    process.kill()
            self._executor.shutdown(cancel_futures=True)
            self._executor = None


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


def _begin(shared) -> None:
    """The start of each process. Ctrl+C reaches it too, but the first process decides what happens then."""
    global _shared
    signal.signal(signal.SIGINT, signal.SIG_IGN)
    threading.Thread(target=_end_with_parent, daemon=True).start()
    _shared = shared


def _end_with_parent() -> None:
    """Without this, a process whose parent was killed would wait for work for ever."""
    multiprocessing.parent_process().join()
    os._exit(1)


def _do(work: Callable, item):
    return work(_shared, item)
