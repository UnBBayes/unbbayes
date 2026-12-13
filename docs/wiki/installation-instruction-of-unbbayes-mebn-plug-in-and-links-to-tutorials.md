<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](https://sourceforge.net/p/unbbayes/wiki/Installation%20Instruction%20of%20UnBBayes-MEBN%20plug-in%20and%20links%20to%20tutorials/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-27  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); rewritten around building from source, which was run ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Steps 1 to 4 were run on macOS with Java 21 (Temurin): core 4.22.19-SNAPSHOT (`main` e7f4fa50e) and UnBBayes-MEBN
    1.19.15-SNAPSHOT from the `modules/` tree (PR #161) were built with `mvn -DskipTests package assembly:single` (the core
    was already in the local Maven repository, so `mvn install` was not re-run), the
    plug-in's zip was unzipped into the core's `plugins/` folder, and `unbbayes.sh` started without errors. A small
    program using the core's plug-in manager (`UnBBayesPluginContextHolder`) found `unbbayes.prs.mebn` 1.19.15 and
    `unbbayes.io.mebn.UbfIO`, activated the MEBN plug-in and loaded its window class. The "File > New... > MEBN" menu item
    was checked in code, not clicked. The SourceForge downloads (older releases, PR-OWL 2) were not re-installed.

**Contents**

- [Installation Instruction of UnBBayes-MEBN plug-in](#installation-instruction-of-unbbayes-mebn-plug-in)
  - [1. Build UnBBayes core](#1-build-unbbayes-core)
  - [2. Build the UnBBayes-MEBN plug-in](#2-build-the-unbbayes-mebn-plug-in)
  - [3. Install UnBBayes-MEBN plug-in](#3-install-unbbayes-mebn-plug-in)
    - [[Optional] Also install the UnBBayes-PR-OWL2 plug-in to support PR-OWL version 2](#optional-also-install-the-unbbayes-pr-owl2-plug-in-to-support-pr-owl-version-2)
  - [4. Running UnBBayes (with UnBBayes-MEBN plug-in)](#4-running-unbbayes-with-unbbayes-mebn-plug-in)
  - [Older releases (binaries on SourceForge)](#older-releases-binaries-on-sourceforge)
  - [Tutorial of UnBBayes-MEBN plug-in](#tutorial-of-unbbayes-mebn-plug-in)
    - [[Optional] Tutorial of UnBBayes-PR-OWL2 plug-in](#optional-tutorial-of-unbbayes-pr-owl2-plug-in)

# Installation Instruction of UnBBayes-MEBN plug-in

This document will help you build and install UnBBayes (core) and the UnBBayes-MEBN plug-in (a plug-in for
Multi-Entity Bayesian Network). Current binaries are on [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases): the core is `unbbayes-<version>.zip`
and the plug-in is `unbbayes.prs.mebn-<version>-dist.zip`; with them, skip to [step 3](#3-install-unbbayes-mebn-plug-in).
Steps 1 and 2 build both from source. The binaries published on SourceForge are older
(see [Older releases](#older-releases-binaries-on-sourceforge)).

You need [Git](https://git-scm.com/), a JDK and [Maven](https://maven.apache.org/) 3. These steps were run with Java 21.

## 1. Build UnBBayes core

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -DskipTests install                    # puts the core in your local Maven repository; the plug-in needs it
mvn -DskipTests package assembly:single    # writes target/unbbayes-<version>-dist.zip
```

Unzip `target/unbbayes-<version>-dist.zip` to a folder where you have read/write permission. It contains the
`unbbayes-<version>.jar`, the launchers `unbbayes.sh` and `unbbayes.bat`, and a `plugins` folder, where plug-ins are
installed. More details: [Install and run](../get-started/install.md#option-b-build-from-the-source-code).

## 2. Build the UnBBayes-MEBN plug-in

The plug-in's source is under `modules/unbbayes.prs.mebn` ([PR #144](https://github.com/UnBBayes/unbbayes/pull/144);
until it is merged, use that pull request's branch).

```sh
cd modules/unbbayes.prs.mebn
mvn -DskipTests package assembly:single    # writes target/unbbayes.prs.mebn-<version>-dist.zip
```

See [Building a plug-in](building-a-plug-in-with-eclipse.md) for more about building plug-ins.

## 3. Install UnBBayes-MEBN plug-in

3.1. Extract the zip file (`unbbayes.prs.mebn-<version>-dist.zip`) into the `plugins` folder of your UnBBayes
installation folder. Two folders are created: `unbbayes.io.mebn.UbfIO` and `unbbayes.prs.mebn-<version>`.

With core 4.22.19-SNAPSHOT and UnBBayes-MEBN 1.19.15-SNAPSHOT, the `plugins` folder then contains:

* unbbayes.core
* unbbayes.io.DneIO
* unbbayes.io.GZIPNetIO
* unbbayes.io.LibDAIFactorGraphIO
* unbbayes.io.mebn.UbfIO
* unbbayes.io.NetIO
* unbbayes.io.XMLBIFIO
* unbbayes.prs.mebn-1.19.15-SNAPSHOT

The plug-in's `plugin.xml` requires the core plug-in `unbbayes.util.extension.core` at the version it was built for
(4.22.19 here), so build the core and the plug-in from the same checkout.

### \[Optional\] Also install the UnBBayes-PR-OWL2 plug-in to support PR-OWL version 2

**Optionally**, you may also want to install the *PR-OWL 2 plug-in*, which adds support for the version 2 of [Probabilistic Web Ontology Language](http://pr-owl.org/). This plug-in depends on the UnBBayes-MEBN plug-in, so you'll need to install both UnBBayes-MEBN and PR-OWL 2 plug-in to use them.

Its source is `modules/unbbayes.gui.mebn.ontology.protege`, which builds since
[#156](https://github.com/UnBBayes/unbbayes/issues/156) was closed; its zip,
`unbbayes.gui.mebn.ontology.protege-<version>-dist.zip`, is in the [GitHub releases](https://github.com/UnBBayes/unbbayes/releases).
Older unofficial versions, built for an older UnBBayes-MEBN, are on SourceForge:
<https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.2.X/unofficial_versions/>.
They are installed like the MEBN plug-in (extract the zip into `plugins`). The old instructions said the `plugins` folder
then also contains `unbbayes.gui.mebn.ontology.protege-1.2.7` and `unbbayes.io.mebn.UbfIO2`.

!!! warning "Not checked"
    The PR-OWL 2 binaries from SourceForge were not downloaded or installed here, so whether they load with core
    4.22.19-SNAPSHOT and UnBBayes-MEBN 1.19.15-SNAPSHOT is unknown. For PR-OWL 2 without the GUI, the text-mode plug-in
    builds from source; see [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md).


## 4. Running UnBBayes (with UnBBayes-MEBN plug-in)

Run UnBBayes with `unbbayes.sh` (Linux, macOS: `sh unbbayes.sh` in a terminal) or `unbbayes.bat` (Windows), in your
UnBBayes installation folder. The launchers give Java 1 GB of memory (`-Xmx1024M`); to give more, set `JAVA_OPTS`, for
example `JAVA_OPTS="-Xmx4G" sh unbbayes.sh`. Double-clicking the jar also works, but then Java may not reserve enough
memory for some advanced features of UnBBayes-MEBN.

Once the UnBBayes window shows up, choose "File > New... > MEBN" in the menu bar to start a new MEBN project.

## Older releases (binaries on SourceForge)

The last published binaries are core 4.22.18 and UnBBayes-MEBN 1.18.14, on SourceForge:

* Core: the "Download" button of <https://sourceforge.net/projects/unbbayes/>; unzip `unbbayes-<VERSION>-dist.zip`.
* UnBBayes-MEBN: "Files" > "UnBBayes Plugin Framework" > "Plugins" > "Probabilistic Networks" > "MEBN"
  (<https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/>),
  then the folder with the largest version, for example
  [1.18.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/)
  and [unbbayes.prs.mebn-1.18.14-dist.zip](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/unbbayes.prs.mebn-1.18.14-dist.zip/download).

Install them with steps 3 and 4. These links answered on 2026-12-04; the binaries themselves were not re-tested.

## Tutorial of UnBBayes-MEBN plug-in

A tutorial on how to use the UnBBayes-MEBN plug-in (from the 1.14.X folder; the screens may differ in newer versions) can be found at <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.14.X/Tutorial_MEBN_SimpleVehicleID.pdf/download>.

A tutorial on how to use UnBBayes-MEBN for models with time recursion (those similar to Dynamic Bayesian Networks) can be found at [Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md)

### \[Optional\] Tutorial of UnBBayes-PR-OWL2 plug-in 

Similarly, tutorials on how to use the PR-OWL 2 plug-in can also be found in the following links:

* <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/PR-OWL_2_Tutorial_Patient_Diagnosis.pdf/download>
* <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/VehicleIDPO%20Tutorial_120304_v7.pdf/download>
