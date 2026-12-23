# The learn-back runs: how they are made

The [run record](run-record.md) fixes what the learn-back demonstration runs ([#2567](https://github.com/UnBBayes/unbbayes/issues/2567),
evaluation plan 2.6). This page says how `mebn_learning.lback_run` and `mebn_learning.lback_dq` run it, and which
choices they make where the record says nothing. Every number they give is *learn-back (demonstration)*: development data,
never pooled with any other set.

## Running it

```bash
git worktree add --detach /path/to/frozen c34e46425635ed5321d8b09e946bdc58cc632d2a   # the frozen learner
python -m mebn_learning.lback_run run --model vehicle-identification --smoke \
  --examples examples/mebn --frozen /path/to/frozen --out lback-out
python -m mebn_learning.lback_run run --model vehicle-identification --scale 10 --setting A0 \
  --examples examples/mebn --frozen /path/to/frozen --out lback-out
python -m mebn_learning.lback_run report lback-out          # writes lback-out/report.md
python -m mebn_learning.lback_run evaluate lback-out        # amendment 4: the evaluation again on the stored worlds
uv run --extra boosting python -m mebn_learning.lback_run boost lback-out   # amendment 3: the gradient-boosting baseline
```

It needs the Java side as `export` does (`--classpath`, `$MEBN_LEARNING_CLASSPATH` or the bridge jar), with the
module's `QueryWorld` class. A scale must be one of the model's two in the record; `--smoke` is the scale-1 run, which is
not counted. A world whose `measures.json` exists is skipped, so an interrupted run goes on where it stopped.

## One world

`lback_run.run_world` writes a world's folder:

| part | what |
|---|---|
| `train.population.json`, `test.population.json` | the populations of the training and the test world, drawn by the record's rule with each world's seed |
| `train/` | an `e2e` run folder ([e2e.md](../e2e.md)) for the training world: copy, sample, import, learn, export, mapping, run record, comparison (parts (a) and (b)) |
| `test/data/` | the test world's tables, sampled from the same MTheory with the test seed |
| `measures.json` | repair effort and decision quality |

It differs from `e2e` in two places, both from the record:

- **The learner is the frozen one,** `c34e46425635ed5321d8b09e946bdc58cc632d2a`, unchanged. It runs from a checkout of
  that commit in a child process, with only that checkout's package on the path. The run checks the checkout's HEAD and
  refuses local changes in its package. A0: paths of at most two steps, at most two parents. G-large: at most three of
  each; the frozen learner has no greedy search, so they are searched in full.
- **The template order** is the record's, written into the imported `schema.json` before learning.

`run.json` records the learner's commit, setting, limits and the order it was given.

## The measures

- **Repair effort** comes from the comparison report's part (a) ([comparison-report.md](../comparison-report.md)).
- **Decision quality** (`lback_dq`). The queries are fixed before any learner runs (`queries/<model>.json`): the mechanical
  ones read the counts of the largest training world (the record's first world of the larger scale), sampled with no
  learner; the listed ones are the record's section 7 (`lback_dq.LISTED`). For each query, on the test world:
  - **the reference:** the hand-built MTheory, queried with the test world's entities, its given relations and the known
    attributes as findings;
  - **the learned theory:** its export, queried with the same world in the learned names: each row of each table is an
    entity, each foreign key a relation finding, each known attribute a finding;
  - **`ONE`:** see below.

  One engine call per query and model asks for every instance of the target at once.
  `usefulness.decision_quality` scores them. Every row prints the number of target instances, and a query whose budget is
  half the instances or more gives no lift (the record, section 6). Rows whose learned family uses `MODE` are reported
  apart from the exact ones. The listed Vehicle Identification query is marked "ours, kept apart".
  - **Not answered** (the record's amendment 4, section 12). An engine call any of whose answers' marginals sum below 0.5
    (every marginal 0: the findings' joint probability below float32's range, #2792) gives that system no number on
    that world, for the reference and the learned model alike. With no reference answer no system gets a lift. Other
    sums outside 1 ± 1e-6 are flagged. Findings whose family the exporter did not write (`export-report.json`: a `MODE`
    family today) are left out of the learned model's call and counted apart, and a query on such a target is "not
    answered (family not exported)". The report gives the worlds each system answered and, per query, the reasons, the
    flags, and the infinite rows the earlier reading gave beside those left.
    Where the learned model answered only some worlds of a query (it answers only families the exporter wrote,
    and MODE is not exported yet), a paired table gives every system's means over the worlds they all answered,
    labelled a descriptive presentation added after amendment 4: the learned model's worlds are chosen by its own
    output, so only the paired means compare the systems.
  - **`evaluate`** runs the measures again on every stored world, with the queries fixed before the run. It samples and
    learns nothing. Each world's earlier `measures.json` is kept once as `measures.before-amendment-4.json`, and the new
    one records the evaluation's commit (`evaluation`).

## The gradient-boosting baseline

`boost` adds the baseline of [amendment 3](run-record.md) to worlds that are already measured (`lback_boost.py`). It
needs the optional extra `boosting`.

- **It runs no engine and samples and learns nothing.** The base rate, the reference's precision and the queries without
  a lift are those of the world's `measures.json`, after checking that they are of this test world.
- **It writes `measures.boosting.json` beside `measures.json`**, which it does not change: for each query the features,
  the ten log-losses on the fold, the setting chosen (or why the defaults were used) and the scores; and the commit,
  interpreter, `uv.lock` hash and library versions of the baseline's own run.
- **It reads the same rows and candidate slots as `ONE`** (`lback_dq.OneRowWorlds`), so the two baselines differ only in
  what they do with them.
- `report` then shows it as one more system, with its own paired table. It refuses a run where only some worlds have it.

What amendment 3 leaves to the code:

- the fold is the first fifth of `default_rng([test seed, target index]).permutation(n)`;
- everything runs on one thread, so that a second run gives the same bytes;
- a query with no known attribute to read gets one constant column, so the library itself gives the training share.

## Choices the record did not make, and the research lead's rulings

The research lead ruled on each on 2026-12-23 (accepted, with the conditions below), and the record's amendment states
them before any counted run.

- **Templates outside the order.** `import` also makes templates of variables outside the reference inside the language:
  a given relation imported as an attribute column (Fraud's `isProcurementFinished`), or a variable whose arcs the
  language never states (Fraud's `Person_Person.isRelated`). The learner needs every template in its order: they go first,
  by name, so none of them can have a parent. `run.json` and the report list them. An arc the learner draws from one of
  them counts as an extra arc in the repair distance, and the report also lists those arcs on a line of their own.
- **The engine sees the sampled world only.** A model file may store entities of its own: Fraud v04 stores a
  `procurement1`. The sampler removes them before it grounds a population. `HeadlessMebnCli` keeps them, and with that
  stray procurement every Fraud query failed on an unknown context node. `QueryWorld` (module `unbbayes.learning.mebn`)
  takes the same call and removes them first, with the sampler's own code. The original's knowledge base (`original.plm`,
  the facts of the model's own sample) is not read. The learned model goes through the same path. `QueryWorldTest` checks
  that `procurement1` is gone and that every finding of the call reaches the engine.
- **`ONE`'s candidate slots.** As in H5, `ONE` takes one random related instance per slot and the best set of at most two
  slots. Its candidates are paths of at most two steps to the *known* attributes: every other attribute for a mechanical
  query; the listed and the given ones for a listed query. The training and the test world are imported together, so
  they share their states. Tables are fitted on training rows only (an assert checks that no test row enters a fit), and
  the target column of the test world is never read. Each world's `measures.json` records each query's candidate slots
  and the set chosen.
- **States the training world never drew.** The learned model has no such state. It gives the query's state 0 when that
  state is missing, so the log-loss is infinite where the state occurs (the plan does not clip it). A known value in such
  a state cannot be a finding on the learned model. Beside each log-loss the report gives the number of infinite rows,
  the mean over the finite rows (labelled finite) and the findings left out per query; the reference got every finding.
  Precision at the budget is unaffected.

- **G-large:** G-large's limits, searched in full; the frozen learner has no greedy search. Its result is at least as good
  by the score; nothing is claimed about accuracy. A family whose candidate set is too large to search in full stops the
  run (no fallback).
- **Gradient boosting** is not run yet. Rommel allowed scikit-learn as an optional extra only (#2567), installed with
  `uv sync --extra boosting` and absent from the default install and the plug-in zip. Amendment 3 of the record (section
  13) fixes it: scikit-learn 1.9.1's `HistGradientBoostingClassifier`, the library defaults plus B1's grid, chosen by
  log-loss on a validation fold of one fifth drawn by seed. It is computed later on the same stored worlds, and the
  report says so.
