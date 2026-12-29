# Learn-back (demonstration): the counted runs

> **Do not cite any decision-quality number on this page** (28 December 2026, [#2567](https://github.com/UnBBayes/unbbayes/issues/2567)). They will be computed once more, with one published engine for everything.
>
> - **The first doubt is settled.** With many findings, the engine could give a wrong answer that looks normal ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)). We asked everything again with an engine that checks its answers, and [no answer changed](#the-same-worlds-with-an-engine-that-checks-its-answers).
> - **There is a second reason.** In Vehicle Identification, an object's speed depends on its speed one time step earlier. The data were made that way, but both engines ignored the earlier speed, so the reference's answers there can be wrong. [#3574](https://github.com/UnBBayes/unbbayes/pull/3574) repaired this in MEBN on 24 December, after both engines were built.
> - **What it covers:** every decision-quality table, paired table and log-loss below, and all of [comparison.md](comparison.md).
> - **What still stands:** repair effort, and the 40 worlds as sampled and learned. The decision-quality numbers in the archives' `measures.json` files are the same ones, so don't cite those either.

Made at commit `086aff1b5601d480e4f0ec678e7f39fe1f041e24` (#2757), as amendment 2 of the [run record](run-record.md) fixes, on 2026-12-23: 40 worlds (Vehicle Identification at scales 10 and 20, Fraud in Public Procurement v04 at scales 3 and 5, five worlds each, settings A0 and G-large), each through `heavyrun`, one at a time. The frozen learner ran from a clean checkout; each world's `run.json` records its commit, interpreter and `uv.lock` hash, and all 40 agree with the line below. How the runs work: [runs.md](runs.md).

The stored worlds (every world folder, its `run.json` and `measures.json`, and the run log) are kept as one archive, 4.3 MB, sha256 `8f6852e99cb6a9982dcdbb5631c7599c8271bc456b36163d466227bffd6fa44a`. The gradient-boosting column is computed later on exactly these worlds.

**Evaluated again under amendment 4** ([run record](run-record.md) section 12), on a copy of those worlds; nothing was sampled or learned again:

- the evaluation ran at amendment 4's merge commit, `66025447d052692beef29637d83222a41b9a5c8a` (#2794), recorded in every world's `measures.json`. Each world keeps its earlier measures as `measures.before-amendment-4.json`;
- the engine it called is the counted runs' build, at `086aff1b`. Section 12 runs only the evaluation again: main's engine has since changed its answers themselves (#2731 refuses evidence of probability zero; #2792 answers underflowing evidence in double precision), which would change what the systems answer, not only how the answers are read;
- the re-evaluated worlds are one archive, 4.2 MB, sha256 `feff158543d0ce5a7c9f30bf064732a086510ea15d0ef8fe81f6291e302c6979`, with the run's log;
- an earlier caveat here covered only the large mechanical queries, and said that an engine with #2792 would be enough. Both were wrong: see the note at the top.

## The same worlds with an engine that checks its answers

**No answer changed.** Amendment 5 ([run record](run-record.md), section 14) asked every question again on the 40 stored worlds, with the old engine and with a newer one. The newer one computes each question with findings a second time, in logarithms. [comparison.md](comparison.md) has every table side by side.

| model asked | answers from both engines | changed by more than 0.00001 | calls that neither engine answered |
|---|---|---|---|
| learned | 12,100 | 0 | 6 |
| reference | 7,102 | 0 | 10 |

The largest change was 0. The old engine also gave every score that was published before.

**What this shows:** the defect of #2926 changed no answer here. **What it doesn't show:** that the numbers are right, because both engines share the fault with the earlier time step. It also says nothing about how good the learned models are.

**The calls that neither engine answered**

- **Too large:** all 6 of the learned model and 5 of the reference's need more table cells than the engine allows.
- **Called impossible, but possible:** the other 5 of the reference's. The generator drew these findings, so they can happen. The tables below say *evidence of probability 0 in float32* for them, and that reason is wrong. We looked for the cause in three of them:
  - **Vehicle Identification ×20, `TerrainType` (1 call):** the ignored earlier speed. An object that isn't a vehicle was *Slow* and then *Stationary*. The generator gave that a probability of 0.05. The engine used the row for *no earlier speed*, which gives 0.
  - **Fraud, `hasRelatedParticipants` and `hasMemberRelatedToParticipant` (4 calls, 2 of them examined):** the engine left out a relation that the question didn't depend on, but kept the finding that this relation explained. Without it, the finding looked impossible. [#4194](https://github.com/UnBBayes/unbbayes/pull/4194) repaired this in MEBN 1.26.0. By the code's reasoning, this fault can only block a call; it can't change an answer. We haven't tested that. The next calculation will.
  - With MEBN 1.26.0's repairs, all 5 calls get an answer. We asked only that, and calculated no scores.

**How it was run** (28 December 2026)

- **The evaluation's code,** for both engines: `fa2a450dc3ceb8b2c9fdefe2d3f4159088673b51`, the approved head of UnBBayes PR [#3032](https://github.com/UnBBayes/unbbayes/pull/3032), with no uncommitted changes. To get it: `git fetch origin pull/3032/head`.
- **Old engine:** `086aff1b5601d480e4f0ec678e7f39fe1f041e24`, class path sha256 `09311bdde4906059a52f76f89101278528952014755adad52f232ddd2570f71a`.
- **New engine:** `b7b55c46b6b5b941958d2c0a42c444a784450697` (#2966), class path sha256 `c0d16d582dc645b34763145c30d35db71213e003925c11641941ef25518fcd14`.
- **Java:** Temurin 21.0.13.1+2. `javac` compiled both engines, without Maven. The hashes are the same as those of the first builds, of 23 December.
- **A first attempt** stopped after 13 worlds of the old engine. Its files were lost, and nothing from it was used.
- **The worlds** with every answer are one archive, 9.4 MB, sha256 `b336609ca10a9dd71a260cd712df9837a1fab356eaef9490c114ea5225e105f8`.

**What merges isn't exactly what ran,** because `main` went on. The git tree of `python/mebn-learning/src` was `77f2d993481211dc080731a208cacf844ec8ce21` at the run's commit, and is `9250bcd309377cf09d02e6ef4058e02872954c48` after `main` was merged in (`28d31c430620e14af119940034bcb329f305e7fa`).

- **The check:** with the merged code, all 40 worlds were scored again from their stored answers, without an engine. Every score is the same, and no field is new.
- **The evaluation itself** (`lback_dq.py` and `lback_run.py`) is the code that ran, unchanged.
- **Five other files that it uses changed.** The check covers what scoring uses of them:
  - `core.py`: scoring and listing a family's candidate parents, which `ONE` uses.
  - `relational.py` and `importer.py`: options and records for a user's own tables, which the evaluation doesn't use.
  - `e2e.py`: how `e2e` runs. The evaluation uses only its function that writes JSON files.
  - `mtheory.py`: how the Java part is found and started. This can't change an answer. The evaluation uses two of its functions: `identifier` is unchanged, and `java_command` builds the same command. Only its error for a missing Java differs.
- The other changed files take no part in it.

## The counted runs' tables

**Reading the Vehicle Identification tables** (the research lead's read of the re-evaluation):

- the learned model's decision-quality column depends on the learner not choosing MODE. A family whose aggregator is MODE, or that has such a family among its parents, is not exported yet: the exporter does not write it at all (the learned `.ubf` has no such node), so the learned model answers no query on it. The worlds the learned model answers are therefore chosen by its own output; the "paired" table under each decision-quality table gives every system's means over the same worlds, and is the one to compare systems by;
- repair effort reads the learned theory, MODE families included, while decision quality reads the export, which lacks them. The two columns of one world can rest on different parts of the learned structure.

The tables below are written by `python -m mebn_learning.lback_run report`, unedited: from the measures `evaluate` wrote at `66025447`, by the report code of this change, which adds the paired tables (no measure is computed again).

**Learn-back (demonstration).** Development data, not confirmation; never pooled with other sets.  Run record: `docs/l-back/run-record.md`.

The gradient-boosting baseline is not in these tables: it is computed later on the same stored worlds (the research lead's ruling of 2026-12-23). G-large is G-large's limits, searched in full; the frozen learner has no greedy search, so its result is at least as good by the score, and nothing is claimed about accuracy.

Learner `c34e46425635ed5321d8b09e946bdc58cc632d2a`; interpreter 3.11.18 macOS-27.3-arm64-arm-64bit; `uv.lock` sha256 `b2df90d28b7b4600faa8f05f2754a33d985921211f4193b791105c7c4bf40296`.

Evaluated at `66025447d052692beef29637d83222a41b9a5c8a`, under amendment 4 of the record.

Settings that give the same decision quality:

- fraud-v04, x3: the decision-quality tables of A0 and G-large are identical, world by world.

## fraud-v04, x3, A0

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 12 | 11 | -0.091 |
| 1 | 11 | 11 | 0.000 |
| 2 | 11 | 11 | 0.000 |
| 3 | 10 | 11 | 0.091 |
| 4 | 11 | 11 | 0.000 |

Templates outside the record's order (placed first, no parents): Person_Person.isRelated, Procurement.isProcurementFinished.
- item 0: arcs drawn from them (extra arcs in the repair distance): none
- item 1: arcs drawn from them (extra arcs in the repair distance): none
- item 2: arcs drawn from them (extra arcs in the repair distance): none
- item 3: arcs drawn from them (extra arcs in the repair distance): none
- item 4: arcs drawn from them (extra arcs in the repair distance): none

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | exact | 6 | 5 of 5 | 5 of 5: 0.240 / - / 0.845 | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.360 / - / 0.430 |
| existsFrontInEnterprise = true | listed | exact | 9 | 5 of 5 | 5 of 5: 0.120 / - / 0.552 | 5 of 5: 0.120 / - / inf | 5 of 5: 0.280 / - / 0.012 |
| isCompetitionCompromised = true | listed | exact | 6 | 5 of 5 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.480 / - / 0.373 |
| doFurtherInvestigation = true | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.360 / - / 0.227 |
| existsFrontInEnterprise = true | mechanical | exact | 9 | 5 of 5 | 5 of 5: 0.160 / - / 0.553 | 5 of 5: 0.160 / - / inf | 5 of 5: 0.280 / - / 0.000 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.001 |
| hasAnnualIncome = From60kTo100k | mechanical | exact | 12 | 2 of 5 | 5 of 5: 0.120 / 0.111 / 0.459 | 5 of 5: 0.120 / 0.111 / inf | 5 of 5: 0.200 / 1.000 / 0.364 |
| hasCleanHistory = true | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.006 |
| hasCriminalHistory = NeverInvestigated | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.001 |
| hasEducationLevel = Graduate | mechanical | exact | 12 | 2 of 5 | 5 of 5: 0.160 / 1.000 / 0.354 | 5 of 5: 0.160 / 1.000 / inf | 5 of 5: 0.160 / 1.000 / 0.297 |
| hasMemberRelatedToParticipant = false | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.960 / - / 0.474 | 5 of 5: 0.960 / - / inf | 4 of 5: 1.000 / - / 0.000 |
| hasRelatedParticipants = false | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.960 / - / 0.280 | 5 of 5: 0.960 / - / inf | 3 of 5: 1.000 / - / 0.000 |
| hasValue = From500kTo1000k | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.240 / - / 0.608 | 5 of 5: 0.240 / - / 0.628 | 5 of 5: 0.240 / - / 0.514 |
| isCompetitionCompromised = true | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.480 / - / 0.193 |
| isFrontFor = true | mechanical | exact | 108 | 0 of 5 | 5 of 5: 0.055 / 0.258 / 0.078 | 5 of 5: 0.073 / 0.480 / inf | 5 of 5: 0.127 / 1.000 / 0.000 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 9 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | 16 / 0 | 0 / 0.845 (finite) | 0 / 0.773 (finite) | 0 / 0.430 (finite) |
| existsFrontInEnterprise = true | listed | 16 / 0 | 0 / 0.552 (finite) | 3 / 0.341 (finite) | 0 / 0.012 (finite) |
| isCompetitionCompromised = true | listed | 16 / 0 | 0 / 0.802 (finite) | 0 / 0.802 (finite) | 0 / 0.373 (finite) |
| doFurtherInvestigation = true | mechanical | 30 / 0 | 0 / 0.773 (finite) | 0 / 0.773 (finite) | 0 / 0.227 (finite) |
| existsFrontInEnterprise = true | mechanical | 27 / 0 | 0 / 0.553 (finite) | 3 / 0.254 (finite) | 0 / 0.000 (finite) |
| hasAdministrativeHistory = NeverInvestigated | mechanical | 30 / 0 | 0 / 0.025 (finite) | 0 / 0.025 (finite) | 0 / 0.001 (finite) |
| hasAnnualIncome = From60kTo100k | mechanical | 25 / 0 | 0 / 0.459 (finite) | 4 / 0.190 (finite) | 0 / 0.364 (finite) |
| hasCleanHistory = true | mechanical | 30 / 0 | 0 / 0.025 (finite) | 0 / 0.025 (finite) | 0 / 0.006 (finite) |
| hasCriminalHistory = NeverInvestigated | mechanical | 30 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasEducationLevel = Graduate | mechanical | 26 / 0 | 0 / 0.354 (finite) | 4 / 0.077 (finite) | 0 / 0.297 (finite) |
| hasMemberRelatedToParticipant = false | mechanical | 29 / 0 | 0 / 0.474 (finite) | 1 / 0.374 (finite) | 0 / 0.000 (finite) |
| hasRelatedParticipants = false | mechanical | 29 / 0 | 0 / 0.280 (finite) | 1 / 0.180 (finite) | 0 / 0.000 (finite) |
| hasValue = From500kTo1000k | mechanical | 23 / 0 | 0 / 0.608 (finite) | 0 / 0.628 (finite) | 0 / 0.514 (finite) |
| isCompetitionCompromised = true | mechanical | 30 / 0 | 0 / 0.802 (finite) | 0 / 0.802 (finite) | 0 / 0.193 (finite) |
| isFrontFor = true | mechanical | 27 / 0 | 0 / 0.078 (finite) | 3 / 0.042 (finite) | 0 / 0.000 (finite) |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | 30 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | 30 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| hasMemberRelatedToParticipant = false | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 5 | 0 | 5 / 0 |
| hasRelatedParticipants = false | mechanical | reference | not answered (evidence of probability 0 in float32): 2 of 5 | 0 | 10 / 0 |

## fraud-v04, x5, A0

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 9 | 11 | 0.182 |
| 1 | 10 | 11 | 0.091 |
| 2 | 13 | 11 | -0.182 |
| 3 | 9 | 11 | 0.182 |
| 4 | 11 | 11 | 0.000 |

Templates outside the record's order (placed first, no parents): Person_Person.isRelated, Procurement.isProcurementFinished.
- item 0: arcs drawn from them (extra arcs in the repair distance): none
- item 1: arcs drawn from them (extra arcs in the repair distance): none
- item 2: arcs drawn from them (extra arcs in the repair distance): Procurement.hasValue <- Procurement.isProcurementFinished
- item 3: arcs drawn from them (extra arcs in the repair distance): none
- item 4: arcs drawn from them (extra arcs in the repair distance): none

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | exact | 10 | 5 of 5 | 5 of 5: 0.360 / - / 0.740 | 5 of 5: 0.280 / - / inf | 0 of 5: not answered |
| existsFrontInEnterprise = true | listed | exact | 15 | 0 of 5 | 5 of 5: 0.320 / 0.700 / 0.564 | 5 of 5: 0.320 / 0.700 / inf | 5 of 5: 0.480 / 1.000 / 0.063 |
| isCompetitionCompromised = true | listed | exact | 10 | 5 of 5 | 5 of 5: 0.400 / - / 0.794 | 5 of 5: 0.360 / - / 0.769 | 5 of 5: 0.560 / - / 0.380 |
| doFurtherInvestigation = true | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.480 / - / 0.596 | 5 of 5: 0.480 / - / inf | 5 of 5: 0.560 / - / 0.179 |
| existsFrontInEnterprise = true | mechanical | exact | 15 | 0 of 5 | 5 of 5: 0.400 / 0.625 / 0.632 | 5 of 5: 0.440 / 0.925 / inf | 5 of 5: 0.480 / 1.000 / 0.000 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | exact | 20 | 4 of 5 | 5 of 5: 0.960 / -3.000 / 0.057 | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 1.000 / 1.000 / 0.031 |
| hasAnnualIncome = From60kTo100k | mechanical | exact | 20 | 3 of 5 | 5 of 5: 0.040 / -1.000 / 0.484 | 5 of 5: 0.040 / -1.000 / inf | 5 of 5: 0.080 / 1.000 / 0.396 |
| hasCleanHistory = true | mechanical | exact | 20 | 4 of 5 | 5 of 5: 0.960 / -3.000 / 0.042 | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 1.000 / 1.000 / 0.007 |
| hasCriminalHistory = NeverInvestigated | mechanical | exact | 20 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.001 |
| hasEducationLevel = Graduate | mechanical | exact | 20 | 3 of 5 | 5 of 5: 0.120 / 1.000 / 0.270 | 5 of 5: 0.120 / 1.000 / inf | 5 of 5: 0.120 / 1.000 / 0.257 |
| hasMemberRelatedToParticipant = false | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.920 / - / 0.406 | 5 of 5: 0.920 / - / inf | 5 of 5: 1.000 / - / 0.000 |
| hasRelatedParticipants = false | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.920 / - / 0.260 | 5 of 5: 0.920 / - / 0.260 | 4 of 5: 1.000 / - / 0.000 |
| hasValue = From500kTo1000k | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.320 / - / 0.848 | 5 of 5: 0.360 / - / 0.777 | 5 of 5: 0.320 / - / 0.589 |
| isCompetitionCompromised = true | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.520 / - / 0.588 | 5 of 5: 0.520 / - / 0.580 | 5 of 5: 0.600 / - / 0.127 |
| isFrontFor = true | mechanical | exact | 300 | 2 of 5 | 5 of 5: 0.047 / 0.630 / 0.041 | 5 of 5: 0.033 / 0.444 / inf | 5 of 5: 0.080 / 1.000 / 0.000 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 20 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 15 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | 14 / 0 | 0 / 0.740 (finite) | 6 / 0.404 (finite) | not answered |
| existsFrontInEnterprise = true | listed | 14 / 0 | 0 / 0.564 (finite) | 1 / 0.404 (finite) | 0 / 0.063 (finite) |
| isCompetitionCompromised = true | listed | 14 / 0 | 0 / 0.794 (finite) | 0 / 0.769 (finite) | 0 / 0.380 (finite) |
| doFurtherInvestigation = true | mechanical | 31 / 0 | 0 / 0.596 (finite) | 6 / 0.214 (finite) | 0 / 0.179 (finite) |
| existsFrontInEnterprise = true | mechanical | 36 / 0 | 0 / 0.632 (finite) | 1 / 0.159 (finite) | 0 / 0.000 (finite) |
| hasAdministrativeHistory = NeverInvestigated | mechanical | 36 / 0 | 0 / 0.057 (finite) | 1 / 0.015 (finite) | 0 / 0.031 (finite) |
| hasAnnualIncome = From60kTo100k | mechanical | 34 / 0 | 0 / 0.484 (finite) | 3 / 0.349 (finite) | 0 / 0.396 (finite) |
| hasCleanHistory = true | mechanical | 36 / 0 | 0 / 0.042 (finite) | 1 / 0.000 (finite) | 0 / 0.007 (finite) |
| hasCriminalHistory = NeverInvestigated | mechanical | 37 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasEducationLevel = Graduate | mechanical | 35 / 0 | 0 / 0.270 (finite) | 2 / 0.175 (finite) | 0 / 0.257 (finite) |
| hasMemberRelatedToParticipant = false | mechanical | 35 / 0 | 0 / 0.406 (finite) | 2 / 0.275 (finite) | 0 / 0.000 (finite) |
| hasRelatedParticipants = false | mechanical | 37 / 0 | 0 / 0.260 (finite) | 0 / 0.260 (finite) | 0 / 0.000 (finite) |
| hasValue = From500kTo1000k | mechanical | 29 / 0 | 0 / 0.848 (finite) | 0 / 0.777 (finite) | 0 / 0.589 (finite) |
| isCompetitionCompromised = true | mechanical | 37 / 0 | 0 / 0.588 (finite) | 0 / 0.580 (finite) | 0 / 0.127 (finite) |
| isFrontFor = true | mechanical | 36 / 0 | 0 / 0.041 (finite) | 1 / 0.034 (finite) | 0 / 0.000 (finite) |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | 37 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | 37 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | reference | the call failed (CELL_CAP_EXCEEDED): 5 of 5 | 0 | 0 / 0 |
| hasRelatedParticipants = false | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 5 | 0 | 10 / 0 |

Notes:

- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e1, existsFrontInEnterprise__e13, existsFrontInEnterprise__e4, existsFrontInEnterprise__e7, hasMemberRelatedToParticipant__c1, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c6, hasMemberRelatedToParticipant__c8, hasMemberRelatedToParticipant__c9, hasRelatedParticipants__c6, hasToChangeCommittee__c1, hasToChangeCommittee__c10, hasToChangeCommittee__c2, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, hasToChangeCommittee__c8, hasToChangeCommittee__c9, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p17, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p6, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p9, isRelated__p17_p9, isRelated__p6_p9, isRelated__p9_p17, isRelated__p9_p6, alone has 134217728), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e1, existsFrontInEnterprise__e3, existsFrontInEnterprise__e6, existsFrontInEnterprise__e7, existsFrontInEnterprise__e9, hasCleanHistory__p16, hasCleanHistory__p17, hasCleanHistory__p2, hasCleanHistory__p6, hasCleanHistory__p8, hasMemberRelatedToParticipant__c10, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c9, hasRelatedParticipants__c10, hasRelatedParticipants__c2, hasRelatedParticipants__c3, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p1, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p10, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p11, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p12, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p19, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p20, isRelated__p12_p19, isRelated__p1_p19, alone has 67108864), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e10, existsFrontInEnterprise__e11, existsFrontInEnterprise__e6, existsFrontInEnterprise__e7, hasMemberRelatedToParticipant__c1, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c7, hasMemberRelatedToParticipant__c8, hasToChangeCommittee__c3, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, isCompetitionCompromised__c2, isCompetitionCompromised__c8, isCompetitionCompromised__c9, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p14, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p5, isRelated__p14_p20, isRelated__p5_p15, isRelated__p5_p20, isRelated__p5_p4, isRelated__p5_p6, isRelated__p6_p2, isRelated__p6_p5, alone has 33554432), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e12, existsFrontInEnterprise__e14, existsFrontInEnterprise__e7, hasMemberRelatedToParticipant__c10, hasMemberRelatedToParticipant__c2, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c8, hasToChangeCommittee__c1, hasToChangeCommittee__c10, hasToChangeCommittee__c2, hasToChangeCommittee__c3, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, hasToChangeCommittee__c8, hasToChangeCommittee__c9, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p14, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p15, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p5, isRelated__p14_p15, isRelated__p15_p5, isRelated__p15_p9, isRelated__p5_p14, isRelated__p5_p15, alone has 134217728), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, hasCleanHistory__p12, hasCleanHistory__p13, hasCleanHistory__p16, hasCleanHistory__p17, hasCleanHistory__p18, hasCleanHistory__p19, hasCleanHistory__p2, hasCleanHistory__p20, hasCleanHistory__p3, hasCleanHistory__p9, hasMemberRelatedToParticipant__c1, hasMemberRelatedToParticipant__c2, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c8, hasMemberRelatedToParticipant__c9, hasToChangeCommittee__c1, hasToChangeCommittee__c10, hasToChangeCommittee__c2, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, hasToChangeCommittee__c8, hasToChangeCommittee__c9, alone has 67108864), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}

## fraud-v04, x3, G-large

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 12 | 11 | -0.091 |
| 1 | 11 | 11 | 0.000 |
| 2 | 11 | 11 | 0.000 |
| 3 | 10 | 11 | 0.091 |
| 4 | 11 | 11 | 0.000 |

Templates outside the record's order (placed first, no parents): Person_Person.isRelated, Procurement.isProcurementFinished.
- item 0: arcs drawn from them (extra arcs in the repair distance): none
- item 1: arcs drawn from them (extra arcs in the repair distance): none
- item 2: arcs drawn from them (extra arcs in the repair distance): none
- item 3: arcs drawn from them (extra arcs in the repair distance): none
- item 4: arcs drawn from them (extra arcs in the repair distance): none

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | exact | 6 | 5 of 5 | 5 of 5: 0.240 / - / 0.845 | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.360 / - / 0.430 |
| existsFrontInEnterprise = true | listed | exact | 9 | 5 of 5 | 5 of 5: 0.120 / - / 0.552 | 5 of 5: 0.120 / - / inf | 5 of 5: 0.280 / - / 0.012 |
| isCompetitionCompromised = true | listed | exact | 6 | 5 of 5 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.480 / - / 0.373 |
| doFurtherInvestigation = true | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.360 / - / 0.227 |
| existsFrontInEnterprise = true | mechanical | exact | 9 | 5 of 5 | 5 of 5: 0.160 / - / 0.553 | 5 of 5: 0.160 / - / inf | 5 of 5: 0.280 / - / 0.000 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.001 |
| hasAnnualIncome = From60kTo100k | mechanical | exact | 12 | 2 of 5 | 5 of 5: 0.120 / 0.111 / 0.459 | 5 of 5: 0.120 / 0.111 / inf | 5 of 5: 0.200 / 1.000 / 0.364 |
| hasCleanHistory = true | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.006 |
| hasCriminalHistory = NeverInvestigated | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.001 |
| hasEducationLevel = Graduate | mechanical | exact | 12 | 2 of 5 | 5 of 5: 0.160 / 1.000 / 0.354 | 5 of 5: 0.160 / 1.000 / inf | 5 of 5: 0.160 / 1.000 / 0.297 |
| hasMemberRelatedToParticipant = false | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.960 / - / 0.474 | 5 of 5: 0.960 / - / inf | 4 of 5: 1.000 / - / 0.000 |
| hasRelatedParticipants = false | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.960 / - / 0.280 | 5 of 5: 0.960 / - / inf | 3 of 5: 1.000 / - / 0.000 |
| hasValue = From500kTo1000k | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.240 / - / 0.608 | 5 of 5: 0.240 / - / 0.628 | 5 of 5: 0.240 / - / 0.514 |
| isCompetitionCompromised = true | mechanical | exact | 6 | 5 of 5 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.480 / - / 0.193 |
| isFrontFor = true | mechanical | exact | 108 | 0 of 5 | 5 of 5: 0.055 / 0.258 / 0.078 | 5 of 5: 0.073 / 0.480 / inf | 5 of 5: 0.127 / 1.000 / 0.000 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 12 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 9 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | 16 / 0 | 0 / 0.845 (finite) | 0 / 0.773 (finite) | 0 / 0.430 (finite) |
| existsFrontInEnterprise = true | listed | 16 / 0 | 0 / 0.552 (finite) | 3 / 0.341 (finite) | 0 / 0.012 (finite) |
| isCompetitionCompromised = true | listed | 16 / 0 | 0 / 0.802 (finite) | 0 / 0.802 (finite) | 0 / 0.373 (finite) |
| doFurtherInvestigation = true | mechanical | 30 / 0 | 0 / 0.773 (finite) | 0 / 0.773 (finite) | 0 / 0.227 (finite) |
| existsFrontInEnterprise = true | mechanical | 27 / 0 | 0 / 0.553 (finite) | 3 / 0.254 (finite) | 0 / 0.000 (finite) |
| hasAdministrativeHistory = NeverInvestigated | mechanical | 30 / 0 | 0 / 0.025 (finite) | 0 / 0.025 (finite) | 0 / 0.001 (finite) |
| hasAnnualIncome = From60kTo100k | mechanical | 25 / 0 | 0 / 0.459 (finite) | 4 / 0.190 (finite) | 0 / 0.364 (finite) |
| hasCleanHistory = true | mechanical | 30 / 0 | 0 / 0.025 (finite) | 0 / 0.025 (finite) | 0 / 0.006 (finite) |
| hasCriminalHistory = NeverInvestigated | mechanical | 30 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasEducationLevel = Graduate | mechanical | 26 / 0 | 0 / 0.354 (finite) | 4 / 0.077 (finite) | 0 / 0.297 (finite) |
| hasMemberRelatedToParticipant = false | mechanical | 29 / 0 | 0 / 0.474 (finite) | 1 / 0.374 (finite) | 0 / 0.000 (finite) |
| hasRelatedParticipants = false | mechanical | 29 / 0 | 0 / 0.280 (finite) | 1 / 0.180 (finite) | 0 / 0.000 (finite) |
| hasValue = From500kTo1000k | mechanical | 23 / 0 | 0 / 0.608 (finite) | 0 / 0.628 (finite) | 0 / 0.514 (finite) |
| isCompetitionCompromised = true | mechanical | 30 / 0 | 0 / 0.802 (finite) | 0 / 0.802 (finite) | 0 / 0.193 (finite) |
| isFrontFor = true | mechanical | 27 / 0 | 0 / 0.078 (finite) | 3 / 0.042 (finite) | 0 / 0.000 (finite) |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | 30 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | 30 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| hasMemberRelatedToParticipant = false | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 5 | 0 | 5 / 0 |
| hasRelatedParticipants = false | mechanical | reference | not answered (evidence of probability 0 in float32): 2 of 5 | 0 | 10 / 0 |

## fraud-v04, x5, G-large

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 10 | 11 | 0.091 |
| 1 | 10 | 11 | 0.091 |
| 2 | 13 | 11 | -0.182 |
| 3 | 9 | 11 | 0.182 |
| 4 | 10 | 11 | 0.091 |

Templates outside the record's order (placed first, no parents): Person_Person.isRelated, Procurement.isProcurementFinished.
- item 0: arcs drawn from them (extra arcs in the repair distance): Procurement.isProcurementFinished <- Person_Person.isRelated
- item 1: arcs drawn from them (extra arcs in the repair distance): none
- item 2: arcs drawn from them (extra arcs in the repair distance): Procurement.hasValue <- Procurement.isProcurementFinished
- item 3: arcs drawn from them (extra arcs in the repair distance): none
- item 4: arcs drawn from them (extra arcs in the repair distance): none

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | exact | 10 | 5 of 5 | 5 of 5: 0.360 / - / 0.740 | 5 of 5: 0.280 / - / inf | 0 of 5: not answered |
| existsFrontInEnterprise = true | listed | exact | 15 | 0 of 5 | 5 of 5: 0.320 / 0.700 / 0.564 | 5 of 5: 0.320 / 0.700 / inf | 5 of 5: 0.480 / 1.000 / 0.063 |
| isCompetitionCompromised = true | listed | exact | 10 | 5 of 5 | 5 of 5: 0.400 / - / 0.794 | 5 of 5: 0.360 / - / 0.769 | 5 of 5: 0.560 / - / 0.380 |
| doFurtherInvestigation = true | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.480 / - / 0.596 | 5 of 5: 0.480 / - / inf | 5 of 5: 0.560 / - / 0.179 |
| existsFrontInEnterprise = true | mechanical | exact | 15 | 0 of 5 | 5 of 5: 0.400 / 0.625 / 0.632 | 5 of 5: 0.440 / 0.925 / inf | 5 of 5: 0.480 / 1.000 / 0.000 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | exact | 20 | 4 of 5 | 5 of 5: 0.960 / -3.000 / 0.057 | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 1.000 / 1.000 / 0.031 |
| hasAnnualIncome = From60kTo100k | mechanical | exact | 20 | 3 of 5 | 5 of 5: 0.040 / -1.000 / 0.484 | 5 of 5: 0.040 / -1.000 / inf | 5 of 5: 0.080 / 1.000 / 0.396 |
| hasCleanHistory = true | mechanical | exact | 20 | 4 of 5 | 5 of 5: 0.960 / -3.000 / 0.042 | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 1.000 / 1.000 / 0.007 |
| hasCriminalHistory = NeverInvestigated | mechanical | exact | 20 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.001 |
| hasEducationLevel = Graduate | mechanical | exact | 20 | 3 of 5 | 5 of 5: 0.120 / 1.000 / 0.270 | 5 of 5: 0.120 / 1.000 / inf | 5 of 5: 0.120 / 1.000 / 0.257 |
| hasMemberRelatedToParticipant = false | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.920 / - / 0.406 | 5 of 5: 0.920 / - / inf | 5 of 5: 1.000 / - / 0.000 |
| hasRelatedParticipants = false | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.920 / - / 0.260 | 5 of 5: 0.920 / - / 0.260 | 4 of 5: 1.000 / - / 0.000 |
| hasValue = From500kTo1000k | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.320 / - / 0.848 | 5 of 5: 0.320 / - / 0.787 | 5 of 5: 0.320 / - / 0.589 |
| isCompetitionCompromised = true | mechanical | exact | 10 | 5 of 5 | 5 of 5: 0.520 / - / 0.588 | 5 of 5: 0.520 / - / 0.580 | 5 of 5: 0.600 / - / 0.127 |
| isFrontFor = true | mechanical | exact | 300 | 2 of 5 | 5 of 5: 0.047 / 0.630 / 0.041 | 5 of 5: 0.033 / 0.444 / inf | 5 of 5: 0.080 / 1.000 / 0.000 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 20 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 15 | 5 of 5 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | 14 / 0 | 0 / 0.740 (finite) | 6 / 0.404 (finite) | not answered |
| existsFrontInEnterprise = true | listed | 14 / 0 | 0 / 0.564 (finite) | 1 / 0.404 (finite) | 0 / 0.063 (finite) |
| isCompetitionCompromised = true | listed | 14 / 0 | 0 / 0.794 (finite) | 0 / 0.769 (finite) | 0 / 0.380 (finite) |
| doFurtherInvestigation = true | mechanical | 31 / 0 | 0 / 0.596 (finite) | 6 / 0.214 (finite) | 0 / 0.179 (finite) |
| existsFrontInEnterprise = true | mechanical | 36 / 0 | 0 / 0.632 (finite) | 1 / 0.159 (finite) | 0 / 0.000 (finite) |
| hasAdministrativeHistory = NeverInvestigated | mechanical | 36 / 0 | 0 / 0.057 (finite) | 1 / 0.015 (finite) | 0 / 0.031 (finite) |
| hasAnnualIncome = From60kTo100k | mechanical | 34 / 0 | 0 / 0.484 (finite) | 3 / 0.349 (finite) | 0 / 0.396 (finite) |
| hasCleanHistory = true | mechanical | 36 / 0 | 0 / 0.042 (finite) | 1 / 0.000 (finite) | 0 / 0.007 (finite) |
| hasCriminalHistory = NeverInvestigated | mechanical | 37 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasEducationLevel = Graduate | mechanical | 35 / 0 | 0 / 0.270 (finite) | 2 / 0.175 (finite) | 0 / 0.257 (finite) |
| hasMemberRelatedToParticipant = false | mechanical | 35 / 0 | 0 / 0.406 (finite) | 2 / 0.275 (finite) | 0 / 0.000 (finite) |
| hasRelatedParticipants = false | mechanical | 37 / 0 | 0 / 0.260 (finite) | 0 / 0.260 (finite) | 0 / 0.000 (finite) |
| hasValue = From500kTo1000k | mechanical | 29 / 0 | 0 / 0.848 (finite) | 0 / 0.787 (finite) | 0 / 0.589 (finite) |
| isCompetitionCompromised = true | mechanical | 37 / 0 | 0 / 0.588 (finite) | 0 / 0.580 (finite) | 0 / 0.127 (finite) |
| isFrontFor = true | mechanical | 36 / 0 | 0 / 0.041 (finite) | 1 / 0.034 (finite) | 0 / 0.000 (finite) |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | 37 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | 37 / 0 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | reference | the call failed (CELL_CAP_EXCEEDED): 5 of 5 | 0 | 0 / 0 |
| hasRelatedParticipants = false | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 5 | 0 | 10 / 0 |

Notes:

- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e1, existsFrontInEnterprise__e13, existsFrontInEnterprise__e4, existsFrontInEnterprise__e7, hasMemberRelatedToParticipant__c1, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c6, hasMemberRelatedToParticipant__c8, hasMemberRelatedToParticipant__c9, hasRelatedParticipants__c6, hasToChangeCommittee__c1, hasToChangeCommittee__c10, hasToChangeCommittee__c2, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, hasToChangeCommittee__c8, hasToChangeCommittee__c9, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p17, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p6, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p9, isRelated__p17_p9, isRelated__p6_p9, isRelated__p9_p17, isRelated__p9_p6, alone has 134217728), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e1, existsFrontInEnterprise__e3, existsFrontInEnterprise__e6, existsFrontInEnterprise__e7, existsFrontInEnterprise__e9, hasCleanHistory__p16, hasCleanHistory__p17, hasCleanHistory__p2, hasCleanHistory__p6, hasCleanHistory__p8, hasMemberRelatedToParticipant__c10, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c9, hasRelatedParticipants__c10, hasRelatedParticipants__c2, hasRelatedParticipants__c3, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p1, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p10, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p11, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p12, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p19, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p20, isRelated__p12_p19, isRelated__p1_p19, alone has 67108864), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e10, existsFrontInEnterprise__e11, existsFrontInEnterprise__e6, existsFrontInEnterprise__e7, hasMemberRelatedToParticipant__c1, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c7, hasMemberRelatedToParticipant__c8, hasToChangeCommittee__c3, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, isCompetitionCompromised__c2, isCompetitionCompromised__c8, isCompetitionCompromised__c9, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p14, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p5, isRelated__p14_p20, isRelated__p5_p15, isRelated__p5_p20, isRelated__p5_p4, isRelated__p5_p6, isRelated__p6_p2, isRelated__p6_p5, alone has 33554432), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, existsFrontInEnterprise__e12, existsFrontInEnterprise__e14, existsFrontInEnterprise__e7, hasMemberRelatedToParticipant__c10, hasMemberRelatedToParticipant__c2, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c8, hasToChangeCommittee__c1, hasToChangeCommittee__c10, hasToChangeCommittee__c2, hasToChangeCommittee__c3, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, hasToChangeCommittee__c8, hasToChangeCommittee__c9, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p14, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p15, isOwnEnterpriseSuspendedForBiddingInPublicProcurements__p5, isRelated__p14_p15, isRelated__p15_p5, isRelated__p15_p9, isRelated__p5_p14, isRelated__p5_p15, alone has 134217728), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}
- doFurtherInvestigation: the reference's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The junction tree of this SSBN would need more than 100000000 table cells (its largest clique, hasCleanHistory__p12, hasCleanHistory__p13, hasCleanHistory__p16, hasCleanHistory__p17, hasCleanHistory__p18, hasCleanHistory__p19, hasCleanHistory__p2, hasCleanHistory__p20, hasCleanHistory__p3, hasCleanHistory__p9, hasMemberRelatedToParticipant__c1, hasMemberRelatedToParticipant__c2, hasMemberRelatedToParticipant__c3, hasMemberRelatedToParticipant__c4, hasMemberRelatedToParticipant__c5, hasMemberRelatedToParticipant__c8, hasMemberRelatedToParticipant__c9, hasToChangeCommittee__c1, hasToChangeCommittee__c10, hasToChangeCommittee__c2, hasToChangeCommittee__c4, hasToChangeCommittee__c5, hasToChangeCommittee__c6, hasToChangeCommittee__c7, hasToChangeCommittee__c8, hasToChangeCommittee__c9, alone has 67108864), so it was not compiled (the heap is 30688 MB). Query with fewer entities, or raise the budget with -Dunbbayes.mebn.maxJunctionTreeCells=<cells> (0 turns it off).'}

