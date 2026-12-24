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

Today a column is predicted from its parents only. The evaluation (``h5.py``) isn't changed; this uses its pieces.
"""

from __future__ import annotations

import math
from collections.abc import Callable
from dataclasses import dataclass, replace

import numpy as np
from scipy import sparse
from scipy.sparse.csgraph import breadth_first_order, connected_components

from .confirm import _best_one_set, _one_columns
from .core import PRIOR_BDEU1, Path, Schema, Skeleton, _without_diagonal, config_index
from .h5 import _Cached, _predict, _Rows
from .learn import candidates, fitted_table, map_family
from .relational import OWN, Loaded, RawDatabase, _classify, _is_missing, preprocess

ROUNDS = 5
FIRM = 30  # separate groups needed before a gain may be called better or worse
FEW = 10  # below this many groups there is no range
LEAST_ROWS = 20  # with fewer hidden rows for every column, the model is untested
RESAMPLES = 20_000
MOST_UNITS = 1_000  # what is resampled: the groups, or batches of them when there are more
AGGREGATORS = ("VALUE", "ANY")  # what UnBBayes can hold exactly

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


class Choices:
    """The groups that each column can be tested on. A **lookup table**, one that gives fewer than :data:`FEW` groups, is passed over
    as if it weren't there: three countries must not decide the groups of 40 airports and their flights. What it points at or what
    points at it takes its place, down to the column's own table. A circle is never passed over: its rows are linked."""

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

    def of(self, table: str, known: np.ndarray) -> tuple[list[Way], dict[str, int]]:
        """The ways of a column of ``table``, and the lookup tables that were passed over for it, each with the number of its rows that
        the known cells lead to: 3 of a list of 200 countries, when the data uses 3."""
        passed_over: dict[str, int] = {}
        while True:
            without = frozenset(passed_over)
            found = ways(self.schema, self.skel, self.made(without), table, without)
            most: dict[str, int] = {}  # by two links to the same table, the one that gives more groups counts
            for w in found:
                if not w.groups.circle and table not in w.groups.tables:
                    (t,) = w.groups.tables
                    most[t] = max(most.get(t, 0), len(np.unique(w.of[known])))
            small = {t: n for t, n in most.items() if n < FEW}
            if not small:
                return found, {t: passed_over[t] for t in self.schema.types if t in passed_over}
            passed_over |= small


def hidden_rows(schema: Schema, skel: Skeleton, groups: Groups, hide: np.ndarray) -> dict[str, np.ndarray]:
    """The rows of every table that learning must not see when the groups marked in ``hide`` are hidden: theirs, and every
    row that points at one of those, by any path."""
    start, n = _places(list(schema.types), skel)
    a, b = _linked_rows(schema.fks, start, skel)
    first = np.concatenate([start[t] + np.flatnonzero(hide[groups.of[t]]) for t in groups.tables])
    # From one more node, n, to the first hidden rows, and from each row to those that point at it
    ends = (np.concatenate([np.full(len(first), n), b]), np.concatenate([first, a]))
    reached = breadth_first_order(
        sparse.csr_matrix((np.ones(len(ends[0])), ends), shape=(n + 1, n + 1)), n, return_predecessors=False
    )
    hidden = np.zeros(n + 1, bool)
    hidden[reached] = True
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


@dataclass
class Tables:
    """A user's tables after ``check-data``: the rows that are kept, each link's target rows, the columns' order and how
    each one is treated (``kinds``)."""

    db: RawDatabase
    links: dict[str, np.ndarray | str]
    whole: Loaded  # as the saved model learns them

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
    arcs: list[tuple[str, tuple[str, ...]]]  # the columns that this round's model reads, each with its links
    learned_from: int  # how many rows the column was learned from


def learn_column(data: Loaded, g: _Cached, column: str, rows: np.ndarray, max_parents: int = 2):
    """One column learned on ``rows``: its features, its condition and its table."""
    a = data.schema.attr(column)
    y = data.values[column][rows]
    slots = candidates(data.schema, data.order, column, 2, frozenset(AGGREGATORS))
    if not slots:
        return (), None, fitted_table(y, a.r, [], [], prior=PRIOR_BDEU1)
    values = {**data.values, column: y}
    m = map_family(
        data.schema, _Rows(g, a.etype, rows), values, column, slots, max_parents, True, frozenset(AGGREGATORS)
    )
    return m["feats"], m["gate"], m["table"]


