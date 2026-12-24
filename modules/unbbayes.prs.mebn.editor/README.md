# The MEBN 2.0 editor

The new editor for MEBN models, built piece by piece (#2206). The design is in
[`docs/design/mebn-editor-2.md`](../../docs/design/mebn-editor-2.md).

**Not released.** It ships with MEBN 2.0. Until then the module makes no plug-in ZIP (`assembly.skipAssembly` in its `pom.xml`), and
`tools/plugin-check/check-plugins.sh` fails if any download holds it.

| Class | What it is |
|---|---|
| `MEBNEditorWindow` | The window in UnBBayes' main window; opens a file |
| `MEBNEditor` | The editor: header, side bar, canvas, inspector and status line |
| `ModelTree`, `RenameField` | The side bar's *Model* tab: its filter, the rows' menu, and renaming in a row |
| `RowTree` | What the side bar's trees share: the rows, their menu and their keys |
| `EntityTree`, `EntityPanel` | The side bar's *Entities* tab, and what the inspector shows about an entity type or an entity |
| `Entities` | What the *Entities* tab reads and changes in the model, without a window |
| `EvidenceTree`, `EvidencePanel` | The side bar's *Evidence* tab, and what the inspector shows about a node's observations (MEBN calls them findings) |
| `Evidence` | What the *Evidence* tab reads and changes in the model, without a window |
| `KnowledgeBaseMenu` | The *Knowledge base* button's menu: loads, saves and clears evidence |
| `ClassicViews` | The classic MTheory view, table windows and options, on the same model, until the new ones are built |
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
`KnowledgeBaseSection`. A section whose `canLoadAndSave` is false also hides *Load*, *Save* and *Clear evidence*.

Each one gets an `EditorContext`, except the knowledge base section, which gets the knowledge base. The context has the model, the
selection, the commands, and the *editing paused* state; it also takes a `CanvasDropHandler` for what is dropped on the canvas. Change
the model only through `addNode` and `edit`, so the editor redraws and refuses changes while editing is paused. A node that implements
`EditorContextAware` gets the context too.

`EditorPluginsTest` has a small plug-in that adds one of each.

## Build and test

From the repository's root:

```bash
mvn -B test -f modules/pom.xml -pl unbbayes.prs.mebn.editor -am
```