## vehicle-identification, x10, A0

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 4 | 6 | 0.333 |
| 1 | 5 | 6 | 0.167 |
| 2 | 4 | 6 | 0.333 |
| 3 | 5 | 6 | 0.167 |
| 4 | 5 | 6 | 0.167 |

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| GISReport = VeryRough | mechanical | exact | 30 | 0 of 5 | 5 of 5: 0.680 / 0.856 / 0.390 | 3 of 5: 0.667 / 0.833 / 0.454 | 5 of 5: 0.800 / 1.000 / 0.272 |
| ImageTypeReport = NonVehicle | mechanical | exact | 30 | 0 of 5 | 5 of 5: 0.440 / 1.233 / 0.566 | 3 of 5: 0.600 / 0.833 / 0.546 | 5 of 5: 0.600 / 1.000 / 0.382 |
| Weather = Cloudy | mechanical | exact | 20 | 1 of 5 | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.400 / 1.000 / 0.550 |
| ObjectType = Tracked | listed (ours, kept apart) | MODE in 1 of 5 | 30 | 0 of 5 | 5 of 5: 0.680 / 0.479 / 0.662 | 2 of 5: 1.000 / 1.000 / 0.246 | 5 of 5: 1.000 / 1.000 / 0.189 |
| ObjectType = NonVehicle | mechanical | MODE in 1 of 5 | 30 | 1 of 5 | 5 of 5: 0.200 / 0.250 / 0.328 | 2 of 5: 0.400 / 0.700 / 0.245 | 5 of 5: 0.320 / 1.000 / 0.179 |
| Speed = Stationary | mechanical | MODE in 2 of 5 | 60 | 2 of 5 | 5 of 5: 0.000 / -0.111 / 0.145 | 1 of 5: 0.000 / -0.111 / 0.199 | 5 of 5: 0.267 / 1.000 / 0.029 |
| TerrainType = VeryRough | mechanical | MODE in 2 of 5 | 20 | 0 of 5 | 5 of 5: 0.320 / 0.163 / 0.614 | 2 of 5: 0.600 / 0.667 / 0.218 | 5 of 5: 0.760 / 1.000 / 0.202 |

