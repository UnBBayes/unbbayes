# H9 largest clique per query, triangulated before inference

Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. 1000 queries; 1000 sized, 0 could not be built or sized (an error row has the reason).

| limit L (cells) | queries with a largest clique above L | share |
|---|---|---|
| 1,048,576 | 0 | 0.0% |
| 10,000,000 | 0 | 0.0% |
| 100,000,000 | 0 | 0.0% |
| 1,000,000,000 | 0 | 0.0% |

Largest of all: 13,122 cells.

| query | kind | largest clique (cells) | hub counts in the SSBN |
|---|---|---|---|
| h9-22:case-00:0 | all_causes | 24 | 1 |
| h9-22:case-00:1 | hidden_cause, with evidence | 12 | 1 |
| h9-22:case-00:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-00:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-00:4 | descendant | 4 | 0 |
| h9-22:case-01:0 | all_causes | 4 | 0 |
| h9-22:case-01:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-22:case-01:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-01:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-01:4 | descendant | 96 | 1 |
| h9-22:case-02:0 | all_causes | 4 | 0 |
| h9-22:case-02:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-22:case-02:2 | hidden_cause, with evidence | 12 | 1 |
| h9-22:case-02:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-02:4 | descendant | 96 | 1 |
| h9-22:case-03:0 | all_causes | 4 | 0 |
| h9-22:case-03:1 | hidden_cause, with evidence | 12 | 1 |
| h9-22:case-03:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-22:case-03:3 | hidden_cause, with evidence | 96 | 1 |
| h9-22:case-03:4 | descendant | 24 | 1 |
| h9-22:case-04:0 | all_causes | 4 | 0 |
| h9-22:case-04:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-22:case-04:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-22:case-04:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-22:case-04:4 | descendant | 24 | 1 |
| h9-22:case-05:0 | all_causes | 4 | 0 |
| h9-22:case-05:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-05:2 | hidden_cause, with evidence | 48 | 1 |
| h9-22:case-05:3 | hidden_cause, with evidence | 12 | 1 |
| h9-22:case-05:4 | descendant | 4 | 0 |
| h9-22:case-06:0 | all_causes | 12 | 1 |
| h9-22:case-06:1 | hidden_cause, with evidence | 12 | 1 |
| h9-22:case-06:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-06:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-22:case-06:4 | descendant | 12 | 1 |
| h9-22:case-07:0 | all_causes | 24 | 1 |
| h9-22:case-07:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-07:2 | hidden_cause, with evidence | 24 | 1 |
| h9-22:case-07:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-07:4 | descendant | 24 | 1 |
| h9-22:case-08:0 | all_causes | 4 | 0 |
| h9-22:case-08:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-08:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-08:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-08:4 | descendant | 12 | 1 |
| h9-22:case-09:0 | all_causes | 12 | 1 |
| h9-22:case-09:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-09:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-09:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-09:4 | descendant | 12 | 1 |
| h9-23:case-00:0 | all_causes | 12 | 1 |
| h9-23:case-00:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-23:case-00:2 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-00:3 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-00:4 | descendant | 24 | 1 |
| h9-23:case-01:0 | all_causes | 24 | 1 |
| h9-23:case-01:1 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-01:2 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-01:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-01:4 | descendant | 12 | 1 |
| h9-23:case-02:0 | all_causes | 24 | 0 |
| h9-23:case-02:1 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-02:2 | hidden_cause, with evidence | 48 | 1 |
| h9-23:case-02:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-02:4 | descendant | 48 | 1 |
| h9-23:case-03:0 | all_causes | 54 | 0 |
| h9-23:case-03:1 | hidden_cause, with evidence | 54 | 0 |
| h9-23:case-03:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-03:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-03:4 | descendant | 54 | 0 |
| h9-23:case-04:0 | all_causes | 24 | 0 |
| h9-23:case-04:1 | hidden_cause, with evidence | 54 | 0 |
| h9-23:case-04:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-04:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-23:case-04:4 | descendant | 162 | 0 |
| h9-23:case-05:0 | all_causes | 96 | 1 |
| h9-23:case-05:1 | hidden_cause, with evidence | 96 | 1 |
| h9-23:case-05:2 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-05:3 | hidden_cause, with evidence | 96 | 1 |
| h9-23:case-05:4 | descendant | 96 | 1 |
| h9-23:case-06:0 | all_causes | 24 | 0 |
| h9-23:case-06:1 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-06:2 | hidden_cause, with evidence | 96 | 1 |
| h9-23:case-06:3 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-06:4 | descendant | 96 | 1 |
| h9-23:case-07:0 | all_causes | 24 | 1 |
| h9-23:case-07:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-07:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-07:3 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-07:4 | descendant | 12 | 1 |
| h9-23:case-08:0 | all_causes | 24 | 1 |
| h9-23:case-08:1 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-08:2 | hidden_cause, no other evidence | 24 | 0 |
| h9-23:case-08:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-23:case-08:4 | descendant | 24 | 0 |
| h9-23:case-09:0 | all_causes | 24 | 1 |
| h9-23:case-09:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-23:case-09:2 | hidden_cause, with evidence | 162 | 0 |
| h9-23:case-09:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-23:case-09:4 | descendant | 24 | 1 |
| h9-24:case-00:0 | all_causes | 192 | 1 |
| h9-24:case-00:1 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-00:2 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-00:3 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-00:4 | descendant | 192 | 1 |
| h9-24:case-01:0 | all_causes | 32 | 1 |
| h9-24:case-01:1 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-01:2 | hidden_cause, no other evidence | 32 | 1 |
| h9-24:case-01:3 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-01:4 | descendant | 32 | 1 |
| h9-24:case-02:0 | all_causes | 48 | 1 |
| h9-24:case-02:1 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-02:2 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-02:3 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-02:4 | descendant | 48 | 1 |
| h9-24:case-03:0 | all_causes | 32 | 1 |
| h9-24:case-03:1 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-03:2 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-03:3 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-03:4 | descendant | 48 | 1 |
| h9-24:case-04:0 | all_causes | 96 | 1 |
| h9-24:case-04:1 | hidden_cause, with evidence | 96 | 1 |
| h9-24:case-04:2 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-04:3 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-04:4 | descendant | 96 | 1 |
| h9-24:case-05:0 | all_causes | 48 | 1 |
| h9-24:case-05:1 | hidden_cause, no other evidence | 32 | 1 |
| h9-24:case-05:2 | hidden_cause, no other evidence | 32 | 1 |
| h9-24:case-05:3 | hidden_cause, with evidence | 192 | 1 |
| h9-24:case-05:4 | descendant | 192 | 1 |
| h9-24:case-06:0 | all_causes | 48 | 1 |
| h9-24:case-06:1 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-06:2 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-06:3 | hidden_cause, with evidence | 192 | 1 |
| h9-24:case-06:4 | descendant | 192 | 1 |
| h9-24:case-07:0 | all_causes | 192 | 1 |
| h9-24:case-07:1 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-07:2 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-07:3 | hidden_cause, with evidence | 192 | 1 |
| h9-24:case-07:4 | descendant | 192 | 1 |
| h9-24:case-08:0 | all_causes | 48 | 1 |
| h9-24:case-08:1 | hidden_cause, with evidence | 96 | 1 |
| h9-24:case-08:2 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-08:3 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-08:4 | descendant | 48 | 1 |
| h9-24:case-09:0 | all_causes | 384 | 1 |
| h9-24:case-09:1 | hidden_cause, with evidence | 384 | 1 |
| h9-24:case-09:2 | hidden_cause, with evidence | 32 | 1 |
| h9-24:case-09:3 | hidden_cause, with evidence | 384 | 1 |
| h9-24:case-09:4 | descendant | 384 | 1 |
| h9-25:case-00:0 | all_causes | 48 | 1 |
| h9-25:case-00:1 | hidden_cause, with evidence | 192 | 1 |
| h9-25:case-00:2 | hidden_cause, with evidence | 48 | 1 |
| h9-25:case-00:3 | hidden_cause, with evidence | 96 | 1 |
| h9-25:case-00:4 | descendant | 12 | 1 |
| h9-25:case-01:0 | all_causes | 8 | 1 |
| h9-25:case-01:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-01:2 | hidden_cause, with evidence | 768 | 1 |
| h9-25:case-01:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-01:4 | descendant | 12 | 1 |
| h9-25:case-02:0 | all_causes | 96 | 1 |
| h9-25:case-02:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-25:case-02:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-25:case-02:3 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-02:4 | descendant | 48 | 1 |
| h9-25:case-03:0 | all_causes | 96 | 1 |
| h9-25:case-03:1 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-03:2 | hidden_cause, with evidence | 96 | 1 |
| h9-25:case-03:3 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-03:4 | descendant | 48 | 1 |
| h9-25:case-04:0 | all_causes | 48 | 1 |
| h9-25:case-04:1 | hidden_cause, with evidence | 48 | 1 |
| h9-25:case-04:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-25:case-04:3 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-04:4 | descendant | 48 | 1 |
| h9-25:case-05:0 | all_causes | 24 | 1 |
| h9-25:case-05:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-05:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-05:3 | hidden_cause, with evidence | 192 | 1 |
| h9-25:case-05:4 | descendant | 96 | 1 |
| h9-25:case-06:0 | all_causes | 48 | 1 |
| h9-25:case-06:1 | hidden_cause, with evidence | 48 | 1 |
| h9-25:case-06:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-06:3 | hidden_cause, with evidence | 48 | 1 |
| h9-25:case-06:4 | descendant | 192 | 1 |
| h9-25:case-07:0 | all_causes | 192 | 1 |
| h9-25:case-07:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-07:2 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-07:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-07:4 | descendant | 24 | 1 |
| h9-25:case-08:0 | all_causes | 12 | 1 |
| h9-25:case-08:1 | hidden_cause, with evidence | 384 | 1 |
| h9-25:case-08:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-25:case-08:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-25:case-08:4 | descendant | 192 | 1 |
| h9-25:case-09:0 | all_causes | 96 | 1 |
| h9-25:case-09:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-25:case-09:2 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-09:3 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-09:4 | descendant | 24 | 1 |
| h9-26:case-00:0 | all_causes | 16 | 0 |
| h9-26:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-00:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-00:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-00:4 | descendant | 16 | 0 |
| h9-26:case-01:0 | all_causes | 16 | 0 |
| h9-26:case-01:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-26:case-01:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-01:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-01:4 | descendant | 16 | 0 |
| h9-26:case-02:0 | all_causes | 16 | 0 |
| h9-26:case-02:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-02:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-02:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-02:4 | descendant | 24 | 1 |
| h9-26:case-03:0 | all_causes | 16 | 0 |
| h9-26:case-03:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-03:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-03:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-03:4 | descendant | 16 | 0 |
| h9-26:case-04:0 | all_causes | 12 | 1 |
| h9-26:case-04:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-04:2 | hidden_cause, with evidence | 12 | 1 |
| h9-26:case-04:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-04:4 | descendant | 48 | 1 |
| h9-26:case-05:0 | all_causes | 12 | 1 |
| h9-26:case-05:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-05:2 | hidden_cause, with evidence | 12 | 1 |
| h9-26:case-05:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-05:4 | descendant | 16 | 0 |
| h9-26:case-06:0 | all_causes | 24 | 1 |
| h9-26:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-06:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-06:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-06:4 | descendant | 16 | 0 |
| h9-26:case-07:0 | all_causes | 16 | 0 |
| h9-26:case-07:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-07:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-07:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-07:4 | descendant | 16 | 0 |
| h9-26:case-08:0 | all_causes | 12 | 1 |
| h9-26:case-08:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-08:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-26:case-08:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-26:case-08:4 | descendant | 24 | 1 |
| h9-26:case-09:0 | all_causes | 16 | 0 |
| h9-26:case-09:1 | hidden_cause, with evidence | 96 | 1 |
| h9-26:case-09:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-09:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-26:case-09:4 | descendant | 16 | 0 |
| h9-27:case-00:0 | all_causes | 16 | 0 |
| h9-27:case-00:1 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-00:2 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-00:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-00:4 | descendant | 16 | 0 |
| h9-27:case-01:0 | all_causes | 16 | 0 |
| h9-27:case-01:1 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-01:2 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-01:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-01:4 | descendant | 16 | 0 |
| h9-27:case-02:0 | all_causes | 16 | 0 |
| h9-27:case-02:1 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-02:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-02:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-02:4 | descendant | 16 | 0 |
| h9-27:case-03:0 | all_causes | 16 | 0 |
| h9-27:case-03:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-03:2 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-03:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-03:4 | descendant | 16 | 0 |
| h9-27:case-04:0 | all_causes | 16 | 0 |
| h9-27:case-04:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-04:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-04:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-04:4 | descendant | 16 | 0 |
| h9-27:case-05:0 | all_causes | 16 | 0 |
| h9-27:case-05:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-05:2 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-05:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-05:4 | descendant | 16 | 0 |
| h9-27:case-06:0 | all_causes | 16 | 0 |
| h9-27:case-06:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-06:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-06:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-06:4 | descendant | 16 | 0 |
| h9-27:case-07:0 | all_causes | 16 | 0 |
| h9-27:case-07:1 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-07:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-07:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-07:4 | descendant | 16 | 0 |
| h9-27:case-08:0 | all_causes | 16 | 0 |
| h9-27:case-08:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-08:2 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-08:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-08:4 | descendant | 16 | 0 |
| h9-27:case-09:0 | all_causes | 16 | 0 |
| h9-27:case-09:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-09:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-09:3 | hidden_cause, with evidence | 16 | 0 |
| h9-27:case-09:4 | descendant | 16 | 0 |
| h9-28:case-00:0 | all_causes | 48 | 1 |
| h9-28:case-00:1 | hidden_cause, with evidence | 96 | 1 |
| h9-28:case-00:2 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-00:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-00:4 | descendant | 96 | 1 |
| h9-28:case-01:0 | all_causes | 12 | 1 |
| h9-28:case-01:1 | hidden_cause, with evidence | 12 | 1 |
| h9-28:case-01:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-01:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-01:4 | descendant | 24 | 1 |
| h9-28:case-02:0 | all_causes | 12 | 1 |
| h9-28:case-02:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-02:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-02:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-02:4 | descendant | 24 | 1 |
| h9-28:case-03:0 | all_causes | 8 | 1 |
| h9-28:case-03:1 | hidden_cause, with evidence | 48 | 1 |
| h9-28:case-03:2 | hidden_cause, with evidence | 12 | 1 |
| h9-28:case-03:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-03:4 | descendant | 12 | 1 |
| h9-28:case-04:0 | all_causes | 8 | 1 |
| h9-28:case-04:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-04:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-04:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-28:case-04:4 | descendant | 24 | 1 |
| h9-28:case-05:0 | all_causes | 24 | 1 |
| h9-28:case-05:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-05:2 | hidden_cause, with evidence | 12 | 1 |
| h9-28:case-05:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-05:4 | descendant | 12 | 1 |
| h9-28:case-06:0 | all_causes | 8 | 1 |
| h9-28:case-06:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-06:2 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-06:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-06:4 | descendant | 12 | 1 |
| h9-28:case-07:0 | all_causes | 12 | 1 |
| h9-28:case-07:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-07:2 | hidden_cause, with evidence | 12 | 1 |
| h9-28:case-07:3 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-07:4 | descendant | 12 | 1 |
| h9-28:case-08:0 | all_causes | 24 | 1 |
| h9-28:case-08:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-28:case-08:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-08:3 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-08:4 | descendant | 24 | 1 |
| h9-28:case-09:0 | all_causes | 12 | 1 |
| h9-28:case-09:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-28:case-09:2 | hidden_cause, no other evidence | 8 | 1 |
| h9-28:case-09:3 | hidden_cause, with evidence | 96 | 1 |
| h9-28:case-09:4 | descendant | 12 | 1 |
| h9-29:case-00:0 | all_causes | 96 | 1 |
| h9-29:case-00:1 | hidden_cause, with evidence | 96 | 2 |
| h9-29:case-00:2 | hidden_cause, with evidence | 48 | 1 |
| h9-29:case-00:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-00:4 | descendant | 192 | 1 |
| h9-29:case-01:0 | all_causes | 12 | 1 |
| h9-29:case-01:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-01:2 | hidden_cause, with evidence | 192 | 2 |
| h9-29:case-01:3 | hidden_cause, with evidence | 24 | 1 |
| h9-29:case-01:4 | descendant | 384 | 1 |
| h9-29:case-02:0 | all_causes | 24 | 1 |
| h9-29:case-02:1 | hidden_cause, with evidence | 192 | 1 |
| h9-29:case-02:2 | hidden_cause, with evidence | 48 | 1 |
| h9-29:case-02:3 | hidden_cause, with evidence | 96 | 2 |
| h9-29:case-02:4 | descendant | 96 | 2 |
| h9-29:case-03:0 | all_causes | 6 | 0 |
| h9-29:case-03:1 | hidden_cause, with evidence | 96 | 1 |
| h9-29:case-03:2 | hidden_cause, with evidence | 96 | 1 |
| h9-29:case-03:3 | hidden_cause, with evidence | 96 | 2 |
| h9-29:case-03:4 | descendant | 96 | 1 |
| h9-29:case-04:0 | all_causes | 384 | 1 |
| h9-29:case-04:1 | hidden_cause, with evidence | 192 | 1 |
| h9-29:case-04:2 | hidden_cause, with evidence | 48 | 2 |
| h9-29:case-04:3 | hidden_cause, with evidence | 192 | 2 |
| h9-29:case-04:4 | descendant | 48 | 2 |
| h9-29:case-05:0 | all_causes | 6 | 0 |
| h9-29:case-05:1 | hidden_cause, with evidence | 192 | 2 |
| h9-29:case-05:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-05:3 | hidden_cause, with evidence | 96 | 1 |
| h9-29:case-05:4 | descendant | 384 | 2 |
| h9-29:case-06:0 | all_causes | 96 | 1 |
| h9-29:case-06:1 | hidden_cause, with evidence | 96 | 1 |
| h9-29:case-06:2 | hidden_cause, with evidence | 48 | 2 |
| h9-29:case-06:3 | hidden_cause, with evidence | 1,536 | 1 |
| h9-29:case-06:4 | descendant | 96 | 1 |
| h9-29:case-07:0 | all_causes | 24 | 1 |
| h9-29:case-07:1 | hidden_cause, with evidence | 384 | 1 |
| h9-29:case-07:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-07:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-07:4 | descendant | 96 | 1 |
| h9-29:case-08:0 | all_causes | 48 | 1 |
| h9-29:case-08:1 | hidden_cause, no other evidence | 48 | 1 |
| h9-29:case-08:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-29:case-08:3 | hidden_cause, with evidence | 48 | 1 |
| h9-29:case-08:4 | descendant | 384 | 1 |
| h9-29:case-09:0 | all_causes | 24 | 1 |
| h9-29:case-09:1 | hidden_cause, with evidence | 768 | 1 |
| h9-29:case-09:2 | hidden_cause, with evidence | 1,536 | 2 |
| h9-29:case-09:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-29:case-09:4 | descendant | 48 | 2 |
| h9-30:case-00:0 | all_causes | 48 | 1 |
| h9-30:case-00:1 | hidden_cause, with evidence | 192 | 1 |
| h9-30:case-00:2 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-00:3 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-00:4 | descendant | 24 | 1 |
| h9-30:case-01:0 | all_causes | 48 | 1 |
| h9-30:case-01:1 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-01:2 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-01:3 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-01:4 | descendant | 192 | 1 |
| h9-30:case-02:0 | all_causes | 384 | 1 |
| h9-30:case-02:1 | hidden_cause, no other evidence | 6 | 1 |
| h9-30:case-02:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-30:case-02:3 | hidden_cause, with evidence | 384 | 1 |
| h9-30:case-02:4 | descendant | 48 | 1 |
| h9-30:case-03:0 | all_causes | 24 | 1 |
| h9-30:case-03:1 | hidden_cause, with evidence | 768 | 1 |
| h9-30:case-03:2 | hidden_cause, with evidence | 768 | 1 |
| h9-30:case-03:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-30:case-03:4 | descendant | 768 | 1 |
| h9-30:case-04:0 | all_causes | 192 | 1 |
| h9-30:case-04:1 | hidden_cause, with evidence | 96 | 1 |
| h9-30:case-04:2 | hidden_cause, with evidence | 192 | 1 |
| h9-30:case-04:3 | hidden_cause, with evidence | 192 | 1 |
| h9-30:case-04:4 | descendant | 192 | 1 |
| h9-30:case-05:0 | all_causes | 48 | 1 |
| h9-30:case-05:1 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-05:2 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-05:3 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-05:4 | descendant | 12 | 1 |
| h9-30:case-06:0 | all_causes | 24 | 1 |
| h9-30:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-06:2 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-06:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-30:case-06:4 | descendant | 96 | 1 |
| h9-30:case-07:0 | all_causes | 96 | 1 |
| h9-30:case-07:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-30:case-07:2 | hidden_cause, with evidence | 96 | 1 |
| h9-30:case-07:3 | hidden_cause, no other evidence | 6 | 1 |
| h9-30:case-07:4 | descendant | 24 | 1 |
| h9-30:case-08:0 | all_causes | 24 | 1 |
| h9-30:case-08:1 | hidden_cause, with evidence | 384 | 1 |
| h9-30:case-08:2 | hidden_cause, with evidence | 384 | 1 |
| h9-30:case-08:3 | hidden_cause, with evidence | 96 | 1 |
| h9-30:case-08:4 | descendant | 24 | 1 |
| h9-30:case-09:0 | all_causes | 96 | 1 |
| h9-30:case-09:1 | hidden_cause, no other evidence | 6 | 1 |
| h9-30:case-09:2 | hidden_cause, no other evidence | 96 | 1 |
| h9-30:case-09:3 | hidden_cause, no other evidence | 6 | 1 |
| h9-30:case-09:4 | descendant | 96 | 1 |
| h9-31:case-00:0 | all_causes | 12 | 0 |
| h9-31:case-00:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-00:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-00:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-00:4 | descendant | 12 | 0 |
| h9-31:case-01:0 | all_causes | 12 | 0 |
| h9-31:case-01:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-01:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-01:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-01:4 | descendant | 12 | 0 |
| h9-31:case-02:0 | all_causes | 12 | 0 |
| h9-31:case-02:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-02:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-02:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-02:4 | descendant | 12 | 0 |
| h9-31:case-03:0 | all_causes | 12 | 0 |
| h9-31:case-03:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-03:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-03:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-03:4 | descendant | 12 | 0 |
| h9-31:case-04:0 | all_causes | 12 | 0 |
| h9-31:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-04:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-04:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-04:4 | descendant | 12 | 0 |
| h9-31:case-05:0 | all_causes | 12 | 0 |
| h9-31:case-05:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-05:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-05:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-05:4 | descendant | 12 | 0 |
| h9-31:case-06:0 | all_causes | 12 | 0 |
| h9-31:case-06:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-06:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-06:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-06:4 | descendant | 12 | 0 |
| h9-31:case-07:0 | all_causes | 12 | 0 |
| h9-31:case-07:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-07:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-07:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-07:4 | descendant | 12 | 0 |
| h9-31:case-08:0 | all_causes | 12 | 0 |
| h9-31:case-08:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-08:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-08:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-08:4 | descendant | 12 | 0 |
| h9-31:case-09:0 | all_causes | 12 | 0 |
| h9-31:case-09:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-09:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-09:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-09:4 | descendant | 12 | 0 |
| h9-32:case-00:0 | all_causes | 9 | 0 |
| h9-32:case-00:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-00:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-00:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-00:4 | descendant | 9 | 0 |
| h9-32:case-01:0 | all_causes | 9 | 0 |
| h9-32:case-01:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-01:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-01:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-01:4 | descendant | 9 | 0 |
| h9-32:case-02:0 | all_causes | 9 | 0 |
| h9-32:case-02:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-02:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-02:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-02:4 | descendant | 9 | 0 |
| h9-32:case-03:0 | all_causes | 9 | 0 |
| h9-32:case-03:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-03:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-03:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-03:4 | descendant | 9 | 0 |
| h9-32:case-04:0 | all_causes | 16 | 0 |
| h9-32:case-04:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-04:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-04:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-04:4 | descendant | 9 | 0 |
| h9-32:case-05:0 | all_causes | 9 | 0 |
| h9-32:case-05:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-05:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-05:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-05:4 | descendant | 9 | 0 |
| h9-32:case-06:0 | all_causes | 16 | 0 |
| h9-32:case-06:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-06:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-06:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-06:4 | descendant | 16 | 0 |
| h9-32:case-07:0 | all_causes | 16 | 0 |
| h9-32:case-07:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-07:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-07:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-07:4 | descendant | 9 | 0 |
| h9-32:case-08:0 | all_causes | 16 | 0 |
| h9-32:case-08:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-08:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-08:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-08:4 | descendant | 9 | 0 |
| h9-32:case-09:0 | all_causes | 16 | 0 |
| h9-32:case-09:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-09:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-32:case-09:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-32:case-09:4 | descendant | 9 | 0 |
| h9-33:case-00:0 | all_causes | 12 | 1 |
| h9-33:case-00:1 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-00:2 | hidden_cause, with evidence | 24 | 2 |
| h9-33:case-00:3 | hidden_cause, with evidence | 18 | 1 |
| h9-33:case-00:4 | descendant | 96 | 1 |
| h9-33:case-01:0 | all_causes | 6 | 1 |
| h9-33:case-01:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-33:case-01:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-33:case-01:3 | hidden_cause, with evidence | 96 | 3 |
| h9-33:case-01:4 | descendant | 96 | 2 |
| h9-33:case-02:0 | all_causes | 18 | 1 |
| h9-33:case-02:1 | hidden_cause, no other evidence | 6 | 1 |
| h9-33:case-02:2 | hidden_cause, with evidence | 18 | 1 |
| h9-33:case-02:3 | hidden_cause, no other evidence | 48 | 1 |
| h9-33:case-02:4 | descendant | 24 | 1 |
| h9-33:case-03:0 | all_causes | 48 | 1 |
| h9-33:case-03:1 | hidden_cause, with evidence | 24 | 1 |
| h9-33:case-03:2 | hidden_cause, with evidence | 96 | 3 |
| h9-33:case-03:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-33:case-03:4 | descendant | 18 | 2 |
| h9-33:case-04:0 | all_causes | 48 | 1 |
| h9-33:case-04:1 | hidden_cause, with evidence | 48 | 1 |
| h9-33:case-04:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-33:case-04:3 | hidden_cause, with evidence | 192 | 3 |
| h9-33:case-04:4 | descendant | 48 | 1 |
| h9-33:case-05:0 | all_causes | 48 | 1 |
| h9-33:case-05:1 | hidden_cause, with evidence | 18 | 1 |
| h9-33:case-05:2 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-05:3 | hidden_cause, no other evidence | 48 | 1 |
| h9-33:case-05:4 | descendant | 18 | 1 |
| h9-33:case-06:0 | all_causes | 18 | 1 |
| h9-33:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-33:case-06:2 | hidden_cause, no other evidence | 6 | 1 |
| h9-33:case-06:3 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-06:4 | descendant | 24 | 1 |
| h9-33:case-07:0 | all_causes | 48 | 1 |
| h9-33:case-07:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-33:case-07:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-33:case-07:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-33:case-07:4 | descendant | 384 | 2 |
| h9-33:case-08:0 | all_causes | 24 | 1 |
| h9-33:case-08:1 | hidden_cause, with evidence | 96 | 1 |
| h9-33:case-08:2 | hidden_cause, with evidence | 96 | 1 |
| h9-33:case-08:3 | hidden_cause, no other evidence | 6 | 1 |
| h9-33:case-08:4 | descendant | 48 | 2 |
| h9-33:case-09:0 | all_causes | 48 | 1 |
| h9-33:case-09:1 | hidden_cause, no other evidence | 48 | 1 |
| h9-33:case-09:2 | hidden_cause, with evidence | 24 | 3 |
| h9-33:case-09:3 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-09:4 | descendant | 96 | 2 |
| h9-34:case-00:0 | all_causes | 12 | 0 |
| h9-34:case-00:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-00:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-00:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-00:4 | descendant | 12 | 0 |
| h9-34:case-01:0 | all_causes | 12 | 0 |
| h9-34:case-01:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-01:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-01:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-01:4 | descendant | 12 | 0 |
| h9-34:case-02:0 | all_causes | 12 | 0 |
| h9-34:case-02:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-02:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-02:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-02:4 | descendant | 12 | 0 |
| h9-34:case-03:0 | all_causes | 12 | 0 |
| h9-34:case-03:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-03:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-03:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-03:4 | descendant | 12 | 0 |
| h9-34:case-04:0 | all_causes | 12 | 0 |
| h9-34:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-04:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-04:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-04:4 | descendant | 12 | 0 |
| h9-34:case-05:0 | all_causes | 12 | 0 |
| h9-34:case-05:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-05:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-05:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-05:4 | descendant | 12 | 0 |
| h9-34:case-06:0 | all_causes | 12 | 0 |
| h9-34:case-06:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-06:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-06:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-06:4 | descendant | 12 | 0 |
| h9-34:case-07:0 | all_causes | 12 | 0 |
| h9-34:case-07:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-07:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-07:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-07:4 | descendant | 12 | 0 |
| h9-34:case-08:0 | all_causes | 12 | 0 |
| h9-34:case-08:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-08:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-08:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-08:4 | descendant | 12 | 0 |
| h9-34:case-09:0 | all_causes | 12 | 0 |
| h9-34:case-09:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-09:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-09:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-34:case-09:4 | descendant | 12 | 0 |
| h9-35:case-00:0 | all_causes | 12 | 1 |
| h9-35:case-00:1 | hidden_cause, with evidence | 48 | 1 |
| h9-35:case-00:2 | hidden_cause, with evidence | 12 | 1 |
| h9-35:case-00:3 | hidden_cause, with evidence | 12 | 3 |
| h9-35:case-00:4 | descendant | 12 | 1 |
| h9-35:case-01:0 | all_causes | 12 | 0 |
| h9-35:case-01:1 | hidden_cause, with evidence | 384 | 8 |
| h9-35:case-01:2 | hidden_cause, with evidence | 24 | 2 |
| h9-35:case-01:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-35:case-01:4 | descendant | 48 | 2 |
| h9-35:case-02:0 | all_causes | 96 | 1 |
| h9-35:case-02:1 | hidden_cause, with evidence | 96 | 1 |
| h9-35:case-02:2 | hidden_cause, with evidence | 192 | 5 |
| h9-35:case-02:3 | hidden_cause, with evidence | 96 | 1 |
| h9-35:case-02:4 | descendant | 12 | 0 |
| h9-35:case-03:0 | all_causes | 16 | 0 |
| h9-35:case-03:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-35:case-03:2 | hidden_cause, with evidence | 24 | 3 |
| h9-35:case-03:3 | hidden_cause, with evidence | 96 | 2 |
| h9-35:case-03:4 | descendant | 16 | 1 |
| h9-35:case-04:0 | all_causes | 12 | 1 |
| h9-35:case-04:1 | hidden_cause, with evidence | 12 | 1 |
| h9-35:case-04:2 | hidden_cause, with evidence | 96 | 2 |
| h9-35:case-04:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-35:case-04:4 | descendant | 24 | 1 |
| h9-35:case-05:0 | all_causes | 48 | 1 |
| h9-35:case-05:1 | hidden_cause, with evidence | 48 | 1 |
| h9-35:case-05:2 | hidden_cause, with evidence | 24 | 1 |
| h9-35:case-05:3 | hidden_cause, with evidence | 192 | 4 |
| h9-35:case-05:4 | descendant | 48 | 1 |
| h9-35:case-06:0 | all_causes | 48 | 1 |
| h9-35:case-06:1 | hidden_cause, with evidence | 192 | 4 |
| h9-35:case-06:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-35:case-06:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-35:case-06:4 | descendant | 12 | 0 |
| h9-35:case-07:0 | all_causes | 24 | 1 |
| h9-35:case-07:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-35:case-07:2 | hidden_cause, with evidence | 24 | 1 |
| h9-35:case-07:3 | hidden_cause, with evidence | 96 | 4 |
| h9-35:case-07:4 | descendant | 24 | 1 |
| h9-35:case-08:0 | all_causes | 18 | 1 |
| h9-35:case-08:1 | hidden_cause, with evidence | 24 | 3 |
| h9-35:case-08:2 | hidden_cause, no other evidence | 6 | 1 |
| h9-35:case-08:3 | hidden_cause, with evidence | 144 | 6 |
| h9-35:case-08:4 | descendant | 96 | 4 |
| h9-35:case-09:0 | all_causes | 12 | 1 |
| h9-35:case-09:1 | hidden_cause, no other evidence | 6 | 1 |
| h9-35:case-09:2 | hidden_cause, with evidence | 96 | 4 |
| h9-35:case-09:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-35:case-09:4 | descendant | 24 | 1 |
| h9-36:case-00:0 | all_causes | 6 | 0 |
| h9-36:case-00:1 | hidden_cause, with evidence | 96 | 1 |
| h9-36:case-00:2 | hidden_cause, with evidence | 96 | 1 |
| h9-36:case-00:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-00:4 | descendant | 96 | 1 |
| h9-36:case-01:0 | all_causes | 8 | 0 |
| h9-36:case-01:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-01:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-01:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-36:case-01:4 | descendant | 12 | 1 |
| h9-36:case-02:0 | all_causes | 8 | 1 |
| h9-36:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-02:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-02:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-02:4 | descendant | 8 | 0 |
| h9-36:case-03:0 | all_causes | 24 | 1 |
| h9-36:case-03:1 | hidden_cause, with evidence | 24 | 1 |
| h9-36:case-03:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-03:3 | hidden_cause, with evidence | 24 | 1 |
| h9-36:case-03:4 | descendant | 8 | 0 |
| h9-36:case-04:0 | all_causes | 8 | 0 |
| h9-36:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-04:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-04:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-04:4 | descendant | 6 | 0 |
| h9-36:case-05:0 | all_causes | 6 | 0 |
| h9-36:case-05:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-05:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-05:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-05:4 | descendant | 96 | 1 |
| h9-36:case-06:0 | all_causes | 8 | 0 |
| h9-36:case-06:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-06:2 | hidden_cause, no other evidence | 8 | 1 |
| h9-36:case-06:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-36:case-06:4 | descendant | 48 | 1 |
| h9-36:case-07:0 | all_causes | 6 | 0 |
| h9-36:case-07:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-07:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-07:3 | hidden_cause, with evidence | 24 | 1 |
| h9-36:case-07:4 | descendant | 24 | 1 |
| h9-36:case-08:0 | all_causes | 12 | 1 |
| h9-36:case-08:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-08:2 | hidden_cause, with evidence | 24 | 1 |
| h9-36:case-08:3 | hidden_cause, with evidence | 12 | 1 |
| h9-36:case-08:4 | descendant | 24 | 1 |
| h9-36:case-09:0 | all_causes | 8 | 1 |
| h9-36:case-09:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-09:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-36:case-09:3 | hidden_cause, with evidence | 12 | 0 |
| h9-36:case-09:4 | descendant | 96 | 1 |
| h9-37:case-00:0 | all_causes | 512 | 0 |
| h9-37:case-00:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-37:case-00:2 | hidden_cause, no other evidence | 32 | 0 |
| h9-37:case-00:3 | hidden_cause, with evidence | 12 | 1 |
| h9-37:case-00:4 | descendant | 8 | 1 |
| h9-37:case-01:0 | all_causes | 48 | 1 |
| h9-37:case-01:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-37:case-01:2 | hidden_cause, no other evidence | 8 | 1 |
| h9-37:case-01:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-37:case-01:4 | descendant | 128 | 0 |
| h9-37:case-02:0 | all_causes | 12 | 1 |
| h9-37:case-02:1 | hidden_cause, no other evidence | 32 | 0 |
| h9-37:case-02:2 | hidden_cause, with evidence | 128 | 0 |
| h9-37:case-02:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-37:case-02:4 | descendant | 8 | 1 |
| h9-37:case-03:0 | all_causes | 8 | 0 |
| h9-37:case-03:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-37:case-03:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-03:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-03:4 | descendant | 8 | 0 |
| h9-37:case-04:0 | all_causes | 128 | 0 |
| h9-37:case-04:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-04:2 | hidden_cause, with evidence | 48 | 1 |
| h9-37:case-04:3 | hidden_cause, with evidence | 128 | 0 |
| h9-37:case-04:4 | descendant | 32 | 0 |
| h9-37:case-05:0 | all_causes | 8 | 1 |
| h9-37:case-05:1 | hidden_cause, with evidence | 24 | 1 |
| h9-37:case-05:2 | hidden_cause, with evidence | 12 | 1 |
| h9-37:case-05:3 | hidden_cause, with evidence | 2,048 | 0 |
| h9-37:case-05:4 | descendant | 24 | 1 |
| h9-37:case-06:0 | all_causes | 8 | 0 |
| h9-37:case-06:1 | hidden_cause, with evidence | 48 | 1 |
| h9-37:case-06:2 | hidden_cause, no other evidence | 8 | 1 |
| h9-37:case-06:3 | hidden_cause, with evidence | 32 | 0 |
| h9-37:case-06:4 | descendant | 8 | 0 |
| h9-37:case-07:0 | all_causes | 8 | 1 |
| h9-37:case-07:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-37:case-07:2 | hidden_cause, with evidence | 12 | 1 |
| h9-37:case-07:3 | hidden_cause, no other evidence | 8 | 1 |
| h9-37:case-07:4 | descendant | 12 | 1 |
| h9-37:case-08:0 | all_causes | 8 | 0 |
| h9-37:case-08:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-08:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-08:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-08:4 | descendant | 24 | 1 |
| h9-37:case-09:0 | all_causes | 8 | 0 |
| h9-37:case-09:1 | hidden_cause, with evidence | 192 | 1 |
| h9-37:case-09:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-09:3 | hidden_cause, with evidence | 128 | 0 |
| h9-37:case-09:4 | descendant | 24 | 1 |
| h9-38:case-00:0 | all_causes | 8 | 0 |
| h9-38:case-00:1 | hidden_cause, with evidence | 48 | 1 |
| h9-38:case-00:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-00:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-00:4 | descendant | 8 | 0 |
| h9-38:case-01:0 | all_causes | 18 | 1 |
| h9-38:case-01:1 | hidden_cause, no other evidence | 18 | 1 |
| h9-38:case-01:2 | hidden_cause, with evidence | 18 | 1 |
| h9-38:case-01:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-01:4 | descendant | 18 | 1 |
| h9-38:case-02:0 | all_causes | 8 | 0 |
| h9-38:case-02:1 | hidden_cause, no other evidence | 18 | 1 |
| h9-38:case-02:2 | hidden_cause, with evidence | 24 | 1 |
| h9-38:case-02:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-02:4 | descendant | 48 | 1 |
| h9-38:case-03:0 | all_causes | 18 | 1 |
| h9-38:case-03:1 | hidden_cause, with evidence | 48 | 1 |
| h9-38:case-03:2 | hidden_cause, with evidence | 48 | 1 |
| h9-38:case-03:3 | hidden_cause, no other evidence | 18 | 1 |
| h9-38:case-03:4 | descendant | 48 | 1 |
| h9-38:case-04:0 | all_causes | 18 | 1 |
| h9-38:case-04:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-04:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-04:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-38:case-04:4 | descendant | 8 | 0 |
| h9-38:case-05:0 | all_causes | 8 | 0 |
| h9-38:case-05:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-05:2 | hidden_cause, with evidence | 18 | 1 |
| h9-38:case-05:3 | hidden_cause, no other evidence | 18 | 1 |
| h9-38:case-05:4 | descendant | 18 | 1 |
| h9-38:case-06:0 | all_causes | 18 | 1 |
| h9-38:case-06:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-06:2 | hidden_cause, with evidence | 24 | 1 |
| h9-38:case-06:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-06:4 | descendant | 8 | 0 |
| h9-38:case-07:0 | all_causes | 8 | 0 |
| h9-38:case-07:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-07:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-07:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-38:case-07:4 | descendant | 8 | 0 |
| h9-38:case-08:0 | all_causes | 18 | 1 |
| h9-38:case-08:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-08:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-08:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-08:4 | descendant | 18 | 1 |
| h9-38:case-09:0 | all_causes | 18 | 1 |
| h9-38:case-09:1 | hidden_cause, no other evidence | 48 | 1 |
| h9-38:case-09:2 | hidden_cause, with evidence | 48 | 1 |
| h9-38:case-09:3 | hidden_cause, with evidence | 18 | 1 |
| h9-38:case-09:4 | descendant | 18 | 1 |
| h9-39:case-00:0 | all_causes | 192 | 1 |
| h9-39:case-00:1 | hidden_cause, with evidence | 48 | 1 |
| h9-39:case-00:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-00:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-00:4 | descendant | 24 | 1 |
| h9-39:case-01:0 | all_causes | 192 | 1 |
| h9-39:case-01:1 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-01:2 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-01:3 | hidden_cause, with evidence | 384 | 1 |
| h9-39:case-01:4 | descendant | 384 | 1 |
| h9-39:case-02:0 | all_causes | 48 | 1 |
| h9-39:case-02:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-02:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-39:case-02:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-39:case-02:4 | descendant | 384 | 1 |
| h9-39:case-03:0 | all_causes | 96 | 1 |
| h9-39:case-03:1 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-03:2 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-03:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-03:4 | descendant | 192 | 1 |
| h9-39:case-04:0 | all_causes | 16 | 0 |
| h9-39:case-04:1 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-04:2 | hidden_cause, no other evidence | 192 | 1 |
| h9-39:case-04:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-04:4 | descendant | 192 | 1 |
| h9-39:case-05:0 | all_causes | 384 | 1 |
| h9-39:case-05:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-05:2 | hidden_cause, with evidence | 384 | 1 |
| h9-39:case-05:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-05:4 | descendant | 16 | 0 |
| h9-39:case-06:0 | all_causes | 384 | 1 |
| h9-39:case-06:1 | hidden_cause, with evidence | 384 | 1 |
| h9-39:case-06:2 | hidden_cause, with evidence | 384 | 1 |
| h9-39:case-06:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-06:4 | descendant | 384 | 1 |
| h9-39:case-07:0 | all_causes | 16 | 0 |
| h9-39:case-07:1 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-07:2 | hidden_cause, with evidence | 48 | 1 |
| h9-39:case-07:3 | hidden_cause, no other evidence | 768 | 1 |
| h9-39:case-07:4 | descendant | 96 | 1 |
| h9-39:case-08:0 | all_causes | 24 | 1 |
| h9-39:case-08:1 | hidden_cause, with evidence | 192 | 1 |
| h9-39:case-08:2 | hidden_cause, with evidence | 192 | 1 |
| h9-39:case-08:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-08:4 | descendant | 192 | 1 |
| h9-39:case-09:0 | all_causes | 768 | 1 |
| h9-39:case-09:1 | hidden_cause, with evidence | 768 | 1 |
| h9-39:case-09:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-09:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-39:case-09:4 | descendant | 768 | 1 |
| h9-40:case-00:0 | all_causes | 64 | 0 |
| h9-40:case-00:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-40:case-00:2 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-00:3 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-00:4 | descendant | 64 | 0 |
| h9-40:case-01:0 | all_causes | 64 | 0 |
| h9-40:case-01:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-01:2 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-01:3 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-01:4 | descendant | 64 | 0 |
| h9-40:case-02:0 | all_causes | 64 | 0 |
| h9-40:case-02:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-02:2 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-02:3 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-02:4 | descendant | 64 | 0 |
| h9-40:case-03:0 | all_causes | 64 | 0 |
| h9-40:case-03:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-03:2 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-03:3 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-03:4 | descendant | 64 | 0 |
| h9-40:case-04:0 | all_causes | 64 | 0 |
| h9-40:case-04:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-04:2 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-04:3 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-04:4 | descendant | 64 | 0 |
| h9-40:case-05:0 | all_causes | 12 | 0 |
| h9-40:case-05:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-05:2 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-05:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-40:case-05:4 | descendant | 64 | 0 |
| h9-40:case-06:0 | all_causes | 64 | 0 |
| h9-40:case-06:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-06:2 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-06:3 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-06:4 | descendant | 64 | 0 |
| h9-40:case-07:0 | all_causes | 12 | 0 |
| h9-40:case-07:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-40:case-07:2 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-07:3 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-07:4 | descendant | 64 | 0 |
| h9-40:case-08:0 | all_causes | 64 | 0 |
| h9-40:case-08:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-08:2 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-08:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-40:case-08:4 | descendant | 64 | 0 |
| h9-40:case-09:0 | all_causes | 64 | 0 |
| h9-40:case-09:1 | hidden_cause, with evidence | 64 | 0 |
| h9-40:case-09:2 | hidden_cause, no other evidence | 64 | 0 |
| h9-40:case-09:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-40:case-09:4 | descendant | 64 | 0 |
| h9-41:case-00:0 | all_causes | 12 | 0 |
| h9-41:case-00:1 | hidden_cause, with evidence | 13,122 | 0 |
| h9-41:case-00:2 | hidden_cause, with evidence | 1,458 | 0 |
| h9-41:case-00:3 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-00:4 | descendant | 13,122 | 0 |
| h9-41:case-01:0 | all_causes | 12 | 0 |
| h9-41:case-01:1 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-01:2 | hidden_cause, with evidence | 162 | 0 |
| h9-41:case-01:3 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-01:4 | descendant | 13,122 | 0 |
| h9-41:case-02:0 | all_causes | 12 | 0 |
| h9-41:case-02:1 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-02:2 | hidden_cause, with evidence | 18 | 0 |
| h9-41:case-02:3 | hidden_cause, with evidence | 162 | 0 |
| h9-41:case-02:4 | descendant | 54 | 0 |
| h9-41:case-03:0 | all_causes | 12 | 0 |
| h9-41:case-03:1 | hidden_cause, with evidence | 13,122 | 0 |
| h9-41:case-03:2 | hidden_cause, with evidence | 18 | 0 |
| h9-41:case-03:3 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-03:4 | descendant | 13,122 | 0 |
| h9-41:case-04:0 | all_causes | 12 | 0 |
| h9-41:case-04:1 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-04:2 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-04:3 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-04:4 | descendant | 1,458 | 0 |
| h9-41:case-05:0 | all_causes | 12 | 0 |
| h9-41:case-05:1 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-05:2 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-05:3 | hidden_cause, with evidence | 13,122 | 0 |
| h9-41:case-05:4 | descendant | 4,374 | 0 |
| h9-41:case-06:0 | all_causes | 12 | 0 |
| h9-41:case-06:1 | hidden_cause, with evidence | 162 | 0 |
| h9-41:case-06:2 | hidden_cause, with evidence | 4,374 | 0 |
| h9-41:case-06:3 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-06:4 | descendant | 162 | 0 |
| h9-41:case-07:0 | all_causes | 12 | 0 |
| h9-41:case-07:1 | hidden_cause, with evidence | 54 | 0 |
| h9-41:case-07:2 | hidden_cause, with evidence | 1,458 | 0 |
| h9-41:case-07:3 | hidden_cause, with evidence | 4,374 | 0 |
| h9-41:case-07:4 | descendant | 1,458 | 0 |
| h9-41:case-08:0 | all_causes | 162 | 0 |
| h9-41:case-08:1 | hidden_cause, with evidence | 1,458 | 0 |
| h9-41:case-08:2 | hidden_cause, with evidence | 162 | 0 |
| h9-41:case-08:3 | hidden_cause, with evidence | 4,374 | 0 |
| h9-41:case-08:4 | descendant | 6 | 0 |
| h9-41:case-09:0 | all_causes | 162 | 0 |
| h9-41:case-09:1 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-09:2 | hidden_cause, with evidence | 486 | 0 |
| h9-41:case-09:3 | hidden_cause, no other evidence | 18 | 0 |
| h9-41:case-09:4 | descendant | 486 | 0 |

## Engine used

- core: `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/core/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest 7470ce6908f8a8a56c3d875477024b9dabbbbb138296600d3efe1038e4257b25); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/mebn/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest e9ba35801f62ca2bb2660bcd8185c98e979f1e11d228e06283580bdb50d4461c); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/learning/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest 2c0cca569c66b25ba7e740f5a6a4e479e9467125a3d2c3d72e534cb89af36c73)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

Largest number of states of any attribute in these worlds: 4 (h9-22:A1); the limit is 10 (R29).
