# Find the most probable explanation

A Bayesian network usually answers one node at a time: *how likely is lung cancer, given the X-ray?* Sometimes
you want one story that explains everything at once: *which combination of diseases, habits and symptoms is the
most likely, given the X-ray?* That combination is the **most probable explanation** (MPE). Its opposite, the
**least probable explanation** (LPE), is the combination that is possible but the least likely, which helps
to find odd cases. The *JunctionTreeLPEAlgorithm* plug-in adds both to UnBBayes. It takes about ten minutes.

*Em português: [Encontrar a explicação mais provável](../pt/explicacao-mais-provavel.md).
Without the editor, from Java code: [Find the most probable explanation with the API](most-probable-explanation-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md): this page uses the same *Asia* network and the
same evidence, a positive X-ray.

<!-- tutorial-test: unbbayes.docs.MostProbableExplanationPageTest -->
<!-- The test runs the plug-in's MPE and LPE algorithms on examples/bn/net/asia.net with X = yes, then reads
     the tables of this page and of docs/pt/explicacao-mais-provavel.md and checks them (#419, #443). -->

!!! success "Checked by a test"
    Every state and number on this page is recomputed from `asia.net` on each build by
    [`MostProbableExplanationPageTest`](../../modules/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm/src/test/java/unbbayes/docs/MostProbableExplanationPageTest.java),
    so what you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the plug-in

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download two ZIPs and unzip both into
the `plugins/` folder of your UnBBayes folder:

- `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-<version>-dist.zip`, the plug-in;
- `unbbayes.prs.bn.incrementalJT-<version>-dist.zip`, the incremental junction tree it is built on.

Start UnBBayes again. The plug-in adds no menu: its algorithms appear in the **Global Option** dialog of a
network window (step 2).

## 1. Open the example

1. Choose **File > Open...** and open `examples/bn/net/asia.net` from your UnBBayes folder
   ([`examples/bn/net/asia.net`](../../examples/bn/net/asia.net) in the source code).
2. With this plug-in installed, UnBBayes has two readers for `.net` files and asks which one to use
   ([#531](https://github.com/UnBBayes/unbbayes/issues/531)). Keep **NET** and click **OK**.

![The question "More than one I/O component can handle this file extension", with NET chosen](../assets/tutorials/most-probable-explanation/light/01-io-conflict.png#only-light)
![The question "More than one I/O component can handle this file extension", with NET chosen](../assets/tutorials/most-probable-explanation/dark/01-io-conflict.png#only-dark)

The *Asia* network opens in edit mode. Its nodes are described in
[Your first Bayesian network](../get-started/first-network.md#the-story): `A` visit to Asia, `S`
smoker, `T` tuberculosis, `L` lung cancer, `B` bronchitis, `E` tuberculosis or cancer, `X` positive X-ray and
`D` dyspnoea, each `yes` or `no`.

## 2. Choose the MPE algorithm

1. In the network window's toolbar, click **Global Option** (the gear icon; hover over the buttons to see
   their names).
2. On the **Inference Algorithm** tab, choose **Maximum a Posteriori**. Its parameters list the nodes to
   consider; keep them all checked: an explanation over *all* nodes is the MPE. (With some nodes unchecked,
   it finds the most probable states of the checked nodes only, the *maximum a posteriori* or MAP.)
3. Click **Confirm**.

![The Global Option dialog: Maximum a Posteriori chosen, and the list of the eight nodes, all checked](../assets/tutorials/most-probable-explanation/light/02-algorithm.png#only-light)
![The Global Option dialog: Maximum a Posteriori chosen, and the list of the eight nodes, all checked](../assets/tutorials/most-probable-explanation/dark/02-algorithm.png#only-dark)

The other algorithms of the plug-in are **Junction Tree Least PE** (step 4), **Junction tree (incremental)**
(from the incremental junction tree plug-in) and two arc explanations, **Entropy-based arc explanation** and
**Bayes factor arc explanation**. Some names are cut off in the dialog
([#532](https://github.com/UnBBayes/unbbayes/issues/532)).

## 3. Compile, enter the evidence, read the explanation

1. Click **Compile Bayesian Network** in the toolbar. The probabilities are the usual ones: the MPE appears once you
   propagate.
2. The patient's X-ray is positive: in the evidence tree, under **X**, double-click **yes**.
3. Click **Propagate evidence**.

![After X = yes and Propagate evidence: in every node one state is at 100%, the other lower](../assets/tutorials/most-probable-explanation/light/03-mpe.png#only-light)
![After X = yes and Propagate evidence: in every node one state is at 100%, the other lower](../assets/tutorials/most-probable-explanation/dark/03-mpe.png#only-dark)

Now the numbers are not probabilities. In each node, the state at **100 %** is its state in the most probable
explanation. The other state shows how likely the best explanation *with that state* is, compared with the MPE:

| Node | State in the MPE | Best explanation with the other state |
|---|---|---|
| A Visit to Asia? | no | 0.97 % |
| S Smoker? | yes | 58.93 % |
| T Has tuberculosis | no | 9.09 % |
| L Has lung cancer | yes | 58.93 % |
| B Has bronchitis | yes | 58.93 % |
| E Tuberculosis or cancer | yes | 58.93 % |
| D Dyspnoea? | yes | 58.93 % |

The most probable story behind a positive X-ray is a **smoker with lung cancer and bronchitis, and dyspnoea**,
who has not been to Asia and has no tuberculosis. Read the other column as: the best story in which the
patient is *not* a smoker is 58.93 % as likely as this one; the best story with tuberculosis is only 9.09 % as
likely.

The status bar shows the probability of the whole explanation, together with the evidence. With the
probability of the evidence (from [Your first Bayesian network](../get-started/first-network.md), the prior of
`X = yes`), you get how likely the story is once the X-ray is known:

| Probability | Value |
|---|---|
| The MPE and X = yes (status bar) | 2.59 % |
| X = yes | 11.03 % |
| The MPE, given X = yes | 23.51 % |

The MPE is the single most likely story, but far from certain: all the other stories together are about three
times as likely. Note also that the MPE is not the list of each node's most likely state on its own: given a
positive X-ray, lung cancer alone is a little less likely than not (see
[Your first Bayesian network](../get-started/first-network.md#4-enter-evidence-and-read-the-posteriors)), yet
it is part of the most likely story.

## 4. The least probable explanation

1. Click **Return to edit mode**.
2. Click **Global Option** again, choose **Junction Tree Least PE** and click **Confirm**.
3. Compile, double-click **yes** under **X** and click **Propagate evidence**.

![After X = yes with Junction Tree Least PE: the status bar lists the least probable explanation](../assets/tutorials/most-probable-explanation/light/04-lpe.png#only-light)
![After X = yes with Junction Tree Least PE: the status bar lists the least probable explanation](../assets/tutorials/most-probable-explanation/dark/04-lpe.png#only-dark)

The status bar lists the least probable explanation, and in each node its state is again the one at 100 %
(the other numbers have no simple meaning here):

| Node | State in the LPE |
|---|---|
| A Visit to Asia? | yes |
| S Smoker? | no |
| T Has tuberculosis | yes |
| L Has lung cancer | yes |
| B Has bronchitis | yes |
| E Tuberculosis or cancer | yes |
| D Dyspnoea? | no |

A non-smoker back from Asia with both tuberculosis *and* lung cancer, and bronchitis, but no dyspnoea. Stories
that are impossible, such as tuberculosis with `E = no`, are left out: the LPE is the least likely story that
can still happen. It is very unlikely indeed:

| Probability | LPE |
|---|---|
| The LPE and X = yes | 0.00000735 % |

## Known issues

- [#531](https://github.com/UnBBayes/unbbayes/issues/531): with the plug-in installed, opening a `.net` file
  asks which of two readers to use; keep **NET**.
- [#532](https://github.com/UnBBayes/unbbayes/issues/532): the **Global Option** dialog cuts long algorithm
  names, and lists the algorithms in a different order each time.
- [#534](https://github.com/UnBBayes/unbbayes/issues/534): the plug-in's names and texts (*Maximum a
  Posteriori*, *Select the nodes to consider*, the LPE in the status bar) are in English in every language.
- [#537](https://github.com/UnBBayes/unbbayes/issues/537): *Junction Tree Least PE* also prints the LPE, with
  the date, on the standard output.

## Next steps

- [Find the most probable explanation with the API](most-probable-explanation-api.md): the same questions from
  Java code.
- [Inference and learning algorithms](../reference/algorithms.md).
