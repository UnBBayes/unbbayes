"""Experiment 3b: the elicited prior by model tier.

Reads what run.py and cap_ablation.py wrote in results/ (raw.json, raw_cap.json, elicit/) and
writes results/tiers.md: one line per model, grouped by tier. A tier line pools the models of one
tier; nothing is pooled across tiers.

    uv run python exp3b_model_tiers/tiers.py

Tiers are fixed here by size and hosting, before looking at any result:
S = open weights up to about 12 billion parameters, M = open weights of 20 billion and more,
F = hosted model of a research lab.
"""
import glob
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from run import DOMAINS, auroc, build, cands  # noqa: E402

# tier, display name, parameters (billions), size on disk
MODELS = {
    "ollama_llama3.2_latest": ("S", "llama3.2 (3B)", 3, "2.0 GB"),
    "ollama_qwen3_8b": ("S", "qwen3:8b", 8, "5.2 GB"),
    "ollama_qwen3.5_9b": ("S", "qwen3.5:9b", 9, "7.6 GB"),
    "ollama_gemma4_12b": ("S", "gemma4:12b", 12, "7.7 GB"),
    "ollama_gpt_oss_20b": ("M", "gpt-oss:20b", 20, "13 GB"),
    "ollama_nemotron_3.5_lightning_30b": ("M", "nemotron-3.5-lightning:30b", 30, "19 GB"),
    "claude_claude_fable_5_2": ("F", "Claude Fable 5.2", None, "hosted"),
}
TIER_NAME = {"S": "S · small local (up to 12B)", "M": "M · mid-size open weights (20B to 30B here)",
             "F": "F · frontier lab model"}
REC = "EB+T/cap0.5"


def f1(rows):
    tp = sum(r["tp"] for r in rows); fp = sum(r["fp"] for r in rows); fn = sum(r["fn"] for r in rows)
    return 2 * tp / max(1, 2 * tp + fp + fn)


def paired(rows, arm, base, rng, n_boot=2000):
    """F1 of `arm` minus F1 of `base`; bootstrap over datasets (domain, size, seed), which every model shares."""
    key = lambda r: (r["domain"], r["scale"], r["ds"])
    a, b = {}, {}
    for r in rows:
        if r["arm"] == arm:
            a.setdefault(key(r), []).append(r)
        elif r["arm"] == base:
            b.setdefault(key(r), []).append(r)
    ks = sorted(a)
    flat = lambda d, keys: [r for k in keys for r in d[k]]
    diff = f1(flat(a, ks)) - f1(flat(b, ks))
    boots = []
    for _ in range(n_boot):
        pick = [ks[i] for i in rng.integers(0, len(ks), len(ks))]
        boots.append(f1(flat(a, pick)) - f1(flat(b, pick)))
    lo, hi = np.percentile(boots, [2.5, 97.5])
    return diff, lo, hi


def cell(x):
    d, lo, hi = x
    return f"{d:+.3f} [{lo:+.3f}, {hi:+.3f}]"


def statement_vectors(elics):
    """Stated probabilities of every model on the same list of candidates, and the hand-written truth."""
    vec, truth = {m: [] for m in elics}, []
    for name in DOMAINS:
        schema, order, th = build(name)
        for child in order:
            slots = cands(schema, order, child)
            if not slots or any(child not in elics[m][name] for m in elics):
                continue
            ts = {f.slot for f in th.get(child, [])}
            truth.append(np.array([s in ts for s in slots]))
            for m in elics:
                vec[m].append(np.clip(np.array(elics[m][name][child]["pi"], dtype=float), 0.02, 0.98))
    return {m: np.concatenate(v) for m, v in vec.items()}, np.concatenate(truth)


