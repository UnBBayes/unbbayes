# Learn-back (demonstration): the same worlds with two engines

> **Do not cite any decision-quality number on this page.** Both engines share a fault with earlier time steps, so equal numbers aren't proof that they are right. The [report](report.md) says more. Below this note, the page is as `lback_run compare` wrote it (sha256 of that file: `1f2a440f5fcc5589649df7622c6596f3579fb8cd7804f26932bfbb8fda0c4c75`).

Amendment 5 of the run record. The same code evaluated the same stored worlds twice; only the engine differs. The old engine reproduced every score published before.

- the evaluation's code, for both: `fa2a450dc3ceb8b2c9fdefe2d3f4159088673b51`, with no uncommitted changes.
- old: `086aff1b5601d480e4f0ec678e7f39fe1f041e24`; class path sha256 `09311bdde4906059a52f76f89101278528952014755adad52f232ddd2570f71a`.
- new: `b7b55c46b6b5b941958d2c0a42c444a784450697`; class path sha256 `c0d16d582dc645b34763145c30d35db71213e003925c11641941ef25518fcd14`.

**Answers.** One answer is one instance of a query's target. It moved when the probability of any state changed by more than 1e-05, or when one engine gave a number that is not finite and the other a finite one (not finite counts the answers with such a number from either engine; the largest change leaves them out). A call is one query on one world. The two settings share their test worlds, so the reference's answers are counted once, over the distinct worlds (setting: all).

| model asked | theory | setting | answers from both | moved | largest change | not finite | calls only the new answered | calls only the old answered | calls neither answered |
|---|---|---|---|---|---|---|---|---|---|
| learned | fraud-v04, x3 | A0 | 1245 | 0 | 0.0e+00 | 0 | 0 | 0 | 0 |
| learned | fraud-v04, x3 | G-large | 1245 | 0 | 0.0e+00 | 0 | 0 | 0 | 0 |
| learned | fraud-v04, x5 | A0 | 2675 | 0 | 0.0e+00 | 0 | 0 | 0 | 0 |
| learned | fraud-v04, x5 | G-large | 2675 | 0 | 0.0e+00 | 0 | 0 | 0 | 0 |
| learned | vehicle-identification, x10 | A0 | 500 | 0 | 0.0e+00 | 0 | 0 | 0 | 1 |
| learned | vehicle-identification, x10 | G-large | 520 | 0 | 0.0e+00 | 0 | 0 | 0 | 3 |
| learned | vehicle-identification, x20 | A0 | 1680 | 0 | 0.0e+00 | 0 | 0 | 0 | 1 |
| learned | vehicle-identification, x20 | G-large | 1560 | 0 | 0.0e+00 | 0 | 0 | 0 | 1 |
| reference | fraud-v04, x3 | all | 1227 | 0 | 0.0e+00 | 0 | 0 | 0 | 3 |
| reference | fraud-v04, x5 | all | 2615 | 0 | 0.0e+00 | 0 | 0 | 0 | 6 |
| reference | vehicle-identification, x10 | all | 1100 | 0 | 0.0e+00 | 0 | 0 | 0 | 0 |
| reference | vehicle-identification, x20 | all | 2160 | 0 | 0.0e+00 | 0 | 0 | 0 | 1 |

