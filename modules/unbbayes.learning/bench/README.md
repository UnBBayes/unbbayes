# Learning benchmark

A reproducible benchmark of structure learning (issue #828). The method, the latest results and
what they mean are in [docs/developer/learning-benchmark.md](../../../docs/developer/learning-benchmark.md).

```sh
modules/unbbayes.learning/bench/setup-python.sh   # once, optional: pgmpy in bench/.venv
modules/unbbayes.learning/bench/run.sh            # everything; writes docs/developer/learning-benchmark-results.{md,csv}
```

`run.sh` needs the core installed in the local Maven repository (`mvn -q -DskipTests install` at
the repository root), Java 21 and network access on the first run (to download the networks).
Options are passed to the Java runner, for example a quick run:

```sh
BENCH_OUT=/tmp/bench modules/unbbayes.learning/bench/run.sh --networks asia,sachs --sizes 100,1000 --seeds 1
```

| File | What it does |
|---|---|
| `run.sh` | builds the plug-in, samples the data, runs the baselines and the UnBBayes learners, writes the results |
| `baselines_pgmpy.py` | pgmpy hill climbing (BIC) and PC-stable on the sampled files; needs `requirements.txt` |
| `baselines_bnlearn.R` | R bnlearn `hc` (BIC) and `pc.stable`, run only if `Rscript` and bnlearn are installed |
| `setup-python.sh` | creates `bench/.venv` with the pinned pgmpy |
| `work/` (ignored) | downloaded networks, sampled CSV files, the baselines' results, `run.log` |

Nothing here goes into the plug-in's jar except the Java classes in
`src/main/java/unbbayes/learning/bench`, which the scripts call.

## Adding a learner

Implement `unbbayes.learning.bench.StructureLearner` (a name and `Dag learn(LearningTask)`) and
register it in `LearningBenchmark.defaultLearners()` with a command-line key, or run it from Java:

```java
List<LearningBenchmark.Result> rows = new LearningBenchmark()
        .setWork(new File("modules/unbbayes.learning/bench/work"))
        .setNetworks(Arrays.asList("asia", "alarm"))
        .addLearner(myLearner)
        .run();
LearningBenchmark.writeCsv(rows, new File("results.csv"));
```

A learner outside Java writes one text file per run under `work/external/<tool>/` (format in
`ExternalResults`); the runner scores those files like its own results.

## Networks

Asia, Sachs, Child, Insurance and Alarm from the [bnlearn Bayesian network
repository](https://www.bnlearn.com/bnrepository/), in Hugin `.net` format. They are not committed:
the repository's pages are CC BY-SA and each network comes from its own publication, so the files
are downloaded at run time into `work/networks/` and checked against the SHA-256 digests in
`BenchmarkNetworks`.
