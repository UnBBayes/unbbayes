#!/usr/bin/env python3
"""How often R1's tests show an effect that is really there, or one that isn't, in made-up studies (#2853). No model is run.
The figures in the deviations log of PREREGISTRATION-R1.md come from here.

    python3 mcp/eval/r1/power.py h1|h2 [--studies 400] [--effects shared|own] [--questions 210|420]

A made-up study has the real T1 questions, with their networks and widths. The chance of a right answer is

    expit(a + b * log(width) + network effect + question effect)

- The two effects are normal; their sum has a standard deviation of SD on the log-odds scale, half of the variance each.
- **An accuracy is an average over networks and questions, not that of a typical question:** a and b are set so that the mean
  chance over the real easy questions (width 4 or less) is the first figure, and over the hard ones (8 or more) the second.
- So accuracy falls along the straight line that the analysis fits. H2's power holds only then: the review of #3500 found
  that a fall of 20 points in one step is shown in about 50% of studies.
- H1's accuracies are the same for every width.
- `shared`: a network or question that is hard for one arm is as hard for the other. `own`: each arm has effects of its own.
"""
import argparse
import json
import math
import os

import numpy as np
from scipy import optimize, special

import analysis_h1
import analysis_h2

HERE = os.path.dirname(os.path.abspath(__file__))
SD = 1.0
SEED = 20261224
# (no-tools easy, hard, mcp easy, hard)
H2_CASES = [(.6, .2, 1., 1.), (.6, .2, .99, .99), (.6, .2, .98, .98), (.6, .2, .95, .95), (.6, .2, .90, .90),
            (.6, .2, .99, .94), (.6, .4, .95, .95), (.6, .4, .90, .90), (.5, .35, .95, .95), (.5, .5, .95, .90),
            (.6, .5, .95, .85), (.3, .2, .95, .85)]
# (mcp, pgmpy-code); in the last two mcp really is 3 points worse. The other two arms are at H1_OTHERS.
H1_CASES = [(.99, .99), (.98, .98), (.95, .95), (.90, .90), (.95, .98), (.92, .95)]
H1_OTHERS = {"no-tools": .4, "problog": .9}
_NODES, _WEIGHTS = np.polynomial.hermite_e.hermegauss(41)
_WEIGHTS = _WEIGHTS / _WEIGHTS.sum()


def averaged(logits, sd=SD):
    """The chance of a right answer at each logit, averaged over the network and question effects."""
    return special.expit(np.asarray(logits, float)[:, None] + sd * _NODES[None, :]) @ _WEIGHTS


def line_for(easy, hard, x, is_easy, is_hard):
    """(a, b): the logits a + b * x whose averaged chance is `easy` over the easy questions and `hard` over the hard ones."""
    if easy == hard == 1.0:
        return 50.0, 0.0
    if easy == hard:
        return optimize.brentq(lambda a: averaged([a])[0] - easy, -30, 30), 0.0

    def miss(ab):
        chance = averaged(ab[0] + ab[1] * x)
        return [chance[is_easy].mean() - easy, chance[is_hard].mean() - hard]
    found, _, ok, why = optimize.fsolve(miss, [special.logit((easy + hard) / 2), 0.0], full_output=True)
    if ok != 1:
        raise ValueError("no line gives %s and %s: %s" % (easy, hard, why))
    return tuple(found)


def questions(count=420):
    """T1's first 210 questions, or all 420."""
    with open(os.path.join(HERE, "t1-manifest.json")) as f:
        asked = [q for q in json.load(f)["queries"] if q["block"] <= count // 210]
    return [q["id"] for q in asked], [q["network"] for q in asked], np.array([q["width"] for q in asked])


def effects(rng, network_code):
    """One draw of network effect + question effect per question."""
    part = SD / math.sqrt(2)
    return rng.normal(0, part, network_code.max() + 1)[network_code] + rng.normal(0, part, len(network_code))


def h2_power(case, asked, studies, kind="shared", seed=SEED):
    """The share of made-up studies in which each of H2's tests is passed."""
    ids, networks, width = asked
    code = np.unique(networks, return_inverse=True)[1]
    x = np.log(width) - np.log(width).mean()
    lines = [line_for(*pair, x, width <= 4, width >= 8) for pair in (case[:2], case[2:])]
    rng = np.random.default_rng(seed)
    passed = np.zeros(3)
    for _ in range(studies):
        common = effects(rng, code)
        obs = {}
        for arm, (a, b) in zip(("no-tools", "mcp"), lines):
            chance = special.expit(a + b * x + (common if kind == "shared" else effects(rng, code)))
            for i, right in enumerate(rng.random(len(ids)) < chance):
                obs[arm, ids[i]] = {"share": float(right), "line": {"network": networks[i], "query_width": int(width[i])}}
        r = analysis_h2.fitted(obs)
        passed += [r["no_tools_falls"], r["mcp_equivalent"], r["h2c"]]
    return passed / studies


def h1_power(case, asked, studies, kind="shared", seed=SEED):
    """The share of made-up studies in which each of H1's tests is passed, after Holm's correction."""
    ids, networks, _ = asked
    code = np.unique(networks, return_inverse=True)[1]
    logit = {arm: line_for(p, p, None, None, None)[0] for arm, p in {**H1_OTHERS, "mcp": case[0], "pgmpy-code": case[1]}.items()}
    rng = np.random.default_rng(seed)
    passed = np.zeros(2)
    for _ in range(studies):
        common = effects(rng, code)
        obs = {}
        for arm in analysis_h1.ARMS:
            chance = special.expit(logit[arm] + (common if kind == "shared" else effects(rng, code)))
            for i, right in enumerate(rng.random(len(ids)) < chance):
                obs[arm, ids[i]] = {"share": float(right), "line": {"network": networks[i]}}
        found = analysis_h1.fitted(obs)["passed"]
        passed += [found[test] for test in analysis_h1.TESTS]
    return passed / studies


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("hypothesis", choices=["h1", "h2"])
    ap.add_argument("--studies", type=int, default=400)
    ap.add_argument("--effects", choices=["shared", "own"], default="shared")
    ap.add_argument("--questions", type=int, choices=[210, 420], default=420)
    args = ap.parse_args()
    asked = questions(args.questions)
    if args.hypothesis == "h1":
        print("| mcp | pgmpy-code | not worse than code | better than no-tools |\n|---:|---:|---:|---:|")
        for case in H1_CASES:
            share = h1_power(case, asked, args.studies, args.effects)
            print("| %.0f%% | %.0f%% | %.1f%% | %.0f%% |" % tuple(100 * x for x in (*case, *share)), flush=True)
        return
    print("| no-tools, easy to hard | mcp, easy to hard | no-tools falls | mcp equivalent | H2c |\n|---|---|---:|---:|---:|")
    for case in H2_CASES:
        share = h2_power(case, asked, args.studies, args.effects)
        cells = " | ".join("%.0f%%" % (100 * s) for s in share)
        print("| %.0f%% to %.0f%% | %.0f%% to %.0f%% | %s |" % (*(100 * c for c in case), cells), flush=True)


if __name__ == "__main__":
    main()
