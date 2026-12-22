# H9 largest clique per query, triangulated before inference

Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. 1000 queries; 1000 sized, 0 could not be built or sized (an error row has the reason).

Each query is sized in both forms (R45): the direct form, which H9 judges, and the hub form, reported beside it. A limit L redraws a query when either form is above it, so the count is of the larger of the two.

| limit L (cells) | queries above L, larger form | share | direct form above L | hub form above L |
|---|---|---|---|---|
| 1,048,576 | 0 | 0.0% | 0 | 0 |
| 10,000,000 | 0 | 0.0% | 0 | 0 |
| 100,000,000 | 0 | 0.0% | 0 | 0 |
| 1,000,000,000 | 0 | 0.0% | 0 | 0 |

Largest of all: 524,288 cells.
Largest per form: direct 524,288, hub 262,144 cells. Queries with the larger clique in the direct form: 297; in the hub form: 185.

| query | kind | largest clique, larger form (cells) | direct form | hub form | hub counts in the SSBN |
|---|---|---|---|---|---|
| h9-3851096056:case-00:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-3851096056:case-00:1 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-3851096056:case-00:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096056:case-00:3 | hidden_cause, with evidence | 24 | 8 | 24 | 2 |
| h9-3851096056:case-00:4 | descendant | 512 | 512 | 48 | 1 |
| h9-3851096056:case-01:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096056:case-01:1 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096056:case-01:2 | hidden_cause, with evidence | 192 | 128 | 192 | 4 |
| h9-3851096056:case-01:3 | hidden_cause, with evidence | 64 | 64 | 32 | 1 |
| h9-3851096056:case-01:4 | descendant | 128 | 128 | 96 | 1 |
| h9-3851096056:case-02:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-3851096056:case-02:1 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-3851096056:case-02:2 | hidden_cause, with evidence | 24 | 24 | 24 | 1 |
| h9-3851096056:case-02:3 | hidden_cause, no other evidence | 192 | 128 | 192 | 2 |
| h9-3851096056:case-02:4 | descendant | 32 | 32 | 24 | 1 |
| h9-3851096056:case-03:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-3851096056:case-03:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096056:case-03:2 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-3851096056:case-03:3 | hidden_cause, with evidence | 1,024 | 1,024 | 384 | 3 |
| h9-3851096056:case-03:4 | descendant | 1,024 | 1,024 | 384 | 1 |
| h9-3851096056:case-04:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096056:case-04:1 | hidden_cause, with evidence | 64 | 64 | 48 | 2 |
| h9-3851096056:case-04:2 | hidden_cause, no other evidence | 384 | 256 | 384 | 3 |
| h9-3851096056:case-04:3 | hidden_cause, with evidence | 24 | 8 | 24 | 2 |
| h9-3851096056:case-04:4 | descendant | 96 | 64 | 96 | 1 |
| h9-3851096056:case-05:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-3851096056:case-05:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096056:case-05:2 | hidden_cause, no other evidence | 48 | 8 | 48 | 3 |
| h9-3851096056:case-05:3 | hidden_cause, no other evidence | 24 | 16 | 24 | 2 |
| h9-3851096056:case-05:4 | descendant | 24 | 16 | 24 | 2 |
| h9-3851096056:case-06:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-3851096056:case-06:1 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-3851096056:case-06:2 | hidden_cause, with evidence | 48 | 32 | 48 | 4 |
| h9-3851096056:case-06:3 | hidden_cause, no other evidence | 48 | 32 | 48 | 3 |
| h9-3851096056:case-06:4 | descendant | 128 | 128 | 24 | 1 |
| h9-3851096056:case-07:0 | all_causes | 512 | 512 | 96 | 1 |
| h9-3851096056:case-07:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096056:case-07:2 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-3851096056:case-07:3 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-3851096056:case-07:4 | descendant | 512 | 512 | 192 | 1 |
| h9-3851096056:case-08:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-3851096056:case-08:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-3851096056:case-08:2 | hidden_cause, with evidence | 48 | 16 | 48 | 1 |
| h9-3851096056:case-08:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096056:case-08:4 | descendant | 48 | 32 | 48 | 1 |
| h9-3851096056:case-09:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-3851096056:case-09:1 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-3851096056:case-09:2 | hidden_cause, no other evidence | 96 | 64 | 96 | 3 |
| h9-3851096056:case-09:3 | hidden_cause, no other evidence | 32 | 32 | 24 | 1 |
| h9-3851096056:case-09:4 | descendant | 4 | 4 | 4 | 0 |
| h9-3851096057:case-00:0 | all_causes | 128 | 128 | 48 | 1 |
| h9-3851096057:case-00:1 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-3851096057:case-00:2 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 2 |
| h9-3851096057:case-00:3 | hidden_cause, with evidence | 16,384 | 16,384 | 96 | 2 |
| h9-3851096057:case-00:4 | descendant | 2,048 | 2,048 | 96 | 3 |
| h9-3851096057:case-01:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096057:case-01:1 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-3851096057:case-01:2 | hidden_cause, with evidence | 162 | 162 | 48 | 1 |
| h9-3851096057:case-01:3 | hidden_cause, with evidence | 26,244 | 26,244 | 3,072 | 2 |
| h9-3851096057:case-01:4 | descendant | 512 | 512 | 48 | 1 |
| h9-3851096057:case-02:0 | all_causes | 24 | 24 | 24 | 2 |
| h9-3851096057:case-02:1 | hidden_cause, with evidence | 512 | 512 | 48 | 4 |
| h9-3851096057:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096057:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096057:case-02:4 | descendant | 512 | 512 | 48 | 1 |
| h9-3851096057:case-03:0 | all_causes | 24 | 24 | 24 | 2 |
| h9-3851096057:case-03:1 | hidden_cause, with evidence | 512 | 512 | 96 | 3 |
| h9-3851096057:case-03:2 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 3 |
| h9-3851096057:case-03:3 | hidden_cause, with evidence | 65,536 | 65,536 | 3,072 | 4 |
| h9-3851096057:case-03:4 | descendant | 65,536 | 65,536 | 3,072 | 2 |
| h9-3851096057:case-04:0 | all_causes | 2,048 | 2,048 | 192 | 1 |
| h9-3851096057:case-04:1 | hidden_cause, with evidence | 2,048 | 2,048 | 192 | 1 |
| h9-3851096057:case-04:2 | hidden_cause, with evidence | 524,288 | 524,288 | 384 | 4 |
| h9-3851096057:case-04:3 | hidden_cause, with evidence | 524,288 | 524,288 | 384 | 4 |
| h9-3851096057:case-04:4 | descendant | 32 | 32 | 24 | 2 |
| h9-3851096057:case-05:0 | all_causes | 512 | 512 | 48 | 1 |
| h9-3851096057:case-05:1 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 3 |
| h9-3851096057:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096057:case-05:3 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 3 |
| h9-3851096057:case-05:4 | descendant | 2,048 | 2,048 | 96 | 3 |
| h9-3851096057:case-06:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-3851096057:case-06:1 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096057:case-06:2 | hidden_cause, with evidence | 32 | 32 | 24 | 2 |
| h9-3851096057:case-06:3 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 3 |
| h9-3851096057:case-06:4 | descendant | 65,536 | 65,536 | 3,072 | 2 |
| h9-3851096057:case-07:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-3851096057:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096057:case-07:2 | hidden_cause, with evidence | 1,024 | 1,024 | 48 | 4 |
| h9-3851096057:case-07:3 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096057:case-07:4 | descendant | 512 | 512 | 24 | 3 |
| h9-3851096057:case-08:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096057:case-08:1 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 3 |
| h9-3851096057:case-08:2 | hidden_cause, with evidence | 262,144 | 262,144 | 192 | 2 |
| h9-3851096057:case-08:3 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096057:case-08:4 | descendant | 512 | 512 | 96 | 3 |
| h9-3851096057:case-09:0 | all_causes | 24 | 24 | 24 | 2 |
| h9-3851096057:case-09:1 | hidden_cause, with evidence | 16,384 | 16,384 | 192 | 3 |
| h9-3851096057:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096057:case-09:3 | hidden_cause, with evidence | 36 | 36 | 36 | 1 |
| h9-3851096057:case-09:4 | descendant | 128 | 128 | 24 | 2 |
| h9-3851096058:case-00:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096058:case-00:1 | hidden_cause, with evidence | 12 | 8 | 12 | 1 |
| h9-3851096058:case-00:2 | hidden_cause, with evidence | 32 | 32 | 16 | 2 |
| h9-3851096058:case-00:3 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 1 |
| h9-3851096058:case-00:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096058:case-01:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096058:case-01:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096058:case-01:3 | hidden_cause, with evidence | 512 | 512 | 48 | 2 |
| h9-3851096058:case-01:4 | descendant | 12 | 8 | 12 | 1 |
| h9-3851096058:case-02:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096058:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-02:2 | hidden_cause, with evidence | 32 | 32 | 16 | 2 |
| h9-3851096058:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-02:4 | descendant | 12 | 8 | 12 | 1 |
| h9-3851096058:case-03:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096058:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-03:2 | hidden_cause, with evidence | 32 | 32 | 16 | 2 |
| h9-3851096058:case-03:3 | hidden_cause, with evidence | 32 | 32 | 16 | 2 |
| h9-3851096058:case-03:4 | descendant | 512 | 512 | 48 | 1 |
| h9-3851096058:case-04:0 | all_causes | 512 | 512 | 48 | 1 |
| h9-3851096058:case-04:1 | hidden_cause, with evidence | 512 | 512 | 48 | 2 |
| h9-3851096058:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-04:3 | hidden_cause, with evidence | 512 | 512 | 48 | 2 |
| h9-3851096058:case-04:4 | descendant | 12 | 8 | 12 | 1 |
| h9-3851096058:case-05:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-3851096058:case-05:1 | hidden_cause, no other evidence | 12 | 8 | 12 | 2 |
| h9-3851096058:case-05:2 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-3851096058:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096058:case-05:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096058:case-06:0 | all_causes | 8 | 8 | 8 | 1 |
| h9-3851096058:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-06:2 | hidden_cause, with evidence | 512 | 512 | 48 | 1 |
| h9-3851096058:case-06:3 | hidden_cause, no other evidence | 12 | 8 | 12 | 2 |
| h9-3851096058:case-06:4 | descendant | 128 | 128 | 48 | 2 |
| h9-3851096058:case-07:0 | all_causes | 8 | 8 | 8 | 1 |
| h9-3851096058:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-07:4 | descendant | 24 | 8 | 24 | 2 |
| h9-3851096058:case-08:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096058:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-08:3 | hidden_cause, with evidence | 128 | 128 | 24 | 2 |
| h9-3851096058:case-08:4 | descendant | 8,192 | 8,192 | 192 | 1 |
| h9-3851096058:case-09:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096058:case-09:1 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 1 |
| h9-3851096058:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096058:case-09:3 | hidden_cause, with evidence | 12 | 8 | 12 | 2 |
| h9-3851096058:case-09:4 | descendant | 128 | 128 | 24 | 2 |
| h9-3851096059:case-00:0 | all_causes | 12 | 8 | 12 | 1 |
| h9-3851096059:case-00:1 | hidden_cause, with evidence | 128 | 64 | 128 | 2 |
| h9-3851096059:case-00:2 | hidden_cause, with evidence | 64 | 64 | 64 | 1 |
| h9-3851096059:case-00:3 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 1 |
| h9-3851096059:case-00:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096059:case-01:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096059:case-01:1 | hidden_cause, with evidence | 64 | 64 | 64 | 1 |
| h9-3851096059:case-01:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096059:case-01:3 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-01:4 | descendant | 128 | 128 | 64 | 2 |
| h9-3851096059:case-02:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-3851096059:case-02:1 | hidden_cause, with evidence | 1,536 | 256 | 1,536 | 1 |
| h9-3851096059:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096059:case-02:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 1 |
| h9-3851096059:case-02:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096059:case-03:0 | all_causes | 96 | 64 | 96 | 1 |
| h9-3851096059:case-03:1 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-03:2 | hidden_cause, with evidence | 64 | 64 | 64 | 1 |
| h9-3851096059:case-03:3 | hidden_cause, with evidence | 128 | 64 | 128 | 1 |
| h9-3851096059:case-03:4 | descendant | 128 | 128 | 32 | 1 |
| h9-3851096059:case-04:0 | all_causes | 384 | 128 | 384 | 1 |
| h9-3851096059:case-04:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096059:case-04:2 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-04:3 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-04:4 | descendant | 128 | 64 | 128 | 1 |
| h9-3851096059:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096059:case-05:1 | hidden_cause, with evidence | 64 | 32 | 64 | 2 |
| h9-3851096059:case-05:2 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-05:3 | hidden_cause, no other evidence | 32 | 24 | 32 | 2 |
| h9-3851096059:case-05:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096059:case-06:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-3851096059:case-06:1 | hidden_cause, with evidence | 1,536 | 256 | 1,536 | 2 |
| h9-3851096059:case-06:2 | hidden_cause, with evidence | 128 | 128 | 64 | 2 |
| h9-3851096059:case-06:3 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-06:4 | descendant | 512 | 512 | 512 | 2 |
| h9-3851096059:case-07:0 | all_causes | 12 | 6 | 12 | 1 |
| h9-3851096059:case-07:1 | hidden_cause, with evidence | 256 | 128 | 256 | 2 |
| h9-3851096059:case-07:2 | hidden_cause, with evidence | 128 | 128 | 128 | 2 |
| h9-3851096059:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096059:case-07:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096059:case-08:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-3851096059:case-08:1 | hidden_cause, with evidence | 64 | 32 | 64 | 2 |
| h9-3851096059:case-08:2 | hidden_cause, with evidence | 2,048 | 2,048 | 2,048 | 1 |
| h9-3851096059:case-08:3 | hidden_cause, with evidence | 32 | 32 | 16 | 1 |
| h9-3851096059:case-08:4 | descendant | 128 | 64 | 128 | 1 |
| h9-3851096059:case-09:0 | all_causes | 32 | 24 | 32 | 1 |
| h9-3851096059:case-09:1 | hidden_cause, with evidence | 128 | 128 | 32 | 1 |
| h9-3851096059:case-09:2 | hidden_cause, with evidence | 128 | 128 | 64 | 2 |
| h9-3851096059:case-09:3 | hidden_cause, with evidence | 128 | 128 | 32 | 2 |
| h9-3851096059:case-09:4 | descendant | 128 | 128 | 32 | 1 |
| h9-3851096060:case-00:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096060:case-00:1 | hidden_cause, with evidence | 48 | 48 | 48 | 2 |
| h9-3851096060:case-00:2 | hidden_cause, with evidence | 18 | 18 | 16 | 2 |
| h9-3851096060:case-00:3 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-3851096060:case-00:4 | descendant | 18 | 18 | 16 | 2 |
| h9-3851096060:case-01:0 | all_causes | 54 | 54 | 48 | 2 |
| h9-3851096060:case-01:1 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-3851096060:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-01:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096060:case-02:0 | all_causes | 16 | 16 | 16 | 2 |
| h9-3851096060:case-02:1 | hidden_cause, with evidence | 6 | 6 | 6 | 0 |
| h9-3851096060:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096060:case-02:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096060:case-02:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096060:case-03:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-3851096060:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-03:2 | hidden_cause, with evidence | 54 | 54 | 48 | 2 |
| h9-3851096060:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-03:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096060:case-04:0 | all_causes | 54 | 54 | 24 | 2 |
| h9-3851096060:case-04:1 | hidden_cause, with evidence | 108 | 108 | 48 | 2 |
| h9-3851096060:case-04:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-3851096060:case-04:3 | hidden_cause, with evidence | 54 | 54 | 48 | 2 |
| h9-3851096060:case-04:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096060:case-05:0 | all_causes | 18 | 18 | 16 | 2 |
| h9-3851096060:case-05:1 | hidden_cause, with evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-05:2 | hidden_cause, with evidence | 18 | 18 | 16 | 2 |
| h9-3851096060:case-05:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 2 |
| h9-3851096060:case-05:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096060:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096060:case-06:1 | hidden_cause, with evidence | 48 | 48 | 48 | 2 |
| h9-3851096060:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-06:3 | hidden_cause, no other evidence | 54 | 54 | 48 | 2 |
| h9-3851096060:case-06:4 | descendant | 54 | 54 | 24 | 2 |
| h9-3851096060:case-07:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096060:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-07:3 | hidden_cause, with evidence | 54 | 54 | 24 | 2 |
| h9-3851096060:case-07:4 | descendant | 54 | 54 | 24 | 2 |
| h9-3851096060:case-08:0 | all_causes | 18 | 18 | 16 | 2 |
| h9-3851096060:case-08:1 | hidden_cause, with evidence | 18 | 18 | 16 | 2 |
| h9-3851096060:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-08:4 | descendant | 18 | 18 | 16 | 2 |
| h9-3851096060:case-09:0 | all_causes | 18 | 18 | 16 | 2 |
| h9-3851096060:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096060:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096060:case-09:3 | hidden_cause, with evidence | 36 | 36 | 36 | 2 |
| h9-3851096060:case-09:4 | descendant | 36 | 36 | 24 | 2 |
| h9-3851096061:case-00:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-3851096061:case-00:1 | hidden_cause, with evidence | 54 | 54 | 54 | 1 |
| h9-3851096061:case-00:2 | hidden_cause, with evidence | 48 | 32 | 48 | 2 |
| h9-3851096061:case-00:3 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096061:case-00:4 | descendant | 24 | 18 | 24 | 1 |
| h9-3851096061:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096061:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096061:case-01:2 | hidden_cause, with evidence | 32 | 32 | 16 | 1 |
| h9-3851096061:case-01:3 | hidden_cause, with evidence | 256 | 256 | 48 | 1 |
| h9-3851096061:case-01:4 | descendant | 6 | 6 | 6 | 0 |
| h9-3851096061:case-02:0 | all_causes | 24 | 18 | 24 | 1 |
| h9-3851096061:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096061:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096061:case-02:4 | descendant | 128 | 128 | 32 | 1 |
| h9-3851096061:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096061:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-03:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-03:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-03:4 | descendant | 6 | 6 | 6 | 0 |
| h9-3851096061:case-04:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096061:case-04:1 | hidden_cause, with evidence | 162 | 162 | 162 | 2 |
| h9-3851096061:case-04:2 | hidden_cause, with evidence | 48 | 18 | 48 | 2 |
| h9-3851096061:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096061:case-04:4 | descendant | 256 | 256 | 256 | 0 |
| h9-3851096061:case-05:0 | all_causes | 24 | 18 | 24 | 1 |
| h9-3851096061:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096061:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096061:case-05:3 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-3851096061:case-05:4 | descendant | 32 | 32 | 16 | 1 |
| h9-3851096061:case-06:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-3851096061:case-06:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-06:2 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-3851096061:case-06:3 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-3851096061:case-06:4 | descendant | 18 | 18 | 18 | 2 |
| h9-3851096061:case-07:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096061:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096061:case-07:2 | hidden_cause, no other evidence | 48 | 18 | 48 | 2 |
| h9-3851096061:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-07:4 | descendant | 6 | 6 | 6 | 0 |
| h9-3851096061:case-08:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-3851096061:case-08:1 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096061:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096061:case-08:3 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-3851096061:case-08:4 | descendant | 24 | 18 | 24 | 2 |
| h9-3851096061:case-09:0 | all_causes | 18 | 18 | 18 | 1 |
| h9-3851096061:case-09:1 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-3851096061:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096061:case-09:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096061:case-09:4 | descendant | 12 | 6 | 12 | 1 |
| h9-3851096062:case-00:0 | all_causes | 12 | 8 | 12 | 1 |
| h9-3851096062:case-00:1 | hidden_cause, with evidence | 54 | 54 | 24 | 2 |
| h9-3851096062:case-00:2 | hidden_cause, with evidence | 486 | 18 | 486 | 2 |
| h9-3851096062:case-00:3 | hidden_cause, with evidence | 162 | 162 | 162 | 2 |
| h9-3851096062:case-00:4 | descendant | 24 | 18 | 24 | 2 |
| h9-3851096062:case-01:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-3851096062:case-01:1 | hidden_cause, with evidence | 4,374 | 4,374 | 4,374 | 1 |
| h9-3851096062:case-01:2 | hidden_cause, with evidence | 4,374 | 4,374 | 4,374 | 2 |
| h9-3851096062:case-01:3 | hidden_cause, with evidence | 4,374 | 4,374 | 4,374 | 0 |
| h9-3851096062:case-01:4 | descendant | 4,374 | 4,374 | 4,374 | 1 |
| h9-3851096062:case-02:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-3851096062:case-02:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096062:case-02:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-02:4 | descendant | 12 | 8 | 12 | 2 |
| h9-3851096062:case-03:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-3851096062:case-03:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-03:2 | hidden_cause, with evidence | 12 | 8 | 12 | 2 |
| h9-3851096062:case-03:3 | hidden_cause, with evidence | 54 | 54 | 54 | 2 |
| h9-3851096062:case-03:4 | descendant | 162 | 162 | 48 | 4 |
| h9-3851096062:case-04:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-3851096062:case-04:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-04:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-04:3 | hidden_cause, with evidence | 12 | 8 | 12 | 2 |
| h9-3851096062:case-04:4 | descendant | 972 | 972 | 96 | 2 |
| h9-3851096062:case-05:0 | all_causes | 24 | 16 | 24 | 1 |
| h9-3851096062:case-05:1 | hidden_cause, with evidence | 54 | 54 | 24 | 3 |
| h9-3851096062:case-05:2 | hidden_cause, with evidence | 486 | 486 | 486 | 2 |
| h9-3851096062:case-05:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-05:4 | descendant | 18 | 18 | 18 | 2 |
| h9-3851096062:case-06:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-3851096062:case-06:1 | hidden_cause, with evidence | 1,458 | 1,458 | 1,458 | 5 |
| h9-3851096062:case-06:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-06:3 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-06:4 | descendant | 54 | 54 | 48 | 2 |
| h9-3851096062:case-07:0 | all_causes | 162 | 162 | 48 | 1 |
| h9-3851096062:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096062:case-07:2 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-3851096062:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096062:case-07:4 | descendant | 13,122 | 13,122 | 13,122 | 1 |
| h9-3851096062:case-08:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096062:case-08:1 | hidden_cause, with evidence | 486 | 486 | 486 | 1 |
| h9-3851096062:case-08:2 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-08:3 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-3851096062:case-08:4 | descendant | 24 | 18 | 24 | 2 |
| h9-3851096062:case-09:0 | all_causes | 486 | 486 | 96 | 1 |
| h9-3851096062:case-09:1 | hidden_cause, no other evidence | 9 | 9 | 9 | 0 |
| h9-3851096062:case-09:2 | hidden_cause, with evidence | 4,374 | 4,374 | 4,374 | 2 |
| h9-3851096062:case-09:3 | hidden_cause, with evidence | 4,374 | 8 | 4,374 | 2 |
| h9-3851096062:case-09:4 | descendant | 486 | 486 | 192 | 2 |
| h9-3851096063:case-00:0 | all_causes | 12 | 6 | 12 | 1 |
| h9-3851096063:case-00:1 | hidden_cause, with evidence | 192 | 32 | 192 | 1 |
| h9-3851096063:case-00:2 | hidden_cause, with evidence | 131,072 | 131,072 | 131,072 | 0 |
| h9-3851096063:case-00:3 | hidden_cause, with evidence | 96 | 16 | 96 | 2 |
| h9-3851096063:case-00:4 | descendant | 32 | 32 | 32 | 0 |
| h9-3851096063:case-01:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-3851096063:case-01:1 | hidden_cause, with evidence | 768 | 32 | 768 | 3 |
| h9-3851096063:case-01:2 | hidden_cause, with evidence | 192 | 64 | 192 | 1 |
| h9-3851096063:case-01:3 | hidden_cause, with evidence | 128 | 128 | 128 | 2 |
| h9-3851096063:case-01:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096063:case-02:0 | all_causes | 12 | 6 | 12 | 1 |
| h9-3851096063:case-02:1 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-3851096063:case-02:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-3851096063:case-02:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096063:case-02:4 | descendant | 64 | 32 | 64 | 1 |
| h9-3851096063:case-03:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-3851096063:case-03:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-3851096063:case-03:2 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-3851096063:case-03:3 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-3851096063:case-03:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096063:case-04:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-3851096063:case-04:1 | hidden_cause, with evidence | 64 | 32 | 64 | 1 |
| h9-3851096063:case-04:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096063:case-04:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096063:case-04:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096063:case-05:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-3851096063:case-05:1 | hidden_cause, with evidence | 32 | 6 | 32 | 2 |
| h9-3851096063:case-05:2 | hidden_cause, with evidence | 192 | 128 | 192 | 1 |
| h9-3851096063:case-05:3 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 0 |
| h9-3851096063:case-05:4 | descendant | 32 | 32 | 32 | 0 |
| h9-3851096063:case-06:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-3851096063:case-06:1 | hidden_cause, with evidence | 96 | 64 | 96 | 2 |
| h9-3851096063:case-06:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096063:case-06:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096063:case-06:4 | descendant | 192 | 64 | 192 | 3 |
| h9-3851096063:case-07:0 | all_causes | 96 | 32 | 96 | 1 |
| h9-3851096063:case-07:1 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096063:case-07:2 | hidden_cause, with evidence | 192 | 128 | 192 | 3 |
| h9-3851096063:case-07:3 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-3851096063:case-07:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096063:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096063:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096063:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096063:case-08:3 | hidden_cause, with evidence | 768 | 256 | 768 | 3 |
| h9-3851096063:case-08:4 | descendant | 36 | 36 | 36 | 0 |
| h9-3851096063:case-09:0 | all_causes | 32 | 32 | 32 | 0 |
| h9-3851096063:case-09:1 | hidden_cause, with evidence | 128 | 128 | 128 | 0 |
| h9-3851096063:case-09:2 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096063:case-09:3 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-3851096063:case-09:4 | descendant | 32 | 32 | 32 | 0 |
| h9-3851096064:case-00:0 | all_causes | 128 | 128 | 48 | 1 |
| h9-3851096064:case-00:1 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-3851096064:case-00:2 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-3851096064:case-00:3 | hidden_cause, with evidence | 24 | 24 | 24 | 2 |
| h9-3851096064:case-00:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096064:case-01:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-3851096064:case-01:1 | hidden_cause, with evidence | 24 | 24 | 24 | 0 |
| h9-3851096064:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096064:case-01:3 | hidden_cause, no other evidence | 27 | 27 | 27 | 0 |
| h9-3851096064:case-01:4 | descendant | 18 | 18 | 18 | 0 |
| h9-3851096064:case-02:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-3851096064:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096064:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096064:case-02:3 | hidden_cause, with evidence | 27 | 27 | 27 | 0 |
| h9-3851096064:case-02:4 | descendant | 27 | 27 | 27 | 0 |
| h9-3851096064:case-03:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-3851096064:case-03:1 | hidden_cause, no other evidence | 32 | 32 | 24 | 1 |
| h9-3851096064:case-03:2 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 2 |
| h9-3851096064:case-03:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 2 |
| h9-3851096064:case-03:4 | descendant | 128 | 128 | 48 | 1 |
| h9-3851096064:case-04:0 | all_causes | 27 | 27 | 27 | 0 |
| h9-3851096064:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096064:case-04:2 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 2 |
| h9-3851096064:case-04:3 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096064:case-04:4 | descendant | 2,048 | 2,048 | 96 | 2 |
| h9-3851096064:case-05:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096064:case-05:1 | hidden_cause, with evidence | 128 | 128 | 48 | 1 |
| h9-3851096064:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096064:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096064:case-05:4 | descendant | 6 | 6 | 6 | 0 |
| h9-3851096064:case-06:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096064:case-06:1 | hidden_cause, no other evidence | 24 | 24 | 24 | 0 |
| h9-3851096064:case-06:2 | hidden_cause, with evidence | 27 | 27 | 27 | 0 |
| h9-3851096064:case-06:3 | hidden_cause, with evidence | 1,024 | 1,024 | 96 | 2 |
| h9-3851096064:case-06:4 | descendant | 128 | 128 | 48 | 1 |
| h9-3851096064:case-07:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096064:case-07:1 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096064:case-07:2 | hidden_cause, with evidence | 24 | 24 | 24 | 2 |
| h9-3851096064:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096064:case-07:4 | descendant | 27 | 27 | 27 | 0 |
| h9-3851096064:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096064:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096064:case-08:2 | hidden_cause, with evidence | 32 | 32 | 24 | 1 |
| h9-3851096064:case-08:3 | hidden_cause, no other evidence | 24 | 24 | 24 | 2 |
| h9-3851096064:case-08:4 | descendant | 27 | 27 | 27 | 0 |
| h9-3851096064:case-09:0 | all_causes | 27 | 27 | 27 | 0 |
| h9-3851096064:case-09:1 | hidden_cause, with evidence | 24 | 24 | 24 | 2 |
| h9-3851096064:case-09:2 | hidden_cause, with evidence | 24 | 24 | 24 | 2 |
| h9-3851096064:case-09:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-3851096064:case-09:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096065:case-00:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-3851096065:case-00:1 | hidden_cause, with evidence | 1,024 | 1,024 | 64 | 5 |
| h9-3851096065:case-00:2 | hidden_cause, with evidence | 1,296 | 1,296 | 192 | 4 |
| h9-3851096065:case-00:3 | hidden_cause, with evidence | 1,024 | 1,024 | 64 | 3 |
| h9-3851096065:case-00:4 | descendant | 108 | 108 | 72 | 3 |
| h9-3851096065:case-01:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-3851096065:case-01:1 | hidden_cause, with evidence | 32,768 | 32,768 | 576 | 3 |
| h9-3851096065:case-01:2 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 1 |
| h9-3851096065:case-01:3 | hidden_cause, with evidence | 64 | 64 | 16 | 2 |
| h9-3851096065:case-01:4 | descendant | 32 | 32 | 24 | 3 |
| h9-3851096065:case-02:0 | all_causes | 32 | 32 | 12 | 2 |
| h9-3851096065:case-02:1 | hidden_cause, with evidence | 104,976 | 34,992 | 104,976 | 3 |
| h9-3851096065:case-02:2 | hidden_cause, with evidence | 419,904 | 419,904 | 2,304 | 4 |
| h9-3851096065:case-02:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096065:case-02:4 | descendant | 32,768 | 32,768 | 384 | 1 |
| h9-3851096065:case-03:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-3851096065:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096065:case-03:2 | hidden_cause, with evidence | 96 | 16 | 96 | 2 |
| h9-3851096065:case-03:3 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-3851096065:case-03:4 | descendant | 2,048 | 2,048 | 96 | 2 |
| h9-3851096065:case-04:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-3851096065:case-04:1 | hidden_cause, with evidence | 4,096 | 4,096 | 96 | 2 |
| h9-3851096065:case-04:2 | hidden_cause, with evidence | 2,048 | 2,048 | 96 | 1 |
| h9-3851096065:case-04:3 | hidden_cause, with evidence | 16,384 | 16,384 | 288 | 3 |
| h9-3851096065:case-04:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096065:case-05:0 | all_causes | 16 | 8 | 16 | 1 |
| h9-3851096065:case-05:1 | hidden_cause, with evidence | 32 | 32 | 24 | 2 |
| h9-3851096065:case-05:2 | hidden_cause, with evidence | 32 | 32 | 24 | 2 |
| h9-3851096065:case-05:3 | hidden_cause, with evidence | 131,072 | 131,072 | 1,152 | 3 |
| h9-3851096065:case-05:4 | descendant | 108 | 108 | 72 | 3 |
| h9-3851096065:case-06:0 | all_causes | 32 | 32 | 24 | 1 |
| h9-3851096065:case-06:1 | hidden_cause, with evidence | 8,192 | 8,192 | 192 | 1 |
| h9-3851096065:case-06:2 | hidden_cause, with evidence | 192 | 32 | 192 | 4 |
| h9-3851096065:case-06:3 | hidden_cause, no other evidence | 128 | 128 | 36 | 3 |
| h9-3851096065:case-06:4 | descendant | 32 | 32 | 24 | 3 |
| h9-3851096065:case-07:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096065:case-07:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096065:case-07:2 | hidden_cause, with evidence | 32 | 32 | 24 | 2 |
| h9-3851096065:case-07:3 | hidden_cause, with evidence | 128 | 128 | 36 | 3 |
| h9-3851096065:case-07:4 | descendant | 128 | 128 | 36 | 3 |
| h9-3851096065:case-08:0 | all_causes | 512 | 512 | 48 | 2 |
| h9-3851096065:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096065:case-08:2 | hidden_cause, with evidence | 104,976 | 104,976 | 78,732 | 5 |
| h9-3851096065:case-08:3 | hidden_cause, with evidence | 1,024 | 1,024 | 64 | 3 |
| h9-3851096065:case-08:4 | descendant | 32 | 32 | 24 | 2 |
| h9-3851096065:case-09:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096065:case-09:1 | hidden_cause, with evidence | 2,048 | 2,048 | 144 | 3 |
| h9-3851096065:case-09:2 | hidden_cause, with evidence | 1,024 | 1,024 | 64 | 3 |
| h9-3851096065:case-09:3 | hidden_cause, with evidence | 2,048 | 2,048 | 144 | 3 |
| h9-3851096065:case-09:4 | descendant | 512 | 512 | 48 | 2 |
| h9-3851096066:case-00:0 | all_causes | 162 | 162 | 48 | 1 |
| h9-3851096066:case-00:1 | hidden_cause, with evidence | 128 | 128 | 96 | 1 |
| h9-3851096066:case-00:2 | hidden_cause, with evidence | 4,096 | 4,096 | 512 | 3 |
| h9-3851096066:case-00:3 | hidden_cause, with evidence | 4,374 | 4,374 | 384 | 2 |
| h9-3851096066:case-00:4 | descendant | 8,192 | 8,192 | 1,536 | 3 |
| h9-3851096066:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096066:case-01:1 | hidden_cause, with evidence | 4,374 | 4,374 | 384 | 2 |
| h9-3851096066:case-01:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096066:case-01:3 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-3851096066:case-01:4 | descendant | 48 | 32 | 48 | 1 |
| h9-3851096066:case-02:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096066:case-02:1 | hidden_cause, with evidence | 54 | 54 | 24 | 1 |
| h9-3851096066:case-02:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-3851096066:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096066:case-02:4 | descendant | 16,384 | 16,384 | 192 | 3 |
| h9-3851096066:case-03:0 | all_causes | 486 | 486 | 96 | 2 |
| h9-3851096066:case-03:1 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096066:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096066:case-03:3 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-3851096066:case-03:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096066:case-04:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096066:case-04:1 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-3851096066:case-04:2 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096066:case-04:3 | hidden_cause, with evidence | 128 | 128 | 24 | 1 |
| h9-3851096066:case-04:4 | descendant | 486 | 486 | 96 | 2 |
| h9-3851096066:case-05:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-3851096066:case-05:1 | hidden_cause, with evidence | 128 | 128 | 96 | 1 |
| h9-3851096066:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096066:case-05:3 | hidden_cause, with evidence | 131,072 | 131,072 | 3,072 | 3 |
| h9-3851096066:case-05:4 | descendant | 4 | 4 | 4 | 0 |
| h9-3851096066:case-06:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-3851096066:case-06:1 | hidden_cause, with evidence | 4,374 | 4,374 | 384 | 3 |
| h9-3851096066:case-06:2 | hidden_cause, with evidence | 4,374 | 4,374 | 384 | 2 |
| h9-3851096066:case-06:3 | hidden_cause, with evidence | 32 | 32 | 16 | 1 |
| h9-3851096066:case-06:4 | descendant | 162 | 162 | 48 | 3 |
| h9-3851096066:case-07:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096066:case-07:1 | hidden_cause, with evidence | 972 | 972 | 192 | 3 |
| h9-3851096066:case-07:2 | hidden_cause, with evidence | 128 | 128 | 128 | 1 |
| h9-3851096066:case-07:3 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-3851096066:case-07:4 | descendant | 32 | 32 | 16 | 1 |
| h9-3851096066:case-08:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096066:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096066:case-08:2 | hidden_cause, with evidence | 486 | 486 | 96 | 3 |
| h9-3851096066:case-08:3 | hidden_cause, with evidence | 16 | 16 | 16 | 1 |
| h9-3851096066:case-08:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096066:case-09:0 | all_causes | 128 | 128 | 24 | 1 |
| h9-3851096066:case-09:1 | hidden_cause, with evidence | 1,458 | 1,458 | 192 | 3 |
| h9-3851096066:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096066:case-09:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096066:case-09:4 | descendant | 16 | 16 | 16 | 1 |
| h9-3851096067:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096067:case-00:1 | hidden_cause, with evidence | 48 | 32 | 48 | 1 |
| h9-3851096067:case-00:2 | hidden_cause, with evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-00:3 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 2 |
| h9-3851096067:case-00:4 | descendant | 131,072 | 131,072 | 768 | 2 |
| h9-3851096067:case-01:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096067:case-01:1 | hidden_cause, with evidence | 96 | 64 | 96 | 1 |
| h9-3851096067:case-01:2 | hidden_cause, with evidence | 24 | 18 | 24 | 1 |
| h9-3851096067:case-01:3 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-3851096067:case-01:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096067:case-02:0 | all_causes | 6 | 6 | 6 | 1 |
| h9-3851096067:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-02:2 | hidden_cause, with evidence | 162 | 162 | 162 | 1 |
| h9-3851096067:case-02:3 | hidden_cause, with evidence | 131,072 | 131,072 | 768 | 1 |
| h9-3851096067:case-02:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096067:case-03:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096067:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-03:2 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 2 |
| h9-3851096067:case-03:3 | hidden_cause, with evidence | 13,122 | 13,122 | 13,122 | 2 |
| h9-3851096067:case-03:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-3851096067:case-04:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-3851096067:case-04:1 | hidden_cause, with evidence | 18 | 18 | 18 | 1 |
| h9-3851096067:case-04:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-04:3 | hidden_cause, with evidence | 1,458 | 1,458 | 1,458 | 2 |
| h9-3851096067:case-04:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096067:case-05:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096067:case-05:1 | hidden_cause, with evidence | 486 | 486 | 486 | 2 |
| h9-3851096067:case-05:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 1 |
| h9-3851096067:case-05:4 | descendant | 54 | 54 | 54 | 2 |
| h9-3851096067:case-06:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096067:case-06:1 | hidden_cause, with evidence | 162 | 162 | 162 | 1 |
| h9-3851096067:case-06:2 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-3851096067:case-06:3 | hidden_cause, with evidence | 162 | 162 | 162 | 2 |
| h9-3851096067:case-06:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096067:case-07:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096067:case-07:1 | hidden_cause, with evidence | 486 | 486 | 486 | 2 |
| h9-3851096067:case-07:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-07:3 | hidden_cause, with evidence | 54 | 54 | 54 | 1 |
| h9-3851096067:case-07:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-3851096067:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096067:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-08:3 | hidden_cause, with evidence | 324 | 324 | 243 | 1 |
| h9-3851096067:case-08:4 | descendant | 131,072 | 131,072 | 768 | 1 |
| h9-3851096067:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096067:case-09:1 | hidden_cause, with evidence | 96 | 64 | 96 | 1 |
| h9-3851096067:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 1 |
| h9-3851096067:case-09:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096067:case-09:4 | descendant | 131,072 | 131,072 | 768 | 3 |
| h9-3851096068:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096068:case-00:1 | hidden_cause, with evidence | 32 | 32 | 16 | 1 |
| h9-3851096068:case-00:2 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-00:3 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-00:4 | descendant | 32 | 32 | 16 | 1 |
| h9-3851096068:case-01:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-3851096068:case-01:1 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-3851096068:case-01:2 | hidden_cause, with evidence | 262,144 | 262,144 | 262,144 | 0 |
| h9-3851096068:case-01:3 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-3851096068:case-01:4 | descendant | 32 | 32 | 16 | 1 |
| h9-3851096068:case-02:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096068:case-02:1 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-3851096068:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-02:3 | hidden_cause, with evidence | 262,144 | 262,144 | 262,144 | 0 |
| h9-3851096068:case-02:4 | descendant | 8 | 8 | 8 | 1 |
| h9-3851096068:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096068:case-03:1 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-03:2 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096068:case-03:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-03:4 | descendant | 12 | 8 | 12 | 1 |
| h9-3851096068:case-04:0 | all_causes | 12 | 8 | 12 | 1 |
| h9-3851096068:case-04:1 | hidden_cause, with evidence | 262,144 | 262,144 | 262,144 | 0 |
| h9-3851096068:case-04:2 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-3851096068:case-04:3 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-3851096068:case-04:4 | descendant | 12 | 8 | 12 | 1 |
| h9-3851096068:case-05:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-3851096068:case-05:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-05:2 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-05:3 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-05:4 | descendant | 32 | 32 | 16 | 1 |
| h9-3851096068:case-06:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-3851096068:case-06:1 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-3851096068:case-06:2 | hidden_cause, no other evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-06:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-06:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096068:case-07:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096068:case-07:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-07:2 | hidden_cause, with evidence | 12 | 8 | 12 | 1 |
| h9-3851096068:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-07:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096068:case-08:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096068:case-08:1 | hidden_cause, no other evidence | 24 | 8 | 24 | 2 |
| h9-3851096068:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-08:3 | hidden_cause, with evidence | 48 | 16 | 48 | 2 |
| h9-3851096068:case-08:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096068:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096068:case-09:1 | hidden_cause, no other evidence | 16 | 16 | 16 | 0 |
| h9-3851096068:case-09:2 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-09:3 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096068:case-09:4 | descendant | 262,144 | 262,144 | 262,144 | 0 |
| h9-3851096069:case-00:0 | all_causes | 12 | 8 | 12 | 2 |
| h9-3851096069:case-00:1 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 2 |
| h9-3851096069:case-00:2 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-00:3 | hidden_cause, with evidence | 24 | 16 | 24 | 2 |
| h9-3851096069:case-00:4 | descendant | 12 | 8 | 12 | 2 |
| h9-3851096069:case-01:0 | all_causes | 768 | 256 | 768 | 12 |
| h9-3851096069:case-01:1 | hidden_cause, with evidence | 32,768 | 32,768 | 32,768 | 2 |
| h9-3851096069:case-01:2 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 1 |
| h9-3851096069:case-01:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096069:case-01:4 | descendant | 24 | 18 | 24 | 2 |
| h9-3851096069:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096069:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096069:case-02:2 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-3851096069:case-02:3 | hidden_cause, with evidence | 48 | 32 | 48 | 2 |
| h9-3851096069:case-02:4 | descendant | 384 | 128 | 384 | 1 |
| h9-3851096069:case-03:0 | all_causes | 1,536 | 512 | 1,536 | 11 |
| h9-3851096069:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096069:case-03:2 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-03:3 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-03:4 | descendant | 24 | 16 | 24 | 2 |
| h9-3851096069:case-04:0 | all_causes | 1,536 | 512 | 1,536 | 11 |
| h9-3851096069:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096069:case-04:2 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-04:3 | hidden_cause, no other evidence | 48 | 32 | 48 | 2 |
| h9-3851096069:case-04:4 | descendant | 48 | 32 | 48 | 2 |
| h9-3851096069:case-05:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-3851096069:case-05:1 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-3851096069:case-05:2 | hidden_cause, with evidence | 96 | 64 | 96 | 2 |
| h9-3851096069:case-05:3 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-05:4 | descendant | 24 | 18 | 24 | 2 |
| h9-3851096069:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096069:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096069:case-06:2 | hidden_cause, with evidence | 768 | 256 | 768 | 1 |
| h9-3851096069:case-06:3 | hidden_cause, with evidence | 768 | 256 | 768 | 1 |
| h9-3851096069:case-06:4 | descendant | 24 | 18 | 24 | 2 |
| h9-3851096069:case-07:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096069:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096069:case-07:2 | hidden_cause, with evidence | 54 | 54 | 48 | 2 |
| h9-3851096069:case-07:3 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-07:4 | descendant | 54 | 54 | 48 | 2 |
| h9-3851096069:case-08:0 | all_causes | 384 | 128 | 384 | 13 |
| h9-3851096069:case-08:1 | hidden_cause, with evidence | 12 | 8 | 12 | 2 |
| h9-3851096069:case-08:2 | hidden_cause, no other evidence | 24 | 18 | 24 | 2 |
| h9-3851096069:case-08:3 | hidden_cause, with evidence | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-08:4 | descendant | 1,536 | 512 | 1,536 | 1 |
| h9-3851096069:case-09:0 | all_causes | 13,122 | 13,122 | 768 | 1 |
| h9-3851096069:case-09:1 | hidden_cause, with evidence | 24 | 18 | 24 | 2 |
| h9-3851096069:case-09:2 | hidden_cause, no other evidence | 54 | 54 | 48 | 2 |
| h9-3851096069:case-09:3 | hidden_cause, with evidence | 13,122 | 13,122 | 768 | 2 |
| h9-3851096069:case-09:4 | descendant | 54 | 54 | 48 | 2 |
| h9-3851096070:case-00:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-3851096070:case-00:1 | hidden_cause, with evidence | 486 | 486 | 96 | 1 |
| h9-3851096070:case-00:2 | hidden_cause, with evidence | 108 | 108 | 108 | 1 |
| h9-3851096070:case-00:3 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-3851096070:case-00:4 | descendant | 216 | 216 | 108 | 1 |
| h9-3851096070:case-01:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-3851096070:case-01:1 | hidden_cause, with evidence | 5,184 | 5,184 | 1,152 | 2 |
| h9-3851096070:case-01:2 | hidden_cause, with evidence | 324 | 324 | 324 | 1 |
| h9-3851096070:case-01:3 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-01:4 | descendant | 162 | 162 | 48 | 1 |
| h9-3851096070:case-02:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096070:case-02:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-02:2 | hidden_cause, with evidence | 2,916 | 2,916 | 384 | 1 |
| h9-3851096070:case-02:3 | hidden_cause, with evidence | 972 | 972 | 192 | 1 |
| h9-3851096070:case-02:4 | descendant | 1,944 | 1,944 | 384 | 1 |
| h9-3851096070:case-03:0 | all_causes | 648 | 648 | 192 | 1 |
| h9-3851096070:case-03:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-03:2 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-03:3 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-03:4 | descendant | 36 | 36 | 36 | 0 |
| h9-3851096070:case-04:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-3851096070:case-04:1 | hidden_cause, with evidence | 972 | 972 | 192 | 1 |
| h9-3851096070:case-04:2 | hidden_cause, no other evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-04:3 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-04:4 | descendant | 324 | 324 | 324 | 1 |
| h9-3851096070:case-05:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-3851096070:case-05:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-05:2 | hidden_cause, with evidence | 108 | 108 | 108 | 1 |
| h9-3851096070:case-05:3 | hidden_cause, with evidence | 648 | 648 | 192 | 1 |
| h9-3851096070:case-05:4 | descendant | 36 | 36 | 36 | 0 |
| h9-3851096070:case-06:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096070:case-06:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-06:2 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-06:3 | hidden_cause, with evidence | 324 | 324 | 324 | 1 |
| h9-3851096070:case-06:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096070:case-07:0 | all_causes | 9 | 9 | 9 | 0 |
| h9-3851096070:case-07:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-07:2 | hidden_cause, with evidence | 3,888 | 3,888 | 1,296 | 2 |
| h9-3851096070:case-07:3 | hidden_cause, with evidence | 1,296 | 1,296 | 256 | 1 |
| h9-3851096070:case-07:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096070:case-08:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-3851096070:case-08:1 | hidden_cause, with evidence | 432 | 432 | 128 | 1 |
| h9-3851096070:case-08:2 | hidden_cause, with evidence | 18 | 18 | 12 | 1 |
| h9-3851096070:case-08:3 | hidden_cause, with evidence | 972 | 972 | 192 | 1 |
| h9-3851096070:case-08:4 | descendant | 864 | 864 | 768 | 1 |
| h9-3851096070:case-09:0 | all_causes | 36 | 36 | 36 | 0 |
| h9-3851096070:case-09:1 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-09:2 | hidden_cause, with evidence | 36 | 36 | 36 | 0 |
| h9-3851096070:case-09:3 | hidden_cause, with evidence | 108 | 108 | 108 | 1 |
| h9-3851096070:case-09:4 | descendant | 36 | 36 | 36 | 0 |
| h9-3851096071:case-00:0 | all_causes | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-00:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-00:2 | hidden_cause, no other evidence | 18 | 18 | 12 | 1 |
| h9-3851096071:case-00:3 | hidden_cause, with evidence | 324 | 324 | 96 | 2 |
| h9-3851096071:case-00:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-01:0 | all_causes | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-01:1 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-3851096071:case-01:2 | hidden_cause, with evidence | 768 | 512 | 768 | 1 |
| h9-3851096071:case-01:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096071:case-01:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-02:0 | all_causes | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096071:case-02:2 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096071:case-02:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-03:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096071:case-03:1 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-3851096071:case-03:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096071:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 1 |
| h9-3851096071:case-03:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-04:0 | all_causes | 24 | 12 | 24 | 1 |
| h9-3851096071:case-04:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-04:2 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-04:3 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-04:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-05:0 | all_causes | 18 | 18 | 12 | 1 |
| h9-3851096071:case-05:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096071:case-05:3 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-3851096071:case-05:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-06:0 | all_causes | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-06:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-06:2 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-06:3 | hidden_cause, no other evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-06:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-07:0 | all_causes | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-07:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-07:2 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-07:3 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-07:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-08:0 | all_causes | 12 | 6 | 12 | 1 |
| h9-3851096071:case-08:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-08:2 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-08:3 | hidden_cause, no other evidence | 54 | 54 | 48 | 1 |
| h9-3851096071:case-08:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-09:0 | all_causes | 48 | 16 | 48 | 1 |
| h9-3851096071:case-09:1 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096071:case-09:3 | hidden_cause, with evidence | 32,768 | 32,768 | 768 | 1 |
| h9-3851096071:case-09:4 | descendant | 32,768 | 32,768 | 768 | 1 |
| h9-3851096072:case-00:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-3851096072:case-00:1 | hidden_cause, with evidence | 1,024 | 1,024 | 512 | 1 |
| h9-3851096072:case-00:2 | hidden_cause, with evidence | 512 | 512 | 48 | 2 |
| h9-3851096072:case-00:3 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-3851096072:case-00:4 | descendant | 512 | 512 | 48 | 2 |
| h9-3851096072:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096072:case-01:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096072:case-01:2 | hidden_cause, with evidence | 256 | 256 | 256 | 1 |
| h9-3851096072:case-01:3 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-01:4 | descendant | 262,144 | 262,144 | 12,288 | 1 |
| h9-3851096072:case-02:0 | all_causes | 32 | 32 | 24 | 2 |
| h9-3851096072:case-02:1 | hidden_cause, no other evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-02:2 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-3851096072:case-02:3 | hidden_cause, with evidence | 32 | 32 | 32 | 0 |
| h9-3851096072:case-02:4 | descendant | 16 | 16 | 16 | 0 |
| h9-3851096072:case-03:0 | all_causes | 128 | 128 | 24 | 2 |
| h9-3851096072:case-03:1 | hidden_cause, with evidence | 65,536 | 65,536 | 6,144 | 1 |
| h9-3851096072:case-03:2 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096072:case-03:3 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-03:4 | descendant | 128 | 128 | 24 | 2 |
| h9-3851096072:case-04:0 | all_causes | 64 | 64 | 64 | 0 |
| h9-3851096072:case-04:1 | hidden_cause, with evidence | 256 | 256 | 256 | 1 |
| h9-3851096072:case-04:2 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-04:3 | hidden_cause, no other evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-04:4 | descendant | 32 | 32 | 24 | 1 |
| h9-3851096072:case-05:0 | all_causes | 32 | 32 | 12 | 2 |
| h9-3851096072:case-05:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096072:case-05:2 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-3851096072:case-05:3 | hidden_cause, no other evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-05:4 | descendant | 32 | 32 | 32 | 0 |
| h9-3851096072:case-06:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096072:case-06:1 | hidden_cause, with evidence | 1,024 | 1,024 | 512 | 1 |
| h9-3851096072:case-06:2 | hidden_cause, with evidence | 32 | 32 | 12 | 2 |
| h9-3851096072:case-06:3 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-06:4 | descendant | 64 | 64 | 64 | 0 |
| h9-3851096072:case-07:0 | all_causes | 16 | 16 | 16 | 1 |
| h9-3851096072:case-07:1 | hidden_cause, with evidence | 256 | 64 | 256 | 1 |
| h9-3851096072:case-07:2 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-07:3 | hidden_cause, no other evidence | 32 | 32 | 32 | 0 |
| h9-3851096072:case-07:4 | descendant | 16 | 16 | 16 | 1 |
| h9-3851096072:case-08:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096072:case-08:1 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-08:2 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-08:3 | hidden_cause, with evidence | 64 | 64 | 64 | 0 |
| h9-3851096072:case-08:4 | descendant | 256 | 256 | 256 | 1 |
| h9-3851096072:case-09:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096072:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 1 |
| h9-3851096072:case-09:2 | hidden_cause, with evidence | 512 | 256 | 512 | 1 |
| h9-3851096072:case-09:3 | hidden_cause, with evidence | 64 | 16 | 64 | 1 |
| h9-3851096072:case-09:4 | descendant | 256 | 256 | 256 | 1 |
| h9-3851096073:case-00:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096073:case-00:1 | hidden_cause, no other evidence | 128 | 128 | 24 | 2 |
| h9-3851096073:case-00:2 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096073:case-00:3 | hidden_cause, with evidence | 24 | 8 | 24 | 1 |
| h9-3851096073:case-00:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096073:case-01:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-3851096073:case-01:1 | hidden_cause, with evidence | 24 | 16 | 24 | 1 |
| h9-3851096073:case-01:2 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-3851096073:case-01:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096073:case-01:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096073:case-02:0 | all_causes | 24 | 8 | 24 | 1 |
| h9-3851096073:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096073:case-02:2 | hidden_cause, no other evidence | 12 | 8 | 12 | 1 |
| h9-3851096073:case-02:3 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-3851096073:case-02:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096073:case-03:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096073:case-03:1 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-3851096073:case-03:2 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096073:case-03:3 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096073:case-03:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096073:case-04:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-3851096073:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096073:case-04:2 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-3851096073:case-04:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096073:case-04:4 | descendant | 54 | 54 | 48 | 1 |
| h9-3851096073:case-05:0 | all_causes | 54 | 54 | 48 | 1 |
| h9-3851096073:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096073:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096073:case-05:3 | hidden_cause, with evidence | 32 | 32 | 12 | 1 |
| h9-3851096073:case-05:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096073:case-06:0 | all_causes | 32 | 32 | 32 | 1 |
| h9-3851096073:case-06:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 1 |
| h9-3851096073:case-06:2 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-3851096073:case-06:3 | hidden_cause, with evidence | 54 | 54 | 48 | 1 |
| h9-3851096073:case-06:4 | descendant | 24 | 8 | 24 | 1 |
| h9-3851096073:case-07:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096073:case-07:1 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096073:case-07:2 | hidden_cause, with evidence | 32 | 32 | 12 | 2 |
| h9-3851096073:case-07:3 | hidden_cause, with evidence | 32 | 32 | 32 | 1 |
| h9-3851096073:case-07:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096073:case-08:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096073:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 32 | 1 |
| h9-3851096073:case-08:2 | hidden_cause, no other evidence | 24 | 8 | 24 | 1 |
| h9-3851096073:case-08:3 | hidden_cause, no other evidence | 24 | 16 | 24 | 1 |
| h9-3851096073:case-08:4 | descendant | 32 | 32 | 32 | 1 |
| h9-3851096073:case-09:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096073:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096073:case-09:2 | hidden_cause, with evidence | 12 | 12 | 12 | 1 |
| h9-3851096073:case-09:3 | hidden_cause, with evidence | 162 | 162 | 96 | 1 |
| h9-3851096073:case-09:4 | descendant | 24 | 16 | 24 | 1 |
| h9-3851096074:case-00:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096074:case-00:1 | hidden_cause, with evidence | 144 | 96 | 144 | 1 |
| h9-3851096074:case-00:2 | hidden_cause, with evidence | 288 | 192 | 288 | 1 |
| h9-3851096074:case-00:3 | hidden_cause, with evidence | 768 | 768 | 768 | 0 |
| h9-3851096074:case-00:4 | descendant | 144 | 96 | 144 | 1 |
| h9-3851096074:case-01:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096074:case-01:1 | hidden_cause, with evidence | 196,608 | 196,608 | 2,304 | 3 |
| h9-3851096074:case-01:2 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-3851096074:case-01:3 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096074:case-01:4 | descendant | 576 | 384 | 576 | 1 |
| h9-3851096074:case-02:0 | all_causes | 24 | 24 | 24 | 1 |
| h9-3851096074:case-02:1 | hidden_cause, with evidence | 144 | 144 | 144 | 0 |
| h9-3851096074:case-02:2 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096074:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096074:case-02:4 | descendant | 18 | 18 | 18 | 0 |
| h9-3851096074:case-03:0 | all_causes | 4 | 4 | 4 | 0 |
| h9-3851096074:case-03:1 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-3851096074:case-03:2 | hidden_cause, with evidence | 384 | 384 | 384 | 0 |
| h9-3851096074:case-03:3 | hidden_cause, no other evidence | 4 | 4 | 4 | 0 |
| h9-3851096074:case-03:4 | descendant | 12 | 12 | 12 | 0 |
| h9-3851096074:case-04:0 | all_causes | 48 | 32 | 48 | 1 |
| h9-3851096074:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096074:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096074:case-04:3 | hidden_cause, with evidence | 72 | 72 | 72 | 1 |
| h9-3851096074:case-04:4 | descendant | 72 | 72 | 72 | 1 |
| h9-3851096074:case-05:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096074:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096074:case-05:2 | hidden_cause, with evidence | 144 | 96 | 144 | 1 |
| h9-3851096074:case-05:3 | hidden_cause, with evidence | 96 | 96 | 96 | 0 |
| h9-3851096074:case-05:4 | descendant | 144 | 96 | 144 | 1 |
| h9-3851096074:case-06:0 | all_causes | 16 | 16 | 16 | 0 |
| h9-3851096074:case-06:1 | hidden_cause, with evidence | 72 | 48 | 72 | 1 |
| h9-3851096074:case-06:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096074:case-06:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-3851096074:case-06:4 | descendant | 4 | 4 | 4 | 0 |
| h9-3851096074:case-07:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096074:case-07:1 | hidden_cause, with evidence | 768 | 768 | 768 | 0 |
| h9-3851096074:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 6 | 0 |
| h9-3851096074:case-07:3 | hidden_cause, no other evidence | 18 | 18 | 18 | 0 |
| h9-3851096074:case-07:4 | descendant | 18 | 18 | 18 | 0 |
| h9-3851096074:case-08:0 | all_causes | 18 | 18 | 18 | 0 |
| h9-3851096074:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 12 | 0 |
| h9-3851096074:case-08:2 | hidden_cause, with evidence | 18 | 18 | 18 | 0 |
| h9-3851096074:case-08:3 | hidden_cause, with evidence | 24 | 24 | 24 | 0 |
| h9-3851096074:case-08:4 | descendant | 576 | 384 | 576 | 1 |
| h9-3851096074:case-09:0 | all_causes | 6 | 6 | 6 | 0 |
| h9-3851096074:case-09:1 | hidden_cause, with evidence | 144 | 96 | 144 | 1 |
| h9-3851096074:case-09:2 | hidden_cause, with evidence | 144 | 96 | 144 | 1 |
| h9-3851096074:case-09:3 | hidden_cause, with evidence | 144 | 96 | 144 | 1 |
| h9-3851096074:case-09:4 | descendant | 6 | 6 | 6 | 0 |
| h9-3851096075:case-00:0 | all_causes | 512 | 512 | 512 | 0 |
| h9-3851096075:case-00:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-00:2 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-00:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-00:4 | descendant | 48 | 48 | 48 | 0 |
| h9-3851096075:case-01:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096075:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-01:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-01:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-01:4 | descendant | 48 | 48 | 48 | 0 |
| h9-3851096075:case-02:0 | all_causes | 512 | 512 | 512 | 0 |
| h9-3851096075:case-02:1 | hidden_cause, no other evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-02:2 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-02:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-02:4 | descendant | 48 | 48 | 48 | 0 |
| h9-3851096075:case-03:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-3851096075:case-03:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-03:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-03:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-03:4 | descendant | 48 | 48 | 48 | 0 |
| h9-3851096075:case-04:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-3851096075:case-04:1 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-04:4 | descendant | 512 | 512 | 512 | 0 |
| h9-3851096075:case-05:0 | all_causes | 8 | 8 | 8 | 0 |
| h9-3851096075:case-05:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-05:2 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-05:3 | hidden_cause, no other evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-05:4 | descendant | 48 | 48 | 48 | 0 |
| h9-3851096075:case-06:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-3851096075:case-06:1 | hidden_cause, with evidence | 48 | 48 | 48 | 0 |
| h9-3851096075:case-06:2 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-06:3 | hidden_cause, no other evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-06:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096075:case-07:0 | all_causes | 512 | 512 | 512 | 0 |
| h9-3851096075:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-07:3 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-07:4 | descendant | 8 | 8 | 8 | 0 |
| h9-3851096075:case-08:0 | all_causes | 48 | 48 | 48 | 0 |
| h9-3851096075:case-08:1 | hidden_cause, with evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-08:4 | descendant | 48 | 48 | 48 | 0 |
| h9-3851096075:case-09:0 | all_causes | 12 | 12 | 12 | 0 |
| h9-3851096075:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-09:2 | hidden_cause, no other evidence | 512 | 512 | 512 | 0 |
| h9-3851096075:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 8 | 0 |
| h9-3851096075:case-09:4 | descendant | 48 | 48 | 48 | 0 |

## Engine used

- core: `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/core/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest 3da446e65476738306cbbc6d2c3f67e2baf4f04e8801c71630f5c662087d5b87); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/mebn/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest 6be0104fe9d0f8cf5c6c7fbc803cf5dee480b0105bd0281d049ad83255d90bb9); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/learning/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest d78c54f0dfd97b8361c79379989a994709d4070e5e0427dc913a7e3aa1b0650e)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

Largest number of states of any attribute in these worlds: 4 (h9-3851096056:A1); the limit is 10 (R29).
