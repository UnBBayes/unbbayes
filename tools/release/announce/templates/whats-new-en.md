# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows [4.51.0](4.51.0.md). It fixes wrong probabilities, and nothing else changes.
**If you enter many findings, or findings that contradict each other, please update.** Download it from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) and follow
[Install and run](../../get-started/install.md). Earlier releases have their own pages, listed in
[What's new](index.md).

![The {{core}} window after two findings that can't both be true: a message says that together they have probability 0 in this network](../../assets/whats-new/{{core}}/after/light/message.png#only-light)
![The {{core}} window after two findings that can't both be true: a message says that together they have probability 0 in this network](../../assets/whats-new/{{core}}/after/dark/message.png#only-dark)

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

## What changed

### Fixed

- **Findings that contradict each other get the right answer** (#2923). On a node with three states, 15 observations for
  each state were enough to give a wrong answer with no error: 0%, 50% and 50%, where the right answer is a third each.
  100 observations that agree showed NaN.
- **Findings that can't all be true get a message** (#2923). Before, every probability showed as 0. If you then removed
  one of the findings, the numbers looked normal but were wrong. Now your findings stay, and the other nodes show their
  probabilities without them until you change something.
- **The probability of the evidence is right with many findings** (#2916). It could be far too large.
- **A likelihood in an influence diagram stays a likelihood** when you propagate again (#3049). It became certain at the
  second propagation. Only programs that use UnBBayes as a library can enter one; the window refuses it.

When digits are lost and the findings are very improbable, UnBBayes repeats the calculation in double precision. All other
answers keep every digit and take as long as before.

### For developers

- `IJunctionTree.getLogN()` gives the natural logarithm of the probability of the evidence (#2916).
- `JunctionTreeAlgorithm.checkEvidence(...)`, called after `propagate()`, throws the new `ImpossibleEvidenceException`
  when there is no answer for the findings (#2923). `propagate()` itself still returns without a warning.
- `TreeVariable` gains `isNegativeFinding()` and `getVectorFinding()` (#2923). Everything is an addition.

## Known limits

- **{{core}} is not on Maven Central yet.** The upload waits for Central's monthly cap on new artifact versions,
  until 2027-01-01 (UTC). Until then, use the download.
- **The MEBN window still shows 0 for every state**, with no message, when the findings can't all be true (#3185).
- **MEBN 1.23.1 without a window can show a probability below about 1e-45 as 0** with this version (#3190). Update the
  plug-in to [1.23.2](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.23.2), which gives the number.
- **In an influence diagram, many findings that are very improbable together may have no answer** (#2923). A message says
  that they are too improbable to compute.
- **After permanent findings, that message is more frequent than before** in a network with extreme tables (#2923).
  This affects programs that call `setAsPermanentEvidence`. In a trial, 76 of 300 later findings got the message, and 19
  before. None of the answers given was wrong; 4 were before.
- **The LPE plug-in and MarkovEngine show no message** for findings that can't all be true (#2923).
- {{core}} fixes the four problems with evidence that [4.51.0](4.51.0.md#known-limits) lists. Its other limits still apply.

## Version numbers

Every component of UnBBayes is numbered `major.features.bugs`, counting features and bug fixes since its first
release. From 4.22.18 to {{core}} the core gained **{{features}} features** (numbers {{feature_first}} to {{feature_last}}) (the patch number restarts at each new feature, so bug fixes are not counted here). The full list, with the GitHub issue of each item, is in [`RELEASE.txt`](../../../RELEASE.txt). Each
plug-in has its own number and `RELEASE.txt` in its module. "Names and versions" in
[CONTRIBUTING.md](../../../CONTRIBUTING.md) explains the scheme.

## Requirements

- **Java 21.** UnBBayes is built and tested with Java 21.
- The download is `unbbayes-{{core}}.zip`; the program inside is `unbbayes.jar`. Plug-ins are separate ZIPs.
- **Plug-ins you already have keep working and don't have to be installed again.** We recommend one update: MEBN
  {{published_plugin:unbbayes.prs.mebn}}. The [release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
  has a table that links to the newest version of each plug-in.
  After an update you can delete the older folder, for example `unbbayes.prs.mebn-1.23.1`: when `plugins/` has two
  versions of a plug-in, UnBBayes loads only the newest. **In `~/.unbbayes/plugins`, do delete it:** there the older
  version would load (#3421).

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
