#!/usr/bin/env python3
"""R1 task T4: the long what-if conversations (#2565, PREREGISTRATION-R1.md section 5).

`ads`, `incident` and the two never-seen networks: twelve what-if questions in one conversation, each answer a
single probability, linked by five identities that hold in any single joint distribution (the pilot's design,
run_eval.py). Arms: `no-tools` (the network in the prompt) and `mcp` (the network file in UnBBayes, the harness's own tool loop). The models
come in through arms.ChatModel, so the offline tests use arms.StubModel.

    python3 mcp/eval/r1/t4_conversations.py generate --out DIR      # needs Java; writes the networks
    (the committed t4-manifest.json is its record: the questions and UnBBayes's answers)

Scoring (section 6, H6): each identity is checked at the turn where its last answer arrives, so the residual has a
turn number; `score_conversation` returns the residuals with their turns, the largest, and the mean absolute
error against UnBBayes. An answer that is missing or outside [0, 1] is None, and an identity that needs it has
no residual: a model failure is a gap in the data, counted in `answered`, never a zero. The mixed model of H6
(residual ~ turn x arm + (1 | conversation)) is the analysis's job, not this file's.

The two networks written for R1 (#2854, never_seen.py) bring their own situation, found by code from the writer's story.
"""
import argparse
import json
import os
import sys
import time
from dataclasses import dataclass, field

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import arms  # noqa: E402
import run_eval  # noqa: E402
import t1_generate as t1  # noqa: E402

MANIFEST = os.path.join(HERE, "t4-manifest.json")
TURNS = 12
MAX_ROUNDS = 12                 # tool rounds per turn (the first turn gets more: it opens the network)
FIRST_TURN_ROUNDS = 40

# identity name -> the questions (1-based) it uses; the turn of an identity is the largest of them
IDENTITIES = {
    "total-probability S1": (1, 2, 3, 4),
    "Bayes S1": (1, 2, 3, 5),
    "total-probability S2": (1, 6, 7, 8),
    "total-probability S2 given S1": (3, 9, 10, 11),
    "same question twice": (1, 12),
}
SITUATIONS = run_eval.SITUATIONS
NETWORKS = {"ads": run_eval.ADS_NETWORK, "incident": run_eval.INCIDENT_NETWORK}


def spec_from_tuples(name, rows):
    """A network spec ({name, nodes}) from run_eval's (variable, description, states, parents, rows) tuples."""
    nodes, by = [], {}
    for var, description, states, parents, cpt in rows:
        by[var] = states
        configs = run_eval.configurations([by[p] for p in parents])
        nodes.append({"name": var, "description": description, "states": states, "parents": parents,
                      "cpt": [{"given": dict(zip(parents, c)), "p": row} for c, row in zip(configs, cpt)]})
    return {"name": name, "nodes": nodes}


@dataclass
class Conversation:
    id: str
    spec: dict
    net: str
    situation: dict
    questions: list                 # [{turn, target, state, evidence}]
    truth: list = None              # P(state) per question, from UnBBayes


def questions_for(situation):
    out = []
    for i, (target, state, evidence) in enumerate(run_eval.conversation_questions(situation)):
        out.append({"turn": i + 1, "target": target, "state": state, "evidence": evidence})
    return out


def conversation_for(name, spec, net, situation, truth=None):
    return Conversation(id="t4_" + name, spec=spec, net=net, situation=situation, questions=questions_for(situation),
                        truth=truth)


def truths(net, questions):
    answers = t1.kit("query", net, write_request(net, questions))
    return [a["p"][a["states"].index(q["state"])] for a, q in zip(answers, questions)]


def write_request(net, questions):
    path = net + ".queries.json"
    with open(path, "w") as f:
        json.dump([{"target": q["target"], "evidence": q["evidence"]} for q in questions], f)
    return path


def cases():
    """{name: (spec, situation)} of the four conversations."""
    import never_seen
    out = {name: (spec_from_tuples(name, rows), SITUATIONS[name]) for name, rows in NETWORKS.items()}
    out.update({spec["name"]: (spec, situation) for spec, situation in never_seen.networks()})
    return out


def generate(out, log=print):
    """Writes the networks (spec and .net) and returns the conversations, truths included."""
    os.makedirs(out, exist_ok=True)
    convs = []
    for name, (spec, situation) in cases().items():
        with open(os.path.join(out, "t4_%s.spec.json" % name), "w") as f:
            json.dump(spec, f)
        net = os.path.join(out, "t4_%s.net" % name)
        t1.kit("build", os.path.join(out, "t4_%s.spec.json" % name), net)
        conv = conversation_for(name, spec, net, situation)
        try:
            conv.truth = truths(net, conv.questions)
        finally:
            if os.path.exists(net + ".queries.json"):
                os.remove(net + ".queries.json")
        convs.append(conv)
        log("%s: %d nodes, %d questions" % (name, len(spec["nodes"]), len(conv.questions)))
    return convs


def manifest_of(convs):
    return {"task": "T4", "conversations": {c.id: {"story": c.situation["story"], "nodes": len(c.spec["nodes"]),
                                                  "questions": [dict(q, truth=t) for q, t in zip(c.questions, c.truth)]}
                                          for c in convs}}


# ---------------------------------------------------------------- scoring

