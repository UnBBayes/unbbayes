#!/usr/bin/env python3
"""Summarizes results/compute.jsonl, build.jsonl and converse.jsonl as Markdown (results/summary.md).

Run from anywhere: python3 mcp/eval/report.py. Standard library only.

Claude models run 3 times per cell (temperature cannot be set in `claude -p`); the Ollama models run
once at temperature 0 with a fixed seed. Where a cell has several runs, the tables give the mean and
the range (min-max) over the runs.
"""

import json
import os
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
RESULTS = os.path.join(HERE, "results")

# networks with a perturbed twin: the same story and graph, every table redrawn at random
TWINS = [("asia", "asia-perturbed"), ("child", "child-perturbed"), ("insurance", "insurance-perturbed"),
         ("incident", "incident-perturbed")]
NET_ORDER = ["asia", "asia-perturbed", "child", "child-perturbed", "insurance", "insurance-perturbed",
             "alarm", "ads", "incident", "incident-perturbed"]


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


def mean(xs):
    xs = [x for x in xs if x is not None]
    return sum(xs) / len(xs) if xs else None


def spread(xs, digits=3, pct=False):
    """'mean (min-max)' over runs, or just the value for one run."""
    xs = [x for x in xs if x is not None]
    if not xs:
        return "-"
    f = (lambda v: "%.0f%%" % (100 * v)) if pct else (lambda v: fmt(float(v), digits))
    if len(xs) == 1:
        return f(xs[0])
    return "%s (%s-%s)" % (f(mean(xs)), f(min(xs)), f(max(xs)))


def rep_of(r):
    return r.get("rep", 1)


def net_key(net):
    return NET_ORDER.index(net) if net in NET_ORDER else len(NET_ORDER)


# ---------------------------------------------------------------- experiment 1

def compute_tables(rows):
    out = ["## Experiment 1: compute (the network is given)", "",
           "Correct = every state within 0.01 of UnBBayes's exact posterior. Error = mean of the largest "
           "absolute error per question (unparsed answers count as 1.0). Per run: 20 questions. Claude: 3 runs "
           "(mean, and min-max over the runs); Ollama: 1 run. Tokens, seconds and cost are means per question.",
           ""]
    groups = defaultdict(lambda: defaultdict(list))
    for r in rows:
        groups[(r["model"], r["arm"])][rep_of(r)].append(r)
    out.append("| Model | Arm | Runs | Correct per run | Mean error | Input tokens | Output tokens | Seconds | Tool calls | Cost (USD) |")
    out.append("|---|---|---|---|---|---|---|---|---|---|")
    for (model, arm), reps in sorted(groups.items()):
        allr = [r for rs in reps.values() for r in rs]
        n = len(allr)
        rates = [sum(1 for r in rs if r.get("correct")) / len(rs) for rs in reps.values()]
        errs = [sum((r["error"] if r.get("error") is not None else 1.0) for r in rs) / len(rs) for rs in reps.values()]
        m = lambda k: sum((r.get(k) or 0) for r in allr) / n
        cost = [r.get("cost_usd") for r in allr if r.get("cost_usd") is not None]
        out.append("| %s | %s | %d | %s | %s | %.0f | %.0f | %.1f | %.1f | %s |" % (
            model, arm, len(reps), spread(rates, pct=True), spread(errs), m("input_tokens"), m("output_tokens"),
            m("seconds"), m("tool_calls"), fmt(sum(cost) / len(cost), 4) if cost else "-"))
    out.append("")
    sizes = sorted({(r["size"], r["net"]) for r in rows})
    arms = sorted({(r["model"], r["arm"]) for r in rows})
    out.append("Correct answers by network (nodes), all runs together:")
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
    wrong = [r for r in rows if not r.get("correct") and r["model"].startswith("claude:")]
    if wrong:
        out.append("Claude answers that missed (any run):")
        out.append("")
        out.append("| Model | Arm | Run | Network | Question | Error | Note |")
        out.append("|---|---|---|---|---|---|---|")
        for r in sorted(wrong, key=lambda r: (r["model"], r["arm"], r["net"], r["qid"], rep_of(r))):
            note = r.get("failure") or ("unparsed" if r.get("answer") is None else "")
            out.append("| %s | %s | %d | %s | %s | %s | %s |" % (r["model"], r["arm"], rep_of(r), r["net"],
                                                              r["question"], fmt(r.get("error")), note[:80]))
        out.append("")
    return out


