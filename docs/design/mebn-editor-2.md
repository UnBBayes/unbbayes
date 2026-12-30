# MEBN editor 2.0: UX spec

**Status:** Approved (#2868) — **Issue:** #2206 — **Updated:** 2026-12-30 — **Owner:** Org · Product designer

> **This page replaces the first spec (#2230).** Rommel asked for a new design as part of the product-wide revamp
> (#1768). He approved the direction and the teal pills on 2026-12-23, after seeing the mockups (#2206).

**Context.** The MEBN editor builds *multi-entity Bayesian network* (MEBN) models. A model is an **MTheory**: a set of
**MFrags**, each describing one piece of knowledge about kinds of things, such as how a sensor report depends on the ship
it saw. Asking about specific things (*how dangerous is ST0's situation at T0?*) builds an ordinary Bayesian network
for that question, the **SSBN** (situation-specific Bayesian network). The PR-OWL 2 and MEDG (multi-entity decision graphs) plug-ins are
built on this editor. Its interface dates from 2008.

**Goal.** Someone who knows the Bayesian network editor can build an MFrag, load evidence and ask a question without guessing
what an icon means, in light and dark, in English and Portuguese.

**In short:** the model, one MFrag and the selected element side by side; tools with a shape and a word; the probability
table under its node; one query panel instead of two dialogs; the answer first, then the part of the network around it.

**Release.** MEBN 2.0, on Core 5.0's shared components, or after it. MEBN 1.x keeps today's editor
([ruling](https://github.com/UnBBayes/unbbayes/issues/1508#issuecomment-8006554421)).

**Not in scope:** MEBN semantics, the file formats, the SSBN algorithms, the grammar of the table script, and UnBBayes'
main window around the editor (Core 5.0).

## Today

![Before: the MEBN editor after loading a knowledge base](../assets/tutorials/mebn/light/02-kb-loaded.png#only-light)
![Before: the MEBN editor after loading a knowledge base](../assets/tutorials/mebn/dark/02-kb-loaded.png#only-dark)

| Task | What is wrong today |
|---|---|
| Find a tool | Three groups of unlabelled icons: a row on top, five bitmap tabs, a vertical strip with **R**, **I**, **C** |
| See a node's settings | Split over the side pane, a bar above the canvas, and small unlabelled buttons |
| Edit a table | A separate 600 × 200 window whose buttons read "if…", "if…", "d…" |
| Ask a question | A modal dialog with two pages; the window freezes until the answer is ready |
| Read the answer | The whole network opens (41 nodes in the StarTrek example) and the answer is somewhere in it |
| Tell node types apart | Variables and conditions are the same green house |

## The window

![After: an MFrag being edited, with the model on the left and the selected node on the right](../assets/design/mebn-editor-2/light/01-model.png#only-light)
![After: an MFrag being edited, with the model on the left and the selected node on the right](../assets/design/mebn-editor-2/dark/01-model.png#only-dark)

| Part | Holds | Rules |
|---|---|---|
| **Header** | The view switch **Model · Map · Beliefs**; on the right, **Knowledge base**, **More** (Save as picture…, Options…) and **Ask…** | *Beliefs* is enabled once a question has been answered. The knowledge base button always says what is loaded. |
| **Side bar**, left | Four text tabs: **Model, Variables, Entities, Evidence**, each with a filter and a list | 252 px, resizable; it grows to fit its tab names. Counts are plain muted text. |
| **Tool bar**, above the canvas | **Select**, then **MFrag, Resident, Input, Context, Variable, Arc**, then **More nodes** with the plug-ins' types (MEBN itself brings one, *Identity node*), then **Delete** | Each tool shows the shape it draws, and a word. The active tool has the accent outline and bold text. |
| **Canvas** | One MFrag: its path, name and a one-line summary; the nodes; a legend; zoom and **Fit**; **Arrange** in the title line | The legend is at the bottom, 20 px from the left like the title. It takes two lines where one doesn't fit, as in Portuguese. It hides when the canvas is less than 400 px high, and while a node is under it (#4767): it has no background, and the words would cross. |
| **Inspector**, right | Everything about the selected element, with its **name at the top** | 284 px, resizable, closed with ✕, back on the next selection or with *View › Inspector*. Narrow windows differ, see below. |
| **Status line** | The result of the last action | Success never opens a dialog. |

**Inside UnBBayes.** The main menu and UnBBayes' own tool bar stay above this window. This page changes neither. *File ›
Save*, *Edit › Undo* and the *View* and *Window* menus act on the editor as they do today. Nothing here
needs the main window to change. In [Core 5.0](core-5.md) the editor is a tab of the new window, without a
title bar of its own:

![After: the editor as a tab of the Core 5.0 window, with one observation added in Beliefs](../assets/design/mebn-editor-2/light/17-in-the-app.png#only-light)
![After: the editor as a tab of the Core 5.0 window, with one observation added in Beliefs](../assets/design/mebn-editor-2/dark/17-in-the-app.png#only-dark)

**Narrow windows.** When the tools no longer fit, the bar gives way in this order: the gaps get smaller, down to 4 px; *Delete* loses its word, as in the Portuguese window below; then the other tools do, except the active one. A shape without
its word keeps it as tooltip and accessible name. This is measured, not a fixed width, because Portuguese words are longer. When the header no longer fits, the **Knowledge base** button's words are cut, and then it shows only its sign, a cylinder; its menu is the same. While the tools are off, the status line says why. Two parts then
move behind a button, as in [Core 5.0](core-5.md):

| Width | What changes |
|---|---|
| Below 1000 px | The inspector is closed. **Details**, right of the view switch, opens it over the canvas. A selection doesn't open it, because it would cover the canvas; while it is open, it follows the selection. |
| Below 800 px | **List**, left of the view switch, does the same for the side bar. |

**Enter** on a selected node also opens the inspector, with the focus in it. **Esc** closes what is over the canvas, and the focus goes back to where it was.

![The same window in Portuguese](../assets/design/mebn-editor-2/light-pt/01-model.png#only-light)
![The same window in Portuguese](../assets/design/mebn-editor-2/dark-pt/01-model.png#only-dark)

## The MFrag canvas

The shapes come from the MEBN literature and stay. Each kind has a line colour and a pale fill of the same hue. These are
new roles in Core's `CanvasPalette`, so no shape class holds a colour of its own. You can still give a node [another fill](#a-nodes-own-colour).

| Kind | Shape | Light: line / fill | Dark: line / fill | Text |
|---|---|---|---|---|
| Resident | Rounded rectangle | `#B45309` / `#FFF6E5` | `#FBBF24` / `#2C2517` | **Name(arguments)**, then its states |
| Input | Trapezoid, dashed line | `#5B6779` / `#EEF1F5` | `#94A3B8` / `#252B35` | Name(arguments), then *from* its home MFrag |
| Context | House | `#15803D` / `#EAF7EE` | `#4ADE80` / `#18291F` | The condition as written |
| Variable | Pill | `#0E7490` / `#E6F5F8` | `#67D3E8` / `#15282D` | `isA(s, Starship)` |
| Decision (MEDG) | Rectangle | `#7C3AED` / `#F3EEFF` | `#A78BFA` / `#272238` | Name(arguments) |
| Utility (MEDG) | Diamond | `#DB2777` / `#FDEEF5` | `#F472B6` / `#321F2A` | Name(arguments) |

- **Contrast**, computed by `DesignKit.contrast()` in both themes: every line is at least 4.1:1 against the canvas and its
  own fill (3:1 needed), all text at least 6.0:1 (4.5:1 needed).
- **Card outlines** (belief cards, Map cards) use a new role `outline()`, `#7F8896` light and `#6B7686` dark, at least
  3.3:1. Today's `nodeBorder()` is 1.4:1 light and 1.6:1 dark, so it stays for decoration only.
- **Selection** is a 2 px accent line with a soft halo. Kind is told by shape as well as by colour.
- **States line:** up to four states, then *+ n more*. **Names:** the node grows to 250 px, then wraps to two lines, then ends in an
  ellipsis with the full name as tooltip. `NodeCardSize` doesn't do this (it sizes belief cards), so it is a new helper;
  it belongs in Core because the Bayesian network canvas needs the same rule.
- **An input node says *from* and the name of its node's MFrag,** also when that is the MFrag it is in, as in the [picture with MEDG](#plug-ins).
- **Clicking *from Starship_MFrag*** opens that MFrag with the node selected. The inspector's **Open in Starship_MFrag** does
  the same without a mouse.

### Where nodes go

**No node covers another** (Rommel, 2026-12-23). At least 16 px are free between any two. The new shapes are wider than
today's, so places saved for the old ones can be too close.

![After: Starship_MFrag arranged in rows, with Arrange in the title line and Undo in the status line](../assets/design/mebn-editor-2/light/18-arranged.png#only-light)
![After: Starship_MFrag arranged in rows, with Arrange in the title line and Undo in the status line](../assets/design/mebn-editor-2/dark/18-arranged.png#only-dark)

**Arrange**, at the right of the MFrag's title line and in the empty canvas's right-click menu (*Arrange nodes*), puts the
nodes of this MFrag in rows, each centred:

| Row, from the top | Order in the row | Space |
|---|---|---|
| 1. Variables | As in the MFrag | 24 px between nodes; 32 px to the next row |
| 2. Context nodes | As in the MFrag | The same |
| 3. Input nodes | The order with the fewest crossing arcs | 24 px between nodes; 40 px to the next row, for the arcs |
| 4. Resident nodes, with a plug-in's decision and utility nodes | The same | The same. A node goes one row below its lowest parent in rows 4 and down, so every arc points down |

- **An empty kind leaves no empty row.** Any other plug-in type goes in the last row that its arcs allow, or with the context
  nodes when it has none.
- **A long row** of any kind goes on in a second one when it is wider than the canvas. For resident nodes the second row is still above everything that they point to.
- **One step back.** The status line says *Nodes arranged.* with an **Undo** link, and *Edit › Undo* does the same. The link goes
  away at the next change. If nothing had to move, it says *The nodes were already arranged.*
- **Nothing else changes:** the selection, the zoom, the arcs and the other MFrags stay. While a question runs, *Arrange* is disabled.

**Opening a saved model.** The file doesn't change until you save.

| When an MFrag is shown | What happens |
|---|---|
| Every node has room | Nothing moves, whatever the order of its rows |
| Some nodes are too close, or have the same place | Only those move, right or down, by as little as it takes, and any node that is then in the way. Left stays left of right, and above stays above |
| More than half of the nodes have exactly the same place as another one, as in `ProcurementRedFlags.ubf` | Nobody has placed them, so the whole MFrag is arranged, as with *Arrange* |

- When nodes moved, the status line says so, the first time each MFrag is shown.
- **The model doesn't count as changed**, so closing it asks nothing. *Save* writes the places as you see them; an MFrag you
  didn't open keeps the places it had.
- The classic editor can still open the file: its nodes are smaller, so they have more room.

**While you work**

- **A node you add, paste or drop on another** goes to the nearest free place. The nodes that were there don't move.
- **A node that grows,** because of a longer name or more states, moves the nodes it would cover right or down, in the same step.
- **Pictures and printing** show the same places as the canvas.

*Core has a layout to start from:* `LayeredLayout` (#1729) makes the rows and orders them by their arcs.
`MEBNController.organizeAllNodes` already uses these four rows, but no menu calls it and it puts all residents in one row.

### A node's own colour

The colour says the kind of a node, and you can give any node another one, as today (Rommel, 2026-12-23).

![After: three nodes with a colour of their own, and Appearance open in the inspector](../assets/design/mebn-editor-2/light/19-colour.png#only-light)
![After: three nodes with a colour of their own, and Appearance open in the inspector](../assets/design/mebn-editor-2/dark/19-colour.png#only-dark)

- **Where:** *Colour…* in a node's right-click menu opens **Appearance** in the inspector, with the focus on the colours. Every kind
  of node has that part, so the keyboard gets there without the menu. It has Core's six colours and *Another colour…*, which
  opens today's colour window. A choice shows at once, on every selected node, and the model counts as changed.
- **Back to the colour of its kind:** the first of the six colours. It follows the theme; the others stay as you chose them.
- **What changes is only the fill.** The shape, its line and the dashes of an input node stay, so the kind can still be told. The line
  is at least 4.1:1 against the canvas, whatever the fill.
- **The text stays readable:** all of a node's text, with the states and the *from* line, takes Core's `CanvasPalette.textOn(fill)`. It was
  at least 4.5:1 on each of 636,056 colours spread over the whole range, in light and in dark.
- **Everywhere else** a kind keeps its colour: the tree, the tool bar, the legend and the Map.
- **Copies keep it.** A pasted node has the colour of its original. An input node has its own, not its resident node's.

**Colours in saved files.** A `.ubf` file has a colour for every node, also when nobody chose one: the old default of its kind.
So a node has its own colour only when the saved one differs from that default. In the example models, no node of the four kinds does.

| Kind | Old default, shown as the colour of its kind |
|---|---|
| Resident | `#FEFA9E` |
| Input · *Identity* | `#DCDCDC` |
| Context · Variable | `#B0FC83` |
| A plug-in's node | The colour of a new node of its type: for MEDG, `#FFC800` for a decision and `#00FFFF` for a utility |

- Choosing the first colour writes the old default back, so the file format stays and the classic editor shows its usual colour.

## The probability table

![After: the table script of DangerToSelf docked under its MFrag](../assets/design/mebn-editor-2/light/02-table.png#only-light)
![After: the table script of DangerToSelf docked under its MFrag](../assets/design/mebn-editor-2/dark/02-table.png#only-dark)

**Edit table** opens the table under the canvas, in the same window. The MFrag stays visible above it, and the split can be dragged.

- Script with line numbers, colours for keywords, parents, states and functions, and soft-wrapped long conditions.
- **Insert** lists the parents, this node's states, the conditions and the functions. A click inserts at the cursor. After a parent's name, it
  offers that parent's states too, because a comparison needs one.
- The text is checked while typing pauses: *No problems*, or the first problem in words with its line number.
  **Check** has every problem it can find, with a link to its line. Names are checked once the script can be read, and a line says so until then.
- **Apply** is disabled while there is a problem, and leaves the table open. Leaving with unapplied changes asks *Apply, Discard, Cancel*. With a
  problem it says which one, and only *Discard* and *Cancel* are there. *Cancel* above the script reads *Close* while nothing is typed.
- The table stays open while the user looks at another MFrag, since a parent's home is often one. The *Map* hides it until *Model* is chosen again.
  While something else is selected, the node's name in the title is a link back to it, and what was typed stays.
- Saving the file keeps what is typed, also with a problem, and the status line says so. The file can hold such a script, and losing it would be worse.
  A node whose table has a problem gets the red **!** in the side bar that a condition gets, and so does its MFrag while it is closed. *Ask* answers a question that doesn't need the table. For one that does, the panel says which table to correct first.
- A plug-in's own compiler reads a script only on *Apply*, because it may keep what it reads.

### The new table language

LPD 2 ([design note](lpd2.md), [#2597](https://github.com/UnBBayes/unbbayes/issues/2597)) comes with MEBN 1.25.0, before this editor, so the shell has a place for it from the start.

![After: the script of DangerToSelf translated to the new language, with what the check found](../assets/design/mebn-editor-2/light/21-new-language.png#only-light)
![After: the script of DangerToSelf translated to the new language, with what the check found](../assets/design/mebn-editor-2/dark/21-new-language.png#only-dark)

The column beside the script has two tabs, and the title line says which language the script uses.

- **Insert** follows the language that the script's first word says, also while it is typed. In LPD 2 it has the parents with their arguments, a row
  of the node's states or the distributions that fit its number, `case`, `… -> …` (one more condition of a `case`), `any`, `all`, `count`, `let` and the
  functions. It offers only what *Check* accepts, so `noisy_or` comes with [#3362](https://github.com/UnBBayes/unbbayes/issues/3362). A node
  without parents has no conditions, in both languages.
- **Check** lists every problem with its line and its fix, not only the first. A click goes to the line.
- **How it is calculated** ([#3363](https://github.com/UnBBayes/unbbayes/issues/3363)) says in one sentence what the compile report calls its route:

    | Route | The sentence |
    |---|---|
    | `table` | It is one table, with {0} numbers. |
    | `chain` | It goes through the entities of type {0} one at a time. As one table, {1} of them would need {2} numbers. |
    | `noisy` | Each cause is calculated by itself, so many causes stay fast. |
    | `bins` | It is calculated in steps, {0} numbers in all. |
    | `refused` | Too big: {0} numbers, and the limit is {1}. Then what to change, as the report says it. **Apply** stays on, because the script is right and a smaller question may work |

    The size depends on the evidence. The sentence uses what is loaded now, and says so when nothing is loaded.

    **When a node misses a faster way,** a second sentence gives the report's reason, such as *It could go through them one at a time, but this is turned off.* The report never falls back without saying why, and neither does the window.

- **After a question,** the report's warnings are with the others in Beliefs, under *3 warnings while building this network*: an `all` that was true because there was nothing to check, and each entity that was left out because a parent isn't in the network, with
  that parent's name. Each has a link to its line of the script.
- **A new table starts in the new language,** with its marker in the first line. A table that exists keeps its language until it is translated.
  The marker alone counts as no script, so closing the table asks nothing and the file gets nothing. A node with a plug-in's compiler, or with
  the option that limits its parents, starts empty as before, because LPD 2 can't be used there.

**Translate to LPD 2…** ([#3164](https://github.com/UnBBayes/unbbayes/issues/3164)) is in the title line of an old script. It changes nothing by itself:

1. The new script appears in the editor, with the comments kept. **Show the old script** puts both side by side.
2. *Check* compares the two tables, for every combination of entities that the evidence loaded now gives this node, within 0.000001. **Apply is on only after *The same table*.** For the other results it is off, and the old script stays.
3. **A script that can change later gets a warning with its line,** also when the tables are equal now. These are the scripts the design note flags: a
   `~`, or an *or* between two parents. In the picture it is line 21: when a ship has only one of the two parents, the old script used it and the new one doesn't.
4. **Apply** puts it in the model, and *Undo* brings the old script back.

The results that leave **Apply** off:

| Result | What *Check* says |
|---|---|
| They differ | The first case that differs, with both numbers |
| No entities | Not compared: there are no entities. Load evidence or add some |
| There are entities, but none that this node applies to | Not compared: with this evidence, {0} is in no network. Load evidence that uses it |
| The table is too big | Not compared: the old table would have {0} numbers. Load evidence with fewer entities, compare, and load the rest again |

**Translate all…**, in **More**, does the same for the whole model: a list of the tables with *same*, *same, with a warning* or *differs*, and a tick for each. Those that
differ or couldn't be compared can't be ticked, and say why. It builds networks for the whole model, so it runs like a question: with progress, **Cancel**, and editing paused. Nobody has to translate: old scripts keep working in every 2.x version.

This part is the shell only. The editor inside it, `gui/mebn/cpt/**`, belongs to the Table scale work, and its new table
views go in the same place.

## Entities, evidence and the knowledge base

![After: entity types and their entities in one list](../assets/design/mebn-editor-2/light/03-entities.png#only-light)
![After: entity types and their entities in one list](../assets/design/mebn-editor-2/dark/03-entities.png#only-dark)

- **Entities** lists each type with its entities underneath. The inspector renames the type, marks it as ordered, adds
  entities, and lists the nodes that use it. **Add a type under this one** makes a subtype, shown indented under its parent.
- **The order of an ordered type** is the order of its entities, such as time steps. The inspector's list has **Move up** and **Move down**, also as
  Alt+↑ and Alt+↓. *Ordered* can change only while the type has no entities, and a line under the box says so.
- **Deleting:** a type or an entity that the model uses can't be deleted, and the status line says where it is used. Deleting
  an entity also deletes the observations about it, after a question. The inspector of a type and of an entity both have **Delete**.

![After: the findings of StarshipClass and the form that adds one](../assets/design/mebn-editor-2/light/04-findings.png#only-light)
![After: the findings of StarshipClass and the form that adds one](../assets/design/mebn-editor-2/dark/04-findings.png#only-dark)

- **Evidence** lists the resident nodes with how many observations each has. (MEBN calls an observation a *finding*; the tooltip says so, and the files keep the word.) The inspector lists them, removes them and
  adds new ones. An argument's label is its name and type, *st · Starship*.
- **Two values for the same entities contradict each other,** so the second is refused. The form says which value is there, and to remove it first.
- **Uncertain evidence** ([#3319](https://github.com/UnBBayes/unbbayes/issues/3319)): with *Allow uncertain evidence* on in Options, the
  list **Value** ends with *Uncertain evidence…*. It asks what the numbers say, how often the sign would be seen in each state or how probable each
  state should be in the answer, and has one field for each state. In the list, the observation reads *ST3: uncertain*. While *Add* is off, a line under the choice says why. The sign ≈ isn't used here: it marks an answer that is close and not exact. Without the option, nothing changes.

![After: the knowledge base menu of an example, with the evidence that comes with it](../assets/design/mebn-editor-2/light/14-knowledge-base.png#only-light)
![After: the knowledge base menu of an example, with the evidence that comes with it](../assets/design/mebn-editor-2/dark/14-knowledge-base.png#only-dark)

- The **Knowledge base** button opens a menu: what is loaded and from where, [the evidence that belongs to this model](#evidence-from-a-list),
  *Load evidence…*, *Save evidence…*, *Clear evidence…* and *Choose another knowledge base…* (the Options tab).
- *Clear evidence…* asks first. There is no undo for it today, so the question says so.
- *Save evidence…* asks before it replaces a file.
- **Nodes that miss their numbers** ([#3482](https://github.com/UnBBayes/unbbayes/issues/3482)): several nodes with new probabilities move each
  other. A line above the network in *Beliefs* names the node and the state with the largest difference, and **Show** lists every node that is more than
  1 percentage point away, with its states, the user's numbers and the ones in the answer. A click on a node there selects it.
- **Uncertain evidence can't be saved:** a knowledge base only keeps plain values. *Save evidence…* says how many observations that leaves out, and asks
  whether to save the rest, before it asks for a file.
- *Load evidence…* adds to what is already there. What it does when something doesn't fit is [below](#when-a-file-doesnt-fit).
- **A plug-in with its own knowledge base controls** (`IKBToolBarBuilder`) gets a section at the top of this menu, and the
  button's text comes from it. For the triplestore that is *Triplestore: connected* or *not connected*, with the repository
  address. Both are shown only, as today; connecting is done in Options. *Load* and *Save* are hidden there, because a
  triplestore doesn't support them. ***Clear evidence…* stays:** as today, it removes the entities and observations added in the editor, and its question says
  that the triplestore isn't changed.
- **A knowledge base without files** loads and saves without a file dialog, as today, so those two items lose their *…*.

### Evidence from a list

For [#4741](https://github.com/UnBBayes/unbbayes/issues/4741). **Someone who opens an example loads its evidence and asks a question without seeing a file window.**

![After: asking a question in an example that has no evidence yet; the evidence that comes with it is listed](../assets/design/mebn-editor-2/light/30-example-evidence.png#only-light)
![After: asking a question in an example that has no evidence yet; the evidence that comes with it is listed](../assets/design/mebn-editor-2/dark/30-example-evidence.png#only-dark)

**An example brings its evidence with it.** Each set of evidence has a name and one line that says what is in it, like the example itself on the start page. One click loads it. It is in two places:

- **The Knowledge base menu,** under *Evidence for this example*, always. A tick marks the set that is loaded.
- **Ask,** as cards, while the example has no observations. The cards take the place of the note about missing entities. After the click, the panel stays open with the same node,
  the entity fields fill, and the focus goes to the first of them. When there are observations, the cards are gone and the line says *Uses the 36 observations in the knowledge base.*
  A line above the cards says that a choice isn't final: *One at a time. You can change it later.*
- When an example with evidence opens, the status line says *This example comes with evidence.* **Show** opens the menu.

**The sets of an example are situations, so only one is loaded at a time.** The menu says so under its heading: *One at a time: another one replaces it.* The starting point is always **the example as it was opened**: the entities and observations of its file stay,
such as the time steps T0 to T3 in StarTrek, and everything that came after goes, the set before and what the user added. The result is the same as opening the example again and loading the other set. MFrags, nodes and tables that the user changed stay.

- **If nothing was changed since, there is no question,** because one click brings the old set back.
- **If the user added, removed or changed anything, or loaded a file too,** a question comes first: *Load "One starship, distance unknown"? It replaces what is loaded, with what you added or
  changed. This can't be undone.* **Replace** or **Cancel**, and Cancel has the focus. *Save evidence…* keeps the work first.
- **Nothing to lose, no question:** after *Clear evidence…*, or when *Save evidence…* has just written all of it to a file.
- **A click on the set with the tick** closes the menu if nothing was changed. Otherwise the same question comes, and *Replace* gives the set back as it was.

![After: the knowledge base menu of a model of your own, with the files in its folder and the one used last](../assets/design/mebn-editor-2/light/31-own-evidence.png#only-light)
![After: the knowledge base menu of a model of your own, with the files in its folder and the one used last](../assets/design/mebn-editor-2/dark/31-own-evidence.png#only-dark)

**A model of the user's own** has two short lists in the same places, by file name:

- **In this model's folder:** the files there that the knowledge base can read, such as `.plm`, by name, at most five. Subfolders aren't searched.
- **Used last with this model:** at most five, the newest first, with their folder. A file that is in the first list isn't in the second. UnBBayes remembers this for each model, because evidence for
  another model rarely fits. Files that are gone aren't shown.
- **A click adds the file to what is there,** as *Load evidence…* does, because one's own evidence is often in several files. Each one that is loaded has a tick.
- Under each heading a line says it: *Each one adds to what is loaded.*
- A heading without files isn't shown. A new model that was never saved has neither list.
- **In Ask,** the same files are cards under the note that a type has no entities, at most three; the menu has the rest.

**What stays the same**

- ***Load evidence…* stays,** in the menu, and in Ask as **Load evidence from a file…**. Its window starts in the model's folder; for an example, in the folder of its evidence; for a new model, in the last folder used.
- **[When a file doesn't fit](#when-a-file-doesnt-fit)** holds for every click here too. For an example's set, the file is compared with the model without the set before it. If the new file can't be read, the old set stays.
- **An example saved with *Save as…*** is a model of the user's own from that moment, and its file holds the entities that are there, those of the set and those the user added. So nothing takes them away any more: the example's list goes, its
  sets are under *Used last with this model*, with their names, as long as their files are there, and a click adds, as with every file there. To go through the situations again, open the example again.
- **While a question is answered,** the lists are disabled, with the same reason as the rest of the menu.
- **A triplestore, or a knowledge base without files,** has no lists.
- **Keyboard and screen reader:** the arrow keys reach every set in the menu, and Tab every card in Ask. A set is read as its name, its line and *loaded*.
- **In a narrow window,** where the knowledge base's button is only a cylinder, its menu has the lists too. The classic editor doesn't get them.
- **A long list** scrolls, in the menu and in the panel. Names and lines are cut with *…* and have the whole text as tooltip.

**Where the names come from.** The entry of an example in [`examples.json`](../developer/plugins.md) gets a list:

```json
{
  "file": "mebn/StarTrek/StarTrek.ubf",
  "name": {"en": "Star Trek", "pt": "Star Trek"},
  "description": {"en": "Which starships are a danger?", "pt": "Quais naves são um perigo?"},
  "evidence": [
    {
      "file": "mebn/StarTrek/KnowledgeBase_Situation1.plm",
      "name": {"en": "Four starships around ours", "pt": "Quatro naves ao redor da nossa"},
      "description": {"en": "Two are cloaked. Sensors report on three.", "pt": "Duas camufladas, três com relatórios."}
    }
  ],
  "question": {
    "text": {"en": "How much danger is our ship ST0 in, at T0?", "pt": "Quanto perigo corre a nossa nave ST0, em T0?"},
    "node": "DangerToSelf", "arguments": ["ST0", "T0"],
    "evidence": "mebn/StarTrek/KnowledgeBase_Situation1.plm"
  }
}
```

- The rules are those of the examples: only files of the plug-in's own folder, a missing file is left out, and Portuguese falls back to English. A Core that doesn't know `evidence` ignores it.
- **`question`** is [the question to try](#a-question-to-try). Only the editor reads it.
- **An example in a folder without `examples.json`** shows the evidence files next to it, by file name.
- **Everything is only read,** so it works in an installed program whose folder can't be written to.
- **Core has to say which example a window came from.** Today the copy keeps only its title and file name.

**The names for MEBN's own examples.** The MEBN plug-in has no `examples.json` yet, so it gets one, with these:

| Example | Evidence | Name · line | Nome · linha |
|---|---|---|---|
| **Star Trek** · Which starships are a danger? (Quais naves são um perigo?) | `KnowledgeBase_Situation1` | Four starships around ours · Two are cloaked. Sensors report on three. | Quatro naves ao redor da nossa · Duas camufladas, três com relatórios. |
| | `KnowledgeBase_Simple_HP_ST4_T1` | One starship, distance unknown · ST4 and a friendly ship are in our zone. | Uma nave, distância desconhecida · ST4 e uma nave amiga estão na nossa zona. |
| | `KnowledgeBase_Simple_HP_ST1_T1` | One starship at phaser range · ST1 is in our zone, with no friendly ship. | Uma nave ao alcance do phaser · ST1 na nossa zona, sem nave amiga. |
| **Server room** · How warm is each room, and which sensor is broken? (**Sala de servidores** · Qual é a temperatura de cada sala, e qual sensor está com defeito?) | `ServerRoom` | Two rooms, five sensors · Two sensors in R1 read 28.4 and 27.1 °C. | Duas salas, cinco sensores · Dois sensores em R1 leem 28,4 e 27,1 °C. |
| **Vehicle identification** · What kind of vehicle did the sensor see? (**Identificação de veículos** · Que tipo de veículo o sensor viu?) | `VehicleIdentification` | Two moving objects · One slow on rough ground, one faster on a road. | Dois objetos em movimento · Um lento em terreno ruim, um mais rápido na estrada. |
| **Vehicle identification, with images** · The same, with reports from images and the weather. (**Identificação de veículos, com imagens** · O mesmo, com relatórios de imagens e o tempo.) | `VehicleIdentification_extended` | One large object, seen from the side · The image report says tracked. | Um objeto grande, visto de lado · O relatório da imagem diz: com esteiras. |
| **Conference in Lahore** · Is an attack planned, and where? (**Conferência em Lahore** · Há um ataque planejado, e onde?) | `LahoreBombing` | Five people, two places · Reports on a missing car and explosive residue. | Cinco pessoas, dois lugares · Relatos de um carro sumido e de resíduo de explosivo. |
| **Drones for hospitals** · Will critical material reach each hospital? (**Drones para hospitais** · O material crítico chegará a cada hospital?) | `UAVCriticalMaterialTransportation` | Six drones, three hospitals · Five drones serve R1, one serves R2. | Seis drones, três hospitais · Cinco drones atendem R1, um atende R2. |
| **Hepar II** · Which liver disorder explains the findings? (Qual doença do fígado explica os achados?) | none | | |

`StarTrek_Simple_TwoSTs.ubf` isn't in the list: eight of its nodes have no states, so UnBBayes can't answer a question about it. Its two evidence files fit `StarTrek.ubf`, and are there.

**The list gets shorter on purpose.** Without an `examples.json`, Core lists every file in the folder that it can open. With one, it lists only the examples in it. So the networks that were saved from an answer leave the list (the `.net` and `.xml` files of Hepar II and the `ssbn.net` of the drones). They stay in the folder, and *Open* finds them.

### A question to try

For [#4747](https://github.com/UnBBayes/unbbayes/issues/4747). **An example opens with one question that is ready to ask.**

![After: StarTrek as it opens as an example, with a question to try and its evidence](../assets/design/mebn-editor-2/light/32-example-question.png#only-light)
![After: StarTrek as it opens as an example, with a question to try and its evidence](../assets/design/mebn-editor-2/dark/32-example-question.png#only-dark)

- **When an example opens,** from the page *New MTheory*, the start page or *File › Open example…*, the MFrag of the question's node is open, all of it in the canvas, and *Ask* is beside it. No node is picked yet, so there are no entity fields.
- **A click on the question** loads its evidence, picks the node and fills the entities in. The focus goes to **Ask**. It doesn't ask by itself, so that people see what a question is made of. If evidence is loaded, [the same rules](#evidence-from-a-list) hold as for its set.
- **Picking a node, or a set of evidence,** is the other way. The question stays above until the first answer. If its node or one of its entities was renamed or deleted, it isn't shown.
- Below 1000 px, where the inspector is closed, *Ask* doesn't open by itself. **Ask…** opens it, with the question.
- **Keyboard and screen reader:** the question is a button, read with its line: *Can starship ST4 harm us, at T1? Loads "Four starships around ours".* When the example opens, the focus is on it.

| Example | Question | Pergunta | Asks | Answer |
|---|---|---|---|---|
| Star Trek | Can starship ST4 harm us, at T1? | A nave ST4 pode nos causar dano, em T1? | `HarmPotential(ST4, T1)`, with *Four starships around ours* | *true* 85.0% |
| Server room | How warm is room R1? | Qual é a temperatura da sala R1? | `Temperature(R1)` | 27.0 °C on average |
| Vehicle identification | What kind of vehicle is OBJ1? | Que tipo de veículo é OBJ1? | `ObjectType(OBJ1)` | *Tracked* 94.9% |
| Vehicle identification, with images | What kind of vehicle is OBJ1? | Que tipo de veículo é OBJ1? | `ObjectType(OBJ1)` | *Tracked* 99.7% |
| Conference in Lahore | Is the conference CONF the target of the attack CONFATK? | A conferência CONF é o alvo do ataque CONFATK? | `IsTarget(CONF, CONFATK)` | *true* 49.8% |
| Drones for hospitals | Will the material reach hospital HOSP1? | O material chegará ao hospital HOSP1? | `GoalAchievement(HOSP1)` | *C_High* 86.8% |

The answers are what MEBN 1.27.0-SNAPSHOT gives today, for the test; the window doesn't show them before the question. Hepar II has no evidence and no patient, so it has no question. An example without one opens as today, with *Ask* closed.

### When a file doesn't fit

For [#3388](https://github.com/UnBBayes/unbbayes/issues/3388). **After a load, no node has two values for the same entities, and nothing is left out without a word.**

![After: loading a file in which two observations have another value](../assets/design/mebn-editor-2/light/20-load-clash.png#only-light)
![After: loading a file in which two observations have another value](../assets/design/mebn-editor-2/dark/20-load-clash.png#only-dark)

**The file has another value for the same entities.** One question comes before anything is loaded, with every such observation in a list that scrolls:

- **Keep the values here** (the main button) leaves out those lines of the file and loads the rest.
- **Use the file's values** replaces the values in the list and loads the rest. There is no undo for a load today, so the question says that the values here are lost.
- **Cancel**, or Esc, loads nothing: no entities and no observations.
- It is one answer for the whole list. To mix them, keep the values here and change single ones in the form afterwards.
- The same value in both places isn't a difference, so loading the same file twice asks nothing.
- **Uncertain evidence here and a plain value in the file, or the other way round, is a difference.** The list shows *uncertain* on that side, with its numbers in the tooltip. Two uncertain ones with the same numbers are the same.

**The file can't be used in part.** These lines are left out, and the rest is loaded:

- a value that isn't one of the node's states;
- an entity of the wrong type, such as a zone where a ship belongs;
- a node that the model doesn't have, or the wrong number of arguments. This is what another model's file gives;
- two values for the same entities inside the file. Neither is used, because the file doesn't say which is right;
- a value that the knowledge base refuses, because it keeps the word for itself, such as *Unknown* in PowerLoom. If *Use the file's values* was
  chosen, the value that was here stays. The form that adds an observation refuses such a value too.

**An entity that no line declares** is loaded and added, as today, and it is in the list too: *ST77 was added: no line declares it*. It is often a typing error.

**A file that can't be read,** for example because a bracket is missing: nothing is loaded and nothing changes. The message says where reading stopped: *KnowledgeBase_Situation1.plm couldn't be read: it stops making sense at line 41.*

The status line then says how many: *Knowledge base loaded: 16 entities, 35 observations. 1 wasn't loaded.* **Show** opens the list, with the
line of the file and the reason, such as *StarshipClass(ST1) = TUGBOAT: not one of its states*. A triplestore has no lines, so there it is the observation and the reason. The list has **Copy**. Its words are also what a screen reader announces.

**The file is read by itself first,** and compared with the model and with what is loaded, before anything goes into the knowledge base. Comparing afterwards isn't enough: by then PowerLoom has already dropped or accepted most
of these lines without a word. It drops the file's value of a true/false node, for example, when another one is here.

**Every way to load follows this:** a file, a plug-in's knowledge base and, later, the Assistant and the web. **A program that loads without a window** gets
the whole list back, also what the file contradicts inside itself, and has to say which values win; it never chooses in silence. This needs a new method, because `loadFindings(File)` only answers true or false. `HeadlessMebn` uses it too.

## Asking a question

![After: the query panel](../assets/design/mebn-editor-2/light/05-query.png#only-light)
![After: the query panel](../assets/design/mebn-editor-2/dark/05-query.png#only-dark)

**Ask…** (Ctrl/⌘ + Enter) opens one panel in the inspector's column. Pick a node and its arguments appear underneath; a
resident node that was selected on the canvas is already picked. There are no pages, *Next* or *Back*.

**Entity fields** are editable combos.

- The list holds the entities of the argument's type **and its subtypes**. Today it holds every entity of every type.
- **Typing a name that isn't in the knowledge base stays allowed**, as today, because it is a valid question about an entity
  nothing is known of. A line under the field says so: *ST9 is not in the knowledge base. The answer uses only the general model.*
- **Ordered types** (such as time steps) accept only the listed entities, as today, and the field isn't editable.

![After: the panel while the network is being built](../assets/design/mebn-editor-2/light/06-query-running.png#only-light)
![After: the panel while the network is being built](../assets/design/mebn-editor-2/dark/06-query-running.png#only-dark)

**While it runs** the work is off the interface thread, so the window stays usable, but **editing pauses**, because the engine reads the
live model and knowledge base. The panel shows the elapsed time; the engine reports no other progress.

| During a run | |
|---|---|
| **Stays available** | Looking around: selecting, zooming, the side tabs, *Map*, the last *Beliefs*. **Saving a `.ubf` model**, so a long query can't cost anyone their work |
| **Waits** | Saving a model that is stored in an ontology (PR-OWL 2). It would write into the ontology that the query is reading, so *Save* is refused with a message until the engine ends. Closing the window and choosing to save then leaves the window open |
| **Disabled** | The drawing tools, moving nodes, *Arrange*, *Delete*, *Undo*, *Redo*, *Cut*, *Paste*, every field in the inspector, *Ask…*, *Options…*, and everything in the knowledge base menu: *Load*, *Save* and *Clear evidence…*, *Choose another knowledge base…* |

- **Every disabled item says why** in its tooltip: *Available when the question ends*, because after *Stop waiting* no answer comes. A key or a command that has to wait says *You can change the model when the question ends.* in the status line. While the panel is closed, that line keeps **Show**, the way back to the question. For an ontology, the panel's last line is *You can look around. Saving
  and editing resume when the answer is ready.*
- **Plug-ins pause too.** `EditorContext` has an *editing paused* state that a plug-in's tab listens to.
- **Cancel** is shown only for an algorithm that says it can be cancelled; the default one will (piece 6b). After a click the panel says *Stopping…*,
  because the engine stops at its next check. Editing resumes when it has stopped.
- **Stop waiting** replaces *Cancel* for an algorithm that can't. It drops the result, but the engine is still reading the model, so **editing
  resumes when the engine ends**. Until then the panel says *The last question is still finishing. Editing resumes when it ends.*
- **One query at a time in the whole program,** not per window, because the knowledge base engine is shared. When another window holds it, *Ask*
  is disabled, with *StarTrek.ubf is answering a question.* under it.

![After: a question that can't be asked yet, because the user's own model has no entities of a type; the evidence files in its folder are listed](../assets/design/mebn-editor-2/light/07-query-problem.png#only-light)
![After: a question that can't be asked yet, because the user's own model has no entities of a type; the evidence files in its folder are listed](../assets/design/mebn-editor-2/dark/07-query-problem.png#only-dark)

| Case | What the user sees |
|---|---|
| No resident nodes | *This model has no resident nodes yet.* and **Add a resident** |
| A type has no entities | The type is named, and above *Ask* are the evidence files of this model and **Load evidence from a file…**. Typing a name is still possible, except for ordered types. |
| An example without observations | [The evidence that comes with it](#evidence-from-a-list), as cards. If every type has entities, *Ask* is on too: the answer then uses only the general model. |
| The build fails | The reason in words and the MFrag's name; **Show details** has the log. The panel and its choices stay. |
| A table has a problem | Which node's, and the link **Edit table**, which opens it under the canvas. The question stays, to ask again after the correction. |
| A table or the network is too large | The table, its size and the limit, and that fewer entities make it smaller. The engine's own message is in **Show details**. |
| No answer within 60 s | The time keeps counting, and a line says that the question can be stopped and another algorithm tried in *More › Options* |

## Conditions and states

![After: the condition of a context node being edited](../assets/design/mebn-editor-2/light/16-condition.png#only-light)
![After: the condition of a context node being edited](../assets/design/mebn-editor-2/dark/16-condition.png#only-dark)

**A context node** shows its condition in the inspector, with the operators, variables, nodes and entities that can be inserted. It
is checked like the table script. Skolem terms aren't offered: today's editor has a button for them, but it is always disabled.

The model gets a condition as soon as it has no problem. Until then it keeps the one before, and a line says so; the wrong part is
underlined. The states of the last node before the cursor are offered too, and
a click compares the node with one. The operators can also be typed as
`! & | -> <->`, or as `not and or implies iff forall exists`. A condition that stops fitting, because a node it names got another
argument, has a red **!** in the side bar, and so has its MFrag while it is closed. What was typed for a node and has a problem
is there again when the node is selected again, as long as the editor is open.

![After: the states of a resident node being edited](../assets/design/mebn-editor-2/light/15-states.png#only-light)
![After: the states of a resident node being edited](../assets/design/mebn-editor-2/dark/15-states.png#only-dark)

**States › Edit…** opens the states in the same column. *Values* says what kind of node it is: a list of states, true or false, or the
entities of a type. Each state opens to show **Globally exclusive**, with a line that says what it means. **Choose existing…**
picks states that other nodes already use. Removing a state that a table or an observation uses asks first. It names the table, and the observations are removed with the state.

### A number as a resident node

For [#4151](https://github.com/UnBBayes/unbbayes/issues/4151). MEBN 1.26.0 calculates with numbers and has them in the classic window ([#2595](https://github.com/UnBBayes/unbbayes/issues/2595), [guide](../user-guide/mebn-numbers.md)). This is
their place in the new editor. A number here is Core's [numeric node](numeric-nodes.md) with arguments, so the words, the fields and the rules are the same.

**Who and what for:** someone has a model of rooms, machines or patients in which something is measured. They say what range the number has and how it is distributed, type what the
sensors showed, and read an average and a range.

The pictures use the example `ServerRoom`: a room's cooling may be broken, and sensors show the room's temperature with a small error.

![After: Temperature of a machine, a resident node whose values are a number](../assets/design/mebn-editor-2/light/22-number.png#only-light)
![After: Temperature of a machine, a resident node whose values are a number](../assets/design/mebn-editor-2/dark/22-number.png#only-dark)

- **On the canvas and in the lists** a number has Core's curve sign. Its range stands where the states would be: `-50 to 150 °C`, `0 °C or more`, `100 °C or less`, or `any value, in °C`. Without a unit
  they end after the number.
- **The inspector** has *Values*, *Distribution* and *Accuracy* in the place of *States* and *Probability table*.

#### What values it has

![After: the values of Reading, with a highest value that is not a number](../assets/design/mebn-editor-2/light/23-number-values.png#only-light)
![After: the values of Reading, with a highest value that is not a number](../assets/design/mebn-editor-2/dark/23-number-values.png#only-dark)

- **Values › Edit…** has a fourth kind, **A number**, with *Lowest*, *Highest*, *Unit* and *Whole numbers only*.
- **A field counts when you leave it or press Enter.** Text that can't be used stays in its field with an outline and the reason below it, and the model keeps the value it had. A comma or a point
  can be the decimal sign, as in Core.
- **The unit is only a label.** Changing it changes no number and asks nothing.
- **A new number can answer a question at once.** It goes from 0 to 100 in 32 steps and is normal, with average 50 and standard deviation 20, cut at the two limits: `truncate(normal(50, 20), 0, 100)`. The language refuses a normal that
  can give a number outside the limits. As in Core, these starting numbers follow the limits until the user writes
  their own or a limit is empty.
- **Whole numbers can't be normal,** in Core too. While the node still has the starting numbers, ticking *Whole numbers only* makes them uniform. After that, the box is off while the user's own text has a normal, and the reason stands below it:
  *Its distribution uses a normal, which gives numbers with decimals.* Core doesn't have the first of these two rules yet. Without it, nobody could tick the box of a new number here before part 4.
- **A distribution that the user wrote stays when the limits change.** If it doesn't fit any more, it is marked in the tree and in *Check*, as any table with a problem.
- **A number without its type** comes from a model that was opened from the `.owl` file alone. The tree marks it. This page then says *This file doesn't have the limits and the unit of Reading.* The fields are empty, and **Use these**
  gives it what they say, empty limits included.

![After: the question before Temperature becomes a number](../assets/design/mebn-editor-2/light/24-number-question.png#only-light)
![After: the question before Temperature becomes a number](../assets/design/mebn-editor-2/dark/24-number-question.png#only-dark)

- **A node with states asks before it becomes a number,** and a number asks before it gets states again. The question names the states, the table and the observations that go away, and the tables and conditions that may
  use them. Lists show five names and *and 12 more*. A line without anything to say is left out. A node that nobody has filled in changes without a question.
- **New limits ask only if an observation is outside them:** *Change Reading?*, with *Reading has no value above 25 °C.* and the observations that go away.
- **The button that keeps things is the main one.** Enter and Esc press it.

#### Taking a number's change back

**Each change on this page is one step of Undo and Redo,** in *Edit* and as **Undo** in the status line: another kind of values, a limit, the unit, *Whole numbers only*, the steps, the ends of steps, the
distribution, and an observation that was added or removed.

- **One step brings everything back:** the values, the table with text that wasn't applied yet, and the observations that went away with the change.
- **Undo of an observation stays in the *Evidence* tab,** and goes to the node there, because the canvas doesn't show observations.
- **The steps of the whole editor,** and what has no Undo, are in [Undo](#undo).

#### Its distribution

- **Edit distribution** opens Core's lines in the place of the script, as in the first picture: *When*, *Shape*, *Average* and *Std. dev.*, with the curve beside them. *When* lists this MFrag's
  residents and inputs. A formula writes a node with its arguments, `Load(m)`, because an MFrag can have the same node for two different entities.
- **It is Core's own component,** not a copy. MEBN gives it the names with arguments and takes its text.
- **A parent that can occur many times**, such as the load of every machine in a room, needs one number made of them: `mean`, `sum`, `min`, `max` or `count`. The
  list for a formula offers these for such a parent, and *Check* explains it when one is missing.
- **When there is none of them,** such as a room without machines: `sum` and `count` are 0, but a `mean`, `min` or `max` of nothing has no answer. So a formula with one of these adds a line **When there is none**, with its own shape and numbers. Until it is
  filled in, *Check* says *Say what Temperature(r) is when there is no Machine*, and **Apply** is off. In LPD 2 it is a case of its own.
- **As text** shows the same in LPD 2. Text that the lines can't show stays text, with Core's sentence *The lines are off, because they can't show …*.

![After: the table of Alarm, whose chances change at 30 °C of the highest reading](../assets/design/mebn-editor-2/light/29-number-limits.png#only-light)
![After: the table of Alarm, whose chances change at 30 °C of the highest reading](../assets/design/mebn-editor-2/dark/29-number-limits.png#only-dark)

**A node with states that depends on a number** has *By limits* or *My own table*, which is the script.

- **For a parent that occurs many times,** two lists say which value counts: *the highest*, *the lowest*, *the average* or *the sum*, and of which node. Otherwise there is only the node.
- **The line *when there is no Sensor*** is there for the highest, the lowest and the average. Its chances start as those of the first line, so *Alarm* is off in a room without sensors.
- **A limit is compared exactly** for the highest and the lowest. The average and the sum use the value of each number that nobody observed, so they are close, not exact, and need larger tables.
- **`> 30` stays a text.** The lines say *from 30 °C up*, and a reading of exactly 30.0 °C would then give another answer. *The lines are off* says so. For whole numbers, `> 30` is *from 31 up* and opens as lines. The script of *Alarm* in the example has `> 30`; the picture
  shows it with `>= 30`.
- *By a curve* comes with Core's ([#4074](https://github.com/UnBBayes/unbbayes/issues/4074)). Until then it is written as text.

#### How closely it is calculated

![After: the accuracy of Reading, with an end of its own and one that Alarm needs](../assets/design/mebn-editor-2/light/25-number-accuracy.png#only-light)
![After: the accuracy of Reading, with an end of its own and one that Alarm needs](../assets/design/mebn-editor-2/dark/25-number-accuracy.png#only-dark)

- **Accuracy › Change…** opens this page: *Steps*, from 1 to 1,000, and the values at which a step always ends. An end that a table of any MFrag compares with is listed too, with the name of that node, and can't be removed here.
- **How many steps are good:** 32 is the usual number, and the page says so beside the field while it has that number. Nobody has to guess when more are needed: the answer says it, with a button that [adds them](#the-answer).
- **There is no size of a table here.** The steps are chosen for each question, because they depend on the entities, and the page says so.
- **A number that is given in shares,** `bins { … }`, has the steps of its shares. *Steps* is off then and says why, in Core's words.

#### What was measured

![After: a third reading is typed, with the unit beside the field](../assets/design/mebn-editor-2/light/26-number-observation.png#only-light)
![After: a third reading is typed, with the unit beside the field](../assets/design/mebn-editor-2/dark/26-number-observation.png#only-dark)

- **Value is a field,** with the unit beside it and the limits below it. Enter adds the observation. The list shows it with its unit: *S1 = 28.4 °C*.
- **A value that can't be is refused beside the field,** and what was typed stays: *Type a number.* · *Type a whole number.* · *Reading has no value above 150 °C.*
- **There is no *Uncertain evidence…* for a number.** When that option is on, a line says what to do instead: *For a reading that can be wrong, make a node for it, as Reading is for Temperature.* The example in it is the model's own
  only if there is one; otherwise the line ends after *make a node for it*. On the node that is such a reading already there is no line.
- **For a node with states, the form warns** before *Add*, when the model has a number: *With this, a question whose network has a number can't be answered.* **Add** stays on, because whether a number is in the network depends on the question. The question
  says it again [if it stops](#when-it-doesnt-fit).
- **A file with a number outside the limits** loads without that line, which is in [the list](#when-a-file-doesnt-fit) with its reason. A clash shows both values with their unit.
- **A range,** such as *from 28 to 30 °C*, comes with [#4150](https://github.com/UnBBayes/unbbayes/issues/4150). Its place is here: Core's *It is* and *From … to* in the place of the one field.

#### The answer

![After: what three readings say about the temperature of room R1](../assets/design/mebn-editor-2/light/27-number-answer.png#only-light)
![After: what three readings say about the temperature of room R1](../assets/design/mebn-editor-2/dark/27-number-answer.png#only-dark)

- **The asked number is Core's panel:** the curve, *The average is 28.0 °C. In 9 of 10 cases it is between 26 and 30 °C.*, and *Chance of … °C or more*. **Copy** takes the average, the range and the reason of ≈ too.
- **≈ is on every answer that is close, not exact,** on the card, in the list and before the state's probability. The panel says why, once, and **Accuracy…** opens the page of the number that the reason names.
- **An observed number shows its value** and Core's green tick, without a curve and without ✕. The network was built from it, so changing it means changing the evidence and asking again, as for every observation from the knowledge base.
- **Arcs are those of the model.** The engine takes away the arc from an observed number to its child, because the value is already in the child's table, and it adds nodes that only compare. Beliefs draws the arc and hides
  these nodes. *Depends on* lists the number, and the counts are those of what is drawn.
- **A number can't be observed in the answer's network,** because its steps were chosen without that value. So *What do you know about it?* has **Add an observation…**, which opens the form above with the node and its entities filled in. After *Add*, the status line offers
  **Ask again**. Nodes with states are observed with a click, as before.
- **When most of the answer is in one step,** the panel says so above the average, in Core's words: *! This can be far off. Most of the answer is in one step, 29.5 to 31 °C. With more steps it gets closer.* *Undo brings the 64 back.* **Use 128 steps and ask** doubles
  the steps of that number in the model and asks again with what was added here. It is a step of Undo. With 1,000 steps there is only the sentence.
  When Core adds steps by itself, on the copy that it calculates with ([#3439](https://github.com/UnBBayes/unbbayes/issues/3439)), the line and the button are there only where that wasn't enough. The steps it adds belong to one answer and never go into the model.
- **The cards have no coloured dot.** In Core's networks it says the kind of a node. Here every node is of one kind, so it would only look like a warning. This holds for every answer in [Beliefs](#beliefs).
- **No small window for a number.** The panel has *Chance of … or more* and nothing to observe with, which is what [#4201](https://github.com/UnBBayes/unbbayes/issues/4201) asks for. So part 3 closes that issue for the new editor. What it needs from Core is the panel itself, public and without its fields to observe, in the
  place of a public way to open the window.
- **Save network…** warns, as 1.26.0 does, that the file is right only with all its observed numbers entered ([#4212](https://github.com/UnBBayes/unbbayes/issues/4212)).

![After: the same answer in Portuguese](../assets/design/mebn-editor-2/light-pt/27-number-answer.png#only-light)
![After: the same answer in Portuguese](../assets/design/mebn-editor-2/dark-pt/27-number-answer.png#only-dark)

#### When it doesn't fit

![After: a question whose table is too large, with a number of steps that fits](../assets/design/mebn-editor-2/light/28-number-too-large.png#only-light)
![After: a question whose table is too large, with a number of steps that fits](../assets/design/mebn-editor-2/dark/28-number-too-large.png#only-dark)

The question stops before it calculates, as for [any table that is too large](#asking-a-question). For numbers, the panel also names those that nobody observed, and what helps.

- **Use 16 steps and ask** is there only if the engine says that this many are enough. It changes *Steps* of that number in the model, as one step of Undo, and asks again at once. The text above it says both, with the number of steps that it has now. It takes the place of **Ask**, which would only stop at the same table; another node or another entity brings **Ask** back.
- **Add an observation…** is always there, because an observation makes the table smaller and the answer no less close. It opens the form with the first of these numbers filled in.
- **When the numbers belong to several nodes,** such as *Temperature* and *Reading*, the engine suggests no number of steps, so there is no button. The panel says to observe some of them. Core plans a button for all nodes involved ([#4051](https://github.com/UnBBayes/unbbayes/issues/4051)); the same for a question is [#4356](https://github.com/UnBBayes/unbbayes/issues/4356).
- **An algorithm that doesn't know numbers** says so here, with a link to *Options*.
- **Uncertain evidence on any node stops the question** when its network has a number, also for a node with states. The panel says *The evidence of Cooling(R1) is uncertain, and that isn't possible in a network with a number.* and *What helps: a node for the reading, with a
  table that says how often it is wrong.* **Show the evidence** opens it in the *Evidence* tab, where it can be removed.

#### What was in the classic window

| MEBN 1.26.0 | 2.0 |
|---|---|
| The button *A number* in the page of the states | **Values › Edit…**, *A number* |
| *Real* or *Int*, limits, unit | *Whole numbers only*, *Lowest*, *Highest*, *Unit* |
| *Calculation steps* | **Accuracy › Change…** |
| Ends of steps, only from a file or a program | *A step always ends at* |
| *Make it a number* · *Change* · *Give it states*, with a question that says *This can't be undone.* | The same questions, and Undo |
| The table, only as a script | **Edit distribution**, *By limits*, or **As text** |
| After *Make it a number*, the old table stays and has to be written again | The new number has the starting distribution and can answer at once |
| *Value:* in the form for a finding | *Value*, with the unit and the limits |
| Average, 9 of 10 cases and ≈ in the list; the reason in the status line | The panel, the cards and the list |
| The probability of the evidence in the status line, except when a number was observed | [**More › Show log**](#beliefs), with the reason when there is none |
| *any other value* under an observed number | Dropped: the value alone says it |
| The message after a double-click on a number, *add a finding to the model and ask again* | **Add an observation…** |
| The warnings about one wide step and about a table that is too large | The same, with a button that helps |
| Uncertain evidence on any node of a network with a number: the question stops | The same, with **Show the evidence**, and a line in the form before that |
| A number without a type: the question stops | It is marked before that, with a page to give it one |
| *Save generated SSBN* with its warning | **Save network…**, with the same one |
| PR-OWL 2 refuses to save, and names the nodes | The same |

**Not possible in the engine, so not here:** a number in a condition; a number that its parents fix; a decision or a utility that depends on a number. *Check* says so where it is typed.

#### In which order

Each part is a pull request with its own design review. **1 to 3 are what #4151 asks for.** 4 and 5 can follow in a later 2.x, because until then *Edit distribution* and *Edit table* open the script.

1. The step of Undo; *Values* and *Accuracy*; the questions; the number without a type.
2. The observation, and what a file does.
3. The answer: panel, cards, list, arcs, *Add an observation…*, *Use 16 steps and ask* and *Use 128 steps and ask*. It needs Core's panel in public, without its fields to observe.
4. Core's lines for the distribution.
5. *By limits*, also over several numbers.

## Beliefs

![After: the answer and its parents](../assets/design/mebn-editor-2/light/08-results.png#only-light)
![After: the answer and its parents](../assets/design/mebn-editor-2/dark/08-results.png#only-dark)

**The layout is Core's own *Beliefs*,** so that a Bayesian network and an MEBN answer read the same way: evidence and nodes on the left, the network in the middle, one node's details
on the right.

- **The answer comes first.** The asked node is selected, so the panel on the right shows it: each state in the node's own order, the largest in bold. **Copy** puts it on the clipboard
  as text. Selecting another node shows that one; **Ask again…** opens the question with the same node and entities.
- **The network opens on the answer and its parents**, *9 of 41 nodes* here. **Show** offers *The answer and its parents*,
  *Everything the answer depends on* and *All nodes*. The choice is remembered.
- **Evidence** is the same list as in Core's *Beliefs*: every observation the network was built with, *18 from the knowledge base* here, with ✓ and its value.
- **Trying a "what if":** a click on a state observes it, and a second click takes it back, as in Core. What the user adds is listed first, under *Added here*, each with
  **✕**, and **Clear what I added** takes back all of it. The panel then shows what the additions changed, in Core's words, with a mark on each bar where it was before.
  In the picture of the Core 5.0 window, *HarmPotential(ST3, T0) = false* lowers *Un* from 74.6% to 71.0%.
  Nothing added here goes into the knowledge base. **Observations from the knowledge base have no ✕:** the network was built from them, so changing one means asking again. Their
  tooltip says so.
- **Nodes** lists all of them, each with its most likely state and that state's probability. Choosing one centres it, and brings it in if it was hidden.
- **Warnings from the build,** today's orange button, are a line above the network, *3 warnings while building this network*, with **Show**. Without warnings there is no line.
- Names read `HarmPotential(ST3, T0)`, with each entity spelled as the user entered it. Files, the API and the MCP server keep `HarmPotential__ST3_T0`.
- **Bars show size, not good or bad.** Every bar is the neutral `outline()` colour, and only the most likely state has the accent. Today's
  green for a high probability made *Un*, unacceptable danger, look like good news. This changes Core's card, so it
  belongs to Core 5.0's design too.
- **The `absurd` state** is hidden only when its probability is exactly zero. Anything above zero shows in that card, in the warning colour, because it means that the model
  partly contradicts its evidence. Here `OperatorSpecies(ST3)` has a 0.007% chance of being absurd, which the card shows as *<0.1%*. No other state is ever hidden.
- **Numbers never round to certainty.** One decimal, as in Core: *0.0%* and *100.0%* only for exactly 0 and 1; *<0.1%* and *>99.9%* for what is close to them. A percentage outside a card
  always names its state.
- The cards are Core's belief cards, without the dot for the kind of a node, because here all are of one kind. An observation updates them at once.
- **The probability of the evidence** isn't in the status line any more. With 18 observations it is a very small number that says little by itself, and the panel says what an observation changed. In *Beliefs*, **More › Show log** has it after each question and after each
  observation that is added or taken back: *The probability of the evidence is 0.042%.* · *A probabilidade das evidências é 0,042%.* When a number was observed there is none, as in the classic window, and the log says why, in Core's words:
  *There is no probability here, because one exact value of Reading(S1) has none.* When every observed number is a whole number, the log has no line about the probability.
- Going back to *Model* keeps the result. When the model or the evidence changes, the status line says *The model has changed
  since this answer.*, with **Ask again**.

## Map

![After: the map of the eight StarTrek MFrags](../assets/design/mebn-editor-2/light/09-map.png#only-light)
![After: the map of the eight StarTrek MFrags](../assets/design/mebn-editor-2/dark/09-map.png#only-dark)

The whole MTheory with one card per MFrag. An arrow goes from the MFrag that defines a node to one that uses it as an input;
several nodes between the same two MFrags share one arrow, and its tooltip names them. A card lists the MFrag's resident nodes. **Show** adds its **inputs**, its
**conditions**, or the **links from conditions**; MFrags that only feed conditions sit apart. **Hide** and **Show** on one MFrag are in its context menu and in the tree's. An MFrag that uses its own node from an earlier time step has a small loop
mark. Double-click opens the MFrag. Positions are laid out on opening, in the direction of the arrows, and aren't saved.

### The full MTheory

For [#4745](https://github.com/UnBBayes/unbbayes/issues/4745). Papers and talks show an MTheory with all its nodes in one drawing. **Cards · Full MTheory** in the Map's bar brings that drawing back; the cards stay the first choice.

![After: the full MTheory of StarTrek](../assets/design/mebn-editor-2/light/34-full-mtheory.png#only-light)
![After: the full MTheory of StarTrek](../assets/design/mebn-editor-2/dark/34-full-mtheory.png#only-dark)

- **Each MFrag is a frame** with its name and all its nodes and arcs, in the shapes, colours and words of *Model*. Inside it, the nodes have the places they have in *Model*. If an arc runs behind a node there, **Arrange** in *Model* corrects both. In StarTrek, five do: two in *SensorReport_MFrag*, two in *Zone_MFrag* and one in *Starship_MFrag*. Piece 8b corrects the places in that file, and paints pictures 34 to 36 and its small picture again.
- **No arrows between frames.** Every input says which MFrag it comes from, and the lines would cross the nodes of others. The cards show them.
- **It opens with all of it in the window,** however small that is. **−**, **+** and **Fit** are in the corner, as for the cards.
- **It is for looking, not for editing.** A click selects the MFrag, as on a card. Double-click opens it in *Model*, with the node under the pointer selected. **Hide** and **Show** work as for the cards; the status line then says *6 of 8 MFrags*. For a picture of a part there is a [shorter way](#a-figure-that-is-easy-to-read).
- The choice stays until the window closes.

**Where the frames are.** One after the other, each frame goes as far up and then as far left as it fits, with 28 px between two. So no frame covers another. This is tried in four orders (the highest first, the widest, the largest, and the model's own) and in many widths. The one with the largest letters in
the shape that is wanted stays.

**The places are the same in English and Portuguese.** For this drawing, a node is as wide as its words need in the wider of the two languages. Letters of another system's font change the size a little: up to 8% wider or narrower, they changed the names in the tall shape by 6% at most, in all seven examples.

- **Arrange** has two shapes: *Wide, for a screen or a slide* (4:3) and *Tall, for a page* (16.5 × 21 cm, an A4 or Letter page with room for a caption). It opens wide.
- **A frame can be moved** by its name or any free place in it. If it lands on another, it goes to the nearest free place. **⌥ with an arrow** (Alt on Windows and Linux) moves the selected frame by 10 px, or past a frame in its way to the next free place.
- **Places are saved with a `.ubf` model** once a frame was moved or *Arrange* was used, never by looking. Both can be undone. The line is `MapPosition=120.0,40.0` in the MFrag's part of the file. Older versions ignore it, and drop it when they save (tried with two of 2026, 1.20.20 and 1.24.0). A model in an ontology has no
  place for it, so its frames are arranged each time.
- **When a frame with a saved place grows,** with a new node or a tick in *Show*, those in its way move right or down by as little as it takes, as [nodes do](#where-nodes-go). After a tick this is only for looking: without the tick they are back, and *Save* writes the places that the person chose.
- **An MFrag that is new after places were saved** goes to the first free place by the same rule. The others stay where they are.

**What it shows.** **Show** has two check boxes here, both ticked at first. The menu stays open while they are clicked, so that the drawing shows at once what each one does.

![After: the menu Show as it opens, with both boxes ticked](../assets/design/mebn-editor-2/light/38-full-show.png#only-light)
![After: the menu Show as it opens, with both boxes ticked](../assets/design/mebn-editor-2/dark/38-full-show.png#only-dark)

With both boxes empty, and in the tall shape:

![After: the full MTheory, tall, without the variables and the states](../assets/design/mebn-editor-2/light/35-full-small.png#only-light)
![After: the full MTheory, tall, without the variables and the states](../assets/design/mebn-editor-2/dark/35-full-small.png#only-dark)

- **Variables.** When off, a line under the MFrag's name says the same: *s, st: Starship · t: TimeStep*.
- **States.** When off, a resident node has only its name. An input always keeps the MFrag that it comes from.

### A picture for a paper

![The picture that is saved for StarTrek, tall](../assets/design/mebn-editor-2/light/36-star-trek-full.png)

**Save as picture…** saves the whole MTheory, whatever part is on the screen: light and on white in the dark theme too, without the dots and without a selection. This holds for the cards as well.

**An empty margin is on all four sides,** as Rommel asked, so that no frame or card touches the edge: 20 px at 100%, as much as between a frame's line and its nodes. It grows and shrinks with the drawing; for Star Trek it is 2.6 mm on a page. PNG, PDF and the printed page have the same one, for the full MTheory, a part of it, the cards and the open MFrag. **It counts in the size of the picture,** and so in the points that the status line gives. On the screen nothing changes.

- **PNG** has at least 300 dots per inch at the width of a page, never less than twice the size at 100%, and says so in the file, so that a word processor gives it the right width. **It has 40 million pixels at most,** about 160 MB while it is made, whatever the size of the model. Beyond that it gets fewer dots per inch, and the PDF is the sharp one.
- **PDF** is the second kind of file, for the full MTheory. It stays sharp at any size. It needs no new library: the drawing has only shapes and words, and a small class writes them as paths. `PdfPicture.java`, beside the mockups, does it in about 450 lines and is a start for the real one.
  The letters are paths too, so the text can't be searched or copied. The class knows no clips, pictures or transparency. If a node ever needs one, saving fails with a sentence and writes no file, never a drawing with a part missing: *The PDF could not be saved: it can't show {0}. Save a PNG picture instead.*

**More › Print…** prints the same drawing as the picture: the whole MTheory with the boxes and places that are on the screen, light and on white, on one page. The page is upright or on its side, whichever gives the larger names, and the preview shows it. With *Cards* it prints the cards, and in *Model* the open MFrag. In *Beliefs* it prints the network, as built; the other two views come with 8b, and until then the command is grey there.

**How large the names are in print** is in the status line, before anyone saves: *On a printed page, the names are 3.9 points high. From 6 on, they are easy to read. Show and Arrange can make them larger.* The last sentence comes below 6 points. *Show* always has something that helps: the two boxes, and *Only the selected MFrags*. With one MFrag on the screen the sentence is left out.

| Example | MFrags | Wide | Tall | Tall, without variables and states | Two pictures, tall, with everything |
|---|---|---|---|---|---|
| Drones for hospitals | 3 | 7.4 | 9.0 | 12.7 | not needed |
| Server room | 4 | 7.0 | 7.1 | 10.1 | not needed |
| Vehicle identification | 6 | 4.5 | 6.1 | 7.4 | not needed |
| Vehicle identification, with images | 6 | 4.1 | 5.0 | 5.8 | 6.9 |
| Star Trek | 8 | 3.9 | 4.8 | 5.6 | **6.4 and 6.5** |
| Conference in Lahore | 8 | 3.3 | 4.5 | 4.9 | 6.0 |
| Hepar II | 22 | 3.2 | 4.1 | 4.6 | 6.0 |

The numbers are points at the width of a page, 16.5 cm, with the margin counted. The wide shape is made for a screen or a slide, so on a page it is always the smaller one. **From about 6 points on, a name is easy to read in print. A model of up to about 6 MFrags fits one page at that size. For a larger one, use two pictures.** In the last column, Star Trek is split by subject, as below. The other numbers are for the smaller picture of the best split that a search found, so a split by subject can give a little less. Lahore and Hepar II are just at 6; three pictures give them 6.5 and 6.9. On a slide everything is about one and a half times as large.

![The picture that is saved for Hepar II, the largest example, with 22 MFrags](../assets/design/mebn-editor-2/light/37-hepar-full.png)

#### A figure that is easy to read

Star Trek has 8 MFrags. In one picture the names are 4.8 points high. In two they are 6.4 and 6.5, with every variable and every state:

| The ships and their zones: 6.4 points | The reports and the danger: 6.5 points |
|---|---|
| ![Star Trek, first picture: Starship, Zone, StarshipExistence and StarshipData](../assets/design/mebn-editor-2/light/40-part-ships.png) | ![Star Trek, second picture: SensorReport, SRData, DangerToSelf and DangerToOthers](../assets/design/mebn-editor-2/light/41-part-reports.png) |

1. **Select the MFrags** for the first picture: ⌘-click (Ctrl on Windows and Linux) each frame, or drag a rectangle that begins on free ground. With the keyboard, Space adds the frame that has the focus or takes it out.
2. ***Show* › Only the selected MFrags**, also in the context menu. The others go, and the ones that stay are arranged at once in the tall shape. The status line has the new size, and in the tree the others have a crossed-out eye, as after *Hide*. Its tooltip and its name for a screen reader are *Hidden in the Map*.
3. **Save as picture…**
4. ***Show* › Show all MFrags** brings the whole drawing back, with every frame where it was. Then the same for the second picture.

![After: four of the eight MFrags, arranged for a page](../assets/design/mebn-editor-2/light/39-full-part.png#only-light)
![After: four of the eight MFrags, arranged for a page](../assets/design/mebn-editor-2/dark/39-full-part.png#only-dark)

- **A part never changes the model.** Frames can be moved in it, and *Arrange* works, but only the places of the whole drawing are saved.
- **Nothing is lost between two pictures.** Every input says which MFrag it comes from, also when that one is in the other picture.
- *Only the selected MFrags* is grey while none is selected, and *Show all MFrags* while all of them show.
- **Other ways to larger names,** alone or together with this one: the two boxes of *Show*, the tall shape, moving frames closer by hand, and a page on its side.

**Keyboard and screen reader:** the arrow keys go from frame to frame, ⌥ with an arrow moves one, Enter opens it in *Model*, and the menu key has *Hide*. A frame is read as *Starship_MFrag, 5 residents, 3 inputs, 3 context nodes, 4 variables*.

## Undo

**The job:** *I deleted or changed something and want it back, without closing the model.* Today only *Arrange*, a frame moved in the map and the
changes of [a number](#a-number-as-a-resident-node) can be undone. Any other change empties the list, so one new node takes away the steps before it.
From 2.0 on, adding, renaming and deleting are steps too ([#4820](https://github.com/UnBBayes/unbbayes/issues/4820)).

**After Delete,** *Edit* names the step, and the status line offers it:

![After: CloakMode was deleted; Edit is open with Undo deletion of CloakMode, and the status line offers Undo](../assets/design/mebn-editor-2/light/43-undo-menu.png#only-light)
![After: CloakMode was deleted; Edit is open with Undo deletion of CloakMode, and the status line offers Undo](../assets/design/mebn-editor-2/dark/43-undo-menu.png#only-dark)

**After Undo,** the node is back with its arcs, its table and its observations. It is selected, and the status line says what was undone:

![After: CloakMode is back in its MFrag and selected](../assets/design/mebn-editor-2/light/44-undone.png#only-light)
![After: CloakMode is back in its MFrag and selected](../assets/design/mebn-editor-2/dark/44-undone.png#only-dark)

### The steps and their names

*Edit* writes the name after *Undo* or *Redo* (*Desfazer*, *Refazer*), so each is a noun in lower case. {0} is the name alone, without arguments.

| What the user did | One step | Name | In Portuguese |
|---|---|---|---|
| Moved nodes by hand | One drag, of one node or several, with the nodes that the editor pushed apart after it ([#4917](https://github.com/UnBBayes/unbbayes/issues/4917)) | move of {0} · move of {0} nodes | movimento de {0} · movimento de {0} nós |
| Aligned or spaced nodes | One command | alignment of {0} nodes · spacing of {0} nodes | alinhamento de {0} nós · espaçamento de {0} nós |
| *Arrange*, or moved a frame in the map | One press, one drag | Arrange · Move frame, as today | Organizar · Mover quadro |
| Renamed a node, a variable, an MFrag or the model | The name, with every table, formula and input node that follows it, and the text of an open table | rename of {0} to {1} | mudança de nome de {0} para {1} |
| Wrote a description | One visit to the field, not each letter | description of {0} | descrição de {0} |
| Gave a colour, or took it away | One choice | colour of {0} · colour of {0} nodes | cor de {0} · cor de {0} nós |
| Changed a number's values, unit, steps or distribution | As [today](#taking-a-numbers-change-back) | values of {0}, … | valores de {0}, … |
| Added or removed an observation, of a number or of a node with states | One press of *Add* or *Remove* | observation of {0} | observação de {0} |
| Added, removed or ordered states, set *Globally exclusive*, or changed the kind of values | One change in *States* | values of {0} | valores de {0} |
| *Apply* in a table | One press | table of {0} | tabela de {0} |
| Added a node or an MFrag | One click with the tool. Giving it a name is the next step | new node {0} · new input node · new context node · new MFrag {0} | novo nó {0} · novo nó de entrada · novo nó de contexto · nova MFrag {0} |
| Drew an arc | One arc | arc {0} → {1} | arco {0} → {1} |
| Deleted | One press of *Delete*, whatever was selected, with all that went away or changed with it | deletion of {0} · deletion of {0} elements · deletion of arc {0} → {1} | exclusão de {0} · exclusão de {0} elementos · exclusão do arco {0} → {1} |
| *Cut* and *Paste* | One each. *Paste* takes along a variable that it had to add | cut of {0} · cut of {0} nodes · paste of {0} · paste of {0} nodes | recorte de {0} · recorte de {0} nós · colagem de {0} · colagem de {0} nós |
| Changed a condition, or what an input node stands for | One change | condition in {0} · input node {0} | condição em {0} · nó de entrada {0} |
| Changed arguments, aliases or a variable's type | One change | arguments of {0} · aliases of {0} · type of {0} | argumentos de {0} · apelidos de {0} · tipo de {0} |

- **A long name is cut** with … so that the menu's line has at most 40 letters after *Undo*. The status line has the whole name.
- **"Spacing", not "distribution":** in this program a distribution is always one of probabilities.
- **While typing** in a field or a table, ⌘Z or Ctrl+Z takes back the typing, as in every text field. Outside it, the same keys take back the last step.
- **Not a step, and the list stays:** *Copy*, selecting, zooming, showing another MFrag, the nodes that move apart when an MFrag opens, asking a question, and saving.
  After *Save* the steps are still there. Back at the saved state, the model counts as saved.
- **Nothing changed, no step:** a drag back to the same place, or a name typed again as it was.

### What Undo and Redo do on screen

- **They show what changed.** The editor opens the MFrag, selects what came back or changed, and scrolls to it. After Undo of something new, nothing is selected and the canvas has the focus.
- **Places know their MFrag.** Today showing another MFrag forgets the places before *Arrange*. From now on Undo goes back to that MFrag.
- **Arrange, then a drag:** the first Undo takes back the drag, the second one *Arrange*.
- **From *Beliefs*** Undo goes to *Model*, or to *Evidence* for an observation. The beliefs are marked as out of date, as after any change.
- **It comes back as it was:** its place, colour, description, arguments, states, table (with text that wasn't applied yet), arcs in both directions, observations, its place in the lists,
  and every formula, table and input node that used it. No copy with another name.
- **The status line** says *Undone: deletion of CloakMode.* After Redo it says again what the step said, *Deleted CloakMode(st).*, as today, with **Undo** beside it. A step offers **Undo** there until the next change. After an Undo the line offers nothing: *Redo* is in *Edit*. It is read aloud, like every result.
- **During a question** *Undo* and *Redo* wait, like the other changes ([Asking a question](#asking-a-question)).

### The question before deleting

**It comes when it comes today:** when a table, a distribution or observations are lost, or when something else in the model uses what is deleted. A node without any of that goes at once, and so does an arc, because tables keep their text. *Cut* asks in the same way.
The question stays although Undo exists, because the loss can be in an MFrag that isn't on screen. Only its end changes:

![After: the question before CloakMode is deleted, which ends with Undo brings everything back](../assets/design/mebn-editor-2/light/42-delete-question.png#only-light)
![After: the question before CloakMode is deleted, which ends with Undo brings everything back](../assets/design/mebn-editor-2/dark/42-delete-question.png#only-dark)

| Question | Its last line today | Its last line with Undo |
|---|---|---|
| *Delete {0}?* · *Delete {0} elements?* | *This can't be undone.* | *Undo brings everything back.* |
| The same, when other nodes lose an argument or are left empty | *The model can still be saved, but these nodes will say something else. Delete anyway?* | *Undo brings everything back.* The title has already asked, so it isn't asked twice |
| The same, when a condition's formula names it | *These formulas will be incomplete, and the model may not be saved until you change or delete them. Delete anyway?* | *These formulas will be incomplete, and the model may not be saved until you change or delete them. Undo brings everything back.* The warning about saving stays, because it holds until the user does one or the other |
| *Delete {0} and all its nodes?* (an MFrag) | *This can't be undone.* | Then *You lose:* with at most five lines, the tables and nodes elsewhere that use its nodes, and *Undo brings everything back.* |
| Arguments, states and types, where they ask | *This can't be undone.* | *Undo brings everything back.* |
| A [plug-in's node](#plug-ins) is among them, *Identity node* too | *This can't be undone.* | Always asks, and says *This can't be undone, because {0} is a plug-in's node.* |
| *Delete {0} and what goes with it: {1}?* (an entity) | *This can't be undone.* | The same until 2.1 |

- The buttons stay **Delete** and **Cancel**. Cancel is the main one and has the focus; Esc presses it, and the focus goes back to where it was.
- **The last line changes only together with the step.** A part that isn't built yet keeps *This can't be undone.*, and no build promises an Undo that doesn't exist.

In Portuguese:

![After: the question and the menu in Portuguese](../assets/design/mebn-editor-2/light-pt/42-delete-question.png#only-light)
![After: the question and the menu in Portuguese](../assets/design/mebn-editor-2/dark-pt/42-delete-question.png#only-dark)

![After: Edit in Portuguese, after CloakMode was deleted](../assets/design/mebn-editor-2/light-pt/43-undo-menu.png#only-light)
![After: Edit in Portuguese, after CloakMode was deleted](../assets/design/mebn-editor-2/dark-pt/43-undo-menu.png#only-dark)

### What stays without Undo

| What | Why | What the user sees |
|---|---|---|
| Loading, replacing or clearing evidence; another knowledge base | The knowledge base itself changes, and it can be a program outside UnBBayes | The question of today where something is lost |
| What a plug-in changes, and its nodes | The editor can't know everything a plug-in keeps | For a node, the question above |
| Links to an ontology (PR-OWL 2) | They live in the ontology | A node that has such a link comes back with it. If it can't, the question says *This can't be undone.* |
| Entities, their types and order, and their instances | In MEBN 2.1 (#4920) | The question of today |

- **These actions empty the list,** because the steps before them may no longer fit. If there were any, the status line adds *Earlier changes can't be undone any more.* after its own message.
- An action that isn't a step yet does the same. The release notes list what has no Undo.

### Parts, in order

| Part | Steps | Release |
|---|---|---|
| 1 | Nodes moved by hand, aligned and spaced; the places know their MFrag | 2.0 |
| 2 | Names, descriptions, colours; states, *Apply* in a table and the observations of a node with states, which the step for a number can hold already | 2.0 |
| 3 | Nothing on screen: a node that is kept and put back with all its links | 2.0 |
| 4 | Adding and deleting nodes and arcs, *Cut* and *Paste* | 2.0 |
| 5 | Adding and deleting an MFrag | 2.0 |
| 6 | Entities and instances ([#4920](https://github.com/UnBBayes/unbbayes/issues/4920)) | 2.1 |
| 7 | Conditions, and what an input node stands for: the next thing a user does after adding such a node | 2.0, proposed |
| 8 | Arguments, aliases and a variable's type | 2.0 if it is ready, else 2.1. Until then they empty the list, and the status line says so |

The numbers are those of #4820; 7 and 8 are new. None of them holds the first release candidate. Each part changes the last line of its own questions.

## Options

![After: the MEBN options, SSBN algorithm tab](../assets/design/mebn-editor-2/light/10-options.png#only-light)
![After: the MEBN options, SSBN algorithm tab](../assets/design/mebn-editor-2/dark/10-options.png#only-dark)

The algorithms are a vertical list in a fixed order (default first, then by name), with one line each. Each plug-in gives its
name, its line and labelled settings; one without a line shows only its name. The buttons are **OK** and **Cancel**. After a refused *OK*, nothing has changed, and *Cancel* leaves everything as it was. One case differs: a plug-in's
knowledge base that accepted its new settings keeps them when something after it is refused. The window is at least 460 px wide, so that no check box is cut. The
tabs stay *Knowledge base*, *SSBN algorithm* and *Miscellaneous*.

## A new model

For [#4747](https://github.com/UnBBayes/unbbayes/issues/4747). **A new model starts on a page in the style of Core's [start page](core-5.md#start-page):** what an MFrag is, a file to open, what to read, and six models to try. **It has a tab of its own, *New MTheory*, and stays there, as *Start* does.**

![After: the page of a new model](../assets/design/mebn-editor-2/light/11-new.png#only-light)
![After: the page of a new model](../assets/design/mebn-editor-2/dark/11-new.png#only-dark)

- **It never changes by itself.** An MFrag added here, an example and a file each open in a tab of their own beside it, so the page is still there to go back to.
- **How it opens:** with MEBN's entry in *New*, in the tool bar or the *File* menu, and in *Other kinds of model…* on the start page. If the page is open already, the same entry goes to its tab. There is never a second one.
- **It can be closed,** with the × on its tab, as a model's tab can. *Start* has no ×, because everybody comes back to it. This page is only for people who build MTheories. Closing asks nothing and closes no model, and **the entry in *New* brings it back.**
- **It isn't a model.** *Save*, *Undo* and *Redo* are grey, and it has no header, side bar or *Ask…*. So nobody is asked to save an empty model that they never wanted.
- **Add an MFrag** is first and has the accent outline, with one sentence that says what an MFrag is. It makes a new model with its first MFrag and opens it. Enter on it is enough: it has the focus when the page opens.
- **Open a file…** is *File › Open…*. A file can also be dropped on the page.

![After: Star Trek, opened from the page, in a tab beside it](../assets/design/mebn-editor-2/light/32-example-question.png#only-light)
![After: Star Trek, opened from the page, in a tab beside it](../assets/design/mebn-editor-2/dark/32-example-question.png#only-dark)

**Try an example** has six cards of MEBN's own [`examples.json`](#evidence-from-a-list), in its order: Star Trek, Server room, Vehicle identification, the same with images, Conference in Lahore, Drones for hospitals. **All examples…** opens Core's list,
which has Hepar II and those of other plug-ins too.

- **A card** is one button with a small picture, the name, *8 MFrags* and the example's question, as on the start page.
- **A click opens the example** with [its question to try](#a-question-to-try) and its evidence.
- **An example that can't be opened** gives the message that *File › Open* gives, and the page stays.

**The small picture** is the MTheory itself: every MFrag as a frame, and in it the nodes in their shapes and colours, where the file puts them, with their arcs. It has no words. What it shows stands in `examples.json`, so no model is read for the page and it opens as fast as today:

```json
"size": {"en": "8 MFrags", "pt": "8 MFrags"},
"picture": {
  "frames": [[0, 0, 520, 330], [548, 0, 500, 312]],
  "nodes": [[96, 40, "v"], [258, 262, "r"]],
  "arcs": [[0, 1]]
}
```

- `frames` is new and may be left out. The new kinds are `r` resident, `i` input, `x` context and `v` variable. A Core that doesn't know them shows the card without a picture, as today.
- The nodes are 18 px wide up to 20 of them, 12 px up to 60, and 9 px above. In such a picture they may touch, which they never do on the canvas.
- `size` is the text at the right of the name, where Core has *N nodes*. Core's own list shows both too.
- A test makes the picture from each model again and compares, so that the two can't drift apart.

**Learn** has two links, to the pages in the program's language: *Your first MEBN question, in 15 minutes* ([A first MEBN model and query](../tutorials/mebn.md)) and *Numbers in a MEBN model* ([the guide](../user-guide/mebn-numbers.md)). When the starter tutorial of the new
editor (#2885) is there, it takes the first place. The links are the only thing here that needs the internet. Without it the browser says so, as on the start page.

**Narrower,** the page follows the start page: three cards side by side from 600 px of room, two from 360 px, one below. When two no longer fit beside the left column, the examples go under it, and the page scrolls.

![After: the page of a new model in a narrow window](../assets/design/mebn-editor-2/light/33-new-narrow.png#only-light)
![After: the page of a new model in a narrow window](../assets/design/mebn-editor-2/dark/33-new-narrow.png#only-dark)

![After: the page of a new model in Portuguese](../assets/design/mebn-editor-2/light-pt/11-new.png#only-light)
![After: the page of a new model in Portuguese](../assets/design/mebn-editor-2/dark-pt/11-new.png#only-dark)

**Keyboard and screen reader,** as on the start page: Tab goes through the left column and then the cards, Enter or Space opens, the focus has its ring, and a card is read as its name, its size and its question, not its picture.

**What Core opens for it.** The start page's cards, links, small pictures and their arrangement are private to Core today. They become one part that takes the words, the actions and one plug-in's examples. Core's own start page is built from the same part, so the two always look alike. The start pages of other plug-ins, such as MEBN Learning, can use it later; that isn't part of this.

Core also needs **a tab that isn't a model**, for this page: no *Save*, no question when it closes, and only one of it, so opening it again goes to its tab. Whatever asks for the open network, or asks about unsaved work, passes it over. Today only *Start* is such a tab, and it can't be closed. It is new API, so it goes on the list of [#1050](https://github.com/UnBBayes/unbbayes/issues/1050).

**MEDG and PR-OWL 2 have no entry of their own in *New*,** today or in 2.0. They extend MEBN's editor; of the three, only MEBN registers a kind of model. So this page opens with them too, and starts a model without decisions. A model with decisions or utilities starts in the classic editor, [for all of 2.x](#plug-ins). PR-OWL 2's tabs are there once it has moved to the new editor.

**A model without an MFrag** can still happen: its last one was deleted, or *Undo* took it back. It keeps its tab, its header and its side bar, and has in the place of the canvas what is built now: a small card with **Add an MFrag** and **Open an example…**.
**Ask…** looks like the other buttons there, not like the main one, until the model has a resident node to ask about.

**If Core's part isn't there,** because it is late or an older Core runs the plug-in, there is no page: *New* opens an empty model with that small card, as now. So this page never holds the release.

An MFrag with no nodes says
*Add a resident node to say what this MFrag defines.*

## Plug-ins

![After: the editor with the PR-OWL 2 plug-in](../assets/design/mebn-editor-2/light/12-prowl2.png#only-light)
![After: the editor with the PR-OWL 2 plug-in](../assets/design/mebn-editor-2/dark/12-prowl2.png#only-dark)

**PR-OWL 2** has a page of its own, [PR-OWL 2 in the MEBN editor](prowl2.md), which is newer than this picture. It keeps its tabs above the editor, as text: *MTheory, OWL 2 entities, Imports, Properties to nodes*. They
appear only when a plug-in adds one. They stay above the editor, because each one replaces the whole window below it, as today. Its extra side bar tabs join the four text tabs; tabs that no longer fit move into a
**⋯** menu at the end of the row.

![After: the editor with the MEDG plug-in](../assets/design/mebn-editor-2/light/13-medg.png#only-light)
![After: the editor with the MEDG plug-in](../assets/design/mebn-editor-2/dark/13-medg.png#only-dark)

> **For all of 2.x** (#2218): a model with decisions or utilities opens in the classic editor, with a message that says why, and MEDG
> works there. What follows about MEDG in the new editor is for later (#4720). A question about a decision or a utility with one of
> MEBN's own algorithms is refused with a message that names MEDG's *SSID generator*.

**MEDG** adds *Decision* and *Utility* to **More nodes**, next to MEBN's own *Identity node*. The menu shows each type's shape and the plug-in's own
name for it, and follows a *reload plug-ins* while the window is open. In the MFrag, the utility node is a **diamond**, as in the Bayesian network
editor ([influence-diagram nodes](influence-diagram-nodes.md)).

In 2.0, the influence diagram that MEDG's algorithm builds opens in a **Bayesian network window**, and *Beliefs* says *The answer is in the window "…"*, with
**Show it**. After *Stop waiting*, that window doesn't open. Drawing decisions and utilities in *Beliefs* can come later.

**OWL properties.** With PR-OWL 2, a property dragged from the *OWL properties* tab to the MFrag's canvas becomes a resident node, selected. There is one canvas, the main one.

**The SciCast question generator and HMLP** work only in the classic editor.

**A plug-in that hasn't moved to the new editor** still works in the classic one. The new editor doesn't load its tab, and says so once per
plug-in, in a line under the header: *PR-OWL 2 works only in the classic editor.* **Open in the classic editor** · **Dismiss**.

## Where every function of today's editor goes

| Today | 2.0 |
|---|---|
| **Top row:** execute query | **Ask…** |
| Turn to SSBN mode · See MTheory · Edit | The **Beliefs**, **Map** and **Model** views |
| Save graph as an image · Options | **More** menu; also a button in Map and Beliefs |
| **Knowledge base:** load, save, clear; a plug-in's own controls | **Knowledge base** menu, now with [the evidence of the example or the model](#evidence-from-a-list). With a triplestore: *Clear evidence…* only, as load and save never worked there |
| **Side tabs:** MTheory tree, variables, entities, entity instances, findings | **Model, Variables, Entities** (types and instances), **Evidence** |
| Tree menu: open, delete, add MFrag, resident, input, context | Same menu, on the Model tree |
| **Canvas:** copy, cut and paste nodes; move them | The same, with the *Edit* menu and its shortcuts. New: **Arrange** |
| **A node's right-click menu:** align (left, right, top, bottom), distribute (across, down), auto distribute | The same menu, after *Rename* and *Delete*. Nodes that would end up on each other are moved apart |
| **A node's size:** its handles, *Resize to fit text* | Dropped: a node always fits its text. A size saved in the file is the least a node has |
| **A node's colour:** *Color Change* | *Colour…* in the same menu, and **Appearance** in the inspector. Colours in older files show |
| **Tool strip:** select, MTheory, MFrag, resident, input, context, variable, edge, delete, plug-in types | Tool bar. *MTheory* becomes *Rename* on the tree's root (double-click, F2 or its menu) |
| **Name bar** above the canvas | Top of the inspector |
| **Resident node:** arguments, states, table, aliases for other types (polymorphism) | Inspector: *Arguments*, *States*, *Probability table*; aliases in **Arguments › Edit…** |
| States: list, Boolean, entity type, existing states, *Globally exclusive* | **States › Edit…** |
| **Script editor** with colours: completion of words, find and replace | **Edit table**, under the canvas. *Insert* does what the completion does. Find and replace come later ([#3647](https://github.com/UnBBayes/unbbayes/issues/3647)); until then they are in the classic editor |
| **Input node:** which node it copies, its arguments | Inspector: *Copies* (a searchable list) and *Arguments* |
| **Context node:** formula, operators, variables, nodes, entities | Inspector: *Condition*. The Skolem button, always disabled today, is dropped |
| **Variables tab:** name, type, add, remove | **Variables** tab (the MFrags with their variables and types; the filter finds both; *Add variable* opens the new row for its name) and inspector |
| **Resident node's arguments:** add, remove, reorder | **Arguments › Edit…**, with *Move up* and *Move down* |
| **Entity type:** name, ordered, add, remove, add a type under another | **Entities** tab and inspector |
| **Entities:** add, remove, reorder those of an ordered type | Inspector of the type |
| **Findings:** add, remove, reset the form | **Evidence** tab and inspector |
| Soft and likelihood evidence about a node (when its option is on) | *Uncertain evidence…*, last in the list **Value** of the same form |
| Description | Bottom of the inspector |
| Enter a finding, propagate, reset | A click on a card's state, or the inspector, as in the Bayesian network editor. Beliefs update at once. **Clear what I added** resets |
| **SSBN view:** expand and collapse the list of nodes | **List › Open all** and **Close all**, as in Core's *Beliefs* |
| Back to editing the model | **Model** |
| The orange warning button | *3 warnings while building this network*, above the network, with **Show** |
| Save the network · save it as an image | **Save network…** · **Save as picture…** |
| Preview · print · log · warnings | **More › Print…**; in *Beliefs* also **More › Show log**, as it is the log of a question. Warnings are [a line above the network](#beliefs) there, not a count in the status line |
| **MTheory view:** every MFrag with all its nodes | *Map*, **Full MTheory** ([#4745](https://github.com/UnBBayes/unbbayes/issues/4745)) |
| **MTheory view:** print it | **More › Print…** prints [what the picture has](#a-picture-for-a-paper), on one page |
| **MTheory view:** show or hide each MFrag's title, body and round border | Removed. A frame always has its name and its line. **Show** hides the variables or the states, and the tree hides or shows an MFrag |

## Where the planned functions go

Read on 24 December 2026 from every open MEBN issue and the planned releases. MEBN Learning's reviewer, who didn't draw this page, checks it. "In 2.0" means it is
part of the pieces under [Delivery](#delivery). A later release gets its own review before anybody builds its part.

| When | Function | Where it goes |
|---|---|---|
| **1.24.0** | Bigger questions, by counting ([#2593](https://github.com/UnBBayes/unbbayes/issues/2593), [#3227](https://github.com/UnBBayes/unbbayes/issues/3227)) | No control. The sentence *How it is calculated* |
| **1.24.0** | Renaming a node changes the tables that use it ([#3253](https://github.com/UnBBayes/unbbayes/issues/3253)) | No control. The status line says how many tables changed |
| In 2.0 | Deleting a node or changing its arguments keeps what uses it right ([#3384](https://github.com/UnBBayes/unbbayes/issues/3384), [#3406](https://github.com/UnBBayes/unbbayes/issues/3406)) | The question before a deletion lists the input nodes, formulas and tables that use the node, in every MFrag, and the observations that go with it. After a change of arguments, a formula that no longer fits is marked in the tree and in *Check* |
| 2.1, not 2.0 | Four things this page describes that the 2.0 editor doesn't have ([#4768](https://github.com/UnBBayes/unbbayes/issues/4768)): translating an old script to LPD 2 and showing the old one; *View › Inspector*; *one step earlier* under a MEDG input node; in *Model* view, printing, the log and a count of warnings | Where this page puts them. In 2.0, old scripts work as they are, and the next selection or Enter brings the inspector back |
| **1.25.0** | The new table language, its report and the translation | [Above](#the-new-table-language) |
| In 2.0 | A number as a resident node ([#4151](https://github.com/UnBBayes/unbbayes/issues/4151)); the engine has it since 1.26.0 | [Above](#a-number-as-a-resident-node) |
| Later | A range as an observation ([#4150](https://github.com/UnBBayes/unbbayes/issues/4150)); larger tables of numbers ([#4158](https://github.com/UnBBayes/unbbayes/issues/4158)); fewer steps for several nodes at once ([#4356](https://github.com/UnBBayes/unbbayes/issues/4356)) | [What was measured](#what-was-measured); no control for the second; the button in [When it doesn't fit](#when-it-doesnt-fit) for the third |
| **1.27.0**, or 2.1 | The model as text ([#1213](https://github.com/UnBBayes/unbbayes/issues/1213)) | **More › Model as text**, in the place of the canvas, with the same *Check* and *Apply*. Import and export are in *Open…* and *Save as…*. It has its own pictures and review before it is built |
| **1.27.0**, or 2.1 | A new reader for PR-OWL files ([#345](https://github.com/UnBBayes/unbbayes/issues/345)), and a check of them ([#1328](https://github.com/UnBBayes/unbbayes/issues/1328)) | No control for the reader. What it can't read is listed when a file opens, as [above](#when-a-file-doesnt-fit). **More › Check the model** lists what breaks PR-OWL's rules; a click selects the node |
| Later, not in the queue yet | Many entities at once | *Entities*: **Add…** takes a pasted list or a CSV column, or makes *n* names from a start, such as *ST0 to ST99*. It shows the names, and those already there, before it adds them |
| Later, not in the queue yet | Entities and observations from an ontology or a SPARQL query ([#1215](https://github.com/UnBBayes/unbbayes/issues/1215)) | The **Knowledge base** menu: *Import…*, with a preview, and the same question when values differ. A fact with a confidence becomes [uncertain evidence](#entities-evidence-and-the-knowledge-base), and the preview shows the number |
| **Learning 0.6.0** | MEBN Learning inside this editor | The six steps open as a tab of the same window ([its page](mebn-learning-0.3.md)). Support and cases stand on this canvas and in the inspector. Three more functions get their places from the design in [#3402](https://github.com/UnBBayes/unbbayes/issues/3402): start from the open model ([#3403](https://github.com/UnBBayes/unbbayes/issues/3403)), show and take over differences on the canvas ([#3404](https://github.com/UnBBayes/unbbayes/issues/3404)), and ask both models ([#3405](https://github.com/UnBBayes/unbbayes/issues/3405)) |
| After 2.0 | Several nodes in one question ([#288](https://github.com/UnBBayes/unbbayes/issues/288)) | **Add another node** under *For which entities?*. Beliefs opens on all the answers and their parents. The program interface can do it today, and the window has room for it; not in 2.0 |
| After 2.0 | Export as a network over time ([#1183](https://github.com/UnBBayes/unbbayes/issues/1183)) | **Save network…**, for an answer over an ordered type, with a list of what can't be carried over |
| After 2.0 | The Assistant writes a table ([#357](https://github.com/UnBBayes/unbbayes/issues/357)) or adds entities | It proposes and *Check* checks. **Apply** stays with the user, and *Undo* takes it back ([Assistant](https://github.com/UnBBayes/unbbayes/pull/3381)) |
| Web | See a model, add evidence and ask ([#1216](https://github.com/UnBBayes/unbbayes/issues/1216)) | A page of its own. Every command here is an action with a name, so the web, the Assistant and AI tools use the same ones |
| In 2.0 | A condition the evidence can't decide ([#2007](https://github.com/UnBBayes/unbbayes/issues/2007), [#2549](https://github.com/UnBBayes/unbbayes/issues/2549), [#248](https://github.com/UnBBayes/unbbayes/issues/248)) | *Warnings* in Beliefs, with the condition and what was used instead: its probability, or the usual distribution |
| In 2.0 | A condition that finds several entities ([#246](https://github.com/UnBBayes/unbbayes/issues/246)) | The question stops with words in place of an internal message: *{0} finds more than one {1}: {2}. This node can use only one.* It links to the condition |
| In 2.0 | One spelling for an entity ([#3389](https://github.com/UnBBayes/unbbayes/issues/3389)) | No control. Beliefs shows each entity as it was entered, and one entity never appears twice |
| In 2.0 | A warning that a whole `if` never applies ([#3228](https://github.com/UnBBayes/unbbayes/issues/3228)) | *Check*, with its line |
| In 2.0 | Why a file didn't open ([#2414](https://github.com/UnBBayes/unbbayes/issues/2414)), and saving an `.owl` model as `.ubf` ([#2977](https://github.com/UnBBayes/unbbayes/issues/2977)) | The message says what was wrong and, where the reader knows it, the line. *Save as…* offers the name with the new ending |
| In 2.0 | Longer recursion ([#1521](https://github.com/UnBBayes/unbbayes/issues/1521)), and its limit ([#3281](https://github.com/UnBBayes/unbbayes/issues/3281)) | *Options* has the limit. When a question reaches it, the message names the node and the limit, with a link to the option. Chains over types that aren't ordered come later, with no new control |
| In 2.0 | The log of a question ([#295](https://github.com/UnBBayes/unbbayes/issues/295)) | **More › Show log** has **Copy** and **Save…** |
| In 2.0 | A node without states ([#257](https://github.com/UnBBayes/unbbayes/issues/257)) | A mark in the tree, and *{0} has no states yet* with **Edit states** when a question needs it |
| In 2.0 | A new type or entity is selected ([#251](https://github.com/UnBBayes/unbbayes/issues/251)); a clear message for a wrong formula ([#210](https://github.com/UnBBayes/unbbayes/issues/210)) | The new row is selected with its name ready to type. The formula says which part is wrong, as the table script does |
| In 2.0 | Zoom in the Map ([#286](https://github.com/UnBBayes/unbbayes/issues/286)); small screens ([#269](https://github.com/UnBBayes/unbbayes/issues/269)); no second value ([#272](https://github.com/UnBBayes/unbbayes/issues/272)); entities by type in a question ([#290](https://github.com/UnBBayes/unbbayes/issues/290)) | Already on this page: **−**, **+** and **Fit** in the Map; the narrow window; the refused second value; the lists of the question |
| Not in this version | Remove *Globally exclusive* ([#287](https://github.com/UnBBayes/unbbayes/issues/287)) | It stays, with a line that explains it. Files use it |
| Not in this version | States of several types ([#261](https://github.com/UnBBayes/unbbayes/issues/261)), any formula as evidence ([#267](https://github.com/UnBBayes/unbbayes/issues/267)), conditions inside a script ([#271](https://github.com/UnBBayes/unbbayes/issues/271)), time links between different nodes ([#281](https://github.com/UnBBayes/unbbayes/issues/281)) | These change the language, not the editor. If the language gets them, they fit in *Values*, *Evidence*, *Insert* and the *Arc* tool |

**MEBN 1.24.0 to 1.27.0 have only the classic window.** This page doesn't design anything for it. In those versions the translation and the report are for programs and AI tools, and an old-looking window for them, or for numbers, is made only if the
MEBN team proposes one and it gets its own design review.

The other open issues change no screen: they are about the engine, the examples or publishing.

## How it is built

The editor lives in its own module, and no 1.x ZIP contains it. MEBN 2.0's ZIP does. It first ships there with the classic editor still
the default, and the switch then makes the new one the default. **The classic editor stays in
the MEBN module for all of 2.x.** *Options › Miscellaneous › Open models in the classic editor* brings it back as the default. The parts
below take what they need as arguments and never reach for the window, so MEBN Learning can use them later.

```mermaid
classDiagram
    class EditorWindow {
        <<Mediator>>
        +show(View)
    }
    class EditorSideBar {
        <<Composite>>
        +addTab(id, label, component)
    }
    class InsertToolBar {
        <<Command>>
        +setTools(List~InsertTool~)
    }
    class InspectorColumn {
        <<Strategy>>
        +show(Panel)
        +close()
    }
    class QueryPanel {
        +setNode(ResidentNode)
    }
    class QueryRun {
        <<Observer>>
        +start()
        +cancel()
        +abandon()
    }
    class MEBNQueryService {
        headless, exists today
    }
    class ResultsView {
        +show(SSBN, Scope)
    }
    class ModelController {
        model, knowledge base, commands
        no window
    }
    class EngineLock {
        <<Singleton>>
        one run in the whole program
    }
    class EditorExtension {
        <<interface>>
        editor tab, side bar tab, tool,
        inspector panel, knowledge base section
    }
    class EditorContext {
        <<Facade>>
        model, selection, commands
    }
    EditorWindow --> EditorSideBar
    EditorWindow --> InsertToolBar
    EditorWindow --> InspectorColumn
    EditorWindow --> ResultsView
    InspectorColumn --> QueryPanel
    QueryPanel --> QueryRun
    QueryRun --> MEBNQueryService
    QueryRun --> EngineLock
    EditorWindow --> ModelController
    EditorWindow --> EditorExtension : loads
    EditorExtension --> EditorContext : receives
    EditorContext --> ModelController
```

**Rules from the code** (read by MEBN implementer 3; decided by the technical lead in [#2868](https://github.com/UnBBayes/unbbayes/pull/2868)):

- **Plug-ins get new, small extension points:** an editor tab, a side bar tab, a tool, an inspector panel for a node type, and a knowledge
  base section. Each receives an `EditorContext`, never the window. They are **added** to the ones that stay as they are: file formats, knowledge bases, algorithms, their
  option panels, and user-defined table functions. PR-OWL 2 and MEDG move to them in piece 11. An adapter for the old
  way can't work: those builders create today's panes and cast to today's window and controller.
- **`EditorContext`** gives the model, the selection, the commands and the *editing paused* state. A plug-in also registers a **drop handler** for the main canvas through
  it, and *add this node and select it* is one command.
- **Plug-in nodes:** `IMEBNPluginNode.setMediator` stays for the classic editor. A new, optional interface receives the `EditorContext` instead. A node type
  without it is offered only in the classic editor.
- **Algorithms that open their own window** (MEDG's, `DelegationSSIDGenerator`, `StandaloneSSIDGenerator`) get no mediator from the new editor, so they only return the
  network. The editor opens it, on the interface thread, unless the user stopped waiting.
- **`MEBNController` is split first,** without changing behaviour: `ModelController` holds the model, the knowledge base and the commands, and the rest
  belongs to today's window. Generating the network and showing it are one method today; the same split separates them. It is two pull
  requests: findings, knowledge base and query first, then the editing commands with `MEBNGraphPane`. Both classes keep their names, constructors and
  public methods, because plug-ins call them.
- `MEBNGraphPane` draws both the MFrag and the results. Its ties to the controller and the window are cut in the same split. Model and
  Results each get their own instance, so each keeps its zoom and position.
- **One lock for the engine,** a new class in the MEBN module that knows who holds it and can be tried without waiting. `HeadlessMebn`'s private lock can do neither. It is
  released when the engine ends, not when the user stops waiting. These share it: `QueryRun`; loading, saving and clearing findings; changing or creating a knowledge base; the classic
  editor's query, load, save and clear; `HeadlessMebn`; and MEBN Learning's `RoundTrip` and `Grounder` when they run inside the program.
  **Open:** two uses of the engine don't take the lock yet, so the new editor can't count on it against them: the text mode (`TextModeRunner`), and
  reloading plug-ins while the options dialog exists. Code that waits for the lock on the interface thread freezes every window; the program then
  prints a warning that names it.
- Plug-in tool listeners are weak, so a closed window can be freed.
- Every control has a stable `setName(…)`, and the screenshot scenarios find it by that name.

## Delivery

Small pull requests, in this order. Each one that changes a screen gets a design review. **No piece starts until this
page has merged.** Merging to main isn't shipping: MEBN 2.0 is released on Core 5.0.
It needs Core 4.52.0 or later: the canvas works without the classic window only with that version's fix to `GraphPane` (#2959).

| # | Piece | Needs | Gate |
|---|---|---|---|
| 1 | Tests for what the plug-ins do in the classic editor, with MEDG's algorithm opening its window (#2875) | — | TL |
| 1b | Split `MEBNController` and cut `MEBNGraphPane`'s ties; and add the engine lock with all its callers. Two pull requests; no other behaviour change, so they can merge in 1.x | 1 | TL |
| 2 | Core: the palette roles, `outline()` and the name-fitting helper (#2876), then the [new controls](#core-controls) as a second pull request | — | TL |
| 3 | The module, with the window and the extension points: header, side bar, status line, inspector. The classic MTheory view, table window and options dialog open from it (#2877) | 1b, 2 | TL |
| 4 | Tool bar and *More nodes*; the MFrag canvas and its shapes; the inspector for resident, input, context and variable nodes, with *States › Edit…* and the condition editor, as a second pull request (#2878) | 2, 3 | TL |
| 5 | Entities, findings and the knowledge base menu, with the plug-in section (#2879), then [loading a file that doesn't fit](#when-a-file-doesnt-fit) (#3388) as a pull request of its own | 3 | auto |
| 5b | [Evidence from a list](#evidence-from-a-list) (#4741), in two pull requests: Core reads `evidence` and tells the window which example it came from; then the menu, *Ask*, and MEBN's `examples.json`. MEDG's list comes with 11 | 5, 6 | TL |
| 5c | [The page of a new model](#a-new-model) and [the question to try](#a-question-to-try) (#4747), in two pull requests: Core's start page as a part that plug-ins can use, with MTheories in small pictures; then the page, the question, and the pictures and questions in MEBN's `examples.json` | 5b | TL |
| 6 | Query panel and `QueryRun`, with a test that saving a `.ubf` makes no knowledge base call (#2880) | 3 | TL |
| 6b | Cancel in the default algorithm, which then says it can be cancelled. Algorithms that extend it don't inherit that claim | Agreed with Table scale | TL |
| 7 | Results view and display names (#2881) | 6 | auto |
| 8 | Map (#2882) | 4 | auto |
| 8b | [The full MTheory](#the-full-mtheory) (#4745), then [the picture for a paper](#a-picture-for-a-paper) with the PDF, as two pull requests | 8 | TL |
| 9 | The docked table shell with *Insert* and *Check* (#2883). The translation and the report fill *Check* when the engine has them (#3164, #3363) | 3, agreed with Table scale | TL |
| 10 | Options (#2884) | 3 | auto |
| 11 | PR-OWL 2 and MEDG on the new extension points (#2217, #2218) | 4, 5 | TL |
| 12 | Tutorials and pictures, in English and Portuguese (#2885) | what ships | auto |
| 13 | Numbers (#4151), in [five parts](#in-which-order) | 4, 5, 7 | TL |
| 14 | [Undo](#undo) for adding, renaming and deleting (#4820), in [parts](#parts-in-order); 1 to 5 and 7 before the final 2.0 | 13 | TL |

**When this page merges,** 1, 1b and 2 can start side by side; 1b merges after 1, whose tests guard it. 6b starts once Table scale agrees.

**Smallest version to release:** 1 to 7 with 1b, 5b and 6b, then 12 (the tutorials that people start with, #2885), parts 1 to 3 of 13 (the
numbers, #4151), parts 1 to 5 and 7 of 14 ([Undo](#undo), not needed for a release candidate), #3281 (the options) and the switch (#2967). If 8, 9 or 10 is late, the window opens today's MTheory view, table window or
options dialog instead. Piece 3 tests all three. If 5c is late, *New* opens an empty model with the small card that is built now. If 8b is
late, the classic editor, one setting away, has its MTheory view.

Piece 11 (MEDG, #2218) isn't needed whole, because today's editor stays for all of 2.x and MEDG works there. Two things are: a model with
decisions or utilities opens in today's editor by itself, with one line that says why, and a question about a decision never answers 0 for
every option.

### Core controls

Piece 2 adds these to Core as new classes that nothing in 4.x uses, marked as not yet public. Sizes are at 100%.

| Control | States | Size |
|---|---|---|
| **View switch** (*Model · Map · Beliefs*) | Selected (card fill, `outline()` line, bold), other (muted), hover, focus ring, disabled | 14 px sides, 4 px above and below the text; 3 px around the group; 9 px corners outside, 7 inside |
| **Text tabs** | Selected (bold, 3 px accent underline), other (muted), hover, focus ring; tabs that don't fit go to **⋯** | 8 px sides, 9 px above and below; 6 px sides when space is short |
| **Tool with a shape and a word** | Active (accent line, selection fill, bold), idle, hover, focus ring, disabled (42% opacity), shape only | 7 px sides, 5 px above and below; 6 px from shape to word; 8 px corners |
| **Inspector column** | Open, closed, over the canvas in narrow windows | 284 px, resizable; 14 px sides; title row with ✕ |
| **Status line** | Text, text with a value on the right, warning count that opens a list (this editor doesn't use the count) | 12 px text; 5 px above, 6 below, 12 at the sides; a 1 px line in `divider()` above it |

The neutral bars on the belief card are **not** here: they change what 4.x shows, so they belong to Core 5.0's design.

## Words

| English | Português |
|---|---|
| Model · Map · Beliefs | Modelo · Mapa · Crenças |
| Arrange · Arrange nodes | Organizar · Organizar nós |
| (tooltip) Put the nodes in rows: variables, conditions, inputs, residents | Colocar os nós em linhas: variáveis, condições, entradas, residentes |
| (states line) + 2 more | e mais 2 |
| Open in Starship_MFrag | Abrir em Starship_MFrag |
| Appearance · Colour… · Done | Aparência · Cor… · Pronto |
| The first is the colour of its kind | A primeira é a cor do tipo |
| Another colour… | Outra cor… |
| (names of the colours, for tooltips and screen readers) Colour of its kind · Blue · Green · Red · Purple · Grey | Cor do tipo · Azul · Verde · Vermelho · Roxo · Cinza |
| Arguments · States · Edit… · Choose… | Argumentos · Estados · Editar… · Escolher… |
| The variables of this MFrag that the node is about. An observation names one entity for each. | As variáveis desta MFrag de que o nó trata. Uma observação dá uma entidade para cada uma. |
| No arguments · Add an argument · Every variable of this MFrag is an argument already. Add a variable to the MFrag first. | Sem argumentos · Adicionar um argumento · Todas as variáveis desta MFrag já são argumentos. Adicione antes uma variável à MFrag. |
| Add the argument {0} to {1}? Its observations have no entity for it. · Remove the argument {0} from {1}? | Adicionar o argumento {0} a {1}? As observações do nó não têm uma entidade para ele. · Remover o argumento {0} de {1}? |
| Added the argument {0} to {1}. · Removed the argument {0} from {1}. · {0} is now argument {1} of {2}. | Argumento {0} adicionado a {1}. · Argumento {0} removido de {1}. · {0} agora é o argumento {1} de {2}. |
| Aliases for other types · Add an alias · Nodes that are the same one for other types, also called polymorphism. Still being tested. | Apelidos para outros tipos · Adicionar um apelido · Nós que são o mesmo para outros tipos, o que também se chama polimorfismo. Ainda em teste. |
| {0} is now an alias of {1}. · {0} is no longer an alias of {1}. | {0} agora é um apelido de {1}. · {0} não é mais um apelido de {1}. |
| Values · A list of states · True or false · Entities of a type · Choose a type | Valores · Uma lista de estados · Verdadeiro ou falso · Entidades de um tipo · Escolha um tipo |
| Until you choose a type, the node keeps these states. | Até você escolher um tipo, o nó mantém estes estados. |
| Give {0} other values? The states it has now will be removed. | Dar outros valores a {0}? Os estados atuais serão removidos. |
| {0} has a list of states now. Add the first one. · {0} is true or false now. · The values of {0} are the entities of {1} now. | {0} agora tem uma lista de estados. Adicione o primeiro. · {0} agora é verdadeiro ou falso. · Os valores de {0} agora são as entidades de {1}. |
| Choose existing… · No other node has a state that this one lacks. · New state | Escolher existente… · Nenhum outro nó tem um estado que falte neste. · Novo estado |
| {0} has the state {1} already. · Added the state {0} to {1}. · Removed the state {0} from {1}. | {0} já tem o estado {1}. · Estado {0} adicionado a {1}. · Estado {0} removido de {1}. |
| Remove the state {0} from {1}? · Used in the table of {0}, in {1}. · Used in the condition {0}, in {1}. · And {0} more. | Remover o estado {0} de {1}? · Em uso na tabela de {0}, em {1}. · Em uso na condição {0}, em {1}. · E mais {0}. |
| Tables and conditions stay as they are: correct them afterwards. | As tabelas e condições ficam como estão: corrija-as depois. |
| 1 observation will be deleted too. · {0} observations will be deleted too. | 1 observação também será excluída. · {0} observações também serão excluídas. |
| 1 observation was deleted too. · {0} observations were deleted too. | 1 observação também foi excluída. · {0} observações também foram excluídas. |
| Globally exclusive · Only one combination of entities can have this state. · {0} is globally exclusive now. · {0} is no longer globally exclusive. | Exclusivo globalmente · Só uma combinação de entidades pode ter este estado. · {0} agora é exclusivo globalmente. · {0} não é mais exclusivo globalmente. |
| Depends on · No other node yet · Add a parent | Depende de · De nenhum outro nó ainda · Adicionar um pai |
| Probability table · No script yet: every state has the same probability. · No script yet. (a number) · A script with an error · A script with 1 case · A script with {0} cases | Tabela de probabilidades · Sem script ainda: todos os estados têm a mesma probabilidade. · Sem script ainda. (um número) · Um script com erro · Um script com 1 caso · Um script com {0} casos |
| Changed the colour of {0}. · Changed the colour of {0} nodes. | Cor de {0} alterada. · Cor de {0} nós alterada. |
| Description · What does this node mean? · What does this MFrag describe? · What is this model about? | Descrição · O que este nó significa? · O que esta MFrag descreve? · De que trata este modelo? |
| Copies · No node yet. An input node is a copy of a resident node. | Copia · Nenhum nó ainda. Um nó de entrada é uma cópia de um nó residente. |
| Which resident node does this one copy? · Use this node | Qual nó residente este copia? · Usar este nó |
| The input node copies {0} now. · Changed the arguments: {0}. | O nó de entrada agora copia {0}. · Argumentos alterados: {0}. |
| Choose a variable · This MFrag has no variable of the type {0}. Add one first. | Escolha uma variável · Esta MFrag não tem variável do tipo {0}. Adicione uma antes. |
| Type · Change the type of {0}? The observations of {1} name entities of the type it has now. · The type of {0} is {1} now. | Tipo · Mudar o tipo de {0}? As observações de {1} usam entidades do tipo atual. · O tipo de {0} agora é {1}. |
| Arcs are missing, because these parents aren’t in this MFrag: {0}. | Faltam arcos, porque estes pais não estão nesta MFrag: {0}. |
| No problems · The condition is {0} now. · The model keeps {0} until this is right. | Sem problemas · A condição agora é {0}. · O modelo mantém {0} até isto estar certo. |
| Write a condition, or put it together from the parts below. · A condition can’t begin like this. · Something is missing after {0}. | Escreva uma condição ou monte uma com as partes abaixo. · Uma condição não pode começar assim. · Falta algo depois de {0}. |
| This parenthesis closes nothing. · A closing parenthesis is missing here. · An operator is missing before {0}. | Este parêntese não fecha nada. · Falta fechar um parêntese aqui. · Falta um operador antes de {0}. |
| Write the variables after {0}, such as {0}(s). · This MFrag has no variable {0}. · This model has no resident node {0}. · {0} isn’t a variable of this MFrag, a node or an entity. | Escreva as variáveis depois de {0}, como {0}(s). · Esta MFrag não tem a variável {0}. · Este modelo não tem o nó residente {0}. · {0} não é uma variável desta MFrag, um nó nem uma entidade. |
| The arguments are missing: {0}. · Argument {0} of {1} is missing: a variable of the type {2}. · Too many arguments: {0} takes {1}. · Argument {0} of {1} has the type {2}, but {3} has the type {4}. | Faltam os argumentos: {0}. · Falta o argumento {0} de {1}: uma variável do tipo {2}. · Argumentos demais: {0} recebe {1}. · O argumento {0} de {1} é do tipo {2}, mas {3} é do tipo {4}. |
| Compare only two things with =. Join two comparisons with ∧. · Two conditions can’t be compared with =. Use ↔. · These two are never equal: their types are {0} and {1}. · {1} has no state {0}. | Compare só duas coisas com =. Junte duas comparações com ∧. · Duas condições não podem ser comparadas com =. Use ↔. · Estes dois nunca são iguais: os tipos são {0} e {1}. · {1} não tem o estado {0}. |
| {0} isn’t true or false. Compare it with one of its values, using =. · {0} alone isn’t a condition. Compare it with something, using =. | {0} não é verdadeiro ou falso. Compare com um dos valores do nó, usando =. · {0} sozinho não é uma condição. Compare com algo, usando =. |
| Insert an operator · Insert a variable · Insert a state of {0} · Insert a node or an entity | Inserir um operador · Inserir uma variável · Inserir um estado de {0} · Inserir um nó ou uma entidade |
| Equal · Not · And · Or · Implies · If and only if · For all · There exists | Igual · Não · E · Ou · Implica · Se e somente se · Para todo · Existe |
| Filter nodes and entities · No nodes or entities match "{0}". · Insert · This MFrag has no variables yet. | Filtrar nós e entidades · Nenhum nó ou entidade corresponde a "{0}". · Inserir · Esta MFrag ainda não tem variáveis. |
| (tooltip) A condition in this MFrag has a problem. | Uma condição desta MFrag tem um problema. |
| (tooltip) The table of this node has a problem. · A table in this MFrag has a problem. | A tabela deste nó tem um problema. · Uma tabela desta MFrag tem um problema. |
| Filter variables and types · Add variable · Select an MFrag first. · Add a variable | Filtrar variáveis e tipos · Adicionar variável · Selecione antes uma MFrag. · Adicionar uma variável |
| Nodes arranged. · Undo | Nós organizados. · Desfazer |
| The nodes were already arranged. | Os nós já estavam organizados. |
| Some nodes were too close, so they were moved apart. The file changes only if you save. | Alguns nós estavam perto demais e foram afastados. O arquivo só muda se você salvar. |
| Model · Variables · Entities · Evidence | Modelo · Variáveis · Entidades · Evidências |
| Select · MFrag · Resident · Input · Context · Variable · Arc · More nodes · Delete | Seleção · MFrag · Residente · Entrada · Contexto · Variável · Arco · Mais nós · Excluir |
| Knowledge base: 36 observations / empty | Base: 36 observações / vazia |
| Load evidence… · Save evidence… · Clear evidence… | Carregar evidências… · Salvar evidências… · Limpar evidências… |
| (with a triplestore) Clear the evidence and entities added here? The triplestore isn't changed. This can't be undone. | Limpar as evidências e entidades adicionadas aqui? O triplestore não muda. Não dá para desfazer. |
| Clear all evidence and entities? This can't be undone. | Limpar todas as evidências e entidades? Não dá para desfazer. |
| Ask… · Ask a question · Ask · Cancel · Stop waiting · Ask again | Perguntar… · Fazer uma pergunta · Perguntar · Cancelar · Parar de esperar · Perguntar de novo |
| Details · List | Detalhes · Lista |
| No nodes or MFrags match "zzz" | Nenhum nó ou MFrag corresponde a "zzz" |
| Added here · Clear what I added | Adicionadas aqui · Limpar o que adicionei |
| 3 warnings while building this network · Show | 3 avisos ao construir esta rede · Mostrar |
| You can look around and save. Editing resumes when the answer is ready. | Você pode navegar e salvar. A edição volta quando a resposta estiver pronta. |
| The last question is still finishing. Editing resumes when it ends. | A última pergunta ainda está terminando. A edição volta quando ela acabar. |
| StarTrek.ubf is answering a question. | StarTrek.ubf está respondendo a uma pergunta. |
| PR-OWL 2 works only in the classic editor. · Open in the classic editor · Dismiss | PR-OWL 2 só funciona no editor clássico. · Abrir no editor clássico · Dispensar |
| Open models in the classic editor · Counts for the models that you open or create from now on. | Abrir os modelos no editor clássico · Vale para os modelos que você abrir ou criar daqui em diante. |
| Which knowledge base should hold the evidence? | Qual base de conhecimento deve guardar as evidências? |
| Maximum number of nodes · Allow uncertain conditions | Número máximo de nós · Permitir condições incertas |
| When the evidence doesn't say whether a condition holds, its probability is used. Only for a condition that is a single true-or-false node. | Quando as evidências não dizem se uma condição vale, a probabilidade dela é usada. Só para uma condição que é um único nó de verdadeiro ou falso. |
| {0}: these settings can't be used, so nothing has changed. Correct them and press OK again. | {0}: não é possível usar estas configurações, então nada mudou. Corrija-as e clique em OK de novo. |
| What do you want to know? · For which entities? | O que você quer saber? · Para quais entidades? |
| ST9 is not in the knowledge base. The answer uses only the general model. | ST9 não está na base de conhecimento. A resposta usa só o modelo geral. |
| Building the network… 3 s · Stopping… | Construindo a rede… 3 s · Parando… |
| Available when the question ends · You can change the model when the question ends. | Disponível quando a pergunta terminar · Você poderá mudar o modelo quando a pergunta terminar. |
| Uses the {0} observations in the knowledge base. · There are no observations yet: the answer uses only the general model. | Usa as {0} observações da base de conhecimento. · Ainda não há observações: a resposta usa só o modelo geral. |
| {0} is an entity of {1}, not of {2}. · Choose an entity for {0} · Choose a node first | {0} é uma entidade de {1}, não de {2}. · Escolha uma entidade para {0} · Escolha antes um nó |
| This model has no resident nodes yet. · This model has no {0} entities yet. · Load evidence, or add them in the Entities tab. | Este modelo ainda não tem nós residentes. · Este modelo ainda não tem entidades de {0}. · Carregue evidências ou adicione as entidades na aba Entidades. |
| The question was stopped. You can edit again. · This is taking long. You can stop it and try another algorithm in More › Options. | A pergunta foi interrompida. Você já pode editar de novo. · Está demorando. Você pode parar e tentar outro algoritmo em Mais › Opções. |
| The network could not be built. The problem is in {0}. · Show details · There isn't enough memory for this network. | Não foi possível construir a rede. O problema está em {0}. · Mostrar detalhes · Não há memória suficiente para esta rede. |
| The evidence leaves no answer. · These observations can't all be true: together they have probability 0 in this model. Remove or change one of them. | As evidências não deixam resposta. · Estas observações não podem ser todas verdadeiras: juntas, elas têm probabilidade 0 neste modelo. Remova ou mude uma delas. |
| This model is in an ontology, which the question is reading. Save again when the question ends. | Este modelo está em uma ontologia, que a pergunta está lendo. Salve de novo quando a pergunta terminar. |
| The table of {0} would have {1} numbers, and the limit is {2}. With fewer entities in the knowledge base, it gets smaller. | A tabela de {0} teria {1} números, e o limite é {2}. Com menos entidades na base de conhecimento, ela fica menor. |
| The table of {0} would have more numbers than the limit, {1}. · The network for this question would need more than {0} numbers, which is the limit. | A tabela de {0} teria mais números que o limite, {1}. · A rede desta pergunta precisaria de mais de {0} números, que é o limite. |
| You can look around. Saving and editing resume when the answer is ready. | Você pode navegar. Salvar e editar voltam quando a resposta estiver pronta. |
| {0} can't be deleted while the model uses it, in {1}. | Não dá para excluir {0} enquanto o modelo usa esse nome, em {1}. |
| Delete {0} and what goes with it: {1}? This can't be undone. | Excluir {0} e o que vai junto: {1}? Não dá para desfazer. |
| Delete {0}? · Delete {0} elements? | Excluir {0}? · Excluir {0} elementos? |
| You lose: | Você perde: |
| {0}: its probability table · {0}: its probability table and {1} | {0}: a tabela de probabilidades · {0}: a tabela de probabilidades e {1} |
| {0}: its distribution · {0}: its distribution and {1} | {0}: a distribuição · {0}: a distribuição e {1} |
| 1 observation · {0} observations | 1 observação · {0} observações |
| and {0} more | e mais {0} |
| These tables use what you delete, and will have a problem until you correct them: {0}. | Estas tabelas usam o que você vai excluir e terão um problema até você corrigi-las: {0}. |
| This can't be undone. | Não dá para desfazer. |
| Undo brings everything back. (in its place, once the change is a step of Undo) | Desfazer traz tudo de volta. |
| Delete {0} and all its nodes? | Excluir {0} e todos os seus nós? |
| These input nodes stand for {0}, and will be empty: · These context nodes have {0} in their formulas: | Estes nós de entrada representam {0} e vão ficar vazios: · Estes nós de contexto têm {0} em suas fórmulas: |
| These formulas will be incomplete, and the model may not be saved until you change or delete them. | Estas fórmulas ficarão incompletas, e talvez não seja possível salvar o modelo até que você as altere ou exclua. |
| This can't be undone, because {0} is a plug-in's node. | Não dá para desfazer, porque {0} é um nó de plug-in. |
| Earlier changes can't be undone any more. | As mudanças anteriores não podem mais ser desfeitas. |
| Ordered (such as time steps) · To change this, delete its entities first. | Ordenado (como passos de tempo) · Para mudar isto, exclua antes as entidades dele. |
| {0} already has the value {1}. Remove it first. · Replace {0}? | {0} já tem o valor {1}. Remova-o antes. · Substituir {0}? |
| Uncertain evidence… · What do your numbers say? | Evidência incerta… · O que os seus números dizem? |
| Each state needs a number, 0 or more. · At least one number must be above 0. | Cada estado precisa de um número, 0 ou maior. · Pelo menos um número precisa ser maior que 0. |
| Added uncertain evidence: StarshipClass(ST3). · Removed uncertain evidence: StarshipClass(ST3). | Evidência incerta adicionada: StarshipClass(ST3). · Evidência incerta removida: StarshipClass(ST3). |
| How often you would see this sign in each state · How probable each state should be in the answer | Com que frequência você veria este sinal em cada estado · A probabilidade que cada estado deve ter na resposta |
| A plug-in works only in the classic editor. It adds: {0}. | Um plug-in só funciona no editor clássico. Ele acrescenta: {0}. |
| Apply the changes? · The table of {0} has changes that aren't in the model yet. · Apply · Discard · Cancel | Aplicar as mudanças? · A tabela de {0} tem mudanças que ainda não estão no modelo. · Aplicar · Descartar · Cancelar |
| Table of {0} · Insert · Check · Parents · States of this node · States of {0} · Conditions · Functions | Tabela de {0} · Inserir · Conferir · Pais · Estados deste nó · Estados de {0} · Condições · Funções |
| No parents yet. An arc to this node adds one. | Sem pais ainda. Um arco até este nó adiciona um. |
| Go to line {0} · Write {0} | Ir para a linha {0} · Escrever {0} |
| Names are checked after this is corrected. | Os nomes são conferidos depois que isto for corrigido. |
| (tooltip of the name in *Table of {0}*) Go to {0} | Ir para {0} |
| New language · 1 thing to know · {0} things to know | Nova linguagem · 1 aviso · {0} avisos |
| {0}: the table has no problems. · {0}: the table has a problem. | {0}: a tabela não tem problemas. · {0}: a tabela tem um problema. |
| {0}: the distribution has no problems. · {0}: the distribution has a problem. (a number) | {0}: a distribuição não tem problemas. · {0}: a distribuição tem um problema. |
| The table of {0} is in the model now. · Nothing has changed. · Correct the problem first. | A tabela de {0} agora está no modelo. · Nada mudou. · Corrija antes o problema. |
| They can't be applied, because there is a problem: | Elas não podem ser aplicadas, porque há um problema: |
| The table of {0} has a problem. Correct it and ask again. | A tabela de {0} tem um problema. Corrija-o e pergunte de novo. |
| The table of {0} was saved with a problem. | A tabela de {0} foi salva com um problema. |
| A plug-in reads this table. It is checked when you click Apply. · The table can't be read. | Um plug-in lê esta tabela. Ela é conferida quando você clica em Aplicar. · Não foi possível ler a tabela. |
| Height of the table · What to insert, and the check | Altura da tabela · O que inserir e a conferência |
| Add a type under this one · Move up · Move down | Adicionar um tipo sob este · Mover para cima · Mover para baixo |
| The answer is in the window "…" · Show it | A resposta está na janela "…" · Mostrar |
| Evidence for this example · In this model's folder · Used last with this model | Evidências deste exemplo · Na pasta deste modelo · Usadas por último com este modelo |
| From "Four starships around ours" · From fleet-monday.plm | De "Quatro naves ao redor da nossa" · De fleet-monday.plm |
| in Documents/Exercises · (screen reader) loaded | em Documentos/Exercícios · carregadas |
| (Ask) Load evidence for this example · In this model's folder: · Used last with this model: · Load evidence from a file… | Carregue evidências deste exemplo · Na pasta deste modelo: · Usadas por último com este modelo: · Carregar evidências de um arquivo… |
| (status line) This example comes with evidence. · Show | Este exemplo vem com evidências. · Mostrar |
| One at a time: another one replaces it. · Each one adds to what is loaded. | Uma de cada vez: outra toma o lugar dela. · Cada uma se soma ao que já está carregado. |
| One at a time. You can change it later. | Uma de cada vez. Você pode trocar depois. |
| New MTheory (the tab) | Nova MTheory |
| Try this question · Loads "{0}". · Or choose what you want to know | Experimente esta pergunta · Carrega "{0}". · Ou escolha o que quer saber |
| Start · Add an MFrag | Começar · Adicionar uma MFrag |
| An MFrag describes one piece of what you know, such as how a sensor report depends on the ship it saw. A model is a set of MFrags. | Uma MFrag descreve uma parte do que você sabe, como a relação entre o relatório de um sensor e a nave que ele viu. Um modelo é um conjunto de MFrags. |
| Open a file… · Or drop it anywhere in this window | Abrir um arquivo… · Ou solte-o em qualquer lugar desta janela |
| Learn · Your first MEBN question, in 15 minutes · Numbers in a MEBN model | Aprender · Sua primeira pergunta em MEBN, em 15 minutos · Números em um modelo MEBN |
| Cards · Full MTheory | Cartões · MTheory completa |
| (*Show*) Variables: As nodes, or in a line under the name · States: Of the resident nodes · Only the selected MFrags · Show all MFrags | Variáveis: Como nós ou em uma linha sob o nome · Estados: Dos nós residentes · Só as MFrags selecionadas · Mostrar todas as MFrags |
| (*Arrange*) Wide, for a screen or a slide · Tall, for a page | Larga, para tela ou slide · Alta, para uma página |
| On a printed page, the names are {0} points high. · From 6 on, they are easy to read. · Show and Arrange can make them larger. · {0} of {1} MFrags | Em uma página impressa, os nomes têm {0} pontos. · A partir de 6, são fáceis de ler. · Mostrar e Organizar podem aumentá-los. · {0} de {1} MFrags |
| (kinds of file) PNG picture · PDF, sharp at any size | Imagem PNG · PDF, nítido em qualquer tamanho |
| The PDF could not be saved: it can't show {0}. Save a PNG picture instead. | Não foi possível salvar o PDF: ele não pode mostrar {0}. Salve uma imagem PNG. |
| (the eye in the tree) Hidden in the Map | Oculta no mapa |
| Try an example · All examples… · {0} MFrags | Experimente um exemplo · Todos os exemplos… · {0} MFrags |
| Load "{0}"? It replaces what is loaded, with what you added or changed. This can't be undone. · Replace · Cancel | Carregar "{0}"? Isto substitui o que está carregado, com o que você adicionou ou mudou. Não dá para desfazer. · Substituir · Cancelar |
| Knowledge base loaded: 16 entities, 36 observations. | Base de conhecimento carregada: 16 entidades, 36 observações. |
| {0} observations have another value in the file · Which values do you want? The other {0} observations in {1} are loaded either way. | {0} observações têm outro valor no arquivo · Quais valores você quer? As outras {0} observações de {1} são carregadas de qualquer forma. |
| Observation · Here now · In the file | Observação · Aqui agora · No arquivo |
| Keep the values here · Use the file's values | Manter os daqui · Usar os do arquivo |
| Knowledge base loaded: {0}. {1} weren't loaded. · Show | Base de conhecimento carregada: {0}. {1} não foram carregadas. · Mostrar |
| Using the file's values replaces the ones here. This can't be undone. | Usar os valores do arquivo substitui os daqui. Isto não pode ser desfeito. |
| uncertain (in the list of differences and of observations) | incerta |
| {0}: not one of its states · {0}: the file has two values for it · {0}: {1} isn't a {2} | {0}: não é um dos estados do nó · {0}: o arquivo tem dois valores para ela · {0}: {1} não é do tipo {2} |
| {0}: this model has no node {1} · {0}: {1} takes {2} arguments, not {3} | {0}: este modelo não tem o nó {1} · {0}: {1} recebe {2} argumentos, não {3} |
| What to check in {0} · What to check in the knowledge base | O que conferir em {0} · O que conferir na base de conhecimento |
| Line · Observation and reason · Copy · Close | Linha · Observação e motivo · Copiar · Fechar |
| Loading {0}… | Carregando {0}… |
| The other observation in {0} is loaded either way. | A outra observação de {0} é carregada de qualquer forma. |
| {0}: {1} takes 1 argument, not {2} | {0}: {1} recebe 1 argumento, não {2} |
| {0}: the knowledge base can't store the value {1} | {0}: a base de conhecimento não aceita o valor {1} |
| The knowledge base can't store the value {0}, so nothing was added. | A base de conhecimento não aceita o valor {0}, por isso nada foi adicionado. |
| {0} was added: no line declares it | {0} foi adicionada: nenhuma linha a declara |
| {0} couldn't be read: it stops making sense at line {1}. Nothing was loaded. | Não foi possível ler {0}: o texto deixa de fazer sentido na linha {1}. Nada foi carregado. |
| Translate to LPD 2… · Translate all… · Show the old script | Traduzir para LPD 2… · Traduzir todos… · Mostrar o script antigo |
| The same table · Line {0} can differ later | A mesma tabela · A linha {0} pode mudar depois |
| Not compared: there are no entities. Load evidence or add some. | Não comparado: não há entidades. Carregue evidências ou adicione algumas. |
| Not compared: with this evidence, {0} is in no network. Load evidence that uses it. | Não comparado: com estas evidências, {0} não está em nenhuma rede. Carregue evidências que o usem. |
| Not compared: the old table would have {0} numbers. Load evidence with fewer entities, compare, and load the rest again. | Não comparado: a tabela antiga teria {0} números. Carregue evidências com menos entidades, compare e carregue o resto de novo. |
| It goes through the entities of type {0} one at a time. As one table, {1} of them would need {2} numbers. | Passa pelas entidades do tipo {0} uma por vez. Em uma só tabela, {1} delas precisariam de {2} números. |
| It could go through them one at a time, but this is turned off. | Poderia passar por elas uma por vez, mas isso está desligado. |
| How it is calculated | Como é calculado |
| A number · A number, {0} to {1} {2} · Edit distribution | Um número · Um número, {0} a {1} {2} · Editar distribuição |
| {0} or more · {0} or less · any value, in {0} · any value | {0} ou mais · {0} ou menos · qualquer valor, em {0} · qualquer valor |
| {reason} Until then the lowest value stays {0}. · {reason} Until then the highest value stays {0}. | {motivo} Até lá, o mínimo continua {0}. · {motivo} Até lá, o máximo continua {0}. |
| {reason} Until then there is no limit. | {motivo} Até lá, não há limite. |
| This file doesn't have the limits and the unit of {0}. · Use these | Este arquivo não tem os limites e a unidade de {0}. · Usar estes |
| Make {0} a number? · Make it a number · Keep the states | Transformar {0} em número? · Transformar em número · Manter os estados |
| Its {0} states go away: {1}. · Its table goes away: {0}. | Os {0} estados são apagados: {1}. · A tabela é apagada: {0}. |
| {0} observations go away too: {1}. | {0} observações também são apagadas: {1}. |
| These tables may use its states and need a look: {0}. · These conditions use it and need a look: {0}. | Estas tabelas podem usar os estados e precisam ser conferidas: {0}. · Estas condições usam o nó e precisam ser conferidas: {0}. |
| Undo brings everything back. | Desfazer traz tudo de volta. |
| Undone: {0}. (in the status line, with the name of the step; the names are in [Undo](#the-steps-and-their-names)) | Desfeito: {0}. |
| values of {0} · unit of {0} · steps of {0} · ends of the steps of {0} · distribution of {0} · observation of {0} (steps, after *Undo* in the menu) | valores de {0} · unidade de {0} · passos de {0} · fins dos passos de {0} · distribuição de {0} · observação de {0} |
| Give {0} states? · Give it states · Keep the number · Its limits and its distribution go away. | Dar estados a {0}? · Dar estados · Manter o número · Os limites e a distribuição são apagados. |
| Change {0}? · Change and remove them · Keep it as it is · {0} has no value below {1}. · {0} has no value above {1}. | Mudar {0}? · Mudar e apagar · Manter como está · {0} não tem valor abaixo de {1}. · {0} não tem valor acima de {1}. |
| {0} is a number now. · {0} goes from {1} to {2} now. · {0} has {1} steps now. | {0} agora é um número. · {0} agora vai de {1} a {2}. · {0} agora tem {1} passos. |
| the highest · the lowest · the average · the sum · The highest {0} | o maior · o menor · a média · a soma · O maior {0} |
| when there is no {0} | quando não há {0} |
| Its state goes away: {0}. · Its values go away: the entities of {0}. · {0} has only whole numbers. | O estado é apagado: {0}. · Os valores são apagados: as entidades de {0}. · {0} só tem números inteiros. |
| These tables use it and need a look: {0}. · {0} and {1} more | Estas tabelas usam o nó e precisam ser conferidas: {0}. · {0} e mais {1} |
| The values of {0} now: {1}. · The unit of {0} is {1} now. · {0} has no unit now. | Os valores de {0} agora: {1}. · A unidade de {0} agora é {1}. · {0} agora não tem unidade. |
| {0} has only whole numbers now. · {0} can have decimals now. | {0} agora só tem números inteiros. · {0} agora pode ter casas decimais. |
| Until you choose a type, the node stays a number. · A number in this MFrag has no type. | Até você escolher um tipo, o nó continua sendo um número. · Um número neste MFrag não tem tipo. |
| Type a value inside the limits: {0}. · {0} is in the list already. · No value yet. | Digite um valor dentro dos limites: {0}. · {0} já está na lista. · Nenhum valor ainda. |
| A step of {0} always ends at {1} now. · {1} is no longer an end that {0} always has. | Um passo de {0} agora sempre termina em {1}. · {0} não tem mais {1} como fim fixo de um passo. |
| {0}, in {1} cases (*Normal, in 2 cases*) · Distribution of {0} · The distribution of {0} is in the model now. | {0}, em {1} casos · Distribuição de {0} · A distribuição de {0} agora está no modelo. |
| There are no two whole numbers between its limits. | Não há dois números inteiros entre seus limites. |
| Its distribution uses a normal, which gives numbers with decimals. | Sua distribuição usa uma normal, que dá números com casas decimais. |
| A step always ends at · for {0} · {0} stays while the table of {1} compares with it. | Um passo sempre termina em · para {0} · {0} fica enquanto a tabela de {1} comparar com ele. |
| The other steps are chosen when you ask a question, where the values are likely. A number that was observed needs no steps. | Os outros passos são escolhidos quando você pergunta, onde os valores são prováveis. Um número observado não precisa de passos. |
| From {0} to {1}. (below the field *Value*) | De {0} a {1}. (abaixo do campo *Valor*) |
| {0}: doesn't fit {1} · {0}: isn't a whole number (*Visits(R1) = -3: doesn't fit 0 or more* · *Visits(R1) = 2.5: isn't a whole number*) | {0}: não cabe em {1} · {0}: não é um número inteiro |
| For a reading that can be wrong, make a node for it, as {0} is for {1}. | Para uma leitura que pode estar errada, crie um nó para ela, como {0} é para {1}. |
| observed · Add an observation… | observado · Adicionar observação… |
| Most of the answer is in one step, {0}. With more steps it gets closer. · Use {0} steps | A maior parte da resposta está em um só passo, de {0}. Com mais passos, ela fica mais próxima. · Usar {0} passos |
| The evidence of {0} is uncertain, and that isn't possible in a network with a number. · Show the evidence | A evidência de {0} é incerta, e isso não é possível em uma rede com um número. · Mostrar a evidência |
| What helps: a node for the reading, with a table that says how often it is wrong. | O que ajuda: um nó para a leitura, com uma tabela que diga com que frequência ela erra. |
| With this, a question whose network has a number can't be answered. | Com isto, uma pergunta cuja rede tem um número não pode ser respondida. |
| Its formula uses {0} numbers that nobody observed: {1}. | Sua fórmula usa {0} números que ninguém observou: {1}. |
| What helps: observe one of them, or give {0} {1} steps in place of {2}. With fewer steps, the answer is less close. Undo brings the {2} back. | O que ajuda: observar um deles, ou dar {1} passos a {0} no lugar de {2}. Com menos passos, a resposta fica menos próxima. Desfazer traz os {2} de volta. |
| Undo brings the {0} back. (below *With more steps it gets closer.*) | Desfazer traz os {0} de volta. |
| When there is none · Say what {0} is when there is no {1} | Quando não há nenhuma · Diga quanto vale {0} quando não há {1} |
| {0} finds more than one {1}: {2}. This node can use only one. | {0} encontra mais de uma entidade do tipo {1}: {2}. Este nó só pode usar uma. |
| The answer and its parents · Everything the answer depends on · All nodes | A resposta e seus pais · Tudo de que a resposta depende · Todos os nós |

Counts use plural forms (*1 observation, 2 observations*; *1 observação, 2 observações*).

**One word for one thing,** in all of UnBBayes' new designs: *evidence* and *observation*, not *finding*; *arc*, not *edge*; *ask* and *question*, not *query* or *run*; *beliefs*, not *results*;
*save as picture*, not *export image*. The full list is in the [Core 5.0 spec](core-5.md#words). The Portuguese query panel:

![After: the query panel in Portuguese](../assets/design/mebn-editor-2/light-pt/05-query.png#only-light)
![After: the query panel in Portuguese](../assets/design/mebn-editor-2/dark-pt/05-query.png#only-dark)

## Accessibility

- Every control has a visible word, or an accessible name equal to its tooltip.
- **Tab** goes header, side bar, tool bar, canvas, inspector. On the canvas the arrow keys move between nodes and **Enter** puts the
  focus in the inspector. **Esc** closes the query panel, then the inspector.
- A finished or failed query is announced through the status line's accessible text.
- Nothing is told by colour alone.
- **A number's fields** have the word above them as their name, with the unit: *Highest, in °C*. The reason below a wrong field is part of its description and is read when it appears. ≈ is read as *close, not exact*, and a curve as its sentence: *Average 28.0 °C, 9 of 10
  cases between 26 and 30 °C*.
- **Fields, lists, check boxes and radio buttons** have an outline of at least 3:1 (3.6:1 in light, 3.5:1 in dark). The theme gives 1.4:1 and less today; Core 5.0 sets it for the whole program.

## Done when

- A new user builds a two-node MFrag, loads evidence and asks a question from the tutorial alone, without using a tooltip.
- The StarTrek query on this page gives the same probabilities as MEBN 1.x.
- The PR-OWL 2, PR-OWL 2 RL, MEDG and triplestore module tests pass, and those plug-ins load in the new editor.
- A plug-in that hasn't moved still works in the classic editor, and the new one says so once.
- Closing the window during a query frees it once the engine ends.
- A test shows that no knowledge base call runs on the interface thread during a run.
- Every screen here has a light and a dark capture, painted with `printAll`, that matches it, and `01`, `05`, `11`, `27` and `30` also in Portuguese.
- No node covers another in any MFrag of the example models, and opening one and closing it leaves the file as it was.
- With twelve placed nodes and two of them on one spot, the other ten don't move, unless one is in the way.
- **Evidence from a list:** a test opens StarTrek as an example, loads *One starship, distance unknown* from the list, asks HarmPotential(ST4, T1) and gets *true* 59.5%. With *Four starships around ours* instead, it is 85.0%. No
  file window opens. The test runs with an examples folder that can't be written to.
- Going from one set to another gives the same entities, observations and answers as opening the example again and loading the other set. The question comes only when something was added, removed or changed.
- Open StarTrek as an example, load a set, add the entity ST9 and load another set: after *Replace*, ST9 is gone. The same with *Save as…* before the other set: no question, ST9 and the first set stay, and the other set is added.
- **A new model:** each of the six cards opens its example, and its question gives the answer of the [table](#a-question-to-try). The test reads the table's numbers from the engine, and compares each small picture with its model.
- **The page stays:** after *Add an MFrag*, an example and a file, each is in a tab of its own, and the page is as it was. Closed with its ×, it comes back from *New* in the tool bar, from *File* and from the start page. Asked for twice, there is one page. Closing it, or the program with only it open, asks nothing.
- A model whose last MFrag was deleted has the small card, and *Undo* brings the canvas back.
- The page opens as fast as the small card did, within 50 ms on the same machine, and reads no model. Without the internet everything works except the two links.
- With a Core that doesn't have the part, *New* opens an empty model with the small card, and nothing fails.
- **The full MTheory:** StarTrek and Hepar II open with no frame and no node covering another, wide and tall, with each box ticked and empty. The frames have the same places in English and Portuguese. *Print…* gives one page with the whole drawing. *Only the selected MFrags* with the four of picture 40 gives names of 6 points or more, *Show all MFrags* then puts every frame back, and the file doesn't change. Their saved pictures, PNG and PDF, are attached to #4745, and are the same from the dark theme. In each of them, and on the printed page, the margin is empty on all four sides, for the cards too.
- A tick in *Show* that pushes a frame with a saved place, then *Save*: the file has the place that the person chose. Without the tick the frame is back.
- `StarTrek.ubf` with the corrected places: only places differ, and a test gets the same answers as before.
- A test saves a model with moved frames and opens it again, here and with the last MEBN 1.x: the older one opens it as if the line weren't there.
- The PDF opens in a PDF reader and in LaTeX, and shows what the PNG shows; a test compares the two for all seven examples. The number of points in the status line is right for a page 16.5 cm wide.
- The tutorial (#2885) has a step *A picture of your MTheory for a paper*, in English and Portuguese.
- A test reads every `examples.json` in the repository: each file of evidence is there, loads without a line left out, and has a name and a line in both languages. Every evidence file next to a listed example is in the list.
- The starter tutorial (#2885) loads the evidence from the list.
- After any load, no node has two values for the same entities, and each line that wasn't loaded is in the list. The tests have a true/false node and a node with states, each with another value than the model's and with two values inside
  the file, and one line for every other reason in the list.
- A script can't be applied as a translation when its table differs or wasn't compared.
- A node with a colour of its own shows it in light and dark, also from a file saved by the classic editor, and the first colour takes it back.
- **Numbers:** a user can make *Temperature* a number, change its limits, unit, steps and ends of steps, and give it states again, with the keyboard alone. After each of these, one Undo gives back the same file, byte for byte, and the same observations, and Redo gives
  the change again.
- `ServerRoom` with *Reading(S3) = 29.3* gives what the pictures show: 28.0 °C, 26 to 30 °C, and *broken* ≈ 72.7%. The network drawn has the arcs of the model and no helper node, also with an observed number between two others.
- With uncertain evidence on *Cooling(R1)*, a question about *Temperature(R1)* stops with the sentence above, and *Show the evidence* leads to it.
- Each number is written as the language writes it, and *29,3* and *29.3* are the same observation in both languages.
- Each interface pull request has the designer's `Design: ok`.
- **Undo:** for each step in [the table](#the-steps-and-their-names) and every example model, Undo gives the same model and the same saved file as before, and Redo the same as after the step. For deleting, a question gives the same answer as before. A state that was new to the model is gone from it after Undo.
- No question says *Undo brings everything back.* for a change that Undo can't take back, and none says *This can't be undone.* for one that it can.
- Undo after a change in another MFrag shows that MFrag, with what came back selected.

## Decisions taken here

| # | Decision | Instead of |
|---|---|---|
| D1 | Keep the literature's shapes; variables become teal pills, and conditions keep the green house (Rommel, 2026-12-23) | One card style for every kind, which loses what MEBN readers know |
| D2 | The query is a panel beside the canvas | A dialog, which hides the MFrag you are asking about |
| D3 | Beliefs open on the answer and its parents | The whole network, which hides the answer |
| D4 | Names that aren't in the knowledge base stay allowed, with a note | A closed list, which would remove something users can do today |
| D5 | *Cancel* only where the algorithm can really be stopped; *Stop waiting* elsewhere | One button that promises more than it does |
| D6 | The Map opens with MFrags as cards, with their resident nodes; inputs and conditions on request. **Changed on 2026-12-29, at Rommel's request (#4745):** today's view, which draws every node of every MFrag, is a second choice beside the cards, not gone | Only one of the two: the cards show how MFrags depend on each other, the full MTheory is what papers show |
| D7 | Editing pauses during a query | A copy of the model and knowledge base, which plug-in storage and external knowledge bases rule out |
| D8 | New extension points; the classic editor stays for 2.x | An adapter that would have to be today's window |
| D9 | Nodes that are too close move apart when the MFrag is shown, and the file changes only on *Save* | Leaving them, which hides names; or writing new places to the file just by opening it |
| D10 | *Arrange* is a button you press; only an MFrag where more than half of the nodes share a place is arranged by itself | Arranging every model, which would undo the places its author chose |
| D11 | A node's own colour changes its fill, not its line | Colouring the whole node, which would hide its kind |
| D12 | A load asks once when values differ, and never keeps two | Letting the file win in silence, or an answer for each line |
| D13 | A translated script needs *Apply*, and only the same table can be applied. One that couldn't be compared can't | Translating a model when it opens, or letting a script through after a question |
| D14 | A number has Core's lines and words, with arguments | A second editor for the same thing |
| D15 | A number is observed in the model, and the question is asked again | A field in Beliefs, which would count the whole step and give another answer than the same value in the evidence |
| D16 | One wide step: twice as many steps | Core's *Add steps there*, which sets ends at fixed values. In a model they would hold for every room, and be right for one. Steps that Core adds by itself (#3439) stay on its copy |
| D17 | Undo brings back the observations too | Undo for the node alone, which would leave the evidence poorer than before |
| D18 | An example's evidence is a list of names, and one set takes the place of another, until the model is saved as the user's own | Adding the second to the first, which mixes two situations; or file names, which say nothing to someone who didn't make them |
| D19 | *New MTheory* is a page like the start page, in a tab of its own that stays and can be closed. **Changed on 2026-12-29, at Rommel's request (#4747):** it was in the place of the canvas and went with the first MFrag | The page in the place of the canvas, which is gone when someone wants a second example; a MEBN part of *Start*, which everybody would see, also those who never build an MTheory; or the small card alone, which shows nobody what a model looks like |
| D20 | The question to try fills *Ask* in, and the user asks | Asking at once, which shows an answer but not how to ask |
| D21 | The full MTheory places its frames to fill a page, by the best of four orders, and can't be edited | The model's own order alone. It is one of the four, so the result is never smaller in the shape that is wanted, and the tree finds an MFrag anyway |
| D22 | The PDF is written by a small class of our own | A library, for a drawing of shapes and words; or SVG, which LaTeX doesn't take as it is |
| D23 | The question before deleting stays, and ends with *Undo brings everything back.* | No question once Undo exists. A deletion can break tables in MFrags that aren't on screen, and a later action without Undo would make it final |
| D24 | Adding a node and naming it are two steps | One step, which would take the node away when only its name was wrong |
| D25 | An action without Undo empties the list, and the status line says so | Keeping the earlier steps, which may no longer fit the model; or emptying it in silence, as today |

## About the pictures

They are painted off screen by `tools/design-mockups/MebnEditor2Mockups.java` on `DesignKit.java`, the parts every module's
mockups share. The model, findings and probabilities are what UnBBayes 4.50.0 with MEBN 1.23.0 gives for `examples/mebn/StarTrek`
with `KnowledgeBase_Situation1.plm`; `17` is painted by `CoreFamilyMockups.java`, and its beliefs after the added
observation come from the same network. In `07` and `31`, the files are made up. The small pictures in `11` and `33` are drawn by `MTheoryMockups.java` from the example models: `mtheories.txt` has every node, place and arc, as MEBN reads them. `34` to `41` come from it too, and `36`, `37`, `40` and `41` are the saved pictures, with fewer colours to keep this page light. `42` to `44` delete *CloakMode* from the same StarTrek model: the tables and input nodes in the question are the ones that MEBN names. Picture `30` leaves out the question to try, which would stand above the list of nodes. In `32`, the open MFrag comes from it as well, at 76%, and *true* 85.0% is the engine's answer to its question. In `20`, two observations were changed to make them differ from the file. In `21`, the new script was translated by hand by the design note's rules, because the translator doesn't exist yet, and
the 419,904 numbers are 4 states × (6 species × 3 kinds of harm)⁴. `22` is the example of the numeric nodes page, for any machine.
`23` to `29` are painted by `MebnNumberMockups.java` and show `examples/mebn/ServerRoom`. The answer in `27` is that of MEBN 1.26.0 on UnBBayes 4.53.0, with *Reading(S3) = 29.3* added. The numbers in `28` are the engine's, for a table with the average of five readings.
The states in `24` and the end at 25 °C in `25` are made up. The plug-in screens use `VehicleIdentification` and MEDG's `fisher.ubf`. Node positions
were adjusted, and the elapsed time is illustrative. The mockup code reports any two nodes that are less than 16 px apart.
