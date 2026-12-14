"""Experiment 3, diagnostics: which edges does the elicited prior add, and where do the wrong ones sit?

Reads results/raw.json (written by run.py) and re-scores the plausible datasets of one size to
list the slots that enter the median-probability model only because of the prior.

Run:  uv run python exp3_real_llm_prior/diagnose.py
"""
from __future__ import annotations

import collections
import glob
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.dirname(__file__))
from domains import DOMAINS
from mebnlearn.core import is_single_valued, learn_trust, posterior, slot_logits
from run import ELICIT_DIR, HERE, build, score_dataset, slot_text


def main():
    raw = json.load(open(os.path.join(HERE, "results", "raw.json")))["rows"]
    models = sorted({r["model"] for r in raw})
    scales = sorted({r["scale"] for r in raw})
    out = ["# Experiment 3 diagnostics", "", "## Edges added by the prior (plausible structures)", "",
           "Net change in true and false slots of the median-probability model when the learned-trust prior (EB) replaces",
           "the uniform prior, summed over the 48 datasets of each size.", "",
           "| model | entities | true slots added | false slots added | share of the added slots that are true |", "|---|---|---|---|---|"]
    for m in models:
        for s in scales:
            rs = [r for r in raw if r["model"] == m and not r["twin"] and r["scale"] == s]
            u = [r for r in rs if r["arm"] == "UNIF"]; e = [r for r in rs if r["arm"] == "EB"]
            dtp = sum(r["tp"] for r in e) - sum(r["tp"] for r in u); dfp = sum(r["fp"] for r in e) - sum(r["fp"] for r in u)
            share = f"{dtp / (dtp + dfp):.2f}" if dtp + dfp > 0 and dtp >= 0 and dfp >= 0 else "n/a"
            out.append(f"| {m} | {s}/{3*s}/{9*s} | {dtp:+d} | {dfp:+d} | {share} |")

    elics = {os.path.basename(p)[:-5]: json.load(open(p)) for p in sorted(glob.glob(os.path.join(ELICIT_DIR, "*.json")))}
    scale = 100
    out += ["", f"## Where the false additions sit (plausible structures, {scale}/{3*scale}/{9*scale} entities, 12 datasets per domain)", "",
            "A slot is listed when its posterior inclusion probability is above 0.5 with the learned-trust prior, at most 0.5",
            "with the uniform prior, and it is not a true parent.", ""]
    for model, elic in elics.items():
        tally, kinds = collections.Counter(), collections.Counter()
        for name in DOMAINS:
            schema, order, _ = build(name)
            size = {t: scale * 3 ** i for i, t in enumerate(schema.types)}
            for rep in range(12):
                fams, truth, children = score_dataset(3000 + 97 * rep, name, False, scale)
                bases = [-math.log(len(f.slots)) for f in fams]
                pis = [np.array(elic[name][c]["pi"]) for c in children]
                lam, _ = learn_trust(fams, pis, bases)
                for fs, pi, b, t, c in zip(fams, pis, bases, truth, children):
                    pe = posterior(fs, slot_logits(pi, b, *lam))[1]
                    pu = posterior(fs, slot_logits(pi, b, 0.0, 0.0))[1]
                    for j, sl in enumerate(fs.slots):
                        if pe[j] > 0.5 and pu[j] <= 0.5 and not t[j]:
                            n = size[schema.attr(c).etype]
                            tally[(f"{name}.{c}", slot_text(name, schema, c, sl), f"{pi[j]:.2f}", n, len(fs.slots))] += 1
                            kinds[("to-one" if is_single_valued(sl.path) else "to-many", n)] += 1
        out += [f"### {model}", "", "By kind of slot and number of child entities: "
                + (", ".join(f"{v} x {k[0]} with {k[1]} entities" for k, v in sorted(kinds.items(), key=lambda kv: -kv[1])) or "none") + ".", "",
                "| datasets (of 12) | child | wrongly added slot | stated probability | child entities | candidates of the child |", "|---|---|---|---|---|---|"]
        for (child, text, p, n, m_), v in tally.most_common(6):
            out.append(f"| {v} | {child} | {text} | {p} | {n} | {m_} |")
        out.append("")
    open(os.path.join(HERE, "results", "diagnose.md"), "w").write("\n".join(out) + "\n")
    print("\n".join(out))


if __name__ == "__main__":
    main()
