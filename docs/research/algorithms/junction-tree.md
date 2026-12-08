# The junction tree, from theory to code

**Status:** Reviewed — **Issue:** [#805](https://github.com/UnBBayes/unbbayes/issues/805) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-06 —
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
This note explains the method, works it on the Asia network with numbers from real runs, follows each
step into the code, and ends with the known issues found on the way.

!!! info "Where the numbers come from"
    Every number below comes from a run on UnBBayes 4.38.64-SNAPSHOT (Temurin 21): **text mode**;
    **[`JunctionTreeProbe.java`](junction-tree/JunctionTreeProbe.java)**, a small program written for
    this note that prints what compilation built (elimination order, fill-ins, cliques, tables) without
    changing the algorithm; and **[`asia_enumeration.py`](junction-tree/asia_enumeration.py)**, which sums
    the full joint of Asia in Python as an independent check. Hand calculations agree with the runs to 6
    or 7 digits. The commands are in [Appendix A](#a-run-it-yourself).

## The problem

A Bayesian network over variables X₁, …, Xₙ is a directed acyclic graph with one conditional
probability table (CPT) per node, P(Xᵢ | pa(Xᵢ)), where pa(Xᵢ) are the parents of Xᵢ. The joint
distribution is the product of the CPTs:

```text
P(X₁, …, Xₙ) = ∏ᵢ P(Xᵢ | pa(Xᵢ))
```

**Evidence** e is what we observe. A *hard finding* fixes a variable to one state ("the X-ray is
positive"). A *likelihood finding* gives a weight λ(x) to each state x, as when a test is uncertain. We
want, for every variable X:

```text
P(X | e) = P(X, e) / P(e)
```

Summing the joint is easy to write and hopeless to run: n binary variables give 2ⁿ cells. The junction
tree never builds the joint. It splits the product of CPTs into small overlapping pieces, the cliques,
and gets every marginal by local sums and products. Exact inference is NP-hard in general (Cooper,
1990), so no method is fast on every network; the junction tree makes the cost depend on one structural
number, the size of the largest clique.

Notation: a *potential* φ(V) is a table with one non-negative number per configuration of the variables
V (a CPT is one). Multiplying potentials multiplies matching cells; *marginalising* φ(V) onto W ⊂ V
sums out V \ W. φ_C is the table of clique C.

## The theory

The method is due to Lauritzen and Spiegelhalter (1988). The variant with separator tables and
division, used by Hugin and by UnBBayes, is due to Jensen, Lauritzen and Olesen (1990) and Jensen,
Olesen and Andersen (1990). Jensen and Nielsen (2007, ch. 4) and Koller and Friedman (2009, ch. 9–10)
give the proofs; this section gives the ideas.

### 1. Moralise

Each CPT involves a node and its parents, so they must end up together in some clique. The **moral
graph** makes that a graph property: connect ("marry") every pair of parents of a common child, then
drop the arrow directions. Every family of the network is now fully connected.

### 2. Triangulate

A graph is **triangulated** (**chordal**) if every cycle of four or more nodes has a *chord*, an edge
between two nodes that are not neighbours on the cycle. The moral graph usually is not, so we add
**fill-in** edges until it is. Exactly the chordal graphs have a junction tree of their cliques (step
4). Intuitively, a chordless cycle A–B–C–D–A lets information about A and C travel round a loop that a
tree cannot represent; the chord A–C (or B–D) splits it into triangles.

The standard way to triangulate is **node elimination**: pick a node, connect its remaining neighbours
pairwise (the fill-ins), remove the node, repeat. The graph plus the fill-ins is chordal for any order.
Conversely, a graph is chordal exactly when some order eliminates every node without adding an edge, a
*perfect elimination order* (Fulkerson and Gross, 1965; Rose, 1970); Rose, Tarjan and Lueker (1976)
give efficient algorithms for elimination orderings. Each step also yields a candidate clique: the node
and its neighbours when it is removed. The **elimination order** decides everything that follows.

A node is **simplicial** if its neighbours are already pairwise connected; removing it adds no fill-in,
so good algorithms remove such nodes first. For the others the choice matters, and the best choice is
hard to find: minimum fill-in is NP-complete (Yannakakis, 1981), and so is deciding whether the
*treewidth* is at most k, that is, whether a triangulation exists whose cliques have at most k + 1 nodes
(Arnborg, Corneil and Proskurowski, 1987). Implementations use greedy heuristics:

| Heuristic | Eliminate next the node that… |
|---|---|
| min-fill | adds the fewest fill-in edges |
| min-size (min-degree) | has the fewest neighbours |
| **min-weight** | creates the smallest clique table: the product of the state counts of the node and its neighbours |

Min-weight targets what costs time and memory, the table sizes; UnBBayes uses it. Kjærulff (1990)
studies heuristics of this kind.

### 3. Find the cliques

A **clique** is a maximal set of pairwise connected nodes of the triangulated graph. Each candidate from
elimination is a maximal clique or a subset of one, so we keep the candidates not contained in another.

### 4. Build the junction tree

Connect the cliques into a tree with the **running intersection property** (RIP): for every variable,
the cliques that contain it form a connected subtree. On each edge sits a **separator**, S = Cᵢ ∩ Cⱼ.
RIP is what makes local messages enough: whatever one clique learns about a variable reaches every
other clique that holds it.

Two classic constructions:

- **Maximum-weight spanning tree** of the clique graph, with |Cᵢ ∩ Cⱼ| as weights; for a chordal
  graph every such tree has RIP (Jensen and Jensen, 1994).
- **From the elimination order.** Number the cliques backwards along the elimination order, and connect
  each clique Cₖ to an earlier clique that contains Cₖ ∩ (C₁ ∪ … ∪ Cₖ₋₁) (Lauritzen and Spiegelhalter,
  1988; Tarjan and Yannakakis, 1984). UnBBayes does this.

### 5. Initialise

Give each clique a table of ones, multiply each CPT into one clique that holds its whole family, and
give each separator a table of ones. Then the joint is

```text
P(U) = ∏_C φ_C / ∏_S φ_S        (U = all variables)
```

This **invariant** holds after every operation of propagation.

### 6. Enter evidence

A **hard finding** X = x multiplies a table containing X by an indicator (1 where X = x, 0 elsewhere); a
**negative finding** X ≠ x by the opposite indicator; a **likelihood finding** by λ(X). The product of
tables then equals P(U, e), whose sum is P(e).

Likelihood evidence is often entered as **virtual evidence** (Pearl, 1988): a new binary child V of X
with P(V = v | X = x) ∝ λ(x), and the hard finding V = v. *Soft evidence*, where the user gives the
wanted posterior, is turned into a likelihood first by dividing the wanted distribution by the current
one (Chan and Darwiche, 2005, explain the difference).

### 7. Pass messages: collect and distribute

Pick a root. **Collect** sends messages towards the root, leaves first; **distribute** sends them back.
Afterwards the tree is *calibrated*: each clique table is proportional to P(C, e) and each separator to
P(S, e).

**Hugin** (Jensen, Lauritzen and Olesen, 1990). The separator keeps a table; a message from Cⱼ to Cᵢ
over S, called **absorption**, is

```text
φ_S*  = Σ_{Cⱼ \ S} φ_Cⱼ        (marginalise the sender onto the separator)
φ_Cᵢ ← φ_Cᵢ · φ_S* / φ_S       (multiply the receiver by new / old)
φ_S  ← φ_S*                    (store the new separator table)
```

It keeps the invariant. In a correct Hugin run, a zero in the old separator always meets a zero in the
new one, and the textbooks define 0/0 = 0.

**Shafer–Shenoy** (Shafer and Shenoy, 1990). No separator tables and no division: each edge carries two
messages, one per direction, built from the sender's original potential and the messages from its other
neighbours. Retraction is easy, at the cost of more multiplications. Lepar and Shenoy (1998) compare
the architectures.

### 8. Read the answers

After collect the root sums to P(e) (or, if cliques are normalised on the way, P(e) is the product of
the constants). After distribute, P(X | e) is the normalised sum of any table that contains X.

### Correctness and cost

Every absorption keeps the invariant, and a calibrated tree with RIP has correct marginals in every
clique (Jensen and Nielsen, 2007, ch. 4). A clique over variables with k₁, …, kₘ states has k₁·…·kₘ
cells, and one propagation does a constant amount of work per cell of every clique and separator. So the
cost is linear in the total table size and exponential in the largest clique: with binary variables,
2^(w+1) cells, where w is the width of the triangulation found, never less than the treewidth.

## A worked example

The Asia network ("chest clinic") was introduced by Lauritzen and Spiegelhalter (1988). The UnBBayes copy is
[`examples/bn/net/asia.net`](../../../examples/bn/net/asia.net). All eight variables have the states
`yes` and `no`.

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

```mermaid
graph TD
    A[A: visit to Asia] --> T[T: tuberculosis]
    S[S: smoker] --> L[L: lung cancer]
    S --> B[B: bronchitis]
    T --> E[E: T or L]
    L --> E
    E --> X[X: positive X-ray]
    E --> D[D: dyspnoea]
    B --> D
```

The question: **a patient's X-ray is positive (X = yes). How likely are tuberculosis, lung cancer and
bronchitis?**

### Step 1: the moral graph

Two nodes have more than one parent: E (parents T and L) and D (parents B and E). Moralisation adds the
edges **T–L** and **B–E**. The probe reports exactly these two
(`undirected edges added (moral + fill-in): B-E T-L L-B`; the third one, L–B, is the fill-in of the
next step).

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
    T ===|moral| L
    B ===|moral| E
```

### Step 2: triangulation

The moral graph has one chordless cycle of length four: **S–L–E–B–S**. (T–L–E is a triangle thanks to the
moral edge, and B–E–D too.) So one fill-in, L–B or S–E, is needed.

This is the elimination UnBBayes performs. The order is the probe's output
(`elimination order: {A,D,X,T,E,L,S,B}`); the reasons in the last column come from reading the code
([below](#2-triangulation-simplicial-nodes-then-minimum-weight)).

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
    L -.-|fill-in| B
```

### Step 3: the cliques

Candidates {B, S} and {B} are inside {B, L, S}, so they are dropped. Six cliques remain, each with a
table of 2³ = 8 or 2² = 4 cells, **40 cells in all**, against 256 for the full joint.

### Step 4: the junction tree

Text mode writes the structure with `-json` (the full output is in
[Appendix B](#b-the-json-structure-of-asia)). It names the cliques C0 to C5 and a separator `Ci_Cj`
between clique `Ci` (the parent, nearer the root) and `Cj`. The root is C0 = {B, L, S}; the boxes show
which CPTs each clique received (the probe's `CPTs=` output):

```mermaid
graph TD
    C0["C0: B, L, S<br/>CPTs of S, B, L"]
    C1["C1: B, E, L<br/>no CPT"]
    C2["C2: E, L, T<br/>CPT of E"]
    C3["C3: E, X<br/>CPT of X"]
    C4["C4: B, D, E<br/>CPT of D"]
    C5["C5: A, T<br/>CPTs of A, T"]
    C0 ---|"B, L"| C1
    C1 ---|"E, L"| C2
    C1 ---|"E"| C3
    C1 ---|"B, E"| C4
    C2 ---|"T"| C5
```

Check RIP for one variable: E is in C1, C2, C3 and C4, all connected through C1. The probe checks every
variable (`running intersection property violated by 0 node(s)`). C1 gets no CPT: it exists only
because of the fill-in edge.

### Step 5: initialisation and the calibrated prior

Each clique starts as the product of its CPTs, for example φ_C3 = P(X | E) and φ_C1 = 1. Then UnBBayes
runs one collect and one distribute without evidence, so each table holds the prior marginal of its
variables. Two of them, from the probe (first variable fastest, see
[below](#potential-tables-layout-marginalisation-and-division-by-zero)):

| Table | Cells (yes/no, first variable fastest) | By hand |
|---|---|---|
| separator {E} | 0.06482801, 0.935172 | P(E = yes) = 1 − P(T = no)·P(L = no) = 1 − 0.9896·0.945 = 0.064828 |
| clique {E, X} | 0.06353145, 0.046758603, 0.0012965602, 0.8884134 | P(E = yes, X = yes) = 0.064828·0.98 = 0.06353144; P(E = no, X = yes) = 0.935172·0.05 = 0.0467586; … |

T and L are independent a priori (their only common descendant is E), so P(T = no, L = no) is the
product of P(T = no) = 1 − (0.01·0.05 + 0.99·0.01) = 0.9896 and P(L = no) = 1 − (0.5·0.1 + 0.5·0.01) =
0.945.

### Step 6: evidence X = yes

X is in one clique only, C3, and the probe confirms the finding goes there
(`finding on X is multiplied into clique {E,X}`). The two cells with X = no become 0:

```text
φ_C3 = (0.06353144, 0.0467586, 0, 0)       sum = 0.11029004 = P(X = yes)
```

### Step 7: collect and distribute

**Collect.** UnBBayes visits the tree depth-first from the root. First C5 sends to C2, then C2 sends to
C1; no evidence is below them, so both ratios are all ones. Then C3, a leaf, is normalised: it is divided
by its sum, 0.11029004. That constant is P(e). UnBBayes keeps it, and the probe prints it in single
precision as `product of normalisation constants (P(e) for hard findings) = 0.11029002`. Then C1 absorbs
from C3 over the separator {E}:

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

**Distribute.** The root sends back over {B, L}, then C1 sends to C2, C3 and C4, then C2 to C5. For
example, C2 = {E, L, T} receives over {E, L}: the new separator is (0.488711, 0, 0.087328, 0.423960)
(E fastest, then L) and the old one (0.055, 0, 0.009828, 0.935172), so every E = yes cell of C2 is
again multiplied by 8.885662 and every E = no cell by 0.453350. The cell with E = no and L = yes is
0/0, which is set to 0.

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

The entry point is
[`JunctionTreeAlgorithm.run()`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java):

```java
this.verifyConsistency(getNet());   // cycles, CPTs that do not sum to 1, decision order
this.moralize(getNet());
List<INode> nodeEliminationOrder = this.triangulate(getNet());
IJunctionTree junctionTree = this.buildJunctionTree(getNet(), nodeEliminationOrder);
```

`buildJunctionTree` calls, in order, `cliques`, `strongTreeMethod`, `sortCliqueNodes`,
`addVariablesToCliqueAndSeparatorTables`, `associateCliques` and `JunctionTree.initBeliefs()`.
`propagate()` handles evidence. The classes live in
[`unbbayes.prs.bn`](../../../src/main/java/unbbayes/prs/bn/), with
[`TreeVariable`](../../../src/main/java/unbbayes/prs/bn/TreeVariable.java) and
[`SingleEntityNetwork`](../../../src/main/java/unbbayes/prs/bn/SingleEntityNetwork.java) for evidence.

### 1. Moralisation

`moralize` does not change the network's arcs. It fills `net.getMarkovArcs()` with one undirected edge
per unmarried pair of parents of each non-decision node, and `makeAdjacents` builds the adjacency lists,
the working graph of the next steps, from those edges plus the original arcs. Parents of a decision node
are not married, as the theory for influence diagrams requires (Jensen, Jensen and Dittmer, 1994).

### 2. Triangulation: simplicial nodes, then minimum weight

`triangulate` skips utility nodes and holds back decision nodes and their parents, which are eliminated
last, in reverse decision order. It then calls `minimumWeightElimination` until it returns false. Each
call:

1. **Removes simplicial nodes.** It scans the remaining nodes from the end of the list to the start
   and removes every node for which `isNeedingMoreArc` is false (neighbours pairwise adjacent; fewer
   than two neighbours counts too), repeating the scan until a pass removes nothing.
2. **Removes one minimum-weight node.** `getMinWeightNode` computes, for each remaining node,

    ```java
    p = Math.log(auxNode.getStatesSize());
    for (... v : auxNode.getAdjacents()) p += Math.log(v.getStatesSize());
    ```

    the log of the table size the elimination would create, and keeps the smallest with a strict
    `p < pmin`, scanning from the end of the list. `addChordAndEliminateNode` adds the fill-ins and
    removes the node.

So ties go to the node that comes **last in the network's node list**: in Asia, E wins the four-way tie
only because it is the last node of `asia.net`. With another node order the fill-in could be S–E: the
cliques would change, the probabilities would not. One caveat: weights are compared as sums of
logarithms, so two equal products (say 2·6 and 3·4) can compare unequal by rounding, and then the list
order does not decide. Comparing integer products would be exact.

[`EqualWeightHeuristicsJunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/EqualWeightHeuristicsJunctionTreeAlgorithm.java)
overrides only `getMinWeightNode`, to prefer nodes whose neighbours have similar numbers of states. On
Asia it builds the same six cliques.

### 3. Cliques

`cliques` follows the theory: for each node, {node} ∪ {neighbours eliminated later} in the triangulated
graph, sorted by size, keeping those not contained in a larger one.

### 4. The tree: `strongTreeMethod`

This is the elimination-order construction of [theory step 4](#4-build-the-junction-tree). `alpha` is
the reverse elimination order; `getCliqueIndexFromAlphaOrder` gives each clique an index, and the
cliques are sorted by it; the first one is the **root**. For each later clique i, `inter` = clique i ∩
(union of the earlier cliques), and the first earlier clique that contains `inter` becomes its parent
through `new Separator(parent, clique_i)`, whose constructor also sets the parent and child links. The
name refers to the *strong* junction trees that influence diagrams need (Jensen, Jensen and Dittmer,
1994).

Parts of a disconnected network get an empty `inter`, so they hang from the root through *empty
separators*, which propagation skips. The probe found no RIP violation on any of the 29 `.net` files in
`examples/bn/net/` and `src/test/resources/`.

`sortCliqueNodes` then sorts the variables of every clique and separator **by name** for Bayesian
networks (by elimination order for influence diagrams). That is why the JSON lists `["B","L","S"]`.

### 5. CPT assignment and initialisation

`associateCliques` does two things. Each CPT goes to the smallest clique (by table size) that contains
the node and its parents; in Asia the root gets P(S), P(B | S) and P(L | S). And each node gets one
`associatedClique`: the **smallest separator** containing it, or else the smallest clique. That table is
where its marginal is read and where its findings are entered.

`JunctionTree.initBeliefs()` multiplies the CPTs into tables of ones, sets separators to 1, and calls
`initConsistency()`, a collect and distribute with **no evidence**. Unlike the textbook, UnBBayes thus
stores a *calibrated* prior, and `copyTableData()` saves it, so that a reset only copies arrays back.

### Potential tables: layout, marginalisation and division by zero

[`PotentialTable`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java) stores the cells in one
`float` array, with the **first variable varying fastest** (`computeFactors`). A CPT has the child as
variable 0. The Asia tables above follow this layout: {E, X} is (E=y X=y, E=n X=y, E=y X=n, E=n X=n).

- `opTab` multiplies by a table over a subset of the variables, walking both with their strides, so
  the variable orders may differ.
- `directOpTab` works cell by cell and assumes both tables list the same variables in the same order.
- `ProbabilisticTable.removeVariable` marginalises in place (`PotentialTable.sum`, recursive).
- `PotentialTable.normalize` divides by the sum unless it is within 0.00005 of 1, and returns the sum.

**Division by zero.** `directOpTab(…, DIVISION_OPERATOR)` sets the result to 0 whenever the divisor is 0,
**whatever the numerator: x/0 = 0 for every x**. This is broader than the textbook's 0/0 = 0, and the
code depends on it: findings entered into separators (below) produce non-zero/0 divisions, and the 0 is
what applies the finding. Changing the rule to 0/0 only, or letting it produce infinities, would break
every finding on a node whose table is a separator.

Everything is single precision, which is why the runs print 0.009999999 for 0.01, and P(e) = 0.11029002
where the enumeration gives 0.11029004.

### 6. Evidence

`TreeVariable.addFinding(state)` records a finding by setting the node's marginal to the indicator. At
propagation time, `SingleEntityNetwork.updateEvidences()` calls `TreeVariable.updateEvidences()`, which
multiplies the node's `associatedClique` table by that vector (`PotentialTable.updateEvidences`).

**Findings into separators.** In Asia, findings on E, T, B and L go into separators. Multiplying a
separator by λ divides the represented joint by λ, since separators are in the denominator of the
invariant. For a **0/1 vector** this still works, because of the x/0 = 0 rule: in the next absorption
across the separator, cells where λ = 0 divide by 0 and become 0 in the receiving clique, and cells where
λ = 1 are unchanged, so the receiver ends up multiplied by λ; the other side gets it on the way back.
Appendix C checks this numerically. **For any other vector the effect is 1/λ**, which is wrong.

**Likelihood evidence: virtual nodes.** `TreeVariable.addLikeliHood(float[])` records a likelihood.
Before each propagation, `DEFAULT_INFERENCE_ALGORITHM_LISTENER.onBeforePropagate` calls
`addVirtualNode`, which adds a two-state child with CPT column (λᵢ, 1 − λᵢ) for parent state i, gives it
a hard finding on its first state, and hangs a clique {virtual node, parents} below the smallest clique
that holds the parents (`createCliqueAndSeparatorForVirtualNode`), without recompiling. This is Pearl's
virtual evidence. Scaling λ does not change the posteriors (the probe gives the same marginals for
λ = (0.8, 0.2) and (4, 1)). The default
[`LikelihoodExtractor`](../../../src/main/java/unbbayes/prs/bn/LikelihoodExtractor.java) uses λ as given;
with **Use soft evidence instead of likelihood evidence**,
[`JeffreyRuleLikelihoodExtractor`](../../../src/main/java/unbbayes/prs/bn/JeffreyRuleLikelihoodExtractor.java)
divides the wanted posterior by the current marginal.

**The fallback path.** If `addVirtualNode` throws, `onBeforePropagate` catches the exception and falls
back to the old routine: it gives the node a finding and then sets its marginal to λ
(`setMarginalProbabilities`), so `updateEvidences` multiplies λ itself into the node's associated table.
`addVirtualNode` always throws for influence diagrams, and throws when no clique contains the node and
all its conditioning nodes. When the associated table is a separator, the fallback applies **1/λ**. A run
that forces the fallback on Asia with λ = (0.8, 0.2) on E gives P(E = yes) = 0.017035272, the
enumeration's answer for λ = (1.25, 5), instead of 0.21709125 (enumeration 0.2170912). This is
[#814](https://github.com/UnBBayes/unbbayes/issues/814).

**Every propagation starts from the prior.** `onBeforePropagate` stores the current findings, calls
`reset()` (which restores the calibrated prior and removes virtual nodes), enters all findings again,
and runs a full collect and distribute. Retracting or changing a finding is therefore simple, at the
price of a full propagation every time.

### 7. Collect and distribute: Hugin absorption

[`JunctionTree.consistency()`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java) calls
`collectEvidence(root)` then `distributeEvidences(root)`, both recursive over `Clique.getChildren()`.
Collect absorbs each child after collecting it, then normalises the clique and multiplies the constant
into `totalEstimatedProb`; distribute absorbs into each child, then recurses. `absorb(clique1, clique2)`
moves information from `clique2` to `clique1`; shortened:

```java
dummyTable = clique2.getProbabilityFunction().getTemporaryClone();
for (Node nodeToRemove : nodesInClique2NotInSeparator) dummyTable.removeVariable(nodeToRemove);
PotentialTable originalSeparatorTable = sepTab.getTemporaryClone();          // old separator
System.arraycopy(dummyTable.getValues(), 0, sepTab.getValues(), 0, sepTab.tableSize()); // new
dummyTable.directOpTab(originalSeparatorTable, PotentialTable.DIVISION_OPERATOR);      // new / old
clique1.getProbabilityFunction().opTab(dummyTable, PotentialTable.PRODUCT_OPERATOR);
```

That is the Hugin update, line for line. There is one message per edge and direction, applied in place,
so it is not Shafer–Shenoy.

The `System.arraycopy` and the cell-by-cell division assume that the summed clique table and the
separator list their variables in the same order. With `JunctionTree.isUsingSafeOrdering()` set to
`true`, the default, the code relies on `sortCliqueNodes` for that. With `false`, it compares the orders
and, when they differ, fills the separator with 1 and multiplies by the summed table with `directOpTab`;
but `directOpTab` is also cell by cell, so neither that product nor the division that follows reorders
anything ([#815](https://github.com/UnBBayes/unbbayes/issues/815)).

Normalising every clique during collect keeps numbers from underflowing, and the product of the constants
is P(e): `JunctionTree.getN()`, shown in the editor's status bar as the probability of the evidence
(`SingleEntityNetwork.PET()`). Influence diagrams use a subclass,
[`JunctionTreeID`](../../../src/main/java/unbbayes/prs/id/JunctionTreeID.java); see
[Appendix D](#d-influence-diagrams).

### 8. Marginals

`ProbabilisticNode.marginal()` copies the node's `associatedClique` table, sums out every other
variable and reads the cells; the smallest table that holds the node is the cheapest to sum.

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

Other algorithms built on the junction tree (second-order networks, incremental compilation, MAP/MPE,
noisy-MAX) are listed on [Inference and learning algorithms](../../reference/algorithms.md).

## Known issues in the code

Found while writing this note. "Run" means reproduced; "reading" means seen in the code only.

| Severity | Issue | How found | Issue |
|---|---|---|---|
| High | The likelihood fallback in `onBeforePropagate` multiplies λ into a separator, which applies 1/λ: wrong posteriors (always on the path for influence diagrams) | run | [#814](https://github.com/UnBBayes/unbbayes/issues/814) |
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
   of collect and distribute, and check that C1 and C3 end with E = no cells at 0. *Hint:* the step
   that matters is `directOpTab(…, DIVISION_OPERATOR)` with a zero divisor and a non-zero numerator.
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
  k-tree. *SIAM Journal on Algebraic and Discrete Methods*, 8(2), 277–284.
- Chan, H. and Darwiche, A. (2005). On the revision of probabilistic beliefs using uncertain evidence.
  *Artificial Intelligence*, 163(1), 67–90.
- Cooper, G. F. (1990). The computational complexity of probabilistic inference using Bayesian belief
  networks. *Artificial Intelligence*, 42(2–3), 393–405.
- Fulkerson, D. R. and Gross, O. A. (1965). Incidence matrices and interval graphs. *Pacific Journal of
  Mathematics*, 15(3), 835–855.
- Jensen, F., Jensen, F. V. and Dittmer, S. L. (1994). From influence diagrams to junction trees. In
  *Proceedings of the 10th Conference on Uncertainty in Artificial Intelligence (UAI)*, 367–373.
- Jensen, F. V. and Jensen, F. (1994). Optimal junction trees. In *Proceedings of the 10th Conference
  on Uncertainty in Artificial Intelligence (UAI)*.
- Jensen, F. V., Lauritzen, S. L. and Olesen, K. G. (1990). Bayesian updating in causal probabilistic
  networks by local computations. *Computational Statistics Quarterly*, 4, 269–282.
- Jensen, F. V., Olesen, K. G. and Andersen, S. K. (1990). An algebra of Bayesian belief universes for
  knowledge-based systems. *Networks*, 20(5), 637–659.
- Jensen, F. V. and Nielsen, T. D. (2007). *Bayesian Networks and Decision Graphs*, 2nd edition.
  Springer.
- Kjærulff, U. (1990). *Triangulation of graphs: algorithms giving small total state space*. Technical
  report R-90-09, Department of Mathematics and Computer Science, Aalborg University.
- Koller, D. and Friedman, N. (2009). *Probabilistic Graphical Models: Principles and Techniques*. MIT
  Press.
- Lauritzen, S. L. and Spiegelhalter, D. J. (1988). Local computations with probabilities on graphical
  structures and their application to expert systems. *Journal of the Royal Statistical Society,
  Series B*, 50(2), 157–194.
- Lepar, V. and Shenoy, P. P. (1998). A comparison of Lauritzen–Spiegelhalter, Hugin, and Shenoy–Shafer
  architectures for computing marginals of probability distributions. In *Proceedings of the 14th
  Conference on Uncertainty in Artificial Intelligence (UAI)*, 328–337.
- Pearl, J. (1988). *Probabilistic Reasoning in Intelligent Systems: Networks of Plausible Inference*.
  Morgan Kaufmann.
- Rose, D. J. (1970). Triangulated graphs and the elimination process. *Journal of Mathematical
  Analysis and Applications*, 32(3), 597–609.
- Rose, D. J., Tarjan, R. E. and Lueker, G. S. (1976). Algorithmic aspects of vertex elimination on
  graphs. *SIAM Journal on Computing*, 5(2), 266–283.
- Shafer, G. R. and Shenoy, P. P. (1990). Probability propagation. *Annals of Mathematics and Artificial
  Intelligence*, 2, 327–351.
- Tarjan, R. E. and Yannakakis, M. (1984). Simple linear-time algorithms to test chordality of graphs,
  test acyclicity of hypergraphs, and selectively reduce acyclic hypergraphs. *SIAM Journal on
  Computing*, 13(3), 566–579.
- Yannakakis, M. (1981). Computing the minimum fill-in is NP-complete. *SIAM Journal on Algebraic and
  Discrete Methods*, 2(1), 77–79.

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
each configuration of the decisions. Virtual nodes are not supported, so likelihood evidence always takes
the fallback path of [#814](https://github.com/UnBBayes/unbbayes/issues/814).

### E. Memory per cell

From reading the code, not measured: each `PotentialTable` holds a `float` array and a same-size backup
(`dataCopy`, for reset), and each clique and separator has a probability table and a utility table. So a
cell costs about 4 × 4 = 16 bytes, half of it for utilities a Bayesian network never uses. For Pathfinder,
(178,741 + 28,960) × 16 ≈ 3.3 MB; for a clique of 30 binary variables, 16 GB.
