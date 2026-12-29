"""How well a model learned from a user's own tables predicts rows it hasn't seen (#3014).

There is no original model to compare with, so rows are hidden instead. In each of five rounds a fifth of the *groups* is hidden,
every column is learned from the other rows, and the hidden ones are scored. A group is a row of a table that points to no
other table, with the rows that point to it, directly or through others: a region with its objects and their reports.
Whole groups, because the rows of one region resemble each other: hiding single rows would make every column look too good.

**Learning sees only the learning rows.** The groups of numbers, the frequent values and the columns that are kept come from them.
A row that points at a hidden row is hidden too, and :class:`_Seen` leaves the hidden rows out of every path of links, so
no row that is learned from reads one. The test fills in one value given the others, so it may read other hidden rows.

A *gain* is the drop in log-loss against the column's own frequencies among the learning rows. Its range resamples whole groups and is
wider with more columns, so that seven columns don't bring seven chances of a false alarm.

**Each arc has two more numbers.** Its *own gain*: in each round the column is learned again from its other arcs only, and both
are scored on the same hidden rows. A second parent that says what the first one says gains nothing. And in how many of 20
random halves of the groups the learner finds the arc again (:func:`count_halves`); two of the five rounds share 75% of their
rows, so they would overstate that.

**With dates** (``bytime.py``, #3011), the groups are the days: one round hides those of the test period, and five more hide
random days, to compare with.

**Each column has two scores:** given everything else that is known (``given.py``), which is what a question in UnBBayes can use, and
from its parents only, which is what the arcs to it say. The evaluation (``h5.py``) isn't changed; this uses its pieces.
"""

from __future__ import annotations

import math
import time
from collections.abc import Callable, Iterator
from dataclasses import dataclass, field, replace
from functools import cached_property

import numpy as np
from scipy import sparse
from scipy.sparse.csgraph import breadth_first_order, connected_components

from .confirm import _best_one_set, _one_columns
from .core import PRIOR_BDEU1, Path, Schema, Skeleton, Slot, _without_diagonal, candidate_slots, config_index
from .given import log_given_all
from .h5 import _Cached, _predict, _Rows
from .jobs import Pool
from .learn import Work, candidates, fitted_table, map_family
from .mode import Link, links
from .relational import OWN, Loaded, RawDatabase, _classify, _is_missing, preprocess

ROUNDS = 5
HALVES = 20
MANY = 2  # a table is halved too when an arc goes through it and this many rows, on average, share one of its rows
FIRM = 30  # separate groups needed before a gain may be called better or worse
FEW = 10  # below this many groups there is no range
SAME_CHANCE = 1e-9  # probabilities that differ by less are equal
NO_CHANCE = 1e-12  # instead of 0, which has no logarithm; less than SAME_CHANCE
FIXED_ROWS = 5000  # learning a column takes as long as reading this many rows, plus its own: 2,400 to 6,500 measured with up to 20,000
LEAST_ROWS = 20  # with fewer hidden rows for every column, the model is untested
RESAMPLES = 20_000
MOST_UNITS = 1_000  # what is resampled: the groups, or batches of them when there are more
AGGREGATORS = ("VALUE", "ANY")  # what UnBBayes can hold exactly, whatever the number of related rows

Arc = tuple[str, tuple[str, ...]]  # the parent and the links to it, with ~ before one that is followed backwards

# With dates, the groups are the days, after one for the rows of tables without a date and one for the dates that can't be read
NO_DATE, NOT_READ, DATED = 0, 1, 2

BETTER, WORSE, NOT_CLEAR, NO_BETTER, UNTESTED = "better", "worse", "not-clear", "no-better", "untested"


# --- groups ----------------------------------------------------------------------------------------------------------


@dataclass
class Groups:
    """The groups that the rows of ``tables`` make: one table that points to no other, or tables that point at each other
    or at themselves (a circle). In a circle, rows linked through its own links are one group; its other links don't count,
    or two employees of the same airport would be one group, and soon the whole table would be."""

    tables: list[str]
    n: int
    of: dict[str, np.ndarray]  # table -> the group of each row
    circle: bool = False
    drawn: np.ndarray | None = None  # when the groups are days: those to learn from, which the halves are drawn from

    @property
    def by_day(self) -> bool:
        return self.drawn is not None

    def not_learned(self) -> np.ndarray:
        """The days that learning never sees: those of the test period, and the rows whose date can't be read."""
        hide = np.ones(self.n, bool)
        hide[NO_DATE] = False
        hide[self.drawn] = False
        return hide


@dataclass
class Way:
    """One path of links, by name, from a table's rows to the groups they are in: *the airport where the flight lands* and
    *the airport it leaves from* are two ways."""

    groups: Groups
    path: tuple[str, ...]
    of: np.ndarray  # the group of each row


def groupings(schema: Schema, skel: Skeleton, without: frozenset[str] = frozenset()) -> list[Groups]:
    """The tables whose rows make groups, in the schema's order, as if the tables in ``without`` weren't there."""
    number = {t: i for i, t in enumerate(schema.types)}
    ends = [(number[f.src], number[f.dst]) for f in schema.fks if not {f.src, f.dst} & without]
    size = len(number)
    links = sparse.csr_matrix(([1] * len(ends), tuple(zip(*ends)) if ends else ([], [])), shape=(size, size))
    _, circle = connected_components(links, directed=True, connection="strong")
    in_circle = {circle[a] for a, b in ends if circle[a] == circle[b]}
    points_on = {circle[a] for a, b in ends if circle[a] != circle[b]}
    found = []
    for c in dict.fromkeys(circle.tolist()):
        tables = [t for t in schema.types if circle[number[t]] == c]
        if c in points_on and c not in in_circle or without & set(tables):
            continue
        start, n = _places(tables, skel)
        a, b = _linked_rows([f for f in schema.fks if f.src in start and f.dst in start], start, skel)
        n_groups, group = connected_components(sparse.csr_matrix((np.ones(len(a)), (a, b)), shape=(n, n)), False)
        of = {t: group[start[t] : start[t] + skel.n[t]].astype(np.int64) for t in tables}
        found.append(Groups(tables, int(n_groups), of, c in in_circle))
    return found


