#!/usr/bin/env python3
"""How often H7's test on the should-use prompts is passed (#2853), in simulated studies. No model runs.

    python3 mcp/eval/r1/simulate_h7.py [--studies 5000]

Twenty prompts with three runs each per server. Each prompt has its own chance of a call, spread around the client's mean with 1.0; 1.1 moves
a share of what is missing to a call.
"""
import argparse
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import analysis_h7 as h7  # noqa: E402

CASES = ((0.2, 0.2), (0.5, 0.5), (0.8, 0.8), (0.2, 0.5), (0.2, 0.8), (0.5, 0.8), (0.5, 0.95), (0.7, 0.95), (0.8, 0.95))


def passed(studies, before, after, seed=1, prompts=20, spread=2.0):
    rng, count = random.Random(seed), 0
    for _ in range(studies):
        pairs = []
        for _ in range(prompts):
            chance = rng.betavariate(before * spread, (1 - before) * spread)
            later = chance + (1 - chance) * (after - before) / (1 - before)
            runs = [{r: rng.random() < c for r in range(1, h7.REPEATS + 1)} for c in (chance, later)]
            pairs.append((h7.called(runs[0], True), h7.called(runs[1], False)))
        count += h7.mcnemar(pairs)["passed"]
    return count / studies


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--studies", type=int, default=5000)
    n = p.parse_args().studies
    print("| Call rate with 1.0 | With 1.1 | Test passed |\n|---:|---:|---:|")
    for before, after in CASES:
        print("| %.0f%% | %.0f%% | %.1f%% |" % (100 * before, 100 * after, 100 * passed(n, before, after)))


if __name__ == "__main__":
    main()
