"""R1 task T3: the two arms that rebuild a network from knowledge (#2853, PREREGISTRATION-R1.md section 5).

    result = run(arm, item, model, workdir)         # an arms.ArmResult; result.answer has one vector per query
    score(result, item)

One run is one reply about one version of a network, scored on its eight queries:
- `no-tools`: the model estimates the eight answers itself (the pilot's `direct` prompt);
- `knowledge`: the model writes the network as a JSON spec, UnBBayes builds it through the MCP server and answers the
  queries (the pilot's `knowledge` prompt). The variables and states are the true ones; the model chooses arcs and
  numbers. As in the pilot, an arc that would close a cycle is dropped and a missing table row becomes uniform; each
  is counted in `build_issues`.
Neither arm sees the network's arcs or numbers: the prompt has names, descriptions and states only. So the random and the
plausible twin, which differ from their original in the numbers alone, have the original's prompt, in both arms. They are
not asked: the original's reply is also scored on their answers (`twins`).
"""
import json
import os
import re
import time
from dataclasses import dataclass, field

import arms
import run_eval
import t1_generate as t1
import t3_generate as t3

ARMS = ("no-tools", "knowledge")
SAME_PROMPT = ("random", "plausible")       # the versions that only the numbers tell from the original


@dataclass
class T3Item:
    """One version of one network: its spec and file, the eight queries with UnBBayes's answers, and the answers of
    the original's same queries (None for the original itself and for the never-seen baselines)."""
    id: str
    spec: dict
    net: str
    queries: list
    network: str
    version: str
    original_truths: list = None
    twins: dict = field(default_factory=dict)      # of an original: {version: UnBBayes's answers} for SAME_PROMPT


@dataclass
class T3Result(arms.ArmResult):
    build_issues: list = field(default_factory=list)
    structure: dict = None                  # EvalKit compare: shd, precision and recall of the arcs


def items(manifest, folder):
    """Every T3 item that is asked, from the committed manifest, with its files in `folder`. A version in SAME_PROMPT is no item of
    its own: its answers go with the original's item, after a check that its prompts are the original's."""
    def item(entry, network, version, original=None):
        base = os.path.join(folder, entry["id"])
        with open(base + ".spec.json") as f:
            spec = json.load(f)
        return T3Item(entry["id"], spec, base + ".net", entry["queries"], network, version, original)
    out = []
    for name, network in manifest["networks"].items():
        truths = [q["truth"] for q in network["versions"]["original"]["queries"]]
        made = {version: item(entry, name, version, None if version == "original" else truths)
                for version, entry in network["versions"].items()}
        for version in SAME_PROMPT:
            twin = made.pop(version)
            if prompts(twin) != prompts(made["original"]):
                raise ValueError("%s has another prompt than its original, so one reply cannot stand for both" % twin.id)
            made["original"].twins[version] = [q["truth"] for q in twin.queries]
        out.extend(made.values())
    out.extend(item(entry, name, "never-seen") for name, entry in manifest["baselines"].items())
    return out


def item_ids(manifest):
    """The ids of items(), without the files."""
    return ([entry["id"] for network in manifest["networks"].values() for version, entry in network["versions"].items()
             if version not in SAME_PROMPT] + [entry["id"] for entry in manifest["baselines"].values()])


def version_of(item_id):
    """The version of a T3 item by its id: t3_<network>_<version>, or t3_<network> for the never-seen networks."""
    last = item_id.rsplit("_", 1)[-1]
    return last if last in t3.SAME_ANSWERS + SAME_PROMPT else "never-seen"


def prompts(item):
    """{arm: the prompt of this item}."""
    return {"no-tools": run_eval.build_prompt({"desc": item.spec, "queries": item.queries}, "direct"),
            "knowledge": run_eval.build_prompt({"desc": item.spec}, "knowledge")}


def read_answers(text, queries):
    """One vector per query (None where it cannot be read) from the last JSON list of {"p": ...} objects in the reply.
    The pilot took the last list of any kind, which is an inner one when the probabilities are written as a list."""
    decoder, found = json.JSONDecoder(), None
    for m in re.finditer(r"\[", text):
        try:
            value, _ = decoder.raw_decode(text[m.start():])
        except (ValueError, RecursionError):
            continue
        if value and all(isinstance(v, dict) for v in value) and any("p" in v for v in value):
            found = value
    if found is None:
        return None
    return [run_eval.answer_vector(found[i], q["states"]) if i < len(found) else None for i, q in enumerate(queries)]


