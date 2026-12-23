# MEBN editor 2.0: UX spec

**Status:** In review — **Issue:** #2206 — **Updated:** 2026-12-23 — **Owner:** Org · Product designer

> **This page replaces the first spec (#2230).** Rommel asked for a new design as part of the product-wide revamp
> (#1768) and sees the mockups before any code is written (#2206).

**Context.** The MEBN editor builds *multi-entity Bayesian network* (MEBN) models. A model is an **MTheory**: a set of
**MFrags**, each describing one piece of knowledge about kinds of things, such as how a sensor report depends on the ship
it saw. Asking about specific things (*how dangerous is ST0's situation at T0?*) builds an ordinary Bayesian network
for that question, the **SSBN** (situation-specific Bayesian network). The PR-OWL 2 and MEDG (multi-entity decision graphs) plug-ins are
built on this editor. Its interface dates from 2008.

**Goal.** Someone who knows the Bayesian network editor can build an MFrag, load findings and run a query without guessing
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
| **Header** | The view switch **Model · Map · Results**; on the right, **Knowledge base**, **More** (Export image…, Options…) and **Query…** | *Results* is enabled once a query has run. The knowledge base button always says what is loaded. |
| **Side bar**, left | Four text tabs: **Model, Variables, Entities, Findings**, each with a filter and a list | 252 px, resizable; it grows to fit its tab names. Counts are plain muted text. |
| **Tool bar**, above the canvas | **Select**, then **MFrag, Resident, Input, Context, Variable, Edge**, then **More nodes** when a plug-in adds types, then **Delete** | Each tool shows the shape it draws, and a word. The active tool has the accent outline and bold text. |
| **Canvas** | One MFrag: its path, name and a one-line summary; the nodes; a legend; zoom and **Fit** | The legend hides when the canvas is less than 400 px high. |
| **Inspector**, right | Everything about the selected element, with its **name at the top** | 284 px, resizable, closed with ✕, back on the next selection or with *View › Inspector*. |
| **Status line** | The result of the last action | Success never opens a dialog. |

**Inside UnBBayes.** The main menu and UnBBayes' own tool bar stay above this window. This page changes neither. *File ›
Save*, *Edit › Undo* and the *View* and *Window* menus act on the editor as they do today. What the main window looks like in Core
5.0 is a separate page; nothing here needs it to change.

![After: the editor inside UnBBayes, under its menu and tool bar](../assets/design/mebn-editor-2/light/17-in-the-app.png#only-light)
![After: the editor inside UnBBayes, under its menu and tool bar](../assets/design/mebn-editor-2/dark/17-in-the-app.png#only-dark)

**Narrow windows.** When the tools no longer fit, their words go first and the shapes stay, with the word as tooltip and
accessible name. This is measured, not a fixed width, because Portuguese words are longer. Below 1000 px the inspector
opens over the canvas instead of beside it.

![The same window in Portuguese](../assets/design/mebn-editor-2/light-pt/01-model.png#only-light)
![The same window in Portuguese](../assets/design/mebn-editor-2/dark-pt/01-model.png#only-dark)

## The MFrag canvas

The shapes come from the MEBN literature and stay. Each kind has a line colour and a pale fill of the same hue. These are
new roles in Core's `CanvasPalette`, so no shape class holds a colour of its own.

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
- **Clicking *from Starship_MFrag*** opens that MFrag with the node selected.

## The probability table

![After: the table script of DangerToSelf docked under its MFrag](../assets/design/mebn-editor-2/light/02-table.png#only-light)
![After: the table script of DangerToSelf docked under its MFrag](../assets/design/mebn-editor-2/dark/02-table.png#only-dark)

**Edit table** opens the table under the canvas, in the same window. The MFrag stays visible above it, and the split can be dragged.

- Script with line numbers, colours for keywords, parents, states and functions, and soft-wrapped long conditions.
- **Insert** lists the parents, this node's states, the conditions and the functions. A click inserts at the cursor.
- The text is checked while typing pauses: *No problems*, or the first problem in words with its line number.
- **Apply** is disabled while there is a problem. Leaving with unapplied changes asks *Apply, Discard, Cancel*.

**Room for the new table language** (LPD 2, #2597, PR #2869). The column beside the script has two tabs. **Insert** follows the language of the
script, so LPD 2's `count`, `any`, `case` and `noisy_or` replace today's list for an LPD 2 script. **Check** lists every problem with
its line and its fix, not only the first, and later the compile report: how the table will be built (*table, chain, noisy, bins*) and
how big it gets, or why it is refused. The header says which language the script uses, and offers *Translate to LPD 2…* on an
old one. A numeric node uses the same place for its distribution; its table is computed and never edited by hand.

This part is the shell only. The editor inside it, `gui/mebn/cpt/**`, belongs to the Table scale work, and its new table
views go in the same place.

## Entities, findings and the knowledge base

![After: entity types and their entities in one list](../assets/design/mebn-editor-2/light/03-entities.png#only-light)
![After: entity types and their entities in one list](../assets/design/mebn-editor-2/dark/03-entities.png#only-dark)

- **Entities** lists each type with its entities underneath. The inspector renames the type, marks it as ordered, adds
  entities, and lists the nodes that use it.

![After: the findings of StarshipClass and the form that adds one](../assets/design/mebn-editor-2/light/04-findings.png#only-light)
![After: the findings of StarshipClass and the form that adds one](../assets/design/mebn-editor-2/dark/04-findings.png#only-dark)

- **Findings** lists the resident nodes with how many findings each has. The inspector lists them, removes them and
  adds new ones. An argument's label is its name and type, *st · Starship*.

![After: the knowledge base menu](../assets/design/mebn-editor-2/light/14-knowledge-base.png#only-light)
![After: the knowledge base menu](../assets/design/mebn-editor-2/dark/14-knowledge-base.png#only-dark)

- The **Knowledge base** button opens a menu: what is loaded and from which file, *Load findings…*, *Save findings…*,
  *Clear findings…* and *Choose another knowledge base…* (the Options tab).
- *Clear findings…* asks first. There is no undo for it today, so the question says so.
- **A plug-in with its own knowledge base controls** (`IKBToolBarBuilder`) gets a section at the top of this menu, and the
  button's text comes from it. For the triplestore that is *Triplestore: connected* or *not connected*, with the repository
  address and its on/off switch in the section.

## Asking a question

![After: the query panel](../assets/design/mebn-editor-2/light/05-query.png#only-light)
![After: the query panel](../assets/design/mebn-editor-2/dark/05-query.png#only-dark)

**Query…** (Ctrl/⌘ + Enter) opens one panel in the inspector's column. Pick a node and its arguments appear underneath; a
resident node that was selected on the canvas is already picked. There are no pages, *Next* or *Back*.

**Entity fields** are editable combos.

- The list holds the entities of the argument's type **and its subtypes**. Today it holds every entity of every type.
- **Typing a name that isn't in the knowledge base stays allowed**, as today, because it is a valid question about an entity
  nothing is known of. A line under the field says so: *ST9 is not in the knowledge base. The answer uses only the general model.*
- **Ordered types** (such as time steps) accept only the listed entities, as today, and the field isn't editable.

![After: the panel while the network is being built](../assets/design/mebn-editor-2/light/06-query-running.png#only-light)
![After: the panel while the network is being built](../assets/design/mebn-editor-2/dark/06-query-running.png#only-dark)

**While it runs** the work is off the interface thread, so the window stays usable. The engine reports no progress and can't
be cancelled, so the panel shows only the elapsed time and **Stop waiting**. That drops the result when it arrives; it doesn't
promise to stop the work. A second query can't start until the first has ended, and the panel then says *The last query is still
finishing.* The query uses the model and findings as they were when it started.

> **To confirm in technical review:** editing during a run needs a copy of the model and the knowledge base, because the engine reads the live
> ones. If a copy isn't practical, editing pauses during a run while looking around still works, and the panel says *You can look around.
> Editing resumes when the query ends.*

![After: a query that cannot run because a type has no entities](../assets/design/mebn-editor-2/light/07-query-problem.png#only-light)
![After: a query that cannot run because a type has no entities](../assets/design/mebn-editor-2/dark/07-query-problem.png#only-dark)

| Case | What the user sees |
|---|---|
| No resident nodes | *This model has no resident nodes yet.* and **Add a resident** |
| A type has no entities | The type is named, with **Load findings…**. Typing a name is still possible, except for ordered types. |
| The build fails | The reason in words and the MFrag's name; **Show details** has the log. The panel and its choices stay. |
| No answer within 60 s | The time keeps counting, and a line suggests *More › Options* for another algorithm |

## Conditions and states

![After: the condition of a context node being edited](../assets/design/mebn-editor-2/light/16-condition.png#only-light)
![After: the condition of a context node being edited](../assets/design/mebn-editor-2/dark/16-condition.png#only-dark)

**A context node** shows its condition in the inspector, with the operators, variables, nodes and entities that can be inserted. It
is checked like the table script. Skolem terms, which today's editor also offers, are the last operator.

![After: the states of a resident node being edited](../assets/design/mebn-editor-2/light/15-states.png#only-light)
![After: the states of a resident node being edited](../assets/design/mebn-editor-2/dark/15-states.png#only-dark)

**States › Edit…** opens the states in the same column. *Values* says what kind of node it is: a list of states, true or false, or the
entities of a type. Each state opens to show **Globally exclusive**, with a line that says what it means. **Choose existing…**
picks states that other nodes already use. Removing a state that a table uses asks first and names the table.

*Room for numeric nodes* ([#2597](https://github.com/UnBBayes/unbbayes/issues/2597), PR #2869): a fourth kind, **A number**, shows its
type, range and unit, and its bin edges with where each came from (*threshold*, *yours*, *automatic*) instead of states. On the
canvas the states line then reads, for example, *0 to 200 km*.

## Results

![After: the answer and its parents](../assets/design/mebn-editor-2/light/08-results.png#only-light)
![After: the answer and its parents](../assets/design/mebn-editor-2/dark/08-results.png#only-dark)

- **The answer comes first**, at the top of the left column, sorted in the node's own state order with the largest in bold.
  **Copy** puts it on the clipboard as text.
- **The network opens on the answer and its parents**, *9 of 41 nodes* here. **Show** offers *The answer and its parents*,
  *Everything the answer depends on* and *All nodes*. The choice is remembered.
- **Nodes** lists all of them; ✓ marks a finding. Choosing one centres it, and brings it in if it was hidden.
- Names read `HarmPotential(ST3, T0)`, with each entity spelled as the user entered it. Files, the API and the MCP server keep `HarmPotential__ST3_T0`.
- **Bars show size, not good or bad.** Every bar is the neutral `outline()` colour, and only the most likely state has the accent. Today's
  green for a high probability made *Un*, unacceptable danger, look like good news. This changes Core's card, so it
  belongs to Core 5.0's design too.
- **The `absurd` state** is hidden while it rounds to 0.0%, in every card, and the line above the network says so. If it is higher
  anywhere, it shows in that card in the warning colour, because it means the model contradicts its findings. No other state is ever hidden.
- The cards are Core's belief cards. Findings can be entered here and the network recompiled, as today.
- Going back to *Model* keeps the result. When the model or the findings change, the status line says *The model has changed
  since this answer.*, with **Run again**.

## Map

![After: the map of the eight StarTrek MFrags](../assets/design/mebn-editor-2/light/09-map.png#only-light)
![After: the map of the eight StarTrek MFrags](../assets/design/mebn-editor-2/dark/09-map.png#only-dark)

The whole MTheory with one card per MFrag. An arrow goes from the MFrag that defines a node to one that uses it as an input;
several nodes between the same two MFrags share one arrow, and its tooltip names them. MFrags that only feed conditions sit apart, and
**Show links from conditions** draws those links. An MFrag that uses its own node from an earlier time step has a small loop
mark. Double-click opens the MFrag. Positions are laid out on opening, in the direction of the arrows, and aren't saved.

## Options

![After: the MEBN options, SSBN algorithm tab](../assets/design/mebn-editor-2/light/10-options.png#only-light)
![After: the MEBN options, SSBN algorithm tab](../assets/design/mebn-editor-2/dark/10-options.png#only-dark)

The algorithms are a vertical list in a fixed order (default first, then by name), with one line each. Each plug-in gives its
name, its line and labelled settings; one without a line shows only its name. The buttons are **OK** and **Cancel**. The
tabs stay *Knowledge base*, *SSBN algorithm* and *Miscellaneous*.

## A new model

![After: an empty model](../assets/design/mebn-editor-2/light/11-new.png#only-light)
![After: an empty model](../assets/design/mebn-editor-2/dark/11-new.png#only-dark)

The empty canvas says what an MFrag is and offers **Add an MFrag** and **Open an example…**. An MFrag with no nodes says
*Add a resident node to say what this MFrag defines.*

## Plug-ins

![After: the editor with the PR-OWL 2 plug-in](../assets/design/mebn-editor-2/light/12-prowl2.png#only-light)
![After: the editor with the PR-OWL 2 plug-in](../assets/design/mebn-editor-2/dark/12-prowl2.png#only-dark)

**PR-OWL 2** keeps its tabs above the editor, as text: *MTheory, OWL 2 entities, Imports, Properties to nodes*. They
appear only when a plug-in adds one. Its extra side bar tabs join the four text tabs; tabs that no longer fit move into a
**⋯** menu at the end of the row.

![After: the editor with the MEDG plug-in](../assets/design/mebn-editor-2/light/13-medg.png#only-light)
![After: the editor with the MEDG plug-in](../assets/design/mebn-editor-2/dark/13-medg.png#only-dark)

**MEDG** adds *Decision, Utility* and *Identity* to **More nodes**. The menu shows each type's shape and the plug-in's own
name for it, and follows a *reload plug-ins* while the window is open.

## Where every function of today's editor goes

| Today | 2.0 |
|---|---|
| **Top row:** execute query | **Query…** |
| Turn to SSBN mode · See MTheory · Edit | The **Results**, **Map** and **Model** views |
| Save graph as an image · Options | **More** menu; also a button in Map and Results |
| **Knowledge base:** load, save, clear; a plug-in's own controls | **Knowledge base** menu |
| **Side tabs:** MTheory tree, variables, entities, entity instances, findings | **Model, Variables, Entities** (types and instances), **Findings** |
| Tree menu: open, delete, add MFrag, resident, input, context | Same menu, on the Model tree |
| **Tool strip:** select, MTheory, MFrag, resident, input, context, variable, edge, delete, plug-in types | Tool bar. *MTheory* becomes *Rename* on the tree's root (double-click, F2 or its menu) |
| **Name bar** above the canvas | Top of the inspector |
| **Resident node:** arguments, states, table, aliases for other types (polymorphism) | Inspector: *Arguments*, *States*, *Probability table*; aliases in **Arguments › Edit…** |
| States: list, Boolean, entity type, existing states, *Globally exclusive* | **States › Edit…** |
| **Input node:** which node it copies, its arguments | Inspector: *Copies* (a searchable list) and *Arguments* |
| **Context node:** formula, operators, variables, nodes, entities, Skolem terms | Inspector: *Condition* |
| **Variables tab:** name, type, add, remove | **Variables** tab and inspector |
| **Entity type:** name, ordered, add, remove | **Entities** tab and inspector |
| **Findings:** add, remove, reset the form | **Findings** tab and inspector |
| Description | Bottom of the inspector |
| **SSBN view:** expand and collapse the list | Not needed: *Nodes* is a flat list, and the cards show the states |
| Enter a finding, propagate, reset | On a card, as in the Bayesian network editor. **Update** and **Reset findings** appear in the row above the network once a finding is entered |
| Save the network · save it as an image | **Save network…** · **Export image…** |
| Preview · print · log · warnings | **More › Print…**, **More › Show log**; warnings show as a count in the status line that opens the list |
| **MTheory view:** show or hide each MFrag's title, body and round border | Removed. The Map has one card style, and the tree hides or shows an MFrag |

## How it is built

The editor lives in its own module, and no 1.x ZIP contains it. MEBN 2.0's ZIP does, and makes it the default. The parts below take what
they need as arguments and never reach for the window, so MEBN Learning can use them later.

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
        +abandon()
    }
    class MEBNQueryService {
        headless, exists today
    }
    class ResultsView {
        +show(SSBN, Scope)
    }
    class LegacyEditorAdapter {
        <<Adapter>>
        today's MEBNEditionPane getters
    }
    EditorWindow --> EditorSideBar
    EditorWindow --> InsertToolBar
    EditorWindow --> InspectorColumn
    EditorWindow --> ResultsView
    InspectorColumn --> QueryPanel
    QueryPanel --> QueryRun
    QueryRun --> MEBNQueryService
    LegacyEditorAdapter --> EditorWindow
```

**Rules from the code** (read by MEBN implementer 3):

- Four plug-in builders take today's editor apart through `MEBNEditionPane`'s getters: they hide and insert tab buttons, add
  cards and click buttons. They must work unchanged. `LegacyEditorAdapter` returns live components for them. **The
  technical lead confirms this, or a new extension point, in review.** Those uses get a test before anything else.
- `MEBNGraphPane` draws both the MFrag and the results, and is tied to the MEBN controller and window. Those two
  ties are cut first. Model and Results each get their own instance, so each keeps its zoom and position.
- Generating the network and showing it are one method today. They are split so the first half can leave the interface thread.
- Plug-in tool listeners are weak, so a closed window can be freed.
- Every control has a stable `setName(…)`, and the screenshot scenarios find it by that name.

## Delivery

Small pull requests, in the new module, in this order. Each gets a design review.

| # | Piece | Needs |
|---|---|---|
| 1 | Tests for the plug-ins' use of today's getters | — |
| 2 | Core: the palette roles, `outline()` and the name-fitting helper | Core's design components |
| 3 | The module, with the window: header, side bar, status line, inspector | 1, Core 5.0 components |
| 4 | Tool bar and *More nodes*; the MFrag canvas and its shapes | 2, 3 |
| 5 | Entities, findings and the knowledge base menu, with the plug-in section | 3 |
| 6 | Query panel and `QueryRun` | 3 |
| 7 | Results view and display names | 6 |
| 8 | Map | 4 |
| 9 | The docked table shell | 3, agreed with Table scale |
| 10 | Options | 3 |
| 11 | PR-OWL 2 and MEDG on the new editor (#2217, #2218) | 4, 5 |
| 12 | Tutorials and pictures, in English and Portuguese | all |

**Smallest useful version:** 1 to 7 and 11. The Map can fall back to today's whole-MTheory view, and the table to today's
window, if they would hold up the release.

## Words

| English | Português |
|---|---|
| Model · Map · Results | Modelo · Mapa · Resultados |
| Model · Variables · Entities · Findings | Modelo · Variáveis · Entidades · Evidências |
| Select · MFrag · Resident · Input · Context · Variable · Edge · More nodes · Delete | Selecionar · MFrag · Residente · Entrada · Contexto · Variável · Arco · Mais nós · Excluir |
| Knowledge base: 36 findings / empty | Base: 36 evidências / vazia |
| Load findings… · Save findings… · Clear findings… | Carregar evidências… · Salvar evidências… · Limpar evidências… |
| Clear all findings and entities? This can't be undone. | Limpar todas as evidências e entidades? Não dá para desfazer. |
| Query… · Run query · Stop waiting · Run again | Consulta… · Executar consulta · Parar de esperar · Executar de novo |
| What do you want to know? · For which entities? | O que você quer saber? · Para quais entidades? |
| ST9 is not in the knowledge base. The answer uses only the general model. | ST9 não está na base de conhecimento. A resposta usa só o modelo geral. |
| Building the network… 3 s | Construindo a rede… 3 s |
| Knowledge base loaded: 16 entities, 36 findings. | Base de conhecimento carregada: 16 entidades, 36 evidências. |
| The answer and its parents · Everything the answer depends on · All nodes | A resposta e seus pais · Tudo de que a resposta depende · Todos os nós |

Counts use plural forms (*1 finding, 2 findings*; *1 evidência, 2 evidências*). The Portuguese query panel:

![After: the query panel in Portuguese](../assets/design/mebn-editor-2/light-pt/05-query.png#only-light)
![After: the query panel in Portuguese](../assets/design/mebn-editor-2/dark-pt/05-query.png#only-dark)

## Accessibility

- Every control has a visible word, or an accessible name equal to its tooltip.
- **Tab** goes header, side bar, tool bar, canvas, inspector. On the canvas the arrow keys move between nodes and **Enter** puts the
  focus in the inspector. **Esc** closes the query panel, then the inspector.
- A finished or failed query is announced through the status line's accessible text.
- Nothing is told by colour alone.

## Done when

- A new user builds a two-node MFrag, loads findings and runs a query from the tutorial alone, without using a tooltip.
- The StarTrek query on this page gives the same probabilities as MEBN 1.x.
- The PR-OWL 2, PR-OWL 2 RL, MEDG and triplestore module tests pass, and those plug-ins load in the new editor.
- Every screen here has a light and a dark capture, painted with `printAll`, that matches it, and `01` and `05` also in Portuguese.
- Each interface pull request has the designer's `Design: ok`.

## Decisions taken here

| # | Decision | Instead of |
|---|---|---|
| D1 | Keep the literature's shapes; variables become pills *(proposed: Rommel chooses between pills and today's houses)* | One card style for every kind, which loses what MEBN readers know |
| D2 | The query is a panel beside the canvas | A dialog, which hides the MFrag you are asking about |
| D3 | Results open on the answer and its parents | The whole network, which hides the answer |
| D4 | Names that aren't in the knowledge base stay allowed, with a note | A closed list, which would remove something users can do today |
| D5 | *Stop waiting*, not *Cancel* | A cancel button that can't stop the engine |
| D6 | The Map shows MFrags as cards, without their inner nodes | Today's view, which draws every node of every MFrag |

## About the pictures

They are painted off screen by `tools/design-mockups/MebnEditor2Mockups.java` on `DesignKit.java`, the parts every module's
mockups share. The model, findings and probabilities are what UnBBayes 4.50.0 with MEBN 1.23.0 gives for `examples/mebn/StarTrek`
with `KnowledgeBase_Situation1.plm`; the plug-in screens use `VehicleIdentification` and MEDG's `fisher.ubf`. Node positions
were adjusted, and the elapsed time is illustrative.
