# mebn-learning

Reference learner and generator for MEBN / PR-OWL learning: the Python package of the UnBBayes project
`mebn-learning` (release mebn-learning-0.5.0, issue #4510; releases are tagged `mebn-learning-v<version>`). Research code with unit tests; it is not
published to PyPI. Licence: LGPL-3.0-or-later.

It is its own [uv](https://docs.astral.sh/uv/) project, apart from the client package in `../`.

## Use

Run from this folder (`python/mebn-learning/`); the first command creates the environment.

Learn from the bundled example: writes `theory.json` and `report.md` to `examples/example/learned/`.

```bash
uv run mebn-learning learn examples/example      # --min-support N marks table rows under N cases (default 20); --aggregators VALUE,ANY drops MODE (docs/aggregators.md); --prior CELL1 puts one imaginary case in every table cell (docs/cell-prior.md)
```

Generate a data set with a planted theory (the seed is required; there is no default). The sets G-main, G-large,
G-shift and G-out and every setting are described in [docs/generator.md](docs/generator.md):

```bash
uv run mebn-learning generate /tmp/my-data --seed 1234 --config G-main --root-entities 100
```

Render the report again from a theory file:

```bash
uv run mebn-learning report examples/example/learned/theory.json
```

The measures of the evaluation plan (H1, H2, H6 A and B; seeds from the checked-out commit, clean tree required) are
described in [docs/measures.md](docs/measures.md).
The H5 harness (held-out prediction on relational databases, A0 against `ONE`) is `mebn-learning h5`, described in
[docs/h5-harness.md](docs/h5-harness.md).
What part of a hand-built MTheory the learner's language can state is counted by `python -m mebn_learning.coverage`, described in
[docs/coverage.md](docs/coverage.md). The measures of usefulness (decision quality, repair effort, cost) are in
`mebn_learning.usefulness`, described in [docs/usefulness.md](docs/usefulness.md).

Read a relational database (a folder of CSV tables with a `database.json`, or a SQLite file) with the plan's
preprocessing; see [docs/loaders.md](docs/loaders.md). Nothing is downloaded:

```bash
uv run mebn-learning import tests/fixtures/uw-cse-like /tmp/uw-data
```

**For your own tables, start with `check-data`.** It lists every empty or unmatched key, empty value and unreadable file at once, applies your
choices and never changes your files; see [docs/own-data.md](docs/own-data.md):

```bash
uv run mebn-learning check-data my-tables /tmp/run
```

```bash
uv run mebn-learning datasets
```

Tests, including the checks of the score against brute force (numerical integration, sampler
frequencies, path semantics, normalisation):

```bash
uv run pytest
```

`export` and `query` (0.2.0) run a learned theory in UnBBayes through Java (`mebn-learning setup-java` fetches the Java side once, no Maven): see [docs/export-mtheory.md](docs/export-mtheory.md) (and read its limits first).
`mebn-learning learn-data` (0.3.0) learns from your own tables in one command: it checks them, tests on hidden rows how well each column is
predicted, learns the model and exports it for UnBBayes. See [docs/learn-data.md](docs/learn-data.md).

`mebn-learning save-data` (0.5.0) saves the rows of a `learn-data` run for the MEBN editor: see [docs/save-data.md](docs/save-data.md).
`mebn-learning ask` (0.3.0) asks about one row of your own tables, with its links and the rows that can change the answer filled in: see
[docs/ask.md](docs/ask.md). `mebn-learning ask-both` (0.3.0) asks the original and the learned model of an `e2e` run the same question: see
[docs/ask-both.md](docs/ask-both.md).

`mebn-learning compare RUN_DIR` (0.2.0) compares a learned theory with the MTheory its data were sampled from:
structure (arcs in both, missing, added, reversed, and the repair effort), parameters (total variation and KL per
attribute) and queries asked of both models on the sampled population only, through the module's `QueryWorld`. It writes `report.json` and
`report.md` into the run folder; see [docs/comparison-report.md](docs/comparison-report.md).

`mebn-learning e2e --mtheory X.ubf --population P.json --seed S --out DIR` (0.2.0) runs the whole cycle in one command, with no window: it
samples tables from an MTheory, then imports, learns, exports a UBF the GUI opens, and writes the comparison report. The same seed gives the same
files. See [docs/e2e.md](docs/e2e.md), and [docs/events.md](docs/events.md) for a program that follows the run.

## What `learn` writes

- `theory.json` (format `mebn-learning-theory/1`): per template, every candidate arc with its posterior
  inclusion probability and its `source` (`data`: counts only), the most probable parent set with
  aggregators and gate, the fitted probability table and the log evidence.
- `report.md`: the same as Markdown, every arc with its probability and source.

## Data folder format

`schema.json` (types, relations, templates with their number of states, subclasses and the order of
the templates), one `<Type>.csv` per entity type (`id`, one column per relation starting at the type,
one per attribute, one 0/1 column per subclass) and, for generated data, `truth.json`. Real databases come in through `import` (issue #1715).

## Limits (the pilot's, stated on purpose)

- The order of the templates is given, not learned.
- At most two parents per template; relational paths up to length 2.
- The posterior over parent sets is found by enumeration, so it does not scale to many candidate slots.
- A learned theory's query can be too large for exact inference in UnBBayes (its junction tree does not fit in memory). Then select **Grounded Gibbs Sampling** as the SSBN algorithm in UnBBayes (it needs three plug-ins: MEBN Gibbs, Gibbs sampling and Monte Carlo sampling, see [Install the MEBN plug-in](../../docs/tutorials/mebn.md#install-the-mebn-plug-in)) and check its warnings (R-hat and standard error); see [docs/export-mtheory.md](docs/export-mtheory.md) and the [MEBN tutorial, step 6](../../docs/tutorials/mebn.md#6-another-ssbn-algorithm-gibbs-sampling).
- Arc probabilities are posterior inclusion probabilities under a uniform inclusion prior: there is no
  elicited prior in this release. Recall of planted arcs is partial on small data.
- The numbers of the pilot (`pilot/`) and of the confirmation run of release 0.1.0 (H1, H2 and H6 supported, see
  [docs/release-0.1.0.md](docs/release-0.1.0.md)) all come from generated data. H5, held-out prediction, ran on three real databases
  on 23 December 2026 and is inconclusive: see entry 55 of [the freeze record](docs/evaluation-plan-freeze.md).

## Evaluation plan and pilot

- `docs/evaluation-plan.md` is the pre-registered evaluation plan, **frozen on 13 December 2026**
  (now version 1.8: version 1.0 with amendments 1 to 8; amendment 2 adds a learn-back demonstration on
  hand-built MTheories and measures of usefulness, and no hypothesis; amendment 3 adds benchmark B1 on
  data backed by an ontology, with hypothesis H11; amendment 4 caps the size of H9's queries; amendment 5 names the models that write the C-indep domains; amendment 6 fixes H5's real databases by the licence rule; amendment 7 adds the cell prior `CELL1` as a secondary form; amendment 8 lets a real database enter H5 only if it keeps something to predict): the hypotheses, the result that
  would refute each, the data and the thresholds, fixed before the confirmation runs. Its SHA-256 is
  in `docs/evaluation-plan.sha256`. `docs/evaluation-plan-freeze.md` lists the versions and says how
  to check the hash, how a change becomes an amendment, and how the confirmation seeds follow from
  the commit of the run freeze. A test fails if the text changes without its hash and version.
- `pilot/` is the research lead's pilot code with its results, as handed over: seven experiments and
  the re-run by model tier. It has its own uv project and is not part of the package, its lint or its
  tests. None of its numbers is a confirmation.

## Provenance

`src/mebn_learning/core.py` was copied from the pilot core of the research lead (`pilot/mebnlearn/core.py`). Since
then it has been extended with the generator settings of #1731 (the defaults reproduce the pilot's draws) and
formatted, so the two files differ on purpose (the checks of the pilot are in `tests/test_core_checks.py`). The examples folder
holds one generated data set (`generate --seed 7342103 --config G-main --root-entities 60 --set p_gated_theories=0`;
a test regenerates it and compares byte for byte).
