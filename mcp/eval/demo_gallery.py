#!/usr/bin/env python3
"""Scripted gallery-model demo for the UnBBayes MCP server (issue #1314).

The same flow an agent follows when it answers a question about a gallery network, without a model
in the loop: open the Insurance network (examples/gallery/bnlearn/insurance.net), enter evidence,
query, and compare every number the server returns with the reference marginals that
tools/gallery/make_reference_marginals.py computed with pgmpy 1.1.2 (exact variable elimination, on
bnlearn's BIF copy of the same network). Two implementations that agree check the file reading and
the inference at once.

It prints a Markdown report and exits 1 if any check fails. Needs Java 17+ and mcp/target/unbbayes-mcp.jar
(mvn -q -DskipTests package, in mcp/):

    python3 mcp/eval/demo_gallery.py
    python3 mcp/eval/demo_gallery.py --out mcp/eval/results/demo-gallery-scripted.md

Only the Python standard library is used. The Claude Code and Claude Desktop transcripts of the same
question are in docs/developer/mcp-demo-gallery.md.
"""
import argparse
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
REPO = os.path.abspath(os.path.join(HERE, "..", ".."))
GALLERY = os.path.join(REPO, "examples", "gallery", "bnlearn")
FIXTURE = os.path.join(REPO, "tools", "gallery", "tests", "fixtures", "insurance.marginals.json")

TOLERANCE = 1e-4  # the reference is exact; this leaves room for the file's own rounding only

# The question, in the words a user would use, and the evidence that answers it.
QUESTION = ("A teenage driver has just had a severe accident. How likely is it that the repair bill "
            "of their own car is $10,000 or more?")
EVIDENCE = {"Age": "Adolescent", "Accident": "Severe"}
TARGET = "ThisCarCost"
AT_LEAST_TEN_THOUSAND = ["TenThou", "HundredThou", "Million"]


def reference(evidence):
    """The pgmpy marginals stored for exactly this evidence ({} for none)."""
    with open(FIXTURE) as f:
        data = json.load(f)
    for q in data["queries"]:
        if q["evidence"] == evidence:
            return q["marginals"], data["pgmpy_version"]
    raise RuntimeError("no reference marginals for evidence %r in %s" % (evidence, FIXTURE))


def pct(x):
    return "%.2f%%" % (100 * x)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--out", help="also write the report to this file")
    args = ap.parse_args()

    import run_eval  # the MCP client (Mcp) lives with the harness
    if not os.path.exists(run_eval.JAR):
        sys.exit("%s not found: run 'mvn -q -DskipTests package' in mcp/ first" % run_eval.JAR)

    failures = []
    calls = []

    mcp = run_eval.Mcp(root=GALLERY)
    try:
        def call(tool, arguments):
            result = mcp.call(tool, arguments)
            calls.append((tool, arguments))
            if not result["ok"]:
                raise RuntimeError("%s %s failed: %s" % (tool, arguments, result.get("error")))
            return result

        call("open_network", {"path": "insurance.net"})
        call("set_evidence", {"evidence": EVIDENCE})
        answer = call("query", {"targets": [TARGET]})
    finally:
        mcp.close()

    engine = {}
    for p in answer["data"]["posteriors"]:
        engine[p["node"]] = dict(zip(p["states"], p["probabilities"])) if "states" in p else None
    if engine.get(TARGET) is None:
        raise RuntimeError("the query result has no state names: %r" % answer["data"])

    marginals, pgmpy_version = reference(EVIDENCE)
    ref = marginals[TARGET]

    report = ["# Demo: a gallery network through the MCP server, scripted\n",
              "No model in the loop. `python3 mcp/eval/demo_gallery.py` reproduces this page.\n",
              "**Network:** Insurance (27 nodes), from the gallery, `examples/gallery/bnlearn/insurance.net`; "
              "Binder, Koller, Russell and Kanazawa (1997), via the bnlearn repository.\n",
              "**Question:** %s\n" % QUESTION,
              "**Tool calls:** " + ", ".join("`%s`" % c[0] for c in calls) + "\n",
              "| State of `%s` | UnBBayes | pgmpy %s | Match |\n|---|---|---|---|" % (TARGET, pgmpy_version)]
    for state, value in engine[TARGET].items():
        ok = abs(value - ref[state]) <= TOLERANCE
        if not ok:
            failures.append("%s=%s: engine %.6f, pgmpy %.6f" % (TARGET, state, value, ref[state]))
        report.append("| %s | %s | %s | %s |" % (state, pct(value), pct(ref[state]), "ok" if ok else "FAIL"))
    big = sum(engine[TARGET][s] for s in AT_LEAST_TEN_THOUSAND)
    big_ref = sum(ref[s] for s in AT_LEAST_TEN_THOUSAND)
    if abs(big - big_ref) > TOLERANCE:
        failures.append("at least $10,000: engine %.6f, pgmpy %.6f" % (big, big_ref))
    report.append("")
    report.append("**Answer:** the repair bill is $10,000 or more with probability **%s** "
                  "(`TenThou` + `HundredThou` + `Million`; pgmpy: %s).\n" % (pct(big), pct(big_ref)))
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
