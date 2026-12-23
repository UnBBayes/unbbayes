# Building the situation-specific Bayesian network from an MTheory

**Status:** Draft — **Issue:** [#2558](https://github.com/UnBBayes/unbbayes/issues/2558) —
**Updated:** 2026-12-22 —
**Code:** [`LaskeySSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/laskeyalgorithm/LaskeySSBNGenerator.java),
[`BuilderStructureImpl`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderStructureImpl.java),
[`MFragContextNodeAvaliator2`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/MFragContextNodeAvaliator2.java),
[`PruneStructureImpl`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/PruneStructureImpl.java),
[`BuilderLocalDistributionImpl`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderLocalDistributionImpl.java),
[`SSBN`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/SSBN.java)

## Summary

A MEBN model (an *MTheory*) does not contain a Bayesian network. It contains reusable fragments
(*MFrags*) that say how a random variable depends on others, for any entities. To answer a query
("what is the probability that machine M1's engine is overheated, given these findings?") the
engine must first build an ordinary Bayesian network for that query: the **situation-specific
Bayesian network (SSBN)**. It then runs normal Bayesian-network inference on it.

UnBBayes does this in five steps: **initialise** the query and finding nodes; **expand** them
backwards to their parents, MFrag by MFrag, using the knowledge base to evaluate context nodes;
**prune** nodes that cannot matter; **generate the local distributions** (CPTs) from the LPD
scripts; and **compile and propagate** with the junction tree. The expansion is the part that grows
with the number of entities, and its output is what the junction tree has to hold in memory.

The algorithm follows Laskey's SSBN construction in outline. It departs from it in one important
way: the algorithm of Laskey's 2006 report (the basis of Laskey, 2008) is an *anytime* process that makes a sequence of approximate networks and
can handle infinitely many parents. UnBBayes builds one finite network in a single pass, and stops
with an error if it passes a node limit. The [table of differences](#how-it-differs-from-the-paper)
lists the others.

It lives in the MEBN plug-in
([`modules/unbbayes.prs.mebn`](https://github.com/UnBBayes/unbbayes/tree/main/modules/unbbayes.prs.mebn))
and is the default generator of the MEBN editor's query panel.

How to read this note: [The problem](#the-problem) and [The theory](#the-theory) give the algorithm,
each step with a picture, the math, pseudocode and the UnBBayes code.
[A worked example](#a-worked-example) walks one small MTheory through the steps, in words.
[From theory to code](#from-theory-to-code) is the class map, and
[Complexity and limits](#complexity-and-limits-in-practice) says where it gets slow.

!!! info "Where the numbers come from"
    This note has **no numbers from a run**: nothing was run to write it, and it contains no
    measured sizes or times. Everything about the code comes from reading the source on the date
    above, and is marked *reading* in the tables. Where the example needs numbers, a TODO line
    names the run that would give them. The description of Laskey's algorithm comes from her
    technical report of 2006, because the journal article was behind a paywall (see
    [References](#references)).

## Origin

**Knowledge-based model construction (KBMC).** Wellman, Breese and Goldman (1992) proposed building
a decision model on demand from a knowledge base of small reusable pieces, instead of keeping one
fixed network. The network is assembled for the question asked.

**Situation-specific networks.** Mahoney and Laskey (1998) defined a *situation-specific network*
as a minimal network that is complete for a query about target variables, given evidence and
context variables. They gave conditions on the knowledge base under which a network built from
fragments answers the query as the full model would, and described the construction from a
knowledge base of network fragments.

**MEBN.** Laskey (2008), *MEBN: A language for first-order Bayesian knowledge bases*, *Artificial
Intelligence* 172(2–3), 140–178, gives the language (MFrags, resident, input and context nodes, an
MTheory as a set of MFrags), its semantics as a joint distribution over the instances of its
random variables, and an inference algorithm, SSBN construction, that builds a sequence of
Bayesian networks from an MTheory in response to a query. The technical report that came before the
article (Laskey, 2006) states the algorithm in its Appendix A.2 as nine steps. Its main properties,
as the report states them:

- It takes a query as a set of *target* random-variable instances and a set of *finding*
  instances, and starts from a network containing both.
- Each round it adds parent instances, removes nodes that cannot affect the query, sets local
  distributions, runs ordinary Bayesian-network inference, and decides whether to stop.
- If it terminates, the answer is exact. If it does not, the sequence of networks is an *anytime*
  approximation that converges to the correct answer, and the report shows that an inconsistent
  set of findings is detected in finitely many steps (report, §4.6 and Appendix A.2).

**UnBBayes.** The UnBBayes-MEBN tool was described by Carvalho, Ladeira, Santos, Matsumoto and
Costa (2009), and its PR-OWL ontology layer builds on Costa's thesis (2005) and on PR-OWL 2 (Carvalho,
Laskey and Costa, 2013). The Javadoc of the generator classes names Laskey (2008) as the source of
the algorithm and credits Laécio L. dos Santos as the first author of the code. I did not read the
2009 chapter, so I do not say what it states about the SSBN step.

## What UnBBayes implements

The default generator is
[`LaskeySSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/laskeyalgorithm/LaskeySSBNGenerator.java),
in the MEBN plug-in. Its `generateSSBN(queryList, knowledgeBase)` runs the steps in order, each
behind a switch in
[`LaskeyAlgorithmParameters`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/laskeyalgorithm/LaskeyAlgorithmParameters.java):

| Step | Method | Does |
|---|---|---|
| 1. Initialise | `initialization` | one node per query, one per finding in the model |
| 2. Build structure | [`BuilderStructureImpl.buildStructure`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderStructureImpl.java) | expand to parents, evaluate context nodes |
| 3. Prune | [`PruneStructureImpl`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/PruneStructureImpl.java) with [`BarrenNodePruner`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/BarrenNodePruner.java) and [`DSeparationPruner`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/DSeparationPruner.java) | drop barren and d-separated nodes |
| 4. Local distributions | [`BuilderLocalDistributionImpl`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderLocalDistributionImpl.java), [`CPTForSSBNNodeGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/cptgeneration/CPTForSSBNNodeGenerator.java) | turn the nodes into a `ProbabilisticNetwork`, run each LPD script to fill its CPT |
| 5. Compile and propagate | `SSBN.compileAndInitializeSSBN` | junction tree ([`JunctionTreeAlgorithm`](https://github.com/UnBBayes/unbbayes/blob/main/src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java), see the [junction tree note](junction-tree.md)), then enter the findings |

How a user reaches it: the MEBN editor's query panel calls `MEBNController.executeQuery`, which
creates a `LaskeySSBNGenerator` unless the user chose another generator
([`MEBNController`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/controller/mebn/MEBNController.java));
the headless API
[`HeadlessMebn`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/HeadlessMebn.java)
builds one SSBN per question, and the
[library guide](https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/library.md) shows its output, which
includes the SSBN's size. The other generators are in [Variants](#variants-in-unbbayes). The
generator is an extension point, `ISSBNGeneratorBuilder`, so a plug-in can register another. Since
which version it exists in this form I could not tell from the source.

## How it differs from the paper

"The paper" here is Laskey's algorithm as stated in her 2006 technical report, Appendix A.2, the
basis of the journal article (Laskey, 2008). The article's text was not available: no free copy was
found on 2026-12-22 (her GMU pages returned 403 and 404), so where this note says "Laskey's
algorithm" it means the report's. All rows were found
by reading the code. Nothing was run, so every row is *reading*. Rows marked (inferred) rest on my
reading of how the pieces fit, not on a line of code that says it.

| Step | Laskey (report, Appendix A.2) | UnBBayes | Why, if known |
|---|---|---|---|
| Initial query set | targets plus a *finite subset* of the findings | the queries, plus **every** finding of every resident node in the MTheory (`initialization` loops over all MFrags) | not stated. Simpler; later pruning removes unrelated findings |
| Initial arcs | arcs from parent instances in the home MFrag, only for influencing configurations | no arcs at first; arcs appear while parents are created | |
| Iteration | a sequence of approximate networks B0, B1, …; each round adds finitely many parents and findings; an *anytime* process | one network: the loop in `buildStructure` runs until no node is unfinished; `getLastIterationCount()` returns 1 | the code comment says it is "not a iterative method" |
| Which parents are added | a finite number per round, in an order that eventually adds all of them | **all** parent instances of a node at once: every combination of entities for the parent's free ordinary variables that the context allows | |
| Infinitely many parents | the process still works, as an approximation | the build only ends if the set is finite; past `NUMBER_NODES_LIMIT` it throws `SSBNNodeGeneralException` and returns no network | the default of the limit is stated in three different ways, see [Surprises](#surprises-in-the-code) |
| Context and influencing configurations | arcs not matching an influencing configuration are removed | context nodes are evaluated against the knowledge base ([`MFragContextNodeAvaliator2`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/MFragContextNodeAvaliator2.java)); if a context node fails, the whole MFrag instance uses its default distribution and a warning is recorded (inferred: this is the counterpart of removing the arc) | |
| A context node the knowledge base can't decide | influencing configurations and default distributions handle a context that isn't satisfied (report, Appendix A.2) | on main since #2536 (merged 2026-12-22), not yet in a release, a context node whose formula the knowledge base answers only UNKNOWN, during the search for an ordinary variable's entities, **stops the query** with `UnknownContextNodeException`, which names the node, the MFrag and the entities ([`MFragContextNodeAvaliator2`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/MFragContextNodeAvaliator2.java)); before, it ended in a `NullPointerException` (#2480) | a clear error instead of a crash; whether it should take the context-uncertainty path instead is open (#2549) |
| Several context parents | no such limit in the report | at most **one** context-node parent per node: a second one throws `ImplementationRestrictionException` | implementation restriction, named as such in the code |
| Pruning | inside the loop, every round: barren nodes, nodes d-separated from the targets by findings, and *nuisance* nodes | once, after the build: barren and d-separated nodes. No nuisance-node removal (a search for "nuisance" in the SSBN code finds nothing) | |
| Local distributions | values of each variable capped at N<sub>i</sub> (extra values grouped); a *leak parent* stands for the instances not yet enumerated | the full LPD script is run for every node, giving a full CPT. No cap on values, no leak parent (a search for "leak" finds nothing) | with all parents enumerated, a leak parent is not needed |
| Inference per round | run Bayesian-network inference every round; probability zero for the findings means an inconsistent theory | once, at the end, with the junction tree; I found no explicit check in the SSBN classes for findings of probability zero. What the junction tree does for them was not traced | |
| Hypothesis management | cached marginals, conflict indicators, execution management are discussed (report §4.6) | none | |
| Many parents | not in the algorithm | optional **chains**: if `ResidentNode.isToLimitQuantityOfParentsInstances()` is set, a node's parents are split into a chain of nodes with at most two parents each (`MAX_NUM_PARENTS_IN_CHAIN`) | keeps CPTs small. Valid only when the LPD can be written as a chain, such as a Boolean OR |
| Recursion | recursive MFrags are part of the language | an input node that points to its own resident node is *ordered* if one of its ordinary variables has an order type: the parent is the *previous* instance (`createRecursiveParents`). Otherwise it is treated like any other parent and the user must make the network acyclic with context nodes and findings | |
| Reuse of MFrag instances | not in the report | none: a new `MFragInstance` is built for each unfinished node, with a code comment that says the equal-instance check is not made. So context nodes of an MFrag are evaluated again for each node (inferred from reading) | |

### Surprises in the code

- **Three defaults for the node limit.** The Javadoc of `NUMBER_NODES_LIMIT` says the default is 1000;
  the constructor of `LaskeyAlgorithmParameters` sets `"100000"`; the field in `BuilderStructureImpl`
  starts at 10,000,000 and is overwritten by the parameter. The effective default is the constructor's.
- **`RECURSIVE_LIMIT` is never read.** It is defined and has a Javadoc, but nothing in the main source
  uses it (a search finds only its definition).
- **`evaluateUnfinishedRV` does not check `isFinished`.** A node that was finished while expanding
  an earlier node of the same MFrag instance can still be in the list of unfinished nodes of this pass
  and be evaluated again, with a fresh `MFragInstance`. Whether this changes the network, or only
  wastes time, I did not test.
- **Node lookup is a linear scan.** `SSBN.addSSBNNodeIfItDontAdded` compares the new node with every
  existing node. Each new parent therefore costs time proportional to the network built so far.
- **Dead code stays.** `createParents` for a resident parent starts with a "fix for a unknown Bug
  (mystic)" that returns no parents when the parent is the node's own resident node; the old
  multi-network path of `buildLocalDistribution` is a large commented-out block.
- **The Bayes-Ball generator's Javadoc spells the author "Schachter".** The paper's author is Shachter.

## State of the art

Laskey's SSBN construction is a *grounding* method: it builds a propositional network for the
query, then runs a propositional algorithm on it. Its closest counterparts are other query-driven
grounding methods, and the main later work on the same problem has moved in four directions. Each source below is in [References](#references) with the
date it was checked.

- **Query-driven grounding elsewhere.** ProbLog reduces inference to weighted model counting on a
  weighted Boolean formula built from the ground program (Fierens et al., 2015, *TPLP* 15(3); checked
  on Crossref); that it grounds only the part relevant to the query is the reviewer's description of
  the paper's body, which I did not read *(unverified)*. BLOG's open-universe models (Milch et al.,
  2005) and knowledge-based model construction for PRMs (Koller and Pfeffer, 1998) are the other
  classic counterparts *(unverified: their proceedings pages could not be fetched)*. On what was
  read, UnBBayes's single-pass grounding plus barren and d-separation pruning does the same job as a
  relevant-grounding step; it is level in kind, and no measurement compares them.
- **Lifted inference** avoids grounding by treating interchangeable individuals together. Kimmig,
  Mihalkova and Getoor (2014) survey lifted graphical models. Braun and Möller (2016) gave the
  *lifted junction tree algorithm*; their 2018 IJCAI paper says it uses a first-order cluster
  representation of the model with lifted variable elimination as a subroutine, and that answering
  a query over several interchangeable variables by shattering the model causes "unnecessary
  groundings", which parameterised queries avoid. Van den Broeck, Kersting, Natarajan and Poole
  (2021) collect the field in one book, "recent significant advances in the area of lifted
  inference".
- **Statistical relational AI as a whole.** De Raedt, Kersting, Natarajan and Poole (2016) is the
  survey of the field that puts logic, probability and computation side by side.
- **Probabilistic programming.** The model is a program, not a set of fragments, and there is no
  network to build first. Pyro (Bingham et al., 2019) is built on PyTorch and uses stochastic
  variational inference; Gen (Cusumano-Towner et al., 2019) is a system with "programmable
  inference". I read only the abstract of Pyro and the title of Gen.
- **MEBN itself.** Park and Laskey (2019) give MEBN-RM, a set of rules and an open-source Java tool
  that map a relational schema to a partial MEBN model; it addresses building the MTheory, not the
  SSBN step.

**Where UnBBayes stands:** *behind* on the inference step. It grounds the whole relevant set of
instances, builds full CPTs, and runs a ground junction tree; it has no lifted algorithm and no
approximate SSBN. Its pruning (barren nodes and d-separation) is the standard exact reduction. The
evidence is reading the code and the sources above. I have not compared UnBBayes with any of those
tools on a common model.

## Open questions

- **How much of the SSBN is redundant?** Pruning runs once, after the build. UnBBayes already has a
  generator that prunes during expansion, [`BayesBallSSBNGenerator`](#variants-in-unbbayes). Test: on
  the shipped examples, compare it with `LaskeySSBNGenerator` on nodes built, nodes after pruning,
  time and posteriors (which must agree). A large gap in nodes built would favour pruning early; no
  new code is needed for the test. The counts are printed by the `Benchmark Overview` lines of
  `LaskeySSBNGenerator` when debug output is on.
- **Does re-evaluating the MFrag instance for each node cost much?** Count calls to the knowledge
  base per query on the shipped examples, then cache by MFrag and bindings and count again.
- **Would lifting pay off on the models we have?** A node with many parents of one kind (an "any
  of N suspects") has a CPT that is exponential in N. The
  [noisy-MAX plug-in](#variants-in-unbbayes) and the chain option hide this inside the compile
  step. A test: for the shipped examples, how many SSBN nodes are instances of the same resident
  node with the same parents' structure? If that share is high, a lifted step has something to find.
- **What should happen at the node limit?** The 2006 report's algorithm would return the approximate
  network. UnBBayes throws. Is an approximate SSBN useful to MEBN users, and with what leak or
  default distribution? Test: truncate the expansion at depth *d* with a default distribution for
  the cut parents, and compare the posterior with the full build on small models.
- **Do impossible findings give a clear error?** The report detects them by a zero probability. I did
  not trace what the junction tree does in that case. Test: a model with a finding of probability
  zero; the result should be a message, not a wrong number.
- **When should an undecided context node become a parent rather than an error?** Since #2536 an
  UNKNOWN context result stops the query; `ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY` already makes a
  context node a parent of the node in another path (#2549). Test: on a model whose knowledge base
  leaves one context undecided, compare the posterior with the context as a parent against the two
  worlds where it is true and false, weighted by its prior; the parent version should equal that
  mixture.
- **Is the "one context parent" restriction needed?** Give a model with two reference-uncertain
  ordinary variables and see which part of the CPT generation fails.

## The problem

A **MEBN theory** (MTheory) is a set of **MFrags**. An MFrag has *ordinary variables* (typed
placeholders such as `m` for a machine), **resident nodes** (random variables the fragment defines,
such as `EngineStatus(m)`, each with a local probability distribution (LPD)), **input nodes**
(references to resident nodes of other fragments), and **context nodes** (logical conditions the
ordinary variables must satisfy for the fragment to apply, such as `IsIn(m, r)`). Substituting
entities for the ordinary variables gives *instances* of the random variables, such as
`EngineStatus(M1)`.

A **query** gives target instances $Q$ and finding instances $E = e$ (the observed values). We want

$$
P(Q \mid E = e)
$$

under the joint distribution that the MTheory defines on all the instances. That joint may be over
infinitely many variables. The **SSBN** is a finite Bayesian network that contains the variables
that matter for this query. Following Mahoney and Laskey (1998), it should be a *minimal* network
that is *complete* for the query: answering the query on it gives the same result as on the full
model. Once we have it, the problem is ordinary: with $\mathrm{pa}(X)$ the parents of $X$ in the
SSBN,

$$
P(\mathbf{X}) = \prod_{X \in \mathrm{SSBN}} P\bigl(X \mid \mathrm{pa}(X)\bigr)
$$

and the junction tree computes $P(Q \mid E = e)$ from it.

Notation used below: $\mathcal{M}$ is the MTheory; $\mathrm{home}(X)$ is the MFrag where the random
variable $X$ is a resident node (its *home MFrag*); a **grounded** variable is an instance such as
`EngineStatus(M1)`; $K$ is the knowledge base that holds the entities, the facts the context nodes
refer to, and the findings.

## The theory

Laskey's construction (as the 2006 report states it, the basis of Laskey, 2008) is *backward chaining over the MFrags*: start from the query and the findings,
and for each variable instance, instantiate its home MFrag to find the parent instances, until the
network is closed. Then prune, set the distributions, and call a standard algorithm.

```mermaid
graph LR
    I["1. initialise<br/>targets and findings"] --> X["2. expand<br/>parents, context nodes"]
    X --> P["3. prune<br/>barren, d-separated"]
    P --> L["4. local distributions<br/>LPD script to CPT"]
    L --> J["5. compile and propagate<br/>junction tree"]
```

In Laskey's 2006 report the loop repeats expand, prune and inference, with a stopping rule; in UnBBayes
each step runs once (see [How it differs](#how-it-differs-from-the-paper)).

### The running example

The pictures use a small MTheory, invented for this note (it is **not** a model shipped with
UnBBayes, and no UnBBayes run was made on it). It is close to the equipment-diagnosis example in
Laskey's report (§4.6, Figure 9): two machines that may share a room.

```mermaid
graph TD
    subgraph MachineFrag ["MFrag Machine(m)"]
        CM["context: IsIn(m, r)"]
        ES["resident: EngineStatus(m)"]
        IRT["input: RoomTemp(r)"]
        IRT --> ES
    end
    subgraph RoomFrag ["MFrag Room(r)"]
        RT["resident: RoomTemp(r)"]
        AC["resident: ACStatus(r)"]
        AC --> RT
    end
    RT -. "RoomTemp(r) is the home of the input node" .-> IRT
```

The knowledge base says that entities `M1` and `M2` are machines, `R1` and `R2` are rooms, and (in
case A) `IsIn(M1, R1)` and `IsIn(M2, R1)`, or (in case B) `IsIn(M2, R2)`. The query is
`EngineStatus(M1)`. The finding is `EngineStatus(M2) = Overheated`.

### 1. Initialise

Put the target and finding instances into the network, unconnected.

**The math.** The initial query set is $Q_0 = Q \cup E_0$, where $E_0$ is a finite subset of the
finding instances. The network $B_0$ has the nodes $Q_0$ (Laskey, 2006, Appendix A.2, steps 1–2).

**Pseudocode.**

```text
initialise(M, Q, E, K):
    nodes ← {}
    for each target q in Q:            add node q, marked unfinished
    for each finding f in E:           add node f with its state, marked unfinished
    return nodes
```

**The code.** [`LaskeySSBNGenerator.initialization`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/laskeyalgorithm/LaskeySSBNGenerator.java)
(excerpt, lines left out marked `// …`):

```java
for(Query query: queryList){
    SimpleSSBNNode ssbnNode = SimpleSSBNNode.getInstance(query.getResidentNode()); 
    query.setSSBNNode(ssbnNode); 
    // …
    ssbnNode.setFinished(false); 
    ssbn.addSSBNNodeIfItDontAdded(ssbnNode);
    ssbn.addQueryToQueryList(query); 
    // …
}
// …
for(MFrag mFrag: mebn.getMFragList()){
    for(ResidentNode residentNode: mFrag.getResidentNodeList()){
        for(RandomVariableFinding finding: residentNode.getRandomVariableFindingList()){
            // …
            ssbnNode = ssbn.addSSBNNodeIfItDontAdded(ssbnNode); 
            ssbnNode.setState(finding.getState()); 
            ssbnNode.setFinished(false); 
            ssbn.addFindingToFindingList(ssbnNode); 
```

*Departs:* all findings of the model are taken, not a finite subset (the paper adds more findings
in later rounds). The findings come from the MTheory's own `RandomVariableFinding` lists here; the
expansion step also asks the knowledge base for findings (below).

| Case A | Case B |
|---|---|
| nodes: `EngineStatus(M1)` (query), `EngineStatus(M2)` (finding), no arcs | the same |

### 2. Expand

For each unfinished node, instantiate its home MFrag with the node's entities, evaluate the context
nodes, and create a parent node for every parent instance. Repeat until nothing is unfinished.

**The math.** For an instance $X(\mathbf a)$ with home MFrag $F$, the *candidate parents* are the
instances $Y(\mathbf b)$ of the resident and input nodes that $F$ lists as parents of $X$, where
$\mathbf b$ agrees with $\mathbf a$ on shared ordinary variables and the remaining ordinary
variables take every value for which the context nodes of $F$ hold in $K$ (Laskey, 2006,
Appendix A.2, step 2: "an instance of a parent ... in the home fragment", restricted to influencing
configurations):

$$
\mathrm{pa}\bigl(X(\mathbf a)\bigr) = \bigl\lbrace\, Y(\mathbf b) : Y \in \mathrm{parents}_F(X),\ \mathbf b \sim \mathbf a,\ K \models \mathrm{ctx}_F(\mathbf a, \mathbf b) \,\bigr\rbrace
$$

**Pseudocode.**

```text
expand(nodes):
    while some node n in nodes is unfinished:
        for each unfinished n:
            frag ← instance of home MFrag of n, with n's entities bound
            evaluate context nodes of frag against K          // may bind more variables
            if context fails: mark frag "use default distribution"; continue
            if K has a finding for n: set n's state
            for each resident parent y of n in frag:
                for each combination b of free variables allowed by the context:
                    p ← node for y(b), reusing it if it already exists
                    add arc p → n
                    expand p inside the same frag                 // depth first
            for each input parent y of n:
                for each combination b: p ← node for y(b), unfinished; add arc p → n
            mark n finished
```

**The picture, case A.** Pass 0 handles the two unfinished nodes. Both create the same
`RoomTemp(R1)` (found once, reused once) as an unfinished input-node parent:

```mermaid
graph LR
    subgraph before ["Before pass 0"]
        A1["EngineStatus(M1) · query"]
        B1["EngineStatus(M2) · finding"]
    end
    subgraph after ["After pass 0"]
        A2["EngineStatus(M1) · query"]
        B2["EngineStatus(M2) · finding"]
        R2["RoomTemp(R1) · unfinished"]
        R2 --> A2
        R2 --> B2
    end
    before --> after
```

Pass 1 finds `RoomTemp(R1)` unfinished and evaluates it in the MFrag `Room`. There `ACStatus` is a
*resident* parent in the same fragment, so it is created and evaluated at once (depth first).
Nothing is unfinished and the loop stops:

```mermaid
graph LR
    AC["ACStatus(R1)"] --> RT["RoomTemp(R1)"]
    RT --> ES1["EngineStatus(M1) · query"]
    RT --> ES2["EngineStatus(M2) · finding"]
```

**Case B** (`M2` is in `R2`): pass 0 creates `RoomTemp(R1)` for `M1` and `RoomTemp(R2)` for `M2`,
and the final network has two separate components, each with its `ACStatus`.

**The code.** [`BuilderStructureImpl.buildStructure`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderStructureImpl.java) (excerpt):

```java
for(SimpleSSBNNode node: ssbn.getSimpleSsbnNodeList()){
    notFinishedNodeList.add(node);
    numNodesCreatedInLastBuild++; 
}
// …
while(!notFinishedNodeList.isEmpty()){
    // …
    for(SimpleSSBNNode node: notFinishedNodeList){
        // …
        evaluateUnfinishedRV(node);
        // …
    }
    //Update list of not finished nodes 
    notFinishedNodeList.clear();
    // …
    for(SimpleSSBNNode node: ssbn.getSimpleSsbnNodeList()){
        if(!node.isFinished()){
            // …
            notFinishedNodeList.add(node); 
        }
    }
    // …
    iteration++; 
}
```

and `evaluateUnfinishedRV`, which does the work for one node:

```java
MFragInstance mFragInstance = newMFragInstance(node);
node.setMFragInstance(mFragInstance); 
evaluateMFragInstance(mFragInstance, node);   // context nodes
// …
evaluateNodeInMFragInstance(mFragInstance, node);	// will create parents
node.setFinished(true);
```

`evaluateNodeInMFragInstance` looks for a finding in the knowledge base, stops if the MFrag instance
uses the default distribution, then creates the parents:

```java
StateLink exactValue = kb.searchFinding(
        node.getResidentNode(), argumentList);
if(exactValue!= null){
    node.setState(exactValue.getState());
    ssbn.addFindingToFindingList(node); 
    // …
}
if(mFragInstance.isUsingDefaultDistribution()){
    // …
    return; 
}
// …
for(ResidentNode residentNodeParent: node.getResidentNode().getResidentNodeFatherList()){
    List<SimpleSSBNNode> createdNodesList = createParents(node, 
            node.getOvArray(), node.getEntityArray(), residentNodeParent);
    // …
    for(SimpleSSBNNode newNode: createdNodesList){
        // …
        evaluateNodeInMFragInstance(mFragInstance, newNode); 
    }
}
// …
for(InputNode inputNodeParent: node.getResidentNode().getParentInputNodesList()){
    evaluateInputNodeParent(node, inputNodeParent);
} // End If InputNode List 
```

*Departs:* the pseudocode's "depth first" for resident parents and "later pass" for input parents
is how the code is organised: resident parents are expanded inside the same MFrag instance; input
parents become new unfinished nodes and are expanded by the `while` loop in a new MFrag instance
(the code comment says input parents "will be evaluated only in other MFrag"). The code evaluates the
context nodes once per MFrag instance, in an order it computes: it picks the next context node that
leaves the fewest ordinary variables unbound, and treats `NOT` as the most expensive
(`MFragContextNodeAvaliator2`, reading).

**Context nodes and reference uncertainty.** A context node of the form `OV(x) = y` whose value the
knowledge base cannot decide is *reference uncertainty*: the parent entity is itself uncertain. The
code keeps such nodes aside (`possibleReferenceUncertainNodes`), tries to resolve them by simple
evaluation and then by search, and otherwise creates a *context father* node
(`SimpleContextNodeFatherSSBNNode`); the CPT of the child is then generated by a "XOR strategy",
one table per possible state of the context father
([`CPTForSSBNNodeGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/cptgeneration/CPTForSSBNNodeGenerator.java)).
The paper's appendix text I read does not discuss this case; MEBN's reference uncertainty is part of
the language (Laskey, 2008). An optional parameter,
`ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY` (off by default), also turns a context node that evaluates to
*unknown* into a parent of the node.

### 3. Prune

Remove nodes that cannot affect the query.

**The math.** A node is **barren** if it is neither a target, nor a finding, nor an ancestor of
one (it has no descendant among them). A node is **d-separated** from the targets by the findings
if every undirected path to a target is blocked given the findings (Pearl, 1988; Shachter, 1998).
Removing either kind leaves $P(Q \mid E = e)$ unchanged. Laskey's step 4 also removes *nuisance*
nodes (computationally relevant, but on no evidential trail between evidence and target), whose
marginal can be cached.

**Pseudocode.**

```text
prune(SSBN):
    keep ← findings with a parent or a child
    keep ← keep ∪ ancestors(keep) ∪ targets ∪ ancestors(targets)
    remove every node not in keep                      // barren nodes
    remove every node d-separated from the targets given the findings
```

**The code.** [`PruneStructureImpl.newInstance`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/PruneStructureImpl.java)
registers two pruners, and `pruneStructure` calls them in order:

```java
List<IPruner> pruners = new ArrayList<IPruner>(2);
pruners.add(BarrenNodePruner.newInstance());
pruners.add(DSeparationPruner.newInstance());
instance.setListOfPruners(pruners);
```

[`BarrenNodePruner.prune`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/BarrenNodePruner.java)
keeps findings that are not isolated, the targets, and the ancestors of both:

```java
for (INode finding : ssbn.getFindingList()) {
    if (finding.getParentNodes().size() > 0
            || finding.getChildNodes().size() > 0) {
        ancestors.add(finding);
    }
}
// add all ancestors of the findings
ancestors.addAll(utility.getAllAncestors(ancestors));
// …
ancestors.addAll(queries);
ancestors.addAll(utility.getAllAncestors(queries));
```

[`DSeparationPruner`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/pruner/impl/DSeparationPruner.java)
asks `MSeparationUtilityIncludingSeparators`
([core](https://github.com/UnBBayes/unbbayes/blob/main/src/main/java/unbbayes/util/dseparation/impl/MSeparationUtilityIncludingSeparators.java))
for all nodes d-separated from the queries given the findings, and removes them.

*Departs:* run once, after the build, not inside a loop; no nuisance-node step. The Javadoc of
`BarrenNodePruner` defines a barren node as one with no *query or finding* descendant, while the
code keeps the ancestors of findings and queries: the same set. `buildStructure` also starts by
removing isolated findings (`filterIsolatedFindings`).

**The picture.** Case B: `EngineStatus(M2)` is a finding in a separate component from the query,
with no path to `EngineStatus(M1)`, so it is d-separated from the target and the pruner removes
its component. In case A the finding is a child of the shared `RoomTemp(R1)`, the path
`EngineStatus(M1) ← RoomTemp(R1) → EngineStatus(M2)` is open, and nothing is removed. The finding
therefore changes the answer in case A and not in case B, as in Laskey's Figure 9.

### 4. Local distributions

Give every remaining node a CPT. In MEBN, a resident node's LPD is a **script** that is
independent of the number of parents. Evaluated on the actual parents, it gives the CPT.

**The math.** For a node $X$ with parent instances $\mathrm{pa}(X) = \lbrace Y_1, \dots, Y_k \rbrace$
in the SSBN, the CPT has one row for each configuration $\mathbf y$ of the parents and is computed by
the LPD $f_X$ on the parents' states and on the count and pattern of the parent instances (for
instance a `CARDINALITY` of those that satisfy a condition):

$$
P\bigl(X = x \mid \mathrm{pa}(X) = \mathbf y\bigr) = f_X(x;\ \mathbf y)
$$

The number of cells is the product of the number of states of $X$ and of its parents, so it is
**exponential in $k$**. The LPD script language is described in
[the LPD script page](https://github.com/UnBBayes/unbbayes/blob/main/docs/wiki/unbbayes-mebn-lpd-script.md).

**Pseudocode.**

```text
generateCPTs(SSBN):
    for each node n, parents before children:
        bind the ordinary variables of n and its parents to the home MFrag's names
        if n has a context father: build one table per context state and combine (XOR strategy)
        else:                      run the LPD script of n's resident node on n's parents
        mark n's CPT as generated
```

**The code.** [`BuilderLocalDistributionImpl.buildLocalDistribution`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderLocalDistributionImpl.java)
first converts the light-weight `SimpleSSBNNode`s (no tables, built to save memory in the expansion)
into `SSBNNode`s inside a `ProbabilisticNetwork`, then generates the tables:

```java
ProbabilisticNetwork pn =  new ProbabilisticNetwork(this.resource.getString("DefaultNetworkName") + "_" + System.currentTimeMillis());
ssbn.setSsbnNodeList(SimpleSSBNNodeUtils.translateSimpleSSBNNodeListToSSBNNodeList(ssbn.getSimpleSsbnNodeList(), pn)); 
ssbn.setProbabilisticNetwork(pn); 
// …
CPTForSSBNNodeGenerator build = this.getCptForSSBNNodeGeneratorBuilder().buildCPTForSSBNNodeGenerator(logManager);
// …
build.generateCPTForAllSSBNNodes(ssbn);
```

[`CPTForSSBNNodeGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/cptgeneration/CPTForSSBNNodeGenerator.java)
generates the parents' tables before the child's, and calls `ssbnNode.getCompiler().generateLPD(ssbnNode)`
(the LPD compiler) for a node without a context father.

*Departs:* no cap on the number of values and no leak parent (Laskey's step 5). If the context nodes
of an MFrag instance failed, the node gets the MFrag's **default distribution** instead (see
[Expand](#2-expand)).

### 5. Compile and propagate

**The code.** `SSBN.compileAndInitializeSSBN()` runs `algorithm.run()`, adds the findings as
evidence, and propagates. The algorithm is a `JunctionTreeAlgorithm` unless a generator sets another
(`SSBN.getAlgorithm`). The [junction tree note](junction-tree.md) explains the algorithm. In
`LaskeySSBNGenerator` this step is controlled by `COMPILE_AND_INITIALIZE_SSBN` and the method is
`protected`, so subclasses can replace it; the Noisy-MAX and Gibbs variants do exactly that.

### Correctness and cost

Laskey's report **states** (§4.6) that the construction is "an anytime process that yields a sequence
of approximate SSBNs converging to the correct query response if one exists"; it does not prove
convergence there. Theorem 11 (Appendix A.2) proves the other half: if the theory is unsatisfiable,
construction on the findings terminates in finitely many steps with an indication that it is
inconsistent. The report does not bound the size of the network: "even when a finite-size SSBN
exists, constructing it and computing a query response is often intractable" (§4.6), which is why it
discusses pruning and hypothesis management.

For UnBBayes's single pass, the exactness argument is the ordinary one: if the loop ends, the network
contains every ancestor of the targets and findings that the context nodes allow, so inference on it
is exact for the model. It needs four conditions, each read from the code, not tested:

1. the build ends without the node-limit exception;
2. when a context fails, the default distribution is the model's own semantics in MEBN, not an
   approximation;
3. the one-context-parent restriction is met, so no part of the CPT generation is refused;
4. CPTs are generated **after** pruning, so a kept node can lose a d-separated parent. Those parents'
   tables are not requisite for P(Q | e) (Shachter, 1998, on requisite probability nodes), so the
   answer does not change.

I did not find a proof for UnBBayes's variant in the sources I read, and no test in the repository
checks the claim for random models *(unverified)*.

## A worked example

The example of [The running example](#the-running-example) was followed through every step above,
in words and pictures, by hand, from my reading of the code. No numbers are given. It is an
illustration of the structure, not a run.

What one would see in an UnBBayes run of a model of this shape: after step 1, two nodes; after
step 2 (the build), the nodes `EngineStatus(M1)`, `EngineStatus(M2)`, `RoomTemp(R1)` and
`ACStatus(R1)` in case A; after step 3, the same four nodes in case A, but only the query and its
ancestors in case B; after step 4, a CPT for each node; after step 5, the posterior of
`EngineStatus(M1)`.

**TODO (numbers):** build this model as a `.ubf` file with a PowerLoom knowledge base (two rooms,
two machines), run it through `HeadlessMebn` (or `TextModeRunner`) for cases A and B, and record
the node counts after initialisation, after the build and after the pruning (the three
`Nodes After …` lines that `LaskeySSBNGenerator` prints through `Debug.println`), and the posterior
of `EngineStatus(M1)` with and without the finding, checked against a hand calculation. Until that
run exists, this section has no numbers. A shipped model with a ready run is the StarTrek example,
whose posteriors the [golden tests](https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/mebn-golden-tests.md)
pin.

## From theory to code

```mermaid
classDiagram
    class ISSBNGenerator {
        <<interface>>
        +generateSSBN(queries, kb) SSBN
    }
    class LaskeySSBNGenerator
    class IBuilderStructure {
        <<interface>>
        +buildStructure(ssbn)
    }
    class IPruneStructure {
        <<interface>>
        +pruneStructure(ssbn)
    }
    class IBuilderLocalDistribution {
        <<interface>>
        +buildLocalDistribution(ssbn)
    }
    class BuilderStructureImpl
    class PruneStructureImpl
    class BuilderLocalDistributionImpl
    class IPruner {
        <<interface>>
    }
    class SSBN
    class SimpleSSBNNode
    class SSBNNode
    class MFragInstance
    class MFragContextNodeAvaliator2
    class CPTForSSBNNodeGenerator
    ISSBNGenerator <|.. LaskeySSBNGenerator
    LaskeySSBNGenerator --> IBuilderStructure
    LaskeySSBNGenerator --> IPruneStructure
    LaskeySSBNGenerator --> IBuilderLocalDistribution
    IBuilderStructure <|.. BuilderStructureImpl
    IPruneStructure <|.. PruneStructureImpl
    IBuilderLocalDistribution <|.. BuilderLocalDistributionImpl
    PruneStructureImpl --> IPruner
    BuilderStructureImpl --> MFragInstance
    BuilderStructureImpl --> MFragContextNodeAvaliator2
    BuilderStructureImpl --> SimpleSSBNNode
    BuilderLocalDistributionImpl --> CPTForSSBNNodeGenerator
    CPTForSSBNNodeGenerator --> SSBNNode
    SSBN o-- SimpleSSBNNode
    SSBN o-- SSBNNode
```

The generator is a **template** of four steps; each step is an interface with a default
implementation, set by `setBuilderStructure`, `setPruneStructure` and `setBuildLocalDistribution`.
The variants in the next section change one of them, or override `compileAndInitializeSSBN`.

Two kinds of node are worth knowing. A `SimpleSSBNNode` is cheap: a resident node, an array of
ordinary variables and an array of entities, with parents and children. It carries no CPT, so the
expansion step can create many. An `SSBNNode` belongs to the final `ProbabilisticNetwork` and holds
the probabilistic node and its table. `SimpleSSBNNodeUtils.translateSimpleSSBNNodeListToSSBNNodeList`
turns the first into the second, once, after pruning. Two simple nodes are equal when they have the
same resident node and the same entity for every ordinary variable (`SimpleSSBNNode.equals`), which is
how `addSSBNNodeIfItDontAdded` finds an existing node.

What the blocks above did not cover:

- **The chain strategy** in `createParents` / `createNodeInAChain`: with
  `isToLimitQuantityOfParentsInstances()` set on a resident node, parents are added in a chain so that no
  node has more than `MAX_NUM_PARENTS_IN_CHAIN` (2) parents. It assumes the LPD can be decomposed in a
  chain (the Javadoc's example is a Boolean OR).
- **The limit on nodes** (`maxNumberNodes`, from `NUMBER_NODES_LIMIT`), checked before each parent is
  created and in `createNodeInAChain`.
- **Logging:** each step prints a structured log if a log manager is set; this is most of the length
  of the generator classes.
- **Sanity checks:** `LaskeySSBNGenerator.sanityCheck` rejects a model with a resident node that has
  no states or no arguments. `generateSSBN` throws if the initialisation step is switched off (#341),
  because the later steps need the SSBN it creates.

## Complexity and limits in practice

All statements here are from reading the code; none is measured.

- **Network size.** The expansion creates one node for every parent instance that the context nodes
  allow. A node with an ordinary variable that is in a parent but not in the child (an "any of N
  suspects" pattern) gets as many parents as there are entities that satisfy the context. The size of
  the SSBN therefore grows with the number of entities, not with the number of MFrags.
- **CPT size.** The CPT of a node is exponential in its number of parents (step 4). The chain
  option and the [noisy-MAX plug-in](#variants-in-unbbayes) are the two ways UnBBayes has to avoid
  this.
- **Clique size.** The junction tree must hold the largest clique of the SSBN in one table; the
  [junction tree note](junction-tree.md) gives the cost. The SSBN's size and the size of its largest
  clique for an example model are in the [library guide](https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/library.md),
  which shows the fields of `HeadlessMebn`'s output.
- **Time in the build.** Node lookup is a linear scan (`addSSBNNodeIfItDontAdded`), so building *n*
  nodes costs time quadratic in *n* in the worst case (inferred from the code); the MFrag instance is
  rebuilt and its context nodes evaluated again for every node; each context evaluation is a call into
  the knowledge base (PowerLoom by default).
- **The limit.** Past `NUMBER_NODES_LIMIT` the build throws; there is no partial result.

## Variants in UnBBayes

All of these extend `LaskeySSBNGenerator` or replace it, and all but the last reuse its first
three steps.

| Variant | Where | What it changes |
|---|---|---|
| **Noisy-MAX** | [`NoisyMaxSSBNAlgorithm`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn.ssbn.noisymax/src/main/java/unbbayes/prs/mebn/ssbn/extension/noisyMax/NoisyMaxSSBNAlgorithm.java) | overrides `compileAndInitializeSSBN` to use `ICIFactorizationJunctionTreeAlgorithm`, which factorises noisy-MAX/OR tables, instead of the plain junction tree |
| **Gibbs sampling** | [`GibbsSamplingSSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn.simulation.sampling.GibbsSampling/src/main/java/unbbayes/prs/mebn/simulation/sampling/GibbsSamplingSSBNGenerator.java) | builds the SSBN the same way, then estimates the posteriors by block-Gibbs sampling with several chains, and adds a warning to the SSBN if the chains have not converged. It is the one place where the output is approximate |
| **SSMSBN** | [`LaskeySSMSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn.ssbn.ssmsbn/src/main/java/unbbayes/prs/mebn/ssbn/extension/ssmsbn/laskeyalgorithm/LaskeySSMSBNGenerator.java) | splits the SSBN into a multiply sectioned Bayesian network, one section per MFrag. It re-declares the generator's fields and re-implements `generateSSBN` and `initialization` (reading); the source has FIXMEs that the section key is the MFrag's name, not the MFrag instance |
| **Bayes-Ball** | [`BayesBallSSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/bayesballalgorithm/BayesBallSSBNGenerator.java) | builds the network with an adaptation of Shachter's (1998) Bayes-Ball, so as to visit only d-connected nodes while expanding, instead of expanding all and pruning. Registered in `plugin.xml` as "Bayes-Ball". I did not read it in depth |
| **Explosive** | [`ExplosiveSSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/giaalgorithm/ExplosiveSSBNGenerator.java) | an older generator (`AbstractSSBNGenerator`) with a `recursiveCallLimit`; I did not find it registered in `plugin.xml` |

The structure builder can also be swapped: with polymorphism the controller can use
`AliasNodeBuilderStructure` (`ssbn/polymorphism`), which I did not read.

## Exercises

1. **Read.** In `BuilderStructureImpl.evaluateNodeInMFragInstance`, find where a *resident* parent
   and an *input* parent are handled differently. Which of them is expanded in the same MFrag instance?
   Draw the result for the example, then check it against the log that the SSBN produces when the log
   manager is on.
2. **Read.** Make a model in which one machine's `EngineStatus` has an input parent
   `Reading(s)` for every sensor `s` of the machine (an ordinary variable in the parent and not in the
   child). How many parents does the node get, and which method creates them? *Hint:*
   `createParents` and `recoverCombinationsEntitiesPossibles`.
3. **Change.** Add a unit test that builds an SSBN with `DO_PRUNE` off and then calls
   `PruneStructureImpl.newInstance().pruneStructure(ssbn)` by hand. Compare the node lists. *Hint:*
   `LaskeySSBNGeneratorNoInitializationTest` shows how to run steps separately.
4. **Change.** Write an `IPruner` that removes *nuisance* nodes in the sense of Laskey's step 4 for
   the case of a node with no parents and a cached marginal equal to its prior. What does it need
   from `SSBN` that is not there? *Hint:* the report requires a cached marginal for each node.
5. **Measure.** Add a counter of calls to the knowledge base's `evaluateContextNodeFormula` and
   report the count per query for the shipped examples. Then cache the result by (MFrag, bindings).
   *Hint:* the `IMFragContextNodeEvaluationFactory` interface lets you plug in your own evaluator.

## Further reading

- Laskey's SSBN construction in the report, §4.6 and Appendix A.2; the journal article is the
  reference to cite.
- Mahoney and Laskey (1998) for what makes a situation-specific network *minimal* and *complete*.
- In this site: the [junction tree note](junction-tree.md) for the inference step, the
  [LPD script page](https://github.com/UnBBayes/unbbayes/blob/main/docs/wiki/unbbayes-mebn-lpd-script.md) for step 4, and the
  [MEBN golden tests](https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/mebn-golden-tests.md) for what pins the SSBN's behaviour.
- De Raedt et al. (2016) and Van den Broeck et al. (2021) for the lifted and relational view.

## References

Each entry says how it was checked on 2026-12-22. "Crossref" means that the DOI's record in the
Crossref registry (api.crossref.org) was compared with the details given here; the publisher's own
page redirected or was not readable.

- Bingham, E., Chen, J. P., Jankowiak, M., Obermeyer, F., Pradhan, N., Karaletsos, T., Singh, R.,
  Szerlip, P., Horsfall, P. and Goodman, N. D. (2019). Pyro: Deep universal probabilistic
  programming. *Journal of Machine Learning Research*, 20(28), 1–6.
  <https://jmlr.org/papers/v20/18-403.html> (checked 2026-12-22: journal page read).
- Braun, T. and Möller, R. (2016). Lifted junction tree algorithm. In *KI 2016: Advances in
  Artificial Intelligence*, LNCS, 30–42. doi:10.1007/978-3-319-46073-4_3 (checked 2026-12-22,
  Crossref; I read no abstract, so I use it only for its title).
- Braun, T. and Möller, R. (2018). Parameterised queries and lifted query answering. In *Proceedings
  of the Twenty-Seventh International Joint Conference on Artificial Intelligence (IJCAI)*,
  4980–4986. doi:10.24963/ijcai.2018/691 (checked 2026-12-22, Crossref, including the abstract).
- Carvalho, R. N., Ladeira, M., Santos, L. L., Matsumoto, S. and Costa, P. C. G. (2009). A GUI tool
  for plausible reasoning in the Semantic Web using MEBN. In *Innovative Applications in Data Mining*,
  Studies in Computational Intelligence, 17–45. doi:10.1007/978-3-540-88045-5_2 (checked 2026-12-22,
  Crossref; unverified: I did not read the chapter, so I make no claim about its content).
- Carvalho, R. N., Laskey, K. B. and Costa, P. C. G. (2013). PR-OWL 2.0 – bridging the gap to OWL
  semantics. In *Uncertainty Reasoning for the Semantic Web II*, LNCS, 1–18.
  doi:10.1007/978-3-642-35975-0_1 (checked 2026-12-22, Crossref; publisher page needs a login, so I
  did not read it).
- Costa, P. C. G. (2005). *Bayesian Semantics for the Semantic Web*. PhD thesis, George Mason
  University. <https://mars.gmu.edu/handle/1920/455> (unverified: the repository page returned an
  access error when I fetched it; author, title, year and institution are from a search-engine record
  of that page only; I did not read the thesis).
- Cusumano-Towner, M. F., Saad, F. A., Lew, A. K. and Mansinghka, V. K. (2019). Gen: a
  general-purpose probabilistic programming system with programmable inference. In *Proceedings of the
  40th ACM SIGPLAN Conference on Programming Language Design and Implementation (PLDI)*, 221–236.
  doi:10.1145/3314221.3314642 (checked 2026-12-22, Crossref; title only).
- De Raedt, L., Kersting, K., Natarajan, S. and Poole, D. (2016). *Statistical Relational Artificial
  Intelligence: Logic, Probability, and Computation*. Synthesis Lectures on Artificial Intelligence
  and Machine Learning, Morgan & Claypool. doi:10.1007/978-3-031-01574-8 (checked 2026-12-22,
  Crossref: authors, title series and year; the subtitle is from memory, unverified).
- Fierens, D., Van den Broeck, G., Renkens, J., Shterionov, D., Gutmann, B., Thon, I., Janssens, G.
  and De Raedt, L. (2015). Inference and learning in probabilistic logic programs using weighted
  Boolean formulas. *Theory and Practice of Logic Programming*, 15(3), 358–401.
  doi:10.1017/S1471068414000076 (checked 2026-12-22, Crossref: authors, title, journal, volume,
  issue and pages; first published online 2014. The abstract was read; the body was not).
- Kimmig, A., Mihalkova, L. and Getoor, L. (2014). Lifted graphical models: a survey. *Machine
  Learning*, 99(1), 1–45. doi:10.1007/s10994-014-5443-2 (checked 2026-12-22, Crossref: published
  online 2014-05-22; I did not read the survey).
- Koller, D. and Pfeffer, A. (1998). Probabilistic frame-based systems. In *Proceedings of the
  Fifteenth National Conference on Artificial Intelligence (AAAI-98)* (unverified: the proceedings
  page could not be fetched on 2026-12-22; cited as a classic counterpart only).
- Laskey, K. B. (2006). *MEBN: A logic for open-world probabilistic reasoning*. GMU C4I Center
  Technical Report C4I-06-01, George Mason University, dated 2/3/06.
  <https://cse.sc.edu/~mgv/csce798F06/Laskey_MEBN_Long.pdf> (checked 2026-12-22: the PDF was
  downloaded and its text read, Appendix A.2 and §4.6; the copy is hosted on a course page of
  another university, so its status as the authors' report is from its own title page).
- Laskey, K. B. (2008). MEBN: A language for first-order Bayesian knowledge bases. *Artificial
  Intelligence*, 172(2–3), 140–178. doi:10.1016/j.artint.2007.09.006 (checked 2026-12-22, Crossref:
  title, author, journal, volume, issue, pages and date agree. Unverified: I could not read the
  article, because the publisher page redirected and would not show the text. I assume, from the
  code's Javadoc and from search results that cite it, that its SSBN algorithm matches the
  report's Appendix A.2; I did not check that. A free author copy was looked for on 2026-12-22 and not
  found: her GMU pages returned 403 and 404).
- Mahoney, S. M. and Laskey, K. B. (1998). Constructing situation specific belief networks. In
  *Proceedings of the Fourteenth Conference on Uncertainty in Artificial Intelligence (UAI)*, 370–378.
  arXiv:1301.7399 (checked 2026-12-22: arXiv record read).
- Milch, B., Marthi, B., Russell, S., Sontag, D., Ong, D. L. and Kolobov, A. (2005). BLOG:
  probabilistic models with unknown objects. In *Proceedings of the Nineteenth International Joint
  Conference on Artificial Intelligence (IJCAI-05)* (unverified: the proceedings page could not be
  fetched on 2026-12-22; cited as a classic counterpart only).
- Park, C. Y. and Laskey, K. B. (2019). MEBN-RM: A mapping between Multi-Entity Bayesian Network
  and Relational Model. *Applied Sciences*, 9(9), 1743. doi:10.3390/app9091743 (checked 2026-12-22:
  publisher page read, including the abstract).
- Pearl, J. (1988). *Probabilistic Reasoning in Intelligent Systems*. Morgan Kaufmann
  (unverified: not looked up; cited for d-separation only, as the junction tree note does).
- Shachter, R. D. (1998). Bayes-Ball: The rational pastime (for determining irrelevance and
  requisite information in belief networks and influence diagrams). In *Proceedings of the Fourteenth
  Conference on Uncertainty in Artificial Intelligence (UAI)*, 480–487. arXiv:1301.7412 (checked
  2026-12-22: arXiv record read).
- Van den Broeck, G., Kersting, K., Natarajan, S. and Poole, D. (eds.) (2021). *An Introduction to
  Lifted Probabilistic Inference*. MIT Press. doi:10.7551/mitpress/10548.001.0001 (checked 2026-12-22,
  Crossref: editors, title, date and the abstract quoted above).
- Wellman, M. P., Breese, J. S. and Goldman, R. P. (1992). From knowledge bases to decision models.
  *The Knowledge Engineering Review*, 7(1), 35–53. doi:10.1017/S0269888900006147 (checked 2026-12-22,
  Crossref; I did not read the paper, and describe its idea from the technical report's account of
  KBMC, §4.7, and the Mahoney and Laskey abstract).

## Change log

- 2026-12-22 ([#2558](https://github.com/UnBBayes/unbbayes/issues/2558)): first draft. Sources
  checked that day as listed in [References](#references). No code was run for this note.
- 2026-12-23 ([#2558](https://github.com/UnBBayes/unbbayes/issues/2558), Plug-ins reviewer's findings
  on PR #2571): the convergence claim is attributed to §4.6 (stated), with Theorem 11 for
  inconsistency only; "Laskey's algorithm" is the 2006 report's throughout, and no free copy of the
  2008 article was found; the UNKNOWN-context row (#2536) and an open question on #2549; query-driven
  grounding (ProbLog, BLOG, PRM KBMC) in State of the art; the four conditions of the exactness
  argument, with Shachter (1998) for pruning before CPTs; the early-pruning question now compares the
  existing Bayes-Ball generator; an unverified clause dropped.