## fraud-v04, x3, A0

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | ONE | 5 of 5: 0.240 / - / 0.845 | 5 of 5: 0.240 / - / 0.845 | yes | 0 / 0 |
| doFurtherInvestigation = true | listed | learned | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | yes | 0 / 0 |
| doFurtherInvestigation = true | listed | reference | 5 of 5: 0.360 / - / 0.430 | 5 of 5: 0.360 / - / 0.430 | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | ONE | 5 of 5: 0.120 / - / 0.552 | 5 of 5: 0.120 / - / 0.552 | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | learned | 5 of 5: 0.120 / - / inf | 5 of 5: 0.120 / - / inf | yes | 3 / 3 |
| existsFrontInEnterprise = true | listed | reference | 5 of 5: 0.280 / - / 0.012 | 5 of 5: 0.280 / - / 0.012 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | ONE | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | learned | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | reference | 5 of 5: 0.480 / - / 0.373 | 5 of 5: 0.480 / - / 0.373 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | ONE | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | learned | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | reference | 5 of 5: 0.360 / - / 0.227 | 5 of 5: 0.360 / - / 0.227 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | ONE | 5 of 5: 0.160 / - / 0.553 | 5 of 5: 0.160 / - / 0.553 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | learned | 5 of 5: 0.160 / - / inf | 5 of 5: 0.160 / - / inf | yes | 3 / 3 |
| existsFrontInEnterprise = true | mechanical | reference | 5 of 5: 0.280 / - / 0.000 | 5 of 5: 0.280 / - / 0.000 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | learned | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / - / 0.001 | 5 of 5: 1.000 / - / 0.001 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | ONE | 5 of 5: 0.120 / 0.111 / 0.459 | 5 of 5: 0.120 / 0.111 / 0.459 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | learned | 5 of 5: 0.120 / 0.111 / inf | 5 of 5: 0.120 / 0.111 / inf | yes | 4 / 4 |
| hasAnnualIncome = From60kTo100k | mechanical | reference | 5 of 5: 0.200 / 1.000 / 0.364 | 5 of 5: 0.200 / 1.000 / 0.364 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | ONE | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | learned | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | reference | 5 of 5: 1.000 / - / 0.006 | 5 of 5: 1.000 / - / 0.006 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / - / 0.001 | 5 of 5: 1.000 / - / 0.001 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | ONE | 5 of 5: 0.160 / 1.000 / 0.354 | 5 of 5: 0.160 / 1.000 / 0.354 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | learned | 5 of 5: 0.160 / 1.000 / inf | 5 of 5: 0.160 / 1.000 / inf | yes | 4 / 4 |
| hasEducationLevel = Graduate | mechanical | reference | 5 of 5: 0.160 / 1.000 / 0.297 | 5 of 5: 0.160 / 1.000 / 0.297 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | ONE | 5 of 5: 0.960 / - / 0.474 | 5 of 5: 0.960 / - / 0.474 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | learned | 5 of 5: 0.960 / - / inf | 5 of 5: 0.960 / - / inf | yes | 1 / 1 |
| hasMemberRelatedToParticipant = false | mechanical | reference | 4 of 5: 1.000 / - / 0.000 | 4 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | ONE | 5 of 5: 0.960 / - / 0.280 | 5 of 5: 0.960 / - / 0.280 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | learned | 5 of 5: 0.960 / - / inf | 5 of 5: 0.960 / - / inf | yes | 1 / 1 |
| hasRelatedParticipants = false | mechanical | reference | 3 of 5: 1.000 / - / 0.000 | 3 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | ONE | 5 of 5: 0.240 / - / 0.608 | 5 of 5: 0.240 / - / 0.608 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | learned | 5 of 5: 0.240 / - / 0.628 | 5 of 5: 0.240 / - / 0.628 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | reference | 5 of 5: 0.240 / - / 0.514 | 5 of 5: 0.240 / - / 0.514 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | ONE | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | learned | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | reference | 5 of 5: 0.480 / - / 0.193 | 5 of 5: 0.480 / - / 0.193 | yes | 0 / 0 |
| isFrontFor = true | mechanical | ONE | 5 of 5: 0.055 / 0.258 / 0.078 | 5 of 5: 0.055 / 0.258 / 0.078 | yes | 0 / 0 |
| isFrontFor = true | mechanical | learned | 5 of 5: 0.073 / 0.480 / inf | 5 of 5: 0.073 / 0.480 / inf | yes | 3 / 3 |
| isFrontFor = true | mechanical | reference | 5 of 5: 0.127 / 1.000 / 0.000 | 5 of 5: 0.127 / 1.000 / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |

