# Inference benchmarks (issue #807)

Measurement code for the performance study
[Where inference spends its time](../../docs/research/performance/inference-performance.md).
Nothing here is shipped; it uses the public API of the core jar and a few prototype kernels kept
in the benchmark files themselves. **This code is compiled, but not run, in CI**: the unit test
`BenchSourcesCompileTest` compiles every `.java` file here against the core on each build, so a core
API change that breaks it fails the build (issue #1031). `tools/bench/run.sh stats examples/bn/net/asia.net`
is still a quick local check that it runs. `run.sh` caches the class path in `target/bench-classpath.txt` and rebuilds it when
`pom.xml` is newer; delete the file to force a rebuild.

| File | What it does |
|---|---|
| `InferenceBench.java` | The harness. Times the junction tree (compile, propagation, batches of evidence cases, parallel runs), likelihood weighting, the second-order algorithm and the evaluation, through the public API. Also holds the prototypes: a "flat" junction tree on primitive arrays with precomputed index maps, and a flat likelihood-weighting sampler. Exports networks to JSON for the Python proxies. |
| `VectorBench.java` | Ceilings for SIMD (Java Vector API, incubating) and intra-table threads on the two junction-tree kernels. |
| `gpu_proxy.py` | The same kernels and a batched junction tree / likelihood weighting in NumPy, PyTorch CPU and PyTorch MPS (the Apple GPU), to see where a GPU would pay. |
| `before-after.sh` | Compares two compiled checkouts (before and after a change) on the #839 and #840 workloads, in turns, and prints a CSV with the load average of each run. |
| `run.sh` | Runs `InferenceBench.java` with the JDK source launcher and the core class path. |
| `sweep-jt.sh`, `sweep-other.sh`, `sweep-statics.sh`, `sweep-forks.sh` | The runs behind the note; they write `docs/research/performance/data/*.csv`. `sweep-forks.sh` repeats the headline rows in 5 JVMs, waiting for a low load average first. Errors go to `target/bench/*.err`. |

## Running

Build the core first, then run a sweep or a single command. On a Mac where windows must stay off
the main screen, set `JAVA_TOOL_OPTIONS` as the project's display rules say; nothing here opens a
window.

```sh
mvn -q -DskipTests install
tools/bench/sweep-jt.sh          # ~10 min: junction tree, UnBBayes vs flat prototype
tools/bench/sweep-other.sh       # ~10 min: sampling, second order, evaluation, threads, exports
tools/bench/sweep-statics.sh     # ~3 min: static temporaries on/off, one thread (#816)
tools/bench/sweep-forks.sh       # ~10-30 min: headline rows and statics in 5 JVMs each, precision

# single commands
tools/bench/run.sh stats examples/bn/net/alarm.net "syn:n=200,k=3,p=3,w=8,seed=1"
tools/bench/run.sh jt examples/bn/net/alarm.net 2000 3       # network, cases, findings per case
tools/bench/run.sh flat examples/bn/net/alarm.net 2000 3
tools/bench/run.sh par examples/bn/net/alarm.net 4000 3 8 true   # ... threads, static singletons on/off
tools/bench/run.sh lw examples/bn/net/alarm.net 10000,100000,1000000
tools/bench/run.sh so src/test/resources/N1N2N3_counts.net 100
tools/bench/run.sh eval examples/bn/dne/AirID_2009_new3_rnc.net TargetType UHRR_Confusion,ModulationFrequency,PRF 100000
tools/bench/run.sh pollute examples/bn/net/alarm.net 2000 24
tools/bench/run.sh headline examples/bn/net/alarm.net 2000 1     # one fork of the headline rows
tools/bench/run.sh precision "syn:n=200,k=3,p=3,w=10,seed=1" 3  # float vs an all-double reference
tools/bench/run.sh export examples/bn/net/alarm.net target/bench/alarm.json 4096 3

# profiling: JVM options go before "--"
tools/bench/run.sh -XX:StartFlightRecording=filename=target/bench/alarm.jfr,settings=profile -- jt examples/bn/net/alarm.net 20000 3
jfr view hot-methods target/bench/alarm.jfr

# SIMD ceilings
java --add-modules jdk.incubator.vector tools/bench/VectorBench.java

# GPU proxies (Python through uv; needs the exports above)
uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py kernel --csv docs/research/performance/data/gpu-kernel.csv
uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py jt target/bench/alarm.json --csv docs/research/performance/data/gpu-jt.csv
uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py lw target/bench/alarm.json --csv docs/research/performance/data/gpu-lw.csv
# second set (vectorised evidence timed apart, all marginals copied back, larger batches, 18 CPU threads)
uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py jt target/bench/Pathfinder.json --csv docs/research/performance/data/gpu-jt2.csv --max-cells 3e9 --threads 18
# Alarm MPS plateau check: 3 separate processes, load recorded before and after each
for r in 1 2 3; do sysctl -n vm.loadavg; uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py jt target/bench/alarm.json --csv docs/research/performance/data/gpu-alarm-plateau.csv --devices torch-mps --batches 16384,65536,262144; done
```

The torch versions are pinned because the GPU numbers depend on them; `gpu_proxy.py --threads N`
sets PyTorch's CPU threads (the second set of runs used 18).

Synthetic networks are written as `syn:n=NODES,k=STATES,p=MAX_PARENTS,w=WINDOW,seed=S`: node *i*
takes up to *p* parents among the *w* nodes before it, so *w* bounds the treewidth and controls the
clique sizes.

## Output

CSV columns: `network, workload, param, samples, median_ms, min_ms, max_ms, per_unit_us, unit`.
Times are per call after at least 1 s of warm-up; calls shorter than 20 ms are repeated inside each
sample. `median_ms` is the median of `samples` samples; `min_ms` and `max_ms` give the spread.
Lines starting with `#` are notes (structure statistics, correctness checks).

## Correctness checks built in

- `flat`: the flat junction tree's marginals against UnBBayes' for the first 50 cases.
- `par`: every parallel case against the same case run sequentially.
- `lw`: the flat sampler's estimate (2·10^5 samples) against the exact marginals.
- `gpu_proxy.py jt` / `lw`: the batched GPU/CPU results against the marginals UnBBayes exported.
