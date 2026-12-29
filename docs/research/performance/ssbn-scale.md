# How large situation-specific networks get, and what makes them slow

**Status:** Draft — **Issue:** [#1218](https://github.com/UnBBayes/unbbayes/issues/1218) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-24 —
**Code:** [`LaskeySSBNGenerator`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/laskeyalgorithm/LaskeySSBNGenerator.java),
[`Compiler`](https://github.com/UnBBayes/unbbayes/blob/main/modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/compiler/Compiler.java) —
**Data and harness:** [`ssbn-scale/`](https://github.com/UnBBayes/unbbayes/tree/main/docs/research/performance/ssbn-scale)

## Summary

To answer a query, a MEBN model builds an ordinary Bayesian network for it: the **situation-specific Bayesian network
(SSBN)**. We measured how it grows with the number of entities on two shipped models, StarTrek and procurement fraud, and
on a small synthetic one.

1. **One table causes the growth.** When a node depends on "any ship" or "any related pair", it gets one parent per
   instance, and its table doubles with each parent (18 times larger per ship in StarTrek). At 24 parents a query takes 25 to
   72 s, and at 6 ships 83 s and 4.2 GB.
2. **The time goes into that table:** filling it, then compiling the network that holds it. Grounding and the knowledge
   base didn't show up as a hot spot at these sizes.
3. **A chain removes the growth and keeps the exact answer.** MEBN 1.24.0 builds such chains from the script where a table
   is too large. With them, 24 parents take about 0.1 s, 100 parents under 0.2 s and 24 ships about 0.3 s. Chains that we wrote
   by hand take about as long.
4. **Lifted inference isn't the next step.** With chains, a query with 24 ships takes about 0.3 s
   in all.

**Recommendation:** build chains from the script, before any full table exists. This is done for scripts whose conditions are
all over the same variables ([#2593](https://github.com/UnBBayes/unbbayes/issues/2593)); the other scripts are next
([#3227](https://github.com/UnBBayes/unbbayes/issues/3227)). See [Candidates, ranked](#candidates-ranked).

## The problem

A script such as *if any ship is a Cardassian with harm potential, danger is high* reads every ship. Today's compiler turns it
into one table with a column for each combination of the parents' states:

| Model | Query node | Parents per instance | Growth of the table |
|---|---|---|---|
| Synthetic OR (`or.ubf`) | `OR(a)` | 1 Boolean | ×2 per parent |
| Procurement fraud (v03) | `hasMemberRelatedToParticipant` | 1 Boolean per person and committee member | ×2 per pair |
| StarTrek | `DangerToSelf` | species (6 states) and harm potential (3 states) | ×18 per ship |

But the script never needs all of those columns. To know whether *any* ship is dangerous, it's enough to go through the ships
one by one and remember "yes so far" or "not yet". To count up to 4, it's enough to remember the count. A **chain** is that
memory written as nodes: each link reads one parent and the previous link.

```mermaid
flowchart LR
  subgraph today["Today: one table, 2^(N+1) cells"]
    A1[P1] --> Q1[any]
    A2[P2] --> Q1
    A3[P3] --> Q1
    A4[P4] --> Q1
  end
  subgraph chain["Chain: 8 cells per link"]
    B1[P1] --> C2[any of 1-2]
    B2[P2] --> C2
    C2 --> C3[any of 1-3]
    B3[P3] --> C3
    C3 --> Q2[any]
    B4[P4] --> Q2
  end
```

Splitting a node this way is a known idea. What we wanted to know is how much it saves on UnBBayes's own models.

## Measurements

### Setup

- **Four ways to answer the same query:** the generator with full tables, called *today's* on this page; the same with the noisy-MAX
  plug-in, which recognises an OR after its table is built; a chain written by hand from the script, whose other nodes come from
  today's generator; and the chains that MEBN 1.24.0 builds from the script. By default it builds them only where a table is over the
  limit. Here it built one wherever it could, so that small sizes can be compared too.
- **Machine:** Apple M5 Max, 128 GB, Java 21, heap of 8 GB (10 GB for StarTrek with 6 ships).
- **Two sets of runs.** The first is of the synthetic OR and procurement, with main at `8b1e2d88d` (23 December). The second, of
  24 December, has all of StarTrek and the chains built from the script, and repeats today's generator beside them. Its code is that of
  [#3276](https://github.com/UnBBayes/unbbayes/pull/3276), which switched the chains on, with the fix of
  [#3311](https://github.com/UnBBayes/unbbayes/issues/3311). The noisy-MAX plug-in in it is the released one.
  The machine was also doing other work, so times of different sets shouldn't be compared.
- **Why StarTrek was measured again:** loading a knowledge base used to change the order of the time steps. With the fix,
  the same question needs fewer nodes: 12 instead of 18 with 2 ships. An earlier version of this page had the old numbers.
- **One JVM per point,** after three warm-up runs at the smallest size. Times are medians of 3 runs, or one run for the slow
  points: 20 or more parents and 5 or more ships, without a chain.
- **The size limits were off.** By default, UnBBayes refuses the large cases and says why, instead of running out of
  memory.
- **Times include** loading the model, the knowledge base, grounding, tables and compiling.
- **To repeat:** `docs/research/performance/ssbn-scale/run.sh startrek default 4 warm` gives one point, and `sweep.sh` all of
  them. `tables.py` prints the tables below from [`runs.csv`](ssbn-scale/runs.csv).

### Size, time and memory

Each cell reads: today / noisy-MAX / chain written by hand. N is the number of parents, or of ships in StarTrek.

| Model | N | Largest clique (cells) | Time (ms) | Heap (MB) |
|---|---|---|---|---|
| Synthetic OR | 8 | 512 / 8 / 8 | 45 / 43 / 40 | 81 / 81 / 81 |
| Synthetic OR | 16 | 131,072 / 8 / 8 | 236 / 187 / 51 | 227 / 241 / 81 |
| Synthetic OR | 20 | 2,097,152 / 8 / 8 | 2,098 / 1,135 / 56 | 800 / 715 / 95 |
| Synthetic OR | 24 | 33,554,432 / 8 / 8 | 53,084 / 16,338 / 55 | 1,662 / 1,016 / 85 |
| Procurement | 8 | 512 / 8 / 8 | 56 / 56 / 50 | 145 / 120 / 144 |
| Procurement | 16 | 131,072 / 8 / 8 | 232 / 195 / 65 | 280 / 292 / 124 |
| Procurement | 20 | 2,097,152 / 8 / 8 | 2,691 / 1,230 / 66 | 791 / 706 / 144 |
| Procurement | 24 | 33,554,432 / 8 / 8 | 71,643 / 18,593 / 67 | 1,673 / 1,003 / 144 |
| StarTrek | 2 | 1,296 / 1,296 / 3,380 | 70 / 114 / 83 | 110 / 100 / 100 |
| StarTrek | 4 | 419,904 / 419,904 / 84,500 | 348 / 387 / 92 | 197 / 217 / 102 |
| StarTrek | 5 | 7,558,272 / 7,558,272 / 84,500 | 3,606 / 3,892 / 89 | 922 / 915 / 119 |
| StarTrek | 6 | 136,048,896 / not run / 84,500 | 83,208 / not run / 102 | 4,190 / not run / 100 |
| StarTrek (answers: see below) | 24 | not run / not run / 84,500 | not run / not run / 212 | not run / not run / 136 |

- **Noisy-MAX makes the clique small but not the time.** It builds the full table before it can recognise the pattern. It
  doesn't apply to StarTrek, whose script counts.
- **A small model doesn't need a chain.** With 2 ships the chain's table is larger than today's (3,380 cells against 1,296).
- **StarTrek's largest clique stays at 84,500 cells from 3 ships on.** Each link has 26 states: which clause has matched so far, and a
  count that stops where the script's `MIN` stops changing. All ships also share two zone nodes with 5 states each, and the
  chain has to carry those too: 26 × 26 × 5 × 5 × 5.

### With the chains that MEBN 1.24.0 builds

All from the second set of runs. Each cell reads: today / chain built from the script. The times include deriving the chain.

| Model | N | Largest clique (cells) | Time (ms) | Heap (MB) |
|---|---|---|---|---|
| Synthetic OR | 8 | 512 / 8 | 102 / 57 | 103 / 79 |
| Synthetic OR | 16 | 131,072 / 8 | 348 / 56 | 116 / 82 |
| Synthetic OR | 20 | 2,097,152 / 8 | 2,577 / 87 | 817 / 132 |
| Synthetic OR | 24 | 33,554,432 / 8 | 32,650 / 58 | 1,747 / 154 |
| Synthetic OR | 100 | not run / 8 | not run / 136 | not run / 153 |
| Procurement | 8 | 512 / 8 | 85 / 111 | 103 / 91 |
| Procurement | 16 | 131,072 / 8 | 412 / 125 | 195 / 109 |
| Procurement | 20 | 2,097,152 / 8 | 2,024 / 137 | 822 / 92 |
| Procurement | 24 | 33,554,432 / 8 | 24,673 / 126 | 1,635 / 103 |
| Procurement | 100 | not run / 8 | not run / 181 | not run / 123 |
| StarTrek | 2 | 1,296 / 15,625 | 70 / 121 | 110 / 110 |
| StarTrek | 3 | 23,328 / 5,000 | 88 / 120 | 103 / 107 |
| StarTrek | 4 | 419,904 / 11,000 | 348 / 126 | 197 / 111 |
| StarTrek | 5 | 7,558,272 / 19,250 | 3,606 / 118 | 922 / 121 |
| StarTrek | 6 | 136,048,896 / 28,000 | 83,208 / 173 | 4,190 / 109 |
| StarTrek | 12 | not run / 84,500 | not run / 337 | not run / 132 |
| StarTrek | 24 | not run / 84,500 | not run / 274 | not run / 188 |

- **The time hardly grows with the parents:** from 24 to 100 parents, the synthetic OR goes from 58 to 136 ms and procurement from 126 to 181 ms.
  Today's table with 100 parents would have 2<sup>101</sup> cells.
- **Small models gain little or nothing.** With 8 parents, or up to 3 ships, the two take about the same: within about 50 ms, in either
  direction. By default MEBN builds a chain only where a table is over the limit.
- **On StarTrek the engine's chain is about as good as ours.** It has the same largest clique at 12 and 24 ships, a smaller one
  from 3 to 6, and a larger one at 2. It takes 0.3 s with 24 ships, and ours 0.2 s.

### Where the time goes

Share of the samples of a Java Flight Recorder profile, main thread:

| Run | Filling the table | Compiling the network | Grounding and knowledge base |
|---|---|---|---|
| Synthetic OR, 20 parents | 25% | 59% | no sampled hot spot |
| Procurement, 20 parents | 24% | 51% | no sampled hot spot |
| StarTrek, 5 ships | 70% | 21% | no sampled hot spot |

The rest is loading, starting Java, and the harness's own evidence step.

The shares are from the first set of runs, with the old StarTrek networks.

With a chain the picture turns around. Almost all the time now goes to what comes *before* the tables:

| Ships | Nodes | Up to the grounded network (ms) | Chain and junction tree (ms) |
|---|---|---|---|
| 2 | 16 | 81 | 2 |
| 6 | 40 | 90 | 12 |
| 12 | 76 | 136 | 31 |
| 24 | 148 | 165 | 47 |

These rows are the second set, with the chains written by hand. The first column includes loading
the model and the knowledge base, so it isn't grounding alone.

### Are the answers the same?

We compared the query node's probabilities, and one parent's after evidence on the query node. These are the largest differences
from today's generator, over all sizes that both could answer:

| Model | Chain written by hand | Chain built from the script |
|---|---|---|
| Synthetic OR | 0 | 0 |
| Procurement | 1.0e-6 | 9.0e-7 |
| StarTrek | 5.0e-7 | 2.6e-7 |

That is `float` rounding.

- **The real check at 24 parents is procurement,** whose answers there are 0.026 and 0.042. The synthetic OR's parents are 50/50,
  so with many of them the answer is almost surely "yes" whatever the method does.
- **StarTrek above 6 ships can't be compared with today's generator,** which can't build the table. The two kinds of chain, made
  independently, agree there within 4.2e-07, up to 24 ships.
- **With 100 parents there is nothing to compare with.** Those rows give size and time only.

## Would lifted inference help?

**Lifted inference** reasons about interchangeable entities as a group instead of one by one. The usual references are Poole (2003),
de Salvo Braz et al. (2005), Milch et al. (2008) and Van den Broeck et al. (2011). We didn't read or test their methods
for this study, so this is a judgement from our measurements:

- **The growth we measured comes from one table, and a chain is enough to remove it.** A chain needs only an ordinary junction
  tree, so every engine and display keeps working.
- **There is little to save at these sizes.** With chains, a query with 24 ships takes about 0.3 s in all, loading included. So
  there is little to save, whichever part a new engine would speed up.
- **Findings make entities different.** As far as we know, once each ship has its own sensor report, the ships are no longer
  interchangeable. A chain doesn't need them to be.
- **It could matter for hundreds or thousands of entities,** where grounding itself becomes the cost. We didn't measure that.

## Candidates, ranked

As in the [inference study](inference-performance.md), a change is worth building only if it pays where the time goes, and each
one has a check that would prove it.

| # | Change | What it would buy | Risk | Check that would prove it |
|---|---|---|---|---|
| 1 | **Build chains from the script,** before any full table exists ([#2593](https://github.com/UnBBayes/unbbayes/issues/2593)) | Removes the exponential growth for `any`, `all` and capped counts | Scripts whose conditions are over different variables get no chain yet ([#3227](https://github.com/UnBBayes/unbbayes/issues/3227)). A chain is larger for few entities, so it is used only where the table is over the budget | Same answers as the full table within 1e-6 on every example, and a smaller largest clique |
| 2 | **Fill and compile the same table faster.** Filling was already made faster in [#2670](https://github.com/UnBBayes/unbbayes/issues/2670), which all these measurements include; [#2910](https://github.com/UnBBayes/unbbayes/pull/2910) (filling) and [#2909](https://github.com/UnBBayes/unbbayes/pull/2909) (compiling) are only in the second set. There, 24 parents take 33 and 25 s, and 53 and 72 s in the first set; these are single runs from different days, so they only hint at the gain | Even if both steps took no time: at the sizes we profiled, at most 11× on StarTrek (5 ships) and 4 to 6× on the ORs (20 parents). The limit rises with N, but the growth stays: from 4 ships on, one more costs 10 to 23× | Low: the same table | Bit-identical tables, and the time before and after |
| 3 | **Lifted inference** | Little at the sizes measured | High: a new engine | First, a profile with hundreds of entities in which grounding dominates and the entities are interchangeable |

Recognising an OR *after* building its table, as noisy-MAX does, isn't on the list, because the cost has already been paid by
then.

## Limits

- **The engine builds chains only for some scripts:** those whose conditions are all over the same variables. The three models here are of
  that kind.
- **`mean`, `mode` and sums of many different values aren't covered.** What a chain would have to remember can grow with N.
- **At most 100 parents and 24 ships.** The PR-OWL 2 path, with its OWL reasoner, wasn't measured.
- **Other work ran on the machine at the same time,** and the slow points are single runs. The differences reported here are
  far larger than that noise, but small differences between times mean nothing.
- **Heap** adds up each memory pool's peak, so it is an upper bound.
- **Procurement is version 03,** because version 04's stored case has no knowledge base. The query node's script is the same in
  both.

## References

The four papers on lifted inference are listed with their details in
[What would make MEBN and PR-OWL 2 widely used](../strategy/mebn-adoption.md#references).
How the SSBN is built is explained in [Building the situation-specific Bayesian network](../algorithms/ssbn-construction.md).
