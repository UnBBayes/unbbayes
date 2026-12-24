#!/usr/bin/env python3
"""Mapping errors of `mcp` read from its trace, without a model (#2853, H4).

    of_run(transcript, question, answer)    # {"mapping": True, False or None, "kind", "matched"}
    describe(rows)                          # its share of mapping errors, and how often the judge agrees

UnBBayes's own results say which target it was asked about and with which evidence, the session's findings included. This compares
that set-up with the question's gold one (t2_generate.check_mapping). It is a description beside the judge's labels, and
decides nothing: it can't see an error in which no query was answered (`mapping` is None).

A run can ask several queries. The one that counts is the one whose probabilities are the run's answer, the closest one if several
are within the tolerance (of equally close ones, the last). If none is, the
answer was changed or made up: then the set-up was right if any query had the gold one, and else the last query counts.
"""
import json

import arms
import t2_generate as t2


def hard(evidence, states=None):
    """The evidence with {"not": s} on a node of two states as the other state: the server takes both forms."""
    out = {}
    for node, finding in evidence.items():
        ruled_out = finding.get("not") if isinstance(finding, dict) and set(finding) == {"not"} else None
        others = [s for s in (states or {}).get(node, ()) if s != ruled_out]
        out[node] = others[0] if ruled_out is not None and len(others) == 1 and len(states[node]) == 2 else finding
    return out


def setups(transcript, states=None):
    """[{target, evidence, p: {state: probability} or None}] of every query that the server answered, in order. `transcript` is the
    runner's: {"messages": [...]}, where a tool message has the server's result as JSON text."""
    found, calls = [], {}
    for m in transcript["messages"]:
        for call in m.get("tool_calls") or []:
            calls[call.get("id")] = call.get("arguments") or {}
        if m["role"] != "tool":
            continue
        result = json.loads(m["content"])
        data = result.get("data") or {}
        if not result.get("ok"):
            continue
        if m["name"] == "query":
            asked = [(p["node"], data["evidence"], dict(zip(p["states"], p["probabilities"]))) for p in data["posteriors"]]
        elif m["name"] == "query_scenarios":            # its result doesn't repeat the findings; the call has them
            names = {t["node"]: t["states"] for t in data["targets"]}
            asked = [(p["node"], findings, dict(zip(names[p["node"]], p["probabilities"])))
                     for findings, s in zip(calls.get(m.get("tool_call_id"), {}).get("scenarios") or [], data["scenarios"])
                     for p in s["posteriors"]]
        elif m["name"] == "evidence_impact":            # it gives one state's probability
            asked = [(data["target"], data["evidence"], {data["state"]: data["with"]})]
        else:
            continue
        found.extend({"target": t, "evidence": hard(e, states), "p": p} for t, e, p in asked)
    return found


def distance(p, question, answer):
    """The largest difference between these probabilities and the run's answer, or None if they aren't about the same states. A set-up
    with another target can have the same state names by chance, so only the names say whether the two can be compared."""
    if answer is None or len(answer) != len(question["states"]):
        return None
    given = dict(zip(question["states"], answer))
    if not p or not set(p) <= set(given) or not all(isinstance(given[s], (int, float)) for s in p):
        return None
    return max(abs(given[s] - x) for s, x in p.items())


def of_run(transcript, question, answer, states=None):
    """What the trace says of one run. `kind` is check_mapping's: exact, wrong_target, wrong_node or wrong_state."""
    asked = setups(transcript, states)
    if not asked:
        return {"mapping": None, "kind": "no query was answered", "matched": False}
    kinds = [t2.check_mapping(question, s)["kind"] for s in asked]
    far = [distance(s["p"], question, answer) for s in asked]
    matching = [(d, -i) for i, d in enumerate(far) if d is not None and d <= arms.TOLERANCE]
    kind = kinds[-min(matching)[1]] if matching else "exact" if "exact" in kinds else kinds[-1]
    return {"mapping": kind != "exact", "kind": kind, "matched": bool(matching)}


def describe(rows):
    """[(of_run's result, the judge's class)], one per wrong run: how many the trace can tell, its share of mapping errors,
    and how often the judge says the same (mapping or not)."""
    told = [(r["mapping"], label == "mapping") for r, label in rows if r["mapping"] is not None]
    return {"runs": len(rows), "told_by_the_trace": len(told), "mapping": sum(m for m, _ in told),
            "share": sum(m for m, _ in told) / len(told) if told else None,
            "judge_agrees": sum(m == j for m, j in told) / len(told) if told else None}
