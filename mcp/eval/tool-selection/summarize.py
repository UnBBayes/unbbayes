#!/usr/bin/env python3
"""Summary table of tool-selection runs (UnBBayes#1496): results/*.jsonl in, Markdown out.

    summarize.py results/before-1.0.0-*.jsonl results/after-*.jsonl

Per file and arm: the tool-call rate on should-use prompts (target >= 80%), the false-call rate on should-not-use
prompts (target <= 10%), and how often a should-use answer quotes the computed number (the run's own check).
"""
import collections, json, sys

rows = []
for path in sys.argv[1:]:
    for line in open(path):
        r = json.loads(line)
        if r.get("excluded"):           # the client failed twice: no answer to count
            continue
        rows.append((path.split("/")[-1].replace(".jsonl", ""), r))
agg = collections.OrderedDict()
for name, r in rows:
    a = agg.setdefault((name, r["arm"]), collections.Counter())
    a[r["label"] + "_n"] += 1
    a[r["label"] + "_called"] += 1 if r["tool_called"] else 0
    if r["label"] == "should-use":
        a["quote_n"] += 1 if r.get("quotes_expected") is not None else 0
        a["quote_ok"] += 1 if r.get("quotes_expected") else 0
        a["cost"] += r.get("cost_usd") or 0
print("| run | arm | server | should-use called | should-not-use called | answers quote the number |")
print("|---|---|---|---|---|---|")
servers = {(n, r["arm"]): r.get("server_version") for n, r in rows}
for (name, arm), a in agg.items():
    su, sn = a["should-use_n"], a["should-not-use_n"]
    print("| %s | %s | %s | %d/%d (%.0f%%) | %d/%d (%.0f%%) | %d/%d |" % (
        name, arm, servers[(name, arm)] or "-", a["should-use_called"], su, 100.0 * a["should-use_called"] / max(su, 1),
        a["should-not-use_called"], sn, 100.0 * a["should-not-use_called"] / max(sn, 1), a["quote_ok"], a["quote_n"]))