## fraud-v04, x3, G-large

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | ONE | 5 of 5: 0.240 / - / 0.845 | 5 of 5: 0.240 / - / 0.845 | yes | 0 / 0 |
| doFurtherInvestigation = true | listed | learned | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | yes | 0 / 0 |
| doFurtherInvestigation = true | listed | reference | 5 of 5: 0.360 / - / 0.430 | 5 of 5: 0.360 / - / 0.430 | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | ONE | 5 of 5: 0.120 / - / 0.552 | 5 of 5: 0.120 / - / 0.552 | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | learned | 5 of 5: 0.120 / - / inf | 5 of 5: 0.120 / - / inf | yes | 3 / 3 |
| existsFrontInEnterprise = true | listed | reference | 5 of 5: 0.280 / - / 0.012 | 5 of 5: 0.280 / - / 0.012 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | ONE | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | learned | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | reference | 5 of 5: 0.480 / - / 0.373 | 5 of 5: 0.480 / - / 0.373 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | ONE | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | learned | 5 of 5: 0.240 / - / 0.773 | 5 of 5: 0.240 / - / 0.773 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | reference | 5 of 5: 0.360 / - / 0.227 | 5 of 5: 0.360 / - / 0.227 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | ONE | 5 of 5: 0.160 / - / 0.553 | 5 of 5: 0.160 / - / 0.553 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | learned | 5 of 5: 0.160 / - / inf | 5 of 5: 0.160 / - / inf | yes | 3 / 3 |
| existsFrontInEnterprise = true | mechanical | reference | 5 of 5: 0.280 / - / 0.000 | 5 of 5: 0.280 / - / 0.000 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | learned | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / - / 0.001 | 5 of 5: 1.000 / - / 0.001 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | ONE | 5 of 5: 0.120 / 0.111 / 0.459 | 5 of 5: 0.120 / 0.111 / 0.459 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | learned | 5 of 5: 0.120 / 0.111 / inf | 5 of 5: 0.120 / 0.111 / inf | yes | 4 / 4 |
| hasAnnualIncome = From60kTo100k | mechanical | reference | 5 of 5: 0.200 / 1.000 / 0.364 | 5 of 5: 0.200 / 1.000 / 0.364 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | ONE | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | learned | 5 of 5: 1.000 / - / 0.025 | 5 of 5: 1.000 / - / 0.025 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | reference | 5 of 5: 1.000 / - / 0.006 | 5 of 5: 1.000 / - / 0.006 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / - / 0.001 | 5 of 5: 1.000 / - / 0.001 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | ONE | 5 of 5: 0.160 / 1.000 / 0.354 | 5 of 5: 0.160 / 1.000 / 0.354 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | learned | 5 of 5: 0.160 / 1.000 / inf | 5 of 5: 0.160 / 1.000 / inf | yes | 4 / 4 |
| hasEducationLevel = Graduate | mechanical | reference | 5 of 5: 0.160 / 1.000 / 0.297 | 5 of 5: 0.160 / 1.000 / 0.297 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | ONE | 5 of 5: 0.960 / - / 0.474 | 5 of 5: 0.960 / - / 0.474 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | learned | 5 of 5: 0.960 / - / inf | 5 of 5: 0.960 / - / inf | yes | 1 / 1 |
| hasMemberRelatedToParticipant = false | mechanical | reference | 4 of 5: 1.000 / - / 0.000 | 4 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | ONE | 5 of 5: 0.960 / - / 0.280 | 5 of 5: 0.960 / - / 0.280 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | learned | 5 of 5: 0.960 / - / inf | 5 of 5: 0.960 / - / inf | yes | 1 / 1 |
| hasRelatedParticipants = false | mechanical | reference | 3 of 5: 1.000 / - / 0.000 | 3 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | ONE | 5 of 5: 0.240 / - / 0.608 | 5 of 5: 0.240 / - / 0.608 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | learned | 5 of 5: 0.240 / - / 0.628 | 5 of 5: 0.240 / - / 0.628 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | reference | 5 of 5: 0.240 / - / 0.514 | 5 of 5: 0.240 / - / 0.514 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | ONE | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | learned | 5 of 5: 0.320 / - / 0.802 | 5 of 5: 0.320 / - / 0.802 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | reference | 5 of 5: 0.480 / - / 0.193 | 5 of 5: 0.480 / - / 0.193 | yes | 0 / 0 |
| isFrontFor = true | mechanical | ONE | 5 of 5: 0.055 / 0.258 / 0.078 | 5 of 5: 0.055 / 0.258 / 0.078 | yes | 0 / 0 |
| isFrontFor = true | mechanical | learned | 5 of 5: 0.073 / 0.480 / inf | 5 of 5: 0.073 / 0.480 / inf | yes | 3 / 3 |
| isFrontFor = true | mechanical | reference | 5 of 5: 0.127 / 1.000 / 0.000 | 5 of 5: 0.127 / 1.000 / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |

