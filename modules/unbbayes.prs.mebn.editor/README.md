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
| `ClassicViews` | The classic MTheory view, table windows and options, on the same model, until the new ones are built |
| `EditorController` | What the canvas asks of its window; the commands are in `ModelController` of the MEBN module |
| `EmptyModelPage` | What shows while the model has no MFrag |

Build and test, from the repository's root:

```bash
mvn -B test -f modules/pom.xml -pl unbbayes.prs.mebn.editor -am
```
