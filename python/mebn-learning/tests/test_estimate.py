"""How long learning will take, said before it starts (#3030): the counts are exact, the limits ask, learning is unchanged."""

import io
import json
import random
import sys
import tracemalloc
from collections import Counter
from itertools import combinations, product

import numpy as np
import pytest

from mebn_learning import cli, core, counting, estimate, learn
from mebn_learning.cli import main
from mebn_learning.core import FK, Attr, Schema, Skeleton
from mebn_learning.counting import Scorer
from mebn_learning.dataio import read_dataset, write_dataset
from mebn_learning.estimate import Search, draw, over, searches, time_text
from mebn_learning.learn import learn_theory
from mebn_learning.progress import Cancelled


def flat():
    """One table: a column can only have the columns before it, each once."""
    names = [f"T.c{i}" for i in range(6)]
    return Schema(["T"], [], [Attr(n, "T", 2 + i % 2) for i, n in enumerate(names)], {}), names, {"T": 40}, {}


def linked(subs=()):
    """Two tables, with links of one and of many rows, and, when asked, two subclasses of the child table."""
    attrs = [Attr("P.a", "P", 3), Attr("P.b", "P", 2), Attr("C.x", "C", 2), Attr("C.y", "C", 3), Attr("P.z", "P", 2)]
    schema = Schema(["P", "C"], [FK("C.p", "C", "P")], attrs, {"C": list(subs)} if subs else {})
    return schema, [a.name for a in attrs], {"P": 12, "C": 48}, {"C.p": np.arange(48) % 12}


def data(made, seed=3):
    schema, order, n, fk = made
    rng = np.random.default_rng(seed)
    sub = {s: rng.random(n[t]) < 0.5 for t, names in schema.subs.items() for s in names}
    values = {a.name: rng.integers(0, a.r, n[a.etype]) for a in schema.attrs}
    return schema, order, Skeleton(n, fk, sub), values


SCHEMAS = {"flat": flat, "linked": linked, "subclasses": lambda: linked(("Big", "Old"))}


@pytest.fixture
def folder(tmp_path):
    schema, order, skel, values = data(linked())
    write_dataset(tmp_path / "d", schema, order, skel, values)
    return tmp_path / "d"


# --- the count


@pytest.mark.parametrize("aggregators", [None, ("VALUE", "ANY"), ("VALUE",)])
@pytest.mark.parametrize("most", [0, 1, 2, 3])
@pytest.mark.parametrize("name", SCHEMAS)
def test_the_count_is_the_number_of_sets_the_learner_scores(name, most, aggregators, monkeypatch):
    schema, order, skel, values = data(SCHEMAS[name]())
    scored = Counter()
    real = learn.score_family

    def counted(*args, **kw):
        fs = real(*args, **kw)
        scored[fs.child] = len(fs.sets)
        return fs

    monkeypatch.setattr(learn, "score_family", counted)
    learn_theory(schema, order, skel, values, max_parents=most, aggregators=aggregators)
    found = {s.column: s.up_to(most) for s in searches(schema, order, skel, aggregators=aggregators)}
    assert found == {c: scored[c] for c in order}
    est = estimate.estimate(schema, order, skel, values, max_parents=most, aggregators=aggregators)
    assert est["parents"][str(most)]["sets"] == sum(scored.values())
    assert set(est["parents"]) == {str(most), "2", "3"}


def test_the_sets_to_time_are_drawn_evenly_from_all_of_the_largest_size():
    schema, order, skel, _ = data(linked(("Big",)))
    s = next(s for s in searches(schema, order, skel) if s.column == "C.y")
    every = {
        (gi, combo, choice)
        for gi in range(1 + len(s.gates))
        for combo in combinations(range(len(s.slots)), 2)
        for choice in product(*[s.features[i] for i in combo])
    }
    rng = random.Random(1)
    drawn = Counter(draw(s, 2, rng) for _ in range(300 * len(every)))
    assert set(drawn) == every and len(every) == s.of_size(2)
    assert min(drawn.values()) > 200 and max(drawn.values()) < 400


