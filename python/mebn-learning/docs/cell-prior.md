# The prior over table cells: `--prior CELL1`

The learner scores every candidate family by its marginal likelihood under a Dirichlet prior over the cells of the
family's table, and fits the chosen family's table as the posterior mean under the same prior. `--prior` picks that
prior.

```bash
uv run mebn-learning learn DATA                 # BDeu1, the default
uv run mebn-learning learn DATA --prior CELL1   # one imaginary case in every cell
```

`e2e` has the same option, and since 0.5.0 so has `learn-data`. Which one to choose for your own tables: [learn-data.md](learn-data.md#how-the-learner-treats-small-counts).

| `--prior` | imaginary cases per cell of a table with q rows and r states | what it is |
|---|---|---|
| `BDeu1` (default) | 1 / (q r) | BDeu with equivalent sample size 1: one imaginary case spread over the whole table. A0's prior in the evaluation plan |
| `CELL1` | 1 | a Dirichlet with 1 per cell, of the K2 kind |

The prior is used in the family score and in the fitted tables, including those of families without parents. A gated
family counts its default row as one more row of the table. Nothing else changes:
- the candidate slots;
- the structure prior;
- the gate search;
- the aggregators;
- the noisy-or candidate, which is compared by BIC;
- `subclass_shares`, which is not a learned family.

**What the output records.** A theory learned with `--prior CELL1` carries `"prior": "CELL1"`, and `report.md` names the
prior in its first paragraph. With the default prior, `theory.json` has no `prior` key, so the default learner's
`theory.json` is byte for byte what it was. Its `report.md` gains one sentence, "BDeu with equivalent sample size 1 (the
default)".

**Why it exists.** A development study (#2002) compared seven priors over table cells on B1 and G-main, at development
seeds only. Against the default, `CELL1`:
- cut the contexts it named where none was planted;
- found the planted table more often;
- raised false parents on templates without a parent by at most 0.02;
- did not lower G-main's slot F1.

The evaluation plan (version 1.7, section 3.1) adds `CELL1` as a secondary form of the arms that use A0's prior. H3,
H4, H5, H10 and H11 report it beside their registered results. The registered arms keep the default prior.

**The default.** `BDeu1` stays the default. `CELL1` is a choice and doesn't replace it: on tables with several rows for each
person, `CELL1` took columns of the person for real influences much more often. That was the check of
[#3399](https://github.com/UnBBayes/unbbayes/issues/3399#issuecomment-8165611164), whose rule was fixed before the run. `BDeu1` makes the same mistake, less often.

In Python: `learn_theory(..., prior="CELL1")`, `map_family(..., prior="CELL1")`, and in `mebn_learning.core`, `log_ml`,
`fitted_table` and `score_family` with `prior=`. The names are `core.PRIOR_BDEU1` and `core.PRIOR_CELL1`.

## The confirmation runners

Plan 1.7 (section 3.1) has H3, H4, H5, H10 and H11 report each primary test again with the `CELL1` form of its arms. The
shared workers of the confirmation runners take the prior of A0 as an optional last argument (#2479):

- `confirm.gmain_theory((seed, size, flags, prior))`, `confirm.gshift_theory((seed, size, prior))`,
  `confirm.gout_theory((seed, size, margin, prior))` and `confirm.gshift_false_theory((seed, size, margin, prior))`;
- `measure.benefit_one(seed, settings, prior=...)` and `measure.false_selection_one(seed, settings, gs, prior=...)`.

Every learner call of A0 takes it: the structure search (`map_family`, with and without gate search) and every table A0
fits, H2's held-out tables included. So do the training-data checks of `measure.training_checks` (R15), every term of
them: A0's own table, the count table and the one-parent tables of check (1), so that a record scores all its tables
under one prior (`arm_priors["checks"]`). The baselines keep their registered settings: `ONE`'s and `FLAT`'s parent sets and
`ONE`'s table do not change. A record made with `CELL1` carries `arm_priors`, the prior of every arm in it (for example
`{"a0": "CELL1", "one": "BDeu1", "flat": "BDeu1"}`). Without a prior, or with `BDeu1`, a worker makes the call it made
before, and its records are the same bytes with no `arm_priors` key. H1, H2 and H6 keep A0 and are not rerun, so their
commands have no prior option.
