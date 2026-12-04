<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](https://sourceforge.net/p/unbbayes/wiki/The%20%22unbbayes.prs.mebn.ontology.prowl2.textmode%22%20plug-in/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2023-01-27  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

# The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in

The [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) page in the wiki provides instructions on how to install and set up a plug-in which enables the features related to Multi-Entity Bayesian Network and [PR-OWL (Probabilistic Web Ontology Language)](https://www.pr-owl.org/) version 1.

On the other hand, features related to [PR-OWL version 2](https://www.pr-owl.org/pr-owl2.owl) are available in separate plug-ins in the subversion repository, in two different flavors:

1. [unbbayes.gui.mebn.ontology.protege](https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.gui.mebn.ontology.protege/): this is a heavy-weight version which has [Protege](https://protege.stanford.edu/) version 4.1 embedded as the main ontology editor. 
2. [unbbayes.prs.mebn.ontology.prowl2.textmode](https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.prs.mebn.ontology.prowl2.textmode/): this is a new light-weight version which has some optimizations specific to MEBN reasoning and better support as an API without GUI. It also comes with a GUI identical to what's made available in the UnBBayes-MEBN plug-in, so this plug-in enables uses to edit PR-OWL 2 ontologies and PR-OWL 1 ontologies in the same way. This plug-in is addressed in this page.

If you have `unbbayes.prs.mebn.ontology.prowl2.textmode` installed, then while saving or loading an UBF file the program will show a pop-as as follows, which asks about which Input/Ouput component to use in order to load/save the file. For instance,  the `unbbayes.prs.mebn.ontology.prowl2.textmode` plug-in will show the option "UnBBayes file with PR-OWL 2 and structural reasoner".


![UBFProwl2TXTPopup.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/UBFProwl2TXTPopup.png)


In `unbbayes.prs.mebn.ontology.prowl2.textmode`, you can also create and insert entities, individuals and findings in PR-OWL 2 the same way we do in UnBBayes-MEBN, by using the entities, individuals, and findings buttons, as shown in the following scrennshot (respectively from left to right):


![entity_ind_finding.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/entity_ind_finding.png)


If an UBF/OWL file is successfully loaded, the GUI of `unbbayes.prs.mebn.ontology.prowl2.textmode` will show a tab called `Property2Node` (to map OWL object/data  properties to resident nodes) and `Imports` ( to edit the OWL imports tree), as shown below.


![prop2nodeImportTabs.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/prop2nodeImportTabs.png)


For historical reasons, features related to findings and entity individuals are called "knowledge base".
In order to load/save findings, you'll need to enable the PR-OWL 2 reasoner for the "knowledge base" in the global options, as shown below.
Some beta-test features can also be enabled/disabled in the global options by accessing the "Miscellaneous" tab.


![option_reasoner.png](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in/option_reasoner.png)
