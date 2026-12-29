# How many related instances compile: VALUE, ANY and MODE (#1759)

UnBBayes compiles the table of a ground node cell by cell over every combination of the states of its parent instances
(`Compiler.getCPT`), so a node with c related instances of an r-state parent has r^c columns, whatever its script says. This page
measures what that costs, and what the exporter does about it.

## Measured

One node `Y` (two states) with c related instances of an r-state parent `Cause`, all observed, queried through the SSBN in
process (`ScalingMeasureTest`, run with `-Dscale.out=FILE`; Java 21, one run per row, a laptop, `-Xmx2g`). **Time** is the SSBN query
including the compile; **memory** is heap growth after a garbage collection, so it is a rough figure, not a peak.

| script | r | related instances c | result | time (ms) | memory (MB, heap growth) |
|---|---|---|---|---|---|
| ANY, over the instances | 2 | 1 | built | 401 | 76 |
| ANY, over the instances | 2 | 2 | built | 9 | 3 |
| ANY, over the instances | 2 | 4 | built | 10 | 4 |
| ANY, over the instances | 2 | 6 | built | 11 | 6 |
| ANY, over the instances | 2 | 8 | built | 18 | 11 |
| ANY, over the instances | 2 | 10 | built | 25 | 3 |
| ANY, over the instances | 2 | 12 | built | 33 | 27 |
| ANY, over the instances | 2 | 14 | built | 106 | 346 |
| ANY, over the instances | 2 | 16 | built | 309 | 171 |
| ANY, over the instances | 2 | 18 | built | 1248 | 118 |
| ANY, over the instances | 2 | 20 | built | 5433 | 560 |
| ANY, over the instances | 2 | 22 | built | 24774 | 603 |
| ANY, over the instances | 2 | 24 | built | 117019 | 1042 |
| ANY, over the instances | 3 | 1 | built | 4 | 3 |
| ANY, over the instances | 3 | 2 | built | 4 | 3 |
| ANY, over the instances | 3 | 4 | built | 5 | 5 |
| ANY, over the instances | 3 | 6 | built | 6 | 15 |
| ANY, over the instances | 3 | 8 | built | 19 | 121 |
| ANY, over the instances | 3 | 10 | built | 153 | 15 |
| ANY, over the instances | 3 | 12 | built | 1565 | 356 |
| ANY, over the instances | 3 | 14 | built | 17570 | 160 |
| MODE (CARDINALITY) | 2 | 1 | built | 4 | 3 |
| MODE (CARDINALITY) | 2 | 2 | built | 3 | 3 |
| MODE (CARDINALITY) | 2 | 4 | built | 4 | 4 |
| MODE (CARDINALITY) | 2 | 6 | built | 5 | 5 |
| MODE (CARDINALITY) | 2 | 8 | built | 6 | 11 |
| MODE (CARDINALITY) | 2 | 10 | built | 9 | 31 |
| MODE (CARDINALITY) | 2 | 12 | built | 22 | 125 |
| MODE (CARDINALITY) | 2 | 14 | built | 74 | 542 |
| MODE (CARDINALITY) | 2 | 16 | built | 304 | 507 |
| MODE (CARDINALITY) | 2 | 18 | built | 1327 | 493 |
| MODE (CARDINALITY) | 2 | 20 | built | 5888 | 336 |
| MODE (CARDINALITY) | 2 | 22 | built | 27001 | 121 |
| MODE (CARDINALITY) | 2 | 24 | built | 126715 | 712 |
| ANY, chain | 2 | 1 | built | 5 | 3 |
| ANY, chain | 2 | 10 | built | 7 | 9 |
| ANY, chain | 2 | 20 | built | 10 | 15 |
| ANY, chain | 2 | 50 | built | 22 | 44 |
| ANY, chain | 2 | 100 | built | 63 | 137 |
| ANY, chain | 2 | 200 | built | 225 | 27 |
| ANY, chain | 2 | 500 | built | 2358 | 385 |
| ANY, chain | 3 | 1 | built | 5 | 3 |
| ANY, chain | 3 | 10 | built | 8 | 8 |
| ANY, chain | 3 | 20 | built | 9 | 15 |
| ANY, chain | 3 | 50 | built | 18 | 42 |
| ANY, chain | 3 | 100 | built | 48 | 137 |
| ANY, chain | 3 | 200 | built | 210 | 32 |
| ANY, chain | 3 | 500 | built | 2382 | 450 |

