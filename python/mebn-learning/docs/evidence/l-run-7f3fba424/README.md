# R44: development runs at the R45 harness (development data only)

Clean checkout of `7f3fba4243d14145e1c1d65556fc0cdf98eccde1` (#2418 squash merge, the R45 harness of #2410; `git status` empty). Classes were built from it for the core, the MEBN plug-in and the learning module. The runs used `--require-citable`, with heavyrun `--max-gb 20` and `-Xmx19g`. The engine block of `memory/h9-memory.json` reads:

- `citable` true and `allow_old_core` false;
- core, plug-in and harness commits all `7f3fba424`;
- `core_has_2109_min_fill`, `core_has_2151_restarts`, `core_has_2124_tolerance` and `plugin_has_2093` true;
- pruner `bayes-ball`.

The class digests are in `memory/h9-memory.md`.

**The set is the one the merged commit regenerates**: `python -m mebn_learning.h9 OUT` with the default seeds. Its 263 files (`h9dir-sha256.txt`) hash-equal the committed `resources/h9` and the `l-run-7996f19cc` set. Each form runs in its own JVM: the direct form (`-Dh9.hubcounts=false`) is judged, and the hub form is reported beside it (R45). Each folder has the `h9dir-sha256.txt` of its input, and the sha256 of every file here is in `SHA256SUMS`. Posted on #2076 (comment 7948741132) and recorded in entry 53 of `evaluation-plan-freeze.md`.

| folder | what | result |
|---|---|---|
| `memory/` | sizes pass (`h9-sizes.*`, both forms) and the R27 memory run, 1000 queries × 2 forms | 2000 of 2000 ok. Peak footprint 1.11 GB, which includes the double pass (R43) in the same JVM. Largest clique: direct 531,441, hub 262,144. All 1000 queries are under the budget in both forms (`both_forms`). Double vs learner: worst 3.48e-08 in each form, with no nulls. |
| `compare/` | hub vs direct form (R28), all 1000 queries | 1000 compared, none above the bar. Worst hub vs direct 8.94e-07, hub vs learner 7.68e-07, direct vs learner 2.65e-07. |
| `sizing-seeds-22-41/` | build and triangulation only, both forms, development seeds 22 to 41 (`h9-22` to `h9-41`) | Largest clique: direct 8,388,608, hub 4,194,304; none above 10,000,000. 5 queries above 531,441 cells, the same 5 above L = 530,000. |

**L.** By R39, L is the largest clique measured under the budget over both forms: 531,441 cells (`h9-12:case-04:2`, direct form). Rounded down to two significant figures (plan §5), it gives `SIZE_CAP_CELLS = 530000` (entry 53).

**Equality with `l-run-7996f19cc`** (`diff-vs-7996f19cc.txt`). The 1000 query keys are the same in both runs, and every figure below matches:
- the hub form's largest clique, total cliques and float32 difference;
- the direct form's largest clique and float32 difference;
- every comparison figure and status;
- the floor-sizing hub cliques.

So R31's pruner identity and R43's isolation carry over from `7996f19cc`, and were not redone. `engine-diffstat-7996f19cc-7f3fba424.txt` is `git diff --stat` for the core, the MEBN plug-in and the learning module's main code.

Not in this folder:
- the run logs and the heavyrun logs, because they hold local paths;
- the confirmatory draw, which was not touched.
