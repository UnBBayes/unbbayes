# H9 memory per query (R27)

One JVM per query under `heavyrun --max-gb 20`, `-Xmx19g`, sequential. **Footprint** = heavyrun's peak physical footprint (compressed and swapped pages included), the figure R17's 20.00 GB is judged on; **RSS** = the JVM's peak resident size. GB = 2^30 bytes. Bar for the difference: 1e-06. Cells of the largest clique and of all cliques are those of the compiled junction tree. The footprint, RSS and seconds include the double-precision pass (R43), which runs in the same JVM after the float32 answer.

**Two forms, one verdict** (R45): each query is answered in the **direct form** (`-Dh9.hubcounts=false`), which is judged against the bar, and in the **hub form**, reported beside it as secondary, each in its own JVM. A hub-form row past the bar or that does not fit is a secondary finding, not a refutation, and is listed apart from the R23 rows.

| query | form | kind | largest clique, plain order (cells) | largest clique, kept (cells) | restarts run | hub counts in the SSBN | all cliques (cells) | footprint GB | RSS GB | seconds | difference | status |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| h9-3851096056:case-00:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096056:case-00:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.24 | 1 | 8.7e-08 | ok |
| h9-3851096056:case-00:1 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096056:case-00:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-3851096056:case-00:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.17 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096056:case-00:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096056:case-00:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 38 | 0.19 | 0.25 | 1 | 9.9e-09 | ok |
| h9-3851096056:case-00:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 232 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-3851096056:case-00:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 546 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096056:case-00:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 120 | 0.18 | 0.24 | 1 | 9.8e-08 | ok |
| h9-3851096056:case-01:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096056:case-01:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096056:case-01:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-3851096056:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-3851096056:case-01:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 464 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-3851096056:case-01:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 3 families | 884 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096056:case-01:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 114 | 0.18 | 0.25 | 1 | 4.5e-08 | ok |
| h9-3851096056:case-01:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-3851096056:case-01:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 198 | 0.19 | 0.23 | 1 | 8.4e-09 | ok |
| h9-3851096056:case-01:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 322 | 0.18 | 0.26 | 1 | 5.9e-08 | ok |
| h9-3851096056:case-02:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.17 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096056:case-02:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096056:case-02:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096056:case-02:1 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.25 | 1 | 3.8e-08 | ok |
| h9-3851096056:case-02:2 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096056:case-02:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096056:case-02:3 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 212 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096056:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 192 | 192 | 0 | 2 nodes, 2 families | 370 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-3851096056:case-02:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096056:case-02:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 102 | 0.18 | 0.23 | 1 | 1.7e-07 | ok |
| h9-3851096056:case-03:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096056:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096056:case-03:1 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-03:2 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096056:case-03:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096056:case-03:3 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,678 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096056:case-03:3 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 3 nodes, 3 families | 978 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-3851096056:case-03:4 | direct | descendant | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,542 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096056:case-03:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 650 | 0.18 | 0.24 | 1 | 8.0e-08 | ok |
| h9-3851096056:case-04:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096056:case-04:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.26 | 1 | 2.3e-08 | ok |
| h9-3851096056:case-04:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 182 | 0.18 | 0.26 | 1 | 6.9e-08 | ok |
| h9-3851096056:case-04:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 444 | 0.18 | 0.23 | 1 | 9.9e-09 | ok |
| h9-3851096056:case-04:2 | direct | hidden_cause, no other evidence | 256 | 256 | 0 | 0 nodes, 0 families | 590 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096056:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 384 | 384 | 0 | 3 nodes, 3 families | 1,170 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-3851096056:case-04:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096056:case-04:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 66 | 0.19 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096056:case-04:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 102 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096056:case-04:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 266 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096056:case-05:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 5.6e-08 | ok |
| h9-3851096056:case-05:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 5.6e-08 | ok |
| h9-3851096056:case-05:1 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.19 | 0.25 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-05:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096056:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 3 nodes, 3 families | 252 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096056:case-05:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.23 | 1 | 6.4e-08 | ok |
| h9-3851096056:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 232 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-3851096056:case-05:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096056:case-05:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 232 | 0.18 | 0.22 | 1 | 5.4e-08 | ok |
| h9-3851096056:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096056:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096056:case-06:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096056:case-06:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096056:case-06:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 142 | 0.19 | 0.24 | 1 | 8.0e-08 | ok |
| h9-3851096056:case-06:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 4 nodes, 3 families | 336 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096056:case-06:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.24 | 1 | 8.4e-09 | ok |
| h9-3851096056:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 3 nodes, 2 families | 254 | 0.18 | 0.23 | 1 | 6.7e-08 | ok |
| h9-3851096056:case-06:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 162 | 0.18 | 0.23 | 1 | 7.4e-09 | ok |
| h9-3851096056:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096056:case-07:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096056:case-07:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 174 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096056:case-07:1 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.19 | 0.25 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-07:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096056:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096056:case-07:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 134 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096056:case-07:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 118 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-3851096056:case-07:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 774 | 0.18 | 0.22 | 1 | 2.5e-08 | ok |
| h9-3851096056:case-07:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 530 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096056:case-08:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-3851096056:case-08:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096056:case-08:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.19 | 0.23 | 1 | 4.0e-08 | ok |
| h9-3851096056:case-08:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 94 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-3851096056:case-08:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096056:case-08:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096056:case-08:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.22 | 1 | 8.7e-09 | ok |
| h9-3851096056:case-08:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-3851096056:case-08:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 192 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096056:case-09:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096056:case-09:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096056:case-09:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 150 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096056:case-09:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 218 | 0.19 | 0.22 | 1 | 1.6e-08 | ok |
| h9-3851096056:case-09:2 | direct | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096056:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 96 | 96 | 0 | 3 nodes, 2 families | 306 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-3851096056:case-09:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096056:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096056:case-09:4 | direct | descendant | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 8.1e-09 | ok |
| h9-3851096056:case-09:4 | hub (secondary) | descendant | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 8.1e-09 | ok |
| h9-3851096057:case-00:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096057:case-00:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 136 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096057:case-00:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096057:case-00:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 136 | 0.18 | 0.24 | 1 | 1.0e-07 | ok |
| h9-3851096057:case-00:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,488 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096057:case-00:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 446 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-3851096057:case-00:3 | direct | hidden_cause, with evidence | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 35,428 | 0.18 | 0.23 | 1 | 8.9e-08 | ok |
| h9-3851096057:case-00:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 858 | 0.18 | 0.24 | 1 | 1.5e-07 | ok |
| h9-3851096057:case-00:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,320 | 0.18 | 0.25 | 1 | 7.8e-08 | ok |
| h9-3851096057:case-00:4 | hub (secondary) | descendant | 96 | 96 | 0 | 3 nodes, 2 families | 902 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-3851096057:case-01:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.5e-09 | ok |
| h9-3851096057:case-01:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.5e-09 | ok |
| h9-3851096057:case-01:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 134 | 0.18 | 0.24 | 1 | 7.2e-09 | ok |
| h9-3851096057:case-01:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 118 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-3851096057:case-01:2 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 242 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096057:case-01:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 186 | 0.18 | 0.25 | 1 | 5.8e-08 | ok |
| h9-3851096057:case-01:3 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 52,640 | 0.18 | 0.31 | 1 | 7.3e-08 | ok |
| h9-3851096057:case-01:3 | hub (secondary) | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 2 nodes, 2 families | 5,048 | 0.18 | 0.23 | 1 | 7.3e-08 | ok |
| h9-3851096057:case-01:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096057:case-01:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096057:case-02:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 60 | 0.18 | 0.25 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-02:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 904 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096057:case-02:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 4 nodes, 3 families | 648 | 0.18 | 0.26 | 1 | 7.7e-08 | ok |
| h9-3851096057:case-02:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096057:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096057:case-02:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-3851096057:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 3.7e-08 | ok |
| h9-3851096057:case-02:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096057:case-02:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096057:case-03:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 60 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-03:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 2,088 | 0.18 | 0.23 | 1 | 9.8e-08 | ok |
| h9-3851096057:case-03:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 678 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-3851096057:case-03:2 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 7,032 | 0.18 | 0.25 | 1 | 1.0e-07 | ok |
| h9-3851096057:case-03:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 734 | 0.18 | 0.25 | 1 | 4.7e-08 | ok |
| h9-3851096057:case-03:3 | direct | hidden_cause, with evidence | 65,536 | 65,536 | 0 | 0 nodes, 0 families | 231,548 | 0.18 | 0.33 | 1 | 7.3e-08 | ok |
| h9-3851096057:case-03:3 | hub (secondary) | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 4 nodes, 3 families | 5,616 | 0.19 | 0.24 | 1 | 7.0e-08 | ok |
| h9-3851096057:case-03:4 | direct | descendant | 65,536 | 65,536 | 0 | 0 nodes, 0 families | 229,996 | 0.18 | 0.32 | 1 | 5.3e-08 | ok |
| h9-3851096057:case-03:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 2 nodes, 2 families | 5,048 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-3851096057:case-04:0 | direct | all_causes | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,072 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-3851096057:case-04:0 | hub (secondary) | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 296 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096057:case-04:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,054 | 0.18 | 0.24 | 1 | 7.2e-09 | ok |
| h9-3851096057:case-04:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 278 | 0.18 | 0.25 | 1 | 1.2e-07 | ok |
| h9-3851096057:case-04:2 | direct | hidden_cause, with evidence | 4,194,304 | 524,288 | 2 | 0 nodes, 0 families | 834,784 | 0.18 | 0.35 | 1 | 3.0e-08 | ok |
| h9-3851096057:case-04:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 4 nodes, 3 families | 3,240 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-3851096057:case-04:3 | direct | hidden_cause, with evidence | 4,194,304 | 524,288 | 2 | 0 nodes, 0 families | 834,784 | 0.18 | 0.33 | 1 | 3.8e-08 | ok |
| h9-3851096057:case-04:3 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 4 nodes, 3 families | 3,240 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-3851096057:case-04:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096057:case-04:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 84 | 0.19 | 0.25 | 1 | 6.5e-08 | ok |
| h9-3851096057:case-05:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096057:case-05:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 90 | 0.18 | 0.23 | 1 | 5.7e-07 | ok |
| h9-3851096057:case-05:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,320 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-3851096057:case-05:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 902 | 0.19 | 0.24 | 1 | 3.5e-07 | ok |
| h9-3851096057:case-05:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096057:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096057:case-05:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,320 | 0.18 | 0.24 | 1 | 8.8e-08 | ok |
| h9-3851096057:case-05:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 902 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096057:case-05:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,320 | 0.17 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096057:case-05:4 | hub (secondary) | descendant | 96 | 96 | 0 | 3 nodes, 2 families | 902 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096057:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096057:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-3851096057:case-06:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-3851096057:case-06:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 1.0e-07 | ok |
| h9-3851096057:case-06:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.9e-10 | ok |
| h9-3851096057:case-06:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 84 | 0.18 | 0.24 | 1 | 1.9e-10 | ok |
| h9-3851096057:case-06:3 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 7,032 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-3851096057:case-06:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 734 | 0.18 | 0.23 | 1 | 1.7e-07 | ok |
| h9-3851096057:case-06:4 | direct | descendant | 65,536 | 65,536 | 0 | 0 nodes, 0 families | 229,996 | 0.18 | 0.32 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-06:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 2 nodes, 2 families | 5,048 | 0.18 | 0.23 | 1 | 7.5e-09 | ok |
| h9-3851096057:case-07:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.33 | 1 | 2.0e-08 | ok |
| h9-3851096057:case-07:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.27 | 1 | 1.9e-07 | ok |
| h9-3851096057:case-07:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096057:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096057:case-07:2 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 3,232 | 0.19 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096057:case-07:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 4 nodes, 3 families | 648 | 0.18 | 0.25 | 1 | 2.3e-07 | ok |
| h9-3851096057:case-07:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096057:case-07:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.26 | 1 | 6.1e-08 | ok |
| h9-3851096057:case-07:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 728 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-3851096057:case-07:4 | hub (secondary) | descendant | 24 | 24 | 0 | 3 nodes, 2 families | 240 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096057:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096057:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096057:case-08:1 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 8,568 | 0.18 | 0.24 | 1 | 8.1e-08 | ok |
| h9-3851096057:case-08:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 926 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096057:case-08:2 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 536,700 | 0.18 | 0.25 | 1 | 2.7e-07 | ok |
| h9-3851096057:case-08:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 1,586 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096057:case-08:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.19 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096057:case-08:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 6.1e-08 | ok |
| h9-3851096057:case-08:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 1,584 | 0.18 | 0.25 | 1 | 5.8e-08 | ok |
| h9-3851096057:case-08:4 | hub (secondary) | descendant | 96 | 96 | 0 | 3 nodes, 2 families | 526 | 0.18 | 0.25 | 1 | 2.0e-07 | ok |
| h9-3851096057:case-09:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-09:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 60 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096057:case-09:1 | direct | hidden_cause, with evidence | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 43,544 | 0.18 | 0.22 | 1 | 3.6e-08 | ok |
| h9-3851096057:case-09:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,310 | 0.18 | 0.24 | 1 | 1.6e-07 | ok |
| h9-3851096057:case-09:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096057:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096057:case-09:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.25 | 1 | 8.2e-09 | ok |
| h9-3851096057:case-09:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 92 | 0.18 | 0.25 | 1 | 8.2e-09 | ok |
| h9-3851096057:case-09:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-3851096057:case-09:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 120 | 0.18 | 0.22 | 1 | 2.9e-08 | ok |
| h9-3851096058:case-00:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096058:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 1.5e-08 | ok |
| h9-3851096058:case-00:1 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 5.9e-08 | ok |
| h9-3851096058:case-00:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 40 | 0.18 | 0.25 | 1 | 9.0e-08 | ok |
| h9-3851096058:case-00:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 102 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-00:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 152 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-00:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,054 | 0.18 | 0.23 | 1 | 4.8e-08 | ok |
| h9-3851096058:case-00:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 148 | 0.18 | 0.23 | 1 | 4.8e-08 | ok |
| h9-3851096058:case-00:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096058:case-00:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-3851096058:case-01:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096058:case-01:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096058:case-01:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-3851096058:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096058:case-01:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 582 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-01:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 380 | 0.18 | 0.23 | 1 | 4.5e-08 | ok |
| h9-3851096058:case-01:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 5.4e-08 | ok |
| h9-3851096058:case-01:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 40 | 0.18 | 0.23 | 1 | 5.4e-08 | ok |
| h9-3851096058:case-02:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-3851096058:case-02:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096058:case-02:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-02:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 54 | 0.17 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096058:case-02:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 152 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096058:case-02:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-02:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 5.7e-09 | ok |
| h9-3851096058:case-02:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 40 | 0.18 | 0.23 | 1 | 5.7e-09 | ok |
| h9-3851096058:case-03:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-03:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-03:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-03:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 94 | 0.19 | 0.24 | 1 | 8.7e-09 | ok |
| h9-3851096058:case-03:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 126 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096058:case-03:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 94 | 0.18 | 0.25 | 1 | 8.7e-09 | ok |
| h9-3851096058:case-03:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 126 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-3851096058:case-03:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.22 | 1 | 5.0e-08 | ok |
| h9-3851096058:case-03:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 92 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096058:case-04:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 92 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-04:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 582 | 0.19 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096058:case-04:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 288 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096058:case-04:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-04:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 694 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-04:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 288 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096058:case-04:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096058:case-04:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.19 | 0.23 | 1 | 3.8e-08 | ok |
| h9-3851096058:case-05:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 134 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-05:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.19 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-05:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096058:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 2 nodes, 2 families | 56 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096058:case-05:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096058:case-05:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 92 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-3851096058:case-05:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096058:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096058:case-05:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 4.4e-08 | ok |
| h9-3851096058:case-05:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.26 | 1 | 4.4e-08 | ok |
| h9-3851096058:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096058:case-06:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096058:case-06:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-06:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-3851096058:case-06:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 92 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-3851096058:case-06:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-3851096058:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 2 nodes, 2 families | 46 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-3851096058:case-06:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 486 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096058:case-06:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 424 | 0.18 | 0.24 | 1 | 5.7e-08 | ok |
| h9-3851096058:case-07:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-07:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-07:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-07:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-07:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-07:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096058:case-07:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 98 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096058:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 9.8e-09 | ok |
| h9-3851096058:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 9.8e-09 | ok |
| h9-3851096058:case-08:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-08:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.26 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-08:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 390 | 0.19 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096058:case-08:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 276 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-3851096058:case-08:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,198 | 0.19 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096058:case-08:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 252 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096058:case-09:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 1.0e-08 | ok |
| h9-3851096058:case-09:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-3851096058:case-09:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,054 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096058:case-09:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 148 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-3851096058:case-09:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-3851096058:case-09:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096058:case-09:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 2 families | 56 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096058:case-09:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.23 | 1 | 6.8e-08 | ok |
| h9-3851096058:case-09:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 304 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096059:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 1.6e-09 | ok |
| h9-3851096059:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096059:case-00:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 158 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096059:case-00:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 2 nodes, 2 families | 320 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096059:case-00:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 112 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096059:case-00:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 200 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096059:case-00:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,712 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096059:case-00:3 | hub (secondary) | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 1 nodes, 1 families | 2,714 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096059:case-00:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 112 | 0.19 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096059:case-00:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 114 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096059:case-01:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096059:case-01:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096059:case-01:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096059:case-01:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096059:case-01:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.25 | 1 | 1.3e-07 | ok |
| h9-3851096059:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.19 | 0.25 | 1 | 1.3e-07 | ok |
| h9-3851096059:case-01:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 176 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096059:case-01:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 102 | 0.18 | 0.23 | 1 | 5.8e-08 | ok |
| h9-3851096059:case-01:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 320 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-3851096059:case-01:4 | hub (secondary) | descendant | 64 | 64 | 0 | 2 nodes, 2 families | 334 | 0.19 | 0.25 | 1 | 4.6e-08 | ok |
| h9-3851096059:case-02:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-3851096059:case-02:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.19 | 0.23 | 1 | 2.8e-08 | ok |
| h9-3851096059:case-02:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 408 | 0.18 | 0.23 | 1 | 8.8e-08 | ok |
| h9-3851096059:case-02:1 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 2,080 | 0.18 | 0.23 | 1 | 8.8e-08 | ok |
| h9-3851096059:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096059:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-3851096059:case-02:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096059:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 100 | 0.19 | 0.25 | 1 | 4.4e-08 | ok |
| h9-3851096059:case-02:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096059:case-02:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096059:case-03:0 | direct | all_causes | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096059:case-03:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 1 nodes, 3 families | 382 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096059:case-03:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 240 | 0.19 | 0.26 | 1 | 1.6e-07 | ok |
| h9-3851096059:case-03:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.22 | 1 | 1.4e-07 | ok |
| h9-3851096059:case-03:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.22 | 1 | 1.5e-08 | ok |
| h9-3851096059:case-03:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096059:case-03:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.25 | 1 | 1.5e-07 | ok |
| h9-3851096059:case-03:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 238 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-3851096059:case-03:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 240 | 0.18 | 0.25 | 1 | 3.0e-07 | ok |
| h9-3851096059:case-03:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.23 | 1 | 1.8e-07 | ok |
| h9-3851096059:case-04:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096059:case-04:0 | hub (secondary) | all_causes | 384 | 384 | 0 | 1 nodes, 1 families | 592 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096059:case-04:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.25 | 1 | 4.9e-08 | ok |
| h9-3851096059:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-3851096059:case-04:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 176 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-3851096059:case-04:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 102 | 0.18 | 0.25 | 1 | 8.1e-08 | ok |
| h9-3851096059:case-04:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 240 | 0.19 | 0.23 | 1 | 4.0e-08 | ok |
| h9-3851096059:case-04:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-3851096059:case-04:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 120 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096059:case-04:4 | hub (secondary) | descendant | 128 | 128 | 0 | 1 nodes, 1 families | 496 | 0.18 | 0.23 | 1 | 7.2e-08 | ok |
| h9-3851096059:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-3851096059:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096059:case-05:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 122 | 0.18 | 0.24 | 1 | 5.9e-08 | ok |
| h9-3851096059:case-05:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 2 families | 208 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096059:case-05:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 240 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096059:case-05:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.23 | 1 | 1.0e-07 | ok |
| h9-3851096059:case-05:3 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 7.9e-09 | ok |
| h9-3851096059:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 2 nodes, 2 families | 242 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-3851096059:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 144 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-3851096059:case-05:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 146 | 0.18 | 0.25 | 1 | 6.5e-08 | ok |
| h9-3851096059:case-06:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096059:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 2 families | 110 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096059:case-06:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 584 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096059:case-06:1 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 2 nodes, 2 families | 2,182 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-3851096059:case-06:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 250 | 0.18 | 0.25 | 1 | 1.8e-07 | ok |
| h9-3851096059:case-06:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 2 families | 260 | 0.19 | 0.25 | 1 | 1.2e-07 | ok |
| h9-3851096059:case-06:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 208 | 0.18 | 0.25 | 1 | 4.4e-08 | ok |
| h9-3851096059:case-06:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096059:case-06:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 960 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-3851096059:case-06:4 | hub (secondary) | descendant | 512 | 512 | 0 | 2 nodes, 2 families | 1,358 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-3851096059:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096059:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 2 families | 66 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096059:case-07:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 272 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096059:case-07:1 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 2 nodes, 2 families | 900 | 0.18 | 0.24 | 1 | 9.1e-08 | ok |
| h9-3851096059:case-07:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 288 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096059:case-07:2 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 2 nodes, 2 families | 538 | 0.18 | 0.22 | 1 | 4.2e-08 | ok |
| h9-3851096059:case-07:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096059:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-3851096059:case-07:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 112 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-3851096059:case-07:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 114 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096059:case-08:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.26 | 1 | 8.4e-08 | ok |
| h9-3851096059:case-08:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 2 families | 82 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096059:case-08:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 5.1e-08 | ok |
| h9-3851096059:case-08:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 2 families | 298 | 0.18 | 0.25 | 1 | 6.8e-08 | ok |
| h9-3851096059:case-08:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,152 | 0.18 | 0.24 | 1 | 7.9e-08 | ok |
| h9-3851096059:case-08:2 | hub (secondary) | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 1 nodes, 1 families | 2,154 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096059:case-08:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-3851096059:case-08:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096059:case-08:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 120 | 0.18 | 0.22 | 1 | 1.6e-08 | ok |
| h9-3851096059:case-08:4 | hub (secondary) | descendant | 128 | 128 | 0 | 1 nodes, 1 families | 496 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096059:case-09:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096059:case-09:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 144 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-3851096059:case-09:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 208 | 0.18 | 0.25 | 1 | 4.4e-08 | ok |
| h9-3851096059:case-09:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096059:case-09:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 248 | 0.18 | 0.24 | 1 | 8.3e-09 | ok |
| h9-3851096059:case-09:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 2 families | 318 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096059:case-09:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 272 | 0.18 | 0.24 | 1 | 9.3e-08 | ok |
| h9-3851096059:case-09:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 2 nodes, 2 families | 222 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096059:case-09:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 208 | 0.18 | 0.25 | 1 | 8.4e-08 | ok |
| h9-3851096059:case-09:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096060:case-00:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-00:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-00:1 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 84 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096060:case-00:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 108 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096060:case-00:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 74 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096060:case-00:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 1 families | 100 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096060:case-00:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096060:case-00:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096060:case-00:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 116 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-3851096060:case-00:4 | hub (secondary) | descendant | 16 | 16 | 0 | 2 nodes, 1 families | 148 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-3851096060:case-01:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 102 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096060:case-01:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 102 | 0.18 | 0.23 | 1 | 7.2e-08 | ok |
| h9-3851096060:case-01:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.19 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096060:case-01:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-3851096060:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-01:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096060:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096060:case-01:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096060:case-01:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096060:case-02:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 5.4e-08 | ok |
| h9-3851096060:case-02:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 52 | 0.18 | 0.25 | 1 | 6.5e-08 | ok |
| h9-3851096060:case-02:1 | direct | hidden_cause, with evidence | 6 | 6 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 2.3e-09 | ok |
| h9-3851096060:case-02:1 | hub (secondary) | hidden_cause, with evidence | 6 | 6 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 2.3e-09 | ok |
| h9-3851096060:case-02:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096060:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-3851096060:case-02:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096060:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096060:case-02:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096060:case-02:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-3851096060:case-03:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096060:case-03:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096060:case-03:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-03:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 138 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-3851096060:case-03:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 216 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-3851096060:case-03:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-03:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-03:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-04:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 124 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096060:case-04:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 112 | 0.18 | 0.23 | 1 | 1.2e-07 | ok |
| h9-3851096060:case-04:1 | direct | hidden_cause, with evidence | 108 | 108 | 0 | 0 nodes, 0 families | 388 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-3851096060:case-04:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 368 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096060:case-04:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096060:case-04:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096060:case-04:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.25 | 1 | 5.0e-08 | ok |
| h9-3851096060:case-04:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 158 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-3851096060:case-04:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-3851096060:case-04:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-3851096060:case-05:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 52 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-3851096060:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 76 | 0.18 | 0.23 | 1 | 7.9e-08 | ok |
| h9-3851096060:case-05:1 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.26 | 1 | 5.5e-08 | ok |
| h9-3851096060:case-05:1 | hub (secondary) | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.26 | 1 | 5.5e-08 | ok |
| h9-3851096060:case-05:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096060:case-05:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 1 families | 136 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-3851096060:case-05:3 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096060:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 1 families | 122 | 0.19 | 0.24 | 1 | 7.2e-08 | ok |
| h9-3851096060:case-05:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096060:case-05:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096060:case-06:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-06:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-06:1 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096060:case-06:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 96 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096060:case-06:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-06:3 | direct | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-3851096060:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 1 families | 158 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-3851096060:case-06:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 276 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-3851096060:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 224 | 0.18 | 0.24 | 1 | 6.5e-08 | ok |
| h9-3851096060:case-07:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-07:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-07:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096060:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096060:case-07:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 268 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096060:case-07:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 222 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096060:case-07:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 178 | 0.19 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096060:case-07:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 146 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-3851096060:case-08:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 52 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-3851096060:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 76 | 0.18 | 0.25 | 1 | 7.9e-08 | ok |
| h9-3851096060:case-08:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 100 | 0.18 | 0.24 | 1 | 6.7e-09 | ok |
| h9-3851096060:case-08:1 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 1 families | 132 | 0.18 | 0.24 | 1 | 8.2e-09 | ok |
| h9-3851096060:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-08:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-08:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 70 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096060:case-08:4 | hub (secondary) | descendant | 16 | 16 | 0 | 2 nodes, 1 families | 96 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096060:case-09:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 52 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-3851096060:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 76 | 0.18 | 0.23 | 1 | 7.9e-08 | ok |
| h9-3851096060:case-09:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.4e-08 | ok |
| h9-3851096060:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096060:case-09:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096060:case-09:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 196 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096060:case-09:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 1 families | 300 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096060:case-09:4 | direct | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 156 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096060:case-09:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 236 | 0.18 | 0.23 | 1 | 7.2e-08 | ok |
| h9-3851096061:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 7.5e-08 | ok |
| h9-3851096061:case-00:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096061:case-00:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 84 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096061:case-00:1 | hub (secondary) | hidden_cause, with evidence | 54 | 54 | 0 | 1 nodes, 1 families | 160 | 0.18 | 0.24 | 1 | 8.3e-08 | ok |
| h9-3851096061:case-00:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 6.7e-08 | ok |
| h9-3851096061:case-00:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 158 | 0.18 | 0.25 | 1 | 3.1e-07 | ok |
| h9-3851096061:case-00:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096061:case-00:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.24 | 1 | 1.9e-07 | ok |
| h9-3851096061:case-00:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-3851096061:case-00:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 2 families | 106 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096061:case-01:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096061:case-01:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-3851096061:case-01:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096061:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.26 | 1 | 3.2e-08 | ok |
| h9-3851096061:case-01:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-3851096061:case-01:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.26 | 1 | 2.2e-08 | ok |
| h9-3851096061:case-01:3 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 264 | 0.18 | 0.26 | 1 | 2.4e-08 | ok |
| h9-3851096061:case-01:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-3851096061:case-01:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.0e-09 | ok |
| h9-3851096061:case-01:4 | hub (secondary) | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 2.0e-09 | ok |
| h9-3851096061:case-02:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096061:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 2 families | 162 | 0.19 | 0.24 | 1 | 7.7e-08 | ok |
| h9-3851096061:case-02:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-02:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 7.9e-09 | ok |
| h9-3851096061:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 7.9e-09 | ok |
| h9-3851096061:case-02:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 228 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096061:case-02:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 154 | 0.18 | 0.24 | 1 | 9.2e-09 | ok |
| h9-3851096061:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 6.1e-09 | ok |
| h9-3851096061:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 6.1e-09 | ok |
| h9-3851096061:case-03:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-03:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-03:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-03:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096061:case-03:4 | hub (secondary) | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 4.3e-08 | ok |
| h9-3851096061:case-04:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 6.1e-09 | ok |
| h9-3851096061:case-04:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 6.1e-09 | ok |
| h9-3851096061:case-04:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 206 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096061:case-04:1 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 2 nodes, 1 families | 838 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096061:case-04:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-3851096061:case-04:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 132 | 0.18 | 0.24 | 1 | 7.0e-08 | ok |
| h9-3851096061:case-04:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-04:4 | direct | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 262 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096061:case-04:4 | hub (secondary) | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 262 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-3851096061:case-05:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096061:case-05:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 2 families | 162 | 0.19 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096061:case-05:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.26 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-05:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-05:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 8.6e-08 | ok |
| h9-3851096061:case-05:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 114 | 0.18 | 0.25 | 1 | 8.6e-08 | ok |
| h9-3851096061:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 84 | 0.17 | 0.23 | 1 | 5.7e-08 | ok |
| h9-3851096061:case-05:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.25 | 1 | 5.7e-08 | ok |
| h9-3851096061:case-06:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 148 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096061:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.26 | 1 | 2.2e-08 | ok |
| h9-3851096061:case-06:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-06:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096061:case-06:2 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 1 nodes, 1 families | 80 | 0.19 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096061:case-06:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.23 | 1 | 6.4e-08 | ok |
| h9-3851096061:case-06:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 114 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096061:case-06:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096061:case-06:4 | hub (secondary) | descendant | 18 | 18 | 0 | 2 nodes, 1 families | 118 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096061:case-07:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-3851096061:case-07:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-3851096061:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 7.9e-09 | ok |
| h9-3851096061:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 7.9e-09 | ok |
| h9-3851096061:case-07:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 1 | 5.9e-09 | ok |
| h9-3851096061:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 122 | 0.19 | 0.23 | 1 | 2.1e-07 | ok |
| h9-3851096061:case-07:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-07:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.0e-09 | ok |
| h9-3851096061:case-07:4 | hub (secondary) | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.0e-09 | ok |
| h9-3851096061:case-08:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096061:case-08:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.19 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096061:case-08:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 28 | 0.17 | 0.23 | 1 | 3.3e-09 | ok |
| h9-3851096061:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.25 | 1 | 9.1e-08 | ok |
| h9-3851096061:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 7.9e-09 | ok |
| h9-3851096061:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 7.9e-09 | ok |
| h9-3851096061:case-08:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096061:case-08:3 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.19 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096061:case-08:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.26 | 1 | 2.1e-08 | ok |
| h9-3851096061:case-08:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 150 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096061:case-09:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096061:case-09:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 1 nodes, 2 families | 112 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-3851096061:case-09:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.19 | 0.26 | 1 | 1.7e-08 | ok |
| h9-3851096061:case-09:1 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 1 nodes, 2 families | 90 | 0.18 | 0.23 | 1 | 7.7e-08 | ok |
| h9-3851096061:case-09:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096061:case-09:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096061:case-09:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096061:case-09:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 8.5e-08 | ok |
| h9-3851096062:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-00:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.25 | 1 | 9.2e-08 | ok |
| h9-3851096062:case-00:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 100 | 0.19 | 0.26 | 1 | 2.7e-08 | ok |
| h9-3851096062:case-00:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-3851096062:case-00:2 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 2 families | 814 | 0.18 | 0.23 | 1 | 5.9e-08 | ok |
| h9-3851096062:case-00:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 538 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096062:case-00:3 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 2 nodes, 2 families | 846 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096062:case-00:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096062:case-00:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 204 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096062:case-01:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-01:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096062:case-01:1 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 5,972 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096062:case-01:1 | hub (secondary) | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 1 nodes, 1 families | 6,548 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096062:case-01:2 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 6,408 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096062:case-01:2 | hub (secondary) | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 2 nodes, 2 families | 7,342 | 0.19 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096062:case-01:3 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,872 | 0.19 | 0.26 | 1 | 2.6e-08 | ok |
| h9-3851096062:case-01:3 | hub (secondary) | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,872 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-3851096062:case-01:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 9,104 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096062:case-01:4 | hub (secondary) | descendant | 4,374 | 4,374 | 0 | 1 nodes, 1 families | 11,552 | 0.18 | 0.23 | 1 | 1.4e-07 | ok |
| h9-3851096062:case-02:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096062:case-02:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.26 | 1 | 2.1e-08 | ok |
| h9-3851096062:case-02:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.21 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-02:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096062:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 5.8e-08 | ok |
| h9-3851096062:case-02:3 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096062:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.22 | 1 | 2.6e-08 | ok |
| h9-3851096062:case-02:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.20 | 1 | 7.2e-10 | ok |
| h9-3851096062:case-02:4 | hub (secondary) | descendant | 12 | 12 | 0 | 2 nodes, 2 families | 94 | 0.18 | 0.23 | 1 | 7.2e-10 | ok |
| h9-3851096062:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.19 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-03:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-03:2 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.19 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096062:case-03:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 2 families | 66 | 0.19 | 0.23 | 1 | 3.3e-08 | ok |
| h9-3851096062:case-03:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 138 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096062:case-03:3 | hub (secondary) | hidden_cause, with evidence | 54 | 54 | 0 | 2 nodes, 2 families | 240 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-3851096062:case-03:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 320 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-03:4 | hub (secondary) | descendant | 48 | 48 | 0 | 4 nodes, 2 families | 308 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096062:case-04:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-04:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-04:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.22 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-04:2 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-04:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-3851096062:case-04:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 2 families | 66 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-3851096062:case-04:4 | direct | descendant | 972 | 972 | 0 | 0 nodes, 0 families | 1,786 | 0.18 | 0.23 | 1 | 6.8e-08 | ok |
| h9-3851096062:case-04:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 620 | 0.19 | 0.25 | 1 | 6.8e-08 | ok |
| h9-3851096062:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096062:case-05:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 48 | 0.19 | 0.24 | 1 | 1.5e-07 | ok |
| h9-3851096062:case-05:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 106 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096062:case-05:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 124 | 0.18 | 0.25 | 1 | 8.5e-08 | ok |
| h9-3851096062:case-05:2 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 972 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096062:case-05:2 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 2 families | 1,358 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096062:case-05:3 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-05:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096062:case-05:4 | hub (secondary) | descendant | 18 | 18 | 0 | 2 nodes, 2 families | 106 | 0.19 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096062:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-3851096062:case-06:1 | direct | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 3,432 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-3851096062:case-06:1 | hub (secondary) | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 5 nodes, 3 families | 5,062 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096062:case-06:2 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-06:3 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096062:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096062:case-06:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 214 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096062:case-06:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 296 | 0.19 | 0.25 | 1 | 4.5e-08 | ok |
| h9-3851096062:case-07:0 | direct | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 170 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096062:case-07:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.19 | 0.25 | 1 | 4.0e-08 | ok |
| h9-3851096062:case-07:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-07:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096062:case-07:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 48 | 0.19 | 0.24 | 1 | 8.5e-08 | ok |
| h9-3851096062:case-07:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096062:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096062:case-07:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 14,720 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096062:case-07:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 1 nodes, 1 families | 15,296 | 0.18 | 0.24 | 1 | 8.2e-08 | ok |
| h9-3851096062:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096062:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096062:case-08:1 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 842 | 0.18 | 0.24 | 1 | 3.5e-09 | ok |
| h9-3851096062:case-08:1 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 1 nodes, 1 families | 2,318 | 0.18 | 0.25 | 1 | 5.6e-08 | ok |
| h9-3851096062:case-08:2 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-08:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096062:case-08:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 238 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-3851096062:case-08:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 102 | 0.18 | 0.23 | 1 | 5.2e-08 | ok |
| h9-3851096062:case-08:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 238 | 0.18 | 0.23 | 1 | 6.7e-08 | ok |
| h9-3851096062:case-09:0 | direct | all_causes | 486 | 486 | 0 | 0 nodes, 0 families | 494 | 0.18 | 0.24 | 1 | 7.2e-09 | ok |
| h9-3851096062:case-09:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 140 | 0.18 | 0.23 | 1 | 7.2e-09 | ok |
| h9-3851096062:case-09:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096062:case-09:2 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,566 | 0.18 | 0.24 | 1 | 6.5e-08 | ok |
| h9-3851096062:case-09:2 | hub (secondary) | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 2 nodes, 2 families | 4,668 | 0.18 | 0.24 | 1 | 6.0e-09 | ok |
| h9-3851096062:case-09:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.25 | 1 | 5.0e-08 | ok |
| h9-3851096062:case-09:3 | hub (secondary) | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 2 nodes, 2 families | 4,668 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-3851096062:case-09:4 | direct | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 1,480 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-3851096062:case-09:4 | hub (secondary) | descendant | 192 | 192 | 0 | 2 nodes, 2 families | 622 | 0.18 | 0.25 | 1 | 7.6e-07 | ok |
| h9-3851096063:case-00:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096063:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096063:case-00:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 212 | 0.18 | 0.23 | 1 | 7.8e-09 | ok |
| h9-3851096063:case-00:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 508 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096063:case-00:2 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,078 | 1.10 | 1.12 | 1 | 1.6e-08 | ok |
| h9-3851096063:case-00:2 | hub (secondary) | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,078 | 0.66 | 0.68 | 1 | 1.6e-08 | ok |
| h9-3851096063:case-00:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096063:case-00:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 758 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096063:case-00:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.24 | 1 | 5.2e-09 | ok |
| h9-3851096063:case-00:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 5.2e-09 | ok |
| h9-3851096063:case-01:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096063:case-01:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 96 | 0.17 | 0.26 | 1 | 6.1e-08 | ok |
| h9-3851096063:case-01:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 46 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096063:case-01:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 1 families | 3,966 | 0.19 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096063:case-01:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 208 | 0.19 | 0.23 | 1 | 3.5e-08 | ok |
| h9-3851096063:case-01:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 824 | 0.18 | 0.26 | 1 | 5.1e-08 | ok |
| h9-3851096063:case-01:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 512 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096063:case-01:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 2 nodes, 1 families | 1,296 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096063:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.25 | 1 | 1.0e-08 | ok |
| h9-3851096063:case-01:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 212 | 0.18 | 0.25 | 1 | 7.0e-08 | ok |
| h9-3851096063:case-02:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096063:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096063:case-02:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 420 | 0.19 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096063:case-02:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 420 | 0.19 | 0.26 | 1 | 2.5e-08 | ok |
| h9-3851096063:case-02:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 6.0e-08 | ok |
| h9-3851096063:case-02:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.26 | 1 | 6.0e-08 | ok |
| h9-3851096063:case-02:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096063:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096063:case-02:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-3851096063:case-02:4 | hub (secondary) | descendant | 64 | 64 | 0 | 1 nodes, 1 families | 280 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-3851096063:case-03:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096063:case-03:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 98 | 0.18 | 0.25 | 1 | 1.4e-07 | ok |
| h9-3851096063:case-03:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 124 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096063:case-03:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 300 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096063:case-03:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 156 | 0.18 | 0.24 | 1 | 2.4e-10 | ok |
| h9-3851096063:case-03:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 332 | 0.18 | 0.23 | 1 | 5.9e-08 | ok |
| h9-3851096063:case-03:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-3851096063:case-03:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-3851096063:case-03:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-3851096063:case-03:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-3851096063:case-04:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 6.3e-09 | ok |
| h9-3851096063:case-04:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 64 | 0.18 | 0.24 | 1 | 6.3e-09 | ok |
| h9-3851096063:case-04:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 84 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-3851096063:case-04:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 296 | 0.19 | 0.25 | 1 | 5.7e-08 | ok |
| h9-3851096063:case-04:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-04:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 6.1e-08 | ok |
| h9-3851096063:case-04:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 180 | 0.18 | 0.25 | 1 | 5.8e-08 | ok |
| h9-3851096063:case-04:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096063:case-04:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096063:case-05:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096063:case-05:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 124 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096063:case-05:1 | direct | hidden_cause, with evidence | 6 | 6 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096063:case-05:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 2 nodes, 2 families | 366 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096063:case-05:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 368 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096063:case-05:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096063:case-05:3 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096063:case-05:3 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.34 | 1 | 4.4e-08 | ok |
| h9-3851096063:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.23 | 1 | 4.7e-08 | ok |
| h9-3851096063:case-05:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 4.7e-08 | ok |
| h9-3851096063:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096063:case-06:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 152 | 0.18 | 0.22 | 1 | 3.0e-08 | ok |
| h9-3851096063:case-06:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 518 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096063:case-06:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 1,430 | 0.19 | 0.26 | 1 | 4.2e-08 | ok |
| h9-3851096063:case-06:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.25 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-06:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-06:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 196 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096063:case-06:4 | hub (secondary) | descendant | 192 | 192 | 0 | 3 nodes, 1 families | 540 | 0.18 | 0.24 | 1 | 3.1e-07 | ok |
| h9-3851096063:case-07:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096063:case-07:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 280 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-3851096063:case-07:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096063:case-07:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 208 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-3851096063:case-07:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 944 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096063:case-07:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 1 families | 2,920 | 0.17 | 0.23 | 1 | 6.5e-08 | ok |
| h9-3851096063:case-07:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 276 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096063:case-07:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 736 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096063:case-07:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096063:case-07:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-3851096063:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-3851096063:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096063:case-08:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-3851096063:case-08:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.8e-08 | ok |
| h9-3851096063:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096063:case-08:3 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 2,542 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-3851096063:case-08:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 1 families | 4,910 | 0.18 | 0.26 | 1 | 5.3e-08 | ok |
| h9-3851096063:case-08:4 | direct | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 108 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096063:case-08:4 | hub (secondary) | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 108 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096063:case-09:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096063:case-09:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096063:case-09:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 134 | 0.18 | 0.25 | 1 | 4.4e-08 | ok |
| h9-3851096063:case-09:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 134 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096063:case-09:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.25 | 1 | 6.1e-08 | ok |
| h9-3851096063:case-09:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 212 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096063:case-09:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 268 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-3851096063:case-09:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 684 | 0.18 | 0.24 | 1 | 5.9e-08 | ok |
| h9-3851096063:case-09:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096063:case-09:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096064:case-00:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-00:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-00:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 5.6e-08 | ok |
| h9-3851096064:case-00:1 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 5.6e-08 | ok |
| h9-3851096064:case-00:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-00:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-00:3 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.26 | 1 | 1.2e-08 | ok |
| h9-3851096064:case-00:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 202 | 0.18 | 0.24 | 1 | 1.0e-07 | ok |
| h9-3851096064:case-00:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-3851096064:case-00:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-3851096064:case-01:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 7.8e-09 | ok |
| h9-3851096064:case-01:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 7.8e-09 | ok |
| h9-3851096064:case-01:1 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096064:case-01:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096064:case-01:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.26 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-01:3 | direct | hidden_cause, no other evidence | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096064:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096064:case-01:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-01:4 | hub (secondary) | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.26 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-02:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096064:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 40 | 0.19 | 0.23 | 1 | 4.3e-08 | ok |
| h9-3851096064:case-02:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096064:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096064:case-02:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096064:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.19 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096064:case-02:3 | direct | hidden_cause, with evidence | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 6.0e-09 | ok |
| h9-3851096064:case-02:3 | hub (secondary) | hidden_cause, with evidence | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 6.0e-09 | ok |
| h9-3851096064:case-02:4 | direct | descendant | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-02:4 | hub (secondary) | descendant | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-03:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096064:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096064:case-03:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 1.6e-08 | ok |
| h9-3851096064:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.25 | 1 | 4.4e-08 | ok |
| h9-3851096064:case-03:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 3,256 | 0.18 | 0.23 | 1 | 8.3e-08 | ok |
| h9-3851096064:case-03:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 750 | 0.18 | 0.24 | 1 | 8.3e-08 | ok |
| h9-3851096064:case-03:3 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096064:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 84 | 0.19 | 0.24 | 1 | 6.1e-08 | ok |
| h9-3851096064:case-03:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-03:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-04:0 | direct | all_causes | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-04:0 | hub (secondary) | all_causes | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-04:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-04:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 3,256 | 0.18 | 0.24 | 1 | 6.7e-09 | ok |
| h9-3851096064:case-04:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 750 | 0.18 | 0.25 | 1 | 5.3e-08 | ok |
| h9-3851096064:case-04:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096064:case-04:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-3851096064:case-04:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 3,256 | 0.18 | 0.23 | 1 | 6.8e-08 | ok |
| h9-3851096064:case-04:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 750 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-3851096064:case-05:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096064:case-05:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096064:case-05:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-05:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-05:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-05:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096064:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096064:case-05:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-05:4 | hub (secondary) | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-06:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-06:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-06:1 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096064:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096064:case-06:2 | direct | hidden_cause, with evidence | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 2.5e-09 | ok |
| h9-3851096064:case-06:2 | hub (secondary) | hidden_cause, with evidence | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 2.5e-09 | ok |
| h9-3851096064:case-06:3 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,640 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096064:case-06:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 750 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096064:case-06:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096064:case-06:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096064:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096064:case-07:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096064:case-07:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096064:case-07:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096064:case-07:2 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096064:case-07:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 202 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096064:case-07:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096064:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096064:case-07:4 | direct | descendant | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-07:4 | hub (secondary) | descendant | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096064:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096064:case-08:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096064:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096064:case-08:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 3.8e-08 | ok |
| h9-3851096064:case-08:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-3851096064:case-08:3 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096064:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 84 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-3851096064:case-08:4 | direct | descendant | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-3851096064:case-08:4 | hub (secondary) | descendant | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096064:case-09:0 | direct | all_causes | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-09:0 | hub (secondary) | all_causes | 27 | 27 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-09:1 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 56 | 0.19 | 0.23 | 1 | 7.0e-08 | ok |
| h9-3851096064:case-09:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 202 | 0.18 | 0.23 | 1 | 7.0e-08 | ok |
| h9-3851096064:case-09:2 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096064:case-09:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 202 | 0.18 | 0.23 | 1 | 9.2e-09 | ok |
| h9-3851096064:case-09:3 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.21 | 1 | 6.9e-08 | ok |
| h9-3851096064:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.19 | 0.25 | 1 | 6.9e-08 | ok |
| h9-3851096064:case-09:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096064:case-09:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.26 | 1 | 1.1e-08 | ok |
| h9-3851096065:case-00:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096065:case-00:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096065:case-00:1 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,320 | 0.19 | 0.25 | 1 | 6.6e-08 | ok |
| h9-3851096065:case-00:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 5 nodes, 3 families | 892 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096065:case-00:2 | direct | hidden_cause, with evidence | 1,296 | 1,296 | 0 | 0 nodes, 0 families | 3,066 | 0.18 | 0.25 | 1 | 4.3e-08 | ok |
| h9-3851096065:case-00:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 4 families | 1,554 | 0.18 | 0.25 | 1 | 4.3e-08 | ok |
| h9-3851096065:case-00:3 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,288 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096065:case-00:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 3 families | 582 | 0.19 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096065:case-00:4 | direct | descendant | 108 | 108 | 0 | 0 nodes, 0 families | 450 | 0.19 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096065:case-00:4 | hub (secondary) | descendant | 72 | 72 | 0 | 3 nodes, 2 families | 504 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096065:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096065:case-01:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 68 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096065:case-01:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 229,516 | 0.18 | 0.34 | 1 | 3.0e-08 | ok |
| h9-3851096065:case-01:1 | hub (secondary) | hidden_cause, with evidence | 576 | 576 | 0 | 3 nodes, 2 families | 3,329 | 0.19 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096065:case-01:2 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,200 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096065:case-01:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 254 | 0.18 | 0.24 | 1 | 1.5e-07 | ok |
| h9-3851096065:case-01:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 148 | 0.18 | 0.24 | 1 | 1.5e-07 | ok |
| h9-3851096065:case-01:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 118 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096065:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.25 | 1 | 4.5e-08 | ok |
| h9-3851096065:case-01:4 | hub (secondary) | descendant | 24 | 24 | 0 | 3 nodes, 2 families | 308 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096065:case-02:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 52 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096065:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 66 | 0.18 | 0.24 | 1 | 9.6e-08 | ok |
| h9-3851096065:case-02:1 | direct | hidden_cause, with evidence | 34,992 | 34,992 | 0 | 0 nodes, 0 families | 96,860 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-3851096065:case-02:1 | hub (secondary) | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 3 nodes, 2 families | 126,804 | 0.19 | 0.32 | 1 | 1.5e-08 | ok |
| h9-3851096065:case-02:2 | direct | hidden_cause, with evidence | 419,904 | 419,904 | 0 | 0 nodes, 0 families | 436,808 | 0.18 | 0.29 | 1 | 6.3e-08 | ok |
| h9-3851096065:case-02:2 | hub (secondary) | hidden_cause, with evidence | 2,304 | 2,304 | 0 | 4 nodes, 3 families | 4,016 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-3851096065:case-02:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 4.6e-09 | ok |
| h9-3851096065:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.24 | 1 | 4.6e-09 | ok |
| h9-3851096065:case-02:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,776 | 0.18 | 0.35 | 1 | 5.8e-08 | ok |
| h9-3851096065:case-02:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 454 | 0.18 | 0.25 | 1 | 3.6e-07 | ok |
| h9-3851096065:case-03:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-3851096065:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096065:case-03:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096065:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096065:case-03:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-3851096065:case-03:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 352 | 0.18 | 0.25 | 1 | 7.4e-09 | ok |
| h9-3851096065:case-03:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096065:case-03:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.19 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096065:case-03:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,172 | 0.18 | 0.25 | 1 | 5.1e-08 | ok |
| h9-3851096065:case-03:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 1 families | 268 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096065:case-04:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096065:case-04:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 2 families | 438 | 0.18 | 0.26 | 1 | 3.3e-08 | ok |
| h9-3851096065:case-04:1 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 4,248 | 0.19 | 0.24 | 1 | 7.9e-09 | ok |
| h9-3851096065:case-04:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 556 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096065:case-04:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,056 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096065:case-04:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 150 | 0.18 | 0.23 | 1 | 1.5e-07 | ok |
| h9-3851096065:case-04:3 | direct | hidden_cause, with evidence | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 57,932 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-3851096065:case-04:3 | hub (secondary) | hidden_cause, with evidence | 288 | 288 | 0 | 3 nodes, 2 families | 1,713 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096065:case-04:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 4.2e-08 | ok |
| h9-3851096065:case-04:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096065:case-05:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096065:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096065:case-05:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.24 | 1 | 7.9e-08 | ok |
| h9-3851096065:case-05:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 218 | 0.18 | 0.25 | 1 | 7.9e-08 | ok |
| h9-3851096065:case-05:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.26 | 1 | 2.3e-08 | ok |
| h9-3851096065:case-05:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 258 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096065:case-05:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 1,048,716 | 0.77 | 0.80 | 1 | 4.5e-08 | ok |
| h9-3851096065:case-05:3 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 3 nodes, 2 families | 7,025 | 0.18 | 0.25 | 1 | 1.0e-07 | ok |
| h9-3851096065:case-05:4 | direct | descendant | 108 | 108 | 0 | 0 nodes, 0 families | 450 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096065:case-05:4 | hub (secondary) | descendant | 72 | 72 | 0 | 3 nodes, 2 families | 504 | 0.19 | 0.26 | 1 | 4.2e-08 | ok |
| h9-3851096065:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 5.8e-09 | ok |
| h9-3851096065:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.25 | 1 | 5.8e-09 | ok |
| h9-3851096065:case-06:1 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,216 | 0.19 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096065:case-06:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 270 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-3851096065:case-06:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-3851096065:case-06:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 3 families | 736 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096065:case-06:3 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 508 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-3851096065:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 36 | 36 | 0 | 3 nodes, 2 families | 341 | 0.18 | 0.24 | 1 | 2.4e-07 | ok |
| h9-3851096065:case-06:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096065:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 3 nodes, 2 families | 308 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096065:case-07:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096065:case-07:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096065:case-07:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.6e-09 | ok |
| h9-3851096065:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.6e-09 | ok |
| h9-3851096065:case-07:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.26 | 1 | 1.5e-08 | ok |
| h9-3851096065:case-07:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 226 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096065:case-07:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 524 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096065:case-07:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 3 nodes, 2 families | 341 | 0.18 | 0.25 | 1 | 8.1e-08 | ok |
| h9-3851096065:case-07:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 524 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096065:case-07:4 | hub (secondary) | descendant | 36 | 36 | 0 | 3 nodes, 2 families | 341 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-3851096065:case-08:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 556 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096065:case-08:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 132 | 0.18 | 0.25 | 1 | 1.4e-07 | ok |
| h9-3851096065:case-08:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.20 | 1 | 2.7e-08 | ok |
| h9-3851096065:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096065:case-08:2 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 120,936 | 0.18 | 0.31 | 1 | 1.5e-08 | ok |
| h9-3851096065:case-08:2 | hub (secondary) | hidden_cause, with evidence | 78,732 | 78,732 | 0 | 5 nodes, 3 families | 98,620 | 0.18 | 0.32 | 1 | 4.4e-08 | ok |
| h9-3851096065:case-08:3 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,288 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-3851096065:case-08:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 3 families | 582 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-3851096065:case-08:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-3851096065:case-08:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 226 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096065:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096065:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.26 | 1 | 1.9e-08 | ok |
| h9-3851096065:case-09:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 10,380 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-3851096065:case-09:1 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 3 nodes, 2 families | 881 | 0.18 | 0.26 | 1 | 1.4e-07 | ok |
| h9-3851096065:case-09:2 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,288 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096065:case-09:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 3 families | 636 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096065:case-09:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 10,380 | 0.18 | 0.26 | 1 | 3.8e-08 | ok |
| h9-3851096065:case-09:3 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 3 nodes, 2 families | 881 | 0.19 | 0.25 | 1 | 3.8e-08 | ok |
| h9-3851096065:case-09:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 620 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-3851096065:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 196 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096066:case-00:0 | direct | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 186 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096066:case-00:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 102 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-3851096066:case-00:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 328 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096066:case-00:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 252 | 0.18 | 0.26 | 1 | 4.3e-08 | ok |
| h9-3851096066:case-00:2 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 8,518 | 0.18 | 0.25 | 1 | 7.8e-08 | ok |
| h9-3851096066:case-00:2 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 3 nodes, 2 families | 2,202 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096066:case-00:3 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,618 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096066:case-00:3 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 2 nodes, 2 families | 588 | 0.18 | 0.24 | 1 | 2.1e-07 | ok |
| h9-3851096066:case-00:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 22,066 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096066:case-00:4 | hub (secondary) | descendant | 1,536 | 1,536 | 0 | 3 nodes, 2 families | 5,640 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096066:case-01:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-01:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-01:1 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 5,464 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-3851096066:case-01:1 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 2 nodes, 1 families | 1,000 | 0.18 | 0.24 | 1 | 4.7e-07 | ok |
| h9-3851096066:case-01:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096066:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096066:case-01:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 144 | 0.19 | 0.24 | 1 | 1.2e-07 | ok |
| h9-3851096066:case-01:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 180 | 0.18 | 0.26 | 1 | 7.4e-10 | ok |
| h9-3851096066:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-3851096066:case-01:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 172 | 0.17 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096066:case-02:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096066:case-02:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096066:case-02:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096066:case-02:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096066:case-02:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096066:case-02:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096066:case-02:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096066:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096066:case-02:4 | direct | descendant | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 19,734 | 0.19 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096066:case-02:4 | hub (secondary) | descendant | 192 | 192 | 0 | 3 nodes, 2 families | 1,210 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-03:0 | direct | all_causes | 486 | 486 | 0 | 0 nodes, 0 families | 534 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096066:case-03:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 2 nodes, 1 families | 182 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-3851096066:case-03:1 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096066:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.26 | 1 | 3.2e-08 | ok |
| h9-3851096066:case-03:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096066:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096066:case-03:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 288 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096066:case-03:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-3851096066:case-03:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096066:case-03:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 4.9e-08 | ok |
| h9-3851096066:case-04:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096066:case-04:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096066:case-04:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 288 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-3851096066:case-04:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 300 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096066:case-04:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.25 | 1 | 6.1e-08 | ok |
| h9-3851096066:case-04:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.25 | 1 | 6.1e-08 | ok |
| h9-3851096066:case-04:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-3851096066:case-04:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-04:4 | direct | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 628 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096066:case-04:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 1 families | 268 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096066:case-05:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-3851096066:case-05:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 68 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-3851096066:case-05:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 288 | 0.18 | 0.23 | 1 | 5.6e-09 | ok |
| h9-3851096066:case-05:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 212 | 0.19 | 0.23 | 1 | 5.8e-08 | ok |
| h9-3851096066:case-05:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096066:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 3.0e-08 | ok |
| h9-3851096066:case-05:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 148,214 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-05:3 | hub (secondary) | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 3 nodes, 2 families | 8,578 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096066:case-05:4 | direct | descendant | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-3851096066:case-05:4 | hub (secondary) | descendant | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.19 | 0.25 | 1 | 4.6e-09 | ok |
| h9-3851096066:case-06:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096066:case-06:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.26 | 1 | 1.7e-08 | ok |
| h9-3851096066:case-06:1 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,540 | 0.18 | 0.26 | 1 | 3.3e-08 | ok |
| h9-3851096066:case-06:1 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 3 nodes, 2 families | 592 | 0.18 | 0.24 | 1 | 9.3e-08 | ok |
| h9-3851096066:case-06:2 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,514 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096066:case-06:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 2 nodes, 2 families | 554 | 0.18 | 0.23 | 1 | 9.6e-09 | ok |
| h9-3851096066:case-06:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096066:case-06:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096066:case-06:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 304 | 0.19 | 0.24 | 1 | 4.4e-08 | ok |
| h9-3851096066:case-06:4 | hub (secondary) | descendant | 48 | 48 | 0 | 3 nodes, 2 families | 216 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096066:case-07:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-3851096066:case-07:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096066:case-07:1 | direct | hidden_cause, with evidence | 972 | 972 | 0 | 0 nodes, 0 families | 1,222 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-3851096066:case-07:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 520 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096066:case-07:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 248 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096066:case-07:2 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 316 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096066:case-07:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096066:case-07:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096066:case-07:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 80 | 0.19 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096066:case-07:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096066:case-08:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-08:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096066:case-08:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096066:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096066:case-08:2 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 874 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-3851096066:case-08:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 438 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096066:case-08:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-3851096066:case-08:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.25 | 1 | 6.8e-08 | ok |
| h9-3851096066:case-08:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096066:case-08:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096066:case-09:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 144 | 0.17 | 0.23 | 1 | 5.6e-08 | ok |
| h9-3851096066:case-09:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.24 | 1 | 5.6e-08 | ok |
| h9-3851096066:case-09:1 | direct | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 2,246 | 0.18 | 0.23 | 1 | 1.7e-07 | ok |
| h9-3851096066:case-09:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 616 | 0.18 | 0.24 | 1 | 2.9e-07 | ok |
| h9-3851096066:case-09:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.26 | 1 | 1.4e-08 | ok |
| h9-3851096066:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096066:case-09:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096066:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096066:case-09:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 9.5e-09 | ok |
| h9-3851096066:case-09:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.25 | 1 | 9.5e-09 | ok |
| h9-3851096067:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.5e-09 | ok |
| h9-3851096067:case-00:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 1.5e-09 | ok |
| h9-3851096067:case-00:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 6.2e-08 | ok |
| h9-3851096067:case-00:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-3851096067:case-00:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.17 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096067:case-00:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096067:case-00:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,084 | 1.15 | 1.18 | 1 | 2.1e-08 | ok |
| h9-3851096067:case-00:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 1 families | 856 | 0.18 | 0.23 | 1 | 5.1e-08 | ok |
| h9-3851096067:case-00:4 | direct | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,084 | 1.00 | 1.07 | 1 | 1.5e-08 | ok |
| h9-3851096067:case-00:4 | hub (secondary) | descendant | 768 | 768 | 0 | 2 nodes, 1 families | 856 | 0.19 | 0.25 | 1 | 5.3e-08 | ok |
| h9-3851096067:case-01:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096067:case-01:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096067:case-01:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096067:case-01:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 170 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096067:case-01:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096067:case-01:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-3851096067:case-01:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,084 | 1.15 | 1.17 | 1 | 2.9e-08 | ok |
| h9-3851096067:case-01:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 850 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096067:case-01:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.6e-08 | ok |
| h9-3851096067:case-01:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096067:case-02:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096067:case-02:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096067:case-02:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-02:2 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 194 | 0.18 | 0.26 | 1 | 2.6e-08 | ok |
| h9-3851096067:case-02:2 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 1 nodes, 1 families | 343 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096067:case-02:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,092 | 1.04 | 1.15 | 1 | 3.1e-08 | ok |
| h9-3851096067:case-02:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.17 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096067:case-02:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-02:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.19 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-03:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-3851096067:case-03:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.26 | 1 | 1.1e-08 | ok |
| h9-3851096067:case-03:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-03:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 25,384 | 0.18 | 0.26 | 1 | 2.0e-08 | ok |
| h9-3851096067:case-03:2 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 2 nodes, 1 families | 15,533 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-3851096067:case-03:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 25,378 | 0.19 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096067:case-03:3 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 2 nodes, 1 families | 15,533 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096067:case-03:4 | direct | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,132 | 1.09 | 1.15 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-03:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 898 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-04:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096067:case-04:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096067:case-04:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.24 | 1 | 9.7e-08 | ok |
| h9-3851096067:case-04:1 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.23 | 1 | 9.7e-08 | ok |
| h9-3851096067:case-04:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-04:3 | direct | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,934 | 0.19 | 0.26 | 1 | 7.5e-08 | ok |
| h9-3851096067:case-04:3 | hub (secondary) | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 2 nodes, 1 families | 1,865 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096067:case-04:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096067:case-04:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096067:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 3.5e-18 | ok |
| h9-3851096067:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.22 | 1 | 3.5e-18 | ok |
| h9-3851096067:case-05:1 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 712 | 0.18 | 0.26 | 1 | 4.0e-08 | ok |
| h9-3851096067:case-05:1 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 1 families | 719 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-3851096067:case-05:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-05:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-05:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 118 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096067:case-05:4 | hub (secondary) | descendant | 54 | 54 | 0 | 2 nodes, 1 families | 158 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096067:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.5e-09 | ok |
| h9-3851096067:case-06:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.5e-09 | ok |
| h9-3851096067:case-06:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 186 | 0.17 | 0.26 | 1 | 2.6e-08 | ok |
| h9-3851096067:case-06:1 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 1 nodes, 1 families | 234 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-3851096067:case-06:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096067:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096067:case-06:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 264 | 0.19 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096067:case-06:3 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 2 nodes, 1 families | 296 | 0.18 | 0.23 | 1 | 6.9e-08 | ok |
| h9-3851096067:case-06:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-06:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.19 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096067:case-07:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096067:case-07:1 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 608 | 0.19 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096067:case-07:1 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 1 families | 869 | 0.18 | 0.22 | 1 | 5.7e-10 | ok |
| h9-3851096067:case-07:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-07:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 74 | 0.17 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096067:case-07:3 | hub (secondary) | hidden_cause, with evidence | 54 | 54 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-07:4 | direct | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,084 | 1.03 | 1.11 | 1 | 4.9e-08 | ok |
| h9-3851096067:case-07:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 850 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096067:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-3851096067:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.26 | 1 | 1.1e-08 | ok |
| h9-3851096067:case-08:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-08:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-08:3 | direct | hidden_cause, with evidence | 324 | 324 | 0 | 0 nodes, 0 families | 586 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096067:case-08:3 | hub (secondary) | hidden_cause, with evidence | 243 | 243 | 0 | 1 nodes, 1 families | 501 | 0.17 | 0.24 | 1 | 7.7e-08 | ok |
| h9-3851096067:case-08:4 | direct | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,108 | 1.06 | 1.15 | 1 | 3.0e-08 | ok |
| h9-3851096067:case-08:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 874 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096067:case-09:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096067:case-09:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096067:case-09:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 140 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096067:case-09:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 234 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096067:case-09:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096067:case-09:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.27 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096067:case-09:4 | direct | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,100 | 0.99 | 1.20 | 1 | 3.0e-08 | ok |
| h9-3851096067:case-09:4 | hub (secondary) | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 890 | 0.18 | 0.24 | 1 | 5.9e-08 | ok |
| h9-3851096068:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096068:case-00:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096068:case-00:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096068:case-00:1 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096068:case-00:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096068:case-00:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-3851096068:case-00:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096068:case-00:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-3851096068:case-00:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096068:case-00:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096068:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096068:case-01:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-3851096068:case-01:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-3851096068:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096068:case-01:2 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,220 | 1.03 | 1.18 | 1 | 7.0e-08 | ok |
| h9-3851096068:case-01:2 | hub (secondary) | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,220 | 0.99 | 1.06 | 1 | 7.0e-08 | ok |
| h9-3851096068:case-01:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 7.7e-08 | ok |
| h9-3851096068:case-01:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-3851096068:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.22 | 1 | 3.1e-08 | ok |
| h9-3851096068:case-01:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096068:case-02:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096068:case-02:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096068:case-02:1 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096068:case-02:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 8.0e-08 | ok |
| h9-3851096068:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-02:3 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,228 | 0.80 | 0.90 | 1 | 2.0e-08 | ok |
| h9-3851096068:case-02:3 | hub (secondary) | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,228 | 1.00 | 1.16 | 1 | 2.0e-08 | ok |
| h9-3851096068:case-02:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 5.4e-08 | ok |
| h9-3851096068:case-02:4 | hub (secondary) | descendant | 8 | 8 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.23 | 1 | 5.4e-08 | ok |
| h9-3851096068:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-3851096068:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096068:case-03:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096068:case-03:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 236 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096068:case-03:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 9.8e-08 | ok |
| h9-3851096068:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096068:case-03:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-03:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096068:case-03:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096068:case-04:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096068:case-04:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-3851096068:case-04:1 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,228 | 1.00 | 1.10 | 1 | 2.0e-08 | ok |
| h9-3851096068:case-04:1 | hub (secondary) | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,228 | 1.05 | 1.17 | 1 | 2.0e-08 | ok |
| h9-3851096068:case-04:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096068:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096068:case-04:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096068:case-04:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096068:case-04:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096068:case-04:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096068:case-05:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-3851096068:case-05:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096068:case-05:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-05:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.25 | 1 | 5.8e-08 | ok |
| h9-3851096068:case-05:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.25 | 1 | 6.1e-08 | ok |
| h9-3851096068:case-05:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096068:case-05:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.23 | 1 | 4.5e-08 | ok |
| h9-3851096068:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096068:case-05:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096068:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-3851096068:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096068:case-06:1 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096068:case-06:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096068:case-06:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-3851096068:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-06:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-06:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-3851096068:case-06:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-3851096068:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096068:case-07:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096068:case-07:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-07:2 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096068:case-07:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-3851096068:case-07:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-07:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-3851096068:case-07:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096068:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096068:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096068:case-08:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-3851096068:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 64 | 0.18 | 0.25 | 1 | 9.0e-08 | ok |
| h9-3851096068:case-08:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-08:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 76 | 0.18 | 0.24 | 1 | 1.0e-07 | ok |
| h9-3851096068:case-08:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 442 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096068:case-08:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 7.2e-09 | ok |
| h9-3851096068:case-08:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 7.2e-09 | ok |
| h9-3851096068:case-09:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096068:case-09:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096068:case-09:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-3851096068:case-09:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096068:case-09:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.23 | 1 | 8.8e-08 | ok |
| h9-3851096068:case-09:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 66 | 0.19 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096068:case-09:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 236 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096068:case-09:4 | direct | descendant | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,220 | 0.66 | 0.80 | 1 | 6.1e-09 | ok |
| h9-3851096068:case-09:4 | hub (secondary) | descendant | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,220 | 0.62 | 0.77 | 1 | 6.1e-09 | ok |
| h9-3851096069:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096069:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 78 | 0.19 | 0.25 | 1 | 2.1e-08 | ok |
| h9-3851096069:case-00:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 26,336 | 0.18 | 0.34 | 1 | 5.0e-08 | ok |
| h9-3851096069:case-00:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 1 families | 1,736 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-3851096069:case-00:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-00:2 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-00:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.25 | 1 | 6.1e-08 | ok |
| h9-3851096069:case-00:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-3851096069:case-00:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096069:case-00:4 | hub (secondary) | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 88 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096069:case-01:0 | direct | all_causes | 256 | 256 | 0 | 0 nodes, 0 families | 280 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-01:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 12 nodes, 2 families | 1,728 | 0.18 | 0.23 | 1 | 8.4e-08 | ok |
| h9-3851096069:case-01:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 40,276 | 0.18 | 0.36 | 1 | 5.9e-08 | ok |
| h9-3851096069:case-01:1 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 38,632 | 0.18 | 0.36 | 1 | 2.9e-08 | ok |
| h9-3851096069:case-01:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-01:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-3851096069:case-01:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-01:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096069:case-01:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 122 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096069:case-02:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096069:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.26 | 1 | 1.2e-08 | ok |
| h9-3851096069:case-02:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-02:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096069:case-02:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 122 | 0.18 | 0.25 | 1 | 1.6e-07 | ok |
| h9-3851096069:case-02:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.25 | 1 | 5.9e-08 | ok |
| h9-3851096069:case-02:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 150 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-3851096069:case-02:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 7.1e-08 | ok |
| h9-3851096069:case-02:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 464 | 0.18 | 0.25 | 1 | 7.8e-08 | ok |
| h9-3851096069:case-03:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.26 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-03:0 | hub (secondary) | all_causes | 1,536 | 1,536 | 0 | 11 nodes, 2 families | 2,548 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096069:case-03:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-03:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-03:2 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.23 | 1 | 8.4e-08 | ok |
| h9-3851096069:case-03:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-03:3 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.23 | 1 | 8.4e-08 | ok |
| h9-3851096069:case-03:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.23 | 1 | 6.6e-08 | ok |
| h9-3851096069:case-03:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-3851096069:case-04:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.19 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-04:0 | hub (secondary) | all_causes | 1,536 | 1,536 | 0 | 11 nodes, 2 families | 2,328 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096069:case-04:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-04:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096069:case-04:2 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-04:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.23 | 1 | 9.0e-08 | ok |
| h9-3851096069:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 1 families | 150 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096069:case-04:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 46 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096069:case-04:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 132 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096069:case-05:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.24 | 1 | 7.5e-09 | ok |
| h9-3851096069:case-05:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.24 | 1 | 4.2e-07 | ok |
| h9-3851096069:case-05:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.24 | 1 | 8.9e-08 | ok |
| h9-3851096069:case-05:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 106 | 0.19 | 0.24 | 1 | 6.0e-08 | ok |
| h9-3851096069:case-05:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 90 | 0.18 | 0.24 | 1 | 5.9e-08 | ok |
| h9-3851096069:case-05:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 1 families | 202 | 0.18 | 0.24 | 1 | 3.6e-07 | ok |
| h9-3851096069:case-05:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 6.1e-09 | ok |
| h9-3851096069:case-05:3 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-3851096069:case-05:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.27 | 1 | 3.4e-08 | ok |
| h9-3851096069:case-05:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 106 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096069:case-06:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096069:case-06:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096069:case-06:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-06:2 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 280 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096069:case-06:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 852 | 0.18 | 0.24 | 1 | 2.1e-07 | ok |
| h9-3851096069:case-06:3 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 280 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-06:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 852 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-06:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-3851096069:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 122 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096069:case-07:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096069:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096069:case-07:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096069:case-07:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.25 | 1 | 4.9e-08 | ok |
| h9-3851096069:case-07:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 152 | 0.18 | 0.24 | 1 | 2.3e-07 | ok |
| h9-3851096069:case-07:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-07:3 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-07:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-3851096069:case-07:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 126 | 0.18 | 0.25 | 1 | 4.5e-08 | ok |
| h9-3851096069:case-08:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-08:0 | hub (secondary) | all_causes | 384 | 384 | 0 | 13 nodes, 2 families | 1,180 | 0.18 | 0.24 | 1 | 8.4e-08 | ok |
| h9-3851096069:case-08:1 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 1.0e-07 | ok |
| h9-3851096069:case-08:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 78 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096069:case-08:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.24 | 1 | 5.9e-08 | ok |
| h9-3851096069:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 1 families | 106 | 0.18 | 0.25 | 1 | 5.9e-08 | ok |
| h9-3851096069:case-08:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.26 | 1 | 2.4e-08 | ok |
| h9-3851096069:case-08:3 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.24 | 1 | 8.4e-08 | ok |
| h9-3851096069:case-08:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.19 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096069:case-08:4 | hub (secondary) | descendant | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,624 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096069:case-09:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096069:case-09:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.25 | 1 | 8.5e-08 | ok |
| h9-3851096069:case-09:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096069:case-09:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 86 | 0.19 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096069:case-09:2 | direct | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096069:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 1 families | 116 | 0.18 | 0.23 | 1 | 1.0e-07 | ok |
| h9-3851096069:case-09:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 26,336 | 0.18 | 0.34 | 1 | 6.6e-08 | ok |
| h9-3851096069:case-09:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 1 families | 1,736 | 0.18 | 0.23 | 1 | 9.6e-08 | ok |
| h9-3851096069:case-09:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 94 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096069:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 180 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-3851096070:case-00:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096070:case-00:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096070:case-00:1 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 1,250 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-3851096070:case-00:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 640 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-00:2 | direct | hidden_cause, with evidence | 108 | 108 | 0 | 0 nodes, 0 families | 188 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-3851096070:case-00:2 | hub (secondary) | hidden_cause, with evidence | 108 | 108 | 0 | 1 nodes, 1 families | 218 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096070:case-00:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.21 | 1 | 7.8e-08 | ok |
| h9-3851096070:case-00:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.24 | 1 | 7.8e-08 | ok |
| h9-3851096070:case-00:4 | direct | descendant | 216 | 216 | 0 | 0 nodes, 0 families | 392 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096070:case-00:4 | hub (secondary) | descendant | 108 | 108 | 0 | 1 nodes, 1 families | 440 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096070:case-01:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 4.1e-09 | ok |
| h9-3851096070:case-01:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 4.1e-09 | ok |
| h9-3851096070:case-01:1 | direct | hidden_cause, with evidence | 5,184 | 5,184 | 0 | 0 nodes, 0 families | 13,924 | 0.18 | 0.26 | 1 | 4.9e-08 | ok |
| h9-3851096070:case-01:1 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 1 families | 5,560 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-3851096070:case-01:2 | direct | hidden_cause, with evidence | 324 | 324 | 0 | 0 nodes, 0 families | 438 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096070:case-01:2 | hub (secondary) | hidden_cause, with evidence | 324 | 324 | 0 | 1 nodes, 1 families | 528 | 0.18 | 0.24 | 1 | 9.4e-08 | ok |
| h9-3851096070:case-01:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-01:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-01:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 302 | 0.18 | 0.24 | 1 | 7.9e-09 | ok |
| h9-3851096070:case-01:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 248 | 0.18 | 0.24 | 1 | 7.9e-09 | ok |
| h9-3851096070:case-02:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096070:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096070:case-02:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 92 | 0.17 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096070:case-02:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 92 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096070:case-02:2 | direct | hidden_cause, with evidence | 2,916 | 2,916 | 0 | 0 nodes, 0 families | 5,436 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096070:case-02:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 1,548 | 0.19 | 0.26 | 1 | 3.2e-08 | ok |
| h9-3851096070:case-02:3 | direct | hidden_cause, with evidence | 972 | 972 | 0 | 0 nodes, 0 families | 1,208 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-3851096070:case-02:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 608 | 0.19 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096070:case-02:4 | direct | descendant | 1,944 | 1,944 | 0 | 0 nodes, 0 families | 2,408 | 0.18 | 0.25 | 1 | 8.4e-09 | ok |
| h9-3851096070:case-02:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 980 | 0.17 | 0.23 | 1 | 5.1e-08 | ok |
| h9-3851096070:case-03:0 | direct | all_causes | 648 | 648 | 0 | 0 nodes, 0 families | 680 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-3851096070:case-03:0 | hub (secondary) | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 344 | 0.18 | 0.26 | 1 | 3.3e-08 | ok |
| h9-3851096070:case-03:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 69 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096070:case-03:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 69 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096070:case-03:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096070:case-03:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096070:case-03:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096070:case-03:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096070:case-03:4 | direct | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.21 | 1 | 3.7e-08 | ok |
| h9-3851096070:case-03:4 | hub (secondary) | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096070:case-04:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 1.0e-08 | ok |
| h9-3851096070:case-04:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-3851096070:case-04:1 | direct | hidden_cause, with evidence | 972 | 972 | 0 | 0 nodes, 0 families | 2,552 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096070:case-04:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 1,436 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096070:case-04:2 | direct | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096070:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096070:case-04:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096070:case-04:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-3851096070:case-04:4 | direct | descendant | 324 | 324 | 0 | 0 nodes, 0 families | 382 | 0.18 | 0.25 | 1 | 8.5e-09 | ok |
| h9-3851096070:case-04:4 | hub (secondary) | descendant | 324 | 324 | 0 | 1 nodes, 1 families | 472 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096070:case-05:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-3851096070:case-05:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 1.0e-08 | ok |
| h9-3851096070:case-05:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096070:case-05:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096070:case-05:2 | direct | hidden_cause, with evidence | 108 | 108 | 0 | 0 nodes, 0 families | 168 | 0.18 | 0.21 | 1 | 4.1e-08 | ok |
| h9-3851096070:case-05:2 | hub (secondary) | hidden_cause, with evidence | 108 | 108 | 0 | 1 nodes, 1 families | 198 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-3851096070:case-05:3 | direct | hidden_cause, with evidence | 648 | 648 | 0 | 0 nodes, 0 families | 1,012 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096070:case-05:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 820 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096070:case-05:4 | direct | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-3851096070:case-05:4 | hub (secondary) | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.26 | 1 | 4.2e-08 | ok |
| h9-3851096070:case-06:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096070:case-06:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096070:case-06:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096070:case-06:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096070:case-06:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 45 | 0.19 | 0.21 | 1 | 2.2e-08 | ok |
| h9-3851096070:case-06:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 45 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096070:case-06:3 | direct | hidden_cause, with evidence | 324 | 324 | 0 | 0 nodes, 0 families | 452 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096070:case-06:3 | hub (secondary) | hidden_cause, with evidence | 324 | 324 | 0 | 1 nodes, 1 families | 542 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-3851096070:case-06:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-06:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-07:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-3851096070:case-07:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096070:case-07:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096070:case-07:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 128 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096070:case-07:2 | direct | hidden_cause, with evidence | 3,888 | 3,888 | 0 | 0 nodes, 0 families | 18,280 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096070:case-07:2 | hub (secondary) | hidden_cause, with evidence | 1,296 | 1,296 | 0 | 2 nodes, 1 families | 9,016 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096070:case-07:3 | direct | hidden_cause, with evidence | 1,296 | 1,296 | 0 | 0 nodes, 0 families | 2,876 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096070:case-07:3 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 1 nodes, 1 families | 1,500 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096070:case-07:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-07:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096070:case-08:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 7.7e-09 | ok |
| h9-3851096070:case-08:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 7.7e-09 | ok |
| h9-3851096070:case-08:1 | direct | hidden_cause, with evidence | 432 | 432 | 0 | 0 nodes, 0 families | 1,280 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096070:case-08:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 980 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096070:case-08:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096070:case-08:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096070:case-08:3 | direct | hidden_cause, with evidence | 972 | 972 | 0 | 0 nodes, 0 families | 1,194 | 0.18 | 0.25 | 1 | 6.4e-08 | ok |
| h9-3851096070:case-08:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 594 | 0.18 | 0.22 | 1 | 3.4e-08 | ok |
| h9-3851096070:case-08:4 | direct | descendant | 864 | 864 | 0 | 0 nodes, 0 families | 1,896 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096070:case-08:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 1,360 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096070:case-09:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 5.5e-08 | ok |
| h9-3851096070:case-09:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.19 | 0.23 | 1 | 5.5e-08 | ok |
| h9-3851096070:case-09:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 101 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-3851096070:case-09:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 101 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-3851096070:case-09:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096070:case-09:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096070:case-09:3 | direct | hidden_cause, with evidence | 108 | 108 | 0 | 0 nodes, 0 families | 158 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-3851096070:case-09:3 | hub (secondary) | hidden_cause, with evidence | 108 | 108 | 0 | 1 nodes, 1 families | 188 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-3851096070:case-09:4 | direct | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 45 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096070:case-09:4 | hub (secondary) | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 45 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096071:case-00:0 | direct | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.36 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-00:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096071:case-00:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-3851096071:case-00:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 2.4e-07 | ok |
| h9-3851096071:case-00:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096071:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096071:case-00:3 | direct | hidden_cause, with evidence | 324 | 324 | 0 | 0 nodes, 0 families | 616 | 0.18 | 0.25 | 1 | 4.9e-08 | ok |
| h9-3851096071:case-00:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 780 | 0.18 | 0.25 | 1 | 7.1e-08 | ok |
| h9-3851096071:case-00:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096071:case-00:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 3.2e-07 | ok |
| h9-3851096071:case-01:0 | direct | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.35 | 1 | 2.4e-08 | ok |
| h9-3851096071:case-01:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096071:case-01:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 166 | 0.18 | 0.25 | 1 | 3.1e-09 | ok |
| h9-3851096071:case-01:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 160 | 0.18 | 0.24 | 1 | 5.6e-08 | ok |
| h9-3851096071:case-01:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 530 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096071:case-01:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 824 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096071:case-01:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-01:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096071:case-01:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 3.2e-07 | ok |
| h9-3851096071:case-02:0 | direct | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-02:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096071:case-02:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-02:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-02:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.25 | 1 | 6.0e-08 | ok |
| h9-3851096071:case-02:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-02:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096071:case-02:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 3.2e-07 | ok |
| h9-3851096071:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-03:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-3851096071:case-03:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.18 | 0.24 | 1 | 8.6e-08 | ok |
| h9-3851096071:case-03:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-03:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.21 | 1 | 4.8e-08 | ok |
| h9-3851096071:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.23 | 1 | 4.8e-08 | ok |
| h9-3851096071:case-03:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096071:case-03:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.19 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096071:case-04:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.25 | 1 | 6.2e-08 | ok |
| h9-3851096071:case-04:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-3851096071:case-04:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-3851096071:case-04:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-3851096071:case-04:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.36 | 1 | 5.3e-08 | ok |
| h9-3851096071:case-04:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.25 | 1 | 1.9e-07 | ok |
| h9-3851096071:case-04:3 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096071:case-04:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 6.5e-08 | ok |
| h9-3851096071:case-04:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.34 | 1 | 4.3e-08 | ok |
| h9-3851096071:case-04:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 2.5e-07 | ok |
| h9-3851096071:case-05:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096071:case-05:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 2 families | 106 | 0.18 | 0.24 | 1 | 3.7e-09 | ok |
| h9-3851096071:case-05:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-3851096071:case-05:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 6.5e-08 | ok |
| h9-3851096071:case-05:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-05:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.21 | 1 | 3.3e-08 | ok |
| h9-3851096071:case-05:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-3851096071:case-05:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096071:case-05:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 2.5e-07 | ok |
| h9-3851096071:case-06:0 | direct | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.34 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-06:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096071:case-06:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.35 | 1 | 1.4e-08 | ok |
| h9-3851096071:case-06:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096071:case-06:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-06:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.5e-07 | ok |
| h9-3851096071:case-06:3 | direct | hidden_cause, no other evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 5.3e-08 | ok |
| h9-3851096071:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 2.9e-07 | ok |
| h9-3851096071:case-06:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-3851096071:case-06:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096071:case-07:0 | direct | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.35 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-07:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096071:case-07:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-3851096071:case-07:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096071:case-07:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-3851096071:case-07:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-3851096071:case-07:3 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.19 | 0.24 | 1 | 6.9e-08 | ok |
| h9-3851096071:case-07:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096071:case-07:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096071:case-07:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 2.5e-07 | ok |
| h9-3851096071:case-08:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 1.8e-09 | ok |
| h9-3851096071:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.25 | 1 | 1.8e-09 | ok |
| h9-3851096071:case-08:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.19 | 0.25 | 1 | 5.3e-08 | ok |
| h9-3851096071:case-08:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.9e-07 | ok |
| h9-3851096071:case-08:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.25 | 1 | 5.3e-08 | ok |
| h9-3851096071:case-08:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.26 | 1 | 1.9e-07 | ok |
| h9-3851096071:case-08:3 | direct | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.22 | 1 | 7.4e-08 | ok |
| h9-3851096071:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.19 | 0.23 | 1 | 4.4e-08 | ok |
| h9-3851096071:case-08:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.34 | 1 | 1.1e-08 | ok |
| h9-3851096071:case-08:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.23 | 1 | 3.2e-07 | ok |
| h9-3851096071:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.25 | 1 | 2.7e-09 | ok |
| h9-3851096071:case-09:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.25 | 1 | 8.7e-08 | ok |
| h9-3851096071:case-09:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.36 | 1 | 5.3e-08 | ok |
| h9-3851096071:case-09:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 1.9e-07 | ok |
| h9-3851096071:case-09:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096071:case-09:3 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-3851096071:case-09:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 3.0e-07 | ok |
| h9-3851096071:case-09:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,774 | 0.19 | 0.34 | 1 | 2.2e-08 | ok |
| h9-3851096071:case-09:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.24 | 1 | 3.2e-07 | ok |
| h9-3851096072:case-00:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096072:case-00:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 56 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-3851096072:case-00:1 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,680 | 0.18 | 0.25 | 1 | 8.7e-08 | ok |
| h9-3851096072:case-00:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 1 nodes, 1 families | 1,760 | 0.18 | 0.26 | 1 | 3.2e-08 | ok |
| h9-3851096072:case-00:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,064 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096072:case-00:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 208 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096072:case-00:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 7.1e-09 | ok |
| h9-3851096072:case-00:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.25 | 1 | 7.8e-09 | ok |
| h9-3851096072:case-00:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 1,064 | 0.18 | 0.23 | 1 | 4.2e-09 | ok |
| h9-3851096072:case-00:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 208 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096072:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-01:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096072:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096072:case-01:2 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 296 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096072:case-01:2 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 1 nodes, 1 families | 330 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096072:case-01:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096072:case-01:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096072:case-01:4 | direct | descendant | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 393,320 | 0.18 | 0.34 | 1 | 4.6e-08 | ok |
| h9-3851096072:case-01:4 | hub (secondary) | descendant | 12,288 | 12,288 | 0 | 1 nodes, 1 families | 13,816 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096072:case-02:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096072:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 94 | 0.18 | 0.23 | 1 | 8.5e-08 | ok |
| h9-3851096072:case-02:1 | direct | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096072:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-3851096072:case-02:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096072:case-02:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096072:case-02:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096072:case-02:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096072:case-02:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096072:case-02:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.26 | 1 | 1.9e-08 | ok |
| h9-3851096072:case-03:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.23 | 1 | 7.4e-08 | ok |
| h9-3851096072:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 74 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-3851096072:case-03:1 | direct | hidden_cause, with evidence | 65,536 | 65,536 | 0 | 0 nodes, 0 families | 98,448 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096072:case-03:1 | hub (secondary) | hidden_cause, with evidence | 6,144 | 6,144 | 0 | 1 nodes, 1 families | 7,584 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096072:case-03:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-03:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-03:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-03:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 264 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096072:case-03:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 114 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096072:case-04:0 | direct | all_causes | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-3851096072:case-04:0 | hub (secondary) | all_causes | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-3851096072:case-04:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 488 | 0.18 | 0.23 | 1 | 9.0e-08 | ok |
| h9-3851096072:case-04:1 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 1 nodes, 1 families | 1,048 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096072:case-04:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096072:case-04:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096072:case-04:3 | direct | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.24 | 1 | 1.6e-07 | ok |
| h9-3851096072:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.25 | 1 | 1.6e-07 | ok |
| h9-3851096072:case-04:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096072:case-04:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096072:case-05:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096072:case-05:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 82 | 0.18 | 0.26 | 1 | 2.5e-08 | ok |
| h9-3851096072:case-05:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-05:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 7.1e-09 | ok |
| h9-3851096072:case-05:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.25 | 1 | 7.8e-09 | ok |
| h9-3851096072:case-05:3 | direct | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.19 | 0.23 | 1 | 2.5e-08 | ok |
| h9-3851096072:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096072:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096072:case-05:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096072:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-06:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-06:1 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,648 | 0.18 | 0.25 | 1 | 6.8e-09 | ok |
| h9-3851096072:case-06:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 1 nodes, 1 families | 1,728 | 0.18 | 0.25 | 1 | 6.6e-08 | ok |
| h9-3851096072:case-06:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 8.5e-08 | ok |
| h9-3851096072:case-06:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 82 | 0.18 | 0.23 | 1 | 5.6e-08 | ok |
| h9-3851096072:case-06:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-3851096072:case-06:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096072:case-06:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096072:case-06:4 | hub (secondary) | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096072:case-07:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096072:case-07:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096072:case-07:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 88 | 0.18 | 0.24 | 1 | 1.8e-07 | ok |
| h9-3851096072:case-07:1 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 1 nodes, 1 families | 388 | 0.18 | 0.24 | 1 | 2.5e-10 | ok |
| h9-3851096072:case-07:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 7.7e-09 | ok |
| h9-3851096072:case-07:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 7.7e-09 | ok |
| h9-3851096072:case-07:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-07:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096072:case-07:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096072:case-08:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096072:case-08:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096072:case-08:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096072:case-08:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.21 | 1 | 2.2e-08 | ok |
| h9-3851096072:case-08:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.25 | 1 | 9.8e-09 | ok |
| h9-3851096072:case-08:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.24 | 1 | 9.8e-09 | ok |
| h9-3851096072:case-08:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.22 | 1 | 4.5e-08 | ok |
| h9-3851096072:case-08:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096072:case-08:4 | direct | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 296 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096072:case-08:4 | hub (secondary) | descendant | 256 | 256 | 0 | 1 nodes, 1 families | 330 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096072:case-09:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-09:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096072:case-09:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 7.8e-09 | ok |
| h9-3851096072:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 28 | 0.18 | 0.24 | 1 | 7.8e-09 | ok |
| h9-3851096072:case-09:2 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 304 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-3851096072:case-09:2 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 1 nodes, 1 families | 852 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-3851096072:case-09:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-3851096072:case-09:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 280 | 0.18 | 0.26 | 1 | 7.2e-08 | ok |
| h9-3851096072:case-09:4 | direct | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 528 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-3851096072:case-09:4 | hub (secondary) | descendant | 256 | 256 | 0 | 1 nodes, 1 families | 1,088 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096073:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 5.4e-10 | ok |
| h9-3851096073:case-00:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 5.4e-10 | ok |
| h9-3851096073:case-00:1 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 150 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096073:case-00:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 88 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-3851096073:case-00:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096073:case-00:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.25 | 1 | 9.6e-08 | ok |
| h9-3851096073:case-00:3 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 8.0e-08 | ok |
| h9-3851096073:case-00:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096073:case-00:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.19 | 0.26 | 1 | 2.5e-08 | ok |
| h9-3851096073:case-00:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-3851096073:case-01:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096073:case-01:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 1.7e-07 | ok |
| h9-3851096073:case-01:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-3851096073:case-01:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.19 | 0.22 | 1 | 5.5e-08 | ok |
| h9-3851096073:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-3851096073:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-3851096073:case-01:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096073:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.8e-08 | ok |
| h9-3851096073:case-01:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096073:case-01:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096073:case-02:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096073:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 2 families | 112 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-3851096073:case-02:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096073:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096073:case-02:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-3851096073:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 42 | 0.19 | 0.25 | 1 | 6.1e-08 | ok |
| h9-3851096073:case-02:3 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096073:case-02:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-3851096073:case-02:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096073:case-02:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096073:case-03:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096073:case-03:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096073:case-03:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 5.6e-09 | ok |
| h9-3851096073:case-03:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096073:case-03:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-03:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-3851096073:case-03:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096073:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096073:case-03:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.25 | 1 | 7.8e-08 | ok |
| h9-3851096073:case-03:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-04:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096073:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 134 | 0.19 | 0.25 | 1 | 3.4e-08 | ok |
| h9-3851096073:case-04:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 3.8e-08 | ok |
| h9-3851096073:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096073:case-04:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-04:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.23 | 1 | 8.3e-08 | ok |
| h9-3851096073:case-04:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-3851096073:case-04:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 7.6e-08 | ok |
| h9-3851096073:case-04:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.22 | 1 | 2.0e-08 | ok |
| h9-3851096073:case-04:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-3851096073:case-05:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-3851096073:case-05:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096073:case-05:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-3851096073:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.23 | 1 | 3.8e-08 | ok |
| h9-3851096073:case-05:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 1.9e-08 | ok |
| h9-3851096073:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-3851096073:case-05:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 3.6e-09 | ok |
| h9-3851096073:case-05:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.25 | 1 | 3.6e-09 | ok |
| h9-3851096073:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.24 | 1 | 3.7e-09 | ok |
| h9-3851096073:case-05:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.26 | 1 | 2.6e-08 | ok |
| h9-3851096073:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-3851096073:case-06:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096073:case-06:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-3851096073:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.19 | 0.24 | 1 | 1.7e-07 | ok |
| h9-3851096073:case-06:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096073:case-06:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.23 | 1 | 1.2e-07 | ok |
| h9-3851096073:case-06:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 86 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-3851096073:case-06:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 134 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-3851096073:case-06:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 4.5e-08 | ok |
| h9-3851096073:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.23 | 1 | 4.5e-08 | ok |
| h9-3851096073:case-07:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 9.5e-09 | ok |
| h9-3851096073:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 9.5e-09 | ok |
| h9-3851096073:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.1e-08 | ok |
| h9-3851096073:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096073:case-07:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 54 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096073:case-07:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 2 families | 68 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-3851096073:case-07:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.26 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-07:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-07:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-3851096073:case-07:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-3851096073:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 8.4e-09 | ok |
| h9-3851096073:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 8.4e-09 | ok |
| h9-3851096073:case-08:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-3851096073:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 1.7e-07 | ok |
| h9-3851096073:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.24 | 1 | 1.1e-08 | ok |
| h9-3851096073:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-3851096073:case-08:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.24 | 1 | 7.5e-08 | ok |
| h9-3851096073:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-3851096073:case-08:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.26 | 1 | 3.7e-09 | ok |
| h9-3851096073:case-08:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096073:case-09:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-3851096073:case-09:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-3851096073:case-09:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 1.9e-08 | ok |
| h9-3851096073:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-3851096073:case-09:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-09:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096073:case-09:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 194 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096073:case-09:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 188 | 0.18 | 0.24 | 1 | 2.1e-07 | ok |
| h9-3851096073:case-09:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 9.0e-09 | ok |
| h9-3851096073:case-09:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.25 | 1 | 6.9e-08 | ok |
| h9-3851096074:case-00:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-00:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-00:1 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 142 | 0.18 | 0.24 | 1 | 6.7e-08 | ok |
| h9-3851096074:case-00:1 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 256 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-3851096074:case-00:2 | direct | hidden_cause, with evidence | 192 | 192 | 0 | 0 nodes, 0 families | 414 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096074:case-00:2 | hub (secondary) | hidden_cause, with evidence | 288 | 288 | 0 | 1 nodes, 1 families | 636 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-3851096074:case-00:3 | direct | hidden_cause, with evidence | 768 | 768 | 0 | 0 nodes, 0 families | 1,540 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096074:case-00:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 0 nodes, 0 families | 1,540 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096074:case-00:4 | direct | descendant | 96 | 96 | 0 | 0 nodes, 0 families | 196 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096074:case-00:4 | hub (secondary) | descendant | 144 | 144 | 0 | 1 nodes, 1 families | 310 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096074:case-01:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-01:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-01:1 | direct | hidden_cause, with evidence | 196,608 | 196,608 | 0 | 0 nodes, 0 families | 327,696 | 1.07 | 1.20 | 1 | 9.6e-08 | ok |
| h9-3851096074:case-01:1 | hub (secondary) | hidden_cause, with evidence | 2,304 | 2,304 | 0 | 3 nodes, 2 families | 2,740 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096074:case-01:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 18 | 0.19 | 0.25 | 1 | 2.4e-08 | ok |
| h9-3851096074:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096074:case-01:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-01:4 | direct | descendant | 384 | 384 | 0 | 0 nodes, 0 families | 529 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-3851096074:case-01:4 | hub (secondary) | descendant | 576 | 576 | 0 | 1 nodes, 1 families | 811 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-3851096074:case-02:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-3851096074:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 40 | 0.18 | 0.25 | 1 | 1.0e-08 | ok |
| h9-3851096074:case-02:1 | direct | hidden_cause, with evidence | 144 | 144 | 0 | 0 nodes, 0 families | 562 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-3851096074:case-02:1 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 0 nodes, 0 families | 562 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096074:case-02:2 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-3851096074:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-3851096074:case-02:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-3851096074:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096074:case-02:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.19 | 0.25 | 1 | 6.3e-08 | ok |
| h9-3851096074:case-02:4 | hub (secondary) | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-3851096074:case-03:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-3851096074:case-03:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-3851096074:case-03:1 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096074:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-3851096074:case-03:2 | direct | hidden_cause, with evidence | 384 | 384 | 0 | 0 nodes, 0 families | 952 | 0.19 | 0.25 | 1 | 6.2e-08 | ok |
| h9-3851096074:case-03:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 0 nodes, 0 families | 952 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-3851096074:case-03:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-3851096074:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.26 | 1 | 4.1e-08 | ok |
| h9-3851096074:case-03:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-3851096074:case-03:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 5.2e-08 | ok |
| h9-3851096074:case-04:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096074:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.26 | 1 | 6.2e-08 | ok |
| h9-3851096074:case-04:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-04:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.26 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-04:3 | direct | hidden_cause, with evidence | 72 | 72 | 0 | 0 nodes, 0 families | 270 | 0.18 | 0.22 | 1 | 1.8e-08 | ok |
| h9-3851096074:case-04:3 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 396 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096074:case-04:4 | direct | descendant | 72 | 72 | 0 | 0 nodes, 0 families | 270 | 0.18 | 0.24 | 1 | 5.6e-08 | ok |
| h9-3851096074:case-04:4 | hub (secondary) | descendant | 72 | 72 | 0 | 1 nodes, 1 families | 396 | 0.18 | 0.24 | 1 | 3.6e-09 | ok |
| h9-3851096074:case-05:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 8.6e-09 | ok |
| h9-3851096074:case-05:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 8.6e-09 | ok |
| h9-3851096074:case-05:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-05:2 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 142 | 0.18 | 0.25 | 1 | 6.7e-08 | ok |
| h9-3851096074:case-05:2 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 256 | 0.18 | 0.25 | 1 | 5.3e-08 | ok |
| h9-3851096074:case-05:3 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 436 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096074:case-05:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 436 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-3851096074:case-05:4 | direct | descendant | 96 | 96 | 0 | 0 nodes, 0 families | 277 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096074:case-05:4 | hub (secondary) | descendant | 144 | 144 | 0 | 1 nodes, 1 families | 415 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-3851096074:case-06:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-3851096074:case-06:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-3851096074:case-06:1 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 126 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096074:case-06:1 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 204 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096074:case-06:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-06:3 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-3851096074:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-3851096074:case-06:4 | direct | descendant | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096074:case-06:4 | hub (secondary) | descendant | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-3851096074:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-07:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-07:1 | direct | hidden_cause, with evidence | 768 | 768 | 0 | 0 nodes, 0 families | 1,736 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-3851096074:case-07:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 0 nodes, 0 families | 1,736 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-3851096074:case-07:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096074:case-07:3 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-3851096074:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-3851096074:case-07:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-3851096074:case-07:4 | hub (secondary) | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 44 | 0.19 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096074:case-08:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 18 | 0.19 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096074:case-08:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096074:case-08:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-3851096074:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-3851096074:case-08:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-3851096074:case-08:2 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 27 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-3851096074:case-08:3 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 100 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-3851096074:case-08:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 100 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-3851096074:case-08:4 | direct | descendant | 384 | 384 | 0 | 0 nodes, 0 families | 700 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-3851096074:case-08:4 | hub (secondary) | descendant | 576 | 576 | 0 | 1 nodes, 1 families | 1,054 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-3851096074:case-09:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-09:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096074:case-09:1 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 277 | 0.18 | 0.25 | 1 | 8.6e-08 | ok |
| h9-3851096074:case-09:1 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 415 | 0.18 | 0.23 | 1 | 8.6e-08 | ok |
| h9-3851096074:case-09:2 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 205 | 0.19 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096074:case-09:2 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 319 | 0.18 | 0.23 | 1 | 4.5e-08 | ok |
| h9-3851096074:case-09:3 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 205 | 0.18 | 0.23 | 1 | 1.4e-07 | ok |
| h9-3851096074:case-09:3 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 319 | 0.18 | 0.23 | 1 | 8.1e-08 | ok |
| h9-3851096074:case-09:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 1.6e-09 | ok |
| h9-3851096074:case-09:4 | hub (secondary) | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.6e-09 | ok |
| h9-3851096075:case-00:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.9e-09 | ok |
| h9-3851096075:case-00:0 | hub (secondary) | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.19 | 0.26 | 1 | 1.9e-09 | ok |
| h9-3851096075:case-00:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096075:case-00:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-3851096075:case-00:2 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-3851096075:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096075:case-00:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-00:3 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-00:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-00:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 5.6e-10 | ok |
| h9-3851096075:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 5.6e-10 | ok |
| h9-3851096075:case-01:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-01:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.19 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-01:2 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-01:3 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-01:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-3851096075:case-01:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-3851096075:case-02:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.23 | 1 | 1.9e-09 | ok |
| h9-3851096075:case-02:0 | hub (secondary) | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.9e-09 | ok |
| h9-3851096075:case-02:1 | direct | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.26 | 1 | 1.6e-08 | ok |
| h9-3851096075:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096075:case-02:2 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-3851096075:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-3851096075:case-02:3 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-02:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096075:case-02:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-3851096075:case-03:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 9.7e-09 | ok |
| h9-3851096075:case-03:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 9.7e-09 | ok |
| h9-3851096075:case-03:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-03:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-03:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.19 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-03:2 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-03:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.23 | 1 | 3.7e-09 | ok |
| h9-3851096075:case-03:3 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.23 | 1 | 3.7e-09 | ok |
| h9-3851096075:case-03:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096075:case-03:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-3851096075:case-04:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-3851096075:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-3851096075:case-04:1 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-04:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-04:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-04:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-3851096075:case-04:4 | hub (secondary) | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-3851096075:case-05:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 5.6e-10 | ok |
| h9-3851096075:case-05:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 5.6e-10 | ok |
| h9-3851096075:case-05:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.26 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-05:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-05:2 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-3851096075:case-05:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-3851096075:case-05:3 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-3851096075:case-05:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-3851096075:case-05:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-3851096075:case-06:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.26 | 1 | 9.7e-09 | ok |
| h9-3851096075:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 9.7e-09 | ok |
| h9-3851096075:case-06:1 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-06:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-06:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-06:2 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-06:3 | direct | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-3851096075:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-3851096075:case-06:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-3851096075:case-06:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096075:case-07:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 3.7e-09 | ok |
| h9-3851096075:case-07:0 | hub (secondary) | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.17 | 0.23 | 1 | 3.7e-09 | ok |
| h9-3851096075:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-07:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-07:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.19 | 0.25 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-07:3 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-07:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096075:case-07:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-3851096075:case-08:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.22 | 1 | 6.5e-09 | ok |
| h9-3851096075:case-08:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 6.5e-09 | ok |
| h9-3851096075:case-08:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-08:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 548 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-3851096075:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-08:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-08:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-08:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-09:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-09:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-3851096075:case-09:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-09:2 | direct | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-09:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-3851096075:case-09:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-3851096075:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |

