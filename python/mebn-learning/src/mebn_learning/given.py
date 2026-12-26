# SPDX-License-Identifier: GPL-3.0-or-later
"""How likely each value of a cell is, **given everything else that is known** (#3014): the other cells of its row and of the rows linked
to it. By Bayes' rule that is the column's own table, times the tables of the columns that depend on it, for each value that the cell
could have, made to add up to one.

One cell changes at a time. That matters when a column depends on many rows, as in *at least one report says Tracked*: changing one
report leaves what the others say. The sums over the linked rows are products with the matrix of links, so that the pairs are never listed
one by one: 2,500 flights that share an airport would make 6 million."""

from __future__ import annotations

from itertools import combinations, product

import numpy as np

from .core import Feature, Grounder, config_index

Model = tuple  # (features, gate, table), as learn_column returns it


def log_given_all(
    g: Grounder,
    column: str,
    rows: np.ndarray,
    models: dict[str, Model],
    values: dict[str, np.ndarray],
) -> np.ndarray:
    """For each of ``rows`` of the column's table, the log-probability of each of its states. ``models`` has the column's own model and
    those of the columns that may depend on it. ``values`` are the states as observed. An empty cell has the state *missing*, in a depending
    column too, as in ``ask``: it is known to be empty."""
    a = g.schema.attr(column)
    feats, gate, table = models[column]
    config, _ = _configs(g, a.etype, feats, gate, _columns(g, a.etype, feats, values))
    scores = np.log(table[config[rows]])
    for d, model in models.items():
        if any(f.slot.attr == column for f in model[0]):
            scores = scores + _evidence(g, column, d, model, values)[rows]
    top = scores.max(axis=1, keepdims=True)
    return scores - top - np.log(np.exp(scores - top).sum(axis=1, keepdims=True))


def _columns(g: Grounder, table: str, feats, values) -> list[tuple[np.ndarray, int]]:
    return [g.column(table, f, values) for f in feats]


def _configs(g: Grounder, table: str, feats, gate, columns) -> tuple[np.ndarray, int]:
    """The row of the probability table that each row of ``table`` uses. The last one is a gate's default."""
    n = g.skel.n[table]
    config, q = config_index([c for c, _ in columns], [k for _, k in columns], n)
    return (config if gate is None else np.where(g.gate_mask(gate, table), config, q)), q


def _evidence(g: Grounder, column: str, child: str, model: Model, values) -> np.ndarray:
    """For each row of the column's table and each state, how much the log-probability of the ``child`` cells changes when only that
    cell changes to the state."""
    a, t = g.schema.attr(column), g.schema.attr(child).etype
    feats, gate, table = model
    y, columns = values[child], _columns(g, t, feats, values)

    def log_p(columns) -> np.ndarray:
        config, _ = _configs(g, t, feats, gate, columns)
        return np.log(table[config, y])

    before = log_p(columns)
    paths = list(dict.fromkeys(f.slot.path for f in feats if f.slot.attr == column))
    counts = {f.slot.path: g.counts(t, f.slot, values) for f in feats if f.slot.attr == column}
    subsets = [s for k in range(1, len(paths) + 1) for s in combinations(paths, k)]
    linked = {s: _Linked(g, t, a.etype, s) for s in subsets}
    out = np.zeros((g.skel.n[a.etype], a.r))
    for x, v in product(range(a.r), repeat=2):
        those = values[column] == x
        if x == v or not those.any():
            continue
        # The change for a child row that is linked to the cell over exactly these paths
        change = {}
        for s in subsets:
            now = [
                (_changed(f, counts[f.slot.path], x, v), k) if f.slot.attr == column and f.slot.path in s else (c, k)
                for f, (c, k) in zip(feats, columns)
            ]
            change[s] = log_p(now) - before
        for s in subsets:
            # Links over exactly some paths, from links over at least those (inclusion and exclusion)
            w = sum((-1) ** (len(s) - len(u)) * change[u] for u in subsets if set(u) <= set(s))
            out[those, v] += linked[s].sums(w)[those]
    return out


def _changed(f: Feature, counts: np.ndarray, x: int, v: int) -> np.ndarray:
    """The feature's value for every child row, if one of the cells that it reads changed from ``x`` to ``v``."""
    after = counts.copy()
    after[:, x] -= 1
    after[:, v] += 1
    if f.agg[0] == "VALUE":
        return after.argmax(axis=1)
    if f.agg[0] == "ANY":
        return (after[:, f.agg[1]] > 0).astype(np.int64)
    if f.agg[0] == "MODE":  # as in ``core.Grounder.column``: the first of several, and one more state for no row
        return np.where(after.sum(axis=1) > 0, after.argmax(axis=1), after.shape[1])
    raise ValueError(f"{f.agg[0]} isn't one of the summaries that learn-data uses")


class _Linked:
    """The links from the rows of ``table`` to those of ``to`` that exist over every one of ``paths``."""

    def __init__(self, g: Grounder, table: str, to: str, paths):
        self.n, self.same = g.skel.n[to], table == to
        shared = [p for p in paths if [x.fwd for x in p] == [True, False]]  # all rows that point at the same row
        rest = [p for p in paths if p not in shared]
        ends = [(g.skel.fk[g.schema.fk(p[0].fk).name], g.skel.fk[g.schema.fk(p[1].fk).name]) for p in shared]
        self.pairs = None
        if rest:
            m = g.path_matrix(table, rest[0])
            for p in rest[1:]:
                m = m.multiply(g.path_matrix(table, p))
            m = m.tocoo()
            keep = m.data > 0
            for up, down in ends:
                keep &= up[m.row] == down[m.col]
            self.pairs = m.row[keep], m.col[keep]
            if ends and self.same:
                keep = self.pairs[0] != self.pairs[1]
                self.pairs = self.pairs[0][keep], self.pairs[1][keep]
        else:
            both = np.concatenate([np.stack([up for up, _ in ends], 1), np.stack([down for _, down in ends], 1)])
            _, key = np.unique(both, axis=0, return_inverse=True)
            key = key.ravel()
            self.up, self.down, self.keys = key[: g.skel.n[table]], key[g.skel.n[table] :], int(key.max()) + 1

    def sums(self, w: np.ndarray) -> np.ndarray:
        """For each row of ``to``, the sum of ``w`` over the rows that are linked to it."""
        if self.pairs is not None:
            return np.bincount(self.pairs[1], weights=w[self.pairs[0]], minlength=self.n)
        found = np.bincount(self.up, weights=w, minlength=self.keys)[self.down]
        return found - np.where(self.up == self.down, w, 0.0) if self.same else found