# --- the memory


def bigger(made, times):
    """The same tables with ``times`` as many rows."""
    schema, order, n, _ = made
    n = {t: times * x for t, x in n.items()}
    rng = np.random.default_rng(5)
    return data((schema, order, n, {f.name: rng.integers(0, n[f.dst], n[f.src]) for f in schema.fks}))


@pytest.fixture
def asked_is_used(monkeypatch):
    """``tracemalloc`` counts what is asked for, and on macOS more is asked for than is used."""
    monkeypatch.setattr(counting, "SAME_SIZE", False)


@pytest.mark.parametrize("most", [2, 3])
@pytest.mark.parametrize("name", SCHEMAS)
def test_the_memory_of_a_whole_learning_grows_with_the_rows(name, most, asked_is_used):
    """What Python and numpy hold at the peak of ``learn_theory``, on tables where the rows are what counts. The process has
    more than that, because it doesn't give back all that was freed, and the formula counts it: docs/estimate.md."""
    schema, order, skel, values = bigger(SCHEMAS[name](), 1000)
    learn_theory(*data(SCHEMAS[name]()))  # what is imported once isn't learning's
    tracemalloc.start()
    learn_theory(schema, order, skel, values, max_parents=most)
    peak = tracemalloc.get_traced_memory()[1]
    tracemalloc.stop()
    said = max(estimate.memory(schema, skel, searches(schema, order, skel), most))
    assert peak < said < 3 * peak


def test_what_earlier_columns_freed_counts_for_the_later_ones():
    """The process still has it. With 100 columns and 3 parents it's more than the largest column itself needs."""
    names = [f"T.c{i}" for i in range(100)]
    schema, skel = core.Schema(["T"], [], [core.Attr(n, "T", 3) for n in names], {}), core.Skeleton({"T": 10}, {}, {})
    found = searches(schema, names, skel)
    needs, alone = estimate.memory(schema, skel, found, 3), estimate.memory(schema, skel, found[-1:], 3)[0]
    earlier = sum(s.up_to(3) for s in found[:-1])
    assert max(needs) == needs[-1] and needs[-1] - alone == pytest.approx(estimate.FREED_SET_BYTES * earlier, rel=1e-3)
    assert needs[-1] > 0.35e9  # what the process really gained at its peak (docs/estimate.md)


@pytest.mark.parametrize("name", SCHEMAS)
def test_the_estimate_itself_needs_no_more_memory_than_it_says_learning_does(name, asked_is_used):
    schema, order, skel, values = bigger(SCHEMAS[name](), 1000)
    estimate.estimate(*data(SCHEMAS[name]()))
    tracemalloc.start()
    est = estimate.estimate(schema, order, skel, values)
    peak = tracemalloc.get_traced_memory()[1]
    tracemalloc.stop()
    assert peak < est["parents"]["2"]["bytes"]


def test_the_estimate_needs_about_as_much_memory_as_learning(asked_is_used):
    """With many columns and rows: it keeps the columns that it draws as small as learning does, and none of them twice."""
    names = [f"T.c{i}" for i in range(30)]
    schema, skel = (
        core.Schema(["T"], [], [core.Attr(n, "T", 3) for n in names], {}),
        core.Skeleton({"T": 20_000}, {}, {}),
    )
    rng = np.random.default_rng(0)
    values, peak = {n: rng.integers(0, 3, 20_000) for n in names}, {}
    estimate.estimate(*data(flat()))
    for what in (learn_theory, estimate.estimate):
        tracemalloc.start()
        what(schema, names, skel, values)
        peak[what] = tracemalloc.get_traced_memory()[1]
        tracemalloc.stop()
    assert peak[estimate.estimate] < 1.2 * peak[learn_theory]


