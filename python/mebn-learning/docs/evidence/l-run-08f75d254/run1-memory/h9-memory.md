# H9 memory per query (R27)

One JVM per query under `heavyrun --max-gb 20`, `-Xmx19g`, sequential. **Footprint** = heavyrun's peak physical footprint (compressed and swapped pages included), the figure R17's 20.00 GB is judged on; **RSS** = the JVM's peak resident size. GB = 2^30 bytes. Bar for the difference: 1e-06. Cells of the largest clique and of all cliques are those of the compiled junction tree.

| query | kind | largest clique, plain order (cells) | largest clique, kept (cells) | restarts run | hub counts in the SSBN | all cliques (cells) | footprint GB | RSS GB | seconds | difference | status |
|---|---|---|---|---|---|---|---|---|---|---|---|
| h9-01:case-00:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-00:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-00:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-00:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-00:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.9e-09 | ok |
| h9-01:case-01:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-01:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 3.8e-08 | ok |
| h9-01:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-01:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-01:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.9e-09 | ok |
| h9-01:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-02:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-01:case-03:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-01:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 3.8e-08 | ok |
| h9-01:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-03:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 1.5e-08 | ok |
| h9-01:case-04:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-04:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-01:case-05:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 3.8e-08 | ok |
| h9-01:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-05:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-05:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-01:case-06:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 3.8e-08 | ok |
| h9-01:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-06:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-06:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-01:case-07:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.23 | 1 | 6.6e-09 | ok |
| h9-01:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-07:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-01:case-08:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 3.8e-08 | ok |
| h9-01:case-08:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-08:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-01:case-09:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-01:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-09:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-01:case-09:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 9.9e-09 | ok |
| h9-02:case-00:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 8.7e-08 | ok |
| h9-02:case-00:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 5.3e-08 | ok |
| h9-02:case-00:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-00:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 9.6e-08 | ok |
| h9-02:case-00:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-02:case-01:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 46 | 0.17 | 0.20 | 1 | 8.7e-08 | ok |
| h9-02:case-01:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-01:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.21 | 1 | 8.7e-08 | ok |
| h9-02:case-01:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 46 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-02:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 0.0e+00 | ok |
| h9-02:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 20 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-02:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 20 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-02:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 20 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-02:case-02:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-02:case-03:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.17 | 0.20 | 1 | 3.2e-08 | ok |
| h9-02:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 9.6e-08 | ok |
| h9-02:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.21 | 1 | 5.3e-08 | ok |
| h9-02:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-03:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-02:case-04:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.23 | 1 | 3.2e-08 | ok |
| h9-02:case-04:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.17 | 0.20 | 1 | 8.7e-08 | ok |
| h9-02:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-04:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.17 | 0.20 | 1 | 3.2e-08 | ok |
| h9-02:case-04:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.17 | 0.20 | 1 | 3.7e-08 | ok |
| h9-02:case-05:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 46 | 0.17 | 0.23 | 1 | 8.7e-08 | ok |
| h9-02:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 20 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-02:case-05:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 46 | 0.17 | 0.20 | 1 | 2.7e-07 | ok |
| h9-02:case-05:4 | descendant | 6 | 6 | 0 | 1 nodes, 1 families | 20 | 0.17 | 0.20 | 1 | 1.3e-09 | ok |
| h9-02:case-06:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 8.7e-08 | ok |
| h9-02:case-06:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.20 | 1 | 3.2e-08 | ok |
| h9-02:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 5.3e-08 | ok |
| h9-02:case-06:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.21 | 1 | 8.7e-08 | ok |
| h9-02:case-06:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.21 | 1 | 2.4e-08 | ok |
| h9-02:case-07:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 5.4e-08 | ok |
| h9-02:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 9.6e-08 | ok |
| h9-02:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 5.3e-08 | ok |
| h9-02:case-07:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.21 | 1 | 4.1e-08 | ok |
| h9-02:case-08:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 8.7e-08 | ok |
| h9-02:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 5.3e-08 | ok |
| h9-02:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 5.3e-08 | ok |
| h9-02:case-08:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.6e-08 | ok |
| h9-02:case-08:4 | descendant | 6 | 6 | 0 | 1 nodes, 1 families | 20 | 0.17 | 0.21 | 1 | 1.3e-09 | ok |
| h9-02:case-09:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.18 | 0.21 | 1 | 8.7e-08 | ok |
| h9-02:case-09:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 46 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-02:case-09:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-02:case-09:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-02:case-09:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 30 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-03:case-00:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-03:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 52 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-03:case-00:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-00:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-00:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.6e-08 | ok |
| h9-03:case-01:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 3.1e-08 | ok |
| h9-03:case-01:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.17 | 0.20 | 1 | 5.2e-08 | ok |
| h9-03:case-01:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-01:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 82 | 0.17 | 0.20 | 1 | 5.3e-08 | ok |
| h9-03:case-01:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.6e-08 | ok |
| h9-03:case-02:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-03:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 8.4e-09 | ok |
| h9-03:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-02:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 7.6e-08 | ok |
| h9-03:case-03:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-03:case-03:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 8.4e-09 | ok |
| h9-03:case-03:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-03:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 52 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-03:case-04:0 | all_causes | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-03:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.24 | 1 | 8.4e-09 | ok |
| h9-03:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-04:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.5e-09 | ok |
| h9-03:case-05:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 52 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-03:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.24 | 1 | 8.4e-09 | ok |
| h9-03:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.22 | 1 | 8.4e-09 | ok |
| h9-03:case-05:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 52 | 0.17 | 0.22 | 1 | 3.5e-08 | ok |
| h9-03:case-06:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 3.8e-08 | ok |
| h9-03:case-06:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-06:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 8.4e-09 | ok |
| h9-03:case-06:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 52 | 0.18 | 0.23 | 1 | 6.7e-08 | ok |
| h9-03:case-06:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 52 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-03:case-07:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-03:case-07:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 136 | 0.17 | 0.23 | 1 | 2.0e-08 | ok |
| h9-03:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 1 nodes, 1 families | 22 | 0.17 | 0.20 | 1 | 5.2e-08 | ok |
| h9-03:case-07:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-07:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.6e-08 | ok |
| h9-03:case-08:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.24 | 1 | 3.1e-08 | ok |
| h9-03:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-08:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-08:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.6e-08 | ok |
| h9-03:case-09:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.23 | 1 | 3.8e-08 | ok |
| h9-03:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.24 | 1 | 8.4e-09 | ok |
| h9-03:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-09:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.4e-09 | ok |
| h9-03:case-09:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.22 | 1 | 8.5e-09 | ok |
| h9-04:case-00:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.24 | 1 | 1.3e-07 | ok |
| h9-04:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.23 | 1 | 3.6e-08 | ok |
| h9-04:case-00:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.25 | 1 | 3.5e-07 | ok |
| h9-04:case-00:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 7.9e-09 | ok |
| h9-04:case-00:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-04:case-01:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-04:case-01:1 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.24 | 1 | 2.0e-07 | ok |
| h9-04:case-01:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.23 | 1 | 1.1e-07 | ok |
| h9-04:case-01:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 7.9e-09 | ok |
| h9-04:case-01:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.22 | 1 | 4.0e-08 | ok |
| h9-04:case-02:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.22 | 1 | 2.3e-07 | ok |
| h9-04:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.24 | 1 | 8.5e-08 | ok |
| h9-04:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.18 | 0.24 | 1 | 8.5e-08 | ok |
| h9-04:case-02:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 8.0e-08 | ok |
| h9-04:case-02:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 0.0e+00 | ok |
| h9-04:case-03:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.23 | 1 | 4.1e-08 | ok |
| h9-04:case-03:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.20 | 1 | 2.1e-08 | ok |
| h9-04:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.24 | 1 | 8.5e-08 | ok |
| h9-04:case-03:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.23 | 1 | 2.6e-07 | ok |
| h9-04:case-03:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.18 | 0.25 | 1 | 8.2e-08 | ok |
| h9-04:case-04:0 | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.23 | 1 | 2.9e-07 | ok |
| h9-04:case-04:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.23 | 1 | 3.5e-07 | ok |
| h9-04:case-04:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.23 | 1 | 2.0e-07 | ok |
| h9-04:case-04:3 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.23 | 1 | 1.7e-07 | ok |
| h9-04:case-04:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.23 | 1 | 4.0e-08 | ok |
| h9-04:case-05:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.23 | 1 | 2.0e-08 | ok |
| h9-04:case-05:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.17 | 0.24 | 1 | 3.4e-08 | ok |
| h9-04:case-05:2 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 852 | 0.17 | 0.23 | 1 | 1.7e-07 | ok |
| h9-04:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.23 | 1 | 8.5e-08 | ok |
| h9-04:case-05:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.23 | 1 | 1.8e-08 | ok |
| h9-04:case-06:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.24 | 1 | 3.6e-08 | ok |
| h9-04:case-06:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.23 | 1 | 8.2e-08 | ok |
| h9-04:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.23 | 1 | 8.5e-08 | ok |
| h9-04:case-06:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.25 | 1 | 2.6e-07 | ok |
| h9-04:case-06:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.23 | 1 | 9.8e-09 | ok |
| h9-04:case-07:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.24 | 1 | 4.1e-08 | ok |
| h9-04:case-07:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.23 | 1 | 1.7e-07 | ok |
| h9-04:case-07:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.23 | 1 | 9.4e-08 | ok |
| h9-04:case-07:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.24 | 1 | 8.2e-08 | ok |
| h9-04:case-07:4 | descendant | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.22 | 1 | 6.7e-09 | ok |
| h9-04:case-08:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 5.7e-08 | ok |
| h9-04:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.24 | 1 | 7.9e-09 | ok |
| h9-04:case-08:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.24 | 1 | 2.0e-07 | ok |
| h9-04:case-08:3 | hidden_cause, no other evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.18 | 0.25 | 1 | 2.1e-07 | ok |
| h9-04:case-08:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.23 | 1 | 2.2e-08 | ok |
| h9-04:case-09:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 1.0e-07 | ok |
| h9-04:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-04:case-09:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.24 | 1 | 1.7e-07 | ok |
| h9-04:case-09:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-04:case-09:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.23 | 1 | 3.7e-08 | ok |
| h9-05:case-00:0 | all_causes | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,380 | 0.17 | 0.23 | 1 | 1.8e-09 | ok |
| h9-05:case-00:1 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.24 | 1 | 2.3e-08 | ok |
| h9-05:case-00:2 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.23 | 1 | 2.3e-08 | ok |
| h9-05:case-00:3 | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,380 | 0.17 | 0.26 | 1 | 1.2e-07 | ok |
| h9-05:case-00:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.17 | 0.24 | 1 | 1.2e-08 | ok |
| h9-05:case-01:0 | all_causes | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.23 | 1 | 5.8e-08 | ok |
| h9-05:case-01:1 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.25 | 1 | 1.1e-07 | ok |
| h9-05:case-01:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-05:case-01:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-05:case-01:4 | descendant | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.17 | 0.23 | 1 | 9.9e-08 | ok |
| h9-05:case-02:0 | all_causes | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.20 | 1 | 5.8e-08 | ok |
| h9-05:case-02:1 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.22 | 1 | 2.8e-09 | ok |
| h9-05:case-02:2 | hidden_cause, no other evidence | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-05:case-02:3 | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-05:case-02:4 | descendant | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.24 | 1 | 3.9e-08 | ok |
| h9-05:case-03:0 | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.17 | 0.25 | 1 | 1.8e-09 | ok |
| h9-05:case-03:1 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.20 | 1 | 8.1e-08 | ok |
| h9-05:case-03:2 | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-05:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-05:case-03:4 | descendant | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.20 | 1 | 9.5e-09 | ok |
| h9-05:case-04:0 | all_causes | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.20 | 1 | 5.8e-08 | ok |
| h9-05:case-04:1 | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,380 | 0.17 | 0.25 | 1 | 1.2e-07 | ok |
| h9-05:case-04:2 | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.20 | 1 | 6.1e-08 | ok |
| h9-05:case-04:3 | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.20 | 1 | 5.8e-09 | ok |
| h9-05:case-04:4 | descendant | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-05:case-05:0 | all_causes | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.17 | 0.23 | 1 | 1.8e-09 | ok |
| h9-05:case-05:1 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.20 | 1 | 1.8e-09 | ok |
| h9-05:case-05:2 | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.20 | 1 | 5.8e-09 | ok |
| h9-05:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-05:case-05:4 | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.21 | 1 | 8.6e-09 | ok |
| h9-05:case-06:0 | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-05:case-06:1 | hidden_cause, with evidence | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.20 | 1 | 2.8e-09 | ok |
| h9-05:case-06:2 | hidden_cause, with evidence | 13,122 | 13,122 | 0 | 0 nodes, 0 families | 13,128 | 0.18 | 0.26 | 1 | 1.8e-09 | ok |
| h9-05:case-06:3 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.20 | 1 | 2.8e-09 | ok |
| h9-05:case-06:4 | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.18 | 0.20 | 1 | 2.3e-08 | ok |
| h9-05:case-07:0 | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.20 | 1 | 2.8e-09 | ok |
| h9-05:case-07:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-05:case-07:2 | hidden_cause, with evidence | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-05:case-07:3 | hidden_cause, no other evidence | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.21 | 1 | 5.8e-09 | ok |
| h9-05:case-07:4 | descendant | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-05:case-08:0 | all_causes | 54 | 54 | 0 | 0 nodes, 0 families | 60 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-05:case-08:1 | hidden_cause, with evidence | 4,374 | 4,374 | 0 | 0 nodes, 0 families | 4,380 | 0.17 | 0.20 | 1 | 1.2e-07 | ok |
| h9-05:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-05:case-08:3 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.20 | 1 | 8.1e-08 | ok |
| h9-05:case-08:4 | descendant | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.21 | 1 | 4.5e-08 | ok |
| h9-05:case-09:0 | all_causes | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-05:case-09:1 | hidden_cause, with evidence | 18 | 18 | 0 | 0 nodes, 0 families | 24 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-05:case-09:2 | hidden_cause, with evidence | 486 | 486 | 0 | 0 nodes, 0 families | 492 | 0.17 | 0.20 | 1 | 2.8e-09 | ok |
| h9-05:case-09:3 | hidden_cause, with evidence | 1,458 | 1,458 | 0 | 0 nodes, 0 families | 1,464 | 0.17 | 0.20 | 1 | 5.8e-08 | ok |
| h9-05:case-09:4 | descendant | 162 | 162 | 0 | 0 nodes, 0 families | 168 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-06:case-00:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-06:case-00:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-00:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-00:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-00:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-06:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 0.0e+00 | ok |
| h9-06:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-01:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 2.8e-08 | ok |
| h9-06:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 0.0e+00 | ok |
| h9-06:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 1.1e-08 | ok |
| h9-06:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.1e-08 | ok |
| h9-06:case-02:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.6e-08 | ok |
| h9-06:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 0.0e+00 | ok |
| h9-06:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-03:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-06:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 0.0e+00 | ok |
| h9-06:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 0 | 1.1e-08 | ok |
| h9-06:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-04:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.6e-08 | ok |
| h9-06:case-05:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 0.0e+00 | ok |
| h9-06:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-05:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-06:case-06:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-06:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.1e-08 | ok |
| h9-06:case-06:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-06:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-06:case-07:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 0.0e+00 | ok |
| h9-06:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 1.1e-08 | ok |
| h9-06:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.15 | 0.21 | 1 | 1.1e-08 | ok |
| h9-06:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.16 | 0.21 | 1 | 1.1e-08 | ok |
| h9-06:case-07:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.16 | 0.23 | 1 | 2.8e-08 | ok |
| h9-06:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.16 | 0.23 | 1 | 1.9e-08 | ok |
| h9-06:case-08:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-06:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.1e-08 | ok |
| h9-06:case-08:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-06:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.16 | 0.23 | 1 | 1.9e-08 | ok |
| h9-06:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.16 | 0.22 | 1 | 1.1e-08 | ok |
| h9-06:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.15 | 0.21 | 1 | 1.1e-08 | ok |
| h9-06:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.16 | 0.23 | 1 | 1.1e-08 | ok |
| h9-06:case-09:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.15 | 0.22 | 1 | 2.8e-08 | ok |
| h9-08:case-00:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 1.2e-08 | ok |
| h9-08:case-00:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.15 | 0.21 | 1 | 1.7e-08 | ok |
| h9-08:case-00:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.22 | 1 | 1.7e-08 | ok |
| h9-08:case-00:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.16 | 0.21 | 1 | 1.7e-08 | ok |
| h9-08:case-00:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-08:case-01:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.0e-08 | ok |
| h9-08:case-01:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-01:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-01:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-01:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-08:case-02:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.8e-09 | ok |
| h9-08:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 1.7e-08 | ok |
| h9-08:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-02:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 3.2e-08 | ok |
| h9-08:case-03:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 6.0e-08 | ok |
| h9-08:case-03:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 1.7e-08 | ok |
| h9-08:case-03:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-03:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-08:case-04:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.0e-08 | ok |
| h9-08:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-04:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-08:case-05:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-08:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-05:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.2e-08 | ok |
| h9-08:case-06:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.8e-09 | ok |
| h9-08:case-06:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-06:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-06:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 1.7e-08 | ok |
| h9-08:case-06:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 3.2e-08 | ok |
| h9-08:case-07:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.0e-08 | ok |
| h9-08:case-07:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-07:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-07:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.2e-08 | ok |
| h9-08:case-08:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.0e-08 | ok |
| h9-08:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 1.7e-08 | ok |
| h9-08:case-08:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 0 | 1.7e-08 | ok |
| h9-08:case-08:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 3.2e-08 | ok |
| h9-08:case-09:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.8e-09 | ok |
| h9-08:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-09:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 0 | 1.7e-08 | ok |
| h9-08:case-09:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-08:case-09:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 0 | 1.2e-08 | ok |
| h9-09:case-00:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-09:case-00:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.21 | 1 | 6.8e-09 | ok |
| h9-09:case-00:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.21 | 1 | 4.0e-08 | ok |
| h9-09:case-00:3 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-09:case-00:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.20 | 1 | 1.2e-09 | ok |
| h9-09:case-01:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.23 | 1 | 8.5e-09 | ok |
| h9-09:case-01:1 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.17 | 0.20 | 1 | 4.7e-08 | ok |
| h9-09:case-01:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.21 | 1 | 3.7e-08 | ok |
| h9-09:case-01:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.20 | 1 | 6.8e-09 | ok |
| h9-09:case-01:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 32 | 0.17 | 0.20 | 1 | 2.1e-08 | ok |
| h9-09:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 7.1e-09 | ok |
| h9-09:case-02:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 4.0e-08 | ok |
| h9-09:case-02:2 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 544 | 0.17 | 0.21 | 1 | 1.3e-08 | ok |
| h9-09:case-02:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.21 | 1 | 1.1e-07 | ok |
| h9-09:case-02:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.20 | 1 | 3.0e-08 | ok |
| h9-09:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 7.1e-09 | ok |
| h9-09:case-03:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.21 | 1 | 1.1e-07 | ok |
| h9-09:case-03:2 | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-03:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-03:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.2e-09 | ok |
| h9-09:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.1e-09 | ok |
| h9-09:case-04:1 | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 544 | 0.17 | 0.20 | 1 | 4.7e-08 | ok |
| h9-09:case-04:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-04:3 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.17 | 0.20 | 1 | 1.3e-08 | ok |
| h9-09:case-04:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.20 | 1 | 1.2e-09 | ok |
| h9-09:case-05:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 2.8e-08 | ok |
| h9-09:case-05:1 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.17 | 0.20 | 1 | 4.7e-08 | ok |
| h9-09:case-05:2 | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-05:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-05:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.21 | 1 | 1.2e-09 | ok |
| h9-09:case-06:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.1e-09 | ok |
| h9-09:case-06:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.21 | 1 | 1.3e-08 | ok |
| h9-09:case-06:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.22 | 1 | 4.0e-08 | ok |
| h9-09:case-06:3 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-06:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.21 | 1 | 2.7e-08 | ok |
| h9-09:case-07:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.1e-09 | ok |
| h9-09:case-07:1 | hidden_cause, with evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.21 | 1 | 4.0e-08 | ok |
| h9-09:case-07:2 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 160 | 0.17 | 0.21 | 1 | 4.5e-08 | ok |
| h9-09:case-07:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.20 | 1 | 6.8e-09 | ok |
| h9-09:case-07:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.18 | 0.21 | 1 | 1.7e-08 | ok |
| h9-09:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 7.1e-09 | ok |
| h9-09:case-08:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-08:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.22 | 1 | 3.7e-08 | ok |
| h9-09:case-08:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.18 | 0.21 | 1 | 1.1e-07 | ok |
| h9-09:case-08:4 | descendant | 24 | 24 | 0 | 0 nodes, 0 families | 40 | 0.17 | 0.21 | 1 | 4.2e-08 | ok |
| h9-09:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.1e-09 | ok |
| h9-09:case-09:1 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 56 | 0.17 | 0.24 | 1 | 4.3e-08 | ok |
| h9-09:case-09:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.1e-07 | ok |
| h9-09:case-09:3 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 544 | 0.17 | 0.20 | 1 | 4.0e-08 | ok |
| h9-09:case-09:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 64 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-10:case-00:0 | all_causes | 384 | 384 | 0 | 1 nodes, 1 families | 454 | 0.17 | 0.20 | 1 | 8.5e-09 | ok |
| h9-10:case-00:1 | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 550 | 0.17 | 0.23 | 1 | 8.4e-08 | ok |
| h9-10:case-00:2 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,330 | 1.28 | 1.30 | 1 | 5.0e-08 | ok |
| h9-10:case-00:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-00:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 9.7e-09 | ok |
| h9-10:case-01:0 | all_causes | 384 | 384 | 0 | 1 nodes, 1 families | 454 | 0.17 | 0.22 | 1 | 8.5e-09 | ok |
| h9-10:case-01:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-01:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-01:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 578 | 0.17 | 0.20 | 1 | 3.0e-08 | ok |
| h9-10:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-10:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-02:3 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 942 | 0.17 | 0.21 | 1 | 2.2e-08 | ok |
| h9-10:case-02:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 966 | 0.17 | 0.24 | 1 | 8.0e-08 | ok |
| h9-10:case-03:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-10:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-03:3 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 566 | 0.17 | 0.21 | 1 | 5.7e-09 | ok |
| h9-10:case-03:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 4.6e-08 | ok |
| h9-10:case-04:0 | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 254 | 0.17 | 0.21 | 1 | 8.5e-09 | ok |
| h9-10:case-04:1 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 614 | 0.17 | 0.20 | 1 | 1.0e-07 | ok |
| h9-10:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-04:4 | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 722 | 0.17 | 0.21 | 1 | 1.4e-07 | ok |
| h9-10:case-05:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-10:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-05:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-05:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 562 | 0.17 | 0.24 | 1 | 4.7e-08 | ok |
| h9-10:case-06:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-10:case-06:1 | hidden_cause, with evidence | 48 | 48 | 0 | 0 nodes, 0 families | 86 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-10:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-06:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-06:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 942 | 0.17 | 0.20 | 1 | 6.7e-08 | ok |
| h9-10:case-07:0 | all_causes | 384 | 384 | 0 | 1 nodes, 1 families | 454 | 0.17 | 0.25 | 1 | 8.5e-09 | ok |
| h9-10:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-07:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 9.7e-09 | ok |
| h9-10:case-08:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-10:case-08:1 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 906 | 0.17 | 0.20 | 1 | 6.8e-08 | ok |
| h9-10:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 1.4e-08 | ok |
| h9-10:case-08:3 | hidden_cause, with evidence | 12 | 12 | 0 | 0 nodes, 0 families | 26 | 0.17 | 0.21 | 1 | 9.1e-08 | ok |
| h9-10:case-08:4 | descendant | 768 | 768 | 0 | 1 nodes, 1 families | 986 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-10:case-09:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-10:case-09:1 | hidden_cause, no other evidence | 192 | 192 | 0 | 0 nodes, 0 families | 326 | 0.17 | 0.20 | 1 | 4.7e-08 | ok |
| h9-10:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-10:case-09:3 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,822 | 0.17 | 0.24 | 1 | 1.9e-07 | ok |
| h9-10:case-09:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 4.6e-08 | ok |
| h9-11:case-00:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.20 | 1 | 2.0e-08 | ok |
| h9-11:case-00:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-11:case-00:2 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-00:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-11:case-00:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.18 | 0.20 | 1 | 5.2e-09 | ok |
| h9-11:case-01:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.20 | 1 | 2.0e-08 | ok |
| h9-11:case-01:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.21 | 1 | 1.5e-08 | ok |
| h9-11:case-01:2 | hidden_cause, with evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-11:case-01:3 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-11:case-01:4 | descendant | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.21 | 1 | 5.5e-08 | ok |
| h9-11:case-02:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.21 | 1 | 2.0e-08 | ok |
| h9-11:case-02:1 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-11:case-02:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-11:case-02:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-11:case-02:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.20 | 1 | 1.1e-09 | ok |
| h9-11:case-03:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.21 | 1 | 2.0e-08 | ok |
| h9-11:case-03:1 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.21 | 1 | 1.2e-08 | ok |
| h9-11:case-03:2 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.21 | 1 | 1.2e-08 | ok |
| h9-11:case-03:3 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-03:4 | descendant | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.18 | 0.21 | 1 | 2.5e-08 | ok |
| h9-11:case-04:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.26 | 1 | 1.9e-08 | ok |
| h9-11:case-04:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-04:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.20 | 1 | 4.3e-08 | ok |
| h9-11:case-04:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 60 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-11:case-04:4 | descendant | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.21 | 1 | 5.5e-08 | ok |
| h9-11:case-05:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.24 | 1 | 6.9e-09 | ok |
| h9-11:case-05:1 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-11:case-05:2 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-05:3 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.21 | 1 | 3.1e-08 | ok |
| h9-11:case-05:4 | descendant | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.17 | 0.21 | 1 | 5.1e-09 | ok |
| h9-11:case-06:0 | all_causes | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.25 | 1 | 1.9e-08 | ok |
| h9-11:case-06:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-06:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 140 | 0.17 | 0.20 | 1 | 2.2e-08 | ok |
| h9-11:case-06:3 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-11:case-06:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 140 | 0.17 | 0.21 | 1 | 2.1e-08 | ok |
| h9-11:case-07:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-11:case-07:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.21 | 1 | 1.3e-08 | ok |
| h9-11:case-07:2 | hidden_cause, with evidence | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-11:case-07:3 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-07:4 | descendant | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-08:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-11:case-08:1 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-11:case-08:2 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-08:3 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.21 | 1 | 1.2e-08 | ok |
| h9-11:case-08:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 88 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-11:case-09:0 | all_causes | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.18 | 0.26 | 1 | 2.0e-08 | ok |
| h9-11:case-09:1 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-09:2 | hidden_cause, no other evidence | 18 | 18 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-11:case-09:3 | hidden_cause, no other evidence | 9 | 9 | 0 | 0 nodes, 0 families | 9 | 0.17 | 0.20 | 1 | 1.5e-08 | ok |
| h9-11:case-09:4 | descendant | 18 | 18 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.20 | 1 | 5.1e-09 | ok |
| h9-12:case-00:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.1e-09 | ok |
| h9-12:case-00:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.20 | 1 | 9.7e-08 | ok |
| h9-12:case-00:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-00:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-00:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-12:case-01:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 7.2e-09 | ok |
| h9-12:case-01:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-01:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.21 | 1 | 6.0e-08 | ok |
| h9-12:case-01:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.17 | 0.20 | 1 | 6.0e-08 | ok |
| h9-12:case-01:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 4.1e-08 | ok |
| h9-12:case-02:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.22 | 1 | 8.1e-09 | ok |
| h9-12:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-02:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-12:case-02:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.3e-08 | ok |
| h9-12:case-02:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-12:case-03:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 8.1e-09 | ok |
| h9-12:case-03:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.18 | 0.21 | 1 | 2.0e-08 | ok |
| h9-12:case-03:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.3e-08 | ok |
| h9-12:case-03:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 4.1e-08 | ok |
| h9-12:case-04:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.1e-09 | ok |
| h9-12:case-04:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 6.3e-08 | ok |
| h9-12:case-04:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-04:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-12:case-05:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.1e-09 | ok |
| h9-12:case-05:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-05:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-05:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.17 | 0.20 | 1 | 9.3e-09 | ok |
| h9-12:case-06:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.24 | 1 | 4.2e-07 | ok |
| h9-12:case-06:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 6.3e-08 | ok |
| h9-12:case-06:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 6.3e-08 | ok |
| h9-12:case-06:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.24 | 1 | 6.0e-08 | ok |
| h9-12:case-06:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-12:case-07:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.20 | 1 | 7.2e-09 | ok |
| h9-12:case-07:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 6.3e-08 | ok |
| h9-12:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 6.3e-08 | ok |
| h9-12:case-07:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.17 | 0.23 | 1 | 3.8e-08 | ok |
| h9-12:case-07:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 116 | 0.17 | 0.23 | 1 | 8.8e-11 | ok |
| h9-12:case-08:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.1e-09 | ok |
| h9-12:case-08:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-08:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 72 | 0.17 | 0.20 | 1 | 2.0e-08 | ok |
| h9-12:case-08:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.17 | 0.24 | 1 | 9.3e-09 | ok |
| h9-12:case-09:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.22 | 1 | 7.2e-09 | ok |
| h9-12:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 6.3e-08 | ok |
| h9-12:case-09:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.17 | 0.20 | 1 | 3.8e-08 | ok |
| h9-12:case-09:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 88 | 0.18 | 0.20 | 1 | 3.8e-08 | ok |
| h9-12:case-09:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.21 | 1 | 4.1e-08 | ok |
| h9-13:case-00:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 1.6e-08 | ok |
| h9-13:case-00:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 6.9e-09 | ok |
| h9-13:case-00:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-00:3 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.21 | 1 | 1.9e-08 | ok |
| h9-13:case-00:4 | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 5.2e-08 | ok |
| h9-13:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-13:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-01:2 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.21 | 1 | 6.9e-09 | ok |
| h9-13:case-01:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 6.9e-09 | ok |
| h9-13:case-01:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 5.9e-09 | ok |
| h9-13:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-13:case-02:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 6.9e-09 | ok |
| h9-13:case-02:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 6.9e-09 | ok |
| h9-13:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-02:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 2.5e-08 | ok |
| h9-13:case-03:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 1.6e-08 | ok |
| h9-13:case-03:1 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.21 | 1 | 1.9e-08 | ok |
| h9-13:case-03:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-13:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-03:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 4.9e-08 | ok |
| h9-13:case-04:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-13:case-04:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.21 | 1 | 6.9e-09 | ok |
| h9-13:case-04:2 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-13:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-04:4 | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-13:case-05:0 | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.17 | 0.20 | 1 | 8.5e-08 | ok |
| h9-13:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-13:case-05:2 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 2.6e-08 | ok |
| h9-13:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-05:4 | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.17 | 0.21 | 1 | 2.3e-08 | ok |
| h9-13:case-06:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-13:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-06:2 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 6.9e-09 | ok |
| h9-13:case-06:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 6.9e-09 | ok |
| h9-13:case-06:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 4.9e-08 | ok |
| h9-13:case-07:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-13:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-07:4 | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-13:case-08:0 | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.18 | 0.21 | 1 | 1.6e-08 | ok |
| h9-13:case-08:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 6.9e-09 | ok |
| h9-13:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-08:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.25 | 1 | 6.9e-09 | ok |
| h9-13:case-08:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.21 | 1 | 4.9e-08 | ok |
| h9-13:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-13:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 3.5e-08 | ok |
| h9-13:case-09:3 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.21 | 1 | 3.5e-08 | ok |
| h9-13:case-09:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 4.9e-08 | ok |
| h9-14:case-00:0 | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 518 | 0.17 | 0.20 | 1 | 2.6e-08 | ok |
| h9-14:case-00:1 | hidden_cause, with evidence | 128 | 128 | 0 | 2 nodes, 1 families | 424 | 0.17 | 0.20 | 1 | 3.2e-08 | ok |
| h9-14:case-00:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 150 | 0.17 | 0.24 | 1 | 8.3e-08 | ok |
| h9-14:case-00:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.4e-08 | ok |
| h9-14:case-00:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.26 | 1 | 7.5e-09 | ok |
| h9-14:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 3.8e-09 | ok |
| h9-14:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-01:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.20 | 1 | 7.3e-09 | ok |
| h9-14:case-01:3 | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 454 | 0.17 | 0.23 | 1 | 1.7e-08 | ok |
| h9-14:case-01:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.21 | 1 | 2.3e-08 | ok |
| h9-14:case-02:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.17 | 0.20 | 1 | 2.6e-08 | ok |
| h9-14:case-02:1 | hidden_cause, with evidence | 48 | 48 | 0 | 2 nodes, 1 families | 194 | 0.17 | 0.24 | 1 | 9.1e-08 | ok |
| h9-14:case-02:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 254 | 0.17 | 0.20 | 1 | 8.3e-08 | ok |
| h9-14:case-02:3 | hidden_cause, with evidence | 32 | 32 | 0 | 1 nodes, 1 families | 146 | 0.17 | 0.23 | 1 | 2.8e-08 | ok |
| h9-14:case-02:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.20 | 1 | 9.8e-09 | ok |
| h9-14:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 14 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-14:case-03:1 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 268 | 0.17 | 0.24 | 1 | 1.9e-08 | ok |
| h9-14:case-03:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 150 | 0.17 | 0.20 | 1 | 4.6e-09 | ok |
| h9-14:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-03:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 254 | 0.18 | 0.21 | 1 | 6.7e-08 | ok |
| h9-14:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 3.8e-09 | ok |
| h9-14:case-04:1 | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 1 families | 580 | 0.17 | 0.24 | 1 | 1.6e-07 | ok |
| h9-14:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-04:3 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 292 | 0.17 | 0.20 | 1 | 4.3e-08 | ok |
| h9-14:case-04:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 7.5e-09 | ok |
| h9-14:case-05:0 | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 134 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-14:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-05:2 | hidden_cause, with evidence | 192 | 192 | 0 | 3 nodes, 1 families | 544 | 0.17 | 0.23 | 1 | 4.5e-08 | ok |
| h9-14:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 1.4e-08 | ok |
| h9-14:case-05:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 254 | 0.17 | 0.23 | 1 | 6.7e-08 | ok |
| h9-14:case-06:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.23 | 1 | 2.5e-08 | ok |
| h9-14:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-06:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.17 | 0.20 | 1 | 4.7e-08 | ok |
| h9-14:case-06:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 1.8e-07 | ok |
| h9-14:case-06:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.26 | 1 | 7.5e-09 | ok |
| h9-14:case-07:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 38 | 0.17 | 0.24 | 1 | 2.6e-08 | ok |
| h9-14:case-07:1 | hidden_cause, with evidence | 128 | 128 | 0 | 2 nodes, 1 families | 392 | 0.17 | 0.22 | 1 | 2.4e-08 | ok |
| h9-14:case-07:2 | hidden_cause, with evidence | 384 | 384 | 0 | 1 nodes, 1 families | 454 | 0.17 | 0.23 | 1 | 2.4e-08 | ok |
| h9-14:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-07:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 234 | 0.17 | 0.20 | 1 | 8.1e-09 | ok |
| h9-14:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.26 | 1 | 3.8e-09 | ok |
| h9-14:case-08:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 150 | 0.17 | 0.20 | 1 | 8.3e-08 | ok |
| h9-14:case-08:2 | hidden_cause, with evidence | 8 | 8 | 0 | 1 nodes, 1 families | 42 | 0.18 | 0.21 | 1 | 1.9e-09 | ok |
| h9-14:case-08:3 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 292 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-14:case-08:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 338 | 0.17 | 0.24 | 1 | 3.9e-08 | ok |
| h9-14:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.26 | 1 | 1.2e-08 | ok |
| h9-14:case-09:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.18 | 0.21 | 1 | 5.2e-08 | ok |
| h9-14:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 28 | 0.17 | 0.21 | 1 | 7.3e-09 | ok |
| h9-14:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.4e-08 | ok |
| h9-14:case-09:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 234 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-15:case-00:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 1.1e-16 | ok |
| h9-15:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.20 | 1 | 1.0e-07 | ok |
| h9-15:case-00:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 6.6e-09 | ok |
| h9-15:case-00:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.18 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-00:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.20 | 1 | 8.2e-08 | ok |
| h9-15:case-01:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-15:case-01:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-01:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 6.6e-09 | ok |
| h9-15:case-01:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 7.9e-09 | ok |
| h9-15:case-02:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.8e-17 | ok |
| h9-15:case-02:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 0 | 6.6e-09 | ok |
| h9-15:case-02:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-15:case-02:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-02:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-15:case-03:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.8e-17 | ok |
| h9-15:case-03:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-03:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-03:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-03:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-15:case-04:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.18 | 0.21 | 1 | 3.6e-08 | ok |
| h9-15:case-04:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-04:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-04:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-15:case-05:0 | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-15:case-05:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-05:2 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.20 | 1 | 1.6e-08 | ok |
| h9-15:case-05:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-05:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.17 | 0.20 | 1 | 1.2e-07 | ok |
| h9-15:case-06:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.8e-08 | ok |
| h9-15:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-06:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-15:case-06:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 2.1e-08 | ok |
| h9-15:case-07:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 5.6e-17 | ok |
| h9-15:case-07:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-07:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.20 | 1 | 1.2e-07 | ok |
| h9-15:case-07:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-07:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 86 | 0.18 | 0.20 | 1 | 1.2e-07 | ok |
| h9-15:case-08:0 | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 26 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-15:case-08:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.6e-09 | ok |
| h9-15:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 38 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-15:case-08:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-15:case-08:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.20 | 1 | 1.4e-07 | ok |
| h9-15:case-09:0 | all_causes | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 2.8e-17 | ok |
| h9-15:case-09:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 56 | 0.17 | 0.20 | 1 | 2.4e-08 | ok |
| h9-15:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 6.6e-09 | ok |
| h9-15:case-09:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.21 | 1 | 6.6e-09 | ok |
| h9-15:case-09:4 | descendant | 12 | 12 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 0 | 2.1e-08 | ok |
| h9-16:case-00:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.23 | 1 | 1.5e-08 | ok |
| h9-16:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 5.5e-08 | ok |
| h9-16:case-00:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.21 | 1 | 1.6e-07 | ok |
| h9-16:case-00:3 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.20 | 1 | 1.6e-07 | ok |
| h9-16:case-00:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.23 | 1 | 3.0e-07 | ok |
| h9-16:case-01:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.24 | 1 | 7.3e-08 | ok |
| h9-16:case-01:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 4.4e-08 | ok |
| h9-16:case-01:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-16:case-01:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.20 | 1 | 9.6e-09 | ok |
| h9-16:case-01:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.24 | 1 | 2.9e-07 | ok |
| h9-16:case-02:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.24 | 1 | 1.6e-08 | ok |
| h9-16:case-02:1 | hidden_cause, no other evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 3.7e-08 | ok |
| h9-16:case-02:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.21 | 1 | 4.4e-08 | ok |
| h9-16:case-02:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.21 | 1 | 5.5e-08 | ok |
| h9-16:case-02:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 464 | 0.17 | 0.23 | 1 | 5.8e-08 | ok |
| h9-16:case-03:0 | all_causes | 384 | 384 | 0 | 1 nodes, 1 families | 464 | 0.17 | 0.23 | 1 | 1.5e-08 | ok |
| h9-16:case-03:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.21 | 1 | 3.3e-08 | ok |
| h9-16:case-03:2 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.20 | 1 | 9.6e-09 | ok |
| h9-16:case-03:3 | hidden_cause, no other evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.21 | 1 | 9.6e-09 | ok |
| h9-16:case-03:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 464 | 0.17 | 0.23 | 1 | 5.8e-08 | ok |
| h9-16:case-04:0 | all_causes | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.23 | 1 | 1.6e-08 | ok |
| h9-16:case-04:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.20 | 1 | 4.4e-08 | ok |
| h9-16:case-04:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.25 | 1 | 1.6e-07 | ok |
| h9-16:case-04:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.24 | 1 | 2.9e-08 | ok |
| h9-16:case-04:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.18 | 0.23 | 1 | 3.4e-07 | ok |
| h9-16:case-05:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.23 | 1 | 4.3e-08 | ok |
| h9-16:case-05:1 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.23 | 1 | 1.6e-07 | ok |
| h9-16:case-05:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.24 | 1 | 1.3e-08 | ok |
| h9-16:case-05:3 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.18 | 0.23 | 1 | 1.6e-07 | ok |
| h9-16:case-05:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 464 | 0.17 | 0.23 | 1 | 1.7e-08 | ok |
| h9-16:case-06:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.24 | 1 | 1.5e-08 | ok |
| h9-16:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 62 | 0.18 | 0.23 | 1 | 8.5e-08 | ok |
| h9-16:case-06:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.18 | 0.20 | 1 | 2.1e-07 | ok |
| h9-16:case-06:3 | hidden_cause, no other evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.20 | 1 | 1.6e-07 | ok |
| h9-16:case-06:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 7.2e-08 | ok |
| h9-16:case-07:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.21 | 1 | 7.3e-08 | ok |
| h9-16:case-07:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.24 | 1 | 5.5e-08 | ok |
| h9-16:case-07:2 | hidden_cause, with evidence | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.20 | 1 | 1.6e-07 | ok |
| h9-16:case-07:3 | hidden_cause, no other evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 3.7e-08 | ok |
| h9-16:case-07:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.20 | 1 | 3.4e-07 | ok |
| h9-16:case-08:0 | all_causes | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.23 | 1 | 2.6e-08 | ok |
| h9-16:case-08:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.20 | 1 | 4.4e-08 | ok |
| h9-16:case-08:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.18 | 0.21 | 1 | 4.4e-08 | ok |
| h9-16:case-08:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-16:case-08:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 266 | 0.17 | 0.20 | 1 | 2.9e-07 | ok |
| h9-16:case-09:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 7.3e-08 | ok |
| h9-16:case-09:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 1.3e-08 | ok |
| h9-16:case-09:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-16:case-09:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.21 | 1 | 5.5e-08 | ok |
| h9-16:case-09:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.20 | 1 | 3.1e-08 | ok |
| h9-17:case-00:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.18 | 0.24 | 1 | 2.6e-09 | ok |
| h9-17:case-00:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.17 | 0.24 | 1 | 3.4e-08 | ok |
| h9-17:case-00:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 110 | 0.17 | 0.20 | 1 | 1.7e-07 | ok |
| h9-17:case-00:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-17:case-00:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.18 | 0.21 | 1 | 5.3e-09 | ok |
| h9-17:case-01:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.22 | 1 | 5.2e-09 | ok |
| h9-17:case-01:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 160 | 0.18 | 0.20 | 1 | 2.1e-07 | ok |
| h9-17:case-01:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 5.5e-08 | ok |
| h9-17:case-01:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 6.2e-08 | ok |
| h9-17:case-01:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.17 | 0.21 | 1 | 4.0e-08 | ok |
| h9-17:case-02:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.18 | 0.25 | 1 | 3.5e-08 | ok |
| h9-17:case-02:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-17:case-02:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-17:case-02:3 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 160 | 0.17 | 0.20 | 1 | 9.4e-08 | ok |
| h9-17:case-02:4 | descendant | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 1.7e-08 | ok |
| h9-17:case-03:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.17 | 0.25 | 1 | 3.5e-08 | ok |
| h9-17:case-03:1 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 164 | 0.17 | 0.20 | 1 | 1.6e-07 | ok |
| h9-17:case-03:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 160 | 0.17 | 0.21 | 1 | 9.4e-08 | ok |
| h9-17:case-03:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-17:case-03:4 | descendant | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.25 | 1 | 4.9e-09 | ok |
| h9-17:case-04:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.17 | 0.25 | 1 | 5.2e-09 | ok |
| h9-17:case-04:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.21 | 1 | 6.2e-08 | ok |
| h9-17:case-04:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.17 | 0.25 | 1 | 2.5e-08 | ok |
| h9-17:case-04:3 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 44 | 0.18 | 0.20 | 1 | 1.1e-07 | ok |
| h9-17:case-04:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.18 | 0.21 | 1 | 6.6e-08 | ok |
| h9-17:case-05:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-17:case-05:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.17 | 0.20 | 1 | 9.4e-08 | ok |
| h9-17:case-05:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.23 | 1 | 5.5e-08 | ok |
| h9-17:case-05:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 1.6e-07 | ok |
| h9-17:case-05:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 9.9e-09 | ok |
| h9-17:case-06:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.17 | 0.24 | 1 | 3.5e-08 | ok |
| h9-17:case-06:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.17 | 0.20 | 1 | 6.2e-08 | ok |
| h9-17:case-06:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 5.5e-08 | ok |
| h9-17:case-06:3 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.17 | 0.20 | 1 | 1.5e-07 | ok |
| h9-17:case-06:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.17 | 0.23 | 1 | 1.2e-08 | ok |
| h9-17:case-07:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 8.5e-08 | ok |
| h9-17:case-07:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-17:case-07:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 5.5e-08 | ok |
| h9-17:case-07:3 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 76 | 0.17 | 0.20 | 1 | 1.5e-07 | ok |
| h9-17:case-07:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 9.9e-09 | ok |
| h9-17:case-08:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 1.1e-16 | ok |
| h9-17:case-08:1 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.17 | 0.20 | 1 | 9.0e-08 | ok |
| h9-17:case-08:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 44 | 0.17 | 0.22 | 1 | 1.1e-07 | ok |
| h9-17:case-08:3 | hidden_cause, with evidence | 12 | 12 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-17:case-08:4 | descendant | 192 | 192 | 0 | 1 nodes, 1 families | 262 | 0.17 | 0.23 | 1 | 4.2e-08 | ok |
| h9-17:case-09:0 | all_causes | 4 | 4 | 0 | 0 nodes, 0 families | 4 | 0.17 | 0.23 | 1 | 3.5e-08 | ok |
| h9-17:case-09:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 58 | 0.17 | 0.20 | 1 | 5.5e-08 | ok |
| h9-17:case-09:2 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 62 | 0.17 | 0.20 | 1 | 6.2e-08 | ok |
| h9-17:case-09:3 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 80 | 0.18 | 0.20 | 1 | 4.8e-08 | ok |
| h9-17:case-09:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 106 | 0.17 | 0.20 | 1 | 6.6e-08 | ok |
| h9-18:case-00:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-00:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-18:case-00:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-18:case-00:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-00:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 7.9e-09 | ok |
| h9-18:case-01:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-01:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 2.7e-08 | ok |
| h9-18:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-01:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 3.0e-08 | ok |
| h9-18:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 1.2e-08 | ok |
| h9-18:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-02:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 3.0e-08 | ok |
| h9-18:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-18:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 0 | 2.7e-08 | ok |
| h9-18:case-03:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 7.9e-09 | ok |
| h9-18:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 2.7e-08 | ok |
| h9-18:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 2.7e-08 | ok |
| h9-18:case-04:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-04:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 7.9e-09 | ok |
| h9-18:case-05:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 0 | 2.7e-08 | ok |
| h9-18:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-05:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-05:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 0 | 2.8e-08 | ok |
| h9-18:case-06:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.1e-08 | ok |
| h9-18:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-06:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-06:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 0 | 2.7e-08 | ok |
| h9-18:case-06:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 7.9e-09 | ok |
| h9-18:case-07:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.2e-08 | ok |
| h9-18:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-07:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 0 | 2.7e-08 | ok |
| h9-18:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-07:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 3.0e-08 | ok |
| h9-18:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-08:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-18:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-08:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 7.9e-09 | ok |
| h9-18:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-18:case-09:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 0 | 2.7e-08 | ok |
| h9-18:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-18:case-09:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.8e-08 | ok |
| h9-19:case-00:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.25 | 1 | 1.2e-07 | ok |
| h9-19:case-00:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 66 | 0.17 | 0.20 | 1 | 1.2e-07 | ok |
| h9-19:case-00:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 114 | 0.18 | 0.24 | 1 | 1.7e-07 | ok |
| h9-19:case-00:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-19:case-00:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.25 | 1 | 7.9e-08 | ok |
| h9-19:case-01:0 | all_causes | 12 | 12 | 0 | 1 nodes, 1 families | 34 | 0.17 | 0.27 | 1 | 1.5e-09 | ok |
| h9-19:case-01:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.5e-09 | ok |
| h9-19:case-01:2 | hidden_cause, with evidence | 96 | 96 | 0 | 1 nodes, 1 families | 162 | 0.17 | 0.24 | 1 | 1.8e-07 | ok |
| h9-19:case-01:3 | hidden_cause, with evidence | 8 | 8 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.25 | 1 | 4.2e-08 | ok |
| h9-19:case-01:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 114 | 0.18 | 0.20 | 1 | 2.5e-08 | ok |
| h9-19:case-02:0 | all_causes | 96 | 96 | 0 | 1 nodes, 1 families | 168 | 0.17 | 0.25 | 1 | 6.9e-09 | ok |
| h9-19:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 3.6e-08 | ok |
| h9-19:case-02:2 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-19:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 32 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-19:case-02:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.23 | 1 | 4.0e-08 | ok |
| h9-19:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 8.1e-09 | ok |
| h9-19:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.21 | 1 | 3.6e-08 | ok |
| h9-19:case-03:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 114 | 0.17 | 0.21 | 1 | 9.6e-08 | ok |
| h9-19:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-19:case-03:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.17 | 0.23 | 1 | 5.2e-09 | ok |
| h9-19:case-04:0 | all_causes | 384 | 384 | 0 | 1 nodes, 1 families | 468 | 0.17 | 0.22 | 1 | 1.1e-08 | ok |
| h9-19:case-04:1 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.17 | 0.21 | 1 | 2.9e-08 | ok |
| h9-19:case-04:2 | hidden_cause, with evidence | 48 | 48 | 0 | 1 nodes, 1 families | 114 | 0.17 | 0.21 | 1 | 9.2e-08 | ok |
| h9-19:case-04:3 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.22 | 1 | 8.5e-09 | ok |
| h9-19:case-04:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 74 | 0.18 | 0.23 | 1 | 5.5e-08 | ok |
| h9-19:case-05:0 | all_causes | 8 | 8 | 0 | 1 nodes, 1 families | 24 | 0.18 | 0.23 | 1 | 1.5e-09 | ok |
| h9-19:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 32 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-19:case-05:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 8.5e-09 | ok |
| h9-19:case-05:3 | hidden_cause, with evidence | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-19:case-05:4 | descendant | 48 | 48 | 0 | 1 nodes, 1 families | 114 | 0.18 | 0.20 | 1 | 5.0e-08 | ok |
| h9-19:case-06:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.17 | 0.22 | 1 | 2.7e-08 | ok |
| h9-19:case-06:1 | hidden_cause, no other evidence | 12 | 12 | 0 | 1 nodes, 1 families | 66 | 0.17 | 0.20 | 1 | 1.3e-08 | ok |
| h9-19:case-06:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 8.5e-09 | ok |
| h9-19:case-06:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 32 | 0.18 | 0.21 | 1 | 4.8e-08 | ok |
| h9-19:case-06:4 | descendant | 12 | 12 | 0 | 1 nodes, 1 families | 50 | 0.18 | 0.23 | 1 | 1.4e-08 | ok |
| h9-19:case-07:0 | all_causes | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.17 | 0.22 | 1 | 5.1e-08 | ok |
| h9-19:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 3.6e-08 | ok |
| h9-19:case-07:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.23 | 1 | 8.5e-09 | ok |
| h9-19:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 1 nodes, 1 families | 32 | 0.17 | 0.20 | 1 | 4.8e-08 | ok |
| h9-19:case-07:4 | descendant | 1,536 | 1,536 | 0 | 1 nodes, 1 families | 1,632 | 0.17 | 0.24 | 1 | 1.7e-08 | ok |
| h9-19:case-08:0 | all_causes | 768 | 768 | 0 | 1 nodes, 1 families | 858 | 0.18 | 0.24 | 1 | 5.3e-08 | ok |
| h9-19:case-08:1 | hidden_cause, no other evidence | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.17 | 0.20 | 1 | 2.3e-08 | ok |
| h9-19:case-08:2 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 8.5e-09 | ok |
| h9-19:case-08:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-19:case-08:4 | descendant | 24 | 24 | 0 | 1 nodes, 1 families | 84 | 0.18 | 0.20 | 1 | 5.1e-08 | ok |
| h9-19:case-09:0 | all_causes | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.20 | 1 | 0.0e+00 | ok |
| h9-19:case-09:1 | hidden_cause, no other evidence | 6 | 6 | 0 | 0 nodes, 0 families | 6 | 0.17 | 0.21 | 1 | 8.5e-09 | ok |
| h9-19:case-09:2 | hidden_cause, with evidence | 24 | 24 | 0 | 1 nodes, 1 families | 74 | 0.17 | 0.21 | 1 | 6.4e-08 | ok |
| h9-19:case-09:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 3.6e-08 | ok |
| h9-19:case-09:4 | descendant | 384 | 384 | 0 | 1 nodes, 1 families | 468 | 0.17 | 0.21 | 1 | 7.3e-08 | ok |
| h9-20:case-00:0 | all_causes | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.17 | 0.20 | 1 | 8.5e-08 | ok |
| h9-20:case-00:1 | hidden_cause, with evidence | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.17 | 0.20 | 1 | 9.3e-08 | ok |
| h9-20:case-00:2 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.21 | 1 | 9.3e-08 | ok |
| h9-20:case-00:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.21 | 1 | 3.4e-08 | ok |
| h9-20:case-00:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.21 | 1 | 3.1e-08 | ok |
| h9-20:case-01:0 | all_causes | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.24 | 1 | 2.6e-08 | ok |
| h9-20:case-01:1 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.21 | 1 | 9.3e-08 | ok |
| h9-20:case-01:2 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.25 | 1 | 2.6e-08 | ok |
| h9-20:case-01:3 | hidden_cause, no other evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 2.6e-08 | ok |
| h9-20:case-01:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.25 | 1 | 2.5e-08 | ok |
| h9-20:case-02:0 | all_causes | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-20:case-02:1 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-20:case-02:2 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.22 | 1 | 3.4e-08 | ok |
| h9-20:case-02:3 | hidden_cause, with evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-20:case-02:4 | descendant | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.23 | 1 | 5.0e-08 | ok |
| h9-20:case-03:0 | all_causes | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-20:case-03:1 | hidden_cause, with evidence | 131,072 | 131,072 | 0 | 0 nodes, 0 families | 131,076 | 1.14 | 1.18 | 1 | 2.6e-08 | ok |
| h9-20:case-03:2 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.25 | 1 | 3.4e-08 | ok |
| h9-20:case-03:3 | hidden_cause, no other evidence | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 9.3e-08 | ok |
| h9-20:case-03:4 | descendant | 32 | 32 | 0 | 0 nodes, 0 families | 36 | 0.18 | 0.21 | 1 | 2.8e-08 | ok |
| h9-20:case-04:0 | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.31 | 1 | 3.4e-08 | ok |
| h9-20:case-04:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-20:case-04:2 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.28 | 1 | 3.4e-08 | ok |
| h9-20:case-04:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.23 | 1 | 1.0e-07 | ok |
| h9-20:case-04:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.23 | 1 | 4.7e-08 | ok |
| h9-20:case-05:0 | all_causes | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-20:case-05:1 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.24 | 1 | 2.6e-08 | ok |
| h9-20:case-05:2 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-20:case-05:3 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.20 | 1 | 4.1e-08 | ok |
| h9-20:case-05:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.24 | 1 | 2.5e-08 | ok |
| h9-20:case-06:0 | all_causes | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.34 | 1 | 3.4e-08 | ok |
| h9-20:case-06:1 | hidden_cause, no other evidence | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.17 | 0.21 | 1 | 1.0e-07 | ok |
| h9-20:case-06:2 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.24 | 1 | 8.9e-08 | ok |
| h9-20:case-06:3 | hidden_cause, with evidence | 2,048 | 2,048 | 0 | 0 nodes, 0 families | 2,052 | 0.17 | 0.23 | 1 | 2.6e-08 | ok |
| h9-20:case-06:4 | descendant | 512 | 512 | 0 | 0 nodes, 0 families | 516 | 0.17 | 0.21 | 1 | 3.4e-08 | ok |
| h9-20:case-07:0 | all_causes | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-20:case-07:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 6.4e-08 | ok |
| h9-20:case-07:2 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.24 | 1 | 2.6e-08 | ok |
| h9-20:case-07:3 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-20:case-07:4 | descendant | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 6.4e-08 | ok |
| h9-20:case-08:0 | all_causes | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.24 | 1 | 2.6e-08 | ok |
| h9-20:case-08:1 | hidden_cause, with evidence | 128 | 128 | 0 | 0 nodes, 0 families | 132 | 0.17 | 0.20 | 1 | 3.4e-08 | ok |
| h9-20:case-08:2 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.23 | 1 | 3.4e-08 | ok |
| h9-20:case-08:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.25 | 1 | 3.4e-08 | ok |
| h9-20:case-08:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.24 | 1 | 2.5e-08 | ok |
| h9-20:case-09:0 | all_causes | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.24 | 1 | 2.6e-08 | ok |
| h9-20:case-09:1 | hidden_cause, with evidence | 32,768 | 32,768 | 0 | 0 nodes, 0 families | 32,772 | 0.17 | 0.23 | 1 | 7.8e-08 | ok |
| h9-20:case-09:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 12 | 0.17 | 0.20 | 1 | 6.4e-08 | ok |
| h9-20:case-09:3 | hidden_cause, with evidence | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.18 | 0.25 | 1 | 2.6e-08 | ok |
| h9-20:case-09:4 | descendant | 8,192 | 8,192 | 0 | 0 nodes, 0 families | 8,196 | 0.17 | 0.24 | 1 | 1.6e-08 | ok |
| h9-21:case-00:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.25 | 1 | 1.0e-08 | ok |
| h9-21:case-00:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-21:case-00:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.23 | 1 | 2.9e-08 | ok |
| h9-21:case-00:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.22 | 1 | 1.9e-08 | ok |
| h9-21:case-00:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 1.1e-08 | ok |
| h9-21:case-01:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-21:case-01:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 2.9e-08 | ok |
| h9-21:case-01:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-01:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-21:case-01:4 | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.22 | 1 | 2.9e-08 | ok |
| h9-21:case-02:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.0e-08 | ok |
| h9-21:case-02:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 7.9e-09 | ok |
| h9-21:case-02:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 7.9e-09 | ok |
| h9-21:case-02:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.23 | 1 | 2.9e-08 | ok |
| h9-21:case-02:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-21:case-03:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.27 | 1 | 7.2e-09 | ok |
| h9-21:case-03:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-03:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-03:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-03:4 | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.22 | 1 | 3.8e-08 | ok |
| h9-21:case-04:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 7.2e-09 | ok |
| h9-21:case-04:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 7.9e-09 | ok |
| h9-21:case-04:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.22 | 1 | 2.9e-08 | ok |
| h9-21:case-04:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-21:case-04:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 8.2e-10 | ok |
| h9-21:case-05:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 1.3e-08 | ok |
| h9-21:case-05:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-21:case-05:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-05:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-21:case-05:4 | descendant | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 2.7e-08 | ok |
| h9-21:case-06:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.0e-08 | ok |
| h9-21:case-06:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-06:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-06:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 7.9e-09 | ok |
| h9-21:case-06:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.21 | 1 | 1.1e-08 | ok |
| h9-21:case-07:0 | all_causes | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.9e-08 | ok |
| h9-21:case-07:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 2.9e-08 | ok |
| h9-21:case-07:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.22 | 1 | 2.9e-08 | ok |
| h9-21:case-07:3 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.22 | 1 | 2.9e-08 | ok |
| h9-21:case-07:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-21:case-08:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.23 | 1 | 3.0e-08 | ok |
| h9-21:case-08:1 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.25 | 1 | 7.9e-09 | ok |
| h9-21:case-08:2 | hidden_cause, no other evidence | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 7.9e-09 | ok |
| h9-21:case-08:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 2.9e-08 | ok |
| h9-21:case-08:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.20 | 1 | 1.1e-08 | ok |
| h9-21:case-09:0 | all_causes | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.17 | 0.24 | 1 | 0.0e+00 | ok |
| h9-21:case-09:1 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 1.9e-08 | ok |
| h9-21:case-09:2 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.18 | 0.21 | 1 | 1.9e-08 | ok |
| h9-21:case-09:3 | hidden_cause, no other evidence | 16 | 16 | 0 | 0 nodes, 0 families | 16 | 0.17 | 0.20 | 1 | 2.9e-08 | ok |
| h9-21:case-09:4 | descendant | 8 | 8 | 0 | 0 nodes, 0 families | 8 | 0.18 | 0.20 | 1 | 1.1e-08 | ok |