Decision quality, paired, on the learned model's worlds (a presentation added after amendment 4; descriptive): per query that the learned model answered on some worlds only, every system's means over the worlds where the learned model and every other system answered. The learned model answers only where it did not choose MODE (a family MODE touches is not exported yet), so its worlds are chosen by its own output; compare the systems here, not in the table above.

| query | origin | worlds | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 2 of 5 | 0.700 / 0.524 / 0.875 | 1.000 / 1.000 / 0.246 | 1.000 / 1.000 / 0.163 |
| GISReport = VeryRough | mechanical | 3 of 5 | 0.733 / 1.000 / 0.472 | 0.667 / 0.833 / 0.454 | 0.733 / 1.000 / 0.349 |
| ImageTypeReport = NonVehicle | mechanical | 3 of 5 | 0.600 / 0.833 / 0.560 | 0.600 / 0.833 / 0.546 | 0.667 / 1.000 / 0.392 |
| ObjectType = NonVehicle | mechanical | 2 of 5 | 0.500 / 1.000 / 0.175 | 0.400 / 0.700 / 0.245 | 0.500 / 1.000 / 0.180 |
| Speed = Stationary | mechanical | 1 of 5 | 0.000 / -0.111 / 0.199 | 0.000 / -0.111 / 0.199 | 0.500 / 1.000 / 0.022 |
| TerrainType = VeryRough | mechanical | 2 of 5 | 0.500 / 0.524 / 0.604 | 0.600 / 0.667 / 0.218 | 0.700 / 1.000 / 0.209 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 0 / 0 | 0 / 0.662 (finite) | 0 / 0.246 (finite) | 0 / 0.189 (finite) |
| GISReport = VeryRough | mechanical | 0 / 150 | 0 / 0.390 (finite) | 0 / 0.454 (finite) | 0 / 0.272 (finite) |
| ImageTypeReport = NonVehicle | mechanical | 0 / 150 | 0 / 0.566 (finite) | 0 / 0.546 (finite) | 0 / 0.382 (finite) |
| ObjectType = NonVehicle | mechanical | 0 / 60 | 0 / 0.328 (finite) | 0 / 0.245 (finite) | 0 / 0.179 (finite) |
| Speed = Stationary | mechanical | 0 / 0 | 0 / 0.145 (finite) | 0 / 0.199 (finite) | 0 / 0.029 (finite) |
| TerrainType = VeryRough | mechanical | 0 / 150 | 0 / 0.614 (finite) | 0 / 0.218 (finite) | 0 / 0.202 (finite) |
| Weather = Cloudy | mechanical | 0 / 490 | 0 / 0.590 (finite) | 0 / 0.590 (finite) | 0 / 0.550 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | learned | not answered (family not exported): 3 of 5 | 0 | 0 / 0 |
| GISReport = VeryRough | mechanical | learned | not answered (family not exported): 2 of 5 | 0 | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | learned | not answered (family not exported): 2 of 5 | 0 | 0 / 0 |
| ObjectType = NonVehicle | mechanical | learned | not answered (family not exported): 3 of 5 | 0 | 0 / 0 |
| Speed = Stationary | mechanical | learned | not answered (family not exported): 4 of 5 | 0 | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | not answered (family not exported): 2 of 5; the call failed (CELL_CAP_EXCEEDED): 1 of 5 | 0 | 0 / 0 |

