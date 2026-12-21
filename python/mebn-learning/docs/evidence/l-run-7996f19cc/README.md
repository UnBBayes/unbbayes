# Development runs at the R40/R41 harness (development data only)

Clean checkout of `7996f19cc69a65d0c58495fe83a147124f06e0f6` (#2374 squash merge; `git status` empty), classes built from it (core, MEBN plug-in, learning module), `--require-citable` (engine block of `memory/h9-memory.json`: `citable` true, `allow_old_core` false, core, plug-in and harness commits all `7996f19cc`, `core_has_2109_min_fill`, `core_has_2151_restarts`, `core_has_2124_tolerance` and `plugin_has_2093` true, pruner `bayes-ball`, no `-Dh9.pruner`), heavyrun `--max-gb 20`, `-Xmx19g`. **The set is the one the merged commit regenerates** (R38): `python -m mebn_learning.h9 OUT` with default seeds, 20 theories, 200 cases, 1000 queries, 0 cases not drawn (11.21% of 1784 query worlds accepted, attempts per case mean 8.92, maximum 392; `worlds.json` in the data PR). `h9dir-sha256.txt` lists its 263 files; the data PR's `resources/h9` hash-equals that list and `h9_regen_check` says IDENTICAL on it. `pruneProbe` was never set in the sizes, memory, compare or sizing runs (it is null by default); it was set only in `prune/`. Every folder has the `h9dir-sha256.txt` of its input; the sha256 of every file here is in `SHA256SUMS`.

| folder | what | result |
|---|---|---|
| `memory/` | sizes pass (`h9-sizes.*`) and R27 memory run, 1000 queries | 1000 ok; peak footprint 0.68 GB; largest clique of any query **262,144 cells** (about twice the previous L of 130,000; none above 1,048,576) |
| `compare/` | hub vs direct form, all 1000 queries | 1000 compared; none above the bar; worst hub vs direct 8.9e-07, hub vs learner 7.7e-07, direct vs learner 2.7e-07; unchecked, learner_mismatch, direct_only, not_built empty |
| `sizing-seeds-22-41/` | build and triangulation only, development seeds 22 to 41 (all qualify: `seeds.json`; theories `h9-22` to `h9-41`) | largest clique 4,194,304 cells; none above 10,000,000 |
| `prune/` | R31, old route pruner vs Bayes-ball, 2000 (query, form) pairs, old pruner bounded to 120 s | 1997 identical; 3 `timed_out` (h9-09:case-05:4, h9-09:case-08:0, h9-09:case-08:4, count form; new pruner about 2 ms, old one passed the bound): not different, undecided |
| `r31-unpruned/` | R31's fallback for those 3: Bayes-ball pruner vs `-Dh9.pruner=off`, count form | all fit (peak footprint at most 0.28 GB; unpruned cliques 124,416 to 1,119,744 cells); posterior differences 5.96e-08, 8.94e-08, 1.19e-07 (bar 1e-6) |

Cause of the count form's margin (four queries above 5e-07 against the learner, worst h9-14:case-06:4 at 7.68e-07): the hub-vs-direct differences are whole multiples of the float32 spacing 2^-24 (15, 10, 9 and 7 steps) and the core's tables are float32; consistent with accumulated float32 rounding along the count chains, not isolated by a double-precision run. No code, bar or form changed.

`engine-diffstat-08f75d254-7996f19cc.txt` is `git diff --stat 08f75d254 7996f19cc` for `src/` (core), `modules/unbbayes.prs.mebn` and `modules/unbbayes.learning.mebn`, without the `resources/h9` data files: the engine moved since the previous L run (the data-set replacement is the data PR). The L, R28 and R31 here belong to this commit's engine.

Not in this folder: the three `h9-sizes`-pass logs and the heavyrun logs (they hold local paths); the confirmatory draw is not here and was not touched.
