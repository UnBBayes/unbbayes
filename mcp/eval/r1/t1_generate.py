#!/usr/bin/env python3
"""R1 task T1 generator: the treewidth sweep (#2561, PREREGISTRATION-R1.md section 5).

Builds the 42 synthetic networks and the 420 stratified queries of task T1, deterministic from one seed,
and cross-checks every network and every query against pgmpy.

    python3 mcp/eval/r1/t1_generate.py generate   --out DIR [--seed 20261212]
    python3 mcp/eval/r1/t1_generate.py crosscheck --out DIR          (needs pgmpy: see requirements-r1.txt)

Nothing here calls a language model. Ground truth is UnBBayes (EvalKit.java: build, treewidth, query);
pgmpy is the second, independent engine.

The design, as preregistered, and what this file adds:
- n in {20, 50, 100} nodes; target treewidth w in {2, 4, 6, 8, 10, 12, 15}; two networks per (n, w) cell: 42
  networks. 2-3 states per node, CPT rows drawn from Dirichlet(1).
- k-tree generation (k = w), then random arc deletion. The true treewidth is the one UnBBayes's junction tree
  reports (EvalKit treewidth); it is stored per network, next to the target.
- Queries: 10 per network in two blocks of 5, P(target | findings), 1-5 findings, stratified: causal (findings are ancestors
  of the target), evidential (descendants) and intercausal (at least one finding is a common child of the target and
  another node). The type stream cycles over the 42 x 5 = 210 queries of a block, so each type gets exactly 70 in
  each. The first block is the preregistered one. The second was added before any run (#2853), for the models whose hours
  allow 420 questions, and T2 is written from the first alone.

Two choices the preregistration leaves open (deviations log): with arcs oriented along the k-tree's construction
order, a node can have w parents, and its CPT has about 2.5^w rows: millions for w = 15. The random arc deletion is
therefore a cap of 3 parents per node (MAX_PARENTS), and nothing more is deleted. The text of a network then stays
about equally long whatever its treewidth, and fits a prompt (#2853: with 8 parents it reached 8.8 million characters).
The achieved treewidth is measured and reported, and is lower than the target for the widest cells.

A query needs only a part of its network, and with few parents that part is much narrower than the network. So each query
is the widest of CANDIDATES random ones (ranked_queries), and the manifest has the width it needs. H2 goes by that width.
"""
import argparse
import itertools
import json
import os
import random
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
EVAL = os.path.dirname(HERE)
REPO = os.path.dirname(os.path.dirname(EVAL))

SEED = 20261212                 # the date of the preregistration: the one seed everything derives from
SIZES = (20, 50, 100)
WIDTHS = (2, 4, 6, 8, 10, 12, 15)
NETWORKS_PER_CELL = 2
QUERIES_PER_NETWORK = 5         # in each block
BLOCKS = 2
QUERY_TYPES = ("causal", "evidential", "intercausal")
STATES = (2, 3)                 # 2-3 states per node
MAX_PARENTS = 3                 # CPT cap (see the module docstring)
DELETE_FRACTION = 0             # share of the remaining arcs deleted at random, after the cap: the cap is the deletion
MAX_FINDINGS = 5
CANDIDATES = 1000               # queries drawn for each one kept: the one that needs the widest inference (query_width)
NEAR_CERTAIN = 0.995            # as in T3: a query with a state above this is not kept
BATCH = 10                      # candidates per query that UnBBayes answers at once
PROB_DECIMALS = 3               # and no probability is 0 (dirichlet_row)
CROSSCHECK_TOLERANCE = 1e-4     # UnBBayes keeps CPTs and potentials as 32-bit floats (see crosscheck)


# ---------------------------------------------------------------- generation (pure Python, deterministic)

def network_seed(seed, n, w, rep):
    """One integer seed per network, so a network does not change when the sweep's other cells do."""
    return seed * 1000003 + n * 10007 + w * 101 + rep


