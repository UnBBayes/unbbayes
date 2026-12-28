"""``learn-data`` goes on in the folder of a run that stopped, counts the uses of its test rows, and learns with what the user
decided in *Columns* (#3014, part 4)."""

from __future__ import annotations

import io
import json
import shutil
import time
from pathlib import Path

import numpy as np
import pytest
from test_bytime import day, orders
from test_continue import _files, _saved
from test_learn_data import exported, write

from mebn_learning import cli, e2e, learndata, owndata, progress, uses

STEPS = list(learndata.OUTPUTS)


def tables(folder: Path, n: int = 40, seed: int = 0) -> Path:
    """Regions with a terrain, and objects whose kind follows it. ``Size`` has four numbers, so it is usually a category."""
    rng = np.random.default_rng(seed)
    regions = [{"id": f"r{i}", "Terrain": ["road", "field"][i % 2], "Note": f"note {i}"} for i in range(n)]
    objects = [
        {
            "id": f"o{i}",
            "region": f"r{i % n}",
            "Kind": ["wheels", "tracks"][i % n % 2 if rng.random() < 0.9 else 1 - i % n % 2],
            "Size": str(rng.integers(1, 5)),
            "Weight": str(rng.integers(0, 1000)),
        }
        for i in range(5 * n)
    ]
    return write(
        folder,
        {"Region": regions, "Object": objects},
        {"Region": "id", "Object": "id"},
        [("Object", "region", "Region")],
    )


def results(out: Path) -> dict[str, bytes]:
    return {k: v for k, v in _files(out).items() if k != "events.jsonl" and not k.startswith("logs/")}


def run(source: Path, out: Path, runner=exported, **kw) -> int:
    return learndata.run(source, out, runner=runner, **kw)


def choose(folder: Path, name: str = "choices.json", **more) -> Path:
    path = folder / name
    path.write_text(json.dumps({"v": 1, "choices": [], **more}))
    return path


@pytest.fixture(scope="module")
def whole(tmp_path_factory) -> tuple[Path, Path, Path]:
    """The tables, a run without a stop, and a folder with copies of it as it was when each step started."""
    base = tmp_path_factory.mktemp("again")
    source, out = tables(base / "tables"), base / "run"

    class Copy(io.StringIO):
        def write(self, line: str) -> int:
            e = json.loads(line)
            if e.get("step") in STEPS and e["state"] == "running" and "detail" not in e:
                shutil.copytree(out, base / e["step"])
            return len(line)

    assert run(source, out, events=Copy()) == 0
    return source, out, base


# --- going on after a stop -------------------------------------------------------------------------------------------


@pytest.mark.parametrize("step", STEPS)
def test_a_run_killed_in_a_step_and_continued_gives_the_same_bytes(whole, tmp_path, step):
    source, done, base = whole
    out = Path(shutil.copytree(base / step, tmp_path / "run"))
    for pattern in learndata.OUTPUTS[step]:  # begun, but not finished
        path = out / pattern.replace("*", "ubf")
        path.parent.mkdir(exist_ok=True)
        path.write_text("half") if path.suffix else path.mkdir()
    assert run(source, out, go_on=True) == 0
    assert results(out) == results(done)
    events = _saved(out)
    again = events[events.index({"v": 1, "event": "run", "state": "continued"}) :]
    at = STEPS.index(step)
    kept = [e["step"] for e in again if e["state"] == "kept" and e["step"] != "estimate"]
    assert kept == STEPS[:at]
    made = [e["step"] for e in again if e["event"] == "step" and e["state"] == "done" and e["step"] != "estimate"]
    assert made == ["check", *STEPS[at:]]


def test_a_cancelled_run_goes_on(whole, tmp_path):
    source, done, _ = whole

    class Cancel(io.StringIO):
        """In the third round of the test."""

        def write(self, line: str) -> int:
            if json.loads(line).get("detail", {}).get("round") == 3:
                raise progress.Cancelled
            return len(line)

    out = tmp_path / "run"
    assert run(source, out, events=Cancel()) == e2e.EXIT_CANCELLED
    assert not (out / "scores.json").exists()
    assert run(source, out, go_on=True) == 0
    assert results(out) == results(done)


