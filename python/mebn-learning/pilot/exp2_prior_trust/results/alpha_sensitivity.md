# Experiment 2, supplement: equivalent sample size and the keep-probability curve

## 1. Override sample size N* against the equivalent sample size alpha

| alpha | constant c | kappa | N* simulated | N* predicted | ratio |
|---|---|---|---|---|---|
| 0.1 | -2.685 | 5 | 171 | 162 | 1.06 |
| 0.1 | -2.685 | 6 | 1,228 | 1,195 | 1.03 |
| 0.1 | -2.685 | 7 | 8,946 | 8,828 | 1.01 |
| 0.1 | -2.685 | 8 | 66,415 | 65,232 | 1.02 |
| 1 | -0.470 | 3 | 254 | 248 | 1.02 |
| 1 | -0.470 | 4 | 1,889 | 1,834 | 1.03 |
| 1 | -0.470 | 5 | 13,966 | 13,555 | 1.03 |
| 1 | -0.470 | 6 | 101,253 | 100,157 | 1.01 |
| 10 | +1.164 | 2 | 892 | 883 | 1.01 |
| 10 | +1.164 | 3 | 6,687 | 6,523 | 1.03 |
| 10 | +1.164 | 4 | 48,460 | 48,198 | 1.01 |
| 10 | +1.164 | 5 | 359,333 | 356,136 | 1.01 |

The same statement strength is overridden after very different amounts of data depending on alpha: the constant moves N* by a factor exp(2 (c' - c)).

## 2. Probability that a superfluous parent asserted with kappa = 3 is kept (alpha = 1)

| N | simulated | chi-square tail | closed-form approximation |
|---|---|---|---|
| 256 | 0.4953 | 0.4859 | 0.8981 |
| 1,024 | 0.1705 | 0.1713 | 0.2287 |
| 4,096 | 0.0729 | 0.0711 | 0.0867 |
| 16,384 | 0.0307 | 0.0312 | 0.0363 |
| 65,536 | 0.0143 | 0.0141 | 0.0159 |
| 262,144 | 0.0065 | 0.0065 | 0.0072 |
| 1,048,576 | 0.0029 | 0.0030 | 0.0033 |

The keep-probability falls a little faster than N^(-1/2): 64 times more data divide it by 11 to 12. The closed-form approximation is an upper bound that is loose near N* and within 10 to 20 percent beyond 16,000.
