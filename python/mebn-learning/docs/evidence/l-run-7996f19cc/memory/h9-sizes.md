# H9 largest clique per query, triangulated before inference

Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. 1000 queries; 1000 sized, 0 could not be built or sized (an error row has the reason).

| limit L (cells) | queries with a largest clique above L | share |
|---|---|---|
| 1,048,576 | 0 | 0.0% |
| 10,000,000 | 0 | 0.0% |
| 100,000,000 | 0 | 0.0% |
| 1,000,000,000 | 0 | 0.0% |

Largest of all: 262,144 cells.

| query | kind | largest clique (cells) | hub counts in the SSBN |
|---|---|---|---|
| h9-01:case-00:0 | all_causes | 48 | 0 |
| h9-01:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-01:case-00:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-01:case-00:3 | hidden_cause, with evidence | 24 | 1 |
| h9-01:case-00:4 | descendant | 96 | 2 |
| h9-01:case-01:0 | all_causes | 48 | 0 |
| h9-01:case-01:1 | hidden_cause, with evidence | 24 | 3 |
| h9-01:case-01:2 | hidden_cause, with evidence | 12 | 1 |
| h9-01:case-01:3 | hidden_cause, with evidence | 96 | 2 |
| h9-01:case-01:4 | descendant | 96 | 2 |
| h9-01:case-02:0 | all_causes | 12 | 1 |
| h9-01:case-02:1 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-02:2 | hidden_cause, with evidence | 48 | 0 |
| h9-01:case-02:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-01:case-02:4 | descendant | 12 | 1 |
| h9-01:case-03:0 | all_causes | 48 | 0 |
| h9-01:case-03:1 | hidden_cause, with evidence | 192 | 1 |
| h9-01:case-03:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-01:case-03:3 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-03:4 | descendant | 192 | 4 |
| h9-01:case-04:0 | all_causes | 48 | 1 |
| h9-01:case-04:1 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-04:2 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-04:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-01:case-04:4 | descendant | 24 | 1 |
| h9-01:case-05:0 | all_causes | 4 | 0 |
| h9-01:case-05:1 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-05:2 | hidden_cause, with evidence | 24 | 1 |
| h9-01:case-05:3 | hidden_cause, with evidence | 96 | 3 |
| h9-01:case-05:4 | descendant | 24 | 1 |
| h9-01:case-06:0 | all_causes | 48 | 0 |
| h9-01:case-06:1 | hidden_cause, with evidence | 48 | 0 |
| h9-01:case-06:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-01:case-06:3 | hidden_cause, with evidence | 192 | 2 |
| h9-01:case-06:4 | descendant | 192 | 2 |
| h9-01:case-07:0 | all_causes | 48 | 1 |
| h9-01:case-07:1 | hidden_cause, with evidence | 24 | 1 |
| h9-01:case-07:2 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-07:3 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-07:4 | descendant | 96 | 1 |
| h9-01:case-08:0 | all_causes | 48 | 1 |
| h9-01:case-08:1 | hidden_cause, with evidence | 24 | 1 |
| h9-01:case-08:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-01:case-08:3 | hidden_cause, with evidence | 24 | 1 |
| h9-01:case-08:4 | descendant | 48 | 0 |
| h9-01:case-09:0 | all_causes | 48 | 1 |
| h9-01:case-09:1 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-09:2 | hidden_cause, no other evidence | 48 | 0 |
| h9-01:case-09:3 | hidden_cause, with evidence | 48 | 0 |
| h9-01:case-09:4 | descendant | 48 | 0 |
| h9-02:case-00:0 | all_causes | 8 | 0 |
| h9-02:case-00:1 | hidden_cause, no other evidence | 12 | 2 |
| h9-02:case-00:2 | hidden_cause, with evidence | 12 | 1 |
| h9-02:case-00:3 | hidden_cause, with evidence | 12 | 1 |
| h9-02:case-00:4 | descendant | 12 | 2 |
| h9-02:case-01:0 | all_causes | 8 | 2 |
| h9-02:case-01:1 | hidden_cause, no other evidence | 36 | 0 |
| h9-02:case-01:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-02:case-01:3 | hidden_cause, with evidence | 12 | 0 |
| h9-02:case-01:4 | descendant | 8 | 2 |
| h9-02:case-02:0 | all_causes | 12 | 0 |
| h9-02:case-02:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-02:case-02:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-02:case-02:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-02:case-02:4 | descendant | 24 | 2 |
| h9-02:case-03:0 | all_causes | 12 | 2 |
| h9-02:case-03:1 | hidden_cause, with evidence | 36 | 0 |
| h9-02:case-03:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-02:case-03:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-02:case-03:4 | descendant | 12 | 1 |
| h9-02:case-04:0 | all_causes | 12 | 0 |
| h9-02:case-04:1 | hidden_cause, with evidence | 36 | 0 |
| h9-02:case-04:2 | hidden_cause, with evidence | 12 | 2 |
| h9-02:case-04:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-02:case-04:4 | descendant | 12 | 1 |
| h9-02:case-05:0 | all_causes | 36 | 0 |
| h9-02:case-05:1 | hidden_cause, with evidence | 48 | 2 |
| h9-02:case-05:2 | hidden_cause, no other evidence | 36 | 0 |
| h9-02:case-05:3 | hidden_cause, with evidence | 48 | 1 |
| h9-02:case-05:4 | descendant | 48 | 2 |
| h9-02:case-06:0 | all_causes | 36 | 0 |
| h9-02:case-06:1 | hidden_cause, no other evidence | 8 | 2 |
| h9-02:case-06:2 | hidden_cause, with evidence | 24 | 2 |
| h9-02:case-06:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-02:case-06:4 | descendant | 24 | 1 |
| h9-02:case-07:0 | all_causes | 12 | 0 |
| h9-02:case-07:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-02:case-07:2 | hidden_cause, with evidence | 36 | 0 |
| h9-02:case-07:3 | hidden_cause, with evidence | 36 | 0 |
| h9-02:case-07:4 | descendant | 24 | 2 |
| h9-02:case-08:0 | all_causes | 8 | 0 |
| h9-02:case-08:1 | hidden_cause, with evidence | 12 | 2 |
| h9-02:case-08:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-02:case-08:3 | hidden_cause, with evidence | 36 | 0 |
| h9-02:case-08:4 | descendant | 12 | 2 |
| h9-02:case-09:0 | all_causes | 8 | 0 |
| h9-02:case-09:1 | hidden_cause, with evidence | 12 | 2 |
| h9-02:case-09:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-02:case-09:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-02:case-09:4 | descendant | 12 | 2 |
| h9-03:case-00:0 | all_causes | 8 | 0 |
| h9-03:case-00:1 | hidden_cause, with evidence | 144 | 3 |
| h9-03:case-00:2 | hidden_cause, with evidence | 768 | 1 |
| h9-03:case-00:3 | hidden_cause, with evidence | 768 | 3 |
| h9-03:case-00:4 | descendant | 8 | 0 |
| h9-03:case-01:0 | all_causes | 48 | 1 |
| h9-03:case-01:1 | hidden_cause, with evidence | 384 | 3 |
| h9-03:case-01:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-03:case-01:3 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-01:4 | descendant | 384 | 3 |
| h9-03:case-02:0 | all_causes | 12 | 0 |
| h9-03:case-02:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-03:case-02:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-03:case-02:3 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-02:4 | descendant | 384 | 3 |
| h9-03:case-03:0 | all_causes | 6 | 0 |
| h9-03:case-03:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-03:case-03:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-03:case-03:3 | hidden_cause, with evidence | 768 | 4 |
| h9-03:case-03:4 | descendant | 768 | 1 |
| h9-03:case-04:0 | all_causes | 12 | 0 |
| h9-03:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-03:case-04:2 | hidden_cause, with evidence | 768 | 3 |
| h9-03:case-04:3 | hidden_cause, with evidence | 768 | 4 |
| h9-03:case-04:4 | descendant | 12 | 0 |
| h9-03:case-05:0 | all_causes | 36 | 2 |
| h9-03:case-05:1 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-05:2 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-05:3 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-05:4 | descendant | 8 | 0 |
| h9-03:case-06:0 | all_causes | 12 | 0 |
| h9-03:case-06:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-03:case-06:2 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-06:3 | hidden_cause, with evidence | 96 | 3 |
| h9-03:case-06:4 | descendant | 12 | 0 |
| h9-03:case-07:0 | all_causes | 768 | 1 |
| h9-03:case-07:1 | hidden_cause, with evidence | 768 | 3 |
| h9-03:case-07:2 | hidden_cause, with evidence | 12 | 0 |
| h9-03:case-07:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-03:case-07:4 | descendant | 768 | 3 |
| h9-03:case-08:0 | all_causes | 24 | 1 |
| h9-03:case-08:1 | hidden_cause, with evidence | 768 | 3 |
| h9-03:case-08:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-03:case-08:3 | hidden_cause, with evidence | 768 | 4 |
| h9-03:case-08:4 | descendant | 768 | 3 |
| h9-03:case-09:0 | all_causes | 768 | 1 |
| h9-03:case-09:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-03:case-09:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-03:case-09:3 | hidden_cause, with evidence | 24 | 0 |
| h9-03:case-09:4 | descendant | 768 | 3 |
| h9-04:case-00:0 | all_causes | 9 | 0 |
| h9-04:case-00:1 | hidden_cause, with evidence | 192 | 1 |
| h9-04:case-00:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-04:case-00:3 | hidden_cause, with evidence | 48 | 1 |
| h9-04:case-00:4 | descendant | 6 | 0 |
| h9-04:case-01:0 | all_causes | 6 | 0 |
| h9-04:case-01:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-01:2 | hidden_cause, with evidence | 12 | 0 |
| h9-04:case-01:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-04:case-01:4 | descendant | 768 | 1 |
| h9-04:case-02:0 | all_causes | 6 | 0 |
| h9-04:case-02:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-02:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-02:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-02:4 | descendant | 24 | 1 |
| h9-04:case-03:0 | all_causes | 24 | 1 |
| h9-04:case-03:1 | hidden_cause, with evidence | 18 | 0 |
| h9-04:case-03:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-03:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-03:4 | descendant | 24 | 1 |
| h9-04:case-04:0 | all_causes | 6 | 0 |
| h9-04:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-04:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-04:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-04:4 | descendant | 324 | 0 |
| h9-04:case-05:0 | all_causes | 6 | 0 |
| h9-04:case-05:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-05:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-05:3 | hidden_cause, with evidence | 24 | 1 |
| h9-04:case-05:4 | descendant | 48 | 1 |
| h9-04:case-06:0 | all_causes | 9 | 0 |
| h9-04:case-06:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-06:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-06:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-06:4 | descendant | 48 | 1 |
| h9-04:case-07:0 | all_causes | 18 | 0 |
| h9-04:case-07:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-07:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-07:3 | hidden_cause, with evidence | 96 | 1 |
| h9-04:case-07:4 | descendant | 8 | 0 |
| h9-04:case-08:0 | all_causes | 12 | 0 |
| h9-04:case-08:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-08:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-04:case-08:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-08:4 | descendant | 24 | 1 |
| h9-04:case-09:0 | all_causes | 6 | 0 |
| h9-04:case-09:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-09:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-04:case-09:3 | hidden_cause, with evidence | 54 | 0 |
| h9-04:case-09:4 | descendant | 8 | 0 |
| h9-05:case-00:0 | all_causes | 12 | 1 |
| h9-05:case-00:1 | hidden_cause, with evidence | 256 | 8 |
| h9-05:case-00:2 | hidden_cause, with evidence | 13,122 | 1 |
| h9-05:case-00:3 | hidden_cause, with evidence | 48 | 4 |
| h9-05:case-00:4 | descendant | 24 | 2 |
| h9-05:case-01:0 | all_causes | 6 | 0 |
| h9-05:case-01:1 | hidden_cause, with evidence | 18 | 0 |
| h9-05:case-01:2 | hidden_cause, with evidence | 48 | 1 |
| h9-05:case-01:3 | hidden_cause, with evidence | 64 | 0 |
| h9-05:case-01:4 | descendant | 54 | 0 |
| h9-05:case-02:0 | all_causes | 24 | 0 |
| h9-05:case-02:1 | hidden_cause, with evidence | 24 | 2 |
| h9-05:case-02:2 | hidden_cause, with evidence | 32 | 0 |
| h9-05:case-02:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-05:case-02:4 | descendant | 24 | 1 |
| h9-05:case-03:0 | all_causes | 6 | 0 |
| h9-05:case-03:1 | hidden_cause, with evidence | 13,122 | 1 |
| h9-05:case-03:2 | hidden_cause, with evidence | 24 | 1 |
| h9-05:case-03:3 | hidden_cause, with evidence | 36 | 2 |
| h9-05:case-03:4 | descendant | 24 | 0 |
| h9-05:case-04:0 | all_causes | 6 | 0 |
| h9-05:case-04:1 | hidden_cause, with evidence | 4,374 | 2 |
| h9-05:case-04:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-05:case-04:3 | hidden_cause, with evidence | 162 | 1 |
| h9-05:case-04:4 | descendant | 4,374 | 2 |
| h9-05:case-05:0 | all_causes | 24 | 0 |
| h9-05:case-05:1 | hidden_cause, with evidence | 128 | 0 |
| h9-05:case-05:2 | hidden_cause, with evidence | 1,458 | 1 |
| h9-05:case-05:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-05:case-05:4 | descendant | 12 | 3 |
| h9-05:case-06:0 | all_causes | 6 | 0 |
| h9-05:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-05:case-06:2 | hidden_cause, with evidence | 162 | 2 |
| h9-05:case-06:3 | hidden_cause, with evidence | 486 | 1 |
| h9-05:case-06:4 | descendant | 16 | 2 |
| h9-05:case-07:0 | all_causes | 24 | 1 |
| h9-05:case-07:1 | hidden_cause, with evidence | 24 | 1 |
| h9-05:case-07:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-05:case-07:3 | hidden_cause, with evidence | 256 | 0 |
| h9-05:case-07:4 | descendant | 108 | 2 |
| h9-05:case-08:0 | all_causes | 24 | 1 |
| h9-05:case-08:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-05:case-08:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-05:case-08:3 | hidden_cause, with evidence | 1,458 | 0 |
| h9-05:case-08:4 | descendant | 24 | 1 |
| h9-05:case-09:0 | all_causes | 24 | 0 |
| h9-05:case-09:1 | hidden_cause, with evidence | 24 | 1 |
| h9-05:case-09:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-05:case-09:3 | hidden_cause, no other evidence | 48 | 4 |
| h9-05:case-09:4 | descendant | 1,458 | 1 |
| h9-06:case-00:0 | all_causes | 16 | 0 |
| h9-06:case-00:1 | hidden_cause, with evidence | 32 | 0 |
| h9-06:case-00:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-06:case-00:3 | hidden_cause, with evidence | 131,072 | 0 |
| h9-06:case-00:4 | descendant | 16 | 1 |
| h9-06:case-01:0 | all_causes | 4 | 0 |
| h9-06:case-01:1 | hidden_cause, with evidence | 32 | 1 |
| h9-06:case-01:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-06:case-01:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-01:4 | descendant | 8 | 0 |
| h9-06:case-02:0 | all_causes | 8 | 0 |
| h9-06:case-02:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-06:case-02:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-02:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-06:case-02:4 | descendant | 192 | 1 |
| h9-06:case-03:0 | all_causes | 8 | 0 |
| h9-06:case-03:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-03:2 | hidden_cause, with evidence | 12 | 1 |
| h9-06:case-03:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-03:4 | descendant | 512 | 1 |
| h9-06:case-04:0 | all_causes | 131,072 | 0 |
| h9-06:case-04:1 | hidden_cause, with evidence | 12 | 1 |
| h9-06:case-04:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-04:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-06:case-04:4 | descendant | 384 | 1 |
| h9-06:case-05:0 | all_causes | 48 | 1 |
| h9-06:case-05:1 | hidden_cause, with evidence | 32 | 1 |
| h9-06:case-05:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-05:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-05:4 | descendant | 12 | 1 |
| h9-06:case-06:0 | all_causes | 192 | 1 |
| h9-06:case-06:1 | hidden_cause, with evidence | 32 | 1 |
| h9-06:case-06:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-06:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-06:4 | descendant | 8 | 0 |
| h9-06:case-07:0 | all_causes | 12 | 1 |
| h9-06:case-07:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-07:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-06:case-07:3 | hidden_cause, with evidence | 64 | 1 |
| h9-06:case-07:4 | descendant | 32 | 1 |
| h9-06:case-08:0 | all_causes | 16 | 0 |
| h9-06:case-08:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-08:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-08:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-08:4 | descendant | 12 | 1 |
| h9-06:case-09:0 | all_causes | 16 | 0 |
| h9-06:case-09:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-09:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-06:case-09:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-06:case-09:4 | descendant | 64 | 1 |
| h9-07:case-00:0 | all_causes | 16 | 1 |
| h9-07:case-00:1 | hidden_cause, with evidence | 96 | 1 |
| h9-07:case-00:2 | hidden_cause, with evidence | 192 | 4 |
| h9-07:case-00:3 | hidden_cause, with evidence | 2,048 | 2 |
| h9-07:case-00:4 | descendant | 48 | 1 |
| h9-07:case-01:0 | all_causes | 8 | 0 |
| h9-07:case-01:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-07:case-01:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-07:case-01:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-07:case-01:4 | descendant | 8 | 0 |
| h9-07:case-02:0 | all_causes | 24 | 1 |
| h9-07:case-02:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-07:case-02:2 | hidden_cause, with evidence | 96 | 1 |
| h9-07:case-02:3 | hidden_cause, with evidence | 192 | 4 |
| h9-07:case-02:4 | descendant | 24 | 1 |
| h9-07:case-03:0 | all_causes | 8 | 0 |
| h9-07:case-03:1 | hidden_cause, with evidence | 768 | 1 |
| h9-07:case-03:2 | hidden_cause, with evidence | 768 | 3 |
| h9-07:case-03:3 | hidden_cause, with evidence | 96 | 1 |
| h9-07:case-03:4 | descendant | 96 | 1 |
| h9-07:case-04:0 | all_causes | 48 | 1 |
| h9-07:case-04:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-07:case-04:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-07:case-04:3 | hidden_cause, no other evidence | 384 | 2 |
| h9-07:case-04:4 | descendant | 8 | 0 |
| h9-07:case-05:0 | all_causes | 48 | 1 |
| h9-07:case-05:1 | hidden_cause, with evidence | 384 | 1 |
| h9-07:case-05:2 | hidden_cause, with evidence | 8 | 0 |
| h9-07:case-05:3 | hidden_cause, with evidence | 384 | 4 |
| h9-07:case-05:4 | descendant | 96 | 1 |
| h9-07:case-06:0 | all_causes | 24 | 1 |
| h9-07:case-06:1 | hidden_cause, with evidence | 192 | 1 |
| h9-07:case-06:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-07:case-06:3 | hidden_cause, with evidence | 192 | 2 |
| h9-07:case-06:4 | descendant | 96 | 1 |
| h9-07:case-07:0 | all_causes | 48 | 1 |
| h9-07:case-07:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-07:case-07:2 | hidden_cause, with evidence | 768 | 1 |
| h9-07:case-07:3 | hidden_cause, with evidence | 768 | 3 |
| h9-07:case-07:4 | descendant | 768 | 1 |
| h9-07:case-08:0 | all_causes | 4 | 0 |
| h9-07:case-08:1 | hidden_cause, with evidence | 24 | 1 |
| h9-07:case-08:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-07:case-08:3 | hidden_cause, with evidence | 384 | 1 |
| h9-07:case-08:4 | descendant | 384 | 1 |
| h9-07:case-09:0 | all_causes | 8 | 0 |
| h9-07:case-09:1 | hidden_cause, with evidence | 192 | 3 |
| h9-07:case-09:2 | hidden_cause, with evidence | 192 | 3 |
| h9-07:case-09:3 | hidden_cause, with evidence | 192 | 3 |
| h9-07:case-09:4 | descendant | 192 | 1 |
| h9-08:case-00:0 | all_causes | 32 | 0 |
| h9-08:case-00:1 | hidden_cause, no other evidence | 32 | 0 |
| h9-08:case-00:2 | hidden_cause, with evidence | 64 | 1 |
| h9-08:case-00:3 | hidden_cause, no other evidence | 18 | 1 |
| h9-08:case-00:4 | descendant | 32 | 0 |
| h9-08:case-01:0 | all_causes | 48 | 1 |
| h9-08:case-01:1 | hidden_cause, no other evidence | 108 | 2 |
| h9-08:case-01:2 | hidden_cause, with evidence | 32 | 0 |
| h9-08:case-01:3 | hidden_cause, no other evidence | 288 | 2 |
| h9-08:case-01:4 | descendant | 24 | 0 |
| h9-08:case-02:0 | all_causes | 18 | 1 |
| h9-08:case-02:1 | hidden_cause, with evidence | 162 | 0 |
| h9-08:case-02:2 | hidden_cause, with evidence | 96 | 2 |
| h9-08:case-02:3 | hidden_cause, with evidence | 48 | 1 |
| h9-08:case-02:4 | descendant | 32 | 0 |
| h9-08:case-03:0 | all_causes | 6 | 0 |
| h9-08:case-03:1 | hidden_cause, with evidence | 32 | 0 |
| h9-08:case-03:2 | hidden_cause, no other evidence | 32 | 0 |
| h9-08:case-03:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-08:case-03:4 | descendant | 32 | 0 |
| h9-08:case-04:0 | all_causes | 12 | 1 |
| h9-08:case-04:1 | hidden_cause, with evidence | 36 | 2 |
| h9-08:case-04:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-08:case-04:3 | hidden_cause, with evidence | 36 | 2 |
| h9-08:case-04:4 | descendant | 32 | 0 |
| h9-08:case-05:0 | all_causes | 6 | 0 |
| h9-08:case-05:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-08:case-05:2 | hidden_cause, with evidence | 288 | 2 |
| h9-08:case-05:3 | hidden_cause, with evidence | 32 | 0 |
| h9-08:case-05:4 | descendant | 32 | 0 |
| h9-08:case-06:0 | all_causes | 8 | 0 |
| h9-08:case-06:1 | hidden_cause, with evidence | 12 | 1 |
| h9-08:case-06:2 | hidden_cause, with evidence | 12 | 1 |
| h9-08:case-06:3 | hidden_cause, with evidence | 54 | 0 |
| h9-08:case-06:4 | descendant | 32 | 1 |
| h9-08:case-07:0 | all_causes | 32 | 0 |
| h9-08:case-07:1 | hidden_cause, no other evidence | 96 | 2 |
| h9-08:case-07:2 | hidden_cause, with evidence | 48 | 1 |
| h9-08:case-07:3 | hidden_cause, with evidence | 64 | 1 |
| h9-08:case-07:4 | descendant | 12 | 1 |
| h9-08:case-08:0 | all_causes | 6 | 0 |
| h9-08:case-08:1 | hidden_cause, no other evidence | 32 | 0 |
| h9-08:case-08:2 | hidden_cause, no other evidence | 24 | 0 |
| h9-08:case-08:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-08:case-08:4 | descendant | 36 | 1 |
| h9-08:case-09:0 | all_causes | 32 | 0 |
| h9-08:case-09:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-08:case-09:2 | hidden_cause, no other evidence | 32 | 0 |
| h9-08:case-09:3 | hidden_cause, with evidence | 64 | 2 |
| h9-08:case-09:4 | descendant | 32 | 0 |
| h9-09:case-00:0 | all_causes | 192 | 1 |
| h9-09:case-00:1 | hidden_cause, with evidence | 24 | 3 |
| h9-09:case-00:2 | hidden_cause, with evidence | 384 | 4 |
| h9-09:case-00:3 | hidden_cause, with evidence | 16 | 1 |
| h9-09:case-00:4 | descendant | 384 | 3 |
| h9-09:case-01:0 | all_causes | 384 | 4 |
| h9-09:case-01:1 | hidden_cause, with evidence | 24 | 3 |
| h9-09:case-01:2 | hidden_cause, with evidence | 24 | 1 |
| h9-09:case-01:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-09:case-01:4 | descendant | 96 | 3 |
| h9-09:case-02:0 | all_causes | 1,536 | 8 |
| h9-09:case-02:1 | hidden_cause, no other evidence | 16 | 1 |
| h9-09:case-02:2 | hidden_cause, no other evidence | 16 | 1 |
| h9-09:case-02:3 | hidden_cause, with evidence | 6,144 | 4 |
| h9-09:case-02:4 | descendant | 192 | 3 |
| h9-09:case-03:0 | all_causes | 384 | 4 |
| h9-09:case-03:1 | hidden_cause, no other evidence | 16 | 1 |
| h9-09:case-03:2 | hidden_cause, with evidence | 384 | 3 |
| h9-09:case-03:3 | hidden_cause, with evidence | 16 | 1 |
| h9-09:case-03:4 | descendant | 384 | 4 |
| h9-09:case-04:0 | all_causes | 48 | 1 |
| h9-09:case-04:1 | hidden_cause, no other evidence | 16 | 1 |
| h9-09:case-04:2 | hidden_cause, with evidence | 24 | 1 |
| h9-09:case-04:3 | hidden_cause, with evidence | 96 | 3 |
| h9-09:case-04:4 | descendant | 32 | 3 |
| h9-09:case-05:0 | all_causes | 16 | 0 |
| h9-09:case-05:1 | hidden_cause, with evidence | 24 | 3 |
| h9-09:case-05:2 | hidden_cause, with evidence | 1,152 | 3 |
| h9-09:case-05:3 | hidden_cause, with evidence | 24 | 4 |
| h9-09:case-05:4 | descendant | 24 | 2 |
| h9-09:case-06:0 | all_causes | 24 | 1 |
| h9-09:case-06:1 | hidden_cause, with evidence | 16 | 0 |
| h9-09:case-06:2 | hidden_cause, with evidence | 24 | 3 |
| h9-09:case-06:3 | hidden_cause, with evidence | 24 | 1 |
| h9-09:case-06:4 | descendant | 24 | 1 |
| h9-09:case-07:0 | all_causes | 576 | 5 |
| h9-09:case-07:1 | hidden_cause, with evidence | 48 | 3 |
| h9-09:case-07:2 | hidden_cause, with evidence | 96 | 3 |
| h9-09:case-07:3 | hidden_cause, with evidence | 48 | 3 |
| h9-09:case-07:4 | descendant | 576 | 4 |
| h9-09:case-08:0 | all_causes | 12 | 2 |
| h9-09:case-08:1 | hidden_cause, with evidence | 48 | 3 |
| h9-09:case-08:2 | hidden_cause, no other evidence | 24 | 2 |
| h9-09:case-08:3 | hidden_cause, with evidence | 24 | 1 |
| h9-09:case-08:4 | descendant | 12 | 2 |
| h9-09:case-09:0 | all_causes | 16 | 1 |
| h9-09:case-09:1 | hidden_cause, with evidence | 32 | 3 |
| h9-09:case-09:2 | hidden_cause, with evidence | 24 | 4 |
| h9-09:case-09:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-09:case-09:4 | descendant | 16 | 1 |
| h9-10:case-00:0 | all_causes | 12 | 0 |
| h9-10:case-00:1 | hidden_cause, with evidence | 128 | 0 |
| h9-10:case-00:2 | hidden_cause, with evidence | 72 | 1 |
| h9-10:case-00:3 | hidden_cause, with evidence | 12 | 1 |
| h9-10:case-00:4 | descendant | 2,048 | 0 |
| h9-10:case-01:0 | all_causes | 12 | 0 |
| h9-10:case-01:1 | hidden_cause, with evidence | 162 | 0 |
| h9-10:case-01:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-01:3 | hidden_cause, with evidence | 162 | 0 |
| h9-10:case-01:4 | descendant | 12 | 1 |
| h9-10:case-02:0 | all_causes | 12 | 0 |
| h9-10:case-02:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-02:2 | hidden_cause, with evidence | 131,072 | 0 |
| h9-10:case-02:3 | hidden_cause, no other evidence | 1,458 | 0 |
| h9-10:case-02:4 | descendant | 131,072 | 0 |
| h9-10:case-03:0 | all_causes | 12 | 0 |
| h9-10:case-03:1 | hidden_cause, with evidence | 12 | 1 |
| h9-10:case-03:2 | hidden_cause, with evidence | 72 | 1 |
| h9-10:case-03:3 | hidden_cause, with evidence | 24 | 1 |
| h9-10:case-03:4 | descendant | 12,288 | 0 |
| h9-10:case-04:0 | all_causes | 12 | 0 |
| h9-10:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-04:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-04:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-04:4 | descendant | 8,192 | 0 |
| h9-10:case-05:0 | all_causes | 12 | 0 |
| h9-10:case-05:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-05:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-05:3 | hidden_cause, with evidence | 12 | 1 |
| h9-10:case-05:4 | descendant | 3,072 | 0 |
| h9-10:case-06:0 | all_causes | 12 | 0 |
| h9-10:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-10:case-06:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-06:3 | hidden_cause, with evidence | 486 | 0 |
| h9-10:case-06:4 | descendant | 48 | 1 |
| h9-10:case-07:0 | all_causes | 12 | 1 |
| h9-10:case-07:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-07:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-07:3 | hidden_cause, with evidence | 8,192 | 0 |
| h9-10:case-07:4 | descendant | 12 | 0 |
| h9-10:case-08:0 | all_causes | 36 | 0 |
| h9-10:case-08:1 | hidden_cause, with evidence | 8,192 | 0 |
| h9-10:case-08:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-08:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-08:4 | descendant | 8,192 | 0 |
| h9-10:case-09:0 | all_causes | 48 | 1 |
| h9-10:case-09:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-10:case-09:2 | hidden_cause, with evidence | 54 | 1 |
| h9-10:case-09:3 | hidden_cause, with evidence | 192 | 0 |
| h9-10:case-09:4 | descendant | 486 | 1 |
| h9-11:case-00:0 | all_causes | 24 | 2 |
| h9-11:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-11:case-00:2 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-00:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-00:4 | descendant | 768 | 1 |
| h9-11:case-01:0 | all_causes | 384 | 2 |
| h9-11:case-01:1 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-01:2 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-01:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-01:4 | descendant | 24 | 1 |
| h9-11:case-02:0 | all_causes | 16 | 1 |
| h9-11:case-02:1 | hidden_cause, with evidence | 32 | 0 |
| h9-11:case-02:2 | hidden_cause, with evidence | 768 | 5 |
| h9-11:case-02:3 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-02:4 | descendant | 768 | 1 |
| h9-11:case-03:0 | all_causes | 48 | 1 |
| h9-11:case-03:1 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-03:2 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-03:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-03:4 | descendant | 768 | 1 |
| h9-11:case-04:0 | all_causes | 768 | 1 |
| h9-11:case-04:1 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-04:2 | hidden_cause, no other evidence | 128 | 0 |
| h9-11:case-04:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-04:4 | descendant | 768 | 4 |
| h9-11:case-05:0 | all_causes | 768 | 1 |
| h9-11:case-05:1 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-05:2 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-05:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-05:4 | descendant | 768 | 1 |
| h9-11:case-06:0 | all_causes | 48 | 2 |
| h9-11:case-06:1 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-06:2 | hidden_cause, with evidence | 768 | 3 |
| h9-11:case-06:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-06:4 | descendant | 768 | 1 |
| h9-11:case-07:0 | all_causes | 48 | 2 |
| h9-11:case-07:1 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-07:2 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-07:3 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-07:4 | descendant | 768 | 3 |
| h9-11:case-08:0 | all_causes | 768 | 1 |
| h9-11:case-08:1 | hidden_cause, with evidence | 128 | 0 |
| h9-11:case-08:2 | hidden_cause, with evidence | 768 | 4 |
| h9-11:case-08:3 | hidden_cause, with evidence | 768 | 3 |
| h9-11:case-08:4 | descendant | 16 | 1 |
| h9-11:case-09:0 | all_causes | 48 | 2 |
| h9-11:case-09:1 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-09:2 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-09:3 | hidden_cause, with evidence | 768 | 1 |
| h9-11:case-09:4 | descendant | 768 | 4 |
| h9-12:case-00:0 | all_causes | 768 | 1 |
| h9-12:case-00:1 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-00:2 | hidden_cause, with evidence | 768 | 3 |
| h9-12:case-00:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-12:case-00:4 | descendant | 768 | 2 |
| h9-12:case-01:0 | all_causes | 768 | 1 |
| h9-12:case-01:1 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-01:2 | hidden_cause, with evidence | 768 | 3 |
| h9-12:case-01:3 | hidden_cause, with evidence | 16 | 0 |
| h9-12:case-01:4 | descendant | 768 | 1 |
| h9-12:case-02:0 | all_causes | 16 | 0 |
| h9-12:case-02:1 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-02:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-12:case-02:3 | hidden_cause, with evidence | 768 | 3 |
| h9-12:case-02:4 | descendant | 96 | 1 |
| h9-12:case-03:0 | all_causes | 12 | 1 |
| h9-12:case-03:1 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-03:2 | hidden_cause, with evidence | 96 | 1 |
| h9-12:case-03:3 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-03:4 | descendant | 768 | 1 |
| h9-12:case-04:0 | all_causes | 768 | 1 |
| h9-12:case-04:1 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-04:2 | hidden_cause, with evidence | 768 | 3 |
| h9-12:case-04:3 | hidden_cause, with evidence | 48 | 1 |
| h9-12:case-04:4 | descendant | 768 | 2 |
| h9-12:case-05:0 | all_causes | 768 | 1 |
| h9-12:case-05:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-12:case-05:2 | hidden_cause, with evidence | 24 | 1 |
| h9-12:case-05:3 | hidden_cause, with evidence | 96 | 1 |
| h9-12:case-05:4 | descendant | 96 | 1 |
| h9-12:case-06:0 | all_causes | 48 | 1 |
| h9-12:case-06:1 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-06:2 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-06:3 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-06:4 | descendant | 768 | 1 |
| h9-12:case-07:0 | all_causes | 6 | 1 |
| h9-12:case-07:1 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-07:2 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-07:3 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-07:4 | descendant | 768 | 1 |
| h9-12:case-08:0 | all_causes | 768 | 1 |
| h9-12:case-08:1 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-08:2 | hidden_cause, with evidence | 768 | 3 |
| h9-12:case-08:3 | hidden_cause, with evidence | 768 | 2 |
| h9-12:case-08:4 | descendant | 768 | 1 |
| h9-12:case-09:0 | all_causes | 24 | 1 |
| h9-12:case-09:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-12:case-09:2 | hidden_cause, with evidence | 768 | 1 |
| h9-12:case-09:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-12:case-09:4 | descendant | 768 | 1 |
| h9-13:case-00:0 | all_causes | 24 | 0 |
| h9-13:case-00:1 | hidden_cause, with evidence | 1,152 | 2 |
| h9-13:case-00:2 | hidden_cause, no other evidence | 32 | 0 |
| h9-13:case-00:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-13:case-00:4 | descendant | 16 | 0 |
| h9-13:case-01:0 | all_causes | 24 | 0 |
| h9-13:case-01:1 | hidden_cause, with evidence | 32 | 1 |
| h9-13:case-01:2 | hidden_cause, no other evidence | 96 | 1 |
| h9-13:case-01:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-13:case-01:4 | descendant | 96 | 1 |
| h9-13:case-02:0 | all_causes | 48 | 1 |
| h9-13:case-02:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-02:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-02:3 | hidden_cause, with evidence | 16 | 0 |
| h9-13:case-02:4 | descendant | 96 | 1 |
| h9-13:case-03:0 | all_causes | 8 | 0 |
| h9-13:case-03:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-03:2 | hidden_cause, with evidence | 16 | 0 |
| h9-13:case-03:3 | hidden_cause, with evidence | 1,152 | 2 |
| h9-13:case-03:4 | descendant | 32 | 0 |
| h9-13:case-04:0 | all_causes | 32 | 1 |
| h9-13:case-04:1 | hidden_cause, with evidence | 96 | 1 |
| h9-13:case-04:2 | hidden_cause, with evidence | 16 | 0 |
| h9-13:case-04:3 | hidden_cause, with evidence | 48 | 1 |
| h9-13:case-04:4 | descendant | 48 | 1 |
| h9-13:case-05:0 | all_causes | 16 | 0 |
| h9-13:case-05:1 | hidden_cause, no other evidence | 192 | 1 |
| h9-13:case-05:2 | hidden_cause, no other evidence | 32 | 1 |
| h9-13:case-05:3 | hidden_cause, no other evidence | 24 | 0 |
| h9-13:case-05:4 | descendant | 192 | 1 |
| h9-13:case-06:0 | all_causes | 16 | 1 |
| h9-13:case-06:1 | hidden_cause, with evidence | 2,304 | 2 |
| h9-13:case-06:2 | hidden_cause, with evidence | 96 | 1 |
| h9-13:case-06:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-06:4 | descendant | 2,304 | 2 |
| h9-13:case-07:0 | all_causes | 96 | 1 |
| h9-13:case-07:1 | hidden_cause, with evidence | 96 | 1 |
| h9-13:case-07:2 | hidden_cause, with evidence | 96 | 1 |
| h9-13:case-07:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-07:4 | descendant | 32 | 1 |
| h9-13:case-08:0 | all_causes | 16 | 0 |
| h9-13:case-08:1 | hidden_cause, with evidence | 1,152 | 2 |
| h9-13:case-08:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-08:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-13:case-08:4 | descendant | 16 | 0 |
| h9-13:case-09:0 | all_causes | 16 | 0 |
| h9-13:case-09:1 | hidden_cause, with evidence | 48 | 1 |
| h9-13:case-09:2 | hidden_cause, with evidence | 1,152 | 2 |
| h9-13:case-09:3 | hidden_cause, with evidence | 48 | 1 |
| h9-13:case-09:4 | descendant | 96 | 1 |
| h9-14:case-00:0 | all_causes | 9 | 0 |
| h9-14:case-00:1 | hidden_cause, with evidence | 48 | 2 |
| h9-14:case-00:2 | hidden_cause, no other evidence | 72 | 2 |
| h9-14:case-00:3 | hidden_cause, no other evidence | 48 | 2 |
| h9-14:case-00:4 | descendant | 48 | 1 |
| h9-14:case-01:0 | all_causes | 8 | 0 |
| h9-14:case-01:1 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-01:2 | hidden_cause, with evidence | 128 | 1 |
| h9-14:case-01:3 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-01:4 | descendant | 48 | 3 |
| h9-14:case-02:0 | all_causes | 32 | 0 |
| h9-14:case-02:1 | hidden_cause, no other evidence | 24 | 2 |
| h9-14:case-02:2 | hidden_cause, with evidence | 64 | 3 |
| h9-14:case-02:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-14:case-02:4 | descendant | 72 | 2 |
| h9-14:case-03:0 | all_causes | 24 | 1 |
| h9-14:case-03:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-14:case-03:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-14:case-03:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-14:case-03:4 | descendant | 3,072 | 4 |
| h9-14:case-04:0 | all_causes | 48 | 4 |
| h9-14:case-04:1 | hidden_cause, no other evidence | 48 | 2 |
| h9-14:case-04:2 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-04:3 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-04:4 | descendant | 48 | 2 |
| h9-14:case-05:0 | all_causes | 9 | 0 |
| h9-14:case-05:1 | hidden_cause, with evidence | 96 | 4 |
| h9-14:case-05:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-14:case-05:3 | hidden_cause, with evidence | 96 | 2 |
| h9-14:case-05:4 | descendant | 36 | 2 |
| h9-14:case-06:0 | all_causes | 48 | 3 |
| h9-14:case-06:1 | hidden_cause, no other evidence | 192 | 3 |
| h9-14:case-06:2 | hidden_cause, with evidence | 192 | 1 |
| h9-14:case-06:3 | hidden_cause, with evidence | 192 | 2 |
| h9-14:case-06:4 | descendant | 192 | 1 |
| h9-14:case-07:0 | all_causes | 8 | 1 |
| h9-14:case-07:1 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-07:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-14:case-07:3 | hidden_cause, no other evidence | 48 | 2 |
| h9-14:case-07:4 | descendant | 1,152 | 4 |
| h9-14:case-08:0 | all_causes | 9 | 0 |
| h9-14:case-08:1 | hidden_cause, no other evidence | 32 | 2 |
| h9-14:case-08:2 | hidden_cause, with evidence | 48 | 2 |
| h9-14:case-08:3 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-08:4 | descendant | 48 | 1 |
| h9-14:case-09:0 | all_causes | 9 | 0 |
| h9-14:case-09:1 | hidden_cause, with evidence | 36 | 2 |
| h9-14:case-09:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-14:case-09:3 | hidden_cause, with evidence | 48 | 1 |
| h9-14:case-09:4 | descendant | 48 | 1 |
| h9-15:case-00:0 | all_causes | 16 | 1 |
| h9-15:case-00:1 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-00:2 | hidden_cause, with evidence | 162 | 0 |
| h9-15:case-00:3 | hidden_cause, with evidence | 48 | 1 |
| h9-15:case-00:4 | descendant | 96 | 2 |
| h9-15:case-01:0 | all_causes | 12 | 1 |
| h9-15:case-01:1 | hidden_cause, no other evidence | 24 | 2 |
| h9-15:case-01:2 | hidden_cause, with evidence | 24 | 1 |
| h9-15:case-01:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-15:case-01:4 | descendant | 24 | 1 |
| h9-15:case-02:0 | all_causes | 16 | 0 |
| h9-15:case-02:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-15:case-02:2 | hidden_cause, with evidence | 48 | 2 |
| h9-15:case-02:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-15:case-02:4 | descendant | 96 | 1 |
| h9-15:case-03:0 | all_causes | 48 | 1 |
| h9-15:case-03:1 | hidden_cause, with evidence | 96 | 1 |
| h9-15:case-03:2 | hidden_cause, with evidence | 48 | 1 |
| h9-15:case-03:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-15:case-03:4 | descendant | 48 | 2 |
| h9-15:case-04:0 | all_causes | 16 | 0 |
| h9-15:case-04:1 | hidden_cause, with evidence | 96 | 1 |
| h9-15:case-04:2 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-04:3 | hidden_cause, with evidence | 48 | 1 |
| h9-15:case-04:4 | descendant | 48 | 2 |
| h9-15:case-05:0 | all_causes | 6 | 1 |
| h9-15:case-05:1 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-05:2 | hidden_cause, with evidence | 48 | 2 |
| h9-15:case-05:3 | hidden_cause, with evidence | 48 | 2 |
| h9-15:case-05:4 | descendant | 192 | 1 |
| h9-15:case-06:0 | all_causes | 16 | 0 |
| h9-15:case-06:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-15:case-06:2 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-06:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-15:case-06:4 | descendant | 192 | 1 |
| h9-15:case-07:0 | all_causes | 12 | 1 |
| h9-15:case-07:1 | hidden_cause, with evidence | 24 | 2 |
| h9-15:case-07:2 | hidden_cause, with evidence | 96 | 1 |
| h9-15:case-07:3 | hidden_cause, with evidence | 24 | 2 |
| h9-15:case-07:4 | descendant | 32 | 1 |
| h9-15:case-08:0 | all_causes | 16 | 0 |
| h9-15:case-08:1 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-08:2 | hidden_cause, no other evidence | 54 | 0 |
| h9-15:case-08:3 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-08:4 | descendant | 48 | 2 |
| h9-15:case-09:0 | all_causes | 6 | 1 |
| h9-15:case-09:1 | hidden_cause, with evidence | 32 | 1 |
| h9-15:case-09:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-15:case-09:3 | hidden_cause, no other evidence | 12 | 2 |
| h9-15:case-09:4 | descendant | 48 | 2 |
| h9-16:case-00:0 | all_causes | 48 | 0 |
| h9-16:case-00:1 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-00:2 | hidden_cause, with evidence | 512 | 0 |
| h9-16:case-00:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-16:case-00:4 | descendant | 8 | 0 |
| h9-16:case-01:0 | all_causes | 8 | 0 |
| h9-16:case-01:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-01:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-01:3 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-01:4 | descendant | 13,122 | 0 |
| h9-16:case-02:0 | all_causes | 8 | 0 |
| h9-16:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-02:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-02:3 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-02:4 | descendant | 13,122 | 0 |
| h9-16:case-03:0 | all_causes | 48 | 0 |
| h9-16:case-03:1 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-03:2 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-03:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-03:4 | descendant | 8 | 0 |
| h9-16:case-04:0 | all_causes | 8 | 0 |
| h9-16:case-04:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-04:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-04:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-04:4 | descendant | 13,122 | 0 |
| h9-16:case-05:0 | all_causes | 8 | 0 |
| h9-16:case-05:1 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-05:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-05:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-05:4 | descendant | 13,122 | 0 |
| h9-16:case-06:0 | all_causes | 8 | 0 |
| h9-16:case-06:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-06:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-06:3 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-06:4 | descendant | 13,122 | 0 |
| h9-16:case-07:0 | all_causes | 48 | 0 |
| h9-16:case-07:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-07:2 | hidden_cause, no other evidence | 128 | 0 |
| h9-16:case-07:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-07:4 | descendant | 8 | 0 |
| h9-16:case-08:0 | all_causes | 8 | 0 |
| h9-16:case-08:1 | hidden_cause, with evidence | 13,122 | 0 |
| h9-16:case-08:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-08:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-08:4 | descendant | 8 | 0 |
| h9-16:case-09:0 | all_causes | 8 | 0 |
| h9-16:case-09:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-09:2 | hidden_cause, no other evidence | 128 | 0 |
| h9-16:case-09:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-16:case-09:4 | descendant | 13,122 | 0 |
| h9-17:case-00:0 | all_causes | 144 | 1 |
| h9-17:case-00:1 | hidden_cause, with evidence | 72 | 1 |
| h9-17:case-00:2 | hidden_cause, with evidence | 12 | 1 |
| h9-17:case-00:3 | hidden_cause, with evidence | 486 | 3 |
| h9-17:case-00:4 | descendant | 36 | 1 |
| h9-17:case-01:0 | all_causes | 4 | 0 |
| h9-17:case-01:1 | hidden_cause, with evidence | 108 | 2 |
| h9-17:case-01:2 | hidden_cause, with evidence | 486 | 9 |
| h9-17:case-01:3 | hidden_cause, with evidence | 36 | 1 |
| h9-17:case-01:4 | descendant | 72 | 1 |
| h9-17:case-02:0 | all_causes | 288 | 2 |
| h9-17:case-02:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-17:case-02:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-17:case-02:3 | hidden_cause, with evidence | 486 | 2 |
| h9-17:case-02:4 | descendant | 36 | 1 |
| h9-17:case-03:0 | all_causes | 36 | 1 |
| h9-17:case-03:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-17:case-03:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-17:case-03:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-17:case-03:4 | descendant | 36 | 1 |
| h9-17:case-04:0 | all_causes | 6 | 0 |
| h9-17:case-04:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-17:case-04:2 | hidden_cause, with evidence | 36 | 1 |
| h9-17:case-04:3 | hidden_cause, with evidence | 36 | 1 |
| h9-17:case-04:4 | descendant | 288 | 1 |
| h9-17:case-05:0 | all_causes | 9 | 0 |
| h9-17:case-05:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-17:case-05:2 | hidden_cause, no other evidence | 72 | 1 |
| h9-17:case-05:3 | hidden_cause, with evidence | 144 | 1 |
| h9-17:case-05:4 | descendant | 144 | 1 |
| h9-17:case-06:0 | all_causes | 12 | 1 |
| h9-17:case-06:1 | hidden_cause, with evidence | 144 | 1 |
| h9-17:case-06:2 | hidden_cause, with evidence | 288 | 2 |
| h9-17:case-06:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-17:case-06:4 | descendant | 72 | 1 |
| h9-17:case-07:0 | all_causes | 9 | 0 |
| h9-17:case-07:1 | hidden_cause, with evidence | 36 | 1 |
| h9-17:case-07:2 | hidden_cause, with evidence | 36 | 5 |
| h9-17:case-07:3 | hidden_cause, with evidence | 72 | 1 |
| h9-17:case-07:4 | descendant | 288 | 1 |
| h9-17:case-08:0 | all_causes | 4 | 0 |
| h9-17:case-08:1 | hidden_cause, with evidence | 48 | 1 |
| h9-17:case-08:2 | hidden_cause, with evidence | 486 | 2 |
| h9-17:case-08:3 | hidden_cause, with evidence | 486 | 4 |
| h9-17:case-08:4 | descendant | 486 | 3 |
| h9-17:case-09:0 | all_causes | 4 | 0 |
| h9-17:case-09:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-17:case-09:2 | hidden_cause, with evidence | 72 | 1 |
| h9-17:case-09:3 | hidden_cause, with evidence | 72 | 1 |
| h9-17:case-09:4 | descendant | 36 | 1 |
| h9-18:case-00:0 | all_causes | 6 | 0 |
| h9-18:case-00:1 | hidden_cause, with evidence | 32 | 1 |
| h9-18:case-00:2 | hidden_cause, with evidence | 48 | 2 |
| h9-18:case-00:3 | hidden_cause, with evidence | 12 | 1 |
| h9-18:case-00:4 | descendant | 128 | 0 |
| h9-18:case-01:0 | all_causes | 12 | 1 |
| h9-18:case-01:1 | hidden_cause, with evidence | 24 | 3 |
| h9-18:case-01:2 | hidden_cause, with evidence | 36 | 2 |
| h9-18:case-01:3 | hidden_cause, with evidence | 128 | 7 |
| h9-18:case-01:4 | descendant | 96 | 4 |
| h9-18:case-02:0 | all_causes | 32 | 0 |
| h9-18:case-02:1 | hidden_cause, with evidence | 32,768 | 0 |
| h9-18:case-02:2 | hidden_cause, with evidence | 32,768 | 0 |
| h9-18:case-02:3 | hidden_cause, with evidence | 256 | 10 |
| h9-18:case-02:4 | descendant | 32 | 1 |
| h9-18:case-03:0 | all_causes | 32 | 0 |
| h9-18:case-03:1 | hidden_cause, with evidence | 12 | 1 |
| h9-18:case-03:2 | hidden_cause, with evidence | 8,192 | 0 |
| h9-18:case-03:3 | hidden_cause, with evidence | 128 | 0 |
| h9-18:case-03:4 | descendant | 96 | 4 |
| h9-18:case-04:0 | all_causes | 32 | 0 |
| h9-18:case-04:1 | hidden_cause, with evidence | 2,048 | 0 |
| h9-18:case-04:2 | hidden_cause, with evidence | 24 | 3 |
| h9-18:case-04:3 | hidden_cause, with evidence | 24 | 3 |
| h9-18:case-04:4 | descendant | 16 | 3 |
| h9-18:case-05:0 | all_causes | 32 | 0 |
| h9-18:case-05:1 | hidden_cause, with evidence | 32 | 2 |
| h9-18:case-05:2 | hidden_cause, no other evidence | 32 | 1 |
| h9-18:case-05:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-18:case-05:4 | descendant | 32 | 0 |
| h9-18:case-06:0 | all_causes | 32 | 0 |
| h9-18:case-06:1 | hidden_cause, with evidence | 24 | 3 |
| h9-18:case-06:2 | hidden_cause, with evidence | 32 | 0 |
| h9-18:case-06:3 | hidden_cause, with evidence | 32 | 1 |
| h9-18:case-06:4 | descendant | 24 | 3 |
| h9-18:case-07:0 | all_causes | 6 | 1 |
| h9-18:case-07:1 | hidden_cause, no other evidence | 48 | 3 |
| h9-18:case-07:2 | hidden_cause, with evidence | 256 | 2 |
| h9-18:case-07:3 | hidden_cause, with evidence | 48 | 3 |
| h9-18:case-07:4 | descendant | 6 | 1 |
| h9-18:case-08:0 | all_causes | 32 | 1 |
| h9-18:case-08:1 | hidden_cause, no other evidence | 32 | 1 |
| h9-18:case-08:2 | hidden_cause, with evidence | 128 | 7 |
| h9-18:case-08:3 | hidden_cause, with evidence | 128 | 5 |
| h9-18:case-08:4 | descendant | 128 | 5 |
| h9-18:case-09:0 | all_causes | 6 | 0 |
| h9-18:case-09:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-18:case-09:2 | hidden_cause, with evidence | 64 | 3 |
| h9-18:case-09:3 | hidden_cause, with evidence | 192 | 9 |
| h9-18:case-09:4 | descendant | 48 | 6 |
| h9-19:case-00:0 | all_causes | 16 | 1 |
| h9-19:case-00:1 | hidden_cause, with evidence | 192 | 4 |
| h9-19:case-00:2 | hidden_cause, with evidence | 384 | 6 |
| h9-19:case-00:3 | hidden_cause, with evidence | 768 | 3 |
| h9-19:case-00:4 | descendant | 1,728 | 8 |
| h9-19:case-01:0 | all_causes | 16 | 2 |
| h9-19:case-01:1 | hidden_cause, with evidence | 3,072 | 4 |
| h9-19:case-01:2 | hidden_cause, no other evidence | 24 | 2 |
| h9-19:case-01:3 | hidden_cause, with evidence | 576 | 3 |
| h9-19:case-01:4 | descendant | 16 | 3 |
| h9-19:case-02:0 | all_causes | 12 | 0 |
| h9-19:case-02:1 | hidden_cause, with evidence | 384 | 1 |
| h9-19:case-02:2 | hidden_cause, no other evidence | 16 | 2 |
| h9-19:case-02:3 | hidden_cause, with evidence | 24 | 1 |
| h9-19:case-02:4 | descendant | 384 | 1 |
| h9-19:case-03:0 | all_causes | 16 | 1 |
| h9-19:case-03:1 | hidden_cause, no other evidence | 32 | 0 |
| h9-19:case-03:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-19:case-03:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-03:4 | descendant | 96 | 1 |
| h9-19:case-04:0 | all_causes | 8 | 0 |
| h9-19:case-04:1 | hidden_cause, no other evidence | 48 | 1 |
| h9-19:case-04:2 | hidden_cause, with evidence | 16 | 2 |
| h9-19:case-04:3 | hidden_cause, with evidence | 576 | 3 |
| h9-19:case-04:4 | descendant | 1,152 | 3 |
| h9-19:case-05:0 | all_causes | 16 | 1 |
| h9-19:case-05:1 | hidden_cause, with evidence | 48 | 1 |
| h9-19:case-05:2 | hidden_cause, with evidence | 96 | 1 |
| h9-19:case-05:3 | hidden_cause, with evidence | 24 | 1 |
| h9-19:case-05:4 | descendant | 3,072 | 3 |
| h9-19:case-06:0 | all_causes | 108 | 5 |
| h9-19:case-06:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-06:2 | hidden_cause, with evidence | 6,912 | 3 |
| h9-19:case-06:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-06:4 | descendant | 3,072 | 3 |
| h9-19:case-07:0 | all_causes | 432 | 9 |
| h9-19:case-07:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-07:2 | hidden_cause, with evidence | 1,536 | 2 |
| h9-19:case-07:3 | hidden_cause, with evidence | 1,152 | 3 |
| h9-19:case-07:4 | descendant | 48 | 1 |
| h9-19:case-08:0 | all_causes | 16 | 2 |
| h9-19:case-08:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-08:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-08:3 | hidden_cause, with evidence | 3,072 | 2 |
| h9-19:case-08:4 | descendant | 3,072 | 3 |
| h9-19:case-09:0 | all_causes | 16 | 2 |
| h9-19:case-09:1 | hidden_cause, with evidence | 192 | 1 |
| h9-19:case-09:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-19:case-09:3 | hidden_cause, with evidence | 72 | 1 |
| h9-19:case-09:4 | descendant | 147,456 | 3 |
| h9-20:case-00:0 | all_causes | 48 | 2 |
| h9-20:case-00:1 | hidden_cause, with evidence | 512 | 0 |
| h9-20:case-00:2 | hidden_cause, with evidence | 96 | 1 |
| h9-20:case-00:3 | hidden_cause, with evidence | 3,072 | 2 |
| h9-20:case-00:4 | descendant | 64 | 2 |
| h9-20:case-01:0 | all_causes | 8 | 0 |
| h9-20:case-01:1 | hidden_cause, with evidence | 32 | 0 |
| h9-20:case-01:2 | hidden_cause, with evidence | 8,192 | 0 |
| h9-20:case-01:3 | hidden_cause, with evidence | 8,192 | 2 |
| h9-20:case-01:4 | descendant | 8,192 | 0 |
| h9-20:case-02:0 | all_causes | 24 | 1 |
| h9-20:case-02:1 | hidden_cause, with evidence | 131,072 | 0 |
| h9-20:case-02:2 | hidden_cause, with evidence | 262,144 | 0 |
| h9-20:case-02:3 | hidden_cause, with evidence | 131,072 | 0 |
| h9-20:case-02:4 | descendant | 96 | 2 |
| h9-20:case-03:0 | all_causes | 96 | 1 |
| h9-20:case-03:1 | hidden_cause, with evidence | 32,768 | 2 |
| h9-20:case-03:2 | hidden_cause, with evidence | 24 | 1 |
| h9-20:case-03:3 | hidden_cause, with evidence | 32,768 | 0 |
| h9-20:case-03:4 | descendant | 192 | 2 |
| h9-20:case-04:0 | all_causes | 36 | 2 |
| h9-20:case-04:1 | hidden_cause, with evidence | 8,192 | 0 |
| h9-20:case-04:2 | hidden_cause, with evidence | 32 | 0 |
| h9-20:case-04:3 | hidden_cause, with evidence | 24 | 1 |
| h9-20:case-04:4 | descendant | 16,384 | 0 |
| h9-20:case-05:0 | all_causes | 16 | 0 |
| h9-20:case-05:1 | hidden_cause, with evidence | 8,192 | 2 |
| h9-20:case-05:2 | hidden_cause, with evidence | 32,768 | 2 |
| h9-20:case-05:3 | hidden_cause, with evidence | 8,192 | 0 |
| h9-20:case-05:4 | descendant | 48 | 2 |
| h9-20:case-06:0 | all_causes | 24 | 1 |
| h9-20:case-06:1 | hidden_cause, with evidence | 131,072 | 2 |
| h9-20:case-06:2 | hidden_cause, with evidence | 262,144 | 0 |
| h9-20:case-06:3 | hidden_cause, with evidence | 262,144 | 0 |
| h9-20:case-06:4 | descendant | 24 | 1 |
| h9-20:case-07:0 | all_causes | 2,048 | 0 |
| h9-20:case-07:1 | hidden_cause, with evidence | 2,048 | 2 |
| h9-20:case-07:2 | hidden_cause, with evidence | 16 | 0 |
| h9-20:case-07:3 | hidden_cause, with evidence | 2,048 | 0 |
| h9-20:case-07:4 | descendant | 2,048 | 0 |
| h9-20:case-08:0 | all_causes | 24 | 1 |
| h9-20:case-08:1 | hidden_cause, with evidence | 64 | 2 |
| h9-20:case-08:2 | hidden_cause, with evidence | 24 | 1 |
| h9-20:case-08:3 | hidden_cause, with evidence | 32,768 | 2 |
| h9-20:case-08:4 | descendant | 64 | 2 |
| h9-20:case-09:0 | all_causes | 16 | 0 |
| h9-20:case-09:1 | hidden_cause, with evidence | 32 | 0 |
| h9-20:case-09:2 | hidden_cause, with evidence | 96 | 1 |
| h9-20:case-09:3 | hidden_cause, with evidence | 8,192 | 0 |
| h9-20:case-09:4 | descendant | 8,192 | 0 |

## Engine used

- core: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/core/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest b6ed8b298dddba159bb95c09dc88c31989f96e812f39c9bdd202e856cb57295e); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/mebn/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest d837deabe95f45d63c8a1fd725e6b3dd755aba1453288fdc5d09e311c8b60734); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/learning/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest 5ba9fe8abf735b0c63ed154dfd2a31f8c7867d0797fcc7bd07b7027dff78b91f)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

Largest number of states of any attribute in these worlds: 4 (h9-01:A0); the limit is 10 (R29).
