# MEBN editor 2.0: UX spec

Status: **In review** · Issue: #2206 · From the plug-in UX audit (#1811) · Owner: Org · Product designer

## Context and goal

The MEBN (multi-entity Bayesian network) editor is UnBBayes' tool for first-order probabilistic models. PR-OWL 2
(#2217) and MEDG (#2218) are built on it. Its chrome dates from 2008: icon-only tool bars with multicolour bitmaps,
letter buttons, a floating query panel, and MFrag shapes painted with gradients to white and black outlines. In the dark
theme several texts can't be read (#573, #667). Rommel chose it as the first plug-in revamp (#1811, 2026-12-16).

**Goal:** a reader who knows the core BN (Bayesian network) editor can build an MFrag, load findings and run a query
without guessing what an icon means. The editor has to work in both themes and in English and Portuguese.

**Not in scope:** the MEBN semantics, the file format (`.ubf`/PR-OWL), the SSBN (situation-specific Bayesian network)
algorithms, the CPT (conditional probability table) formula editor's grammar.

## What changes, in one table

| Today | 2.0 |
|---|---|
| Five tab toggles drawn as bitmaps (MTheory tree, ordinary variables, entities, entity instances, findings) | A left side bar with **text tabs**: *Model*, *Variables*, *Entities*, *Findings* |
| A vertical strip of 10 icon-only toggles, incl. letters **R I C**, plus a **…** drop-down for plug-in node types | An **Insert** group in the top tool bar, icon + word: *MFrag*, *Resident*, *Input*, *Context*, *Variable*, *Edge*; plug-in node types (Decision, Utility…) appended to the same group as their own buttons, after *Edge*, not behind **…**; there is no "more types" drop-down. Below 1000 px they show icons only, like the rest of the group |
| Global row: icon-only *Execute Query*, *Turn to SSBN Mode*, *Save graph as an image*, *Options* | **Query…** (primary button), **Edit / Results** mode switch, **Export image**, **Options** |
| *KB: Default* + three icons (load, save, clear) | A **Knowledge base ▾** menu button: *Load findings…*, *Save findings…*, *Clear findings…*, then the KB name in the button's tooltip |
| Floating *Query* panel over the drawing, red ✕ / green arrow | A **query side panel** on the right, two steps, buttons with words (below) |
| Modal *Knowledge Base was successfully loaded* | A status-line message, no modal |
| MFrag shapes with gradients to white, black outlines | Flat fills from `CanvasPalette` roles; shapes kept (below) |
| Generated SSBN names `HarmPotential__st3_T0` | Shown as `HarmPotential(ST3, T0)`; files and the API keep the internal name |

## Layout

```
┌ Starship_MTheory — startrek.ubf ──────────────────────────────────────────────────────────────┐
│ [Edit | Results]   Insert: [▭ MFrag] [◯ Resident] [⏢ Input] [⬠ Context] [x Variable] [↗ Edge] │
│                    [◇ Decision] [⬡ Utility]       [Knowledge base ▾]  [▶ Query…]  [Export image] [⚙] │
├────────────────┬─────────────────────────────────────────────────────────┬────────────────────┤
│ Model Variables│  DangerToSelf_MFrag                                     │ Node               │
│ Entities Findi…│                                                         │  DangerToSelf(s,t) │
│ ────────────── │   ⬠ isA(s, Starship)   ⬠ isA(t, TimeStep)               │  Resident          │
│ 🔍 Filter      │                                                         │  States: Hi, Med…  │
│ ▾ Starship_MTh.│   ⏢ OperatorSpecies(st)   ⏢ HarmPotential(st, t)        │  Arguments: s, t   │
│   ▸ Danger…MFr │              ╲               ╱                          │  [Edit table…]     │
│   ▸ Starship…  │              ◯ DangerToSelf(s, t)                       │  Description …     │
│                │                                                         │                    │
├────────────────┴─────────────────────────────────────────────────────────┴────────────────────┤
│ Knowledge base loaded: 6 entities, 9 findings.                                                 │
└────────────────────────────────────────────────────────────────────────────────────────────────┘
```

- **Left side bar** (resizable, 220 px default): the four text tabs, then the filter field, then the tab's tree. The
  tree keeps today's content. Counts are written as `(3)` in the secondary-text role, not blue.
- **Canvas:** the MFrag, with its name as a heading in the canvas (not a separate white strip).
- **Right inspector** (resizable, 260 px default, can be closed with ✕ and reopened from **View › Inspector**): today's
  per-node edit panes (`ResidentNodePane`, `InputNodePane`, context formula, ordinary-variable type) move here,
  with the description at the bottom. The query side panel uses the same column (it replaces the inspector while open).
- **Status line:** the one place for success messages, as in the core editor.
- Below 1000 px of window width the Insert group shows icons only, with tooltips; the order and the group label stay.

## The MFrag canvas

Shapes carry meaning in the MEBN literature, so they stay. The paint changes: flat fills and borders from
`CanvasPalette` roles, no gradients, no raw `Color.black` / `Color.white` (today in `UShapeContextNode`,
`UShapeInputNode`, `UShapeResidentNode`, `UShapeOrdinaryVariableNode`).

| Node | Shape | Fill | Border | Text |
|---|---|---|---|---|
| Resident | rounded rectangle | `nodeFill()` | `nodeBorder()`, plus a 3 px left bar in `badge(CHANCE)` | `text()` |
| Input | trapezoid | `nodeFill()` | dashed `nodeBorder()` | `text()`; tooltip *From MFrag X* |
| Context | pentagon | `canvas()` | `mutedText()` | `text()`, the formula as written |
| Ordinary variable | small pill | `selectionFill()` | none | `text()` |
| Decision, utility (MEDG) | as `docs/design/influence-diagram-nodes.md` | `decisionFill()`, `utilityFill()` | same | same |
| Selected | — | — | 2 px `accent()` | — |
| Edge | — | — | `arc()` | — |

- **Names:** the fit rules of `influence-diagram-nodes.md` §Full names, through `NodeCardSize` (#2051): fit, then cap at
  250 px, wrap to 2 lines, then ellipsis with the full name in the tooltip. Today's MFrag already fits most names;
  this rule keeps that and stops overflow.
- **Contrast:** text 4.5:1 against its fill, borders 3:1 against `canvas()` (WCAG 1.4.11), in both themes.

## Query: a side panel, two steps

Opened by **Query…** (or **Ctrl/⌘+Enter**). Replaces the floating panel.

```
┌ Query ─────────────────────── ✕ ┐     ┌ Query ─────────────────────── ✕ ┐
│ 1  What do you want to know?     │     │ 2  For which entities?            │
│ 🔍 Filter                         │     │ DangerToSelf(s, t)                │
│ ○ CloakMode(st)                  │     │ s  Starship   [ST0          ▾]    │
│ ● DangerToSelf(s, t)             │     │ t  TimeStep   [T0           ▾]    │
│ ○ DistFromOwn(st, t)             │     │                                   │
│ …                                │     │                                   │
│            [Cancel]  [Next ›]    │     │   [‹ Back]  [Cancel]  [Run query] │
└──────────────────────────────────┘     └───────────────────────────────────┘
```

- Step 1 lists the resident nodes, with their arguments. A node with no arguments skips step 2.
- Step 2: one row per argument; the argument name and its **type** are labels (today they are light pills, unreadable in
  dark, #573), the value is a combo of that type's entities.
- **Run query** runs the SSBN build; the panel shows a progress line and **Cancel** while it runs.
- When it finishes, the editor switches to **Results** mode (today's SSBN view, which already uses the BN cards).
- **Edit / Results** switch: Results is enabled once a query has run; switching back keeps the result.

### States and errors

| Case | What the user sees |
|---|---|
| No resident nodes | Step 1: *This MTheory has no resident nodes yet. Add one with Insert › Resident.* |
| An argument type has no entities | Step 2, under that row: *No Starship entities. Add them in the Entities tab, or load findings.* **Run query** disabled. |
| SSBN build fails | Panel stays open; red line with the reason in words and the MFrag name, plus **Show details** (the log). |
| Build takes > 2 s | Progress line *Building the network… (MFrag 3 of 7)* and **Cancel**. |
| Knowledge base loaded | Status line *Knowledge base loaded: 6 entities, 9 findings.* No modal. |
| Load fails | Status line in the warning role + **Show details**. |

## Findings tab

- Buttons with words: **Add finding**, **Remove**, **Undo** (today: **+** and a yellow arrow).
- The finding editor (`Finding: StarshipClass`) shows the argument labels in the text role (unreadable today, #573).

## Results mode

- SSBN node names shown as `Name(ARG1, ARG2)`. The display name is built from the node and its arguments; nothing else
  changes (files, MCP, the internal name).
- Each argument is the entity instance's own name, exactly as the user entered it in the findings (`ST3`, `T0`), never
  an upper-cased or otherwise rewritten internal name.
- The evidence tree uses the same display names.

## MEBN Options (MEBN Gibbs, MEBN Noisy-MAX)

- SSBN algorithms as a vertical radio list with full names (fixes #666); each plug-in's parameters with a label
  (Noisy-MAX's `5.0E-5` gets *Leak probability* or the parameter's real name, from its code).
- Buttons **OK / Cancel**, as in the rest of the app (today *Confirm / Cancel*).

## Copy, English and Portuguese

| Key idea | English | Português |
|---|---|---|
| Tabs | Model · Variables · Entities · Findings | Modelo · Variáveis · Entidades · Evidências |
| Insert group | Insert: MFrag, Resident, Input, Context, Variable, Edge | Inserir: MFrag, Residente, Entrada, Contexto, Variável, Arco |
| Plug-in types | Each plug-in's own name for its node type (e.g. Decision, Utility) | O nome que cada plug-in dá ao tipo (ex.: Decisão, Utilidade) |
| Knowledge base menu | Knowledge base: Load findings…, Save findings…, Clear findings… | Base de conhecimento: Carregar evidências…, Salvar evidências…, Limpar evidências… |
| Query | Query… · Run query · Next › · ‹ Back | Consulta… · Executar consulta · Próximo › · ‹ Voltar |
| Step titles | What do you want to know? · For which entities? | O que você quer saber? · Para quais entidades? |
| Mode | Edit · Results | Edição · Resultados |
| Loaded | Knowledge base loaded: {n} entities, {m} findings. | Base de conhecimento carregada: {n} entidades, {m} evidências. |
| No entities | No {Type} entities. Add them in the Entities tab, or load findings. | Nenhuma entidade do tipo {Type}. Adicione na aba Entidades ou carregue evidências. |
| Clear findings confirm | Clear all findings? This can be undone with Edit › Undo. | Limpar todas as evidências? Dá para desfazer em Editar › Desfazer. |

Counts use ICU plurals (*1 entity / 2 entities*; *1 entidade / 2 entidades*). If **Clear findings** can't be undone
today, the confirm says *This can't be undone* / *Não dá para desfazer* instead, and that's what ships.

## Accessibility

- Every button has a visible word or, in the narrow layout, an accessible name equal to its tooltip.
- Keyboard: Tab order side bar → tool bar → canvas → inspector; **Ctrl/⌘+Enter** opens Query; **Esc** closes it.
- Contrast as above; nothing is told by colour alone (the resident bar comes with the shape; errors come with words).

## Delivery: three PRs, in order

1. **Chrome:** side-bar tabs, the top tool bar with words, the Knowledge base menu, the status-line messages, Options.
   Lands after the dark fixes #573 and #667 (which it must not undo).
2. **Canvas:** MFrag shapes on palette roles, name fitting through `NodeCardSize`, SSBN display names.
3. **Query panel:** the two-step side panel, its states, Edit/Results switch.

PR-OWL 2's polish (#2217) and MEDG's (#2218) follow on top; they reuse this chrome.

## Done when

- The three PRs merge with the product designer's `Design: ok` on each (the design-review wait rule applies).
- `tools/docs-screenshots/MebnTutorial` is updated to the new buttons, and its pictures, light and dark, EN and PT,
  replace `docs/assets/tutorials/mebn*/` and match this spec.
- The MEBN tutorial pages (`docs/tutorials/mebn.md` and the PT page) name the new buttons.
- The MEDG (`docs/assets/tutorials/medg*/`, e.g. `02-node-types.png` from #2125) and PR-OWL 2 tutorial pictures that
  show the MEBN tool bar are retaken in the chrome PR, or move with their own polish issues (#2218, #2217) if those
  land first; either way no tutorial picture shows the old tool bar after the three PRs.
- Unit tests cover the display-name format and the query panel's states; the shape classes have no raw colours.

## Decisions taken here (to revisit if Rommel disagrees)

- Keep the MEBN shapes (pentagon, trapezoid, rounded rectangle): they are in the literature and the tutorials.
- The query panel is a side panel, not a dialog, so the MFrag stays visible while choosing.
- **Findings** is the user-facing word for the knowledge-base contents in the menu (it is what users load and save);
  *Knowledge base* stays as the menu's name.
