# Fill a table with Noisy-MAX

A node with many parents needs a big table: a fever with three possible causes, each present or not, needs a
column for each of the 2 × 2 × 2 = 8 combinations, and an expert rarely knows them all. **Noisy-MAX** fills the
whole table from one number per cause: how likely the effect is when *only* that cause is present. The
*NoisyMax* plug-in adds this, and its relatives Noisy-MIN, Noisy-XOR and Noisy-ADD, to the table editor. It
takes about ten minutes.

*Em português: [Preencher uma tabela com Noisy-MAX](../pt/tabela-noisy-max.md).
Without the editor, from Java code: [Fill a table with Noisy-MAX with the API](noisy-max-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md) and read
[Your first Bayesian network](../get-started/first-network.md), which shows how to open a network, compile it
and enter evidence.

<!-- tutorial-test: unbbayes.docs.NoisyMaxPageTest -->
<!-- The test types the page's numbers into the table of Fever in the plug-in's Fever.net, fills the table with
     Noisy-MAX, compiles, enters Fever = yes, and checks the tables of this page and of docs/pt/tabela-noisy-max.md
     (#419, #443). -->

!!! success "Checked by a test"
    Every number on this page is recomputed from `Fever.net` on each build by
    [`NoisyMaxPageTest`](../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/src/test/java/unbbayes/docs/NoisyMaxPageTest.java),
    so what you see is what UnBBayes gives. See [Tutorials](index.md) for the others.

## Install the plug-in

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.prs.bn.inference.extension.NoisyMax-<version>-dist.zip` and unzip it into the `plugins/` folder of
your UnBBayes folder. Start UnBBayes again. The plug-in adds no menu: it adds tabs next to a node's **Table**
tab (step 1) and an inference algorithm (step 4).

## 1. Open the example

1. Choose **File > Open...** and open `Fever.net` from the plug-in's `examples/` folder:
   `plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<version>/examples/Fever.net`
   ([`Fever.net`](../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/examples/Fever.net) in the
   source code).
2. Click the node **Fever**.

![The Fever network: Cold, Flu and Malaria point to Fever; Fever's table, with every column at no = 1](../assets/tutorials/noisy-max/light/01-table.png#only-light)
![The Fever network: Cold, Flu and Malaria point to Fever; Fever's table, with every column at no = 1](../assets/tutorials/noisy-max/dark/01-table.png#only-dark)

A patient may have a cold (30 % of patients), flu (10 %) or malaria (1 %), and any of them can give a fever.
Each node is `no` or `yes`. The table of **Fever** has eight columns, one for each combination of the three
causes, and it is still empty: every column says *no fever*. Next to the **Table** tab, the plug-in adds three
tabs: **Noisy Average**, **Noisy Min/Max/XOR/Add** and **Noisy OR+/OR-**. Each tab has its own icon. Since NoisyMax 0.2.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

## 2. One number per cause

1. Click the **Noisy Min/Max/XOR/Add** tab. **Distribution** is already **NOISY_MAX**.
2. The table has one column per cause (here Malaria, Flu, Cold) and one row, the state `yes` of Fever. In each
   cell, type how likely a fever is when *only* that cause is present, and press Enter:

| Cause | Fever if only this cause |
|---|---|
| Malaria | 0.9 |
| Flu | 0.8 |
| Cold | 0.4 |

![The Noisy Min/Max/XOR/Add tab, NOISY_MAX, with 0.9, 0.8 and 0.4 typed under Malaria, Flu and Cold](../assets/tutorials/noisy-max/light/02-noisy.png#only-light)
![The Noisy Min/Max/XOR/Add tab, NOISY_MAX, with 0.9, 0.8 and 0.4 typed under Malaria, Flu and Cold](../assets/tutorials/noisy-max/dark/02-noisy.png#only-dark)

## 3. Fill the table

1. Click **Confirm**. It replaces Fever's whole table.
2. Click the **Table** tab.

![Fever's table after Confirm: all eight columns filled in](../assets/tutorials/noisy-max/light/03-filled.png#only-light)
![Fever's table after Confirm: all eight columns filled in](../assets/tutorials/noisy-max/dark/03-filled.png#only-dark)

All eight columns are filled in. The `yes` row reads, column by column:

| Cold | Flu | Malaria | Fever = yes |
|---|---|---|---|
| no | no | no | 0 |
| no | no | yes | 0.9 |
| no | yes | no | 0.8 |
| no | yes | yes | 0.98 |
| yes | no | no | 0.4 |
| yes | no | yes | 0.94 |
| yes | yes | no | 0.88 |
| yes | yes | yes | 0.988 |

The three numbers you typed are in the columns with a single cause. For the others, Noisy-MAX assumes each
present cause acts on its own and can fail on its own: flu fails to give a fever 20 % of the time, malaria
10 %, so with both the patient escapes a fever only if both fail, 0.2 × 0.1 = 0.02, and the fever has
probability 0.98. With no cause at all there is no fever. (With two states, Noisy-MAX is the well-known
*noisy-OR*.)

## 4. Compile and ask why

1. Click **Compile Bayesian Network** in the toolbar. Read the probability of a fever on **Fever**.
2. The patient has a fever: in the evidence tree, under **Fever**, double-click **yes**.
3. Click **Propagate evidence**.

![After Fever = yes and Propagate evidence: Cold, Flu and Malaria with their new probabilities](../assets/tutorials/noisy-max/light/04-fever.png#only-light)
![After Fever = yes and Propagate evidence: Cold, Flu and Malaria with their new probabilities](../assets/tutorials/noisy-max/dark/04-fever.png#only-dark)

| Node (state yes) | After compiling | Given Fever = yes |
|---|---|---|
| Fever | 19.77 % | 100 % |
| Cold | 30 % | 68.74 % |
| Flu | 10 % | 41.76 % |
| Malaria | 1 % | 4.65 % |

About one patient in five has a fever. Given a fever, a cold is the most likely cause: it is a weak cause, but
a common one. Malaria is the strongest cause, yet still unlikely, because it is rare.

The plug-in also adds the algorithm **Junction Tree with ICI** to the **Global Option** dialog (the gear icon in
the network window's toolbar, tab **Inference Algorithm**). It uses the Noisy-MAX structure to compile nodes
with many parents more cheaply. While the network is compiled it shows the helper nodes it adds (`Leak_Cold`,
`Leak_Flu`, `Leak_Malaria`, `Partition_Leak_Flu`); they go away in edit mode, and the four nodes of the
network get the same probabilities as above. Its option **Largest difference from Noisy-MAX (ε)** says how close a
table must be to count as Noisy-MAX. Leave it as it is: with a larger value, probabilities can be wrong, above all
those of rare events.

## Known issues

- [#554](https://github.com/UnBBayes/unbbayes/issues/554): the plug-in's tab names, texts and distribution
  names (*NOISY_MAX*) are in English in every language.
- [#553](https://github.com/UnBBayes/unbbayes/issues/553): in Portuguese, the **Noisy Average** weights do not
  accept a decimal comma (the **Noisy Min/Max/XOR/Add** tab of this page does).

## Next steps

- [Fill a table with Noisy-MAX with the API](noisy-max-api.md): the same table from Java code.
- [Inference and learning algorithms](../reference/algorithms.md).
