"""Experiment 2: what is an elicited structure prior worth, what does a wrong one cost, and can the trust be learned?

Part A checks the asymptotics behind approach.md (Proposition 2) by simulation:
  a prior that wrongly ASSERTS a superfluous parent with log-odds kappa is overridden only at
  N* ~ exp(2 kappa / d) observations (d = extra free parameters), while a prior that wrongly
  DENIES a true parent with log-odds kappa is overridden at N* ~ kappa / I (I = conditional
  mutual information in nats).

Part B runs the learner of approach.md (Method A) on random theories with a SIMULATED elicitation
whose error rates are controlled, and compares six ways of using it:
  UNIF      ignore it (sparsity prior only)
  FACE      take the stated probabilities at face value (trust 1)
  FIX3      over-trust it (trust 3, fixed)
  HARD      use it as constraints: asserted slots required, denied slots forbidden
  EB-sym    one trust parameter learned from the data (type-II MAP)
  EB-asym   separate trust for assertions and denials, learned from the data

Run:  uv run python exp2_prior_trust/run.py            (about 5 minutes on 18 cores)
      uv run python exp2_prior_trust/run.py --quick
"""
from __future__ import annotations

import argparse
import json
import math
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.special import gammaln

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from mebnlearn.core import (Grounder, candidate_slots, learn_trust, posterior, random_schema, random_skeleton,
                            random_theory, sample, score_family, slot_logits)

HERE = os.path.dirname(__file__)

# ----------------------------------------------------------------------------------------
# Part A: the asymmetry of Bayes factors
# ----------------------------------------------------------------------------------------


def _row_ml(k1, k0, a):
    return gammaln(2 * a) - gammaln(2 * a + k1 + k0) + gammaln(a + k1) + gammaln(a + k0) - 2 * gammaln(a)


def log_bf_binary(rng, n, p_y_given_x, reps, with_other_parent=False, alpha=1.0):
    """log BF of 'Y depends on X' against 'Y does not', binary Y and X, BDeu(alpha).

    With ``with_other_parent`` both models also contain a binary parent A on which Y truly
    depends, so adding X adds d = 2 free parameters instead of d = 1.
    """
    strata = 2 if with_other_parent else 1
    shift = [0.0, 0.25] if with_other_parent else [0.0]
    n_s = rng.multinomial(n, [1 / strata] * strata, size=reps)  # (reps, strata)
    m1 = np.zeros(reps); m0 = np.zeros(reps)
    for s in range(strata):
        nx1 = rng.binomial(n_s[:, s], 0.5); nx0 = n_s[:, s] - nx1
        y1x1 = rng.binomial(nx1, min(0.95, p_y_given_x[1] + shift[s])); y1x0 = rng.binomial(nx0, min(0.95, p_y_given_x[0] + shift[s]))
        a1 = alpha / (2 * strata * 2); a0 = alpha / (strata * 2)
        m1 += _row_ml(y1x1, nx1 - y1x1, a1) + _row_ml(y1x0, nx0 - y1x0, a1)
        m0 += _row_ml(y1x1 + y1x0, n_s[:, s] - y1x1 - y1x0, a0)
    return m1 - m0


def crossing(ns, frac, level=0.5, rising=False):
    """log N at which the inclusion frequency crosses ``level`` (linear interpolation in log N)."""
    ln = np.log(ns)
    for i in range(len(ns) - 1):
        a, b = frac[i], frac[i + 1]
        if (not rising and a >= level > b) or (rising and a < level <= b):
            return float(ln[i] + (level - a) * (ln[i + 1] - ln[i]) / (b - a))
    return float("nan")


def _c(a, p):
    """Constant of the Stirling expansion of one Beta(a, a)-binomial row with success rate p:
    log ML_row = n * loglik_hat - 0.5 * log(n) + _c(a, p) + o(1)."""
    return (a - 0.5) * math.log(p * (1 - p)) + 0.5 * math.log(2 * math.pi) - (2 * gammaln(a) - gammaln(2 * a))


