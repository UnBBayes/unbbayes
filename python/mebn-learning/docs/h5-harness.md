# The H5 harness: held-out prediction on relational databases

`mebn-learning h5` (module `mebn_learning.h5`, issue #2426) computes H5 of the evaluation plan
(`docs/evaluation-plan.md`, version 1.8, sections 2.3, 3.2, 4, 5 and threat T7): the held-out log-loss per attribute
value of the learner A0 against the one-row baseline `ONE`, per database, with `FLAT`, the cell prior and the second
preprocessing rule set as secondaries.

**H5 has been run once, on 23 December 2026, on rel-f1, rel-stack and rel-salt, and is inconclusive** (entry 55 of the
[freeze record](evaluation-plan-freeze.md); evidence in `docs/evidence/h5-confirmatory-e47644fc1/`). The harness refuses rel-f1, rel-stack, rel-salt and rel-arxiv unless it is given a run
freeze file (`--run-freeze`), and a frozen run must use exactly the frozen databases and options (see "The run freeze
file" below). rel-arxiv is not an H5 database since plan 1.8 and is refused in every case. Without a freeze file, the harness runs on generated databases and on
databases you supply under other names.

## Running

```bash
uv run mebn-learning h5 --generated 4 --out /tmp/h5                  # a generated G-main database, root T0
uv run mebn-learning h5 --db path/to/db T0 created --out /tmp/h5     # CSV folder or SQLite: SOURCE ROOT [TIME_COLUMN]
uv run --extra parquet mebn-learning h5 --relbench FOLDER DECLARATION ROOT [TIME_COLUMN] --run-freeze FREEZE --out /tmp/h5
```

`--relbench` reads a RelBench database through `load_relbench` (every file checked against its declaration, see
[loaders](loaders.md)); the declaration's name is checked against the run freeze before any data is read. `--relbench`,
`--db` and `--generated` can each be repeated: the verdict is taken over all the databases of one run. The other
options are `--seed` (the split, `ONE`'s random instances and the bootstrap, default 0; refused with `--run-freeze`), `--folds` (5), `--resamples` (10,000),
`--no-second-rule-set` and `--out` (writes `h5.md` and `h5.json`; without it the report is printed). From Python,
`h5.run([(raw_database, root, time_column), ...], out)` does the same.

## Reading the verdict

"Supported" means that A0 is no worse than `ONE` by more than 0.01 nats. A tie counts: where no column depends on another,
both models use each column's own frequencies, tie, and the verdict is "supported". So it does not show that the model
predicts well. The report says this under the verdict, with the number of families that have no learned parent in each
database.

For the run of 23 December 2026, the losses of plain guessing (each column's own frequencies) are in
`docs/evidence/h5-plain-guessing-exploratory/`: exploratory, made after the results, and without a claim.

## What it computes

| step | what the plan says | what the harness does |
|---|---|---|
| split (2.3) | root-type entities in five folds with their dependants; the last fifth in time for a dated database | see "The split" below |
| preprocessing (2.3) | three bins at the terciles of the training fold; top five values and "other"; second rule set as a sensitivity check | each fold is preprocessed with its own training rows (`relational.preprocess(..., train_rows)`), under `MAIN`, then again under `SENSITIVITY` |
| A0 (3.1) | the registered learner, with A0's prior | `learn.map_family` with gate search, BDeu with sample size 1, candidate paths up to length 2 to earlier templates, at most two parents |
| `ONE` (3.2) | one row per entity, one random related instance per to-many slot; the bar | the H1 baseline of `confirm.py`: one random instance per slot, the best set of at most two slots by BDeu plus the uniform prior |
| `FLAT` (H5 secondary) | one prediction per entity by averaging over its joined rows | the H1 choice of set on the join-flattened table; the prediction averages the fitted table over the entity's joined rows |
| `A0-CELL1` (1.7) | the cell-prior form of A0 against the registered `ONE`, no verdict | `map_family` with `prior="CELL1"` |
| measure (4) | minus the mean log probability of each held-out value given its parents as observed | every family is scored and fitted on the training rows; a test value is predicted from its parents as observed in the whole database |
| intervals (T7) | the cluster is never the row | per database: the root-entity clusters are resampled; pooled: whole databases are resampled |
| verdict (5) | supported if at least three quarters lie below +0.01 nats and none wholly above; refuted if half or more lie wholly above | `h5_verdict` over each database's call (`below`, `above` or `across`) |

The report also gives the loss of every arm per template, the share of A0's learned parents that use a to-many slot,
and A0's learned parents per fold and template (the fragments for a reader).

## The split

* **One world, rows held out.** The database is loaded once. In fold *k* the attribute values of the entities in fold
  *k* are the test values. The learner never fits on them: its training view of a family keeps only the training rows
  of the child's type (`h5._Rows`), while the parents keep their values in the whole database.
* **Dependants.** An entity follows the root entity its first relation by name leads to, through the root type or a
  dependant type. A type that reaches no root entity is split into the folds on its own (a split by time keeps it in
  training and does not score it). The report lists those types.
* **By time.** With a time column (a date column of the root table), the root entities are ordered by date. The test set
  is every root entity dated on or after the first entity of the last fifth, so no date is on both sides. Root entities
  with no date stay in training.
* **Clusters.** A held-out value belongs to its root entity, and an independent entity is a cluster of its own.

## The run freeze file

`--run-freeze FILE` (format `mebn-learning-h5-freeze/2`; #2514, #2519; `/1` is refused) fixes everything in a run that can change a result:

```json
{"format": "mebn-learning-h5-freeze/2",
 "harness_commit": "<40 hex digits>",
 "folds": 5, "resamples": 10000,
 "databases": {"rel-f1":    {"root": "<root table>", "time_column": "<date column of the root>",
                             "seed_name": "H5/rel-f1", "declaration_sha256": "<64 hex digits>"},
               "rel-stack": {"root": "...", "time_column": null, "seed_name": "H5/rel-stack", "declaration_sha256": "..."},
               "rel-salt":  {"root": "...", "time_column": null, "seed_name": "H5/rel-salt", "declaration_sha256": "..."}}}
```

`folds` and `resamples` may be left out, and then are the plan's 5 and 10,000. Every other key is required, no unknown key
is allowed, `databases` names exactly rel-f1, rel-stack and rel-salt, and each `seed_name` is `H5/<database>`. No seed is
written in the file.

**Seeds and the run-freeze commit** (plan section 1, rule 2; research lead's ruling on #2524, which the Uber TL
adopted). The seeds are seeds nobody chose, which do not exist before the freeze merges. `<c>` is the merge commit that the
run-freeze pull request creates on main, and the run takes it as `--freeze-commit <c>`. Each database's split seed is
`base_seed(<c>, "H5/<database>")`, and the bootstrap's is `base_seed(<c>, "H5/bootstrap")`. A frozen run takes no `--seed`.
`h5.verify_freeze_commit` refuses the run unless:
- `<c>` is on `origin/main`'s first-parent line;
- `<c>^2` is HEAD, so the run is made after the merge, checked out at the pull request's head;
- `<c>^1..<c>` changes only the freeze file.

A merge on main cannot be amended or repeated, so the seeds cannot be re-rolled. Amending or recommitting the freeze
before the merge changes nothing, because no seed exists yet. A second freeze is a new merge, with new seeds, reported
under rule 8.

**The record.** `h5.json` gains `run_freeze`, and `h5.md` a line, with:
- the freeze file and its sha256;
- `freeze_commit` (`<c>`), `run_commit` (`<c>^2`) and `harness_commit`;
- `folds` and `resamples`;
- every data-set name *S* and every seed.

**What a frozen run refuses** (`h5.check_frozen_options`, the research lead's list on #2519), all before any data is read:

| # | option | rule |
|---|---|---|
| 1 | the databases given by `--relbench` | exactly the freeze's three, once each; rel-arxiv is refused |
| 2 | `--db`, `--generated` | refused |
| 3 | `--root-entities` | refused |
| 4 | the `--relbench` declaration | its sha256 must equal the freeze's |
| 5 | the `--relbench` folder | every file's sha256 must equal its declaration's (`load_relbench`, as without a freeze) |
| 6 | the `--relbench` root | must equal the freeze's |
| 7 | the `--relbench` time column | must equal the freeze's, its absence (`null`, five folds) included |
| 8 | `--seed` | refused: the seeds come from the run-freeze merge commit (`--freeze-commit`), so the default 0 is refused too |
| 9 | `--folds` | must equal the freeze's value (or 5) |
| 10 | `--resamples` | must equal the freeze's value (or 10,000) |
| 11 | `--no-second-rule-set` | refused: the second rule set is a registered secondary |

`--out` and `--run-freeze` itself do not change a result. The test share (0.2), the bar (0.01 nats), `MAX_LEN` and
`MAX_PARENTS` (2), the arms and both preprocessing rule sets are constants of `h5.py`: the commit fixes them, and no
environment variable or configuration file overrides them (a test checks that `h5.py` reads none).

The file itself is refused when it is missing, empty, not JSON or outside the format, and the run is refused when the
checked-out code is not the frozen code (below), or the working tree has changes, untracked files included (as
`measure --freeze` refuses). `h5.check_run_freeze` applies the same checks to a single database from Python
(`run_database`).

**Where the file lives, and which commit it names.** The run-freeze pull request commits the freeze file at
`python/mebn-learning/data/h5/run-freeze.json`, on top of the commit whose code is frozen, which `harness_commit` names (a
commit cannot name its own SHA). Main is not frozen. As the Uber TL and the research lead ruled (#2515, #2524):
- the pull request merges with a **merge commit, not a squash**; that merge is `<c>`, the run-freeze commit, and the tag
  goes on `<c>`;
- the run is made **after the merge**, checked out at `<c>^2`, the head of the pull request (the code plus the freeze,
  nothing else), so it reads no file outside the run-freeze commit (plan, section 1, rule 1).

A run is accepted (`h5.verify_harness_commit`) at `harness_commit`, or at a clean descendant of it whose only change
(`git diff --name-only harness_commit HEAD`, the whole repository) is the freeze file. Refused:
- a freeze file outside the repository, or one that is not committed;
- a HEAD that does not descend from `harness_commit`;
- any other change since `harness_commit`, anywhere in the repository.

A database that is not an H5 one needs no freeze.

## Not yet fixed (for the run freeze)

The root type and time column of each H5 database and the seed names (the research lead's, for #2427), and the resources (`FLAT`'s joined rows grow
with the product of two slots' instances, so the run needs a memory check under heavyrun). See the PR's Revisit list.
