"""``learn-data``: a model from a user's own tables, tested on hidden rows, in one command (#3014, docs/learn-data.md).

Steps: **check** the tables and the user's choices, as ``check-data`` does; say how long it will take (**estimate**), and ask
when that passes a limit; write the kept rows (**import**); **test**: learn without some
of the rows and predict them (``heldout.py``); **learn** the model that is saved, on all the rows; **export** it for UnBBayes;
**report**. The window computes no measure of its own: what it shows is in ``report.json``.

There is no original model to compare with. So the report never speaks of a right structure, only of what helps to predict
rows the model hasn't seen.
"""

from __future__ import annotations

import json
import time
from dataclasses import dataclass
from pathlib import Path
from typing import TextIO

import numpy as np

from . import __version__, estimate, heldout, mtheory
from .e2e import (
    InputError,
    JavaRunner,
    _java_step,
    _write_json,
    guarded,
    java_runner,
    java_side_sha256,
)
from .heldout import AGGREGATORS, BETTER, FEW, FIRM, LEAST_ROWS, UNTESTED, WORSE, Gain
from .progress import Progress
from .steps import Steps

FORMAT = "mebn-learning/own-data-report/1"
NOT_READY = "not-ready"
CELL_BYTES = 90  # memory for preparing the tables, for each cell: 34 to 85 measured, more with more columns
OUTPUTS = {
    "import": ["check"],
    "test": ["scores.json"],
    "learn": ["learned/theory.json", "learned/report.md"],
    "export": ["learned/learned.*", "learned/export-report.json", "learned/mapping.json"],
    "report": ["report.json", "report.md"],
}


class NotReadyError(InputError):
    """The tables have something left to settle: ``check-data`` lists it."""

    reason = NOT_READY


@dataclass(frozen=True)
class Limits:
    """When to ask before learning (docs/estimate.md), and whether the answer was given in advance."""

    minutes: float = estimate.MINUTES
    memory: float = estimate.MEMORY_SHARE
    go_ahead: bool = False


# --- the report ------------------------------------------------------------------------------------------------------


def _gain(g: Gain) -> dict:
    return {k: None if x is None else round(x, 6) for k, x in (("mean", g.mean), ("low", g.low), ("high", g.high))}


def scores(tables: heldout.Tables, found: dict[str, heldout.Tested]) -> dict:
    """The gains of every column on its hidden rows, without what depends on the saved model."""
    level = 100 - 5 / max(1, len(found))
    columns = []
    for c, x in found.items():
        entry = {
            "column": c,
            "group_of": x.way.groups.tables,
            "path": list(x.way.path),
            "other_paths": x.other_ways,
            "passed_over": [{"table": t, "rows": n} for t, n in x.passed_over.items()],
            "largest_group": round(x.largest, 4),
            "learned_from": [r.learned_from for r in x.rounds],
            "rows": 0,
            "groups": 0,
        }
        if x.rounds:
            who = np.concatenate([r.groups for r in x.rounds])
            gains = {
                "parents": np.concatenate([r.parents - r.frequencies for r in x.rounds]),
                "over_one_row": np.concatenate([r.parents - r.one_row for r in x.rounds]),
            }
            found_gains = heldout.gains(list(gains.values()), who, level)
            entry |= {"rows": len(who), "groups": len(np.unique(who))}
            entry |= {name: _gain(g) for name, g in zip(gains, found_gains)}
        entry["read"] = sorted([a, list(links)] for a, links in {arc for r in x.rounds for arc in r.arcs})
        columns.append(entry)
    dates = [f"{t}.{c}" for t, found_dates in tables.whole.dates.items() for c in found_dates]
    return {"level": level, "date_columns": dates, "columns": columns}


def _count(n: int, what: str) -> str:
    return f"{n:,} {what}" + ("" if n == 1 else "s")


def build_report(done: dict, theory: dict, settings: dict, checked: dict) -> dict:
    """``report.json``: the scores, a label for each column, the arcs of the saved model, and what may be said about it all."""
    parents = {  # the same parent over another link is another arc
        c: sorted({(f["attr"], tuple(step["fk"] for step in f["path"])) for f in x["map"]["features"]})
        for c, x in theory["families"].items()
    }
    columns = []
    for s in done["columns"]:
        entry = {k: v for k, v in s.items() if k != "read"}
        if s["rows"]:
            p = s["parents"]
            g = Gain(p["mean"], p["low"], p["high"], s["groups"])
            entry["label"] = heldout.label(g, bool(s["read"] or parents[s["column"]]))
        else:
            entry["label"] = UNTESTED
        columns.append(entry)
    read = {s["column"]: s["read"] for s in done["columns"]}
    # What was seen of a lookup table is all that the test had of it
    few = {(s["column"], x["table"]): x for s in done["columns"] for x in s["passed_over"]}
    arcs = [
        {
            "parent": p,
            "links": list(links),
            "child": c,
            "tested": [p, list(links)] in read[c],
            "within": few.get((c, p.split(".", 1)[0])),
        }
        for c, found in parents.items()
        for p, links in found
    ]
    report = {
        "format": FORMAT,
        "version": __version__,
        **settings,
        "check": checked,
        "score": "from-parents",
        "level": round(done["level"], 4),
        "columns": columns,
        "arcs": arcs,
        "date_columns": done["date_columns"],
    }
    return report | {"says": _says(report)}


