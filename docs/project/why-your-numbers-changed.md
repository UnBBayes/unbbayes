# Why your numbers changed: precision and likelihood evidence

*Em português: [Por que seus números mudaram](../pt/por-que-seus-numeros-mudaram.md).*

If you compare results saved with UnBBayes 4.38.64 (or earlier) against a newer 4.4x core, a few
probabilities can differ. This page lists the two fixes that cause it, who is affected, and what the
numbers were before and after. Everything else in the new core gives the same digits as before.

**Short version.**

| You use | Affected? | Size of the change |
|---|---|---|
| Small and medium networks (Asia, Alarm, the tutorials), findings as "state = value" | No | Last digit of a `float` only, about 1e-7 |
| Very large cliques (hundreds of thousands of cells in one clique, up to 10^8) | Yes, precision (#847) | Up to 0.034 in a marginal, now about 4e-7 |
| Likelihood (soft) evidence on a node whose table is a separator, or in an influence diagram | Yes, wrong before (#814) | Large: see the example below |

## 1. Precision on large cliques (#847, fixed by #880)

**What was wrong.** When a clique is normalised, UnBBayes added all its cells into one `float` running sum.
Near 1 a `float` moves in steps of about 6e-8, so with millions of small cells each addition rounds, mostly
in the same direction, and the normalising constant comes out wrong. Every marginal read from that clique is
then off by the same factor.

**What changed.** `PotentialTable.normalize()` and `getSum()` now accumulate in `double`. The cells are still
stored as `float`, the return types are unchanged, and so is the "already normalised" tolerance of 5e-5.

**Before and after**, largest difference from an all-`double` reference, on synthetic networks of the
performance study (the [measurements](../research/performance/inference-performance.md) page has the setup):

| Network | Before | After |
|---|---|---|
| 65,536-cell cliques (syn-n400-k2-p3-w12) | 2.62e-6 | 1.79e-6 |
| 531,441-cell cliques (syn-n200-k3-p3-w10) | 1.18e-4 | 2.98e-7 |
| 14.3 million-cell cliques (syn-n200-k3-p3-w12) | **3.42e-2** | 3.58e-7 |
| Alarm | 7.24e-7 | 6.65e-7 |
| Asia | 1.19e-7 | 1.19e-7 |

Asia and Alarm are unchanged to the precision of a `float`, so tutorial results printed with three or four
digits stay the same. A result from a network with very large cliques that you saved earlier may have been
wrong in the second decimal place; the new value is the right one.

The test that proves the fix is `PotentialTableNormalizePrecisionTest` (a 2^20-cell table: the old float
sum gave 1.025 instead of 1).

## 2. Likelihood (soft) evidence on a separator (#814, fixed by #860)

**What was wrong.** A likelihood vector λ (a finding that is not simply "state = value", for example
(0.8, 0.2) on a test with a 20% error rate) is multiplied into the table the node is associated with. When
the algorithm could not use its usual way of adding the finding (always for influence diagrams, and when no
clique holds the node with all its conditioning nodes), the table could be a **separator**. Separators sit in
the denominator of the Hugin invariant, so the next absorption applied **1/λ** instead of λ.

**What changed.** A vector that is not 0 or 1 is now entered into a clique that contains the node, never into
a separator. Hard findings (0/1) and negative findings keep going where they went, with the same cost.

**Before and after**, both checked against exact enumeration of the joint to 1e-6:

| Case | Before | After (= enumeration) |
|---|---|---|
| Asia, λ = (0.8, 0.2) on `E` through the fallback: P(`E` = yes) | 0.017035272 | 0.2170912 |
| Small influence diagram A → B → C, decision D observing C, λ = (0.9, 0.15) on A: P(A = a0) | 0.0667 | 0.72 |

The normal path was always right (0.21709125 for the Asia case), so a network that never took the
fallback gives the same numbers as before. The tests that prove the fix are in `LikelihoodEvidenceSeparatorTest`.

## What to do with your saved results

- Re-run any result that used **likelihood evidence in an influence diagram**, or that comes from a network
  with **very large cliques**. The old value was wrong; do not try to correct it by hand.
- For everything else, a difference of about 1e-7 between two versions is `float` rounding, not a change of
  meaning. Compare with a tolerance (1e-5 is safe), not with `==`.
- Record the core version next to results you keep, so a later comparison knows
  which side of these fixes it is on.
