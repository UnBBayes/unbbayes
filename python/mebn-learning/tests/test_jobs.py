"""Learning with several processes: the same result, no process left, and only as many as the memory has room for."""

import json
import multiprocessing
import os
import random
import signal
import subprocess
import sys
import time
from dataclasses import replace

import numpy as np
import pytest
from test_estimate import data, linked
from test_learn_data import exported, flights, loaded

from mebn_learning import core, estimate, heldout, learndata
from mebn_learning.cli import main
from mebn_learning.dataio import write_dataset
from mebn_learning.jobs import Pool, ProcessEndedError
from mebn_learning.learn import Work, candidates, learn_theory, map_family
from mebn_learning.progress import Cancelled, cancellable


def tied():
    """The last column follows the first one, and the second is a copy of that: the best sets with one or the other tie exactly."""
    rng, names = np.random.default_rng(0), [f"T.c{i}" for i in range(6)]
    values = {n: rng.integers(0, 3, 400) for n in names}
    values[names[1]] = values[names[0]].copy()
    values[names[5]] = np.where(rng.random(400) < 0.7, values[names[0]], values[names[5]])
    schema = core.Schema(["T"], [], [core.Attr(n, "T", 3) for n in names], {})
    return schema, names, core.Skeleton({"T": 400}, {}, {}), values


DATASETS = {"tied": tied, "subclasses": lambda: data(linked(("Big", "Old")))}


class Shuffled(Pool):
    """Gives the results in another order, as processes would."""

    def run(self, work, items):
        done = list(super().run(work, items))
        random.Random(1).shuffle(done)
        yield from done


def test_the_tied_dataset_ties():
    schema, order, skel, values = tied()
    cand = candidates(schema, order, order[-1], 2, None)
    m = map_family(schema, core.Grounder(schema, skel), values, order[-1], cand, 3)
    assert (m["fs"].logml == m["fs"].logml[m["best"]]).sum() > 1


@pytest.mark.parametrize("dataset", DATASETS)
def test_the_theory_is_the_same_whichever_column_is_finished_first(dataset):
    args = DATASETS[dataset]()
    assert json.dumps(learn_theory(*args, max_parents=3, pool=Shuffled(1, Work(*args)))) == json.dumps(
        learn_theory(*args, max_parents=3)
    )


@pytest.mark.parametrize("dataset, jobs", [("tied", 2), ("tied", 8), ("subclasses", 2)])
def test_the_theory_is_the_same_byte_for_byte_with_several_jobs(dataset, jobs):
    args, seen = DATASETS[dataset](), []
    several = learn_theory(*args, max_parents=3, jobs=jobs, on_column=seen.append)
    assert json.dumps(several) == json.dumps(learn_theory(*args, max_parents=3))
    assert sorted(seen) == sorted(args[1]) and not multiprocessing.active_children()


def _all_of(tables, jobs, kind=Pool):
    data = tables.whole
    with kind(jobs, tables) as pool:
        tested = heldout.score_hidden_rows(tables, pool=pool)
        theory = learn_theory(data.schema, data.order, data.skeleton, data.values, among=tables.among, pool=pool)
        halves = learndata.count_halves(tables, tested, learndata.saved_arcs(theory), pool=pool)
        return learndata.scores(tables, tested), theory, halves, heldout.reversed_pairs(tables, pool=pool)


def test_learn_data_finds_the_same_with_several_jobs(tmp_path):
    """Also when the user left out an arc: every process has to know that."""
    tables = loaded(flights(tmp_path / "flights"))
    one = _all_of(tables, 1)
    assert one == _all_of(tables, 3) and one[2]
    child, feature = next((c, f["map"]["features"][0]) for c, f in one[1]["families"].items() if f["map"]["features"])
    links = tuple(x["fk"] for x in feature["path"])
    fewer = replace(tables, arc_choices=[heldout.ArcChoice(child, feature["attr"], links, heldout.REMOVE)])
    two = _all_of(fewer, 1)
    assert two == _all_of(fewer, 3) and two[1] != one[1]


@pytest.mark.parametrize("jobs", [None, 2])
def test_learn_data_takes_the_jobs_it_is_told(tmp_path, monkeypatch, jobs):
    """Without a number, this short work gets one. Less than a minute is short here, also on a slow computer (#3978)."""
    monkeypatch.setattr(estimate, "WORTH_SECONDS", 60.0)
    given, share = [], Pool.share
    monkeypatch.setattr(Pool, "share", lambda self, n, shared: (given.append(n), share(self, n, shared))[1])
    out = tmp_path / "run"
    limits = learndata.Limits(jobs=jobs)
    assert learndata.run(flights(tmp_path / "flights"), out, runner=exported, limits=limits) == 0
    assert given[-1] == (jobs or 1)


