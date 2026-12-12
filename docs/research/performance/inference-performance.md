# Where inference spends its time, and what a GPU would buy

**Status:** Reviewed — **Issue:** [#807](https://github.com/UnBBayes/unbbayes/issues/807) (part of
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
   with precomputed index maps is **2.7–8.8× faster on one core** than `JunctionTree` (an upper
   bound: the prototype skips the plug-in extension points) and gives the same marginals. Run on
   18 cores over a batch of evidence cases, it is **34–106× faster** than UnBBayes on one core:
   kernel × threads, that is 2.7–8.8× from the kernel times 8.4–13× from 18 threads on an idle
   machine. In 5 separate JVMs on a loaded machine the product was 28–33× (kernel 4.2–5.6×, threads
   5.1–7.0×) for Alarm, Pathfinder and a 1.8-million-cell network.
2. **Sampling is dominated by bookkeeping, not arithmetic.** The likelihood-weighting sampler looks
   up each node's parents by name on every sample; a sampler with precomputed parent strides is
   **11–55× faster on one core** and **140–675× faster on 18 cores**
   ([#839](https://github.com/UnBBayes/unbbayes/issues/839)).
3. **Two algorithms redo work they do not need**
   ([#840](https://github.com/UnBBayes/unbbayes/issues/840)). The exact evaluation recompiles the
   network three times per row of its table (440 µs per row on AirID); the second-order algorithm
   recompiles the network at each of its iterations (about half of each iteration on Alarm).
4. **A static buffer makes every later propagation slow, and the statics make threads unsafe.**
   Alarm is **228× slower** once any table of 2²⁴ cells has been marginalised in the same JVM
   ([#838](https://github.com/UnBBayes/unbbayes/issues/838)). With the static temporary tables on,
   8 threads gave wrong marginals and hundreds of thousands of exceptions
   ([#816](https://github.com/UnBBayes/unbbayes/issues/816)); with them off propagation is correct
   and about 6.5× faster on 8 threads, at a single-thread cost of +21 % on Alarm (5 JVMs, IQR
   +21–36 %) and an effect within noise on Pathfinder.
5. **The GPU proxy at best ties 18 loaded CPU cores.** Counted end to end (evidence setup,
   propagation and copying every marginal back, as the CPU time counts restoring tables and entering
   findings), batched propagation on MPS levels off at 2.2–2.6 µs per case on Alarm (from 65,536
   cases per batch; 3 runs per point), ~326 µs on Pathfinder and ~48 µs on a 37,000-cell network:
   2.3–4.1× faster than one flat CPU core. The 18-core prototype on an idle machine (one run) stays
   2.5–4.4× ahead on all four networks. On the machine loaded by other work (load average 7–12 of 18;
   5 JVMs) MPS ties it on Pathfinder and the 1.9-million-cell network and is 1.4–1.6× behind on
   Alarm; that load competes with the 18 CPU threads far more than with the GPU, so this comparison
   favours MPS. Batched sampling on MPS lost to 18 idle cores by 2–2.6×. For single queries and small
   batches the GPU loses everywhere. **A GPU port is not worth its cost on Apple silicon: the best
   case is parity with an 18-thread CPU path that is far cheaper to build.**
6. **The 0.034 difference on the largest network is UnBBayes' rounding.** An all-double reference
   agrees with the flat `float` prototype to 1.2·10⁻⁶; UnBBayes is 0.034 away from it.

So the order of work is: #838 (a few lines), #840, #816, #839, then the flat kernels as an opt-in
subclass, then threads (batches of evidence cases, samples, second-order iterations). A GPU port is
not worth its cost on Apple silicon; it stays a question for very large batches on discrete GPUs,
which we could not measure. The ranked list is in [Candidates, ranked](#candidates-ranked).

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
  a sample; a run reports the **median** of 3–7 samples (the CSV files hold min and max). The first
  round of runs (`jt.csv`, `other.csv`, `gpu-*.csv` without the `2`) used one JVM per configuration
  on a machine we believed idle, but the load average was not recorded. The second round
  (`forks.csv`, `gpu-jt2.csv`) recorded the 1-minute load average before each JVM; other work on
  the machine kept it at 7–12 (of 18 cores) throughout. Power mode: normal (`pmset` low power mode
  off).
- **Noise.** The headline rows and the statics comparison were repeated in **5 separate JVMs**
  (`sweep-forks.sh`, interleaved across networks; summary in `forks-summary.csv`). On the loaded
  machine the absolute time of one configuration varied by 1.3–2.1× (max/min over the 5 JVMs), but
  ratios taken inside one JVM were steadier: their interquartile range was within ±20 % of the
  median for every ratio except the statics comparison on Pathfinder. We therefore treat **ratios
  under 1.3× as indicative only, and absolute times as ±2× between runs on a loaded machine**. Single-run
  numbers from the first round (most tables below) carry the same caveat; the conclusions rest on
  effects of 3× or more.
- **Commands:** everything comes from [`tools/bench/sweep-jt.sh`](../../../tools/bench/sweep-jt.sh),
  [`sweep-other.sh`](../../../tools/bench/sweep-other.sh),
  [`sweep-statics.sh`](../../../tools/bench/sweep-statics.sh), the JFR commands and
  `VectorBench`/`gpu_proxy.py` commands in [`tools/bench/README.md`](../../../tools/bench/README.md).
  [`sweep-forks.sh`](../../../tools/bench/sweep-forks.sh) (second round).
  The raw results are in [`data/`](data/jt.csv) next to this page: `jt.csv`, `other.csv`,
  `forks.csv`, `forks-summary.csv`, `vector.csv`, `gpu-kernel.csv`, `gpu-jt.csv`, `gpu-jt2.csv`,
  `gpu-alarm-plateau.csv`,
  `gpu-lw.csv`, the `*-notes.txt` files (structure, load and correctness checks) and
  `profile-*.txt` (JFR).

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
(it allocates per node), so it is worth optimising too. The table is one run per configuration.

**Repeated in 5 JVMs** (`sweep-forks.sh`, load average 6.9–8.2 of 18; `forks-summary.csv`). Ratios
are computed inside each JVM, then summarised as median [interquartile range]:

| Network | UnBBayes, µs/case | Flat 1 thread vs UnBBayes | **Kernel only**: `reset+consistency` vs flat without marginals | 18 threads vs flat 1 thread | 18 threads vs UnBBayes |
|---|---:|---:|---:|---:|---:|
| `alarm` (N = 2,000) | 57.6 [56.6–72.4] | 5.6× [5.5–6.3] | 6.1× [5.6–6.4] | 5.6× [5.6–5.8] | 33× [30–35] |
| `Pathfinder` (N = 200) | 9,861 [9,066–10,840] | 4.8× [4.2–6.1] | 7.0× [6.9–7.1] | 5.1× [5.1–5.7] | 28× [21–33] |
| `syn-n200-k3-p3-w8` (N = 20) | 62,410 [61,240–80,220] | 4.2× [4.0–4.2] | 4.5× [4.5–5.1] | 7.0× [6.0–7.7] | 29× [29–30] |

The kernel-to-kernel column compares one `reset()` plus `JunctionTree.consistency()` (no findings,
no marginals) with the flat kernel's restore, findings and collect/distribute (no marginals): it
separates the propagation kernel from the API around it (listeners, evidence bookkeeping, marginal
update). The kernel alone accounts for 4.5–7× of the difference. Absolute times are 1.6–1.7×
higher than in the single-run table above, and 18-thread scaling is 5–7× instead of 9–11×, because
other work was using the machine; the single-thread ratios agree with the first round within the
noise threshold.

**Correctness.** The flat marginals were compared with UnBBayes' on the first 50 cases (fewer for
the three largest networks): max absolute difference 2.4·10⁻⁷ (Asia) to 3.5·10⁻⁵ (860,000 cells),
2.1·10⁻⁴ at 6.2 million cells, and **0.034 at 100 million cells** (`data/jt-notes.txt`). The flat
prototype keeps its tables and separators in `float` and its separator sums (the scatter) in
`float`, but normalises and sums the marginals in `double`; UnBBayes does all of it in `float`.
To settle which side is off, `run.sh precision` runs the same propagation entirely in `double`
(`FlatJT.runDouble`) on the same cases (`forks-notes.txt`):

| Network | UnBBayes vs double | Flat (`float`) vs double |
|---|---:|---:|
| `syn-n400-k2-p3-w12` (5 cases) | 2.6·10⁻⁶ | 1.1·10⁻⁷ |
| `syn-n200-k3-p3-w10` (3 cases) | 1.2·10⁻⁴ | 1.2·10⁻⁷ |
| `syn-n200-k3-p3-w12` (2 cases) | **0.034** | 1.2·10⁻⁶ |

The error is UnBBayes'. The likely cause is the `float` accumulator in `PotentialTable.normalize()`
over cliques of up to 14 million cells (not isolated further).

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
| `alarm` | on | 1 | 32.7 (5 JVMs: 55.6) | — |
| `alarm` | off | 1 | 38.0 (5 JVMs: 67.2) | +16 % (5 JVMs: +21 % [+21–36 %], all five above +13 %) |
| `Pathfinder` | on | 8 | (433) | **wrong**: max difference 0.96, 3,744 exceptions over the same runs |
| `Pathfinder` | off | 8 | 910 | identical |
| `Pathfinder` | on | 1 | 6,047 (5 JVMs: 8,637) | — |
| `Pathfinder` | off | 1 | 6,818 (5 JVMs: 10,060) | +13 % (5 JVMs: +16 % [−3 to +46 %]: within noise) |
| `syn-n200-k3-p3-w8` | on / off | 1 | 46,730 / 50,588 | +8 % (one run: indicative) |

With the statics on, threads corrupt each other's tables (a "difference" above 1 means values that
are not probabilities); the timings in brackets are meaningless because failed cases stop early.
With them off, UnBBayes is correct on 8 threads and 6.5× faster than one thread. Turning them off
costs about a fifth on Alarm on one thread, because each absorption then allocates its temporary
tables; on the larger networks the cost is within run-to-run noise. The 5-JVM rows ran on the
loaded machine, hence the higher absolute times.

**The static marginalisation buffer only grows.** `PotentialTable.sum()` clears its static
`boolean[]` over its whole length at every call. `run.sh pollute examples/bn/net/alarm.net 2000 24`
times Alarm before and after marginalising one table of 2²⁴ cells in the same JVM:
**32.8 → 7,467 µs per case (228× slower)**
([#838](https://github.com/UnBBayes/unbbayes/issues/838); a reviewer reproduced 227× on a busy
machine). Any session that once compiled a large network pays this
on every later propagation, of every network, until the JVM exits.

### Where the time goes (profiles)

JFR hot-method and allocation profiles are in
[Appendix A](#appendix-a-profiles-where-the-time-goes).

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
The sample counts differ between columns (Java at 10⁶, Python at 10⁷ unless noted), which favours
MPS: its cost per sample still falls between 10⁶ and 10⁷, while the Java costs are flat from 10⁵ on.
PyTorch CPU here ran with its default thread count (6 on this machine; not set in this first
round).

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

### Before and after #839 and #840

[#1030](https://github.com/UnBBayes/unbbayes/issues/1030) measured the two merged speed-ups with the
same harness on two builds: **before** is `8f9b2c12d` (the parent of the #840 merge, with neither change)
and **after** is `origin/main` at `4782030b7`. `tools/bench/before-after.sh` runs the builds in turns, three
rounds each, so a change in machine load hits both sides alike. Medians of three rounds, one thread, on the
18-core Mac (`Mac17,10`); the machine was **busy** (load average 14 to 17 from other agents' builds), so
treat the absolute times as upper bounds and the ratios as the result. Data:
[`before-after-839-840.csv`](data/before-after-839-840.csv).

| Workload | Before | After | Speed-up | Changed by |
|---|---|---|---|---|
| Likelihood weighting, Alarm, 10^5 samples | 5.21 µs/sample | 0.48 µs/sample | **10.9×** | #839 |
| Evaluation with likelihood weighting (AirID, 3 findings, 2·10^4 samples) | 80.1 ms | 34.6 ms | **2.3×** | #839 |
| Second-order junction tree (N1N2N3_counts, 100 iterations) | 2.76 µs/iteration | 1.87 µs/iteration | **1.5×** | #840 |
| Exact evaluation (AirID, 3,240 rows) | 480 µs/row | 488 µs/row | 1.0× (no change) | not touched |

The exact evaluation still costs one compilation per evidence configuration: the two merged changes
did not reach it, so the speed-up estimated above for it (one propagation per configuration) is still open.
The correctness checks of the harness (`lw` against the exact marginals) were unchanged.

### SIMD: the Java Vector API

Measured ceilings for 128-bit NEON vectors and intra-table threads are in
[Appendix B](#appendix-b-simd-the-java-vector-api).

### GPU proxy: PyTorch on MPS

`gpu_proxy.py kernel` times one batched absorb (scatter-add through an index map, divide, gather-
multiply) on tables of *T* cells and batches of *B*; `gpu_proxy.py jt` runs a whole batched
propagation, collect and distribute, on the exported junction trees. Data in `gpu-kernel.csv`,
`gpu-jt.csv` (first round) and `gpu-jt2.csv` (second round). The batched results match UnBBayes'
marginals to 8.4·10⁻⁷–8.8·10⁻⁶ on 20 cases per network (`gpu-notes.txt`, `gpu-notes2.txt`).
The first round's PyTorch CPU used its default 6 threads; the first-round `jt` timing also included a
per-case Python loop that built the evidence and copied back one sum per node rather than every
marginal. Both are fixed in the second round below.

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

**Whole batched propagation, second round** (`gpu-jt2.csv`, `gpu-notes2.txt`). Changes from the
first round (`gpu-jt.csv`), after review: evidence is built with array operations and timed apart
from propagation (*setup*); every marginal of every case is copied back to the host inside the timed
region; batches grow until the cost per case levels off or the batch no longer fits under 3·10⁹
table cells (cases beyond the 4,096 exported ones repeat them, each still computed independently);
PyTorch CPU runs on 18 threads. Load average 8–12 during these runs. The Alarm MPS points at
16,384, 65,536 and 262,144 cases were rerun in 3 separate processes (load 7.8–8.8,
`gpu-alarm-plateau.csv`, `gpu-alarm-plateau-notes.txt`); the table gives their medians, and the
single first value at 16,384 (4.16 µs) did not reproduce (1.9–2.3 µs). *End to end* = setup +
propagation + copy back, the same work the flat Java time covers. Microseconds per case:

| Network | MPS propagation, by batch size | MPS propagation plateau | Setup at plateau | **MPS end to end** | PyTorch CPU, 18 threads (best) | Flat Java, 18 threads: idle (1 run) / loaded (5 JVMs) | Flat Java, 1 thread (idle) |
|---|---|---:|---:|---:|---:|---:|---:|
| `alarm` | 1: 8,202 · 1,024: 13.4 · 4,096: 5.07 · 16,384: 2.30 · 65,536: 1.46 · 262,144: 1.25 · 1,048,576: 1.28 | **1.2–1.5** | 0.9–1.1 | **2.2–2.6** | 13.3 (4,096) | 0.68 / 1.6 [1.5–2.4] | 6.1 |
| `syn-n200-k2-p3-w8` | 1: 46,425 · 1,024: 124 · 4,096: 63 · 16,384: 45.6 · 65,536: 42.0 | **42–46** | 5.6 | **~48** | 192 (4,096) | 10.9 / — | 141 |
| `Pathfinder` | 1: 50,666 · 256: 477 · 1,024: 354 · 4,096: 324 · 16,384: 319 | **~320** | 6.1 | **~326** | 924 (1,024) | 107 / 335 [330–421] | 1,167 |
| `syn-n200-k3-p3-w8` | 1: 79,903 · 64: 3,325 · 256: 2,262 · 1,024: 2,043 (memory cap) | **≥ 2,043** | 91 | **≥ 2,134** | 4,752 (1,024) | 850 / 2,093 [2,090–2,503] | 8,844 |

Compared end to end, the result is **at best a tie with 18 loaded CPU cores**. On an idle machine
the 18-core prototype stays ahead (3.2–3.8× on Alarm, 3.0× Pathfinder, 4.4× `syn-n200-k2-p3-w8`,
2.5× `syn-n200-k3-p3-w8`), though that comparison uses one CPU run against GPU runs on a loaded
machine. On the loaded machine MPS ties the 18-core prototype on Pathfinder and
`syn-n200-k3-p3-w8` (0.97× and 1.02×) and is 1.4–1.6× behind on Alarm. That loaded comparison
**favours MPS**: the other work on the machine competes with the 18 CPU threads for cores far more
than it competes with the GPU, so the CPU side is slowed more. A clean answer needs both sides on an
idle machine in the same session, which we could not get. The first draft's "never beat 18 cores" is
therefore restated, not reversed: the GPU never won, and its best case is parity. It also needs 10⁴–10⁵
cases per batch to reach its plateau, and a single case costs 8–80 ms on it, because each
propagation launches several kernels per separator. Evidence setup is about as costly per case as the
propagation itself on Alarm at the plateau; built per case in Python (first round), it was a large
part of the first-round MPS times.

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
  1,024 cases for `syn-n200-k3-p3-w8` (cap of 3·10⁹ cells per batch).
- **Break-even sizes measured here.** Threads over cells of one table: about 2¹⁷ cells. MPS over
  one CPU core for one absorb: about 10⁵ cells per launch with data resident. MPS over one CPU core
  for a batched propagation: 256–1,024 cases on networks of 37,000–180,000 cells. MPS reaches its
  per-case plateau at 10⁴–10⁵ cases on small networks; end to end against 18 cores it is 2.5–4.4×
  slower when the CPU is idle, and at best ties (1.4–1.6× behind on Alarm) when both run on the
  loaded machine, a comparison that favours the GPU.

## Candidates, ranked

Ranked by (expected speedup × how often users hit the workload) / (effort + risk). Speedups are
measured on the prototypes unless marked *estimate*. The order of work this suggests is
#838 → #840 → #816 → #839 → flat kernels as an opt-in subclass.

| # | Change | Where it pays | Speedup | Break-even | Effort | Risks | Check that would prove it |
|---|---|---|---|---|---|---|---|
| 1 | **Clear only the used part of the static marginalisation buffer** ([#838](https://github.com/UnBBayes/unbbayes/issues/838)): `Arrays.fill(buf, 0, dataPT.size, false)` in `PotentialTable.sum()` | Every long-running host after one large table: the editor, the MCP server, a web back end | 228× on the polluted case; nothing otherwise | — | Very low (a few lines) | None: bit-identical marginals, no API change; the static array still stays reachable for the JVM's life (a release hook as in #53) | `pollute` before and after; a test that marginalises a 2²⁰-cell table and then checks Alarm's marginals (no timing asserts) |
| 2 | **Exact evaluation: one propagation per evidence configuration, no recompilation; second order: compile once** ([#840](https://github.com/UnBBayes/unbbayes/issues/840)) | **Evaluate network** from Java, AirID-type studies; second-order networks | Evaluation ~50× *estimate* (1.4 s → ~30 ms on the 3-evidence AirID run); second order ~2× *estimate* from the compile share | — | Low (evaluation), medium (second order) | The confusion matrix must not change; second order re-enters evidence and virtual nodes after each recompilation today | `AirIDExactEvaluationTest` (exact values); same means and standard deviations for a fixed seed |
| 3 | **Thread-safe propagation** ([#816](https://github.com/UnBBayes/unbbayes/issues/816)): per-tree temporaries instead of statics | Any host running two propagations at once; prerequisite for 5–7 | Correctness; 6.5× on 8 threads with today's code | — | Medium: a public-API design change (the static setters are public and used by the incremental-junction-tree and `OptimizerUtils` modules) | single-thread cost if the statics are simply turned off: +21 % on Alarm (5 JVMs), within noise on Pathfinder; "none if the buffers are per tree" is an *estimate* | `par` with statics off is identical to one thread (done here); a JUnit test with two threads |
| 4 | **Monte Carlo samplers with precomputed parents and strides** ([#839](https://github.com/UnBBayes/unbbayes/issues/839)), then threads over samples | Evaluation in the editor (likelihood weighting), sampling from Java; the Gibbs plug-in shares the base class | 11–55× (one thread); 140–675× (18 threads) | 10⁴ samples for threads | Low–medium | The random stream changes, so seeded tests (WetGrass, AirID with seed 47) need new expected values from the exact evaluation; per-thread `Random` seeds | Estimates within a few standard errors of exact marginals over many seeds; the AirID PCC test |
| 5 | **Flat junction-tree kernels** as an opt-in subclass: precomputed cell-to-separator index maps, one-pass marginalisation, no temporaries; first step: one-pass marginalisation through `ISumOperation` | Every propagation, once it covers what the plug-ins need | **Upper bound** 2.7–8.8× (one thread; the prototype handles no `ISumOperation`, utility tables, decisions or soft evidence) | none: faster from Asia up | **High** | Plug-ins that subclass or override the kernels: `AssetPropagationInferenceAlgorithm` overrides `sum(int)`; `MaxProductJunctionTree` and `LogarithmicMinProductJunctionTree` customise propagation; `AssetTable`, `UtilityTable` and `ProbabilisticTableProxy` subclass the tables; virtual nodes for soft evidence; memory for index maps (one `int` per clique cell) | Marginals within the tolerance below on all core tests, all example networks and random networks; plug-in tests; `sweep-jt.sh` before and after |
| 6 | **Batch-of-cases API on threads** (each thread its own tree copy) | Evaluation, sensitivity, learning with missing data; for MCP or web users the benefit is **hypothetical**: no batch-query action exists today | 8.4–13× on 18 cores over the flat kernel (idle machine, indicative); 6.5× on 8 threads with today's code (statics off) | ~100 cases | Medium | Memory: one copy of the tables per thread | `par`/`batch-flat-par` identical to sequential |
| 7 | **Threads inside one large table** and parallel cliques | Networks with cliques of 10⁵+ cells | up to 4.8× per table (2²³ cells); clique-level bound 1.25–3.75 (33 on Pathfinder) | ~2¹⁷ cells | Medium–high | Scatter needs per-thread partial sums; nondeterministic float sums unless the split is fixed | Same marginals with a fixed split; `VectorBench` |
| 8 | **SIMD (Vector API)** for contiguous reductions | Marginalisation when the summed variables are the fastest | 6× on block-sum; gather 7× slower | — | Medium | Incubating API, Java 8 target (needs a multi-release JAR), no hardware gather on NEON | `VectorBench` on x86 and ARM |
| 9 | **GPU** (batched propagation, batched sampling) | Very large batches of cases or samples | Proxy, end to end: plateau 2.3–4.1× faster than 1 core; vs 18 cores 2.5–4.4× slower (idle CPU), at best a tie (both loaded, which favours the GPU); sampling about 6× vs 1 core, 2–2.6× slower than 18 cores | 10⁴–10⁵ cases per batch to reach the plateau; at best parity with a far cheaper 18-thread CPU path, so not worth its cost on Apple silicon | High | Native code or a heavy dependency (licences must be LGPL-compatible), Java 8, float differences, device memory; Java routes on Apple silicon unverified (below) | A fused kernel beating #6 on the same batch, on the same machine, with the same marginals |

**Not measured, possibly more important for editor and assistant users** (out of scope here):
the full recompilation after every edit, layout-only moves included
([#633](https://github.com/UnBBayes/unbbayes/issues/633)), and the assistant reading a network by
saving, loading and compiling a `.net` copy for each read. Both are a compile per user action; the
compile times above (0.09 ms for Alarm to 50 ms for `syn-n200-k3-p3-w8`, after warm-up) bound their
CPU cost, but not the I/O or the cold-JVM cost, which we did not time.

Learning (counting and scoring), the Gibbs plug-in, the incremental junction tree and the Markov
engine were not measured (see below); by their structure, counting over data rows is the same
embarrassingly parallel shape as #4 and #6.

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
  `double` accumulation, and the reference should be a double-precision run (`run.sh precision`),
  because the current `float` code is itself off by up to 0.034 on the largest network.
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

1. `PotentialTable.sum()` clears its static `boolean[]` over its full, ever-growing length at every
   call: 228× slower Alarm after one 2²⁴-cell table
   ([#838](https://github.com/UnBBayes/unbbayes/issues/838)).
2. Static temporaries in propagation make concurrent use wrong
   ([#816](https://github.com/UnBBayes/unbbayes/issues/816)); measured above.
3. `ExactEvaluation` compiles the network three times per row and recomputes P(e) for each target
   state; `IterativeSecondOrderJunctionTreeAlgorithm` recompiles the network at every iteration
   ([#840](https://github.com/UnBBayes/unbbayes/issues/840)).
4. `AMonteCarloSampling` looks parents up by name per node per sample, allocates four arrays and a
   list per node per sample, and builds a cumulative table to draw one state
   ([#839](https://github.com/UnBBayes/unbbayes/issues/839)). `addToSamplingOrderQueue` also prints
   every node to `System.out`, but its only call site is commented out.
5. `JunctionTree.absorb` and `ProbabilisticNode.marginal` marginalise one variable at a time with a
   full copy and compaction per variable.
6. `PotentialTable.normalize()` accumulates in `float`: on the 100-million-cell network UnBBayes is
   0.034 away from an all-double reference, while the `float` prototype with `double` normalisation
   is within 1.2·10⁻⁶. Accumulating sums in `double` would fix it at no measurable cost.
7. In `JunctionTree.absorb`, `isUsingSafeOrdering == true` (the default) means "cliques and
   separators share one variable order, so a plain copy is safe" (see the setter's Javadoc); the
   inline comment on that branch reads as if the copy were unsafe. Nothing is inverted; the comment
   could be clearer.

## What we could not measure

- **Learning** (`modules/unbbayes.learning`: counting and K2/BDeu scoring), the **Gibbs** sampling
  plug-in, the **incremental junction tree** and the **Markov engine**: not built or run for this
  study.
- **Discrete GPUs** (CUDA on Linux), where the GPU's bandwidth advantage over the CPU is larger than
  on Apple silicon; and a hand-written fused kernel (Metal or CUDA). The MPS numbers are a PyTorch
  proxy only.
- **Java 8 runtimes**: everything ran on JDK 21.
- **Garbage collection and memory** beyond the allocation profiles; energy use.
- Both sides of the GPU-versus-18-cores comparison on an idle machine in the same session: the
  machine was loaded by other work during the second round.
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

## Appendix A: profiles (where the time goes)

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

## Appendix B: SIMD, the Java Vector API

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
