# Experiment 2 — what an elicited structure prior is worth, what a wrong one costs, and whether the trust can be learned

## Question

A language model (or an expert) states, for each candidate parent, how likely it is to be a direct
influence. Used as a prior over structures:

1. How much data does it take to override a wrong statement? Is a wrong "yes" as costly as a
   wrong "no"? (`approach.md`, Proposition 2.)
2. If the reliability of the statements is unknown, can it be estimated from the same data, so
   that a good elicitation helps and a bad one does no harm?

## Setup

**Part A (theory check).** One binary child `Y`, one binary candidate parent `X`, BDeu with
equivalent sample size 1. Two cases, 20,000 simulated datasets per sample size:

- `X` is superfluous but the prior asserts it with log-odds `kappa`. Adding it costs `d` free
  parameters (`d = 1`, or `d = 2` when the child already has another binary parent).
- `X` is a true parent but the prior denies it with log-odds `-kappa`.

`N*` is the sample size at which the data override the prior half the time.

**Part B (learner).** Random theories from the generator of Experiment 1; all type-valid slots of
length ≤ 2 are candidates (no hand-picked distractors). A simulated elicitation asserts each slot
with a probability that depends on what the slot really is:

| regime | true parent | indirect ancestor | anything else |
|---|---|---|---|
| good | 0.85 | 0.05 | 0.05 |
| mediocre | 0.60 | 0.20 | 0.20 |
| indirect | 0.85 | 0.70 | 0.05 |
| uninformative | 0.30 | 0.30 | 0.30 |
| adversarial | 0.10 | 0.50 | 0.50 |

An asserted slot gets a stated probability drawn from U(0.7, 0.95), a denied one from
U(0.05, 0.3). Six ways of using the statements:

| arm | prior log-odds of slot `f` with stated logit `l_f` |
|---|---|
| `UNIF` | `b` (sparsity only; `b = -log M` for `M` candidates) |
| `FACE` | `b + l_f` (statements at face value) |
| `FIX3` | `b + 3 l_f` (over-trust) |
| `HARD` | constraints: the two most asserted slots are the parents |
| `EB-sym` | `b + lam * l_f`, `lam` learned by type-II maximum a posteriori |
| `EB-asym` | `b + lam_pos * max(l_f, 0) + lam_neg * min(l_f, 0)`, both learned |

The trust is learned by maximising the summed log evidence of all child templates over a grid
(0 to 3 in steps of 0.25) with a weak exponential hyperprior (rate 0.5). The decision is the
median-probability model (posterior inclusion probability above 0.5). 60 theories per size.

## Result

**Part A.** The closed form of Proposition 2 matches the simulation once the sample is out of the
small-`N` regime (full table in `results/summary.md`):

| wrong statement | prediction | simulation |
|---|---|---|
| asserts a superfluous parent, `d = 1` | `log N* = 2 kappa - 0.49` | slope 1.99; `N*` = 255 / 1,882 / 13,950 at `kappa` = 3 / 4 / 5 against 248 / 1,834 / 13,555 predicted |
| asserts a superfluous parent, `d = 2` | `log N* = kappa - 0.91` | slope 0.99; `N*` = 1,239 / 9,064 / 65,519 at `kappa` = 8 / 10 / 12 against 1,204 / 8,893 / 65,714 predicted |
| denies a true parent, information `I` = 0.0462 nats | `N*` linear in `kappa`, slope `1 / (I - d / 2N*)` ≈ 24 | slope 24.1 (`N*` from 51 to 196 for `kappa` from 0 to 6) |
| denies a true parent, `I` = 0.0121 nats | slope ≈ 90 | slope 90.8 (`N*` from 271 to 816) |

So a wrong "yes" costs exponentially many observations in the strength of the statement, and a
wrong "no" costs linearly many. A confident wrong assertion (`kappa = 5`, about 150 to 1) needs
roughly 14,000 observations to undo; the same confidence in a wrong denial of a moderate effect
needs about 175.

**Supplement (`alpha_sensitivity.py`, `results/alpha_sensitivity.md`).** Two further checks of the
closed form. (1) The constant depends on the BDeu equivalent sample size `alpha` and sits in the
exponent: for the same statement strength `kappa = 5`, `N*` is 171 at `alpha = 0.1`, 13,966 at
`alpha = 1` and 359,333 at `alpha = 10` (predicted 162, 13,555 and 356,136; all twelve cells within
6%). (2) The whole curve: the probability that a superfluous parent asserted with `kappa = 3` is
still in the model is 0.495 at `N` = 256, 0.073 at 4,096 and 0.0065 at 262,144, against 0.486,
0.071 and 0.0065 from the chi-square tail. It falls only a little faster than `N^(-1/2)`.

**Part B.** Slot F1 at the smallest and largest size (10/30/90 and 500/1500/4500 entities):

| regime | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym |
|---|---|---|---|---|---|---|
| good | 0.397 → 0.936 | 0.595 → 0.951 | 0.783 → 0.949 | 0.786 → 0.777 | 0.585 → 0.953 | 0.560 → 0.961 |
| mediocre | 0.397 → 0.936 | 0.505 → 0.946 | 0.498 → 0.884 | 0.417 → 0.419 | 0.466 → 0.943 | 0.458 → 0.945 |
| indirect | 0.397 → 0.936 | 0.574 → 0.948 | 0.686 → 0.926 | 0.611 → 0.596 | 0.498 → 0.951 | 0.477 → 0.953 |
| uninformative | 0.397 → 0.936 | 0.403 → 0.936 | 0.325 → 0.830 | 0.204 → 0.192 | 0.407 → 0.935 | 0.396 → 0.935 |
| adversarial | 0.397 → 0.936 | 0.325 → 0.925 | 0.154 → 0.779 | 0.047 → 0.057 | 0.399 → 0.936 | 0.397 → 0.936 |

- **Constraints are a gamble.** `HARD` is the best arm only with a good elicitation and very
  little data, never improves with data, and collapses when the elicitation is poor (0.05 to
  0.42).
- **Over-trust is slow to recover.** With an elicitation that also asserts indirect influences,
  `FIX3` still includes 7.1 wrong ancestors per 100 families at the largest size (27.1 at the
  smallest), `HARD` 43.0, the learned trust 0.5 and `UNIF` 0.0. This is Part A at work.
- **Learned trust tracks the quality of the elicitation.** It rises to 1.85 (assertions) in the
  good regime and falls to 0.00 in the adversarial one, where the learner stays within 0.003 F1 of
  `UNIF` at every size. In the uninformative regime it is within 0.01 F1 of `UNIF`.
- **Learned trust is cautious where data are scarce.** At the smallest size with a good
  elicitation it reaches 0.56–0.59 against 0.78 for over-trust: it captures a little under half of
  the available gain, because ten to ninety entities are not enough to establish that the elicitation
  deserves more.

## Verdict

**Proposition 2 holds numerically, and learned trust does what it should on simulated
elicitations**: most of the gain of a good prior at moderate sizes, a little under half at the
smallest,
and no measurable loss when the prior is useless or adversarial. The price of safety is the gain
forgone at tiny sample sizes; Experiment 3 tests whether trust carried over from other domains
recovers it, and what that costs.

## Limits

- The elicitation is simulated, with errors that are independent across slots given the slot's
  kind. Real errors are correlated (Experiment 3 uses real language models).
- One trust for all templates. A trust per entity type or per relation is not tested.
- Same limits as Experiment 1 (model class, given template order, at most two parents).

## Run

```bash
uv run python exp2_prior_trust/run.py
```

A few minutes on 18 cores; `--quick` for a smoke test. Outputs go to `results/`.
