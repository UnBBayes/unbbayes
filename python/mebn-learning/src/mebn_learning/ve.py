"""Exact inference on the learner's ground network, in Python: the reference of H9 (#1758).

The *ground network* of a world and a learned theory has one node per (template, entity). The parents of a node are the entities
its family's slots reach (``Grounder.path_matrix``), and its table is the learner's: the aggregate columns (``VALUE``, ``ANY``)
of the parents' states pick a row of the family's table (the default row when the entity is outside the gate). Nothing here
touches the exporter or UnBBayes, so the posterior it computes by variable elimination is an independent answer for the engine
to match, also for a query with an unobserved cause or evidence on a descendant.

``posterior(net, query, evidence)`` keeps the ancestors of the query and the evidence (the other nodes are barren), reduces the
tables by the evidence and eliminates the rest by a greedy minimum-size order. New code that no frozen command imports.
"""

from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np

from .core import Grounder, Schema, Skeleton, feature_states
from .dataio import feature_from_dict, gate_from_dict

Node = tuple  # (template, entity index)


class TooBig(Exception):
    """A table or a factor would hold more than ``MAX_FACTOR`` cells."""


MAX_FACTOR = 1 << 24


@dataclass
class Net:
    parents: dict[Node, list[Node]]
    factors: dict[Node, np.ndarray]  # axes: the parents in order, then the node itself
    states: dict[str, int]
    # per node, per feature: (the slot reaches many entities, the parent nodes the slot reaches)
    slots: dict[Node, list[tuple[bool, list[Node]]]] = field(default_factory=dict)


def _cpd(
    parents: list[Node],
    reached: list[list[int]],
    kinds: list[tuple],
    cards: list[int],
    table: np.ndarray,
    r: int,
    pstates: list[int],
) -> np.ndarray:
    """The factor of a node: ``reached[f]`` are the positions in ``parents`` that feature f aggregates."""
    n = int(np.prod(pstates, dtype=np.int64)) if pstates else 1
    if n * r > MAX_FACTOR:
        raise TooBig(f"{n * r} cells")
    assign = np.indices(pstates).reshape(len(pstates), -1) if pstates else np.zeros((0, 1), dtype=np.int64)
    cfg = np.zeros(n, dtype=np.int64)
    for pos, kind, card in zip(reached, kinds, cards):
        pr = kind[1]  # the number of states of the feature's parent template
        cnt = np.zeros((n, pr), dtype=np.int32)
        for j in pos:
            cnt[np.arange(n), assign[j]] += 1
        if kind[0] == "VALUE":
            col = cnt.argmax(axis=1)
        elif kind[0] == "MODE":  # the first of several, and one more state for no row
            col = cnt.argmax(axis=1) if pos else np.full(n, pr)
        else:  # ("ANY", v)
            col = (cnt[:, kind[2]] > 0).astype(np.int64)
        cfg = cfg * card + col
    return table[cfg].reshape(*pstates, r)


def ground(schema: Schema, skel: Skeleton, values: dict, theory: dict, order: list[str]) -> Net:
    g = Grounder(schema, skel)
    parents: dict[Node, list[Node]] = {}
    factors: dict[Node, np.ndarray] = {}
    slots: dict[Node, list[tuple[bool, list[Node]]]] = {}
    for attr in order:
        a = schema.attr(attr)
        fam = theory["families"][attr]["map"]
        table = np.asarray(fam["table"], dtype=float)
        feats = [feature_from_dict(f) for f in fam["features"]]
        gate = gate_from_dict(fam["gate"])
        mask = g.gate_mask(gate, a.etype)
        mats = [g.path_matrix(a.etype, f.slot.path).tocsr() for f in feats]
        for i in range(skel.n[a.etype]):
            node = (attr, i)
            if not mask[i] or not feats:
                row = table[len(table) - 1] if gate is not None and not mask[i] else table[0]
                parents[node] = []
                slots[node] = []
                factors[node] = row.copy()
                continue
            plist: list[Node] = []
            reached: list[list[int]] = []
            slot_nodes: list[tuple[bool, list[Node]]] = []
            for f, m in zip(feats, mats):
                pos = []
                for j in m.indices[m.indptr[i] : m.indptr[i + 1]]:
                    p = (f.slot.attr, int(j))
                    if p not in plist:
                        plist.append(p)
                    pos.append(plist.index(p))
                reached.append(pos)
                slot_nodes.append((any(not st.fwd for st in f.slot.path), [plist[k] for k in pos]))
            kinds = [(f.agg[0], schema.attr(f.slot.attr).r) + tuple(f.agg[1:]) for f in feats]
            cards = [feature_states(schema, f) for f in feats]
            pstates = [schema.attr(p[0]).r for p in plist]
            parents[node] = plist
            slots[node] = slot_nodes
            factors[node] = _cpd(plist, reached, kinds, cards, table, a.r, pstates)
    return Net(parents, factors, {a.name: a.r for a in schema.attrs}, slots)


def _ancestors(net: Net, nodes) -> set[Node]:
    seen, stack = set(), list(nodes)
    while stack:
        n = stack.pop()
        if n in seen:
            continue
        seen.add(n)
        stack.extend(net.parents[n])
    return seen


def posterior(net: Net, query: Node, evidence: dict[Node, int]) -> np.ndarray:
    keep = _ancestors(net, [query, *evidence])
    factors: list[tuple[list[Node], np.ndarray]] = []
    for n in sorted(keep):
        vs = [*net.parents[n], n]
        f = net.factors[n]
        if n in net.parents and net.parents[n] == [] and f.ndim == 1:
            vs = [n]
        for k in range(len(vs) - 1, -1, -1):  # reduce by the evidence
            if vs[k] in evidence:
                f = np.take(f, evidence[vs[k]], axis=k)
                vs.pop(k)
        factors.append((vs, f))
    hidden = sorted({v for vs, _ in factors for v in vs} - {query})
    while hidden:
        # greedy: the variable whose elimination makes the smallest factor
        def size(v: Node, factors=factors) -> int:
            scope = {u for vs, _ in factors if v in vs for u in vs}
            return int(np.prod([net.states[u[0]] for u in scope], dtype=np.int64))

        v = min(hidden, key=size)
        hidden.remove(v)
        touch = [x for x in factors if v in x[0]]
        factors = [x for x in factors if v not in x[0]]
        scope = list(dict.fromkeys(u for vs, _ in touch for u in vs if u != v))
        if int(np.prod([net.states[u[0]] for u in scope] or [1], dtype=np.int64)) > MAX_FACTOR:
            raise TooBig(f"eliminating {v}")
        labels = {u: k for k, u in enumerate([v, *scope])}
        args: list = []
        for vs, f in touch:
            args += [f, [labels[u] for u in vs]]
        factors.append((scope, np.einsum(*args, [labels[u] for u in scope])))
    out = np.ones(net.states[query[0]])
    for vs, f in factors:
        if vs == [query]:
            out = out * f
        elif vs == []:
            out = out * float(f)
        else:
            raise AssertionError(vs)
    total = out.sum()
    if not np.isfinite(total) or total <= 0:
        raise ZeroDivisionError("the evidence has probability zero")
    return out / total
