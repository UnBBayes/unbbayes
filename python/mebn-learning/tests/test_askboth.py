"""``ask-both`` (#3024) without Java: which values the second question gets, what is refused, and how two answers are put side by
side. ``test_e2e_java.py`` asks the real engine."""

from __future__ import annotations

import json
import os
import signal
import subprocess
import sys
import time
from pathlib import Path

import pytest
from test_e2e import POPULATION, SEED, VI, FakeJava
from test_progress import ANSWERS, _script, posix_only

from mebn_learning import askboth, cli, compare, e2e
from mebn_learning.progress import Cancelled


def _run(tmp_path, links=True) -> compare.Run:
    """Two houses in one town and a third in another. ``Sound`` was drawn, and the learned model doesn't have it."""
    mapping = {
        "entity_types": {"House": "House", "Town": "Town"},
        "attributes": {
            "House.Price": {"resident": "Price", "states": {"0": "low"}, "original_states": ["high", "low"]},
            "House.Size": {
                "resident": "Size",
                "states": {"0": "big", "1": "small"},
                "original_states": ["small", "big"],
            },
            "Town.Climate": {"resident": "Climate", "states": {"0": "wet"}, "original_states": ["wet", "dry"]},
        },
        "entities": {"h1": ["House", 0], "h2": ["House", 1], "h3": ["House", 2], "t1": ["Town", 0], "t2": ["Town", 1]},
    }
    drawn = [(n, e, s) for e in ("h1", "h2", "h3") for n, s in (("Price", "low"), ("Size", "big"), ("Sound", "loud"))]
    drawn += [("Climate", "t1", "wet"), ("Climate", "t2", "wet")]
    conditionals = [{"world": 0, "resident": n, "arguments": [e], "state": s, "p": []} for n, e, s in drawn]
    conditionals.append({"world": 0, "resident": "Price", "arguments": ["h1", "t1"], "state": "high", "p": []})
    at = [{"node": "at", "arguments": [h], "state": t} for h, t in (("h1", "t1"), ("h2", "t1"), ("h3", "t2"))]
    return compare.Run(tmp_path, {}, mapping, {}, [], None, conditionals, at if links else None)


def _known(run, node, entity) -> list[tuple]:
    return [(f["node"], *f["arguments"], f["state"]) for f in askboth.near_by(run, node, entity)]


def test_the_known_values_are_those_of_the_asked_thing_and_of_what_is_linked_to_it(tmp_path):
    run = _run(tmp_path)
    # never the asked value itself, nor the house that is only in the same town
    assert _known(run, "Price", "h1") == [("Climate", "t1", "wet"), ("Size", "h1", "big")]
    # from the other end of the links
    assert _known(run, "Climate", "t1") == [
        ("Price", "h1", "low"),
        ("Price", "h2", "low"),
        ("Size", "h1", "big"),
        ("Size", "h2", "big"),
    ]


def test_a_relation_that_is_false_joins_nothing(tmp_path):
    run = _run(tmp_path)
    near = [{"node": "isNear", "arguments": ["h1", h], "state": s} for h, s in (("h2", "false"), ("h3", "true"))]
    run.links.extend(near)
    assert {f["arguments"][0] for f in askboth.near_by(run, "Price", "h1")} == {"h1", "h3", "t1"}


def test_a_value_that_the_population_gives_is_refused(tmp_path):
    """Only the original is told it, so the distance would say nothing about the learner."""
    run = _run(tmp_path)
    run.links.append({"node": "Climate", "arguments": ["t1"], "state": "wet"})
    with pytest.raises(compare.InputError, match="the population gives Climate of t1"):
        askboth.check(run, "Climate", "t1")
    askboth.check(run, "Climate", "t2")  # this one was drawn


