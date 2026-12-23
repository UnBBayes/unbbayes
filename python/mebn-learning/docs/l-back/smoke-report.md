# Smoke run (scale 1, not counted)

Made before the counted runs, with the code of #2747 (amendment 1 of the [run record](run-record.md)) and the frozen learner. At scale 1 every query has fewer instances than the budget needs, so every query gives no lift; this page only shows that the pipeline runs. **Not counted, and never pooled.**


**Learn-back (demonstration).** Development data, not confirmation; never pooled with other sets.  Run record: `docs/l-back/run-record.md`.

The gradient-boosting baseline is not in these tables: it is computed later on the same stored worlds (the research lead's ruling of 2026-12-23). G-large is G-large's limits, searched in full; the frozen learner has no greedy search, so its result is at least as good by the score, and nothing is claimed about accuracy.

## fraud-v04, x1, A0 (smoke, not counted)

1 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 11 | 11 | 0.000 |

Templates outside the record's order (placed first, no parents): Person_Person.isRelated, Procurement.isProcurementFinished.
- item 0: arcs drawn from them (extra arcs in the repair distance): none

Decision quality, mean over the worlds (lift over the worlds where the query gives one):

| query | origin | family | instances | no lift | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.002 |
| existsFrontInEnterprise = true | listed | exact | 3 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| isCompetitionCompromised = true | listed | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.003 |
| doFurtherInvestigation = true | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| existsFrontInEnterprise = true | mechanical | exact | 3 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.001 |
| hasAnnualIncome = From60kTo100k | mechanical | exact | 4 | 1 of 1 | 0.250 / - / 0.562 | 0.250 / - / 0.562 | 0.250 / - / 0.479 |
| hasCleanHistory = true | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.004 |
| hasCriminalHistory = NeverInvestigated | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.001 |
| hasEducationLevel = Graduate | mechanical | exact | 4 | 1 of 1 | 0.000 / - / 0.288 | 0.000 / - / 0.288 | 0.000 / - / 0.058 |
| hasMemberRelatedToParticipant = false | mechanical | exact | 2 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.000 |
| hasRelatedParticipants = false | mechanical | exact | 2 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.000 |
| hasValue = From500kTo1000k | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.118 |
| isCompetitionCompromised = true | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| isFrontFor = true | mechanical | exact | 12 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.001 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 3 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.000 |

Log-loss is not clipped. Per query and system, over the worlds: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite). Findings left out: known values in a state the training world never drew, which the learned model could not be given; the reference got every finding.

| query | origin | findings left out (learned) | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.002 (finite) |
| existsFrontInEnterprise = true | listed | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isCompetitionCompromised = true | listed | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.003 (finite) |
| doFurtherInvestigation = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| existsFrontInEnterprise = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| hasAdministrativeHistory = NeverInvestigated | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasAnnualIncome = From60kTo100k | mechanical | 3 | 0 / 0.562 (finite) | 0 / 0.562 (finite) | 0 / 0.479 (finite) |
| hasCleanHistory = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.004 (finite) |
| hasCriminalHistory = NeverInvestigated | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasEducationLevel = Graduate | mechanical | 3 | 0 / 0.288 (finite) | 0 / 0.288 (finite) | 0 / 0.058 (finite) |
| hasMemberRelatedToParticipant = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| hasRelatedParticipants = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| hasValue = From500kTo1000k | mechanical | 2 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.118 (finite) |
| isCompetitionCompromised = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isFrontFor = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |

## fraud-v04, x1, G-large (smoke, not counted)

1 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 11 | 11 | 0.000 |

Templates outside the record's order (placed first, no parents): Person_Person.isRelated, Procurement.isProcurementFinished.
- item 0: arcs drawn from them (extra arcs in the repair distance): none

Decision quality, mean over the worlds (lift over the worlds where the query gives one):

