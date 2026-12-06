# The junction tree, from theory to code

**Status:** Draft — **Issue:** [#805](https://github.com/UnBBayes/unbbayes/issues/805) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-06 —
**Code:** [`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java),
[`JunctionTree`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java),
[`Clique`](../../../src/main/java/unbbayes/prs/bn/Clique.java),
[`Separator`](../../../src/main/java/unbbayes/prs/bn/Separator.java),
[`PotentialTable`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java),
[`ProbabilisticTable`](../../../src/main/java/unbbayes/prs/bn/ProbabilisticTable.java)

## Summary

The junction tree algorithm computes exact posterior marginals, P(X | e), for every variable X of a
Bayesian network at once. It works in two phases. **Compilation** turns the network into a tree of
*cliques* (groups of variables), once per network. **Propagation** passes messages along that tree,
once per set of evidence. Two passes over the tree, *collect* and *distribute*, are enough to make every
clique table agree with the evidence.

The cost is exponential in the size of the largest clique and linear in everything else. For networks
whose cliques stay small, which covers most hand-built networks, it is the method of choice: exact
and fast. For networks with large cliques it runs out of memory, and approximate methods take over.

In UnBBayes it is the default algorithm: **Compile** and **Propagate** in the editor, and text mode
without `-a`, all run
[`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java). It
uses the **Hugin** architecture: separators store tables, and messages divide by the old separator
table. This note explains the method, works it on the Asia network with numbers from a real run, then
follows each step into the code.

!!! info "How the numbers in this note were produced"
    Every number below comes from one of three runs on a build of the branch of
    [#805](https://github.com/UnBBayes/unbbayes/issues/805) (UnBBayes 4.38.64-SNAPSHOT, Temurin 21,
    macOS), and the hand calculations agree with them to 6 or 7 digits:

    1. **Text mode**, the way a user runs UnBBayes ([commands](#run-it-yourself)).
    2. **[`JunctionTreeProbe.java`](junction-tree/JunctionTreeProbe.java)**, a small program written
       for this note. It runs `JunctionTreeAlgorithm` and prints what the compilation built: the
       elimination order, the fill-in edges, the cliques, the tables. It changes nothing in the
       algorithm.
    3. **[`asia_enumeration.py`](junction-tree/asia_enumeration.py)**, which sums the full joint
       distribution of Asia (256 rows) in Python, without any UnBBayes code, as an independent check.

## The problem

A Bayesian network over variables X₁, …, Xₙ is a directed acyclic graph with one conditional
probability table (CPT) per node, P(Xᵢ | pa(Xᵢ)), where pa(Xᵢ) are the parents of Xᵢ. The joint
distribution is the product of the CPTs:

```text
P(X₁, …, Xₙ) = ∏ᵢ P(Xᵢ | pa(Xᵢ))
```

**Evidence** e is what we observe. A *hard finding* fixes a variable to one state ("the X-ray is
positive"). A *likelihood finding* (also called virtual evidence) gives a weight λ(x) to each state x of
a variable, as when a test is uncertain. We want, for every variable X:

```text
P(X | e) = P(X, e) / P(e)
```

Computing one marginal by summing the joint is easy to write and hopeless to run: the joint of n binary
variables has 2ⁿ cells. The junction tree avoids building the joint. It splits the product of CPTs into
overlapping pieces (the cliques) that are small, and gets every marginal by local sums and products
over those pieces.

Exact inference in general Bayesian networks is NP-hard (Cooper, 1990), so no method is fast on every
network. The junction tree makes the cost depend on one structural number, the size of the largest
clique, which for many real networks is small.

Notation used below: a *potential* φ(V) is a table with one non-negative number per configuration of
the variables V (a CPT is one). Multiplying two potentials multiplies matching cells; *marginalising*
φ(V) onto W ⊂ V sums out the variables in V \ W. A *clique* C is a set of variables; φ_C is its table.

## The theory

Compilation has four steps (moralise, triangulate, find the cliques, connect them into a tree), and
propagation has three (initialise, enter evidence, collect and distribute). The method is due to
Lauritzen and Spiegelhalter (1988). The variant that UnBBayes implements, with separator tables and
division, is due to Jensen, Lauritzen and Olesen (1990) and is the one in the Hugin tool. Jensen and
Nielsen (2007, ch. 4) and Koller and Friedman (2009, ch. 9–10) give the proofs; this section gives the
ideas.

### 1. Moralise

Each CPT P(Xᵢ | pa(Xᵢ)) involves Xᵢ and its parents together, so they must end up together in some
clique. The **moral graph** makes that a graph property: connect ("marry") every pair of parents of a
common child, then drop the arrow directions. A set of nodes that is a family in the network is now
fully connected in the moral graph.

### 2. Triangulate

A graph is **triangulated** (or **chordal**) if every cycle of four or more nodes has a *chord*, an edge
between two nodes that are not neighbours on the cycle. The moral graph usually is not. We add
**fill-in** edges until it is.

Why chordal? Because exactly the chordal graphs have a junction tree of their cliques: a tree whose nodes
are the maximal cliques and that has the running intersection property (step 4). In a graph with a
chordless cycle A–B–C–D–A, no tree of cliques can keep the information about A and C consistent: the
cycle lets information go round the loop, and a tree has no loops. The fill-in edge A–C (or B–D)
breaks the cycle into triangles. See Jensen and Nielsen (2007, ch. 4) for the theorem.

The standard way to triangulate is **node elimination**. Pick a node, connect all its remaining
neighbours to each other (these are the fill-ins), and remove the node. Repeat until the graph is empty.
The original graph plus all fill-ins is chordal, whatever the order. Conversely, a graph is chordal
exactly when some order eliminates all its nodes without adding any edge, a *perfect elimination order*
(Rose, Tarjan and Lueker, 1976). Each elimination step also creates a candidate clique: the node and its neighbours at
the time it is removed. The **elimination order** decides everything that follows: different orders give
different fill-ins and different cliques.

Some nodes are free to eliminate. A node is **simplicial** if its neighbours are already pairwise
connected; removing it adds no fill-in. A good algorithm removes simplicial nodes first.

For the others, the choice matters, and finding the best order is hard. Deciding whether a graph can be
triangulated with at most k fill-in edges is NP-complete (Yannakakis, 1981). Deciding whether it can be
triangulated so that no clique has more than k + 1 nodes, that is, whether its *treewidth* is at most k,
is NP-complete too (Arnborg, Corneil and Proskurowski, 1987). So implementations use greedy heuristics.
Common ones:

| Heuristic | Eliminate next the node that… |
|---|---|
| min-fill | adds the fewest fill-in edges |
| min-size (min-degree) | has the fewest neighbours |
| **min-weight** | creates the smallest clique table: the product of the numbers of states of the node and its neighbours |

Min-weight targets what actually costs time and memory, the table sizes, and it is the heuristic UnBBayes
uses. Kjærulff (1990) studies heuristics of this kind and their effect on the total table size (we cite
the report from its title and have not checked its exact definitions).

### 3. Find the cliques

A **clique** here means a maximal set of pairwise connected nodes in the triangulated graph. With
elimination, the cliques come for free: each candidate clique from step 2 is either a maximal clique
or a subset of one, so we keep the candidates that are not contained in another candidate.

### 4. Build the junction tree

Connect the cliques into a tree with the **running intersection property** (RIP): for any two cliques
Cᵢ and Cⱼ, every clique on the path between them contains Cᵢ ∩ Cⱼ. Put differently: for every variable,
the cliques that contain it form a connected subtree. Such a tree is a **junction tree**. On each edge
sits a **separator**, S = Cᵢ ∩ Cⱼ.

RIP is what makes local messages enough. If a variable appears in two cliques, it appears in every
clique between them, so whatever one clique learns about it reaches the other.

Two classic ways to build the tree:

- **Maximum-weight spanning tree.** Join cliques by the edge whose separator has the most variables,
  as in Kruskal's algorithm. Any maximum spanning tree of the "clique graph" (weights = |Cᵢ ∩ Cⱼ|) has
  RIP when the graph is chordal (Jensen and Nielsen, 2007, ch. 4).
- **From the elimination order.** Number the cliques by the elimination order (the clique of the node
  eliminated last first, and so on). Then connect each clique Cₖ to any earlier clique that contains
  Cₖ ∩ (C₁ ∪ … ∪ Cₖ₋₁). An order with this property is a *running intersection ordering* (Lauritzen and
  Spiegelhalter, 1988; Tarjan and Yannakakis, 1984). UnBBayes does this.

### 5. Initialise the potentials

Give each clique a table of ones. Assign each CPT to one clique that contains its whole family (one
exists, thanks to moralisation) and multiply it into that clique's table. Give each separator a table
of ones. Now the product of all clique tables, divided by the product of all separator tables, is the
joint distribution:

```text
P(U) = ∏_C φ_C / ∏_S φ_S        (U = all variables)
```

This identity is the *invariant*. Every operation in propagation keeps it true.

### 6. Enter evidence

A **hard finding** X = x multiplies a table that contains X by an indicator: 1 for the cells where X = x,
0 elsewhere. A **negative finding** (X ≠ x) is the opposite indicator. A **likelihood finding** λ
multiplies by λ(X). After this, the invariant says the product of tables equals P(U, e), the joint
with the evidence, which is no longer normalised: its sum is P(e).

Likelihood evidence is often entered as **virtual evidence** (Pearl, 1988): add a new
binary child V of X with P(V = v | X = x) ∝ λ(x), and enter the hard finding V = v. *Soft evidence*,
where the user gives the posterior they want ("P(X = yes) should be 0.7"), is a different thing; it is
turned into a likelihood first, by dividing the wanted distribution by the current one. Chan and
Darwiche (2005) explain the difference.

### 7. Pass messages: collect and distribute

Pick a root clique. **Collect** sends a message from each clique towards the root, leaves first.
**Distribute** sends messages from the root back to the leaves. When both are done, the tree is
*calibrated*: every clique table is proportional to P(C, e), and every separator to P(S, e). The
marginal of any variable is then a sum over the smallest table that contains it, followed by
normalisation.

There are two main ways to pass a message from clique Cⱼ to clique Cᵢ over separator S:

**Hugin** (Jensen, Lauritzen and Olesen, 1990). The separator keeps a table φ_S. The message is a
ratio:

```text
φ_S*  = Σ_{Cⱼ \ S} φ_Cⱼ        (marginalise the sender onto the separator)
φ_Cᵢ ← φ_Cᵢ · φ_S* / φ_S       (multiply the receiver by new / old)
φ_S  ← φ_S*                    (store the new separator table)
```

The invariant holds: the receiver is multiplied by φ_S*/φ_S, and the separator by the same ratio. This
operation is called **absorption** (Cᵢ absorbs from Cⱼ). Divisions with 0 in the denominator have 0 in
the numerator too, and 0/0 is taken to be 0.

**Shafer–Shenoy** (Shafer and Shenoy, 1990). No separator tables and no division. Each edge has two
messages, one per direction. The message from Cⱼ to Cᵢ is the sum, over Cⱼ \ S, of Cⱼ's original
potential times the messages Cⱼ received from all its other neighbours. It keeps the original tables
unchanged, so retracting evidence is easy, but it does more multiplications per message. Lepar and Shenoy
(1998) compare the two architectures and Lauritzen–Spiegelhalter's original.

UnBBayes uses Hugin; [From theory to code](#7-collect-and-distribute-hugin-absorption) shows it in the
code.

### 8. Read the answers

After collect, the root's table sums to P(e). (Implementations often normalise during collect, as
UnBBayes does; then P(e) is the product of the normalising constants.) After distribute, for any X,
P(X | e) is the normalised sum of any clique or separator table that contains X.

### Correctness and cost

Correctness rests on two facts: the invariant (every absorption keeps it), and RIP (a calibrated tree
with RIP has the correct marginals in every clique). Jensen and Nielsen (2007, ch. 4) prove both.

Cost: a clique C with variables of k₁, …, kₘ states has a table of k₁·k₂·…·kₘ cells. Each absorption
touches the sender's and receiver's tables a constant number of times, and each edge carries two messages
per propagation. So one propagation costs O(Σ_C |φ_C|), linear in the total table size, which is
exponential in the size of the largest clique. With all variables binary, the largest table has
2^(w+1) cells, where w is the treewidth of the triangulation the heuristic found; the true treewidth of
the moral graph is a lower bound for w.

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

After step 4 the remaining graph is the 4-cycle S–L–E–B plus nothing else, so every node has two
non-adjacent neighbours and every choice costs one fill-in edge and a table of 8 cells. The heuristic
cannot do better or worse here; it only breaks the tie.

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

Text mode writes the structure with `-json` ([commands](#run-it-yourself)). The run gave:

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

(Line breaks added; the file is one line.) A separator `Ci_Cj` joins clique `Ci` (the parent, nearer the
root) and `Cj`. The root is C0 = {B, L, S}:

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

Check RIP for one variable: E is in C1, C2, C3 and C4, which are connected through C1. L is in C0, C1,
C2, connected along C0–C1–C2. The probe checks every variable
(`running intersection property violated by 0 node(s)`).

The CPT assignment in the boxes is the probe's `CPTs=` output. Note that C1 gets no CPT: it exists only
because of the fill-in edge.

### Step 5: initialisation and the calibrated prior

Each clique starts as the product of its CPTs, for example φ_C3 = P(X | E) and φ_C1 = 1. Then UnBBayes
runs one collect and one distribute without evidence. After that, each table is the prior marginal of
its variables. Two of them, from the probe (tables list their first variable fastest, see
[below](#potential-tables-layout-marginalisation-and-the-00-rule)):

| Table | Cells (yes/no, first variable fastest) | By hand |
|---|---|---|
| separator {E} | 0.06482801, 0.935172 | P(E = yes) = 1 − P(T = no)·P(L = no) = 1 − 0.9896·0.945 = 0.064828 |
| clique {E, X} | 0.06353145, 0.046758603, 0.0012965602, 0.8884134 | P(E = yes, X = yes) = 0.064828·0.98 = 0.06353144; P(E = no, X = yes) = 0.935172·0.05 = 0.0467586; … |

T and L are independent a priori (their only common descendant is E), which is why
P(T = no, L = no) is the product P(T = no)·P(L = no), with P(T = no) = 1 − (0.01·0.05 + 0.99·0.01) =
0.9896 and P(L = no) = 1 − (0.5·0.1 + 0.5·0.01) = 0.945.

### Step 6: evidence X = yes

X is in one clique only, C3, and the probe confirms the finding goes there
(`finding on X is multiplied into clique {E,X}`). The two cells with X = no become 0:

```text
φ_C3 = (0.06353144, 0.0467586, 0, 0)       sum = 0.11029004 = P(X = yes)
```

### Step 7: collect and distribute

**Collect.** UnBBayes visits the tree depth-first from the root. C5 and C2 send messages to C1, but no
evidence is below them, so their ratios are all 1. Then C3, a leaf, is normalised: it is divided by its
sum, 0.11029004. That constant is P(e). UnBBayes keeps it, and the probe prints it in single precision as
`product of normalisation constants (P(e) for hard findings) = 0.11029002`. Then C1 absorbs from C3
over the separator {E}:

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
is 1. C4 then sends a ratio of 1, and C1 sends its message over {B, L} to the root.

**Distribute.** The root sends back over {B, L}, then C1 sends to C2, C3 and C4, then C2 to C5. For
example, C2 = {E, L, T} receives over {E, L}: the new separator is (0.488711, 0, 0.087328, 0.423960)
(E fastest, then L) and the old one (0.055, 0, 0.009828, 0.935172), so every E = yes cell of C2 is
again multiplied by 8.885662 and every E = no cell by 0.453350. The cell with E = no and L = yes is
0/0, which UnBBayes sets to 0.

### Step 8: the posteriors

Summing the calibrated tables gives, with the hand calculation next to the runs:

| Query | By hand | Text mode | Enumeration (`asia_enumeration.py`) |
|---|---|---|---|
| P(X = yes) before evidence | 0.98·0.064828 + 0.05·0.935172 = 0.11029004 | 0.11029005 | 0.1102900 |
| P(E = yes \| X = yes) | 0.06353144 / 0.11029004 = 0.576040 | 0.5760396 | 0.5760397 |
| P(L = yes \| X = yes) | 0.279898 + 0.208813 = 0.488711 | 0.48871133 | 0.4887114 |
| P(T = yes \| X = yes) | 0.0104 · 8.885662 = 0.092411 | 0.092410885 | 0.0924109 |
| P(B = yes \| X = yes) | 0.279898 + 0.038674 + 0.187754 = 0.506326 | 0.50632614 | 0.5063262 |

The T line uses the same shortcut as the L line: T = yes forces E = yes, so its prior 0.0104 is
multiplied by the E = yes ratio. These are the numbers of
[Your first Bayesian network](../../get-started/first-network.md#check-it-from-the-command-line).

The full text-mode output with X = yes:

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

The probe also ran four more evidence sets through `JunctionTreeAlgorithm`, and all matched the
enumeration to 6 or 7 digits, P(e) included:

| Evidence | P(e), probe / enumeration | P(L = yes \| e), probe / enumeration |
|---|---|---|
| E = yes | 0.064828 / 0.06482800 | 0.8483988 / 0.8483988 |
| B = yes, T = yes | 0.0046800007 / 0.00468000 | 0.069999985 / 0.0700000 |
| X = yes, D = no | 0.039619938 / 0.03961994 | 0.25229722 / 0.2522972 |
| likelihood on X, λ = (0.8, 0.2) | 0.2661741 / 0.26617402 | 0.16282582 / 0.1628258 |

The first two are interesting because UnBBayes enters findings on E, T and B into a *separator*, not a
clique ([see why](#6-evidence-into-the-smallest-table)).

### Run it yourself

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

# the probe: elimination order, fill-ins, cliques, tables, P(e)
javac -cp "$CP" -d target/probe docs/research/algorithms/junction-tree/JunctionTreeProbe.java
java -cp "target/probe:$CP" JunctionTreeProbe examples/bn/net/asia.net X=yes
java -cp "target/probe:$CP" JunctionTreeProbe examples/bn/net/asia.net 'X~0.8,0.2'

# the independent check
python3 docs/research/algorithms/junction-tree/asia_enumeration.py
```

With a release, `java -jar unbbayes.jar` replaces `java -cp "$CP" unbbayes.Main` (see
[Install and run](../../get-started/install.md#command-line-options)).

## From theory to code

The entry point is
[`JunctionTreeAlgorithm.run()`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java). Its
core is five calls:

```java
this.verifyConsistency(getNet());
this.moralize(getNet());
List<INode> nodeEliminationOrder = this.triangulate(getNet());
IJunctionTree junctionTree = this.buildJunctionTree(getNet(), nodeEliminationOrder);
getNet().setJunctionTree(junctionTree);
```

`buildJunctionTree` does the rest of compilation and the initialisation:

```java
IJunctionTree junctionTree = jtBuilder.buildJunctionTree(getNet());   // an empty tree
resetEvidences(net);
this.cliques(net, nodeEliminationOrder, junctionTree);
this.strongTreeMethod(net, nodeEliminationOrder, junctionTree);
this.sortCliqueNodes(net, nodeEliminationOrder, junctionTree);
this.addVariablesToCliqueAndSeparatorTables(net, junctionTree);
this.associateCliques(net, junctionTree);
junctionTree.initBeliefs();
updateMarginals(net);
```

`propagate()` handles evidence. The table maps each step of the theory to the code; the sections after
it go through them.

| Step | Class | Method(s) |
|---|---|---|
| 0. Checks (cycles, CPTs that do not sum to 1, decision order) | `JunctionTreeAlgorithm` | `verifyConsistency`, `initConsistencyCommandList` |
| 1. Moralise | `JunctionTreeAlgorithm` | `moralize`, `makeAdjacents` |
| 2. Triangulate | `JunctionTreeAlgorithm` | `triangulate`, `minimumWeightElimination`, `isNeedingMoreArc`, `getMinWeightNode`, `addChordAndEliminateNode` |
| 3. Cliques | `JunctionTreeAlgorithm` | `cliques` |
| 4. Tree and separators | `JunctionTreeAlgorithm`, `Separator` | `strongTreeMethod`, `getCliqueIndexFromAlphaOrder`; the `Separator` constructor links parent and child |
| 4b. Variable order in tables | `JunctionTreeAlgorithm` | `sortCliqueNodes`, `addVariablesToCliqueAndSeparatorTables` |
| 5. Assign CPTs, initialise, calibrate | `JunctionTreeAlgorithm`, `JunctionTree` | `associateCliques`; `initBeliefs`, `initBelief(Clique)`, `initBelief(Separator)`, `initConsistency` |
| 6. Enter evidence | `TreeVariable`, `PotentialTable`, `SingleEntityNetwork` | `addFinding`, `updateEvidences`; `PotentialTable.updateEvidences`; `SingleEntityNetwork.updateEvidences` |
| 6b. Likelihood evidence | `JunctionTreeAlgorithm` | `DEFAULT_INFERENCE_ALGORITHM_LISTENER`, `addVirtualNode`, `createCliqueAndSeparatorForVirtualNode` |
| 7. Collect and distribute | `JunctionTree` | `consistency`, `collectEvidence`, `distributeEvidences`, `absorb` |
| 8. Normalise and read marginals | `Clique`, `PotentialTable`, `ProbabilisticNode` | `Clique.normalize`, `PotentialTable.normalize`, `ProbabilisticNode.marginal` |

The classes live in [`unbbayes.prs.bn`](../../../src/main/java/unbbayes/prs/bn/): besides the ones
above, [`TreeVariable`](../../../src/main/java/unbbayes/prs/bn/TreeVariable.java),
[`ProbabilisticNode`](../../../src/main/java/unbbayes/prs/bn/ProbabilisticNode.java),
[`SingleEntityNetwork`](../../../src/main/java/unbbayes/prs/bn/SingleEntityNetwork.java) and
[`DefaultJunctionTreeBuilder`](../../../src/main/java/unbbayes/prs/bn/DefaultJunctionTreeBuilder.java).

### 1. Moralisation

`moralize(ProbabilisticNetwork)` does not change the network's arcs. It fills a separate list,
`net.getMarkovArcs()`, with undirected edges: for each non-decision node with two or more parents, one
edge per pair of parents not already joined. Then `makeAdjacents` builds each node's adjacency list from
the Markov arcs plus the original arcs (minus arcs into utility nodes). The adjacency lists are the
working graph for the next steps.

Two details. Arcs "to be forced" (`getMarkovArcsToBeForced()`) are added first, so a caller can force
extra edges, and with them variables into a common clique. Parents of a *decision* node are not married, as the theory for
influence diagrams requires (Jensen, Jensen and Dittmer, 1994).

### 2. Triangulation: simplicial nodes, then minimum weight

`triangulate` copies the node list, removes utility nodes, and also holds back decision nodes and their
parents (they are eliminated last, in reverse decision order, as strong junction trees for influence
diagrams need). Then it loops:

```java
while (minimumWeightElimination(auxNodes, net, nodeEliminationOrder))
    ;
```

Each call of `minimumWeightElimination` does two things:

1. **Simplicial nodes first.** It scans the remaining nodes from the end of the list to the start and
   removes every node for which `isNeedingMoreArc` is false, that is, whose neighbours are pairwise
   adjacent (nodes with fewer than two neighbours count as simplicial). It repeats the scan until a
   full pass removes nothing.
2. **Then one minimum-weight node.** `getMinWeightNode` computes, for each remaining node,

    ```java
    p = Math.log(auxNode.getStatesSize());
    for (... v : auxNode.getAdjacents()) p += Math.log(v.getStatesSize());
    ```

    the log of the table size the elimination would create, and keeps the smallest. The comparison is
    strict (`p < pmin`) and the scan goes from the end of the list, so **ties go to the node that comes
    last in the network's node list**. `addChordAndEliminateNode` then adds the fill-in edges to the
    Markov arcs and removes the node.

Departures from the textbook:

- The order is fully deterministic but depends on the order of nodes in the file. In Asia, E wins the
  four-way tie of step 5 only because it is the last node of `asia.net`. With another node order the
  fill-in could be S–E instead of L–B: the cliques would differ, the probabilities would not.
- "Weight" is the table size of the node *and* its neighbours. It ignores fill-in counts, so it can
  add more edges than min-fill would.
- The method returns the elimination order, which later steps reuse. `run()` does not keep it; the
  probe overrides `triangulate` to print it.

[`EqualWeightHeuristicsJunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/EqualWeightHeuristicsJunctionTreeAlgorithm.java)
overrides only `getMinWeightNode`, to prefer nodes whose neighbours have similar numbers of states (its
Javadoc explains the use case). Text mode runs it with
`-a unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm`. On Asia it builds the same six cliques.

### 3. Cliques

`cliques` follows the theory exactly. For each node it builds the candidate {node} ∪ {neighbours
eliminated later}, using the triangulated adjacency lists (rebuilt by `makeAdjacents` at the end of
`triangulate`). It sorts the candidates by size and keeps those not contained in a larger one.

### 4. The tree: `strongTreeMethod`

The Javadoc calls this "Frank Jensen's strong tree method". It is the elimination-order construction
of [theory step 4](#4-build-the-junction-tree):

1. `alpha` is the reverse of the elimination order.
2. Each clique gets an index from `getCliqueIndexFromAlphaOrder`, and the cliques are sorted by it. The
   first clique after sorting is the **root**.
3. For i = 1, 2, …: `inter` = clique i ∩ (union of cliques 0 … i−1). The first earlier clique j that
   contains `inter` becomes its parent, through `new Separator(clique_j, clique_i)` with nodes `inter`.
   The `Separator` constructor calls `clique_i.setParent(clique_j)` and `clique_j.addChild(clique_i)`.

For a network with several unconnected parts, `inter` is empty and clique 0 contains the empty set, so
every part hangs from the root through an *empty separator* (the comment on `JunctionTree.consistency()`
says the same). Propagation skips empty separators.

The name refers, as far as we can tell, to the *strong* junction trees of influence diagrams (Jensen,
Jensen and Dittmer, 1994), whose root must be chosen with the decisions in mind; we have not found a
publication that describes this exact procedure, so treat the attribution as unverified. What we did
verify: the trees satisfy RIP. The probe found no violation on any of the 29 `.net` files in
`examples/bn/net/` and `src/test/resources/` (`JunctionTreeProbe FILE`, line
`running intersection property violated by 0 node(s)`).

!!! note "A silent failure mode"
    If no earlier clique contained `inter`, the loop would add no separator and the clique would stay
    unconnected, without an error. For a correct elimination order this cannot happen. It is worth
    knowing if you change the heuristic or the clique order.

### 4b. Variable order inside the tables

`sortCliqueNodes` sorts the variables of each clique and separator **by name** (case-insensitive) for
Bayesian networks, and by elimination order for influence diagrams (a `TODO` in the code asks why the
two differ). That is why the JSON lists `["B","L","S"]` and not the order of elimination.
`addVariablesToCliqueAndSeparatorTables` then creates the tables with `PotentialTable.addVariable`, in
that order.

### 5. CPT assignment and initialisation

`associateCliques` does two different things:

- **CPT to clique.** For each node, the smallest clique (by table size) that contains the node and all
  its parents receives the CPT (`getAssociatedProbabilisticNodesList()`). Ties go to the first clique in
  the list. In Asia the root gets P(S), P(B | S) and P(L | S), as the probe showed.
- **Node to table, for marginals and findings.** Each node also gets one `associatedClique`
  (`TreeVariable.getAssociatedClique()`): the **smallest separator** containing it, or, if none does, the
  smallest clique. This table is where the marginal is read and where findings are entered.

`JunctionTree.initBeliefs()` then sets clique tables to 1 and multiplies the assigned CPTs in
(`initBelief(Clique)`, with `opTab(…, PRODUCT_OPERATOR)`), sets separators to 1 (`initBelief(Separator)`),
and calls `initConsistency()`: a collect and a distribute with **no evidence**. So, unlike the textbook,
UnBBayes stores a *calibrated* prior. Finally `copyTableData()` saves every table (`PotentialTable.copyData`),
so that a later reset can restore the calibrated prior by copying arrays, without recomputing it.

### Potential tables: layout, marginalisation and the 0/0 rule

[`PotentialTable`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java) stores the cells in one
`float` array (`dataPT`). The **first variable varies fastest**: `computeFactors` sets the stride of
variable 0 to 1 and the stride of variable i to the product of the state counts of variables 0 … i−1.
A CPT has the child as variable 0, so its columns (one per parent configuration) are contiguous. The
Asia tables printed above follow this layout: {E, X} is (E=y X=y, E=n X=y, E=y X=n, E=n X=n).

Operations:

- **Product with a table over a subset** (`opTab`): walks both tables recursively with their strides
  (`fastOpTabProd`), so the variable orders may differ.
- **Cell by cell** (`directOpTab`): assumes both tables have the same variables in the same order.
  Its division sets the result to 0 when the divisor is 0. This is the Hugin 0/0 = 0 convention.
- **Marginalisation**: `ProbabilisticTable.removeVariable(node)` sums the variable out in place
  (`PotentialTable.sum`, through the recursive `sumAux`, then a compaction of the array). Removing a
  decision node is different: it keeps only the decided state if there is one, otherwise it averages.
- **Normalisation**: `PotentialTable.normalize()` sums the cells and divides by the sum, unless the sum
  is already within 0.00005 of 1. It returns the sum either way.

Everything is single precision (`float`). That is why the runs print 0.009999999 for a CPT entry of
0.01, and why the probe's P(e) is 0.11029002 where the double-precision enumeration gives 0.11029004.

### 6. Evidence into the smallest table

`TreeVariable.addFinding(state)` only records the finding: it sets the node's marginal to the indicator
(1 for the state, 0 elsewhere; reversed for a negative finding). At propagation time,
`SingleEntityNetwork.updateEvidences()` calls `TreeVariable.updateEvidences()` for each node with a
finding, which multiplies the node's `associatedClique` table by that indicator
(`PotentialTable.updateEvidences(marginalList, index)`).

Since the associated table is the smallest **separator** containing the node when there is one, a finding
on E (or T, B, L in Asia) is multiplied into a separator table. The textbook enters findings into a
clique. Multiplying a separator by an indicator λ divides the represented joint by λ (separators are in
the denominator of the invariant), which looks wrong. It works for 0/1 indicators because of the 0/0 rule:

- In the next absorption across that separator, the old separator table is the divisor. Where λ = 0 the
  old cell is 0, so the receiving clique's cell becomes 0 (by `directOpTab`'s rule); where λ = 1 nothing
  changes. The receiver ends up multiplied by λ, as if the finding had been entered there.
- The other side receives the finding on the way back, through the normal messages.

The probe confirmed it numerically (E = yes; B = yes with T = yes; both match the enumeration). It also
means the trick is only safe for 0/1 vectors; likelihood vectors never reach this code, see next.

#### Likelihood and soft evidence: virtual nodes

A likelihood finding is recorded by `TreeVariable.addLikeliHood(float[])`. Before each propagation,
`DEFAULT_INFERENCE_ALGORITHM_LISTENER.onBeforePropagate` turns it into a virtual node with
`addVirtualNode`:

1. A new two-state `ProbabilisticNode` is added as a child of the node (and of the conditioning nodes,
   for conditional likelihoods).
2. Its CPT column for parent state i is (λᵢ, 1 − λᵢ).
3. It gets a hard finding on its first state.
4. `createCliqueAndSeparatorForVirtualNode` hangs a new clique {virtual node, parents} below the smallest
   clique that contains the parents, with a separator over the parents, without recompiling.

This is Pearl's virtual evidence. With the finding on the first state, only the λᵢ column matters, so
scaling λ does not change the posteriors: the probe gives the same marginals for λ = (0.8, 0.2) and
λ = (4, 1), like the enumeration. With λ = (4, 1), though, the virtual CPT holds 1 − 4 = −3, a negative
"probability" that is harmless for inference but would be wrong if anyone read or saved that table, and
the probe's P(e) is then 1.3308706, which is a likelihood-weighted sum and not a probability.

Which λ is used depends on the **likelihood extractor**: the default,
[`LikelihoodExtractor`](../../../src/main/java/unbbayes/prs/bn/LikelihoodExtractor.java), uses the
vector as given (likelihood evidence). With **Use soft evidence instead of likelihood evidence** in the
editor's options,
[`JeffreyRuleLikelihoodExtractor`](../../../src/main/java/unbbayes/prs/bn/JeffreyRuleLikelihoodExtractor.java)
treats the vector as the wanted posterior and divides it by the current marginal (Jeffrey's rule), as
in [theory step 6](#6-enter-evidence). Virtual nodes are removed when evidence is retracted
(`reset()` calls `clearVirtualNodes()`) and are not supported for influence diagrams (`addVirtualNode`
throws).

#### Every propagation starts from the prior

Another difference from the textbook: `propagate()` is **not incremental**. `onBeforePropagate` stores
all current findings, calls `reset()` (which restores the calibrated prior with
`PotentialTable.restoreData`), enters all findings again, and then runs a full collect and distribute.
This makes it simple to change or retract a finding (Hugin-style tables cannot "unmultiply" a zero),
at the price of a full propagation every time.

### 7. Collect and distribute: Hugin absorption

[`JunctionTree`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java) holds the cliques (root
first) and the separators. `consistency()` calls `collectEvidence(root)` then `distributeEvidences(root)`.
Both recurse over `Clique.getChildren()`:

- **Collect** (`collectEvidence`): for each child, collect it recursively, then `absorb(clique, child)`;
  after the children, normalise the clique and multiply its normalising constant into
  `totalEstimatedProb`.
- **Distribute** (`distributeEvidences`): for each child, `absorb(child, clique)`, then recurse.

`absorb(clique1, clique2)` moves information from `clique2` to `clique1`. Shortened from the code:

```java
PotentialTable sepTab = sep.getProbabilityFunction();
// dummyTable: a copy of clique2's table, summed onto the separator
dummyTable = clique2.getProbabilityFunction().getTemporaryClone();
for (Node nodeToRemove : nodesInClique2NotInSeparator) dummyTable.removeVariable(nodeToRemove);
// keep the old separator, store the new one
PotentialTable originalSeparatorTable = sepTab.getTemporaryClone();
System.arraycopy(dummyTable.getValues(), 0, sepTab.getValues(), 0, sepTab.tableSize());
// ratio new / old (0 where old is 0), then multiply into clique1
dummyTable.directOpTab(originalSeparatorTable, PotentialTable.DIVISION_OPERATOR);
clique1.getProbabilityFunction().opTab(dummyTable, PotentialTable.PRODUCT_OPERATOR);
```

That is the Hugin update of [theory step 7](#7-pass-messages-collect-and-distribute), line for line:
marginalise the sender, store it as the new separator, divide new by old, multiply into the receiver.
There is no second message per edge, so it is not Shafer–Shenoy.

The plain `System.arraycopy` into the separator assumes that the summed clique table and the separator
list their variables in the same order. By default (`JunctionTree.isUsingSafeOrdering()` is `true`) the
code does not check this and relies on `sortCliqueNodes` having sorted both the same way. With the flag
set to `false`, it compares the orders and, if they differ, fills the separator with 1 and multiplies,
which reorders correctly. (The name reads backwards: "safe ordering" means "trust the ordering".)

Other details:

- **Normalisation during collect.** Each clique is normalised after absorbing its children, so the
  numbers never underflow, and the product of the constants is P(e). `JunctionTree.getN()` returns it;
  the editor's status bar shows it as the probability of the evidence
  (`SingleEntityNetwork.PET()`, used by `JunctionTreeAlgorithmGUIListener`). During initialisation (`initConsistency`) the
  code also normalises after every single absorption, for the same reason.
- **Partial propagation.** `consistency(rootClique, isToContinueOnEmptySep)` can propagate only in a
  subtree, and can skip subtrees behind empty separators. `propagate()` uses the whole tree.
- **Influence diagrams.** For networks with decision and utility nodes,
  [`DefaultJunctionTreeBuilder`](../../../src/main/java/unbbayes/prs/bn/DefaultJunctionTreeBuilder.java)
  creates a [`JunctionTreeID`](../../../src/main/java/unbbayes/prs/id/JunctionTreeID.java), whose
  `absorb` also passes utility tables (summed with `PLUS_OPERATOR`, as expected utilities).
  `Clique.normalize()` then normalises separately for each configuration of the decision nodes and
  returns 0, so `getN()` is not P(e) for influence diagrams (the code has a `@todo` about it).
- **Disconnected networks.** After propagation, the default listener normalises every clique again when
  the network is not connected (`onAfterPropagate`).

### 8. Marginals

`ProbabilisticNode.marginal()` copies its `associatedClique` table, removes every other variable, and
reads the cells. Because the associated table is the smallest separator or clique containing the node,
this is the cheapest table to sum. `JunctionTreeAlgorithm.updateMarginals` does this for all nodes after
propagation.

## Complexity and limits in practice

**Table sizes.** A clique table has ∏ (number of states) cells over its variables, and propagation time is
roughly proportional to the sum over all cliques and separators. The probe reports these sums. For the
default heuristic:

| Network | Nodes | Cliques | Largest clique table | Clique cells | Separator cells |
|---|---|---|---|---|---|
| `asia.net` | 8 | 6 | 8 | 40 | 16 |
| `alarm.net` | 37 | 27 | 144 | 1,065 | 247 |
| `Pathfinder.net` | 135 | 118 | 10,395 | 178,741 | 28,960 |

(Command: `java -cp "target/probe:$CP" JunctionTreeProbe examples/bn/net/<file>`; the line
`cliques=… largest clique table=… clique cells=… separator cells=…`.)

**Where memory goes.** From reading the code (not measured): each table is a `float` array plus a
same-size backup (`dataCopy`, for reset), and every clique and separator also has a **utility table**
of the same size, with its own backup, even in a Bayesian network without utility nodes. The probe
confirms the utility tables are allocated (`utility cells in cliques=178741` for Pathfinder). So each
clique or separator cell costs about 4 × 4 = 16 bytes, half of it for utilities a Bayesian network never
uses. For Pathfinder that is about (178,741 + 28,960) × 16 ≈ 3.3 MB.

**Where it blows up.** Table size doubles with every binary variable added to the largest clique. A
network whose triangulation has a clique of 30 binary variables needs 2³⁰ cells, 16 GB at 16 bytes a
cell, for that clique alone. Dense networks (many parents per node, grids, networks learned from data)
reach that quickly. The heuristic matters at this point: a different elimination order can change the
largest clique by several variables. We found no check that warns before allocating; in debug mode
`printJunctionTreeMetrics` prints the clique sizes after compilation.

**Other costs.** Marginalisation (`sumAux`) is recursive, one call per cell. Each propagation restores
and re-propagates the whole tree. Temporary tables in `absorb` and `marginal` come from **static**
singletons (`ProbabilisticTable.getTemporaryClone`, `JunctionTree.singletonListForAbsorb`), which saves
garbage but means two propagations must not run at the same time in one JVM, even on different networks.

Timings, threads and the question of what a GPU would buy are the subject of the performance study,
[#807](https://github.com/UnBBayes/unbbayes/issues/807).

## Variants in UnBBayes

In the core:

- [`EqualWeightHeuristicsJunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/EqualWeightHeuristicsJunctionTreeAlgorithm.java):
  another triangulation heuristic (see [above](#2-triangulation-simplicial-nodes-then-minimum-weight)).
- [`IterativeSecondOrderJunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/IterativeSecondOrderJunctionTreeAlgorithm.java):
  for networks whose tables are distributions of probabilities (counts); it samples tables and runs the
  junction tree on each sample (see [the algorithms page](../../reference/algorithms.md#second-order-bayesian-networks)).
- [`JunctionTreeID`](../../../src/main/java/unbbayes/prs/id/JunctionTreeID.java): influence diagrams.

In plug-in modules under [`modules/`](../../../modules/README.md) (not all are in the release; see the
[algorithms page](../../reference/algorithms.md)):

- **Incremental compilation**, module `unbbayes.prs.bn.incrementalJT`:
  [`IncrementalJunctionTreeAlgorithm`](../../../modules/unbbayes.prs.bn.incrementalJT/src/main/java/unbbayes/prs/bn/IncrementalJunctionTreeAlgorithm.java)
  updates the junction tree after a change to the network instead of recompiling it, and
  [`LoopyJunctionTree`](../../../modules/unbbayes.prs.bn.incrementalJT/src/main/java/unbbayes/prs/bn/LoopyJunctionTree.java)
  allows cycles among cliques and then uses loopy belief propagation (approximate).
- **Most probable explanations**, module `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm`:
  [`JunctionTreeMAPAlgorithm`](../../../modules/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm/src/main/java/unbbayes/prs/bn/inference/extension/JunctionTreeMAPAlgorithm.java)
  and its subclasses for MPE and LPE (least probable explanation) replace the sum in marginalisation by a
  max or min (`MaxProductJunctionTree`, `MinProductJunctionTree`, through
  `PotentialTable.setSumOperation`). The same module has the asset-aware algorithms of the Markov engine
  used in prediction markets.
- **Noisy-MAX**, module `unbbayes.prs.bn.inference.extension.NoisyMax`:
  [`ICIFactorizationJunctionTreeAlgorithm`](../../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/src/main/java/unbbayes/util/extension/bn/inference/ICIFactorizationJunctionTreeAlgorithm.java)
  rewrites nodes with independence of causal influence (noisy-OR/MAX) into smaller factors before
  compiling, which can shrink the cliques.

These were not run for this note.

## Exercises

No answers here: try them, then compare with a colleague or open a discussion.

1. **Trace a hard finding through `absorb`.** Enter E = yes on Asia. The probe says the finding goes into
   the separator {E} between C1 and C3. Write down the separator and the two cliques before propagation,
   then follow each `absorb` call of collect and distribute and check that C1 and C3 end up with E = no
   cells at 0. *Hint:* the step that matters is `directOpTab(…, DIVISION_OPERATOR)` with a zero divisor.
   Compare your final tables with `JunctionTreeProbe … E=yes`.
2. **Prove the ratio.** In the worked example, the ratio sent over {E} was (8.885662, 0.453350). Show
   that for any network and any single hard finding on a variable X in a leaf clique {E, X}, the first
   message is P(X = x | E) / P(X = x). *Hint:* write the calibrated prior of the leaf as P(E, X) and
   follow the normalisation the code does before absorbing.
3. **Compare the heuristics.** Run the probe on `examples/bn/net/alarm.net` with and without
   `--equal-weight`. Which gives the larger maximum clique and more cells, and why? *Hint:* read the
   weight formula in `getMinWeightNode` in both classes; the Alarm network mixes variables of 2, 3 and 4
   states.
4. **Break the tie differently.** Copy `asia.net` and move the `node E { … }` block to the top of the
   file. Predict the elimination order and the fill-in edge from the
   [rules above](#2-triangulation-simplicial-nodes-then-minimum-weight), then run the probe. Do the
   posteriors change? *Hint:* the node list order comes from the file, and the simplicial scan and the
   tie-break both go from the end of the list.
5. **Implement Shafer–Shenoy.** Write a subclass of `JunctionTree` whose `absorb` does not divide.
   Keep each clique's initial table and one message per direction, and plug it in with
   `new DefaultJunctionTreeBuilder(YourTree.class)` and `setJunctionTreeBuilder`. Check your posteriors
   against `asia_enumeration.py`. *Hint:* `absorb` is called once per edge and direction in collect and
   distribute, but the receiving clique's table must be rebuilt from its initial table and *all* incoming
   messages, not updated in place.

## Further reading

- Jensen and Nielsen (2007), chapter 4: the clearest textbook account of Hugin propagation, with the
  proofs of the invariant and of RIP.
- Koller and Friedman (2009), chapters 9 and 10: variable elimination and clique trees, with complexity
  and the link to treewidth.
- Lepar and Shenoy (1998): Lauritzen–Spiegelhalter, Hugin and Shafer–Shenoy side by side.
- Darwiche (2009), *Modeling and Reasoning with Bayesian Networks*, Cambridge University Press:
  elimination orders and jointrees from the angle of factor elimination.
- In this site: [Inference and learning algorithms](../../reference/algorithms.md) (which algorithm to
  pick), [File formats](../../reference/file-formats.md#junction-tree-structure-json) (the `-json`
  output) and [Your first Bayesian network](../../get-started/first-network.md).

## References

- Arnborg, S., Corneil, D. G. and Proskurowski, A. (1987). Complexity of finding embeddings in a
  k-tree. *SIAM Journal on Algebraic and Discrete Methods*, 8(2), 277–284.
- Chan, H. and Darwiche, A. (2005). On the revision of probabilistic beliefs using uncertain evidence.
  *Artificial Intelligence*, 163(1), 67–90.
- Cooper, G. F. (1990). The computational complexity of probabilistic inference using Bayesian belief
  networks. *Artificial Intelligence*, 42(2–3), 393–405.
- Jensen, F., Jensen, F. V. and Dittmer, S. L. (1994). From influence diagrams to junction trees. In
  *Proceedings of the 10th Conference on Uncertainty in Artificial Intelligence (UAI)*, 367–373.
- Jensen, F. V., Lauritzen, S. L. and Olesen, K. G. (1990). Bayesian updating in causal probabilistic
  networks by local computations. *Computational Statistics Quarterly*, 4, 269–282.
- Jensen, F. V. and Nielsen, T. D. (2007). *Bayesian Networks and Decision Graphs*, 2nd edition.
  Springer.
- Kjærulff, U. (1990). *Triangulation of graphs: algorithms giving small total state space*. Technical
  report R-90-09, Department of Mathematics and Computer Science, Aalborg University.
- Koller, D. and Friedman, N. (2009). *Probabilistic Graphical Models: Principles and Techniques*. MIT
  Press.
- Lauritzen, S. L. and Spiegelhalter, D. J. (1988). Local computations with probabilities on graphical
  structures and their application to expert systems. *Journal of the Royal Statistical Society,
  Series B*, 50(2), 157–224.
- Lepar, V. and Shenoy, P. P. (1998). A comparison of Lauritzen–Spiegelhalter, Hugin, and Shenoy–Shafer
  architectures for computing marginals of probability distributions. In *Proceedings of the 14th
  Conference on Uncertainty in Artificial Intelligence (UAI)*, 328–337.
- Pearl, J. (1988). *Probabilistic Reasoning in Intelligent Systems: Networks of Plausible Inference*.
  Morgan Kaufmann.
- Rose, D. J., Tarjan, R. E. and Lueker, G. S. (1976). Algorithmic aspects of vertex elimination on
  graphs. *SIAM Journal on Computing*, 5(2), 266–283.
- Shafer, G. R. and Shenoy, P. P. (1990). Probability propagation. *Annals of Mathematics and Artificial
  Intelligence*, 2, 327–351.
- Tarjan, R. E. and Yannakakis, M. (1984). Simple linear-time algorithms to test chordality of graphs,
  test acyclicity of hypergraphs, and selectively reduce acyclic hypergraphs. *SIAM Journal on
  Computing*, 13(3), 566–579.
- Yannakakis, M. (1981). Computing the minimum fill-in is NP-complete. *SIAM Journal on Algebraic and
  Discrete Methods*, 2(1), 77–79.

The references were written from memory and checked for consistency, not against the originals. Page
numbers, in particular those of the UAI papers and of Jensen, Lauritzen and Olesen (1990), should be
verified before this note is marked Reviewed.
