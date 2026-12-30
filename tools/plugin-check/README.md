# Plug-in load check

`check-plugins.sh` checks that every plug-in works **the way users install it**: as a ZIP extracted into the
`plugins` folder of an unpacked UnBBayes download (issue #409, release bar #408). Runs from an IDE or from
Maven put every class on the class path, so they hide packaging mistakes such as a `plugin.xml` that names a
jar the build doesn't make.

```sh
tools/plugin-check/check-plugins.sh            # build the core download and every module's ZIP, then check
tools/plugin-check/check-plugins.sh --no-build # check the ZIPs already built
```

For each module that `modules/pom.xml` builds, the script:

1. extracts the module's ZIP, and the ZIPs of the plug-ins it imports, into a fresh copy of the download;
2. runs `unbbayes.tools.PluginLoadCheck` (in `src/test/java`). It starts the plug-in framework (JPF) as
   UnBBayes does, then checks three things:
   - each of the ZIP's plug-ins is registered;
   - JPF's integrity check reports no error;
   - every class its extensions name loads through the plug-in's own class loader.

### Both plug-in loaders (#2395)

```sh
tools/plugin-check/check-plugins.sh --loader both   # also jpf or own; without it, UnBBayes' default loader (its own)
```

With `both`, each download is checked once with JPF's loader and once with ours, and the two must agree: the verdict,
which plug-ins start, the file that every class named by a `plugin.xml` or seen in more than one place comes from, and
what `getResource` and `getResources` give for resources in more than one place. A difference prints
`DIFF plug-in …, class …: loader jpf gives …; loader own gives …` and fails the check, also for a known failure. One more
download holds every ZIP together. To compare on Java 25 too, run it again with `JAVA_HOME` pointing there.

`--loader together` is the light form that pull requests use, to save CI time: each ZIP is checked with UnBBayes' own
loader alone, and the two loaders are compared only in the download with every ZIP. The nightly Build runs `both`.

It prints `OK`, `FAIL` with the reasons, or `SKIP` (a ZIP without `plugin.xml`, i.e. a stand-alone program),
and lists modules that produce no ZIP. It exits 1 if a plug-in fails. On a laptop it takes under 20 seconds
after Maven has its dependencies. CI runs it in the `plugins` job of `.github/workflows/build.yml`.

Everything goes into `target/plugin-check/` (one folder per checked ZIP, with the JVM's `check.err`). The load checks
run one per processor, at most 4 at a time, each on its own copy of the download (#2753); `PLUGIN_CHECK_JOBS=1` runs
them in turn.

Before loading a ZIP, the check looks for two versions of the same jar in one folder, such as
`…GibbsSampling-1.2.1-SNAPSHOT.jar` next to `…GibbsSampling-1.3.3-SNAPSHOT.jar`. Then which class runs
depends on class-path order. Any jar in two versions fails the check:

- one of this repository's own jars (the core or a module): old builds were packed (#684). Each module's
  `dist.xml` packs only `${project.build.finalName}.jar` from `target/`, so a build without `clean` can't
  ship old versions any more;
- a third-party library in `lib/`: two dependencies bring different versions of it (#685). Keep the one
  the code needs and exclude the other in the module's `pom.xml`, as the Protégé and PR-OWL 2 RL modules do
  for `activation` and `org.osgi.core`.

It also fails if a ZIP or the core's download holds the MEBN 2.0 editor (`modules/unbbayes.prs.mebn.editor`), as a jar of
its own or inside another UnBBayes jar. The editor is built and tested with the other modules, but ships only with
MEBN 2.0 (#2877). The release that ships it takes this check out.

## Known failures

`known-failures.txt` lists plug-ins that are known to fail, one per line with the open issue that
fixes them (for example `unbbayes.prs.medg #453`). The check reports them as **KNOWN** and still
passes, so CI stays green while the fix is open. When a listed plug-in loads again, the check fails
with **FIXED** until its line is removed, so the list can't go stale. Add a line only together
with an open issue.

## Against the released core (release kit)

Everything above uses the core of the checkout. Users have a **released** core, and main's can hide a gap: SBN 0.2.0
needed a library that only main's core had, so it didn't start on 4.49.0 (#2334). `check-released-core.sh` checks that
plug-in ZIPs link against a released core (#2335): every class, method and field that a plug-in's own code names must
be in the JDK, that core, the libraries its `plugin.xml` declares, or a plug-in it imports.

```sh
tools/plugin-check/check-released-core.sh 4.50.0 <plug-in zip>...             # downloads that core once, SHA-256 checked
tools/plugin-check/check-released-core.sh unbbayes-4.50.0.zip <plug-in zip>...  # or a ZIP you have
```

**When to run it, for every release that ships or carries plug-ins:** on the final ZIPs, before the first-use runs and
again if a ZIP is rebuilt. Use the released core each plug-in names in its notes ("Needs core …") or, in its pom, as
`unbbayes.core.release`; run it once per core if they differ. Give the ZIPs of the plug-ins it imports too. Keep the
output in the kit. It takes about 2 seconds for 16 ZIPs and exits 1 with what is missing and which class needs it.

On a `release/*` branch, and in a pull request into one, `check-plugins.sh` runs it by itself
(`check-released-core.sh --release-branch`) for each module whose version is final, against the `unbbayes.core.release` of
its pom, else the newest release; on a core release branch, against the core just built. Snapshots are not checked.

What it doesn't see: classes that code looks up by name (`check-plugins.sh` loads those of the extensions), gaps
inside third-party libraries, and code that links but behaves differently on that core. The first-use runs are for those.
`test-check-released-core.sh` has its tests.

## API tutorials

`run-api-tutorials.sh` checks that each plug-in also **runs** the way an API tutorial tells readers to use it
(issue #443, release bar #408 step 3b). Run it after `check-plugins.sh`, which leaves one installed download
per ZIP in `target/plugin-check/check/`:

```sh
tools/plugin-check/run-api-tutorials.sh               # every docs/tutorials/*-api.md
tools/plugin-check/run-api-tutorials.sh learning-api  # only the pages whose name contains this text
```

Each API page names its plug-in, main class and arguments in a marker, for example
`<!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData args=modules/unbbayes.learning/examples/Chest_Clinic.txt -->`.
A program that needs several plug-ins names them all, separated by commas and no spaces
(`plugin=unbbayes.simulation.sampling.GibbsSampling,unbbayes.simulation.likelihoodweighting.inference`): it runs
on the first one's installed download, with the plug-in jars of the others added to the class path (#416).
The script takes the program from the page's ```` ```java title="LearnFromData.java" ```` block, compiles it
against that plug-in's installed download (`unbbayes.jar` in a release download or `unbbayes-<version>.jar` in a build, `lib/*` and every jar in `plugins/`), runs it
from the repository root, and compares what it prints with the page's ```` ```text title="Output" ```` block.
It prints `OK` or `FAIL` with a diff per page and exits 1 if any page fails. Its files go into
`target/api-tutorials/<page>/`. Most programs share one JVM, a class loader each; those that need Java options, a
display or `System.exit` have a JVM of their own and run beside it (#2753; `API_TUTORIAL_OWN_LANE=0` runs them after
it, `API_TUTORIAL_ONE_BY_ONE=1` gives every program its own JVM). CI runs it in the `plugins` job, after the module tests that check the GUI
tutorial pages (`*PageTest`).

## Descriptor check (source files)

`unbbayes.tools.PluginDescriptorCheck` (issue #332) needs no build: it compares the `plugin.xml` files in the
repository with the poms and with each other. It runs as `PluginDescriptorCheckTest` in the core's tests; the
drifts that exist today are in `descriptor-baseline.txt`. See "Checking the plug-in descriptors against the
poms" in `modules/README.md`.

## Extension check (source files)

`unbbayes.tools.ExtensionConnectionCheck` (issue #1249) needs no build either. The loader (as JPF did) **leaves out** an
extension that uses a parameter its extension point does not declare, or that breaks a parameter's multiplicity: the
panel, menu entry or algorithm is just not offered, and every other test stays green (pull request #645 lost three
Noisy-MAX tabs that way). The check registers the core's shipped `plugins/unbbayes.core/plugin.xml` with the
descriptors of one `plugins` folder at a time (the core's, and each module's) in the loader's registry, as UnBBayes does
at start, and reports each extension that is not connected to its point, with the reason (the undeclared parameter,
or the multiplicity). It runs as `ExtensionConnectionCheckTest` in the core's tests; `extension-baseline.txt` lists
the known cases (none today) and can only shrink. To run it by hand, with the test classes on the class path:
`java unbbayes.tools.ExtensionConnectionCheck <repository root>`.
