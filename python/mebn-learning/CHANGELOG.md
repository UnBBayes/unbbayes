# Changelog

The `mebn-learning` package: the reference learner and generator of relational data with planted structure (research code of the
MEBN learning project). Releases are tagged `mebn-learning-v<version>` in this repository. Release page: [docs/release-0.1.0.md](docs/release-0.1.0.md).

## 0.2.0 (unreleased)

- **`--allow-old-core` is for a comparison only** (review of #2127): `h9_run --heavy --allow-old-core` is refused (exit 2), and `h9-memory.json` has the engine, with `allow_old_core` when it was given.
- **`--allow-old-core`** (review of #2127): `h9_run` (the memory run and `--cliques-only`) refuses a core without #2109/#2151 unless `--allow-old-core` is given, which is printed and recorded in the report as OLD CORE ALLOWED (a comparison only, never a freeze run).
- **The sizes pass checks and records its engine** (review of #2127): `--cliques-only` runs the same engine check as the memory run first (exit 4, one shared `check_engine`), writes the engine into `h9-sizes.json` and `h9-sizes.md`, and counts a query whose triangulation hit the wall-clock safety net as an error row, not as a size. The code sources in `h9-memory.*` and `h9-sizes.*` are written with `~` for the home folder, so a committed report carries no private path.
- **The H9 run refuses a world with an attribute of more than 10 states** (R29, #2182): the exporter picks categorical states by position and the engine sorts them by name, which is wrong from 11 states up. Before the run the harness reads the state count of every attribute of every theory and case (training and query worlds, and every node the exporter will write), writes the largest in `h9-memory.md` and `h9-sizes.md`, and stops with exit 5 when it is above 10; it never drops or skips a world.
- **H9 harness and the seeded restarts (#2151, #2109):** the engine check also requires `JunctionTreeAlgorithm.getLastTriangulationReport` and the report prints the core's restart constants; each query row has the largest clique of the plain order and of the kept one and the restarts run; a query whose triangulation hit the wall-clock safety net is a failed query; `H9QueryTest` asserts that sizing and running agree on both.
- **`python -m mebn_learning.h9_run H9DIR --out OUT --heavyrun PATH [--heavy]`** (#2076, R27, freeze record #2126): answers the H9 queries one JVM each at a fixed `-Xmx19g`, each under `heavyrun --max-gb 20`. R17's 20 GB is judged on heavyrun's peak physical footprint (compressed and swapped pages included), with the peak RSS next to it. It writes `h9-memory.json` and `h9-memory.md`: per query the cells of the largest clique and of all cliques of the compiled junction tree, the footprint, the RSS, the time and the difference to the learner. A query whose footprint passes 20.00 GB, one that runs out of memory and one that fails is an **R23 row**, listed with its clique size, never dropped. `--heavy` runs the 17 queries of `h9_heavy_queries.txt`. **`--cliques-only`** (also `--sizes`) is the other mode: no inference, the largest clique of every query triangulated as the engine does (minimum weight) before inference, in `h9-sizes.json` and `h9-sizes.md` with the count of queries above 2^20, 10^7, 10^8 and 10^9 cells, so the share a size limit would redraw can be estimated. `python -m mebn_learning.h9` also writes `references.json` per theory, and `h9-memory.md` / `.json` list the references left out in each training world (plan 2.3). Java side: `H9Query` and clique sizes on `RoundTrip.Result`. Measured on development seeds: one query alone can need about 6 GB, the largest that fits needed 19.33 GB, and one (h9-12 case-00 query 3, 1,162,261,467 cells) does not fit in 19 GB.
- **Scope of a 0.1.0 verdict (added with the release notes of 0.1.0, #1980):** H2's count of invented gates was made with subclasses drawn at random for each entity. A subclass computed from an attribute or a relation (a flag derived from a column, a class defined by an ontology) was not in the test set, and the verdict says nothing about it.
- **`python -m mebn_learning.coverage`** (#1910): what part of a hand-built PR-OWL 1 MTheory the learner's language can state, by the rules of the plan's section 2.6: variables stated directly and with link tables, every arc with the rule that states it or leaves it out, gates and the reference inside the language. The table of the five relational MTheories of `examples/mebn` is committed ([docs/coverage.md](docs/coverage.md)). New code that no frozen command imports; demonstration material, never a confirmation set.
- **`theory.json` has `subclass_shares`** (#1756): the share of each subclass among the training entities of its type, `{subclass: share}`. The share is smoothed as the learner smooths a table without parents, `(count + 0.5) / (n + 1)`, so it is never 0 or 1. The MTheory export needs a table for the subclass node of a gate; this is it. It is computed by `learn`, but it is no learned family and no gate is scored by it. The key is new, the format stays `mebn-learning-theory/1`, and no learned number changes.
- **`learn --aggregators VALUE,ANY`** (#1997): limits the aggregator search to a subset of `VALUE`, `ANY` and `MODE`. Off by default: without it the learner and its output are what they were, byte for byte (the golden records and the run-freeze commits are untouched). **The `MODE` limit:** a family aggregated with `MODE` has no exact local-distribution form in UnBBayes, so the MTheory export marks it `substituted` (`approximated: true`) and it does not count towards "a learned theory runs in UnBBayes"; with `--aggregators VALUE,ANY` every table family can be exported as `exact`. Combined with `--noisy-or`, a family that chooses the noisy-or is not an exact table: by the research lead's ruling on #1756 it can be exported as `exact_up_to: K`, which counts when K covers the training data, once the exporter writes noisy-or (it does not yet); a noisy-or that cannot be written that way is `substituted` and does not count. A theory learned with the option carries `"aggregators": [...]`. See [docs/aggregators.md](docs/aggregators.md).
- **`mebn-learning export` and `query`** (#1756): a learned theory runs in UnBBayes. `export` writes the MTheory as a UBF file and an export report (fidelity class per family, gate route, table size); `query` runs SSBN queries on it through `java -cp` (class `unbbayes.learning.mebn.Main`, no window) and writes the posteriors as JSON. **Limits, first line: `MODE` has no exact form in the stock editor, and the exporter does not write noisy-or yet, so theories with such families are exported with `approximated: true` and do not count; learn with `--aggregators VALUE,ANY`. UnBBayes tabulates a node over all its parent instances (states x r^c cells for c related instances of an r-state parent), so the time of a query grows exponentially with c (measured, #1759: 24 instances in 117 s). The exporter does not build a table above 2^20 cells; that is its own guard (a policy), not a limit of the engine. In the round trip every query up to that size matched the learner (largest difference 8.6e-08) and 3 of 252 were larger and were not built; with `export --any-as chain` they are built.** See [docs/export-mtheory.md](docs/export-mtheory.md).
- **`query` warns about a relation with no finding** (#2118, interim): UnBBayes reads it as unknown (it sums over every entity the relation could point to), the learner has no null keys, so the answer is not the learner's. The export report carries the same note on every export (a standing limit, so an export's notes are never empty and a golden that compares them includes it). A query lists at most 10 such relations, then a count. The learner and the export of a theory are unchanged; the closed-world reading is the rest of #2118.
- **A relation dropped at import is a warning** (#2118): `import` skipped a relation whose key has missing values ("N rows have no target", also a composite key) with only a line in `import-report.md`. It now prints `WARN relation skipped at import: <table>.<column>: <reason>`, lists it under "WARNING: relations dropped" in the import report, and writes `import-warnings.json` in the data folder; `learn` repeats the warning, adds `references_left_out` (one entry per relation: table, column, reason, rows) to `theory.json` and lists each at the top of `report.md` (plan section 2.3; the key is absent when nothing was left out, so a clean run's output is unchanged). The H9 harness asserts and prints `references left out: 0` for every training world.
- **Fix: an empty `ANY` slot no longer gives a wrong answer** (#1756): an `ANY` over a to-many slot is exported as a deterministic helper node; before, an entity with no related instance next to another parent (gate, second feature) got the family's last row. `query` output has `context_failures`. See [docs/export-mtheory.md](docs/export-mtheory.md) (limits).

- **H9, the export bar** (#1758): 20 theories, 10 cases, 5 queries each (1 with every cause observed, 3 with a hidden cause, 1 with evidence on a descendant), through UnBBayes against exact variable elimination in Python on the learner's ground network (`mebn_learning.ve`), all within 1e-6 (largest difference 1.51e-07). `python -m mebn_learning.h9` writes the cases, `H9Test` runs them. See [docs/h9-export-bar.md](docs/h9-export-bar.md).

- **`export --any-as chain`** (#1759): an `ANY` over a to-many slot as a Boolean helper that reads a Boolean indicator of each instance and has the engine's chain option (checked on c = 0 to 500 with one feature, and with a gate and a second feature at c = 0 to 2; 500 instances in 2.4 s); the MEBN module's compiler is fixed for it (RELEASE.txt, changes.xml of MEBN 1.21.0). Off by default: UnBBayes' pruning of the SSBN does not finish on a model with chains, so a query on it runs with pruning off. Measurements for `VALUE`, `ANY` and `MODE` and the decision record on `MODE` (not exported) are in [docs/scaling-related-instances.md](docs/scaling-related-instances.md).

- **`export` and `query` run without Maven** (#2100): a release carries one Java bridge jar (the module's classes, the released core 4.49.0 and the released MEBN plug-in 1.20.20) with a `.sha256`; `mebn-learning setup-java` downloads it once, checks it and keeps it in the user cache, and `export` and `query` use it when `--classpath` and `$MEBN_LEARNING_CLASSPATH` are not set. `bridge/build_bridge.py` builds it (no Maven), `.github/workflows/mebn-learning-bridge.yml` builds and attaches it at the tag; the module's POM now depends on the released core only (enforcer in the `release` profile). The Maven route is the developer section of `docs/export-mtheory.md`.
- **Fix: two features on one attribute that reach the same hidden parent no longer give a wrong posterior** (#2086): the second feature reads a deterministic copy node (`<family>_v<j>`, listed under the nodes the exporter added) instead of a second input of the same node, because UnBBayes' CPT compiler mixes up two inputs bound to one SSBN parent node (engine bug, [#2086](https://github.com/UnBBayes/unbbayes/issues/2086), open on the MEBN team; the copy node comes out once the engine is fixed and released). It is the default export, behind no option. Found by the G-main/200 development cases of H9 (#2076).

- **Fix: the copy node's default is state 0** (#2090). The copy's last block is now state 0, where the learner reads an empty VALUE slot, instead of the last state; the exported answer for a path with a failed context follows the learner. New tests: the copy's fallback, `ANY` over a to-one path through a copy, and a marker test that fails once the engine bug of #2086 is fixed (the signal to remove the copy node). Known, not fixed here: UnBBayes treats a missing relation finding as unknown, not as empty, so a nullable foreign key does not give an empty path in the engine at all (see #2090's comment).

### Where each 0.2.0 change is documented

| Change | Page |
|---|---|
| `mebn-learning export` and `query`, their limits | [docs/export-mtheory.md](docs/export-mtheory.md) |
| `learn --aggregators VALUE,ANY` (#1997) | [docs/aggregators.md](docs/aggregators.md) |
| `theory.json` `subclass_shares` (#1756) | [docs/export-mtheory.md](docs/export-mtheory.md) (limits) and the export module's README (`modules/unbbayes.learning.mebn/README.md`) |
| H9, the export bar (#1758) | [docs/h9-export-bar.md](docs/h9-export-bar.md) |
| Related instances that compile, `ANY` as a chain, decision on `MODE` (#1759) | [docs/scaling-related-instances.md](docs/scaling-related-instances.md) |
| `python -m mebn_learning.coverage` (#1910) | [docs/coverage.md](docs/coverage.md) |
| Scope of a 0.1.0 verdict (#1980) | [docs/release-0.1.0.md](docs/release-0.1.0.md) |

## 0.1.0 (2026-12-15, tag `mebn-learning-v0.1.0`)

The first release: a Python reference learner and generator, and the first confirmation of the evaluation plan on generated data.

- **`mebn-learning learn`**: a folder of tables in, a learned theory out. Per template, every candidate arc with its posterior
  inclusion probability, the most probable parent set with aggregators (`VALUE`, `ANY(v)`, `MODE`) and gate, the fitted probability
  table and the log evidence (`theory.json`, `report.md`). Relational Bayesian-Dirichlet score; at most two parents per template and
  relational paths up to length 2; each table row shows its support and the range of related instances seen in training (#1714, #1718).
- **`mebn-learning generate`**: the public generator of data with a planted theory (G-main, G-large, G-shift, G-out), every setting
  documented in `docs/generator.md`; the seed is required (#1716, #1731).
- **`mebn-learning import` and `datasets`**: read a relational database (a folder of CSV tables with `database.json`, or SQLite, read
  only) with the plan's preprocessing; the four real data sets of the plan are listed with source and licence status, and nothing is
  downloaded (#1715, #1795).
- **`mebn-learning measure`**: the confirmatory measures of the plan, with seeds that follow from the checked-out commit
  (`h1`, `h2`, `h6a`, `h6b`, `h6c-confirm`), their records and tests written beside the report (#1794, #1779).
- **The noisy-or candidate** for count-sensitive mechanisms (`docs/noisy-or.md`; #1717).
- **The evaluation plan** (`docs/evaluation-plan.md`, with its hash and amendments), frozen before any run.

### What the confirmation run says (generated data only)

H1, H2 and H6 are **supported** on data from our own generator: the relational learner finds more of the planted parents than the
one-row baseline (slot F1 +0.23 to +0.25 at 100, 200 and 500 root entities), context gates are recovered and rarely invented, and
the lead holds at other fan-ins. The verdicts, the run facts and the hashes are on #1719 and #1779 (links in the release page).
The first run of H6 part (C) hit a rounding error of the measure (an infinite loss in 1 theory of 200); it is published whole beside
the second run freeze (ruling R21) that gave its registered verdict.

### Not in this release

- **No Java and no UnBBayes plug-in:** a learned theory is **not** run in UnBBayes by this release. The export check comes with
  0.2.0 (H9); the Java module arrives with the product releases.
- No real data, no model-written domains, no elicited prior, no comparison with outside learners: H3 to H5 and H7 to H10 have not run.
- Not published to PyPI. Install from a clone of the repository (see the release page).

### Known limits

- Byte-exact records only on the named reference platform (`docs/run-freeze.md`, R18); elsewhere floats agree within the stated
  tolerances.
- The summary line of `mebn-learning measure --help` still calls `h6c` the development run and does not name `h6c-confirm` in its
  one-line summary (the detailed help does). Fixing it would change the frozen code; it waits for 0.2.0.