def test_rounds_and_halves_that_finish_out_of_order_go_to_the_right_place(tmp_path):
    tables = loaded(flights(tmp_path / "flights"))
    assert _all_of(tables, 1) == _all_of(tables, 1, Shuffled)


def _wait(shared, seconds):
    time.sleep(seconds)


def _back(shared, item):
    shared["whole"][:1] += 1  # its own copy, which it may change
    return shared


def test_every_process_gets_what_is_shared_as_it_is():
    whole = np.arange(24).reshape(4, 6)
    shared = {
        "whole": whole,
        "part": whole[:, ::2],
        "turned": whole.T,
        "none": np.zeros((0, 3)),
        "text": np.array(["a", None]),
    }
    with Pool(2, shared) as pool:
        for _, got in pool.run(_back, [0, 1]):
            assert (got.pop("whole")[1:] == whole[1:]).all()
            for name, x in got.items():
                assert np.array_equal(x, shared[name]) and x.dtype == shared[name].dtype
    assert whole[0, 0] == 0


def _fail(shared, item):
    raise KeyError(item)


def test_an_error_in_the_work_is_raised_here_with_where_it_was():
    with pytest.raises(KeyError, match="7") as e, Pool(2) as pool:
        list(pool.run(_fail, [7]))
    assert "in _fail" in e.value.__notes__[0] and not multiprocessing.active_children()


def _end(shared, item):
    os._exit(1)


def test_after_a_cancel_or_an_error_no_process_is_left():
    start = time.perf_counter()
    with pytest.raises(Cancelled), cancellable(), Pool(2) as pool:
        for _ in pool.run(_wait, [0, 60, 60]):
            signal.raise_signal(signal.SIGINT)
    assert not multiprocessing.active_children() and time.perf_counter() - start < 30


def test_a_process_that_is_ended_from_outside_is_an_error_with_advice():
    with pytest.raises(ProcessEndedError, match="--jobs 1"), Pool(2) as pool:
        list(pool.run(_end, [0]))
    assert not multiprocessing.active_children()


def _script(tmp_path, text, *, wait=60, **kw):
    """What a program printed that ran by itself, as the only one that writes temporary files in ``tmp_path / "temp"``."""
    (tmp_path / "temp").mkdir()
    (tmp_path / "script.py").write_text(text)
    path = os.pathsep.join([os.path.dirname(__file__), *filter(None, sys.path)])
    env = {**os.environ, "PYTHONPATH": path, "TMPDIR": str(tmp_path / "temp")}
    return subprocess.run(
        [sys.executable, tmp_path / "script.py"],
        env=env,
        capture_output=True,
        text=True,
        timeout=wait,
        check=False,
        **kw,
    )


posix = pytest.mark.skipif(sys.platform == "win32", reason="starts and stops processes as macOS and Linux do")

# More than fits a pipe that nobody reads
START = """
import multiprocessing, os, signal, sys
from multiprocessing import resource_tracker, util
from mebn_learning.jobs import Pool, ProcessEndedError
from mebn_learning.progress import Cancelled, cancellable
from test_jobs import _wait
SHARED = bytes(10_000_000)
"""


def test_learn_data_says_it_when_a_process_is_ended_from_outside(tmp_path, monkeypatch, capsys):
    """Code 4 and one line, not a traceback."""
    monkeypatch.setattr(heldout, "_round", _end)
    run = [flights(tmp_path / "flights"), tmp_path / "run"]
    assert learndata.run(*run, runner=exported, limits=learndata.Limits(jobs=2)) == 4
    said = capsys.readouterr().err
    assert "--jobs 1" in said and "Traceback" not in said and not multiprocessing.active_children()


KILLED = (
    START
    + """
if __name__ == "__main__":
    with Pool(2, SHARED) as pool:
        for _ in pool.run(_wait, [0, 60, 60]):
            print(*[p.pid for p in multiprocessing.active_children()], flush=True)
            os.kill(os.getpid(), signal.SIGKILL)
"""
)


@posix
def test_when_the_program_is_killed_its_processes_end_too(tmp_path):
    left = {int(x) for x in _script(tmp_path, KILLED).stdout.split()}
    assert len(left) == 2
    until = time.monotonic() + 30
    while left and time.monotonic() < until:
        time.sleep(0.05)
        for pid in list(left):
            try:
                os.kill(pid, 0)
            except ProcessLookupError:
                left.discard(pid)
    assert not left
    assert not list((tmp_path / "temp").iterdir())  # the user's data


