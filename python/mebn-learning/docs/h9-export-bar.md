# H9, the export bar, class A: the export's tables (#1758)

**Class A only: the export's tables, not H9 yet.** The queries below have every possible cause observed, so the answer is a row of the
learner's table: this checks that the exported tables and scripts are the learner's (the research lead's classification, [ruling on #2053](https://github.com/UnBBayes/unbbayes/pull/2053#issuecomment-7740871865)).
It does not check the engine's inference over an unobserved cause or a descendant, which is H9's claim; that is the second part of #1758
(exact variable elimination in Python as the reference).

**Result.** 20 theories, 200 cases, 1000 queries: every posterior UnBBayes gives agrees with the learner's row within 1e-6; the largest
difference is 1.43e-07. Of 13230 candidate queries drawn in the cases' worlds, **0 were excluded** for exceeding 2^20 cells: the generator
keeps at most 8 related instances per entity, so the largest table is 262144 cells (4 states x 4^8 related instances), below the limit.
(A case world is redrawn when an entity has more than 8 related instances; the cases record how many worlds were drawn.) No family of the
20 theories is approximated or not exported. **Seeds 1 to 20 are development seeds**: H9's frozen run uses whatever seeds the freeze names.

## What was run

* **Theories.** G-main worlds on the development seeds 1 to 20 (4 root entities, fan-in 2, so that every table fits in UnBBayes),
  each learned with `learn --aggregators VALUE,ANY` (`docs/aggregators.md`) so that every family exports exactly.
* **Cases.** For each theory, 10 fresh worlds drawn from the same planted theory (new skeleton, new values), with at most 8 related
  instances per entity.
* **Queries.** Per case, 5 queries (a node and an entity): the posterior of the node given the states of the nodes that come
  before it in the theory's order, its possible causes. Only queries within the exporter's guard are drawn (at most 2^20 cells: the exporter's guard, not an engine limit, see `docs/export-mtheory.md`); in these worlds the largest drawn had 262144 cells.
* **Reference.** The learner's own table row for that entity, found without anything of the exporter (`mebn_learning.roundtrip`).
  With every cause observed, that row is the exact posterior.
* **Engine.** The theory is exported with the default options (`gate_as: context_node`, or the input node for a family whose first
  feature is `ANY`), and each query is a real SSBN query in UnBBayes (`RoundTrip.query`, in process, headless).
  An `ANY` over a to-many slot is a deterministic helper node (slice 7 of #1756).

## Results

| theory | families | gated | ANY features | cases | candidate queries | excluded (> 2^20 cells) | queries run | largest c | cells (largest built) | worst difference |
|---|---|---|---|---|---|---|---|---|---|---|
| h9-01 | 14 | 1 | 0 | 10 | 670 | 0 | 50 | 1 | 12 | 2.6e-08 |
| h9-02 | 14 | 0 | 1 | 10 | 670 | 0 | 50 | 4 | 32 | 5.4e-08 |
| h9-03 | 13 | 0 | 1 | 10 | 610 | 0 | 50 | 1 | 6 | 3.8e-08 |
| h9-04 | 16 | 1 | 2 | 10 | 760 | 0 | 50 | 5 | 128 | 5.7e-08 |
| h9-05 | 14 | 0 | 1 | 10 | 660 | 0 | 50 | 7 | 6561 | 5.8e-08 |
| h9-06 | 15 | 0 | 0 | 10 | 710 | 0 | 50 | 1 | 8 | 2.5e-08 |
| h9-07 | 13 | 0 | 0 | 10 | 620 | 0 | 50 | 0 | 4 | 2.5e-08 |
| h9-08 | 13 | 0 | 0 | 10 | 610 | 0 | 50 | 1 | 6 | 4.4e-08 |
| h9-09 | 14 | 1 | 1 | 10 | 660 | 0 | 50 | 2 | 64 | 2.6e-08 |
| h9-10 | 14 | 0 | 2 | 10 | 660 | 0 | 50 | 8 | 262144 | 6.8e-08 |
| h9-11 | 13 | 2 | 1 | 10 | 620 | 0 | 50 | 5 | 96 | 4.4e-08 |
| h9-12 | 13 | 2 | 1 | 10 | 620 | 0 | 50 | 3 | 32 | 5.5e-08 |
| h9-13 | 13 | 0 | 1 | 10 | 620 | 0 | 50 | 3 | 128 | 2.6e-08 |
| h9-14 | 14 | 1 | 2 | 10 | 660 | 0 | 50 | 6 | 16384 | 4.0e-08 |
| h9-15 | 13 | 0 | 1 | 10 | 610 | 0 | 50 | 3 | 108 | 1.4e-07 |
| h9-16 | 14 | 0 | 1 | 10 | 660 | 0 | 50 | 7 | 8748 | 4.6e-08 |
| h9-17 | 15 | 0 | 1 | 10 | 710 | 0 | 50 | 4 | 162 | 8.5e-08 |
| h9-18 | 15 | 0 | 0 | 10 | 720 | 0 | 50 | 1 | 8 | 5.5e-08 |
| h9-19 | 16 | 0 | 2 | 10 | 760 | 0 | 50 | 4 | 64 | 6.1e-08 |
| h9-20 | 13 | 0 | 1 | 10 | 620 | 0 | 50 | 6 | 8192 | 3.4e-08 |

20 theories, 200 cases, 1000 queries run of 13230 candidates (0 excluded for exceeding 2^20 cells), largest table built 262144 cells, worst difference 1.43e-07 (bar 1e-06), 0 beyond the bar

`families` counts the families of the theory, `gated` those with a gate, `ANY features` the `ANY` features over all families;
`candidate queries` are those drawn before the size limit, `excluded` those left out for exceeding 2^20 cells, `queries run` the 5 per case that were chosen among the rest; `largest c` is the largest number of related instances of a queried node's slot, and `cells` the largest table UnBBayes built.

## What this does not cover

* Queries with a cause **unobserved** are not in this table: the reference there needs an exact inference over the ground network.
  The marginalisation of an unobserved gate or parent is tested by `GatedFamilyPosteriorTest` (the gate as input node and as
  context node, the parent observed or not).
* Tables above 2^20 cells are over the exporter's guard (not an engine limit: UnBBayes builds bigger ones, slowly); the cases do not draw them (0 were excluded here), and `docs/export-mtheory.md` says
  what a query on such an entity returns (`built: false`).
* `MODE` and noisy-or are not exported (see the same page). The 20 theories are learned with `VALUE` and `ANY` only, as the
  hypothesis states.
* Development seeds only. A confirmatory run is a separate freeze.

## Repeat it

```bash
cd python/mebn-learning
uv run python -m mebn_learning.h9 /tmp/h9            # 20 theories, 10 cases each (about 2 minutes)
cd ../..
mvn -B test -f modules/pom.xml -pl unbbayes.learning.mebn -am -Dsurefire.failIfNoSpecifiedTests=false \
  -Dtest=H9Test -DargLine="-Dh9.dir=/tmp/h9 -Dh9.out=/tmp/h9-table.md"        # about 1.5 minutes
```

`H9Test` runs in CI on the cases committed under `modules/unbbayes.learning.mebn/src/test/resources/h9` (2.5 MB, written by the command above, development seeds 1 to 20); `-Dh9.dir` runs a folder of your own. Do not install UnBBayes into the shared Maven repository from a branch (use `-Dmaven.repo.local`).
