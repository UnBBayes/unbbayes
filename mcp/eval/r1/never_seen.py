#!/usr/bin/env python3
"""R1's two never-seen networks (#2854, PREREGISTRATION-R1.md section 5: T3 and T4).

A model that is not under test writes them, so no model under test has seen them or shares their maker's habits:
`gemma4:12b` (Google), run locally through Ollama, from the fixed prompt in never-seen/prompt.txt (the Research
lead's ruling on #2854). One reply per seed, seeds 1, 2, 3, ... in order, no repair turn. The first two replies that
pass the checks below are used. Nobody chooses them, and every reply is kept in never-seen/replies/ with its verdict.

    python3 never_seen.py write --out DIR        # Ollama and Java; stops at two networks or MAX_SEEDS replies
    python3 never_seen.py verify --out DIR       # Java only: judges the kept replies again, compares never-seen.json
    python3 never_seen.py check FILE --out DIR   # Java only: judges one reply file, writes no record

The checks, all by code (`requirements`, then `usable`):
- the reply is one JSON object (one surrounding ``` fence is taken off, nothing else is repaired);
- every requirement of the prompt that code can check; the lists that need judgement are fixed here, before the run:
  a banned subject is found by its words (BANNED) in the reply's `subject`, and two networks repeat a subject when
  their `subject` texts share a word that is not in COMMON_WORDS;
- UnBBayes builds the network, T3's rule finds eight usable queries, and T4's rule finds a conversation.

A model asked for probabilities writes round ones, and another model could hit those without having seen them. So
`unround` changes every probability slightly with a fixed seed, and T3 and T4 use the changed tables. Both versions
are kept.

T4's conversation (`find_conversation`): the target is an ancestor of the noticed variable, in its first state; the
two findings are other variables with exactly two states. The combinations are tried in an order shuffled with a
fixed seed; the first is taken where all 12 true answers are in [0.02, 0.98] and each finding, in the state the
questions name first, moves the target's probability by at least 0.05.
"""
import argparse
import datetime
import hashlib
import itertools
import json
import math
import os
import random
import re
import sys
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import t1_generate as t1  # noqa: E402
import t3_generate as t3  # noqa: E402
import t4_conversations as t4  # noqa: E402

FOLDER = os.path.join(HERE, "never-seen")
PROMPT = os.path.join(FOLDER, "prompt.txt")
PROMPT_SHA256 = "fc3c6816c09a6304939bfddb3092b5af937ea8e2c46365b81f48ccd6f3dae506"
REPLIES = os.path.join(FOLDER, "replies")
RECORD = os.path.join(FOLDER, "never-seen.json")

MODEL = "gemma4:12b"
MODEL_DIGEST = "c7597fc90b86aff6965317f37dd5465402284e26382d9b4bf2dfe3ef1491f4b6"
OPTIONS = {"temperature": 1, "top_p": 0.95, "top_k": 64, "num_predict": 16384, "num_ctx": 32768}
OLLAMA = "http://127.0.0.1:11434"
NAMES = ("new_a", "new_b")                  # the networks, in the order they were accepted
MAX_SEEDS = 30
SEED = t1.SEED + 5
NOISE = 0.15                                # standard deviation of the log factor in unround
LOW, HIGH, MOVE = 0.02, 0.98, 0.05          # T4's bounds on the true answers

# words that put a subject on the prompt's banned list (matched at the start of a word, lower case)
BANNED = ("medic", "health", "patient", "disease", "clinic", "hospital", "doctor", "illness", "insur", "car", "cars",
          "vehicle", "automobile", "automotive", "advert", "marketing", "computer", "server", "software", "network outage",
          "online shop", "online store", "e-commerce", "ecommerce", "factory", "factories", "manufactur", "bottling",
          "vineyard", "winery", "wine", "harbour", "harbor", "port", "weather", "forecast", "burglar", "burglary", "sprinkler",
          "student", "grade", "grades", "exam")
WHOLE_WORDS = ("car", "port", "wine", "grade", "exam", "server")          # these match only as whole words
# words that say nothing about the subject itself
COMMON_WORDS = frozenset("""a an and are at by for from how in into is it its of on or that the this to what when where which
    who why with about analysis analyzing assessing assessment based cause causes check checking common daily determining
    detecting detection diagnosing diagnosis diagnostic everyday evaluating evaluation failure failures fault faults finding
    home house household identifying inspection investigating investigation issue issues local maintenance management
    monitoring network partial practical problem problems reason reasons sign signs situation small source state status
    system systems troubleshooting unexpected unusual""".split())


