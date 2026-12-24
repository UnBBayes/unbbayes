"""When each row of a user's tables is from, and which of them a test on later rows hides (#3011).

One date column orders the rows. A row without a date takes the date of the row that it points to, directly or through others:
an item of an order is from the day of the order. When it points to several, the latest counts, because it can't be older than
that. What is left has one of two reasons:

* the row's table has no date and leads to none, such as a plane. Learning may use it in every period, as if it was known from
  the start, and the report says so;
* the date is empty or can't be read. The row could be from the test period, so the test neither learns from it nor scores it, and
  the same goes for the rows that point to it.

Whole days are hidden, never single rows, and the test period is made of whole months, weeks or days. The days are the groups of
``heldout.py``, which does the rest as it does for a region with its objects.
"""

from __future__ import annotations

import datetime
from collections import Counter
from dataclasses import dataclass, field

import numpy as np

from .core import Schema, Skeleton
from .heldout import DATED, NO_DATE, NOT_READ, Groups
from .relational import OWN, RawDatabase, _is_missing, mostly_dates

UNITS = ("month", "week", "day")
TEST_PART = 3  # the last third of the periods is the test
LEAST_LEARNING = 0.5  # the part of the rows that a proposed split must leave to learn from
EXAMPLES = 5  # how many different unreadable dates are named
NONE = "none"  # what the caller picks to use no date


def read_day(cell) -> int | None:
    """The day of a date written as ``2024-01-31``, with or without a time, as a number; ``None`` for anything else."""
    text = str(cell).strip()
    if not mostly_dates([text], 1.0):
        return None
    try:
        return datetime.date.fromisoformat(text[:10]).toordinal()
    except ValueError:  # such as 31 February
        return None


def period_of(day: int, unit: str) -> str:
    """The name of the month (``2024-01``), of the week (the date of its Monday) or of the day. Names sort by time."""
    d = datetime.date.fromordinal(day)
    if unit == "month":
        return d.isoformat()[:7]
    return (d - datetime.timedelta(d.weekday()) if unit == "week" else d).isoformat()


@dataclass
class DateColumn:
    """A column of dates in a user's tables."""

    table: str
    column: str
    days: np.ndarray  # each row's day as a number, 0 where there is none
    empty: int
    unreadable: Counter = field(default_factory=Counter)  # what is written there -> rows

    @property
    def name(self) -> str:
        return f"{self.table}.{self.column}"


def date_columns(db: RawDatabase) -> list[DateColumn]:
    """Every column of dates, also one that is part of a key or a link: a flight can find its weather by airport and day."""
    found = []
    for t, raw in db.tables.items():
        for c in raw.columns:
            cells = [v for v in raw.data[c] if not _is_missing(v)]
            declared = raw.kinds.get(c)
            if not cells or (declared or "date") != "date":
                continue
            if not declared and not mostly_dates([str(v).strip() for v in cells], OWN.dates_from):
                continue
            read = {v: read_day(v) for v in set(cells)}
            days = np.array([0 if _is_missing(v) else read[v] or 0 for v in raw.data[c]], dtype=np.int64)
            odd = Counter(str(v).strip() for v in cells if read[v] is None)
            found.append(DateColumn(t, c, days, raw.n - len(cells), odd))
    return found


@dataclass
class Split:
    """The periods in time order, the last ``test`` of which are the test."""

    unit: str
    periods: list[dict]  # period, rows, days
    test: int
    first: int  # the first day of the test

    def described(self) -> dict:
        learn = len(self.periods) - self.test
        return {
            "unit": self.unit,
            "test_from": self.periods[learn]["period"],
            "periods": [p | {"use": "learn" if i < learn else "test"} for i, p in enumerate(self.periods)],
        }