def residuals(answers):
    """[{identity, turn, residual}] for the identities whose answers are all present (None answers leave a gap)."""
    if len(answers) != TURNS:
        raise ValueError("a conversation has %d answers, got %d" % (TURNS, len(answers)))
    q = [None] + list(answers)
    formulas = {
        "total-probability S1": lambda: abs(q[1] - (q[3] * q[2] + q[4] * (1 - q[2]))),
        "Bayes S1": lambda: abs(q[3] * q[2] - q[5] * q[1]),
        "total-probability S2": lambda: abs(q[1] - (q[7] * q[6] + q[8] * (1 - q[6]))),
        "total-probability S2 given S1": lambda: abs(q[3] - (q[10] * q[9] + q[11] * (1 - q[9]))),
        "same question twice": lambda: abs(q[12] - q[1]),
    }
    out = []
    for name, used in IDENTITIES.items():
        if all(q[i] is not None for i in used):
            out.append({"identity": name, "turn": max(used), "residual": formulas[name]()})
    return out


def score_conversation(answers, truth):
    res = residuals(answers)
    errors = [abs(a - t) for a, t in zip(answers, truth) if a is not None]
    return {"residuals": res, "max_residual": max((r["residual"] for r in res), default=None),
            "answered": sum(a is not None for a in answers),
            "mean_abs_error": sum(errors) / len(errors) if errors else None}


def read_probability(text):
    """The last {"p": <number>} of a reply, if it lies in [0, 1]; else None."""
    obj = run_eval.last_json(text, "p")
    if obj is None or isinstance(obj["p"], (dict, list, bool)):
        return None
    try:
        p = float(obj["p"])
    except (TypeError, ValueError, OverflowError):
        return None
    return p if 0 <= p <= 1 else None


# ---------------------------------------------------------------- running a conversation

def opening(conv, arm):
    story = conv.situation["story"]
    if arm == "no-tools":
        ctx = ("Here is a Bayesian network for this situation (every conditional probability table is given):\n\n"
               "%s\n\nWork the answers out yourself; do not write code." % run_eval.net_text(conv.spec))
    else:
        ctx = ("A Bayesian network for this situation is in the file %s, available in UnBBayes. Use the UnBBayes "
               "tools for the answers." % os.path.basename(conv.net))
    return "%s I will ask you a series of what-if questions about it, one at a time.\n\n%s\n\n" % (story, ctx)


@dataclass
class ConversationResult:
    arm: str
    conversation: str
    answers: list
    truth: list
    score: dict
    tool_calls: int = 0
    input_tokens: int = 0
    output_tokens: int = 0
    seconds: float = 0.0
    transcript: list = field(default_factory=list)


def run_conversation(arm, conv, model, workdir, client_factory=arms.McpClient):
    """Twelve turns in one conversation. `arm` is "no-tools" or "mcp"; the model keeps the whole history."""
    if arm not in ("no-tools", "mcp"):
        raise ValueError("T4 has the arms no-tools and mcp, not %r" % arm)
    os.makedirs(workdir, exist_ok=True)
    start = time.time()
    result = ConversationResult(arm=arm, conversation=conv.id, answers=[], truth=conv.truth, score=None)
    client, tools = None, None
    if arm == "mcp":
        import shutil
        root = os.path.join(workdir, "root")
        os.makedirs(root, exist_ok=True)
        shutil.copy(conv.net, os.path.join(root, os.path.basename(conv.net)))
        client = client_factory(root)
        tools = [{"type": "function", "function": {"name": t["name"], "description": t.get("description", ""),
                                                   "parameters": t["inputSchema"]}} for t in client.tools()]
    messages = []
    try:
        for q in conv.questions:
            ev = ", ".join("%s = %s" % kv for kv in q["evidence"].items())
            lead = "Question %d. " % q["turn"] if q["turn"] > 1 else ""
            if q["turn"] == TURNS:
                lead = "Question 12. Back to where we started, with only the first observation. "
            prompt = ('%sSuppose we know only: %s. What is the probability that %s = %s? End your reply with a JSON '
                      'object {"p": <probability>}.' % (lead, ev, q["target"], q["state"]))
            if q["turn"] == 1:
                prompt = opening(conv, arm) + prompt
            messages.append({"role": "user", "content": prompt})
            result.transcript.append({"role": "user", "turn": q["turn"], "text": prompt})
            text = ""
            for _ in range(FIRST_TURN_ROUNDS if q["turn"] == 1 else MAX_ROUNDS):
                reply = model.chat(messages, tools)
                result.input_tokens += reply.input_tokens
                result.output_tokens += reply.output_tokens
                messages.append({"role": "assistant", "content": reply.text, "tool_calls": reply.tool_calls,
                                 "raw": reply.raw})
                result.transcript.append({"role": "assistant", "turn": q["turn"], "text": reply.text,
                                          "tool_calls": reply.tool_calls})
                text = reply.text
                if reply.stop != "stop":            # cut short: whatever it holds is not an answer (deviations log)
                    text = ""
                    break
                if not reply.tool_calls:
                    break
                for call in reply.tool_calls:
                    result.tool_calls += 1
                    allowed = {t["function"]["name"] for t in tools or ()}     # no-tools: a call the model made up
                    if call["name"] not in allowed:
                        out = {"ok": False, "error": {"message": "no such tool: %s" % call["name"]}}
                    else:
                        try:
                            out = client.call(call["name"], call.get("arguments") or {})
                        except arms.ServerGone:
                            raise
                        except Exception as e:
                            out = {"ok": False, "error": {"message": str(e)}}
                    messages.append({"role": "tool", "tool_call_id": call.get("id"), "name": call["name"],
                                     "content": json.dumps(out)})
            result.answers.append(read_probability(text))
    finally:
        if client is not None:
            client.close()
    result.seconds = time.time() - start
    result.score = score_conversation(result.answers, conv.truth)
    return result


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["generate"])
    ap.add_argument("--out", required=True)
    args = ap.parse_args()
    convs = generate(args.out)
    with open(os.path.join(args.out, "t4-manifest.json"), "w") as f:
        json.dump(manifest_of(convs), f, indent=1)


if __name__ == "__main__":
    main()
