# Experiment 6 — does a learned theory still predict when the number of related instances changes?

## Question

A template applies to any number of entities; that is the point of a first-order model. But a
table over a summary such as `ANY` or `MODE` is fitted on one database, where each entity has a
certain number of related instances. `problem-formulation.md`, §6.8, says the choice of
aggregator is also a choice about extrapolation, which the likelihood on one skeleton cannot see.
How much does a learned theory lose when it is used on entities with fewer, or many more, related
instances than it was trained on? Can the loss be seen before it happens?

This is the pilot for hypothesis H6 of `../../evaluation-plan.md`.

## Setup

- **Training:** as in every other experiment, `s`, `3s` and `9s` entities per type, so each entity
  has on average 3 related instances per relation (fan-in 3). Two sizes: 50/150/450 and
  200/600/1,800.
- **Test:** fresh skeletons with 150 root entities and fan-in 1, 3, 6 and 12 per relation, with
  data sampled from the same planted mechanism.
- **Metric:** excess log-loss per child grounding, `log p_TRUE − log p_model`, in nats; mean over
  families with a 95% bootstrap interval over families.

**Part A — the mechanism is inside the model class.** 80 random theories per size.

| model | what it is |
|---|---|
| `REL` | structure chosen by the relational score, table fitted on the training skeleton |
| `ORACLE` | the planted structure, table fitted on the training skeleton |
| `ONE` | one row per entity, one random related instance per to-many slot |

**Part B — the mechanism is outside the model class.** One template with no dependants is
replaced by a noisy-or over the *count* of related instances in one state:
`P(effect) = 1 − (1 − 0.05)(1 − q)^count`, with `q` drawn between 0.15 and 0.40. The learner's
vocabulary has `ANY` and `MODE` only. 223 usable theories per size.

| model | what it is |
|---|---|
| `REL` | the best structure inside the vocabulary |
| `COUNT4` | a table over the count binned as 0, 1, 2, 3 or more |
| `NOISYOR` | a two-parameter noisy-or fitted by maximum likelihood |

## Result

**Part A, families with a to-many parent** (300 families per size):

| training entities | model | fan-in 1 | fan-in 3 (training) | fan-in 6 | fan-in 12 |
|---|---|---|---|---|---|
| 50/150/450 | `REL` | 0.159 | 0.052 | 0.038 | 0.037 |
| | `ORACLE` | 0.088 | 0.030 | 0.020 | 0.021 |
| | `ONE` | 0.244 | 0.112 | 0.093 | 0.096 |
| 200/600/1,800 | `REL` | 0.075 | 0.013 | 0.009 | 0.010 |
| | `ORACLE` | 0.047 | 0.008 | 0.005 | 0.006 |
| | `ONE` | 0.184 | 0.087 | 0.073 | 0.082 |

Families with to-one parents only are unaffected (0.003 to 0.004 at every fan-in at the larger
size).

1. **More related instances than in training cost nothing.** At fan-in 6 and 12 the excess loss
   of `REL` is at or below its value at the training fan-in.
2. **Fewer related instances cost a factor of three to six.** At fan-in 1 the excess is 0.159 and
   0.075 against 0.052 and 0.013. Even with the planted structure it is 0.088 and 0.047. The
   reason is estimation, not bias: rows that are rare in training ("no related instance", "none in
   state v") become common in the test. At fan-in 3 about 5% of entities have no related instance;
   at fan-in 1 about 37% do. With `MODE` and the right structure the excess at fan-in 1 is 0.046
   against 0.002 at fan-in 12 (larger size).
3. **The relational learner keeps its lead at every fan-in.** `ONE` minus `REL` is between +0.055
   and +0.109 nats, and every interval excludes zero.

**Part B, a count-sensitive mechanism** (larger size; the smaller one is in
`results/summary.md`):

| model | fan-in 1 | fan-in 3 (training) | fan-in 6 | fan-in 12 |
|---|---|---|---|---|
| `REL` (an `ANY` or `MODE` table) | 0.117 | 0.048 | 0.133 | 0.308 |
| `COUNT4` table | 0.041 | 0.021 | 0.066 | 0.156 |
| `NOISYOR`, fitted | 0.023 | 0.006 | 0.005 | 0.004 |

4. **Outside the model class the loss grows with the fan-in and does not shrink with data.** The
   best table inside the vocabulary loses 0.048 nats at the training fan-in and 0.308 at four
   times that (0.374 with the smaller training set). This is bias: `ANY` saturates, the planted
   mechanism does not.
5. **A finer table does not extrapolate either.** Binning the count halves the loss and still
   reaches 0.156 at fan-in 12, because the top bin saturates in the same way. A parametric
   combination rule stays flat (0.004).
6. **The problem is hard to see from one skeleton.**

   | check on the training data | fires under the count-sensitive mechanism | fires inside the model class |
   |---|---|---|
   | the count-binned table has the higher marginal likelihood | 23% and 45% of runs (smaller, larger size) | not measured |
   | the number of related instances is still informative next to the chosen summaries (log Bayes factor above 0) | 14% and 22% | 0% to 3% |
   | a noisy-or offered as a candidate has the higher BIC than the best table on the same slot | 84% and 95% | not measured |

   Two alarms built from tables miss most cases. Offering the parametric rule as a candidate is
   what works: with the same number of parameters as the `ANY` table it fits better whenever the
   count matters.

## Verdict

- **In the model class, a learned theory can be used on larger neighbourhoods than it was trained
  on, and should carry a warning on smaller ones.** The warning is cheap: each row of a table
  knows how many training groundings it was fitted on, and a query whose network uses thinly
  supported rows can say so.
- **Count-sensitive mechanisms need a parametric combination rule in the model class.** MEBN can
  express a noisy-or as an `any` rule over one hidden resident node per related instance, and
  UnBBayes has a noisy-max extension for situation-specific networks
  (`unbbayes.prs.mebn.ssbn.noisymax`, not tried here). The built-in script grammar has no power
  operator, so the closed formula cannot be written directly (header of `Compiler.java`, read on
  2026-12-13). The score of a noisy-or has no closed form, so it is a candidate scored by BIC
  beside the tables, not a replacement for them. This is a change to the vocabulary of
  `problem-formulation.md`, §2.3, to be decided before the confirmatory runs.
- **Evaluation at the training fan-in alone would have hidden all of this.** H6 stays in the
  plan with the numbers above as its pilot.

## Limits

- One mechanism outside the class (a noisy-or with one strength), binary effect state, one slot.
- The false-selection rate of the noisy-or candidate on theories inside the class was not
  measured. A noisy-or cannot imitate an `ANY` table whose second row is not near 1, so it should
  be low; that is an argument, not a result.
- The fitted noisy-or is a maximum-likelihood fit with both parameters kept inside
  [0.001, 0.999]; its mean excess has a heavy tail at fan-in 1 when few training groundings have a
  zero count (`results/summary.md` gives medians).
- Fan-in changes for every relation at once. A database where only one relation is denser is not
  covered.
- Generated data, the same generator as the other experiments.

## Run

```bash
uv run python exp6_fanin_shift/run.py
```

About ten seconds on 18 cores. `--quick` runs a smoke test.
