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

`run.sh` builds the Learning plug-in, downloads the networks, samples the data, runs the pgmpy
baselines (if `setup-python.sh` was run) and the R bnlearn baselines (if `Rscript` and bnlearn
are installed), runs the UnBBayes learners and writes both files. Options go to the Java runner:
`--networks asia,sachs --sizes 100,1000 --seeds 1 --timeout 300`. Set `BENCH_OUT` to write the
results somewhere else than the docs. The full run took about 70 minutes on an Apple M5 Max; 50 of them are the five CBL runs that hit the time limit.
Details are in the [bench README](https://github.com/UnBBayes/unbbayes/tree/main/modules/unbbayes.learning/bench).

## Method

**Networks.** Asia (8 nodes, 8 arcs), Sachs (11, 17), Child (20, 25), Insurance (27, 52) and
Alarm (37, 46) from the [bnlearn repository](https://www.bnlearn.com/bnrepository/). They are
downloaded at run time and checked against SHA-256 digests, not committed: the repository's
pages are CC BY-SA and each network comes from its own publication.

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
| UnBBayes Tabu (BIC), bootstrap 50 > 0.5 | the averaged network of tabu search with BIC over 50 bootstrap resamples: the connections found in more than half of them ([#833](https://github.com/UnBBayes/unbbayes/issues/833); see [below](#bootstrap-arc-strength)) |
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