## fraud-v04, x5, A0

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | ONE | 5 of 5: 0.360 / - / 0.740 | 5 of 5: 0.360 / - / 0.740 | yes | 0 / 0 |
| doFurtherInvestigation = true | listed | learned | 5 of 5: 0.280 / - / inf | 5 of 5: 0.280 / - / inf | yes | 6 / 6 |
| doFurtherInvestigation = true | listed | reference | 0 of 5: not answered | 0 of 5: not answered | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | ONE | 5 of 5: 0.320 / 0.700 / 0.564 | 5 of 5: 0.320 / 0.700 / 0.564 | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | learned | 5 of 5: 0.320 / 0.700 / inf | 5 of 5: 0.320 / 0.700 / inf | yes | 1 / 1 |
| existsFrontInEnterprise = true | listed | reference | 5 of 5: 0.480 / 1.000 / 0.063 | 5 of 5: 0.480 / 1.000 / 0.063 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | ONE | 5 of 5: 0.400 / - / 0.794 | 5 of 5: 0.400 / - / 0.794 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | learned | 5 of 5: 0.360 / - / 0.769 | 5 of 5: 0.360 / - / 0.769 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | reference | 5 of 5: 0.560 / - / 0.380 | 5 of 5: 0.560 / - / 0.380 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | ONE | 5 of 5: 0.480 / - / 0.596 | 5 of 5: 0.480 / - / 0.596 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | learned | 5 of 5: 0.480 / - / inf | 5 of 5: 0.480 / - / inf | yes | 6 / 6 |
| doFurtherInvestigation = true | mechanical | reference | 5 of 5: 0.560 / - / 0.179 | 5 of 5: 0.560 / - / 0.179 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | ONE | 5 of 5: 0.400 / 0.625 / 0.632 | 5 of 5: 0.400 / 0.625 / 0.632 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | learned | 5 of 5: 0.440 / 0.925 / inf | 5 of 5: 0.440 / 0.925 / inf | yes | 1 / 1 |
| existsFrontInEnterprise = true | mechanical | reference | 5 of 5: 0.480 / 1.000 / 0.000 | 5 of 5: 0.480 / 1.000 / 0.000 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 0.960 / -3.000 / 0.057 | 5 of 5: 0.960 / -3.000 / 0.057 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | learned | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 0.960 / -3.000 / inf | yes | 1 / 1 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / 1.000 / 0.031 | 5 of 5: 1.000 / 1.000 / 0.031 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | ONE | 5 of 5: 0.040 / -1.000 / 0.484 | 5 of 5: 0.040 / -1.000 / 0.484 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | learned | 5 of 5: 0.040 / -1.000 / inf | 5 of 5: 0.040 / -1.000 / inf | yes | 3 / 3 |
| hasAnnualIncome = From60kTo100k | mechanical | reference | 5 of 5: 0.080 / 1.000 / 0.396 | 5 of 5: 0.080 / 1.000 / 0.396 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | ONE | 5 of 5: 0.960 / -3.000 / 0.042 | 5 of 5: 0.960 / -3.000 / 0.042 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | learned | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 0.960 / -3.000 / inf | yes | 1 / 1 |
| hasCleanHistory = true | mechanical | reference | 5 of 5: 1.000 / 1.000 / 0.007 | 5 of 5: 1.000 / 1.000 / 0.007 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / - / 0.001 | 5 of 5: 1.000 / - / 0.001 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | ONE | 5 of 5: 0.120 / 1.000 / 0.270 | 5 of 5: 0.120 / 1.000 / 0.270 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | learned | 5 of 5: 0.120 / 1.000 / inf | 5 of 5: 0.120 / 1.000 / inf | yes | 2 / 2 |
| hasEducationLevel = Graduate | mechanical | reference | 5 of 5: 0.120 / 1.000 / 0.257 | 5 of 5: 0.120 / 1.000 / 0.257 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | ONE | 5 of 5: 0.920 / - / 0.406 | 5 of 5: 0.920 / - / 0.406 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | learned | 5 of 5: 0.920 / - / inf | 5 of 5: 0.920 / - / inf | yes | 2 / 2 |
| hasMemberRelatedToParticipant = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | ONE | 5 of 5: 0.920 / - / 0.260 | 5 of 5: 0.920 / - / 0.260 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | learned | 5 of 5: 0.920 / - / 0.260 | 5 of 5: 0.920 / - / 0.260 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | reference | 4 of 5: 1.000 / - / 0.000 | 4 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | ONE | 5 of 5: 0.320 / - / 0.848 | 5 of 5: 0.320 / - / 0.848 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | learned | 5 of 5: 0.360 / - / 0.777 | 5 of 5: 0.360 / - / 0.777 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | reference | 5 of 5: 0.320 / - / 0.589 | 5 of 5: 0.320 / - / 0.589 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | ONE | 5 of 5: 0.520 / - / 0.588 | 5 of 5: 0.520 / - / 0.588 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | learned | 5 of 5: 0.520 / - / 0.580 | 5 of 5: 0.520 / - / 0.580 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | reference | 5 of 5: 0.600 / - / 0.127 | 5 of 5: 0.600 / - / 0.127 | yes | 0 / 0 |
| isFrontFor = true | mechanical | ONE | 5 of 5: 0.047 / 0.630 / 0.041 | 5 of 5: 0.047 / 0.630 / 0.041 | yes | 0 / 0 |
| isFrontFor = true | mechanical | learned | 5 of 5: 0.033 / 0.444 / inf | 5 of 5: 0.033 / 0.444 / inf | yes | 1 / 1 |
| isFrontFor = true | mechanical | reference | 5 of 5: 0.080 / 1.000 / 0.000 | 5 of 5: 0.080 / 1.000 / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |

