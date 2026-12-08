# Web editor: a modern look in the UnBBayes palette, and the gap with desktop

**Status:** Approved (2026-12-08, Rommel: look first, then P0) — **Issue:** #895 — **Updated:** 2026-12-08

## Problem

The web editor (phase 2 of the [web platform](web-platform.md), #764) works end to end: a network
opens, nodes and arcs can be edited, the CPT can be typed, clicking a state enters evidence and the
beliefs update. After trying it, the project lead found three problems:

1. **It does not look modern.** The page uses browser-default buttons, links and inputs. There is no
   app shell: one wrapping text bar on top, a canvas, and a form-like panel on the right.
2. **It does not look like UnBBayes.** The desktop editor now draws nodes as cards with a type dot,
   azul→verde belief bars, a green ring and check for evidence, a light and a dark theme, and Lucide
   icons (`CanvasPalette`, `NodeStyle`, `SvgIcons`). The web editor uses its own blue, an orange
   "observed" bar on a yellow card, and no icons.
3. **It does much less than the desktop core.** See the [gap analysis](#feature-gap-web-vs-desktop) below.

| Desktop today (`main`) | Web today (`main`) |
|---|---|
| ![Desktop: Asia compiled, evidence on A, X and D](../assets/design/web-editor/today-desktop.png) | ![Web: the same network and evidence](../assets/design/web-editor/today-web.png) |

The node panel of the web editor today:

![Web node panel: name, states and the CPT as plain inputs](../assets/design/web-editor/today-web-panel.png)

## Goals and non-goals

- **Goals**
    - Someone who knows UnBBayes for desktop recognizes the web editor at once: same node cards,
      same colours for beliefs and evidence, same icons, same light and dark themes.
    - The web editor looks and feels like a current web tool (an app shell with a tool rail, side
      panels, a command palette, keyboard shortcuts, clear states for saved, pending and failed).
    - A learner can do in the browser everything a textbook exercise needs, without missing a desktop
      feature (the "P0" rows below), then the common modelling features (the "P1" rows).
    - One source for the colours, so the desktop and the web cannot drift apart.
- **Non-goals**
    - Plug-in formalisms (MEBN, OOBN, MSBN, PRM, MLN) and data mining in the web editor. They stay
      on desktop; the web editor may open their files later, read-only.
    - Login, sharing, presence and per-person evidence: phase 3 of the web platform. The mockup shows
      a **Share** button only to reserve its place.
    - Changing the desktop look. The desktop palette is the reference here.

## Design

### The look: the desktop's palette in a web app shell

![Mockup, light theme: tool rail, evidence panel, canvas of node cards, inspector with the CPT](../assets/design/web-editor/editor-light.png)

![Mockup, dark theme](../assets/design/web-editor/editor-dark.png)

The mockups are a static page, [`mockup.html`](../assets/design/web-editor/mockup.html) (open it
with `?theme=dark` or `?view=home` / `?view=palette`). They use the desktop's own values:

| Token | Light | Dark | From |
|---|---|---|---|
| Canvas, grid dots | `#F6F7F9`, `#D5DAE1` | `#121418`, `#2A2F38` | `CanvasPalette.LIGHT/DARK` |
| Card surface, border | `#FFFFFF`, `#CDD3DC` | `#1E2129`, `#343A46` | same |
| Text, muted text | `#111827`, `#525B6A` | `#E7E9EE`, `#A3ABB8` | same |
| Arc | `#7D8696` | `#7A8495` | same |
| Accent (selection, focus, primary button) | `#2563EB` | `#60A5FA` | same |
| Belief bar ramp, low → high | `#1F5FD1` → `#00A03E` | `#3B82F6` → `#22C55E` | `barColor(p)` |
| Evidence | `#16A34A` | `#4ADE80` | same |
| Type dot: chance, decision, utility | `#D97706`, `#7C3AED`, `#DB2777` | `#FBBF24`, `#A78BFA`, `#F472B6` | `badge(kind)` |
| Table header, warning | `#F3F4F7`, `#C2410C` | `#262A33`, `#FB923C` | same |
| Card radius, row height, bar height | 8 px, 20 px, 6 px | | `NodeStyle` |
| Font | Inter (FlatLaf's), tabular numbers | | `Theme` |
| Icons | Lucide plus the UnBBayes node icons | | `src/main/resources/icons/svg` |

The layout, from left to right:

- **Top bar:** the network's name (click to rename), a saved/version pill, search and commands
  (⌘K), undo and redo, theme, help, assistant (phase 4), export, share (phase 3).
- **Tool rail:** select, chance node, decision node, utility node, arc; auto layout, fit; analysis,
  learning. The icons are the desktop toolbar's, so a desktop user finds the same pictures.
- **Left panel:** **Evidence** is the desktop's evidence tree (every node, its states, beliefs and
  bars; click to observe, alt-click to rule out, a menu for soft evidence), with P(evidence) and
  **Clear all**. **Nodes** is an outline with a filter. **Scenarios** keeps named sets of evidence.
- **Canvas:** the desktop's cards. Evidence is the desktop's green ring, check and row tint (not
  orange on yellow). The selected node has the accent ring. Zoom controls and a minimap sit in the
  corners. A **Beliefs / Compact** switch shows full cards or the desktop's small edit-mode pills,
  for building large structures.
- **Inspector:** the selected node's name and description, its states as chips (drag to reorder),
  the CPT in the desktop's orientation (states as rows, parent combinations as columns, parents as
  header rows), the desktop's table functions (uniform, normalize, zeros → uniform), column sums with
  the bad ones in the warning colour, and **Apply** / **Revert**. Below, the node's belief.
- **Status bar:** connection, size, algorithm and time, evidence summary, language.

The home page lists the networks on the server, the examples, and recent files:

![Mockup: home page with New, Open, Drop, Examples and Recent](../assets/design/web-editor/home-light.png)

A command palette (⌘K) finds nodes and runs commands on them, including the analyses the action
layer already has (`evidence_impact`, `d_separated`):

![Mockup: command palette searching for "lung"](../assets/design/web-editor/palette-light.png)

### How it is built

```mermaid
flowchart LR
    Palette[CanvasPalette.java] -- test checks --> Tokens[tokens.css: CSS variables, light and dark]
    Tokens --> Shell[App shell: top bar, rail, panels, status]
    Tokens --> Cards[Node cards on React Flow]
    Icons[icons/svg: Lucide + UnBBayes] -- copied at build --> Shell
    Shell --> Store[NetworkStore: unchanged]
    Cards --> Store
```

- **Tokens.** `web/client/src/theme/tokens.css` holds every colour as a CSS variable, light and
  dark (`prefers-color-scheme`, with a toggle kept in local storage). A server test reads
  `CanvasPalette.LIGHT/DARK` and the CSS file and fails when they differ, so a palette change on
  desktop breaks the web build until it follows.
- **Icons.** The client build copies the SVGs from `src/main/resources/icons/svg` (ISC licence for
  Lucide, kept with the files), so both apps show the same icons.
- **Components.** Plain CSS on the tokens for the layout, cards and tables; a headless library
  (Radix UI primitives) only for the parts that are hard to make accessible: menus, dialogs,
  popovers, tooltips (decision D4).
- **No protocol change** for the look. The store, the reducers and the op protocol stay as they are.

## Feature gap: web vs desktop

What the desktop core (no plug-ins) does, whether the web editor does it, whether the action layer
already has it, and a priority. **P0**: a learner misses it in the first session. **P1**: everyday
modelling. **P2**: advanced. **P3**: leave on desktop for now.

| Area | Feature | Desktop | Web today | Action layer | Priority |
|---|---|---|---|---|---|
| Look | Node cards, belief ramp, evidence ring, icons | ✓ | ✗ | — | **P0** |
| Look | Dark theme | ✓ | ✗ | — | **P0** |
| Look | Evidence tree (all beliefs in one list) | ✓ | ✗ | `query` | **P0** |
| Editing | Undo and redo | ✓ (Edit menu) | ✗ (refused as ops) | inverse ops (#623) | **P0** |
| Editing | Node description | ✓ | ✗ | `rename_node` | **P0** |
| Editing | CPT functions: uniform, normalize table, zeros → uniform | ✓ | row normalize only | `set_cpt` | **P0** |
| Editing | CPT in the desktop's orientation, parents as header rows | ✓ | transposed | — | **P0** |
| Editing | Auto layout | — | code from #790, no button | `move_node` | **P0** |
| Evidence | Rule a state out (negative evidence) | ✓ (Ctrl+double-click) | shown, can't enter | `set_evidence {not}` | **P0** |
| Files | Find a network again (list of networks, recent) | ✓ (Recent files) | ✗ (only the URL) | needs a list endpoint | **P0** |
| Evidence | Soft / likelihood evidence | ✓ (dialog) | shown, can't enter | `set_evidence {likelihood}` | P1 |
| Editing | Decision and utility nodes (influence diagrams) | ✓ | opens, can't add | `add_node` is chance only; `expected_utilities` | P1 |
| Editing | Copy, cut, paste, select all | ✓ | ✗ | `batch` | P1 |
| Editing | Search and filter nodes | ✓ (Ctrl+F, Ctrl+L) | ✗ | — | P1 |
| Editing | Reorder states | ✗ | ✗ | `set_states` | P1 |
| Analysis | Evidence impact, d-separation | assistant only | ✗ | `evidence_impact`, `d_separated` | P1 |
| Analysis | Network check (default tables, rows not summing to 1) | assistant only | ✗ | `check_network` | P1 |
| Files | Image export (PNG, SVG) and print | ✓ | ✗ | — | P1 |
| Files | Examples gallery | ✗ | ✗ | `import` | P1 |
| Shell | Keyboard shortcuts (desktop's set, ⌘ on macOS) | ✓ | Delete only | — | P1 |
| Shell | Help link to the user guide | ✓ | ✗ | — | P1 |
| Editing | Align and distribute, node colour | ✓ | ✗ | `move_node` | P2 |
| Editing | Noisy-OR / Noisy-MAX tables | plug-in | ✗ | `set_cpt_noisy_or` | P2 |
| Analysis | Evaluation pane (PCC, MI, cost) | ✓ | ✗ | — | P2 |
| Inference | Other algorithms (likelihood weighting, Gibbs, LPE), MPE | ✓ (options, modules) | junction tree only | — | P2 |
| Evidence | Evidence files and scenarios (CSV multi-evidence) | ✓ | ✗ | — | P2 |
| Files | `.net.gz` in and out; `.dne` | ✓ | `.dne` in only | `import` | P2 |
| Learning | Learn structure or parameters from data | module | ✗ | learning PRs open | P2 |
| Inference | Junction tree view, compilation log | ✓ | ✗ | — | P3 |
| Editing | Continuous nodes, hierarchy folders | ✓ | ✗ | — | P3 |
| Plug-ins | MEBN, OOBN, MSBN, PRM, MLN, data mining | ✓ | ✗ | — | P3 |
| Web only | Share link, presence, per-person evidence | — | — | — | phase 3 |
| Web only | Assistant panel | ✓ | ✗ | MCP over HTTP (#851) | phase 4 |

## Key decisions

- **D1. Reuse the desktop's palette and node style, not a new brand.** The project lead asked to
  keep the desktop's look; the desktop look is already current (cards, ramp, Inter, Lucide). The web
  adds an app shell around it.
- **D2. One live view, with a Compact switch, instead of edit and compiled modes.** The web keeps
  beliefs live as you edit (the service recomputes them); Compact gives the desktop's small edit-mode
  nodes when structure matters more than numbers.
- **D3. CPT in the desktop's orientation by default, with a switch.** A desktop user reads the same
  table; the switch gives one row per parent combination, which fits narrow screens and long tables.
- **D4. Plain CSS on tokens, plus Radix UI primitives for menus, dialogs, popovers and tooltips.**
  Small bundle and full control of the look; accessibility comes from a tested library.

  | Option | For | Against |
  |---|---|---|
  | **CSS tokens + Radix primitives** | Looks exactly like desktop; accessible menus and dialogs; small | We style every part ourselves |
  | A component kit (MUI, Mantine) | Many ready parts | Its own look to fight; larger bundle |
  | Plain CSS only | No dependency | Accessible menus and dialogs are hard to get right |

- **D5. Undo before phase 3: each tab undoes its own ops.** The client sends the inverse op (the core
  has inverse actions since #623) as a normal op, so the server and the log need no change. Phase 3
  replaces it with per-author undo on the server.
- **D6. The tokens follow `CanvasPalette`, checked by a test.** One place decides the colours.

## Risks and open questions

- **Risk:** large networks with full cards on screen are slow. Compact view and React Flow's
  viewport culling reduce it; slice 10's Playwright run measures it on Alarm (37 nodes) and a 200-node
  network.
- **Risk:** the look work delays features. The plan does the shell and cards first (they touch every
  later slice), then features in small PRs.
- **Answered (Rommel, 2026-12-08):** he approved the direction in this doc as written, D1 to D6,
  with no decision changed: the Compact switch (D2), the CPT orientation (D3), Radix (D4, a new
  dependency) and client-side undo (D5) included.
- **Answered (Rommel, 2026-12-08):** the order is look first (slices 1 to 3), then the P0 features.
- **Question:** a server endpoint that lists networks (for the home page). It shows every network on
  the server to anyone who opens the page, which is fine while the server is local only (the
  hosting decision of 2026-12-07); with login it lists only yours.

## Plan

Each row is one issue and one small PR: slices 1 to 13 are #897 to #909.

| # | Slice | Priority | Done when |
|---|---|---|---|
| 1 | Tokens and themes: `tokens.css` from `CanvasPalette`, the palette test, dark mode toggle, Inter | P0 | Light and dark match the desktop values; the test fails on a changed colour |
| 2 | App shell: top bar, tool rail, status bar, icons from the desktop SVGs, styled buttons and inputs | P0 | No browser-default control left in the editor |
| 3 | Node cards like desktop (type dot, ramp, evidence ring and check), Compact switch | P0 | The Asia screenshot matches the desktop's side by side |
| 4 | Evidence panel (evidence tree), rule-out with alt-click, Clear all, P(evidence) | P0 | Hard and negative evidence from the panel and the canvas |
| 5 | Inspector: description, state chips, CPT in desktop orientation with switch, table functions, sums | P0 | The desktop's table operations all work in the web |
| 6 | Undo and redo per tab with inverse ops, ⌘Z / ⇧⌘Z | P0 | Undo of add, delete, move, CPT and evidence, with tests |
| 7 | Auto layout button (wire #790's ELK code) | P0 | One click lays out an imported network as one step |
| 8 | Home page: network list endpoint, examples, recent, drop a file | P0/P1 | A network can be found again without its URL |
| 9 | Command palette and shortcuts; search and filter nodes | P1 | ⌘K finds a node and runs its commands |
| 10 | Soft evidence dialog | P1 | Likelihood evidence entered and shown |
| 11 | Analysis panel: evidence impact, d-separation, network check | P1 | The three actions have a UI |
| 12 | Influence diagrams: decision and utility nodes in the action layer and the UI, expected utilities | P1 | The oil wildcatter example is built and solved in the browser |
| 13 | Copy, cut, paste; image export (SVG, PNG) | P1 | Paste keeps arcs; export matches the canvas |
| 14 | P2 rows of the table, one issue each, as demand shows | P2 | — |

Slices 1 to 3 are the visible "new look" and can be reviewed together on screenshots; slice 10 of
#764 (Playwright end-to-end) should land before slice 3 so the redesign is covered by a browser test.
