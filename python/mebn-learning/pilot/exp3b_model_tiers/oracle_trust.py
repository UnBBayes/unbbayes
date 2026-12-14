"""Experiment 3, supplement. Run: uv run python exp3_real_llm_prior/oracle_trust.py

Needs the elicitations in results/elicit/ and the main run's results/raw.json.

1. How each model's stated probabilities are spread over true and false candidate slots.
2. A check of approach.md, Proposition 4. The proposition says that, with enough data, the learned
   trust tends to the value that maximises the PRIOR probability of the true slot sets: a
   calibration slope of the elicitor on these questions, which involves no data at all. Here that
   "oracle" trust is computed from the statements and the plausible structures alone and set next
   to (a) the trust the learner transferred from sampled data of the other three domains and
   (b) the trust it learned inside each domain at the largest sample size.
"""
from __future__ import annotations

import glob
import json
import math
import os

import numpy as np
from scipy.special import logsumexp

from run import DOMAINS, build, cands, score_dataset
from mebnlearn.core import log_prior, slot_logits

HERE = os.path.dirname(__file__)
GRID = np.linspace(0.0, 4.0, 17)  # the grid of the main run


def families(name):
    """The enumerated parent sets of every child of a domain (data are irrelevant here: only the
    list of sets and the truth are used) and, for each, the index set of the true slot set."""
    fams, truth, children = score_dataset(1, name, False, 10)
    out = []
    for fs, t, child in zip(fams, truth, children):
        hit = (fs.member == t).all(axis=1)
        assert hit.any(), (name, child)  # the true slot set is among the enumerated sets
        out.append((fs, t, child, hit, -math.log(len(fs.slots))))
    return out


def oracle_surface(fam_list, elic_by_family):
    """log prior probability of the true slot sets, summed over families, on the trust grid."""
    surf = np.zeros((len(GRID), len(GRID)))
    for i, lp_ in enumerate(GRID):
        for j, ln_ in enumerate(GRID):
            tot = 0.0
            for (fs, t, child, hit, base), pi in zip(fam_list, elic_by_family):
                tot += logsumexp(log_prior(fs, slot_logits(pi, base, lp_, ln_))[hit])
            surf[i, j] = tot
    return surf


def summarise(surf):
    i, j = np.unravel_index(np.argmax(surf), surf.shape)
    near = surf >= surf.max() - 2.0  # trust values within 2 log units of the best
    ii, jj = np.where(near)
    return (GRID[i], GRID[ii].min(), GRID[ii].max()), (GRID[j], GRID[jj].min(), GRID[jj].max()), surf.max() - surf[0, 0]


def main():
    fam = {name: families(name) for name in DOMAINS}
    raw = json.load(open(os.path.join(HERE, "results", "raw.json")))
    out = ["# Experiment 3, supplement: the statements, and the trust they deserve", "",
           "## 1. Stated probabilities on true and false candidate slots", "",
           "| model | candidates | true | true stated > 0.5 | true stated < 0.1 | false stated > 0.5 | false stated > 0.8 | false stated < 0.1 | mean stated logit |",
           "|---|---|---|---|---|---|---|---|---|"]
    table2 = ["## 2. Oracle trust (statements and truth only) against learned trust (data)", "",
              "Trust is (assertions, denials). 'Oracle' maximises the prior probability of the true slot sets over the grid 0 to 4; "
              "the bracket is the range within 2 log units of the maximum. 'Gain' is the log prior probability of the truth at the "
              "oracle trust minus that at trust 0.", "",
              "| model | oracle, assertions | oracle, denials | gain | oracle on three domains (range over held-out domain) | transferred by the learner (range) | learned inside a domain, largest size (median) |",
              "|---|---|---|---|---|---|---|"]
    for path in sorted(glob.glob(os.path.join(HERE, "results", "elicit", "*.json"))):
        model = os.path.basename(path)[:-5]
        elic = json.load(open(path))
        pis = {name: [np.array(elic[name][child]["pi"]) for (_, _, child, _, _) in fam[name]] for name in DOMAINS}
        # --- table 1
        tp = np.concatenate([p[t] for name in DOMAINS for (_, t, _, _, _), p in zip(fam[name], pis[name])])
        fp = np.concatenate([p[~t] for name in DOMAINS for (_, t, _, _, _), p in zip(fam[name], pis[name])])
        allp = np.concatenate([tp, fp])
        out.append(f"| {model} | {len(allp)} | {len(tp)} | {(tp > 0.5).sum()} | {(tp < 0.1).sum()} | {(fp > 0.5).sum()} | "
                   f"{(fp > 0.8).sum()} | {(fp < 0.1).sum()} | {np.mean(np.log(allp) - np.log1p(-allp)):+.2f} |")
        # --- table 2
        all_f = [f for name in DOMAINS for f in fam[name]]
        all_p = [p for name in DOMAINS for p in pis[name]]
        (a, alo, ahi), (d, dlo, dhi), gain = summarise(oracle_surface(all_f, all_p))
        loo = []
        for held in DOMAINS:
            f3 = [f for name in DOMAINS if name != held for f in fam[name]]
            p3 = [p for name in DOMAINS if name != held for p in pis[name]]
            (a3, _, _), (d3, _, _), _ = summarise(oracle_surface(f3, p3))
            loo.append((a3, d3))
        tr = [tuple(v) for v in raw["transfers"][model].values()]
        big = max(r["scale"] for r in raw["rows"])
        eb = np.array([r["lam"] for r in raw["rows"] if r["model"] == model and r["arm"] == "EB" and not r["twin"] and r["scale"] == big])
        rng_ = lambda xs: f"{min(xs):g} to {max(xs):g}" if min(xs) != max(xs) else f"{min(xs):g}"
        table2.append(f"| {model} | {a:g} [{alo:g}, {ahi:g}] | {d:g} [{dlo:g}, {dhi:g}] | {gain:.1f} | "
                      f"({rng_([x for x, _ in loo])}, {rng_([y for _, y in loo])}) | ({rng_([x for x, _ in tr])}, {rng_([y for _, y in tr])}) | "
                      f"({np.median(eb[:, 0]):g}, {np.median(eb[:, 1]):g}) |")
    out += [""] + table2 + ["", "The in-domain column uses the main run's `EB` arm, whose grid stops at 3 and whose hyperprior (rate 0.5) pulls towards 0.", ""]
    with open(os.path.join(HERE, "results", "oracle_trust.md"), "w") as f:
        f.write("\n".join(out))
    print("\n".join(out))


if __name__ == "__main__":
    main()
