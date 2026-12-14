"""Experiment 3, supplement. Run: uv run python exp3_real_llm_prior/baselines.py

Question: does the *form* of the learned prior matter, and does the recommended arm beat the
closest published ways of weighting structure statements? Each of those is re-implemented as a
prior over slots inside the same exact first-order score, with the same candidates, template
order, sparsity offset, statements and datasets (same seeds) as the main run.

    UNIF          statements ignored
    CH-FIX        binary noisy channel, fixed match probability 0.8: an asserted slot (stated
                  probability > 0.5) gets log-odds +log 4, any other slot -log 4. The fixed-channel
                  control of Xu and Corter (arXiv 2610.04559) uses a match probability near 0.8.
    CH-ML         binary noisy channel with two error rates fitted to the data: p_a (a slot that is
                  not a parent is asserted) and p_d (a parent is not asserted). The expert model of
                  Richardson and Domingos (ICML 2003), who fit the rates by two-fold
                  cross-validation; fitted here by type-II maximum likelihood.
    CH-T          the same channel with rates fitted on the other three domains and not revised
    WH07          energy prior of Werhli and Husmeier (2007): log-odds beta * (2 pi - 1), one
                  strength for assertions and denials, uniform hyperprior on [0, 12]; they sample
                  beta with the graph, here it is integrated on a grid
    TEMPER-1      stated logit times one learned temperature (the form of Shan and Zhou, arXiv
                  2605.01669, with a single group), learned as EB is
    EB0           two temperatures (assertions, denials), plain type-II maximum likelihood
    EB            two temperatures, sceptical hyperprior (the main run's arm)
    TRANSFER      two temperatures learned on the other three domains, not revised
    EB+T/cap0.5   two temperatures centred on the transferred ones, revised in-domain, capped
                  (the arm recommended in approach.md)

These are the prior forms of those papers, not their systems. There is one statement per slot, so
a reliability per variable pair (Xu and Corter) cannot be estimated and reduces to the shared
channel; no search over graphs is needed because the family posterior is an exact sum.
The comparison uses the four domains on which the recommended arm was designed.
"""
from __future__ import annotations

import glob
import json
import math
import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.special import logsumexp

from cap_ablation import f1, learn, logits, paired
from run import DOMAINS, build, score_dataset, sizes
from mebnlearn.core import learn_trust, posterior, slot_logits

HERE = os.path.dirname(__file__)
ARMS = ["UNIF", "CH-FIX", "CH-ML", "CH-T", "WH07", "TEMPER-1", "EB0", "EB", "TRANSFER", "EB+T/cap0.5"]
RATES = (0.01, 0.02, 0.05, 0.1, 0.2, 0.3, 0.4, 0.5)   # grid for the two channel error rates
BETAS = np.linspace(0.0, 12.0, 25)                     # grid for the Werhli-Husmeier strength


def channel_logits(pi, base, pa, pd):
    """Slot log-odds after one binary statement passed through a noisy channel."""
    return base + np.where(pi > 0.5, math.log((1 - pd) / pa), math.log(pd / (1 - pa)))


def fit_channel(fams, pis, bases):
    """Type-II maximum likelihood for (p_a, p_d) on a grid; (0.5, 0.5) is the uniform prior."""
    def value(pa, pd):
        return sum(posterior(fs, channel_logits(pi, b, pa, pd))[2] for fs, pi, b in zip(fams, pis, bases))

    best, best_val = (0.5, 0.5), value(0.5, 0.5)           # ties keep the uninformative channel
    for pa in RATES:
        for pd in RATES:
            val = value(pa, pd)
            if val > best_val + 1e-9:
                best, best_val = (pa, pd), val
    return best


def wh07_pips(fams, pis, bases):
    """Inclusion probabilities averaged over the posterior of beta (uniform hyperprior)."""
    logw, pips = [], []
    for beta in BETAS:
        res = [posterior(fs, b + beta * (2 * pi - 1)) for fs, pi, b in zip(fams, pis, bases)]
        logw.append(sum(r[2] for r in res))
        pips.append([r[1] for r in res])
    w = np.exp(np.array(logw) - logsumexp(logw))
    mean_beta = float(w @ BETAS)
    return [sum(w[k] * pips[k][a] for k in range(len(BETAS))) for a in range(len(fams))], mean_beta