# ---------------------------------------------------------------- experiment 2

def runs_by(rows):
    """{(net, model, arm, n): [run, ...]} over every repeat."""
    ret = defaultdict(list)
    for r in rows:
        for run in r["runs"]:
            ret[(r["net"], r["model"], run["arm"], run.get("n"))].append(dict(run, rep=rep_of(r)))
    return ret


def headline_table(rows):
    """One row per network and model: the numbers worth comparing."""
    by = runs_by(rows)
    models = sorted({r["model"] for r in rows if r["model"]})
    nets = sorted({r["net"] for r in rows}, key=net_key)
    out = ["### Overview", "",
           "Mean error over the 8 queries; mean (min-max) over runs where there are several. "
           "Knowledge = the model writes the network, UnBBayes builds and queries it. Messy = the model explores "
           "the SQL tables and writes the network. Hybrid = the model's network refitted to 1,000 rows. K2 and "
           "Oracle = UnBBayes alone on 1,000 rows (random column order; the true graph). A failed or unparsed "
           "network counts as missing ('-' and a note in the detail tables).", "",
           "| Network | Model | Direct | Knowledge | Knowledge SHD | Messy | Messy SHD | Hybrid 1k | K2 1k | Oracle 1k |",
           "|---|---|---|---|---|---|---|---|---|---|"]
    for net in nets:
        k2 = mean([x["mean_error"] for x in by.get((net, None, "data-k2-random-order", 1000), [])])
        oracle = mean([x["mean_error"] for x in by.get((net, None, "true-structure-fit", 1000), [])])
        for m in models:
            d = by.get((net, m, "direct", None), [])
            k = by.get((net, m, "knowledge", None), [])
            me = by.get((net, m, "messy-data", None), [])
            h = by.get((net, m, "hybrid-fit", 1000), [])
            if not (d or k or me):
                continue
            ok = lambda runs: [x for x in runs if x.get("mean_error") is not None]
            out.append("| %s | %s | %s | %s | %s | %s | %s | %s | %s | %s |" % (
                net, m, spread([x["mean_error"] for x in ok(d)]),
                spread([x["mean_error"] for x in ok(k)]) + failed_note(k),
                spread([x["structure"]["shd"] for x in ok(k) if x.get("structure")], 1),
                spread([x["mean_error"] for x in ok(me)]) + failed_note(me),
                spread([x["structure"]["shd"] for x in ok(me) if x.get("structure")], 1),
                spread([x["mean_error"] for x in ok(h)]), fmt(k2), fmt(oracle)))
    out.append("")
    return out


def failed_note(runs):
    bad = sum(1 for x in runs if x.get("mean_error") is None)
    return " (%d of %d failed)" % (bad, len(runs)) if bad else ""


def memorization_table(rows):
    by = runs_by(rows)
    models = sorted({r["model"] for r in rows if r["model"]})
    out = ["### Memorization: original network against its perturbed twin", "",
           "Same variables, descriptions and graph; the twin's tables are redrawn at random, so its numbers "
           "cannot be recalled. Knowledge error (mean over runs) on the original and on the twin, and the "
           "twin's SHD next to the original's (structure can still be recalled, since the graph is the same).",
           "", "| Model | Network | Direct | Direct, twin | Knowledge | Knowledge, twin | SHD | SHD, twin |",
           "|---|---|---|---|---|---|---|---|"]
    for m in models:
        for a, b in TWINS:
            cells = []
            for arm, key in (("direct", "mean_error"), ("knowledge", "mean_error")):
                for net in (a, b):
                    cells.append(spread([x[key] for x in by.get((net, m, arm, None), []) if x.get(key) is not None]))
            for net in (a, b):
                cells.append(spread([x["structure"]["shd"] for x in by.get((net, m, "knowledge", None), [])
                                     if x.get("structure")], 1))
            if all(c == "-" for c in cells):
                continue
            out.append("| %s | %s | %s |" % (m, a, " | ".join(cells)))
    out.append("")
    return out