def predicted_log_nstar(kappa, d):
    """Closed form for the superfluous parent (approach.md, Proposition 2 with its constant):
    log BF = 0.5 * chi2_d - (d/2) * log N + c + o(1), so the half-way point is at
    log N* = (2/d) * (kappa + c) + median(chi2_d) / d."""
    from scipy.stats import chi2
    if d == 1:   # M1: two rows of N/2, a = 1/4; M0: one row of N, a = 1/2; P(Y=1) = 0.3
        c = math.log(2) + 2 * _c(0.25, 0.3) - _c(0.5, 0.3)
    else:        # two strata (P(Y=1) = 0.3 and 0.55); M1: four rows of N/4, a = 1/8; M0: two rows of N/2, a = 1/4
        c = (2 * math.log(4) - math.log(2)) + 2 * _c(0.125, 0.3) + 2 * _c(0.125, 0.55) - _c(0.25, 0.3) - _c(0.25, 0.55)
    return (2.0 / d) * (kappa + c) + chi2.median(d) / d


def part_a(quick: bool):
    rng = np.random.default_rng(7)
    reps = 4000 if quick else 20000
    ns = np.unique(np.round(2 ** np.arange(3, 21.01, 0.5)).astype(int))
    out = {"spurious": {}, "denied": {}}
    # (1) superfluous parent wrongly asserted with prior log-odds kappa
    for d, other, kappas in ((1, False, (1.0, 2.0, 3.0, 4.0, 5.0, 6.0)), (2, True, (2.0, 4.0, 6.0, 8.0, 10.0, 12.0))):
        bfs = [log_bf_binary(rng, int(n), (0.3, 0.3), reps, other) for n in ns]
        res = []
        for kappa in kappas:
            frac = np.array([(b + kappa > 0).mean() for b in bfs])
            res.append((kappa, crossing(ns, frac), predicted_log_nstar(kappa, d)))
        big = [(k, c) for k, c, _ in res if not math.isnan(c) and c >= math.log(100)]  # asymptotic regime only
        slope = float(np.polyfit([k for k, _ in big], [c for _, c in big], 1)[0]) if len(big) >= 2 else float("nan")
        out["spurious"][d] = dict(points=res, slope=slope, predicted=2.0 / d)
    # (2) true parent wrongly denied with prior log-odds -kappa
    for delta in (0.3, 0.15):
        p = (0.3, 0.3 + delta)
        py = 0.5 * p[0] + 0.5 * p[1]
        h = lambda q: -(q * math.log(q) + (1 - q) * math.log(1 - q))
        info = h(py) - 0.5 * h(p[0]) - 0.5 * h(p[1])
        bfs = [log_bf_binary(rng, int(n), p, reps) for n in ns]
        res = []
        for kappa in (0.0, 1.0, 2.0, 3.0, 4.0, 5.0, 6.0):
            frac = np.array([(b - kappa > 0).mean() for b in bfs])
            res.append((kappa, crossing(ns, frac, rising=True)))
        ks = np.array([k for k, c in res if not math.isnan(c)]); n_star = np.exp([c for k, c in res if not math.isnan(c)])
        slope = float(np.polyfit(ks, n_star, 1)[0]) if len(ks) >= 2 else float("nan")
        out["denied"][delta] = dict(points=res, info=info, slope=slope, predicted=1.0 / info)
    return out


# ----------------------------------------------------------------------------------------
# Part B: simulated elicitation on random theories
# ----------------------------------------------------------------------------------------

REGIMES = {  # (P(assert | true parent), P(assert | ancestor that is not a parent), P(assert | other))
    "good": (0.85, 0.05, 0.05),
    "mediocre": (0.60, 0.20, 0.20),
    "indirect": (0.85, 0.70, 0.05),   # also asserts indirect (ancestor) influences: a known LLM failure
    "uninformative": (0.30, 0.30, 0.30),
    "adversarial": (0.10, 0.50, 0.50),
}
ARMS = ["UNIF", "FACE", "FIX3", "HARD", "EB-sym", "EB-asym"]


def ancestors(theory, child):
    seen, stack = set(), [f.slot.attr for f in theory.families[child].features]
    while stack:
        a = stack.pop()
        if a not in seen:
            seen.add(a)
            stack.extend(f.slot.attr for f in theory.families[a].features)
    return seen


