<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Dependency to JUnit in old protege jars](https://sourceforge.net/p/unbbayes/wiki/Dependency%20to%20JUnit%20in%20old%20protege%20jars/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-04-25  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Ran the Linux and macOS command in the folder unzipped from a build of `main` (2aa972a71, core 4.22.19-SNAPSHOT) with Java 21 (Temurin 21.0.13) on macOS: UnBBayes started with `junit-4.12.jar` on its class path. `pom.xml` uses JUnit 4.12 (scope `test`), `src/assembly/dist.xml` excludes it from the zip, and the Maven Central link answers (same SHA-1 as the jar Maven downloads). The Windows command was not run, and no Protégé ontology was opened.

# Dependency to JUnit in old protege jars

Old versions of protege seem to depend on classes of JUnit, even when *not* running test units.

This may cause a `ClassNotFoundException` when opening an ontology in UnBBayes (which uses protege internally).
We saw that such cases may happen when trying  to  load some inconsistent OWL ontology.

Distributions of UnBBayes will NOT include JUnit because of the following reasons:

* License incompatibility: JUnit is under the Eclipse Public License, while UnBBayes is under the [LGPL v3](license.md).
* JUnit is a framework for testing programs during the development phase, so it should not be included in a distribution anyway.

(When you build the core from source, JUnit is a test dependency in `pom.xml`, and `src/assembly/dist.xml` leaves it out of the zip.)

Nevertheless, if you really need to run UnBBayes with JUnit enabled, then you can follow the steps below:

1. Download the JAR file of JUnit. Version 4.12, the one the core's tests use (`pom.xml`), is suggested: [junit-4.12.jar on Maven Central](https://repo1.maven.org/maven2/junit/junit/4.12/junit-4.12.jar).

2. Place the downloaded file (`junit-4.12.jar`) in the same folder as UnBBayes (the folder with `unbbayes-<version>.jar`, `lib/` and `plugins/`).

3. Start UnBBayes from that folder with the following command, replacing `<version>` with the version in the name of your jar file:

    === "Linux and macOS"

        ```sh
        java -cp "unbbayes-<version>.jar:junit-4.12.jar:lib/*" unbbayes.Main
        ```

    === "Windows"

        ```bat
        java -cp "unbbayes-<version>.jar;junit-4.12.jar;lib/*" unbbayes.Main
        ```

    The classpath separator is `:` on Linux and macOS and `;` on Windows. Keep the quotes, so that the
    shell does not expand `lib/*` (Java expands it to every jar in `lib/`).

The above procedure will start UnBBayes with JUnit in the classpath.
