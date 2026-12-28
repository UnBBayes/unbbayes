"""How long learning will take, and how much memory, before it starts, with 2 and with 3 parents (#3030).

The learner scores every parent set of every column, so the work is known beforehand: the sets are counted from the columns
and the links alone. The time is that count times the time of one set, which is measured on this computer: for each
column a few sets of each size are drawn at random, and counted by the learner's own code (``counting.Scorer``), which counts many
sets at once: a drawn set's time is its share of what was counted with it. The memory comes from the count, the candidate links and the rows.

The estimate is a lower bound to be rounded down (``time_text``), not a promise. It leaves out writing the results, the noisy-or
candidate, and whatever else the caller does. Nothing here changes what is learned. See docs/estimate.md.
"""

from __future__ import annotations

import os
import random
import sys
import time
from collections.abc import Iterable, Mapping
from dataclasses import dataclass

import numpy as np

from .core import (
    PRIOR_BDEU1,
    FamilyScores,
    Feature,
    Gate,
    Grounder,
    Path,
    Schema,
    Skeleton,
    Slot,
    every_set,
    family_scorer,
    feature_states,
    posterior,
    variants,
)
from .counting import Scorer, blocks_of
from .learn import candidate_gates, candidates, check_aggregators

COMPARED = (2, 3)  # the most parents that a user chooses between
MINUTES = 10.0  # past this many minutes, or this share of the computer's memory, ask first: the Research lead's
MEMORY_SHARE = 0.5  # choice on #3030, not measured
TIME, MEMORY = "time", "memory"
EXIT_ASK = 5  # the exit code when learning would pass a limit, and nobody has said to go ahead

# Bytes a scored set adds to the process at its peak, which is when the posterior is computed: measured on one Mac with
# 36,051 to 562,626 sets over 60 to 150 links (docs/estimate.md)
SET_BYTES, SET_BYTES_A_LINK = 240, 1
# Bytes a row of the column while its sets are scored, beside the arrays that are kept: also measured
ROW_BYTES = 64
# What learning has freed but the process still has. Each column needs arrays of other sizes than the one before, so little of
# it is used again. Measured on one Mac: bytes for every set of the columns before, and a share of what the rows need
FREED_SET_BYTES, FREED_ROWS_SHARE = 80, 0.15

# Several columns at once (docs/estimate.md): at most so many when the user names no number, and only for work that is longer than
# starting the processes. Each one has Python and numpy, and its own copy of the tables. Measured on one Mac
MOST_JOBS, WORTH_SECONDS, START_SECONDS = 4, 2.0, 0.3
PROCESS_BYTES, COPIES = 60_000_000, 2.0
# The part of the work that several processes don't make faster: they share the computer's memory, and some wait at the end
NOT_SHARED = 0.1

_SAMPLE, _BUDGET = 40, 0.01  # at most 40 sets of a size for a column, for 0.01 seconds
_LISTED = 5000  # sets that are listed to time that


@dataclass(frozen=True)
class Search:
    """The parent sets that the learner will score for one column."""

    column: str
    rows: int
    slots: list[Slot]  # the candidate links
    features: list[list[Feature]]  # for each slot, its aggregators
    gates: list[Gate | None]

    def of_size(self, k: int) -> int:
        """How many sets have exactly ``k`` parents, over all gates. The set without parents has no gate."""
        return _ways(self.features, k)[0][k] * (1 + len(self.gates) if k else 1)

    def up_to(self, k: int) -> int:
        """How many sets have at most ``k`` parents: what the learner scores. None for a column with no candidate link."""
        return sum(self.of_size(j) for j in range(k + 1)) if self.slots else 0


def _ways(features: list[list[Feature]], k: int) -> list[list[int]]:
    """``ways[i][j]``: in how many ways ``j`` parents can be taken from the slots ``i`` and later, one aggregator each."""
    ways = [[1] + [0] * k]
    for f in reversed(features):
        after = ways[0]
        ways.insert(0, [1] + [after[j] + len(f) * after[j - 1] for j in range(1, k + 1)])
    return ways