def one_round(
    tables: Tables, columns: dict[str, tuple[Way, np.ndarray]], hide: np.ndarray, seed: int, max_parents: int
) -> dict[str, Scored]:
    """Learns ``columns`` without the hidden groups and scores the known cells of those. The ways of all columns lead to the
    same groups. A row that is hidden only by another path is neither learned from nor scored: its turn is in another round."""
    schema, skel = tables.whole.schema, tables.whole.skeleton
    hidden = hidden_rows(schema, skel, next(iter(columns.values()))[0].groups, hide)
    data = tables.seen_by_learning(hidden)
    seen, everything = _Seen(data.schema, skel, hidden), _Cached(data.schema, skel)
    out = {}
    for c, (way, known) in columns.items():
        t = schema.attr(c).etype
        test, train = np.flatnonzero(hide[way.of] & known), np.flatnonzero(~hidden[t])
        if not len(test):
            continue
        if c not in data.values or not len(train):  # one value among the learning rows: there is nothing to learn
            nothing = np.zeros(len(test))
            out[c] = Scored(test, way.of[test], nothing, nothing, nothing, [], len(train))
            continue
        a, y = data.schema.attr(c), data.values[c]
        base = np.log(fitted_table(y[train], a.r, [], [])[0, y[test]])
        feats, gate, table = learn_column(data, seen, c, train, max_parents)
        parents = _predict(_Rows(everything, t, test), t, feats, gate, table, data.values, y[test]) if feats else base
        one = _one_row(data, seen, everything, c, train, test, [seed, 0, tables.whole.order.index(c)])
        out[c] = Scored(
            test,
            way.of[test],
            base,
            parents,
            one,
            sorted({(f.slot.attr, tuple(step.fk for step in f.slot.path)) for f in feats}),
            len(train),
        )
    return out


def _one_row(data: Loaded, seen: _Seen, everything: _Cached, column: str, train, test, seed: list[int]) -> np.ndarray:
    """The evaluation's ONE, which reads one linked row at a time, drawn at random. It draws once for each row of the
    table, so with the same seed the two calls below read the same rows, except that learning gets no hidden one."""
    a = data.schema.attr(column)
    slots = candidates(data.schema, data.order, column, 2, frozenset(AGGREGATORS))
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
    for _ in range(RESAMPLES // 500):
        s = sums[rng.integers(0, units, size=(500, units))].sum(1)
        means.append(s[:, :-1] / s[:, -1:])
    ends = np.percentile(np.concatenate(means), [(100 - level) / 2, 100 - (100 - level) / 2], axis=0)
    return [Gain(float(d.mean()), float(ends[0, k]), float(ends[1, k]), n) for k, d in enumerate(ds)]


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
    largest: float  # the share of the tested rows in the largest group
    rounds: list[Scored]
    passed_over: dict[str, int]  # the lookup tables, with how many of their rows are used: all rows share these few


@dataclass
class Plan:
    """What will be hidden, worked out before anything is learned. ``rounds``: the columns that are learned and scored in each
    round, with their ways and known cells, and the groups that it hides."""

    tested: dict[str, Tested]  # every column, in the learner's order; the rounds aren't in it yet
    rounds: list[tuple[dict[str, tuple[Way, np.ndarray]], np.ndarray]]

    def learnings(self, tables: Tables) -> dict[str, float]:
        """How many times each column is learned while testing; from a part of the rows counts as that part."""
        schema, skel = tables.whole.schema, tables.whole.skeleton
        found = dict.fromkeys(self.tested, 0.0)
        for columns, hide in self.rounds:
            hidden = hidden_rows(schema, skel, next(iter(columns.values()))[0].groups, hide)
            for c in columns:
                found[c] += float(1 - hidden[schema.attr(c).etype].mean())
        return found


def plan(tables: Tables, seed: int = 0) -> Plan:
    """Every column's groups, and which of them each round hides."""
    schema, skel = tables.whole.schema, tables.whole.skeleton
    choices = Choices(schema, skel)
    found, known = {}, {}
    for c in tables.whole.order:
        t, name = schema.attr(c).etype, c.split(".", 1)[1]
        known[c] = np.array([not _is_missing(v) for v in tables.db.tables[t].data[name]])
        possible, passed_over = choices.of(t, known[c])
        way = choose(possible, known[c])
        sizes = np.bincount(way.of[known[c]])
        found[c] = Tested(way, len(possible) - 1, float(sizes.max() / sizes.sum()), [], passed_over)
    # With a single group, there is nothing left to learn from
    testable = [c for c, x in found.items() if len(np.unique(x.way.of[known[c]])) > 1]
    rounds = []
    for g in choices.all():
        columns = {c: (found[c].way, known[c]) for c in testable if found[c].way.groups is g}
        if columns:
            fold = np.empty(g.n, int)
            fold[np.random.default_rng(seed).permutation(g.n)] = np.arange(g.n) % ROUNDS
            rounds += [(columns, fold == r) for r in range(min(ROUNDS, g.n))]
    return Plan(found, rounds)


def score_hidden_rows(
    tables: Tables,
    seed: int = 0,
    max_parents: int = 2,
    on_round: Callable[[int, int], None] | None = None,
    planned: Plan | None = None,
) -> dict[str, Tested]:
    """Every column's rounds, in the learner's order. ``on_round`` gets the number of the round that begins, and of how many."""
    planned = planned or plan(tables, seed)
    for k, (columns, hide) in enumerate(planned.rounds, 1):
        if on_round:
            on_round(k, len(planned.rounds))
        for c, scored in one_round(tables, columns, hide, seed, max_parents).items():
            planned.tested[c].rounds.append(scored)
    return planned.tested
