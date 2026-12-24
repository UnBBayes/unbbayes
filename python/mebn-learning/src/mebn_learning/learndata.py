"""``learn-data``: a model from a user's own tables, tested on hidden rows, in one command (#3014, docs/learn-data.md).

Steps: **check** the tables and the user's choices, as ``check-data`` does; say how long it will take (**estimate**), and ask
when that passes a limit; write the kept rows (**import**); **test**: learn without some
of the rows and predict them (``heldout.py``); **learn** the model that is saved, on all the rows; **export** it for UnBBayes;
**halves**: learn again on random halves, to see which of its arcs come back; **report**. The window computes no measure of its own: what it shows is in ``report.json``.

A run that stopped can go on in its folder (``go_on``, ``--continue``), as ``e2e`` can: the finished steps are kept (steps.py).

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

from . import __version__, estimate, heldout, mtheory, uses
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
from .steps import Steps, is_new

FORMAT = "mebn-learning/own-data-report/1"
NOT_READY = "not-ready"
NOT_THERE = "Not available for this group: the test rounds cut the numbers into different groups"
SAID_KEPT = 0.4  # a half is said to keep few rows below this part of them: about 0.5 with one link to the halved table, 0.25 with two
SAME = 0.5  # arcs say the same thing when their own gains add up to less than this part of the column's gain (#3458)
CELL_BYTES = 200  # memory for preparing the tables again and again, for each cell: 56 to 186 measured
OUTPUTS = {
    "import": ["check"],
    "test": ["scores.json", "uses.json"],
    "learn": ["learned/theory.json", "learned/report.md"],
    "export": ["learned/learned.*", "learned/export-report.json", "learned/mapping.json"],
    "halves": ["halves.json", "reversed.json"],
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
            "passed_over": [{"table": t, "rows": p.rows, "groups": p.groups} for t, p in x.passed_over.items()],
            "largest_group": round(x.largest, 4),
            "learned_from": [r.learned_from for r in x.rounds],
            "rows": 0,
            "groups": 0,
            "read_by": sorted({d for r in x.rounds for d in r.read_by}),
            "picks": [vars(p) for p in heldout.picks(tables, c, x)],
            "arcs": [],
        }
        if x.rounds:
            who = np.concatenate([r.groups for r in x.rounds])
            gains = {
                "given_all": np.concatenate(
                    [r.given_all[np.arange(len(r.rows)), r.values] - r.frequencies for r in x.rounds]
                ),
                "parents": np.concatenate([r.parents - r.frequencies for r in x.rounds]),
                "over_one_row": np.concatenate([r.parents - r.one_row for r in x.rounds]),
            }
            # A round that didn't have the arc gained nothing from it
            arcs = sorted({arc for r in x.rounds for arc in r.arcs})
            own = [np.concatenate([r.arcs.get(arc, np.zeros(len(r.rows))) for r in x.rounds]) for arc in arcs]
            found_gains = heldout.gains([*gains.values(), *own], who, level)
            entry |= {"rows": len(who), "groups": len(np.unique(who))}
            entry |= {name: _gain(g) for name, g in zip(gains, found_gains)}
            entry["arcs"] = [
                {"parent": p, "links": list(links), "own_gain": _gain(g)}
                for (p, links), g in zip(arcs, found_gains[len(gains) :])
            ]
        columns.append(entry)
    dates = [f"{t}.{c}" for t, found_dates in tables.whole.dates.items() for c in found_dates]
    return {"level": level, "date_columns": dates, "columns": columns}


def _count(n: int, what: str) -> str:
    return f"{n:,} {what}" + ("" if n == 1 else "s")


def saved_arcs(theory: dict) -> dict[str, list[heldout.Arc]]:
    """The arcs of the saved model, by column. The same parent over another link is another arc."""
    return {
        c: sorted(
            {
                (f["attr"], tuple(("" if step["fwd"] else "~") + step["fk"] for step in f["path"]))
                for f in x["map"]["features"]
            }
        )
        for c, x in theory["families"].items()
    }


def count_halves(tables: heldout.Tables, found: dict[str, heldout.Tested], arcs: dict, **more) -> list[dict]:
    """Every arc of the saved model with its counts, the tables that it goes ``through``, its parent's last, and ``same_as``: the
    links it is known by in ``scores``, which are other ones when two paths lead to the same rows."""
    schema = tables.whole.schema

    def through(links: tuple[str, ...]) -> list[str]:
        return [schema.fk(x[1:]).src if x.startswith("~") else schema.fk(x).dst for x in links]

    known = {
        c: {a: (a[0], tables.first_links(tables.whole.schema.attr(c).etype)[a[1]]) for a in x} for c, x in arcs.items()
    }
    counts = heldout.count_halves(tables, found, {c: list(dict.fromkeys(x.values())) for c, x in known.items()}, **more)
    return [
        {
            "parent": p,
            "links": list(links),
            "child": c,
            "same_as": list(first[1]),
            "through": through(links),
            "halves": [
                {"of": f.tables, "found": f.times, "kept": round(f.kept, 4)} for f in counts.get((c, first), [])
            ],
        }
        for c, x in known.items()
        for (p, links), first in x.items()
    ]


def build_report(
    done: dict, halves: list[dict], settings: dict, checked: dict, reversed_order: dict, test_uses: int | None = 1
) -> dict:
    """``report.json``: the scores, a label for each column, the arcs of the saved model with what supports each one, and what
    may be said about it all."""
    columns, arcs = [], []
    has_arc = {a["child"] for a in halves}
    is_parent = {a["parent"] for a in halves}
    for s in done["columns"]:
        entry = {k: v for k, v in s.items() if k not in ("arcs", "read_by")}
        if s["rows"]:

            def label(score: str, arcs: bool, s=s) -> str:
                p = s[score]
                return heldout.label(Gain(p["mean"], p["low"], p["high"], s["groups"]), arcs)

            to = bool(s["arcs"]) or s["column"] in has_arc
            entry["label"] = label("given_all", to or bool(s["read_by"]) or s["column"] in is_parent)
            entry["label_from_parents"] = label("parents", to)
            if (
                entry["label"] == heldout.NO_BETTER
            ):  # every row of a round has the same probability, which ranks nothing
                entry["picks"] = []
        else:
            entry["label"] = entry["label_from_parents"] = UNTESTED
        columns.append(entry)
    tested = {(s["column"], a["parent"], tuple(a["links"])): a["own_gain"] for s in done["columns"] for a in s["arcs"]}
    groups = {s["column"]: s["groups"] for s in done["columns"]}
    # What was seen of a lookup table is all that the test had of it
    few = {s["column"]: s["passed_over"] for s in done["columns"]}
    for a in halves:
        own = tested.get((a["child"], a["parent"], tuple(a["same_as"])))
        arcs.append(
            {
                **{k: a[k] for k in ("parent", "links", "child")},
                "tested": own is not None,
                "within": min(
                    (x for x in few[a["child"]] if x["table"] in a["through"]), key=lambda x: x["rows"], default=None
                ),
                "own_gain": own,
                "helps": own is not None
                and heldout.helps(Gain(own["mean"], own["low"], own["high"], groups[a["child"]])),
                "found": min((h["found"] for h in a["halves"]), default=None),
                "halves": a["halves"],
            }
        )
    same, together = _no_arc_alone(columns, arcs)
    report = {
        "format": FORMAT,
        "version": __version__,
        **settings,
        "check": checked,
        "score": "given-all-known",
        "test_uses": test_uses,
        "level": round(done["level"], 4),
        "columns": columns,
        "halves": heldout.HALVES,
        "arcs": arcs,
        "reversed_order": reversed_order,
        "same_information": same,
        "only_together": together,
        "date_columns": done["date_columns"],
    }
    return report | {"says": _says(report)}


def _no_arc_alone(columns: list[dict], arcs: list[dict]) -> tuple[list[str], list[str]]:
    """The columns that are predicted better from their parents, by arcs of which none is seen to help beyond the others. First those whose arcs say the
    same thing: without one of them, the others do its work, so the own gains add up to less than :data:`SAME` of the column's gain.
    Then the rest: the gains of two weak causes add up to about the whole, but each is too small for this much data."""
    same, together = [], []
    for c in columns:
        own = [a for a in arcs if a["child"] == c["column"]]
        if c["label_from_parents"] == BETTER and len(own) > 1 and all(a["tested"] and not a["helps"] for a in own):
            alike = sum(a["own_gain"]["mean"] for a in own) < SAME * c["parents"]["mean"]
            (same if alike else together).append(c["column"])
    return same, together


def _names(columns: list[str]) -> str:
    *others, last = columns
    return f"{', '.join(others)} and {last}" if others else last


def _together(r: dict, column: str, same: bool) -> str:
    """The sentence about a column of :func:`_no_arc_alone`, in the words of the design page."""
    parents = [a["parent"] for a in r["arcs"] if a["child"] == column]
    *others, last = dict.fromkeys(parents)
    if others:
        arcs = f"The arcs from {', '.join(others)} and {last}"
    else:  # one column, over different links
        arcs = f"The {'two' if len(parents) == 2 else len(parents)} arcs from {last}"
    if not same:
        return f"{arcs} to {column} help together, but it isn't clear how much each one adds."
    enough = "either one" if len(parents) == 2 else "fewer of them"
    return f"{arcs} to {column} say much the same thing: together they help, and {enough} may be enough."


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
        found = f"It predicts {of} better than {'their' if len(columns) > 1 else 'its'} overall frequencies"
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
        alone = [c["column"] for c in columns if c["label"] == heldout.NO_BETTER]
        unsure = [c["column"] for c in columns if c["label"] == heldout.NOT_CLEAR]
        worse = [c["column"] for c in columns if c["label"] == WORSE]
        notes.append(f"Don't rely on this model to predict {_names([*alone, *unsure, *worse])}.")
        if alone:
            notes[-1] += (
                f" It found nothing that goes with {_names(alone)}, so there it can only repeat how often each value occurs."
            )
        if unsure:
            whose = "the column's" if len(unsure) == 1 else "their"
            notes[-1] += (
                f" For {_names(unsure)}, the test doesn't show that it does better than {whose} overall frequencies."
            )
    if most_rows and r["test_uses"] is None:
        notes.append(
            "This run couldn't be added to the count of uses of the test rows, because UnBBayes' settings folder can't be written."
        )
    elif most_rows and r["test_uses"] > 1:
        notes.append(
            f"These rows were used to test {r['test_uses']} times on this computer, with other choices each time. The score is no longer "
            "independent: choices made after seeing a score fit the rows it came from."
        )
    if any(c["label"] == WORSE for c in columns):
        worse = ", ".join(c["column"] for c in columns if c["label"] == WORSE)
        notes.append(f"On these rows, the model did worse than the overall frequencies: {worse}.")
    lookups: dict[str, dict] = {}  # of several columns, the largest numbers
    for x in (x for c in columns if c["rows"] for x in c["passed_over"]):
        before = lookups.get(x["table"], x)
        groups = None if x["groups"] is None else max(x["groups"], before["groups"])
        lookups[x["table"]] = {"rows": max(x["rows"], before["rows"]), "groups": groups}
    for t, x in lookups.items():
        n, of = x["rows"], x["groups"]
        new = dict.fromkeys(
            g for c in columns if c["rows"] for x in c["passed_over"] if x["table"] == t for g in c["group_of"]
        )
        if of is None:
            why = f"The tested rows lead to only {_count(n, 'row')} of {t}, too few to test on others. So the"
        elif of == 1:
            why = f"All rows of {t} that are used are linked to each other, so none can be hidden. The"
        else:
            why = f"The rows of {t} that are used make only {of} separate groups, too few to test on others. The"
        notes.append(
            f"{why} test is on new rows of {' and '.join(new)} within the same {_count(n, 'row')} of {t}. This says nothing about other rows "
            f"of {t}."
        )
    if any(c["other_paths"] and c["rows"] for c in columns):
        notes.append(
            "Rows in different groups can still point to the same row of another table, so the ranges can be somewhat too "
            "narrow."
        )
    notes += [_together(r, c, same=True) for c in r["same_information"]]
    notes += [_together(r, c, same=False) for c in r["only_together"]]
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


def _over(links: list[str]) -> str:
    said = [x if not x.startswith("~") else f"{x[1:]} backwards" for x in links]
    return f", over {' and '.join(said)}" if said else ""


def _arc_table(arcs: list[dict], level: str, halves: int) -> list[str]:
    lines = [f"| Arc | Does it help? | Own gain ({level}% range) | Found again in |", "|---|---|---|---|"]
    for a in arcs:
        helps = "✓ Helps" if a["helps"] else "? Not clear" if a["tested"] else "**Not tested**, no tested model had it"
        if a["tested"] and a["within"]:
            helps += f", tested only within the same {_count(a['within']['rows'], 'row')} of {a['within']['table']}"
        again = "–"
        if a["halves"]:
            least = min(a["halves"], key=lambda h: h["found"])
            again = f"{least['found']} of {halves} random halves of {' and '.join(least['of'])}"
            if least["kept"] < SAID_KEPT:
                again += f", each with about {least['kept']:.0%} of the rows"
        lines.append(
            f"| {a['parent']} → {a['child']}{_over(a['links'])} | {helps} | {_range(a['own_gain'])} | {again} |"
        )
    return [
        *lines,
        "",
        (
            "**✓ Helps** means that the arc helps beyond the column's other arcs: the column was learned again from those only, and both were "
            f"scored on the same hidden rows. It needs at least {FIRM} separate groups and a range wholly above zero. **?** means that it isn't clear "
            "that the arc adds anything. Another column could sometimes take an arc's place."
        ),
        "",
        (
            f"**Found again:** the learner ran on {halves} random halves of the groups. When an arc goes through a table where many rows share one row, "
            "it also ran on halves of that table, and the lowest count is shown."
        ),
    ]


def _pick_table(columns: list[dict]) -> list[str]:
    return [
        "## Would it help you pick?",
        "",
        (
            "For each value, the tested rows that the model ranks highest, a tenth of them, and how many of those have the value. A group of "
            "numbers has the limits of the saved model. Each round of the test cuts the numbers at slightly different points, which makes the "
            "ranking a little less sharp. When many rows are equally likely, they share the places."
        ),
        "",
        "| Column | Value | Ranked highest | Have the value | At random |",
        "|---|---|---|---|---|",
        *(
            f"| {c['column']} | {p['value']} | {p['rows']:,} | "
            + (f"{p['found']:,}" if p["found"] is not None else NOT_THERE)
            + f" | about {p['at_random']:.1f} |"
            for c in columns
            for p in c["picks"]
        ),
    ]


def render(r: dict) -> str:
    """``report.md``."""
    level = f"{r['level']:.1f}".removesuffix(".0")
    lines = [f"# {r['says']['headline'].removesuffix('.')}", ""]
    lines += [x for note in r["says"]["notes"] for x in (note, "")]
    lines += [
        "## Each column, given everything else that is known",
        "",
        (
            "Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't "
            "seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better."
        ),
        "",
        f"| Column | Prediction | Gain ({level}% range) | Tested on |",
        "|---|---|---|---|",
    ]
    for c in r["columns"]:
        none = c["label"] in ("no-better", UNTESTED)
        tested = f"{_count(c['rows'], 'row')}, {_count(c['groups'], 'group')} by {_by(c)}"
        lines.append(
            f"| {c['column']} | {LABELS[c['label']]} | {'none' if none else _range(c.get('given_all'))} | "
            f"{tested if c['rows'] else 'no rows'} |"
        )
    lines += [
        "",
        (
            f"*Better* and *Worse* need at least {FIRM} separate groups and a range wholly on one side of zero. Below {FEW} groups there is no "
            "range. The range resamples whole groups, and is wider with more columns."
        ),
        *(
            ["", f"These rows were used to test {_count(r['test_uses'], 'time')} on this computer."]
            if r["test_uses"]
            else []
        ),
        "",
        "## Each column, from its parents only",
        "",
        (
            "What the arcs to a column say about it. The one-row method is a simpler one, which looks at one linked row at a time. It reads "
            "only parents too."
        ),
        "",
        f"| Column | From its parents | Gain ({level}% range) | Over the one-row method |",
        "|---|---|---|---|",
    ]
    for c in r["columns"]:
        none = c["label_from_parents"] in ("no-better", UNTESTED)
        lines.append(
            f"| {c['column']} | {LABELS[c['label_from_parents']]} | {'none' if none else _range(c.get('parents'))} | "
            f"{'none' if none else _range(c.get('over_one_row'))} |"
        )
    if any(c["picks"] for c in r["columns"]):
        lines += ["", *_pick_table(r["columns"])]
    lines += [
        "",
        "## The arcs of the saved model",
        "",
    ]
    lines += _arc_table(r["arcs"], level, r["halves"]) if r["arcs"] else ["None."]
    if r["arcs"]:
        x = r["reversed_order"]
        lines += [
            "",
            f"With the column order reversed, {x['joined']} of the {x['of']} still join the same two columns.",
        ]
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
    go_on: bool = False,
) -> int:
    """Learn from ``source`` into the new or empty folder ``out``, or with ``go_on`` go on with the run that stopped there, and return the exit code: 0 done, 2 for what the user can
    settle (the tables, a choice, Java), 3 when a file can't be written, 4 when a step fails, 5 when it would pass a limit and
    nobody said to go ahead."""
    progress = Progress(events)
    given = (Path(source), Path(out), choices, seed, max_parents, min_support, classpath, java, runner)
    return guarded(progress, lambda: _steps(*given, limits, go_on, events is None, Steps(progress, OUTPUTS)))


def _read_json(path: Path) -> dict | list:
    return json.loads(path.read_text(encoding="utf-8"))


def _choices(done, settings: dict) -> dict:
    """What the user can change that changes the scores: when any of it is another, a test is another use of its rows (uses.py). As it was
    applied, so that a choice that is written down and the same one by default are one."""
    r = done.report
    return {
        "keys": {t["table"]: t["key"] for t in r["tables"] if t["used"]},
        "links": [[k["table"], k["columns"], k["references"], k["ref_columns"], k["used"]] for k in r["links"]],
        "problems": [[p["problem"], p["table"], p["columns"], p.get("references"), p["choice"]] for p in r["problems"]],
        "columns": [[c["table"], c["column"], c["treat"]] for c in r["columns"] if c["learn"]],
        **{k: settings[k] for k in ("seed", "max_parents")},
    }


def _agreed(
    tables: heldout.Tables, planned: heldout.Plan, max_parents: int, limits: Limits, terminal: bool, steps
) -> dict:
    """The step ``estimate``: the time of all the learnings that are left, those of the test and the last one, and the question if that
    or the memory passes a limit. Raises :class:`estimate.NotAgreedError`."""
    data = tables.whole
    test, learn, halve = (not steps.finished(x) for x in ("test", "learn", "halves"))
    if not (test or learn or halve):
        steps.progress.kept("estimate", {})
        return {}
    rounds, halves = planned.learnings(tables), planned.halves(tables)
    # The saved model and the reversed order each learn every column once
    times = {c: test * rounds[c] + learn + halve * (1 + halves[c]) for c in rounds}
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
            # Each round and each half also prepares the tables again, all their rows, which takes longer than learning when there are many
            t = time.perf_counter()
            tables.seen_by_learning({x: np.zeros(n, bool) for x, n in data.skeleton.n.items()})
            groups = len({id(heldout._groups(columns)) for columns, _ in planned.rounds})
            est["prepare"] = (test * len(planned.rounds) + halve * groups * heldout.HALVES) * (time.perf_counter() - t)
            if test and est["columns"]:
                # The one-row method tries every pair too, whatever the limit: timed for the column with most of them, once a round for each
                pairs = {c["column"]: c["parents"]["2"]["sets"] for c in est["columns"]}
                most = max(pairs, key=pairs.get)
                each = heldout.time_one_row(tables, most) / max(pairs[most], 1)
                est["one_row"] = each * sum(pairs[c] for columns, _ in planned.rounds for c in columns)
            for e in est["parents"].values():
                e["seconds"] += est["prepare"] + est.get("one_row", 0.0)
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
    source, out, choices, seed, max_parents, min_support, classpath, java, runner, limits, go_on, terminal, steps
) -> str:
    from . import owndata
    from .learn import learn_theory
    from .report import render_report

    with steps.first("check") as detail:
        if max_parents not in (2, 3):
            raise InputError("--max-parents is 2 or 3")
        if out.exists() and not out.is_dir():
            raise InputError(f"{out.name}: this is a file; choose a new or empty folder")
        go_on = go_on and not is_new(out)
        if not go_on and not is_new(out):
            raise InputError(
                f"{out.name}: this folder isn't empty; choose a new or empty one, or go on with the run in it (--continue)"
            )
        try:
            owndata.check_place(source, out)
            done = owndata.check_data(source, owndata.read_choices(choices) if choices else None)
        except ValueError as e:
            raise InputError(e) from None
        if not done.loaded:
            left = "\n".join(f"TO SETTLE {x}" for x in done.report["to_settle"])
            raise NotReadyError(
                f"the tables aren't ready to learn from. Run 'check-data', and give your choices with --choices\n{left}"
            )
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
        # What has to be the same for a run to go on. ``--java`` isn't in it: another Java is what mends a run that found no good one
        record = {
            "command": "learn-data",
            "inputs": dict(sorted(done.source.db.inputs.items())),
            "choices": uses.fingerprint([done.choices, sorted(done.choices.treat.items()), done.choices.order]),
            "settings": settings,
            "versions": {"mebn_learning": __version__, "numpy": np.__version__},
            "java_side": java_side,
        }
        if go_on:
            steps.open(out, record, go_on)
    est = _agreed(tables, planned, max_parents, limits, terminal, steps)
    seconds = est["parents"][str(max_parents)]["seconds"] if est else 0.0
    if not go_on:  # only now, so that a "no" leaves no folder behind
        steps.open(out, record)
    if not steps.kept("import"):
        with steps.step("import"):
            owndata.write_check(done, out / "check")
    in_test, in_halves = (sum(x.values()) for x in (planned.learnings(tables), planned.halves(tables)))
    start, spent = time.perf_counter(), None
    if not steps.kept("test"):
        with steps.step("test") as detail:
            after = (in_halves + 2 * len(data.order)) / max(in_test, 1e-9)  # the work after the rounds, in tests

            def on_round(k: int, of: int) -> None:
                """The rounds that are done say how long the rest of the run takes, and before the first one, the estimate does."""
                nonlocal spent
                spent = time.perf_counter() - start
                left = spent / (k - 1) * (of - k + 1 + of * after) if k > 1 else seconds
                steps.progress.update(round=k, of=of, seconds_left=round(left, 3))

            tested = scores(tables, heldout.score_hidden_rows(tables, seed, max_parents, on_round, planned))
            _write_json(out / "scores.json", tested)
            # Counted as soon as there is a score to see. When nothing could be tested, no row was used
            used = (
                uses.count(uses.of_data(done.source.db), _choices(done, settings))
                if any(c["rows"] for c in tested["columns"])
                else 0
            )
            _write_json(out / "uses.json", {"test_uses": used})
            spent = time.perf_counter() - start
    learned = out / "learned"
    if not steps.kept("learn"):
        with steps.step("learn") as detail:
            learned.mkdir(exist_ok=True)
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
    if not steps.kept("export"):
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
    if not steps.kept("halves"):
        with steps.step("halves"):
            theory = json.loads((learned / "theory.json").read_text(encoding="utf-8"))
            start = time.perf_counter()
            # Before the first half: from the rounds, or from the estimate if those were kept. A half learns from about half of the rows
            one = (seconds / max(in_halves, 1.0) if spent is None else spent / max(in_test, 1.0)) / 2

            def on_half(k: int, of: int, learned: int, to_learn: int) -> None:
                """As in the rounds, by the columns learned. The arcs are known by now, so halves of shared tables count from the first one."""
                each = (time.perf_counter() - start) / learned if learned else one
                left = each * (to_learn - learned)
                steps.progress.update(half=k, of=of, seconds_left=round(left, 3))

            again = count_halves(
                tables, planned.tested, saved_arcs(theory), seed=seed, max_parents=max_parents, on_half=on_half
            )
            _write_json(out / "halves.json", again)
            pairs = heldout.reversed_pairs(tables, max_parents)
            reversed_order = {
                "joined": sum(frozenset({a["parent"], a["child"]}) in pairs for a in again),
                "of": len(again),
            }
            _write_json(out / "reversed.json", reversed_order)
    if not steps.kept("report"):
        with steps.step("report") as detail:
            tested, used, again, reversed_order = (
                _read_json(out / f"{x}.json") for x in ("scores", "uses", "halves", "reversed")
            )
            report = build_report(tested, again, settings, checked, reversed_order, used["test_uses"])
            _write_json(out / "report.json", report)
            (out / "report.md").write_text(render(report), encoding="utf-8")
            detail["better"] = sum(c["label"] == BETTER for c in report["columns"])
    report = _read_json(out / "report.json")
    return f"{report['says']['headline']}\nwrote {out} (report.md, report.json, learned/learned.ubf)"
