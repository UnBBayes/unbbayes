# Experiment 5 results

True parameters: P(L)=0.2, P(O=1|L=0,1)=(0.15, 0.6), P(D=1|L=0,1)=(0.1, 0.5).

## Part A: identifiability by replication (n = 100,000 entities, 6 random restarts of EM)

Error = |pi - true| + |a0 - true| + |a1 - true| of the best solution; spread = range of the estimated a1 over
restarts that reach the same likelihood (a large spread means the data cannot tell the solutions apart).

| direct child D observed | instance children K | error | spread of a1 across equally good solutions |
|---|---|---|---|
| no | 1 | 0.595 | 0.363 |
| no | 2 | 0.494 | 0.330 |
| no | 3 | 0.017 | 0.000 |
| no | 5 | 0.007 | 0.000 |
| yes | 1 | 0.442 | 0.266 |
| yes | 2 | 0.018 | 0.000 |
| yes | 3 | 0.009 | 0.000 |
| yes | 5 | 0.004 | 0.000 |

## Part B: anchors and elicited magnitudes (K varies from 1 to 6 per entity, D observed)

AUROC of P(L=1 | data) against the hidden truth; parameter error = sum of absolute errors of the five parameters;
'flipped' = share of runs where the learned state 1 is the wrong one.

| entities n | arm | AUROC | parameter error | flipped |
|---|---|---|---|---|
| 30 | EM, random start | 0.511 | 1.523 | 0.47 |
| 30 | EM, order anchor | 0.898 | 0.714 | 0.01 |
| 30 | MAP-EM, elicited prior (good) | 0.923 | 0.309 | 0.00 |
| 30 | MAP-EM, elicited prior (wrong) | 0.919 | 0.840 | 0.00 |
| 100 | EM, random start | 0.531 | 1.308 | 0.47 |
| 100 | EM, order anchor | 0.919 | 0.434 | 0.00 |
| 100 | MAP-EM, elicited prior (good) | 0.923 | 0.240 | 0.00 |
| 100 | MAP-EM, elicited prior (wrong) | 0.921 | 0.574 | 0.00 |
| 300 | EM, random start | 0.482 | 1.318 | 0.53 |
| 300 | EM, order anchor | 0.926 | 0.232 | 0.00 |
| 300 | MAP-EM, elicited prior (good) | 0.923 | 0.182 | 0.00 |
| 300 | MAP-EM, elicited prior (wrong) | 0.922 | 0.306 | 0.00 |
| 1000 | EM, random start | 0.458 | 1.315 | 0.55 |
| 1000 | EM, order anchor | 0.923 | 0.121 | 0.00 |
| 1000 | MAP-EM, elicited prior (good) | 0.925 | 0.115 | 0.00 |
| 1000 | MAP-EM, elicited prior (wrong) | 0.925 | 0.137 | 0.00 |
| 3000 | EM, random start | 0.568 | 1.009 | 0.42 |
| 3000 | EM, order anchor | 0.924 | 0.069 | 0.00 |
| 3000 | MAP-EM, elicited prior (good) | 0.926 | 0.064 | 0.00 |
| 3000 | MAP-EM, elicited prior (wrong) | 0.925 | 0.070 | 0.00 |
| 10000 | EM, random start | 0.479 | 1.226 | 0.53 |
| 10000 | EM, order anchor | 0.924 | 0.036 | 0.00 |
| 10000 | MAP-EM, elicited prior (good) | 0.925 | 0.038 | 0.00 |
| 10000 | MAP-EM, elicited prior (wrong) | 0.925 | 0.041 | 0.00 |

## Part C: does the latent attribute earn its place (BIC)?

| data generated with a latent attribute | entities n | share of runs where BIC chose the latent model |
|---|---|---|
| yes | 30 | 0.28 |
| yes | 100 | 0.84 |
| yes | 300 | 1.00 |
| yes | 1000 | 1.00 |
| yes | 3000 | 1.00 |
| no | 30 | 0.01 |
| no | 100 | 0.00 |
| no | 300 | 0.00 |
| no | 1000 | 0.00 |
| no | 3000 | 0.00 |
