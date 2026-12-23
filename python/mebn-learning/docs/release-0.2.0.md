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
- **Learn-back tooling** (#2567): the run record (`docs/l-back/run-record.md`), `python -m mebn_learning.lback_run` and its
  amendments 1 to 4. It is research tooling for the learn-back (demonstration), on development data, not confirmation. This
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

For the menu item inside UnBBayes, install UnBBayes 4.50.0 and the MEBN plug-in 1.22.0. Then unzip
`unbbayes.learning.mebn-0.2.0-dist.zip` from this release into the `plugins` folder of your UnBBayes folder, and start
UnBBayes.

Checksums of the release assets:
<!-- TODO(release): the sha256 of both assets from the tag build, equal to those of the release-candidate build that the CoS tested. -->

## First use, as a user sees it

<!-- TODO(release): the transcript of the hand-off proof on the release-candidate build: install, setup-java, e2e on the
tutorial's example, query, then the menu item in UnBBayes (EN and PT pictures in the kit). -->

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
- `MODE` is learned but not exported ([scaling-related-instances.md](scaling-related-instances.md)).
- A query too large for exact inference: use Grounded Gibbs Sampling in UnBBayes (see the CHANGELOG's "Limits").
- The plug-in is a preview. On Windows it runs only an `.exe` given by its normal path (#2735).

## The release checklist (for the go)

- [x] #2805 (install command names the tag), #2808 (release folder holds only the assets) and #2825 (#2711) merged.
- [ ] Release-candidate build: main after #2825 plus the approved heads of #2674, #2826 and #2801, a `workflow_dispatch` dry run
      of `mebn-learning-bridge.yml`, green, with its SHAs, tree hashes and sha256 values on #1761 and in the kit.
- [ ] Hand-off proof: install and first use like a user, on that build, with logs (kit item 9).
- [ ] The CoS's own user test on the same zip (#2712's gate).
- [ ] Rommel says go on #1761.
- [ ] Merge #2674, #2826, #2801 (version 0.2.0) and this page with its TODOs filled in.
- [ ] Tag `mebn-learning-v0.2.0` from main. The tree hashes of `modules/unbbayes.learning.mebn` and `python/mebn-learning` and the
      sha256 values of both assets equal the candidate's, recorded on #1761; if not, rebuild at the tag and re-test.
- [ ] Merge the docs manifest PR (product `mebn-learning` at the tag). Publish the draft release with `--latest=false`, with
      the 0.2.0 section of `CHANGELOG.md` as its notes; record the Docs-site run that deployed (dispatch it if none ran).
- [ ] check_live, then the news post.
- [ ] No Maven Central upload (blocked until 2027-01-01).
