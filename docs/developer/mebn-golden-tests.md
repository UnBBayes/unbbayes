# MEBN golden tests

The MEBN plug-in has a golden test for every MEBN example shipped with UnBBayes (issue
[#1771](https://github.com/UnBBayes/unbbayes/issues/1771)). It is the safety net for changes to the MEBN
engine: if a change moves any posterior that a shipped example gives, by more than 1e-6, the build fails.

## What the test does

The tests are in `modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/golden/`.

- `MebnExampleGoldenTest` runs one case per example. A case loads a UBF model (with its PR-OWL 1 ontology) and, when the
  case names one, a PowerLoom knowledge base (`.plm`) with the situation's facts. It asks a fixed set of questions through
  the headless API (`HeadlessMebn`), one SSBN per question, with the example's own findings. For each question it
  compares the answer with the committed expected file: the same SSBN size, the same states, the same posteriors within
  1e-6 (see [How answers are compared](#how-answers-are-compared)). A question the engine cannot answer today must fail
  with the same error code.
- `MebnExampleListTest` makes the test list the example list. It scans the example folders for `.ubf` and `.plm` files.
  Each one must be the model or knowledge base of a case, or be excluded with a reason and the issue that will give it a
  test. A new example with neither fails the build. It also checks that every case has its expected file.

The questions are derived from the model, so nobody picks them by hand. For each resident node, in the file's order,
the test takes the first two argument tuples over the model's entities in alphabetical order, up to 40 questions per
case. A case can change those limits with `perNode` and `maxQueries`.

A case can also set `maxCells`, a cell cap. A question whose SSBN would need a table or a clique with more cells than that
is answered with the error code `CELL_CAP_EXCEEDED`, within milliseconds, instead of being built. That is how the tests
cover a situation that is too large for exact inference: the expected file records which questions it refuses
([#2477](https://github.com/UnBBayes/unbbayes/issues/2477)).

The same run checks the **LPD tables** ([#2012](https://github.com/UnBBayes/unbbayes/issues/2012)). Every SSBN a
question builds gives the table the LPD compiler filled for each of its nodes. A case keeps each distinct table once, keyed
by its variables (the node, then its parents), with the table's SHA-256 (over the variable names and each cell's `Double.doubleToLongBits`, which folds every NaN to one value and keeps `-0.0` apart from `0.0`). The test requires the same tables, each within
1e-12 (the compiler's own float32 cells, so in practice equal), and fails when a table appears or disappears. These tables
are the compatibility contract of the LPD compiler: a change to the script language must leave them as they are. A table
of more than 1,024 cells is stored by its cell count and SHA-256 only, which is an exact comparison and keeps the files at
about 1 MB (all the values would be 150 MB). A stored SHA-256 is computed again from the stored values, so a hand edit is
caught.

- `LpdScriptGoldenTest` covers forms of the LPD language that no shipped example's SSBN uses
  ([#2602](https://github.com/UnBBayes/unbbayes/issues/2602)): `Parent(x,y) = Parent(v,w)`, `CARDINALITY` after `all`, `any`
  and `all` over no matching instance, and others. Each case puts one short script on a node of a small test model and
  compares that node's table with a stored one, with the same rules as the tables above. Its `pins` text says which
  behaviour it holds. A case with an `error` must be refused with that code.

## How answers are compared

Each answer, stored and computed, is divided by its own sum, and then every probability must agree within 1e-6. A separate
check requires each sum to be 1 within 5e-5, so the division cannot hide a wrong sum. `GoldenCompareTest` tests both rules.

The reason is a difference between core versions, not between answers
([#2851](https://github.com/UnBBayes/unbbayes/issues/2851)). Core 4.49.0 rescales a table when its sum is more than 5e-5
from 1; core 4.50.0 does so from 1e-6 ([#2091](https://github.com/UnBBayes/unbbayes/issues/2091)). So an answer whose sum
is 1.0000015 on 4.49.0 sums to 1 on 4.50.0, with the same proportions.

The files were generated on core 4.49.0. The tests run on `main`'s core, and at night also on the released core that MEBN is
released with (`unbbayes.core.release` in its `pom.xml`, 4.53.0 since MEBN 1.26.0). The answers agree. To run the tests on another core that is in your Maven repository, from the root of the repository:

```sh
mvn test -f modules/pom.xml -pl unbbayes.prs.mebn -am -Dtest='*Golden*' -Dsurefire.failIfNoSpecifiedTests=false \
  -Dunbbayes.core.version=4.52.2
```

## The files

`modules/unbbayes.prs.mebn/src/test/resources/golden/`:

- `cases.json`: the folders scanned for examples (`roots`), the `cases`, and the `excluded` files. Paths are relative to
  the repository root.
- `expected/<id>.json`: one file per case, with the questions and the answers.
- `tables/<id>.json`: one file per case, with the LPD tables of its SSBNs, one table per line: `key`, `variables`,
  `cells`, `sha256` and, up to 1,024 cells, `values` (the first variable varies fastest).
- `scripts.json` and `script-tables.json`: the cases of `LpdScriptGoldenTest` and their tables, one per line. To rewrite the
  tables on purpose, run it with `-Dtest=LpdScriptGoldenTest -Dgolden.regenerate=true`, and derive a new case's table by
  hand before you commit it.

A case looks like this:

```json
{"id": "StarTrek-Situation1", "model": "examples/mebn/StarTrek/StarTrek.ubf",
 "kb": "examples/mebn/StarTrek/KnowledgeBase_Situation1.plm", "issues": []}
```

`issues` lists known bugs whose effect the expected numbers carry, such as
[#2419](https://github.com/UnBBayes/unbbayes/issues/2419) (time reversed in the SSBN, fixed since). When such a bug is fixed, the
expected file changes on purpose: regenerate it in the fix's pull request.

## Where the expected numbers come from

The expected files are **regression values**: what the engine answers on the day they were written. They catch any
change, but they do not prove the numbers right. Where a value was derived without UnBBayes, that derivation is its own
test: `VehicleIdentificationByHandTest` (an exact enumeration of one object's SSBN) and the VehicleIdentification and
StarTrek checks of `HeadlessMebnTest`.

## Add a case

1. Add an entry to `cases` in `cases.json`, with a new `id`.
2. Write its expected file (next section), and read it: the answers should make sense for the example.
3. Commit both files.

## Regenerate expected files on purpose

Only when a change is meant to move posteriors (a bug fix, an engine change), or for a new case. In
`modules/unbbayes.prs.mebn`:

```sh
mvn test -Dtest=MebnExampleGoldenTest -Dgolden.regenerate=true
git diff src/test/resources/golden/expected src/test/resources/golden/tables
```

The run rewrites every expected file and every tables file. Read the diff, and say in the pull request which numbers moved and why.

## Learned models

The theories that MEBN Learning learns are held to the same bar ([#1760](https://github.com/UnBBayes/unbbayes/issues/1760)).
`GoldenTheoriesTest`, in `modules/unbbayes.learning.mebn`, exports 20 learned theories (G-main, development seeds 1 to 20,
learned with `VALUE` and `ANY`) to MTheories, loads each with its findings, and asks its queries through the SSBN. Each
posterior must equal the committed one within 1e-6, the tolerance of `MebnExampleGoldenTest` (a test checks that the two
are the same). The files are in `src/test/resources/golden-theories/<theory>/`: `theory.json`, `findings.json` with the
queries, and `golden.json` with the answers. The committed answers are UnBBayes's own; when they were recorded, each
agreed with the learner's own probability within 1e-4 (the round-trip test's tolerance), so they are checked from outside
UnBBayes as well as being regression values.

The same run compares the LPD tables of those SSBNs with `tables.json` beside each theory, exactly (by SHA-256; tables of up to 64
cells also keep their values, to read a difference). They hold the scripts the exporter writes, which no shipped example has
([#2602](https://github.com/UnBBayes/unbbayes/issues/2602)). `HubCountTest` does the same for the shared count nodes of
[#2174](https://github.com/UnBBayes/unbbayes/issues/2174), in `src/test/resources/golden/hub-count-tables.json`.

They run whenever the MEBN golden tests do: the learning module needs the MEBN plug-in, so CI tests it whenever the
plug-in or its golden cases change (`tools/ci/test_select_jobs.py` pins that). To record them again on purpose, in
`modules/unbbayes.learning.mebn`:

```sh
mvn test -Dtest=GoldenTheoriesTest -DargLine=-Dgolden.regenerate=true
```

## Not covered yet

The `excluded` list in `cases.json` says which example files have no golden test yet, and why, with the issue that will give
each one a test:

- PR-OWL 2 examples need the PR-OWL 2 plug-in to load (step 2 of
  [#358](https://github.com/UnBBayes/unbbayes/issues/358)), and examples of other plug-ins (MEDG, soft PR-OWL, noisy-MAX,
  the question generator, POMC) need their own plug-in. Their tests go in those modules:
  [#2476](https://github.com/UnBBayes/unbbayes/issues/2476).
- `Asia/asia3.ubf` does not load ([#2413](https://github.com/UnBBayes/unbbayes/issues/2413)).
- Some cases pin an error on every question: unfinished models (resident nodes that declare no states), a table that
  does not sum to 1, and a situation that leaves a context node unknown
  ([#2549](https://github.com/UnBBayes/unbbayes/issues/2549)). The examples' own
  [README](../../examples/mebn/README.md) lists them and why
  ([#2480](https://github.com/UnBBayes/unbbayes/issues/2480)). They are tested, so a fix shows up as a changed expected
  file; regenerate it in the fix's pull request.
- LahoreBombing 33 and 34 are too large for exact inference with their situation files
  ([#2477](https://github.com/UnBBayes/unbbayes/issues/2477)). `IsAgentOf` reads "any" victim expected at "any" venue, so
  its SSBN node gets every agent and venue pair as a parent: 17 parents and 387,420,489 cells in LahoreBombing33, 14 parents
  and 14,348,907 cells in LahoreBombing34. Their cases set `maxCells` to 10,000,000, so the questions that need that table
  are recorded as `CELL_CAP_EXCEEDED`; the others are answered. LahoreBombing35 and the plug-in's own LahoreBombing answer
  every question.
- Without a case cap, the engine's own table budget applies (1,048,576 cells,
  [#2592](https://github.com/UnBBayes/unbbayes/issues/2592)). `StarTrek_Laxmi` without its situation file asks
  `ItExists(ST0)` and `ItExists(ST1)` for a table of 29,296,875 cells (10 ground parents), so both are recorded as
  `CELL_CAP_EXCEEDED` in about half a second. Before the budget they ran out of memory, after 1 to 10 seconds depending on
  the heap, and were recorded as `SSBN_FAILED` ([#2555](https://github.com/UnBBayes/unbbayes/issues/2555)).

A model with no entities and no situation file gets its own in the case (`"entities": {"Pizza": ["pizza1"]}`), added for
each query only, so its MFrags are still built and compiled.
