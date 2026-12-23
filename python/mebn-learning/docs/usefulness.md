# Measures of usefulness

`mebn_learning.usefulness` computes the three measures of usefulness of the evaluation plan, version 1.2 (section 4),
and the cost beside them ([#1912](https://github.com/UnBBayes/unbbayes/issues/1912)). It is a library for the learn-back
demonstration ([#1913](https://github.com/UnBBayes/unbbayes/issues/1913)) and, later, for C-rich. Every number it gives
is descriptive: the plan sets no bar for these measures, and the bars come by a later amendment.

It is new code that no frozen command of 0.1.0 imports (a test checks that no module of the package imports it). It
reads development seeds only; no confirmation seed and no sealed domain goes into it.

## What it computes, and what it does not

The measures take the probabilities each system gives; they do not compute them. For each decision query the harness
of the demonstration passes the probability that each entity of the test world is in the state:

- the learned theory and the reference: answered by the UnBBayes engine (the reference is the hand-built MTheory, with
  its own parameters);
- `ONE` and gradient boosting on the one-row table with count and mode features: from their own code.

The coverage of a hand-built model (what part of it the language can state, and its *reference inside the language*)
comes from `python -m mebn_learning.coverage` ([coverage](coverage.md)).

## Decision quality

A **decision query** (`DecisionQuery`) names the target attribute, the state that matters and the attributes known. For a
*mechanical* query every other column is known (Q1 of H7); a *listed* query names what is known.

- **Budget** (`budget`): 10% of the target's entities in the test world, rounded up, and at least 5; never more than
  there are.
- **Ranking and ties** (`pick`): the entities are ranked by the probability of the state, and the top of the budget is
  picked. Ties are broken by an order drawn by the seed: a permutation of the entities, the same for every system of the
  query. Equal means equal as floating-point numbers.
- **Precision at the budget**: the share of the picked entities that are in the state.
- **Lift recovered**: (precision − base rate) / (reference precision − base rate), where the base rate is the share of
  the state among the target's entities in the test world. A query for which the reference lifts the precision by less
  than 0.05, or for which the engine cannot compute the reference, is listed and gives no lift: its precision and
  log-loss are still reported. Exactly 0.05 counts.
- **Log-loss**: minus the mean natural log of the probability given to what happened (p when the entity is in the state,
  1 − p when not), over the same entities. It is not clipped: a probability of 0 for what happened gives infinity.

`decision_quality(query, in_state, probabilities, reference, seed)` returns these for every system and for the
reference (its own lift is 1). `render` writes one Markdown table and lists the queries that give no lift.

**Mechanical queries** (`mechanical_queries`): one per attribute of the reference inside the language that has a parent
or a child there. Its state is the rarest that occurs in the largest training world (among several of that size, the one
listed first in the run record; ties between states: the first in the schema), the same for every size and seed. The
queries are fixed before learning: they read the training worlds' counts, never a learned theory.

## Repair effort

`repair_effort(learned, reference)` is the template-level structural Hamming distance between the learned theory and
the reference inside the language: the slots and gates to add, remove or correct. A slot is a child, a path and a parent
attribute; the aggregator is not part of it.

- Slots pair one to one by the pairing that gives the smallest distance: equal slots first, then each remaining reference
  slot with a remaining learned slot of the same child and parent attribute (another path: one correction).
- A gate on the right child with another subclass or sign is one correction.
- Every other difference is one addition or one removal.

**Effort saved** is 1 − distance / size of the reference (its slots and gates, its distance from a theory without
parents). It is negative when the learned theory is further from the reference than that. A reference without slots and
gates has no effort saved; the distance is given alone. The hand-built model's arcs that the language cannot state are
carried beside it (`unstated_arcs`): no learner in this language saves those repairs.

For one family this is the distance R20 of the 0.1.0 secondary outputs (`secondary.slot_distance`); a test checks they
agree. `theory_from_families` turns the learner's families (`child -> (slots, gate)`) into the `Theory` it compares.

## Cost

`cost(records)` adds up the wall time (`seconds`) of the run records and keeps the largest peak memory (`peak_rss_mb`).
A record without `seconds` is refused, so a cost is never too low without saying so.

## Tests

`tests/test_usefulness.py` checks each number on an example computed by hand: the budget at its edges; ties at the
budget broken by the seed's order (and each tied entity picked about as often); precision, lift recovered (positive,
zero and negative) and log-loss; a query the reference cannot answer better than chance, and one the engine cannot
compute; the repair distance and effort saved, at its ends and with one-to-one pairing; the mechanical queries' choice
of state; the cost; and that no module of the package imports this one.
