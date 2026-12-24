#!/usr/bin/env python3
"""How often H6's two parts are shown when they are true and when they aren't (#2853), in simulated studies. No model runs.

    python3 mcp/eval/r1/simulate_h6.py [--studies 3000]

The slope: residuals of about 0.05 with a long tail, a true growth per turn, and how much that growth differs between the four
conversations. The bound: residuals of an engine whose answers are exact, rounded, or now and then wrong by 0.2.
"""
import argparse
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import analysis_h6 as h6  # noqa: E402

GROWTH = ((0, 0), (0, 0.005), (0, 0.01), (0.005, 0), (0.01, 0), (0.01, 0.005), (0.02, 0.005))
ENGINES = {"exact": lambda r: r.uniform(0, 1e-6), "rounded to 3 decimals": lambda r: r.uniform(0, 0.0015),
           "rounded to 2 decimals": lambda r: abs(r.uniform(-0.005, 0.005) + r.uniform(-0.005, 0.005)),
           "wrong by 0.2 in 5% (mean 0.01)": lambda r: 0.2 * (r.random() < 0.05),
           "wrong by 0.2 in 10% (mean 0.02)": lambda r: 0.2 * (r.random() < 0.1)}


def growing(rng, growth, differs):
    table = {}
    for c in "abcd":
        size, own = rng.uniform(0.5, 1.5), rng.gauss(growth, differs)
        table[c] = {t: max(0.0, 0.05 * size * rng.expovariate(1) + own * (t - h6.TURNS[0])) for t in h6.TURNS}
    return table


def shown(studies, growth, differs, seed=1):
    """The shares of studies that pass the test of the registered model, the one by conversation, and both."""
    rng, tests, count = random.Random(seed), (h6.REGISTERED, h6.BY_CONVERSATION), [0, 0, 0]
    for _ in range(studies):
        r = h6.slopes(growing(rng, growth, differs))
        passed = [r[t]["passed"] for t in tests]
        count = [c + p for c, p in zip(count, passed + [all(passed)])]
    return [c / studies for c in count]


def bounded(studies, residual, seed=1):
    """The share of studies whose upper bound is below 0.01 at every turn."""
    rng = random.Random(seed)
    tables = ({c: {t: residual(rng) for t in h6.TURNS} for c in "abcd"} for _ in range(studies))
    return sum(all(b["upper"] < h6.BOUND for b in h6.bounds(t).values()) for t in tables) / studies


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--studies", type=int, default=3000)
    n = p.parse_args().studies
    print("| Growth per turn | Differs between conversations by | Registered model | By conversation | Both |\n|---:|---:|---:|---:|---:|")
    for growth, differs in GROWTH:
        print("| %g | %g | %.1f%% | %.1f%% | %.1f%% |" % ((growth, differs) + tuple(100 * x for x in shown(n, growth, differs))))
    print("\n| Engine | Bound below 0.01 at every turn |\n|---|---:|")
    for name, residual in ENGINES.items():
        print("| %s | %.1f%% |" % (name, 100 * bounded(n, residual)))


if __name__ == "__main__":
    main()
