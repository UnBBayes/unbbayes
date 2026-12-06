UnBBayes {{core}} is the first release since 4.22.18 (2020, on SourceForge) and the first on GitHub. It brings a new editor, an Edit menu with undo and redo, faster and cancellable inference, fixes across file formats, inference and learning, and every plug-in rebuilt against the current core. Each supported plug-in has a tested tutorial.

- **Read about it:** [UnBBayes {{core}}: a new editor](https://unbbayes.github.io/news/2026-12-new-editor/) (the announcement, with before and after pictures) and [What's new in {{core}}](https://unbbayes.github.io/unbbayes/project/whats-new/).
- **Em português:** [Novidades da versão {{core}}](https://unbbayes.github.io/unbbayes/pt/novidades/).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.github.io/unbbayes/get-started/install/).

## Version numbers

UnBBayes numbers each component `major.features.bugs`, counted since its first release. Core {{core}} has {{features}} new features ({{feature_first}}–{{feature_last}}) and {{bugs}} bug fixes ({{bug_first}}–{{bug_last}}) since 4.22.18; they are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt). Each plug-in has its own number and `RELEASE.txt`. See "Names and versions" in [CONTRIBUTING.md](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/CONTRIBUTING.md). The release candidates (`vX.Y.Z-rcN`) carried the number they would become, so it went up as fixes found in them landed.

## What's new

**The editor**
- A new look (FlatLaf) with light, dark and system themes; the canvas and the probability table editor follow the theme (#7, #15).
- Modern node shapes and SVG icons; the table, decision, utility and continuous node editors restyled like the canvas (#50, #79).
- An **Edit menu**: Undo, Redo, Cut, Copy, Paste, Delete, Select All (#5, #9, #10). Cut, copy and paste keep arcs and tables.
- Undo and redo for every edit: adding, deleting, moving and resizing nodes; arcs; names, descriptions, states and table cells (#12, with fixes from trying the release candidates: #481–#484).
- Zoom and pan on the canvas (#59), View → Show Grid (#32), and ⌘ shortcuts on macOS, Ctrl elsewhere (#4).
- The evidence tree in the style of the canvas, with a choice of order: graph position, alphabetical, evidence first or file order (#33, #57); its numbers follow the interface language's decimal separator (#438).
- **Help → User guide** opens the [documentation site](https://unbbayes.github.io/unbbayes/), in Portuguese when the interface is in Portuguese. The old built-in help is gone (#449).
- Settings are saved per user (`~/.unbbayes/config.cfg`); the copy in the installation folder is read as defaults (#45).
- Global Options lists one algorithm per row, sorted by name, with whole names (#532).

**Files**
- Netica `.dne` for influence diagrams (#85), and many `.dne`, `.net` and XMLBIF fixes, with round-trip tests for every format.
- Problems that don't stop a file from loading are listed after opening it, translated, with line numbers (#116, #120).

**Inference and evaluation**
- Compiling and evaluating run in the background and can be cancelled (#117, #121).
- The evaluation dialog in English and Portuguese (#74); Monte Carlo and likelihood-weighting evaluations use exact posteriors and give a real error estimate (#56, #61, #69, #73).
- Fixes to likelihood evidence (#142) and to findings lost after an evaluation (#125).

**Plug-ins**
- Every plug-in is built from this repository against the current core, and CI installs each plug-in ZIP into a fresh download and checks that it loads (#409).
- Learning: fixes to TAN, EM with missing data, parameter learning and incremental learning; saved models are read with a class allow-list (#359–#365, #369).
- MEBN / PR-OWL: a GUI-free query service (#346), clearer SSBN errors and warnings (#339–#341), PR-OWL 2 ontologies resolved from local copies (#164), the PR-OWL 2 plug-in loads from its ZIP (#453), and opening a second PR-OWL 2 file no longer shows the first file's ontology (#618).
- Sampling: cancelling the network file chooser no longer throws an exception (Monte Carlo, likelihood weighting, Gibbs; #477).
- MEDG (experimental): opens its example offline, and has a tested try-it tutorial (#681); the situation-specific influence diagram opens on the question asked, with whole node names (#687), and its options are in Portuguese too (#688).
- Data mining (UnBMiner): windows in English and Portuguese (#517); naive Bayes probabilities add up to 1 again; the Laplace correction was added once per value (#516).
- OOBN: compiling gives the sections in the same order every time (#522); English tooltip and status texts fixed (#518).
- Noisy-MAX: weights and epsilon accept a decimal comma (#553). MSBN: a folder's sections load in file-name order (#549). MEBN: SSBN generation no longer prints to standard output (#557). Medical metaphor: texts in English and Portuguese (#539). MLN: its own toolbar icon (#334).
- SBN REST server: only algorithms are accepted, the chosen one is stored, and concurrent requests are safe (#313–#315).
- Other MSBN, MLN, SBN, PRM, metaphor and data-mining fixes: see each plug-in's `RELEASE.txt`.

**Under the hood**
- An action layer: a Java API to build, edit and query Bayesian networks without the GUI (#486; [Action layer](https://unbbayes.github.io/unbbayes/developer/action-layer/)).
- Java 21, Maven, GitHub Actions CI, and a test suite of about 850 tests that runs headless.
- The documentation moved from the SourceForge wiki to [unbbayes.github.io/unbbayes](https://unbbayes.github.io/unbbayes/). Its tutorials are tested: CI repeats each tutorial's steps and checks every number the page shows, and compiles and runs the API tutorials' 25 Java programs against the installed plug-in ZIPs (six added in #691: PR-OWL 2 Protégé and RL, MEBN Gibbs sampling and Noisy-MAX, PRM 2, AFIN).

## Plug-ins in this release

Each plug-in ZIP below was installed into a fresh copy of this download and checked to load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.github.io/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known issues

- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).
- Some module tests still fail and are tracked: the Protégé plug-in's tests (#500, #620), OptimizerUtils (#608, #619) and the Spring Boot server's placeholder tests (#500). The verified tutorials of those plug-ins pass.

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
