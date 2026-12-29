# Run record: the learn-back demonstration (L-back), first run

**DRAFT, revised after the research lead's review on #2737 (issuecomment-7992975633). No learner has run on any L-back
data, and none runs before this record merges.** Issue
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
| StarTrek | `StarTrek/StarTrek.owl` (`.ubf`) | named; **data pending the exact sampler, issue [#2741](https://github.com/UnBBayes/unbbayes/issues/2741)** (section 8) |

Lahore Bombing and PROGNOS are not in this run (the research lead's ruling of 2026-12-23). Vehicle Identification and
Fraud run first. StarTrek runs only once an exact sampler exists: #1911's sampler can't sample it (section 8). Its
population rule, sizes and seeds are fixed by an amendment to this record, committed before any learner runs on
StarTrek data.

## 2. Code

- **Learner:** A0 of the first run freeze of the generated-data part (H1, H2, H6), commit
  `c34e46425635ed5321d8b09e946bdc58cc632d2a` (freeze record, entry 28, R21), unchanged. Plan 2.6 requires that commit
  for the first two models only. This record uses it for every model of the run: a choice, so that one learner runs on
  all three, not a rule of the plan.
  - The frozen learner always considers the aggregators `VALUE`, `ANY` and `MODE`, as the primary runs did. `MODE` is
    not exported exactly (#1756), so a learned family that uses it is answered approximately in the comparison
    report's part (c). Nothing in the frozen settings is changed for this. **The decision quality of targets whose
    learned family uses `MODE` is reported apart from the exact ones, and the two are never averaged together.**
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

A population gives the number of entities of each type and how each relation given as data is drawn. A scale is a
multiple of the entity counts of the committed sample population of #1911 (`modules/unbbayes.learning.mebn/samples/`).
Every rule below, the sizes and the number of worlds are **a choice of this record**: plan 2.6 asks for a population
rule, at least two sizes and seeds, and leaves their values to the record.

**Vehicle Identification**, at scales **10 and 20** (a choice of this record): per scale 2 regions, 3 objects, 3
reports; 2 time steps at every scale (a choice of this record).
- `Location(object)` (V2): a region drawn uniformly (a choice of this record).
- `ReportedObject(report)` (V2): an object drawn uniformly, with replacement (a choice of this record).
- `ReportedRegion(report)` (V2): the region of the reported object (a choice of this record). The model reads both relations in one MFrag, and a
  report about an object in another region describes no situation the model was built for.

**Fraud v04**, at scales **3 and 5** (a choice of this record): per scale 2 agencies, 3 enterprises, 4 people, 2
procurements. Each relation's rule below is a choice of this record.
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

Vehicle Identification, measured the same way:

| Vehicle Identification scale | ground nodes | drawn | sampling time | peak memory |
|---|---|---|---|---|
| 1 | 34 | 25 | 1.6 s | 0.4 GB |
| 10 | 340 | 250 | 2.2 s | 0.8 GB |
| 20 | 680 | 500 | 3.4 s | 1.0 GB |

**Worlds.** Each model and scale has **5 training worlds** (a choice of this record), and each training world a test
world, drawn by the same rule with a seed of its own. The population of a world is drawn by its rule with the world's
seed, so populations differ between worlds.

**Smoke run, not counted.** Each model also runs once at scale 1 (one training world and its test world), to check the
pipeline end to end before the counted runs. Its numbers are reported as "smoke, not counted" and enter no table of
results: at scale 1, Vehicle Identification has 3 objects and Fraud 2 procurements, fewer than the budget's minimum of 5
entities.

## 5. Seeds

- **Base:** the development string `L-back development 2026-12-23`. It is not a commit (not 40 hexadecimal digits), and
  no data set of the freeze record is named `L-back/...`; `tests/test_lback.py` checks both against the committed freeze
  record.
- **Derivation:** plan section 1, rule 2, with the base in place of a run-freeze commit. The base seed of a data set *S*
  is the first eight hexadecimal digits, read as an integer, of the SHA-256 of `<base>:<S>` (UTF-8). *S* is
  `L-back/<model>/x<scale>/<train|test>`. World *i*, counted from 0, uses base + *i*. The same integer seeds the
  population rule (Python's `random.Random`) and the sampler (Java), which are separate generators. The base string and
  the naming of *S* are a choice of this record.

| *S* | base seed | |
|---|---|---|
| `L-back/vehicle-identification/x1-smoke/train` | 1874607265 | smoke, not counted |
| `L-back/vehicle-identification/x1-smoke/test` | 2334997747 | smoke, not counted |
| `L-back/vehicle-identification/x10/train` | 656986289 | |
| `L-back/vehicle-identification/x10/test` | 3860632897 | |
| `L-back/vehicle-identification/x20/train` | 3361811607 | |
| `L-back/vehicle-identification/x20/test` | 1448898410 | |
| `L-back/fraud-v04/x1-smoke/train` | 2050075168 | smoke, not counted |
| `L-back/fraud-v04/x1-smoke/test` | 1032806324 | smoke, not counted |
| `L-back/fraud-v04/x3/train` | 442905937 | |
| `L-back/fraud-v04/x3/test` | 3871391249 | |
| `L-back/fraud-v04/x5/train` | 3512229265 | |
| `L-back/fraud-v04/x5/test` | 1331724849 | |

44 worlds in all: per model, 2 smoke worlds and 2 scales × 5 items × 2 roles.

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
  - **The number of target entities is printed next to every decision-quality number.** When the budget is half the
    target's entities or more, the query gives no lift and is listed: picking half or more of the entities says little
    about the ranking (the research lead's rule for this record).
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

Each one cites a source that was opened and read, with the section read. The research lead approved them on #2737:
the three Fraud queries with these citations and the note on the paper's earlier model, the Vehicle Identification one
as "ours", kept apart, and the two StarTrek ones for the amendment that fixes StarTrek's data.

**What is known when deciding** (the research lead's rule for this record, #2737 issuecomment-7993236172): the report
and sensor variables that the model is built to observe are known, even where they descend from the target. No other
descendant of the target (a hidden state, an outcome or a decision) is known. Descendants are those of the whole
MTheory, arcs stated or not (`lback.context_check`). This applies to the listed queries; the mechanical queries keep the
plan's rule (section 6): every other column known. The models ship without documentation in the repository (no README, and the `.owl`
comments are PR-OWL's own boilerplate), so the sources are papers. Page numbers were not checked; sections were.

| model | target and state | known when deciding | source (opened) |
|---|---|---|---|
| Fraud v04 | `doFurtherInvestigation(procurement) = true` | the procurement's `hasValue` and `isProcurementFinished`; the people's `hasCriminalHistory`, `hasAdministrativeHistory`, `hasAnnualIncome`, `hasEducationLevel`; the enterprises' `isSuspendedForBiddingInPublicProcurements` | Carvalho, Laskey, Costa, Ladeira, Santos, Matsumoto, "Probabilistic Ontology and Knowledge Fusion for Procurement Fraud Detection in Brazil", URSW 2009, CEUR-WS Vol-527, paper 1 ([pdf](https://ceur-ws.org/Vol-527/paper1.pdf)). Section 1: the auditors decide whether further action, such as an investigation, is required. Section 3: procurements whose probability of fraud is above a threshold go to the responsible department |
| Fraud v04 | `isCompetitionCompromised(procurement) = true` | as above | the same paper, Section 3: a fake competition, when different bidders are in fact owned by the same person |
| Fraud v04 | `existsFrontInEnterprise(enterprise) = true` | as above | the same paper, Section 3 and its Fig. 8 (OwnerFront MFrag): detecting owners who act as a front for the real owner from their socio-economic attributes (education, income) |
| StarTrek (data pending) | `HarmPotential(starship, t) = true`; `OperatorSpecies(starship) = Klingon` | for `HarmPotential`: the sensor reports `SRClass`, `SRDistance` and the zones' `ZoneMD` (its only descendant is `DangerToSelf`). For `OperatorSpecies`: the sensor reports `SRClass` and `SRDistance` (sensors, known though they descend from it), and the zones' `ZoneNature`, `ZoneEShips` and `ZoneFShips`. Its other descendants (`CloakMode`, `StarshipClass`, `HarmPotential`, `DangerToSelf`, `ZoneMD`) are not known | Laskey and Costa, "Of Starships and Klingons: Bayesian Logic for the 23rd Century", UAI 2005 ([arXiv 1207.1354](https://arxiv.org/abs/1207.1354)). Section 2, "On Planets and Starships": the task is to detect Klingon starships and assess the level of danger they pose to one's own starship |
| Vehicle Identification | `ObjectType(object) = Tracked` | the reports about the object (`GISReport`, `ImageTypeReport`, `MTI`: reports, known though `ImageTypeReport` and `MTI` descend from `ObjectType`), and its region's `TerrainType` and `Weather`. `Speed`, a hidden state that descends from `ObjectType`, is not known | **ours, not from the documentation**, kept apart: no source describing this model was found. A different "Vehicle Identification" MTheory, in the MEBN-RM paper ([arXiv 1806.02455](https://arxiv.org/abs/1806.02455)), has other variables (VehicleClass, Follow) and is not this one |

The 2009 paper describes an earlier version of the procurement model, with other MFrags and variable names. The
queries take what the paper says the model is for and name v04's variables for it.

## 8. StarTrek and the sampler

**The blocker.** `ItExists(Starship)` is read by contexts, so a population must give it (an unknown context fails the
grounding), but it has parents, and #1911's sampler refuses a given node with drawn parents: sampling it given would
sample do(ItExists), not the world. Found on a two-starship test population; no learner ran.

**The ruling** (research lead, 2026-12-23): option (c) with (a) filed. StarTrek is named in this record, and its data
wait for an exact sampler: (a), a two-pass sampler that grounds and draws ItExists's ancestors and ItExists, then grounds
the rest with them as findings. Its issue is filed by the PM and placed by the Uber TL's split test: issue [#2741](https://github.com/UnBBayes/unbbayes/issues/2741).
Giving ItExists as true for every starship (option (b)) is out, since the plan asks for data with the meaning the engine
gives the theory.

**The exactness check for (a).** The two-pass sampler samples the joint exactly when (1) no context node reads a
descendant of ItExists, and (2) the MFrags of ItExists and of its ancestors read only relations given as data in their
contexts. `lback.context_check` computes both from `StarTrek.owl`, over every arc whether the language states it or
not; `tests/test_lback.py` pins the result.

- Descendants of ItExists: SRClass, SRDistance. Ancestors: ZoneEShips, ZoneFShips, ZoneNature.
- The 12 top-level context nodes, and the resident nodes each reads:

  | context | MFrag | variable | reads |
  |---|---|---|---|
  | CX1 | DangerToOthers_MFrag | IsOwnStarship | IsOwnStarship |
  | CX4 | DangerToOthers_MFrag | not | none (st ≠ s, ordinary variables) |
  | CX7 | DangerToSelf_MFrag | IsOwnStarship | IsOwnStarship |
  | CX8 | DangerToSelf_MFrag | not | none (st ≠ s, ordinary variables) |
  | CX13 | SensorReport_MFrag | not | IsOwnStarship |
  | CX14 | SensorReport_MFrag | equalto | Subject |
  | CX9 | Starship_MFrag | ItExists | ItExists |
  | CX10 | Starship_MFrag | not | IsOwnStarship |
  | CX11 | Starship_MFrag | equalto | StarshipZone |
  | CX3 | StarshipData_MFrag | ItExists | ItExists |
  | CX2 | StarshipExistence_MFrag | equalto | StarshipZone |
  | CX6 | Zone_MFrag | equalto | StarshipZone |

- (1) holds: no context reads SRClass or SRDistance.
- (2) holds: ItExists lives in StarshipExistence_MFrag (context CX2) and its ancestors in Zone_MFrag (CX6), and both
  read only `StarshipZone`, a relation given as data.

So (a) is exact for StarTrek. Its issue still needs the 1e-6 agreement test against the engine on a small StarTrek case
(plan 2.6) before StarTrek's data are drawn.

## 9. CI cost

`tests/test_lback.py`: 16 tests, 0.16 s on a laptop, no Java, in the mebn-learning job's Python suite; the slowest is
0.05 s (coverage of Fraud v04). Nothing else in CI changes: no new job, and the record's data are not sampled in CI.

## 10. Amendment 1 (2026-12-23): how the run is made

Committed before any counted run, with the code that runs it (#2747). The research lead's rulings of 2026-12-23 on
#2567; sections 1 to 9 are unchanged. How the harness works: [runs.md](runs.md).

1. **Code.** The run is made at the merge commit of this amendment: the sampler, `import`, `export` and `compare`
   unchanged from section 2, and new code only. `lback_run` runs the worlds, `lback_dq` the decision queries, and
   `QueryWorld` (module `unbbayes.learning.mebn`) the engine's queries. The learner is the frozen commit of section 2,
   run from a checkout whose HEAD and cleanliness are checked, in a child process.
2. **G-large** (the secondary setting, section 3): the frozen `learn_theory`, unchanged, with paths of at most three
   steps and at most three parents: *G-large's limits, searched in full; the frozen learner has no greedy search.* Its
   result is at least as good by the score; nothing is claimed about accuracy. If a family's candidate set is too large
   to search in full, the run stops and the research lead is told; there is no fallback.
3. **Templates outside the order** (section 3). `import` also makes templates of variables outside the reference inside
   the language (in Fraud v04: `isProcurementFinished`, a given relation imported as an attribute column, and
   `Person_Person.isRelated`, none of whose arcs the language states). They go first in the order, by name, so none can
   have a parent. They are listed in each world's `run.json` and in the report. An arc the learner draws from one of
   them counts as an extra arc in the repair distance, and the report also lists those arcs on a line of their own.
4. **The engine answers on the sampled world only** (section 6). The entity instances and findings that a model file
   carries are removed before each query, as the sampler removes them before it grounds a population (FraudInPublic-
   Procurement-v04 stores a `procurement1`, a leftover that is not part of the model). The model's knowledge base file is
   not read. The reference and the learned model go through the same path, `QueryWorld`; a test checks that
   `procurement1` is gone and that every finding of the call reaches the engine.
5. **`ONE` for decision queries** (section 6), a choice of this record: as in H5, one random related instance per slot
   and the best set of at most two slots, scored by BDeu plus the uniform prior. Its candidate slots are the paths of at
   most two steps to the *known* attributes: every other attribute for a mechanical query; the listed attributes and the
   given ones for a listed query. The training and the test world are imported together only so that they share their
   states. Tables are fitted on training rows only (an assert checks that no test row enters a fit), and the target
   column of the test world is hidden for every instance, the same way for every model. Each world records each query's
   candidate slots and the set chosen.
6. **States the training world never drew** (section 6). The learned model has no such state and gives the query's state
   probability 0 when it is one of them. The log-loss is not clipped, so it is infinite where it is infinite. Beside each
   log-loss the report gives the number of infinite rows, the mean over the finite rows (labelled finite), and per
   model and query the number of known values the learned model could not be given (a state its training world never
   drew). The reference gets every finding, and the report says that the learned model got fewer. Precision at the
   budget is unaffected.
7. **Gradient boosting** (section 6). Scikit-learn as an optional extra, **library and version: to be fixed by a later
   amendment**, before the baseline runs; the research lead's choice, waiting for Rommel's approval (#2567,
   issuecomment-7993955554). Tuned as plan 3.2 says: the library defaults plus B1's grid (learning rate 0.03, 0.1 or 0.3;
   at most 2, 4 or 8 leaves; at most 200 trees), chosen by log-loss on a validation fold of one fifth of the training
   rows, drawn by seed. If Rommel declines, a booster written in this package with the same grid, labelled "a booster we
   wrote". The counted runs do not wait for it: the worlds are stored, the boosting column is computed later on the same
   stored worlds, and the report says so.
8. **CI cost** of the code of this amendment: `tests/test_lback_run.py`, 19 tests, under a second, no Java;
   `QueryWorldTest`, 3 tests, about 2 s, in the module's Java tests. No new job; no record data are sampled in CI.

## 11. Amendment 2 (2026-12-23): the commit that runs

The run is made at the merge commit of #2757, the follow-up to #2747 (refs #2567), not at #2747's merge commit (653a3abe).
That PR adds the every-column train/test check of `ONE`'s rows (each imported row compared with its source row in every
column the import kept, so two rows with the same target cannot swap across the split unseen) and its swap test, and
records the interpreter and the sha256 of `uv.lock` beside the frozen commit in each world's `run.json` and in the
report. Nothing else changes.

## 12. Amendment 4 (2026-12-23): two defects of the evaluation, found after the counted results were seen

The counted runs were made at amendment 2's commit (`086aff1b5`). **Both defects below were found after their results
had been seen**, in the research lead's read of the report (UnBBayes PR #2791). They are in the evaluation path
(`lback_dq`), not in the sampler or the learner. **The 40 stored worlds and the learner's outputs are unchanged:
nothing is sampled or learned again. Only the evaluation runs again** on the stored worlds, at the merge commit of this
amendment (`python -m mebn_learning.lback_run evaluate`). Each world keeps its earlier measures as
`measures.before-amendment-4.json`, and its new `measures.json` records the evaluation's commit. Sections 1 to 11 are
unchanged, except as below.

1. **The engine's vanished answers were read as probabilities.**
   - When the findings' joint probability falls below float32's range, the engine returns every marginal as 0 and
     reports no error (UnBBayes #2792).
   - Example: a mechanical query on a Fraud test world at scale 3 gives 408 given and 372 drawn findings. Random subsets
     of the 372: 93 always answer; 334 or more never.
   - The evaluation read the 0 as the state's probability: log-loss infinite where the state happened, 0 where it did
     not. So the hand-built reference, which generated the data and gets the true findings, showed infinite rows.
   - **From this amendment, an answer the engine could not give is "not answered"**, the same way for the reference and
     for the learned model. A call any of whose answers' marginals sum below 0.5 gives that system no probabilities, no
     precision and no log-loss on that world. All answers of a call share one junction tree and one set of findings,
     so they vanish together.
   - **Where the reference did not answer, no system gets a lift on that world** (section 6: a query the engine can't
     compute gives no lift).
   - Answers whose marginals sum to anything else outside 1 ± 1e-6 are kept and flagged.
   - The report shows, per query and system: the number of worlds not answered and why; the answers flagged; and the
     infinite rows the earlier reading gave beside those left after this amendment. This shows how much of the learned
     model's infinite log-loss came from this mechanism.
   - Answering from the engine's float64 re-summation instead is a separate change (UnBBayes #2792), outside this
     record.
2. **A family the exporter did not write was still given to the learned model.**
   - The exporter does not write a family whose aggregator is `MODE` yet. In Vehicle Identification, `Speed` is one:
     `export-report.json` marks it `not_exported`.
   - The evaluation still sent `Speed`'s findings, and queries on `Speed`, to the learned model, which has no such node.
     Every call that carried them failed (`UNKNOWN_NODE`): under G-large, 6 of the 7 Vehicle Identification queries at
     both scales. The seventh, the listed query, carries no `Speed` finding.
   - **From this amendment, findings whose family was not exported are left out of the learned model's call**, and
     counted apart from those left out for a state the training world never drew. The reference still gets every
     finding.
   - **A query whose target was not exported is "not answered (family not exported)"** for the learned model.
   - The report says that `MODE` is not exported yet.
3. **The report** also gives, from the same read:
   - the number of worlds each system answered, beside its means, since means over fewer worlds are not comparable as
     they stand;
   - the definition of lift recovered, and that it is unstable when the reference's own lift is small (it can exceed 1);
   - which settings give identical decision-quality tables;
   - that the learned model's infinite log-loss comes from states its training world never drew, to which it gives
     probability 0; it says nothing about the structure it learned;
   - that a call the engine refuses for its cell budget (`CELL_CAP_EXCEEDED`) is "not answered (the call failed)", counted
     in the same table for both systems: the reference on Fraud ×5's `doFurtherInvestigation`, the learned model on
     Vehicle Identification's `any0` nodes. It is a limit of the engine, which this amendment does not change.
4. **CI cost:** `tests/test_lback_run.py` gains 6 tests, under a second together, with no Java.

## 13. Amendment 3 (2026-12-23): the gradient-boosting baseline's library

This fixes what amendment 1, item 7, left to a later amendment. It is written before the baseline runs, and comes
after amendment 4 in this file because it was merged later. Rommel allowed scikit-learn as an **optional extra only**,
"for now", worried about its size (#2567, issuecomment-7997988273).

1. **Library and version:** scikit-learn **1.9.1**, `sklearn.ensemble.HistGradientBoostingClassifier`.
   - It is installed only by the extra `boosting` (`uv sync --extra boosting`). It pulls in joblib 1.6.0,
     threadpoolctl 3.8.0, narwhals 2.31.0 and cloudpickle 3.1.3; numpy and scipy are already core.
   - Installed size of the extra: about 35 MB (scikit-learn 31 MB), on macOS arm64 with Python 3.11.
   - Neither the default install nor the preview plug-in zip contains any of them, and every module imports without
     them. `tests/test_boosting_extra.py` checks all three.
2. **Lock:** the baseline runs with the `uv.lock` of this amendment's merge commit, sha256
   `e468c2d60dd0edd6070bbb426c79201bbdf60a24c915bde2cfa6e737b94984c9` as committed here. The boosting run records the
   hash it used, in each world's measures and in the report; a different hash is reported, not hidden.
3. **The target:** binary. The class is "the target is in the query's state", and the baseline gives the probability of
   that class, which is what decision quality ranks and scores. A multiclass fit is not used.
4. **Features: the one-row table**, as B1's baseline (plan, section 2.7) builds it. There is one row per instance of the
   target, and it reads only the attributes the query treats as known: every other column for a mechanical query; the
   listed ones and the given relations for a listed query.
   - The slots are `ONE`'s candidate slots: paths of at most two steps to a known attribute (`core.candidate_slots`).
   - A slot that reaches one instance (to-one) gives that instance's value, missing when there is none.
   - A slot that reaches many (to-many) gives the count of related instances, the share of each state among them, and
     the most frequent state. Ties go to the first state in the schema; with no related instance the share and the
     mode are missing.
   - **Encoding:** states, to-one values and modes are integer codes in the schema's state order, passed as categorical
     features (`categorical_features`; every attribute has far fewer than 255 states). Counts and shares are numbers.
     A missing value is NaN, which the library handles natively.
   - Training rows come from the training world and test rows from the test world. The test world's target column is
     never read.
5. **Tuning: 10 candidates**, B1's rule (plan, section 2.7): the library defaults, plus 9 settings.
   - The 9 settings are learning rate 0.03, 0.1 or 0.3 × at most 2, 4 or 8 leaves (`max_leaf_nodes`), each with at most
     200 trees (`max_iter=200`).
   - **`early_stopping=False` in all 10**, so no candidate draws a split of its own. The library's `'auto'` turns
     early stopping on above 10,000 rows, with its own validation split.
   - `random_state` is the world's test seed (section 5). Every other parameter is the library default.
   - **Validation:** one fifth of the training rows of the target, rounded down, drawn with numpy's
     `default_rng([test seed, target index])`. The target index is the query's place in the fixed queries. Each
     candidate fits on the other four fifths and is scored by log-loss on the fold.
   - **The lowest log-loss wins. Ties** (within 1e-12) go to the earlier candidate in this order: the defaults first,
     then learning rate ascending, then leaves ascending. The winner is then fitted on all the training rows.
   - **When the fold cannot choose**, the defaults are used without selection, and the report names the reason. That
     is when the fold has fewer than 10 rows, or either part lacks one of the two classes.
6. **When the baseline gives no answer:** if the training rows hold only one class (the state never drawn, or drawn
   for every row), nothing is fitted. The baseline is "not answered (one class in training)" on that world, counted
   in amendment 4's table of reasons like the engine's, and it gets no precision, log-loss or lift there.
7. **The fold's limit:** training rows share related entities (two procurements with the same participant, two
   reports of one object), so the fold is not independent of the rows that fit. It can favour a setting that
   memorises shared neighbours. The choice is development tuning, not an estimate of accuracy.
8. **Two lock hashes:** the learner ran with the counted runs' `uv.lock` (amendment 2), and the baseline runs with
   this amendment's. The report states both.
9. **The fallback, designed and not built:** if the extra has to go, for its size or by Rommel's word, the package
   writes "a booster we wrote".
   - It would be numpy only: gradient boosting on log-loss with leaf-limited trees over histogram bins (255, as the
     library uses), with the same target, features, candidates, validation fold, tie rule and seed.
   - It would be reported under that name, never as scikit-learn's, and fixed by its own amendment before it runs.

## 14. Amendment 5 (2026-12-23): the evaluation again, with an engine that checks its answers

Section 13 is amendment 3 (the gradient-boosting baseline), a separate change (UnBBayes PR #2795). This amendment was
**written after the decision-quality results had been seen**, and before any answer of the new engine was. It follows
the research lead's ruling of 2026-12-23 (#2567, issuecomment-8011597136). Sections 1 to 12 stay as they are, except
as below.

1. **What was found.** With many findings that contradict each other, the engine could give a confident wrong answer
   with no error (UnBBayes #2926).
   - A state's weight leaves the range of the engine's numbers and becomes 0. Later findings can't bring it back.
   - What is left still adds up to 1, so amendment 4's rule, which looks at the sum, can't catch it. The
     double-precision answers of #2792 had the same defect.
   - The counted runs' engine (`086aff1b5`) has no check for this. The reference's calls carry from 250 to 2,000
     findings, listed queries included. So every decision-quality number in the report is in doubt until it is checked.
2. **What was already known when this was written.** Below, a *call* is one query on one world under one setting, and an
   *answer* is one instance of the query's target.
   - The research lead recomputed 434 of the learned model's 437 published calls in logarithms, without the engine, and
     none changed: each call's mean log-loss agrees within 4e-7, and its number of infinite rows is the same (#2567,
     issuecomment-8009884992). The other three were too large for that method.
   - The reference's answers had not been checked by anyone.
   - The old engine had been run again, with this amendment's code, on two of the 40 worlds (Fraud ×3 item 0 and Vehicle
     Identification ×10 item 0, both A0). It reproduced their published scores exactly.
3. **What runs.** Only the evaluation, on the 40 stored worlds: both models, all queries, the listed ones included, with
   the queries fixed before the counted runs. Nothing is sampled or learned again.
   - The measures, the budget, the seeds and `ONE` are unchanged.
   - **The code, for both engines,** is the head of this amendment's pull request (UnBBayes #3032) that the research lead,
     the reviewer and the Uber TL all approved before the run. A comment there names the full commit before the run
     starts, and every world's measures record it, with no uncommitted changes (`dirty` is false).
   - That head stays as it is until the run is finished. Afterwards only `main` may be merged into it, and no commit is
     rewritten.
   - **What merges is what ran.** The report gives the git tree hash of `python/mebn-learning/src` at the commit that ran
     and at the merge commit. If they differ, it lists the changed files and says why they can't change an answer; if one
     can, the evaluation runs again.
   - After the squash merge, the commit that ran is found through the pull request, which the report names beside it
     (`git fetch origin pull/3032/head`).
4. **Two engines, the same code.** The stored measures hold scores, not each answer, so the answers of the old engine
   are asked for again.
   - **Old:** the counted runs' build, at `086aff1b5601d480e4f0ec678e7f39fe1f041e24`. It must reproduce every published
     score exactly (amendment 4's, evaluated at `66025447d`). If it does not, nothing is compared until the reason is
     known.
   - **New:** a build of `b7b55c46b6b5b941958d2c0a42c444a784450697` (#2966). It computes every question with findings in
     logarithms too, and gives that answer when its first one is more than 1e-5 away.
   - **A limit of the new engine:** it keeps its first answer when that is within 1e-5 of the check, in absolute terms.
     So a probability shown as 0 can really be anything up to 1e-5, and its log-loss is then infinite where the true one
     is large but finite.
   - The full commit and a hash of the class path of each engine are recorded and published.
5. **A question the new engine could not check** is "not answered (the engine's check could not run)", for that model on
   that world. The engine's error is `EVIDENCE_UNDERFLOW`. Findings that are impossible under the model
   (`IMPOSSIBLE_EVIDENCE`) and calls over the cell budget (`CELL_CAP_EXCEEDED`) are not answered either, each under its
   own reason. Without the reference's answer no system gets a lift on that world, as before.
6. **What is published,** whatever it shows:
   - the old and the new tables, side by side, for every query and system;
   - where the two engines answered different worlds for a query and system, also both engines' means over the worlds
     that both answered, since the means over each engine's own worlds can't be compared;
   - for each model, how many answers moved, and the largest change. An answer moved when the probability of any of its
     states changed by more than 1e-5, or when one engine gave a number that is not finite (NaN) and the other a finite
     one. The answers with such a number are also counted apart, and the largest change leaves them out. The two settings share their test worlds, so the reference's answers are counted
     once, over the distinct test worlds, and only that number is quoted;
   - the calls that only one of the two engines answered;
   - the infinite rows of both engines, described as "probability 0, or below 1e-5" (item 4).
7. **The rule for stopping.** The new engine's answers for the learned model should be the old ones (item 2). If any of
   them moved, in any of the 437 calls, the run stops there and the research lead is told. **Once the difference is
   explained, everything in item 6 is published, whatever it shows.**
   - For the 434 calls recomputed, a move would mean that one of the three calculations is wrong. For the other three it
     contradicts only the old engine.
   - The recomputation compared means of the log-loss, so a small move can appear without contradicting it.
   - A learned call that the new engine can't check is not a move. It is reported as not answered, and doesn't stop the
     run.
8. **What replaces the report's do-not-cite note** (#2939): the new tables, or the statement that nothing changed. The
   earlier tables stay in the side-by-side view.
9. **CI cost:** `tests/test_lback_run.py` gains 8 tests, about a second together, with no Java.

**Note of 28 December 2026, after the run.** The rules above are unchanged.

- **Result:** no answer moved, for either model ([report](report.md#the-same-worlds-with-an-engine-that-checks-its-answers)).
- **Item 8 doesn't apply yet:** the report keeps its do-not-cite note. Both engines ignore the earlier time step in Vehicle Identification (repaired by #3574), so the reference's answers there can be wrong. A later amendment computes the numbers again.
- **A correction to section 12, item 1:** five of the reference's calls that it read as vanished in float32 are ones that the newer engine calls impossible. They aren't impossible: the engine had two faults (#3574, #4194), and MEBN 1.26.0 has both repairs. They stay *not answered* in these tables.

## 15. Amendment 6 (2026-12-24): the baseline's `uv.lock`

This changes one thing in amendment 3, item 2, before the baseline runs: the `uv.lock` that it runs with.

- **Now:** sha256 `42fbf7dfd9d39968223bbff38cb19694397ed0739e54671bd0bbcce6c2cba86e`.
- **Before:** `e468c2d60dd0edd6070bbb426c79201bbdf60a24c915bde2cfa6e737b94984c9`.
- **The only difference** is the version of this package, 0.2.0 to 0.3.0.dev0 (#3639). Every other package has the same version and the same hashes.

The boosting run still records the hash it used, and a different one is reported, not hidden.

## 16. Amendment 7 (2026-12-25): the baseline's `uv.lock`, after 0.3.0

This changes one thing in amendment 6, before the baseline runs: the `uv.lock` that it runs with.

- **Now:** sha256 `4728cd654d7538f82f16f0a4d32cecadf10ed327e3b5ad6a4c04f175efb39b40`.
- **Before:** `42fbf7dfd9d39968223bbff38cb19694397ed0739e54671bd0bbcce6c2cba86e`.
- **The only difference** is the version of this package, 0.3.0.dev0 to 0.4.0.dev0 (#3998). Every other package has the same version and the same hashes.

The boosting run still records the hash it used, and a different one is reported, not hidden.

## 17. Amendment 8 (2026-12-26): the baseline's `uv.lock`, after the cut of 0.4.0

This changes one thing in amendment 7, before the baseline runs: the `uv.lock` that it runs with.

- **Now:** sha256 `ad8cb911a10588e533f5e1183232af2950fd65b122567014558f15bf43cbb3d5`.
- **Before:** `4728cd654d7538f82f16f0a4d32cecadf10ed327e3b5ad6a4c04f175efb39b40`.
- **The only difference** is the version of this package, 0.4.0.dev0 to 0.5.0.dev0 (#3994). Every other package has the same version and the same hashes.

The boosting run still records the hash it used, and a different one is reported, not hidden.

## 18. Amendment 9 (2026-12-29): the baseline's `uv.lock`, after the cut of 0.5.0

This changes one thing in amendment 8, before the baseline runs: the `uv.lock` that it runs with.

- **Now:** sha256 `c46f0ed3dc79bb620cdd6a01752bd16d98feceadc58a486741da1e3fc4175c62`.
- **Before:** `ad8cb911a10588e533f5e1183232af2950fd65b122567014558f15bf43cbb3d5`.
- **The only difference** is the version of this package, 0.5.0.dev0 to 0.6.0.dev0 (#4510). Every other package has the same version and the same hashes.

The boosting run still records the hash it used, and a different one is reported, not hidden.