Notes:

- GISReport: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- ImageTypeReport: not answered (family not exported): parent Object__ObjectType is not exported (not exported yet)
- ImageTypeReport: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- ObjectType: not answered (family not exported): aggregator MODE (not exported yet)
- ObjectType: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- Speed: not answered (family not exported): aggregator MODE (not exported yet)
- Speed: not answered (family not exported): parent Object__ObjectType is not exported (not exported yet)
- Speed: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- TerrainType: not answered (family not exported): aggregator MODE (not exported yet)
- TerrainType: the learned model's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The table of SSBN node Region__TerrainType_any0__r6 would have 33554432 cells (12 ground parents), more than the budget of 15712256 cells (the default is the heap, here 30688 MB, over 2048 bytes a cell, and at least 1048576), so the SSBN was not built. Query with fewer entities or findings that narrow the parents, or raise the budget with -Dunbbayes.mebn.maxTableCells=<cells> (0 turns it off).'}

## vehicle-identification, x20, A0

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 5 | 6 | 0.167 |
| 1 | 4 | 6 | 0.333 |
| 2 | 3 | 6 | 0.500 |
| 3 | 6 | 6 | 0.000 |
| 4 | 3 | 6 | 0.500 |

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed (ours, kept apart) | exact | 60 | 0 of 5 | 5 of 5: 0.800 / 0.694 / 0.517 | 5 of 5: 0.967 / 1.000 / 0.367 | 5 of 5: 0.967 / 1.000 / 0.257 |
| GISReport = VeryRough | mechanical | exact | 60 | 0 of 5 | 5 of 5: 0.833 / 1.016 / 0.304 | 5 of 5: 0.867 / 1.112 / 0.298 | 5 of 5: 0.833 / 1.000 / 0.282 |
| ImageTypeReport = NonVehicle | mechanical | exact | 60 | 0 of 5 | 5 of 5: 0.733 / 1.010 / 0.302 | 5 of 5: 0.700 / 0.958 / 0.298 | 5 of 5: 0.733 / 1.000 / 0.261 |
| ObjectType = NonVehicle | mechanical | exact | 60 | 0 of 5 | 5 of 5: 0.133 / 0.012 / 0.414 | 5 of 5: 0.533 / 0.930 / 0.316 | 5 of 5: 0.600 / 1.000 / inf |
| TerrainType = VeryRough | mechanical | exact | 40 | 1 of 5 | 5 of 5: 0.440 / 0.079 / 0.549 | 4 of 5: 0.700 / 0.917 / 0.342 | 4 of 5: 0.750 / 1.000 / 0.318 |
| Weather = Cloudy | mechanical | exact | 40 | 1 of 5 | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.440 / 1.000 / 0.465 |
| Speed = Stationary | mechanical | MODE in 4 of 5 | 120 | 0 of 5 | 5 of 5: 0.250 / 0.496 / 0.195 | 1 of 5: 0.083 / 0.111 / 0.123 | 5 of 5: 0.517 / 1.000 / inf |