def test_after_a_failed_export_nothing_is_learned_again(whole, tmp_path, monkeypatch):
    source, done, _ = whole
    out = tmp_path / "run"
    assert run(source, out, runner=lambda *a: 1) == e2e.EXIT_STEP
    monkeypatch.setattr("mebn_learning.heldout.score_hidden_rows", None)
    monkeypatch.setattr("mebn_learning.learn.learn_theory", None)
    assert run(source, out, go_on=True) == 0
    assert results(out) == results(done)


def test_the_estimate_is_for_what_is_left(whole, tmp_path, monkeypatch):
    source, _, base = whole
    monkeypatch.setattr("mebn_learning.heldout.FIXED_ROWS", 0)  # counted by the rows alone
    monkeypatch.setattr(
        "mebn_learning.estimate.MOST_JOBS", 1
    )  # with several at once, the time below is shared among them
    asked = []
    monkeypatch.setattr("mebn_learning.heldout.time_one_row", lambda tables, column: asked.append(column) or 5.0)
    times = {}
    for step in ("import", "halves", "report"):
        out = Path(shutil.copytree(base / step, tmp_path / step))
        assert run(source, out, go_on=True) == 0
        e = [e for e in _saved(out) if e.get("step") == "estimate" and e["state"] != "running"][-1]
        times[step] = sum(e["detail"]["learnings"].values()) if "detail" in e else e["state"]
        if step == "import":  # the one-row method is only in the test: at least once a round for the slowest column
            assert e["detail"]["parents"]["2"]["seconds"] > 25
    assert asked == ["Object.Weight"]
    # 4 columns: 5 rounds with 4 fifths of the rows, the saved model, 20 halves and the reversed order
    assert times == {
        "import": pytest.approx(4 * (4 + 1 + 10 + 1)),
        "halves": pytest.approx(4 * (10 + 1)),
        "report": "kept",
    }


def test_the_estimate_counts_preparing_the_tables_for_every_half(whole, tmp_path, monkeypatch):
    source, _, base = whole
    out, real = Path(shutil.copytree(base / "halves", tmp_path / "run")), learndata.heldout.Tables.seen_by_learning

    def slowly(self, hidden):
        time.sleep(0.02)
        return real(self, hidden)

    monkeypatch.setattr(learndata.heldout.Tables, "seen_by_learning", slowly)
    assert run(source, out, go_on=True) == 0
    e = [e for e in _saved(out) if e.get("step") == "estimate" and e["state"] == "done"][-1]
    assert e["detail"]["parents"]["2"]["seconds"] > 20 * 0.02  # 20 halves of the regions


def test_the_limits_hold_for_what_is_left(whole, tmp_path):
    source, done, base = whole
    out, none = Path(shutil.copytree(base / "halves", tmp_path / "run")), learndata.Limits(minutes=0)
    assert run(source, out, go_on=True, limits=none, events=io.StringIO()) == learndata.estimate.EXIT_ASK
    assert run(source, out, go_on=True) == 0  # and it can still go on
    assert results(out) == results(done)
    last = Path(shutil.copytree(base / "report", tmp_path / "last"))
    assert run(source, last, go_on=True, limits=none, events=io.StringIO()) == 0


@pytest.mark.parametrize("what", ["seed", "parents", "support", "table", "choices", "file"])
def test_another_run_is_refused_and_nothing_changes(whole, tmp_path, capsys, what):
    _, _, base = whole
    source, out = tables(tmp_path / "tables"), Path(shutil.copytree(base / "export", tmp_path / "run"))
    kw = {"seed": {"seed": 1}, "parents": {"max_parents": 3}, "support": {"min_support": 5}}.get(what, {})
    if what == "table":
        (source / "Region.csv").write_text((source / "Region.csv").read_text().replace("road", "lake"))
    if what == "choices":
        kw = {"choices": choose(tmp_path, columns=[{"table": "Object", "column": "Size", "treat": "leave-out"}])}
    if what == "file":
        (out / "scores.json").write_text("{}")
    before = _files(out)
    assert run(source, out, go_on=True, **kw) == e2e.EXIT_INPUT
    said = {
        "seed": "settings.seed was 0, now 1",
        "table": "inputs.Region.csv was",
        "choices": "choices was",
        "file": "scores.json",
    }
    assert said.get(what, "cannot continue") in capsys.readouterr().err
    assert _files(out) == before


