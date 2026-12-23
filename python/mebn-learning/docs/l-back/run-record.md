# Run record: the learn-back demonstration (L-back), first run

**DRAFT for the research lead's review. No learner has run on any L-back data.** Issue
[#2567](https://github.com/UnBBayes/unbbayes/issues/2567) (S3), which supersedes #1913. Evaluation plan,
[section 2.6](../evaluation-plan.md#26-hand-built-mtheories-learned-back-a-demonstration-since-version-12).

Plan 2.6 asks that the populations, at least two sizes and the seeds be fixed in a *run record*, a commit made before any
learner runs on the data. This page is that record. The part that code computes (populations, seeds, template orders) is
`mebn_learning.lback` ([source](../../src/mebn_learning/lback.py), tests in `tests/test_lback.py`).

**Label.** Every number obtained from these data is **learn-back (demonstration)**: development data, not confirmation.
It enters no confirmatory test and is never pooled with a generated set, C-indep, C-rich, C-pub or a real database (plan
2.6, rule 1).

## 1. The models

| model | MTheory (`examples/mebn/`) | in this run |
|---|---|---|
| Vehicle Identification | `VehicleIdentification/VehicleIdentification.owl` (`.ubf`) | yes |
| Fraud in Public Procurement v04 | `CGU/FraudInPublicProcurement-v04.owl` (`.ubf`) | yes |
| StarTrek | `StarTrek/StarTrek.owl` (`.ubf`) | **open: see section 8** |

Lahore Bombing and PROGNOS are not in this run (the research lead's ruling of 2026-12-23).

## 2. Code

- **Learner:** A0 of the first run freeze of the generated-data part (H1, H2, H6), commit
  `c34e46425635ed5321d8b09e946bdc58cc632d2a` (freeze record, entry 28, R21), unchanged. Plan 2.6 requires that commit
  for the first two models only. This record uses it for every model of the run: a choice, so that one learner runs on
  all three, not a rule of the plan.
  - The frozen learner always considers the aggregators `VALUE`, `ANY` and `MODE`, as the primary runs did. `MODE` is
    not exported exactly (#1756), so a learned family that uses it is answered approximately in the comparison
    report's part (c). The report marks those families, and nothing in the frozen settings is changed for this.
- **Everything else** (the sampler of #1911, `import`, `export`, `compare`, `e2e` and this module) runs at the merge
  commit of this record, unchanged. The sampler grounds the MTheory with UnBBayes and samples the ground network forward;
  its posteriors agree with the engine's within 1e-6 on small cases ([sampling.md](../sampling.md)), as plan 2.6 asks.

## 3. Learner settings

- **Primary:** A0 with the settings of the primary runs: paths of at most two steps, at most two parents.
- **Secondary:** the settings of G-large.
- **Template order** (plan 2.6): an order of the reference inside the language in which every stated arc goes from an
  earlier variable to a later one, taking at each step the first variable by name among those whose parents are placed.
  `lback.template_order` computes it. Names are the MTheory's; the run maps them to the learner's `Table.Column`
  names through `mapping.json`.

| model | template order |
|---|---|
| Vehicle Identification | MTI, TerrainType, GISReport, ObjectType, Speed, Weather, ImageTypeReport |
| Fraud v04 | hasAdministrativeHistory, hasAnnualIncome, hasCriminalHistory, hasCleanHistory, hasEducationLevel, hasMemberRelatedToParticipant, hasRelatedParticipants, hasToChangeCommittee, hasValue, isFrontFor, existsFrontInEnterprise, isCompetitionCompromised, doFurtherInvestigation, isSuspendedForBiddingInPublicProcurements, isOwnEnterpriseSuspendedForBiddingInPublicProcurements |

## 4. Populations and sizes

A population gives the number of entities of each type and how each relation given as data is drawn. Scale 1 has the
entity counts of the committed sample population of #1911 (`modules/unbbayes.learning.mebn/samples/`).

**Vehicle Identification**, at scales **1 and 10**: per scale 2 regions, 3 objects, 3 reports; 2 time steps at every
scale.
- `Location(object)` (V2): a region drawn uniformly.
- `ReportedObject(report)` (V2): an object drawn uniformly, with replacement.
- `ReportedRegion(report)` (V2): the region of the reported object. The model reads both relations in one MFrag, and a
  report about an object in another region describes no situation the model was built for.

**Fraud v04**, at scales **1 and 5**: per scale 2 agencies, 3 enterprises, 4 people, 2 procurements.
- `worksFor(person)`, `hasProcurementOwner(procurement)` (V2): an agency drawn uniformly. No context reads them, so the
  sampler grounds neither.
- `isParticipantIn(enterprise, procurement)` (V3): 3 enterprises per procurement, drawn without replacement.
- `hasWinnerOfProcurement(procurement)` (V2): one of its participants, drawn uniformly.
- `isMemberOfCommittee(person, procurement)` (V3): 2 people per procurement, drawn without replacement.
- `isResponsibleFor(person, enterprise)` (V3): one person per enterprise, drawn uniformly.
- `livesAtSameAddress(person, person)` (V3, symmetric): the people are shuffled into consecutive pairs, and each pair
  shares an address with probability 0.5; every other pair, and a person with themself, false.
- `isProcurementFinished(procurement)`, a gate that two contexts read: true with probability 0.5.
- Every pair of a V3 relation is given, false pairs included (a pair not given is unknown, not false).

The fixed numbers of participants and committee members keep every table of the ground network the same size at every
scale.

**Why Fraud stops at 5.** Its ground network grows with the square of the scale, through the pairs of people. Measured
on one world, with a seed that is not one of this record's:

| Fraud v04 scale | ground nodes | drawn | sampling time | peak memory |
|---|---|---|---|---|
| 1 | 116 | 70 | 1.6 s | 0.4 GB |
| 2 | 372 | 196 | 1.8 s | 0.4 GB |
| 3 | 768 | 378 | 2.0 s | 0.6 GB |
| 5 | 1,980 | 910 | 3.3 s | 1.0 GB |
| 7 | 3,752 | 1,666 | 44 s | 1.3 GB |
| 10 | — | — | out of a 3 GB heap after 10 min | — |

Vehicle Identification at scale 10: 340 ground nodes, 250 drawn, 2.2 s, 0.8 GB.

**Worlds.** Each model and scale has **3 training worlds**, and each training world a test world, drawn by the same rule
with a seed of its own. The population of a world is drawn by its rule with the world's seed, so populations differ
between worlds.

## 5. Seeds

- **Base:** the development string `L-back development 2026-12-23`. It is not a commit (not 40 hexadecimal digits), and
  no data set of the freeze record is named `L-back/...`; `tests/test_lback.py` checks both against the committed freeze
  record.
- **Derivation:** plan section 1, rule 2, with the base in place of a run-freeze commit. The base seed of a data set *S*
  is the first eight hexadecimal digits, read as an integer, of the SHA-256 of `<base>:<S>` (UTF-8). *S* is
  `L-back/<model>/x<scale>/<train|test>`. World *i*, counted from 0, uses base + *i*. The same integer seeds the
  population rule (Python's `random.Random`) and the sampler (Java), which are separate generators.

| *S* | base seed |
|---|---|
| `L-back/vehicle-identification/x1/train` | 4091882851 |
| `L-back/vehicle-identification/x1/test` | 4283027191 |
| `L-back/vehicle-identification/x10/train` | 656986289 |
| `L-back/vehicle-identification/x10/test` | 3860632897 |
| `L-back/fraud-v04/x1/train` | 95678385 |
| `L-back/fraud-v04/x1/test` | 609131698 |
| `L-back/fraud-v04/x5/train` | 3512229265 |
| `L-back/fraud-v04/x5/test` | 1331724849 |

`python -m mebn_learning.lback populations --out DIR` writes every population with its SHA-256 in `populations.json`.

## 6. Measures

- **Coverage** (plan 2.6), counted on each MTheory before any learning, in both readings, direct and with link tables:
  [coverage.md](../coverage.md), committed output in `docs/coverage/`. For the two models of this run:

  | MTheory | variables stated, direct / with link tables | arcs counted | arcs stated, direct / with link tables | gates | stated arcs beyond two parents |
  |---|---|---|---|---|---|
  | Vehicle Identification | 8 / 10 of 10 | 8 | 4 / 6 | 0 | 0 |
  | Fraud v04 | 18 / 23 of 24 | 17, and 1 left out | 5 / 11 | 0 | 2 |

- **Repair effort** (plan section 4): the template-level structural Hamming distance between the learned theory and the
  reference inside the language, and *effort saved*. The arcs of the model that are not stated are counted beside it.
- **Decision quality** (plan section 4): precision at the budget, lift recovered and log-loss, for the learned theory,
  the reference (the hand-built MTheory, with probabilities from the UnBBayes engine), `ONE`, and gradient boosting on
  the one-row table with count and mode features. The budget is 10% of the target's entities in the test world, rounded
  up, and at least 5. A query whose reference difference is below 0.05, or that the engine can't compute, is listed and
  gives no lift.
  - **Mechanical queries:** every attribute of the reference inside the language that has a parent or a child there.
    Its state is the rarest that occurs in the largest training world of the model (that of the first seed listed
    among several of that size; ties between states: the first in the schema), the same for every size and seed. It is
    computed after sampling and before learning. The target's column is hidden in the test world and every other column
    is known.
    - Vehicle Identification: TerrainType, GISReport, ObjectType, Speed, Weather, ImageTypeReport (MTI has no stated
      arc).
    - Fraud v04: the 15 variables of the template order above except hasToChangeCommittee, whose only arc names a
      parent the local distribution never uses, so coverage leaves it out (14 targets).

    `lback.mechanical_targets` computes both lists.
  - **Listed queries:** see section 7.

## 7. Listed decision queries

Each one cites its source. **None is final: the research lead approves them.** The models ship without documentation in
the repository (no README, and the `.owl` comments are PR-OWL's own boilerplate), so the sources are papers. Section
numbers marked *to confirm* are not checked yet.

| model | target and state | known when deciding | source |
|---|---|---|---|
| Fraud v04 | `doFurtherInvestigation(procurement) = true` | the procurement's `hasValue` and `isProcurementFinished`; its committee members' and its participants' responsible people's `hasCriminalHistory`, `hasAdministrativeHistory`, `hasAnnualIncome`, `hasEducationLevel`; enterprises' `isSuspendedForBiddingInPublicProcurements` | Carvalho et al., the procurement-fraud probabilistic ontology papers (URSW 2010; LNCS 7123, 2013): the model's stated purpose is to point out procurements that need further investigation. Section *to confirm* |
| Fraud v04 | `isCompetitionCompromised(procurement) = true` | as above | as above, *to confirm* |
| Vehicle Identification | `ObjectType(object) = Tracked` | every report about the object (`GISReport`, `ImageTypeReport`, `MTI`), its region's `Weather` | **no source found yet**: if none, this one is *ours, not from the documentation*, and is kept apart |

## 8. Open questions for the research lead

1. **StarTrek can't be sampled by #1911's sampler as it stands.** `ItExists(Starship)` is read by contexts, so a
   population must give it, but it has parents (ZoneEShips, ZoneFShips), and the sampler refuses a given node with drawn
   parents, since sampling it given would sample do(ItExists) rather than the world. Options:
   (a) extend the sampler (its own issue and PR) to draw ItExists's ancestors, draw ItExists, then ground the rest with
   it as a finding;
   (b) give ItExists as a gate, true for every starship, and record that StarTrek is sampled under do(ItExists = true);
   (c) keep StarTrek in this record but run it after (a).
2. **Scale 1 can't give a decision-quality lift.** At scale 1, Vehicle Identification has 3 objects and Fraud 2
   procurements, fewer than the budget's minimum of 5 entities. Keep scale 1 (it still gives repair effort and the
   comparison report), or replace it with a larger size (for example Vehicle Identification 10 and 20, Fraud 3 and 5)?
3. **Items:** 3 training worlds per model and scale. Enough?
4. **Listed queries:** approve, change or replace those of section 7.
