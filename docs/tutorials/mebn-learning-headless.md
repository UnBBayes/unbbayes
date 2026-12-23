# Learn an MTheory from data, end to end, without a window

<!-- DRAFT for #2583 (E4, headless half). Merges only after E1 (#2580), with every command re-run on main.
     TODO(E1): rebuild around `mebn-learning e2e --mtheory examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population modules/unbbayes.learning.mebn/samples/vehicle-identification.population.json --seed 7 --out DIR` (E1's known-answer run); quote that run's output; never hard-code learned node names (#2700 renames them). -->

This tutorial runs the whole MEBN learning cycle from a terminal: it makes data whose true model is known, learns an
MTheory from the data, saves it as a file the MEBN editor opens, asks it a question, and compares what was learned
with the true model. No window opens, so the same commands run on a server or in a test.

*Em português: [Aprender uma MTheory a partir de dados, do começo ao fim, sem janela](../pt/aprendizagem-mebn-sem-janela.md).*

The learner is `mebn-learning`, a Python package in the UnBBayes repository. UnBBayes does the parts that need
an MTheory: saving it, building the situation-specific Bayesian network (SSBN) for a question, and answering it.

## What you need

- A clone of the UnBBayes repository, and [uv](https://docs.astral.sh/uv/), which installs the package and
  its Python on the first command.
- Java 8 or later on the PATH, for the UnBBayes side.
- The network once, to fetch the UnBBayes side in step 3.

Run every command from the learner's folder, `python/mebn-learning/`:

```sh
cd python/mebn-learning
```

## 1. Make data with a known answer

<!-- TODO(E1): the cycle starts from an MTheory and a population (SampleTables, #1911). Until E1 lands, this
     draft uses the planted-theory generator, which already writes the true model next to the data. -->

`generate` draws a relational data set from a planted theory and writes the theory it used, `truth.json`, next to
the tables. The seed is required, so the same command gives the same data on every machine:

```sh
uv run mebn-learning generate runs/first --seed 1234 --config G-main --root-entities 10
```

```text title="Output"
wrote G-main (seed 1234) data, truth.json to runs/first
```

The folder has one CSV table per entity type (`T0.csv` to `T3.csv`), `schema.json` with the types, their
attributes and the relations between them, and `truth.json`.

## 2. Learn the MTheory

```sh
uv run mebn-learning learn runs/first --aggregators VALUE,ANY
```

```text title="Output"
wrote runs/first/learned/theory.json and runs/first/learned/report.md
```

`theory.json` holds, for every attribute, the most probable parents, how sure the learner is of each arc, and the
fitted probability table. `report.md` is the same for a person. `--aggregators VALUE,ANY` keeps to the
aggregators the MEBN editor can write, so the next step saves the theory exactly.

## 3. Save it as an MTheory

Fetch the UnBBayes side once. It downloads one jar with the export and query code, the released UnBBayes core
and the released MEBN plug-in, checks its SHA-256 and keeps it in your user cache:

```sh
uv run mebn-learning setup-java
```

<!-- TODO(release): setup-java answers HTTP 404 until the package's release publishes its bridge jar. Paste its
     output here from the release install. -->

Then make the findings file from the data, and export:

```sh
uv run python -m mebn_learning.roundtrip runs/first runs/first/learned/theory.json runs/first/learned/findings.json
uv run mebn-learning export runs/first/learned/theory.json runs/first/learned/learned.ubf --report runs/first/learned/export-report.json
```

```text title="Output"
wrote runs/first/learned/findings.json (26 queries)
exported 13 families to runs/first/learned/learned.ubf; every family exact
```

*Every family exact* means each learned table went into the MTheory unchanged. `export-report.json` says so
family by family; on larger data some families have entities with more related instances than UnBBayes can build
a table for, and the report marks them.

`learned.ubf` opens in the MEBN editor like any MTheory: **File > Open**, then pick the file.

## 4. Ask it a question

```sh
uv run mebn-learning query runs/first/learned/learned.ubf runs/first/learned/findings.json --node A0 --entity T0x0 --out runs/first/learned/posteriors.json
```

```text title="Output"
wrote 1 queries to runs/first/learned/posteriors.json
```

UnBBayes built the SSBN for `A0(T0x0)` with the findings of the data and wrote its probabilities:

| state | probability |
|---|---|
| A0_s0 | 12.12 % |
| A0_s1 | 21.21 % |
| A0_s2 | 66.67 % |

These come from UnBBayes' junction tree, in float32. A query whose network is too large for exact inference comes
back with `"built": false` and the reason; with `--root-entities 100` instead of 10, this one does.

## 5. Compare with the true model

<!-- TODO(E1): `mebn-learning compare RUN_DIR` reads E1's run folder (run.json, mapping.json, queries.json,
     data/conditionals.jsonl, learned/data/). Show E1's known-answer run: the structure table (in both,
     reversed, other path, missing, added, repair effort), the parameter distances, and the query rows,
     each number from the run shown, with the core and engine named (R47, #2663). -->

## Next steps

- [A first MEBN model and query](mebn.md): the MEBN editor, for opening `learned.ubf`.
- [A first MEBN query with the API](mebn-api.md#headless-queries-in-a-few-lines): the same kind of query from Java,
  with `HeadlessMebn`.
