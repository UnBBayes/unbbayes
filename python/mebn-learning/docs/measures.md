# The confirmatory measures: H1, H2, H6 A and H6 B

`mebn-learning measure h1 | h2 | h6a | h6b` computes the primary tests of the evaluation plan (`docs/evaluation-plan.md`,
sections 3.1, 4 and 5) on generated data, ported from the pilot scripts (`pilot/exp1_generator_l1`,
`pilot/exp6_fanin_shift`). The noisy-or part, `measure h6c`, is a development measurement and is described in
`docs/noisy-or.md`.

## Running

```bash
uv run mebn-learning measure h1 --freeze <sha> --jobs 8 --out /tmp/h1   # confirmatory: a clean checkout of the run-freeze commit
uv run mebn-learning measure h6a --dev-seed0 8400000 --theories 5 --resamples 500   # a development run
```

* **Seeds.** A confirmatory run needs `--freeze <sha>`, the run-freeze commit, which must equal the checked-out commit
  (a run on any other commit is refused, so a later commit cannot give valid-looking reports with other seeds). Every seed
  derives from it (plan, section 1, rule 2): the base seed of data set *S* is the first eight hex digits of SHA-256(`<c>:<S>`), item *i* uses base + *i*.
  The data sets are `G-main/<root entities>` and `G-shift/200`; the resampling streams are `bootstrap/H1`,
  `bootstrap/H2` and `bootstrap/H6`. The command **refuses to start when the working tree has changes** (also untracked
  files), because the code that runs must be the code of that commit. The report prints the commit and every base seed.
* **Development runs.** `--dev-seed0 N` takes the seeds from a number instead; the report says "DEVELOPMENT RUN, not a
  confirmation". Tests and any trial of the code use only this. Nothing here picks or lists a confirmation seed.
* **Size.** `--theories` is 200 by default, the plan's number; `--resamples` is 10,000; `--jobs` is the number of
  worker processes.

## What each measure computes

| measure | data | primary tests | supported if | refuted if |
|---|---|---|---|---|
| `h1` | G-main at 10, 20, 50, 100, 200, 500 root entities (tests at 100, 200, 500; the other three are rows without a test) | slot F1 of A0 minus `ONE`, micro-averaged over families, per size | interval above +0.05 at each size | interval reaches 0 at any size |
| `h2` | G-main at 10, 20, 50, 100, 200, 500 (10 and 20 are rows without a test) | (a) exact recovery of a planted gate at 200; false gates on families with parents and no planted gate, from 50 up. (b) held-out log-likelihood on gated families: A0 with gate search minus A0 without (100, 200, 500), and minus the context as an ordinary parent (pooled over the three sizes) | recovery at least 0.70, false gates at most 5%, gain over "no context" above 0 at each size, pooled difference to "as a parent" above -0.005 nats | any of these fails |
| `h6a` | G-shift at 200 root entities, trained at fan-in 3 | excess log-loss of `ONE` minus that of A0 at fan-in 1, 6, 12, over families with a planted to-many parent | each interval above 0 | any fails (an interval whose lower end is at or below 0) |
| `h6b` | the same run | excess of A0 at fan-in 6 and at 12 minus its excess at 3 | each interval below +0.01 nats | any fails (an interval whose upper end reaches +0.01) |

`FLAT` (the join-flattened table) is printed as a secondary of H1. A0 is the package's learner (`learn.map_family`, the
exact family posterior with a uniform inclusion prior, gate search on); `ONE` picks, with the same prior and the same
candidate slots, the best parent set of at most two slots on one row per entity with one random related instance per
to-many slot. The candidate slots are all typed paths of length up to 2 to earlier templates (not the pilot's planted
slots plus four distractors). The held-out data are a fresh draw from the same theory (H1, H2: the same number of root
entities at fan-in 3; H6: 150 root entities at each fan-in).

## Statistics and verdicts