def _places(tables: list[str], skel: Skeleton) -> tuple[dict[str, int], int]:
    """Where each table's rows start when the rows of all are numbered one after the other, and how many there are."""
    ends = np.cumsum([0, *[skel.n[t] for t in tables]]).tolist()
    return dict(zip(tables, ends)), ends[-1]


def _linked_rows(fks: list, start: dict[str, int], skel: Skeleton) -> tuple[np.ndarray, np.ndarray]:
    """The number of every row with one of the links, and of the row it points at."""
    a = [start[f.src] + np.arange(skel.n[f.src]) for f in fks]
    b = [start[f.dst] + skel.fk[f.name] for f in fks]
    return np.concatenate([np.zeros(0, int), *a]), np.concatenate([np.zeros(0, int), *b])


def _reached(first: np.ndarray, a: np.ndarray, b: np.ndarray, n: int) -> np.ndarray:
    """Which of ``n`` rows are in ``first`` or can be reached from there by the steps from ``a`` to ``b``."""
    # From one more node, n, to the first rows
    ends = (np.concatenate([np.full(len(first), n), a]), np.concatenate([first, b]))
    order = breadth_first_order(
        sparse.csr_matrix((np.ones(len(ends[0])), ends), shape=(n + 1, n + 1)), n, return_predecessors=False
    )
    found = np.zeros(n + 1, bool)
    found[order] = True
    return found


def ways(
    schema: Schema, skel: Skeleton, made: list[Groups], table: str, without: frozenset[str] = frozenset()
) -> list[Way]:
    """Every path of links from ``table`` to a group, in the order of the links in the data. No path visits a table twice,
    goes on inside a circle, where all linked rows are in the same group, or enters a table in ``without``."""
    home = {t: g for g in made for t in g.tables}
    found: list[Way] = []

    def go(t: str, path: tuple[str, ...], rows: np.ndarray, been: frozenset[str]) -> None:
        here = home.get(t)
        if here:
            found.append(Way(here, path, here.of[t][rows]))
            been = been | set(here.tables)
        for f in schema.fks:
            if f.src == t and f.dst not in been | without:
                go(f.dst, (*path, f.name), skel.fk[f.name][rows], been | {f.dst})

    go(table, (), np.arange(skel.n[table]), frozenset([table]))
    return found


def choose(candidates: list[Way], known: np.ndarray) -> Way:
    """The groups that a column is tested on, from the keys and from which of its cells are ``known``, never from a score:
    the fewest that are at least :data:`FIRM`, because fewer and larger groups are the stricter test; when none are, the
    most. Only groups with a known cell count. The first one wins a tie."""
    counted = [(w, len(np.unique(w.of[known]))) for w in candidates]
    firm = [x for x in counted if x[1] >= FIRM]
    return (min(firm, key=lambda x: x[1]) if firm else max(counted, key=lambda x: x[1]))[0]


@dataclass
class Passed:
    """A lookup table that didn't make a column's groups: how many of its rows the known cells lead to, which is 3 of a list of
    200 countries when the data uses 3. In a circle, also how many separate groups those make."""

    rows: int
    groups: int | None = None


class Choices:
    """The groups that each column can be tested on. A **lookup table**, one that gives fewer than :data:`FEW` groups, is passed over
    as if it weren't there: three countries must not decide the groups of 40 airports and their flights. What it points at or what
    points at it takes its place, down to the column's own table. Forty categories in one tree are a lookup table too, with a single
    group, but only for the columns of other tables: that its rows are linked is a reason not to test its own."""

    def __init__(self, schema: Schema, skel: Skeleton):
        self.schema, self.skel = schema, skel
        self._made: dict[frozenset[str], list[Groups]] = {}
        self._same: dict[tuple[str, ...], Groups] = {}

    def made(self, without: frozenset[str]) -> list[Groups]:
        """A table's groups don't depend on what is passed over, so there is one object for them, and the columns share its rounds."""
        if without not in self._made:
            found = groupings(self.schema, self.skel, without)
            self._made[without] = [self._same.setdefault(tuple(g.tables), g) for g in found]
        return self._made[without]

    def all(self) -> list[Groups]:
        """Every :class:`Groups` that a column may have been given, in the schema's order."""
        place = {t: i for i, t in enumerate(self.schema.types)}
        return sorted(self._same.values(), key=lambda g: place[g.tables[0]])

    def of(self, table: str, known: np.ndarray) -> tuple[list[Way], dict[str, Passed]]:
        """The ways of a column of ``table``, and the lookup tables that were passed over for it."""
        passed_over: dict[str, Passed] = {}
        while True:
            without = frozenset(passed_over)
            found = ways(self.schema, self.skel, self.made(without), table, without)
            most: dict[
                tuple[str, ...], tuple[int, bool]
            ] = {}  # of two links to the same table, the one with more groups counts
            for w in found:
                if table not in w.groups.tables:
                    k = tuple(w.groups.tables)
                    most[k] = (max(most.get(k, (0,))[0], len(np.unique(w.of[known]))), w.groups.circle)
            small: dict[str, Passed] = {}
            for tables, (n, circle) in most.items():
                if n < FEW:
                    small |= {t: Passed(self._used(table, known, t), n) if circle else Passed(n) for t in tables}
            if not small:
                return found, {t: passed_over[t] for t in self.schema.types if t in passed_over}
            passed_over |= small

    def _used(self, table: str, known: np.ndarray, to: str) -> int:
        """How many rows of ``to`` the known cells lead to, by any number of links: a category and those above it."""
        start, n = _places(list(self.schema.types), self.skel)
        a, b = _linked_rows(self.schema.fks, start, self.skel)
        first = start[table] + np.flatnonzero(known)
        return int(_reached(first, a, b, n)[start[to] : start[to] + self.skel.n[to]].sum())


