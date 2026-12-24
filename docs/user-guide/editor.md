# The Bayesian network editor

This page describes the editor of the `main` branch: its window, menus and toolbars, and how to build a
network, compile it, enter evidence and save it. Every label below is the English text of the program,
from `GuiResources` and the classes that build the window; the Portuguese labels are in
`GuiResources_pt` (see [Language](../get-started/install.md#language)). For a guided first tour, start with
[Your first Bayesian network](../get-started/first-network.md).

!!! note "Screenshots pending (new look)"
    The editor's look is being renewed in open pull requests (themes, icons, an Edit menu, undo and redo,
    zoom). This page describes the editor on `main`; screenshots will be added once the new look is merged.
    Toolbar buttons show only an icon: hover over a button to see the name used here.

## The main window

The main window holds the menus, the main toolbars and a desktop where each network opens in its own
window. Several networks can be open at the same time.

### Menus

| Menu | Items |
|---|---|
| **File** | **New...** > **BN** (Ctrl+N), **Open...** (Ctrl+O), **Save** (Ctrl+S), **Save as...** (Ctrl+I), **Recent Files**, **Exit** |
| **View** | **Toolbars** (check boxes: **New Project Toolbar**, **File Toolbar**, **View Toolbar**, **Tools Toolbar**, **Window Toolbar**, **Help Toolbar**, **Plugin Toolbar**), **Look and Feel** (**Metal**, **Motif**, **Home**) |
| **Window** | **Cascade**, **Tile**, **Tile** (the second one tiles the windows the other way; both have the same label, see [#159](https://github.com/UnBBayes/unbbayes/issues/159)) |
| **Plugins** | **Reload Plugins** |
| **Help** | **User guide** (F1; ⇧⌘/ on macOS) opens this site in your browser, in Portuguese when the UI is in Portuguese; **About UnBBayes** |

![The Help menu with User guide and About UnBBayes](../assets/user-guide/help-menu-light.png#only-light)
![The Help menu with User guide and About UnBBayes](../assets/user-guide/help-menu-dark.png#only-dark)

The program also builds a **Tools** and a **Sampling** menu, but on `main` no core feature fills them, so
they are not shown. Plug-ins can add items to them, and to **New...**.

In Portuguese some shortcuts change, because they follow the menu's mnemonic letter: **Abrir...** is
Ctrl+A and **Ajuda** is Ctrl+U.

### Main toolbar

From left to right: **New net**, **Open net**, **Save net**; **Metal Look And Feel**, **Motif Look And
Feel**, **Home System Look And Feel**; **Organize windows in cascade**, **Organize windows in tile** (twice,
like the Window menu); **Open the UnBBayes user guide (website)**. The toolbar also has **Tools** and **Plugins** buttons, hidden
while no plug-in fills them.

## The network window in edit mode

**File > New... > BN** opens an empty window titled **New BN**; **File > Open...** opens a file in a window
titled with the network name and the file name, for example **Chest-clinic [asia.net]**. A network window
starts in *edit mode*. From top to bottom it has:

1. A toolbar (described below).
2. **Name:**, the **+** and **−** buttons, and **Description:** for the selected node.
3. The **Table** tab with the selected node's probability table.
4. The drawing area (the *canvas*), with scroll bars.
5. A status bar (**Ready**).

The window may be smaller than the network: scroll, or click the window's **Maximize** button.

### Edit-mode toolbar

| Button (tooltip) | What it does |
|---|---|
| **Print graph**, **Print graph preview**, **Save graph as an image** | Print or export the drawing. |
| **Print table**, **Print table preview**, **Save table as an image** | Print or export the selected node's table. |
| **Reset** | Back to the selection pointer. |
| **Insert probabilistic variable** | Click the canvas to add a chance node. |
| **Insert decision variable**, **Insert utility variable** | Add the nodes of an influence diagram. |
| **Insert edge** | Drag from a parent to a child to add an arc. |
| **Delete Item** | Delete the selected node (with its arcs). |
| **Compile Bayesian Network** | Compile and switch to [compiled mode](#compiled-mode). |
| **Evaluate probabilistic network** | Open the [evaluation pane](#evaluate-a-network). |
| **Global Option** | Open the [options dialog](#global-options). |
| **Hierarchy definition** | Edit the node hierarchy (folders of nodes). |
| **Search for a node (Ctrl + F)** | Open a dialog to find a node by name. |
| **Filter Node (Ctrl + L)** | Show only the nodes that match a filter. |
| **Expand canvas size** | Make the drawing area larger. |
| **Add state**, **Remove state** | The **+** and **−** buttons next to **Name:**. |

## Build a network

### Nodes

1. Click **Insert probabilistic variable**, then click the canvas where the node should go.
2. The new node is named `C` followed by a number (`C1`, `C2`, ...), its description is the same text, and
   it has two states, `false` and `true`. Its table starts as `false` = 1, `true` = 0.

To rename a node, select it, type the new name in **Name:** and press **Enter**. The description works
the same way in **Description:**. A node name is its identifier in files and on the command line; the
description is free text.

To delete a node, select it and press **Delete**, or use **Delete Item**.

Right-click a node for more commands: **Resize to fit text**, **Color Change**, **Auto distribute
horizontally**, **Auto distribute vertically**, **Node Align: Left**, **Node Align: Right**, **Node Align:
Top**, **Node Align: Bottom**, **Node Distribution: Vertical**, **Node Distribution: Horizontal**, **Belief
bar** and **Properties...**.

### Arcs

Click **Insert edge**, then drag from the parent node to the child node. The child's table gets a column
for each state of the new parent. To remove an arc, select it and press **Delete**.

### States

With a node selected:

- **+** (**Add state**) adds a state named `State` followed by its index, for example `State 2`.
- **−** (**Remove state**) removes the last state.
- To rename a state, double-click its name in the first column of the table, type the new name and press
  **Enter**.

### Probability tables

Select a node to show its table in the **Table** tab. A node without parents has one column of
probabilities, one row per state. A node with parents has one column for each combination of its parents'
states; the parents' states are the header rows of the table. Each column must add up to 1.

To change a value, double-click its cell, type the number and press **Enter**.

The list at the left of the table applies a function to the whole table when you click **Apply**:

- **Create uniform distribution**: every state gets the same probability.
- **Normalize table**: each column is divided by its sum, so it adds up to 1 (0.5 and 0.1 become 0.8333
  and 0.1667).
- **Replace zeros with uniform distribution**.

### Copy and paste

On the canvas, Ctrl+A selects all nodes, Ctrl+C copies the selected nodes, Ctrl+X cuts them and Ctrl+V
pastes: copying `A` and pasting gives a node `A_1`. The same commands are in the **Edit** menu, with
**Delete**, **Undo** and **Redo**. The pasted nodes keep the arcs between them and their tables. What
editing does to the tables of the nodes around them is in the next section.

### What editing does to your tables

Deleting, cutting and pasting change more than the nodes you select. A table has one column per state of the
node and one row per combination of its parents' states, so when a parent goes away its rows have to go
too. These are the four things to know; each is pinned by a test in
[`EditNetworkIntegrityTest`](https://github.com/UnBBayes/unbbayes/blob/main/src/test/java/unbbayes/gui/EditNetworkIntegrityTest.java)
(named below), on the Chest Clinic network.

- **Delete or cut a node: its arcs go, and the children it leaves behind get an averaged table.** Each child
  loses that parent. Its table is rewritten, not kept: each row of the new table is the plain average of the
  old rows over the removed parent's states, so it still adds up to 1. Deleting *Smoker* leaves *Bronchitis*
  with one row, `0.3, 0.467, 0.233`, the average of its three old rows; the other nodes keep their parents
  and tables (`deletingAParentLeavesItsChildrenWithAveragedTables`,
  `cuttingNodesRemovesThemAndRewritesTheTableOfTheNodeLeftBehind`). Deleting a node in the middle shrinks its
  child's table the same way (`deletingAMiddleNodeKeepsTheOtherLinksAndShrinksTheChildsTable`); deleting a
  leaf changes nothing else (`deletingALeafChangesNothingElse`).
- **Paste a cut group: its own arcs and tables come back, but not its arcs to nodes that stayed behind.**
  Cutting *Asia* and *Tuberculosis* and pasting them gives both back, joined to each other, with their
  tables. It does not join *Tuberculosis* to *TuberculosisOrCancer* again, and that node keeps the averaged
  table the cut gave it (`cutThenPasteRestoresTheCutGroupButNotItsLinksToTheNodesLeftBehind`). To put those
  arcs back, draw them, or use Undo (below).
- **Paste after the source's parent was deleted: the link is dropped, the table is averaged, and you get a
  warning.** Copy *LungCancer*, delete *Smoker*, then paste: the new node has no parent, its table is the
  average of the old rows, and a message names the node and the missing parent
  (`pastingAfterTheParentWasDeletedDropsTheLinkAveragesTheTableAndWarns`). If the parent is still in the
  network, a pasted copy of a single node keeps its arc to it
  (`copyingANodeKeepsItsLinkToAParentThatIsStillThere`).
- **Undo gives back the old tables.** After a cut or a delete, **Edit > Undo** (Ctrl+Z) restores the whole
  network: the nodes, their states, their arcs and every table
  (`undoAfterACutRestoresTheWholeNetwork`, `undoAfterADeleteRestoresTheWholeNetwork`). If you delete
  something and then see that a table changed, use Undo to get the old tables back.

### Global options

**Global Option** opens a dialog with two tabs, and **Confirm**, **Reset** and **Cancel** buttons:

- **Inference Algorithm**: **Available algorithms** lists **Junction tree** (the only one on `main`, see
  [Inference and learning algorithms](../reference/algorithms.md)). **Parameters for the algorithm**:
  **Delete virtual nodes when returning to edit mode**, **Use soft evidence instead of likelihood
  evidence**, **Show Junction Tree structure (beta)**.
- **Miscellaneous**: **Create Log**, **Group headers of conditional probability tables**, **Freeze 1st
  column of CPT (1st column will follow the scroll bar)**, **Use the 'description' field as the labels of
  the nodes**, **Use paged CPTs**.

## Compiled mode

Click **Compile Bayesian Network**. UnBBayes builds a junction tree, and the window switches to *compiled
mode*:

- on the left, the *evidence tree*: every node by its name, with the probability of each state in percent
  (`yes: 11.03`). All nodes start expanded. The numbers always use a decimal point, in any language;
- on the right, the network, each node drawn as a box with its states, their probabilities and bars;
- the status bar shows how long the compilation took.

### Compiled-mode toolbar

| Button (tooltip) | What it does |
|---|---|
| **Print graph**, **Print graph preview**, **Save graph as an image** | As in edit mode. |
| **Collapse evidence tree**, **Expand evidence tree** | Hide or show the states of every node in the tree. |
| **Propagate evidence (Ctrl + P)** | Update all probabilities with the evidence entered. |
| **Return to edit mode** | Back to editing. The evidence is dropped: the next compilation starts from the prior probabilities. |
| **Information about Compilation (Log)** | Open the **System Log** window. |
| **Reset beliefs (Ctrl + R)** | Remove all evidence and show the prior probabilities again. |
| **Reset beliefs (Ctrl + Shift + R)** | Remove the evidence of the selected node only. |
| **Filter Node (Ctrl + L)** | As in edit mode. |

The two **Reset beliefs** buttons have the same tooltip on `main` ([#159](https://github.com/UnBBayes/unbbayes/issues/159)).
The first one is the one with Ctrl + R.

### Enter evidence

In the evidence tree:

- **Double-click a state** to enter *hard evidence*: that state becomes certain (100) and the node turns
  grey in the drawing. The other nodes are only updated when you propagate.
- **Ctrl + double-click a state** to enter *negative evidence*: that state becomes impossible (0).
- **Right-click a node or a state** to enter *likelihood evidence*. A dialog titled with the node's
  description and name, for example **Has bronchitis (B)**, asks for a value for each state. With
  **Conditions:** you can make the likelihood depend on other nodes of the same clique. **Confirm** applies
  it. The **Use soft evidence instead of likelihood evidence** option in [Global options](#global-options)
  turns these values into soft evidence.
- **Click a node's name** to select the node in the drawing.

Then click **Propagate evidence** (or press Ctrl + P). Enter more evidence the same way and propagate
again.

### Bounds from the tables' ranges

For a network saved with ranges, a box under the evidence tree gives the lowest and the highest probability of each
state of the chosen node (from version 4.51.0). See [See how sure an answer is](../tutorials/interval-answers.md).

### Remove evidence

- **Reset beliefs (Ctrl + R)** removes all evidence.
- To remove the evidence of one node, click its name in the evidence tree, then click the second **Reset
  beliefs** button (Ctrl + Shift + R). The probabilities are propagated again.

## Evaluate a network

**Evaluate probabilistic network** replaces the edit pane with an evaluation pane. Its table lists every
node with the columns **Node**, **Target**, **Evidence**, **Cost** and **Condition**. Choose the target
node and the evidence nodes, type a **Sample Size:**, and click **Run**. The pane then shows the
**Probability of Correct Classification:** and, for each evidence node, **MPCC (%)**, **MI (%)**, **IPCC
(%)**, **Cost** and **Marginal Cost**. **Return to edit mode** goes back. The evaluation samples the network
with likelihood weighting, see [Inference and learning algorithms](../reference/algorithms.md#evaluation).
A page on the evaluation is planned in [issue #151](https://github.com/UnBBayes/unbbayes/issues/151).

## Open and save

- **File > Open...** (Ctrl+O) opens a network. The file dialog has the filters **All Supported Network
  Files**, **Netica (.dne), Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz)** and **All Files**.
- **File > Open Example...** lists the networks that come with UnBBayes and with each installed plug-in, with a search.
  While no network is open, the main window offers three of them. An example opens as a copy: **Save** asks where to keep
  it, and the example itself never changes.
- **File > Save** (Ctrl+S) writes the network back to the file it was opened from. For a new network,
  or a file in a format the editor cannot write (`.dne`), it asks for a file name first.
- **File > Save as...** (Ctrl+I) asks for a file name. The filter is **Net (.net), XMLBIF (.xml), NET in
  GZIP (.net.gz)**: the format follows the extension you type. A message **File saved** confirms it, and the
  window title shows the new name.
- **When a file is already there**, UnBBayes asks *Do you want to replace it?* before it writes anything. The question
  names every file that would be replaced: a MEBN model, for example, is saved as `X.ubf`, `X.owl` and
  `X.repository`, and an MSBN as one file for each section, in the folder you choose.
- **File > Recent Files** lists the files opened before.
- **Closing a network with unsaved changes** asks *Save changes to asia.net?*, with **Save**, **Don't save** and
  **Cancel**. A change counts by content: what you change and change back is not a change, and neither are compiling
  and evidence. If the file can't be written, the window stays open.
- **When a format can't keep a change**, the question comes back after saving and says what is missing. A `.net` file,
  for example, has no size for a single node; **Save as...** `.xml` keeps it.
- **Quitting** asks one question that lists every network with changes, each with **Save it** checked. The button says
  **Save and quit**, or **Quit without saving** when nothing is checked; **Keep working** or Esc goes back. A network
  that couldn't be saved brings the question back, with the reason. Plug-in windows are listed only if their plug-in
  tells UnBBayes that they have changes.

What each format keeps and loses is in [File formats](../reference/file-formats.md). A network can also be
opened from the command line: `java -jar unbbayes-<version>.jar -gui -n FILE` (see
[command-line options](../get-started/install.md#command-line-options)).

## Keyboard shortcuts

| Keys | Where | Action |
|---|---|---|
| Ctrl+N, Ctrl+O, Ctrl+S, Ctrl+I | anywhere | New BN, Open, Save, Save as |
| F1 (⇧⌘/ on macOS) | anywhere | User guide (this site) |
| Ctrl+C, Ctrl+X, Ctrl+V, Ctrl+A | canvas, edit mode | Copy, cut, paste, select all nodes |
| Delete | canvas, edit mode | Delete the selection |
| Ctrl+F, Ctrl+L | network window | Search for a node, filter nodes |
| Enter | Name, Description, table cell | Apply the text typed |
| Ctrl+P | compiled mode | Propagate evidence |
| Ctrl+R | compiled mode | Reset beliefs (all evidence) |
| Ctrl+Shift+R | compiled mode | Remove the evidence of the selected node |

On macOS the shortcuts also use Ctrl on `main`; ⌘ is in an open pull request
([#16](https://github.com/UnBBayes/unbbayes/pull/16)).

## Where this is in the code

| Part | Class |
|---|---|
| Main window, menus, main toolbar, open and save | [`UnBBayesFrame`](../../src/main/java/unbbayes/gui/UnBBayesFrame.java) |
| Network window (switches between the panes) | [`NetworkWindow`](../../src/main/java/unbbayes/gui/NetworkWindow.java) |
| Edit mode | [`PNEditionPane`](../../src/main/java/unbbayes/gui/PNEditionPane.java), canvas [`GraphPane`](../../src/main/java/unbbayes/gui/GraphPane.java) |
| Compiled mode, evidence tree | [`PNCompilationPane`](../../src/main/java/unbbayes/gui/PNCompilationPane.java), [`EvidenceTree`](../../src/main/java/unbbayes/gui/EvidenceTree.java) |
| Compile, propagate, evidence | [`SENController`](../../src/main/java/unbbayes/controller/SENController.java) |
| Global options | [`GlobalOptionsDialog`](../../src/main/java/unbbayes/gui/GlobalOptionsDialog.java) |
| Labels (English, Portuguese) | [`GuiResources`](../../src/main/java/unbbayes/gui/resources/GuiResources.java), [`GuiResources_pt`](../../src/main/java/unbbayes/gui/resources/GuiResources_pt.java) |
