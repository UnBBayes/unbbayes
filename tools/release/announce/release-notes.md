UnBBayes 4.37.57 is the first release since 4.22.18 (2020, on SourceForge) and the first on GitHub. It brings a new editor, an Edit menu with undo and redo, faster and cancellable inference, fixes across file formats, inference and learning, and every plug-in rebuilt against the current core. Each supported plug-in has a tested tutorial.

- **Read about it:** [UnBBayes 4.37.57: a new editor](https://unbbayes.github.io/unbbayes/news/2026-12-new-editor/) (with before and after pictures) and [What's new in 4.37.57](https://unbbayes.github.io/unbbayes/project/whats-new/).
- **Em português:** [UnBBayes 4.37.57: um editor novo](https://unbbayes.github.io/unbbayes/pt/noticia-2026-12-editor-novo/) e [Novidades da versão 4.37.57](https://unbbayes.github.io/unbbayes/pt/novidades/).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-4.37.57.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.github.io/unbbayes/get-started/install/).

## Version numbers

UnBBayes numbers each component `major.features.bugs`, counted since its first release. Core 4.37.57 has 15 new features (23–37) and 39 bug fixes (19–57) since 4.22.18; they are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v4.37.57/RELEASE.txt). Each plug-in has its own number and `RELEASE.txt`. See "Names and versions" in [CONTRIBUTING.md](https://github.com/UnBBayes/unbbayes/blob/v4.37.57/CONTRIBUTING.md). The release candidates were numbered with the version they would become, so the number went up as fixes found in them landed: `v4.37.52-rc1`, then `v4.37.56-rc1` (an earlier `v4.23.0-rc1` was numbered by mistake, #475).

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
- MEBN / PR-OWL: a GUI-free query service (#346), clearer SSBN errors and warnings (#339–#341), PR-OWL 2 ontologies resolved from local copies (#164), and the PR-OWL 2 plug-in loads from its ZIP (#453).
- Sampling: cancelling the network file chooser no longer throws an exception (Monte Carlo, likelihood weighting, Gibbs; #477).
- MSBN, MLN, SBN, PRM, metaphor and data-mining fixes: see each plug-in's `RELEASE.txt`.

**Under the hood**
- Java 21, Maven, GitHub Actions CI, and a test suite of about 850 tests that runs headless.
- The documentation moved from the SourceForge wiki to [unbbayes.github.io/unbbayes](https://unbbayes.github.io/unbbayes/). Its tutorials are tested: CI repeats each tutorial's steps and checks every number the page shows.

## Plug-ins in this release

Each plug-in ZIP below was installed into a fresh copy of this download and checked to load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.github.io/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

| Plug-in ZIP | Tier | Also install |
|---|---|---|
| `unbbayes.prs.mebn-1.20.18-dist.zip` (MEBN / PR-OWL) | supported | — |
| `unbbayes.gui.mebn.ontology.protege-1.2.8-dist.zip` (PR-OWL 2) | supported | `unbbayes.prs.mebn` |
| `unbbayes.prs.mebn.ontology.prowl2.textmode-1.0.2-dist.zip` | supported | `unbbayes.prs.mebn` |
| `unbbayes.prs.mebn.simulation.sampling.GibbsSampling-0.0.2-dist.zip` | supported | `unbbayes.prs.mebn`, `unbbayes.simulation.sampling.GibbsSampling`, `unbbayes.simulation.montecarlo.sampling` |
| `unbbayes.prs.mebn.ssbn.noisymax-0.0.2-dist.zip` | supported | `unbbayes.prs.mebn`, `unbbayes.prs.bn.inference.extension.NoisyMax` |
| `unbbayes.learning-1.3.9-dist.zip` | supported | — |
| `unbbayes.learning.incrementalLearning-1.2.2-dist.zip` | supported | `unbbayes.learning` |
| `unbbayes.simulation.montecarlo.sampling-1.1.2-dist.zip` | supported | — |
| `unbbayes.simulation.likelihoodweighting.inference-1.2.0-dist.zip` | supported | `unbbayes.simulation.montecarlo.sampling` |
| `unbbayes.simulation.sampling.GibbsSampling-1.1.0-dist.zip` | supported | `unbbayes.simulation.montecarlo.sampling` |
| `unbbayes.prs.msbn-1.1.3-dist.zip` | supported | — |
| `unbbayes.prs.oobn-1.3.3-dist.zip` | supported | `unbbayes.prs.msbn` |
| `unbbayes.oobn.resources.ja-1.1.0-dist.zip` | supported | `unbbayes.prs.oobn`, `unbbayes.prs.msbn` |
| `unbbayes.prs.bn.incrementalJT-1.0.3-dist.zip` | supported | — |
| `unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm-2.0.2-dist.zip` | supported | `unbbayes.prs.bn.incrementalJT` |
| `unbbayes.prs.bn.inference.extension.NoisyMax-0.1.2-dist.zip` | supported | — |
| `unbbayes.datamining-1.1.5-dist.zip` | experimental | `unbbayes.learning` |
| `unbbayes.gui.mebn.prowl2rl-1.0.2-dist.zip` | experimental | `unbbayes.prs.mebn`, `unbbayes.gui.mebn.ontology.protege` |
| `unbbayes.prs.medg-0.0.1-dist.zip` | experimental | `unbbayes.prs.mebn`, `unbbayes.gui.mebn.ontology.protege` |
| `unbbayes.metaphor-1.1.2-dist.zip` | experimental | — |
| `unbbayes.metaphor.afin-1.2.1-dist.zip` | experimental | — |
| `unbbayes.model.umpst-1.1.4-dist.zip` | experimental | — |
| `unbbayes.prs.mln-1.0.1-dist.zip` | experimental | — |
| `unbbayes.prs.prm-0.1.1-dist.zip` | experimental | — |
| `unbbayes.prs.prm2-0.2.4-dist.zip` | experimental | — |
| `unbbayes.prs.sbn.plugin-0.1.3-dist.zip` | experimental | `unbbayes.learning` |

## Known issues

None known at release time. Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
