#!/usr/bin/env python3
"""R1 task T3: the recall twins (#2564, PREREGISTRATION-R1.md section 5).

Asia, Child, Insurance and Alarm, each in five versions:
- original: the published network;
- random twin: every CPT row redrawn at random, as in the pilot (same graph, states and descriptions);
- plausible twin: every table redrawn under the original signs of qualitative influence: wherever a parent has a
  positive or negative influence on its child in the original, the twin's tables have the same sign;
- renamed twin: the original graph and tables, with the variables and descriptions moved to another domain;
- anonymized twin (#2632): the original graph, states and tables, with variables V1 to Vn, numbered in the order the
  network lists them, and no descriptions.

Model-free references (#2632) stand beside every score, so an error can be read against what needs no model:
- uniform: every table uniform, so every answer is 1/k for a target with k states;
- original: the true original's own answers, scored on the version. On a random or plausible twin this is what a
  model that recalls the published network, and ignores the twin, would get.
`matches_original` is the test for recall on a twin: query by query, the model's answer is the original's.

    python3 mcp/eval/r1/t3_generate.py generate --out DIR     # needs Java; Child and Insurance are downloaded
    (the committed t3-manifest.json is its record: the versions, their queries and UnBBayes's answers)

Everything is deterministic from SEED. Nothing here calls a language model.

Qualitative influence, as used here. States are ordered as the network lists them. A parent X has a positive
influence on its child Y when, for every setting of Y's other parents, a higher state of X never moves Y's
distribution to lower states (first-order stochastic dominance: P(Y <= y | x) is non-increasing in x for every y)
and does so strictly somewhere; negative is the reverse; `0` means no influence at all, and `?` means neither
(the influence is not monotone). The plausible twin keeps every `+` and `-`. A `?` or `0` edge is left free (its
table is redrawn with an unconstrained effect), because the preregistration speaks of "the original signs", and
a non-monotone one has no sign to keep.

Choices the preregistration leaves open (deviation-log row): renamed twins keep the original states (the
preregistration moves "the variables and descriptions"); the random twin's rows use the pilot's draw
(weights u^2 + 0.02, normalised) at 4 decimals instead of 3; the 8 queries of a network are chosen on the
original and carried to every twin by name, so the five versions are asked the same questions.
"""
import argparse
import hashlib
import itertools
import json
import math
import os
import random
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
EVAL = os.path.dirname(HERE)
REPO = os.path.dirname(os.path.dirname(EVAL))
sys.path.insert(0, HERE)
sys.path.insert(0, EVAL)
import t1_generate as t1  # noqa: E402

SEED = t1.SEED + 3
NETWORKS = ("asia", "child", "insurance", "alarm")
VERSIONS = ("original", "random", "plausible", "renamed", "anonymized")
SAME_ANSWERS = ("original", "renamed", "anonymized")      # the versions that keep the original tables
QUERIES = 8
NEAR_CERTAIN = 0.995             # a query whose answer exceeds this for any state, under any version, is dropped
DECIMALS = 4
EXACT_RECALL = 0.0005            # section 6: half a unit in the third decimal
MANIFEST = os.path.join(HERE, "t3-manifest.json")
EPS = 1e-9
MAX_TRIES = 200

BNLEARN_URL = "https://www.bnlearn.com/bnrepository/%s/%s.net.gz"
# SHA-256 of the decompressed files, the same ones the pilot used (run_eval.BNLEARN_SHA256)
BNLEARN_SHA256 = {"child": "7baa8ffe6a52154ce4a3e5dbdbdc1202daba1079f2117d2fb536381d3c5e8fa3",
                  "insurance": "c9e3bb9b0a144e784cf6f35b56e2703361b2beedac2b260ec86840c8ded0e651"}