def hidden_rows(schema: Schema, skel: Skeleton, groups: Groups, hide: np.ndarray) -> dict[str, np.ndarray]:
    """The rows of every table that learning must not see when the groups marked in ``hide`` are hidden: theirs, and every
    row that points at one of those, by any path."""
    start, n = _places(list(schema.types), skel)
    a, b = _linked_rows(schema.fks, start, skel)
    first = np.concatenate([start[t] + np.flatnonzero(hide[groups.of[t]]) for t in groups.tables])
    hidden = _reached(first, b, a, n)  # from each row to those that point at it
    return {t: hidden[start[t] : start[t] + skel.n[t]] for t in schema.types}


# --- one round -------------------------------------------------------------------------------------------------------


class _Seen(_Cached):
    """The links as learning may use them: no path goes through a hidden row or ends at one.

    What points at a hidden row is hidden itself (:func:`hidden_rows`), so from a row that is learned from, only a step
    down a link, to the rows that point here, can reach a hidden one."""

    def __init__(self, schema: Schema, skel: Skeleton, hidden: dict[str, np.ndarray]):
        super().__init__(schema, skel)
        self.hidden = hidden

    def path_matrix(self, start: str, path: Path) -> sparse.csr_matrix:
        if (start, path) not in self._pm:
            t = start
            m = sparse.identity(self.skel.n[start], dtype=np.int32, format="csr")
            for step in path:
                f = self.schema.fk(step.fk)
                rows = np.arange(self.skel.n[f.src])
                here = sparse.csr_matrix(
                    ((~self.hidden[f.src]).astype(np.int32), (rows, self.skel.fk[f.name])),
                    shape=(self.skel.n[f.src], self.skel.n[f.dst]),
                )
                m, t = (m @ here, f.dst) if step.fwd else (m @ here.T.tocsr(), f.src)
                m.eliminate_zeros()
                m.data[:] = 1  # a row is reached or it is not
            self._pm[start, path] = _without_diagonal(m) if path and t == start else m
        return self._pm[start, path]

    def _up_down_counts(self, start: str, path: Path, end: str, onehot: np.ndarray) -> np.ndarray:
        onehot[self.hidden[end]] = 0
        return super()._up_down_counts(start, path, end, onehot)


REMOVE, USE = "remove", "use"  # what the user can decide about an arc


@dataclass(frozen=True)
class ArcChoice:
    """What the user decided about an arc after seeing the model: ``remove`` it, or of several paths that lead every row to the same rows,
    ``use`` this one. ``same``: the paths that led to the same rows when the user decided, or None when the file doesn't say it."""

    child: str
    parent: str
    links: tuple[str, ...]
    choice: str
    same: tuple[tuple[str, ...], ...] | None = None

    def knew(self, other: ArcChoice) -> bool:
        """Whether the user could know that the two are about one arc. If the file doesn't say it, they could."""
        return self.same is None or other.links in self.same


def links_of(path) -> tuple[str, ...]:
    """The links of a path by name. On a table that points at itself, the direction tells a manager from those they manage."""
    return tuple(("" if step.fwd else "~") + step.fk for step in path)


