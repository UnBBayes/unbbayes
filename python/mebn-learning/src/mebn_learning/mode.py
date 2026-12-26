"""Where a model may use the most common value (``MODE``) of the related rows (#3684).

UnBBayes holds it as a table in a node of its own, with a column for every combination of the related rows' states. That table has
(states + 1) x states^(related rows) numbers: one more state says that there is no related row. So it is offered only on the links
where the row with the most related rows still gets a table of at most :data:`MOST_CELLS` numbers. Every related row counts, also one
whose value is known, because UnBBayes builds the table first. The limit is the same on every computer, so that the same tables
give the same model everywhere. *Any* has no such limit and is always offered.
"""

from __future__ import annotations

from dataclasses import dataclass

import numpy as np

from .core import Grounder, Path, Schema, Slot, enumerate_paths, is_single_valued, path_end

#: What UnBBayes builds with the least memory that Java gets: 2^20 numbers.
MOST_CELLS = 1_048_576


def cells(states: int, rows: int) -> int:
    """The numbers in the table of the most common value of ``rows`` related rows."""
    return (states + 1) * states**rows


def fits(states: int, rows: int) -> bool:
    return cells(states, rows) <= MOST_CELLS


def rows_that_fit(states: int) -> int:
    """The most related rows that a value with so many states, two or more, can have."""
    n = 0
    while fits(states, n + 1):
        n += 1
    return n


@dataclass(frozen=True)
class Link:
    """A link to several rows, and the value that is read there."""

    table: str  # where it starts
    slot: Slot
    states: int
    most_rows: int  # the most rows that one row is linked to

    @property
    def fits(self) -> bool:
        return fits(self.states, self.most_rows)


def most_related(g: Grounder, table: str, path: Path) -> int:
    """The most rows that a row of ``table`` reaches over ``path``. As in the learner, each counts once and none is its own. Up a link and
    down one, such as the other flights of the same carrier, it is counted without the pairs: 30,000 flights of 10 carriers have 90 million."""
    if len(path) == 2 and path[0].fwd and not path[1].fwd:
        up, down = (g.schema.fk(step.fk) for step in path)
        up_idx, down_idx = g.skel.fk[up.name], g.skel.fk[down.name]
        rows = np.bincount(down_idx, minlength=g.skel.n[up.dst])[up_idx]
        if down.src == table:
            rows = rows - (up_idx == down_idx)
        return int(rows.max(initial=0))
    m = g.path_matrix(table, path).tocsr()
    return int(m.getnnz(axis=1).max(initial=0))


def links(g: Grounder, max_len: int = 2) -> list[Link]:
    """Every link to several rows, with each value at its end, whatever the order of the columns."""
    schema: Schema = g.schema
    found = []
    for t in dict.fromkeys(a.etype for a in schema.attrs):
        for path in enumerate_paths(schema, t, max_len):
            if is_single_valued(path):
                continue
            ends = [a for a in schema.attrs if a.etype == path_end(schema, t, path)]
            if ends:
                most = most_related(g, t, path)
                found += [Link(t, Slot(path, a.name), a.r, most) for a in ends]
    return found
