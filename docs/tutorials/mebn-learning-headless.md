# Learn an MTheory from data, end to end, without a window

<!-- #2583 (E4, headless half). Outputs below: a run on 2026-12-25 of the release branch of 0.3.0, version set to
     0.3.0, with a bridge jar built from it (core 4.50.0, MEBN plug-in 1.23.1), Java 21. Followed again on 2026-12-26 with
     0.4.0 (MEBN plug-in 1.25.0): the same results. -->

This tutorial runs the whole MEBN learning cycle from a terminal, in one command. It starts from an MTheory whose
answers you know, draws data from it, learns a new MTheory from the data alone, saves it as a file the MEBN editor
opens, and writes a report that compares what was learned with the MTheory the data came from. Then it asks the
learned MTheory a question of your own. No window opens, so the same commands run on a server or in a test.

*Em português: [Aprender uma MTheory a partir de dados, do começo ao fim, sem janela](../pt/mebn-learning-sem-janela.md).*

The learner is `mebn-learning`, a Python package in the UnBBayes repository. UnBBayes does the parts that need an
MTheory: drawing the data, saving the learned MTheory, building the situation-specific Bayesian network (SSBN) for a
question, and answering it.

## What you need

- A clone of the UnBBayes repository at this release's tag (the command is below), and [uv](https://docs.astral.sh/uv/), which installs the package and its
  Python on the first command.