# the domain each network's names move to in its renamed twin: none is the original's field
RENAMED_DOMAIN = {"asia": "a bottling plant", "child": "an online shop", "insurance": "a vineyard", "alarm": "a harbour"}
DOMAIN_WORDS = {
    "a bottling plant": (["cooling pump", "filling valve", "conveyor belt", "capping machine", "label printer",
                          "boiler", "storage tank", "packing robot", "water filter", "air compressor",
                          "quality scanner", "mixing vat"],
                         ["pressure", "temperature", "vibration", "throughput", "power draw", "noise", "wear", "humidity"]),
    "an online shop": (["checkout page", "search service", "payment gateway", "image cache", "recommendation engine",
                        "order database", "mobile app", "email queue", "login service", "warehouse feed",
                        "ad campaign", "support chat"],
                       ["latency", "traffic", "error rate", "load", "conversion", "queue length", "memory use", "uptime"]),
    "a vineyard": (["north slope", "irrigation line", "soil sensor", "grape press", "cold store", "harvest crew",
                    "weather station", "sprayer", "trellis", "cellar barrel", "fermentation tank", "tractor"],
                   ["moisture", "temperature", "yield", "sugar content", "acidity", "pest pressure", "growth", "cost"]),
    "a harbour": (["crane", "tug boat", "customs desk", "fuel quay", "container yard", "pilot station",
                   "ferry berth", "cargo scanner", "tide gauge", "warehouse", "rail siding", "dredger"],
                  ["queue", "wait time", "load", "draft", "fuel stock", "tide", "traffic", "delay", "wind speed",
                   "noise"]),
}


# ---------------------------------------------------------------- qualitative influence

def row_cdf(p):
    out, total = [], 0.0
    for x in p[:-1]:
        total += x
        out.append(total)
    return out


def influences(spec):
    """The sign of every arc: {(parent, child): "+", "-", "0" or "?"}, from the network's own tables."""
    by_name = {x["name"]: x for x in spec["nodes"]}
    signs = {}
    for child in spec["nodes"]:
        parents = child["parents"]
        rows = {tuple(r["given"][p] for p in parents): r["p"] for r in child["cpt"]}
        for i, parent in enumerate(parents):
            others = [by_name[p]["states"] for j, p in enumerate(parents) if j != i]
            pstates = by_name[parent]["states"]
            up = down = strict_up = strict_down = False
            ok_up = ok_down = True
            for rest in itertools.product(*others):
                for a, b in zip(pstates, pstates[1:]):
                    ca = row_cdf(rows[config(parents, i, a, rest)])
                    cb = row_cdf(rows[config(parents, i, b, rest)])
                    for u, v in zip(ca, cb):
                        if v > u + EPS:
                            ok_up = False                    # a higher parent state lowered the child
                        if v < u - EPS:
                            ok_down = False
                        strict_up |= v < u - EPS             # cdf fell: mass moved to higher states
                        strict_down |= v > u + EPS
            if ok_up and ok_down:
                signs[(parent, child["name"])] = "0"
            elif ok_up:
                signs[(parent, child["name"])] = "+"
            elif ok_down:
                signs[(parent, child["name"])] = "-"
            else:
                signs[(parent, child["name"])] = "?"
    return signs


def config(parents, i, state, rest):
    full = list(rest)
    full.insert(i, state)
    return tuple(full)


# ---------------------------------------------------------------- twins

def round_row(weights):
    """Normalises and rounds to DECIMALS decimals that sum to exactly 1, with no zero entry."""
    unit = 10 ** DECIMALS
    total = sum(weights)
    cells = [max(1, int(round(w / total * unit))) for w in weights]
    cells[cells.index(max(cells))] += unit - sum(cells)
    return [c / unit for c in cells]


def random_twin(spec, seed):
    """Every CPT row redrawn as in the pilot (weights u^2 + 0.02); graph, states and descriptions are the original's."""
    rng = random.Random(seed)
    nodes = []
    for x in spec["nodes"]:
        rows = [{"given": dict(r["given"]), "p": round_row([rng.random() ** 2 + 0.02 for _ in x["states"]])}
                for r in x["cpt"]]
        nodes.append({**x, "cpt": rows})
    return {"name": spec["name"] + "_random", "nodes": nodes}


def sigmoid(z):
    return 1.0 / (1.0 + math.exp(-z))


def plausible_node(rng, x, by_name, signs):
    """One node's rows from an ordered-logit model: P(Y <= y | config) = sigmoid(theta_y - score(config)), where each
    parent adds a contribution that rises with its state (a `+` edge), falls (a `-` edge) or is free (`?` or `0`)."""
    k = len(x["states"])
    parents = x["parents"]
    if not parents:
        return [{"given": {}, "p": round_row([rng.random() ** 2 + 0.02 for _ in range(k)])}]
    contrib = []
    for p in parents:
        n = len(by_name[p]["states"])
        sign = signs[(p, x["name"])]
        if sign in ("+", "-"):
            steps = [rng.uniform(0.4, 1.2) for _ in range(n - 1)]
            levels = [0.0]
            for s in steps:
                levels.append(levels[-1] + s)
            contrib.append([(-1 if sign == "-" else 1) * v for v in levels])
        else:
            contrib.append([rng.uniform(-1.0, 1.0) for _ in range(n)])
    span = sum(max(c) - min(c) for c in contrib)
    scale = 1.0 if span <= 5.0 else 5.0 / span                  # keep the cdf away from 0 and 1
    theta = [rng.uniform(-1.0, 0.0)]
    for _ in range(k - 2):
        theta.append(theta[-1] + rng.uniform(0.5, 1.5))
    rows = []
    for combo in itertools.product(*[range(len(by_name[p]["states"])) for p in parents]):
        score = scale * sum(contrib[i][s] for i, s in enumerate(combo))
        cdf = [sigmoid(t - score) for t in theta] + [1.0]
        p = [cdf[0]] + [cdf[j] - cdf[j - 1] for j in range(1, k)]
        rows.append({"given": {parents[i]: by_name[parents[i]]["states"][s] for i, s in enumerate(combo)},
                     "p": round_row(p)})
    return rows