def searches(
    schema: Schema,
    order: list[str],
    skel: Skeleton,
    max_len: int = 2,
    search_gates: bool = True,
    aggregators: Iterable[str] | None = None,
    mode_slots: frozenset[Slot] | None = None,
) -> list[Search]:
    """What :func:`learn.learn_theory` will search with these settings, column by column in ``order``."""
    allowed = None if aggregators is None else frozenset(check_aggregators(aggregators))
    found = []
    for child in order:
        etype = schema.attr(child).etype
        slots = candidates(schema, order, child, max_len, allowed)
        features = [variants(schema, s, allowed, mode_slots) for s in slots]
        found.append(Search(child, skel.n[etype], slots, features, candidate_gates(schema, etype, search_gates)))
    return found


def draw(s: Search, k: int, rng: random.Random) -> tuple[int, tuple[int, ...], tuple[Feature, ...]]:
    """One parent set of ``k`` parents, every one equally likely, as its gate's number, its slots' numbers and their features."""
    ways = _ways(s.features, k)
    combo, choice, left = [], [], k
    for i, f in enumerate(s.features):
        if left and rng.randrange(ways[i][left]) < len(f) * ways[i + 1][left - 1]:
            combo.append(i)
            choice.append(rng.choice(f))
            left -= 1
    return (rng.randrange(1 + len(s.gates)) if k else 0), tuple(combo), tuple(choice)


def _reached(schema: Schema, skel: Skeleton, start: str, path: Path) -> int:
    """At most how many pairs of a row of ``start`` and a row that ``path`` leads to there are."""
    ways, t = np.ones(skel.n[start]), start
    for step in path:
        f = schema.fk(step.fk)
        to = skel.fk[f.name]
        t = f.dst if step.fwd else f.src
        ways = np.bincount(to, weights=ways, minlength=skel.n[t]) if step.fwd else ways[to]
    return int(min(ways.sum(), skel.n[start] * skel.n[t]))


def memory(schema: Schema, skel: Skeleton, found: list[Search], limit: int) -> list[int]:
    """The bytes that learning adds to the process while it learns each column of ``found``, with at most ``limit`` parents.

    What the scored sets need, and what grows with the rows: the features' columns, the arrays of the sets being
    counted, the counts of one feature, and which rows each path of links leads to, which the learner keeps
    until the last column. To both comes what was freed and the process still has.
    """
    kept: dict[tuple[str, Path], int] = {}
    needs, before = [], 0  # the sets of the columns before
    for s in found:
        etype = schema.attr(s.column).etype
        counts = 0
        for slot in s.slots:
            a, p = schema.attr(slot.attr), slot.path
            counts = max(counts, 4 * a.r * (skel.n[a.etype] + s.rows))
            if (etype, p) not in kept and not (len(p) == 2 and p[0].fwd and not p[1].fwd):  # Grounder.counts: no pairs
                kept[etype, p] = 8 * _reached(schema, skel, etype, p) + 4 * s.rows
        by_set = s.up_to(limit) * (SET_BYTES + SET_BYTES_A_LINK * len(s.slots))
        # the columns, twice while they are put together, and a 1 or 0 for each state but the last (``counting.Part``). Each block is
        # counted as the largest one: the memory of one is used again for another, which then keeps the larger size
        states = [feature_states(schema, f) for fs in s.features for f in fs]
        blocks = [(card - 1) * len(of) for card, of in blocks_of(states)]
        by_row = s.rows * (2 * len(states) + 4 * len(blocks) * max(blocks) + ROW_BYTES) if s.slots else 0
        rows = (1 + FREED_ROWS_SHARE) * (by_row + counts + sum(kept.values()))
        needs.append(round(by_set + FREED_SET_BYTES * before + rows))
        before += s.up_to(limit)
    return needs


def _share(scorer: Scorer, chosen: list[int], first: np.ndarray, slot: int, mask: np.ndarray | None) -> float:
    """Seconds that scoring one set of two or more parents takes: its share of what the learner counts together with it.

    ``chosen`` has the numbers of its candidates, and ``first`` that of each slot's first one. All sets with the same gate and
    the same parents before the last two, whose slots are ``slot`` and later, share a table. The table is counted one pair of blocks of
    candidates at a time, and only the pair that this set is in is counted here.
    """
    after = np.diff(first[slot:])
    in_table = int(after.sum() ** 2 - (after**2).sum()) // 2  # the pairs of candidates of different slots
    blocks = [b for b in scorer.blocks if b.numbers[-1] >= first[slot]]
    a, b = (scorer.where[x][0] for x in chosen[-2:])
    clock = time.perf_counter
    t = clock()
    table = scorer.table(chosen[:-2], int(first[slot]), mask)
    made = clock() - t
    t = clock()
    table.part(a), table.part(b)
    parts = (clock() - t) / (1 if a is b else 2) * len(blocks)
    t = clock()
    together = len(scorer.pair(table, a, b)[0])
    return (made + parts) / in_table + (clock() - t) / together


