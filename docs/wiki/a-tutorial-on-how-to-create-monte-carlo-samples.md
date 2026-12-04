<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [A tutorial on how to create Monte Carlo samples](https://sourceforge.net/p/unbbayes/wiki/A%20tutorial%20on%20how%20to%20create%20Monte%20Carlo%20samples/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2015-12-15  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

A tutorial on how to create samples from a Bayesian network is available at:

<https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/Monte%20Carlo/UnBBayesMonteCarloSamplingTutorial.pdf/download>

The tutorial uses the Monte Carlo sampling plug-in (a "Logic Sampling" module in the **Sampling** menu). Its binary
distribution is in the [SourceForge files](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/);
install it like the MEBN plug-in (see [Installing the MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md)).
Its source code is imported under `modules/unbbayes.simulation.montecarlo.sampling` by
[PR #144](https://github.com/UnBBayes/unbbayes/pull/144), and builds with Maven as described in
[Building a plug-in](building-a-plug-in-with-eclipse.md).

The sampling algorithms of the core (without the plug-in) are described in
[Inference and learning algorithms](../reference/algorithms.md).