- Java 21 on the PATH, for the UnBBayes side: the version UnBBayes is built and tested with ([Install](../get-started/install.md#1-install-java)).
- The network once, to fetch the UnBBayes side.

Clone the release's tag, not `main`: `setup-java` downloads the jar of the version in your clone, and only released
versions have one. Git's note about a "detached HEAD" is normal.

```sh
git clone --depth 1 --branch mebn-learning-v0.4.0 https://github.com/UnBBayes/unbbayes.git
cd unbbayes
```

Run every command from the learner's folder, `python/mebn-learning/`. Fetch the UnBBayes side once: it downloads one
jar with the released UnBBayes core and MEBN plug-in, checks its SHA-256 and keeps it in your user cache.

```sh
cd python/mebn-learning
uv run mebn-learning setup-java
```

## Before the run: see what there is to learn

`describe` reads the MTheory and the population, and says what a run could learn from them. It takes a moment, needs no Java and writes nothing:

```sh
uv run mebn-learning describe ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json
```

```text title="Output"
7 attributes to learn.
The model has 8 arcs, and the learner can express 6 of them.
  Not MTI(rpt, t) <- Speed(obj, t): tied along 2 chains at once, of [2, 3] steps; a relation given as data excludes what the short path also reaches (A3)
  Not Speed(obj, t) <- Speed(obj, tPrev): on its own instances (A2)
Region: 10, which gives 10 rows
Object: 60, which gives 60 + 120 rows
Report: 60, which gives 60 + 120 rows
TimeStep: 2, which gives 2 rows
```

So two of the original's eight arcs can't be found, however much data there is: the learner has no way to express them. The report in step 3 compares the
other six. The rows are those of the tables that the run will draw. [e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/e2e.md#before-a-run) explains each reason.

## 1. Run the cycle

The MTheory is *Vehicle Identification*, which ships with the MEBN plug-in: regions have a terrain type and a
weather, objects in a region have an object type, and reports about an object say what a sensor saw. The
population file names 10 regions, 60 objects, 60 reports and 2 time steps, and says where each object is and what
each report is about. The seed fixes every random draw.

```sh
uv run mebn-learning e2e --mtheory ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json --seed 7 --out vi-run
```

```text title="Output"
wrote vi-run/report.md: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), 5 questions (0 failed)
```

It takes about 20 seconds. Most of it is the questions of the report, each asked of both MTheories by its own Java
process. Run it again with the same seed into another folder and every file is the same,
byte for byte, except `cost.json`, `events.jsonl` and `logs/`, which hold the times.

**Did it stop before the end?** After Ctrl+C, a crash or a restart, give the same command again with `--continue`:

```sh
uv run mebn-learning e2e --mtheory ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json --seed 7 --out vi-run --continue
```

It keeps the steps that were finished and goes on from there, and the results are the same as without the stop. The inputs, the seed and the options have to
be the same, otherwise it says what differs and stops ([e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/e2e.md#going-on-after-a-stop)).

## 2. What it made

| step | what it did | where |
|---|---|---|
| copy | copied the MTheory you gave | `original.ubf`, `.owl`, `.plm` |
| sample | grounded the MTheory for the population and drew one world: 620 ground nodes, 440 of them drawn | `data/` |
| import, learn | read the tables and learned an MTheory from them | `learned/theory.json`, `learned/report.md` |
| export | saved it as an MTheory the editor opens | `learned/learned.ubf`, `learned/export-report.json` |
| record | matched the learned names to the original's and chose the questions | `mapping.json`, `queries.json`, `run.json` |
| compare | compared the two MTheories | `report.md`, `report.json` |

The learner names each learned node after its table and column, so the original's `TerrainType` is
`Region.TerrainType` in the learned MTheory; `mapping.json` holds that dictionary. `cost.json` has each step's time
and memory.

## 3. Read the report

`vi-run/report.md` has three parts. The numbers below are from the run above; the questions were answered by UnBBayes
core 4.50.0 with the MEBN plug-in 1.25.0, by exact inference on the junction tree.

**(a) Structure.** Each arc of the original is found, missing, or reached by another path; arcs the learner added
are listed too:

| child | parent | status |
|---|---|---|
| GISReport | TerrainType | in both |
| ImageTypeReport | ObjectType | in both |
| Speed | ObjectType | in both |
| ObjectType | TerrainType | another path (2 steps in the learned MTheory, 1 in the original) |
| ImageTypeReport | Weather | missing |
| Speed | TerrainType | missing |
| MTI | ObjectType | added |
| Weather | TerrainType | added |

The repair effort is 5 slots against 6 for starting from nothing.

**(b) Parameters.** For each attribute, how far the learned probabilities are from the original's for every
ground node of the sample, as total variation (TV, 0 is equal, 1 is as far apart as possible):

| attribute | ground nodes | mean TV |
|---|---|---|
| Weather | 10 | 0.2216 |
| TerrainType | 10 | 0.1667 |
| ImageTypeReport | 60 | 0.1159 |
| ObjectType | 60 | 0.0918 |
| GISReport | 60 | 0.0444 |

`MTI` and `Speed` have two arguments (an object and a time step), and this part covers only nodes with one.

**(c) Questions.** Each question is asked of both MTheories on the sampled population, with no findings. Both get the
links between the rows, such as which region an object is in. The facts in
`VehicleIdentification.plm`, the example's own knowledge base, are not used: the data weren't sampled from them.

| question | original | learned | TV |
|---|---|---|---|
| TerrainType(r1): OffRoad, Road, VeryRough | 0.30, 0.50, 0.20 | 0.21, 0.67, 0.12 | 0.1667 |
| Weather(r1): Clear, Cloudy | 0.75, 0.25 | 0.86, 0.14 | 0.1136 |
| ObjectType(o1): NonVehicle, Tracked, Wheeled | 0.10, 0.45, 0.45 | 0.09, 0.42, 0.49 | 0.0419 |
| GISReport(p1): OffRoad, Road, VeryRough | 0.325, 0.45, 0.225 | 0.24, 0.59, 0.17 | 0.1385 |
| ImageTypeReport(p1): NonVehicle, Tracked, Wheeled | 0.17, 0.40, 0.43 | 0.15, 0.36, 0.48 | 0.0526 |

A question that fails is a row of the report with an error, not a crash. None failed here. The learned numbers come from one world of 60 objects; more data brings them closer.

**Questions of your own, with findings.** `compare` checks every answer, also when many strong findings contradict each other. If it can't check
one, the report says so and gives no answer. In 0.2.0, such a question could get a wrong answer with no error ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)).

## 4. Ask a question of your own

Make a findings file from the learned data, then ask the learned MTheory about region `r1`. The learner calls it
`Regionx0`, the first row of `learned/data/Region.csv`; `mapping.json` lists every entity.

```sh
uv run python -m mebn_learning.roundtrip vi-run/learned/data vi-run/learned/theory.json vi-run/findings.json
uv run mebn-learning query vi-run/learned/learned.ubf vi-run/findings.json --node Region.TerrainType --entity Regionx0 --out vi-run/terrain.json
```

```text title="Output"
wrote vi-run/findings.json (14 queries)
wrote 1 queries to vi-run/terrain.json
```

`terrain.json` gives OffRoad 21.21 %, Road 66.67 %, VeryRough 12.12 %: the learned table of `TerrainType`. Now add
what the data say about the weather (in `r1` it was Clear):

```sh
uv run mebn-learning query vi-run/learned/learned.ubf vi-run/findings.json --node Region.TerrainType --entity Regionx0 --observe Region.Weather --out vi-run/terrain-weather.json
```

```text title="Output"
wrote 1 queries to vi-run/terrain-weather.json
```

Road rises to 75.44 %, and OffRoad and VeryRough fall to 12.28 % each. The learner linked `Weather` to `TerrainType`
(an arc the original doesn't have), so a finding on one moves the other.

**Ask both MTheories the same question.** `ask-both` asks the original and the learned one about any object, region or report, by the original's names:

```sh
uv run mebn-learning ask-both vi-run --node ObjectType --entity o1 --out vi-run/both.json
```

```text title="Output"
ObjectType of o1: 4.2% apart with only the links known, 5.9% apart with 4 values known
```

With only the links known, this is the question about `o1` in step 3. Then both are also told four values that the run drew: the terrain and the weather
of the object's region, and the two things that the report about it says. One is *Tracked*, and both MTheories agree: 98% in the original, 93% in the learned one.
`both.json` has the four values and all the answers ([ask-both.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/ask-both.md)).

The state names in the file are the learned ones (`Region__TerrainType_s0` and so on); `learned/data/labels.json`
gives their original names in the same order.

## 5. Your own MTheory

Give `e2e` another MTheory and a population for it. The population names each entity type's instances and gives
the relations the contexts read; [sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/sampling.md)
has the rules, and [e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/e2e.md) every
option and exit code. Keep the population small at first: the questions ground the whole MTheory on it.

## Next steps

- [A first MEBN model and query](mebn.md): the MEBN editor, to open `original.ubf` and `learned/learned.ubf` side by
  side.
- [A first MEBN query with the API](mebn-api.md#headless-queries-in-a-few-lines): questions from Java, with
  `HeadlessMebn`.