def main():
    res = os.path.join(HERE, "results")
    elics = {os.path.basename(p)[:-5]: json.load(open(p)) for p in sorted(glob.glob(os.path.join(res, "elicit", "*.json")))}
    raw = json.load(open(os.path.join(res, "raw.json")))
    rows, transfers = raw["rows"], raw["transfers"]
    cap = json.load(open(os.path.join(res, "raw_cap.json")))
    order = [m for m in MODELS if m in elics]
    rng = np.random.default_rng(7)
    vec, truth = statement_vectors(elics)
    n_true = int(truth.sum())
    open_w = [m for m in order if MODELS[m][0] != "F"]

    out = ["# Experiment 3b: the elicited prior by model tier", "",
           f"Seven models, {len(truth)} candidate slots, {n_true} of them true in the hand-written structures. "
           "Slot F1, micro-averaged over four domains and 12 datasets per domain and size. "
           "Intervals: 95%, paired bootstrap over datasets. Tiers are never pooled.", "",
           "## 1. The statements, and the trust the learner gives them", "",
           "'Against the author' uses the hand-written structures, whose author is of the frontier model's family. "
           "'Against the other open-weight models' uses as reference the " + str(n_true) + " slots with the highest mean stated "
           "probability among the open-weight models other than the one scored: it measures agreement between models, not truth.", "",
           "| tier | model | size | AUROC against the author | AUROC against the other open-weight models | asserted (p > 0.5) | precision | recall | trust carried from other domains (assertions, denials; median) | trust learned in the domain at the largest size (median) |",
           "|---|---|---|---|---|---|---|---|---|---|"]
    for m in order:
        t, label, _, size = MODELS[m]
        others = [o for o in open_w if o != m]
        mean_o = np.mean([vec[o] for o in others], axis=0)
        silver = np.zeros(len(mean_o), dtype=bool); silver[np.argsort(-mean_o, kind="stable")[:n_true]] = True
        s = vec[m]; asserted = s > 0.5
        prec = (asserted & truth).sum() / max(1, asserted.sum()); rec = (asserted & truth).sum() / n_true
        tr = np.median(np.array([transfers[m][d] for d in DOMAINS]), axis=0)
        eb = [r["lam"] for r in rows if r["model"] == m and r["arm"] == "EB" and not r["twin"] and r["scale"] == 200]
        le = np.median(np.array(eb), axis=0)
        out.append(f"| {t} | {label} | {size} | {auroc(s, truth):.3f} | {auroc(s, silver):.3f} | {int(asserted.sum())} | {prec:.2f} | {rec:.2f} | "
                   f"({tr[0]:g}, {tr[1]:g}) | ({le[0]:g}, {le[1]:g}) |")

    def block(title, twin, specs):
        out.extend(["", title, "", "| tier | model | " + " | ".join(h for h, _ in specs) + " |", "|---|---|" + "---|" * len(specs)])
        for tier in "SMF":
            ms = [m for m in order if MODELS[m][0] == tier]
            for m in ms + (["__tier__"] if len(ms) > 1 else []):
                cells = []
                for _, (src, arm, scales) in specs:
                    rs = [r for r in src if r["twin"] == twin and r["scale"] in scales
                          and (r["model"] in ms if m == "__tier__" else r["model"] == m)]
                    cells.append(cell(paired(rs, arm, "UNIF", rng)))
                name = f"**all of tier {tier}**" if m == "__tier__" else MODELS[m][1]
                out.append(f"| {tier} | {name} | " + " | ".join(cells) + " |")

    all_s = (10, 20, 50, 100, 200)
    block("## 2. Benefit: plausible worlds, recommended arm (learned trust, carried over, capped at 0.5) minus no statements", False,
          [("10/30/90 entities", (cap, REC, (10,))), ("two smallest sizes", (cap, REC, (10, 20))),
           ("50/150/450", (cap, REC, (50,))), ("200/600/1800", (cap, REC, (200,))), ("all five sizes", (cap, REC, all_s))])
    block("## 3. Safety: twin worlds (the model's common sense is wrong), all five sizes pooled, each arm minus no statements", True,
          [("recommended (capped)", (cap, REC, all_s)), ("learned, no cap", (cap, "EB+T", all_s)),
           ("carried trust, fixed", (cap, "TRANSFER", all_s)), ("face value", (rows, "FACE", all_s)), ("constraints", (rows, "HARD", all_s))])
    block("## 4. Safety at the smallest size (10/30/90 entities), twin worlds", True,
          [("recommended (capped)", (cap, REC, (10,))), ("learned, no cap", (cap, "EB+T", (10,))),
           ("carried trust, fixed", (cap, "TRANSFER", (10,))), ("face value", (rows, "FACE", (10,))), ("constraints", (rows, "HARD", (10,)))])
    block("## 5. Which safeguard does the work: plausible worlds, all five sizes pooled, each arm minus no statements", False,
          [("recommended (capped)", (cap, REC, all_s)), ("learned, no cap", (cap, "EB+T", all_s)),
           ("carried trust, fixed", (cap, "TRANSFER", all_s)), ("face value", (rows, "FACE", all_s)), ("constraints", (rows, "HARD", all_s))])
    block("## 6. The same at the largest size (200/600/1800 entities), plausible worlds", False,
          [("recommended (capped)", (cap, REC, (200,))), ("learned, no cap", (cap, "EB+T", (200,))),
           ("carried trust, fixed", (cap, "TRANSFER", (200,))), ("face value", (rows, "FACE", (200,))), ("constraints", (rows, "HARD", (200,)))])

    gain = np.array([f1([r for r in cap if r["model"] == m and not r["twin"] and r["scale"] == 10 and r["arm"] == REC])
                     - f1([r for r in cap if r["model"] == m and not r["twin"] and r["scale"] == 10 and r["arm"] == "UNIF"]) for m in order])
    out += ["", "## 7. Worst single cell of the recommended arm (any size), per model", "",
            "| tier | model | plausible worlds | twin worlds |", "|---|---|---|---|"]
    for m in order:
        worst = []
        for twin in (False, True):
            ds = []
            for s in all_s:
                rs = [r for r in cap if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                ds.append((f1([r for r in rs if r["arm"] == REC]) - f1([r for r in rs if r["arm"] == "UNIF"]), s))
            d, s = min(ds)
            worst.append(f"{d:+.3f} at {s}/{3 * s}/{9 * s}")
        out.append(f"| {MODELS[m][0]} | {MODELS[m][1]} | {worst[0]} | {worst[1]} |")

    q = np.array([auroc(vec[m], truth) for m in order])
    lam = np.array([np.median(np.array([transfers[m][d] for d in DOMAINS]), axis=0)[0] for m in order])
    lam_in = np.array([np.median(np.array([r["lam"] for r in rows if r["model"] == m and r["arm"] == "EB" and not r["twin"] and r["scale"] == 200]), axis=0)[0]
                       for m in order])

    def rank(x):
        """Average ranks, so that ties do not depend on the order of the models."""
        x = np.asarray(x, dtype=float); r = np.empty(len(x))
        for i, v in enumerate(x):
            r[i] = (x < v).sum() + ((x == v).sum() + 1) / 2
        return r

    rho = lambda a, b: float(np.corrcoef(rank(a), rank(b))[0, 1])
    idx = [order.index(m) for m in open_w]
    par = np.array([MODELS[m][2] for m in open_w], dtype=float)
    out += ["", "## 8. Does the trust follow quality or size?", "",
            "Spearman rank correlations (average ranks for ties). Quality is the AUROC of the statements against the author's structures.", "",
            "| pair | seven models | six open-weight models |", "|---|---|---|",
            f"| trust carried from other domains (assertions) and quality | {rho(lam, q):.2f} | {rho(lam[idx], q[idx]):.2f} |",
            f"| trust learned in the domain at the largest size (assertions) and quality | {rho(lam_in, q):.2f} | {rho(lam_in[idx], q[idx]):.2f} |",
            f"| trust carried from other domains and number of parameters | not defined (hosted model) | {rho(lam[idx], par):.2f} |",
            f"| quality and number of parameters | not defined (hosted model) | {rho(q[idx], par):.2f} |",
            f"| gain of the recommended arm at the smallest size and quality | {rho(gain, q):.2f} | {rho(gain[idx], q[idx]):.2f} |"]

    # agreement between models: Spearman correlation of the stated probabilities over all candidates
    names = [MODELS[m][1] for m in order]
    out += ["", "## 9. Agreement between models' statements", "",
            f"Spearman correlation of the stated probabilities over the {len(truth)} candidates. The last column and row use the author's structures "
            "(1 for a true slot, 0 otherwise). The two qwen models are the only pair of elicitors from one maker.", "",
            "| | " + " | ".join(names) + " | author's structures |", "|---|" + "---|" * (len(names) + 1)]
    for m in order:
        out.append(f"| {MODELS[m][1]} | " + " | ".join("—" if o == m else f"{rho(vec[m], vec[o]):.2f}" for o in order)
                   + f" | {rho(vec[m], truth.astype(float)):.2f} |")
    crowd = np.mean([vec[o] for o in open_w if o != "ollama_llama3.2_latest"], axis=0)
    out += ["", f"Mean statement of the five open-weight models other than the 3B one, scored against the author's structures: AUROC {auroc(crowd, truth):.3f}. "
            f"Mean statement of all six open-weight models: AUROC {auroc(np.mean([vec[o] for o in open_w], axis=0), truth):.3f}."]
    # pilot values of the tests registered in evaluation-plan.md (H3, H4 and H10), by tier
    both = cap + [r for r in rows if r["arm"] in ("FACE", "HARD")]
    small = (10, 20)
    out += ["", "## 10. Pilot values of the registered tests, by tier (plausible worlds)", "",
            "| tier | H3 benefit: recommended minus no statements, two smallest sizes | H4 (b): carried trust added to learned trust, both capped, two smallest sizes "
            "| H10 (c): recommended minus the same arm without the cap, all sizes | H10 (c): recommended minus face value, all sizes |", "|---|---|---|---|---|"]
    for tier in "SMF":
        ms = [m for m in order if MODELS[m][0] == tier]
        pick = lambda scales: [r for r in both if not r["twin"] and r["scale"] in scales and r["model"] in ms]
        out.append(f"| {tier} ({len(ms)} model{'s' if len(ms) > 1 else ''}) | {cell(paired(pick(small), REC, 'UNIF', rng))} | {cell(paired(pick(small), REC, 'EB/cap0.5', rng))} | "
                   f"{cell(paired(pick(all_s), REC, 'EB+T', rng))} | {cell(paired(pick(all_s), REC, 'FACE', rng))} |")

    def tier_gap(scales, hi, lo, n_boot=2000):
        """Gain of tier `hi` minus gain of tier `lo` (recommended minus no statements), bootstrap over shared datasets."""
        key = lambda r: (r["domain"], r["scale"], r["ds"])
        cells = {}
        for r in cap:
            if not r["twin"] and r["scale"] in scales and r["arm"] in (REC, "UNIF"):
                cells.setdefault((MODELS[r["model"]][0], r["arm"], key(r)), []).append(r)
        ks = sorted({k for (_, _, k) in cells})
        g = lambda tier, keys: f1([r for k in keys for r in cells[(tier, REC, k)]]) - f1([r for k in keys for r in cells[(tier, "UNIF", k)]])
        d = g(hi, ks) - g(lo, ks)
        boots = []
        for _ in range(n_boot):
            pk = [ks[i] for i in rng.integers(0, len(ks), len(ks))]
            boots.append(g(hi, pk) - g(lo, pk))
        lo_, hi_ = np.percentile(boots, [2.5, 97.5])
        return d, lo_, hi_

    out += ["", f"H10 (d), gain of one tier minus gain of another at the two smallest sizes: F minus S {cell(tier_gap(small, 'F', 'S'))} "
            f"(the tier F model shares a family with the author, so this is not evidence); M minus S {cell(tier_gap(small, 'M', 'S'))}."]
    with open(os.path.join(res, "tiers.md"), "w") as f:
        f.write("\n".join(out) + "\n")
    print("\n".join(out))


if __name__ == "__main__":
    main()
