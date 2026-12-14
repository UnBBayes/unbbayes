# Experiment 4 results

Excess held-out log-loss over the true distribution (nats per grounding; 0 is perfect), mean of 12 runs.

## True local distribution: any

| training groundings n | TAB | TAB+ | NEURAL | best | TAB+ most often chose |
|---|---|---|---|---|---|
| 30 | 0.0962 | 0.0962 | 0.3475 | TAB | ANY(X1) |
| 100 | 0.0109 | 0.0109 | 0.1325 | TAB | ANY(X1) |
| 300 | 0.0023 | 0.0023 | 0.0323 | TAB | ANY(X1) |
| 1000 | 0.0005 | 0.0005 | 0.0055 | TAB | ANY(X1) |
| 3000 | 0.0005 | 0.0005 | 0.0024 | TAB | ANY(X1) |
| 10000 | 0.0001 | 0.0001 | 0.0012 | TAB | ANY(X1) |

## True local distribution: noisy-or

| training groundings n | TAB | TAB+ | NEURAL | best | TAB+ most often chose |
|---|---|---|---|---|---|
| 30 | 0.1127 | 0.1174 | 0.1509 | TAB | ANY(X1) |
| 100 | 0.0524 | 0.0613 | 0.0726 | TAB | ANY(X1) |
| 300 | 0.0306 | 0.0208 | 0.0213 | TAB+ | COUNT(X1) |
| 1000 | 0.0233 | 0.0026 | 0.0093 | TAB+ | COUNT(X1) |
| 3000 | 0.0204 | 0.0011 | 0.0023 | TAB+ | COUNT(X1) |
| 10000 | 0.0201 | 0.0007 | 0.0014 | TAB+ | COUNT(X1) |

## True local distribution: conjunction

| training groundings n | TAB | TAB+ | NEURAL | best | TAB+ most often chose |
|---|---|---|---|---|---|
| 30 | 0.2970 | 0.0841 | 0.4459 | TAB+ | ANY(X1 and X2) |
| 100 | 0.2246 | 0.0141 | 0.1515 | TAB+ | ANY(X1 and X2) |
| 300 | 0.1748 | 0.0020 | 0.0188 | TAB+ | ANY(X1 and X2) |
| 1000 | 0.1647 | 0.0007 | 0.0099 | TAB+ | ANY(X1 and X2) |
| 3000 | 0.1614 | 0.0004 | 0.0049 | TAB+ | ANY(X1 and X2) |
| 10000 | 0.1604 | 0.0000 | 0.0012 | TAB+ | ANY(X1 and X2) |

## True local distribution: majority

| training groundings n | TAB | TAB+ | NEURAL | best | TAB+ most often chose |
|---|---|---|---|---|---|
| 30 | 0.0704 | 0.1111 | 0.1672 | TAB | MODE(X1) |
| 100 | 0.0191 | 0.0191 | 0.1028 | TAB | MODE(X1) |
| 300 | 0.0027 | 0.0027 | 0.0724 | TAB | MODE(X1) |
| 1000 | 0.0009 | 0.0009 | 0.0226 | TAB | MODE(X1) |
| 3000 | 0.0004 | 0.0004 | 0.0142 | TAB | MODE(X1) |
| 10000 | 0.0001 | 0.0001 | 0.0030 | TAB | MODE(X1) |

