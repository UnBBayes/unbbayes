<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Batch insertion of findings in MEBN](https://sourceforge.net/p/unbbayes/wiki/Batch%20insertion%20of%20findings%20in%20MEBN/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-15  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); samples run and Turtle prefixes fixed ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    The tests this page points to were run: `PowerLoomKBInsertFindingsTest` (`testKIF`, `testMEBNAPI`) and
    `TextModeRunnerTest#testManualFindings` in UnBBayes-MEBN 1.19.15-SNAPSHOT, and `ManualFindingsTest` in the PR-OWL 2
    text-mode plug-in 0.0.1-SNAPSHOT, both from the `modules/` tree (PR #161), on core 4.22.19-SNAPSHOT (`main` e7f4fa50e),
    Java 21, macOS. All pass. The Turtle sample below was loaded with `PROWL2KnowledgeBase#loadModule` and gave 1 EX1
    instance, 2 EX2 instances and both RX2 findings. The other OWL syntaxes in the list were only checked in code (the
    plug-in uses OWL API 5.1.11).

# Batch insertion of findings in MEBN/PR-OWL

!!! note "Source code paths"
    The code mentioned on this page is in the UnBBayes-MEBN plug-in and in the PR-OWL 2 text-mode plug-in, which
    [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) imports into this repository under `modules/`. The paths below
    (for example `modules/unbbayes.prs.mebn/...`) are in that tree; they will become links once PR #144 is merged.

**Contents**

- [Batch insertion of findings in MEBN/PR-OWL](#batch-insertion-of-findings-in-mebnpr-owl)
  - [Batch insertion of findings in PR-OWL 1](#batch-insertion-of-findings-in-pr-owl-1)
    - [Writing a separate code for inserting findings as KIF text](#writing-a-separate-code-for-inserting-findings-as-kif-text)
      - [Sample .plm (KIF)](#sample-plm-kif)
      - [Java example](#java-example)
    - [Using UnBBayes-MEBN API (PowerLoomKB)](#using-unbbayes-mebn-api-powerloomkb)
      - [Java example](#java-example-1)
  - [Batch insertion of findings in PR-OWL 2](#batch-insertion-of-findings-in-pr-owl-2)
    - [Writing a separate code for inserting the findings as OWL2 declarations](#writing-a-separate-code-for-inserting-the-findings-as-owl2-declarations)
      - [Sample OWL (Turtle syntax)](#sample-owl-turtle-syntax)
      - [Java example](#java-example-2)
    - [Using the 'unbbayes.prs.mebn.ontology.prowl2.textmode' API (PROWL2KnowledgeBase)](#using-the-unbbayesprsmebnontologyprowl2textmode-api-prowl2knowledgebase)


The UnBBayes-MEBN plug-in adds support for Multi-Entity Bayesian Network -- a Bayesian formalism with first-order expressiveness --  into UnBBayes.

While the GUI of UnBBayes-MEBN can be used to insert ***findings***  (known facts about the current specific situation, also known as ***evidence***) to the model, it is not designed for a massive, batch inclusion of such information.

In the perspective of Knowledge Engineering, a MEBN model comprises a T-Box (the "terminology" box, such as resident nodes, local probability distributions, object entities, ordinary variables, etc.), and an A-Box (assertions, propositions, or known facts about a specific situation of the world). Generally, the MFrags and the Object Entities represent the T-Box, while the findings (entity instances/individuals and resident node findings) represent the A-Box. The [wikipedia entry about A-Box](https://en.wikipedia.org/wiki/Abox) provides some introductory material about this concept of T/A-Box separation.


This document provides a guide on how to programmatically batch-insert such findings.

Please, visit the wiki page ['Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials'](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) for information about how to install this plug-in. 


-----


## Batch insertion of findings in PR-OWL 1

Probabilistic Web Ontology Language (PR-OWL)  is a semantic-based language for first-order probabilistic models.
While it can effectively store MEBN models, the version 1 of PR-OWL lacks semantics for efficiently representing and storing the findings.

For this reason, UnBBayes-MEBN (the plug-in for MEBN and PR-OWL 1) will store the findings in a separate text file with the ".plm" (PowerLoom) extension.
The syntax of this .plm file follows the [Knowledge Interchange Format (KIF)](https://en.wikipedia.org/wiki/Knowledge_Interchange_Format), which is a declarative language well suited for representing logical expressions, including those needed for representing the findings in MEBN.

Under this context, we present two basic approaches for batch-inserting KIF (.plm) findings programmatically: 

1.  By developing a separate code/software that will insert new lines to the .plm file (as text/string);
2.  Or by using the UnBBayes-MEBN Java API.


### Writing a separate code for inserting findings as KIF text

This is a crude, but effective approach that can be implemented in any programming/scripting language.
You can either create an initial .plm file (with the GUI of UnBBayes-MEBN) and append new KIF lines to it, or start from a new .plm file from scratch.

A .plm file comprises the following basic elements:

1. The header: it declares some basic configuration for PowerLoom, such as the dialect to use (KIF) and some libraries/packages.
2. Declarations about instances/individuals that are currently known: the basic format would be `(ASSERT (<NAME OF THE OBJECT ENTITY>_LABEL <NAME OF THE INSTANCE>))`
3. Declarations about assertions (known facts) about resident nodes: for instance `(ASSERT (<NAME OF THE RESIDENT NODE> <LIST OF ARGUMENTS>))` or  `(ASSERT (not (<NAME OF RESIDENT NODE> <LIST OF ARGUMENTS>)))` for a "negative' (false) finding.

For more examples of how to declare the assertions, you may simply open a PR-OWL 1 model in the GUI, add a few findings manually, and save the findings to a .plm file to find out specific constructs.

#### Sample .plm (KIF)


```prolog
(CL:IN-PACKAGE "STELLA")
(DEFMODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1" :CASE-SENSITIVE? FALSE)
(IN-MODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1")
(IN-DIALECT :KIF)

(ASSERT (EX1_LABEL EX1INST1))
(ASSERT (EX2_LABEL EX2INST1))
(ASSERT (EX2_LABEL EX2INST2))
(ASSERT (RX2 EX2INST1))
(ASSERT (not (RX2 EX2INST2)))
```


#### Java example

An example of a program (unit test) that batch-inserts findings as text files in KIF can be found in `PowerLoomKBInsertFindingsTest#testKIF` (`modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/kb/powerloom/PowerLoomKBInsertFindingsTest.java`).


```java
// We shall save the findings as a text file in KIF syntax.
// The main imports are:
//     import java.io.File;
//     import java.io.PrintWriter;

File findingsFile = File.createTempFile("PowerLoomKBInsertFindingsTest_testKIF", ".plm");
try (PrintWriter writer = new PrintWriter(findingsFile)) {
    /**
     * Append a default header:
     * 
     * <pre>
     * (CL:IN-PACKAGE "STELLA")
     * (DEFMODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1" :CASE-SENSITIVE? FALSE)
     * (IN-MODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1")
     * (IN-DIALECT :KIF)
     * </pre>
     */
    writer.println("(CL:IN-PACKAGE \"STELLA\")\n"
            + "(DEFMODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\" :CASE-SENSITIVE? FALSE)\n"
            + "(IN-MODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\")\n"
            + "(IN-DIALECT :KIF)");

    // create entity instances
    // 1 instance of EX1
    writer.println("(ASSERT (EX1_LABEL EX1INST1))");
    // 2 instances of EX2
    writer.println("(ASSERT (EX2_LABEL EX2INST1))");
    writer.println("(ASSERT (EX2_LABEL EX2INST2))");

    // insert the findings
    // RX2(EX2INST1) = TRUE
    writer.println("(ASSERT (RX2 EX2INST1))");
    // RX2(EX2INST2) = FALSE
    writer.println("(ASSERT (not (RX2 EX2INST2)))");
}
```
		


### Using UnBBayes-MEBN API (PowerLoomKB)

You may include the UnBBayes and UnBBayes-MEBN jar files in the classpath of your Java project to use the classes and methods of UnBBayes-MEBN as API.

The UnBBayes-MEBN API includes a class called '*unbbayes.prs.mebn.kb.powerloom.PowerLoomKB*', which has methods for inserting findings programmatically.

The basic idea is to run the following procedure:

1. Open/load a PR-OWL1 file with '*unbbayes.io.mebn.UbfIO*';
2. Instantiate/initialize the '*unbbayes.prs.mebn.kb.powerloom.PowerLoomKB*' (the main component to be used to save the findings);
3. Create instances of object entities (a.k.a., the "values" to fill the arguments of resident nodes) -- '*unbbayes.prs.mebn.entity.ObjectEntityInstance*';
4. Insert the above instances to the '*PowerLoomKB*';
5. Create the findings (known facts) of resident nodes -- '*unbbayes.prs.mebn.RandomVariableFinding*';
6. Insert the above findings to the '*PowerLoomKB*';
7. Save as a '.plm' file.

#### Java example

An example of a program (unit test) that uses the UnBBayes-MEBN API can be found in `PowerLoomKBInsertFindingsTest#testMEBNAPI` (`modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/kb/powerloom/PowerLoomKBInsertFindingsTest.java`).


Please, also refer to a similar/equivalent example that uses a facade called `unbbayes.TextModeRunner` (`modules/unbbayes.prs.mebn/src/main/java/unbbayes/TextModeRunner.java`) (available as an API in the UnBBayes-MEBN plug-in project, `modules/unbbayes.prs.mebn/`), which is available in a JUnit test method called `unbbayes.TextModeRunnerTest#testManualFindings()` (`modules/unbbayes.prs.mebn/src/test/java/unbbayes/TextModeRunnerTest.java`).


The following sample code was adapted from `PowerLoomKBInsertFindingsTest#testMEBNAPI` (`modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/kb/powerloom/PowerLoomKBInsertFindingsTest.java`):

```java
// We shall use UnBBayes-MEBN API to batch-insert and store the findings.
// The main imports are:
//     import java.io.File;
//     import java.util.Collections;
//     import unbbayes.io.mebn.UbfIO;
//     import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
//     import unbbayes.prs.mebn.RandomVariableFinding;
//     import unbbayes.prs.mebn.ResidentNode;
//     import unbbayes.prs.mebn.entity.ObjectEntityInstance;
//     import unbbayes.prs.mebn.kb.KnowledgeBase;

// load the MEBN model
MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
        .load(new File(getClass().getResource("/PowerLoomKBInsertFindingsTest.ubf").toURI()));

// instantiate and initialize set up the knowledge base
KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
kb.createGenerativeKnowledgeBase(mebn);

// Create an instance of EX1
ObjectEntityInstance ex1Inst1 = mebn.getObjectEntityContainer().getObjectEntityByName("EX1")
        .addInstance("ex1Inst1");
mebn.getObjectEntityContainer().addEntityInstance(ex1Inst1);

// create two instances of EX2
ObjectEntityInstance ex2Inst1 = mebn.getObjectEntityContainer().getObjectEntityByName("EX2")
        .addInstance("ex2Inst1");
mebn.getObjectEntityContainer().addEntityInstance(ex2Inst1);

ObjectEntityInstance ex2Inst2 = mebn.getObjectEntityContainer().getObjectEntityByName("EX2")
        .addInstance("ex2Inst2");
mebn.getObjectEntityContainer().addEntityInstance(ex2Inst2);

// insert the instances to the knowledge base
kb.insertEntityInstance(ex1Inst1);
kb.insertEntityInstance(ex2Inst1);
kb.insertEntityInstance(ex2Inst2);

// Insert the finding RX2(ex2Inst1) = true.
kb.insertRandomVariableFinding(new RandomVariableFinding(
        // the node to add finding: RX2
        mebn.getDomainResidentNode("RX2"),
        // arguments: array containing only the literal "ex2Inst1"
        Collections.singletonList(ex2Inst1).toArray(ObjectEntityInstance[]::new),
        // the value of the finding = true
        mebn.getBooleanStatesEntityContainer().getTrueStateEntity(),
        // the MTheory we're considering
        mebn));

// Also insert the finding RX2(ex2Inst2) = false.
kb.insertRandomVariableFinding(new RandomVariableFinding(
        // the node to add finding: RX2
        mebn.getDomainResidentNode("RX2"),
        // arguments: array containing only the literal "ex2Inst2"
        Collections.singletonList(ex2Inst2).toArray(ObjectEntityInstance[]::new),
        // the value of the finding = false
        mebn.getBooleanStatesEntityContainer().getFalseStateEntity(),
        // the MTheory we're considering
        mebn));

// save the findings to a file (temporary)
File findingsFile = File.createTempFile("PowerLoomKBInsertFindingsTest_testMEBNAPI", ".plm");
kb.saveFindings(mebn, findingsFile);
```


-----


## Batch insertion of findings in PR-OWL 2

PR-OWL 2 (the second version of PR-OWL) has improved its semantics to support the reuse of assertions declared in OWL (Web Ontology Language), which is based on description logic.

For this reason, PowerLoom (and KIF) are not mandatory anymore. Instead, the findings can be stored directly in .owl files (the same format of PR-OWL 2), either within the main PR-OWL 2 file, or as a separate '.owl' file.

Please, see wiki page ['The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in'](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md) for information about the PR-OWL 2 plug-in. 


Similarly to PR-OWL 1, we can programmatically batch-insert the findings either by:

1.  Developing a separate code/software that will insert new lines to an .owl file (a text file), with a syntax/dialect compatible with OWL2 specification (e.g., the [Turtle syntax](https://www.w3.org/TeamSubmission/turtle/) is recommended, due to its simplicity and readability). Supported OWL syntax/dialects are:
    *   RDF/XML
    *   OWL/XML
    *   Turtle
    *   Manchester-OWL
    *   *...Newer versions may support more syntax...*
2.  Or by using the '*unbbayes.prs.mebn.ontology.prowl2.textmode*' Java API.


### Writing a separate code for inserting the findings as OWL2 declarations

Again, this is a crude, but effective approach that can be implemented in any programming/scripting language.

OWL2 supports many syntax, such as RDF/XML, OWL/XML, Turtle, NTriples, Functional, Manchester-OWL, OBO, etc.
The format saved by the UnBBayes PR-OWL 2 plug-in ('*unbbayes.prs.mebn.ontology.prowl2.textmode*') is mainly the RDF/XML syntax, but it can also read different formats including Turtle. In this document, we use Turtle because it is quite simple to write it from scratch.

An OWL Turtle file comprises the following basic elements:

1. List of prefixes (so that we don't have to always specify the full IRIs): e.g., `@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .`;
2. Ontology ID and imports (this is mandatory to allow UnBBayes to distinguish an OWL property VS annotations -- anonymous ontologies are disallowed): e.g., `<http://www.pr-owl.org/abox/findings.owl> rdf:type owl:Ontology ;  owl:imports <http://www.pr-owl.org/ontologies/MEBN.owl> .`;
3. Declarations about instances/individuals that are currently known: the basic format would be `<PREFIXED IRI OF THE INSTANCE> rdf:type <PREFIXED IRI OF THE OBJECT ENTITY/CLASS> .` (e.g.,  `:EX1INST1 rdf:type tbox:EX1 .`);
4. Declarations about assertions (known facts) about resident nodes, for instance: `:EX2INST1 tbox:RX2 "true"^^xsd:boolean .`

Please, note that PR-OWL 2 can also be used with PowerLoom (.plm and KIF). In this case, please refer to the [previous sections about manually creating '.plm' files](#writing-a-separate-code-for-inserting-findings-as-kif-text).

#### Sample OWL (Turtle syntax)

The sample declares every prefix it uses, including `owl:` and `xsd:`. The OWL API that UnBBayes uses also
accepts these two undeclared (as `ManualFindingsTest` does), but other Turtle parsers may not.

```turtle
@prefix : <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl#> .
@prefix owl: <http://www.w3.org/2002/07/owl#> .
@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
@prefix tbox: <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl#> .
@base <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> .
<http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> rdf:type owl:Ontology ;
       owl:imports <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl> .

:EX1INST1 rdf:type tbox:EX1 .
:EX2INST1 rdf:type tbox:EX2 .
:EX2INST2 rdf:type tbox:EX2 .
:EX2INST1 tbox:RX2 "true"^^xsd:boolean .
:EX2INST2 tbox:RX2 "false"^^xsd:boolean .
```


#### Java example

An example of a program (unit test) that batch-inserts findings as OWL text files (Turtle syntax) can be found in `ManualFindingsTest#test` (`modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/prs/mebn/kb/prowl2/ManualFindingsTest.java`).


```java
// Save the findings as a text file in Turtle syntax.
// The main imports are:
//     import java.io.File;
//     import java.io.PrintWriter;

// Use the same folder of the tbox (MEBN model)so that IRI mappings can be resolved automatically
// (references to ontologies in the same (sub)directory
// are automatically resolved)
File findingsFile = File.createTempFile("ManualFindingsTest", ".owl", tBoxFile.getParentFile());
try (PrintWriter writer = new PrintWriter(findingsFile)) {

    // Append the header (prefixes, OntologyIRI, owl:import,...):

    // Add the standard prefixes used below (RDF, OWL, XML Schema)
    writer.println("@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .");
    writer.println("@prefix owl: <http://www.w3.org/2002/07/owl#> .");
    writer.println("@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .");

    // The A-Box (the new ontology you are creating now, to store the findings)
    writer.println("@prefix : <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl#> .");
    writer.println("@base <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> .");

    // The T-Box PR-OWL2 ontology (the one containing the MTheory)
    writer.println("@prefix tbox: <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl#> .");

    // Indicate that the A-Box imports the T-Box ontology
    // => This is mandatory so that OWL properties are not misinterpreted as
    // annotation properties.
    writer.println(
            "<http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> rdf:type owl:Ontology ;");
    writer.println("    owl:imports <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl> .");

    // End of header...
    // Declaring the body now...

    // Create entity instances...
    // 1 instance of EX1
    writer.println(":EX1INST1 rdf:type tbox:EX1 .");
    // 2 instances of EX2
    writer.println(":EX2INST1 rdf:type tbox:EX2 .");
    writer.println(":EX2INST2 rdf:type tbox:EX2 .");

    // Insert the findings...
    // RX2(EX2INST1) = TRUE
    writer.println(":EX2INST1 tbox:RX2 \"true\"^^xsd:boolean .");
    // RX2(EX2INST2) = FALSE
    writer.println(":EX2INST2 tbox:RX2 \"false\"^^xsd:boolean .");
}
```


### Using the 'unbbayes.prs.mebn.ontology.prowl2.textmode' API (PROWL2KnowledgeBase)

This procedure is basically identical to the section ["Using UnBBayes-MEBN API (PowerLoomKB)"](#using-unbbayes-mebn-api-powerloomkb).

The following list summarizes the changes to be made:

* Substitute  `unbbayes.io.mebn.UbfIO` with `unbbayes.io.mebn.prowl2.UbfIO2Simple`;
* Substitute `unbbayes.prs.mebn.kb.powerloom.PowerLoomKB` with an instance of `unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase` returned by the builder method `unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder#buildKB(MultiEntityBayesianNetwork, null)`;
* Save the output (findings) as an '*.owl*' file instead of '*.plm*'.