@dataclass
class Tables:
    """A user's tables after ``check-data``: the rows that are kept, each link's target rows, the columns' order and how
    each one is treated (``kinds``)."""

    db: RawDatabase
    links: dict[str, np.ndarray | str]
    whole: Loaded  # as the saved model learns them
    arc_choices: list[ArcChoice] = field(default_factory=list)  # afterwards only those in force
    # What new or corrected rows did to a choice, by its place in the list that was given: for the report
    overtaken: dict[int, dict] = field(default_factory=dict, init=False)
    # Whether the most common value of the related rows is offered too, where UnBBayes can hold it (``mode.py``)
    most_common: bool = False
    # How every column is learned with few cases (``core.PRIORS``): in the rounds, the halves and the saved model alike. The methods that a
    # gain is measured against don't change with it, so the gains of two runs can be compared
    prior: str = PRIOR_BDEU1
    _first: dict[str, dict[tuple[str, ...], tuple[str, ...]]] = field(default_factory=dict)

    @cached_property
    def learning(self) -> Work:
        """For ``learn_theory`` in a pool of processes that have these tables."""
        return Work(self.whole.schema, self.whole.order, self.whole.skeleton, self.whole.values)

    @cached_property
    def turned_round(self) -> tuple[Loaded, _Cached]:
        """The same with the columns in the reverse order."""
        data = replace(self.whole, order=self.whole.order[::-1])
        return data, _Cached(data.schema, data.skeleton)

    @cached_property
    def links_to_many(self) -> list[Link]:
        """Every link to several rows, with the most rows that one row has there: of all the rows, so that every round, half and the
        saved model may use the same."""
        return links(_Cached(self.whole.schema, self.whole.skeleton))

    @cached_property
    def mode_slots(self) -> frozenset[Slot]:
        """Where the most common value may be used."""
        return frozenset(x.slot for x in self.links_to_many if x.fits) if self.most_common else frozenset()

    @property
    def aggregators(self) -> tuple[str, ...]:
        return (*AGGREGATORS, "MODE") if self.most_common else AGGREGATORS

    def __post_init__(self):
        """The choices must be about arcs that the learner could find. Which paths lead to the same rows depends on the rows, so a choice
        that was right may have nothing to say when they change. It is then left out and the report says so; the run goes on."""
        data, kept, beaten = self.whole, {}, {}
        for i, x in enumerate(self.arc_choices):
            name = f"the arc from {x.parent} to {x.child}"
            if x.child not in data.order or x.parent not in data.order:
                raise ValueError(f"choices: {name}: {x.parent if x.child in data.order else x.child} isn't learned")
            slots = candidates(data.schema, data.order, x.child, 2, frozenset(AGGREGATORS))
            over = [links_of(s.path) for s in slots if s.attr == x.parent]
            if x.links not in over:
                there = (
                    "; ".join(" and ".join(o) for o in over)
                    or "none, because a column can only depend on those before it"
                )
                raise ValueError(
                    f"choices: {name}: there is no path over {' and '.join(x.links) or 'no link'}. There is: {there}"
                )
            first = self.first_links(data.schema.attr(x.child).etype)
            if x.choice == USE and sum(first[o] == first[x.links] for o in over) < 2:
                if not x.same:
                    raise ValueError(
                        f"choices: {name}: no other path leads every row to the same rows, so there is nothing to choose"
                    )
                self.overtaken[i] = {"not_used": "one path"}
                continue
            if x.choice == REMOVE:
                apart = [o for o in x.same or () if o in over and first[o] != first[x.links]]
                if apart:
                    self.overtaken[i] = {"no_longer_same": [list(o) for o in apart]}
            arc = x.child, x.parent, first[x.links]
            if arc not in kept:
                kept[arc] = i, x
                continue
            j, y = kept[arc]
            if x.links == y.links or USE in (x.choice, y.choice) and x.knew(y) and y.knew(x):
                raise ValueError(f"choices: {name} is there twice")
            if x.choice == USE:  # the later of two, or the path that stays when the one that is now equal was removed
                kept[arc] = i, x
                beaten[j] = arc
            elif y.choice == USE:
                beaten[i] = arc
            # Two removals that are now about one arc are one
        for i, arc in beaten.items():
            self.overtaken[i] = {"not_used": "other choice", "other": list(kept[arc][1].links)}
        self.arc_choices = [x for _, x in kept.values()]

    def among(self, column: str) -> Callable[[Slot], bool] | None:
        """Which candidate parents the user's choices leave to ``column``, or None when they say nothing about it. Without an arc, its equal
        paths go too: another path to the same rows would only bring it back."""
        mine = [x for x in self.arc_choices if x.child == column]
        if not mine:
            return None
        first = self.first_links(self.whole.schema.attr(column).etype)

        def stays(s: Slot) -> bool:
            links = links_of(s.path)
            same = [x for x in mine if (x.parent, first[x.links]) == (s.attr, first[links])]
            return all(x.choice == USE and x.links == links for x in same)

        return stays

    def slots(self, data: Loaded, column: str) -> list[Slot]:
        """The candidate parents of ``column``, without those that the user left out."""
        found, among = candidates(data.schema, data.order, column, 2, frozenset(AGGREGATORS)), self.among(column)
        return found if among is None else [s for s in found if among(s)]

    def known(self, column: str) -> np.ndarray:
        """Which rows have a value of ``column``."""
        table, name = self.whole.schema.attr(column).etype, column.split(".", 1)[1]
        return np.array([not _is_missing(v) for v in self.db.tables[table].data[name]])

    def depending(self, columns) -> list[str]:
        """The other columns that may have one of ``columns`` as a parent."""
        data = self.whole
        return [d for d in data.order if d not in columns and any(s.attr in columns for s in self.slots(data, d))]

    def first_links(self, table: str) -> dict[tuple[str, ...], tuple[str, ...]]:
        """For each path of links from ``table``, the first path that leads every row to the same rows. When every report names
        the region its object is in, both ways to the region are one arc: which of the two the learner takes is a coin toss."""
        if table not in self._first:
            schema, skel = self.whole.schema, self.whole.skeleton
            g, seen, found = _Cached(schema, skel), {}, {}
            column = next(a.name for a in schema.attrs if a.etype == table)
            for slot in candidate_slots(schema, column, 2, allowed={a.name for a in schema.attrs}):
                links, end = links_of(slot.path), schema.attr(slot.attr).etype
                if links in found:
                    continue
                found[links] = links
                if [step.fwd for step in slot.path] == [True, False]:  # all rows that share a row: far too many to list
                    continue
                m = g.path_matrix(table, slot.path)
                for other, before in seen.setdefault(end, []):
                    if m.nnz == before.nnz and (m != before).nnz == 0:
                        found[links] = other
                        break
                else:
                    seen[end].append((links, m))
            self._first[table] = found
        return self._first[table]

    def arcs_of(self, column: str, feats) -> list[Arc]:
        """The arcs of a learned column, each with the first of the paths that are the same."""
        first = self.first_links(self.whole.schema.attr(column).etype)
        return sorted({(f.slot.attr, first[links_of(f.slot.path)]) for f in feats})

    def slots_of(self, column: str, arcs: set[Arc]) -> Callable[[Slot], bool]:
        """Whether a candidate parent is one of ``arcs``, and the user didn't leave it out."""
        first, among = self.first_links(self.whole.schema.attr(column).etype), self.among(column)
        return lambda x: (x.attr, first[links_of(x.path)]) in arcs and (among is None or among(x))

    def seen_by_learning(self, hidden: dict[str, np.ndarray]) -> Loaded:
        """The learner's data model when the groups of numbers, the frequent values and the columns that are kept come from the
        rows that aren't hidden. A column stays a number or a category, as the user saw it in *Columns*."""
        learned = {(c.table, c.column): c.kind for c in self.whole.columns if c.learned}
        tables = {}
        for t, raw in self.db.tables.items():
            shown = np.flatnonzero(~hidden[t]).tolist()
            kinds = {}
            for c in raw.columns:
                kind = learned.get((t, c), "drop")
                if kind != "drop" and c not in raw.kinds:
                    now = _classify(t, c, [raw.data[c][i] for i in shown], None, OWN)[0]
                    kind = kind if now in ("numeric", "categorical") else "drop"
                kinds[c] = kind
            tables[t] = replace(raw, kinds=kinds)
        ld = preprocess(replace(self.db, tables=tables, order=[]), OWN, {t: ~h for t, h in hidden.items()}, self.links)
        ld.order = [a for a in self.whole.order if a in ld.values]
        return ld


@dataclass
class Scored:
    """The hidden rows of one column in one round, and the log-probability that each method gave to their values."""

    rows: np.ndarray
    groups: np.ndarray
    frequencies: np.ndarray
    parents: np.ndarray
    one_row: np.ndarray
    given_all: np.ndarray  # rows by states: the log-probability of each state, given everything else that is known
    values: np.ndarray  # the state that each row has
    labels: list[str]  # of the states: the frequent values and the groups of numbers are this round's own
    read_by: list[str]  # the columns that depend on this one, in this round's models
    arcs: dict[Arc, np.ndarray]  # those of this round's model, each with its own gain on every row
    learned_from: int  # how many rows the column was learned from


