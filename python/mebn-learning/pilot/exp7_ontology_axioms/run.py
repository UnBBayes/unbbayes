"""Experiment 7: what does the deterministic part of an ontology buy the learner?

Three questions from pr-owl-extension.md, each about one family (a child and its candidate parents):

  A. Redundant candidates. The ontology says that property E is equivalent to property A and that
     class D is defined by the value of A. A learner that does not know this sees three candidates
     that carry the same information. Does the family posterior split?
  B. Open world. The class assertions of a share of the members are missing, and a missing assertion
     reads as "not a member" when counts are taken. Does that hurt, and does materialising the
     entailed assertions before counting repair it?
  C. Mining. Can the axioms be found in the same data, and can a threshold on exceptions tell an
     axiom with a few wrong assertions from a strong probabilistic rule?

Setting: one entity type, attributes only (the typed, relational part of an ontology is already
built into the slots of the other experiments).
  A    a property with 4 values                      E    the same property recoded (equivalent)
  D    a class defined as "A is one of two values"   B    a second property, 2 values
  X1, X2  unrelated properties                       W    equals B for 97% of entities (a rule, not an axiom)
  C    the child. World "class": C depends on D; world "value": C depends on A itself.
       In both, the second parent is B or W, with equal chance.

What the knowledge base records: a class assertion or a value of E is wrong with probability eta,
and the assertion of a true member of D is absent with probability miss.

Arms:
  UNAWARE  counts on the recorded assertions; candidates A, D, E, B, X1, X2, W
  GIVEN    the ontology is used first: E is dropped (equivalent to A), D is recomputed from A for every
           entity (materialisation), and the family {A, D} is excluded as redundant
  MINED    functional dependencies with at most 5% exceptions are mined from the training data and
           then used as in GIVEN; a mined equivalence removes the second of the two candidates

Run:  uv run python exp7_ontology_axioms/run.py            (about a minute)
      uv run python exp7_ontology_axioms/run.py --quick    (a smoke test)
"""
from __future__ import annotations

import argparse
import itertools
import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from mebnlearn.core import config_index, fitted_table, log_ml  # noqa: E402

OUT = Path(__file__).resolve().parent / "results"
NAMES = ["A", "D", "E", "B", "X1", "X2", "W"]
CARDS = {"A": 4, "D": 2, "E": 4, "B": 2, "X1": 2, "X2": 3, "W": 2}
N_TEST = 4000
TAUS = [0.0, 0.02, 0.05]
TAU_USED = 0.05          # the threshold of the MINED arm
MIN_SUPPORT = 5          # entities per value of the determining attribute
MIN_MINORITY = 0.10      # the determined attribute must not be nearly constant
RULE_STRENGTH = 0.97     # P(W = B): a strong probabilistic rule
SETTINGS = [             # (label, eta, miss)
    ("clean", 0.0, 0.0),
    ("2% wrong", 0.02, 0.0),
    ("2% wrong, 30% of members unasserted", 0.02, 0.3),
    ("2% wrong, 60% of members unasserted", 0.02, 0.6),
]
SIZES = [50, 200, 1000]


# --------------------------------------------------------------------------------------
# Generator
# --------------------------------------------------------------------------------------

def draw_world(rng: np.random.Generator) -> dict:
    while True:
        pa = rng.dirichlet(np.full(4, 4.0))
        if pa.min() >= 0.10:
            break
    members = rng.choice(4, size=2, replace=False)
    others = np.array([a for a in range(4) if a not in members])
    in_s = np.zeros(4, dtype=np.int64)
    in_s[members] = 1
    while True:
        perm = rng.permutation(4)
        if not np.array_equal(perm, np.arange(4)):
            break
    kind = "class" if rng.random() < 0.5 else "value"
    if kind == "class":
        while True:
            t = rng.uniform(0.08, 0.92, size=(2, 2))          # [d, b]
            if (np.abs(t[1] - t[0]) >= 0.25).all() and (np.abs(t[:, 1] - t[:, 0]) >= 0.15).all():
                break
        pc = t[in_s]                                           # [a, b]
    else:
        while True:
            t = rng.uniform(0.08, 0.92, size=(4, 2))          # [a, b]
            inside = np.abs(t[members[0]] - t[members[1]])
            outside = np.abs(t[others[0]] - t[others[1]])
            if (np.maximum(inside, outside) >= 0.25).all() and (np.abs(t[:, 1] - t[:, 0]) >= 0.15).all():
                break
        pc = t
    return dict(pa=pa, in_s=in_s, perm=perm, pb=rng.uniform(0.3, 0.7), px1=rng.uniform(0.3, 0.7),
                px2=rng.dirichlet(np.full(3, 4.0)), kind=kind, pc=pc,
                second="B" if rng.random() < 0.5 else "W")