def split(days: np.ndarray, unit: str, test: int | None = None) -> Split | None:
    """The rows' periods, with the last third as the test, or the last ``test``. ``None`` when all are from one period."""
    rows = Counter(days[days > 0].tolist())
    periods: dict[str, dict] = {}
    start: dict[str, int] = {}
    for d in sorted(rows):
        name = period_of(d, unit)
        p = periods.setdefault(name, {"period": name, "rows": 0, "days": 0})
        p["rows"] += rows[d]
        p["days"] += 1
        start.setdefault(name, d)
    if len(periods) < 2:
        return None
    test = max(1, round(len(periods) / TEST_PART)) if test is None else test
    if not 0 < test < len(periods):
        raise ValueError(f"there are {len(periods)} {unit}s, so the test can have 1 to {len(periods) - 1} of them")
    return Split(unit, list(periods.values()), test, start[list(periods)[-test]])


def proposed(days: np.ndarray) -> Split | None:
    """Whole months when they leave at least half of the rows to learn from, else weeks, else days; if none does, the one that
    leaves the most. From the dates alone, never from a score. ``None`` when all the rows are from one day."""

    def learning(s: Split) -> float:
        return sum(p["rows"] for p in s.periods[: -s.test]) / sum(p["rows"] for p in s.periods)

    possible = [s for s in (split(days, u) for u in UNITS) if s]
    return next((s for s in possible if learning(s) >= LEAST_LEARNING), max(possible, key=learning, default=None))


def facts(column: DateColumn) -> dict:
    """What ``check.json`` says about a column of dates: what can't be read, and how each unit would split the rows."""
    best = proposed(column.days)
    by = {}
    for unit in UNITS:
        if s := split(column.days, unit):
            test = s.periods[-s.test :]
            by[unit] = {
                "periods": len(s.periods),
                "test": s.test,
                "test_from": test[0]["period"],
                "test_rows": sum(p["rows"] for p in test),
                "test_days": sum(p["days"] for p in test),
            }
    known = column.days[column.days > 0]
    return {
        "table": column.table,
        "column": column.column,
        "rows": len(column.days),
        "empty": column.empty,
        "unreadable": sum(column.unreadable.values()),
        "examples": [
            {"value": v, "rows": k}
            for v, k in sorted(column.unreadable.items(), key=lambda x: (-x[1], x[0]))[:EXAMPLES]
        ],
        "first": period_of(int(known.min()), "day") if len(known) else None,
        "last": period_of(int(known.max()), "day") if len(known) else None,
        "proposed": best.unit if best else None,
        "by": by,
    }


def row_days(schema: Schema, skel: Skeleton, column: DateColumn) -> dict[str, np.ndarray]:
    """The day of every row of every table: 0 where neither the row nor any that it leads to has one, and -1 where it can't be
    known, because a date is empty or unreadable."""
    own = column.days > 0
    days = {t: np.zeros(n, np.int64) for t, n in skel.n.items()}
    days[column.table] = column.days.copy()
    unknown = {t: np.zeros(n, bool) for t, n in skel.n.items()}

    def passed_on(values: dict[str, np.ndarray]) -> None:
        """From each row to those that point to it and have no date of their own, until nothing changes."""
        changed = True
        while changed:
            changed = False
            for f in schema.fks:
                new = np.maximum(values[f.src], values[f.dst][skel.fk[f.name]])
                if f.src == column.table:
                    new = np.where(own, values[f.src], new)
                if (new != values[f.src]).any():
                    values[f.src], changed = new, True

    passed_on(days)
    unknown[column.table] = ~own  # also when the row points to one with a date, such as the flight before
    passed_on(unknown)
    return {t: np.where(unknown[t], -1, days[t]) for t in days}


def day_groups(schema: Schema, skel: Skeleton, column: DateColumn, first: int) -> Groups:
    """The days as groups to hide. The halves are drawn from those before ``first``, where the test begins."""
    days = row_days(schema, skel, column)
    names = np.unique(np.concatenate([d[d > 0] for d in days.values()]))
    of = {}
    for t, d in days.items():
        if (d != 0).any():
            of[t] = np.where(d > 0, DATED + np.searchsorted(names, d), np.where(d < 0, NOT_READ, NO_DATE))
    return Groups(list(of), DATED + len(names), of, drawn=DATED + np.flatnonzero(names < first))