def _says(r: dict) -> dict:
    """The sentences of the report. ``headline`` is a count or says that there is none."""
    columns, dates = r["columns"], r["date_columns"]
    better = [c for c in columns if c["label"] == BETTER]
    most_rows = max((c["rows"] for c in columns), default=0)
    most_groups = max(columns, key=lambda c: c["groups"], default=None)
    notes = []
    if not columns:
        found = "This model is untested: your tables have no column to learn"
    elif not most_rows:
        found = "This model is untested: all the rows are linked to each other, so none can be hidden"
    elif most_rows < LEAST_ROWS:
        found = f"This model is untested: there are only {_count(most_rows, 'row')} to test it on, and it takes {LEAST_ROWS}"
    elif most_groups["groups"] < FIRM:
        found = "There isn't enough data to say how well it predicts"
        of = " and ".join(most_groups["group_of"])
        notes.append(
            f"Too few separate groups for a firm answer. A group is a row of {of} with every row that points to it. You "
            f"have {most_groups['groups']}, and it takes {FIRM}."
        )
    elif better:
        of = f"{len(better)} of your {len(columns)} columns" if len(columns) > 1 else "your column"
        found = f"It predicts {of} better than {'their' if len(columns) > 1 else 'its'} overall frequencies, from {'their' if len(columns) > 1 else 'its'} parents"
    else:
        found = "It doesn't predict any column better than its overall frequencies"
        notes.append(
            "The arcs it found didn't help on hidden rows."
            if r["arcs"] or any(c["label"] != heldout.NO_BETTER for c in columns)
            else "It found no column that helps predict another."
        )
    if not most_rows:
        pass  # no row was hidden, at random or otherwise
    elif dates:
        # Rows of the same days are alike, so a good result on random rows says little about later ones
        notes = [f"On rows hidden at random: {found[0].lower()}{found[1:]}.", *notes]
        found = "Not tested on later rows"
        notes.append(f"Your tables have dates ({', '.join(dates)}), and this version can only hide rows at random.")
    else:
        notes.append("Your tables have no dates, so the hidden rows were picked at random.")
    if better and any(c["label"] not in (BETTER, UNTESTED) for c in columns):
        notes.append(
            "For a column that isn't called better: its parents don't predict it better than its overall frequencies. "
            "Evidence about other columns may still help."
        )
    if any(c["label"] == WORSE for c in columns):
        worse = ", ".join(c["column"] for c in columns if c["label"] == WORSE)
        notes.append(f"On these rows, the model did worse than the overall frequencies, from the parents: {worse}.")
    lookups: dict[str, int] = {}
    for x in (x for c in columns if c["rows"] for x in c["passed_over"]):
        lookups[x["table"]] = max(x["rows"], lookups.get(x["table"], 0))
    for t, n in lookups.items():
        new = dict.fromkeys(
            g for c in columns if c["rows"] for x in c["passed_over"] if x["table"] == t for g in c["group_of"]
        )
        notes.append(
            f"The tested rows lead to only {_count(n, 'row')} of {t}, too few to test on others. So the test is on new rows of {' and '.join(new)} within the same "
            f"{_count(n, 'row')} of {t}. This says nothing about other rows of {t}."
        )
    if any(c["other_paths"] and c["rows"] for c in columns):
        notes.append(
            "Rows in different groups can still point to the same row of another table, so the ranges can be somewhat too "
            "narrow."
        )
    left_out, unused = r["check"]["rows_left_out"], r["check"]["links_not_used"]
    if left_out:
        notes.append(
            f"{_count(left_out, 'row')} of your tables {'was' if left_out == 1 else 'were'} left out: check/import-report.md says why."
        )
    if unused:
        notes.append(
            f"Not used as {'a link' if len(unused) == 1 else 'links'}: {', '.join(unused)}. check/import-report.md says why."
        )
    again = (
        "The saved model was learned again on all the rows, with the same choices. The scores come from before that."
    )
    if most_rows:
        notes.append(again)
    return {"headline": found + ".", "notes": notes}


LABELS = {BETTER: "Better", WORSE: "Worse", "not-clear": "Not clear", "no-better": "No better", UNTESTED: "Untested"}


