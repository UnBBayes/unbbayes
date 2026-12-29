# The headless cycle: `mebn-learning e2e`

One command takes an MTheory and a population through the whole learning cycle and ends with a report that compares
what was learned with the MTheory the data came from ([#2580](https://github.com/UnBBayes/unbbayes/issues/2580), part of
[#2578](https://github.com/UnBBayes/unbbayes/issues/2578)). No window opens. It needs the Java side, which `export`
also needs (see [export-mtheory.md](export-mtheory.md)).

```bash
mebn-learning e2e --mtheory MTHEORY.ubf --population POPULATION.json --seed SEED --out RUN_DIR
```

For example, on the Vehicle Identification MTheory that ships with UnBBayes:

```bash
mebn-learning e2e \
  --mtheory examples/mebn/VehicleIdentification/VehicleIdentification.ubf \
  --population modules/unbbayes.learning.mebn/samples/vehicle-identification.population.json \
  --seed 7 --out vi-run
```

Then open `vi-run/report.md`, or open `vi-run/learned/learned.ubf` in the UnBBayes GUI.

## What it does

| step | what | writes |
|---|---|---|
| copy | copies the MTheory as `original.ubf`, with its `.owl` (and `.plm` if there is one, only for you to load in the GUI: neither the sampler nor the questions read it, #2886). Only the line that names the OWL file changes. | `original.*` |
| sample | samples one world of tables from `original.ubf` with the seed (`SampleTables`, [sampling.md](sampling.md)) | `data/` |
| import | reads the tables into the learner's data folder (`mebn-learning import`) | `learned/data/` |
| learn | learns a theory (`mebn-learning learn`), by default with only the `VALUE` and `ANY` aggregators, whose families export as exact tables | `learned/theory.json`, `learned/report.md` |
| export | writes the theory as an MTheory the GUI opens (`mebn-learning export`) | `learned/learned.ubf` (+ `.owl`), `learned/export-report.json` |
| record | names the learned parts in the original's names, chooses the questions, records the run | `mapping.json`, `queries.json`, `run.json` |
| compare | compares the learned MTheory with the original (`mebn-learning compare`, [comparison-report.md](comparison-report.md)) | `report.json`, `report.md` |

The run folder is the one [comparison-report.md](comparison-report.md) describes. The Java steps write their output to
`logs/sample.log` and `logs/export.log`.

## Before a run

```sh
mebn-learning describe X.ubf --population P.json
```

says what there is to learn, in a moment and without Java. It writes nothing, and says nothing of the time a run takes.

```text
7 attributes to learn.
The model has 8 arcs, and the learner can express 6 of them.
  Not MTI(rpt, t) <- Speed(obj, t): tied along 2 chains at once, ...
  Not Speed(obj, t) <- Speed(obj, tPrev): on its own instances (A2)
Region: 10, which gives 10 rows
Object: 60, which gives 60 + 120 rows
...
```

The arcs are those of [coverage](coverage.md). An entity type gives the rows of its own table, then those of each table of tuples or pairs that
starts with it ([sampling](sampling.md)). Without `--population`, the rows are left out,
and every relation counts as given.

A relation that the population doesn't give is drawn like an attribute, and then links nothing. `describe` names it, and the arcs that need it can't be
learned. The report of a run counts them the same way. Its questions don't tell the original model what was drawn for the relation, so there it is a link that
nobody knows: [every entity that it could be counts](comparison-report.md#a-link-that-the-population-left-out). A type without entities gives no column, so its attributes
aren't learned either. A relation that is given for only some entities or pairs is named too: the sampler refuses that when it needs the others.

A variable whose values are entities of a type that has none is named: a run stops there.

A population that the sampler would refuse for its names, types or values is refused here too. Its other refusals come only when the run starts,
such as one for a given variable whose parent is drawn, or one for relations that are drawn first and all need a type without entities.
So is one for `ItExists` and `IsOwnStarship` of the StarTrek example, when the population leaves them out.

With `--progress json`, the same is the `detail` of the step `describe` ([events](events.md)): `attributes` (their names), `arcs` and `learnable`
(how many), `not_learnable` (for each other arc: `child`, `parent`, `arc`, `reason` and `code`), `things` (for each type: `type`, `many` and
`rows`), `not_given` (the relations that the population leaves out) and `partly_given` (`variable`, `given` and `of`, how many it could be).
`no_values` has each `variable` that can't be drawn, with the `type` of its values, because the population has no
entity of it. Exit codes: 0 done, 2 when the model or the population can't be read.

| `code` | The arc can't be learned because |
|---|---|
| `own-instances` | the variable depends on itself, such as at the step before |
| `parent-is-given` | the parent is a relation given as data |
| `no-stated-variable` | one of the two isn't a variable that the learner can learn |
| `no-column` | one of the two isn't a column of the data, because its type has no entities |
| `pairs-not-given` | the parent belongs to pairs that aren't given there |
| `no-link` | no relation given as data links the two |
| `several-chains` | more than one chain of links leads from one to the other at once |
| `chain-too-long` | the chain of links has more than 2 steps |

## Going on after a stop

A run that failed, was cancelled or was killed can go on in its folder: give the same command again with `--continue`.

```bash
mebn-learning e2e --mtheory MTHEORY.ubf --population POPULATION.json --seed SEED --out RUN_DIR --continue
```

- **It keeps the finished steps and starts at the first one that isn't.** What an unfinished step had written is removed and made again. The results are the
  same, byte for byte, as those of a run without a stop.
- **It must be the same run.** The seed, the options, the versions of `mebn-learning` and `numpy`, and the contents of each input have to be the same. If they aren't, it stops with
  exit code 2 and says what differs. Another `--java` is fine, since a missing or broken Java is a common reason to stop.
- **The Java side (the bridge jar, or the files of `--classpath`) may change only until the step `sample` has finished.** Everything after it is learned from what that step
  wrote, so from then on another Java side is refused, and the message says so.
- **It never writes over your changes.** If a file of a finished step was changed since, it says which and stops. Files that no step writes stay as they are.
- **With no folder, or an empty one,** it starts from the beginning. A folder without `state.json` isn't continued: it is something else, or a
  version before 0.3.0 made it.
- **Don't continue a run that is still going.** Nothing checks that. If `mebn-learning` itself was ended by force (`kill -9`, or *End task* on Windows), the Java it
  started may still be running and writing in the folder: wait until it is gone. After Ctrl+C or `SIGTERM` nothing is left running.

What makes this possible is `state.json` (schema `mebn-learning/run-state/1`). It is written when the folder is made and after each step, in one move. It has the `record` of
what must be the same, with file names and no paths, and for each `finished` step the sha256 of every file it wrote. Another command can use the same code: `mebn_learning/steps.py`.

## The same seed gives the same files

Every file in the run folder except `cost.json`, `events.jsonl` and `logs/` is determined by the MTheory, the population, the seed and
the options. Nothing else goes into them: no time, date, path, host or memory. A second run with the same inputs writes
the same bytes, and `report.json` names the sha256 of each input. The times and peak memory of each step are in `cost.json` (the peaks are `null` on Windows, which has no `resource` module). In a continued run it has `"continued": true` and the times of the last part only. The sampler's
own record of time and heap moves there from `data/`, because `data/` is hashed into the report.

## The options

| option | default | what |
|---|---|---|
| `--mtheory` | required | the original MTheory, a `.ubf` file with the `.owl` it names beside it |
| `--population` | required | the entities and the given relations ([sampling.md](sampling.md)) |
| `--seed` | required | the sampler's seed (0 or more) |
| `--out` | required | the run folder; it must not exist or must be empty, since a run never overwrites another |
| `--continue` | off | go on with the run that stopped in `--out` ([above](#going-on-after-a-stop)) |
| `--max-parents`, `--no-gates`, `--prior`, `--min-support` | as `learn` | the learner's settings, recorded in `run.json` |
| `--aggregators` | `VALUE,ANY` | the aggregators the learner may use. `MODE` has no exact form in UnBBayes ([aggregators.md](aggregators.md)) |
| `--no-queries` | off | leave out part (c) of the report, the questions |
| `--max-queries` | 10 | at most this many questions (each starts two JVMs) |
| `--max-cells`, `--timeout-ms` | none | limits on each question |
| `--classpath`, `--java` | as `export` | the Java side |
| `--progress json` | `none` | also write the progress events to standard error ([events.md](events.md)); they are always saved in `events.jsonl` |

## What the files say

- **`mapping.json`.** The sampler names its tables after the original's entity types and its columns after the original's
  residents. `import` names a template `Table.Column`, so the dictionary from learned names to original names comes
  from those two folders:
  - The template `Object.ObjectType` is the resident `ObjectType`.
  - The relation `Object.Location` is the given relation `Location`. A link table's keys are argument positions, not
    relations, so they are left out.
  - `states` lists the states that occur in the sample, because `import` keeps only those. `original_states` lists all
    of the resident's states, in the original's order. A state the sample never drew gets probability 0 in the learned
    model: part (b) counts it under `kl_infinite`, and part (c) compares it as 0.
  - `entities` gives each entity of the population, by name, with its learned type and row.
- **`queries.json`.** One question per sampled resident that has one argument and that the learner modelled, in name
  order. The question is about the first entity the sampler drew that resident for. It has no findings, so each model
  answers with the marginal it implies. The question's entities are the whole population. `links` holds the population's
  relations, and `compare` gives them to both models with every question ([#3015](https://github.com/UnBBayes/unbbayes/issues/3015)).
- **`run.json`.** The schema `mebn-learning/e2e-run/1`, the seed, one world, the MTheory and the population by file
  name and sha256, the sampler's record (`data/sample.json`), the number of entities of each learned type, the
  learner's options, and the package version.

## Exit codes

| code | when |
|---|---|
| 0 | the report was written, whatever it found; a question that fails is data in the report |
| 2 | an input is missing or unreadable, the output folder is not empty, the run there can't be continued, there is no Java side, or no Java that starts |
| 3 | a file of the run could not be written, or read back |
| 4 | a step failed: the message names the step and its log, with the log's last lines |
| 130 | the run was cancelled (Ctrl+C); the run folder keeps what was finished, and `--continue` goes on from there |

On success it prints one line to standard output, and errors go to standard error. The arcs counted are the original's; a question failed when either model answered with an error:

```text
wrote vi-run/report.md: 6 arcs compared (0 in both, 0 by another path, 6 missing, 0 added), 5 questions (0 failed)
```

## Limits

- **One world per run.** `mapping.json` keys entities by name, and a name is unique only within one world.
- **Part (b) skips residents with more than one argument.** It covers only residents with one argument, and counts the
  ground nodes it skipped under `skipped_multi_argument`.
- **Questions with no findings.** The questions carry the links and no findings yet.
- **The size of the population.** The sampler grounds the whole MTheory on it. On Vehicle Identification, a population of
  60 regions, 400 objects, 400 reports and 2 time steps takes 41 s in all on a Mac, with 4 GB for Java: 8 s to sample, and
  for each of the five questions about 5 s on the original and 1.5 s on the learned model. A question on a row that very
  many rows link to can still be too large; its row in the report then names that link
  ([ask.md](ask.md#when-a-question-is-too-large)).
