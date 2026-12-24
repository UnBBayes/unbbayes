# Coverage: what part of a hand-built MTheory the learner's language can state

`python -m mebn_learning.coverage` reads a PR-OWL 1 MTheory (the `.owl` beside each `.ubf` in `examples/mebn`) with the
standard library only and applies the coverage rules of the evaluation plan, section 2.6 (rules V1 to V4 for variables,
A1 to A3 for arcs, and the gate rule). It learns nothing and samples nothing. It is new code that no frozen command
imports, and it is a demonstration step: the five models are *learn-back (demonstration)* material and never a
confirmation set (plan, section 2.6, rule 1).

```bash
python -m mebn_learning.coverage "Name=path/to/model.owl" ...          # the report of each model
python -m mebn_learning.coverage --table "Name=path/to/model.owl" ...  # one Markdown table
```

## What it reports, per model

- the counts of MFrags, resident, input and context nodes and ordinary variables (they equal the `Type=` counts of
  the `.ubf` file of each model; a test checks it);
- the variables stated **directly** (V1, V2) and **with link tables** (V3, V4), and every variable left out, with the
  rule it fails;
- every arc, with the rule that states it or leaves it out (A1, A2, A3), the number of steps, whether the reading
  needs link tables, whether it is stated loosely (an inequality, or a condition on an entity of the path other than the
  child's), and how the local distribution uses the parent (by value, any, all, a count, two parents on one related
  instance); an arc whose parent the distribution never names is left out of every count and listed;
- a variable that the file lists as its own direct parent: that is no arc, and it is in no count (an arc from an earlier time step of the
  same variable, through an input node, is one);
- the gates (a true-or-false variable of the child's own entity without parents, or its negation) and the conditions
  on the child that are no gate;
- the reference inside the language: its slots (stated arcs), its gates, and their sum (the denominator of "effort
  saved", #1912); stated arcs beyond two parents of one variable; the context nodes by kind.

## The five models

From the `.owl` files of `examples/mebn` as they are at commit `75bc88b4b`. Committed output: [the table](coverage/table.md)
and [the reports, arc by arc](coverage/reports.txt); a test regenerates both and fails if they differ.

| MTheory | Variables stated: direct / with link tables | Arcs counted | Arcs stated: direct / with link tables | Of them loosely | Not stated | Gates | Conditions on the child that are no gate | Stated arcs beyond two parents |
|---|---|---|---|---|---|---|---|---|
| Vehicle Identification | 8 / 10 of 10 | 8 | 4 / 6 | 0 | 2 | 0 | 0 | 0 |
| StarTrek | 10 / 17 of 17 | 24 | 9 / 20 | 7 | 4 | 7 | 6 | 1 |
| Lahore Bombing (39) | 4 / 6 of 18 | 29 | 0 / 0 | 0 | 29 | 0 | 0 | 0 |
| PROGNOS (v02) | 13 / 16 of 18 | 18 | 10 / 11 | 1 | 7 | 0 | 0 | 0 |
| Fraud in Public Procurement (v04) | 18 / 23 of 24 | 17, and 1 left out | 5 / 11 | 1 | 6 | 0 | 0 | 2 |

**Changed on 24 December 2026 (#3040):** StarTrek has 24 arcs, of which 4 aren't stated. Before, it said 25 and 5. The file lists `ZoneMD` as
its own direct parent. UnBBayes skips such an entry, so it is no arc, and the tool now leaves it out and names it in the report. The real
dependence, on `ZoneMD` at the step before, still counts. Over the five models, 48 arcs aren't stated, not 49. No stated arc changed.

The other values are those of the research lead's proof of concept (comment on #1910), and the first and last rows agree with
her hand reading and the reviewer's independent one (#1920). Lahore Bombing has no stated arc: each of its 29 arcs has at
one end a variable of two entities with parents, or a relation given as data as the parent, so its reference inside the
language is empty. The arc that Fraud leaves out is `doFurtherInvestigation <- hasToChangeCommittee`: the local
distribution never names the parent.

## Limits

- Five shapes of context node are read, under `and`: `x = R(y)`, `R(x, y)`, `not (x = y)`, `B(x)` and `not B(x)`. The five
  models have no other shape. Another shape is listed in the report as *undecided* and the arcs of its MFrag are decided
  without it.
- How a local distribution uses a parent is read by a pattern over its text, not by parsing it.
- A condition counts for an arc only when its variable is the child's or lies on the chain; a context node binds every
  ordinary variable of its MFrag, so the engine may treat an off-chain condition differently. No case in the five models.
- PR-OWL 2 files are not read.
- The arcs of StarTrek, Lahore Bombing and PROGNOS were not checked by hand beyond the cases named on #1910 and #1920.

A change to the coverage of the five models after the run record of the demonstration is a deviation (plan, section 1,
rule 8).