def _range(g: dict | None) -> str:
    if g is None:
        return "–"
    said = f"{g['mean']:.2f}"
    return said if g["low"] is None else f"{said} ({g['low']:.2f} to {g['high']:.2f})"


def _by(c: dict) -> str:
    """The table whose rows make the groups, and the links that lead there when there is more than one way."""
    return " and ".join(c["group_of"]) + (f" ({' → '.join(c['path'])})" if c["other_paths"] and c["path"] else "")


def _how_tested(arc: dict) -> str:
    if not arc["tested"]:
        return ": **not tested**, no tested model had it"
    few = arc["within"]
    return f": tested only within the same {_count(few['rows'], 'row')} of {few['table']}" if few else ""


def render(r: dict) -> str:
    """``report.md``."""
    level = f"{r['level']:.1f}".removesuffix(".0")
    lines = [f"# {r['says']['headline'].removesuffix('.')}", ""]
    lines += [x for note in r["says"]["notes"] for x in (note, "")]
    lines += [
        "## Each column, from its parents",
        "",
        (
            "Each column is predicted from its parents only, on rows the model hadn't seen. The gain is the drop in log-loss against "
            "the column's overall frequencies: confident mistakes cost most, and more is better."
        ),
        "",
        f"| Column | From its parents | Gain ({level}% range) | Over the one-row method | Tested on |",
        "|---|---|---|---|---|",
    ]
    for c in r["columns"]:
        none = c["label"] in ("no-better", UNTESTED)
        tested = f"{_count(c['rows'], 'row')}, {_count(c['groups'], 'group')} by {_by(c)}"
        lines.append(
            f"| {c['column']} | {LABELS[c['label']]} | {'none' if none else _range(c.get('parents'))} | "
            f"{'none' if none else _range(c.get('over_one_row'))} | {tested if c['rows'] else 'no rows'} |"
        )
    lines += [
        "",
        (
            f"*Better* and *Worse* need at least {FIRM} separate groups and a range wholly on one side of zero. Below {FEW} groups there is no "
            "range. The range resamples whole groups, and is wider with more columns. The one-row method looks at one linked row at a time."
        ),
        "",
        "## The arcs of the saved model",
        "",
    ]
    lines += [
        f"- {a['parent']} → {a['child']}"
        + (f", over {' and '.join(a['links'])}" if a["links"] else "")
        + _how_tested(a)
        for a in r["arcs"]
    ] or ["None."]
    return "\n".join(lines) + "\n"


# --- the run ---------------------------------------------------------------------------------------------------------


def run(
    source: str | Path,
    out: str | Path,
    choices: str | Path | None = None,
    seed: int = 0,
    max_parents: int = 2,
    min_support: int = 20,
    classpath: str | None = None,
    java: str | None = None,
    runner: JavaRunner | None = None,
    events: TextIO | None = None,
    limits: Limits = Limits(),
) -> int:
    """Learn from ``source`` into the new or empty folder ``out`` and return the exit code: 0 done, 2 for what the user can
    settle (the tables, a choice, Java), 3 when a file can't be written, 4 when a step fails, 5 when it would pass a limit and
    nobody said to go ahead."""
    progress = Progress(events)
    given = (Path(source), Path(out), choices, seed, max_parents, min_support, classpath, java, runner)
    return guarded(progress, lambda: _steps(*given, limits, events is None, Steps(progress, OUTPUTS)))


def _agreed(
    tables: heldout.Tables, planned: heldout.Plan, max_parents: int, limits: Limits, terminal: bool, steps
) -> dict:
    """The step ``estimate``: the time of all the learnings, those of the test and the last one, and the question if that or
    the memory passes a limit. Raises :class:`estimate.NotAgreedError`."""
    data = tables.whole
    times = {c: 1 + n for c, n in planned.learnings(tables).items()}
    memory = estimate.computer_memory()
    prepared = CELL_BYTES * sum(
        len(t.columns) * len(next(iter(t.data.values()), ())) for t in tables.db.tables.values()
    )

    def measure(most: float | None) -> dict:
        est = estimate.estimate(
            data.schema,
            data.order,
            data.skeleton,
            data.values,
            max_parents,
            aggregators=AGGREGATORS,
            learnings=times,
            most_bytes=None if most is None else most - prepared,
        )
        for e in est["parents"].values():
            e["bytes"] += prepared
        if est["parents"][str(max_parents)]["seconds"] is not None:
            # Each round also prepares the tables again, which takes longer than learning when there are many rows
            t = time.perf_counter()
            tables.seen_by_learning({x: np.zeros(n, bool) for x, n in data.skeleton.n.items()})
            est["prepare"] = len(planned.rounds) * (time.perf_counter() - t)
            for e in est["parents"].values():
                e["seconds"] += est["prepare"]
        return est

    with steps.progress.step("estimate") as detail:
        est = measure(None if limits.go_ahead or memory is None else limits.memory * memory)
        over = estimate.over(est, memory, limits.minutes, limits.memory)
        detail.update({k: est[k] for k in ("max_parents", "learnings", "parents")}, over=over)
    for k, e in est["parents"].items():
        print(f"With {k} parents: {estimate.words(e)}", flush=True)
    while over and not limits.go_ahead:
        if not estimate.asked(est, memory, over, limits.minutes, limits.memory, terminal):
            raise estimate.NotAgreedError
        if est["parents"][str(max_parents)]["seconds"] is not None:
            break
        est = measure(None)  # the memory is fine: now the time can be measured
        over = [x for x in estimate.over(est, memory, limits.minutes, limits.memory) if x == estimate.TIME]
    return est