ENDS_EARLY = (
    START
    + """
if __name__ == "__main__":
    resource_tracker.ensure_running()
    multiprocessing.set_executable("/usr/bin/false")  # every process ends before it has read anything
    try:
        with Pool(2, SHARED) as pool:
            list(pool.run(_wait, [0, 0, 0]))
    except ProcessEndedError as e:
        print(e)
"""
)


@posix
def test_a_process_that_ends_while_it_starts_is_the_same_error(tmp_path):
    done = _script(tmp_path, ENDS_EARLY)
    assert "--jobs 1" in done.stdout and not done.returncode and not done.stderr
    assert not list((tmp_path / "temp").iterdir())


LIKE_WINDOWS = ENDS_EARLY.replace(
    "    resource_tracker",
    """    from multiprocessing.connection import Connection
    close, kept = Connection.close, []
    Connection.close = lambda self: (kept.append(os.dup(self.fileno())), close(self))
    resource_tracker""",
    1,
)


@posix
def test_it_is_also_seen_while_the_program_still_has_the_other_end_of_the_pipe(tmp_path):
    """As on Windows, where the pipe of a process that ends too early never ends."""
    done = _script(tmp_path, LIKE_WINDOWS)
    assert "--jobs 1" in done.stdout and not done.returncode and not done.stderr


def test_it_is_also_seen_by_the_start_itself(monkeypatch):
    """In newer Pythons, when the process has ended before its first instructions were sent."""

    def start(self):
        raise BrokenPipeError

    monkeypatch.setattr(multiprocessing.get_context("spawn").Process, "start", start)
    with pytest.raises(ProcessEndedError, match="--jobs 1"), Pool(2) as pool:
        list(pool.run(_wait, [0]))


