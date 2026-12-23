# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows 4.50.0 (23 December 2026). Download it from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) and follow
[Install and run](../../get-started/install.md). Earlier releases have their own pages, listed in
[What's new](index.md).

![A compiled network in the {{core}} desktop application: under the evidence tree, the bounds of Disease = yes, 5.07% to 39.26%, given Test = positive](../../assets/whats-new/{{core}}/after/light/bounds.png#only-light)
![A compiled network in the {{core}} desktop application: under the evidence tree, the bounds of Disease = yes, 5.07% to 39.26%, given Test = positive](../../assets/whats-new/{{core}}/after/dark/bounds.png#only-dark)

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

## What changed

{{core}} answers the question "how sure is this number?". When the numbers of a table are known only as ranges,
UnBBayes gives the lowest and the highest probability they allow, not one number that looks exact.

### New

- **Interval answers** (#2587, #2588, #2589). A published number often comes as a range, such as "sensitivity between
  0.85 and 0.95". Record the range with the table's source (`set_cpt`'s `range`), and the new `bounds` action, also a
  tool of the MCP server, gives the lowest and highest probability of each state given your findings. The answer says
  whether the interval is exact or a wider one that surely contains the exact one, and which tables' ranges it used.
  In the desktop, a compiled network saved with ranges shows **Bounds from the tables' ranges** under the evidence
  tree. Follow [step 9 of the MCP tutorial](../../tutorials/mcp.md#9-how-sure-is-the-answer-ranges-and-bounds).
- **A plug-ins folder of your own** (#1782). UnBBayes also loads plug-ins from `~/.unbbayes/plugins`, so they stay
  when you replace the installation. See
  [Install the MEBN plug-in](../../tutorials/mebn.md#install-the-mebn-plug-in).
- **A notice for a missing plug-in** (#2377). If a plug-in needs another one that is not installed, a notice at
  start-up names it, says what to install, and gives the install page's address. It appears once per session.
- **A time limit for `learn_network`** (#1090). `time_limit_seconds` limits the whole call; a learner that supports it
  keeps the best network found so far. It needs the Learning plug-in {{plugin:unbbayes.learning}}. See
  [Learning from the API](../../tutorials/learning-api.md).

### Fixed

- **Large networks compile and propagate faster**, with the same results (#2692, #2693).
- **PR-OWL 2 queries** that name an individual run 2 to 3 times faster with the Protégé knowledge base (#2617).
- **Belief cards no longer overlap** in networks built by the MCP server or the action layer without positions (#1843).
- Loading and saving more than 1,000 rows of data ends as soon as the work does (#2694).
- The main window's toolbar buttons have names for screen readers (#2385).

### For developers

- New public types in `unbbayes.prs.bn`: `PosteriorBounds`, `RowRanges`, `BoundsResult` and `BoundsRefusedException`
  (#2587). The maths and the limits are in the [design note](../../design/interval-answers.md).
- `DataLearner.Request` gains a constructor with a search limit (#1090), and `UnBBayesPluginContextHolder` gains the
  user plug-ins folder (#1782). Everything is an addition.

## Known limits

- **{{core}} is not on Maven Central yet.** The upload waits for Central's monthly cap on new artifact versions,
  until 2027-01-01 (UTC). Until then, use the download.
- **Bounds take only findings of the form "the node is in state S".** Any other finding is refused by name.
- **Bounds follow a double-clicked finding at once; the beliefs wait for Propagate evidence** (#2867). Propagate
  before you compare them.
- With the sampling plug-ins installed (Gibbs Sampling, Logic Sampling, Likelihood Weighting Sampling), opening a
  network asks which module should handle it. Pick **Probabilistic Network** to open it in the editor with exact
  inference (junction tree), as the tutorials do ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- With the PR-OWL 2 RL plug-in installed, opening a `.ubf` file asks for the file format. Pick **UnBBayes File with
  PR-OWL 2.0** for PR-OWL 2 models ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- The Assistant is alpha.

## Version numbers

Every component of UnBBayes is numbered `major.features.bugs`, counting features and bug fixes since its first
release. From 4.22.18 to {{core}} the core gained **{{features}} features** (numbers {{feature_first}} to {{feature_last}}) (the patch number restarts at each new feature, so bug fixes are not counted here). The full list, with the GitHub issue of each item, is in [`RELEASE.txt`](../../../RELEASE.txt). Each
plug-in has its own number and `RELEASE.txt` in its module. "Names and versions" in
[CONTRIBUTING.md](../../../CONTRIBUTING.md) explains the scheme.

## Requirements

- **Java 21.** UnBBayes is built and tested with Java 21.
- The download is `unbbayes-{{core}}.zip`; the program inside is `unbbayes.jar`. Plug-ins are separate ZIPs
  on the same release page.

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