## fraud-v04, x5, G-large

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| doFurtherInvestigation = true | listed | ONE | 5 of 5: 0.360 / - / 0.740 | 5 of 5: 0.360 / - / 0.740 | yes | 0 / 0 |
| doFurtherInvestigation = true | listed | learned | 5 of 5: 0.280 / - / inf | 5 of 5: 0.280 / - / inf | yes | 6 / 6 |
| doFurtherInvestigation = true | listed | reference | 0 of 5: not answered | 0 of 5: not answered | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | ONE | 5 of 5: 0.320 / 0.700 / 0.564 | 5 of 5: 0.320 / 0.700 / 0.564 | yes | 0 / 0 |
| existsFrontInEnterprise = true | listed | learned | 5 of 5: 0.320 / 0.700 / inf | 5 of 5: 0.320 / 0.700 / inf | yes | 1 / 1 |
| existsFrontInEnterprise = true | listed | reference | 5 of 5: 0.480 / 1.000 / 0.063 | 5 of 5: 0.480 / 1.000 / 0.063 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | ONE | 5 of 5: 0.400 / - / 0.794 | 5 of 5: 0.400 / - / 0.794 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | learned | 5 of 5: 0.360 / - / 0.769 | 5 of 5: 0.360 / - / 0.769 | yes | 0 / 0 |
| isCompetitionCompromised = true | listed | reference | 5 of 5: 0.560 / - / 0.380 | 5 of 5: 0.560 / - / 0.380 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | ONE | 5 of 5: 0.480 / - / 0.596 | 5 of 5: 0.480 / - / 0.596 | yes | 0 / 0 |
| doFurtherInvestigation = true | mechanical | learned | 5 of 5: 0.480 / - / inf | 5 of 5: 0.480 / - / inf | yes | 6 / 6 |
| doFurtherInvestigation = true | mechanical | reference | 5 of 5: 0.560 / - / 0.179 | 5 of 5: 0.560 / - / 0.179 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | ONE | 5 of 5: 0.400 / 0.625 / 0.632 | 5 of 5: 0.400 / 0.625 / 0.632 | yes | 0 / 0 |
| existsFrontInEnterprise = true | mechanical | learned | 5 of 5: 0.440 / 0.925 / inf | 5 of 5: 0.440 / 0.925 / inf | yes | 1 / 1 |
| existsFrontInEnterprise = true | mechanical | reference | 5 of 5: 0.480 / 1.000 / 0.000 | 5 of 5: 0.480 / 1.000 / 0.000 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 0.960 / -3.000 / 0.057 | 5 of 5: 0.960 / -3.000 / 0.057 | yes | 0 / 0 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | learned | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 0.960 / -3.000 / inf | yes | 1 / 1 |
| hasAdministrativeHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / 1.000 / 0.031 | 5 of 5: 1.000 / 1.000 / 0.031 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | ONE | 5 of 5: 0.040 / -1.000 / 0.484 | 5 of 5: 0.040 / -1.000 / 0.484 | yes | 0 / 0 |
| hasAnnualIncome = From60kTo100k | mechanical | learned | 5 of 5: 0.040 / -1.000 / inf | 5 of 5: 0.040 / -1.000 / inf | yes | 3 / 3 |
| hasAnnualIncome = From60kTo100k | mechanical | reference | 5 of 5: 0.080 / 1.000 / 0.396 | 5 of 5: 0.080 / 1.000 / 0.396 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | ONE | 5 of 5: 0.960 / -3.000 / 0.042 | 5 of 5: 0.960 / -3.000 / 0.042 | yes | 0 / 0 |
| hasCleanHistory = true | mechanical | learned | 5 of 5: 0.960 / -3.000 / inf | 5 of 5: 0.960 / -3.000 / inf | yes | 1 / 1 |
| hasCleanHistory = true | mechanical | reference | 5 of 5: 1.000 / 1.000 / 0.007 | 5 of 5: 1.000 / 1.000 / 0.007 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasCriminalHistory = NeverInvestigated | mechanical | reference | 5 of 5: 1.000 / - / 0.001 | 5 of 5: 1.000 / - / 0.001 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | ONE | 5 of 5: 0.120 / 1.000 / 0.270 | 5 of 5: 0.120 / 1.000 / 0.270 | yes | 0 / 0 |
| hasEducationLevel = Graduate | mechanical | learned | 5 of 5: 0.120 / 1.000 / inf | 5 of 5: 0.120 / 1.000 / inf | yes | 2 / 2 |
| hasEducationLevel = Graduate | mechanical | reference | 5 of 5: 0.120 / 1.000 / 0.257 | 5 of 5: 0.120 / 1.000 / 0.257 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | ONE | 5 of 5: 0.920 / - / 0.406 | 5 of 5: 0.920 / - / 0.406 | yes | 0 / 0 |
| hasMemberRelatedToParticipant = false | mechanical | learned | 5 of 5: 0.920 / - / inf | 5 of 5: 0.920 / - / inf | yes | 2 / 2 |
| hasMemberRelatedToParticipant = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | ONE | 5 of 5: 0.920 / - / 0.260 | 5 of 5: 0.920 / - / 0.260 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | learned | 5 of 5: 0.920 / - / 0.260 | 5 of 5: 0.920 / - / 0.260 | yes | 0 / 0 |
| hasRelatedParticipants = false | mechanical | reference | 4 of 5: 1.000 / - / 0.000 | 4 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | ONE | 5 of 5: 0.320 / - / 0.848 | 5 of 5: 0.320 / - / 0.848 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | learned | 5 of 5: 0.320 / - / 0.787 | 5 of 5: 0.320 / - / 0.787 | yes | 0 / 0 |
| hasValue = From500kTo1000k | mechanical | reference | 5 of 5: 0.320 / - / 0.589 | 5 of 5: 0.320 / - / 0.589 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | ONE | 5 of 5: 0.520 / - / 0.588 | 5 of 5: 0.520 / - / 0.588 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | learned | 5 of 5: 0.520 / - / 0.580 | 5 of 5: 0.520 / - / 0.580 | yes | 0 / 0 |
| isCompetitionCompromised = true | mechanical | reference | 5 of 5: 0.600 / - / 0.127 | 5 of 5: 0.600 / - / 0.127 | yes | 0 / 0 |
| isFrontFor = true | mechanical | ONE | 5 of 5: 0.047 / 0.630 / 0.041 | 5 of 5: 0.047 / 0.630 / 0.041 | yes | 0 / 0 |
| isFrontFor = true | mechanical | learned | 5 of 5: 0.033 / 0.444 / inf | 5 of 5: 0.033 / 0.444 / inf | yes | 1 / 1 |
| isFrontFor = true | mechanical | reference | 5 of 5: 0.080 / 1.000 / 0.000 | 5 of 5: 0.080 / 1.000 / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isOwnEnterpriseSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | ONE | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | learned | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |
| isSuspendedForBiddingInPublicProcurements = false | mechanical | reference | 5 of 5: 1.000 / - / 0.000 | 5 of 5: 1.000 / - / 0.000 | yes | 0 / 0 |