def ktree_arcs(rng, n, w):
    """Arcs of a random w-tree on nodes 0..n-1, oriented from the lower to the higher index.

    The first w + 1 nodes form a clique. Every later node attaches to a random w-subset of an existing
    (w + 1)-clique. The result has treewidth min(w, n - 1) before arcs are deleted.
    """
    width = min(w, n - 1)
    arcs = [(i, j) for i in range(width + 1) for j in range(i + 1, width + 1)]
    cliques = [tuple(range(width + 1))]
    for v in range(width + 1, n):
        base = rng.choice(cliques)
        drop = rng.randrange(len(base))
        members = tuple(u for i, u in enumerate(base) if i != drop)
        arcs.extend((u, v) for u in members)
        cliques.append(members + (v,))
    return arcs


def thin_arcs(rng, arcs, n):
    """The arc-deletion step: cap each node's parents at MAX_PARENTS, then delete DELETE_FRACTION of the rest.

    A node left with no parents is a root, which is fine; but nodes keep at least one parent when they had
    one, so the graph stays as connected as the k-tree allows.
    """
    parents = {v: [] for v in range(n)}
    for u, v in arcs:
        parents[v].append(u)
    kept = []
    for v in range(n):
        ps = parents[v]
        if len(ps) > MAX_PARENTS:
            ps = sorted(rng.sample(ps, MAX_PARENTS))
        for u in ps:
            kept.append((u, v))
    survivors = [a for a in kept if rng.random() >= DELETE_FRACTION]
    has_parent = {v for _, v in survivors}
    for u, v in kept:
        if v not in has_parent and any(b[1] == v for b in kept):
            survivors.append((u, v))     # put one arc back, so no node loses all its parents
            has_parent.add(v)
    return sorted(set(survivors), key=lambda a: (a[1], a[0]))


def dirichlet_row(rng, k):
    """One CPT row from Dirichlet(1,...,1), rounded to PROB_DECIMALS decimals that sum to exactly 1."""
    draws = [rng.expovariate(1.0) for _ in range(k)]
    total = sum(draws)
    unit = 10 ** PROB_DECIMALS
    floors = [max(1, int(d / total * unit)) for d in draws]          # no zero probabilities
    floors[floors.index(max(floors))] += unit - sum(floors)          # the largest absorbs the rounding
    return [f / unit for f in floors]


def make_network(seed, n, w, rep):
    """The spec (EvalKit build shape) of one network, plus the facts the sweep reports about it."""
    rng = random.Random(network_seed(seed, n, w, rep))
    arcs = thin_arcs(rng, ktree_arcs(rng, n, w), n)
    names = ["V%d" % (i + 1) for i in range(n)]
    states = [["s%d" % j for j in range(rng.choice(STATES))] for _ in range(n)]
    parents = {i: [] for i in range(n)}
    for u, v in arcs:
        parents[v].append(u)
    nodes = []
    for i in range(n):
        ps = parents[i]
        rows = []
        for config in itertools.product(*[states[p] for p in ps]):
            rows.append({"given": {names[p]: s for p, s in zip(ps, config)}, "p": dirichlet_row(rng, len(states[i]))})
        nodes.append({"name": names[i], "states": states[i], "parents": [names[p] for p in ps], "cpt": rows})
    return {"name": network_id(n, w, rep), "nodes": nodes}, {"n": n, "target_treewidth": w, "rep": rep, "arcs": len(arcs)}


def network_id(n, w, rep):
    return "t1_n%d_w%d_%s" % (n, w, "ab"[rep])


def relations(spec):
    """Parents, ancestors and descendants by node name."""
    parents = {x["name"]: list(x["parents"]) for x in spec["nodes"]}
    children = {name: [] for name in parents}
    for child, ps in parents.items():
        for p in ps:
            children[p].append(child)

    def closure(start, edges):
        seen, stack = set(), list(edges[start])
        while stack:
            x = stack.pop()
            if x not in seen:
                seen.add(x)
                stack.extend(edges[x])
        return seen
    return {"parents": parents, "children": children,
            "ancestors": {x: closure(x, parents) for x in parents},
            "descendants": {x: closure(x, children) for x in parents}}


