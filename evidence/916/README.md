# Plug-in re-verification for the alpha (#916)

Evidence for issue #916: every supported plug-in and module re-verified on `main` at 912bf80b7
(2026-12-08), with the method used for 4.38.64 (#408). This branch only holds evidence; it is not meant
to be merged.

Machine: Mac (Apple silicon), Temurin 21.0.13, Maven 3.10.2. GUI runs used the window-placement agent;
screenshots are painted by the components (`printAll`), light theme only.

## What was run

| Check | Command | Result | Log |
|---|---|---|---|
| Build core and modules, load each ZIP | `tools/plugin-check/check-plugins.sh` | ok=27 failed=0 skipped=1 | [check-plugins.log](logs/check-plugins.log) |
| GUI tutorial pages' numbers, with a display | `mvn -f modules/pom.xml surefire:test -Dtest='*PageTest'` + core `unbbayes.docs.*PageTest` | 26 classes, 0 failures | [page-tests-display.log](logs/page-tests-display.log) |
| Same, headless | the same with `-Djava.awt.headless=true` set at JVM start | 26 classes, 0 failures; Prowl2RlPageTest skips itself (needs a display) | [page-tests-headless.log](logs/page-tests-headless.log) |
| API tutorials on the installed ZIPs, with a display | `tools/plugin-check/run-api-tutorials.sh` | ok=25 failed=0 | [api-tutorials-display.log](logs/api-tutorials-display.log) |
| Same, headless | the same with `-Djava.awt.headless=true` | ok=25 failed=0 | [api-tutorials-headless.log](logs/api-tutorials-headless.log) |
| GUI tutorial steps, driven in-process | `tools/docs-screenshots/capture.sh <Scenario>` on each plug-in's installed download | 25 scenarios, 0 failures, 128 screenshots | `logs/gui-*.log`, [screenshots/](screenshots/) |
| First-network CLI through the launcher | `sh unbbayes.sh -n examples/bn/net/asia.net -i evidence.txt -q T -q L -q B` | T, L, B match the page | [launcher-first-network.txt](logs/launcher-first-network.txt) |
| Module unit tests, with a display | `mvn -fae -f modules/pom.xml test` | 3 modules fail, see below | [module-tests-display.log](logs/module-tests-display.log), [rerun](logs/module-tests-rerun-with-931.log) |

## Results

| Plug-in or module | Version | Load | Page test (display / headless) | API tutorial | GUI steps | Module tests | Result |
|---|---|---|---|---|---|---|---|
| Core (unbbayes) | 4.38.66-SNAPSHOT | base download | FirstNetwork, Tutorial, FileFormats, InfluenceDiagram: pass / pass | ConvertFormats, MakeADecision OK | FirstNetwork, InfluenceDiagram, FileFormats OK; launcher OK | (core suite not in scope) | pass |
| unbbayes.learning | 1.5.10-SNAPSHOT | OK | pass / pass | LearnFromData OK | LearningTutorial OK | `bWithMdl` fails on macOS only, also on 4.38.64 | **#779** |
| unbbayes.learning.incrementalLearning | 1.2.5-SNAPSHOT | OK | pass / pass | UpdateWithNewData OK | OK | pass | pass |
| unbbayes.datamining | 1.2.8-SNAPSHOT | OK | pass / pass | LearnDecisionTree OK | OK | pass | pass |
| unbbayes.prs.bn.incrementalJT | 1.0.4-SNAPSHOT | OK | pass / pass | IncrementalCompile OK | OK | pass | pass |
| unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm | 2.0.2-SNAPSHOT | OK | pass / pass | MostProbableExplanation OK | OK | pass | pass |
| unbbayes.prs.bn.inference.extension.NoisyMax | 0.1.3-SNAPSHOT | OK | pass / pass | NoisyMaxFever OK | OK | pass | pass |
| unbbayes.simulation.montecarlo.sampling | 1.1.2-SNAPSHOT | OK | ApproximateInference: pass / pass | ApproximateInference OK | OK (three ZIPs, as the page says) | pass | pass |
| unbbayes.simulation.likelihoodweighting.inference | 1.2.0-SNAPSHOT | OK | (same page) | (same program) | (same scenario) | pass | pass |
| unbbayes.simulation.sampling.GibbsSampling | 1.3.3-SNAPSHOT | OK | (same page) | (same program) | (same scenario) | pass | pass |
| unbbayes.prs.msbn | 1.1.4-SNAPSHOT | OK | pass / pass | StarTrekMSBN OK | OK | pass | pass |
| unbbayes.prs.oobn | 1.3.5-SNAPSHOT | OK | pass / pass | StarTrekOOBN OK | OK | pass | pass |
| unbbayes.oobn.resources.ja | 1.1.0-SNAPSHOT | OK | no tutorial | — | — | pass | pass |
| unbbayes.prs.mebn | 1.20.19-SNAPSHOT | OK | pass / pass | MebnQuery OK | OK | pass | pass |
| unbbayes.prs.mebn.ssbn.noisymax | 0.0.3-SNAPSHOT | OK | pass / pass | MebnNoisyMax OK | OK | pass | pass |
| unbbayes.prs.mebn.simulation.sampling.GibbsSampling | 0.1.4-SNAPSHOT | OK | pass / pass | MebnGibbs OK | OK | pass | pass |
| unbbayes.prs.mebn.ontology.prowl2.textmode | 1.0.3-SNAPSHOT | OK | pass / pass | Prowl2Query OK | OK | pass | pass |
| unbbayes.gui.mebn.ontology.protege | 1.2.12-SNAPSHOT | OK | pass / pass | ProtegeQuery OK | OK | pass | pass |
| unbbayes.gui.mebn.prowl2rl (softprwol) | 1.0.8-SNAPSHOT | OK | pass / skipped by design | Prowl2RlQuery OK | OK against GraphDB 10.8.5: 70.12 %, as the page | pass | pass |
| unbbayes.prs.medg | 0.0.5-SNAPSHOT | OK | pass / pass | MedgDecision OK | OK | pass | pass |
| unbbayes.metaphor | 1.2.2-SNAPSHOT | OK | pass / pass | MetaphorDiagnosis OK | OK (with AFIN) | pass | pass |
| unbbayes.metaphor.afin | 1.2.1-SNAPSHOT | OK | pass / pass | AfinDiagnosis OK | (same scenario) | pass | pass |
| unbbayes.prs.mln | 1.0.6-SNAPSHOT | OK | pass / pass | ReadMln OK | steps 1–3 OK (step 4 needs PostgreSQL, not run) | pass | pass |
| unbbayes.prs.prm | 0.1.1-SNAPSHOT | OK | pass / pass | PrmQuery OK | OK | pass | pass |
| unbbayes.prs.prm.ru (prm2) | 0.2.4-SNAPSHOT | OK | no page test | PrmRuSchema OK | PrmRuTutorial OK | don't run on Maven 3.10 (JUnit 4.10); the 13 DB tests need MySQL (CI has it) | **#931** (PR #932) |
| unbbayes.prs.sbn (plug-in, CLI, server) | 0.1.3-SNAPSHOT | OK | pass / pass | SubjectiveNetwork OK | OK | JUnit 4.11, same as PRM.ru; pass with the fix | **#931** (PR #932) |
| unbbayes.model.umpst (pomc) | 1.1.6-SNAPSHOT | OK | pass / pass | ModelRequirements OK | OK | pass | pass |
| unbbayes.plugin.module.stub | 1.0.0 | OK | — | — | — | pass | pass |
| unbbayes.prs.mebn.ssbn.ssmsbn | 1.0.0 | not a plug-in (SKIP by design) | — | — | — | pass | pass |
| MarkovEngine | 1.6.14 | not a plug-in | — | — | — | pass (108); in CI `testUnderflows` is flaky, #703 | pass |
| OptimizerUtils | 1.3.0 | not a plug-in | — | — | — | 2 errors here: no `Rscript` on this Mac; CI (with R) passes them | pass (CI) |
| unbbayes.plugins.examples.helloworld, unbbayes.sample.helloworld | — | templates | — | — | — | build, no tests | pass |
| unbbayes.server.springframework.boot | 0.0.1-SNAPSHOT | not a plug-in (Shou's) | — | — | — | pass | pass |

Notes:

- Prowl2Tutorial prints `NoClassDefFoundError: com/toedter/calendar/JDateChooser -- PluginUtilities.isLoadableClass()`
  twice: Protégé 3.2's optional widget scan (`protege-owl-3.2.jar`, unchanged since 4.38.64). The scenario
  completes and its page test passes.
- Headless had to be set at JVM start (`JAVA_TOOL_OPTIONS`): set as a Maven `-D` property it came after the
  window-placement agent had started AWT, so those JVMs still had a display.
