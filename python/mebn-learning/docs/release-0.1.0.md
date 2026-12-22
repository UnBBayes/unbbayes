# mebn-learning 0.1.0: the release page

For Rommel's go. Nothing here is tagged or published yet.

## What ships

- **The package** `mebn-learning` (import name `mebn_learning`), LGPL-3.0-or-later, under `python/mebn-learning/`: its own `uv` project,
  Python 3.11 or 3.13. Commands: `learn`, `report`, `generate`, `import`, `datasets`, `measure`.
- **The generator**: `mebn-learning generate`, with the sets G-main, G-large, G-shift and G-out (`docs/generator.md`).
- **The evaluation plan** (`docs/evaluation-plan.md`) and **the run freeze** (`docs/run-freeze.md`) that the confirmation run used.
- **Reports**: the verdicts of the confirmation run (links below).
- Not shipped: PyPI package, Java module, any claim that a learned theory runs in UnBBayes (the PM's condition on every note, doc and
  post of this release; the export check is the first work of 0.2.0).

## Install

You need [uv](https://docs.astral.sh/uv/) (0.13 or later). From a clone of the repository (a sparse checkout is enough):

```bash
git clone --depth 1 --filter=blob:none --sparse https://github.com/UnBBayes/unbbayes.git
cd unbbayes && git sparse-checkout set python/mebn-learning
cd python/mebn-learning
uv run mebn-learning --version
```

The first `uv run` builds the environment.

## First use, as a user sees it

Tested on a fresh sparse clone of `main` on 15 December 2026 (macOS arm64, uv 0.13.12). The output below is what the commands
printed (the version reads `0.1.0.dev0` until the release sets it); only the folder paths are shortened.

```text
$ uv run mebn-learning --version
mebn-learning 0.1.0.dev0

$ uv run mebn-learning learn examples/example
wrote examples/example/learned/theory.json and examples/example/learned/report.md

$ uv run mebn-learning generate /tmp/gen --seed 1234 --config G-main --root-entities 100
wrote G-main (seed 1234) data, truth.json to /tmp/gen

$ uv run mebn-learning learn /tmp/gen
wrote /tmp/gen/learned/theory.json and /tmp/gen/learned/report.md

$ uv run mebn-learning report /tmp/gen/learned/theory.json
wrote /tmp/gen/learned/report.md

$ uv run mebn-learning import tests/fixtures/uw-cse-like /tmp/uw
wrote /tmp/uw (4 types, 6 templates, 92 rows)

$ uv run mebn-learning datasets   # first two lines
uw-cse: tables person, course, advisedBy, taughtBy
  source: CTU Prague relational data repository, through the mirror stanford-star/redelex (evaluation plan, section 2.3)
  licence: no licence found stated (research lead's lookup, 2026-12-13; the repository's site did not answer); re-check before any use
```

What each command did: `learn` on the bundled example folder writes `theory.json` and `report.md` to `examples/example/learned/`;
`generate` writes a data set with its planted theory (`truth.json`) to a folder; `learn` on that folder learns it back; `report`
renders `report.md` again from a `theory.json`; `import` reads a relational database into a data folder; `datasets` lists the real data
sets of the plan (nothing is downloaded: their licences were not found stated).

The learned report of a generated set lists, per template, the most probable parents with a table row per parent state, then every
candidate arc with its probability and its source (`data`: counts only). Compare it with `truth.json` to see what was planted. The
folder format is in the README ("Data folder format"); the plan's preprocessing for real databases is in `docs/loaders.md`.

## The verdicts

The confirmation run on generated data (plan 1.1, 200 theories per data set, 10,000 resamples of whole theories, intervals
uncorrected). Verdicts are the research lead's, as the frozen code printed them, each checked against `tests.json` by the reviewer.

| Hypothesis | Verdict | Run freeze | Where |
|---|---|---|---|
| H1: the relational learner finds more of the true parents than the one-row baseline | supported (3 of 3) | first, `c34e46425635ed5321d8b09e946bdc58cc632d2a` | [#1719](https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7722447248) |
| H2: context gates are recovered, rarely invented, and help | supported (9 of 9) | first | same |
| H6 (A), (B): the lead holds at other fan-ins, more related instances cost nothing | supported (3 of 3, 2 of 2) | first | same |
| H6 (C): a count-sensitive mechanism needs the noisy-or candidate | supported (2 of 2) | second, `984461d54d12d060a78669f0fff0063cb4c926d6` (R21) | [#1719](https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7723866972) |
| **H6** as a whole | **supported (7 of 7)** | | same |

The exit of the release (H1 and H2 supported) is met. Run facts and file hashes of the five commands and the rerun:
[first run](https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722351372), [error streams](https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722609318),
[rerun](https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7723801041). Ruling R21 (the rounding error of the first
part (C) run, and the second freeze): [#1779](https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722420876). The first
part (C) run is published whole, and taken at face value it fails; the study's report prints both readings.

What these verdicts do not say: the data come from our own generator (threat T1 of the plan), so they say that the learner recovers
what was planted and that gates behave as claimed, and nothing about model-written domains, real data or other techniques.

## Reproduce the confirmation run

The release tag is not a run-freeze commit, so the registered records reproduce only from `c34e46425635ed5321d8b09e946bdc58cc632d2a` (`h1`, `h2`, `h6a`, `h6b`) and from `984461d54d12d060a78669f0fff0063cb4c926d6` (`h6c-confirm`): check out one of those commits, and give it to `--freeze`. A run from the tag is a reproduction, not a confirmation.

`docs/run-freeze.md` has the exact commands, the reference platform (macOS arm64, CPython 3.11, numpy 2.4.6, scipy 1.17.1) and the
costs: about 14 minutes for the five commands at 4 jobs (838 s in the page's table), and about 2 more for a rerun of `h6c-confirm`. Records are byte-identical only on that platform; elsewhere compare with the page's
tolerances.

## The release checklist (for the go)

- [ ] Rommel says go.
- [ ] Set the version to 0.1.0 in `pyproject.toml`, `src/mebn_learning/__init__.py` and `uv.lock` (the version string is the only
      change; the research lead's rule that a code change after the run freeze is a second freeze is read as not covering it: the
      Uber TL and the research lead confirm in the PR).
- [ ] Tag `mebn-learning-v0.1.0` on the merge commit (name proposed; the Uber TL confirms) and publish a GitHub release whose notes
      are the 0.1.0 section of `CHANGELOG.md`.
- [ ] The notes, docs and news posts say nothing that implies a learned theory runs in UnBBayes (PM's condition).
- [ ] This release does not deploy the docs site (docs go live only with a core or docs release; `docs/developer/docs-on-release.md`).
- [ ] Close #1719 (with the verdict links), #1720 or move it to 0.2.0, and #1721; 0.2.0 activates when 0.1.0 is released.