## vehicle-identification, x10, A0

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed | ONE | 5 of 5: 0.680 / 0.479 / 0.662 | 5 of 5: 0.680 / 0.479 / 0.662 | yes | 0 / 0 |
| ObjectType = Tracked | listed | learned | 2 of 5: 1.000 / 1.000 / 0.246 | 2 of 5: 1.000 / 1.000 / 0.246 | yes | 0 / 0 |
| ObjectType = Tracked | listed | reference | 5 of 5: 1.000 / 1.000 / 0.189 | 5 of 5: 1.000 / 1.000 / 0.189 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | ONE | 5 of 5: 0.680 / 0.856 / 0.390 | 5 of 5: 0.680 / 0.856 / 0.390 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | learned | 3 of 5: 0.667 / 0.833 / 0.454 | 3 of 5: 0.667 / 0.833 / 0.454 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | reference | 5 of 5: 0.800 / 1.000 / 0.272 | 5 of 5: 0.800 / 1.000 / 0.272 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | ONE | 5 of 5: 0.440 / 1.233 / 0.566 | 5 of 5: 0.440 / 1.233 / 0.566 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | learned | 3 of 5: 0.600 / 0.833 / 0.546 | 3 of 5: 0.600 / 0.833 / 0.546 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | reference | 5 of 5: 0.600 / 1.000 / 0.382 | 5 of 5: 0.600 / 1.000 / 0.382 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | ONE | 5 of 5: 0.200 / 0.250 / 0.328 | 5 of 5: 0.200 / 0.250 / 0.328 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | learned | 2 of 5: 0.400 / 0.700 / 0.245 | 2 of 5: 0.400 / 0.700 / 0.245 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | reference | 5 of 5: 0.320 / 1.000 / 0.179 | 5 of 5: 0.320 / 1.000 / 0.179 | yes | 0 / 0 |
| Speed = Stationary | mechanical | ONE | 5 of 5: 0.000 / -0.111 / 0.145 | 5 of 5: 0.000 / -0.111 / 0.145 | yes | 0 / 0 |
| Speed = Stationary | mechanical | learned | 1 of 5: 0.000 / -0.111 / 0.199 | 1 of 5: 0.000 / -0.111 / 0.199 | yes | 0 / 0 |
| Speed = Stationary | mechanical | reference | 5 of 5: 0.267 / 1.000 / 0.029 | 5 of 5: 0.267 / 1.000 / 0.029 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | ONE | 5 of 5: 0.320 / 0.163 / 0.614 | 5 of 5: 0.320 / 0.163 / 0.614 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | 2 of 5: 0.600 / 0.667 / 0.218 | 2 of 5: 0.600 / 0.667 / 0.218 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | reference | 5 of 5: 0.760 / 1.000 / 0.202 | 5 of 5: 0.760 / 1.000 / 0.202 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | ONE | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.200 / -0.833 / 0.590 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | learned | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.200 / -0.833 / 0.590 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | reference | 5 of 5: 0.400 / 1.000 / 0.550 | 5 of 5: 0.400 / 1.000 / 0.550 | yes | 0 / 0 |

