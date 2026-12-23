# The noisy-or candidate (H6, part C)

A table over an aggregator (`VALUE`, `ANY`, `MODE`) is a conditional specification that applies to any skeleton, but
the distribution of the *summary* moves with the number of related instances. A mechanism that is a function of the
*count* ("each related instance in state v independently turns the child on") is outside that vocabulary, and a table
fitted at one fan-in loses at another (pilot Experiment 6).

`mebn-learning learn` therefore scores one more candidate for every family that has a many-valued slot:

    P(child = on | c) = 1 - (1 - leak) * (1 - q) ** c

`c` is the number of related instances, through one many-valued slot, in parent state `v`; the other states of the
child share `1 - P(on)` by fixed weights (their share among the rows where the child is not on, plus half a count).
Parameters: leak, q, and `r - 2` weights. `noisy_or.best_candidate` tries every many-valued slot, every parent state
`v` and every child state `on`, and keeps the best by BIC (log-likelihood minus half the parameters times log n; a table
pays for every row).

**The rule.** The noisy-or is *chosen* only if its BIC is higher than that of every table the learner could use
instead: no parents; a table over one aggregator of the same slot; and the learner's own most probable table (with its
gate). The decision is BIC with the plan's registered margin: the noisy-or must win by at least 5 nats (a Bayes factor of about
150; `noisy_or.REGISTERED_MARGIN`). Margin 0 is plain BIC. In `theory.json` the family has a `noisy_or` entry (slot, states,
parameters, `bic`, `table_bic`, `bic_gain`, `chosen`) and `local_distribution` (`table` or `noisy-or`); `report.md` prints
the candidate under the family. The learned table stays in the file either way; this release does not yet write a
learned noisy-or to a probability table for export.

Limits: one slot per noisy-or (a count of one state through one path); a table's parameters are counted for all its
rows, observed or not (as in the pilot); the candidate does not change the arcs or their probabilities.

The candidate is **off by default** (`learn --noisy-or` turns it on, `--noisy-or-margin` sets the BIC margin, default 5). It stays off by default because the plan's A0 is the learner without
the candidate and part C is compared against it. `measure h6c` calls the candidate directly, so it does not depend on
that default; it registers margin 5 and reports 0, 2 and 10 beside it.

**Repeated fits are cached** (#2651, a speed-up that changes no number). The learner and the measures refit the same family
many times. `noisy_or.fit` keeps each result by its exact input: the number of states, the on-state, and the dtype, shape and
SHA-256 of the bytes of the child values and the counts. A repeat gets a deep copy of the first result. The cache is per process
(each worker of a parallel run has its own), keeps at most 4,096 fits, and depends on nothing else. The margin is applied after
the fit, so it is not part of the key. The golden records stay byte-identical, and the Python suite runs about a third faster
(111 s to 73-80 s on 4 workers on a Mac).

**The optimiser is SciPy's Nelder-Mead, written out for two parameters** (#2680, a speed-up that changes no number). The fit
calls it tens of thousands of times on a likelihood that takes microseconds, so SciPy's per-step work on 3-by-2 arrays was most
of the fit's time. `noisy_or._nelder_mead2` is the same algorithm with SciPy's defaults (SciPy 1.17 and 1.18): the same initial
simplex, coefficients, tolerances (1e-4) and limit (400 calls and 400 iterations), the same floating-point operations in the same
order, and ties kept in order as `np.argsort` keeps them. `tests/test_noisy_or.py` checks that it returns SciPy's bits, on random
likelihoods and on functions that reach the call limit, tie and shrink. The likelihood itself does the same operations with less
per-call overhead. The golden records stay byte-identical; the slowest golden-record test takes about half the time.

## Measuring it

```bash
uv run mebn-learning measure h6c --seed0 8200000 --theories 30 --root-entities 200 --test-root-entities 40 --out /tmp/h6c
```

`measure h6c` makes the two measurements of the plan's H6 part C and prints the bars next to the numbers; the seed is
required. It is a development measurement; the confirmation on frozen seeds is a separate run (#1719).

## Development results (not the confirmation)

Command: `uv run mebn-learning measure h6c --seed0 8200000 --theories 30 --root-entities 200 --test-root-entities 40`
(training at fan-in 3, test worlds at fan-in 12; baseline A0 = the learner without the candidate).

| Measurement | Result | Plan bar |
|---|---|---|
| G-out noisy-or, excess log-loss difference (A0 with candidate minus A0), 30 theories | mean -0.248 nats, 95% bootstrap interval [-0.304, -0.191]; noisy-or chosen in 28/30 | interval below -0.10: met |
| G-shift false selection (table families with a to-many parent given to the noisy-or), 247 families | 34 (13.8%), 95% Wilson interval [10.0%, 18.6%] | at most 5%: **not met** |

The table above is plain BIC (margin 0) and misses the false-selection bar. The same run at other margins is what the
research lead used to register 5 nats (development run; the confirmation is #1719):

| margin (BIC nats) | chosen on G-out | difference (mean) | false selection on G-shift |
|---|---|---|---|
| 0 | 28/30 | -0.248 | 34/247 (13.8%) |
| 2 | 26/30 | -0.245 | 16/247 (6.5%) |
| 5 | 25/30 | -0.244 | 5/247 (2.0%) |
| 10 | 18/30 | -0.198 | 0/247 (0.0%) |

The registered margin (5) was chosen by the research lead from this run, with no further tuning; margins 0, 2 and 10 are
secondary outputs of the confirmation run.
