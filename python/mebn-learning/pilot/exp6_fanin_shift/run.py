"""Experiment 6: does a learned theory still predict when the number of related instances changes?

A table over ANY or MODE is a conditional specification that applies to any skeleton, but the
distribution of the summary changes with the number of related instances (problem-formulation.md,
section 6.8). This pilot trains at one fan-in (3 children per parent, as in every other experiment)
and tests at fan-in 1, 3, 6 and 12.

Part A (mechanism inside the model class): theories from the generator.
  TRUE     the planted theory (the reference)
  REL      structure chosen by the relational score, table fitted on the training skeleton
  ORACLE   the planted structure, table fitted on the training skeleton
  ONE      one row per entity, one random related instance per multi-instance slot

Part B (mechanism outside the model class): the last template of the theory is replaced by a
noisy-or over the *count* of related instances in one state. The vocabulary has ANY and MODE only.
  TRUE     the planted noisy-or
  REL      best structure inside the vocabulary (as in Part A)
  COUNT4   a table over the count binned as 0, 1, 2, 3 or more (not in the learner's vocabulary)
  NOISYOR  a two-parameter noisy-or fitted by maximum likelihood

Metric: excess log-loss per child grounding on a fresh skeleton, log p_TRUE - log p_model, in nats.

Run:  uv run python exp6_fanin_shift/run.py            (about a minute on 18 cores)
      uv run python exp6_fanin_shift/run.py --quick    (a smoke test)
"""
from __future__ import annotations

import argparse
import json
import math
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.optimize import minimize
from scipy.special import expit

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from mebnlearn.core import (Grounder, candidate_slots, config_index, fitted_table, is_single_valued, log_ml, posterior,
                            random_schema, random_skeleton, random_theory, sample, score_family, variants)

HERE = os.path.dirname(__file__)
N_DISTRACT = 4
PHIS = [1 / 3, 1.0, 2.0, 4.0]  # fan-in factor relative to training; fan-in per relation = 3 * phi
M_TEST = 150  # entities of the root type in every test skeleton


def train_sizes(scale: int) -> dict[str, int]:
    return {"T0": scale, "T1": 3 * scale, "T2": 9 * scale}


def test_sizes(phi: float) -> dict[str, int]:
    return {"T0": M_TEST, "T1": int(round(3 * phi * M_TEST)), "T2": int(round(9 * phi * phi * M_TEST))}


def table_loglik(feats, a, child, g, vals, gt, tvals) -> float:
    """Mean held-out log-likelihood of a table over ``feats`` fitted on the training skeleton."""
    cols, cards = zip(*[g.column(a.etype, f, vals) for f in feats]) if feats else ((), ())
    tab = fitted_table(vals[child], a.r, list(cols), list(cards), 1.0, None)
    tcols = [gt.column(a.etype, f, tvals)[0] for f in feats]
    cfg, _ = config_index(tcols, list(cards), gt.skel.n[a.etype])
    return float(np.log(tab[cfg, tvals[child]]).mean())


def degree_alarm(g, a, child, feats, slots, vals):
    """Log Bayes factor for adding "more related instances than the median" as a parent next to
    the chosen summaries. If the summaries are sufficient, the degree adds nothing."""
    y = vals[child]
    cols, cards = zip(*[g.column(a.etype, f, vals) for f in feats]) if feats else ((), ())
    cols, cards = list(cols), list(cards)
    base = log_ml(y, a.r, cols, cards)
    best = None
    for s in slots:
        d = g.counts(a.etype, s, vals).sum(axis=1)
        hi = (d > np.median(d)).astype(np.int64)
        if hi.min() == hi.max():
            continue
        bf = log_ml(y, a.r, cols + [hi], cards + [2]) - base
        best = bf if best is None else max(best, bf)
    return best


def one_columns(rng, g, a, slots, vals):
    """One random related instance per slot (state r means: no instance)."""
    cols, cards = [], []
    for s in slots:
        c = g.counts(a.etype, s, vals)
        d = c.sum(axis=1)
        rs = c.shape[1]
        u = rng.random(len(d)) * np.maximum(d, 1)
        pick = (c.cumsum(axis=1) <= u[:, None]).sum(axis=1).clip(max=rs - 1)
        pick[d == 0] = rs
        cols.append(pick)
        cards.append(rs + 1)
    return cols, cards


