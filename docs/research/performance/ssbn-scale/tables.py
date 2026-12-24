"""Prints the study's tables and its largest differences between arms from runs.csv: python3 tables.py

The kind "timed" is the first set of runs, and "later" the second one, with newer code: StarTrek, and the chains that the engine builds.
Runs of different sets aren't compared or put together."""
import collections
import csv
import pathlib
import re
import statistics

runs = collections.defaultdict(list)
for r in csv.DictReader(open(pathlib.Path(__file__).with_name("runs.csv"))):
    if r["kind"] in ("timed", "later"):
        runs[r["kind"], r["model"], r["arm"], int(r["n"])].append(r)


def med(key, col):
    return f"{statistics.median(int(r[col]) for r in runs[key]):,.0f}" if key in runs else "not run"


print("| Model | N | Largest clique (cells) | Time (ms) | Heap (MB) |\n|---|---|---|---|---|")
for kind, model, sizes in (("timed", "or", (8, 16, 20, 24)), ("timed", "procurement", (8, 16, 20, 24)),
                           ("later", "startrek", (2, 4, 5, 6, 24))):
    for n in sizes:
        cells = [" / ".join(med((kind, model, a, n), c) for a in ("default", "noisymax", "chain"))
                 for c in ("largest_clique", "ms_total", "peak_heap_mb")]
        print(f"| {model} | {n} | " + " | ".join(cells) + " |")

print("\n| Model | N | Largest clique (cells) | Time (ms) | Heap (MB) |\n|---|---|---|---|---|")
for model, sizes in (("or", (8, 16, 20, 24, 100)), ("procurement", (8, 16, 20, 24, 100)), ("startrek", (2, 3, 4, 5, 6, 12, 24))):
    for n in sizes:
        cells = [" / ".join(med(("later", model, a, n), c) for a in ("default", "script"))
                 for c in ("largest_clique", "ms_total", "peak_heap_mb")]
        print(f"| {model} | {n} | " + " | ".join(cells) + " |")

print("\n| Ships | Nodes | Up to the grounded network (ms) | Chain and junction tree (ms) |\n|---|---|---|---|")
for n in (2, 6, 12, 24):
    rs = runs["later", "startrek", "chain", n]
    ground = statistics.median(int(r["ms_ground"]) for r in rs)
    rest = statistics.median(int(r["ms_total"]) - int(r["ms_ground"]) for r in rs)
    print(f"| {n} | {rs[0]['nodes']} | {ground:.0f} | {rest:.0f} |")


def posteriors(r):
    return {(i, s): float(v) for i, part in enumerate(r["posteriors"].split(" | "))
            for s, v in re.findall(r"(\w+)=([\d.E-]+)", part)}


print()
worst = collections.Counter()


def compare(kind, model, arm, reference):
    """The largest difference between two arms, over the sizes that both have."""
    for n in {k[3] for k in runs if k[:3] == (kind, model, arm)} & {k[3] for k in runs if k[:3] == (kind, model, reference)}:
        ref = posteriors(runs[kind, model, reference, n][0])
        for r in runs[kind, model, arm, n]:
            p = posteriors(r)
            assert p.keys() == ref.keys()
            worst[kind, model, arm, reference] = max(worst[kind, model, arm, reference], *(abs(p[k] - ref[k]) for k in ref))


for kind, model, arm in sorted({k[:3] for k in runs}):
    if arm != "default":
        compare(kind, model, arm, "default")
compare("later", "startrek", "script", "chain")  # up to 24 ships, where today's table can't be built
for (kind, model, arm, reference), v in sorted(worst.items()):
    print(kind, model, arm, "against", reference, f"{v:.1e}")
