# MEBN and PR-OWL on Java 21 and 25: spike and decision

Status: **Decided (spike result)** · Issue: #1772 · Release: mebn-1.22.0 · Owner: MEBN team

## Question

PR-OWL 2 runs on an old OWL stack: OWL API 3.1 and Protégé 4.1 (2010) on Felix 2.0.4 in
`unbbayes.gui.mebn.ontology.protege`, and OWL API 5.1.11 with HermiT in
`unbbayes.prs.mebn.ontology.prowl2.textmode`. PR-OWL 1 still uses Protégé 3.2 and Jena 2.4. Before
mebn-1.24.0 moves the PR-OWL 2 modules to Java 21 and 25 (#1436), we wanted to know what breaks today.
We also had to decide what comes first inside mebn-1.24.0: #1436 (Java 21/25 for the OWL stack) or
#344 (merge the two PR-OWL 2 implementations).

## Answer in short

- **Nothing breaks on Java 21 or 25 today.** Every test of the four MEBN and PR-OWL modules passes on
  both JDKs. Every example opens the same way on both. All of them compile with `--release 21`.
- **The risks are latent.** They sit in old bundled jars and are listed below, each with its issue.
- **Decision: #344 goes first, then #1436.** The reasons are at the end.

## What was run

Mac, Temurin 21.0.13 and 25.0.5, from `main` at the spike's branch point. Core 4.49.0-SNAPSHOT was built
from the same commit.

| Check | Java 21 | Java 25 |
|---|---|---|
| Tests of `unbbayes.prs.mebn` | 193 pass | 193 pass |
| Tests of `unbbayes.prs.mebn.ontology.prowl2.textmode` (OWL API 5) | 72 pass | 72 pass |
| Tests of `unbbayes.gui.mebn.ontology.protege` (Protégé 4.1, Felix, OWL API 3) | 25 pass | 25 pass |
| Tests of `unbbayes.prs.mebn.softprwol` (PR-OWL 2 RL) | 14 pass | 14 pass |
| The 40 `.ubf` examples under `examples/mebn`, opened with the PR-OWL 1 and the PR-OWL 2 reader | 38 open, 2 fail | the same 38 and 2 |
| The four modules compiled with `--release 21` (on JDK 25) | n/a | compiles, 9 for-removal warnings |
| `edu.gmu.scicast.mebn.questionGenerator` | does not compile | does not compile (same errors) |

The examples were opened by a throwaway harness that calls `UbfIO.loadMebn` and
`UbfIO2ForPROWLInOWL2.loadMebn` on each file. The harness is not part of the code. Headless queries
on these examples come with #358, and the golden tests with #1771.

We also scanned the bundled jars with `jdeps --jdk-internals` and `jdeprscan --for-removal` (JDK 25).

## Failures and their causes

None of these depends on the JDK: each fails the same way on 21 and 25.

| What fails | Cause | Issue |
|---|---|---|
| `examples/mebn/Asia/asia3.ubf` does not open with either reader | `categoricalStateClass` is null while reading the file: an example or reader defect | #2413 |
| `examples/mebn/ProcurementRedFlags/ProcurementRedFlags.ubf` does not open with the Protégé module's PR-OWL 2 reader | The file was written by the textmode module's OWL API 5 code (#1983), whose tests open it. The OWL API 3 reader can't, and `UbfIO2` drops the reason | #2414 (error kept), #344 (one reader) |
| The SciCast question generator doesn't compile | `javax.servlet` and its generated Tuuyi client classes are missing. The module isn't in `modules/pom.xml`, so no build covers it | #2415 |

## Latent risks (they don't fail today)

| Where | What | When it would bite | Issue |
|---|---|---|---|
| Felix 2.0.4 (`protege/bin/felix.jar`) | `Felix.init()` calls `System.setSecurityManager`, which always throws from Java 24 (JEP 486) | Only if the launch property `org.osgi.framework.security` is set. `ProtegeBundleLauncher` never sets it, and `ProtegeBundleLauncherNewerJavaTest` keeps it that way | #1437 |
| Felix 2.0.4 URL handlers | Wrap the JVM's handlers by reflection, which Java 9+ forbids | Already off (`felix.service.urlhandlers=false`, #585). The same test keeps it off | none |
| Caffeine 2.6.1 (comes with OWL API 5.1.11, textmode) | Calls `sun.misc.Unsafe::objectFieldOffset`. Java 25 prints a "terminally deprecated" warning | When the JDK removes those `Unsafe` methods (JEP 471 / 498). A newer OWL API brings a newer Caffeine | #1436 |
| Protégé 3.2 (PR-OWL 1) | Uses `javax.swing.JApplet` (for removal) and the JDK internal `sun.rmi.server.LoaderHandler` | When the Applet API is removed (after 25). The RMI class is only reached in Protégé's server mode, which we don't use | #345 |
| HermiT, Jena 2.4, Equinox supplement | `AccessController` and `finalize()` (both for removal) | `AccessController` still works as a no-op on 24+. `finalize()` is still called up to 25 | #1436, #345 |
| Our own code | 9 boxed-primitive constructors (`new Boolean(…)`, `new Integer(…)`) in `softprwol` and the Protégé module | When those constructors are removed | #1436 |

## Decision: #344 first, then #1436

1. **Java 21/25 doesn't force an early #1436.** Nothing fails, and the `--release 21` build works now.
   #1436 is still needed, but no breakage puts it first.
2. **#344 makes #1436 smaller.** #344 keeps the textmode module (OWL API 5) as the only PR-OWL 2
   reader and writer. The Protégé module's own OWL API 3 copy goes away: `OWLAPICompatiblePROWL2IO`
   (about 5,200 lines) and `OWL2KnowledgeBase` (about 5,000). If #1436 came first, it would port that
   copy to a newer OWL API only for #344 to delete it. After #344, #1436 covers the Protégé 4.1 editor
   bundles, Felix and the OWL API 5 line.
3. **#344 fixes a user-visible problem now.** A PR-OWL 2 file made by one module can't be opened by
   the other (ProcurementRedFlags). Moving to Java 21 changes nothing a user sees.
4. **Core 5.0 is not held up.** core-5.0 needs mebn-1.24.0 for its Java 21 baseline. Since the PR-OWL
   modules already build with `--release 21` and pass on 21 and 25, a small `--release 21` change can
   land early if core-5.0 needs it before #1436 is done.

What would change this decision: a PR-OWL 2 test or example that fails on Java 21 or 25 (then #1436
goes first), or #344 turning out much bigger than its L estimate.

## How to repeat the spike

```sh
# per JDK, with the window-placement JAVA_TOOL_OPTIONS on a Mac
mvn -f modules/pom.xml -pl unbbayes.prs.mebn,unbbayes.gui.mebn.ontology.protege/protege-libs,\
unbbayes.gui.mebn.ontology.protege,unbbayes.prs.mebn.ontology.prowl2.textmode,unbbayes.prs.mebn.softprwol \
  -am -fae test
mvn -f modules/pom.xml -pl <same modules> -am -Dmaven.compiler.release=21 -DskipTests clean test-compile
jdeprscan --release 25 --for-removal <jar>; jdeps --jdk-internals <jar>
```

CI already runs core on Java 25 and checks that each plug-in loads from its ZIP there (the
`newer-java` job). The module tests above run on Java 21 only in CI.
