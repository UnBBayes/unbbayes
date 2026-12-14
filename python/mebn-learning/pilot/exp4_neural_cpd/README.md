# Experiment 4 — a neural local distribution against a tabular one

## Question

A local distribution with a to-many parent must summarise a set of parent values. MEBN's LPD
scripts do it with influence counts (`any`, `all`, counts); a neural network can do it with a
permutation-invariant architecture and no hand-picked summary. When is the network worth it?

## Setup

One binary child `Y(e)`. Each child entity has between 1 and 10 related parent instances (1 plus a
Poisson with mean 2.5, capped at 10), each with two binary attributes (`X1` true with probability
0.3, `X2` with probability 0.4, independent). Four true local distributions:

| name | `P(Y = 1)` | is it inside the tabular class? |
|---|---|---|
| any | 0.8 if any instance has `X1`, else 0.1 | yes |
| noisy-or | `1 - 0.95 * 0.65^(number of instances with X1)` | no: depends on the count |
| conjunction | 0.85 if any instance has `X1` and `X2`, else 0.1 | no: needs a joint attribute |
| majority | 0.85 if more than half the instances have `X1`, else 0.15 | yes |

Three families of local distribution, fitted on `n` child groundings:

- `TAB`: a table over the aggregates `ANY` and `MODE` of `X1` and of `X2`; at most two aggregate
  parents, chosen by the Bayesian-Dirichlet score (the learner of Experiment 1).
- `TAB+`: the same with a richer vocabulary: a count of `X1` and of `X2` (0, 1, 2, 3 or more) and
  the derived attribute `X1 and X2`.
- `NEURAL`: DeepSets (a two-layer embedding of each instance, sum and mean pooling, the log of the
  number of instances, a two-layer head), Adam, early stopping on a 20% validation split.

Metric: excess held-out log-loss over the true distribution on 20,000 fresh groundings (nats per
grounding; 0 is perfect). 12 runs per cell.

## Result

Excess log-loss (full table in `results/summary.md`):

| true distribution | n | TAB | TAB+ | NEURAL |
|---|---|---|---|---|
| any | 100 | 0.011 | 0.011 | 0.133 |
| any | 10,000 | 0.0001 | 0.0001 | 0.0012 |
| noisy-or | 100 | 0.052 | 0.061 | 0.073 |
| noisy-or | 1,000 | 0.023 | 0.003 | 0.009 |
| noisy-or | 10,000 | 0.020 | 0.0007 | 0.0014 |
| conjunction | 100 | 0.225 | 0.014 | 0.152 |
| conjunction | 1,000 | 0.165 | 0.0007 | 0.010 |
| conjunction | 10,000 | 0.160 | 0.0000 | 0.0012 |
| majority | 100 | 0.019 | 0.019 | 0.103 |
| majority | 10,000 | 0.0001 | 0.0001 | 0.0030 |

- When the true distribution is inside the tabular class, the table wins at every size, by a
  factor of 5 to 35 in excess loss from `n = 100` up, and it is the network that is data-hungry:
  at `n = 100` it loses 0.10–0.13 nats per grounding against 0.01–0.02.
- When the true distribution is outside the basic vocabulary, the basic table plateaus at a
  constant loss (0.020 for noisy-or, 0.160 for conjunction) and the network overtakes it from
  `n = 100` (conjunction) or `n = 300` (noisy-or).
- A richer table vocabulary (`TAB+`) beats the network in all 24 cells (narrowly for the noisy-or
  at `n = 300`: 0.0208 against 0.0213). The network was never the best of the three.

## Verdict

**Neural local distributions are not worth a place in the model; they are worth a place in the
diagnostics.** A table over the right summary is more accurate, needs less data and stays
readable as an LPD script. What the network adds is evidence that the summary is wrong: a held-out
gap between the network and the best table (here 0.01–0.02 nats per grounding for the noisy-or
and 0.16 for the conjunction, from about 300 groundings) says that the aggregator vocabulary is
missing something, and the cure is a new aggregator or a derived attribute (which a language model
can propose), after which the table wins again. This narrows candidate method C of `approach.md`
to a misspecification alarm. A gap as small as 0.01 nats needs a few thousand held-out groundings
to be told from noise.

## Limits

- One architecture, small and untuned; binary attributes; at most ten instances. A tuned network
  or continuous attributes could change where the crossover lies, though not the argument about
  readability.
- The richer vocabulary was written knowing the four true distributions. In practice it has to be
  proposed, which is the open part.

## Run

```bash
uv run --extra neural python exp4_neural_cpd/run.py
```

About a minute on 18 cores after the first run downloads PyTorch; `--quick` for a smoke test.
