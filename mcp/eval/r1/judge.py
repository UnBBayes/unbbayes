#!/usr/bin/env python3
"""The first coder of the error taxonomy (#2853, PREREGISTRATION-R1.md section 6): a local model labels every wrong answer of T1 and T2.

    python3 mcp/eval/r1/judge.py check --out DIR                    # once: is the judge good enough? (judge-cases.json)
    python3 mcp/eval/r1/judge.py label --nets DIR --results DIR     # labels the wrong lines; writes RESULTS/<task>-judged.jsonl

The judge is JUDGE, Gemma 4 (`gemma4:12b`, Google), through Ollama at temperature 0 with seed 1. No model under test comes from its
maker. The prompt is judge-prompt.md, whose hash results.py records.

- `check` asks it about the cases of judge-cases.json, wrong answers whose class is known because judge_cases.py put the fault in. It
  qualifies with at least SHARE of all cases right, and of each class in EACH. The cases, the prompt and this rule are committed before,
  and `check` runs once, with each label written to judge-check-rows.jsonl as it comes: it refuses a second run, and cases or a rule that differ from the commit. If the judge fails, the Research
  lead decides; the prompt isn't changed to fit.
- `label` needs a passed check with the same model digest, prompt and settings. It writes copies of the wrong lines with judge_class and judge_reason; the
  results stay as they are. A line that has its copy is skipped, so a stopped run goes on.
- One request per answer. A verdict that can't be read is recorded as such and gives no label: in the check it counts as wrong, and
  H4 counts it as not mapping (analysis_h4.NO_VERDICT).
"""
import argparse
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import models  # noqa: E402
import results  # noqa: E402
import runner  # noqa: E402

JUDGE = "gemma4:12b"
CASES = os.path.join(HERE, "judge-cases.json")
SHARE, EACH = 0.8, ("mapping", "numeric")
MAX_OUTPUT = 8000                   # its reasoning included
LONGEST = 40000                     # characters of one tool result or message in the trace; a longer one is cut, and says so
COMMITTED = ("mcp/eval/r1/judge-cases.json", "mcp/eval/r1/judge-prompt.md", "mcp/eval/r1/judge.py", "mcp/eval/r1/results.py")


# ---------------------------------------------------------------- what the judge sees

def cut(text):
    return text if len(text) <= LONGEST else text[:LONGEST] + " [... %d more characters]" % (len(text) - LONGEST)


def trace(arm, transcript):
    """What happened between the question and the final answer: the tool calls with their results, or the programs with the errors
    that the harness sent back. Empty for no-tools, whose working is in its answer."""
    if arm == "no-tools":
        return ""
    parts = []
    messages = transcript["messages"][1:]
    if arm == "mcp" and messages and messages[-1]["role"] == "assistant" and not messages[-1].get("tool_calls"):
        messages = messages[:-1]                # its final answer, which is a piece of its own
    for m in messages:
        if m["role"] == "assistant":
            if m.get("content"):
                parts.append("The model wrote:\n" + cut(m["content"]))
            parts += ["The model called %s with %s" % (c["name"], json.dumps(c.get("arguments"))) for c in m.get("tool_calls") or []]
        elif m["role"] == "tool":
            parts.append("Result of %s:\n%s" % (m["name"], cut(m["content"])))
        else:
            parts.append("The harness answered:\n" + cut(m["content"]))
    if arm != "mcp" and transcript.get("output"):
        parts.append("The last program printed, or failed with:\n" + cut(transcript["output"]))
    return "\n\n".join(parts)


def pieces(arm, transcript, line, gold, states, truth):
    """The five pieces of judge-prompt.md for one wrong answer."""
    last = transcript["replies"][-1]["text"] if transcript["replies"] else ""
    read = ("nothing%s" % (" (%s)" % line["failure"] if line.get("failure") else "") if line.get("answer") is None
            else json.dumps(dict(zip(states, line["answer"]))))
    said = "" if arm not in ("no-tools", "mcp") else (last or "(an empty reply)") + "\n\n"
    return {"question": transcript["messages"][0]["content"],
            "gold": "target: %s; findings: %s" % (gold["target"], ", ".join("%s = %s" % kv for kv in gold["evidence"].items())),
            "truth": json.dumps(dict(zip(states, [round(p, 6) for p in truth]))),
            "answer": "%sThe harness read this answer: %s" % (said, read), "trace": trace(arm, transcript)}


def ask(model, asked):
    """(class or None, reason, tokens of the reply) for one wrong answer."""
    reply = model.chat([{"role": "user", "content": results.judge_request(**asked)}])
    if reply.stop != "stop":
        return None, "the reply was cut short: %s" % reply.stop, reply.output_tokens
    label, reason = results.parse_judge_reply(reply.text)
    return label, reason, reply.output_tokens


# ---------------------------------------------------------------- the check

def verdict(rows):
    """Whether the judge qualifies, from [{"class": the true one, "judge_class": its label}]."""
    right = [r["class"] == r["judge_class"] for r in rows]
    by_class = {c: [r for r, row in zip(right, rows) if row["class"] == c] for c in sorted({row["class"] for row in rows})}
    shares = {c: sum(v) / len(v) for c, v in by_class.items()}
    return {"cases": len(rows), "right": sum(right), "share": sum(right) / len(rows), "by_class": shares,
            "qualifies": sum(right) / len(rows) >= SHARE and all(shares.get(c, 0) >= SHARE for c in EACH)}