def draw_query(rng, rel, names, states, kind):
    """One random query of a type, with 1-5 findings, or None when the drawn target cannot have one (no ancestors, no
    descendants, no common child)."""
    target = rng.choice(names)
    if kind == "intercausal":
        common = [c for c in sorted(rel["children"][target]) if len(rel["parents"][c]) > 1]
        if not common:
            return None
        first = rng.choice(common)
        extra = [x for x in names if x not in (target, first)]
        findings = [first] + rng.sample(extra, min(len(extra), rng.randint(0, MAX_FINDINGS - 1)))
    else:
        pool = sorted(rel["ancestors" if kind == "causal" else "descendants"][target])
        findings = rng.sample(pool, min(len(pool), rng.randint(1, MAX_FINDINGS))) if pool else []
    if not findings:
        return None
    return {"type": kind, "target": target, "evidence": {f: rng.choice(states[f]) for f in sorted(findings)}}


def query_width(spec, target, findings):
    """The width of exact inference for one query: the largest number of neighbours a variable has when it is eliminated,
    in min-fill order, on the part of the network the query needs. That part has the target, the findings and their
    ancestors, without the findings themselves and without what they cut off from the target. An upper bound, as min-fill
    is a heuristic. The network's treewidth can be far larger (#2853)."""
    parents = {x["name"]: x["parents"] for x in spec["nodes"]}
    needed, todo = set(), [target, *findings]
    while todo:
        v = todo.pop()
        if v not in needed:
            needed.add(v)
            todo.extend(parents[v])
    near = {v: set() for v in needed if v not in findings}
    for v in needed:
        family = [x for x in [v, *parents[v]] if x not in findings]
        for x in family:
            near[x].update(y for y in family if y != x)
    reached, todo = {target}, [target]
    while todo:
        new = near[todo.pop()] - reached
        reached |= new
        todo.extend(new)
    near = {v: near[v] for v in reached}
    width = 0
    while near:
        v = min(near, key=lambda u: (sum(1 for x in near[u] for y in near[u] if x < y and y not in near[x]), len(near[u]), u))
        width = max(width, len(near[v]))
        for x in near[v]:
            near[x] |= near[v] - {x}
            near[x].discard(v)
        del near[v]
    return width


def is_lookup(spec, rel, query):
    """Whether the answer is one row of the target's table: its parents are all findings, and no descendant is one."""
    found = set(query["evidence"])
    return set(rel["parents"][query["target"]]) <= found and not found & rel["descendants"][query["target"]]


def ranked_queries(seed, spec, rep_key, types):
    """For each entry of `types`, CANDIDATES random queries of that type that are not lookups, the widest first and, at the
    same width, in the order they were drawn. Deterministic: the same seed gives the same lists."""
    rng = random.Random(network_seed(seed, *rep_key) + 7919)
    rel = relations(spec)
    states = {x["name"]: x["states"] for x in spec["nodes"]}
    names = [x["name"] for x in spec["nodes"]]
    widths, ranked = {}, []
    for kind in types:
        drawn, misses = [], 0
        while len(drawn) < CANDIDATES:
            query = draw_query(rng, rel, names, states, kind)
            if query is None:
                misses += 1
                if misses > 100 * CANDIDATES:
                    raise RuntimeError("no %s query in %s" % (kind, spec["name"]))
                continue
            drawn.append(query)
        for query in drawn:
            key = query["target"], *query["evidence"]
            if key not in widths:
                widths[key] = query_width(spec, query["target"], set(query["evidence"]))
            query.update(width=widths[key], findings=len(query["evidence"]))
        ranked.append(sorted((q for q in drawn if not is_lookup(spec, rel, q)), key=lambda q: -q["width"]))
    return ranked


def usable(answer):
    """Whether a question is worth asking: its evidence is possible, and no state of the answer is nearly certain."""
    return answer is not None and abs(sum(answer["p"]) - 1.0) <= 1e-3 and max(answer["p"]) <= NEAR_CERTAIN


def choose_queries(ranked, ask):
    """The first usable candidate of each list, and none twice, with its answer. `ask` gives UnBBayes's answers to a list
    of queries; it is asked in batches, because each call starts Java."""
    chosen = []
    batches = [candidates[:BATCH] for candidates in ranked]
    answers = iter(ask([q for batch in batches for q in batch]))
    for candidates, batch in zip(ranked, batches):
        known = [next(answers) for _ in batch]
        for i, query in enumerate(candidates):
            answer = known[i] if i < len(known) else ask([query])[0]
            taken = any((query["target"], query["evidence"]) == (c["target"], c["evidence"]) for c, _ in chosen)
            if usable(answer) and not taken:
                chosen.append((query, answer))
                break
        else:
            raise RuntimeError("no usable query among %d candidates" % len(candidates))
    return chosen


