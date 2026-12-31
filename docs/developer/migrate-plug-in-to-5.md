# Move your plug-in from UnBBayes 4 to 5

*Em português: [Leve seu plug-in do UnBBayes 4 para o 5](../pt/migrar-plug-in-para-5.md).*

**UnBBayes 5 doesn't load a plug-in made for UnBBayes 4, so every plug-in needs a new version.** For most, that is three
small changes and a new build. This page is for people who write plug-ins; if you only use them, see
[Install and run](../get-started/install.md).

!!! note "UnBBayes 5.0 isn't out yet"
    This page describes what is already decided and built. It gets a new row for each class or method that changes before
    5.0 is published.

## In short

1. Build with **JDK 21**, for Java 21.
2. In `pom.xml`, depend on core **5.0.0**.
3. In `plugin.xml`, import the core with **`plugin-version="5.0.0" match="compatible"`**.
4. Look for what you use in [What changed in the core](#what-changed-in-the-core).
5. Give your plug-in a **new version**, build it and try it in UnBBayes 5.

Your version for UnBBayes 4 stays as it is. People who stay on 4.x go on using it.

## 1. Java 21

The core is compiled for Java 21. The last version that runs on Java 8 is 4.54.

- **To build, you need JDK 21 or later.** An older compiler can't read the core's classes and stops with *class file has
  wrong version 65.0*.
- **Compile for 21 too.** Everybody who runs UnBBayes 5 has Java 21, because the desktop packages bring it. An older level
  still compiles as long as the core's methods that you call use no newer type, such as a record. Later versions may.

In `pom.xml`, this one line takes the place of `maven.compiler.source` and `maven.compiler.target`:

```xml
<maven.compiler.release>21</maven.compiler.release>
```

If you have only tested your plug-in on Java 8, try it on 21 first, still with UnBBayes 4. Java itself has dropped some
packages since then. [What Java 21 and 25 break](../design/java-21-inventory.md) lists what we found in our own plug-ins.

## 2. The core in `pom.xml`

```xml
<dependency>
    <groupId>org.unbbayes</groupId>
    <artifactId>unbbayes</artifactId>
    <version>5.0.0</version>
    <scope>provided</scope>
</dependency>
```

Before 5.0.0 is published, build the core from `main` and use the version in its `pom.xml`
([how](../wiki/building-a-plug-in-with-eclipse.md#installing-the-unbbayes-core-in-your-local-maven-repository)).

If your plug-in uses another plug-in, such as MEBN, take that plug-in's version for UnBBayes 5.

## 3. The core in `plugin.xml`

This is the line that decides whether UnBBayes 5 loads your plug-in:

```xml
<import plugin-id="unbbayes.util.extension.core" plugin-version="5.0.0" match="compatible"/>
```

It means 5.0.0 or any later 5.x. What UnBBayes 5 does with other lines:

| Your `plugin.xml` | UnBBayes 5 |
|---|---|
| imports the core with a 5.x version, up to the one that is running, and `match="compatible"` | loads it |
| imports the core with a 4.x version, with any `match`, also `greater-or-equal` | refuses it |
| imports the core without a version | refuses it: no version counts as 4 |
| doesn't import the core, only another plug-in | refuses it: this counts as 4 too |
| needs a plug-in that is refused | refuses it, and names the one it needs |

So import the core even if you import a plug-in that imports it.

**What people see** if they still have your old version: UnBBayes and the other plug-ins start as usual, and one message
names all the refused ones.

```text
These plug-ins do not work with this version of UnBBayes:

Install a newer version of them, made for this UnBBayes. Everything else works as usual.

- unbbayes.plugin.module.stub 1.0.0: made for UnBBayes 4.
```

## 4. A new version

Raise your plug-in's version in `pom.xml` and in `plugin.xml`, and the jar's name in `plugin.xml`. We suggest a new first
number, for example from 1.0.0 to 2.0.0, because the new version doesn't run on UnBBayes 4.

**One ZIP can't serve both.** The import names one major version. Keep the old ZIP on your download page, and say which
UnBBayes each one is for. Somebody who has both versions installed gets the right one: UnBBayes 5 loads the new one, and
4.53.0 or later loads the old one.

## 5. Try it

```sh
mvn package
```

If your `pom.xml` doesn't make the ZIP by itself, use `mvn package assembly:single`. Unzip it into `.unbbayes/5/plugins` in your
home folder and start UnBBayes 5 from a terminal.

- **It works** if your menu item, file format or algorithm is there, and the terminal doesn't name your plug-in.
- **The message above names it?** Look at the import again, in the `plugin.xml` *inside the unzipped folder*.
- **A test of your own may check the old import.** Our hello-world example has one that does.

## How your users install it

UnBBayes 5 has a window to install and update plug-ins, **Plugins > Manage plug-ins…**. It offers only the plug-ins
that this project publishes. Your users still add yours [by hand](../get-started/install.md#by-hand); the window then
shows it under *Added by hand*, where they can remove it. An installed copy made for UnBBayes 4 is under *Need your
attention*, so tell them where to get your new ZIP.

## The new plug-in loader

UnBBayes 5 loads plug-ins with its own loader instead of JPF. Your plug-in needs no new version because of it, and
`plugin.xml` and the `org.java.plugin` interfaces stay. Check these:

- your `plugin.xml` has no fragment, no optional, exported or reverse-lookup import, and exports only `*`;
- your code calls none of
  [the methods that now throw](plugins.md#what-differs-from-jpf-in-java-code), such as `Parameter.valueAsBoolean()`;
- your code doesn't count on JPF's classes in `org.java.plugin.standard`.

If your plug-in behaves differently, [start UnBBayes with JPF](plugins.md#go-back-to-jpf-to-compare)
(`-Dunbbayes.plugin.loader=jpf`, in 5.0.x only) and compare.

## What changed in the core

**5.0 takes away the ways by which the model and the algorithms reached the window, and some old names that had a
replacement,** all listed [below](#gone-in-50). Otherwise no public class or method of 4.54.0 is gone or has another signature so far. We compared every public and protected one
with the core on `main` on 29 December 2026. These work differently, and a plug-in that uses them may have to change:

| What | Until 4.54 | In 5.0 | What to do |
|---|---|---|---|
| `Node.equals` and `hashCode` | two nodes with one name were equal, and a rename changed the hash code | a node is equal only to itself, and its hash code stays ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | Where you mean the node with this name in another network or a copy, use `unbbayes.prs.SameName`. Look for `contains`, `indexOf`, `remove`, map lookups and edges between nodes of two networks |
| `JunctionTreeAlgorithm.run()` | took tables whose columns don't add up to 1 | throws `TablesRefusedException`, which names the column. Small rounding is still accepted ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)) | If your plug-in makes tables, call `new NormalizeTableFunction().applyFunction(table)` for each probability table first. Not for a utility table: it would change the utilities |
| `ProbabilisticNetwork.compile()`, tables | refused them already, also rounded ones such as 0.333 and 0.666 | accepts small rounding. For the others it still throws an `Exception`, now with the `TablesRefusedException` as its cause ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)) | To find out which column it is, look at `getCause()`: a `catch (TablesRefusedException e)` around `compile()` catches nothing |
| `ProbabilisticNetwork.compile()`, influence diagrams | could give wrong expected utilities with several decisions | gives those of `JunctionTreeAlgorithm.run()` ([#4148](https://github.com/UnBBayes/unbbayes/issues/4148)). 4.54.1 does so too | If you kept results from it, calculate them again |
| `NetIO`, for a `.net` file with counts | loaded the counts as the table | loads probabilities. The counts are a property of the network, named `CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX` plus the node's name ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)) | If you need the counts, read that property |
| `NetworkController.setNodeName(Node, String)` | changed only the name | also changes a description that was the old name ([#2985](https://github.com/UnBBayes/unbbayes/issues/2985)) | Nothing, unless you relied on the old description |
| `SENController.setInferenceAlgorithm` | kept the earlier algorithm's numbers in a compiled network | compiles again and enters the evidence again ([#4295](https://github.com/UnBBayes/unbbayes/issues/4295)) | Remove your own second compilation, if you had one |
| `EvidenceTree.setLikelihoodEvidenceDialogBuilder` | chose the window for uncertain evidence, and so whether people type likelihoods or new probabilities | the algorithm's `takesNewProbabilities()` chooses. The method only replaces the window of the kind you give it ([#4289](https://github.com/UnBBayes/unbbayes/issues/4289)) | If you set a `SoftEvidenceDialogBuilder`, override `takesNewProbabilities()` and `getNewProbabilities(INode)` in your algorithm. Otherwise people are asked for likelihoods, without a message |
| `PotentialTable.opTab(table, operator)` | with a variable that your table lacks, used only the numbers of its first state, without a message | throws `IllegalArgumentException` ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | If your table lacks a variable on purpose, as the utilities of a clique do, call `opTab(table, operator, leftOut)` |
| `ProbabilisticTable.removeVariable(INode)` | didn't check that the variable is in the table | throws `IllegalArgumentException` if it isn't ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | If that can happen in your plug-in, ask first: `if (table.getVariableIndex((Node) variable) >= 0) table.removeVariable(variable);` |
| `removeNode`, of a node with children in a compiled network | the next `propagate()` gave inexact probabilities, without a message | `propagate()` throws `IllegalStateException`, and `getJointProbability` a `RuntimeException` ([#4482](https://github.com/UnBBayes/unbbayes/issues/4482)) | Compile again with `run()`. `setAsPermanentEvidence` needs no new compile, as before |
| `Network.removeNode`, with the node of another network, such as a copy | left the arcs of this network's node | removes them too ([#37](https://github.com/UnBBayes/unbbayes/issues/37)) | Nothing, unless you removed the arcs yourself afterwards |
| `BestPlan`, the best plan of an influence diagram | with findings that can't all be true, gave zeros, so every option was a best one | refuses them with an exception ([#3188](https://github.com/UnBBayes/unbbayes/issues/3188)) | Catch it and tell the user |
| `FastLWApproximateEvaluation.evaluate(…)`, *Evaluate network* | with findings that can't all be true, returned a result made of zeros | throws `EvaluationException` ([#3188](https://github.com/UnBBayes/unbbayes/issues/3188)) | Catch it and show its message |
| `IncrementalJunctionTreeAlgorithm`, its junction tree builder | was also set on the network | stays with the algorithm ([#4434](https://github.com/UnBBayes/unbbayes/issues/4434)) | If you compile such a network without the algorithm, set it first: `net.setJunctionTreeBuilder(algorithm.getJunctionTreeBuilder())` |

**If your plug-in is an inference algorithm,** `IInferenceAlgorithm` has new methods. Each has a default, so your class still
compiles. Check whether the default is true for yours:

| New method | Default | Override it if |
|---|---|---|
| `takesNewProbabilities()` | `false`: the numbers of uncertain evidence are likelihoods | your algorithm takes them as new probabilities, or hands the evidence to one that does |
| `evidenceRemoved(INode)` | does nothing | your algorithm keeps something about the evidence outside the node, or hands the evidence to another algorithm: pass the call on ([#4294](https://github.com/UnBBayes/unbbayes/issues/4294)) |
| `returnToEditing()` | does nothing | your algorithm changes the network when it compiles (adds states or nodes, turns arcs): put it back here, also after a compile that failed halfway. Or it hands the work to another algorithm: pass the call on ([#54](https://github.com/UnBBayes/unbbayes/issues/54)) |
| `getNewProbabilities(INode)` | `null` | you override `takesNewProbabilities()` |
| `propagationChangesNetwork()` | `false` | propagating deletes nodes or changes the network for good |
| `getNodesToBeRemoved()` | `null`: it can't say | you override `propagationChangesNetwork()`: return the nodes that the next `propagate()` will delete, or an empty list if none goes. Asking must be quick and change nothing. Or your algorithm hands the evidence to another one: pass on its answer ([#2989](https://github.com/UnBBayes/unbbayes/issues/2989)) |
| `getStatusNotice()` | `null` | people should know something about the last calculation, for example that it stopped early |

**If your plug-in builds on MEBN** and makes its own `SSBNNode`s from `SimpleSSBNNode`s, call
`node.setCombinations(Combinations.of(simpleNode))` after you added the parents. Without it, a table that asks about two
things at once takes every entity with every other one ([#4192](https://github.com/UnBBayes/unbbayes/issues/4192)).

### Gone in 5.0

The model and the algorithms know no window any more ([#54](https://github.com/UnBBayes/unbbayes/issues/54)):

| Gone | Instead |
|---|---|
| `IInferenceAlgorithm.setMediator`, `getMediator` | the option panel has the window: `InferenceAlgorithmOptionPanel.getMediator()`. To hear that the user goes back to editing, override `returnToEditing()` |
| `JunctionTreeAlgorithm.getOptionPanel`, `setOptionPanel` | the panel keeps its algorithm, not the other way round |
| `JunctionTreeAlgorithm.getResource`, `setResource` | a text bundle of your own |
| `SingleEntityNetwork.getHierarchicTree`, `setHierarchicTree`, and the field `hierarchicTree` | `getNodeHierarchy()` and `setNodeHierarchy`; in a window, `HierarchicTree.createView(hierarchy)` |
| `NetIO.loadHierarchicTree`, `saveHierarchicTree`, `processTreeNode` (protected) | `loadNodeHierarchy` and `saveNodeHierarchy` |
| `JunctionTreeAlgorithmGUIListener.getInstance`, `install(algorithm)` | `install(algorithm, this::getMediator)`; an option panel does it already in `setMediator` |
| `AbstractEdgeStrengthAlgorithm.getMediator`, `setMediator` | `setNetworkRestoredAction`, called by your option panel: draw the network again there |

**A `setMediator` of your own in an algorithm is not called any more,** and without `@Override` it still compiles, so nothing
tells you. Move what it did to the option panel:

```java
// in your option panel (it extends InferenceAlgorithmOptionPanel)
@Override
public void setMediator(INetworkMediator mediator) {
    super.setMediator(mediator);
    // your algorithm no longer asks for the window: give it what it did with it
    algorithm.setStatusListener(text -> mediator.getScreen().setStatus(text));
}
```

(`setStatusListener` stands for a method of your own algorithm.)

Old names that had a replacement also go. None of the plug-ins here used them; the last version with them is 4.54.1:

| Gone | Instead |
|---|---|
| `NodeList` | `java.util.List<Node>` |
| `unbbayes.gui.undo.NodeEdit`, `NodeGroupEdit` | the classes of the same name in `unbbayes.prs.undo` |
| `UShapeState.getStandardDeviation`, `setStandardDeviation` (no longer public) | `getStateStatistics()` and `setStateStatistics(..)` |
| `UShape.finalize()`, `UShapeLine.finalize()`, which the canvas called when a shape left it | override `detach()`: a `finalize()` of yours still compiles, but nothing calls it |
| `EvidenceTree.getTextOutputMode`, `setTextOutputMode`, the field `strTextOutputMode` and the two `TEXTOUTPUTMODEMODE_*` | `GraphPane.setLabelUpdaterChain(..)` |
| `GraphPane.useNameAllShape`, `useDescAllShape` | `setLabelUpdaterChain(..)` and `update()` |
| `GraphPane.updateAllNodesName` | `setLabelUpdaterChain(..)` |
| the field `GraphPane.net` (no longer public) | `getGraph()` |
| `GlobalOptionsDialog.getPluginManager`, `getPluginDirectory`, `setPluginDirectory`, `getPluginCoreID`, `setPluginCoreID`, `getAlgorithmExtensionPoint`, `setAlgorithmExtensionPoint` | `getAlgorithmOptionPanelPluginManager()` |
| `GlobalOptionsDialog.getDefaultAlgorithms` | nothing: the default algorithms load as plug-ins |
| `HierarchicDefinitionPane.release` | nothing to call |
| `UnBBayesFrame.showPluginDependencyError` | `PluginProblemsNotice` names the plug-ins |
| `JunctionTree.distributeEvidences(Clique)` | `distributeEvidences(Clique, boolean)` with `true` |
| `JunctionTreeAlgorithm.isDecisionLinksLeftOut` | nothing: no link is left out |
| `DebuggingObjectOutputStream` | no replacement: it could not load on Java 17 or newer |
| `unbbayes.util.XalanIndentNumberBugFixer` | nothing: Java's own XML transformer takes `indent-number` ([#5009](https://github.com/UnBBayes/unbbayes/issues/5009)) |
| `DirichletSampler(double[], boolean)`, `getDirichlet`, `setDirichlet`, which used Mallet's `Dirichlet` | `new DirichletSampler(alphas)`; `sample(random)` draws with a generator of yours ([#5008](https://github.com/UnBBayes/unbbayes/issues/5008)) |

**The core brings no Mallet any more,** nor the jars that came with it (BeanShell, JGraphT, JWNL, Trove, MTJ, JDOM,
netlib-java, ARPACK and JUnit 4.10). If your plug-in uses one of them, declare it in your own `pom.xml`
([#5008](https://github.com/UnBBayes/unbbayes/issues/5008)).

**The core brings no Xalan any more.** If your plug-in uses `org.apache.xalan` or `org.apache.xpath`, declare Xalan in your
own `pom.xml` and pack it with the plug-in.

**If your class extends `LikelihoodWeightingSampling`** and has its own `simulate(int)`: call `sampleWithEvidence` for a node
with uncertain evidence or a finding *not this state*, and `weighDependentEvidence` at the end of each trial
([#4260](https://github.com/UnBBayes/unbbayes/issues/4260)). After an early stop, `getSampledStatesMatrix()` has fewer rows
than you asked for ([#4259](https://github.com/UnBBayes/unbbayes/issues/4259)). Version 4.54.1 has these two changes as well.

**Coming from a version before 4.54?** The smaller changes of each 4.x version are under *API CHANGES* in
[`RELEASE.txt`](../../RELEASE.txt), and those of 4.50.0 for plug-ins are in
[My first plug-in](../wiki/my-first-plug-in.md#api-changes-in-core-4500).

## Something is missing?

If your plug-in needs a change that isn't on this page, please
[open an issue](https://github.com/UnBBayes/unbbayes/issues/new). Others will need it too.
