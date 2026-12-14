"""Experiment 5: can a latent entity attribute proposed from outside (an LLM, an expert) be learned and trusted?

Model (one MFrag with a hidden resident node): every entity p has a hidden binary attribute L(p),
K_p observed binary "instance" children O(o) reached through a one-to-many relation (all with the
same LPD: exchangeable), and optionally one direct observed child D(p).

  L(p) ~ Bernoulli(pi);  O(o) | L(p) ~ Bernoulli(a[L]);  D(p) | L(p) ~ Bernoulli(b[L])

Part A  identifiability by relational replication: how many instance children are needed?
        (prediction from the classical result on binomial mixtures: K >= 3 for a binary latent)
Part B  anchors: an order constraint ("O is more likely when L holds", "L is the rare state")
        fixes the meaning of the latent state; elicited magnitudes used as a Beta prior help at
        small n and are overridden at large n when they are wrong.
Part C  does the latent attribute earn its place? Model comparison (BIC) against no latent,
        on data with and without a real latent attribute.

Run:  uv run python exp5_anchored_latent/run.py        (about 1 minute)
"""
from __future__ import annotations

import argparse
import json
import math
import os

import numpy as np

HERE = os.path.dirname(__file__)
TRUE = dict(pi=0.2, a=(0.15, 0.6), b=(0.1, 0.5))


def simulate(rng, n, K, with_d=True, latent=True, p=TRUE):
    """Returns per-entity sufficient statistics (k = number of O=1, K, d) and the hidden L."""
    L = (rng.random(n) < p["pi"]).astype(int) if latent else np.zeros(n, dtype=int)
    Ks = np.full(n, K) if isinstance(K, int) else rng.choice(K, size=n)
    k = rng.binomial(Ks, np.array(p["a"])[L])
    d = (rng.random(n) < np.array(p["b"])[L]).astype(int) if with_d else None
    return k, Ks, d, L


def loglik_terms(theta, k, Ks, d):
    pi, a0, a1, b0, b1 = theta
    l1 = math.log(pi) + k * math.log(a1) + (Ks - k) * math.log(1 - a1)
    l0 = math.log(1 - pi) + k * math.log(a0) + (Ks - k) * math.log(1 - a0)
    if d is not None:
        l1 = l1 + d * math.log(b1) + (1 - d) * math.log(1 - b1)
        l0 = l0 + d * math.log(b0) + (1 - d) * math.log(1 - b0)
    return l0, l1


def em(k, Ks, d, init, prior=None, iters=500, tol=1e-9):
    """EM for the two-class model; ``prior`` holds Beta pseudo-counts (s1, s0) per parameter (MAP-EM)."""
    theta = np.clip(np.array(init, dtype=float), 1e-3, 1 - 1e-3)
    prior = prior or {}
    last = -np.inf
    for _ in range(iters):
        l0, l1 = loglik_terms(theta, k, Ks, d)
        m = np.maximum(l0, l1)
        ll = float((m + np.log(np.exp(l0 - m) + np.exp(l1 - m))).sum())
        w = 1.0 / (1.0 + np.exp(l0 - l1))  # P(L = 1 | data of p)

        def est(num, den, key):
            s1, s0 = prior.get(key, (0.0, 0.0))
            return (num + s1) / (den + s1 + s0)

        pi = est(w.sum(), len(w), "pi")
        a1 = est((w * k).sum(), (w * Ks).sum(), "a1")
        a0 = est(((1 - w) * k).sum(), ((1 - w) * Ks).sum(), "a0")
        if d is not None:
            b1 = est((w * d).sum(), w.sum(), "b1")
            b0 = est(((1 - w) * d).sum(), (1 - w).sum(), "b0")
        else:
            b1 = b0 = 0.5
        theta = np.clip(np.array([pi, a0, a1, b0, b1]), 1e-6, 1 - 1e-6)
        if abs(ll - last) < tol * max(1.0, abs(ll)):
            break
        last = ll
    return theta, ll, w


