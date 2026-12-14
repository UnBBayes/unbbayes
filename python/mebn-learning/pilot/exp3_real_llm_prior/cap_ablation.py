"""Experiment 3, supplement. Run: uv run python exp3_real_llm_prior/cap_ablation.py

Tests consequence C6 of approach.md (Proposition 2): cap the prior log-odds of a slot at a value
that grows with the number N_A of child entities,

    kappa  <=  rho * (d / 2) * log N_A,        d = r_A - 1  (the fewest free parameters a slot adds).

    rho = 1    a statement may waive the complexity penalty of the score, and no more;
    rho = 0.5  half of it, so that every false assertion is eventually dropped.

Both values were fixed from the theory before this script was first run, and both are reported.
Needs the elicitations in results/elicit/ and the transferred trust in results/raw.json. The
datasets are the ones of the main run (same seeds). This is an ablation on the same test bed as
the main experiment: it cannot count as an independent confirmation.
"""
from __future__ import annotations

import glob
import json
import math
import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np

from run import DOMAINS, build, score_dataset, sizes
from mebnlearn.core import posterior, slot_logits

HERE = os.path.dirname(__file__)
RHOS = (None, 1.0, 0.5)
ARMS = ["UNIF"] + [f"{a}{'' if rho is None else f'/cap{rho:g}'}" for rho in RHOS for a in ("EB", "TRANSFER", "EB+T")]


def logits(fs, pi, base, lam, n_child, r_child, rho):
    lg = slot_logits(pi, base, *lam)
    if rho is None:
        return lg
    return np.minimum(lg, rho * 0.5 * (r_child - 1) * math.log(n_child) + np.log(fs.n_var))


def learn(fams, pis, bases, ns, rs, rho, center, rate, grid):
    """Type-II MAP trust on a grid, with an L1 hyperprior around ``center``; the cap is part of the prior."""
    best, best_val = tuple(center), -np.inf
    for lp_ in grid:
        for ln_ in grid:
            val = -rate * (abs(lp_ - center[0]) + abs(ln_ - center[1]))
            for fs, pi, b, n, r in zip(fams, pis, bases, ns, rs):
                val += posterior(fs, logits(fs, pi, b, (lp_, ln_), n, r, rho))[2]
            if val > best_val:
                best, best_val = (float(lp_), float(ln_)), val
    return best


def one_dataset(args):
    seed, name, twin, scale, elics, transfers = args
    fams, truth, children = score_dataset(seed, name, twin, scale)
    schema, _, _ = build(name)
    n_type = sizes(schema, scale)
    ns = [n_type[schema.attr(c).etype] for c in children]
    rs = [schema.attr(c).r for c in children]
    bases = [-math.log(len(f.slots)) for f in fams]
    rows = []
    for model, elic in elics.items():
        pis = [np.array(elic[name][c]["pi"]) for c in children]
        t_trust = tuple(transfers[model][name])
        trust = {"UNIF": ((0.0, 0.0), None)}
        for rho in RHOS:
            tag = "" if rho is None else f"/cap{rho:g}"
            trust["EB" + tag] = (learn(fams, pis, bases, ns, rs, rho, (0.0, 0.0), 0.5, np.linspace(0.0, 3.0, 13)), rho)
            trust["TRANSFER" + tag] = (t_trust, rho)
            trust["EB+T" + tag] = (learn(fams, pis, bases, ns, rs, rho, t_trust, 1.0, np.linspace(0.0, 4.0, 17)), rho)
        for arm in ARMS:
            lam, rho = trust[arm]
            tp = fp = fn = 0
            for fs, pi, b, t, n, r in zip(fams, pis, bases, truth, ns, rs):
                pred = posterior(fs, logits(fs, pi, b, lam, n, r, rho))[1] > 0.5
                tp += int((pred & t).sum()); fp += int((pred & ~t).sum()); fn += int((~pred & t).sum())
            rows.append(dict(model=model, domain=name, twin=twin, scale=scale, arm=arm, tp=tp, fp=fp, fn=fn, lam=lam, ds=seed))
    return rows