@pytest.mark.parametrize("seed", range(5))
def test_the_rows_that_a_path_leads_to_are_never_counted_too_low(seed):
    rng = np.random.default_rng(seed)
    schema = core.random_schema(rng, n_types=4)
    skel = core.random_skeleton(rng, schema, {t: int(rng.integers(5, 40)) for t in schema.types})
    g, lengths = core.Grounder(schema, skel), set()
    for a in schema.attrs:
        for slot in core.candidate_slots(schema, a.name, 3, allowed={b.name for b in schema.attrs}):
            kept, said = g.path_matrix(a.etype, slot.path).nnz, estimate._reached(schema, skel, a.etype, slot.path)
            assert kept <= said and (len(slot.path) > 1 or kept == said)
            lengths.add(len(slot.path))
    assert lengths == {0, 1, 2, 3}


# --- the time


class Clock:
    """A clock on which scoring a set takes 1, 2 or 4 seconds by its number of parents, and nothing else takes any."""

    now = 0.0

    def perf_counter(self):
        return self.now


@pytest.fixture
def clock(monkeypatch):
    c, ones, pair = Clock(), Scorer.ones, Scorer.pair

    def slow_ones(self, mask=None):
        scores = ones(self, mask)
        c.now += len(scores)
        return scores

    def slow_pair(self, table, a, b):
        found = pair(self, table, a, b)
        c.now += (2 if table.q == 1 else 4) * len(found[0])
        return found

    monkeypatch.setattr(Scorer, "ones", slow_ones)
    monkeypatch.setattr(Scorer, "pair", slow_pair)
    monkeypatch.setattr(estimate, "time", c)
    return c


def test_the_time_is_the_count_of_each_size_times_the_time_of_a_set_of_that_size(clock):
    schema, order, skel, values = data(flat())
    est = estimate.estimate(schema, order, skel, values)
    last = est["columns"][-1]  # five links: 1 + 5 + 10 sets of at most two parents, and 10 of three
    assert (last["links"], last["parents"]["2"]["sets"], last["parents"]["3"]["sets"]) == (5, 16, 26)
    two = 6 * 1 + 10 * 2  # the set without parents counts as one of a single parent
    assert (last["parents"]["2"]["seconds"], last["parents"]["3"]["seconds"]) == (two, two + 10 * 4)
    whole = estimate.estimate(schema, order, skel, values, learnings=26)["parents"]["3"]
    assert whole["seconds"] == 26 * est["parents"]["3"]["seconds"] and whole["bytes"] == est["parents"]["3"]["bytes"]


def test_the_time_left_follows_how_long_the_finished_columns_took(clock):
    est = {"max_parents": 2, "columns": [{"column": c, "parents": {"2": {"seconds": 10.0}}} for c in "abc"]}
    left = estimate.Left(est)
    clock.now += 30  # three times as long as estimated
    assert left.finished("a") == 60
    clock.now += 10
    assert left.finished("b") == 20
    assert left.finished("c") == 0


@pytest.mark.parametrize(
    ("seconds", "said"),
    [
        (0, "less than a minute"),
        (59.9, "less than a minute"),
        (60, "at least 1 minute"),
        (299, "at least 4 minutes"),
        (14 * 60, "at least 10 minutes"),
        (3600, "at least 1 hour"),
        (84 * 60, "at least 1 hour 20 minutes"),
        (7300, "at least 2 hours"),
    ],
)
def test_the_time_is_rounded_down(seconds, said):
    assert time_text(seconds) == said


# --- the limits


class Terminal(io.StringIO):
    def isatty(self):
        return True


def test_a_limit_is_passed_only_above_it():
    est = {"max_parents": 3, "parents": {"2": {"seconds": 1, "bytes": 1}, "3": {"seconds": 600, "bytes": 8e9}}}
    assert over(est, 16_000_000_000) == []
    est["parents"]["3"] = {"seconds": 601, "bytes": 8.1e9}
    assert over(est, 16_000_000_000) == ["time", "memory"]
    assert over(est, None) == ["time"]  # a computer that doesn't say how much memory it has
    assert over(est, 16_000_000_000, limit=2) == []
    assert over(est, 16_000_000_000, minutes=11, share=0.6) == []


def test_the_computer_says_its_memory():
    assert estimate.computer_memory() > 2**28


