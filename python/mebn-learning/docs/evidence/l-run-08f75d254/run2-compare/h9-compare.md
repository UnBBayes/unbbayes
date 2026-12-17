# Hub form vs direct form (R28)

1000 queries; **1000 compared** (both forms answered): worst hub vs direct 3.5762786865234375e-07, worst hub vs learner 4.172325134277344e-07, worst direct vs learner 1.8784494104640004e-07. Past the bar of 1e-06: none.

## Differs from the learner's posterior (0)

none

## R33 acceptance failures: the direct form answered and the hub form did not fit (0)

none

## Unchecked against the direct form: the direct form did not fit, or neither did (0; 0 of them have the hub form within the bar of the learner)

none

## Not built (R34): a form threw, which is not a size question (0)

none

## Engine used

- core: `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/core/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest 7470ce6908f8a8a56c3d875477024b9dabbbbb138296600d3efe1038e4257b25); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/mebn/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest e9ba35801f62ca2bb2660bcd8185c98e979f1e11d228e06283580bdb50d4461c); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-r28/target/l-08f75d254/learning/` (08f75d254c21929e69d1b206a6a07b31fd06728f, classes digest 2c0cca569c66b25ba7e740f5a6a4e479e9467125a3d2c3d72e534cb89af36c73)
- largest number of states of any attribute in the worlds: 4 (h9-01:A0); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