# ---------------------------------------------------------------- the requirements

def parse_reply(text):
    """(object, None) or (None, reason). One surrounding code fence is taken off; nothing else is repaired."""
    body = text.strip()
    if not body:
        return None, "an empty reply"
    fence = re.fullmatch(r"```[a-zA-Z]*\n(.*?)\n?```", body, re.S)
    if fence:
        body = fence.group(1)
    try:
        obj = json.loads(body)
    except ValueError as e:
        return None, "not one JSON object: %s" % e
    if not isinstance(obj, dict):
        return None, "not a JSON object"
    return obj, None


def plain(text):
    """Lower case, with CamelCase and underscores taken apart ("CarRepair" is "car repair")."""
    return re.sub(r"(?<=[a-z])(?=[A-Z])|_", " ", text).lower()


def words(text):
    return re.findall(r"[a-z]+", plain(text))


def banned_word(subject):
    text = plain(subject)
    for w in BANNED:
        if re.search(r"\b%s%s" % (re.escape(w), r"\b" if w in WHOLE_WORDS else ""), text):
            return w
    return None


def subject_words(subject):
    """The content words of a subject, without a plural s."""
    return {w[:-1] if w.endswith("s") and not w.endswith("ss") else w for w in words(subject)
            if w not in COMMON_WORDS and len(w) > 2}


def is_number(x):
    return isinstance(x, (int, float)) and not isinstance(x, bool) and math.isfinite(x)


def requirements(obj):
    """The requirements of the prompt that this reply breaks (an empty list when it keeps them all). When the shape is
    wrong, the checks that need it are left out."""
    bad = []
    subject, story, noticed, nodes = (obj.get(k) for k in ("subject", "story", "noticed", "nodes"))
    if not isinstance(subject, str) or not subject.strip():
        bad.append("no subject")
    elif banned_word(subject):
        bad.append("banned subject (%s)" % banned_word(subject))
    if not isinstance(story, str) or not story.strip():
        bad.append("no story")
    else:
        if re.search(r"\d", story):
            bad.append("the story has a number")
        if len(re.findall(r"[.!?]+(?=\s|$|[\"')])", story.strip())) not in (1, 2):
            bad.append("the story is not one or two sentences")
    if not isinstance(nodes, list) or not all(isinstance(n, dict) for n in nodes) or not nodes:
        return bad + ["no list of nodes"]
    for n in nodes:                                    # the shape first: the later checks rely on it
        name = n.get("name")
        if not isinstance(name, str) or not re.fullmatch(r"[A-Z][A-Za-z]*", name):
            bad.append("variable name %r is not CamelCase letters" % (name,))
        if not isinstance(n.get("description"), str) or not n["description"].strip() or "\n" in n["description"].strip():
            bad.append("%s has no one-line description" % name)
        for key in ("states", "parents", "cpt"):
            if not isinstance(n.get(key), list):
                bad.append("%s has no list of %s" % (name, key))
    names = [n.get("name") for n in nodes]
    if any("has no list" in b or "variable name" in b for b in bad):
        return bad
    if len(set(names)) != len(names):
        return bad + ["two variables have the same name"]
    by = {n["name"]: n for n in nodes}
    if not 12 <= len(nodes) <= 14:
        bad.append("%d variables, not 12 to 14" % len(nodes))
    for n in nodes:
        states, parents = n["states"], n["parents"]
        if len(states) not in (2, 3):
            bad.append("%s has %d states" % (n["name"], len(states)))
        if not all(isinstance(s, str) and re.fullmatch(r"[a-z]+(?:[-_][a-z]+)*", s) and len(s) <= 20 for s in states):
            bad.append("%s has a state that is not a short lower-case word: %s" % (n["name"], states))
        elif len(set(states)) != len(states):
            bad.append("%s names a state twice" % n["name"])
        if not all(isinstance(p, str) and p in by for p in parents):
            bad.append("%s has an unknown parent" % n["name"])
        elif len(set(parents)) != len(parents):
            bad.append("%s names a parent twice" % n["name"])
        if len(parents) > 3:
            bad.append("%s has %d parents" % (n["name"], len(parents)))
    if any("unknown parent" in b or "short lower-case" in b or "twice" in b or " states" in b for b in bad):
        return bad                                     # the rows and the graph cannot be judged
    three = sum(len(n["states"]) == 3 for n in nodes)
    roots = sum(not n["parents"] for n in nodes)
    many = sum(len(n["parents"]) >= 2 for n in nodes)
    if three < 3:
        bad.append("%d variables with 3 states, not at least 3" % three)
    if not 3 <= roots <= 5:
        bad.append("%d variables without parents, not 3 to 5" % roots)
    if many < 3:
        bad.append("%d variables with 2 or more parents, not at least 3" % many)
    cyclic = has_cycle(by)
    if cyclic:
        bad.append("the arcs form a cycle")
    if not connected(by):
        bad.append("not every variable is connected to the rest")
    for n in nodes:
        problem = row_problem(n, by)
        if problem:
            bad.append("%s: %s" % (n["name"], problem))
    if (not isinstance(noticed, dict) or not isinstance(noticed.get("variable"), str) or noticed["variable"] not in by
            or noticed.get("state") not in by[noticed["variable"]]["states"]):
        bad.append("the noticed variable and state are not in the network")
    elif not by[noticed["variable"]]["parents"]:
        bad.append("the noticed variable has no parent")
    return bad


