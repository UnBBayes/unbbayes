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
from test_learn_data import flights, loaded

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


def _all_of(tables, jobs):
    data = tables.whole
    with Pool(jobs, tables) as pool:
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


def _wait(shared, seconds):
    time.sleep(seconds)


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


KILLED = """
import multiprocessing, os, signal, sys
from mebn_learning.jobs import Pool
from test_jobs import _wait
if __name__ == "__main__":
    with Pool(2) as pool:
        for _ in pool.run(_wait, [0, 60, 60]):
            print(*[p.pid for p in multiprocessing.active_children()], flush=True)
            os.kill(os.getpid(), signal.SIGKILL)
"""


@pytest.mark.skipif(sys.platform == "win32", reason="looks for the processes with a signal")
def test_when_the_program_is_killed_its_processes_end_too(tmp_path):
    (tmp_path / "killed.py").write_text(KILLED)
    env = {**os.environ, "PYTHONPATH": os.pathsep.join([os.path.dirname(__file__), *filter(None, sys.path)])}
    out = subprocess.run(
        [sys.executable, tmp_path / "killed.py"], env=env, stdout=subprocess.PIPE, text=True, check=False
    ).stdout
    left = {int(x) for x in out.split()}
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
