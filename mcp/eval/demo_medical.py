#!/usr/bin/env python3
"""Scripted medical base-rate demo for the UnBBayes MCP server (issue #741).

The worried-patient flow without a model in the loop: every number comes from published inputs,
goes into a small network through the MCP tools (new_network, add_node, add_edge, set_cpt,
query), and is checked two ways:

  * against Bayes' rule written out by hand here (the engine and the textbook must agree), and
  * against the answer the source publishes, within the rounding the source uses.

It prints a Markdown report: each input with its source, the network's answers after one
positive test, after two, and under other base rates, and the fixed safety text. It exits 1 if
any check fails, so it can run in CI or before a release.

Needs Java 17+ and mcp/target/unbbayes-mcp.jar (mvn -q -DskipTests package, in mcp/):

    python3 mcp/eval/demo_medical.py               # report on stdout, checks at the end
    python3 mcp/eval/demo_medical.py --out mcp/eval/results/demo-medical-scripted.md

Model-free on purpose: the LLM transcript (with and without the server) is demo-medical.md.
Only the Python standard library is used.
"""
import argparse
import os
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

SAFETY = ("Informational only, not a diagnosis. These numbers come from published studies and "
          "depend on the assumptions listed above. Please talk to a clinician about your own "
          "result. Everything here ran on this computer; nothing was sent anywhere.")

# Each scenario: the inputs with their sources, and the published answer to check against.
# 'published' = (what the source says, the value we expect, the rounding we allow).
# Prevalence marked "illustrative" is NOT a source figure: it is the number a user would bring
# (for example from their risk group), and the demo says so.
SCENARIOS = [
    {
        "name": "Eddy (1982), screening mammography",
        "prevalence": (0.01, "Eddy (1982), textbook example: 1% of women screened"),
        "sensitivity": (0.80, "Eddy (1982): the test detects 80% of cancers"),
        "false_positive": (0.096, "Eddy (1982): 9.6% of women without cancer test positive"),
        "published": ("about 7.7% (physicians guessed about 75%)", 0.077, 0.002, "one"),
        "second_test": True,
        "what_if": [0.005, 0.02],
    },
    {
        "name": "Gigerenzer et al. (2007), natural frequencies",
        "prevalence": (0.01, "Gigerenzer et al. (2007): 1% prevalence"),
        "sensitivity": (0.90, "Gigerenzer et al. (2007): 90% sensitivity"),
        "false_positive": (0.09, "Gigerenzer et al. (2007): 9% false-positive rate"),
        "published": ("about 1 in 10", 0.10, 0.01, "one"),
        "second_test": False,
        "what_if": [],
    },
    {
        "name": "BCSC digital mammography",
        "prevalence": (0.005, "illustrative 0.5% risk, NOT a source figure: use your own age group's "
                              "NCI/SEER risk"),
        "sensitivity": (0.869, "BCSC digital mammography: sensitivity 86.9%"),
        "false_positive": (1 - 0.889, "BCSC digital mammography: specificity 88.9%"),
        "published": None,
        "second_test": False,
        "what_if": [0.01],
    },
    {
        "name": "Cochrane (2025), rapid antigen tests",
        "prevalence": (0.005, "0.5% prevalence, the case behind the published \"60% of positives are false\" (an assumption, not a measured rate)"),
        "sensitivity": (0.55, "Cochrane rapid antigen tests (2025): sensitivity 55.0%"),
        "false_positive": (1 - 0.995, "Cochrane rapid antigen tests (2025): specificity 99.5%"),
        "published": ("about 60% of positive results are false", 0.60, 0.05, "false_share"),
        "second_test": False,
        "what_if": [0.02],
    },
]


def bayes(prevalence, sensitivity, false_positive, positives):
    """P(disease | n positive tests), the tests independent given the disease. By hand, no UnBBayes."""
    sick = prevalence * sensitivity ** positives
    well = (1 - prevalence) * false_positive ** positives
    return sick / (sick + well)