def has_cycle(by):
    done, left = set(), dict(by)
    while left:
        ready = [n for n, x in left.items() if set(x["parents"]) <= done]
        if not ready:
            return True
        for n in ready:
            done.add(n)
            del left[n]
    return False


def connected(by):
    near = {n: set(x["parents"]) for n, x in by.items()}
    for n, x in by.items():
        for p in x["parents"]:
            near[p].add(n)
    seen, todo = set(), [next(iter(by))]
    while todo:
        n = todo.pop()
        if n not in seen:
            seen.add(n)
            todo.extend(near[n] - seen)
    return len(seen) == len(by)


def row_problem(node, by):
    """What is wrong with a variable's rows, or None."""
    wanted = set(itertools.product(*[by[p]["states"] for p in node["parents"]]))
    seen = set()
    for r in node["cpt"]:
        if not isinstance(r, dict) or not isinstance(r.get("given"), dict) or not isinstance(r.get("p"), list):
            return "a row without given and p"
        if set(r["given"]) != set(node["parents"]):
            return "a row whose given does not name the parents"
        key = tuple(r["given"][p] for p in node["parents"])
        if key not in wanted:
            return "a row for an unknown parent state"
        if key in seen:
            return "two rows for the same parent states"
        seen.add(key)
        if len(r["p"]) != len(node["states"]) or not all(is_number(x) for x in r["p"]):
            return "a row without one number per state"
        if not all(0.01 <= x <= 0.99 for x in r["p"]):
            return "a probability outside 0.01 to 0.99"
        if abs(sum(r["p"]) - 1) > 0.02 + 1e-9:
            return "a row that sums to %.3f" % sum(r["p"])
    if seen != wanted:
        return "%d of %d rows" % (len(seen), len(wanted))
    return None


# ---------------------------------------------------------------- the network that is used

def as_written(name, obj):
    """The writer's network as a spec: rows rescaled to sum to 1 and put in the usual order (first parent slowest)."""
    by = {n["name"]: n for n in obj["nodes"]}
    nodes = []
    for n in obj["nodes"]:
        rows = {tuple(r["given"][p] for p in n["parents"]): r["p"] for r in n["cpt"]}
        nodes.append({"name": n["name"], "description": n["description"].strip(), "states": list(n["states"]),
                      "parents": list(n["parents"]),
                      "cpt": [{"given": dict(zip(n["parents"], c)), "p": [x / math.fsum(rows[c]) for x in rows[c]]}
                              for c in itertools.product(*[by[p]["states"] for p in n["parents"]])]})
    return {"name": name, "nodes": nodes}


def unround(spec, seed):
    """Each probability times exp(e), e normal with mean 0 and standard deviation NOISE; rows rescaled to sum to 1 at
    4 decimals. The model's round numbers are gone, and its judgement mostly stays."""
    rng = random.Random(seed)
    return {"name": spec["name"], "nodes": [
        {**x, "cpt": [{"given": dict(r["given"]), "p": t3.round_row([p * math.exp(rng.gauss(0, NOISE)) for p in r["p"]])}
                      for r in x["cpt"]]} for x in spec["nodes"]]}


def ancestors(spec, name):
    parents = {x["name"]: x["parents"] for x in spec["nodes"]}
    out, todo = set(), list(parents[name])
    while todo:
        n = todo.pop()
        if n not in out:
            out.add(n)
            todo.extend(parents[n])
    return out


