# Hub form vs direct form (R28)

1000 queries; **1000 compared** (both forms answered): worst hub vs direct 8.940696716308594e-07, worst hub vs learner 7.679232090218591e-07, worst direct vs learner 2.6514292039703236e-07. Past the bar of 1e-06: none.

## Differs from the learner's posterior (0)

none

## R33 acceptance failures: the direct form answered and the hub form did not fit (0)

none

## Unchecked against the direct form: the direct form did not fit, or neither did (0; 0 of them have the hub form within the bar of the learner)

none

## Not built (R34): a form threw, which is not a size question (0)

none

## Engine used

- core: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/core/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest b6ed8b298dddba159bb95c09dc88c31989f96e812f39c9bdd202e856cb57295e); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/mebn/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest d837deabe95f45d63c8a1fd725e6b3dd755aba1453288fdc5d09e311c8b60734); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-dev/target/dev-7996f19cc/learning/` (7996f19cc69a65d0c58495fe83a147124f06e0f6, classes digest 5ba9fe8abf735b0c63ed154dfd2a31f8c7867d0797fcc7bd07b7027dff78b91f)
- largest number of states of any attribute in the worlds: 4 (h9-01:A0); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

