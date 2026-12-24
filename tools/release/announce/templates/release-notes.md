UnBBayes {{core}} follows 4.51.1 (December 2026). It makes the first minutes easier and your work safer: **File > Open Example** puts the examples one click away, and UnBBayes asks before it discards unsaved changes or replaces a file. **It is not yet on Maven Central: the upload is held to 2027-01-01 (UTC).**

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

- **File > Open Example** (#2905) lists the networks that come with UnBBayes and with each plug-in, with a search. While nothing is open, the main window offers a new network, Open and three examples. An example opens as a copy.
- **A question before unsaved changes are lost** (#2908), when you close a network and, once for all of them, when you quit. When a file format can't keep a change, the question names what would be lost and offers Save as.
- **The best plan of an influence diagram** (#627): the action `expected_utilities` says what follows if the best choice is made, in `bestPlan`. From Java: `BestPlan.of(net)`. The MCP server gets it in its next release.

## Fixed

- Save and Save as ask before they replace another file, and name every file they would replace (#2905, #3047). For the extra files of a MEBN model or an MSBN, this needs MEBN 1.24.0, which is not published yet, or MSBN 1.2.2, listed below. Cancelling Save as keeps the window's file.
- An XMLBIF file with a picture in it opens again; it failed on Java 9 and later (#3119). The picture isn't shown, and isn't written when you save.
- Influence diagrams with two or more decisions no longer lose a utility in many cases (#3531). The expected utilities could leave one out, also without evidence, and a wrong option could then have the highest one. What is left is under *Known limits*.
- Evidence files with many columns are written faster (#2617).
- For plug-ins: a network canvas (`GraphPane`) works in a window that isn't a `NetworkWindow` (#2959).

## API changes

- `BaseIO` gains `getFilesWritten(File, Graph)`, a default method (#3047); `UnBBayesModule` gains `hasUnsavedChanges()` (#2908); `FileHistoryController` gains `getDocumentsDirectory()` (#2905).
- New public classes `unbbayes.prs.id.BestPlan` (#627) and `unbbayes.io.xmlbif.PictureConverter` (#3119). Everything is an addition.

## Plug-ins in this release

The 26 plug-in ZIPs below were installed together in one copy of this download, and all of them load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known limits

- **Not on Maven Central yet.** `org.unbbayes:unbbayes:{{core}}` is held to **2027-01-01 (UTC)** by Central's monthly cap on new artifact versions. Until then, use the download.
- **Likelihood evidence on several nodes.** If you change or remove the evidence of one node, the likelihood evidence of another node can stop counting. The same can happen after UnBBayes refused some evidence as impossible. New probabilities, from the option *Use soft evidence instead of likelihood evidence*, have the same problem. There is no message: the other node still shows its evidence, but the probabilities are wrong. To get the right ones, click *Reset beliefs*, enter all the evidence again, and click *Propagate evidence* (#3686).
  - *Português:* **Evidência de verossimilhança em vários nós.** Se você muda ou remove a evidência de um nó, a evidência de verossimilhança de outro nó pode deixar de contar. O mesmo pode acontecer depois que o UnBBayes recusa uma evidência por ser impossível. As novas probabilidades, da opção *Use soft evidence instead of likelihood evidence*, têm o mesmo problema. Não aparece nenhuma mensagem: o outro nó ainda mostra a sua evidência, mas as probabilidades estão erradas. Para ter as certas, clique em *Reiniciar as crenças*, informe todas as evidências de novo e clique em *Propagar as evidências* (#3686).
- After findings were made permanent (`JunctionTreeAlgorithm.setAsPermanentEvidence`) in a network with extreme tables, more later findings are refused as too improbable than before. None of the answers given was wrong (#2923).
- **New probabilities on several nodes.** With new probabilities on several nodes that depend on each other, a node can end far from the numbers you typed (#3494).
- **Decisions that aren't made yet.** When evidence rules out an option of such a decision, the probabilities of the other nodes may not add up to 100% (#3488, #3490).
- In an influence diagram, evidence that rules out an option of a decision can give wrong expected utilities and a wrong best option (#3490, #3520).
- Influence diagrams with two or more decisions can still show wrong expected utilities, also without evidence (#3531, #3528). To choose an option, read `bestPlan` in the answer of `expected_utilities`. A utility that has no link to any decision is left out of the numbers, in the window and in `bestPlan`, also with only one decision. The best option stays the same. For very large diagrams, `bestPlan` gives no numbers.
- **Very improbable evidence.** An influence diagram may give no answer for findings that are very improbable together. A message says so (#2923).
- The LPE and MarkovEngine plug-ins show no message when the findings can't all be true (#2923).
- The MEBN window still shows 0 for every state, with no message, when the findings can't all be true (#3185).
- The MEBN editor does not ask about unsaved changes yet (#3068). Save a MEBN model before you close it.
- **A MEBN model saved after loading a knowledge base with MEBN 1.23.2 or earlier** can have its time steps in the wrong order, and then questions over them get a wrong answer with no message (#3311). MEBN 1.23.3 no longer changes the order, but it can't see it in a saved file. [Its release page](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.23.3) says how to put it right.
- **Saving a MEBN model can lose parts of its conditions:** a state or an entity in a condition, and the variables of ∀ and ∃. A model with ∀ or ∃ can't be opened again. Keep a copy of the earlier file (#3545). In a call from a program, time steps given without an order can get a wrong answer (#3550). MEBN 1.24.0 will fix both.
- **Bounds** take only findings of the form "the node is in state S". They follow a double-clicked finding at once, while the beliefs wait for Propagate evidence (#2867).
- **Open dialogs.** With the MEDG plug-in installed, opening a `.ubf` file asks for the file format. For a PR-OWL 2 model, pick **UnBBayes File with PR-OWL 2.0**: the preselected **PR-OWL Decision** can't read it ([#3117](https://github.com/UnBBayes/unbbayes/issues/3117)). For a MEDG decision model, pick **PR-OWL Decision** or **PR-OWL 2 Decision**. The PR-OWL 2 text mode plug-in also makes UnBBayes ask about PR-OWL 2 files; pick **UnBBayes File with PR-OWL 2.0** there too. Save your other work before you open a MEDG decision model: with the wrong format, UnBBayes freezes (#3333).
- Nobody has tried 4.52.0 by hand on Windows or Linux yet, only on macOS.
- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
