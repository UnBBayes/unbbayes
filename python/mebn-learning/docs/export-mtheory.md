# Run a learned theory in UnBBayes (`export` and `query`)

`mebn-learning export` turns a learned `theory.json` into an MTheory that UnBBayes opens, and `mebn-learning query` asks it a question
(an SSBN query) and writes the posterior as JSON. Both run the Java module `modules/unbbayes.learning.mebn` (class
`unbbayes.learning.mebn.Main`) through `java -cp`; the learner itself stays pure Python. No window opens. (0.2.0, #1756.)

## First use

Run from `python/mebn-learning/` (the learner's folder; `uv` creates its environment on the first command). You need a JDK or JRE of Java 8 or
later on the PATH for the Java side, and the network once, for step 2.

1. Learn a theory. For an export that is exact, limit the aggregators to the ones the stock editor can write (see the limits below). This
   writes `examples/example/learned/theory.json`:

   ```bash
   uv run mebn-learning learn examples/example --aggregators VALUE,ANY
   ```

2. Fetch the Java side once. This downloads the release's bridge jar (`mebn-learning-bridge-<version>.jar`, about 35 MB: the export and query
   code, the released UnBBayes core and the released MEBN plug-in in one file), checks it against its published `sha256` and keeps it in your
   user cache (`~/Library/Caches/mebn-learning` on macOS, `$XDG_CACHE_HOME` or `~/.cache/mebn-learning` on Linux, `%LOCALAPPDATA%` on Windows;
   `$MEBN_LEARNING_CACHE` moves it). There is no Maven step and nothing is built:

   ```bash
   uv run mebn-learning setup-java
   ```

   With `--sha256 HEX`, the jar must have that fingerprint instead of the one published beside it, and a jar already in the cache is checked too.
   `--check` downloads nothing: it says whether the Java side is there, and exits with 1 when it is missing.

3. Make the findings file from the data and the theory, export, then query. The example's first attribute is `A0` and its first entity
   `T0x0`; use the names of your own data:

   ```bash
   uv run python -m mebn_learning.roundtrip examples/example examples/example/learned/theory.json examples/example/learned/findings.json
   uv run mebn-learning export examples/example/learned/theory.json examples/example/learned/example.ubf --report examples/example/learned/export-report.json
   uv run mebn-learning query examples/example/learned/example.ubf examples/example/learned/findings.json --node A0 --entity T0x0 --out examples/example/learned/posteriors.json
   ```

   On the example data the export says `counts: false`: two families (`A10` and `A12`) have entities with more related instances than UnBBayes can
   build a table for, so the theory does not count as exactly run on its own training data. `export-report.json` shows it per family
   (`buildable_on_training_data: false`); this is the size limit described below, and a query on such an entity comes back `built: false`.
   The query above, on `A0`, is built.

   `export` and `query` look for the Java class path in this order: `--classpath`, `$MEBN_LEARNING_CLASSPATH`, then the cached bridge jar of this
   package's own version. `--java` replaces the `java` on the PATH. A theory file can be given instead of the `.ubf`: it is then exported in memory.

   If `setup-java` says the release has no bridge jar (a development checkout, or a version that is not released yet), use the developer route below.

### Developers: build the Java side yourself

For a checkout of the repository (`REPO` is its root, `LEARNER` is `REPO/python/mebn-learning`), with a JDK 21 (it builds the code, which targets
Java 8). In `REPO`, build the module and put its classes and the UnBBayes core with its dependencies on the class path:

```bash
mvn -q -DskipTests install
mvn -q -f modules/pom.xml -pl unbbayes.learning.mebn -am -DskipTests install
mvn -q -f modules/pom.xml -pl unbbayes.learning.mebn dependency:build-classpath -Dmdep.outputFile=mebn-cp.txt
export MEBN_LEARNING_CLASSPATH="$PWD/modules/unbbayes.learning.mebn/target/classes:$(cat modules/unbbayes.learning.mebn/mebn-cp.txt)"
```

Or build the bridge jar the release ships, from the same released assets (the core 4.53.0's zip from the release v4.53.0 and the MEBN plug-in 1.26.0's zip from
the release mebn-v1.26.0, each checked against its release's `SHA256SUMS.txt`), without Maven. In `LEARNER`:

```bash
uv run python bridge/build_bridge.py --version 0.2.0 --out /tmp/bridge
uv run mebn-learning export theory.json out.ubf --classpath /tmp/bridge/mebn-learning-bridge-0.2.0.jar
```

The release workflow (`.github/workflows/mebn-learning-bridge.yml`) does this at the tag, runs the first-use flow on the result and attaches the jar and its
`.sha256` to the GitHub release.

The exit codes are 0 (done), 1 (failed, the message is on stderr), 2 (a mistake in the command line) and 130 (stopped with Ctrl+C or SIGTERM,
which stops the Java they started too; a file that Java was writing can be incomplete). `--help` of either
command lists its options.

## How names are written

UnBBayes' table compiler accepts only letters, digits and underscores in a node name. `mebn-learning import` names
templates and relations after their table and column, `Table.Column`, so the exporter writes every name as an
identifier (#2700):
- each dot becomes two underscores (`Object.ObjectType` is written `Object__ObjectType`, and its states
  `Object__ObjectType_s0`, ...);
- any other character that is not an ASCII letter, digit or underscore becomes one underscore. A character is a Unicode code point, so an emoji gives one underscore and a combining accent gives its own (#2709);
- a name that doesn't start with a letter gets the prefix `x`.

A name that is already valid, such as a generated data set's `A0`, `T0` or `f0`, is kept unchanged.

Only the names change, in their places: the entity types, relations and templates where the theory's schema, families,
arcs and features give them (#2711). Any other string is kept even when it is spelled like a name, and so is every data
value: an entity instance named `Region.TerrainType` in a findings file stays `Region.TerrainType`.

- **The export report keeps the learner's names.** Its `names` object maps each name the exporter changed to the
  identifier it wrote. A theory whose names are all valid has no `names`.
- **Two names that would get the same identifier are refused**, for example `T.a` and `T__a`. The message names both.
- **`query` and the findings file take either form**: the learner's names (`--node Object.ObjectType`, `--observe`, the
  findings file's keys) or the written ones. The rule leaves an identifier unchanged.
- **Other UnBBayes tools read the MTheory itself**, so they see the written names. `mebn-learning compare` translates
  its questions to them for you (`mebn_learning.mtheory.identifier` is the same rule in Python).

### The states: the words of your data

Without more options, state k of a node is `<node>_s<k>`. With the data folder that the theory was learned from, `export` names the states
after its values (#3013), so that you recognise your data in the MEBN editor: `Tracked`, not `Object__ObjectType_s1`.

```bash
uv run mebn-learning export RUN/theory.json RUN/model.ubf --data RUN/data --mapping RUN/mapping.json
```

An MTheory can't hold every value as it is. A table script reads a state name as ASCII letters, digits and underscores, and doesn't tell
upper from lower case. So:

| The value | Its name | Why |
|---|---|---|
| `Tracked` | `Tracked` | already a name |
| `São Paulo` | `Sao_Paulo` | accents go; what is not a letter or a digit becomes one underscore |
| `3`, `-2.5` | `value_3`, `minus_2_5` | a name starts with a letter |
| `(5, 12]` | `above_5_up_to_12` | a group of numbers, in words |
| `max`, `true`, or a name used elsewhere in the model | `value_max`, `value_true` | the script, the file format or the model uses the word |
| `Unknown`, `Type`, `Symbol` and some 40 more | `value_Unknown`, `value_Type` | PowerLoom, the part of UnBBayes that holds what is known, has the word for itself |
| `inactive` | `Inactive` | the released MEBN plug-ins, up to 1.23.1, take a small `i` at the start of an entry for an `if` |
| `yes` and `YES` in one column | `yes` and `value_YES` | two states never get the same name |
| `other` or `missing` in your data, beside the state that the learner added | `value_other`, `value_missing` | the learner's own state keeps the plain word |
| `東京` | `state_2` | nothing is left of it; the number is its place in the column, from 1 |

Two columns can share a state name. No value gets into a table script in any other way.

- **`mapping.json`** has the way back: for each column, how its node is written, and for each state, in the learner's order, its name in the
  MTheory (`written`) and the value in your data (`value`).

  ```json
  {"schema": "mebn-learning-mapping/1", "entity_types": {"Object": "Object"}, "relations": {"Object.Location": "Object__Location"},
   "attributes": {"Object.ObjectType": {"written": "Object__ObjectType",
                                        "states": [{"written": "NonVehicle", "value": "NonVehicle"}, {"written": "Tracked", "value": "Tracked"}]}}}
  ```

  With the data folder of `check-data`, the state *other* also has `merged`: how many of your values became *other*, in how many rows, and
  the 100 most frequent of them, the most frequent first. A value of yours that is called *other* has none.

  ```json
  {"written": "other", "value": "other", "merged": {"different": 4, "rows": 31, "values": ["SEA", "SFO", "JFK", "DEN"]}}
  ```

  A data folder of `import` doesn't say which values these were, so `merged` isn't there.

- **`query MODEL.ubf --mapping mapping.json`** answers with the names and, in `values`, with your own words. A findings file gives a state by
  its number, and the MTheory alone doesn't say which state that is. So without the mapping, `--observe` is an error on such a file, not a guess.
- **`ask`** needs none of this: its answers always have your own words.
- **The answers are the same** as with the numbered states.
- **`e2e` and the evaluation** keep the numbered states.

### Columns of numbers

A column of numbers is learned as [up to three groups](own-data.md#how-columns-are-treated-and-their-order). With the data folder of
`check-data`, and so in `learn-data`, the model has two nodes for it:

- **The number,** such as `planes__seats`, with the table that was learned. Its groups are the ranges of that table:
  `bins { -inf..141: 0.31, 141..180: 0.36, 180..inf: 0.33 }`. In UnBBayes you can enter the number itself, such as 149.
- **Its group,** `planes__seats_group`, with the states `up_to_140`, `above_140_up_to_179` and `above_179`. It follows from the number. All
  other tables read it, so they stay as they were learned. If you know the group and not the number, enter it here.

What to know:

- **The answers are those of the groups.** Where a number lies in its group changes nothing, because the learner looked only at groups. So the model
  gives no mean of the number: its outer ranges are open, and a number beyond everything in your data is in the last group.
- **A group begins just above its limit.** A number that is exactly on a limit is in the lower group, so whole numbers up to 140 give a range that
  begins at 141. For other numbers it is the limit rounded up to six digits (more if one of your numbers lies in between), because the exact limit
  can be a number of your tables, and `learned/` has none. The editor and [`ask`](ask.md) give the same
  answers, except for a new number in that small gap: `ask` knows the exact limit and puts it into the upper group.
- **A column with empty cells keeps only its groups,** as states: *missing* is a state there, and no number stands for it. The export report names these columns.
- **With a data folder of `import`,** all columns of numbers keep only their groups, as before 0.5.0.
- **In `mapping.json`** such a column has `number`: its `group` node, and whether its numbers are `whole`. The export report has both nodes in `numbers`.

For the Java command, `--numbers` gives the file with the limits, `groups.json`.

## The findings file

`findings.json` is what `python -m mebn_learning.roundtrip DATA THEORY OUT.json` writes: `entities` (type to names), `relations`
(foreign key to pairs), `subclasses` (flag per entity) and `states` (the observed state of every attribute and entity). `query` puts in
the entities, relations and subclass flags, and the states of the attributes named in `--observe`; the others are what the
theory infers. A state that is `null` isn't known: that entity gets no finding (#3015).

For a [column of numbers](#columns-of-numbers), the file can give the numbers themselves in `numbers`: the column, and a number or `null` for each entity.
They then count, and not the states of that column. `query` answers with the groups.

To ask about one row of your own tables you need no findings file: `mebn-learning ask` writes it, with only the rows that matter.
See [ask.md](ask.md).

`posteriors.json` has one record per `--node`/`--entity` pair: the node, the entity, `states`, `probabilities`, `built` and
`warnings`. A query whose network UnBBayes cannot build has `built: false`, the reason, and a `code`:
`TOO_LARGE` when the network doesn't fit, else `NOT_BUILT`. It is not an error.
Findings that have probability zero under the model are an error: there is no posterior, so `query` names the findings, writes no file and
exits 1. Findings that are only very improbable, even too improbable for UnBBayes' single-precision tables, are answered in double
precision, and `warnings` says so (#2712). If that pass can't run, the query fails with exit 1,
and the error says why and what to do.
`states` and `probabilities` are in the learner's order, state k first: UnBBayes lists a node's states sorted by name (`A_s10` before `A_s2`), and the exporter and `query` read a state by its name, never by its position in that list (#2182).

## Limits (read these first)

* **`MODE` and noisy-or families are not exported by default.** `MODE` can be written exactly since MEBN 1.25.0, as a node of its own whose table grows with
  every related instance: the Java side does it with `--mode-as helper`, and `learn-data` uses that where the table is small enough. `export` and `query` here don't have the option. The exporter does not yet write the noisy-or. A theory with such a family is exported with `approximated: true`, the family
  is listed in the export report, and the theory does not count as "a learned theory runs in UnBBayes". Learn with `--aggregators VALUE,ANY` (`docs/aggregators.md`) and every family exports exactly.
* **UnBBayes tabulates a node over all its parent instances.** A node with c related instances of an r-state parent has r^c
  columns, and the time of a query doubles with every instance at r = 2 (measured: 24 instances in 117 s; `docs/scaling-related-instances.md`).
  The export report states per family the largest number of related instances on the training data and the size of its table
  (`table_cells_log2`, `buildable_on_training_data`); a query whose table is above the exporter's guard of about 2^20 cells (a policy: the
  engine builds bigger ones, slowly) comes back `built: false` with its size, never a match. `export --any-as chain` writes an `ANY` over
  such a slot as a chain of two-parent nodes (500 instances in 2.4 s), but UnBBayes' pruning then does not finish, so a query on it must
  run with pruning off (`query` does so by itself): see the same page.
* **A query too large for exact inference can be answered by sampling (UnBBayes, not `mebn-learning query`).** When a query's junction tree does not fit in memory, exact inference cannot answer it (on the H9 development worlds at the merged harness, 7996f19cc, the largest clique of any query is 262,144 cells, and 4,194,304 on sizing seeds 22 to 41, so those fit; the limit is for larger worlds). Open the exported MTheory in UnBBayes, click **Open MEBN Options**, choose **Grounded Gibbs Sampling** in the tab **SSBN Algorithm** (it needs three plug-ins: MEBN Gibbs, Gibbs sampling and Monte Carlo sampling, see [Install the MEBN plug-in](../../../docs/tutorials/mebn.md#install-the-mebn-plug-in)), and run the query. The answer is an estimate, not exact: **check its warnings**. A run with no warning is within about 2 percentage points of the exact value on the tutorial's examples; a warning gives the largest R-hat and the standard error, and then the probabilities may be off by more. `mebn-learning query` has no sampling option and stays exact. Step by step: [tutorial, MEBN step 6](../../../docs/tutorials/mebn.md#6-another-ssbn-algorithm-gibbs-sampling).
* **Known issue (0.2.0, #2078): a query on an entity whose subclass is unobserved gets the family's default distribution.**
  The learner treats subclass membership as given (observed data, like the relations), not as something to infer, so with a gate
  written as a context node (`gate_as: context_node`, the default) UnBBayes cannot prove the context and silently uses the
  gate-false (default) row; the subclass is not marginalised over. The answer looks like a real posterior but is the
  default row. Workaround: observe the subclass - give a subclass finding for every queried entity in the findings file, as
  `roundtrip` does from the data. `query` warns about each entity whose subclass is not observed. `--gate-as input_node` writes
  the gate as an input node, which marginalises an unobserved subclass; it does not work for a family whose first feature is `ANY`.
  The real fix is [#2077](https://github.com/UnBBayes/unbbayes/issues/2077).
* **`ANY` over the children of a hub is written as shared count nodes** (R28, #2175; the default, `--any-as hub`). A feature whose path goes
  up one foreign key and comes down another to the same hub type (the other children of my parent), or comes down one foreign key from
  the entity (my children), is not written as a helper that reads every child. It reads a **hub count**: a node on the hub with three
  states, zero, one or many children in the state, fed by a Boolean **indicator** of each child ("the attribute is in the state"), and,
  when the entity is itself one of the children of its hub, an **own-in** node (true when the entity is in the group and in the state).
  The feature is true when the count is many, or one and the entity is not that one. The count is capped at two, which is exact for "any"
  and for "any other", so nothing is approximated. The nodes are shared by key (hub type, relation of the children, attribute, state), so
  features of several families that ask the same question read one count; this is what keeps the cliques small, because the helpers that
  overlap on the same siblings no longer meet in one clique (measured offline on the 17 heaviest development queries of H9: the largest
  clique falls from 143 to 1,162 million cells to at most 2 million, with the posteriors within 2e-07 of the learner's). The hub count has
  3 x 2^c cells for c children of one hub, so the 2^20 guard applies at about 18 children per hub (`table_cells_log2` and
  `hub_count_table_cells_log2` in the report); above it the family is `buildable_on_training_data: false`, never approximated. Longer
  paths, forward-only paths, `VALUE` and noisy-or features keep the direct form below. The report lists each hub feature under `hub_counts`
  (family, feature, shape, the three nodes), and `--any-as parents` writes the direct form for a comparison.
* **`ANY` over a to-many slot is a helper node** (#1756, slice 7). The exporter writes each such feature as a Boolean resident node of its
  own (`<family>_any<j>`), deterministic (true when some related instance is in the state, false otherwise), with `false` as its default
  distribution, so an entity with no related instance reads `false` as the learner does, and the family keeps its other parents (gate,
  second feature). The export report lists each helper as "added by the exporter, deterministic, not learned". `query` reports the nodes
  UnBBayes built from a default distribution because a path context failed in `context_failures`; for a helper this is expected at c = 0.
  Before this fix such an entity got the family's last row, silently (a wrong answer); do not use an export made before it.
* **A second feature on the same attribute is read through a copy node** (#2086). When two features of one family read the same parent
  attribute (for example by two paths that can end at the same entity), the exporter writes the second as a deterministic copy
  resident node `<family>_v<j>` (the parent's state, reached by that path) and the family reads the copy. With two inputs of the same node
  UnBBayes' CPT compiler gives a wrong row when both reach the same unobserved parent instance (engine bug, filed on the MEBN team: the
  exported script is right, the compiled table has `[0.5, 0.5]` where the learner has `[0.9, 0.1]`). The copy is listed in the export
  report as "added by the exporter, deterministic, not learned" and adds one node per entity. Cost, measured on the h9-01 case with the structure (`SameParentCaseTest`): the one affected query went from 9 to 11 SSBN nodes and 4 to 6 cliques, the largest clique stayed at 729 cells. It is the default export, behind no option (the plain export gives a wrong answer without saying so). Why: UnBBayes issue [#2086](https://github.com/UnBBayes/unbbayes/issues/2086); the copy comes out once the engine is fixed and released.
* **A missing relation means that nobody knows the link** (#2118, #4173). UnBBayes then counts every entity that it could be, each as much as it explains the
  other findings. This is so for a value of the linked entity, for one two relations away, and for `ANY` and `MODE` over its rows. `query` warns about each
  relation of an entity that has no finding. If you know the link, add its finding, as `roundtrip` does.
  * **It doesn't mean that there is no link.** The learner never saw an entity without one: a data set with a null foreign key is rejected by the loader, and the
    relational importer skips such a relation. So the model has no answer for such an entity.
  * **The entities count with the same chance,** apart from the findings. The learner doesn't learn how likely each one is.
  * **With many entities or many unknown links,** the network can get too large. MEBN then stops and says so, or it leaves the unknown links out, and `query`
    says that the answer can be wrong.
  * **A file from an earlier version** gives the same answers when it is asked with MEBN 1.26.0 or later. Version 0.4.0 wrote the condition of an `ANY` twice (#4050), so
    that a missing relation counted as no related rows in earlier versions of MEBN. Now it is written once.
* The subclass share written for each gate comes from `theory.json` (`subclass_shares`); without it the exporter assumes 0.5 and says so.
* **A variable that depends on the step before** isn't exported. Which ways of writing one UnBBayes answers correctly was tested by hand: see
  [step-before.md](step-before.md).