def one_rep(args):
    seed, scale = args
    rng = np.random.default_rng(seed)
    schema = random_schema(rng)
    theory = random_theory(rng, schema)
    skel = random_skeleton(rng, schema, {"T0": scale, "T1": 3 * scale, "T2": 9 * scale})
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    fams, truth, anc, bases, etypes = [], [], [], [], []
    for i, child in enumerate(theory.order):
        slots = candidate_slots(schema, child, 2, allowed=set(theory.order[:i]))
        if not slots:
            continue
        fams.append(score_family(schema, g, vals, child, slots, max_parents=2))
        true_slots = {f.slot for f in theory.families[child].features}
        truth.append(np.array([s in true_slots for s in slots]))
        parents = {f.slot.attr for f in theory.families[child].features}
        an = ancestors(theory, child) - parents
        anc.append(np.array([(s.attr in an) and (s not in true_slots) for s in slots]))
        bases.append(-math.log(len(slots)))
        etypes.append(schema.attr(child).etype)
    rows = []
    for regime, (p_true, p_anc, p_other) in REGIMES.items():
        pis = []
        for t, an in zip(truth, anc):
            p_assert = np.where(t, p_true, np.where(an, p_anc, p_other))
            asserted = rng.random(len(t)) < p_assert
            pis.append(np.where(asserted, rng.uniform(0.7, 0.95, len(t)), rng.uniform(0.05, 0.3, len(t))))
        trust = {"UNIF": (0.0, 0.0), "FACE": (1.0, 1.0), "FIX3": (3.0, 3.0)}
        trust["EB-sym"], _ = learn_trust(fams, pis, bases, symmetric=True)
        trust["EB-asym"], _ = learn_trust(fams, pis, bases)
        for arm in ARMS:
            for fs, pi, b, t, et in zip(fams, pis, bases, truth, etypes):
                if arm == "HARD":
                    top = np.argsort(-pi)[:2]
                    pred = np.zeros(len(t), dtype=bool)
                    pred[[j for j in top if pi[j] > 0.5]] = True
                else:
                    lp_, ln_ = trust[arm]
                    _, pip, _ = posterior(fs, slot_logits(pi, b, lp_, ln_))
                    pred = pip > 0.5
                rows.append(dict(seed=seed, scale=scale, regime=regime, arm=arm, etype=et,
                                 tp=int((pred & t).sum()), fp=int((pred & ~t).sum()), fn=int((~pred & t).sum()),
                                 fp_anc=int((pred & ~t & anc[fams.index(fs)]).sum()),
                                 lam_pos=trust.get(arm, (None, None))[0], lam_neg=trust.get(arm, (None, None))[1]))
    return rows