def f1(rows):
    tp = sum(r["tp"] for r in rows); fp = sum(r["fp"] for r in rows); fn = sum(r["fn"] for r in rows)
    return 2 * tp / max(1, 2 * tp + fp + fn)


def paired(rows, arm, base, rng, n_boot=2000):
    """Difference in micro F1 between two arms with a bootstrap interval over datasets."""
    key = lambda r: (r["domain"], r["ds"])
    a = {key(r): r for r in rows if r["arm"] == arm}; b = {key(r): r for r in rows if r["arm"] == base}
    ks = sorted(a)
    diff = f1(a.values()) - f1(b.values())
    boots = []
    for _ in range(n_boot):
        pick = [ks[i] for i in rng.integers(0, len(ks), len(ks))]
        boots.append(f1([a[k] for k in pick]) - f1([b[k] for k in pick]))
    lo, hi = np.percentile(boots, [2.5, 97.5])
    return diff, lo, hi


def main():
    elics = {os.path.basename(p)[:-5]: json.load(open(p)) for p in sorted(glob.glob(os.path.join(HERE, "results", "elicit", "*.json")))}
    for e in elics.values():
        for dom in e.values():
            for c in dom.values():
                c["pi"] = [float(min(max(x, 0.02), 0.98)) for x in c["pi"]]
    transfers = json.load(open(os.path.join(HERE, "results", "raw.json")))["transfers"]
    scales, reps = [10, 20, 50, 100, 200], 12
    jobs = [(3000 + 97 * r + (1000 if twin else 0), name, twin, s, elics, transfers)
            for name in DOMAINS for twin in (False, True) for s in scales for r in range(reps)]
    with ProcessPoolExecutor() as ex:
        rows = [x for part in ex.map(one_dataset, jobs, chunksize=2) for x in part]
    json.dump(rows, open(os.path.join(HERE, "results", "raw_cap.json"), "w"))

    rng = np.random.default_rng(5)
    out = ["# Experiment 3, supplement: a cap on the prior log-odds that grows with the data", "",
           "Cap: prior log-odds of a slot at most rho * (d/2) * log N_A. Slot F1, micro-averaged over four domains, 12 datasets per domain and size.", ""]
    for twin, title in ((False, "Plausible structures"), (True, "Random twins")):
        out += [f"## {title}", ""]
        for m in elics:
            out += [f"### {m}", "", "| entities (s/3s/9s) | " + " | ".join(ARMS) + " |", "|---|" + "---|" * len(ARMS)]
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                out.append(f"| {s}/{3*s}/{9*s} | " + " | ".join(f"{f1([r for r in rs if r['arm'] == a]):.3f}" for a in ARMS) + " |")
            out.append("")
    out += ["## Paired difference in F1 against UNIF (95% bootstrap interval over datasets)", ""]
    show = ["EB", "EB/cap1", "EB/cap0.5", "EB+T", "EB+T/cap1", "EB+T/cap0.5", "TRANSFER", "TRANSFER/cap1", "TRANSFER/cap0.5"]
    for twin, title in ((False, "Plausible structures"), (True, "Random twins")):
        out += [f"### {title}", "", "| model | entities | " + " | ".join(show) + " |", "|---|---|" + "---|" * len(show)]
        for m in elics:
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                cells = []
                for a in show:
                    d, lo, hi = paired(rs, a, "UNIF", rng)
                    cells.append(f"{d:+.3f} [{lo:+.3f}, {hi:+.3f}]")
                out.append(f"| {m} | {s}/{3*s}/{9*s} | " + " | ".join(cells) + " |")
        out.append("")
    with open(os.path.join(HERE, "results", "cap_ablation.md"), "w") as f:
        f.write("\n".join(out))
    print("\n".join(out[:60]))


if __name__ == "__main__":
    main()
