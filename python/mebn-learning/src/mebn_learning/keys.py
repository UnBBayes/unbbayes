"""Keys of a user's tables: how a key is read and compared, and which keys and links to propose when none are stated (#3010).

A proposal starts from the names of the columns and is kept only if the values fit: a proposed key tells all rows apart, and a
proposed link finds at least half of its rows. A link can also come from the values alone, when all of them are keys of one table. It is a guess for the user to confirm, so ``owndata.py`` never learns
from one that nobody has confirmed.
"""

from __future__ import annotations

import math
import re
from collections import Counter
from collections.abc import Callable
from itertools import combinations

import numpy as np

from .relational import ForeignKey, RawTable

Key = tuple[str, ...]

_WHOLE = re.compile(r"^([+-]?\d+)\.0+$")
_NUMBER = re.compile(r"^([+-]?)([0-9]+)(?:\.([0-9]+))?$")
_WORD = re.compile(r"[A-Z]+(?![a-z])|[A-Z]?[a-z]+|[^\W\d_]+|\d+")
_ENDINGS = {"id", "key", "code", "no", "nr", "num", "number"}  # airport_code names an Airport
_LARGEST = 5  # a proposed key has at most this many columns,
_TRIED = 8  # out of at most this many
_FIRST = 5000  # a key that repeats in the first rows needn't be tried on all
_CLOSE = 0.05  # columns are close to a key when at most this share of the rows is in the way
_COUNTED = 5  # and in a long table, only the best few in the first rows are counted on all of them


# --- reading a key


def blank(v) -> bool:
    return v is None or (isinstance(v, float) and math.isnan(v)) or (isinstance(v, str) and not v.strip())


def key_part(v) -> str:
    """A key cell as text: spaces around it removed, a whole number without its ``.0``. Never through a float's text, so
    that long numbers stay different."""
    if isinstance(v, bool | int):
        return str(int(v))
    if isinstance(v, float):
        return str(int(v)) if v.is_integer() else repr(v)
    s = str(v).strip()
    m = _WHOLE.match(s)
    return m.group(1) if m else s


def as_number(key: str) -> str | None:
    """One text for every way to write a number (``007``, ``7``, ``+7``), or None when it isn't one. Exact at any length."""
    m = _NUMBER.match(key)
    if not m:
        return None
    whole, part = m[2].lstrip("0") or "0", (m[3] or "").rstrip("0")
    text = f"{whole}.{part}" if part else whole
    return f"-{text}" if m[1] == "-" and text != "0" else text


def as_numbers(key: Key) -> Key:
    """The key with every part that is a number written in one way."""
    return tuple(as_number(p) or p for p in key)


def row_keys(t: RawTable, columns: list[str] | tuple[str, ...], rows: int | None = None) -> list[Key | None]:
    """The key of each row (of the first ``rows``); None when any of its cells is blank."""
    cols = [t.data[c][:rows] for c in columns]
    return [None if any(map(blank, cells)) else tuple(map(key_part, cells)) for cells in zip(*cols, strict=True)]


# --- names


def _singular(word: str) -> str:
    if word.endswith("ies") and len(word) > 4:
        return word[:-3] + "y"
    if word.endswith(("sses", "xes", "ches", "shes")):
        return word[:-2]
    return word[:-1] if word.endswith("s") and not word.endswith("ss") and len(word) > 2 else word


def _words(name: str) -> list[str]:
    """``homeTeam_ID`` -> ``home``, ``team``, ``id``."""
    return [w.lower() for w in _WORD.findall(name)]


def _joined(words: list[str]) -> str:
    return "".join([*words[:-1], _singular(words[-1])]) if words else ""


def _names(column: str, table: str) -> int:
    """How much of ``column``'s name says ``table`` (``home_team_id`` says Teams), in letters; 0 when it doesn't."""
    words, wanted = _words(column), _joined(_words(table))
    for end in [words, words[:-1]] if words and words[-1] in _ENDINGS else [words]:
        for i in range(len(end)):
            if wanted and _joined(end[i:]) == wanted:
                return len(wanted)
    return 0


def _generic(column: str) -> bool:
    """``id`` and the like, which say nothing about the table they belong to."""
    return all(w in _ENDINGS for w in _words(column))


def _same(a: str, b: str) -> bool:
    return not _generic(a) and _joined(_words(a)) == _joined(_words(b))


# --- proposing


class _Numbered:
    """The columns of a table with their values numbered, each converted once however many keys are tried."""

    def __init__(self, t: RawTable):
        self.t, self.done = t, {}

    def column(self, c: str) -> tuple[np.ndarray, int] | None:
        """The number of each cell's value, and how many different values there are; None when a cell is blank."""
        if c not in self.done:
            cells, of = self.t.data[c], {}
            blanks = any(map(blank, cells))
            numbers = None if blanks else np.array([of.setdefault(key_part(v), len(of)) for v in cells], dtype=np.int64)
            self.done[c] = None if blanks else (numbers, len(of))
        return self.done[c]

    def tells_apart(self, columns: tuple[str, ...]) -> bool:
        """Whether ``columns`` together are never blank and differ in every row."""
        n = self.t.n
        if n > _FIRST:
            keys = row_keys(self.t, columns, _FIRST)
            if None in keys or len(set(keys)) < len(keys):
                return False
        parts = [self.column(c) for c in columns]
        if None in parts or math.prod(k for _, k in parts) < n:
            return False
        key, size = parts[0]
        for numbers, k in parts[1:]:
            if size * k >= 2**62:
                key = np.unique(key, return_inverse=True)[1]
                size = n
            key, size = key * k + numbers, size * k
        return len(np.unique(key)) == n