How to read it.

* **`VALUE`** reads one parent instance (a feature without a to-many step), so it always has c = 1: the c = 1 row, a few milliseconds.
* **`ANY` over the instances** and **`MODE`** (written with `CARDINALITY`, two states) cost the same, because the table is tabulated over
  all parent instances before the script is read: each extra instance multiplies the time by about 2 (r = 2) or 3.5 (r = 3). In
  these runs the engine did **not** fail up to the largest c tried (24 instances at r = 2, 2^25 cells, 117 s; 14 at r = 3, 18 s): the
  limit is time, and it is exponential. The exporter's guard of about 2^20 cells (`built: false`, R3) is a policy, not a hard limit of
  the engine.
* **`ANY` as a chain helper** (`export --any-as chain`) takes 63 ms (r = 2) and 48 ms (r = 3) at c = 100 and 2.4 s at c = 500, for r = 2 and 3 alike: the cost is in
  the number of nodes of the SSBN, not in a table. **But** it needs the query to run with pruning off (below).

## What the export does

An `ANY` over a to-many slot is written as a Boolean helper `<family>_any<j>` (slice 7 of #1756). By default (`--any-as parents`) the helper
reads the related instances themselves: tabulated over r^c columns, exact, and as slow as the first rows above.

With `--any-as chain` (`TheoryExporter.setAnyChain(true)`) the helper reads a Boolean indicator `<family>_any<j>_ind` of each related
instance ("the parent is in the state") and has the engine's **chain option** (`ResidentNode.setToLimitQuantityOfParentsInstances`):
UnBBayes builds a Boolean OR of c parents as a chain of nodes with two parents each, and the family has one three-state parent whatever c.
This needed a fix in the MEBN module's compiler (a node that reads a chained node was treated as a chain node, and a chain node did not count
as an instance of the other parent, so only the last parent counted; RELEASE.txt and changes.xml of MEBN 1.21.0). With the fix the answer
is the learner's row for every c and every position of the true instance (`AnyChainTest`), and the 3 queries of the round trip that the
tables cannot build are built and agree (`RoundTripTest`).