def check_committed(git=runner.git):
    """The cases and the rule are fixed in a commit before the judge sees them."""
    changed = git("status", "--porcelain", "--", *COMMITTED)
    if changed.returncode or changed.stdout.strip():
        raise runner.Stop("commit the cases, the prompt and the rule first: %s" % (changed.stdout or changed.stderr).strip())
    return git("rev-parse", "HEAD").stdout.strip()


def check(out, model, identity, commit, log=print):
    path = os.path.join(out, "judge-check.json")
    if os.path.exists(path) or os.path.exists(path + ".started"):
        raise runner.Stop("the check runs once, and %s has one" % out)
    with open(CASES) as f:
        cases = json.load(f)["cases"]
    os.makedirs(out, exist_ok=True)
    with open(path + ".started", "w") as f:
        f.write(commit + "\n")
    rows = []                           # each one is on disk before the next request: a stopped check shows what the judge said
    for case in cases:
        label, reason, tokens = ask(model, case["pieces"])
        rows.append({"id": case["id"], "class": case["class"], "judge_class": label, "reason": reason, "output_tokens": tokens})
        with open(os.path.join(out, "judge-check-rows.jsonl"), "a") as f:
            f.write(json.dumps(rows[-1]) + "\n")
        log("%s: %s, the judge says %s" % (case["id"], case["class"], label))
    result = {**identity, "settings": model.settings(), "commit": commit, "judge_prompt_sha256": results.JUDGE_PROMPT_SHA256,
              **verdict(rows), "rows": rows}
    with open(path, "w") as f:
        json.dump(result, f, indent=1)
    log("%d of %d right; the judge %s" % (result["right"], result["cases"], "qualifies" if result["qualifies"] else "does not qualify"))
    return result


# ---------------------------------------------------------------- the labels

def must_have_passed(passed, identity, settings, log=print):
    """The judge that labels is the one that passed: the same model, prompt and settings. `passed` is its judge-check.json."""
    if not passed["qualifies"]:
        raise runner.Stop("this judge has not passed the check")
    now = {"model_digest": identity["model_digest"], "judge_prompt_sha256": results.JUDGE_PROMPT_SHA256, "settings": settings}
    changed = [k for k, v in now.items() if passed.get(k) != v]
    if changed:
        raise runner.Stop("the check was passed with another %s" % ", ".join(changed))
    if passed.get("provider_version") != identity["provider_version"]:         # said, not refused: the Research lead decides what it means
        log("NOTE: the check was passed with %s, and this is %s" % (passed.get("provider_version"), identity["provider_version"]))


def label(folder, items, model, identity, tasks=("T1", "T2"), log=print):
    """Labels the wrong lines of `folder`. `items` is {task: {item id: arms.Item}}. Returns how many were labelled now."""
    count = 0
    for task in tasks:
        source, target = (os.path.join(folder, task + end) for end in (".jsonl", "-judged.jsonl"))
        if not os.path.exists(source):
            continue
        done = {runner.line_key(l) for l in results.read_lines(target)} if os.path.exists(target) else set()
        for line in results.read_lines(source):
            if line.get("excluded") or line["correct"] or line["arm"] == "engine" or runner.line_key(line) in done:
                continue
            path = os.path.join(folder, "transcripts", line["transcript"])
            if runner.sha256_file(path) != line["transcript_sha256"]:
                raise runner.Stop("%s is not the transcript of its line" % path)
            with open(path) as f:
                transcript = json.load(f)
            item = items[task][line["item"]]
            found, reason, _ = ask(model, pieces(line["arm"], transcript, line, item.gold or item.query, item.states, item.truth))
            copy = dict(line, judge_reason=reason, judge_model=identity["model_id"], judge_digest=identity["model_digest"],
                        judge_provider_version=identity["provider_version"])
            if found:
                copy.update(judge_class=found, judge_prompt_sha256=results.JUDGE_PROMPT_SHA256)
            results.append_line(target, copy)
            count += 1
    log("%d wrong answers labelled" % count)
    return count


def with_labels(lines, judged):
    """The result lines with the judge's class on those that have one: what analysis_h4.report takes."""
    by_key = {runner.line_key(l): l for l in judged}
    return [dict(l, **{k: v for k, v in by_key.get(runner.line_key(l), {}).items() if k.startswith("judge_")}) for l in lines]


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = p.add_subparsers(dest="command", required=True)
    c = sub.add_parser("check")
    c.add_argument("--out", required=True)
    c = sub.add_parser("label")
    c.add_argument("--nets", required=True)
    c.add_argument("--results", required=True)
    c.add_argument("--check", required=True, help="the judge-check.json of the passed check")
    args = p.parse_args()
    model = models.OllamaModel(JUDGE, seed=1, temperature=0, max_output=MAX_OUTPUT)
    identity = model.identity()
    if args.command == "check":
        return 0 if check(args.out, model, identity, check_committed())["qualifies"] else 1
    with open(args.check) as f:
        passed = json.load(f)
    must_have_passed(passed, identity, model.settings())
    with runner.only_one(args.results):
        items = {t: {i.id: i for b in ((1, 2) if t == "T1" else (1,)) for i in runner.load_items(t, args.nets, b)} for t in ("T1", "T2")}
        label(args.results, items, model, identity)
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except runner.Stop as e:
        sys.exit("STOP: %s" % e)