def test_the_place_of_a_column_that_isnt_learned_is_no_other_run(whole, tmp_path, capsys):
    """The window lists such columns too, and moves them (#3315)."""
    _, _, base = whole
    source, usual = tables(tmp_path / "tables"), ["Region.Terrain", "Object.Kind", "Object.Size", "Object.Weight"]
    for i, order in enumerate((usual, ["Object.id", *usual], [*usual[:2], "Region.Note", *usual[2:]])):
        out = Path(shutil.copytree(base / "export", tmp_path / f"run{i}"))
        assert run(source, out, go_on=True, choices=choose(tmp_path, order=order)) == 0
    out = Path(shutil.copytree(base / "export", tmp_path / "other"))
    other = choose(tmp_path, order=[*usual[:2], *reversed(usual[2:])])
    assert run(source, out, go_on=True, choices=other) == e2e.EXIT_INPUT
    assert "choices was" in capsys.readouterr().err


def test_a_folder_with_files_needs_the_option_and_a_new_one_doesnt_mind_it(whole, tmp_path, capsys):
    source, done, base = whole
    out = Path(shutil.copytree(base / "export", tmp_path / "run"))
    before = _files(out)
    assert run(source, out) == e2e.EXIT_INPUT and _files(out) == before
    assert "--continue" in capsys.readouterr().err
    new = tmp_path / "new"
    assert run(source, new, go_on=True) == 0 and results(new) == results(done)
    other = tmp_path / "other"
    other.mkdir()
    (other / "mine.txt").write_text("mine")
    assert run(source, other, go_on=True) == e2e.EXIT_INPUT and _files(other) == {"mine.txt": b"mine"}


# --- how often the test rows were used -------------------------------------------------------------------------------


def report(out: Path) -> dict:
    return json.loads((out / "report.json").read_text())


def test_other_choices_are_another_use_of_the_test_rows(tmp_path, settings_folder):
    source, k = tables(tmp_path / "tables"), iter(range(99))

    def used(source=source, **kw) -> int:
        out = tmp_path / f"run{next(k)}"
        if "columns" in kw or "order" in kw:
            kw = {"choices": choose(tmp_path, **kw)}
        assert run(source, out, **kw) == 0
        notes = " ".join(report(out)["says"]["notes"])
        n = report(out)["test_uses"]
        assert (f"These rows were used for {n} tests on this computer, each with different choices." in notes) == (
            n > 1
        )
        assert f"used for {n} test{'s' if n > 1 else ''} on this computer" in (out / "report.md").read_text()
        return n

    usual = ["Region.Terrain", "Object.Kind", "Object.Size", "Object.Weight"]
    assert used() == 1
    assert used() == 1  # the same run again shows nothing new
    assert used(order=usual) == 1  # nor does the usual order, written down
    assert used(columns=[{"table": "Object", "column": "Size", "treat": "category"}]) == 1
    assert used(min_support=5) == 1  # it changes no score
    assert used(order=[usual[0], usual[2], usual[1], usual[3]]) == 2
    assert used(columns=[{"table": "Object", "column": "Size", "treat": "number"}]) == 3
    assert used(columns=[{"table": "Object", "column": "Size", "treat": "leave-out"}]) == 4
    assert used(seed=1) == 5
    assert used() == 5  # the first choices again: the rows have still been used five times
    spec = json.loads((source / "database.json").read_text())
    spec["foreign_keys"] = []
    (source / "database.json").write_text(json.dumps(spec))
    assert used(source) == 6  # other links in the same tables
    # The same cells written in another way are the same data; one other cell makes it other data
    text = (source / "Region.csv").read_bytes()
    (source / "Region.csv").write_bytes(text.replace(b"\r\n", b"\n") + b"\n")
    assert used(source) == 6
    (source / "Region.csv").write_bytes(text.replace(b"road", b"lake", 1))
    assert used(source) == 1
    names = [p.relative_to(settings_folder).as_posix() for p in settings_folder.rglob("*")]
    assert len(names) == 1 + 2 + 7 and not any(w in " ".join(names) for w in ("Region", "Object", "tables", "run"))
    assert all(p.stat().st_size == 0 for p in settings_folder.rglob("*") if p.is_file())