def _price(s: Search, sizes: Iterable[int], schema, g: Grounder, values, prior, rng) -> tuple[float, dict[int, float]]:
    """Seconds to prepare the columns that ``s`` reads, and seconds to score a set of one parent and of each of ``sizes``."""
    etype = schema.attr(s.column).etype
    first = np.cumsum([0] + [len(f) for f in s.features])
    drawn = {}
    for k in sorted({min(k, len(s.slots)) for k in sizes} - {0, 1}):  # a column with one link has no set of two parents
        drawn[k] = [draw(s, k, rng) for _ in range(min(_SAMPLE, s.of_size(k)))]
    ready: dict[Feature, np.ndarray] = {}  # a feature names its slot
    prepare = []
    for f in [s.features[0][0], *(f for sets in drawn.values() for _, _, choice in sets for f in choice)]:
        if f not in ready:
            t = time.perf_counter()
            column, states = g.column(etype, f, values)
            # As small as the scorer keeps it: with 8 bytes a row, the estimate would need more memory than learning
            ready[f] = column.astype(np.min_scalar_type(states))
            prepare.append(time.perf_counter() - t)
    # The median: the first column of a path also works out the path, which happens once
    seconds = float(np.median(prepare)) * int(first[-1])
    # Zeros stand for the columns that aren't ready: the time depends on the values of the parents before the last two only, and those are
    zeros = np.zeros(s.rows, dtype=np.uint8)
    t = time.perf_counter()
    scorer = family_scorer(
        schema,
        values,
        s.column,
        # handed over one at a time, so that no column is held twice
        [[(ready.pop(f, zeros), feature_states(schema, f)) for f in fs] for fs in s.features],
        prior=prior,
    )
    seconds += time.perf_counter() - t
    masks = {0: None}
    a_set = {}
    scorer.ones()  # the first call is slower
    t = time.perf_counter()
    scorer.ones()
    a_set[1] = (time.perf_counter() - t) / int(first[-1])
    for k, sets in drawn.items():
        spent, shares = time.perf_counter(), []
        for gi, combo, choice in sets:
            if gi not in masks:
                masks[gi] = g.gate_mask(s.gates[gi - 1], etype)
            chosen = [int(first[i]) + s.features[i].index(f) for i, f in zip(combo, choice)]
            slot = combo[-3] + 1 if k > 2 else 0
            if not shares:
                _share(scorer, chosen, first, slot, masks[gi])  # the first call is slower
            shares.append(_share(scorer, chosen, first, slot, masks[gi]))
            if time.perf_counter() - spent > _BUDGET:
                break
        a_set[k] = sum(shares) / len(shares)
    return seconds, a_set


def _listing(found: list[Search], most: int) -> float:
    """Seconds a set to list the sets and to work out their probabilities, which takes the same for every column."""
    s = max(found, key=lambda s: len(s.slots), default=None)
    if s is None or not s.slots or not most:
        return 0.0
    links = 1
    while links < len(s.slots) and _ways(s.features[: links + 1], most)[0][most] < _LISTED:
        links += 1
    times = []
    for _ in range(3):
        t = time.perf_counter()
        feats = s.features[:links]
        sets, member, gate_id = every_set(feats, 1, most)
        n_var = np.array([len(f) for f in feats])
        fs = FamilyScores(s.column, s.slots[:links], sets, [], np.zeros(len(sets)), member, n_var, gate_id, [None])
        posterior(fs, np.zeros(links))
        times.append((time.perf_counter() - t) / len(sets))
    return min(times)


