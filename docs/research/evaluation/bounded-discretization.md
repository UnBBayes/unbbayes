# Bounded discretization: are interval rows sound, and narrow enough?

*Evaluation note, R4 2B ([#2603](https://github.com/UnBBayes/unbbayes/issues/2603)). Status: draft, cleared by the
research lead on 2026-12-23. Not announced until Rommel's go on the release that publishes it.*

**In short.**
- **Sound.** Over 288 settings, the interval rows from the monotone link at the bin edges never missed the true value,
  and a deliberately wrong bound was caught.
- **Exact at a threshold.** A threshold on a bin edge has zero width.
- **Too wide under the rule fixed in advance.** No bin count up to 64 brings every query under a width of 0.01, for
  any slope. Equal-probability bins reach 0.01 at 128.
- **What follows for #2803.** By its own text, Core 4.52.0 (#2803) ships static bins labelled "approximate", with
  thresholds on bin edges labelled "exact". There is no general bounded route.
- **The scout's |b|·w/2.** It holds for the child's mean on interior bins. It is not a bound on any probability.

The plan, the networks and the decision rule were posted before any number existed
([#2603, comment 8004286558](https://github.com/UnBBayes/unbbayes/issues/2603#issuecomment-8004286558)).

## Set-up

Everything is in pure Python, standard library only, outside the engine:
[`bounded-discretization/bounded_bins.py`](bounded-discretization/bounded_bins.py), about 20 seconds on a laptop.

| Network | What | Reference |
|---|---|---|
| P1 probit | X ~ N(0, 1), Y ~ Bernoulli(Φ(aX + b)) | P(Y=1) = Φ(b/√(1+a²)), exact; the rest by quadrature |
| P2 logistic | the same with the logistic link | quadrature |
| H1 threshold child | Y = 1{X > t} | 1 − Φ(t) |
| H2 discrete parent | D ∈ {0,1} with prior 0.5, X \| D ~ N(D, 1); evidence X = x0 rounded to its bin | P(D=1 \| x0) = σ(x0 − 1/2) |
| H3 linear-Gaussian child | Z \| X ~ N(cX, 1) | P(Z > z) = 1 − Φ(z/√(c²+1)) |

**Grid.**
- a (and c) ∈ {0.5, 2, 8}, b ∈ {0, 1}, t = 0.5.
- K ∈ {4, 8, 16, 32, 64, 128} bins, either equal-width on [−4, 4] or of equal mass under N(0, 1). Both schemes add
  two open tail bins.
- In the threshold variant, the edge nearest t is moved onto t.

**Bounds.**
- The row of bin k is [ℓ_k, h_k], the link at the bin's edges; a tail bin's open side uses the link's limit, 0 or 1.
- P(Y=1) lies in [Σ P_k ℓ_k, Σ P_k h_k].
- P(X ∈ bin | Y=1) and P(X ≤ t | Y=1) are ratios of sums. They take their exact extremes at the box's corners: for
  example, the lower bound is P_k ℓ_k / (P_k ℓ_k + Σ_{j≠k} P_j h_j).
- E[X | Y=1] can be bounded only when the within-bin extremes, the bin edges, are carried. It is reported over the
  declared range [−4, 4], with the mass in the tails stated, because an open tail has no extreme.

**Checks.**
- Gauss–Legendre quadrature, with its error estimated by doubling the panels: at most 1.7e-15.
- Against the probit closed form: at most 8.9e-16.
- Soundness is tested with a slack of 1e-12.
- Negative control: rows collapsed to bin midpoints, and rows swapped in one bin. Both were caught.

**The decision rule, fixed in advance.**
- A bound is usable at slope a if some K ≤ 64 gives a width of at most 0.01 on all three queries: P(Y=1), the worst
  bin of P(X ∈ bin | Y=1), and P(X ≤ t | Y=1) with t on an edge.
- Not usable at a = 2 means the claim falls.

## Results

The full tables are in [`bounded-discretization/tables.md`](bounded-discretization/tables.md), written from
[`results.json`](bounded-discretization/results.json) by `tables.py`.

1. **Soundness: 0 violations** in 288 link settings, 24 threshold settings and 72 evidence settings.
2. **Width falls as about 1/K.** It does not fall faster.
   - With equal-probability bins, P(Y=1)'s width is about 0.10 at K = 8, 0.015 at K = 64 and 0.0077 at K = 128,
     almost the same for every slope.
   - Equal-width bins are worse at small K and for steep slopes. For example, the probit with a = 8 at K = 64 gives
     0.049 on P(Y=1) and 0.061 on P(X ≤ t | Y=1).
3. **The rule's result: not usable.** No scheme, link or slope reaches 0.01 on all three queries at K ≤ 64.
   - Equal-probability bins reach it at K = 128, for both links and every slope.
   - Equal-width bins reach it at K = 128 only for the logistic with a = 0.5, and not at all within the grid
     otherwise.
4. **The bin-mean point estimate is far closer than its bound, but unbounded.** On P(Y=1) its error is at most about
   1e-4 at K = 64, under either scheme and either link. That is two to three
   orders of magnitude inside the interval. It is an approximation with no guarantee, and should be labelled so.
5. **Thresholds on bin edges are exact (H1).**
   - With the edge on t, the width is 0 at every K.
   - With t inside a bin, the width is that bin's mass: 0.48 at K = 4.
   - Putting edges on the thresholds the model uses is free, and it removes the error.
6. **Numeric evidence rounded to its bin (H2).**
   - The bin's answer is off from the point answer by up to 0.135 at K = 4 and 0.0005 to 0.005 at K = 64 to 128.
   - Interval widths are 0.008 to 0.031 at K = 64.
7. **The scout's |b|·w/2 (H3), with b the slope, c here.**
   - It holds for the child's conditional mean on every interior bin. It is conservative: at K = 128 the largest
     error is 0.0006 against 0.016 for c = 0.5.
   - It says nothing about the tails, which have no midpoint.
   - It is in the child's units, not a probability, so it is not "the bound to publish with each query". For
     example, at c = 8 and K = 64 the bound is 0.5, while P(Z > 1) is off by 3e-5.

## What it means, and its limits

**For the continuous-nodes chain.**
- **#2803 (B1).** Per its own text, it shrinks to plain static bins labelled "approximate", with no bounded route.
  - Thresholds placed on bin edges can be labelled "exact": point 5 measures that, and it costs nothing.
  - Showing the interval as information beside an approximate answer is a design choice for the TL. This note does
    not claim it as a guarantee of usefulness.
- **#2804 (B2).** Unchanged: numeric nodes ship with static bins labelled "approximate".
- **A sharper question, not a rescue.** Whether 128 equal-probability bins per numeric parent is an acceptable
  table cost could be asked. It would need its own plan, fixed before it runs, because 128 was beyond the rule's
  limit of 64 here.

**Limits.**
- One continuous parent, with a standard normal X. Wider or skewed parents, several numeric parents, and chains of
  numeric nodes are not covered. Several parents multiply the tables, and widths may add up.
- The bounds are computed by a script that enumerates the box exactly, not by UnBBayes. The engine's
  `PosteriorBounds` path is B1's test.
- The usability threshold of 0.01 was a choice of the plan. Other thresholds can be read off the tables.
- Development work, not a confirmation study.

## Reproduce

```sh
cd docs/research/evaluation/bounded-discretization
python3 -I bounded_bins.py out/          # writes out/results.json; prints the violation count
python3 -I tables.py out/results.json    # the tables
```
