# Learning benchmark

How well does UnBBayes learn the structure of a Bayesian network from data, and how does it
compare with other tools? This benchmark answers that on networks whose true structure is
known, with one command, and every new learner reports against it
([issue #828](https://github.com/UnBBayes/unbbayes/issues/828)). The latest numbers are on the
[results page](learning-benchmark-results.md); the raw rows are in
[learning-benchmark-results.csv](learning-benchmark-results.csv).

## Running it

```sh
mvn -q -DskipTests install                          # the core, once, from the repository root
modules/unbbayes.learning/bench/setup-python.sh     # optional: pgmpy in a virtual environment
modules/unbbayes.learning/bench/run.sh              # writes the results page and the CSV
```

`run.sh` builds the Learning plug-in, loads the networks (it downloads Asia and Alarm), samples
the data, runs the pgmpy baselines (if `setup-python.sh` was run) and the R bnlearn baselines (if `Rscript` and bnlearn
are installed), runs the UnBBayes learners and writes both files. Options go to the Java runner:
`--networks asia,sachs --sizes 100,1000 --seeds 1 --timeout 300`. Set `BENCH_OUT` to write the
results somewhere else than the docs. The full run took about 60 minutes on an Apple M5 Max; most of them are the five CBL runs that hit the time limit.
Details are in the [bench README](https://github.com/UnBBayes/unbbayes/tree/main/modules/unbbayes.learning/bench).

## Method

**Networks.** Asia (8 nodes, 8 arcs), Sachs (11, 17), Child (20, 25), Insurance (27, 52) and
Alarm (37, 46) from the [bnlearn repository](https://www.bnlearn.com/bnrepository/). They are
checked against SHA-256 digests. Sachs, Child and Insurance are bundled in the plug-in (#1895):
they are the gallery's copies (#1894), redistributed with the permission of bnlearn's author,
Prof. Marco Scutari (by email, 14 Dec 2026), with their parameters from the
[HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/) (Insurance), Spiegelhalter and
Cowell (1992) (Child) and bnlearn's re-learning on the data of Sachs et al. (2005), *Science*
308:523-529 (Sachs). Asia and Alarm are not bundled and are downloaded at run time.

**Data.** For each seed (1, 2, 3), 10,000 cases are drawn by forward sampling with
`new Random(seed)`; the 100- and 1,000-case samples are the first cases of that draw. A separate
held-out set of 10,000 cases (seed -1) is used for the log-likelihood. No data are missing. Each
learner sees the variables in a random order drawn from the seed, never in the order of the
network file (which is usually topological and would help order-based learners).

**Learners.**

| Learner | What it is |
|---|---|
| UnBBayes K2 (MDL; random order) | the plug-in's default: K2 with the MDL metric, in the random order |
| UnBBayes K2 (MDL; true order) | K2 given a topological order of the true network: an upper bound, since no user has that order |
| UnBBayes B (MDL) | algorithm B (greedy arc additions, no order) |
| UnBBayes HC (BDeu 10) | hill climbing with add, delete and reverse moves, BDeu with equivalent sample size 10 ([#377](https://github.com/UnBBayes/unbbayes/issues/377)) |
| UnBBayes Tabu (BIC); bootstrap 50 > 0.5 | the averaged network of tabu search with BIC over 50 bootstrap resamples: the connections found in more than half of them ([#833](https://github.com/UnBBayes/unbbayes/issues/833); see [below](#bootstrap-arc-strength)) |
| UnBBayes CBL-A (0.01) / CBL-B (0.01) | Cheng, Bell and Liu's mutual-information algorithms, threshold 0.01; CBL-A uses the (random) order, CBL-B leaves some edges undirected |
| pgmpy HC (BIC) | pgmpy 1.1.2 `HillClimbSearch`, score `bic-d`, its defaults (a tabu list of 100) |
| pgmpy PC-stable (chi2 0.01) | pgmpy `PC`, variant `stable`, chi-square tests at 0.01, up to 5 conditioning variables |
| bnlearn HC (BIC) / PC-stable (x2 0.01) | R bnlearn `hc` and `pc.stable`, run when R is installed |
| Reference: true structure / no arcs | the true graph and the empty graph, fitted like the others |
| Reference: true network | the true network with its own tables (log-likelihood ceiling) |

**Metrics.** All computed by the Java runner, the same way for every learner:

- **SHD** (structural Hamming distance): node pairs whose connection differs between the learned
  and the true graph; a missing, an extra and a reversed arc count 1 each, and so does an
  undirected edge where the truth has an arc.
- **CPDAG SHD**: the same count between the CPDAGs (essential graphs), so arcs that no data can
  orient are not counted. A learner that returns undirected edges is first extended to a DAG
  (Dor and Tarsi).
- **Skeleton precision and recall** of the adjacencies, ignoring direction.
- **Held-out log-likelihood** per case, in nats: the learned structure's tables are fitted to the
  training data with a BDeu prior of equivalent sample size 1 (configurations never seen are
  uniform), then scored on the 10,000 held-out cases.
- **BIC** per training case: maximum-likelihood log-likelihood minus (ln N / 2) × free parameters.
- **Time**: wall-clock seconds of the structure search alone (pgmpy's import and data loading are
  not counted). Runs over the time limit (600 s) are stopped and the larger samples of that
  network are skipped for that learner.

## Adding a learner

Implement `unbbayes.learning.bench.StructureLearner`: a name and `Dag learn(LearningTask task)`.
The task gives the training `Dataset` (state indexes), the seed, the random presentation order
and, for "true order" variants only, the true topological order. Return arcs over the same
variables; an undirected edge is two opposite arcs. Register it with a key in
`LearningBenchmark.defaultLearners()` and run `run.sh --learners <key>`, or from Java:

```java
List<LearningBenchmark.Result> rows = new LearningBenchmark()
        .setWork(new File("modules/unbbayes.learning/bench/work"))
        .addLearner(new MyLearner())
        .run();
```

Tools outside Java write one result file per run under `work/external/<tool>/`; see
`ExternalResults` and `baselines_pgmpy.py`.

## Results of 2026-12-28: every learner

The [results page](learning-benchmark-results.md) has a row for every learner in the plug-in, next to pgmpy's
hill climbing and PC-stable. Data, seeds and time limit are the same as in the first results below. The learners are those
of Learning 1.18.0. The full run took 60 minutes on an Apple M5 Max, again mostly the CBL time-outs.

**CPDAG SHD at 10,000 cases** (mean over 3 seeds; lower is better)

| Learner | Asia | Sachs | Child | Insurance | Alarm |
|---|---:|---:|---:|---:|---:|
| No arcs (reference) | 8 | 17 | 25 | 52 | 46 |
| UnBBayes K2, true order (upper bound) | 1.0 | 0.0 | 0.0 | 16.0 | 5.0 |
| UnBBayes GES (BIC) | **0.7** | **0.0** | **0.0** | **29.3** | **5.0** |
| UnBBayes Tabu (BIC) | 2.0 | 0.3 | 5.0 | 36.0 | 25.7 |
| UnBBayes Tabu (BIC); bootstrap, direction > 0.75 | 2.0 | 0.3 | 9.3 | 34.3 | 22.0 |
| UnBBayes MMHC (BDeu 10) | 1.7 | **0.0** | 13.3 | 35.7 | 18.7 |
| UnBBayes PC-stable (G2 0.01) | 2.3 | 14.0 | 12.3 | 32.0 | 7.0 |
| pgmpy HC (BIC) | 7.3 | 4.0 | 10.0 | 40.0 | 36.3 |
| pgmpy PC-stable (chi2 0.01) | 2.0 | 9.3 | 12.0 | 36.3 | 11.3 |

What it means:

1. **GES with BIC is the best learner in the plug-in that needs no variable order.** It is at or below the true-order
   bound on Asia, Sachs, Child and Alarm, and beats both pgmpy baselines on every network. This is the evidence for the
   default learner (#1082), and it hasn't changed since the run of 12 December.
2. **Insurance is still hard for everyone.** GES (29.3) is the best there, ahead of PC-stable (32.0) and of the
   bootstrap-averaged tabu search (34.3), which was the best on 12 December (25.3).
3. **UnBBayes PC-stable is ahead of pgmpy's on Insurance and Alarm** (32.0 against 36.3, 7.0 against 11.3), about level on
   Asia and Child, and behind on Sachs (14.0 against 9.3).

What changed since the run of 12 December (Learning 1.14.11):

1. **Tabu, HC, MMHC and the bootstrap averages of Tabu:** when several moves are equally good, the search now takes the
   first one, where rounding used to decide ([#2249](https://github.com/UnBBayes/unbbayes/pull/2249)). With only three
   seeds single cells move a lot, either way: Tabu (BIC) goes from 5.7 to 2.0 on Asia and from 0.0 to 5.0 on Child. Over 600
   samples of Sachs, Child and Insurance, Tabu (BIC) is about 2% further from the true network (mean CPDAG SHD 19.3 before, 19.7
   after), with no loss in BIC, and HC (BDeu 10) is as close as before
   ([#3732](https://github.com/UnBBayes/unbbayes/issues/3732)).
2. **PC-stable** needs more data before it takes two variables for dependent
   ([#2265](https://github.com/UnBBayes/unbbayes/pull/2265)). Nine of its 45 runs differ, none of them at 10,000 cases.
3. **GES (BDeu 10)** has a turning phase ([#2449](https://github.com/UnBBayes/unbbayes/pull/2449)); ten of its 45 runs differ.
4. **K2, B, GES (BIC), CBL-A and CBL-B give the same networks as before** in every run that finished.
5. **The searches are faster.** On Alarm with 10,000 cases HC takes 0.1 s (16.7 s before) and the bootstrap average of Tabu
   6.5 s (44.6 s before).
6. **pgmpy's numbers move from run to run** on the same data and version (1.1.2). Two runs on 28 December gave different networks
   in 14 of 36 cases on Asia and Sachs; its HC on Sachs scored 1.0 in one and 4.0 in the other. The cause is not
   investigated, so read single pgmpy numbers with that in mind.

The rows of 12 December are in the
[page's history](https://github.com/UnBBayes/unbbayes/commits/main/docs/developer/learning-benchmark-results.csv).

## First results (2026-12-07)

Numbers from the [results page](learning-benchmark-results.md): means over 3 seeds, CPDAG SHD
(lower is better; the graph with no arcs scores the number of true arcs).

**CPDAG SHD at 10,000 cases**

| Learner | Asia | Sachs | Child | Insurance | Alarm |
|---|---:|---:|---:|---:|---:|
| No arcs (reference) | 8 | 17 | 25 | 52 | 46 |
| UnBBayes K2, random order (the default) | 10.3 | 1.0 | 29.3 | 65.0 | 50.3 |
| UnBBayes K2, true order (upper bound) | 1.0 | 0.0 | 0.0 | 16.0 | 5.0 |
| UnBBayes B (MDL) | 6.7 | 5.7 | 18.7 | 40.3 | 31.3 |
| UnBBayes HC (BDeu 10) | 8.0 | 0.3 | 8.3 | 41.7 | 34.0 |
| UnBBayes CBL-A / CBL-B | 8.3 / 6.0 | 17.0 / 14.0 | time-out / 27.7 | time-outs | time-outs |
| pgmpy HC (BIC) | 6.0 | 4.7 | 5.3 | 43.3 | 35.0 |
| pgmpy PC-stable | 1.7 | 9.3 | 13.0 | 35.3 | 15.0 |

What the first run says, including where UnBBayes is behind:

1. **K2 is only as good as its order, and the default order is not good.** Given the true
   order, K2 is the best learner here by far (Alarm 5, Child 0). Given a random order, which is
   what a user who loads a data file gets, it is worse than learning no arcs at all on Child,
   Insurance and Alarm, and it gets worse with more data (Alarm: 42 at 1,000 cases, 50 at 10,000),
   because more data supports more arcs in the wrong direction. The learning window should not
   offer K2 without an order, or should search over orders.
2. **On the larger networks, the best UnBBayes learners are level with pgmpy's hill climbing,
   and behind PC-stable.** On Alarm, B (31.3) and HC (34.0) match pgmpy HC (35.0), and on held-out
   log-likelihood the UnBBayes searches do best among the learners not given the order (HC -10.505
   and B -10.520 per case, against -10.583 for pgmpy HC, -11.263 for PC-stable and -10.485 for the
   true structure). But pgmpy PC-stable reaches 15.0 on Alarm, about half the SHD: it finds fewer
   arcs, nearly all of them right (skeleton precision 1.00). On Child, pgmpy HC (5.3) beats UnBBayes HC (8.3) and B (18.7); on Insurance,
   PC-stable (35.3) beats everything. The seeds vary a lot for the greedy searches (± 8 to 13 on
   Insurance and Alarm), which points to local optima: random restarts or a tabu list (#829)
   are the obvious next step (pgmpy's default search already keeps a tabu list of 100).
3. **UnBBayes hill climbing with BDeu 10 overfits small samples.** At 100 cases it learns 98 arcs
   on Alarm (SHD 88, twice the empty graph) and 53 on Insurance, while BIC-based searches learn
   about 20 to 30. An equivalent sample size of 10 is too generous for 100 cases; the BIC/MDL
   searches (B, pgmpy HC) are the safer default at that size. All learners are poor at 100 cases.
4. **UnBBayes hill climbing is slow.** 35 s on Alarm with 10,000 cases, against 3 s for pgmpy's
   hill climbing in Python and 1.3 s for B; 18 s against 2.6 s on Insurance. At every step it
   rescores every candidate move from the data, with no cache of family scores between steps;
   caching them is the first speed-up to try in #829.
5. **CBL-A and CBL-B do not scale.** Both exceed 10 minutes on Insurance and Alarm even at 100
   cases (CBL-A also on Child), and where they finish their SHD is the worst of the plug-in's
   learners (Sachs 14 to 17, against 0.3 for HC). CBL-B leaves edges undirected (two opposite
   parents in the plug-in); some of its graphs have no consistent DAG extension, and the
   extensions put many parents on hub nodes, hence BIC values far below the others. The adapter
   also had to permute the data columns with the variable list: CBL-A and CBL-B fail with an
   `ArrayIndexOutOfBoundsException` when the list order differs from the column order.
6. **Sanity checks.** At 100 cases on Sachs, UnBBayes B (MDL) and pgmpy HC (BIC) learn the same
   structure, as they should (MDL and BIC are the same score, and both are greedy). The true
   structure fitted with BDeu 1 comes within 0.003 nats per case of the true network at 10,000
   cases.

**Caveats.** Each learner runs with its defaults; none was tuned. A run that times out leaves
its thread running (Java cannot stop it), so later times in the same run may be slightly
inflated; the machine had 18 cores and the learners are single-threaded. pgmpy's time excludes
its import and the CSV parsing. R bnlearn was not installed on the machine of this run, so its
rows are absent; `baselines_bnlearn.R` is in place but has not been run yet.

## Bootstrap arc strength

[#833](https://github.com/UnBBayes/unbbayes/issues/833) adds `unbbayes.learning.bootstrap`: any learner is run
on bootstrap resamples of the data, and each pair of variables gets a *strength* (the share of the networks that
connect them) and a *direction* (the share that point the arc each way, counted on each network's equivalence
class), as bnlearn's `boot.strength`. The user side is in
[How sure is each arc?](../tutorials/learning-api.md#how-sure-is-each-arc-bootstrap-arc-strength). Two questions
for the benchmark: is the averaged network better than one run, and can a strength be read as a probability?

!!! note "Measured on 8 December 2026"
    The tables of this section are older than Learning 1.16.0, which changed tabu search
    ([#2249](https://github.com/UnBBayes/unbbayes/pull/2249)). In the [run of 28 December](#results-of-2026-12-28-every-learner)
    averaging still helps on Alarm with 10,000 cases (23.0, and 22.0 with direction > 0.75, against 25.7 for one run). It no longer
    does on Child (12.3 and 9.3 against 5.0), and on Insurance only with the direction rule (37.7 and 34.3 against 36.0).

**Averaged network against one run (2026-12-08).** Tabu search with BIC, alone and averaged over 50 resamples
(connections with strength above 0.5). "Direction > 0.75" orients an arc only if more than 75% of the networks
that have it agree on its direction, and leaves it undirected otherwise; bnlearn's rule, the plain entry, orients
it by the majority. CPDAG SHD, mean ± standard deviation over 3 seeds; run with
`run.sh --learners tabu-bic,boot-tabu-bic,boot-tabu-bic-d75`.

| Network | Cases | Tabu (BIC) | Averaged | Averaged, direction > 0.75 |
|---|---:|---:|---:|---:|
| Asia | 1,000 | 3.7 ± 1.9 | 5.3 ± 1.7 | 3.3 ± 1.7 |
| Asia | 10,000 | 5.7 ± 2.4 | 2.7 ± 0.5 | **0.7 ± 0.5** |
| Sachs | 1,000 | 9.7 ± 6.1 | 11.3 ± 3.8 | 14.0 ± 0.0 |
| Sachs | 10,000 | 0.0 | 0.0 | 0.0 |
| Child | 1,000 | 10.7 ± 2.1 | 9.0 ± 2.8 | 11.3 ± 4.5 |
| Child | 10,000 | **0.0** | 7.3 ± 5.2 | 1.3 ± 1.9 |
| Insurance | 1,000 | 42.7 ± 4.6 | 38.3 ± 4.7 | 40.0 ± 2.2 |
| Insurance | 10,000 | 38.0 ± 5.9 | 31.7 ± 2.9 | **25.3 ± 2.1** |
| Alarm | 1,000 | 35.0 ± 0.8 | 27.0 ± 1.6 | 26.7 ± 6.2 |
| Alarm | 10,000 | 25.3 ± 3.8 | 20.3 ± 1.7 | **18.0 ± 0.8** |

What it says:

1. **Averaging removes wrong arcs.** Skeleton precision goes up almost everywhere (Alarm at 10,000 cases: 0.86
   to 0.91; Child at 100: 0.81 to 0.97) at about the same recall, and the seed-to-seed spread shrinks
   (Insurance ± 5.9 to ± 2.9). On the two largest networks the averaged network beats the single run at 1,000
   and 10,000 cases; Alarm at 10,000 cases (18.0) is now close to pgmpy PC-stable (15.0) in the first results.
2. **Bnlearn's direction rule adds false v-structures.** With 10,000 cases tabu finds Child's equivalence class
   exactly, but the averaged network has SHD 7.3: edges the data cannot orient (Disease–Sick, Disease–Age, ...)
   come out at directions of 0.47 to 0.57, not exactly 0.5, and orienting them by the majority creates v-structures
   at Disease. Leaving edges below 0.75 undirected fixes most of it (1.3) and gives the best results at 10,000
   cases. At 1,000 cases it does not help (Sachs and Child get worse), so it is an option
   (`averagedNetwork(threshold, directionThreshold)`), not the default; 0.75 was chosen after looking at Child,
   so treat it as a lead, not a tuned value.
3. **The held-out log-likelihood is a little lower** for both averaged networks (Alarm at 10,000 cases: -10.53
   for tabu, -10.79 averaged, -11.58 with direction > 0.75): they keep fewer arcs, and their undirected edges are
   oriented afterwards by the scoring (Dor and Tarsi), which can put many parents on one node. The averaged
   network is for reading the structure, not for prediction.
4. **It costs about 50 runs.** 38 s on Alarm with 10,000 cases, against 0.7 s for one tabu run.

**Calibration.** `BootstrapCalibration` counts, for every pair of variables of the five networks, its strength
from tabu (BIC) over 50 resamples, and whether the true network connects the pair (3 seeds):

| Strength | 100 cases | 1,000 cases | 10,000 cases |
|---|---:|---:|---:|
| 0 (never) | 4% of 2,558 | 2% of 2,900 | 1% of 2,976 |
| (0, 0.2] | 10% of 978 | 7% of 545 | 2% of 416 |
| (0.2, 0.5] | 45% of 139 | 41% of 71 | 22% of 59 |
| (0.5, 0.8] | 79% of 71 | 75% of 56 | 54% of 37 |
| (0.8, 1) | 85% of 55 | 93% of 84 | 87% of 30 |
| 1 (always) | 93% of 69 | 98% of 214 | 100% of 352 |

A strength of 1 is right 93% to 100% of the time and a strength of 0 is wrong only 1% to 4% of the time, so the
extremes can be trusted. The middle is overconfident with much data: at 10,000 cases, pairs with strength between
0.5 and 0.8 are connected only 54% of the time, because the misses of a greedy search repeat from resample to
resample (they are a property of the search, not of the sample). A tool that tells an LLM or a user how sure the
data are should report the strength as evidence, not as a probability, and say that strengths below 1 are
uncertain.

Reproduce the calibration (`--download true` allows downloading Asia and Alarm, if `run.sh` hasn't done it yet):

```sh
java -cp "modules/unbbayes.learning/target/classes:$(cat modules/unbbayes.learning/bench/work/classpath.txt)" \
    unbbayes.learning.bench.BootstrapCalibration --download true \
    --cache modules/unbbayes.learning/bench/work/networks
```

## PC-stable's cost bound (#884, 2026-12-16)

PC-stable counts a conditional test with too sparse strata as a dependence, so on wide data
edges survive to high levels and the number of tests grows combinatorially. Two bounds were
measured on the gallery networks (`examples/gallery/bnlearn`), G² at alpha 0.01, the first
100, 1,000 or 10,000 rows of a 10,000-row sample: no bound, a conditioning-set limit of 3
(`setMaxConditioningSize(3)`), and pcalg's rule that a test with fewer than 5 or 10 rows per
degree of freedom shows no dependence (`setMinRowsPerDegreeOfFreedom`). Seeds 1–3, except
hailfinder at 10,000 rows (seed 1 only). Precision and recall are of the skeleton.

| network | rows | variant | seconds | tests | precision | recall |
|---|---:|---|---:|---:|---:|---:|
| child | 100 | none | 0.001 | 416 | 1.00 | 0.41 |
| child | 100 | rows 5 | 0.000 | 338 | 1.00 | 0.21 |
| child | 1,000 | none | 0.015 | 1,575 | 1.00 | 0.83 |
| child | 1,000 | rows 5 | 0.014 | 1,557 | 1.00 | 0.80 |
| insurance | 100 | none | 0.001 | 757 | 0.92 | 0.22 |
| insurance | 100 | max 3 | 0.001 | 757 | 0.92 | 0.22 |
| insurance | 100 | rows 5 | 0.001 | 687 | 0.80 | 0.12 |
| insurance | 1,000 | none | 0.025 | 2,733 | 0.99 | 0.56 |
| insurance | 1,000 | max 3 | 0.025 | 2,699 | 0.99 | 0.57 |
| insurance | 1,000 | rows 5 | 0.027 | 2,733 | 0.99 | 0.56 |
| insurance | 10,000 | none | 1.9 | 7,993 | 0.98 | 0.76 |
| insurance | 10,000 | max 3 | 0.9 | 7,414 | 0.98 | 0.78 |
| insurance | 10,000 | rows 5 | 1.1 | 7,993 | 0.98 | 0.76 |
| hailfinder | 100 | none | 0.004 | 2,677 | 0.72 | 0.37 |
| hailfinder | 100 | rows 5 | 0.002 | 1,980 | 0.81 | 0.21 |
| hailfinder | 1,000 | none | 3.3 | 98,579 | 0.64 | 0.63 |
| hailfinder | 1,000 | max 3 | 0.5 | 32,755 | 0.52 | 0.70 |
| hailfinder | 1,000 | rows 5 | 0.05 | 7,104 | 0.79 | 0.47 |
| hailfinder | 1,000 | rows 10 | 0.03 | 4,978 | 0.78 | 0.45 |
| hailfinder | 10,000 | none | > 2,300 (stopped) | | | |
| hailfinder | 10,000 | max 3 | 7.8 | 83,691 | 0.48 | 0.92 |
| hailfinder | 10,000 | rows 5 | 5.0 | 52,867 | 0.61 | 0.65 |
| hailfinder | 10,000 | rows 10 | 2.7 | 32,728 | 0.68 | 0.64 |

On sachs, child and insurance at 1,000 rows or more every variant gives nearly the same
skeleton. Without a bound, hailfinder (56 variables) at 10,000 rows ran for more than 38
minutes; either bound finishes in seconds. The limit of 3 keeps recall but learns twice the
true number of edges (126 against 66); the rule of 5 keeps precision and costs recall at 100
rows, where no PC variant does well. So the toolkit path (`PCStable.learnInto`, the learning
dialog's PC-stable entries) uses the rule of 5; `PCStable` itself keeps no bound by default.
win95pts was not measured.

Reproduce it with `PCStableBound` (from the repository root, after building the plug-in; run each
large configuration under `timeout`, since an unbounded run on hailfinder at 10,000 rows does not
finish in half an hour):

```sh
java -cp "modules/unbbayes.learning/target/classes:$(cat modules/unbbayes.learning/bench/work/classpath.txt)" \
    unbbayes.learning.bench.PCStableBound --networks sachs,child,insurance --sizes 100,1000,10000
```
