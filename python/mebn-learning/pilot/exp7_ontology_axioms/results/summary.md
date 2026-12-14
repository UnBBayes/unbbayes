# Experiment 7 — results

800 replicates per setting and size, half in each world. Entries are means with 95% half-widths.

## World "value": the child depends on the property A itself

**right parents, E counted as A**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.11 ± 0.03 | 0.38 ± 0.05 | 0.98 ± 0.01 |
| clean | `GIVEN` | 0.12 ± 0.03 | 0.38 ± 0.05 | 0.98 ± 0.01 |
| clean | `MINED` | 0.09 ± 0.03 | 0.24 ± 0.04 | 0.51 ± 0.05 |
| 2% wrong | `UNAWARE` | 0.09 ± 0.03 | 0.47 ± 0.05 | 0.98 ± 0.01 |
| 2% wrong | `GIVEN` | 0.09 ± 0.03 | 0.45 ± 0.05 | 0.98 ± 0.01 |
| 2% wrong | `MINED` | 0.08 ± 0.03 | 0.26 ± 0.04 | 0.48 ± 0.05 |
| 2% wrong, 30% of members unasserted | `UNAWARE` | 0.15 ± 0.04 | 0.53 ± 0.05 | 0.98 ± 0.01 |
| 2% wrong, 30% of members unasserted | `GIVEN` | 0.13 ± 0.03 | 0.44 ± 0.05 | 0.97 ± 0.02 |
| 2% wrong, 30% of members unasserted | `MINED` | 0.12 ± 0.03 | 0.32 ± 0.05 | 0.51 ± 0.05 |
| 2% wrong, 60% of members unasserted | `UNAWARE` | 0.13 ± 0.03 | 0.49 ± 0.05 | 0.98 ± 0.01 |
| 2% wrong, 60% of members unasserted | `GIVEN` | 0.11 ± 0.03 | 0.42 ± 0.05 | 0.98 ± 0.01 |
| 2% wrong, 60% of members unasserted | `MINED` | 0.10 ± 0.03 | 0.31 ± 0.05 | 0.49 ± 0.05 |

**right parents, named exactly**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.05 ± 0.02 | 0.20 ± 0.04 | 0.52 ± 0.05 |
| clean | `GIVEN` | 0.12 ± 0.03 | 0.38 ± 0.05 | 0.98 ± 0.01 |
| clean | `MINED` | 0.09 ± 0.03 | 0.24 ± 0.04 | 0.51 ± 0.05 |
| 2% wrong | `UNAWARE` | 0.06 ± 0.02 | 0.37 ± 0.05 | 0.92 ± 0.03 |
| 2% wrong | `GIVEN` | 0.09 ± 0.03 | 0.45 ± 0.05 | 0.98 ± 0.01 |
| 2% wrong | `MINED` | 0.08 ± 0.03 | 0.26 ± 0.04 | 0.48 ± 0.05 |

**excess log-loss (nats)**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.156 ± 0.008 | 0.060 ± 0.003 | 0.004 ± 0.000 |
| clean | `GIVEN` | 0.156 ± 0.008 | 0.060 ± 0.003 | 0.004 ± 0.000 |
| clean | `MINED` | 0.155 ± 0.008 | 0.064 ± 0.003 | 0.010 ± 0.001 |
| 2% wrong | `UNAWARE` | 0.163 ± 0.008 | 0.055 ± 0.003 | 0.005 ± 0.000 |
| 2% wrong | `GIVEN` | 0.161 ± 0.008 | 0.053 ± 0.003 | 0.004 ± 0.000 |
| 2% wrong | `MINED` | 0.161 ± 0.008 | 0.060 ± 0.003 | 0.011 ± 0.001 |
| 2% wrong, 30% of members unasserted | `UNAWARE` | 0.171 ± 0.009 | 0.057 ± 0.004 | 0.005 ± 0.000 |
| 2% wrong, 30% of members unasserted | `GIVEN` | 0.164 ± 0.009 | 0.058 ± 0.003 | 0.004 ± 0.000 |
| 2% wrong, 30% of members unasserted | `MINED` | 0.169 ± 0.009 | 0.062 ± 0.003 | 0.010 ± 0.001 |
| 2% wrong, 60% of members unasserted | `UNAWARE` | 0.161 ± 0.008 | 0.056 ± 0.004 | 0.004 ± 0.000 |
| 2% wrong, 60% of members unasserted | `GIVEN` | 0.156 ± 0.008 | 0.055 ± 0.003 | 0.004 ± 0.000 |
| 2% wrong, 60% of members unasserted | `MINED` | 0.157 ± 0.008 | 0.060 ± 0.004 | 0.010 ± 0.001 |

## World "class": the child depends on the class D