def _half_a_result(shared, item):
    from multiprocessing.connection import Connection

    def send(self, data, write=os.write):
        write(self._handle, bytes(data)[: len(data) // 2])
        os._exit(1)

    Connection._send = send
    return bytes(10_000)


HALF = (
    START
    + """
from test_jobs import _half_a_result
if __name__ == "__main__":
    try:
        with Pool(2, SHARED) as pool:
            list(pool.run(_half_a_result, [0]))
    except ProcessEndedError as e:
        print(e)
"""
)


@posix
def test_a_process_that_ends_in_the_middle_of_its_result_is_the_same_error(tmp_path):
    done = _script(tmp_path, HALF)
    assert "--jobs 1" in done.stdout and not done.returncode and not done.stderr


STOPPED = (
    START
    + """
if __name__ == "__main__":
    start = util.spawnv_passfds
    def started(path, args, fds):
        pid = start(path, args, fds)
        if any("multiprocessing-fork" in os.fsdecode(x) for x in args):  # not the helper that clears up after them
            os.killpg(0, signal.SIGINT)
        return pid
    util.spawnv_passfds = started
    try:
        with cancellable(), Pool(2, SHARED) as pool:
            list(pool.run(_wait, [60, 60, 60]))
    except Cancelled:
        print("cancelled", len(multiprocessing.active_children()))
"""
)


@posix
def test_ctrl_c_while_the_processes_start_stops_the_program_without_a_word_from_them(tmp_path):
    """A terminal sends Ctrl+C to all of them."""
    done = _script(tmp_path, STOPPED, start_new_session=True)
    assert (done.stdout, done.stderr, done.returncode) == ("cancelled 0\n", "", 0)
    assert not list((tmp_path / "temp").iterdir())


def test_a_process_that_ends_before_the_next_work_is_the_same_error():
    with pytest.raises(ProcessEndedError, match="--jobs 1"), Pool(2) as pool:
        with pytest.raises(ProcessEndedError):
            list(pool.run(_end, [0]))
        list(pool.run(_wait, [0]))


def _threads(shared, item):
    return [os.environ.get(x) for x in ("OMP_NUM_THREADS", "OPENBLAS_NUM_THREADS", "MKL_NUM_THREADS")]


def test_each_process_has_one_thread_for_matrix_products():
    before = dict(os.environ)
    with Pool(2) as pool:
        assert [x for _, x in pool.run(_threads, [0, 1])] == [["1"] * 3] * 2
    assert dict(os.environ) == before


THREADS = """
import hashlib, numpy as np
from mebn_learning import core
g, h = np.random.default_rng(0), hashlib.sha256()
for links in (3, 20, 41, 100):
    member = g.random((9000, links)) < 0.05
    fs = core.FamilyScores("c", [], None, [], g.normal(size=9000), member, np.ones(links), np.zeros(9000, int), [None])
    w, pip, evidence = core.posterior(fs, g.normal(size=links))
    h.update(w.tobytes() + pip.tobytes() + repr(evidence).encode())
print(h.hexdigest())
"""


def test_the_probabilities_do_not_depend_on_the_number_of_threads():
    """Each job has one thread, and learning without other processes has as many as numpy takes."""
    names = ("OMP_NUM_THREADS", "OPENBLAS_NUM_THREADS", "MKL_NUM_THREADS", "VECLIB_MAXIMUM_THREADS")
    got = {
        subprocess.run(
            [sys.executable, "-c", THREADS], env={**os.environ, **dict.fromkeys(names, n)}, stdout=-1, check=True
        ).stdout
        for n in "124"
    }
    assert len(got) == 1


# --- how many jobs ---------------------------------------------------------------------------------------------------


def shared_out(seconds, monkeypatch, cores=8, need=100, **kw):
    monkeypatch.setattr(os, "cpu_count", lambda: cores)
    est = {"max_parents": 2, "parents": {"2": {"seconds": seconds, "bytes": need}}}
    return estimate.share_out(est, 50, kw.pop("pieces", 20), **kw), est["parents"]["2"]


def test_the_memory_limit_decides_how_many_jobs_start(monkeypatch):
    jobs, e = shared_out(100.0, monkeypatch, room=1000)
    assert (jobs, e["jobs"], e["bytes"]) == (4, 4, 600) and 25 < e["seconds"] < 50
    assert shared_out(100.0, monkeypatch, room=599)[0] == 3
    assert shared_out(100.0, monkeypatch, room=599, asked=8)[0] == 3  # the user's number too
    jobs, e = shared_out(100.0, monkeypatch, room=120)
    assert (jobs, e["bytes"], e["seconds"]) == (1, 100, 100.0)  # one process: nothing is copied


def test_short_work_few_cores_and_few_columns_get_fewer_jobs(monkeypatch):
    assert shared_out(1.0, monkeypatch)[0] == 1
    assert shared_out(1.0, monkeypatch, asked=2)[0] == 2
    assert (
        shared_out(None, monkeypatch, asked=2)[0] == 1
    )  # the time wasn't measured, because the memory is over its limit
    assert shared_out(100.0, monkeypatch, cores=2)[0] == 2
    assert shared_out(100.0, monkeypatch, pieces=3)[0] == 3


def test_the_command_learns_with_the_jobs_that_it_says(tmp_path, capsys):
    write_dataset(tmp_path / "d", *data(linked()))
    for jobs in ("1", "2"):
        assert main(["learn", str(tmp_path / "d"), "--jobs", jobs, "--out", str(tmp_path / jobs)]) == 0
    assert "2 at a time" in capsys.readouterr().out
    assert (tmp_path / "1/theory.json").read_bytes() == (tmp_path / "2/theory.json").read_bytes()
    assert json.loads((tmp_path / "2/estimate.json").read_text())["parents"]["2"]["jobs"] == 2
    with pytest.raises(SystemExit):
        main(["learn", str(tmp_path / "d"), "--jobs", "0"])


@pytest.mark.parametrize("command", ["learn", "learn-data"])
def test_the_estimate_alone_counts_the_other_processes(command, tmp_path, monkeypatch, capsys):
    """With one process both numbers of parents would pass the limit of 80 minutes; with two, neither. And two need more memory."""
    real = estimate.estimate

    def hours(*args, **kw):
        est = real(*args, **kw)
        for e in est["parents"].values():
            e["seconds"] = 6000.0
        return est

    monkeypatch.setattr(estimate, "estimate", hours)
    tables = {"learn": tmp_path / "d", "learn-data": flights(tmp_path / "flights")}[command]
    if command == "learn":
        write_dataset(tables, *data(linked()))

    def said(jobs):
        args = [command, str(tables), "--estimate-only", "--jobs", str(jobs), "--limit-minutes", "80"]
        assert main([*args, "--progress", "json"]) == 0
        told = [json.loads(x) for x in capsys.readouterr().err.splitlines() if x.startswith("{")]
        return next(x["detail"] for x in told if x.get("step") == "estimate" and x["state"] == "done")

    one, two = said(1), said(2)
    assert (one["over"], one["over_with"]) == (["time"], {"2": ["time"], "3": ["time"]})
    assert (two["over"], two["over_with"]) == ([], {"2": [], "3": []})
    for k in "23":
        assert (one["parents"][k]["jobs"], two["parents"][k]["jobs"]) == (1, 2)
        assert two["parents"][k]["bytes"] > 2 * one["parents"][k]["bytes"] + estimate.PROCESS_BYTES