class Run:
    """One scenario's network, built and queried through the MCP tools."""

    def __init__(self, mcp, scenario):
        self.mcp = mcp
        self.s = scenario
        self.calls = []

    def call(self, tool, arguments):
        result = self.mcp.call(tool, arguments)
        if not result["ok"]:
            raise RuntimeError("%s %s failed: %s" % (tool, arguments, result.get("error")))
        self.calls.append((tool, arguments))
        return result

    def build(self, with_second_test):
        s = self.s
        self.call("new_network", {"name": "Medical"})
        self.call("add_node", {"name": "Disease", "states": ["yes", "no"]})
        tests = ["Test1"] + (["Test2"] if with_second_test else [])
        for t in tests:
            self.call("add_node", {"name": t, "states": ["positive", "negative"]})
            self.call("add_edge", {"from": "Disease", "to": t})
            sens, fp = s["sensitivity"][0], s["false_positive"][0]
            self.call("set_cpt", {"node": t, "rows": [
                {"given": {"Disease": "yes"}, "probabilities": [sens, 1 - sens]},
                {"given": {"Disease": "no"}, "probabilities": [fp, 1 - fp]}]})
        self.set_prevalence(s["prevalence"][0])

    def set_prevalence(self, p):
        self.call("set_cpt", {"node": "Disease", "probabilities": [p, 1 - p]})

    def chance(self, positives):
        """P(Disease = yes) with the first `positives` tests positive, from the engine."""
        self.call("clear_evidence", {})
        evidence = {"Test%d" % (i + 1): "positive" for i in range(positives)}
        self.call("set_evidence", {"evidence": evidence})
        r = self.call("query", {"targets": ["Disease"]})
        for p in r["data"]["posteriors"]:
            if p["node"] == "Disease":
                return p["probabilities"][0]
        raise RuntimeError("no posterior for Disease")


def pct(x):
    return "%.1f%%" % (100 * x)


def run_scenario(mcp, s, report, failures):
    run = Run(mcp, s)
    run.build(s["second_test"])
    prev, sens, fp = s["prevalence"][0], s["sensitivity"][0], s["false_positive"][0]

    report.append("## %s\n" % s["name"])
    report.append("| Input | Value | Source |\n|---|---|---|")
    report.append("| Base rate (prevalence) | %s | %s |" % (pct(prev), s["prevalence"][1]))
    report.append("| Sensitivity | %s | %s |" % (pct(sens), s["sensitivity"][1]))
    report.append("| False-positive rate | %s | %s |" % (pct(fp), s["false_positive"][1]))
    report.append("")
    report.append("Assumptions: one disease, the tests depend only on it (they are independent given "
                  "the disease; two scans of the same body may not be), and the figures above apply "
                  "to you.\n")

    def check(label, engine, expected, tolerance):
        ok = abs(engine - expected) <= tolerance
        if not ok:
            failures.append("%s: %s: got %.6f, expected %.6f (tolerance %g)" % (s["name"], label, engine, expected, tolerance))
        return "ok" if ok else "FAIL"

    rows = []
    one = run.chance(1)
    rows.append(("After one positive test", one, bayes(prev, sens, fp, 1)))
    if s["second_test"]:
        rows.append(("After a second positive test", run.chance(2), bayes(prev, sens, fp, 2)))
    for p in s["what_if"]:
        run.set_prevalence(p)
        rows.append(("What if the base rate is %s (one positive test)" % pct(p), run.chance(1), bayes(p, sens, fp, 1)))
    run.set_prevalence(prev)

    report.append("| Question | UnBBayes | Bayes' rule by hand | Match |\n|---|---|---|---|")
    for label, engine, expected in rows:
        report.append("| %s | %s | %s | %s |" % (label, pct(engine), pct(expected), check(label, engine, expected, 1e-5)))
    report.append("")

    if s["published"]:
        text, value, tolerance, kind = s["published"]
        shown = one if kind == "one" else 1 - one
        what = "chance of disease" if kind == "one" else "share of positives that are false"
        result = check("published answer", shown, value, tolerance)
        report.append("Published answer: %s. UnBBayes %s: %s (%s; sources round, so the check allows %s).\n" % (text, what, pct(shown), result, pct(tolerance)))
    return run


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--out", help="also write the report to this file")
    args = ap.parse_args()

    import run_eval  # the MCP client (Mcp) lives with the harness
    if not os.path.exists(run_eval.JAR):
        sys.exit("%s not found: run 'mvn -q -DskipTests package' in mcp/ first" % run_eval.JAR)

    failures = []
    report = ["# Demo: medical base rates, scripted (UnBBayes MCP server)\n",
              "No model in the loop: published inputs go through the MCP tools, and every answer is "
              "checked against Bayes' rule written out by hand and against the source's own published "
              "figure. `python3 mcp/eval/demo_medical.py` reproduces this page.\n"]
    with tempfile.TemporaryDirectory() as root:
        mcp = run_eval.Mcp(root=root)
        try:
            for s in SCENARIOS:
                run_scenario(mcp, s, report, failures)
        finally:
            mcp.close()
    report.append("## Safety\n\n%s\n" % SAFETY)
    report.append("## Checks\n\n%s\n" % ("All checks passed." if not failures else
                                         "FAILED:\n\n" + "\n".join("- " + f for f in failures)))
    text = "\n".join(report)
    print(text)
    if args.out:
        with open(args.out, "w") as f:
            f.write(text)
    sys.exit(1 if failures else 0)


if __name__ == "__main__":
    main()