def estimate(
    schema: Schema,
    order: list[str],
    skel: Skeleton,
    values: dict[str, np.ndarray],
    max_parents: int = 2,
    max_len: int = 2,
    search_gates: bool = True,
    aggregators: Iterable[str] | None = None,
    prior: str = PRIOR_BDEU1,
    learnings: float | Mapping[str, float] = 1,
    seed: int = 0,
    most_bytes: float | None = None,
    mode_slots: frozenset[Slot] | None = None,
) -> dict:
    """The sets, the seconds and the bytes of learning with at most 2 parents, 3 parents and ``max_parents``.

    ``learnings`` is how many times the caller will learn all this (a command that tests a model learns it many times);
    a learning from part of the rows counts as that part, which can only make the estimate lower. It can be a number for each
    column. Bytes are of one learning.
    Returns a JSON-ready dict: ``max_parents``, ``learnings``, ``parents`` (for each limit, the totals of one learning's sets,
    and the seconds and bytes) and ``columns`` (the same for each column, for one learning).

    Timing holds some of the arrays that learning would. So when learning with ``max_parents`` needs more than ``most_bytes``,
    nothing is timed, and every ``seconds`` is None: the caller can ask before the memory is used.
    """
    limits = sorted({*COMPARED, max_parents})
    g, rng = Grounder(schema, skel), random.Random(seed)
    columns = []
    found = searches(schema, order, skel, max_len, search_gates, aggregators, mode_slots)
    needs = {limit: memory(schema, skel, found, limit) for limit in limits}
    timed = most_bytes is None or max(needs[max_parents], default=0) <= most_bytes
    listing = _listing(found, max_parents) if timed else 0.0
    for i, s in enumerate(found):
        row: dict = {"column": s.column, "rows": s.rows, "links": len(s.slots), "parents": {}}
        columns.append(row)
        for limit in limits:
            row["parents"][str(limit)] = {"sets": s.up_to(limit), "seconds": None, "bytes": needs[limit][i]}
        if not timed:
            continue
        prepare, a_set = _price(s, limits, schema, g, values, prior, rng) if s.slots else (0.0, {})
        for limit in limits:
            seconds = prepare if limit else 0.0
            for k in range(min(limit, len(s.slots)) + 1 if s.slots else 0):
                seconds += s.of_size(k) * (a_set[max(k, 1)] + listing)
            row["parents"][str(limit)]["seconds"] = seconds
    times = [learnings[c] if isinstance(learnings, Mapping) else learnings for c in order]
    total = {}
    for limit in map(str, limits):
        each = [c["parents"][limit] for c in columns]
        total[limit] = {
            "sets": sum(c["sets"] for c in each),
            "seconds": sum(n * c["seconds"] for n, c in zip(times, each)) if timed else None,
            "bytes": max((c["bytes"] for c in each), default=0),  # one column at a time
        }
    return {
        "max_parents": max_parents,
        "learnings": dict(learnings) if isinstance(learnings, Mapping) else learnings,
        "parents": total,
        "columns": columns,
    }


def of_each_process(skel: Skeleton, values: dict[str, np.ndarray]) -> int:
    """The bytes that a process needs beside those of learning its column."""
    return PROCESS_BYTES + round(
        COPIES * sum(x.nbytes for x in (*values.values(), *skel.fk.values(), *skel.sub.values()))
    )


def share_out(est: dict, each: int, pieces: int, asked: int | None = None, room: float | None = None) -> int:
    """How many jobs learning gets, for each number of parents: ``est`` then has them, with their seconds and bytes together.

    ``each`` is what a process needs beside the bytes in ``est``, and ``pieces`` how many can be worked on at once. ``asked`` is the
    user's number, else it follows from the cores and from whether it is worth it. In any case no more start than fit in ``room`` bytes.
    Returns the number for ``max_parents``.
    """
    for e in est["parents"].values():
        jobs = asked or min(MOST_JOBS, os.cpu_count() or 1)
        if e["seconds"] is None or (asked is None and e["seconds"] < WORTH_SECONDS):
            jobs = 1
        jobs = max(1, min(jobs, pieces))
        while jobs > 1 and room is not None and jobs * (each + e["bytes"]) > room:
            jobs -= 1
        e["jobs"] = jobs
        if jobs > 1:
            e["bytes"] = jobs * (each + e["bytes"])
            e["seconds"] = START_SECONDS + e["seconds"] * (NOT_SHARED + (1 - NOT_SHARED) / jobs)
    return est["parents"][str(est["max_parents"])]["jobs"]


class Left:
    """The seconds left, corrected by how long the finished columns took."""

    def __init__(self, est: dict):
        limit = str(est["max_parents"])
        self._waiting = {c["column"]: c["parents"][limit]["seconds"] for c in est["columns"]}
        self._done, self._start = 0.0, time.perf_counter()

    def finished(self, column: str) -> float:
        self._done += self._waiting.pop(column)
        left = sum(self._waiting.values())
        return left * (time.perf_counter() - self._start) / self._done if self._done else left