Decision quality, paired, on the learned model's worlds (a presentation added after amendment 4; descriptive): per query that the learned model answered on some worlds only, every system's means over the worlds where the learned model and every other system answered. The learned model answers only where it did not choose MODE (a family MODE touches is not exported yet), so its worlds are chosen by its own output; compare the systems here, not in the table above.

| query | origin | worlds | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|
| Speed = Stationary | mechanical | 1 of 5 | 0.333 / 0.778 / 0.106 | 0.083 / 0.111 / 0.123 | 0.417 / 1.000 / 0.024 |
| TerrainType = VeryRough | mechanical | 3 of 5 | 0.267 / -0.056 / 0.631 | 0.600 / 0.917 / 0.381 | 0.667 / 1.000 / 0.344 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 0 / 0 | 0 / 0.517 (finite) | 0 / 0.367 (finite) | 0 / 0.257 (finite) |
| GISReport = VeryRough | mechanical | 0 / 480 | 0 / 0.304 (finite) | 0 / 0.298 (finite) | 0 / 0.282 (finite) |
| ImageTypeReport = NonVehicle | mechanical | 0 / 480 | 0 / 0.302 (finite) | 0 / 0.298 (finite) | 0 / 0.261 (finite) |
| ObjectType = NonVehicle | mechanical | 0 / 480 | 0 / 0.414 (finite) | 0 / 0.316 (finite) | 1 / 0.260 (finite) |
| Speed = Stationary | mechanical | 0 / 0 | 0 / 0.195 (finite) | 0 / 0.123 (finite) | 1 / 0.044 (finite) |
| TerrainType = VeryRough | mechanical | 0 / 480 | 0 / 0.549 (finite) | 0 / 0.342 (finite) | 0 / 0.318 (finite) |
| Weather = Cloudy | mechanical | 0 / 480 | 0 / 0.510 (finite) | 0 / 0.510 (finite) | 0 / 0.465 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| Speed = Stationary | mechanical | learned | not answered (family not exported): 4 of 5 | 0 | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | the call failed (CELL_CAP_EXCEEDED): 1 of 5 | 0 | 0 / 0 |
| TerrainType = VeryRough | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 5 | 0 | 11 / 0 |

