# Core 5.0 windows: UX spec

**Status:** Draft, waiting for Rommel's answers and the Uber TL's review — **Issue:** #1768 — **Updated:** 2026-12-23 — **Owner:** Org · Product designer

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

## Waiting for Rommel

All five are open. The parts of this page that depend on one say **Open** and its number, and are written for the
recommended answer.

| # | Question | Recommendation |
|---|---|---|
| 1 | Is this the direction for Core 5.0? | Yes. It is the same layout as the MEBN editor 2.0 |
| 2 | Open files as tabs, instead of windows inside the window? | Yes. Tile and Cascade stay in the *Window* menu |
| 3 | One colour for the belief bars, with the most likely state in blue? | Yes. Green then means only *you observed this* |
| 4 | Until a decision is made, what do the nodes after it show (#627)? | What follows from the best choice, and say so |
| 5 | Is the closed list right? | Asked after the Uber TL's review of what fits |

## The closed list

**Open (5).** Core 5.0 has these nine parts and no others. A new idea goes to 5.1. The second table still opens from the new menus in
5.0, as today's windows in the new colours.

| | In Core 5.0 | Smallest version that can ship |
|---|---|---|
| 1 | **Main window:** menus, one tool bar, tabs, status line | Tool bar without *Search commands…* |
| 2 | **Start page:** new, open, recent files, examples | Without the small pictures of the examples |
| 3 | **Network, Model:** node list, tools with words, canvas, the node's panel | Arcs stay straight |
| 4 | **Probability table** under the network, also for decisions and utilities | All of it, without *Open large* |
| 5 | **Network, Beliefs:** evidence, node list, cards, what the evidence changed | All of it. This is the reason for the release |
| 6 | **Decisions:** expected values on the network | A later node shows no numbers, only *Decide Seismic test? first* |
| 7 | **Uncertain evidence** in the node's panel | Today's dialog, opened from the panel |
| 8 | **Options** | Today's options, regrouped, with one line that explains each method |
| 9 | **The menus** *File*, *More* and *List* | All of it: this is where the old buttons went |

| In Core 5.1 | In 5.0 |
|---|---|
| *Open large*: a wide table in the whole window, one case on each line | The table scrolls; *Use paged CPTs* stays in Options |
| *Show only its neighbours* | *Show only some nodes…* opens today's filter |
| *Print…* and *Save as picture…* as one window each, with a preview | The choice of network or table comes first, then today's windows |
| *Search commands…* | |
| *Groups of nodes…*, *Test its accuracy…*, *Canvas size…* | Today's windows |
| *How it was calculated…* | Today's log window |
| Gallery, about, warnings on opening, plug-in problems | Today's windows |

**Not on either list:** the Assistant, the junction-tree view, the panel for continuous nodes and every plug-in window
keep their design until their own page. Asking before closing an unsaved network (#2908) and *Open example* (#2905) ship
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

## Start page

![After: the start page with recent files and examples](../assets/design/core-5/light/01-start.png#only-light)
![After: the start page with recent files and examples](../assets/design/core-5/dark/01-start.png#only-dark)

- It is the first tab and stays there. It has no ×, and ⌘W doesn't close it.
- *Other kinds of model…* lists what the plug-ins can create, and hides when there are none.
- Recent files show their folder as a tooltip. A file that no longer exists stays in grey, with *Remove from the list*.
- A file dropped anywhere on the window opens in a new tab.
- Examples open as copies, by the rules of [#2905](https://github.com/UnBBayes/unbbayes/issues/2905#issuecomment-8008073232).

| State | What it shows |
|---|---|
| First use | No *Recent* part |
| No examples installed | The right side shows *No examples are installed* and *Open from gallery…* |
| The small picture can't be drawn | The card without it |

## Editing: Model

![After: the Chest Clinic network in Model, with a node selected](../assets/design/core-5/light/02-model.png#only-light)
![After: the Chest Clinic network in Model, with a node selected](../assets/design/core-5/dark/02-model.png#only-dark)

| Part | Rules |
|---|---|
| **Tabs** (**Open, 2**) | One for each open file. A dot before the name means unsaved changes. ⌘W closes, ⌃Tab goes to the next. When they no longer fit, a menu at the end lists the rest |
| **Model · Beliefs** | *Beliefs* compiles first when it has to. If the network can't be compiled, the view stays on *Model* and says why above the canvas |
| **Node list**, left | 252 px, can be resized or hidden. ⌘F puts the cursor in the filter. Choosing a node brings it into view |
| **Tools** | *Select* is active again after one node is drawn; a double-click on a tool keeps it on. A plug-in's nodes come after *Utility* |
| **Canvas** | The full name, with the states below it. A file opens at a size that fits the window, never above 100% |
| **Node panel**, right | 284 px, can be resized or closed. With nothing selected: the network's name, its size and its notes |

**Names.** A node shows its label from the file, or its short name when it has none. A long name goes to a second line,
then ends in "…", with the whole name as tooltip. **Opening a file never moves or saves a node's size:** a node whose
larger box would touch another keeps its old size. *View › Names on nodes* goes back to short names.

**Arcs avoid nodes.** An arc that passes behind a node looks as if it started there. The positions in the files make this
common, and more so in *Beliefs*, where the cards are larger:

| Network | Arcs | Behind a node in Model | Behind a card in Beliefs |
|---|---|---|---|
| asia, oil-wildcatter | 15 | 0 | 0 |
| car_buyer | 16 | 6 | 13 |
| alarm | 46 | 6 | 24 |
| Pathfinder | 200 | 87 | 124 |

(Counted with straight arcs, the positions in the files, nodes of 80 × 44 and cards 190 wide.)

- An arc is straight, unless it would pass behind a node that isn't one of its ends. Then it is one gentle curve around that node, on the shorter side, at least 12 px away.
- If neither side is free, it stays straight. Selecting a node colours its own arcs, so they can still be followed.
- Arcs are straight while a node is being moved, and below 40% zoom.
- The curve is only drawn. No position changes and nothing is saved.

![After: the states and the appearance of a node, in its panel](../assets/design/core-5/light/06-states.png#only-light)
![After: the states and the appearance of a node, in its panel](../assets/design/core-5/dark/06-states.png#only-dark)

**States and appearance.** *Edit…* opens the part in place. Removing a state deletes its row in the table; undo brings
both back. The last state can't be removed. Colours are the six of the palette or any other. A colour of the user's own is
used only while its text stays readable; if not, the text turns black or white.

## The probability table

![After: the table of a node under the network](../assets/design/core-5/light/03-table.png#only-light)
![After: the table of a node under the network](../assets/design/core-5/dark/03-table.png#only-dark)

- *Edit table*, or a double-click on a node, opens it under the network. It stays open for the next node, and the line above it can be dragged.
- Typing a number in a node with two states fills in the other one. With more states, the title line says *Column 3 adds up to 0.9*, and **Fill** offers *Make each column add up to 1*.
- **Fill** has today's three functions: make each column add up to 1, the same probability for every state, and share what is left of a column among its zeros.
- A plug-in's tabs stand on the title line, before **Fill**.
- An error stays in the table: the cell gets a red outline and the title line says what is wrong. No message box.

![After: a table with 54 columns, scrolling under the network](../assets/design/core-5/light/12-wide-table.png#only-light)
![After: a table with 54 columns, scrolling under the network](../assets/design/core-5/dark/12-wide-table.png#only-dark)

**A wide table** keeps the names of the parents and the states in place while it scrolls. The heading of a group stays in
view as long as one of its columns is.

![After: the same table in the whole window, one case on each line (Core 5.1)](../assets/design/core-5/light/13-large-table.png#only-light)
![After: the same table in the whole window, one case on each line (Core 5.1)](../assets/design/core-5/dark/13-large-table.png#only-dark)

**Open large (5.1)** gives the table the whole window. More than 8 cases start as lines, and the user's choice is
remembered. The filters above the parents show only some cases, and **Fill** then changes only those. It replaces the
paged tables.

## Beliefs

![After: the compiled network with three observations](../assets/design/core-5/light/04-beliefs.png#only-light)
![After: the compiled network with three observations](../assets/design/core-5/dark/04-beliefs.png#only-dark)

- **Observe:** a click on a state, on a card or in the list. Another click takes it back. The panel offers the same as a choice, for the keyboard.
- **Update:** beliefs change at once. *More › Update while I work* turns that off, and **Update** then appears next to *Clear evidence*. It turns itself off, and says so, when an update takes more than 2 seconds.
- **Bars (Open, 3):** neutral, with the most likely state in blue. Green, a check mark and a green outline mean observed.
- **What the evidence changed:** each state's bar, with a line where it was before any evidence.
- **Edit in Model** goes to the same node in *Model*. The evidence is kept, unless the edit changes that node's states.

| State | What it shows |
|---|---|
| No evidence | *Click a state on the canvas to say what you observed.* |
| Compiling | *Compiling…* and a bar in the status line. After 1 second, also in the middle of the canvas |
| The evidence contradicts itself | A line above the canvas: *These observations can't all be true together.* with **Undo the last one**. The beliefs before it stay |
| The table no longer matches (edited since) | Compiles again on the way back to *Beliefs* |

![After: the Oil Wildcatter network, with expected values on its decisions](../assets/design/core-5/light/05-decisions.png#only-light)
![After: the Oil Wildcatter network, with expected values on its decisions](../assets/design/core-5/dark/05-decisions.png#only-dark)

**Decisions** show the expected value of each option, and *best choice* in words. These numbers already count the cost of
the test and the best choices that follow.

**After a decision that isn't made yet (Open, 4).** Today *Drill?* shows 20 for *yes* and 0 for *no* right after
compiling. Those are the numbers *without* the test, although the test is the better choice. *Seismic structure* shows an
average over testing and not testing. The user guide warns about both. In 5.0, a node after an open decision shows what
follows from that decision's best choice, and says so in its title line:

| Node | Title line | What it shows | How UnBBayes gets it |
|---|---|---|---|
| *Seismic structure* | *if you test* | 24%, 35%, 41% | The network with *Seismic test?* = yes |
| *Drill?* | *best choice for each result* | closed: yes, 77.5. open: yes, 22.9. diffuse: no, −10.0 | The same, with each result observed in turn |

- The numbers are what UnBBayes 4.50.0 gives in those situations. They include the 10 the test costs.
- As soon as the user decides or observes something, the cards show the numbers for that. After *Seismic test?* = no, *Drill?* shows 20 and 0, and its title line says *expected value*.
- A decision with more than five possible results shows the five most likely and *12 more*. With more than 100, the card says only *Depends on what you know by then*.
- If the best plan can't be calculated, the card shows no numbers and says *Decide Seismic test? first*. **A number that ignores an open decision is never shown.**

![After: uncertain evidence for a node, in its panel](../assets/design/core-5/light/07-uncertain.png#only-light)
![After: uncertain evidence for a node, in its panel](../assets/design/core-5/dark/07-uncertain.png#only-dark)

**Uncertain evidence** asks how often the sign would be seen in each state. The numbers go to the same likelihood
calculation as today. With soft evidence on in Options, the panel offers a second choice: *I know the probability itself*.

## Large networks

![After: Pathfinder in Model, with a node and its neighbours named](../assets/design/core-5/light/09-large-model.png#only-light)
![After: Pathfinder in Model, with a node and its neighbours named](../assets/design/core-5/dark/09-large-model.png#only-dark)

Below 40% zoom, the words on the nodes would be too small to read, so nodes become marks and only the important ones have a
name: the selected node and its neighbours in *Model*; the observed nodes in *Beliefs*. Other names appear under the
mouse. A name that would cover another is left out, and the panel lists it.

![After: Pathfinder in Beliefs, with two observations](../assets/design/core-5/light/10-large-beliefs.png#only-light)
![After: Pathfinder in Beliefs, with two observations](../assets/design/core-5/dark/10-large-beliefs.png#only-dark)

In *Beliefs*, the selected node shows its card at a readable size.

![After: a node with 77 states, and only the nodes around SINUSES](../assets/design/core-5/light/11-many-states.png#only-light)
![After: a node with 77 states, and only the nodes around SINUSES](../assets/design/core-5/dark/11-many-states.png#only-dark)

**Many states.** A card shows at most five states, the most likely first, and one line with the number and the total of
the others. Five or fewer keep the order of the file. The panel has all of them, with a filter from 10 states on.

## Options

![After: the options of a network](../assets/design/core-5/light/08-options.png#only-light)
![After: the options of a network](../assets/design/core-5/dark/08-options.png#only-dark)

Four pages: *Calculation*, *Tables*, *Nodes and names*, *Log*. Each algorithm says in one line what it is good for; a
plug-in's gets *From a plug-in* and its own settings below. An algorithm without that line shows only its name. *OK* is
off while a setting is not valid, and the field says why.

## Where every function goes

![After: the List and More menus in Beliefs. The picture shows both open; the program opens one at a time](../assets/design/core-5/light/14-beliefs-menus.png#only-light)
![After: the List and More menus in Beliefs. The picture shows both open; the program opens one at a time](../assets/design/core-5/dark/14-beliefs-menus.png#only-dark)

![After: the File and More menus in Model. The picture shows both open; the program opens one at a time](../assets/design/core-5/light/15-model-menus.png#only-light)
![After: the File and More menus in Model. The picture shows both open; the program opens one at a time](../assets/design/core-5/dark/15-model-menus.png#only-dark)

**Main window**

| Today | Core 5.0 |
|---|---|
| New, Open, Save | The tool bar, with words, and the File menu |
| Light, dark and system theme (3 buttons) | One button at the top right, and *View › Look and Feel* |
| Cascade, tile (3 buttons) | The *Window* menu |
| User guide, Assistant, plug-in buttons | The right end of the tool bar, and the *Help* and *Plugins* menus |
| *View › Toolbars*: show or hide each bar | Goes away: there is only one bar |
| *View › Evidence Tree Order* | **List**, next to *Nodes* in Beliefs, and the *View* menu |
| Get All Gallery Models | A button in *Open from gallery…* |

**Editing a network**

| Today | Core 5.0 |
|---|---|
| Print graph, print table, and their previews (4 buttons) | ***File › Print…***, also in **More**. One window: choose the network or a table, see the preview, print |
| Save graph or table as an image (2 buttons) | ***File › Save as picture…***, also in **More**, with the same choice |
| Select, the node tools, arc, delete | The row above the network, with words. A plug-in's nodes come after *Utility* |
| Compile | **Compile**, or a click on **Beliefs** |
| Evaluate | **More › Test its accuracy…** |
| Global Option | **More › Options…** |
| Hierarchy | **More › Groups of nodes…** |
| Search (⌘F) | The *Filter nodes* field. ⌘F puts the cursor there |
| Filter (⌘L) | **More › Show only some nodes…**, or *Show only its neighbours* on a node |
| Expand canvas size | **More › Canvas size…** |
| Name, description, add and remove state | The panel on the right, and *Edit…* next to *States* |
| Table, its function list and *Apply* | The table under the network. The list becomes **Fill** |
| A plug-in's tabs next to *Table* | The same tabs, on the table's title line |
| Paged tables | *Open large*: every case in one list that scrolls, with a filter for each parent |
| Right-click on a node or an arc: align, distribute, colour, size, invert | The same menus. Colour and size are also in the panel on the right |
| *Properties…*: description and explanation | *Notes*, in the panel on the right |

**Beliefs**

| Today | Core 5.0 |
|---|---|
| Evidence tree | The list on the left. Each node opens to show its states and bars |
| Expand all, collapse all | **List › Open all** and **Close all** |
| Order: *Graph Position*, *Alphabetical*, *File Order* | **List › As on the canvas**, **Alphabetical**, **As in the file** |
| Order: *Evidence First* | **List › Observed nodes on top**. It works together with the other three |
| Propagate evidence (⌘P) | Beliefs update by themselves. **More › Update now** (⌘P) when that is off |
| Log | **More › How it was calculated…** |
| Reset beliefs (⌘R) | **Clear evidence** |
| Remove the selected node's evidence (⇧⌘R) | The × in the *Evidence* list, or another click on the state |
| *Not this state* (⌘ and double-click) | The same, and a right-click on the state |
| Likelihood, soft evidence | *Uncertain evidence…*, in the panel on the right |
| *Bounds from the tables' ranges* | A part of the panel on the right, for the networks that have ranges |
| Return to edit mode | **Model** |

## How it is built

These are proposals for the Uber TL, who decides.

- **D1. Tabs without breaking plug-ins.** Every plug-in window is an `UnBBayesModule`, which is a `JInternalFrame`. Keep the desktop and its frames, always maximised and without a title bar, and draw the tabs from the list of frames. *Tile* and *Cascade* give the frames their title bars back. No plug-in changes.
- **D2. The start page is not a frame.** It shows when its tab is chosen or no frame is open, so code that asks for the selected frame gets what it gets today.
- **D3. One set of parts.** The side list, the panel on the right, the tool with a word, the view switch and the title line become shared components in Core. MEBN editor 2.0 needs the same ones.
- **D4. Colours only from `CanvasPalette`.** New roles: control outline, observed, most likely, other states.
- **D5. Curved arcs** need a new shape in `UShapeLine`, which draws a straight `Line2D` today. Clicks, the arrow head and the picture export must follow the curve.
- **D6. The best plan (#627)** takes one update for the best choice, and one more for each result of the next decision, on a copy of the network, so the user's own evidence is never touched.
- **D7. Beliefs before evidence** are kept when the network compiles. *What the evidence changed* reads them.

| Plug-ins add | Where it shows in 5.0 | Must keep working |
|---|---|---|
| `Module` | A tab; *New from a plug-in*, *Other kinds of model…*, *Plugins* | Windows, menus and file types without a change |
| `InferenceAlgorithm` | A choice in *Options › Calculation*, with its panel | Its option panel as it is |
| `PluginNode` | A tool after *Utility* | Its icon, shape, and its panel instead of the table |
| `ProbabilityFunctionPanel` | A tab on the table's title line | The panel as it is |
| `PNIO`, `ResourceBundle` | File types and texts | The same |
| `ICompilationPanelBuilder` (used by LPE) | *Beliefs* shows the plug-in's panel instead | Has no declared extension point, so it needs its own check |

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

| English | Português |
|---|---|
| New · Open… · Save · Undo · Redo | Novo · Abrir… · Salvar · Desfazer · Refazer |
| Start · Recent · Try an example · Learn | Começar · Recentes · Experimente um exemplo · Aprender |
| Model · Beliefs | Modelo · Crenças |
| Compile · Clear evidence · Update | Compilar · Limpar evidências · Atualizar |
| Select · Chance · Decision · Utility · Arc · Delete | Seleção · Probabilidade · Decisão · Utilidade · Arco · Excluir |
| Edit table · Fill · Open large | Editar tabela · Preencher · Abrir grande |
| Every column adds up to 1 | Todas as colunas somam 1 |
| What the evidence changed | O que as evidências mudaram |
| What do you know about it? | O que você sabe sobre ele? |
| Uncertain evidence | Evidência incerta |
| best choice · expected value | melhor escolha · valor esperado |
| if you test · best choice for each result | se testar · melhor escolha por resultado |
| Decide Seismic test? first | Decida Teste sísmico? primeiro |
| Show only some nodes… · Show only its neighbours | Mostrar só alguns nós… · Mostrar só os vizinhos |
| Order: As on the canvas · Alphabetical · As in the file | Ordem: Como na rede · Alfabética · Como no arquivo |
| Observed nodes on top · Open all · Close all | Observados no topo · Abrir todos · Fechar todos |
| How it was calculated… · Test its accuracy… | Como foi calculado… · Testar a acurácia… |
| Print… · Save as picture… · Options… | Imprimir… · Salvar como imagem… · Opções… |
| These observations can't all be true together. | Estas observações não podem ser todas verdadeiras ao mesmo tempo. |

![The Beliefs view in Portuguese](../assets/design/core-5/light-pt/04-beliefs.png)

## Accessibility

- **Keyboard:** F6 goes from part to part: tool bar, tabs, list, canvas, panel. On the canvas, the arrow keys move between nodes, Enter opens the table in *Model*, and Space observes the state in *Beliefs*.
- **Contrast:** text has at least 4.5:1 in both themes, and outlines and bars at least 3:1. Measured on the mockups' colours: the lowest text is blue on the canvas, 4.8:1, and the lowest mark is the observed green, 3.3:1, both in light.
- **Two colours of today are too weak** and aren't used for controls: the node border (1.5:1 in light, 1.4:1 in dark) and the dot of a chance node in light (2.97:1). The border stays only for lines inside tables.
- **Never colour alone:** observed has a check mark, *best choice* is written, and the most likely state comes first or has the highest number.
- **Screen readers:** a card reads *Has lung cancer: yes 44.4%, no 55.6%*, and *observed* when it is.
- **Narrow windows:** the words in the tool bar go before the pictures do. Below 1000 px, the panel on the right opens over the canvas.

## Risks

- **Plug-ins that depend on a frame's title bar or size** may look wrong with D1. The plug-in checks of the release cover each one.
- **Updating at once** can be slow in a large network, so it turns itself off (see *Beliefs*).
- **People who know the icons** lose them. The table above goes in the release notes and the user guide, and each new menu item keeps its old shortcut.
- **Too much for one release.** The nine parts ship in the order below, and the last ones can move to 5.1 without breaking the first.
- **The web editor** has the green-to-blue bars approved earlier. If Rommel accepts question 3, it needs the same change, or the two will disagree.

## Plan

Each phase leaves Core working and can be released.

| Phase | Builds | Done when |
|---|---|---|
| 1 | Palette roles and shared parts (D3, D4) | A test checks every contrast on this page, in both themes |
| 2 | Main window, tabs, menus (parts 1, 9) | Every plug-in's window opens, saves and closes in a tab |
| 3 | Model and the table (3, 4) | The first-network tutorial works from start to end with the new tools |
| 4 | Beliefs, uncertain evidence, options (5, 7, 8) | *asia.net* with three observations shows the numbers of 4.50.0 |
| 5 | Start page and decisions (2, 6) | A new user opens an example with one click. *oil-wildcatter* shows the numbers of this page |

**Done when, for the release:** every row of the tables in [Where every function goes](#where-every-function-goes) works
in the program; each picture on this page has its real counterpart in light, dark and Portuguese; and no plug-in needed a
change.

## About the pictures

They are Swing components painted off screen, not a working program. UnBBayes 4.50.0 calculated the numbers for the
networks that come with it: *asia*, *oil-wildcatter*, *Pathfinder* (with *SINUSES* and *FCB* observed) and *alarm*. The
decisions screen has the numbers of *oil-wildcatter* with *Seismic test?* = yes, as its section explains. The
recent files and their dates are illustrative, and the 80% and 20% of the uncertain evidence are made up. The *before*
picture is UnBBayes 4.50.0. Source: `tools/design-mockups/`.
