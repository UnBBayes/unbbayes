# The H5 harness: held-out prediction on relational databases

`mebn-learning h5` (module `mebn_learning.h5`, issue #2426) computes H5 of the evaluation plan
(`docs/evaluation-plan.md`, version 1.8, sections 2.3, 3.2, 4, 5 and threat T7): the held-out log-loss per attribute
value of the learner A0 against the one-row baseline `ONE`, per database, with `FLAT`, the cell prior and the second
preprocessing rule set as secondaries.

**No H5 database has been run.** The harness refuses rel-f1, rel-stack, rel-salt and rel-arxiv unless it is given a run
freeze file (`--run-freeze`) that names the database with the run's settings, at the checked-out commit (see "The run
freeze file" below). The freeze (#2427) does not exist yet. Until then the harness runs on generated databases and on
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
options are `--seed` (the split and `ONE`'s random instances, default 0), `--folds` (5), `--resamples` (10,000),
`--no-second-rule-set` and `--out` (writes `h5.md` and `h5.json`; without it the report is printed). From Python,
`h5.run([(raw_database, root, time_column), ...], out)` does the same.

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

`--run-freeze FILE` (format `mebn-learning-h5-freeze/1`, #2514) fixes what a run on an H5 database may use:

```json
{"format": "mebn-learning-h5-freeze/1",
 "harness_commit": "<40 hex digits>",
 "databases": {"rel-f1": {"root": "<root table>", "time_column": "<date column of the root>", "seed": 0},
               "rel-stack": {"root": "...", "time_column": null, "seed": 0}}}
```

`h5.check_run_freeze` refuses the run, before any data of the database is read, when:
- the file is missing, empty, not JSON, or outside the format (every key is required and no other key is allowed);
- it does not name the database;
- the run's root type, time column (`null` means five folds) or `--seed` differs from the database's entry;
- the checked-out code is not the frozen code (below), or the working tree has changes, untracked files included (as
  `measure --freeze` refuses).

**Where the file lives, and which commit it names.** The run-freeze pull request commits the freeze file at
`python/mebn-learning/data/h5/run-freeze.json`, on top of the commit whose code is frozen, which `harness_commit` names (a
commit cannot name its own SHA). Main is not frozen. As the Uber TL ruled on #2515:
- the run is made at the **head commit of the run-freeze pull request** (the code plus the freeze, nothing else), tagged
  before the run, so the run reads no file outside it (plan, section 1, rule 1);
- that pull request then merges with a **merge commit, not a squash**, so the tagged head stays in main's history.

A run is accepted (`h5.verify_harness_commit`) at `harness_commit`, or at a clean descendant of it whose only change
(`git diff --name-only harness_commit HEAD`, the whole repository) is the freeze file. Refused:
- a freeze file outside the repository, or one that is not committed;
- a HEAD that does not descend from `harness_commit`;
- any other change since `harness_commit`, anywhere in the repository.

A database that is not an H5 one needs no freeze.

## Not yet fixed (for the run freeze)

The root type and time column of each H5 database, the seed of the split, and the resources (`FLAT`'s joined rows grow
with the product of two slots' instances, so the run needs a memory check under heavyrun). See the PR's Revisit list.
