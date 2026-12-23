#!/usr/bin/env python3
"""Writes the test cases of unbbayes.prs.bn.PosteriorBoundsTest into cases/, with the expected
answers computed by the Research lead's exact oracle (interval_oracle.py, from UnBBayes#1335).

Run from this folder:  python3 generate.py

A case is {"name", "nodes", "query", "evidence", "expected": {"exact": [lo, hi], "outer": [lo, hi],
"vertex_combinations": C}}, in the oracle's own format (rows by parent configuration, the FIRST
parent varying slowest; the Java test converts that to the table's own row order).
"""
import json
import os

from interval_oracle import solve
from test_interval_oracle import TWO, diamond, three_state_chain

HERE = os.path.dirname(os.path.abspath(__file__))

ASIA = json.load(open(os.path.join(HERE, "asia-nodes.json")))


def asia(ranges, query, evidence):
    nodes = json.loads(json.dumps(ASIA))
    for n in nodes:
        n["ranges"] = ranges.get(n["name"], {})
    return {"nodes": nodes, "query": query, "evidence": evidence}


CASES = {
    # the textbook known answer: Bayes' rule at two corners, 0.050686 and 0.392562
    "disease": TWO,
    # Asia (examples/bn/net/asia.net) with ranges on four rows; every ranged row matters
    "asia-tuberculosis": asia(
        {"A": {"0": [0.005, 0.02]}, "T": {"0": [0.03, 0.08]}, "L": {"0": [0.05, 0.15]}, "X": {"1": [0.02, 0.10]}},
        {"node": "T", "state": "yes"}, {"X": "yes", "D": "yes"}),
    # ranges on A, T and X, query on A with no evidence: only A's own table matters, so the rows of T and X are left out
    "asia-barren": asia(
        {"A": {"0": [0.005, 0.02]}, "T": {"0": [0.03, 0.08]}, "X": {"1": [0.02, 0.10]}},
        {"node": "A", "state": "yes"}, {}),
}
for seed in range(12):
    CASES["diamond-%02d" % seed] = diamond(seed)
for seed in range(5):
    CASES["chain3-%02d" % seed] = three_state_chain(seed)

os.makedirs(os.path.join(HERE, "cases"), exist_ok=True)
for name, net in sorted(CASES.items()):
    res = solve(net)
    case = {"name": name, "nodes": net["nodes"], "query": net["query"], "evidence": net.get("evidence", {}),
            "expected": {"exact": res["exact"], "outer": res["outer"], "vertex_combinations": res["vertex_combinations"]}}
    with open(os.path.join(HERE, "cases", name + ".json"), "w") as f:
        json.dump(case, f, indent=1, sort_keys=True)
        f.write("\n")
    print(name, res)
