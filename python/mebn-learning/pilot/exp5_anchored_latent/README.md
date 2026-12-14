# Experiment 5 — a hidden attribute proposed from outside: can it be learned, named and trusted?

## Question

Every one of the five example MTheories of the examples note (#1517) turns on a variable nobody
observes (research ability, illicit intent, cartel membership, hidden control, the disease). A
language model or an expert can propose such a variable and say in which direction it pushes its
observed consequences. Three things then need an answer:

1. When do the data determine its parameters at all (identifiability)?
2. Does the stated direction fix which learned state means what, and are stated magnitudes worth
   using?
3. Can the data reject a proposed hidden variable that is not there?

## Setup

One MFrag with a hidden resident node. Every entity `p` has a hidden binary attribute `L(p)`,
`K` observed binary children `O(o)` reached through a to-many relation (all with the same local
distribution, so exchangeable), and optionally one more observed child `D(p)` of its own:

```text
L(p) ~ Bernoulli(0.2)      O(o) | L(p) ~ Bernoulli(0.15 or 0.60)      D(p) | L(p) ~ Bernoulli(0.10 or 0.50)
```

- **Part A.** 100,000 entities, expectation-maximisation from six random starts, 8 repetitions.
  A parameter is identified when every start that reaches the best likelihood returns the same
  value.
- **Part B.** `K` varies from 1 to 6 per entity, `D` observed, 200 repetitions per size. Four
  arms: EM from a random start; EM started from the stated order only ("`L` is the rare state and
  makes `O` and `D` more likely"); MAP-EM with stated magnitudes as Beta priors worth 8
  observations each, once roughly right (truth blurred with a standard deviation of 0.5 on the
  logit scale) and once badly wrong (0.45, 0.45/0.95, 0.40/0.95).
- **Part C.** BIC of the hidden-variable model (5 parameters) against the model without it (2),
  on data with and without a real hidden attribute, 200 repetitions per size.

## Result

**Part A: three exchangeable children identify a binary hidden attribute; two do not.**

| `D` observed | `K` | error of the best solution | range of `P(O=1 \| L=1)` across equally good solutions |
|---|---|---|---|
| no | 1 | 0.595 | 0.363 |
| no | 2 | 0.494 | 0.330 |
| no | 3 | 0.017 | 0.000 |
| no | 5 | 0.007 | 0.000 |
| yes | 1 | 0.442 | 0.266 |
| yes | 2 | 0.018 | 0.000 |
| yes | 3 | 0.009 | 0.000 |

This is the classical count for latent class models: a binary hidden class needs three
conditionally independent indicators. `K` exchangeable children count as `K` indicators, and a
separate direct child counts as one more, so `K = 2` with `D` is enough and `K = 2` alone is not.
In relational terms: **the to-many relation supplies the replication that makes the hidden
attribute learnable**. Entities with fewer related instances than that cannot identify it on
their own; they only sharpen the estimates once the others have.

**Part B: the stated order fixes the meaning; stated magnitudes help only when data are scarce.**

| entities | arm | AUROC of `P(L=1 \| data)` | parameter error | states swapped |
|---|---|---|---|---|
| 30 | EM, random start | 0.511 | 1.523 | 47% |
| 30 | EM, order anchor | 0.898 | 0.714 | 1% |
| 30 | MAP-EM, magnitudes roughly right | 0.923 | 0.309 | 0% |
| 30 | MAP-EM, magnitudes wrong | 0.919 | 0.840 | 0% |
| 300 | EM, order anchor | 0.926 | 0.232 | 0% |
| 300 | MAP-EM, magnitudes roughly right | 0.923 | 0.182 | 0% |
| 300 | MAP-EM, magnitudes wrong | 0.922 | 0.306 | 0% |
| 3,000 | EM, order anchor | 0.924 | 0.069 | 0% |
| 3,000 | MAP-EM, magnitudes roughly right | 0.926 | 0.064 | 0% |
| 3,000 | MAP-EM, magnitudes wrong | 0.925 | 0.070 | 0% |

Without an anchor, EM returns the two states swapped about half the time at every size (42% to
55%), so the learned node cannot be given a name. The order alone removes that. Stated magnitudes
more than halve the parameter error at 30 entities when roughly right and make it 18% worse when
wrong; by 3,000 entities the three anchored arms agree (0.064 to 0.070), so wrong magnitudes are
forgotten.

**Part C: the data can refuse a hidden attribute that is not there.**

| data has a hidden attribute | 30 | 100 | 300 | 1,000 | 3,000 entities |
|---|---|---|---|---|---|
| yes: BIC chose the hidden-variable model | 28% | 84% | 100% | 100% | 100% |
| no: BIC chose it anyway | 1% | 0% | 0% | 0% | 0% |

## Verdict

**A proposed hidden attribute is learnable and nameable under a condition that can be read off
the schema** (at least three conditionally independent observed consequences per entity, counting
related instances), **a qualitative anchor is enough to name it, and the data can veto it.** That
supports candidate method B of `approach.md` as the next step after method A. What this experiment
does not show is the hard part: several interacting hidden attributes, hidden attributes with
observed parents, and inference in the ground network when the hidden nodes couple many entities.

## Limits

- One binary hidden attribute, no parents, complete data on its children, exact E-step. The real
  case needs approximate inference inside EM.
- The order anchor here is only the starting point of EM. With more states or several hidden
  attributes it has to be a constraint or a prior on the parameters.
- BIC is not the right asymptotic criterion for models with hidden variables (they are singular);
  it over-penalises, which is why it is safe here and slow to accept at 30 entities.
- The "roughly right" magnitudes are simulated, not elicited from a language model.

## Run

```bash
uv run python exp5_anchored_latent/run.py
```

About four minutes on one core; `--quick` for a smoke test.
