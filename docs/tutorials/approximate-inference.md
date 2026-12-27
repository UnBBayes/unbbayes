# Approximate inference: logic sampling, likelihood weighting and Gibbs

The junction tree that UnBBayes uses by default gives *exact* probabilities. On large or densely connected
networks it can need too much memory. Sampling algorithms trade exactness for size: they simulate many cases
from the network and *estimate* each probability by counting. This tutorial runs the three sampling plug-ins
on the *Asia* network and compares every estimate with the exact value: **logic sampling** simulates cases,
**likelihood weighting** answers a question with evidence, and **Gibbs sampling** answers it with Markov
chains, and checks its own answer. It takes about fifteen minutes.

*Em português: [Inferência aproximada](../pt/inferencia-aproximada.md).
Without the editor, from Java code: [Approximate inference with the API](approximate-inference-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): this tutorial uses the same network and the
same question, the chance of lung cancer after a positive X-ray (exactly 48.87 %).

<!-- tutorial-test: unbbayes.docs.ApproximateInferencePageTest -->
<!-- The test redoes every step with the same seed as the screenshots, then reads the three tables and the
     samples excerpt from this page and from docs/pt/inferencia-aproximada.md and checks them (#416, #443). -->

!!! success "Checked by a test"
    Every number on this page is checked on each build by
    [`ApproximateInferencePageTest`](../../modules/unbbayes.simulation.sampling.GibbsSampling/src/test/java/unbbayes/docs/ApproximateInferencePageTest.java):
    the exact values against the junction tree, the sampled values by sampling again with the same seed, and
    the distance between the two against the tolerance this page states. See [Tutorials](index.md) for the
    others.

## Install the sampling plug-ins

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download these three ZIPs and unzip
each into the `plugins/` folder of your UnBBayes folder:

- `unbbayes.simulation.montecarlo.sampling-<version>-dist.zip`: logic sampling. The other two need it.
- `unbbayes.simulation.likelihoodweighting.inference-<version>-dist.zip`: likelihood weighting.
- `unbbayes.simulation.sampling.GibbsSampling-<version>-dist.zip`: Gibbs sampling.

Start UnBBayes again. A **Sampling** menu appears with **Logic Sampling**, **Likelihood Weighting Sampling**
and **Gibbs Sampling**, and the **Global Option** dialog of the network editor lists **Likelihood weighting**
and **Gibbs** next to **Junction tree**.

## Random numbers and this page

Sampling draws random numbers, so two runs give slightly different results. The GUI has no option to fix
the random seed ([#551](https://github.com/UnBBayes/unbbayes/issues/551)), so **your numbers will differ a
little from the ones below**. To keep this page and its screenshots the same on every build, the program that
takes the screenshots sets the seed 417 inside UnBBayes, and the test uses the same seed. From Java you can
set it yourself: see [the API page](approximate-inference-api.md).

How far can your numbers be from the exact ones? Each table states a tolerance. It comes from 200 runs with
200 different seeds: the tolerance is a little above the largest difference seen in those runs, so your run
should stay inside it.

## 1. Simulate cases with logic sampling

Logic sampling (also called forward or Monte Carlo sampling) draws one case at a time: first the nodes
without parents, from their probabilities, then each child from its table, given the states just drawn for
its parents. Each case is a patient the network could produce.

1. Choose **Sampling > Logic Sampling**.
2. In the file dialog, open `asia.net` (in the `examples/bn/net/` folder of your UnBBayes folder).
3. The **Sampling / Simulation** window asks for the sample size. Type `10000` and click **OK**.

![The Sampling / Simulation window: Sample size 10000 and an OK button](../assets/tutorials/approximate-inference/light/01-sample-size.png#only-light)
![The Sampling / Simulation window: Sample size 10000 and an OK button](../assets/tutorials/approximate-inference/dark/01-sample-size.png#only-dark)

4. In the save dialog, name the file `samples.txt` and click **Save**. UnBBayes says
   *File with sampled states saved successfully*; click **OK**, and the **Sampling / Simulation** window
   closes.

![The message: File with sampled states saved successfully](../assets/tutorials/approximate-inference/light/02-saved.png#only-light)
![The message: File with sampled states saved successfully](../assets/tutorials/approximate-inference/dark/02-saved.png#only-dark)

`samples.txt` has one column per node, in the order they were sampled (parents first), and one case per line,
separated by tabs:

```text title="samples.txt (first lines)"
A	S	B	L	T	E	X	D
no	no	no	no	no	no	no	no
yes	yes	yes	no	no	no	no	yes
no	yes	no	no	no	no	no	no
```

Open it in a spreadsheet and count, for each node, the cases with `yes`. The share of cases is close to the
exact probability:

| Node | Exact | In the cases |
|---|---|---|
| A | 1.00 % | 0.93 % |
| S | 50.00 % | 49.02 % |
| T | 1.04 % | 0.76 % |
| L | 5.50 % | 5.33 % |
| B | 45.00 % | 45.21 % |
| E | 6.48 % | 6.06 % |
| X | 11.03 % | 10.44 % |
| D | 43.60 % | 43.52 % |

**Tolerance: 2 points.** With 10,000 cases, a share has a standard error of at most 0.5 points (for a 50 %
probability); in the 200 runs the largest difference was 1.63 points. Ten times more cases make the error
about three times smaller.

Such a file is also data: you can [learn a network from it](learning.md) and see how close the learned
network comes to *Asia*. **Likelihood Weighting Sampling** and **Gibbs Sampling** in the same menu write the
same kind of file with their own algorithm.

Logic sampling can also answer a question with evidence, by keeping only the cases that agree with it. But
only 11 % of the cases have `X = yes`, so 89 % of the work is thrown away, and with rarer evidence almost all
of it. The next two algorithms don't throw cases away.

## 2. Likelihood weighting

Likelihood weighting does not draw the evidence nodes: it sets them to the observed state, draws the other
nodes as logic sampling does, and gives each case a *weight*, the probability of the evidence given the states
drawn for its parents. A case where `E = yes` gets weight 0.98, because `P(X = yes | E = yes) = 0.98`; a case
where `E = no` gets 0.05. The estimate of a probability is the weighted share of cases.

Evidence can also say that a node is **not** in a state: hold **Ctrl** (**⌘** on a Mac) and double-click the state. Such a
node is drawn among its other states, and the weight is the sum of their probabilities. For example, if X is not `yes`, the
probability that L is `yes` is only 0.12 %.

**Uncertain evidence** gives a number to each state instead of choosing one. The node is then drawn in proportion to its
probabilities times these numbers, and the weight is the sum of the products. If the numbers depend on other nodes, use
likelihood weighting or the junction tree: Gibbs sampling refuses such evidence with a message.

!!! warning "UnBBayes 4: wrong numbers for these two kinds of evidence"
    Up to UnBBayes 4.54.0, likelihood weighting and Gibbs sampling took "not `yes`" for "`yes`", and uncertain evidence for the
    first state. Nothing said so ([#4260](https://github.com/UnBBayes/unbbayes/issues/4260)): with "X is not `yes`", L is `yes`
    with about 49 %. Use the junction tree for such evidence there.

1. Open `asia.net` (**File > Open**).
2. Click the **Global Option** button (the gear in the editor toolbar). On the **Inference Algorithm** tab,
   choose **Likelihood weighting**. Keep the sample size, 100000, and click **Confirm**.

![The Global Option dialog: Likelihood weighting chosen, sample size 100000](../assets/tutorials/approximate-inference/light/03-options-lw.png#only-light)
![The Global Option dialog: Likelihood weighting chosen, sample size 100000](../assets/tutorials/approximate-inference/dark/03-options-lw.png#only-dark)

3. Click **Compile**. UnBBayes samples 100,000 cases instead of building a junction tree.
4. In the evidence tree, under **X**, double-click **yes**, then click **Propagate evidence**. UnBBayes samples
   again, with the evidence.

![After X = yes and Propagate evidence with likelihood weighting: L is yes with 48.82%](../assets/tutorials/approximate-inference/light/04-lw.png#only-light)
![After X = yes and Propagate evidence with likelihood weighting: L is yes with 48.82%](../assets/tutorials/approximate-inference/dark/04-lw.png#only-dark)

The probability of `yes` of each node given `X = yes`:

| Node | Exact | Likelihood weighting |
|---|---|---|
| A | 1.32 % | 1.38 % |
| S | 68.78 % | 69.25 % |
| T | 9.24 % | 9.29 % |
| L | 48.87 % | **48.82 %** |
| B | 50.63 % | 50.34 % |
| E | 57.60 % | 57.63 % |
| D | 64.08 % | 63.57 % |

**Tolerance: 1.5 points.** In the 200 runs the largest difference was 1.13 points. The weights make the
estimate noisier than 100,000 unweighted cases would be, because a few heavy cases count more than many
light ones; the rarer the evidence, the noisier.

The sampling stops after 60 seconds, even if there are samples left. The status line then says so, for example *Sampling
stopped after 60 seconds, with 1,234,567 of 3,000,000 samples*, and the numbers come from the samples that were drawn.

!!! warning "UnBBayes 4: wrong numbers after 60 seconds"
    Up to UnBBayes 4.54.0, the samples that weren't drawn in time counted as cases with every node in its first state. The
    numbers were wrong, and nothing said so ([#4259](https://github.com/UnBBayes/unbbayes/issues/4259)). If **Compile** or
    **Propagate evidence** takes 60 seconds or more there, choose a smaller sample size.

## 3. Gibbs sampling

Gibbs sampling is a Markov chain: it starts from one case that agrees with the evidence and then changes one
node at a time, drawing its new state given the current states of its *Markov blanket* (its parents, its
children and their other parents). After many steps, the chain visits each case about as often as its
probability, if it can reach every case.

*Asia* has a trap for such a chain. Node **E**, *Tuberculosis or cancer*, is `yes` exactly when T or L is
`yes`: a *deterministic* node, with probabilities 0 and 1. From a case with `T = no`, `L = no` and `E = no`, the
chain can't change L alone (given `E = no`, L must be `no`), and it can't change E while T and L are `no`. A
chain that changes one node at a time stays where it started, whatever the sample size. Before version 1.3 of
the plug-in that is what happened: lung cancer came out at 0 % in most runs, without a warning
([#550](https://github.com/UnBBayes/unbbayes/issues/550)).

UnBBayes now avoids the trap in three ways:

- **Blocks.** Each step draws a node *together with* its children without evidence, and with the other parents
  of its children with evidence, from their joint distribution. L and E change together, so the chain can move
  from `L = no, E = no` to `L = yes, E = yes` in one step.
- **Several chains.** Four chains start from different cases that agree with the evidence. The first half of
  each chain is thrown away (the *burn-in*), as it still remembers its start.
- **A check.** The chains must agree. UnBBayes compares them with the *R-hat* statistic (1 when they agree,
  larger when they don't) and measures the *standard error* of every estimate. It stops sampling once R-hat is
  at most 1.01 and every standard error is at most half a point, or at the sample size, an upper limit.

1. Click **Return to edit mode** (the pencil in the toolbar).
2. Click **Global Option** and choose **Gibbs**. Keep the defaults: sample size 1000000 (an upper limit) and 4
   chains. Click **Confirm**.

![The Global Option dialog: Gibbs chosen, sample size 1000000, 4 chains](../assets/tutorials/approximate-inference/light/05-options-gibbs.png#only-light)
![The Global Option dialog: Gibbs chosen, sample size 1000000, 4 chains](../assets/tutorials/approximate-inference/dark/05-options-gibbs.png#only-dark)

3. Click **Compile**, then double-click **yes** under **X** and click **Propagate evidence**.

![After X = yes and Propagate evidence with Gibbs: L is yes with 48.7%](../assets/tutorials/approximate-inference/light/06-gibbs.png#only-light)
![After X = yes and Propagate evidence with Gibbs: L is yes with 48.7%](../assets/tutorials/approximate-inference/dark/06-gibbs.png#only-dark)

The probability of `yes` of each node given `X = yes`:

| Node | Exact | Gibbs |
|---|---|---|
| A | 1.32 % | 1.31 % |
| S | 68.78 % | 68.75 % |
| T | 9.24 % | 9.06 % |
| L | 48.87 % | **48.70 %** |
| B | 50.63 % | 50.67 % |
| E | 57.60 % | 57.50 % |
| D | 64.08 % | 63.97 % |

**Tolerance: 2 points.** In the 200 runs the largest difference was 1.49 points, and the chains agreed in every
run. On *Asia* they stop long before the upper limit, in a few hundredths of a second.

If the chains don't agree, or an estimate is still too uncertain when the sample size runs out, UnBBayes shows
a warning, *Gibbs sampling did not converge: these probabilities may be wrong*, with the largest R-hat and
standard error. Then raise the sample size, or use the junction tree.

The **Chains** field of **Global Option** can also be set to 1: that runs the single chain of the old plug-in,
one node at a time, without blocks or a check. Try it on *Asia*: lung cancer goes back to 0 %, and no warning
says so.

## Which one to use

- **Junction tree** whenever it fits in memory: it is exact, and on *Asia* it is instant.
- **Likelihood weighting** for large networks where the evidence is not too unlikely. Raise the sample size
  until the numbers stop moving.
  If no sample agrees with the evidence, it says that the evidence is impossible or too unlikely, and shows no numbers.
- **Gibbs** for large networks, also with deterministic nodes or unlikely evidence. If it warns that it did not
  converge, raise the sample size.
- **Logic sampling** to make data from a network, for tests or for learning.

## Known issues

- [#551](https://github.com/UnBBayes/unbbayes/issues/551): the GUI has no seed option, so runs can't be
  repeated.

## Next steps

- [Approximate inference with the API](approximate-inference-api.md): the same three algorithms from Java
  code, with a fixed seed.
- [Monte Carlo samples](../wiki/a-tutorial-on-how-to-create-monte-carlo-samples.md): more on sample files.
- [Inference and learning algorithms](../reference/algorithms.md).
