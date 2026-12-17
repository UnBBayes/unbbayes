# H9 size cap of the case rule

L = 130,000 cells of the largest clique, triangulated before inference. Maximum attempts per kind in a case: 20.

1000 queries sized, 1000 kept in 200 cases; **0 redrawn (0.00%)**.

| kind of evidence | redrawn |
|---|---|
| all_causes | 0 |
| hidden_cause | 0 |
| descendant | 0 |

## Redrawn queries (each one's largest clique)

None.

## Not drawn

None: every query was drawn within the cap.

## Engine used

- core: `~/Developer/unbbayes/git/wt-conf/target/conf-1a8f0e533/core/` (1a8f0e533ea72580aaa91bc60870eb91b6fd5793, classes digest 7470ce6908f8a8a56c3d875477024b9dabbbbb138296600d3efe1038e4257b25); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-conf/target/conf-1a8f0e533/mebn/` (1a8f0e533ea72580aaa91bc60870eb91b6fd5793, classes digest e9ba35801f62ca2bb2660bcd8185c98e979f1e11d228e06283580bdb50d4461c); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-conf/target/conf-1a8f0e533/learning/` (1a8f0e533ea72580aaa91bc60870eb91b6fd5793, classes digest 2c0cca569c66b25ba7e740f5a6a4e479e9467125a3d2c3d72e534cb89af36c73)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

