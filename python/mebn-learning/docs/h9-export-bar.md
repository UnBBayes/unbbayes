# H9, the export bar: a learned theory runs in UnBBayes with the learner's answers (#1758)

**H9 as ruled by the research lead** ([ruling on #2053](https://github.com/UnBBayes/unbbayes/pull/2053#issuecomment-7740871865)):
the reference is **exact variable elimination in Python on the learner's ground network** (`mebn_learning.ve`), which touches nothing of
the exporter or of UnBBayes, and the 5 queries of a case are of three kinds:

* at most 1 with **every possible cause observed** (class A: the answer is a row of the learner's table; it checks the exported tables);
* at least 3 with a **hidden cause** (a parent instance left unobserved, so the engine has to marginalise; for a to-many slot with
  c of 2 or more instances, one instance is hidden);
* at least 1 with **evidence on a descendant** (the causes of the node observed, and a node that has it as a parent).

Part one (class A only) is #2053. This part adds the other two kinds: 200 / 600 / 200 queries of the three kinds, and every posterior
UnBBayes gives agrees with the exact answer within 1e-6.

## What was run

* **Theories.** G-main worlds on development seeds (4 root entities, fan-in 2, so that every table fits in UnBBayes),
  each learned with `learn --aggregators VALUE,ANY` (`docs/aggregators.md`) so that every family exports exactly.
* **Cases.** For each theory, 10 fresh worlds drawn from the same planted theory (new skeleton, new values), with at most 8 related
  instances per entity.
* **Queries.** Per case, 5 queries of the three kinds above, each with its evidence listed in the case file (`evidence`, `kind`).
  Only queries within the exporter's guard are drawn (at most 2^20 cells: the guard, not an engine limit, see `docs/export-mtheory.md`).
* **Reference.** `mebn_learning.ve`: the ground network of the case's world (one node per template and entity, the parents the slots
  reach, the learner's aggregate columns and table rows, the default row outside a gate); nodes that are not ancestors of the query or
  the evidence are removed, the evidence applied, and the rest eliminated exactly. With every cause observed it equals the learner's
  row to 1e-12 (`tests/test_ve.py`); a tiny network checks the hidden-parent and descendant cases by hand.
* **Engine.** The theory is exported with the default options (`gate_as: context_node`, or the input node for a family whose first
  feature is `ANY`), and each query is a real SSBN query in UnBBayes (`RoundTrip.query`, in process, headless).
  An `ANY` over a to-many slot is a deterministic helper node (slice 7 of #1756).

## Results

| theory | families | gated | ANY features | cases | candidate queries | excluded (> 2^20 cells) | queries run | largest c | cells (largest built) | worst difference |
|---|---|---|---|---|---|---|---|---|---|---|
| h9-01 | 14 | 1 | 0 | 10 | 50 | 0 | 50 | 1 | 12 | 4.1e-08 |
| h9-02 | 14 | 0 | 1 | 10 | 50 | 0 | 50 | 4 | 32 | 9.6e-08 |
| h9-03 | 13 | 0 | 1 | 10 | 50 | 0 | 50 | 5 | 486 | 6.6e-08 |
| h9-04 | 16 | 1 | 2 | 10 | 50 | 0 | 50 | 7 | 512 | 1.0e-07 |
| h9-05 | 14 | 0 | 1 | 10 | 50 | 0 | 50 | 8 | 19683 | 1.2e-07 |
| h9-06 | 15 | 0 | 0 | 10 | 50 | 0 | 50 | 1 | 8 | 2.8e-08 |
| h9-08 | 13 | 0 | 0 | 10 | 50 | 0 | 50 | 1 | 6 | 6.0e-08 |
| h9-09 | 14 | 1 | 1 | 10 | 50 | 0 | 50 | 2 | 64 | 1.1e-07 |
| h9-10 | 14 | 0 | 2 | 10 | 50 | 0 | 50 | 8 | 262144 | 1.5e-07 |
| h9-11 | 13 | 2 | 1 | 10 | 50 | 0 | 50 | 5 | 96 | 5.5e-08 |
| h9-12 | 13 | 2 | 1 | 10 | 50 | 0 | 50 | 3 | 32 | 6.3e-08 |
| h9-13 | 13 | 0 | 1 | 10 | 50 | 0 | 50 | 4 | 512 | 8.5e-08 |
| h9-14 | 14 | 1 | 2 | 10 | 50 | 0 | 50 | 7 | 65536 | 1.1e-07 |
| h9-15 | 13 | 0 | 1 | 10 | 50 | 0 | 50 | 4 | 324 | 1.4e-07 |
| h9-16 | 14 | 0 | 1 | 10 | 50 | 0 | 50 | 6 | 2916 | 9.3e-08 |
| h9-17 | 15 | 0 | 1 | 10 | 50 | 0 | 50 | 4 | 162 | 1.1e-07 |
| h9-18 | 15 | 0 | 0 | 10 | 50 | 0 | 50 | 1 | 8 | 3.0e-08 |
| h9-19 | 16 | 0 | 2 | 10 | 50 | 0 | 50 | 7 | 13122 | 1.1e-07 |
| h9-20 | 13 | 0 | 1 | 10 | 50 | 0 | 50 | 8 | 131072 | 1.0e-07 |
| h9-21 | 14 | 1 | 0 | 10 | 50 | 0 | 50 | 1 | 16 | 3.8e-08 |

**Result.** 20 theories, 200 cases, 1000 queries run of 1000 candidates (0 excluded for exceeding 2^20 cells), largest table built 262144 cells, worst difference 1.51e-07 (bar 1e-06), 0 beyond the bar
* all_causes: 200 queries, worst difference 1.28e-07
* descendant: 200 queries, worst difference 1.44e-07
* hidden_cause, no other evidence: 420 queries, worst difference 1.06e-07
* hidden_cause, with evidence: 180 queries, worst difference 1.51e-07

Hidden-cause queries are split by whether they carry other evidence: 420 have none (the hidden parent is a root or all else is hidden: the answer is a prior pushed through the table), 180 have some. A to-many query is one whose hidden instance belongs to a slot that reaches two or more entities (decided from the slot, not from the number of parents): 213 of the 600. None was left out for size (0 over 2^20 cells; at most 8 related instances per entity, largest table 262144 cells), and none was dropped for a factor too large to eliminate (0) or for evidence of zero probability (0).

**Seeds are development seeds, and one was excluded.** The rule is: take the seeds 1, 2, 3, ... in order and keep the first 20 whose learned theory has at least one family with a parent. Seeds 1 to 6 and 8 to 21 qualify; **seed 7 is excluded, and seed 21 takes its place** (the next seed in line, chosen before any result). The theory learned on seed 7 has no parent in any family, so there is nothing to hide and it cannot meet the "at least 3 hidden-cause queries" rule; it is not counted as a pass. 20 theories x 10 cases x 5 queries = 1000, all from the 20 kept theories. H9's frozen run must state the same rule, with the seeds the freeze names in place of "from 1", before any H9 data exist.

| seed | in the table | reason |
|---|---|---|
| 7 | no | learned theory has no parent: no hidden cause to ask about |
| 21 | yes (h9-21) | next seed with a parent, in place of 7 |

`families` counts the families of the theory, `gated` those with a gate, `ANY features` the `ANY` features over all families;
`candidate queries` are those drawn, `excluded` those left out for exceeding 2^20 cells, `queries run` the 5 per case that were chosen among the rest; `largest c` is the largest number of related instances of a queried node's slot, and `cells` the largest table UnBBayes built.

## Coverage of the families

The ruling asks that each family be checked on at least one hidden-cause query, and a family over a to-many slot on one with c ≥ 2 and an instance of that slot hidden. The generator asks the families without such a query first, so the table is a result, not a hope. A family **without a parent** has nothing to hide and is not a candidate: 240 of the 280 families are of this kind, because the learner finds few dependences in these small worlds (40 families have one or more parents). Every one of the 40 is checked, and so is every one of the 19 to-many families.

| theory | families | with a parent | checked by a hidden-cause query | to-many families | checked with c ≥ 2 and an instance hidden | left unchecked |
|---|---|---|---|---|---|---|
| h9-01 | 14 | 1 | 1 | 0 | 0 | none |
| h9-02 | 14 | 2 | 2 | 1 | 1 | none |
| h9-03 | 13 | 2 | 2 | 1 | 1 | none |
| h9-04 | 16 | 3 | 3 | 2 | 2 | none |
| h9-05 | 14 | 1 | 1 | 1 | 1 | none |
| h9-06 | 15 | 1 | 1 | 0 | 0 | none |
| h9-08 | 13 | 1 | 1 | 0 | 0 | none |
| h9-09 | 14 | 2 | 2 | 1 | 1 | none |
| h9-10 | 14 | 3 | 3 | 2 | 2 | none |
| h9-11 | 13 | 2 | 2 | 1 | 1 | none |
| h9-12 | 13 | 2 | 2 | 1 | 1 | none |
| h9-13 | 13 | 1 | 1 | 1 | 1 | none |
| h9-14 | 14 | 3 | 3 | 2 | 2 | none |
| h9-15 | 13 | 2 | 2 | 1 | 1 | none |
| h9-16 | 14 | 1 | 1 | 1 | 1 | none |
| h9-17 | 15 | 3 | 3 | 1 | 1 | none |
| h9-18 | 15 | 1 | 1 | 0 | 0 | none |
| h9-19 | 16 | 4 | 4 | 2 | 2 | none |
| h9-20 | 13 | 1 | 1 | 1 | 1 | none |
| h9-21 | 14 | 4 | 4 | 0 | 0 | none |
| **all** | 280 | 40 | 40 | 19 | 19 | none |

## What this does not cover

* Only families the exporter writes exactly (`VALUE`, `ANY`); `MODE` and noisy-or are not exported (see `docs/export-mtheory.md`).
* Tables above 2^20 cells are over the exporter's guard (not an engine limit: UnBBayes builds bigger ones, slowly); the cases do not draw them (0 were excluded here), and `docs/export-mtheory.md` says
  what a query on such an entity returns (`built: false`).
* The 20 theories are learned with `VALUE` and `ANY` only, as the hypothesis states.
* **Gates are never hidden.** A hidden cause is an attribute of a parent entity; the subclass membership a gate tests is always
  observed in these cases. Summing out an unobserved gate is covered by `GatedFamilyPosteriorTest` (a unit test), not by H9's cases; whether
  H9 should hide gates is for the research lead.
* Development seeds only. A confirmatory run is a separate freeze.

## Repeat it

```bash
cd python/mebn-learning
uv run python -m mebn_learning.h9 /tmp/h9            # 20 theories, 10 cases each (a few seconds)
cd ../..
mvn -B test -f modules/pom.xml -pl unbbayes.learning.mebn -am -Dsurefire.failIfNoSpecifiedTests=false \
  -Dtest=H9Test -DargLine="-Dh9.dir=/tmp/h9 -Dh9.out=/tmp/h9-table.md"        # about 5 minutes: every query in both forms
```

`H9Test` runs in CI on the cases committed under `modules/unbbayes.learning.mebn/src/test/resources/h9` (3.5 MB, written by the command above, development seeds 1 to 6 and 8 to 21); `-Dh9.dir` runs a folder of your own. Do not install UnBBayes into the shared Maven repository from a branch (use `-Dmaven.repo.local`). Install the root core from `main` first, never from a branch, and read the `engine:` line the run prints at the end of its summary (and writes into `-Dh9.out`): it is the same line as `H9Query --engine`, with the home folder as `~`, and says whether the core has #2124, the minimum-fill triangulation (#2116) and the seeded restarts (#2151), and whether the plug-in has #2093; a run on a core without them has different clique sizes.

## Two forms, one verdict (R45, #2410)

An ANY over the children of a hub can be exported in two forms: the **hub form**, with count nodes (the exporter's default, #2175), and the **direct form** (`-Dh9.hubcounts=false`, or `TheoryExporter.setHubCounts(false)`). Rommel's decision "B for H9" ([R45 on #2076](https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7940563181)) makes the **direct form the one H9 judges**: its posterior is compared with the Python reference within 1e-6, and the supported/refuted rule (with R43's limit) applies to it. The hub form is run and reported beside it as **secondary**: a hub form past the bar, or one that does not fit, is a secondary finding, not a refutation, and R33 ("the hub form fits wherever the direct form does") is a secondary report. What that means in each part of the harness:

- **`H9Test`** answers every query in both forms, each on its own exporter (so `-Dh9.hubcounts` does not change which form is judged). It fails on a direct-form difference past the bar; the hub form's worst difference and count past the bar are printed beside it, in the table and in the summary, and never fail the test. A hub form that throws or runs out of memory is counted the same way, as "hub form: no answer" with its reason (an error in the direct form still fails the test: it is the judged answer).
- **The size cap** (`h9.py --cap`) sizes each drawn query in **both** forms (`H9Query --sizes` triangulates the direct form and then the hub form, in one JVM) and compares the **larger** of the two with L, so a query is redrawn when **either** form's largest clique is above L. A size without both forms is refused, never taken as one form's. A redrawn query lists `forms_over_cap`; a kept query carries `direct_largest_clique_cells` and `hub_largest_clique_cells`; `size-cap.md` counts the redraws by the form that put them over L. On the development runs at 7996f19cc the direct form's clique was the larger in 304 of 1000 queries (up to 531,441 cells against the hub form's 262,144), so a cap on the hub form alone would have let direct queries above L into the run.
- **The sizes pass** (`h9_run --cliques-only`) writes both forms' cliques per query, and its counts above each L are of the larger form, with each form's count beside it.
- **The memory run** (`h9_run`) answers each query in both forms, each in its own JVM under heavyrun: the direct form first (`-Dh9.hubcounts=false`), then the hub form. The record of each JVM names its form, and a JVM that answered in the other form is a failed row. The bar, the R23 rows and the exit code are the direct form's; the hub form's rows are listed apart. `h9-memory.*` gives, per query, the larger of the two forms' largest cliques and footprints (`both_forms`), which is what plan §5's rule for L reads, and a double-precision record (R43) per form. A query whose form did not run within the budget (stopped past the limit, out of memory, failed) is not left out of L's figures: it counts as **not under the budget** at the larger of its two cliques, the measured one or, for the form that gave no answer, the sizes pass's (`budget_clique_cells`), so L stays below it (R39). `h9-memory.md` lists each such query with its size.
- **The comparison run** (`h9_run --compare-direct`, R28) is judged on the direct form too: exit 1 when its posterior is past the bar, 3 when it has no answer; the hub form, hub vs direct and R33 are in `h9-compare.*` and never change the exit code.

The tests of each part on the real path (the Java sizes pass and `H9Query`, no stand-in) are `tests/test_h9_forms_java.py`; they need `MEBN_LEARNING_CLASSPATH`, and the bridge jar check runs them in CI on the jar it builds.

## Running the memory harness (R27)

`python -m mebn_learning.h9_run H9DIR --out OUT --heavyrun PATH --classpath CP [--heavy]` answers the queries one JVM each at `-Xmx19g` under `heavyrun --max-gb 20` and writes `h9-memory.md` and `h9-memory.json`; `--cliques-only` gives the largest clique of every query before inference. The 20 GB is judged on heavyrun's peak physical footprint, with the resident peak next to it.

**The class-path order decides which engine answers.** The first copy of a class on the path wins, so put the classes built from source *before* any jar of the same code: the core's `target/classes` (repository root, after `mvn -q -DskipTests compile` there), then `modules/unbbayes.prs.mebn/target/classes`, then the module's own classes and the dependencies. The core jar of the local Maven repository (4.49.0) and the release's bridge jar have the old normalisation tolerance (5e-5, #2091: a query was off by 1.8e-5 on h9-03 case-05 q4; 2.8e-8 with the fix) and the 1.20.20 plug-in lacks #2093.

The run does not rely on you getting this right. Before it starts it asks the JVM it will use where the core and the plug-in are loaded from, checks by reflection that `PotentialTable.NORMALIZE_TOLERANCE` (#2124), `JunctionTreeAlgorithm.getMinFillNode` (#2109, the minimum-fill triangulation of #2116, which sets the clique sizes), `JunctionTreeAlgorithm.getLastTriangulationReport` (#2109, the seeded restarts of #2151, merged at 7dd6f3c78) and `SSBNNode.getAllArgumentsForMFrag` (#2093) exist, and **exits with code 4 without running** (`H9 needs a core with #2091 and #2109 (min-fill and its restarts) and a MEBN plug-in with #2093`) if one is missing. The same check runs first before the sizes pass (`--cliques-only`) and before `python -m mebn_learning.h9 --cap` draws a case, because the sizes decide which queries a frozen case keeps; both write the engine into their report (`h9-sizes.*`, `size-cap.*`) and count a query whose triangulation hit the wall-clock safety net as an error, not as a size. The code sources are written with `~` for the home folder. `--allow-old-core` waives the refusal for a core without #2109/#2151 for a comparison only: it is printed, recorded in every report as **OLD CORE ALLOWED**, and a freeze run never sets it. In the size-cap report a "not drawn" row has a `not_drawn_reason`: `max_attempts` (the redraws reached the maximum) or `no_candidates` (the world had no more candidates of that kind); the report counts the missing queries by kind and reason, and no new world is drawn in either case. When it runs, `h9-memory.*` records the code sources (jar path or `target/classes`) and the commit of each (`+dirty` if the checkout has uncommitted changes; a jar's sha256 instead).

## The size cap of the case rule (amendment 4, #2136; decision "b" on #2076)

The rule is the plan's (`evaluation-plan.md`, version 1.4, section 5, H9, "Size cap", amendment 4, #2136, on main at 763ddcb); this is its text, not a restatement:

> The claim is about queries whose largest clique is at most **L cells**. Each drawn query is sized before any query runs, by building its situation-specific network and triangulating it with the engine, as frozen, and nothing more: no table is filled, no inference is run, and no posterior is seen, from the engine or from the reference. The size is the number of cells of the largest clique of the triangulated network: the product of the numbers of states of its nodes. A query above L is redrawn by the rule that drew it, in the same case and with the same kind of evidence, from seeded attempts. A maximum number of attempts is fixed in the code before the run, and a query that reaches it is reported as not drawn. A query at or under L that still cannot be built is not redrawn. **L** is fixed in the run freeze [...]. The report gives L, the number and share of queries redrawn, by kind of evidence, and the largest clique of each.

Where it is in the code: `python -m mebn_learning.h9 OUT --cap` draws the cases with the cap. `SIZE_CAP_CELLS` (L) is a constant of `h9.py` that the run freeze sets; it is `None` until then and `--cap` without a value **fails** while it is unset (`--cap CELLS` is for development runs). `MAX_ATTEMPTS` (20) is the maximum number of attempts, per kind of evidence in a case. The sizes come from the Java sizes pass (`h9_run --cliques-only` uses the same code), which builds and triangulates and stops before any table or inference. A redrawn query is drawn again inside `draw_queries`, in the same world, by the loop of its own kind and from the same seeded stream, so the queries that fit are the ones an uncapped run draws. Each case's `selection` has the redrawn queries with their sizes (`size_redrawn`) and the kinds not drawn (`size_not_drawn`); `size-cap.json` and `size-cap.md` have the report of the plan, and `h9_run` copies it into `h9-memory.md`. The cap is a clique size, not R3's per-node 2^20 guard, which still applies. `H9Test` accepts a case with fewer than the 1 / 3 / 1 queries only when that case's `size_not_drawn` lists exactly the missing queries by kind; any other shortfall, or a list that does not match, fails.

### The restarts of the triangulation (#2151)

The core triangulates with the deterministic min-fill order and, when its largest clique is above 2^20 cells, with up to 150 more seeded orders (seed 2109 + i, patience 40, safety net 5 minutes); the constants are code constants of the core, so the same network always gives the same tree. The engine report prints them (read from the core by reflection), and every query row gives the largest clique of **both** the plain order and the kept one, with the restarts run. The sizes pass and the run use the same `JunctionTreeAlgorithm`, so they agree (`H9QueryTest.theLargestCliqueBeforeInferenceIsWhatTheRunBuilds` asserts the sizes and the report are equal on a core that has the restarts). A query whose triangulation hit the wall-clock safety net is a **failed query**: its order would depend on the machine.
