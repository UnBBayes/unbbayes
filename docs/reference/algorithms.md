# Inference and learning algorithms

<!-- tutorial-test: unbbayes.docs.AlgorithmsPageTest -->

Which algorithms UnBBayes has, when to use each one, where to choose it in the editor and in text mode, and
its class. The first part is about the core program; the [plug-ins](#in-plug-ins) are at the end.

*Em português: [Algoritmos de inferência e de aprendizagem](../pt/algoritmos.md).*

!!! success "Checked by a test"
    On each build,
    [`AlgorithmsPageTest`](../../src/test/java/unbbayes/docs/AlgorithmsPageTest.java) checks that every class and
    plug-in in the tables exists, and runs each text-mode algorithm on the Asia network with the evidence
    `X: yes`. The editor's choices were read from the running program, without plug-ins.

## Which one to use

- **The junction tree**, unless you have a reason not to. It is exact and it is the default.
- **The network is too large to compile**: likelihood weighting, or Gibbs sampling if the evidence is unlikely.
  Both are approximate and both are [plug-ins](#in-plug-ins).
- **You want the most likely state of all nodes together**, not of each node alone: the most probable
  explanation, a plug-in.
- **The tables hold counts, not probabilities**: the [second-order](#second-order-bayesian-networks) algorithms,
  from Java.
- **You have data and no network**: [learning](../tutorials/learning.md), a plug-in.

## Summary

| Algorithm | Class | Editor | Text mode (`-a CLASS`) |
|---|---|---|---|
| Junction tree (exact) | `unbbayes.prs.bn.JunctionTreeAlgorithm` | **Junction tree**, the default and, without plug-ins, the only choice | default |
| Junction tree, other triangulation heuristic | `unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm` | no | yes |
| Second-order Bayesian networks | `unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm` | no | yes |
| Second-order sensitivity (quasi Monte Carlo) | `unbbayes.prs.bn.sensitivity.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm` | no | yes |
| Gaussian mixture (deprecated) | `unbbayes.prs.hybridbn.GaussianMixture` | no | runs, but gives wrong output |
| Likelihood weighting sampling | `unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling` | only inside **Evaluate probabilistic network** | no |
| Forward (logic) sampling | `unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling`, `MapMonteCarloSampling` | no | no |

Gibbs sampling, learning and others are in [plug-ins](#in-plug-ins).

## Choosing the algorithm

### In the editor

In a network window, click **Global Option**. The **Inference Algorithm** tab lists the algorithms under
**Available algorithms**. Without plug-ins the list has one entry, **Junction tree**, with these parameters:

- **Delete virtual nodes when returning to edit mode**
- **Use soft evidence instead of likelihood evidence**
- **Show Junction Tree structure (beta)**

Plug-ins can add algorithms to this list through the `InferenceAlgorithm` extension point of
[`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml); each one provides an option
panel (`unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel`). The plug-ins inside the core's
release zip add none. The choice is used by **Compile Bayesian Network**
([`SENController`](../../src/main/java/unbbayes/controller/SENController.java)).

### In text mode

[`TextModeRunner`](../../src/main/java/unbbayes/example/TextModeRunner.java) uses the junction tree unless
`-a` names another class:

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net -i evidence.txt -q T -q L \
     -a unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm
```

`-a` takes the full name of a class that implements
[`unbbayes.util.extension.bn.inference.IInferenceAlgorithm`](../../src/main/java/unbbayes/util/extension/bn/inference/IInferenceAlgorithm.java)
and has a public constructor without arguments. Text mode first looks for it among the plug-in
algorithms, then on the class path.

!!! note "A wrong class name"
    If the class cannot be loaded (a typo, a missing plug-in), text mode prints a warning and uses the junction
    tree: `Warning: could not use inference algorithm no.such.Class given with -a (...). Using the junction tree
    algorithm instead.` Versions before 4.38.64 used the junction tree without a word.

## Exact inference

### Junction tree

[`JunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/JunctionTreeAlgorithm.java) compiles the
network into a junction tree (moralisation, triangulation, cliques and separators) and propagates evidence
in it. The results are exact. It is the algorithm behind **Compile Bayesian Network** and
**Propagate evidence** in the editor, behind text mode, and the one to use unless you have a reason not
to. It handles Bayesian networks and influence diagrams (decision and utility nodes), and the kinds of
evidence the editor offers: hard, negative and likelihood (or soft) evidence.

The numbers of [Your first Bayesian network](../get-started/first-network.md) were computed with it. To see
the cliques and separators it built, use **Show Junction Tree structure (beta)** in the editor or `-json`
in text mode (see [File formats](file-formats.md#junction-tree-structure-json)).

### Equal-weight triangulation heuristic

[`EqualWeightHeuristicsJunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/EqualWeightHeuristicsJunctionTreeAlgorithm.java)
is the junction tree with another triangulation heuristic: it gives priority to nodes whose neighbours have
similar numbers of states, instead of the default minimum weight. It changes the cliques, not the results:
on Asia it prints the same probabilities as the junction tree (to 7 digits). Text mode only.

## Second-order Bayesian networks

[`IterativeSecondOrderJunctionTreeAlgorithm`](../../src/main/java/unbbayes/prs/bn/IterativeSecondOrderJunctionTreeAlgorithm.java)
is for networks whose tables are distributions rather than single numbers: tables of counts (parameters of
Dirichlet-multinomial distributions), read from `.net` files by `CountCompatibleNetIO` (see
[File formats](file-formats.md#hugin-net)). It samples tables from the counts, runs the junction tree on
each sample, and stores the mean and standard deviation of each marginal in the nodes.
[`SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm`](../../src/main/java/unbbayes/prs/bn/sensitivity/SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm.java)
extends it with quasi Monte Carlo iterations to measure how much nodes vary with the evidence.

Both run from text mode with `-a`, but text mode prints only the marginals, not the means and standard
deviations: on `asia.net` and on
[`src/test/resources/N1N2N3_counts.net`](../../src/test/resources/N1N2N3_counts.net) their output was the
same as the junction tree's. Use them from Java to read the other results.

## Continuous nodes

[`GaussianMixture`](../../src/main/java/unbbayes/prs/hybridbn/GaussianMixture.java) computed the prior
probabilities of networks with continuous (Gaussian) nodes. It is deprecated: its documentation says that
propagation was never implemented and that continuous nodes moved to a plug-in. It is not offered in the
editor. Text mode accepts it, but on Asia it prints `-0.0` for every state, without an error. Do not use it.

## Evaluation

**Evaluate probabilistic network** in the editor (see [the editor](../user-guide/editor.md#evaluate-a-network))
estimates how well a set of evidence nodes classifies a target node: the probability of correct
classification (PCC) and, per evidence node, marginal and individual PCC and costs. It does not compute
posteriors for you; it samples the network.

The editor uses `FastLWApproximateEvaluation`, which draws **Sample Size** samples with
[`LikelihoodWeightingSampling`](../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java).
The package [`unbbayes.evaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java) has three more
evaluations, used from Java only:

| Class | Method |
|---|---|
| `ExactEvaluation` | exact, from the joint distribution of target and evidence nodes |
| `FastMCApproximateEvaluation` | forward sampling with `MatrixMonteCarloSampling` |
| `MemoryEfficientApproximateEvaluation` | forward sampling with `MapMonteCarloSampling` |
| `FastLWApproximateEvaluation` | likelihood weighting (the editor's choice) |

!!! note "Results from before 4.38.64"
    The sampling evaluations of older versions gave a PCC that was too high. That is fixed
    ([#56](https://github.com/UnBBayes/unbbayes/issues/56),
    [#61](https://github.com/UnBBayes/unbbayes/issues/61)): the estimate has no such bias, and the dialog shows
    its [standard error](../user-guide/evaluation.md#sample-size-and-error).

## Sampling

The package `unbbayes.simulation` generates samples (cases) from a network:

- [`MatrixMonteCarloSampling`](../../src/main/java/unbbayes/simulation/montecarlo/sampling/MatrixMonteCarloSampling.java)
  and [`MapMonteCarloSampling`](../../src/main/java/unbbayes/simulation/montecarlo/sampling/MapMonteCarloSampling.java):
  forward (logic) sampling. Each node is sampled from its table given its sampled parents. The first
  keeps the samples in a matrix, the second in a map of distinct cases, which uses less memory.
- [`LikelihoodWeightingSampling`](../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java):
  forward sampling where evidence nodes are not sampled but set to their evidence, and each sample is
  weighted by the probability of the evidence given its parents.

In the core these classes are used by the evaluations above and from Java. The editor's **Sampling** menu is
hidden until a sampling [plug-in](#in-plug-ins) fills it.

## In plug-ins

These algorithms are in this repository too, each in a plug-in with a zip of its own on the
[releases page](https://github.com/UnBBayes/unbbayes/releases). Unzip it into the `plugins/` folder; the
tutorial shows where the algorithm then appears and how to use it.

| Algorithm | Plug-in | Use it for | Tutorial |
|---|---|---|---|
| Likelihood weighting | [`unbbayes.simulation.likelihoodweighting.inference`](../../modules/unbbayes.simulation.likelihoodweighting.inference/pom.xml) | large networks, when the evidence is not too unlikely | [Approximate inference](../tutorials/approximate-inference.md#2-likelihood-weighting) |
| Gibbs sampling | [`unbbayes.simulation.sampling.GibbsSampling`](../../modules/unbbayes.simulation.sampling.GibbsSampling/pom.xml) | large networks, also with unlikely evidence or deterministic nodes. If UnBBayes warns that it did not converge, the numbers may be wrong | [Approximate inference](../tutorials/approximate-inference.md#3-gibbs-sampling) |
| Logic sampling | [`unbbayes.simulation.montecarlo.sampling`](../../modules/unbbayes.simulation.montecarlo.sampling/pom.xml) | making data from a network | [Approximate inference](../tutorials/approximate-inference.md#1-simulate-cases-with-logic-sampling) |
| Incremental junction tree | [`unbbayes.prs.bn.incrementalJT`](../../modules/unbbayes.prs.bn.incrementalJT/pom.xml) | large networks compiled again after a small edit, from Java; in the editor it saves no time today | [Choose the incremental junction tree](../tutorials/incremental-junction-tree.md) |
| Most (and least) probable explanation | [`unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm`](../../modules/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm/pom.xml) | the one most likely state of all nodes together | [Find the most probable explanation](../tutorials/most-probable-explanation.md) |
| Noisy-MAX | [`unbbayes.prs.bn.inference.extension.NoisyMax`](../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/pom.xml) | nodes with many independent causes | [Fill a table with Noisy-MAX](../tutorials/noisy-max.md) |
| Learning structure and tables | [`unbbayes.learning`](../../modules/unbbayes.learning/pom.xml) | making a network from data | [Learn a network from data](../tutorials/learning.md) |
| MEBN (builds a situation-specific network, then runs the junction tree) | [`unbbayes.prs.mebn`](../../modules/unbbayes.prs.mebn/pom.xml) | models with entities and relations | [A first MEBN model and query](../tutorials/mebn.md) |