Notes:

- Speed: not answered (family not exported): aggregator MODE (not exported yet)
- TerrainType: the learned model's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The table of SSBN node Region__TerrainType_any0__r15 would have 33554432 cells (12 ground parents), more than the budget of 15712256 cells (the default is the heap, here 30688 MB, over 2048 bytes a cell, and at least 1048576), so the SSBN was not built. Query with fewer entities or findings that narrow the parents, or raise the budget with -Dunbbayes.mebn.maxTableCells=<cells> (0 turns it off).'}

## vehicle-identification, x10, G-large

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 6 | 6 | 0.000 |
| 1 | 7 | 6 | -0.167 |
| 2 | 5 | 6 | 0.167 |
| 3 | 5 | 6 | 0.167 |
| 4 | 9 | 6 | -0.500 |

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| GISReport = VeryRough | mechanical | exact | 30 | 0 of 5 | 5 of 5: 0.680 / 0.856 / 0.390 | 4 of 5: 0.700 / 0.875 / 0.404 | 5 of 5: 0.800 / 1.000 / 0.272 |
| ImageTypeReport = NonVehicle | mechanical | exact | 30 | 0 of 5 | 5 of 5: 0.440 / 1.233 / 0.566 | 4 of 5: 0.550 / 1.625 / 0.497 | 5 of 5: 0.600 / 1.000 / 0.382 |
| Weather = Cloudy | mechanical | exact | 20 | 1 of 5 | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.400 / 1.000 / 0.550 |
| ObjectType = Tracked | listed (ours, kept apart) | MODE in 1 of 5 | 30 | 0 of 5 | 5 of 5: 0.680 / 0.479 / 0.662 | 2 of 5: 1.000 / 1.000 / 0.273 | 5 of 5: 1.000 / 1.000 / 0.189 |
| ObjectType = NonVehicle | mechanical | MODE in 1 of 5 | 30 | 1 of 5 | 5 of 5: 0.200 / 0.250 / 0.328 | 2 of 5: 0.300 / 1.000 / 0.340 | 5 of 5: 0.320 / 1.000 / 0.179 |
| Speed = Stationary | mechanical | MODE in 4 of 5 | 60 | 2 of 5 | 5 of 5: 0.000 / -0.111 / 0.145 | 0 of 5: not answered | 5 of 5: 0.267 / 1.000 / 0.029 |
| TerrainType = VeryRough | mechanical | MODE in 1 of 5 | 20 | 0 of 5 | 5 of 5: 0.320 / 0.163 / 0.614 | 3 of 5: 0.600 / 0.667 / 0.251 | 5 of 5: 0.760 / 1.000 / 0.202 |

