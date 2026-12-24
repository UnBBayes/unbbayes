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
mvn -B -DskipTests install -f modules/pom.xml    # the 36 Maven projects below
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

Protege 4.1 (its editor, OWL API 3.1 and HermiT 1.3.1) is not in Maven Central either: Central starts
at Protege 4.2 and OWL API 3.3 (#156). `unbbayes.gui.mebn.ontology.protege` already keeps the jars it
runs with (the Protege 4.1.0 build 213 bundles in `src/test/resources/protege`, which `dist.xml`
ships, and their nested libraries in `mvn_lib/Protege_4.1_beta/lib`). Its sub-project
`protege-libs` installs those files into the local Maven repository under the `guess:*` coordinates
the poms use, so they are not copied a second time. The aggregator builds it first; to build the
plug-in alone, install `unbbayes.gui.mebn.ontology.protege/protege-libs/pom.xml` before it.

## Checking that plug-ins load from their ZIPs

`tools/plugin-check/check-plugins.sh` installs each module's plug-in ZIP into a fresh unpacked download and
checks that it loads, the way users install it (#409). See `tools/plugin-check/README.md`. CI runs it on
every push.

## Build status (r4715 + #148)

Checked on Linux with OpenJDK 21.0.13 and Maven 3.9.11, with an empty local Maven repository: core
4.22.19-SNAPSHOT installed, then `mvn -B -DskipTests install -f modules/pom.xml`. "Before" is each
module built alone (`mvn -DskipTests package -f modules/<name>/pom.xml`) on the #140 import, same
machine. Before: 9 of the 36 poms built; now 32 folders (36 Maven projects) build. The three
Protege 4.1 rows were added by #156 (checked with `clean install` after removing the Protege and
module artifacts from the local repository; the other artifacts were already there).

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
| unbbayes.prs.prm.ru | no | yes | 17 / 0 / 13 / 0 | `GUIPotentialTable` -> `GUIPotentialTableFactoryImpl`; xercesImpl 2.0.2 excluded; editor images packaged (#154); plug-in id `unbbayes.prs.prm.ru`, so it can be installed next to `unbbayes.prs.prm` (#176); the 13 errors need a MySQL server on `localhost:3306` |
| unbbayes.prs.mln | no | yes | no tests | tuffy.jar from `lib/repository` |
| unbbayes.simulation.montecarlo.sampling | yes | yes | 8 / 0 / 0 / 0 | tests write CSV files into the module folder |
| unbbayes.plugins.examples.helloworld | no | yes | no tests | core 4.17.8 -> current; the plug-in template: `mvn package` builds its ZIP (#329) |
| unbbayes.sample.helloworld | no | yes | no tests | pom repaired; artifactId now `unbbayes.sample.helloworld`; older copy of the template, see its README.txt (#329) |
| unbbayes.pomc/pomcPlugin | no | yes | no tests | `UMPSTProject` implements `Graph.getLabel`/`setLabel`; `Resources_pt.java` converted to UTF-8 (#155) |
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
| unbbayes.learning.mebn | no | yes | 41 / 0 / 0 / 0 | internal, not shipped until 0.5.0 (#1756): the Java side of `python/mebn-learning`; new, written for this reactor |
| unbbayes.prs.mebn.editor | no | yes | 11 / 0 / 0 / 0 | not shipped before MEBN 2.0 (#2206): the new MEBN editor; new, written for this reactor |
| unbbayes.prs.mebn.ssbn.ssmsbn | no | yes | no tests | |
| unbbayes.prs.mebn.ontology.prowl2.textmode | no | yes | 43 / 0 / 4 / 0 | `SaveBNInPROWLSSBNTest` loads `http://www.pr-owl.org/pr-owl-ssbn.owl` from the network |
| unbbayes.prs.mebn.simulation.sampling.GibbsSampling | no | yes | 1 / 0 / 1 / 0 | `2Groups.ubf` test resource rejected as "invalid pr-owl format" |
| unbbayes.gui.mebn.ontology.protege (+ protege-libs) | no | yes | 8 / 0 / 6 / 0 | Protege 4.1 jars installed by `protege-libs` (#156); the 6 errors are tests whose ontologies import `http://www.pr-owl.org/pr-owl2.owl` from the network (blocked in the sandbox used); tests write `felix-cache/` into the module folder |
| unbbayes.prs.medg | no | yes | 4 / 0 / 1 / 0 | core added as `provided` (not inherited from the Protege module); the error imports `http://www.pr-owl.org/pr-owl-decision.owl` from the network; tests write `logs/` into the module folder |
| unbbayes.prs.mebn.softprwol | no | yes | no tests | core added as `provided`; Protege versions aligned with the Protege module; its `central` redefinition now uses https; the test sources are `main` programs (`TripleStoreConnectionTest` has an ISO-8859-1 character) |
| unbbayes.pomc/generationOfPOPlugin | no | no | | its dependencies resolve now (#156); does not compile: the fixes of #155 (`Graph.setLabel`, ISO-8859-1 source) and `java.security.acl`, removed in Java 14; same `groupId:artifactId` as pomcPlugin |
| edu.gmu.scicast.mebn.questionGenerator | no | no | | its Protege dependencies resolve now (#156); needs the Tuuyi ontology client jars kept in `mvn_lib/tuuyi` (not in its pom, licence unknown) and the servlet API; with them, `FullSSBNGenerator` still calls `getMediator()`, which the current `unbbayes.prs.mebn` no longer has |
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

## Checking the plug-in descriptors against the poms

`unbbayes.tools.PluginDescriptorCheck` (#332) reads every `plugin.xml` under `plugins/` and `modules/` and
fails when a module's own plug-in version is not its pom version without `-SNAPSHOT`, when its library names
another jar version than the pom, when a `plugins` folder holds two descriptors with the same id, or when a
copy of a plug-in (for example the core's `unbbayes.io.NetIO`) is at another version than the original. It
runs with the core's tests, so CI runs it. Locally, from the repository root:

```sh
xvfb-run -a mvn -q test -Dtest=PluginDescriptorCheckTest
```

Drifts that exist today are listed in `tools/plugin-check/descriptor-baseline.txt`; a drift that is not listed
fails the test, and so does a listed drift that was fixed (delete its line). To list every drift, run
`java -cp target/test-classes unbbayes.tools.PluginDescriptorCheck . --all`.

Copies of the core plug-in (`unbbayes.util.extension.core`) in a module's `plugins` folder are development stand-ins, each pinned on purpose to the core version it was written for (see `tools/release/set_versions.py`, #475), so they are never reported as stale. A module's own plug-in version is written by `set_versions.py` together with its pom, so the documented way of bumping a version (`tools/release/versions.txt`, then `set_versions.py`) keeps this check green. The baseline file is one shared list: when two pull requests each delete a line of it, expect a trivial merge conflict and keep both deletions.
