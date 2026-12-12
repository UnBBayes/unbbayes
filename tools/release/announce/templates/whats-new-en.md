# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows [{{published}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{published}}),
published on 6 December 2026 as the first release from GitHub since 4.22.18 (March 2020). Download {{core}} from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
and follow [Install and run](../get-started/install.md). The announcement is on the home site:
[UnBBayes {{core}}: security and reliability fixes](https://unbbayes.org/news/2026-12-core-stable/); the one for {{published}}, with before and after pictures, is
[UnBBayes {{published}}: a new editor](https://unbbayes.org/news/2026-12-new-editor/). This page lists every change: first what is new since {{published}}, then
everything since 4.22.18.

![asia.net in the {{core}} editor](../assets/whats-new/after/light/02-edit.png#only-light)
![asia.net in the {{core}} editor](../assets/whats-new/after/dark/02-edit.png#only-dark)

*Em português: [Novidades da versão {{core}}](../pt/novidades.md).*

## New since {{published}}

{{published}} was published on 6 December 2026. {{core}} adds {{since_bugs}} bug fixes (numbers {{since_bug_first}} to {{since_bug_last}} in
[`RELEASE.txt`](../../RELEASE.txt)), two small user-visible features and a new version of three plug-ins.

### Security

- **XMLBIF files can no longer read your files.** The XMLBIF (`.xml`) readers resolved *external XML entities*
  (XXE): a crafted file could make UnBBayes read a local file or contact a URL (#752). They now refuse any
  `DOCTYPE` declaration. UnBBayes {{published}} and older are affected, in the desktop application, the MCP server
  and the web import. The [security note](security-xmlbif-xxe.md) says what to do; until you upgrade, open
  XMLBIF files only from people you trust.

### Files

- **Saving is atomic** (#1035): a `.net`, `.dne` or `.xml` file is written to a temporary file next to the
  target and then renamed over it, so a failure in the middle leaves the old file intact instead of a
  half-written one.
- Round trips that lost data are fixed: a `.net` node name with a space, comma, quote, backslash or open
  parenthesis (#775, #879) and a `#` in an explanation text; a tab or line feed in an XMLBIF node or state name
  (#777). A truncated `.net` file now reports that it does not conform instead of throwing a
  `NullPointerException` (#776), and networks whose stored tables carry tiny float noise, such as
  `Pathfinder.net`, compile instead of being refused as "not a distribution" (#714).

### Inference

- Junction tree: absorbing a message was wrong when the tables listed their variables in different orders
  (#815); propagations in one session shared temporary tables and could corrupt each other (#816); after one
  huge table every later propagation was up to 228 times slower (#838); marginals lost precision on very large
  cliques (#847); inference no longer depends on object identity hash codes (#760).
- Evidence: the joint probability of "not state" on a node with three or more states was wrong (#920);
  entering a new soft-evidence likelihood without a reset applied the old and the new one (#921); conditional
  soft evidence on nodes with no common clique gives a clear error instead of a `NullPointerException` (#922).
  Influence diagrams: the probability of evidence was 0 after any finding and chance marginals were not
  normalised (#193). `getAllDSeparatedNodes` missed nodes when given every node of the network (#192).

### The editor

- The window, Dock, About dialog and launcher icons show the **new UnBBayes brand mark**, the same as the
  website's (#1271).
- Resizing or moving a node while its arcs were being added or removed could throw a
  `ConcurrentModificationException` (#1289).
- The learning dialog's English title is "Edit the Learned Network" (#245), and menus that plug-ins add never
  come after **Help**, which is always the last menu (#242).

### Plug-ins

- **Learning** ({{plugin:unbbayes.learning}}): new structure-learning algorithms (BDeu, BIC, AIC and K2 scores; tabu search and hill
  climbing with restarts; PC-stable; greedy equivalence search; max-min hill climbing; bootstrap arc strength),
  required and forbidden arcs, and a parameter fitter with priors and EM. Tools > Learning fills in missing
  values with one EM over the whole network.
- **LPE junction tree** ({{plugin:unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm}}) and **Noisy-MAX** ({{plugin:unbbayes.prs.bn.inference.extension.NoisyMax}}): algorithm names, option panels, tab names and
  status texts follow the interface language (#534, #554).

### For developers

- A plug-in can name a **resource bundle** for the names and descriptions of the probability-function panels it
  adds (the optional parameter `resourceBundle` of the `ProbabilityFunctionPanel` extension point), so their tab
  names follow the user's language (#554).
- In the [action layer](../developer/action-layer.md), `remove_node` no longer fails after `set_states` on a
  compiled network (#789).

## Since 4.22.18

Everything below was already in {{published}} (the plug-in table also shows the changes above).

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
| Learning (`unbbayes.learning`) | {{plugin:unbbayes.learning}} | New structure-learning algorithms since {{published}} (above); fixes to TAN, EM with missing data, weighted rows and parameter learning; data-loading errors are reported. |
| Incremental learning | {{plugin:unbbayes.learning.incrementalLearning}} | The new data set is used in the structure search. |
| MSBN | {{plugin:unbbayes.prs.msbn}} | Folders with extension-less files load; saving as XMLBIF works. |
| MEBN Gibbs sampling | {{plugin:unbbayes.prs.mebn.simulation.sampling.GibbsSampling}} | Has a ZIP for the first time. |
| LPE junction tree | {{plugin:unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm}} | Stable Bayes-factor edge strength; permanent evidence fixed; names and texts in English and Portuguese. |
| Monte Carlo sampling | {{plugin:unbbayes.simulation.montecarlo.sampling}} | Cancelling the network file chooser no longer throws an exception (also for likelihood weighting and Gibbs sampling). |
| Data mining (UnBMiner, experimental) | {{plugin:unbbayes.datamining}} | Windows in English and Portuguese; naive Bayes probabilities add up to 1 again (the Laplace correction was added once per value). |
| Noisy-MAX | {{plugin:unbbayes.prs.bn.inference.extension.NoisyMax}} | Weights and epsilon accept a decimal comma; names and texts in English and Portuguese. |
| OOBN | {{plugin:unbbayes.prs.oobn}} | Compiling gives the sections in the same order every time; English texts fixed. |
| MEDG (multi-entity decision graphs, experimental) | {{plugin:unbbayes.prs.medg}} | Opens its example offline; a tested try-it tutorial. The decision window opens on the question asked; its options are in Portuguese too. |
| MLN, SBN, PRM, metaphor, UMP-ST (experimental) | see the release notes | Their ZIPs load; fixes listed in each `RELEASE.txt`. |

The complete table of plug-in ZIPs, with the plug-ins each one needs, is in the
[release notes](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}).

## For developers

- An **action layer**: a Java API to build, edit and query Bayesian networks without the GUI. See
  [Action layer](../developer/action-layer.md).
- Java 21 and Maven; one command builds the core (`mvn package`) and an aggregator builds every module.
- GitHub Actions CI with about 850 tests that run headless, plus the plug-in ZIP check and the tutorial tests.
- The tutorials on this site are tested: CI repeats each tutorial's steps through the API and checks every
  number the page shows. The API tutorials' 25 Java programs are compiled and run against the installed
  plug-in ZIPs, now including PR-OWL 2 (Protégé and RL), MEBN Gibbs sampling and Noisy-MAX, PRM 2 and AFIN.
- Documentation moved from the SourceForge wiki to this site; see [About the wiki copy](../wiki/README.md).

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