def transfer_channel(held_out_and_elics):
    """Channel rates per model, fitted on the plausible versions of the other three domains."""
    held_out, elics = held_out_and_elics
    fams, kids, doms = [], [], []
    for name in DOMAINS:
        if name == held_out:
            continue
        for rep in range(3):                                  # the datasets of the main run's transfer
            f, _, children = score_dataset(900 + rep, name, False, 200)
            fams += f; kids += children; doms += [name] * len(f)
    bases = [-math.log(len(x.slots)) for x in fams]
    out = {}
    for model, elic in elics.items():
        pis = [np.array(elic[d][c]["pi"]) for d, c in zip(doms, kids)]
        out[model] = fit_channel(fams, pis, bases)
    return held_out, out


def one_dataset(args):
    seed, name, twin, scale, elics, transfers, ch_transfers = args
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
        pips, par = {}, {}

        def tempered(lam, rho=None):
            return [posterior(fs, logits(fs, pi, b, lam, n, r, rho))[1]
                    for fs, pi, b, n, r in zip(fams, pis, bases, ns, rs)]

        def channel(pa, pd):
            return [posterior(fs, channel_logits(pi, b, pa, pd))[1] for fs, pi, b in zip(fams, pis, bases)]

        pips["UNIF"], par["UNIF"] = tempered((0.0, 0.0)), None
        pips["CH-FIX"], par["CH-FIX"] = channel(0.2, 0.2), (0.2, 0.2)
        par["CH-ML"] = fit_channel(fams, pis, bases)
        pips["CH-ML"] = channel(*par["CH-ML"])
        par["CH-T"] = tuple(ch_transfers[name][model])
        pips["CH-T"] = channel(*par["CH-T"])
        pips["WH07"], par["WH07"] = wh07_pips(fams, pis, bases)
        par["TEMPER-1"] = learn_trust(fams, pis, bases, symmetric=True)[0]
        pips["TEMPER-1"] = tempered(par["TEMPER-1"])
        par["EB0"] = learn_trust(fams, pis, bases, rate=0.0)[0]
        pips["EB0"] = tempered(par["EB0"])
        par["EB"] = learn_trust(fams, pis, bases)[0]
        pips["EB"] = tempered(par["EB"])
        par["TRANSFER"] = t_trust
        pips["TRANSFER"] = tempered(t_trust)
        par["EB+T/cap0.5"] = learn(fams, pis, bases, ns, rs, 0.5, t_trust, 1.0, np.linspace(0.0, 4.0, 17))
        pips["EB+T/cap0.5"] = tempered(par["EB+T/cap0.5"], 0.5)

        for arm in ARMS:
            tp = fp = fn = 0
            for pip, t in zip(pips[arm], truth):
                pred = pip > 0.5
                tp += int((pred & t).sum()); fp += int((pred & ~t).sum()); fn += int((~pred & t).sum())
            rows.append(dict(model=model, domain=name, twin=twin, scale=scale, arm=arm, tp=tp, fp=fp, fn=fn,
                             par=par[arm], ds=seed))
    return rows