def _steps(
    source, out, choices, seed, max_parents, min_support, classpath, java, runner, limits, terminal, steps
) -> str:
    from . import owndata
    from .learn import learn_theory
    from .report import render_report

    with steps.first("check") as detail:
        if max_parents not in (2, 3):
            raise InputError("--max-parents is 2 or 3")
        if out.exists() and not out.is_dir():
            raise InputError(f"{out.name}: this is a file; choose a new or empty folder")
        if out.is_dir() and any(out.iterdir()):
            raise InputError(f"{out.name}: this folder isn't empty; choose a new or empty one")
        try:
            owndata.check_place(source, out)
            done = owndata.check_data(source, owndata.read_choices(choices) if choices else None)
        except ValueError as e:
            raise InputError(e) from None
        if not done.loaded:
            left = "\n".join(f"TO SETTLE {x}" for x in done.report["to_settle"])
            raise NotReadyError(f"the tables aren't ready to learn from; 'check-data' has the details\n{left}")
        java_side = None
        if runner is None:  # before any work: without Java there is no model to open
            runner = java_runner(classpath, java)
            java_side = java_side_sha256(classpath)
        settings = {"seed": seed, "max_parents": max_parents, "min_support": min_support, "aggregators": AGGREGATORS}
        settings = json.loads(json.dumps(settings))
        checked = {
            "rows_left_out": sum(t["left_out"] for t in done.report["tables"] if t.get("left_out")),
            "links_not_used": [f"{k['table']}.{'+'.join(k['columns'])}" for k in done.report["links"] if not k["used"]],
        }
        data = done.loaded
        tables = heldout.Tables(done.db, done.links, data)
        planned = heldout.plan(tables, seed)
        detail.update(tables=len(data.schema.types), rows=sum(data.skeleton.n.values()), columns=len(data.order))
    est = _agreed(tables, planned, max_parents, limits, terminal, steps)
    seconds = est["parents"][str(max_parents)]["seconds"]
    # Only now, so that a "no" leaves no folder behind
    steps.open(out, {"command": "learn-data", "version": __version__, "settings": settings, "java_side": java_side})
    with steps.step("import"):
        owndata.write_check(done, out / "check")
    with steps.step("test") as detail:
        start = time.perf_counter()

        def on_round(k: int, of: int) -> None:
            """The rounds that are done say how long the others take, and before the first one, the estimate does."""
            left = (time.perf_counter() - start) / (k - 1) * (of - k + 1) if k > 1 else seconds
            steps.progress.update(round=k, of=of, seconds_left=round(left, 3))

        found = heldout.score_hidden_rows(tables, seed, max_parents, on_round, planned)
        tested = scores(tables, found)
        _write_json(out / "scores.json", tested)
    learned = out / "learned"
    with steps.step("learn") as detail:
        learned.mkdir()
        theory = learn_theory(
            data.schema,
            data.order,
            data.skeleton,
            data.values,
            max_parents=max_parents,
            min_support=min_support,
            aggregators=list(AGGREGATORS),
        )
        (learned / "theory.json").write_text(json.dumps(theory, indent=2) + "\n", encoding="utf-8")
        (learned / "report.md").write_text(render_report(theory), encoding="utf-8")
        detail["arcs"] = sum(len(f["map"]["features"]) for f in theory["families"].values())
    with steps.step("export"):
        args = mtheory.export_args(
            learned / "theory.json",
            learned / "learned.ubf",
            None,
            learned / "export-report.json",
            None,
            out / "check" / owndata.DATA_FOLDER,
            learned / "mapping.json",
        )
        _java_step(runner, "export", args, mtheory.MAIN_CLASS, out)
    with steps.step("report") as detail:
        report = build_report(tested, theory, settings, checked)
        _write_json(out / "report.json", report)
        (out / "report.md").write_text(render(report), encoding="utf-8")
        detail["better"] = sum(c["label"] == BETTER for c in report["columns"])
    return f"{report['says']['headline']}\nwrote {out} (report.md, report.json, learned/learned.ubf)"
