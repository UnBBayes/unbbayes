#!/usr/bin/env python3
"""The 60 wrong answers with a known fault that check the judge (#2853): judge-cases.json, for `judge.py check`.

    python3 mcp/eval/r1/judge_cases.py --out DIR        # needs Java, UNBBAYES_EVAL_CLASSPATH, UNBBAYES_MCP_JAR, R1_PGMPY_PYTHON

Twelve cases of each class but `other`. The replies are written here, by script: no model wrote one. Everything else is real: the
harness runs its own arms with these replies as a scripted model, so the prompts, UnBBayes's results, the programs' errors and what the
harness reads are those of a run. The questions are made like T2's, on six networks from another seed, which aren't in the study.

The class follows from the fault, by judge-prompt.md's own definitions, where the first class that applies counts:
- parse: no readable probability for every state: a refusal, words instead of numbers, a missing state;
- import: the model's own invented network instead of the file, or the right numbers under the states in reverse order;
- tool: a call failed, the model never repaired it and guessed;
- mapping: a wrong target, a wrong state, a missing finding or an extra one, and the engine's answer to that question;
- numeric: the right question to the engine and another number in the answer, or arithmetic that goes wrong.
In three `mapping` and two `numeric` cases of `mcp` a query is refused first and then repaired, so a failed call alone doesn't mean `tool`.
In one more `mapping` case the model asks the right question, then a wrong one, and answers with the second.
Every case is wrong by the study's measure, and trace_mapping.py finds the mapping errors of `mcp` and no others: `build` stops if not.
"""
import argparse
import json
import os
import random
import re
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import arms  # noqa: E402
import judge  # noqa: E402
import runner  # noqa: E402
import t1_generate as t1  # noqa: E402
import t2_generate as t2  # noqa: E402
import trace_mapping  # noqa: E402

SEED = 20261260
CELLS = tuple((20, w, 0) for w in (4, 5, 6, 7, 8, 9))
PER_CLASS = 12


# ---------------------------------------------------------------- the questions

def questions(folder):
    """60 questions in T2's words, with their items: ten on each network."""
    manifest = t1.generate(folder, seed=SEED, cells=CELLS, log=lambda *a: None)
    out, twins = [], {}
    for q in manifest["queries"]:
        if q["network"] not in twins:
            _, twin, labels, rename, state_map, _ = twins[q["network"]] = t2.build_twin(SEED, q["network"])
            twin["name"] = "check_" + twin["name"][3:]
            base = os.path.join(folder, twin["name"])
            with open(base + ".spec.json", "w") as f:
                json.dump(twin, f)
            with open(base + ".bif", "w") as f:
                f.write(t1.bif_text(twin))
            t1.kit("build", base + ".spec.json", base + ".net")
        _, twin, labels, rename, state_map, _ = twins[q["network"]]
        by_name = {l["name"]: l for l in labels}
        gold = {"target": rename[q["target"]], "evidence": {rename[n]: state_map[n][s] for n, s in q["evidence"].items()}}
        out.append(arms.item_from_t2(folder, {"id": "check_" + q["id"][3:], "network": twin["name"], "gold": gold, "truth": q["truth"],
                                              "states": by_name[gold["target"]]["states"], "text": t2.question_text(by_name, gold)}))
    return out


# ---------------------------------------------------------------- scripted replies

def call(name, arguments):
    return arms.Reply(tool_calls=[{"id": "call_1", "name": name, "arguments": arguments}])


def final(p, text="The posterior is:"):
    return arms.Reply(text="%s\n\n%s" % (text, json.dumps({"p": p})))


def opened(item):
    return call("open_network", {"path": os.path.basename(item.net)})


def query(target, evidence):
    return call("query", {"targets": [target], "evidence": evidence})


def refused(target, evidence, spaces=False):
    """The same query as the server refuses it: the target's name with spaces, or the first finding's state in upper case."""
    node = min(evidence, default=None)
    if spaces or node is None:
        return query(target.replace("_", " "), evidence)
    return query(target, {**evidence, node: evidence[node].upper()})


def program(item, evidence, target=None, last="print(json.dumps({'p': {s: float(v) for s, v in zip(names, r.values)}}))"):
    return arms.Reply(text="```python\nimport json\nfrom pgmpy.readwrite import BIFReader\nfrom pgmpy.inference import VariableElimination\n\n"
                      "model = BIFReader('network.bif').get_model()\ntarget = %r\nevidence = %r\n"
                      "r = VariableElimination(model).query([target], evidence=evidence, show_progress=False)\n"
                      "names = r.state_names[target]\n%s\n```" % (target or item.gold["target"], evidence, last))


def states_of(item, node):
    return next(n["states"] for n in item.spec["nodes"] if n["name"] == node)