Decision quality, paired, on the learned model's worlds (a presentation added after amendment 4; descriptive): per query that the learned model answered on some worlds only, every system's means over the worlds where the learned model and every other system answered. The learned model answers only where it did not choose MODE (a family MODE touches is not exported yet), so its worlds are chosen by its own output; compare the systems here, not in the table above.

| query | origin | worlds | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 2 of 5 | 0.700 / 0.449 / 0.680 | 1.000 / 1.000 / 0.273 | 1.000 / 1.000 / 0.161 |
| GISReport = VeryRough | mechanical | 4 of 5 | 0.750 / 1.000 / 0.417 | 0.700 / 0.875 / 0.404 | 0.750 / 1.000 / 0.320 |
| ImageTypeReport = NonVehicle | mechanical | 4 of 5 | 0.550 / 1.625 / 0.508 | 0.550 / 1.625 / 0.497 | 0.550 / 1.000 / 0.384 |
| ObjectType = NonVehicle | mechanical | 2 of 5 | 0.300 / 1.000 / 0.320 | 0.300 / 1.000 / 0.340 | 0.300 / 1.000 / 0.114 |
| TerrainType = VeryRough | mechanical | 3 of 5 | 0.467 / 0.460 / 0.545 | 0.600 / 0.667 / 0.251 | 0.733 / 1.000 / 0.210 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 0 / 0 | 0 / 0.662 (finite) | 0 / 0.273 (finite) | 0 / 0.189 (finite) |
| GISReport = VeryRough | mechanical | 0 / 270 | 0 / 0.390 (finite) | 0 / 0.404 (finite) | 0 / 0.272 (finite) |
| ImageTypeReport = NonVehicle | mechanical | 0 / 270 | 0 / 0.566 (finite) | 0 / 0.497 (finite) | 0 / 0.382 (finite) |
| ObjectType = NonVehicle | mechanical | 0 / 180 | 0 / 0.328 (finite) | 0 / 0.340 (finite) | 0 / 0.179 (finite) |
| Speed = Stationary | mechanical | 0 / 0 | 0 / 0.145 (finite) | not answered | 0 / 0.029 (finite) |
| TerrainType = VeryRough | mechanical | 0 / 270 | 0 / 0.614 (finite) | 0 / 0.251 (finite) | 0 / 0.202 (finite) |
| Weather = Cloudy | mechanical | 0 / 440 | 0 / 0.590 (finite) | 0 / 0.590 (finite) | 0 / 0.550 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | learned | not answered (family not exported): 2 of 5; the call failed (CELL_CAP_EXCEEDED): 1 of 5 | 0 | 0 / 0 |
| GISReport = VeryRough | mechanical | learned | not answered (family not exported): 1 of 5 | 0 | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | learned | not answered (family not exported): 1 of 5 | 0 | 0 / 0 |
| ObjectType = NonVehicle | mechanical | learned | not answered (family not exported): 2 of 5; the call failed (CELL_CAP_EXCEEDED): 1 of 5 | 0 | 0 / 0 |
| Speed = Stationary | mechanical | learned | not answered (family not exported): 5 of 5 | 0 | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | not answered (family not exported): 1 of 5; the call failed (CELL_CAP_EXCEEDED): 1 of 5 | 0 | 0 / 0 |