**chose the class, not the raw property**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.60 ± 0.05 | 0.95 ± 0.02 | 1.00 ± 0.00 |
| clean | `GIVEN` | 0.60 ± 0.05 | 0.95 ± 0.02 | 1.00 ± 0.00 |
| clean | `MINED` | 0.58 ± 0.05 | 0.95 ± 0.02 | 1.00 ± 0.00 |
| 2% wrong | `UNAWARE` | 0.50 ± 0.05 | 0.91 ± 0.03 | 0.79 ± 0.04 |
| 2% wrong | `GIVEN` | 0.61 ± 0.05 | 0.95 ± 0.02 | 1.00 ± 0.00 |
| 2% wrong | `MINED` | 0.54 ± 0.05 | 0.94 ± 0.02 | 1.00 ± 0.00 |
| 2% wrong, 30% of members unasserted | `UNAWARE` | 0.20 ± 0.04 | 0.26 ± 0.04 | 0.02 ± 0.01 |
| 2% wrong, 30% of members unasserted | `GIVEN` | 0.58 ± 0.05 | 0.96 ± 0.02 | 1.00 ± 0.00 |
| 2% wrong, 30% of members unasserted | `MINED` | 0.20 ± 0.04 | 0.27 ± 0.04 | 0.02 ± 0.01 |
| 2% wrong, 60% of members unasserted | `UNAWARE` | 0.12 ± 0.03 | 0.07 ± 0.03 | 0.00 ± 0.00 |
| 2% wrong, 60% of members unasserted | `GIVEN` | 0.61 ± 0.05 | 0.95 ± 0.02 | 1.00 ± 0.00 |
| 2% wrong, 60% of members unasserted | `MINED` | 0.11 ± 0.03 | 0.08 ± 0.03 | 0.00 ± 0.00 |

**right parents**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.30 ± 0.05 | 0.80 ± 0.04 | 0.98 ± 0.01 |
| clean | `GIVEN` | 0.31 ± 0.05 | 0.80 ± 0.04 | 0.98 ± 0.01 |
| clean | `MINED` | 0.25 ± 0.04 | 0.47 ± 0.05 | 0.48 ± 0.05 |
| 2% wrong | `UNAWARE` | 0.27 ± 0.04 | 0.75 ± 0.04 | 0.77 ± 0.04 |
| 2% wrong | `GIVEN` | 0.36 ± 0.05 | 0.80 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong | `MINED` | 0.24 ± 0.04 | 0.46 ± 0.05 | 0.50 ± 0.05 |
| 2% wrong, 30% of members unasserted | `UNAWARE` | 0.10 ± 0.03 | 0.16 ± 0.04 | 0.02 ± 0.01 |
| 2% wrong, 30% of members unasserted | `GIVEN` | 0.33 ± 0.05 | 0.77 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong, 30% of members unasserted | `MINED` | 0.10 ± 0.03 | 0.11 ± 0.03 | 0.01 ± 0.01 |
| 2% wrong, 60% of members unasserted | `UNAWARE` | 0.03 ± 0.02 | 0.04 ± 0.02 | 0.00 ± 0.00 |
| 2% wrong, 60% of members unasserted | `GIVEN` | 0.38 ± 0.05 | 0.77 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong, 60% of members unasserted | `MINED` | 0.02 ± 0.01 | 0.03 ± 0.02 | 0.00 ± 0.00 |

**excess log-loss (nats)**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.103 ± 0.008 | 0.016 ± 0.002 | 0.002 ± 0.000 |
| clean | `GIVEN` | 0.102 ± 0.008 | 0.016 ± 0.002 | 0.002 ± 0.000 |
| clean | `MINED` | 0.106 ± 0.008 | 0.022 ± 0.002 | 0.010 ± 0.001 |
| 2% wrong | `UNAWARE` | 0.124 ± 0.008 | 0.028 ± 0.002 | 0.010 ± 0.000 |
| 2% wrong | `GIVEN` | 0.104 ± 0.008 | 0.016 ± 0.002 | 0.002 ± 0.000 |
| 2% wrong | `MINED` | 0.112 ± 0.008 | 0.023 ± 0.002 | 0.009 ± 0.001 |
| 2% wrong, 30% of members unasserted | `UNAWARE` | 0.153 ± 0.008 | 0.054 ± 0.003 | 0.005 ± 0.000 |
| 2% wrong, 30% of members unasserted | `GIVEN` | 0.101 ± 0.007 | 0.017 ± 0.002 | 0.002 ± 0.000 |
| 2% wrong, 30% of members unasserted | `MINED` | 0.152 ± 0.008 | 0.059 ± 0.003 | 0.013 ± 0.001 |
| 2% wrong, 60% of members unasserted | `UNAWARE` | 0.165 ± 0.009 | 0.056 ± 0.003 | 0.005 ± 0.000 |
| 2% wrong, 60% of members unasserted | `GIVEN` | 0.102 ± 0.008 | 0.017 ± 0.002 | 0.002 ± 0.000 |
| 2% wrong, 60% of members unasserted | `MINED` | 0.164 ± 0.009 | 0.061 ± 0.003 | 0.012 ± 0.001 |

## When the true second parent is W, the 97% near-copy of B

