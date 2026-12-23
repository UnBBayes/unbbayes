# Experiment 2 results

## Part A: the asymmetry of Bayes factors (simulation against Proposition 2)

A superfluous binary parent wrongly asserted with prior log-odds kappa. N* is the sample size at which it is
rejected half the time. Predicted: log N* = (2/d) kappa + constant.

| extra parameters d | prior log-odds kappa | N* simulated | N* predicted (closed form) |
|---|---|---|---|
| 1 | 1 | 10 | 5 |
| 1 | 2 | 40 | 34 |
| 1 | 3 | 255 | 248 |
| 1 | 4 | 1,882 | 1,834 |
| 1 | 5 | 13,950 | 13,555 |
| 1 | 6 | 100,988 | 100,157 |
| 2 | 2 | 15 | 3 |
| 2 | 4 | 35 | 22 |
| 2 | 6 | 177 | 163 |
| 2 | 8 | 1,239 | 1,204 |
| 2 | 10 | 9,064 | 8,893 |
| 2 | 12 | 65,519 | 65,714 |

Fitted slope of log N* against kappa, using the points with N* >= 100 (the asymptotic regime):

| d | fitted | predicted 2/d |
|---|---|---|
| 1 | 1.99 | 2.00 |
| 2 | 0.99 | 1.00 |

A true binary parent wrongly denied with prior log-odds -kappa. N* is the sample size at which it is accepted
half the time. Predicted: N* grows linearly in kappa with slope about 1/I (I = mutual information, nats).

| effect (difference in P(Y=1)) | I (nats) | kappa=0 | kappa=1 | kappa=2 | kappa=3 | kappa=4 | kappa=5 | kappa=6 | fitted slope of N* | predicted 1/I |
|---|---|---|---|---|---|---|---|---|---|---|
| 0.3 | 0.0462 | 51 | 78 | 103 | 129 | 150 | 175 | 196 | 24.1 | 21.6 |
| 0.15 | 0.0121 | 271 | 367 | 457 | 551 | 637 | 732 | 816 | 90.8 | 82.9 |

## Part B: simulated elicitation, six ways of using it

60 random theories per size. Slot F1 of the median-probability model (posterior inclusion > 0.5), micro-averaged.

### Elicitation regime: good (asserts a true parent with p=0.85, an indirect ancestor with p=0.05, anything else with p=0.05)

| entities (T0/T1/T2) | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym | learned trust, EB-asym (assert, deny) |
|---|---|---|---|---|---|---|---|
| 10/30/90 | 0.397 | 0.595 | 0.783 | 0.786 | 0.585 | 0.560 | 0.85, 0.88 |
| 20/60/180 | 0.507 | 0.660 | 0.811 | 0.805 | 0.652 | 0.626 | 0.87, 0.97 |
| 50/150/450 | 0.684 | 0.752 | 0.846 | 0.749 | 0.755 | 0.758 | 1.15, 1.04 |
| 100/300/900 | 0.798 | 0.838 | 0.888 | 0.813 | 0.849 | 0.851 | 1.58, 1.02 |
| 200/600/1800 | 0.878 | 0.892 | 0.920 | 0.793 | 0.908 | 0.910 | 1.76, 0.92 |
| 500/1500/4500 | 0.936 | 0.951 | 0.949 | 0.777 | 0.953 | 0.961 | 1.85, 0.77 |

### Elicitation regime: mediocre (asserts a true parent with p=0.6, an indirect ancestor with p=0.2, anything else with p=0.2)

| entities (T0/T1/T2) | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym | learned trust, EB-asym (assert, deny) |
|---|---|---|---|---|---|---|---|
| 10/30/90 | 0.397 | 0.505 | 0.498 | 0.417 | 0.466 | 0.458 | 0.41, 0.60 |
| 20/60/180 | 0.507 | 0.551 | 0.512 | 0.385 | 0.530 | 0.532 | 0.32, 0.55 |
| 50/150/450 | 0.684 | 0.709 | 0.647 | 0.422 | 0.698 | 0.692 | 0.44, 0.43 |
| 100/300/900 | 0.798 | 0.805 | 0.730 | 0.401 | 0.794 | 0.798 | 0.54, 0.37 |
| 200/600/1800 | 0.878 | 0.882 | 0.810 | 0.418 | 0.880 | 0.886 | 0.67, 0.30 |
| 500/1500/4500 | 0.936 | 0.946 | 0.884 | 0.419 | 0.943 | 0.945 | 0.79, 0.14 |

### Elicitation regime: indirect (asserts a true parent with p=0.85, an indirect ancestor with p=0.7, anything else with p=0.05)

| entities (T0/T1/T2) | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym | learned trust, EB-asym (assert, deny) |
|---|---|---|---|---|---|---|---|
| 10/30/90 | 0.397 | 0.574 | 0.686 | 0.611 | 0.498 | 0.477 | 0.53, 0.73 |
| 20/60/180 | 0.507 | 0.642 | 0.727 | 0.637 | 0.623 | 0.604 | 0.66, 0.90 |
| 50/150/450 | 0.684 | 0.754 | 0.803 | 0.630 | 0.746 | 0.729 | 0.81, 0.92 |
| 100/300/900 | 0.798 | 0.834 | 0.849 | 0.616 | 0.817 | 0.824 | 1.03, 0.92 |
| 200/600/1800 | 0.878 | 0.889 | 0.872 | 0.609 | 0.880 | 0.888 | 1.13, 0.77 |
| 500/1500/4500 | 0.936 | 0.948 | 0.926 | 0.596 | 0.951 | 0.953 | 1.25, 0.65 |