def learn_column(
    data: Loaded,
    g: _Cached,
    column: str,
    rows: np.ndarray,
    max_parents: int = 2,
    among: Callable[[Slot], bool] | None = None,
    mode_slots: frozenset[Slot] = frozenset(),
    prior: str = PRIOR_BDEU1,
):
    """One column learned on ``rows``: its features, its condition and its table. ``among`` says which parents it may have,
    ``mode_slots`` where it may read the most common value, and ``prior`` how small counts are treated."""
    a = data.schema.attr(column)
    y = data.values[column][rows]
    slots = candidates(data.schema, data.order, column, 2, frozenset(AGGREGATORS))
    if among is not None:
        slots = [x for x in slots if among(x)]
    if not slots:
        return (), None, fitted_table(y, a.r, [], [], prior=prior)
    values = {**data.values, column: y}
    m = map_family(
        data.schema,
        _Rows(g, a.etype, rows),
        values,
        column,
        slots,
        max_parents,
        True,
        frozenset((*AGGREGATORS, "MODE") if mode_slots else AGGREGATORS),
        prior,
        mode_slots,
    )
    return m["feats"], m["gate"], m["table"]


def one_round(
    tables: Tables, columns: dict[str, tuple[Way, np.ndarray]], hide: np.ndarray, seed: int, max_parents: int
) -> dict[str, Scored]:
    """Learns ``columns`` without the hidden groups and scores the known cells of those. The ways of all columns lead to the
    same groups. A row that is hidden only by another path is neither learned from nor scored: its turn is in another round.
    The columns that may depend on them are learned too, from the same rows, because they say something about a hidden cell."""
    schema, skel = tables.whole.schema, tables.whole.skeleton
    hidden = hidden_rows(schema, skel, _groups(columns), hide)
    data = tables.seen_by_learning(hidden)
    seen, everything = _Seen(data.schema, skel, hidden), _Cached(data.schema, skel)
    shown = {t: np.flatnonzero(~x) for t, x in hidden.items()}
    models = {
        c: learn_column(
            data, seen, c, shown[schema.attr(c).etype], max_parents, tables.among(c), tables.mode_slots, tables.prior
        )
        for c in [*columns, *tables.depending(columns)]
        if c in data.values
        and len(shown[schema.attr(c).etype])  # with one value among the learning rows, nothing to learn
    }
    out = {}
    for c, (way, known) in columns.items():
        t = schema.attr(c).etype
        test, train = np.flatnonzero(hide[way.of] & known), shown[t]
        if not len(test):
            continue
        if c not in models:
            # Every method then says how often each value occurs, so none gains anything. With one value, the others have no chance
            values, r = tables.whole.values[c], schema.attr(c).r
            seen_rows = np.bincount(values[train], minlength=r)
            share = np.log(np.maximum(seen_rows / len(train), NO_CHANCE) if len(train) else np.full(r, 1 / r))
            same = share[values[test]]
            out[c] = Scored(
                test,
                way.of[test],
                same,
                same,
                same,
                np.tile(share, (len(test), 1)),
                values[test],
                tables.whole.labels[c],
                [],
                {},
                len(train),
            )
            continue
        a, y = data.schema.attr(c), data.values[c]
        base = np.log(fitted_table(y[train], a.r, [], [])[0, y[test]])

        def predicted(model, t=t, test=test, data=data, base=base, y=y) -> np.ndarray:
            feats, gate, table = model
            return _predict(_Rows(everything, t, test), t, feats, gate, table, data.values, y[test]) if feats else base

        parents, arcs = predicted(models[c]), tables.arcs_of(c, models[c][0])
        own = {
            x: parents
            - predicted(
                learn_column(
                    data,
                    seen,
                    c,
                    train,
                    max_parents,
                    tables.slots_of(c, {*arcs} - {x}),
                    tables.mode_slots,
                    tables.prior,
                )
            )
            for x in arcs
        }
        one = _one_row(tables, data, seen, everything, c, train, test, [seed, 0, tables.whole.order.index(c)])
        out[c] = Scored(
            test,
            way.of[test],
            base,
            parents,
            one,
            log_given_all(everything, c, test, models, data.values),
            y[test],
            data.labels[c],
            [d for d, m in models.items() if any(f.slot.attr == c for f in m[0])],
            own,
            len(train),
        )
    return out