def detail_tables(rows):
    out = ["### Detail by network", "",
           "Error = mean over 8 fixed queries of the largest absolute error against the true network (a query "
           "with impossible evidence in the model counts as 1.0). SHD = structural Hamming distance to the true "
           "graph (missing + extra + reversed arcs). Data arms: mean of 3 random column orders. LLM arms: mean "
           "(min-max) over runs.", ""]
    by = runs_by(rows)
    nets = sorted({r["net"] for r in rows}, key=net_key)
    for net in nets:
        out.append("#### %s" % net)
        out.append("")
        out.append("| Source | Arm | Data | Runs | Mean error | Within 0.05 | SHD | Edge precision | Edge recall | Tokens in/out | Seconds |")
        out.append("|---|---|---|---|---|---|---|---|---|---|---|")
        keys = [k for k in by if k[0] == net and not k[2].startswith("coherence")]
        keys.sort(key=lambda k: (k[1] or "", k[2], k[3] or 0))
        for _, model, arm, n in keys:
            runs = by[(net, model, arm, n)]
            source = model or "UnBBayes only"
            if arm.endswith("failure"):
                out.append("| %s | failure | | %d | %s | | | | | | |" % (source, len(runs), runs[0].get("failure", "")[:80]))
                continue
            good = [x for x in runs if x.get("mean_error") is not None]
            st = [x["structure"] for x in good if x.get("structure")]
            tokens = "-"
            if runs[0].get("input_tokens") is not None:
                tokens = "%.0f/%.0f" % (mean([x.get("input_tokens") or 0 for x in runs]),
                                        mean([x.get("output_tokens") or 0 for x in runs]))
                if runs[0].get("tool_calls"):
                    tokens += " (%.0f tool calls)" % mean([x.get("tool_calls") or 0 for x in runs])
            reps = len({x["rep"] for x in runs}) if model else 1
            out.append("| %s | %s | %s | %d%s | %s | %s | %s | %s | %s | %s | %s |" % (
                source, arm, n or "-", reps, failed_note(runs), spread([x["mean_error"] for x in good]),
                fmt(mean([x["within_0.05"] for x in good]), 2), spread([s["shd"] for s in st], 1),
                fmt(mean([s["precision"] for s in st]), 2), fmt(mean([s["recall"] for s in st]), 2), tokens,
                fmt(mean([x.get("seconds") for x in runs]), 0)))
        out.append("")
    return out


def coherence_table(rows):
    coherence = [(r, run) for r in rows for run in r["runs"] if run["arm"] == "coherence-direct"]
    if not coherence:
        return []
    out = ["### Coherence of four direct answers", "",
           "The model gives P(x), P(y), P(x|y) and P(y|x) in one reply. Bayes' rule requires "
           "P(x|y)P(y) = P(y|x)P(x); the gap is the difference, relative to the larger side. A network "
           "built in UnBBayes has a gap of 0 by construction. Mean (min-max) over runs.", "",
           "| Model | Network | Runs | Relative gap |", "|---|---|---|---|"]
    groups = defaultdict(list)
    for r, run in coherence:
        groups[(r["model"], r["net"])].append(run.get("relative_gap"))
    for (m, net), gaps in sorted(groups.items(), key=lambda kv: (kv[0][0], net_key(kv[0][1]))):
        out.append("| %s | %s | %d | %s |" % (m, net, len(gaps), spread(gaps, 4)))
    out.append("")
    return out


def messy_trace_table(rows):
    """Which true arcs the messy-data agent dropped or added, run by run (the Ads question in #742)."""
    out = ["### Messy data: arcs missed and added, run by run", "",
           "| Model | Network | Run | Missing true arcs | Extra arcs | Reversed | SQL queries |", "|---|---|---|---|---|---|---|"]
    found = False
    for r in sorted(rows, key=lambda r: (net_key(r["net"]), r["model"] or "", rep_of(r))):
        for run in r["runs"]:
            if run["arm"] != "messy-data" or not run.get("structure") or "missingEdges" not in run["structure"]:
                continue
            found = True
            s = run["structure"]
            out.append("| %s | %s | %d | %s | %s | %s | %d |" % (
                r["model"], r["net"], rep_of(r), ", ".join(s["missingEdges"]) or "-", ", ".join(s["extraEdges"]) or "-",
                ", ".join(s["reversedEdges"]) or "-", len(run.get("queries") or [])))
    out.append("")
    return out if found else []


