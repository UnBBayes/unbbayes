"""The scores of many parent sets of one column at once (#3031, change 2).

Sets that differ only in their last two parents are counted together. Their other parents and the column itself put each row in a
cell of a table. For each cell, one matrix product counts how many of its rows have each state of one candidate together with each
state of another, for all pairs of candidates. So a set costs a few multiplications a row in a fast library routine, instead of a pass over the
rows with several operations and an array each.

**The score of a set doesn't depend on the order of counting.** Sets that tie exactly, such as sets whose columns hold the same
values under other names, have the same counts in another order, and floating-point sums of the same numbers in another order can differ in
the last bit. So every term is split into two parts, each a multiple of a fixed power of two that is large enough for
their sums to be exact (``_split``). The scores are those of ``core.log_ml`` but for its rounding.
"""

from __future__ import annotations

import sys
from collections.abc import Callable, Iterable, Iterator, Sequence

import numpy as np
from scipy.special import gammaln

STATES = 128  # columns of a block: one for each state but the last of each candidate in it
ROWS = 2**16  # rows of 1s and 0s summed at once: in 32 bits a sum is exact up to 2^24
TABLE = 10_000  # up to this many rows, the terms of every possible count are worked out once and looked up

SAME_SIZE = sys.platform == "darwin"  # see _matrix

_HIGH, _LOW = 2.0**20, 2.0**49


def _split(x: np.ndarray) -> np.ndarray:
    """``x`` as complex numbers: a multiple of 2^-20, and the rest as a multiple of 2^-49. A sum of 2^24 of them is exact in both
    parts while the first stays under 2^32, which takes over 100 million rows to pass."""
    high = np.rint(x * _HIGH) / _HIGH
    return high + 1j * (np.rint((x - high) * _LOW) / _LOW)


def _matrix(rows: int, columns: int, kind: type) -> np.ndarray:
    """Room for a matrix, whatever is in it.

    On macOS, freed memory isn't used again for a larger array, and each learned column has more candidates than the one before.
    A learning of 41 columns with 1,000,000 rows kept 6 GB that way (#3031). So there it always asks for ``STATES`` columns, and
    what isn't used of them takes no memory.
    """
    room = max(columns, STATES) if SAME_SIZE else columns
    return np.empty(rows * room, dtype=kind)[: rows * columns].reshape(rows, columns)


class Terms:
    """The two terms of the log marginal likelihood, for ``a`` imaginary cases in a cell: of a cell's count, and of a row's total."""

    def __init__(self, n: int, r: int, a: float):
        self.r, self.a = r, a
        self.cell = self.row = None
        if n <= TABLE:
            every = np.arange(n + 1)
            self.cell, self.row = self._cell(every), self._row(every)

    def _cell(self, count):
        return _split(gammaln(self.a + count) - gammaln(self.a))

    def _row(self, total):
        return _split(gammaln(self.a * self.r) - gammaln(self.a * self.r + total))

    def of_cells(self, count: np.ndarray) -> np.ndarray:
        return self._cell(count) if self.cell is None else self.cell.take(count)

    def of_rows(self, total: np.ndarray) -> np.ndarray:
        return self._row(total) if self.row is None else self.row.take(total)


