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
import math
import time
from collections import Counter
from dataclasses import dataclass
from pathlib import Path
from typing import TextIO

import numpy as np

from . import __version__, bytime, estimate, heldout, mode, mtheory, owndata, uses
from .core import PRIOR_BDEU1, PRIOR_CELL1, check_prior
from .e2e import (
    InputError,
    JavaRunner,
    _java_step,
    _write_json,
    guarded,
    java_runner,
    java_side_sha256,
)
from .heldout import BETTER, FEW, FIRM, LEAST_ROWS, UNTESTED, WORSE, Gain
from .jobs import Pool
from .progress import Progress
from .relational import _is_missing, _label, are_years
from .steps import Steps, is_new

FORMAT = "mebn-learning/own-data-report/1"
NOT_READY, DATE_TO_PICK = "not-ready", "date-to-pick"
LATER, ONE_PERIOD, NO_COLUMN, NOT_USED = "later", "one-period", "no-column", "not-used"  # what came of the dates
NOT_THERE = "Not available for this group: the test rounds cut the numbers into different groups"
NEW_NAMED = 3  # so many of a column's new values are named
SAID_KEPT = 0.4  # a half is said to keep few rows below this part of them: about 0.5 with one link to the halved table, 0.25 with two
SAME = 0.5  # arcs say the same thing when their own gains add up to less than this part of the column's gain (#3458)
JOB_CELL_BYTES = 350  # the same in each of several processes, with its copy of the tables: 270 to 390 measured
CELL_BYTES = 200  # memory for preparing the tables again and again, for each cell: 56 to 186 measured
OUTPUTS = {
    "import": ["check"],
    "test": ["scores.json", "uses.json"],
    "learn": ["learned/theory.json", "learned/report.md"],
    "export": ["learned/learned.*", "learned/export-report.json", "learned/mapping.json"],
    "halves": ["halves.json", "reversed.json"],
    "report": ["report.json", "report.md"],
}
JAVA_STEPS = ("export",)  # no other step reads what it writes, so it can be done again alone


class NotReadyError(InputError):
    """The tables have something left to settle: ``check-data`` lists it."""

    reason = NOT_READY


class DateToPickError(InputError):
    """Several columns have dates, and only the user knows which one orders the rows."""

    reason = DATE_TO_PICK


@dataclass(frozen=True)
class Dates:
    """What the user says about the test on later rows: the column of dates (``none`` for no such test), whole months, weeks or days, and
    how many of them, the last ones, are the test."""

    column: str | None = None
    period: str | None = None
    test: int | None = None


@dataclass(frozen=True)
class Limits:
    """When to ask before learning (docs/estimate.md), and whether the answer was given in advance."""

    minutes: float = estimate.MINUTES
    memory: float = estimate.MEMORY_SHARE
    go_ahead: bool = False
    jobs: int | None = None  # how many rounds, halves or columns to learn at once; None: worked out


# --- the report ------------------------------------------------------------------------------------------------------


def _gain(g: Gain) -> dict:
    return {k: None if x is None else round(x, 6) for k, x in (("mean", g.mean), ("low", g.low), ("high", g.high))}


def by_time(tables: heldout.Tables, asked: Dates = Dates()) -> tuple[heldout.Groups | None, dict | None]:
    """The days as groups, when later rows can be tested, and what the report says about the dates: ``None`` when there are none."""
    columns = {c.name: c for c in bytime.date_columns(tables.db)}
    names = ", ".join(columns)
    if asked.column == bytime.NONE or not columns:
        if asked.period or asked.test or asked.column not in (None, bytime.NONE):
            raise InputError(
                "--period and --test-periods need a column of dates"
                if columns
                else "your tables have no column of dates, written as 2024-01-31"
            )
        return None, {"split": NOT_USED, "column": None, "others": list(columns)} if columns else None
    if asked.column is None and len(columns) > 1:
        raise DateToPickError(
            f"your tables have {len(columns)} columns of dates: {names}. Say which one orders the rows with --date, or --date none to "
            "test on random rows"
        )
    if asked.column is not None and asked.column not in columns:
        raise InputError(f"--date {asked.column}: this isn't a column of dates; these are: {names}")
    column = columns[asked.column or names]
    said = {"split": ONE_PERIOD, "column": column.name, "others": [c for c in columns if c != column.name]}
    best = bytime.proposed(column.days)
    unit = asked.period or (best.unit if best else "day")
    try:
        split = bytime.split(column.days, unit, asked.test)
    except ValueError as e:
        raise InputError(f"--test-periods {asked.test}: {e}") from None
    if split is None:
        return None, said | {"unit": unit if (column.days > 0).any() else None}
    schema, skel = tables.whole.schema, tables.whole.skeleton
    days = bytime.day_groups(schema, skel, column, split.first)
    said |= split.described()
    if not any(a.etype in days.tables for a in schema.attrs):
        return None, said | {"split": NO_COLUMN}
    not_read = {t: int((of == heldout.NOT_READ).sum()) for t, of in days.of.items()}
    undated = [t for t in schema.types if t not in days.tables]
    later = days.not_learned()
    hidden = heldout.hidden_rows(schema, skel, days, later)
    early = {t: (of >= heldout.DATED) & ~later[of] for t, of in days.of.items()}
    learned = days.of[column.table][early[column.table] & ~hidden[column.table]]
    links_later = {t: int((early[t] & hidden[t]).sum()) for t in early}
    return days, said | {
        "split": LATER,
        "learned": {"rows": len(learned), "days": len(np.unique(learned))},
        "links_later": {t: n for t, n in links_later.items() if n},
        "new_values": new_values(tables, days),
        "not_read": {t: n for t, n in not_read.items() if n},
        "tables_without": undated,
        "columns_without": [c for c in tables.whole.order if schema.attr(c).etype in undated],
    }


