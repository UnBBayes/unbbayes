# Where inference spends its time, and what a GPU would buy

**Status:** Draft — **Issue:** [#807](https://github.com/UnBBayes/unbbayes/issues/807) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804), related to
[#274](https://github.com/UnBBayes/unbbayes/issues/274)) — **Updated:** 2026-12-06 —
**Code:** [`JunctionTree`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java),
[`PotentialTable`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java),
[`ProbabilisticTable`](../../../src/main/java/unbbayes/prs/bn/ProbabilisticTable.java),
[`AMonteCarloSampling`](../../../src/main/java/unbbayes/simulation/montecarlo/sampling/AMonteCarloSampling.java),
[`IterativeSecondOrderJunctionTreeAlgorithm`](../../../src/main/java/unbbayes/prs/bn/IterativeSecondOrderJunctionTreeAlgorithm.java),
[`ExactEvaluation`](../../../src/main/java/unbbayes/evaluation/ExactEvaluation.java) —
**Benchmarks:** [`tools/bench/`](../../../tools/bench/README.md)

## Summary

We timed the junction tree, likelihood weighting, the second-order junction tree and the exact
evaluation on 9 networks, from Asia (40 clique cells) to synthetic networks with 100 million clique
cells, profiled them with Java Flight Recorder, and built small prototypes of each optimisation
outside the code base: a "flat" junction tree on primitive arrays, threads, the Java Vector API, and
PyTorch on the Apple GPU (MPS) as a proxy for a GPU port.

The data say:

1. **The CPU code leaves most of the machine unused.** The same Hugin propagation on primitive arrays
   with precomputed index maps is **2.7–8.8× faster on one core** than `JunctionTree` and gives the
   same marginals (max difference 3.5·10⁻⁵ up to 860,000 cells). Run on 18 cores over a batch of
   evidence cases, it is **34–106× faster** than UnBBayes on one core.
2. **Sampling is dominated by bookkeeping, not arithmetic.** The likelihood-weighting sampler looks
   up each node's parents by name on every sample; a sampler with precomputed parent strides is
   **11–55× faster on one core** and **140–675× faster on 18 cores**.
3. **Two algorithms redo work they do not need.** The exact evaluation recompiles the network three
   times per row of its table (440 µs per row on AirID); the second-order algorithm recompiles the
   network at each of its iterations (about half of each iteration on Alarm).
4. **Propagation is not safe to run in parallel today**
   ([#816](https://github.com/UnBBayes/unbbayes/issues/816)): with the static temporary tables on,
   8 threads gave wrong marginals and hundreds of thousands of exceptions. With them off it is
   correct, about 6.5× faster on 8 threads, and costs 8–16 % on one thread. A related static buffer makes
   Alarm **228× slower** once any table of 2²⁴ cells has been marginalised in the same JVM.
5. **On this Mac, the GPU proxy never beat the multi-threaded CPU prototype.** Batched junction-tree
   propagation on MPS beat one CPU core by 1.8–2.5× from 256–1,024 cases per batch on networks of
   37,000 cells or more, but lost to 18 cores by 4–29×. Batched likelihood weighting on MPS lost to
   18 cores by 2–2.6×. For single queries the GPU loses everywhere.

So the order of work is: fix the CPU kernels and the redundant work, make propagation thread-safe,
then use threads (batches of evidence cases, samples, second-order iterations). A GPU port is not
worth its cost on Apple silicon; it stays a question for very large batches on discrete GPUs, which
we could not measure. The ranked list is in [Candidates, ranked](#candidates-ranked).

## The problem

Which parts of inference take the time, for which networks and workloads, and which of four
options would pay: (a) better single-thread Java, (b) threads, (c) SIMD, (d) a GPU.

Notation: a clique table has *T* cells (the product of its variables' state counts); a
separator has *S* cells. A *case* is one set of findings with the marginals of every node after
propagation; a *batch* is *B* independent cases on the same network. *n* is a number of samples.

## The theory

The junction tree's cost is the size of its tables. One Hugin message from clique *C* to clique
*D* through separator *S* (Jensen, Lauritzen and Olesen 1990) does three things:

1. **Marginalise:** sum *C* onto *S* (*T*<sub>C</sub> additions, scattered into *S*).
2. **Divide:** the new separator by the old one (*S* divisions).
3. **Multiply:** each cell of *D* by its separator cell's ratio (*T*<sub>D</sub> multiplications,
   gathered from *S*).

A full propagation (collect to the root, then distribute) sends two messages per separator, so it
touches every clique cell about four times; then each node's marginal is summed out of the smallest
table that holds it. That is about one floating-point operation per 4-byte load: the kernels are
**memory-bound**, and their speed depends on how predictably they walk memory, not on arithmetic.
The map from a clique cell to its separator cell is fixed once the tree is built, so it can be
computed once and reused.

What can run in parallel:

- **Cells of one table:** every cell is independent (the scatter in step 1 needs per-thread
  partial sums). Pays only for large tables.
- **Cliques:** messages to the same parent from different children are independent (Kozlov and
  Singh 1994; Xia and Prasanna 2010). The bound is *work/span*: the total message work over the
  work on the heaviest root-to-leaf path.
- **Cases:** independent evidence cases share the structure and the initial tables and nothing else:
  embarrassingly parallel, and the natural shape for a GPU (one batch dimension).
- **Samples** (likelihood weighting, Fung and Chang 1990; Shachter and Peot 1990) and
  **second-order iterations** are independent too.

A GPU wins when the work per launch is large enough to hide launch latency and when data does not
have to be copied for each call. On Apple silicon the CPU and GPU share memory, so copies are cheaper
than on a discrete card, but the GPU's bandwidth advantage is also smaller.

## Measurements

This section takes the place of the worked example of the algorithm-note template.

### Setup

- **Machine:** Apple M5 Max (18 cores: 6 performance, 12 efficiency, as reported by `sysctl`),
  128 GB, macOS 27.2.
- **Java:** Temurin 21.0.13, run with `-Xms4g -Xmx16g` and default flags otherwise (G1); a
  window-placement Java agent was loaded on the machine (it only moves windows; nothing here opens
  one). The core targets Java 8 but was measured on JDK 21 only.
- **Python:** 3.12, PyTorch 2.15.0, NumPy 2.5.5 through `uv`.
- **Method:** each workload warms up for at least 1 s; calls shorter than 20 ms are repeated inside
  a sample; the tables give the **median** of 3–7 samples, and the CSV files hold min and max. Runs
  were sequential on an otherwise idle machine. Repeating a run moved medians by up to ~25 % for the
  largest networks (for example `syn-n200-k3-p3-w8-s1`: 37.0 ms per case in `jt.csv`, 46.7 ms in a
  later run in `other.csv`), so treat differences under 1.3× as noise.
- **Commands:** everything comes from [`tools/bench/sweep-jt.sh`](../../../tools/bench/sweep-jt.sh),
  [`sweep-other.sh`](../../../tools/bench/sweep-other.sh),
  [`sweep-statics.sh`](../../../tools/bench/sweep-statics.sh), the JFR commands and
  `VectorBench`/`gpu_proxy.py` commands in [`tools/bench/README.md`](../../../tools/bench/README.md).
  The raw results are in [`data/`](data/jt.csv) next to this page: `jt.csv`, `other.csv`,
  `vector.csv`, `gpu-kernel.csv`, `gpu-jt.csv`, `gpu-lw.csv`, the `*-notes.txt` files (structure and
  correctness checks) and `profile-*.txt` (JFR).

### Workloads

| Network | Nodes | Cliques | Largest clique (cells) | All clique cells | Source |
|---|---:|---:|---:|---:|---|
| `asia` | 8 | 6 | 8 | 40 | `examples/bn/net` |
| `alarm` | 37 | 27 | 144 | 1,065 | `examples/bn/net` |
| `AirID_2009_new3_rnc` | 11 | 6 | 1,080 | 3,326 | `examples/bn/dne` |
| `syn-n100-k2-p3-w6-s1` | 100 | 80 | 128 | 6,032 | synthetic |
| `syn-n200-k2-p3-w8-s1` | 200 | 145 | 2,048 | 37,200 | synthetic |
| `Pathfinder` | 135 | 118 | 10,395 | 178,741 | `examples/bn/net` |
| `syn-n400-k2-p3-w12-s1` | 400 | 268 | 65,536 | 859,232 | synthetic |
| `syn-n200-k3-p3-w8-s1` | 200 | 143 | 177,147 | 1,786,293 | synthetic |
| `syn-n200-k3-p3-w10-s1` | 200 | 144 | 531,441 | 6,246,234 | synthetic |
| `syn-n200-k3-p3-w12-s1` | 200 | 129 | 14,348,907 | 99,879,399 | synthetic |

Synthetic networks (`syn-nN-kK-pP-wW-sS`): *N* nodes with *K* states; node *i* takes up to *P*
parents among the *W* nodes before it, so *W* bounds the treewidth; CPT columns are drawn from a flat
Dirichlet with seed *S*. `mildew3` and `car_buyer` are influence diagrams and were left out of the
batch runs. Command: `tools/bench/run.sh stats <network>...` (also printed at the top of each `jt`
run, in `data/jt-notes.txt`).

### Junction tree: the phases of one query

`compile` is a fresh `JunctionTreeAlgorithm.run()` (moralise, triangulate, build, initialise);
`reset+consistency` is `reset()` plus one full collect/distribute (`JunctionTree.consistency()`);
`updateMarginals` recomputes every node's marginal; `1 finding` is `reset`, one finding,
`propagate()`. Medians in ms. Command: `tools/bench/sweep-jt.sh` (`jt` lines), data in `jt.csv`.

| Network | compile | reset+consistency | updateMarginals | 1 finding |
|---|---:|---:|---:|---:|
| `asia` | 0.009 | 0.002 | 0.0004 | 0.003 |
| `alarm` | 0.092 | 0.026 | 0.004 | 0.033 |
| `AirID` | 0.089 | 0.037 | 0.012 | 0.051 |
| `syn-n200-k2-p3-w8` | 3.9 | 0.83 | 0.14 | 1.05 |
| `Pathfinder` | 8.0 | 5.5 | 0.42 | 6.1 |
| `syn-n400-k2-p3-w12` | 44 | 24 | 1.0 | 26 |
| `syn-n200-k3-p3-w8` | 50 | 35 | 2.0 | 37 |
| `syn-n200-k3-p3-w10` | 168 | 125 | 3.9 | 129 |
| `syn-n200-k3-p3-w12` | 4,909 | 4,315 | 53 | 4,521 |

After JIT warm-up a single query on any example network takes well under 10 ms, and compilation
costs about 1–3 propagations. For an interactive single query there is nothing to win: the time
that matters is the user's. The cost starts to matter when queries come in batches (evaluation,
sensitivity, second order, a server answering many users) or when cliques reach millions of cells.

### Junction tree: batches of evidence cases

Each case: 3 findings drawn by forward sampling (so every case has non-zero probability), then the
marginals of every node. *UnBBayes* is the public API, one thread. *Flat* is the prototype in
`InferenceBench.FlatJT`: the same Hugin scheme in `float`, with each clique's and separator's table
in a `float[]` and an `int[]` index map from each clique cell to its separator cell, built once.
Microseconds per case. Command: `tools/bench/sweep-jt.sh` (`batch-seq`, `batch-flat-*`), data in
`jt.csv`.

| Network | UnBBayes | Flat, 1 thread | Flat, 1 thread, no marginals | Flat, 8 threads | Flat, 18 threads | 1 thread vs UnBBayes | 18 threads vs UnBBayes |
|---|---:|---:|---:|---:|---:|---:|---:|
| `asia` | 2.65 | 0.32 | 0.24 | 0.09 | 0.08 | 8.3× | 34× |
| `alarm` | 34.6 | 6.1 | 4.6 | 0.98 | 0.68 | 5.7× | 51× |
| `AirID` | 52.0 | 19.1 | 15.0 | 3.07 | 1.48 | 2.7× | 35× |
| `syn-n100-k2-p3-w6` | 182 | 22.3 | 13.3 | 4.2 | 2.1 | 8.2× | 86× |
| `syn-n200-k2-p3-w8` | 1,055 | 141 | 95 | 21.6 | 10.9 | 7.5× | 97× |
| `Pathfinder` | 6,018 | 1,167 | 710 | 168 | 107 | 5.2× | 56× |
| `syn-n400-k2-p3-w12` | 27,178 | 3,073 | 2,798 | 467 | 257 | 8.8× | 106× |
| `syn-n200-k3-p3-w8` | 36,956 | 8,844 | 7,511 | 1,267 | 850 | 4.2× | 43× |
| `syn-n200-k3-p3-w10` | 128,996 | 30,156 | 27,776 | 6,625 | 3,570 | 4.3× | 36× |
| `syn-n200-k3-p3-w12` | 4,416,878 | 506,153 | 499,895 | — | 261,698 (2 cases) | 8.7× | — |

Threads scale 8.4–13× on 18 cores (6 performance + 12 efficiency cores) once a batch has enough
cases; `asia` is too small to scale. The marginal step is 20–40 % of the flat time on small networks
(it allocates per node), so it is worth optimising too.

**Correctness.** The flat marginals were compared with UnBBayes' on the first 50 cases (fewer for
the three largest networks): max absolute difference 2.4·10⁻⁷ (Asia) to 3.5·10⁻⁵ (860,000 cells),
2.1·10⁻⁴ at 6.2 million cells, and **0.034 at 100 million cells** (`data/jt-notes.txt`). Both sides
use `float`; UnBBayes' `PotentialTable.normalize()` and the flat scatter both accumulate in `float`,
so with 14 million cells per clique the rounding of long sums is the likely cause. We did not check
which side is closer to the exact value; a double-precision reference would settle it.

**Parallel cliques.** `FlatJT.workOverSpan()` bounds the speedup of running cliques at the same depth
at once: 1.25–3.75 for all networks except Pathfinder (33). Most junction trees here are long
chains, so per-case parallelism (batches) or per-cell parallelism (large tables) give more.

### UnBBayes itself on several threads (#816)

`par`: 8 threads, one network copy and one `JunctionTreeAlgorithm` per thread, each case checked
against the same case run on one thread. `seq`: one thread, one JVM per setting. "Statics" are the
three static temporaries used by propagation:
`ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone`,
`JunctionTree.setToUseSingletonListsInAbsorb` and
`PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT`, all on by default. Commands:
`run.sh par <net> N 3 8 true|false`, `tools/bench/sweep-statics.sh`; data in `other.csv` and
`other-notes.txt`.

| Network | Statics | Threads | µs per case | Result vs one thread |
|---|---|---:|---:|---|
| `alarm` | on | 8 | (1.19) | **wrong**: max difference 6.95, 815,367 exceptions over the warm-up and timed runs |
| `alarm` | off | 8 | 5.36 | identical (difference 0) |
| `alarm` | on | 1 | 32.7 | — |
| `alarm` | off | 1 | 38.0 | +16 % |
| `Pathfinder` | on | 8 | (433) | **wrong**: max difference 0.96, 3,744 exceptions over the same runs |
| `Pathfinder` | off | 8 | 910 | identical |
| `Pathfinder` | on | 1 | 6,047 | — |
| `Pathfinder` | off | 1 | 6,818 | +13 % |
| `syn-n200-k3-p3-w8` | on / off | 1 | 46,730 / 50,588 | +8 % |

With the statics on, threads corrupt each other's tables (a "difference" above 1 means values that
are not probabilities); the timings in brackets are meaningless because failed cases stop early.
With them off, UnBBayes is correct on 8 threads and 6.5× faster than one thread; turning them off
costs 8–16 % on one thread because each absorption then allocates its temporary tables.

**The static marginalisation buffer only grows.** `PotentialTable.sum()` clears its static
`boolean[]` over its whole length at every call. `run.sh pollute examples/bn/net/alarm.net 2000 24`
times Alarm before and after marginalising one table of 2²⁴ cells in the same JVM:
**32.8 → 7,467 µs per case (228× slower)**. Any session that once compiled a large network pays this
on every later propagation, of every network, until the JVM exits.

### Where the time goes (profiles)

JFR with `settings=profile`, then `jfr view hot-methods` and `jfr view allocation-by-class`.
Commands in [`tools/bench/README.md`](../../../tools/bench/README.md); output in `data/profile-*.txt`.
Share of execution samples:

| Workload | `fastOpTabProd` | `sumAux` | `sum` | `getValue(int)` | collections (`ArrayList`, `HashMap`) | other |
|---|---:|---:|---:|---:|---:|---:|
| Alarm, batch of cases | 27 % | 25 % | 10 % | — | ~15 % | 23 % |
| Pathfinder, batch of cases | 41 % | 36 % | 8 % | 10 % | <1 % | 5 % |
| `syn-n200-k3-p3-w8`, batch | 53 % | 35 % | 6 % | 1 % | <1 % | 5 % |
| AirID, exact evaluation | 31 % | 38 % | 4 % | 13 % | ~3 % | 11 % |

Allocation: on Alarm 46 % of allocated bytes are `Object[]` (array lists copied in `absorb` and in
the temporary clones), on the larger networks 50–86 % are `float[]` (table copies).

For likelihood weighting the profile (`profile-alarm-lw.txt`) mixes UnBBayes and the flat prototype,
which runs in the same command; among UnBBayes frames
`AMonteCarloSampling.getParentsIndexesInQueue` leads, then `getProbabilityMassFunction`,
`getCumulativeDistributionFunction` and `getState`, and the allocation is `double[]`, `int[]`,
`double[][]` and `ArrayList` created per node per sample. The second-order profile
(`profile-alarm-so.txt`) shows the propagation kernels plus compilation (`ArrayList.indexOf`,
`associateCliques`, `addVariable`) and the Dirichlet sampling (`cc.mallet...nextGamma`).

### Likelihood weighting

Two findings, all nodes sampled. *UnBBayes*: `LikelihoodWeightingSampling.start`. *Flat*:
`InferenceBench.FlatModel.lw`, the same algorithm with each node's parents and strides precomputed
and no allocation per sample. *Vectorised*: `gpu_proxy.py lw`, all samples of one node at a time
(NumPy, PyTorch CPU, PyTorch MPS), including bringing the weighted counts back to the host.
Microseconds per sample at the largest *n* measured (10⁶ for Java, 10⁷ for Python unless noted).
Commands: `sweep-other.sh` (`lw` lines), `gpu_proxy.py lw`; data in `other.csv` and `gpu-lw.csv`.

| Network | UnBBayes | Flat, 1 thread | Flat, 18 threads | NumPy | PyTorch CPU | PyTorch MPS |
|---|---:|---:|---:|---:|---:|---:|
| `asia` | 0.658 | 0.061 | 0.0046 | — | — | — |
| `alarm` | 4.54 | 0.361 | 0.0236 | 1.18 | 0.540 | 0.062 |
| `Pathfinder` | 24.1 (10⁵) | 1.45 (10⁵) | 0.113 (10⁵) | 6.19 | 1.71 | 0.260 (0.223 at 10⁶) |
| `syn-n400-k2-p3-w12` | 281 (10⁵) | 5.11 (10⁵) | 0.417 (10⁵) | — | — | — |

The UnBBayes cost per node grows with the network (0.08 µs per node per sample on Asia, 0.70 on the
400-node network) because finding a parent's position is a linear search by name. The flat sampler is
11–55× faster on one core and scales 12–15× on 18 cores. The MPS proxy beats one flat core about 6× at
10⁶–10⁷ samples (2.2× at 10⁵ on Alarm), but the 18-core CPU sampler is 2–2.6× faster than MPS.

**Correctness.** The flat sampler's estimates (2·10⁵ samples) are within 0.0009–0.0050 of the exact
marginals; the Python samplers within 0.0019–0.0033 (`other-notes.txt`, `gpu-notes.txt`). That is
the expected Monte Carlo error, not a bias test.

### Second-order junction tree

`IterativeSecondOrderJunctionTreeAlgorithm.propagate()`, seed 3; *compile* is one plain
`JunctionTreeAlgorithm.run()` on the same network. Command: `sweep-other.sh` (`so` lines), data in
`other.csv`.

| Network | Iterations | Time per iteration | One compilation | Compilation share |
|---|---:|---:|---:|---:|
| `N1N2N3_counts` | 100 | 2.5 µs | 1.8 µs | ~70 % |
| `Chest_Clinic_Learned_Dirichlet` | 100 | 11.0 µs | 6.1 µs | ~55 % |
| `alarm` | 100 | 188 µs | 94 µs | ~50 % |
| `Pathfinder` | 20 | 20.8 ms | 8.2 ms | ~40 % |

Each iteration samples new CPTs from their Dirichlet distributions and then calls `super.run()` in
`resampleCPTs`, which rebuilds the junction tree from scratch although only the numbers changed.
Re-initialising the clique tables from the new CPTs instead would roughly halve the time; the
iterations are then independent and could run on threads.

### Evaluation

AirID, target `TargetType`, evidence `UHRR_Confusion`, `ModulationFrequency`, `PRF`, global
confusion matrix only (`onlyGCM = true`). Command: `run.sh eval
examples/bn/dne/AirID_2009_new3_rnc.net TargetType UHRR_Confusion,ModulationFrequency,PRF 100000`;
data in `other.csv`.

| Evaluation | Time |
|---|---:|
| `FastLWApproximateEvaluation`, 10⁵ samples | 230 ms |
| `ExactEvaluation`, 6 × 6 × 10 × 9 = 3,240 rows | 1,426 ms (440 µs per row) |

For each row (one target state and one evidence configuration) `ExactEvaluation` compiles the
network three times and propagates 1 + (number of evidence nodes) times, and it computes P(e) again
for each of the six target states. One propagation per evidence configuration gives P(T | e) for
every target state and P(e) from the normalisation constant. *Estimate* from the measured costs: 540
configurations × 52 µs (one AirID case in UnBBayes) ≈ 28 ms, about 50× less; with the flat kernel on
18 cores, 540 × 1.5 µs ≈ 1 ms. With all five evidence nodes of `AirIDExactEvaluationTest`
(324,000 rows) the measured 440 µs per row gives about 2.4 minutes, against an estimated 3 s for one
propagation per configuration. These two estimates were not run.

### SIMD: the Java Vector API

`java --add-modules jdk.incubator.vector tools/bench/VectorBench.java`, data in `vector.csv`.
On this machine the preferred species is 128 bits (4 floats, NEON). Nanoseconds per cell, tables of
2²⁰ cells:

| Kernel | Scalar | Vector API | 18 threads |
|---|---:|---:|---:|
| gather-multiply (`clique[i] *= ratio[map[i]]`) | 0.71 | 5.29 (7× slower) | 0.27 |
| scatter-sum (`sep[map[i]] += clique[i]`) | 0.84 | — | — |
| block-sum (separator = slowest variables, contiguous) | 0.90 | 0.15 (6× faster) | — |
| broadcast-multiply (separator = slowest variables) | 0.17 | 0.19 (same) | — |

The Vector API helps only where the access is contiguous and the scalar loop cannot be vectorised
by the JIT (a float sum, which the JIT may not reorder). The general index-map gather has no
hardware gather on NEON and is much slower through the API. Threads on one table break even at about
2¹⁷ cells and reach 4.8× at 2²³ cells (0.15 vs 0.73 ns per cell). The API is still incubating in
JDK 21 and cannot be used from code that must run on Java 8 without a multi-release JAR.

### GPU proxy: PyTorch on MPS

`gpu_proxy.py kernel` times one batched absorb (scatter-add through an index map, divide, gather-
multiply) on tables of *T* cells and batches of *B*; `gpu_proxy.py jt` runs a whole batched
propagation, collect and distribute, on the exported junction trees, with all marginals copied back
to the host. Data in `gpu-kernel.csv` and `gpu-jt.csv`. The batched results match UnBBayes' marginals
to 8.4·10⁻⁷–8.8·10⁻⁶ on 20 cases per network (`gpu-notes.txt`).

One absorb, nanoseconds per cell (MPS with data already on the GPU; "+copy" includes sending both
tables and fetching the result):

| *T* × *B* | NumPy | PyTorch CPU | MPS | MPS + copy |
|---|---:|---:|---:|---:|
| 1,024 × 1 | 10.3 | 15.5 | 288 | 1,250 |
| 8,192 × 16 | 5.8 | 3.6 | 2.2 | 11.2 |
| 131,072 × 16 | 5.3 | 1.16 | 0.56 | 1.91 |
| 1,048,576 × 1 | 4.9 | 1.96 | 0.45 | 2.2 |
| 8,388,608 × 16 | — | 0.86 | 0.20 | 0.77 |

For comparison, the Java scalar kernels cost 0.7–0.9 ns per cell for each of gather and scatter on one
core, and the gather 0.15–0.27 ns per cell on 18 cores. MPS has a floor of about 0.1–0.3 ms per
kernel launch, so it needs about 10⁵ cells per launch to break even with the CPU, and the copy costs
more than the kernel unless the data stay on the GPU.

Whole batched propagation, microseconds per case at the best batch size measured:

| Network | MPS (batch) | PyTorch CPU (batch) | Flat Java, 1 thread | Flat Java, 18 threads | UnBBayes |
|---|---:|---:|---:|---:|---:|
| `alarm` | 19.5 (4,096) | 18.8 (4,096) | 6.1 | 0.68 | 34.6 |
| `syn-n200-k2-p3-w8` | 80 (4,096) | 164 (4,096) | 141 | 10.9 | 1,055 |
| `Pathfinder` | 474 (1,024) | 1,437 (256) | 1,167 | 107 | 6,018 |
| `syn-n200-k3-p3-w8` | 4,077 (64) | 5,205 (64) | 8,844 | 850 | 36,956 |

MPS beats one flat CPU core from about 256 cases per batch on Pathfinder (754 vs 1,167 µs) and about
1,024 on `syn-n200-k2-p3-w8`; on Alarm it never does. It never beats the flat prototype on 18 cores.
A single case on MPS costs 12 ms (Alarm) to 67 ms (`syn-n200-k3-p3-w8`), because each propagation
launches several kernels per separator.

This is a proxy, and it favours the CPU in one way: PyTorch launches one kernel per operation,
while a hand-written Metal or CUDA kernel could fuse the whole message (or the whole collect pass)
and avoid most launches. It favours the GPU in another: the CPU side of the comparison is a prototype
we wrote in an afternoon, with no SIMD. A fused kernel could perhaps reach the 0.2 ns-per-cell
bandwidth limit above for large batches, which is about what 18 CPU threads reach already.

## From theory to code

The hot methods, with why each is slow (links to `main`):

- [`JunctionTree.absorb`](../../../src/main/java/unbbayes/prs/bn/JunctionTree.java): marginalises
  the sending clique by copying its whole table into a temporary clone
  (`ProbabilisticTable.getTemporaryClone`) and then calling `removeVariable` once per variable not in
  the separator. Each removal is a full pass plus a compaction, so a clique with *k* extra variables
  costs about *k* passes instead of one. It also copies node lists (`addAll`, `removeAll`, an
  `ArrayList` of nodes per call) and finds the separator through a `HashMap` of sets. The temporaries
  are static ([#816](https://github.com/UnBBayes/unbbayes/issues/816)).
- [`PotentialTable.sum` / `sumAux`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java):
  sums out one variable by recursion over the variables (one call per cell at the last level), marks
  removed cells in a `boolean[]`, then compacts the array. The `boolean[]` is static, never shrinks,
  and is cleared over its whole length at every call (the 228× slowdown above). The cell sum goes
  through the `ISumOperation` interface (needed for max-product), which the JIT can usually inline
  but not vectorise.
- [`PotentialTable.opTab` / `fastOpTabProd`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java):
  multiplies the separator ratio into the receiving clique by recursion over variables, computing
  `variableList.get(c).getStatesSize()` and `tab.getValue(...)` (a virtual call) at every level. It
  finds each variable's position with `List.indexOf` on every call.
- [`ProbabilisticNode.marginal`](../../../src/main/java/unbbayes/prs/bn/ProbabilisticNode.java):
  per node, clones its smallest table and removes every other variable one at a time, like `absorb`.
- [`PotentialTable.normalize`](../../../src/main/java/unbbayes/prs/bn/PotentialTable.java): sums in
  `float` (a possible source of the 0.034 difference on the largest network).
- [`AMonteCarloSampling`](../../../src/main/java/unbbayes/simulation/montecarlo/sampling/AMonteCarloSampling.java)
  and [`LikelihoodWeightingSampling.simulate`](../../../src/main/java/unbbayes/simulation/likelihoodweighting/sampling/LikelihoodWeightingSampling.java):
  for every sample and every node, `getParentsIndexesInQueue` builds a boxed `List<Integer>` by
  searching the sampling queue for each parent **by name** (`getIndexInQueue`, a linear scan with
  `String.equals`); `getProbabilityMassFunction` allocates `double[]` and `int[]` and looks the
  parents up again with `indexOfVariable`; `getState` builds a `double[n][2]` cumulative table and
  scans it. None of this depends on the sample: all of it can be computed once per network.
- [`IterativeSecondOrderJunctionTreeAlgorithm.resampleCPTs`](../../../src/main/java/unbbayes/prs/bn/IterativeSecondOrderJunctionTreeAlgorithm.java):
  calls `super.run()` (a full compilation) at every iteration.
- [`ExactEvaluation.computeCM`](../../../src/main/java/unbbayes/evaluation/ExactEvaluation.java):
  `getProbTargetGivenEvidence`, `getEvidencesJointProbability` and `getTargetPriorProbability` each
  call `net.compile()`, once per row.

The prototype differs from the code in four ways only: tables are plain `float[]` with no lists of
nodes; the cell-to-separator map is an `int[]` built once per tree; marginalisation is one pass over
the clique, not one pass per removed variable; and nothing is allocated during propagation.

## Complexity and limits in practice

- **Single queries are cheap.** Below about 10⁵ clique cells a query takes under 1 ms in UnBBayes.
  Interactive use does not need any of this work.
- **The cost scales with total clique cells, as the theory says.** From `syn-n200-k2-p3-w8` (37,200
  cells) to `syn-n200-k3-p3-w12` (99.9 million) the time per case grows 4,200× for 2,700× more cells;
  the flat prototype costs 3.6–6.5 ns per clique cell per case on one core across the range.
- **Memory is the hard limit.** The 100-million-cell network needs about 400 MB per copy of its
  clique tables, and UnBBayes keeps the tables, a backup copy and temporaries; batches multiply this
  by the batch size. A GPU batch of *B* cases needs *B* copies, which is why the GPU runs above stop at
  64 cases for `syn-n200-k3-p3-w8`.
- **Break-even sizes measured here.** Threads over cells of one table: about 2¹⁷ cells. MPS over
  one CPU core for one absorb: about 10⁵ cells per launch with data resident. MPS over one CPU core
  for a batched propagation: 256–1,024 cases on networks of 37,000–180,000 cells. MPS over 18 cores:
  not reached in any run.

## Candidates, ranked

Ranked by (expected speedup × how often users hit the workload) / (effort + risk). Speedups are
measured on the prototypes unless marked *estimate*.

| # | Change | Where it pays | Speedup | Break-even | Effort | Risks | Check that would prove it |
|---|---|---|---|---|---|---|---|
| 1 | **Flat junction-tree kernels**: precomputed cell-to-separator index maps, one-pass marginalisation, no temporaries or list copies, in `JunctionTree`/`PotentialTable` | Every propagation: editor, text mode, server, and every algorithm built on the junction tree | 2.7–8.8× (one thread) | none: faster from Asia up | Medium | Plug-ins that override `absorb`, `sum` or `ISumOperation` (max-product, assets in the Markov engine), utility tables and decision nodes, virtual nodes for soft evidence; memory for index maps (one `int` per clique cell) | Marginals within the tolerance below on all core tests, all example networks and random networks; plug-in tests; `sweep-jt.sh` before and after |
| 2 | **Thread-safe propagation** (#816): per-tree temporaries instead of statics; fix the static marginalisation buffer | Any server or tool running two networks at once; prerequisite for 5–7 | Correctness; 228× on the polluted case; 6.5× on 8 threads | — | Low | 8–16 % single-thread cost if the statics are simply turned off (measured); none if buffers are per tree | `par` with statics off is identical to one thread (done here); a JUnit test with two threads |
| 3 | **Monte Carlo samplers with precomputed parents and strides** (`AMonteCarloSampling` and subclasses), then threads over samples | Evaluation in the editor (likelihood weighting), sampling from Java, Gibbs plug-in shares the base | 11–55× (one thread); 140–675× (18 threads) | 10⁴ samples for threads | Low–medium | The random stream changes, so seeded tests (WetGrass, AirID with seed 47) need new expected values from the exact evaluation, not from the old sampler; per-thread `Random` seeds | Estimates within a few standard errors of exact marginals over many seeds; the AirID PCC test |
| 4 | **Exact evaluation: one propagation per evidence configuration, no recompilation** | **Evaluate network** from Java, AirID-type studies | ~50× *estimate* (1.4 s → ~30 ms on the 3-evidence AirID run); then batch + threads | — | Low | The confusion matrix must not change | `AirIDExactEvaluationTest` (exact values) and the new run time |
| 5 | **Second order: compile once, re-initialise tables per iteration**, then iterations on threads | Second-order networks (count tables), sensitivity | ~2× *estimate* from the compile share; × threads | — | Medium | Virtual nodes and evidence re-entered after each recompilation; statistics per thread | Same means and standard deviations for a fixed seed (single thread); statistical agreement with threads |
| 6 | **Batch-of-cases API on threads** (each thread its own tree copy) | Evaluation, sensitivity, server batch queries, MCP tools, learning with missing data | 8.4–13× on 18 cores over the flat kernel; 6.5× on 8 threads with today's code (statics off) | ~100 cases | Medium | Memory: one copy of the tables per thread | `par`/`batch-flat-par` identical to sequential |
| 7 | **Threads inside one large table** and parallel cliques | Networks with cliques of 10⁵+ cells | up to 4.8× per table (2²³ cells); clique-level bound 1.25–3.75 (33 on Pathfinder) | ~2¹⁷ cells | Medium–high | Scatter needs per-thread partial sums; nondeterministic float sums unless the split is fixed | Same marginals with a fixed split; `VectorBench` |
| 8 | **SIMD (Vector API)** for contiguous reductions | Marginalisation when the summed variables are the fastest | 6× on block-sum; gather 7× slower | — | Medium | Incubating API, Java 8 target (needs a multi-release JAR), no hardware gather on NEON | `VectorBench` on x86 and ARM |
| 9 | **GPU** (batched propagation, batched sampling) | Very large batches of cases or samples | Proxy: beats 1 core 1.8–2.5× (≥256 cases, ≥37,000 cells) and about 6× for sampling; loses to 18 cores 2–29× | Not reached against 18 cores | High | Native code or a heavy dependency (licences must be LGPL-compatible), Java 8, float differences, device memory; Java routes on Apple silicon unverified (below) | A fused kernel beating #6 on the same batch, on the same machine, with the same marginals |

Learning (counting and scoring), the Gibbs plug-in, the incremental junction tree and the Markov
engine were not measured (see below); by their structure, counting over data rows is the same
embarrassingly parallel shape as #3 and #6.

### Java routes to a GPU (unverified)

None of these was tried; statements about support on Apple silicon are **unverified** and must be
checked against current documentation before any decision:

- **TornadoVM**: a JIT for Java to OpenCL, PTX (CUDA) and SPIR-V. Whether it runs on Apple-silicon
  GPUs, and through which backend, is unverified.
- **Aparapi**: Java to OpenCL. Apple has deprecated OpenCL on macOS; the project's current state is
  unverified.
- **JNI to Metal** (Objective-C or Swift) on macOS, or **JNI to CUDA** (for example JCuda) on Linux
  and Windows: works with Java 8, but needs native builds per platform.
- **Panama FFM** (the foreign function and memory API, final in Java 22): cleaner calls into Metal or
  CUDA, but not available to code that must run on Java 8.

Each of these adds a native or large dependency to an LGPL project; licence compatibility would need
checking.

## Correctness: what any optimisation must keep

- **Exact algorithms** (junction tree and anything built on it): every node's marginal within
  **10⁻⁵ absolute** of the current code for tables up to about 10⁶ cells, which the prototype met
  (worst 3.5·10⁻⁵ at 860,000 cells, so 10⁻⁵ is a target, 10⁻⁴ a hard limit). Larger tables need
  `double` accumulation, and the reference should then be a double-precision run, because the current
  `float` code may itself be off (the 0.034 above).
- **How to test:** run the existing core tests; compare all example networks and a few hundred
  random synthetic networks against the current code on random consistent evidence (forward-sampled
  findings, as `InferenceBench.cases` does); include hard, negative and soft evidence, influence
  diagrams, and plug-in algorithms that subclass `JunctionTree`; check the probability of evidence
  as well as marginals.
- **Samplers:** no bit-for-bit equality once the random stream changes. Test that estimates fall
  within a few standard errors of the exact marginals over many seeds, and re-derive seeded expected
  values from the exact evaluation.
- **Threads:** results identical to the single-thread run for the same cases (the `par` command
  checks this); float sums split across threads must use a fixed split to stay deterministic.

## Quick wins found on the CPU side (not fixed here)

1. Static temporaries in propagation make concurrent use wrong
   ([#816](https://github.com/UnBBayes/unbbayes/issues/816)); measured above.
2. `PotentialTable.sum()` clears its static `boolean[]` over its full, ever-growing length at every
   call: 228× slower Alarm after one 2²⁴-cell table.
3. `AMonteCarloSampling` looks parents up by name per node per sample, allocates four arrays and a
   list per node per sample, and builds a cumulative table to draw one state.
   `addToSamplingOrderQueue` also prints every node to `System.out` (currently unused).
4. `ExactEvaluation` compiles the network three times per row and recomputes P(e) for each target
   state.
5. `IterativeSecondOrderJunctionTreeAlgorithm` recompiles the network at every iteration.
6. `JunctionTree.absorb` and `ProbabilisticNode.marginal` marginalise one variable at a time with a
   full copy and compaction per variable.
7. `PotentialTable.normalize()` accumulates in `float`; on the 100-million-cell network the flat
   prototype and UnBBayes differ by 0.034. Worth a double-precision check.
8. In `JunctionTree.absorb`, the branch taken when `isUsingSafeOrdering` is true (the default) is the
   one whose comment says it is the *unsafe* fast copy. The results matched in every run here, so
   the variable orders agree in practice, but the name or the comment is inverted.

## What we could not measure

- **Learning** (`modules/unbbayes.learning`: counting and K2/BDeu scoring), the **Gibbs** sampling
  plug-in, the **incremental junction tree** and the **Markov engine**: not built or run for this
  study.
- **Discrete GPUs** (CUDA on Linux), where the GPU's bandwidth advantage over the CPU is larger than
  on Apple silicon; and a hand-written fused kernel (Metal or CUDA). The MPS numbers are a PyTorch
  proxy only.
- **Java 8 runtimes**: everything ran on JDK 21.
- **Garbage collection and memory** beyond the allocation profiles; energy use.
- Which side is right in the 0.034 difference on the largest network.
- The two evaluation estimates (one propagation per configuration) were computed from measured
  parts, not run.

## Variants in UnBBayes

- **Second order** and its quasi Monte Carlo sensitivity subclass run the junction tree many times on
  the same structure: the best fit for "compile once, batch, thread".
- **`modules/unbbayes.prs.bn.incrementalJT`** rebuilds only part of a junction tree after a structure
  change; it reuses `JunctionTree` and `PotentialTable`, so it inherits #1 and #2.
- **`modules/MarkovEngine`** (the SciCast market engine) runs many propagations on one junction tree,
  with min/max operations through `ISumOperation`; any kernel change must keep that extension point.
- **`modules/unbbayes.simulation.sampling.GibbsSampling`** extends `MatrixMonteCarloSampling` and runs
  several chains, a natural unit for threads.

## Exercises

1. Read `JunctionTree.absorb` and count the passes over the sending clique's table when the clique
   has 5 variables and the separator 2. *Hint:* follow `removeVariable` into `sum`.
2. Run `tools/bench/run.sh pollute examples/bn/net/alarm.net 2000 20` and `... 16`. How does the
   slowdown scale with the size of the large table? *Hint:* look at the loop at the top of
   `PotentialTable.sum`.
3. In `InferenceBench.FlatJT`, the marginal step allocates a `double[]` per node per case. Remove the
   allocation and measure `batch-flat-1t` against `batch-flat-1t-nomarg` again.
4. Change `FlatJT.absorbUp` to accumulate the separator in `double`. Does the difference against
   UnBBayes on `syn-n200-k3-p3-w12-s1` go up or down? What does that tell you about which side was
   wrong?
5. Rewrite `ExactEvaluation.computeCM` on paper with one propagation per evidence configuration.
   Which quantities come from the normalisation constant? *Hint:* `JunctionTree.getN()`.

## Further reading

- Koller and Friedman (2009), chapters 10 and 12, for clique trees and sampling.
- Xia and Prasanna (2010) and Zheng, Mengshoel and Chong (2011) for parallel and GPU junction-tree
  kernels, and how they split work inside a table.

## References

- Fung, R. and Chang, K.-C. (1990). Weighing and integrating evidence for stochastic simulation in
  Bayesian networks. *Uncertainty in Artificial Intelligence 5*.
- Jensen, F. V., Lauritzen, S. L. and Olesen, K. G. (1990). Bayesian updating in causal probabilistic
  networks by local computations. *Computational Statistics Quarterly* 4, 269–282.
- Koller, D. and Friedman, N. (2009). *Probabilistic Graphical Models.* MIT Press.
- Kozlov, A. V. and Singh, J. P. (1994). A parallel Lauritzen–Spiegelhalter algorithm for
  probabilistic inference. *Supercomputing '94*.
- Lauritzen, S. L. and Spiegelhalter, D. J. (1988). Local computations with probabilities on
  graphical structures and their application to expert systems. *JRSS B* 50(2), 157–224.
- Shachter, R. D. and Peot, M. A. (1990). Simulation approaches to general probabilistic inference
  on belief networks. *Uncertainty in Artificial Intelligence 5*.
- Xia, Y. and Prasanna, V. K. (2010). Scalable node-level computation kernels for parallel exact
  inference. *IEEE Transactions on Computers* 59(1), 103–115.
- Zheng, L., Mengshoel, O. J. and Chong, J. (2011). Belief propagation by message passing in junction
  trees: computing each message faster using GPU parallelization. *UAI 2011*.
