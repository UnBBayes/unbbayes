# H9 memory per query (R27)

One JVM per query under `heavyrun --max-gb 20`, `-Xmx19g`, sequential. **Footprint** = heavyrun's peak physical footprint (compressed and swapped pages included), the figure R17's 20.00 GB is judged on; **RSS** = the JVM's peak resident size. GB = 2^30 bytes. Bar for the difference: 1e-06. Cells of the largest clique and of all cliques are those of the compiled junction tree.

| query | kind | largest clique, plain order (cells) | largest clique, kept (cells) | restarts run | hub counts in the SSBN | all cliques (cells) | footprint GB | RSS GB | seconds | difference | status |
|---|---|---|---|---|---|---|---|---|---|---|---|
| h9-01:case-00:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.23 | 1 | 3.8e-08 | ok |
| h9-01:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 96 | 0.20 | 0.24 | 1 | 3.5e-08 | ok |
| h9-01:case-00:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.20 | 0.25 | 1 | 3.4e-08 | ok |
| h9-01:case-00:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.19 | 0.25 | 1 | 6.5e-08 | ok |
| h9-01:case-00:4 | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 154 | 0.22 | 0.23 | 1 | 8.3e-08 | ok |
| h9-01:case-01:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.21 | 0.23 | 1 | 1.6e-08 | ok |
| h9-01:case-01:1 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 3 families | 334 | 0.23 | 0.24 | 1 | 1.2e-08 | ok |
| h9-01:case-01:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 78 | 0.21 | 0.23 | 1 | 2.0e-08 | ok |
| h9-01:case-01:3 | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 408 | 0.14 | 0.22 | 1 | 2.6e-08 | ok |
| h9-01:case-01:4 | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 198 | 0.17 | 0.24 | 1 | 6.0e-08 | ok |
| h9-01:case-02:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.20 | 0.28 | 1 | 7.0e-08 | ok |
| h9-01:case-02:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.20 | 0.26 | 1 | 3.5e-08 | ok |
| h9-01:case-02:2 | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.20 | 0.22 | 1 | 1.4e-08 | ok |
| h9-01:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 70 | 0.24 | 0.26 | 1 | 1.8e-08 | ok |
| h9-01:case-02:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-01:case-03:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.20 | 0.22 | 1 | 1.6e-08 | ok |
| h9-01:case-03:1 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 642 | 0.23 | 0.25 | 1 | 6.5e-08 | ok |
| h9-01:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 52 | 0.18 | 0.26 | 1 | 1.4e-08 | ok |
| h9-01:case-03:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.10 | 0.21 | 1 | 3.6e-08 | ok |
| h9-01:case-03:4 | descendant | 192 | 192 | 0 | 4 nodes, 3 families | 1,410 | 0.22 | 0.24 | 1 | 8.0e-08 | ok |
| h9-01:case-04:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.26 | 1 | 2.8e-08 | ok |
| h9-01:case-04:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.22 | 1 | 7.3e-08 | ok |
| h9-01:case-04:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.21 | 1 | 3.6e-08 | ok |
| h9-01:case-04:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.10 | 0.22 | 1 | 1.3e-09 | ok |
| h9-01:case-04:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.22 | 1 | 2.4e-08 | ok |
| h9-01:case-05:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 8 | 0.27 | 0.28 | 1 | 1.0e-08 | ok |
| h9-01:case-05:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.22 | 1 | 7.3e-08 | ok |
| h9-01:case-05:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.24 | 0.26 | 1 | 7.5e-08 | ok |
| h9-01:case-05:3 | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 3 families | 462 | 0.18 | 0.26 | 1 | 5.0e-08 | ok |
| h9-01:case-05:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 30 | 0.23 | 0.25 | 1 | 2.6e-08 | ok |
| h9-01:case-06:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.13 | 0.22 | 1 | 1.8e-08 | ok |
| h9-01:case-06:1 | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.24 | 0.24 | 1 | 2.4e-08 | ok |
| h9-01:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 52 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-01:case-06:3 | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 538 | 0.14 | 0.22 | 1 | 2.0e-08 | ok |
| h9-01:case-06:4 | descendant | 192 | 192 | 0 | 2 nodes, 2 families | 408 | 0.18 | 0.27 | 1 | 1.8e-08 | ok |
| h9-01:case-07:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.22 | 0.24 | 1 | 3.3e-08 | ok |
| h9-01:case-07:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.18 | 0.25 | 1 | 4.9e-08 | ok |
| h9-01:case-07:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.23 | 0.25 | 1 | 3.5e-08 | ok |
| h9-01:case-07:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.15 | 0.25 | 1 | 3.6e-08 | ok |
| h9-01:case-07:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 372 | 0.24 | 0.26 | 1 | 2.3e-08 | ok |
| h9-01:case-08:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 126 | 0.18 | 0.26 | 1 | 3.3e-08 | ok |
| h9-01:case-08:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.15 | 0.25 | 1 | 2.9e-08 | ok |
| h9-01:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.13 | 0.23 | 1 | 1.8e-08 | ok |
| h9-01:case-08:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 202 | 0.13 | 0.22 | 1 | 7.7e-08 | ok |
| h9-01:case-08:4 | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.13 | 0.25 | 1 | 4.1e-08 | ok |
| h9-01:case-09:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 144 | 0.14 | 0.23 | 1 | 5.0e-08 | ok |
| h9-01:case-09:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.12 | 0.22 | 1 | 3.6e-08 | ok |
| h9-01:case-09:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.17 | 0.23 | 1 | 7.3e-08 | ok |
| h9-01:case-09:3 | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-01:case-09:4 | descendant | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.22 | 1 | 4.4e-09 | ok |
| h9-02:case-00:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 1.6e-08 | ok |
| h9-02:case-00:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.17 | 0.23 | 1 | 9.0e-08 | ok |
| h9-02:case-00:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 40 | 0.18 | 0.21 | 1 | 2.5e-08 | ok |
| h9-02:case-00:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.21 | 1 | 8.2e-08 | ok |
| h9-02:case-00:4 | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.22 | 1 | 2.7e-08 | ok |
| h9-02:case-01:0 | all_causes | 8 | 8 | 0 | 2 nodes, 1 families | 44 | 0.18 | 0.21 | 1 | 7.7e-08 | ok |
| h9-02:case-01:1 | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-02:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 2.8e-08 | ok |
| h9-02:case-01:3 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.23 | 1 | 3.5e-08 | ok |
| h9-02:case-01:4 | descendant | 8 | 8 | 0 | 2 nodes, 1 families | 44 | 0.10 | 0.22 | 1 | 3.3e-08 | ok |
| h9-02:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 4.1e-09 | ok |
| h9-02:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 10 | 0.13 | 0.22 | 1 | 1.6e-08 | ok |
| h9-02:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.22 | 1 | 3.3e-09 | ok |
| h9-02:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.21 | 1 | 3.5e-08 | ok |
| h9-02:case-02:4 | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.13 | 0.24 | 1 | 4.6e-08 | ok |
| h9-02:case-03:0 | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.13 | 0.23 | 1 | 1.4e-07 | ok |
| h9-02:case-03:1 | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.14 | 0.23 | 1 | 9.6e-09 | ok |
| h9-02:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.14 | 0.23 | 1 | 3.5e-08 | ok |
| h9-02:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.23 | 0.25 | 1 | 1.2e-07 | ok |
| h9-02:case-03:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.23 | 1 | 5.3e-09 | ok |
| h9-02:case-04:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.13 | 0.24 | 1 | 1.6e-09 | ok |
| h9-02:case-04:1 | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.10 | 0.21 | 1 | 9.6e-09 | ok |
| h9-02:case-04:2 | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.17 | 0.25 | 1 | 3.0e-09 | ok |
| h9-02:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-02:case-04:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 52 | 0.14 | 0.23 | 1 | 6.1e-08 | ok |
| h9-02:case-05:0 | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.11 | 0.21 | 1 | 1.8e-08 | ok |
| h9-02:case-05:1 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.21 | 0.23 | 1 | 1.4e-07 | ok |
| h9-02:case-05:2 | hidden_cause, no other evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.24 | 1 | 2.9e-08 | ok |
| h9-02:case-05:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 98 | 0.17 | 0.23 | 1 | 2.3e-08 | ok |
| h9-02:case-05:4 | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.18 | 0.24 | 1 | 1.6e-09 | ok |
| h9-02:case-06:0 | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-02:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 2 nodes, 1 families | 44 | 0.18 | 0.22 | 1 | 2.2e-08 | ok |
| h9-02:case-06:2 | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-02:case-06:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.22 | 1 | 2.4e-07 | ok |
| h9-02:case-06:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.17 | 0.22 | 1 | 4.4e-08 | ok |
| h9-02:case-07:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.25 | 1 | 1.4e-08 | ok |
| h9-02:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.14 | 0.21 | 1 | 2.8e-08 | ok |
| h9-02:case-07:2 | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.24 | 1 | 1.8e-08 | ok |
| h9-02:case-07:3 | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.23 | 1 | 1.8e-08 | ok |
| h9-02:case-07:4 | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 104 | 0.18 | 0.22 | 1 | 4.6e-08 | ok |
| h9-02:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 1.6e-08 | ok |
| h9-02:case-08:1 | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.10 | 0.23 | 1 | 3.0e-09 | ok |
| h9-02:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.11 | 0.23 | 1 | 2.8e-08 | ok |
| h9-02:case-08:3 | hidden_cause, with evidence | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.24 | 1 | 1.7e-08 | ok |
| h9-02:case-08:4 | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-02:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.11 | 0.22 | 1 | 2.7e-08 | ok |
| h9-02:case-09:1 | hidden_cause, with evidence | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.24 | 1 | 2.2e-08 | ok |
| h9-02:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 2.8e-08 | ok |
| h9-02:case-09:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 3.5e-08 | ok |
| h9-02:case-09:4 | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 68 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-03:case-00:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.26 | 1 | 1.3e-08 | ok |
| h9-03:case-00:1 | hidden_cause, with evidence | 144 | 144 | 0 | 3 nodes, 2 families | 768 | 0.11 | 0.24 | 1 | 1.1e-08 | ok |
| h9-03:case-00:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 892 | 0.18 | 0.22 | 1 | 2.7e-08 | ok |
| h9-03:case-00:3 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,286 | 0.19 | 0.23 | 1 | 4.1e-08 | ok |
| h9-03:case-00:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.0e-08 | ok |
| h9-03:case-01:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 128 | 0.18 | 0.26 | 1 | 6.0e-08 | ok |
| h9-03:case-01:1 | hidden_cause, with evidence | 384 | 384 | 0 | 3 nodes, 2 families | 958 | 0.16 | 0.25 | 1 | 1.3e-07 | ok |
| h9-03:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.3e-08 | ok |
| h9-03:case-01:3 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.22 | 1 | 1.8e-08 | ok |
| h9-03:case-01:4 | descendant | 384 | 384 | 0 | 3 nodes, 2 families | 936 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-03:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.16 | 0.24 | 1 | 2.8e-08 | ok |
| h9-03:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.16 | 0.24 | 1 | 1.8e-08 | ok |
| h9-03:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.24 | 1 | 1.9e-08 | ok |
| h9-03:case-02:3 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.22 | 1 | 1.2e-08 | ok |
| h9-03:case-02:4 | descendant | 384 | 384 | 0 | 3 nodes, 2 families | 1,030 | 0.17 | 0.24 | 1 | 1.3e-07 | ok |
| h9-03:case-03:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.12 | 0.23 | 1 | 7.3e-09 | ok |
| h9-03:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.10 | 0.22 | 1 | 2.4e-08 | ok |
| h9-03:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.10 | 0.21 | 1 | 1.3e-08 | ok |
| h9-03:case-03:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,728 | 0.23 | 0.25 | 1 | 4.0e-08 | ok |
| h9-03:case-03:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 860 | 0.18 | 0.22 | 1 | 2.8e-08 | ok |
| h9-03:case-04:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.8e-08 | ok |
| h9-03:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.10 | 0.24 | 1 | 3.5e-08 | ok |
| h9-03:case-04:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,288 | 0.22 | 0.24 | 1 | 2.9e-08 | ok |
| h9-03:case-04:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 2,114 | 0.18 | 0.22 | 1 | 3.4e-08 | ok |
| h9-03:case-04:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-05:0 | all_causes | 36 | 36 | 0 | 2 nodes, 1 families | 188 | 0.13 | 0.23 | 1 | 2.1e-08 | ok |
| h9-03:case-05:1 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.23 | 0.25 | 1 | 5.3e-08 | ok |
| h9-03:case-05:2 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.18 | 0.23 | 1 | 8.9e-09 | ok |
| h9-03:case-05:3 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 22 | 0.17 | 0.21 | 1 | 1.2e-08 | ok |
| h9-03:case-05:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.15 | 0.24 | 1 | 3.4e-08 | ok |
| h9-03:case-06:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.14 | 0.23 | 1 | 2.4e-08 | ok |
| h9-03:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-03:case-06:2 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-03:case-06:3 | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 642 | 0.18 | 0.25 | 1 | 3.9e-08 | ok |
| h9-03:case-06:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.23 | 0.25 | 1 | 2.5e-08 | ok |
| h9-03:case-07:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 834 | 0.18 | 0.23 | 1 | 1.2e-07 | ok |
| h9-03:case-07:1 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,546 | 0.17 | 0.25 | 1 | 4.2e-08 | ok |
| h9-03:case-07:2 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.10 | 0.24 | 1 | 3.1e-08 | ok |
| h9-03:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 32 | 0.23 | 0.25 | 1 | 3.0e-08 | ok |
| h9-03:case-07:4 | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,562 | 0.18 | 0.24 | 1 | 1.3e-07 | ok |
| h9-03:case-08:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 96 | 0.17 | 0.25 | 1 | 2.1e-08 | ok |
| h9-03:case-08:1 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,440 | 0.23 | 0.26 | 1 | 4.6e-08 | ok |
| h9-03:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 1.3e-08 | ok |
| h9-03:case-08:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,868 | 0.18 | 0.22 | 1 | 2.4e-08 | ok |
| h9-03:case-08:4 | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,304 | 0.17 | 0.24 | 1 | 4.9e-08 | ok |
| h9-03:case-09:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 834 | 0.23 | 0.25 | 1 | 5.7e-08 | ok |
| h9-03:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 28 | 0.19 | 0.25 | 1 | 4.1e-08 | ok |
| h9-03:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.3e-08 | ok |
| h9-03:case-09:3 | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.24 | 1 | 4.2e-08 | ok |
| h9-03:case-09:4 | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,206 | 0.13 | 0.23 | 1 | 1.3e-07 | ok |
| h9-04:case-00:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.22 | 1 | 1.7e-08 | ok |
| h9-04:case-00:1 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 282 | 0.17 | 0.24 | 1 | 5.3e-08 | ok |
| h9-04:case-00:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.10 | 0.23 | 1 | 7.5e-09 | ok |
| h9-04:case-00:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.11 | 0.22 | 1 | 3.5e-08 | ok |
| h9-04:case-00:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.10 | 0.22 | 1 | 1.8e-08 | ok |
| h9-04:case-01:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.25 | 1 | 5.0e-09 | ok |
| h9-04:case-01:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-01:2 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 21 | 0.18 | 0.22 | 1 | 4.0e-08 | ok |
| h9-04:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 7.1e-08 | ok |
| h9-04:case-01:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 870 | 0.18 | 0.21 | 1 | 3.6e-08 | ok |
| h9-04:case-02:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.26 | 1 | 5.1e-08 | ok |
| h9-04:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.15 | 0.24 | 1 | 2.7e-08 | ok |
| h9-04:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-04:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.21 | 1 | 6.1e-08 | ok |
| h9-04:case-02:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-04:case-03:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.15 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-03:1 | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 42 | 0.17 | 0.24 | 1 | 8.5e-08 | ok |
| h9-04:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.14 | 0.24 | 1 | 2.0e-08 | ok |
| h9-04:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-03:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.17 | 0.23 | 1 | 4.0e-08 | ok |
| h9-04:case-04:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.27 | 1 | 5.0e-09 | ok |
| h9-04:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 2.0e-08 | ok |
| h9-04:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-04:case-04:4 | descendant | 324 | 324 | 0 | 0 nodes, 0 families | 498 | 0.18 | 0.21 | 1 | 6.1e-08 | ok |
| h9-04:case-05:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.27 | 1 | 5.0e-09 | ok |
| h9-04:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.22 | 1 | 2.7e-08 | ok |
| h9-04:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-04:case-05:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 96 | 0.18 | 0.22 | 1 | 9.0e-08 | ok |
| h9-04:case-05:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 94 | 0.17 | 0.25 | 1 | 4.9e-08 | ok |
| h9-04:case-06:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.15 | 0.21 | 1 | 1.7e-08 | ok |
| h9-04:case-06:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-04:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.25 | 1 | 2.7e-08 | ok |
| h9-04:case-06:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-06:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.22 | 1 | 4.1e-08 | ok |
| h9-04:case-07:0 | all_causes | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.17 | 0.27 | 1 | 7.0e-10 | ok |
| h9-04:case-07:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-04:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.23 | 0.24 | 1 | 3.5e-08 | ok |
| h9-04:case-07:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 180 | 0.17 | 0.21 | 1 | 2.7e-08 | ok |
| h9-04:case-07:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.15 | 0.24 | 1 | 1.4e-08 | ok |
| h9-04:case-08:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.25 | 1 | 2.0e-08 | ok |
| h9-04:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.10 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.11 | 0.22 | 1 | 2.0e-08 | ok |
| h9-04:case-08:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-08:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.22 | 1 | 1.3e-07 | ok |
| h9-04:case-09:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.27 | 1 | 5.1e-08 | ok |
| h9-04:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 3.5e-08 | ok |
| h9-04:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-04:case-09:3 | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 114 | 0.18 | 0.22 | 1 | 5.0e-08 | ok |
| h9-04:case-09:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 4.3e-09 | ok |
| h9-05:case-00:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.25 | 1 | 4.4e-08 | ok |
| h9-05:case-00:1 | hidden_cause, with evidence | 256 | 256 | 0 | 8 nodes, 3 families | 794 | 0.17 | 0.26 | 1 | 6.0e-08 | ok |
| h9-05:case-00:2 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 1 nodes, 1 families | 14,682 | 0.17 | 0.23 | 1 | 9.4e-08 | ok |
| h9-05:case-00:3 | hidden_cause, with evidence | 48 | 48 | 0 | 4 nodes, 3 families | 200 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-05:case-00:4 | descendant | 24 | 24 | 0 | 2 nodes, 2 families | 106 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-05:case-01:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 1.5e-08 | ok |
| h9-05:case-01:1 | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 30 | 0.18 | 0.22 | 1 | 3.0e-08 | ok |
| h9-05:case-01:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.17 | 0.21 | 1 | 4.2e-08 | ok |
| h9-05:case-01:3 | hidden_cause, with evidence | 64 | 64 | 0 | 0 nodes, 0 families | 76 | 0.13 | 0.23 | 1 | 1.4e-08 | ok |
| h9-05:case-01:4 | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 90 | 0.14 | 0.25 | 1 | 2.6e-08 | ok |
| h9-05:case-02:0 | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.10 | 0.22 | 1 | 2.0e-08 | ok |
| h9-05:case-02:1 | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 106 | 0.18 | 0.24 | 1 | 3.8e-08 | ok |
| h9-05:case-02:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.18 | 0.23 | 1 | 3.0e-08 | ok |
| h9-05:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 4.7e-08 | ok |
| h9-05:case-02:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 70 | 0.18 | 0.26 | 1 | 1.4e-08 | ok |
| h9-05:case-03:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.25 | 1 | 1.5e-08 | ok |
| h9-05:case-03:1 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 1 nodes, 1 families | 13,798 | 0.27 | 0.23 | 1 | 8.6e-08 | ok |
| h9-05:case-03:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-05:case-03:3 | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 300 | 0.18 | 0.23 | 1 | 7.5e-09 | ok |
| h9-05:case-03:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.23 | 1 | 6.6e-09 | ok |
| h9-05:case-04:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.26 | 1 | 2.9e-08 | ok |
| h9-05:case-04:1 | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 2 nodes, 1 families | 4,884 | 0.17 | 0.24 | 1 | 4.4e-08 | ok |
| h9-05:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.14 | 0.23 | 1 | 4.7e-08 | ok |
| h9-05:case-04:3 | hidden_cause, with evidence | 162 | 162 | 0 | 1 nodes, 1 families | 408 | 0.18 | 0.25 | 1 | 2.5e-08 | ok |
| h9-05:case-04:4 | descendant | 4,374 | 4,374 | 0 | 2 nodes, 1 families | 4,792 | 0.16 | 0.25 | 1 | 2.9e-08 | ok |
| h9-05:case-05:0 | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.17 | 0.25 | 1 | 7.5e-09 | ok |
| h9-05:case-05:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 176 | 0.10 | 0.22 | 1 | 2.7e-08 | ok |
| h9-05:case-05:2 | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 1 nodes, 1 families | 1,704 | 0.18 | 0.26 | 1 | 5.9e-08 | ok |
| h9-05:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.22 | 0.24 | 1 | 4.7e-08 | ok |
| h9-05:case-05:4 | descendant | 12 | 12 | 0 | 3 nodes, 2 families | 108 | 0.18 | 0.26 | 1 | 1.2e-08 | ok |
| h9-05:case-06:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.24 | 0.26 | 1 | 1.7e-08 | ok |
| h9-05:case-06:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.17 | 0.23 | 1 | 9.8e-08 | ok |
| h9-05:case-06:2 | hidden_cause, with evidence | 162 | 162 | 0 | 2 nodes, 1 families | 344 | 0.10 | 0.25 | 1 | 3.7e-08 | ok |
| h9-05:case-06:3 | hidden_cause, with evidence | 486 | 486 | 0 | 1 nodes, 1 families | 1,606 | 0.17 | 0.24 | 1 | 4.3e-08 | ok |
| h9-05:case-06:4 | descendant | 16 | 16 | 0 | 2 nodes, 1 families | 142 | 0.13 | 0.25 | 1 | 6.6e-08 | ok |
| h9-05:case-07:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.15 | 0.23 | 1 | 2.9e-08 | ok |
| h9-05:case-07:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.16 | 0.24 | 1 | 2.9e-08 | ok |
| h9-05:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 4.7e-08 | ok |
| h9-05:case-07:3 | hidden_cause, with evidence | 256 | 256 | 0 | 0 nodes, 0 families | 268 | 0.17 | 0.22 | 1 | 5.3e-08 | ok |
| h9-05:case-07:4 | descendant | 108 | 108 | 0 | 2 nodes, 2 families | 736 | 0.17 | 0.25 | 1 | 6.0e-09 | ok |
| h9-05:case-08:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 64 | 0.13 | 0.22 | 1 | 1.1e-08 | ok |
| h9-05:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.10 | 0.22 | 1 | 3.4e-08 | ok |
| h9-05:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 48 | 0.14 | 0.24 | 1 | 2.6e-08 | ok |
| h9-05:case-08:3 | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,488 | 0.17 | 0.25 | 1 | 6.6e-08 | ok |
| h9-05:case-08:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.22 | 1 | 2.9e-08 | ok |
| h9-05:case-09:0 | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.27 | 1 | 3.5e-08 | ok |
| h9-05:case-09:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.13 | 0.23 | 1 | 6.8e-08 | ok |
| h9-05:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 4.7e-08 | ok |
| h9-05:case-09:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 4 nodes, 3 families | 284 | 0.18 | 0.25 | 1 | 3.3e-08 | ok |
| h9-05:case-09:4 | descendant | 1,458 | 1,458 | 0 | 1 nodes, 1 families | 1,732 | 0.17 | 0.25 | 1 | 3.4e-08 | ok |
| h9-06:case-00:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 6.6e-09 | ok |
| h9-06:case-00:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.17 | 0.21 | 1 | 1.3e-08 | ok |
| h9-06:case-00:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.16 | 0.25 | 1 | 3.9e-08 | ok |
| h9-06:case-00:3 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,400 | 0.46 | 0.94 | 1 | 3.2e-08 | ok |
| h9-06:case-00:4 | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-06:case-01:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-06:case-01:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.21 | 1 | 1.0e-07 | ok |
| h9-06:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.6e-08 | ok |
| h9-06:case-01:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-01:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 6.2e-09 | ok |
| h9-06:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.27 | 1 | 1.8e-08 | ok |
| h9-06:case-02:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.22 | 1 | 4.6e-08 | ok |
| h9-06:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.21 | 1 | 1.7e-08 | ok |
| h9-06:case-02:3 | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.17 | 0.22 | 1 | 2.9e-08 | ok |
| h9-06:case-02:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 428 | 0.17 | 0.22 | 1 | 7.7e-08 | ok |
| h9-06:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.27 | 1 | 9.9e-09 | ok |
| h9-06:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-03:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.22 | 1 | 8.0e-08 | ok |
| h9-06:case-03:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-06:case-03:4 | descendant | 512 | 512 | 0 | 1 nodes, 1 families | 1,140 | 0.18 | 0.24 | 1 | 9.2e-08 | ok |
| h9-06:case-04:0 | all_causes | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,080 | 0.36 | 0.75 | 1 | 2.7e-08 | ok |
| h9-06:case-04:1 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.19 | 0.22 | 1 | 8.0e-08 | ok |
| h9-06:case-04:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.7e-08 | ok |
| h9-06:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.6e-08 | ok |
| h9-06:case-04:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 652 | 0.18 | 0.23 | 1 | 8.3e-08 | ok |
| h9-06:case-05:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 100 | 0.18 | 0.22 | 1 | 8.2e-08 | ok |
| h9-06:case-05:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-06:case-05:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.21 | 1 | 1.4e-08 | ok |
| h9-06:case-05:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.22 | 1 | 1.7e-08 | ok |
| h9-06:case-05:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.22 | 0.21 | 1 | 4.8e-08 | ok |
| h9-06:case-06:0 | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 260 | 0.18 | 0.23 | 1 | 1.1e-07 | ok |
| h9-06:case-06:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 112 | 0.18 | 0.22 | 1 | 9.1e-09 | ok |
| h9-06:case-06:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.13 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-06:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.20 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-06:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 6.2e-09 | ok |
| h9-06:case-07:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.22 | 1 | 5.2e-08 | ok |
| h9-06:case-07:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.21 | 1 | 1.7e-08 | ok |
| h9-06:case-07:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 156 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-06:case-07:3 | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 260 | 0.10 | 0.21 | 1 | 2.2e-08 | ok |
| h9-06:case-07:4 | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 172 | 0.19 | 0.23 | 1 | 2.3e-08 | ok |
| h9-06:case-08:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.25 | 1 | 6.6e-09 | ok |
| h9-06:case-08:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.15 | 0.23 | 1 | 1.4e-08 | ok |
| h9-06:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-08:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.24 | 1 | 1.4e-08 | ok |
| h9-06:case-08:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-06:case-09:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 6.6e-09 | ok |
| h9-06:case-09:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.7e-08 | ok |
| h9-06:case-09:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-06:case-09:3 | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.17 | 0.21 | 1 | 2.9e-08 | ok |
| h9-06:case-09:4 | descendant | 64 | 64 | 0 | 1 nodes, 1 families | 260 | 0.18 | 0.21 | 1 | 2.3e-08 | ok |
| h9-07:case-00:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.16 | 0.26 | 1 | 4.0e-08 | ok |
| h9-07:case-00:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 256 | 0.10 | 0.22 | 1 | 4.2e-08 | ok |
| h9-07:case-00:2 | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 2 families | 1,920 | 0.17 | 0.25 | 1 | 4.6e-08 | ok |
| h9-07:case-00:3 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 2 nodes, 1 families | 13,160 | 0.23 | 0.25 | 1 | 6.4e-08 | ok |
| h9-07:case-00:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.22 | 0.24 | 1 | 2.2e-08 | ok |
| h9-07:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 2.0e-08 | ok |
| h9-07:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.21 | 1 | 6.0e-08 | ok |
| h9-07:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 1.4e-08 | ok |
| h9-07:case-01:3 | hidden_cause, no other evidence | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.10 | 0.22 | 1 | 3.2e-08 | ok |
| h9-07:case-01:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.23 | 0.24 | 1 | 4.2e-08 | ok |
| h9-07:case-02:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.24 | 0.26 | 1 | 5.1e-08 | ok |
| h9-07:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 1.6e-08 | ok |
| h9-07:case-02:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 200 | 0.13 | 0.23 | 1 | 1.1e-08 | ok |
| h9-07:case-02:3 | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 2 families | 1,360 | 0.20 | 0.22 | 1 | 5.9e-08 | ok |
| h9-07:case-02:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.23 | 1 | 4.9e-08 | ok |
| h9-07:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-07:case-03:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 1,416 | 0.17 | 0.25 | 1 | 5.7e-08 | ok |
| h9-07:case-03:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 5,968 | 0.21 | 0.24 | 1 | 4.9e-08 | ok |
| h9-07:case-03:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 256 | 0.11 | 0.22 | 1 | 1.8e-08 | ok |
| h9-07:case-03:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 160 | 0.23 | 0.26 | 1 | 4.3e-08 | ok |
| h9-07:case-04:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.17 | 0.28 | 1 | 7.6e-08 | ok |
| h9-07:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.14 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 6.0e-08 | ok |
| h9-07:case-04:3 | hidden_cause, no other evidence | 384 | 384 | 0 | 2 nodes, 2 families | 860 | 0.18 | 0.22 | 1 | 1.9e-07 | ok |
| h9-07:case-04:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.6e-08 | ok |
| h9-07:case-05:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.25 | 1 | 3.4e-08 | ok |
| h9-07:case-05:1 | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 548 | 0.14 | 0.24 | 1 | 3.3e-08 | ok |
| h9-07:case-05:2 | hidden_cause, with evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 3.8e-08 | ok |
| h9-07:case-05:3 | hidden_cause, with evidence | 384 | 384 | 0 | 4 nodes, 2 families | 2,480 | 0.18 | 0.22 | 1 | 4.8e-08 | ok |
| h9-07:case-05:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.25 | 1 | 9.6e-09 | ok |
| h9-07:case-06:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.25 | 0.27 | 1 | 1.7e-08 | ok |
| h9-07:case-06:1 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 368 | 0.18 | 0.22 | 1 | 4.0e-08 | ok |
| h9-07:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-07:case-06:3 | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 752 | 0.13 | 0.24 | 1 | 2.7e-08 | ok |
| h9-07:case-06:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-07:case-07:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.16 | 0.26 | 1 | 1.5e-07 | ok |
| h9-07:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.22 | 0.24 | 1 | 3.6e-08 | ok |
| h9-07:case-07:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 1,032 | 0.18 | 0.23 | 1 | 9.2e-08 | ok |
| h9-07:case-07:3 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,416 | 0.17 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-07:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 1,040 | 0.13 | 0.23 | 1 | 7.9e-09 | ok |
| h9-07:case-08:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.13 | 0.23 | 1 | 2.5e-08 | ok |
| h9-07:case-08:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 104 | 0.17 | 0.24 | 1 | 2.5e-08 | ok |
| h9-07:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 1.6e-08 | ok |
| h9-07:case-08:3 | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 520 | 0.18 | 0.22 | 1 | 6.8e-08 | ok |
| h9-07:case-08:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 548 | 0.18 | 0.22 | 1 | 5.2e-08 | ok |
| h9-07:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 2.0e-08 | ok |
| h9-07:case-09:1 | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,176 | 0.18 | 0.21 | 1 | 6.8e-08 | ok |
| h9-07:case-09:2 | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,808 | 0.17 | 0.25 | 1 | 2.4e-08 | ok |
| h9-07:case-09:3 | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 2 families | 1,304 | 0.17 | 0.24 | 1 | 1.6e-08 | ok |
| h9-07:case-09:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 392 | 0.18 | 0.26 | 1 | 4.2e-08 | ok |
| h9-08:case-00:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.25 | 1 | 4.4e-08 | ok |
| h9-08:case-00:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.21 | 1 | 2.5e-08 | ok |
| h9-08:case-00:2 | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 204 | 0.18 | 0.22 | 1 | 5.4e-08 | ok |
| h9-08:case-00:3 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.22 | 1 | 3.9e-08 | ok |
| h9-08:case-00:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-08:case-01:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 240 | 0.21 | 0.24 | 1 | 2.3e-08 | ok |
| h9-08:case-01:1 | hidden_cause, no other evidence | 108 | 108 | 0 | 2 nodes, 2 families | 656 | 0.17 | 0.24 | 1 | 5.0e-08 | ok |
| h9-08:case-01:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.11 | 0.23 | 1 | 2.6e-09 | ok |
| h9-08:case-01:3 | hidden_cause, no other evidence | 288 | 288 | 0 | 2 nodes, 2 families | 1,284 | 0.22 | 0.24 | 1 | 9.2e-09 | ok |
| h9-08:case-01:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.21 | 1 | 1.1e-08 | ok |
| h9-08:case-02:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.14 | 0.23 | 1 | 6.2e-08 | ok |
| h9-08:case-02:1 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 180 | 0.22 | 0.24 | 1 | 2.7e-08 | ok |
| h9-08:case-02:2 | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 918 | 0.22 | 0.24 | 1 | 9.5e-08 | ok |
| h9-08:case-02:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 94 | 0.18 | 0.22 | 1 | 3.9e-08 | ok |
| h9-08:case-02:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.23 | 1 | 1.1e-08 | ok |
| h9-08:case-03:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.24 | 0.26 | 1 | 1.3e-08 | ok |
| h9-08:case-03:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.19 | 0.22 | 1 | 5.4e-08 | ok |
| h9-08:case-03:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 4.6e-09 | ok |
| h9-08:case-03:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 1 | 4.6e-09 | ok |
| h9-08:case-03:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 3.7e-08 | ok |
| h9-08:case-04:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.22 | 1 | 1.5e-08 | ok |
| h9-08:case-04:1 | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 320 | 0.10 | 0.22 | 1 | 4.3e-08 | ok |
| h9-08:case-04:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-08:case-04:3 | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 318 | 0.17 | 0.23 | 1 | 3.7e-08 | ok |
| h9-08:case-04:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 3.7e-08 | ok |
| h9-08:case-05:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-08:case-05:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.10 | 0.22 | 1 | 1.3e-08 | ok |
| h9-08:case-05:2 | hidden_cause, with evidence | 288 | 288 | 0 | 2 nodes, 2 families | 1,442 | 0.18 | 0.24 | 1 | 1.9e-08 | ok |
| h9-08:case-05:3 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.14 | 0.23 | 1 | 3.3e-08 | ok |
| h9-08:case-05:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 1.6e-08 | ok |
| h9-08:case-06:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.5e-08 | ok |
| h9-08:case-06:1 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.14 | 0.24 | 1 | 3.3e-08 | ok |
| h9-08:case-06:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.21 | 0.23 | 1 | 3.3e-08 | ok |
| h9-08:case-06:3 | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 72 | 0.19 | 0.24 | 1 | 2.8e-08 | ok |
| h9-08:case-06:4 | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 116 | 0.12 | 0.23 | 1 | 1.3e-08 | ok |
| h9-08:case-07:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 1.6e-08 | ok |
| h9-08:case-07:1 | hidden_cause, no other evidence | 96 | 96 | 0 | 2 nodes, 2 families | 608 | 0.18 | 0.22 | 1 | 1.5e-08 | ok |
| h9-08:case-07:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 88 | 0.14 | 0.22 | 1 | 2.4e-08 | ok |
| h9-08:case-07:3 | hidden_cause, with evidence | 64 | 64 | 0 | 1 nodes, 1 families | 204 | 0.23 | 0.25 | 1 | 5.5e-08 | ok |
| h9-08:case-07:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.22 | 1 | 5.4e-09 | ok |
| h9-08:case-08:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.15 | 0.23 | 1 | 8.0e-09 | ok |
| h9-08:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.22 | 0.24 | 1 | 4.6e-09 | ok |
| h9-08:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 24 | 0.18 | 0.22 | 1 | 4.6e-08 | ok |
| h9-08:case-08:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.13 | 0.22 | 1 | 4.6e-09 | ok |
| h9-08:case-08:4 | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 130 | 0.23 | 0.25 | 1 | 1.7e-08 | ok |
| h9-08:case-09:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 3.9e-08 | ok |
| h9-08:case-09:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.23 | 1 | 3.9e-08 | ok |
| h9-08:case-09:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.22 | 0.24 | 1 | 4.6e-09 | ok |
| h9-08:case-09:3 | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 2 families | 558 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-08:case-09:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.10 | 0.22 | 1 | 1.1e-08 | ok |
| h9-09:case-00:0 | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 248 | 0.18 | 0.22 | 1 | 1.5e-07 | ok |
| h9-09:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 218 | 0.11 | 0.22 | 1 | 2.4e-07 | ok |
| h9-09:case-00:2 | hidden_cause, with evidence | 384 | 384 | 0 | 4 nodes, 2 families | 688 | 0.22 | 0.24 | 1 | 6.8e-08 | ok |
| h9-09:case-00:3 | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.26 | 1 | 5.1e-08 | ok |
| h9-09:case-00:4 | descendant | 384 | 384 | 0 | 3 nodes, 2 families | 1,024 | 0.22 | 0.24 | 1 | 8.1e-08 | ok |
| h9-09:case-01:0 | all_causes | 384 | 384 | 0 | 4 nodes, 2 families | 2,828 | 0.18 | 0.26 | 1 | 1.2e-08 | ok |
| h9-09:case-01:1 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 184 | 0.22 | 0.24 | 1 | 2.4e-08 | ok |
| h9-09:case-01:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.21 | 1 | 3.1e-08 | ok |
| h9-09:case-01:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.13 | 0.23 | 1 | 1.7e-07 | ok |
| h9-09:case-01:4 | descendant | 96 | 96 | 0 | 3 nodes, 2 families | 736 | 0.23 | 0.25 | 1 | 3.3e-08 | ok |
| h9-09:case-02:0 | all_causes | 1,536 | 1,536 | 0 | 8 nodes, 2 families | 2,384 | 0.19 | 0.27 | 1 | 1.9e-08 | ok |
| h9-09:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.21 | 0.23 | 1 | 6.6e-08 | ok |
| h9-09:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.22 | 1 | 5.6e-08 | ok |
| h9-09:case-02:3 | hidden_cause, with evidence | 6,144 | 6,144 | 0 | 4 nodes, 2 families | 9,490 | 0.18 | 0.25 | 1 | 4.2e-07 | ok |
| h9-09:case-02:4 | descendant | 192 | 192 | 0 | 3 nodes, 2 families | 336 | 0.18 | 0.26 | 1 | 1.6e-07 | ok |
| h9-09:case-03:0 | all_causes | 384 | 384 | 0 | 4 nodes, 2 families | 3,072 | 0.24 | 0.27 | 1 | 6.2e-08 | ok |
| h9-09:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.22 | 1 | 1.1e-07 | ok |
| h9-09:case-03:2 | hidden_cause, with evidence | 384 | 384 | 0 | 3 nodes, 2 families | 698 | 0.17 | 0.23 | 1 | 2.9e-08 | ok |
| h9-09:case-03:3 | hidden_cause, with evidence | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.23 | 0.25 | 1 | 1.8e-08 | ok |
| h9-09:case-03:4 | descendant | 384 | 384 | 0 | 4 nodes, 2 families | 1,498 | 0.18 | 0.22 | 1 | 9.4e-08 | ok |
| h9-09:case-04:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 96 | 0.12 | 0.22 | 1 | 6.9e-08 | ok |
| h9-09:case-04:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.19 | 0.24 | 1 | 1.1e-07 | ok |
| h9-09:case-04:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.14 | 0.24 | 1 | 5.5e-08 | ok |
| h9-09:case-04:3 | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 436 | 0.21 | 0.23 | 1 | 2.9e-08 | ok |
| h9-09:case-04:4 | descendant | 32 | 32 | 0 | 3 nodes, 2 families | 192 | 0.18 | 0.22 | 1 | 1.0e-07 | ok |
| h9-09:case-05:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.22 | 1 | 3.4e-08 | ok |
| h9-09:case-05:1 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 218 | 0.22 | 0.24 | 1 | 1.4e-07 | ok |
| h9-09:case-05:2 | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 3 nodes, 2 families | 3,676 | 0.18 | 0.22 | 1 | 9.1e-09 | ok |
| h9-09:case-05:3 | hidden_cause, with evidence | 24 | 24 | 0 | 4 nodes, 2 families | 206 | 0.10 | 0.22 | 1 | 8.8e-08 | ok |
| h9-09:case-05:4 | descendant | 24 | 24 | 0 | 2 nodes, 1 families | 80 | 0.18 | 0.28 | 1 | 6.7e-08 | ok |
| h9-09:case-06:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.23 | 0.25 | 1 | 4.8e-08 | ok |
| h9-09:case-06:1 | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 1 | 2.8e-08 | ok |
| h9-09:case-06:2 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 142 | 0.17 | 0.24 | 1 | 1.2e-07 | ok |
| h9-09:case-06:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.22 | 0.24 | 1 | 3.4e-08 | ok |
| h9-09:case-06:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.18 | 0.22 | 1 | 1.0e-07 | ok |
| h9-09:case-07:0 | all_causes | 576 | 576 | 0 | 5 nodes, 2 families | 2,576 | 0.25 | 0.23 | 1 | 1.2e-08 | ok |
| h9-09:case-07:1 | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 308 | 0.18 | 0.22 | 1 | 6.8e-08 | ok |
| h9-09:case-07:2 | hidden_cause, with evidence | 96 | 96 | 0 | 3 nodes, 2 families | 478 | 0.13 | 0.22 | 1 | 1.1e-07 | ok |
| h9-09:case-07:3 | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 154 | 0.21 | 0.23 | 1 | 2.4e-08 | ok |
| h9-09:case-07:4 | descendant | 576 | 576 | 0 | 4 nodes, 2 families | 1,620 | 0.18 | 0.24 | 1 | 1.2e-07 | ok |
| h9-09:case-08:0 | all_causes | 12 | 12 | 0 | 2 nodes, 1 families | 54 | 0.23 | 0.25 | 1 | 1.3e-07 | ok |
| h9-09:case-08:1 | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 364 | 0.18 | 0.25 | 1 | 5.8e-08 | ok |
| h9-09:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 164 | 0.14 | 0.24 | 1 | 4.0e-08 | ok |
| h9-09:case-08:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.22 | 0.24 | 1 | 1.8e-08 | ok |
| h9-09:case-08:4 | descendant | 12 | 12 | 0 | 2 nodes, 1 families | 44 | 0.18 | 0.29 | 1 | 2.5e-08 | ok |
| h9-09:case-09:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 42 | 0.22 | 0.24 | 1 | 1.2e-07 | ok |
| h9-09:case-09:1 | hidden_cause, with evidence | 32 | 32 | 0 | 3 nodes, 2 families | 222 | 0.18 | 0.22 | 1 | 3.0e-08 | ok |
| h9-09:case-09:2 | hidden_cause, with evidence | 24 | 24 | 0 | 4 nodes, 2 families | 210 | 0.13 | 0.22 | 1 | 3.8e-08 | ok |
| h9-09:case-09:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.22 | 1 | 6.6e-08 | ok |
| h9-09:case-09:4 | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 42 | 0.13 | 0.23 | 1 | 4.8e-08 | ok |
| h9-10:case-00:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.21 | 0.24 | 1 | 2.0e-08 | ok |
| h9-10:case-00:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 194 | 0.18 | 0.22 | 1 | 6.1e-08 | ok |
| h9-10:case-00:2 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 202 | 0.12 | 0.23 | 1 | 2.1e-08 | ok |
| h9-10:case-00:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.23 | 0.25 | 1 | 7.4e-09 | ok |
| h9-10:case-00:4 | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,108 | 0.18 | 0.22 | 1 | 4.4e-08 | ok |
| h9-10:case-01:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.11 | 0.23 | 1 | 5.5e-09 | ok |
| h9-10:case-01:1 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 166 | 0.10 | 0.21 | 1 | 4.2e-08 | ok |
| h9-10:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.20 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-01:3 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 172 | 0.18 | 0.22 | 1 | 9.7e-08 | ok |
| h9-10:case-01:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.17 | 0.25 | 1 | 3.9e-08 | ok |
| h9-10:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 5.5e-09 | ok |
| h9-10:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.09 | 0.21 | 1 | 6.0e-08 | ok |
| h9-10:case-02:2 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,564 | 0.68 | 1.11 | 1 | 6.1e-09 | ok |
| h9-10:case-02:3 | hidden_cause, no other evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,466 | 0.18 | 0.22 | 1 | 1.4e-07 | ok |
| h9-10:case-02:4 | descendant | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,132 | 0.37 | 1.11 | 1 | 8.3e-08 | ok |
| h9-10:case-03:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-10:case-03:1 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.17 | 0.24 | 1 | 1.3e-08 | ok |
| h9-10:case-03:2 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 202 | 0.23 | 0.25 | 1 | 1.2e-08 | ok |
| h9-10:case-03:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.23 | 1 | 4.7e-08 | ok |
| h9-10:case-03:4 | descendant | 12,288 | 12,288 | 0 | 0 nodes, 0 families | 20,540 | 0.17 | 0.25 | 1 | 2.0e-08 | ok |
| h9-10:case-04:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.23 | 0.25 | 1 | 2.0e-08 | ok |
| h9-10:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.14 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-04:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,504 | 0.21 | 0.23 | 1 | 1.0e-08 | ok |
| h9-10:case-05:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 1.2e-08 | ok |
| h9-10:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 3.9e-08 | ok |
| h9-10:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-05:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 46 | 0.20 | 0.22 | 1 | 1.4e-08 | ok |
| h9-10:case-05:4 | descendant | 3,072 | 3,072 | 0 | 0 nodes, 0 families | 5,180 | 0.18 | 0.23 | 1 | 4.6e-08 | ok |
| h9-10:case-06:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.23 | 1 | 2.2e-08 | ok |
| h9-10:case-06:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.18 | 0.22 | 1 | 4.7e-08 | ok |
| h9-10:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.13 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-06:3 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 490 | 0.21 | 0.21 | 1 | 1.8e-08 | ok |
| h9-10:case-06:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 102 | 0.18 | 0.22 | 1 | 7.0e-08 | ok |
| h9-10:case-07:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 32 | 0.13 | 0.23 | 1 | 6.7e-08 | ok |
| h9-10:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 6.0e-08 | ok |
| h9-10:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.15 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-07:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,966 | 0.22 | 0.24 | 1 | 9.0e-08 | ok |
| h9-10:case-07:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 4.2e-08 | ok |
| h9-10:case-08:0 | all_causes | 36 | 36 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.22 | 1 | 2.2e-08 | ok |
| h9-10:case-08:1 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,504 | 0.22 | 0.25 | 1 | 2.5e-08 | ok |
| h9-10:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-08:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.15 | 0.23 | 1 | 3.9e-08 | ok |
| h9-10:case-08:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,450 | 0.23 | 0.25 | 1 | 4.0e-08 | ok |
| h9-10:case-09:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.18 | 0.27 | 1 | 1.3e-08 | ok |
| h9-10:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 3.9e-08 | ok |
| h9-10:case-09:2 | hidden_cause, with evidence | 54 | 54 | 0 | 1 nodes, 1 families | 94 | 0.21 | 0.23 | 1 | 2.0e-08 | ok |
| h9-10:case-09:3 | hidden_cause, with evidence | 192 | 192 | 0 | 0 nodes, 0 families | 380 | 0.18 | 0.22 | 1 | 3.2e-08 | ok |
| h9-10:case-09:4 | descendant | 486 | 486 | 0 | 1 nodes, 1 families | 526 | 0.23 | 0.25 | 1 | 3.2e-09 | ok |
| h9-11:case-00:0 | all_causes | 24 | 24 | 0 | 2 nodes, 1 families | 112 | 0.18 | 0.26 | 1 | 4.0e-08 | ok |
| h9-11:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.22 | 0.24 | 1 | 1.3e-07 | ok |
| h9-11:case-00:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.22 | 1 | 5.0e-08 | ok |
| h9-11:case-00:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,250 | 0.22 | 0.25 | 1 | 2.0e-07 | ok |
| h9-11:case-00:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.22 | 1 | 4.2e-08 | ok |
| h9-11:case-01:0 | all_causes | 384 | 384 | 0 | 2 nodes, 1 families | 504 | 0.24 | 0.27 | 1 | 4.0e-08 | ok |
| h9-11:case-01:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.17 | 0.21 | 1 | 4.8e-08 | ok |
| h9-11:case-01:2 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,268 | 0.22 | 0.24 | 1 | 2.1e-08 | ok |
| h9-11:case-01:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,636 | 0.16 | 0.24 | 1 | 9.3e-08 | ok |
| h9-11:case-01:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.13 | 0.24 | 1 | 2.8e-08 | ok |
| h9-11:case-02:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.22 | 0.24 | 1 | 1.3e-08 | ok |
| h9-11:case-02:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 50 | 0.18 | 0.22 | 1 | 1.3e-08 | ok |
| h9-11:case-02:2 | hidden_cause, with evidence | 768 | 768 | 0 | 5 nodes, 3 families | 2,044 | 0.13 | 0.24 | 1 | 1.6e-07 | ok |
| h9-11:case-02:3 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 1.5e-07 | ok |
| h9-11:case-02:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.23 | 0.25 | 1 | 1.4e-08 | ok |
| h9-11:case-03:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-11:case-03:1 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,072 | 0.24 | 0.26 | 1 | 1.7e-07 | ok |
| h9-11:case-03:2 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,746 | 0.18 | 0.26 | 1 | 3.0e-08 | ok |
| h9-11:case-03:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,202 | 0.21 | 0.24 | 1 | 2.3e-07 | ok |
| h9-11:case-03:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.18 | 0.26 | 1 | 4.0e-08 | ok |
| h9-11:case-04:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.21 | 0.24 | 1 | 1.7e-07 | ok |
| h9-11:case-04:1 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,334 | 0.23 | 0.22 | 1 | 3.0e-08 | ok |
| h9-11:case-04:2 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.17 | 0.25 | 1 | 3.3e-08 | ok |
| h9-11:case-04:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,146 | 0.24 | 0.26 | 1 | 1.8e-07 | ok |
| h9-11:case-04:4 | descendant | 768 | 768 | 0 | 4 nodes, 2 families | 2,092 | 0.19 | 0.25 | 1 | 5.4e-08 | ok |
| h9-11:case-05:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.24 | 0.26 | 1 | 1.5e-07 | ok |
| h9-11:case-05:1 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,250 | 0.18 | 0.24 | 1 | 1.1e-07 | ok |
| h9-11:case-05:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.13 | 0.24 | 1 | 9.1e-08 | ok |
| h9-11:case-05:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 2 families | 2,166 | 0.22 | 0.24 | 1 | 7.0e-08 | ok |
| h9-11:case-05:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.14 | 0.24 | 1 | 4.2e-08 | ok |
| h9-11:case-06:0 | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.24 | 0.26 | 1 | 2.8e-08 | ok |
| h9-11:case-06:1 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,248 | 0.17 | 0.24 | 1 | 3.1e-07 | ok |
| h9-11:case-06:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,304 | 0.23 | 0.26 | 1 | 2.3e-07 | ok |
| h9-11:case-06:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,248 | 0.18 | 0.25 | 1 | 3.0e-08 | ok |
| h9-11:case-06:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.22 | 0.21 | 1 | 4.2e-08 | ok |
| h9-11:case-07:0 | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 158 | 0.17 | 0.28 | 1 | 3.1e-08 | ok |
| h9-11:case-07:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.23 | 0.24 | 1 | 3.2e-08 | ok |
| h9-11:case-07:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.12 | 0.23 | 1 | 6.5e-08 | ok |
| h9-11:case-07:3 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,346 | 0.23 | 0.25 | 1 | 6.2e-08 | ok |
| h9-11:case-07:4 | descendant | 768 | 768 | 0 | 3 nodes, 2 families | 1,188 | 0.18 | 0.27 | 1 | 1.3e-08 | ok |
| h9-11:case-08:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.22 | 0.24 | 1 | 1.5e-07 | ok |
| h9-11:case-08:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 146 | 0.13 | 0.23 | 1 | 1.6e-08 | ok |
| h9-11:case-08:2 | hidden_cause, with evidence | 768 | 768 | 0 | 4 nodes, 3 families | 1,346 | 0.21 | 0.23 | 1 | 3.3e-08 | ok |
| h9-11:case-08:3 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 2 families | 1,318 | 0.18 | 0.25 | 1 | 9.4e-09 | ok |
| h9-11:case-08:4 | descendant | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.22 | 0.24 | 1 | 1.4e-07 | ok |
| h9-11:case-09:0 | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 144 | 0.18 | 0.27 | 1 | 4.0e-08 | ok |
| h9-11:case-09:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.22 | 0.24 | 1 | 1.7e-07 | ok |
| h9-11:case-09:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.15 | 0.23 | 1 | 1.3e-07 | ok |
| h9-11:case-09:3 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 846 | 0.21 | 0.23 | 1 | 7.4e-08 | ok |
| h9-11:case-09:4 | descendant | 768 | 768 | 0 | 4 nodes, 2 families | 1,956 | 0.18 | 0.24 | 1 | 2.5e-08 | ok |
| h9-12:case-00:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.22 | 0.24 | 1 | 3.5e-08 | ok |
| h9-12:case-00:1 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.14 | 0.23 | 1 | 7.7e-08 | ok |
| h9-12:case-00:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,613 | 0.21 | 0.23 | 1 | 8.1e-08 | ok |
| h9-12:case-00:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.24 | 1 | 7.6e-08 | ok |
| h9-12:case-00:4 | descendant | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.23 | 0.25 | 1 | 6.6e-08 | ok |
| h9-12:case-01:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.25 | 1 | 2.1e-07 | ok |
| h9-12:case-01:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.21 | 0.23 | 1 | 3.5e-08 | ok |
| h9-12:case-01:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,728 | 0.18 | 0.26 | 1 | 3.3e-08 | ok |
| h9-12:case-01:3 | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 22 | 0.22 | 0.24 | 1 | 1.3e-08 | ok |
| h9-12:case-01:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.24 | 1 | 4.6e-07 | ok |
| h9-12:case-02:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.21 | 0.24 | 1 | 1.4e-08 | ok |
| h9-12:case-02:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.26 | 1 | 2.6e-07 | ok |
| h9-12:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.23 | 0.25 | 1 | 7.7e-08 | ok |
| h9-12:case-02:3 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,744 | 0.17 | 0.23 | 1 | 6.8e-09 | ok |
| h9-12:case-02:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.22 | 0.24 | 1 | 7.1e-08 | ok |
| h9-12:case-03:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.10 | 0.22 | 1 | 1.0e-08 | ok |
| h9-12:case-03:1 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 932 | 0.18 | 0.22 | 1 | 7.0e-08 | ok |
| h9-12:case-03:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.23 | 0.25 | 1 | 4.6e-08 | ok |
| h9-12:case-03:3 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.22 | 0.22 | 1 | 3.5e-08 | ok |
| h9-12:case-03:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.21 | 0.23 | 1 | 3.7e-08 | ok |
| h9-12:case-04:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.22 | 0.25 | 1 | 3.5e-08 | ok |
| h9-12:case-04:1 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,092 | 0.18 | 0.24 | 1 | 5.9e-07 | ok |
| h9-12:case-04:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,818 | 0.22 | 0.25 | 1 | 4.3e-08 | ok |
| h9-12:case-04:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 100 | 0.18 | 0.24 | 3 | 2.0e-08 | ok |
| h9-12:case-04:4 | descendant | 768 | 768 | 0 | 2 nodes, 2 families | 1,092 | 0.18 | 0.24 | 4 | 3.8e-08 | ok |
| h9-12:case-05:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.25 | 4 | 2.7e-07 | ok |
| h9-12:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 3 | 7.7e-08 | ok |
| h9-12:case-05:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.24 | 3 | 7.0e-08 | ok |
| h9-12:case-05:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.18 | 0.25 | 3 | 2.1e-08 | ok |
| h9-12:case-05:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 152 | 0.25 | 0.27 | 4 | 4.1e-08 | ok |
| h9-12:case-06:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.24 | 3 | 4.3e-07 | ok |
| h9-12:case-06:1 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,092 | 0.18 | 0.25 | 4 | 1.1e-07 | ok |
| h9-12:case-06:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.24 | 4 | 2.7e-07 | ok |
| h9-12:case-06:3 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.25 | 4 | 3.5e-08 | ok |
| h9-12:case-06:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.24 | 4 | 1.6e-07 | ok |
| h9-12:case-07:0 | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.24 | 4 | 1.9e-08 | ok |
| h9-12:case-07:1 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.17 | 0.24 | 4 | 1.1e-07 | ok |
| h9-12:case-07:2 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 1,002 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-12:case-07:3 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 864 | 0.18 | 0.22 | 1 | 4.6e-08 | ok |
| h9-12:case-07:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.19 | 0.24 | 1 | 1.6e-07 | ok |
| h9-12:case-08:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 2.1e-07 | ok |
| h9-12:case-08:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 840 | 0.18 | 0.23 | 1 | 3.2e-07 | ok |
| h9-12:case-08:2 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,662 | 0.18 | 0.23 | 1 | 3.6e-08 | ok |
| h9-12:case-08:3 | hidden_cause, with evidence | 768 | 768 | 0 | 2 nodes, 2 families | 932 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-12:case-08:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-12:case-09:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.18 | 0.23 | 1 | 1.9e-07 | ok |
| h9-12:case-09:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-12:case-09:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.22 | 1 | 1.5e-07 | ok |
| h9-12:case-09:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.23 | 1 | 7.6e-08 | ok |
| h9-12:case-09:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-13:case-00:0 | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.0e-08 | ok |
| h9-13:case-00:1 | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,600 | 0.17 | 0.23 | 1 | 4.0e-08 | ok |
| h9-13:case-00:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.22 | 1 | 2.5e-08 | ok |
| h9-13:case-00:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.19 | 0.22 | 1 | 1.8e-08 | ok |
| h9-13:case-00:4 | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.22 | 0.24 | 1 | 8.3e-09 | ok |
| h9-13:case-01:0 | all_causes | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.14 | 0.21 | 1 | 2.0e-08 | ok |
| h9-13:case-01:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 140 | 0.22 | 0.24 | 1 | 2.5e-08 | ok |
| h9-13:case-01:2 | hidden_cause, no other evidence | 96 | 96 | 0 | 1 nodes, 1 families | 236 | 0.10 | 0.23 | 1 | 9.9e-08 | ok |
| h9-13:case-01:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.22 | 1 | 3.3e-08 | ok |
| h9-13:case-01:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.21 | 0.23 | 1 | 1.6e-07 | ok |
| h9-13:case-02:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.24 | 1 | 2.1e-08 | ok |
| h9-13:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 2.3e-08 | ok |
| h9-13:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.21 | 1 | 7.6e-09 | ok |
| h9-13:case-02:3 | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 1 | 2.4e-08 | ok |
| h9-13:case-02:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 272 | 0.23 | 0.25 | 1 | 2.8e-08 | ok |
| h9-13:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.24 | 1 | 1.5e-08 | ok |
| h9-13:case-03:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.21 | 0.23 | 1 | 1.4e-08 | ok |
| h9-13:case-03:2 | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 3 | 4.9e-09 | ok |
| h9-13:case-03:3 | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,428 | 0.18 | 0.24 | 4 | 2.1e-08 | ok |
| h9-13:case-03:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.24 | 3 | 4.6e-08 | ok |
| h9-13:case-04:0 | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.25 | 4 | 1.3e-07 | ok |
| h9-13:case-04:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 452 | 0.18 | 0.25 | 3 | 5.1e-08 | ok |
| h9-13:case-04:2 | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.22 | 3 | 4.9e-09 | ok |
| h9-13:case-04:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 232 | 0.18 | 0.23 | 3 | 5.1e-08 | ok |
| h9-13:case-04:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 240 | 0.18 | 0.23 | 3 | 5.3e-08 | ok |
| h9-13:case-05:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 4 | 1.8e-08 | ok |
| h9-13:case-05:1 | hidden_cause, no other evidence | 192 | 192 | 0 | 1 nodes, 1 families | 612 | 0.18 | 0.23 | 4 | 1.9e-08 | ok |
| h9-13:case-05:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.24 | 3 | 3.3e-08 | ok |
| h9-13:case-05:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.23 | 3 | 3.3e-08 | ok |
| h9-13:case-05:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 408 | 0.18 | 0.24 | 3 | 5.9e-09 | ok |
| h9-13:case-06:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 64 | 0.18 | 0.27 | 4 | 6.8e-08 | ok |
| h9-13:case-06:1 | hidden_cause, with evidence | 2,304 | 2,304 | 0 | 2 nodes, 2 families | 3,638 | 0.18 | 0.24 | 4 | 8.4e-09 | ok |
| h9-13:case-06:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 268 | 0.18 | 0.23 | 4 | 5.2e-08 | ok |
| h9-13:case-06:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 3 | 1.4e-08 | ok |
| h9-13:case-06:4 | descendant | 2,304 | 2,304 | 0 | 2 nodes, 2 families | 3,622 | 0.17 | 0.25 | 4 | 3.1e-08 | ok |
| h9-13:case-07:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 188 | 0.18 | 0.26 | 4 | 1.6e-07 | ok |
| h9-13:case-07:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 412 | 0.18 | 0.23 | 4 | 4.5e-08 | ok |
| h9-13:case-07:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 284 | 0.18 | 0.23 | 3 | 1.0e-07 | ok |
| h9-13:case-07:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.22 | 3 | 1.4e-08 | ok |
| h9-13:case-07:4 | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 112 | 0.18 | 0.23 | 3 | 4.1e-08 | ok |
| h9-13:case-08:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 3 | 2.9e-08 | ok |
| h9-13:case-08:1 | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,286 | 0.18 | 0.24 | 1 | 6.6e-08 | ok |
| h9-13:case-08:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.22 | 1 | 7.6e-09 | ok |
| h9-13:case-08:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.4e-08 | ok |
| h9-13:case-08:4 | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-13:case-09:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 3.5e-09 | ok |
| h9-13:case-09:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 228 | 0.18 | 0.23 | 1 | 7.2e-08 | ok |
| h9-13:case-09:2 | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 2 nodes, 2 families | 2,584 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-13:case-09:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 228 | 0.18 | 0.24 | 1 | 7.2e-08 | ok |
| h9-13:case-09:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 272 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-14:case-00:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 2.1e-08 | ok |
| h9-14:case-00:1 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 168 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-14:case-00:2 | hidden_cause, no other evidence | 72 | 72 | 0 | 2 nodes, 2 families | 508 | 0.19 | 0.23 | 1 | 4.0e-07 | ok |
| h9-14:case-00:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 314 | 0.18 | 0.25 | 1 | 3.6e-07 | ok |
| h9-14:case-00:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-14:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.24 | 1 | 2.0e-08 | ok |
| h9-14:case-01:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.23 | 1 | 2.5e-09 | ok |
| h9-14:case-01:2 | hidden_cause, with evidence | 128 | 128 | 0 | 1 nodes, 1 families | 410 | 0.18 | 0.23 | 1 | 3.4e-08 | ok |
| h9-14:case-01:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.22 | 1 | 1.2e-08 | ok |
| h9-14:case-01:4 | descendant | 48 | 48 | 0 | 3 nodes, 2 families | 368 | 0.13 | 0.23 | 1 | 2.4e-08 | ok |
| h9-14:case-02:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.15 | 0.23 | 1 | 4.0e-08 | ok |
| h9-14:case-02:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 166 | 0.13 | 0.22 | 1 | 3.0e-07 | ok |
| h9-14:case-02:2 | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 3 families | 494 | 0.20 | 0.23 | 1 | 4.1e-08 | ok |
| h9-14:case-02:3 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.22 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-02:4 | descendant | 72 | 72 | 0 | 2 nodes, 2 families | 456 | 0.13 | 0.22 | 1 | 3.9e-08 | ok |
| h9-14:case-03:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 58 | 0.21 | 0.22 | 1 | 1.5e-07 | ok |
| h9-14:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.22 | 0.25 | 1 | 7.2e-09 | ok |
| h9-14:case-03:2 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.10 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-03:3 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.22 | 1 | 1.8e-08 | ok |
| h9-14:case-03:4 | descendant | 3,072 | 3,072 | 0 | 4 nodes, 3 families | 6,606 | 0.18 | 0.26 | 3 | 3.4e-08 | ok |
| h9-14:case-04:0 | all_causes | 48 | 48 | 0 | 4 nodes, 3 families | 852 | 0.18 | 0.25 | 4 | 3.2e-08 | ok |
| h9-14:case-04:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 154 | 0.18 | 0.23 | 3 | 3.7e-08 | ok |
| h9-14:case-04:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.22 | 3 | 2.3e-08 | ok |
| h9-14:case-04:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.19 | 0.23 | 3 | 1.6e-08 | ok |
| h9-14:case-04:4 | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 238 | 0.18 | 0.25 | 3 | 1.3e-08 | ok |
| h9-14:case-05:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.27 | 4 | 2.7e-09 | ok |
| h9-14:case-05:1 | hidden_cause, with evidence | 96 | 96 | 0 | 4 nodes, 3 families | 474 | 0.18 | 0.25 | 3 | 1.7e-08 | ok |
| h9-14:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.18 | 0.23 | 3 | 7.2e-09 | ok |
| h9-14:case-05:3 | hidden_cause, with evidence | 96 | 96 | 0 | 2 nodes, 2 families | 564 | 0.18 | 0.23 | 3 | 4.2e-08 | ok |
| h9-14:case-05:4 | descendant | 36 | 36 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.25 | 3 | 7.2e-08 | ok |
| h9-14:case-06:0 | all_causes | 48 | 48 | 0 | 3 nodes, 2 families | 420 | 0.18 | 0.28 | 4 | 1.1e-08 | ok |
| h9-14:case-06:1 | hidden_cause, no other evidence | 192 | 192 | 0 | 3 nodes, 2 families | 366 | 0.18 | 0.24 | 3 | 6.2e-08 | ok |
| h9-14:case-06:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 337 | 0.18 | 0.25 | 3 | 7.7e-08 | ok |
| h9-14:case-06:3 | hidden_cause, with evidence | 192 | 192 | 0 | 2 nodes, 2 families | 398 | 0.18 | 0.26 | 3 | 9.7e-08 | ok |
| h9-14:case-06:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 270 | 0.18 | 0.22 | 3 | 7.7e-07 | ok |
| h9-14:case-07:0 | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 24 | 0.10 | 0.22 | 1 | 8.1e-08 | ok |
| h9-14:case-07:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-14:case-07:2 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 1.8e-08 | ok |
| h9-14:case-07:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 2 nodes, 2 families | 154 | 0.18 | 0.23 | 1 | 1.2e-08 | ok |
| h9-14:case-07:4 | descendant | 1,152 | 1,152 | 0 | 4 nodes, 3 families | 3,096 | 0.18 | 0.24 | 1 | 3.6e-08 | ok |
| h9-14:case-08:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.24 | 1 | 2.7e-09 | ok |
| h9-14:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 2 nodes, 2 families | 72 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-14:case-08:2 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 414 | 0.18 | 0.22 | 1 | 2.2e-08 | ok |
| h9-14:case-08:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.18 | 0.24 | 1 | 8.2e-08 | ok |
| h9-14:case-08:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.19 | 0.24 | 1 | 5.1e-07 | ok |
| h9-14:case-09:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.23 | 1 | 1.0e-08 | ok |
| h9-14:case-09:1 | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 230 | 0.18 | 0.23 | 1 | 2.7e-08 | ok |
| h9-14:case-09:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 177 | 0.18 | 0.24 | 1 | 2.9e-08 | ok |
| h9-14:case-09:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.23 | 1 | 1.7e-07 | ok |
| h9-14:case-09:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.23 | 1 | 4.2e-07 | ok |
| h9-15:case-00:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 48 | 0.18 | 0.23 | 1 | 6.9e-09 | ok |
| h9-15:case-00:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 206 | 0.19 | 0.24 | 1 | 2.1e-08 | ok |
| h9-15:case-00:2 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 170 | 0.18 | 0.24 | 1 | 4.4e-08 | ok |
| h9-15:case-00:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 108 | 0.18 | 0.23 | 1 | 7.5e-08 | ok |
| h9-15:case-00:4 | descendant | 96 | 96 | 0 | 2 nodes, 2 families | 732 | 0.18 | 0.24 | 1 | 1.7e-08 | ok |
| h9-15:case-01:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.18 | 0.24 | 1 | 5.5e-08 | ok |
| h9-15:case-01:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 2 families | 188 | 0.18 | 0.24 | 1 | 1.3e-08 | ok |
| h9-15:case-01:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.24 | 1 | 5.1e-09 | ok |
| h9-15:case-01:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 2.4e-08 | ok |
| h9-15:case-01:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-15:case-02:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 1 | 1.2e-08 | ok |
| h9-15:case-02:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 1 | 2.8e-08 | ok |
| h9-15:case-02:2 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.24 | 1 | 4.2e-08 | ok |
| h9-15:case-02:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 68 | 0.18 | 0.23 | 1 | 4.1e-08 | ok |
| h9-15:case-02:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 310 | 0.17 | 0.21 | 1 | 5.0e-08 | ok |
| h9-15:case-03:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 118 | 0.23 | 0.22 | 1 | 3.0e-08 | ok |
| h9-15:case-03:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 176 | 0.14 | 0.22 | 1 | 1.7e-07 | ok |
| h9-15:case-03:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 286 | 0.21 | 0.23 | 1 | 5.2e-08 | ok |
| h9-15:case-03:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 78 | 0.22 | 0.25 | 1 | 1.0e-07 | ok |
| h9-15:case-03:4 | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.26 | 1 | 8.1e-08 | ok |
| h9-15:case-04:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.13 | 0.23 | 1 | 1.3e-08 | ok |
| h9-15:case-04:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 414 | 0.10 | 0.21 | 1 | 4.3e-08 | ok |
| h9-15:case-04:2 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 254 | 0.19 | 0.22 | 1 | 1.5e-07 | ok |
| h9-15:case-04:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 120 | 0.17 | 0.25 | 1 | 3.4e-07 | ok |
| h9-15:case-04:4 | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.21 | 0.24 | 1 | 5.1e-08 | ok |
| h9-15:case-05:0 | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.26 | 1 | 9.6e-09 | ok |
| h9-15:case-05:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 98 | 0.11 | 0.24 | 1 | 8.1e-08 | ok |
| h9-15:case-05:2 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.22 | 0.24 | 1 | 1.4e-07 | ok |
| h9-15:case-05:3 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.22 | 1 | 5.0e-08 | ok |
| h9-15:case-05:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 278 | 0.24 | 0.23 | 1 | 1.4e-08 | ok |
| h9-15:case-06:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.23 | 1 | 1.3e-08 | ok |
| h9-15:case-06:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.24 | 1 | 2.4e-08 | ok |
| h9-15:case-06:2 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 114 | 0.21 | 0.24 | 1 | 5.6e-08 | ok |
| h9-15:case-06:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 1 nodes, 1 families | 48 | 0.20 | 0.22 | 1 | 1.6e-08 | ok |
| h9-15:case-06:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 430 | 0.20 | 0.26 | 1 | 2.7e-08 | ok |
| h9-15:case-07:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 36 | 0.20 | 0.25 | 1 | 6.0e-08 | ok |
| h9-15:case-07:1 | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 188 | 0.18 | 0.23 | 3 | 3.0e-08 | ok |
| h9-15:case-07:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 334 | 0.18 | 0.22 | 3 | 7.6e-08 | ok |
| h9-15:case-07:3 | hidden_cause, with evidence | 24 | 24 | 0 | 2 nodes, 2 families | 188 | 0.18 | 0.23 | 3 | 3.1e-08 | ok |
| h9-15:case-07:4 | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.23 | 3 | 1.8e-08 | ok |
| h9-15:case-08:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.24 | 3 | 1.4e-08 | ok |
| h9-15:case-08:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 150 | 0.18 | 0.22 | 3 | 4.7e-08 | ok |
| h9-15:case-08:2 | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 62 | 0.18 | 0.24 | 3 | 1.4e-08 | ok |
| h9-15:case-08:3 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 166 | 0.18 | 0.23 | 3 | 1.3e-07 | ok |
| h9-15:case-08:4 | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.25 | 3 | 4.9e-08 | ok |
| h9-15:case-09:0 | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.24 | 3 | 9.6e-09 | ok |
| h9-15:case-09:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 182 | 0.18 | 0.22 | 3 | 4.1e-08 | ok |
| h9-15:case-09:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.23 | 3 | 2.8e-08 | ok |
| h9-15:case-09:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 2 nodes, 2 families | 66 | 0.18 | 0.23 | 3 | 4.1e-08 | ok |
| h9-15:case-09:4 | descendant | 48 | 48 | 0 | 2 nodes, 2 families | 372 | 0.18 | 0.24 | 3 | 6.2e-08 | ok |
| h9-16:case-00:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.19 | 0.22 | 2 | 4.1e-08 | ok |
| h9-16:case-00:1 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.25 | 1 | 7.9e-08 | ok |
| h9-16:case-00:2 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,028 | 0.18 | 0.23 | 1 | 6.2e-08 | ok |
| h9-16:case-00:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.23 | 1 | 1.1e-08 | ok |
| h9-16:case-00:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 8.4e-09 | ok |
| h9-16:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.24 | 1 | 4.2e-08 | ok |
| h9-16:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 4.8e-08 | ok |
| h9-16:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-16:case-01:3 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-16:case-01:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.24 | 1 | 2.1e-08 | ok |
| h9-16:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 4.2e-08 | ok |
| h9-16:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.0e-08 | ok |
| h9-16:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-02:3 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-16:case-02:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.24 | 1 | 3.1e-08 | ok |
| h9-16:case-03:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-16:case-03:1 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.23 | 0.25 | 1 | 4.3e-08 | ok |
| h9-16:case-03:2 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.22 | 0.24 | 1 | 7.3e-08 | ok |
| h9-16:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.10 | 0.21 | 1 | 3.7e-08 | ok |
| h9-16:case-03:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 3.6e-08 | ok |
| h9-16:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.21 | 0.23 | 1 | 2.1e-08 | ok |
| h9-16:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.22 | 0.22 | 1 | 4.8e-08 | ok |
| h9-16:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 3.0e-08 | ok |
| h9-16:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.09 | 0.23 | 1 | 3.7e-08 | ok |
| h9-16:case-04:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.25 | 1 | 4.1e-08 | ok |
| h9-16:case-05:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.22 | 0.23 | 1 | 8.3e-09 | ok |
| h9-16:case-05:1 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.18 | 0.25 | 1 | 1.8e-08 | ok |
| h9-16:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-16:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-05:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.23 | 0.25 | 1 | 5.4e-08 | ok |
| h9-16:case-06:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 8.3e-09 | ok |
| h9-16:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.23 | 0.25 | 1 | 3.7e-08 | ok |
| h9-16:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 4.8e-08 | ok |
| h9-16:case-06:3 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.26 | 0.28 | 1 | 1.8e-08 | ok |
| h9-16:case-06:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.17 | 0.27 | 1 | 3.1e-08 | ok |
| h9-16:case-07:0 | all_causes | 48 | 48 | 0 | 0 nodes, 0 families | 48 | 0.22 | 0.24 | 1 | 1.1e-08 | ok |
| h9-16:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.19 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-07:2 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.22 | 0.24 | 1 | 5.2e-08 | ok |
| h9-16:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.24 | 1 | 3.7e-08 | ok |
| h9-16:case-07:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 8.4e-09 | ok |
| h9-16:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.13 | 0.23 | 1 | 4.2e-08 | ok |
| h9-16:case-08:1 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.17 | 0.25 | 1 | 1.9e-08 | ok |
| h9-16:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.22 | 0.21 | 1 | 3.0e-08 | ok |
| h9-16:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-16:case-08:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.14 | 0.23 | 1 | 3.6e-08 | ok |
| h9-16:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.21 | 0.23 | 1 | 5.7e-09 | ok |
| h9-16:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 3.7e-08 | ok |
| h9-16:case-09:2 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.10 | 0.21 | 1 | 5.2e-08 | ok |
| h9-16:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 4.8e-08 | ok |
| h9-16:case-09:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,176 | 0.23 | 0.25 | 1 | 3.9e-08 | ok |
| h9-17:case-00:0 | all_causes | 144 | 144 | 0 | 1 nodes, 1 families | 354 | 0.24 | 0.25 | 1 | 2.3e-08 | ok |
| h9-17:case-00:1 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.14 | 0.23 | 1 | 5.9e-08 | ok |
| h9-17:case-00:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.10 | 0.21 | 1 | 4.6e-09 | ok |
| h9-17:case-00:3 | hidden_cause, with evidence | 486 | 486 | 0 | 3 nodes, 2 families | 2,050 | 0.23 | 0.24 | 1 | 6.6e-08 | ok |
| h9-17:case-00:4 | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.10 | 0.22 | 1 | 3.1e-08 | ok |
| h9-17:case-01:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.19 | 0.24 | 1 | 3.6e-10 | ok |
| h9-17:case-01:1 | hidden_cause, with evidence | 108 | 108 | 0 | 2 nodes, 2 families | 484 | 0.10 | 0.22 | 1 | 3.7e-08 | ok |
| h9-17:case-01:2 | hidden_cause, with evidence | 486 | 486 | 0 | 9 nodes, 3 families | 3,382 | 0.17 | 0.26 | 1 | 4.8e-08 | ok |
| h9-17:case-01:3 | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 178 | 0.22 | 0.24 | 1 | 4.0e-08 | ok |
| h9-17:case-01:4 | descendant | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.20 | 0.22 | 1 | 4.2e-08 | ok |
| h9-17:case-02:0 | all_causes | 288 | 288 | 0 | 2 nodes, 2 families | 1,388 | 0.19 | 0.25 | 1 | 1.8e-08 | ok |
| h9-17:case-02:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.19 | 0.21 | 1 | 2.5e-08 | ok |
| h9-17:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.20 | 0.22 | 1 | 6.6e-09 | ok |
| h9-17:case-02:3 | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 2 families | 1,730 | 0.21 | 0.23 | 1 | 6.4e-08 | ok |
| h9-17:case-02:4 | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.18 | 0.24 | 1 | 7.8e-08 | ok |
| h9-17:case-03:0 | all_causes | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.22 | 0.24 | 1 | 3.6e-08 | ok |
| h9-17:case-03:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.21 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-03:2 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.10 | 0.22 | 1 | 2.5e-08 | ok |
| h9-17:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 6.6e-09 | ok |
| h9-17:case-03:4 | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 178 | 0.22 | 0.24 | 1 | 9.6e-10 | ok |
| h9-17:case-04:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.21 | 0.23 | 1 | 2.6e-08 | ok |
| h9-17:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.20 | 0.22 | 1 | 6.6e-09 | ok |
| h9-17:case-04:2 | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.21 | 0.24 | 1 | 1.6e-08 | ok |
| h9-17:case-04:3 | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 178 | 0.22 | 0.24 | 1 | 4.0e-08 | ok |
| h9-17:case-04:4 | descendant | 288 | 288 | 0 | 1 nodes, 1 families | 516 | 0.18 | 0.25 | 1 | 4.3e-08 | ok |
| h9-17:case-05:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.22 | 0.24 | 1 | 7.7e-09 | ok |
| h9-17:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.22 | 1 | 6.6e-09 | ok |
| h9-17:case-05:2 | hidden_cause, no other evidence | 72 | 72 | 0 | 1 nodes, 1 families | 268 | 0.22 | 0.24 | 1 | 6.4e-08 | ok |
| h9-17:case-05:3 | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 358 | 0.22 | 0.24 | 1 | 5.8e-08 | ok |
| h9-17:case-05:4 | descendant | 144 | 144 | 0 | 1 nodes, 1 families | 354 | 0.22 | 0.24 | 1 | 4.7e-08 | ok |
| h9-17:case-06:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.24 | 0.27 | 1 | 2.6e-08 | ok |
| h9-17:case-06:1 | hidden_cause, with evidence | 144 | 144 | 0 | 1 nodes, 1 families | 354 | 0.19 | 0.21 | 1 | 9.5e-08 | ok |
| h9-17:case-06:2 | hidden_cause, with evidence | 288 | 288 | 0 | 2 nodes, 2 families | 2,302 | 0.19 | 0.26 | 1 | 4.9e-08 | ok |
| h9-17:case-06:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.19 | 0.21 | 1 | 6.6e-09 | ok |
| h9-17:case-06:4 | descendant | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.19 | 0.21 | 1 | 3.4e-08 | ok |
| h9-17:case-07:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.22 | 0.25 | 1 | 7.7e-09 | ok |
| h9-17:case-07:1 | hidden_cause, with evidence | 36 | 36 | 0 | 1 nodes, 1 families | 174 | 0.17 | 0.24 | 1 | 6.0e-08 | ok |
| h9-17:case-07:2 | hidden_cause, with evidence | 36 | 36 | 0 | 5 nodes, 2 families | 284 | 0.21 | 0.24 | 1 | 9.1e-08 | ok |
| h9-17:case-07:3 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.10 | 0.22 | 1 | 2.2e-09 | ok |
| h9-17:case-07:4 | descendant | 288 | 288 | 0 | 1 nodes, 1 families | 516 | 0.18 | 0.22 | 1 | 2.4e-07 | ok |
| h9-17:case-08:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.23 | 0.23 | 1 | 3.6e-10 | ok |
| h9-17:case-08:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 82 | 0.18 | 0.22 | 1 | 2.4e-07 | ok |
| h9-17:case-08:2 | hidden_cause, with evidence | 486 | 486 | 0 | 2 nodes, 2 families | 1,730 | 0.21 | 0.22 | 1 | 9.7e-08 | ok |
| h9-17:case-08:3 | hidden_cause, with evidence | 486 | 486 | 0 | 4 nodes, 3 families | 2,078 | 0.17 | 0.24 | 1 | 6.3e-08 | ok |
| h9-17:case-08:4 | descendant | 486 | 486 | 0 | 3 nodes, 2 families | 2,050 | 0.20 | 0.22 | 1 | 6.8e-08 | ok |
| h9-17:case-09:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.20 | 0.26 | 1 | 3.6e-10 | ok |
| h9-17:case-09:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.10 | 0.22 | 1 | 2.5e-08 | ok |
| h9-17:case-09:2 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.18 | 0.23 | 1 | 2.2e-09 | ok |
| h9-17:case-09:3 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 264 | 0.17 | 0.25 | 1 | 2.6e-08 | ok |
| h9-17:case-09:4 | descendant | 36 | 36 | 0 | 1 nodes, 1 families | 84 | 0.23 | 0.25 | 1 | 3.8e-08 | ok |
| h9-18:case-00:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.24 | 0.26 | 1 | 1.1e-08 | ok |
| h9-18:case-00:1 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 66 | 0.17 | 0.21 | 1 | 1.8e-08 | ok |
| h9-18:case-00:2 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 2 families | 196 | 0.10 | 0.22 | 1 | 9.4e-08 | ok |
| h9-18:case-00:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.25 | 1 | 2.3e-08 | ok |
| h9-18:case-00:4 | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.13 | 0.23 | 1 | 3.4e-08 | ok |
| h9-18:case-01:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.16 | 0.23 | 1 | 1.6e-07 | ok |
| h9-18:case-01:1 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 114 | 0.21 | 0.23 | 1 | 7.5e-08 | ok |
| h9-18:case-01:2 | hidden_cause, with evidence | 36 | 36 | 0 | 2 nodes, 2 families | 174 | 0.10 | 0.23 | 1 | 3.6e-08 | ok |
| h9-18:case-01:3 | hidden_cause, with evidence | 128 | 128 | 0 | 7 nodes, 2 families | 736 | 0.21 | 0.24 | 1 | 4.7e-08 | ok |
| h9-18:case-01:4 | descendant | 96 | 96 | 0 | 4 nodes, 2 families | 350 | 0.18 | 0.24 | 1 | 8.7e-08 | ok |
| h9-18:case-02:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.22 | 0.25 | 1 | 2.3e-08 | ok |
| h9-18:case-02:1 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.21 | 0.39 | 1 | 3.9e-08 | ok |
| h9-18:case-02:2 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,778 | 0.22 | 0.40 | 1 | 1.4e-08 | ok |
| h9-18:case-02:3 | hidden_cause, with evidence | 256 | 256 | 0 | 10 nodes, 2 families | 1,376 | 0.18 | 0.24 | 1 | 5.0e-08 | ok |
| h9-18:case-02:4 | descendant | 32 | 32 | 0 | 1 nodes, 1 families | 38 | 0.10 | 0.21 | 1 | 3.2e-08 | ok |
| h9-18:case-03:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.28 | 1 | 1.5e-08 | ok |
| h9-18:case-03:1 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.22 | 0.22 | 1 | 2.3e-08 | ok |
| h9-18:case-03:2 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.26 | 1 | 2.1e-08 | ok |
| h9-18:case-03:3 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 168 | 0.14 | 0.24 | 1 | 1.4e-08 | ok |
| h9-18:case-03:4 | descendant | 96 | 96 | 0 | 4 nodes, 2 families | 294 | 0.23 | 0.25 | 1 | 2.0e-08 | ok |
| h9-18:case-04:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.24 | 1 | 8.6e-09 | ok |
| h9-18:case-04:1 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.22 | 0.24 | 1 | 6.9e-08 | ok |
| h9-18:case-04:2 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 104 | 0.18 | 0.21 | 1 | 7.1e-08 | ok |
| h9-18:case-04:3 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 104 | 0.14 | 0.23 | 1 | 2.2e-07 | ok |
| h9-18:case-04:4 | descendant | 16 | 16 | 0 | 3 nodes, 2 families | 152 | 0.21 | 0.23 | 1 | 2.9e-08 | ok |
| h9-18:case-05:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.24 | 1 | 8.6e-09 | ok |
| h9-18:case-05:1 | hidden_cause, with evidence | 32 | 32 | 0 | 2 nodes, 2 families | 194 | 0.23 | 0.25 | 1 | 1.6e-08 | ok |
| h9-18:case-05:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.22 | 1 | 8.0e-08 | ok |
| h9-18:case-05:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.21 | 1 | 8.6e-08 | ok |
| h9-18:case-05:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.21 | 0.22 | 1 | 4.2e-08 | ok |
| h9-18:case-06:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 32 | 0.18 | 0.27 | 1 | 4.0e-08 | ok |
| h9-18:case-06:1 | hidden_cause, with evidence | 24 | 24 | 0 | 3 nodes, 2 families | 92 | 0.10 | 0.22 | 1 | 7.3e-08 | ok |
| h9-18:case-06:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 42 | 0.18 | 0.22 | 1 | 4.5e-08 | ok |
| h9-18:case-06:3 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 86 | 0.13 | 0.24 | 1 | 1.6e-08 | ok |
| h9-18:case-06:4 | descendant | 24 | 24 | 0 | 3 nodes, 2 families | 154 | 0.24 | 0.27 | 1 | 3.4e-08 | ok |
| h9-18:case-07:0 | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.18 | 0.21 | 1 | 1.9e-08 | ok |
| h9-18:case-07:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 3 nodes, 2 families | 158 | 0.14 | 0.23 | 1 | 2.5e-07 | ok |
| h9-18:case-07:2 | hidden_cause, with evidence | 256 | 256 | 0 | 2 nodes, 2 families | 358 | 0.20 | 0.25 | 1 | 3.1e-08 | ok |
| h9-18:case-07:3 | hidden_cause, with evidence | 48 | 48 | 0 | 3 nodes, 2 families | 158 | 0.19 | 0.24 | 1 | 2.9e-07 | ok |
| h9-18:case-07:4 | descendant | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.19 | 0.22 | 1 | 6.7e-09 | ok |
| h9-18:case-08:0 | all_causes | 32 | 32 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.25 | 1 | 1.2e-08 | ok |
| h9-18:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 1 nodes, 1 families | 100 | 0.20 | 0.22 | 1 | 5.8e-08 | ok |
| h9-18:case-08:2 | hidden_cause, with evidence | 128 | 128 | 0 | 7 nodes, 2 families | 672 | 0.18 | 0.22 | 1 | 2.3e-08 | ok |
| h9-18:case-08:3 | hidden_cause, with evidence | 128 | 128 | 0 | 5 nodes, 2 families | 594 | 0.17 | 0.24 | 1 | 2.5e-08 | ok |
| h9-18:case-08:4 | descendant | 128 | 128 | 0 | 5 nodes, 2 families | 466 | 0.14 | 0.23 | 1 | 5.4e-08 | ok |
| h9-18:case-09:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.23 | 0.25 | 1 | 1.5e-08 | ok |
| h9-18:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.23 | 1 | 2.5e-07 | ok |
| h9-18:case-09:2 | hidden_cause, with evidence | 64 | 64 | 0 | 3 nodes, 2 families | 272 | 0.13 | 0.23 | 1 | 5.7e-08 | ok |
| h9-18:case-09:3 | hidden_cause, with evidence | 192 | 192 | 0 | 9 nodes, 2 families | 1,378 | 0.24 | 0.26 | 1 | 2.5e-08 | ok |
| h9-18:case-09:4 | descendant | 48 | 48 | 0 | 6 nodes, 2 families | 420 | 0.17 | 0.24 | 1 | 2.5e-08 | ok |
| h9-19:case-00:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.25 | 0.23 | 1 | 1.1e-07 | ok |
| h9-19:case-00:1 | hidden_cause, with evidence | 192 | 192 | 0 | 4 nodes, 2 families | 780 | 0.18 | 0.22 | 1 | 5.7e-08 | ok |
| h9-19:case-00:2 | hidden_cause, with evidence | 384 | 384 | 0 | 6 nodes, 4 families | 3,056 | 0.14 | 0.24 | 1 | 5.6e-08 | ok |
| h9-19:case-00:3 | hidden_cause, with evidence | 768 | 768 | 0 | 3 nodes, 3 families | 2,176 | 0.22 | 0.24 | 1 | 6.4e-08 | ok |
| h9-19:case-00:4 | descendant | 1,728 | 1,728 | 0 | 8 nodes, 3 families | 6,534 | 0.18 | 0.24 | 1 | 6.5e-08 | ok |
| h9-19:case-01:0 | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 96 | 0.18 | 0.23 | 1 | 3.1e-08 | ok |
| h9-19:case-01:1 | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 4 nodes, 1 families | 8,372 | 0.16 | 0.25 | 1 | 2.9e-08 | ok |
| h9-19:case-01:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 2 nodes, 1 families | 240 | 0.23 | 0.25 | 1 | 2.1e-08 | ok |
| h9-19:case-01:3 | hidden_cause, with evidence | 576 | 576 | 0 | 3 nodes, 3 families | 2,258 | 0.18 | 0.26 | 1 | 2.5e-08 | ok |
| h9-19:case-01:4 | descendant | 16 | 16 | 0 | 3 nodes, 2 families | 166 | 0.22 | 0.24 | 1 | 1.7e-07 | ok |
| h9-19:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 7.7e-09 | ok |
| h9-19:case-02:1 | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 516 | 0.18 | 0.25 | 1 | 5.7e-08 | ok |
| h9-19:case-02:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 2 nodes, 2 families | 96 | 0.22 | 0.24 | 1 | 8.6e-08 | ok |
| h9-19:case-02:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.22 | 1 | 2.9e-08 | ok |
| h9-19:case-02:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 584 | 0.14 | 0.24 | 1 | 3.7e-08 | ok |
| h9-19:case-03:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 66 | 0.23 | 0.25 | 1 | 3.2e-08 | ok |
| h9-19:case-03:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 40 | 0.13 | 0.23 | 1 | 2.3e-08 | ok |
| h9-19:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.10 | 0.22 | 1 | 2.0e-08 | ok |
| h9-19:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.21 | 1 | 2.4e-08 | ok |
| h9-19:case-03:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 172 | 0.18 | 0.26 | 1 | 9.8e-09 | ok |
| h9-19:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.23 | 0.22 | 1 | 1.5e-08 | ok |
| h9-19:case-04:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 120 | 0.18 | 0.21 | 1 | 8.3e-08 | ok |
| h9-19:case-04:2 | hidden_cause, with evidence | 16 | 16 | 0 | 2 nodes, 2 families | 80 | 0.13 | 0.22 | 1 | 2.7e-08 | ok |
| h9-19:case-04:3 | hidden_cause, with evidence | 576 | 576 | 0 | 3 nodes, 3 families | 2,014 | 0.22 | 0.25 | 1 | 5.9e-08 | ok |
| h9-19:case-04:4 | descendant | 1,152 | 1,152 | 0 | 3 nodes, 3 families | 4,284 | 0.23 | 0.25 | 1 | 4.1e-08 | ok |
| h9-19:case-05:0 | all_causes | 16 | 16 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.26 | 1 | 1.1e-07 | ok |
| h9-19:case-05:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 160 | 0.22 | 0.24 | 1 | 2.3e-08 | ok |
| h9-19:case-05:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 196 | 0.25 | 0.27 | 1 | 6.2e-08 | ok |
| h9-19:case-05:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 180 | 0.23 | 0.25 | 1 | 9.0e-09 | ok |
| h9-19:case-05:4 | descendant | 3,072 | 3,072 | 0 | 3 nodes, 3 families | 3,616 | 0.21 | 0.23 | 1 | 4.7e-08 | ok |
| h9-19:case-06:0 | all_causes | 108 | 108 | 0 | 5 nodes, 2 families | 1,426 | 0.25 | 0.27 | 1 | 1.8e-08 | ok |
| h9-19:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.22 | 1 | 2.4e-08 | ok |
| h9-19:case-06:2 | hidden_cause, with evidence | 6,912 | 6,912 | 0 | 3 nodes, 3 families | 22,470 | 0.25 | 0.22 | 1 | 7.0e-09 | ok |
| h9-19:case-06:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.15 | 0.25 | 1 | 2.4e-08 | ok |
| h9-19:case-06:4 | descendant | 3,072 | 3,072 | 0 | 3 nodes, 3 families | 8,388 | 0.22 | 0.24 | 1 | 7.6e-08 | ok |
| h9-19:case-07:0 | all_causes | 432 | 432 | 0 | 9 nodes, 4 families | 4,256 | 0.21 | 0.28 | 1 | 2.2e-08 | ok |
| h9-19:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.23 | 0.25 | 1 | 2.4e-08 | ok |
| h9-19:case-07:2 | hidden_cause, with evidence | 1,536 | 1,536 | 0 | 2 nodes, 2 families | 1,848 | 0.19 | 0.25 | 1 | 4.1e-08 | ok |
| h9-19:case-07:3 | hidden_cause, with evidence | 1,152 | 1,152 | 0 | 3 nodes, 3 families | 4,772 | 0.17 | 0.24 | 1 | 5.1e-08 | ok |
| h9-19:case-07:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 118 | 0.24 | 0.26 | 1 | 9.0e-08 | ok |
| h9-19:case-08:0 | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 86 | 0.18 | 0.26 | 1 | 6.5e-09 | ok |
| h9-19:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 2.4e-08 | ok |
| h9-19:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 2.4e-08 | ok |
| h9-19:case-08:3 | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 2 nodes, 2 families | 3,462 | 0.18 | 0.25 | 1 | 6.3e-08 | ok |
| h9-19:case-08:4 | descendant | 3,072 | 3,072 | 0 | 3 nodes, 3 families | 4,488 | 0.24 | 0.26 | 1 | 5.2e-07 | ok |
| h9-19:case-09:0 | all_causes | 16 | 16 | 0 | 2 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 1.7e-08 | ok |
| h9-19:case-09:1 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 378 | 0.13 | 0.23 | 1 | 4.9e-08 | ok |
| h9-19:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.21 | 0.23 | 1 | 2.4e-08 | ok |
| h9-19:case-09:3 | hidden_cause, with evidence | 72 | 72 | 0 | 1 nodes, 1 families | 210 | 0.18 | 0.26 | 1 | 7.1e-08 | ok |
| h9-19:case-09:4 | descendant | 147,456 | 147,456 | 0 | 3 nodes, 1 families | 273,090 | 0.24 | 0.43 | 1 | 5.1e-08 | ok |
| h9-20:case-00:0 | all_causes | 48 | 48 | 0 | 2 nodes, 1 families | 164 | 0.18 | 0.25 | 1 | 4.9e-08 | ok |
| h9-20:case-00:1 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 1,126 | 0.10 | 0.22 | 1 | 6.4e-08 | ok |
| h9-20:case-00:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 156 | 0.18 | 0.22 | 1 | 4.0e-08 | ok |
| h9-20:case-00:3 | hidden_cause, with evidence | 3,072 | 3,072 | 0 | 2 nodes, 1 families | 8,840 | 0.13 | 0.25 | 1 | 1.0e-07 | ok |
| h9-20:case-00:4 | descendant | 64 | 64 | 0 | 2 nodes, 1 families | 324 | 0.22 | 0.24 | 1 | 8.4e-08 | ok |
| h9-20:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.10 | 0.22 | 1 | 2.0e-08 | ok |
| h9-20:case-01:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.22 | 0.24 | 1 | 2.9e-08 | ok |
| h9-20:case-01:2 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.25 | 1 | 8.0e-10 | ok |
| h9-20:case-01:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 2 nodes, 1 families | 8,638 | 0.21 | 0.23 | 1 | 7.2e-09 | ok |
| h9-20:case-01:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.23 | 0.25 | 1 | 2.2e-09 | ok |
| h9-20:case-02:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.21 | 0.25 | 1 | 8.2e-08 | ok |
| h9-20:case-02:1 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,112 | 0.51 | 0.76 | 1 | 7.3e-09 | ok |
| h9-20:case-02:2 | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 270,540 | 0.66 | 0.69 | 1 | 1.1e-08 | ok |
| h9-20:case-02:3 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,092 | 0.63 | 0.77 | 1 | 7.1e-08 | ok |
| h9-20:case-02:4 | descendant | 96 | 96 | 0 | 2 nodes, 1 families | 598 | 0.18 | 0.25 | 1 | 9.5e-08 | ok |
| h9-20:case-03:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 156 | 0.22 | 0.26 | 1 | 7.0e-08 | ok |
| h9-20:case-03:1 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 33,386 | 0.23 | 0.24 | 1 | 5.6e-08 | ok |
| h9-20:case-03:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.12 | 0.23 | 1 | 2.2e-08 | ok |
| h9-20:case-03:3 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,804 | 0.22 | 0.40 | 1 | 4.2e-08 | ok |
| h9-20:case-03:4 | descendant | 192 | 192 | 0 | 2 nodes, 1 families | 614 | 0.23 | 0.24 | 1 | 3.8e-08 | ok |
| h9-20:case-04:0 | all_causes | 36 | 36 | 0 | 2 nodes, 1 families | 116 | 0.13 | 0.23 | 1 | 2.4e-08 | ok |
| h9-20:case-04:1 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,208 | 0.23 | 0.25 | 1 | 1.2e-08 | ok |
| h9-20:case-04:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 48 | 0.17 | 0.21 | 1 | 6.2e-08 | ok |
| h9-20:case-04:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.14 | 0.22 | 1 | 2.1e-08 | ok |
| h9-20:case-04:4 | descendant | 16,384 | 16,384 | 0 | 0 nodes, 0 families | 33,344 | 0.23 | 0.26 | 1 | 7.3e-09 | ok |
| h9-20:case-05:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.10 | 0.23 | 1 | 4.0e-09 | ok |
| h9-20:case-05:1 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 2 nodes, 1 families | 8,488 | 0.24 | 0.26 | 1 | 4.6e-08 | ok |
| h9-20:case-05:2 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 55,248 | 0.18 | 0.26 | 1 | 3.4e-08 | ok |
| h9-20:case-05:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.18 | 0.22 | 1 | 1.9e-07 | ok |
| h9-20:case-05:4 | descendant | 48 | 48 | 0 | 2 nodes, 1 families | 406 | 0.16 | 0.24 | 1 | 5.2e-08 | ok |
| h9-20:case-06:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.21 | 0.24 | 1 | 8.2e-08 | ok |
| h9-20:case-06:1 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 2 nodes, 1 families | 131,540 | 0.42 | 0.67 | 1 | 2.4e-08 | ok |
| h9-20:case-06:2 | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 409,940 | 0.53 | 1.34 | 1 | 7.8e-08 | ok |
| h9-20:case-06:3 | hidden_cause, with evidence | 262,144 | 262,144 | 0 | 0 nodes, 0 families | 426,388 | 0.45 | 1.35 | 1 | 2.7e-08 | ok |
| h9-20:case-06:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 54 | 0.17 | 0.24 | 1 | 4.3e-08 | ok |
| h9-20:case-07:0 | all_causes | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,054 | 0.22 | 0.24 | 1 | 1.9e-09 | ok |
| h9-20:case-07:1 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 2 nodes, 1 families | 2,340 | 0.18 | 0.26 | 1 | 6.9e-08 | ok |
| h9-20:case-07:2 | hidden_cause, with evidence | 16 | 16 | 0 | 0 nodes, 0 families | 32 | 0.10 | 0.23 | 1 | 1.8e-08 | ok |
| h9-20:case-07:3 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,590 | 0.21 | 0.23 | 1 | 6.8e-08 | ok |
| h9-20:case-07:4 | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 4,422 | 0.18 | 0.24 | 1 | 2.8e-08 | ok |
| h9-20:case-08:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.26 | 0.28 | 1 | 1.2e-07 | ok |
| h9-20:case-08:1 | hidden_cause, with evidence | 64 | 64 | 0 | 2 nodes, 1 families | 182 | 0.17 | 0.21 | 1 | 4.1e-08 | ok |
| h9-20:case-08:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 42 | 0.15 | 0.24 | 1 | 1.2e-08 | ok |
| h9-20:case-08:3 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 2 nodes, 1 families | 38,588 | 0.23 | 0.25 | 1 | 7.9e-08 | ok |
| h9-20:case-08:4 | descendant | 64 | 64 | 0 | 2 nodes, 1 families | 296 | 0.18 | 0.26 | 1 | 3.4e-08 | ok |
| h9-20:case-09:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.11 | 0.23 | 1 | 4.0e-09 | ok |
| h9-20:case-09:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 68 | 0.23 | 0.25 | 1 | 4.9e-08 | ok |
| h9-20:case-09:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 156 | 0.18 | 0.22 | 1 | 3.3e-08 | ok |
| h9-20:case-09:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,228 | 0.16 | 0.25 | 1 | 3.2e-08 | ok |
| h9-20:case-09:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,244 | 0.22 | 0.25 | 1 | 4.0e-09 | ok |

**1000 queries; 1000 ok; 0 R23 rows.**

## Engine used

- core: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/core/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest b6ed8b298dddba159bb95c09dc88c31989f96e812f39c9bdd202e856cb57295e); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/mebn/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest d837deabe95f45d63c8a1fd725e6b3dd755aba1453288fdc5d09e311c8b60734); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/learning/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest 5ba9fe8abf735b0c63ed154dfd2a31f8c7867d0797fcc7bd07b7027dff78b91f)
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