def new_values(tables: heldout.Tables, days: heldout.Groups) -> list[dict]:
    """The values of each column that no earlier row has. They are possible values from the start, but no model can predict them."""
    later, found = days.not_learned(), []
    for c in tables.whole.columns:
        if c.kind != "categorical" or f"{c.table}.{c.column}" not in tables.whole.labels or c.table not in days.tables:
            continue
        of, before, new = days.of[c.table], set(), Counter()
        cells = [None if _is_missing(v) else _label(v) for v in tables.db.tables[c.table].data[c.column]]
        for value, day, hidden in zip(cells, of.tolist(), later[of].tolist(), strict=True):
            if value is not None and not hidden:
                before.add(value)
            elif value is not None and day >= heldout.DATED:
                new[value] += 1
        rows = sorted(((v, n) for v, n in new.items() if v not in before), key=lambda x: (-x[1], x[0]))
        if rows:
            found.append(
                {
                    "column": f"{c.table}.{c.column}",
                    "values": len(rows),
                    "rows": sum(n for _, n in rows),
                    "examples": [v for v, _ in rows[:NEW_NAMED]],
                }
            )
    return found


def _with_groups(tables: heldout.Tables, column: str, picks: list[dict]) -> list[dict]:
    """With the limits of each group when the column has numbers. They are rounded, because ``report.json`` may be given to others
    and a limit can be a number of the table (#4392). ``value`` stays the name that the saved model has."""
    of = next(c for c in tables.whole.columns if f"{c.table}.{c.column}" == column)
    if of.kind != "numeric":
        return picks
    cells = tables.db.tables[of.table].data[of.column]
    years, known = are_years(of.column, cells), owndata.numbers(cells)
    limits = owndata.group_limits(owndata.shared_limits(of.cuts, known, all(x.is_integer() for x in known)))
    return [p | {"group": g | ({"years": True} if years else {})} for p, g in zip(picks, limits, strict=False)]