def best_one_set(y, r, cols, cards, base):
    import itertools
    best, best_val = (), -np.inf
    for k in range(0, 3):
        for combo in itertools.combinations(range(len(cols)), k):
            val = log_ml(y, r, [cols[j] for j in combo], [cards[j] for j in combo]) + k * base
            if val > best_val:
                best, best_val = combo, val
    return best


def rep_a(args):
    seed, scale = args
    rng = np.random.default_rng(seed)
    schema = random_schema(rng)
    theory = random_theory(rng, schema)
    skel = random_skeleton(rng, schema, train_sizes(scale))
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    tests = []
    for phi in PHIS:
        ts = random_skeleton(rng, schema, test_sizes(phi))
        tests.append((phi, Grounder(schema, ts), sample(rng, theory, ts)))
    rows = []
    for i, child in enumerate(theory.order):
        fam = theory.families[child]
        a = schema.attr(child)
        allowed = candidate_slots(schema, child, 2, allowed=set(theory.order[:i]))
        true_slots = [f.slot for f in fam.features]
        others = [s for s in allowed if s not in true_slots]
        rng.shuffle(others)
        cand = true_slots + others[:N_DISTRACT]
        if not cand:
            continue
        base = math.log(1.0 / len(cand))
        fs = score_family(schema, g, vals, child, cand, max_parents=2)
        w, _, _ = posterior(fs, np.full(len(cand), base))
        best = fs.sets[int(np.argmax(w))]
        rel_feats = [f for _, f in best]
        right = {(cand[j], f.agg) for j, f in best} == {(f.slot, f.agg) for f in fam.features}
        one_cols, one_cards = one_columns(rng, g, a, cand, vals)
        one_set = best_one_set(vals[child], a.r, one_cols, one_cards, base)
        one_tab = fitted_table(vals[child], a.r, [one_cols[j] for j in one_set], [one_cards[j] for j in one_set], 1.0, None)
        kinds = {f.agg[0] for f in fam.features}
        many = [f.slot for f in rel_feats if not is_single_valued(f.slot.path)]
        rec = dict(seed=seed, scale=scale, child=child, multi=any(not is_single_valued(s.path) for s in true_slots),
                   kinds=sorted(kinds), n_true=len(true_slots), right=bool(right), ex={},
                   deg_bf=degree_alarm(g, a, child, rel_feats, many, vals) if many else None)
        for phi, gt, tv in tests:
            n = gt.skel.n[a.etype]
            tcols, tcards = zip(*[gt.column(a.etype, f, tv) for f in fam.features]) if fam.features else ((), ())
            cfg, _ = config_index(list(tcols), list(tcards), n)
            ll_true = float(np.log(fam.table[cfg][np.arange(n), tv[child]]).mean())
            ll_rel = table_loglik(rel_feats, a, child, g, vals, gt, tv)
            ll_orc = table_loglik(list(fam.features), a, child, g, vals, gt, tv)
            oc, _ = one_columns(rng, gt, a, [cand[j] for j in one_set], tv)
            ocfg, _ = config_index(oc, [one_cards[j] for j in one_set], n)
            ll_one = float(np.log(one_tab[ocfg, tv[child]]).mean())
            rec["ex"][f"{phi:.3f}"] = [ll_true - ll_rel, ll_true - ll_orc, ll_true - ll_one]
        rows.append(rec)
    return rows


def noisy_or_probs(c, leak, q, r):
    p1 = 1.0 - (1.0 - leak) * (1.0 - q) ** c
    if r == 2:
        return np.stack([1.0 - p1, p1], axis=1)
    return np.stack([0.7 * (1.0 - p1), p1, 0.3 * (1.0 - p1)], axis=1)