def test_the_report_names_the_columns_that_wait_for_a_decision_about_a_link(tmp_path):
    """Whoever skips check-data sees it only here (#3560)."""
    source = tables(tmp_path / "tables")
    spec = json.loads((source / "database.json").read_text())
    (source / "database.json").write_text(json.dumps(spec | {"foreign_keys": []}))
    assert run(source, tmp_path / "run") == 0
    r, text = report(tmp_path / "run"), (tmp_path / "run/report.md").read_text()
    first = (
        "Not used: 1 link that we only propose (Object.region). Not learned because of it: Object.region. Confirm it, or say that it "
        "is not a link: *Proposed links* at the end of this report has the lines for `choices.json`."
    )
    assert r["says"]["notes"][0] == first and text.split("\n\n")[1] == first
    assert not any(note.startswith("Not used as") for note in r["says"]["notes"])
    (waits,), (lines,) = r["check"]["links_proposed"], r["check"]["link_choices"]
    assert waits["says"] in text and "## Proposed links" in text
    # Each of the two lines, as it is written there, settles it
    for way, learned in (("confirm", False), ("give_up", True)):
        assert json.dumps(lines[way]) in text.splitlines()
        out = tmp_path / way
        assert run(source, out, choices=choose(tmp_path, choices=[lines[way]])) == 0
        assert "links_proposed" not in report(out)["check"] and "Proposed links" not in (out / "report.md").read_text()
        assert ("Object.region" in {c["column"] for c in report(out)["columns"]}) == learned


def test_a_link_that_waits_comes_first_also_when_the_dates_arent_used(tmp_path):
    """And a column that wouldn't be learned anyway isn't named as not learned because of the link."""
    source = write(
        tmp_path / "tables",
        {
            "Region": [{"id": f"r{i}", "Terrain": ["road", "field"][i % 2]} for i in range(200)],
            "Object": [
                {"id": f"o{i}", "region": f"r{i}", "day": f"2023-{1 + i % 12:02}-01", "Kind": "ab"[i % 3 == 0]}
                for i in range(200)
            ],
        },
        {"Region": "id", "Object": "id"},
        [],
    )
    assert run(source, tmp_path / "run", dates=learndata.Dates(column="none")) == 0
    notes = report(tmp_path / "run")["says"]["notes"]
    assert notes[0].startswith("Not used: 1 link that we only propose (Object.region). Confirm it"), notes
    assert notes[1].startswith("On rows hidden at random: ")


def test_a_continued_run_is_one_use(whole, tmp_path, settings_folder):
    source, _, base = whole
    for step in ("test", "learn", "report"):
        out = Path(shutil.copytree(base / step, tmp_path / step))
        assert run(source, out, go_on=True) == 0
        assert report(out)["test_uses"] == 1
    assert len([p for p in settings_folder.rglob("*") if p.is_file()]) == 1


def test_every_test_of_the_same_tables_is_one_more_use(tmp_path):
    """The test is always the last periods, so with the same tables, any two of these share rows (the Research lead's table, #3544)."""
    source = orders(tmp_path / "tables")
    asked = [
        learndata.Dates(period="month"),  # May and June
        learndata.Dates(period="month", test=3),
        learndata.Dates(period="month", test=1),
        learndata.Dates(period="week"),
        learndata.Dates(period="day"),
        learndata.Dates("none"),  # random rows
    ]
    for n, dates in enumerate(asked, start=1):
        assert run(source, tmp_path / f"run{n}", dates=dates) == 0
        assert json.loads((tmp_path / f"run{n}" / "report.json").read_text())["test_uses"] == n


def test_only_the_names_of_choices_count(settings_folder):
    assert uses.count("data", 1) == 1
    (settings_folder / uses.USES_FOLDER / "data" / ".DS_Store").touch()
    assert [uses.count("data", 1), uses.count("data", 2), uses.count("other", 2)] == [1, 2, 1]