**1000 queries; 1000 ok; 0 R23 rows.**

## Engine used

- core: `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/core/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest 7470ce6908f8a8a56c3d875477024b9dabbbbb138296600d3efe1038e4257b25); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/mebn/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest e9ba35801f62ca2bb2660bcd8185c98e979f1e11d228e06283580bdb50d4461c); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/learning/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest 2c0cca569c66b25ba7e740f5a6a4e479e9467125a3d2c3d72e534cb89af36c73)
- largest number of states of any attribute in the worlds: 4 (h9-01:A0); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

## References left out, per training world (plan 2.3)

| theory | relation rows checked in the training world | references left out | all worlds (training and cases): rows checked | left out |
|---|---|---|---|---|
| h9-01 | 104 | 0 | 1,144 | 0 |
| h9-02 | 64 | 0 | 704 | 0 |
| h9-03 | 88 | 0 | 968 | 0 |
| h9-04 | 104 | 0 | 1,144 | 0 |
| h9-05 | 72 | 0 | 792 | 0 |
| h9-06 | 120 | 0 | 1,320 | 0 |
| h9-08 | 72 | 0 | 792 | 0 |
| h9-09 | 120 | 0 | 1,320 | 0 |
| h9-10 | 88 | 0 | 968 | 0 |
| h9-11 | 88 | 0 | 968 | 0 |
| h9-12 | 104 | 0 | 1,144 | 0 |
| h9-13 | 88 | 0 | 968 | 0 |
| h9-14 | 96 | 0 | 1,056 | 0 |
| h9-15 | 104 | 0 | 1,144 | 0 |
| h9-16 | 120 | 0 | 1,320 | 0 |
| h9-17 | 64 | 0 | 704 | 0 |
| h9-18 | 88 | 0 | 968 | 0 |
| h9-19 | 72 | 0 | 792 | 0 |
| h9-20 | 88 | 0 | 968 | 0 |
| h9-21 | 88 | 0 | 968 | 0 |