def sample_entities(rng: np.random.Generator, w: dict, n: int) -> dict:
    a = rng.choice(4, size=n, p=w["pa"])
    b = (rng.random(n) < w["pb"]).astype(np.int64)
    wv = np.where(rng.random(n) < RULE_STRENGTH, b, 1 - b)
    sec = b if w["second"] == "B" else wv                  # the second parent of the child
    return dict(A=a, B=b, W=wv, S=sec,
                X1=(rng.random(n) < w["px1"]).astype(np.int64),
                X2=rng.choice(3, size=n, p=w["px2"]),
                C=(rng.random(n) < w["pc"][a, sec]).astype(np.int64))


def record(rng: np.random.Generator, w: dict, ent: dict, eta: float, miss: float) -> dict:
    """What the knowledge base holds about the entities."""
    n = len(ent["A"])
    d = w["in_s"][ent["A"]]
    d = np.where(rng.random(n) < eta, 1 - d, d)                       # wrong class assertions
    d = np.where((rng.random(n) < miss) & (d == 1), 0, d)             # members never asserted
    e = w["perm"][ent["A"]]
    e = np.where(rng.random(n) < eta, rng.integers(0, 4, size=n), e)  # wrong values of E
    return dict(A=ent["A"], D=d, E=e, B=ent["B"], X1=ent["X1"], X2=ent["X2"], W=ent["W"])


# --------------------------------------------------------------------------------------
# Learner: exact posterior over the parent sets of C with at most two parents
# --------------------------------------------------------------------------------------

def family_posterior(rng, y, cols, names, forbid=()):
    fams = [()] + [(k,) for k in names] + [p for p in itertools.combinations(names, 2)
                                             if frozenset(p) not in forbid]
    s = np.array([log_ml(y, 2, [cols[k] for k in f], [CARDS[k] for k in f]) for f in fams])
    p = np.exp(s - s.max())
    p /= p.sum()
    incl = {k: float(sum(pi for f, pi in zip(fams, p) if k in f)) for k in NAMES}
    best = fams[int(rng.choice(np.flatnonzero(s >= s.max() - 1e-8)))]   # ties are broken at random
    return best, incl


def excess_loss(w, best, y, cols, test_ent, test_cols) -> float:
    cards = [CARDS[k] for k in best]
    tab = fitted_table(y, 2, [cols[k] for k in best], cards)
    cfg, _ = config_index([test_cols[k] for k in best], cards, len(test_ent["C"]))
    p_true = w["pc"][test_ent["A"], test_ent["S"]]
    c = test_ent["C"]
    return float((np.log(np.where(c == 1, p_true, 1 - p_true)) - np.log(tab[cfg, c])).mean())


# --------------------------------------------------------------------------------------
# Mining: approximate functional dependencies (the share of entities to remove for "u determines v")
# --------------------------------------------------------------------------------------

def dependency_tables(cols: dict, n: int) -> dict:
    out = {}
    for u, v in itertools.permutations(NAMES, 2):
        tab = np.bincount(cols[u] * CARDS[v] + cols[v], minlength=CARDS[u] * CARDS[v]).reshape(CARDS[u], CARDS[v])
        minority = 1.0 - tab.sum(axis=0).max() / n
        ok = tab.sum(axis=1).min() >= MIN_SUPPORT and minority >= MIN_MINORITY
        out[(u, v)] = (float(n - tab.max(axis=1).sum()) / n, bool(ok), tab.argmax(axis=1))
    return out