def test_the_same_rows_in_another_order_are_the_same_data(tmp_path):
    def of(rows: list[dict]) -> str:
        shutil.rmtree(tmp_path / "t", ignore_errors=True)
        return uses.of_data(owndata.read_source(write(tmp_path / "t", {"T": rows}, {"T": "id"}, [])).db)

    rows = [{"id": i, "A": "xy"[i % 2], "B": "uvw"[i % 3]} for i in range(12)]
    assert of(rows) == of(rows[::-1]) == of([{k: r[k] for k in ("B", "id", "A")} for r in rows])
    # Another cell, a row twice, and the same cells of each column in other rows are other data
    others = [[rows[0] | {"A": "z"}, *rows[1:]], [*rows, rows[0]]]
    others.append([r | {"B": x["B"]} for r, x in zip(rows, rows[1:] + rows[:1], strict=True)])
    assert len({of(rows), *map(of, others)}) == 4


def test_a_run_goes_on_when_the_uses_cant_be_counted(tmp_path, monkeypatch):
    file = tmp_path / "a-file"
    file.write_text("")
    monkeypatch.setenv(uses.FOLDER_ENV, str(file))
    out = tmp_path / "run"
    assert run(tables(tmp_path / "tables"), out) == 0
    assert report(out)["test_uses"] is None
    assert "This test couldn't be counted" in (out / "report.md").read_text()


def test_nothing_tested_is_no_use(tmp_path, settings_folder):
    out = tmp_path / "run"
    chain = [{"id": f"p{i}", "boss": f"p{max(0, i - 1)}", "Sex": "fm"[i % 2]} for i in range(30)]
    assert run(write(tmp_path / "t", {"P": chain}, {"P": "id"}, [("P", "boss", "P")]), out) == 0
    assert report(out)["test_uses"] == 0 and not list(settings_folder.iterdir())


def test_the_settings_folder_is_that_of_unbbayes(monkeypatch):
    monkeypatch.delenv(uses.FOLDER_ENV)
    assert uses.folder() == Path.home() / ".unbbayes" / "mebn-learning-test-uses"


# --- what the user decides in Columns --------------------------------------------------------------------------------


def treat(**columns) -> list[dict]:
    return [{"table": k.split("_")[0], "column": k.split("_")[1], "treat": v} for k, v in columns.items()]


def test_the_columns_reach_the_learner(tmp_path):
    source, out = tables(tmp_path / "tables"), tmp_path / "run"
    order = ["Object.Kind", "Region.Terrain", "Object.Size", "Region.Note"]
    columns = treat(Object_Size="number", Object_Weight="leave-out", Region_Note="category")
    path = choose(tmp_path, columns=columns, order=order)
    assert run(source, out, choices=path, min_support=7, seed=3) == 0
    theory, r = json.loads((out / "learned/theory.json").read_text()), report(out)
    assert theory["schema"]["order"] == order and list(theory["families"]) == order
    assert [c["column"] for c in r["columns"]] == order and (r["seed"], r["min_support"]) == (3, 7)
    assert {(a["parent"], a["child"]) for a in r["arcs"]} == {("Object.Kind", "Region.Terrain")}
    facts = {c["column"]: c for c in json.loads((out / "check/check.json").read_text())["columns"]}
    assert [s["is"] for s in facts["Size"]["states"]] == ["group"] * 3 and facts["Size"]["reason"] == "user"
    assert (facts["Weight"]["treat"], facts["Weight"]["learn"], facts["Weight"]["reason"]) == (
        "leave-out",
        False,
        "user",
    )
    assert facts["Note"]["other"]["different"] == 35
    assert facts["Kind"]["reason"] == "values"
    assert "You chose it." in (out / "check/import-report.md").read_text()
    # The run's own file gives the same run again
    same = tmp_path / "same"
    assert run(source, same, choices=out / "check/choices.json", min_support=7, seed=3) == 0
    assert results(same) == results(out)


def test_the_usual_treatment_written_down_is_no_choice(tmp_path):
    source = tables(tmp_path / "tables")
    usual = owndata.check_data(source)
    columns = [{k: c[k] for k in ("table", "column", "treat")} for c in usual.report["columns"]]
    assert {c["treat"] for c in columns} == {"category", "number", "leave-out"}
    done = owndata.check_data(source, owndata.read_choices(choose(tmp_path, columns=columns)))
    assert done.report == usual.report