def sweep_cells():
    return [(n, w, rep) for n in SIZES for w in WIDTHS for rep in range(NETWORKS_PER_CELL)]


def query_types_for(index):
    """The type of each of a network's queries, block by block: the stream cycles over the 210 of a block, so each type gets
    70 in each. The queries of the first block don't depend on the second, because they are drawn first."""
    block = len(sweep_cells()) * QUERIES_PER_NETWORK
    return [QUERY_TYPES[(b * block + index * QUERIES_PER_NETWORK + j) % len(QUERY_TYPES)]
            for b in range(BLOCKS) for j in range(QUERIES_PER_NETWORK)]


# ---------------------------------------------------------------- files and engines

def classpath():
    """EvalKit's class path: UNBBAYES_EVAL_CLASSPATH, else the build in this checkout plus the Learning jar."""
    given = os.environ.get("UNBBAYES_EVAL_CLASSPATH")
    if given:
        return given
    sys.path.insert(0, EVAL)
    import run_eval
    if not os.path.isdir(os.path.join(REPO, "mcp", "target", "lib")):
        raise RuntimeError("no class path for EvalKit: build mcp/ or set UNBBAYES_EVAL_CLASSPATH")
    return run_eval.CLASSPATH


KIT_TIMEOUT = 3600              # seconds for one EvalKit command


def kit(*args):
    """Runs an EvalKit command and returns its JSON result (the last line of stdout)."""
    env = dict(os.environ, JAVA_TOOL_OPTIONS="-Djava.awt.headless=true -Dapple.awt.UIElement=true")
    try:
        out = subprocess.run(["java", "-cp", classpath(), os.path.join(EVAL, "EvalKit.java")] + [str(a) for a in args],
                             capture_output=True, text=True, env=env, timeout=KIT_TIMEOUT)
    except subprocess.TimeoutExpired:
        raise RuntimeError("EvalKit %s gave no answer in %d s" % (args[0], KIT_TIMEOUT)) from None
    if out.returncode != 0:
        raise RuntimeError("EvalKit %s failed: %s" % (args[0], out.stderr[-2000:]))
    return json.loads(out.stdout.strip().splitlines()[-1])


def bif_text(spec):
    """The network in BIF, for pgmpy and for the reproducibility package (rows: first parent slowest)."""
    lines = ["network %s { }" % spec["name"]]
    for x in spec["nodes"]:
        lines.append("variable %s { type discrete [ %d ] { %s }; }" % (x["name"], len(x["states"]), ", ".join(x["states"])))
    for x in spec["nodes"]:
        head = x["name"] + (" | " + ", ".join(x["parents"]) if x["parents"] else "")
        lines.append("probability ( %s ) {" % head)
        for row in x["cpt"]:
            ps = ", ".join("%.6f" % v for v in row["p"])
            if x["parents"]:
                lines.append("  ( %s ) %s;" % (", ".join(row["given"][p] for p in x["parents"]), ps))
            else:
                lines.append("  table %s;" % ps)
        lines.append("}")
    return "\n".join(lines) + "\n"