def clean_spec(spec):
    """The model's spec with everything of the wrong type taken out, so that a malformed spec is scored, not a crash."""
    nodes = []
    for n in spec["nodes"] if isinstance(spec.get("nodes"), list) else []:
        if not isinstance(n, dict) or not isinstance(n.get("name"), str):
            continue
        parents = n.get("parents") if isinstance(n.get("parents"), list) else []
        rows = n.get("cpt") if isinstance(n.get("cpt"), list) else []
        nodes.append({"name": n["name"], "parents": [p for p in parents if isinstance(p, str)],
                      "cpt": [{"given": r["given"] if isinstance(r.get("given"), dict) else {}, "p": r.get("p")}
                              for r in rows if isinstance(r, dict)]})
    return {"nodes": nodes}


def no_tools(item, model, result):
    prompt = prompts(item)["no-tools"]
    result.transcript.append({"role": "user", "text": prompt})
    result.text = arms.Arm.ask(model, [{"role": "user", "content": prompt}], result, one_prompt=True).text
    result.answer = read_answers(result.text, item.queries)


def knowledge(item, model, result, workdir, client_factory):
    prompt = prompts(item)["knowledge"]
    result.transcript.append({"role": "user", "text": prompt})
    result.text = arms.Arm.ask(model, [{"role": "user", "content": prompt}], result, one_prompt=True).text
    spec = run_eval.last_json(result.text, "nodes")
    if spec is None or not clean_spec(spec)["nodes"]:
        return
    nodes = run_eval.spec_nodes(clean_spec(spec), item.spec)
    root = os.path.join(workdir, "root")
    os.makedirs(root, exist_ok=True)
    client = client_factory(root)
    try:
        result.build_issues = run_eval.build_network(client, "model", nodes, "model.net")
    except RuntimeError as e:               # UnBBayes refused the model's network (a dead server raises something else)
        result.build_issues = [str(e)[:500]]
        result.failure = "tool"
        return
    finally:
        client.close()
    net = os.path.join(root, "model.net")
    asked = [{"target": q["target"], "evidence": q["evidence"]} for q in item.queries]
    try:
        structure, answers = t1.kit("compare", item.net, net), t3.answers(workdir, net, asked)
    except RuntimeError as e:
        # the model's network, if UnBBayes still answers about ours; else the harness is broken
        try:
            t1.kit("treewidth", item.net)
        except RuntimeError as broken:
            raise arms.ServerGone("EvalKit does not work: %s" % broken)
        result.build_issues = result.build_issues + [str(e)[:500]]
        result.failure = "tool"
        return
    result.structure, result.answer = structure, []
    for q, a in zip(item.queries, answers):
        by_state = dict(zip(a["states"], a["p"])) if t3.possible(a) else None       # impossible under the model's network
        result.answer.append([by_state[s] for s in q["states"]] if by_state else None)


def run(arm, item, model, workdir, client_factory=arms.McpClient):
    if arm not in ARMS:
        raise ValueError("T3 has the arms %s, not %r" % (" and ".join(ARMS), arm))
    os.makedirs(workdir, exist_ok=True)
    result = T3Result(arm=arm, item=item.id)
    start = time.time()
    try:
        if arm == "no-tools":
            no_tools(item, model, result)
        else:
            knowledge(item, model, result, workdir, client_factory)
    except arms.CutShort as cut:
        result.answer, result.failure = None, cut.stop
    result.seconds = time.time() - start
    if result.answer is None and result.failure is None:
        result.failure = "parse"
    return result


def score(result, item):
    """Section 6's T3 measures: the mean over the eight queries of the largest error, and exact recall (all within
    0.0005). `matches_original` says, query by query, whether a twin's answer is the original's own: recall.
    `twins` has the same reply scored on the answers of the twins with the same prompt."""
    answers = result.answer or [None] * len(item.queries)
    errors = t3.query_errors(answers, [q["truth"] for q in item.queries])
    out = {**t3.summarize(errors), "errors": [round(e, 6) for e in errors], "answered": sum(a is not None for a in answers)}
    if item.original_truths is not None:
        out["matches_original"] = t3.matches_original(answers, item.original_truths)
    if item.twins:
        out["twins"] = {}
        for version, truths in item.twins.items():
            twin_errors = t3.query_errors(answers, truths)
            out["twins"][version] = {**t3.summarize(twin_errors), "errors": [round(e, 6) for e in twin_errors]}
    if isinstance(result.structure, dict):
        out.update(shd=result.structure["shd"], arc_precision=result.structure["precision"],
                   arc_recall=result.structure["recall"])
    return out
