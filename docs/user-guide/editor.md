# The Bayesian network editor

<!-- tutorial-test: unbbayes.docs.EditorPageTest -->

The desktop editor: its window, menus and toolbars, and how to build a network, compile it, enter evidence and save
it. For a guided first tour, start with [Your first Bayesian network](../get-started/first-network.md).

*Em português: [O editor de redes bayesianas](../pt/editor.md).*

!!! success "Checked by a test"
    [`EditorPageTest`](../../src/test/java/unbbayes/docs/EditorPageTest.java) checks on each build that every menu
    item and button in the tables below has that name in the program.

Toolbar buttons show only an icon: hover over a button to see the name used here. On macOS, press ⌘ where this page
says Ctrl.

## The main window

The main window holds the menus, the main toolbars and a desktop where each network opens in its own
window. Several networks can be open at the same time.

### Menus

| Menu | Items |
|---|---|
| **File** | **New...** > **BN** (Ctrl+N), **Open...** (Ctrl+O), **Open Example...** (from version 4.52.0), **Open from Gallery...**, **Get All Gallery Models...**, **Save** (Ctrl+S), **Save as...** (Ctrl+Shift+S), **Recent Files**, **Exit** |
| **Edit** | **Undo** (Ctrl+Z), **Redo** (Ctrl+Shift+Z), **Cut** (Ctrl+X), **Copy** (Ctrl+C), **Paste** (Ctrl+V), **Delete**, **Select All** (Ctrl+A) |
| **View** | **Toolbars** (which toolbars to show), **Show Grid** (Ctrl+'), **Evidence Tree Order**, **Zoom In** (Ctrl+=), **Zoom Out** (Ctrl+-), **Actual Size** (Ctrl+0), **Zoom to Fit** (Ctrl+Shift+1), **Look and Feel** (**Light**, **Dark**, **Match System**) |
| **Window** | **Cascade**, **Tile top to bottom**, **Tile side by side** |
| **Plugins** | **Reload Plugins** |
| **Help** | **User guide** (F1; ⇧⌘/ on macOS) opens this site in your browser, in Portuguese when the UI is in Portuguese; **About UnBBayes** |

![The main window with asia.net open in edit mode](../assets/whats-new/4.38.64/after/light/02-edit.png#only-light)
![The main window with asia.net open in edit mode](../assets/whats-new/4.38.64/after/dark/02-edit.png#only-dark)

**Open from Gallery...** and **Get All Gallery Models...** download known networks from their own sources: see
[Open a model from the gallery](open-from-gallery.md). UnBBayes remembers the grid, the theme and the order of the
evidence tree: see [Where UnBBayes keeps your settings](../reference/configuration.md).

The program also builds a **Tools** and a **Sampling** menu, but no core feature fills them, so
they are not shown. Plug-ins can add items to them, and to **New...**.

### Main toolbar

From left to right: **New net**, **Open net**, **Save net**; **Light theme**, **Dark theme**, **Home System Look And
Feel** (follow the system's theme); **Organize windows in cascade**, **Organize windows from top to bottom**,
**Organize windows side by side**; **Open the UnBBayes user guide (website)**. The toolbar also has **Tools** and
**Plugins** buttons, hidden while no plug-in fills them.

## The network window in edit mode

**File > New... > BN** opens an empty window titled **New BN**; **File > Open...** opens a file in a window
titled with the network name and the file name, for example **Chest-clinic [asia.net]**. A network window
starts in *edit mode*. From top to bottom it has:

1. A toolbar (described below).
2. **Name:**, the **+** and **−** buttons, and **Description:** for the selected node.
3. The **Table** tab with the selected node's probability table.
4. The drawing area (the *canvas*), with scroll bars.
5. A status bar (**Ready**), with the zoom level at its right end.

### Move around the canvas

- **Zoom** with Ctrl and the mouse wheel, or with the **View** menu. On a Mac trackpad you can also pinch. Click the
  zoom level in the status bar to go back to 100%.
- **See the whole network** with **View > Zoom to Fit**.
- **Scroll** with the wheel; with Shift it scrolls sideways.
- **Drag the canvas** with the middle button, or hold Space and drag with the left one.

### Edit-mode toolbar

| Button (tooltip) | What it does |
|---|---|
| **Print graph**, **Print graph preview**, **Save graph as an image** | Print or export the drawing. |
| **Print table**, **Print table preview**, **Save table as an image** | Print or export the selected node's table. |
| **Reset** | Back to the selection pointer. |
| **Insert probabilistic variable** | Click the canvas to add a chance node. |
| **Insert decision variable**, **Insert utility variable** | Add the nodes of an influence diagram. |
| **Add a node of a type that a plug-in provides** | Shown only when a plug-in adds node types. |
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
description is free text. From UnBBayes 5.0, a description that is still the node's old name changes with it.

To delete a node, select it and press **Delete**, or use **Delete Item**.

Right-click a node for more commands: **Resize to fit text**, **Color Change**, **Auto distribute
horizontally**, **Auto distribute vertically**, **Node Align: Left**, **Node Align: Right**, **Node Align:
Top**, **Node Align: Bottom**, **Node Distribution: Vertical**, **Node Distribution: Horizontal**, **Belief
bar** and **Properties...**. The new window of UnBBayes 5.0 has no **Properties...**: a node's explanation text is in **Notes** in
the panel on the right, and only an explanation node has **Explanation phrases…** in this menu.

In the new window of UnBBayes 5.0, a node can look larger than it is saved, to show its whole name. If you resize it, the size you
see becomes the node's own, so a small drag can be a large step for the node.

### Arcs

Click **Insert edge**, then drag from the parent node to the child node. The child's table gets a column
for each state of the new parent. UnBBayes doesn't add an arc that would make a cycle, or a second arc between the same two
nodes, and says why. To remove an arc, select it and press **Delete**. Right-click an arc for its line
style and for **Invert Edge**, which makes the child the parent. **Undo** turns the arc back with the numbers of both
tables. UnBBayes doesn't invert an arc if that would make a cycle, or if the child can't be a parent: a utility node has no
children. While the network is compiled, the command is off.

### States

With a node selected:

- **+** (**Add state**) adds a state named `State` followed by its index, for example `State 2`.
- **−** (**Remove state**) removes the last state.
- In the tables of the nodes below it, every column that still exists keeps its numbers. The columns of a new state get the
  average of the others: look at them, and type the right numbers.
- To rename a state, double-click its name in the first column of the table, type the new name and press
  **Enter**.

### Probability tables

Select a node to show its table in the **Table** tab. A node without parents has one column of
probabilities, one row per state. A node with parents has one column for each combination of its parents'
states; the parents' states are the header rows of the table. Each column must add up to 1. A column that doesn't is
marked in orange.

To change a value, double-click its cell, type the number and press **Enter**.

**How numbers are read.** A comma and a point both work as the decimal sign. From UnBBayes 4.54.2:

- A large number is shown without groups, for example 250000 in a utility. You can copy it and paste it back.
- Groups from a spreadsheet work when they can be read in one way only: *1,234.50* is 1234.5, and *1,250,000* is 1250000.
- With English as the language, *250,000* can mean 250000 or 250, so UnBBayes doesn't use it: type 250000. If you paste a block that has
  such a number, nothing is pasted.
- A cell shows four decimals. Copying it takes all of them.

The list at the left of the table applies a function to the whole table when you click **Apply**:

- **Create uniform distribution**: every state gets the same probability.
- **Normalize table**: each column is divided by its sum, so it adds up to 1 (0.5 and 0.1 become 0.8333
  and 0.1667).
- **Replace zeros with uniform distribution**.

**Compiling needs columns that add up to 1.** From UnBBayes 5.0, **Compile Bayesian Network** refuses a network with a column
that doesn't. The message names the column, and offers two ways on:

- **Show the table** selects the node and scrolls to the column, so that you can correct the number.
- **Make them add up to 1 and compile** divides each marked column by its total. A column of zeros gets the same probability
  for every state. One **Undo** brings all your numbers back.

When a cell has a negative number, only you can correct it, so the message has no second button.

Rounded numbers are fine: 0.333 three times compiles, and 0.33 three times doesn't. The limit is 0.0005 for each state of the
node, and never more than 0.01. Before UnBBayes 5.0, any column was divided by its total without a message, and a file saved
after that had the changed numbers.

### Copy and paste

On the canvas, Ctrl+A selects all nodes, Ctrl+C copies the selected nodes, Ctrl+X cuts them and Ctrl+V
pastes: copying `A` and pasting gives a node `A_1`. The same commands are in the **Edit** menu, with
**Delete**, **Undo** and **Redo**. The pasted nodes keep the arcs between them and their tables. What
editing does to the tables of the nodes around them is in the next section.

### What editing does to your tables

Deleting, cutting and pasting change more than the nodes you select. A table has one column
per combination of its parents' states, so when a parent goes away its columns have to go too. These are the four things to know; each is pinned by a test in
[`EditNetworkIntegrityTest`](https://github.com/UnBBayes/unbbayes/blob/main/src/test/java/unbbayes/gui/EditNetworkIntegrityTest.java)
(named below), on the Chest Clinic network.

- **Delete or cut a node: its arcs go, and the children it leaves behind get an averaged table.** Each child
  loses that parent. Its table is rewritten, not kept: each column of the new table is the plain average of
  the old columns over the removed parent's states, so it still adds up to 1. Deleting *Smoker* leaves *Bronchitis*
  with one column, `0.3, 0.467, 0.233`, the average of its three old columns; the other nodes keep their parents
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
  average of the old columns, and a message names the node and the missing parent
  (`pastingAfterTheParentWasDeletedDropsTheLinkAveragesTheTableAndWarns`). If the parent is still in the
  network, a pasted copy of a single node keeps its arc to it
  (`copyingANodeKeepsItsLinkToAParentThatIsStillThere`).
- **Undo gives back the old tables.** After a cut or a delete, **Edit > Undo** (Ctrl+Z) restores the whole
  network: the nodes, their states, their arcs and every table
  (`undoAfterACutRestoresTheWholeNetwork`, `undoAfterADeleteRestoresTheWholeNetwork`). If you delete
  something and then see that a table changed, use Undo to get the old tables back.

### What Undo covers

In edit mode, each change you make to the network is one step of **Undo** (Ctrl+Z), and **Redo** (Ctrl+Shift+Z) does
it again: adding, deleting, pasting and moving nodes and arcs, resizing, aligning and spreading them, their colour,
their properties and explanation phrases, their tables, their notes, and what you do in **Groups of nodes**.

Undo does not cover how the network is shown, such as line width and style, or the **Global options**.

### Global options

**Global Option** opens a dialog with two tabs, and **Confirm**, **Reset** and **Cancel** buttons:

- **Inference Algorithm**: **Available algorithms** lists **Junction tree**, and more if you add plug-ins (see
  [Inference and learning algorithms](../reference/algorithms.md)). **Parameters for the algorithm**:
  **Use soft evidence instead of likelihood evidence**, **Show Junction Tree structure (beta)**.
- **Miscellaneous**: **Create Log**, **Group headers of conditional probability tables**, **Freeze 1st
  column of CPT (1st column will follow the scroll bar)**, **Use the 'description' field as the labels of
  the nodes**, **Use paged CPTs**.

## Compiled mode

Click **Compile Bayesian Network**. UnBBayes builds a junction tree, and the window switches to *compiled
mode*:

- on the left, the *evidence tree*: every node by its name, with the probability of each state in percent
  (`yes 11.03%`) and a bar. All nodes start expanded. The numbers use a decimal point in English and a comma in
  Portuguese;
- on the right, the network, each node drawn as a box with its states, their probabilities and bars;
- the status bar shows how long the compilation took.

### Compiled-mode toolbar

| Button (tooltip) | What it does |
|---|---|
| **Print graph**, **Print graph preview**, **Save graph as an image** | As in edit mode. |
| **Collapse evidence tree**, **Expand evidence tree** | Hide or show the states of every node in the tree. |
| **Evidence Tree Order** | The order of the nodes in the evidence tree: [see below](#order-the-evidence-tree). |
| **Propagate evidence (Ctrl + P)** | Update all probabilities with the evidence entered. |
| **Return to edit mode** | Back to editing. The evidence is dropped: the next compilation starts from the prior probabilities. |
| **Information about Compilation (Log)** | Open the **System Log** window. |
| **Reset beliefs (Ctrl + R)** | Remove all evidence and show the prior probabilities again. |
| **Remove evidence of selected node (Ctrl + Shift + R)** | Remove the evidence of the selected node only. |
| **Filter Node (Ctrl + L)** | As in edit mode. |

![The compiled network with evidence, and the evidence tree on the left](../assets/whats-new/4.38.64/after/light/04-evidence.png#only-light)
![The compiled network with evidence, and the evidence tree on the left](../assets/whats-new/4.38.64/after/dark/04-evidence.png#only-dark)

### Order the evidence tree

Choose the order in the list of the toolbar, or in **View > Evidence Tree Order**. UnBBayes remembers it.

| Order | What it does |
|---|---|
| **Graph Position** | as the nodes stand on the canvas; the default |
| **Alphabetical** | by the node's label |
| **Evidence First** | the nodes with evidence at the top |
| **File Order** | as in the network's file |

### Enter evidence

In the evidence tree:

- **Double-click a state** to enter *hard evidence*: that state becomes certain (100%) and the node gets a
  green frame and a check mark in the drawing. The other nodes are only updated when you propagate.
- **Ctrl + double-click a state** to enter *negative evidence*: that state becomes impossible (0%).
- **Right-click a node or a state** to enter *likelihood evidence*. A dialog titled with the node's
  description and name, for example **Has bronchitis (B)**, asks for a value for each state. With
  **Conditions:** you can make the likelihood depend on other nodes of the same clique of the junction tree.
  **Confirm** applies
  it. The **Use soft evidence instead of likelihood evidence** option in [Global options](#global-options)
  turns these values into soft evidence: the probabilities that the node should end up with (Jeffrey's rule).
  It is an option of the junction tree. From UnBBayes 5.0, the dialog always asks for what the chosen algorithm counts, so with
  a sampler it asks for likelihoods again. Before, it could go on asking for new probabilities, which then counted as likelihoods.
  With several such nodes, each one ends on your numbers, and the rest of the network changes as little as possible.
  Other evidence is used first. Probabilities that depend on another node work only when no second node has new
  probabilities. From UnBBayes 4.53.0, your numbers also hold when you add, change or remove other evidence later.
  When you propagate, the drawing gets a node for this evidence. Its name starts with `V_`. From UnBBayes 4.53.0, it is gone
  when you go back to edit mode, and saved files never have it.
- **Click a node's name** to select the node in the drawing.

Then click **Propagate evidence** (or press Ctrl + P). Enter more evidence the same way and propagate
again.

In an influence diagram, a decision shows the expected value of each option, also called its expected utility.
For a decision that comes after another open one, the number of an option is the best expected value you can still reach
if you settle on this option now, whatever you learn before, and choose the best option everywhere else. Make the decisions
in their order, and each one shows what to choose then.

Some options show no number:

- **impossible**: this option can't be true together with the evidence, so it has no expected value. The status line
  says so too.
- **–**: you chose another option of this decision.
- **?**: the number can't be calculated yet, because some of the evidence depends on another decision that is still open.
  The tooltip and the status line say what to do.

If some of the evidence depends on a decision that is still open, make that decision first. Until then, its numbers answer
a what-if and don't say which option to choose. Each number counts only the cases that end with this evidence. An option can
look good because its bad cases are left out.

While a decision is open, the probabilities are those you'd have if the option had been picked at random, each one equally
likely, and you hadn't been told which. This goes for the other nodes and for the probability of the evidence. To see the
probabilities for one option, choose it.

### Bounds from the tables' ranges

For a network saved with ranges, a box under the evidence tree gives the lowest and the highest probability of each
state of the chosen node (from version 4.51.0). These bounds change with **Propagate evidence**, like the
probabilities. See [See how sure an answer is](../tutorials/interval-answers.md).

### Remove evidence

- **Reset beliefs (Ctrl + R)** removes all evidence.
- To remove the evidence of one node, click its name in the evidence tree, then click **Remove
  evidence of selected node** (Ctrl + Shift + R). The probabilities are propagated again.

## Evaluate a network

**Evaluate probabilistic network** replaces the edit pane with an evaluation pane. Its table lists every
node with the columns **Node**, **Target**, **Evidence**, **Cost** and **Condition**. Choose the target
node and the evidence nodes, type a **Sample Size:**, and click **Run**. The pane then shows the
**Probability of Correct Classification:** and, for each evidence node, **MPCC (%)**, **MI (%)**, **IPCC
(%)**, **Cost** and **Marginal Cost**. **Return to edit mode** goes back. The evaluation samples the network
with likelihood weighting, see [Inference and learning algorithms](../reference/algorithms.md#evaluation).
What the numbers mean is in [Evaluating a network](evaluation.md).

## Open and save

- **File > Open...** (Ctrl+O) opens a network. The file dialog has the filters **All Supported Network
  Files**, **Netica (.dne), Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz)** and **All Files**.
- **File > Open Example...** lists the networks that come with UnBBayes and with each installed plug-in, with a search.
  While no network is open, the main window offers three of them. An example opens as a copy: **Save** asks where to keep
  it, and the example itself never changes.
- **File > Save** (Ctrl+S) writes the network back to the file it was opened from. For a new network,
  or a file in a format the editor cannot write (`.dne`), it asks for a file name first.
- **File > Save as...** (Ctrl+Shift+S) asks for a file name. The filter is **Net (.net), XMLBIF (.xml), NET in
  GZIP (.net.gz), LibDAI's factor graph (.fg)**: the format follows the extension you type. UnBBayes can save a `.fg`
  file but not open it, so keep a copy in another format. A message **File saved** confirms it, and the window title
  shows the new name.
- **When a file is already there**, UnBBayes asks *Do you want to replace it?* before it writes anything. The question
  names every file that would be replaced: a MEBN model, for example, is saved as `X.ubf`, `X.owl` and
  `X.repository`, and an MSBN as one file for each section, in the folder you choose.
- **When a file has problems that don't stop it from opening**, a window titled *Opened with warnings* lists them. The
  network is open and you can keep it on screen while you check each one; **Copy** copies the list.
- **File > Recent Files** lists the files opened before.
- **Closing a network with unsaved changes** asks *Save changes to asia.net?*, with **Save**, **Don't save** and
  **Cancel**. A change counts by content: what you change and change back is not a change, and neither are compiling
  and evidence. If the file can't be written, the window stays open. A MEBN model asks too, from MEBN 1.24.0 on.
- **When a format can't keep a change**, the question comes back after saving and says what is missing. A `.net` file,
  for example, has no size for a single node; **Save as...** `.xml` keeps it.
- **Notes are kept in a `.net` file** (also `.net.gz`). Saving as `.xml` or `.fg` leaves out the notes of the network
  and of its nodes (an explanation node's explanation is kept in `.xml`): a line under the network says so, and closing
  the window asks, naming the notes, even if you changed nothing.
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
| Ctrl+N, Ctrl+O, Ctrl+S, Ctrl+Shift+S | anywhere | New BN, Open, Save, Save as |
| F1 (⇧⌘/ on macOS) | anywhere | User guide (this site) |
| Ctrl+Z, Ctrl+Shift+Z | edit mode | Undo, redo |
| Ctrl+=, Ctrl+-, Ctrl+0, Ctrl+Shift+1 | network window | Zoom in, zoom out, 100%, fit the network |
| Ctrl+' | anywhere | Show or hide the grid |
| Ctrl+C, Ctrl+X, Ctrl+V, Ctrl+A | canvas, edit mode | Copy, cut, paste, select all nodes |
| Delete | canvas, edit mode | Delete the selection |
| Ctrl+F, Ctrl+L | network window | Search for a node, filter nodes |
| Enter | Name, Description, table cell | Apply the text typed |
| Ctrl+P | compiled mode | Propagate evidence |
| Ctrl+R | compiled mode | Reset beliefs (all evidence) |
| Ctrl+Shift+R | compiled mode | Remove the evidence of the selected node |

On macOS, use ⌘ instead of Ctrl.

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
