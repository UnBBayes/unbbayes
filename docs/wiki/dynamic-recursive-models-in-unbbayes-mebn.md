<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Dynamic recursive models in UnBBayes-MEBN](https://sourceforge.net/p/unbbayes/wiki/Dynamic%20recursive%20models%20in%20UnBBayes-MEBN/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2024-01-22  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); PR-OWL 1 example run through the API ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    The PR-OWL 1 example was rebuilt through the API of UnBBayes-MEBN 1.19.15-SNAPSHOT from the `modules/` tree (PR #161),
    on core 4.22.19-SNAPSHOT (`main` e7f4fa50e), Java 21, macOS: an ordered `TimeStep` entity with T0 < T1 < T2,
    `Speed(t)` with the input node `Speed(tPrev)` and the LPD script of step 9. The script parses, and a query on
    `Speed(T2)` with the finding `Speed(T0) = Mid` gave 3 nodes: `Speed(T1)` = Low .1, Mid .8, High .1 and `Speed(T2)` =
    Static .01, Low .16, Mid .66, High .17, as the script implies. The GUI steps (the "Is Ordenable" check box, the
    "Execute Query" button) were checked in code, not clicked; the screenshots are from 2024.

**Contents**

- [Dynamic “recursive” models in UnBBayes-MEBN](#dynamic-recursive-models-in-unbbayes-mebn)
  - [Employing the arguments of resident nodes](#employing-the-arguments-of-resident-nodes)
  - [Recursive variables in PR-OWL 1](#recursive-variables-in-pr-owl-1)
    - [Simple example in PR-OWL 1: Vehicle Speed](#simple-example-in-pr-owl-1-vehicle-speed)
  - [Recursive variables in PR-OWL 2](#recursive-variables-in-pr-owl-2)
    - [Simple example in PR-OWL 2: Vehicle Speed](#simple-example-in-pr-owl-2-vehicle-speed)
  - [Extending the model](#extending-the-model)

# Dynamic “recursive” models in UnBBayes-MEBN

This document describes how to create [Multi-Entity Bayesian Network (MEBN)](https://www.pr-owl.org/mebn/) models that relate variables over adjacent time steps (or “stages”), in a way that is similar to how [Dynamic Bayesian Networks](https://en.wikipedia.org/wiki/Dynamic_Bayesian_network) represent repetition of nodes over time (a.k.a., temporal recursion).  

The [UnBBayes-MEBN plug-in](https://github.com/UnBBayes/unbbayes/releases) (`unbbayes.prs.mebn-<version>-dist.zip`; older versions on [SourceForge](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/)) adds the MEBN functionalities to [UnBBayes](https://github.com/UnBBayes/unbbayes). Its source code is imported under `modules/unbbayes.prs.mebn` by [PR #144](https://github.com/UnBBayes/unbbayes/pull/144). Additional information about how to download and install the UnBBayes-MEBN plug-in can be found in the Wiki page: [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md).

## Employing the arguments of resident nodes

MEBN comprises *resident nodes* with a parenthesized list of arguments, just like the predicates in First-Order Logic. 
In addition, *context nodes* can be used to control how these arguments shall be instantiated, so it's possible to define a conditional probability distribution of some resident node in MEBN, let's say `X(t)`, that depends on itself with a different argument -- let's say, `X(tPrev)`. 
We can then include an appropriate set of context nodes to ensure that `tPrev` is a ***strict*** predecessor of `t` (i.e., `tPrev < t`).  
This technique can be used to model recursion capabilities, including the time recursion.

## Recursive variables in PR-OWL 1

This section will go through an example of simple time recursion that indicates that the probability distribution of a vehicle's speed depends on its speed in the previous stage (i.e., previous timestep). 

A pre-requisite for modeling time recursion in MEBN (the semantics of PR-OWL ontology language) is to define that timesteps follow a total (linear) order (i.e., timestep instance *T0* precedes instance *T1*, which precedes instance *T2* and so on), while also ensuring that these timestep instances are disjoint (i.e., *T0* ≠ *T1* ≠ *T2* ≠ ...)

PR-OWL version 1 uses an external "*hard-coded*" schema to specify the total order of timestep instances. 
The entities that follow a total order must be declared in advance, and the instances are stored in an external *UBF* file format. 

The following subsection provides a simple tutorial for creating a time recursive vehicle speed model.
Additional tutorials on how to use UnBBayes-MEBN plug-in can be found in the Wiki page: [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md).


### Simple example in PR-OWL 1: Vehicle Speed

Follow the steps below to create a model with temporal recursion in PR-OWL 1.

1\. Show the "Entities" panel by pressing the button/tab with a brown/beige ball.

![EntityPanel.png](dynamic-recursive-models-in-unbbayes-mebn/EntityPanel.png)


2\. Click on the top "ObjectEntity" and press the plus button to create a new entity. 

![ClickObjectEntity.png](dynamic-recursive-models-in-unbbayes-mebn/ClickObjectEntity.png)

![CreateEntity.png](dynamic-recursive-models-in-unbbayes-mebn/CreateEntity.png)


3\. Rename the new entity to TimeStep. This will be the entity whose instances follow a strict linear order.

![TypeTimeStepPressEnter.png](dynamic-recursive-models-in-unbbayes-mebn/TypeTimeStepPressEnter.png)

4\. Click on the TimeStep entity and check the "Is Ordenable" \[sic\] option

![ClickTimeStepCheckIsOrdenable.png](dynamic-recursive-models-in-unbbayes-mebn/ClickTimeStepCheckIsOrdenable.png)


5\. Go to the entity instance panel (top button/tab with an icon containing a purple diamond and a brown/beige ball). Select/click the TimeStep entity.

![EntityInstancePanelClickTimeStep.png](dynamic-recursive-models-in-unbbayes-mebn/EntityInstancePanelClickTimeStep.png)


6\. Add the instances *T0*, *T1*, and *T2* (in this order). Use the up/down button to sort them if needed. If the window says that they have no order yet, because a program added them, move one up or down to set the order you see.

![CreateT0T1T2Enter.png](dynamic-recursive-models-in-unbbayes-mebn/CreateT0T1T2Enter.png)


7\. Go back to the MTheory/MFrag editor (the button/tab with of an icon with a 4-colored box)

![CreateMFrag.png](dynamic-recursive-models-in-unbbayes-mebn/CreateMFrag.png)


8\. Create ordinary variables called *t* and *tPrev* of type *TimeStep*. Create a resident node *Speed(t)* with 4 possible states \{Static, Low, Mid, High\}. Create an input node *Speed(tPrev)* (the recursive reference).

![SpeedMFrag.png](dynamic-recursive-models-in-unbbayes-mebn/SpeedMFrag.png)

9\. Set the LPD of *Speed(t)* to a script like below. This script indicates that there is a 10% probability of the vehicle to change speed, the speed will change "gradually" (i.e., no "jumps" like from static to mid/high speed), and the "default" distribution (when no parent is present -- the very 1st) is uniform.

~~~
if any tPrev have ( Speed = High ) [
   Mid = .1,
   High = .9
] else if any tPrev have ( Speed = Mid ) [
   Low = .1,
   Mid = .8,
   High = .1
]  else if any tPrev have ( Speed = Low ) [
   Static = .1,
   Low = .8,
   Mid = .1
] else if any tPrev have ( Speed = Static ) [
   Static = .9,
   Low = .1
] else [
   Static = .25,
   Low = .25,
   Mid = .25,
   High = .25
]
~~~

10\. To test the model, run a query (i.e., generate a "grounded" Situation-Specific Bayesian Network) by pressing the "Execute Query" button (the one with an icon of a triangle next to a thunder). The resulting grounded network should contain 3 nodes (because we created 3 instances of timesteps). You can insert an evidence to any node. The example below has an evidence setting "*Speed(T0) = Mid*".

![ExecuteQueryButton.png](dynamic-recursive-models-in-unbbayes-mebn/ExecuteQueryButton.png)

![SSBN.png](dynamic-recursive-models-in-unbbayes-mebn/SSBN.png)


## Recursive variables in PR-OWL 2

Compared to PR-OWL version 1, its version 2 has a better integration with the Description Logic (DL) semantics of OWL, so the responsibility for specifying and storing the order and mutual exclusiveness property of timesteps were transferred to OWL and its DL semantics. In other words, OWL/DL expressions and their constraints are now responsible for ensuring that timesteps follow a strictly linear order (in contrast to a "hard-coded" schema).

This ability to "import" logical restrictions from OWL (or DL) expressions allows us to have more flexibility in specifying recursive models, because compared to "hard-coded" schema, these OWL (DL) expressions can be edited more flexibly -- for instance to enable partially ordered stages instead of total/linear orders.


### Simple example in PR-OWL 2: Vehicle Speed

Most of the steps are the same from the ones of PR-OWL 1, EXCEPT the following differences:

1\. In the PR-OWL 2 mode, the TimeStep entity should not have the "Is Ordenable" \[sic\] option checked.

![TimeStepShouldNotBeOrdernableInPROWL2.png](dynamic-recursive-models-in-unbbayes-mebn/TimeStepShouldNotBeOrdernableInPROWL2.png)


2\. Another MFrag and another resident node must be created to represent the "previous" function (represents a function mapping an instance of TimeStep to its predecessor).

![previousMFrag.png](dynamic-recursive-models-in-unbbayes-mebn/previousMFrag.png)

3\. A new context node must be inserted to the MFrag of *Speed(t)* to add the contraint that forces *"tPrev = previous(t)* " (i.e., the ordinary variable *tPrev* is the predecessor of *t*)

![tprevEqualsPreviousT.png](dynamic-recursive-models-in-unbbayes-mebn/tprevEqualsPreviousT.png)

4\. The PR-OWL 2 ontology must be saved and opened in some OWL/DL editor so that an OWL object property can be created and mapped to the resident node with same name. Note: the heavyweight PR-OWL 2 plug-in of UnBBayes comes with a built-in OWL editor.

![previousObjectProperty.png](dynamic-recursive-models-in-unbbayes-mebn/previousObjectProperty.png)

![tSubjectInPrevious.png](dynamic-recursive-models-in-unbbayes-mebn/tSubjectInPrevious.png)


5\. Finally, the PR-OWL 2 ontology must be opened in some OWL/DL editor to add the following OWL assertions: *previous(T2) = T1*; *previous(T1) = T0*.

> ***IMPORTANT***: Due to the open-world assumption of OWL/DL, it's not so intuitive to specify that T0 has no predecessor at all.  To address this issue, we should "artificially" add the assertion "`previous(T0) = T0`" to instruct UnBBayes-MEBN to stop the recursion.

![previousIndividualAssertion.png](dynamic-recursive-models-in-unbbayes-mebn/previousIndividualAssertion.png)


!!! warning "Not checked"
    The PR-OWL 2 steps were not run. Step 4 uses the Protégé-based PR-OWL 2 plug-in, which does not build from source yet
    ([#156](https://github.com/UnBBayes/unbbayes/issues/156)); the steps were not tried with the text-mode plug-in.

Information about the PR-OWL 2 plug-in for UnBBayes-MEBN can be found in the following Wiki pages: 
* [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md).
* [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md)

## Extending the model

Please, note that the example in this document can be extended easily to domains with multiple "dynamic" nodes and even for hybrid (combination of "dynamic" nodes and "static" nodes) situations. 
For instance, additional "dynamic" nodes can be created by inserting new resident nodes with some argument of the type *TimeStep*.
On the other hand, "static" nodes can be created by adding new resident nodes with arguments other than *TimeStep*.
***However, complex types of recursion may NOT be fully functional in PR-OWL 1 mode.***

![extendedModel.png](dynamic-recursive-models-in-unbbayes-mebn/extendedModel.png)