def auroc(score, label):
    pos, neg = score[label == 1], score[label == 0]
    if len(pos) == 0 or len(neg) == 0:
        return float("nan")
    order = np.argsort(np.concatenate([pos, neg]), kind="mergesort")
    ranks = np.empty(len(order)); ranks[order] = np.arange(1, len(order) + 1)
    # average ranks for ties
    allv = np.concatenate([pos, neg])
    _, inv, cnt = np.unique(allv, return_inverse=True, return_counts=True)
    sums = np.bincount(inv, weights=ranks)
    ranks = (sums / cnt)[inv]
    return float((ranks[:len(pos)].sum() - len(pos) * (len(pos) + 1) / 2) / (len(pos) * len(neg)))


def part_a(rng, reps):
    """Parameter recovery at large n, random restarts, by number of instance children."""
    rows = []
    n = 100_000
    for with_d in (False, True):
        for K in (1, 2, 3, 5):
            errs, spread = [], []
            for _ in range(reps):
                k, Ks, d, _ = simulate(rng, n, K, with_d)
                sols = []
                for _ in range(6):  # random restarts
                    init = rng.uniform(0.05, 0.95, 5)
                    th, ll, _ = em(k, Ks, d, init, iters=1500, tol=1e-12)
                    if th[2] < th[1]:  # report in the canonical labelling (a1 > a0)
                        th = np.array([1 - th[0], th[2], th[1], th[4], th[3]])
                    sols.append((ll, th))
                best = max(s[0] for s in sols)
                good = [th for ll, th in sols if ll > best - 1e-4 * n * 1e-3]  # same likelihood up to 1e-7 per entity
                errs.append(abs(good[0][2] - TRUE["a"][1]) + abs(good[0][1] - TRUE["a"][0]) + abs(good[0][0] - TRUE["pi"]))
                spread.append(float(np.ptp([g[2] for g in good])))  # range of a1 among equally good solutions
            rows.append(dict(with_d=with_d, K=K, err=float(np.mean(errs)), spread=float(np.mean(spread))))
    return rows


def part_b(rng, reps):
    rows = []
    Kdist = [1, 2, 3, 4, 5, 6]  # varying number of related instances
    for n in (30, 100, 300, 1000, 3000, 10000):
        for arm in ("EM, random start", "EM, order anchor", "MAP-EM, elicited prior (good)", "MAP-EM, elicited prior (wrong)"):
            aucs, errs, flipped = [], [], []
            for _ in range(reps):
                k, Ks, d, L = simulate(rng, n, Kdist, True)
                if arm == "EM, random start":
                    th, _, w = em(k, Ks, d, rng.uniform(0.05, 0.95, 5))
                elif arm == "EM, order anchor":  # start from the elicited ORDER only: L rare, O and D more likely under L
                    th, _, w = em(k, Ks, d, [0.3, 0.3, 0.7, 0.3, 0.7])
                else:
                    if "good" in arm:  # elicited magnitudes: truth blurred on the logit scale (sd 0.5)
                        g = {key: 1 / (1 + math.exp(-(math.log(v / (1 - v)) + rng.normal(0, 0.5))))
                             for key, v in dict(pi=TRUE["pi"], a0=TRUE["a"][0], a1=TRUE["a"][1], b0=TRUE["b"][0], b1=TRUE["b"][1]).items()}
                    else:  # right order, badly wrong magnitudes
                        g = dict(pi=0.45, a0=0.45, a1=0.95, b0=0.4, b1=0.95)
                    ess = 8.0  # the elicitation is worth eight observations per parameter
                    prior = {key: (ess * v, ess * (1 - v)) for key, v in g.items()}
                    th, _, w = em(k, Ks, d, [g["pi"], g["a0"], g["a1"], g["b0"], g["b1"]], prior=prior)
                aucs.append(auroc(w, L))
                flipped.append(float(th[2] < th[1]))
                errs.append(abs(th[0] - TRUE["pi"]) + abs(th[1] - TRUE["a"][0]) + abs(th[2] - TRUE["a"][1])
                            + abs(th[3] - TRUE["b"][0]) + abs(th[4] - TRUE["b"][1]))
            rows.append(dict(n=n, arm=arm, auroc=float(np.nanmean(aucs)), err=float(np.mean(errs)), flipped=float(np.mean(flipped))))
    return rows


