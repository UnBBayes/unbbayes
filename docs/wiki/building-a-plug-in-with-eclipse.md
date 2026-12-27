<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Building a plug-in with Eclipse](https://sourceforge.net/p/unbbayes/wiki/Building%20a%20plug-in%20with%20Eclipse/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-27  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Followed this page on a fresh `git clone`, branch `build/148-modules-aggregator` (c7e9c3f53, PR #161: core 4.22.19-SNAPSHOT, UnBBayes-MEBN 1.19.15-SNAPSHOT), with an empty local Maven repository, Java 21 (Temurin 21.0.13), Maven 3.10.2, macOS. Every command ran; `modules/pom.xml` needed `lib/install_repository.sh` first (see below). The zip, unzipped into `plugins/` of a build of `main`, loads, and `mvn exec:java` starts UnBBayes with the plug-in (`plug-in started - unbbayes.prs.mebn@1.19.15` in the log). The **File > New > MEBN** menu and the IDE section were not checked.

**Contents**

- [Building an existing UnBBayes plug-in project with Maven](#building-an-existing-unbbayes-plug-in-project-with-maven)
  - [Getting the source code](#getting-the-source-code)
  - [Installing the UnBBayes core in your local Maven repository](#installing-the-unbbayes-core-in-your-local-maven-repository)
  - [Libraries that are not in Maven Central](#libraries-that-are-not-in-maven-central)
  - [Building the plug-in](#building-the-plug-in)
  - [Running the plug-in from its source code](#running-the-plug-in-from-its-source-code)
  - [Using an IDE](#using-an-ide)

# Building an existing UnBBayes plug-in project with Maven

This page will guide users (developers) about how to get the source code of a plug-in project of UnBBayes and build it with
[Apache Maven](https://maven.apache.org/). The core and the plug-ins are Maven projects, so they build the same way from the
command line and from any IDE that opens Maven projects.
Examples in this page will be about the UnBBayes-MEBN plug-in (`unbbayes.prs.mebn`).

You need [Git](https://git-scm.com/), a JDK 21 or later and Maven 3 (the same as for
[building the core](../get-started/install.md#option-b-build-from-the-source-code)).

!!! note "The plug-ins are in this repository after PR #144"
    The plug-ins used to live in SourceForge SVN (`trunk/<plug-in>`). [PR #144](https://github.com/UnBBayes/unbbayes/pull/144)
    imports them under `modules/<plug-in>/`, and [PR #161](https://github.com/UnBBayes/unbbayes/pull/161) adds
    `modules/pom.xml`, which builds the ones that build against the current core; `modules/README.md` in that pull
    request lists which modules build. Until they are merged, the paths below exist only on their branches
    (`feat/140-svn-import` and `build/148-modules-aggregator`).

## Getting the source code

Clone the repository. The core is at its root and the plug-ins are under `modules/`:

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
git checkout build/148-modules-aggregator   # only until PR #144 and PR #161 are merged
```

The UnBBayes-MEBN plug-in is `modules/unbbayes.prs.mebn`.

## Installing the UnBBayes core in your local Maven repository

Plug-in projects declare a dependency to the UnBBayes core (`org.unbbayes:unbbayes`), often to an unreleased
(`-SNAPSHOT`) version, which is not in any public Maven repository. Build the core and install it in your local
Maven repository first, from the root of the repository:

```sh
mvn -DskipTests install
```

The version installed is the one in the core's `pom.xml`. If a plug-in's `pom.xml` asks for another version of the core,
change one of them so that they match.

The same holds for plug-ins that depend on other plug-ins (for example `unbbayes.prs.mebn.ontology.prowl2.textmode`
depends on `unbbayes.prs.mebn`): install the plug-in they depend on first, with `mvn -DskipTests install` in its folder.
`modules/pom.xml` (PR #161) does this for you, in dependency order:

```sh
mvn -DskipTests install                      # the core
(cd lib && sh install_repository.sh)         # JPF, see below
mvn -DskipTests install -f modules/pom.xml   # the modules that build
```

Without the second command, Maven 3.10.2 stops at `unbbayes.prs.mln` with `Could not find artifact
org.unbbayes.thirdparty:jpf:jar:1.5.0-unbbayes.1`: Maven reuses a jar from its local repository only for projects that declare the
repository it came from, and the core's JPF jar came from the core's `lib/repository`. `install_repository.sh`
installs that jar as a local one, which every project can use. (`modules/README.md` reports the same build without
this step on Maven 3.9.11.)

## Libraries that are not in Maven Central

Some libraries (for example JPF, PowerLoom, Protégé 3.2) are not available in Maven repositories on the internet.
The core and the plug-ins keep them in an in-project Maven repository, `lib/repository/`, declared in their `pom.xml`
(`<repositories>`), so Maven finds them without any manual step. `lib/install_repository.sh` and `lib/install_repository.bat`
install them into your local Maven repository (run them from the `lib/` folder), which modules that use JPF without
keeping a copy need (see above).

??? note "Older versions: `mvn install:install-file`"
    **Older versions** of the plug-ins kept these jars in a `mvn_lib/` folder and needed them installed by hand,
    as described in the `README.txt` of each plug-in project. For UnBBayes-MEBN this was:

    ```sh
    # in mvn_lib/powerloom
    mvn install:install-file -DgroupId=guess -DartifactId=powerloom -Dversion=1.0 -Dpackaging=jar -Dfile=powerloom.jar
    mvn install:install-file -DgroupId=guess -DartifactId=stella -Dversion=1.0 -Dpackaging=jar -Dfile=stella.jar
    # in mvn_lib/protege
    mvn install:install-file -DgroupId=guess -DartifactId=protege -Dversion=3.2 -Dpackaging=jar -Dfile=protege.jar
    # in mvn_lib/protege/edu.stanford.smi.protegex.owl
    mvn install:install-file -DgroupId=guess -DartifactId=iri -Dversion=2.4 -Dpackaging=jar -Dfile=iri.jar
    mvn install:install-file -DgroupId=guess -DartifactId=jena -Dversion=2.4 -Dpackaging=jar -Dfile=jena.jar
    mvn install:install-file -DgroupId=guess -DartifactId=protege-owl -Dversion=3.2 -Dpackaging=jar -Dfile=protege-owl.jar
    # in mvn_lib/unbbayes/jpf
    mvn install:install-file -DgroupId=guess -DartifactId=jpf -Dversion=1.5 -Dpackaging=jar -Dfile=jpf-1.5.jar
    ```

    Some modules imported by PR #144 still have a `mvn_lib/` folder; PR #161 serves their jars from
    `<module>/lib/repository` instead.

## Building the plug-in

From the plug-in's folder (or from anywhere, with `-f modules/unbbayes.prs.mebn/pom.xml`):

```sh
cd modules/unbbayes.prs.mebn
mvn clean
mvn -DskipTests package assembly:single
mvn -DskipTests install
```

The 1st command cleans up any garbage in the output (`target/`) folder. The 2nd command builds in `target/` a jar file
(`unbbayes.prs.mebn-<version>.jar`) and a zip file (`unbbayes.prs.mebn-<version>-dist.zip`) that looks just like the
binary distributions published on SourceForge: unzip it into the `plugins/` folder of an UnBBayes installation
(see [Installing the MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md#3-install-unbbayes-mebn-plug-in)).
The 3rd command installs the jar into your local Maven repository, so that it can be found when you build other projects
that depend on it.

The zip is described by the plug-in's `dist.xml`. Older instructions, and the `README.txt` of the core and of each
plug-in ("CREATING A RELEASE"), use `mvn assembly:assembly -Dmaven.test.skip=true`: that goal only works because the
`pom.xml` files pin maven-assembly-plugin 2.5.5, and it was removed in version 3 of the plug-in. `assembly:single` does
the same with both versions.

## Running the plug-in from its source code

Each plug-in project has a small launcher in its test sources, `src/test/java/UnBBayesMainDelegator.java`
(for UnBBayes-MEBN: `modules/unbbayes.prs.mebn/src/test/java/UnBBayesMainDelegator.java`). It turns on debug mode and
calls `unbbayes.Main`. UnBBayes looks for plug-ins in the `plugins/` folder of the **working directory**, so run it from
the plug-in's folder, whose `plugins/` folder has the descriptors (`plugin.xml`) of the core and of the plug-in:

```sh
cd modules/unbbayes.prs.mebn
mvn test-compile exec:java -Dexec.mainClass=UnBBayesMainDelegator -Dexec.classpathScope=test
```

The UnBBayes window opens with the plug-in loaded (for UnBBayes-MEBN, **File > New > MEBN**). With debug mode on,
the console shows `[DEBUG]` lines; the plug-ins that JPF starts (`plug-in started - unbbayes.prs.mebn@1.19.15`)
appear when Log4j finds a configuration (for `unbbayes.prs.mebn`, a `log4j.properties` inside its Jena 2.4 jar; see
[Running UnBBayes in debug mode](running-unbbayes-in-debug-mode.md#log4j)).

## Using an IDE

Any IDE with Maven support (Eclipse with m2e, IntelliJ IDEA, NetBeans, VS Code with the Java extensions) can open the core
and the plug-ins: import or open the folder's `pom.xml` as a Maven project. To debug a plug-in, run or debug
`UnBBayesMainDelegator` (in `src/test/java`, default package) as a Java application, with the plug-in's folder as working
directory.

If you open the core and the plug-in in the same workspace, IDEs can resolve the dependency to the core from the
workspace instead of the local Maven repository (in Eclipse: *Maven > Enable workspace resolution*). Then a change in the core is seen by the plug-in without running
`mvn install` again. After changing a `pom.xml`, ask the IDE to reload the Maven project
(in Eclipse: *Maven > Update project*, with *Force Update of Snapshots/Releases*).
