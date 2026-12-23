# H9 size cap of the case rule

L = 530,000 cells of the largest clique, triangulated before inference. Maximum attempts per kind in a case: 20.

Each query is sized in both forms (R45): the direct form, which H9 judges, and the hub form, reported beside it. A query is redrawn when **either** form's largest clique is above L, so every kept query has both forms within L.

1003 queries sized, 1000 kept in 200 cases; **3 redrawn (0.30%)**.

| kind of evidence | redrawn |
|---|---|
| all_causes | 0 |
| hidden_cause | 2 |
| descendant | 1 |

| over L | redrawn |
|---|---|
| the direct form only (the hub form within L) | 3 |
| the hub form only (the direct form within L) | 0 |
| both forms | 0 |

## Redrawn queries (each one's largest clique, both forms)

| theory | case | kind | query | largest clique, larger form (cells) | direct form | hub form | over L |
|---|---|---|---|---|---|---|---|
| h9-3851096065 | 1 | descendant | A14(T3x15) | 1,048,576 | 1,048,576 | 2,304 | direct |
| h9-3851096065 | 2 | hidden_cause | A1(T0x1) | 67,108,864 | 67,108,864 | 2,304 | direct |
| h9-3851096065 | 2 | hidden_cause | A1(T0x1) | 67,108,864 | 67,108,864 | 2,304 | direct |

## Not drawn

None: every query was drawn within the cap.

## Engine used

- core: `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/core/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest 3da446e65476738306cbbc6d2c3f67e2baf4f04e8801c71630f5c662087d5b87); has #2091's tolerance (#2124): True; has #2109's minimum-fill triangulation (#2116): True
- triangulation restarts (#2151): True; constants of the core: restarts 150, patience 40, safety_net_millis 300,000, restart_seed 2,109, restart_threshold_cells 1,048,576
- MEBN plug-in: `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/mebn/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest 6be0104fe9d0f8cf5c6c7fbc803cf5dee480b0105bd0281d049ad83255d90bb9); has #2093: True
- learning module (harness): `~/Developer/unbbayes/git/wt-p6-1fcf1f5ee/target/run-1fcf1f5ee/learning/` (1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb, classes digest d78c54f0dfd97b8361c79379989a994709d4070e5e0427dc913a7e3aa1b0650e)
- largest number of states of any attribute in the worlds: - (-); the run refuses above 10 (R29, #2182)
- d-separation pruner: **bayes-ball**; an L measured on one setting never caps a run on another (#2069)
- Java: 21.0.13.1