def generate(out, seed=SEED, cells=None, log=print):
    """Writes the networks (.net, BIF, spec), the queries with UnBBayes's answers, and manifest.json."""
    os.makedirs(out, exist_ok=True)
    cells = cells or sweep_cells()
    manifest = {"task": "T1", "seed": seed, "max_parents": MAX_PARENTS, "delete_fraction": DELETE_FRACTION,
                "candidates": CANDIDATES,
                "networks": [], "queries": []}
    for index, (n, w, rep) in enumerate(cells):
        spec, facts = make_network(seed, n, w, rep)
        name = spec["name"]
        with open(os.path.join(out, name + ".spec.json"), "w") as f:
            json.dump(spec, f)
        with open(os.path.join(out, name + ".bif"), "w") as f:
            f.write(bif_text(spec))
        net = os.path.join(out, name + ".net")
        kit("build", os.path.join(out, name + ".spec.json"), net)
        width = kit("treewidth", net)
        facts.update(id=name, treewidth=width["treewidth"], max_clique_states=width["max_clique_states"],
                     cliques=width["cliques"])
        manifest["networks"].append(facts)
        ranked = ranked_queries(seed, spec, (n, w, rep), query_types_for(index))
        queries = choose_queries(ranked, lambda asked: kit_queries(out, name, net, asked))
        for j, (q, a) in enumerate(queries):
            q.update(id="%s_q%d" % (name, j + 1), network=name, block=1 + j // QUERIES_PER_NETWORK, truth=a["p"], states=a["states"])
            manifest["queries"].append(q)
        log("%s: treewidth %d (target %d), %d arcs, %d queries" % (name, width["treewidth"], w, facts["arcs"], len(queries)))
    with open(os.path.join(out, "manifest.json"), "w") as f:
        json.dump(manifest, f, indent=1)
    return manifest


def kit_queries(out, name, net, queries):
    path = os.path.join(out, name + ".queries-request.json")
    with open(path, "w") as f:
        json.dump([{"target": q["target"], "evidence": q["evidence"]} for q in queries], f)
    answers = kit("query", net, path)
    os.remove(path)
    return answers


# ---------------------------------------------------------------- the pgmpy cross-check

def pgmpy_answers(bif_path, queries):
    """Exact posteriors from pgmpy for one network read from its BIF file (an independent engine and parser)."""
    from pgmpy.inference import VariableElimination
    from pgmpy.readwrite import BIFReader
    model = BIFReader(bif_path).get_model()
    engine = VariableElimination(model)
    ret = []
    for q in queries:
        result = engine.query([q["target"]], evidence=dict(q["evidence"]), show_progress=False)
        ret.append({"states": [result.state_names[q["target"]][i] for i in range(result.cardinality[0])],
                    "p": [float(x) for x in result.values]})
    return ret


def crosscheck(out, only=None, log=print):
    """Compares every query's UnBBayes answer with pgmpy's. Returns {max_abs_diff, checked, failures}.

    UnBBayes stores CPT values and junction-tree potentials as 32-bit floats, so its answers differ from a
    double-precision engine by about 1e-7, not 1e-9; CROSSCHECK_TOLERANCE says what a pass means here.
    """
    manifest = json.load(open(os.path.join(out, "manifest.json")))
    by_net = {}
    for q in manifest["queries"]:
        if only is None or q["network"] in only:
            by_net.setdefault(q["network"], []).append(q)
    worst, failures, checked = 0.0, [], 0
    for name, queries in by_net.items():
        theirs = pgmpy_answers(os.path.join(out, name + ".bif"), queries)
        for q, a in zip(queries, theirs):
            if a["states"] != q["states"]:
                failures.append({"id": q["id"], "why": "states differ: %s vs %s" % (a["states"], q["states"])})
                continue
            diff = max(abs(x - y) for x, y in zip(a["p"], q["truth"]))
            worst = max(worst, diff)
            checked += 1
            if diff > CROSSCHECK_TOLERANCE:
                failures.append({"id": q["id"], "why": "max abs difference %.3g" % diff})
        log("%s: %d queries, worst so far %.3g" % (name, len(queries), worst))
    return {"checked": checked, "max_abs_diff": worst, "tolerance": CROSSCHECK_TOLERANCE, "failures": failures}


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["generate", "crosscheck"])
    ap.add_argument("--out", required=True)
    ap.add_argument("--seed", type=int, default=SEED)
    ap.add_argument("--only", help="comma-separated network ids (crosscheck)")
    args = ap.parse_args()
    if args.command == "generate":
        generate(args.out, args.seed)
    else:
        report = crosscheck(args.out, set(args.only.split(",")) if args.only else None)
        with open(os.path.join(args.out, "crosscheck.json"), "w") as f:
            json.dump(report, f, indent=1)
        print(json.dumps({k: v for k, v in report.items() if k != "failures"}), "failures:", len(report["failures"]))
        sys.exit(1 if report["failures"] else 0)


if __name__ == "__main__":
    main()