def build_tables(rows):
    out = ["## Experiment 2: build on the fly (only variable names, states and descriptions)", ""]
    return (out + headline_table(rows) + memorization_table(rows) + coherence_table(rows) + messy_trace_table(rows)
            + detail_tables(rows))


# ---------------------------------------------------------------- experiment 3

def converse_tables(rows):
    out = ["## Experiment 3: one long what-if conversation", "",
           "Twelve what-if questions about one situation, in one conversation. Five identities that hold in any "
           "single joint distribution link the answers (total probability over two findings, Bayes' rule, "
           "total probability given a finding, and the first question asked again at the end). Residual = the "
           "absolute violation, in probability. Coherent = all five within 0.02. Error = mean absolute error "
           "of the answers against the true network. 'given': the network is in the prompt (direct) or in "
           "UnBBayes (tool). 'knowledge': only the variables; direct = judgment, tool = the model may build a "
           "network in UnBBayes. Mean (min-max) over runs.", "",
           "| Model | Situation | Setting | Arm | Runs | Answered | Coherent runs | Max residual | Mean residual | Error | Tool calls | Seconds |",
           "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    groups = defaultdict(list)
    for r in rows:
        groups[(r["model"], r["net"], r["setting"], r["arm"])].append(r)
    for (m, net, setting, arm), rs in sorted(groups.items()):
        ok = [r for r in rs if r.get("residuals")]
        coherent = sum(1 for r in ok if max(r["residuals"].values()) <= 0.02)
        out.append("| %s | %s | %s | %s | %d | %s | %d/%d | %s | %s | %s | %s | %s |" % (
            m, net, setting, arm, len(rs), spread([r.get("answered") for r in rs], 1),
            coherent, len(rs), spread([r.get("max_residual") for r in ok]),
            spread([mean(list(r["residuals"].values())) for r in ok]),
            spread([r.get("mean_abs_error") for r in rs]), fmt(mean([r.get("tool_calls") for r in rs]), 0),
            fmt(mean([r.get("seconds") for r in rs]), 0)))
    out.append("")
    ids = sorted({k for r in rows if r.get("residuals") for k in r["residuals"]})
    if ids:
        out.append("Mean residual by identity (direct arm only; the tool arms are near 0 when the model "
                   "quotes the tool):")
        out.append("")
        out.append("| Model | Setting | " + " | ".join(ids) + " |")
        out.append("|---|---|" + "---|" * len(ids))
        g = defaultdict(list)
        for r in rows:
            if r.get("residuals") and r["arm"] == "direct":
                g[(r["model"], r["setting"])].append(r["residuals"])
        for (m, setting), res in sorted(g.items()):
            out.append("| %s | %s | %s |" % (m, setting, " | ".join(fmt(mean([x[i] for x in res])) for i in ids)))
        out.append("")
    return out


# ---------------------------------------------------------------- the hybrids through the tools (#1009)

SIZES = (100, 1000, 10000)
MARGIN = 0.01       # the pilot's yardstick for "as good as", set before the run of #1009


def hybrid_errors(rows):
    """{model: {net: errors}}, each a mean over the runs: `own`, the model's network as it wrote it, and for each number of
    rows (`hybrid`, n), (`order`, n), (`data`, n) and (`ceiling`, n). `data` is the better of K2 and hill climbing, chosen
    after the fact, as in the pilot. `runs` and `failed` count the model's replies."""
    by = runs_by(rows)
    out = defaultdict(dict)
    error = lambda net, model, arm, n: mean([x["mean_error"] for x in by.get((net, model, arm, n), [])
                                             if x.get("mean_error") is not None])
    for net, model in sorted({(r["net"], r["model"]) for r in rows if r["model"]}, key=lambda k: (net_key(k[0]), k[1])):
        own = by.get((net, model, "knowledge", None), []) + by.get((net, model, "failure", None), [])
        cell = {"own": error(net, model, "knowledge", None), "runs": len(own),
                "failed": sum(x.get("mean_error") is None for x in own)}
        for n in SIZES:
            learned = [error(net, None, arm, n) for arm in ("data-k2-random-order", "data-hill-climbing-bic",
                                                             "data-hill-climbing-bdeu")]
            cell["data", n] = min([x for x in learned if x is not None], default=None)
            cell["ceiling", n] = error(net, None, "true-structure-fit", n)
            cell["hybrid", n] = error(net, model, "hybrid-fit", n)
            cell["order", n] = error(net, model, "hybrid-k2-order", n)
        out[model][net] = cell
    return out


def against(cells, a, b):
    """On how many networks `a` is better than `b` by more than MARGIN, within MARGIN of it, and worse."""
    diffs = [c[a] - c[b] for c in cells if c.get(a) is not None and c.get(b) is not None]
    return (sum(d < -MARGIN for d in diffs), sum(abs(d) <= MARGIN for d in diffs), sum(d > MARGIN for d in diffs))


def hybrid_tables(rows, pilot):
    """results/hybrid.md: each model by itself, never pooled, with its exact name."""
    out = ["# The model's network, fitted to data through the tools", "",
           "Generated by `python3 mcp/eval/report.py` from `results/hybrid.jsonl` (#1009). Each number is a mean error over 8 "
           "questions, then over the runs; lower is better. *Own* = the model's network with its own numbers. *Hybrid* = that "
           "network fitted to the rows (`fit_cpts`, prior weight 10). *Data* = UnBBayes alone, the better of K2 and hill "
           "climbing, chosen after the fact. *Ceiling* = the true arcs fitted to the same rows.", ""]
    new, old = hybrid_errors(rows), hybrid_errors(pilot)
    for model, nets in new.items():
        replies = [run for r in rows if r["model"] == model for run in r["runs"] if run["arm"] in ("knowledge", "failure")]
        ids = sorted({i for run in replies for i in run.get("models") or []})
        out += ["## %s (`%s`)" % (model, "`, `".join(ids) or "name not recorded"), "",
                "%d replies, %d without a usable network, $%.2f by Claude Code's count." % (
                    len(replies), sum(x.get("mean_error") is None for x in replies),
                    sum(x.get("cost_usd") or 0 for x in replies)), "",
                "| Network | Runs | Own | " + " | ".join("%s, %s" % (k, "{:,}".format(n)) for n in SIZES
                                                          for k in ("Hybrid", "Data", "Ceiling")) + " |",
                "|---|" + "---|" * (2 + 3 * len(SIZES))]
        for net, c in nets.items():
            out.append("| %s | %d | %s | %s |" % (net, c["runs"] - c["failed"], fmt(c["own"]), " | ".join(
                fmt(c[k, n]) for n in SIZES for k in ("hybrid", "data", "ceiling"))))
        out += ["", "Networks where the hybrid is better / within %.2f / worse, now and in the pilot:" % MARGIN, "",
                "| Rows | Than the model's own numbers | Pilot | Than data alone | Pilot | Than the ceiling | Pilot |",
                "|---|---|---|---|---|---|---|"]
        for n in SIZES:
            cells = []
            for other in ("own", ("data", n), ("ceiling", n)):
                for t in (nets, old.get(model, {})):
                    cells.append("%d / %d / %d" % against(t.values(), ("hybrid", n), other))
            out.append("| %s | %s |" % ("{:,}".format(n), " | ".join(cells)))
        out.append("")
    return out


def main():
    hybrid = load("hybrid.jsonl")
    if hybrid:
        with open(os.path.join(RESULTS, "hybrid.md"), "w") as f:
            f.write("\n".join(hybrid_tables(hybrid, load("build.jsonl"))))
    lines = ["# MCP evaluation results", "",
             "Generated by `python3 mcp/eval/report.py` from `results/*.jsonl`. See `mcp/eval/README.md`.", ""]
    compute = load("compute.jsonl")
    build = load("build.jsonl")
    converse = load("converse.jsonl")
    if compute:
        lines += compute_tables(compute)
    if build:
        lines += build_tables(build)
    if converse:
        lines += converse_tables(converse)
    text = "\n".join(lines) + "\n"
    with open(os.path.join(RESULTS, "summary.md"), "w") as f:
        f.write(text)
    print(text)


if __name__ == "__main__":
    main()
