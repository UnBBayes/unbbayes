<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](https://sourceforge.net/p/unbbayes/wiki/The%20%22unbbayes.prs.mebn.ontology.prowl2.textmode%22%20plug-in/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2023-01-27  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); built, installed and its extensions loaded ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    The text-mode plug-in 0.0.1-SNAPSHOT and UnBBayes-MEBN 1.19.15-SNAPSHOT from the `modules/` tree (PR #161) were built
    with `mvn -DskipTests package assembly:single`, unzipped into the `plugins/` folder of core 4.22.19-SNAPSHOT
    (`main` e7f4fa50e), Java 21, macOS. The core's plug-in manager registered the plug-in and loaded the classes of all its
    extensions: the I/O option, the knowledge base and the `Property2Node` and `Imports` tabs named below. Its
    `ManualFindingsTest` passes. The dialogs and tabs were checked in code (`plugin.xml`, `OptionsDialog`), not clicked;
    the screenshots were not re-taken.

# The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in

The [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) page in the wiki provides instructions on how to install and set up a plug-in which enables the features related to Multi-Entity Bayesian Network and [PR-OWL (Probabilistic Web Ontology Language)](https://www.pr-owl.org/) version 1.

On the other hand, features related to [PR-OWL version 2](https://www.pr-owl.org/pr-owl2.owl) are available in separate plug-ins, in two different flavors. Their source code is imported into this repository under `modules/` by [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) (it used to be in SourceForge SVN):

1. `unbbayes.gui.mebn.ontology.protege` (`modules/unbbayes.gui.mebn.ontology.protege`): this is a heavy-weight version which has [Protege](https://protege.stanford.edu/) version 4.1 embedded as the main ontology editor. 
2. `unbbayes.prs.mebn.ontology.prowl2.textmode` (`modules/unbbayes.prs.mebn.ontology.prowl2.textmode`): this is a new light-weight version which has some optimizations specific to MEBN reasoning and better support as an API without GUI. It also comes with a GUI identical to what's made available in the UnBBayes-MEBN plug-in, so this plug-in enables users to edit PR-OWL 2 ontologies and PR-OWL 1 ontologies in the same way. This plug-in is addressed in this page.

With the modules aggregator of [PR #161](https://github.com/UnBBayes/unbbayes/pull/161), `unbbayes.prs.mebn.ontology.prowl2.textmode` builds with Maven (see [Building a plug-in](building-a-plug-in-with-eclipse.md)): `mvn -DskipTests package assembly:single` in its folder writes `target/unbbayes.prs.mebn.ontology.prowl2.textmode-<version>-dist.zip`, which you extract into the `plugins` folder next to UnBBayes-MEBN, as in [Installing the MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md#3-install-unbbayes-mebn-plug-in). Built on its own, it needs `unbbayes.prs.mebn` in your local Maven repository first (`mvn install` in `modules/unbbayes.prs.mebn`); built through `modules/pom.xml`, Maven takes it from the same build. `unbbayes.gui.mebn.ontology.protege` does not build yet: the Protégé 4.1 beta artifacts it depends on are missing ([#156](https://github.com/UnBBayes/unbbayes/issues/156)). The published binaries of the PR-OWL 2 plug-in are listed in [Installing the MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md#optional-also-install-the-unbbayes-pr-owl2-plug-in-to-support-pr-owl-version-2).

If you have `unbbayes.prs.mebn.ontology.prowl2.textmode` installed, then while saving or loading an UBF file the program will show a pop-up as follows, which asks about which Input/Output component to use in order to load/save the file. For instance,  the `unbbayes.prs.mebn.ontology.prowl2.textmode` plug-in will show the option "UnBBayes File with PR-OWL 2 and structural reasoner".


![UBFProwl2TXTPopup.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/UBFProwl2TXTPopup.png)


In `unbbayes.prs.mebn.ontology.prowl2.textmode`, you can also create and insert entities, individuals and findings in PR-OWL 2 the same way we do in UnBBayes-MEBN, by using the entities, individuals, and findings buttons, as shown in the following screenshot (respectively from left to right):


![entity_ind_finding.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/entity_ind_finding.png)


If an UBF/OWL file is successfully loaded, the GUI of `unbbayes.prs.mebn.ontology.prowl2.textmode` will show a tab called `Property2Node` (to map OWL object/data  properties to resident nodes) and `Imports` ( to edit the OWL imports tree), as shown below.


![prop2nodeImportTabs.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/prop2nodeImportTabs.png)


For historical reasons, features related to findings and entity individuals are called "knowledge base".
In order to load/save findings, you'll need to enable the PR-OWL 2 reasoner for the "knowledge base" in the global options ("PR-OWL 2 adaptive reasoner"), as shown below.
Some beta-test features can also be enabled/disabled in the global options by accessing the "Miscellaneous" tab.


![option_reasoner.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/option_reasoner.png)