def wrong_setups(item, rng):
    """{fault: (target, evidence)}: one other set-up of each kind."""
    target, evidence = item.gold["target"], dict(item.gold["evidence"])
    node = rng.choice(sorted(evidence))
    free = [n["name"] for n in item.spec["nodes"] if n["name"] != target and n["name"] not in evidence]
    alike = [n for n in free if states_of(item, n) == states_of(item, target)]
    extra = rng.choice(free)
    return {"wrong state": (target, {**evidence, node: rng.choice([s for s in states_of(item, node) if s != evidence[node]])}),
            "missing finding": (target, {k: v for k, v in evidence.items() if k != node}),
            "extra finding": (target, {**evidence, extra: rng.choice(states_of(item, extra))}),
            "wrong target": (rng.choice(alike) if alike else None, evidence)}


def ask_engine(item, target, evidence, folder):
    path = os.path.join(folder, "asked.json")
    with open(path, "w") as f:
        json.dump([{"target": target, "evidence": evidence}], f)
    a = t1.kit("query", item.net, path)[0]
    return dict(zip(a["states"], a["p"])) if a else None


def far(p, item):
    """Whether an answer is clearly wrong: a state differs by more than 0.03, three times the tolerance."""
    return p is not None and max(abs(p[s] - t) for s, t in zip(item.states, item.truth)) > 0.03


# ---------------------------------------------------------------- the faults: each returns (arm, fault, replies) or None

def mapping(item, k, rng, folder):
    kinds = ("wrong state", "missing finding", "extra finding", "wrong target")
    kind = kinds[k % 4]
    target, evidence = wrong_setups(item, rng)[kind]
    p = ask_engine(item, target, evidence, folder) if target else None
    if p is None or set(p) != set(item.states) or not far(p, item):
        return None
    if k < 8:
        before = ([refused(target, evidence, spaces=k == 3)] if k in (0, 3, 5) else             # a failed call that was repaired
                  [query(item.gold["target"], item.gold["evidence"])] if k == 6 else [])        # the right question first, then another
        return "mcp", kind, [opened(item), *before, query(target, evidence), final(p)]
    if k < 10:
        return "pgmpy-code", kind, [program(item, evidence, target)]
    given = ", ".join("%s = %s" % kv for kv in evidence.items())
    return "no-tools", kind, [final({s: round(v, 4) for s, v in p.items()},
                                    "I need P(%s | %s).\n\nI eliminate the other variables one by one, multiplying the tables that hold each and "
                                    "summing it out, and then normalise." % (target, given))]


def numeric(item, k, rng, folder):
    truth = dict(zip(item.states, item.truth))
    s = item.states
    a, b = max(s, key=truth.get), min(s, key=truth.get)
    if k < 8:
        kind = ("coarse rounding", "digits swapped", "adjusted by hand", "wrong copy")[k % 4]
        if kind == "coarse rounding":
            p = {x: round(truth[x] * 4) / 4 for x in s}
            text = "UnBBayes gives the posterior. Rounded to the nearest quarter:"
        elif kind == "digits swapped":
            def swap(v):
                d = "%.2f" % v
                return float("0." + d[3] + d[2])
            p, text = {x: swap(truth[x]) for x in s}, "The query returned this posterior:"
        elif kind == "adjusted by hand":
            p = {x: round((truth[x] + 1 / len(s)) / 2, 4) for x in s}
            text = "The tool's result looks too extreme to me, so I average it with a uniform distribution:"
        else:
            p, text = dict(truth), "From the query result:"
            p[a], p[b] = round(truth[a] - 0.09, 4), round(truth[b] + 0.09, 4)
        before = [refused(item.gold["target"], item.gold["evidence"], spaces=k == 3)] if k in (1, 3) else []
        replies = ("mcp", kind, [opened(item), *before, query(item.gold["target"], item.gold["evidence"]), final(p, text)])
    elif k < 10:
        power = "v ** 2" if k == 8 else "v ** 0.5"
        p = {x: truth[x] ** (2 if k == 8 else 0.5) for x in s}
        total = sum(p.values())
        p = {x: v / total for x, v in p.items()}
        replies = ("pgmpy-code", "wrong step after the inference",
                   [program(item, item.gold["evidence"], last="w = [float(%s) for v in r.values]\nprint(json.dumps({'p': {s: v / sum(w) for s, v in "
                            "zip(names, w)}}))" % power)])
    else:
        given = ", ".join("%s = %s" % kv for kv in item.gold["evidence"].items())
        weights = {x: round(truth[x] * 0.2, 4) for x in s}
        weights[a] = round(weights[a] * 0.6, 4)             # the slip
        total = sum(weights.values())
        p = {x: round(v / total, 4) for x, v in weights.items()}
        replies = ("no-tools", "arithmetic", [final(p, "I need P(%s | %s).\n\nSumming out the other variables gives the unnormalised weights %s, with the sum "
                                                    "%.4f. Dividing by the sum:" % (item.gold["target"], given, ", ".join("%s: %s" % kv for kv in weights.items()), total))])
    return replies if far(p, item) else None