def test_each_limit_goes_where_it_belongs_and_a_missing_folder_is_found_first(tmp_path, monkeypatch):
    seen = []
    monkeypatch.setattr(compare, "read_run", lambda _: _run(tmp_path))
    monkeypatch.setattr(compare, "headless_runner", lambda *limits: seen.append(limits))
    monkeypatch.setattr(askboth, "ask", lambda *_: {"asked": True})
    more = {"classpath": "cp", "java": "j", "max_cells": 5, "timeout_ms": 7}
    askboth.ask_file(tmp_path, "Price", "h1", tmp_path / "both.json", **more)
    assert seen == [("cp", "j", 5, 7)]
    with pytest.raises(ValueError, match="no such folder"):
        askboth.ask_file(tmp_path, "Price", "h1", tmp_path / "none" / "both.json", **more)
    assert len(seen) == 1  # no Java was started


@pytest.mark.parametrize(
    ("node", "entity", "says"),
    [
        ("Sound", "h1", "the learned model has no Sound. It has: Climate, Price, Size"),
        ("Price", "h9", "the population has no h9"),
        ("Price", "t1", "Price is a column of House, and t1 is one of Town"),
    ],
)
def test_a_question_that_a_model_cant_be_asked_is_refused(tmp_path, node, entity, says):
    with pytest.raises(compare.InputError, match=says):
        askboth.check(_run(tmp_path), node, entity)


def test_a_run_that_kept_no_links_is_refused(tmp_path):
    with pytest.raises(compare.InputError, match="Run e2e again"):
        askboth.check(_run(tmp_path, links=False), "Price", "h1")


def test_both_questions_go_to_both_models_with_the_same_population(tmp_path, monkeypatch):
    run = _run(tmp_path)
    kept = list(run.queries)
    seen = []

    def queries(asked, _runner):
        seen.extend(asked.queries)
        original = {"states": ["small", "big"], "marginals": [0.25, 0.75]}
        learned = {"states": ["House__Size_s0", "House__Size_s1"], "marginals": [0.5, 0.5]}  # the other way round
        failed = {"error": {"code": "TIMEOUT", "message": "too slow"}}
        return {
            "links": {"original": original, "learned": learned, "tv": 0.25},
            "values": {"original": original, "learned": failed},
        }

    monkeypatch.setattr(compare, "queries", queries)
    found = askboth.ask(run, "Size", "h1", None)
    population = {"House": ["h1", "h2", "h3"], "Town": ["t1", "t2"]}
    assert [q["entities"] for q in seen] == [population, population]
    assert [q["question"] for q in seen] == [{"node": "Size", "arguments": ["h1"]}] * 2
    assert seen[0]["findings"] == [] and seen[1]["findings"] == found["values"] == askboth.near_by(run, "Size", "h1")
    assert run.queries == kept
    assert found["links_known"] == {
        "states": ["small", "big"],
        "original": [0.25, 0.75],
        "learned": [0.5, 0.5],
        "tv": 0.25,
    }
    assert found["values_known"] == {"error": {"learned": {"code": "TIMEOUT", "message": "too slow"}}}
    assert askboth.line(found) == (
        "Size of h1: 25.0% apart with only the links known, no answer from the learned model (too slow) with 2 values known"
    )


def test_the_learned_answer_is_in_the_originals_states(tmp_path):
    row = {
        "original": {"states": ["small", "big"], "marginals": [0.25, 0.75]},
        "learned": {"states": ["House__Size_s0", "House__Size_s1"], "marginals": [0.9, 0.1]},
        "tv": 0.65,
    }
    assert askboth._side_by_side(_run(tmp_path), "Size", row)["learned"] == [0.1, 0.9]
    never_drawn = {
        "original": {"states": ["high", "low"], "marginals": [0.1, 0.9]},
        "learned": {"states": ["House__Price_s0"], "marginals": [1.0]},
        "tv": 0.1,
    }
    assert askboth._side_by_side(_run(tmp_path), "Price", never_drawn)["learned"] == [0.0, 1.0]


@pytest.mark.parametrize("failed", [["original"], ["learned"], ["original", "learned"]])
def test_each_model_without_an_answer_says_why(tmp_path, failed):
    row = {k: {"states": ["x"], "marginals": [1.0]} for k in ("original", "learned")}
    row.update({k: {"error": {"code": "TIMEOUT", "message": k}} for k in failed})
    assert askboth._side_by_side(_run(tmp_path), "Price", row) == {
        "error": {k: {"code": "TIMEOUT", "message": k} for k in failed}
    }