def test_past_a_limit_learn_stops_and_says_how_to_go_on(folder, tmp_path, capsys):
    out = tmp_path / "out"
    args = ["learn", str(folder), "--out", str(out), "--max-parents", "3", "--limit-minutes", "1e-9"]
    assert main(args) == cli.EXIT_ASK
    err = capsys.readouterr().err
    assert "Learning with 3 parents takes" in err and "--go-ahead" in err and not out.exists()
    assert main([*args, "--go-ahead"]) == 0 and (out / "theory.json").is_file()


def test_past_the_memory_limit_it_stops_too(folder, tmp_path, capsys):
    args = ["learn", str(folder), "--out", str(tmp_path / "out"), "--limit-memory", "1e-12"]
    assert main(args) == cli.EXIT_ASK
    assert "of memory; the limit is" in capsys.readouterr().err


def test_past_the_memory_limit_nothing_is_prepared_before_it_asks(tmp_path, monkeypatch, capsys):
    """The rows alone pass the limit: 6 columns of 40,000 rows. Preparing features to time them would use that memory."""
    write_dataset(tmp_path / "d", *bigger(flat(), 1000))
    monkeypatch.setattr(estimate, "computer_memory", lambda: 2_000_000)
    prepared, real = [], core.Grounder.column
    monkeypatch.setattr(core.Grounder, "column", lambda *a: prepared.append(1) or real(*a))
    args = ["learn", str(tmp_path / "d"), "--out", str(tmp_path / "out"), "--progress", "json"]
    for more, code in (([], cli.EXIT_ASK), (["--estimate-only"], 0)):
        assert main([*args, *more]) == code
        said = capsys.readouterr()
        detail = events(said.err)[1]["detail"]
        assert detail["over"] == ["memory"] and detail["parents"]["2"]["seconds"] is None
        assert "time not measured" in said.out and not prepared
    assert main([*args, "--go-ahead"]) == 0 and prepared
    assert events(capsys.readouterr().err)[1]["detail"]["parents"]["2"]["seconds"] > 0


@pytest.mark.parametrize(("answers", "code", "asked"), [("y\ny\n", 0, 2), ("y\nn\n", 5, 2), ("n\n", 5, 1)])
def test_after_a_yes_to_the_memory_the_time_is_measured_and_asked_about(
    folder, tmp_path, monkeypatch, answers, code, asked
):
    monkeypatch.setattr("sys.stdin", Terminal(answers))
    monkeypatch.setattr("sys.stderr", Terminal())
    args = ["learn", str(folder), "--out", str(tmp_path / "out"), "--limit-memory", "1e-12", "--limit-minutes", "1e-9"]
    assert main(args) == code
    said = sys.stderr.getvalue()
    assert said.count("Go ahead?") == asked and said.count("wasn't measured") == 1
    assert said.count("takes less than a minute") == asked - 1


def test_a_negative_number_of_parents_is_refused(folder, capsys):
    with pytest.raises(SystemExit):
        main(["learn", str(folder), "--max-parents", "-1"])
    assert "can't be negative" in capsys.readouterr().err


@pytest.mark.parametrize(
    ("answer", "code"), [("y\n", 0), ("\n", cli.EXIT_ASK), ("no\n", cli.EXIT_ASK), ("", cli.EXIT_ASK)]
)
def test_at_a_terminal_it_asks(folder, tmp_path, monkeypatch, capsys, answer, code):
    monkeypatch.setattr("sys.stdin", Terminal(answer))
    monkeypatch.setattr("sys.stderr", Terminal())
    assert main(["learn", str(folder), "--out", str(tmp_path / "out"), "--limit-minutes", "1e-9"]) == code
    assert (tmp_path / "out" / "theory.json").is_file() == (code == 0)


@pytest.mark.parametrize("bad", ["0", "-1", "nan", "inf", "ten"])
def test_a_limit_is_a_number_above_zero(folder, bad):
    with pytest.raises(SystemExit):
        main(["learn", str(folder), "--limit-minutes", bad])


# --- the command


def events(text):
    return [json.loads(line) for line in text.splitlines() if line.startswith("{")]