**Direct form (judged): 1000 queries; 1000 ok; 0 R23 rows.**

Hub form (secondary, not a verdict): 1000 queries; 1000 ok; 0 not ok.

## Both forms per query (R45: the larger of the two is what L is read from)

- queries: 1000; measured in both forms: 1000; not measured in both (listed above with the reason): 0
- largest clique over both forms: 524,288 cells (`h9-3851096057:case-04:2`: direct 524,288, hub 384)
- largest footprint over both forms: 1.15 GB (`h9-3851096067:case-00:3`: direct 1.15, hub 0.18)
- queries whose direct form has the larger clique: 297
- queries with a form not under the budget: 0. Each counts for L as **not under the budget** at the larger of its two cliques (the measured one, or the sizes pass's for a form that gave no answer), so L stays below it (R39); none is left out of L's figures.

## Double-precision record, direct form (judged) (R43)

The same posterior summed out in double precision on the engine's own junction tree (`DoublePass`, no change to the core), a record beside the float32 posterior, never a replacement: the bar is judged on the float32 one.

- queries with a float32 posterior: 1000; with a double one: 1000
- worst double-vs-learner difference: 3.014991600824857e-08
- float32 above the bar and double within it (own row): 0
- float32 above the bar and double above it: 0
- not computed (null, with the reason; null never excuses a miss): 0

## Double-precision record, hub form (secondary) (R43)

The same posterior summed out in double precision on the engine's own junction tree (`DoublePass`, no change to the core), a record beside the float32 posterior, never a replacement: the bar is judged on the float32 one.

- queries with a float32 posterior: 1000; with a double one: 1000
- worst double-vs-learner difference: 3.47641510023422e-08
- float32 above the bar and double within it (own row): 0
- float32 above the bar and double above it: 0
- not computed (null, with the reason; null never excuses a miss): 0

## Engine used

- core: `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/core/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest 3da446e65476738306cbbc6d2c3f67e2baf4f04e8801c71630f5c662087d5b87); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/mebn/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest 6be0104fe9d0f8cf5c6c7fbc803cf5dee480b0105bd0281d049ad83255d90bb9); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/learning/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest d78c54f0dfd97b8361c79379989a994709d4070e5e0427dc913a7e3aa1b0650e)
- largest number of states of any attribute in the worlds: 4 (h9-3851096056:A1); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

## References left out, per training world (plan 2.3)

| theory | relation rows checked in the training world | references left out | all worlds (training and cases): rows checked | left out |
|---|---|---|---|---|
| h9-3851096056 | 15,000 | 0 | 15,520 | 0 |
| h9-3851096057 | 9,600 | 0 | 9,960 | 0 |
| h9-3851096058 | 13,800 | 0 | 14,280 | 0 |
| h9-3851096059 | 9,600 | 0 | 9,960 | 0 |
| h9-3851096060 | 13,800 | 0 | 14,280 | 0 |
| h9-3851096061 | 18,600 | 0 | 19,200 | 0 |
| h9-3851096062 | 13,200 | 0 | 13,640 | 0 |
| h9-3851096063 | 15,000 | 0 | 15,520 | 0 |
| h9-3851096064 | 13,800 | 0 | 14,280 | 0 |
| h9-3851096065 | 13,200 | 0 | 13,640 | 0 |
| h9-3851096066 | 18,600 | 0 | 19,200 | 0 |
| h9-3851096067 | 9,600 | 0 | 9,960 | 0 |
| h9-3851096068 | 13,200 | 0 | 13,640 | 0 |
| h9-3851096069 | 18,600 | 0 | 19,200 | 0 |
| h9-3851096070 | 9,600 | 0 | 9,960 | 0 |
| h9-3851096071 | 13,200 | 0 | 13,640 | 0 |
| h9-3851096072 | 11,400 | 0 | 11,840 | 0 |
| h9-3851096073 | 13,800 | 0 | 14,280 | 0 |
| h9-3851096074 | 10,200 | 0 | 10,600 | 0 |
| h9-3851096075 | 15,000 | 0 | 15,520 | 0 |
