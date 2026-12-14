"""Experiment 4: when does a neural local distribution beat a tabular one over influence counts?

One child Y(e) with a variable number of parent instances, each with two binary attributes
(X1, X2). Four true local distributions:
  any          P(Y) depends on whether ANY instance has X1 = 1            (inside the tabular class)
  noisy-or     each instance with X1 = 1 independently triggers Y        (depends on the count)
  conjunction  P(Y) depends on whether any instance has X1 = 1 AND X2 = 1 (needs a joint attribute)
  majority     P(Y) depends on whether more than half the instances have X1 = 1

Three local-distribution families, fitted on n child groundings and scored by held-out log-loss:
  TAB      table over the standard aggregates {ANY, MODE} of X1 and of X2, parents chosen by BD score
  TAB+     the same with a richer vocabulary: count bins, and the derived attribute X1 AND X2
  NEURAL   a permutation-invariant network (DeepSets: per-instance embedding, sum and mean pooling)

Run:  uv run --extra neural python exp4_neural_cpd/run.py      (about 4 minutes)
"""
from __future__ import annotations

import argparse
import itertools
import json
import math
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from mebnlearn.core import log_ml

HERE = os.path.dirname(__file__)
KMAX = 10


def gen(rng, n, kind):
    K = np.minimum(1 + rng.poisson(2.5, size=n), KMAX)
    x = np.zeros((n, KMAX, 2), dtype=np.int64)
    mask = np.arange(KMAX)[None, :] < K[:, None]
    x[..., 0] = (rng.random((n, KMAX)) < 0.3) & mask
    x[..., 1] = (rng.random((n, KMAX)) < 0.4) & mask
    c1 = x[..., 0].sum(1)
    if kind == "any":
        p = np.where(c1 > 0, 0.8, 0.1)
    elif kind == "noisy-or":
        p = 1 - 0.95 * (1 - 0.35) ** c1
    elif kind == "conjunction":
        p = np.where((x[..., 0] & x[..., 1]).sum(1) > 0, 0.85, 0.1)
    elif kind == "majority":
        p = np.where(c1 > K / 2, 0.85, 0.15)
    y = (rng.random(n) < p).astype(np.int64)
    return x, mask, K, y, p


def features(x, mask, K, rich):
    """Named aggregate columns (values, cardinality)."""
    c1, c2 = x[..., 0].sum(1), x[..., 1].sum(1)
    f = {
        "ANY(X1)": ((c1 > 0).astype(np.int64), 2), "ANY(X2)": ((c2 > 0).astype(np.int64), 2),
        "MODE(X1)": ((c1 > K / 2).astype(np.int64), 2), "MODE(X2)": ((c2 > K / 2).astype(np.int64), 2),
    }
    if rich:
        both = (x[..., 0] & x[..., 1]).sum(1)
        f["COUNT(X1)"] = (np.minimum(c1, 3), 4)
        f["COUNT(X2)"] = (np.minimum(c2, 3), 4)
        f["ANY(X1 and X2)"] = ((both > 0).astype(np.int64), 2)
    return f


def fit_tab(train, test, rich):
    xtr, mtr, ktr, ytr, _ = train
    ftr, fte = features(xtr, mtr, ktr, rich), features(*test[:3], rich)
    names = list(ftr)
    best, best_val = (), log_ml(ytr, 2, [], []) + 0.0
    for k in (1, 2):
        for combo in itertools.combinations(names, k):
            val = log_ml(ytr, 2, [ftr[c][0] for c in combo], [ftr[c][1] for c in combo]) - k * math.log(len(names))
            if val > best_val:
                best, best_val = combo, val
    cfg_tr = np.zeros(len(ytr), dtype=np.int64); cfg_te = np.zeros(len(test[3]), dtype=np.int64); q = 1
    for c in best:
        cfg_tr = cfg_tr * ftr[c][1] + ftr[c][0]; cfg_te = cfg_te * fte[c][1] + fte[c][0]; q *= ftr[c][1]
    counts = np.bincount(cfg_tr * 2 + ytr, minlength=q * 2).reshape(q, 2).astype(float)
    a = 1.0 / (q * 2)
    tab = (counts + a) / (counts.sum(1, keepdims=True) + 2 * a)
    pred = tab[cfg_te, 1]
    return pred, "+".join(best) or "(none)"