| query | origin | family | instances | no lift | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.002 |
| existsFrontInEnterprise = true | listed | exact | 3 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| isCompetitionCompromised = true | listed | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.003 |
| doFurtherInvestigation = true | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| existsFrontInEnterprise = true | mechanical | exact | 3 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.001 |
| hasAnnualIncome = From60kTo100k | mechanical | exact | 4 | 1 of 1 | 0.250 / - / 0.562 | 0.250 / - / 0.562 | 0.250 / - / 0.479 |
| hasCleanHistory = true | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.004 |
| hasCriminalHistory = NeverInvestigated | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.001 |
| hasEducationLevel = Graduate | mechanical | exact | 4 | 1 of 1 | 0.000 / - / 0.288 | 0.000 / - / 0.288 | 0.000 / - / 0.058 |
| hasMemberRelatedToParticipant = false | mechanical | exact | 2 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.000 |
| hasRelatedParticipants = false | mechanical | exact | 2 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.000 |
| hasValue = From500kTo1000k | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.118 |
| isCompetitionCompromised = true | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| isFrontFor = true | mechanical | exact | 12 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.000 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 4 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.001 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | exact | 3 | 1 of 1 | 1.000 / - / 0.000 | 1.000 / - / 0.000 | 1.000 / - / 0.000 |

Log-loss is not clipped. Per query and system, over the worlds: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite). Findings left out: known values in a state the training world never drew, which the learned model could not be given; the reference got every finding.

| query | origin | findings left out (learned) | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.002 (finite) |
| existsFrontInEnterprise = true | listed | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isCompetitionCompromised = true | listed | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.003 (finite) |
| doFurtherInvestigation = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| existsFrontInEnterprise = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| hasAdministrativeHistory = NeverInvestigated | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasAnnualIncome = From60kTo100k | mechanical | 3 | 0 / 0.562 (finite) | 0 / 0.562 (finite) | 0 / 0.479 (finite) |
| hasCleanHistory = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.004 (finite) |
| hasCriminalHistory = NeverInvestigated | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| hasEducationLevel = Graduate | mechanical | 3 | 0 / 0.288 (finite) | 0 / 0.288 (finite) | 0 / 0.058 (finite) |
| hasMemberRelatedToParticipant = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| hasRelatedParticipants = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| hasValue = From500kTo1000k | mechanical | 2 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.118 (finite) |
| isCompetitionCompromised = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isFrontFor = true | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.001 (finite) |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | 3 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.000 (finite) |

## vehicle-identification, x1, A0 (smoke, not counted)

1 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 5 | 6 | 0.167 |

Decision quality, mean over the worlds (lift over the worlds where the query gives one):

| query | origin | family | instances | no lift | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed (ours, kept apart) | exact | 3 | 1 of 1 | 1.000 / - / 0.981 | 1.000 / - / 0.981 | 1.000 / - / 0.076 |
| GISReport = VeryRough | mechanical | exact | 3 | 1 of 1 | 0.667 / - / 1.686 | 0.667 / - / inf | 0.667 / - / 0.857 |
| ImageTypeReport = NonVehicle | mechanical | exact | 3 | 1 of 1 | 0.000 / - / 0.405 | 0.000 / - / 0.470 | 0.000 / - / 0.051 |
| ObjectType = NonVehicle | mechanical | exact | 3 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.035 |
| Speed = Stationary | mechanical | exact | 6 | 1 of 1 | 0.200 / - / 1.047 | 0.200 / - / inf | 0.400 / - / 0.220 |
| TerrainType = VeryRough | mechanical | exact | 2 | 1 of 1 | 0.500 / - / 1.158 | 0.500 / - / inf | 0.500 / - / 0.322 |
| Weather = Cloudy | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.693 | 0.000 / - / 0.693 | 0.000 / - / 0.197 |

Log-loss is not clipped. Per query and system, over the worlds: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite). Findings left out: known values in a state the training world never drew, which the learned model could not be given; the reference got every finding.

