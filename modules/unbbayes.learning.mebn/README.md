# unbbayes.learning.mebn (internal, #1756)

Turns a `theory.json` learned by `python/mebn-learning` into an MTheory through the public MEBN API and saves it as UBF. Not shipped
before the 0.2.0 line of `mebn-learning`; it is a reactor module with `maven.deploy.skip`.


The package `unbbayes.learning.mebn.gui` is a JPF plug-in, a **preview** (#2582; the Uber TL's ruling A on #2582): see
[The GUI path](#the-gui-path-tools--mebn-learning) below.

The package `unbbayes.learning.mebn.sample` goes the other way: it samples relational tables from a hand-built MTheory and a population (#1911). See [python/mebn-learning/docs/sampling.md](../../python/mebn-learning/docs/sampling.md).

## What is written

| In `theory.json` | In the MTheory |
|---|---|
| entity type | object entity |
| foreign key `f` | resident node `f(s)` in `f_MFrag`, entity values, no parents |
| attribute without parents | resident node with states `A_s0..`, one table |
| attribute with parents | `A_MFrag`: input node per feature, `equalTo` context nodes along each path step (`not equalTo` when a path returns to the entity's own type), a nested `if any ... have (P = state) [ ... ] else ...` script |
| `VALUE`, `ANY(v)` | exact tables; an `ANY` over the children of a hub (up-down or down path) is written as shared count nodes (an indicator per child, a hub count of zero/one/many per hub type, relation, attribute and state, an own-in node when the entity is one of the children), the default (R28, #2175); `--any-as parents` is the direct form |
| gate | `gate_as: context_node` (default): context node `Sub(t)` (or `not`) in the family's MFrag, the gate-false row is the script's default (last `else`). `gate_as: input_node`: only for an `ANY` first feature, which the first form cannot write: an input node and an `if` branch |
| subclass `Sub` | boolean resident node without parents; its table is `subclass_shares` of `theory.json`, "added by the exporter, not learned" |
| `MODE` | with `--mode-as helper` (#3684) exact: a helper node `<family>_mode<j>` with the parent's states and *none*, whose table in the new table language (LPD 2, so the file needs MEBN 1.25.0) compares the counts. A tie gives the first state in the learner's order, no related instance gives *none*. The table has (states + 1) x states^c cells for c related instances; `mode_table_cells_log2` in the report. By default it is not exported, as the registered studies say |
| `noisy-or`, and `MODE` by default | not exported; listed in `getNotExported()` and in the report as `not_exported` (`approximated: true`) |

`TheoryExporter.getReport()` is the export report (fidelity class, gate route, related instances and table size per family, notes).

## What was found by running it

* **One `+` per expression.** The stock compiler's `expression` and `term` take one `addop` / `mulop`, not a loop: `a + b + c` does not
  parse as a sum of three. Write `((a + b) + c)`. The noisy-or script of the research lead's ruling (`NoisyOrScript`) is written that way, and
  with `MIN`, `MAX` and `CARDINALITY` it matches the learner's `1 - (1 - leak)(1 - q)^c` to 4e-8 for c up to K and saturates beyond (the
  bound `(1 - leak)(1 - q)^K` holds). The static compile passes with an empty `CARDINALITY`.
* **An SSBN has one parent node per related instance**, so an entity with `c` related instances of a parent with `r` states gets a
  table of `states * r^c` cells in an array of floats. UnBBayes tabulates it cell by cell, so the time of a query grows exponentially with c
  (#1759: 24 instances at r = 2, 2^25 cells, in 117 s; the engine did not fail). **2^20 cells is the exporter's own guard** (`CELL_LIMIT_BITS`,
  and `MAX_CELLS` in the round trip), a policy fixed before any run (the research lead's ruling, R3), not a limit of the engine. An earlier
  version of this page said UnBBayes cannot build such a table ("`ArrayIndexOutOfBounds`" above 2^20 cells): that was wrong as written; I
  did not observe it at that size, and the #1759 runs built 2^25. `Main` turns an `OutOfMemory`, `NegativeArraySize` or `ArrayIndexOutOfBounds`
  error of a query, and the core's `TableTooLargeException` for a table above 2^31 cells (#2244), into `built: false`. Which of them a network
  too large to build gives depends on the heap: with a small one (CI's runners) an earlier table runs out of memory; with a large one (a 32 GB
  default heap) it fits and a later table passes 2^31 cells (#2471, tested by `MainTest`). The report says, per family,
  the table size on the training data's largest count, and a theory `counts` only when every table is within the guard there. On generated data with
  fan-in 3 and 6 root entities some entities already need 2^22 to 2^74 cells.
  A round-trip query over the guard is listed (node, c, cells) and is neither a match nor an export failure. In `world-big` 3 of 252 queries are over
  it; every family of the five other worlds is checked on a built query, and a to-many family on one with c of at least 2. The engine's chain option
  (`setToLimitQuantityOfParentsInstances`, #1218) is refused for an exported attribute (its states are `A_s0`, `A_s1`, never `true`/`false`); it is used
  by the `ANY` helper with `--any-as chain` (below), which builds those 3 queries.
  Since MEBN 1.24.0 the engine builds such chains itself where a table is over its budget and the script's arms are all over the same
  variables (#2593), so the `world-big` query of `MainTest` is answered without `--any-as chain` too. `-Dunbbayes.mebn.countingChains=off` turns this off.
  **For users:** a node with c related instances of an r-state parent needs states x r^c cells and exponential time. Real data with dozens of
  related instances will hit this; `export --any-as chain` writes an `ANY` over such a slot as a chain of two-parent nodes (checked on c = 0 to 500 with one feature, and with a gate and a second feature at c = 0 to 2; 500 instances in 2.4 s),
  but UnBBayes' pruning of the SSBN then does not finish, so a query must run with pruning off (`query` does so by itself; in the editor switch pruning
  off in the algorithm options). See `python/mebn-learning/docs/scaling-related-instances.md`.
* **A native gate (context node) with the subclass not observed** does not marginalise: UnBBayes cannot prove the context and silently uses the
  gate-false row. `RoundTrip.query` warns about every such entity, and `getExportNotes()` says so. The input-node form marginalises.
* The editor needs `pr-owl/pr-owl1-base.owl` on the class path and a canonical file path for UBF (#1996).

## Command line

`unbbayes.learning.mebn.Main` has `export THEORY.json OUT.ubf [--name] [--report] [--gate-as]` and `query MODEL FINDINGS.json --node N --entity E ... --out POSTERIORS.json`
(`--help`; exit 0 done, 1 failed, 2 usage; errors on stderr). The Python `mebn-learning export` and `query` call it through `java -cp`; the first-use page and the limits
are in `python/mebn-learning/docs/export-mtheory.md`. The module stays on the public MEBN API (no core class is changed, #1720).

## Tests

`RoundTripTest` exports the five worlds of `src/test/resources/roundtrip` (made by `python/mebn-learning/tests/make_roundtrip_fixtures.py`, learned
with `--aggregators VALUE,ANY` so every family is exact), loads the data as findings and queries a sample of entities through a real SSBN
against the learner's own row (tolerance 1e-4; measured worst difference below 1e-7). `GatedFamilyPosteriorTest` does the same for the two gate routes. `MainTest` runs the command line (exit codes, streams, posteriors through the files).

## The editor opens the exported theories

`RoundTripTest.theFiveWorldsOpenInTheMebnEditor` exports each of the five round-trip worlds (above), saves it as UBF, loads it back and opens it in the
MEBN editor of this UnBBayes. `everyScriptOfTheFiveWorldsCompilesAfterSaveAndLoad` compiles every LPD script of the five, after the save and load.
The editor test also checks that the editor opened the theory that was exported: the same MFrags by name, each with the same number of
resident, input and context nodes and ordinary variables, at the same positions (#2485). It needs a display, so it is skipped where Java runs
headless, as in CI's modules shard. It was last run with a display on macOS on 22 December 2026 (#2485): all 9 `RoundTripTest` tests passed, none
skipped.

**Layout.** The exporter gives every node of an MFrag its own position (#2485): one row per kind of node, from the top, context nodes, ordinary
variables (drawn as their `isA` context), input nodes and resident nodes, one column apart, in the order they were added. Before, every node sat at
(0, 0). `noTwoNodesOfAnMFragShareAPositionAndTheUbfKeepsThem` checks it on the five worlds and that the UBF keeps the positions; it is headless, so
CI runs it. A position is only drawing: no answer of the engine depends on it. The layout is made once, by `export`: a node added to an
MFrag afterwards (in the editor, or by code) stays at (0, 0) until it is moved, and `save` does not lay it out.

`docs/editor-world-a.png` to `docs/editor-world-e.png` show the editor after each world was opened, with the MTheory tree and the graph of the
world's largest MFrag. They are painted with `printAll` by that test when it runs with `-DargLine=-Dmebn.screenshots=<dir>`, never a screen
capture. The editor draws every node as a card of fixed width, so a long name or formula is cut off with "..." (for example `( oT1 = f...`
for a context node, `A11(o...` for a resident node); the MTheory tree beside the graph gives the full names.
The editor case (`theFiveWorldsOpenInTheMebnEditor`) needs a display: it runs on Linux when `DISPLAY` is set, as under the CI shards' `xvfb-run`
(the pom's `display` profile turns `java.awt.headless` off), and skips itself on any Mac, the macOS job included, even with XQuartz's `DISPLAY` (#2738).

## The GUI path: Tools > MEBN Learning...

A **preview** plug-in (#2582, #3017): `plugins/unbbayes.learning.mebn/plugin.xml` adds Tools > "MEBN Learning..." (PT: "Aprendizado MEBN...").
Its zip ships only as an asset of the mebn-learning GitHub release, never on Maven Central. It needs core 4.53.0 or later (but not 5.0) and the
MEBN plug-in 1.26.0 or later.

- `LearningModule` is the inner window of UnBBayes. It proposes the `.ubf` of the topmost MEBN window to a check of the learner. `LearningWindow` has the
  steps and their pages.
- `ProgramLocator` finds the `mebn-learning` program: the one that *Install* saved in the Java preferences first, then `PATH`. If neither has it, the start
  page offers *Install*, or says how to install it by hand.
- `PipelineRun` and `PipelineProcess` run the program (`learn-data` for the user's tables, `e2e` for a check of the learner) as a child process. The command
  is an argument list, never a shell string. Cancel ends the program and every process it started (ProcessHandle on Java 9 or later).
- `RunFolder` knows the files of a run, and `RunFolders` the runs that the start page lists. A run never overwrites another.
- `ResultsView` opens the learned MTheory in the MEBN editor, where it can be queried as usual. `MarkdownHtml` turns a report into HTML.

**With a program older than the window,** *Check the learner* opens the dialog of 0.2.0 (`LearnMTheoryDialog`), since that program can't describe a model
for *Set up*. The dialog had a menu item of its own until 0.3.0. When its run ends, `ResultsView` opens `DIR/original.ubf` and `DIR/learned/learned.ubf` side
by side, with `DIR/report.md` below them.

### The *Quality* page of Tools > MEBN Learning...

The page (#3021) shows a finished `learn-data` run, from the `report.json` in its folder ([format](../../python/mebn-learning/docs/learn-data.md)):

- `HeldOutResults` reads the file. It works out no number, and refuses a format that it doesn't know; the page then says so.
- `QualityWords` makes every sentence in the user's language. `QualityPage` and `QualityExport` (a web page or Markdown) both show these, so they can't differ.
- All `quality.*` texts in `Resources` go through `MessageFormat`: write an apostrophe twice.

`QualityPageTest` holds the page against the program's own `report.md` for five whole runs in `src/test/resources/quality`: the headline, and each column's
label, gain, range and rows. When the report's format or words change, make them again with `mebn-learning learn-data` and copy `report.json` and `report.md`.

### The *Review* page of Tools > MEBN Learning...

It shows what a finished `learn-data` run learned, and what supports each arc (#3022).

- `ReviewModel` joins the arcs of `report.json` with the tables of `learned/theory.json`. It works out no measure, and says so when the two files aren't those of one run.
- `ModelPicture` draws the model. Each table is a box, in layers from left to right. An arc runs only between the layers, or in a lane of its own in a layer that it passes, so it can't
  cross a title or a card. `ReviewPageTest` checks that on three real runs and on 60 random models.
- `ReviewWords` makes every sentence, also those of the list, which has the same arcs for the keyboard and screen readers. `RowsPanel` is a column's whole table.
- `ModelSaver` writes the `.ubf` and the `.owl` that it names. In the MEBN editor the model opens without its file, so *Save* there asks where and the run keeps what it learned.
- **Learning again** without an arc, with another equal path or without a column is a new run, and the old one stays as it is. `ColumnsCard.Again` first says what that means and how long it takes.
  Then the change is one of the choices (`TablesCheck`, `arcs` in [learn-data.md](../../python/mebn-learning/docs/learn-data.md#leaving-out-an-arc-or-choosing-a-path)), and it learns as **Learn** on *Columns* does, so a run over a limit still asks.
- *Columns* lists the changed arcs, each with **Undo**. The program refuses a whole run when a choice is about an arc that it can't find, such as one of a column that isn't learned any more. So
  `TablesCheck.hinders` finds these: they stay in the list with the reason, aren't sent, and are used again when the column, the order or the link is back. `LearnAgainTest` checks this.

The three runs in `src/test/resources/review` come from `mebn-learning learn-data`: a small factory, and the vehicle tables of `python/mebn-learning/docs/evidence/design-0.3.0-pictures`.

### The *Ask* page of Tools > MEBN Learning...

It asks `mebn-learning ask` about one column of one row of the user's tables (#3023; [the command](../../python/mebn-learning/docs/ask.md)).

- `AskTables` reads the run's files: which columns were learned, the keys of the rows, and why a row was left out.
- `AskModel` is the question: the row, the user's changes and the answer. After each change it lists what is known again, and it runs one command at a time.
- `AskCommand` runs the program in the background. The question and its answer are in a folder of `.unbbayes/mebn-learning-questions`, in the user's home. It is deleted at once, because they have values of the user's tables. If UnBBayes is ended by force first, the next start deletes it.
- `AskWords` makes every sentence, on the page and in the copied text. `PageWords` has what it shares with `QualityWords`. `AskPage` only shows them.

The program gives its reasons for no answer as text, and `AskWords` puts those it knows in the user's words. `AskPageTest` holds those patterns against the program's sources, so a
change there fails here.

### The *Review*, *Ask* and *Compare* pages of a check of the learner

They show how a finished `e2e` run differs from the model it started from (#3024), from the `report.json` in its folder
([format](../../python/mebn-learning/docs/comparison-report.md)).

- `CompareResults` reads the file and counts its arcs. Every distance is the program's.
- `EarlierRuns` finds the finished runs that *Set up* lists under *What more data buys*. It compares the copy of the model in each run folder with the model's two files, so a run from before a change of the model isn't there.
- `CompareWords` makes the sentences of *Compare*, on the page (`ComparePage`) and in its export. `PageExport` writes that export and the one of *Quality*.
- `CheckReview` puts each attribute into its table, with `mapping.json`, and each arc into the direction in which the picture has it: a reversed arc goes as in the learned model. Without that
  file, the attributes are in one group.
- `CheckReviewPage` draws them with `ModelPicture`, or lists them. `ModelPicture.Look` has the line and the colour of each result. Arcs of one attribute with different results never share a lane.
  An arc between neighbours in a table goes straight from one to the other, and one from an attribute to itself hangs below it, so the channels between the tables stay clear.
  An arc that can't be learned and has an end without a card is only in the words: at its child, and counted in a note. The legend counts what the picture has.
- `AskBothModel` has the questions of *Ask*: those of the report with its answers, and the user's own. `AskCommand` puts one to both models with `mebn-learning ask-both`
  ([page](../../python/mebn-learning/docs/ask-both.md)), which also chooses the evidence. What the population gives isn't on the list, because the command refuses it. `AskBothWords` makes the
  sentences, and `AskBothPage` shows them.

`src/test/resources/compare` has the report of a real run on the vehicle model with 400 objects, and its mapping without the entities.

Build the zip:

```sh
mvn -f modules/pom.xml -pl unbbayes.learning.mebn -am -DskipTests install
mvn -f modules/unbbayes.learning.mebn/pom.xml org.apache.maven.plugins:maven-assembly-plugin:single
```

Install it by unzipping `target/unbbayes.learning.mebn-<version>-dist.zip` into UnBBayes' `plugins` folder, then
Plugins > Reload Plugins.

`LearnMTheoryTest` tests the logic headless, with a fake `mebn-learning` (`FakeMebnLearning`, started in a child JVM): the form,
the program lookup, the report's HTML, a run that is done, failed or missing a file, a program that can't start, and Cancel
ending the process tree. No window is opened. The pictures of each step come from
`tools/docs-screenshots/MebnLearningCheck.java` (in-process, with the real program), with the plug-ins in `UNBBAYES_HOME`:
`docs/assets/tutorials/mebn-learning-gui/{light,dark}/` (EN) and `mebn-learning-gui-pt/` (PT).
