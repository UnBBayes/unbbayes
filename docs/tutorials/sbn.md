# Try subjective Bayesian networks

A normal Bayesian network says "the probability is 30 %" and stops there. It doesn't say whether that 30 %
comes from three observations or from three thousand. A *subjective Bayesian network* (SBN) keeps the counts
behind each probability and turns them into *opinions*: a belief in each state plus an **uncertainty**, the
part that the evidence doesn't settle. Few counts give a large uncertainty. In this tutorial you open a small
network built from ten nights of observations, read its opinions, and see how sure it can be that an alarm
means an intruder. It takes about five minutes.

*Em português: [Experimentar as redes bayesianas subjetivas](../pt/sbn.md).
Without the editor, from Java code: [Try subjective Bayesian networks with the API](sbn-api.md).*

!!! warning "Experimental"
    The SBN plug-in is **experimental**: it works for the steps below, but it has rough edges (see
    [Known issues](#known-issues)) and may change. Use it to try the idea, not for decisions that matter.

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md).

<!-- tutorial-test: unbbayes.docs.SbnPageTest -->
<!-- The test opens the same file with the same reader, then reads the opinion tables and the probabilities
     table from this page and from docs/pt/sbn.md and checks them (#504, #443). -->

!!! success "Checked by a test"
    The opinions and every probability on this page are recomputed from `intruder.net` on each build by
    [`SbnPageTest`](../../modules/unbbayes.prs.sbn/plugin/src/test/java/unbbayes/docs/SbnPageTest.java), so the
    numbers you see are the numbers UnBBayes gives. The last table comes from random sampling: the test checks
    the average of many runs, within 4 points. See [Tutorials](index.md) for the others.

## Install the SBN plug-in

SBN is a plug-in, and it needs the Learning plug-in, version 1.17.0 or later. Download
`unbbayes.prs.sbn.plugin-<version>-dist.zip` from the [GitHub release](https://github.com/UnBBayes/unbbayes/releases)
and `unbbayes.learning-1.17.0-dist.zip` from Learning's own release, [learning-v1.17.0](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v1.17.0), and unzip both into
the `plugins/` folder of your UnBBayes folder. Start UnBBayes again (`unbbayes.sh`, or `unbbayes.bat` on
Windows).

## The network

The plug-in folder has the example `examples/intruder.net`
(`plugins/unbbayes.prs.sbn.plugin-<version>/examples/` in your UnBBayes folder,
[`modules/unbbayes.prs.sbn/plugin/examples/intruder.net`](../../modules/unbbayes.prs.sbn/plugin/examples/intruder.net)
in the source code). It has three nodes: **Intruder** (`absent`, `present`) and its two effects, **Alarm**
(`off`, `on`) and **Dog** (`quiet`, `barks`). Its tables hold *counts*, from ten nights:

- an intruder came on 3 nights and not on 7;
- on the 7 quiet nights the alarm stayed off 6 times and went off once; on the 3 nights with an intruder it
  stayed off once and went off twice;
- the dog barked on 2 of the 7 quiet nights and on all 3 nights with an intruder.

The file is an ordinary `.net` file with one more line, `UnBBayes_Count_Tables`, that says its tables are
counts.

## 1. Open the network

1. Choose **File > Open...** and open `intruder.net`.
2. UnBBayes asks which reader to use. Choose **NET (Dirichlet dist.)**, the reader that keeps the counts,
   and click **OK**. (Up to UnBBayes 4.52, **NET** reads the counts as plain probabilities. From
   UnBBayes 5.0 it keeps them too.)

![The I/O extension conflict question, with NET (Dirichlet dist.) chosen](../assets/tutorials/sbn/light/01-reader.png#only-light)
![The I/O extension conflict question, with NET (Dirichlet dist.) chosen](../assets/tutorials/sbn/dark/01-reader.png#only-dark)

## 2. Read the opinions

Click a node, then the **Opinion Table** tab above the drawing. The tab opens too short to show the table:
drag the bar under it down ([#563](https://github.com/UnBBayes/unbbayes/issues/563)).

![Alarm selected, its Opinion Table tab: off, on and uncertainty for each state of Intruder](../assets/tutorials/sbn/light/02-opinion.png#only-light)
![Alarm selected, its Opinion Table tab: off, on and uncertainty for each state of Intruder](../assets/tutorials/sbn/dark/02-opinion.png#only-dark)

An opinion divides each count by the total count plus 2 (the number of states), and the uncertainty is what
is left. For Intruder, 7 and 3 nights give 7/12 and 3/12:

| State | Opinion |
|---|---|
| absent | 0.5833 |
| present | 0.2500 |
| uncertainty | 0.1667 |

For Alarm there is one opinion per state of Intruder. With an intruder there were only 3 nights, so the
uncertainty is large:

| Alarm | Intruder = absent | Intruder = present |
|---|---|---|
| off | 0.6667 | 0.2000 |
| on | 0.1111 | 0.4000 |
| uncertainty | 0.2222 | 0.4000 |

The **Table** tab has the plain probabilities, the counts divided by their total (6/7 and 1/7, 1/3 and 2/3),
and the **Absolute frequency** tab has the counts themselves.

The **Opinion Table** tab has its own icon, two opinions, one that agrees and one that doesn't. Since SBN 0.2.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

## 3. Compile with Monte-Carlo SBN

1. Click the **Global Option** button (the gear in the toolbar). On the **Inference Algorithm** tab, choose
   **Monte-Carlo SBN** and click **Confirm**. This algorithm draws many probability tables at random from the
   counts and runs the network with each.

![The Global Option dialog with Monte-Carlo SBN chosen among the available algorithms](../assets/tutorials/sbn/light/03-algorithm.png#only-light)
![The Global Option dialog with Monte-Carlo SBN chosen among the available algorithms](../assets/tutorials/sbn/dark/03-algorithm.png#only-dark)

2. Click **Compile**. Every node now has a third state, **uncertainty**.

![The compiled network: Intruder 70 % absent, 30 % present, 0 % uncertainty; Alarm 70 % off; Dog 50 % quiet](../assets/tutorials/sbn/light/04-compiled.png#only-light)
![The compiled network: Intruder 70 % absent, 30 % present, 0 % uncertainty; Alarm 70 % off; Dog 50 % quiet](../assets/tutorials/sbn/dark/04-compiled.png#only-dark)

Right after Compile the nodes show the plain probabilities and 0 % uncertainty
([#562](https://github.com/UnBBayes/unbbayes/issues/562)); the opinions appear once you propagate.

## 4. The alarm goes off

In the evidence tree, under **Alarm**, double-click **on**, then click **Propagate evidence**.

![After Alarm = on and Propagate evidence: Intruder has a large uncertainty](../assets/tutorials/sbn/light/05-alarm.png#only-light)
![After Alarm = on and Propagate evidence: Intruder has a large uncertainty](../assets/tutorials/sbn/dark/05-alarm.png#only-dark)

The algorithm samples at random, and the window has no setting for its seed yet
([#296](https://github.com/UnBBayes/unbbayes/issues/296)), so each time you propagate the numbers change by a
few points; your screen will not match the picture exactly. From code you can fix the seed and get the same
numbers every time ([the API page](sbn-api.md#repeatable-results)). The last column is the average over many runs:

| Node | State | After Compile | Given Alarm = on (average) |
|---|---|---|---|
| Intruder | absent | 70.00 % | 21 % |
| Intruder | present | 30.00 % | 36 % |
| Intruder | uncertainty | 0.00 % | 44 % |
| Alarm | off | 70.00 % | 0 % |
| Alarm | on | 30.00 % | 100 % |
| Alarm | uncertainty | 0.00 % | 0 % |
| Dog | quiet | 50.00 % | 28 % |
| Dog | barks | 50.00 % | 49 % |
| Dog | uncertainty | 0.00 % | 23 % |

A plain Bayesian network would say that an intruder is now 67 % likely (0.3 × 2/3 out of 0.7 × 1/7 +
0.3 × 2/3). The SBN says something more honest: the belief in an intruder (36 %) is now larger than the belief
in no intruder (21 %), but 44 % is uncertainty, because the alarm has gone off on only three nights so far.
More nights of data shrink it.

To go back and change the network, click **Return to edit mode** (the pencil).

## Known issues

- [#296](https://github.com/UnBBayes/unbbayes/issues/296): the window can't set Monte-Carlo SBN's seed or its
  number of samples, so its results change from run to run. The API can (`setSeed`, `setMaxIterations`, since
  SBN 0.2.0, [#561](https://github.com/UnBBayes/unbbayes/issues/561)).
- [#562](https://github.com/UnBBayes/unbbayes/issues/562): right after Compile, every node shows 0 %
  uncertainty until evidence is propagated.
- [#563](https://github.com/UnBBayes/unbbayes/issues/563): the **Opinion Table** tab opens too short to show
  the table; drag the bar below it.
- The plug-in's names (**Opinion Table**, **Monte-Carlo SBN**, **Update original table**) are in English in
  every language, and the Global Option dialog has no settings for the algorithm
  ([#296](https://github.com/UnBBayes/unbbayes/issues/296)).

## Next steps

- [Try subjective Bayesian networks with the API](sbn-api.md): the same steps from Java code.
- [Learn a network from data](learning.md): where counts like these can come from.
