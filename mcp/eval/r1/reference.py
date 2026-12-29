#!/usr/bin/env python3
"""What the engines can do: one correct program per code arm on every T1 query (#2853). No model.

    R1_PGMPY_PYTHON=... python3 mcp/eval/r1/reference.py run --nets DIR/T1 --out DIR [--arms problog] [--items a,b] [--jobs 2]
    python3 mcp/eval/r1/reference.py record --out DIR          # writes reference.json from the lines in DIR

Each program goes through the real arm: its files, its sandbox, its time and memory limits, and the scoring. A query that
a correct program cannot answer counts as wrong for the arm, and `results.without_engine_limits` gives the result without
it, so that a slow engine and a wrong program are not mixed up. reference.json has those queries for each arm.
"""
import argparse
import concurrent.futures
import json
import os
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import arms  # noqa: E402

ARMS = ("pgmpy-code", "problog", "stdlib-code")
RECORD = os.path.join(HERE, "reference.json")

PGMPY = """```python
import json
from pgmpy.inference import VariableElimination
from pgmpy.readwrite import BIFReader
r = VariableElimination(BIFReader('network.bif').get_model()).query([%(t)r], evidence=%(e)r, show_progress=False)
print(json.dumps({'p': {s: float(x) for s, x in zip(r.state_names[%(t)r], r.values)}}))
```"""

# Variable elimination in min-fill order, on the ancestors of the target and the findings.
STDLIB = """```python
import itertools, json
nodes = json.load(open('network.json'))['nodes']
by = {n['name']: n for n in nodes}
target, ev = %(t)r, %(e)r
keep, todo = set(), [target, *ev]
while todo:
    v = todo.pop()
    if v not in keep:
        keep.add(v); todo += by[v]['parents']
factors = []
for v in keep:
    n = by[v]; scope = [x for x in n['parents'] + [v] if x not in ev]; f = {}
    for row in n['cpt']:
        if any(row['given'][p] != ev[p] for p in n['parents'] if p in ev): continue
        for s, x in zip(n['states'], row['p']):
            if v in ev and ev[v] != s: continue
            a = dict(row['given']); a[v] = s
            f[tuple(a[y] for y in scope)] = x
    factors.append((scope, f))
def join(fs, out):
    vs = out + sorted({x for s, _ in fs for x in s} - set(out)); k = len(out)
    index = [([vs.index(x) for x in s], f) for s, f in fs]
    res = {}
    for a in itertools.product(*(by[x]['states'] for x in vs)):
        p = 1.0
        for ix, f in index: p *= f[tuple([a[i] for i in ix])]
        res[a[:k]] = res.get(a[:k], 0.0) + p
    return out, res
left = {v for v in keep if v != target and v not in ev}
while left:
    adj = {v: {x for s, _ in factors if v in s for x in s} - {v} for v in left}
    v = min(left, key=lambda v: (sum(1 for a, b in itertools.combinations(sorted(adj[v]), 2) if not any(a in s and b in s for s, _ in factors)), len(adj[v]), v))
    using = [f for f in factors if v in f[0]]
    factors = [f for f in factors if v not in f[0]] + [join(using, sorted(adj[v]))]
    left.remove(v)
_, r = join(factors, [target]); z = sum(r.values())
print(json.dumps({'p': {s: r[(s,)] / z for s in by[target]['states']}}))
```"""


def problog_program(item):
    def atom(name, state):
        return "%s(%s)" % (name.lower(), state.lower())
    lines = [":- consult('network.pl')."]
    lines += ["evidence(%s, true)." % atom(*finding) for finding in item.query["evidence"].items()]
    lines += ["query(%s)." % atom(item.query["target"], state) for state in item.states]
    return "```prolog\n%s\n```" % "\n".join(lines)


def program(arm, item):
    """The reply of a model that makes no mistake."""
    if arm == "problog":
        return problog_program(item)
    return (PGMPY if arm == "pgmpy-code" else STDLIB) % {"t": item.query["target"], "e": item.query["evidence"]}


def answer(arm, item):
    with tempfile.TemporaryDirectory(prefix="r1-reference-") as workdir:
        result = arms.ARMS[arm](repair_rounds=0).run(item, arms.StubModel([program(arm, item)]), workdir)
    score = arms.score(result, item)
    return {"arm": arm, "item": item.id, "seconds": round(result.seconds, 2), "correct": score["correct"],
            "max_abs_error": score["max_abs_error"], "why": None if score["correct"] else result.text[-300:]}


def read(out, arm):
    path = os.path.join(out, arm + ".jsonl")
    if not os.path.exists(path):
        return []
    with open(path) as f:
        return [json.loads(line) for line in f]


def run(args):
    with open(os.path.join(HERE, "t1-manifest.json")) as f:
        items = [arms.item_from_manifest(args.nets, q) for q in json.load(f)["queries"]]
    if args.items:
        items = [i for i in items if i.id in args.items.split(",")]
    os.makedirs(args.out, exist_ok=True)
    for arm in args.arms.split(","):
        done = {line["item"] for line in read(args.out, arm)}
        with concurrent.futures.ThreadPoolExecutor(args.jobs) as pool, open(os.path.join(args.out, arm + ".jsonl"), "a") as f:
            for line in pool.map(lambda item: answer(arm, item), [i for i in items if i.id not in done]):
                f.write(json.dumps(line) + "\n")
                f.flush()
        lines = read(args.out, arm)
        print("%s: %d of %d answered, longest %.1f s" % (arm, sum(l["correct"] for l in lines), len(lines),
                                                         max(l["seconds"] for l in lines)))


def record(args):
    with open(os.path.join(HERE, "t1-manifest.json")) as f:
        expected = {q["id"] for q in json.load(f)["queries"]}
    unanswered = {}
    for arm in ARMS:
        lines = read(args.out, arm)
        if {l["item"] for l in lines} != expected:
            sys.exit("%s has %d of the %d queries" % (arm, len(lines), len(expected)))
        unanswered[arm] = sorted(l["item"] for l in lines if not l["correct"])
        print("%s: %d not answered" % (arm, len(unanswered[arm])))
    with open(RECORD, "w") as f:
        json.dump({"seconds": arms.CODE_TIMEOUT, "memory_bytes": arms.sandbox.MAX_MEMORY, "unanswered": unanswered}, f, indent=1)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["run", "record"])
    ap.add_argument("--nets", help="the folder of the T1 networks (run)")
    ap.add_argument("--out", required=True)
    ap.add_argument("--arms", default=",".join(ARMS))
    ap.add_argument("--items", help="comma-separated T1 query ids; all of them by default")
    ap.add_argument("--compiler", default=arms.PROBLOG_COMPILER, choices=["sdd", "ddnnf"], help="for the problog arm")
    ap.add_argument("--jobs", type=int, default=1)
    args = ap.parse_args()
    arms.PROBLOG_COMPILER = args.compiler
    arms.sandbox.stop_programs_with_me()
    run(args) if args.command == "run" else record(args)


if __name__ == "__main__":
    main()
