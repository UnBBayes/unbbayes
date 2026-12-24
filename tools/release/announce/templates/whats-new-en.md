# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows 4.51.1 (December 2026). Download it from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) and follow
[Install and run](../../get-started/install.md). Earlier releases have their own pages, listed in
[What's new](index.md).

![File > Open Example in the {{core}} desktop application: the networks that come with UnBBayes, with a search](../../assets/whats-new/{{core}}/after/light/open-example.png#only-light)
![File > Open Example in the {{core}} desktop application: the networks that come with UnBBayes, with a search](../../assets/whats-new/{{core}}/after/dark/open-example.png#only-dark)

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

## What changed

{{core}} makes the first minutes easier and your work safer: the examples are one click away, and UnBBayes asks before
it discards changes or replaces a file.

### New

- **File > Open Example** (#2905) lists the networks that come with UnBBayes and with each plug-in, with a search. While
  nothing is open, the main window offers a new network, **Open** and three examples. An example opens as a copy: **Save**
  asks where to keep it, and the example itself never changes. See
  [Your first network](../../get-started/first-network.md#1-open-the-example).
- **A question before unsaved changes are lost** (#2908). Closing a network offers **Save**, **Don't save** and
  **Cancel**. Quitting lists every changed network, each with a box to save it. When a file format can't keep a change,
  the question names what would be lost and offers **Save as**. See
  [Build it yourself](../../get-started/first-network.md#5-build-it-yourself).
- **The best plan of an influence diagram** (#627). While a decision is open, the action `expected_utilities` also says
  what follows if the best choice is made: the probabilities of later results, and the best later decision for each
  result. Java programs call `BestPlan.of(net)`, and AI assistants get it with the MCP server's next release. See
  [Make a decision with the API](../../tutorials/influence-diagrams-api.md#the-best-plan-in-one-call).

### Fixed

- **Saving asks before it replaces another file** (#2905, #3047), and names every file it would replace. A MEBN model is
  saved as three files and an MSBN as one for each section; the question covers those too with the plug-ins
  MSBN 1.2.2, which is on the release page, and MEBN 1.24.0, which is still to come.
- **Cancelling Save as keeps the window's file** (#2905). The window used to forget it.
- **XMLBIF files with a picture open again** (#3119). They failed on Java 9 and later. UnBBayes doesn't show the picture,
  and doesn't write it when you save.
- **Influence diagrams with two or more decisions no longer lose a utility in many cases** (#3531). The expected
  utilities could leave one out, also without evidence, and a wrong option could then have the highest one. What is
  left is under [Known limits](#known-limits).
- Evidence files with many columns are written faster, with the same content (#2617).

### For developers

- A plug-in can [list its examples](../../developer/plugins.md#examples-for-file--open-example) in an `examples.json`
  beside the files (#2905).
- `BaseIO.getFilesWritten(File, Graph)` [says which files a format
  writes](../../developer/plugins.md#file-formats-say-which-files-you-write), so that saving can ask about all of them
  (#3047). It has a default, so existing plug-ins need no change.
- A plug-in's window that overrides `UnBBayesModule.hasUnsavedChanges()` is asked about too on closing and quitting
  (#2908).
- New public classes `unbbayes.prs.id.BestPlan` (#627) and `unbbayes.io.xmlbif.PictureConverter` (#3119). Every change is
  an addition.
- A network canvas (`GraphPane`) can be used in a window that isn't a `NetworkWindow` (#2959).

## Known limits

- **{{core}} is not on Maven Central yet.** The upload waits for Central's monthly cap on new artifact versions,
  until 2027-01-01 (UTC). Until then, use the download.
- **The MEBN editor doesn't ask about unsaved changes yet** ([#3068](https://github.com/UnBBayes/unbbayes/issues/3068)).
  Save a MEBN model before you close it.
- **Loading a knowledge base in MEBN 1.23.2 can turn the order of time steps around.** Questions over time steps can then
  get a wrong answer, with no message, in the window and from programs
  ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). A model saved after such a load keeps the wrong order.
  To repair it, open the saved file again, put the steps in order with the up and down buttons of the entity instances
  panel, and save. Don't use these buttons in the window where you loaded the knowledge base: steps can be lost when
  you save. MEBN 1.23.3 will fix the loading.
- **Saving a MEBN model can lose parts of its conditions:** a state or an entity in a condition, and the variables of
  ∀ and ∃. A model with ∀ or ∃ can't be opened again. Keep a copy of the earlier file
  ([#3545](https://github.com/UnBBayes/unbbayes/issues/3545)). In a call from a program, time steps given without
  an order can get a wrong answer ([#3550](https://github.com/UnBBayes/unbbayes/issues/3550)). MEBN 1.24.0 will fix
  both.
- **New probabilities on several nodes.** With new probabilities on several nodes that depend on each other, a node
  can end far from the numbers you typed ([#3494](https://github.com/UnBBayes/unbbayes/issues/3494)).
- **Decisions that aren't made yet.** When evidence rules out an option of such a decision, the probabilities of
  the other nodes may not add up to 100% ([#3488](https://github.com/UnBBayes/unbbayes/issues/3488),
  [#3490](https://github.com/UnBBayes/unbbayes/issues/3490)).
- In an influence diagram, evidence that rules out an option of a decision can give wrong expected utilities and a
  wrong best option ([#3490](https://github.com/UnBBayes/unbbayes/issues/3490),
  [#3520](https://github.com/UnBBayes/unbbayes/issues/3520)).
- Influence diagrams with two or more decisions can still show wrong expected utilities, also without evidence
  ([#3531](https://github.com/UnBBayes/unbbayes/issues/3531),
  [#3528](https://github.com/UnBBayes/unbbayes/issues/3528)). To choose an option, read `bestPlan` in the answer of
  `expected_utilities`. A utility that has no link to any decision is left out of the numbers, in the window and in
  `bestPlan`, also with only one decision. The best option stays the same. For very large diagrams, `bestPlan`
  gives no numbers.
- **Very improbable evidence.** An influence diagram may give no answer for findings that are very improbable
  together. A message says so ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)).
- The LPE and MarkovEngine plug-ins show no message when the findings can't all be true
  ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)).
- **Bounds take only findings of the form "the node is in state S".** Any other finding is refused by name.
- **Bounds follow a double-clicked finding at once; the beliefs wait for Propagate evidence** (#2867). Propagate
  before you compare them.
- Nobody has tried 4.52.0 by hand on Windows or Linux yet, only on macOS.
- With the MEDG plug-in installed, opening a `.ubf` file asks for the file format. For a PR-OWL 2 model, pick
  **UnBBayes File with PR-OWL 2.0**: the preselected **PR-OWL Decision** can't read it
  ([#3117](https://github.com/UnBBayes/unbbayes/issues/3117)). For a MEDG decision model, pick **PR-OWL
  Decision** or **PR-OWL 2 Decision**. The PR-OWL 2 text mode plug-in also makes UnBBayes ask about PR-OWL 2 files; pick
  **UnBBayes File with PR-OWL 2.0** there too. Save your other work before you open a MEDG decision model: with the wrong
  format, UnBBayes freezes ([#3333](https://github.com/UnBBayes/unbbayes/issues/3333)).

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
