# Core 5.0 windows: UX spec

**Status:** Approved on 2026-12-23: the direction and the closed list by Rommel, the page by the Uber TL — **Issue:** #1768 — **Updated:** 2026-12-29 (the start page's examples and their small pictures, [#4513](https://github.com/UnBBayes/unbbayes/issues/4513)) — **Owner:** Org · Product designer

**Context.** Core is the main window of UnBBayes and its editor for *Bayesian networks*: nodes, the arcs between them,
and a probability table for each node (*conditional probability table*, CPT). Compiling a network calculates what to
believe about every node, and observations (*evidence*) change those beliefs. Rommel asked for a new design of the whole
product, and for this part to ship with Java 21 in Core 5.0
([decision](https://github.com/UnBBayes/unbbayes/issues/1508)).

**Goal.** Someone who opens UnBBayes for the first time opens an example, observes something and understands what
changed, without a manual. Someone who has used it for years finds every function.

**In short:** a start page; one tool bar with words; open files as tabs; *Model* and *Beliefs* as two views of the same
network; the selected node's details on the right; full names on the nodes; one bar colour that never says good or bad.

**Scope.** Core's own windows only, as the [closed list](#the-closed-list) below. Plug-in windows keep working unchanged
and get their own pages. File formats, algorithms and results don't change.

## What Rommel decided

Rommel answered all five questions with *Yes to all* on 2026-12-23
([#1768](https://github.com/UnBBayes/unbbayes/issues/1768#issuecomment-8010746238)).

| # | Question | Decision |
|---|---|---|
| 1 | Is this the direction for Core 5.0? | Yes, with the independent review's fixes. It is the same layout as the MEBN editor 2.0 |
| 2 | Open files as tabs, instead of windows inside the window? | Yes. *Tile* puts them side by side, and it stays in the *Window* menu with *Cascade* |
| 3 | One colour for the belief bars, with the most likely state in blue? | Yes. Green then means only *you observed this* |
| 4 | Until a decision is made, what do the nodes after it show ([#627](https://github.com/UnBBayes/unbbayes/issues/627))? | What follows from the best choice, and they say so. In 5.0 if its calculation is ready and tested in time, otherwise in 5.1. Until then: no numbers, only *Decide Seismic test? first* |
| 5 | Is the closed list right? | Yes, these nine parts. A new idea goes to 5.1 |

## The closed list

**The list is closed.** Core 5.0 has these nine parts and no others. A new idea goes to 5.1. The second table still opens from the
new menus in 5.0, as today's windows in the new colours. The last column is what the Uber TL found can be built in time.

| | In Core 5.0 | What ships in 5.0 |
|---|---|---|
| 1 | **Main window:** menus, one tool bar, tabs, status line | All of it, without *Search commands…* |
| 2 | **Start page:** new, open, recent files, examples | All of it, with the small pictures of the networks if they are ready in time: see below |
| 3 | **Network, Model:** node list, tools with words, canvas, the node's panel | Arcs stay straight, and every node keeps its words at any zoom |
| 4 | **Probability table** under the network, also for decisions and utilities | All of it, without *Open large* |
| 5 | **Network, Beliefs:** evidence, node list, cards, what the evidence changed | All of it. This is the reason for the release |
| 6 | **Decisions:** expected values on the network | All of it, with what follows from the best choice: its calculation is in Core, with tests ([#3044](https://github.com/UnBBayes/unbbayes/pull/3044)). Four fixes come first: see [Risks](#risks) |
| 7 | **Uncertain evidence** in the node's panel | Today's dialog, opened from the panel |
| 8 | **Options** | Today's options, regrouped, with one line that explains each method |
| 9 | **The menus** *File*, *More* and *List* | All of it: this is where the old buttons went |

**Two optional extras.** They never hold 5.0. What isn't ready when the first release candidate is cut comes in 5.1.

- **The small pictures of the networks** on the [start page](#start-page). Rommel added them on 28 December 2026
  ([decision](https://github.com/UnBBayes/unbbayes/issues/2992#issuecomment-8177144499)); it is [#4513](https://github.com/UnBBayes/unbbayes/issues/4513).
- **Arcs that curve around nodes,** if phases 1 to 4 of the [plan](#plan) are merged and the tests in [D5](#how-it-is-built) pass.

| In Core 5.1 | In 5.0 |
|---|---|
| *Open large*: a wide table in the whole window, one case on each line | The table scrolls; *Use paged CPTs* stays in Options |
| *Show only its neighbours* | *Show only some nodes…* opens today's filter |
| *Print…* and *Save as picture…* as one window each, with a preview | The choice of network or table comes first, then today's windows |
| *Search commands…* | Not there |
| Arcs that curve around nodes (an optional extra, above) | Straight arcs, and the selected node's arcs in blue |
| Marks and chosen names below 40% zoom | The whole network at a size that fits. The filter brings a node into view |
| Uncertain evidence as a grid, with its effect before you apply it | Today's dialog, opened from the panel, and the word *uncertain* on the node |
| *Compare*: the differences between two tabs | *Open a copy*, then *Tile* |
| *Groups of nodes…*, *Test its accuracy…*, *Canvas size…* | Today's windows |
| *How it was calculated…* | Today's log window |
| *Junction tree*: sizes, groups and their nodes | Its tab, with today's drawing |
| Gallery, about, warnings on opening, plug-in problems | Today's windows |

**Not on either list:** the Assistant has [its own page](assistant.md) and comes in 5.1. The [junction tree](#the-junction-tree) and the panel
for continuous nodes keep today's drawing and controls in 5.0; only their place is new. Every plug-in window
keeps its design until its own page. Asking before closing an unsaved network (#2908) and *Open example* (#2905) ship
earlier, on 4.x.

## Today

![Before: UnBBayes 4.x with nothing open](../assets/design/core-5/light/before-empty.png#only-light)
![Before: UnBBayes 4.x with nothing open](../assets/design/core-5/dark/before-empty.png#only-dark)

| Task | What is wrong today |
|---|---|
| Start | An empty area. Nothing says what to do |
| Find a tool | About 20 small icons without words in the network window, and seven bars around it |
| Read the network | Nodes show their short names (*X*, *D*), cut when they are longer |
| Edit a table | A strip above the network that pushes it down |
| Read a result | A high probability is green even when it is bad news. Nothing shows what the evidence changed |
| Open a large network | *Pathfinder*, with 135 nodes, opens on an almost empty corner |

## Rules for the whole window

**Numbers.** One decimal. *0.0%* and *100.0%* are only for exactly 0 and 1. What would round to them shows as *<0.1%* and
*>99.9%*. The engine rounds near 1, so a value within 0.000001 of 1 counts as 1. Near 0 there is no such allowance: only 0
is *0.0%*. Each state shows its own number from the engine, never 1 minus the others, because the engine can hold an observed state as 0.99999994 while the other one is exactly 0. Until [#2923](https://github.com/UnBBayes/unbbayes/issues/2923) is fixed, a very improbable state can also show
*0.0%*, because the engine loses it. A percentage always has its state beside it: *no 55.6%*. *Options › Nodes and names* sets the decimals, from 0 to 4.

A value that can't be a probability is a mistake, and it has to be seen: *150.0%* shows as it is, never cut to 100. Just
outside, where rounding would hide it, it is *>100.0%* or *<0.0%*. One that isn't a number shows as *?*, and a screen reader says *not a number*.

**When a change counts.** One rule for Core and the MEBN editor:

- One value counts at once, and **Undo** takes it back: a table cell, a name, a state, an observation.
- What needs several values before it makes sense has **Apply**: uncertain evidence and scripts.
- A dialog has **OK** and **Cancel**.

**Undo** covers *Model* and *Beliefs*, and its tooltip names the step: *Undo: observe Dyspnoea? = “yes”*. **Clear evidence**
is one step, so one undo brings all of it back.

**Undo goes to where the step was made, and takes it back there.** There is one list of steps for both views.

| You are in | The last step | One press of **Undo** |
|---|---|---|
| *Beliefs* | an observation, or *Clear evidence* | takes it back, and the beliefs update. With *Update while I work* off, the old beliefs stay, with **Update** above them |
| *Beliefs* | an edit in *Model* | shows *Model* with the edited node selected and in view, and takes the edit back. It doesn't compile |
| *Model* | an edit | takes it back |
| *Model* | an observation | takes it back first, then shows *Beliefs*, which compiles if it has to |

- When the view will change, the tooltip says so: *Undo in Model: change the table of Dyspnoea?* **Redo** follows the same rule.
- An edit and the observations it dropped are one step. Undoing the removal of a state brings back the state, its row in the table and the observation.
- Compiling and changing the view aren't steps. Observations don't change the file, so they put no dot on the tab.

## Start page

![After: the start page with recent files and examples](../assets/design/core-5/light/01-start.png#only-light)
![After: the start page with recent files and examples](../assets/design/core-5/dark/01-start.png#only-dark)

- It is the first tab and stays there. It has no ×, and ⌘W doesn't close it.
- *Other kinds of model…* lists what the plug-ins can create. Its last line, *More plug-ins…*, opens [the plug-in manager](plugin-manager.md), so it is there also when no plug-in is.
- Recent files show their whole path as a tooltip, because a long name is cut in the middle. A file that no longer exists stays in grey, with *Remove from the list*.
- A file dropped anywhere on the window opens in a new tab.
- Examples open in *Beliefs*, so the first thing a new user sees is an answer. They are copies, by the rules of [#2905](https://github.com/UnBBayes/unbbayes/issues/2905#issuecomment-8008073232).

> **31 December 2026, in review:** the six examples become nine, in groups by what they teach, and *Open example…* and
> *Open from gallery…* become one window. The new page, its pictures and its words are in [Examples](examples.md#the-start-page)
> ([#5134](https://github.com/UnBBayes/unbbayes/issues/5134), [#5137](https://github.com/UnBBayes/unbbayes/issues/5137)). Until
> Rommel has said yes to it, the program stays as described here.

**The six examples,** in this order. They are the first six of UnBBayes' own list of examples (`release-examples/examples.json`), so *Open example* has the same order. The others follow as they are today.

| Example | Why it is here |
|---|---|
| Chest clinic | The one to start with: small, and one observation changes a lot |
| Oil wildcatter | The smallest one with decisions |
| Car buyer | Three decisions, one after the other |
| Alarm | A medical network of medium size |
| Mildew | Two decisions, and a cost and a gain that are apart |
| Pathfinder | Shows how large a network can be. It is the last, because its names can't be read before you zoom in |

*Machine temperature* and *Wet grass* have four nodes each, so their pictures would say little. They stay in *All examples…*. The names and the sentences come from the list. Alarm's loses *37 nodes*, because the card already says it: *What is wrong with a patient under anaesthesia?* · *O que há de errado com um paciente anestesiado?*

**The small picture** is the network itself: every node where its file puts it, in the shape and colour of its kind, and the arcs as thin lines without arrowheads.

- It fills the card's width, is 185 px high at 100%, and larger with the rest of the page, and has the canvas' colour behind it. The network is stretched to fill it, with a margin, so no node is cut.
- The more nodes, the smaller they are: 18 px wide up to 20 nodes, 10 px up to 60, and 6 px above that.
- The places are those written in the file, not those after opening it. Some nodes of *Car buyer* have a coordinate of 0. UnBBayes moves such nodes when it opens the file, and then two of them stand almost on each other.
- It has no names and no tooltip, and nothing in it can be clicked: the whole card is one button, as without it. A screen reader reads the card's name, sentence and number of nodes, and not the picture.
- **Opening the window takes no longer than before.** No example file is read for it: *Pathfinder*'s alone has 1 MB. The places, the kinds and the arcs stand in `examples.json`, so the pictures are there at once.
- It changes with the theme at once.

| State | What it shows |
|---|---|
| First use | No *Recent* part |
| No examples installed | The right side shows *No examples are installed* and *Open from gallery…* |
| An example without a small picture, or with one that can't be read | Only the words, and no error. Beside cards with pictures, its place stays empty in the canvas' colour, so the names stand in one line. A row without any picture is low, as it is built now |
| Narrow window | Two cards beside each other, then one. The page scrolls |

## A new network

![After: a new network, with one card that says how to start](../assets/design/core-5/light/18-empty.png#only-light)
![After: a new network, with one card that says how to start](../assets/design/core-5/dark/18-empty.png#only-dark)

- The card goes away with the first node, and comes back when the network is empty again. Until there is a node, **See beliefs** is off.
- *Chance* is ready after **Add a node**: a click on the canvas places *Node 1* with the states *yes* and *no*, half and half, and its name is selected, ready to type.
- **A new node's name is its full name.** For *Rain?*, the short name `Rain` is made from it, or `Rain_2` when there is one already. A name without Latin letters or numbers, such as *雨*, keeps the short name `Node_1`. It is the same for a decision and a utility.
- **Without a mouse:** with a node's tool chosen, Enter on the canvas places the node in the middle of what is visible.
- With no arcs, the last line of the node's panel says *Draw an arc from what influences it.*

## Editing: Model

![After: the Chest Clinic network in Model, with a node selected](../assets/design/core-5/light/02-model.png#only-light)
![After: the Chest Clinic network in Model, with a node selected](../assets/design/core-5/dark/02-model.png#only-dark)

| Part | Rules |
|---|---|
| **Tabs** | One for each open file. A dot before the name means unsaved changes. ⌘W closes, ⌃Tab goes to the next. When they no longer fit, a menu at the end lists the rest |
| **Model · Beliefs** | *Beliefs*, or **See beliefs**, compiles first when it has to. The button's tooltip says *Compile the network and show its beliefs*. If the network can't be compiled, the view stays on *Model* and says why above the canvas |
| **Node list**, left | 252 px, can be resized or hidden. It grows by itself up to 340 px when its tabs need it, and can't be made narrower than 180 px. ⌘F puts the cursor in the filter, which looks in names and short names. Choosing a node brings it into view. The order is *As on the canvas*: top to bottom, and left to right in each row |
| **Tools** | *Select* is active again after one node is drawn; a double-click on a tool keeps it on. It is the same after one arc. Space on a chosen tool keeps it on too, and Esc puts it down. A plug-in's nodes come after *Utility* |
| **Canvas** | The full name, with the states below it. A file opens at a size that fits the window, never above 100%. Scroll bars show only when there is more to see. A network that is narrower than the window stands at the left, also after *Fit* |
| **Node panel**, right | 284 px, can be resized or closed. It can't be made narrower than 240 px. With nothing selected: the network's name, its size and its notes |

**An empty list says why.** A network without nodes shows *No nodes yet.* and no filter. A filter that finds nothing shows
*No nodes match "zzz"*, with what was typed, as *Open example* does.

**Names.** A node shows its label from the file, or its short name when it has none. A default name left behind by a
rename, such as *C0* on the node *Safety*, counts as none on the screen, and the file keeps it. A long name goes to a second line,
then ends in "…", with the whole name as tooltip. **Opening a file never moves or saves a node's size:** a node whose
larger box would touch another keeps its old size. *View › Names on nodes* has *Full names* and *Short names*. They replace
*View Description* and *View Name* of the canvas menu.

**The nodes.** A chance node is a box with rounded corners, a decision a rectangle and a utility node a diamond, each
with the outline and the light fill of its kind; an explanation node is grey. The name is bold, and under it stands a
second line in the muted colour:

| Node | Second line |
|---|---|
| Chance | Its states in the order of the file: *yes · no* |
| Decision | Its options, in the same way |
| Utility | Nothing. The name stands in the middle |
| A number | Its scale, *0 to 200 °C* |

- **All of the states, their number (*77 states*, *5 options*), or nothing,** the first that fits on one line. The states are never cut.
- **Names first:** every node gets the box its name needs, and only then do boxes grow for the second line, in the order of
  the file, up to 190 px, on the screen only and never onto another node. The name may take two lines; then the states are left out if there is no room.
- **Bold never costs a name:** where only the bold name would be cut, it stays plain. The same in the list of nodes.
- **In a diamond the name stays inside the outline that is drawn:** bold where the box has the room for it, else plain.
- **Room beside the second line:** boxes grow for 8 px on each side; 4 px only where a neighbour or the 190 px leave no more.
  All of the states with 4 px go before their number with 8.
- **With *Full names* off,** the short name has the same second line.
- **A plug-in's own kind of node** shows its states if it has any, else nothing.
- **While a node is dragged,** no box changes its size.
- **A colour that the user chose,** any other than the default of the node's kind, fills the box. The outline keeps the colour of the kind, and both lines take the readable text colour.
- The selected node has a blue outline and a ring.

**The selected node's arcs are blue,** in *Model* and in *Beliefs*. With several nodes selected, the arcs of all of them are. Only the screen shows it: printed pages and saved
pictures keep the arcs' own colours, and nothing in the network changes.

**An arc under the mouse** gets 1 px thicker and keeps its colour. It is one pixel of the screen at every zoom, because large networks open small. Blue already means *an arc of the selected node*.

**The eight handles of a selected node** show only while the mouse is over that node or over a handle, and while its size is being dragged. Otherwise they cover the heads of its arrows. The outline shows that it is selected.

- *Over that node* means its whole rectangle, because the corner handles of an ellipse or a diamond stand outside the shape.
- With several nodes selected, only the one under the mouse shows its handles. Dragging one changes the size of all, as today.
- On a touch screen, the tap that selects a node also shows its handles.
- **A selected arc has no handles.** Today it has two, one of them on its arrow head, and by the code they do nothing when they are dragged. The arc is blue and 2 px thicker instead, so it looks different from the arcs of a selected node. With the mouse over it, it is 3 px thicker.

**Arcs avoid nodes (5.1, or 5.0 if there is time).** Until then arcs stay straight. An arc that passes behind a node looks as if it started there. The positions in the files make this
common, and more so in *Beliefs*, where the cards are larger:

| Network | Arcs | Behind a node in Model | Behind a card in Beliefs |
|---|---|---|---|
| asia, oil-wildcatter | 15 | 0 | 0 |
| car_buyer | 16 | 6 | 13 |
| alarm | 46 | 6 | 24 |
| Pathfinder | 200 | 87 | 124 |

(Counted with straight arcs, the positions in the files, nodes of 80 × 44 and cards 190 wide. In *Beliefs*, [cards that would touch get other places](#where-the-cards-stand), so fewer arcs pass behind one there.)

- An arc is straight, unless it would pass behind a node that isn't one of its ends. Then it is one gentle curve around that node, on the shorter side, at least 12 px away.
- If neither side is free, it stays straight.
- Arcs are straight while a node is being moved, and below 40% zoom.
- Only the drawing changes. The nodes keep their positions, and the file stays the same.

![After: the states and the appearance of a node, in its panel](../assets/design/core-5/light/06-states.png#only-light)
![After: the states and the appearance of a node, in its panel](../assets/design/core-5/dark/06-states.png#only-dark)

**States and appearance.** *Edit…* opens the part in place. Removing a state deletes its row in the table; undo brings
both back. The last state can't be removed. Colours are the six of the palette or any other. A colour of the user's own is
used only while its text stays readable; if not, the text turns black or white.

## The probability table

![After: the table of a node under the network](../assets/design/core-5/light/03-table.png#only-light)
![After: the table of a node under the network](../assets/design/core-5/dark/03-table.png#only-dark)

- *Edit table*, or a double-click on a node, opens it under the network. It stays open for the next node, and the line above it can be dragged.
- Typing a number in a node with two states fills in the other one. With more states, or after a paste, a column may be left that doesn't add up. See below.
- **Fill** has [today's three functions](#fill).
- It shows the node that was selected last. A click on the empty canvas leaves it as it is. It closes with ×, with Esc, and when its node is deleted. In *Beliefs* it is hidden, and it is there again on the way back.
- It opens as high as its rows need, up to half of the window. A higher table scrolls, and the names of the parents stay at the top. The height that the user drags stays until the window is closed.
- A plug-in's tabs stand on the title line, before **Fill**. When a tab needs more height than there is, the table's area grows to fit it, up to half of the window.
- What is wrong stays marked in the table, and the title line says it. No message box.

![After: a table whose third column adds up to 0.9](../assets/design/core-5/light/19-table-error.png#only-light)
![After: a table whose third column adds up to 0.9](../assets/design/core-5/dark/19-table-error.png#only-dark)

**A column that doesn't add up to 1** keeps its numbers, with an outline, its total in the warning colour, and *! Column 3
adds up to 0.9* on the title line and in the node's panel. **Make it add up to 1** divides the column by its total. The
network can be saved like this. **See beliefs** then stays on *Model*, opens this table and shows the column. Text that
isn't a number isn't accepted: the cell goes back to what it was, and the title line says why.

**When it doesn't compile because of this,** the line above the canvas says so and has a way out ([#4250](https://github.com/UnBBayes/unbbayes/issues/4250)): *Not compiled: 5 columns in 3 tables don't add up to 1*, with **Make them add up to 1 and compile**. With one table it is *5 columns don't add up to 1*. The table that opens is the first with a column
that only the user can correct, or else the first with a marked column. A table that is open already and is wrong itself stays open, as in the picture. So the line needs no *Show the table*, which today's window has. The button changes numbers that the user typed, so it is never the default button, and the line's tooltip says what it does: it divides each of these columns by its total, a column of zeros gets the same probability for every
state, and Undo brings the numbers back. It is one step. A table with a negative number, or one that isn't a number, has no such button: *Not compiled: a table needs correcting*.
The line goes away with the next change to a table, when the network compiles, or with Esc.

![After: the network didn't compile, because of three columns in two tables](../assets/design/core-5/light/29-not-compiled.png#only-light)
![After: the network didn't compile, because of three columns in two tables](../assets/design/core-5/dark/29-not-compiled.png#only-dark)

- **The two buttons do different things, and their words say so.** The one above the canvas corrects every table *and compiles*, and *Beliefs* opens. **Make it add up to 1** on the title line corrects only the table that is open, and *Model* stays.
- **When only the open table is wrong,** the title line has the reason without its button while the line is there. Otherwise two buttons would offer the same.
- **The list marks each table that has to be corrected** with **!** in the place of the short name, as long as it is wrong, not only while the line is there. The tooltip has the reason, and a screen reader reads it with the node's name.
- **See beliefs isn't blue while the line is there,** because it would only end the same way. It still works.

![After: a table with 54 columns, scrolling under the network](../assets/design/core-5/light/12-wide-table.png#only-light)
![After: a table with 54 columns, scrolling under the network](../assets/design/core-5/dark/12-wide-table.png#only-dark)

**A wide table** keeps the names of the parents and the states in place while it scrolls. The heading of a group stays in
view as long as one of its columns is.

![After: the same table in the whole window, one case on each line (Core 5.1)](../assets/design/core-5/light/13-large-table.png#only-light)
![After: the same table in the whole window, one case on each line (Core 5.1)](../assets/design/core-5/dark/13-large-table.png#only-dark)

**Every number of a wide table is there at once,** by scrolling. With *Use paged CPTs* on, the title line has today's two arrows as buttons, with the cases between them: **‹** *Cases* [1] *to 100 of 4,096* **›**, and then *Cases on a page* [100] ([#2039](https://github.com/UnBBayes/unbbayes/issues/2039)). Both numbers in [ ] are fields, as today:

- **Go to any case:** type its number in the first field, and Enter opens the page that has it. A number that is too large opens the last page.
- **Cases on a page:** 100 to begin with. The user's number is remembered for all tables. Today both fields count cells, 32 to begin with, so with two states a page has only 16 cases.
- **⌥← and ⌥→** turn the page, as today (Alt on Windows and Linux). The arrows are called *Previous cases* and *Next cases* for screen readers. Enter and Tab go on to the next page after the last cell of a page.
- The number of a marked column counts from the start of the table, not of the page. **See beliefs** and the list open the page with the marked column.

### Typing and pasting

![After: text that is not a number was typed, and the title line says so](../assets/design/core-5/light/32-not-a-number.png#only-light)
![After: text that is not a number was typed, and the title line says so](../assets/design/core-5/dark/32-not-a-number.png#only-dark)

**No message box.** What can't be used is said on the title line, in the place of *Every column adds up to 1*, and a screen reader reads it. The sentence goes away with the next key.

| What the user does | What happens |
|---|---|
| Types in a selected cell | The number is replaced. A double-click or F2 opens the number that is there |
| Enter, or an arrow | Counts. Enter goes down, and after the last row to the top of the next column. An arrow goes to the next cell in its direction. After a double-click or F2, ← and → move inside the number |
| Tab, ⇧Tab | Counts, and goes to the next or the previous cell. After the last cell, Tab leaves the table. F6 leaves it from any cell |
| Esc | While typing, the old number is back. Otherwise it closes the table |
| Leaves the cell empty | The old number is back |
| Closes the table with ×, or clicks another node, while typing | The number counts, as with Tab. Text that can't be used is dropped, and the old number stays. Only Esc, Undo and Redo drop a typed number |
| Undo or Redo while typing | The number that is being typed is dropped, and the step is taken |
| A comma or a point as the decimal sign | Both work, in every language. The table shows the one of the language. For 1,000 and more, see [Large numbers](#large-numbers) |
| Text that isn't a number, also *50%* | Not used: *“50%” isn't a number. The cell keeps 0.8.* |
| A probability below 0 | Not used: *A probability can't be below 0. The cell keeps 0.8.* Such a number can still come from a file, and [it is marked](#the-probability-table) |
| A number above 1 | Used, because the column may hold counts that **Make it add up to 1** divides. The column is marked. With two states, the other number stays as it is, because it would fall below 0 |

**A cell shows up to four decimals, and keeps all of them.** What would round to 0 or to 1 shows as *<0.0001* or *>0.9999*. The tooltip has the whole number, and so does the cell while it is edited. A cell that was only opened keeps its number, digit for digit.

#### Large numbers

**A cell never groups the digits:** *250000*, not *250,000*. So a large number can be copied and pasted back, or typed as it is shown, and stays the same. Today a copied 250,000 comes back as 250, without a word ([#4426](https://github.com/UnBBayes/unbbayes/issues/4426)). The panel and *Beliefs* write the values of a utility in the same way.

Text from a spreadsheet can have groups. These rules are the same for typing and pasting, in every table:

| Text | In English | In Portuguese |
|---|---|---|
| *1,234.50* or *1.234,50*: both signs | 1234.5. The last sign is the decimal one | The same |
| *1,250,000* or *1.250.000*: the same sign more than once | 1250000 | The same |
| *250.000*: one point, three digits after it | 250. The point is the language's decimal sign | **Not used:** it can be read in two ways |
| *250,000*: one comma, three digits after it | **Not used:** it can be read in two ways | 250. The comma is the language's decimal sign |
| *0,250* · *12,5* · *1234,500*: can't be a group | 0.25 · 12.5 · 1234.5 | The same |

- **The sentence has both readings:** *“250,000” can mean 250000 or 250. The cell keeps 120.* For a paste: *Not pasted: “250,000” can mean 250000 or 250.*
- **The language's own decimal sign always counts as one,** also before three digits. Without that, 12.345 couldn't be copied and pasted in English. The price: *250.000* from a Portuguese spreadsheet becomes 250 in an English window. The cell shows it at once, and Undo takes the paste back.
- A group has three digits, and one to three stand before the first group. Anything else with more than one sign isn't a number: *1,23,4*.

#### Several cells

**Drag, or ⇧ with the arrows.** It is always one block; ⌘ and a click doesn't add a cell. ⌘C copies the cells with all their decimals (today only the four that show), and ⌘V pastes from the selected cell on, to and from a spreadsheet as today. A paste is one step for *Undo*. It is all or nothing:

- *Not pasted: “abc” isn't a number.*
- *Not pasted: 5 columns were copied, and there is room for 4.* Today the rest is left out without a word. It is the same for rows.
- A paste never fills in other cells. Columns that don't add up are marked.

**A state can be renamed in the table,** by a double-click on its name, as today. An empty name isn't used, and neither is one that another state of the node has: *“yes” is a state already.* Today the second one is accepted, and then an observation can't tell the two apart. States are added and removed with *Edit…* in the panel.

**A table that can't be changed,** because it is calculated from a distribution, has today's sentence on its title line. **Fill** is off, and the cells can be selected and copied. It is the same for the averages and standard deviations of a node without states (Naive Bayes on numbers): *These numbers come from the data and can't be changed here.* Today they can be typed over, but the change isn't kept.

### Fill

![After: the open menu Fill, over a table whose third column is not finished](../assets/design/core-5/light/31-fill.png#only-light)
![After: the open menu Fill, over a table whose third column is not finished](../assets/design/core-5/dark/31-fill.png#only-dark)

The menu works on the whole table, and says so in its first line. It opens right above its button, and the button stays outlined in blue while it is open. It is the same for every button with a menu. Each entry has a line that says what will happen. It is one step for *Undo*, with the name of the entry.

| Entry | What it does | It is off when |
|---|---|---|
| **Make every column add up to 1** | Divides each column by its total. A column of zeros gets the same probability for every state | Every column adds up to 1: *Every column adds up to 1 already.* |
| **Share what is left among the zeros** | In a column that adds up to less than 1, the rest is shared equally among its zeros. Other columns stay as they are | No column has both a zero and something left: *No column has zeros to fill.* |
| **Same probability for every state** | Replaces all numbers | Never |

- With one column to change, the second entry's line has its numbers: *Column 3 becomes 0.3, 0.35, 0.35.* With a decimal comma they are parted by semicolons: *A coluna 3 fica 0,3; 0,35; 0,35.* With more than 6 states it has only the column: *Changes column 3.* With more columns, it has how many: *Changes 5 columns.*
- **A column that adds up to more than 1 has nothing left to share,** so the second entry leaves it alone. Today it would get numbers below 0 there.
- A table with a number below 0, or one that isn't a number, has only the third entry. The others say *Correct column 3 first.*
- [#4116](https://github.com/UnBBayes/unbbayes/issues/4116) (a large table from a few numbers) and the functions of plug-ins come below these three, later.

### Utilities and decisions

![After: the values of a utility node](../assets/design/core-5/light/33-utility-table.png#only-light)
![After: the values of a utility node](../assets/design/core-5/dark/33-utility-table.png#only-dark)

**A utility has values, not probabilities.** The title is *Values of Payoff of drilling*. There is one row, *Value*, and no total, no check mark and no **Fill**. Every number counts, also one below zero. The line below says what they mean: *More is better, so a cost is a number below zero.* A cost that is typed as a positive number is a common mistake, and then the most expensive choice is recommended. In the panel, *Values* has the number of cases, the lowest and the highest value.

![After: the options of a decision](../assets/design/core-5/light/34-decision-options.png#only-light)
![After: the options of a decision](../assets/design/core-5/dark/34-decision-options.png#only-dark)

**A decision has options, and no numbers.** They can be renamed here, as today. The words are *Options* and *Known when deciding*, in the place of *States* and *Depends on*.

**Other nodes:** a plug-in's node shows its own panel here, with its own name in the title. A node that is a number has *Distribution*, by [its own page](numeric-nodes.md).

### A whole table in one window

**Open large (5.1)** gives the table the whole window. More than 8 cases start as lines, and the user's choice is
remembered. The filters above the parents show only some cases, and **Fill** then changes only those. It replaces the
paged tables.

## Beliefs

![After: the compiled network with three observations](../assets/design/core-5/light/04-beliefs.png#only-light)
![After: the compiled network with three observations](../assets/design/core-5/dark/04-beliefs.png#only-dark)

- **Observe:** a click on a state, on a card or in the list. Another click takes it back. The panel offers the same as a choice, for the keyboard.
    - **A double-click counts as one click,** because that is how a state is observed today. The first click acts at once. The second one is ignored, even when the list has moved under the pointer.
- **Update:** beliefs change at once. *More › Update while I work* turns that off. It starts off when compiling took more than 2 seconds, and with any algorithm but Core's junction tree, and the status line says so.
- While an update runs, the window takes no input. The wait state shows only after 0.2 seconds.
- **Not this state:** ⌘ and a double-click, as today, or a right-click on the state and *Not this state*. One click with ⌘ does nothing. The *Evidence* list shows *not no*.
- **Bars:** neutral, with the most likely state in blue. Green, a check mark and a green outline mean observed *and counted*. In the list *Evidence*, an observation that waits for **Update** has an empty grey circle instead, with the tooltip *Waits for Update*, and *not counted*. When the node's name needs that room, *not counted* is only in the tooltip. When all of them wait, the list's title says it once: *not counted yet*. Uncertain evidence has a dashed outline and the word *uncertain*, and its bars stay blue and neutral. A state that is ruled out has its name struck through, and the card has the green outline and the check mark. Its bars stay blue and neutral, because no state was observed. The sign ≈ means only [close, not exact](numeric-nodes.md#close-not-exact).
- **A long name gives way.** *uncertain* and the check mark keep their room in the title line. The card gets wider for a long name, up to its limit, and then the name is cut in the middle: *Tem cân…pulmão*. The tooltip has the whole name.
- **Cards never cover each other** when a network opens. See [below](#where-the-cards-stand).
- **Bars or a shape:** a right-click on a chance node has *Show as a shape*, and *Show with bars* on one shown that way. See [below](#one-node-as-a-shape).
- **What the evidence changed:** each state's bar, with a line where it was before any evidence. For a node with ruled-out states, the sentence names the state that changed most among the others.
- **Edit in Model** goes to the same node in *Model*. The evidence follows its node and its state, also when they get another name (#3814). If an edit removes one, the status line says which observation was dropped.

| State | What it shows |
|---|---|
| No evidence | *Click a state on the canvas to say what you observed.* **Clear evidence** is off. See [Before any evidence](#before-any-evidence) |
| Compiling, or an update that takes more than 0.2 s | *Compiling…* and a bar in the status line. After 1 second, also in the middle of the canvas. See [A long compile](#a-long-compile) |
| An observation is impossible with the others | It isn't added, and a line above the canvas says so. The beliefs stay as they were. The line goes away with the next observation, when another node is selected, or with Esc |
| The algorithm has no answer for this evidence | **?** in place of each probability, without a bar, and *No answer for this evidence.* in the status line. The tooltip names the node. Decisions have [their own reasons](#impossible-evidence) for a **?** |
| Sampling stopped before all samples were drawn | The beliefs show, and the status line says *Sampling stopped after 60 seconds, with 1,234,567 of 3,000,000 samples* in the place of the calculation's time ([#4259](https://github.com/UnBBayes/unbbayes/issues/4259)). Its tooltip: *The numbers come from these samples, so they are less exact than you asked for.* |
| An observation is possible, but too improbable to calculate | The same, with its own words: *too unlikely*, never *can't be true* |
| The beliefs are out of date | They fade, with **Update** above them. The observation that isn't counted yet has an empty circle in the list, and says so. When [an update changes the network for good](#options), the line says more |
| The network was edited since | Compiles again on the way back to *Beliefs* |

![After: an observation that contradicts the others isn't added](../assets/design/core-5/light/20-contradiction.png#only-light)
![After: an observation that contradicts the others isn't added](../assets/design/core-5/dark/20-contradiction.png#only-dark)

### Before any evidence

![After: Beliefs as it opens, before anything was observed](../assets/design/core-5/light/35-no-evidence.png#only-light)
![After: Beliefs as it opens, before anything was observed](../assets/design/core-5/dark/35-no-evidence.png#only-dark)

This is the first thing that people see after **See beliefs**. The list and the panel say the two things to do: click a state, or click a node's name.

**What the panel shows in *Beliefs***

| Selected | The panel |
|---|---|
| Nothing, no evidence | The network's name and size, and *Nothing is observed yet. Observe something, and every number here changes to fit it.* |
| Nothing, with evidence | The network's name and size, and *These numbers count your 3 observations.* |
| A node, no evidence | Its states with their bars, under *How probable each state is*. No line, because nothing changed. Then *What do you know about it?* and *Depends on* |
| A node, with evidence | *What the evidence changed*, as in the picture above |
| An observed node | The same, and its state is chosen under *What do you know about it?* |
| Several nodes | *3 nodes selected*, and a list of them with their most likely state. A click on one selects only that one. The first 20 show, then *Show all* |

- ***Observed nodes on top* is on at first.** An observed node then stands only in *Evidence*. While the filter has a text, *Nodes* shows it too, so that a name is always found.
- **The keyboard in *What do you know about it?*** The arrows only move the focus, and Space or Enter chooses. Otherwise each arrow would change the evidence and calculate again.
- **Below 1000 px a click on a card doesn't open the panel,** because it would cover the canvas. **Details** opens it, and an open panel follows the selection.
- **The whole row of a state takes the click,** from its name to its percentage, and has a tint under the pointer.
- **When two states are equally likely,** both bars are blue. A list that has room for one shows the first in the order of the file.
- **A right-click on a state** has *Observe “yes”*, or *Take back “yes”* on the observed one, then *Not this state* and *Uncertain evidence…*. The menu key and ⇧F10 open it for the state with the focus. After a line come [the node's own entries](#one-node-as-a-shape).
- ***Not this state*, more than once.** A node with more than two states can have several. The list then says *not low, not high*, and from three on *3 states ruled out*, with their names in the tooltip. *Observe* on another state takes their place. On an observed state, *Not this state* takes the place of the observation. When only one state is left, it isn't marked as observed: the list still says what the user entered.
    - **Evidence with only 0 and one other number,** from a file or another part of UnBBayes, says the same thing: the states with 0 are ruled out. It shows as *not low, not high*, not as uncertain.

**The status line says what the last action did,** in the user's language, and then how it was calculated: *Observed: Dyspnoea? = “yes” · junction tree, 0.02 s*. The words for each action are under [Words](#words). Today the Portuguese window says *Ready* after an observation is taken back ([#3446](https://github.com/UnBBayes/unbbayes/issues/3446)). On a Mac a screen reader [may not say it by itself](#screen-readers-on-a-mac).

### A long compile

![After: the network is compiling for some seconds, and Model stays until it is done](../assets/design/core-5/light/36-compiling.png#only-light)
![After: the network is compiling for some seconds, and Model stays until it is done](../assets/design/core-5/dark/36-compiling.png#only-dark)

- ***Model* stays, faded, until the beliefs are there.** So a network that can't be compiled never shows an empty *Beliefs*, and the [line above the canvas](#the-probability-table) comes where the user already is.
- **What is faded:** the canvas from the moment the status line says *Compiling…*, and in *Beliefs* also the list and the panel, because they have numbers too.
- The seconds count from 1 on. How long it will take isn't known, so the bar never shows a share.
- **When it compiles for another algorithm,** or for an edit made while *Beliefs* was open, *Beliefs* stays in the place of *Model*, faded in the same way.
- An update after an observation looks the same, with *Updating…*. The old numbers are faded, so nobody reads them as new.
- There is no **Cancel** in 5.0, except where an algorithm has one today ([#2913](https://github.com/UnBBayes/unbbayes/issues/2913) brings it in 5.2). Quitting [names what still calculates](#closing-and-quitting).

### Where the cards stand

Cards are larger than nodes. At the positions in the file they would touch in 7 of the 9 `.net` examples that come with UnBBayes, and in 11
of the 20 in `examples/bn/net`. So the cards have places of their own, in one of two ways:

| | How | When |
|---|---|---|
| **As drawn, moved apart** | All places are multiplied by the same factor, the smallest that leaves 12 px between any two cards. The arrangement stays as it was drawn | Always, unless one of the two cases below is true |
| **In rows** | Causes above effects, as *Arrange* does | The factor would be more than 3. Or it would make a network too small to read: *Fit* falls from 40% or more to less than 40%, and in rows it is 40% or more |

The zoom of *Fit* with each of them, on a canvas of 900 × 600:

| Network | Factor | As it is | Moved apart | In rows | What *Beliefs* does |
|---|---:|---:|---:|---:|---|
| asia, oil-wildcatter | 1 | 97%, 95% | – | 100% | As drawn |
| FootballCompiled | 1.12 | 34% | 30% | 50% | Moved apart: it was below 40% before |
| Pathfinder | 1.34 | 21% | 16% | 20% | Moved apart: rows can't be read either |
| mildew3, mildew3-2 | 2.39 | 100% | 67%, 70% | 50%, 65% | Moved apart |
| Football | 2.08 | 49% | 25% | 63% | Rows: too small to read |
| Cardio7Final4 | 2.87 | 64% | 25% | 41% | Rows: too small to read |
| HumanIdentification_eng, _eng2 | 3.11 | 100% | 50% | 100% | Rows: more than 3 |
| alarm (the one that comes with UnBBayes) | 5.33 | 59% | 12% | 33% | Rows: more than 3 |
| car_buyer | 6.62 | 100% | 48% | 66% | Rows: more than 3 |

(Measured on a Mac, in English, with the card sizes of [#3606](https://github.com/UnBBayes/unbbayes/pull/3606), with room for the word *uncertain* on every card, and the positions as UnBBayes loads them: a coordinate of 0 or less becomes the node's width or height, so two nodes of `car_buyer` stand almost on each other. Another font or language changes the widths a little, and a network close to a limit can then get the other arrangement: with the Portuguese word *incerta*, HumanIdentification_eng is moved apart. Both can be read.)

- **The cards don't jump while someone works.** The places are worked out when the network compiles, and again only after an edit of nodes, arcs, names, states or positions in *Model*. Evidence, the filter, *Show as a shape* and the size of the window change nothing: every node counts as a card with all the rows it can have, also one that is hidden or shown as a shape, and the canvas always counts as 900 × 600.
- **Arcs in rows go around the cards,** through the gaps between them, as in the MEBN editor's *Beliefs*. This is in 5.0, and it has nothing to do with the curved arcs of [D5](#how-it-is-built). With straight arcs, all 43 arcs of Cardio7Final4 would pass behind a card. When many arcs pass through one gap, it gets wider, so that they stay 4 px apart. Moved apart, arcs are straight.
- **Moving a card** works as today: drag it, or use *Align* and *Distribute*. It changes only this view. Today it also moves the node in the file; in 5.0, *Model* is the place for that, because in rows a card's place says nothing about the node's.
    - **Decided:** [Rommel decided it](https://github.com/UnBBayes/unbbayes/issues/2989#issuecomment-8037969546) on 2026-12-24: *Only the view*. The release notes of 5.0 name the change.
    - **The user is told when it happens.** The first time cards are moved in an open network, by dragging, *Align* or *Distribute*, the status line says *This move is only for Beliefs. To move nodes in the network, use Model.* A screen reader reads it too. It goes away like the line about an impossible observation: with the next observation, when another node is selected, or with Esc. It comes once for each network, until that is closed.
    - **Several cards at once:** drag a frame around them, which takes only the cards that are entirely inside it, ⌘A for all, or ⇧ and a click to add one or take it out. Dragging one of them moves them all. A right-click on one of them has *Align* (left, right, top, bottom) and *Distribute* (equal gaps, from three cards on; the first and the last stay).
    - The arcs of a card that was moved in rows are straight.
    - A card can be dragged by its name and by its states. A drag starts after 5 px, and then no state is observed. A moved card can cover
      another one: the one that was selected last is on top.
    - A click on a card opens the panel when the button is let go. A drag doesn't open it.
    - No other card moves with it. A card stops at the edge of a canvas that shows whole. A canvas that scrolls gets larger instead, to the
      right and below.
    - It lasts until the file is closed or the places are worked out again. *Undo* doesn't list it. After a move, **More › Put the cards back** takes all moves back.
    - After a visit to *Model* without an edit, the cards stand where the user left them.
- **The file stays the same.** The positions in *Model* stay too, and nothing counts as a change. The selected node stays at the same place on the screen when the view changes.
- **The zoom buttons never hide a state:** a network larger than the view has free space below it, so that its last card can be scrolled clear of them.

### One node as a shape

![After: three nodes shown as shapes, and the right-click menu of a node](../assets/design/core-5/light/27-bars-or-shape.png#only-light)
![After: three nodes shown as shapes, and the right-click menu of a node](../assets/design/core-5/dark/27-bars-or-shape.png#only-dark)

Today's *Belief bar* and *Default Shape* stay, as one entry of a chance node's right-click menu: ***Show as a shape***, or
***Show with bars*** when it is already a shape. The menu key and ⇧F10 open the same menu.

- **Where:** only in *Beliefs*. *Model* always shows shapes. Today the entry is also there while editing, where the bars have no numbers yet.
- **Which nodes:** every selected chance node, as today. ⌘A and *Show with bars* bring all of them back.
- **What a shape shows:** what it shows in *Model*. An observed node keeps the green outline and the check mark, with the state under its name. Uncertain evidence keeps the dashed outline, with *uncertain* under its name.
- **Observing it:** in the list on the left or in the panel. Both still show its bars. A click on the shape selects it.
- **Keyboard:** the arrows with ⌥ reach a shape like a card. ↑ ↓ and Space do nothing on it, because it shows no states. F6 leads to the panel, where it can be observed.
- **Screen reader:** the same sentence as for a card, with its numbers: *Has tuberculosis: yes 39.2%, no 60.8%*.
- **How long it lasts:** until the file is closed, also after new evidence and after a visit to *Model*. Today every update brings all the bars back.
- **Saving:** the choice isn't saved with the network, as today. A file opens with all the bars. It doesn't count as an unsaved change, and *Undo* doesn't list it.
- **Pictures and printing** show the network as the canvas does, shapes included, as today.

### Impossible evidence

An observation that can't be true together with the others isn't added. Someone who thinks it is
possible has two ways on: take another observation back, or correct the table.

**A 0 on the screen isn't proof.** On 4.50.0, 23 reports that agree are enough for a possible state to show exactly 0. So a
0 only starts a check, the exact one of [#2923](https://github.com/UnBBayes/unbbayes/issues/2923), and its answer decides:

| The exact check says | What UnBBayes does |
|---|---|
| Impossible | Doesn't add it: *… can't be true together with what you observed. It wasn't added.* |
| Possible | Adds it, and calculates in the more precise way |
| Possible, but too improbable even for that | Doesn't add it: *… is possible, but too unlikely to calculate together with what you observed. It wasn't added.* |

- **When it checks at the click:** only while the beliefs are up to date, and only with Core's junction tree. With sampling, 0 only means *not seen*, so nothing is refused because of it.
- **Several at once:** observations from a file or a plug-in, or the ones that wait for **Update**, are checked together. If they can't all be true, all of them are taken back, and the line reads *These observations can't all be true together.*
- ***Not this state*** is refused only when the check finds every other state impossible. A state that shows *100.0%* isn't enough, because that allows for rounding.

5.0 needs #2923 for all of this. Today every probability becomes 0, and the numbers stay wrong after one observation is
taken back.

![After: beliefs from before the last change, with Update above them](../assets/design/core-5/light/21-out-of-date.png#only-light)
![After: beliefs from before the last change, with Update above them](../assets/design/core-5/dark/21-out-of-date.png#only-dark)

![After: the Oil Wildcatter network, with expected values on its decisions](../assets/design/core-5/light/05-decisions.png#only-light)
![After: the Oil Wildcatter network, with expected values on its decisions](../assets/design/core-5/dark/05-decisions.png#only-dark)

**Decisions** show the expected value of each option, and *best choice* in words. These numbers already count the cost of
the test and the best choices that follow.

**After a decision that isn't made yet.** Today *Drill?* shows 20 for *yes* and 0 for *no* right after
compiling. Those are the numbers *without* the test, although the test is the better choice. *Seismic structure* shows an
average over testing and not testing. The user guide warns about both. In the new design, a node after an open decision shows what
follows from that decision's best choice, and says so in its title line. The calculation is in Core, with tests ([#3044](https://github.com/UnBBayes/unbbayes/pull/3044)), so this is in 5.0:

| Node | Title line | What it shows | How UnBBayes gets it |
|---|---|---|---|
| *Seismic structure* | *after the best choice* | 24%, 35%, 41% | The network with *Seismic test?* = yes |
| *Drill?* | *best choice for each result* | closed: yes, 77.5. open: yes, 22.9. diffuse: no, −10.0 | The same, with each result observed in turn |

- The numbers are what UnBBayes 4.50.0 gives in those situations. They include the 10 the test costs.
- When two choices are equally good, the card says so, and the nodes after it show no numbers. A result with probability 0 is left out.
- Only the next decision is filled in. Decisions after it say *Decide … first*.
- As soon as the user decides or observes something, the cards show the numbers for that. After *Seismic test?* = no, *Drill?* shows 20 and 0, and its title line says *expected value*.
- A decision with more than five possible results shows the five most likely and *12 more*. With more than 100, the card says only *Depends on what you know by then*.
- With evidence on a node after an open decision, there is no best plan: every later node says *Decide … first*.
- If the best plan can't be calculated, the card shows no numbers and says *Decide Seismic test? first*. **A number that ignores an open decision is never shown.**

**In place of a number,** the row of an option can say why it has none. The reason is in its tooltip, in the panel and for screen readers:

| In the row | Meaning | The sentence |
|---|---|---|
| *impossible* | The evidence rules this option out | *Drill? = yes is impossible with this evidence, so it has no expected value.* |
| **–** | Another option was decided | *Not chosen: you decided Drill? = no.* |
| **?** | It can't be calculated yet: there is evidence below another open decision ([#3528](https://github.com/UnBBayes/unbbayes/issues/3528)) | *No expected values for D1 yet. Decide D2, add evidence on Order, or remove the evidence on Review.* |

- ***only choice left*** stands in the place of *best choice* when the evidence rules out every other option.
- **No option is marked as the best** when the evidence depends on this decision. The numbers stay, and the panel says: *No best option for D2: the evidence on Review depends on this decision. The numbers answer a what-if. They don't say which option to choose.*
- The words for more nodes and more decisions are [on #3528](https://github.com/UnBBayes/unbbayes/issues/3528).

![After: uncertain evidence for a node, in its panel](../assets/design/core-5/light/07-uncertain.png#only-light)
![After: uncertain evidence for a node, in its panel](../assets/design/core-5/dark/07-uncertain.png#only-dark)

**Uncertain evidence** asks how often the sign would be seen in each state. The numbers go to the same likelihood
calculation as today. With soft evidence on in Options, the panel offers a second choice: *How probable each state should be in
the answer*. Sliders are for up to five states. 5.0 opens today's dialog from the panel instead.

**New probabilities on several nodes** may not fit together ([#3494](https://github.com/UnBBayes/unbbayes/issues/3494)). When no probabilities fit all the numbers, or a node's numbers
depend on another node, they aren't added, and the line above the canvas says why, as for impossible evidence. When they only just fit, the status line says that the answer is
close, not exact. A calculation of more than one second shows its time and **Cancel**, which leaves the evidence as it was. The issue has the words.

![After: uncertain evidence about a node with 77 states, as a grid (Core 5.1)](../assets/design/core-5/light/22-uncertain-many.png#only-light)
![After: uncertain evidence about a node with 77 states, as a grid (Core 5.1)](../assets/design/core-5/dark/22-uncertain-many.png#only-dark)

**More than five states** use a grid in the place of the probability table. A column can be pasted from a spreadsheet.
*After* shows what the node's own beliefs become, before anything is applied. The other nodes change with **Apply**. A
state that is 0 in the column becomes impossible, and a column of zeros can't be applied.

### The junction tree

![The junction tree in its own tab: groups, their sizes, and the nodes of one](../assets/design/core-5/light/28-junction-tree.png#only-light)
![The junction tree in its own tab: groups, their sizes, and the nodes of one](../assets/design/core-5/dark/28-junction-tree.png#only-dark)

*New in 5.1; in 5.0 the tab has today's drawing.* **More › Junction tree** opens it. It is for people who teach or learn how the calculation works, or who want to know why a network is slow.

- **The top line says what matters:** how many groups there are, and how many numbers the largest one holds, because that decides the speed. *6 groups. The largest has 8 numbers, so it is fast.*
- **A box is a group of nodes (a clique).** The number on a line is how many nodes the two groups share (a separator). The status line has the technical words.
- **The list** has the largest group first, and its filter finds the groups of a node. A group is named after one of its nodes: *Dyspnoea? +2*.
- **The panel** names the nodes of the chosen group and those it shares. **Show its nodes in the network** goes back to the network with them selected.
- The tab belongs to its network: it closes with it. When the network changes, it says *From before your last change*, with **Update**.
- With an algorithm that makes no junction tree, *More › Junction tree* is off and its tooltip says why.

## Large networks

![After: Pathfinder in Model, with a node and its neighbours named (Core 5.1)](../assets/design/core-5/light/09-large-model.png#only-light)
![After: Pathfinder in Model, with a node and its neighbours named (Core 5.1)](../assets/design/core-5/dark/09-large-model.png#only-dark)

**In 5.1.** 5.0 fits the whole network in the window, with every node as it is. Below 40% zoom, the words on the nodes would be too small to read, so nodes become marks and only the important ones have a
name: the selected node and its neighbours in *Model*; the observed nodes in *Beliefs*. Other names appear under the
mouse. A name that would cover another is left out, and the panel lists it.

![After: Pathfinder in Beliefs, with two observations (Core 5.1)](../assets/design/core-5/light/10-large-beliefs.png#only-light)
![After: Pathfinder in Beliefs, with two observations (Core 5.1)](../assets/design/core-5/dark/10-large-beliefs.png#only-dark)

In *Beliefs*, the selected node shows its card at a readable size (5.1).

![After: a node with 77 states, and only the nodes around SINUSES](../assets/design/core-5/light/11-many-states.png#only-light)
![After: a node with 77 states, and only the nodes around SINUSES](../assets/design/core-5/dark/11-many-states.png#only-dark)

**Many states.** A card shows at most five states, the most likely first, and one line with the number and the total of
the others. Five or fewer keep the order of the file. The panel has all of them, with a filter from 10 states on.

## Two networks side by side

![After: two copies of a network side by side, one with uncertain evidence](../assets/design/core-5/light/23-side-by-side.png#only-light)
![After: two copies of a network side by side, one with uncertain evidence](../assets/design/core-5/dark/23-side-by-side.png#only-dark)

- *Window › Tile* puts the open tabs next to each other, each with its title and ×. *Window › Tabs*, or a double-click on a title, goes back.
    - Two or three stand in a row while each has at least 480 px. Otherwise, and with more, they make a grid.
    - *Window › Tile top to bottom* stays, because it is there today.
    - With fewer than two files open, both are off, and the tooltip says *Open two files to see them side by side.*
- **Two files with the same name** have their folder after the name, in the tab and in the title. A file that is opened twice doesn't.
- To compare two sets of evidence, *More › Open a copy* opens the same network with the same evidence, uncertain evidence too, in a new tab. The copy is called *asia (copy)*, the next one *asia (copy 2)*, also a copy of a copy. It isn't linked to the file and counts as unsaved: *Save* asks for a name and offers the copy's own, and closing it asks first.
- *Open a copy* is off when no file format can hold everything in the network, such as a plug-in's nodes. Its tooltip says *This network has parts that can't be copied: …* and names up to five of them.
- A tile narrower than 1000 px has its list and its panel behind the buttons **List** and **Details**.
- Tiles don't scroll or zoom together. *Compare*, with the differences marked, is for 5.1.

## Closing and quitting

![After: quitting with changes in two networks](../assets/design/core-5/light/24-quit.png#only-light)
![After: quitting with changes in two networks](../assets/design/core-5/dark/24-quit.png#only-dark)

- One question for everything that is open, never one dialog after another. A network with changes has *Save it*, already checked.
- **The list has only what Core itself knows:** files with changes, and a network that is compiling or updating.
- **Closing one tab** asks the same about that tab: **Save**, **Don't save**, **Cancel** ([#2908](https://github.com/UnBBayes/unbbayes/issues/2908)).
- **When the file's format can't keep everything,** the question says what is missing (*Its format can't keep: …*) and offers **Save as…** and **Close anyway** ([#3067](https://github.com/UnBBayes/unbbayes/pull/3067)). The list for quitting then says *Doesn't have all your changes.*
- The button says what it does: **Save and quit**, or **Quit without saving** when nothing is checked. Esc means *Keep working*.
- **While a network compiles or updates,** its tab can't close, as today while it compiles, and UnBBayes can't quit. The list says *Is still calculating. You can quit when it's done.*, and the button is off until then. When the work ends, the line goes away and the button comes on by itself.
    - When no line is left, the list says *The calculation is done. You can quit now.*, and the button is **Quit**. It doesn't say that nothing else is open, because Core can't know that.
    - The window grows with its list and doesn't shrink, so that the buttons stay under the mouse.
    - Closing its tab during an update shows *Still calculating: The beliefs are being updated. You can close this network when that's done.*
- **When a file can't be saved,** or the user cancels the file window of a network that has no file yet, UnBBayes doesn't quit. The question comes back, and that network's line says *Wasn't saved.*, with the reason if there is one. What was already saved stays saved and leaves the list.
- **A plug-in's work,** such as a MEBN question or a learning run, isn't listed in 5.0, and the question never says that everything else is finished. A window that refuses to close still refuses, and comes to the front. UnBBayes adds no message of its own, because the plug-in has usually just asked its question. In 5.1, a plug-in's window can say that it is still working.

## MEBN and Learning in this window

![After: the MEBN editor's Beliefs as a tab of the Core window](../assets/design/core-5/light/16-mebn.png#only-light)
![After: the MEBN editor's Beliefs as a tab of the Core window](../assets/design/core-5/dark/16-mebn.png#only-dark)

![After: MEBN Learning as a tab of the Core window](../assets/design/core-5/light/17-learning.png#only-light)
![After: MEBN Learning as a tab of the Core window](../assets/design/core-5/dark/17-learning.png#only-dark)

The plug-ins ship on their own, and each has its own page: [MEBN editor 2.0](mebn-editor-2.md) and
[MEBN Learning](mebn-learning-0.3.md). They are here to show one product: the same tabs, view
switch, evidence list, belief cards and panel on the right. MEBN has a third view, *Map*, and its main button is **Ask…**,
because a MEBN model has no beliefs until someone asks a question.

## Options

![After: the options of a network](../assets/design/core-5/light/08-options.png#only-light)
![After: the options of a network](../assets/design/core-5/dark/08-options.png#only-dark)

Four pages: *Calculation*, *Tables*, *Nodes and names* (with the decimals), *Log*. Each algorithm says in one line what it is good for; a
plug-in's gets *From a plug-in* and its own settings below. An algorithm without that line shows only its name. *OK* is
off while a setting is not valid, and the field says why.

**Another algorithm for a network with evidence.** The network compiles again with the new one, and the evidence stays. Two kinds can't stay, and a message with the information icon, *Uncertain evidence taken back*, names their nodes:

- **Uncertain evidence whose numbers mean something else now** ([#4289](https://github.com/UnBBayes/unbbayes/issues/4289)). One algorithm reads them as likelihoods, another as new probabilities. The same numbers would give another answer without a word.
- **Uncertain evidence beside a state of the same node** ([#4295](https://github.com/UnBBayes/unbbayes/issues/4295)), when the new algorithm can't use the two together. The state stays.

**The evidence that stays counts at once,** as today: if it counted before, it counts again after the network was compiled with the new algorithm, also with *Update while I work* off. It waits in two cases: with *absorption*, whose update removes the observed nodes from the network, and if it was
waiting already. *Beliefs* then shows its [out-of-date state](#beliefs), with *These beliefs don't count your evidence yet.* and **Update**, also when nothing was taken back.

**A section of an MSBN** (a large network made of sections that share nodes) has no choice of algorithm. It would calculate that section alone, and the numbers would be wrong. *Calculation* shows the one in use, and says *This network is a section of a larger one. All sections are calculated together.*

**Choosing another algorithm in *Beliefs*** compiles in the background, as [a long compile](#a-long-compile) does. If it fails, the old algorithm and its beliefs stay, and the line above the canvas says why.

**An update that changes the network for good.** Absorption takes the observed nodes out of the network and writes their effect into the tables. Where two nodes now depend on each other, it adds an arc between them ([#4306](https://github.com/UnBBayes/unbbayes/issues/4306) has the arcs that are still missing today). *Not this state* and uncertain evidence are written in as well, and those nodes stay. *Undo* can't bring any of it back. So the line says it before, and the safe way is the blue button:

![After: what an update does with absorption, with the choice to do it in a copy](../assets/design/core-5/light/30-absorption.png#only-light)
![After: what an update does with absorption, with the choice to do it in a copy](../assets/design/core-5/dark/30-absorption.png#only-dark)

- **Update a copy** is *Open a copy* and the update there, in one step. ⌘↩ does it too. The copy opens in its own tab, with the new beliefs, and isn't linked to the file. The first network stays as it was: its evidence still waits, and its line stays.
- **Update here** is what the button does today. It has no key and asks nothing more, because the line has said what happens. The file keeps the old network until the user saves.
- **After either,** the status line names what went: *Removed: Visit to Asia?, Positive X-ray?. Their effect is in the tables and arcs.* The list *Evidence* is empty. After *Update here*, **Undo** is off until the next step, and its tooltip says why: *This update can't be undone.*
- **Without a node to remove,** when all evidence is uncertain or *not this state*, the line says *an update writes your evidence into the network*.
- **Evidence that can't all be true** is found before anything changes, with the [check for observations that wait](#impossible-evidence): *These observations can't all be true together.* No node is removed, and *Update a copy* opens no copy. Today absorption removes the nodes and leaves every probability at 0 ([#4352](https://github.com/UnBBayes/unbbayes/issues/4352)).
- **When a table would get too large,** the line says *Not updated: a table would get too large. Nothing was changed.* No node is removed, the evidence still waits, and **Update** stays. *Update a copy* opens no copy. The tooltip names the node whose table it is, when the algorithm knows it.
- **When the network can't be copied,** *Update a copy* is off with the tooltip of [*Open a copy*](#two-networks-side-by-side), and no button is blue.
- **What comes when:** [#2989](https://github.com/UnBBayes/unbbayes/issues/2989) builds the line with **Update here**, not blue. [#3001](https://github.com/UnBBayes/unbbayes/issues/3001), which builds the out-of-date state, adds **Update a copy**, after *Open a copy* ([#2991](https://github.com/UnBBayes/unbbayes/issues/2991)).
- **Update while I work** is off with such an algorithm and can't be switched on: *Not with this algorithm: each update changes the network.* Observing and taking back only change the list until the update, and both can be undone.
- **For which algorithms:** all that say so themselves (`propagationChangesNetwork()`, [#4295](https://github.com/UnBBayes/unbbayes/issues/4295)). Which nodes will go, the algorithm says too (`getNodesToBeRemoved()`, [the Uber TL's decision](https://github.com/UnBBayes/unbbayes/pull/4368#issuecomment-8167567636)). Core doesn't know the word *absorption*: the pictures and sentences here have it as an example, and the program always says *this algorithm*.

    | The algorithm says | The line | Afterwards, in the status line |
    |---|---|---|
    | These nodes | *With this algorithm, an update removes the 2 observed nodes and changes tables and arcs. Undo can't bring them back.* | *Removed: {0}. Their effect is in the tables and arcs.* |
    | No node | *With this algorithm, an update writes your evidence into the network. Undo can't take that back.* | *The update changed the network.* |
    | It can't say | *An update with this algorithm changes the network. Undo can't take that back.* | *The update changed the network.* |

- **Later,** *Remove and keep its effect* ([#275](https://github.com/UnBBayes/unbbayes/issues/275)) does this for one node in *Model*, as one step of *Undo*.

## Where every function goes

![After: the List and More menus in Beliefs. The picture shows both open; the program opens one at a time](../assets/design/core-5/light/14-beliefs-menus.png#only-light)
![After: the List and More menus in Beliefs. The picture shows both open; the program opens one at a time](../assets/design/core-5/dark/14-beliefs-menus.png#only-dark)

![After: the File and More menus in Model. The picture shows both open; the program opens one at a time](../assets/design/core-5/light/15-model-menus.png#only-light)
![After: the File and More menus in Model. The picture shows both open; the program opens one at a time](../assets/design/core-5/dark/15-model-menus.png#only-dark)

**Main window**

| Today | Core 5.0 |
|---|---|
| New (⌘N), Open (⌘O), Save (⌘S) | The tool bar, with words, and the *File* menu |
| *File*: *Save as…* (⇧⌘S), *Open from Gallery…*, *Exit* | The same menu |
| *File › Recent Files* | *File › Open recent*, and the start page |
| *Edit*: Undo (⌘Z), Redo (⇧⌘Z) | The tool bar, and the same menu |
| *Edit*: Cut (⌘X), Copy (⌘C), Paste (⌘V), Delete, Select All (⌘A) | The same menu |
| *View › Show Grid* (⌘') | The same menu |
| *View*: Zoom In (⌘+), Zoom Out (⌘−), Zoom to Fit (⇧⌘1) | **+**, **−** and **Fit** at the bottom right of the canvas, and the same menu |
| *View › Actual Size* (⌘0) | The same menu. The status line shows the zoom |
| Move around the canvas: drag with the middle button, or with Space held | The same |
| Light, dark and system theme (3 buttons) | One button at the top right, and *View › Look and Feel*, where the theme that is on has a round mark. The button shows what the window is, also with *Match System*: a sun in light, a moon in dark ([#4688](https://github.com/UnBBayes/unbbayes/issues/4688)) |
| Cascade, tile, tile top to bottom (3 buttons) | The *Window* menu, with *Tabs* to go back. See [side by side](#two-networks-side-by-side) |
| User guide, Assistant, plug-in buttons | The right end of the tool bar, and the *Help* and *Plugins* menus |
| *Plugins › Reload Plugins* | The same menu |
| Menus that plug-ins fill, such as *Tools* and *Sampling* | The same menus. They show only when a plug-in adds something, as today |
| *Help › About UnBBayes* | The same menu, with today's window |
| *View › Toolbars*: show or hide each bar | Goes away: there is only one bar |
| *View › Evidence Tree Order* | **List**, next to *Nodes* in Beliefs, and the *View* menu |
| Get All Gallery Models | *File › Get all gallery models…*, with today's window (5.1: a button in *Open from gallery…*) |

**Editing a network**

| Today | Core 5.0 |
|---|---|
| Print graph, print table, and their previews (4 buttons) | ***File › Print…*** (⌘P), also in **More**: choose the network or a table, then today's preview and print windows (5.1: all in one window). The choice names what is selected: *The network*, and *The table of {0}* or *The tables of the {0} selected nodes*. Without a node, or for one without a table, the second choice is off and says why. Buttons: **Cancel**, **Preview…**, **Print…** |
| Save graph or table as an image (2 buttons) | ***File › Save as picture…***, also in **More**: the same choice, then today's window (5.1: one window with a preview). Buttons: **Cancel**, **Save…** |
| Select, the node tools, arc, delete | The row above the network, with words. A plug-in's nodes come after *Utility* |
| Compile | **See beliefs**, or a click on **Beliefs** |
| Right-click on the canvas: *View Name*, *View Description* | *View › Names on nodes*: *Short names*, *Full names*, for every network |
| Evaluate | **More › Test its accuracy…**, with today's window |
| Global Option | **More › Options…**, with every option of today: the method and its settings under *Calculation*; the paged tables, the grouped headers and the fixed first column under *Tables*; full names on the nodes, for all networks, under *Nodes and names*; the log under *Log*. *Restore defaults* is today's *Reset* |
| Hierarchy | **More › Groups of nodes…**, with today's window |
| Search (⌘F) | The *Filter nodes* field. ⌘F puts the cursor there |
| Filter (⌘L) | **More › Show only some nodes…**, with today's filter (5.1: also *Show only its neighbours* on a node) |
| Expand canvas size | **More › Canvas size…**, with today's window |
| Double-click a node: rename it | Opens its table. The name is in the panel on the right |
| Name, description, add and remove state | The panel on the right, and *Edit…* next to *States* |
| Table, its function list and *Apply* | The table under the network. The list becomes [**Fill**](#fill): *Normalize table* is *Make every column add up to 1*, *Create uniform distribution* is *Same probability for every state*, *Replace zeros with uniform distribution* is *Share what is left among the zeros* |
| Table: rename a state in its first column, copy and paste cells (⌘C, ⌘V) | The same. See [Typing and pasting](#typing-and-pasting) |
| Table: a message box for text that isn't a number | A sentence on the title line |
| Table: zeros in grey, the column under the mouse tinted | The same |
| Table of a utility; list of a decision's options | [The same place](#utilities-and-decisions), with their own titles |
| A plug-in's tabs next to *Table* | The same tabs, on the table's title line |
| Paged tables | The table scrolls, and *Options › Tables › Use paged CPTs* stays, with the arrows and both fields. They count cases, not cells (5.1: *Open large* takes its place, with every case in one list and a filter for each parent) |
| Right-click on a node: *Resize to fit text*, colour, align, distribute | The same menu, with *Size to the name* and *Colour…*. Colour and size are also in the panel on the right |
| Move, align or distribute nodes while the network is compiled | The same, for this view only. In *Model* it changes the network. See [Where the cards stand](#where-the-cards-stand) |
| Right-click on an arc: three thicknesses, two kinds of dashes, *Invert Edge* | The same menu, with *Invert arc* |
| *Properties…*: description and explanation | *Notes*, in the panel on the right |

**Beliefs**

| Today | Core 5.0 |
|---|---|
| Evidence tree | The list on the left. Each node opens to show its states and bars |
| Expand all, collapse all | **List › Open all** and **Close all** |
| Order: *Graph Position*, *Alphabetical*, *File Order* | **List › As on the canvas**, **Alphabetical**, **As in the file** |
| Order: *Evidence First* | **List › Observed nodes on top**. It works together with the other three |
| Propagate evidence (⌘P) | Beliefs update by themselves. **More › Update now** (⌘↩) when that is off. ⌘P now prints, as in other programs |
| Log | **More › How it was calculated…**, with today's log window (5.1: a new one) |
| Junction-tree view (when its option is on) | **More › Junction tree**, next to *How it was calculated…*, opens it in a tab of its own, with today's drawing (5.1: [a new one](#the-junction-tree)). *Options › Calculation › Show the junction tree after compiling* stays |
| Panel of a continuous node | *Distribution*, under the network, in the place of the table, with today's controls. A node that is a number has [its own design](numeric-nodes.md), and the same place |
| Double-click a state: observe it | One click. A double-click still works: it counts as one click |
| Reset beliefs (⌘R) | **Clear evidence** (⌘R) |
| Remove the selected node's evidence (⇧⌘R) | The × in the *Evidence* list, another click on the state, or ⇧⌘R |
| *Not this state* (⌘ and double-click) | The same, and in the menu of a right-click on the state. The *Evidence* list shows it as *not yes* |
| Likelihood, soft evidence (right-click a node or a state in the evidence tree) | *Uncertain evidence…*, in the menu of the same right-click and in the panel on the right, opens today's dialog, with its conditions on other nodes (5.1: a grid for many states) |
| Right-click on a node: *Belief bar*, *Default Shape* | *Show with bars* and *Show as a shape*, in the same menu, in *Beliefs*. See [One node as a shape](#one-node-as-a-shape) |
| *Bounds from the tables' ranges* | A part of the panel on the right, for the networks that have ranges |
| Return to edit mode | **Model** |
| The most and the least probable explanation: *Maximum a Posteriori* and *Junction Tree Least PE*, from the plug-in *Most likely combination* | Today's view, without cards, because its numbers aren't probabilities. A line above it says what 100% means. The status line has the explanation's probability or its states, as today |
| The strengths of arcs: *Entropy-based arc explanation* and *Bayes factor arc explanation*, from the same plug-in | Today's view: the evidence tree, and the network's own canvas with the strengths on its arcs. No cards. It is the canvas of *Model*, so moving a node there also moves it in the file |

**One function is dropped:** *View › Toolbars*, which has no bars left to show or hide. **One changes:** moving a node while the network is
compiled no longer moves it in the file. [Rommel decided it](https://github.com/UnBBayes/unbbayes/issues/2989#issuecomment-8037969546) on 2026-12-24, and the status line says it at the first move; see [Where the cards stand](#where-the-cards-stand).

This table was checked again on 23 December 2026 against the menu items, buttons and tooltips in Core's code. *Belief bar* and
*Default Shape* had been missed and now have a place. The arc's lines and three options were kept but not named, and now
they are.

**Every shortcut of today stays, except ⌘P,** which now prints. On Windows and Linux, ⌘ is Ctrl.

## Where the planned functions go

Read on 24 December 2026 from every open Core issue and the planned releases. **The closed list doesn't change:** nothing here joins
5.0 that wasn't in it. The table shows that each planned function has a place in this window, so that nobody has to move things
later. A function of a later release gets its own pictures and review before anybody builds it.

**With 5.0, or before it**

| Function | Where it goes |
|---|---|
| Numeric nodes ([#2803](https://github.com/UnBBayes/unbbayes/issues/2803), [#2804](https://github.com/UnBBayes/unbbayes/issues/2804)), in 4.53.0 | [Their own page](numeric-nodes.md) has every screen in this window. *Values* in the node's panel, *Distribution* in the place of the table, a curve on the card |
| Calculation steps added by themselves ([#3439](https://github.com/UnBBayes/unbbayes/issues/3439)) | No control. The panel's line has the new number of steps |
| Plug-ins made for UnBBayes 4 aren't loaded ([#2395](https://github.com/UnBBayes/unbbayes/issues/2395)) | One message at the start names them all, with **Update all** and **Later**. It is not one message for each |
| The plug-in manager ([#1788](https://github.com/UnBBayes/unbbayes/issues/1788)) | *Plugins › Manage plug-ins…*, a window of its own, with [its own design](plugin-manager.md) |
| Two versions of one plug-in ([#3421](https://github.com/UnBBayes/unbbayes/issues/3421)) | The plug-in manager says which one is used and why. Until then, today's window for plug-in problems |
| What a plug-in's file can't keep ([#3299](https://github.com/UnBBayes/unbbayes/issues/3299)) | The same question as for a network: [Closing and quitting](#closing-and-quitting) |
| A file that can't be opened ([#708](https://github.com/UnBBayes/unbbayes/issues/708), [#3391](https://github.com/UnBBayes/unbbayes/issues/3391)) | Today's window stays in 5.0, also for a recent file and one that was dropped. It says in one sentence what the file is and what to do, never a Java error. No tab opens. The sentences are under [Words](#words) |
| The dot of unsaved changes after the Assistant's work ([#3438](https://github.com/UnBBayes/unbbayes/issues/3438)) | The tab. It comes when the Assistant ends a step |
| A network remembers that it was learned from a file ([#3408](https://github.com/UnBBayes/unbbayes/issues/3408)) | With nothing selected, the panel shows *Learned from {0}* under the network's size. The [Assistant](assistant.md) asks before an online model sees it |
| Bounds that are newer than the beliefs ([#2867](https://github.com/UnBBayes/unbbayes/issues/2867)) | Bounds and beliefs change together, and both fade while they are out of date |

**In 5.1**

| Function | Where it goes |
|---|---|
| Parts for Learning 2.0 ([#3133](https://github.com/UnBBayes/unbbayes/issues/3133)): steps at the left, words on an arc, dashed arcs, a section of a plug-in in the panel, a table with boxes | [Its page](learning-2.md). The steps stand in the place of the list, and the section stands last in the panel. The dashes of a plug-in and those that a user gave an arc can't be told apart, so a plug-in's always have a word too |
| The [Assistant](assistant.md) | A panel at the right of the window, with its button in the tool bar |

**In 5.2: more questions** ([#1047](https://github.com/UnBBayes/unbbayes/issues/1047))

These come first as actions, for the Assistant, AI tools and the web. When the window gets them, they go here. All of them read the
evidence that is there, and none changes it.

| Function | Where it goes |
|---|---|
| Which observation would tell the most about a node ([#1041](https://github.com/UnBBayes/unbbayes/issues/1041)) | The node's panel in *Beliefs*: **What to observe next**, a list with the most useful node first. A click selects that node |
| What happens if I *set* a node, instead of observing it ([#1042](https://github.com/UnBBayes/unbbayes/issues/1042)) | *What do you know about it?* gets **I set it to…**. The card says *set* in the place of the check mark, its outline has the colour of a decision, and the arcs into it fade. The *Evidence* list says *set to yes* |
| The probability of several nodes together ([#303](https://github.com/UnBBayes/unbbayes/issues/303)) | Two to five nodes selected: the panel shows **All together**, a table with one line for each combination, the most probable first |
| The most probable explanation, from the LPE plug-in ([#1003](https://github.com/UnBBayes/unbbayes/issues/1003)) | **More › Most probable explanation…**, there only with the plug-in. Its own page decides the rest: how the explanation and the strengths of arcs look with the cards |
| Another way to calculate, for one question, with a time limit ([#1044](https://github.com/UnBBayes/unbbayes/issues/1044)) | *Options › Calculation* chooses for the network, as today, and gets the time limit. The status line says how it was calculated. Choosing for one question is for the actions only |
| Noisy-MAX as an action ([#1043](https://github.com/UnBBayes/unbbayes/issues/1043)) | No control. Its plug-in's tab stays on the table's title line |
| Remove a node and keep its effect on the others ([#275](https://github.com/UnBBayes/unbbayes/issues/275)) | In *Model*, the node's right-click menu: **Remove and keep its effect**, under *Delete*. One step for *Undo*. The other half of the request, a node's probabilities without evidence, is the line on the bars of [Beliefs](#beliefs) |
| Cancel a compile ([#2913](https://github.com/UnBBayes/unbbayes/issues/2913)) | **Cancel** beside *Compiling…*, after 1 second. *Model* comes back, unchanged. The question for quitting can then offer *Stop it* |
| Open a file without asking for the reader ([#2223](https://github.com/UnBBayes/unbbayes/issues/2223), [#3183](https://github.com/UnBBayes/unbbayes/issues/3183)) | No control. One question only when the content fits two kinds of model, with their names in plain words. It remembers the answer for that file |
| Old continuous nodes become numbers ([#2914](https://github.com/UnBBayes/unbbayes/issues/2914)) | The node's old form gets **Make it a number**, with what will change before it happens |

**Later**

| Function | Where it goes |
|---|---|
| Networks over time ([#289](https://github.com/UnBBayes/unbbayes/issues/289), [#1177](https://github.com/UnBBayes/unbbayes/issues/1177) to [#1181](https://github.com/UnBBayes/unbbayes/issues/1181)) | The same two views, and a page of its own before it is built. **In *Model*:** one step of time is drawn, and an arc that goes to the next step has *+1* on it; the table gets *First step* and *Later steps* above it. **In *Beliefs*:** *How many steps*, a grid of nodes and steps in the place of the table for the evidence, and one node over time as a line in the panel. **More › Open all steps as a network** makes an ordinary network |
| What would have happened ([#1325](https://github.com/UnBBayes/unbbayes/issues/1325)) | Needs *I set it to…*. A tab of its own beside the network, by [side by side](#two-networks-side-by-side): what was observed on the left, what would have happened on the right, with the assumptions in a line above |
| UAI and factor-graph files ([#1326](https://github.com/UnBBayes/unbbayes/issues/1326)) | *Open…* and *Save as…*. These files hold no names, so *Save as…* says what they can't keep, as [any format does](#closing-and-quitting) |
| Table functions from plug-ins ([#285](https://github.com/UnBBayes/unbbayes/issues/285)) | **Fill**, below Core's three, with *From a plug-in* |
| Spanish ([#294](https://github.com/UnBBayes/unbbayes/issues/294)) | No control: the window follows the system's language, as today. Every width on this page is tested with Portuguese, which is as long |

**Bugs and wishes that this window settles:** names cut on the nodes ([#625](https://github.com/UnBBayes/unbbayes/issues/625)), decisions without their expected values ([#626](https://github.com/UnBBayes/unbbayes/issues/626)), the *Global
Option* dialog ([#2224](https://github.com/UnBBayes/unbbayes/issues/2224)), secondary text that is too weak ([#3048](https://github.com/UnBBayes/unbbayes/issues/3048)), a plug-in's table tab that opens too short ([#563](https://github.com/UnBBayes/unbbayes/issues/563)),
and *Save as…* that adds the file's ending and starts in the folder used last ([#230](https://github.com/UnBBayes/unbbayes/issues/230)).

**No place is needed** for counting chains ([#2176](https://github.com/UnBBayes/unbbayes/issues/2176)) and the
other open Core issues: they are about the engine, today's window, the build or publishing. No planned function is dropped.

## How it is built

The Uber TL reviewed these on [the pull request](https://github.com/UnBBayes/unbbayes/pull/2920), and the points below include its answers.

- **D1. Tabs without breaking plug-ins.** Keep the desktop and its frames, maximised and without a title bar, and draw the tabs from the desktop's frames.
    - A tab is a frame, not an `UnBBayesModule`: MEBN Learning's report and the junction-tree view are plain `JInternalFrame`s.
    - Tabs keep their own order, because `getAllFrames()` changes its order with every selection.
    - A frame gets a tab only if it is still there and visible when the event ends. Some plug-ins add and remove themselves at once, or leave without a close event.
    - Core puts the layout back after a plug-in's `setBounds` and after a change of theme.
    - *Tile* and *Cascade* leave the maximised state first.
    - × and ⌘W use the frame's own close action, so what can refuse a close still does.
- **D2. The start page is not a frame.** It stands beside the desktop. Choosing its tab also deselects the frame, so *Save* or a plug-in never acts on a network that the user can't see. A frame that opens brings its own tab forward.
- **D3. One set of parts.** The side list, the panel on the right, the tool with a word, the view switch and the title line become shared components in Core. MEBN editor 2.0 needs the same ones.
- **D4. Colours only from `CanvasPalette`.** New roles: control outline, observed, most likely, other states. The theme's outlines (`Component.borderColor` and the check boxes') go to at least 3:1, and its link colour (`Component.linkColor`), 3.7:1 in light and 4.2:1 in dark today, to at least 4.5:1.
    - **Every system uses the palette's own backgrounds** when the new window is on, as in the pictures: panels in the card colour; fields, lists and tables in the card colour in light and the canvas colour in dark. On the theme's own greys for Windows and Linux, some outlines, links and the observed green are too weak ([measurements](https://github.com/UnBBayes/unbbayes/issues/2980#issuecomment-8011230645)).
    - Plug-in windows get these backgrounds too, because the theme has one setting for the whole program.
- **D5. Curved arcs (5.1, or 5.0 if there is time).** They need a new shape in `UShapeLine`, which draws a straight `Line2D` today. Clicks, the arrow head and the picture export must follow the curve. To join 5.0:
    - They start only when phases 1 to 4 are merged, in their own pull request (`gate:tl`), behind the setting of D10.
    - Only Core's own arcs curve. A plug-in that draws its own arcs keeps them.
    - The curve is worked out when drawing and never saved in the file, so older versions open the same files.
    - Tests: a click on a curved arc selects it, the arrow head meets the node, and saved pictures, print and undo are right.
    - If one of these isn't met when the release candidate is cut, arcs stay straight in 5.0.
- **D6. The best plan (#627)** takes one update for the best choice, and one more for each result of the next decision, on a copy of the network, so the user's own evidence is never touched. It is in Core (`BestPlan`), not in the window, so that the web version and the Assistant's tools give the same answer. Tests: *oil-wildcatter*, a network with three decisions, and one with a tie.
- **D7. Beliefs before evidence** are copied when the network compiles, and the engine never writes to the copy. *What the evidence changed* reads them.
- **D8. Updates run in the background,** with the window closed to input, as compiling does today. Measured on 4.50.0 with up to three observations, the median update takes under 0.1 ms for *asia* and *alarm*, and 7 ms for *Pathfinder*. An update can't be stopped halfway, so the time that compiling took decides whether they start at once.
- **D9. Evidence kept from *Beliefs* to *Model* and back** is new: compiling clears it today. It follows its node and its state, also when they get another name. Where it isn't certain that a state was only renamed, it is kept by the state's name (#3814).
- **D10. Small pull requests on main,** behind a start-up setting that is off until 5.0. The releases before it show today's window.
- **D11. The check for impossible evidence** is #2923's, never a comparison with 0 in the window. It runs in the background, like an update.
- **D12. The arcs of the selected nodes** get their blue while they are painted, never through `Edge.setColor`, which is one colour for all arcs. The thicker line under the mouse is painted the same way. Printing and saved pictures paint without it.
- **D13. *Open a copy*** goes through a file format that keeps everything in the network, because Core has no full copy today: the engine's clone holds only what the calculation needs, and `.net` can't hold a plug-in's nodes. The evidence is set again by names, as in D9.
- **D14. *Beliefs* has its own places for the cards.** On today's `GraphPane`, `UShape.componentMoved` writes the place of every shape into its node, so showing the cards moved apart would change the network and its file. The places of *Beliefs* are kept beside the network, never in its nodes. Test: open a file, show *Beliefs*, move a card, go back and save; every position is the same as before.
- **D15. What [#2989](https://github.com/UnBBayes/unbbayes/issues/2989) adds to the shared parts of [#3606](https://github.com/UnBBayes/unbbayes/pull/3606).** Rows and their arcs are there.
    - The factor, and the choice between it and rows. Test: the last column of the table in [Where the cards stand](#where-the-cards-stand), with fixed card sizes given to the rule, because the real ones depend on the computer's fonts.
    - A gap that gets wider with its arcs, the free space for the zoom buttons, and moving a card.
    - Uncertain evidence: the dashed outline, and the word *uncertain* in the title line. Every card keeps room for the word from the start, as #3606 does for the check mark. The word stands in the check mark's place, not beside it, because a node never needs both. So evidence never makes a card wider, and two cards can't come to touch.
    - Five states at most, and the line *72 more*.

| Plug-ins add | Where it shows in 5.0 | Must keep working |
|---|---|---|
| `Module` | A tab; *New from a plug-in*, *Other kinds of model…*, *Plugins* | Windows, menus and file types without a change |
| `InferenceAlgorithm` | A choice in *Options › Calculation*, with its panel | Its option panel as it is |
| `PluginNode` | A tool after *Utility* | Its icon, shape, and its panel instead of the table |
| `ProbabilityFunctionPanel` | A tab on the table's title line | The panel as it is |
| `PNIO`, `ResourceBundle` | File types and texts | The same |
| A panel of its own for *Beliefs* (LPE puts Core's inside one of its tabs) | *Beliefs* shows the plug-in's panel | *Model* and *Beliefs* stay two cards of the window's `CardLayout`, with today's names. `getNetWindowCompilation()` returns a `PNCompilationPane` with live parts |
| Work on the return to *Model* (NoisyMax) | *Model* | *Model* is really hidden while *Beliefs* shows |

No new extension point in 5.0. To check with the published ZIP files, unchanged, when phase 2 is built: LPE compiles, shows its tabs and returns to
*Model*; NoisyMax returns to *Model* with the original network.

```mermaid
flowchart LR
    M[Main window] --> T[Tabs]
    T --> S[Start page]
    T --> N[Network window]
    T --> P[Plug-in windows, unchanged]
    N --> E[Model]
    N --> B[Beliefs]
    E --> C[Shared parts]
    B --> C
    C --> K[CanvasPalette]
```

## Words

One list for Core, the MEBN editor and MEBN Learning. In a sentence, a state stands in quotation marks: in Portuguese, *não é
possível* without them would say the opposite. *Evidence* is the heading, an *observation* is one item of it, and
*observe* is the verb. The screen never says *finding*, *edge*, *results* or *export image*.

| English | Português |
|---|---|
| New · Open… · Save · Undo · Redo | Novo · Abrir… · Salvar · Desfazer · Refazer |
| Start · Recent · Try an example · Learn | Começar · Recentes · Experimente um exemplo · Aprender |
| Model · Beliefs | Modelo · Crenças |
| See beliefs (tooltip: Compile…) · Clear evidence · Update | Ver crenças (dica: Compilar…) · Limpar evidências · Atualizar |
| Evidence · 3 observations · observe | Evidências · 3 observações · observar |
| Ask… · question (MEBN and Learning) | Perguntar… · pergunta |
| Select · Chance · Decision · Utility · Arc · Delete | Seleção · Probabilidade · Decisão · Utilidade · Arco · Excluir |
| Click the canvas to add a node. Double-click here to add several. (tooltip of a node tool) | Clique na área da rede para adicionar um nó. Clique duas vezes aqui para adicionar vários. |
| Drag from a cause to its effect. Double-click here to draw several arcs. (tooltip of *Arc*) | Arraste de uma causa até seu efeito. Clique duas vezes aqui para desenhar vários arcos. |
| Edit table · Fill · Open large | Editar tabela · Preencher · Abrir grande |
| Every column adds up to 1 | Todas as colunas somam 1 |
| What the evidence changed | O que as evidências mudaram |
| What do you know about it? | O que você sabe sobre ele? |
| Uncertain evidence | Evidência incerta |
| Most probable explanation: once you propagate, 100% marks the most likely combination of states. The numbers are then no longer probabilities. | Explicação mais provável: depois de propagar, 100% marca a combinação de estados mais provável. Os números deixam então de ser probabilidades. |
| Least probable explanation: once you propagate, 100% marks the least likely combination of states that is still possible. The numbers are then no longer probabilities. | Explicação menos provável: depois de propagar, 100% marca, entre as combinações de estados possíveis, a menos provável. Os números deixam então de ser probabilidades. |
| How probable each state should be in the answer | A probabilidade que cada estado deve ter na resposta |
| Not this state | Não é este estado |
| 3 states ruled out · It is not low or high | 3 estados excluídos · Não é “low” nem “high” |
| Show as a shape · Show with bars | Mostrar como forma · Mostrar com barras |
| Size to the name · Colour… · Align · Distribute | Ajustar ao nome · Cor… · Alinhar · Distribuir |
| best choice · only choice left · expected value | melhor escolha · única opção possível · valor esperado |
| equally good · impossible | igualmente boa · impossível |
| after the best choice · best choice for each result | após a melhor escolha · melhor escolha para cada resultado |
| Decide {decision} first · decide first | Decida {decision} antes · decida antes |
| depends on what you know by then | depende do que você souber até lá |
| impossible · uncertain (evidence) | impossível · incerta |
| Show only some nodes… · Show only its neighbours | Mostrar só alguns nós… · Mostrar só os vizinhos |
| No nodes yet. · No nodes match "zzz" · not a number | Nenhum nó ainda. · Nenhum nó corresponde a "zzz" · não é um número |
| Order: As on the canvas · Alphabetical · As in the file | Ordem: Como na rede · Alfabética · Como no arquivo |
| Observed nodes on top · Open all · Close all | Observados no topo · Abrir todos · Fechar todos |
| How it was calculated… · Test its accuracy… | Como foi calculado… · Testar a acurácia… |
| Junction tree · Groups · Show its nodes in the network | Árvore de junção · Grupos · Mostrar seus nós na rede |
| Distribution | Distribuição |
| Print… · Save as picture… · Options… | Imprimir… · Salvar como imagem… · Opções… |
| The network · The table of {0} · The tables of the {0} selected nodes | A rede · A tabela de {0} · As tabelas dos {0} nós selecionados |
| A table: select its node first · A table: {0} shows none | Uma tabela: selecione antes o nó dela · Uma tabela: {0} não mostra nenhuma |
| Column 3 adds up to 0.9 · Make it add up to 1 | A coluna 3 soma 0,9 · Fazer somar 1 |
| In the whole table · Make every column add up to 1 · Divides each column by its total. | Na tabela inteira · Fazer cada coluna somar 1 · Divide cada coluna pelo seu total. |
| Share what is left among the zeros · Column 3 becomes 0.3, 0.35, 0.35. · Changes column 3. · Changes 5 columns. | Dividir o que falta entre os zeros · A coluna 3 fica 0,3; 0,35; 0,35. · Muda a coluna 3. · Muda 5 colunas. |
| Same probability for every state · Replaces all numbers with 0.3333. | Mesma probabilidade para todos os estados · Troca todos os números por 0,3333. |
| Every column adds up to 1 already. · No column has zeros to fill. · Correct column 3 first. | Todas as colunas já somam 1. · Nenhuma coluna tem zeros para preencher. · Corrija antes a coluna 3. |
| “{0}” isn't a number. The cell keeps {1}. | “{0}” não é um número. A célula continua com {1}. |
| A probability can't be below 0. The cell keeps {0}. | Uma probabilidade não pode ser menor que 0. A célula continua com {0}. |
| “{0}” can mean {1} or {2}. The cell keeps {3}. | “{0}” pode ser {1} ou {2}. A célula continua com {3}. |
| Not pasted: “{0}” can mean {1} or {2}. | Não colado: “{0}” pode ser {1} ou {2}. |
| “{0}” is a state already. | “{0}” já é um estado. |
| These numbers come from the data and can't be changed here. | Estes números vêm dos dados e não podem ser mudados aqui. |
| Not pasted: “{0}” isn't a number. | Não colado: “{0}” não é um número. |
| Not pasted: 5 columns were copied, and there is room for 4. (the same with rows) | Não colado: foram copiadas 5 colunas, e há lugar para 4. (o mesmo com linhas) |
| Type a number to fill in the rest of the column. · Paste works from a spreadsheet. | Digite um número para completar o resto da coluna. · Você pode colar de uma planilha. |
| Table of {0} · Values of {0} · Value · Options of {0} | Tabela de {0} · Valores de {0} · Valor · Opções de {0} |
| Any number. More is better, so a cost is a number below zero. | Qualquer número. Quanto maior, melhor: um custo é um número abaixo de zero. |
| 6 cases, from −70 to 200 | 6 casos, de −70 a 200 |
| A decision has no probabilities: you decide. Beliefs shows which option is best. | Uma decisão não tem probabilidades: quem decide é você. Crenças mostra qual opção é a melhor. |
| Options · Known when deciding | Opções · Conhecido ao decidir |
| What did you decide? · Decided: {decision} = “{x}” | O que você decidiu? · Decidido: {decision} = “{x}” |
| On the canvas, click an option to choose it, and click it again to take it back. | Na rede, clique em uma opção para escolhê-la e clique de novo para desfazer. |
| Decide “{0}” (the menu of an option) · Nothing (nothing known when deciding) | Decidir “{0}” · Nada |
| Best choice: {x} · No single best choice · Only choice left: {x} · You decided: {x} (the panel of a decision) | Melhor escolha: {x} · Não há uma única melhor escolha · Única opção possível: {x} · Você decidiu: {x} |
| Expected value **22.5**. The other option, “{y}”, has **20.0**: 2.5 less. · The next best option, “{y}”, has … · The next best options have … | Valor esperado **22,5**. A outra opção, “{y}”, tem **20,0**: 2,5 a menos. · A segunda melhor opção, “{y}”, tem … · As segundas melhores opções têm … |
| “{x}” and “{y}” are equally good. Each has the expected value **20.0**. · {n} options are equally good. … · The evidence rules out every other option. | “{x}” e “{y}” são igualmente boas. Cada uma tem o valor esperado **20,0**. · {n} opções são igualmente boas. … · As evidências excluem todas as outras opções. |
| These numbers assume the best choice in **{B}** afterwards. · These numbers assume the best choices in the {n} decisions that come later. · The nodes that come later show what follows from the best choice. | Estes números supõem a melhor escolha em **{B}** depois. · Estes números supõem as melhores escolhas nas {n} decisões que vêm depois. · Os nós que vêm depois mostram o que decorre da melhor escolha. |
| These numbers assume the best choice: {A} = “{x}”. · … the best choices: {A} = “{x}” and {B} = “{y}”. (tooltip, first line of the panel, screen reader) | Estes números supõem a melhor escolha: {A} = “{x}”. · … as melhores escolhas: {A} = “{x}” e {B} = “{y}”. |
| These numbers assume the best choice in {B} for each result. · These numbers assume {A} = “{x}”, and then the best choice in {B} for each result. | Estes números supõem a melhor escolha em {B} para cada resultado. · Estes números supõem {A} = “{x}” e depois a melhor escolha em {B} para cada resultado. |
| Decisions (a part of the node list above *Nodes*) · depends (there, when the best choice differs by result) | Decisões · depende |
| Click a state on the canvas to say what you observed or decided. | Clique em um estado na rede para dizer o que você observou ou decidiu. |
| Cases 1 to 100 of 4,096 · Cases on a page · Previous cases · Next cases | Casos 1 a 100 de 4.096 · Casos por página · Casos anteriores · Próximos casos |
| Not compiled: a column doesn't add up to 1 · Make it add up to 1 and compile | Rede não compilada: uma coluna não soma 1 · Fazer somar 1 e compilar |
| Not compiled: 5 columns don't add up to 1 · Make them add up to 1 and compile | Rede não compilada: 5 colunas não somam 1 · Fazer somar 1 e compilar |
| Not compiled: 5 columns in 3 tables don't add up to 1 | Rede não compilada: 5 colunas em 3 tabelas não somam 1 |
| Not compiled: a table needs correcting | Rede não compilada: uma tabela precisa de correção |
| No answer for this evidence. (tooltip: There is no probability for {0}: the algorithm has no answer for this evidence.) | Sem resposta para estas evidências. (dica: Não há probabilidade para {0}: o algoritmo não tem resposta para estas evidências.) |
| Sampling stopped after 60 seconds, with 1,234,567 of 3,000,000 samples | A amostragem parou depois de 60 segundos. Amostras: 1.234.567 de 3.000.000 |
| Sampling stopped early, with 20,000 of 200,000 samples (when it isn't the time limit) | A amostragem parou antes do fim. Amostras: 20.000 de 200.000 |
| The numbers come from these samples, so they are less exact than you asked for. | Os números vêm dessas amostras e por isso são menos exatos do que você pediu. |
| Uncertain evidence taken back | Evidência incerta retirada |
| Tuberculosis or cancer = “no” can't be true together with what you observed. It wasn't added. | Tuberculose ou câncer = “não” contradiz o que você observou. Não foi adicionado. |
| Tuberculosis or cancer = “no” is possible, but too unlikely to calculate together with what you observed. It wasn't added. | Tuberculose ou câncer = “não” pode acontecer, mas é improvável demais para calcular com o que você observou. Não foi adicionado. |
| These observations can't all be true together. | Estas observações não podem ser todas verdadeiras ao mesmo tempo. |
| These beliefs are from before your last change. | Estas crenças são de antes da sua última mudança. |
| These beliefs don't count your evidence yet. | Estas crenças ainda não contam com as suas evidências. |
| With this algorithm, an update removes the 2 observed nodes and changes tables and arcs. Undo can't bring them back. | Com este algoritmo, a atualização remove os 2 nós observados e muda tabelas e arcos. Não dá para desfazer. |
| With this algorithm, an update removes the observed node and changes tables and arcs. Undo can't bring it back. | Com este algoritmo, a atualização remove o nó observado e muda tabelas e arcos. Não dá para desfazer. |
| With this algorithm, an update writes your evidence into the network. Undo can't take that back. | Com este algoritmo, a atualização grava suas evidências na rede. Não dá para desfazer. |
| An update with this algorithm changes the network. Undo can't take that back. | A atualização com este algoritmo muda a rede. Não dá para desfazer. |
| Update a copy · Update here | Atualizar uma cópia · Atualizar aqui |
| Removed: {0}. Their effect is in the tables and arcs. · Removed: {0}. Its effect is in the tables and arcs. | Removidos: {0}. O efeito deles está nas tabelas e nos arcos. · Removido: {0}. O efeito dele está nas tabelas e nos arcos. |
| The update changed the network. | A atualização mudou a rede. |
| not counted · not counted yet | não contada · ainda não contadas |
| This update can't be undone. | Esta atualização não pode ser desfeita. |
| Not with this algorithm: each update changes the network. | Com este algoritmo não é possível: cada atualização muda a rede. |
| Not updated: a table would get too large. Nothing was changed. | Não atualizado: uma tabela ficaria grande demais. Nada foi alterado. |
| Waits for Update | Espera por Atualizar |
| This network is a section of a larger one. All sections are calculated together. | Esta rede é uma seção de uma rede maior. Todas as seções são calculadas juntas. |
| Observed: {0} = “{1}” · Observed: {0} is not “{1}” · Uncertain evidence: {0} | Observado: {0} = “{1}” · Observado: {0} não é “{1}” · Evidência incerta: {0} |
| Taken back: {0} · All evidence was cleared | Desfeito: {0} · Todas as evidências foram retiradas |
| Observed: {0} is not “{1}” or “{2}” · Observed: {1} states of {0} ruled out | Observado: {0} não é “{1}” nem “{2}” · Observado: {1} estados de {0} excluídos |
| The evidence was changed · Undone: {0} | As evidências foram alteradas · Desfeito: {0} |
| junction tree, 0.02 s | árvore de junção, 0,02 s |
| Undo: observe {0} = “{1}” · observe that {0} is not “{1}” | Desfazer: observar {0} = “{1}” · observar que {0} não é “{1}” |
| Observe “{0}” · Take back “{0}” | Observar “{0}” · Desfazer “{0}” |
| not low, not high · 3 states ruled out | não é “baixo”, não é “alto” · 3 estados excluídos |
| Every node is observed. | Todos os nós foram observados. |
| The 3 observations didn't change this node. · The 3 observations changed this node by less than 0.1%. | As 3 observações não mudaram este nó. · As 3 observações mudaram este nó em menos de 0,1%. |
| How probable each state is | A probabilidade de cada estado |
| Nothing is observed yet. Observe something, and every number here changes to fit it. | Nada foi observado ainda. Observe algo, e todos os números mudam de acordo. |
| Click a node's name to see more about it. · These numbers count your 3 observations. | Clique no nome de um nó para saber mais sobre ele. · Estes números contam com as suas 3 observações. |
| 3 nodes selected | 3 nós selecionados |
| Align: Left · Right · Top · Bottom | Alinhar: À esquerda · À direita · Em cima · Embaixo |
| Distribute: Horizontally · Vertically | Distribuir: Na horizontal · Na vertical |
| Compiling… · Updating… · 1 second so far. · 8 seconds so far. Beliefs opens when it's done. | Compilando… · Atualizando… · 1 segundo até agora. · 8 segundos até agora. Crenças abre quando terminar. |
| The network wasn't compiled | A rede não foi compilada |
| Open a copy · Tile · Tabs · List · Details | Abrir uma cópia · Lado a lado · Abas · Lista · Detalhes |
| Tile top to bottom · Invert arc | De cima para baixo · Inverter arco |
| Open two files to see them side by side. | Abra dois arquivos para vê-los lado a lado. |
| This network has parts that can't be copied: … | Esta rede tem partes que não podem ser copiadas: … |
| Get all gallery models… | Baixar todos os modelos da galeria… |
| Quit UnBBayes? · Save and quit · Quit without saving · Keep working | Sair do UnBBayes? · Salvar e sair · Sair sem salvar · Continuar trabalhando |
| Has changes that aren't saved. · Save it | Tem mudanças que não foram salvas. · Salvar |
| Is still calculating. You can quit when it's done. | Ainda está calculando. Você pode sair quando terminar. |
| The calculation is done. You can quit now. · Quit | O cálculo terminou. Você pode sair agora. · Sair |
| Still calculating: The beliefs are being updated. You can close this network when that's done. | Ainda está calculando: As crenças estão sendo atualizadas. Você pode fechar esta rede quando isso terminar. |
| Wasn't saved. | Não foi salva. |
| Save changes? · Save changes to {0}? | Salvar as mudanças? · Salvar as mudanças em {0}? |
| Save · Don't save · Cancel | Salvar · Não salvar · Cancelar |
| {0} doesn't have all your changes. · Doesn't have all your changes. | {0} não tem todas as suas mudanças. · Não tem todas as suas mudanças. |
| Its format can't keep: {0}. | O formato do arquivo não guarda: {0}. |
| Save as… · Close anyway | Salvar como… · Fechar mesmo assim |
| Put the cards back | Pôr os cartões de volta no lugar |
| This move is only for Beliefs. To move nodes in the network, use Model. | Esta mudança de lugar vale só em Crenças. Para mover nós na rede, use Modelo. |
| {0} is a Protégé catalog, not a network. Open the .ubf file next to it. | {0} é um catálogo do Protégé, não uma rede. Abra o arquivo .ubf que está ao lado dele. |
| UnBBayes doesn't know this kind of file. {0} is XML that starts with "{1}". | O UnBBayes não conhece este tipo de arquivo. {0} é um XML que começa com "{1}". |
| {0} has an old continuous node, {1}. UnBBayes reads these only from .xml files. | {0} tem um nó contínuo antigo, {1}. O UnBBayes só lê nós assim em arquivos .xml. |
| Undo in Model: … · Undo in Beliefs: … | Desfazer no Modelo: … · Desfazer em Crenças: … |

![The Beliefs view in Portuguese](../assets/design/core-5/light-pt/04-beliefs.png)

![The menu Fill in Portuguese](../assets/design/core-5/light-pt/31-fill.png)

![A new network in Portuguese](../assets/design/core-5/light-pt/18-empty.png)

![Quitting, in Portuguese](../assets/design/core-5/light-pt/24-quit.png)

## Accessibility

![After: a belief card with the keyboard's focus, and the keys below the canvas](../assets/design/core-5/light/26-keyboard.png#only-light)
![After: a belief card with the keyboard's focus, and the keys below the canvas](../assets/design/core-5/dark/26-keyboard.png#only-dark)

**Keyboard.** Everything works without a mouse. The line with the keys shows while the canvas has the focus from the
keyboard. *View › Keys* hides it.

| Key | What it does |
|---|---|
| F6, ⇧F6 | Next part, previous part: tool bar, tabs, list, canvas, table, panel |
| Tab | Next control inside a part. On the canvas and in the lists, Tab leaves them |
| ↑ ↓ on a card | Next state, previous state. A screen reader says its name and its probability ([maybe not on a Mac](#screen-readers-on-a-mac)) |
| ⌥ and an arrow on a card, an arrow alone in *Model* | The nearest node in that direction. On a card, ← and → do it without ⌥ too |
| Space | Observes the state, or takes it back, when the key is let go. A press of the mouse on the canvas takes the focus off the state, and Space does nothing then. Held while dragging, it moves the canvas, as today, and changes no evidence |
| Enter | Opens the table in *Model*. With a node's tool chosen, it places the node |
| Esc | Closes what opened last: a menu, the table, the panel. The focus returns to where it was |

**Where the focus goes with the table:**

| What the user does | Focus afterwards |
|---|---|
| Enter on the canvas, a double-click on a node, or *Edit table* | In the table, on its first number, also when the table is open already. In a table without numbers, on its first cell |
| One click, or an arrow, to the next node on the canvas | Stays on the canvas. The table changes with the node |
| Esc in the table, or × | Back where it was before the table opened: the canvas, or *Edit table* |
| Esc on the canvas while the table is open | Closes the table, and the focus stays on the canvas. A tool that is chosen, or an arc that is being drawn, takes Esc first |

**Focus** is an outline 2 px wide in the text colour, 3 px outside the part, so it is never mistaken for the blue of
*selected* or the green of *observed*. After an observation, the focus stays on the state.
In rows and text tabs, which touch each other, the outline is inside the part. A list that has the focus always shows it:
on the selected row, or on the first row when none is selected.

![After: the window at 640 × 400, which is what text at 200% leaves of 1280 × 800](../assets/design/core-5/light/25-small.png#only-light)
![After: the window at 640 × 400, which is what text at 200% leaves of 1280 × 800](../assets/design/core-5/dark/25-small.png#only-dark)

**Small windows and large text.** The picture is 640 × 400, which is what text at 200% leaves of a 1280 × 800 screen.

| Width | What changes |
|---|---|
| Below 1000 px | **Details** opens the panel over the canvas |
| Below 800 px | **List** does the same for the list. The tool bar shows its pictures without words, on one line with the view switch. The words stay as tooltips and for screen readers |
| Below 640 px | Not supported. The window doesn't get smaller |

- **Contrast:** text has at least 4.5:1 in both themes, and outlines and bars at least 3:1. Measured on the mockups' colours: the lowest text is blue on the canvas, 4.8:1, and the lowest mark is the observed green on the canvas, 3.07:1, both in light. Bars are measured on the card, not on their grey track, because the number stands beside every bar. A selected row has no link and no green mark without a white disc behind it: both are too weak there in light.
- **Two colours of today are too weak** and aren't used for controls: the node border (1.5:1 in light, 1.4:1 in dark) and the dot of a chance node in light (2.97:1). The border stays only for lines inside tables.
- **Never colour alone:** observed has a check mark, *best choice* is written, and the most likely state comes first or has the highest number.
- **Screen readers:** a card reads *Has lung cancer: yes 44.4%, no 55.6%*, and *observed* when it is. A cell of a table reads its state, its number and its case, in this order: *yes, 0.8. Has bronchitis = yes, Tuberculosis or cancer = no*. In a marked column it adds *This column adds up to 0.9*.

### Screen readers on a Mac

Java 21 tells macOS when the keyboard goes to another control, but not when the words of the same control change. So VoiceOver may not read
two things by itself: the card or the state that the keys go to on the canvas, and a new message in the status line. This comes from
reading Java's code; nobody has listened yet. Before 5.0 somebody listens to three steps:

| Step | In 5.0 |
|---|---|
| ↑ ↓ and ⌥ with an arrow on the cards: the card or the state is spoken | May be a known limit |
| Space on a state: the message in the status line is spoken | May be a known limit |
| Observing a state and hearing the new probability with only the list and the panel | Has to work |

What stays silent goes into the known limits, with what to do instead: use the list and the panel, which have the same numbers.

## Risks

- **Plug-ins that depend on a frame's title bar or size** may look wrong with D1. The plug-in checks of the release cover each one.
- **MEBN Learning puts the original model, the learned one and its report side by side.** In 5.0 they are three tabs, and *Tile* brings them together. Its new design has one window.
- **Updating at once** can be slow in a large network, so it starts off when compiling was slow (see *Beliefs*).
- **One fix comes first:** contradictory evidence (#2923), without which 5.0 can't ship. Closing with unsaved changes (#2908) is done.
- **Decisions need right numbers.** With several decisions, expected values can be wrong today, even without evidence, and nothing says so ([#3531](https://github.com/UnBBayes/unbbayes/issues/3531), [#3528](https://github.com/UnBBayes/unbbayes/issues/3528)). A utility that isn't connected to the decision counts as 0 ([#3491](https://github.com/UnBBayes/unbbayes/issues/3491)), and with an open decision, evidence can give wrong probabilities ([#3488](https://github.com/UnBBayes/unbbayes/issues/3488)). All four are planned for 4.53.0. Part 6 doesn't ship before they are fixed.
- **People who know the icons** lose them. The table above goes in the release notes and the user guide, and every shortcut stays except ⌘P.
- **Too much for one release.** The nine parts ship in the order below, and the last ones can move to 5.1 without breaking the first.
- **The web editor** has the green-to-blue bars approved earlier. They need the same change as here, in an issue of their own, or the two will disagree.

## Plan

Each phase leaves Core working and can be released. Phase 1 comes first because the MEBN editor 2.0 waits for it. If time
runs out, the cards of decisions keep today's look in the new colours, without numbers after an open decision.

| Phase | Builds | Done when |
|---|---|---|
| 1 | Palette roles, theme colours and shared parts (D3, D4) | A test checks every contrast on this page, in both themes |
| 2 | Main window, tabs, menus, quitting (parts 1, 9) | Every plug-in's window opens, saves and closes in a tab. LPE and NoisyMax pass with their published ZIP files |
| 3 | Model and the table (3, 4) | The first-network tutorial works from start to end with the new tools |
| 4 | Beliefs, uncertain evidence, options (5, 7, 8) | #2923 is fixed. *asia.net* with three observations shows the numbers of 4.50.0, and an impossible one changes nothing. A state that shows 0 after 23 agreeing reports, but is possible, can still be observed. A double-click on a state observes it and doesn't take it back, also with *Observed nodes on top*. ⌘ and one click change nothing |
| 5 | Start page and decisions (2, 6) | A new user opens an example with one click. *oil-wildcatter* shows no number that ignores an open decision. #3531, #3528, #3491 and #3488 are fixed |
| Extra | The small pictures of the start page | The six cards show their networks, light and dark, and the window opens as fast as before |
| Extra | Curved arcs, after phase 4, and only once phase 5's work is safe | The conditions of D5 are met before the release candidate is cut. Otherwise they come in 5.1 |

**Done when, for the release:** every row of the tables in [Where every function goes](#where-every-function-goes) works
in the program; each picture on this page has its real counterpart in light, dark and Portuguese; and no plug-in needed a
change.

## About the pictures

They are Swing components painted off screen, not a working program. They show the whole design, so *Search commands…*,
*Open large* and *Show only its neighbours* appear in them, although 5.0 doesn't have them yet. UnBBayes 4.50.0 calculated the numbers for the
networks that come with it: *asia*, *oil-wildcatter*, *Pathfinder* (with *SINUSES* and *FCB* observed) and *alarm*. The
decisions screen has the numbers of *oil-wildcatter* with *Seismic test?* = yes, as its section explains. The
recent files and their dates are illustrative, and the numbers typed as uncertain evidence are made up. In the grid,
*After* is *Now* times the typed column, scaled to add up to 1. In the picture of **Fill**, two numbers of the third column were set to 0. The MEBN and Learning pictures come from their own pages. The *before*
picture is UnBBayes 4.50.0. Source: `tools/design-mockups/`.