def mined(dep: dict, tau: float) -> set:
    return {uv for uv, (exc, ok, _) in dep.items() if ok and exc <= tau}


# --------------------------------------------------------------------------------------
# One replicate
# --------------------------------------------------------------------------------------

def replicate(seed: int, n: int, eta: float, miss: float) -> dict:
    rng = np.random.default_rng(seed)
    w = draw_world(rng)
    train, test = sample_entities(rng, w, n), sample_entities(rng, w, N_TEST)
    rec, rec_t = record(rng, w, train, eta, miss), record(rng, w, test, eta, miss)
    y = train["C"]
    truth = {"D" if w["kind"] == "class" else "A", w["second"]}
    out = dict(kind=w["kind"], second=w["second"])

    def judge(arm, best, incl, cols, cols_t):
        chosen = set(best)
        out[arm] = dict(
            exact=chosen == truth,
            modeq={("A" if k == "E" else k) for k in chosen} == truth,
            uses_class="D" in chosen and not ({"A", "E"} & chosen),
            keeps_second=w["second"] in chosen,
            incl={k: incl[k] for k in ("A", "D", "E")},
            loss=excess_loss(w, best, y, cols, test, cols_t))

    # UNAWARE
    best, incl = family_posterior(rng, y, rec, NAMES)
    judge("UNAWARE", best, incl, rec, rec_t)

    # GIVEN: reason first, then count
    names = [k for k in NAMES if k != "E"]
    cols = dict(rec, D=w["in_s"][rec["A"]])
    cols_t = dict(rec_t, D=w["in_s"][rec_t["A"]])
    best, incl = family_posterior(rng, y, cols, names, forbid={frozenset(("A", "D"))})
    judge("GIVEN", best, incl, cols, cols_t)

    # MINED: the same, with axioms found in the training data
    dep = dependency_tables(rec, n)
    found = {tau: mined(dep, tau) for tau in TAUS}
    use = found[TAU_USED]
    names, cols, cols_t, forbid = list(NAMES), dict(rec), dict(rec_t), set()
    if ("A", "E") in use and ("E", "A") in use:
        names.remove("E")
    if ("A", "D") in use:
        f_hat = dep[("A", "D")][2]
        cols["D"], cols_t["D"] = f_hat[rec["A"]], f_hat[rec_t["A"]]
        forbid.add(frozenset(("A", "D")))
    merged_rule = ("B", "W") in use and ("W", "B") in use
    if merged_rule:
        names.remove("W")
    best, incl = family_posterior(rng, y, cols, names, forbid=forbid)
    judge("MINED", best, incl, cols, cols_t)

    planted = {("A", "E"), ("E", "A"), ("A", "D"), ("E", "D")}     # the last one is entailed by the others
    rule = {("B", "W"), ("W", "B")}
    out["mining"] = {str(tau): dict(
        equivalence=("A", "E") in f and ("E", "A") in f,
        definition=("A", "D") in f,
        rule_as_axiom=bool(rule & f),
        other=len(f - planted - rule)) for tau, f in found.items()}
    out["merged_rule"] = merged_rule
    return out


# --------------------------------------------------------------------------------------
# Tables
# --------------------------------------------------------------------------------------

