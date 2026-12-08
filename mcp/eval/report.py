#!/usr/bin/env python3
"""Summarizes results/compute.jsonl and results/build.jsonl as Markdown (results/summary.md).

Run from anywhere: python3 mcp/eval/report.py. Standard library only.
"""

import json
import os
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
RESULTS = os.path.join(HERE, "results")


def load(name):
    path = os.path.join(RESULTS, name)
    if not os.path.exists(path):
        return []
    with open(path) as f:
        return [json.loads(line) for line in f if line.strip()]


def fmt(x, digits=3):
    if x is None:
        return "-"
    if isinstance(x, float):
        return ("%." + str(digits) + "f") % x
    return str(x)


def compute_tables(rows):
    out = ["## Experiment 1: compute (the network is given)", "",
           "Correct = every state within 0.01 of UnBBayes's exact posterior. Error = mean of the largest "
           "absolute error per question (unparsed answers count as 1.0). Tokens and seconds are means per question.",
           ""]
    groups = defaultdict(list)
    for r in rows:
        groups[(r["model"], r["arm"])].append(r)
    out.append("| Model | Arm | Questions | Correct | Mean error | Input tokens | Output tokens | Seconds | Tool calls | Cost (USD) |")
    out.append("|---|---|---|---|---|---|---|---|---|---|")
    for (model, arm), rs in sorted(groups.items()):
        n = len(rs)
        correct = sum(1 for r in rs if r.get("correct"))
        err = sum((r["error"] if r.get("error") is not None else 1.0) for r in rs) / n
        mean = lambda k: sum((r.get(k) or 0) for r in rs) / n
        cost = [r.get("cost_usd") for r in rs if r.get("cost_usd") is not None]
        out.append("| %s | %s | %d | %d (%.0f%%) | %s | %.0f | %.0f | %.1f | %.1f | %s |" % (
            model, arm, n, correct, 100.0 * correct / n, fmt(err), mean("input_tokens"), mean("output_tokens"),
            mean("seconds"), mean("tool_calls"), fmt(sum(cost) / len(cost), 4) if cost else "-"))
    out.append("")
    # by network size
    sizes = sorted({(r["size"], r["net"]) for r in rows})
    arms = sorted({(r["model"], r["arm"]) for r in rows})
    out.append("Correct answers by network (nodes):")
    out.append("")
    out.append("| Model | Arm | " + " | ".join("%s (%d)" % (net, size) for size, net in sizes) + " |")
    out.append("|---|---|" + "---|" * len(sizes))
    for model, arm in arms:
        cells = []
        for size, net in sizes:
            rs = [r for r in rows if r["model"] == model and r["arm"] == arm and r["net"] == net]
            cells.append("%d/%d" % (sum(1 for r in rs if r.get("correct")), len(rs)) if rs else "-")
        out.append("| %s | %s | %s |" % (model, arm, " | ".join(cells)))
    out.append("")
    return out


def build_tables(rows):
    out = ["## Experiment 2: build on the fly (only variable names, states and descriptions)", "",
           "Error = mean over 8 fixed queries of the largest absolute error against the true network (a query "
           "with impossible evidence in the model counts as 1.0). SHD = structural Hamming distance to the true "
           "graph (missing + extra + reversed arcs). Data arms: mean of 3 random column orders.", ""]
    nets = sorted({r["net"] for r in rows})
    for net in nets:
        out.append("### %s" % net)
        out.append("")
        out.append("| Source | Arm | Data | Mean error | Within 0.05 | SHD | Edge precision | Edge recall | Tokens in/out | Seconds |")
        out.append("|---|---|---|---|---|---|---|---|---|---|")
        for r in [x for x in rows if x["net"] == net]:
            source = r["model"] or "UnBBayes only"
            by_arm = defaultdict(list)
            for run in r["runs"]:
                by_arm[(run["arm"], run.get("n"))].append(run)
            for (arm, n), runs in by_arm.items():
                if arm.startswith("coherence"):
                    continue  # its own table below
                if arm.endswith("failure"):
                    out.append("| %s | failure | | %s | | | | | | |" % (source, runs[0].get("failure", "")[:80]))
                    continue
                avg = lambda k: (sum(x[k] for x in runs if x.get(k) is not None) / len(runs)) if any(
                    x.get(k) is not None for x in runs) else None
                st = [x["structure"] for x in runs if x.get("structure")]
                savg = lambda k: sum(s[k] for s in st) / len(st) if st else None
                tokens = "-"
                if runs[0].get("input_tokens") is not None:
                    tokens = "%d/%d" % (runs[0]["input_tokens"] or 0, runs[0]["output_tokens"] or 0)
                    if runs[0].get("tool_calls"):
                        tokens += " (%d tool calls)" % runs[0]["tool_calls"]
                out.append("| %s | %s | %s | %s | %s | %s | %s | %s | %s | %s |" % (
                    source, arm, n or "-", fmt(avg("mean_error")), fmt(avg("within_0.05"), 2), fmt(savg("shd"), 1),
                    fmt(savg("precision"), 2), fmt(savg("recall"), 2), tokens,
                    fmt(runs[0].get("seconds"), 0) if runs[0].get("seconds") is not None else "-"))
        out.append("")
    coherence = [(r, run) for r in rows for run in r["runs"] if run["arm"] == "coherence-direct"]
    if coherence:
        out.append("### Coherence of direct answers")
        out.append("")
        out.append("The model gives P(x), P(y), P(x|y) and P(y|x) in one reply. Bayes' rule requires "
                   "P(x|y)P(y) = P(y|x)P(x); the gap is the difference, relative to the larger side. A network "
                   "built in UnBBayes has a gap of 0 by construction.")
        out.append("")
        out.append("| Model | Network | Answers | Relative gap |")
        out.append("|---|---|---|---|")
        for r, run in coherence:
            out.append("| %s | %s | %s | %s |" % (r["model"], r["net"], run.get("answers", "unparsed"),
                                               fmt(run.get("relative_gap"), 4)))
        out.append("")
    return out


def main():
    lines = ["# MCP evaluation results", "",
             "Generated by `python3 mcp/eval/report.py` from `results/*.jsonl`. See `mcp/eval/README.md`.", ""]
    compute = load("compute.jsonl")
    build = load("build.jsonl")
    if compute:
        lines += compute_tables(compute)
    if build:
        lines += build_tables(build)
    text = "\n".join(lines) + "\n"
    with open(os.path.join(RESULTS, "summary.md"), "w") as f:
        f.write(text)
    print(text)


if __name__ == "__main__":
    main()
