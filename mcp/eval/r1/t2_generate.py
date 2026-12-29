#!/usr/bin/env python3
"""R1 task T2: natural-language questions with gold mappings (#2563, PREREGISTRATION-R1.md section 5).

T2 reuses the T1 networks with n = 20 and 50 (28 networks, 140 queries) and keeps 100 of the queries. Each node
gets a domain name, a one-line description and domain states from templates; each query is written as a
question; each question has a gold mapping to the variables and states of the renamed network.

    python3 mcp/eval/r1/t2_generate.py generate --out DIR     # writes the renamed networks and t2-questions.json
    python3 mcp/eval/r1/t2_generate.py manifest               # the committed t2-manifest.json, no Java needed

Renaming changes labels only, so a query has the same answer in the T1 network and in its T2 twin; `verify`
asks UnBBayes again on the renamed networks and compares. The checker `check_mapping` scores a mapping a model
produced against the gold one, and names the kind of mistake, as the error taxonomy's `mapping` class needs.
"""
import argparse
import json
import os
import random
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import t1_generate as t1  # noqa: E402

SEED = t1.SEED + 2
QUESTIONS = 100
SIZES = (20, 50)
TYPE_QUOTAS = {"causal": 34, "evidential": 33, "intercausal": 33}      # 100 questions, balanced over the query types
MANIFEST = os.path.join(HERE, "t2-manifest.json")

# Each domain: a context, entities (with a noun phrase), measurable attributes, and events. A node is one of:
#   an event (yes / no):          "there was a leak in the cooling pump"
#   a level (low, [medium,] high) or a quality (poor, fair, good) or a status (normal, abnormal):
#                                  "the pressure of the cooling pump is high"
DOMAINS = [
    {"name": "a bottling plant", "entities": ["cooling pump", "filling valve", "conveyor belt", "capping machine",
                                              "label printer", "boiler", "storage tank", "packing robot",
                                              "water filter", "air compressor", "quality scanner", "mixing vat"],
     "attributes": ["pressure", "temperature", "vibration", "throughput", "power draw", "noise", "wear", "humidity"],
     "events": ["leak", "jam", "overheating", "power cut", "misalignment", "blockage"]},
    {"name": "a hospital ward", "entities": ["blood pressure monitor", "infusion pump", "ventilator", "heart monitor",
                                             "oxygen supply", "night nurse", "ward pharmacy", "bed sensor",
                                             "isolation room", "lab sample", "x-ray unit", "triage desk"],
     "attributes": ["reading", "workload", "flow rate", "battery level", "alert rate", "occupancy", "delay", "accuracy"],
     "events": ["alarm", "shortage", "error", "contamination", "failure", "handover mistake"]},
    {"name": "an online shop", "entities": ["checkout page", "search service", "payment gateway", "image cache",
                                            "recommendation engine", "order database", "mobile app", "email queue",
                                            "login service", "warehouse feed", "ad campaign", "support chat"],
     "attributes": ["latency", "traffic", "error rate", "load", "conversion", "queue length", "memory use", "uptime"],
     "events": ["outage", "timeout", "bug", "overload", "attack", "bad deploy"]},
    {"name": "a vineyard", "entities": ["north slope", "irrigation line", "soil sensor", "grape press",
                                        "cold store", "harvest crew", "weather station", "sprayer",
                                        "trellis", "cellar barrel", "fermentation tank", "tractor"],
     "attributes": ["moisture", "temperature", "yield", "sugar content", "acidity", "pest pressure", "growth", "labour hours"],
     "events": ["frost", "mildew", "breakdown", "hail", "contamination", "delay"]},
]
PLURAL = {"labour hours"}          # attributes that take "are"
LEVEL2 = ("low", "high")
LEVEL3 = ("low", "medium", "high")
QUALITY3 = ("poor", "fair", "good")
STATUS2 = ("normal", "abnormal")
EVENT2 = ("yes", "no")


def node_kind(rng, k):
    if k == 2:
        return rng.choices(["event", "level", "status"], [4, 3, 3])[0]
    return rng.choices(["level", "quality"], [6, 4])[0]


