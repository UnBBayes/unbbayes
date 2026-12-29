# Huge MEBN tables: can a formula take their place?

**Status:** Decided, not built for now — **Issue:** [#4453](https://github.com/UnBBayes/unbbayes/issues/4453) — **Updated:** 2026-12-28 —
**Scripts and data:** [`mebn-summary-nodes/`](https://github.com/UnBBayes/unbbayes/tree/main/docs/research/evaluation/mebn-summary-nodes)

**Context.** In a MEBN model, one node can depend on many rows of data, such as a town on all its houses. Its table grows by a factor with every
row, and MEBN refuses a table that is too large. Rommel asked whether a formula or an approximation could replace such tables. This note keeps
the study, the design and the result, so that nobody has to start again.

**In short**

- **A formula works and stays exact,** but only under a condition (below). A test for that condition accepted no wrong case.
- **It rarely helps once some values are known.** With half of them known, it solves 1 of the 82 tables that stay too large.
- **It helps when nothing is known:** 99 of 167.
- **Decision (28 December 2026):** not built for now. Three smaller steps, all exact, come first: [#3227](https://github.com/UnBBayes/unbbayes/issues/3227),
  [#4397](https://github.com/UnBBayes/unbbayes/issues/4397) and [#4475](https://github.com/UnBBayes/unbbayes/issues/4475).

## When to open this again

- A real model or question needs answers **before there are data**, about groups of about 20 rows or more; or
- a real model needs a **count or a share without an upper limit** over many rows, such as *at least 30% of the houses*.

A question made up to show the formula doesn't count.

## The idea

A table often needs only one thing from all its rows: how many are red, or which colour is the most common. A *summary node* holds just that.

**Example.** A town's type depends on the most common colour of 20 houses, with 3 colours. The full table needs a column for each of the 3^20
combinations, about 3.5 billion. The summary node has 3 states. One pass over the houses calculates their probabilities.

| What the table asks for | Numbers kept for 100 rows | Exact? |
|---|---|---|
| Anything (the full table) | about 10^30 with 2 values | yes, if it fits |
| A count or a share, 2 values | 101 | yes, under the condition |
| The most common of 3 values | 5,151 | yes, under the condition |

## The condition

Three terms: the *reader* is the node whose table reads the rows. A *shared unknown* is an unknown node that several of these nodes depend on; the
pass runs once for every combination of their values. The *asked node* is the one that the question is about.

> Take away the arcs from the rows to their reader. Given the shared unknowns, no unknown row may be connected to another unknown row, to the reader
> or its other parents, or to the asked node. And no row may itself be a shared unknown.

Known values stay as findings for what is above them. They don't only add to the count: a red house also says something about its town.

**It is easy to get this wrong.** The first version looked only at the rows among themselves, and neither the study nor its review noticed. In this example, the
reader has another parent Q, and Q and one row depend on the same unknown node:

| | Probability |
|---|---|
| Right | 0.3810 |
| With a summary that ignores Q's link | 0.3000 |

The first test script missed it too, because it took each row's probability from the full network. **A test has to calculate the answer from the
small network that the engine would build.** It also has to find wrong answers when a part of the condition is switched off.

## What the experiment showed

The bar was fixed before the run: with half of the values known, the formula had to solve at least half of the tables that the three steps leave.
Everything ran in Python, outside UnBBayes.

**Does it help?** 40 made-up databases with 355 groups of rows that a node reads. The ranges are 95% ranges.

| Values known | Too large today | Solved by leaving known values out (#4475) | Of the rest, solved by the formula |
|---|---|---|---|
| 95% | 167 | 167 | – |
| **Half** | 167 | 85 | **1 of 82: 1.2%** (0 to 4.1%) |
| None | 167 | 0 | 99 of 167: 59% (51 to 68%) |

With half of the values known, 61 of the 82 groups are tied directly, for example by a known node that reads two of the rows.

**Does anybody need counts and shares?** We found nobody. All 60 counts in the scripts of the example models have an upper limit, and a chain of small
tables solves those. Our script guide shows two counts without a limit, but only to explain the language. Of 81 questions about larger example models that were refused, none fails because of a count (#3227).

**Is it right?** 4,000 small random networks for each line, against the sum over all possible worlds:

| Part of the condition switched off | Accepted | With a wrong answer |
|---|---|---|
| **none** | 3,829 | **0** |
| apart from each other | 4,000 | 700 |
| apart from the reader's other side | 3,829 | 122 |
| apart from the asked node | 3,829 | 275 |

A second script with its own random graphs tested the condition in another way. In two runs of 6,000 graphs it accepted 3,949 and 3,952, none wrong.

**Is it fast?** One pass, in plain Python:

| Rows | Time |
|---|---|
| Most common of 3 values, 300 rows | 2.9 s |
| Most common of 5 values, 60 rows | 10.5 s |
| Share, 10,000 rows | 4.4 s |

A group can need many passes. The one group that was solved with half of the values known needs 81.

## How it could be built

- **After #4397,** because the test needs the same map of which node reads which.
- **The script compiler** recognises a count, a share, a mean or a most common value over one set of rows.
- **The network builder** runs the test before any table exists, adds the summary node, and gives its shared unknowns the finding that the rows carry.
- **A group that fails the test** keeps today's way: the table if it fits, else the message.
- **The size** is probably weeks of work. That is a guess.

## Approximations

None is needed below about 100,000 rows. What we know about their errors:

| Approximation | Error |
|---|---|
| A normal curve for a count or share | known beforehand; at 10,000 rows at most 0.0075 in one example, really 0.0004 |
| Sampling (likelihood weighting) | estimated on the way: ±0.007 with 10,000 samples in one example. Not safe when the findings are very unlikely |
| Belief propagation with loops | unknown |

## What isn't certain

- The databases are made up. We counted tables, not real questions.
- UnBBayes' engine wasn't used, and nobody timed a whole question.
- The search for shared unknowns is simple. A better one could solve some of the 19 groups that need too many passes, but not the 61 that are tied.

## To repeat it

In `docs/research/evaluation/mebn-summary-nodes`; `count_groups.py` needs the Python environment of `python/mebn-learning`.

```bash
python small_networks.py 4453 1000 none      # or "each other", "reader side", asked
python random_graphs.py . 1 6000             # and seed 3
python count_groups.py ../../../../python/mebn-learning/src 10 40 groups.json
python ranges.py groups.json
python speed.py 1 4
```

The times differ between computers. Before these scripts were added here, ties between equally good sets got a fixed order, so two counts in the table
above differ slightly from the first run (122 instead of 124, and 275 instead of 282).

## Sources

- Kisyński and Poole, *Lifted aggregation in directed first-order probabilistic models*, IJCAI 2009. It has the same kind of condition; we read the
  passages about it.
- Milch and others, *Lifted probabilistic inference with counting formulas*, AAAI 2008. We read the parts on counting.
- Van den Broeck and Darwiche, *On the complexity and approximation of binary evidence in lifted inference*, NIPS 2013,
  [arXiv:1311.6591](https://arxiv.org/abs/1311.6591). Abstract only: why known values make such methods hard.
- Cheng and Druzdzel, *AIS-BN*, JAIR 13, 2000, [arXiv:1106.0253](https://arxiv.org/abs/1106.0253). Abstract only: sampling with unlikely findings.
