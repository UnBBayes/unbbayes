UnBBayes {{core}} fixes wrong probabilities in 4.51.0 and earlier. **If you enter many findings, or findings that contradict each other, please update.** Everything else is as in [4.51.0](https://github.com/UnBBayes/unbbayes/releases/tag/v4.51.0). **It is not on Maven Central yet: the upload is held to 2027-01-01 (UTC).**

- **What's new, in full:** [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/) (English) and [Novidades da versão {{core}}](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/) (Português).

## Fixed

- **Findings that contradict each other get the right answer** (#2923). On a node with three states, 15 observations for each state were enough to give a wrong answer with no error. 100 observations that agree showed NaN.
- **Findings that can't all be true get a message** (#2923). Before, every probability showed as 0. If you then removed one of the findings, the numbers looked normal but were wrong.
- **The probability of the evidence is right with many findings** (#2916). With 240 observed readings on a chain it was far too large.
- **A likelihood in an influence diagram stays a likelihood** when you propagate again (#3049). It became certain at the second propagation. This affects programs that use UnBBayes as a library; the window doesn't accept such a likelihood.

When digits are lost and the findings are very improbable, UnBBayes repeats the propagation in double precision. All other answers keep every digit and take as long as before.

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it into a new folder.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. If you have plug-ins, copy their folders from the old `plugins/` folder, and keep the folders that are already in the new one. Plug-ins in `~/.unbbayes/plugins` are found without copying.

### Plug-ins

**Plug-ins you already have keep working and don't have to be installed again.** We recommend one update: MEBN {{published_plugin:unbbayes.prs.mebn}}, because of a limit of 1.23.1 (see "Known limits"). After an update you can delete the older folder, for example `unbbayes.prs.mebn-1.23.1`: when `plugins/` has two versions of a plug-in, UnBBayes loads only the newest. **In `~/.unbbayes/plugins`, do delete it:** there the older version would load (#3421).

This release has no new plug-ins. The table links to the newest published ZIP of each one. To add a plug-in, download its ZIP and the ones under "Also install", unzip them into the `plugins/` folder and restart UnBBayes.

{{plugin_links}}

### Check the download

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.org/unbbayes/get-started/install/).

## API changes

These are additions; existing programs keep working.

- `IJunctionTree.getLogN()`: the natural logarithm of the probability of the evidence (#2916).
- `TreeVariable.isNegativeFinding()` and `getVectorFinding()` (#2923).
- `JunctionTreeAlgorithm.checkEvidence(...)` and `ImpossibleEvidenceException` (#2923). Call `checkEvidence` after `propagate()` to learn that there is no answer for the findings; `propagate()` itself still returns without a warning.

## Known limits

- **The MEBN window still shows 0 for every state, with no message, when the findings can't all be true** (#3185).
- **Headless MEBN 1.23.1 can show a probability below about 1e-45 as 0 with this version** (#3190). Update the plug-in to 1.23.2, which gives the number.
- Many findings that are very improbable together may have no answer in an influence diagram. A message says that they are too improbable to compute (#2923).
- After findings were made permanent (`setAsPermanentEvidence`) in a network with extreme tables, more later findings get that message than before: 76 of 300 in a trial, 19 before. None of the answers given was wrong; 4 were before (#2923).
- The LPE plug-in and MarkovEngine show no message for findings that can't all be true (#2923). MarkovEngine keeps amounts of money in the same tables, where 0 is an ordinary value.
- {{core}} fixes the four problems with evidence that [4.51.0](https://github.com/UnBBayes/unbbayes/releases/tag/v4.51.0) lists. Its other known limits still apply.

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
