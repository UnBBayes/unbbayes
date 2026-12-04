# Inference and learning algorithms

The algorithms in the code of the `main` branch, where each one is chosen in the editor and in text mode,
and their classes. Algorithms that live in plug-ins outside `main` are listed at the end, without detail.

!!! note "How this page was checked"
    The class list comes from the source code on `main`. The editor's choices were read on screen (the
    **Global Option** dialog, run under xvfb). The text-mode runs below used a `main` build and the Asia
    network with the evidence `X: yes`.

## Summary

| Algorithm | Class | Editor | Text mode (`-a CLASS`) |
|---|---|---|---|
| Junction tree (exact) | `unbbayes.prs.bn.JunctionTreeAlgorithm` | **Junction tree**, the default and only choice | default |
| Junction tree, other triangulation heuristic | `unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm` | no | yes |
| Second-order Bayesian networks | `unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm` | no | yes |
| Second-order sensitivity (quasi Monte Carlo) | `unbbayes.prs.bn.sensitivity.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm` | no | yes |
| Gaussian mixture (deprecated) | `unbbayes.prs.hybridbn.GaussianMixture` | no | runs, but gives wrong output |
| Likelihood weighting sampling | `unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling` | only inside **Evaluate probabilistic network** | no |
| Forward (logic) sampling | `unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling`, `MapMonteCarloSampling` | no | no |

There is no Gibbs sampling and no learning algorithm on `main`: see
[Not on `main`](#not-on-main).

## Choosing the algorithm

### In the editor

In a network window, click **Global Option**. The **Inference Algorithm** tab lists the algorithms under
**Available algorithms**. On `main` the list has one entry, **Junction tree**, with these parameters:

- **Delete virtual nodes when returning to edit mode**
- **Use soft evidence instead of likelihood evidence**
- **Show Junction Tree structure (beta)**

Plug-ins can add algorithms to this list through the `InferenceAlgorithm` extension point of
[`plugins/unbbayes.core/plugin.xml`](../../plugins/unbbayes.core/plugin.xml); each one provides an option
panel (`unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel`). The core plug-ins in the
release add none. The choice is used by **Compile Bayesian Network**
([`SENController`](../../src/main/java/unbbayes/controller/SENController.java)).

### In text mode

[`TextModeRunner`](../../src/main/java/unbbayes/example/TextModeRunner.java) uses the junction tree unless
`-a` names another class:

```sh
java -jar unbbayes-4.22.18.jar -n examples/bn/net/asia.net -i evidence.txt -q T -q L \
     -a unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm
```

`-a` takes the full name of a class that implements
[`unbbayes.util.extension.bn.inference.IInferenceAlgorithm`](../../src/main/java/unbbayes/util/extension/bn/inference/IInferenceAlgorithm.java)
and has a public constructor without arguments. Text mode first looks for it among the plug-in
algorithms, then on the class path.

!!! warning "A wrong class name is not reported"
    If the class cannot be loaded (a typo, a missing plug-in), text mode uses the junction tree and says
    so only in debug mode (`-d`). `-a no.such.Class` prints the junction tree's results
    ([#159](https://github.com/UnBBayes/unbbayes/issues/159)).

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
editor. Text mode accepts it, but on Asia it prints `-0.0` for every state, without an error
([#159](https://github.com/UnBBayes/unbbayes/issues/159)). Do not use it.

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

!!! warning "Known bias"
    On `main` the sampling evaluations overestimate the PCC. For AirID, the Monte Carlo evaluation gives
    0.76 with 500,000 samples, against 0.71 for the exact evaluation
    ([#56](https://github.com/UnBBayes/unbbayes/issues/56)); likelihood weighting has the same bias
    ([#61](https://github.com/UnBBayes/unbbayes/issues/61)). Fixes are in open pull requests. These
    numbers come from the issues and were not rerun for this page.

## Sampling

The package `unbbayes.simulation` generates samples (cases) from a network:

- [`MatrixMonteCarloSampling`](../../src/main/java/unbbayes/simulation/montecarlo/sampling/MatrixMonteCarloSampling.java)
  and [`MapMonteCarloSampling`](../../src/main/java/unbbayes/simulation/montecarlo/sampling/MapMonteCarloSampling.java):
  forward (logic) sampling. Each node is sampled from its table given its sampled parents. The first
  keeps the samples in a matrix, the second in a map of distinct cases, which uses less memory.
- [`LikelihoodWeightingSampling`](../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java):
  forward sampling where evidence nodes are not sampled but set to their evidence, and each sample is
  weighted by the probability of the evidence given its parents.

On `main` these classes are used by the evaluations above and from Java. The editor's **Sampling** menu is
empty and hidden. The wiki's [Monte Carlo samples](../wiki/a-tutorial-on-how-to-create-monte-carlo-samples.md)
tutorial uses a sampling plug-in.

## Not on `main`

- **Gibbs sampling** and **likelihood weighting as an inference algorithm**: the editor once had them in
  the **Sampling** menu and in **Global Option**. On `main` that code is commented out in
  [`UnBBayesFrame`](../../src/main/java/unbbayes/gui/UnBBayesFrame.java) and
  [`GlobalOptionsDialog`](../../src/main/java/unbbayes/gui/GlobalOptionsDialog.java), and there is no Gibbs
  class. The names remain in `SENController.InferenceAlgorithmEnum` and in the resource bundles.
- **Learning** (structure learning such as K2 and B, parameter learning, TAN): in the learning plug-in,
  see [UnBBayes-Learning](../wiki/unbbayes-learning.md). The core keeps only the editor panes the plug-in
  uses (`LearningPNEditionPane`, `LearningPNEditionDialog`).
- **MEBN** reasoning (situation-specific Bayesian networks): in the MEBN plug-in, see
  [Modelling](../modelling/index.md).

The plug-ins' source is being imported in [PR #144](https://github.com/UnBBayes/unbbayes/pull/144).