def scores(tables: heldout.Tables, found: dict[str, heldout.Tested]) -> dict:
    """The gains of every column on its hidden rows, without what depends on the saved model."""
    dated = sum(x.way.groups.by_day for x in found.values())  # with dates, the other columns aren't tested
    level = 100 - 5 / max(1, dated or len(found))
    columns = []
    for c, x in found.items():
        entry = {
            "column": c,
            "unit": "day" if x.way.groups.by_day else "group",
            "group_of": [] if x.way.groups.by_day else x.way.groups.tables,
            "path": list(x.way.path),
            "other_paths": x.other_ways,
            "passed_over": [{"table": t, "rows": p.rows, "groups": p.groups} for t, p in x.passed_over.items()],
            "largest_group": round(x.largest, 4),
            "learned_from": [r.learned_from for r in x.rounds],
            "rows": 0,
            "groups": 0,
            "read_by": sorted({d for r in x.rounds for d in r.read_by}),
            "picks": _with_groups(tables, c, [vars(p) for p in heldout.picks(tables, c, x)]),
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
    return {"level": level, "columns": columns}


def _count(n: int, what: str) -> str:
    return f"{n:,} {what}" + ("" if n == 1 else "s")


def _links(path: list[dict]) -> tuple[str, ...]:
    """:func:`heldout.links_of` for a path in ``theory.json``."""
    return tuple(("" if step["fwd"] else "~") + step["fk"] for step in path)


def saved_arcs(theory: dict) -> dict[str, list[heldout.Arc]]:
    """The arcs of the saved model, by column. The same parent over another link is another arc."""
    return {
        c: sorted({(f["attr"], _links(f["path"])) for f in x["map"]["features"]}) for c, x in theory["families"].items()
    }


def arc_supports(tables: heldout.Tables, theory: dict) -> dict[tuple[str, str, tuple[str, ...]], dict]:
    """For each arc of the saved model, by child, parent and links: ``same_rows``, the other paths that lead every row to the same rows
    (also after the user chose this one), and its ``support``. The learner splits the support between such paths, so it is their sum. A set
    of parents with two of them counts twice in it, so it stops at 1."""
    schema, order, said = tables.whole.schema, tables.whole.order, {}
    for child, arcs in saved_arcs(theory).items():
        first = tables.first_links(schema.attr(child).etype)
        slots = heldout.candidates(schema, order, child, 2, frozenset(heldout.AGGREGATORS))
        ways = [(s.attr, heldout.links_of(s.path)) for s in slots]
        family = theory["families"][child]["arcs"]
        support = {(a["attr"], _links(a["path"])): a["probability"] for a in family}
        for parent, links in arcs:
            same = [x for p, x in ways if p == parent and x != links and first[x] == first[links]]
            both = sum(support.get((parent, x), 0.0) for x in (links, *same))
            said[child, parent, links] = {"support": round(min(both, 1.0), 6), "same_rows": [list(x) for x in same]}
    return said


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
                {
                    "unit": "day" if f.by_day else "group",
                    "of": [] if f.by_day else f.tables,
                    "found": f.times,
                    "kept": round(f.kept, 4),
                }
                for f in counts.get((c, first), [])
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
    has_arc, is_parent, arcs = {a["child"] for a in halves}, {a["parent"] for a in halves}, []

    def labelled(s: dict) -> dict:
        entry = {k: v for k, v in s.items() if k not in ("arcs", "read_by")}
        if not s["rows"]:
            return entry | {"label": UNTESTED, "label_from_parents": UNTESTED}

        def label(score: str, arcs: bool) -> str:
            p = s[score]
            return heldout.label(Gain(p["mean"], p["low"], p["high"], s["groups"]), arcs)

        to = bool(s["arcs"]) or s["column"] in has_arc
        any_arc = to or bool(s["read_by"]) or s["column"] in is_parent
        entry |= {"label": label("given_all", any_arc), "label_from_parents": label("parents", to)}
        if entry["label"] == heldout.NO_BETTER:  # every row of a round has the same probability, which ranks nothing
            entry["picks"] = []
        return entry

    columns = [labelled(s) for s in done["columns"]]
    by_days = done.get("random_days")
    tested = {(s["column"], a["parent"], tuple(a["links"])): a["own_gain"] for s in done["columns"] for a in s["arcs"]}
    groups = {s["column"]: s["groups"] for s in done["columns"]}
    # What was seen of a lookup table is all that the test had of it
    few = {s["column"]: s["passed_over"] for s in done["columns"]}
    for a in halves:
        own = tested.get((a["child"], a["parent"], tuple(a["same_as"])))
        arcs.append(
            {
                **{k: a[k] for k in ("parent", "links", "child", "same_rows", "support")},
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
        "dates": done.get("dates"),
        "random_days": by_days
        and [
            {
                k: x[k]
                for k in (
                    "column",
                    "label",
                    "label_from_parents",
                    "rows",
                    "groups",
                    "given_all",
                    "parents",
                    "over_one_row",
                )
                if k in x
            }
            for x in map(labelled, by_days["columns"])
        ],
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


def _dates_used(r: dict) -> list[str]:
    """What the test on later rows did: the periods, the random days beside it, and what it couldn't test."""
    d, columns = r["dates"], {c["column"]: c for c in r["columns"]}
    unit, periods = d["unit"], d["periods"]
    learn, test = ([p for p in periods if p["use"] == use] for use in ("learn", "test"))

    def named(part: list[dict], of_them: dict | None = None) -> str:
        first, last = part[0]["period"], part[-1]["period"]
        rows, days = (of_them or {k: sum(p[k] for p in part) for k in ("rows", "days")}).values()
        of = f"{first} to {last}" if len(part) > 2 else " and ".join(p["period"] for p in part)
        return f"{_count(len(part), unit)} ({of}: {_count(rows, 'row')} on {_count(days, 'day')})"

    notes = [
        f"By {d['column']}, learned on the first {named(learn, d['learned'])} and tested on the last {named(test)}."
    ]
    random = [c for c in r["random_days"] if c["rows"]]
    if random:
        better = [c["column"] for c in random if c["label"] == BETTER]
        notes.append(
            f"On random days, it predicts {len(better)} of {_count(len(random), 'column')} better. Trust the later {unit}s: random days have "
            "similar days around them that the model has already seen, so they can look better than real use."
        )
        changed = [c for c in better if columns[c]["label"] == WORSE]
        if changed:
            notes.append(
                f"Better on random days and worse on the later {unit}s: {', '.join(changed)}. Find out what changed after "
                f"{learn[-1]['period']} before you use {'it' if len(changed) == 1 else 'them'}."
            )
    if d["new_values"]:
        new = []
        for x in d["new_values"]:
            more = x["values"] - len(x["examples"])
            new.append(
                f"{_names([*x['examples'], *([f'{more:,} more'] if more else [])])} of {x['column']} ({_count(x['rows'], 'row')})"
            )
        notes.append(f"New in the later {unit}s: {'; '.join(new)}. The model had never seen them.")
    if d["columns_without"]:
        tables = dict.fromkeys(c.split(".", 1)[0] for c in d["columns_without"])
        have = "has" if len(tables) == 1 else "have"
        notes.append(
            f"Not tested on later {unit}s: {', '.join(d['columns_without'])}. {' and '.join(tables)} {have} no date in this test. We assume these "
            "values were known from the start."
        )
        for column in d["others"]:
            if (table := column.split(".", 1)[0]) in tables:
                notes.append(
                    f"{table} has dates too, in {column}, but a test can use only one column of dates. So the model may have learned from "
                    f"rows of {table} that are later than the start of the test, and the scores can look better than in real use. Will you "
                    f"know the values of {table} when you use the model? If not, leave its columns out. Order the rows by {column} only if "
                    f"it says when the things that you want to predict happened: `--date {column}`."
                )
    if d["not_read"]:
        rows = " and ".join(f"{_count(n, 'row')} of {t}" for t, n in d["not_read"].items())
        notes.append(
            f"The date of {rows} is empty, or can't be read. They could be from any {unit}, so the test neither learned from them nor "
            "scored them."
        )
    if d["links_later"]:
        rows = " and ".join(f"{_count(n, 'row')} of {t}" for t, n in d["links_later"].items())
        notes.append(
            f"The test didn't learn from {rows}: the date is early enough, but the row points, directly or through others, to one from "
            f"the later {unit}s, or to one whose date is empty or can't be read."
        )
    notes.append(f"To test one value, the model may read the other rows of the same {unit}s.")
    return notes


def _proposed(links: list[dict]) -> list[str]:
    """What isn't in the model because the user hasn't decided about a link (#3560). It comes first: a model without these
    columns can look complete."""
    if not links:
        return []
    said = [f"Not used: {_count(len(links), 'link')} that we only propose ({', '.join(k['link'] for k in links)})."]
    if left := list(dict.fromkeys(c for k in links for c in k["not_learned"])):
        said.append(f"Not learned because of {'it' if len(links) == 1 else 'them'}: {', '.join(left)}.")
    said.append(
        f"Confirm {'it' if len(links) == 1 else 'them'}, or say that {'it is not a link' if len(links) == 1 else 'they are not links'}: "
        "*Proposed links* at the end of this report has the lines for `choices.json`."
    )
    return [" ".join(said)]


def _says(r: dict) -> dict:
    """The sentences of the report. ``headline`` is a count or says that there is none."""
    dates = r["dates"]
    split = dates and dates["split"]
    later = f"later {dates['unit']}s" if split == LATER else None
    # With dates, the headline is about the columns that can be tested on later rows
    columns = [c for c in r["columns"] if not later or c["unit"] == "day"]
    better = [c for c in columns if c["label"] == BETTER]
    most_rows = max((c["rows"] for c in columns), default=0)
    most_groups = max(columns, key=lambda c: c["groups"], default=None)
    notes = _proposed(r["check"].get("links_proposed", ()))
    if not columns:
        found = "This model is untested: your tables have no column to learn"
    elif not most_rows and later:
        found = f"This model is untested on {later}: no row of theirs has a known value"
    elif not most_rows:
        found = "This model is untested: all the rows are linked to each other, so none can be hidden"
    elif most_rows < LEAST_ROWS:
        found = f"This model is untested{f' on {later}' if later else ''}: there are only {_count(most_rows, 'row')} to test it on, and it takes {LEAST_ROWS}"
    elif most_groups["groups"] < FIRM:
        found = f"There isn't enough data to say how well it predicts{f' {later}' if later else ''}"
        of = " and ".join(most_groups["group_of"])
        notes.append(
            f"Too few separate days for a firm answer. The test has {_count(most_groups['groups'], 'day')}, and it takes {FIRM}."
            if later
            else f"Too few separate groups for a firm answer. A group is a row of {of} with every row that points to it. You "
            f"have {most_groups['groups']}, and it takes {FIRM}."
        )
    elif better:
        of = f"{len(better)} of {'' if later else 'your '}{len(columns)} columns" if len(columns) > 1 else "your column"
        found = f"It predicts {of} better than {'their' if len(columns) > 1 else 'its'} overall frequencies"
    else:
        found = "It doesn't predict any column better than its overall frequencies"
        notes.append(
            "The arcs it found didn't help on hidden rows."
            if r["arcs"] or any(c["label"] != heldout.NO_BETTER for c in columns)
            else "It found no column that helps predict another."
        )
    if later:
        if most_groups["groups"] >= FIRM and most_rows >= LEAST_ROWS:
            found = f"On {later}, {found[0].lower()}{found[1:]}"
        notes += _dates_used(r)
    elif not most_rows:
        pass  # no row was hidden, at random or otherwise
    elif split in (NOT_USED, NO_COLUMN):
        # Rows of the same days are alike, so a good result on random rows says little about later ones
        k = 1 if r["check"].get("links_proposed") else 0
        notes = [*notes[:k], f"On rows hidden at random: {found[0].lower()}{found[1:]}.", *notes[k:]]
        found = "Not tested on later rows"
        notes.append(
            f"Your tables have dates ({', '.join(dates['others'])}), and you chose not to use them."
            if split == NOT_USED
            else f"No column that is learned has a date: {dates['column']} is in a table that has none of them, and none of their rows points to it."
        )
    elif split == ONE_PERIOD:
        notes.append(
            f"All your rows are from one {dates['unit']}, so later data couldn't be tested. The hidden rows were picked at random."
            if dates["unit"]
            else f"No date in {dates['column']} can be read, so later data couldn't be tested. The hidden rows were picked at random."
        )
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
            "This test couldn't be counted, because UnBBayes can't write to its settings folder. If you tested on these rows before with "
            "other choices, the score isn't independent."
        )
    elif most_rows and r["test_uses"] > 1:
        notes.append(
            f"These rows were used for {r['test_uses']} tests on this computer, each with different choices. The score is no longer "
            "independent: choices made after seeing a score can fit these rows, and then it looks better than on new ones. For an "
            "independent score, test on rows that weren't used yet."
        )
    if any(c["label"] == WORSE for c in columns):
        worse = ", ".join(c["column"] for c in columns if c["label"] == WORSE)
        notes.append(
            f"On these {later.split()[1] if later else 'rows'}, the model did worse than the overall frequencies: {worse}."
        )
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
    proposed = {k["link"] for k in r["check"].get("links_proposed", ())}
    left_out, unused = r["check"]["rows_left_out"], [k for k in r["check"]["links_not_used"] if k not in proposed]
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


LABELS = {BETTER: "Better", WORSE: "Worse", "not-clear": "Not clear", "no-better": "No better", UNTESTED: "Not tested"}


def _two(x: float) -> str:
    """With two decimals, and no minus before a zero."""
    said = f"{x:.2f}"
    return "0.00" if said == "-0.00" else said


def _range(g: dict | None) -> str:
    if g is None:
        return "–"
    return _two(g["mean"]) + ("" if g["low"] is None else f" ({_two(g['low'])} to {_two(g['high'])})")


def _mean(c: dict | None) -> str:
    """The gain of a column on random days, which has no range in the report: the later rows are the ones to look at."""
    return "–" if c is None or not c["rows"] else "none" if c["label"] == "no-better" else _two(c["given_all"]["mean"])


def _by(c: dict) -> str:
    """The table whose rows make the groups, and the links that lead there when there is more than one way."""
    return " and ".join(c["group_of"]) + (f" ({' → '.join(c['path'])})" if c["other_paths"] and c["path"] else "")


def _prior(prior: str) -> list[str]:
    """Names the prior, and for CELL1 says when the other one is safer."""
    if prior == PRIOR_CELL1:
        return [
            (
                "**Prior: CELL1.** It often accepts an arc with fewer rows than the usual BDeu1. Do your tables have several rows for each person, "
                "customer or patient? Then BDeu1 is safer."
            ),
            "",
        ]
    return ["**Prior:** BDeu1, the usual one.", ""]


def _uses_most_common(theory: dict) -> bool:
    return any("MODE" in f["agg"] for x in theory["families"].values() for f in x["map"]["features"])


def _too_large(most_common: dict | None) -> list[str]:
    """Says where the most common value wasn't tried, and why."""
    if not most_common or not most_common["too_large"]:
        return []
    alike = {}  # the link and the value decide it, whatever column would read it
    for x in most_common["too_large"]:
        alike.setdefault((x["table"], *x["links"], x["parent"]), []).append(x)
    return [
        "",
        (
            "**The most common value wasn't tried on every link.** It needs a table with a place for every linked row, and with many rows "
            "that table is too large for UnBBayes. On these links, the learner only tried whether at least one row has a value:"
        ),
        "",
        *(
            f"- {x['parent_column']} to {_all([y['child_column'] for y in of])}, over "
            f"{' and '.join(dict.fromkeys(s.removeprefix('~') for s in x['links']))}: one row of {x['table']} has "
            f"up to {x['most_rows']} linked rows of {x['to']}. With {x['states']} {'groups' if x['grouped'] else 'values'}, at most "
            f"{x['rows_that_fit']} fit."
            for of in alike.values()
            for x in of[:1]
        ),
    ]


def _all(names: list[str]) -> str:
    return " and ".join([", ".join(names[:-1]), names[-1]] if len(names) > 1 else names)


def _over(links: list[str]) -> str:
    said = [x if not x.startswith("~") else f"{x[1:]} backwards" for x in links]
    return f", over {' and '.join(said)}" if said else ""


def _changed(a: dict) -> str:
    """One of the user's changes to the model, in words."""
    arc = f"{a['parent']} → {a['child']}{_over(a['links'])}"
    if a.get("not_used") == "one path":
        return (
            f"**No longer a choice:** {arc}. When you chose this path, another one led every row to the same rows. With the rows "
            "that the tables have now, none does, so this run was learned without your choice."
        )
    if a.get("not_used"):
        was = "removed the arc" if a["choice"] == heldout.REMOVE else "chose this path"
        return (
            f"**Not used:** {arc}, where you {was}. With the rows that the tables have now, it leads every row to the same rows as "
            f"the path {_over(a['other'])[2:]}, which you chose too. That one was used."
        )
    if a["choice"] == heldout.REMOVE:
        said = f"**Removed:** {arc}. {a['child']} was learned and tested again without it."
        for other in a.get("no_longer_same", []):
            said += (
                f" When you removed it, the path {_over(other)[2:]} led every row to the same rows. Now it doesn't, so it wasn't "
                "removed with it. If you don't want that one either, remove it too."
            )
        return said
    return f"**Path chosen:** {arc}. Another path leads every row to the same rows, so the data can't tell which one is right."


def _equal_paths(arcs: list[dict]) -> list[str]:
    """Says which arcs could go over another path, so that the user can choose one."""
    ways = [
        f"- {a['parent']} → {a['child']}: the model has it{_over(a['links']) or ' within the row'}. It could also go "
        f"{'; or '.join(_over(x)[2:] or 'within the row' for x in a['same_rows'])}."
        for a in arcs
        if a["same_rows"]
    ]
    if not ways:
        return []
    return [
        "",
        (
            "**More than one path fits equally well.** These paths lead every row to the same rows, so the data can't tell which one is right. "
            "To pick the one that makes sense, choose it in `choices.json` and learn again:"
        ),
        "",
        *ways,
    ]


def in_order(columns: list[dict]) -> list[dict]:
    """The tested columns first, the largest gain on top, where *No better* counts as zero; then the others. Those that are equal stay in
    the order of the user's columns."""

    def place(c: dict) -> tuple[bool, float]:
        if c["label"] == UNTESTED:
            return True, 0.0
        return False, 0.0 if c["label"] == heldout.NO_BETTER else -c["given_all"]["mean"]

    return sorted(columns, key=place)


def arcs_in_order(arcs: list[dict]) -> list[dict]:
    """The arcs that help, then the other tested ones, each with the largest own gain first; then those that weren't tested."""
    return sorted(arcs, key=lambda a: (not a["tested"], not a["helps"], -a["own_gain"]["mean"] if a["tested"] else 0.0))


def _at_the_end(n: int, of: int, what: str) -> str:
    """Says that the untested ones come last, when there are others above them."""
    if not 0 < n < of:
        return ""
    return f"{_count(n, what)} {'wasn' if n == 1 else 'weren'}'t tested, and {'is' if n == 1 else 'are'} at the end."


def _arc_table(arcs: list[dict], columns: list[dict], level: str, halves: int, unit: str) -> list[str]:
    untested = {c["column"] for c in columns if c["label"] == UNTESTED}
    last = _at_the_end(sum(not a["tested"] for a in arcs), len(arcs), "arc")
    lines = [last, ""] if last else []
    lines += [f"| Arc | Does it help? | Own gain ({level}% range) | Found again in |", "|---|---|---|---|"]
    for a in arcs_in_order(arcs):
        why = f", because {a['child']} wasn't" if a["child"] in untested else ": only the saved model has it"
        helps = "✓ Helps" if a["helps"] else "? Not clear" if a["tested"] else f"**Not tested**{why}"
        if a["tested"] and a["within"]:
            helps += f", tested only within the same {_count(a['within']['rows'], 'row')} of {a['within']['table']}"
        again = "–"
        if a["halves"]:
            least = min(a["halves"], key=lambda h: h["found"])
            of = "the days to learn from" if least["unit"] == "day" else " and ".join(least["of"])
            again = f"{least['found']} of {halves} random halves of {of}"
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
            f"scored on the same hidden rows. It needs at least {FIRM} separate {unit}s and a range wholly above zero. **?** means that it isn't clear "
            "that the arc adds anything. Another column could sometimes take an arc's place."
        ),
        "",
        (
            f"**Found again:** the learner ran on {halves} random halves of the {'days to learn from' if unit == 'day' else 'groups'}. When an arc goes through a table where many rows share one row, "
            "it also ran on halves of that table, and the lowest count is shown."
        ),
    ]


