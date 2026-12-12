<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [Typed entities in UnBBayes-MEBN](https://sourceforge.net/p/unbbayes/wiki/Typed%20entities%20in%20UnBBayes-MEBN/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-27  
> **Copied:** 2026-12-03  
> **Updated here:** reviewed for [#150](https://github.com/UnBBayes/unbbayes/issues/150), nothing outdated found; checked against the code for [#311](https://github.com/UnBBayes/unbbayes/issues/311).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Checked in code against UnBBayes-MEBN 1.19.15-SNAPSHOT from the `modules/` tree (PR #161), on core 4.22.19-SNAPSHOT
    (`main` e7f4fa50e): the three kinds of entity are in `unbbayes.prs.mebn.entity` (`BooleanStatesEntityContainer` with
    true/false/absurd, `ObjectEntity`/`ObjectEntityInstance`, `CategoricalStateEntity`), and a resident node's states are
    one of `BOOLEAN_RV_STATES`, `CATEGORY_RV_STATES` or `OBJECT_ENTITY`. Boolean and categorical nodes were also used in
    the LPD checks of [UnBBayes-MEBN LPD script](unbbayes-mebn-lpd-script.md) (Java 21, macOS). The rest of the page is
    conceptual and was not changed.

# Typed entities in UnBBayes-MEBN

**Contents**

- [Typed entities in UnBBayes-MEBN](#typed-entities-in-unbbayes-mebn)
  - [The Boolean Entity: {false, true, absurd}](#the-boolean-entity-false-true-absurd)
  - [The Object Entity:](#the-object-entity)
  - [The Categorical Entity:](#the-categorical-entity)
- [T-Box/A-Box separation](#t-boxa-box-separation)


In the original MEBN theory (which is untyped), there is no explicit classification of Entities by their "types."

On the other hand, UnBBayes-MEBN offers a ***typed*** implementation comprising 3 basic "types" of "Entities," and therefore, instances/individuals can be one of such 3 basic types:  

1. ***Boolean Entity*** : for predicates or binomial events.
2. ***Object Entity***: for functions, or arbitrary multinomial events. 
3. ***Categorical Entity*** : it's a constant list/enumeration of instances.

-------

## The Boolean Entity: {false, true, absurd}

This simply represents a binary true/false value:

- The "absurd" value is just a special state to represent an invalid probability distribution (e.g., when all the context nodes fail).
- If the possible states/values of a resident node has this type, then the resident node represents a ***predicate***.
- All instances/individuals are known in advance: "true", "false", and "absurd." 
- A new resident node created in the GUI starts with these Boolean states (`MEBNController`).

- **Pros**: it's simple and computationally fast to handle.

- **Cons**: it's limited to only 3 possible values (while the "absurd" value should be treated as a special value for invalid distributions). 

-------

## The Object Entity: 

This is technically the default for non-boolean resident nodes. It represents a "class" of states/values:

- If the possible states/values of a resident node has this type, then the resident node represents a ***function***.
- Instances/individuals are NOT defined in advance. Findings can be used to specify what instances/individuals belong to an Object Entity. 

- **Pros**: it's more general/flexible than the Boolean entity and it can represent N possible values (and this N can be an arbitrary number/cardinality). Findings can be used to  change what instances/individuals belong to which Object Entity ("class") in a specific situation.

- **Cons**: it's hard to specify the local probability distribution of such nodes because the cardinality "N" and the possible states/values are technically unknown in advance (please, refer to the section about [T-Box/A-Box separation](#t-boxa-box-separation)).

-------

## The Categorical Entity: 

This is a *special* type of Object Entity in which we enumerate in advance a list of labels/values:

- It's similar to specifying a constant list instead of a class. For example:  "{Stationary, Slow, Medium, Fast}."
- The instances of Categorical Entities (e.g.,  "Slow," "Fast," etc.) are virtually instances of the top-most Object Entity. In other words, the content of this constant list are virtually instances/individuals of the root in the Object Entity hierarchy tree.

- **Pros**: can be used to define an Object Entity whose all possible values/states are known in advance. LPD scripts can be easily written when values are known in advance.

- **Cons**: less flexible/general than the "traditional" Object Entity because all values shall be completely elicited in advance (i.e., we cannot use the finding mechanisms in order to dynamically modify these values accordingly to a specific situation). 

-------

# T-Box/A-Box separation

In the perspective of Knowledge Engineering, a MEBN model comprises a *T-Box* (the "terminology" box, such as resident nodes, local probability distributions, object entities, ordinary variables, etc.), and an *A-Box* (assertions, propositions, or known facts about a specific situation of the world). 

Generally, the MFrags and the Object Entities represent the T-Box, while the findings (entity instances/individuals and resident node findings) represent the A-Box. 

The [wikipedia entry about A-Box](https://en.wikipedia.org/wiki/Abox) provides some introductory material about this concept of T/A-Box separation.

Please, also visit the wiki page about [Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md) for more details about MEBN findings.