Paired differences per theory; a cluster bootstrap over theories with 10,000 resamples and 95% percentile intervals
(rule 4). For F1 the statistic is the micro-averaged F1 recomputed on each resample of theories. Each test prints its
verdict by rule 5 (supported, refuted, inconclusive) and the share of resamples on the wrong side of the threshold, which
the study report needs for Holm's correction (rule 6). **These intervals are uncorrected** and the report says so. A part
with several tests is supported if all are, refuted if any is, inconclusive otherwise.

For H2 and H6 section 5 says "refuted if any of these fails", so a test that is not supported is refuted and these tests
never come out inconclusive; H1 has its own refute condition (the interval reaches 0) and can be inconclusive. The
recovery and false-gate rates of H2 (a) are pooled rates (hits over families, recomputed on every resample of theories),
decided on their intervals (lower end at least 0.70; upper end at most 0.05). The pooled comparison with "as a parent" is
the mean over sizes of the sizes' mean differences, with theories resampled inside each size.

A theory that gives no records (the generator fails for its seed, or it has no family the test needs) is dropped, counted
and listed with its reason under "Theories dropped" in every report.

## H6 part C, confirmatory (`measure h6c-confirm`)

Same form as the other measures (`--freeze` or `--dev-seed0`, 200 theories, 10,000 resamples from the `bootstrap/H6` stream). Data
sets `G-out/noisy-or/200` (benefit) and `G-shift/200` (false selection), seeds by rule 2. Margin 5 nats.

| test | statistic | supported if | refuted if |
|---|---|---|---|
| benefit (R1) | excess log-loss at fan-in 12 of A0 with the noisy-or candidate minus A0, mean over theories (test worlds of 150 root entities) | upper end of the interval below -0.10 nats | otherwise |
| false selection (R2) | pooled share of G-shift families with a to-many planted parent for which the candidate is chosen | upper end of the interval at most 0.05 | otherwise |

A0 here is the learner with gate search (`map_family(..., 2, True)`), its gate used in the held-out log-likelihood (R12). The
candidate is chosen exactly as `learn_theory(..., noisy_or_candidate=True, noisy_or_margin=5)` chooses it: it must beat A0's own
table by the margin (R13; `learn.family_noisy_or`). Every record carries both gains: `bic_gain` (against the best of all tables,
A0's own included, the one that decides) and `bic_gain_slots` (against the tables with no parent or one to-many parent, check 3
of Experiment 6, a registered secondary output).

