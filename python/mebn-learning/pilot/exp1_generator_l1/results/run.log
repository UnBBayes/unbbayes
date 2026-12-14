# Experiment 1 results

60 random theories per size; micro-averaged over child templates.

## Part A: parents inside a given MFrag (L1)

| entities (T0/T1/T2) | families | REL precision | REL recall | REL F1 | FLAT precision | FLAT recall | FLAT F1 | ONE precision | ONE recall | ONE F1 | REL aggregator correct |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 10/30/90 | 397 | 0.867 | 0.277 | 0.419 | 0.344 | 0.432 | 0.383 | 0.775 | 0.213 | 0.334 | 0.915 |
| 20/60/180 | 397 | 0.940 | 0.430 | 0.590 | 0.386 | 0.528 | 0.446 | 0.894 | 0.251 | 0.392 | 0.965 |
| 50/150/450 | 397 | 0.967 | 0.621 | 0.756 | 0.428 | 0.613 | 0.504 | 0.944 | 0.391 | 0.553 | 0.983 |
| 100/300/900 | 397 | 0.991 | 0.730 | 0.841 | 0.428 | 0.619 | 0.506 | 0.958 | 0.483 | 0.642 | 0.985 |
| 200/600/1800 | 397 | 0.990 | 0.815 | 0.894 | 0.464 | 0.681 | 0.552 | 0.975 | 0.574 | 0.723 | 0.987 |
| 500/1500/4500 | 397 | 0.993 | 0.889 | 0.938 | 0.507 | 0.747 | 0.604 | 0.948 | 0.657 | 0.776 | 0.995 |

Split by whether the true parents include a multi-instance slot (F1):

| entities | REL, multi | FLAT, multi | ONE, multi | REL, single only | FLAT, single only | ONE, single only |
|---|---|---|---|---|---|---|
| 10/30/90 | 0.348 | 0.339 | 0.233 | 0.605 | 0.478 | 0.592 |
| 20/60/180 | 0.521 | 0.419 | 0.255 | 0.774 | 0.500 | 0.719 |
| 50/150/450 | 0.699 | 0.480 | 0.397 | 0.910 | 0.552 | 0.899 |
| 100/300/900 | 0.795 | 0.472 | 0.503 | 0.967 | 0.575 | 0.963 |
| 200/600/1800 | 0.860 | 0.544 | 0.610 | 0.991 | 0.568 | 0.991 |
| 500/1500/4500 | 0.918 | 0.618 | 0.690 | 1.000 | 0.577 | 1.000 |

False-positive parents per 100 families:

| entities | REL | FLAT | ONE |
|---|---|---|---|
| 10/30/90 | 5.0 | 97.5 | 7.3 |
| 20/60/180 | 3.3 | 99.5 | 3.5 |
| 50/150/450 | 2.5 | 97.0 | 2.8 |
| 100/300/900 | 0.8 | 98.0 | 2.5 |
| 200/600/1800 | 1.0 | 92.9 | 1.8 |
| 500/1500/4500 | 0.8 | 85.9 | 4.3 |

## Part B: gating context nodes (L2)

| entities | gated families | gate recovered exactly | false gates on ungated families | slots F1, REL | slots F1, REL+L2 | held-out log-lik: true | REL | REL+L2 | ALLCTX |
|---|---|---|---|---|---|---|---|---|---|
| 10/30/90 | 182 | 0.297 | 0.025 | 0.300 | 0.395 | -0.5557 | -0.7646 | -0.7358 | -0.7099 |
| 20/60/180 | 182 | 0.407 | 0.008 | 0.422 | 0.530 | -0.5704 | -0.7489 | -0.6896 | -0.6747 |
| 50/150/450 | 182 | 0.648 | 0.008 | 0.596 | 0.697 | -0.5588 | -0.7094 | -0.6191 | -0.6176 |
| 100/300/900 | 182 | 0.742 | 0.000 | 0.699 | 0.796 | -0.5578 | -0.7003 | -0.5891 | -0.5967 |
| 200/600/1800 | 182 | 0.830 | 0.000 | 0.795 | 0.870 | -0.5685 | -0.6941 | -0.5855 | -0.5918 |
| 500/1500/4500 | 182 | 0.940 | 0.000 | 0.866 | 0.923 | -0.5635 | -0.6849 | -0.5694 | -0.5725 |

Held-out log-likelihood is the mean log probability of a child value on a fresh skeleton of the same size,
over the gated families only (the ones where a context node exists to be found).