def _candidates(t: RawTable, tables: dict[str, RawTable]) -> tuple[list[str], list[str]]:
    """The columns that could name a row of ``t`` alone, the likeliest first, and those that could do it together."""
    others = [o for o in tables.values() if o.name != t.name]
    own = sorted((c for c in t.columns if _generic(c) or _names(c, t.name)), key=lambda c: not _generic(c))
    shared = [c for c in t.columns if any(_same(c, x) for o in others for x in o.columns)]
    first = [c for c in t.columns[:1] if not any(isinstance(v, float) or "." in str(v) for v in t.data[c][:_FIRST])]
    parts = [c for c in t.columns if c in shared or any(_names(c, o.name) for o in others)][:_TRIED]
    return list(dict.fromkeys([*own, *shared, *first])), parts


def propose_key(t: RawTable, tables: dict[str, RawTable]) -> list[str] | None:
    """The columns that seem to name a row of ``t``: its own id; a column that another table has too; its first column; or
    the fewest columns together, out of those that name or share something with another table. None if none tells the rows apart.
    """
    if not t.n:
        return None
    alone, parts = _candidates(t, tables)
    numbered = _Numbered(t)
    for c in alone:
        if numbered.tells_apart((c,)):
            return [c]
    for size in range(2, min(_LARGEST, len(parts)) + 1):
        for some in combinations(parts, size):
            if numbered.tells_apart(some):
                return list(some)
    return None


def in_the_way(keys: list[Key | None]) -> tuple[int, int]:
    """How many rows share their key with another row, and in how many it is empty."""
    counts = Counter(k for k in keys if k is not None)
    return sum(k for k in counts.values() if k > 1), len(keys) - counts.total()


def closest_key(t: RawTable, tables: dict[str, RawTable]) -> dict | None:
    """For a table that :func:`propose_key` finds no key for, the columns that come closest: the fewest that leave at most 5% of the
    rows without a key of their own, with those rows counted and one key that repeats. None when nothing comes that close."""
    alone, parts = _candidates(t, tables)
    several = [list(combinations(parts, size)) for size in range(2, min(_LARGEST, len(parts)) + 1)]
    for some in [[(c,) for c in alone], *several]:
        best = None
        if t.n > _FIRST:  # a hint need not be the best one
            first = [(sum(in_the_way(row_keys(t, c, _FIRST))), i, c) for i, c in enumerate(some)]
            some = [c for k, _, c in sorted(first)[:_COUNTED] if k <= _CLOSE * _FIRST]
        for columns in some:
            keys = row_keys(t, columns)
            repeats, empty = in_the_way(keys)
            if repeats + empty <= (_CLOSE * t.n if best is None else best["repeats"] + best["empty"] - 1):
                twice = next((k for k, n in Counter(keys).items() if n > 1 and k is not None), None)
                example = list(twice) if twice else None
                best = {"key": list(columns), "repeats": repeats, "empty": empty, "example": example}
        if best:
            return best
    return None


def propose_links(t: RawTable, tables: dict[str, RawTable], key: dict[str, list[str]]) -> list[ForeignKey]:
    """The links that ``t`` seems to have to tables with a ``key``: a column that says the other table's name, or a column
    with the name of each part of its key. The better match wins when a column could go to two tables. Then the columns whose
    name says nothing, but whose values do (:func:`_by_value`)."""
    order = list(tables)
    named_rows: dict[str, set[Key]] = {}  # table -> its keys

    def rows_of(to: str) -> set[Key]:
        if to not in named_rows:
            named_rows[to] = {k for k in row_keys(tables[to], key[to]) if k is not None}
        return named_rows[to]

    found: dict[tuple[str, ...], tuple[tuple, ForeignKey]] = {}
    for to, there in key.items():
        if to == t.name:
            continue
        if len(there) == 1:
            could = [((c,), _names(c, to) or len(there[0]) * _same(c, there[0])) for c in t.columns]
        else:
            named = [next((c for c in t.columns if _same(c, part)), None) for part in there]
            could = [(tuple(named), sum(map(len, there)))] if None not in named else []
        for columns, score in could:
            if not score or (list(columns) == key.get(t.name) and order.index(t.name) < order.index(to)):
                continue  # two tables with the same key: the later one points at the earlier
            targets = rows_of(to)
            mine = [k for k in row_keys(t, columns) if k is not None]
            fits = sum(k in targets for k in mine) / len(mine) if mine else 0.0
            if fits >= 0.5 and (columns not in found or (score, fits) > found[columns][0]):
                found[columns] = (score, fits), ForeignKey(t.name, columns, to, tuple(there))
    links = [fk for _, fk in found.values()]
    taken = {c for fk in links for c in fk.columns} | set(key.get(t.name, ()))
    return links + [fk for c in t.columns if c not in taken and (fk := _by_value(t, c, key, rows_of))]


def _by_value(
    t: RawTable, column: str, key: dict[str, list[str]], rows_of: Callable[[str], set[Key]]
) -> ForeignKey | None:
    """A link for a column like ``Location`` that holds ``r21``, a Region: every value is a key of one other table, and of no
    second one. Numbers don't count: a column of small numbers fits any table numbered from 1."""
    fits = {to: there for to, there in key.items() if to != t.name and len(there) == 1}
    for rows in (50, None):  # most columns fail in the first rows
        mine = {k for k in row_keys(t, [column], rows) if k is not None}
        fits = {to: there for to, there in fits.items() if mine <= rows_of(to)}
        if not fits or any(as_number(k[0]) for k in mine):
            return None
    [to, *others] = fits
    return ForeignKey(t.name, (column,), to, tuple(fits[to])) if not others and len(mine) > 1 else None