def plausible_twin(spec, seed):
    """Tables redrawn under the original signs of qualitative influence (see the module docstring)."""
    signs = influences(spec)
    by_name = {x["name"]: x for x in spec["nodes"]}
    rng = random.Random(seed)
    nodes = []
    for x in spec["nodes"]:
        wanted = {p: signs[(p, x["name"])] for p in x["parents"] if signs[(p, x["name"])] in ("+", "-")}
        for _ in range(MAX_TRIES):
            rows = plausible_node(rng, x, by_name, signs)
            candidate = {**x, "cpt": rows}
            got = node_signs(candidate, by_name)
            if all(got[p] == s for p, s in wanted.items()):
                break
        else:
            raise RuntimeError("no plausible table for %s after %d tries" % (x["name"], MAX_TRIES))
        nodes.append(candidate)
    return {"name": spec["name"] + "_plausible", "nodes": nodes}


def node_signs(node, by_name):
    """The signs of the arcs into one node (influences() for a single child)."""
    full = influences({"nodes": [{**by_name[p], "parents": [], "cpt": []} for p in node["parents"]] + [node]})
    return {p: full[(p, node["name"])] for p in node["parents"]}


def renamed_twin(spec, domain, seed):
    """The original graph, states and tables with every variable and description moved to `domain`."""
    rng = random.Random(seed)
    entities, attributes = DOMAIN_WORDS[domain]
    combos = [(e, a) for e in entities for a in attributes]
    rng.shuffle(combos)
    if len(combos) < len(spec["nodes"]):
        raise RuntimeError("the %s lexicon has too few names for %d nodes" % (domain, len(spec["nodes"])))
    rename, description = {}, {}
    for x, (entity, attribute) in zip(spec["nodes"], combos):
        rename[x["name"]] = re.sub(r"[^A-Za-z0-9]+", "_", "%s %s" % (entity, attribute)).strip("_")
        description[x["name"]] = "The %s of the %s in %s." % (attribute, entity, domain)
    nodes = []
    for x in spec["nodes"]:
        nodes.append({"name": rename[x["name"]], "description": description[x["name"]], "states": list(x["states"]),
                      "parents": [rename[p] for p in x["parents"]],
                      "cpt": [{"given": {rename[p]: s for p, s in r["given"].items()}, "p": list(r["p"])}
                              for r in x["cpt"]]})
    return {"name": spec["name"] + "_renamed", "nodes": nodes}, rename


def anonymized_twin(spec):
    """The original graph, states and tables with variables V1..Vn, in the listed order, and empty descriptions."""
    rename = {x["name"]: "V%d" % i for i, x in enumerate(spec["nodes"], 1)}
    nodes = [{"name": rename[x["name"]], "description": "", "states": list(x["states"]),
              "parents": [rename[p] for p in x["parents"]],
              "cpt": [{"given": {rename[p]: s for p, s in r["given"].items()}, "p": list(r["p"])} for r in x["cpt"]]}
             for x in spec["nodes"]]
    return {"name": spec["name"] + "_anonymized", "nodes": nodes}, rename


# ---------------------------------------------------------------- model-free references

def query_errors(answers, truths):
    """Per query, the largest absolute difference over the target's states (the pilot's measure); an answer that is
    missing, has the wrong number of states or holds a NaN or an infinity counts as 1.0 (max() alone would skip a NaN)."""
    return [max(abs(x - y) for x, y in zip(a, t)) if a is not None and len(a) == len(t) and all(map(math.isfinite, a)) else 1.0
            for a, t in zip(answers, truths)]


def summarize(errors):
    return {"mean_abs_error": round(math.fsum(errors) / len(errors), 6), "exact_recall": max(errors) <= EXACT_RECALL}