def part_c(rng, reps):
    """BIC: latent model (5 parameters) against no latent (2 parameters: P(O), P(D))."""
    rows = []
    Kdist = [1, 2, 3, 4, 5, 6]
    for latent in (True, False):
        for n in (30, 100, 300, 1000, 3000):
            chosen = []
            for _ in range(reps):
                p = TRUE if latent else dict(pi=0.2, a=(0.24, 0.24), b=(0.18, 0.18))
                k, Ks, d, _ = simulate(rng, n, Kdist, True, True, p)
                ll1 = max(em(k, Ks, d, init)[1] for init in ([0.3, 0.3, 0.7, 0.3, 0.7], rng.uniform(0.05, 0.95, 5), rng.uniform(0.05, 0.95, 5)))
                po = k.sum() / Ks.sum(); pd = d.mean()
                eps = 1e-9
                ll0 = float(k.sum() * math.log(po + eps) + (Ks.sum() - k.sum()) * math.log(1 - po + eps)
                            + d.sum() * math.log(pd + eps) + (n - d.sum()) * math.log(1 - pd + eps))
                chosen.append(float(ll1 - 2.5 * math.log(n) > ll0 - 1.0 * math.log(n)))
            rows.append(dict(latent=latent, n=n, chose_latent=float(np.mean(chosen))))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--quick", action="store_true")
    args = ap.parse_args()
    rng = np.random.default_rng(11)
    a = part_a(rng, 3 if args.quick else 8)
    b = part_b(rng, 20 if args.quick else 200)
    c = part_c(rng, 20 if args.quick else 200)
    os.makedirs(os.path.join(HERE, "results"), exist_ok=True)
    json.dump(dict(a=a, b=b, c=c), open(os.path.join(HERE, "results", "raw.json"), "w"))
    out = ["# Experiment 5 results", "", f"True parameters: P(L)={TRUE['pi']}, P(O=1|L=0,1)={TRUE['a']}, P(D=1|L=0,1)={TRUE['b']}.", "",
           "## Part A: identifiability by replication (n = 100,000 entities, 6 random restarts of EM)", "",
           "Error = |pi - true| + |a0 - true| + |a1 - true| of the best solution; spread = range of the estimated a1 over",
           "restarts that reach the same likelihood (a large spread means the data cannot tell the solutions apart).", "",
           "| direct child D observed | instance children K | error | spread of a1 across equally good solutions |", "|---|---|---|---|"]
    for r in a:
        out.append(f"| {'yes' if r['with_d'] else 'no'} | {r['K']} | {r['err']:.3f} | {r['spread']:.3f} |")
    out += ["", "## Part B: anchors and elicited magnitudes (K varies from 1 to 6 per entity, D observed)", "",
            "AUROC of P(L=1 | data) against the hidden truth; parameter error = sum of absolute errors of the five parameters;",
            "'flipped' = share of runs where the learned state 1 is the wrong one.", "",
            "| entities n | arm | AUROC | parameter error | flipped |", "|---|---|---|---|---|"]
    for r in b:
        out.append(f"| {r['n']} | {r['arm']} | {r['auroc']:.3f} | {r['err']:.3f} | {r['flipped']:.2f} |")
    out += ["", "## Part C: does the latent attribute earn its place (BIC)?", "",
            "| data generated with a latent attribute | entities n | share of runs where BIC chose the latent model |", "|---|---|---|"]
    for r in c:
        out.append(f"| {'yes' if r['latent'] else 'no'} | {r['n']} | {r['chose_latent']:.2f} |")
    open(os.path.join(HERE, "results", "summary.md"), "w").write("\n".join(out) + "\n")
    print("\n".join(out))


if __name__ == "__main__":
    main()