A theory that cannot take the mechanism is dropped, counted and listed with its reason; no later seed replaces it (R8). The
development run `measure h6c --seed0 N` is not the confirmation; it runs the same measure code (A0 with gate search, the noisy-or against A0's own table) with its own seeds, 30 theories and a Wilson interval.

## The records

With `--out DIR` a run writes, beside `report.md`:

- `records.jsonl`: one line per family (key `dataset` names the data set). Besides the counts each measure uses, a G-main family
  carries `a0_nogate` (A0 without gate search, every family), `recovered_aggs` (the learned and the planted aggregator of each
  recovered planted slot), `planted_to_many` and `planted_share_outside_mode` (per planted parent, the share of child groundings whose aggregated column is outside
  its most frequent value). Every test of the report is computed from these lines.
- `tests.json`: per test the estimate, the interval, `k` (the resamples not on the claimed side, ruling R10) and `resamples`;
  the report's "share on the wrong side" is `k / resamples`.
- `run.json`: the command, the commit or development seed, the versions of Python, numpy and scipy, the machine (system, architecture, CPU count; no host name) and the time, the
  numbers of theories and resamples, and the dropped theories.

## Run sizes with `--freeze`

With `--freeze` the run is the registered one: `--theories` and `--resamples` are refused (an error naming the option) unless they
equal 200 and 10,000, and nothing is generated before the refusal. Both stay free with `--dev-seed0`.

## Experiment 6's checks, one worked value

Check (1), `cnt4_minus_a0`, on eight groundings: child 0 0 0 1 0 1 1 1, count of the planted parent 0 0 1 1 2 2 5 5 (binned 0 0 1 1 2 2 3 3).
With BDeu (equivalent sample size 1) the table over the binned count has log marginal likelihood -7.5885; the table with no
parent, here A0's, has -6.8419; the check is -0.7466 (the count table is worse: eight cases do not pay for four rows). The
test `test_check_one_worked_value` pins these numbers.

### R15 and R16 (the checks as the research lead ruled them)

- Check (1), `cnt4_minus_best_one_parent`: the table over the planted count (binned 0, 1, 2, 3 or more) minus the best table with one
  parent on the same slot, over its aggregations; no gate. On G-shift for each planted to-many parent aggregated by `ANY(v)` (the count
  of state `v`), the largest; null for a family whose planted to-many parents are all `MODE`. `cnt4_minus_a0` stays beside it: the same count tables minus A0's own table, the largest over the same parents (null when there are none).
- Check (2), `degree_bf`: "more related instances than the median" as one more parent of A0's own table, with A0's gate on both
  sides; on G-shift over the to-many slots A0 chose (null if none), on G-out the planted slot.
- Every H6 family record (`planted_parents`) names its planted to-many parents (slot, aggregation, or the counted state of the
  noisy-or) and the mean related instances the slot reaches in each world of the record.

## The H6 report: realised related instances and the means of the tests (W6, #1824)

`python -m mebn_learning.h6_report H6_RUN_DIR [--out FILE] [--csv FILE]` reads `records.jsonl`, `worlds.jsonl` and `run.json` of
`measure h6a` (`h6b` writes the same records) and gives what plan section 2.1 asks for ("H6 is analysed against the realised
numbers") and ruling R3 for the means. It runs no learner and no generator; no module of the five commands imports it.

- **Realised related instances**: per relation of each world (`--csv`, one line per theory, world and relation), and in summary per
  world (all relations; the planted to-many parents of the families in the tests).
- **Mean excess log-loss by fan-in with the tests' weighting**: the mean per theory over its families with a to-many parent, then the
  mean over theories, with its 95% interval and `ONE` minus A0 paired on the theories; the pooled mean of `report.md` (which weights a
  theory by its number of families) stays in that report and is shown beside it. The bootstrap seeds come from the stream
  `bootstrap/H6` at offsets from 300 (the primary tests, parts A to C, use offsets up to 201). These offsets are fixed by this commit, before any run on the confirmation records.

## Secondary outputs of H1 and H2 (W5, #1823)

`python -m mebn_learning.secondary H1_RUN_DIR H2_RUN_DIR [--out FILE]` reads `records.jsonl` and `run.json` of `measure h1` and
`measure h2` and writes the plan's secondary outputs. It runs no learner and no generator, and no module of the five commands
imports it. Theories are the clusters (10,000 resamples, 95% percentile intervals); rates and F1 are pooled over the families of the
resampled theories (R3). The bootstrap seeds come from the run's own streams `bootstrap/H1` and `bootstrap/H2`, at offsets 100 and
above (the primary tests use offsets 0 to 5 of the same streams). These offsets are fixed by this commit, before any run on the confirmation records.

- **False parents per 100 families** (A0), every size, with the bar (at most 5) from 50 root entities up; a false parent is any chosen slot that is not a planted slot, so a planted attribute over another path counts.
- **Aggregator accuracy** among the recovered planted slots, every size, with the bar (at least 0.95) at 500.
- **Slot F1 of A0, `ONE` and `FLAT` for families with a planted to-many parent and for the rest.**
- **Recall of planted parents by variation of the parent's column** (share of groundings outside its most frequent value: under 5%,
  5 to 20%, above 20%).
- **Template-level structural Hamming distance** as ruling R20 defines it: the smallest number of add, remove and correct steps;
  a planted and a learned slot of the same attribute over other paths are one correction; a gate added, missed or wrong is one
  step and counts for A0 only (A0 over slots alone is also given); the aggregation is not part of it; a theory's distance is the sum
  over its families; the table gives the mean over theories at each size and A0 minus `FLAT`, paired.
- **H2: slot F1 with and without gate search**, with the paired difference.

The bars are read in rule 5's form (met when the whole interval is on the right side, not met when it is on the wrong side, otherwise the interval crosses the bar); none of these outputs gives a verdict.