Notes:

- GISReport: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- ImageTypeReport: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- ObjectType: not answered (family not exported): aggregator MODE (not exported yet)
- ObjectType: not answered (family not exported): parent Region__TerrainType is not exported (not exported yet)
- ObjectType: the learned model's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The table of SSBN node Object__ObjectType_any0__o6 would have 536870912 cells (14 ground parents), more than the budget of 15712256 cells (the default is the heap, here 30688 MB, over 2048 bytes a cell, and at least 1048576), so the SSBN was not built. Query with fewer entities or findings that narrow the parents, or raise the budget with -Dunbbayes.mebn.maxTableCells=<cells> (0 turns it off).'}
- Speed: not answered (family not exported): aggregator MODE (not exported yet)
- Speed: not answered (family not exported): parent Report__GISReport is not exported (not exported yet)
- TerrainType: not answered (family not exported): aggregator MODE (not exported yet)
- TerrainType: the learned model's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The table of SSBN node Region__TerrainType_any0__r6 would have 33554432 cells (12 ground parents), more than the budget of 15712256 cells (the default is the heap, here 30688 MB, over 2048 bytes a cell, and at least 1048576), so the SSBN was not built. Query with fewer entities or findings that narrow the parents, or raise the budget with -Dunbbayes.mebn.maxTableCells=<cells> (0 turns it off).'}

## vehicle-identification, x20, G-large

5 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 7 | 6 | -0.167 |
| 1 | 4 | 6 | 0.333 |
| 2 | 6 | 6 | 0.000 |
| 3 | 6 | 6 | 0.000 |
| 4 | 5 | 6 | 0.167 |

Decision quality, mean over the worlds each system answered. **answered** is that number of worlds, of the worlds run; a system gets no number on a world it did not answer (amendment 4), so its means may cover fewer worlds than another system's.

**Lift** (lift recovered) = (the system's precision at the budget - the base rate) / (the reference's precision - the base rate): 1 is the reference's own, 0 is no better than the base rate. It is computed only on worlds where the reference answered and lifts the precision by at least 0.05 and the budget is under half the instances (**no lift** counts the other worlds). When the reference's own lift is small the ratio is unstable: a small change in a system's precision moves it a lot, and it can exceed 1.

| query | origin | family | instances | no lift | ONE: answered / precision / lift / log-loss | learned: answered / precision / lift / log-loss | reference: answered / precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed (ours, kept apart) | exact | 60 | 0 of 5 | 5 of 5: 0.800 / 0.694 / 0.517 | 5 of 5: 0.967 / 1.000 / 0.367 | 5 of 5: 0.967 / 1.000 / 0.257 |
| GISReport = VeryRough | mechanical | exact | 60 | 0 of 5 | 5 of 5: 0.833 / 1.016 / 0.304 | 5 of 5: 0.733 / 0.955 / 0.318 | 5 of 5: 0.833 / 1.000 / 0.282 |
| ImageTypeReport = NonVehicle | mechanical | exact | 60 | 0 of 5 | 5 of 5: 0.733 / 1.010 / 0.302 | 5 of 5: 0.700 / 0.958 / 0.298 | 5 of 5: 0.733 / 1.000 / 0.261 |
| ObjectType = NonVehicle | mechanical | exact | 60 | 0 of 5 | 5 of 5: 0.133 / 0.012 / 0.414 | 5 of 5: 0.533 / 0.930 / 0.288 | 5 of 5: 0.600 / 1.000 / inf |
| TerrainType = VeryRough | mechanical | exact | 40 | 1 of 5 | 5 of 5: 0.440 / 0.079 / 0.549 | 4 of 5: 0.600 / 0.324 / 0.366 | 4 of 5: 0.750 / 1.000 / 0.318 |
| Weather = Cloudy | mechanical | exact | 40 | 1 of 5 | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.440 / 1.000 / 0.465 |
| Speed = Stationary | mechanical | MODE | 120 | 0 of 5 | 5 of 5: 0.250 / 0.496 / 0.195 | 0 of 5: not answered | 5 of 5: 0.517 / 1.000 / inf |

Decision quality, paired, on the learned model's worlds (a presentation added after amendment 4; descriptive): per query that the learned model answered on some worlds only, every system's means over the worlds where the learned model and every other system answered. The learned model answers only where it did not choose MODE (a family MODE touches is not exported yet), so its worlds are chosen by its own output; compare the systems here, not in the table above.

| query | origin | worlds | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|
| TerrainType = VeryRough | mechanical | 3 of 5 | 0.267 / -0.056 / 0.631 | 0.467 / 0.324 / 0.413 | 0.667 / 1.000 / 0.344 |

Log-loss is not clipped. Per query and system, over the worlds it answered: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite); **not answered** when the system answered no world. Findings left out of the learned model's call: known values in a state the training world never drew (the learned model has no such state), and, apart, known values whose family the exporter did not write (today a family whose aggregator is MODE: MODE is not exported yet). The reference got every finding.

The learned model's infinite log-loss comes from states its training world never drew, to which it gives probability 0; it says nothing about the structure it learned. A call the engine refuses for its cell budget (CELL_CAP_EXCEEDED) is not answered (the call failed), for either system: a limit of the engine, which amendment 4 does not change.

| query | origin | findings left out (learned): never drawn / not exported | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 0 / 0 | 0 / 0.517 (finite) | 0 / 0.367 (finite) | 0 / 0.257 (finite) |
| GISReport = VeryRough | mechanical | 0 / 600 | 0 / 0.304 (finite) | 0 / 0.318 (finite) | 0 / 0.282 (finite) |
| ImageTypeReport = NonVehicle | mechanical | 0 / 600 | 0 / 0.302 (finite) | 0 / 0.298 (finite) | 0 / 0.261 (finite) |
| ObjectType = NonVehicle | mechanical | 0 / 600 | 0 / 0.414 (finite) | 0 / 0.288 (finite) | 1 / 0.260 (finite) |
| Speed = Stationary | mechanical | 0 / 0 | 0 / 0.195 (finite) | not answered | 1 / 0.044 (finite) |
| TerrainType = VeryRough | mechanical | 0 / 600 | 0 / 0.549 (finite) | 0 / 0.366 (finite) | 0 / 0.318 (finite) |
| Weather = Cloudy | mechanical | 0 / 600 | 0 / 0.510 (finite) | 0 / 0.510 (finite) | 0 / 0.465 (finite) |

Not answered (amendment 4). Infinite rows before / after: the reading before amendment 4 took vanished marginals (every marginal 0, float32 underflow of the evidence, #2792) as probabilities, which made the rows where the state happened infinite; after it, those worlds are not answered.

| query | origin | system | worlds not answered | answers flagged (sum not 1 +- 1e-6) | infinite rows before / after |
|---|---|---|---|---|---|
| Speed = Stationary | mechanical | learned | not answered (family not exported): 5 of 5 | 0 | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | the call failed (CELL_CAP_EXCEEDED): 1 of 5 | 0 | 0 / 0 |
| TerrainType = VeryRough | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 5 | 0 | 11 / 0 |

Notes:

- Speed: not answered (family not exported): aggregator MODE (not exported yet)
- TerrainType: the learned model's call failed: {'code': 'CELL_CAP_EXCEEDED', 'message': 'The table of SSBN node Region__TerrainType_any0__r15 would have 33554432 cells (12 ground parents), more than the budget of 15712256 cells (the default is the heap, here 30688 MB, over 2048 bytes a cell, and at least 1048576), so the SSBN was not built. Query with fewer entities or findings that narrow the parents, or raise the budget with -Dunbbayes.mebn.maxTableCells=<cells> (0 turns it off).'}

