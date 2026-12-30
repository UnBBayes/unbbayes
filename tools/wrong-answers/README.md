# Search for wrong answers

This program compares the ways to calculate in UnBBayes with an answer that doesn't come from UnBBayes. It makes small random networks, adds up all combinations of their states, and compares every number. It is not part of the tests: it is meant for looking for faults (#4275). One method takes from seconds to minutes. A round of all of them takes about five hours on one Mac, nearly four of them for `mebn-gibbs` and `second-order-likelihood-weighting`, about two each.

```bash
tools/wrong-answers/run.sh --methods likelihood-weighting
```

The script builds the checkout that it is in. It installs nothing and opens no window. It needs Java 21 and Maven.

| Option | Meaning | Without it |
|---|---|---|
| `--jars a.jar:b.jar` | Tests these jars, for example of a release candidate. Must come first | This checkout |
| `--methods a,b` | Which methods; the names are in the output | All |
| `--situations STATE,NOT` | Which situations; the names are in `Situation.java` | All |
| `--networks 300` | Networks for each situation | 300 |
| `--first-seed 1` | The first seed. Another one gives other networks | 1 |
| `--samples 50000` | Samples of one run, for the methods that draw samples. Rare findings get more | 50,000 |
| `--nodes 12` | Larger networks, here 10 to 12 nodes with 2 or 3 states; 12 is the most. For the exact methods, with fewer networks | 3 to 7 nodes with 2 to 4 states |

The exit code is 0 if all is right, 1 if something needs a look, and 2 for a mistake in the options.

## What it does

Each network has 3 to 7 nodes with 2 to 4 states; an object-oriented one has 3 to 9 nodes with 2 or 3 states, whatever `--nodes` says. About one table in five has zeros, and one in five has very small probabilities. Each network goes through one situation, with the calls that the window makes:

- nothing entered;
- one finding, *not this state*, an uncertain finding, or new probabilities;
- several findings one after another, one taken back, or *Clear evidence*;
- findings that can't all be true: there has to be a message, and an answer again after one is taken back;
- a changed table or arc, a run that is stopped early, or a network that is saved and opened again.

After each step it compares the probabilities of all nodes.

## When an answer counts as wrong

| Method | One number may be off by | The squared distances average between |
|---|---|---|
| Exact | 0.0001 | not used |
| Logic sampling, likelihood weighting | 5 standard errors | 0.72 and 1.34 |
| Gibbs sampling, second-order samplers, *Evaluate network* | 7.35 standard errors | 0.79 and 1.57 |

- **For the first two samplers**, the standard error comes from the sum over all combinations and the weights of the samples. The limit has a small addition for the largest weight. So the "largest" number of errors can be above 5 in a round that is "ok".
- **For the others**, it comes from 20 runs with different seeds. Only 20 runs give a rougher error, so the limits are wider.
- **The average** finds a sampler that is always a little off. Each network gives one number for it, from its last check. It is only judged from 200 networks on.

These limits were written down on #4275 before the first run. **A number outside them is a reason to look, not yet a fault.** Run it again with another `--first-seed` and ten times the `--samples`. If it shows again, it is a fault. An example: a rare state that none of the 20 runs draws has no error to compare with.

Rounding only shows with many samples, so try a few networks with millions of them:

```bash
tools/wrong-answers/run.sh --methods likelihood-weighting --situations STATE --samples 5000000 --networks 12
```

## Reading the output

- `right` and `wrong` count networks.
- `failed` counts networks that ended with an error of the program or of UnBBayes.
- `message instead of an answer` is a refusal where there is an answer. It needs a look, like a wrong number.
- `says itself it isn't sure` is for Gibbs sampling, which can give numbers and say that they aren't reliable. It needs a look if that is more than one network in ten.
- `numbers` counts what was compared, and what UnBBayes rightly doesn't show in this place. A number that is missing for no reason counts as wrong. A round where nothing is compared needs a look.
- `rightly refused` is a refusal of findings that can't all be true.

For the first three networks that need a look, the output has the seed, the steps and all tables, for an MSBN also its sections, and for an OOBN its classes. In the steps, `=` is a calculation, and `look` compares what is shown without calculating again.

## Limits

