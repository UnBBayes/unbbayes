# Modules imported from SVN

Everything in SourceForge SVN `trunk` except `trunk/UnBBayes` (the core, which is the root of this
repository) was imported here with its full history (issue #140). Each folder keeps its SVN name, and
each imported commit keeps its `git-svn-id` line, so `git log -- modules/<name>` shows that project's
SVN history.

SVN on SourceForge remains the canonical repository until the maintainers decide otherwise. Commits
made in SVN after r4715 are not here yet.

Two database passwords (MLN modules) were replaced by `REDACTED` in every imported revision.

## Building the modules

`modules/pom.xml` is an aggregator (#148): it lists the modules that build against the current core,
and Maven builds them in dependency order. It is not their parent, so each module can still be built
alone with `-f modules/<name>/pom.xml`. The core is not part of it; install the core first:

```sh
mvn -B -DskipTests install                       # the core, at the repository root
mvn -B -DskipTests install -f modules/pom.xml    # the 30 modules below
```

Tests (some open windows, so use a display or `xvfb-run` on Linux):

```sh
xvfb-run -a mvn -B test -f modules/pom.xml -fae -Dmaven.test.failure.ignore=true
```

`MarkovEngineBruteForceTest` (MarkovEngine) is not in the default run: its brute-force comparisons take
from seconds to well over 10 minutes each, and print a lot. Run it, or one of its tests, explicitly (#162):

```sh
xvfb-run -a mvn -B test -f modules/pom.xml -pl MarkovEngine -Dtest=MarkovEngineBruteForceTest
xvfb-run -a mvn -B test -f modules/pom.xml -pl MarkovEngine -Dtest='MarkovEngineBruteForceTest#testDEF5Points'
```

Its `testFilesWithResolutionSingleEngine` waits for input in a dialog, so it is skipped unless
`-DmarkovEngine.bruteForce.interactive=true` is also given.

Jars that are not in Maven Central and that the modules already kept (in `mvn_lib/`, `mln_lib/`) are
served from a module-local repository, `<module>/lib/repository`, as the core and
`unbbayes.prs.mebn` already did.

## Build status (r4715 + #148)

Checked on Linux with OpenJDK 21.0.13 and Maven 3.9.11, with an empty local Maven repository: core
4.22.19-SNAPSHOT installed, then `mvn -B -DskipTests install -f modules/pom.xml`. "Before" is each
module built alone (`mvn -DskipTests package -f modules/<name>/pom.xml`) on the #140 import, same
machine. Before: 9 of the 36 poms built; now 27 folders (30 Maven projects) build.

| Module | Before | Now | Tests (run / failed / errors / skipped) | Notes |
|---|---|---|---|---|
| unbbayes.learning | yes | yes | 11 / 0 / 0 / 4 | |
| unbbayes.metaphor | no | yes | no tests | Java 1.5 -> 1.8 |
| unbbayes.metaphor.afin | yes | yes | no tests | |
| unbbayes.prs.bn.incrementalJT | yes | yes | 1 / 0 / 0 / 0 | |
| unbbayes.prs.bn.inference.extension.NoisyMax | yes | yes | 13 / 0 / 0 / 0 | |
| unbbayes.prs.msbn | yes | yes | 3 / 0 / 0 / 0 | |
| unbbayes.prs.mebn | yes | yes | 158 / 0 / 0 / 0 | tests rewrite `src/test/resources/mebn/StarTrek_result.owl` |
| unbbayes.prs.prm | no | yes | 6 / 0 / 0 / 0 | Java 1.5 -> 1.8 |
| unbbayes.prs.mln | no | yes | no tests | tuffy.jar from `lib/repository` |
| unbbayes.simulation.montecarlo.sampling | yes | yes | 8 / 0 / 0 / 0 | tests write CSV files into the module folder |
| unbbayes.plugins.examples.helloworld | no | yes | no tests | core 4.17.8 -> current |
| unbbayes.sample.helloworld | no | yes | no tests | pom repaired; artifactId now `unbbayes.sample.helloworld` |
| unbbayes.server.springframework.boot | yes | yes | 3 / 3 / 0 / 0 | `testIndex` expects a literal `<html>`; two tests are "Not implemented yet" |
| unbbayes.learning.incrementalLearning | no | yes | 1 / 0 / 0 / 0 | |
| unbbayes.datamining | no | yes | 11 / 1 / 0 / 0 | plot and miglayout jars from `lib/repository`; BOM removed from one source; `DiscretizationTest...Batch3aSampleNA` fails; tests write files into the module folder |
| unbbayes.prs.sbn (+ plugin, cli, server) | yes (parent only) | yes | 29 / 0 / 0 / 0 | the sub-projects are listed in the aggregator, their parent does not list them |
| unbbayes.prs.oobn | no | yes | 1 / 0 / 0 / 0 | |
| unbbayes.oobn.resources.ja | no | yes | no tests | |
| unbbayes.simulation.likelihoodweighting.inference | no | yes | 3 / 0 / 0 / 0 | |
| unbbayes.simulation.sampling.GibbsSampling | no | yes | no tests | |
| unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm | no | yes | 22 / 0 / 0 / 1 | |
| MarkovEngine | no | yes | 108 / 10 / 2 / 0 (without `MarkovEngineBruteForceTest`) | `MarkovEngineBruteForceTest` waits for input in a dialog and hangs the run; 11 of the 12 failures are test resources that are not in the repository |
| OptimizerUtils | no | yes | 27 / 5 / 5 / 0 | data/expectation mismatches, "Invalid number of samples: 30", two `OutOfMemoryError`s (default heap) |
| unbbayes.prs.mebn.ssbn.noisymax | no | yes | no tests | |
| unbbayes.prs.mebn.ssbn.ssmsbn | no | yes | no tests | |
| unbbayes.prs.mebn.ontology.prowl2.textmode | no | yes | 43 / 0 / 4 / 0 | `SaveBNInPROWLSSBNTest` loads `http://www.pr-owl.org/pr-owl-ssbn.owl` from the network |
| unbbayes.prs.mebn.simulation.sampling.GibbsSampling | no | yes | 1 / 0 / 1 / 0 | `2Groups.ubf` test resource rejected as "invalid pr-owl format" |
| unbbayes.prs.prm.ru | no | no | | does not compile: `GUIPotentialTable` was removed from the core (#154) |
| unbbayes.pomc/pomcPlugin | no | no | | does not compile: `Graph.setLabel` not implemented, ISO-8859-1 source (#155) |
| unbbayes.pomc/generationOfPOPlugin | no | no | | needs the Protege module (#156) and the fixes of #155 |
| unbbayes.gui.mebn.ontology.protege | no | no | | Protege 4.1 beta artifacts are missing (#156) |
| unbbayes.prs.medg | no | no | | depends on unbbayes.gui.mebn.ontology.protege (#156) |
| unbbayes.prs.mebn.softprwol | no | no | | depends on unbbayes.gui.mebn.ontology.protege (#156) |
| edu.gmu.scicast.mebn.questionGenerator | no | no | | depends on unbbayes.gui.mebn.ontology.protege (#156) |
| unbbayes.io.xmlbif.version7 | no | no | | needs the PROGNOS `gmmNode` plug-in, not in the repository (#157) |
| unbbayesplugin.hmlp | no | no | | needs `prognos.unbbayesplugin.continuous`, not in the repository (#157) |
| UnBBayes Server, UnBBayesServerEJBProject, unbbayes.prs.mln.old | no | no | | no pom.xml (2003 / 2012 projects) |

"No tests": the module's only test source is `UnBBayesMainDelegator` (a launcher, not a test).
Modules that do not build keep their pom updates (current core, Java 1.8), so they fail on their real
blocker. Test failures, the interactive test and tests that write into the source tree are listed in #160.

## Follow-ups

- SVN `branches/` (6) and `tags/` (25).
- CI for the aggregator (#132 builds the core).
- Decide which of the modules that do not build to revive or archive (PLUG-20).
- Keeping GitHub in sync with SVN while SVN stays canonical.
- The plug-in backlog (PLUG-01…27) can now be fixed here.