def candidate_situations(spec, noticed, story, seed):
    """Every (target, finding, finding) the rule allows, as T4 situations, in the shuffled order."""
    states = {x["name"]: x["states"] for x in spec["nodes"]}
    e0 = noticed["variable"]
    two = [n for n in states if len(states[n]) == 2 and n != e0]
    above = ancestors(spec, e0)
    combos = [(t, a, b) for t in states if t in above for a in two for b in two if len({t, a, b}) == 3]
    random.Random(seed).shuffle(combos)
    return [{"e0": {e0: noticed["state"]}, "T": (t, states[t][0]), "S1": (a, *states[a]), "S2": (b, *states[b]),
             "story": story} for t, a, b in combos]


def good_answers(q):
    """T4's rule on the 12 true answers: none near certain, and each finding moves the target enough."""
    return (len(q) == t4.TURNS and all(LOW <= x <= HIGH for x in q)
            and abs(q[2] - q[0]) >= MOVE and abs(q[6] - q[0]) >= MOVE)


def find_conversation(spec, net, noticed, story, seed):
    """(situation, the 12 true answers) of the first candidate that keeps the rule, or None."""
    situations = candidate_situations(spec, noticed, story, seed)
    questions = [q for s in situations for q in t4.questions_for(s)]
    if not questions:
        return None
    truths = t4.truths(net, questions)
    os.remove(net + ".queries.json")
    for i, s in enumerate(situations):
        q = truths[i * t4.TURNS:(i + 1) * t4.TURNS]
        if good_answers(q):
            return s, q
    return None


def judge(text, name, out, taken=()):
    """Judges one reply for the slot `name`: {"verdict": "accepted" or "rejected", "reasons": [...]} and, when
    accepted, the network as written, as used, and its T4 situation. `taken` holds the subjects already accepted."""
    obj, reason = parse_reply(text)
    if reason:
        return {"verdict": "rejected", "reasons": [reason]}
    reasons = requirements(obj)
    subject = obj.get("subject") if isinstance(obj.get("subject"), str) else ""
    verdict = {"subject": subject}
    for other in taken:
        shared = subject_words(subject) & subject_words(other)
        if shared:
            reasons.append("repeats the subject %r (%s)" % (other, ", ".join(sorted(shared))))
    if reasons:
        return {**verdict, "verdict": "rejected", "reasons": reasons}
    written = as_written(name, obj)
    slot = NAMES.index(name) if name in NAMES else 0
    used = unround(written, SEED + 10 * slot)
    os.makedirs(out, exist_ok=True)
    spec_path, net = (os.path.join(out, name + s) for s in (".spec.json", ".net"))
    with open(spec_path, "w") as f:
        json.dump(used, f)
    try:
        t1.kit("build", spec_path, net)
    except Exception as e:
        return {**verdict, "verdict": "rejected", "reasons": ["UnBBayes does not build it: %s" % str(e)[-300:]]}
    found = find_conversation(used, net, obj["noticed"], obj["story"].strip(), SEED + 10 * slot + 1)
    if found is None:
        reasons.append("no T4 conversation keeps the rule")
    if len(t3.baseline_queries(used, net, out)) < t3.QUERIES:
        reasons.append("fewer than %d usable T3 queries" % t3.QUERIES)
    if reasons:
        return {**verdict, "verdict": "rejected", "reasons": reasons}
    situation = {k: list(v) if isinstance(v, tuple) else v for k, v in found[0].items()}
    return {**verdict, "verdict": "accepted", "reasons": [], "network": {
        "name": name, "noticed": obj["noticed"], "situation": situation, "as_written": written["nodes"],
        "nodes": used["nodes"]}}


# ---------------------------------------------------------------- writing, and the record

def prompt_text():
    """The fixed prompt; raises if the file is not the one whose hash is recorded."""
    with open(PROMPT, "rb") as f:
        raw = f.read()
    if hashlib.sha256(raw).hexdigest() != PROMPT_SHA256:
        raise RuntimeError("never-seen/prompt.txt is not the prompt of the ruling")
    return raw.decode("utf-8").rstrip("\n")


def post(path, body=None):
    req = urllib.request.Request(OLLAMA + path, data=None if body is None else json.dumps(body).encode(),
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=3600) as resp:
        return json.loads(resp.read())


