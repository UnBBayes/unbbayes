UnBBayes {{core}} follows 4.50.0 (23 December 2026). It adds interval answers: when the numbers of a table are known only as ranges, UnBBayes gives the lowest and highest probability they allow. It also loads plug-ins from a folder of your own and says at start-up which plug-in is missing. **It is not yet on Maven Central: the upload is held to 2027-01-01 (UTC).**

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

- **Interval answers** (#2587, #2588, #2589): **Bounds from the tables' ranges** in the desktop, and the `bounds` action, which the MCP server also gets in 1.3.0, its next release. Exact up to 4096 combinations of range ends; beyond that, a wider interval that surely contains the exact one, labelled as such.
- **A plug-ins folder of your own**, `~/.unbbayes/plugins` (#1782), besides the installation's `plugins/`.
- **One notice at start-up** names every plug-in that cannot be used, with the reason and what to do (#2377, #2866). It replaces the older error window.
- **`learn_network` takes `time_limit_seconds`** (#1090), with the Learning plug-in {{plugin:unbbayes.learning}}.

## Fixed

- Large networks compile and propagate faster, with the same results (#2684, #2692, #2693).
- Open and Save no longer start at the root of the disk (#2905). When UnBBayes is started from there, they start in your Documents folder; otherwise in the folder it was started from.
- Start-up no longer looks up the name of the computer, for a property that UnBBayes does not use (#2903). On Linux, Java itself still looks it up once.
- Nodes placed by default no longer overlap once compiled (#1843). Loading and saving more than 1,000 rows of data ends as soon as the work does (#2694). The main window's toolbar buttons have accessible names (#2385).

## API changes

- New public `PosteriorBounds`, `RowRanges`, `BoundsResult` and `BoundsRefusedException` in `unbbayes.prs.bn` (#2587).
- `ActionException` gains three `bounds_*` codes (#2589); `DataLearner.Request` a constructor with a search limit (#1090); `UnBBayesPluginContextHolder` the user plug-ins folder and the unshown plug-in problems (#1782, #2377). `UnBBayesFrame.showPluginDependencyError()` is deprecated (#2866). Everything else is an addition.

## Plug-ins in this release

The 26 plug-in ZIPs below were installed together in one copy of this download, and all of them load. Learning, PRM, PRM - RU and PR-OWL 2 (with MEBN) were also started in fresh copies of their own. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

**If you run MEBN queries from a program or the command line, install [MEBN 1.23.1](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.23.1) instead of 1.23.0:** it fixes wrong answers when many findings contradict each other.

## Known limits

- **Not on Maven Central yet.** `org.unbbayes:unbbayes:{{core}}` is held to **2027-01-01 (UTC)** by Central's monthly cap on new artifact versions. Until then, use the download.
- After observations that can't all be true, every probability shows as 0 with no message. If one of them is then removed, the numbers look normal but are wrong. **Reset beliefs** and entering the evidence again gives the right ones (#2923; also in 4.50.0; a fix is planned for 4.51.1).
- Many strong observations can give a wrong answer with no error when they contradict each other. In a test on one node with three states, 15 observations for each state were enough. Very many observations that agree can show NaN instead of an answer; 100 were enough in the same test (#2923; also in 4.50.0; a fix is planned for 4.51.1).
- The probability of the evidence can be far too large when many nodes are observed (#2916; also in 4.50.0; a fix is planned for 4.51.1).
- Likelihood evidence in an influence diagram becomes certain when you propagate a second time, with no message. Before each new propagation, use **Reset beliefs** and enter all the evidence again (#3049; also in 4.50.0; a fix is planned for 4.51.1).
- The PRM - RU 0.3.0 plug-in can't compile a network when a person in the table has no mother recorded (#2384; also in 4.50.0). It is fixed in PRM - RU 0.3.1, which comes with the next plug-ins release.
- **Bounds** take only findings of the form "the node is in state S". They follow a double-clicked finding at once, while the beliefs wait for Propagate evidence (#2867).
- **Open dialogs.** With the sampling plug-ins installed (Gibbs Sampling, Logic Sampling, Likelihood Weighting Sampling), opening a network asks which module should handle it. Pick **Probabilistic Network** to open it in the editor with exact inference (junction tree), as the tutorials do ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- **Open dialogs.** With the PR-OWL 2 RL plug-in installed, opening a `.ubf` file asks for the file format. Pick **UnBBayes File with PR-OWL 2.0** for PR-OWL 2 models ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).
- The Assistant is alpha.

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
