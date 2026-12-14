# Experiment 6 results

Training fan-in 3 (entities s/3s/9s). Test skeletons: 150 root entities, fan-in 1, 3, 6, 12 per relation.
Excess log-loss per child grounding in nats (mean over families, 95% bootstrap interval over families).

## Part A: mechanism inside the model class

### families with a to-many parent

| training entities | families | model | fan-in 1 | fan-in 3 | fan-in 6 | fan-in 12 |
|---|---|---|---|---|---|---|
| 50/150/450 | 300 | REL | 0.1592 [0.1388, 0.1826] | 0.0521 [0.0452, 0.0601] | 0.0375 [0.0307, 0.0457] | 0.0370 [0.0300, 0.0458] |
| 50/150/450 | 300 | ORACLE | 0.0880 [0.0729, 0.1061] | 0.0299 [0.0251, 0.0353] | 0.0204 [0.0170, 0.0240] | 0.0212 [0.0172, 0.0259] |
| 50/150/450 | 300 | ONE | 0.2440 [0.2205, 0.2701] | 0.1122 [0.1020, 0.1230] | 0.0925 [0.0812, 0.1051] | 0.0961 [0.0825, 0.1107] |
| 200/600/1800 | 300 | REL | 0.0753 [0.0608, 0.0910] | 0.0131 [0.0106, 0.0158] | 0.0088 [0.0063, 0.0116] | 0.0098 [0.0069, 0.0132] |
| 200/600/1800 | 300 | ORACLE | 0.0473 [0.0364, 0.0582] | 0.0077 [0.0062, 0.0096] | 0.0054 [0.0041, 0.0069] | 0.0059 [0.0041, 0.0084] |
| 200/600/1800 | 300 | ONE | 0.1844 [0.1641, 0.2058] | 0.0868 [0.0781, 0.0953] | 0.0726 [0.0631, 0.0830] | 0.0818 [0.0702, 0.0946] |

### families with to-one parents only

| training entities | families | model | fan-in 1 | fan-in 3 | fan-in 6 | fan-in 12 |
|---|---|---|---|---|---|---|
| 50/150/450 | 120 | REL | 0.0213 [0.0146, 0.0296] | 0.0160 [0.0110, 0.0220] | 0.0173 [0.0118, 0.0237] | 0.0167 [0.0120, 0.0229] |
| 50/150/450 | 120 | ORACLE | 0.0144 [0.0095, 0.0201] | 0.0113 [0.0080, 0.0150] | 0.0118 [0.0086, 0.0156] | 0.0119 [0.0086, 0.0153] |
| 50/150/450 | 120 | ONE | 0.0258 [0.0174, 0.0353] | 0.0188 [0.0133, 0.0252] | 0.0199 [0.0139, 0.0264] | 0.0195 [0.0139, 0.0257] |
| 200/600/1800 | 120 | REL | 0.0033 [0.0020, 0.0047] | 0.0036 [0.0022, 0.0054] | 0.0031 [0.0019, 0.0046] | 0.0029 [0.0020, 0.0039] |
| 200/600/1800 | 120 | ORACLE | 0.0033 [0.0019, 0.0048] | 0.0033 [0.0021, 0.0047] | 0.0030 [0.0020, 0.0044] | 0.0027 [0.0019, 0.0037] |
| 200/600/1800 | 120 | ONE | 0.0045 [0.0027, 0.0067] | 0.0040 [0.0026, 0.0060] | 0.0037 [0.0023, 0.0055] | 0.0030 [0.0020, 0.0041] |

Paired difference ONE minus REL at each fan-in (families with a to-many parent; positive = REL better):

| training entities | fan-in 1 | fan-in 3 | fan-in 6 | fan-in 12 |
|---|---|---|---|---|
| 50/150/450 | +0.0848 [+0.0598, +0.1084] | +0.0601 [+0.0483, +0.0722] | +0.0551 [+0.0422, +0.0686] | +0.0592 [+0.0447, +0.0745] |
| 200/600/1800 | +0.1091 [+0.0915, +0.1291] | +0.0737 [+0.0650, +0.0828] | +0.0638 [+0.0541, +0.0735] | +0.0720 [+0.0603, +0.0850] |

REL's excess loss by the aggregators of the planted family, and when the chosen structure is exactly right:

| training entities | aggregators | families | structure exactly right | fan-in 1 | fan-in 3 | fan-in 12 | fan-in 1, right structures only | fan-in 12, right structures only |
|---|---|---|---|---|---|---|---|---|
| 50/150/450 | ANY only | 125 | 0.42 | 0.1345 | 0.0371 | 0.0237 | 0.0358 | 0.0090 |
| 50/150/450 | MODE only | 55 | 0.36 | 0.2380 | 0.0685 | 0.0476 | 0.0744 | 0.0184 |
| 50/150/450 | VALUE only | 120 | 0.82 | 0.0213 | 0.0160 | 0.0167 | 0.0111 | 0.0096 |
| 200/600/1800 | ANY only | 125 | 0.70 | 0.0633 | 0.0119 | 0.0082 | 0.0155 | 0.0027 |
| 200/600/1800 | MODE only | 55 | 0.64 | 0.0969 | 0.0110 | 0.0057 | 0.0464 | 0.0023 |
| 200/600/1800 | VALUE only | 120 | 0.98 | 0.0033 | 0.0036 | 0.0029 | 0.0031 | 0.0026 |