def rep_b(args):
    seed, scale = args
    rng = np.random.default_rng(seed)
    schema = random_schema(rng)
    theory = random_theory(rng, schema)
    # the child: the latest template that nothing depends on and that has a "children of this
    # entity" slot (one backward step), so that the training fan-in is exactly 3
    used = {f.slot.attr for fam in theory.families.values() for f in fam.features}
    child = slot = allowed = None
    for i in range(len(theory.order) - 1, 0, -1):
        name = theory.order[i]
        if name in used:
            continue
        al = candidate_slots(schema, name, 2, allowed=set(theory.order[:i]))
        direct = [s for s in al if len(s.path) == 1 and not s.path[0].fwd]
        if direct:
            child, allowed, slot = name, al, direct[int(rng.integers(len(direct)))]
            break
    if child is None:
        return []
    a = schema.attr(child)
    v = int(rng.integers(schema.attr(slot.attr).r))
    leak, q = 0.05, float(rng.uniform(0.15, 0.40))

    def world(sizes):
        sk = random_skeleton(rng, schema, sizes)
        vals = sample(rng, theory, sk)
        gg = Grounder(schema, sk)
        c = gg.counts(a.etype, slot, vals)[:, v]
        probs = noisy_or_probs(c, leak, q, a.r)
        vals[child] = (probs.cumsum(axis=1) < rng.random(len(c))[:, None]).sum(axis=1).clip(max=a.r - 1)
        return gg, vals, c, probs

    g, vals, c_tr, _ = world(train_sizes(scale))
    y = vals[child]
    others = [s for s in allowed if s != slot]
    rng.shuffle(others)
    cand = [slot] + others[:N_DISTRACT]
    base = math.log(1.0 / len(cand))
    fs = score_family(schema, g, vals, child, cand, max_parents=2)
    w, _, _ = posterior(fs, np.full(len(cand), base))
    bi = int(np.argmax(w))
    rel_feats = [f for _, f in fs.sets[bi]]
    picked = [f.agg[0] + (str(f.agg[1]) if len(f.agg) > 1 else "") for j, f in fs.sets[bi] if cand[j] == slot]
    # a table over the binned count (outside the vocabulary); its marginal likelihood is the alarm
    cnt4 = np.minimum(c_tr, 3)
    tab4 = fitted_table(y, a.r, [cnt4], [4], 1.0, None)
    logml_cnt4 = log_ml(y, a.r, [cnt4], [4]) + base
    logml_best_single = max(fs.logml[k] + base for k, s in enumerate(fs.sets) if len(s) == 1 and cand[s[0][0]] == slot)

    # two-parameter noisy-or by maximum likelihood
    # (both parameters are kept inside [0.001, 0.999], so that no outcome gets probability zero)
    def unpack(th):
        lk, qq = expit(np.clip(th, -6.9, 6.9))
        return float(lk), float(qq)

    def nll(th):
        lk, qq = unpack(th)
        p = noisy_or_probs(c_tr, lk, qq, a.r)
        return -float(np.log(p[np.arange(len(y)), y]).sum())

    opt = min((minimize(nll, np.array(x0), method="Nelder-Mead") for x0 in ([-2.0, -1.0], [-3.0, 0.0], [0.0, -2.0])),
              key=lambda o: o.fun)
    lk_hat, q_hat = unpack(opt.x)

    # would BIC choose the noisy-or over the best table on the same slot (or over no parent)?
    def bic_table(cols, cards):
        cfg, qn = config_index(cols, cards, len(y))
        cnt = np.bincount(cfg * a.r + y, minlength=qn * a.r).reshape(qn, a.r).astype(float)
        nj = cnt.sum(axis=1, keepdims=True)
        with np.errstate(divide="ignore", invalid="ignore"):
            ll = float(np.where(cnt > 0, cnt * np.log(cnt / nj), 0.0).sum())
        return ll - 0.5 * qn * (a.r - 1) * math.log(len(y))

    bic_tab = max([bic_table([], [])] + [bic_table([col], [card]) for col, card in
                                         (g.column(a.etype, f, vals) for f in variants(schema, slot))])
    bic_nor = -float(opt.fun) - 0.5 * 2 * math.log(len(y))

    rec = dict(seed=seed, scale=scale, picked=picked, q=q, q_hat=q_hat, leak_hat=lk_hat, n=int(len(y)),
               n_zero=int((c_tr == 0).sum()), alarm=float(logml_cnt4 - logml_best_single), ex={},
               deg_bf=degree_alarm(g, a, child, rel_feats, [slot], vals), bic_gain=float(bic_nor - bic_tab))
    for phi in PHIS:
        gt, tv, c_te, probs = world(test_sizes(phi))
        n = len(c_te)
        yt = tv[child]
        ll_true = float(np.log(probs[np.arange(n), yt]).mean())
        ll_rel = table_loglik(rel_feats, a, child, g, vals, gt, tv)
        ll_cnt = float(np.log(tab4[np.minimum(c_te, 3), yt]).mean())
        pn = noisy_or_probs(c_te, lk_hat, q_hat, a.r)
        ll_nor = float(np.log(pn[np.arange(n), yt]).mean())
        rec["ex"][f"{phi:.3f}"] = [ll_true - ll_rel, ll_true - ll_cnt, ll_true - ll_nor, float((c_te >= 3).mean())]
    return [rec]