def test_a_column_with_empty_cells_that_the_user_learns_is_a_problem_like_the_others(tmp_path):
    rows = [{"id": f"r{i}", "A": "xy"[i % 2], "Note": f"note {i}" if i % 3 else ""} for i in range(30)]
    source = write(tmp_path / "t", {"T": rows}, {"T": "id"}, [])
    assert not owndata.check_data(source).report["problems"]
    path = choose(tmp_path, columns=treat(T_Note="category"))
    done = owndata.check_data(source, owndata.read_choices(path))
    assert [(p["problem"], p["columns"], p["rows"]) for p in done.report["problems"]] == [("empty-value", ["Note"], 10)]
    assert done.loaded.labels["T.Note"][-1] == "missing"


def test_a_date_is_known_as_one(tmp_path):
    rows = [{"id": f"r{i}", "A": "xy"[i % 2], "Day": f"2013-01-{i % 28 + 1:02}"} for i in range(60)]
    source = write(tmp_path / "t", {"T": rows}, {"T": "id"}, [])
    learned = owndata.check_data(source, owndata.read_choices(choose(tmp_path, columns=treat(T_Day="category"))))
    assert learned.loaded.order == ["T.A", "T.Day"] and not learned.loaded.dates
    date = owndata.check_data(source, owndata.read_choices(choose(tmp_path, columns=treat(T_Day="date"))))
    assert date.loaded.order == ["T.A"] and list(date.loaded.dates["T"]) == ["Day"]


@pytest.mark.parametrize(
    ("more", "said"),
    [
        ({"columns": treat(Object_Kind="number")}, "Object.Kind can't be a number: 'wheels' isn't one"),
        ({"columns": treat(Object_Kind="date")}, "Object.Kind can't be a date"),
        ({"columns": treat(Object_id="category")}, "Object.id is part of a key or a link"),
        ({"columns": treat(Object_region="category")}, "Object.region is part of a key or a link"),
        ({"columns": treat(Object_Colour="category")}, "there is no column Object.Colour"),
        ({"columns": treat(Object_Kind="text")}, "'treat' is one of category, number, date, leave-out"),
        ({"columns": treat(Object_Kind="category") * 2}, "Object.Kind is there twice"),
        ({"columns": [{"table": "Object"}]}, "column 1 needs 'table', 'column' and 'treat'"),
        ({"columns": {"Object": "category"}}, "'columns' isn't a list"),
        ({"order": ["Region.Terrain", "Object.Kind"]}, "'order' doesn't list Object.Size, Object.Weight"),
        ({"order": ["Region.Terrain", "Region.Terrain"]}, "'order' isn't a list of different columns"),
        ({"order": ["Region.Colour"]}, "'order' names Region.Colour, and there is no such column"),
    ],
)
def test_a_choice_that_doesnt_fit_the_tables_is_said(tmp_path, capsys, more, said):
    source, out = tables(tmp_path / "tables"), tmp_path / "run"
    assert run(source, out, choices=choose(tmp_path, **more)) == e2e.EXIT_INPUT
    assert said in capsys.readouterr().err and not out.exists()


def test_a_column_with_one_value_cant_be_learned(tmp_path, capsys):
    rows = [{"id": f"r{i}", "A": "xy"[i % 2], "One": "1"} for i in range(40)]
    source, out = write(tmp_path / "t", {"T": rows}, {"T": "id"}, []), tmp_path / "run"
    assert run(source, out, choices=choose(tmp_path, columns=treat(T_One="category"))) == e2e.EXIT_INPUT
    assert "T.One has only one value, so it can only be left out" in capsys.readouterr().err


def test_the_command_has_the_option(whole, tmp_path, monkeypatch):
    source, done, base = whole
    out = Path(shutil.copytree(base / "report", tmp_path / "run"))
    monkeypatch.setattr(learndata, "java_runner", lambda *a: exported)
    monkeypatch.setattr(learndata, "java_side_sha256", lambda *a: None)
    assert cli.main(["learn-data", str(source), str(out), "--continue"]) == 0
    assert results(out) == results(done)


# --- what a beginner needs to be told (#3540) ------------------------------------------------------------------------