def make_labels(rng, domain, kinds, state_counts):
    """Unique names, noun phrases, states and per-state clauses, one label per node (kinds: event, level, quality,
    status; state_counts: how many states the T1 node has)."""
    measures = [(e, a) for e in domain["entities"] for a in domain["attributes"]]
    events = [(e, ev) for e in domain["entities"] for ev in domain["events"]]
    rng.shuffle(measures)
    rng.shuffle(events)
    labels = []
    for kind, k in zip(kinds, state_counts):
        if kind == "event":
            entity, what = events.pop()
            article = "an" if what[0] in "aeiou" else "a"
            label = {"noun": "whether there was %s %s at the %s" % (article, what, entity), "states": list(EVENT2),
                     "clauses": {"yes": "there was %s %s at the %s" % (article, what, entity),
                                 "no": "there was no %s at the %s" % (what, entity)},
                     "description": "Whether %s %s happened at the %s in %s." % (article, what, entity, domain["name"])}
        else:
            entity, what = measures.pop()
            noun = "the %s of the %s" % (what, entity)
            states = list({"level": LEVEL2 if k == 2 else LEVEL3, "quality": QUALITY3, "status": STATUS2}[kind])
            verb = "are" if what in PLURAL else "is"
            label = {"noun": noun, "states": states, "clauses": {s: "%s %s %s" % (noun, verb, s) for s in states},
                     "description": "The %s of the %s in %s." % (what, entity, domain["name"])}
        label.update(kind=kind, name=re.sub(r"[^A-Za-z0-9]+", "_", "%s %s" % (entity, what)).strip("_"))
        labels.append(label)
    return labels


def twin_spec(spec, labels):
    """The T1 spec with domain names, descriptions and states. Same graph, same tables, same order."""
    rename = {x["name"]: labels[i]["name"] for i, x in enumerate(spec["nodes"])}
    nodes = []
    for i, x in enumerate(spec["nodes"]):
        states = labels[i]["states"]
        mapping = dict(zip(x["states"], states))
        rows = []
        for row in x["cpt"]:
            given = {rename[p]: dict(zip(spec["nodes"][int(p[1:]) - 1]["states"], labels[int(p[1:]) - 1]["states"]))[s]
                     for p, s in row["given"].items()}
            rows.append({"given": given, "p": list(row["p"])})
        nodes.append({"name": labels[i]["name"], "description": labels[i]["description"], "states": states,
                      "parents": [rename[p] for p in x["parents"]], "cpt": rows})
    return {"name": "t2_" + spec["name"][3:], "nodes": nodes}, rename, mapping


def question_text(labels_by_name, gold):
    clauses = [labels_by_name[n]["clauses"][s] for n, s in gold["evidence"].items()]
    target = labels_by_name[gold["target"]]
    if len(clauses) == 1:
        given = clauses[0]
    else:
        given = ", ".join(clauses[:-1]) + " and " + clauses[-1]
    states = target["states"]
    return ("Suppose %s. What is the probability of each state of %s (%s)?"
            % (given, target["noun"], ", ".join(states[:-1]) + " or " + states[-1] if len(states) > 1 else states[0]))


def select_queries(t1_manifest):
    """100 of the 140 T1 queries of the first block on networks with n = 20 and 50, 34 / 33 / 33 over the types, seeded."""
    rng = random.Random(SEED)
    pool = [q for q in t1_manifest["queries"] if q.get("block", 1) == 1 and int(q["network"].split("_")[1][1:]) in SIZES]
    chosen = []
    for kind, quota in TYPE_QUOTAS.items():
        of_kind = sorted((q for q in pool if q["type"] == kind), key=lambda q: q["id"])
        chosen.extend(rng.sample(of_kind, quota))
    return sorted(chosen, key=lambda q: q["id"])


def build_twin(t1_seed, network_id):
    """The T2 twin of one T1 network: its spec, the labels, and the node and state renaming."""
    m = re.match(r"t1_n(\d+)_w(\d+)_([ab])$", network_id)
    n, w, rep = int(m.group(1)), int(m.group(2)), "ab".index(m.group(3))
    spec, _ = t1.make_network(t1_seed, n, w, rep)
    rng = random.Random(t1.network_seed(SEED, n, w, rep))
    domain = DOMAINS[rng.randrange(len(DOMAINS))]
    kinds = [node_kind(rng, len(x["states"])) for x in spec["nodes"]]
    labels = make_labels(rng, domain, kinds, [len(x["states"]) for x in spec["nodes"]])
    assert len({l["name"] for l in labels}) == len(labels), "node names are not unique in " + network_id
    twin, rename, _ = twin_spec(spec, labels)
    state_map = {x["name"]: dict(zip(x["states"], labels[i]["states"])) for i, x in enumerate(spec["nodes"])}
    return spec, twin, labels, rename, state_map, domain


def build_questions(t1_manifest=None):
    """The 100 T2 questions: id, network, text, gold mapping, and the answer (copied from T1: same numbers)."""
    if t1_manifest is None:
        with open(os.path.join(HERE, "t1-manifest.json")) as f:
            t1_manifest = json.load(f)
    twins, questions = {}, []
    for q in select_queries(t1_manifest):
        net = q["network"]
        if net not in twins:
            twins[net] = build_twin(t1_manifest["seed"], net)
        spec, twin, labels, rename, state_map, domain = twins[net]
        by_name = {l["name"]: l for l in labels}
        gold = {"target": rename[q["target"]],
                "evidence": {rename[n]: state_map[n][s] for n, s in q["evidence"].items()}}
        questions.append({"id": "t2_" + q["id"][3:], "t1_id": q["id"], "network": twin["name"], "t1_network": net,
                          "domain": domain["name"], "type": q["type"], "text": question_text(by_name, gold),
                          "gold": gold, "width": q["width"], "findings": q["findings"], "states": by_name[gold["target"]]["states"], "truth": q["truth"]})
    return questions, twins


