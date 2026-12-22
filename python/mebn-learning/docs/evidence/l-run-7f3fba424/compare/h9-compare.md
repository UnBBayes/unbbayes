# Hub form vs direct form (R28)

**The direct form is judged** (R45): it is the form H9's verdict is computed on. Direct form within the bar of the learner: 1000; past the bar: none; no answer: none. The hub form, hub vs direct and R33 below are secondary: a hub form past the bar or that does not fit is a secondary finding, not a refutation.

1000 queries; **1000 compared** (both forms answered): worst hub vs direct 8.940696716308594e-07, worst hub vs learner 7.679232090218591e-07, worst direct vs learner 2.6514292039703236e-07. Past the bar of 1e-06: none.

## Differs from the learner's posterior (0)

none

## R33, secondary (R45): the direct form answered and the hub form did not fit (0)

none

## Unchecked against the direct form: the direct form did not fit, or neither did (0; 0 of them have the hub form within the bar of the learner)

none

## Not built (R34): a form threw, which is not a size question (0)

none

## Double-precision record, hub form (R43)

The same posterior summed out in double precision on the engine's own junction tree (`DoublePass`, no change to the core), a record beside the float32 posterior, never a replacement: the bar is judged on the float32 one.

- queries with a float32 posterior: 1000; with a double one: 1000
- worst double-vs-learner difference: 3.4845625773716193e-08
- float32 above the bar and double within it (own row): 0
- float32 above the bar and double above it: 0
- not computed (null, with the reason; null never excuses a miss): 0

## Double-precision record, direct form (R43)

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

