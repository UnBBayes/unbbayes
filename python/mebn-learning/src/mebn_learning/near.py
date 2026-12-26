"""The rows a question about one row needs, and the links between them (#3015).

A question asked with every row of the tables and none of their links can't be answered: UnBBayes reads a relation with
no finding as unknown (#2118) and sums over every row it could point to. :class:`Near` picks the rows that can change the
answer, and :meth:`Near.world` writes them with **every** relation of each.

**Which rows.** The learned arcs tie the values of rows together: a value depends on the values that its family's slots
reach. From the asked value, the search follows the arcs both ways, directly or through other rows, and stops where a
known value cuts the influence (the Bayes-ball rules: Shachter, "Bayes-Ball: The Rational Pastime", UAI 1998). What it
returns is enough for the *same* answer as all rows with all their links and all known values:

* every value whose distribution the answer needs comes with all the values it reads, and with the rows on the way
  (a link table's row between two others);
* a row that is only there because an included row points to it brings its own relations. Its values can't change the answer,
  so it has none, but for the next point.

**Known rows that a link doesn't need (#3230).** UnBBayes builds a table over every row that a link reads, also over the known
ones. When all features of a value ask "is any of them ..." over a slot, a known row whose value none of them asks for changes
nothing there, and of the known rows with a value they do ask for, one is enough. The search doesn't follow such an arc
(:meth:`Near.needed`), so the row stays out unless something else needs it. When it is in the file for another reason, UnBBayes
reads it over the link again: then it must come with its value (``Question.settled``), or it would be read as unknown.

**A limit.** :meth:`Near.cut` makes the set smaller. It leaves out only rows that no remaining row reads: that forgets
something known, and says nothing false. Leaving out one that is read would, since the exported model reads a missing late
sibling as "none is late". What a cut set answers is therefore exactly the answer with fewer things known. A set can be
impossible to cut far enough, and then there is no answer (:class:`CannotCut`).

``h5.py`` and the evaluation don't use this module.
"""

from __future__ import annotations

import heapq
from collections import deque
from collections.abc import Callable, Iterable, Mapping
from dataclasses import dataclass, field

import numpy as np

from .core import Path, Schema, Skeleton, Step
from .dataio import feature_from_dict, gate_from_dict
from .mtheory import identifier
from .roundtrip import entity_name

Node = tuple[str, int]  # (attribute, row)
Row = tuple[str, int]  # (entity type, row)


class CannotCut(ValueError):
    """The limit can't be met by leaving out only rows that nothing depends on. ``fewest`` rows have to stay."""

    def __init__(self, fewest: int, most: int):
        super().__init__(f"other rows depend on {fewest} of the rows, more than {most}")
        self.fewest = fewest


class NotExact(ValueError):
    """The question needs a family that the exported model doesn't have exactly."""


@dataclass(frozen=True)
class Question:
    """What :class:`Near` found for one asked value."""

    asked: Node
    computed: frozenset[Node]  # the values whose distributions the answer needs, the asked one included
    used: Mapping[Node, int]  # the known values that can change the answer
    rows: frozenset[Row]  # the rows of both, and of the values that ``computed`` reads
    left_out: frozenset[Row] = frozenset()  # what a limit took away
    # known values that ``computed`` reads over arcs it doesn't need
    settled: Mapping[Node, int] = field(default_factory=dict)

    @property
    def known(self) -> dict[Node, int]:
        """Every known value that the answer rests on."""
        return {**self.settled, **self.used}

    @property
    def approximate(self) -> bool:
        return bool(self.left_out)


def key_words(key: Mapping[str, str]) -> str:
    """``id O194``, or ``airport JFK, day 3`` for a key of several columns."""
    return ", ".join(f"{column} {value}" for column, value in key.items())


def most_common(found: list[int | None], states: int) -> tuple[int, bool]:
    """The most common of the states in ``found``: the first of several, and ``states`` when there is none, as the learner counts. And
    whether it stays that whatever the values are that aren't known (None)."""
    if not found:
        return states, True
    counts = [found.count(v) for v in range(states)]
    top, open_ = max(range(states), key=counts.__getitem__), found.count(None)
    return top, all(counts[v] + open_ < counts[top] + (v > top) for v in range(states) if v != top)


