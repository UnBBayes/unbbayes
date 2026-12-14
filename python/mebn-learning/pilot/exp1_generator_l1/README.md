# Experiment 1 — a generator with ground truth; learning parents (L1) and context nodes (L2)

## Question

Given data sampled from a known first-order model, does a score that respects the relational
structure recover the planted parents better than "join the tables, then learn an ordinary
Bayesian network" (the bar the go/no-go note #1217 set for L1)? Does the same score find a
gating context node (L2)?

## Setup

- **Generator** (`mebnlearn/core.py`): a random schema with three entity types, three functional
  relations and 2–3 attributes per type (2 or 3 states each); a random theory in which every
  attribute has 0–2 parents chosen among type-valid slots (relational paths of length ≤ 2 to an
  earlier attribute), each with an aggregator (`VALUE` for a to-one path; `ANY(v)` or `MODE` for a
  to-many path) and a random local distribution whose rows differ by at least 0.15 in total
  variation; a random skeleton with `s`, `3s` and `9s` entities per type; ancestral sampling.
- **Task (Part A, L1).** For each child template the learner sees the true slots plus four
  distractor slots and chooses at most two parents. The template order is given.
- **Learners.**
  - `REL`: exact maximum a posteriori parent set under the relational Bayesian-Dirichlet score
    (`problem-formulation.md`, Theorem 1): one row per child entity, parents summarised by
    aggregators, parameters tied across groundings, BDeu with equivalent sample size 1.
  - `FLAT`: BDeu on the join-flattened table (one row per combination of parent instances). This
    is the literal "join-flatten" baseline.
  - `ONE`: BDeu on one row per child entity, where each to-many slot is replaced by the value of
    one related instance drawn at random. A fairer flat baseline: no repeated rows.
- **Task (Part B, L2).** 60% of the families with parents get a gating context `IsA(e, Sub)` or its
  negation; when the context fails the child follows a default distribution. `REL+L2` also
  searches the gate; `ALLCTX` uses the subclass indicator as an ordinary extra parent.
- 60 random theories per size, six sizes. Metric: precision, recall and F1 of the recovered slots,
  micro-averaged; held-out log-likelihood on a fresh skeleton for Part B.

## Result

Slot F1 (full table in `results/summary.md`):

| entities per type | REL | FLAT | ONE | false parents per 100 families: REL / FLAT / ONE |
|---|---|---|---|---|
| 10 / 30 / 90 | 0.419 | 0.383 | 0.334 | 5.0 / 97.5 / 7.3 |
| 50 / 150 / 450 | 0.756 | 0.504 | 0.553 | 2.5 / 97.0 / 2.8 |
| 200 / 600 / 1800 | 0.894 | 0.552 | 0.723 | 1.0 / 92.9 / 1.8 |
| 500 / 1500 / 4500 | 0.938 | 0.604 | 0.776 | 0.8 / 85.9 / 4.3 |

- `FLAT` adds a false parent to almost every family. Joining repeats each child row once per
  combination of related instances, so the score counts the same observation many times and every
  chance association looks significant. More data does not cure it.
- `ONE` controls false parents but throws signal away: on families whose true parents include a
  to-many slot its F1 is 0.690 at the largest size against 0.918 for `REL`. On families whose true
  parents are all to-one, where there is nothing to aggregate, the two agree (1.000 and 1.000 at
  the largest size).
- `REL` picks the right aggregator for 91.5% of the recovered true slots at the smallest size and
  99.5% at the largest.
- **L2.** With the gate in the search, the exact gate is recovered in 29.7% of gated families at
  10/30/90 entities and 94.0% at 500/1500/4500; a gate is wrongly added to at most 2.5% of the
  ungated families (0% from 100/300/900 up). Searching the gate also improves the parents (slot
  F1 0.923 against 0.866 at the largest size) and the held-out log-likelihood on gated families
  (−0.569 against −0.685 without a gate; the true model scores −0.564). Using the subclass as an
  ordinary parent (`ALLCTX`) predicts slightly better at the two smallest sizes, ties at the third
  and is slightly worse from 100/300/900 up.

## Verdict

**The L1 bar of #1217 is met, and it was too low a bar.** Join-flatten fails for a structural
reason (repeated rows), so beating it says little. The honest baseline is `ONE`, and the relational
score beats it by 12 to 30 F1 points on the families with a to-many parent (9 to 20 over all
families). L2 (a gating context
node) is recoverable with the same score and no new machinery, with almost no false gates.

## Limits

- The data come from the model class the learner searches (aggregators and tables), so this shows
  consistency, not robustness to misspecification (see Experiment 4).
- The template order is given and parent sets have at most two slots. An order-free search is not
  implemented.
- BDeu with equivalent sample size 1 only; sensitivity to it was not tested.

## Run

```bash
uv run python exp1_generator_l1/run.py
```

About two minutes on 18 cores; `--quick` for a smoke test. Outputs go to `results/`.
