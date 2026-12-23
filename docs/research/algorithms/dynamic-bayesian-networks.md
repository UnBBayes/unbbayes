# Dynamic Bayesian networks: the theory, other tools, and what UnBBayes should build

**Status:** Reviewed — **Issue:** [#289](https://github.com/UnBBayes/unbbayes/issues/289) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-22 —
**Code:** [`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java),
[`JunctionTree`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java),
[`LikelihoodWeightingSampling`](../../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java),
[`SSMSBNBuilderLocalDistribution`](../../../modules/unbbayes.prs.mebn.ssbn.ssmsbn/src/main/java/unbbayes/prs/mebn/ssbn/extension/ssmsbn/SSMSBNBuilderLocalDistribution.java),
[MEBN recursive models](../../wiki/dynamic-recursive-models-in-unbbayes-mebn.md)

## Summary

A **dynamic Bayesian network** (DBN) models a system that changes in discrete time steps. Instead of one
network per time step, you draw a **two-slice template** (a 2TBN): the variables of one step, the
arcs inside a step, and the arcs from step *t − 1* to step *t*. Copying the template *T* times
(**unrolling**) gives an ordinary Bayesian network, so everything UnBBayes already does on a BN works on
a DBN of fixed length. Hidden Markov models and Kalman filters are the two best-known special cases.

What a DBN adds is a set of **time questions**: where is the system now, given everything seen so far
(*filtering*)? where was it then, in hindsight (*smoothing*)? where will it be (*prediction*)? Answering
them online, as observations arrive, without growing the network forever, needs one new mechanism:
keep a belief over the **interface** (the variables of the current step that have children in the
next), and **roll up** to the next step. Exact roll-up costs grow exponentially with the interface,
so large models use **approximate** filters: Boyen–Koller's factored beliefs, or **particle filters**.

**UnBBayes today.** Dynamic models already work in two places: MEBN's recursive time-step models (a
query grounds a time-unrolled network) and OOBN classes chained as time slices (the tutorial's
`DistanceTimeslice` chain). Neither has a template-plus-unroll editor in the plain BN side, online
filtering, or a temporal file format. The core has most of the parts an implementation needs: the
junction tree, a constrained elimination order (built for influence diagrams), re-initialisation from
new tables (behind a `protected` flag), and whole-network likelihood weighting that could be run on one
slice. The [SSMSBN plug-in](#ssmsbn-mebn-to-msbn) is **not**
a DBN engine: it splits an SSBN into sections by MFrag, not by time step.

**Recommendation** (details and the evidence that would change it in
[Options](#options-for-native-support) and [Recommendation](#recommendation)): build, in this order,
**(a) a 2TBN template that unrolls to an ordinary BN** (size M), then **(b) exact online filtering
with roll-up** (size M, reusing (a)'s template), and **(c) a particle filter** (size S–M) only for
models whose interface is too big for (b). Treat **(d) MEBN-to-DBN bridging** as a later, smaller step:
export an MEBN recursive model as a 2TBN once (a) exists. Store the template in Hugin's NET syntax for DBNs (`temporal`
clones), the closest format UnBBayes already speaks; import pyAgrum/pgmpy naming conventions later.

!!! success "Decided (2026-12-09)"
    The maintainer accepted this recommendation on #289. The work is filed as #1177 (2TBN model and
    unroll), #1178 (file formats), #1179 (editor), #1180 (exact online inference), #1181 (Boyen–Koller
    and particle filter, on demand), #1182 (learning) and #1183 (MEBN bridge). The release
    `core-dbn-1` (a 5.x minor after `core-5.0`, see [versioning](../../design/versioning.md)) holds
    #1177 → #1180 → #1179, with the sensor-forecasting example #1305 as its acceptance case.

!!! info "Facts, sources and recommendations"
    Numbers in this note come from runs named in [Appendix A](#a-run-it-yourself): UnBBayes's junction
    tree on the unrolled example network (through the MCP server), and
    [`dbn_speed.py`](dynamic-bayesian-networks/dbn_speed.py), a standard-library Python script written for
    this note. Statements about UnBBayes code come from reading `main` at `8f9b2c12d`, re-checked at
    `bf1ed50dc` (2026-12-22); claims about other tools come from their documentation, read on
    2026-12-09 (pyAgrum, pgmpy, bnlearn and dbnR re-checked on 2026-12-22) and cited. **Recommendations** are
    marked as such. Anything not checked is marked *(unverified)*.

## The problem

Let $\mathbf{X}_t = (X_t^1, \dots, X_t^n)$ be the variables of time step (slice) $t = 0, 1, \dots, T$.
Some are observed ($\mathbf{Y}_t$, the evidence), the rest hidden. A DBN makes two assumptions:

1. **First-order Markov:** the variables of slice $t$ depend on the past only through slice $t-1$:
   $P(\mathbf{X}_t \mid \mathbf{X}_{0:t-1}) = P(\mathbf{X}_t \mid \mathbf{X}_{t-1})$.
   (Higher order is handled by adding copies of past variables to the state.)
2. **Stationarity (time invariance):** $P(\mathbf{X}_t \mid \mathbf{X}_{t-1})$ is the same for every
   $t \ge 1$.

Under these assumptions a DBN is a pair $(B_0, B_\to)$ (Dean and Kanazawa, 1989; Murphy, 2002, ch. 2):
a prior network $B_0$ for $P(\mathbf{X}_0)$, and a **two-slice temporal Bayesian network** (2TBN)
$B_\to$ for the transition, a BN over $\mathbf{X}_{t-1} \cup \mathbf{X}_t$ in which only the slice-$t$
nodes have CPTs:

$$
P(\mathbf{X}_t \mid \mathbf{X}_{t-1}) = \prod_{i=1}^{n} P\big(X_t^i \mid \mathrm{pa}(X_t^i)\big),
\qquad \mathrm{pa}(X_t^i) \subseteq \mathbf{X}_{t-1} \cup \mathbf{X}_t .
$$

Unrolling for $T$ steps gives the joint:

$$
P(\mathbf{X}_{0:T}) = P_{B_0}(\mathbf{X}_0) \prod_{t=1}^{T} \prod_{i=1}^{n} P\big(X_t^i \mid \mathrm{pa}(X_t^i)\big).
$$

The questions, for evidence $\mathbf{y}_{0:\tau}$ up to time $\tau$:

| Task | Query | When $t$ vs $\tau$ |
|---|---|---|
| Filtering | $P(\mathbf{X}_t \mid \mathbf{y}_{0:t})$ | $t = \tau$ |
| Prediction | $P(\mathbf{X}_{t} \mid \mathbf{y}_{0:\tau})$ | $t > \tau$ |
| Fixed-lag smoothing | $P(\mathbf{X}_{t-L} \mid \mathbf{y}_{0:t})$ | lag $L$ behind |
| Smoothing (offline) | $P(\mathbf{X}_t \mid \mathbf{y}_{0:T})$ | $t < T$, all data known |
| Most likely sequence (Viterbi/MPE) | $\arg\max_{\mathbf{x}_{0:T}} P(\mathbf{x}_{0:T} \mid \mathbf{y}_{0:T})$ | offline |

## The theory

### The running example: vehicle speed

The MEBN wiki page's example, rewritten as a DBN with one observation per slice so that filtering
means something. `Speed` has four states (Static, Low, Mid, High); its transition table is the wiki's
LPD script (the vehicle rarely changes speed, and never jumps two levels). `Radar` is a noisy sensor,
added for this note, with $P(\text{Fast} \mid \text{Speed}) = 0.05, 0.2, 0.7, 0.9$. $P(\text{Speed}_0)$ is
uniform.

| $P(\text{Speed}_t \mid \text{Speed}_{t-1})$ | Static | Low | Mid | High |
|---|---|---|---|---|
| Static | 0.9 | 0.1 | 0 | 0 |
| Low | 0.1 | 0.8 | 0.1 | 0 |
| Mid | 0 | 0.1 | 0.8 | 0.1 |
| High | 0 | 0 | 0.1 | 0.9 |

### 1. The model: a template and its unrolling

**The 2TBN.** Grey nodes are slice $t-1$; they carry no tables in the template, only arcs into
slice $t$. The dashed arc is the **inter-slice** (temporal) arc; solid arcs inside slice $t$ are
**intra-slice** arcs.

```mermaid
graph LR
    subgraph "slice t−1"
      S0["Speed(t−1)"]
    end
    subgraph "slice t"
      S1["Speed(t)"] --> R1["Radar(t)"]
    end
    S0 -.-> S1
    style S0 fill:#ddd,stroke:#888
```

**Unrolled for three slices**, it is an ordinary BN of 6 nodes: the 2TBN's tables are copied into
every slice (*parameter tying*), and slice 0 takes its tables from $B_0$.

```mermaid
graph LR
    S0["Speed0"] --> S1["Speed1"] --> S2["Speed2"]
    S0 --> R0["Radar0"]
    S1 --> R1["Radar1"]
    S2 --> R2["Radar2"]
```

**The interface.** The *outgoing interface* $I_t$ is the set of slice-$t$ nodes with a child in slice
$t+1$ (Murphy, 2002, ch. 3). Here
$I_t = \{\text{Speed}_t\}$. The interface **d-separates the past from the future**: given
$I_t$, nothing before $t$ tells you anything more about $t+1$ and later. That is what lets a filter keep
only $P(I_t \mid \mathbf{y}_{0:t})$ instead of the whole history.

```mermaid
graph LR
    subgraph past["past: slices 0..t−1"]
      P["…"]
    end
    subgraph now["slice t"]
      H["non-interface nodes"]
      I["interface I_t"]
    end
    subgraph fut["future: t+1.."]
      F["…"]
    end
    P --> H
    P --> I
    I --> F
    style I fill:#ffe9a8,stroke:#b8860b
```

**Time-invariant vs time-varying parameters.** Stationarity is a modelling choice, not a requirement.
A *time-varying* DBN lets $P(X_t^i \mid \mathrm{pa})$ depend on $t$ (a schedule, a regime switch, a
known control input). Two common encodings: add an observed `Time` or `Regime` node as a parent (stays
stationary on the extended state), or store one table per slice in the unrolled network (loses the
compact template). Tools differ here (see [Other tools](#what-other-tools-offer)).

**HMMs and Kalman filters.** An **HMM** is a DBN with one discrete hidden variable and one observation
per slice: our example *is* an HMM with 4 hidden states. The DBN advantage is **factoring the state**:
a state of $n$ binary variables is one HMM variable with $2^n$ states and a $2^n \times 2^n$ transition
table, while a sparse 2TBN needs only the per-variable CPTs (Murphy, 2002, ch. 2; Ghahramani, 1998). A
**Kalman filter** is the DBN whose variables are all continuous with linear-Gaussian CPDs; filtering is
then exact in closed form (means and covariances). A *switching* Kalman filter mixes discrete and
continuous nodes, and exact inference becomes intractable (the number of Gaussian components grows
exponentially in $T$), which is where Rao-Blackwellised particle filters come in (Doucet et al., 2000).

**Continuous time (briefly).** A **continuous-time Bayesian network** (CTBN; Nodelman, Shelton and
Koller, 2002) has no slices: each variable is a Markov process whose transition rates depend on its
parents. It suits irregularly sampled event data, needs different inference, and is out of scope for
#289 (*recommendation*).

### 2. Inference

#### 2.1 Exact, by unrolling

Unroll for $T$ slices, compile, enter evidence, propagate. This is exact and needs **no new inference
code**: UnBBayes's junction tree does it today (the [worked example](#a-worked-example) does exactly
this). With all the evidence entered, the calibrated tree holds $P(X \mid \mathbf{y}_{0:\tau})$ for every
node: one propagation gives **smoothing** for every slice before $\tau$, **filtering** for slice $\tau$
only, and **prediction** for the slices after it. Filtering at an earlier slice $t$ needs another run
with evidence up to $t$ only.

**The math.** It is the ordinary junction tree on the unrolled joint above; see the
[junction tree note](junction-tree.md) for compilation and message passing.

**Pseudocode.**

```text
unroll(B0, B→, T):
    net ← copy of B0 renamed X_0
    for t in 1..T:
        for each node X^i of slice t in B→:
            add X^i_t to net; parents ← map pa(X^i) to slices t−1 / t
            CPT(X^i_t) ← CPT(X^i in B→)          # parameter tying: same numbers
    return net
```

**Limits.** Memory and time grow linearly in $T$ (the junction tree of a chain of slices is roughly a
chain of slice-sized cliques), and every new observation means recompiling or re-propagating the
whole history. Fine for "analyse this 20-step episode", wrong for "track this system as data arrives".
The heuristic triangulation (minimum weight) is not guaranteed to find the slice-by-slice order;
Murphy (2002, ch. 3) discusses constrained versus unconstrained elimination orders for unrolled
DBNs; how UnBBayes's heuristic behaves on unrolled networks has *not been measured*.

#### 2.2 Exact, online: the forward–backward recursions and the interface algorithm

**The math.** Write $\alpha_t(\mathbf{i}) = P(I_t = \mathbf{i} \mid \mathbf{y}_{0:t})$. Because $I_{t-1}$
separates the past from slice $t$, the filter is a two-step recursion, *predict* then *update*:

$$
\alpha_t(\mathbf{i}_t) \;=\; \frac{1}{Z_t}\sum_{\mathbf{x}_t \setminus \mathbf{i}_t}\;
\sum_{\mathbf{i}_{t-1}} \underbrace{P(\mathbf{y}_t \mid \mathbf{x}_t, \mathbf{i}_{t-1})}_{\text{update}}\,
\underbrace{P(\mathbf{x}_t \mid \mathbf{i}_{t-1})\,\alpha_{t-1}(\mathbf{i}_{t-1})}_{\text{predict}},
\qquad Z_t = P(\mathbf{y}_t \mid \mathbf{y}_{0:t-1}).
$$

Here $\mathbf{x}_t$ is the hidden part of slice $t$. When observations have no parents in slice $t-1$
(the usual case, and our example), $P(\mathbf{y}_t \mid \mathbf{x}_t)$ moves out of the inner sum and
the recursion is the familiar "predict, then update".

So $\log P(\mathbf{y}_{0:T}) = \sum_t \log Z_t$, which is also how a filter scores a model. Smoothing
adds a backward message $\beta_t(\mathbf{i}) = P(\mathbf{y}_{t+1:T} \mid I_t = \mathbf{i})$ and
$P(I_t \mid \mathbf{y}_{0:T}) \propto \alpha_t \beta_t$. For an HMM these are Rabiner's (1989) forward
and backward variables.

The **interface algorithm** (Murphy, 2002, ch. 3; the roll-up idea goes back to Kjærulff, 1992, in
Hugin) does this with a junction tree. Build once, from the
2TBN, the **1.5-slice network**: the interface of slice $t-1$ plus all of slice $t$. Triangulate it so
that $I_{t-1}$ lies inside one clique (the *in-clique*) and $I_t$ inside one clique (the *out-clique*);
Murphy adds the arcs that make each interface complete before triangulating. Then each time step is:

```mermaid
graph LR
    A["α_{t−1}(I_{t−1})<br/>(from last step)"] -->|"multiply into<br/>in-clique"| J["1.5-slice junction tree<br/>for slice t"]
    Y["evidence y_t"] -->|"enter"| J
    J -->|"collect + distribute"| O["out-clique table"]
    O -->|"marginalise onto I_t,<br/>normalise: α_t, Z_t"| B["α_t(I_t)<br/>(for next step)"]
    style A fill:#ffe9a8,stroke:#b8860b
    style B fill:#ffe9a8,stroke:#b8860b
```

**Pseudocode** (filtering; smoothing runs a backward pass over stored tables).

```text
compile once:  J ← junction tree of the 1.5-slice net, I_{t−1} ⊆ inClique, I_t ⊆ outClique
α ← P_{B0}(I_0 | y_0)                         # slice 0: ordinary JT on B0
for t in 1..T:
    reset J to its CPT potentials
    φ_inClique ← φ_inClique · α               # the roll-up: old belief becomes the new prior
    enter y_t; collect; distribute
    α ← normalise( Σ_{outClique \ I_t} φ_outClique ),  Z_t ← the normaliser
    report marginals of slice t                # filtered P(X_t | y_0..t)
```

**The code that would do it, today.** UnBBayes has no roll-up, but has the hooks. A propagation always
starts from the stored, calibrated prior ([`JunctionTreeAlgorithm.reset`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java),
explained in the junction tree note's
[*Every propagation starts from the prior*](junction-tree.md#every-propagation-starts-from-the-prior)),
and [`JunctionTree.initBeliefs`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java) rebuilds
the clique tables from the CPTs only when the tree is marked uninitialised; otherwise it restores the
stored copy:

```java
// JunctionTree.initBeliefs()
public void initBeliefs() throws Exception {
    if (!isInitialized()) {
        // … for each clique and separator: initBelief(…), multiplying in the CPTs
        this.initConsistency();
        copyTableData();          // keep the calibrated prior for later resets
        setInitialized(true);
    } else {
        restoreTableData();       // the usual path: back to the stored prior
    }
}
```

So a roll-up step can (1) write $\alpha_{t-1}$ into the slice-$(t-1)$ interface nodes as a new prior,
(2) mark the tree uninitialised and call `initBeliefs` (not possible from outside today:
`JunctionTree.setInitialized` is `protected`. Core's `IterativeSecondOrderJunctionTreeAlgorithm`
calls it from the same package, and the incremental junction tree plug-in tries to, but package
access does not cross the plug-in class loader (#582). A subclass can widen it to `public`, as
`MinProductJunctionTreeComplement` does. Option (b) therefore needs either a public
`invalidateBeliefs()` on `JunctionTree`, a roll-up class inside the core jar, or a `JunctionTree`
subclass that exposes the flag), (3) enter $\mathbf{y}_t$ and propagate, (4)
read the out-clique with
[`JunctionTree.getCliquesContainingAllNodes`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java).
Step (1) is simple when the interface is one node (set its CPT). For a multi-node interface, the joint
$\alpha_{t-1}$ does not factor into independent node priors; writing it as a chain
$P(I^1)P(I^2 \mid I^1)\cdots$ needs arcs among the slice-$(t-1)$ interface nodes, which is exactly
Murphy's "make the interface complete" step, so the two requirements coincide *(design inference from
reading the code, not built or run)*. The constrained elimination already exists in another form:
[`JunctionTreeAlgorithm.triangulate`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java)
for influence diagrams first eliminates the chance nodes that are not parents of any decision, then
each decision in reverse order followed by its informational parents (the *strong* junction tree), so ordering constraints are a known pattern in this class.

**The frontier algorithm** (Zweig, 1996; Murphy, 2002, ch. 3) reaches the same recursion without a
junction tree: it keeps a *frontier* set that separates past and future and moves one node at a time
from the "future" side to the "past" side, adding a node's CPT when it enters and summing it out when
it leaves. It is simpler to state, but at every slice boundary the frontier is the whole slice, while the
interface needs only the nodes with outgoing arcs; that is why Murphy (2002, ch. 3) finds the interface
algorithm cheaper.

**Complexity.** The in-clique holds all of $I_{t-1}$, so every step costs at least
$\prod_{X \in I} |X|$, and usually more. This is the **entanglement** problem: even when no
variable of slice $t$ depends directly on most of slice $t-1$, after a few steps every interface
variable becomes correlated with every other through the hidden past, so the exact belief state does
not factor (Boyen and Koller, 1998; Murphy, 2002, ch. 3). In general, a DBN with 30 binary interface nodes needs
$2^{30}$ cells per step however sparse its arcs are, unless the interface splits into components that
never interact (or is observed). Time is $O(T \cdot c)$ for $c$ the cost of one
1.5-slice propagation; memory is $O(c)$ for filtering and $O(T \cdot |\alpha|)$ for smoothing (or
$O(\log T)$ checkpoints with the *Island* algorithm, at $O(T \log T)$ time; Binder, Murphy and Russell,
1997).

#### 2.3 Approximate: Boyen–Koller

**The math.** Choose **disjoint** clusters $c_1, \dots, c_k$ that cover the interface. After each exact
step, replace the belief by the product of its cluster marginals, the closest distribution of that
product form in KL divergence (the M-projection; overlapping clusters need a junction-tree-shaped
approximation instead, since a plain product of overlapping marginals is not even normalised):

$$
\tilde{\alpha}_t(I_t) = \prod_{j=1}^{k} \sum_{I_t \setminus c_j} \alpha_t(I_t).
$$

Boyen and Koller (1998) prove that the error does **not** accumulate: because the stochastic transition
*contracts* the KL divergence between two beliefs by a factor $(1-\gamma)$ per step, where $\gamma$ is
the model's mixing rate, the error, in expectation over observation sequences, stays bounded by
roughly $\varepsilon/\gamma$, where $\varepsilon$ is the
error one projection adds. With one cluster per variable it is the *fully factored* approximation.

**Pseudocode.** The interface algorithm, with the in-clique replaced by one clique per cluster, and
after each step:

```text
α ← ∏_j marginal(α, c_j)        # project onto the clusters
```

In UnBBayes terms it is the roll-up of §2.2 with one prior table per cluster instead of one joint, so
the 1.5-slice net no longer needs a complete interface. *(Design inference; not built.)*

#### 2.4 Approximate: particle filtering

**The math.** Represent $\alpha_t$ by $N$ weighted samples (particles) of the whole slice. A step of
*sequential importance resampling* (SIR; Gordon, Salmond and Smith, 1993; Doucet, de Freitas and Gordon,
2001) samples each particle's slice from the transition, weights it by the evidence, then resamples:

$$
\mathbf{x}_t^{(i)} \sim P(\mathbf{X}_t \mid \mathbf{x}_{t-1}^{(i)}),\qquad
w_t^{(i)} = \prod_{Y \in \mathbf{Y}_t} P\big(y \mid \mathrm{pa}(Y)^{(i)}\big),\qquad
\hat{P}(X_t = x \mid \mathbf{y}_{0:t}) = \frac{\sum_i w_t^{(i)}\,[x_t^{(i)} = x]}{\sum_i w_t^{(i)}}.
$$

For a DBN, sampling a slice from the transition and weighting by its evidence **is likelihood weighting
on one slice** (Kanazawa, Koller and Russell, 1995, who also introduced the resampling fix for DBNs as
*survival of the fittest*). The resampling step is what plain likelihood weighting on the unrolled
network lacks: without it, the weights are products over all $T$ slices, and a few particles soon hold
all the weight.

**Pseudocode.**

```text
particles ← N samples of slice 0 from B0, weighted by y_0
for t in 1..T:
    resample N particles with probability ∝ weight     # drop the unlikely, copy the likely
    for each particle: sample slice t given its slice t−1 (forward sampling in topological order),
                        weight ← ∏ P(y_t | parents)          # LW within the slice
    report weighted marginals
```

**The code it would reuse.** UnBBayes's likelihood weighting samples nodes in topological order and
multiplies $P(e \mid \mathrm{pa}(e))$ into a per-trial weight
([`LikelihoodWeightingSampling.simulate`](../../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java)):

```java
protected void simulate(int nTrial) {
    // parents and strides computed once per run (#839)
    int size = samplingNodeOrderQueue.size();
    int[] sampledStates = getSampledStatesBuffer(size);
    byte[] row = sampledStatesMatrix[nTrial];
    for (int i = 0; i < size; i++) {
        TreeVariable node = (TreeVariable) samplingNodeOrderQueue.get(i);
        if (node.hasEvidence()) {
            sampledStates[i] = node.getEvidence();
            probabilityEvidenceGivenParentList[nTrial] *= getProbabilityOfState(i, sampledStates, sampledStates[i]);
        } else {
            sampledStates[i] = getState(getProbabilityMassFunction(i, sampledStates));
        }
        row[i] = (byte) sampledStates[i];
    }
}
```

Where it departs from a particle filter: every trial starts from scratch (no particle state carried
from the previous slice), there is no resampling, findings are hard only (`hasEvidence`, no
likelihoods), and the weight is a `float` product, which underflows on long sequences
(a 100-step sequence with $P(y_t \mid \cdot) \approx 0.3$ gives $0.3^{100} \approx 5 \cdot 10^{-53}$,
below `float`'s smallest normal number, about $1.2 \cdot 10^{-38}$). A particle filter needs the slice
loop and the weight formula from this class, plus a particle store, log or per-step normalised
weights, and resampling.

**Rao-Blackwellisation** (Doucet et al., 2000) samples only part of the state and handles the rest
exactly per particle; mentioned for completeness, not proposed.

### 3. Learning

**Parameters, complete data.** Because the tables are tied across slices, the sufficient statistics
are counts **pooled over all slices and all sequences**: for each $X^i$, count
$(\mathrm{pa}(X_t^i), x_t^i)$ for $t = 1..T$; $B_0$ is learned from the slice-0 rows only (often few,
so a prior or pooling helps). This is ordinary maximum-likelihood or Bayesian (Dirichlet) estimation
on a reshaped data set whose rows are pairs of consecutive slices.

**Parameters, hidden variables or missing data.** EM, with the E-step computing expected counts from
smoothed two-slice marginals $P(\mathbf{X}_{t-1}, \mathbf{X}_t \mid \mathbf{y}_{0:T})$: forward–backward
for HMMs (Baum–Welch), the interface algorithm or the unrolled junction tree for general DBNs
(Ghahramani, 1998; Murphy, 2002, ch. 6).

**Structure.** Friedman, Murphy and Russell (1998) show that the BIC and BDe scores **decompose** into
a score for $B_0$ (from slice-0 data) and a score for $B_\to$ (from consecutive-slice pairs), so the two
are learned separately. Inter-slice arcs always point forward in time, so they cannot create cycles;
only intra-slice arcs need the acyclicity check. With complete data a 2TBN is learned like a BN on the
"pairs" data set, with the constraint that slice-$(t-1)$ nodes have no parents. With hidden variables,
structural EM (Friedman, 1997), which Friedman, Murphy and Russell (1998) already apply to DBNs.

**In UnBBayes** *(recommendation)*: the learning module's K2 already takes a node order; ordering all
slice-$(t-1)$ columns before all slice-$t$ columns and forbidding parents for the former would learn
$B_\to$ from a pairs table without new search code. Not tried.

**Recent tools and work** *(added 2026-12-22)*: pyAgrum's KTBN learner (MIIC, PC or score-based
search, and choice of the order $k$; pyAgrum 3.2.0, 2026) and TS-BOSS, temporal structure learning
at PGM 2026 ([PMLR v343](https://proceedings.mlr.press/v343/castillo-mansilla26a.html), *abstract
read only*), show that DBN structure learning is active work, not only the 1998 results.

## A worked example

The speed model, unrolled for 5 slices, with `Radar` observed in slices 0–2: Fast, Fast, Slow. Slices 3
and 4 have no observation, so their marginals are predictions. Built through UnBBayes's MCP server
(`new_network`, `batch`, then `query`); the network is
[`speed-unrolled-5.net`](dynamic-bayesian-networks/speed-unrolled-5.net). The same numbers come from the
forward–backward recursions and from brute-force enumeration in
[`dbn_speed.py`](dynamic-bayesian-networks/dbn_speed.py) (largest difference between the two Python
methods: $5.6 \cdot 10^{-16}$; between Python and UnBBayes: below $5 \cdot 10^{-5}$, UnBBayes's
`float` tables).

| Query | Static | Low | Mid | High | What it is |
|---|---|---|---|---|---|
| $P(S_0 \mid r_0)$ | 0.0270 | 0.1081 | 0.3784 | 0.4865 | filtering, $t = 0$ |
| $P(S_1 \mid r_{0:1})$ | 0.0025 | 0.0358 | 0.3577 | 0.6040 | filtering, $t = 1$ |
| $P(S_2 \mid r_{0:2})$ | 0.0251 | 0.2350 | 0.4769 | 0.2631 | filtering, $t = 2$ (= smoothing at the last slice) |
| $P(S_0 \mid r_{0:2})$ | 0.0099 | 0.1040 | 0.5112 | 0.3749 | smoothing |
| $P(S_1 \mid r_{0:2})$ | 0.0105 | 0.1245 | 0.5359 | 0.3291 | smoothing |
| $P(S_3 \mid r_{0:2})$ | 0.0461 | 0.2382 | 0.4313 | 0.2844 | prediction, 1 step |
| $P(S_4 \mid r_{0:2})$ | 0.0653 | 0.2383 | 0.3973 | 0.2991 | prediction, 2 steps |

$P(r_{0:2}) = 0.072201$ ($\log = -2.628302$), from both UnBBayes (`probabilityOfEvidence`) and Python.

Three things to read off the table:

- **Filtering vs smoothing.** After two Fast readings the filter thinks High is most likely
  ($P(S_1 = \text{High}) = 0.60$). The Slow reading at $t = 2$ revises that in hindsight to Mid
  (0.54 Mid vs 0.33 High): the vehicle could not have dropped from High to a Slow reading in one step
  as easily as from Mid. Only smoothing sees this.
- **One UnBBayes run gives most of it.** On the unrolled network, one propagation returns rows 3–7
  (smoothing, the last slice's filter, predictions). Filtering $P(S_0 \mid r_0)$ and
  $P(S_1 \mid r_{0:1})$ each need a separate query with less evidence (the second
  `query` in [Appendix A](#a-run-it-yourself)), which is why an *online* filter is a different
  feature from unrolling.
- **Prediction drifts to the stationary distribution.** The transition table is doubly stochastic
  (its columns also sum to 1), so its long-run distribution is uniform; without new data, slices 3 and
  4 move toward $(0.25, 0.25, 0.25, 0.25)$.

### The roll-up by hand, from slice 0 to slice 1

1. Filter slice 0: $\alpha_0 \propto \text{prior} \cdot P(\text{Fast} \mid S) = 0.25 \cdot (0.05, 0.2, 0.7, 0.9)$,
   normalised by $0.25 \cdot 1.85 = 0.4625$: $(0.0270, 0.1081, 0.3784, 0.4865)$. ✓
2. Predict: $\alpha_0 \cdot \text{Trans}$. Mid can be reached from Low, Mid and High:
   $0.1081 \cdot 0.1 + 0.3784 \cdot 0.8 + 0.4865 \cdot 0.1 = 0.3622$; all four:
   $(0.0351, 0.1270, 0.3622, 0.4757)$.
3. Update with Fast: multiply by $(0.05, 0.2, 0.7, 0.9)$ → $(0.00176, 0.0254, 0.2535, 0.4281)$, sum
   $0.7088$ ($= Z_1$), normalised $(0.0025, 0.0358, 0.3577, 0.6040)$. ✓ Same as UnBBayes's query on
   the unrolled network.

That is the whole roll-up: the belief over the interface (here one node) is all that crosses from
one step to the next, and $\log Z_0 + \log Z_1 + \log Z_2 = \log P(r_{0:2})$.

### Approximate filters as the sequence grows

`dbn_speed.py` also compares, at the last slice, likelihood weighting on the **unrolled** network with a
**particle filter** (SIR, resampling every step), both with $N = 1000$ samples. For each length $T$ it
draws 10 observation sequences from the model and runs each method with 10 sampler seeds per
sequence: 100 runs, reported as mean (standard deviation). ESS is the effective sample size,
$(\sum w)^2 / \sum w^2$ (for the particle filter, each run's smallest ESS over its steps); L1 is
$\sum_s |\hat{P}(s) - P(s)|$ against the exact filter. These are Python implementations, not UnBBayes's
classes.

| $T$ | LW ESS | LW L1 error | PF min ESS | PF L1 error |
|---|---|---|---|---|
| 3 | 482.8 (57.3) | 0.039 (0.027) | 609.1 (107.4) | 0.045 (0.030) |
| 10 | 234.7 (62.6) | 0.062 (0.046) | 545.5 (109.5) | 0.047 (0.030) |
| 30 | 36.1 (26.8) | 0.206 (0.162) | 453.1 (52.1) | 0.059 (0.034) |
| 100 | 2.1 (1.3) | 0.808 (0.479) | 418.1 (11.6) | 0.037 (0.028) |

Likelihood weighting on the unrolled network degenerates: by $T = 30$ the 1000 samples are worth
about 36, and by $T = 100$ about 2, with an L1 error of 0.81 out of a maximum 2. The particle filter's
error stays flat. For short sequences the two are within noise (at $T = 3$, 0.045 vs 0.039, with standard
deviations near 0.03); resampling when weights are still balanced adds some variance, which is why
practical filters resample only when the ESS falls below a threshold. **This is the evidence behind option (c) below.** UnBBayes's
`LikelihoodWeightingSampling` uses the same scheme as the Python LW here, so it would degenerate the same
way *(inference from the algorithm, not a run of the Java class)*, and its `float` weights would also
underflow to zero near $T = 100$.

## What other tools offer

Read on 2026-12-09 (pyAgrum, pgmpy, bnlearn and dbnR re-checked 2026-12-22) from each tool's current documentation (links inline). "Online" means the tool
carries a belief forward in time without re-solving the whole history.

| Tool (version read) | Representation | Inference | Learning | File format |
|---|---|---|---|---|
| **pgmpy** 1.1.2 | 2TBN; nodes are `(name, slice)` tuples, intra-slice arcs in slice 0, temporal arcs 0→1 ([source](https://github.com/pgmpy/pgmpy/blob/dev/pgmpy/models/DynamicBayesianNetwork.py)) | `DBNInference`: exact, the interface algorithm after Murphy (2002), with a start junction tree and a 1.5-slice junction tree; `forward_inference`, `backward_inference` ([docs](https://pgmpy.org/api/generated/inference/pgmpy.inference.DBNInference.html)). No online step API, no approximate DBN inference documented | `fit(..., estimator="MLE")` only; no DBN structure learning | No DBN save/load found *(unverified that none exists)* |
| **GeNIe / SMILE** (BayesFusion; version not stated on the pages) | Temporal plate with *init*, *contemporal* and *terminal* areas; temporal arcs of any order; a node with an order-$k$ arc has $k+1$ tables ([GeNIe](https://support.bayesfusion.com/docs/GeNIe/dbns_creatingdbn.html), [SMILE](https://support.bayesfusion.com/docs/SMILE/temporal-definitions.html)) | Unrolls to a temporary static network automatically and solves it; per-slice evidence; a *temporal beliefs* view ([SMILE](https://support.bayesfusion.com/docs/SMILE/unrolling.html)). No filtering or roll-up documented | Parameters by EM; "structure learning … does not allow … dynamic models" ([docs](https://support.bayesfusion.com/docs/GeNIe/learning_dbnparameters.html)) | `.xdsl` with `dynamic="plate"` nodes and a `<dynamic numslices=…>` block of order-$k$ CPTs *(seen in user files, not in an official schema: unverified)* |
| **Hugin** API 9.8 | First-order OOBN class with *temporal clones* ("X at the previous time instant"); clones' tables are the slice-0 prior ([API manual](https://download.hugin.com/webdocs/manuals/api-manual.pdf), ch. 4) | A sliding **time window** of $n$ slices; `h_domain_triangulate_dbn` makes the interface complete so moving the window (filtering with roll-up) and prediction are exact; otherwise **Boyen–Koller** (`h_domain_triangulate_dbn_for_bk`); `h_domain_compute_dbn_predictions`; conditional-Gaussian models give a Kalman filter. Since API 8.0 | EM and adaptation work on DBN domains; DBN structure learning not found *(unverified)* | NET language with `temporal <clone> : <master> { … }` inside classes (manual §13.4) |
| **Netica** (API page 5.04) | Time-delay links on an ordinary net; delay a number, a node or an equation ([docs](https://www.norsys.com/WebHelp/NETICA/X_DBN_Create.htm)) | *Expand time* builds a regular net, then compile as usual ([docs](https://www.norsys.com/WebHelp/NETICA/X_DBN_Compile.htm), [`ExpandNet_bn`](https://www.norsys.com/onLineAPIManual/functions/ExpandNet_bn.html)); no filtering found | Netica's ordinary learning on the expanded net *(unverified)* | `.dne` with `delays = (…)` per node; UnBBayes's own [`DneIO`](../../../src/main/java/unbbayes/io/DneIO.java) parses it and refuses non-zero delays ([#113](https://github.com/UnBBayes/unbbayes/issues/113)) |
| **dbnR** 0.8.0 (R, on bnlearn) | Gaussian DBNs of any Markov order ([CRAN](https://cran.r-project.org/package=dbnR)) | Exact via the equivalent multivariate Gaussian, or particle filtering via bnlearn; forecasting ([GitHub](https://github.com/dkesada/dbnR)) | **Structure learning**: DMMHC and two particle-swarm methods; `fold_dt` builds the lagged data set | R objects; no file format documented |
| **bnlearn** 5.3 | No native DBN on the front page ([site](https://www.bnlearn.com/)); used through lagged variables *(unverified)* | — | — | — |
| **pyAgrum** 3.5.1 (KTBN since 3.2.0) | k-order DBN (KTBN) with initial, transition and atemporal parts; the older `lib.dynamicBN` (`A0`/`At` names, `unroll2TBN`) is deprecated ([3.2.0 news](https://pyagrum.gitlab.io/news/3.2.0/), [KTBN model](https://pyagrum.readthedocs.io/en/latest/KTBNModel.html)) | `KTBNInference`: exact forward interface algorithm generalised to order k, one window junction tree reused from slice k, backward pass for smoothing, soft evidence, interventions, log-likelihood ([docs](https://pyagrum.readthedocs.io/en/latest/KTBNInference.html)); no approximate DBN inference documented | `KTBNLearner`: structure (MIIC, PC, FCI, hill climbing, tabu; BIC/AIC/BDeu/fNML) and parameters; `KTBNAdaptiveLearner` also picks k ([docs](https://pyagrum.readthedocs.io/en/latest/KTBNLearner.html)) | No DBN-specific format found *(unverified)* |
| **BayesiaLab** (the 2012 request's example) | Two slices with temporal arcs; a *Time* variable for time-varying tables ([guide](https://www.bayesia.com/bayesialab/user-guide/menus/tools/dynamic-bayesian-networks)) | Junction tree is exact for static nets but "returns approximate results for dynamic networks"; particle filtering; temporal simulation | Temporal indices constrain structure learning ([guide](https://www.bayesia.com/bayesialab/user-guide/menus/edit/edit-temporal-indices)) | `.xbl` *(unverified)* |
| **BNT** (Matlab, reference implementation, docs 2001) | 2TBN (`mk_dbn`) | Engines for the unrolled junction tree, slice pairs (interface), frontier, HMM, Boyen–Koller, Kalman ([usage](https://www.cs.ubc.ca/~murphyk/Bayes/usage_dbn.html), [engines](https://github.com/bayesnet/bnt/tree/master/BNT/inference/dynamic)); "only offline smoothing" | `learn_params_dbn_em`, `learn_struct_dbn_reveal` | Matlab objects |

**What the table says.** Three families:

1. **Template + unroll** (GeNIe, Netica, BayesiaLab's editing model, and pyAgrum's deprecated `lib.dynamicBN`). The common floor; the
   user gets per-slice evidence and a "beliefs over time" view. GeNIe is the most complete editor
   (any order, init and terminal areas, EM learning).
2. **Template + exact interface algorithm** (pgmpy, BNT, pyAgrum's KTBN since 3.2.0, Hugin). pyAgrum
   generalises it to order k and adds smoothing, soft evidence and interventions. Hugin is the only
   one documented with a user-facing sliding window plus Boyen–Koller as the fallback; that is the
   design option (b) follows.
3. **Learning from time series**: parameter learning in GeNIe (EM), Hugin (EM), pgmpy (MLE) and
   pyAgrum; **structure** learning in pyAgrum (KTBN, including choosing the order), dbnR (Gaussian)
   and BNT; constrained learning in BayesiaLab.

**Formats.** Every tool that saves a DBN uses its own extension: GeNIe's `<dynamic>` block in `.xdsl`,
Hugin's `temporal` declarations in NET classes, Netica's `delays` in `.dne`. pyAgrum's deprecated
`lib.dynamicBN` used only names. There is no shared standard, so interchange is per tool (see [Formats](#formats) for UnBBayes).

## What UnBBayes has today

### MEBN recursive time-step models

Since the MEBN plug-in's early versions, a resident node can depend on itself at an earlier time step:
`Speed(t)` with the input node `Speed(tPrev)`, and context nodes that order the `TimeStep` entity
([the wiki page](../../wiki/dynamic-recursive-models-in-unbbayes-mebn.md)). A query grounds a
**situation-specific Bayesian network** (SSBN) that is the unrolled network for the time steps in the
knowledge base, and the junction tree answers it. The wiki page's check (2026-12-04) reproduced
`Speed(T1)` = Low .1, Mid .8, High .1 and `Speed(T2)` = Static .01, Low .16, Mid .66, High .17 from
`Speed(T0) = Mid`.

What this gives users: unrolling for a fixed horizon, plus everything MEBN adds that a DBN lacks
(several entities, each with its own time line; first-order context constraints). What it does not
give: an online filter (each query regrounds from the knowledge base; there is no belief carried
forward), a 2TBN view, or learning from time-series data. Its cost is the MEBN learning curve
(PR-OWL, ordinary variables, context nodes, an ordered entity) for a user who only wants a Markov
chain.

### SSMSBN: MEBN to MSBN

The plug-in [`unbbayes.prs.mebn.ssbn.ssmsbn`](../../../modules/unbbayes.prs.mebn.ssbn.ssmsbn) (v1.0.0,
depends on the MEBN and MSBN plug-ins) builds the SSBN with Laskey's algorithm and turns it into a
**multiply-sectioned BN** (MSBN): one section per MFrag, with input nodes shared between sections
([`SSMSBNBuilderLocalDistribution.convertSsbnIntoMsbn`](../../../modules/unbbayes.prs.mebn.ssbn.ssmsbn/src/main/java/unbbayes/prs/mebn/ssbn/extension/ssmsbn/SSMSBNBuilderLocalDistribution.java)):

```java
for (SimpleSSBNNode node : nodeList) {
    // FIXME - ROMMEL - change the name of the MFragInstance so that it is unique!!!
    // We might have more than one instance of the same MFrag. Here we are putting everything together.
    String key = node.getMFragInstance().getMFragOrigin().getName();
    // … add node and its parents (that are in the SSBN) to the section named key
}
```

**It is not a time-slice decomposition.** Sections are keyed by the MFrag's *name*, so every grounded
instance of one MFrag lands in the same section, and in a recursive model `Speed(T0)`, `Speed(T1)`
and `Speed(T2)` all come from the same MFrag. A time-recursive model therefore becomes one big
section per MFrag, not one section per step; the code's own FIXME says so. An input node's table is set
uniform in its section so the MSBN takes its distribution from the section that owns it. The plug-in's
only test is `LaskeySSMSBNGeneratorNoInitializationTest`. *(From reading the code; not run on a
recursive model.)* If the key were the MFrag *instance* (one per time step), sections would be slices
and the MSBN's linked junction forest would pass messages between consecutive slices through the
shared `Speed` nodes, which is close to the interface idea, but still for a fixed, unrolled horizon.

### OOBN classes chained as time slices

The [OOBN tutorial](../../tutorials/oobn.md) builds `HarmPotentialST4T3` from three instances of a
`DistanceTimeslice` class, each feeding its `DistFromOwn` output to the next instance's
`DistFromOwnPrev` input. That is a hand-made unrolling of a 2TBN: the class is the template, its input
node the previous slice's interface. Compiling turns the OOBN into an MSBN with one section per
instance. This is close to how Hugin models DBNs (see [Other tools](#what-other-tools-offer)), but in
UnBBayes the user wires every instance by hand, and there is no "repeat k times" or filtering.

### The core: junction tree, sampling, actions, files

| Part | What it gives a DBN feature | What is missing |
|---|---|---|
| [`JunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java) | Exact inference on any unrolled network; likelihood evidence (virtual nodes); P(e) | An interface-aware elimination order; a roll-up step |
| [`JunctionTree.initBeliefs`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java), `getCliquesContainingAllNodes` | Re-initialise from changed CPTs without recompiling; find the clique holding the interface | A public way to mark the tree uninitialised (`setInitialized` is `protected`; package access fails across the plug-in class loader, #582) |
| `triangulate` with decision nodes last | A working precedent for constrained elimination | A constraint for "interface nodes together" |
| [`LikelihoodWeightingSampling`](../../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java) | Forward sampling and evidence weights over a whole network (could be run on one slice) | Particle state, resampling, log weights, likelihood findings |
| [`unbbayes.prs.hybridbn`](../../../src/main/java/unbbayes/prs/hybridbn/) (`ContinuousNode`, `GaussianMixture`) | Continuous node types exist | No continuous inference: `GaussianMixture` is deprecated and never implemented propagation ([algorithms reference](../../reference/algorithms.md#continuous-nodes), #159). A Kalman filter or switching model needs new inference code |
| [Action layer](../design/action-layer.md) (`unbbayes.actions`) | One place to add `unroll`, `filter_step`, `smooth` so the editor, MCP server and assistant all get them | The actions |
| `.net` (Hugin NET), XMLBIF and `.dne` readers/writers | Save the unrolled network today; `DneIO` already parses Netica's `delays` (and refuses non-zero ones, #113) | No temporal information written in any format; `NetIO` has no `temporal` clones |

**A false friend.** The NoisyMax plug-in's
[`NoisyMaxTemporalFactorizationHandler`](../../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/src/main/java/unbbayes/util/extension/bn/inference/NoisyMaxTemporalFactorizationHandler.java)
and `ITemporalFactorizationNode` are about the *temporal transformation* of causal-independence
models (Heckerman, 1993), a way to factor a noisy-MAX table into a chain of small tables. They have
nothing to do with time series.

## Options for native support

All sizes are rough: **S** ≈ under a week of agent work plus review, **M** ≈ two to four weeks,
**L** ≈ more than a month. *(Estimates, not measured.)*

### (a) A 2TBN editor that unrolls to an ordinary BN

**What users get.** Mark nodes as "previous slice" copies (or draw temporal arcs with a lag of 1)
in the normal BN editor; give a horizon $k$; get an ordinary network with $k$ slices, named
`X_0 … X_{k-1}`, that every existing feature (junction tree, sampling, evaluation, MCP, assistant)
handles. Evidence per slice, with a per-slice table view. Optional $B_0$ tables for slice 0. This is
what GeNIe's temporal plates and pyAgrum's (now deprecated) `unroll2TBN` give (see [Other tools](#what-other-tools-offer)).

- **Size:** M. Model (temporal flag and lag on arcs, slice-0 tables), unroll function, editor affordances,
  file round trip, actions (`unroll`), tests. A good first slice: read Netica `.dne` files with
  `delays` as 2TBNs (`DneIO` already parses them and today refuses them).
- **Dependencies:** core only. Learning reuse (pairs data set) is an optional follow-up.
- **Risks:** file format (no standard; see [Formats](#formats)); editor UX for the template (a
  "slice t − 1" lane, or a node property); large $k$ makes big networks the editor draws slowly
  (display the template, not the unrolled net); users expect online filtering and get batch inference.

### (b) Online filtering with roll-up (the interface algorithm)

**What users get.** Step through time: enter this step's evidence, see filtered marginals and
$P(\mathbf{y}_t \mid \mathbf{y}_{0:t-1})$, advance, repeat, with constant memory; optional fixed-lag
smoothing and $k$-step prediction. An action `filter_step` in the MCP server makes this usable from
scripts and the assistant ("track this sensor stream").

- **Size:** M, given (a)'s template. The 1.5-slice network, interface completion, a public way to
  re-initialise the junction tree (today `JunctionTree.setInitialized` is `protected`), the roll-up
  through `initBeliefs`, tests against unrolled-JT answers (the worked example is the first test case).
- **Dependencies:** (a) for the model; the junction tree; likelihood evidence on the junction tree,
  fixed in [#814](https://github.com/UnBBayes/unbbayes/issues/814) (PR #860), since sensor data often
  comes as likelihoods.
- **Risks:** interface size (entanglement) makes some models infeasible; float tables accumulate
  rounding over long runs (normalise every step, consider double cells, cf. #847); smoothing needs a
  backward pass and stored beliefs, which is more work than filtering.

### (c) Approximate filtering via the sampling plug-in

**What users get.** A particle filter for models whose interface is too large for (b), from the same
template.

- **Size:** S–M. Per-slice sampling and weighting exist; add particle state, log weights, resampling
  (multinomial or systematic, ESS-triggered), likelihood findings.
- **Dependencies:** (a); the core sampling classes (`unbbayes.simulation.likelihoodweighting`) and the
  `unbbayes.simulation.likelihoodweighting.inference` module
  ([#839](https://github.com/UnBBayes/unbbayes/issues/839), merged, sped up their parent look-ups).
- **Risks:** the simulation above shows that **reusing likelihood weighting unchanged on an unrolled
  network fails** (ESS 2 of 1000 at $T = 100$); without resampling, this option is worse than nothing
  because it looks like it works on short tests. Monte Carlo error needs to be shown to users.
  Boyen–Koller is a cheaper deterministic alternative once (b) exists.

### (d) Better MEBN-to-DBN bridging

**What users get.** Two directions. *MEBN → DBN:* recognise a recursive MFrag over an ordered entity
and export it as a 2TBN, so a MEBN model gets online filtering from (b). *SSMSBN:* key sections by MFrag
instance so a recursive SSBN becomes one section per time step (the FIXME above; filed as #352).

- **Size:** S for the SSMSBN key fix (but it needs tests the plug-in lacks); M for MEBN → 2TBN export.
- **Dependencies:** (a) and (b) for export to be useful; the MEBN plug-in, which is large and has open
  issues of its own.
- **Risks:** few users (the MEBN plug-in's audience); MEBN models can have several ordered entities and
  context constraints a 2TBN cannot express, so export is partial by design.

### Formats

There is no standard DBN file format. XMLBIF has none; each tool extends its own format (see
[Other tools](#what-other-tools-offer)). UnBBayes writes Hugin's `.net` for BNs, and its OOBN plug-in
([`DefaultOOBNIO`](../../../modules/unbbayes.prs.oobn/src/main/java/unbbayes/io/oobn/impl/DefaultOOBNIO.java))
writes Hugin-style `class` files with `instance` declarations. *Recommendation:* store a 2TBN the way
Hugin does, as a class with `temporal <clone> : <master>` declarations (Hugin API manual §13.4). That
gives Hugin interchange for free and keeps one dialect. Two alternatives, both weaker: UnBBayes-specific
node attributes in a plain `.net` (other tools ignore them, so the file opens as a static BN, but nobody
else can read the template), or pyAgrum-style names (`X0`/`Xt`), which need no format change but are
fragile (a node called `Rt` is ambiguous). [`NetIO`](../../../src/main/java/unbbayes/io/NetIO.java) has no
`temporal` or `class` handling today, so this is new parser work. **Netica** is the cheap way in:
[`DneIO`](../../../src/main/java/unbbayes/io/DneIO.java) already parses `delays` and, since
[#113](https://github.com/UnBBayes/unbbayes/issues/113), refuses a non-zero delay with "UnBBayes does
not support dynamic networks". Reading those files as 2TBNs is a small, testable first task of option
(a).

## Recommendation

*Recommendation, accepted 2026-12-09 (see the box under the Summary).* **Keep #289 open as the
umbrella; (a), then (b), then (c) only on demand.** Close the SourceForge request's literal ask ("evaluate DBNs like
BayesiaLab") when (a) ships.

Why this order:

1. **(a) is the floor every other option stands on**, and alone it already covers the 2012 request
   (build and evaluate a DBN for a fixed horizon) with no new inference code. The worked example
   shows that the existing junction tree gives correct filtering, smoothing and prediction on an
   unrolled network.
2. **(b) is what makes it a DBN tool rather than a BN with copies.** It is also the best Research
   Corner material (a follow-up note with before/after evidence) and reuses existing hooks
   (`initBeliefs`, constrained triangulation).
3. **(c) is cheap but only worth it with resampling**, and only once someone has a model with a large
   interface; until then (b) is exact and fast enough.
4. **(d) second:** MEBN already gives its users unrolling; bridging helps a smaller group.

**Where it fits the plan.** Decided: `core-dbn-1` builds (a)'s model and unroll (#1177), then (b)
(#1180), then (a)'s editor (#1179), with #1305 as the acceptance case. Formats (#1178), approximate
filtering (#1181) and the MEBN bridge (#1183) are not yet in a release. Learning a 2TBN (#1182) waits
for the learning strategy's phase 5, which defers dynamic-BN learning.

**Evidence that would change it.**

- **Users with long, streaming data** (sensor tracking, monitoring) asking for it → do (b) before
  polishing (a)'s editor.
- **Users with large models** (interfaces of 20+ binary variables) → (c) or Boyen–Koller earlier.
- **Most DBN users already in MEBN** (issues, forum, citations of the wiki page) → (d) first.
- **Users with continuous or irregular-time data** → none of these; a Kalman/hybrid or CTBN
  feature, which is a different, larger project.
- **A measurement showing unrolled junction-tree inference is too slow at realistic horizons** (say
  $T = 1000$ for a 20-node slice) → (b) moves ahead of (a)'s editor work. This is cheap to measure once
  (a)'s unroll function exists.
- **pgmpy or pyAgrum interop becoming a goal** (the web platform, Python users) → pick their naming and
  format conventions for (a) from the start. pyAgrum's KTBN (initial, transition and atemporal parts,
  order k) is the closest open-source model to copy for (a) and #1182.

## Exercises

1. **Roll up once more, then look back.** Continue [the hand roll-up](#the-roll-up-by-hand-from-slice-0-to-slice-1)
   to slice 2 with the Slow reading and check $P(S_2 \mid r_{0:2})$ against the table. Then compute the
   backward message $\beta_1(s) = \sum_{s'} P(s' \mid s)\,P(\text{Slow} \mid s')$ and the smoothed
   $P(S_1 \mid r_{0:2}) \propto \alpha_1 \beta_1$. *Hint:* $\beta_1(\text{High})$ is small because High
   rarely leads to a Slow reading in one step.
2. **The interface.** A 2TBN has two hidden chains with no arcs inside a slice:
   $A_{t-1} \to A_t$, $C_{t-1} \to C_t$, plus one cross arc $A_{t-1} \to C_t$, and one observation
   $Y_t$ with parents $A_t$ and $C_t$. What is the outgoing interface? $A_t$ and $C_t$ have no path
   inside a slice; why does exact filtering still need a joint table over both? *Hint:*
   entanglement; what does observing $Y_t$ do to $A_t$ and $C_t$, and what does the cross arc carry
   forward?
3. **Read the code.** In [`LikelihoodWeightingSampling.simulate`](../../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java),
   list the three changes a particle filter needs. Which one fixes the ESS collapse in the table above?
4. **Design.** Sketch the `filter_step` action's arguments and result for the action layer. What
   should happen when the user enters evidence on a slice that is already rolled up?

## Further reading

- Murphy, K. (2002), the thesis below: the reference for everything in this note, chapters 2–3 and 6.
- Koller and Friedman (2009), *Probabilistic Graphical Models*, ch. 6 (representation) and 15
  (inference in temporal models).
- Russell and Norvig, *Artificial Intelligence: A Modern Approach*, ch. "Probabilistic reasoning over
  time": the gentlest introduction to filtering, smoothing and particle filters.
- The [junction tree note](junction-tree.md) and the
  [performance study](../performance/inference-performance.md) for the machinery reused here.

## References

- Binder, J., Murphy, K., Russell, S. (1997). Space-efficient inference in dynamic probabilistic
  networks. *IJCAI-97*.
- Boyen, X., Koller, D. (1998). Tractable inference for complex stochastic processes. *UAI-98*, 33–42.
- Dean, T., Kanazawa, K. (1989). A model for reasoning about persistence and causation.
  *Computational Intelligence* 5(3), 142–150.
- Doucet, A., de Freitas, N., Gordon, N. (eds.) (2001). *Sequential Monte Carlo Methods in Practice*.
  Springer.
- Doucet, A., de Freitas, N., Murphy, K., Russell, S. (2000). Rao-Blackwellised particle filtering for
  dynamic Bayesian networks. *UAI-00*, 176–183.
- Friedman, N. (1997). Learning belief networks in the presence of missing values and hidden
  variables. *ICML-97*.
- Friedman, N., Murphy, K., Russell, S. (1998). Learning the structure of dynamic probabilistic
  networks. *UAI-98*, 139–147.
- Ghahramani, Z. (1998). Learning dynamic Bayesian networks. In Giles and Gori (eds.), *Adaptive
  Processing of Sequences and Data Structures*, LNCS 1387, 168–197. Springer.
- Gordon, N., Salmond, D., Smith, A. (1993). Novel approach to nonlinear/non-Gaussian Bayesian state
  estimation. *IEE Proceedings F* 140(2), 107–113.
- Heckerman, D. (1993). Causal independence for knowledge acquisition and inference. *UAI-93*.
- Kanazawa, K., Koller, D., Russell, S. (1995). Stochastic simulation algorithms for dynamic
  probabilistic networks. *UAI-95*.
- Kjærulff, U. (1992). A computational scheme for reasoning in dynamic probabilistic networks.
  *UAI-92*, 121–129.
- Kjærulff, U. (1995). dHugin: a computational system for dynamic time-sliced Bayesian networks.
  *International Journal of Forecasting* 11(1), 89–111.
- Koller, D., Friedman, N. (2009). *Probabilistic Graphical Models: Principles and Techniques*. MIT
  Press.
- Murphy, K. (2002). *Dynamic Bayesian Networks: Representation, Inference and Learning*. PhD
  thesis, University of California, Berkeley.
- Nodelman, U., Shelton, C., Koller, D. (2002). Continuous time Bayesian networks. *UAI-02*, 378–387.
- Rabiner, L. (1989). A tutorial on hidden Markov models and selected applications in speech
  recognition. *Proceedings of the IEEE* 77(2), 257–286.
- Zweig, G. (1996). *A forward-backward algorithm for inference in Bayesian networks and an empirical
  comparison with HMMs*. MS report, University of California, Berkeley.

Tool documentation is linked inline in [What other tools offer](#what-other-tools-offer), read on
2026-12-09.

## Appendix

### A. Run it yourself

**Python** (standard library only), from this note's folder:

```bash
python3 dynamic-bayesian-networks/dbn_speed.py
```

It prints the worked example's filtering, smoothing and prediction tables, the enumeration check, and
the likelihood weighting vs particle filter table (about 9 s on an M-series Mac). The output of the
run used here is [`dbn_speed-output.txt`](dynamic-bayesian-networks/dbn_speed-output.txt).

**UnBBayes**, through the MCP server: copy
[`speed-unrolled-5.net`](dynamic-bayesian-networks/speed-unrolled-5.net) into a folder the server may
read (by default `~/Documents/UnBBayes`), open it with `open_network`, then

```json
{"tool": "query", "evidence": {"Radar0": "Fast", "Radar1": "Fast", "Radar2": "Slow"},
 "targets": ["Speed0", "Speed1", "Speed2", "Speed3", "Speed4"]}
{"tool": "query", "evidence": {"Radar0": "Fast", "Radar1": "Fast"}, "targets": ["Speed1"]}
```

or open the file in the editor, enter the findings and propagate. The run used for this note returned
`probabilityOfEvidence` 0.072200954 for the first query and 0.32781252 for the second.

## Change log

- 2026-12-09: first draft, for the decision on #289.
- 2026-12-22: freshness pass (#1233): pyAgrum KTBN (exact interface algorithm and learning since 3.2.0); decision and `core-dbn-1` plan; `setInitialized` callers and #582; likelihood-weighting excerpt after #839; continuous-node status; versions.
