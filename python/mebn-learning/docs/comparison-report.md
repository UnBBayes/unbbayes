# The comparison report: a learned MTheory against the original (design)

Design note for [#2581](https://github.com/UnBBayes/unbbayes/issues/2581) (E2 of
[#2578](https://github.com/UnBBayes/unbbayes/issues/2578)). It fixes the report's inputs, outputs and schema before any
code is written. The schema was agreed with the headless pipeline, E1
([#2580](https://github.com/UnBBayes/unbbayes/issues/2580)), which writes the run folder and calls the report.

The report compares a learned MTheory with the MTheory its data were sampled from, the *original*:

- **(a) Structure:** MFrags, nodes and arcs added, missing or reversed, and the repair effort of
  [#1912](https://github.com/UnBBayes/unbbayes/issues/1912).
- **(b) Parameters:** a per-node distance between the original's distributions and the learned ones.
- **(c) Queries:** the same questions asked of both models through `HeadlessMebn`, with the differences between the
  posteriors.

It writes JSON and a page a person reads. It is a development tool: no registered hypothesis is tested with it, and a run
on a confirmation seed is not its business.

## The command

```bash
mebn-learning compare RUN_DIR [--classpath CP] [--java JAVA] [--max-cells N] [--timeout-ms N] [--no-queries]
```

The command calls the Python function `mebn_learning.compare.report(run_dir, ...)`. It writes `report.json`,
`report.md` and `cost.json` into `RUN_DIR`. (`report` was already taken: it renders `report.md` from a theory.json.)

- **The Java side** is found as `export` finds it: `--classpath`, else `$MEBN_LEARNING_CLASSPATH`, else the bridge jar
  of `mebn-learning setup-java`.
- **Without a Java side,** or with `--no-queries`, part (c) is left out, and `report.json` says why under
  `queries_not_run`.

**Exit codes:**

| code | when |
|---|---|
| 0 | the report was written, whatever it found |
| 2 | an input is missing or unreadable (the message names the file) |
| 3 | the report could not be written |

A query that fails, on either model, is data: its row records the error, and the exit code stays 0.

## What goes in: the run folder

E1 writes the run folder; the report only reads it.

| file | what | written by |
|---|---|---|
| `run.json` | the run's seed-determined record: seed, population file and its sha256, sizes, the commits of the sampler, learner and engine, the learner's options. **No time or memory** | E1 |
| `cost.json` | E1's times and peak memory per step ([#1841](https://github.com/UnBBayes/unbbayes/issues/1841)) | E1 |
| `original.ubf` (+ `.owl`, `.repository`, optional `original.plm`) | the MTheory the data were sampled from. The `.plm` is not read ([#2886](https://github.com/UnBBayes/unbbayes/issues/2886)) | E1 (a copy) |
| `data/` | the sampled tables in the loader's format ([#1715](https://github.com/UnBBayes/unbbayes/issues/1715)) | E1, from the sampler ([#1911](https://github.com/UnBBayes/unbbayes/issues/1911)) |
| `data/conditionals.jsonl` | per sampled ground node and world: the original's conditional distribution that the sampler drew its value from | the sampler |
| `learned/theory.json`, `learned/learned.ubf`, `learned/export-report.json` | the learner's theory, its export, and the export's fidelity per family | E1 (`learn`, `export`) |
| `learned/data/` | the data folder `learn` read (`schema.json` and one CSV per type, after the import of `data/`): part (b) computes the learned rows on it | E1 (`import`) |
| `mapping.json` | how the learned names map to the original's (below) | E1 |
| `original/theory.json` (optional) | the original as a theory in the learner's language, when it is one (a generated planted theory): structure is then compared exactly | E1 or the test |
| `queries.json` | the questions of part (c) (below) | E1 |

### `mapping.json`

The learner names templates after table columns, so the report needs a dictionary to the original's names. The sampler
writes its tables and columns in the original's names. The learned names (types, templates, relation ids `f0`, ...)
come from the learner's loading of those tables, so E1, which holds both sides, writes the dictionary.

```json
{
  "entity_types": {"T_Vehicle": "Vehicle"},
  "attributes": {"Vehicle.ObjectType": {"resident": "ObjectType", "states": {"0": "NonVehicle", "1": "Tracked", "2": "Wheeled"},
                                        "original_states": ["NonVehicle", "Tracked", "Wheeled"]}},
  "relations": {"f0": {"resident": "Location", "from": "Vehicle", "to": "Region"}},
  "entities": {"Obj1": ["T_Vehicle", 0]}
}
```

- **Relations:** a learned path step (`f0>` forwards, `<f0` backwards) maps to a relation of the original through
  `relations`.
- **States:** `states` maps each learned state index to the original's state name, and `original_states` is the
  original resident's own order, the order of `p` in `conditionals.jsonl` and of the marginals of part (c).
- **Entities:** `entities` maps each entity, in the population's spelling, to its learned type and row in
  `learned/data/`, so part (b) finds the learned row of each ground node.
- **What has no counterpart:** a resident with no counterpart is listed in `report.json` under `unmapped`, never
  dropped. This covers the exporter's helper nodes, such as `A11_v1`, `A5_any0` and the hub counts, which its report
  marks "added by the exporter, deterministic, not learned".

### `data/conditionals.jsonl`

One line per sampled ground node per world:

```json
{"world": 0, "resident": "ObjectType", "arguments": ["Obj1"], "state": "Tracked", "p": [0.1, 0.6, 0.3]}
```

- **The fields:**
  - `world` counts from 0; with one world per run it is always 0.
  - `state` is the drawn state.
  - `p` is the original's distribution given the drawn states of the parents.

  This is what makes part (b) possible without reading the original's local distribution scripts: the sampler
  evaluated them already.
- **Given relations are data, not draws:** they get no line, and part (b) skips them.
- **Where the values come from:**
  - `p` comes from the engine's float32 table, written as the decimal of each float, so the report compares it
    within 1e-6, never exactly.
  - `resident` and `arguments` come from the SSBN's nodes, not from parsing node names.
  - The arguments are in the population's spelling (PowerLoom upper-cases some instance names).

### `queries.json`

```json
{"queries": [
  {"id": "q001", "entities": {"Vehicle": ["Obj1"]},
   "findings": [{"node": "ImageTypeReport", "arguments": ["Rpt1"], "state": "Wheeled"}],
   "question": {"node": "ObjectType", "arguments": ["Obj1"]}}
 ],
 "links": [{"node": "ReportedObject", "arguments": ["Rpt1"], "state": "Obj1"}]}
```

`links` (0.3.0) holds the population's relations, once for all questions. A folder of 0.2.0 doesn't have it.

E1 writes this file; the sampler chooses no query. The questions are in the original's names, in a fixed order. The report translates each one through `mapping.json`
for the learned model. The input is `HeadlessMebnCli`'s, with one question per entry.

## What comes out

### `report.json`

Canonical JSON:
- keys are sorted, and arrays keep the order given here;
- floats are written with `repr` after rounding to 12 significant digits;
- UTF-8, with `\n` line ends.

A seeded run gives the **same bytes**: no time, date, host, path or memory goes into it.

```json
{
  "schema": "mebn-learning/comparison-report/1",
  "run": {"run_json_sha256": "…", "seed": 7342103},
  "inputs_sha256": {"original.ubf": "…", "learned/learned.ubf": "…", "data/": "…", "mapping.json": "…", "queries.json": "…"},
  "unmapped": {"original": [], "learned": ["A5_any0"]},
  "structure": {…},
  "parameters": {…},
  "queries": {…},
  "summary": {"parameters": {"attributes": 5, "not_compared": 2, "tv_mean": 0.04, "tv_worst": 0.072},
              "queries": {"questions": 5, "not_compared": 0, "tv_mean": 0.03, "tv_worst": 0.05}}
}
```

- **`summary`** ([#3012](https://github.com/UnBBayes/unbbayes/issues/3012)) has the two averages that say how close the learned
  model came: of `tv_mean` over the attributes of part (b), and of `tv` over the questions of part (c). Each attribute and
  each question counts once. `tv_worst` is the largest of the same numbers. `not_compared` counts those with no distance,
  such as an attribute with two arguments or a question that failed. With nothing to average, both numbers are `null`.

- **`data/`:** its sha256 is that of the sorted list of `name sha256` lines of its files.
- **Engine:** the record is in `run.json`; the report names the jar it ran under `cost.json` only, because a path is
  not seed-determined.

### (a) `structure`

```json
{
  "mfrags":  {"original": 6, "learned": 9, "only_in_original": ["…"], "only_in_learned": ["…"]},
  "nodes":   {"in_both": ["ObjectType", "…"], "only_in_original": ["…"], "only_in_learned": ["…"]},
  "arcs": [
    {"child": "ObjectType", "parent": "Location", "path": "f0>", "status": "in_both"},
    {"child": "…", "parent": "…", "path": "…", "status": "missing"},
    {"child": "…", "parent": "…", "path": "…", "status": "added"},
    {"child": "…", "parent": "…", "path": "…", "status": "reversed"},
    {"child": "…", "parent": "…", "path": "…", "status": "other_path"}
  ],
  "repair_effort": {"distance": 3, "slot_distance": 3, "gate_distance": 0, "reference_size": 8, "effort_saved": 0.625,
                    "unstated_arcs": 2},
  "coverage": {"stated_arcs": 6, "not_stated": 2, "reasons": {"…": 1}}
}
```

- **Arcs are compared as slots:** a slot is a child, a parent attribute and a path, in the original's names. It is
  `usefulness.Slot`, read through `mapping.json`.
- **The original's side:**
  - It is its *reference inside the language*, read in one of two ways:
    - **`original/theory.json`, when the run folder has one:** the original is itself a theory in the learner's
      language, such as a generated planted theory. It is read exactly, slot by slot, with the paths in relation ids
      (`usefulness.theory_from_families`).
    - **Otherwise:** `coverage.py` reads it from `original.owl` (plan 2.6), and the report turns each stated arc into a
      slot.
  - Coverage records the child, the parent and the number of steps of an arc, but not the relations of its path. So
    on this route a slot's path is compared by its number of steps only, and `other_path` cannot be told from
    `in_both` when the number is the same. The report says which route it used (`"reference": "theory"` or
    `"coverage"`). Comparing exact paths on hand-built models needs coverage to record the chain, which is a later
    change to `coverage.py`.
  - The arcs the language cannot state are counted under `repair_effort.unstated_arcs`, never compared as missing.
    `structure.unstated_arcs` lists them: `child`, `parent`, `arc` (with the arguments, as `Speed(obj, t) <- Speed(obj, tPrev)`),
    `reason`, and the reason's `code`, for a program that chooses its own words (`REASONS` in `coverage.py`). It is empty on the `theory` route.
  - A relation that the population left out was drawn, so it is a column of the data and an attribute in `mapping.json`. It links nothing, and the
    arcs that need it are among the ones that can't be stated. `structure.not_given` names it. [`describe`](e2e.md#before-a-run) says the same before the run.
    See [below](#a-link-that-the-population-left-out) for the questions.
- **The learned side:** `usefulness.theory_from_families` of `learned/theory.json`.
- **Statuses:**
  - `in_both` and `missing` are exact.
  - `added` is a learned slot with no counterpart.
  - `reversed` is a missing slot whose reverse (the child and the parent swapped, the path reversed) was learned.
    Both of the pair are listed once, as one `reversed` row.
  - `other_path` is the same child and parent through another path, which is one correction in the repair effort.
- **Repair effort:** `usefulness.repair_effort(learned, reference, unstated_arcs)`, unchanged.
- **Gates:** compared as `usefulness.Gate`.

### (b) `parameters`

For each attribute in both models, over the ground nodes of the sample:

```json
{"ObjectType": {"ground_nodes": 60, "tv_mean": 0.042, "tv_max": 0.19, "kl_mean": 0.011, "kl_infinite": 0,
                "learned_rows_thin": 3}}
```

- **The original's distribution** is `p` in `data/conditionals.jsonl`.
- **The learned distribution** is the learned table's row for the node's learned parents, as `learn` computes the
  columns (`core.Grounder.column`), on the sampled values.
- **Total variation:** `tv_mean` is its mean over the ground nodes and `tv_max` the largest.
- **KL:** `kl_mean` is the mean KL(original ‖ learned). A learned probability of 0 where the original's is above 0
  is counted in `kl_infinite` and left out of the mean, so the mean stays finite and the count says so.
- **Thin rows:** `learned_rows_thin` counts the ground nodes whose learned row had fewer cases than `--min-support`
  (the learner marks them).

The distance is on the sample's own parent values, so the same table seen through different parents still compares.
A learned node with no counterpart has no row. A family the export did not write exactly (export report fidelity other
than `exact`) is flagged `export_fidelity` in its row.

### (c) `queries`

```json
{"q001": {"states": ["NonVehicle", "Tracked", "Wheeled"],
          "original": {"marginals": [0.0127, 0.9174, 0.0699], "largest_clique_cells": 225},
          "learned":  {"marginals": [0.02, 0.9, 0.08], "largest_clique_cells": 96},
          "max_abs_difference": 0.0174, "tv": 0.0174}}
```

- **Each model:** each question is run on each model through the module's `QueryWorld` in **its own JVM**: one process per
  question and per model, on the call's entities and findings only.
  - `QueryWorld` first removes the entities and findings that the model's file carries, as the sampler does, and a `.plm`
    beside the model is not read. The data were not sampled from those facts, and the learned model doesn't have them
    ([#2886](https://github.com/UnBBayes/unbbayes/issues/2886)).
  - In MEBN 1.22.0 a failed SSBN could break later calls in the same process. MEBN 1.23.0 fixed that
    ([#1771](https://github.com/UnBBayes/unbbayes/issues/1771)).
  - One process per call also keeps one model's memory from counting against the other's.
- **Settings:** `--max-cells` and `--timeout-ms` pass through to `QueryWorld`. 
- **The links (0.3.0, [#3015](https://github.com/UnBBayes/unbbayes/issues/3015)).** When `queries.json` has `links`, both models get them
  with every question. Without them UnBBayes reads each link as unknown and sums over every row it could point to, which answers another
  question and soon doesn't fit in memory.
  - *The original* gets the whole population and all its links.
  - *The learned model* gets the links from the tables it was learned from (`learned/data`), and only the rows that can change the
    answer. The answer is the same as with all rows ([ask.md](ask.md#which-rows)).
  - Nothing is ever left out to make a question fit. One that is too large is an error in its row, and its message names the link that
    joins the most rows.
  - A finding on a state or a row that the learned model doesn't have is the error `NOT_IN_LEARNED_MODEL`.
  - A run folder of 0.2.0 has no `links` and is compared as before.
- **Every answer is checked in logarithms (0.3.0, #3015).** Many strong findings that contradict each other can leave UnBBayes'
  single-precision tables with a wrong answer that looks normal ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)). The marginals
  are the check's numbers. When the check can't run, the row has the error `NOT_CHECKED` and no answer. The check needs MEBN 1.23.1 or
  later, which the bridge jar holds. With a bridge jar from before 0.3.0 the error is `OLD_JAVA_SIDE`.
- **A failure:** `{"error": {"code": "SSBN_NOT_BUILT", "message": "…"}}` in that model's place, and no difference
  in that row. The error code is `HeadlessMebn.ErrorCode`.
- **States:** the learned model's states are put in the original's order through `mapping.json` before the
  difference.
- **An answer that can be wrong:** the model's entry has `left_out`, with MEBN's message, if MEBN couldn't count some links that nobody knows (#4178). The numbers
  and the difference stay, and `report.md` has the message in the row's note.

#### A link that the population left out

The questions don't tell the original model what was drawn for such a link. So nobody knows it there, and MEBN counts every entity that it could be, each as much
as it explains the findings. If the original model has a table for the link, that table counts too. This needs MEBN 1.26.0 or later, which the bridge jar holds from 0.5.0 on.
Before, the original's answer could be wrong without a message ([#4178](https://github.com/UnBBayes/unbbayes/issues/4178)).

### `report.md`

`report.md` is the same content for a person. It has:

- a header with the seed and `run.json`'s sha256;
- part (a) as tables, with the arcs grouped by status and the repair effort;
- part (b), one row per attribute, sorted by `tv_mean` from the largest;
- part (c), one row per question, sorted by id;
- the unmapped names;
- a line saying the report is development data.

It is written from `report.json` alone, so it is as deterministic. The pictures of the GUI path are E3's
([#2582](https://github.com/UnBBayes/unbbayes/issues/2582)). E3 may link them from a page of its own.

### `cost.json`

`cost.json` holds the report's own wall time, the wall time and exit code of each JVM, and the peak memory of the
largest JVM. It is not deterministic, and it is never read back into `report.json`.

## The known-answer pairs the tests use

`tests/test_compare.py` builds the run folder as the pipeline does:
- a generated data set on development seed 9200000;
- the theory learned from it with `--aggregators VALUE,ANY` as the *original*, since the exporter writes those
  exactly and does not export `MODE` yet, while a planted theory may use `MODE`;
- the original's rows of every ground node, as float32, in `data/conditionals.jsonl`;
- an identity `mapping.json`.

The learned side is the original or a copy with known edits:

1. **A theory against itself:**
   - every arc is `in_both`, the distance is 0 and effort saved is 1;
   - every total variation and KL is below 1e-6, the float32 tolerance.
2. **One arc removed and one added.** The removed parent is averaged out of its child's table. The added one has its
   rows repeated, so it changes no distribution. The test checks:
   - exactly one `missing` and one `added`, on the right children;
   - distance 2, and effort saved = 1 − 2 / size;
   - a non-zero total variation on the child that lost its parent, and on no other.
3. **A reversed arc:** the parent made a child of its former child, through the path walked back. The test checks one
   `reversed` row, no `missing` or `added`, and the distance `usefulness.repair_effort` gives.
4. **States in another order:** the learned columns permuted and `mapping.json` saying so give a total variation of 0.
5. **Queries, with a stand-in runner:**
   - differences are taken state by state;
   - a query that fails on one model is an error row, the exit code stays 0, and `report.md` names the error code.
6. **Determinism:** two runs on the same folder give byte-identical `report.json` and `report.md`, and no time goes
   into them.
7. **Inputs:** a missing `mapping.json` is exit code 2, naming the file, and no report is written.
8. **On the engine,** when `$MEBN_LEARNING_CLASSPATH` is set (the bridge-jar CI job sets it):
   - the same exported model on both sides gives a difference below 1e-6, in two JVMs;
   - a `--max-cells` of 1 makes `CELL_CAP_EXCEEDED` rows on both sides;
   - a child with its parents dropped has, as its learned answer, its averaged table row (to 1e-6), and a non-zero
     difference.

   Each engine question holds the question's entity, entity 0 of every type and the entities their relations lead
   to, every relation of those entities given as a finding. A whole world with every relation builds a clique of
   about 3e9 cells, and with no entity of a type the engine fails the SSBN.

## Not in this report

- **Decision quality** (precision at the budget, lift recovered) needs a held-out world and the baselines. It belongs
  to the L-back demonstration's harness ([#1913](https://github.com/UnBBayes/unbbayes/issues/1913),
  [#2567](https://github.com/UnBBayes/unbbayes/issues/2567)), which can read this report's parts (a) and (c).
- **PR-OWL 2 originals:** `coverage.py` reads PR-OWL 1.