def fit_neural(train, test, seed):
    import torch
    from torch import nn
    torch.manual_seed(seed); torch.set_num_threads(1)
    xtr, mtr, ktr, ytr, _ = train

    class DeepSets(nn.Module):
        def __init__(self):
            super().__init__()
            self.phi = nn.Sequential(nn.Linear(2, 16), nn.ReLU(), nn.Linear(16, 16), nn.ReLU())
            self.rho = nn.Sequential(nn.Linear(33, 32), nn.ReLU(), nn.Linear(32, 1))

        def forward(self, x, m, k):
            h = self.phi(x) * m.unsqueeze(-1)
            s = h.sum(1)
            return self.rho(torch.cat([s, s / k.unsqueeze(-1), torch.log1p(k).unsqueeze(-1)], dim=1)).squeeze(-1)

    def tens(d):
        return (torch.tensor(d[0], dtype=torch.float32), torch.tensor(d[1], dtype=torch.float32),
                torch.tensor(d[2], dtype=torch.float32), torch.tensor(d[3], dtype=torch.float32))

    n = len(ytr)
    idx = np.random.default_rng(seed).permutation(n)
    n_val = max(5, n // 5)
    va, tr = idx[:n_val], idx[n_val:]
    X, M, Kt, Y = tens(train)
    net = DeepSets()
    opt = torch.optim.Adam(net.parameters(), lr=3e-3, weight_decay=1e-4)
    lossf = nn.BCEWithLogitsLoss()
    best, best_state, bad = float("inf"), None, 0
    bs = min(256, len(tr))
    for epoch in range(400):
        perm = np.random.default_rng(seed + epoch).permutation(tr)
        for i in range(0, len(perm), bs):
            b = perm[i:i + bs]
            opt.zero_grad(); loss = lossf(net(X[b], M[b], Kt[b]), Y[b]); loss.backward(); opt.step()
        with torch.no_grad():
            v = float(lossf(net(X[va], M[va], Kt[va]), Y[va]))
        if v < best - 1e-4:
            best, best_state, bad = v, {k: t.clone() for k, t in net.state_dict().items()}, 0
        else:
            bad += 1
            if bad >= 25:
                break
    net.load_state_dict(best_state)
    Xt, Mt, Ktt, _ = tens(test)
    with torch.no_grad():
        return torch.sigmoid(net(Xt, Mt, Ktt)).numpy()


def logloss(p, y):
    p = np.clip(p, 1e-6, 1 - 1e-6)
    return float(-(y * np.log(p) + (1 - y) * np.log(1 - p)).mean())


def one(args):
    seed, kind, n = args
    rng = np.random.default_rng(seed)
    train, test = gen(rng, n, kind), gen(rng, 20000, kind)
    floor = logloss(test[4], test[3])  # the true distribution's own log-loss
    p_tab, s_tab = fit_tab(train, test, False)
    p_rich, s_rich = fit_tab(train, test, True)
    p_nn = fit_neural(train, test, seed)
    return dict(kind=kind, n=n, tab=logloss(p_tab, test[3]) - floor, rich=logloss(p_rich, test[3]) - floor,
                neural=logloss(p_nn, test[3]) - floor, tab_struct=s_tab, rich_struct=s_rich)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--quick", action="store_true")
    args = ap.parse_args()
    reps = 3 if args.quick else 12
    ns = [30, 100, 300, 1000, 3000, 10000] if not args.quick else [100, 1000]
    kinds = ["any", "noisy-or", "conjunction", "majority"]
    jobs = [(100 + r, k, n) for k in kinds for n in ns for r in range(reps)]
    with ProcessPoolExecutor() as ex:
        rows = list(ex.map(one, jobs, chunksize=1))
    os.makedirs(os.path.join(HERE, "results"), exist_ok=True)
    json.dump(rows, open(os.path.join(HERE, "results", "raw.json"), "w"))
    out = ["# Experiment 4 results", "", f"Excess held-out log-loss over the true distribution (nats per grounding; 0 is perfect), mean of {reps} runs.", ""]
    for k in kinds:
        out += [f"## True local distribution: {k}", "", "| training groundings n | TAB | TAB+ | NEURAL | best | TAB+ most often chose |", "|---|---|---|---|---|---|"]
        for n in ns:
            rs = [r for r in rows if r["kind"] == k and r["n"] == n]
            m = {a: float(np.mean([r[a] for r in rs])) for a in ("tab", "rich", "neural")}
            structs = [r["rich_struct"] for r in rs]
            common = max(set(structs), key=structs.count)
            best = min(m, key=m.get)
            out.append(f"| {n} | {m['tab']:.4f} | {m['rich']:.4f} | {m['neural']:.4f} | {dict(tab='TAB', rich='TAB+', neural='NEURAL')[best]} | {common} |")
        out.append("")
    open(os.path.join(HERE, "results", "summary.md"), "w").write("\n".join(out) + "\n")
    print("\n".join(out))


if __name__ == "__main__":
    main()
