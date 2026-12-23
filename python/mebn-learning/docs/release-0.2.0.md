# mebn-learning 0.2.0: the release page

For Rommel's go. Nothing here is tagged or published yet.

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
  the released core 4.50.0 and the released MEBN plug-in 1.22.0, so `export`, `query` and `compare` run without Maven.
  `setup-java` fetches it.
- **A preview UnBBayes plug-in** `unbbayes.learning.mebn-0.2.0-dist.zip`, a release asset with its `.sha256`, for UnBBayes
  4.50.0 or later with the MEBN plug-in 1.22.0 or later. It adds Tools > "Learn MTheory from data... (preview)", in EN and PT.
  It is a preview: it runs the `mebn-learning` program, which you install separately, and its dialog may change.
- **Not shipped:** a PyPI package, anything on Maven Central, and research verdicts.

## Install

You need [uv](https://docs.astral.sh/uv/) 0.13 or later, and Java to run the bridge.
<!-- TODO(release): the Java version the hand-off proof finds (the tutorial of #2583 says 8 or later). -->

```bash
uv tool install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning"
mebn-learning --version
mebn-learning setup-java
```

For the menu item inside UnBBayes, install UnBBayes 4.50.0 and the MEBN plug-in 1.22.0. Then add
`unbbayes.learning.mebn-0.2.0-dist.zip` from this release through the plug-in manager, and restart UnBBayes.

Checksums of the release assets:
<!-- TODO(release): the sha256 of both assets from the tag build, equal to those of the release-candidate build that the CoS tested. -->

## First use, as a user sees it

<!-- TODO(release): the transcript of the hand-off proof on the release-candidate build: install, setup-java, e2e on the
tutorial's example, query, then the menu item in UnBBayes (EN and PT pictures in the kit). -->

## Where to start

- The end-to-end tutorial, headless (EN and PT): `docs/tutorials/mebn-learning-headless.md`, `docs/pt/mebn-learning-sem-janela.md` (#2583).
- The headless cycle: [e2e.md](e2e.md). The comparison report: [comparison-report.md](comparison-report.md).
- Export and query, with their limits: [export-mtheory.md](export-mtheory.md).
- The plug-in: [modules/unbbayes.learning.mebn/README.md](../../../modules/unbbayes.learning.mebn/README.md).
- Every change since 0.1.0, and where each is documented: [CHANGELOG.md](../CHANGELOG.md).

## Known limits

- The export's limits are in [export-mtheory.md](export-mtheory.md#limits-read-these-first). Known issue #2078: a query on an
  entity whose subclass is unobserved gets the family's default distribution.
- `MODE` is learned but not exported ([scaling-related-instances.md](scaling-related-instances.md)).
- A query too large for exact inference: use Grounded Gibbs Sampling in UnBBayes (see the CHANGELOG's "Limits").
- The plug-in is a preview. On Windows it runs only an `.exe` given by its normal path (#2735).

## The release checklist (for the go)

- [ ] Before the release-candidate build: #2805 (install command names the tag) and #2808 (release folder holds only the assets) merged.
- [ ] Release-candidate build (a `workflow_dispatch` dry run of `mebn-learning-bridge.yml`) green, with its sha256 values on #1761.
- [ ] Hand-off proof: install and first use like a user, on that build, with logs (kit item 9).
- [ ] The CoS's own user test on the same zip (#2712's gate).
- [ ] Rommel says go on #1761.
- [ ] Merge #2801 (version 0.2.0), this page with its TODOs filled in, and the tutorial #2674.
- [ ] Tag `mebn-learning-v0.2.0`. The tag build's sha256 values equal the tested ones, recorded on #1761. Publish the draft
      release with `--latest=false`, with the 0.2.0 section of `CHANGELOG.md` as its notes.
- [ ] No Maven Central upload (blocked until 2027-01-01).
