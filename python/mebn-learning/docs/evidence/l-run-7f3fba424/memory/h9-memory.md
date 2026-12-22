# H9 memory per query (R27)

One JVM per query under `heavyrun --max-gb 20`, `-Xmx19g`, sequential. **Footprint** = heavyrun's peak physical footprint (compressed and swapped pages included), the figure R17's 20.00 GB is judged on; **RSS** = the JVM's peak resident size. GB = 2^30 bytes. Bar for the difference: 1e-06. Cells of the largest clique and of all cliques are those of the compiled junction tree. The footprint, RSS and seconds include the double-precision pass (R43), which runs in the same JVM after the float32 answer.

**Two forms, one verdict** (R45): each query is answered in the **direct form** (`-Dh9.hubcounts=false`), which is judged against the bar, and in the **hub form**, reported beside it as secondary, each in its own JVM. A hub-form row past the bar or that does not fit is a secondary finding, not a refutation, and is listed apart from the R23 rows.

| query | form | kind | largest clique, plain order (cells) | largest clique, kept (cells) | restarts run | hub counts in the SSBN | all cliques (cells) | footprint GB | RSS GB | seconds | difference | status |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| h9-01:case-00:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.8e-08 | ok |
| h9-01:case-00:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-01:case-00:1 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-01:case-00:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 96 | 0.18 | 0.27 | 1 | 3.5e-08 | ok |
| h9-01:case-00:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-01:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.26 | 1 | 3.4e-08 | ok |
| h9-01:case-00:3 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-01:case-00:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.24 | 1 | 6.5e-08 | ok |
| h9-01:case-00:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 84 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-01:case-00:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 154 | 0.18 | 0.23 | 1 | 8.3e-08 | ok |
| h9-01:case-01:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-01:case-01:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-01:case-01:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 154 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-01:case-01:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 3 families | 334 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-01:case-01:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 30 | 0.19 | 0.25 | 1 | 1.0e-08 | ok |
| h9-01:case-01:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 78 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-01:case-01:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-01:case-01:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 408 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-01:case-01:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 184 | 0.18 | 0.22 | 1 | 2.5e-08 | ok |
| h9-01:case-01:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 198 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-01:case-02:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.19 | 0.24 | 1 | 1.1e-08 | ok |
| h9-01:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.24 | 1 | 7.0e-08 | ok |
| h9-01:case-02:1 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-01:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-01:case-02:2 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-01:case-02:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-01:case-02:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-01:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-01:case-02:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-01:case-02:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-01:case-03:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-01:case-03:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-01:case-03:1 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 1,074 | 0.18 | 0.23 | 1 | 6.3e-08 | ok |
| h9-01:case-03:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 642 | 0.18 | 0.25 | 1 | 6.5e-08 | ok |
| h9-01:case-03:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-01:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 52 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-01:case-03:3 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-01:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-01:case-03:4 | direct | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 1,690 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-01:case-03:4 | hub (secondary) | descendant | 192 | 192 | 0 | 4 nodes, 3 families | 1,410 | 0.19 | 0.23 | 1 | 8.0e-08 | ok |
| h9-01:case-04:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-01:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-01:case-04:1 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.25 | 1 | 7.3e-08 | ok |
| h9-01:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 7.3e-08 | ok |
| h9-01:case-04:2 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.25 | 1 | 3.6e-08 | ok |
| h9-01:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-01:case-04:3 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 100 | 0.19 | 0.23 | 1 | 9.1e-08 | ok |
| h9-01:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.22 | 1 | 1.3e-09 | ok |
| h9-01:case-04:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 100 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-01:case-04:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-01:case-05:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-01:case-05:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-01:case-05:1 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 7.3e-08 | ok |
| h9-01:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 7.3e-08 | ok |
| h9-01:case-05:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-01:case-05:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-01:case-05:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 290 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-01:case-05:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 3 families | 462 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-01:case-05:4 | direct | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-01:case-05:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 30 | 0.19 | 0.25 | 1 | 2.6e-08 | ok |
| h9-01:case-06:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-01:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-01:case-06:1 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-01:case-06:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-01:case-06:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-01:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 52 | 0.19 | 0.24 | 1 | 1.4e-08 | ok |
| h9-01:case-06:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 380 | 0.19 | 0.23 | 1 | 2.0e-08 | ok |
| h9-01:case-06:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 538 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-01:case-06:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 320 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-01:case-06:4 | hub (secondary) | descendant | 192 | 192 | 0 | 2 nodes, 2 families | 408 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-01:case-07:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.17 | 0.22 | 1 | 2.6e-08 | ok |
| h9-01:case-07:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-01:case-07:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 100 | 0.18 | 0.23 | 1 | 7.0e-08 | ok |
| h9-01:case-07:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-01:case-07:2 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-01:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-01:case-07:3 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-01:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-01:case-07:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 298 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-01:case-07:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 372 | 0.19 | 0.24 | 1 | 2.3e-08 | ok |
| h9-01:case-08:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.19 | 0.25 | 1 | 2.6e-08 | ok |
| h9-01:case-08:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-01:case-08:1 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-01:case-08:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-01:case-08:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-01:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-01:case-08:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 100 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-01:case-08:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.19 | 0.24 | 1 | 7.7e-08 | ok |
| h9-01:case-08:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-01:case-08:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-01:case-09:0 | direct | all_causes | 72 | 72 | 0 | 0 nodes, 0 families | 96 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-01:case-09:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 144 | 0.19 | 0.25 | 1 | 5.0e-08 | ok |
| h9-01:case-09:1 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-01:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-01:case-09:2 | direct | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-01:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-01:case-09:3 | direct | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-01:case-09:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-01:case-09:4 | direct | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 4.4e-09 | ok |
| h9-01:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.26 | 1 | 4.4e-09 | ok |
| h9-02:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 1.6e-08 | ok |
| h9-02:case-00:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-02:case-00:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-02:case-00:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-02:case-00:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-02:case-00:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 40 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-02:case-00:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-02:case-00:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.24 | 1 | 8.2e-08 | ok |
| h9-02:case-00:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 5.2e-09 | ok |
| h9-02:case-00:4 | hub (secondary) | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.19 | 0.24 | 1 | 2.7e-08 | ok |
| h9-02:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.23 | 1 | 7.7e-08 | ok |
| h9-02:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 2 nodes, 1 families | 44 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-02:case-01:1 | direct | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-02:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-02:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-02:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 2.8e-08 | ok |
| h9-02:case-01:3 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.25 | 1 | 3.5e-08 | ok |
| h9-02:case-01:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-02:case-01:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-02:case-01:4 | hub (secondary) | descendant | 8 | 8 | 0 | 2 nodes, 1 families | 44 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-02:case-02:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 4.1e-09 | ok |
| h9-02:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 4.1e-09 | ok |
| h9-02:case-02:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-02:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-02:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.3e-09 | ok |
| h9-02:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.3e-09 | ok |
| h9-02:case-02:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-02:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-02:case-02:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-02:case-02:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-02:case-03:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.25 | 1 | 7.7e-08 | ok |
| h9-02:case-03:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-02:case-03:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.20 | 1 | 9.6e-09 | ok |
| h9-02:case-03:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 9.6e-09 | ok |
| h9-02:case-03:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-02:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-02:case-03:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.23 | 1 | 5.9e-08 | ok |
| h9-02:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.25 | 1 | 1.2e-07 | ok |
| h9-02:case-03:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.25 | 1 | 5.4e-08 | ok |
| h9-02:case-03:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.17 | 0.24 | 1 | 5.3e-09 | ok |
| h9-02:case-04:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.6e-09 | ok |
| h9-02:case-04:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 1.6e-09 | ok |
| h9-02:case-04:1 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 9.6e-09 | ok |
| h9-02:case-04:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 9.6e-09 | ok |
| h9-02:case-04:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-02:case-04:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.19 | 0.25 | 1 | 3.0e-09 | ok |
| h9-02:case-04:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-02:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.23 | 1 | 3.5e-08 | ok |
| h9-02:case-04:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-02:case-04:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 52 | 0.18 | 0.23 | 1 | 6.1e-08 | ok |
| h9-02:case-05:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-02:case-05:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-02:case-05:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 552 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-02:case-05:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.19 | 0.26 | 1 | 1.4e-07 | ok |
| h9-02:case-05:2 | direct | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-02:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.19 | 0.24 | 1 | 2.9e-08 | ok |
| h9-02:case-05:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 524 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-02:case-05:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 98 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-02:case-05:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 552 | 0.18 | 0.24 | 1 | 1.6e-09 | ok |
| h9-02:case-05:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.18 | 0.23 | 1 | 1.6e-09 | ok |
| h9-02:case-06:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-02:case-06:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.22 | 1 | 1.8e-08 | ok |
| h9-02:case-06:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-02:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 2 nodes, 1 families | 44 | 0.19 | 0.23 | 1 | 2.2e-08 | ok |
| h9-02:case-06:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-02:case-06:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.26 | 1 | 3.6e-08 | ok |
| h9-02:case-06:3 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 140 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-02:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.25 | 1 | 2.4e-07 | ok |
| h9-02:case-06:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-02:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.23 | 1 | 4.4e-08 | ok |
| h9-02:case-07:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-02:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-02:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.21 | 1 | 2.8e-08 | ok |
| h9-02:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-02:case-07:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-02:case-07:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-02:case-07:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-02:case-07:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.19 | 0.24 | 1 | 1.8e-08 | ok |
| h9-02:case-07:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.19 | 0.24 | 1 | 4.6e-08 | ok |
| h9-02:case-07:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-02:case-08:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-02:case-08:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-02:case-08:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.24 | 1 | 5.7e-08 | ok |
| h9-02:case-08:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.23 | 1 | 3.0e-09 | ok |
| h9-02:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 2.8e-08 | ok |
| h9-02:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-02:case-08:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-02:case-08:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-02:case-08:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.25 | 1 | 4.1e-08 | ok |
| h9-02:case-08:4 | hub (secondary) | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-02:case-09:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-02:case-09:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-02:case-09:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 9.7e-08 | ok |
| h9-02:case-09:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-02:case-09:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-02:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-02:case-09:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-02:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-02:case-09:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-02:case-09:4 | hub (secondary) | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-00:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-00:1 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 306 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-03:case-00:1 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 3 nodes, 2 families | 768 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-03:case-00:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,190 | 0.18 | 0.24 | 1 | 2.5e-09 | ok |
| h9-03:case-00:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 892 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-03:case-00:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,330 | 0.18 | 0.23 | 1 | 1.0e-07 | ok |
| h9-03:case-00:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,286 | 0.19 | 0.24 | 1 | 4.1e-08 | ok |
| h9-03:case-00:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-03:case-00:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 3.0e-08 | ok |
| h9-03:case-01:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 144 | 0.18 | 0.23 | 1 | 2.0e-09 | ok |
| h9-03:case-01:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 128 | 0.18 | 0.22 | 1 | 6.0e-08 | ok |
| h9-03:case-01:1 | direct | hidden_cause, with evidence | 17,496 | 17,496 | 0 | 0 nodes, 0 families | 17,708 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-03:case-01:1 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 3 nodes, 2 families | 958 | 0.18 | 0.22 | 1 | 1.3e-07 | ok |
| h9-03:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-01:3 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-03:case-01:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-03:case-01:4 | direct | descendant | 17,496 | 17,496 | 0 | 0 nodes, 0 families | 17,686 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-03:case-01:4 | hub (secondary) | descendant | 384 | 384 | 0 | 3 nodes, 2 families | 936 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-03:case-02:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 2.8e-08 | ok |
| h9-03:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-03:case-02:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-03:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-03:case-02:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-03:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-03:case-02:3 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-03:case-02:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-03:case-02:4 | direct | descendant | 17,496 | 17,496 | 0 | 0 nodes, 0 families | 17,886 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-03:case-02:4 | hub (secondary) | descendant | 384 | 384 | 0 | 3 nodes, 2 families | 1,030 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-03:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 7.3e-09 | ok |
| h9-03:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 7.3e-09 | ok |
| h9-03:case-03:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.22 | 1 | 2.4e-08 | ok |
| h9-03:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.26 | 1 | 2.4e-08 | ok |
| h9-03:case-03:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-03:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-03:3 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,990 | 0.18 | 0.41 | 1 | 1.0e-07 | ok |
| h9-03:case-03:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,728 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-03:case-03:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,158 | 0.19 | 0.23 | 1 | 3.2e-08 | ok |
| h9-03:case-03:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 860 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-03:case-04:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-03:case-04:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-03:case-04:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-03:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-03:case-04:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,338 | 0.18 | 0.25 | 1 | 6.1e-08 | ok |
| h9-03:case-04:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,288 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-03:case-04:3 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 27,416 | 0.18 | 0.40 | 1 | 3.7e-08 | ok |
| h9-03:case-04:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 2,114 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-03:case-04:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-03:case-04:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-05:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-03:case-05:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 2 nodes, 1 families | 188 | 0.18 | 0.26 | 1 | 2.1e-08 | ok |
| h9-03:case-05:1 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-03:case-05:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 5.3e-08 | ok |
| h9-03:case-05:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 8.9e-09 | ok |
| h9-03:case-05:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.22 | 1 | 8.9e-09 | ok |
| h9-03:case-05:3 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-03:case-05:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.19 | 0.23 | 1 | 1.2e-08 | ok |
| h9-03:case-05:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-03:case-05:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-03:case-06:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-03:case-06:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 2.4e-08 | ok |
| h9-03:case-06:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-06:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-03:case-06:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-03:case-06:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 156 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-03:case-06:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 642 | 0.19 | 0.24 | 1 | 3.9e-08 | ok |
| h9-03:case-06:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-03:case-06:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-03:case-07:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,134 | 0.18 | 0.24 | 1 | 2.5e-09 | ok |
| h9-03:case-07:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 834 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-03:case-07:1 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 53,232 | 0.18 | 0.39 | 1 | 1.0e-07 | ok |
| h9-03:case-07:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,546 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-03:case-07:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-03:case-07:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-03:case-07:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-03:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-03:case-07:4 | direct | descendant | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 53,248 | 0.18 | 0.39 | 1 | 4.5e-08 | ok |
| h9-03:case-07:4 | hub (secondary) | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,562 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-03:case-08:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-03:case-08:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 96 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-03:case-08:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 14,220 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-03:case-08:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,440 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-03:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-03:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-08:3 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 26,860 | 0.18 | 0.39 | 1 | 3.6e-08 | ok |
| h9-03:case-08:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,868 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-03:case-08:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,354 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-03:case-08:4 | hub (secondary) | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,304 | 0.18 | 0.25 | 1 | 4.9e-08 | ok |
| h9-03:case-09:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,134 | 0.18 | 0.24 | 1 | 2.5e-09 | ok |
| h9-03:case-09:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 834 | 0.18 | 0.24 | 1 | 5.7e-08 | ok |
| h9-03:case-09:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-03:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-03:case-09:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 1.3e-08 | ok |
| h9-03:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.26 | 1 | 1.3e-08 | ok |
| h9-03:case-09:3 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-03:case-09:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.24 | 1 | 4.2e-08 | ok |
| h9-03:case-09:4 | direct | descendant | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 26,416 | 0.18 | 0.40 | 1 | 7.3e-08 | ok |
| h9-03:case-09:4 | hub (secondary) | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,206 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-04:case-00:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-04:case-00:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-04:case-00:1 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 510 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-04:case-00:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 282 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-04:case-00:2 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.25 | 1 | 7.5e-09 | ok |
| h9-04:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.19 | 0.25 | 1 | 7.5e-09 | ok |
| h9-04:case-00:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.22 | 1 | 6.5e-09 | ok |
| h9-04:case-00:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-00:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-04:case-00:4 | hub (secondary) | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-04:case-01:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.23 | 1 | 5.0e-09 | ok |
| h9-04:case-01:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 5.0e-09 | ok |
| h9-04:case-01:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-04:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-01:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 21 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-04:case-01:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 21 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-04:case-01:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 7.1e-08 | ok |
| h9-04:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 7.1e-08 | ok |
| h9-04:case-01:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,398 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-04:case-01:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.19 | 0.25 | 1 | 3.6e-08 | ok |
| h9-04:case-02:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-04:case-02:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-04:case-02:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-04:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-04:case-02:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-02:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-04:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.22 | 1 | 6.1e-08 | ok |
| h9-04:case-02:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 4.5e-08 | ok |
| h9-04:case-02:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.19 | 0.23 | 1 | 1.5e-08 | ok |
| h9-04:case-03:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.26 | 1 | 6.5e-09 | ok |
| h9-04:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-03:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.25 | 1 | 8.5e-08 | ok |
| h9-04:case-03:1 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.19 | 0.24 | 1 | 8.5e-08 | ok |
| h9-04:case-03:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-04:case-03:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-03:4 | direct | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-04:case-03:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-04:case-04:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 5.0e-09 | ok |
| h9-04:case-04:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 5.0e-09 | ok |
| h9-04:case-04:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-04:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-04:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 3.5e-08 | ok |
| h9-04:case-04:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-04:4 | direct | descendant | 324 | 324 | 0 | 0 nodes, 0 families | 498 | 0.18 | 0.23 | 1 | 6.1e-08 | ok |
| h9-04:case-04:4 | hub (secondary) | descendant | 324 | 324 | 0 | 0 nodes, 0 families | 498 | 0.18 | 0.23 | 1 | 6.1e-08 | ok |
| h9-04:case-05:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 5.0e-09 | ok |
| h9-04:case-05:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 5.0e-09 | ok |
| h9-04:case-05:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-04:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-04:case-05:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-04:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 2.7e-08 | ok |
| h9-04:case-05:3 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.19 | 0.24 | 1 | 3.1e-08 | ok |
| h9-04:case-05:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 96 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-04:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 7.0e-08 | ok |
| h9-04:case-05:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 94 | 0.18 | 0.22 | 1 | 4.9e-08 | ok |
| h9-04:case-06:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-04:case-06:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.23 | 1 | 1.7e-08 | ok |
| h9-04:case-06:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-06:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-04:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-04:case-06:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-06:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-04:case-06:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-04:case-07:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 7.0e-10 | ok |
| h9-04:case-07:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 7.0e-10 | ok |
| h9-04:case-07:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-04:case-07:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-07:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 186 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-04:case-07:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 180 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-04:case-07:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-04:case-07:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-04:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.27 | 1 | 2.0e-08 | ok |
| h9-04:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-08:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 3.5e-08 | ok |
| h9-04:case-08:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-04:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-08:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-08:4 | direct | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-04:case-08:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-04:case-09:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.26 | 1 | 5.1e-08 | ok |
| h9-04:case-09:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 5.1e-08 | ok |
| h9-04:case-09:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-04:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-09:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 3.5e-08 | ok |
| h9-04:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.23 | 1 | 3.5e-08 | ok |
| h9-04:case-09:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 114 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-04:case-09:3 | hub (secondary) | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 114 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-04:case-09:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 4.3e-09 | ok |
| h9-04:case-09:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.3e-09 | ok |
| h9-05:case-00:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-05:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.19 | 0.24 | 1 | 4.4e-08 | ok |
| h9-05:case-00:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 478 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-05:case-00:1 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 8 nodes, 3 families | 794 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-05:case-00:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 14,808 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-05:case-00:2 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 1 nodes, 1 families | 14,682 | 0.18 | 0.23 | 1 | 9.4e-08 | ok |
| h9-05:case-00:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 96 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-05:case-00:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 4 nodes, 3 families | 200 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-05:case-00:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 46 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-05:case-00:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 106 | 0.19 | 0.23 | 1 | 3.6e-08 | ok |
| h9-05:case-01:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-05:case-01:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 1.5e-08 | ok |
| h9-05:case-01:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-05:case-01:1 | hub (secondary) | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-05:case-01:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-05:case-01:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-05:case-01:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 76 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-05:case-01:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 76 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-05:case-01:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 90 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-05:case-01:4 | hub (secondary) | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 90 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-05:case-02:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-05:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-05:case-02:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 46 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-05:case-02:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 106 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-05:case-02:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-05:case-02:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-05:case-02:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-05:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-05:case-02:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-05:case-02:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-05:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-05:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 1.5e-08 | ok |
| h9-05:case-03:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,528 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-05:case-03:1 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 1 nodes, 1 families | 13,798 | 0.19 | 0.24 | 1 | 8.6e-08 | ok |
| h9-05:case-03:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-05:case-03:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-05:case-03:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.20 | 1 | 3.7e-08 | ok |
| h9-05:case-03:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 300 | 0.18 | 0.25 | 1 | 7.5e-09 | ok |
| h9-05:case-03:4 | direct | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.25 | 1 | 6.6e-09 | ok |
| h9-05:case-03:4 | hub (secondary) | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-05:case-04:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-05:case-04:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-05:case-04:1 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,700 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-05:case-04:1 | hub (secondary) | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 2 nodes, 1 families | 4,884 | 0.18 | 0.23 | 1 | 4.4e-08 | ok |
| h9-05:case-04:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 4.7e-08 | ok |
| h9-05:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 4.7e-08 | ok |
| h9-05:case-04:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 252 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-05:case-04:3 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 1 nodes, 1 families | 408 | 0.18 | 0.22 | 1 | 2.5e-08 | ok |
| h9-05:case-04:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,608 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-05:case-04:4 | hub (secondary) | descendant | 4,374 | 4,374 | 0 | 2 nodes, 1 families | 4,792 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-05:case-05:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 7.5e-09 | ok |
| h9-05:case-05:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.25 | 1 | 7.5e-09 | ok |
| h9-05:case-05:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 176 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-05:case-05:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 176 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-05:case-05:2 | direct | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,548 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-05:case-05:2 | hub (secondary) | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 1 nodes, 1 families | 1,704 | 0.19 | 0.25 | 1 | 5.9e-08 | ok |
| h9-05:case-05:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-05:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-05:case-05:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-05:case-05:4 | hub (secondary) | descendant | 12 | 12 | 0 | 3 nodes, 2 families | 108 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-05:case-06:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 1.7e-08 | ok |
| h9-05:case-06:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-05:case-06:1 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.25 | 1 | 9.8e-08 | ok |
| h9-05:case-06:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.23 | 1 | 9.8e-08 | ok |
| h9-05:case-06:2 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 248 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-05:case-06:2 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 2 nodes, 1 families | 344 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-05:case-06:3 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 1,336 | 0.17 | 0.25 | 1 | 2.8e-08 | ok |
| h9-05:case-06:3 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 1 nodes, 1 families | 1,606 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-05:case-06:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.23 | 1 | 6.6e-08 | ok |
| h9-05:case-06:4 | hub (secondary) | descendant | 16 | 16 | 0 | 2 nodes, 1 families | 142 | 0.18 | 0.25 | 1 | 6.6e-08 | ok |
| h9-05:case-07:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-05:case-07:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-05:case-07:1 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-05:case-07:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-05:case-07:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 4.7e-08 | ok |
| h9-05:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-05:case-07:3 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 268 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-05:case-07:3 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 268 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-05:case-07:4 | direct | descendant | 288 | 288 | 0 | 0 nodes, 0 families | 762 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-05:case-07:4 | hub (secondary) | descendant | 108 | 108 | 0 | 2 nodes, 2 families | 736 | 0.18 | 0.23 | 1 | 6.0e-09 | ok |
| h9-05:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-05:case-08:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 64 | 0.19 | 0.25 | 1 | 1.1e-08 | ok |
| h9-05:case-08:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-05:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.22 | 1 | 3.4e-08 | ok |
| h9-05:case-08:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-05:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-05:case-08:3 | direct | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,488 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-05:case-08:3 | hub (secondary) | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,488 | 0.18 | 0.23 | 1 | 6.6e-08 | ok |
| h9-05:case-08:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-05:case-08:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-05:case-09:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-05:case-09:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-05:case-09:1 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.23 | 1 | 5.1e-08 | ok |
| h9-05:case-09:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-05:case-09:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-05:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-05:case-09:3 | direct | hidden_cause, no other evidence | 162 | 162 | 0 | 0 nodes, 0 families | 210 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-05:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 4 nodes, 3 families | 284 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-05:case-09:4 | direct | descendant | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,580 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-05:case-09:4 | hub (secondary) | descendant | 1,458 | 1,458 | 0 | 1 nodes, 1 families | 1,732 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-06:case-00:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-06:case-00:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-06:case-00:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.20 | 1 | 1.3e-08 | ok |
| h9-06:case-00:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-06:case-00:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-06:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.19 | 0.21 | 1 | 3.9e-08 | ok |
| h9-06:case-00:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,400 | 0.97 | 1.13 | 1 | 3.2e-08 | ok |
| h9-06:case-00:3 | hub (secondary) | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,400 | 0.92 | 1.10 | 1 | 3.2e-08 | ok |
| h9-06:case-00:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-06:case-00:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-06:case-01:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-06:case-01:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-06:case-01:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 392 | 0.18 | 0.23 | 1 | 7.4e-08 | ok |
| h9-06:case-01:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.23 | 1 | 1.0e-07 | ok |
| h9-06:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-06:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-06:case-01:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-06:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-01:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 6.2e-09 | ok |
| h9-06:case-01:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 6.2e-09 | ok |
| h9-06:case-02:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-06:case-02:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-06:case-02:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.21 | 1 | 4.6e-08 | ok |
| h9-06:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-06:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-06:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-06:case-02:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-06:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-06:case-02:4 | direct | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 392 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-06:case-02:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 428 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-06:case-03:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 9.9e-09 | ok |
| h9-06:case-03:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 9.9e-09 | ok |
| h9-06:case-03:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.24 | 1 | 1.4e-08 | ok |
| h9-06:case-03:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-06:case-03:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.25 | 1 | 8.0e-08 | ok |
| h9-06:case-03:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-06:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-03:4 | direct | descendant | 65,536 | 65,536 | 0 | 0 nodes, 0 families | 98,312 | 0.18 | 0.40 | 1 | 3.2e-08 | ok |
| h9-06:case-03:4 | hub (secondary) | descendant | 512 | 512 | 0 | 1 nodes, 1 families | 1,140 | 0.18 | 0.23 | 1 | 9.2e-08 | ok |
| h9-06:case-04:0 | direct | all_causes | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,080 | 0.59 | 0.61 | 1 | 2.7e-08 | ok |
| h9-06:case-04:0 | hub (secondary) | all_causes | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,080 | 0.66 | 0.73 | 1 | 2.7e-08 | ok |
| h9-06:case-04:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-06:case-04:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.25 | 1 | 8.0e-08 | ok |
| h9-06:case-04:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-06:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-06:case-04:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-06:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-06:case-04:4 | direct | descendant | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,544 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-06:case-04:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 652 | 0.18 | 0.22 | 1 | 8.3e-08 | ok |
| h9-06:case-05:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 520 | 0.18 | 0.25 | 1 | 7.1e-09 | ok |
| h9-06:case-05:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 100 | 0.18 | 0.23 | 1 | 8.2e-08 | ok |
| h9-06:case-05:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 392 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-06:case-05:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-06:case-05:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-05:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-06:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-06:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.20 | 1 | 1.8e-08 | ok |
| h9-06:case-05:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.25 | 1 | 4.8e-08 | ok |
| h9-06:case-06:0 | direct | all_causes | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,200 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-06:case-06:0 | hub (secondary) | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 260 | 0.18 | 0.22 | 1 | 1.1e-07 | ok |
| h9-06:case-06:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.23 | 1 | 9.1e-09 | ok |
| h9-06:case-06:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 112 | 0.18 | 0.23 | 1 | 9.1e-09 | ok |
| h9-06:case-06:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-06:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-06:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-06:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 6.2e-09 | ok |
| h9-06:case-06:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 6.2e-09 | ok |
| h9-06:case-07:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.23 | 1 | 2.3e-08 | ok |
| h9-06:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.23 | 1 | 5.2e-08 | ok |
| h9-06:case-07:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-06:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-06:case-07:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-06:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 156 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-06:case-07:3 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,544 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-06:case-07:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 260 | 0.18 | 0.26 | 1 | 2.2e-08 | ok |
| h9-06:case-07:4 | direct | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 392 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-06:case-07:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-06:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.20 | 1 | 6.6e-09 | ok |
| h9-06:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-06:case-08:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-06:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-06:case-08:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.20 | 1 | 1.4e-08 | ok |
| h9-06:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-06:case-08:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-08:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 4.2e-08 | ok |
| h9-06:case-08:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.22 | 1 | 4.2e-08 | ok |
| h9-06:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-06:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.20 | 1 | 6.6e-09 | ok |
| h9-06:case-09:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-06:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.19 | 0.24 | 1 | 1.7e-08 | ok |
| h9-06:case-09:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-06:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-06:case-09:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.19 | 0.25 | 1 | 2.9e-08 | ok |
| h9-06:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-06:case-09:4 | direct | descendant | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,544 | 0.18 | 0.23 | 1 | 6.9e-09 | ok |
| h9-06:case-09:4 | hub (secondary) | descendant | 64 | 64 | 0 | 1 nodes, 1 families | 260 | 0.18 | 0.22 | 1 | 2.3e-08 | ok |
| h9-07:case-00:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-07:case-00:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-07:case-00:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 96 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-07:case-00:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 256 | 0.18 | 0.26 | 1 | 4.2e-08 | ok |
| h9-07:case-00:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 552 | 0.19 | 0.25 | 1 | 4.4e-08 | ok |
| h9-07:case-00:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 2 families | 1,920 | 0.18 | 0.26 | 1 | 4.6e-08 | ok |
| h9-07:case-00:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 7,984 | 0.18 | 0.23 | 1 | 9.4e-08 | ok |
| h9-07:case-00:3 | hub (secondary) | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 2 nodes, 1 families | 13,160 | 0.18 | 0.24 | 1 | 6.4e-08 | ok |
| h9-07:case-00:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-07:case-00:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-07:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-07:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.23 | 1 | 2.0e-08 | ok |
| h9-07:case-01:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.0e-08 | ok |
| h9-07:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-07:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 1.4e-08 | ok |
| h9-07:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-07:case-01:3 | direct | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-07:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-07:case-01:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-07:case-01:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-07:case-02:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 8.2e-09 | ok |
| h9-07:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-07:case-02:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-07:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-02:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-07:case-02:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 200 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-07:case-02:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 280 | 0.19 | 0.24 | 1 | 2.7e-08 | ok |
| h9-07:case-02:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 2 families | 1,360 | 0.19 | 0.23 | 1 | 5.9e-08 | ok |
| h9-07:case-02:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-07:case-02:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-07:case-03:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-07:case-03:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-07:case-03:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 416 | 0.18 | 0.24 | 1 | 6.3e-08 | ok |
| h9-07:case-03:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 1,416 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-07:case-03:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 2,416 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-07:case-03:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 5,968 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-07:case-03:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 76 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-07:case-03:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 256 | 0.19 | 0.25 | 1 | 1.8e-08 | ok |
| h9-07:case-03:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-07:case-03:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 160 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-07:case-04:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-07:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-07:case-04:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-04:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-07:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-07:case-04:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 384 | 384 | 0 | 2 nodes, 2 families | 860 | 0.18 | 0.24 | 1 | 1.9e-07 | ok |
| h9-07:case-04:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.6e-08 | ok |
| h9-07:case-04:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 2.6e-08 | ok |
| h9-07:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-07:case-05:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.22 | 1 | 3.4e-08 | ok |
| h9-07:case-05:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 196 | 0.18 | 0.24 | 1 | 2.7e-07 | ok |
| h9-07:case-05:1 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 548 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-07:case-05:2 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-07:case-05:2 | hub (secondary) | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 3.8e-08 | ok |
| h9-07:case-05:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 632 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-07:case-05:3 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 4 nodes, 2 families | 2,480 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-07:case-05:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 84 | 0.19 | 0.24 | 1 | 6.9e-08 | ok |
| h9-07:case-05:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.24 | 1 | 9.6e-09 | ok |
| h9-07:case-06:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-07:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-07:case-06:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-07:case-06:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 368 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-07:case-06:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-07:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 3.6e-08 | ok |
| h9-07:case-06:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 164 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-07:case-06:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 752 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-07:case-06:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.22 | 1 | 5.8e-08 | ok |
| h9-07:case-06:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.19 | 0.23 | 1 | 4.2e-08 | ok |
| h9-07:case-07:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 1 | 2.6e-08 | ok |
| h9-07:case-07:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.25 | 1 | 1.5e-07 | ok |
| h9-07:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-07:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-07:case-07:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 288 | 0.19 | 0.24 | 1 | 2.7e-08 | ok |
| h9-07:case-07:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 1,032 | 0.18 | 0.23 | 1 | 9.2e-08 | ok |
| h9-07:case-07:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-07:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,416 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-07:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 296 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-07:case-07:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 1,040 | 0.18 | 0.24 | 1 | 7.9e-09 | ok |
| h9-07:case-08:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-07:case-08:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-07:case-08:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 9.4e-08 | ok |
| h9-07:case-08:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 104 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-07:case-08:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 1.6e-08 | ok |
| h9-07:case-08:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 168 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-07:case-08:3 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 520 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-07:case-08:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 196 | 0.18 | 0.23 | 1 | 5.2e-08 | ok |
| h9-07:case-08:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 548 | 0.18 | 0.25 | 1 | 5.2e-08 | ok |
| h9-07:case-09:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-07:case-09:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-07:case-09:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.25 | 1 | 5.1e-08 | ok |
| h9-07:case-09:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,176 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-07:case-09:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 328 | 0.18 | 0.24 | 1 | 5.4e-08 | ok |
| h9-07:case-09:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,808 | 0.19 | 0.24 | 1 | 2.4e-08 | ok |
| h9-07:case-09:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.26 | 1 | 1.6e-08 | ok |
| h9-07:case-09:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,304 | 0.19 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-09:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 124 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-07:case-09:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 392 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-08:case-00:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.4e-08 | ok |
| h9-08:case-00:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.23 | 1 | 4.4e-08 | ok |
| h9-08:case-00:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-08:case-00:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-08:case-00:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 136 | 0.17 | 0.24 | 1 | 5.4e-08 | ok |
| h9-08:case-00:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 204 | 0.18 | 0.26 | 1 | 5.4e-08 | ok |
| h9-08:case-00:3 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-08:case-00:3 | hub (secondary) | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-08:case-00:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-08:case-00:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.24 | 1 | 1.8e-08 | ok |
| h9-08:case-01:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 80 | 0.19 | 0.23 | 1 | 2.3e-08 | ok |
| h9-08:case-01:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 240 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-08:case-01:1 | direct | hidden_cause, no other evidence | 72 | 72 | 0 | 0 nodes, 0 families | 375 | 0.18 | 0.22 | 1 | 5.0e-08 | ok |
| h9-08:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 108 | 108 | 0 | 2 nodes, 2 families | 656 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-08:case-01:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 1 | 2.6e-09 | ok |
| h9-08:case-01:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.6e-09 | ok |
| h9-08:case-01:3 | direct | hidden_cause, no other evidence | 288 | 288 | 0 | 0 nodes, 0 families | 858 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-08:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 288 | 288 | 0 | 2 nodes, 2 families | 1,284 | 0.18 | 0.24 | 1 | 9.2e-09 | ok |
| h9-08:case-01:4 | direct | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-08:case-01:4 | hub (secondary) | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-08:case-02:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 5.7e-08 | ok |
| h9-08:case-02:0 | hub (secondary) | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.25 | 1 | 6.2e-08 | ok |
| h9-08:case-02:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 180 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-08:case-02:1 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 180 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-08:case-02:2 | direct | hidden_cause, with evidence | 216 | 216 | 0 | 0 nodes, 0 families | 966 | 0.18 | 0.22 | 1 | 9.5e-08 | ok |
| h9-08:case-02:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 918 | 0.18 | 0.24 | 1 | 9.5e-08 | ok |
| h9-08:case-02:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-08:case-02:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 94 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-08:case-02:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-08:case-02:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-08:case-03:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-03:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-03:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 5.4e-08 | ok |
| h9-08:case-03:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 5.4e-08 | ok |
| h9-08:case-03:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-08:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 4.6e-09 | ok |
| h9-08:case-03:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-08:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-08:case-03:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-08:case-03:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.24 | 1 | 3.7e-08 | ok |
| h9-08:case-04:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-08:case-04:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-08:case-04:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-08:case-04:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 320 | 0.19 | 0.23 | 1 | 4.3e-08 | ok |
| h9-08:case-04:2 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-08:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-08:case-04:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 150 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-08:case-04:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 318 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-08:case-04:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-08:case-04:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-08:case-05:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-05:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-05:1 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-08:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-05:2 | direct | hidden_cause, with evidence | 432 | 432 | 0 | 0 nodes, 0 families | 1,414 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-08:case-05:2 | hub (secondary) | hidden_cause, with evidence | 288 | 288 | 0 | 2 nodes, 2 families | 1,442 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-08:case-05:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-08:case-05:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-08:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-08:case-05:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-08:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-08:case-06:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-08:case-06:1 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.22 | 1 | 3.3e-08 | ok |
| h9-08:case-06:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-08:case-06:2 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-08:case-06:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-08:case-06:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-08:case-06:3 | hub (secondary) | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-08:case-06:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-06:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-08:case-07:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-08:case-07:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-08:case-07:1 | direct | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 322 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-08:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 96 | 96 | 0 | 2 nodes, 2 families | 608 | 0.19 | 0.26 | 1 | 1.5e-08 | ok |
| h9-08:case-07:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-08:case-07:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-08:case-07:3 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.26 | 1 | 5.5e-08 | ok |
| h9-08:case-07:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 204 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-08:case-07:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 38 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-08:case-07:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 5.4e-09 | ok |
| h9-08:case-08:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.26 | 1 | 8.0e-09 | ok |
| h9-08:case-08:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.22 | 1 | 8.0e-09 | ok |
| h9-08:case-08:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.6e-09 | ok |
| h9-08:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.6e-09 | ok |
| h9-08:case-08:2 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-08:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-08:case-08:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.6e-09 | ok |
| h9-08:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 4.6e-09 | ok |
| h9-08:case-08:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-08:case-08:4 | hub (secondary) | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 130 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-08:case-09:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-08:case-09:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-08:case-09:1 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-08:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-08:case-09:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-08:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.6e-09 | ok |
| h9-08:case-09:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 678 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-08:case-09:3 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 2 families | 558 | 0.18 | 0.25 | 1 | 3.6e-08 | ok |
| h9-08:case-09:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-08:case-09:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-09:case-00:0 | direct | all_causes | 64 | 64 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-09:case-00:0 | hub (secondary) | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 248 | 0.18 | 0.25 | 1 | 1.5e-07 | ok |
| h9-09:case-00:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-09:case-00:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 218 | 0.18 | 0.24 | 1 | 2.4e-07 | ok |
| h9-09:case-00:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,832 | 0.18 | 0.39 | 1 | 9.1e-08 | ok |
| h9-09:case-00:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 4 nodes, 2 families | 688 | 0.18 | 0.23 | 1 | 6.8e-08 | ok |
| h9-09:case-00:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 8.8e-09 | ok |
| h9-09:case-00:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.26 | 1 | 5.1e-08 | ok |
| h9-09:case-00:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,912 | 0.18 | 0.41 | 1 | 3.9e-08 | ok |
| h9-09:case-00:4 | hub (secondary) | descendant | 384 | 384 | 0 | 3 nodes, 2 families | 1,024 | 0.18 | 0.25 | 1 | 8.1e-08 | ok |
| h9-09:case-01:0 | direct | all_causes | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,112 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-09:case-01:0 | hub (secondary) | all_causes | 384 | 384 | 0 | 4 nodes, 2 families | 2,828 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-09:case-01:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 116 | 0.18 | 0.22 | 1 | 4.4e-08 | ok |
| h9-09:case-01:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 184 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-09:case-01:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-09:case-01:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-09:case-01:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 6.7e-08 | ok |
| h9-09:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.25 | 1 | 1.7e-07 | ok |
| h9-09:case-01:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,208 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-09:case-01:4 | hub (secondary) | descendant | 96 | 96 | 0 | 3 nodes, 2 families | 736 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-09:case-02:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 560 | 0.18 | 0.25 | 1 | 5.7e-08 | ok |
| h9-09:case-02:0 | hub (secondary) | all_causes | 1,536 | 1,536 | 0 | 8 nodes, 2 families | 2,384 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-09:case-02:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 6.6e-08 | ok |
| h9-09:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-09:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 7.6e-09 | ok |
| h9-09:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.22 | 1 | 5.6e-08 | ok |
| h9-09:case-02:3 | direct | hidden_cause, with evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 2,496 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-09:case-02:3 | hub (secondary) | hidden_cause, with evidence | 6,144 | 6,144 | 0 | 4 nodes, 2 families | 9,490 | 0.18 | 0.24 | 1 | 4.2e-07 | ok |
| h9-09:case-02:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,208 | 0.19 | 0.24 | 1 | 4.5e-08 | ok |
| h9-09:case-02:4 | hub (secondary) | descendant | 192 | 192 | 0 | 3 nodes, 2 families | 336 | 0.19 | 0.25 | 1 | 1.6e-07 | ok |
| h9-09:case-03:0 | direct | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,808 | 0.19 | 0.41 | 1 | 6.2e-08 | ok |
| h9-09:case-03:0 | hub (secondary) | all_causes | 384 | 384 | 0 | 4 nodes, 2 families | 3,072 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-09:case-03:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-09:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-09:case-03:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,828 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-09:case-03:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 3 nodes, 2 families | 698 | 0.19 | 0.24 | 1 | 2.9e-08 | ok |
| h9-09:case-03:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-09:case-03:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-09:case-03:4 | direct | descendant | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 33,456 | 0.18 | 0.39 | 1 | 8.5e-08 | ok |
| h9-09:case-03:4 | hub (secondary) | descendant | 384 | 384 | 0 | 4 nodes, 2 families | 1,498 | 0.18 | 0.25 | 1 | 9.4e-08 | ok |
| h9-09:case-04:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.23 | 1 | 6.9e-08 | ok |
| h9-09:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 96 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-09:case-04:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-09:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.19 | 0.27 | 1 | 1.1e-07 | ok |
| h9-09:case-04:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 4.8e-09 | ok |
| h9-09:case-04:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.19 | 0.24 | 1 | 5.5e-08 | ok |
| h9-09:case-04:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.23 | 1 | 6.4e-08 | ok |
| h9-09:case-04:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 436 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-09:case-04:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.24 | 1 | 7.8e-08 | ok |
| h9-09:case-04:4 | hub (secondary) | descendant | 32 | 32 | 0 | 3 nodes, 2 families | 192 | 0.18 | 0.26 | 1 | 1.0e-07 | ok |
| h9-09:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-09:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-09:case-05:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.22 | 1 | 9.5e-08 | ok |
| h9-09:case-05:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 218 | 0.18 | 0.24 | 1 | 1.4e-07 | ok |
| h9-09:case-05:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 460 | 0.18 | 0.24 | 1 | 9.1e-09 | ok |
| h9-09:case-05:2 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 3 nodes, 2 families | 3,676 | 0.19 | 0.24 | 1 | 9.1e-09 | ok |
| h9-09:case-05:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 76 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-09:case-05:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 4 nodes, 2 families | 206 | 0.18 | 0.23 | 1 | 8.8e-08 | ok |
| h9-09:case-05:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-09:case-05:4 | hub (secondary) | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 80 | 0.19 | 0.23 | 1 | 6.7e-08 | ok |
| h9-09:case-06:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.23 | 1 | 1.8e-08 | ok |
| h9-09:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-09:case-06:1 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-09:case-06:1 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.26 | 1 | 2.8e-08 | ok |
| h9-09:case-06:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-09:case-06:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 142 | 0.18 | 0.26 | 1 | 1.2e-07 | ok |
| h9-09:case-06:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-09:case-06:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.19 | 0.26 | 1 | 3.4e-08 | ok |
| h9-09:case-06:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-09:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.25 | 1 | 1.0e-07 | ok |
| h9-09:case-07:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 7.1e-08 | ok |
| h9-09:case-07:0 | hub (secondary) | all_causes | 576 | 576 | 0 | 5 nodes, 2 families | 2,576 | 0.18 | 0.26 | 1 | 1.2e-08 | ok |
| h9-09:case-07:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 284 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-09:case-07:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 308 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-09:case-07:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 584 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-09:case-07:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 478 | 0.18 | 0.26 | 1 | 1.1e-07 | ok |
| h9-09:case-07:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 84 | 0.18 | 0.23 | 1 | 8.3e-08 | ok |
| h9-09:case-07:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 154 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-09:case-07:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 960 | 0.18 | 0.26 | 1 | 2.0e-09 | ok |
| h9-09:case-07:4 | hub (secondary) | descendant | 576 | 576 | 0 | 4 nodes, 2 families | 1,620 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-09:case-08:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 24 | 0.19 | 0.23 | 1 | 1.0e-08 | ok |
| h9-09:case-08:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 54 | 0.19 | 0.24 | 1 | 1.3e-07 | ok |
| h9-09:case-08:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 584 | 0.18 | 0.24 | 1 | 6.1e-08 | ok |
| h9-09:case-08:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 364 | 0.18 | 0.23 | 1 | 5.8e-08 | ok |
| h9-09:case-08:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-09:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 164 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-09:case-08:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-09:case-08:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-09:case-08:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-09:case-08:4 | hub (secondary) | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 44 | 0.17 | 0.26 | 1 | 2.5e-08 | ok |
| h9-09:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-09:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.25 | 1 | 1.2e-07 | ok |
| h9-09:case-09:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 172 | 0.18 | 0.25 | 1 | 4.7e-08 | ok |
| h9-09:case-09:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 3 nodes, 2 families | 222 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-09:case-09:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 124 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-09:case-09:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 4 nodes, 2 families | 210 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-09:case-09:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.23 | 1 | 6.6e-08 | ok |
| h9-09:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.19 | 0.24 | 1 | 6.6e-08 | ok |
| h9-09:case-09:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.22 | 1 | 2.6e-08 | ok |
| h9-09:case-09:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.25 | 1 | 4.8e-08 | ok |
| h9-10:case-00:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-10:case-00:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-10:case-00:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 194 | 0.18 | 0.23 | 1 | 6.1e-08 | ok |
| h9-10:case-00:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 194 | 0.19 | 0.24 | 1 | 6.1e-08 | ok |
| h9-10:case-00:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.21 | 1 | 8.1e-08 | ok |
| h9-10:case-00:2 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-10:case-00:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-10:case-00:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.24 | 1 | 7.4e-09 | ok |
| h9-10:case-00:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,108 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-10:case-00:4 | hub (secondary) | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,108 | 0.18 | 0.22 | 1 | 4.4e-08 | ok |
| h9-10:case-01:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.25 | 1 | 5.5e-09 | ok |
| h9-10:case-01:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 5.5e-09 | ok |
| h9-10:case-01:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 166 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-10:case-01:1 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 166 | 0.18 | 0.22 | 1 | 4.2e-08 | ok |
| h9-10:case-01:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-01:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 172 | 0.18 | 0.24 | 1 | 9.7e-08 | ok |
| h9-10:case-01:3 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 172 | 0.18 | 0.22 | 1 | 9.7e-08 | ok |
| h9-10:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.22 | 1 | 5.4e-08 | ok |
| h9-10:case-01:4 | hub (secondary) | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-02:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 5.5e-09 | ok |
| h9-10:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 5.5e-09 | ok |
| h9-10:case-02:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 6.0e-08 | ok |
| h9-10:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-10:case-02:2 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,564 | 1.09 | 1.14 | 1 | 6.1e-09 | ok |
| h9-10:case-02:2 | hub (secondary) | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,564 | 1.05 | 1.12 | 1 | 6.1e-09 | ok |
| h9-10:case-02:3 | direct | hidden_cause, no other evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,466 | 0.18 | 0.23 | 1 | 1.4e-07 | ok |
| h9-10:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,466 | 0.18 | 0.25 | 1 | 1.4e-07 | ok |
| h9-10:case-02:4 | direct | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,132 | 1.05 | 1.05 | 1 | 8.3e-08 | ok |
| h9-10:case-02:4 | hub (secondary) | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,132 | 0.98 | 1.11 | 1 | 8.3e-08 | ok |
| h9-10:case-03:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-10:case-03:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-10:case-03:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-10:case-03:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.19 | 0.22 | 1 | 1.3e-08 | ok |
| h9-10:case-03:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-10:case-03:2 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-10:case-03:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 140 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-10:case-03:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.22 | 1 | 4.7e-08 | ok |
| h9-10:case-03:4 | direct | descendant | 12,288 | 12,288 | 0 | 0 nodes, 0 families | 20,540 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-10:case-03:4 | hub (secondary) | descendant | 12,288 | 12,288 | 0 | 0 nodes, 0 families | 20,540 | 0.19 | 0.24 | 1 | 2.0e-08 | ok |
| h9-10:case-04:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-10:case-04:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 2.0e-08 | ok |
| h9-10:case-04:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-04:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-04:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-04:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,504 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-10:case-04:4 | hub (secondary) | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,504 | 0.18 | 0.22 | 1 | 1.0e-08 | ok |
| h9-10:case-05:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 1.2e-08 | ok |
| h9-10:case-05:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 1.2e-08 | ok |
| h9-10:case-05:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 3.9e-08 | ok |
| h9-10:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-05:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-05:3 | direct | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-05:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-10:case-05:4 | direct | descendant | 3,072 | 3,072 | 0 | 0 nodes, 0 families | 5,180 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-10:case-05:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 0 nodes, 0 families | 5,180 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-10:case-06:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-10:case-06:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-10:case-06:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 140 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-10:case-06:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-10:case-06:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 3.9e-08 | ok |
| h9-10:case-06:3 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 490 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-10:case-06:3 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 490 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-10:case-06:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 528 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-10:case-06:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 102 | 0.18 | 0.23 | 1 | 7.0e-08 | ok |
| h9-10:case-07:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-10:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.25 | 1 | 6.7e-08 | ok |
| h9-10:case-07:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 6.0e-08 | ok |
| h9-10:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-10:case-07:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 3.9e-08 | ok |
| h9-10:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-07:3 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,966 | 0.18 | 0.25 | 1 | 9.0e-08 | ok |
| h9-10:case-07:3 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,966 | 0.18 | 0.23 | 1 | 9.0e-08 | ok |
| h9-10:case-07:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-10:case-07:4 | hub (secondary) | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.23 | 1 | 4.2e-08 | ok |
| h9-10:case-08:0 | direct | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.22 | 1 | 2.2e-08 | ok |
| h9-10:case-08:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-10:case-08:1 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,504 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-10:case-08:1 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,504 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-10:case-08:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-08:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-08:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,450 | 0.17 | 0.22 | 1 | 4.0e-08 | ok |
| h9-10:case-08:4 | hub (secondary) | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,450 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-10:case-09:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 58 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-10:case-09:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-10:case-09:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.21 | 1 | 3.9e-08 | ok |
| h9-10:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-09:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 82 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-10:case-09:2 | hub (secondary) | hidden_cause, with evidence | 54 | 54 | 0 | 1 nodes, 1 families | 94 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-10:case-09:3 | direct | hidden_cause, with evidence | 192 | 192 | 0 | 0 nodes, 0 families | 380 | 0.18 | 0.22 | 1 | 3.2e-08 | ok |
| h9-10:case-09:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 0 nodes, 0 families | 380 | 0.19 | 0.23 | 1 | 3.2e-08 | ok |
| h9-10:case-09:4 | direct | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 514 | 0.18 | 0.22 | 1 | 3.2e-09 | ok |
| h9-10:case-09:4 | hub (secondary) | descendant | 486 | 486 | 0 | 1 nodes, 1 families | 526 | 0.18 | 0.23 | 1 | 3.2e-09 | ok |
| h9-11:case-00:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 52 | 0.19 | 0.23 | 1 | 4.0e-08 | ok |
| h9-11:case-00:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 112 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-11:case-00:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 5.2e-08 | ok |
| h9-11:case-00:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-11:case-00:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-11:case-00:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.25 | 1 | 5.0e-08 | ok |
| h9-11:case-00:3 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 53,332 | 0.18 | 0.40 | 1 | 9.6e-09 | ok |
| h9-11:case-00:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,250 | 0.18 | 0.24 | 1 | 2.0e-07 | ok |
| h9-11:case-00:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-11:case-00:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-11:case-01:0 | direct | all_causes | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,212 | 0.18 | 0.29 | 1 | 1.1e-08 | ok |
| h9-11:case-01:0 | hub (secondary) | all_causes | 384 | 384 | 0 | 2 nodes, 1 families | 504 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-11:case-01:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.25 | 1 | 8.6e-09 | ok |
| h9-11:case-01:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.19 | 0.24 | 1 | 4.8e-08 | ok |
| h9-11:case-01:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,638 | 0.19 | 0.29 | 1 | 1.4e-07 | ok |
| h9-11:case-01:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,268 | 0.18 | 0.26 | 1 | 2.1e-08 | ok |
| h9-11:case-01:3 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 140,584 | 0.71 | 0.74 | 1 | 6.7e-08 | ok |
| h9-11:case-01:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,636 | 0.18 | 0.25 | 1 | 9.3e-08 | ok |
| h9-11:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-11:case-01:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-11:case-02:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-11:case-02:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-11:case-02:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-11:case-02:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-11:case-02:2 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 39,682 | 0.18 | 0.42 | 1 | 9.8e-08 | ok |
| h9-11:case-02:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 5 nodes, 3 families | 2,044 | 0.18 | 0.22 | 1 | 1.6e-07 | ok |
| h9-11:case-02:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-11:case-02:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.17 | 0.21 | 1 | 1.5e-07 | ok |
| h9-11:case-02:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.28 | 1 | 1.4e-08 | ok |
| h9-11:case-02:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-11:case-03:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.23 | 1 | 9.4e-09 | ok |
| h9-11:case-03:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.22 | 1 | 2.0e-08 | ok |
| h9-11:case-03:1 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 81,208 | 0.54 | 0.41 | 1 | 7.3e-08 | ok |
| h9-11:case-03:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,072 | 0.18 | 0.26 | 1 | 1.7e-07 | ok |
| h9-11:case-03:2 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 29,736 | 0.18 | 0.41 | 1 | 6.0e-08 | ok |
| h9-11:case-03:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,746 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-11:case-03:3 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 53,204 | 0.18 | 0.40 | 1 | 5.4e-08 | ok |
| h9-11:case-03:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,202 | 0.18 | 0.23 | 1 | 2.3e-07 | ok |
| h9-11:case-03:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.29 | 1 | 4.0e-08 | ok |
| h9-11:case-03:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-11:case-04:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-11:case-04:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.24 | 1 | 1.7e-07 | ok |
| h9-11:case-04:1 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 54,888 | 0.18 | 0.37 | 1 | 3.0e-08 | ok |
| h9-11:case-04:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,334 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-11:case-04:2 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-11:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-11:case-04:3 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 53,340 | 0.18 | 0.40 | 1 | 2.5e-08 | ok |
| h9-11:case-04:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,146 | 0.18 | 0.24 | 1 | 1.8e-07 | ok |
| h9-11:case-04:4 | direct | descendant | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 81,216 | 0.56 | 0.42 | 1 | 8.4e-08 | ok |
| h9-11:case-04:4 | hub (secondary) | descendant | 768 | 768 | 0 | 4 nodes, 2 families | 2,092 | 0.19 | 0.24 | 1 | 5.4e-08 | ok |
| h9-11:case-05:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.32 | 1 | 3.2e-08 | ok |
| h9-11:case-05:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.24 | 1 | 1.5e-07 | ok |
| h9-11:case-05:1 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 53,332 | 0.18 | 0.40 | 1 | 2.7e-08 | ok |
| h9-11:case-05:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,250 | 0.19 | 0.27 | 1 | 1.1e-07 | ok |
| h9-11:case-05:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-11:case-05:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 9.1e-08 | ok |
| h9-11:case-05:3 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 66,582 | 0.18 | 0.42 | 1 | 4.1e-08 | ok |
| h9-11:case-05:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,166 | 0.18 | 0.23 | 1 | 7.0e-08 | ok |
| h9-11:case-05:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-11:case-05:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-11:case-06:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 564 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-11:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-11:case-06:1 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 106,588 | 0.18 | 0.43 | 1 | 1.3e-07 | ok |
| h9-11:case-06:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,248 | 0.18 | 0.23 | 1 | 3.1e-07 | ok |
| h9-11:case-06:2 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,932 | 0.18 | 0.39 | 1 | 3.9e-08 | ok |
| h9-11:case-06:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,304 | 0.18 | 0.23 | 1 | 2.3e-07 | ok |
| h9-11:case-06:3 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 106,588 | 0.18 | 0.40 | 1 | 8.2e-08 | ok |
| h9-11:case-06:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,248 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-11:case-06:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-11:case-06:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.19 | 0.24 | 1 | 4.2e-08 | ok |
| h9-11:case-07:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 172 | 0.18 | 0.24 | 1 | 3.9e-08 | ok |
| h9-11:case-07:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 158 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-11:case-07:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-11:case-07:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-11:case-07:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.22 | 1 | 2.6e-08 | ok |
| h9-11:case-07:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.22 | 1 | 6.5e-08 | ok |
| h9-11:case-07:3 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 106,612 | 0.18 | 0.40 | 1 | 3.3e-08 | ok |
| h9-11:case-07:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,346 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-11:case-07:4 | direct | descendant | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 106,588 | 0.42 | 0.40 | 1 | 1.3e-08 | ok |
| h9-11:case-07:4 | hub (secondary) | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,188 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-11:case-08:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.32 | 1 | 9.9e-09 | ok |
| h9-11:case-08:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.17 | 0.22 | 1 | 1.5e-07 | ok |
| h9-11:case-08:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-11:case-08:1 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-11:case-08:2 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 106,612 | 0.18 | 0.47 | 1 | 2.4e-08 | ok |
| h9-11:case-08:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,346 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-11:case-08:3 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,956 | 0.18 | 0.36 | 1 | 2.5e-08 | ok |
| h9-11:case-08:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,318 | 0.19 | 0.25 | 1 | 9.4e-09 | ok |
| h9-11:case-08:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-11:case-08:4 | hub (secondary) | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.18 | 0.23 | 1 | 1.4e-07 | ok |
| h9-11:case-09:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 148 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-11:case-09:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 144 | 0.18 | 0.26 | 1 | 4.0e-08 | ok |
| h9-11:case-09:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.19 | 0.23 | 1 | 1.9e-08 | ok |
| h9-11:case-09:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.25 | 1 | 1.7e-07 | ok |
| h9-11:case-09:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.24 | 1 | 8.0e-09 | ok |
| h9-11:case-09:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-11:case-09:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,146 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-11:case-09:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.24 | 1 | 7.4e-08 | ok |
| h9-11:case-09:4 | direct | descendant | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 66,482 | 0.18 | 0.40 | 1 | 3.4e-08 | ok |
| h9-11:case-09:4 | hub (secondary) | descendant | 768 | 768 | 0 | 4 nodes, 2 families | 1,956 | 0.19 | 0.24 | 1 | 2.5e-08 | ok |
| h9-12:case-00:0 | direct | all_causes | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-12:case-00:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.19 | 0.24 | 1 | 3.5e-08 | ok |
| h9-12:case-00:1 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,716 | 0.18 | 0.40 | 1 | 4.2e-08 | ok |
| h9-12:case-00:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-12:case-00:2 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 106,212 | 0.18 | 0.42 | 1 | 3.8e-08 | ok |
| h9-12:case-00:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,613 | 0.18 | 0.23 | 1 | 8.1e-08 | ok |
| h9-12:case-00:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-12:case-00:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-12:case-00:4 | direct | descendant | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,716 | 0.18 | 0.37 | 1 | 1.6e-08 | ok |
| h9-12:case-00:4 | hub (secondary) | descendant | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.19 | 0.25 | 1 | 6.6e-08 | ok |
| h9-12:case-01:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-12:case-01:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.24 | 1 | 2.1e-07 | ok |
| h9-12:case-01:1 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-12:case-01:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-12:case-01:2 | direct | hidden_cause, with evidence | 177,147 | 177,147 | 0 | 0 nodes, 0 families | 244,225 | 0.18 | 0.41 | 1 | 3.3e-08 | ok |
| h9-12:case-01:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,728 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-12:case-01:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.17 | 0.24 | 1 | 1.3e-08 | ok |
| h9-12:case-01:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.19 | 0.24 | 1 | 1.3e-08 | ok |
| h9-12:case-01:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.25 | 1 | 4.7e-08 | ok |
| h9-12:case-01:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.26 | 1 | 4.6e-07 | ok |
| h9-12:case-02:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-12:case-02:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-12:case-02:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-12:case-02:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 2.6e-07 | ok |
| h9-12:case-02:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 7.7e-08 | ok |
| h9-12:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 7.7e-08 | ok |
| h9-12:case-02:3 | direct | hidden_cause, with evidence | 177,147 | 177,147 | 0 | 0 nodes, 0 families | 244,241 | 0.18 | 0.40 | 1 | 5.6e-08 | ok |
| h9-12:case-02:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,744 | 0.18 | 0.24 | 1 | 6.8e-09 | ok |
| h9-12:case-02:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-12:case-02:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.18 | 0.23 | 1 | 7.1e-08 | ok |
| h9-12:case-03:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-12:case-03:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-12:case-03:1 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 26,334 | 0.18 | 0.26 | 1 | 1.0e-08 | ok |
| h9-12:case-03:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 932 | 0.18 | 0.23 | 1 | 7.0e-08 | ok |
| h9-12:case-03:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.23 | 1 | 4.6e-08 | ok |
| h9-12:case-03:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-12:case-03:3 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-12:case-03:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-12:case-03:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-12:case-03:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-12:case-04:0 | direct | all_causes | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-12:case-04:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-12:case-04:1 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 105,606 | 0.18 | 0.42 | 1 | 1.0e-08 | ok |
| h9-12:case-04:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,092 | 0.18 | 0.24 | 1 | 5.9e-07 | ok |
| h9-12:case-04:2 | direct | hidden_cause, with evidence | 531,441 | 531,441 | 0 | 0 nodes, 0 families | 653,893 | 0.52 | 0.55 | 1 | 2.9e-08 | ok |
| h9-12:case-04:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,818 | 0.19 | 0.26 | 1 | 4.3e-08 | ok |
| h9-12:case-04:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-12:case-04:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 100 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-12:case-04:4 | direct | descendant | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 105,606 | 0.18 | 0.40 | 1 | 3.7e-08 | ok |
| h9-12:case-04:4 | hub (secondary) | descendant | 768 | 768 | 0 | 2 nodes, 2 families | 1,092 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-12:case-05:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-12:case-05:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 2.7e-07 | ok |
| h9-12:case-05:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 7.7e-08 | ok |
| h9-12:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-12:case-05:2 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 4.0e-08 | ok |
| h9-12:case-05:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.24 | 1 | 7.0e-08 | ok |
| h9-12:case-05:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-12:case-05:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-12:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-12:case-05:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.19 | 0.24 | 1 | 4.1e-08 | ok |
| h9-12:case-06:0 | direct | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.18 | 0.25 | 1 | 7.0e-08 | ok |
| h9-12:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.25 | 1 | 4.3e-07 | ok |
| h9-12:case-06:1 | direct | hidden_cause, with evidence | 104,976 | 104,976 | 0 | 0 nodes, 0 families | 105,606 | 0.18 | 0.41 | 1 | 1.0e-08 | ok |
| h9-12:case-06:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,092 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-12:case-06:2 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-12:case-06:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.23 | 1 | 2.7e-07 | ok |
| h9-12:case-06:3 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-12:case-06:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.26 | 1 | 3.5e-08 | ok |
| h9-12:case-06:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-12:case-06:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-12:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-12:case-07:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-12:case-07:1 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,716 | 0.18 | 0.40 | 1 | 7.0e-08 | ok |
| h9-12:case-07:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.18 | 0.27 | 1 | 1.1e-07 | ok |
| h9-12:case-07:2 | direct | hidden_cause, with evidence | 52,488 | 52,488 | 0 | 0 nodes, 0 families | 52,716 | 0.19 | 0.37 | 1 | 1.4e-08 | ok |
| h9-12:case-07:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-12:case-07:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,152 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-12:case-07:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 864 | 0.19 | 0.25 | 1 | 4.6e-08 | ok |
| h9-12:case-07:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-12:case-07:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.25 | 1 | 1.6e-07 | ok |
| h9-12:case-08:0 | direct | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-12:case-08:0 | hub (secondary) | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 2.1e-07 | ok |
| h9-12:case-08:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,140 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-12:case-08:1 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.25 | 1 | 3.2e-07 | ok |
| h9-12:case-08:2 | direct | hidden_cause, with evidence | 59,049 | 59,049 | 0 | 0 nodes, 0 families | 98,917 | 0.18 | 0.39 | 1 | 3.6e-08 | ok |
| h9-12:case-08:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,662 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-12:case-08:3 | direct | hidden_cause, with evidence | 26,244 | 26,244 | 0 | 0 nodes, 0 families | 26,334 | 0.18 | 0.23 | 1 | 5.0e-08 | ok |
| h9-12:case-08:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 932 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-12:case-08:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-12:case-08:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-12:case-09:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-12:case-09:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.25 | 1 | 1.9e-07 | ok |
| h9-12:case-09:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-12:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.25 | 1 | 7.6e-08 | ok |
| h9-12:case-09:2 | direct | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-12:case-09:2 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.22 | 1 | 1.5e-07 | ok |
| h9-12:case-09:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 5.3e-08 | ok |
| h9-12:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.25 | 1 | 7.6e-08 | ok |
| h9-12:case-09:4 | direct | descendant | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,386 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-12:case-09:4 | hub (secondary) | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-13:case-00:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-13:case-00:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-13:case-00:1 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 9,732 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-13:case-00:1 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,600 | 0.19 | 0.25 | 1 | 4.0e-08 | ok |
| h9-13:case-00:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.25 | 1 | 2.5e-08 | ok |
| h9-13:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.25 | 1 | 2.5e-08 | ok |
| h9-13:case-00:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.18 | 0.21 | 1 | 1.8e-08 | ok |
| h9-13:case-00:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.22 | 1 | 1.8e-08 | ok |
| h9-13:case-00:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 8.3e-09 | ok |
| h9-13:case-00:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.23 | 1 | 8.3e-09 | ok |
| h9-13:case-01:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-13:case-01:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 1 | 2.0e-08 | ok |
| h9-13:case-01:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 208 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-13:case-01:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 140 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-13:case-01:2 | direct | hidden_cause, no other evidence | 96 | 96 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-13:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 96 | 96 | 0 | 1 nodes, 1 families | 236 | 0.18 | 0.23 | 1 | 9.9e-08 | ok |
| h9-13:case-01:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-13:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-13:case-01:4 | direct | descendant | 96 | 96 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-13:case-01:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.24 | 1 | 1.6e-07 | ok |
| h9-13:case-02:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-13:case-02:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-13:case-02:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-13:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-13:case-02:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 7.6e-09 | ok |
| h9-13:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 7.6e-09 | ok |
| h9-13:case-02:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-13:case-02:3 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-13:case-02:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 320 | 0.19 | 0.25 | 1 | 4.4e-08 | ok |
| h9-13:case-02:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 272 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-13:case-03:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-13:case-03:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-13:case-03:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-13:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-13:case-03:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.9e-09 | ok |
| h9-13:case-03:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.9e-09 | ok |
| h9-13:case-03:3 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 5,188 | 0.18 | 0.22 | 1 | 2.1e-08 | ok |
| h9-13:case-03:3 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,428 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-13:case-03:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.25 | 1 | 4.6e-08 | ok |
| h9-13:case-03:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.19 | 0.23 | 1 | 4.6e-08 | ok |
| h9-13:case-04:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.18 | 0.23 | 1 | 7.2e-09 | ok |
| h9-13:case-04:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-13:case-04:1 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 200 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-13:case-04:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 452 | 0.18 | 0.23 | 1 | 5.1e-08 | ok |
| h9-13:case-04:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.9e-09 | ok |
| h9-13:case-04:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 4.9e-09 | ok |
| h9-13:case-04:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 384 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-13:case-04:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 232 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-13:case-04:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 392 | 0.18 | 0.20 | 1 | 5.3e-08 | ok |
| h9-13:case-04:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 240 | 0.19 | 0.24 | 1 | 5.3e-08 | ok |
| h9-13:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-13:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-13:case-05:1 | direct | hidden_cause, no other evidence | 96 | 96 | 0 | 0 nodes, 0 families | 248 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-13:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 192 | 192 | 0 | 1 nodes, 1 families | 612 | 0.18 | 0.22 | 1 | 1.9e-08 | ok |
| h9-13:case-05:2 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.3e-08 | ok |
| h9-13:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 38 | 0.19 | 0.24 | 1 | 3.3e-08 | ok |
| h9-13:case-05:3 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 1 | 3.3e-08 | ok |
| h9-13:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.22 | 1 | 3.3e-08 | ok |
| h9-13:case-05:4 | direct | descendant | 96 | 96 | 0 | 0 nodes, 0 families | 144 | 0.18 | 0.25 | 1 | 6.6e-08 | ok |
| h9-13:case-05:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 408 | 0.18 | 0.25 | 1 | 5.9e-09 | ok |
| h9-13:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 6.8e-08 | ok |
| h9-13:case-06:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.18 | 0.26 | 1 | 6.8e-08 | ok |
| h9-13:case-06:1 | direct | hidden_cause, with evidence | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 19,092 | 0.18 | 0.25 | 1 | 8.4e-09 | ok |
| h9-13:case-06:1 | hub (secondary) | hidden_cause, with evidence | 2,304 | 2,304 | 0 | 2 nodes, 2 families | 3,638 | 0.18 | 0.24 | 1 | 8.4e-09 | ok |
| h9-13:case-06:2 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-13:case-06:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 268 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-13:case-06:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-13:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-13:case-06:4 | direct | descendant | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 19,076 | 0.18 | 0.23 | 1 | 9.1e-08 | ok |
| h9-13:case-06:4 | hub (secondary) | descendant | 2,304 | 2,304 | 0 | 2 nodes, 2 families | 3,622 | 0.19 | 0.26 | 1 | 3.1e-08 | ok |
| h9-13:case-07:0 | direct | all_causes | 96 | 96 | 0 | 0 nodes, 0 families | 112 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-13:case-07:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 188 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-13:case-07:1 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 224 | 0.18 | 0.25 | 1 | 4.5e-08 | ok |
| h9-13:case-07:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 412 | 0.18 | 0.23 | 1 | 4.5e-08 | ok |
| h9-13:case-07:2 | direct | hidden_cause, with evidence | 96 | 96 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-13:case-07:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 284 | 0.19 | 0.24 | 1 | 1.0e-07 | ok |
| h9-13:case-07:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-13:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.25 | 1 | 1.4e-08 | ok |
| h9-13:case-07:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-13:case-07:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 112 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-13:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 2.9e-08 | ok |
| h9-13:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-13:case-08:1 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 5,132 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-13:case-08:1 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,286 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-13:case-08:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 7.6e-09 | ok |
| h9-13:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.20 | 1 | 7.6e-09 | ok |
| h9-13:case-08:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-13:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-13:case-08:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-13:case-08:4 | hub (secondary) | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-13:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.5e-09 | ok |
| h9-13:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 3.5e-09 | ok |
| h9-13:case-09:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 640 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-13:case-09:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 228 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-13:case-09:2 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 9,604 | 0.18 | 0.24 | 1 | 8.1e-08 | ok |
| h9-13:case-09:2 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,584 | 0.18 | 0.22 | 1 | 2.1e-08 | ok |
| h9-13:case-09:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 640 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-13:case-09:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 228 | 0.19 | 0.24 | 1 | 7.2e-08 | ok |
| h9-13:case-09:4 | direct | descendant | 96 | 96 | 0 | 0 nodes, 0 families | 160 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-13:case-09:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 272 | 0.19 | 0.25 | 1 | 1.2e-08 | ok |
| h9-14:case-00:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-14:case-00:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.24 | 1 | 2.1e-08 | ok |
| h9-14:case-00:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 592 | 0.19 | 0.23 | 1 | 9.5e-09 | ok |
| h9-14:case-00:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 168 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-14:case-00:2 | direct | hidden_cause, no other evidence | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,176 | 0.18 | 0.24 | 1 | 4.5e-08 | ok |
| h9-14:case-00:2 | hub (secondary) | hidden_cause, no other evidence | 72 | 72 | 0 | 2 nodes, 2 families | 508 | 0.18 | 0.25 | 1 | 4.0e-07 | ok |
| h9-14:case-00:3 | direct | hidden_cause, no other evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,496 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-14:case-00:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 314 | 0.18 | 0.25 | 1 | 3.6e-07 | ok |
| h9-14:case-00:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 161 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-14:case-00:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.19 | 0.26 | 1 | 3.7e-08 | ok |
| h9-14:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-14:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-14:case-01:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-14:case-01:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.25 | 1 | 2.5e-09 | ok |
| h9-14:case-01:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 222 | 0.19 | 0.25 | 1 | 3.4e-08 | ok |
| h9-14:case-01:2 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 410 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-14:case-01:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.23 | 1 | 4.8e-08 | ok |
| h9-14:case-01:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.22 | 1 | 1.2e-08 | ok |
| h9-14:case-01:4 | direct | descendant | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,808 | 0.18 | 0.24 | 1 | 3.5e-08 | ok |
| h9-14:case-01:4 | hub (secondary) | descendant | 48 | 48 | 0 | 3 nodes, 2 families | 368 | 0.18 | 0.22 | 1 | 2.4e-08 | ok |
| h9-14:case-02:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-14:case-02:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-14:case-02:1 | direct | hidden_cause, no other evidence | 64 | 64 | 0 | 0 nodes, 0 families | 196 | 0.18 | 0.26 | 1 | 2.4e-07 | ok |
| h9-14:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 166 | 0.18 | 0.23 | 1 | 3.0e-07 | ok |
| h9-14:case-02:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 304 | 0.18 | 0.26 | 1 | 7.8e-08 | ok |
| h9-14:case-02:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 3 families | 494 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-14:case-02:3 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-02:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 216 | 0.18 | 0.24 | 1 | 5.8e-08 | ok |
| h9-14:case-02:4 | hub (secondary) | descendant | 72 | 72 | 0 | 2 nodes, 2 families | 456 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-14:case-03:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-14:case-03:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.19 | 0.24 | 1 | 1.5e-07 | ok |
| h9-14:case-03:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.22 | 1 | 7.2e-09 | ok |
| h9-14:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 7.2e-09 | ok |
| h9-14:case-03:2 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-03:3 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.23 | 1 | 1.8e-08 | ok |
| h9-14:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-03:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 954 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-14:case-03:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 4 nodes, 3 families | 6,606 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-14:case-04:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-14:case-04:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 4 nodes, 3 families | 852 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-14:case-04:1 | direct | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 568 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-14:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 154 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-14:case-04:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-14:case-04:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-14:case-04:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 161 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-14:case-04:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-14:case-04:4 | direct | descendant | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,176 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-14:case-04:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 238 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-14:case-05:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.7e-09 | ok |
| h9-14:case-05:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 2.7e-09 | ok |
| h9-14:case-05:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,376 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-14:case-05:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 4 nodes, 3 families | 474 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-14:case-05:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.19 | 0.23 | 1 | 7.2e-09 | ok |
| h9-14:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 1 | 7.2e-09 | ok |
| h9-14:case-05:3 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 4,248 | 0.18 | 0.23 | 1 | 7.7e-08 | ok |
| h9-14:case-05:3 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 564 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-14:case-05:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-14:case-05:4 | hub (secondary) | descendant | 36 | 36 | 0 | 2 nodes, 2 families | 230 | 0.19 | 0.26 | 1 | 7.2e-08 | ok |
| h9-14:case-06:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-14:case-06:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 3 nodes, 2 families | 420 | 0.19 | 0.26 | 1 | 1.1e-08 | ok |
| h9-14:case-06:1 | direct | hidden_cause, no other evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,308 | 0.18 | 0.24 | 1 | 2.8e-09 | ok |
| h9-14:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 192 | 192 | 0 | 3 nodes, 2 families | 366 | 0.19 | 0.25 | 1 | 6.2e-08 | ok |
| h9-14:case-06:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,081 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-14:case-06:2 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 337 | 0.18 | 0.24 | 1 | 7.7e-08 | ok |
| h9-14:case-06:3 | direct | hidden_cause, with evidence | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 16,536 | 0.18 | 0.24 | 1 | 6.5e-08 | ok |
| h9-14:case-06:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 398 | 0.18 | 0.25 | 1 | 9.7e-08 | ok |
| h9-14:case-06:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,216 | 0.18 | 0.23 | 1 | 1.3e-07 | ok |
| h9-14:case-06:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 270 | 0.18 | 0.25 | 1 | 7.7e-07 | ok |
| h9-14:case-07:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-14:case-07:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.23 | 1 | 8.1e-08 | ok |
| h9-14:case-07:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-14:case-07:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.19 | 0.23 | 1 | 4.1e-08 | ok |
| h9-14:case-07:2 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-07:3 | direct | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 568 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-14:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 154 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-14:case-07:4 | direct | descendant | 256 | 256 | 0 | 0 nodes, 0 families | 634 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-14:case-07:4 | hub (secondary) | descendant | 1,152 | 1,152 | 0 | 4 nodes, 3 families | 3,096 | 0.19 | 0.24 | 1 | 3.6e-08 | ok |
| h9-14:case-08:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.7e-09 | ok |
| h9-14:case-08:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 2.7e-09 | ok |
| h9-14:case-08:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 2 nodes, 2 families | 72 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-14:case-08:2 | direct | hidden_cause, with evidence | 4,096 | 4,096 | 0 | 0 nodes, 0 families | 5,688 | 0.18 | 0.24 | 1 | 6.4e-08 | ok |
| h9-14:case-08:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 414 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-14:case-08:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 161 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-14:case-08:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.18 | 0.24 | 1 | 8.2e-08 | ok |
| h9-14:case-08:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.24 | 1 | 9.1e-08 | ok |
| h9-14:case-08:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.19 | 0.25 | 1 | 5.1e-07 | ok |
| h9-14:case-09:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.25 | 1 | 1.0e-08 | ok |
| h9-14:case-09:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.24 | 1 | 1.0e-08 | ok |
| h9-14:case-09:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 152 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-14:case-09:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.24 | 1 | 2.7e-08 | ok |
| h9-14:case-09:2 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 161 | 0.19 | 0.24 | 1 | 7.1e-08 | ok |
| h9-14:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-14:case-09:3 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-14:case-09:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.22 | 1 | 1.7e-07 | ok |
| h9-14:case-09:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 536 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-14:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.25 | 1 | 4.2e-07 | ok |
| h9-15:case-00:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 6.9e-09 | ok |
| h9-15:case-00:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.23 | 1 | 6.9e-09 | ok |
| h9-15:case-00:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 432 | 0.18 | 0.23 | 1 | 5.4e-08 | ok |
| h9-15:case-00:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 206 | 0.18 | 0.22 | 1 | 2.1e-08 | ok |
| h9-15:case-00:2 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 170 | 0.18 | 0.21 | 1 | 4.4e-08 | ok |
| h9-15:case-00:2 | hub (secondary) | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 170 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-15:case-00:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-15:case-00:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.26 | 1 | 7.5e-08 | ok |
| h9-15:case-00:4 | direct | descendant | 2,187 | 2,187 | 0 | 0 nodes, 0 families | 5,190 | 0.18 | 0.22 | 1 | 7.7e-08 | ok |
| h9-15:case-00:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 732 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-15:case-01:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.19 | 0.24 | 1 | 2.5e-08 | ok |
| h9-15:case-01:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.25 | 1 | 5.5e-08 | ok |
| h9-15:case-01:1 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-15:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 188 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-15:case-01:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.21 | 1 | 5.1e-09 | ok |
| h9-15:case-01:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.24 | 1 | 5.1e-09 | ok |
| h9-15:case-01:3 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-15:case-01:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-15:case-01:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-15:case-01:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-15:case-02:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.2e-08 | ok |
| h9-15:case-02:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-15:case-02:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-15:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-15:case-02:2 | direct | hidden_cause, with evidence | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-15:case-02:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.19 | 0.23 | 1 | 4.2e-08 | ok |
| h9-15:case-02:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.23 | 1 | 4.1e-08 | ok |
| h9-15:case-02:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 68 | 0.19 | 0.23 | 1 | 4.1e-08 | ok |
| h9-15:case-02:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,368 | 0.18 | 0.22 | 1 | 2.2e-08 | ok |
| h9-15:case-02:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 310 | 0.19 | 0.23 | 1 | 5.0e-08 | ok |
| h9-15:case-03:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 544 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-15:case-03:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 118 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-15:case-03:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 520 | 0.18 | 0.24 | 1 | 7.1e-08 | ok |
| h9-15:case-03:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 176 | 0.18 | 0.24 | 1 | 1.7e-07 | ok |
| h9-15:case-03:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 928 | 0.17 | 0.25 | 1 | 3.7e-08 | ok |
| h9-15:case-03:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 286 | 0.17 | 0.23 | 1 | 5.2e-08 | ok |
| h9-15:case-03:3 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.17 | 0.21 | 1 | 7.5e-08 | ok |
| h9-15:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.18 | 0.25 | 1 | 1.0e-07 | ok |
| h9-15:case-03:4 | direct | descendant | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.18 | 0.24 | 1 | 5.4e-08 | ok |
| h9-15:case-03:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.23 | 1 | 8.1e-08 | ok |
| h9-15:case-04:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-15:case-04:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-15:case-04:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 3,248 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-15:case-04:1 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 414 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-15:case-04:2 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 544 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-15:case-04:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 254 | 0.18 | 0.24 | 1 | 1.5e-07 | ok |
| h9-15:case-04:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-15:case-04:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 120 | 0.18 | 0.23 | 1 | 3.4e-07 | ok |
| h9-15:case-04:4 | direct | descendant | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.19 | 0.26 | 1 | 7.7e-08 | ok |
| h9-15:case-04:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-15:case-05:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 9.6e-09 | ok |
| h9-15:case-05:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.22 | 1 | 9.6e-09 | ok |
| h9-15:case-05:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 96 | 0.19 | 0.25 | 1 | 2.1e-08 | ok |
| h9-15:case-05:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 98 | 0.19 | 0.24 | 1 | 8.1e-08 | ok |
| h9-15:case-05:2 | direct | hidden_cause, with evidence | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.18 | 0.23 | 1 | 3.5e-08 | ok |
| h9-15:case-05:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.25 | 1 | 1.4e-07 | ok |
| h9-15:case-05:3 | direct | hidden_cause, with evidence | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-15:case-05:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-15:case-05:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,224 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-15:case-05:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 278 | 0.18 | 0.26 | 1 | 1.4e-08 | ok |
| h9-15:case-06:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.3e-08 | ok |
| h9-15:case-06:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.21 | 1 | 1.3e-08 | ok |
| h9-15:case-06:1 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.22 | 1 | 2.4e-08 | ok |
| h9-15:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.26 | 1 | 2.4e-08 | ok |
| h9-15:case-06:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 112 | 0.19 | 0.23 | 1 | 1.2e-07 | ok |
| h9-15:case-06:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 114 | 0.18 | 0.23 | 1 | 5.6e-08 | ok |
| h9-15:case-06:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-15:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-15:case-06:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,528 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-15:case-06:4 | hub (secondary) | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 430 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-15:case-07:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.22 | 1 | 5.9e-08 | ok |
| h9-15:case-07:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.25 | 1 | 6.0e-08 | ok |
| h9-15:case-07:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-15:case-07:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 188 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-15:case-07:2 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 3,104 | 0.18 | 0.24 | 1 | 7.6e-08 | ok |
| h9-15:case-07:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 334 | 0.18 | 0.22 | 1 | 7.6e-08 | ok |
| h9-15:case-07:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-15:case-07:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 188 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-15:case-07:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 240 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-15:case-07:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.19 | 0.24 | 1 | 1.8e-08 | ok |
| h9-15:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-15:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-15:case-08:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 224 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-15:case-08:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 150 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-15:case-08:2 | direct | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-15:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-15:case-08:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 240 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-15:case-08:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.25 | 1 | 1.3e-07 | ok |
| h9-15:case-08:4 | direct | descendant | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.19 | 0.23 | 1 | 4.9e-08 | ok |
| h9-15:case-08:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.19 | 0.26 | 1 | 4.9e-08 | ok |
| h9-15:case-09:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 9.6e-09 | ok |
| h9-15:case-09:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.25 | 1 | 9.6e-09 | ok |
| h9-15:case-09:1 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 256 | 0.18 | 0.21 | 1 | 4.1e-08 | ok |
| h9-15:case-09:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 182 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-15:case-09:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.25 | 1 | 2.8e-08 | ok |
| h9-15:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-15:case-09:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 18 | 0.18 | 0.21 | 1 | 4.1e-08 | ok |
| h9-15:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 2 nodes, 2 families | 66 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-15:case-09:4 | direct | descendant | 243 | 243 | 0 | 0 nodes, 0 families | 708 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-15:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.25 | 1 | 6.2e-08 | ok |
| h9-16:case-00:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.26 | 1 | 4.1e-08 | ok |
| h9-16:case-00:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-16:case-00:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.24 | 1 | 7.9e-08 | ok |
| h9-16:case-00:1 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.19 | 0.26 | 1 | 7.9e-08 | ok |
| h9-16:case-00:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,028 | 0.18 | 0.25 | 1 | 6.2e-08 | ok |
| h9-16:case-00:2 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,028 | 0.18 | 0.25 | 1 | 6.2e-08 | ok |
| h9-16:case-00:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.19 | 0.21 | 1 | 1.1e-08 | ok |
| h9-16:case-00:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-16:case-00:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.21 | 1 | 8.4e-09 | ok |
| h9-16:case-00:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 8.4e-09 | ok |
| h9-16:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-16:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 4.2e-08 | ok |
| h9-16:case-01:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-01:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-01:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-16:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.25 | 1 | 3.7e-08 | ok |
| h9-16:case-01:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.17 | 0.27 | 1 | 1.8e-08 | ok |
| h9-16:case-01:3 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-16:case-01:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.17 | 0.24 | 1 | 2.1e-08 | ok |
| h9-16:case-01:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.27 | 1 | 2.1e-08 | ok |
| h9-16:case-02:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.27 | 1 | 4.2e-08 | ok |
| h9-16:case-02:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 4.2e-08 | ok |
| h9-16:case-02:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-02:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.7e-08 | ok |
| h9-16:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-16:case-02:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.29 | 1 | 1.8e-08 | ok |
| h9-16:case-02:3 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.22 | 1 | 1.8e-08 | ok |
| h9-16:case-02:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.22 | 1 | 3.1e-08 | ok |
| h9-16:case-02:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.28 | 1 | 3.1e-08 | ok |
| h9-16:case-03:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-16:case-03:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-16:case-03:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.22 | 1 | 4.3e-08 | ok |
| h9-16:case-03:1 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.28 | 1 | 4.3e-08 | ok |
| h9-16:case-03:2 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.29 | 1 | 7.3e-08 | ok |
| h9-16:case-03:2 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.28 | 1 | 7.3e-08 | ok |
| h9-16:case-03:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.7e-08 | ok |
| h9-16:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-03:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.6e-08 | ok |
| h9-16:case-03:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 3.6e-08 | ok |
| h9-16:case-04:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-16:case-04:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 2.1e-08 | ok |
| h9-16:case-04:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 4.8e-08 | ok |
| h9-16:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-16:case-04:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-04:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-16:case-04:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 3.7e-08 | ok |
| h9-16:case-04:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-16:case-04:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.19 | 0.24 | 1 | 4.1e-08 | ok |
| h9-16:case-04:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-16:case-05:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 8.3e-09 | ok |
| h9-16:case-05:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.26 | 1 | 8.3e-09 | ok |
| h9-16:case-05:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-16:case-05:1 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-16:case-05:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-16:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-05:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 4.8e-08 | ok |
| h9-16:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-05:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.25 | 1 | 5.4e-08 | ok |
| h9-16:case-05:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.23 | 1 | 5.4e-08 | ok |
| h9-16:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 8.3e-09 | ok |
| h9-16:case-06:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 8.3e-09 | ok |
| h9-16:case-06:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.7e-08 | ok |
| h9-16:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-06:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-06:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 4.8e-08 | ok |
| h9-16:case-06:3 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-16:case-06:3 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-16:case-06:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-16:case-06:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-16:case-07:0 | direct | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-16:case-07:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-16:case-07:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-07:2 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.24 | 1 | 5.2e-08 | ok |
| h9-16:case-07:2 | hub (secondary) | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.25 | 1 | 5.2e-08 | ok |
| h9-16:case-07:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-16:case-07:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-07:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 8.4e-09 | ok |
| h9-16:case-07:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 8.4e-09 | ok |
| h9-16:case-08:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-16:case-08:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-16:case-08:1 | direct | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.25 | 1 | 1.9e-08 | ok |
| h9-16:case-08:1 | hub (secondary) | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-16:case-08:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.0e-08 | ok |
| h9-16:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.0e-08 | ok |
| h9-16:case-08:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-08:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.14 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-08:4 | direct | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.6e-08 | ok |
| h9-16:case-08:4 | hub (secondary) | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-16:case-09:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 5.7e-09 | ok |
| h9-16:case-09:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 5.7e-09 | ok |
| h9-16:case-09:1 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.7e-08 | ok |
| h9-16:case-09:2 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.19 | 0.26 | 1 | 5.2e-08 | ok |
| h9-16:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.21 | 1 | 5.2e-08 | ok |
| h9-16:case-09:3 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-09:3 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 4.8e-08 | ok |
| h9-16:case-09:4 | direct | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-16:case-09:4 | hub (secondary) | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.19 | 0.25 | 1 | 3.9e-08 | ok |
| h9-17:case-00:0 | direct | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 174 | 0.19 | 0.25 | 1 | 3.6e-08 | ok |
| h9-17:case-00:0 | hub (secondary) | all_causes | 144 | 144 | 0 | 1 nodes, 1 families | 354 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-17:case-00:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.21 | 1 | 6.0e-08 | ok |
| h9-17:case-00:1 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.23 | 1 | 5.9e-08 | ok |
| h9-17:case-00:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.21 | 1 | 5.5e-08 | ok |
| h9-17:case-00:2 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.24 | 1 | 4.6e-09 | ok |
| h9-17:case-00:3 | direct | hidden_cause, with evidence | 324 | 324 | 0 | 0 nodes, 0 families | 1,008 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-17:case-00:3 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 3 nodes, 2 families | 2,050 | 0.18 | 0.23 | 1 | 6.6e-08 | ok |
| h9-17:case-00:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.21 | 1 | 2.8e-08 | ok |
| h9-17:case-00:4 | hub (secondary) | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.19 | 0.26 | 1 | 3.1e-08 | ok |
| h9-17:case-01:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.6e-10 | ok |
| h9-17:case-01:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 3.6e-10 | ok |
| h9-17:case-01:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 104 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-17:case-01:1 | hub (secondary) | hidden_cause, with evidence | 108 | 108 | 0 | 2 nodes, 2 families | 484 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-17:case-01:2 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,454 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-17:case-01:2 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 9 nodes, 3 families | 3,382 | 0.18 | 0.26 | 1 | 4.8e-08 | ok |
| h9-17:case-01:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-17:case-01:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 178 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-17:case-01:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.21 | 1 | 1.8e-08 | ok |
| h9-17:case-01:4 | hub (secondary) | descendant | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.19 | 0.23 | 1 | 4.2e-08 | ok |
| h9-17:case-02:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 784 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-17:case-02:0 | hub (secondary) | all_causes | 288 | 288 | 0 | 2 nodes, 2 families | 1,388 | 0.18 | 0.26 | 1 | 1.8e-08 | ok |
| h9-17:case-02:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-17:case-02:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-17:case-02:2 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-02:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 94 | 0.18 | 0.25 | 1 | 6.4e-08 | ok |
| h9-17:case-02:3 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 2 families | 1,730 | 0.19 | 0.23 | 1 | 6.4e-08 | ok |
| h9-17:case-02:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.21 | 1 | 1.7e-08 | ok |
| h9-17:case-02:4 | hub (secondary) | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.18 | 0.26 | 1 | 7.8e-08 | ok |
| h9-17:case-03:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-17:case-03:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-17:case-03:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-17:case-03:2 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.21 | 1 | 2.5e-08 | ok |
| h9-17:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.24 | 1 | 2.5e-08 | ok |
| h9-17:case-03:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-17:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-17:case-03:4 | direct | descendant | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-17:case-03:4 | hub (secondary) | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 178 | 0.18 | 0.25 | 1 | 9.6e-10 | ok |
| h9-17:case-04:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-17:case-04:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.24 | 1 | 2.6e-08 | ok |
| h9-17:case-04:1 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.21 | 1 | 1.1e-07 | ok |
| h9-17:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-17:case-04:2 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-17:case-04:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.19 | 0.24 | 1 | 1.6e-08 | ok |
| h9-17:case-04:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 34 | 0.18 | 0.21 | 1 | 4.0e-08 | ok |
| h9-17:case-04:3 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 178 | 0.18 | 0.26 | 1 | 4.0e-08 | ok |
| h9-17:case-04:4 | direct | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 498 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-17:case-04:4 | hub (secondary) | descendant | 288 | 288 | 0 | 1 nodes, 1 families | 516 | 0.18 | 0.23 | 1 | 4.3e-08 | ok |
| h9-17:case-05:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 7.7e-09 | ok |
| h9-17:case-05:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.25 | 1 | 7.7e-09 | ok |
| h9-17:case-05:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-05:1 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-05:2 | direct | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 70 | 0.19 | 0.21 | 1 | 2.6e-08 | ok |
| h9-17:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 72 | 72 | 0 | 1 nodes, 1 families | 268 | 0.18 | 0.24 | 1 | 6.4e-08 | ok |
| h9-17:case-05:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 178 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-17:case-05:3 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 358 | 0.18 | 0.23 | 1 | 5.8e-08 | ok |
| h9-17:case-05:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 174 | 0.18 | 0.21 | 1 | 2.1e-08 | ok |
| h9-17:case-05:4 | hub (secondary) | descendant | 144 | 144 | 0 | 1 nodes, 1 families | 354 | 0.18 | 0.24 | 1 | 4.7e-08 | ok |
| h9-17:case-06:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 5.6e-08 | ok |
| h9-17:case-06:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.19 | 0.26 | 1 | 2.6e-08 | ok |
| h9-17:case-06:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 174 | 0.18 | 0.26 | 1 | 2.5e-08 | ok |
| h9-17:case-06:1 | hub (secondary) | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 354 | 0.18 | 0.26 | 1 | 9.5e-08 | ok |
| h9-17:case-06:2 | direct | hidden_cause, with evidence | 1,944 | 1,944 | 0 | 0 nodes, 0 families | 3,760 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-17:case-06:2 | hub (secondary) | hidden_cause, with evidence | 288 | 288 | 0 | 2 nodes, 2 families | 2,302 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-17:case-06:3 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 6.6e-09 | ok |
| h9-17:case-06:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-17:case-06:4 | hub (secondary) | descendant | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-17:case-07:0 | direct | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 7.7e-09 | ok |
| h9-17:case-07:0 | hub (secondary) | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 7.7e-09 | ok |
| h9-17:case-07:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.24 | 1 | 7.6e-10 | ok |
| h9-17:case-07:1 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.18 | 0.24 | 1 | 6.0e-08 | ok |
| h9-17:case-07:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 136 | 0.18 | 0.21 | 1 | 1.2e-08 | ok |
| h9-17:case-07:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 5 nodes, 2 families | 284 | 0.18 | 0.24 | 1 | 9.1e-08 | ok |
| h9-17:case-07:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.20 | 1 | 2.2e-09 | ok |
| h9-17:case-07:3 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.24 | 1 | 2.2e-09 | ok |
| h9-17:case-07:4 | direct | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 498 | 0.19 | 0.23 | 1 | 1.9e-08 | ok |
| h9-17:case-07:4 | hub (secondary) | descendant | 288 | 288 | 0 | 1 nodes, 1 families | 516 | 0.18 | 0.25 | 1 | 2.4e-07 | ok |
| h9-17:case-08:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.24 | 1 | 3.6e-10 | ok |
| h9-17:case-08:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 3.6e-10 | ok |
| h9-17:case-08:1 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 166 | 0.18 | 0.21 | 1 | 2.3e-08 | ok |
| h9-17:case-08:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 82 | 0.18 | 0.24 | 1 | 2.4e-07 | ok |
| h9-17:case-08:2 | direct | hidden_cause, with evidence | 324 | 324 | 0 | 0 nodes, 0 families | 756 | 0.18 | 0.25 | 1 | 3.7e-08 | ok |
| h9-17:case-08:2 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 2 families | 1,730 | 0.18 | 0.23 | 1 | 9.7e-08 | ok |
| h9-17:case-08:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 250 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-17:case-08:3 | hub (secondary) | hidden_cause, with evidence | 486 | 486 | 0 | 4 nodes, 3 families | 2,078 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-17:case-08:4 | direct | descendant | 324 | 324 | 0 | 0 nodes, 0 families | 1,008 | 0.18 | 0.24 | 1 | 8.2e-09 | ok |
| h9-17:case-08:4 | hub (secondary) | descendant | 486 | 486 | 0 | 3 nodes, 2 families | 2,050 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-17:case-09:0 | direct | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 3.6e-10 | ok |
| h9-17:case-09:0 | hub (secondary) | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 3.6e-10 | ok |
| h9-17:case-09:1 | direct | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.21 | 1 | 2.5e-08 | ok |
| h9-17:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.21 | 1 | 2.5e-08 | ok |
| h9-17:case-09:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.22 | 1 | 2.2e-09 | ok |
| h9-17:case-09:2 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.25 | 1 | 2.2e-09 | ok |
| h9-17:case-09:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.21 | 1 | 3.4e-08 | ok |
| h9-17:case-09:3 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-17:case-09:4 | direct | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 2.2e-08 | ok |
| h9-17:case-09:4 | hub (secondary) | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-18:case-00:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 1.1e-08 | ok |
| h9-18:case-00:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.25 | 1 | 1.1e-08 | ok |
| h9-18:case-00:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.26 | 1 | 1.2e-08 | ok |
| h9-18:case-00:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-18:case-00:2 | direct | hidden_cause, with evidence | 108 | 108 | 0 | 0 nodes, 0 families | 138 | 0.18 | 0.20 | 1 | 2.6e-08 | ok |
| h9-18:case-00:2 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 196 | 0.19 | 0.25 | 1 | 9.4e-08 | ok |
| h9-18:case-00:3 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.20 | 1 | 2.3e-08 | ok |
| h9-18:case-00:3 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-18:case-00:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-18:case-00:4 | hub (secondary) | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.19 | 0.26 | 1 | 3.4e-08 | ok |
| h9-18:case-01:0 | direct | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.21 | 1 | 1.9e-08 | ok |
| h9-18:case-01:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.19 | 0.24 | 1 | 1.6e-07 | ok |
| h9-18:case-01:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.23 | 1 | 1.6e-08 | ok |
| h9-18:case-01:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 114 | 0.18 | 0.24 | 1 | 7.5e-08 | ok |
| h9-18:case-01:2 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 72 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-18:case-01:2 | hub (secondary) | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 174 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-18:case-01:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 632 | 0.18 | 0.23 | 1 | 7.2e-08 | ok |
| h9-18:case-01:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 7 nodes, 2 families | 736 | 0.19 | 0.26 | 1 | 4.7e-08 | ok |
| h9-18:case-01:4 | direct | descendant | 36 | 36 | 0 | 0 nodes, 0 families | 134 | 0.18 | 0.24 | 1 | 8.7e-08 | ok |
| h9-18:case-01:4 | hub (secondary) | descendant | 96 | 96 | 0 | 4 nodes, 2 families | 350 | 0.19 | 0.24 | 1 | 8.7e-08 | ok |
| h9-18:case-02:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-18:case-02:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-18:case-02:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-18:case-02:1 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-18:case-02:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,778 | 0.18 | 0.26 | 1 | 1.4e-08 | ok |
| h9-18:case-02:2 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,778 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-18:case-02:3 | direct | hidden_cause, with evidence | 1,944 | 1,944 | 0 | 0 nodes, 0 families | 2,902 | 0.18 | 0.23 | 1 | 8.9e-08 | ok |
| h9-18:case-02:3 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 10 nodes, 2 families | 1,376 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-18:case-02:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-18:case-02:4 | hub (secondary) | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.25 | 1 | 3.2e-08 | ok |
| h9-18:case-03:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.25 | 1 | 1.5e-08 | ok |
| h9-18:case-03:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.23 | 1 | 1.5e-08 | ok |
| h9-18:case-03:1 | direct | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.23 | 1 | 2.3e-08 | ok |
| h9-18:case-03:1 | hub (secondary) | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.24 | 1 | 2.3e-08 | ok |
| h9-18:case-03:2 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-18:case-03:2 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-18:case-03:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.19 | 0.24 | 1 | 1.4e-08 | ok |
| h9-18:case-03:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.19 | 0.25 | 1 | 1.4e-08 | ok |
| h9-18:case-03:4 | direct | descendant | 108 | 108 | 0 | 0 nodes, 0 families | 254 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-18:case-03:4 | hub (secondary) | descendant | 96 | 96 | 0 | 4 nodes, 2 families | 294 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-18:case-04:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 8.6e-09 | ok |
| h9-18:case-04:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.23 | 1 | 8.6e-09 | ok |
| h9-18:case-04:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-18:case-04:1 | hub (secondary) | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.19 | 0.24 | 1 | 6.9e-08 | ok |
| h9-18:case-04:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.23 | 1 | 4.8e-08 | ok |
| h9-18:case-04:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 104 | 0.18 | 0.23 | 1 | 7.1e-08 | ok |
| h9-18:case-04:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.26 | 1 | 3.8e-08 | ok |
| h9-18:case-04:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 104 | 0.18 | 0.24 | 1 | 2.2e-07 | ok |
| h9-18:case-04:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 92 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-18:case-04:4 | hub (secondary) | descendant | 16 | 16 | 0 | 3 nodes, 2 families | 152 | 0.19 | 0.25 | 1 | 2.9e-08 | ok |
| h9-18:case-05:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 8.6e-09 | ok |
| h9-18:case-05:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 8.6e-09 | ok |
| h9-18:case-05:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 70 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-18:case-05:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 2 nodes, 2 families | 194 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-18:case-05:2 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.18 | 0.23 | 1 | 8.0e-08 | ok |
| h9-18:case-05:2 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.24 | 1 | 8.0e-08 | ok |
| h9-18:case-05:3 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 8.6e-08 | ok |
| h9-18:case-05:3 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.26 | 1 | 8.6e-08 | ok |
| h9-18:case-05:4 | direct | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-18:case-05:4 | hub (secondary) | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-18:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.25 | 1 | 4.0e-08 | ok |
| h9-18:case-06:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-18:case-06:1 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 74 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-18:case-06:1 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 92 | 0.18 | 0.24 | 1 | 7.3e-08 | ok |
| h9-18:case-06:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.22 | 1 | 4.5e-08 | ok |
| h9-18:case-06:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 42 | 0.19 | 0.25 | 1 | 4.5e-08 | ok |
| h9-18:case-06:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.18 | 0.21 | 1 | 9.6e-09 | ok |
| h9-18:case-06:3 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-18:case-06:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 154 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-18:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 3 nodes, 2 families | 154 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-18:case-07:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-18:case-07:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.23 | 1 | 1.9e-08 | ok |
| h9-18:case-07:1 | direct | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-18:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 3 nodes, 2 families | 158 | 0.18 | 0.24 | 1 | 2.5e-07 | ok |
| h9-18:case-07:2 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 334 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-18:case-07:2 | hub (secondary) | hidden_cause, with evidence | 256 | 256 | 0 | 2 nodes, 2 families | 358 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-18:case-07:3 | direct | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 176 | 0.19 | 0.26 | 1 | 8.2e-08 | ok |
| h9-18:case-07:3 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 158 | 0.18 | 0.25 | 1 | 2.9e-07 | ok |
| h9-18:case-07:4 | direct | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.18 | 0.24 | 1 | 6.7e-09 | ok |
| h9-18:case-07:4 | hub (secondary) | descendant | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.25 | 1 | 6.7e-09 | ok |
| h9-18:case-08:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-18:case-08:0 | hub (secondary) | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-18:case-08:1 | direct | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-18:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 100 | 0.18 | 0.23 | 1 | 5.8e-08 | ok |
| h9-18:case-08:2 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 114 | 0.18 | 0.25 | 1 | 5.4e-08 | ok |
| h9-18:case-08:2 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 7 nodes, 2 families | 672 | 0.19 | 0.24 | 1 | 2.3e-08 | ok |
| h9-18:case-08:3 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 306 | 0.18 | 0.23 | 1 | 2.6e-08 | ok |
| h9-18:case-08:3 | hub (secondary) | hidden_cause, with evidence | 128 | 128 | 0 | 5 nodes, 2 families | 594 | 0.18 | 0.23 | 1 | 2.5e-08 | ok |
| h9-18:case-08:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 384 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-18:case-08:4 | hub (secondary) | descendant | 128 | 128 | 0 | 5 nodes, 2 families | 466 | 0.18 | 0.25 | 1 | 5.4e-08 | ok |
| h9-18:case-09:0 | direct | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-18:case-09:0 | hub (secondary) | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-18:case-09:1 | direct | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-18:case-09:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.23 | 1 | 2.5e-07 | ok |
| h9-18:case-09:2 | direct | hidden_cause, with evidence | 72 | 72 | 0 | 0 nodes, 0 families | 200 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-18:case-09:2 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 2 families | 272 | 0.19 | 0.23 | 1 | 5.7e-08 | ok |
| h9-18:case-09:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 108 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-18:case-09:3 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 9 nodes, 2 families | 1,378 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-18:case-09:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 440 | 0.18 | 0.25 | 1 | 5.5e-08 | ok |
| h9-18:case-09:4 | hub (secondary) | descendant | 48 | 48 | 0 | 6 nodes, 2 families | 420 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-19:case-00:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.25 | 1 | 1.4e-08 | ok |
| h9-19:case-00:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.19 | 0.23 | 1 | 1.1e-07 | ok |
| h9-19:case-00:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 156 | 0.18 | 0.23 | 1 | 2.6e-09 | ok |
| h9-19:case-00:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 2 families | 780 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-19:case-00:2 | direct | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 766 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-19:case-00:2 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 6 nodes, 4 families | 3,056 | 0.18 | 0.24 | 1 | 5.6e-08 | ok |
| h9-19:case-00:3 | direct | hidden_cause, with evidence | 1,944 | 1,944 | 0 | 0 nodes, 0 families | 2,388 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-19:case-00:3 | hub (secondary) | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,176 | 0.18 | 0.24 | 1 | 6.4e-08 | ok |
| h9-19:case-00:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 256 | 0.18 | 0.26 | 1 | 6.5e-08 | ok |
| h9-19:case-00:4 | hub (secondary) | descendant | 1,728 | 1,728 | 0 | 8 nodes, 3 families | 6,534 | 0.18 | 0.27 | 1 | 6.5e-08 | ok |
| h9-19:case-01:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.26 | 1 | 1.7e-08 | ok |
| h9-19:case-01:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 96 | 0.19 | 0.26 | 1 | 3.1e-08 | ok |
| h9-19:case-01:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 620 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-19:case-01:1 | hub (secondary) | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 4 nodes, 1 families | 8,372 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-19:case-01:2 | direct | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-19:case-01:2 | hub (secondary) | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 1 families | 240 | 0.18 | 0.25 | 1 | 2.1e-08 | ok |
| h9-19:case-01:3 | direct | hidden_cause, with evidence | 192 | 192 | 0 | 0 nodes, 0 families | 740 | 0.18 | 0.22 | 1 | 8.4e-08 | ok |
| h9-19:case-01:3 | hub (secondary) | hidden_cause, with evidence | 576 | 576 | 0 | 3 nodes, 3 families | 2,258 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-19:case-01:4 | direct | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 60 | 0.18 | 0.25 | 1 | 7.1e-09 | ok |
| h9-19:case-01:4 | hub (secondary) | descendant | 16 | 16 | 0 | 3 nodes, 2 families | 166 | 0.18 | 0.25 | 1 | 1.7e-07 | ok |
| h9-19:case-02:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 7.7e-09 | ok |
| h9-19:case-02:0 | hub (secondary) | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 7.7e-09 | ok |
| h9-19:case-02:1 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 272 | 0.18 | 0.24 | 1 | 5.7e-08 | ok |
| h9-19:case-02:1 | hub (secondary) | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 516 | 0.18 | 0.23 | 1 | 5.7e-08 | ok |
| h9-19:case-02:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 44 | 0.18 | 0.24 | 1 | 9.3e-08 | ok |
| h9-19:case-02:2 | hub (secondary) | hidden_cause, no other evidence | 16 | 16 | 0 | 2 nodes, 2 families | 96 | 0.19 | 0.25 | 1 | 8.6e-08 | ok |
| h9-19:case-02:3 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.18 | 0.21 | 1 | 3.1e-08 | ok |
| h9-19:case-02:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-19:case-02:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 144 | 0.18 | 0.25 | 1 | 8.3e-08 | ok |
| h9-19:case-02:4 | hub (secondary) | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 584 | 0.18 | 0.26 | 1 | 3.7e-08 | ok |
| h9-19:case-03:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.26 | 1 | 3.2e-08 | ok |
| h9-19:case-03:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.19 | 0.26 | 1 | 3.2e-08 | ok |
| h9-19:case-03:1 | direct | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-19:case-03:1 | hub (secondary) | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.26 | 1 | 2.3e-08 | ok |
| h9-19:case-03:2 | direct | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-19:case-03:2 | hub (secondary) | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-19:case-03:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-19:case-03:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-19:case-03:4 | direct | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 178 | 0.18 | 0.24 | 1 | 2.3e-09 | ok |
| h9-19:case-03:4 | hub (secondary) | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.25 | 1 | 9.8e-09 | ok |
| h9-19:case-04:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 1.5e-08 | ok |
| h9-19:case-04:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-19:case-04:1 | direct | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-19:case-04:1 | hub (secondary) | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 120 | 0.18 | 0.25 | 1 | 8.3e-08 | ok |
| h9-19:case-04:2 | direct | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-19:case-04:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 80 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-19:case-04:3 | direct | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 802 | 0.18 | 0.26 | 1 | 4.6e-08 | ok |
| h9-19:case-04:3 | hub (secondary) | hidden_cause, with evidence | 576 | 576 | 0 | 3 nodes, 3 families | 2,014 | 0.18 | 0.24 | 1 | 5.9e-08 | ok |
| h9-19:case-04:4 | direct | descendant | 1,152 | 1,152 | 0 | 0 nodes, 0 families | 3,180 | 0.18 | 0.26 | 1 | 1.4e-07 | ok |
| h9-19:case-04:4 | hub (secondary) | descendant | 1,152 | 1,152 | 0 | 3 nodes, 3 families | 4,284 | 0.19 | 0.25 | 1 | 4.1e-08 | ok |
| h9-19:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.26 | 1 | 1.4e-08 | ok |
| h9-19:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.19 | 0.26 | 1 | 1.1e-07 | ok |
| h9-19:case-05:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-19:case-05:1 | hub (secondary) | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 160 | 0.19 | 0.23 | 1 | 2.3e-08 | ok |
| h9-19:case-05:2 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 80 | 0.18 | 0.20 | 1 | 2.4e-09 | ok |
| h9-19:case-05:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 196 | 0.18 | 0.25 | 1 | 6.2e-08 | ok |
| h9-19:case-05:3 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 6.3e-09 | ok |
| h9-19:case-05:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 180 | 0.18 | 0.24 | 1 | 9.0e-09 | ok |
| h9-19:case-05:4 | direct | descendant | 8,748 | 8,748 | 0 | 0 nodes, 0 families | 13,182 | 0.19 | 0.24 | 1 | 4.3e-08 | ok |
| h9-19:case-05:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 3 nodes, 3 families | 3,616 | 0.18 | 0.25 | 1 | 4.7e-08 | ok |
| h9-19:case-06:0 | direct | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 4.8e-08 | ok |
| h9-19:case-06:0 | hub (secondary) | all_causes | 108 | 108 | 0 | 5 nodes, 2 families | 1,426 | 0.19 | 0.27 | 1 | 1.8e-08 | ok |
| h9-19:case-06:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.4e-08 | ok |
| h9-19:case-06:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-19:case-06:2 | direct | hidden_cause, with evidence | 6,912 | 6,912 | 0 | 0 nodes, 0 families | 14,396 | 0.18 | 0.24 | 1 | 4.7e-10 | ok |
| h9-19:case-06:2 | hub (secondary) | hidden_cause, with evidence | 6,912 | 6,912 | 0 | 3 nodes, 3 families | 22,470 | 0.18 | 0.23 | 1 | 7.0e-09 | ok |
| h9-19:case-06:3 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.24 | 1 | 2.4e-08 | ok |
| h9-19:case-06:3 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-19:case-06:4 | direct | descendant | 17,496 | 17,496 | 0 | 0 nodes, 0 families | 21,660 | 0.18 | 0.24 | 1 | 1.0e-07 | ok |
| h9-19:case-06:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 3 nodes, 3 families | 8,388 | 0.18 | 0.24 | 1 | 7.6e-08 | ok |
| h9-19:case-07:0 | direct | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 20 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-19:case-07:0 | hub (secondary) | all_causes | 432 | 432 | 0 | 9 nodes, 4 families | 4,256 | 0.19 | 0.27 | 1 | 2.2e-08 | ok |
| h9-19:case-07:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-19:case-07:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-19:case-07:2 | direct | hidden_cause, with evidence | 2,916 | 2,916 | 0 | 0 nodes, 0 families | 4,394 | 0.18 | 0.24 | 1 | 1.1e-08 | ok |
| h9-19:case-07:2 | hub (secondary) | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 2 nodes, 2 families | 1,848 | 0.18 | 0.24 | 1 | 4.1e-08 | ok |
| h9-19:case-07:3 | direct | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 0 nodes, 0 families | 3,740 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-19:case-07:3 | hub (secondary) | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 3 nodes, 3 families | 4,772 | 0.18 | 0.24 | 1 | 5.1e-08 | ok |
| h9-19:case-07:4 | direct | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 70 | 0.18 | 0.25 | 1 | 6.0e-08 | ok |
| h9-19:case-07:4 | hub (secondary) | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 118 | 0.18 | 0.24 | 1 | 9.0e-08 | ok |
| h9-19:case-08:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.19 | 0.25 | 1 | 6.5e-09 | ok |
| h9-19:case-08:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 6.5e-09 | ok |
| h9-19:case-08:1 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.4e-08 | ok |
| h9-19:case-08:1 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-19:case-08:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-19:case-08:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.19 | 0.25 | 1 | 2.4e-08 | ok |
| h9-19:case-08:3 | direct | hidden_cause, with evidence | 8,748 | 8,748 | 0 | 0 nodes, 0 families | 13,152 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-19:case-08:3 | hub (secondary) | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 2 nodes, 2 families | 3,462 | 0.19 | 0.24 | 1 | 6.3e-08 | ok |
| h9-19:case-08:4 | direct | descendant | 17,496 | 17,496 | 0 | 0 nodes, 0 families | 17,804 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-19:case-08:4 | hub (secondary) | descendant | 3,072 | 3,072 | 0 | 3 nodes, 3 families | 4,488 | 0.18 | 0.26 | 1 | 5.2e-07 | ok |
| h9-19:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-19:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 86 | 0.18 | 0.25 | 1 | 1.7e-08 | ok |
| h9-19:case-09:1 | direct | hidden_cause, with evidence | 108 | 108 | 0 | 0 nodes, 0 families | 174 | 0.18 | 0.25 | 1 | 2.2e-08 | ok |
| h9-19:case-09:1 | hub (secondary) | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 378 | 0.19 | 0.26 | 1 | 4.9e-08 | ok |
| h9-19:case-09:2 | direct | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-19:case-09:2 | hub (secondary) | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-19:case-09:3 | direct | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 66 | 0.18 | 0.25 | 1 | 1.1e-08 | ok |
| h9-19:case-09:3 | hub (secondary) | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 210 | 0.18 | 0.24 | 1 | 7.1e-08 | ok |
| h9-19:case-09:4 | direct | descendant | 65,536 | 65,536 | 0 | 0 nodes, 0 families | 161,924 | 0.18 | 0.40 | 1 | 8.9e-09 | ok |
| h9-19:case-09:4 | hub (secondary) | descendant | 147,456 | 147,456 | 0 | 3 nodes, 1 families | 273,090 | 0.18 | 0.42 | 1 | 5.1e-08 | ok |
| h9-20:case-00:0 | direct | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 564 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-20:case-00:0 | hub (secondary) | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.19 | 0.25 | 1 | 4.9e-08 | ok |
| h9-20:case-00:1 | direct | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,126 | 0.18 | 0.24 | 1 | 6.4e-08 | ok |
| h9-20:case-00:1 | hub (secondary) | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,126 | 0.18 | 0.25 | 1 | 6.4e-08 | ok |
| h9-20:case-00:2 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 510 | 0.18 | 0.22 | 1 | 4.0e-08 | ok |
| h9-20:case-00:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 156 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-20:case-00:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,188 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-20:case-00:3 | hub (secondary) | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 2 nodes, 1 families | 8,840 | 0.19 | 0.23 | 1 | 1.0e-07 | ok |
| h9-20:case-00:4 | direct | descendant | 1,024 | 1,024 | 0 | 0 nodes, 0 families | 1,588 | 0.18 | 0.23 | 1 | 8.4e-08 | ok |
| h9-20:case-00:4 | hub (secondary) | descendant | 64 | 64 | 0 | 2 nodes, 1 families | 324 | 0.19 | 0.24 | 1 | 8.4e-08 | ok |
| h9-20:case-01:0 | direct | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-20:case-01:0 | hub (secondary) | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.0e-08 | ok |
| h9-20:case-01:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-20:case-01:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.25 | 1 | 2.9e-08 | ok |
| h9-20:case-01:2 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.23 | 1 | 8.0e-10 | ok |
| h9-20:case-01:2 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.24 | 1 | 8.0e-10 | ok |
| h9-20:case-01:3 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,524 | 0.18 | 0.25 | 1 | 3.1e-08 | ok |
| h9-20:case-01:3 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 2 nodes, 1 families | 8,638 | 0.19 | 0.25 | 1 | 7.2e-09 | ok |
| h9-20:case-01:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.24 | 1 | 2.2e-09 | ok |
| h9-20:case-01:4 | hub (secondary) | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.24 | 1 | 2.2e-09 | ok |
| h9-20:case-02:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.23 | 1 | 2.2e-08 | ok |
| h9-20:case-02:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.24 | 1 | 8.2e-08 | ok |
| h9-20:case-02:1 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,112 | 1.00 | 1.02 | 1 | 7.3e-09 | ok |
| h9-20:case-02:1 | hub (secondary) | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,112 | 0.69 | 0.71 | 1 | 7.3e-09 | ok |
| h9-20:case-02:2 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 270,540 | 1.03 | 1.09 | 1 | 1.1e-08 | ok |
| h9-20:case-02:2 | hub (secondary) | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 270,540 | 0.65 | 0.68 | 1 | 1.1e-08 | ok |
| h9-20:case-02:3 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,092 | 1.11 | 1.13 | 1 | 7.1e-08 | ok |
| h9-20:case-02:3 | hub (secondary) | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,092 | 1.01 | 1.10 | 1 | 7.1e-08 | ok |
| h9-20:case-02:4 | direct | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 716 | 0.18 | 0.23 | 1 | 9.5e-08 | ok |
| h9-20:case-02:4 | hub (secondary) | descendant | 96 | 96 | 0 | 2 nodes, 1 families | 598 | 0.18 | 0.23 | 1 | 9.5e-08 | ok |
| h9-20:case-03:0 | direct | all_causes | 486 | 486 | 0 | 0 nodes, 0 families | 510 | 0.18 | 0.24 | 1 | 1.0e-08 | ok |
| h9-20:case-03:0 | hub (secondary) | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 156 | 0.18 | 0.22 | 1 | 7.0e-08 | ok |
| h9-20:case-03:1 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 34,984 | 0.18 | 0.25 | 1 | 1.6e-08 | ok |
| h9-20:case-03:1 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 33,386 | 0.19 | 0.40 | 1 | 5.6e-08 | ok |
| h9-20:case-03:2 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-20:case-03:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-20:case-03:3 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,804 | 0.18 | 0.27 | 1 | 4.2e-08 | ok |
| h9-20:case-03:3 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,804 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-20:case-03:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,212 | 0.18 | 0.24 | 1 | 8.3e-08 | ok |
| h9-20:case-03:4 | hub (secondary) | descendant | 192 | 192 | 0 | 2 nodes, 1 families | 614 | 0.18 | 0.25 | 1 | 3.8e-08 | ok |
| h9-20:case-04:0 | direct | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 172 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-20:case-04:0 | hub (secondary) | all_causes | 36 | 36 | 0 | 2 nodes, 1 families | 116 | 0.18 | 0.24 | 1 | 2.4e-08 | ok |
| h9-20:case-04:1 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,208 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-20:case-04:1 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,208 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-20:case-04:2 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.24 | 1 | 6.2e-08 | ok |
| h9-20:case-04:2 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 6.2e-08 | ok |
| h9-20:case-04:3 | direct | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-20:case-04:3 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-20:case-04:4 | direct | descendant | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 33,344 | 0.18 | 0.24 | 1 | 7.3e-09 | ok |
| h9-20:case-04:4 | hub (secondary) | descendant | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 33,344 | 0.19 | 0.24 | 1 | 7.3e-09 | ok |
| h9-20:case-05:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 4.0e-09 | ok |
| h9-20:case-05:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.0e-09 | ok |
| h9-20:case-05:1 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,460 | 0.18 | 0.25 | 1 | 1.3e-08 | ok |
| h9-20:case-05:1 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 2 nodes, 1 families | 8,488 | 0.18 | 0.24 | 1 | 4.6e-08 | ok |
| h9-20:case-05:2 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 47,392 | 0.19 | 0.22 | 1 | 8.5e-08 | ok |
| h9-20:case-05:2 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 55,248 | 0.18 | 0.29 | 1 | 3.4e-08 | ok |
| h9-20:case-05:3 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.25 | 1 | 1.9e-07 | ok |
| h9-20:case-05:3 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.24 | 1 | 1.9e-07 | ok |
| h9-20:case-05:4 | direct | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 292 | 0.18 | 0.23 | 1 | 5.2e-08 | ok |
| h9-20:case-05:4 | hub (secondary) | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 406 | 0.18 | 0.23 | 1 | 5.2e-08 | ok |
| h9-20:case-06:0 | direct | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.26 | 1 | 2.2e-08 | ok |
| h9-20:case-06:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.23 | 1 | 8.2e-08 | ok |
| h9-20:case-06:1 | direct | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 133,224 | 1.07 | 1.09 | 1 | 8.4e-08 | ok |
| h9-20:case-06:1 | hub (secondary) | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 2 nodes, 1 families | 131,540 | 0.65 | 0.67 | 1 | 2.4e-08 | ok |
| h9-20:case-06:2 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 409,940 | 1.05 | 1.34 | 1 | 7.8e-08 | ok |
| h9-20:case-06:2 | hub (secondary) | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 409,940 | 0.77 | 1.34 | 1 | 7.8e-08 | ok |
| h9-20:case-06:3 | direct | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 426,388 | 0.91 | 1.36 | 1 | 2.7e-08 | ok |
| h9-20:case-06:3 | hub (secondary) | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 426,388 | 0.62 | 1.36 | 1 | 2.7e-08 | ok |
| h9-20:case-06:4 | direct | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.23 | 1 | 1.5e-08 | ok |
| h9-20:case-06:4 | hub (secondary) | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.24 | 1 | 4.3e-08 | ok |
| h9-20:case-07:0 | direct | all_causes | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,054 | 0.18 | 0.24 | 1 | 1.9e-09 | ok |
| h9-20:case-07:0 | hub (secondary) | all_causes | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,054 | 0.18 | 0.25 | 1 | 1.9e-09 | ok |
| h9-20:case-07:1 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,632 | 0.18 | 0.24 | 1 | 6.9e-08 | ok |
| h9-20:case-07:1 | hub (secondary) | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 2 nodes, 1 families | 2,340 | 0.18 | 0.26 | 1 | 6.9e-08 | ok |
| h9-20:case-07:2 | direct | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-20:case-07:2 | hub (secondary) | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.24 | 1 | 1.8e-08 | ok |
| h9-20:case-07:3 | direct | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,590 | 0.18 | 0.23 | 1 | 6.8e-08 | ok |
| h9-20:case-07:3 | hub (secondary) | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,590 | 0.18 | 0.24 | 1 | 6.8e-08 | ok |
| h9-20:case-07:4 | direct | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,422 | 0.17 | 0.24 | 1 | 2.8e-08 | ok |
| h9-20:case-07:4 | hub (secondary) | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,422 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-20:case-08:0 | direct | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 78 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-20:case-08:0 | hub (secondary) | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.23 | 1 | 1.2e-07 | ok |
| h9-20:case-08:1 | direct | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 136 | 0.19 | 0.25 | 1 | 4.1e-08 | ok |
| h9-20:case-08:1 | hub (secondary) | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 1 families | 182 | 0.19 | 0.25 | 1 | 4.1e-08 | ok |
| h9-20:case-08:2 | direct | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 30 | 0.19 | 0.25 | 1 | 4.8e-08 | ok |
| h9-20:case-08:2 | hub (secondary) | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-20:case-08:3 | direct | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 37,296 | 0.18 | 0.24 | 1 | 4.0e-08 | ok |
| h9-20:case-08:3 | hub (secondary) | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 38,588 | 0.18 | 0.25 | 1 | 7.9e-08 | ok |
| h9-20:case-08:4 | direct | descendant | 64 | 64 | 0 | 0 nodes, 0 families | 188 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-20:case-08:4 | hub (secondary) | descendant | 64 | 64 | 0 | 2 nodes, 1 families | 296 | 0.18 | 0.24 | 1 | 3.4e-08 | ok |
| h9-20:case-09:0 | direct | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 4.0e-09 | ok |
| h9-20:case-09:0 | hub (secondary) | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 4.0e-09 | ok |
| h9-20:case-09:1 | direct | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.24 | 1 | 4.9e-08 | ok |
| h9-20:case-09:1 | hub (secondary) | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.23 | 1 | 4.9e-08 | ok |
| h9-20:case-09:2 | direct | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 510 | 0.18 | 0.24 | 1 | 8.9e-09 | ok |
| h9-20:case-09:2 | hub (secondary) | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 156 | 0.19 | 0.24 | 1 | 3.3e-08 | ok |
| h9-20:case-09:3 | direct | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,228 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-20:case-09:3 | hub (secondary) | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,228 | 0.18 | 0.24 | 1 | 3.2e-08 | ok |
| h9-20:case-09:4 | direct | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.24 | 1 | 4.0e-09 | ok |
| h9-20:case-09:4 | hub (secondary) | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.23 | 1 | 4.0e-09 | ok |