### Elicitation regime: uninformative (asserts a true parent with p=0.3, an indirect ancestor with p=0.3, anything else with p=0.3)

| entities (T0/T1/T2) | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym | learned trust, EB-asym (assert, deny) |
|---|---|---|---|---|---|---|---|
| 10/30/90 | 0.397 | 0.403 | 0.325 | 0.204 | 0.407 | 0.396 | 0.17, 0.37 |
| 20/60/180 | 0.507 | 0.504 | 0.370 | 0.191 | 0.507 | 0.502 | 0.11, 0.31 |
| 50/150/450 | 0.684 | 0.651 | 0.517 | 0.200 | 0.684 | 0.685 | 0.12, 0.18 |
| 100/300/900 | 0.798 | 0.784 | 0.640 | 0.186 | 0.798 | 0.798 | 0.17, 0.12 |
| 200/600/1800 | 0.878 | 0.864 | 0.741 | 0.184 | 0.878 | 0.879 | 0.16, 0.04 |
| 500/1500/4500 | 0.936 | 0.936 | 0.830 | 0.192 | 0.935 | 0.935 | 0.17, 0.04 |

### Elicitation regime: adversarial (asserts a true parent with p=0.1, an indirect ancestor with p=0.5, anything else with p=0.5)

| entities (T0/T1/T2) | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym | learned trust, EB-asym (assert, deny) |
|---|---|---|---|---|---|---|---|
| 10/30/90 | 0.397 | 0.325 | 0.154 | 0.047 | 0.399 | 0.397 | 0.01, 0.22 |
| 20/60/180 | 0.507 | 0.418 | 0.220 | 0.048 | 0.507 | 0.507 | 0.00, 0.16 |
| 50/150/450 | 0.684 | 0.623 | 0.379 | 0.048 | 0.684 | 0.682 | 0.00, 0.06 |
| 100/300/900 | 0.798 | 0.754 | 0.547 | 0.050 | 0.798 | 0.798 | 0.00, 0.02 |
| 200/600/1800 | 0.878 | 0.849 | 0.653 | 0.042 | 0.878 | 0.875 | 0.01, 0.00 |
| 500/1500/4500 | 0.936 | 0.925 | 0.779 | 0.057 | 0.936 | 0.936 | 0.00, 0.00 |

### The data-poor templates only (type T0, the smallest entity set)

| regime | entities in T0 | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym |
|---|---|---|---|---|---|---|---|
| good | 10 | 0.154 | 0.467 | 0.739 | 0.748 | 0.455 | 0.420 |
| good | 20 | 0.199 | 0.512 | 0.772 | 0.822 | 0.517 | 0.465 |
| good | 50 | 0.391 | 0.556 | 0.793 | 0.795 | 0.574 | 0.560 |
| good | 100 | 0.602 | 0.696 | 0.842 | 0.817 | 0.729 | 0.720 |
| mediocre | 10 | 0.154 | 0.299 | 0.395 | 0.360 | 0.227 | 0.236 |
| mediocre | 20 | 0.199 | 0.351 | 0.409 | 0.407 | 0.284 | 0.264 |
| mediocre | 50 | 0.391 | 0.444 | 0.478 | 0.445 | 0.419 | 0.412 |
| mediocre | 100 | 0.602 | 0.616 | 0.529 | 0.339 | 0.582 | 0.586 |
| indirect | 10 | 0.154 | 0.441 | 0.654 | 0.616 | 0.351 | 0.321 |
| indirect | 20 | 0.199 | 0.466 | 0.649 | 0.644 | 0.458 | 0.400 |
| indirect | 50 | 0.391 | 0.584 | 0.724 | 0.659 | 0.525 | 0.485 |
| indirect | 100 | 0.602 | 0.687 | 0.744 | 0.603 | 0.638 | 0.652 |
| uninformative | 10 | 0.154 | 0.197 | 0.252 | 0.219 | 0.174 | 0.159 |
| uninformative | 20 | 0.199 | 0.221 | 0.197 | 0.173 | 0.198 | 0.187 |
| uninformative | 50 | 0.391 | 0.362 | 0.272 | 0.218 | 0.391 | 0.391 |
| uninformative | 100 | 0.602 | 0.583 | 0.375 | 0.169 | 0.602 | 0.602 |
| adversarial | 10 | 0.154 | 0.103 | 0.062 | 0.053 | 0.164 | 0.154 |
| adversarial | 20 | 0.199 | 0.057 | 0.044 | 0.041 | 0.199 | 0.199 |
| adversarial | 50 | 0.391 | 0.304 | 0.134 | 0.052 | 0.391 | 0.391 |
| adversarial | 100 | 0.602 | 0.532 | 0.290 | 0.064 | 0.602 | 0.602 |

### Wrongly included indirect influences (ancestors that are not parents), per 100 families, regime 'indirect'

| entities | UNIF | FACE | FIX3 | HARD | EB-sym | EB-asym |
|---|---|---|---|---|---|---|
| 10/30/90 | 1.0 | 4.1 | 27.1 | 42.5 | 2.3 | 2.3 |
| 20/60/180 | 0.8 | 2.5 | 19.7 | 37.2 | 2.3 | 3.0 |
| 50/150/450 | 0.3 | 0.5 | 15.2 | 37.7 | 0.8 | 0.5 |
| 100/300/900 | 0.5 | 1.5 | 10.4 | 39.2 | 2.5 | 2.0 |
| 200/600/1800 | 0.3 | 0.8 | 9.1 | 38.0 | 1.0 | 1.3 |
| 500/1500/4500 | 0.0 | 0.3 | 7.1 | 43.0 | 0.3 | 0.5 |