## vehicle-identification, x10, G-large

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed | ONE | 5 of 5: 0.680 / 0.479 / 0.662 | 5 of 5: 0.680 / 0.479 / 0.662 | yes | 0 / 0 |
| ObjectType = Tracked | listed | learned | 2 of 5: 1.000 / 1.000 / 0.273 | 2 of 5: 1.000 / 1.000 / 0.273 | yes | 0 / 0 |
| ObjectType = Tracked | listed | reference | 5 of 5: 1.000 / 1.000 / 0.189 | 5 of 5: 1.000 / 1.000 / 0.189 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | ONE | 5 of 5: 0.680 / 0.856 / 0.390 | 5 of 5: 0.680 / 0.856 / 0.390 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | learned | 4 of 5: 0.700 / 0.875 / 0.404 | 4 of 5: 0.700 / 0.875 / 0.404 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | reference | 5 of 5: 0.800 / 1.000 / 0.272 | 5 of 5: 0.800 / 1.000 / 0.272 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | ONE | 5 of 5: 0.440 / 1.233 / 0.566 | 5 of 5: 0.440 / 1.233 / 0.566 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | learned | 4 of 5: 0.550 / 1.625 / 0.497 | 4 of 5: 0.550 / 1.625 / 0.497 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | reference | 5 of 5: 0.600 / 1.000 / 0.382 | 5 of 5: 0.600 / 1.000 / 0.382 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | ONE | 5 of 5: 0.200 / 0.250 / 0.328 | 5 of 5: 0.200 / 0.250 / 0.328 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | learned | 2 of 5: 0.300 / 1.000 / 0.340 | 2 of 5: 0.300 / 1.000 / 0.340 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | reference | 5 of 5: 0.320 / 1.000 / 0.179 | 5 of 5: 0.320 / 1.000 / 0.179 | yes | 0 / 0 |
| Speed = Stationary | mechanical | ONE | 5 of 5: 0.000 / -0.111 / 0.145 | 5 of 5: 0.000 / -0.111 / 0.145 | yes | 0 / 0 |
| Speed = Stationary | mechanical | learned | 0 of 5: not answered | 0 of 5: not answered | yes | 0 / 0 |
| Speed = Stationary | mechanical | reference | 5 of 5: 0.267 / 1.000 / 0.029 | 5 of 5: 0.267 / 1.000 / 0.029 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | ONE | 5 of 5: 0.320 / 0.163 / 0.614 | 5 of 5: 0.320 / 0.163 / 0.614 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | 3 of 5: 0.600 / 0.667 / 0.251 | 3 of 5: 0.600 / 0.667 / 0.251 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | reference | 5 of 5: 0.760 / 1.000 / 0.202 | 5 of 5: 0.760 / 1.000 / 0.202 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | ONE | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.200 / -0.833 / 0.590 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | learned | 5 of 5: 0.200 / -0.833 / 0.590 | 5 of 5: 0.200 / -0.833 / 0.590 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | reference | 5 of 5: 0.400 / 1.000 / 0.550 | 5 of 5: 0.400 / 1.000 / 0.550 | yes | 0 / 0 |

## vehicle-identification, x20, A0

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed | ONE | 5 of 5: 0.800 / 0.694 / 0.517 | 5 of 5: 0.800 / 0.694 / 0.517 | yes | 0 / 0 |
| ObjectType = Tracked | listed | learned | 5 of 5: 0.967 / 1.000 / 0.367 | 5 of 5: 0.967 / 1.000 / 0.367 | yes | 0 / 0 |
| ObjectType = Tracked | listed | reference | 5 of 5: 0.967 / 1.000 / 0.257 | 5 of 5: 0.967 / 1.000 / 0.257 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | ONE | 5 of 5: 0.833 / 1.016 / 0.304 | 5 of 5: 0.833 / 1.016 / 0.304 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | learned | 5 of 5: 0.867 / 1.112 / 0.298 | 5 of 5: 0.867 / 1.112 / 0.298 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | reference | 5 of 5: 0.833 / 1.000 / 0.282 | 5 of 5: 0.833 / 1.000 / 0.282 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | ONE | 5 of 5: 0.733 / 1.010 / 0.302 | 5 of 5: 0.733 / 1.010 / 0.302 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | learned | 5 of 5: 0.700 / 0.958 / 0.298 | 5 of 5: 0.700 / 0.958 / 0.298 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | reference | 5 of 5: 0.733 / 1.000 / 0.261 | 5 of 5: 0.733 / 1.000 / 0.261 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | ONE | 5 of 5: 0.133 / 0.012 / 0.414 | 5 of 5: 0.133 / 0.012 / 0.414 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | learned | 5 of 5: 0.533 / 0.930 / 0.316 | 5 of 5: 0.533 / 0.930 / 0.316 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | reference | 5 of 5: 0.600 / 1.000 / inf | 5 of 5: 0.600 / 1.000 / inf | yes | 1 / 1 |
| Speed = Stationary | mechanical | ONE | 5 of 5: 0.250 / 0.496 / 0.195 | 5 of 5: 0.250 / 0.496 / 0.195 | yes | 0 / 0 |
| Speed = Stationary | mechanical | learned | 1 of 5: 0.083 / 0.111 / 0.123 | 1 of 5: 0.083 / 0.111 / 0.123 | yes | 0 / 0 |
| Speed = Stationary | mechanical | reference | 5 of 5: 0.517 / 1.000 / inf | 5 of 5: 0.517 / 1.000 / inf | yes | 1 / 1 |
| TerrainType = VeryRough | mechanical | ONE | 5 of 5: 0.440 / 0.079 / 0.549 | 5 of 5: 0.440 / 0.079 / 0.549 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | 4 of 5: 0.700 / 0.917 / 0.342 | 4 of 5: 0.700 / 0.917 / 0.342 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | reference | 4 of 5: 0.750 / 1.000 / 0.318 | 4 of 5: 0.750 / 1.000 / 0.318 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | ONE | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.200 / -0.160 / 0.510 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | learned | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.200 / -0.160 / 0.510 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | reference | 5 of 5: 0.440 / 1.000 / 0.465 | 5 of 5: 0.440 / 1.000 / 0.465 | yes | 0 / 0 |