def time_one_row(tables: Tables, column: str) -> float:
    """The seconds that the one-row method takes for ``column`` in a round, tried on all the rows."""
    data = tables.whole
    n = data.skeleton.n[data.schema.attr(column).etype]
    seen = _Seen(data.schema, data.skeleton, {t: np.zeros(k, bool) for t, k in data.skeleton.n.items()})
    t = time.perf_counter()
    _one_row(
        tables, data, seen, _Cached(data.schema, data.skeleton), column, np.arange(n), np.arange(n // 5), [0, 0, 0]
    )
    return time.perf_counter() - t


def _one_row(
    tables: Tables, data: Loaded, seen: _Seen, everything: _Cached, column: str, train, test, seed: list[int]
) -> np.ndarray:
    """The evaluation's ONE, which reads one linked row at a time, drawn at random. It draws once for each row of the
    table, so with the same seed the two calls below read the same rows, except that learning gets no hidden one."""
    a = data.schema.attr(column)
    slots = tables.slots(data, column)
    ytr, yte = data.values[column][train], data.values[column][test]
    if not slots:
        return np.log(fitted_table(ytr, a.r, [], [])[0, yte])
    learned, cards = _one_columns(np.random.default_rng(seed), seen, a.etype, slots, data.values)
    asked, _ = _one_columns(np.random.default_rng(seed), everything, a.etype, slots, data.values)
    best = _best_one_set(ytr, a.r, [x[train] for x in learned], cards, math.log(1.0 / len(slots)))
    table = fitted_table(ytr, a.r, [learned[j][train] for j in best], [cards[j] for j in best])
    cfg, _ = config_index([asked[j][test] for j in best], [cards[j] for j in best], len(yte))
    return np.log(table[cfg, yte])


# --- gains -----------------------------------------------------------------------------------------------------------


@dataclass
class Gain:
    mean: float
    low: float | None  # None below FEW groups
    high: float | None
    groups: int


def gain(d: np.ndarray, groups: np.ndarray, level: float, seed: int = 0) -> Gain:
    """The mean of ``d``, one number a row, with the range that ``level`` percent of the resamples of whole groups are in."""
    return gains([d], groups, level, seed)[0]


def gains(ds: list[np.ndarray], groups: np.ndarray, level: float, seed: int = 0) -> list[Gain]:
    """:func:`gain` for several numbers of the same rows, over the same resamples.

    More than :data:`MOST_UNITS` groups are first put together at random into that many batches of equal size. The batches are
    as independent as the groups, so the range means the same, and its cost no longer grows with the rows."""
    names, number = np.unique(groups, return_inverse=True)
    n = len(names)
    if n < FEW:
        return [Gain(float(d.mean()), None, None, n) for d in ds]
    unit, units = number, n
    if n > MOST_UNITS:
        unit, units = (np.random.default_rng([seed, 1]).permutation(n) % MOST_UNITS)[number], MOST_UNITS
    rows = np.bincount(unit).astype(float)
    sums = np.column_stack([*[np.bincount(unit, weights=d) for d in ds], rows])
    rng, means = np.random.default_rng(seed), []
    first = np.arange(500)[:, None] * units
    for _ in range(RESAMPLES // 500):
        # How often each unit is drawn, times its sums: the same as adding up the drawn ones, and several times as fast
        times = np.bincount((rng.integers(0, units, size=(500, units)) + first).ravel(), minlength=500 * units)
        s = times.reshape(500, units).astype(float) @ sums
        means.append(s[:, :-1] / s[:, -1:])
    ends = np.percentile(np.concatenate(means), [(100 - level) / 2, 100 - (100 - level) / 2], axis=0)
    return [Gain(float(d.mean()), float(ends[0, k]), float(ends[1, k]), n) for k, d in enumerate(ds)]


def helps(own: Gain | None) -> bool:
    """Whether an arc adds something that the column's other arcs don't."""
    return own is not None and own.groups >= FIRM and own.low > 0


def label(g: Gain, arcs: bool) -> str:
    """What may be said about a column. ``arcs``: whether any model, tested or saved, reads another column for it."""
    if not arcs:
        return NO_BETTER
    if g.groups < FIRM:
        return NOT_CLEAR
    return BETTER if g.low > 0 else WORSE if g.high < 0 else NOT_CLEAR


@dataclass
class Tested:
    """How one column was tested."""

    way: Way
    other_ways: int  # paths to other groups, which its rows may share across rounds
    known_groups: int  # those with a known value of the column
    largest: float  # the share of the tested rows in the largest group
    rounds: list[Scored]
    passed_over: dict[str, Passed]  # the lookup tables: hidden rows and the others share their few rows


@dataclass
class Plan:
    """What will be hidden, worked out before anything is learned. ``rounds``: the columns that are learned and scored in each
    round, with their ways and known cells, and the groups that it hides."""

    tested: dict[str, Tested]  # every column, in the learner's order; the rounds aren't in it yet
    rounds: list[tuple[dict[str, tuple[Way, np.ndarray]], np.ndarray]]
    days: Groups | None = None  # with dates: the only round hides the days of the test period
    random_days: Plan | None = None  # and this hides days at random, to compare with

    def all_rounds(self) -> list[tuple[dict[str, tuple[Way, np.ndarray]], np.ndarray]]:
        return self.rounds + (self.random_days.rounds if self.random_days else [])

    def learnings(self, tables: Tables) -> dict[str, float]:
        """How many times each column is learned in the rounds. From a part of the rows it takes less time, and counts as the
        part of the time that it takes."""
        return self._learnings(
            tables,
            [
                ([*columns, *tables.depending(columns)], _groups(columns), hide, 1)
                for columns, hide in self.all_rounds()
            ],
        )

    def halves(self, tables: Tables) -> dict[str, float]:
        """The same for the random halves of each column's groups. Halves of another table that an arc goes through come on top,
        and nobody knows the arcs yet."""
        firsts: dict[int, tuple[Groups, list[str]]] = {}
        for c, x in self.tested.items():
            if x.known_groups > 1:
                firsts.setdefault(id(x.way.groups), (x.way.groups, []))[1].append(c)
        parts = [(columns, groups, next(hidden_halves(groups, 0)), HALVES) for groups, columns in firsts.values()]
        return self._learnings(tables, parts)

    def _learnings(self, tables: Tables, parts: list[tuple[list[str], Groups, np.ndarray, int]]) -> dict[str, float]:
        schema, skel = tables.whole.schema, tables.whole.skeleton
        found = dict.fromkeys(self.tested, 0.0)
        for columns, groups, hide, times in parts:
            hidden = hidden_rows(schema, skel, groups, hide)
            for c in columns:
                rows = len(hidden[schema.attr(c).etype])
                shown = rows - hidden[schema.attr(c).etype].sum()
                found[c] += times * float((FIXED_ROWS + shown) / (FIXED_ROWS + rows))
        return found


def _groups(columns: dict[str, tuple[Way, np.ndarray]]) -> Groups:
    """Those of a round: the ways of all its columns lead to the same ones."""
    return next(iter(columns.values()))[0].groups


def _in_rounds(columns: dict[str, tuple[Way, np.ndarray]], groups: Groups, first: int, seed: int) -> list:
    """The groups from number ``first`` on, dealt at random to the rounds. With dates, rows that may be from any day are always hidden."""
    n = groups.n - first
    fold = np.full(groups.n, -1)
    fold[first + np.random.default_rng(seed).permutation(n)] = np.arange(n) % ROUNDS
    always = np.arange(groups.n) == NOT_READ if groups.by_day else np.zeros(groups.n, bool)
    return [(columns, (fold == r) | always) for r in range(min(ROUNDS, n))]


def plan(tables: Tables, seed: int = 0, days: Groups | None = None) -> Plan:
    """Every column's groups, and which of them each round hides. With ``days`` (``bytime.day_groups``), the test is on the later
    days; a column whose table has no date isn't tested, and keeps the groups that its halves are drawn from."""
    schema, skel = tables.whole.schema, tables.whole.skeleton
    choices = Choices(schema, skel)
    found, known = {}, {}
    for c in tables.whole.order:
        t = schema.attr(c).etype
        known[c] = tables.known(c)
        possible, passed_over = choices.of(t, known[c])
        way = choose(possible, known[c])
        sizes = np.bincount(way.of[known[c]])
        found[c] = Tested(
            way, len(possible) - 1, int((sizes > 0).sum()), float(sizes.max() / sizes.sum()), [], passed_over
        )
    # With a single group, there is nothing left to learn from
    testable = [c for c, x in found.items() if x.known_groups > 1]
    rounds = []
    for g in choices.all():
        columns = {c: (found[c].way, known[c]) for c in testable if found[c].way.groups is g}
        if columns:
            rounds += _in_rounds(columns, g, 0, seed)
    return Plan(found, rounds) if days is None else _by_day(schema, found, known, days, seed)


def _by_day(schema: Schema, found: dict[str, Tested], known: dict[str, np.ndarray], days: Groups, seed: int) -> Plan:
    later, whole, columns = days.not_learned(), {}, {}

    def tested(way: Way, counted: np.ndarray, scored: np.ndarray) -> Tested:
        sizes = np.bincount(way.of[scored]) if scored.any() else np.ones(1)
        return Tested(way, 0, len(np.unique(way.of[counted])), float(sizes.max() / sizes.sum()), [], {})

    for c in found:
        t = schema.attr(c).etype
        if t in days.tables:
            way = Way(days, (), days.of[t])
            dated = known[c] & (way.of >= DATED)
            columns[c] = (way, dated)
            hidden = later[way.of]
            found[c], whole[c] = tested(way, dated & ~hidden, dated & hidden), tested(way, dated, dated)
    rounds = [(columns, later)] if columns else []
    return Plan(found, rounds, days, Plan(whole, _in_rounds(columns, days, DATED, seed) if columns else []))


def _round(tables: Tables, item: tuple) -> dict[str, Scored]:
    return one_round(tables, *item)


def score_hidden_rows(
    tables: Tables,
    seed: int = 0,
    max_parents: int = 2,
    on_round: Callable[[int, int], None] | None = None,
    planned: Plan | None = None,
    pool: Pool | None = None,
) -> dict[str, Tested]:
    """Every column's rounds, in the learner's order. ``on_round`` gets the number of the round that begins, and of how many. With
    a ``pool`` of several processes, whose shared object is ``tables``, the next ones have begun too."""
    planned = planned or plan(tables, seed)
    rounds = planned.all_rounds()
    results = (pool or Pool(1, tables)).in_order(
        _round, [(columns, hide, seed, max_parents) for columns, hide in rounds]
    )
    for k in range(1, len(rounds) + 1):
        if on_round:
            on_round(k, len(rounds))
        tested = planned.tested if k <= len(planned.rounds) else planned.random_days.tested
        for c, scored in next(results).items():
            tested[c].rounds.append(scored)
    return planned.tested


@dataclass
class Pick:
    """The rows that the model ranks highest for one value, given everything else known: a tenth of those tested."""

    value: str
    rows: int
    found: int | None  # those of them that have the value, or None when the rounds have no such group of numbers
    at_random: float  # how many a random tenth would have, on average


def picks(tables: Tables, column: str, tested: Tested) -> list[Pick]:
    """For each value of the saved model, which also says which rows have it: a group of numbers has the saved limits in all rounds.
    The rounds only rank the rows. A value that wasn't frequent in a round is ranked there by the chance of *other*, and a group of
    numbers by that of the group in the same place, whose limits differ slightly. A round with another number of groups still has a lowest
    and a highest one, but nothing to rank a group in between by.

    A table has few different rows, so many cells get the same probability. Those share the places that are left for them: by their order in
    the file, which is often sorted, the count could be almost anything."""
    whole, rounds = tables.whole, tested.rounds
    n = sum(len(r.rows) for r in rounds) // 10
    if not n:
        return []
    labels = [x for x in whole.labels[column] if x != "missing"]
    kind = next(c.kind for c in whole.columns if f"{c.table}.{c.column}" == column)
    out = []
    for k, value in enumerate(labels):
        chance, has, same_groups = [], [], True
        for r in rounds:
            there = [x for x in r.labels if x != "missing"]
            has.append(whole.values[column][r.rows] == k)
            if kind == "numeric":
                ends = {0: 0, len(labels) - 1: len(there) - 1}
                place = k if len(there) == len(labels) else ends.get(k)
                same_groups = same_groups and place is not None
            else:
                place = there.index(value) if value in there else there.index("other") if "other" in there else None
            chance.append(r.given_all[:, place] if place is not None else np.full(len(r.rows), -np.inf))
        hit, p = np.concatenate(has), np.exp(np.concatenate(chance))
        last = np.sort(p)[-n]
        above, tied = p >= last + SAME_CHANCE, np.abs(p - last) < SAME_CHANCE
        found = hit[above].sum() + (n - above.sum()) * hit[tied].mean()
        out.append(Pick(value, n, math.floor(found + 0.5) if same_groups else None, round(float(n * hit.mean()), 4)))
    return out


def _reversed(tables: Tables, item: tuple[str, int]) -> set[frozenset[str]]:
    (data, g), (c, max_parents) = tables.turned_round, item
    rows = np.arange(data.skeleton.n[data.schema.attr(c).etype])
    return {
        frozenset({c, f.slot.attr})
        for f in learn_column(data, g, c, rows, max_parents, tables.among(c), tables.mode_slots, tables.prior)[0]
    }


def reversed_pairs(tables: Tables, max_parents: int = 2, pool: Pool | None = None) -> set[frozenset[str]]:
    """The pairs of columns that an arc joins when every column is learned with the order reversed. An arc may turn round, but a
    pair that is no longer joined was there only because of the order."""
    # the columns that are last in this order have the most candidate parents, so they start first
    found = (pool or Pool(1, tables)).run(_reversed, [(c, max_parents) for c in tables.whole.order])
    return set().union(*(pairs for _, pairs in found))


# --- random halves ---------------------------------------------------------------------------------------------------


@dataclass
class Found:
    """In how many of the random halves of one table's rows, or of a circle's groups, an arc was found."""

    tables: list[str]
    times: int
    kept: float  # the share of the column's rows that a half learns from, on average; with dates, of those before the test period
    by_day: bool = False  # halves of the days to learn from


def random_halves(n: int, seed: int) -> Iterator[np.ndarray]:
    """Which of ``n`` groups are in each of the :data:`HALVES`. No group is drawn twice for a half, as a bootstrap would do:
    a copied row looks like more evidence than there is."""
    rng = np.random.default_rng(7 + seed)
    for _ in range(HALVES):
        half = np.zeros(n, bool)
        half[rng.permutation(n)[: n // 2]] = True
        yield half


def hidden_halves(groups: Groups, seed: int) -> Iterator[np.ndarray]:
    """The groups to hide for each of :func:`random_halves`. With dates, a half is one of the days to learn from."""
    if not groups.by_day:
        yield from (~half for half in random_halves(groups.n, seed))
        return
    for half in random_halves(len(groups.drawn), seed):
        hide = groups.not_learned()
        hide[groups.drawn[~half]] = True
        yield hide


def shared_tables(
    schema: Schema, skel: Skeleton, made: list[Groups], own: Groups, column: str, arc: Arc
) -> list[Groups]:
    """The tables that ``arc`` goes through where many rows share one row, other than the column's ``own`` groups. Sixty flights
    of one plane say the same thing about the plane sixty times, and halves of the airports don't show that."""
    t = schema.attr(column).etype
    rows, home, found = np.arange(skel.n[t]), {x: g for g in made for x in g.tables}, {}
    for link in arc[1]:
        f = schema.fk(link.removeprefix("~"))
        if link.startswith("~"):
            t, rows = f.src, np.arange(skel.n[f.src])
            continue
        t, rows = f.dst, skel.fk[f.name][rows]
        if t not in own.tables and len(rows) >= MANY * len(np.unique(rows)):
            groups = home.get(t) or Groups([t], skel.n[t], {t: np.arange(skel.n[t])})
            # A lookup table, as in Choices: half of three countries is one, and of a list of 200 only those in use count
            if len(np.unique(groups.of[t][rows])) < FEW:
                continue
            found[tuple(groups.tables)] = groups
    return list(found.values())


def _half(tables: Tables, item: tuple) -> dict[str, tuple[float, list[Arc]]]:
    """One half: for each column, the share of its rows that it was learned from, and its arcs."""
    columns, groups, hide, never, max_parents = item
    schema, skel = tables.whole.schema, tables.whole.skeleton
    hidden = {t: x | never[t] for t, x in hidden_rows(schema, skel, groups, hide).items()}
    data = tables.seen_by_learning(hidden)
    seen, out = _Seen(data.schema, skel, hidden), {}
    for c in columns:
        t = schema.attr(c).etype
        rows = np.flatnonzero(~hidden[t])
        found = c in data.values and len(rows)
        out[c] = (
            len(rows) / max(1, int((~never[t]).sum())),
            tables.arcs_of(
                c, learn_column(data, seen, c, rows, max_parents, tables.among(c), tables.mode_slots, tables.prior)[0]
            )
            if found
            else [],
        )
    return out


def count_halves(
    tables: Tables,
    tested: dict[str, Tested],
    arcs: dict[str, list[Arc]],
    seed: int = 0,
    max_parents: int = 2,
    on_half: Callable[[int, int, int, int], None] | None = None,
    days: Groups | None = None,
    pool: Pool | None = None,
) -> dict[tuple[str, Arc], list[Found]]:
    """In how many random halves each of ``arcs``, by column, is learned again: halves of the column's own groups first, then of
    each table in :func:`shared_tables`. The lowest count is the one to show. An arc has no entry when there is nothing to halve, and
    neither when its column has known values in fewer than :data:`FEW` groups: half of eight countries is four rows. ``on_half`` gets
    the number of the half, how many there are, and how many columns were learned before it, of how many. With ``days``, no half has a row
    of the test period, whatever it is a half of."""
    schema, skel = tables.whole.schema, tables.whole.skeleton
    made = groupings(schema, skel)
    never = {t: np.zeros(n, bool) for t, n in skel.n.items()}
    if days is not None:
        never = hidden_rows(schema, skel, days, days.not_learned())
    jobs: dict[tuple[tuple[str, ...], bool], tuple[Groups, dict[str, list[Arc]]]] = {}
    for c, found in arcs.items():
        way = tested[c].way
        if tested[c].known_groups < FEW:
            continue
        for arc in found:
            for g in [way.groups, *shared_tables(schema, skel, made, way.groups, c, arc)]:
                jobs.setdefault((tuple(g.tables), g.by_day), (g, {}))[1].setdefault(c, []).append(arc)
    out: dict[tuple[str, Arc], list[Found]] = {}
    done = learned = 0
    to_learn = HALVES * sum(len(columns) for _, columns in jobs.values())
    items = [
        (list(columns), groups, hide, never, max_parents)
        for groups, columns in jobs.values()
        for hide in hidden_halves(groups, seed)
    ]
    halves = (pool or Pool(1, tables)).in_order(_half, items)
    for groups, columns in jobs.values():
        times = {(c, arc): 0 for c in columns for arc in columns[c]}
        kept = dict.fromkeys(columns, 0.0)
        for _ in range(HALVES):
            done += 1
            if on_half:
                on_half(done, HALVES * len(jobs), learned, to_learn)
            learned += len(columns)
            for c, (share, found) in next(halves).items():
                kept[c] += share / HALVES
                for arc in found:
                    if (c, arc) in times:
                        times[c, arc] += 1
        for (c, arc), k in times.items():
            entry = Found(groups.tables, k, kept[c], groups.by_day)
            place = out.setdefault((c, arc), [])
            own = tested[c].way.groups
            place.insert(0 if (groups.tables, groups.by_day) == (own.tables, own.by_day) else len(place), entry)
    return out