def test_check_data_says_what_to_do_next(tmp_path, capsys):
    rows = [{"day": i % 7, "Kind": "xy"[i % 2], "Late": "yn"[i % 3 == 0]} for i in range(40)]
    source, out = write(tmp_path / "my tables", {"T": rows}, {}, []), tmp_path / "check"
    (source / "database.json").unlink()
    assert cli.main(["check-data", str(source), str(out)]) == 2
    assert f"Next: copy {out / 'choices.json'}, fill in what is to settle" in capsys.readouterr().out
    assert cli.main(["learn", str(out / "data")]) != 0
    said = capsys.readouterr().err
    assert "'check-data' still has something to settle" in said and "Errno" not in said
    # The entry to fill in is there, and does nothing until it is
    given = json.loads((out / "choices.json").read_text())
    assert given["choices"] == [
        {"problem": "no-key", "table": "T", "columns": [], "choice": "choose-key", "key": [], "by": "to-decide"}
    ]
    assert cli.main(["check-data", str(source), str(out), "--choices", str(out / "choices.json")]) == 2
    rows = [{"n": i, **r} for i, r in enumerate(rows)]
    source = write(tmp_path / "my tables 2", {"T": rows}, {}, [])
    (source / "database.json").unlink()
    given["choices"][0]["key"] = ["day", "n"]
    mine = tmp_path / "mine.json"
    given["choices"].append({"problem": "empty-value", "table": "T", "columns": ["Late"], "choice": "leave-column-out"})
    mine.write_text(json.dumps(given))
    capsys.readouterr()
    assert cli.main(["check-data", str(source), str(out), "--choices", str(mine)]) == 0
    said = capsys.readouterr()
    assert f"Next: mebn-learning learn-data '{source}' NEW_FOLDER --choices {mine}" in said.out
    assert 'empty-value in T.Late. To leave out a column without empty cells, list it under "columns"' in said.err
    text = (out / "import-report.md").read_text()
    assert "| T | day | leave out | no | Part of the key. It is learned only if you choose it, as a " in text


def test_check_data_says_how_to_accept_what_it_proposes(tmp_path, capsys):
    source, out = tables(tmp_path / "tables"), tmp_path / "check"
    text = (source / "Object.csv").read_text().replace("wheels", "", 1)
    (source / "Object.csv").write_text(text)
    (source / "database.json").unlink()
    assert cli.main(["check-data", str(source), str(out)]) == 2
    assert 'To accept a proposed key, delete "by": "proposed" from its entry' in capsys.readouterr().out
    # The keys are accepted, and the link isn't
    keys = [
        {"problem": "no-key", "table": t, "columns": [], "choice": "choose-key", "key": ["id"]}
        for t in ("Region", "Object")
    ]
    kind = {"table": "Object", "column": "Kind", "treat": "leave-out"}
    mine = choose(tmp_path, choices=keys, columns=[kind])
    assert cli.main(["check-data", str(source), str(out), "--choices", str(mine)]) == 0
    said = capsys.readouterr().out
    lines = "import-report.md has the lines for your choices"
    assert "To confirm the proposed link or give it up: " in said and lines in said
    assert "Next: mebn-learning learn-data" in said
    assert "Object.Kind is empty in 1 of 200 rows. Choice: you left the column out." in said
    text = (out / "import-report.md").read_text()
    assert "| the column isn't learned, because you left it out |" in text
    assert (
        "| Object | region | leave out | no | It is in a proposed link. If you say that it isn't one: region is learned with its 5 most frequent values. "
        in text
    )
    # Named, it is used, and nothing waits
    keys[1]["links"] = [{"columns": ["region"], "references": "Region"}]
    mine = choose(tmp_path, choices=keys)
    assert cli.main(["check-data", str(source), str(out), "--choices", str(mine)]) == 0
    assert "Next: mebn-learning learn-data" in capsys.readouterr().out
    assert "It is a link to another table, so it isn't learned." in (out / "import-report.md").read_text()


def test_the_columns_of_a_link_that_is_not_used_would_be_used(tmp_path):
    parents = [{"day": d, "place": p, "Sky": "xy"[(d + p) % 2]} for d in range(6) for p in range(5)]
    children = [{"id": i, "day": i % 6, "place": i % 5, "Late": "yn"[i % 2]} for i in range(60)]
    source = write(tmp_path / "t", {"Weather": parents, "Flight": children}, {}, [])
    (source / "database.json").unlink()
    keys = [("Weather", ["day", "place"]), ("Flight", ["id"])]
    chosen = [{"problem": "no-key", "table": t, "columns": [], "choice": "choose-key", "key": k} for t, k in keys]
    for links, said in (([], "would be"), ([{"columns": ["day", "place"], "references": "Weather"}], "are")):
        r = owndata.check_data(source, [chosen[0], chosen[1] | {"links": links}] if links else chosen).report
        assert r["ready"]
        assert f"**The columns day and place {said} used to find the row in Weather" in owndata.render_check(r)


