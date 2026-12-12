# What's new in {{core}}

UnBBayes {{core}} (December 2026) is the first release since 4.22.18 (March 2020) and the first published on
GitHub. Download it from the [{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
and follow [Install and run](../get-started/install.md). The announcement, with before and after pictures,
is on the home site: [UnBBayes {{core}}: a new editor](https://unbbayes.org/news/2026-12-new-editor/). This page lists every change.

![asia.net in the {{core}} editor](../assets/whats-new/after/light/02-edit.png#only-light)
![asia.net in the {{core}} editor](../assets/whats-new/after/dark/02-edit.png#only-dark)

*Em português: [Novidades da versão {{core}}](../pt/novidades.md).*

## Version numbers

Every component of UnBBayes is numbered `major.features.bugs`, counting features and bug fixes since its first
release. From 4.22.18 to {{core}} the core gained **{{features}} features** (numbers {{feature_first}} to {{feature_last}}) and **{{bugs}} bug fixes**
({{bug_first}} to {{bug_last}}). The full list, with the GitHub issue of each item, is in [`RELEASE.txt`](../../RELEASE.txt). Each
plug-in has its own number and `RELEASE.txt` in its module. "Names and versions" in
[CONTRIBUTING.md](../../CONTRIBUTING.md) explains the scheme.

## Requirements

- **Java 21.** UnBBayes is built and tested with Java 21.
- The download is `unbbayes-{{core}}.zip`; the program inside is `unbbayes.jar`. Plug-ins are separate ZIPs
  on the same release page.

## The editor

| What | Where to read more |
|---|---|
| A new look (FlatLaf) with **light, dark and system themes**: the sun, moon and screen buttons in the toolbar. The canvas and the probability table editor follow the theme. | [The Bayesian network editor](../user-guide/editor.md) |
| **Modern node shapes** and SVG icons. The table, decision, utility and continuous node editors are restyled like the canvas. | |
| An **Edit menu** with Undo, Redo, Cut, Copy, Paste, Delete and Select All. Cut, copy and paste keep the arcs between the copied nodes and their tables. | |
| **Undo and redo for every edit**: adding, deleting, moving and resizing nodes; arcs; names, descriptions, states and table cells. | |
| **Zoom and pan** the canvas (also pinch zoom on a Mac trackpad), and **View → Show Grid**. | |
| **⌘ shortcuts on macOS**, Ctrl elsewhere. | |
| The **evidence tree** drawn like the canvas, in the order you choose: graph position, alphabetical, evidence first or file order. Its numbers use the decimal separator of the interface language. | [Your first Bayesian network](../get-started/first-network.md) |
| **Help → User guide** opens this site, in Portuguese when the interface is in Portuguese. The old built-in help is gone. | |
| Settings are saved per user, in `~/.unbbayes/config.cfg`. | |
| **Global Options** lists one algorithm per row, sorted by name, with its whole name. | |

## Files

- Influence diagrams load and save in Netica's **`.dne`** format.
- Many fixes to `.dne`, `.net` and XMLBIF: escaping of strings and labels, node names with parentheses,
  files without an extension, parents in the order of the table, the XMLBIF 0.4 writer. Every format now has
  round-trip tests.
- Problems that do not stop a file from loading are **listed after opening it**, translated, with their line
  numbers, instead of being printed on the console.

See [File formats](../reference/file-formats.md).

## Inference and evaluation

- Compiling and evaluating **run in the background and can be cancelled**: the window no longer freezes on a
  large network.
- The evaluation dialog is in English and Portuguese. The Monte Carlo and likelihood-weighting evaluations
  use the exact posterior of each sampled evidence and give a real error estimate; exact evaluations that are
  too large are refused instead of running out of memory.
- Fixes to likelihood evidence (virtual nodes that stayed after a reset) and to findings lost after an
  evaluation.

See [Inference and learning algorithms](../reference/algorithms.md).

## Plug-ins

Every plug-in is now built from this repository against the current core, and CI installs each plug-in ZIP
into a fresh download and checks that it loads. The **supported** plug-ins each have a tested
[tutorial](../tutorials/index.md); the **experimental** ones have a short try-it page.

| Plug-in | Version | Main changes |
|---|---|---|
| MEBN / PR-OWL (`unbbayes.prs.mebn`) | {{plugin:unbbayes.prs.mebn}} | A query service that runs without the GUI; clearer SSBN errors and warnings. |
| PR-OWL 2 (`unbbayes.gui.mebn.ontology.protege`) | {{plugin:unbbayes.gui.mebn.ontology.protege}} | The ZIP loads again; opening a second PR-OWL 2 file no longer shows the first file's ontology. |
| PR-OWL 2 text mode | {{plugin:unbbayes.prs.mebn.ontology.prowl2.textmode}} | Imported ontologies are resolved from local copies. |
| Learning (`unbbayes.learning`) | {{plugin:unbbayes.learning}} | Fixes to TAN, EM with missing data, weighted rows and parameter learning; data-loading errors are reported. |
| Incremental learning | {{plugin:unbbayes.learning.incrementalLearning}} | The new data set is used in the structure search. |
| MSBN | {{plugin:unbbayes.prs.msbn}} | Folders with extension-less files load; saving as XMLBIF works. |
| MEBN Gibbs sampling | {{plugin:unbbayes.prs.mebn.simulation.sampling.GibbsSampling}} | Has a ZIP for the first time. |
| LPE junction tree | {{plugin:unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm}} | Stable Bayes-factor edge strength; permanent evidence fixed. |
| Monte Carlo sampling | {{plugin:unbbayes.simulation.montecarlo.sampling}} | Cancelling the network file chooser no longer throws an exception (also for likelihood weighting and Gibbs sampling). |
| Data mining (UnBMiner, experimental) | {{plugin:unbbayes.datamining}} | Windows in English and Portuguese; naive Bayes probabilities add up to 1 again (the Laplace correction was added once per value). |
| Noisy-MAX | {{plugin:unbbayes.prs.bn.inference.extension.NoisyMax}} | Weights and epsilon accept a decimal comma. |
| OOBN | {{plugin:unbbayes.prs.oobn}} | Compiling gives the sections in the same order every time; English texts fixed. |
| MEDG (multi-entity decision graphs, experimental) | {{plugin:unbbayes.prs.medg}} | Opens its example offline; a tested try-it tutorial. The decision window opens on the question asked; its options are in Portuguese too. |
| MLN, SBN, PRM, metaphor, UMP-ST (experimental) | see the release notes | Their ZIPs load; fixes listed in each `RELEASE.txt`. |

The complete table of plug-in ZIPs, with the plug-ins each one needs, is in the
[release notes](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}).

## For developers

- An **action layer**: a Java API to build, edit and query Bayesian networks without the GUI. See
  [Action layer](../developer/action-layer.md).
- The **MCP server 1.0** (a separate download with its own version): an AI assistant such as Claude or ChatGPT can
  build and query networks with UnBBayes, on your computer, and quote the numbers UnBBayes computes. See
  [MCP server](../developer/mcp-server.md).
- Java 21 and Maven; one command builds the core (`mvn package`) and an aggregator builds every module.
- GitHub Actions CI with about 850 tests that run headless, plus the plug-in ZIP check and the tutorial tests.
- The tutorials on this site are tested: CI repeats each tutorial's steps through the API and checks every
  number the page shows. The API tutorials' 25 Java programs are compiled and run against the installed
  plug-in ZIPs, now including PR-OWL 2 (Protégé and RL), MEBN Gibbs sampling and Noisy-MAX, PRM 2 and AFIN.
- Documentation moved from the SourceForge wiki to this site; see [About the wiki copy](../wiki/README.md).

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
