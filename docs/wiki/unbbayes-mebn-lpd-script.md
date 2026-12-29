<!-- frozen: edited by hand for main (issue #150). Copied from the SourceForge wiki by
     tools/wiki-import/import_wiki.py (issue #145), which no longer overwrites this file.
     Edit it like any other page; see docs/wiki/README.md. -->
> **Source:** [UnBBayes-MEBN LPD script](https://sourceforge.net/p/unbbayes/wiki/UnBBayes-MEBN%20LPD%20script/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2024-12-12  
> **Copied:** 2026-12-03  
> **Updated here:** for GitHub, git and Maven ([#150](https://github.com/UnBBayes/unbbayes/issues/150)); grammar checked against the current parser ([#311](https://github.com/UnBBayes/unbbayes/issues/311)); see [Changes made here](README.md#changes-made-here).  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

!!! info "Checked on 2026-12-04"
    Every script on this page, plus scripts for each grammar rule below, was parsed with `unbbayes.prs.mebn.compiler.Compiler`
    of UnBBayes-MEBN 1.19.15-SNAPSHOT from the `modules/` tree (PR #161), on core 4.22.19-SNAPSHOT (`main` e7f4fa50e),
    Java 21, macOS. The nodes come from this page's attachment [example.ubf](unbbayes-mebn-lpd-script/example.ubf). Only
    parsing was run; how a parsed script fills a CPT (the sections after the grammar) was checked in code.

**Contents**

- [UnBBayes-MEBN Local Probability Distribution (LPD) Script](#unbbayes-mebn-local-probability-distribution-lpd-script)
  - [Grammar of LPD Script in Backus–Naur Form](#grammar-of-lpd-script-in-backusnaur-form)
  - [LPD Script Does NOT Follow Imperative Paradigm](#lpd-script-does-not-follow-imperative-paradigm)
  - [Some Useful Techniques](#some-useful-techniques)
  - [The CARDINALITY function](#the-cardinality-function)
    - ["Emulating" complex conditions](#emulating-complex-conditions)
- [Soft/likelihood evidence for dynamically changing the probability of a node](#softlikelihood-evidence-for-dynamically-changing-the-probability-of-a-node)

# UnBBayes-MEBN Local Probability Distribution (LPD) Script
This document briefly describes the Local Probability Distribution (LPD) script of UnBBayes-MEBN. It was written for
version 1.14.13 and has been updated for version 1.19.15-SNAPSHOT (the source under `modules/unbbayes.prs.mebn`).
Older versions may have a different syntax or semantics.

The LPD script can be stored in a PR-OWL ontology by using the OWL data property http://www.pr-owl.org/pr-owl.owl#hasDeclaration; or http://www.pr-owl.org/pr-owl2.owl#hasDeclaration, whose domains are respectively the OWL classes http://www.pr-owl.org/pr-owl.owl#DeclarativeDist and http://www.pr-owl.org/pr-owl2.owl#DeclarativeDistribution. 
Consequently, if you open a PR-OWL ontology document, you will often find LPD scripts as ranges (values) of these data properties.

## Grammar of LPD Script in Backus–Naur Form

The following is a BNF grammar of the syntax of LPD script (words are non-terminals, and terminals are between quotation marks).


      table ::= statement | if_statement
      if_statement  ::=
      	"if" allop varsetname "have" "(" b_expression ")" statement
      	"else" else_statement
      allop ::= "any" | "all"
      varsetname ::= ident [ ("," | ".") ident ]*
      b_expression ::= b_term [ "|" b_term ]*
      b_term ::= not_factor [ "&" not_factor ]*
      not_factor ::= [ "~" ] b_factor
      b_factor ::= "(" b_expression ")"
             | ident [ "(" arguments ")" ] "=" ident [ "(" arguments ")" ]
      arguments ::= ident [ ("," | ".") ident ]*
      else_statement ::= statement | if_statement
      statement ::= "[" assignment_or_if "]"
      assignment_or_if ::= if_statement | assignment [ [ "," ] if_statement ]
      assignment ::= ident "=" expression [ "," assignment ]*
      expression ::= term [ addop term ]*
      term ::= signed_factor [ mulop signed_factor ]*
      signed_factor ::= [ addop ] factor
      factor ::= number | string | function | "(" expression ")"
      function ::= possibleVal
             | "CARDINALITY" "(" [ varsetname ] ")"
             | "MIN" "(" expression ( (";" | ",") expression )+ ")"
             | "MAX" "(" expression ( (";" | ",") expression )+ ")"
             | "UNIFORM" "(" ")"
             | user_function "(" [ expression [ (";" | ",") expression ]* ] ")"
      possibleVal ::= ident
      addop ::= "+" | "-"
      mulop ::= "*" | "/"
      ident ::= letter [ letter | digit ]*


The non-terminal *table* represents the script itself.

The non-terminal *number* is a sequence of decimal digits with at most one dot (for example `1`, `0.25` or `.5`). There is no exponent notation; a minus sign comes from *signed_factor*.

The non-terminal *string* is any text between double quotes (`"`). Strings are only useful as arguments of user-defined functions: assigning a string to a state is rejected ("Number (probability) expected").

Possible values of *letter* are characters from a to z (lower case letters), from A to Z (upper case letters), and underscore ("_").

Possible values of *digit* are the decimal characters {0,1,2,3,4,5,6,7,8,9}.

The non-terminal *varsetname* is a comma or dot-separated list of ordinary variables (which are used in arguments of parent nodes). Only parent nodes containing any of the variables declared in *varsetname* can be used in *b_factor*. 
Any declaration in the format *ident "=" ident* in *b_factor* which uses parent nodes with arguments not declared in *varsetname* will be automatically considerd as "false" (i.e. the test *ident "=" ident* will automatically fail).
From MEBN 1.24.0, both script editors warn about such a parent and name the variable that is missing ([#3181](https://github.com/UnBBayes/unbbayes/issues/3181)).

The left *ident* in *b_factor* is a name of a parent node or of an ordinary variable of the MFrag. The right *ident* is usually a possible state of that parent node (or an entity instance, when the left side is an ordinary variable). It can also be the name of another parent node or ordinary variable; the test is then true when both have the same value.

The optional *arguments* after a parent name list the ordinary variables in that parent's arguments, for example `Parent(x) = true`. Use them to tell apart two parents that are instances of the same resident node with different arguments.

The *possibleVal* is a possible state of the resident node which owns the LPD script, or a temporary variable declared earlier in the same block (see *assignment*).

The keywords `if`, `else`, `any`, `all` and `have` and the function names (`CARDINALITY`, `MIN`, `MAX`, `UNIFORM`) are not case-sensitive.
 
 The symbols &, |, ~ are respectively the Boolean operators AND, OR, NOT.
 Similarly, the symbols +, -, \*, / respectively represent addition, subtraction (or negative number), multiplication, and division operators.
 

If the *allop* non-terminal is "any", then the if-clause will be used when any states of parents match with the criterion in *b_expression*. On the other hand, if the *allop* non-terminal is "all", then the if-clause will be used when all states of parents match with the criterion in *b_expression*. See [next section](#lpd-script-does-not-follow-imperative-paradigm) about a description of what a "match" means.


The non-terminal *assignment* represents an assignment of some probability value to a state of current node. Assignments are **separated** by commas (i.e. the last assignment should not be followed by comma). If the left *ident* is not a state of the node, the assignment declares a temporary (user-defined) variable that later expressions in the block can use. A block can also start with assignments to temporary variables followed by a nested if-clause (the comma before `if` is optional); assignments to states are not allowed before a nested if-clause.

The *MIN* function returns the smallest of two or more numeric expressions (separated by **semicolons** or commas) provided in the argument. Similarly, the *MAX* returns the largest of them. Before plug-in MEBN 1.23.0 ([#2012](https://github.com/UnBBayes/unbbayes/issues/2012)) they took exactly two.

The *UNIFORM* function takes no argument and returns 1 divided by the number of states of the node.

A *user_function* is a function contributed by another plug-in: a class implementing `unbbayes.prs.mebn.compiler.extension.IUserDefinedFunctionBuilder`, declared as an extension of the `UserDefinedLPDFunction` extension point of the `unbbayes.prs.mebn` plug-in. Its arguments are separated by semicolons or commas. The MEBN plug-in itself ships no such function; any other name followed by `(` is an error.

The argument of *CARDINALITY* needs to be the *varsetname* (comma or dot-separated list of ordinary variables) used in an if-clause where the function is invoked. This function counts the **number of combinations of parents** that passed the if-clause. If the function is invoked within a nested if-clause, then *varsetname* will identify which if-clause the function refers to. If this function is invoked with no arguments, then it will simply count the number of parents (instead of the number of combination of parents) regardless of the if-clause. More details are described in [later section](#the-cardinality-function).


It is recommended that Boolean expressions are **fully parenthesized**. Numeric expressions follow the usual rules: `*` and `/` bind tighter than `+` and `-`, and each operator is left associative, so `0.1 + 0.2 + 0.3` is 0.6, `0.9 - 0.3 - 0.1` is `(0.9 - 0.3) - 0.1` and `0.1 + 0.2 * 3` is 0.7. Before plug-in MEBN 1.23.0 ([#2012](https://github.com/UnBBayes/unbbayes/issues/2012)) *expression* and *term* took **one** operator each, so a repeated operator needed parentheses; scripts written that way still compile to the same tables.

An operand of `+`, `-`, `*` or `/` must be a number: a quoted string, or a name that is not a state or a variable declared before, is an error. A syntax error names the token found and its line and column in the script, such as `']' expected, but found '0' at line 3, column 12`.

If every state of the node is declared and the probabilities add up to less than 1, the script is rejected ("the sum must be 1").

!!! note "Before MEBN 1.24.0"
    Earlier versions took a lower-case `i` after a comma for the start of a nested `if`. They reject an assignment such as `ival`
    in `[ s1 = .5, ival = .1, s2 = .4 ]`, and a nested `IF` in capitals after an assignment. MEBN 1.24.0 reads both
    ([#2951](https://github.com/UnBBayes/unbbayes/issues/2951)).

## LPD Script Does NOT Follow Imperative Paradigm

The script of LPD does not follow a imperative paradigm, so it is not designed to be a set of detailed instructions to be sent to the reasoner. Instead, the LPD script works as a set of matching criteria. That is, it works much closer to logic programming, where you specify criteria (conditions) for the results you want, and the reasoner will come out with the records which matches the criteria.


The following procedure is a simplified description of how LPD script works after a Situation-Specific Bayesian Network (SSBN) is generated--by executing a query. Please notice that an SSBN is a "classic" Bayesian network, thus all nodes in it will have a Conditional Probability Table (CPT) which describes the conditional probability of all possible states of parent nodes.

1. Open the CPT of a node.
2. Open the LPD of the resident node in which node is an instance of.
3. For each column of CPT (i.e. iterate on each possible combinations of states of parents of the node): 
    3.1. Find which if-clause matches with current column. 
    3.2. Fill probability of current column with the statement associated with the if-clause we found.


For example, suppose that we have a boolean resident node called *MyNode(y)*, with a boolean resident node *Parent(x)* as its parent, and the LPD of *MyNode* looks like the following (this script represents a deterministic AND):

```prolog
if all x have ( Parent = true ) [
   true = 1
] else [
   false = 1
]
```


Additionally, suppose that the CPT of an instance of MyNode in the SSBN looks like the following (please, notice that the "absurd" state was omitted for simplicity):


States  | Parent(A1)=true, Parent(A2)=true | Parent(A1)=true, Parent(A2)=false  | Parent(A1)=false, Parent(A2)=true | Parent(A1)=false, Parent(A2)=false
-------------------  | ----- | -----  | ------ | -------
**MyNode = true**  | p1   | p3     | p5    | p7
**MyNode = false** | p2   | p4    |  p6   | p8


The LPD script will virtually iterate on each column (except the 1st column, which is a header for other columns) of the above table, check which if-clause matches with the states of the parent nodes Parent(A1) and Parent(A2), and fill the values of p1,...,p8 accordingly to the matches.

For instance, the 1st column says Parent(A1) = true, Parent(A2=true), which matches with *if all x have ( Parent = true )* , thus p1 and p2 will be filled with the corresponding statement *true = 1* (i.e. p1 = 1, and p2 = 0). 

All other columns will only match with the *else* clause, so p3, p4, p5, p6, p7, and p8 will be filled with *false = 1* (i.e. p4, p6, and p7 will be 1, and the others will be 0).


## Some Useful Techniques

States that are not declared in probability statements between square brackets (i.e. between [ and ]) will have remaining probabilities uniformly distributed.

For example, suppose we have a node "RX1" with 4 possible categorical states {s1, s2, s3, and s4}, 

Also suppose the following is the LPD script for RX1:

     [
          s1 = .5,
          s3 = .1
     ]

Then, the remaining probability 1-(0.5+0.1) = .4 will be uniformly distributed to other states.
In other words, the above distribution is equivalent to the following distribution:


     [
          s1 = .5,
          s3 = .1,
          s2 = .2,
          s4 = .2
     ]

It is also possible to make references to values of states previously declared within the same block (i.e. within the square brackets). For example, the following statement is also equivalent to the above:


     [
          s1 = .5,
          s3 = .1,
          s2 = (1 - (s1 + s3))/2,
          s4 = 1 - (s1+(s2+s3))
     ]


**If no LPD script is provided, then by default the uniform distribution will be used.**


Nested if-clauses and temporary variables are also supported:


```prolog
if any ov have (~ Parent=absurd) [

    temp = CARDINALITY()

    if any ov have (Parent=true) [
        true = MIN(1 ; (temp * 0.4)),
        false = 1 - true
    ] else [
        false = 1
    ]

] else [
    absurd = 1
] 
```


## The CARDINALITY function

As previously stated, the *CARDINALITY* function does not count the number of instances of the variables provided in the arguments. Instead, it counts how many **combinations** of parents has passed the if-clause. One exception is when *CARDINALITY* is invoked with no arguments. If it is called with no arguments, then it will return how many parents the current node (i.e. the owner of the LPD) has.

The following script is an example of *CARDINALITY* with arguments. This is just an example of a script whose probabilities will change proportionally to how many combinations of Parent1 and Parent2 have state true, but if all instances of Parent1 is true then the distribution will be slightly different. The owner of the LPD is a boolean node (possible values are true/false/absurd), and the parents are two boolean nodes *Parent1(x)* and *Parent2(y)*.


```prolog
if any x.y have ( Parent1 = true & Parent2 = true ) [
   if all x have ( Parent1 = true ) [
      true  = MIN( 1 ; MAX( 0 ; 1-(1/CARDINALITY( x ) )) ),
      false = 0,
      absurd = 1-true
   ] else [
      true = MIN( 1 ; MAX( 0 ; 1-(1/CARDINALITY( x.y ) )) ),
      absurd = 0,
      false = 1-true
   ]
] else [
   absurd = 1
]
```
 


The following script is an example of *CARDINALITY* without arguments. This script simply counts how many parents the node has. The possible values of the owner of the LPD are {zero, one, two, more}, and the parent of the owner of the LPD is a boolean node called *ParentToCount(y)*. 
The probability of state *one* will be set to 100% if there are only 1 instance of  *ParentToCount*. The probability of state *two* will be set to 100% if there are only 2 instances of  *ParentToCount*.  The probability of state *more* will be set to 100% if there are 3 or more instances of  *ParentToCount*.  Or else, the probability of state *zero* will be set to 100%.

```prolog
if any y have ( ParentToCount = absurd |   ~ ParentToCount = absurd) [
   zero = (1 -  min(1; max(0; CARDINALITY()))),
   one = (1 -  min(1; max(0; CARDINALITY() - 1)))  - zero,
   two =  (1 -  min(1; max(0; CARDINALITY() - 2))) - (zero + one),
   more = ((1-zero)-one)-two
] else [
   zero = 1
]
```


### "Emulating" complex conditions

A combined use of temporary variables, MIN/MAX functions (i.e., functions that return the smaller/larger value among its arguments), and cardinality functions can be used to represent complex rules of conditions. 

For instance, the LPD script below will set the probability of the child node to P(TRUE) = 100% **whenever more than half of its parents have the value TRUE** (but all parents with the value ABSURD will be ignored).


```prolog
if any arg1 have ( ~ Parent = absurd ) [
    NUM_PARENTS_EXCEPT_ABSURD = CARDINALITY(arg1),
    if any arg2 have (Parent = true) [
        POSITIVE_WHEN_MAJORITY_OTHERWISE_NEGATIVE = (CARDINALITY(arg2) / NUM_PARENTS_EXCEPT_ABSURD) - (1/2),
        ZERO_OR_BIG_NUMBER = (MAX(0 ; POSITIVE_WHEN_MAJORITY_OTHERWISE_NEGATIVE ) * 99999),
        true = MIN(1 ;  ZERO_OR_BIG_NUMBER),
        false = 1 - true, 
        absurd = 0
    ] else [false = 1]
] else [absurd = 1]
```


# Soft/likelihood evidence for dynamically changing the probability of a node
Evidence can be inserted/specified in order to dynamically change the probability of a node in runtime (in contrast to LPDs, evidence can be inserted after the MEBN is compiled -- i.e. after SSBN is generated).

In contrast to the "default" hard evidence (which will set a state of a node to 100%) or "negative" hard evidence (which will set a state to 0%), there is a concept called likelihood evidence, which can be used to specify a likelihood ratio (to indicate that, for example, a state is twice more likely then another) and the evidence will update the probability of a node accordingly to the provided likelihood.
Similarly, a concept called soft or virtual evidence can be used to update the probability of a node to a desired value.

A description of how to use soft/likelihood evidence in the MEBN plug-in is available in the following link:

https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/simpleSoftEvidence.doc/download

---

**Attachments of the SourceForge page:**

- [example.owl](unbbayes-mebn-lpd-script/example.owl) (138669 bytes)
- [example.ubf](unbbayes-mebn-lpd-script/example.ubf) (2365 bytes)
