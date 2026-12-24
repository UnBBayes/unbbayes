"""Prints the study's two tables and its largest differences between arms from runs.csv: python3 tables.py"""
import collections
import csv
import pathlib
import re
import statistics

runs = collections.defaultdict(list)
for r in csv.DictReader(open(pathlib.Path(__file__).with_name("runs.csv"))):
    if r["kind"] == "timed":
        runs[r["model"], r["arm"], int(r["n"])].append(r)


def med(key, col):
    return f"{statistics.median(int(r[col]) for r in runs[key]):,.0f}" if key in runs else "not run"


print("| Model | N | Largest clique (cells) | Time (ms) | Heap (MB) |\n|---|---|---|---|---|")
for model, sizes in (("or", (8, 16, 20, 24)), ("procurement", (8, 16, 20, 24)), ("startrek", (2, 4, 5, 6, 24))):
    for n in sizes:
        cells = [" / ".join(med((model, a, n), c) for a in ("default", "noisymax", "chain"))
                 for c in ("largest_clique", "ms_total", "peak_heap_mb")]
        print(f"| {model} | {n} | " + " | ".join(cells) + " |")

print("\n| Ships | Nodes | Up to the grounded network (ms) | Chain and junction tree (ms) |\n|---|---|---|---|")
for n in (2, 6, 12, 24):
    rs = runs["startrek", "chain", n]
    ground = statistics.median(int(r["ms_ground"]) for r in rs)
    rest = statistics.median(int(r["ms_total"]) - int(r["ms_ground"]) for r in rs)
    print(f"| {n} | {rs[0]['nodes']} | {ground:.0f} | {rest:.0f} |")


def posteriors(r):
    return {(i, s): float(v) for i, part in enumerate(r["posteriors"].split(" | "))
            for s, v in re.findall(r"(\w+)=([\d.E-]+)", part)}


print()
worst = collections.Counter()
for (model, arm, n), rs in runs.items():
    if arm != "default" and (model, "default", n) in runs:
        ref = posteriors(runs[model, "default", n][0])
        for r in rs:
            p = posteriors(r)
            assert p.keys() == ref.keys()
            worst[model, arm] = max(worst[model, arm], *(abs(p[k] - ref[k]) for k in ref))
for k, v in sorted(worst.items()):
    print(*k, f"{v:.1e}")