def f1(rows):
    tp = sum(r["tp"] for r in rows); fp = sum(r["fp"] for r in rows); fn = sum(r["fn"] for r in rows)
    p = tp / (tp + fp) if tp + fp else 1.0; rc = tp / (tp + fn) if tp + fn else 1.0
    return 2 * p * rc / (p + rc) if p + rc else 0.0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--quick", action="store_true")
    ap.add_argument("--reps", type=int, default=60)
    args = ap.parse_args()
    os.makedirs(os.path.join(HERE, "results"), exist_ok=True)

    a = part_a(args.quick)
    out = ["# Experiment 2 results", "", "## Part A: the asymmetry of Bayes factors (simulation against Proposition 2)", "",
           "A superfluous binary parent wrongly asserted with prior log-odds kappa. N* is the sample size at which it is",
           "rejected half the time. Predicted: log N* = (2/d) kappa + constant.", "",
           "| extra parameters d | prior log-odds kappa | N* simulated | N* predicted (closed form) |", "|---|---|---|---|"]
    for d in (1, 2):
        for k, c, pred in a["spurious"][d]["points"]:
            out.append(f"| {d} | {k:g} | " + ("—" if math.isnan(c) else f"{math.exp(c):,.0f}") + f" | {math.exp(pred):,.0f} |")
    out += ["", "Fitted slope of log N* against kappa, using the points with N* >= 100 (the asymptotic regime):", "",
            "| d | fitted | predicted 2/d |", "|---|---|---|"]
    for d in (1, 2):
        out.append(f"| {d} | {a['spurious'][d]['slope']:.2f} | {a['spurious'][d]['predicted']:.2f} |")
    out += ["", "A true binary parent wrongly denied with prior log-odds -kappa. N* is the sample size at which it is accepted",
            "half the time. Predicted: N* grows linearly in kappa with slope about 1/I (I = mutual information, nats).", "",
            "| effect (difference in P(Y=1)) | I (nats) | " + " | ".join(f"kappa={k:g}" for k, _ in a["denied"][0.3]["points"]) + " | fitted slope of N* | predicted 1/I |",
            "|---|---|" + "---|" * (len(a["denied"][0.3]["points"]) + 2)]
    for delta in (0.3, 0.15):
        r = a["denied"][delta]
        out.append(f"| {delta} | {r['info']:.4f} | " + " | ".join("—" if math.isnan(c) else f"{math.exp(c):,.0f}" for _, c in r["points"]) + f" | {r['slope']:.1f} | {r['predicted']:.1f} |")

    reps = 8 if args.quick else args.reps
    scales = [10, 20, 50, 100, 200, 500] if not args.quick else [20, 100]
    jobs = [(20000 + r, s) for s in scales for r in range(reps)]
    with ProcessPoolExecutor() as ex:
        rows = [x for part in ex.map(one_rep, jobs, chunksize=2) for x in part]
    json.dump(dict(part_a=a, part_b=rows), open(os.path.join(HERE, "results", "raw.json"), "w"), default=float)

    out += ["", "## Part B: simulated elicitation, six ways of using it", "",
            f"{reps} random theories per size. Slot F1 of the median-probability model (posterior inclusion > 0.5), micro-averaged.", ""]
    for regime in REGIMES:
        out += [f"### Elicitation regime: {regime} (asserts a true parent with p={REGIMES[regime][0]}, an indirect ancestor with p={REGIMES[regime][1]}, anything else with p={REGIMES[regime][2]})", "",
                "| entities (T0/T1/T2) | " + " | ".join(ARMS) + " | learned trust, EB-asym (assert, deny) |", "|---|" + "---|" * (len(ARMS) + 1)]
        for s in scales:
            rs = [r for r in rows if r["regime"] == regime and r["scale"] == s]
            eb = [r for r in rs if r["arm"] == "EB-asym"]
            out.append(f"| {s}/{3*s}/{9*s} | " + " | ".join(f"{f1([r for r in rs if r['arm'] == arm]):.3f}" for arm in ARMS)
                       + f" | {np.mean([r['lam_pos'] for r in eb]):.2f}, {np.mean([r['lam_neg'] for r in eb]):.2f} |")
        out.append("")
    out += ["### The data-poor templates only (type T0, the smallest entity set)", "",
            "| regime | entities in T0 | " + " | ".join(ARMS) + " |", "|---|---|" + "---|" * len(ARMS)]
    for regime in REGIMES:
        for s in scales[:4]:
            rs = [r for r in rows if r["regime"] == regime and r["scale"] == s and r["etype"] == "T0"]
            out.append(f"| {regime} | {s} | " + " | ".join(f"{f1([r for r in rs if r['arm'] == arm]):.3f}" for arm in ARMS) + " |")
    out += ["", "### Wrongly included indirect influences (ancestors that are not parents), per 100 families, regime 'indirect'", "",
            "| entities | " + " | ".join(ARMS) + " |", "|---|" + "---|" * len(ARMS)]
    for s in scales:
        rs = [r for r in rows if r["regime"] == "indirect" and r["scale"] == s]
        out.append(f"| {s}/{3*s}/{9*s} | " + " | ".join(f"{100*np.mean([r['fp_anc'] for r in rs if r['arm'] == arm]):.1f}" for arm in ARMS) + " |")
    open(os.path.join(HERE, "results", "summary.md"), "w").write("\n".join(out) + "\n")
    print("\n".join(out))

    try:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        fig, axes = plt.subplots(1, len(REGIMES), figsize=(3.2 * len(REGIMES), 3.2), sharey=True)
        style = {"UNIF": "k-o", "FACE": "C1--s", "FIX3": "C4--x", "HARD": "C3:^", "EB-sym": "C2-.d", "EB-asym": "C0-o"}
        for ax, regime in zip(axes, REGIMES):
            for arm in ARMS:
                ax.plot([13 * s for s in scales], [f1([r for r in rows if r["regime"] == regime and r["scale"] == s and r["arm"] == arm]) for s in scales], style[arm], label=arm, ms=4)
            ax.set_xscale("log"); ax.set_title(regime); ax.set_xlabel("entities")
        axes[0].set_ylabel("slot F1"); axes[0].legend(fontsize=7)
        fig.tight_layout(); fig.savefig(os.path.join(HERE, "results", "trust.png"), dpi=130)
    except Exception as e:
        print("plot skipped:", e)


if __name__ == "__main__":
    main()
