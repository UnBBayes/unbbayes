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

## The same seed gives the same files

Every file in the run folder except `cost.json`, `events.jsonl` and `logs/` is determined by the MTheory, the population, the seed and
the options. Nothing else goes into them: no time, date, path, host or memory. A second run with the same inputs writes
the same bytes, and `report.json` names the sha256 of each input. The times and peak memory of each step are in `cost.json` (the peaks are `null` on Windows, which has no `resource` module). The sampler's
own record of time and heap moves there from `data/`, because `data/` is hashed into the report.

## The options

| option | default | what |
|---|---|---|
| `--mtheory` | required | the original MTheory, a `.ubf` file with the `.owl` it names beside it |
| `--population` | required | the entities and the given relations ([sampling.md](sampling.md)) |
| `--seed` | required | the sampler's seed (0 or more) |
| `--out` | required | the run folder; it must not exist or must be empty, since a run never overwrites another |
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
  answers with the marginal it implies. The question's entities are the whole population.
- **`run.json`.** The schema `mebn-learning/e2e-run/1`, the seed, one world, the MTheory and the population by file
  name and sha256, the sampler's record (`data/sample.json`), the number of entities of each learned type, the
  learner's options, and the package version.

## Exit codes

| code | when |
|---|---|
| 0 | the report was written, whatever it found; a question that fails is data in the report |
| 2 | an input is missing or unreadable, the output folder is not empty, there is no Java side, or no Java that starts |
| 3 | a file of the run could not be written, or read back |
| 4 | a step failed: the message names the step and its log, with the log's last lines |
| 130 | the run was cancelled (Ctrl+C); the run folder keeps what was finished |

On success it prints one line to standard output, and errors go to standard error. The arcs counted are the original's; a question failed when either model answered with an error:

```text
wrote vi-run/report.md: 6 arcs compared (0 in both, 0 by another path, 6 missing, 0 added), 5 questions (0 failed)
```

## Limits

- **One world per run.** `mapping.json` keys entities by name, and a name is unique only within one world.
- **Part (b) skips residents with more than one argument.** It covers only residents with one argument, and counts the
  ground nodes it skipped under `skipped_multi_argument`.
- **Questions with no findings.** The questions carry no findings yet. A question with findings needs the given
  relations to be translated to the learned model as well.
- **The size of the population.** The sampler grounds the whole MTheory on it, and the questions build an SSBN with all
  of its entities. On Vehicle Identification, a population of 10 regions, 60 objects and 2 time steps samples in about
  2 s, and each question takes about 2 s on each model.