class Near:
    """The learned arcs over the rows of one data set."""

    def __init__(self, schema: Schema, skel: Skeleton, theory: Mapping):
        self.schema, self.skel = schema, skel
        self.type_of = {a.name: a.etype for a in schema.attrs}
        self.states = {a.name: a.r for a in schema.attrs}
        self._fk = {f.name: f for f in schema.fks}
        self.features, self.gates = {}, {}
        self.mode_as = theory.get("mode_as")
        for attr, fam in theory["families"].items():
            self.features[attr] = [feature_from_dict(f) for f in fam["map"]["features"]]
            self.gates[attr] = gate_from_dict(fam["map"]["gate"])
        self.key_of: Callable[[str, int], dict | None] = lambda etype, i: (
            None
        )  # a row's key in the user's tables; ``ask`` sets it
        self._readers: dict[str, list[tuple[str, Path]]] = {}  # attribute -> (who reads it, the path back to that one)
        for attr, feats in self.features.items():
            for path in dict.fromkeys((f.slot.attr, f.slot.path) for f in feats):
                back = tuple(Step(s.fk, not s.fwd) for s in reversed(path[1]))
                self._readers.setdefault(path[0], []).append((attr, back))
        # the rows that point at a row, per relation: a stable sort of the keys, cut where each target starts
        self._pointing = {}
        for f in schema.fks:
            order = np.argsort(skel.fk[f.name], kind="stable")
            self._pointing[f.name] = (order, np.searchsorted(skel.fk[f.name][order], np.arange(skel.n[f.dst] + 1)))

    # --- links ---------------------------------------------------------------------------------------------------

    def _step(self, row: Row, step: Step) -> list[Row]:
        f, i = self._fk[step.fk], row[1]
        if step.fwd:
            return [(f.dst, int(self.skel.fk[f.name][i]))]
        order, cuts = self._pointing[f.name]
        return [(f.src, int(j)) for j in order[cuts[i] : cuts[i + 1]]]

    def _walk(self, start: Row, path: Path) -> list[list[Row]]:
        """The rows after each step of ``path``. The learner's rule holds at the end: a row doesn't reach itself."""
        here, stages = [start], []
        for step in path:
            here = list(dict.fromkeys(r for h in here for r in self._step(h, step)))
            stages.append(here)
        if stages:
            stages[-1] = [r for r in here if r != start]
        return stages or [[start]]

    def _in_gate(self, node: Node) -> bool:
        gate = self.gates[node[0]]
        return gate is None or bool(self.skel.sub[gate.sub][node[1]]) == gate.positive

    @staticmethod
    def name(etype: str, i: int) -> str:
        """The name of a row in UnBBayes, as the findings file writes it."""
        return entity_name(identifier(etype), i)

    def called(self, etype: str, i: int) -> str:
        """What a message calls a row: its own key when it's known, as in ``id O194``, else its name in UnBBayes."""
        key = self.key_of(etype, i)
        return key_words(key) if key else self.name(etype, i)

    def row(self, node: Node) -> Row:
        return self.type_of[node[0]], node[1]

    def reads(self, node: Node) -> list[tuple[Path, str, list[Node]]]:
        """What the distribution of ``node`` reads: per slot its path, its attribute and the values it reaches."""
        if not self._in_gate(node):
            return []
        slots = dict.fromkeys((f.slot.path, f.slot.attr) for f in self.features[node[0]])
        return [(p, a, [(a, i) for _, i in self._walk(self.row(node), p)[-1]]) for p, a in slots]

    def parents(self, node: Node) -> list[Node]:
        return list(dict.fromkeys(n for _, _, reached in self.reads(node) for n in reached))

    def _needed_of(
        self, node: Node, path: Path, attr: str, reached: list[Node], known: Mapping[Node, int]
    ) -> list[Node]:
        aggs = [f.agg for f in self.features[node[0]] if (f.slot.path, f.slot.attr) == (path, attr)]
        if any(a[0] != "ANY" for a in aggs):
            return reached
        missing, out = {a[1] for a in aggs}, []  # the values asked for that no known row has shown yet
        for n in reached:
            v = known.get(n)
            if v is None or v in missing:
                out.append(n)
                missing.discard(v)
        return out

    def needed(self, node: Node, known: Mapping[Node, int]) -> list[Node]:
        """The parents of ``node`` without the known ones that make no difference to it, given the others."""
        found = (n for p, a, reached in self.reads(node) for n in self._needed_of(node, p, a, reached, known))
        return list(dict.fromkeys(found))

    def children(self, node: Node) -> list[Node]:
        found = ((c, i) for c, back in self._readers.get(node[0], ()) for _, i in self._walk(self.row(node), back)[-1])
        return [n for n in dict.fromkeys(found) if self._in_gate(n)]

    def line(self, node: Node, known: Mapping[Node, int]) -> tuple[int | None, list[tuple[Path, str, str, int | None]]]:
        """The line of its table that ``node`` is read from, and what it says of the linked rows: the path, the attribute, ``is``
        (the state), ``some`` or ``none`` (a linked row with it), ``most`` (the most common one) or ``empty`` (no linked row), and the state. The line is None when it hangs on a value that isn't
        known. A row outside the gate has the table's last line, which says nothing."""
        attr = node[0]
        if not self._in_gate(node):
            return self._last_line(attr), []
        place, says, is_open = 0, [], False
        for f in self.features[attr]:
            path, of = f.slot.path, f.slot.attr
            found = [known.get((of, i)) for _, i in self._walk(self.row(node), path)[-1]]
            if f.agg[0] == "ANY":
                shown = f.agg[1] in found
                is_open |= not shown and None in found
                digit, card = int(shown), 2
                says.append((path, of, "some" if shown else "none", f.agg[1]))
            elif f.agg[0] == "MODE":
                card = self.states[of] + 1
                digit, sure = most_common(found, self.states[of])
                is_open |= not sure
                says.append((path, of, "most", digit) if found else (path, of, "empty", None))
            else:  # one linked row; state 0 without one, as the learner counts
                state = found[0] if found else 0
                is_open |= state is None
                digit, card = state or 0, self.states[of]
                says.append((path, of, "is", digit))
            place = place * card + digit  # the first parent is the most significant digit, as in ``core.config_index``
        return (None, []) if is_open else (place, says)

    def _last_line(self, attr: str) -> int:
        lines = 1
        for f in self.features[attr]:
            lines *= 2 if f.agg[0] == "ANY" else self.states[f.slot.attr] + (f.agg[0] == "MODE")
        return lines

    def read_from(self, q: Question) -> list[Node]:
        """The values whose tables the answer comes from, the asked one first. ``computed`` has them, and also known values that read
        the same line whatever the answer is, so they say nothing about it: a port that is busy, when a known flight is late anyway."""
        found = [n for n in q.computed if n not in q.known or self.line(n, q.known)[0] is None]
        return [q.asked, *sorted(set(found) - {q.asked})]

    # --- the rows of a question ------------------------------------------------------------------------------------

    def question(self, asked: Node, known: Mapping[Node, int]) -> Question:
        """The rows and known values that can change the answer. The asked value itself is never taken as known."""
        return self._search(asked, {n: v for n, v in known.items() if n != asked}, frozenset())

    def check_exact(self, q: Question) -> None:
        """Raises :class:`NotExact` when ``q`` needs a family that the exported model only approximates. A theory that uses the most
        common value only where UnBBayes can build its table says so (``mode_as``, see ``mode.py``)."""
        if self.mode_as:
            return
        for attr in sorted({n[0] for n in q.computed}):
            if any(f.agg[0] not in ("VALUE", "ANY") for f in self.features[attr]):
                raise NotExact(
                    f"{attr} was learned with the most frequent value of its linked rows (MODE), which UnBBayes can't "
                    "compute exactly: learn again with --aggregators VALUE,ANY"
                )

    def _search(self, asked: Node, known: Mapping[Node, int], without: frozenset[Row]) -> Question:
        """Bayes-ball from ``asked``: a value passes the search on to what it reads, to what reads it, or to neither."""
        up, down, used = set(), set(), {}  # up: the values that asked for what they read
        todo = deque([(asked, True)])  # (value, whether the search came from one that reads it)
        while todo:
            node, from_reader = todo.popleft()
            if node in known:
                used[node] = known[node]
                go_up, go_down = not from_reader, False  # known: only what reads into it can matter, seen from above
            else:
                go_up, go_down = from_reader, True
            if go_up and node not in up:
                up.add(node)
                todo.extend((p, True) for p in self.needed(node, known))
            if go_down and node not in down:
                down.add(node)
                todo.extend((c, False) for c in self.children(node) if self.row(c) not in without)
        rows = {self.row(n) for n in up} | {self.row(p) for n in up for p in self.needed(n, known)}
        if rows & without:
            raise AssertionError("a row that was left out is still read")  # cut() leaves out only unread rows
        settled = {p: known[p] for n in up for p in self.parents(n) if p in known and p not in used}
        return Question(asked, frozenset(up), used, frozenset(rows), without, settled)

    def cut(self, q: Question, most: int) -> Question:
        """``q`` with at most ``most`` rows: the rows farthest from the asked one go first, each only when no remaining
        row reads it. Raises :class:`CannotCut` when that isn't enough."""
        if len(q.rows) <= most:
            return q
        # who reads a row: every value that the asked one or a used one depends on, at any distance and also outside q. A
        # known value that q doesn't need can still read a row of q, and a value that stays can depend on that one. So this
        # follows every arc, also those that ``needed`` drops: a settled value must stay known, and right.
        reads: dict[Row, set[Row]] = {r: set() for r in q.rows}
        read_by: dict[Row, set[Row]] = {r: set() for r in q.rows}
        seen, above = set(), [q.asked, *q.used]
        while above:
            n = above.pop()
            if n in seen:
                continue
            seen.add(n)
            a = self.row(n)
            for p in self.parents(n):
                above.append(p)
                b = self.row(p)
                if a != b and b in q.rows:
                    reads.setdefault(a, set()).add(b)
                    read_by[b].add(a)
        asked = self.row(q.asked)
        far, todo = {asked: 0}, deque([asked])
        while todo:
            r = todo.popleft()
            for s in sorted(reads[r] | (read_by[r] & q.rows)):
                if s not in far:
                    far[s] = far[r] + 1
                    todo.append(s)
        waiting = {r: len(readers) for r, readers in read_by.items()}
        free = [(-far[r], r) for r, n in waiting.items() if n == 0 and r != asked]
        heapq.heapify(free)
        out: set[Row] = set()
        while len(q.rows) - len(out) > most:
            if not free:
                raise CannotCut(len(q.rows) - len(out), most)
            r = heapq.heappop(free)[1]
            out.add(r)
            for s in reads[r]:
                waiting[s] -= 1
                if waiting[s] == 0 and s != asked:
                    heapq.heappush(free, (-far[s], s))
        small = self._search(q.asked, q.known, frozenset(out))
        # rows that mattered only through one that is gone go too, and count as left out
        return Question(q.asked, small.computed, small.used, small.rows, q.rows - small.rows, small.settled)

    def fewest(self, q: Question) -> int:
        """How many rows no limit may leave out."""
        try:
            return len(self.cut(q, 1).rows)
        except CannotCut as e:
            return e.fewest

    def largest_link(self, q: Question) -> str | None:
        """The link that makes the question large, in words: the slot that reads the most rows at once."""
        best, there = None, set(self._closed(q))
        for n in sorted(q.computed):
            for path, attr, linked in self.reads(n):
                reached = [p for p in linked if self.row(p) in there]
                if best is None or len(reached) > best[0]:
                    best = (len(reached), n, path, attr)
        if best is None or best[0] < 2:
            return None
        count, (child, i), path, attr = best
        via = " and ".join(dict.fromkeys(s.fk for s in path))
        return (
            f"{child} of {self.called(self.type_of[child], i)} depends on {attr} in {count} linked rows (through {via})"
        )

    # --- what UnBBayes gets ------------------------------------------------------------------------------------------

    def _closed(self, q: Question) -> list[Row]:
        """The rows of ``q``, those on the way between them, and every row that one of these points to. A type with none
        gets its first row: UnBBayes can't load a relation to a type with no rows. When a value that the answer needs reads
        such a row, that one is known, and in ``q.settled``: all else that those read is in ``q``."""
        rows, known = set(q.rows), q.known
        for n in q.computed:
            for path, attr, reached in self.reads(n):
                ends = {self.row(p) for p in self._needed_of(n, path, attr, reached, known)}
                stages = self._walk(self.row(n), path)
                # back from the ends: the rows that lead there
                for step, stage in zip(path[:0:-1], stages[-2::-1], strict=True):
                    ends = {r for r in stage if not ends.isdisjoint(self._step(r, step))}
                    rows.update(ends)
        present = {t for t, _ in rows}
        rows.update((t, 0) for t in self.schema.types if t not in present and self.skel.n[t])
        todo = list(rows)
        while todo:
            etype, i = todo.pop()
            for f in self.schema.fks:
                if f.src == etype:
                    r = (f.dst, int(self.skel.fk[f.name][i]))
                    if r not in rows:
                        rows.add(r)
                        todo.append(r)
        return sorted(rows)

    def world(self, q: Question) -> dict:
        """The findings file of ``query`` (docs/export-mtheory.md) for this question: ``None`` stands for a value that
        isn't known, or can't matter."""
        by_type: dict[str, list[int]] = {t: [] for t in self.schema.types}
        for etype, i in self._closed(q):
            by_type[etype].append(i)
        name, known = self.name, q.known
        return {
            "entities": {t: [name(t, i) for i in rows] for t, rows in by_type.items()},
            "relations": {
                f.name: [[name(f.src, i), name(f.dst, int(self.skel.fk[f.name][i]))] for i in by_type[f.src]]
                for f in self.schema.fks
            },
            "subclasses": {
                s: [bool(self.skel.sub[s][i]) for i in by_type[t]]
                for t, subs in self.schema.subs.items()
                for s in subs
                if s in self.skel.sub
            },
            "states": {
                "order": [a.name for a in self.schema.attrs],
                "values": {a.name: [known.get((a.name, i)) for i in by_type[a.etype]] for a in self.schema.attrs},
            },
            "queries": [],
        }

    def call(self, q: Question, name: Callable[[str, int], str] | None = None) -> dict:
        """The same as a call of ``QueryWorld``, for ``compare``: every link, membership and value is a finding.
        ``name`` gives a row its name."""
        name = name or self.name
        rows = self._closed(q)
        findings = []
        for etype, i in rows:
            me = [name(etype, i)]
            for f in self.schema.fks:
                if f.src == etype:
                    to = name(f.dst, int(self.skel.fk[f.name][i]))
                    findings.append({"node": identifier(f.name), "arguments": me, "state": to})
            for s in self.schema.subs.get(etype, ()):
                if s in self.skel.sub:
                    findings.append(
                        {"node": identifier(s), "arguments": me, "state": "true" if self.skel.sub[s][i] else "false"}
                    )
        there = set(rows)
        for (attr, i), v in sorted(q.known.items()):
            if (self.type_of[attr], i) not in there:
                continue
            node = identifier(attr)
            findings.append({"node": node, "arguments": [name(self.type_of[attr], i)], "state": f"{node}_s{v}"})
        attr, i = q.asked
        return {
            "entities": {identifier(t): [name(e, i) for e, i in rows if e == t] for t in self.schema.types},
            "findings": findings,
            "queries": [{"node": identifier(attr), "arguments": [name(self.type_of[attr], i)]}],
        }


def known_values(
    schema: Schema, values: Mapping[str, np.ndarray], observe: Iterable[str] | None = None
) -> dict[Node, int]:
    """Every value of the tables, or of the attributes in ``observe`` only."""
    names = [a.name for a in schema.attrs] if observe is None else list(observe)
    return {(a, i): int(v) for a in names for i, v in enumerate(values[a])}
