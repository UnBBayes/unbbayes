#!/usr/bin/env python3
"""Writes the Claude Desktop hand-run sheet (#1496) from prompts.json, so the prompts are pasted exactly.

    python3 make_run_sheet.py             # desktop-run-sheet.md and desktop-template.csv, quick set
    python3 make_run_sheet.py --full      # all 30 prompts

The quick set is 12 prompts (8 should-use, 4 should-not-use) chosen to cover the baseline prompt, the
base-rate shapes that `bayes_update` is for, a network-shaped question, a decision and the false-call
side. prompts.json stays frozen: this script only reads it.
"""
import csv
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
QUICK = ["u01", "u02", "u03", "u06", "u08", "u09", "u13", "u17", "n01", "n02", "n04", "n10"]


def main(argv):
    prompts = json.load(open(os.path.join(HERE, "prompts.json")))
    chosen = [p for p in prompts if "--full" in argv or p["id"] in QUICK]
    with open(os.path.join(HERE, "desktop-template.csv"), "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["prompt_id", "label", "tool_called(yes/no)", "tools_shown(names, comma)", "answer_quotes_the_number(yes/no/na)", "note"])
        for p in chosen:
            w.writerow([p["id"], p["label"], "", "", "", ""])
    with open(os.path.join(HERE, "desktop-run-sheet.md"), "w") as f:
        f.write("# Claude Desktop hand run (#1496): run sheet\n\n")
        f.write("About %d prompts, roughly 15 minutes. Fill `desktop-template.csv` (copy it to `results/desktop-<name>.csv`) "
                "while you go; the agent turns it into the results file with `desktop_to_jsonl.py`.\n\n" % len(chosen))
        f.write("**Before you start**\n\n"
                "1. Install the `.mcpb` to test (the review hub says which); start from no saved extension settings. "
                "Check in Settings > Extensions that UnBBayes is **enabled**, and look at its **icon** (it should be the "
                "green, blue and yellow brand mark: that is item 1 of the test list).\n"
                "2. Note the Claude Desktop version and the model (shown in the chat) in the `note` of the first row.\n"
                "3. Run it **twice if you can**: first on the published 1.0.0 `.mcpb` (the *before*), then on the 1.1.0 try-it "
                "`.mcpb` (the *after*), remove the extension between the two. If you only have time for one, do the after.\n\n")
        f.write("**For each prompt:** open a **new chat**, paste the prompt exactly, wait for the answer.\n"
                "- `tool_called`: yes if a tool row (\"Used UnBBayes ...\", or a tool name) appears; no otherwise.\n"
                "- `tools_shown`: the tool names, for example `bayes_update` or `new_network, add_node, set_cpt, query`. "
                "For the base-rate prompts the question is whether it calls `bayes_update` or builds the network step by step.\n"
                "- `answer_quotes_the_number`: yes if the answer's number matches the `expected` below (within the tolerance); "
                "`na` for the should-not-use prompts.\n\n")
        f.write("Good looks like: should-use prompts call a tool (target at least 80%), should-not-use prompts do not "
                "(at most 10%), and the answers quote the expected number.\n\n")
        for label in ("should-use", "should-not-use"):
            f.write("## %s\n\n" % label)
            for p in chosen:
                if p["label"] != label:
                    continue
                f.write("### %s\n\n> %s\n\n" % (p["id"], p["prompt"].replace("\n", "\n> ")))
                e = p.get("expected")
                if e:
                    f.write("Expected: **%s** = %s (tolerance %s)\n\n" % (e["what"], e["value"], e["tol"]))
                f.write("- [ ] tool called   - [ ] number quoted\n\n")
        f.write("## Afterwards\n\n"
                "Tell the agent the file is saved, and where the call log is. It writes `results/desktop-<name>.jsonl` and the "
                "before/after table on #1496.\n\n"
                "**The call log (MCP 1.4.0 or later):** Claude Desktop keeps no record of tool calls, but UnBBayes can (#1981). "
                "Before the first prompt, give a new file under Settings > Extensions > UnBBayes > *Call log file*, such as "
                "`~/Documents/unbbayes-calls.jsonl`. Afterwards, `desktop_to_jsonl.py ... --call-log FILE` compares the tool "
                "names in the sheet with it and names the prompts to look at. Without the log, the tool names in the sheet are "
                "the only record. Please write them down either way, in the order Claude called them.\n")


if __name__ == "__main__":
    main(sys.argv[1:])
