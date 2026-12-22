<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Using UnBBayes as API](https://sourceforge.net/p/unbbayes/wiki/Using%20UnBBayes%20as%20API/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-15  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    On a fresh `git clone` (`main` at 2aa972a71, core 4.22.19-SNAPSHOT), Java 21 (Temurin 21.0.13), Maven 3.10.2, macOS: ran both Maven commands of [Building JAR files](#building-jar-files-from-the-newest-source-code), then compiled a copy of `SimpleTextMode.java` and a save/load program (`NetIO`, `XMLBIFIO`, `DneIO`) against `unbbayes-<version>.jar` and `lib/*` of the zip, and ran them. `TextModeRunnerTest` passes in `modules/unbbayes.prs.mebn` (PR #161). Not checked: the PR-OWL 2 sample, because that plug-in does not build from source yet ([#156](https://github.com/UnBBayes/unbbayes/issues/156)).

# Using UnBBayes as API

**Contents**

- [Using UnBBayes as API](#using-unbbayes-as-api)
  - [Downloading the jar files](#downloading-the-jar-files)
    - [Building JAR files from the newest source code](#building-jar-files-from-the-newest-source-code)
  - [Setting up the classpath](#setting-up-the-classpath)
  - [Sample codes](#sample-codes)
    - [Sample codes for UnBBayes core](#sample-codes-for-unbbayes-core)
      - [The Junction Tree Algorithm](#the-junction-tree-algorithm)
      - [Saving and loading the Bayesian Network models](#saving-and-loading-the-bayesian-network-models)
    - [Sample codes for UnBBayes-MEBN](#sample-codes-for-unbbayes-mebn)
      - [Sample codes for UnBBayes-PR-OWL2](#sample-codes-for-unbbayes-pr-owl2)
    - [Important notes:](#important-notes)


This page describes how to use UnBBayes API in a separate java project by including UnBBayes' jar files into the new project's classpath.
This is one way of reusing UnBBayes' binary (jar) files in third-party applications.


If you'd like to reuse UnBBayes' binary/code by developing plug-ins for UnBBayes instead, then please check ["My first plug-in" wiki page](my-first-plug-in.md).


*Note*: Current binaries (the core `unbbayes-<version>.zip` and one `<plug-in>-<version>-dist.zip` per plug-in, PR-OWL 2 included) are published on [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases). The older releases this page was written for are the [UnBBayes core files](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/) (last release there 4.22.18), the [UnBBayes-MEBN plug-in](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/) (1.18.14) and the [PR-OWL 2 plug-in](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/) (1.2.7), all on SourceForge. Links to code in this page point to the source in this repository: the core on `main`, and the plug-ins under `modules/`, which [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) imports (until it is merged, those paths are given as text, not links).

Please, also note that:

1. The UnBBayes core files add support for classic discrete Bayesian networks and influence diagrams. 
    * Only the JAR files of UnBBayes core are required to access the API for basic discrete Bayesian networks and influence diagrams.
    * UnBBayes core does not include classes and methods for Bayesian learning and other advanced features. For instance, please refer to "[UnBBayes-Learning](unbbayes-learning.md)" for Bayesian learning features.

2. The UnBBayes-MEBN plug-in adds support for Multi-Entity Bayesian networks and Probabilistic Web Ontology Language version 1.  
    * UnBBayes-MEBN requires UnBBayes core (i.e., **all** JAR files of UnBBayes core and UnBBayes-MEBN are required to access the API functionalities of UnBBayes-MEBN from your Java project).  [\[1\]](#footnote1) 
    * UnBBayes-MEBN is NOT required if you only intend to use classic discrete Bayesian networks and influence diagrams.

3. The PR-OWL 2 plug-in (UnBBayes-PR-OWL2) adds support for Probabilistic Web Ontology Language version 2. 
    * UnBBayes-PR-OWL2 requires UnBBayes core AND UnBBayes-MEBN (i.e., **all** JAR files of UnBBayes core, UnBBayes-MEBN, and UnBBayes-PR-OWL2 are required to access the API functionalities of UnBBayes-PR-OWL2; its `pom.xml` depends on `unbbayes.prs.mebn`, and its `plugin.xml` imports the `unbbayes.prs.mebn` plug-in). [\[1\]](#footnote1)
    *  UnBBayes-PR-OWL2 is NOT required if you only intend to use classic discrete Bayesian networks and influence diagrams.
    *  UnBBayes-PR-OWL2 is NOT required if you only intend to use Multi-Entity Bayesian networks and Probabilistic Web Ontology Language version 1, **without** the advanced OWL2 and Description Logic integration features of PR-OWL 2.


<span id="footnote1" style="font-size:x-small">\[1\] Literally **all** JAR files should be included in your classpath, including those in the "lib" and "plugins/*/lib" directories.
</span>


-----


## Downloading the jar files

The first step is to prepare all the necessary jar files.

The rule of thumb is to download the ZIP distribution files (i.e., the [ZIP files of a release on GitHub](https://github.com/UnBBayes/unbbayes/releases)) for the UnBBayes core and all the plug-ins for the features you want to access in your application.

The distribution files will typically contain multiple jar files spread over multiple directories. Please remember that (in general) **ALL** those JAR files must be placed in your classpath for accessing UnBBayes and its plug-ins as API/library.

The distributions (ZIP files) can be found under the following link:
[https://github.com/UnBBayes/unbbayes/releases](https://github.com/UnBBayes/unbbayes/releases)
(releases up to core 4.22.18 are in the [SourceForge files](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/)).

If you only need the UnBBayes core (just for handling classic discrete Bayesian Networks and influence diagrams), then a shortcut is to
simply download `unbbayes-<version>.zip` from the current core release, linked from the [download page](https://unbbayes.org/download/#products). This is the UnBBayes core. 


If you also need to include the functionalities offered by the plug-ins, then you'll also need to download the respective plug-ins as well as all associated plug-ins it depends to (i.e., the plug-in dependency tree).


For instance, if you'd like to use the plug-in for supporting [Probabilistic Web Ontology language version 2](http://pr-owl.org/) (which depends on UnBBayes-MEBN plug-in), then you'll also need to download the following plug-ins:


* The PR-OWL 2 plug-in itself: `unbbayes.gui.mebn.ontology.protege-<version>-dist.zip` in the same [release](https://github.com/UnBBayes/unbbayes/releases) (older unofficial versions: <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.2.X/unofficial_versions/>)

* The UnBBayes-MEBN plug-in (the dependency): `unbbayes.prs.mebn-<version>-dist.zip` in the same [release](https://github.com/UnBBayes/unbbayes/releases) (older versions: <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/>)

### Building JAR files from the newest source code

Instead of downloading the default JAR files published in the website, you may alternatively build JAR files from the newest source code to ensure you have access to the latest features and bugfixes. This is often useful when you migrate to newer versions of the Java Runtime Environment, because some features may not work as expected in newer Java versions.

The general procedure would be to:

1. Clone the repository with [Git](https://git-scm.com/): `git clone https://github.com/UnBBayes/unbbayes.git`. The core is at the root of the repository; the plug-ins are under `modules/` (after [PR #144](https://github.com/UnBBayes/unbbayes/pull/144)).

2. Build the project with [Apache Maven](https://maven.apache.org/) (UnBBayes and its plug-ins are Maven projects). For the core, `mvn -DskipTests package assembly:single` writes `target/unbbayes-<version>-dist.zip`, with the same layout as the released zip (see [Install and run](../get-started/install.md#option-b-build-from-the-source-code)). `mvn -DskipTests install` also puts the core in your local Maven repository, which the plug-ins need to build.

    **Maven coordinates (from 4.49.0).** The groupId is `org.unbbayes` (it was `br.unb.cic` up to 4.48.85); the
    artifact ids are unchanged. For the core, after `mvn -DskipTests install`:

    ```xml
    <dependency>
      <groupId>org.unbbayes</groupId>
      <artifactId>unbbayes</artifactId>
      <version>4.49.0-SNAPSHOT</version>
    </dependency>
    ```

    A project that still names `br.unb.cic` only needs that one line changed. Plug-ins keep their artifact ids
    (for example `org.unbbayes:unbbayes.prs.mebn`). Publication to Maven Central is planned for the 4.49.0 release.

3. Include all generated JAR files, and the libraries in the zip's `lib/` folder, into your project's classpath. For the core alone, from the unzipped folder (on Windows, use `;` instead of `:`):

    ```sh
    javac -cp "unbbayes-<version>.jar:lib/*" -d classes MyApp.java
    java -cp "unbbayes-<version>.jar:lib/*:classes" MyApp
    ```

The plug-ins build the same way from their folders under `modules/`, with the core installed first (see [Building a plug-in](building-a-plug-in-with-eclipse.md)). The PR-OWL 2 plug-in (`modules/unbbayes.gui.mebn.ontology.protege`) does not build from source yet, because the Protégé 4.1 beta jars it needs are missing ([#156](https://github.com/UnBBayes/unbbayes/issues/156)); use its released zip.

Please, refer to the wiki page [Building a plug-in](building-a-plug-in-with-eclipse.md) for more details about how to build a plug-in project.

---

## Setting up the classpath

You'll need to extract (unzip) the downloaded zip files to some directory, and copy all jar files to your classpath, **including those present in all sub-directories**.

For instance, if you are only using the UnBBayes core in your project, then you should include to your classpath the following jars:

* unbbayes-{VERSION}.jar
* All the jars in the "lib" folder

If you are also using functionalities in the UnBBayes-MEBN plug-in, the following  jar files should also be included in your classpath:

* unbbayes.prs.mebn-{VERSION}.jar
* All jars in the "lib" folder

Additionally, if you are also using functionalities in the PR-OWL 2 plug-in, the following  jar files should also be included in your classpath:

* unbbayes.gui.mebn.ontology.protege-{VERSION}.jar
* All jars in the "lib" folder
* All jars in the "resources/protege/bin/" folder (if any)
* All jars in the "resources/protege/bundles/" folder (if any)
* All jars in the "resources/protege/plugins/" folder (if any)


You should also copy the "pr-owl" directory, available under the directory you extracted UnBBayes-MEBN plug-in (or under "{Directory you extracted UnBBayes-MEBN plug-in} / resources /") either to the root of your java project, or to the root of your classpath (a class in UnBBayes-MEBN will try to search for the "pr-owl" directory in those two places).

Similarly, you'll need to also copy the "pr-owl" directory, available under the directory you extracted PR-OWL 2 plug-in (or under its "/ resources /" folder) to the same place, overwriting existing files, if present.

While the "pr-owl" directory (which should contain some .owl files that define the PR-OWL schema) are not required for reading an existing ontology file, it is required for creating and saving new PR-OWL ontology files.


---

## Sample codes

### Sample codes for UnBBayes core

The following are sample codes that can be used as examples for accessing the classes and methods of UnBBayes, mainly for handling classic Bayes nets and Influence Diagrams:

[src/main/java/unbbayes/example/](../../src/main/java/unbbayes/example/)


For instance, the code in [SimpleTextMode.java](../../src/main/java/unbbayes/example/SimpleTextMode.java) can be used as an example of how to load a Bayes net, add nodes, compile a junction tree, add hard evidences, add likelihood evidences, propagate the evidences (perform reasoning in order to calculate posterior probabilities), and print the marginal probabilities after propagation.

#### The Junction Tree Algorithm

The default inference algorithm in UnBBayes core for classic discrete Bayesian networks is the Junction Tree Algorithm ([unbbayes.prs.bn.JunctionTreeAlgorithm.java](../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java)). 

An example of how to use it can be found in the following JUnit test:

[unbbayes.prs.bn.TestProbabilisticNetwork#testJunctionTreeAlgorithm()](../../src/test/java/unbbayes/prs/bn/TestProbabilisticNetwork.java#L71)


Please, note that JUnit tests (i.e. Java resources under the src/test/java directory) are available in the source code project (in general, they are NOT included in the binary ZIP distributions).

#### Saving and loading the Bayesian Network models

UnBBayes supports multiple Bayesian Network file formats.

Classes that implement the interface called [unbbayes.io.BaseIO](../../src/main/java/unbbayes/io/BaseIO.java) are responsible for saving or loading network models in general -- not just classic discrete Bayesian Networks, but some complex network models as well. 

Namely, the following methods are responsible for loading and saving network models respectively:

* [public unbbayes.prs.Graph load(java.io.File)](../../src/main/java/unbbayes/io/BaseIO.java#L26): this method loads a [unbbayes.prs.Graph](../../src/main/java/unbbayes/prs/Graph.java) object from a file. 
    * This [Graph](../../src/main/java/unbbayes/prs/Graph.java) object is just a generic graph (a data structure comprising nodes and arcs) and it can be casted to  [unbbayes.prs.bn.ProbabilisticNetwork](../../src/main/java/unbbayes/prs/bn/ProbabilisticNetwork.java) in order to be actually used as a Bayesian Network.

* [public void save(java.io.File, unbbayes.prs.Graph)](../../src/main/java/unbbayes/io/BaseIO.java#L34): this method saves a [unbbayes.prs.Graph](../../src/main/java/unbbayes/prs/Graph.java) object to a file. 
    * Again, this [Graph](../../src/main/java/unbbayes/prs/Graph.java) object is usually an instance of a [unbbayes.prs.bn.ProbabilisticNetwork](../../src/main/java/unbbayes/prs/bn/ProbabilisticNetwork.java) in the case of Bayesian Networks.


The [unbbayes.io](../../src/main/java/unbbayes/io/) package contains some useful classes that implement [unbbayes.io.BaseIO](../../src/main/java/unbbayes/io/BaseIO.java) for saving (a.k.a. exporting) or loading (a.k.a. importing) Bayesian Network models in different formats. For example:

* [NetIO](../../src/main/java/unbbayes/io/NetIO.java): supports the [Hugin](https://www.hugin.com/) NET specification files (".net" extension). This is also the default format in UnBBayes.

* [XMLBIF](../../src/main/java/unbbayes/io/XMLBIFIO.java): supports the XML **B**ayesian Network **I**nterchange **F**ormat (BIF) specification (".xml" extension).

* [DneIO](../../src/main/java/unbbayes/io/DneIO.java): supports the [Netica](https://www.norsys.com/netica.html) DNE specification  (".dne" extension). From the API, `save` writes DNE files as well as `load` reading them (on `main` since PRs #89 and #90; `asia.net` saved as `.dne` and loaded back gave the same marginals). `DneIO` does not list `.dne` among the formats it saves (`getSupportedFileExtensions(false)` returns `null`), so the GUI offers it only for opening. See [Netica DNE](../reference/file-formats.md#netica-dne) for what is read.
 
* [GZIPNetIO](../../src/main/java/unbbayes/io/GZIPNetIO.java): supports a GZIP-compressed [Hugin](https://www.hugin.com/) NET specification files  (".gz" extension).

* [LibDAIFactorGraphIO](../../src/main/java/unbbayes/io/LibDAIFactorGraphIO.java): supports the [LibDAI](https://staff.fnwi.uva.nl/j.m.mooij/libdai/) factor graph specification files (".fg" extension) -- current version can only **export** to factor graph format (no support for loading) .


The [JUnit tests under the unbbayes.io package](../../src/test/java/unbbayes/io/) (i.e., those under the "/src/test/java/unbbayes/io/" directory) are some examples of how to use the above Input/Output classes.

---

### Sample codes for UnBBayes-MEBN

Additionally, the following code (a JUnit test, written in the JUnit 3 style: it extends `junit.framework.TestCase`) is an example of how to access functionalities of UnBBayes MEBN (by using a facade called `unbbayes.TextModeRunner`, in `modules/unbbayes.prs.mebn/src/main/java/unbbayes/TextModeRunner.java`) in order to make inferences in an existing PR-OWL ontology:

`modules/unbbayes.prs.mebn/src/test/java/unbbayes/TextModeRunnerTest.java`

For instance, you may take a look on two methods in `unbbayes.TextModeRunnerTest` and copy-paste their content (with some adjustments, when applicable) to your application as follows:

1. Look at the method `setUp()`, which is an example of how to instantiate and initialize an object of class `unbbayes.TextModeRunner`.

2. Now that you have an instance of `unbbayes.TextModeRunner`, you can trigger a MEBN inference (i.e., query a node) by running the lines of code in `testCallLaskeyAlgorithm()`. You may copy-paste the content of this method in order to query a single node in your MEBN model.
    * Alternatively, if you'd like to query multiple nodes simultaneously (this is a feature available in the API, but not currently present in the GUI), you can copy-paste the content of `testCallLaskeyAlgorithmMultipleQuery()`.

3. At the end of the MEBN reasoning, it should return an instance of a class called [unbbayes.prs.bn.ProbabilisticNetwork](../../src/main/java/unbbayes/prs/bn/ProbabilisticNetwork.java), which is an object that simply represents a classic Bayes net.
    * Once you get to this point, you can manage the [ProbabilisticNetwork](../../src/main/java/unbbayes/prs/bn/ProbabilisticNetwork.java) just like any classic Bayes net, by using the API of UnBBayes core. Please revisit the section [Sample codes for UnBBayes core](#sample-codes-for-unbbayes-core) for examples of how to manage classic Bayes nets.


You can mostly use the default configuration parameters of `unbbayes.TextModeRunner` in your application.


Please, also refer to the JUnit test method `unbbayes.TextModeRunnerTest#testManualFindings()` for an example of how to manually/programmatically insert findings in `unbbayes.TextModeRunner`.

For more information about the API for MEBN findings, please find the wiki page about "[Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md)."


#### Sample codes for UnBBayes-PR-OWL2

Similarly, the following code (a JUnit test, also in the JUnit 3 style) is an example of how to load and perform inference on PR-OWL 2 ontology:

`modules/unbbayes.gui.mebn.ontology.protege/src/test/java/unbbayes/PROWL2TextModeRunnerTest.java`

---

### Important notes:

* Please, note that JUnit tests are source code for specifying an automated test in Java, so it should NOT be accessed directly by your application as an API. Instead, you should just use it as an *example* of how to access the tested classes from your code. 
    * For instance, you may "copy-paste" (and make adjustments, whenever applicable) the lines of code from `TextModeRunnerTest.java` (a JUnit test)
 to your source code, in order to invoke the methods in `TextModeRunner.java` (the class being tested by the JUnit test).
     * JUnit tests (i.e. Java resources under the src/test/java directory) are only available in the source code project: in general, they are NOT included in the JAR/ZIP distributions.

* You may also read the Javadoc comments in the source code to obtain more details about the involved methods and classes. If you open the project in an IDE with Maven support, the IDE should be able to compile it and show the Javadoc comments on-the-fly by hovering the mouse cursor on the class/method names.

* Please, also note that [UnBBayes is currently distributed under the LGPL license](license.md), so you may access and (re)use the API in binary JAR library/files in almost any project, but you can only reuse the source code (e.g., copy-paste lines of code) if your project will also be published under the LGPL, GPL, or [compatible licenses](https://www.gnu.org/licenses/license-list.en.html).