def main():
    elics = {os.path.basename(p)[:-5]: json.load(open(p)) for p in sorted(glob.glob(os.path.join(HERE, "results", "elicit", "*.json")))}
    for e in elics.values():
        for dom in e.values():
            for c in dom.values():
                c["pi"] = [float(min(max(x, 0.02), 0.98)) for x in c["pi"]]
    transfers = json.load(open(os.path.join(HERE, "results", "raw.json")))["transfers"]
    scales, reps = [10, 20, 50, 100, 200], 12
    with ProcessPoolExecutor() as ex:
        ch_transfers = dict(ex.map(transfer_channel, [(d, elics) for d in DOMAINS]))
        jobs = [(3000 + 97 * r + (1000 if twin else 0), name, twin, s, elics, transfers, ch_transfers)
                for name in DOMAINS for twin in (False, True) for s in scales for r in range(reps)]
        rows = [x for part in ex.map(one_dataset, jobs, chunksize=2) for x in part]
    json.dump(dict(rows=rows, ch_transfers=ch_transfers), open(os.path.join(HERE, "results", "raw_baselines.json"), "w"))

    rng = np.random.default_rng(7)
    out = ["# Experiment 3, supplement: the closest published prior forms as baselines", "",
           "Slot F1, micro-averaged over four domains, 12 datasets per domain and size. Arms are described in `baselines.py`.", ""]
    for twin, title in ((False, "Plausible structures"), (True, "Random twins")):
        out += [f"## {title}", ""]
        for m in elics:
            out += [f"### {m}", "", "| entities (s/3s/9s) | " + " | ".join(ARMS) + " |", "|---|" + "---|" * len(ARMS)]
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                out.append(f"| {s}/{3*s}/{9*s} | " + " | ".join(f"{f1([r for r in rs if r['arm'] == a]):.3f}" for a in ARMS) + " |")
            out.append("")

    out += ["## Channel rates fitted on the other three domains (p_a, p_d), per held-out domain", "",
            "| model | " + " | ".join(DOMAINS) + " |", "|---|" + "---|" * len(DOMAINS)]
    for m in elics:
        out.append(f"| {m} | " + " | ".join(f"{ch_transfers[d][m][0]:g}, {ch_transfers[d][m][1]:g}" for d in DOMAINS) + " |")
    out += ["", "## Paired difference in F1: recommended arm minus each baseline (95% bootstrap interval over datasets)", ""]
    show = ["UNIF", "CH-FIX", "CH-ML", "CH-T", "WH07", "TEMPER-1", "EB", "TRANSFER"]
    for twin, title in ((False, "Plausible structures"), (True, "Random twins")):
        out += [f"### {title}", "", "| model | entities | " + " | ".join("vs " + a for a in show) + " |", "|---|---|" + "---|" * len(show)]
        for m in elics:
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                cells = []
                for a in show:
                    d, lo, hi = paired(rs, "EB+T/cap0.5", a, rng)
                    cells.append(f"{d:+.3f} [{lo:+.3f}, {hi:+.3f}]")
                out.append(f"| {m} | {s}/{3*s}/{9*s} | " + " | ".join(cells) + " |")
        out.append("")

    out += ["## Does the form matter among in-domain learners? Paired difference against EB0 (two temperatures, plain maximum likelihood)", ""]
    forms = ["CH-ML", "WH07", "TEMPER-1", "EB"]
    for twin, title in ((False, "Plausible structures"), (True, "Random twins")):
        out += [f"### {title}", "", "| model | entities | " + " | ".join(a + " − EB0" for a in forms) + " |", "|---|---|" + "---|" * len(forms)]
        for m in elics:
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                cells = []
                for a in forms:
                    d, lo, hi = paired(rs, a, "EB0", rng)
                    cells.append(f"{d:+.3f} [{lo:+.3f}, {hi:+.3f}]")
                out.append(f"| {m} | {s}/{3*s}/{9*s} | " + " | ".join(cells) + " |")
        out.append("")

    out += ["## Worst case over the five elicitors and five sizes: lowest paired difference against UNIF", "",
            "| arm | plausible structures | random twins |", "|---|---|---|"]
    for a in ARMS[1:]:
        cells = []
        for twin in (False, True):
            worst = None
            for m in elics:
                for s in scales:
                    rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                    d = f1([r for r in rs if r["arm"] == a]) - f1([r for r in rs if r["arm"] == "UNIF"])
                    if worst is None or d < worst[0]:
                        worst = (d, m, s)
            cells.append(f"{worst[0]:+.3f} ({worst[1]}, {worst[2]}/{3*worst[2]}/{9*worst[2]})")
        out.append(f"| {a} | " + " | ".join(cells) + " |")
    out += ["", "## Mean paired difference against UNIF over the five sizes", "",
            "| model | world | " + " | ".join(ARMS[1:]) + " |", "|---|---|" + "---|" * (len(ARMS) - 1)]
    for m in elics:
        for twin, w in ((False, "plausible"), (True, "twins")):
            cells = []
            for a in ARMS[1:]:
                ds = []
                for s in scales:
                    rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                    ds.append(f1([r for r in rs if r["arm"] == a]) - f1([r for r in rs if r["arm"] == "UNIF"]))
                cells.append(f"{np.mean(ds):+.3f}")
            out.append(f"| {m} | {w} | " + " | ".join(cells) + " |")
    out.append("")
    with open(os.path.join(HERE, "results", "baselines.md"), "w") as f:
        f.write("\n".join(out))
    print("\n".join(out[:70]))


if __name__ == "__main__":
    main()
