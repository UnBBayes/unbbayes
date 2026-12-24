#!/usr/bin/env python3
"""How often H4's rule about the judge hides a true H4, and how often it lets a false one through (#2853). No model runs.

    python3 mcp/eval/r1/simulate_h4.py [--studies 4000]

A simulated study has eight models with the same number of errors. Each error is truly `mapping` or not. The judge finds a share of the
`mapping` ones and calls a share of the others `mapping`; the human is always right. The first model gets H4's verdict from
analysis_h4.verdicts. The table compares it with the interval alone.
"""
import argparse
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import analysis_h4 as h4  # noqa: E402

MODELS = 8


def model(rng, errors, share, found, called):
    """What analysis_h4.verdicts needs of one model's report."""
    truth = [rng.random() < share for _ in range(errors)]
    judge = [rng.random() < (found if t else called) for t in truth]
    read = rng.sample(range(errors), min(errors, max(h4.READ, -(-errors // 5))))
    label = {True: "mapping", False: "numeric"}
    k = sum(judge)
    with_human = k + sum(truth[i] - judge[i] for i in read)
    return {"versions": {h4.MAIN: {"errors": errors, "passed": h4.wilson(k, errors)[0] > 0.5},
                         h4.HUMAN: {"passed": h4.wilson(with_human, errors)[0] > 0.5}},
            "read_by_the_human": len(read), "pairs": [(label[judge[i]], label[truth[i]]) for i in read],
            "agreed_on_mapping_or_not": sum(judge[i] == truth[i] for i in read), "mapping_by_the_human": sum(truth[i] for i in read)}


def shares(studies, *case, seed=1):
    """(share of studies whose interval passes, share whose verdict is "shown")."""
    rng, passed, shown = random.Random(seed), 0, 0
    for _ in range(studies):
        reports = {m: model(rng, *case) for m in range(MODELS)}
        passed += reports[0]["versions"][h4.MAIN]["passed"]
        shown += h4.verdicts(reports)["models"][0] == "shown"
    return passed / studies, shown / studies


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--studies", type=int, default=4000)
    args = p.parse_args()
    print("| Errors | Truly mapping | Judge finds | Judge calls others mapping | Interval passes | H4 shown |")
    print("|---:|---:|---:|---:|---:|---:|")
    for errors in (10, 20, 40):
        for share in (0.9, 0.8, 0.5, 0.4):
            for found, called in ((0.95, 0.05), (0.9, 0.1), (0.95, 0.5)):
                print("| %d | %.0f%% | %.0f%% | %.0f%% | %.1f%% | %.1f%% |" % (
                    (errors, 100 * share, 100 * found, 100 * called) + tuple(100 * x for x in shares(args.studies, errors, share, found, called))))


if __name__ == "__main__":
    main()
