# Experiment 7 — what the deterministic part of an ontology buys the learner

Research code, 2026-12-13. It answers a question from `../../pr-owl-extension.md`: should the
axioms of an ontology be used before the probabilistic part is learned, learned together with it,
or mined from the same data?

## Question

```mermaid
flowchart LR
    O["Ontology axioms<br/>E ≡ A, D defined by A"] -->|"GIVEN: reason first"| C["Counts"]
    KB["Recorded assertions<br/>some wrong, some missing"] --> C
    KB -->|"MINED: dependencies with<br/>few exceptions"| O2["Mined 'axioms'"] --> C
    C --> P["Exact family posterior<br/>of the child"]
```

Three sub-questions, each about one family (a child and its candidate parents):

- **A. Redundant candidates.** If two properties are equivalent, or a class is defined by a
  property value, does a learner that does not know it split its posterior?
- **B. Open world.** If the class assertions of some members are missing, does counting on what
  is recorded hurt, and does materialising the entailed assertions first repair it?
- **C. Mining.** Can a threshold on exceptions tell an axiom with a few wrong assertions from a
  strong probabilistic rule?

## Setup

One entity type with attributes: a property `A` (4 values); `E`, the same property recoded
(equivalent); a class `D` defined as "`A` is one of two values"; `B` (2 values); two unrelated
properties; and `W`, which equals `B` for 97% of entities (a rule, not an axiom). The child
depends on `D` (world "class") or on `A` itself (world "value"), and on a second parent that is
`B` or `W` with equal chance. A class assertion or a value of `E` is wrong with probability 0 or
2%; the assertion of a true member of `D` is absent with probability 0, 30% or 60%.

| arm | what it does |
|---|---|
| `UNAWARE` | counts on the recorded assertions; all seven candidates |
| `GIVEN` | uses the ontology first: drops `E`, recomputes `D` from `A` for every entity, excludes the redundant family {`A`, `D`} |
| `MINED` | mines functional dependencies with at most 5% exceptions from the training data and uses them as `GIVEN` uses axioms; a mined equivalence removes the second candidate |

The learner is the exact family posterior of the other experiments (BDeu, at most two parents,
uniform prior over parent sets). 800 replicates per setting and size; 50, 200 and 1,000 entities;
excess log-loss on 4,000 fresh entities recorded in the same way.

## Result

Full tables: `results/summary.md`. Means, with 95% half-widths of at most 0.05 on the shares.

**B. Open world: reason first, then count** (world "class").

| data | arm | chose the class, 200 entities | chose the class, 1,000 | excess log-loss, 200 | excess log-loss, 1,000 |
|---|---|---|---|---|---|
| clean | `UNAWARE` | 0.95 | 1.00 | 0.016 | 0.002 |
| clean | `GIVEN` | 0.95 | 1.00 | 0.016 | 0.002 |
| 2% wrong assertions | `UNAWARE` | 0.91 | 0.79 | 0.028 | 0.010 |
| 2% wrong assertions | `GIVEN` | 0.95 | 1.00 | 0.016 | 0.002 |
| and 30% of members unasserted | `UNAWARE` | 0.26 | 0.02 | 0.054 | 0.005 |
| and 30% of members unasserted | `GIVEN` | 0.96 | 1.00 | 0.017 | 0.002 |
| and 60% of members unasserted | `UNAWARE` | 0.07 | 0.00 | 0.056 | 0.005 |
| and 60% of members unasserted | `GIVEN` | 0.95 | 1.00 | 0.017 | 0.002 |

**A. Equivalent candidates** (world "value", `UNAWARE`, 1,000 entities). On clean data the
probability of being a parent is 0.50 for `A` and 0.50 for `E`, and the right parents are named
exactly in 0.52 of replicates against 0.98 for `GIVEN`. Prediction is not affected (excess
log-loss 0.004 for both). With 2% wrong values in `E` the tie breaks towards `A` (0.90 against
0.10).

**C. Mining** (share of replicates in which the dependency is declared, at 50 / 200 / 1,000 entities).

