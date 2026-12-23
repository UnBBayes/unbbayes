UnBBayes {{core}} follows 4.49.0 (13 December 2026). It removes log4j 1.2, adds learning from data to the action layer (`load_data`, `learn_network`, `fit_cpts`), bundles five bnlearn networks for the gallery with File > Open from Gallery..., and speeds up junction-tree compiling for large MEBN ground networks. **The early Spring Boot REST server is removed**; its replacement, the web server's REST API v1, comes with Web 1.1.0, the next release. **It is not yet on Maven Central: the upload is held to 2027-01-01 (UTC).**

- **What's new, in full:** [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/) (English) and [Novidades da versão {{core}}](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/) (Português).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.org/unbbayes/get-started/install/).

## Version numbers

UnBBayes numbers each component `major.features.bugs`, counted since its first release. Core {{core}} has {{features}} new features ({{feature_first}}–{{feature_last}}) since 4.22.18 (the patch number restarts at each new feature); they are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt).

## What's new

- **Gallery** (#1894, #1801): five bnlearn networks (Sachs, CHILD, Insurance, Hailfinder, Win95pts) in `examples/gallery/bnlearn/` of the repository, with per-table provenance; their beliefs match pgmpy within 1e-5. File > Open from Gallery... shows each model's credit, source and licence, downloads it from its source, checks it against a pinned SHA-256 and opens it.
- **Learning from data in the action layer** (#1088, #1089, #2451): `load_data` (a CSV file with a header row, or the learning text format), `learn_network` (optional required and forbidden arcs) and `fit_cpts` (add-one smoothing or a `pseudocount`). They appear when a learner is installed: the Learning plug-in 1.16.0, which follows this release and needs core {{core}}.
- **Larger MEBN ground networks compile** (#2109, #2069): min-fill triangulation with up to 150 seeded restarts when the largest clique is above 2^20 cells; on one MEBN study the largest clique falls from 143,327,232 to 8,388,608 cells. Posteriors do not change.
- **A demonstration MEBN**, `examples/mebn/ProcurementRedFlags` (#1983): public-procurement red flags; every probability is illustrative.
- **Plug-ins can translate their menus** (#552). **Documentation** (#151): five new pages, English and Portuguese.

## Fixed

- **log4j 1.2 is removed** (#1735). Logging goes through SLF4J with Log4j 2; `log4j2.xml` next to the launchers sets the levels. A `log4j.properties` or `log4j.xml` file is no longer read.
- **Junction tree marginals** could be off by up to 5e-5; the tolerance is now 1e-6 (#2091). A clique of more than 2^31 cells fails with a clear error (#2194). `DneIO` refuses a file with no `bnet` declaration (#1200).
- Evaluate on an influence diagram says it works on Bayesian networks only (#306); a decision node's state in the evidence tree no longer errors on right-click (#291); the text-mode evidence file accepts state names with spaces (#292).
- Help > About is readable in the dark theme (#1854); the network window's toolbar buttons have accessible names (#1853); a missing prerequisite plug-in gets a console warning (#2367); the bnlearn networks open laid out (#2467); the Portuguese I/O conflict dialog reads correctly (#2368).
- UnBBayes Assistant (alpha) fixes (#1457, #1570, #1726, #1727, #1728, #1855, #1872, #2046): see the Assistant's own release notes.

## API changes

- `GlobalOptionsDialog.getAlgorithmToOptionMap()`, `loadAlgorithmsAsPlugins()` and `getDefaultAlgorithms()` use `JRadioButton` keys instead of `JRadioButtonMenuItem` (#552): a plug-in that overrides them must change the key type and be rebuilt.
- New public `DataLearner`, `DataTable` and `LearningActions` (#1088, #1089, #2451); `JunctionTreeAlgorithm` gains `getEliminationNode` and triangulation setters (a subclass that overrides `getMinWeightNode` should also override `getEliminationNode`, #2109).
- **Removed in 4.50.0:** the module `modules/unbbayes.server.springframework.boot` and its `/api/networks` endpoints (deprecated in 4.49.0, #1329). Its replacement, the web server's REST API v1, comes with Web 1.1.0, the next release (#1564).

## Plug-ins in this release

Each plug-in ZIP below was installed into a fresh copy of this download and checked to load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known limits

- **Not on Maven Central yet.** `org.unbbayes:unbbayes:{{core}}` is held to **2027-01-01 (UTC)** by Central's monthly cap on new artifact versions. Until then, use the download.
- **Learning from data needs the Learning plug-in 1.16.0**, which follows this release.
- Compiling a network with a clique above 2^20 cells can take seconds longer. A clique above 2^31 cells is refused.
- **Win95pts** differs from the HUJI original in 269 of 574 table rows (bnlearn's version); **ProcurementRedFlags** probabilities are illustrative. A typed URL in File > Open from Gallery... opens without the SHA-256 check, and the dialog says so. The Assistant is alpha.
- **Open dialogs.** With the sampling plug-ins installed (Gibbs Sampling, Logic Sampling, Likelihood Weighting Sampling), opening a network asks which module should handle it. Pick **Probabilistic Network** to open it in the editor with exact inference (junction tree), as the tutorials do ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- **Open dialogs.** With the PR-OWL 2 RL plug-in installed, opening a `.ubf` file asks for the file format. Pick **UnBBayes File with PR-OWL 2.0** for PR-OWL 2 models ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
