# Evaluating a network

The evaluation dialog answers the question: *if I observe these evidence nodes, how often will the
network classify the target node correctly?* It also says how much each evidence node contributes. This
page explains what the dialog computes, using the Asia example, and how to read its results. The method
is taken from the code on `main` (`unbbayes.evaluation`).

!!! note "Screenshots pending (new look)"
    Screenshots will be added once the new look is merged. The dialog's text is in English only on `main`;
    a Portuguese translation is in an open pull request ([#82](https://github.com/UnBBayes/unbbayes/pull/82)).

<!-- The numbers on this page are checked by src/test/java/unbbayes/docs/EvaluationPageTest.java.
     If you change them, change the test too. -->

## Open the dialog

Open a Bayesian network, for example [`examples/bn/net/asia.net`](../../examples/bn/net/asia.net), and in
edit mode click **Evaluate probabilistic network**. The left part of the window becomes the evaluation
pane; the network stays on the right. **Return to edit mode** (the only button of the pane's toolbar)
goes back.

The evaluation works on Bayesian networks. On an influence diagram it stops with an error
([#306](https://github.com/UnBBayes/unbbayes/issues/306)).

## Set up an evaluation

The table at the top lists every node, with the columns:

| Column | What to enter |
|---|---|
| **Node** | the node name (not editable) |
| **Target** | the node to classify. Exactly one; choosing another one clears the first. |
| **Evidence** | the nodes you would observe. At least one. |
| **Cost** | the cost of observing this evidence node, in any unit (default 100.00). Used only in the **Marginal Cost** column. |
| **Condition** | optional: a state that this node is known to be in during the whole evaluation. |

A node can be only one of target, evidence or condition: choosing one clears the others in its row.

Then type the number of samples in **Sample Size:** and click **Run**. A progress bar shows the progress.
If no target or no evidence is chosen, a **Validation Error** message says so. On `main`, clicking **Run**
with an empty **Sample Size:** does nothing (an error is printed on the console); this is fixed in
[#82](https://github.com/UnBBayes/unbbayes/pull/82).

### Example

In Asia, choose target `B` (bronchitis), evidence `X` (X-ray), `D` (dyspnoea) and `S` (smoker), keep the
costs at 100, type 100000 in **Sample Size:** and click **Run**. It takes a few seconds.

## Read the results

After the run, the pane shows three results.

### Probability of Correct Classification

The **Probability of Correct Classification:** (PCC) of the whole evidence set. For the example, the
exact value is **74.62%**; the dialog shows a value close to it, for example 74.64% (see
[Sample size and Error](#sample-size-and-error)).

### The evidence table

One row per evidence node, sorted by **MI (%)**, largest first. The header tooltips give the full names.

| Column | Meaning |
|---|---|
| **MPCC (%)** | *Marginal PCC*: the PCC of all the evidence nodes **except** this one |
| **MI (%)** | *Marginal improvement*: the PCC of all the evidence nodes minus the MPCC, that is, what this node adds to the others |
| **IPCC (%)** | *Individual PCC*: the PCC of this evidence node **alone** |
| **Cost** | the cost entered for the node |
| **Marginal Cost** | **Cost** divided by **IPCC (%)**: the cost per point of individual PCC (tooltip: *Individual Marginal Cost*) |

Exact values for the example:

| Node | MPCC (%) | MI (%) | IPCC (%) | Cost | Marginal Cost |
|---|---|---|---|---|---|
| D | 54.55 | 20.07 | 73.02 | 100.00 | 1.3695 |
| S | 73.43 | 1.19 | 54.55 | 100.00 | 1.8333 |
| X | 74.10 | 0.52 | 50.08 | 100.00 | 1.9968 |

Dyspnoea carries almost all the information about bronchitis: without it the PCC falls from 74.62% to
54.55%. Alone, the X-ray (50.08%) is barely better than a guess between two states (50%). With equal
costs, a smaller **Marginal Cost** means more PCC for the money.

### The confusion matrix

The last table is the confusion matrix of the target. **Columns are the true state, rows the state the
network assigns**, and each column adds up to 100%. Exact values for the example:

| | **yes** (true) | **no** (true) |
|---|---|---|
| **yes** | 72.08% | 22.84% |
| **no** | 27.92% | 77.16% |

When the patient has bronchitis, the network gives `yes` 72.08% of the probability, on average.

## What the dialog computes

For a target T and an evidence set E, the confusion matrix is

```text
CM[i][j] = Σ  P(T = i | E = e) × P(E = e | T = j)
           e
```

where e runs over every combination of states of the evidence nodes. In words: draw the evidence from the
network when the target's true state is j, compute the posterior of the target given that evidence, and
average the probability it gives to state i. This is a *probabilistic* classification: the posterior is
averaged, the network is not asked for its most probable state.

The **PCC** is the average of the diagonal, `(CM[1][1] + ... + CM[n][n]) / n`, where n is the number of
target states. Each true state counts the same, however rare it is; in the example,
(72.08% + 77.16%) / 2 = 74.62%.

The dialog computes one matrix for the whole evidence set, one for each evidence node alone (IPCC) and one
for each set without one node (MPCC): 2k + 1 matrices for k evidence nodes, all from the same sample.

### Sample size and Error

The dialog does not compute the sums exactly. It draws **Sample Size** cases from the network with
likelihood weighting
([`FastLWApproximateEvaluation`](../../src/main/java/unbbayes/evaluation/FastLWApproximateEvaluation.java)),
estimates P(E = e | T = j) from the weighted counts, and gets P(T = i | E = e) with Bayes' rule from it
and from the target's probabilities. So the results change a little from run to run.

The **Error:** field is **1/√(Sample Size)**: 3.162E-3 for 100,000 samples. It is not computed from the
sample: it is a rough guide to the size of the sampling noise, and it does not include the bias below.
A real standard error is in an open pull request
([#68](https://github.com/UnBBayes/unbbayes/pull/68)).

On `main`, with few samples, the PCC is **too high**: the same sample is used to estimate the posterior
and to score it, which favours the evidence combinations that happened to be sampled
([#61](https://github.com/UnBBayes/unbbayes/issues/61)). For the example, 1,000 samples gave 78.66% in one
run, against 74.62% exact; 100,000 samples gave 74.64%. Use at least 100,000 samples, or more when the
target has a rare state or there are many evidence nodes.

### Conditions

A **Condition** enters a finding on that node before sampling, so the cases are drawn given it. On `main`,
the target's probabilities used in Bayes' rule do not take the condition into account, so results with a
condition are biased, and more samples do not help. The fix is in
[#68](https://github.com/UnBBayes/unbbayes/pull/68). Until it is merged, treat results with conditions with
care.

## Known problems

- Results are biased upwards for small samples and with conditions
  ([#61](https://github.com/UnBBayes/unbbayes/issues/61), fixed in
  [#68](https://github.com/UnBBayes/unbbayes/pull/68)).
- **Cancel** does not stop the evaluation on Java 20 and later
  ([#121](https://github.com/UnBBayes/unbbayes/issues/121)).
- An evaluation that fails leaves its findings on the network
  ([#125](https://github.com/UnBBayes/unbbayes/issues/125)).
- A target state that is never sampled gives an empty column and a `NaN`
  ([#69](https://github.com/UnBBayes/unbbayes/issues/69)).
- Influence diagrams are not supported ([#306](https://github.com/UnBBayes/unbbayes/issues/306)).

## From Java

The package [`unbbayes.evaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java) has the
dialog's estimator and an **exact** one, `ExactEvaluation`, which the dialog does not offer. It
enumerates every combination of the target and evidence states, so it is only practical for small
evidence sets:

```java
ExactEvaluation evaluation = new ExactEvaluation();
evaluation.evaluate(net, Arrays.asList("B"), Arrays.asList("X", "D", "S"), false);
float pcc = evaluation.getEvidenceSetPCC();                 // 0.7462
float[][] cm = evaluation.getEvidenceSetCM();               // cm[assigned][true]
for (EvidenceEvaluation row : evaluation.getBestMarginalImprovement()) {
    row.setCost(100f);
    // row.getMarginalPCC(), getMarginalImprovement(), getIndividualPCC(), getMarginalCost()
}
```

`net` is a compiled `ProbabilisticNetwork` (see [Using UnBBayes as a library](../developer/library.md)).
The other estimators are listed in [Inference and learning algorithms](../reference/algorithms.md#evaluation).
The test [`EvaluationPageTest`](../../src/test/java/unbbayes/docs/EvaluationPageTest.java) runs this code
and checks the numbers on this page.

## Where this is in the code

| Part | Class |
|---|---|
| The pane | [`EvaluationPane`](../../src/main/java/unbbayes/evaluation/gui/EvaluationPane.java) |
| Run, validation, conditions | [`EvaluationController`](../../src/main/java/unbbayes/evaluation/controller/EvaluationController.java) |
| PCC, MPCC, IPCC, MI, sorting | [`AEvaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java), [`EvidenceEvaluation`](../../src/main/java/unbbayes/evaluation/EvidenceEvaluation.java) |
| The estimator the dialog uses | [`FastLWApproximateEvaluation`](../../src/main/java/unbbayes/evaluation/FastLWApproximateEvaluation.java) |
| Exact evaluation | [`ExactEvaluation`](../../src/main/java/unbbayes/evaluation/ExactEvaluation.java) |