| data | exceptions allowed | `A` ≡ `E` (planted) | `A` determines `D` (planted) | the 97% rule, declared an axiom |
|---|---|---|---|---|
| clean | 0% | 0.83 / 1.00 / 1.00 | 0.83 / 1.00 / 1.00 | 0.23 / 0.00 / 0.00 |
| clean | 5% | 0.83 / 1.00 / 1.00 | 0.83 / 1.00 / 1.00 | 0.82 / 0.96 / 1.00 |
| 2% wrong | 0% | 0.39 / 0.04 / 0.00 | 0.29 / 0.01 / 0.00 | 0.21 / 0.00 / 0.00 |
| 2% wrong | 2% | 0.65 / 0.80 / 0.93 | 0.60 / 0.60 / 0.56 | 0.56 / 0.28 / 0.04 |
| 2% wrong | 5% | 0.76 / 1.00 / 1.00 | 0.74 / 1.00 / 1.00 | 0.83 / 0.96 / 1.00 |
| 2% wrong, 30% unasserted | 5% | 0.79 / 1.00 / 1.00 | 0.01 / 0.01 / 0.00 | 0.79 / 0.96 / 1.00 |

**What adopting a mined "axiom" costs.** `MINED` removed `W` as "equivalent to `B`" in 0.82,
0.96 and 1.00 of replicates. When `W` was the true second parent, the chosen family contained it
in 0.00 of replicates at 1,000 entities against 0.99 for the other arms, and the excess log-loss
was 0.0167 against 0.0029.

## What it shows

1. **Using the ontology before counting costs nothing on clean, complete data** (the two arms
   are equal to the third decimal), because the score already prefers the class to the raw
   property when the class is the right summary (0.95 at 200 entities).
2. **It is what keeps class-level structure learnable when assertions are incomplete.** With 30%
   of members unasserted, the unaware learner drops the class (0.26 at 200 entities, 0.02 at
   1,000) and loses three times as much at 200 entities (0.054 against 0.017 nats). With the
   definition, the reasoner restores the memberships and nothing is lost.
3. **Equivalent candidates make the named structure a coin flip** and leave prediction intact.
   An equivalence axiom, or a person's choice of the preferred property, settles it. Wrong values
   in one of the two break the tie only slowly (0.43 against 0.19 at 200 entities).
4. **No threshold separates an axiom with noisy assertions from a strong rule.** A tolerance of
   5% finds the planted axioms despite 2% wrong assertions, and declares the 97% rule an axiom in
   almost every replicate. Zero tolerance rejects the rule from 200 entities on, and rejects the
   real axioms as soon as any assertion is wrong. At 50 entities even zero tolerance accepts the
   rule in 0.23 of replicates. The likelihood cannot tell the two apart; only the ontology or a
   person can.
5. **Under the open world a definition is not mined at all** (0.00 to 0.01), because missing
   members look like exceptions.
6. A clean class is an attractive coarse summary: at 200 entities `GIVEN` picks the class in
   some replicates of world "value" in which the truth is finer, at no cost in log-loss
   (right parents 0.44 against 0.53 with 30% unasserted; 0.058 against 0.057 nats).
7. **A rule shows itself through its consequences.** When the near-copy W (equal to B for 97% of
   entities) is the real second parent, the learner that keeps both candidates has W in the
   chosen family in 0.27, 0.69 and 0.99 of replicates at 50, 200 and 1,000 entities; when B is
   the real one it has B in 0.32, 0.70 and 0.99. About 30 exceptional entities are enough to tell
   the two apart. An axiom with independent recording errors could not produce this, because its
   exceptions predict nothing (`pr-owl-extension.md`, Proposition 6).

## Verdict

**Stratified, not joint.** Axioms stated in the ontology are applied before counting: typing as
a hard constraint, entailed class memberships materialised, equivalent candidates merged, and
exceptions reported. Regularities mined from data are shown to the user as proposals with their
exception counts and are never adopted silently. The probabilistic part is learned on top. The
only path back is a report: a learned family whose table is close to 0 and 1 is flagged as a
candidate axiom.

## Limits

- One entity type and two kinds of axiom (equivalent property, class defined by a value). The
  relational axioms (domain, range, functional property) are already built into the slots of
  the other experiments and are not varied here.
- The class has a definition. For a class with necessary conditions only, a reasoner cannot
  restore missing members, and the gain in point 2 does not apply.
- `A` itself is recorded without error. If it is wrong, the entailed memberships inherit the
  errors.
- The miner is an approximate functional-dependency test with fixed support (5 entities per
  value) and three tolerances. Rule miners with a partial-completeness confidence were not run;
  for a unary class assertion that confidence is not defined in the same way.
- The harm of a wrongly adopted axiom is shown for one rule strength (97%).

## Run

```bash
uv run python exp7_ontology_axioms/run.py
```

About ten seconds. `--quick` runs 40 replicates per cell.