def test_an_answer_that_can_be_wrong_says_so(tmp_path):
    """#4178: MEBN answered without some links that nobody knows. The answer file, the line and the report say so."""
    left = "MEBN left 2 entities out (F1, F2), because nobody knows Goal for them. The answer can be wrong."
    result = {"answers": [{"states": ["high", "low"], "marginals": [0.1, 0.9]}], "warnings": ["another one"]}
    assert "left_out" not in compare._answer(result)
    row = {
        "original": compare._answer({**result, "leftOut": left}),
        "learned": {"states": ["House__Price_s0"], "marginals": [1.0]},
        "tv": 0.1,
    }
    side = askboth._side_by_side(_run(tmp_path), "Price", row)
    assert side["left_out"] == {"original": left}
    found = {
        "question": {"node": "Price", "arguments": ["h1"]},
        "links_known": side,
        "values": [],
        "values_known": None,
    }
    assert askboth.line(found) == f"Price of h1: 10.0% apart (the original model: {left}) with only the links known"


def test_states_that_dont_match_are_no_answer(tmp_path):
    row = {
        "original": {"states": ["x"], "marginals": [1.0]},
        "learned": {"states": ["House__Price_s0"], "marginals": [1.0]},
        "state_mismatch": {},
    }
    assert askboth._side_by_side(_run(tmp_path), "Price", row)["error"]["learned"]["code"] == "STATE_MISMATCH"


def test_a_thing_with_no_known_value_is_asked_once(tmp_path, monkeypatch):
    run = _run(tmp_path)
    run.conditionals = []
    answer = {"states": ["small", "big"], "marginals": [0.25, 0.75]}
    learned = {"states": ["House__Size_s0", "House__Size_s1"], "marginals": [0.75, 0.25]}
    monkeypatch.setattr(
        compare,
        "queries",
        lambda r, _: {q["id"]: {"original": answer, "learned": learned, "tv": 0.0} for q in r.queries},
    )
    found = askboth.ask(run, "Size", "h1", None)
    assert found["values"] == [] and found["values_known"] is None
    assert askboth.line(found) == "Size of h1: 0.0% apart with only the links known"
    json.dumps(found)


# --- a cancelled question -------------------------------------------------------------------------------------------------


def _folder(tmp_path) -> Path:
    """A run of the vehicle model, made without Java."""
    folder = tmp_path / "run"
    assert e2e.run(VI, POPULATION, SEED, folder, runner=FakeJava(), queries_off=True) == e2e.EXIT_OK
    return folder


@posix_only
@pytest.mark.parametrize("sig", [signal.SIGTERM, signal.SIGINT])
def test_cancel_while_a_model_answers_stops_java_and_leaves_no_file(tmp_path, sig):
    pid_file, out = tmp_path / "pid", tmp_path / "both.json"
    java = _script(tmp_path / "java", f'{ANSWERS}echo $$ > "{pid_file}"\nexec sleep 60\n')
    argv = ["ask-both", str(_folder(tmp_path)), "--node", "ObjectType", "--entity", "o1", "--out", str(out)]
    argv += ["--classpath", "x.jar", "--java", str(java)]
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
        p.communicate(timeout=30)
    finally:
        p.kill()
    assert p.returncode == cli.EXIT_CANCELLED
    assert not out.exists()
    with pytest.raises(ProcessLookupError):
        os.kill(int(pid_file.read_text()), 0)


def test_a_cancel_while_the_answers_are_written_leaves_no_half_of_them(tmp_path, monkeypatch):
    folder, out = _folder(tmp_path), tmp_path / "both.json"
    monkeypatch.setattr(askboth, "ask", lambda *_: {"asked": True})

    def half(self, text, **_):
        with open(self, "w") as f:
            f.write(text[:5])
        raise Cancelled

    monkeypatch.setattr(Path, "write_text", half)
    with pytest.raises(Cancelled):
        askboth.ask_file(folder, "ObjectType", "o1", out, runner=lambda *_: {})
    assert not out.exists()