- Second-order samplers draw their tables from counts. Most of their cases have a million counts per column, where the tables are almost certain. Small counts are only tested without findings.
- The networks for second-order samplers have no rare findings, because they would take too long (#4325).
- Second-order Monte Carlo sampling is only tested without findings. By its documentation, a finding there changes only the nodes below it.
- **Gibbs sampling with one chain** is kept for comparison. By its documentation it is wrong with some tables that have zeros, so a network that needs a look is no news there.
- **Most probable explanation:** all nodes are checked in it. A choice with some nodes unchecked isn't tried (#3105).
- **Least probable explanation:** there are two methods, one for the numbers on the nodes and one for the combination in the status line. What a node shows for its other states has no written meaning, so it isn't compared.
- **Arc strength by Bayes factor:** only with one finding, and only in networks without a loop. Its documentation promises no more. Each arc between the finding and the main variable is compared, and networks without such an arc are left out. It has to be right also with a probability near 1 (#4372), and where the strength is minus infinity (#4865).
- **Influence diagrams:** N1 is a decision, and so is N4 if there is one. For the first open decision, the expected utility of each option is compared, on the node and in the best plan. If the decision has to wait for something that isn't entered, the plan has an answer for each result instead, and that isn't compared: with nothing entered this is so in most networks. A later decision isn't compared while an earlier one is open, and neither is an option that the findings rule out. New probabilities aren't tried here.
- **Incremental junction tree:** findings that can't all be true have to be refused with a message (#4343). The approximate mode isn't tried. The method that ends in `reused` also reuses the tree of a small network.
- **Noisy-MAX:** the plug-in's own junction tree has to be right also after a changed table or arc (#4359). The method that ends in `almost` has tables that are nearly Noisy-MAX, and has to be right too (#4360). The four `-table` methods compare the tables that the plug-in fills with their definition. *Noisy-ADD* and *Noisy OR+/OR-* aren't tried.
- **MSBN:** each network is cut into one to three sections, and every section is compared. The sections always form a tree. The method that ends in `arc-in-one-section` has an arc between two shared nodes only in the section with the table, and has to be right too (#4406). New probabilities don't exist there.
- **Object-oriented networks (OOBN):** random classes with inputs and instances are written as files, opened and compiled. The right answers come from one ordinary network, which the program makes from the classes. `oobn-any` also has what was wrong before: instances in a circle (#4407), nodes that are alone in their class (#4408), inputs of several instances (#4409) and equal names in two classes (#4410). All of it has to be right, or refused with a message. Two inputs of one instance that are connected to the same node aren't tried, because UnBBayes has a message for it. A node without any arc isn't in the MSBN, so it isn't compared; about half of these networks have one. After a changed table or arc, a new MSBN is compiled, as in the window.
- **Bounds from ranges** (`bounds`, `PosteriorBounds`): about one row in five gets a range. For each node without a finding, the lower and upper numbers are compared with the extremes over every corner of every range, at most 1,500 combinations. `-outer` only has to contain them. `-over-zeros` lets a range give a probability where the table has 0, so it has no findings that can't all be true. Only hard findings exist there. In "can't all be true" there has to be a message (#4626). The two methods without `-over-zeros` still count some networks as wrong (26 of 300 from `--first-seed 200001`): in those looked at, every node had a finding, so the program asks for no bounds and there is nothing to refuse. That is a fault of this program, not of UnBBayes.
- **Learning tables:** the `learning-` methods draw rows from the network of the case and compare each learned table, cell by cell. `fitter` is the learning of the tools and the Java API, `prior` the same with the network's tables as a prior, `window` the calculation of the learning window. `-missing` has missing values, `-counts` a count for each row. `window-missing-counts` can need a look: a node without parents whose column is empty stops it (#4639). Virtual Evidence Learning has a class and its clues. Reading a data file, learning the structure, hidden nodes, priors in the window and incremental learning aren't tried.
- **Absorption (LPE):** each propagation takes the evidence in for good, so there is nothing to take back, clear or change, and the nodes with a state disappear. New probabilities that were absorbed earlier move with later findings, and the right numbers follow that order. Likelihoods aren't tried: the window doesn't offer them here.
- **MEBN:** random models with 2 or 3 entities of one type and findings over a link between them, asked through `HeadlessMebn` with all nodes at once or one node alone. The right answers come from the ground network, which the method writes out itself. With findings that can't all be true, there has to be a message, also for a question about one node (#4652). Number variables, recursion, ordered types, learning and the MEBN window aren't tried. `mebn-noisy-max`, `mebn-gibbs` and `mebn-msbn` ask the same models with the other ways to calculate, without findings that can't all be true. `mebn-gibbs` always uses the sampler's own defaults, whatever `--samples` says, and takes its error from 20 runs; a small difference can be within the sampler's own target of 0.5 points of standard error. `mebn-msbn` fails on every question (#2969).
- **MEDG:** random decision models with 1 to 3 entities, one or two decisions and three utility nodes, built by the SSID generator. The expected utility of each option of the first decision (with the best option of the second) and the probabilities of the chance nodes are compared with the ground diagram, which the method writes out itself. Only findings with a state exist. After the generator, the method checks the findings as the window's *Propagate* does: without a window, the generator itself gives zeros and no message for findings that can't all be true. A question that doesn't need the conflicting findings gets numbers, so "can't all be true" counts some networks as wrong (37 of 300 from `--first-seed 200001`, all refused when every chance node is asked). Count them as answered with a warning (#4866): the window and `HeadlessMebn` warn that the findings weren't checked together, and the program, which calls the generator itself, can't see the warning.
- **UnBMiner** (`miner-naive-bayes`): the naive Bayes classifier, on random nominal data with a weight per row, against the counts with one added to each. The other classifiers aren't tried.
- **SBN** (`sbn`): findings and Propagate, on count tables with a hundred million cases for each parent combination, so that the answer has to be that of the ordinary network. It needs a look in every situation (#4662).
- **PRM** (`prm`): a model with one class per node and one row per class, so that the network it builds is the case. Observations that can't all be true have to be refused with a message (#4664). Aggregate functions and classes with several rows aren't tried.
- **PRM (RU)** (`prm-ru`, `prm-ru-family`): a database in memory for each calculation. `prm-ru` has one table with one row per node, so that the network it builds is the case. `prm-ru-family` has one table of people whose type depends on the mother's and the father's, either of whom may be missing. Observations that can't all be true have to be refused with a message (#4824). Aggregate functions over several rows aren't tried.
- **Evaluate network:** one run draws a fifth of the `--samples`. A network isn't compared if a state of the target would be drawn fewer than about 50 times in a run. The exact way has no conditions, so it is only tried without findings.

## Adding a method

Write a class that implements `Method`, or extends `UnBBayesMethod` for an ordinary network, and add it to `Methods.java`. Then check that it finds something: run it on a version with a known fault, or put one in. Also let it show nothing at all: that has to need a look.
