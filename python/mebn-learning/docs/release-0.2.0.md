# mebn-learning 0.2.0: the release page

**MEBN Learning 0.2.0 · A learned theory runs in UnBBayes.** A learned theory is exported as an MTheory that UnBBayes opens,
queries and compares with the original. The whole cycle runs headless in one command or from a menu item inside UnBBayes.

## What ships

- **The package** `mebn-learning` 0.2.0 (import name `mebn_learning`, LGPL-3.0-or-later) under `python/mebn-learning/`. New
  commands since 0.1.0:
  - `export` and `query`: a learned theory as a UBF file, and SSBN queries on it;
  - `e2e`: the headless cycle in one command;
  - `compare`: the learned theory against the original (structure, parameters, queries);
  - `setup-java`: downloads the bridge jar once.
- **The Java bridge jar** `mebn-learning-bridge-0.2.0.jar`, a release asset with its `.sha256`. It holds the module's classes,
  the released core 4.50.0 and the released MEBN plug-in 1.23.0, so `export`, `query` and `compare` run without Maven.
  `setup-java` fetches it.
- **A preview UnBBayes plug-in** `unbbayes.learning.mebn-0.2.0-dist.zip`, a release asset with its `.sha256`, for UnBBayes
  4.50.0 or later with the MEBN plug-in 1.22.0 or later (1.23.0 recommended). It adds Tools > "Learn MTheory from data... (preview)", in EN and PT.
  It is a preview: it runs the `mebn-learning` program, which you install separately, and its dialog may change.
- **Learn-back tooling** (#2567): the run record (`docs/l-back/run-record.md`), `python -m mebn_learning.lback_run` and its
  amendments 1, 2 and 4. It is research tooling for the learn-back (demonstration), on development data, not confirmation. This
  release carries no learn-back results.
- **Not shipped:** a PyPI package, anything on Maven Central, and research verdicts.

## Install

You need [uv](https://docs.astral.sh/uv/) 0.13 or later, and Java 21 on the PATH for the bridge (the version UnBBayes is
built and tested with).

```bash
uv tool install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning"
mebn-learning --version
mebn-learning setup-java
```

For the menu item inside UnBBayes, install UnBBayes 4.50.0 and the MEBN plug-in
[1.23.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.23.0). The menu item also works with MEBN 1.22.0, but there your own
queries in the MEBN window can show zeros instead of an error when the findings are impossible (#2731). Then unzip
`unbbayes.learning.mebn-0.2.0-dist.zip` from this release into the `plugins` folder of your UnBBayes folder, and start
UnBBayes.

Each release asset has a `.sha256` file next to it. To check a download: `shasum -a 256 -c <file>.sha256`.

## First use, as a user sees it

With the tutorial's example (Vehicle Identification, its MTheory and population file downloaded as the
[GUI tutorial](../../../docs/tutorials/mebn-learning-gui.md) says):

```text
$ mebn-learning --version
mebn-learning 0.2.0
$ mebn-learning setup-java
bridge jar ready: ~/Library/Caches/mebn-learning/bridge/0.2.0/mebn-learning-bridge-0.2.0.jar
$ mebn-learning e2e --mtheory VehicleIdentification.ubf --population VehicleIdentification.population.json --seed 7 --out vi-run
wrote vi-run/report.md: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), 5 questions (1 failed)
```

The run takes about 20 seconds on a laptop. The
[headless tutorial](../../../docs/tutorials/mebn-learning-headless.md) explains the report, the failed question included. Inside UnBBayes, the
menu item runs the same command and opens the original MTheory, the learned one and the report.

## Where to start

- The tutorials (#2583), EN and PT: in the UnBBayes window, `docs/tutorials/mebn-learning-gui.md` and
  `docs/pt/mebn-learning-na-janela.md`; headless, `docs/tutorials/mebn-learning-headless.md` and
  `docs/pt/mebn-learning-sem-janela.md`.
- The headless cycle: [e2e.md](e2e.md). The comparison report: [comparison-report.md](comparison-report.md).
- Export and query, with their limits: [export-mtheory.md](export-mtheory.md).
- The plug-in: [modules/unbbayes.learning.mebn/README.md](../../../modules/unbbayes.learning.mebn/README.md).
- Every change since 0.1.0, and where each is documented: [CHANGELOG.md](../CHANGELOG.md).

## Known limits

- The export's limits are in [export-mtheory.md](export-mtheory.md#limits-read-these-first). Known issue #2078: a query on an
  entity whose subclass is unobserved gets the family's default distribution.
- `compare` with your own questions, and queries in the MEBN window: many strong findings that contradict each other can give a
  wrong answer with no error. In the window, very many findings that agree can also show NaN or zeros instead of an answer ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)). `query` is not affected, and
  neither is the report of `e2e`, whose questions have no findings.
- `MODE` is learned but not exported ([scaling-related-instances.md](scaling-related-instances.md)).
- A query too large for exact inference: use Grounded Gibbs Sampling in UnBBayes (see the CHANGELOG's "Limits").
- The plug-in is a preview. On Windows it runs only an `.exe` given by its normal path (#2735).