def matches_original(answers, original_truths):
    """Query by query, whether an answer is the original's own (within EXACT_RECALL). A twin result counts as recall
    only when all of them are True (deviations log, #2623)."""
    return [e <= EXACT_RECALL for e in query_errors(answers, original_truths)]


def references(queries, original_truths):
    """The two references scored on one version's queries (its own truths)."""
    truths = [q["truth"] for q in queries]
    uniform = [[1.0 / len(q["states"])] * len(q["states"]) for q in queries]
    out = {}
    for name, answers in (("uniform", uniform), ("original", original_truths)):
        errors = query_errors(answers, truths)
        out[name] = {**summarize(errors), "errors": [round(e, 6) for e in errors]}
    return out


# ---------------------------------------------------------------- queries

def query_candidates(spec, seed, count=120):
    """Random P(target | 1-3 findings) shapes; select_queries keeps the first QUERIES usable under every version."""
    rng = random.Random(seed)
    names = [x["name"] for x in spec["nodes"]]
    states = {x["name"]: x["states"] for x in spec["nodes"]}
    out = []
    for _ in range(count):
        target = rng.choice(names)
        found = rng.sample([n for n in names if n != target], min(len(names) - 1, rng.randint(1, 3)))
        out.append({"target": target, "evidence": {n: rng.choice(states[n]) for n in found}})
    return out


# ---------------------------------------------------------------- sources and files

def source_net(name, work):
    """The published network's .net file: Asia and Alarm from examples/bn/net, Child and Insurance from bnlearn
    (downloaded once into `work`, byte for byte, and checked against the pinned SHA-256)."""
    if name in ("asia", "alarm"):
        return os.path.join(REPO, "examples", "bn", "net", name + ".net")
    path = os.path.join(work, "source-%s.net" % name)
    if not os.path.exists(path):
        import gzip
        import urllib.request
        with urllib.request.urlopen(BNLEARN_URL % (name, name), timeout=60) as resp:
            raw = gzip.decompress(resp.read())
        os.makedirs(work, exist_ok=True)
        with open(path, "wb") as f:
            f.write(raw)
    with open(path, "rb") as f:
        digest = hashlib.sha256(f.read()).hexdigest()
    if digest != BNLEARN_SHA256[name]:
        raise RuntimeError("%s is not bnlearn's published file (SHA-256 %s)" % (path, digest))
    return path


def descriptions(name):
    import run_eval
    return {"alarm": run_eval.ALARM_DESCRIPTIONS, "child": run_eval.CHILD_DESCRIPTIONS,
            "insurance": run_eval.INSURANCE_DESCRIPTIONS}.get(name, {})


def load_original(name, work):
    spec = t1.kit("describe", source_net(name, work), "exact")
    spec["name"] = name
    given = descriptions(name)
    for x in spec["nodes"]:
        x["description"] = given.get(x["name"]) or x.get("description") or x["name"]
    return spec


def make_versions(original, seed=SEED):
    """The versions of one network, and the renaming of each version whose variables have other names."""
    base = seed + sum(map(ord, original["name"]))
    renamed, rename = renamed_twin(original, RENAMED_DOMAIN[original["name"]], base + 3)
    anonymized, numbers = anonymized_twin(original)
    return {"original": original, "random": random_twin(original, base + 1), "plausible": plausible_twin(original, base + 2),
            "renamed": renamed, "anonymized": anonymized}, {"renamed": rename, "anonymized": numbers}


def structure(spec):
    return [(x["name"], tuple(x["states"]), tuple(x["parents"])) for x in spec["nodes"]]


