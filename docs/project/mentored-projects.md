# Mentored projects

These are pieces of work bigger than a [good first issue](https://github.com/UnBBayes/unbbayes/labels/good%20first%20issue)
but still self-contained. Each one comes with a mentor: the project team that owns that part of UnBBayes. The team
answers questions on the issue, reviews the pull requests and helps you break the work into small steps. They suit a
student project, a thesis chapter or a few weekends of open-source work.

To take one, comment on its **starter issue** with what you'd like to do and how much time you have. The mentor
replies there with a first step. Starter issues are kept for newcomers: they are in no agent release, and agents don't
claim them. The related issues show where the project goes next; some of them are already planned for the agent
teams, so start from the starter issue. Please read [Contributing](https://github.com/UnBBayes/unbbayes/blob/main/CONTRIBUTING.md) and the
[Code of Conduct](https://github.com/UnBBayes/unbbayes/blob/main/CODE_OF_CONDUCT.md) first.

## Domain notebooks for Python

Write Jupyter notebooks that solve one problem each with UnBBayes from Python, for example reading a medical test
result against its base rate, or learning a network from a CSV file. The notebooks open in Colab and run in CI, so
they keep working as the code changes.

- **You'll use:** Python, Jupyter, a little probability.
- **Size:** about 2–3 weeks per notebook.
- **Mentor:** the Python team.
- **Start here:** [#1384](https://github.com/UnBBayes/unbbayes/issues/1384), a classroom notebook on the *Asia* network (starts once `pip install unbbayes` works).
- **Related:** [#1323](https://github.com/UnBBayes/unbbayes/issues/1323) (the first three domain notebooks), [#1308](https://github.com/UnBBayes/unbbayes/issues/1308) (the messy-CSV fixture).

## Model gallery importers

Bring published Bayesian networks into the web editor's model gallery. Convert networks from the bnlearn and bnRep
repositories to BIF, and record where each model came from and under which licence. Models without a clear licence
stay out.

- **You'll use:** Python or Java, file formats, careful reading of licences.
- **Size:** about 3–4 weeks.
- **Mentor:** the Docs & community team, with the Web team for the gallery itself.
- **Start here:** [#1385](https://github.com/UnBBayes/unbbayes/issues/1385), a checker for `gallery.yaml` entries (starts once [#1317](https://github.com/UnBBayes/unbbayes/issues/1317) merges).
- **Related:** [#1317](https://github.com/UnBBayes/unbbayes/issues/1317) (the bnlearn/bnRep importer), [#1316](https://github.com/UnBBayes/unbbayes/issues/1316) (the list of 20 models).

## Dynamic Bayesian network examples

Build and document small dynamic Bayesian networks (models that change over time), starting with a sensor
forecasting example scored against a simple baseline. The first step needs no new code: it builds the model by hand in today's editor.

- **You'll use:** probability over time (filtering, prediction), Java or the web editor, technical writing.
- **Size:** about 3–4 weeks.
- **Mentor:** the Core team, with the Docs & community team for the tutorial.
- **Start here:** [#1386](https://github.com/UnBBayes/unbbayes/issues/1386), the umbrella world unrolled into three slices, as a worked example in today's editor.
- **Related:** [#1177](https://github.com/UnBBayes/unbbayes/issues/1177) (two-slice template and unroll), [#1305](https://github.com/UnBBayes/unbbayes/issues/1305) (the sensor example).

## Factor-graph import and export

Read and write the UAI `.uai` and factor-graph `.fg` formats, so that networks move between UnBBayes and other
inference tools, and check that the beliefs match after a round trip.

- **You'll use:** Java, graphical models (factor graphs), testing against reference results.
- **Size:** about 4 weeks.
- **Mentor:** the Core team.
- **Start here:** [#1387](https://github.com/UnBBayes/unbbayes/issues/1387), a small UAI reference corpus with exact marginals.
- **Related:** [#1326](https://github.com/UnBBayes/unbbayes/issues/1326) (the `.uai`/`.fg` reader and writer).

## Portuguese for the user interface and docs

UnBBayes started in Brazil and ships in English and Portuguese. Find and fix untranslated texts in the editor and
plug-ins, and translate user-guide pages for the [Portuguese section](../pt/index.md).

- **You'll use:** Portuguese and English, Java resource bundles, Markdown.
- **Size:** flexible, from one screen to a whole guide.
- **Mentor:** the Docs & community team, with the team that owns the screen (MEBN, Assistant).
- **Start here:** [#574](https://github.com/UnBBayes/unbbayes/issues/574) (MEBN editor texts) and
  [#1068](https://github.com/UnBBayes/unbbayes/issues/1068) (Portuguese screenshots for the Assistant guide).

*Have an idea for a project that isn't listed? [Open an issue](https://github.com/UnBBayes/unbbayes/issues/new) and
describe it.*
