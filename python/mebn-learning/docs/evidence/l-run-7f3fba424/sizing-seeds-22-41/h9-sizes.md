# H9 largest clique per query, triangulated before inference

Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. 1000 queries; 1000 sized, 0 could not be built or sized (an error row has the reason).

Each query is sized in both forms (R45): the direct form, which H9 judges, and the hub form, reported beside it. A limit L redraws a query when either form is above it, so the count is of the larger of the two.

| limit L (cells) | queries above L, larger form | share | direct form above L | hub form above L |
|---|---|---|---|---|
| 1,048,576 | 2 | 0.2% | 2 | 1 |
| 10,000,000 | 0 | 0.0% | 0 | 0 |
| 100,000,000 | 0 | 0.0% | 0 | 0 |
| 1,000,000,000 | 0 | 0.0% | 0 | 0 |

Largest of all: 8,388,608 cells.
Largest per form: direct 8,388,608, hub 4,194,304 cells. Queries with the larger clique in the direct form: 309; in the hub form: 149.

| query | kind | largest clique, larger form (cells) | direct form | hub form | hub counts in the SSBN |
|---|---|---|---|---|---|
| h9-22:case-00:0 | all_causes | 32 | 32 | 18 | 1 |
| h9-22:case-00:1 | hidden_cause, with evidence | 1,944 | 1,944 | 288 | 5 |
| h9-22:case-00:2 | hidden_cause, with evidence | 162 | 162 | 96 | 2 |
| h9-22:case-00:3 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-22:case-00:4 | descendant | 32 | 32 | 24 | 3 |
| h9-22:case-01:0 | all_causes | 24 | 18 | 24 | 1 |
| h9-22:case-01:1 | hidden_cause, with evidence | 64 | 64 | 36 | 2 |
| h9-22:case-01:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-22:case-01:3 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-22:case-01:4 | descendant | 48 | 32 | 48 | 3 |
| h9-22:case-02:0 | all_causes | 972 | 972 | 384 | 1 |
| h9-22:case-02:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-22:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-22:case-02:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-22:case-02:4 | descendant | 6 | 6 | 6 | 0 |
| h9-22:case-03:0 | all_causes | 162 | 162 | 96 | 1 |
| h9-22:case-03:1 | hidden_cause, with evidence | 7,776 | 7,776 | 3,456 | 9 |
| h9-22:case-03:2 | hidden_cause, with evidence | 36 | 18 | 36 | 1 |
| h9-22:case-03:3 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-22:case-03:4 | descendant | 24 | 18 | 24 | 1 |
| h9-22:case-04:0 | all_causes | 162 | 162 | 48 | 1 |
| h9-22:case-04:1 | hidden_cause, with evidence | 48 | 32 | 48 | 3 |
| h9-22:case-04:2 | hidden_cause, with evidence | 108 | 108 | 72 | 2 |
| h9-22:case-04:3 | hidden_cause, with evidence | 108 | 108 | 96 | 1 |
| h9-22:case-04:4 | descendant | 32 | 32 | 24 | 3 |
| h9-22:case-05:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-22:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-22:case-05:2 | hidden_cause, with evidence | 324 | 324 | 192 | 3 |
| h9-22:case-05:3 | hidden_cause, with evidence | 162 | 162 | 96 | 2 |
| h9-22:case-05:4 | descendant | 6 | 6 | 6 | 0 |
| h9-22:case-06:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-22:case-06:1 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-22:case-06:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-22:case-06:3 | hidden_cause, with evidence | 1,944 | 1,944 | 324 | 2 |
| h9-22:case-06:4 | descendant | 162 | 162 | 96 | 1 |
| h9-22:case-07:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-22:case-07:1 | hidden_cause, with evidence | 48 | 36 | 48 | 2 |
| h9-22:case-07:2 | hidden_cause, with evidence | 324 | 324 | 192 | 3 |
| h9-22:case-07:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-22:case-07:4 | descendant | 324 | 324 | 192 | 1 |
| h9-22:case-08:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-22:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-22:case-08:2 | hidden_cause, with evidence | 324 | 324 | 96 | 2 |
| h9-22:case-08:3 | hidden_cause, with evidence | 36 | 18 | 36 | 1 |
| h9-22:case-08:4 | descendant | 162 | 162 | 96 | 1 |
| h9-22:case-09:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-22:case-09:1 | hidden_cause, with evidence | 972 | 972 | 384 | 4 |
| h9-22:case-09:2 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-22:case-09:3 | hidden_cause, with evidence | 486 | 486 | 192 | 1 |
| h9-22:case-09:4 | descendant | 486 | 486 | 192 | 2 |
| h9-23:case-00:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-23:case-00:1 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-23:case-00:2 | hidden_cause, with evidence | 48 | 12 | 48 | 1 |
| h9-23:case-00:3 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 0 |
| h9-23:case-00:4 | descendant | 54 | 54 | 24 | 1 |
| h9-23:case-01:0 | all_causes | 12 | 4 | 12 | 1 |
| h9-23:case-01:1 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-23:case-01:2 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-23:case-01:3 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-01:4 | descendant | 24 | 6 | 24 | 1 |
| h9-23:case-02:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-23:case-02:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-02:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-23:case-02:4 | descendant | 27 | 27 | 27 | 1 |
| h9-23:case-03:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-23:case-03:1 | hidden_cause, with evidence | 24 | 6 | 24 | 1 |
| h9-23:case-03:2 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-23:case-03:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-03:4 | descendant | 162 | 162 | 48 | 1 |
| h9-23:case-04:0 | all_causes | 27 | 27 | 27 | 0 |
| h9-23:case-04:1 | hidden_cause, with evidence | 27 | 27 | 27 | 0 |
| h9-23:case-04:2 | hidden_cause, with evidence | 24 | 6 | 24 | 1 |
| h9-23:case-04:3 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-04:4 | descendant | 162 | 162 | 48 | 1 |
| h9-23:case-05:0 | all_causes | 13,122 | 13,122 | 13,122 | 0 |
| h9-23:case-05:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-05:2 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-05:3 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-05:4 | descendant | 48 | 27 | 48 | 2 |
| h9-23:case-06:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-23:case-06:1 | hidden_cause, with evidence | 24 | 6 | 24 | 1 |
| h9-23:case-06:2 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-06:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-06:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-23:case-07:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-23:case-07:1 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-07:2 | hidden_cause, with evidence | 24 | 6 | 24 | 1 |
| h9-23:case-07:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-07:4 | descendant | 27 | 27 | 27 | 1 |
| h9-23:case-08:0 | all_causes | 27 | 27 | 27 | 0 |
| h9-23:case-08:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-23:case-08:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-08:4 | descendant | 13,122 | 13,122 | 13,122 | 0 |
| h9-23:case-09:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-23:case-09:1 | hidden_cause, with evidence | 48 | 27 | 48 | 2 |
| h9-23:case-09:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-09:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-23:case-09:4 | descendant | 48 | 27 | 48 | 2 |
| h9-24:case-00:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-24:case-00:1 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-24:case-00:2 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-24:case-00:3 | hidden_cause, with evidence | 10,368 | 10,368 | 384 | 2 |
| h9-24:case-00:4 | descendant | 8,192 | 8,192 | 288 | 2 |
| h9-24:case-01:0 | all_causes | 2,048 | 2,048 | 96 | 2 |
| h9-24:case-01:1 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 2 |
| h9-24:case-01:2 | hidden_cause, with evidence | 1,048,576 | 1,048,576 | 2,304 | 4 |
| h9-24:case-01:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-24:case-01:4 | descendant | 10,368 | 10,368 | 768 | 3 |
| h9-24:case-02:0 | all_causes | 8,192 | 8,192 | 192 | 1 |
| h9-24:case-02:1 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-24:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-24:case-02:3 | hidden_cause, no other evidence | 32 | 32 | 12 | 1 |
| h9-24:case-02:4 | descendant | 16,384 | 16,384 | 192 | 3 |
| h9-24:case-03:0 | all_causes | 2,048 | 2,048 | 96 | 2 |
| h9-24:case-03:1 | hidden_cause, with evidence | 16,384 | 16,384 | 192 | 3 |
| h9-24:case-03:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-24:case-03:3 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-24:case-03:4 | descendant | 128 | 128 | 32 | 2 |
| h9-24:case-04:0 | all_causes | 512 | 512 | 48 | 2 |
| h9-24:case-04:1 | hidden_cause, with evidence | 1,024 | 1,024 | 48 | 3 |
| h9-24:case-04:2 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-24:case-04:3 | hidden_cause, with evidence | 512 | 512 | 96 | 2 |
| h9-24:case-04:4 | descendant | 512 | 512 | 48 | 1 |
| h9-24:case-05:0 | all_causes | 128 | 128 | 36 | 2 |
| h9-24:case-05:1 | hidden_cause, with evidence | 512 | 512 | 72 | 2 |
| h9-24:case-05:2 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-24:case-05:3 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 3 |
| h9-24:case-05:4 | descendant | 2,048 | 2,048 | 96 | 1 |
| h9-24:case-06:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-24:case-06:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-24:case-06:2 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 2 |
| h9-24:case-06:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-24:case-06:4 | descendant | 16,384 | 16,384 | 192 | 3 |
| h9-24:case-07:0 | all_causes | 2,048 | 2,048 | 96 | 2 |
| h9-24:case-07:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-24:case-07:2 | hidden_cause, with evidence | 8,192 | 8,192 | 96 | 3 |
| h9-24:case-07:3 | hidden_cause, with evidence | 8,192 | 8,192 | 96 | 3 |
| h9-24:case-07:4 | descendant | 4,096 | 4,096 | 192 | 3 |
| h9-24:case-08:0 | all_causes | 162 | 162 | 144 | 2 |
| h9-24:case-08:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 1 |
| h9-24:case-08:2 | hidden_cause, with evidence | 32,768 | 32,768 | 384 | 3 |
| h9-24:case-08:3 | hidden_cause, with evidence | 32 | 32 | 32 | 2 |
| h9-24:case-08:4 | descendant | 131,072 | 131,072 | 1,152 | 2 |
| h9-24:case-09:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-24:case-09:1 | hidden_cause, with evidence | 16,384 | 16,384 | 192 | 3 |
| h9-24:case-09:2 | hidden_cause, with evidence | 128 | 128 | 32 | 2 |
| h9-24:case-09:3 | hidden_cause, with evidence | 4,096 | 4,096 | 192 | 3 |
| h9-24:case-09:4 | descendant | 8,192 | 8,192 | 288 | 2 |
| h9-25:case-00:0 | all_causes | 32 | 32 | 12 | 2 |
| h9-25:case-00:1 | hidden_cause, with evidence | 2,304 | 256 | 2,304 | 3 |
| h9-25:case-00:2 | hidden_cause, with evidence | 147,456 | 131,072 | 147,456 | 6 |
| h9-25:case-00:3 | hidden_cause, with evidence | 1,024 | 1,024 | 288 | 8 |
| h9-25:case-00:4 | descendant | 32,768 | 32,768 | 384 | 4 |
| h9-25:case-01:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-25:case-01:1 | hidden_cause, with evidence | 331,776 | 131,072 | 331,776 | 16 |
| h9-25:case-01:2 | hidden_cause, with evidence | 2,048 | 2,048 | 288 | 5 |
| h9-25:case-01:3 | hidden_cause, with evidence | 2,048 | 2,048 | 288 | 10 |
| h9-25:case-01:4 | descendant | 1,152 | 128 | 1,152 | 6 |
| h9-25:case-02:0 | all_causes | 48 | 16 | 48 | 2 |
| h9-25:case-02:1 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-25:case-02:2 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-25:case-02:3 | hidden_cause, with evidence | 4,608 | 4,096 | 4,608 | 7 |
| h9-25:case-02:4 | descendant | 1,024 | 1,024 | 96 | 4 |
| h9-25:case-03:0 | all_causes | 32 | 32 | 12 | 2 |
| h9-25:case-03:1 | hidden_cause, with evidence | 2,048 | 2,048 | 288 | 8 |
| h9-25:case-03:2 | hidden_cause, with evidence | 131,072 | 131,072 | 110,592 | 11 |
| h9-25:case-03:3 | hidden_cause, with evidence | 48 | 16 | 48 | 3 |
| h9-25:case-03:4 | descendant | 2,048 | 2,048 | 144 | 2 |
| h9-25:case-04:0 | all_causes | 48 | 16 | 48 | 2 |
| h9-25:case-04:1 | hidden_cause, no other evidence | 24 | 16 | 24 | 1 |
| h9-25:case-04:2 | hidden_cause, with evidence | 288 | 32 | 288 | 4 |
| h9-25:case-04:3 | hidden_cause, with evidence | 9,216 | 4,096 | 9,216 | 7 |
| h9-25:case-04:4 | descendant | 72 | 16 | 72 | 3 |
| h9-25:case-05:0 | all_causes | 48 | 16 | 48 | 2 |
| h9-25:case-05:1 | hidden_cause, with evidence | 384 | 128 | 384 | 2 |
| h9-25:case-05:2 | hidden_cause, with evidence | 262,144 | 262,144 | 147,456 | 8 |
| h9-25:case-05:3 | hidden_cause, with evidence | 192 | 64 | 192 | 9 |
| h9-25:case-05:4 | descendant | 1,152 | 256 | 1,152 | 6 |
| h9-25:case-06:0 | all_causes | 96 | 32 | 96 | 2 |
| h9-25:case-06:1 | hidden_cause, with evidence | 96 | 32 | 96 | 2 |
| h9-25:case-06:2 | hidden_cause, with evidence | 12 | 12 | 12 | 2 |
| h9-25:case-06:3 | hidden_cause, with evidence | 9,216 | 8,192 | 9,216 | 10 |
| h9-25:case-06:4 | descendant | 4,096 | 4,096 | 192 | 3 |
| h9-25:case-07:0 | all_causes | 96 | 64 | 96 | 1 |
| h9-25:case-07:1 | hidden_cause, with evidence | 128 | 128 | 24 | 2 |
| h9-25:case-07:2 | hidden_cause, with evidence | 288 | 256 | 288 | 7 |
| h9-25:case-07:3 | hidden_cause, with evidence | 4,608 | 8 | 4,608 | 7 |
| h9-25:case-07:4 | descendant | 2,048 | 2,048 | 96 | 5 |
| h9-25:case-08:0 | all_causes | 512 | 512 | 48 | 1 |
| h9-25:case-08:1 | hidden_cause, with evidence | 288 | 256 | 288 | 7 |
| h9-25:case-08:2 | hidden_cause, with evidence | 288 | 32 | 288 | 3 |
| h9-25:case-08:3 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-25:case-08:4 | descendant | 96 | 64 | 96 | 5 |
| h9-25:case-09:0 | all_causes | 96 | 32 | 96 | 2 |
| h9-25:case-09:1 | hidden_cause, with evidence | 27,648 | 16,384 | 27,648 | 11 |
| h9-25:case-09:2 | hidden_cause, with evidence | 9,216 | 8,192 | 9,216 | 10 |
| h9-25:case-09:3 | hidden_cause, with evidence | 2,048 | 2,048 | 288 | 7 |
| h9-25:case-09:4 | descendant | 96 | 64 | 96 | 4 |
| h9-26:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-26:case-00:1 | hidden_cause, with evidence | 131,072 | 131,072 | 1,024 | 1 |
| h9-26:case-00:2 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-26:case-00:3 | hidden_cause, with evidence | 1,024 | 1,024 | 1,024 | 1 |
| h9-26:case-00:4 | descendant | 24 | 24 | 24 | 1 |
| h9-26:case-01:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-26:case-01:1 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-01:2 | hidden_cause, with evidence | 1,024 | 1,024 | 1,024 | 2 |
| h9-26:case-01:3 | hidden_cause, with evidence | 162 | 162 | 48 | 3 |
| h9-26:case-01:4 | descendant | 1,024 | 1,024 | 1,024 | 0 |
| h9-26:case-02:0 | all_causes | 24 | 6 | 24 | 3 |
| h9-26:case-02:1 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-02:2 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-02:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-02:4 | descendant | 512 | 512 | 512 | 0 |
| h9-26:case-03:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-26:case-03:1 | hidden_cause, with evidence | 1,024 | 1,024 | 1,024 | 0 |
| h9-26:case-03:2 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-26:case-03:3 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-26:case-03:4 | descendant | 24 | 24 | 24 | 1 |
| h9-26:case-04:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-26:case-04:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-26:case-04:2 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-26:case-04:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-04:4 | descendant | 2,048 | 2,048 | 2,048 | 1 |
| h9-26:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-26:case-05:1 | hidden_cause, with evidence | 2,048 | 2,048 | 1,024 | 1 |
| h9-26:case-05:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-26:case-05:3 | hidden_cause, with evidence | 1,024 | 1,024 | 1,024 | 1 |
| h9-26:case-05:4 | descendant | 2,048 | 2,048 | 2,048 | 1 |
| h9-26:case-06:0 | all_causes | 24 | 6 | 24 | 2 |
| h9-26:case-06:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-26:case-06:2 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-06:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-06:4 | descendant | 24 | 24 | 24 | 1 |
| h9-26:case-07:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-26:case-07:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-26:case-07:2 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-26:case-07:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-26:case-07:4 | descendant | 1,024 | 1,024 | 1,024 | 0 |
| h9-26:case-08:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-26:case-08:1 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-08:3 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-26:case-08:4 | descendant | 24 | 24 | 24 | 1 |
| h9-26:case-09:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-26:case-09:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-26:case-09:2 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-09:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-26:case-09:4 | descendant | 24 | 24 | 24 | 1 |
| h9-27:case-00:0 | all_causes | 24 | 16 | 24 | 1 |
| h9-27:case-00:1 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-27:case-00:2 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-27:case-00:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-27:case-00:4 | descendant | 8 | 8 | 8 | 0 |
| h9-27:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-27:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-01:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-27:case-01:4 | descendant | 12 | 8 | 12 | 1 |
| h9-27:case-02:0 | all_causes | 8 | 8 | 8 | 1 |
| h9-27:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-02:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-27:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-02:4 | descendant | 32 | 32 | 32 | 0 |
| h9-27:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-27:case-03:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-27:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-03:3 | hidden_cause, with evidence | 8 | 8 | 8 | 0 |
| h9-27:case-03:4 | descendant | 64 | 64 | 64 | 0 |
| h9-27:case-04:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-27:case-04:1 | hidden_cause, with evidence | 12 | 8 | 12 | 1 |
| h9-27:case-04:2 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-27:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-04:4 | descendant | 32 | 32 | 32 | 0 |
| h9-27:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-27:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-05:4 | descendant | 32 | 32 | 32 | 0 |
| h9-27:case-06:0 | all_causes | 8 | 8 | 8 | 1 |
| h9-27:case-06:1 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-27:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-06:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-06:4 | descendant | 8 | 8 | 8 | 0 |
| h9-27:case-07:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-27:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-07:3 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-27:case-07:4 | descendant | 16 | 16 | 16 | 0 |
| h9-27:case-08:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-27:case-08:1 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-27:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-27:case-08:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-27:case-08:4 | descendant | 32 | 32 | 32 | 0 |
| h9-27:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-27:case-09:1 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-27:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-27:case-09:3 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-27:case-09:4 | descendant | 64 | 64 | 64 | 0 |
| h9-28:case-00:0 | all_causes | 54 | 54 | 54 | 0 |
| h9-28:case-00:1 | hidden_cause, with evidence | 96 | 32 | 96 | 1 |
| h9-28:case-00:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-28:case-00:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-28:case-00:4 | descendant | 4,194,304 | 4,194,304 | 4,194,304 | 1 |
| h9-28:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-28:case-01:1 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-28:case-01:2 | hidden_cause, with evidence | 12 | 8 | 12 | 1 |
| h9-28:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-28:case-01:4 | descendant | 4 | 4 | 4 | 0 |
| h9-28:case-02:0 | all_causes | 54 | 54 | 54 | 0 |
| h9-28:case-02:1 | hidden_cause, with evidence | 72 | 18 | 72 | 1 |
| h9-28:case-02:2 | hidden_cause, with evidence | 8,192 | 8,192 | 8,192 | 0 |
| h9-28:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-28:case-02:4 | descendant | 32 | 32 | 32 | 2 |
| h9-28:case-03:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-28:case-03:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-28:case-03:2 | hidden_cause, with evidence | 96 | 32 | 96 | 1 |
| h9-28:case-03:3 | hidden_cause, with evidence | 96 | 32 | 96 | 1 |
| h9-28:case-03:4 | descendant | 128 | 128 | 48 | 1 |
| h9-28:case-04:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-28:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-28:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-28:case-04:3 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-28:case-04:4 | descendant | 2,048 | 2,048 | 2,048 | 0 |
| h9-28:case-05:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-28:case-05:1 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-28:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-28:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-28:case-05:4 | descendant | 2,048 | 2,048 | 2,048 | 0 |
| h9-28:case-06:0 | all_causes | 128 | 128 | 48 | 1 |
| h9-28:case-06:1 | hidden_cause, with evidence | 128 | 128 | 96 | 2 |
| h9-28:case-06:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-28:case-06:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-28:case-06:4 | descendant | 8,192 | 8,192 | 8,192 | 0 |
| h9-28:case-07:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-28:case-07:1 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-28:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-28:case-07:3 | hidden_cause, with evidence | 8 | 8 | 8 | 0 |
| h9-28:case-07:4 | descendant | 2,048 | 2,048 | 2,048 | 0 |
| h9-28:case-08:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-28:case-08:1 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-28:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-28:case-08:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-28:case-08:4 | descendant | 128 | 128 | 48 | 2 |
| h9-28:case-09:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-28:case-09:1 | hidden_cause, with evidence | 1,048,576 | 1,048,576 | 1,048,576 | 1 |
| h9-28:case-09:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-28:case-09:3 | hidden_cause, with evidence | 48 | 8 | 48 | 1 |
| h9-28:case-09:4 | descendant | 6 | 6 | 6 | 0 |
| h9-29:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-29:case-00:1 | hidden_cause, with evidence | 512 | 512 | 96 | 1 |
| h9-29:case-00:2 | hidden_cause, with evidence | 2,048 | 2,048 | 512 | 3 |
| h9-29:case-00:3 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-29:case-00:4 | descendant | 6 | 6 | 6 | 0 |
| h9-29:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-29:case-01:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-29:case-01:2 | hidden_cause, with evidence | 2,048 | 2,048 | 512 | 3 |
| h9-29:case-01:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-29:case-01:4 | descendant | 8 | 8 | 8 | 0 |
| h9-29:case-02:0 | all_causes | 54 | 54 | 24 | 1 |
| h9-29:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-29:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-29:case-02:3 | hidden_cause, no other evidence | 128 | 128 | 48 | 1 |
| h9-29:case-02:4 | descendant | 2,048 | 2,048 | 512 | 3 |
| h9-29:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-29:case-03:1 | hidden_cause, with evidence | 1,048,576 | 1,048,576 | 768 | 3 |
| h9-29:case-03:2 | hidden_cause, with evidence | 8,192 | 8,192 | 384 | 1 |
| h9-29:case-03:3 | hidden_cause, no other evidence | 32 | 32 | 24 | 1 |
| h9-29:case-03:4 | descendant | 8,192 | 8,192 | 384 | 1 |
| h9-29:case-04:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-29:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-29:case-04:2 | hidden_cause, with evidence | 2,048 | 2,048 | 192 | 1 |
| h9-29:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-29:case-04:4 | descendant | 2,048 | 2,048 | 192 | 1 |
| h9-29:case-05:0 | all_causes | 512 | 512 | 96 | 1 |
| h9-29:case-05:1 | hidden_cause, with evidence | 24 | 18 | 24 | 1 |
| h9-29:case-05:2 | hidden_cause, with evidence | 131,072 | 131,072 | 512 | 2 |
| h9-29:case-05:3 | hidden_cause, no other evidence | 16 | 8 | 16 | 1 |
| h9-29:case-05:4 | descendant | 512 | 512 | 96 | 1 |
| h9-29:case-06:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-29:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-29:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-29:case-06:3 | hidden_cause, with evidence | 2,048 | 2,048 | 192 | 1 |
| h9-29:case-06:4 | descendant | 2,048 | 2,048 | 192 | 1 |
| h9-29:case-07:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-29:case-07:1 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-29:case-07:2 | hidden_cause, with evidence | 512 | 512 | 96 | 1 |
| h9-29:case-07:3 | hidden_cause, with evidence | 16,384 | 16,384 | 512 | 3 |
| h9-29:case-07:4 | descendant | 32 | 32 | 24 | 1 |
| h9-29:case-08:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-29:case-08:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-29:case-08:2 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-29:case-08:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-29:case-08:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-29:case-09:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-29:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-29:case-09:2 | hidden_cause, no other evidence | 128 | 128 | 48 | 1 |
| h9-29:case-09:3 | hidden_cause, with evidence | 8,388,608 | 8,388,608 | 1,536 | 2 |
| h9-29:case-09:4 | descendant | 128 | 128 | 48 | 1 |
| h9-30:case-00:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-30:case-00:1 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-30:case-00:2 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-30:case-00:3 | hidden_cause, with evidence | 52,488 | 52,488 | 18,432 | 2 |
| h9-30:case-00:4 | descendant | 48 | 32 | 48 | 1 |
| h9-30:case-01:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-30:case-01:1 | hidden_cause, with evidence | 128 | 128 | 32 | 2 |
| h9-30:case-01:2 | hidden_cause, no other evidence | 54 | 54 | 24 | 1 |
| h9-30:case-01:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-30:case-01:4 | descendant | 128 | 128 | 32 | 2 |
| h9-30:case-02:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-30:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-30:case-02:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-30:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-30:case-02:4 | descendant | 24 | 16 | 24 | 1 |
| h9-30:case-03:0 | all_causes | 96 | 64 | 96 | 1 |
| h9-30:case-03:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-30:case-03:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-30:case-03:3 | hidden_cause, with evidence | 96 | 64 | 96 | 1 |
| h9-30:case-03:4 | descendant | 96 | 64 | 96 | 1 |
| h9-30:case-04:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-30:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 1 |
| h9-30:case-04:2 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-30:case-04:3 | hidden_cause, no other evidence | 96 | 64 | 96 | 1 |
| h9-30:case-04:4 | descendant | 6 | 6 | 6 | 1 |
| h9-30:case-05:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-30:case-05:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-30:case-05:2 | hidden_cause, with evidence | 8 | 8 | 8 | 1 |
| h9-30:case-05:3 | hidden_cause, with evidence | 52,488 | 52,488 | 18,432 | 2 |
| h9-30:case-05:4 | descendant | 52,488 | 52,488 | 18,432 | 2 |
| h9-30:case-06:0 | all_causes | 54 | 54 | 24 | 1 |
| h9-30:case-06:1 | hidden_cause, with evidence | 52,488 | 52,488 | 18,432 | 2 |
| h9-30:case-06:2 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-30:case-06:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-30:case-06:4 | descendant | 96 | 64 | 96 | 1 |
| h9-30:case-07:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-30:case-07:1 | hidden_cause, with evidence | 12 | 8 | 12 | 1 |
| h9-30:case-07:2 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-30:case-07:3 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-30:case-07:4 | descendant | 17,496 | 17,496 | 9,216 | 2 |
| h9-30:case-08:0 | all_causes | 24 | 16 | 24 | 1 |
| h9-30:case-08:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 1 |
| h9-30:case-08:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-30:case-08:3 | hidden_cause, with evidence | 52,488 | 52,488 | 18,432 | 2 |
| h9-30:case-08:4 | descendant | 48 | 32 | 48 | 1 |
| h9-30:case-09:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-30:case-09:1 | hidden_cause, with evidence | 18 | 18 | 12 | 1 |
| h9-30:case-09:2 | hidden_cause, with evidence | 32 | 32 | 16 | 2 |
| h9-30:case-09:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-30:case-09:4 | descendant | 16 | 16 | 16 | 0 |
| h9-31:case-00:0 | all_causes | 162 | 162 | 162 | 0 |
| h9-31:case-00:1 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-31:case-00:2 | hidden_cause, with evidence | 384 | 384 | 216 | 5 |
| h9-31:case-00:3 | hidden_cause, with evidence | 96 | 96 | 72 | 2 |
| h9-31:case-00:4 | descendant | 12 | 12 | 12 | 0 |
| h9-31:case-01:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-31:case-01:1 | hidden_cause, with evidence | 256 | 256 | 256 | 1 |
| h9-31:case-01:2 | hidden_cause, with evidence | 52,488 | 52,488 | 52,488 | 0 |
| h9-31:case-01:3 | hidden_cause, with evidence | 196,608 | 196,608 | 196,608 | 2 |
| h9-31:case-01:4 | descendant | 12 | 12 | 12 | 0 |
| h9-31:case-02:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-31:case-02:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-31:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-02:3 | hidden_cause, with evidence | 48 | 32 | 48 | 2 |
| h9-31:case-02:4 | descendant | 17,496 | 17,496 | 17,496 | 0 |
| h9-31:case-03:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-31:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-03:2 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-31:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-03:4 | descendant | 24 | 24 | 24 | 0 |
| h9-31:case-04:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-31:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-04:2 | hidden_cause, with evidence | 17,496 | 17,496 | 17,496 | 0 |
| h9-31:case-04:3 | hidden_cause, with evidence | 384 | 384 | 72 | 2 |
| h9-31:case-04:4 | descendant | 216 | 216 | 216 | 0 |
| h9-31:case-05:0 | all_causes | 128 | 128 | 24 | 2 |
| h9-31:case-05:1 | hidden_cause, with evidence | 24,576 | 24,576 | 1,728 | 6 |
| h9-31:case-05:2 | hidden_cause, with evidence | 24 | 24 | 24 | 0 |
| h9-31:case-05:3 | hidden_cause, with evidence | 96 | 96 | 48 | 2 |
| h9-31:case-05:4 | descendant | 12,288 | 12,288 | 1,152 | 6 |
| h9-31:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-31:case-06:1 | hidden_cause, no other evidence | 24 | 24 | 24 | 0 |
| h9-31:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-06:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-31:case-06:4 | descendant | 12 | 12 | 12 | 0 |
| h9-31:case-07:0 | all_causes | 24 | 24 | 24 | 0 |
| h9-31:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-07:3 | hidden_cause, with evidence | 48 | 48 | 48 | 2 |
| h9-31:case-07:4 | descendant | 32 | 32 | 32 | 0 |
| h9-31:case-08:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-31:case-08:1 | hidden_cause, with evidence | 1,536 | 1,536 | 576 | 5 |
| h9-31:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-08:3 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-31:case-08:4 | descendant | 256 | 256 | 48 | 6 |
| h9-31:case-09:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-31:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-31:case-09:2 | hidden_cause, with evidence | 144 | 96 | 144 | 2 |
| h9-31:case-09:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-31:case-09:4 | descendant | 12 | 12 | 12 | 0 |
| h9-32:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-32:case-00:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-00:2 | hidden_cause, with evidence | 486 | 486 | 96 | 2 |
| h9-32:case-00:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 1 |
| h9-32:case-00:4 | descendant | 48 | 48 | 48 | 1 |
| h9-32:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-32:case-01:1 | hidden_cause, with evidence | 1,024 | 1,024 | 1,024 | 1 |
| h9-32:case-01:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-32:case-01:3 | hidden_cause, with evidence | 18 | 18 | 12 | 1 |
| h9-32:case-01:4 | descendant | 512 | 512 | 512 | 0 |
| h9-32:case-02:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-32:case-02:1 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-32:case-02:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-02:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-02:4 | descendant | 6 | 6 | 6 | 0 |
| h9-32:case-03:0 | all_causes | 12 | 8 | 12 | 1 |
| h9-32:case-03:1 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-32:case-03:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-32:case-03:3 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-32:case-03:4 | descendant | 162 | 162 | 48 | 2 |
| h9-32:case-04:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-32:case-04:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-04:2 | hidden_cause, with evidence | 48 | 48 | 48 | 1 |
| h9-32:case-04:3 | hidden_cause, with evidence | 486 | 486 | 96 | 2 |
| h9-32:case-04:4 | descendant | 512 | 512 | 512 | 0 |
| h9-32:case-05:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-32:case-05:1 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-32:case-05:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-05:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-05:4 | descendant | 6 | 6 | 6 | 0 |
| h9-32:case-06:0 | all_causes | 54 | 54 | 48 | 2 |
| h9-32:case-06:1 | hidden_cause, with evidence | 486 | 486 | 96 | 2 |
| h9-32:case-06:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-06:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-06:4 | descendant | 162 | 162 | 48 | 2 |
| h9-32:case-07:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-32:case-07:1 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-32:case-07:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-07:3 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-32:case-07:4 | descendant | 6 | 6 | 6 | 0 |
| h9-32:case-08:0 | all_causes | 12 | 8 | 12 | 1 |
| h9-32:case-08:1 | hidden_cause, with evidence | 48 | 8 | 48 | 1 |
| h9-32:case-08:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-08:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-08:4 | descendant | 12 | 8 | 12 | 1 |
| h9-32:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-32:case-09:1 | hidden_cause, no other evidence | 48 | 48 | 48 | 1 |
| h9-32:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-32:case-09:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-32:case-09:4 | descendant | 48 | 48 | 48 | 0 |
| h9-33:case-00:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-33:case-00:1 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-33:case-00:2 | hidden_cause, with evidence | 32 | 32 | 24 | 2 |
| h9-33:case-00:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-33:case-00:4 | descendant | 512 | 512 | 512 | 4 |
| h9-33:case-01:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-33:case-01:1 | hidden_cause, with evidence | 512 | 512 | 512 | 2 |
| h9-33:case-01:2 | hidden_cause, with evidence | 512 | 512 | 512 | 3 |
| h9-33:case-01:3 | hidden_cause, with evidence | 72 | 54 | 72 | 1 |
| h9-33:case-01:4 | descendant | 96 | 64 | 96 | 1 |
| h9-33:case-02:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-33:case-02:1 | hidden_cause, with evidence | 192 | 128 | 192 | 2 |
| h9-33:case-02:2 | hidden_cause, with evidence | 256 | 256 | 192 | 2 |
| h9-33:case-02:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-33:case-02:4 | descendant | 512 | 512 | 512 | 4 |
| h9-33:case-03:0 | all_causes | 6 | 4 | 6 | 1 |
| h9-33:case-03:1 | hidden_cause, with evidence | 256 | 256 | 96 | 2 |
| h9-33:case-03:2 | hidden_cause, with evidence | 192 | 128 | 192 | 2 |
| h9-33:case-03:3 | hidden_cause, no other evidence | 6 | 4 | 6 | 1 |
| h9-33:case-03:4 | descendant | 96 | 64 | 96 | 2 |
| h9-33:case-04:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-33:case-04:1 | hidden_cause, with evidence | 96 | 64 | 96 | 2 |
| h9-33:case-04:2 | hidden_cause, with evidence | 2,048 | 2,048 | 192 | 2 |
| h9-33:case-04:3 | hidden_cause, with evidence | 96 | 64 | 96 | 1 |
| h9-33:case-04:4 | descendant | 576 | 486 | 576 | 1 |
| h9-33:case-05:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-33:case-05:1 | hidden_cause, with evidence | 128 | 128 | 48 | 2 |
| h9-33:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 1 |
| h9-33:case-05:3 | hidden_cause, with evidence | 64 | 64 | 48 | 2 |
| h9-33:case-05:4 | descendant | 512 | 512 | 512 | 2 |
| h9-33:case-06:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-33:case-06:1 | hidden_cause, with evidence | 96 | 64 | 96 | 1 |
| h9-33:case-06:2 | hidden_cause, with evidence | 32 | 32 | 24 | 2 |
| h9-33:case-06:3 | hidden_cause, with evidence | 12 | 8 | 12 | 1 |
| h9-33:case-06:4 | descendant | 12 | 12 | 12 | 1 |
| h9-33:case-07:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-33:case-07:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-33:case-07:2 | hidden_cause, no other evidence | 24 | 16 | 24 | 1 |
| h9-33:case-07:3 | hidden_cause, with evidence | 96 | 64 | 96 | 2 |
| h9-33:case-07:4 | descendant | 24 | 16 | 24 | 1 |
| h9-33:case-08:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-33:case-08:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-33:case-08:2 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-33:case-08:3 | hidden_cause, with evidence | 192 | 128 | 192 | 2 |
| h9-33:case-08:4 | descendant | 54 | 24 | 54 | 1 |
| h9-33:case-09:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-33:case-09:1 | hidden_cause, with evidence | 48 | 32 | 48 | 2 |
| h9-33:case-09:2 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-33:case-09:3 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-33:case-09:4 | descendant | 24 | 16 | 24 | 1 |
| h9-34:case-00:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-34:case-00:1 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-34:case-00:2 | hidden_cause, with evidence | 729 | 729 | 96 | 1 |
| h9-34:case-00:3 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-00:4 | descendant | 9 | 9 | 9 | 0 |
| h9-34:case-01:0 | all_causes | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-01:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-01:2 | hidden_cause, with evidence | 243 | 243 | 48 | 1 |
| h9-34:case-01:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-01:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-02:0 | all_causes | 8,192 | 8,192 | 192 | 1 |
| h9-34:case-02:1 | hidden_cause, with evidence | 27 | 27 | 18 | 1 |
| h9-34:case-02:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-02:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-02:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-03:0 | all_causes | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-03:1 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-34:case-03:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-03:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-03:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-04:0 | all_causes | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-04:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-04:2 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-04:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-04:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-05:0 | all_causes | 54 | 54 | 24 | 1 |
| h9-34:case-05:1 | hidden_cause, with evidence | 81 | 81 | 24 | 1 |
| h9-34:case-05:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-05:3 | hidden_cause, with evidence | 81 | 81 | 24 | 1 |
| h9-34:case-05:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-06:0 | all_causes | 486 | 486 | 96 | 1 |
| h9-34:case-06:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-06:2 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-06:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-06:4 | descendant | 81 | 81 | 24 | 1 |
| h9-34:case-07:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-34:case-07:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-07:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-07:3 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-07:4 | descendant | 9 | 9 | 9 | 0 |
| h9-34:case-08:0 | all_causes | 2,048 | 2,048 | 96 | 1 |
| h9-34:case-08:1 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-08:2 | hidden_cause, with evidence | 81 | 81 | 24 | 1 |
| h9-34:case-08:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-08:4 | descendant | 9 | 9 | 9 | 0 |
| h9-34:case-09:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-34:case-09:1 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-34:case-09:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-34:case-09:3 | hidden_cause, with evidence | 27 | 27 | 18 | 1 |
| h9-34:case-09:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-35:case-00:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-35:case-00:1 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-35:case-00:2 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 2 |
| h9-35:case-00:3 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-35:case-00:4 | descendant | 16 | 16 | 16 | 0 |
| h9-35:case-01:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-35:case-01:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-35:case-01:2 | hidden_cause, with evidence | 32,768 | 32,768 | 192 | 2 |
| h9-35:case-01:3 | hidden_cause, with evidence | 32,768 | 32,768 | 192 | 2 |
| h9-35:case-01:4 | descendant | 32 | 32 | 18 | 1 |
| h9-35:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-35:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-35:case-02:2 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 1 |
| h9-35:case-02:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-35:case-02:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-35:case-03:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-35:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-35:case-03:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-35:case-03:3 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-35:case-03:4 | descendant | 24 | 16 | 24 | 1 |
| h9-35:case-04:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-35:case-04:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-35:case-04:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-35:case-04:3 | hidden_cause, with evidence | 16,384 | 16,384 | 192 | 2 |
| h9-35:case-04:4 | descendant | 32 | 32 | 24 | 2 |
| h9-35:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-35:case-05:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-35:case-05:2 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 2 |
| h9-35:case-05:3 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 2 |
| h9-35:case-05:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-35:case-06:0 | all_causes | 32 | 32 | 12 | 1 |
| h9-35:case-06:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-35:case-06:2 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-35:case-06:3 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 2 |
| h9-35:case-06:4 | descendant | 32,768 | 32,768 | 192 | 2 |
| h9-35:case-07:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-35:case-07:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-35:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 1 |
| h9-35:case-07:3 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-35:case-07:4 | descendant | 128 | 128 | 24 | 2 |
| h9-35:case-08:0 | all_causes | 2,048 | 2,048 | 96 | 1 |
| h9-35:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-35:case-08:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-35:case-08:3 | hidden_cause, with evidence | 128 | 128 | 24 | 2 |
| h9-35:case-08:4 | descendant | 8,192 | 8,192 | 96 | 2 |
| h9-35:case-09:0 | all_causes | 2,048 | 2,048 | 96 | 1 |
| h9-35:case-09:1 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 2 |
| h9-35:case-09:2 | hidden_cause, with evidence | 256 | 256 | 24 | 2 |
| h9-35:case-09:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-35:case-09:4 | descendant | 256 | 256 | 24 | 2 |
| h9-36:case-00:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-36:case-00:1 | hidden_cause, no other evidence | 32 | 32 | 16 | 1 |
| h9-36:case-00:2 | hidden_cause, no other evidence | 32 | 32 | 12 | 1 |
| h9-36:case-00:3 | hidden_cause, with evidence | 19,683 | 19,683 | 768 | 2 |
| h9-36:case-00:4 | descendant | 19,683 | 19,683 | 768 | 2 |
| h9-36:case-01:0 | all_causes | 18 | 18 | 12 | 2 |
| h9-36:case-01:1 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 5 |
| h9-36:case-01:2 | hidden_cause, with evidence | 26,244 | 26,244 | 1,728 | 5 |
| h9-36:case-01:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-36:case-01:4 | descendant | 18 | 18 | 12 | 2 |
| h9-36:case-02:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-36:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-36:case-02:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-36:case-02:4 | descendant | 18 | 18 | 18 | 0 |
| h9-36:case-03:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-36:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-36:case-03:2 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-36:case-03:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-03:4 | descendant | 18 | 18 | 18 | 0 |
| h9-36:case-04:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-36:case-04:1 | hidden_cause, with evidence | 8 | 8 | 8 | 2 |
| h9-36:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-36:case-04:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-04:4 | descendant | 128 | 128 | 24 | 1 |
| h9-36:case-05:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-36:case-05:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-36:case-05:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-36:case-05:4 | descendant | 18 | 18 | 12 | 2 |
| h9-36:case-06:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-36:case-06:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-36:case-06:2 | hidden_cause, with evidence | 26,244 | 26,244 | 768 | 5 |
| h9-36:case-06:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-36:case-06:4 | descendant | 9 | 9 | 9 | 0 |
| h9-36:case-07:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-36:case-07:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-07:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-07:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-07:4 | descendant | 128 | 128 | 24 | 1 |
| h9-36:case-08:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-36:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-36:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-36:case-08:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-08:4 | descendant | 9 | 9 | 9 | 0 |
| h9-36:case-09:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-36:case-09:1 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-36:case-09:2 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-36:case-09:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-36:case-09:4 | descendant | 54 | 54 | 24 | 2 |
| h9-37:case-00:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-37:case-00:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-37:case-00:2 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-37:case-00:3 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-37:case-00:4 | descendant | 32 | 32 | 32 | 0 |
| h9-37:case-01:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-37:case-01:1 | hidden_cause, with evidence | 1,944 | 1,944 | 512 | 2 |
| h9-37:case-01:2 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-37:case-01:3 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-37:case-01:4 | descendant | 648 | 648 | 288 | 2 |
| h9-37:case-02:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-37:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-37:case-02:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-37:case-02:3 | hidden_cause, with evidence | 32 | 32 | 32 | 2 |
| h9-37:case-02:4 | descendant | 32 | 32 | 32 | 0 |
| h9-37:case-03:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-37:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-37:case-03:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-37:case-03:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-37:case-03:4 | descendant | 32 | 32 | 32 | 0 |
| h9-37:case-04:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-37:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-37:case-04:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-37:case-04:3 | hidden_cause, with evidence | 32 | 32 | 32 | 2 |
| h9-37:case-04:4 | descendant | 18 | 18 | 16 | 2 |
| h9-37:case-05:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-37:case-05:1 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-37:case-05:2 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-37:case-05:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-37:case-05:4 | descendant | 24 | 16 | 24 | 1 |
| h9-37:case-06:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-37:case-06:1 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-37:case-06:2 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-37:case-06:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-37:case-06:4 | descendant | 32 | 32 | 32 | 1 |
| h9-37:case-07:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-37:case-07:1 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-37:case-07:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-37:case-07:3 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 0 |
| h9-37:case-07:4 | descendant | 32 | 32 | 32 | 1 |
| h9-37:case-08:0 | all_causes | 32 | 32 | 12 | 1 |
| h9-37:case-08:1 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-37:case-08:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-37:case-08:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-37:case-08:4 | descendant | 16 | 16 | 16 | 1 |
| h9-37:case-09:0 | all_causes | 12 | 12 | 12 | 1 |
| h9-37:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-37:case-09:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-37:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-37:case-09:4 | descendant | 16 | 16 | 16 | 1 |
| h9-38:case-00:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-38:case-00:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-38:case-00:2 | hidden_cause, with evidence | 64 | 64 | 32 | 1 |
| h9-38:case-00:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-00:4 | descendant | 8 | 8 | 8 | 0 |
| h9-38:case-01:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-38:case-01:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-38:case-01:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-38:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-01:4 | descendant | 512 | 512 | 512 | 0 |
| h9-38:case-02:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-38:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-02:2 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-38:case-02:3 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-38:case-02:4 | descendant | 128 | 128 | 32 | 1 |
| h9-38:case-03:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-38:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-38:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-03:4 | descendant | 8 | 8 | 8 | 0 |
| h9-38:case-04:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-38:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-04:4 | descendant | 8 | 8 | 8 | 0 |
| h9-38:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-38:case-05:1 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-38:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-05:3 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-38:case-05:4 | descendant | 128 | 128 | 32 | 1 |
| h9-38:case-06:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-38:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-06:3 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-38:case-06:4 | descendant | 8 | 8 | 8 | 0 |
| h9-38:case-07:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-38:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-07:4 | descendant | 512 | 512 | 512 | 0 |
| h9-38:case-08:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-38:case-08:1 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-38:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-38:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-08:4 | descendant | 16 | 16 | 16 | 0 |
| h9-38:case-09:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-38:case-09:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-38:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-38:case-09:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-38:case-09:4 | descendant | 8 | 8 | 8 | 0 |
| h9-39:case-00:0 | all_causes | 162 | 162 | 96 | 1 |
| h9-39:case-00:1 | hidden_cause, with evidence | 162 | 162 | 72 | 2 |
| h9-39:case-00:2 | hidden_cause, with evidence | 486 | 486 | 192 | 1 |
| h9-39:case-00:3 | hidden_cause, with evidence | 162 | 162 | 96 | 2 |
| h9-39:case-00:4 | descendant | 162 | 162 | 48 | 2 |
| h9-39:case-01:0 | all_causes | 4,374 | 4,374 | 768 | 1 |
| h9-39:case-01:1 | hidden_cause, with evidence | 419,904 | 419,904 | 236,196 | 11 |
| h9-39:case-01:2 | hidden_cause, with evidence | 972 | 648 | 972 | 3 |
| h9-39:case-01:3 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-39:case-01:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-39:case-02:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-39:case-02:1 | hidden_cause, with evidence | 1,458 | 1,458 | 192 | 3 |
| h9-39:case-02:2 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-39:case-02:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 1 |
| h9-39:case-02:4 | descendant | 4,374 | 4,374 | 768 | 1 |
| h9-39:case-03:0 | all_causes | 162 | 162 | 96 | 1 |
| h9-39:case-03:1 | hidden_cause, with evidence | 6,561 | 3,888 | 6,561 | 4 |
| h9-39:case-03:2 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-39:case-03:3 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-39:case-03:4 | descendant | 6,912 | 3,888 | 6,912 | 3 |
| h9-39:case-04:0 | all_causes | 4,374 | 4,374 | 384 | 1 |
| h9-39:case-04:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-39:case-04:2 | hidden_cause, with evidence | 419,904 | 419,904 | 236,196 | 6 |
| h9-39:case-04:3 | hidden_cause, with evidence | 4,374 | 4,374 | 384 | 2 |
| h9-39:case-04:4 | descendant | 4,374 | 4,374 | 384 | 2 |
| h9-39:case-05:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-39:case-05:1 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-39:case-05:2 | hidden_cause, no other evidence | 162 | 162 | 48 | 1 |
| h9-39:case-05:3 | hidden_cause, with evidence | 162 | 162 | 48 | 1 |
| h9-39:case-05:4 | descendant | 162 | 162 | 48 | 2 |
| h9-39:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-39:case-06:1 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-39:case-06:2 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-39:case-06:3 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-39:case-06:4 | descendant | 162 | 162 | 96 | 1 |
| h9-39:case-07:0 | all_causes | 16 | 16 | 16 | 2 |
| h9-39:case-07:1 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-39:case-07:2 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-39:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 1 |
| h9-39:case-07:4 | descendant | 54 | 54 | 48 | 1 |
| h9-39:case-08:0 | all_causes | 162 | 162 | 48 | 1 |
| h9-39:case-08:1 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-39:case-08:2 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-39:case-08:3 | hidden_cause, with evidence | 162 | 162 | 48 | 2 |
| h9-39:case-08:4 | descendant | 972 | 648 | 972 | 3 |
| h9-39:case-09:0 | all_causes | 24 | 18 | 24 | 1 |
| h9-39:case-09:1 | hidden_cause, no other evidence | 24 | 18 | 24 | 1 |
| h9-39:case-09:2 | hidden_cause, with evidence | 486 | 486 | 192 | 1 |
| h9-39:case-09:3 | hidden_cause, with evidence | 24 | 18 | 24 | 1 |
| h9-39:case-09:4 | descendant | 972 | 648 | 972 | 3 |
| h9-40:case-00:0 | all_causes | 27 | 27 | 27 | 0 |
| h9-40:case-00:1 | hidden_cause, with evidence | 768 | 768 | 384 | 3 |
| h9-40:case-00:2 | hidden_cause, with evidence | 72 | 54 | 72 | 1 |
| h9-40:case-00:3 | hidden_cause, with evidence | 81 | 81 | 24 | 1 |
| h9-40:case-00:4 | descendant | 48 | 48 | 48 | 1 |
| h9-40:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-40:case-01:1 | hidden_cause, with evidence | 54 | 54 | 54 | 1 |
| h9-40:case-01:2 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-40:case-01:3 | hidden_cause, with evidence | 9 | 9 | 9 | 0 |
| h9-40:case-01:4 | descendant | 162 | 108 | 162 | 1 |
| h9-40:case-02:0 | all_causes | 54 | 54 | 24 | 1 |
| h9-40:case-02:1 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-40:case-02:2 | hidden_cause, with evidence | 162 | 162 | 96 | 2 |
| h9-40:case-02:3 | hidden_cause, with evidence | 36 | 27 | 36 | 1 |
| h9-40:case-02:4 | descendant | 27 | 27 | 27 | 0 |
| h9-40:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-40:case-03:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-03:2 | hidden_cause, with evidence | 27 | 27 | 27 | 0 |
| h9-40:case-03:3 | hidden_cause, with evidence | 81 | 81 | 32 | 1 |
| h9-40:case-03:4 | descendant | 64 | 64 | 64 | 0 |
| h9-40:case-04:0 | all_causes | 64 | 64 | 64 | 0 |
| h9-40:case-04:1 | hidden_cause, no other evidence | 27 | 27 | 27 | 0 |
| h9-40:case-04:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-04:3 | hidden_cause, with evidence | 81 | 81 | 81 | 1 |
| h9-40:case-04:4 | descendant | 36 | 32 | 36 | 1 |
| h9-40:case-05:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-40:case-05:1 | hidden_cause, with evidence | 36 | 27 | 36 | 1 |
| h9-40:case-05:2 | hidden_cause, with evidence | 243 | 243 | 243 | 2 |
| h9-40:case-05:3 | hidden_cause, with evidence | 9 | 9 | 9 | 0 |
| h9-40:case-05:4 | descendant | 27 | 27 | 27 | 0 |
| h9-40:case-06:0 | all_causes | 36 | 18 | 36 | 1 |
| h9-40:case-06:1 | hidden_cause, with evidence | 27 | 27 | 27 | 0 |
| h9-40:case-06:2 | hidden_cause, with evidence | 27 | 27 | 27 | 0 |
| h9-40:case-06:3 | hidden_cause, with evidence | 1,458 | 1,458 | 972 | 2 |
| h9-40:case-06:4 | descendant | 144 | 128 | 144 | 2 |
| h9-40:case-07:0 | all_causes | 32 | 32 | 24 | 2 |
| h9-40:case-07:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-07:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-07:3 | hidden_cause, with evidence | 576 | 576 | 576 | 2 |
| h9-40:case-07:4 | descendant | 48 | 48 | 48 | 1 |
| h9-40:case-08:0 | all_causes | 512 | 512 | 96 | 2 |
| h9-40:case-08:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-08:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-08:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-08:4 | descendant | 36 | 32 | 36 | 1 |
| h9-40:case-09:0 | all_causes | 36 | 18 | 36 | 1 |
| h9-40:case-09:1 | hidden_cause, with evidence | 81 | 81 | 81 | 1 |
| h9-40:case-09:2 | hidden_cause, with evidence | 192 | 162 | 192 | 3 |
| h9-40:case-09:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-40:case-09:4 | descendant | 81 | 81 | 81 | 1 |
| h9-41:case-00:0 | all_causes | 162 | 162 | 48 | 1 |
| h9-41:case-00:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-41:case-00:2 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 1 |
| h9-41:case-00:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-41:case-00:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-41:case-01:0 | all_causes | 13,122 | 13,122 | 768 | 6 |
| h9-41:case-01:1 | hidden_cause, with evidence | 4,374 | 4,374 | 2,916 | 4 |
| h9-41:case-01:2 | hidden_cause, with evidence | 162 | 162 | 162 | 0 |
| h9-41:case-01:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-41:case-01:4 | descendant | 1,458 | 1,458 | 1,458 | 0 |
| h9-41:case-02:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-41:case-02:1 | hidden_cause, with evidence | 4,374 | 4,374 | 4,374 | 1 |
| h9-41:case-02:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-41:case-02:4 | descendant | 9 | 9 | 9 | 0 |
| h9-41:case-03:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-41:case-03:1 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-41:case-03:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-03:3 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-41:case-03:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-41:case-04:0 | all_causes | 1,458 | 1,458 | 192 | 1 |
| h9-41:case-04:1 | hidden_cause, with evidence | 1,458 | 1,458 | 192 | 1 |
| h9-41:case-04:2 | hidden_cause, with evidence | 324 | 324 | 324 | 1 |
| h9-41:case-04:3 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-41:case-04:4 | descendant | 4,374 | 4,374 | 4,374 | 1 |
| h9-41:case-05:0 | all_causes | 8,192 | 8,192 | 8,192 | 0 |
| h9-41:case-05:1 | hidden_cause, with evidence | 162 | 162 | 162 | 0 |
| h9-41:case-05:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-05:3 | hidden_cause, with evidence | 54 | 54 | 36 | 1 |
| h9-41:case-05:4 | descendant | 1,458 | 1,458 | 1,458 | 0 |
| h9-41:case-06:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-41:case-06:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-06:2 | hidden_cause, with evidence | 54 | 54 | 36 | 1 |
| h9-41:case-06:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-41:case-06:4 | descendant | 4,374 | 4,374 | 4,374 | 0 |
| h9-41:case-07:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-41:case-07:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-07:2 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-41:case-07:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-41:case-07:4 | descendant | 486 | 486 | 96 | 1 |
| h9-41:case-08:0 | all_causes | 54 | 54 | 36 | 1 |
| h9-41:case-08:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-08:2 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-41:case-08:3 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-41:case-08:4 | descendant | 13,122 | 13,122 | 768 | 1 |
| h9-41:case-09:0 | all_causes | 13,122 | 13,122 | 768 | 6 |
| h9-41:case-09:1 | hidden_cause, no other evidence | 54 | 54 | 36 | 1 |
| h9-41:case-09:2 | hidden_cause, with evidence | 162 | 162 | 48 | 1 |
| h9-41:case-09:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-41:case-09:4 | descendant | 24 | 24 | 24 | 1 |

## Engine used

- core: `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/core/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest 3da446e65476738306cbbc6d2c3f67e2baf4f04e8801c71630f5c662087d5b87); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/mebn/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest 6be0104fe9d0f8cf5c6c7fbc803cf5dee480b0105bd0281d049ad83255d90bb9); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/learning/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest d78c54f0dfd97b8361c79379989a994709d4070e5e0427dc913a7e3aa1b0650e)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

Largest number of states of any attribute in these worlds: 4 (h9-22:A1); the limit is 10 (R29).
