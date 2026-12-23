# Interval answers: bounds on a posterior from table ranges

**Status:** In review (the Research lead approved it on #2586 with four edits, applied) · **Issue:** #2586 (C1 of #1335) — **Updated:** 2026-12-23

The Research lead wrote the maths and the exact oracle ([#1335](https://github.com/UnBBayes/unbbayes/issues/1335), comment 7979762835); this page turns them into a design the core can build (C2, C3, C4). The Research lead approves it before C2 starts.

## Problem

A table row can carry a `range` in its [provenance](https://github.com/UnBBayes/unbbayes/issues/735): a source says "the sensitivity is between 0.85 and 0.95". Today the range is stored and shown, but every answer is one number computed from the point table. A reader cannot tell whether a posterior of 0.31 is solid or depends on a number that could be 0.05 or 0.30. The request ([#1335](https://github.com/UnBBayes/unbbayes/issues/1335), Rommel: "1 to build range now") is that the core answers with a lower and an upper posterior for each state, and says whether the bounds are exact.

## Goals and non-goals

- **Goals**
  - For a query node X, hard evidence e and each state x: `lower(x | e)` and `upper(x | e)`, taken over every choice of rows inside the ranges.
  - Every result says **exact** or **outer** (a sound but possibly wider interval).
  - A network with no ranges, or only point ranges, gives the ordinary posterior to 1e-12, at no cost to ordinary inference.
  - Refusals name the cause (section "Refusals").
- **Non-goals (version 1)**
  - Soft evidence, likelihood evidence, influence diagrams, continuous nodes.
  - Ranges on utility tables (`set_cpt` already refuses them).
  - Dependence between rows (a range on one row says nothing about another). That is the *strong extension*; other credal semantics (a global bound on the whole table, epistemic irrelevance) are not offered.
  - A polynomial algorithm for binary polytrees (2U); possible later.
  - The answer's display and tutorial (C4), and the provenance report (C3), except where this page fixes the interface they need.

## Design

```mermaid
flowchart LR
    P["Provenance<br/>(unbbayes.actions, side file)"] -->|C3: RowRanges| B["PosteriorBounds<br/>(unbbayes.prs.bn, C2)"]
    N["ProbabilisticNetwork<br/>+ evidence"] --> B
    B --> R["BoundsResult<br/>lower, upper, method, C, rows dropped"]
    R -->|C3 adds which tables| A["bounds action<br/>(core API, MCP, desktop: C4)"]
```

**Where the code lives.** `Provenance` is package-private in `unbbayes.actions` and holds the ranges as JSON, keyed by row position and valid only while the table's layout is unchanged (`fits(layout)`). The engine in `unbbayes.prs.bn` must not depend on it. So:

- C2 adds `PosteriorBounds` in `unbbayes.prs.bn`. It takes the network, the evidence and a plain value `RowRanges` (node, row index, and per row either one `[low, high]` for the first state or one pair per state). It knows nothing about provenance, sources or files.
- C3 builds `RowRanges` from `Provenance` in `unbbayes.actions`, drops what no longer fits, and reports which tables' ranges were used and which were treated as points.

### Semantics

- **A row with a range is a local credal set K(row).**
  - *Per-state ranges:* K = { p : low_i ≤ p_i ≤ high_i, Σp_i = 1 }, after tightening each bound to what the sum allows: low_i' = max(low_i, 1 − Σ_{j≠i} high_j), high_i' = min(high_i, 1 − Σ_{j≠i} low_j). If some low_i' > high_i', the set is empty and the request is refused, naming the node and the row.
  - *One `[low, high]` (first state; the usual case in `Provenance`):* p_1 ∈ [low, high], and the other states share 1 − p_1 in the ratios of the row's point values (equally, if those are all 0). This is a choice of a one-parameter family, not something the source said, and the answer says so.
  - *No range:* the row is a point.
- **The joint set is the strong extension.** Rows vary independently of one another; the set is { P_θ : θ_r ∈ K(r) for every row r }.
- **What is computed:** lower(x | e) = min_θ P_θ(x | e), upper(x | e) = max_θ P_θ(x | e), for hard findings only.
- **A table-level range** applies to every row with no range of its own, as `Provenance` already reads it.

### Exact method: vertex enumeration

P_θ(x | e) is a ratio of two functions that are linear in one row, so with the other rows fixed its extremes sit at a vertex of that row's set. Applied row by row, both bounds are reached with every ranged row at a vertex (Cozman 2000).

1. Reduce first (both reductions are exact):
   - **Drop rows that cannot matter.** The table of node N cannot change P(x | e) if a virtual parent θ_N added to N is d-separated from X given e. This covers barren nodes and tables cut off by evidence. The check uses the d-separation code that exists (`unbbayes.util.dseparation`) or a small Bayes-ball (Shachter 1998); which one is C2's call, and the criterion is the one above, node by node. The query node's own table is never dropped.
   - **Merge identical vertices.**
2. Count the combinations C = Π |V(r)| over the remaining ranged rows. A first-state range has 2 vertices; a k-state row with per-state ranges has at most k·2^(k−1).
3. If C ≤ `maxVertexCombinations` (default **4096**), run the sum-product engine once per combination with the rows set and e entered (see the deviation below), read P(x | e) for every state, keep the minimum and maximum per state. The result is reported to **1e-6**.

**Precision.** The tables are `float`: a vertex row set into a table is rounded to float, and propagation runs in float. "Exact" therefore means exact for the vertex rows as rounded to float, and the result is reported to 1e-6, not finer, unless C2 builds a double-precision path. C2's oracle tests compare to 1e-6; the point-table test stays at 1e-12, because it is the same code path as ordinary inference.

**Deviation, accepted (C2, #2587).** The note first said "run the junction tree once per combination". C2 uses a small double-precision sum-product (`MassEngine`) instead, for both the exact path and the outer bound, and the Research lead accepted this on #2587 (comment 7980236969). Reason: the junction tree normalises its initial cliques and discards that constant, so the unnormalised mass of an end-table network (rows that do not sum to 1) cannot be read from it without changing `JunctionTree`, which C2 does not touch. Conditions of the acceptance, all met in C2: (1) variable elimination with a greedy min-fill order, never enumeration of the joint (stated in the Javadoc); (2) a cell budget on the largest product factor (2^25 cells), with a refusal test; (3) tests that the engine's normalised posteriors on point tables equal the junction tree's to 1e-6, on Asia, a shipped 37-node network (alarm), and random 25-node networks; (4) this paragraph; (5) the mutation test that a wrongly paired outer bound is caught. The ordinary junction tree still answers when no ranged row that matters can move and each equals the table's own row, so that case agrees with ordinary inference to 1e-12. **Precision, as measured:** the oracle's exact bounds are matched to 1e-6 on every case (20 cases, C up to 4096); the engine itself works in double and the float tables are read as float, so 1e-6 is the reporting precision, not a measured engine error.

### Outer bound, beyond the limit

P_θ(x, e) is a polynomial in the table entries with non-negative coefficients, so it grows with each entry. Let θ^lo take for each entry the smallest value it has over its row's set, θ^hi the largest (the "end tables"; their rows no longer sum to 1, which is why the result is only an outer bound). Write L(·) for the mass P_{θ^lo}(·, e) and U(·) for P_{θ^hi}(·, e). Four propagations per queried state (P(e) is shared across states) give

- lower(x | e) ≥ L(x, e) / (L(x, e) + U(¬x, e));
- upper(x | e) ≤ U(x, e) / (U(x, e) + L(¬x, e)), clipped to [0, 1];

where L(¬x, e) = L(e) − L(x, e) and U(¬x, e) = U(e) − U(x, e), each at the same end tables. If L(x, e) + U(¬x, e) = 0 the lower bound is 0; if U(x, e) + L(¬x, e) = 0 the upper bound is 1. The propagations run on cloned tables; the user's network is never changed. Widen each side by 1e-6, so the bound stays an outer bound with float tables.

**Proof that it is sound, for any network shape and any hard evidence.**

1. *The joint is a polynomial with non-negative coefficients.* P_θ(x, e) = Σ over the full assignments z consistent with x and e of Π_v θ_v(z_v | z_pa(v)). Every term is a product of entries ≥ 0, so P_θ(x, e) is non-decreasing in each entry separately. This holds for a polytree and for a multiply connected network, wherever the evidence sits: it is the definition of the joint, not a property of the propagation.
2. *The end tables bound every allowed table, entry by entry.* For per-state ranges, the tightened bounds form a box that contains K. For a first-state range, K is the segment between its two vertices, so each entry lies between its values at the two vertices. Hence θ^lo ≤ θ ≤ θ^hi for every θ in the credal set.
3. *Hence the masses are bounded.* By 1 and 2, L(x', e) ≤ P_θ(x', e) ≤ U(x', e) for every state x' and every θ; summing over x' ≠ x, the same holds for ¬x. P_{θ^lo} is not a probability distribution, and nothing below needs it to be one.
4. *Hence the posterior is bounded.* With a = P_θ(x, e) and b = P_θ(¬x, e), P_θ(x | e) = a / (a + b), which is non-decreasing in a and non-increasing in b (a, b ≥ 0, a + b > 0). So it is ≥ L(x, e) / (L(x, e) + U(¬x, e)) and ≤ U(x, e) / (U(x, e) + L(¬x, e)) for every θ, and the interval contains the minimum and the maximum. ∎

**Forbidden shortcut.** Normalising the low-end tables (or the high-end ones) into proper distributions and reading the posteriors of those two networks as the bounds is **not** a bound: with evidence below the query, the pair can miss part of the exact interval. The oracle's test `test_naive_endpoint_posterior_is_not_a_bound` finds such a case on a diamond network (A → B, A → C, B → D, C → D, evidence on D). The engine uses the unnormalised masses and the ratio rule above, never the normalised posteriors of end-table networks.

**C2's duty.** The junction tree computes Σ Π correctly for any non-negative potentials (the distributive law), so it can produce the masses. But it must return the **unnormalised** P(x', e) for the end tables: keep the product of every normalisation constant it divides out along the way, or read the mass before the last normalisation. Normalising messages and keeping the constants is fine; **normalising the input (end) tables is not**. C2's tests run the oracle's diamond networks (multiply connected, evidence on the child), the strictly-wider case (so the outer test is not vacuous) and the forbidden-shortcut test as the reason the duty exists.

### Output

For each state: `{lower, upper, method: "exact" | "outer", vertex_combinations: C, rows_dropped: n}`. C3 adds which tables' ranges were used and which were points.

### Refusals

Each message names its cause: an empty range set (the node and the row); likelihood or soft evidence; a decision or utility node in the network; evidence for which the lower bound of P(e) is 0 ("the evidence has probability zero under some tables in the ranges"); a range on a continuous node.

The P(e) test is conservative: P(e) with every entry at its lower end is a lower bound of its true minimum, so a positive value proves P(e) > 0 everywhere, but a zero does not prove P(e) = 0 somewhere. Some evidence is therefore refused although a bound exists. That is the safe side, and the message says what to do (narrow the ranges, or use point tables for the rows the evidence depends on).

## Key decisions

- **D1. Strong extension with local credal sets from `Provenance.range`.** It is what a table range means to its source, it needs nothing the user has not entered, and it keeps the exact method a finite enumeration. Other semantics need their own spec.
- **D2. The engine takes `RowRanges`, not `Provenance`.** `Provenance` is package-private, session-held and layout-bound; the engine should work on any network and be testable without a session. C3 owns the mapping.
- **D3. Exact below `maxVertexCombinations`, a labelled outer bound above.** Exact bounds in credal networks are NP-hard in general (de Campos and Cozman 2005), so a size limit is unavoidable; a wrong answer labelled exact is the failure to avoid, a wide one labelled outer is not.
- **D4. Hard evidence only, and refuse a possibly-zero P(e).** Conditioning on an event that has probability 0 under some θ is undefined; soft evidence under a credal set needs its own spec.
- **D5. One-parameter family for a first-state range on a k-state row.** The alternative (the whole simplex slice) would claim more than the source said.
- **D6. Float tables, so report to 1e-6.** The tables and the propagation are `float`; a vertex row is rounded when set. Claiming 1e-9 would claim a precision the engine does not have. A double-precision path is a possible later change; until then the oracle tests compare to 1e-6.

| Option for beyond the limit | For | Against |
|---|---|---|
| **Outer bound by monotone end-point tables (chosen)** | four propagations per state; sound; simple | can be wide; loose when many rows interact |
| Refuse above the limit | never wide | no answer exactly where a user needs a hint |
| Sampling inside the ranges | tight in practice | an inner bound only: it can be narrower than the truth, so it cannot be labelled sound |

## Known-answer example

Disease and test: P(D=y) ∈ [0.005, 0.02]; sensitivity P(T=pos | D=y) ∈ [0.85, 0.95]; false-positive rate P(T=pos | D=n) ∈ [0.03, 0.08]. P(D=y | T=pos) is increasing in the prior and the sensitivity and decreasing in the false-positive rate, so the bounds are Bayes' rule at two corners: lower at (0.005, 0.85, 0.08) = **0.050686**, upper at (0.02, 0.95, 0.03) = **0.392562**. C = 2 × 2 × 2 = 8. The oracle (`interval_oracle.py` of the comment above) returns 0.0506857483602 and 0.3925619834711 for both the exact and the outer bound here; I ran its nine tests and all pass. This is the example the tests and the tutorial use.

## Risks and open questions

- **Risk: speed.** Up to 4096 propagations; whether a propagation after changing a few rows costs a full clique re-initialisation or less is unmeasured. C2 measures it on Asia and the oracle networks and posts the numbers; the default limit moves with them.
- **Risk: ranges that do not fit.** `Provenance` is dropped when a node's states or parents change (`fits` is false). Bounds then silently become the ordinary posterior. C3 must say so in the answer.
- **Risk: an outer bound read as exact.** The label is part of every result; C4's displays show it next to the numbers.
- **Later: per-row dropping.** The irrelevance check is per node (table). A row can be irrelevant while its table is not (the evidence rules out its parent configuration). Dropping such rows is exact too and only saves time; the Research lead accepted per-table dropping for version 1.
- **Question (C2): the float widening.** The outer bound is widened by 1e-6 on each side. If C2's measurement shows a larger float error on the oracle networks, the widening is raised to cover it and the numbers are posted.
- **Question (Uber TL, C3/C4): the API name and package of `RowRanges`.** This page proposes `unbbayes.prs.bn.PosteriorBounds` and a value class `RowRanges` beside it.

## References

Checked on Crossref on 2026-12-23 (implementer): Cozman (2000), doi 10.1016/s0004-3702(00)00029-1, *Artificial Intelligence* 120(2), 199–233; Fagiuoli and Zaffalon (1998), doi 10.1016/s0004-3702(98)00089-7, *Artificial Intelligence* 106(1), 77–107.

Checked by the Research lead on 2026-12-22: de Campos and Cozman (2005), "The Inferential Complexity of Bayesian and Credal Networks", IJCAI 2005, pp. 1313–1317, on the IJCAI proceedings index (https://www.ijcai.org/Proceedings/2005, entry /proceedings/2005/92); Shachter (1998), "Bayes-Ball: The Rational Pastime", UAI 1998, pp. 480–487, on arXiv 1301.7412 (report number UAI-P-1998-PG-480-487).

## Plan

| Phase | Builds | Done when |
|---|---|---|
| C1 | This note | The Research lead approves it |
| C2 | `PosteriorBounds`, `RowRanges`, the exact and outer methods (unnormalised masses for the end tables), the oracle networks as test resources, the diamonds included | Oracle bounds match to 1e-6; outer ⊇ exact on every oracle network; point tables equal the ordinary posterior to 1e-12; timing posted |
| C3 | Provenance mapping, "which tables, which are points", saving and loading | Ranges survive a save and load; the answer names the points |
| C4 | `bounds` action, MCP tool, read-only evidence-panel display, tutorial in EN and PT | The known-answer example runs in CI |