def blocks_of(cards: Sequence[int]) -> list[tuple[int, list[int]]]:
    """The candidates of each block, by their place in ``cards``, the numbers of states: equal in a block, and at most ``STATES`` columns."""
    by_card: dict[int, list[int]] = {}
    for i, card in enumerate(cards):
        by_card.setdefault(card, []).append(i)
    size = {card: max(1, STATES // max(1, card - 1)) for card in by_card}
    return [(card, of[i : i + size[card]]) for card, of in by_card.items() for i in range(0, len(of), size[card])]


class Block:
    """Candidates with the same number of states: their numbers and their columns, in whole numbers of as few bytes as possible."""

    def __init__(self, card: int, numbers: list[int], columns: list[np.ndarray]):
        self.card, self.numbers = card, np.array(numbers)
        self.columns = np.stack(columns, axis=1, out=_matrix(len(columns[0]), len(columns), columns[0].dtype))


class Table:
    """The cells that the parents ``others`` and the column put the rows in, and the rows sorted by cell.

    Cells are numbered row of the table first, then state of the column. Rows outside ``mask`` (where the gate doesn't hold) are in no cell:
    they share one default row. Only the candidates numbered ``first`` or higher will be counted.
    """

    def __init__(self, scorer: Scorer, others: Sequence[int], first: int, mask: np.ndarray | None):
        cell, self.q, r, self.first = np.zeros(len(scorer.y), dtype=np.int64), 1, scorer.r, first
        for i in others:
            block, place = scorer.where[i]
            cell, self.q = cell * block.card + block.columns[:, place], self.q * block.card
        cell = cell * r + scorer.y
        self.gated = mask is not None
        self.outside = np.bincount(scorer.y[~mask], minlength=r) if self.gated else None
        inside = np.flatnonzero(mask) if self.gated else None
        cell = cell[inside] if self.gated else cell
        # numbers of 16 bits are sorted in one pass over the rows
        self.order = np.argsort(cell.astype(np.min_scalar_type(self.q * r)), kind="stable")
        self.order = inside[self.order] if self.gated else self.order
        self.size = np.bincount(cell, minlength=self.q * r)
        self.end = np.cumsum(self.size)
        self.used = np.flatnonzero(self.size)  # an empty cell adds nothing to a score
        self._parts: dict[int, Part] = {}

    def part(self, block: Block) -> Part:
        """The block's candidates from the number ``first`` on, as this table's cells see them."""
        if id(block) not in self._parts:
            self._parts[id(block)] = Part(self, block)
        return self._parts[id(block)]


class Part:
    """The candidates of a block that a table needs: their numbers, a 1 or 0 for each row and each state but the last, and for each used cell
    how many of its rows have each state but the last.

    The rows are sorted by cell. The columns are state 0 of every candidate, then state 1 of every candidate, and so on.
    """

    def __init__(self, table: Table, block: Block):
        skip = int(np.searchsorted(block.numbers, table.first))
        self.card, self.numbers = block.card, block.numbers[skip:]
        self.many = len(self.numbers)
        n = len(table.order)
        columns = _matrix(n, block.columns.shape[1], block.columns.dtype)
        np.take(block.columns, table.order, axis=0, out=columns, mode="clip")  # other modes copy it once more
        columns = columns[:, skip:]
        self.on = _matrix(n, (self.card - 1) * self.many, np.float32)
        for s in range(self.card - 1):
            np.equal(columns, s, out=self.on[:, s * self.many : (s + 1) * self.many])
        # sums of at most ROWS rows, then of these
        starts = table.end[table.used] - table.size[table.used]
        pieces = np.union1d(starts, np.arange(0, n, ROWS))
        each = np.zeros((0, self.on.shape[1]), dtype=np.int64)
        if n:
            each = np.add.reduceat(self.on, pieces, axis=0).astype(np.int64)
            each = np.add.reduceat(each, np.searchsorted(pieces, starts), axis=0)
        self.each = each.reshape(len(starts), self.card - 1, self.many)


class Scorer:
    """Scores the parent sets of one column ``y`` with ``r`` states.

    ``candidates`` gives, for each slot, each candidate parent's column and number of states; the columns aren't kept. A candidate's
    number is its place when all slots are put one after the other. ``cell_alpha`` gives the imaginary cases in a cell of a table with so many rows.
    """

    def __init__(
        self,
        y: np.ndarray,
        r: int,
        candidates: Iterable[Iterable[tuple[np.ndarray, int]]],
        cell_alpha: Callable[[int], float],
    ):
        self.y, self.r, self.cell_alpha = y, r, cell_alpha
        slot_of, columns, cards = [], [], []
        for i, slot in enumerate(candidates):
            for column, card in slot:
                slot_of.append(i)
                columns.append(column.astype(np.min_scalar_type(card)))
                cards.append(card)
        self.slot = np.array(slot_of, dtype=np.int64)  # of each candidate
        self.blocks = [Block(card, numbers, [columns[i] for i in numbers]) for card, numbers in blocks_of(cards)]
        # each candidate's block and place in it
        self.where = {i: (block, place) for block in self.blocks for place, i in enumerate(block.numbers.tolist())}
        self._terms: dict[int, Terms] = {}

    def _terms_of(self, table: Table, rows: int) -> tuple[Terms, complex]:
        """The terms when the parents have ``rows`` configurations, and what the default row adds."""
        rows += table.gated
        if rows not in self._terms:
            self._terms[rows] = Terms(len(self.y), self.r, self.cell_alpha(rows))
        terms = self._terms[rows]
        return terms, terms.of_cells(table.outside).sum() + terms.of_rows(table.outside.sum()) if table.gated else 0

    def table(self, others: Sequence[int] = (), first: int = 0, mask: np.ndarray | None = None) -> Table:
        """The table of the parents ``others``, to count the candidates numbered ``first`` or higher with."""
        return Table(self, others, first, mask)

    def none(self) -> float:
        """The score of the set without parents."""
        table = self.table()
        terms, _ = self._terms_of(table, 1)
        return _joined(terms.of_cells(table.size).sum() + terms.of_rows(table.size.sum()))

    def ones(self, mask: np.ndarray | None = None) -> np.ndarray:
        """The scores of the sets of one parent, by the candidate's number."""
        table, scores = self.table(mask=mask), np.empty(len(self.slot))
        for block in self.blocks:
            part = table.part(block)
            terms, found = self._terms_of(table, block.card)
            for term in self._cells(
                table, (_with_last(e, s) for e, s in zip(part.each, table.size[table.used])), terms
            ):
                found = found + term.sum(axis=0)
            scores[block.numbers] = _joined(found)
        return scores

    def pairs(
        self, others: Sequence[int] = (), first: int = 0, mask: np.ndarray | None = None
    ) -> Iterator[tuple[np.ndarray, np.ndarray, np.ndarray]]:
        """The scores of the sets made of the candidates ``others`` and two more of different slots, both numbered ``first`` or higher.

        Gives the numbers of the two, the lower first, and the scores, for one pair of blocks at a time.
        """
        table = self.table(others, first, mask)
        blocks = [b for b in self.blocks if b.numbers[-1] >= first]
        for i, a in enumerate(blocks):
            for b in blocks[i:]:
                yield self.pair(table, a, b)

    def pair(self, table: Table, a: Block, b: Block) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
        """:meth:`pairs` for one candidate of ``a`` and one of ``b``."""
        a, b = table.part(a), table.part(b)
        x, y = a.numbers[:, None], b.numbers[None, :]
        # in a block with itself, the pairs with the higher number first are the same pairs again
        i, j = np.nonzero((self.slot[x] != self.slot[y]) & ((a is not b) | (x < y)))
        terms, default = self._terms_of(table, table.q * a.card * b.card)
        found = np.full((a.many, b.many), default, dtype=complex)

        def counts():
            for each_a, each_b, end, size in zip(a.each, b.each, table.end[table.used], table.size[table.used]):
                both = 0
                for start in range(end - size, end, ROWS):
                    rows = slice(start, min(start + ROWS, end))
                    both = both + (a.on[rows].T @ b.on[rows]).astype(np.int64)
                # the last states: what is left of each state of the other, and of the cell
                full = np.empty((a.card, a.many, b.card, b.many), dtype=np.int64)
                full[:-1, :, :-1] = both.reshape(a.card - 1, a.many, b.card - 1, b.many)
                full[:-1, :, -1] = each_a[:, :, None] - full[:-1, :, :-1].sum(axis=2)
                full[-1] = _with_last(each_b, size)[None] - full[:-1].sum(axis=0)
                yield full

        for term in self._cells(table, counts(), terms):
            found = found + term.sum(axis=0).sum(axis=1)
        x, y = a.numbers[i], b.numbers[j]
        return np.minimum(x, y), np.maximum(x, y), _joined(found[i, j])

    def _cells(self, table: Table, counts: Iterator[np.ndarray], terms: Terms) -> Iterator[np.ndarray]:
        """The terms of the counts of each used cell, and of the total of each row of the table."""
        total = None
        for i, count in enumerate(counts):
            yield terms.of_cells(count)
            total = count if total is None else total + count
            row = table.used[i] // self.r
            if i + 1 == len(table.used) or table.used[i + 1] // self.r != row:
                yield terms.of_rows(total)
                total = None


def _with_last(each: np.ndarray, size: int) -> np.ndarray:
    """Counts by state and candidate, with the last state added: the rest of the ``size`` rows."""
    return np.concatenate([each, size - each.sum(axis=0, keepdims=True)])


def _joined(parts):
    return parts.real + parts.imag
