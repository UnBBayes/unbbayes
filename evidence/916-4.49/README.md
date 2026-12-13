# Plug-in re-check for 4.49.0 (#916)

Evidence for issue #916: every supported plug-in and module re-checked on `main` at **0cbbcc048** (2026-12-13 UTC),
after the riders merged (Assistant alpha 2, Learning 1.14.14, plug-ins P1). Same method as the alpha 1 run on
912bf80b7 (branch `verify/916-plugins`, `evidence/916/`). This branch only holds evidence; it is not meant to be merged.

Machine: Mac (Apple silicon), Temurin 21.0.13, Maven 3.10.2. GUI runs used the window-placement agent and
`apple.awt.UIElement`; screenshots are painted by the components (`printAll`), light theme only. Headless runs set
`-Djava.awt.headless=true` in `JAVA_TOOL_OPTIONS`, so it holds from JVM start.

**Baseline.** The PM named 4.48.85's own re-check (#1027) as the baseline, but no check-plugins run was recorded for
4.48.85 (#1027, #1375, #1378 and #1032 have none). The comparison below is with the alpha 1 run on 912bf80b7, the
latest full run.

## What was run

| Check | Command | Result | vs 912bf80b7 | Log |
|---|---|---|---|---|
| Build core and modules, load each ZIP | `tools/plugin-check/check-plugins.sh` | ok=27 failed=0 known=0 skipped=1 | same | [check-plugins.log](logs/check-plugins.log) |
| GUI tutorial pages' numbers, with a display | modules `surefire:test -Dtest='*PageTest'` + core `unbbayes.docs.*PageTest` | 29 classes (22 modules + 7 core), 0 failures | 26 → 29 classes | [modules](logs/pagetests-display.log), [core](logs/corepages-display.log) |
| Same, headless | the same, headless | 29 classes, 0 failures; Prowl2RlPageTest skips itself (needs a display) | same | [modules](logs/pagetests-headless.log), [core](logs/corepages-headless.log) |
| API tutorials on the installed ZIPs, with a display | `tools/plugin-check/run-api-tutorials.sh` | ok=27 failed=0 | 25 → 27 pages | [log](logs/api-tutorials-display.log) |
| Same, headless | the same, headless | ok=27 failed=0 | 25 → 27 pages | [log](logs/api-tutorials-headless.log) |
| GUI tutorial steps, driven in-process | `tools/docs-screenshots/capture.sh <Scenario>` on each plug-in's installed download | 24 of 25 pass; **SbnTutorial fails (#1546)** | new failure | [summary](logs/gui-summary.txt), `logs/gui-*.log`, [screenshots/](screenshots/) |
| First-network CLI through the launcher | `sh unbbayes.sh -n examples/bn/net/asia.net -i evidence.txt -q T -q L -q B` | T, L, B match `docs/get-started/first-network.md` digit for digit | same | [launcher-first-network.txt](logs/launcher-first-network.txt) |
| Module unit tests, with a display | `mvn -fae -f modules/pom.xml test` | 2 modules fail, both need tools this Mac lacks (below) | 3 → 2 | [module-tests-display.log](logs/module-tests-display.log) (summary lines) |

## Findings

- **SbnTutorial (new, #1546).** Since #565 (PR #1369), Virtual Evidence Learning no longer claims `.net` files, so
  UnBBayes no longer asks which module opens `intruder.net`. `docs/tutorials/sbn.md` step 2 (and `docs/pt/sbn.md`) and the
  scenario still expect that question. The scenario takes the reader dialog for it, then waits for a second dialog until its
  time-out. The plug-in itself is fine: it loads, `SbnPageTest` passes with a display and headless, and its API tutorial passes.
  This is a tutorial mismatch, not a plug-in failure. Under #916's rule it blocks the RC until the page and scenario match.
- PR-OWL 2 RL ran against GraphDB 10.8.5 (Docker, localhost only) and shows the page's **70.12 %** for
  `isSuspiciousProcurement__procurement1 = true` ([05-ssbn.png](screenshots/Prowl2RlTutorial/05-ssbn.png)).
- Fixed since 912bf80b7: `unbbayes.learning` `bWithMdl` on macOS (#779) and the SBN module tests on Maven 3.10 (#931) now pass.
- Module tests that still fail, both environment-only and both failing on 912bf80b7 too:
  - `unbbayes.prs.prm2` (PRM.ru): `PathFinderTest` and `PrmCompilerTest` (13 tests) need MySQL. CI has it; this Mac doesn't.
  - optimization utilities: `UserActivitySimulatorTest` (2 tests) runs `Rscript`, which isn't installed here.
- Prowl2Tutorial prints Protégé 3.2's optional `JDateChooser` scan error twice, as on 912bf80b7. The scenario completes.

## Scenario inputs (re-runs)

The first pass (`logs/916-all.sh`, `logs/916-gui.sh`) gave four scenarios wrong inputs. They were re-run with the inputs the
scenarios document (`logs/916-rerun.sh`, plus the two commands at the end of `gui-summary.txt`):
- ApproximateInferenceTutorial needs Logic Sampling, Likelihood Weighting and Gibbs in one download.
- PrmRuTutorial needs the database copy inside a `plugins/` folder.
- Prowl2RlTutorial runs on the `unbbayes.gui.mebn.prowl2rl` download.
- The launcher runs in the unpacked core download.

## Each ZIP (check-plugins)

| ZIP | Load check |
|---|---|
| `unbbayes.datamining-1.2.9-SNAPSHOT-dist` | OK |
| `unbbayes.gui.mebn.ontology.protege-1.2.13-SNAPSHOT-dist` | OK |
| `unbbayes.gui.mebn.prowl2rl-1.0.9-SNAPSHOT-dist` | OK |
| `unbbayes.learning-1.14.11-SNAPSHOT-dist` | OK |
| `unbbayes.learning.incrementalLearning-1.2.6-SNAPSHOT-dist` | OK |
| `unbbayes.metaphor-1.2.3-SNAPSHOT-dist` | OK |
| `unbbayes.metaphor.afin-1.2.2-SNAPSHOT-dist` | OK |
| `unbbayes.model.umpst-1.1.7-SNAPSHOT-dist` | OK |
| `unbbayes.oobn.resources.ja-1.1.1-SNAPSHOT-dist` | OK |
| `unbbayes.plugin.module.stub-1.0.0-dist` | OK |
| `unbbayes.prs.bn.incrementalJT-1.0.5-SNAPSHOT-dist` | OK |
| `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-2.0.4-SNAPSHOT-dist` | OK |
| `unbbayes.prs.bn.inference.extension.NoisyMax-0.1.5-SNAPSHOT-dist` | OK |
| `unbbayes.prs.mebn-1.20.20-SNAPSHOT-dist` | OK |
| `unbbayes.prs.mebn.ontology.prowl2.textmode-1.0.4-SNAPSHOT-dist` | OK |
| `unbbayes.prs.mebn.simulation.sampling.GibbsSampling-0.1.5-SNAPSHOT-dist` | OK |
| `unbbayes.prs.mebn.ssbn.noisymax-0.0.4-SNAPSHOT-dist` | OK |
| `unbbayes.prs.mebn.ssbn.ssmsbn-1.0.0-dist` | SKIP |
| `unbbayes.prs.medg-0.0.6-SNAPSHOT-dist` | OK |
| `unbbayes.prs.mln-1.0.7-SNAPSHOT-dist` | OK |
| `unbbayes.prs.msbn-1.1.5-SNAPSHOT-dist` | OK |
| `unbbayes.prs.oobn-1.3.6-SNAPSHOT-dist` | OK |
| `unbbayes.prs.prm-0.1.2-SNAPSHOT-dist` | OK |
| `unbbayes.prs.prm2-0.2.5-SNAPSHOT-dist` | OK |
| `unbbayes.prs.sbn.plugin-0.2.0-SNAPSHOT-dist` | OK |
| `unbbayes.simulation.likelihoodweighting.inference-1.2.1-SNAPSHOT-dist` | OK |
| `unbbayes.simulation.montecarlo.sampling-1.1.3-SNAPSHOT-dist` | OK |
| `unbbayes.simulation.sampling.GibbsSampling-1.3.4-SNAPSHOT-dist` | OK |
