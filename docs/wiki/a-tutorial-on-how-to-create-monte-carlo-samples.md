<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [A tutorial on how to create Monte Carlo samples](https://sourceforge.net/p/unbbayes/wiki/A%20tutorial%20on%20how%20to%20create%20Monte%20Carlo%20samples/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2015-12-15  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked against the code ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Built the Monte Carlo sampling plug-in 1.1.1-SNAPSHOT from the `modules/` tree (PR #161) with `mvn -DskipTests package assembly:single`, unzipped it into the `plugins/` folder of a core 4.22.19-SNAPSHOT build (`main` e7f4fa50e), on Java 21 and macOS. The plug-in loads with no dependency errors, and the calls its dialog makes drew 5,000 samples from `examples/bn/net/asia.net` into a text file. The menu entry and the dialog were checked in code only, not clicked through. The PDF tutorial (SourceForge) was not re-read.

A tutorial on how to create samples from a Bayesian network is available at:

<https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/Monte%20Carlo/UnBBayesMonteCarloSamplingTutorial.pdf/download>

The tutorial uses the Monte Carlo sampling plug-in (a "Logic Sampling" module in the **Sampling** menu). Its binary
distribution is `unbbayes.simulation.montecarlo.sampling-<version>-dist.zip` in the [GitHub releases](https://github.com/UnBBayes/unbbayes/releases)
(older versions: [SourceForge files](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/));
install it like the MEBN plug-in (see [Installing the MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md)).
Its source code is imported under `modules/unbbayes.simulation.montecarlo.sampling` by
[PR #144](https://github.com/UnBBayes/unbbayes/pull/144), and builds with Maven as described in
[Building a plug-in](building-a-plug-in-with-eclipse.md): in that folder,
`mvn -DskipTests package assembly:single` makes `target/unbbayes.simulation.montecarlo.sampling-<version>-dist.zip`.
Unzip it into the `plugins` folder of UnBBayes.

**Sampling > Logic Sampling** asks for a network (`.net` or XMLBIF `.xml`) and a sample size, draws the samples with
the core's `MatrixMonteCarloSampling`, and asks where to save them. The output is a text file with the node names in
the first row and one sample per row, separated by tabs: the data format of the
[Learning plug-in](unbbayes-learning.md#choosing-the-data-file). In the check above, the Learning plug-in (K2, MDL) learned
back from 5,000 samples of `asia.net` all of its arcs except A → T, and P(A = yes) = 0.009 (0.01 in `asia.net`).

The sampling algorithms of the core (without the plug-in) are described in
[Inference and learning algorithms](../reference/algorithms.md).
