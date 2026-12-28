# What Java 21 and 25 break

Status: **Done (inventory)** · Issue: #1433 · Release: core-5.0 (M0) · Owner: Core team

Core 5.0 raises the minimum to Java 21 ([versioning.md](versioning.md) §5). This page lists every library
and call that Java 21 or 25 breaks, or that a later Java will, with the issue that handles each.

## In short

- **The core, the modules in the build and the MCP server compile for Java 21, and their tests give the same
  results on JDK 21 and 25.** All 28 plug-ins the load check covers load on both.
- **Four things fail on both versions.** One affects people today, because the desktop packages ship
  Java 21: XMLBIF files with a picture don't open (#3119). The others are Protégé 4.1's layout saver
  (#1436), the SBN REST server once it's compiled for 21 (#3120) and an unused class (#3121).
- **The rest works today** but uses something that is marked for removal or no longer maintained.
- **Our main code has no SecurityManager calls.** The builds confirm the correction in `versioning.md` §5.

## The list

### Fails on Java 21 and 25

| Library or call | Where it's used | What happens | Migration | Issue |
|---|---|---|---|---|
| JaxMe 0.5.1: `sun.misc.BASE64Decoder` and `BASE64Encoder`, removed in Java 9 | core, reading XMLBIF 0.4 to 0.6 | a file with a picture (`mmedia`) stops with `NoClassDefFoundError`; other files load | our own converter on `java.util.Base64`; doesn't need to wait for 5.0 | #3119 |
| Protégé 4.1's mdock 1.0.0: `com.sun.org.apache.xml.internal.serialize`, closed to other code | PR-OWL 2 plug-in: Protégé saving its window layout (`ViewsPane.saveViews`) | `IllegalAccessError`, seen in the running Protégé | `Add-Exports` for that package in the core jar's manifest (tried as a launch option, it works), or with the OWL stack | #1436 |
| Spring Boot 2.7.6 | SBN REST server | compiled for 21, it doesn't start: "Unsupported class file major version 65". Compiled for 8 it isn't affected | done: Spring Boot 2.7.18; compiled for 21, the server starts and its tests pass on 21 and 25 | #3120 |
| Private field of `java.io.ObjectOutputStream` | data mining, `DebuggingObjectOutputStream`; nothing uses it | the class can't load (`InaccessibleObjectException`) | remove the class | #3121 |

### Works on 21 and 25, but has to move

| Library or call | Where it's used | What we saw, and the risk | Migration | Issue |
|---|---|---|---|---|
| Felix 2.0.4: reflection into `java.security` and `java.net` | PR-OWL 2 plug-in | works only because we open both packages, [see below](#what-we-open-in-the-jdk) | goes when Felix goes | #1436 |
| JPF 1.5 (our `1.5.0-unbbayes.1`) | core, the plug-in loader | every plug-in loads, and JPF needs no `--add-opens`. Its `StandardPluginLifecycleHandler` still calls `AccessController.doPrivileged`, which is marked for removal and works on both; our copy of `StandardPluginClassLoader` no longer does | none needed: our own loader replaces JPF in 5.0 | #1434, #2395 |
| Felix 2.0.4: SecurityManager, `Policy`, `AccessController` | PR-OWL 2 plug-in | `setSecurityManager` fails on both, but Felix calls it only when `org.osgi.framework.security` is set, and we don't set it | a check that keeps it off | #1437 |
| OWL API 3.1, Protégé 4.1, HermiT; Caffeine 2.6.1, Guava 22 and jsonld-java with `sun.misc.Unsafe` | PR-OWL 2 modules | tests pass; JDK 25 warns about Caffeine | see [mebn-java-21-25.md](mebn-java-21-25.md) | #1436 |
| Protégé 3.2 (`JApplet`, `sun.rmi.server.LoaderHandler`), Jena 2.4 | PR-OWL 1 (MEBN) | tests pass; we don't use Protégé's server or applet | replace the PR-OWL 1 stack | #345 |
| log4j 1.2 | only inside Protégé 4.1's own bundle, see [below](#log4j-12) | no Java break; end of life | goes with Protégé 4.1 (#1436) | #1382 |
| Boxed constructors, `finalize()`, the Motif look and feel | core, data mining, learning, others | all work; all are marked for removal | plain replacements | #3122 |
| FlatLaf 3.8 (native library), protobuf 4.36.1 (`sun.misc.Unsafe`) | core; PRM 2 | JDK 25 warns about FlatLaf; protobuf was found by the scan only | a manifest line; a newer protobuf | #3123 |
| Language level: `--release 21` | the core; the modules still compile for Java 8 (SBN: 11), MCP for 17 | core and modules compile with it, with no source change | the core is at 21. A plug-in follows in the pull request of its version for 5.0, MCP with its first version on 5.0. Until then, what they call from the core uses no newer type, such as a record | #1327 |
| Plug-in check on JDK 21 and 25 | release gate | 28 load, 1 skipped, on both | repeat before 5.0 ships | #1438 |

## How it was checked

A Mac, Temurin 21.0.13.1 and 25.0.5.1, `main` on 2026-12-23. Everything was compiled with
`-Dmaven.compiler.release=21`, which overrides the poms.

| Part | Java 21 | Java 25 |
|---|---|---|
| Core | 2,241 tests, none fail, 2 skipped | none fail, 5 skipped |
| Modules | 1,920 tests, 16 fail | the same 16 |
| MCP server | 170 tests, none fail | the same |
| Web server | 397 tests, 84 errors | the same |
| Plug-in check (`check-plugins.sh`) | 28 load, 1 skipped | the same |

- **Module failures:** 1 is the SBN server above. The other 15 come from the machine: 2 need R
  (`UserActivitySimulatorTest`), and 13 are the PRM tests that need MySQL (`PrmCompilerTest`,
  `PathFinderTest`).
- **Web server errors:** all 84 need Docker, which wasn't running. Those tests still have to run on JDK 25;
  the web server already targets Java 21.
- **The 3 extra skips on 25** are `StartupHostLookupTest`, which uses a SecurityManager to watch for
  lookups. Java 24 removed it, so on 25 nothing checks this. #1437 should decide on a replacement.
- **Libraries:** 271 different jars from the desktop download, the plug-in zips and the servers were
  scanned with JDK 25's `jdeps --jdk-internals` and `jdeprscan --release 25 --for-removal`. The failing
  calls were then run on both versions.
- **Programs:** UnBMiner opens its window on both, and the Protégé launcher opens an ontology on both (#1437).

**Not covered:** clicking through the programs on JDK 25, Windows and Linux, and the modules that no build
includes. Those were only read:

| Module | Why it isn't built | Java 21 |
|---|---|---|
| `edu.gmu.scicast.mebn.questionGenerator` | doesn't compile on any version (#2415) | not known |
| `unbbayes.io.xmlbif.version7` | needs a plug-in that isn't in the repository (#157) | uses JaxMe with pictures too, so probably has the bug of #3119 |
| `unbbayesplugin.hmlp` | needs a plug-in that isn't in the repository (#157) | not known |
| `unbbayes.pomc/generationOfPOPlugin` | a variant of `pomcPlugin` that doesn't compile | imports `java.security.acl.Group`, removed in Java 14 |
| `UnBBayes Server`, `UnBBayesServerEJBProject`, `unbbayes.prs.mln.old` | old code without a pom | only searched for the calls in this list: the second has 30 boxed constructors (#3122) |

## What we open in the JDK

The checks above ran with these switches on, so they can't show the need for them.

| Switch | Where it's set | Why |
|---|---|---|
| `Add-Opens`: `java.security` and `java.net` of `java.base` | core jar's manifest, desktop packages, test options of the Protégé plug-in, SoftPR-OWL and MEDG | Felix 2.0.4 calls protected members of both. Without the switch Protégé doesn't start on 21 or 25: "Unable to start system bundle" |
| `Add-Exports`: `com.apple.eawt.event` of `java.desktop` | core jar's manifest, the Mac packages | pinch to zoom on a Mac (`MacGestures`). Without it only the zoom is lost, so there is nothing to migrate |

## Found by the scan, no action

These jars name old calls that UnBBayes doesn't reach, or that still work and are only marked for removal:

- BeanShell's `AWTConsole` (`java.awt.peer`), and the applets in Xalan, JGraphT and JavaHelp;
- JGoodies Looks' Windows theme, and Logback 0.9.28's `sun.reflect.Reflection`, whose class still loads;
- `AccessController`, `getSecurityManager` or `finalize()` in Derby, Xerces, Xalan, the Commons libraries,
  HttpClient and others. On Java 25 `getSecurityManager` returns null and `doPrivileged` runs the code.

## log4j 1.2

No module depends on log4j 1.x any more (`dependency:tree` on 2026-12-27, #1382). The core is clean since 4.50.0: it bans
`log4j:log4j` (#1735). Old `org.apache.log4j` calls in the plug-ins go to Log4j 2 through the core's `log4j-1.2-api`, and
`tools/checks/log4j1.py` keeps log4j 1.x from coming back.

| Where it came from | Now |
|---|---|
| core 4.49.0, which nine modules were built with (1.2.17) | they are built with a core from 4.50.0 on |
| commons-logging 1.1, in two modules (1.2.12) | removed: they didn't use it |
| the PR-OWL 2 Protégé plug-in's own dependency, also for MEDG and prowl2rl (1.2.16) | removed: Protégé 4.1 gets the package from the core |

**One copy is left:** Protégé 4.1's bundle `org.protege.common.jar` has log4j 1.2.14 inside. Nothing loads it:
in UnBBayes, all of Protégé's bundles get the package from the core. It goes with Protégé 4.1 (#1436).

## The old `mvn_lib` copies

No module's build reads the old core and Protégé 3.2 copies in `mvn_lib/`. Two uses of such folders are
left: `protege-libs` installs five Protégé 4.1 jars from its own `mvn_lib/`, and the question generator's
Eclipse `.classpath` names two Tuuyi jars. The catalog file in `unbbayes.pomc` also points at ontologies
there.
