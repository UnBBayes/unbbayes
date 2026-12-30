# The MEBN 2.0 editor

The new editor for MEBN models, built piece by piece (#2206). The design is in
[`docs/design/mebn-editor-2.md`](../../docs/design/mebn-editor-2.md).

**It ships with MEBN 2.0,** inside the MEBN plug-in's ZIP, as the plug-in `unbbayes.prs.mebn.editor`. The classic editor is still the
default: *Options › Miscellaneous › Open models in the classic editor*, when it is cleared, opens models here (#2967). The ZIP gets the
editor when the ZIPs are assembled after everything is built, as `tools/plugin-check/check-plugins.sh` does.

**Making the MEBN ZIP for a release.** A ZIP made in the same `mvn install` run as the modules lacks the editor, with no message. Build
everything first, then assemble the ZIPs in a second run (`mvn -f modules/pom.xml org.apache.maven.plugins:maven-assembly-plugin:single`),
and run `tools/plugin-check/check-plugins.sh --no-build` on **that** ZIP before it is published: it fails if the editor is missing. Before the
first published MEBN that has the editor in it, the tries by hand (#2967) and #4746 are done. A release that has to go out earlier goes out
without the folder `unbbayes.prs.mebn.editor/`.

When MEBN moves to Core 5.0, **both** descriptors change their core line to `5.0.0`: `unbbayes.prs.mebn` and `unbbayes.prs.mebn.editor`. Core 5.0
refuses a plug-in that asks for a 4.x. If only MEBN's changes, the editor doesn't load and the option is hidden without a word;
`check-plugins.sh` fails when the two name different major versions.

| Class | What it is |
|---|---|
| `MEBN2Editor` | How MEBN opens models in this editor (the extension point `NewEditor`) |
| `MEBNEditorWindow` | The window in UnBBayes' main window; opens a file |
| `MEBNEditor` | The editor: header, side bar, canvas, inspector and status line |
| `ModelTree`, `RenameField` | The side bar's *Model* tab: its filter, the rows' menu, and renaming in a row |
| `RowTree` | What the side bar's trees share: the rows, their menu and their keys |
| `EntityTree`, `EntityPanel` | The side bar's *Entities* tab, and what the inspector shows about an entity type or an entity |
| `Entities` | What the *Entities* tab reads and changes in the model, without a window |
| `EvidenceTree`, `EvidencePanel` | The side bar's *Evidence* tab, and what the inspector shows about a node's observations (MEBN calls them findings) |
| `UncertainForm`, `UncertainEvidence` | The form's part for uncertain evidence, and the observation it makes: its numbers stay with their values, and it gives them to the engine in the order of the states |
| `Evidence` | What the *Evidence* tab reads and changes in the model, without a window |
| `KnowledgeBaseMenu` | The *Knowledge base* button's menu: loads, saves and clears evidence |
| `LoadDialog` | The question which values win when a file has others than the model, and the list of what wasn't loaded |
| `MapView`, `MapCanvas` | The *Map*: its buttons and zoom, and the cards and arrows on its canvas |
| `MTheoryMap`, `MapLayout` | Which MFrag uses nodes of which other one, and where the cards and arrows go; both without a window |
| `TableDock`, `TablePanel` | The probability table under the canvas: what is open there and what leaving it asks; its script, *Insert* and *Check* |
| `ScriptText`, `ScriptHistory` | The script's text with its colours and line numbers, and its undo |
| `ScriptParts`, `TableCheck` | What a click puts in a script, and what is wrong with it; both without a window |
| `ClassicViews` | What the editor still uses of the classic one: the options and saving a picture |
| `OptionsWindow` | The MEBN options: `ChoicePage` is a tab with a list to choose from, `OptionChoice` one line of it, `DefaultAlgorithmSettings` the default algorithm's settings |
| `OptionStack` | Parts under each other whose texts wrap |
| `EditorController` | What the canvas asks of its window; the commands are in `ModelController` of the MEBN module |
| `EditorPlugins` | Finds what the plug-ins add, and the plug-ins that work only in the classic editor |
| `PluginContext`, `PluginPage` | What a plug-in gets from the editor, and a plug-in's tab, made when it is first shown |
| `ClassicOnlyNotice` | The line about a plug-in that works only in the classic editor |
| `EmptyModelPage` | What shows while the model has no MFrag |

## Adding to the editor from a plug-in

**Not public API yet:** these may change until MEBN 2.0 ships. The interfaces are in the MEBN module, in
`unbbayes.gui.mebn.plugin`, and the extension points are in that module's `plugin.xml`.

| Extension point | Interface | Parameters besides `class` |
|---|---|---|
| `EditorTab`, a tab above the editor | `EditorPanel` | `name` |
| `EditorSideBarTab`, a tab in the side bar | `EditorPanel` | `name` |
| `EditorTool`, a tool above the canvas | `EditorTool` | `name`, and if you like `icon` and `description` |
| `EditorInspectorPanel`, a panel for a type of node | `InspectorPanel` | `nodeClass` |
| `EditorKnowledgeBaseSection`, the words of the *Knowledge base* button and its menu | `KnowledgeBaseSection` | none |

The classic editor's knowledge base tool bar (`toolbar` of the extension point `KnowledgeBase`) isn't shown here: a plug-in that has one adds a
`KnowledgeBaseSection`. A section whose `canLoadAndSave` is false also hides *Load* and *Save*; *Clear evidence* stays, for what was added in the editor.

Each one gets an `EditorContext`, except the knowledge base section, which gets the knowledge base. The context has the model, the
selection, the commands, and the *editing paused* state; it also takes a `CanvasDropHandler` for what is dropped on the canvas. Change
the model only through `addNode` and `edit`, so the editor redraws and refuses changes while editing is paused. A node that implements
`EditorContextAware` gets the context too.

**Algorithms and knowledge bases** need nothing new: the options read the extension points `SSBN` and `KnowledgeBase`, as the classic
editor does, and show the plug-in's own `optionPanel`. A plug-in can add the line under its name, and translate the name, in its text
bundle (`<plugin id>/PluginResources.properties` and `_pt`; see `unbbayes.util.extension.PluginTexts`):

```properties
<extension id>.name=Bayes-Ball algorithm
<extension id>.description=Can miss a finding, so an answer can be wrong. Finds the nodes that matter while it builds the network, not after.
```

There is no parameter for it in `plugin.xml`, because an older MEBN would then refuse the extension.

`EditorPluginsTest` has a small plug-in that adds one of each.

## Build and test

From the repository's root:

```bash
mvn -B test -f modules/pom.xml -pl unbbayes.prs.mebn.editor -am
```
