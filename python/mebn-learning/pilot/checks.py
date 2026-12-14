"""Sanity checks of the core against brute force. Run: uv run python checks.py"""
import math
import numpy as np
from scipy import integrate
from mebnlearn.core import *

rng = np.random.default_rng(0)

# 1. log_ml equals the log of the integral of the likelihood against the Dirichlet prior
#    (binary child, no parents, BDeu alpha=1 -> Beta(0.5, 0.5)).
y = np.array([0, 1, 1, 1, 0, 1, 1])
n1, n0 = int(y.sum()), int((1 - y).sum())
f = lambda t: t**n1 * (1 - t)**n0 * t**(-0.5) * (1 - t)**(-0.5) / math.pi  # Beta(.5,.5) density
num = integrate.quad(f, 0, 1)[0]
assert abs(log_ml(y, 2, [], []) - math.log(num)) < 1e-6, (log_ml(y, 2, [], []), math.log(num))

# 2. with one binary parent the score is the sum of the two rows' scores with alpha/(q r) each
x = np.array([0, 0, 0, 1, 1, 1, 1])
def row(yy, a):
    k1, k0 = int(yy.sum()), int((1 - yy).sum())
    return (math.lgamma(2 * a) - math.lgamma(2 * a + k1 + k0) + math.lgamma(a + k1) + math.lgamma(a + k0) - 2 * math.lgamma(a))
assert abs(log_ml(y, 2, [x], [2]) - (row(y[x == 0], 0.25) + row(y[x == 1], 0.25))) < 1e-9

# 3. the sampler reproduces the LPD tables: empirical conditional frequencies match
schema = random_schema(rng, n_types=3, extra_fks=1)
theory = random_theory(rng, schema, p_gate=0.5)
skel = random_skeleton(rng, schema, {"T0": 300, "T1": 3000, "T2": 30000})
vals = sample(rng, theory, skel)
g = Grounder(schema, skel)
worst = 0.0
for name, fam in theory.families.items():
    a = schema.attr(name)
    cols, cards = zip(*[g.column(a.etype, f, vals) for f in fam.features]) if fam.features else ((), ())
    mask = None if fam.gate is None else g.gate_mask(fam.gate, a.etype)
    cfg, q = config_index(list(cols), list(cards), skel.n[a.etype])
    for j in range(q):
        sel = (cfg == j) & (mask if mask is not None else True)
        if sel.sum() >= 400:
            emp = np.bincount(vals[name][sel], minlength=a.r) / sel.sum()
            worst = max(worst, float(np.abs(emp - fam.table[j]).max() * math.sqrt(sel.sum())))
    if mask is not None and (~mask).sum() >= 400:
        emp = np.bincount(vals[name][~mask], minlength=a.r) / (~mask).sum()
        worst = max(worst, float(np.abs(emp - fam.default).max() * math.sqrt((~mask).sum())))
assert worst < 2.5, worst   # |emp - p| * sqrt(n) stays within a few standard deviations (sd <= 0.5)

# 4. paths: forward-then-backward reaches siblings and never the entity itself
for f in schema.fks:
    m = g.path_matrix(f.src, (Step(f.name, True), Step(f.name, False)))
    assert m.diagonal().sum() == 0
    i = 0
    sib = set(np.flatnonzero(skel.fk[f.name] == skel.fk[f.name][i])) - {i}
    assert set(m[i].indices) == sib

# 5. the prior over sets is normalised and the posterior inclusion probabilities are in [0, 1]
child = theory.order[-1]
slots = candidate_slots(schema, child, 2, allowed=set(theory.order[:-1]))
fs = score_family(schema, g, vals, child, slots, max_parents=2)
lp = log_prior(fs, np.full(len(slots), -2.0))
assert abs(np.exp(lp).sum() - 1) < 1e-9
w, pip, ev = posterior(fs, np.full(len(slots), -2.0))
assert abs(w.sum() - 1) < 1e-9 and (pip >= -1e-12).all() and (pip <= 1 + 1e-12).all()
print("all checks passed; worst standardised deviation of the sampler:", round(worst, 2))