## vehicle-identification, x20, G-large

Worlds answered: precision / lift / log-loss, as in the report. Infinite rows: the instances where what happened got probability 0, or below 1e-05 (the new engine keeps its first answer when it is that close).

| query | origin | system | old engine | new engine | same to three decimals | infinite rows, old / new |
|---|---|---|---|---|---|---|
| ObjectType = Tracked | listed | ONE | 5 of 5: 0.800 / 0.694 / 0.517 | 5 of 5: 0.800 / 0.694 / 0.517 | yes | 0 / 0 |
| ObjectType = Tracked | listed | learned | 5 of 5: 0.967 / 1.000 / 0.367 | 5 of 5: 0.967 / 1.000 / 0.367 | yes | 0 / 0 |
| ObjectType = Tracked | listed | reference | 5 of 5: 0.967 / 1.000 / 0.257 | 5 of 5: 0.967 / 1.000 / 0.257 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | ONE | 5 of 5: 0.833 / 1.016 / 0.304 | 5 of 5: 0.833 / 1.016 / 0.304 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | learned | 5 of 5: 0.733 / 0.955 / 0.318 | 5 of 5: 0.733 / 0.955 / 0.318 | yes | 0 / 0 |
| GISReport = VeryRough | mechanical | reference | 5 of 5: 0.833 / 1.000 / 0.282 | 5 of 5: 0.833 / 1.000 / 0.282 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | ONE | 5 of 5: 0.733 / 1.010 / 0.302 | 5 of 5: 0.733 / 1.010 / 0.302 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | learned | 5 of 5: 0.700 / 0.958 / 0.298 | 5 of 5: 0.700 / 0.958 / 0.298 | yes | 0 / 0 |
| ImageTypeReport = NonVehicle | mechanical | reference | 5 of 5: 0.733 / 1.000 / 0.261 | 5 of 5: 0.733 / 1.000 / 0.261 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | ONE | 5 of 5: 0.133 / 0.012 / 0.414 | 5 of 5: 0.133 / 0.012 / 0.414 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | learned | 5 of 5: 0.533 / 0.930 / 0.288 | 5 of 5: 0.533 / 0.930 / 0.288 | yes | 0 / 0 |
| ObjectType = NonVehicle | mechanical | reference | 5 of 5: 0.600 / 1.000 / inf | 5 of 5: 0.600 / 1.000 / inf | yes | 1 / 1 |
| Speed = Stationary | mechanical | ONE | 5 of 5: 0.250 / 0.496 / 0.195 | 5 of 5: 0.250 / 0.496 / 0.195 | yes | 0 / 0 |
| Speed = Stationary | mechanical | learned | 0 of 5: not answered | 0 of 5: not answered | yes | 0 / 0 |
| Speed = Stationary | mechanical | reference | 5 of 5: 0.517 / 1.000 / inf | 5 of 5: 0.517 / 1.000 / inf | yes | 1 / 1 |
| TerrainType = VeryRough | mechanical | ONE | 5 of 5: 0.440 / 0.079 / 0.549 | 5 of 5: 0.440 / 0.079 / 0.549 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | learned | 4 of 5: 0.600 / 0.324 / 0.366 | 4 of 5: 0.600 / 0.324 / 0.366 | yes | 0 / 0 |
| TerrainType = VeryRough | mechanical | reference | 4 of 5: 0.750 / 1.000 / 0.318 | 4 of 5: 0.750 / 1.000 / 0.318 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | ONE | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.200 / -0.160 / 0.510 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | learned | 5 of 5: 0.200 / -0.160 / 0.510 | 5 of 5: 0.200 / -0.160 / 0.510 | yes | 0 / 0 |
| Weather = Cloudy | mechanical | reference | 5 of 5: 0.440 / 1.000 / 0.465 | 5 of 5: 0.440 / 1.000 / 0.465 | yes | 0 / 0 |