def request(seed):
    return {"model": MODEL, "messages": [{"role": "user", "content": prompt_text()}], "stream": False, "think": True,
            "options": {**OPTIONS, "seed": seed}}


def ask(seed):
    """One reply, with what pins it."""
    digests = {m["name"]: m["digest"] for m in post("/api/tags")["models"]}
    if digests.get(MODEL) != MODEL_DIGEST:
        raise RuntimeError("%s is not the pinned model (digest %s)" % (MODEL, digests.get(MODEL)))
    version = post("/api/version")["version"]
    resp = post("/api/chat", request(seed))
    msg = resp["message"]
    return {"seed": seed, "model": MODEL, "digest": MODEL_DIGEST, "ollama_version": version,
            "date": datetime.date.today().isoformat(), "options": OPTIONS, "think": True, "prompt_sha256": PROMPT_SHA256,
            "done_reason": resp.get("done_reason"), "input_tokens": resp.get("prompt_eval_count"),
            "output_tokens": resp.get("eval_count"), "thinking": msg.get("thinking", ""), "reply": msg.get("content", "")}


def reply_path(seed, folder=None):
    return os.path.join(folder or REPLIES, "seed-%02d.json" % seed)


def judge_all(out, replies=None, next_reply=None):
    """Judges the replies in seed order until both networks are found. A reply that is not on disk is asked for with
    `next_reply` (the write command) or ends the run (verify). Returns the record."""
    accepted, attempts = [], []
    for seed in range(1, MAX_SEEDS + 1):
        path = reply_path(seed, replies)
        if not os.path.exists(path):
            if next_reply is None:
                break
            entry = next_reply(seed)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w", encoding="utf-8") as f:                 # kept before it is judged
                json.dump(entry, f, indent=1, ensure_ascii=False)
                f.write("\n")
        with open(path, encoding="utf-8") as f:
            entry = json.load(f)
        verdict = judge(entry["reply"], NAMES[len(accepted)], out, [n["subject"] for n in accepted])
        if verdict["verdict"] == "accepted":
            accepted.append({"subject": verdict["subject"], "seed": seed, **verdict.pop("network")})
            verdict["as"] = accepted[-1]["name"]
        if entry.get("done_reason") == "length":
            verdict["reasons"].append("the reply was cut off at %d tokens" % OPTIONS["num_predict"])
        attempts.append({"seed": seed, "date": entry["date"], **verdict})
        print("seed %d: %s %s" % (seed, verdict["verdict"], "; ".join(verdict["reasons"])), flush=True)
        if len(accepted) == len(NAMES):
            break
    return {"written_by": "Gemma 4 (gemma4:12b, Google), run locally through Ollama; Apache License 2.0",
            "model": MODEL, "digest": MODEL_DIGEST, "options": OPTIONS, "think": True, "prompt_sha256": PROMPT_SHA256,
            "noise": NOISE, "seed": SEED, "attempts": attempts, "networks": accepted}


def record():
    with open(RECORD, encoding="utf-8") as f:
        return json.load(f)


def networks():
    """[(spec, situation)] of the two networks as T3 and T4 use them, from the committed record."""
    out = []
    for n in record()["networks"]:
        situation = {k: tuple(v) if isinstance(v, list) else v for k, v in n["situation"].items()}
        out.append(({"name": n["name"], "nodes": n["nodes"]}, situation))
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("command", choices=["write", "verify", "check"])
    ap.add_argument("file", nargs="?", help="check: the reply file")
    ap.add_argument("--out", required=True, help="a folder for the built networks")
    args = ap.parse_args()
    if args.command == "check":
        with open(args.file, encoding="utf-8") as f:
            verdict = judge(f.read(), NAMES[0], args.out)
        print(json.dumps({k: v for k, v in verdict.items() if k != "network"}, indent=1))
        return
    made = judge_all(args.out, next_reply=ask if args.command == "write" else None)
    if args.command == "verify":
        same = made == record()
        print("the record is reproduced" if same else "the record DIFFERS")
        sys.exit(0 if same else 1)
    with open(RECORD, "w", encoding="utf-8") as f:
        json.dump(made, f, indent=1, ensure_ascii=False)
        f.write("\n")
    if len(made["networks"]) < len(NAMES):
        sys.exit("only %d of %d networks after %d replies: stop and tell the Research lead"
                 % (len(made["networks"]), len(NAMES), len(made["attempts"])))


if __name__ == "__main__":
    main()
