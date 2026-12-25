"""Prints the tables of docs/design/lpd2.md ("A chain of numeric nodes") from runs.csv."""
import csv
import pathlib
import statistics

RUNS = list(csv.DictReader(open(pathlib.Path(__file__).with_name("runs.csv"))))
BINS = ("16", "32", "64")


def pick(**want):
    return [r for r in RUNS if all(r[k] == v for k, v in want.items())]


def error(rows, column="probability_error"):
    return [float(r[column]) for r in rows]


print("| Chain, steps | Question | 16 bins | 32 bins | 64 bins |\n|---|---|---|---|---|")
for chain in ("walk", "steady", "fine"):
    for steps in ("10", "40"):
        for question in ("prior", "start", "readings"):
            cells = [statistics.median(error(pick(chain=chain, steps=steps, question=question, bins=b))) for b in BINS]
            print(f"| {chain}, {steps} | {question} | " + " | ".join(f"{c:.4f}" for c in cells) + " |")

print("\n| Readings, all chains | 16 bins | 32 bins | 64 bins |\n|---|---|---|---|")
for wide in ("false", "true"):
    rows = [pick(question="readings", bins=b, wide_bin=wide) for b in BINS]
    print(f"| wide_bin={wide}: runs | " + " | ".join(str(len(r)) for r in rows) + " |")
    print(f"| wide_bin={wide}: largest error of a probability | " + " | ".join(f"{max(error(r)):.2f}" for r in rows) + " |")
    print(f"| wide_bin={wide}: largest error of the average, in sd | "
          + " | ".join(f"{max(error(r, 'average_error_in_sd')):.2f}" for r in rows) + " |")
print("\n| | 16 bins | 32 bins | 64 bins |\n|---|---|---|---|")
print("| Largest table | " + " | ".join(max((r["largest_table"] for r in pick(bins=b)), key=int) for b in BINS) + " |")