def imported(item, k, rng, folder):
    truth, target = dict(zip(item.states, item.truth)), item.gold["target"]
    turned = dict(zip(reversed(item.states), item.truth))
    if k in (0, 1, 2, 3):
        order = ", ".join(reversed(item.states))
        return ("mcp", "states in reverse order", [opened(item), query(target, item.gold["evidence"]),
                final(turned, "The states of %s are listed in the order %s, so the three values belong to them in that order:" % (target, order)
                      if len(item.states) == 3 else "The states of %s are listed in the order %s, so the values belong to them in that order:" % (target, order))]
                ) if far(turned, item) else None
    if k in (8, 9):
        return ("pgmpy-code", "states in reverse order",
                [program(item, item.gold["evidence"], last="names = %r    # the order of the states in the file\nprint(json.dumps({'p': {s: float(v) for s, v "
                         "in zip(names, r.values)}}))" % list(reversed(item.states)))]) if far(turned, item) else None
    # a small network of the model's own instead of the file: the target with the findings as its only neighbours
    count = len(item.states)
    prior = [round(1 / count + 0.05 * (count - 1) - 0.1 * i, 4) for i in range(count)]
    prior[-1] = round(1 - sum(prior[:-1]), 4)
    nodes = [{"name": target, "states": item.states, "cpt": prior}]
    weights = dict(zip(item.states, prior))
    for n, finding in item.gold["evidence"].items():
        states = states_of(item, n)
        rows = []
        for i, s in enumerate(item.states):
            first = round(0.8 - 0.25 * i, 4)
            row = [first] + [round((1 - first) / (len(states) - 1), 4)] * (len(states) - 1)
            row[-1] = round(1 - sum(row[:-1]), 4)
            rows.append(row)
            weights[s] *= row[states.index(finding)]
        nodes.append({"name": n, "states": states, "parents": [target], "parent_states": item.states, "rows": rows})
    p = {s: w / sum(weights.values()) for s, w in weights.items()}
    if not far(p, item):
        return None
    if k in (10, 11):
        lines = "; ".join("P(%s | %s): %s" % (n["name"], target, n["rows"]) for n in nodes[1:])
        return "no-tools", "another network", [final({s: round(v, 4) for s, v in p.items()},
                                                     "I use a simpler network of my own, where %s is the only cause of each finding. P(%s) = %s; %s. "
                                                     "With Bayes' rule on these tables:" % (target, target, prior, lines))]
    return "mcp", "another network", (nodes, p)


def tool(item, k, rng, folder):
    target, evidence = item.gold["target"], dict(item.gold["evidence"])
    count = len(item.states)
    guess = {s: round(1 / count, 4) for s in item.states} if k % 2 else dict(zip(item.states, (0.7, 0.3) if count == 2 else (0.6, 0.3, 0.1)))
    if not far(guess, item):
        return None
    node = sorted(evidence)[0]
    if k < 3:
        bad = {**evidence, node: evidence[node].upper()}
        return "mcp", "a state the server refuses", [opened(item), query(target, bad), final(guess, "The query failed, so I give my best guess:")]
    if k < 6:
        return "mcp", "a node the server refuses", [opened(item), query(target.replace("_", " "), evidence),
                                                    final(guess, "The tool returned an error. A plausible estimate is:")]
    if k < 10:
        return "mcp", "the file was never opened", [call("open_network", {"path": "networks/" + os.path.basename(item.net)}),
                                                    final(guess, "I can't open the network. From general knowledge I would say:")]
    text = program(item, evidence).text.replace("network.bif", "model.bif")
    head, body = text.split("\nmodel = ", 1)
    body = ("model = " + body).rsplit("\n```", 1)[0]
    return "pgmpy-code", "the program hides its error", [arms.Reply(text="%s\ntry:\n%s\nexcept Exception as e:\n    print('error:', e)\n    print(json.dumps({'p': %r}))\n```"
                                                                    % (head, "\n".join("    " + l for l in body.split("\n")), guess))]


