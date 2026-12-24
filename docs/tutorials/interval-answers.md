# See how sure an answer is

A published number often comes as a range: "the test finds between 85% and 95% of cases". Pick one number from
each range and the answer looks exact, although it is not. From version 4.51.0, UnBBayes keeps the ranges and
gives the **lowest and the highest probability** they allow. This tutorial reads those bounds in the editor, for
a medical test. It takes about five minutes.

*Em português: [Veja quão certa é uma resposta](../pt/respostas-em-intervalo.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md), which shows how to open a network, compile it
and enter evidence.

<!-- tutorial-test: unbbayes.docs.IntervalAnswersPageTest -->
<!-- The test opens the page's network, computes its probabilities and bounds, and checks the tables of this page
     and of docs/pt/respostas-em-intervalo.md (#2587, #2589, #2856). -->

!!! success "Checked by a test"
    Every number on this page is recomputed from `DiseaseTest.net` on each build by
    [`IntervalAnswersPageTest`](../../src/test/java/unbbayes/docs/IntervalAnswersPageTest.java), so what you see is
    what UnBBayes gives. See [Tutorials](index.md) for the others.

## The question

Someone tests positive for a disease. How likely is it that they have it? The numbers are known only as ranges:

| What we know | Range | Number in the table |
|---|---|---|
| People who have the disease | 0.5% to 2% | 1% |
| Cases the test finds | 85% to 95% | 90% |
| Healthy people who test positive | 3% to 8% | 5% |

The numbers are made up for this example; they are not medical advice.

## 1. Open the example

1. Choose **File > Open...**.
2. Go to the `examples/bn/net/` folder of your UnBBayes folder and open `DiseaseTest.net`.
3. Click the node `Disease` to see its table.

The network has two nodes: `Disease` (`yes`, `no`) points to `Test` (`positive`, `negative`). Their tables hold one
number for each entry, as always. The ranges are in a second file in the same folder,
`DiseaseTest.net.provenance.json`. Keep the two files together: without the second one, UnBBayes has no ranges to
work with.

![The network open in edit mode: an arrow from Disease to Test, and the table of Disease with 0.01 and 0.99](../assets/tutorials/interval-answers/light/01-open.png#only-light)
![The network open in edit mode: an arrow from Disease to Test, and the table of Disease with 0.01 and 0.99](../assets/tutorials/interval-answers/dark/01-open.png#only-dark)

## 2. Compile

Click the **Compile Bayesian Network** button. Under the evidence tree on the left there is a new box, **Bounds from
the tables' ranges**. It is there only for a network that was saved with ranges. Next to **Node:**, choose the node
you want to know about.

Before any evidence:

| Before evidence | Probability | Lowest | Highest |
|---|---|---|---|
| Disease = yes | 1.00 % | 0.50 % | 2.00 % |
| Test = positive | 5.85 % | 3.41 % | 9.74 % |

![Compiled mode: under the evidence tree, the bounds of Disease before any evidence, yes from 0.50% to 2.00%](../assets/tutorials/interval-answers/light/02-compiled.png#only-light)
![Compiled mode: under the evidence tree, the bounds of Disease before any evidence, yes from 0.50% to 2.00%](../assets/tutorials/interval-answers/dark/02-compiled.png#only-dark)

## 3. Enter the positive test

1. In the evidence tree, double-click the state `positive` of `Test`.
2. Click **Propagate evidence**. The bounds change as soon as you double-click, but the probabilities wait for this
   button, so propagate before you compare them.
3. Next to **Node:**, choose `Disease`, if it isn't chosen already.

| Test = positive | Probability | Lowest | Highest |
|---|---|---|---|
| Disease = yes | 15.38 % | 5.07 % | 39.26 % |
| Disease = no | 84.62 % | 60.74 % | 94.93 % |

![After Test = positive: Disease = yes at 15.38%, and its bounds, 5.07% to 39.26%](../assets/tutorials/interval-answers/light/03-positive.png#only-light)
![After Test = positive: Disease = yes at 15.38%, and its bounds, 5.07% to 39.26%](../assets/tutorials/interval-answers/dark/03-positive.png#only-dark)

**15.38% looks precise, but the ranges allow anything from about 5% to about 39%.** Even at the highest end, the
disease is less likely than not. That conclusion holds whichever numbers inside the ranges are the true ones.

The line under the bounds says how they were found: **Exact: every corner of the ranges was tried (8).** Each of the
three ranges has two ends, which makes 2 × 2 × 2 = 8 combinations. Above 4,096 combinations UnBBayes doesn't try them
all. It then says **Outer**, and gives an interval that surely contains the true one but may be wider.

## 4. Try a negative test

Double-click the state `negative` of `Test` and click **Propagate evidence** again.

| Test = negative | Probability | Lowest | Highest |
|---|---|---|---|
| Disease = yes | 0.11 % | 0.03 % | 0.33 % |

Here the answer is much surer: whatever the true numbers are, the disease is very unlikely.

## Use it with your own network

The editor shows bounds, but it can't record ranges yet. Two ways to record them:

- **From an AI chat**, with the [UnBBayes MCP server](../user-guide/mcp.md). Ask the assistant to build the network,
  to give each table its range, and to save it. For example: "Use UnBBayes. The test finds between 85% and 95% of
  cases. Record that range with the table, and save the network." Then open the saved `.net` file in UnBBayes 4.51.0
  or later and follow this page. From its version 1.3.0, the server itself also
  answers with bounds: see [step 9 of its tutorial](mcp.md#9-how-sure-is-the-answer-ranges-and-bounds).
- **From Java**, with the [action layer](../developer/action-layer.md): give `set_cpt` a `range`, and save with
  `save_network`. The `bounds` action gives the same answer as the editor.

If you change a table afterwards in the editor or in another program, the ranges of the rows you changed no longer
apply.

## What to know about the bounds

- They take only evidence of the form "the node is in this state". With any other kind of evidence, the box says why
  there are no bounds.
- They cover only the ranges you gave. A table without ranges counts as exact.
- They aren't a confidence interval: they don't say that 15% is more likely than 30%, only that nothing outside the
  bounds fits the ranges.

## Where to go next

- [How the bounds are computed](../design/interval-answers.md): the maths and the limits.
- [The Bayesian network editor](../user-guide/editor.md): everything else in compiled mode.
