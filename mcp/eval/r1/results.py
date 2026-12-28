#!/usr/bin/env python3
"""R1 result lines, the judge prompt and per-tier reporting (#2566, PREREGISTRATION-R1.md sections 4, 6 and 8).

- Result lines: one JSON line per run. `validate_line` rejects a line that does not pin the model id, the provider,
  the access date and the client (section 4), and the server version, task, arm and seed (section 8), or that has
  no model tier, or that is a code arm's line without the sandbox state (#2633). `append_line` validates before it writes, so a bad line never reaches a results file.
- Tiers: every model belongs to one tier (small local, mid-size open, small closed or frontier) and is reported inside it, never
  pooled with another (Uber TL, agent-org#583). `accuracy_table` groups by tier and model and has no overall row;
  `pool` refuses a mix of tiers.
- The judge: the first coder of the error taxonomy (section 6) is an LLM with the fixed prompt in judge-prompt.md.
  Its SHA-256 is recorded here, JUDGE_PROMPT_SHA256: `judge_prompt()` fails if the file differs, so the prompt
  cannot change after it was checked in without a dated row in the deviations log and a new hash in this file.
  `judge_request` fills the prompt; `parse_judge_reply` reads the verdict. The second coder is a human on a 20%
  sample (`human_sample`), and `cohens_kappa` compares the two.

Nothing here calls a model.
"""
import datetime
import hashlib
import json
import os
import random
import re

HERE = os.path.dirname(os.path.abspath(__file__))
JUDGE_PROMPT_PATH = os.path.join(HERE, "judge-prompt.md")
JUDGE_PROMPT_SHA256 = "3d18cd509e6d081fb311ca8abae0aa3db71fb3b6c5566d695926911782f1e4cf"

TIERS = ("small-local", "mid-open", "small-closed", "frontier")
CLOSED_TIERS = ("small-closed", "frontier")      # section 4: a small and a frontier model from each vendor
REFERENCE_TIER = "reference"          # the engine arm: no model, so no tier of models; reported on its own row
TAXONOMY = ("parse", "mapping", "import", "tool", "numeric", "other")
TASKS = ("T1", "T2", "T3", "T4", "T5")
ARMS = ("no-tools", "pgmpy-code", "problog", "mcp", "engine", "stdlib-code", "mcp-min", "mcp-no-describe",
        "pgmpy-code-no-repair", "knowledge")       # knowledge: T3 only (section 5)
FROZEN_TASKS = TASKS         # a measured line of any task names the frozen harness; of T5 also one from Claude Code (#1496)
HUMAN_SHARE = 0.2
CODE_ARMS = ("pgmpy-code", "stdlib-code", "problog", "pgmpy-code-no-repair")   # arms that run model-written code
SANDBOX_PATTERN = re.compile(r"^sandbox-exec/[0-9a-f]{64}$")   # sandbox.state(): "sandbox-exec/<sha256 of the profile>" (#2633)

# field -> what it must be; every field is required on every line
REQUIRED = ("model_id", "provider", "access_date", "client", "client_version", "server_version", "task", "arm",
            "seed", "tier")


class ResultError(ValueError):
    pass


class PoolingError(ValueError):
    pass