# --- with dates (#3011) ----------------------------------------------------------------------------------------------


def test_a_run_with_dates_goes_on_with_the_same_dates_only(tmp_path, monkeypatch):
    source, out, stopped = orders(tmp_path / "tables", days=120), tmp_path / "run", tmp_path / "stopped"
    by_month = learndata.Dates(period="month")

    class Copy(io.StringIO):
        def write(self, line: str) -> int:
            e = json.loads(line)
            if e.get("step") == "halves" and e["state"] == "running" and "detail" not in e:
                shutil.copytree(out, stopped)
            return len(line)

    assert run(source, out, dates=by_month, events=Copy()) == 0
    before = _files(stopped)
    for other in (learndata.Dates(period="week"), learndata.Dates(test=2), learndata.Dates("none")):
        assert run(source, stopped, dates=other, go_on=True) == 2
        assert _files(stopped) == before
    real, halves = learndata.heldout.count_halves, []
    monkeypatch.setattr(learndata.heldout, "count_halves", lambda *a, **kw: halves.append(kw["days"]) or real(*a, **kw))
    # The proposed split written out, and the column named: applied, it is the same run
    assert run(source, stopped, dates=learndata.Dates("Order.day", "month", 1), go_on=True) == 0
    assert results(stopped) == results(out)
    r = json.loads((stopped / "report.json").read_text())
    assert r["dates"]["split"] == "later" and r["random_days"]
    assert halves[0].by_day  # of the days to learn from, not of the test period


def test_the_same_dates_written_out_are_no_other_use(tmp_path):
    source, uses_of = orders(tmp_path / "tables", days=120), []

    def tested(dates, **more):
        out = tmp_path / f"run{len(uses_of)}"
        assert run(source, out, dates=dates, **more) == 0
        uses_of.append(json.loads((out / "report.json").read_text())["test_uses"])

    tested(learndata.Dates())
    tested(learndata.Dates("Order.day", "month", 1))  # the same, written out
    tested(
        learndata.Dates(),
        choices=choose(tmp_path, columns=[{"table": "Order", "column": "Rush", "treat": "leave-out"}]),
    )
    tested(learndata.Dates(test=2))  # another period
    tested(learndata.Dates("none"))  # rows at random
    assert uses_of == [1, 1, 2, 3, 4]


def test_another_column_of_dates_is_another_use_of_the_same_period(tmp_path):
    source, uses_of = orders(tmp_path / "t", days=120, items_date=day), []
    for name in ("Order.day", "Item.checked"):
        assert run(source, tmp_path / name, dates=learndata.Dates(name)) == 0
        uses_of.append(json.loads((tmp_path / name / "report.json").read_text())["test_uses"])
    assert uses_of == [1, 2]


def test_a_date_that_no_learned_column_has_is_no_other_use(tmp_path):
    source = orders(tmp_path / "t", days=60, more={"Log": [{"id": f"l{i}", "at": day(i)} for i in range(60)]})
    for name, asked in (("a", "Log.at"), ("b", "none")):  # both hide the same rows at random
        assert run(source, tmp_path / name, dates=learndata.Dates(asked)) == 0
        assert json.loads((tmp_path / name / "report.json").read_text())["test_uses"] == 1


def test_only_a_column_treated_as_a_date_orders_the_rows(tmp_path):
    source = orders(tmp_path / "tables", days=120)

    def dates(treat=None):
        done = owndata.check_data(source, owndata.Choices((), {("Order", "day"): treat} if treat else {}))
        return [f"{d['table']}.{d['column']}" for d in done.report["dates"]]

    assert dates() == dates("date") == ["Order.day"]
    assert dates("category") == dates("leave-out") == []
    stated = json.loads((source / "database.json").read_text())
    stated["tables"]["Order"]["columns"] = {"day": "categorical"}
    (source / "database.json").write_text(json.dumps(stated))
    assert dates() == [] and dates("date") == ["Order.day"]
