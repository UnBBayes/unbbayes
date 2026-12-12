UnBBayes {{core}} follows {{published}} (6 December 2026, the first release from GitHub since 4.22.18 in 2020). **It fixes a security problem: XMLBIF files could make UnBBayes read a local file (XXE, #752). Please upgrade.** It also saves files atomically, fixes data-losing round trips and several inference errors, and updates three plug-ins. The new editor, Edit menu with undo and redo, cancellable inference and the rebuilt plug-ins came with {{published}}. Each supported plug-in has a tested tutorial.

- **Read about it:** [UnBBayes {{core}}: security and reliability fixes](https://unbbayes.org/news/2026-12-core-stable/) (the announcement; the one for {{published}}, with before and after pictures, is [UnBBayes {{published}}: a new editor](https://unbbayes.org/news/2026-12-new-editor/)) and [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/).
- **Em português:** [Novidades da versão {{core}}](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.org/unbbayes/get-started/install/).

## Version numbers

UnBBayes numbers each component `major.features.bugs`, counted since its first release. Core {{core}} has {{features}} new features ({{feature_first}}–{{feature_last}}) and {{bugs}} bug fixes ({{bug_first}}–{{bug_last}}) since 4.22.18; they are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt). Each plug-in has its own number and `RELEASE.txt`. See "Names and versions" in [CONTRIBUTING.md](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/CONTRIBUTING.md). The release candidates (`vX.Y.Z-rcN`) carried the number they would become, so it went up as fixes found in them landed.

## What's new

**New since {{published}}** ({{since_bugs}} bug fixes, {{since_bug_first}}–{{since_bug_last}}, in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt))
- **Security: XMLBIF (`.xml`) files no longer resolve external XML entities (XXE)** (#752). A crafted file could make UnBBayes read a local file or contact a URL; {{published}} and older are affected, in the desktop application, the MCP server and the web import. The readers now refuse any `DOCTYPE`. Please upgrade, and open XMLBIF files from people you do not trust only with this release or a later one. See the [security note](https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/) for the details and the known limit (the `version7` plug-in module is not fixed yet).
- **Saving `.net`, `.dne` and `.xml` files is atomic**: the file is written aside and replaced all at once, so a failure in the middle leaves the old file intact (#1035).
- Round trips that lost data: `.net` node names with a space, comma, quote, backslash or open parenthesis, and a `#` in explanation texts (#775, #879); a tab or line feed in an XMLBIF name (#777); a truncated `.net` file now reports that it does not conform (#776); networks with tiny float noise in their tables, such as Pathfinder.net, compile (#714).
- Junction tree: wrong message absorption when the tables listed their variables in different orders (#815), propagations that shared temporary tables (#816), a slowdown of up to 228 times after one huge table (#838), lost precision on very large cliques (#847), and a dependence on object identity hash codes (#760).
- Evidence: the joint probability of "not state" on a node with three or more states (#920), soft evidence applied twice without a reset (#921), a clear error instead of a `NullPointerException` for conditional soft evidence (#922); influence diagrams gave a probability of evidence of 0 after any finding (#193); `getAllDSeparatedNodes` missed nodes (#192).
- The window, Dock, About dialog and launcher icons show the new UnBBayes brand mark (#1271). Resizing or moving a node while its arcs changed could throw a `ConcurrentModificationException` (#1289). The learning dialog's English title is "Edit the Learned Network" (#245), and Help is always the last menu (#242).
- Learning: new structure-learning algorithms (BDeu, BIC, AIC and K2 scores, tabu search and hill climbing with restarts, PC-stable, greedy equivalence search, max-min hill climbing, bootstrap arc strength), required and forbidden arcs, and a parameter fitter with priors and EM (#377, #737, #828–#833, #378, #803).
- LPE junction tree and Noisy-MAX: algorithm names, option panels and status texts follow the interface language (#534, #554).
- Plug-in developers: a plug-in can name a resource bundle for the probability-function panels it adds, so their tab names follow the user's language (#554). In the action layer, `remove_node` no longer fails after `set_states` on a compiled network (#789).

**Since 4.22.18, already in {{published}}**

**The editor**
- A new look (FlatLaf) with light, dark and system themes; the canvas and the probability table editor follow the theme (#7, #15).
- Modern node shapes and SVG icons; the table, decision, utility and continuous node editors restyled like the canvas (#50, #79).
- An **Edit menu**: Undo, Redo, Cut, Copy, Paste, Delete, Select All (#5, #9, #10). Cut, copy and paste keep arcs and tables.
- Undo and redo for every edit: adding, deleting, moving and resizing nodes; arcs; names, descriptions, states and table cells (#12, with fixes from trying the release candidates: #481–#484).
- Zoom and pan on the canvas (#59), View → Show Grid (#32), and ⌘ shortcuts on macOS, Ctrl elsewhere (#4).
- The evidence tree in the style of the canvas, with a choice of order: graph position, alphabetical, evidence first or file order (#33, #57); its numbers follow the interface language's decimal separator (#438).
- **Help → User guide** opens the [documentation site](https://unbbayes.org/unbbayes/), in Portuguese when the interface is in Portuguese. The old built-in help is gone (#449).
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
- An action layer: a Java API to build, edit and query Bayesian networks without the GUI (#486; [Action layer](https://unbbayes.org/unbbayes/developer/action-layer/)).
- Java 21, Maven, GitHub Actions CI, and a test suite of about 850 tests that runs headless.
- The documentation moved from the SourceForge wiki to [unbbayes.org/unbbayes](https://unbbayes.org/unbbayes/). Its tutorials are tested: CI repeats each tutorial's steps and checks every number the page shows, and compiles and runs the API tutorials' 25 Java programs against the installed plug-in ZIPs (six added in #691: PR-OWL 2 Protégé and RL, MEBN Gibbs sampling and Noisy-MAX, PRM 2, AFIN).

## Plug-ins in this release

Each plug-in ZIP below was installed into a fresh copy of this download and checked to load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known issues

- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).
- On macOS one learning test fails, though it passes on Linux ([#779](https://github.com/UnBBayes/unbbayes/issues/779)); the learning tutorials pass and none of them uses it. Module tests are green in CI otherwise ([#500](https://github.com/UnBBayes/unbbayes/issues/500)); a few flaky or failing tests are tracked ([#882](https://github.com/UnBBayes/unbbayes/issues/882), [#887](https://github.com/UnBBayes/unbbayes/issues/887)).
- The `unbbayes.io.xmlbif.version7` plug-in module has the same XXE pattern as the readers fixed in {{core}} and is not fixed (it does not build today); it is not in this release's ZIPs. See the [security note](https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/).

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
