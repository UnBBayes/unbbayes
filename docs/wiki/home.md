<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Home](https://sourceforge.net/p/unbbayes/wiki/Home/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2022-03-30  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); checked ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Checked the feature list against the code of core 4.22.19-SNAPSHOT (`main` e7f4fa50e: packages `prs.bn`, `prs.id`, `prs.hybridbn`, `simulation`, `evaluation`, no learning) and the plug-ins in the `modules/` tree (PR #161), and requested every link with `curl` (the ACM link answers 403 to scripts, the others 200). Nothing on this page was run.

UnBBayes is a probabilistic network framework written in Java. It has both a GUI and an API with inference, sampling and evaluation. The core supports Bayesian networks (BN) and influence diagrams (ID). Plug-ins add multiply sectioned BN (MSBN), object-oriented BN (OOBN), MEBN/PR-OWL, probabilistic relational models (PRM), and structure, parameter and incremental learning. For hybrid BN (HBN, with continuous nodes) the core keeps only a deprecated Gaussian mixture algorithm (see [Continuous nodes](../reference/algorithms.md#continuous-nodes)); hybrid networks are handled by third-party plug-ins (the PROGNOS project).

The plug-ins are imported into this repository under `modules/` by [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) (`unbbayes.prs.msbn`, `unbbayes.prs.oobn`, `unbbayes.prs.mebn`, `unbbayes.prs.prm`, `unbbayes.learning`, `unbbayes.learning.incrementalLearning`, and others).

- Documentation: [the documentation site](../index.md); the pages copied from the old wiki are listed in [About the wiki copy](README.md).
- Source code and issues: [github.com/UnBBayes/unbbayes](https://github.com/UnBBayes/unbbayes).
- Download and install: [Install and run](../get-started/install.md). Releases, with the core and the plug-ins, are published on [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases); versions up to 4.22.18 (2020) stay in the [SourceForge files](https://sourceforge.net/projects/unbbayes/files/).
- [License](license.md)


-----


### Related projects

Developers in the open-source software community are also contributing to UnBBayes by publishing/distributing software that can be loaded to UnBBayes as plug-ins. Please, find below some examples of such featured open-source projects:

#### [HML-UnBBayes Plugin](https://hml-unbbayes.github.io/)

[<img src="https://hml-unbbayes.github.io/hml-unbbayes.png" width="200" height="150"/>](https://hml-unbbayes.github.io/)

The HML (Human-aided Multi-Entity Bayesian Networks Learning) tool
enables users to create Multi-Entity Bayesian Networks (MEBN) from a
relational database (RDB), learning Local Probability Distributions
(LPD) of nodes from the data on the RDB.


#### [EM-MEBN-training](https://github.com/giannisChnts/EM-MEBN-training)

[<img src="https://github.com/cardialfly/EM-MEBN-training/blob/master/src/test/resources/EM_MEBN.PNG?raw=true" width="200" height="150"/>](https://github.com/giannisChnts/EM-MEBN-training) ![MEBN EM Icon](https://github.com/cardialfly/EM-MEBN-training/blob/master/plugins/EM-MEBN-training/icons/em-mebn.png?raw=true)

This implements EM MEBN training in Java, using unbbayes libraries. 
It was used in the [Chantas et al 2018 paper published by ACM Journal of Computing for Cultural Heritage](https://dl.acm.org/citation.cfm?id=3131610). 
A port/wrapper which enables this program to be loaded as a plug-in of UnBBayes 
is available in a [separate fork](https://github.com/cardialfly/EM-MEBN-training).

---

*This page has 2 comment(s) on SourceForge; they were not copied. See [the original page](https://sourceforge.net/p/unbbayes/wiki/Home/).*