def validate_line(line):
    """Raises ResultError, naming every problem, unless the line pins everything section 4 and 8 ask for."""
    problems = []
    if not isinstance(line, dict):
        raise ResultError("a result line is a JSON object")
    for key in REQUIRED:
        if key not in line or line[key] in (None, ""):
            problems.append("missing %s" % key)
    if problems:
        raise ResultError("; ".join(problems))
    for key in ("model_id", "provider", "client", "client_version", "server_version"):
        if not isinstance(line[key], str):
            problems.append("%s must be a string" % key)
    if not problems:
        if "latest" in line["model_id"].lower():
            problems.append("model_id %r is an alias: pin the exact model id" % line["model_id"])
        try:
            datetime.date.fromisoformat(line["access_date"])
        except (TypeError, ValueError):
            problems.append("access_date %r is not an ISO date (YYYY-MM-DD)" % (line["access_date"],))
    if line["task"] not in TASKS:
        problems.append("task %r is not one of %s" % (line["task"], ", ".join(TASKS)))
    if line["arm"] not in ARMS:
        problems.append("arm %r is not an arm of the preregistration" % (line["arm"],))
    if isinstance(line["seed"], bool) or not isinstance(line["seed"], int):
        problems.append("seed must be an integer")
    if line["arm"] in CODE_ARMS:
        if not isinstance(line.get("sandbox"), str) or not SANDBOX_PATTERN.match(line["sandbox"]):
            problems.append("a %s line records the sandbox as sandbox-exec/<sha256 of the profile> (\"off\" is refused)"
                            % line["arm"])
    if line["arm"] == "engine":
        if line["tier"] != REFERENCE_TIER:
            problems.append("the engine arm has no model: its tier is %r" % REFERENCE_TIER)
    elif line["tier"] not in TIERS:
        problems.append("tier %r is not one of %s" % (line["tier"], ", ".join(TIERS)))
    if (line["arm"] == "knowledge") and line["task"] != "T3":
        problems.append("the knowledge arm belongs to T3")
    if line["task"] in FROZEN_TASKS:
        # a measured line names the frozen harness; a smoke line says that it is one (#2632, #2853)
        if line.get("measured") is not False and not re.match(r"^[0-9a-f]{40}$", str(line.get("freeze_sha"))):
            problems.append("a measured line carries freeze_sha, the 40-digit commit of the frozen harness")
    if "judge_class" in line:
        if line["judge_class"] not in TAXONOMY:
            problems.append("judge_class %r is not in the taxonomy" % (line["judge_class"],))
        if line.get("judge_prompt_sha256") != JUDGE_PROMPT_SHA256:
            problems.append("a judged line carries the hash of the frozen judge prompt")
    if problems:
        raise ResultError("; ".join(problems))
    return line


def append_line(path, line):
    """Validates, then appends one JSON line. A line that fails validation is not written."""
    validate_line(line)
    with open(path, "a") as f:
        f.write(json.dumps(line, sort_keys=True) + "\n")


def read_lines(path):
    """Every line of a results file, validated (a bad line raises, naming its number)."""
    out = []
    with open(path) as f:
        for n, text in enumerate(f, 1):
            if not text.strip():
                continue
            try:
                out.append(validate_line(json.loads(text)))
            except (ValueError, ResultError) as e:
                raise ResultError("line %d: %s" % (n, e))
    return out


# ---------------------------------------------------------------- per tier, never pooled

def tier_key(line):
    return (line["tier"], line["model_id"])


def pool(lines):
    """Returns the lines when they all belong to one tier; refuses a mixture (the tiers are never pooled)."""
    tiers = {l["tier"] for l in lines}
    if len(tiers) > 1:
        raise PoolingError("these lines span the tiers %s: report each tier on its own" % ", ".join(sorted(tiers)))
    return lines


def accuracy_table(lines, correct_key="correct", excluded_as_wrong=False):
    """Accuracy per (tier, model, task, arm): {(tier, model_id, task, arm): {n, correct, accuracy, excluded}}.
    There is no row for a tier or an arm alone, and none across tiers: that is the point.
    A run excluded for a harness failure (section 7) is left out of `n` and counted in `excluded`; the report also gives
    the table with `excluded_as_wrong`, because a timeout would take out the questions a model thinks longest about.
    Smoke lines are refused."""
    table = {}
    for l in lines:
        validate_line(l)
        if l.get("measured") is False:
            raise ResultError("a smoke line is not a result")
        cell = table.setdefault((l["tier"], l["model_id"], l["task"], l["arm"]), {"n": 0, "correct": 0, "excluded": 0})
        if l.get("excluded"):
            cell["excluded"] += 1
            if not excluded_as_wrong:
                continue
        cell["n"] += 1
        cell["correct"] += 1 if l.get(correct_key) else 0
    for cell in table.values():
        cell["accuracy"] = cell["correct"] / cell["n"] if cell["n"] else None
    return table


def failure_table(lines):
    """What was cut short, per (tier, model, task, network, arm): {runs, excluded, context, replies, cut_off}. `context`
    counts the runs whose prompt did not fit; `cut_off` the replies that ended at the output limit."""
    table = {}
    for l in lines:
        validate_line(l)
        if l.get("measured") is False:
            raise ResultError("a smoke line is not a result")
        cell = table.setdefault((l["tier"], l["model_id"], l["task"], l["network"], l["arm"]),
                                {"runs": 0, "excluded": 0, "context": 0, "replies": 0, "cut_off": 0})
        stops = l.get("stops") or {}
        cell["runs"] += 1
        cell["excluded"] += 1 if l.get("excluded") else 0
        cell["context"] += 1 if l.get("failure") == "context" or stops.get("context") else 0
        cell["replies"] += l.get("replies") or 0
        cell["cut_off"] += stops.get("length", 0)
    return table