def test_the_events_give_both_numbers_before_learning_and_the_time_left_during_it(folder, tmp_path, capsys):
    assert main(["learn", str(folder), "--out", str(tmp_path / "out"), "--progress", "json"]) == 0
    ev = events(capsys.readouterr().err)
    assert [(e.get("step"), e["state"]) for e in ev] == [
        ("estimate", "running"),
        ("estimate", "done"),
        *[("learn", "running")] * 6,  # the step, and its five columns
        ("learn", "done"),
        (None, "done"),
    ]
    said = ev[1]["detail"]
    assert (said["max_parents"], said["learnings"], said["over"]) == (2, 1, [])
    assert said["parents"]["3"]["sets"] > said["parents"]["2"]["sets"] > 0
    assert set(said["parents"]["2"]) == {"sets", "seconds", "bytes", "jobs"}
    during = [e["detail"] for e in ev[3:8]]
    assert [(d["column"], d["of"]) for d in during] == [(i, 5) for i in range(1, 6)]
    assert during[-1]["seconds_left"] == 0
    saved = json.loads((tmp_path / "out" / "estimate.json").read_text())
    assert saved["parents"] == said["parents"] and saved["took"]["seconds"] > 0
    assert [c["column"] for c in saved["columns"]] == read_dataset(folder)[1]


def test_the_events_say_why_it_stopped(folder, tmp_path, capsys):
    args = ["learn", str(folder), "--out", str(tmp_path / "out"), "--progress", "json"]
    assert main([*args, "--limit-minutes", "1e-9"]) == cli.EXIT_ASK
    ev = events(capsys.readouterr().err)
    assert ev[1]["detail"]["over"] == ["time"]
    assert ev[-1] == {"v": 1, "event": "run", "state": "failed", "step": "estimate", "exit": 5, "reason": "over-limit"}
    assert main(["learn", str(tmp_path / "nothing"), "--progress", "json"]) == 1
    assert events(capsys.readouterr().err)[-1]["reason"] == "bad-input"


def test_a_cancelled_run_says_so(folder, tmp_path, monkeypatch, capsys):
    def stopped(*args, **kw):
        raise Cancelled

    monkeypatch.setattr(cli, "learn_theory", stopped)
    out = tmp_path / "out"
    assert main(["learn", str(folder), "--out", str(out), "--progress", "json"]) == cli.EXIT_CANCELLED
    assert events(capsys.readouterr().err)[-1] == {"v": 1, "event": "run", "state": "cancelled", "step": "learn"}
    assert not out.exists()


def test_the_estimate_alone_learns_and_writes_nothing(folder, capsys):
    before = sorted(folder.rglob("*"))
    assert main(["learn", str(folder), "--estimate-only", "--limit-minutes", "1e-9"]) == 0
    said = capsys.readouterr().out
    assert "With 2 parents: " in said and "With 3 parents: " in said and "sets of parents to check" in said
    assert sorted(folder.rglob("*")) == before


# --- what is learned doesn't change


def every_set_in_order(g, slots, features, gates, most):
    """The learner's order of sets, written out again: no gate first, then each gate; small sets first."""
    for gate in [None, *gates]:
        for k in range(0 if gate is None else 1, most + 1):
            for combo in combinations(range(len(slots)), k):
                for choice in product(*[features[i] for i in combo]):
                    yield gate, tuple(zip(combo, choice, strict=True))


def test_scoring_goes_through_the_same_sets_in_the_same_order():
    schema, order, skel, values = data(linked(("Big", "Old")))
    g = core.Grounder(schema, skel)
    for s in searches(schema, order, skel):
        if not s.slots:
            continue
        assert isinstance(s, Search)
        fs = core.score_family(schema, g, values, s.column, s.slots, 3, gates=s.gates)
        assert list(zip(fs.gates, fs.sets, strict=True)) == list(every_set_in_order(g, s.slots, s.features, s.gates, 3))


def test_the_progress_hook_changes_nothing():
    made = data(linked(("Big",)))
    seen = []
    assert learn_theory(*made, on_column=seen.append) == learn_theory(*made)
    assert seen == made[1]
