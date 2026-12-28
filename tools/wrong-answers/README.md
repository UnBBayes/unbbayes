# Search for wrong answers

This program compares the ways to calculate in UnBBayes with an answer that doesn't come from UnBBayes. It makes small random networks, adds up all combinations of their states, and compares every number. It is not part of the tests: a round takes minutes, and it is meant for looking for faults (#4275).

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

The exit code is 0 if all is right, 1 if something needs a look, and 2 for a mistake in the options.

## What it does

Each network has 3 to 7 nodes with 2 to 4 states. About one table in five has zeros, and one in five has very small probabilities. Each network goes through one situation, with the calls that the window makes:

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
| Gibbs sampling, second-order samplers | 7.35 standard errors | 0.79 and 1.57 |

- **For the first two samplers**, the standard error comes from the sum over all combinations and the weights of the samples. The limit has a small addition for the largest weight.
- **For the others**, it comes from 20 runs with different seeds. Only 20 runs give a rougher error, so the limits are wider.
- **The average** finds a sampler that is always a little off. Each network gives one number for it, from its last check. It is only judged from 200 networks on.

These limits were written down on #4275 before the first run. **A number outside them is a reason to look, not yet a fault.** Run it again with another `--first-seed` and ten times the `--samples`. If it shows again, it is a fault.

Rounding only shows with many samples, so try a few networks with millions of them:

```bash
tools/wrong-answers/run.sh --methods likelihood-weighting --situations STATE --samples 5000000 --networks 12
```

## Reading the output

- `right` and `wrong` count networks.
- `failed` counts networks that ended with an error of the program or of UnBBayes.
- `message instead of an answer` is a refusal where there is an answer. It needs a look, like a wrong number.
- `says itself it isn't sure` is for Gibbs sampling, which can give numbers and say that they aren't reliable. It needs a look if that is more than one network in ten.
- `rightly refused` is a refusal of findings that can't all be true.

For the first three networks that need a look, the output has the seed, the steps and all tables. In the steps, `=` is a calculation, and `look` compares what is shown without calculating again.

## Limits

- Second-order samplers draw their tables from counts. Most of their cases have a million counts per column, where the tables are almost certain. Small counts are only tested without findings.
- The networks for second-order samplers have no rare findings, because they would take too long (#4325).
- Second-order Monte Carlo sampling is only tested without findings. By its documentation, a finding there changes only the nodes below it.

- **Most probable explanation:** all nodes are checked in it. With some unchecked it can be wrong (#3105).
- **Least probable explanation:** there are two methods, one for the numbers on the nodes and one for the combination in the status line. What a node shows for its other states has no written meaning, so it isn't compared.
- **Arc strength by Bayes factor:** only with one finding, and only in networks without a loop. Its documentation promises no more.

## Adding a method

Write a class that implements `Method`, or extends `UnBBayesMethod` for an ordinary network, and add it to `Methods.java`. Then check that it finds something: run it on a version with a known fault, or put one in.