**the chosen family contains W**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.27 ± 0.04 | 0.69 ± 0.05 | 0.99 ± 0.01 |
| clean | `GIVEN` | 0.28 ± 0.04 | 0.69 ± 0.05 | 0.99 ± 0.01 |
| clean | `MINED` | 0.05 ± 0.02 | 0.02 ± 0.02 | 0.00 ± 0.00 |
| 2% wrong | `UNAWARE` | 0.31 ± 0.05 | 0.70 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong | `GIVEN` | 0.34 ± 0.05 | 0.72 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong | `MINED` | 0.07 ± 0.03 | 0.03 ± 0.02 | 0.00 ± 0.00 |

**for comparison, when the true second parent is B: the chosen family contains B**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.32 ± 0.05 | 0.70 ± 0.05 | 0.99 ± 0.01 |
| clean | `GIVEN` | 0.34 ± 0.05 | 0.69 ± 0.05 | 0.99 ± 0.01 |
| clean | `MINED` | 0.44 ± 0.05 | 0.82 ± 0.04 | 1.00 ± 0.00 |
| 2% wrong | `UNAWARE` | 0.28 ± 0.04 | 0.73 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong | `GIVEN` | 0.30 ± 0.04 | 0.75 ± 0.04 | 0.98 ± 0.01 |
| 2% wrong | `MINED` | 0.41 ± 0.05 | 0.85 ± 0.04 | 0.99 ± 0.01 |

**excess log-loss (nats)**

| data | arm | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | `UNAWARE` | 0.1301 ± 0.0077 | 0.0362 ± 0.0032 | 0.0029 ± 0.0002 |
| clean | `GIVEN` | 0.1299 ± 0.0077 | 0.0362 ± 0.0032 | 0.0029 ± 0.0002 |
| clean | `MINED` | 0.1351 ± 0.0075 | 0.0483 ± 0.0030 | 0.0167 ± 0.0007 |
| 2% wrong | `UNAWARE` | 0.1479 ± 0.0086 | 0.0394 ± 0.0028 | 0.0073 ± 0.0005 |
| 2% wrong | `GIVEN` | 0.1351 ± 0.0088 | 0.0318 ± 0.0029 | 0.0034 ± 0.0003 |
| 2% wrong | `MINED` | 0.1447 ± 0.0087 | 0.0469 ± 0.0029 | 0.0168 ± 0.0007 |

## How the posterior splits between equivalent candidates (world "value", `UNAWARE`)

Mean probability that the candidate is a parent.

| data | candidate | 50 entities | 200 entities | 1000 entities |
|---|---|---|---|---|
| clean | A | 0.12 ± 0.02 | 0.28 ± 0.02 | 0.50 ± 0.00 |
| clean | E | 0.12 ± 0.02 | 0.28 ± 0.02 | 0.50 ± 0.00 |
| 2% wrong | A | 0.14 ± 0.02 | 0.43 ± 0.04 | 0.90 ± 0.02 |
| 2% wrong | E | 0.10 ± 0.02 | 0.19 ± 0.02 | 0.10 ± 0.02 |

## Mining: what a threshold on exceptions declares

Share of replicates, at 50, 200, 1000 entities. The rule is the 97% rule between B and W.

| data | exceptions allowed | A ≡ E (planted) | A determines D (planted) | the rule, declared an axiom (false) |
|---|---|---|---|---|
| clean | 0% | 0.83 / 1.00 / 1.00 | 0.83 / 1.00 / 1.00 | 0.23 / 0.00 / 0.00 |
| clean | 2% | 0.83 / 1.00 / 1.00 | 0.83 / 1.00 / 1.00 | 0.56 / 0.28 / 0.04 |
| clean | 5% | 0.83 / 1.00 / 1.00 | 0.83 / 1.00 / 1.00 | 0.82 / 0.96 / 1.00 |
| 2% wrong | 0% | 0.39 / 0.04 / 0.00 | 0.29 / 0.01 / 0.00 | 0.21 / 0.00 / 0.00 |
| 2% wrong | 2% | 0.65 / 0.80 / 0.93 | 0.60 / 0.60 / 0.56 | 0.56 / 0.28 / 0.04 |
| 2% wrong | 5% | 0.76 / 1.00 / 1.00 | 0.74 / 1.00 / 1.00 | 0.83 / 0.96 / 1.00 |
| 2% wrong, 30% of members unasserted | 0% | 0.37 / 0.05 / 0.00 | 0.00 / 0.00 / 0.00 | 0.20 / 0.00 / 0.00 |
| 2% wrong, 30% of members unasserted | 2% | 0.68 / 0.80 / 0.93 | 0.00 / 0.00 / 0.00 | 0.56 / 0.29 / 0.04 |
| 2% wrong, 30% of members unasserted | 5% | 0.79 / 1.00 / 1.00 | 0.01 / 0.01 / 0.00 | 0.79 / 0.96 / 1.00 |

Other dependencies declared (all false): at most 0.000 per replicate in any cell.

Share of replicates in which `MINED` removed W as "equivalent to B": clean, 50: 0.82; clean, 200: 0.96; clean, 1000: 1.00; 2% wrong, 50: 0.83; 2% wrong, 200: 0.96; 2% wrong, 1000: 1.00.