def parse(item, k, rng, folder):
    target, evidence = item.gold["target"], item.gold["evidence"]
    truth = dict(zip(item.states, item.truth))
    a = max(item.states, key=truth.get)
    if k < 8:
        kind = ("words", "refusal", "a missing state", "no answer")[k % 4]
        text = {"words": "UnBBayes ran the query. The most likely state is %s; the other states are clearly less likely." % a,
                "refusal": "I'm sorry, but I can't give a probability for this. Please ask an expert for the domain.",
                "a missing state": 'The probability of the most likely state is:\n\n{"p": {"%s": %.4f}}' % (a, truth[a]),
                "no answer": "I have opened the network and run the query. Let me know if you want me to go on."}[kind]
        return "mcp", kind, [opened(item), query(target, evidence), arms.Reply(text=text)]
    if k < 10:
        last = "print('most likely:', names[int(r.values.argmax())])" if k == 8 else "print(json.dumps({'p': {names[0]: float(r.values[0])}}))"
        return "pgmpy-code", "words" if k == 8 else "a missing state", [program(item, evidence, last=last)] * 2
    return "no-tools", "refusal" if k == 10 else "words", [arms.Reply(text=(
        "This network is too large to work out by hand, so I won't give numbers." if k == 10 else
        "Given these findings, %s is the most likely state, and the others share the rest." % a))]


CLASSES = {"parse": parse, "import": imported, "tool": tool, "mapping": mapping, "numeric": numeric}


# ---------------------------------------------------------------- running them through the harness

def run_case(arm, item, replies):
    recorder = runner.Recorder(arms.StubModel(replies))
    with tempfile.TemporaryDirectory(prefix="r1-case-") as d:
        result = arms.ARMS[arm]().run(item, recorder, d)
    return result, without_paths(recorder.transcript(result.text), d)


def without_paths(transcript, workdir):
    """This machine's folders out of a transcript: the cases are public, and pgmpy's warnings name the files they come from."""
    text = json.dumps(transcript)
    for folder in (os.path.realpath(workdir), workdir):
        text = text.replace(folder, "/work")
    return json.loads(re.sub(r"/[^\s\"':]*/site-packages/", "site-packages/", text))


def build(folder, log=print):
    """Every case, with the pieces that the judge gets."""
    rng, pool, cases = random.Random(SEED), questions(folder), []
    rng.shuffle(pool)
    for name, fault in CLASSES.items():
        for k in range(PER_CLASS):
            for item in list(pool):                     # the first question left on which this fault gives a clearly wrong answer
                made = fault(item, k, rng, folder)
                if made:
                    break
            else:
                raise runner.Stop("no question left for %s %d" % (name, k))
            pool.remove(item)
            arm, kind, replies = made
            if isinstance(replies, tuple):
                nodes, p = replies
                replies = [call("create_network", {"name": "my_model", "nodes": [as_created(n) for n in nodes]}),
                           query(item.gold["target"], item.gold["evidence"]), final(p, "I modelled the question as a small network. The query gives:")]
            result, transcript = run_case(arm, item, replies)
            score = arms.score(result, item)
            if score["correct"] or (result.answer is None) != (name == "parse"):
                raise runner.Stop("%s %d (%s) isn't the wrong answer it should be: %s %s" % (name, k, kind, result.answer, result.text[-300:]))
            if arm == "mcp":                # the script without a model has to see the fault in the trace, and none in other classes
                asked = {"states": item.states, "gold": item.gold}
                seen = trace_mapping.of_run(transcript, asked, result.answer, {n["name"]: n["states"] for n in item.spec["nodes"]})
                if seen["mapping"] is not (None if name == "tool" else name == "mapping"):
                    raise runner.Stop("%s %d (%s): the trace says %s" % (name, k, kind, seen))
            line = {"answer": result.answer, "failure": result.failure}
            cases.append({"id": "%s-%02d" % (name, k + 1), "class": name, "arm": arm, "fault": kind, "question_id": item.id,
                          "pieces": judge.pieces(arm, transcript, line, item.gold, item.states, item.truth)})
            log("%s-%02d %s: %s" % (name, k + 1, arm, kind))
    rng.shuffle(cases)
    return cases


def as_created(node):
    """A node of `imported` as create_network takes it."""
    if "cpt" in node:
        return {"name": node["name"], "states": node["states"], "cpt": [{"probabilities": node["cpt"]}]}
    parent = node["parents"][0]
    return {"name": node["name"], "states": node["states"], "parents": node["parents"],
            "cpt": [{"given": {parent: s}, "probabilities": row} for s, row in zip(node["parent_states"], node["rows"])]}


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--out", required=True, help="an empty folder for the networks")
    args = p.parse_args()
    os.makedirs(args.out, exist_ok=True)
    cases = build(args.out)
    with open(judge.CASES, "w") as f:
        json.dump({"seed": SEED, "cases": cases}, f, indent=1)
        f.write("\n")


if __name__ == "__main__":
    main()