| query | origin | findings left out (learned) | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 11 | 0 / 0.981 (finite) | 0 / 0.981 (finite) | 0 / 0.076 (finite) |
| GISReport = VeryRough | mechanical | 10 | 0 / 1.686 (finite) | 2 / 0.000 (finite) | 0 / 0.857 (finite) |
| ImageTypeReport = NonVehicle | mechanical | 10 | 0 / 0.405 (finite) | 0 / 0.470 (finite) | 0 / 0.051 (finite) |
| ObjectType = NonVehicle | mechanical | 13 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.035 (finite) |
| Speed = Stationary | mechanical | 11 | 0 / 1.047 (finite) | 2 / 0.000 (finite) | 0 / 0.220 (finite) |
| TerrainType = VeryRough | mechanical | 11 | 0 / 1.158 (finite) | 1 / 0.000 (finite) | 0 / 0.322 (finite) |
| Weather = Cloudy | mechanical | 13 | 0 / 0.693 (finite) | 0 / 0.693 (finite) | 0 / 0.197 (finite) |

## vehicle-identification, x1, G-large (smoke, not counted)

1 world(s).

| item | repair distance | reference size | effort saved |
|---|---|---|---|
| 0 | 5 | 6 | 0.167 |

Decision quality, mean over the worlds (lift over the worlds where the query gives one):

| query | origin | family | instances | no lift | ONE: precision / lift / log-loss | learned: precision / lift / log-loss | reference: precision / lift / log-loss |
|---|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed (ours, kept apart) | exact | 3 | 1 of 1 | 1.000 / - / 0.981 | 1.000 / - / 0.981 | 1.000 / - / 0.076 |
| GISReport = VeryRough | mechanical | exact | 3 | 1 of 1 | 0.667 / - / 1.686 | 0.667 / - / inf | 0.667 / - / 0.857 |
| ImageTypeReport = NonVehicle | mechanical | exact | 3 | 1 of 1 | 0.000 / - / 0.405 | 0.000 / - / 0.470 | 0.000 / - / 0.051 |
| ObjectType = NonVehicle | mechanical | exact | 3 | 1 of 1 | 0.000 / - / 0.000 | 0.000 / - / 0.000 | 0.000 / - / 0.035 |
| Speed = Stationary | mechanical | exact | 6 | 1 of 1 | 0.200 / - / 1.047 | 0.200 / - / inf | 0.400 / - / 0.220 |
| TerrainType = VeryRough | mechanical | exact | 2 | 1 of 1 | 0.500 / - / 1.158 | 0.500 / - / inf | 0.500 / - / 0.322 |
| Weather = Cloudy | mechanical | exact | 2 | 1 of 1 | 0.000 / - / 0.693 | 0.000 / - / 0.693 | 0.000 / - / 0.197 |

Log-loss is not clipped. Per query and system, over the worlds: the instances whose log-loss is infinite, and the mean over the finite ones (labelled finite). Findings left out: known values in a state the training world never drew, which the learned model could not be given; the reference got every finding.

| query | origin | findings left out (learned) | ONE: infinite rows / finite mean | learned: infinite rows / finite mean | reference: infinite rows / finite mean |
|---|---|---|---|---|---|
| ObjectType = Tracked | listed | 11 | 0 / 0.981 (finite) | 0 / 0.981 (finite) | 0 / 0.076 (finite) |
| GISReport = VeryRough | mechanical | 10 | 0 / 1.686 (finite) | 2 / 0.000 (finite) | 0 / 0.857 (finite) |
| ImageTypeReport = NonVehicle | mechanical | 10 | 0 / 0.405 (finite) | 0 / 0.470 (finite) | 0 / 0.051 (finite) |
| ObjectType = NonVehicle | mechanical | 13 | 0 / 0.000 (finite) | 0 / 0.000 (finite) | 0 / 0.035 (finite) |
| Speed = Stationary | mechanical | 11 | 0 / 1.047 (finite) | 2 / 0.000 (finite) | 0 / 0.220 (finite) |
| TerrainType = VeryRough | mechanical | 11 | 0 / 1.158 (finite) | 1 / 0.000 (finite) | 0 / 0.322 (finite) |
| Weather = Cloudy | mechanical | 13 | 0 / 0.693 (finite) | 0 / 0.693 (finite) | 0 / 0.197 (finite) |