def mean_ci(x, rng, b=2000):
    x = np.asarray(x, dtype=float)
    if len(x) == 0:
        return float("nan"), float("nan"), float("nan")
    idx = rng.integers(0, len(x), size=(b, len(x)))
    m = x[idx].mean(axis=1)
    return float(x.mean()), float(np.quantile(m, 0.025)), float(np.quantile(m, 0.975))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--quick", action="store_true")
    ap.add_argument("--reps", type=int, default=80)
    args = ap.parse_args()
    reps = 6 if args.quick else args.reps
    scales = [50, 200] if not args.quick else [50]
    jobs_a = [(7000 + r, s) for s in scales for r in range(reps)]
    jobs_b = [(9000 + r, s) for s in scales for r in range(3 * reps)]
    with ProcessPoolExecutor() as ex:
        res_a = [x for rows in ex.map(rep_a, jobs_a, chunksize=2) for x in rows]
        res_b = [x for rows in ex.map(rep_b, jobs_b, chunksize=2) for x in rows]
    os.makedirs(os.path.join(HERE, "results"), exist_ok=True)
    json.dump(dict(a=res_a, b=res_b), open(os.path.join(HERE, "results", "raw.json"), "w"))
    rng = np.random.default_rng(0)
    keys = [f"{p:.3f}" for p in PHIS]
    fan = {k: f"{3 * p:g}" for k, p in zip(keys, PHIS)}

    out = ["# Experiment 6 results", "",
           f"Training fan-in 3 (entities s/3s/9s). Test skeletons: {M_TEST} root entities, fan-in 1, 3, 6, 12 per relation.",
           "Excess log-loss per child grounding in nats (mean over families, 95% bootstrap interval over families).", "",
           "## Part A: mechanism inside the model class", ""]
    for label, cond in [("families with a to-many parent", lambda r: r["multi"]),
                        ("families with to-one parents only", lambda r: (not r["multi"]) and r["n_true"] > 0)]:
        out += [f"### {label}", "", "| training entities | families | model | " + " | ".join(f"fan-in {fan[k]}" for k in keys) + " |",
                "|---|---|---|" + "---|" * len(keys)]
        for s in scales:
            rs = [r for r in res_a if r["scale"] == s and cond(r)]
            for mi, name in enumerate(["REL", "ORACLE", "ONE"]):
                cells = []
                for k in keys:
                    m, lo, hi = mean_ci([r["ex"][k][mi] for r in rs], rng)
                    cells.append(f"{m:.4f} [{lo:.4f}, {hi:.4f}]")
                out.append(f"| {s}/{3*s}/{9*s} | {len(rs)} | {name} | " + " | ".join(cells) + " |")
        out.append("")
    out += ["Paired difference ONE minus REL at each fan-in (families with a to-many parent; positive = REL better):", "",
            "| training entities | " + " | ".join(f"fan-in {fan[k]}" for k in keys) + " |", "|---|" + "---|" * len(keys)]
    for s in scales:
        rs = [r for r in res_a if r["scale"] == s and r["multi"]]
        cells = []
        for k in keys:
            m, lo, hi = mean_ci([r["ex"][k][2] - r["ex"][k][0] for r in rs], rng)
            cells.append(f"{m:+.4f} [{lo:+.4f}, {hi:+.4f}]")
        out.append(f"| {s}/{3*s}/{9*s} | " + " | ".join(cells) + " |")
    out += ["", "REL's excess loss by the aggregators of the planted family, and when the chosen structure is exactly right:", "",
            "| training entities | aggregators | families | structure exactly right | fan-in 1 | fan-in 3 | fan-in 12 | fan-in 1, right structures only | fan-in 12, right structures only |",
            "|---|---|---|---|---|---|---|---|---|"]
    for s in scales:
        for kind in (["ANY"], ["MODE"], ["VALUE"]):
            rs = [r for r in res_a if r["scale"] == s and r["kinds"] == kind]
            if not rs:
                continue
            ok = [r for r in rs if r["right"]]
            f = lambda rr, k: f"{np.mean([r['ex'][k][0] for r in rr]):.4f}" if rr else "n/a"
            out.append(f"| {s}/{3*s}/{9*s} | {kind[0]} only | {len(rs)} | {np.mean([r['right'] for r in rs]):.2f} | {f(rs, keys[0])} | "
                       f"{f(rs, keys[1])} | {f(rs, keys[3])} | {f(ok, keys[0])} | {f(ok, keys[3])} |")

    out += ["", "## Part B: a noisy-or over the count, outside the vocabulary", "",
            "| training entities | runs | model | " + " | ".join(f"fan-in {fan[k]}" for k in keys) + " |",
            "|---|---|---|" + "---|" * len(keys)]
    for s in scales:
        rs = [r for r in res_b if r["scale"] == s]
        for mi, name in enumerate(["REL (ANY or MODE table)", "COUNT4 table", "NOISYOR, fitted"]):
            cells = []
            for k in keys:
                m, lo, hi = mean_ci([r["ex"][k][mi] for r in rs], rng)
                cells.append(f"{m:.4f} [{lo:.4f}, {hi:.4f}]")
            out.append(f"| {s}/{3*s}/{9*s} | {len(rs)} | {name} | " + " | ".join(cells) + " |")
    out += ["", "Medians of the same quantities (the fitted noisy-or has a heavy tail when few training groundings have a zero count):", "",
            "| training entities | model | " + " | ".join(f"fan-in {fan[k]}" for k in keys) + " |", "|---|---|" + "---|" * len(keys)]
    for s in scales:
        rs = [r for r in res_b if r["scale"] == s]
        for mi, name in enumerate(["REL (ANY or MODE table)", "COUNT4 table", "NOISYOR, fitted"]):
            out.append(f"| {s}/{3*s}/{9*s} | {name} | " + " | ".join(f"{np.median([r['ex'][k][mi] for r in rs]):.4f}" for k in keys) + " |")
    out += ["", "| training entities | runs | share of test groundings with a count of 3 or more, at fan-in " + ", ".join(fan[k] for k in keys)
            + " | learner picked ANY of the right state | picked MODE | picked nothing on the true slot | COUNT4 has the higher marginal likelihood |",
            "|---|---|---|---|---|---|---|"]
    for s in scales:
        rs = [r for r in res_b if r["scale"] == s]
        share = ", ".join(f"{np.mean([r['ex'][k][3] for r in rs]):.2f}" for k in keys)
        any_ = np.mean([any(p.startswith("ANY") for p in r["picked"]) for r in rs])
        mode = np.mean([any(p.startswith("MODE") for p in r["picked"]) for r in rs])
        none = np.mean([len(r["picked"]) == 0 for r in rs])
        alarm = np.mean([r["alarm"] > 0 for r in rs])
        out.append(f"| {s}/{3*s}/{9*s} | {len(rs)} | {share} | {any_:.2f} | {mode:.2f} | {none:.2f} | {alarm:.2f} |")
    out += ["", "Would BIC choose the two-parameter noisy-or over the best table on the same slot (ANY, MODE or no parent)?", "",
            "| training entities | runs | noisy-or has the higher BIC | by more than 3 |", "|---|---|---|---|"]
    for s in scales:
        rs = [r for r in res_b if r["scale"] == s]
        out.append(f"| {s}/{3*s}/{9*s} | {len(rs)} | {np.mean([r['bic_gain'] > 0 for r in rs]):.2f} | {np.mean([r['bic_gain'] > 3 for r in rs]):.2f} |")
    out += ["", "## The degree alarm", "",
            "Log Bayes factor for adding \"more related instances than the median\" as a parent next to the chosen summaries.",
            "Inside the model class the degree should add nothing (an alarm is a false alarm); under the count-sensitive",
            "mechanism of Part B it should.", "",
            "| training entities | case | families | alarm at log BF > 0 | alarm at log BF > 3 |", "|---|---|---|---|---|"]
    for s in scales:
        def rate(rs, thr):
            v = [r["deg_bf"] for r in rs if r["deg_bf"] is not None]
            return (len(v), float(np.mean([x > thr for x in v])) if v else float("nan"))
        ra = [r for r in res_a if r["scale"] == s]
        rb = [r for r in res_b if r["scale"] == s]
        for name, rs in [("Part A, every chosen structure with a to-many parent", ra),
                         ("Part A, exactly right structures only", [r for r in ra if r["right"]]),
                         ("Part B, every run", rb),
                         ("Part B, runs where ANY of the true slot was chosen", [r for r in rb if any(x.startswith("ANY") for x in r["picked"])])]:
            n, r0 = rate(rs, 0.0)
            _, r3 = rate(rs, 3.0)
            out.append(f"| {s}/{3*s}/{9*s} | {name} | {n} | {r0:.2f} | {r3:.2f} |")
    text = "\n".join(out) + "\n"
    open(os.path.join(HERE, "results", "summary.md"), "w").write(text)
    print(text)


if __name__ == "__main__":
    main()