**Chains are off by default because of the pruning.** UnBBayes prunes the SSBN before it builds the tables, by enumerating the routes between
nodes (`MSeparationUtility.getRoutesRec`), and that enumeration is exponential in the number of routes: on H9's cases with chains it did not
finish in 20 minutes, where the same cases without chains take well under a second each. Without pruning, the same chain cases finish (the 1000 queries of H9 (#1758),
worst difference 3.4e-07). `query` turns pruning off by itself for a model with a chain; **in the UnBBayes editor switch pruning off in
the algorithm options** before querying one. Fixing the route enumeration is a change to the engine that this issue does not make.

## `MODE` as a parent: size and time (#3684)

Measured on 26 December 2026 with `ModeSizeTest`, before anything offers `MODE`. For the table, *rows* are **all related rows**, whether their value is known or
not. Only a chain gains from known ones: for it, *rows* are those whose value isn't known. In the measurement no value was known. A tie gives
the first state in the column's order, as in the learner, and "no related row" is a case of its own.

* **Table:** a script in LPD 2 that compares the counts. UnBBayes can build it today.
* **Chain, all counts:** one node per row that remembers how often each state came. **UnBBayes has no such chain yet**: the chains of
  MEBN 1.24.0 don't take LPD 2 scripts. The test builds the network itself.
* **Chain, smallest:** the same, but two states of the chain are one when no later row can tell them apart. No chain of this kind, one node
  after the other, needs fewer states.

Cells of the largest clique, and the time (middle of three runs). The limit is UnBBayes' own, 1,048,576 cells for one table with up to 2 GB
for Java; "refused" and "too large" mean over it.

| States | Rows | Table (today) | Chain, all counts | Chain, smallest |
|---|---|---|---|---|
| 2 | 5 | 64 · 5 ms | 40 · under 1 ms | 24 · under 1 ms |
| 2 | 20 | refused (2,097,152) | 760 · under 1 ms | 242 · under 1 ms |
| 2 | 50 | refused (2.3e+15) | 4,900 · 3 ms | 1,352 · 1 ms |
| 3 | 5 | 486 · 4 ms | 450 · under 1 ms | 240 · under 1 ms |
| 3 | 20 | refused (7.0e+9) | 119,700 · 5 ms | 18,723 · 1 ms |
| 3 | 50 | refused (1.4e+24) | too large (4,685,625) | 522,918 · 65 ms |
| 5 | 5 | 6,250 · 4 ms | 12,250 · under 1 ms | 6,300 · under 1 ms |
| 5 | 20 | refused (1.9e+14) | too large (3.2e+8) | too large (2.2e+7) |
| 5 | 50 | refused (1.8e+35) | too large (4.0e+11) | too large (1.5e+10) |

Every answer that was calculated is within 4e-7 of the right one.

**The most rows that fit the limit** (up to 100 were tried; 4,194,304 cells is the limit with 8 GB for Java):

| States | Table, 2 GB | Table, 8 GB | All counts, 2 GB | All counts, 8 GB | Smallest, 2 GB | Smallest, 8 GB |
|---|---|---|---|---|---|---|
| 2 | 19 | 21 | 100 or more | 100 or more | 100 or more | 100 or more |
| 3 | 11 | 13 | 34 | 48 | 60 | 86 |
| 4 | 9 | 10 | 14 | 17 | 21 | 27 |
| 5 | 8 | 9 | 9 | 11 | 12 | 15 |

The largest tables that fit 2 GB took 0.4 s (2 states, 19 rows), 0.1 s (3 states, 11 rows) and 0.1 s (5 states, 8 rows).

How to read it:

* **The times can't be compared across the columns.** The table's is a whole question to UnBBayes, building the table included. The chains' is
  only the compiling of a finished network; a real chain would also have to be built.
* **The sizes are for a `MODE` parent alone.** Without a helper node, each other parent of the same node multiplies the table by its number of
  states. With a **helper node** that holds only the most common value, as `ANY` has, the other parents don't touch the large table. The helper
  also needs a state *none*, so its table has (states + 1) × states^rows cells: up to one row fewer fits than in the table above.
* **A variable that all the rows depend on** multiplies the cliques of the table and of a chain.
* **A known value costs a chain almost nothing,** because it only adds to a count. In the table a known row takes its full place.
* These three points are reasoned, not measured.
* The times are from an Apple M5 Max; the sizes are the same everywhere.

To measure again: `mvn test -f modules/pom.xml -pl unbbayes.learning.mebn -am -Dtest=ModeSizeTest -Dsurefire.failIfNoSpecifiedTests=false
-Dmode.size.out=FILE.md` (about 5 seconds, without a window).

## Decision record: `MODE`

* **Decision.** `MODE` stays **not exported** in 0.2.0. A theory with a `MODE` family is exported with `approximated: true`, the family listed.
* **Why.** `MODE` is the most frequent state among c related instances. `CARDINALITY` can express it for two states (the table above) but
  (a) a script over the instances is tabulated over r^c columns, with the cost of the `ANY` over the instances (exponential in c), (b) there is
  no chain for it: the chain option is for a Boolean OR, and a count is not a Boolean OR, and (c) for r > 2 the script is a comparison
  of r counts per state. An exact `MODE` for r = 2 up to about 20 instances is possible (the "MODE" rows); beyond that it is not.
* **What would change it.** A function plug-in for UnBBayes' compiler (a `MODE` over the instances computed without tabulating them), or a
  counting helper chain (a node per instance that adds a count, with a bounded count). The chain's size has been measured since, for 0.4.0,
  but UnBBayes doesn't have it yet: see the section above. `MODE` is not in the hypotheses H1 to H9 as supported, so nothing blocks 0.2.0.
