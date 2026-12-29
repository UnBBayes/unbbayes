# Evaluating a network

The evaluation dialog answers the question: *if I observe these evidence nodes, how often will the
network classify the target node correctly?* It also says how much each evidence node contributes. This
page explains what the dialog computes, using the Asia example, and how to read its results. The method
is taken from the code on `main` (`unbbayes.evaluation`).

!!! note "Labels"
    The dialog is in English and Portuguese (#82). This page uses the English labels; the
    [Portuguese page](../pt/avaliacao.md) uses the Portuguese ones.

<!-- The numbers on this page are checked by src/test/java/unbbayes/docs/EvaluationPageTest.java.
     If you change them, change the test too. -->

## Open the dialog

Open a Bayesian network, for example [`examples/bn/net/asia.net`](../../examples/bn/net/asia.net), and in
edit mode click **Evaluate probabilistic network**. The left part of the window becomes the evaluation
pane; the network stays on the right. **Return to edit mode** (the only button of the pane's toolbar)
goes back.

The evaluation works on Bayesian networks. On an influence diagram it says the network has decision or utility nodes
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

Evidence that you entered in the compiled network before you came here counts as well: states, *not this state* and uncertain
evidence. To evaluate without it, compile again first. Uncertain evidence that depends on other nodes can't be counted, and a message
says so.

Then type the number of samples in **Sample Size:** and click **Run**. A progress bar shows the progress.
If no target or no evidence is chosen, or **Sample Size:** is empty or not above 0, a **Validation Error**
message says so.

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

From UnBBayes 4.53.0, a target state that can't happen under the conditions (its probability is 0) doesn't count: its
row and column are zeros, and the PCC is the average over the other states. MPCC, MI and IPCC use the same average.
From UnBBayes 5.0, the dialog names these states below the PCC: **Target states that can't happen: ...**

The dialog computes one matrix for the whole evidence set, one for each evidence node alone (IPCC) and one
for each set without one node (MPCC): 2k + 1 matrices for k evidence nodes, all from the same sample.

### Sample size and Error

The dialog does not compute the sums exactly. It draws **Sample Size** cases from the network with
likelihood weighting
([`FastLWApproximateEvaluation`](../../src/main/java/unbbayes/evaluation/FastLWApproximateEvaluation.java)):
the combinations of evidence states are sampled, and for each one the posterior of the target is computed
exactly with the junction tree (#61, #68). So the results change a little from run to run, and the
estimate has no bias from reusing the sample.

The **Error:** field is the estimated **standard error** of the PCC, from the spread of the sampled
posteriors. The exact PCC is within two standard errors of the dialog's PCC about 95% of the time. For the
example, 100,000 samples give an error of about 8E-4 (0.08 percentage point); 1,000 samples, about ten times
more. Raise the sample size until the error is small next to the differences you care about. If a target
state that can happen is never sampled, its column of the confusion matrix is zeros, the error is `NaN`, and the dialog says
**Never sampled: ...**: raise the sample size.

### Conditions

A **Condition** enters a finding on that node before sampling: the cases are drawn given it, and every
matrix is the one of the network given that finding.

## Known problems

- The evaluation works on Bayesian networks only: on a network with decision or utility nodes the dialog
  says so ([#306](https://github.com/UnBBayes/unbbayes/issues/306)).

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
