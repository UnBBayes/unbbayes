#!/usr/bin/env python3
"""Exact posterior bounds for a Bayesian network whose table rows carry ranges (test oracle).

Reference for UnBBayes interval answers (R4, #1335). Pure Python, no dependencies. It is
exponential on purpose: it enumerates the full joint and every vertex combination of the ranged
rows, so it is exact and only meant for small test networks (say, at most 12 binary nodes and at
most 12 ranged rows).

Network JSON:
  {"nodes": [{"name": "A", "states": ["y","n"], "parents": [],
              "rows": [[0.3, 0.7]],                      # one row per parent configuration,
                                                          # first parent varying slowest
              "ranges": {"0": [[0.2,0.4],[0.6,0.8]]}}],  # optional: row index -> per-state [lo,hi]
                                                          # or a single [lo,hi] for the first state
   "query": {"node": "A", "state": "y"}, "evidence": {"B": "y"}}

Credal set of a ranged row (the "strong extension", rows separately specified):
  per-state ranges: {p : lo_i <= p_i <= hi_i, sum p = 1}, after the reachability tightening
  lo_i' = max(lo_i, 1 - sum_{j!=i} hi_j), hi_i' = min(hi_i, 1 - sum_{j!=i} lo_j);
  a single [lo,hi] (first state only): p_1 in [lo,hi], the other states keep the ratios of the
  point row (for 2 states, p_2 = 1 - p_1).
Output: exact lower and upper of P(query | evidence), and the outer bound of the cheap method
(see the spec), which must contain the exact interval.
"""
import itertools
import json
import sys


def tighten(rng):
    lo = [a for a, _ in rng]
    hi = [b for _, b in rng]
    lo2 = [max(lo[i], 1 - (sum(hi) - hi[i])) for i in range(len(rng))]
    hi2 = [min(hi[i], 1 - (sum(lo) - lo[i])) for i in range(len(rng))]
    if any(a > b + 1e-12 for a, b in zip(lo2, hi2)):
        raise ValueError("empty credal set: ranges cannot sum to 1")
    return lo2, hi2


def vertices(point, rng):
    """Vertices of a row's credal set."""
    if rng and not isinstance(rng[0], list):  # first-state range
        lo, hi = rng
        rest = sum(point[1:])
        out = []
        for p1 in (lo, hi):
            if rest > 0:
                out.append([p1] + [(1 - p1) * q / rest for q in point[1:]])
            else:
                out.append([p1] + [(1 - p1) / (len(point) - 1)] * (len(point) - 1))
        return out
    lo, hi = tighten(rng)
    k = len(point)
    out = []
    # a vertex: all coordinates but one at a bound, the free one fills the mass
    for free in range(k):
        others = [i for i in range(k) if i != free]
        for bits in itertools.product((0, 1), repeat=len(others)):
            p = [0.0] * k
            for i, b in zip(others, bits):
                p[i] = hi[i] if b else lo[i]
            p[free] = 1 - sum(p[i] for i in others)
            if lo[free] - 1e-12 <= p[free] <= hi[free] + 1e-12:
                v = [round(x, 15) for x in p]
                if v not in out:
                    out.append(v)
    return out


def row_index(node, assign, idx):
    i = 0
    for par in node["parents"]:
        pn = idx[par]
        i = i * len(pn["states"]) + assign[par]
    return i


def joint_query(nodes, idx, tables, query, evidence):
    """P(query, evidence) and P(not query, evidence) by full enumeration."""
    names = [n["name"] for n in nodes]
    qn, qs = query["node"], idx[query["node"]]["states"].index(query["state"])
    ev = {k: idx[k]["states"].index(v) for k, v in evidence.items()}
    pq = pn = 0.0
    for combo in itertools.product(*[range(len(n["states"])) for n in nodes]):
        a = dict(zip(names, combo))
        if any(a[k] != v for k, v in ev.items()):
            continue
        p = 1.0
        for n in nodes:
            p *= tables[n["name"]][row_index(n, a, idx)][a[n["name"]]]
            if p == 0:
                break
        if a[qn] == qs:
            pq += p
        else:
            pn += p
    return pq, pn


def solve(net):
    nodes = net["nodes"]
    idx = {n["name"]: n for n in nodes}
    ranged = []  # (node, row, vertices)
    for n in nodes:
        for r, rng in (n.get("ranges") or {}).items():
            ranged.append((n["name"], int(r), vertices(n["rows"][int(r)], rng)))
    base = {n["name"]: [list(row) for row in n["rows"]] for n in nodes}
    lo, hi = 1.0, 0.0
    for choice in itertools.product(*[v for _, _, v in ranged]):
        t = {k: [list(r) for r in rows] for k, rows in base.items()}
        for (name, r, _), vert in zip(ranged, choice):
            t[name][r] = vert
        pq, pn = joint_query(nodes, idx, t, net["query"], net.get("evidence", {}))
        if pq + pn == 0:
            continue
        post = pq / (pq + pn)
        lo, hi = min(lo, post), max(hi, post)
    # outer bound: every entry at its tightened lower end, then at its upper end (the joint is a
    # polynomial with non-negative coefficients, increasing in each entry), then the ratio rule
    def ends(which):
        t = {k: [list(r) for r in rows] for k, rows in base.items()}
        for name, r, vs in ranged:
            k = len(base[name][r])
            t[name][r] = [(min if which == "lo" else max)(v[i] for v in vs) for i in range(k)]
        return t
    lq, ln = joint_query(nodes, idx, ends("lo"), net["query"], net.get("evidence", {}))
    uq, un = joint_query(nodes, idx, ends("hi"), net["query"], net.get("evidence", {}))
    outer_lo = lq / (lq + un) if lq + un > 0 else 0.0
    outer_hi = uq / (uq + ln) if uq + ln > 0 else 1.0
    return {"exact": [lo, hi], "outer": [outer_lo, min(1.0, outer_hi)],
            "vertex_combinations": 1 if not ranged else
            __import__("math").prod(len(v) for _, _, v in ranged)}


if __name__ == "__main__":
    print(json.dumps(solve(json.load(open(sys.argv[1]))), indent=1))
