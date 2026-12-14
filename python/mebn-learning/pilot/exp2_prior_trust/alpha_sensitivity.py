"""Experiment 2, supplement. Run: uv run python exp2_prior_trust/alpha_sensitivity.py

Two checks of approach.md, Proposition 2, that the main run does not cover:

1. The constant of the expansion depends on the BDeu equivalent sample size ``alpha``, and it sits
   in the exponent of the override sample size N*. Simulated N* against the closed form for
   alpha = 0.1, 1 and 10.
2. The whole curve, not only its half-way point: the probability that a superfluous parent asserted
   with prior log-odds ``kappa`` is still in the model at sample size N, against the chi-square
   tail P(chi2_1 > log N - 2 (kappa + c)) and its closed-form approximation.

Setting as in Part A of run.py: binary child with P(Y=1) = 0.3, binary candidate parent with
P(X=1) = 0.5, independent of the child; d = 1.
"""
from __future__ import annotations

import math
import os

import numpy as np
from scipy.stats import chi2

from run import _c, crossing, log_bf_binary

HERE = os.path.dirname(__file__)


def constant(alpha: float) -> float:
    """c in log BF = 0.5 chi2_1 - 0.5 log N + c + o(1): two rows of N/2 with a = alpha/4 against one
    row of N with a = alpha/2."""
    return math.log(2) + 2 * _c(alpha / 4, 0.3) - _c(alpha / 2, 0.3)


def main():
    rng = np.random.default_rng(11)
    reps = 20000
    ns = np.unique(np.round(2 ** np.arange(3, 21.01, 0.5)).astype(int))
    out = ["# Experiment 2, supplement: equivalent sample size and the keep-probability curve", "",
           "## 1. Override sample size N* against the equivalent sample size alpha", "",
           "| alpha | constant c | kappa | N* simulated | N* predicted | ratio |", "|---|---|---|---|---|---|"]
    kappas = {0.1: (5.0, 6.0, 7.0, 8.0), 1.0: (3.0, 4.0, 5.0, 6.0), 10.0: (2.0, 3.0, 4.0, 5.0)}
    bfs_alpha1 = None
    for alpha, ks in kappas.items():
        bfs = [log_bf_binary(rng, int(n), (0.3, 0.3), reps, alpha=alpha) for n in ns]
        if alpha == 1.0:
            bfs_alpha1 = bfs
        c = constant(alpha)
        for kappa in ks:
            frac = np.array([(b + kappa > 0).mean() for b in bfs])
            sim = math.exp(crossing(ns, frac))
            pred = math.exp(2 * (kappa + c) + chi2.median(1))
            out.append(f"| {alpha:g} | {c:+.3f} | {kappa:g} | {sim:,.0f} | {pred:,.0f} | {sim / pred:.2f} |")
    out += ["", "The same statement strength is overridden after very different amounts of data depending on "
            "alpha: the constant moves N* by a factor exp(2 (c' - c)).", ""]

    out += ["## 2. Probability that a superfluous parent asserted with kappa = 3 is kept (alpha = 1)", "",
            "| N | simulated | chi-square tail | closed-form approximation |", "|---|---|---|---|"]
    kappa, c = 3.0, constant(1.0)
    for n, b in zip(ns, bfs_alpha1):
        if n not in (256, 1024, 4096, 16384, 65536, 262144, 1048576):
            continue
        t = math.log(n) - 2 * (kappa + c)
        tail = float(chi2.sf(t, 1)) if t > 0 else 1.0
        approx = math.exp(kappa + c) * math.sqrt(2 / (math.pi * n * t)) if t > 0 else float("nan")
        out.append(f"| {n:,} | {(b + kappa > 0).mean():.4f} | {tail:.4f} | {approx:.4f} |")
    out += ["", "The keep-probability falls a little faster than N^(-1/2): 64 times more data divide it by 11 to 12. "
            "The closed-form approximation is an upper bound that is loose near N* and within 10 to 20 percent beyond 16,000.", ""]
    os.makedirs(os.path.join(HERE, "results"), exist_ok=True)
    with open(os.path.join(HERE, "results", "alpha_sensitivity.md"), "w") as f:
        f.write("\n".join(out))
    print("\n".join(out))


if __name__ == "__main__":
    main()
