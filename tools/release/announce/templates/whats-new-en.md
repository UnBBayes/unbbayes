# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows 4.53.0 (December 2026). Download it from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) and follow
[Install and run](../../get-started/install.md). Earlier releases have their own pages, listed in
[What's new](index.md).

![The network window of {{core}} after Compile: the positive test comes from the Netica file, and the chance of being sick is 15.38 %](../../assets/whats-new/{{core}}/after/light/netica-evidence.png#only-light)
![The network window of {{core}} after Compile: the positive test comes from the Netica file, and the chance of being sick is 15.38 %](../../assets/whats-new/{{core}}/after/dark/netica-evidence.png#only-dark)

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

## What changed

Netica files (`.dne`) give the right answers. UnBBayes now enters the evidence that such a file was saved with, and it no
longer takes a saved result for a table, so **some answers change**.

## Check your own work

- **Netica files (`.dne`) with a node that has no table:** open the original file again. Earlier versions took the
  result that Netica had saved beside the node (`belief`) as its table, without a message, and the answers could be
  wrong. A network that you saved from such a file with an earlier version keeps the wrong table, also as `.dne`. Start
  again from the file that Netica saved (#4140).
- **Such a node with an equation:** UnBBayes doesn't read equations. A message names the node, and you fill in its table
  (#4140).
- **Netica files saved with evidence:** the first **Compile** now enters it, so the numbers are not those of 4.53.0. For
  the numbers without evidence, use **Undo** or **Reset** (#4119).

## New

- **The evidence of a Netica file counts** (#4119). The first **Compile** after opening enters the states, the options
  of decisions, the likelihoods and the measured values that the file was saved with. The line below the network says
  how many. After that it is evidence like any other: **Undo** and **Reset** take it back. The guide lists the forms:
  [Netica DNE](../../reference/file-formats.md#netica-dne).
- **More Netica files open** (#4119): nodes made from templates, states that have only numbers, the lines of a node in
  any order, and `@imposs` and `@undef` in a table.
- **Decisions that don't depend on each other** (#4120). An influence diagram no longer needs an arc between two
  decisions when their order makes no difference. When it can make one, the message names the two decisions and says
  which arc gives their order.
- **Text mode shows the messages about the file** beside its output, on the error stream (#4119).

## Fixed

- **A Netica node without a table** gets the same probability for every state, as in Netica, and a message names it
  (#4140).
- **A Netica table with too few or too many values** is refused, and the message names the node and the line (#4119).
  Before, the file opened with zeros in the table, or ended in a Java error.
- **The messages about Netica files** are in Portuguese too (#4119).

## For developers

- `BaseIO.getEvidence()` gives the evidence that the last file has beside its network. A reader enters nothing itself:
  call `FileEvidence.enter(network)` after you have compiled the network, then `propagate()` (#4119).
- `LoadWarning.DNE_PROBS_MISSING` is now one warning for all nodes without a table, with other arguments.
  `DNE_EQUATION_ONLY` and `DNE_PROBS_UNDEFINED` are new (#4140, #4119).
- `unbbayes.prs.id.DecisionOrder` gives the order of the decisions, or the two whose order is missing (#4120).
- **For influence diagrams, call `JunctionTreeAlgorithm.run()`.** The deprecated `ProbabilisticNetwork.compile()` can
  give wrong expected utilities, without a message (#4148).

Every change, and all the API changes, are in [`RELEASE.txt`](../../../RELEASE.txt).

## Known limits

- **Netica files that don't open,** each with a message: a network over time (`delays`, #1178), a number that has no
  ranges, a table of more than 10 million values, and more than 10,000 states without names (`numstates`) (#4119).
- **Who enters the evidence of a Netica file:** the network window. MCP clients get it with the next MCP release, 1.4.0.
  Text mode doesn't count it and says so, and the web version doesn't count it yet (#4119).
- **Likelihood Weighting** doesn't notice evidence that is impossible, also when it comes from a file. It then shows
  numbers, or `NaN`, without a message (#4153).
- **MEBN, when it isn't known which object something is linked to,** such as a flight's destination: MEBN treats all
  candidates as equally likely, even if the model says otherwise, and what was observed behind the link doesn't change
  the answer about it. Such answers can be wrong, without a message. If you know the link, enter it as a finding
  (#4172).
- **Files with numbers in an older version.** An UnBBayes before 4.53.0 opens such a file as a network with states, and
  loses the numbers if it saves it.
- **The sampling windows** (*Logic Sampling*, *Gibbs Sampling* and *Likelihood Weighting Sampling*) accept a network with a
  number, while the other algorithms refuse it. They write a number as the calculation step it falls in, such as
  `65..67.05`, and not as a single value (#4061).
- **Small hills in a curve.** Before any evidence, the curve of a number below another number can show a small hill at each
  end that isn't there. The average and the range of 9 of 10 cases are not read from the curve (#4077).
- **Shapes of a number.** The lines under *Distribution* know two, *Normal* and *Uniform*. A probability for each interval
  has no fields yet: write it as a text, for example `bins { 0..30: 0.2, 30..100: 0.8 }`. The nodes below can then only
  compare the number with an end of an interval, such as 30. Otherwise the text is refused. A node with states below a number gets its chances by limits or from a table of its own, and not by a curve.
- **Very improbable evidence.** An influence diagram may give no answer for many findings that are very improbable
  together. A message says so (#2923).
- After findings were made permanent (`JunctionTreeAlgorithm.setAsPermanentEvidence`) in a network with extreme tables,
  more later findings get that message than in 4.51.0. None of the answers given was wrong (#2923).
- **Java programs with the incremental junction tree plug-in:** in a network of more than 100 nodes, the probabilities can
  be wrong, without a message, when the program enters evidence and compiles again later. Call
  `setDynamicJunctionTreeNetSizeThreshold(Integer.MAX_VALUE)` before the first `run()`; then it always compiles from
  scratch. The program's own window isn't affected (#3923).
- The LPE and MarkovEngine plug-ins show no message when the findings can't all be true (#2923).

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