## Part B: a noisy-or over the count, outside the vocabulary

| training entities | runs | model | fan-in 1 | fan-in 3 | fan-in 6 | fan-in 12 |
|---|---|---|---|---|---|---|
| 50/150/450 | 223 | REL (ANY or MODE table) | 0.2290 [0.1895, 0.2736] | 0.0896 [0.0813, 0.0986] | 0.1786 [0.1602, 0.1979] | 0.3739 [0.3373, 0.4123] |
| 50/150/450 | 223 | COUNT4 table | 0.0921 [0.0748, 0.1115] | 0.0639 [0.0559, 0.0726] | 0.1181 [0.1034, 0.1337] | 0.2292 [0.1932, 0.2679] |
| 50/150/450 | 223 | NOISYOR, fitted | 0.0498 [0.0419, 0.0588] | 0.0279 [0.0212, 0.0376] | 0.0272 [0.0193, 0.0381] | 0.0370 [0.0201, 0.0594] |
| 200/600/1800 | 223 | REL (ANY or MODE table) | 0.1168 [0.0880, 0.1489] | 0.0477 [0.0432, 0.0521] | 0.1334 [0.1193, 0.1481] | 0.3083 [0.2783, 0.3384] |
| 200/600/1800 | 223 | COUNT4 table | 0.0406 [0.0274, 0.0560] | 0.0210 [0.0177, 0.0245] | 0.0657 [0.0556, 0.0770] | 0.1556 [0.1353, 0.1781] |
| 200/600/1800 | 223 | NOISYOR, fitted | 0.0225 [0.0161, 0.0293] | 0.0061 [0.0041, 0.0083] | 0.0052 [0.0036, 0.0070] | 0.0035 [0.0022, 0.0050] |

Medians of the same quantities (the fitted noisy-or has a heavy tail when few training groundings have a zero count):

| training entities | model | fan-in 1 | fan-in 3 | fan-in 6 | fan-in 12 |
|---|---|---|---|---|---|
| 50/150/450 | REL (ANY or MODE table) | 0.0831 | 0.0743 | 0.1411 | 0.3026 |
| 50/150/450 | COUNT4 table | 0.0376 | 0.0486 | 0.0814 | 0.1495 |
| 50/150/450 | NOISYOR, fitted | 0.0216 | 0.0108 | 0.0091 | 0.0041 |
| 200/600/1800 | REL (ANY or MODE table) | 0.0271 | 0.0460 | 0.1098 | 0.2682 |
| 200/600/1800 | COUNT4 table | 0.0101 | 0.0119 | 0.0352 | 0.1150 |
| 200/600/1800 | NOISYOR, fitted | 0.0033 | 0.0017 | 0.0014 | 0.0003 |

| training entities | runs | share of test groundings with a count of 3 or more, at fan-in 1, 3, 6, 12 | learner picked ANY of the right state | picked MODE | picked nothing on the true slot | COUNT4 has the higher marginal likelihood |
|---|---|---|---|---|---|---|
| 50/150/450 | 223 | 0.02, 0.28, 0.55, 0.78 | 0.46 | 0.03 | 0.51 | 0.23 |
| 200/600/1800 | 223 | 0.02, 0.28, 0.55, 0.77 | 0.79 | 0.06 | 0.15 | 0.45 |

Would BIC choose the two-parameter noisy-or over the best table on the same slot (ANY, MODE or no parent)?

| training entities | runs | noisy-or has the higher BIC | by more than 3 |
|---|---|---|---|
| 50/150/450 | 223 | 0.84 | 0.48 |
| 200/600/1800 | 223 | 0.95 | 0.85 |

## The degree alarm

Log Bayes factor for adding "more related instances than the median" as a parent next to the chosen summaries.
Inside the model class the degree should add nothing (an alarm is a false alarm); under the count-sensitive
mechanism of Part B it should.

| training entities | case | families | alarm at log BF > 0 | alarm at log BF > 3 |
|---|---|---|---|---|
| 50/150/450 | Part A, every chosen structure with a to-many parent | 173 | 0.02 | 0.00 |
| 50/150/450 | Part A, exactly right structures only | 117 | 0.03 | 0.00 |
| 50/150/450 | Part B, every run | 223 | 0.14 | 0.03 |
| 50/150/450 | Part B, runs where ANY of the true slot was chosen | 103 | 0.10 | 0.02 |
| 200/600/1800 | Part A, every chosen structure with a to-many parent | 252 | 0.00 | 0.00 |
| 200/600/1800 | Part A, exactly right structures only | 214 | 0.00 | 0.00 |
| 200/600/1800 | Part B, every run | 223 | 0.22 | 0.09 |
| 200/600/1800 | Part B, runs where ANY of the true slot was chosen | 177 | 0.21 | 0.08 |