# --- limits ----------------------------------------------------------------------------------------------------------


def computer_memory() -> int | None:
    """The computer's memory in bytes; None when the system doesn't say."""
    if sys.platform == "win32":
        import ctypes

        class Status(ctypes.Structure):
            _fields_ = [("length", ctypes.c_ulong), ("load", ctypes.c_ulong)] + [
                (name, ctypes.c_ulonglong) for name in ("total", "free", "pt", "pf", "vt", "vf", "ve")
            ]

        status = Status(length=ctypes.sizeof(Status))
        return int(status.total) if ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(status)) else None
    try:
        return os.sysconf("SC_PAGE_SIZE") * os.sysconf("SC_PHYS_PAGES")
    except (AttributeError, OSError, ValueError):
        return None


def over(
    est: dict, memory: int | None, minutes: float = MINUTES, share: float = MEMORY_SHARE, limit: int | None = None
) -> list[str]:
    """Which limits learning with ``limit`` parents (the chosen number) would pass: ``time``, ``memory``, both or none."""
    e = est["parents"][str(est["max_parents"] if limit is None else limit)]
    long = e["seconds"] is not None and e["seconds"] > 60 * minutes
    return [TIME] * long + [MEMORY] * (memory is not None and e["bytes"] > share * memory)


def described(est: dict, memory: int | None, minutes: float, share: float) -> dict:
    """What the step ``estimate`` tells other programs: the numbers, and the limits that each number of parents would pass."""
    each = {k: over(est, memory, minutes, share, int(k)) for k in est["parents"]}
    return {
        **{k: est[k] for k in ("max_parents", "learnings", "parents")},
        "over": each[str(est["max_parents"])],
        "over_with": each,
        "computer_memory": memory,
    }


class NotAgreedError(Exception):
    """Learning would pass a limit, and the answer wasn't yes. :func:`asked` has shown the message."""


def asked(
    est: dict, memory: int | None, over: list[str], minutes: float, share: float, at_terminal: bool = True
) -> bool:
    """Say which limit learning will pass and ask, when there is somebody at a terminal to answer; otherwise say how to go on."""
    e = est["parents"][str(est["max_parents"])]
    said = []
    if TIME in over:
        said.append(f"takes {time_text(e['seconds'])}; the limit is {minutes:g} minutes")
    if MEMORY in over:
        said.append(f"needs {memory_text(e['bytes'])} of memory; the limit is {memory_text(share * memory)}")
    unknown = " How long it takes wasn't measured, because that needs memory too." if e["seconds"] is None else ""
    print(f"Learning with {est['max_parents']} parents {', and '.join(said)}.{unknown}", file=sys.stderr)
    if at_terminal and sys.stdin.isatty() and sys.stderr.isatty():
        print("Go ahead? [y/N] ", end="", file=sys.stderr, flush=True)
        if sys.stdin.readline().strip().lower() in ("y", "yes"):
            return True
        print("Nothing was learned.", file=sys.stderr)
    else:
        print("Nothing was learned. To learn anyway, add --go-ahead.", file=sys.stderr)
    return False


def time_text(seconds: float) -> str:
    """Rounded down, never exact: *less than a minute*, *at least 4 minutes*, *at least 1 hour 20 minutes*."""
    minutes = int(seconds // 60)
    if minutes < 1:
        return "less than a minute"
    if minutes > 10:
        minutes -= minutes % 5  # 1 hour 23 minutes would sound measured
    hours, minutes = divmod(minutes, 60)
    said = [f"{n} {word}{'' if n == 1 else 's'}" for n, word in ((hours, "hour"), (minutes, "minute")) if n]
    return "at least " + " ".join(said)


def memory_text(size: float) -> str:
    return f"about {size / 1e9:.0f} GB" if size >= 9.5e8 else f"about {max(1, round(size / 1e6)):,} MB"


def words(e: dict) -> str:
    """One entry of ``parents`` in words."""
    how_long = "time not measured" if e["seconds"] is None else time_text(e["seconds"])
    at_once = f", {e['jobs']} at a time" if e.get("jobs", 1) > 1 else ""
    return f"{e['sets']:,} sets of parents to check{at_once}, {how_long}, {memory_text(e['bytes'])} of memory"
