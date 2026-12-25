# The junction tree, from theory to code

**Status:** Draft — **Issue:** [#805](https://github.com/UnBBayes/unbbayes/issues/805) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-22 —
**Code:** [`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java),
[`JunctionTree`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java),
[`Clique`](../../../src/main/java/unbbayes/prs/bn/Clique.java),
[`Separator`](../../../src/main/java/unbbayes/prs/bn/Separator.java),
[`PotentialTable`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java),
[`ProbabilisticTable`](../../../src/main/java/unbbayes/prs/bn/ProbabilisticTable.java)

## Summary

The junction tree algorithm computes exact posterior marginals, P(X | e), for every variable X of a
Bayesian network at once. **Compilation** turns the network into a tree of *cliques* (groups of
variables), once per network. **Propagation** passes messages along the tree, once per set of evidence:
two passes, *collect* and *distribute*, make every clique table agree with the evidence.

The cost is exponential in the size of the largest clique and linear in everything else. When cliques
stay small, as in most hand-built networks, it is exact and fast. When they grow, it runs out of memory
and approximate methods take over.

In UnBBayes it is the default algorithm: **Compile** and **Propagate** in the editor, and text mode
without `-a`, run
[`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java). It uses
the **Hugin** architecture: separators store tables, and messages divide by the old separator table.

How to read this note: [The theory](#the-theory) walks through the algorithm on the Asia network, one
step at a time, each with a picture of the structure before and after, then the math, the pseudocode
and the UnBBayes code that does it. [A worked example](#a-worked-example) runs the numbers for one
query. [From theory to code](#from-theory-to-code) is the map of the classes, and
[Known issues](#known-issues-in-the-code) lists what we found on the way.

!!! info "Where the numbers come from"
    Every number below comes from a run on UnBBayes 4.38.64-SNAPSHOT (Temurin 21): **text mode**;
    **[`JunctionTreeProbe.java`](junction-tree/JunctionTreeProbe.java)**, a small program written for
    this note that prints what compilation built (elimination order, fill-ins, cliques, tables) without
    changing the algorithm; and **[`asia_enumeration.py`](junction-tree/asia_enumeration.py)**, which sums
    the full joint of Asia in Python as an independent check. Hand calculations agree with the runs to 6
    or 7 digits. The commands are in [Appendix A](#a-run-it-yourself). Code excerpts are copied from the
    source; `// …` marks lines left out.

## Origin

**Lauritzen and Spiegelhalter (1988)** showed how to compute exact marginals in a Bayesian network by
*local computation*. The network is turned into a tree of cliques of its triangulated moral graph, and
tables are combined only within a clique and along the tree's edges. Pearl's message passing (1988) was
exact only on polytrees; this method made exact inference practical on any network whose cliques stay
small. The variant that UnBBayes follows came two years later. **Jensen, Lauritzen and Olesen (1990)**
and **Jensen, Olesen and Andersen (1990)** gave each separator a table of its own and divided each
message by the old separator table. That variant became the *Hugin architecture*, after the Hugin
shell built on it. **Shafer and Shenoy (1990)** gave the other main variant, which divides nothing
and keeps two messages per edge. Lepar and Shenoy (1998) compare the three.

## What UnBBayes implements

The Hugin architecture, in the core library:
- **Compilation:**
  - [`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java) moralises and triangulates with a minimum-weight elimination heuristic, then builds the tree along the elimination order (`strongTreeMethod`);
  - [`JunctionTree`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java) holds the cliques, the separators and the propagation.
- **Propagation:** collect and distribute, with normalisation during collect, so that P(e) is the product of the constants.
- **Likelihood evidence:** virtual nodes (Pearl, 1988), and Jeffrey's rule for soft evidence (Chan and Darwiche, 2005).
- **Influence diagrams:** strong junction trees, through [`JunctionTreeID`](../../../src/main/java/unbbayes/prs/id/JunctionTreeID.java) (Jensen, Jensen and Dittmer, 1994).

It is the default algorithm everywhere: the editor's **Compile** and **Propagate**, text mode, the
action layer, and the MCP server's `compile` and `query` tools.

## How it differs from the paper

| Step | Jensen, Lauritzen and Olesen (1990), and the textbooks | UnBBayes | Found by |
|---|---|---|---|
| Triangulation | any good elimination order; the papers leave the heuristic open | simplicial nodes first, then minimum weight, with ties broken from the end of the node list (step 2 of [The theory](#the-theory)) | reading and run |
| Division by zero | $0/0 = 0$ | $x/0 = 0$ for any $x$, which is broader (step 7) | reading and run |
| Numbers | real arithmetic | single-precision `float` tables, with a same-size backup per table ([Appendix E](#e-memory-per-cell)) | reading |
| Retracting evidence | fast retraction updates the tree without starting again from the prior (Cowell and Dawid, 1992; covered in Jensen and Nielsen, 2007) | every propagation starts again from the calibrated prior and enters all findings ([below](#every-propagation-starts-from-the-prior)) | reading |
| Utility tables | none in a Bayesian network | each clique and separator also allocates a utility table ([Known issues](#known-issues-in-the-code)) | run |
| Likelihood evidence | multiply λ into a clique | a virtual node hung below the smallest clique that holds the parents, with no recompilation; a fallback path that multiplies into a separator is wrong ([#814](https://github.com/UnBBayes/unbbayes/issues/814)) | run |

## State of the art

The junction tree is still the standard exact method in the textbooks (Jensen and Nielsen, 2007;
Koller and Friedman, 2009) and in many tools *(unverified for any specific product)*. Since 1990 the field has moved in four directions. Each source below is listed in
[References](#references) with the date it was checked.

- **Lazy propagation** keeps each clique's potentials as a factorised list and combines them only when a
  message needs them. It saves space and time on large networks (Madsen and Jensen, 1999).
- **Compiling to arithmetic circuits** (Darwiche, 2003) and **weighted model counting** (Chavira and
  Darwiche, 2008) exploit local structure: determinism, and context-specific independence. Their cost
  can be far below the treewidth bound when tables have many zeros or repeated values.
- **Better triangulations.** Exact treewidth solvers improved a lot through the PACE challenges
  (Dell et al., 2017; Dell et al., 2018). A network's best clique size can now often be computed rather
  than guessed.
- **Parallel hardware.** Message passing within a junction tree has been run on GPUs (Zheng, Mengshoel
  and Chong, 2011). The performance study [#807](https://github.com/UnBBayes/unbbayes/issues/807)
  measured where UnBBayes spends its time, and what a GPU would buy.

**Where UnBBayes stands:** level with the 1990 method, which is still the reference for exact
inference. It is behind on local structure (no lazy propagation and no circuit compilation) and on
numerics (single precision). Our evidence is this note's runs and #807. We haven't measured
UnBBayes against other tools in this note.

## Open questions

- **Does single precision cost accuracy that users would see?** Compare `float` posteriors with an
  exact or double-precision run on networks of growing size. H9's confirmatory run compared
  them on large situation-specific networks ([#2457](https://github.com/UnBBayes/unbbayes/pull/2457)).
  A test across the standard repository networks would settle it for ordinary use.
- **Would lazy propagation or a better triangulation pay off on the networks users load?** Measure
  the largest clique under the current heuristic against an exact treewidth solver on the
  repository's networks. If the gap is small, the heuristic is good enough.
- **Shafer–Shenoy as an option.** It avoids division, and the [`absorb`](#from-theory-to-code) issues
  of #814 and #815 with it. Exercise 5 sketches it. Is it slower in practice here?
- **Incremental retraction.** Starting from the prior on every propagation is simple. How much time
  does it cost in interactive use, measured on the networks in the gallery?

## The problem

A Bayesian network over variables $X_1, \dots, X_n$ is a directed acyclic graph with one conditional
probability table (CPT) per node, $P(X_i \mid \mathrm{pa}(X_i))$, where $\mathrm{pa}(X_i)$ are the
parents of $X_i$. The joint distribution is the product of the CPTs:

$$
P(X_1, \dots, X_n) = \prod_{i=1}^{n} P(X_i \mid \mathrm{pa}(X_i))
$$

**Evidence** $e$ is what we observe. A *hard finding* fixes a variable to one state ("the X-ray is
positive"). A *likelihood finding* gives a weight $\lambda(x)$ to each state $x$, as when a test is
uncertain. We want, for every variable $X$:

$$
P(X \mid e) = \frac{P(X, e)}{P(e)}
$$

Summing the joint is easy to write and hopeless to run: $n$ binary variables give $2^n$ cells. The
junction tree never builds the joint. It splits the product of CPTs into small overlapping pieces, the
cliques, and gets every marginal by local sums and products. Exact inference is NP-hard in general
(Cooper, 1990), so no method is fast on every network; the junction tree makes the cost depend on one
structural number, the size of the largest clique.

Notation: a *potential* $\phi(V)$ is a table with one non-negative number per configuration of the
variables $V$ (a CPT is one). Multiplying potentials multiplies matching cells; *marginalising*
$\phi(V)$ onto $W \subset V$ sums out $V \setminus W$. $\phi_C$ is the table of clique $C$ and
$\phi_S$ the table of separator $S$.

## The theory

The method is due to Lauritzen and Spiegelhalter (1988). The variant with separator tables and
division, used by Hugin and by UnBBayes, is due to Jensen, Lauritzen and Olesen (1990) and Jensen,
Olesen and Andersen (1990). Jensen and Nielsen (2007, ch. 4) and Koller and Friedman (2009, ch. 9–10)
give the proofs; this section gives the ideas, the pictures and the code.

```mermaid
graph LR
    subgraph comp ["Compilation: once per network"]
        M[1. moralise] --> T[2. triangulate] --> K[3. cliques] --> J[4. junction tree] --> I[5. initialise]
    end
    subgraph prop ["Propagation: once per set of evidence"]
        V[6. enter evidence] --> A[7. collect and distribute] --> R[8. read marginals]
    end
    I --> V
```

### The running example: Asia

The Asia network ("chest clinic") was introduced by Lauritzen and Spiegelhalter (1988); the UnBBayes copy
is [`examples/bn/net/asia.net`](../../../examples/bn/net/asia.net). Eight binary variables: A (visit to
Asia), S (smoker), T (tuberculosis), L (lung cancer), B (bronchitis), E (T or L), X (positive X-ray),
D (dyspnoea). Its CPTs are in [the worked example](#a-worked-example).

```mermaid
graph TD
    A --> T
    S --> L
    S --> B
    T --> E
    L --> E
    E --> X
    E --> D
    B --> D
```

### 1. Moralise

Each CPT involves a node and its parents, so they must end up together in some clique. The **moral
graph** makes that a graph property: connect ("marry") every pair of parents of a common child, then
drop the arrow directions. In Asia, E has parents T and L, and D has parents B and E, so moralisation
adds **T–L** and **B–E** (thick edges; the married parents are highlighted):

```mermaid
graph LR
    A --- T
    T --- E
    L --- E
    S --- L
    S --- B
    E --- X
    E --- D
    B --- D
    T === L
    B === E
    classDef married fill:#ffe0a3,stroke:#c77700,color:#000000
    class T,L,B,E married
```

**Math.** For a DAG $G = (V, A)$, the moral graph $G^m = (V, E^m)$ has the edges

$$
E^m = \bigl\lbrace \lbrace u, v\rbrace : u \to v \in A\bigr\rbrace \ \cup\  \bigl\lbrace \lbrace u, w\rbrace : u, w \in \mathrm{pa}(v),\ u \neq w,\ v \in V\bigr\rbrace
$$

**Pseudocode.**

```text
moralise(G):
    E_m ← undirected copy of the arcs of G
    for each node v:
        for each pair u, w of distinct parents of v:
            if {u, w} not in E_m: add {u, w} to E_m
    return E_m
```

**UnBBayes.** [`JunctionTreeAlgorithm.moralize`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java):

```java
for (int n = 0; n < sizeNos; n++) {
    Node currentNode = net.getNodes().get(n);
    if (!(currentNode.getType() == Node.DECISION_NODE_TYPE)
            && currentNode.getParents().size() > 1) {
        int sizePais = currentNode.getParents().size();
        for (int j = 0; j < sizePais - 1; j++) {
            Node parent1 = currentNode.getParents().get(j);
            for (int k = j + 1; k < sizePais; k++) {
                Node parent2 = currentNode.getParents().get(k);
                if ((net.hasEdge(parent1, parent2,
                        net.getEdgesCopy()) < 0)
                        && (net.hasEdge(parent1, parent2,
                                net.getMarkovArcs()) < 0)) {
                    Edge moralizationEdge = new Edge(parent1, parent2);
                    // …
                    net.getMarkovArcs().add(moralizationEdge);
```

*Departs:* the network's arcs are left alone; the new edges go to a separate list, `getMarkovArcs()`,
and `makeAdjacents` builds the undirected working graph from both. Parents of a decision node are not
married, as influence diagrams require (Jensen, Jensen and Dittmer, 1994).

### 2. Triangulate

A graph is **triangulated** (**chordal**) if every cycle of four or more nodes has a *chord*. Exactly the
chordal graphs have a junction tree of their cliques (step 4): a chordless cycle lets information travel
round a loop that a tree cannot represent. The Asia moral graph has one chordless cycle, **S–L–E–B–S**.

The standard way to triangulate is **node elimination**: pick a node, connect its remaining neighbours
pairwise (the *fill-ins*), remove it, repeat. The graph plus the fill-ins is chordal for any order, and a
graph is chordal exactly when some order needs no fill-in at all, a *perfect elimination order*
(Fulkerson and Gross, 1965; Rose, 1970; algorithms in Rose, Tarjan and Lueker, 1976). Each step also
yields a candidate clique: the node and its neighbours when it is removed. A node is **simplicial** if
its neighbours are already pairwise connected, so removing it adds nothing. Finding the order with the
fewest fill-ins is NP-complete (Yannakakis, 1981), and so is deciding whether the treewidth is at most
$k$ (Arnborg, Corneil and Proskurowski, 1987), so implementations are greedy. UnBBayes removes simplicial
nodes first, then the node of **minimum weight** (Kjærulff, 1990, studies heuristics of this kind).

**Picture, Asia.** First the four simplicial nodes A, D, X and T go (highlighted), each leaving a clique
and no fill-in:

```mermaid
graph LR
    A --- T
    T --- E
    L --- E
    S --- L
    S --- B
    E --- X
    E --- D
    B --- D
    T --- L
    B --- E
    classDef gone fill:#eeeeee,stroke:#999999,stroke-dasharray: 4 3,color:#999999
    class A,D,X,T gone
```

What is left is the 4-cycle S–L–E–B. No node is simplicial, and all four have weight $2 \cdot 2 \cdot 2 =
8$. The tie goes to E; eliminating it adds the **fill-in L–B** (dashed) and creates the clique {B, E, L}:

```mermaid
graph LR
    S --- L
    L --- E
    E --- B
    B --- S
    L -.- B
    classDef chosen fill:#ffd0d0,stroke:#c00000,color:#000000
    class E chosen
```

Then L, S and B are simplicial and go in turn. The triangulated graph is the moral graph plus L–B. The
full order, with every candidate clique, is the table in the [worked example](#step-2-triangulation).

**Math.** With $\mathrm{nb}(v)$ the neighbours of $v$ in the current graph and $|\Omega_v|$ its number
of states, eliminating $v$ adds the fill-ins $F(v)$ and creates a table of size $w(v)$:

$$
F(v) = \bigl\lbrace \lbrace u, u'\rbrace : u, u' \in \mathrm{nb}(v),\ \lbrace u, u'\rbrace \notin E\bigr\rbrace,
\qquad
w(v) = |\Omega_v| \prod_{u \in \mathrm{nb}(v)} |\Omega_u|
$$

Simplicial nodes have $F(v) = \emptyset$. Otherwise the next node is $v^\ast = \arg\min_v w(v)$; the code
compares $\log w(v) = \log|\Omega_v| + \sum_{u \in \mathrm{nb}(v)} \log|\Omega_u|$.

**Pseudocode.**

```text
triangulate(G):
    order ← []
    while G has nodes:
        if some v has F(v) = ∅:  v ← that node        # simplicial first
        else:                    v ← argmin_v w(v)     # minimum weight
        add F(v) to G;  append v to order;  remove v from G
    return order
```

**UnBBayes.** [`JunctionTreeAlgorithm.getMinWeightNode`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java)
computes $\log w(v)$; `addChordAndEliminateNode` adds $F(v)$:

```java
for (int i = nodes.size() - 1; i >= 0; i--) {
    auxNode = nodes.get(i);
    p = Math.log(auxNode.getStatesSize());

    for (int j = auxNode.getAdjacents().size() - 1; j >= 0; j--) {
        v = auxNode.getAdjacents().get(j);
        p += Math.log(v.getStatesSize());
    }
    if (p < pmin) {
        pmin = p;
        noMin = auxNode;
    }
}
```

```java
for (int i = node.getAdjacents().size() - 1; i > 0; i--) {
    Node auxNode1 = node.getAdjacents().get(i);

    for (int j = i - 1; j >= 0; j--) {
        Node auxNode2 = node.getAdjacents().get(j);
        if (!auxNode2.getAdjacents().contains(auxNode1)) {
            Edge auxArco = new Edge(auxNode1, auxNode2);
            // …
            net.getMarkovArcs().add(auxArco);
            auxNode1.getAdjacents().add(auxNode2);
            auxNode2.getAdjacents().add(auxNode1);
```

*Departs:* the scan runs from the end of the node list with a strict `<`, so ties go to the node that
comes **last in the file** (E in `asia.net`); a different file order could give the fill-in S–E instead,
with different cliques and the same probabilities. Because weights are sums of logarithms, equal products
can compare unequal by rounding: in Java, `Math.log(2) + Math.log(9)` and `Math.log(3) + Math.log(6)`
(both log 18) differ by one ulp. `minimumWeightElimination` removes simplicial nodes in
repeated scans before each minimum-weight choice, and `triangulate` eliminates decision nodes and their
parents last.

### 3. Find the cliques

A **clique** is a maximal set of pairwise connected nodes of the triangulated graph. Each candidate from
elimination is a maximal clique or a subset of one. In Asia the candidates {B, S} and {B} lie inside
{B, L, S}, so six cliques remain, 40 cells in all against 256 for the joint:

```mermaid
graph LR
    C0["C0: B L S"]
    C1["C1: B E L"]
    C2["C2: E L T"]
    C3["C3: E X"]
    C4["C4: B D E"]
    C5["C5: A T"]
    X1["B S, dropped"]
    X2["B, dropped"]
    X1 -.->|inside| C0
    X2 -.->|inside| C0
    classDef dropped fill:#eeeeee,stroke:#999999,color:#999999
    class X1,X2 dropped
```

**Math.** With $\sigma(v)$ the position of $v$ in the elimination order and $\mathrm{nb}^+$ the
neighbours in the triangulated graph,

$$
K(v) = \lbrace v\rbrace \cup \lbrace u \in \mathrm{nb}^+(v) : \sigma(u) > \sigma(v)\rbrace,
\qquad
\mathcal{C} = \lbrace K(v) : \text{no } K(u) \supsetneq K(v)\rbrace
$$

**Pseudocode.**

```text
cliques(G+, order):
    candidates ← [ {v} ∪ {u ∈ nb(v) : σ(u) > σ(v)}  for v in nodes ]
    sort candidates by size
    return [ K in candidates : no later candidate contains K ]
```

**UnBBayes.** [`JunctionTreeAlgorithm.cliques`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java):

```java
for (Node node : net.getNodesCopy()) {
    int eliminationOrderIndex = nodeEliminationOrder.indexOf(node);
    Clique newClique = new Clique();
    newClique.getNodesList().add(node);

    for (Node adjacentNode : node.getAdjacents()) {
        if (nodeEliminationOrder
                .indexOf(adjacentNode) > eliminationOrderIndex) {
            newClique.getNodesList().add(adjacentNode);
        }
    }
    generatedCliques.add(newClique);
}
// … sort by size, then:
for1: for (int i = 0; i < numCliques; i++) {
    Clique clique1 = generatedCliques.get(i);
    for (int j = i + 1; j < numCliques; j++) {
        Clique clique2 = generatedCliques.get(j);

        if (clique2.getNodesList()
                .containsAll(clique1.getNodesList())) {
            continue for1;
        }
    }
    junctionTree.getCliques().add(clique1);
}
```

*Departs:* nothing; this is the textbook step.

### 4. Build the junction tree

Connect the cliques into a tree with the **running intersection property** (RIP): for every variable, the
cliques that contain it form a connected subtree. On each edge sits a **separator**, $S = C_i \cap C_j$.
RIP is what makes local messages enough: whatever one clique learns about a variable reaches every other
clique that holds it. Two classic constructions: a **maximum-weight spanning tree** of the clique graph,
with $|C_i \cap C_j|$ as weights, has RIP for chordal graphs (Jensen and Jensen, 1994); or, as UnBBayes
does, connect cliques **along the elimination order** (Lauritzen and Spiegelhalter, 1988; Tarjan and
Yannakakis, 1984).

**Picture, Asia.** The tree UnBBayes builds, with the separators on the edges. The cliques that contain E
are highlighted: they are connected, through C1, as RIP requires.

```mermaid
graph TD
    C0["C0: B L S"]
    C1["C1: B E L"]
    C2["C2: E L T"]
    C3["C3: E X"]
    C4["C4: B D E"]
    C5["C5: A T"]
    C0 ---|"B L"| C1
    C1 ---|"E L"| C2
    C1 ---|"E"| C3
    C1 ---|"B E"| C4
    C2 ---|"T"| C5
    classDef hasE fill:#d6ecff,stroke:#1f6fb2,color:#000000
    class C1,C2,C3,C4 hasE
```

**Math.** Order the cliques $C_1, \dots, C_m$ backwards along the elimination order. The order has the
running intersection property if, for every $k \ge 2$,

$$
S_k = C_k \cap \bigl(C_1 \cup \dots \cup C_{k-1}\bigr) \subseteq C_{j(k)} \quad \text{for some } j(k) < k,
$$

and the tree joins $C_k$ to $C_{j(k)}$ with separator $S_k$.

**Pseudocode.**

```text
tree(C_1 … C_m):
    U ← C_1                                  # C_1 is the root
    for k = 2 … m:
        S ← C_k ∩ U
        j ← first index < k with S ⊆ C_j
        add separator S between parent C_j and child C_k
        U ← U ∪ C_k
```

**UnBBayes.** [`JunctionTreeAlgorithm.strongTreeMethod`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java),
after sorting the cliques with `getCliqueIndexFromAlphaOrder`:

```java
auxClique = (Clique) junctionTree.getCliques().get(0);
uni = SetToolkit.clone(auxClique.getNodesList());

int sizeCliques1 = junctionTree.getCliques().size();
for (int i = 1; i < sizeCliques1; i++) {
    auxClique = (Clique) junctionTree.getCliques().get(i);
    inter = SetToolkit.intersection(auxClique.getNodesList(), uni);
    for (int j = 0; j < i; j++) {
        auxClique2 = (Clique) junctionTree.getCliques().get(j);

        if (!auxClique2.getNodesList().containsAll(inter)) {
            continue;
        }

        sep = new Separator(auxClique2, auxClique);
        sep.setNodes(inter);
        junctionTree.addSeparator(sep);
        // …
        break;
    }
}
```

*Departs:* a disconnected network gives an empty `inter`, so its parts hang from the root through empty
separators, which propagation skips; if no earlier clique contained `inter`, the clique would silently
stay unconnected (impossible after a correct triangulation; the probe found no RIP violation on the 29
`.net` files of `examples/bn/net/` and `src/test/resources/`). The name refers to the *strong* junction
trees of influence diagrams (Jensen, Jensen and Dittmer, 1994).

### 5. Initialise the potentials

Give each clique a table of ones and multiply each CPT into one clique that holds its whole family; give
each separator a table of ones.

**Picture, Asia.** Where the CPTs go (the probe's `CPTs=` output). C1 gets none: it exists only because
of the fill-in.

```mermaid
graph TD
    C0["C0: B L S<br/>CPTs of S, B, L"]
    C1["C1: B E L<br/>no CPT, all ones"]
    C2["C2: E L T<br/>CPT of E"]
    C3["C3: E X<br/>CPT of X"]
    C4["C4: B D E<br/>CPT of D"]
    C5["C5: A T<br/>CPTs of A, T"]
    C0 ---|"ones"| C1
    C1 ---|"ones"| C2
    C1 ---|"ones"| C3
    C1 ---|"ones"| C4
    C2 ---|"ones"| C5
```

**Math.** With $\alpha(v)$ the clique chosen for the CPT of $v$:

$$
\phi_C = \prod_{v \ :\  \alpha(v) = C} P(v \mid \mathrm{pa}(v)),
\qquad
\phi_S = 1,
\qquad
P(U) = \frac{\prod_{C} \phi_C}{\prod_{S} \phi_S}
$$

The last identity, the **invariant**, holds after every operation of propagation.

**Pseudocode.**

```text
initialise(tree):
    for each clique C:    φ_C ← 1
    for each node v:      C ← smallest clique ⊇ {v} ∪ pa(v);  φ_C ← φ_C · P(v | pa(v))
    for each separator S: φ_S ← 1
```

**UnBBayes.** [`JunctionTree.initBelief(Clique)`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java);
the assignment $\alpha$ is made by `JunctionTreeAlgorithm.associateCliques`:

```java
int tableSize = auxTabPot.tableSize();
for (int c = 0; c < tableSize; c++) {
    auxTabPot.setValue(c, 1);
}

ProbabilisticNode auxVP;
int sizeAssociados = clique.getAssociatedProbabilisticNodes().size();
for (int c = 0; c < sizeAssociados; c++) {
    auxVP = (ProbabilisticNode) clique.getAssociatedProbabilisticNodes().get(c);
    auxTabPot.opTab(auxVP.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
}
```

*Departs:* `initBeliefs()` then runs one collect and distribute **without evidence** and saves every table
(`copyTableData`), so UnBBayes keeps a *calibrated prior*; each later propagation starts by copying it
back.

### 6. Enter evidence

A **hard finding** $X = x$ multiplies a table that contains $X$ by an indicator; a **negative finding**
by the opposite indicator; a **likelihood finding** by $\lambda(X)$. The product of tables then equals
$P(U, e)$, whose sum is $P(e)$. Likelihood evidence is often entered as **virtual evidence** (Pearl, 1988):
a new binary child $V$ of $X$ with $P(V = v \mid X = x) \propto \lambda(x)$ and the hard finding $V = v$.
*Soft evidence*, where the user gives the wanted posterior, is first turned into a likelihood (Chan and
Darwiche, 2005).

**Picture, Asia, X = yes.** The finding goes into C3 = {E, X}, the only clique with X; its two cells with
X = no become 0 ([the numbers](#step-6-evidence-on-x)).

**Math.**

$$
\phi_T \leftarrow \phi_T \cdot \lambda_X,
\qquad
\lambda_X(x') = \begin{cases} 1 & x' = x \\ 0 & x' \neq x \end{cases}
\quad\text{(hard finding } X = x\text{)}
$$

for one table $T$ that contains $X$.

**Pseudocode.**

```text
enter_finding(X, λ):
    T ← a table (clique) that contains X
    for each cell c of T:  φ_T[c] ← φ_T[c] · λ[state of X in c]
```

**UnBBayes.** [`TreeVariable.updateEvidences`](../../../src/main/java/unbbayes/prs/bn/TreeVariable.java)
calls [`PotentialTable.updateEvidences`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java):

```java
PotentialTable auxTab = (PotentialTable)cliqueAssociado.getProbabilityFunction();
int index = auxTab.indexOfVariable(this);
// …
auxTab.updateEvidences(marginalList, index);
```

```java
this.computeFactors();
// …
int numStates = this.variableList.get(index).getStatesSize();
int factor = factorsPT[index];
for (int linear = 0; linear < this.dataPT.size; linear++) {
    this.dataPT.data[linear] *= marginalList[(linear/factor) % numStates];
}
```

*Departs:* `cliqueAssociado` is the **smallest table containing the node, and a separator is preferred**
(`associateCliques`). In Asia, findings on E, T, B and L go into separators. That divides the represented
joint by $\lambda$ (separators are in the denominator of the invariant) and works for 0/1 vectors only,
thanks to the division rule of step 7. Likelihoods normally go through a virtual node instead; see
[From theory to code](#likelihood-evidence-virtual-nodes-and-the-fallback).

### 7. Pass messages: absorption, collect and distribute

**Absorption** moves information from a clique $C$ to a neighbour $D$ through their separator $S$
(Hugin; Jensen, Lauritzen and Olesen, 1990): marginalise the sender onto the separator, multiply the
receiver by new over old, store the new separator. It keeps the invariant. **Shafer–Shenoy** (Shafer and
Shenoy, 1990) has no separator tables and no division: two messages per edge, one per direction, at the
cost of more multiplications (Lepar and Shenoy, 1998, compare the architectures).

Pick a root. **Collect** sends messages towards the root, leaves first; **distribute** sends them back.
Afterwards the tree is *calibrated*: each clique table is proportional to $P(C, e)$ and each separator to
$P(S, e)$.

**Picture, Asia: the order of the messages.** UnBBayes visits the tree depth-first from the root C0, the
children of C1 in the order C2, C3, C4. Collect, arrows numbered in order:

```mermaid
graph BT
    C5["C5: A T"] -->|1| C2["C2: E L T"]
    C2 -->|2| C1["C1: B E L"]
    C3["C3: E X"] -->|3| C1
    C4["C4: B D E"] -->|4| C1
    C1 -->|5| C0["C0: B L S, root"]
    classDef root fill:#d9f2d9,stroke:#2e7d32,color:#000000
    class C0 root
```

Distribute, continuing the numbering:

```mermaid
graph TD
    C0["C0: B L S, root"] -->|6| C1["C1: B E L"]
    C1 -->|7| C2["C2: E L T"]
    C2 -->|8| C5["C5: A T"]
    C1 -->|9| C3["C3: E X"]
    C1 -->|10| C4["C4: B D E"]
    classDef root fill:#d9f2d9,stroke:#2e7d32,color:#000000
    class C0 root
```

**Picture, Asia: one absorption.** Message 3, C1 absorbs from C3 over $S = \lbrace E\rbrace$ with
X = yes. The separator goes from (0.064828, 0.935172) to (0.576040, 0.423960), so the ratio is
(8.885662, 0.453350), and every cell of $\phi_{C1}$ is multiplied by the ratio for its value of E. The
[worked example](#step-7-collect-and-distribute) has both tables, before and after.

**Math.** Clique $C$ sends to clique $D$ over $S = C \cap D$:

$$
\phi_S^\ast = \sum_{C \setminus S} \phi_C,
\qquad
\phi_D^\ast = \phi_D \  \frac{\phi_S^\ast}{\phi_S},
\qquad
\phi_S \leftarrow \phi_S^\ast
$$

with $0/0 = 0$. Collect and distribute apply it to every edge, towards the root and back.

**Pseudocode.**

```text
absorb(D, C):                       # D receives from C
    S ← separator(C, D)
    new ← sum φ_C over C \ S
    φ_D ← φ_D · new / φ_S
    φ_S ← new

collect(C):    for each child K of C: collect(K); absorb(C, K)
distribute(C): for each child K of C: absorb(K, C); distribute(K)
```

**UnBBayes.** [`JunctionTree.absorb(clique1, clique2)`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java),
where `clique1` is $D$ and `clique2` is $C$:

```java
Separator sep = getSeparator(clique1, clique2);
// …
PotentialTable sepTab = sep.getProbabilityFunction();
// …
    nodesInClique2NotInSeparator = singletonListForAbsorb;
    nodesInClique2NotInSeparator.clear();
    nodesInClique2NotInSeparator.addAll(clique2.getNodesList());
    nodesInClique2NotInSeparator.removeAll(sep.getNodes());
    dummyTable = (PotentialTable) clique2.getProbabilityFunction().getTemporaryClone();
// …
for (Node nodeToRemove : nodesInClique2NotInSeparator) {
    dummyTable.removeVariable(nodeToRemove);
}
// …
PotentialTable originalSeparatorTable = (PotentialTable) sepTab.getTemporaryClone();
// …
    System.arraycopy(dummyTable.getValues(), 0, sepTab.getValues(), 0, sepTab.tableSize());
// …
dummyTable.directOpTab(
    originalSeparatorTable,
    PotentialTable.DIVISION_OPERATOR);

clique1.getProbabilityFunction().opTab(dummyTable, PotentialTable.PRODUCT_OPERATOR);
```

and [`JunctionTree.collectEvidence`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java) /
`distributeEvidences`:

```java
for (Clique auxClique : clique.getChildren()) {
    if (isToContinueOnEmptySep) {
        // call recursive regardless of separator
        this.collectEvidence(auxClique,isToContinueOnEmptySep, isInitialization);
        absorb(clique, auxClique);
// …
if (!isInitialization) {
    totalEstimatedProb *= clique.normalize();
```

```java
for (Clique auxClique : clique.getChildren()) {

    absorb(auxClique, clique);

    if (isToContinueOnEmptySep) {
        // call recursive regardless of separator
        distributeEvidences(auxClique,isToContinueOnEmptySep);
```

*Departs:* the division in `directOpTab` sets the result to 0 whenever the divisor is 0, **for every
numerator: $x/0 = 0$**, broader than the textbook's $0/0 = 0$. Findings entered into separators (step 6)
rely on it: there a non-zero new value meets a zero old one, and the 0 is what applies the finding. Each
clique is also **normalised during collect**, and the product of the constants is kept (next step).

### 8. Read the marginals and P(e)

After distribute, the marginal of $X$ is the normalised sum of any table that contains it. If cliques are
normalised during collect, $P(e)$ is the product of the constants.

**Picture, Asia.** P(L = yes | X = yes) from C1 after message 3: sum the cells with L = yes,
0.2798983 + 0.20881304 + 0 + 0 = 0.48871134 (text mode: 0.48871133). It is already final: the only
finding is below C1, and every later message into C1 (message 4 from C4, message 6 from the root)
carries a ratio of ones, so C1 does not change again. The [worked
example](#step-8-the-posteriors) lists the others.

**Math.** For a calibrated table $T \ni X$, and with $Z_C$ the sum of $\phi_C$ at the moment collect
normalises $C$ (after $C$ has absorbed from all its children, not the calibrated table):

$$
P(X = x \mid e) = \frac{\sum_{T \setminus \lbrace X\rbrace } \phi_T(x, \cdot)}{\sum_{T} \phi_T},
\qquad
Z_C = \sum_{C} \phi_C,
\qquad
P(e) = \prod_{C} Z_C
$$

**Pseudocode.**

```text
marginal(X):
    T ← smallest calibrated table containing X
    m ← sum φ_T over T \ {X}
    return m / sum(m)
```

**UnBBayes.** [`ProbabilisticNode.marginal`](../../../src/main/java/unbbayes/prs/bn/ProbabilisticNode.java)
and [`PotentialTable.normalize`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java):

```java
PotentialTable auxTab = (PotentialTable) ((PotentialTable) cliqueAssociado.getProbabilityFunction()).getTemporaryClone();
int index = auxTab.indexOfVariable(this);
int size = cliqueAssociado.getProbabilityFunction().variableCount();
for (int i = 0; i < size; i++) {
    if (i != index) {
        auxTab.removeVariable(cliqueAssociado.getProbabilityFunction().getVariableAt(i));
    }
}
// …
        marginalList[i] = auxTab.getValue(i);
```

```java
for (int c = 0; c < dataSize; c++) {
    n += this.getValue(c);
}
if (Math.abs(n - 1.0) > 0.00005) {	// if precision is 4 digits, error margin is half of precision (i.e. 0.00005)
    for (int c = 0; c < dataSize; c++) {
        valor = this.getValue(c);
        // …
        valor /= n;
        this.setValue(c, valor);
    }
}
return n;
```

*Departs:* the marginal is read without a final division, since the tables are already normalised;
`normalize` skips the division when the sum is within 0.00005 of 1, and returns the sum either way, which
`collectEvidence` multiplies into `JunctionTree.getN()` (shown in the editor's status bar as the
probability of the evidence). Everything is single precision, which is why P(e) prints as 0.11029002
where the enumeration gives 0.11029004.

### Correctness and cost

Every absorption keeps the invariant, and a calibrated tree with RIP has correct marginals in every
clique (Jensen and Nielsen, 2007, ch. 4). A clique over variables with $k_1, \dots, k_m$ states has
$k_1 \cdots k_m$ cells, and one propagation does a constant amount of work per cell of every clique and
separator. So the cost is linear in the total table size and exponential in the largest clique: with
binary variables, $2^{w+1}$ cells, where $w$ is the width of the triangulation found, never less than
the treewidth.

## A worked example

Asia, with its numbers. The CPTs of [`asia.net`](../../../examples/bn/net/asia.net), all variables
`yes`/`no`:

| Node | Meaning | Parents | CPT (P(yes \| …)) |
|---|---|---|---|
| A | Visit to Asia? | — | 0.01 |
| S | Smoker? | — | 0.5 |
| T | Has tuberculosis | A | 0.05 if A = yes, 0.01 if A = no |
| L | Has lung cancer | S | 0.1 if S = yes, 0.01 if S = no |
| B | Has bronchitis | S | 0.6 if S = yes, 0.3 if S = no |
| E | Tuberculosis or cancer | T, L | 1 if T = yes or L = yes, else 0 |
| X | Positive X-ray? | E | 0.98 if E = yes, 0.05 if E = no |
| D | Dyspnoea? | B, E | 0.9 (B, E yes), 0.8 (B yes, E no), 0.7 (B no, E yes), 0.1 (both no) |

The question: **a patient's X-ray is positive (X = yes). How likely are tuberculosis, lung cancer and
bronchitis?**

### Step 1: the moral graph

Two nodes have more than one parent: E (parents T and L) and D (parents B and E). Moralisation adds the
edges **T–L** and **B–E** ([picture](#1-moralise)). The probe reports exactly these two
(`undirected edges added (moral + fill-in): B-E T-L L-B`; the third one, L–B, is the fill-in of the
next step).

### Step 2: triangulation

The moral graph has one chordless cycle of length four: **S–L–E–B–S**. (T–L–E is a triangle thanks to the
moral edge, and B–E–D too.) So one fill-in, L–B or S–E, is needed.

This is the elimination UnBBayes performs ([pictures](#2-triangulate)). The order is the probe's output
(`elimination order: {A,D,X,T,E,L,S,B}`); the reasons in the last column come from reading the code.

| Step | Eliminated | Its neighbours then | Why this node | Fill-in | Candidate clique |
|---|---|---|---|---|---|
| 1 | A | T | simplicial (one neighbour) | — | {A, T} |
| 2 | D | B, E | simplicial (B–E is a moral edge) | — | {B, D, E} |
| 3 | X | E | simplicial | — | {E, X} |
| 4 | T | E, L | simplicial (T–L is a moral edge) | — | {E, L, T} |
| 5 | E | B, L | no simplicial node left; E, L, S and B all have weight 2·2·2 = 8, and the tie goes to E | **L–B** | {B, E, L} |
| 6 | L | B, S | simplicial now | — | {B, L, S} |
| 7 | S | B | simplicial | — | {B, S} |
| 8 | B | — | last node | — | {B} |

After step 4 the remaining graph is the 4-cycle S–L–E–B, so every choice costs one fill-in edge and a
table of 8 cells. The heuristic cannot do better or worse here; it only breaks the tie.

### Step 3: the cliques

Candidates {B, S} and {B} are inside {B, L, S}, so they are dropped. Six cliques remain, each with a
table of 2³ = 8 or 2² = 4 cells, **40 cells in all**, against 256 for the full joint.

### Step 4: the junction tree

Text mode writes the structure with `-json` (the full output is in
[Appendix B](#b-the-json-structure-of-asia)). It names the cliques C0 to C5 and a separator `Ci_Cj`
between clique `Ci` (the parent, nearer the root) and `Cj`. The root is C0 = {B, L, S}
([picture](#4-build-the-junction-tree)). The probe checks RIP for every variable
(`running intersection property violated by 0 node(s)`).

### Step 5: initialisation and the calibrated prior

Each clique starts as the product of its CPTs, for example $\phi_{C3} = P(X \mid E)$ and
$\phi_{C1} = 1$. Then UnBBayes runs one collect and one distribute without evidence, so each table holds
the prior marginal of its variables. Two of them, from the probe (first variable fastest, see
[below](#potential-tables-layout-and-precision)):

| Table | Cells (yes/no, first variable fastest) | By hand |
|---|---|---|
| separator {E} | 0.06482801, 0.935172 | P(E = yes) = 1 − P(T = no)·P(L = no) = 1 − 0.9896·0.945 = 0.064828 |
| clique {E, X} | 0.06353145, 0.046758603, 0.0012965602, 0.8884134 | P(E = yes, X = yes) = 0.064828·0.98 = 0.06353144; P(E = no, X = yes) = 0.935172·0.05 = 0.0467586; … |

T and L are independent a priori (their only common descendant is E), so P(T = no, L = no) is the
product of P(T = no) = 1 − (0.01·0.05 + 0.99·0.01) = 0.9896 and P(L = no) = 1 − (0.5·0.1 + 0.5·0.01) =
0.945.

### Step 6: evidence on X

X is in one clique only, C3, and the probe confirms the finding goes there
(`finding on X is multiplied into clique {E,X}`). The two cells with X = no become 0:

```text
φ_C3 = (0.06353144, 0.0467586, 0, 0)       sum = 0.11029004 = P(X = yes)
```

### Step 7: collect and distribute

**Collect.** UnBBayes visits the tree depth-first from the root ([picture](#7-pass-messages-absorption-collect-and-distribute)).
First C5 sends to C2, then C2 sends to C1; no evidence is below them, so both ratios are all ones. Then
C3, a leaf, is normalised: it is divided by its sum, 0.11029004. That constant is P(e). UnBBayes keeps
it, and the probe prints it in single precision as
`product of normalisation constants (P(e) for hard findings) = 0.11029002`. Then C1 absorbs from C3 over
the separator {E}:

```text
new φ_{E}  = Σ_X φ_C3 = (0.576040, 0.423960)
old φ_{E}  = (0.064828, 0.935172)
ratio      = (0.576040 / 0.064828, 0.423960 / 0.935172) = (8.885662, 0.453350)
```

The ratio is P(X = yes | E) / P(X = yes) = (0.98, 0.05) / 0.11029004: the likelihood of the finding,
scaled. C1 multiplies every cell with E = yes by 8.885662 and every cell with E = no by 0.453350.
Its prior cells (B fastest, then E, then L; from the probe) and the result:

| B, E, L | prior φ_C1 | × ratio | after (probe) |
|---|---|---|---|
| y, y, y | 0.0315 | 0.279898 | 0.2798983 |
| n, y, y | 0.0235 | 0.208813 | 0.20881304 |
| y, n, y | 0 | 0 | 0.0 |
| n, n, y | 0 | 0 | 0.0 |
| y, y, n | 0.0043524 | 0.038674 | 0.038673956 |
| n, y, n | 0.0054756 | 0.048654 | 0.048654325 |
| y, n, n | 0.41414762 | 0.187754 | 0.18775392 |
| n, n, n | 0.5210244 | 0.236206 | 0.23620644 |

The first cell can be checked by hand: L = yes forces E = yes, so φ_C1(y, y, y) = P(B = yes, L = yes) =
0.5·0.6·0.1 + 0.5·0.3·0.01 = 0.0315. The new table sums to 1 (to 8 digits), so its normalising constant
is 1. C4 then sends a ratio of ones, and C1 sends its message over {B, L} to the root.

**Distribute.** The root sends back over {B, L} (message 6). `distributeEvidences` then recurses depth
first: C1 sends to C2 (7), C2 to C5 (8), and only then C1 to C3 (9) and C4 (10). For example, C2 = {E, L,
T} receives over {E, L}: the new separator is (0.488711, 0, 0.087328, 0.423960) (E fastest, then L) and
the old one (0.055, 0, 0.009828, 0.935172), so every E = yes cell of C2 is again multiplied by 8.885662
and every E = no cell by 0.453350. The cell with E = no and L = yes is 0/0, which is set to 0.

### Step 8: the posteriors

| Query | By hand | Text mode | Enumeration |
|---|---|---|---|
| P(X = yes) before evidence | 0.98·0.064828 + 0.05·0.935172 = 0.11029004 | 0.11029005 | 0.1102900 |
| P(E = yes \| X = yes) | 0.06353144 / 0.11029004 = 0.576040 | 0.5760396 | 0.5760397 |
| P(L = yes \| X = yes) | 0.279898 + 0.208813 = 0.488711 | 0.48871133 | 0.4887114 |
| P(T = yes \| X = yes) | 0.0104 · 8.885662 = 0.092411 | 0.092410885 | 0.0924109 |
| P(B = yes \| X = yes) | 0.279898 + 0.038674 + 0.187754 = 0.506326 | 0.50632614 | 0.5063262 |

The T line uses the same shortcut as the L line: T = yes forces E = yes, so its prior 0.0104 is
multiplied by the E = yes ratio. These are the numbers of
[Your first Bayesian network](../../get-started/first-network.md#check-it-from-the-command-line). Four
more evidence sets, including findings that UnBBayes enters into a separator, are checked in
[Appendix C](#c-more-evidence-sets).

## From theory to code

### The classes

```mermaid
classDiagram
    class JunctionTreeAlgorithm {
        +run()
        +propagate()
        +moralize(net)
        +triangulate(net) List
        #buildJunctionTree(net, order) IJunctionTree
        #cliques(net, order, tree)
        #strongTreeMethod(net, order, tree)
        #associateCliques(net, tree)
        +addVirtualNode(graph, parents) INode
    }
    class IJunctionTreeBuilder {
        <<interface>>
        +buildJunctionTree(graph) IJunctionTree
    }
    class DefaultJunctionTreeBuilder
    class IJunctionTree {
        <<interface>>
    }
    class JunctionTree {
        +initBeliefs()
        +consistency()
        #collectEvidence(clique, ...)
        #distributeEvidences(clique, ...)
        #absorb(clique1, clique2)
        +getN() float
    }
    class Clique {
        +normalize() float
        +getChildren() List
    }
    class Separator {
        +getClique1() Clique
        +getClique2() Clique
    }
    class PotentialTable {
        <<abstract>>
        +opTab(tab, operator)
        +directOpTab(tab, operator)
        +updateEvidences(marginals, index)
        +normalize() float
    }
    class ProbabilisticTable {
        +removeVariable(node)
        +getTemporaryClone() PotentialTable
    }
    class TreeVariable {
        <<abstract>>
        +addFinding(state)
        +addLikeliHood(likelihood)
        #updateEvidences()
    }
    class ProbabilisticNode {
        #marginal()
    }
    JunctionTreeAlgorithm --> IJunctionTreeBuilder : uses
    IJunctionTreeBuilder <|.. DefaultJunctionTreeBuilder
    DefaultJunctionTreeBuilder ..> JunctionTree : creates
    IJunctionTree <|.. JunctionTree
    JunctionTree "1" *-- "many" Clique
    JunctionTree "1" *-- "many" Separator
    Separator --> Clique : joins two
    Clique --> PotentialTable : probability and utility tables
    Separator --> PotentialTable : probability and utility tables
    PotentialTable <|-- ProbabilisticTable
    TreeVariable <|-- ProbabilisticNode
    TreeVariable --> Clique : associated clique or separator
```

`JunctionTreeAlgorithm` runs both phases; the tree it builds is a `JunctionTree` made of `Clique`s and
`Separator`s, each holding a `PotentialTable` (in practice a `ProbabilisticTable`) and a utility table.
Nodes are `TreeVariable`s; each knows the table where its findings go and its marginal is read.

### Who calls whom

```mermaid
sequenceDiagram
    participant U as caller
    participant A as JunctionTreeAlgorithm
    participant B as DefaultJunctionTreeBuilder
    participant J as JunctionTree
    participant N as SingleEntityNetwork
    participant V as TreeVariable
    U->>A: run()
    A->>A: verifyConsistency, moralize, triangulate
    A->>A: buildJunctionTree(net, order)
    A->>B: buildJunctionTree(net)
    B-->>A: empty JunctionTree
    A->>A: cliques, strongTreeMethod, sortCliqueNodes
    A->>A: addVariablesToCliqueAndSeparatorTables, associateCliques
    A->>J: initBeliefs()
    J->>J: initBelief per clique and separator, initConsistency, copyTableData
    U->>V: addFinding(state)
    U->>A: propagate()
    A->>A: onBeforePropagate: virtual nodes, reset, findings again
    A->>N: updateEvidences()
    N->>V: updateEvidences() for each node with a finding
    N->>J: consistency()
    J->>J: collectEvidence(root), absorb, normalize
    J->>J: distributeEvidences(root), absorb
    N->>V: marginal() for each node
```

### Potential tables: layout and precision

[`PotentialTable`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java) stores the cells in one
`float` array, with the **first variable varying fastest** (`computeFactors`). A CPT has the child as
variable 0; `sortCliqueNodes` sorts the variables of cliques and separators **by name** for Bayesian
networks, which is why the JSON lists `["B","L","S"]`. `opTab` combines a table with one over a subset of
its variables, in any order; `directOpTab` works cell by cell and assumes the same variables in the same
order. Everything is single precision, which is why the runs print 0.009999999 for 0.01.

### Likelihood evidence: virtual nodes and the fallback

`TreeVariable.addLikeliHood(float[])` records a likelihood. Before each propagation,
`DEFAULT_INFERENCE_ALGORITHM_LISTENER.onBeforePropagate` calls `addVirtualNode`, which adds a two-state
child with CPT column (λᵢ, 1 − λᵢ) for parent state i, gives it a hard finding on its first state, and
hangs a clique {virtual node, parents} below the smallest clique that holds the parents
(`createCliqueAndSeparatorForVirtualNode`), without recompiling. This is Pearl's virtual evidence.
Scaling λ does not change the posteriors (the probe gives the same marginals for λ = (0.8, 0.2) and
(4, 1)). The default
[`LikelihoodExtractor`](../../../src/main/java/unbbayes/prs/bn/LikelihoodExtractor.java) uses λ as given;
with **Use soft evidence instead of likelihood evidence**,
[`JeffreyRuleLikelihoodExtractor`](../../../src/main/java/unbbayes/prs/bn/JeffreyRuleLikelihoodExtractor.java)
divides the wanted posterior by the current marginal.

With wanted posteriors on several nodes, each one moves the others, so one division isn't enough.
[`SoftEvidenceFit`](../../../src/main/java/unbbayes/prs/bn/SoftEvidenceFit.java) then uses iterative proportional
fitting (Valtorta, Kim and Vomlel, 2002): the other findings go in first, and each node in turn has its λ multiplied
by wanted / current, with a propagation after each step, until every node is within 10⁻⁵ of its numbers. The result
is the distribution closest to P(U | other findings), in Kullback-Leibler divergence, that has the wanted posteriors
([#3494](https://github.com/UnBBayes/unbbayes/issues/3494)). It starts again from the other findings at every propagation,
so the wanted posteriors still hold after another finding is added, changed or taken back
([#3804](https://github.com/UnBBayes/unbbayes/issues/3804)).

**The fallback path.** If `addVirtualNode` throws, `onBeforePropagate` catches the exception and falls
back to the old routine: it gives the node a finding and then sets its marginal to λ
(`setMarginalProbabilities`), so `updateEvidences` multiplies λ itself into the node's associated table.
`addVirtualNode` always throws for influence diagrams, and throws when no clique contains the node and
all its conditioning nodes. When the associated table is a separator, the fallback applies **1/λ**. A run
that forces the fallback on Asia with λ = (0.8, 0.2) on E gives P(E = yes) = 0.017035272, the
enumeration's answer for λ = (1.25, 5), instead of 0.21709125 (enumeration 0.2170912). This is
[#814](https://github.com/UnBBayes/unbbayes/issues/814); a fix is proposed in
[PR #860](https://github.com/UnBBayes/unbbayes/pull/860).

### Every propagation starts from the prior

`onBeforePropagate` stores the current findings, calls `reset()` (which restores the calibrated prior and
removes virtual nodes), enters all findings again, and runs a full collect and distribute. Retracting or
changing a finding is therefore simple, at the price of a full propagation every time.

### Variable order in `absorb`

The `System.arraycopy` and the cell-by-cell division in `absorb` assume that the summed clique table and
the separator list their variables in the same order. With `JunctionTree.isUsingSafeOrdering()` set to
`true`, the default, the code relies on `sortCliqueNodes` for that. With `false`, it compares the orders
and, when they differ, fills the separator with 1 and multiplies by the summed table with `directOpTab`;
but `directOpTab` is also cell by cell, so neither that product nor the division that follows reorders
anything ([#815](https://github.com/UnBBayes/unbbayes/issues/815)).

Influence diagrams use a subclass, [`JunctionTreeID`](../../../src/main/java/unbbayes/prs/id/JunctionTreeID.java);
see [Appendix D](#d-influence-diagrams). Other algorithms built on the junction tree (second-order
networks, incremental compilation, MAP/MPE, noisy-MAX) are listed on
[Inference and learning algorithms](../../reference/algorithms.md).

## Complexity and limits in practice

A clique table has ∏ (number of states) cells, and one propagation costs roughly the total. With the
default heuristic, the probe reports:

| Network | Nodes | Cliques | Largest clique table | Clique cells | Separator cells |
|---|---|---|---|---|---|
| `asia.net` | 8 | 6 | 8 | 40 | 16 |
| `alarm.net` | 37 | 27 | 144 | 1,065 | 247 |
| `Pathfinder.net` | 135 | 118 | 10,395 | 178,741 | 28,960 |

Table size doubles with every binary variable added to the largest clique: a clique of 30 binary
variables needs 2³⁰ cells for that clique alone. Dense networks reach that quickly, and the elimination
order can change the largest clique by several variables. Timings, memory per cell, and where threads or
a GPU would help are the subject of the performance study,
[#807](https://github.com/UnBBayes/unbbayes/issues/807); [Appendix E](#e-memory-per-cell) has the memory
accounting from reading the code.

## Known issues in the code

Found while writing this note. "Run" means reproduced; "reading" means seen in the code only.

| Severity | Issue | How found | Issue |
|---|---|---|---|
| High | The likelihood fallback in `onBeforePropagate` multiplies λ into a separator, which applies 1/λ: wrong posteriors (always on the path for influence diagrams); fix proposed in [PR #860](https://github.com/UnBBayes/unbbayes/pull/860) | run | [#814](https://github.com/UnBBayes/unbbayes/issues/814) |
| Medium | With `isUsingSafeOrdering == false`, `absorb` uses cell-by-cell `directOpTab` and does not reorder variables (latent: the flag defaults to `true`) | reading | [#815](https://github.com/UnBBayes/unbbayes/issues/815) |
| Medium | Three static temporaries make concurrent propagations in one JVM unsafe, even on different networks: `ProbabilisticTable.getTemporaryClone` singletons, `JunctionTree.singletonListForAbsorb`, and `PotentialTable`'s removed-cell array (`isToUseSingletonArrayOfRemovedCellInDataPT`) | reading | [#816](https://github.com/UnBBayes/unbbayes/issues/816) |
| Low | Every clique and separator of a Bayesian network also allocates a full-size utility table, about doubling table memory (Pathfinder: 178,741 utility cells) | run | — |
| Low | `PotentialTable.opTab(…, DIVISION_OPERATOR)` has no guard for a zero divisor, unlike `directOpTab`; `Clique.join` uses it on separator tables | reading | — |
| Low | A virtual node's CPT holds 1 − λ, negative when λ > 1; posteriors are right, the table is invalid if read or saved | run | — |
| Low | `Clique.normalize()` returns 0 for cliques with decision nodes, so `getN()` (P(e)) is meaningless for influence diagrams | reading | — |
| Low | `associateCliques` does not reset `smallestClique` per node, and `strongTreeMethod` adds no separator if no earlier clique contains `inter`; both would fail silently, but neither can happen after a correct triangulation (not seen on 29 files) | reading | — |

## Exercises

No answers here: try them, then compare with a colleague or open a discussion.

1. **Trace a hard finding through `absorb`.** Enter E = yes on Asia; the probe says it goes into the
   separator {E} between C1 and C3. Write down the three tables before propagation, follow each `absorb`
   of collect and distribute (messages 1 to 10 in the pictures), and check that C1 and C3 end with
   E = no cells at 0. *Hint:* the step that matters is `directOpTab(…, DIVISION_OPERATOR)` with a zero
   divisor and a non-zero numerator.
2. **Prove the ratio.** In the worked example the ratio sent over {E} was (8.885662, 0.453350). Show that
   for a single hard finding X = x in a leaf clique {E, X}, the first message is P(X = x | E) / P(X = x).
   *Hint:* start from the calibrated prior P(E, X) and the normalisation the code does before absorbing.
3. **Compare the heuristics.** Run the probe on `examples/bn/net/alarm.net` with and without
   `--equal-weight`. Which gives the larger maximum clique and more cells, and why? *Hint:* compare
   `getMinWeightNode` in both classes; Alarm mixes variables of 2, 3 and 4 states.
4. **Break the tie differently.** Copy `asia.net` and move the `node E { … }` block to the top. Predict
   the elimination order and the fill-in, then run the probe. Do the posteriors change? *Hint:* both the
   simplicial scan and the tie-break go from the end of the node list.
5. **Implement Shafer–Shenoy.** Write a subclass of `JunctionTree` whose `absorb` does not divide, plug
   it in with `new DefaultJunctionTreeBuilder(YourTree.class)` and `setJunctionTreeBuilder`, and check it
   against `asia_enumeration.py`. *Hint:* keep each clique's initial table and one message per direction,
   and rebuild the receiver from its initial table and *all* incoming messages.

## Further reading

- Jensen and Nielsen (2007), chapter 4: Hugin propagation with the proofs.
- Koller and Friedman (2009), chapters 9 and 10: variable elimination, clique trees and treewidth.
- Lepar and Shenoy (1998): Lauritzen–Spiegelhalter, Hugin and Shafer–Shenoy side by side.
- In this site: [Inference and learning algorithms](../../reference/algorithms.md),
  [File formats](../../reference/file-formats.md#junction-tree-structure-json) (the `-json` output) and
  [Your first Bayesian network](../../get-started/first-network.md).

## References

- Arnborg, S., Corneil, D. G. and Proskurowski, A. (1987). Complexity of finding embeddings in a
  k-tree. *SIAM Journal on Algebraic and Discrete Methods*, 8(2), 277–284. *(unverified: not rechecked against a source)*
- Chan, H. and Darwiche, A. (2005). On the revision of probabilistic beliefs using uncertain evidence.
  *Artificial Intelligence*, 163(1), 67–90. *(unverified: not rechecked against a source)*
- Chavira, M. and Darwiche, A. (2008). On probabilistic inference by weighted model counting.
  *Artificial Intelligence*, 172(6–7), 772–799. doi:10.1016/j.artint.2007.11.002 (checked 2026-12-22,
  Crossref).
- Cooper, G. F. (1990). The computational complexity of probabilistic inference using Bayesian belief
  networks. *Artificial Intelligence*, 42(2–3), 393–405. *(unverified: not rechecked against a source)*
- Cowell, R. G. and Dawid, A. P. (1992). Fast retraction of evidence in a probabilistic expert system.
  *Statistics and Computing*, 2(1), 37–40. doi:10.1007/BF01890547 (checked 2026-12-23, Crossref).
- Darwiche, A. (2003). A differential approach to inference in Bayesian networks. *Journal of the
  ACM*, 50(3), 280–305. doi:10.1145/765568.765570 (checked 2026-12-22, Crossref).
- Dell, H., Husfeldt, T., Jansen, B. M. P., Kaski, P., Komusiewicz, C. and Rosamond, F. A. (2017). The
  first Parameterized Algorithms and Computational Experiments Challenge. In *IPEC 2016*, LIPIcs 63,
  30:1–30:9. doi:10.4230/LIPIcs.IPEC.2016.30 (checked 2026-12-22).
- Dell, H., Komusiewicz, C., Talmon, N. and Weller, M. (2018). The PACE 2017 Parameterized Algorithms
  and Computational Experiments Challenge: the second iteration. In *IPEC 2017*, LIPIcs 89,
  30:1–30:12. doi:10.4230/LIPIcs.IPEC.2017.30 (checked 2026-12-22).
- Fulkerson, D. R. and Gross, O. A. (1965). Incidence matrices and interval graphs. *Pacific Journal of
  Mathematics*, 15(3), 835–855. *(unverified: not rechecked against a source)*
- Jensen, F., Jensen, F. V. and Dittmer, S. L. (1994). From influence diagrams to junction trees. In
  *Proceedings of the 10th Conference on Uncertainty in Artificial Intelligence (UAI)*, 367–373. *(unverified: not rechecked against a source)*
- Jensen, F. V. and Jensen, F. (1994). Optimal junction trees. In *Proceedings of the 10th Conference
  on Uncertainty in Artificial Intelligence (UAI)*, 360–366. arXiv:1302.6823 (checked 2026-12-23: arXiv
  record, report number UAI-P-1994-PG-360-366).
- Jensen, F. V., Lauritzen, S. L. and Olesen, K. G. (1990). Bayesian updating in causal probabilistic
  networks by local computations. *Computational Statistics Quarterly*, 4, 269–282. *(unverified: not rechecked against a source)*
- Jensen, F. V., Olesen, K. G. and Andersen, S. K. (1990). An algebra of Bayesian belief universes for
  knowledge-based systems. *Networks*, 20(5), 637–659. *(unverified: not rechecked against a source)*
- Jensen, F. V. and Nielsen, T. D. (2007). *Bayesian Networks and Decision Graphs*, 2nd edition.
  Springer. *(unverified: not rechecked against a source)*
- Kjærulff, U. (1990). *Triangulation of graphs: algorithms giving small total state space*. Technical
  report R-90-09, Department of Mathematics and Computer Science, Aalborg University. *(unverified: not rechecked against a source)*
- Koller, D. and Friedman, N. (2009). *Probabilistic Graphical Models: Principles and Techniques*. MIT
  Press. *(unverified: not rechecked against a source)*
- Lauritzen, S. L. and Spiegelhalter, D. J. (1988). Local computations with probabilities on graphical
  structures and their application to expert systems. *Journal of the Royal Statistical Society,
  Series B*, 50(2), 157–194. *(unverified: not rechecked against a source)*
- Lepar, V. and Shenoy, P. P. (1998). A comparison of Lauritzen–Spiegelhalter, Hugin, and Shenoy–Shafer
  architectures for computing marginals of probability distributions. In *Proceedings of the 14th
  Conference on Uncertainty in Artificial Intelligence (UAI)*, 328–337. *(unverified: not rechecked against a source)*
- Madsen, A. L. and Jensen, F. V. (1999). Lazy propagation: a junction tree inference algorithm
  based on lazy evaluation. *Artificial Intelligence*, 113(1–2), 203–245.
  doi:10.1016/S0004-3702(99)00062-4 (checked 2026-12-22, Crossref).
- Pearl, J. (1988). *Probabilistic Reasoning in Intelligent Systems: Networks of Plausible Inference*.
  Morgan Kaufmann. *(unverified: not rechecked against a source)*
- Rose, D. J. (1970). Triangulated graphs and the elimination process. *Journal of Mathematical
  Analysis and Applications*, 32(3), 597–609. *(unverified: not rechecked against a source)*
- Rose, D. J., Tarjan, R. E. and Lueker, G. S. (1976). Algorithmic aspects of vertex elimination on
  graphs. *SIAM Journal on Computing*, 5(2), 266–283. *(unverified: not rechecked against a source)*
- Shafer, G. R. and Shenoy, P. P. (1990). Probability propagation. *Annals of Mathematics and Artificial
  Intelligence*, 2, 327–351. *(unverified: not rechecked against a source)*
- Tarjan, R. E. and Yannakakis, M. (1984). Simple linear-time algorithms to test chordality of graphs,
  test acyclicity of hypergraphs, and selectively reduce acyclic hypergraphs. *SIAM Journal on
  Computing*, 13(3), 566–579. *(unverified: not rechecked against a source)*
- Valtorta, M., Kim, Y.-G. and Vomlel, J. (2002). Soft evidential update for probabilistic multiagent systems.
  *International Journal of Approximate Reasoning*, 29(1), 71–106. doi:10.1016/S0888-613X(01)00056-1 (checked
  2026-12-24, Crossref).
- Yannakakis, M. (1981). Computing the minimum fill-in is NP-complete. *SIAM Journal on Algebraic and
  Discrete Methods*, 2(1), 77–79. *(unverified: not rechecked against a source)*
- Zheng, L., Mengshoel, O. J. and Chong, J. (2011). Belief propagation by message passing in junction
  trees: computing each message faster using GPU parallelization. In *Proceedings of the 27th
  Conference on Uncertainty in Artificial Intelligence (UAI)*, 822–830 (checked 2026-12-22 in the
  UAI 2011 accepted-papers list; pages from the proceedings file name, not from the PDF).

## Appendix

### A. Run it yourself

From a clone of the repository, with JDK 21 and Maven:

```sh
mvn -q -DskipTests install
mvn -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
CP="$(ls target/unbbayes-*.jar | grep -v tests):$(cat target/cp.txt)"

# the junction tree as JSON (target/asia.structure.json) and the priors (in the file target/asia)
java -cp "$CP" unbbayes.Main -n examples/bn/net/asia.net -json -o target/asia -q X -q E -q T -q L

# the posteriors given X = yes
printf 'X: yes\n' > target/evidence.txt
java -cp "$CP" unbbayes.Main -n examples/bn/net/asia.net -i target/evidence.txt \
     -q A -q S -q T -q L -q B -q E -q X -q D

# the probe: elimination order, fill-ins, cliques, tables, P(e); NODE=STATE or NODE~l1,l2
javac -cp "$CP" -d target/probe docs/research/algorithms/junction-tree/JunctionTreeProbe.java
java -cp "target/probe:$CP" JunctionTreeProbe examples/bn/net/asia.net X=yes
java -cp "target/probe:$CP" JunctionTreeProbe examples/bn/net/alarm.net --equal-weight

# the independent check
python3 docs/research/algorithms/junction-tree/asia_enumeration.py
```

With a release, `java -jar unbbayes.jar` replaces `java -cp "$CP" unbbayes.Main` (see
[Install and run](../../get-started/install.md#command-line-options)). The text-mode output for
X = yes:

```text
A=0.013155539,0.98684436
S=0.6877538,0.31224614
T=0.092410885,0.9075891
L=0.48871133,0.51128864
B=0.50632614,0.4936738
E=0.5760396,0.42396036
X=1.0,0.0
D=0.64076596,0.35923404
```

### B. The JSON structure of Asia

`target/asia.structure.json`, with line breaks added:

```json
{"nodes":["X","B","D","A","S","L","T","E"],
 "cliques":[{"nodes":["B","L","S"],"id":"C0","type":"clique"},
            {"nodes":["B","E","L"],"id":"C1","type":"clique"},
            {"nodes":["E","L","T"],"id":"C2","type":"clique"},
            {"nodes":["E","X"],"id":"C3","type":"clique"},
            {"nodes":["B","D","E"],"id":"C4","type":"clique"},
            {"nodes":["A","T"],"id":"C5","type":"clique"},
            {"nodes":["B","L"],"id":"C0_C1","type":"separator"},
            {"nodes":["E","L"],"id":"C1_C2","type":"separator"},
            {"nodes":["E"],"id":"C1_C3","type":"separator"},
            {"nodes":["B","E"],"id":"C1_C4","type":"separator"},
            {"nodes":["T"],"id":"C2_C5","type":"separator"}],
 "arcs":["E -> X","S -> B","B -> D","E -> D","S -> L","A -> T","T -> E","L -> E"],
 "states":[2,2,2,2,2,2,2,2]}
```

### C. More evidence sets

The probe (`JunctionTreeProbe examples/bn/net/asia.net <evidence>`) against the enumeration. The first
two put findings into separators ({E}, {T}, {B, L}); the last is a likelihood through a virtual node.

| Evidence | P(e), probe / enumeration | P(L = yes \| e), probe / enumeration |
|---|---|---|
| `E=yes` | 0.064828 / 0.06482800 | 0.8483988 / 0.8483988 |
| `B=yes T=yes` | 0.0046800007 / 0.00468000 | 0.069999985 / 0.0700000 |
| `X=yes D=no` | 0.039619938 / 0.03961994 | 0.25229722 / 0.2522972 |
| `X~0.8,0.2` | 0.2661741 / 0.26617402 | 0.16282582 / 0.1628258 |

With `X~4,1` the marginals are the same as with `X~0.8,0.2`, and the probe's P(e) is 1.3308706: with
likelihoods, the product of the constants is a weighted sum, not a probability.

### D. Influence diagrams

For networks with decision and utility nodes, `DefaultJunctionTreeBuilder` creates a
[`JunctionTreeID`](../../../src/main/java/unbbayes/prs/id/JunctionTreeID.java), whose `absorb` also
passes utility tables, combined with `PLUS_OPERATOR` as expected utilities. Decision nodes and their
parents are eliminated last, cliques sort their variables by elimination order, `removeVariable` on a
decision node keeps the decided state or averages, and `Clique.normalize()` normalises separately for
each configuration of the decisions. The tree is valid towards its root only: a decision after another
open one takes its expected utilities from the root, once for each option
([`OptionValues`](../../../src/main/java/unbbayes/prs/id/OptionValues.java), #3531). Virtual nodes are not supported, so likelihood evidence always takes
the fallback path of [#814](https://github.com/UnBBayes/unbbayes/issues/814).

### E. Memory per cell

From reading the code, not measured: each `PotentialTable` holds a `float` array and a same-size backup
(`dataCopy`, for reset), and each clique and separator has a probability table and a utility table. So a
cell costs about 4 × 4 = 16 bytes, half of it for utilities a Bayesian network never uses. For Pathfinder,
(178,741 + 28,960) × 16 ≈ 3.3 MB; for a clique of 30 binary variables, 16 GB.

## Change log

- 2026-12-22 ([#2558](https://github.com/UnBBayes/unbbayes/issues/2558)): added *Origin*, *What UnBBayes implements*,
  *How it differs from the paper*, *State of the art* and *Open questions*, from the extended
  template. The six new references were checked that day; the older ones were not rechecked.
- 2026-12-23 ([#2558](https://github.com/UnBBayes/unbbayes/issues/2558), Plug-ins reviewer's findings on PR #2571):
  fast retraction credited to Cowell and Dawid (1992), not "Hugin"; the commercial-shells claim narrowed
  to the textbooks; Jensen and Jensen (1994) gets pages; every reference not rechecked is now marked
  *(unverified: not rechecked against a source)*, as the template's rule asks.