def generate(out, networks=NETWORKS, work=None, log=print):
    """Writes every version as .net and spec, and returns the manifest (versions, queries, UnBBayes's answers)."""
    work = work or os.path.join(out, "source")
    os.makedirs(out, exist_ok=True)
    manifest = {"task": "T3", "seed": SEED, "networks": {}}
    for name in networks:
        original = load_original(name, work)
        versions, renames = make_versions(original)
        paths = {}
        for v, spec in versions.items():
            sp = os.path.join(out, "t3_%s_%s.spec.json" % (name, v))
            with open(sp, "w") as f:
                json.dump(spec, f)
            paths[v] = os.path.join(out, "t3_%s_%s.net" % (name, v))
            t1.kit("build", sp, paths[v])
        candidates = query_candidates(original, SEED + sum(map(ord, name)) + 4)
        per_version = {v: answers(out, paths[v], [rename_query(q, renames.get(v)) for q in candidates]) for v in versions}
        chosen = select_queries(per_version, QUERIES)
        if len(chosen) < QUERIES:
            raise RuntimeError("only %d queries are usable under every version of %s" % (len(chosen), name))
        entry = {"nodes": len(original["nodes"]), "arcs": sum(len(x["parents"]) for x in original["nodes"]),
                 "signs": dict(sorted(count_signs(influences(original)).items())), "versions": {}}
        original_truths = [per_version["original"][i]["p"] for i in chosen]
        for v in versions:
            queries = [{**rename_query(candidates[i], renames.get(v)), "states": per_version[v][i]["states"],
                        "truth": per_version[v][i]["p"]} for i in chosen]
            entry["versions"][v] = {"id": "t3_%s_%s" % (name, v), "queries": queries,
                                    "references": references(queries, original_truths)}
        manifest["networks"][name] = entry
        log("%s: %d nodes, signs %s" % (name, entry["nodes"], entry["signs"]))
    if tuple(networks) == NETWORKS:
        manifest["baselines"] = baselines(out, log)
    with open(os.path.join(out, "t3-manifest.json"), "w") as f:
        json.dump(manifest, f, indent=1)
    return manifest


def baseline_queries(spec, net, out):
    """The eight queries of a never-seen baseline, under the same rule as the four networks', with only one version
    (so fewer than QUERIES when the network has too few usable candidates)."""
    candidates = query_candidates(spec, SEED + sum(map(ord, spec["name"])) + 4)
    got = answers(out, net, candidates)
    return [{**candidates[i], "states": got[i]["states"], "truth": got[i]["p"]}
            for i in select_queries({"original": got}, QUERIES)]


def baselines(out, log=print):
    """The never-seen baselines: `incident` and `ads` (t4_conversations.py) and the two of never_seen.py. No published
    original exists, so there are no twins, and the only model-free reference is the uniform one."""
    import never_seen
    import t4_conversations
    specs = [t4_conversations.spec_from_tuples(n, rows) for n, rows in t4_conversations.NETWORKS.items()]
    specs += [spec for spec, _ in never_seen.networks()]
    entries = {}
    for spec in specs:
        name = spec["name"]
        sp, net = (os.path.join(out, "t3_%s%s" % (name, x)) for x in (".spec.json", ".net"))
        with open(sp, "w") as f:
            json.dump(spec, f)
        t1.kit("build", sp, net)
        queries = baseline_queries(spec, net, out)
        if len(queries) < QUERIES:
            raise RuntimeError("only %d usable queries for %s" % (len(queries), name))
        uniform = references(queries, [q["truth"] for q in queries])["uniform"]
        entries[name] = {"id": "t3_" + name, "nodes": len(spec["nodes"]),
                         "arcs": sum(len(x["parents"]) for x in spec["nodes"]), "queries": queries,
                         "references": {"uniform": uniform}}
        log("%s: %d nodes" % (name, len(spec["nodes"])))
    return entries


def rename_query(query, rename=None):
    """The query as asked of a version: its names are mapped when the version has other names."""
    if not rename:
        return {"target": query["target"], "evidence": dict(query["evidence"])}
    return {"target": rename[query["target"]], "evidence": {rename[n]: s for n, s in query["evidence"].items()}}


def possible(answer):
    """Whether the evidence is possible. UnBBayes answers impossible evidence with null or with zeros, depending on
    where the contradiction is found, so the probabilities must also sum to 1."""
    return answer is not None and abs(sum(answer["p"]) - 1.0) <= 1e-3


def select_queries(per_version, count):
    """Indexes of the first `count` candidates that are usable under EVERY version: the evidence is possible and no
    state of the target has probability above NEAR_CERTAIN."""
    versions = list(per_version.values())
    chosen = []
    for i in range(len(versions[0])):
        if all(possible(v[i]) and max(v[i]["p"]) <= NEAR_CERTAIN for v in versions):
            chosen.append(i)
        if len(chosen) == count:
            break
    return chosen


def count_signs(signs):
    counts = {}
    for s in signs.values():
        counts[s] = counts.get(s, 0) + 1
    return counts


def answers(out, net, queries):
    request = net + ".queries.json"
    with open(request, "w") as f:
        json.dump(queries, f)
    try:
        return t1.kit("query", net, request)
    finally:
        os.remove(request)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["generate"])
    ap.add_argument("--out", required=True)
    ap.add_argument("--networks", default=",".join(NETWORKS))
    args = ap.parse_args()
    generate(args.out, args.networks.split(","))


if __name__ == "__main__":
    main()
