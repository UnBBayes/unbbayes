# Architecture

A map of the core's source code on `main`, for people who want to change it or build on it. The core is
the Maven project at the root of the repository; its code is in `src/main/java/unbbayes/`. The plug-ins
are separate projects (see [Plug-ins: overview](plugins.md)).

## The packages

| Package | Files | What is in it |
|---|---|---|
| [`unbbayes.prs`](../../src/main/java/unbbayes/prs/Network.java) | 83 | **The model and the inference.** `Graph`, `Network`, `Node`, `Edge`; in `prs.bn` the Bayesian network (`ProbabilisticNetwork`, `ProbabilisticNode`, `PotentialTable`) and the junction tree (`JunctionTree`, `Clique`, `JunctionTreeAlgorithm`); in `prs.id` decision and utility nodes; in `prs.hybridbn` continuous nodes. |
| [`unbbayes.io`](../../src/main/java/unbbayes/io/BaseIO.java) | 75 | **Files.** `BaseIO` and one class per format (`NetIO`, `GZIPNetIO`, `DneIO`, `XMLBIFIO`, `LibDAIFactorGraphIO`); `FileExtensionIODelegator`, which picks the class by file extension, and its subclass `PluginAwareFileExtensionIODelegator`, which asks the loaded plug-ins; evidence files (`EvidenceIO`) and logs. See [File formats](../reference/file-formats.md). |
| [`unbbayes.gui`](../../src/main/java/unbbayes/gui/UnBBayesFrame.java) | 90 | **The Swing editor.** The main window (`UnBBayesFrame`), a network window (`NetworkWindow`) with its edit pane (`PNEditionPane`), canvas (`GraphPane`) and compiled pane (`PNCompilationPane`, `EvidenceTree`); table editors in `gui.table`; options dialogs; the labels in `gui.resources`. |
| [`unbbayes.draw`](../../src/main/java/unbbayes/draw/UCanvas.java) | 29 | **Drawing the network**: the canvas and one shape class per kind of node (`UShapeProbabilisticNode`, `UShapeDecisionNode`, `UShapeUtilityNode`, ...). |
| [`unbbayes.controller`](../../src/main/java/unbbayes/controller/MainController.java) | 25 | **Between the GUI and the model.** `MainController` (start-up, open, save), `NetworkController` (one per network window, the `INetworkMediator` the panes talk to), `SENController` (editing, compiling and evidence for single-entity networks), configuration, recent files, printing. |
| [`unbbayes.util`](../../src/main/java/unbbayes/util/Debug.java) | 82 | **Shared code**, and the **plug-in framework** in `util.extension`: the core plug-in (`PluginCore`), modules (`UnBBayesModule`), the plug-in managers and the inference-algorithm interface `IInferenceAlgorithm`. |
| [`unbbayes.evaluation`](../../src/main/java/unbbayes/evaluation/AEvaluation.java) | 14 | The [evaluation](../user-guide/evaluation.md) of evidence nodes, and its pane. |
| [`unbbayes.simulation`](../../src/main/java/unbbayes/simulation/likelihoodweighting/ILikelihoodWeightingSampling.java) | 7 | Monte Carlo and likelihood-weighting samplers. |
| [`unbbayes.example`](../../src/main/java/unbbayes/example/TextModeRunner.java) | 7 | Text mode (`TextModeRunner`) and small API examples (`SimpleTextMode`). |

The entry point is [`unbbayes.Main`](../../src/main/java/unbbayes/Main.java). (File counts: `.java` files
on `main`, December 2026.)

## How the pieces fit

```text
                    unbbayes.Main
                 /                 \
   text-mode options               otherwise
          |                             |
   example.TextModeRunner        controller.MainController ── gui.UnBBayesFrame (menus, desktop)
          |                             |
          |              open a file: io.extension.jpf.PluginAwareFileExtensionIODelegator
          |                     └─ the BaseIO plug-in for the extension (PNIO: NetIO, DneIO, XMLBIFIO...)
          |                             |
          |                      gui.NetworkWindow  (an UnBBayesModule)
          |                     ├─ controller.NetworkController ── controller.SENController
          |                     ├─ gui.PNEditionPane + GraphPane (edit mode)
          |                     └─ gui.PNCompilationPane + EvidenceTree (compiled mode)
          |                             |
          └──────────────► prs.bn.ProbabilisticNetwork  (nodes, arcs, tables)
                                        |
                            prs.bn.JunctionTreeAlgorithm  (an IInferenceAlgorithm)
                               run(): compile;  propagate(): evidence → marginals
```

- **The model does not know the GUI.** A `ProbabilisticNetwork` holds the nodes and their tables; an
  `IInferenceAlgorithm` (by default `JunctionTreeAlgorithm`) compiles it and updates each node's
  marginals. Text mode, the [Java API](library.md) and the tests use these classes with no window.
- **The GUI goes through controllers.** A `NetworkWindow` owns a `NetworkController`, which delegates
  editing, compiling and evidence to `SENController`. The panes call the controller, not the model.
- **Formats and algorithms are plug-ins.** The file formats are registered through the `PNIO` extension
  point and the algorithms through `InferenceAlgorithm` (see [Plug-ins: overview](plugins.md)). The
  editor's **Global Option** lists the algorithms that are loaded.
- **A network window is a module.** `NetworkWindow` extends `UnBBayesModule`, the class that plug-ins
  extend to add tools (MEBN, OOBN, MSBN windows are modules too).

## Swing in the core

The model is not fully free of Swing yet. Since the first stage ([#70](https://github.com/UnBBayes/unbbayes/pull/70))
`INode` no longer extends `javax.swing.tree.TreeNode`, but `SingleEntityNetwork` can still build a `JTree`, 7 files of
`unbbayes.prs` still import `javax.swing`, and `Node` keeps its colour and position as `java.awt` types. The model
runs without a display, but a headless program still loads some Swing classes. The guard-rail tests
([#67](https://github.com/UnBBayes/unbbayes/pull/67)) keep it from getting worse; the remaining stages are tracked in
[#54](https://github.com/UnBBayes/unbbayes/issues/54).

## Tests

The tests are in `src/test/java`, in the same packages as the code (`mvn test`; on Linux use `xvfb-run -a
mvn test`, as some tests open windows). The tests in [`unbbayes.docs`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java)
check the numbers quoted in this documentation (see
[Contributing to the docs](../project/contributing-docs.md#what-ci-checks)).
