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
  0.85 and 0.95". Open a network saved with ranges and compile it: under the evidence tree, **Bounds from the tables'
  ranges** gives the lowest and highest probability of each state given your findings. It says whether the interval is
  exact or a wider one that surely contains the exact one. The new `bounds` action gives the same answer to Java
  programs, and AI assistants get it with version 1.3.0 of the MCP server ([step 9 of its tutorial](../../tutorials/mcp.md#9-how-sure-is-the-answer-ranges-and-bounds)). Follow
  [See how sure an answer is](../../tutorials/interval-answers.md).
- **A plug-ins folder of your own** (#1782). UnBBayes also loads plug-ins from `~/.unbbayes/plugins`, so they stay
  when you replace the installation. See
  [Install the MEBN plug-in](../../tutorials/mebn.md#install-the-mebn-plug-in).
- **A notice for plug-ins that cannot be used** (#2377, #2866). One notice at start-up names each of them, the reason
  (for example, a plug-in it needs is missing or too old) and what to do, with the install page's address. It appears
  once per session and replaces the older error window.
- **A time limit for `learn_network`** (#1090). `time_limit_seconds` limits the whole call; a learner that supports it
  keeps the best network found so far. It needs the Learning plug-in {{plugin:unbbayes.learning}}. See
  [Learning from the API](../../tutorials/learning-api.md).

### Fixed

- **Large networks compile and propagate faster**, with the same results (#2684, #2692, #2693).
- **Open and Save no longer start at the root of the disk** (#2905). When UnBBayes is started from there, they
  start in your Documents folder; otherwise in the folder it was started from.
- **Start-up no longer looks up the name of the computer** (#2903), which UnBBayes does not use. On Linux, Java itself
  still looks it up once.
- **Belief cards no longer overlap** in networks built through the action layer without positions (#1843). The
  MCP server has this since its version 1.2.3.
- Loading and saving more than 1,000 rows of data ends as soon as the work does (#2694).
- The main window's toolbar buttons have names for screen readers (#2385).

### For developers

- New public types in `unbbayes.prs.bn`: `PosteriorBounds`, `RowRanges`, `BoundsResult` and `BoundsRefusedException`
  (#2587). The maths and the limits are in the [design note](../../design/interval-answers.md).
- `DataLearner.Request` gains a constructor with a search limit (#1090), and `UnBBayesPluginContextHolder` gains the
  user plug-ins folder (#1782). `UnBBayesFrame.showPluginDependencyError()`
  is deprecated, because the new notice replaces it (#2866). Every other change is an addition.

## Known limits

- **{{core}} is not on Maven Central yet.** The upload waits for Central's monthly cap on new artifact versions,
  until 2027-01-01 (UTC). Until then, use the download.
- **Four problems with evidence, also in 4.50.0.** The next four items; fixes are planned for 4.51.1.
- **Observations that can't all be true** show every probability as 0, with no message (#2923). If you then remove one
  of them, the numbers look normal but are wrong. **Reset beliefs** and enter the evidence again to get the right ones.
- **Many strong observations can give a wrong answer with no error** when they contradict each other (#2923). In a test
  on one node with three states, 15 observations for each state were enough. Very many observations that agree can show
  NaN instead of an answer; 100 were enough in the same test.
- **The probability of the evidence can be far too large** when many nodes are observed (#2916).
- **Likelihood evidence in an influence diagram becomes certain** when you propagate a second
  time, with no message. Before each new propagation, use **Reset beliefs** and enter all the evidence again (#3049).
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
