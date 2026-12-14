"""Experiment 1: does the relational score recover planted parents better than the join-flattened baseline?

Part A (L1): parents inside a given MFrag. For every child template the learner gets the true
slots plus distractor slots and must pick the parents.
  REL   exact Bayesian choice over parent sets with the relational BD score on aggregates
  FLAT  the same choice with BDeu on the join-flattened table (one row per combination of
        parent instances), the method of the prior note's baseline
  ONE   the same choice with BDeu on one row per child entity, each multi-instance parent
        replaced by the value of one instance drawn at random (no repeated rows, less signal)
Part B (L2): gating context nodes. Theories with planted gates; the learner also searches the gate.
  REL        no gate considered
  REL+L2     gate searched (IsA(e, sub), its negation, or none)
  ALLCTX     every candidate context used as an ordinary parent (saturated)

Run:  uv run python exp1_generator_l1/run.py            (about 2 minutes on 18 cores)
      uv run python exp1_generator_l1/run.py --quick    (a smoke test)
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
from scipy.special import gammaln

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from mebnlearn.core import (Feature, Gate, Grounder, Slot, candidate_slots, config_index, fitted_table, is_single_valued,
                            log_ml, posterior, prf, random_schema, random_skeleton, random_theory, sample, score_family,
                            variants)

HERE = os.path.dirname(__file__)
N_DISTRACT = 4


def sizes(scale: int) -> dict[str, int]:
    return {"T0": scale, "T1": 3 * scale, "T2": 9 * scale}


def flat_logml(y, r, count_mats, weights, alpha=1.0):
    """BDeu on the join-flattened table, computed from influence counts without materialising it.

    A joined row exists for every combination of parent instances; its count for parent values
    (x_1..x_k) and child value y is the product of the per-slot counts, times the number of
    combinations of the instances of the slots that are in the table but not in this parent set.
    """
    n = len(y)
    joint = weights.astype(float)[:, None]  # (n, 1)
    for c in count_mats:  # (n, r_s) each
        joint = (joint[:, :, None] * c[:, None, :]).reshape(n, -1)
    q = joint.shape[1]
    counts = np.zeros((q, r))
    for v in range(r):
        counts[:, v] = joint[y == v].sum(axis=0)
    a = alpha / (q * r)
    nj = counts.sum(axis=1)
    return float((gammaln(a * r) - gammaln(a * r + nj)).sum() + (gammaln(a + counts) - gammaln(a)).sum())


def one_rep(args):
    seed, scale, p_gate = args
    rng = np.random.default_rng(seed)
    schema = random_schema(rng)
    theory = random_theory(rng, schema, p_gate=p_gate)
    skel = random_skeleton(rng, schema, sizes(scale))
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    test_skel = random_skeleton(rng, schema, sizes(scale))
    test_vals = sample(rng, theory, test_skel)
    gt = Grounder(schema, test_skel)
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
        true_set = set(true_slots)
        base = math.log(1.0 / len(cand))
        logit = np.full(len(cand), base)
        multi = any(not is_single_valued(s.path) for s in true_slots)
        rec = dict(seed=seed, scale=scale, child=child, n=skel.n[a.etype], n_true=len(true_slots), multi=multi,
                   gated=fam.gate is not None)

        # --- REL: relational BD score on aggregates
        fs = score_family(schema, g, vals, child, cand, max_parents=2)
        w, pip, _ = posterior(fs, logit)
        best = fs.sets[int(np.argmax(w))]
        pred = {cand[j] for j, _ in best}
        rec["rel"] = prf(pred, true_set)[3:]
        true_feats = {f.slot: f.agg for f in fam.features}
        rec["rel_agg_ok"] = [int(true_feats[cand[j]] == f.agg) for j, f in best if cand[j] in true_set]

        # --- FLAT: BDeu on the join of all candidate slots
        cmats = [g.counts(a.etype, s, vals) for s in cand]
        degs = [c.sum(axis=1) for c in cmats]
        y = vals[child]
        best_flat, best_val = (), -np.inf
        for k in range(0, 3):
            for combo in itertools.combinations(range(len(cand)), k):
                wgt = np.ones(len(y))
                for j in range(len(cand)):
                    if j not in combo:
                        wgt = wgt * degs[j]
                val = flat_logml(y, a.r, [cmats[j] for j in combo], wgt) + k * base
                if val > best_val:
                    best_flat, best_val = combo, val
        rec["flat"] = prf({cand[j] for j in best_flat}, true_set)[3:]
        rec["flat_rows"] = float(np.prod(np.array(degs), axis=0).sum())

        # --- ONE: one row per entity, one random instance per multi-instance slot
        one_cols, one_cards = [], []
        for c, d in zip(cmats, degs):
            rs = c.shape[1]
            u = rng.random(len(y)) * np.maximum(d, 1)
            pick = (c.cumsum(axis=1) <= u[:, None]).sum(axis=1).clip(max=rs - 1)
            pick[d == 0] = rs  # no instance
            one_cols.append(pick); one_cards.append(rs + 1)
        best_one, best_val = (), -np.inf
        for k in range(0, 3):
            for combo in itertools.combinations(range(len(cand)), k):
                val = log_ml(y, a.r, [one_cols[j] for j in combo], [one_cards[j] for j in combo]) + k * base
                if val > best_val:
                    best_one, best_val = combo, val
        rec["one"] = prf({cand[j] for j in best_one}, true_set)[3:]

        # --- Part B: gates
        if p_gate > 0:
            subs = schema.subs.get(a.etype, [])
            gates = [Gate(s, True) for s in subs] + [Gate(s, False) for s in subs]
            fs2 = score_family(schema, g, vals, child, cand, max_parents=2, gates=gates)
            w2, _, _ = posterior(fs2, logit)
            b2 = int(np.argmax(w2))
            rec["l2"] = prf({cand[j] for j, _ in fs2.sets[b2]}, true_set)[3:]
            rec["l2_gate_pred"] = None if fs2.gates[b2] is None else [fs2.gates[b2].sub, fs2.gates[b2].positive]
            rec["gate_true"] = None if fam.gate is None else [fam.gate.sub, fam.gate.positive]

            def heldout(feats, gate, extra_cols=()):
                cols, cards = zip(*[g.column(a.etype, f, vals) for f in feats]) if feats else ((), ())
                cols, cards = list(cols), list(cards)
                tcols = [gt.column(a.etype, f, test_vals)[0] for f in feats]
                for s in extra_cols:
                    cols.append(skel.sub[s].astype(np.int64)); cards.append(2)
                    tcols.append(test_skel.sub[s].astype(np.int64))
                mask = None if gate is None else g.gate_mask(gate, a.etype)
                tab = fitted_table(y, a.r, cols, cards, 1.0, mask)
                cfg, q = config_index(tcols, cards, test_skel.n[a.etype])
                if gate is not None:
                    cfg = np.where(gt.gate_mask(gate, a.etype), cfg, q)
                return float(np.log(tab[cfg, test_vals[child]]).mean())

            rec["ll_rel"] = heldout([f for _, f in best], None)
            rec["ll_l2"] = heldout([f for _, f in fs2.sets[b2]], fs2.gates[b2])
            rec["ll_allctx"] = heldout([f for _, f in best], None, extra_cols=subs)
            tcols, tcards = zip(*[gt.column(a.etype, f, test_vals) for f in fam.features]) if fam.features else ((), ())
            cfg, _ = config_index(list(tcols), list(tcards), test_skel.n[a.etype])
            p = fam.table[cfg]
            if fam.gate is not None:
                p = np.where(gt.gate_mask(fam.gate, a.etype)[:, None], p, fam.default[None, :])
            rec["ll_true"] = float(np.log(p[np.arange(len(cfg)), test_vals[child]]).mean())
        rows.append(rec)
    return rows


def micro(rows, key, cond=lambda r: True):
    tp = sum(r[key][0] for r in rows if cond(r)); fp = sum(r[key][1] for r in rows if cond(r)); fn = sum(r[key][2] for r in rows if cond(r))
    p = tp / (tp + fp) if tp + fp else float("nan"); rc = tp / (tp + fn) if tp + fn else float("nan")
    return p, rc, (2 * p * rc / (p + rc) if p + rc else float("nan"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--quick", action="store_true")
    ap.add_argument("--reps", type=int, default=60)
    args = ap.parse_args()
    reps = 6 if args.quick else args.reps
    scales = [10, 20, 50, 100, 200, 500] if not args.quick else [20, 100]
    jobs_a = [(1000 + r, s, 0.0) for s in scales for r in range(reps)]
    jobs_b = [(5000 + r, s, 0.6) for s in scales for r in range(reps)]
    with ProcessPoolExecutor() as ex:
        res_a = [x for rows in ex.map(one_rep, jobs_a, chunksize=4) for x in rows]
        res_b = [x for rows in ex.map(one_rep, jobs_b, chunksize=4) for x in rows]
    os.makedirs(os.path.join(HERE, "results"), exist_ok=True)
    json.dump(dict(a=res_a, b=res_b), open(os.path.join(HERE, "results", "raw.json"), "w"))

    out = ["# Experiment 1 results", "", f"{reps} random theories per size; micro-averaged over child templates.", "",
           "## Part A: parents inside a given MFrag (L1)", "",
           "| entities (T0/T1/T2) | families | REL precision | REL recall | REL F1 | FLAT precision | FLAT recall | FLAT F1 | ONE precision | ONE recall | ONE F1 | REL aggregator correct |",
           "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    for s in scales:
        rs = [r for r in res_a if r["scale"] == s]
        pr, rr, fr = micro(rs, "rel"); pf, rf, ff = micro(rs, "flat"); po, ro, fo = micro(rs, "one")
        agg = [v for r in rs for v in r["rel_agg_ok"]]
        out.append(f"| {s}/{3*s}/{9*s} | {len(rs)} | {pr:.3f} | {rr:.3f} | {fr:.3f} | {pf:.3f} | {rf:.3f} | {ff:.3f} | {po:.3f} | {ro:.3f} | {fo:.3f} | {np.mean(agg):.3f} |")
    out += ["", "Split by whether the true parents include a multi-instance slot (F1):", "",
            "| entities | REL, multi | FLAT, multi | ONE, multi | REL, single only | FLAT, single only | ONE, single only |", "|---|---|---|---|---|---|---|"]
    for s in scales:
        rs = [r for r in res_a if r["scale"] == s]
        out.append(f"| {s}/{3*s}/{9*s} | {micro(rs,'rel',lambda r:r['multi'])[2]:.3f} | {micro(rs,'flat',lambda r:r['multi'])[2]:.3f} | {micro(rs,'one',lambda r:r['multi'])[2]:.3f} | "
                   f"{micro(rs,'rel',lambda r:not r['multi'])[2]:.3f} | {micro(rs,'flat',lambda r:not r['multi'])[2]:.3f} | {micro(rs,'one',lambda r:not r['multi'])[2]:.3f} |")
    out += ["", "False-positive parents per 100 families:", "", "| entities | REL | FLAT | ONE |", "|---|---|---|---|"]
    for s in scales:
        rs = [r for r in res_a if r["scale"] == s]
        out.append(f"| {s}/{3*s}/{9*s} | {100*sum(r['rel'][1] for r in rs)/len(rs):.1f} | {100*sum(r['flat'][1] for r in rs)/len(rs):.1f} | {100*sum(r['one'][1] for r in rs)/len(rs):.1f} |")

    out += ["", "## Part B: gating context nodes (L2)", "",
            "| entities | gated families | gate recovered exactly | false gates on ungated families | slots F1, REL | slots F1, REL+L2 | held-out log-lik: true | REL | REL+L2 | ALLCTX |",
            "|---|---|---|---|---|---|---|---|---|---|"]
    for s in scales:
        rs = [r for r in res_b if r["scale"] == s and r["n_true"] > 0]
        gated = [r for r in rs if r["gated"]]; ungated = [r for r in rs if not r["gated"]]
        hit = np.mean([r["l2_gate_pred"] == r["gate_true"] for r in gated]) if gated else float("nan")
        false_g = np.mean([r["l2_gate_pred"] is not None for r in ungated]) if ungated else float("nan")
        out.append(f"| {s}/{3*s}/{9*s} | {len(gated)} | {hit:.3f} | {false_g:.3f} | {micro(rs,'rel')[2]:.3f} | {micro(rs,'l2')[2]:.3f} | "
                   f"{np.mean([r['ll_true'] for r in gated]):.4f} | {np.mean([r['ll_rel'] for r in gated]):.4f} | "
                   f"{np.mean([r['ll_l2'] for r in gated]):.4f} | {np.mean([r['ll_allctx'] for r in gated]):.4f} |")
    out += ["", "Held-out log-likelihood is the mean log probability of a child value on a fresh skeleton of the same size,",
            "over the gated families only (the ones where a context node exists to be found)."]
    open(os.path.join(HERE, "results", "summary.md"), "w").write("\n".join(out) + "\n")
    print("\n".join(out))

    try:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        fig, ax = plt.subplots(1, 2, figsize=(9, 3.4))
        xs = [13 * s for s in scales]
        ax[0].plot(xs, [micro([r for r in res_a if r["scale"] == s], "rel")[2] for s in scales], "o-", label="REL (aggregates, tied)")
        ax[0].plot(xs, [micro([r for r in res_a if r["scale"] == s], "flat")[2] for s in scales], "s--", label="FLAT (join-flattened)")
        ax[0].plot(xs, [micro([r for r in res_a if r["scale"] == s], "one")[2] for s in scales], "^:", label="ONE (one instance per slot)")
        ax[0].set_xscale("log"); ax[0].set_xlabel("entities in the database"); ax[0].set_ylabel("slot F1"); ax[0].legend(); ax[0].set_title("L1: parents in a given MFrag")
        ax[1].plot(xs, [100*sum(r['rel'][1] for r in res_a if r["scale"] == s)/max(1,len([r for r in res_a if r["scale"] == s])) for s in scales], "o-", label="REL")
        ax[1].plot(xs, [100*sum(r['flat'][1] for r in res_a if r["scale"] == s)/max(1,len([r for r in res_a if r["scale"] == s])) for s in scales], "s--", label="FLAT")
        ax[1].set_xscale("log"); ax[1].set_xlabel("entities in the database"); ax[1].set_ylabel("false parents per 100 families"); ax[1].legend(); ax[1].set_title("Spurious parents")
        fig.tight_layout(); fig.savefig(os.path.join(HERE, "results", "l1.png"), dpi=130)
    except Exception as e:  # plotting is optional
        print("plot skipped:", e)


if __name__ == "__main__":
    main()
