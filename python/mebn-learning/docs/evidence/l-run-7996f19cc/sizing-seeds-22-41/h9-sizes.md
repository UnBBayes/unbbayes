# H9 largest clique per query, triangulated before inference

Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. 1000 queries; 1000 sized, 0 could not be built or sized (an error row has the reason).

| limit L (cells) | queries with a largest clique above L | share |
|---|---|---|
| 1,048,576 | 1 | 0.1% |
| 10,000,000 | 0 | 0.0% |
| 100,000,000 | 0 | 0.0% |
| 1,000,000,000 | 0 | 0.0% |

Largest of all: 4,194,304 cells.

| query | kind | largest clique (cells) | hub counts in the SSBN |
|---|---|---|---|
| h9-22:case-00:0 | all_causes | 18 | 1 |
| h9-22:case-00:1 | hidden_cause, with evidence | 288 | 5 |
| h9-22:case-00:2 | hidden_cause, with evidence | 96 | 2 |
| h9-22:case-00:3 | hidden_cause, with evidence | 96 | 1 |
| h9-22:case-00:4 | descendant | 24 | 3 |
| h9-22:case-01:0 | all_causes | 24 | 1 |
| h9-22:case-01:1 | hidden_cause, with evidence | 36 | 2 |
| h9-22:case-01:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-22:case-01:3 | hidden_cause, with evidence | 96 | 1 |
| h9-22:case-01:4 | descendant | 48 | 3 |
| h9-22:case-02:0 | all_causes | 384 | 1 |
| h9-22:case-02:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-02:2 | hidden_cause, no other evidence | 16 | 1 |
| h9-22:case-02:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-22:case-02:4 | descendant | 6 | 0 |
| h9-22:case-03:0 | all_causes | 96 | 1 |
| h9-22:case-03:1 | hidden_cause, with evidence | 3,456 | 9 |
| h9-22:case-03:2 | hidden_cause, with evidence | 36 | 1 |
| h9-22:case-03:3 | hidden_cause, with evidence | 96 | 1 |
| h9-22:case-03:4 | descendant | 24 | 1 |
| h9-22:case-04:0 | all_causes | 48 | 1 |
| h9-22:case-04:1 | hidden_cause, with evidence | 48 | 3 |
| h9-22:case-04:2 | hidden_cause, with evidence | 72 | 2 |
| h9-22:case-04:3 | hidden_cause, with evidence | 96 | 1 |
| h9-22:case-04:4 | descendant | 24 | 3 |
| h9-22:case-05:0 | all_causes | 4 | 0 |
| h9-22:case-05:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-22:case-05:2 | hidden_cause, with evidence | 192 | 3 |
| h9-22:case-05:3 | hidden_cause, with evidence | 96 | 2 |
| h9-22:case-05:4 | descendant | 6 | 0 |
| h9-22:case-06:0 | all_causes | 18 | 0 |
| h9-22:case-06:1 | hidden_cause, with evidence | 16 | 1 |
| h9-22:case-06:2 | hidden_cause, no other evidence | 16 | 1 |
| h9-22:case-06:3 | hidden_cause, with evidence | 324 | 2 |
| h9-22:case-06:4 | descendant | 96 | 1 |
| h9-22:case-07:0 | all_causes | 768 | 1 |
| h9-22:case-07:1 | hidden_cause, with evidence | 48 | 2 |
| h9-22:case-07:2 | hidden_cause, with evidence | 192 | 3 |
| h9-22:case-07:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-22:case-07:4 | descendant | 192 | 1 |
| h9-22:case-08:0 | all_causes | 768 | 1 |
| h9-22:case-08:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-22:case-08:2 | hidden_cause, with evidence | 96 | 2 |
| h9-22:case-08:3 | hidden_cause, with evidence | 36 | 1 |
| h9-22:case-08:4 | descendant | 96 | 1 |
| h9-22:case-09:0 | all_causes | 4 | 0 |
| h9-22:case-09:1 | hidden_cause, with evidence | 384 | 4 |
| h9-22:case-09:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-22:case-09:3 | hidden_cause, with evidence | 192 | 1 |
| h9-22:case-09:4 | descendant | 192 | 2 |
| h9-23:case-00:0 | all_causes | 9 | 0 |
| h9-23:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-00:2 | hidden_cause, with evidence | 48 | 1 |
| h9-23:case-00:3 | hidden_cause, with evidence | 13,122 | 0 |
| h9-23:case-00:4 | descendant | 24 | 1 |
| h9-23:case-01:0 | all_causes | 12 | 1 |
| h9-23:case-01:1 | hidden_cause, with evidence | 24 | 2 |
| h9-23:case-01:2 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-01:3 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-01:4 | descendant | 24 | 1 |
| h9-23:case-02:0 | all_causes | 9 | 0 |
| h9-23:case-02:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-02:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-02:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-23:case-02:4 | descendant | 27 | 1 |
| h9-23:case-03:0 | all_causes | 9 | 0 |
| h9-23:case-03:1 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-03:2 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-03:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-03:4 | descendant | 48 | 1 |
| h9-23:case-04:0 | all_causes | 27 | 0 |
| h9-23:case-04:1 | hidden_cause, with evidence | 27 | 0 |
| h9-23:case-04:2 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-04:3 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-04:4 | descendant | 48 | 1 |
| h9-23:case-05:0 | all_causes | 13,122 | 0 |
| h9-23:case-05:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-05:2 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-05:3 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-05:4 | descendant | 48 | 2 |
| h9-23:case-06:0 | all_causes | 9 | 0 |
| h9-23:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-06:2 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-06:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-06:4 | descendant | 13,122 | 0 |
| h9-23:case-07:0 | all_causes | 9 | 0 |
| h9-23:case-07:1 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-07:2 | hidden_cause, with evidence | 24 | 1 |
| h9-23:case-07:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-07:4 | descendant | 27 | 1 |
| h9-23:case-08:0 | all_causes | 27 | 0 |
| h9-23:case-08:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-08:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-23:case-08:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-08:4 | descendant | 13,122 | 0 |
| h9-23:case-09:0 | all_causes | 9 | 0 |
| h9-23:case-09:1 | hidden_cause, with evidence | 48 | 2 |
| h9-23:case-09:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-09:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-23:case-09:4 | descendant | 48 | 2 |
| h9-24:case-00:0 | all_causes | 24 | 1 |
| h9-24:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-24:case-00:2 | hidden_cause, with evidence | 24 | 1 |
| h9-24:case-00:3 | hidden_cause, with evidence | 384 | 2 |
| h9-24:case-00:4 | descendant | 288 | 2 |
| h9-24:case-01:0 | all_causes | 96 | 2 |
| h9-24:case-01:1 | hidden_cause, with evidence | 96 | 2 |
| h9-24:case-01:2 | hidden_cause, with evidence | 2,304 | 4 |
| h9-24:case-01:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-24:case-01:4 | descendant | 768 | 3 |
| h9-24:case-02:0 | all_causes | 192 | 1 |
| h9-24:case-02:1 | hidden_cause, no other evidence | 18 | 0 |
| h9-24:case-02:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-24:case-02:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-24:case-02:4 | descendant | 192 | 3 |
| h9-24:case-03:0 | all_causes | 96 | 2 |
| h9-24:case-03:1 | hidden_cause, with evidence | 192 | 3 |
| h9-24:case-03:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-24:case-03:3 | hidden_cause, with evidence | 24 | 1 |
| h9-24:case-03:4 | descendant | 32 | 2 |
| h9-24:case-04:0 | all_causes | 48 | 2 |
| h9-24:case-04:1 | hidden_cause, with evidence | 48 | 3 |
| h9-24:case-04:2 | hidden_cause, with evidence | 48 | 1 |
| h9-24:case-04:3 | hidden_cause, with evidence | 96 | 2 |
| h9-24:case-04:4 | descendant | 48 | 1 |
| h9-24:case-05:0 | all_causes | 36 | 2 |
| h9-24:case-05:1 | hidden_cause, with evidence | 72 | 2 |
| h9-24:case-05:2 | hidden_cause, with evidence | 24 | 1 |
| h9-24:case-05:3 | hidden_cause, with evidence | 96 | 3 |
| h9-24:case-05:4 | descendant | 96 | 1 |
| h9-24:case-06:0 | all_causes | 18 | 0 |
| h9-24:case-06:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-24:case-06:2 | hidden_cause, with evidence | 192 | 2 |
| h9-24:case-06:3 | hidden_cause, no other evidence | 18 | 0 |
| h9-24:case-06:4 | descendant | 192 | 3 |
| h9-24:case-07:0 | all_causes | 96 | 2 |
| h9-24:case-07:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-24:case-07:2 | hidden_cause, with evidence | 96 | 3 |
| h9-24:case-07:3 | hidden_cause, with evidence | 96 | 3 |
| h9-24:case-07:4 | descendant | 192 | 3 |
| h9-24:case-08:0 | all_causes | 144 | 2 |
| h9-24:case-08:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-24:case-08:2 | hidden_cause, with evidence | 384 | 3 |
| h9-24:case-08:3 | hidden_cause, with evidence | 32 | 2 |
| h9-24:case-08:4 | descendant | 1,152 | 2 |
| h9-24:case-09:0 | all_causes | 18 | 0 |
| h9-24:case-09:1 | hidden_cause, with evidence | 192 | 3 |
| h9-24:case-09:2 | hidden_cause, with evidence | 32 | 2 |
| h9-24:case-09:3 | hidden_cause, with evidence | 192 | 3 |
| h9-24:case-09:4 | descendant | 288 | 2 |
| h9-25:case-00:0 | all_causes | 12 | 2 |
| h9-25:case-00:1 | hidden_cause, with evidence | 2,304 | 3 |
| h9-25:case-00:2 | hidden_cause, with evidence | 147,456 | 6 |
| h9-25:case-00:3 | hidden_cause, with evidence | 288 | 8 |
| h9-25:case-00:4 | descendant | 384 | 4 |
| h9-25:case-01:0 | all_causes | 4 | 0 |
| h9-25:case-01:1 | hidden_cause, with evidence | 331,776 | 16 |
| h9-25:case-01:2 | hidden_cause, with evidence | 288 | 5 |
| h9-25:case-01:3 | hidden_cause, with evidence | 288 | 10 |
| h9-25:case-01:4 | descendant | 1,152 | 6 |
| h9-25:case-02:0 | all_causes | 48 | 2 |
| h9-25:case-02:1 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-02:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-25:case-02:3 | hidden_cause, with evidence | 4,608 | 7 |
| h9-25:case-02:4 | descendant | 96 | 4 |
| h9-25:case-03:0 | all_causes | 12 | 2 |
| h9-25:case-03:1 | hidden_cause, with evidence | 288 | 8 |
| h9-25:case-03:2 | hidden_cause, with evidence | 110,592 | 11 |
| h9-25:case-03:3 | hidden_cause, with evidence | 48 | 3 |
| h9-25:case-03:4 | descendant | 144 | 2 |
| h9-25:case-04:0 | all_causes | 48 | 2 |
| h9-25:case-04:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-25:case-04:2 | hidden_cause, with evidence | 288 | 4 |
| h9-25:case-04:3 | hidden_cause, with evidence | 9,216 | 7 |
| h9-25:case-04:4 | descendant | 72 | 3 |
| h9-25:case-05:0 | all_causes | 48 | 2 |
| h9-25:case-05:1 | hidden_cause, with evidence | 384 | 2 |
| h9-25:case-05:2 | hidden_cause, with evidence | 147,456 | 8 |
| h9-25:case-05:3 | hidden_cause, with evidence | 192 | 9 |
| h9-25:case-05:4 | descendant | 1,152 | 6 |
| h9-25:case-06:0 | all_causes | 96 | 2 |
| h9-25:case-06:1 | hidden_cause, with evidence | 96 | 2 |
| h9-25:case-06:2 | hidden_cause, with evidence | 12 | 2 |
| h9-25:case-06:3 | hidden_cause, with evidence | 9,216 | 10 |
| h9-25:case-06:4 | descendant | 192 | 3 |
| h9-25:case-07:0 | all_causes | 96 | 1 |
| h9-25:case-07:1 | hidden_cause, with evidence | 24 | 2 |
| h9-25:case-07:2 | hidden_cause, with evidence | 288 | 7 |
| h9-25:case-07:3 | hidden_cause, with evidence | 4,608 | 7 |
| h9-25:case-07:4 | descendant | 96 | 5 |
| h9-25:case-08:0 | all_causes | 48 | 1 |
| h9-25:case-08:1 | hidden_cause, with evidence | 288 | 7 |
| h9-25:case-08:2 | hidden_cause, with evidence | 288 | 3 |
| h9-25:case-08:3 | hidden_cause, with evidence | 24 | 1 |
| h9-25:case-08:4 | descendant | 96 | 5 |
| h9-25:case-09:0 | all_causes | 96 | 2 |
| h9-25:case-09:1 | hidden_cause, with evidence | 27,648 | 11 |
| h9-25:case-09:2 | hidden_cause, with evidence | 9,216 | 10 |
| h9-25:case-09:3 | hidden_cause, with evidence | 288 | 7 |
| h9-25:case-09:4 | descendant | 96 | 4 |
| h9-26:case-00:0 | all_causes | 8 | 0 |
| h9-26:case-00:1 | hidden_cause, with evidence | 1,024 | 1 |
| h9-26:case-00:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-00:3 | hidden_cause, with evidence | 1,024 | 1 |
| h9-26:case-00:4 | descendant | 24 | 1 |
| h9-26:case-01:0 | all_causes | 16 | 0 |
| h9-26:case-01:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-01:2 | hidden_cause, with evidence | 1,024 | 2 |
| h9-26:case-01:3 | hidden_cause, with evidence | 48 | 3 |
| h9-26:case-01:4 | descendant | 1,024 | 0 |
| h9-26:case-02:0 | all_causes | 24 | 3 |
| h9-26:case-02:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-02:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-02:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-02:4 | descendant | 512 | 0 |
| h9-26:case-03:0 | all_causes | 8 | 0 |
| h9-26:case-03:1 | hidden_cause, with evidence | 1,024 | 0 |
| h9-26:case-03:2 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-03:3 | hidden_cause, with evidence | 12 | 1 |
| h9-26:case-03:4 | descendant | 24 | 1 |
| h9-26:case-04:0 | all_causes | 8 | 0 |
| h9-26:case-04:1 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-04:2 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-04:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-04:4 | descendant | 2,048 | 1 |
| h9-26:case-05:0 | all_causes | 16 | 0 |
| h9-26:case-05:1 | hidden_cause, with evidence | 1,024 | 1 |
| h9-26:case-05:2 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-05:3 | hidden_cause, with evidence | 1,024 | 1 |
| h9-26:case-05:4 | descendant | 2,048 | 1 |
| h9-26:case-06:0 | all_causes | 24 | 2 |
| h9-26:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-06:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-06:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-06:4 | descendant | 24 | 1 |
| h9-26:case-07:0 | all_causes | 16 | 0 |
| h9-26:case-07:1 | hidden_cause, with evidence | 48 | 1 |
| h9-26:case-07:2 | hidden_cause, with evidence | 12 | 1 |
| h9-26:case-07:3 | hidden_cause, with evidence | 48 | 1 |
| h9-26:case-07:4 | descendant | 1,024 | 0 |
| h9-26:case-08:0 | all_causes | 12 | 0 |
| h9-26:case-08:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-08:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-08:3 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-08:4 | descendant | 24 | 1 |
| h9-26:case-09:0 | all_causes | 16 | 0 |
| h9-26:case-09:1 | hidden_cause, with evidence | 24 | 1 |
| h9-26:case-09:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-09:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-26:case-09:4 | descendant | 24 | 1 |
| h9-27:case-00:0 | all_causes | 24 | 1 |
| h9-27:case-00:1 | hidden_cause, with evidence | 64 | 0 |
| h9-27:case-00:2 | hidden_cause, with evidence | 48 | 1 |
| h9-27:case-00:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-27:case-00:4 | descendant | 8 | 0 |
| h9-27:case-01:0 | all_causes | 6 | 0 |
| h9-27:case-01:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-01:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-01:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-01:4 | descendant | 12 | 1 |
| h9-27:case-02:0 | all_causes | 8 | 1 |
| h9-27:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-02:2 | hidden_cause, no other evidence | 32 | 0 |
| h9-27:case-02:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-02:4 | descendant | 32 | 0 |
| h9-27:case-03:0 | all_causes | 6 | 0 |
| h9-27:case-03:1 | hidden_cause, with evidence | 32 | 0 |
| h9-27:case-03:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-03:3 | hidden_cause, with evidence | 8 | 0 |
| h9-27:case-03:4 | descendant | 64 | 0 |
| h9-27:case-04:0 | all_causes | 16 | 0 |
| h9-27:case-04:1 | hidden_cause, with evidence | 12 | 1 |
| h9-27:case-04:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-27:case-04:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-04:4 | descendant | 32 | 0 |
| h9-27:case-05:0 | all_causes | 16 | 0 |
| h9-27:case-05:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-05:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-05:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-05:4 | descendant | 32 | 0 |
| h9-27:case-06:0 | all_causes | 8 | 1 |
| h9-27:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-27:case-06:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-06:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-06:4 | descendant | 8 | 0 |
| h9-27:case-07:0 | all_causes | 8 | 0 |
| h9-27:case-07:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-07:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-07:3 | hidden_cause, with evidence | 32 | 0 |
| h9-27:case-07:4 | descendant | 16 | 0 |
| h9-27:case-08:0 | all_causes | 8 | 0 |
| h9-27:case-08:1 | hidden_cause, with evidence | 32 | 0 |
| h9-27:case-08:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-27:case-08:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-27:case-08:4 | descendant | 32 | 0 |
| h9-27:case-09:0 | all_causes | 6 | 0 |
| h9-27:case-09:1 | hidden_cause, with evidence | 64 | 0 |
| h9-27:case-09:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-27:case-09:3 | hidden_cause, with evidence | 64 | 0 |
| h9-27:case-09:4 | descendant | 64 | 0 |
| h9-28:case-00:0 | all_causes | 54 | 0 |
| h9-28:case-00:1 | hidden_cause, with evidence | 96 | 1 |
| h9-28:case-00:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-00:3 | hidden_cause, with evidence | 32 | 1 |
| h9-28:case-00:4 | descendant | 4,194,304 | 1 |
| h9-28:case-01:0 | all_causes | 6 | 0 |
| h9-28:case-01:1 | hidden_cause, with evidence | 18 | 0 |
| h9-28:case-01:2 | hidden_cause, with evidence | 12 | 1 |
| h9-28:case-01:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-28:case-01:4 | descendant | 4 | 0 |
| h9-28:case-02:0 | all_causes | 54 | 0 |
| h9-28:case-02:1 | hidden_cause, with evidence | 72 | 1 |
| h9-28:case-02:2 | hidden_cause, with evidence | 8,192 | 0 |
| h9-28:case-02:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-28:case-02:4 | descendant | 32 | 2 |
| h9-28:case-03:0 | all_causes | 48 | 1 |
| h9-28:case-03:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-28:case-03:2 | hidden_cause, with evidence | 96 | 1 |
| h9-28:case-03:3 | hidden_cause, with evidence | 96 | 1 |
| h9-28:case-03:4 | descendant | 48 | 1 |
| h9-28:case-04:0 | all_causes | 8 | 0 |
| h9-28:case-04:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-28:case-04:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-28:case-04:3 | hidden_cause, with evidence | 16 | 1 |
| h9-28:case-04:4 | descendant | 2,048 | 0 |
| h9-28:case-05:0 | all_causes | 32 | 1 |
| h9-28:case-05:1 | hidden_cause, with evidence | 16 | 1 |
| h9-28:case-05:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-28:case-05:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-28:case-05:4 | descendant | 2,048 | 0 |
| h9-28:case-06:0 | all_causes | 48 | 1 |
| h9-28:case-06:1 | hidden_cause, with evidence | 96 | 2 |
| h9-28:case-06:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-06:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-28:case-06:4 | descendant | 8,192 | 0 |
| h9-28:case-07:0 | all_causes | 6 | 0 |
| h9-28:case-07:1 | hidden_cause, with evidence | 48 | 1 |
| h9-28:case-07:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-28:case-07:3 | hidden_cause, with evidence | 8 | 0 |
| h9-28:case-07:4 | descendant | 2,048 | 0 |
| h9-28:case-08:0 | all_causes | 24 | 1 |
| h9-28:case-08:1 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-08:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-28:case-08:3 | hidden_cause, with evidence | 32 | 1 |
| h9-28:case-08:4 | descendant | 48 | 2 |
| h9-28:case-09:0 | all_causes | 24 | 1 |
| h9-28:case-09:1 | hidden_cause, with evidence | 1,048,576 | 1 |
| h9-28:case-09:2 | hidden_cause, with evidence | 24 | 1 |
| h9-28:case-09:3 | hidden_cause, with evidence | 48 | 1 |
| h9-28:case-09:4 | descendant | 6 | 0 |
| h9-29:case-00:0 | all_causes | 8 | 0 |
| h9-29:case-00:1 | hidden_cause, with evidence | 96 | 1 |
| h9-29:case-00:2 | hidden_cause, with evidence | 512 | 3 |
| h9-29:case-00:3 | hidden_cause, with evidence | 24 | 1 |
| h9-29:case-00:4 | descendant | 6 | 0 |
| h9-29:case-01:0 | all_causes | 6 | 0 |
| h9-29:case-01:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-29:case-01:2 | hidden_cause, with evidence | 512 | 3 |
| h9-29:case-01:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-01:4 | descendant | 8 | 0 |
| h9-29:case-02:0 | all_causes | 24 | 1 |
| h9-29:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-29:case-02:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-02:3 | hidden_cause, no other evidence | 48 | 1 |
| h9-29:case-02:4 | descendant | 512 | 3 |
| h9-29:case-03:0 | all_causes | 6 | 0 |
| h9-29:case-03:1 | hidden_cause, with evidence | 768 | 3 |
| h9-29:case-03:2 | hidden_cause, with evidence | 384 | 1 |
| h9-29:case-03:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-29:case-03:4 | descendant | 384 | 1 |
| h9-29:case-04:0 | all_causes | 6 | 0 |
| h9-29:case-04:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-29:case-04:2 | hidden_cause, with evidence | 192 | 1 |
| h9-29:case-04:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-29:case-04:4 | descendant | 192 | 1 |
| h9-29:case-05:0 | all_causes | 96 | 1 |
| h9-29:case-05:1 | hidden_cause, with evidence | 24 | 1 |
| h9-29:case-05:2 | hidden_cause, with evidence | 512 | 2 |
| h9-29:case-05:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-29:case-05:4 | descendant | 96 | 1 |
| h9-29:case-06:0 | all_causes | 6 | 0 |
| h9-29:case-06:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-29:case-06:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-29:case-06:3 | hidden_cause, with evidence | 192 | 1 |
| h9-29:case-06:4 | descendant | 192 | 1 |
| h9-29:case-07:0 | all_causes | 6 | 0 |
| h9-29:case-07:1 | hidden_cause, with evidence | 24 | 1 |
| h9-29:case-07:2 | hidden_cause, with evidence | 96 | 1 |
| h9-29:case-07:3 | hidden_cause, with evidence | 512 | 3 |
| h9-29:case-07:4 | descendant | 24 | 1 |
| h9-29:case-08:0 | all_causes | 6 | 0 |
| h9-29:case-08:1 | hidden_cause, with evidence | 768 | 1 |
| h9-29:case-08:2 | hidden_cause, with evidence | 768 | 1 |
| h9-29:case-08:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-29:case-08:4 | descendant | 768 | 1 |
| h9-29:case-09:0 | all_causes | 8 | 0 |
| h9-29:case-09:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-29:case-09:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-29:case-09:3 | hidden_cause, with evidence | 1,536 | 2 |
| h9-29:case-09:4 | descendant | 48 | 1 |
| h9-30:case-00:0 | all_causes | 48 | 1 |
| h9-30:case-00:1 | hidden_cause, no other evidence | 12 | 1 |
| h9-30:case-00:2 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-00:3 | hidden_cause, with evidence | 18,432 | 2 |
| h9-30:case-00:4 | descendant | 48 | 1 |
| h9-30:case-01:0 | all_causes | 24 | 1 |
| h9-30:case-01:1 | hidden_cause, with evidence | 32 | 2 |
| h9-30:case-01:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-30:case-01:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-30:case-01:4 | descendant | 32 | 2 |
| h9-30:case-02:0 | all_causes | 12 | 1 |
| h9-30:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-30:case-02:2 | hidden_cause, with evidence | 16 | 0 |
| h9-30:case-02:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-30:case-02:4 | descendant | 24 | 1 |
| h9-30:case-03:0 | all_causes | 96 | 1 |
| h9-30:case-03:1 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-03:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-30:case-03:3 | hidden_cause, with evidence | 96 | 1 |
| h9-30:case-03:4 | descendant | 96 | 1 |
| h9-30:case-04:0 | all_causes | 48 | 1 |
| h9-30:case-04:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-30:case-04:2 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-04:3 | hidden_cause, no other evidence | 96 | 1 |
| h9-30:case-04:4 | descendant | 6 | 1 |
| h9-30:case-05:0 | all_causes | 6 | 1 |
| h9-30:case-05:1 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-05:2 | hidden_cause, with evidence | 8 | 1 |
| h9-30:case-05:3 | hidden_cause, with evidence | 18,432 | 2 |
| h9-30:case-05:4 | descendant | 18,432 | 2 |
| h9-30:case-06:0 | all_causes | 24 | 1 |
| h9-30:case-06:1 | hidden_cause, with evidence | 18,432 | 2 |
| h9-30:case-06:2 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-06:3 | hidden_cause, with evidence | 48 | 1 |
| h9-30:case-06:4 | descendant | 96 | 1 |
| h9-30:case-07:0 | all_causes | 8 | 0 |
| h9-30:case-07:1 | hidden_cause, with evidence | 12 | 1 |
| h9-30:case-07:2 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-07:3 | hidden_cause, with evidence | 24 | 1 |
| h9-30:case-07:4 | descendant | 9,216 | 2 |
| h9-30:case-08:0 | all_causes | 24 | 1 |
| h9-30:case-08:1 | hidden_cause, no other evidence | 8 | 1 |
| h9-30:case-08:2 | hidden_cause, with evidence | 16 | 0 |
| h9-30:case-08:3 | hidden_cause, with evidence | 18,432 | 2 |
| h9-30:case-08:4 | descendant | 48 | 1 |
| h9-30:case-09:0 | all_causes | 4 | 0 |
| h9-30:case-09:1 | hidden_cause, with evidence | 12 | 1 |
| h9-30:case-09:2 | hidden_cause, with evidence | 16 | 2 |
| h9-30:case-09:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-30:case-09:4 | descendant | 16 | 0 |
| h9-31:case-00:0 | all_causes | 162 | 0 |
| h9-31:case-00:1 | hidden_cause, no other evidence | 18 | 0 |
| h9-31:case-00:2 | hidden_cause, with evidence | 216 | 5 |
| h9-31:case-00:3 | hidden_cause, with evidence | 72 | 2 |
| h9-31:case-00:4 | descendant | 12 | 0 |
| h9-31:case-01:0 | all_causes | 48 | 1 |
| h9-31:case-01:1 | hidden_cause, with evidence | 256 | 1 |
| h9-31:case-01:2 | hidden_cause, with evidence | 52,488 | 0 |
| h9-31:case-01:3 | hidden_cause, with evidence | 196,608 | 2 |
| h9-31:case-01:4 | descendant | 12 | 0 |
| h9-31:case-02:0 | all_causes | 24 | 0 |
| h9-31:case-02:1 | hidden_cause, no other evidence | 32 | 0 |
| h9-31:case-02:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-02:3 | hidden_cause, with evidence | 48 | 2 |
| h9-31:case-02:4 | descendant | 17,496 | 0 |
| h9-31:case-03:0 | all_causes | 12 | 0 |
| h9-31:case-03:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-03:2 | hidden_cause, with evidence | 64 | 0 |
| h9-31:case-03:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-03:4 | descendant | 24 | 0 |
| h9-31:case-04:0 | all_causes | 24 | 0 |
| h9-31:case-04:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-04:2 | hidden_cause, with evidence | 17,496 | 0 |
| h9-31:case-04:3 | hidden_cause, with evidence | 72 | 2 |
| h9-31:case-04:4 | descendant | 216 | 0 |
| h9-31:case-05:0 | all_causes | 24 | 2 |
| h9-31:case-05:1 | hidden_cause, with evidence | 1,728 | 6 |
| h9-31:case-05:2 | hidden_cause, with evidence | 24 | 0 |
| h9-31:case-05:3 | hidden_cause, with evidence | 48 | 2 |
| h9-31:case-05:4 | descendant | 1,152 | 6 |
| h9-31:case-06:0 | all_causes | 12 | 0 |
| h9-31:case-06:1 | hidden_cause, no other evidence | 24 | 0 |
| h9-31:case-06:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-06:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-31:case-06:4 | descendant | 12 | 0 |
| h9-31:case-07:0 | all_causes | 24 | 0 |
| h9-31:case-07:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-07:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-07:3 | hidden_cause, with evidence | 48 | 2 |
| h9-31:case-07:4 | descendant | 32 | 0 |
| h9-31:case-08:0 | all_causes | 4 | 0 |
| h9-31:case-08:1 | hidden_cause, with evidence | 576 | 5 |
| h9-31:case-08:2 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-08:3 | hidden_cause, with evidence | 32 | 0 |
| h9-31:case-08:4 | descendant | 48 | 6 |
| h9-31:case-09:0 | all_causes | 16 | 0 |
| h9-31:case-09:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-31:case-09:2 | hidden_cause, with evidence | 144 | 2 |
| h9-31:case-09:3 | hidden_cause, no other evidence | 18 | 0 |
| h9-31:case-09:4 | descendant | 12 | 0 |
| h9-32:case-00:0 | all_causes | 8 | 0 |
| h9-32:case-00:1 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-00:2 | hidden_cause, with evidence | 96 | 2 |
| h9-32:case-00:3 | hidden_cause, no other evidence | 48 | 1 |
| h9-32:case-00:4 | descendant | 48 | 1 |
| h9-32:case-01:0 | all_causes | 8 | 0 |
| h9-32:case-01:1 | hidden_cause, with evidence | 1,024 | 1 |
| h9-32:case-01:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-32:case-01:3 | hidden_cause, with evidence | 12 | 1 |
| h9-32:case-01:4 | descendant | 512 | 0 |
| h9-32:case-02:0 | all_causes | 48 | 0 |
| h9-32:case-02:1 | hidden_cause, with evidence | 48 | 0 |
| h9-32:case-02:2 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-02:3 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-02:4 | descendant | 6 | 0 |
| h9-32:case-03:0 | all_causes | 12 | 1 |
| h9-32:case-03:1 | hidden_cause, with evidence | 48 | 0 |
| h9-32:case-03:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-32:case-03:3 | hidden_cause, with evidence | 48 | 0 |
| h9-32:case-03:4 | descendant | 48 | 2 |
| h9-32:case-04:0 | all_causes | 48 | 0 |
| h9-32:case-04:1 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-04:2 | hidden_cause, with evidence | 48 | 1 |
| h9-32:case-04:3 | hidden_cause, with evidence | 96 | 2 |
| h9-32:case-04:4 | descendant | 512 | 0 |
| h9-32:case-05:0 | all_causes | 8 | 0 |
| h9-32:case-05:1 | hidden_cause, with evidence | 48 | 0 |
| h9-32:case-05:2 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-05:3 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-05:4 | descendant | 6 | 0 |
| h9-32:case-06:0 | all_causes | 48 | 2 |
| h9-32:case-06:1 | hidden_cause, with evidence | 96 | 2 |
| h9-32:case-06:2 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-06:3 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-06:4 | descendant | 48 | 2 |
| h9-32:case-07:0 | all_causes | 48 | 0 |
| h9-32:case-07:1 | hidden_cause, with evidence | 48 | 0 |
| h9-32:case-07:2 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-07:3 | hidden_cause, with evidence | 48 | 0 |
| h9-32:case-07:4 | descendant | 6 | 0 |
| h9-32:case-08:0 | all_causes | 12 | 1 |
| h9-32:case-08:1 | hidden_cause, with evidence | 48 | 1 |
| h9-32:case-08:2 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-08:3 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-08:4 | descendant | 12 | 1 |
| h9-32:case-09:0 | all_causes | 6 | 0 |
| h9-32:case-09:1 | hidden_cause, no other evidence | 48 | 1 |
| h9-32:case-09:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-32:case-09:3 | hidden_cause, with evidence | 512 | 0 |
| h9-32:case-09:4 | descendant | 48 | 0 |
| h9-33:case-00:0 | all_causes | 12 | 1 |
| h9-33:case-00:1 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-00:2 | hidden_cause, with evidence | 24 | 2 |
| h9-33:case-00:3 | hidden_cause, with evidence | 48 | 1 |
| h9-33:case-00:4 | descendant | 512 | 4 |
| h9-33:case-01:0 | all_causes | 9 | 0 |
| h9-33:case-01:1 | hidden_cause, with evidence | 512 | 2 |
| h9-33:case-01:2 | hidden_cause, with evidence | 512 | 3 |
| h9-33:case-01:3 | hidden_cause, with evidence | 72 | 1 |
| h9-33:case-01:4 | descendant | 96 | 1 |
| h9-33:case-02:0 | all_causes | 24 | 1 |
| h9-33:case-02:1 | hidden_cause, with evidence | 192 | 2 |
| h9-33:case-02:2 | hidden_cause, with evidence | 192 | 2 |
| h9-33:case-02:3 | hidden_cause, with evidence | 48 | 1 |
| h9-33:case-02:4 | descendant | 512 | 4 |
| h9-33:case-03:0 | all_causes | 6 | 1 |
| h9-33:case-03:1 | hidden_cause, with evidence | 96 | 2 |
| h9-33:case-03:2 | hidden_cause, with evidence | 192 | 2 |
| h9-33:case-03:3 | hidden_cause, no other evidence | 6 | 1 |
| h9-33:case-03:4 | descendant | 96 | 2 |
| h9-33:case-04:0 | all_causes | 9 | 0 |
| h9-33:case-04:1 | hidden_cause, with evidence | 96 | 2 |
| h9-33:case-04:2 | hidden_cause, with evidence | 192 | 2 |
| h9-33:case-04:3 | hidden_cause, with evidence | 96 | 1 |
| h9-33:case-04:4 | descendant | 576 | 1 |
| h9-33:case-05:0 | all_causes | 9 | 0 |
| h9-33:case-05:1 | hidden_cause, with evidence | 48 | 2 |
| h9-33:case-05:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-33:case-05:3 | hidden_cause, with evidence | 48 | 2 |
| h9-33:case-05:4 | descendant | 512 | 2 |
| h9-33:case-06:0 | all_causes | 12 | 1 |
| h9-33:case-06:1 | hidden_cause, with evidence | 96 | 1 |
| h9-33:case-06:2 | hidden_cause, with evidence | 24 | 2 |
| h9-33:case-06:3 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-06:4 | descendant | 12 | 1 |
| h9-33:case-07:0 | all_causes | 12 | 1 |
| h9-33:case-07:1 | hidden_cause, with evidence | 48 | 1 |
| h9-33:case-07:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-33:case-07:3 | hidden_cause, with evidence | 96 | 2 |
| h9-33:case-07:4 | descendant | 24 | 1 |
| h9-33:case-08:0 | all_causes | 18 | 0 |
| h9-33:case-08:1 | hidden_cause, with evidence | 48 | 1 |
| h9-33:case-08:2 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-08:3 | hidden_cause, with evidence | 192 | 2 |
| h9-33:case-08:4 | descendant | 54 | 1 |
| h9-33:case-09:0 | all_causes | 9 | 0 |
| h9-33:case-09:1 | hidden_cause, with evidence | 48 | 2 |
| h9-33:case-09:2 | hidden_cause, with evidence | 12 | 1 |
| h9-33:case-09:3 | hidden_cause, with evidence | 24 | 1 |
| h9-33:case-09:4 | descendant | 24 | 1 |
| h9-34:case-00:0 | all_causes | 9 | 0 |
| h9-34:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-34:case-00:2 | hidden_cause, with evidence | 96 | 1 |
| h9-34:case-00:3 | hidden_cause, with evidence | 768 | 1 |
| h9-34:case-00:4 | descendant | 9 | 0 |
| h9-34:case-01:0 | all_causes | 768 | 1 |
| h9-34:case-01:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-01:2 | hidden_cause, with evidence | 48 | 1 |
| h9-34:case-01:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-01:4 | descendant | 768 | 1 |
| h9-34:case-02:0 | all_causes | 192 | 1 |
| h9-34:case-02:1 | hidden_cause, with evidence | 18 | 1 |
| h9-34:case-02:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-02:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-02:4 | descendant | 768 | 1 |
| h9-34:case-03:0 | all_causes | 768 | 1 |
| h9-34:case-03:1 | hidden_cause, with evidence | 12 | 1 |
| h9-34:case-03:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-03:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-03:4 | descendant | 768 | 1 |
| h9-34:case-04:0 | all_causes | 768 | 1 |
| h9-34:case-04:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-04:2 | hidden_cause, with evidence | 768 | 1 |
| h9-34:case-04:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-04:4 | descendant | 768 | 1 |
| h9-34:case-05:0 | all_causes | 24 | 1 |
| h9-34:case-05:1 | hidden_cause, with evidence | 24 | 1 |
| h9-34:case-05:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-05:3 | hidden_cause, with evidence | 24 | 1 |
| h9-34:case-05:4 | descendant | 768 | 1 |
| h9-34:case-06:0 | all_causes | 96 | 1 |
| h9-34:case-06:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-06:2 | hidden_cause, with evidence | 768 | 1 |
| h9-34:case-06:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-06:4 | descendant | 24 | 1 |
| h9-34:case-07:0 | all_causes | 9 | 0 |
| h9-34:case-07:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-07:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-07:3 | hidden_cause, with evidence | 768 | 1 |
| h9-34:case-07:4 | descendant | 9 | 0 |
| h9-34:case-08:0 | all_causes | 96 | 1 |
| h9-34:case-08:1 | hidden_cause, with evidence | 768 | 1 |
| h9-34:case-08:2 | hidden_cause, with evidence | 24 | 1 |
| h9-34:case-08:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-08:4 | descendant | 9 | 0 |
| h9-34:case-09:0 | all_causes | 9 | 0 |
| h9-34:case-09:1 | hidden_cause, with evidence | 768 | 1 |
| h9-34:case-09:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-34:case-09:3 | hidden_cause, with evidence | 18 | 1 |
| h9-34:case-09:4 | descendant | 768 | 1 |
| h9-35:case-00:0 | all_causes | 16 | 0 |
| h9-35:case-00:1 | hidden_cause, with evidence | 768 | 1 |
| h9-35:case-00:2 | hidden_cause, with evidence | 96 | 2 |
| h9-35:case-00:3 | hidden_cause, no other evidence | 12 | 1 |
| h9-35:case-00:4 | descendant | 16 | 0 |
| h9-35:case-01:0 | all_causes | 12 | 0 |
| h9-35:case-01:1 | hidden_cause, with evidence | 24 | 1 |
| h9-35:case-01:2 | hidden_cause, with evidence | 192 | 2 |
| h9-35:case-01:3 | hidden_cause, with evidence | 192 | 2 |
| h9-35:case-01:4 | descendant | 18 | 1 |
| h9-35:case-02:0 | all_causes | 12 | 0 |
| h9-35:case-02:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-35:case-02:2 | hidden_cause, with evidence | 192 | 1 |
| h9-35:case-02:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-35:case-02:4 | descendant | 768 | 1 |
| h9-35:case-03:0 | all_causes | 24 | 1 |
| h9-35:case-03:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-35:case-03:2 | hidden_cause, with evidence | 16 | 0 |
| h9-35:case-03:3 | hidden_cause, with evidence | 16 | 0 |
| h9-35:case-03:4 | descendant | 24 | 1 |
| h9-35:case-04:0 | all_causes | 24 | 1 |
| h9-35:case-04:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-35:case-04:2 | hidden_cause, with evidence | 16 | 0 |
| h9-35:case-04:3 | hidden_cause, with evidence | 192 | 2 |
| h9-35:case-04:4 | descendant | 24 | 2 |
| h9-35:case-05:0 | all_causes | 16 | 0 |
| h9-35:case-05:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-35:case-05:2 | hidden_cause, with evidence | 192 | 2 |
| h9-35:case-05:3 | hidden_cause, with evidence | 192 | 2 |
| h9-35:case-05:4 | descendant | 768 | 1 |
| h9-35:case-06:0 | all_causes | 12 | 1 |
| h9-35:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-35:case-06:2 | hidden_cause, with evidence | 24 | 1 |
| h9-35:case-06:3 | hidden_cause, with evidence | 192 | 2 |
| h9-35:case-06:4 | descendant | 192 | 2 |
| h9-35:case-07:0 | all_causes | 12 | 0 |
| h9-35:case-07:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-35:case-07:2 | hidden_cause, no other evidence | 6 | 1 |
| h9-35:case-07:3 | hidden_cause, with evidence | 768 | 1 |
| h9-35:case-07:4 | descendant | 24 | 2 |
| h9-35:case-08:0 | all_causes | 96 | 1 |
| h9-35:case-08:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-35:case-08:2 | hidden_cause, with evidence | 16 | 0 |
| h9-35:case-08:3 | hidden_cause, with evidence | 24 | 2 |
| h9-35:case-08:4 | descendant | 96 | 2 |
| h9-35:case-09:0 | all_causes | 96 | 1 |
| h9-35:case-09:1 | hidden_cause, with evidence | 96 | 2 |
| h9-35:case-09:2 | hidden_cause, with evidence | 24 | 2 |
| h9-35:case-09:3 | hidden_cause, no other evidence | 4 | 0 |
| h9-35:case-09:4 | descendant | 24 | 2 |
| h9-36:case-00:0 | all_causes | 6 | 0 |
| h9-36:case-00:1 | hidden_cause, no other evidence | 16 | 1 |
| h9-36:case-00:2 | hidden_cause, no other evidence | 12 | 1 |
| h9-36:case-00:3 | hidden_cause, with evidence | 768 | 2 |
| h9-36:case-00:4 | descendant | 768 | 2 |
| h9-36:case-01:0 | all_causes | 12 | 2 |
| h9-36:case-01:1 | hidden_cause, with evidence | 768 | 5 |
| h9-36:case-01:2 | hidden_cause, with evidence | 1,728 | 5 |
| h9-36:case-01:3 | hidden_cause, no other evidence | 18 | 0 |
| h9-36:case-01:4 | descendant | 12 | 2 |
| h9-36:case-02:0 | all_causes | 6 | 0 |
| h9-36:case-02:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-02:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-02:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-02:4 | descendant | 18 | 0 |
| h9-36:case-03:0 | all_causes | 16 | 1 |
| h9-36:case-03:1 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-03:2 | hidden_cause, no other evidence | 18 | 0 |
| h9-36:case-03:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-03:4 | descendant | 18 | 0 |
| h9-36:case-04:0 | all_causes | 4 | 0 |
| h9-36:case-04:1 | hidden_cause, with evidence | 8 | 2 |
| h9-36:case-04:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-04:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-04:4 | descendant | 24 | 1 |
| h9-36:case-05:0 | all_causes | 18 | 0 |
| h9-36:case-05:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-05:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-05:3 | hidden_cause, no other evidence | 12 | 0 |
| h9-36:case-05:4 | descendant | 12 | 2 |
| h9-36:case-06:0 | all_causes | 9 | 0 |
| h9-36:case-06:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-06:2 | hidden_cause, with evidence | 768 | 5 |
| h9-36:case-06:3 | hidden_cause, no other evidence | 18 | 0 |
| h9-36:case-06:4 | descendant | 9 | 0 |
| h9-36:case-07:0 | all_causes | 18 | 0 |
| h9-36:case-07:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-07:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-07:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-07:4 | descendant | 24 | 1 |
| h9-36:case-08:0 | all_causes | 4 | 0 |
| h9-36:case-08:1 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-08:2 | hidden_cause, no other evidence | 6 | 0 |
| h9-36:case-08:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-08:4 | descendant | 9 | 0 |
| h9-36:case-09:0 | all_causes | 9 | 0 |
| h9-36:case-09:1 | hidden_cause, with evidence | 24 | 1 |
| h9-36:case-09:2 | hidden_cause, with evidence | 24 | 1 |
| h9-36:case-09:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-36:case-09:4 | descendant | 24 | 2 |
| h9-37:case-00:0 | all_causes | 12 | 1 |
| h9-37:case-00:1 | hidden_cause, with evidence | 48 | 1 |
| h9-37:case-00:2 | hidden_cause, with evidence | 12 | 1 |
| h9-37:case-00:3 | hidden_cause, with evidence | 128 | 0 |
| h9-37:case-00:4 | descendant | 32 | 0 |
| h9-37:case-01:0 | all_causes | 12 | 1 |
| h9-37:case-01:1 | hidden_cause, with evidence | 512 | 2 |
| h9-37:case-01:2 | hidden_cause, with evidence | 128 | 0 |
| h9-37:case-01:3 | hidden_cause, with evidence | 128 | 0 |
| h9-37:case-01:4 | descendant | 288 | 2 |
| h9-37:case-02:0 | all_causes | 8 | 0 |
| h9-37:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-02:2 | hidden_cause, with evidence | 512 | 0 |
| h9-37:case-02:3 | hidden_cause, with evidence | 32 | 2 |
| h9-37:case-02:4 | descendant | 32 | 0 |
| h9-37:case-03:0 | all_causes | 16 | 1 |
| h9-37:case-03:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-03:2 | hidden_cause, no other evidence | 32 | 0 |
| h9-37:case-03:3 | hidden_cause, with evidence | 48 | 1 |
| h9-37:case-03:4 | descendant | 32 | 0 |
| h9-37:case-04:0 | all_causes | 8 | 0 |
| h9-37:case-04:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-04:2 | hidden_cause, with evidence | 32 | 0 |
| h9-37:case-04:3 | hidden_cause, with evidence | 32 | 2 |
| h9-37:case-04:4 | descendant | 16 | 2 |
| h9-37:case-05:0 | all_causes | 4 | 0 |
| h9-37:case-05:1 | hidden_cause, with evidence | 16 | 0 |
| h9-37:case-05:2 | hidden_cause, with evidence | 128 | 1 |
| h9-37:case-05:3 | hidden_cause, with evidence | 32 | 1 |
| h9-37:case-05:4 | descendant | 24 | 1 |
| h9-37:case-06:0 | all_causes | 16 | 0 |
| h9-37:case-06:1 | hidden_cause, with evidence | 16 | 0 |
| h9-37:case-06:2 | hidden_cause, with evidence | 24 | 1 |
| h9-37:case-06:3 | hidden_cause, no other evidence | 32 | 0 |
| h9-37:case-06:4 | descendant | 32 | 1 |
| h9-37:case-07:0 | all_causes | 16 | 0 |
| h9-37:case-07:1 | hidden_cause, with evidence | 16 | 1 |
| h9-37:case-07:2 | hidden_cause, with evidence | 16 | 0 |
| h9-37:case-07:3 | hidden_cause, with evidence | 2,048 | 0 |
| h9-37:case-07:4 | descendant | 32 | 1 |
| h9-37:case-08:0 | all_causes | 12 | 1 |
| h9-37:case-08:1 | hidden_cause, with evidence | 16 | 0 |
| h9-37:case-08:2 | hidden_cause, with evidence | 16 | 0 |
| h9-37:case-08:3 | hidden_cause, with evidence | 32 | 1 |
| h9-37:case-08:4 | descendant | 16 | 1 |
| h9-37:case-09:0 | all_causes | 12 | 1 |
| h9-37:case-09:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-09:2 | hidden_cause, with evidence | 32 | 0 |
| h9-37:case-09:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-37:case-09:4 | descendant | 16 | 1 |
| h9-38:case-00:0 | all_causes | 16 | 0 |
| h9-38:case-00:1 | hidden_cause, with evidence | 512 | 0 |
| h9-38:case-00:2 | hidden_cause, with evidence | 32 | 1 |
| h9-38:case-00:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-00:4 | descendant | 8 | 0 |
| h9-38:case-01:0 | all_causes | 24 | 1 |
| h9-38:case-01:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-38:case-01:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-38:case-01:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-01:4 | descendant | 512 | 0 |
| h9-38:case-02:0 | all_causes | 8 | 0 |
| h9-38:case-02:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-02:2 | hidden_cause, with evidence | 32 | 1 |
| h9-38:case-02:3 | hidden_cause, with evidence | 18 | 1 |
| h9-38:case-02:4 | descendant | 32 | 1 |
| h9-38:case-03:0 | all_causes | 8 | 0 |
| h9-38:case-03:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-38:case-03:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-03:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-03:4 | descendant | 8 | 0 |
| h9-38:case-04:0 | all_causes | 8 | 0 |
| h9-38:case-04:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-04:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-04:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-04:4 | descendant | 8 | 0 |
| h9-38:case-05:0 | all_causes | 16 | 0 |
| h9-38:case-05:1 | hidden_cause, with evidence | 18 | 1 |
| h9-38:case-05:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-05:3 | hidden_cause, with evidence | 32 | 1 |
| h9-38:case-05:4 | descendant | 32 | 1 |
| h9-38:case-06:0 | all_causes | 16 | 0 |
| h9-38:case-06:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-06:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-06:3 | hidden_cause, with evidence | 18 | 1 |
| h9-38:case-06:4 | descendant | 8 | 0 |
| h9-38:case-07:0 | all_causes | 16 | 0 |
| h9-38:case-07:1 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-07:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-07:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-07:4 | descendant | 512 | 0 |
| h9-38:case-08:0 | all_causes | 8 | 0 |
| h9-38:case-08:1 | hidden_cause, with evidence | 32 | 1 |
| h9-38:case-08:2 | hidden_cause, no other evidence | 16 | 0 |
| h9-38:case-08:3 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-08:4 | descendant | 16 | 0 |
| h9-38:case-09:0 | all_causes | 8 | 0 |
| h9-38:case-09:1 | hidden_cause, no other evidence | 16 | 0 |
| h9-38:case-09:2 | hidden_cause, no other evidence | 8 | 0 |
| h9-38:case-09:3 | hidden_cause, no other evidence | 16 | 0 |
| h9-38:case-09:4 | descendant | 8 | 0 |
| h9-39:case-00:0 | all_causes | 96 | 1 |
| h9-39:case-00:1 | hidden_cause, with evidence | 72 | 2 |
| h9-39:case-00:2 | hidden_cause, with evidence | 192 | 1 |
| h9-39:case-00:3 | hidden_cause, with evidence | 96 | 2 |
| h9-39:case-00:4 | descendant | 48 | 2 |
| h9-39:case-01:0 | all_causes | 768 | 1 |
| h9-39:case-01:1 | hidden_cause, with evidence | 236,196 | 11 |
| h9-39:case-01:2 | hidden_cause, with evidence | 972 | 3 |
| h9-39:case-01:3 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-01:4 | descendant | 768 | 1 |
| h9-39:case-02:0 | all_causes | 4 | 0 |
| h9-39:case-02:1 | hidden_cause, with evidence | 192 | 3 |
| h9-39:case-02:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-39:case-02:3 | hidden_cause, no other evidence | 24 | 1 |
| h9-39:case-02:4 | descendant | 768 | 1 |
| h9-39:case-03:0 | all_causes | 96 | 1 |
| h9-39:case-03:1 | hidden_cause, with evidence | 6,561 | 4 |
| h9-39:case-03:2 | hidden_cause, no other evidence | 24 | 1 |
| h9-39:case-03:3 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-03:4 | descendant | 6,912 | 3 |
| h9-39:case-04:0 | all_causes | 384 | 1 |
| h9-39:case-04:1 | hidden_cause, no other evidence | 4 | 0 |
| h9-39:case-04:2 | hidden_cause, with evidence | 236,196 | 6 |
| h9-39:case-04:3 | hidden_cause, with evidence | 384 | 2 |
| h9-39:case-04:4 | descendant | 384 | 2 |
| h9-39:case-05:0 | all_causes | 12 | 0 |
| h9-39:case-05:1 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-05:2 | hidden_cause, no other evidence | 48 | 1 |
| h9-39:case-05:3 | hidden_cause, with evidence | 48 | 1 |
| h9-39:case-05:4 | descendant | 48 | 2 |
| h9-39:case-06:0 | all_causes | 12 | 0 |
| h9-39:case-06:1 | hidden_cause, with evidence | 24 | 1 |
| h9-39:case-06:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-39:case-06:3 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-06:4 | descendant | 96 | 1 |
| h9-39:case-07:0 | all_causes | 16 | 2 |
| h9-39:case-07:1 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-07:2 | hidden_cause, with evidence | 96 | 1 |
| h9-39:case-07:3 | hidden_cause, no other evidence | 16 | 1 |
| h9-39:case-07:4 | descendant | 48 | 1 |
| h9-39:case-08:0 | all_causes | 48 | 1 |
| h9-39:case-08:1 | hidden_cause, with evidence | 48 | 1 |
| h9-39:case-08:2 | hidden_cause, no other evidence | 4 | 0 |
| h9-39:case-08:3 | hidden_cause, with evidence | 48 | 2 |
| h9-39:case-08:4 | descendant | 972 | 3 |
| h9-39:case-09:0 | all_causes | 24 | 1 |
| h9-39:case-09:1 | hidden_cause, no other evidence | 24 | 1 |
| h9-39:case-09:2 | hidden_cause, with evidence | 192 | 1 |
| h9-39:case-09:3 | hidden_cause, with evidence | 24 | 1 |
| h9-39:case-09:4 | descendant | 972 | 3 |
| h9-40:case-00:0 | all_causes | 27 | 0 |
| h9-40:case-00:1 | hidden_cause, with evidence | 384 | 3 |
| h9-40:case-00:2 | hidden_cause, with evidence | 72 | 1 |
| h9-40:case-00:3 | hidden_cause, with evidence | 24 | 1 |
| h9-40:case-00:4 | descendant | 48 | 1 |
| h9-40:case-01:0 | all_causes | 6 | 0 |
| h9-40:case-01:1 | hidden_cause, with evidence | 54 | 1 |
| h9-40:case-01:2 | hidden_cause, with evidence | 18 | 0 |
| h9-40:case-01:3 | hidden_cause, with evidence | 9 | 0 |
| h9-40:case-01:4 | descendant | 162 | 1 |
| h9-40:case-02:0 | all_causes | 24 | 1 |
| h9-40:case-02:1 | hidden_cause, with evidence | 128 | 1 |
| h9-40:case-02:2 | hidden_cause, with evidence | 96 | 2 |
| h9-40:case-02:3 | hidden_cause, with evidence | 36 | 1 |
| h9-40:case-02:4 | descendant | 27 | 0 |
| h9-40:case-03:0 | all_causes | 6 | 0 |
| h9-40:case-03:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-03:2 | hidden_cause, with evidence | 27 | 0 |
| h9-40:case-03:3 | hidden_cause, with evidence | 32 | 1 |
| h9-40:case-03:4 | descendant | 64 | 0 |
| h9-40:case-04:0 | all_causes | 64 | 0 |
| h9-40:case-04:1 | hidden_cause, no other evidence | 27 | 0 |
| h9-40:case-04:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-04:3 | hidden_cause, with evidence | 81 | 1 |
| h9-40:case-04:4 | descendant | 36 | 1 |
| h9-40:case-05:0 | all_causes | 6 | 0 |
| h9-40:case-05:1 | hidden_cause, with evidence | 36 | 1 |
| h9-40:case-05:2 | hidden_cause, with evidence | 243 | 2 |
| h9-40:case-05:3 | hidden_cause, with evidence | 9 | 0 |
| h9-40:case-05:4 | descendant | 27 | 0 |
| h9-40:case-06:0 | all_causes | 36 | 1 |
| h9-40:case-06:1 | hidden_cause, with evidence | 27 | 0 |
| h9-40:case-06:2 | hidden_cause, with evidence | 27 | 0 |
| h9-40:case-06:3 | hidden_cause, with evidence | 972 | 2 |
| h9-40:case-06:4 | descendant | 144 | 2 |
| h9-40:case-07:0 | all_causes | 24 | 2 |
| h9-40:case-07:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-07:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-07:3 | hidden_cause, with evidence | 576 | 2 |
| h9-40:case-07:4 | descendant | 48 | 1 |
| h9-40:case-08:0 | all_causes | 96 | 2 |
| h9-40:case-08:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-08:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-08:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-08:4 | descendant | 36 | 1 |
| h9-40:case-09:0 | all_causes | 36 | 1 |
| h9-40:case-09:1 | hidden_cause, with evidence | 81 | 1 |
| h9-40:case-09:2 | hidden_cause, with evidence | 192 | 3 |
| h9-40:case-09:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-40:case-09:4 | descendant | 81 | 1 |
| h9-41:case-00:0 | all_causes | 48 | 1 |
| h9-41:case-00:1 | hidden_cause, with evidence | 24 | 1 |
| h9-41:case-00:2 | hidden_cause, with evidence | 13,122 | 1 |
| h9-41:case-00:3 | hidden_cause, no other evidence | 18 | 0 |
| h9-41:case-00:4 | descendant | 768 | 1 |
| h9-41:case-01:0 | all_causes | 768 | 6 |
| h9-41:case-01:1 | hidden_cause, with evidence | 2,916 | 4 |
| h9-41:case-01:2 | hidden_cause, with evidence | 162 | 0 |
| h9-41:case-01:3 | hidden_cause, with evidence | 768 | 1 |
| h9-41:case-01:4 | descendant | 1,458 | 0 |
| h9-41:case-02:0 | all_causes | 9 | 0 |
| h9-41:case-02:1 | hidden_cause, with evidence | 4,374 | 1 |
| h9-41:case-02:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-02:3 | hidden_cause, no other evidence | 6 | 0 |
| h9-41:case-02:4 | descendant | 9 | 0 |
| h9-41:case-03:0 | all_causes | 9 | 0 |
| h9-41:case-03:1 | hidden_cause, no other evidence | 18 | 0 |
| h9-41:case-03:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-03:3 | hidden_cause, with evidence | 24 | 1 |
| h9-41:case-03:4 | descendant | 768 | 1 |
| h9-41:case-04:0 | all_causes | 192 | 1 |
| h9-41:case-04:1 | hidden_cause, with evidence | 192 | 1 |
| h9-41:case-04:2 | hidden_cause, with evidence | 324 | 1 |
| h9-41:case-04:3 | hidden_cause, with evidence | 96 | 1 |
| h9-41:case-04:4 | descendant | 4,374 | 1 |
| h9-41:case-05:0 | all_causes | 8,192 | 0 |
| h9-41:case-05:1 | hidden_cause, with evidence | 162 | 0 |
| h9-41:case-05:2 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-05:3 | hidden_cause, with evidence | 36 | 1 |
| h9-41:case-05:4 | descendant | 1,458 | 0 |
| h9-41:case-06:0 | all_causes | 24 | 1 |
| h9-41:case-06:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-06:2 | hidden_cause, with evidence | 36 | 1 |
| h9-41:case-06:3 | hidden_cause, with evidence | 768 | 1 |
| h9-41:case-06:4 | descendant | 4,374 | 0 |
| h9-41:case-07:0 | all_causes | 18 | 0 |
| h9-41:case-07:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-07:2 | hidden_cause, with evidence | 18 | 0 |
| h9-41:case-07:3 | hidden_cause, with evidence | 768 | 1 |
| h9-41:case-07:4 | descendant | 96 | 1 |
| h9-41:case-08:0 | all_causes | 36 | 1 |
| h9-41:case-08:1 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-08:2 | hidden_cause, no other evidence | 18 | 0 |
| h9-41:case-08:3 | hidden_cause, with evidence | 24 | 1 |
| h9-41:case-08:4 | descendant | 768 | 1 |
| h9-41:case-09:0 | all_causes | 768 | 6 |
| h9-41:case-09:1 | hidden_cause, no other evidence | 36 | 1 |
| h9-41:case-09:2 | hidden_cause, with evidence | 48 | 1 |
| h9-41:case-09:3 | hidden_cause, no other evidence | 9 | 0 |
| h9-41:case-09:4 | descendant | 24 | 1 |

## Engine used

- core: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/core/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest b6ed8b298dddba159bb95c09dc88c31989f96e812f39c9bdd202e856cb57295e); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/mebn/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest d837deabe95f45d63c8a1fd725e6b3dd755aba1453288fdc5d09e311c8b60734); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/learning/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest 5ba9fe8abf735b0c63ed154dfd2a31f8c7867d0797fcc7bd07b7027dff78b91f)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

Largest number of states of any attribute in these worlds: 4 (h9-22:A1); the limit is 10 (R29).