def pm(x: np.ndarray, digits: int = 2) -> str:
    x = np.asarray(x, dtype=float)
    half = 1.96 * x.std(ddof=1) / np.sqrt(len(x)) if len(x) > 1 else 0.0
    return f"{x.mean():.{digits}f} ± {half:.{digits}f}"


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--quick", action="store_true")
    args = ap.parse_args()
    reps = 40 if args.quick else 800
    OUT.mkdir(exist_ok=True)

    raw = {}
    for si, (label, eta, miss) in enumerate(SETTINGS):
        for ni, n in enumerate(SIZES):
            raw[f"{label}|{n}"] = [replicate(11000 + 10000 * si + 1000 * ni + r, n, eta, miss) for r in range(reps)]
        print("done:", label, flush=True)

    lines = ["# Experiment 7 — results", "",
             f"{reps} replicates per setting and size, half in each world. Entries are means with 95% half-widths.", ""]
    arms = ["UNAWARE", "GIVEN", "MINED"]

    def table(name, key, kind, settings=SETTINGS, digits=2, keep=lambda r: True):
        rows = [f"**{name}**", "", "| data | arm | " + " | ".join(f"{n} entities" for n in SIZES) + " |",
                "|---|---|" + "---|" * len(SIZES)]
        for label, _, _ in settings:
            for arm in arms:
                cells = [pm([r[arm][key] for r in raw[f"{label}|{n}"] if (kind is None or r["kind"] == kind) and keep(r)], digits)
                         for n in SIZES]
                rows.append(f"| {label} | `{arm}` | " + " | ".join(cells) + " |")
        return rows + [""]

    lines += ['## World "value": the child depends on the property A itself', ""]
    lines += table("right parents, E counted as A", "modeq", "value")
    lines += table("right parents, named exactly", "exact", "value", SETTINGS[:2])
    lines += table("excess log-loss (nats)", "loss", "value", digits=3)
    lines += ['## World "class": the child depends on the class D', ""]
    lines += table("chose the class, not the raw property", "uses_class", "class")
    lines += table("right parents", "modeq", "class")
    lines += table("excess log-loss (nats)", "loss", "class", digits=3)
    lines += ["## When the true second parent is W, the 97% near-copy of B", ""]
    lines += table("the chosen family contains W", "keeps_second", None, SETTINGS[:2], keep=lambda r: r["second"] == "W")
    lines += table("for comparison, when the true second parent is B: the chosen family contains B", "keeps_second", None,
                   SETTINGS[:2], keep=lambda r: r["second"] == "B")
    lines += table("excess log-loss (nats)", "loss", None, SETTINGS[:2], digits=4, keep=lambda r: r["second"] == "W")

    lines += ['## How the posterior splits between equivalent candidates (world "value", `UNAWARE`)', "",
              "Mean probability that the candidate is a parent.", "",
              "| data | candidate | " + " | ".join(f"{n} entities" for n in SIZES) + " |", "|---|---|" + "---|" * len(SIZES)]
    for label, _, _ in SETTINGS[:2]:
        for k in ("A", "E"):
            cells = [pm([r["UNAWARE"]["incl"][k] for r in raw[f"{label}|{n}"] if r["kind"] == "value"]) for n in SIZES]
            lines.append(f"| {label} | {k} | " + " | ".join(cells) + " |")

    def share(label, tau, key):
        return " / ".join(f"{np.mean([r['mining'][str(tau)][key] for r in raw[f'{label}|{n}']]):.2f}" for n in SIZES)

    lines += ["", "## Mining: what a threshold on exceptions declares", "",
              "Share of replicates, at " + ", ".join(str(n) for n in SIZES) + " entities. The rule is the 97% rule between B and W.", "",
              "| data | exceptions allowed | A ≡ E (planted) | A determines D (planted) | the rule, declared an axiom (false) |",
              "|---|---|---|---|---|"]
    for label, _, _ in SETTINGS[:3]:
        for tau in TAUS:
            lines.append(f"| {label} | {tau:.0%} | {share(label, tau, 'equivalence')} | {share(label, tau, 'definition')} | {share(label, tau, 'rule_as_axiom')} |")
    worst = max(np.mean([r["mining"][str(tau)]["other"] for r in raw[k]]) for k in raw for tau in TAUS)
    lines += ["", f"Other dependencies declared (all false): at most {worst:.3f} per replicate in any cell.", "",
              "Share of replicates in which `MINED` removed W as \"equivalent to B\": " +
              "; ".join(f"{label}, {n}: {np.mean([r['merged_rule'] for r in raw[f'{label}|{n}']]):.2f}"
                        for label, _, _ in SETTINGS[:2] for n in SIZES) + ".", ""]
    (OUT / "summary.md").write_text("\n".join(lines))
    (OUT / "raw.json").write_text(json.dumps(raw))
    print("\n".join(lines))


if __name__ == "__main__":
    main()
