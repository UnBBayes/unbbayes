# H9 largest clique per query, triangulated before inference

Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. 1000 queries; 1000 sized, 0 could not be built or sized (an error row has the reason).

Each query is sized in both forms (R45): the direct form, which H9 judges, and the hub form, reported beside it. A limit L redraws a query when either form is above it, so the count is of the larger of the two.

| limit L (cells) | queries above L, larger form | share | direct form above L | hub form above L |
|---|---|---|---|---|
| 1,048,576 | 0 | 0.0% | 0 | 0 |
| 10,000,000 | 0 | 0.0% | 0 | 0 |
| 100,000,000 | 0 | 0.0% | 0 | 0 |
| 1,000,000,000 | 0 | 0.0% | 0 | 0 |

Largest of all: 531,441 cells.
Largest per form: direct 531,441, hub 262,144 cells. Queries with the larger clique in the direct form: 304; in the hub form: 174.

| query | kind | largest clique, larger form (cells) | direct form | hub form | hub counts in the SSBN |
|---|---|---|---|---|---|
| h9-01:case-00:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-01:case-00:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-01:case-00:2 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-01:case-00:3 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-01:case-00:4 | descendant | 96 | 64 | 96 | 2 |
| h9-01:case-01:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-01:case-01:1 | hidden_cause, with evidence | 32 | 32 | 24 | 3 |
| h9-01:case-01:2 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-01:case-01:3 | hidden_cause, with evidence | 96 | 64 | 96 | 2 |
| h9-01:case-01:4 | descendant | 128 | 128 | 96 | 2 |
| h9-01:case-02:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-01:case-02:1 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-02:2 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-01:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 1 |
| h9-01:case-02:4 | descendant | 12 | 12 | 12 | 1 |
| h9-01:case-03:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-01:case-03:1 | hidden_cause, with evidence | 486 | 486 | 192 | 1 |
| h9-01:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 1 |
| h9-01:case-03:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-03:4 | descendant | 486 | 486 | 192 | 4 |
| h9-01:case-04:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-01:case-04:1 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-04:2 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-04:3 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-01:case-04:4 | descendant | 24 | 18 | 24 | 1 |
| h9-01:case-05:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-01:case-05:1 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-05:2 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-01:case-05:3 | hidden_cause, with evidence | 128 | 128 | 96 | 3 |
| h9-01:case-05:4 | descendant | 24 | 24 | 24 | 1 |
| h9-01:case-06:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-01:case-06:1 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-01:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 1 |
| h9-01:case-06:3 | hidden_cause, with evidence | 192 | 128 | 192 | 2 |
| h9-01:case-06:4 | descendant | 192 | 162 | 192 | 2 |
| h9-01:case-07:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-01:case-07:1 | hidden_cause, with evidence | 24 | 18 | 24 | 1 |
| h9-01:case-07:2 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-07:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-07:4 | descendant | 96 | 64 | 96 | 1 |
| h9-01:case-08:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-01:case-08:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-01:case-08:2 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-01:case-08:3 | hidden_cause, with evidence | 24 | 18 | 24 | 1 |
| h9-01:case-08:4 | descendant | 48 | 48 | 48 | 0 |
| h9-01:case-09:0 | all_causes | 72 | 72 | 48 | 1 |
| h9-01:case-09:1 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-09:2 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-01:case-09:3 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-01:case-09:4 | descendant | 48 | 48 | 48 | 0 |
| h9-02:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-02:case-00:1 | hidden_cause, no other evidence | 32 | 32 | 12 | 2 |
| h9-02:case-00:2 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-02:case-00:3 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-02:case-00:4 | descendant | 32 | 32 | 12 | 2 |
| h9-02:case-01:0 | all_causes | 8 | 8 | 8 | 2 |
| h9-02:case-01:1 | hidden_cause, no other evidence | 36 | 36 | 36 | 0 |
| h9-02:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-02:case-01:3 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-02:case-01:4 | descendant | 8 | 8 | 8 | 2 |
| h9-02:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-02:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-02:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-02:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-02:case-02:4 | descendant | 128 | 128 | 24 | 2 |
| h9-02:case-03:0 | all_causes | 32 | 32 | 12 | 2 |
| h9-02:case-03:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-02:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-02:case-03:3 | hidden_cause, no other evidence | 32 | 32 | 12 | 1 |
| h9-02:case-03:4 | descendant | 32 | 32 | 12 | 1 |
| h9-02:case-04:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-02:case-04:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-02:case-04:2 | hidden_cause, with evidence | 32 | 32 | 12 | 2 |
| h9-02:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-02:case-04:4 | descendant | 32 | 32 | 12 | 1 |
| h9-02:case-05:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-02:case-05:1 | hidden_cause, with evidence | 512 | 512 | 48 | 2 |
| h9-02:case-05:2 | hidden_cause, no other evidence | 36 | 36 | 36 | 0 |
| h9-02:case-05:3 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-02:case-05:4 | descendant | 512 | 512 | 48 | 2 |
| h9-02:case-06:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-02:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 2 |
| h9-02:case-06:2 | hidden_cause, with evidence | 128 | 128 | 24 | 2 |
| h9-02:case-06:3 | hidden_cause, no other evidence | 128 | 128 | 24 | 1 |
| h9-02:case-06:4 | descendant | 128 | 128 | 24 | 1 |
| h9-02:case-07:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-02:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-02:case-07:2 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-02:case-07:3 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-02:case-07:4 | descendant | 128 | 128 | 24 | 2 |
| h9-02:case-08:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-02:case-08:1 | hidden_cause, with evidence | 32 | 32 | 12 | 2 |
| h9-02:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-02:case-08:3 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-02:case-08:4 | descendant | 32 | 32 | 12 | 2 |
| h9-02:case-09:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-02:case-09:1 | hidden_cause, with evidence | 32 | 32 | 12 | 2 |
| h9-02:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-02:case-09:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-02:case-09:4 | descendant | 32 | 32 | 12 | 2 |
| h9-03:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-03:case-00:1 | hidden_cause, with evidence | 144 | 96 | 144 | 3 |
| h9-03:case-00:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-03:case-00:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 3 |
| h9-03:case-00:4 | descendant | 8 | 8 | 8 | 0 |
| h9-03:case-01:0 | all_causes | 128 | 128 | 48 | 1 |
| h9-03:case-01:1 | hidden_cause, with evidence | 17,496 | 17,496 | 384 | 3 |
| h9-03:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-03:case-01:3 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-01:4 | descendant | 17,496 | 17,496 | 384 | 3 |
| h9-03:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-03:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-03:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-03:case-02:3 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-02:4 | descendant | 17,496 | 17,496 | 384 | 3 |
| h9-03:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-03:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-03:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-03:case-03:3 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 4 |
| h9-03:case-03:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-03:case-04:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-03:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-03:case-04:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 3 |
| h9-03:case-04:3 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 4 |
| h9-03:case-04:4 | descendant | 12 | 12 | 12 | 0 |
| h9-03:case-05:0 | all_causes | 36 | 36 | 36 | 2 |
| h9-03:case-05:1 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-05:2 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-05:3 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-05:4 | descendant | 8 | 8 | 8 | 0 |
| h9-03:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-03:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-03:case-06:2 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-06:3 | hidden_cause, with evidence | 96 | 36 | 96 | 3 |
| h9-03:case-06:4 | descendant | 12 | 12 | 12 | 0 |
| h9-03:case-07:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-03:case-07:1 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 3 |
| h9-03:case-07:2 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-03:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-03:case-07:4 | descendant | 52,488 | 52,488 | 768 | 3 |
| h9-03:case-08:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-03:case-08:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 3 |
| h9-03:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-03:case-08:3 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 4 |
| h9-03:case-08:4 | descendant | 13,122 | 13,122 | 768 | 3 |
| h9-03:case-09:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-03:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-03:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-03:case-09:3 | hidden_cause, with evidence | 24 | 24 | 24 | 0 |
| h9-03:case-09:4 | descendant | 26,244 | 26,244 | 768 | 3 |
| h9-04:case-00:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-04:case-00:1 | hidden_cause, with evidence | 486 | 486 | 192 | 1 |
| h9-04:case-00:2 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-04:case-00:3 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-04:case-00:4 | descendant | 6 | 6 | 6 | 0 |
| h9-04:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-04:case-01:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-01:2 | hidden_cause, with evidence | 12 | 12 | 12 | 0 |
| h9-04:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-04:case-01:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-04:case-02:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-04:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-02:4 | descendant | 128 | 128 | 24 | 1 |
| h9-04:case-03:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-04:case-03:1 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-04:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-03:4 | descendant | 24 | 24 | 24 | 1 |
| h9-04:case-04:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-04:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-04:4 | descendant | 324 | 324 | 324 | 0 |
| h9-04:case-05:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-04:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-05:3 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-04:case-05:4 | descendant | 48 | 32 | 48 | 1 |
| h9-04:case-06:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-04:case-06:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-06:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-06:4 | descendant | 512 | 512 | 48 | 1 |
| h9-04:case-07:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-04:case-07:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-07:3 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-04:case-07:4 | descendant | 8 | 8 | 8 | 0 |
| h9-04:case-08:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-04:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-04:case-08:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-08:4 | descendant | 24 | 24 | 24 | 1 |
| h9-04:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-04:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-04:case-09:3 | hidden_cause, with evidence | 54 | 54 | 54 | 0 |
| h9-04:case-09:4 | descendant | 8 | 8 | 8 | 0 |
| h9-05:case-00:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-05:case-00:1 | hidden_cause, with evidence | 256 | 256 | 256 | 8 |
| h9-05:case-00:2 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 1 |
| h9-05:case-00:3 | hidden_cause, with evidence | 48 | 32 | 48 | 4 |
| h9-05:case-00:4 | descendant | 24 | 18 | 24 | 2 |
| h9-05:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-05:case-01:1 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-05:case-01:2 | hidden_cause, with evidence | 48 | 16 | 48 | 1 |
| h9-05:case-01:3 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-05:case-01:4 | descendant | 54 | 54 | 54 | 0 |
| h9-05:case-02:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-05:case-02:1 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-05:case-02:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-05:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-05:case-02:4 | descendant | 24 | 12 | 24 | 1 |
| h9-05:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-05:case-03:1 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 1 |
| h9-05:case-03:2 | hidden_cause, with evidence | 24 | 12 | 24 | 1 |
| h9-05:case-03:3 | hidden_cause, with evidence | 36 | 18 | 36 | 2 |
| h9-05:case-03:4 | descendant | 24 | 24 | 24 | 0 |
| h9-05:case-04:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-05:case-04:1 | hidden_cause, with evidence | 4,374 | 4,374 | 4,374 | 2 |
| h9-05:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-05:case-04:3 | hidden_cause, with evidence | 162 | 162 | 162 | 1 |
| h9-05:case-04:4 | descendant | 4,374 | 4,374 | 4,374 | 2 |
| h9-05:case-05:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-05:case-05:1 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-05:case-05:2 | hidden_cause, with evidence | 1,458 | 1,458 | 1,458 | 1 |
| h9-05:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-05:case-05:4 | descendant | 18 | 18 | 12 | 3 |
| h9-05:case-06:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-05:case-06:1 | hidden_cause, with evidence | 24 | 12 | 24 | 1 |
| h9-05:case-06:2 | hidden_cause, with evidence | 162 | 162 | 162 | 2 |
| h9-05:case-06:3 | hidden_cause, with evidence | 486 | 486 | 486 | 1 |
| h9-05:case-06:4 | descendant | 16 | 16 | 16 | 2 |
| h9-05:case-07:0 | all_causes | 24 | 12 | 24 | 1 |
| h9-05:case-07:1 | hidden_cause, with evidence | 24 | 12 | 24 | 1 |
| h9-05:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-05:case-07:3 | hidden_cause, with evidence | 256 | 256 | 256 | 0 |
| h9-05:case-07:4 | descendant | 288 | 288 | 108 | 2 |
| h9-05:case-08:0 | all_causes | 24 | 12 | 24 | 1 |
| h9-05:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 1 |
| h9-05:case-08:2 | hidden_cause, no other evidence | 24 | 12 | 24 | 1 |
| h9-05:case-08:3 | hidden_cause, with evidence | 1,458 | 1,458 | 1,458 | 0 |
| h9-05:case-08:4 | descendant | 24 | 12 | 24 | 1 |
| h9-05:case-09:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-05:case-09:1 | hidden_cause, with evidence | 24 | 12 | 24 | 1 |
| h9-05:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-05:case-09:3 | hidden_cause, no other evidence | 162 | 162 | 48 | 4 |
| h9-05:case-09:4 | descendant | 1,458 | 1,458 | 1,458 | 1 |
| h9-06:case-00:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-06:case-00:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-06:case-00:2 | hidden_cause, no other evidence | 32 | 32 | 12 | 1 |
| h9-06:case-00:3 | hidden_cause, with evidence | 131,072 | 131,072 | 131,072 | 0 |
| h9-06:case-00:4 | descendant | 16 | 16 | 16 | 1 |
| h9-06:case-01:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-06:case-01:1 | hidden_cause, with evidence | 256 | 256 | 32 | 1 |
| h9-06:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-06:case-01:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-01:4 | descendant | 8 | 8 | 8 | 0 |
| h9-06:case-02:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-06:case-02:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-06:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-02:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-06:case-02:4 | descendant | 256 | 256 | 192 | 1 |
| h9-06:case-03:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-06:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-03:2 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-06:case-03:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-03:4 | descendant | 65,536 | 65,536 | 512 | 1 |
| h9-06:case-04:0 | all_causes | 131,072 | 131,072 | 131,072 | 0 |
| h9-06:case-04:1 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-06:case-04:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-06:case-04:4 | descendant | 1,024 | 1,024 | 384 | 1 |
| h9-06:case-05:0 | all_causes | 512 | 512 | 48 | 1 |
| h9-06:case-05:1 | hidden_cause, with evidence | 256 | 256 | 32 | 1 |
| h9-06:case-05:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-05:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-05:4 | descendant | 32 | 32 | 12 | 1 |
| h9-06:case-06:0 | all_causes | 8,192 | 8,192 | 192 | 1 |
| h9-06:case-06:1 | hidden_cause, with evidence | 64 | 64 | 32 | 1 |
| h9-06:case-06:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-06:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-06:4 | descendant | 8 | 8 | 8 | 0 |
| h9-06:case-07:0 | all_causes | 32 | 32 | 12 | 1 |
| h9-06:case-07:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-07:2 | hidden_cause, no other evidence | 48 | 16 | 48 | 1 |
| h9-06:case-07:3 | hidden_cause, with evidence | 1,024 | 1,024 | 64 | 1 |
| h9-06:case-07:4 | descendant | 256 | 256 | 32 | 1 |
| h9-06:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-06:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-08:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-08:4 | descendant | 32 | 32 | 12 | 1 |
| h9-06:case-09:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-06:case-09:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-09:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-06:case-09:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-06:case-09:4 | descendant | 1,024 | 1,024 | 64 | 1 |
| h9-07:case-00:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-07:case-00:1 | hidden_cause, with evidence | 96 | 16 | 96 | 1 |
| h9-07:case-00:2 | hidden_cause, with evidence | 192 | 64 | 192 | 4 |
| h9-07:case-00:3 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 2 |
| h9-07:case-00:4 | descendant | 48 | 16 | 48 | 1 |
| h9-07:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-07:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-07:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-07:case-01:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-07:case-01:4 | descendant | 8 | 8 | 8 | 0 |
| h9-07:case-02:0 | all_causes | 24 | 16 | 24 | 1 |
| h9-07:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-07:case-02:2 | hidden_cause, with evidence | 96 | 16 | 96 | 1 |
| h9-07:case-02:3 | hidden_cause, with evidence | 192 | 64 | 192 | 4 |
| h9-07:case-02:4 | descendant | 24 | 16 | 24 | 1 |
| h9-07:case-03:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-07:case-03:1 | hidden_cause, with evidence | 768 | 128 | 768 | 1 |
| h9-07:case-03:2 | hidden_cause, with evidence | 768 | 512 | 768 | 3 |
| h9-07:case-03:3 | hidden_cause, with evidence | 96 | 16 | 96 | 1 |
| h9-07:case-03:4 | descendant | 96 | 32 | 96 | 1 |
| h9-07:case-04:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-07:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-07:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-07:case-04:3 | hidden_cause, no other evidence | 384 | 16 | 384 | 2 |
| h9-07:case-04:4 | descendant | 8 | 8 | 8 | 0 |
| h9-07:case-05:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-07:case-05:1 | hidden_cause, with evidence | 384 | 64 | 384 | 1 |
| h9-07:case-05:2 | hidden_cause, with evidence | 8 | 8 | 8 | 0 |
| h9-07:case-05:3 | hidden_cause, with evidence | 384 | 128 | 384 | 4 |
| h9-07:case-05:4 | descendant | 96 | 16 | 96 | 1 |
| h9-07:case-06:0 | all_causes | 24 | 16 | 24 | 1 |
| h9-07:case-06:1 | hidden_cause, with evidence | 192 | 32 | 192 | 1 |
| h9-07:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-07:case-06:3 | hidden_cause, with evidence | 192 | 32 | 192 | 2 |
| h9-07:case-06:4 | descendant | 96 | 32 | 96 | 1 |
| h9-07:case-07:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-07:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-07:case-07:2 | hidden_cause, with evidence | 768 | 128 | 768 | 1 |
| h9-07:case-07:3 | hidden_cause, with evidence | 768 | 16 | 768 | 3 |
| h9-07:case-07:4 | descendant | 768 | 128 | 768 | 1 |
| h9-07:case-08:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-07:case-08:1 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-07:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-07:case-08:3 | hidden_cause, with evidence | 384 | 64 | 384 | 1 |
| h9-07:case-08:4 | descendant | 384 | 64 | 384 | 1 |
| h9-07:case-09:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-07:case-09:1 | hidden_cause, with evidence | 192 | 16 | 192 | 3 |
| h9-07:case-09:2 | hidden_cause, with evidence | 192 | 64 | 192 | 3 |
| h9-07:case-09:3 | hidden_cause, with evidence | 192 | 16 | 192 | 3 |
| h9-07:case-09:4 | descendant | 192 | 32 | 192 | 1 |
| h9-08:case-00:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-08:case-00:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-08:case-00:2 | hidden_cause, with evidence | 64 | 64 | 64 | 1 |
| h9-08:case-00:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 1 |
| h9-08:case-00:4 | descendant | 32 | 32 | 32 | 0 |
| h9-08:case-01:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-08:case-01:1 | hidden_cause, no other evidence | 108 | 72 | 108 | 2 |
| h9-08:case-01:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-08:case-01:3 | hidden_cause, no other evidence | 288 | 288 | 288 | 2 |
| h9-08:case-01:4 | descendant | 24 | 24 | 24 | 0 |
| h9-08:case-02:0 | all_causes | 18 | 18 | 18 | 1 |
| h9-08:case-02:1 | hidden_cause, with evidence | 162 | 162 | 162 | 0 |
| h9-08:case-02:2 | hidden_cause, with evidence | 216 | 216 | 96 | 2 |
| h9-08:case-02:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-08:case-02:4 | descendant | 32 | 32 | 32 | 0 |
| h9-08:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-08:case-03:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-08:case-03:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-08:case-03:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-08:case-03:4 | descendant | 32 | 32 | 32 | 0 |
| h9-08:case-04:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-08:case-04:1 | hidden_cause, with evidence | 36 | 32 | 36 | 2 |
| h9-08:case-04:2 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-08:case-04:3 | hidden_cause, with evidence | 36 | 32 | 36 | 2 |
| h9-08:case-04:4 | descendant | 32 | 32 | 32 | 0 |
| h9-08:case-05:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-08:case-05:1 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-08:case-05:2 | hidden_cause, with evidence | 432 | 432 | 288 | 2 |
| h9-08:case-05:3 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-08:case-05:4 | descendant | 32 | 32 | 32 | 0 |
| h9-08:case-06:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-08:case-06:1 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-08:case-06:2 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-08:case-06:3 | hidden_cause, with evidence | 54 | 54 | 54 | 0 |
| h9-08:case-06:4 | descendant | 32 | 32 | 32 | 1 |
| h9-08:case-07:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-08:case-07:1 | hidden_cause, no other evidence | 96 | 64 | 96 | 2 |
| h9-08:case-07:2 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-08:case-07:3 | hidden_cause, with evidence | 64 | 64 | 64 | 1 |
| h9-08:case-07:4 | descendant | 18 | 18 | 12 | 1 |
| h9-08:case-08:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-08:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-08:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 24 | 0 |
| h9-08:case-08:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-08:case-08:4 | descendant | 36 | 12 | 36 | 1 |
| h9-08:case-09:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-08:case-09:1 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-08:case-09:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-08:case-09:3 | hidden_cause, with evidence | 162 | 162 | 64 | 2 |
| h9-08:case-09:4 | descendant | 32 | 32 | 32 | 0 |
| h9-09:case-00:0 | all_causes | 192 | 64 | 192 | 1 |
| h9-09:case-00:1 | hidden_cause, with evidence | 24 | 16 | 24 | 3 |
| h9-09:case-00:2 | hidden_cause, with evidence | 32,768 | 32,768 | 384 | 4 |
| h9-09:case-00:3 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-09:case-00:4 | descendant | 32,768 | 32,768 | 384 | 3 |
| h9-09:case-01:0 | all_causes | 2,048 | 2,048 | 384 | 4 |
| h9-09:case-01:1 | hidden_cause, with evidence | 32 | 32 | 24 | 3 |
| h9-09:case-01:2 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-09:case-01:3 | hidden_cause, no other evidence | 24 | 16 | 24 | 1 |
| h9-09:case-01:4 | descendant | 2,048 | 2,048 | 96 | 3 |
| h9-09:case-02:0 | all_causes | 1,536 | 512 | 1,536 | 8 |
| h9-09:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-09:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-09:case-02:3 | hidden_cause, with evidence | 6,144 | 1,024 | 6,144 | 4 |
| h9-09:case-02:4 | descendant | 8,192 | 8,192 | 192 | 3 |
| h9-09:case-03:0 | all_causes | 32,768 | 32,768 | 384 | 4 |
| h9-09:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-09:case-03:2 | hidden_cause, with evidence | 32,768 | 32,768 | 384 | 3 |
| h9-09:case-03:3 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-09:case-03:4 | descendant | 32,768 | 32,768 | 384 | 4 |
| h9-09:case-04:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-09:case-04:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-09:case-04:2 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-09:case-04:3 | hidden_cause, with evidence | 96 | 32 | 96 | 3 |
| h9-09:case-04:4 | descendant | 32 | 32 | 32 | 3 |
| h9-09:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-09:case-05:1 | hidden_cause, with evidence | 24 | 16 | 24 | 3 |
| h9-09:case-05:2 | hidden_cause, with evidence | 1,152 | 128 | 1,152 | 3 |
| h9-09:case-05:3 | hidden_cause, with evidence | 32 | 32 | 24 | 4 |
| h9-09:case-05:4 | descendant | 24 | 16 | 24 | 2 |
| h9-09:case-06:0 | all_causes | 24 | 16 | 24 | 1 |
| h9-09:case-06:1 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-09:case-06:2 | hidden_cause, with evidence | 24 | 16 | 24 | 3 |
| h9-09:case-06:3 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-09:case-06:4 | descendant | 24 | 16 | 24 | 1 |
| h9-09:case-07:0 | all_causes | 576 | 512 | 576 | 5 |
| h9-09:case-07:1 | hidden_cause, with evidence | 128 | 128 | 48 | 3 |
| h9-09:case-07:2 | hidden_cause, with evidence | 512 | 512 | 96 | 3 |
| h9-09:case-07:3 | hidden_cause, with evidence | 48 | 32 | 48 | 3 |
| h9-09:case-07:4 | descendant | 576 | 512 | 576 | 4 |
| h9-09:case-08:0 | all_causes | 12 | 12 | 12 | 2 |
| h9-09:case-08:1 | hidden_cause, with evidence | 512 | 512 | 48 | 3 |
| h9-09:case-08:2 | hidden_cause, no other evidence | 24 | 16 | 24 | 2 |
| h9-09:case-08:3 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-09:case-08:4 | descendant | 12 | 12 | 12 | 2 |
| h9-09:case-09:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-09:case-09:1 | hidden_cause, with evidence | 128 | 128 | 32 | 3 |
| h9-09:case-09:2 | hidden_cause, with evidence | 24 | 16 | 24 | 4 |
| h9-09:case-09:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-09:case-09:4 | descendant | 16 | 16 | 16 | 1 |
| h9-10:case-00:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-00:1 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-10:case-00:2 | hidden_cause, with evidence | 72 | 36 | 72 | 1 |
| h9-10:case-00:3 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-10:case-00:4 | descendant | 2,048 | 2,048 | 2,048 | 0 |
| h9-10:case-01:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-01:1 | hidden_cause, with evidence | 162 | 162 | 162 | 0 |
| h9-10:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-01:3 | hidden_cause, with evidence | 162 | 162 | 162 | 0 |
| h9-10:case-01:4 | descendant | 32 | 32 | 12 | 1 |
| h9-10:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-02:2 | hidden_cause, with evidence | 131,072 | 131,072 | 131,072 | 0 |
| h9-10:case-02:3 | hidden_cause, no other evidence | 1,458 | 1,458 | 1,458 | 0 |
| h9-10:case-02:4 | descendant | 131,072 | 131,072 | 131,072 | 0 |
| h9-10:case-03:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-03:1 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-10:case-03:2 | hidden_cause, with evidence | 72 | 36 | 72 | 1 |
| h9-10:case-03:3 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-10:case-03:4 | descendant | 12,288 | 12,288 | 12,288 | 0 |
| h9-10:case-04:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-04:4 | descendant | 8,192 | 8,192 | 8,192 | 0 |
| h9-10:case-05:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-05:3 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-10:case-05:4 | descendant | 3,072 | 3,072 | 3,072 | 0 |
| h9-10:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-10:case-06:1 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-10:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-06:3 | hidden_cause, with evidence | 486 | 486 | 486 | 0 |
| h9-10:case-06:4 | descendant | 512 | 512 | 48 | 1 |
| h9-10:case-07:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-10:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-07:3 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-10:case-07:4 | descendant | 12 | 12 | 12 | 0 |
| h9-10:case-08:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-10:case-08:1 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-10:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-08:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-08:4 | descendant | 8,192 | 8,192 | 8,192 | 0 |
| h9-10:case-09:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-10:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-10:case-09:2 | hidden_cause, with evidence | 54 | 54 | 54 | 1 |
| h9-10:case-09:3 | hidden_cause, with evidence | 192 | 192 | 192 | 0 |
| h9-10:case-09:4 | descendant | 486 | 486 | 486 | 1 |
| h9-11:case-00:0 | all_causes | 32 | 32 | 24 | 2 |
| h9-11:case-00:1 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-11:case-00:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-00:3 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 4 |
| h9-11:case-00:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-01:0 | all_causes | 8,192 | 8,192 | 384 | 2 |
| h9-11:case-01:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-01:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 4 |
| h9-11:case-01:3 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 4 |
| h9-11:case-01:4 | descendant | 32 | 32 | 24 | 1 |
| h9-11:case-02:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-11:case-02:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-11:case-02:2 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 5 |
| h9-11:case-02:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-02:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-03:0 | all_causes | 128 | 128 | 48 | 1 |
| h9-11:case-03:1 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 4 |
| h9-11:case-03:2 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 4 |
| h9-11:case-03:3 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 4 |
| h9-11:case-03:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-04:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-04:1 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 4 |
| h9-11:case-04:2 | hidden_cause, no other evidence | 128 | 128 | 128 | 0 |
| h9-11:case-04:3 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 4 |
| h9-11:case-04:4 | descendant | 52,488 | 52,488 | 768 | 4 |
| h9-11:case-05:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-05:1 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 4 |
| h9-11:case-05:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-05:3 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 4 |
| h9-11:case-05:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-06:0 | all_causes | 512 | 512 | 48 | 2 |
| h9-11:case-06:1 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 4 |
| h9-11:case-06:2 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 3 |
| h9-11:case-06:3 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 4 |
| h9-11:case-06:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-07:0 | all_causes | 128 | 128 | 48 | 2 |
| h9-11:case-07:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-07:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-07:3 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 4 |
| h9-11:case-07:4 | descendant | 104,976 | 104,976 | 768 | 3 |
| h9-11:case-08:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-08:1 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-11:case-08:2 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 4 |
| h9-11:case-08:3 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 3 |
| h9-11:case-08:4 | descendant | 16 | 8 | 16 | 1 |
| h9-11:case-09:0 | all_causes | 128 | 128 | 48 | 2 |
| h9-11:case-09:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-09:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-09:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-11:case-09:4 | descendant | 52,488 | 52,488 | 768 | 4 |
| h9-12:case-00:0 | all_causes | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-00:1 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 2 |
| h9-12:case-00:2 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 3 |
| h9-12:case-00:3 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-12:case-00:4 | descendant | 52,488 | 52,488 | 768 | 2 |
| h9-12:case-01:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-12:case-01:1 | hidden_cause, with evidence | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-01:2 | hidden_cause, with evidence | 177,147 | 177,147 | 768 | 3 |
| h9-12:case-01:3 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-12:case-01:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-12:case-02:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-12:case-02:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-12:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-12:case-02:3 | hidden_cause, with evidence | 177,147 | 177,147 | 768 | 3 |
| h9-12:case-02:4 | descendant | 96 | 32 | 96 | 1 |
| h9-12:case-03:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-12:case-03:1 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 2 |
| h9-12:case-03:2 | hidden_cause, with evidence | 96 | 32 | 96 | 1 |
| h9-12:case-03:3 | hidden_cause, with evidence | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-03:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-04:0 | all_causes | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-04:1 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 2 |
| h9-12:case-04:2 | hidden_cause, with evidence | 531,441 | 531,441 | 768 | 3 |
| h9-12:case-04:3 | hidden_cause, with evidence | 48 | 16 | 48 | 1 |
| h9-12:case-04:4 | descendant | 104,976 | 104,976 | 768 | 2 |
| h9-12:case-05:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-12:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-12:case-05:2 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-12:case-05:3 | hidden_cause, with evidence | 96 | 32 | 96 | 1 |
| h9-12:case-05:4 | descendant | 96 | 32 | 96 | 1 |
| h9-12:case-06:0 | all_causes | 162 | 162 | 48 | 1 |
| h9-12:case-06:1 | hidden_cause, with evidence | 104,976 | 104,976 | 768 | 2 |
| h9-12:case-06:2 | hidden_cause, with evidence | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-06:3 | hidden_cause, with evidence | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-06:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-07:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-12:case-07:1 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 2 |
| h9-12:case-07:2 | hidden_cause, with evidence | 52,488 | 52,488 | 768 | 2 |
| h9-12:case-07:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 2 |
| h9-12:case-07:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-08:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-12:case-08:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-12:case-08:2 | hidden_cause, with evidence | 59,049 | 59,049 | 768 | 3 |
| h9-12:case-08:3 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 2 |
| h9-12:case-08:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-09:0 | all_causes | 54 | 54 | 24 | 1 |
| h9-12:case-09:1 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-12:case-09:2 | hidden_cause, with evidence | 4,374 | 4,374 | 768 | 1 |
| h9-12:case-09:3 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-12:case-09:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-13:case-00:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-13:case-00:1 | hidden_cause, with evidence | 4,096 | 4,096 | 1,152 | 2 |
| h9-13:case-00:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-13:case-00:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-13:case-00:4 | descendant | 16 | 16 | 16 | 0 |
| h9-13:case-01:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-13:case-01:1 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-13:case-01:2 | hidden_cause, no other evidence | 96 | 96 | 96 | 1 |
| h9-13:case-01:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-13:case-01:4 | descendant | 96 | 96 | 96 | 1 |
| h9-13:case-02:0 | all_causes | 128 | 128 | 48 | 1 |
| h9-13:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-02:3 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-13:case-02:4 | descendant | 128 | 128 | 96 | 1 |
| h9-13:case-03:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-13:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-03:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-13:case-03:3 | hidden_cause, with evidence | 4,096 | 4,096 | 1,152 | 2 |
| h9-13:case-03:4 | descendant | 32 | 32 | 32 | 0 |
| h9-13:case-04:0 | all_causes | 128 | 128 | 32 | 1 |
| h9-13:case-04:1 | hidden_cause, with evidence | 96 | 96 | 96 | 1 |
| h9-13:case-04:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-13:case-04:3 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-13:case-04:4 | descendant | 128 | 128 | 48 | 1 |
| h9-13:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-13:case-05:1 | hidden_cause, no other evidence | 192 | 96 | 192 | 1 |
| h9-13:case-05:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 1 |
| h9-13:case-05:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 0 |
| h9-13:case-05:4 | descendant | 192 | 96 | 192 | 1 |
| h9-13:case-06:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-13:case-06:1 | hidden_cause, with evidence | 16,384 | 16,384 | 2,304 | 2 |
| h9-13:case-06:2 | hidden_cause, with evidence | 96 | 96 | 96 | 1 |
| h9-13:case-06:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-06:4 | descendant | 16,384 | 16,384 | 2,304 | 2 |
| h9-13:case-07:0 | all_causes | 96 | 96 | 96 | 1 |
| h9-13:case-07:1 | hidden_cause, with evidence | 96 | 96 | 96 | 1 |
| h9-13:case-07:2 | hidden_cause, with evidence | 96 | 96 | 96 | 1 |
| h9-13:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-07:4 | descendant | 32 | 32 | 32 | 1 |
| h9-13:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-13:case-08:1 | hidden_cause, with evidence | 4,096 | 4,096 | 1,152 | 2 |
| h9-13:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-08:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-13:case-08:4 | descendant | 16 | 16 | 16 | 0 |
| h9-13:case-09:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-13:case-09:1 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-13:case-09:2 | hidden_cause, with evidence | 4,096 | 4,096 | 1,152 | 2 |
| h9-13:case-09:3 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-13:case-09:4 | descendant | 96 | 96 | 96 | 1 |
| h9-14:case-00:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-14:case-00:1 | hidden_cause, with evidence | 512 | 512 | 48 | 2 |
| h9-14:case-00:2 | hidden_cause, no other evidence | 1,024 | 1,024 | 72 | 2 |
| h9-14:case-00:3 | hidden_cause, no other evidence | 2,048 | 2,048 | 48 | 2 |
| h9-14:case-00:4 | descendant | 128 | 128 | 48 | 1 |
| h9-14:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-14:case-01:1 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-14:case-01:2 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-14:case-01:3 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-14:case-01:4 | descendant | 1,024 | 1,024 | 48 | 3 |
| h9-14:case-02:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-14:case-02:1 | hidden_cause, no other evidence | 64 | 64 | 24 | 2 |
| h9-14:case-02:2 | hidden_cause, with evidence | 64 | 64 | 64 | 3 |
| h9-14:case-02:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-14:case-02:4 | descendant | 72 | 64 | 72 | 2 |
| h9-14:case-03:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-14:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-14:case-03:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-14:case-03:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-14:case-03:4 | descendant | 3,072 | 512 | 3,072 | 4 |
| h9-14:case-04:0 | all_causes | 128 | 128 | 48 | 4 |
| h9-14:case-04:1 | hidden_cause, no other evidence | 512 | 512 | 48 | 2 |
| h9-14:case-04:2 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-14:case-04:3 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-14:case-04:4 | descendant | 1,024 | 1,024 | 48 | 2 |
| h9-14:case-05:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-14:case-05:1 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 4 |
| h9-14:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-14:case-05:3 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 2 |
| h9-14:case-05:4 | descendant | 64 | 64 | 36 | 2 |
| h9-14:case-06:0 | all_causes | 48 | 24 | 48 | 3 |
| h9-14:case-06:1 | hidden_cause, no other evidence | 8,192 | 8,192 | 192 | 3 |
| h9-14:case-06:2 | hidden_cause, with evidence | 2,048 | 2,048 | 192 | 1 |
| h9-14:case-06:3 | hidden_cause, with evidence | 16,384 | 16,384 | 192 | 2 |
| h9-14:case-06:4 | descendant | 8,192 | 8,192 | 192 | 1 |
| h9-14:case-07:0 | all_causes | 8 | 8 | 8 | 1 |
| h9-14:case-07:1 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-14:case-07:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-14:case-07:3 | hidden_cause, no other evidence | 512 | 512 | 48 | 2 |
| h9-14:case-07:4 | descendant | 1,152 | 256 | 1,152 | 4 |
| h9-14:case-08:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-14:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 2 |
| h9-14:case-08:2 | hidden_cause, with evidence | 4,096 | 4,096 | 48 | 2 |
| h9-14:case-08:3 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-14:case-08:4 | descendant | 512 | 512 | 48 | 1 |
| h9-14:case-09:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-14:case-09:1 | hidden_cause, with evidence | 64 | 64 | 36 | 2 |
| h9-14:case-09:2 | hidden_cause, no other evidence | 128 | 128 | 48 | 1 |
| h9-14:case-09:3 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-14:case-09:4 | descendant | 512 | 512 | 48 | 1 |
| h9-15:case-00:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-15:case-00:1 | hidden_cause, with evidence | 256 | 256 | 32 | 1 |
| h9-15:case-00:2 | hidden_cause, with evidence | 162 | 162 | 162 | 0 |
| h9-15:case-00:3 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-15:case-00:4 | descendant | 2,187 | 2,187 | 96 | 2 |
| h9-15:case-01:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-15:case-01:1 | hidden_cause, no other evidence | 24 | 18 | 24 | 2 |
| h9-15:case-01:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-15:case-01:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-15:case-01:4 | descendant | 32 | 32 | 24 | 1 |
| h9-15:case-02:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-15:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-15:case-02:2 | hidden_cause, with evidence | 243 | 243 | 48 | 2 |
| h9-15:case-02:3 | hidden_cause, no other evidence | 16 | 8 | 16 | 1 |
| h9-15:case-02:4 | descendant | 2,048 | 2,048 | 96 | 1 |
| h9-15:case-03:0 | all_causes | 512 | 512 | 48 | 1 |
| h9-15:case-03:1 | hidden_cause, with evidence | 512 | 512 | 96 | 1 |
| h9-15:case-03:2 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-15:case-03:3 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-15:case-03:4 | descendant | 243 | 243 | 48 | 2 |
| h9-15:case-04:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-15:case-04:1 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 1 |
| h9-15:case-04:2 | hidden_cause, with evidence | 256 | 256 | 32 | 1 |
| h9-15:case-04:3 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-15:case-04:4 | descendant | 243 | 243 | 48 | 2 |
| h9-15:case-05:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-15:case-05:1 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-15:case-05:2 | hidden_cause, with evidence | 243 | 243 | 48 | 2 |
| h9-15:case-05:3 | hidden_cause, with evidence | 243 | 243 | 48 | 2 |
| h9-15:case-05:4 | descendant | 8,192 | 8,192 | 192 | 1 |
| h9-15:case-06:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-15:case-06:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-15:case-06:2 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-15:case-06:3 | hidden_cause, no other evidence | 16 | 8 | 16 | 1 |
| h9-15:case-06:4 | descendant | 8,192 | 8,192 | 192 | 1 |
| h9-15:case-07:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-15:case-07:1 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-15:case-07:2 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 1 |
| h9-15:case-07:3 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-15:case-07:4 | descendant | 128 | 128 | 32 | 1 |
| h9-15:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-15:case-08:1 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-15:case-08:2 | hidden_cause, no other evidence | 54 | 54 | 54 | 0 |
| h9-15:case-08:3 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-15:case-08:4 | descendant | 243 | 243 | 48 | 2 |
| h9-15:case-09:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-15:case-09:1 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-15:case-09:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-15:case-09:3 | hidden_cause, no other evidence | 12 | 6 | 12 | 2 |
| h9-15:case-09:4 | descendant | 243 | 243 | 48 | 2 |
| h9-16:case-00:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-16:case-00:1 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-00:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-16:case-00:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-16:case-00:4 | descendant | 8 | 8 | 8 | 0 |
| h9-16:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-01:3 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-01:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-02:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-02:3 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-02:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-03:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-16:case-03:1 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-03:2 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-03:4 | descendant | 8 | 8 | 8 | 0 |
| h9-16:case-04:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-04:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-05:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-05:1 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-05:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-06:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-06:3 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-06:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-07:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-16:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-07:2 | hidden_cause, no other evidence | 128 | 128 | 128 | 0 |
| h9-16:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-07:4 | descendant | 8 | 8 | 8 | 0 |
| h9-16:case-08:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-08:1 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-16:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-08:4 | descendant | 8 | 8 | 8 | 0 |
| h9-16:case-09:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-16:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-09:2 | hidden_cause, no other evidence | 128 | 128 | 128 | 0 |
| h9-16:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-16:case-09:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-17:case-00:0 | all_causes | 162 | 162 | 144 | 1 |
| h9-17:case-00:1 | hidden_cause, with evidence | 72 | 54 | 72 | 1 |
| h9-17:case-00:2 | hidden_cause, with evidence | 18 | 18 | 12 | 1 |
| h9-17:case-00:3 | hidden_cause, with evidence | 486 | 324 | 486 | 3 |
| h9-17:case-00:4 | descendant | 36 | 18 | 36 | 1 |
| h9-17:case-01:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-17:case-01:1 | hidden_cause, with evidence | 108 | 18 | 108 | 2 |
| h9-17:case-01:2 | hidden_cause, with evidence | 512 | 512 | 486 | 9 |
| h9-17:case-01:3 | hidden_cause, with evidence | 36 | 18 | 36 | 1 |
| h9-17:case-01:4 | descendant | 72 | 54 | 72 | 1 |
| h9-17:case-02:0 | all_causes | 288 | 128 | 288 | 2 |
| h9-17:case-02:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-17:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-17:case-02:3 | hidden_cause, with evidence | 486 | 54 | 486 | 2 |
| h9-17:case-02:4 | descendant | 36 | 18 | 36 | 1 |
| h9-17:case-03:0 | all_causes | 36 | 18 | 36 | 1 |
| h9-17:case-03:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-17:case-03:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-17:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-17:case-03:4 | descendant | 36 | 18 | 36 | 1 |
| h9-17:case-04:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-17:case-04:1 | hidden_cause, no other evidence | 18 | 18 | 12 | 1 |
| h9-17:case-04:2 | hidden_cause, with evidence | 36 | 18 | 36 | 1 |
| h9-17:case-04:3 | hidden_cause, with evidence | 36 | 18 | 36 | 1 |
| h9-17:case-04:4 | descendant | 486 | 486 | 288 | 1 |
| h9-17:case-05:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-17:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-17:case-05:2 | hidden_cause, no other evidence | 72 | 54 | 72 | 1 |
| h9-17:case-05:3 | hidden_cause, with evidence | 162 | 162 | 144 | 1 |
| h9-17:case-05:4 | descendant | 162 | 162 | 144 | 1 |
| h9-17:case-06:0 | all_causes | 12 | 8 | 12 | 1 |
| h9-17:case-06:1 | hidden_cause, with evidence | 162 | 162 | 144 | 1 |
| h9-17:case-06:2 | hidden_cause, with evidence | 1,944 | 1,944 | 288 | 2 |
| h9-17:case-06:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-17:case-06:4 | descendant | 72 | 54 | 72 | 1 |
| h9-17:case-07:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-17:case-07:1 | hidden_cause, with evidence | 36 | 18 | 36 | 1 |
| h9-17:case-07:2 | hidden_cause, with evidence | 36 | 32 | 36 | 5 |
| h9-17:case-07:3 | hidden_cause, with evidence | 72 | 54 | 72 | 1 |
| h9-17:case-07:4 | descendant | 486 | 486 | 288 | 1 |
| h9-17:case-08:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-17:case-08:1 | hidden_cause, with evidence | 162 | 162 | 48 | 1 |
| h9-17:case-08:2 | hidden_cause, with evidence | 486 | 324 | 486 | 2 |
| h9-17:case-08:3 | hidden_cause, with evidence | 486 | 54 | 486 | 4 |
| h9-17:case-08:4 | descendant | 486 | 324 | 486 | 3 |
| h9-17:case-09:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-17:case-09:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-17:case-09:2 | hidden_cause, with evidence | 72 | 54 | 72 | 1 |
| h9-17:case-09:3 | hidden_cause, with evidence | 72 | 54 | 72 | 1 |
| h9-17:case-09:4 | descendant | 36 | 12 | 36 | 1 |
| h9-18:case-00:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-18:case-00:1 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-18:case-00:2 | hidden_cause, with evidence | 108 | 108 | 48 | 2 |
| h9-18:case-00:3 | hidden_cause, with evidence | 18 | 18 | 12 | 1 |
| h9-18:case-00:4 | descendant | 128 | 128 | 128 | 0 |
| h9-18:case-01:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-18:case-01:1 | hidden_cause, with evidence | 24 | 18 | 24 | 3 |
| h9-18:case-01:2 | hidden_cause, with evidence | 36 | 36 | 36 | 2 |
| h9-18:case-01:3 | hidden_cause, with evidence | 128 | 128 | 128 | 7 |
| h9-18:case-01:4 | descendant | 96 | 36 | 96 | 4 |
| h9-18:case-02:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-18:case-02:1 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 0 |
| h9-18:case-02:2 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 0 |
| h9-18:case-02:3 | hidden_cause, with evidence | 1,944 | 1,944 | 256 | 10 |
| h9-18:case-02:4 | descendant | 32 | 32 | 32 | 1 |
| h9-18:case-03:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-18:case-03:1 | hidden_cause, with evidence | 18 | 18 | 12 | 1 |
| h9-18:case-03:2 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-18:case-03:3 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-18:case-03:4 | descendant | 108 | 108 | 96 | 4 |
| h9-18:case-04:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-18:case-04:1 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 0 |
| h9-18:case-04:2 | hidden_cause, with evidence | 54 | 54 | 24 | 3 |
| h9-18:case-04:3 | hidden_cause, with evidence | 54 | 54 | 24 | 3 |
| h9-18:case-04:4 | descendant | 16 | 16 | 16 | 3 |
| h9-18:case-05:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-18:case-05:1 | hidden_cause, with evidence | 32 | 32 | 32 | 2 |
| h9-18:case-05:2 | hidden_cause, no other evidence | 128 | 128 | 32 | 1 |
| h9-18:case-05:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-18:case-05:4 | descendant | 32 | 32 | 32 | 0 |
| h9-18:case-06:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-18:case-06:1 | hidden_cause, with evidence | 54 | 54 | 24 | 3 |
| h9-18:case-06:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-18:case-06:3 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-18:case-06:4 | descendant | 54 | 54 | 24 | 3 |
| h9-18:case-07:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-18:case-07:1 | hidden_cause, no other evidence | 48 | 6 | 48 | 3 |
| h9-18:case-07:2 | hidden_cause, with evidence | 256 | 256 | 256 | 2 |
| h9-18:case-07:3 | hidden_cause, with evidence | 162 | 162 | 48 | 3 |
| h9-18:case-07:4 | descendant | 6 | 6 | 6 | 1 |
| h9-18:case-08:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-18:case-08:1 | hidden_cause, no other evidence | 128 | 128 | 32 | 1 |
| h9-18:case-08:2 | hidden_cause, with evidence | 128 | 54 | 128 | 7 |
| h9-18:case-08:3 | hidden_cause, with evidence | 128 | 128 | 128 | 5 |
| h9-18:case-08:4 | descendant | 128 | 128 | 128 | 5 |
| h9-18:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-18:case-09:1 | hidden_cause, no other evidence | 18 | 18 | 12 | 1 |
| h9-18:case-09:2 | hidden_cause, with evidence | 72 | 72 | 64 | 3 |
| h9-18:case-09:3 | hidden_cause, with evidence | 192 | 36 | 192 | 9 |
| h9-18:case-09:4 | descendant | 162 | 162 | 48 | 6 |
| h9-19:case-00:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-19:case-00:1 | hidden_cause, with evidence | 192 | 64 | 192 | 4 |
| h9-19:case-00:2 | hidden_cause, with evidence | 384 | 128 | 384 | 6 |
| h9-19:case-00:3 | hidden_cause, with evidence | 1,944 | 1,944 | 768 | 3 |
| h9-19:case-00:4 | descendant | 1,728 | 64 | 1,728 | 8 |
| h9-19:case-01:0 | all_causes | 16 | 16 | 16 | 2 |
| h9-19:case-01:1 | hidden_cause, with evidence | 3,072 | 512 | 3,072 | 4 |
| h9-19:case-01:2 | hidden_cause, no other evidence | 24 | 16 | 24 | 2 |
| h9-19:case-01:3 | hidden_cause, with evidence | 576 | 192 | 576 | 3 |
| h9-19:case-01:4 | descendant | 16 | 16 | 16 | 3 |
| h9-19:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-19:case-02:1 | hidden_cause, with evidence | 384 | 256 | 384 | 1 |
| h9-19:case-02:2 | hidden_cause, no other evidence | 16 | 8 | 16 | 2 |
| h9-19:case-02:3 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-19:case-02:4 | descendant | 384 | 128 | 384 | 1 |
| h9-19:case-03:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-19:case-03:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-19:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-19:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-03:4 | descendant | 162 | 162 | 96 | 1 |
| h9-19:case-04:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-19:case-04:1 | hidden_cause, no other evidence | 48 | 24 | 48 | 1 |
| h9-19:case-04:2 | hidden_cause, with evidence | 16 | 8 | 16 | 2 |
| h9-19:case-04:3 | hidden_cause, with evidence | 576 | 256 | 576 | 3 |
| h9-19:case-04:4 | descendant | 1,152 | 1,152 | 1,152 | 3 |
| h9-19:case-05:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-19:case-05:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-19:case-05:2 | hidden_cause, with evidence | 96 | 64 | 96 | 1 |
| h9-19:case-05:3 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-19:case-05:4 | descendant | 8,748 | 8,748 | 3,072 | 3 |
| h9-19:case-06:0 | all_causes | 108 | 32 | 108 | 5 |
| h9-19:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-06:2 | hidden_cause, with evidence | 6,912 | 6,912 | 6,912 | 3 |
| h9-19:case-06:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-06:4 | descendant | 17,496 | 17,496 | 3,072 | 3 |
| h9-19:case-07:0 | all_causes | 432 | 12 | 432 | 9 |
| h9-19:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-07:2 | hidden_cause, with evidence | 2,916 | 2,916 | 1,536 | 2 |
| h9-19:case-07:3 | hidden_cause, with evidence | 1,152 | 1,152 | 1,152 | 3 |
| h9-19:case-07:4 | descendant | 54 | 54 | 48 | 1 |
| h9-19:case-08:0 | all_causes | 16 | 16 | 16 | 2 |
| h9-19:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-08:3 | hidden_cause, with evidence | 8,748 | 8,748 | 3,072 | 2 |
| h9-19:case-08:4 | descendant | 17,496 | 17,496 | 3,072 | 3 |
| h9-19:case-09:0 | all_causes | 16 | 16 | 16 | 2 |
| h9-19:case-09:1 | hidden_cause, with evidence | 192 | 108 | 192 | 1 |
| h9-19:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-19:case-09:3 | hidden_cause, with evidence | 72 | 36 | 72 | 1 |
| h9-19:case-09:4 | descendant | 147,456 | 65,536 | 147,456 | 3 |
| h9-20:case-00:0 | all_causes | 512 | 512 | 48 | 2 |
| h9-20:case-00:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-20:case-00:2 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-20:case-00:3 | hidden_cause, with evidence | 3,072 | 2,048 | 3,072 | 2 |
| h9-20:case-00:4 | descendant | 1,024 | 1,024 | 64 | 2 |
| h9-20:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-20:case-01:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-20:case-01:2 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-20:case-01:3 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 2 |
| h9-20:case-01:4 | descendant | 8,192 | 8,192 | 8,192 | 0 |
| h9-20:case-02:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-20:case-02:1 | hidden_cause, with evidence | 131,072 | 131,072 | 131,072 | 0 |
| h9-20:case-02:2 | hidden_cause, with evidence | 262,144 | 262,144 | 262,144 | 0 |
| h9-20:case-02:3 | hidden_cause, with evidence | 131,072 | 131,072 | 131,072 | 0 |
| h9-20:case-02:4 | descendant | 512 | 512 | 96 | 2 |
| h9-20:case-03:0 | all_causes | 486 | 486 | 96 | 1 |
| h9-20:case-03:1 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 2 |
| h9-20:case-03:2 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-20:case-03:3 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 0 |
| h9-20:case-03:4 | descendant | 2,048 | 2,048 | 192 | 2 |
| h9-20:case-04:0 | all_causes | 128 | 128 | 36 | 2 |
| h9-20:case-04:1 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-20:case-04:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-20:case-04:3 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-20:case-04:4 | descendant | 16,384 | 16,384 | 16,384 | 0 |
| h9-20:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-20:case-05:1 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 2 |
| h9-20:case-05:2 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 2 |
| h9-20:case-05:3 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-20:case-05:4 | descendant | 128 | 128 | 48 | 2 |
| h9-20:case-06:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-20:case-06:1 | hidden_cause, with evidence | 131,072 | 131,072 | 131,072 | 2 |
| h9-20:case-06:2 | hidden_cause, with evidence | 262,144 | 262,144 | 262,144 | 0 |
| h9-20:case-06:3 | hidden_cause, with evidence | 262,144 | 262,144 | 262,144 | 0 |
| h9-20:case-06:4 | descendant | 24 | 24 | 24 | 1 |
| h9-20:case-07:0 | all_causes | 2,048 | 2,048 | 2,048 | 0 |
| h9-20:case-07:1 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 2 |
| h9-20:case-07:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-20:case-07:3 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 0 |
| h9-20:case-07:4 | descendant | 2,048 | 2,048 | 2,048 | 0 |
| h9-20:case-08:0 | all_causes | 54 | 54 | 24 | 1 |
| h9-20:case-08:1 | hidden_cause, with evidence | 64 | 64 | 64 | 2 |
| h9-20:case-08:2 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-20:case-08:3 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 2 |
| h9-20:case-08:4 | descendant | 64 | 64 | 64 | 2 |
| h9-20:case-09:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-20:case-09:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-20:case-09:2 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-20:case-09:3 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-20:case-09:4 | descendant | 8,192 | 8,192 | 8,192 | 0 |

## Engine used

- core: `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/core/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest 3da446e65476738306cbbc6d2c3f67e2baf4f04e8801c71630f5c662087d5b87); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/mebn/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest 6be0104fe9d0f8cf5c6c7fbc803cf5dee480b0105bd0281d049ad83255d90bb9); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/learning/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest d78c54f0dfd97b8361c79379989a994709d4070e5e0427dc913a7e3aa1b0650e)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

Largest number of states of any attribute in these worlds: 4 (h9-01:A0); the limit is 10 (R29).