def on_networks_that_fit(lines):
    """The lines about networks that `no-tools` could hold: H1 against no-tools, and H2, are also computed on these, and
    claimed only if they hold there too. A network is out for a model if one of its no-tools runs did not fit."""
    out = {(l["model_id"], l["task"], l["network"]) for l in lines if l["arm"] == "no-tools" and l.get("failure") == "context"}
    return [l for l in lines if (l["model_id"], l["task"], l["network"]) not in out]


def width_level(line):
    """H2's easy and hard questions (the equivalence test of `mcp`), by the width the query needs."""
    return "easy" if line["query_width"] <= 4 else "hard" if line["query_width"] >= 8 else None


def without_engine_limits(lines, unanswered):
    """The lines without the questions that a correct program of the same arm cannot answer within its limits:
    `unanswered` is {arm: [T1 item ids]} from reference.json. They count as wrong in the main result; this one keeps a slow
    engine and a wrong program apart. A T2 question goes with the T1 query it was written from."""
    return [l for l in lines if "t1_" + l["item"][3:] not in unanswered.get(l["arm"].replace("-no-repair", ""), ())]


def by_tier(lines):
    """{tier: [lines]}, for a report that has one section per tier."""
    out = {}
    for l in lines:
        out.setdefault(l["tier"], []).append(l)
    return out


# ---------------------------------------------------------------- the judge

def judge_prompt():
    """The frozen judge prompt; raises if the file is not the one whose hash is recorded."""
    with open(JUDGE_PROMPT_PATH, "rb") as f:
        raw = f.read()
    digest = hashlib.sha256(raw).hexdigest()
    if digest != JUDGE_PROMPT_SHA256:
        raise ResultError("judge-prompt.md has SHA-256 %s, but the harness records %s: the prompt is frozen; a change "
                          "needs a dated row in the deviations log and the new hash in results.py"
                          % (digest, JUDGE_PROMPT_SHA256))
    return raw.decode("utf-8")


def judge_request(question, gold, truth, answer, trace=""):
    """The prompt for one wrong answer. The pieces are data: they are put in as they are."""
    values = {"QUESTION": question, "GOLD": gold, "TRUTH": truth, "ANSWER": answer, "TRACE": trace}
    # one pass: a marker that a model wrote in its answer stays as the model wrote it (#2853)
    return re.sub("<<(%s)>>" % "|".join(values), lambda m: str(values[m.group(1)]), judge_prompt())


def parse_judge_reply(text):
    """(class, reason) from the judge's reply, or (None, why) when it is not a verdict in the taxonomy."""
    decoder = json.JSONDecoder()
    found = None
    for m in re.finditer(r"\{", text):
        try:
            obj, _ = decoder.raw_decode(text[m.start():])
        except ValueError:
            continue
        if isinstance(obj, dict) and "class" in obj:
            found = obj
    if found is None:
        return None, "no JSON verdict in the reply"
    label = str(found["class"]).strip().lower()
    if label not in TAXONOMY:
        return None, "class %r is not in the taxonomy" % found["class"]
    return label, str(found.get("reason", ""))


def human_sample(ids, seed, share=HUMAN_SHARE):
    """The ids the second coder (a human) reads: a random `share` of them, the same for the same seed."""
    ids = sorted(ids)
    count = max(1, round(len(ids) * share)) if ids else 0
    return sorted(random.Random(seed).sample(ids, count))


def cohens_kappa(a, b):
    """Cohen's kappa for two coders' labels over the same items (1.0 is perfect, 0 is chance, below 0 is worse)."""
    if len(a) != len(b) or not a:
        raise ValueError("two non-empty lists of the same length")
    n = len(a)
    observed = sum(1 for x, y in zip(a, b) if x == y) / n
    labels = set(a) | set(b)
    expected = sum((a.count(l) / n) * (b.count(l) / n) for l in labels)
    if expected == 1.0:
        return 1.0 if observed == 1.0 else 0.0
    return (observed - expected) / (1 - expected)