**Direct form (judged): 1000 queries; 1000 ok; 0 R23 rows.**

Hub form (secondary, not a verdict): 1000 queries; 1000 ok; 0 not ok.

## Both forms per query (R45: the larger of the two is what L is read from)

- queries: 1000; measured in both forms: 1000; not measured in both (listed above with the reason): 0
- largest clique over both forms: 531,441 cells (`h9-12:case-04:2`: direct 531,441, hub 768)
- largest footprint over both forms: 1.11 GB (`h9-20:case-02:3`: direct 1.11, hub 1.01)
- queries whose direct form has the larger clique: 304
- queries with a form not under the budget: 0. Each counts for L as **not under the budget** at the larger of its two cliques (the measured one, or the sizes pass's for a form that gave no answer), so L stays below it (R39); none is left out of L's figures.

## Double-precision record, direct form (judged) (R43)

The same posterior summed out in double precision on the engine's own junction tree (`DoublePass`, no change to the core), a record beside the float32 posterior, never a replacement: the bar is judged on the float32 one.

- queries with a float32 posterior: 1000; with a double one: 1000
- worst double-vs-learner difference: 3.4845625773716193e-08
- float32 above the bar and double within it (own row): 0
- float32 above the bar and double above it: 0
- not computed (null, with the reason; null never excuses a miss): 0

## Double-precision record, hub form (secondary) (R43)

The same posterior summed out in double precision on the engine's own junction tree (`DoublePass`, no change to the core), a record beside the float32 posterior, never a replacement: the bar is judged on the float32 one.

- queries with a float32 posterior: 1000; with a double one: 1000
- worst double-vs-learner difference: 3.4845625773716193e-08
- float32 above the bar and double within it (own row): 0
- float32 above the bar and double above it: 0
- not computed (null, with the reason; null never excuses a miss): 0

## Engine used

- core: `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/core/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest 3da446e65476738306cbbc6d2c3f67e2baf4f04e8801c71630f5c662087d5b87); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/mebn/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest 6be0104fe9d0f8cf5c6c7fbc803cf5dee480b0105bd0281d049ad83255d90bb9); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-r44/target/dev-7f3fba424/learning/` (7f3fba4243d14145e1c1d65556fc0cdf98eccde1, classes digest d78c54f0dfd97b8361c79379989a994709d4070e5e0427dc913a7e3aa1b0650e)
- largest number of states of any attribute in the worlds: 4 (h9-01:A0); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

## References left out, per training world (plan 2.3)

| theory | relation rows checked in the training world | references left out | all worlds (training and cases): rows checked | left out |
|---|---|---|---|---|
| h9-01 | 15,000 | 0 | 15,520 | 0 |
| h9-02 | 8,400 | 0 | 8,720 | 0 |
| h9-03 | 13,200 | 0 | 13,640 | 0 |
| h9-04 | 15,000 | 0 | 15,520 | 0 |
| h9-05 | 9,600 | 0 | 9,960 | 0 |
| h9-06 | 18,600 | 0 | 19,200 | 0 |
| h9-07 | 15,000 | 0 | 15,520 | 0 |
| h9-08 | 9,600 | 0 | 9,960 | 0 |
| h9-09 | 18,600 | 0 | 19,200 | 0 |
| h9-10 | 13,200 | 0 | 13,640 | 0 |
| h9-11 | 11,400 | 0 | 11,840 | 0 |
| h9-12 | 15,000 | 0 | 15,520 | 0 |
| h9-13 | 11,400 | 0 | 11,840 | 0 |
| h9-14 | 13,800 | 0 | 14,280 | 0 |
| h9-15 | 15,000 | 0 | 15,520 | 0 |
| h9-16 | 18,600 | 0 | 19,200 | 0 |
| h9-17 | 8,400 | 0 | 8,720 | 0 |
| h9-18 | 13,200 | 0 | 13,640 | 0 |
| h9-19 | 9,600 | 0 | 9,960 | 0 |
| h9-20 | 13,200 | 0 | 13,640 | 0 |