def _values(picks: list[dict]) -> list[str]:
    """What the values are called: a group of numbers in words."""
    groups = [p["group"] for p in picks if "group" in p]
    if not groups:
        return [p["value"] for p in picks]
    return owndata.group_names([g["up_to"] for g in groups[:-1]], groups[0].get("years", False))


def _pick_table(columns: list[dict]) -> list[str]:
    exact = "A number that is exactly a limit belongs to the lower group."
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
            f"| {c['column']} | {value} | {p['rows']:,} | "
            + (f"{p['found']:,}" if p["found"] is not None else NOT_THERE)
            + f" | about {p['at_random']:.1f} |"
            for c in columns
            for p, value in zip(c["picks"], _values(c["picks"]), strict=True)
        ),
        *(["", exact] if any("group" in p for c in columns for p in c["picks"]) else []),
    ]


def render(r: dict) -> str:
    """``report.md``."""
    level = f"{r['level']:.1f}".removesuffix(".0")
    lines = [f"# {r['says']['headline'].removesuffix('.')}", ""]
    lines += [x for note in r["says"]["notes"] for x in (note, "")]
    random = {c["column"]: c for c in r["random_days"] or ()}
    unit = "day" if random else "group"
    columns = in_order(r["columns"])
    last = _at_the_end(sum(c["label"] == UNTESTED for c in columns), len(columns), "column")
    lines += [
        "## Each column, given everything else that is known",
        "",
        (
            "Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't "
            "seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better."
        ),
        "",
        *([f"The largest gain comes first. {last}", ""] if last else []),
        f"| Column | {('Later ' + r['dates']['unit'] + 's') if random else 'Prediction'} | Gain ({level}% range) | Tested on |"
        + (" Gain on random days |" if random else ""),
        "|---|---|---|---|" + ("---|" if random else ""),
    ]
    for c in columns:
        none = c["label"] == heldout.NO_BETTER
        tested = f"{_count(c['rows'], 'row')}, {_count(c['groups'], c['unit'])}" + (
            f" by {_by(c)}" if c["group_of"] else ""
        )
        lines.append(
            f"| {c['column']} | {LABELS[c['label']]} | {'none' if none else _range(c.get('given_all'))} | "
            f"{tested if c['rows'] else 'no rows'} |" + (f" {_mean(random.get(c['column']))} |" if random else "")
        )
    lines += [
        "",
        (
            f"*Better* and *Worse* need at least {FIRM} separate {unit}s and a range wholly on one side of zero. Below {FEW} {unit}s there is no "
            f"range. The range resamples whole {unit}s, and is wider with more columns."
        ),
        *(
            ["", f"These rows were used for {_count(r['test_uses'], 'test')} on this computer."]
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
    for c in columns:
        none = c["label_from_parents"] == heldout.NO_BETTER
        lines.append(
            f"| {c['column']} | {LABELS[c['label_from_parents']]} | {'none' if none else _range(c.get('parents'))} | "
            f"{'none' if none else _range(c.get('over_one_row'))} |"
        )
    if any(c["picks"] for c in columns):
        lines += ["", *_pick_table(columns)]
    lines += [
        "",
        "## The arcs of the saved model",
        "",
    ]
    if (r.get("most_common") or {}).get("used"):
        lines += ["To open this model, you need the MEBN plug-in 1.25.0 or later.", ""]
    lines += _prior(r.get("prior", PRIOR_BDEU1))
    lines += _arc_table(r["arcs"], columns, level, r["halves"], unit) if r["arcs"] else ["None."]
    lines += _equal_paths(r["arcs"])
    lines += _too_large(r.get("most_common"))
    if r["arcs"]:
        x = r["reversed_order"]
        lines += [
            "",
            f"With the column order reversed, {x['joined']} of the {x['of']} still join the same two columns.",
        ]
    if r.get("arc_choices"):
        lines += ["", "## Your changes", "", *(f"- {_changed(a)}" for a in r["arc_choices"])]
    if waiting := r["check"].get("links_proposed"):
        from . import owndata

        lines += ["", *owndata.render_proposed([k["says"] for k in waiting], r["check"]["link_choices"])[:-1]]
    return "\n".join(lines) + "\n"


# --- the run ---------------------------------------------------------------------------------------------------------


def run(
    source: str | Path,
    out: str | Path | None,
    choices: str | Path | None = None,
    seed: int = 0,
    max_parents: int = 2,
    min_support: int = 20,
    classpath: str | None = None,
    java: str | None = None,
    runner: JavaRunner | None = None,
    events: TextIO | None = None,
    limits: Limits = Limits(),
    dates: Dates = Dates(),
    go_on: bool = False,
    most_common: bool = True,
    prior: str = PRIOR_BDEU1,
) -> int:
    """Learn from ``source`` into the new or empty folder ``out``, or with ``go_on`` go on with the run that stopped there, and return the exit code: 0 done, 2 for what the user can
    settle (the tables, a choice, Java), 3 when a file can't be written, 4 when a step fails, 5 when it would pass a limit and
    nobody said to go ahead. ``most_common`` also offers the most common value of
    the related rows as a parent, where UnBBayes can hold it (``mode.py``). ``prior`` is one of ``core.PRIORS``. Without ``out`` it only says how long it would take, and writes nothing."""
    progress = Progress(events)
    given = (
        Path(source),
        None if out is None else Path(out),
        choices,
        seed,
        max_parents,
        min_support,
        classpath,
        java,
        runner,
    )
    steps = Steps(progress, OUTPUTS, java=JAVA_STEPS, alone=JAVA_STEPS)

    def work() -> str:
        with Pool() as pool:  # how many jobs is known after the estimate
            return _steps(*given, limits, dates, go_on, events is None, steps, pool, most_common, prior)

    return guarded(progress, work)


def _read_json(path: Path) -> dict | list:
    return json.loads(path.read_text(encoding="utf-8"))


def _choices(done, tables: heldout.Tables, settings: dict, dated: dict | None) -> dict:
    """What the user can change that changes the scores: when any of it is another, a test is another use of its rows (uses.py). As it was
    applied, so that a choice that is written down and the same one by default are one."""
    r = done.report

    def arc(x: heldout.ArcChoice) -> dict:
        """Removing an arc removes its equal paths too, so whichever of them was named is one choice."""
        links = x.links
        if x.choice == heldout.REMOVE:
            links = tables.first_links(tables.whole.schema.attr(x.child).etype)[links]
        return {"child": x.child, "parent": x.parent, "links": list(links), "choice": x.choice}

    return {
        "keys": {t["table"]: t["key"] for t in r["tables"] if t["used"]},
        "links": [[k["table"], k["columns"], k["references"], k["ref_columns"], k["used"]] for k in r["links"]],
        "problems": [[p["problem"], p["table"], p["columns"], p.get("references"), p["choice"]] for p in r["problems"]],
        "columns": [[c["table"], c["column"], c["treat"]] for c in r["columns"] if c["learn"]],
        "arcs": sorted(json.dumps(arc(x), sort_keys=True) for x in tables.arc_choices),
        # Without a later period, rows are hidden at random, whatever the column
        "dates": settings["dates"] if dated and dated["split"] == LATER else None,
        **{k: settings[k] for k in ("seed", "max_parents")},
        **({"most_common": True} if tables.most_common else {}),  # without it, as before there was a choice
        **({"prior": tables.prior} if tables.prior != PRIOR_BDEU1 else {}),  # the same
    }


def _read_links(tables: heldout.Tables) -> list[tuple[str, mode.Link]]:
    """The links to several rows that a column of this order can read, each with that column."""
    found = {x.slot: x for x in tables.links_to_many}
    return [(c, found[s]) for c in tables.whole.order for s in tables.slots(tables.whole, c) if s in found]


def _most_common(tables: heldout.Tables) -> dict:
    """Where the most common value was offered, and the links where its table would be too large for UnBBayes: only those that a
    column of this order can read."""
    data, large = tables.whole, []
    column = {f"{x.table}.{x.column}": x for x in data.columns}
    for c, x in _read_links(tables):
        if not x.fits:
            s = x.slot
            large.append(
                {
                    "child": c,
                    "parent": s.attr,
                    "table": column[c].table,
                    "child_column": column[c].column,
                    "to": column[s.attr].table,
                    "parent_column": column[s.attr].column,
                    "links": list(heldout.links_of(s.path)),
                    "states": x.states,
                    "grouped": column[s.attr].kind == "numeric",
                    "most_rows": x.most_rows,
                    "rows_that_fit": mode.rows_that_fit(x.states),
                }
            )
    return {"most_cells": mode.MOST_CELLS, "too_large": large}


def _agreed(
    tables: heldout.Tables,
    planned: heldout.Plan,
    max_parents: int,
    limits: Limits,
    terminal: bool,
    steps,
    ask: bool = True,
) -> dict:
    """The step ``estimate``: the time of all the learnings that are left, those of the test and the last one, and the question if that
    or the memory passes a limit, unless ``ask`` is off. Raises :class:`estimate.NotAgreedError`."""
    data = tables.whole
    test, learn, halve = (not steps.finished(x) for x in ("test", "learn", "halves"))
    if not (test or learn or halve):
        steps.progress.kept("estimate", {})
        return {}
    rounds, halves = planned.learnings(tables), planned.halves(tables)
    # The saved model and the reversed order each learn every column once
    times = {c: test * rounds[c] + learn + halve * (1 + halves[c]) for c in rounds}
    memory = estimate.computer_memory()
    cells = sum(len(t.columns) * len(next(iter(t.data.values()), ())) for t in tables.db.tables.values())
    prepared = CELL_BYTES * cells
    room = None if memory is None else limits.memory * memory

    def measure(most: float | None) -> dict:
        est = estimate.estimate(
            data.schema,
            data.order,
            data.skeleton,
            data.values,
            max_parents,
            aggregators=tables.aggregators,
            prior=tables.prior,
            mode_slots=tables.mode_slots,
            learnings=times,
            most_bytes=None if most is None else most - prepared,
        )
        for e in est["parents"].values():
            e["bytes"] += prepared
        if est["parents"][str(max_parents)]["seconds"] is not None:
            # Each round and each half also prepares the tables again, all their rows, which takes longer than learning when there are many
            t = time.perf_counter()
            tables.seen_by_learning({x: np.zeros(n, bool) for x, n in data.skeleton.n.items()})
            rounds = planned.all_rounds()
            groups = len({id(x.way.groups) for x in planned.tested.values() if x.known_groups > 1})
            est["prepare"] = (test * len(rounds) + halve * groups * heldout.HALVES) * (time.perf_counter() - t)
            if test and est["columns"]:
                # The one-row method tries every pair too, whatever the limit: timed for the column with most of them, once a round for each
                pairs = {c["column"]: c["parents"]["2"]["sets"] for c in est["columns"]}
                most = max(pairs, key=pairs.get)
                each = heldout.time_one_row(tables, most) / max(pairs[most], 1)
                est["one_row"] = each * sum(pairs[c] for columns, _ in rounds for c in columns)
            for e in est["parents"].values():
                e["seconds"] += est["prepare"] + est.get("one_row", 0.0)
        each = estimate.PROCESS_BYTES + (JOB_CELL_BYTES - CELL_BYTES) * cells
        estimate.share_out(est, each, heldout.HALVES, limits.jobs, room)
        return est

    with steps.progress.step("estimate") as detail:
        est = measure(None if limits.go_ahead or memory is None else limits.memory * memory)
        detail.update(estimate.described(est, memory, limits.minutes, limits.memory))
        detail["most_common_links"] = sum(x.fits for _, x in _read_links(tables))
        over = detail["over"]
    for k, e in est["parents"].items():
        print(f"With {k} parents: {estimate.words(e)}", flush=True)
    while ask and over and not limits.go_ahead:
        if not estimate.asked(est, memory, over, limits.minutes, limits.memory, terminal):
            raise estimate.NotAgreedError
        if est["parents"][str(max_parents)]["seconds"] is not None:
            break
        est = measure(None)  # the memory is fine: now the time can be measured
        over = [x for x in estimate.over(est, memory, limits.minutes, limits.memory) if x == estimate.TIME]
    return est


def _steps(
    source,
    out,
    choices,
    seed,
    max_parents,
    min_support,
    classpath,
    java,
    runner,
    limits,
    dates,
    go_on,
    terminal,
    steps,
    pool,
    most_common=True,
    prior=PRIOR_BDEU1,
) -> str:
    from .learn import learn_theory
    from .report import render_report

    with steps.first("check") as detail:
        if max_parents not in (2, 3):
            raise InputError("--max-parents is 2 or 3")
        try:
            check_prior(prior)
        except ValueError as e:
            raise InputError(f"--{e}") from None
        if out and out.exists() and not out.is_dir():
            raise InputError(f"{out.name}: this is a file; choose a new or empty folder")
        go_on = go_on and out is not None and not is_new(out)
        if out and not go_on and not is_new(out):
            raise InputError(
                f"{out.name}: this folder isn't empty; choose a new or empty one, or go on with the run in it (--continue)"
            )
        try:
            if out:
                owndata.check_place(source, out)
            done = owndata.check_data(source, owndata.read_choices(choices) if choices else None)
        except ValueError as e:
            raise InputError(e) from None
        if not done.loaded:
            left = "\n".join(f"TO SETTLE {x}" for x in done.report["to_settle"])
            raise NotReadyError(
                f"the tables aren't ready to learn from. Run 'check-data', and give your choices with --choices\n{left}"
            )
        settings = {"seed": seed, "max_parents": max_parents, "min_support": min_support, "prior": prior}
        checked = {
            "rows_left_out": sum(t["left_out"] for t in done.report["tables"] if t.get("left_out")),
            "links_not_used": [f"{k['table']}.{'+'.join(k['columns'])}" for k in done.report["links"] if not k["used"]],
        }
        if waiting := owndata.to_decide(done.report):
            checked["links_proposed"] = [
                {
                    "link": f"{k['table']}.{'+'.join(k['columns'])}",
                    "references": k["references"],
                    "not_learned": [f"{k['table']}.{x['column']}" for x in k["if_not_a_link"] if x["learn"]],
                    "says": owndata.proposed_text(k),
                }
                for k in waiting
            ]
            checked["link_choices"] = owndata.link_choices(done.report)
        data = done.loaded
        arcs = [
            heldout.ArcChoice(
                a["child"],
                a["parent"],
                tuple(a["links"]),
                a["choice"],
                tuple(map(tuple, a["same_rows"])) if "same_rows" in a else None,
            )
            for a in done.choices.arcs
        ]
        try:
            tables = heldout.Tables(done.db, done.links, data, arcs, most_common, prior)
        except ValueError as e:
            raise InputError(e) from None
        settings["aggregators"] = list(tables.aggregators)
        if most_common:
            settings["most_common"] = _most_common(tables)
        if arcs:
            settings["arc_choices"] = [a | tables.overtaken.get(i, {}) for i, a in enumerate(done.choices.arcs)]
        days, dated = by_time(tables, dates)
        if dated and dated["column"]:
            settings["dates"] = {k: dated.get(k) for k in ("column", "unit", "test_from")}
        planned = heldout.plan(tables, seed, days)
        java_side = None
        if runner is None and out:  # before it learns: without a Java side that can do it, there is no model to open
            runner = java_runner(classpath, java)
            java_side = java_side_sha256(classpath)
        detail.update(tables=len(data.schema.types), rows=sum(data.skeleton.n.values()), columns=len(data.order))
        # What has to be the same for a run to go on. ``--java`` isn't in it: another Java is what mends a run that found no good one
        record = {
            "command": "learn-data",
            "inputs": dict(sorted(done.source.db.inputs.items())),
            "choices": uses.fingerprint([done.choices, sorted(done.choices.treat.items()), data.order]),
            "settings": settings,
            "versions": {"mebn_learning": __version__, "numpy": np.__version__},
            "java_side": java_side,
        }
        if go_on:
            steps.open(out, record, go_on)
            if steps.again:
                print(
                    f"The Java part has changed since the step {', '.join(steps.again)} finished, so it is done again."
                )
    est = _agreed(tables, planned, max_parents, limits, terminal, steps, ask=out is not None)
    if out is None:
        return "Nothing was learned or written."
    seconds, jobs = (est["parents"][str(max_parents)][k] for k in ("seconds", "jobs")) if est else (0.0, 1)
    pool.share(jobs, tables)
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
                left = seconds
                if k > 1:  # with several jobs, as many rounds as jobs take about as long as one
                    each = spent / math.ceil((k - 1) / jobs)
                    left = each * (math.ceil((of - k + 1) / jobs) + of * after / jobs)
                steps.progress.update(round=k, of=of, seconds_left=round(left, 3))

            tested = scores(tables, heldout.score_hidden_rows(tables, seed, max_parents, on_round, planned, pool)) | {
                "dates": dated
            }
            if planned.random_days:
                tested["random_days"] = scores(tables, planned.random_days.tested)
            _write_json(out / "scores.json", tested)
            # Counted as soon as there is a score to see. When nothing could be tested, no row was used
            used = (
                uses.count(uses.of_data(done.source.db), _choices(done, tables, settings, dated))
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
                aggregators=list(tables.aggregators),
                mode_slots=tables.mode_slots if tables.most_common else None,
                prior=prior,
                among=tables.among,
                pool=pool,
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
                mode_as="helper" if most_common else None,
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
                each = (time.perf_counter() - start) / learned if k > jobs else one
                left = each * (to_learn - learned)
                steps.progress.update(half=k, of=of, seconds_left=round(left, 3))

            again = count_halves(
                tables,
                planned.tested,
                saved_arcs(theory),
                seed=seed,
                max_parents=max_parents,
                on_half=on_half,
                days=days,
                pool=pool,
            )
            supports = arc_supports(tables, theory)
            again = [a | supports[a["child"], a["parent"], tuple(a["links"])] for a in again]
            _write_json(out / "halves.json", again)
            pairs = heldout.reversed_pairs(tables, max_parents, pool)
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
            if settings.get("most_common"):
                theory = json.loads((learned / "theory.json").read_text(encoding="utf-8"))
                settings = settings | {"most_common": settings["most_common"] | {"used": _uses_most_common(theory)}}
            report = build_report(tested, again, settings, checked, reversed_order, used["test_uses"])
            _write_json(out / "report.json", report)
            (out / "report.md").write_text(render(report), encoding="utf-8")
            detail["better"] = sum(c["label"] == BETTER for c in report["columns"])
    report = _read_json(out / "report.json")
    return f"{report['says']['headline']}\nwrote {out} (report.md, report.json, learned/learned.ubf)"