def write_manifest(path=MANIFEST):
    questions, twins = build_questions()
    with open(path, "w") as f:
        json.dump({"task": "T2", "seed": SEED, "questions": questions}, f, indent=1)
    return questions


def generate(out, only=None, log=print):
    """Writes the renamed networks (.net, BIF, spec) that the questions use, and t2-questions.json.
    only: T1 network ids to keep (tests); all of them by default."""
    os.makedirs(out, exist_ok=True)
    questions, twins = build_questions()
    if only is not None:
        questions = [q for q in questions if q["t1_network"] in only]
    for net in sorted({q["t1_network"] for q in questions}):
        twin = twins[net][1]
        spec_path = os.path.join(out, twin["name"] + ".spec.json")
        with open(spec_path, "w") as f:
            json.dump(twin, f)
        with open(os.path.join(out, twin["name"] + ".bif"), "w") as f:
            f.write(t1.bif_text(twin))
        t1.kit("build", spec_path, os.path.join(out, twin["name"] + ".net"))
        log("%s: %d nodes" % (twin["name"], len(twin["nodes"])))
    with open(os.path.join(out, "t2-questions.json"), "w") as f:
        json.dump({"task": "T2", "seed": SEED, "questions": questions}, f, indent=1)
    return questions


def verify(out, log=print):
    """Asks UnBBayes again, on the renamed networks, with the gold mapping: the answers must match the T1 ones."""
    with open(os.path.join(out, "t2-questions.json")) as f:
        questions = json.load(f)["questions"]
    worst = 0.0
    by_net = {}
    for q in questions:
        by_net.setdefault(q["network"], []).append(q)
    for net, qs in by_net.items():
        request = os.path.join(out, net + ".verify.json")
        with open(request, "w") as f:
            json.dump([{"target": q["gold"]["target"], "evidence": q["gold"]["evidence"]} for q in qs], f)
        answers = t1.kit("query", os.path.join(out, net + ".net"), request)
        os.remove(request)
        for q, a in zip(qs, answers):
            if a["states"] != q["states"]:
                raise AssertionError("%s: states %s vs %s" % (q["id"], a["states"], q["states"]))
            worst = max(worst, max(abs(x - y) for x, y in zip(a["p"], q["truth"])))
    log("verified %d questions, worst difference %.3g" % (len(questions), worst))
    return worst


# ---------------------------------------------------------------- the checker

def check_mapping(question, mapping):
    """Scores a mapping {target, evidence: {node: state}} against the question's gold mapping.

    Names and states match case-insensitively, ignoring spaces and underscores. Returns:
      exact: the whole mapping is right;
      target_ok, evidence_recall and evidence_precision (over nodes), state_accuracy (over the right nodes);
      kind: "exact", or the first of "unreadable", "wrong_target", "wrong_node" (a gold finding missing or an extra
            one given), "wrong_state" (right node, wrong state): the `mapping` mistakes of the error taxonomy.
    """
    def norm(x):
        return re.sub(r"[\s_]+", "", str(x)).lower()
    gold = question["gold"]
    if not isinstance(mapping, dict) or not isinstance(mapping.get("evidence"), dict) or "target" not in mapping:
        return {"exact": False, "target_ok": False, "evidence_recall": 0.0, "evidence_precision": 0.0,
                "state_accuracy": 0.0, "kind": "unreadable"}
    gold_ev = {norm(n): norm(s) for n, s in gold["evidence"].items()}
    got_ev = {norm(n): norm(s) for n, s in mapping["evidence"].items()}
    target_ok = norm(mapping["target"]) == norm(gold["target"])
    right_nodes = set(gold_ev) & set(got_ev)
    recall = len(right_nodes) / len(gold_ev)
    precision = len(right_nodes) / len(got_ev) if got_ev else 0.0
    state_ok = sum(1 for n in right_nodes if gold_ev[n] == got_ev[n])
    accuracy = state_ok / len(right_nodes) if right_nodes else 0.0
    if not target_ok:
        kind = "wrong_target"
    elif right_nodes != set(gold_ev) or set(got_ev) != set(gold_ev):
        kind = "wrong_node"
    elif state_ok != len(right_nodes):
        kind = "wrong_state"
    else:
        kind = "exact"
    return {"exact": kind == "exact", "target_ok": target_ok, "evidence_recall": recall,
            "evidence_precision": precision, "state_accuracy": accuracy, "kind": kind}


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["generate", "verify", "manifest"])
    ap.add_argument("--out")
    args = ap.parse_args()
    if args.command == "manifest":
        write_manifest()
    elif args.command == "generate":
        generate(args.out)
    else:
        verify(args.out)


if __name__ == "__main__":
    main()
