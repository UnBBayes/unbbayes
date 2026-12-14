# Influence diagrams on the canvas: expected utilities and full node names

**Status:** In review — **Issue:** #1039 (spec for #626 and #625) — **Updated:** 2026-12-14

A UX spec by the Org · Product designer. It is the input to the build of #626 and #625, in the
desktop and the web editor, and it isn't the build itself.

## Problem

- **The answer isn't on the canvas (#626).** Compile `examples/bn/net/oil-wildcatter.net`:
  - chance nodes open as cards with their probabilities;
  - decision nodes (`Test`, `Drill`) and utility nodes (`Cost`, `Payoff`) stay small boxes with a name;
  - the expected utilities (Test: yes 22.5, no 20) show only in the evidence tree.

  So the point of the diagram, which option is best, is hidden from the main view.
- **Names are cut (#625).**
  - `Seismic` draws as `Sei...` and `Payoff` as `Pa...`.
  - A node's width comes from `Node.DEFAULT_SIZE`, and `.net` has no per-node size. Only a rename
    calls `resizeToFitText()` (#481), so a loaded file keeps the cut names.
- **The web draws the same nodes,** so both surfaces need one answer.

## The user and the job

- **A student following the influence-diagrams tutorial (#413):** they compile and want to see
  which decision is best, and by how much, without opening another panel.
- **A modeller checking a policy:** they set evidence and watch the best option change.
- **Anyone reading a network:** they want every node's name, whole.

## Goals and non-goals

- **Goals:**
  - Compiled decision nodes show each option's expected utility (EU) and mark the best.
  - Compiled utility nodes show their EU.
  - Every node name is drawn in full at the default zoom: wider nodes first, then two lines.
  - The same layout in light and dark, desktop and web, from `CanvasPalette`, `NodeStyle` and the
    web tokens.
- **Non-goals:**
  - New node shapes in edit mode. Rommel's "modernise the node shapes" is a separate visual-language
    pass, and this spec keeps today's pill, rectangle and diamond outlines.
  - A policy table view, and sensitivity of the decision to the utilities: Core 4.51 query actions.
  - Changing how EUs are computed. The numbers are the evidence tree's, through the same API that
    `AnalysisActions.ExpectedUtilities` uses.

## Design

### 1. Compiled decision node: a card with one row per option

```
  ╭──────────────────────────────╮
  │ ◆ Test                       │   ← header: violet decision badge, name (full; see §3)
  ├──────────────────────────────┤
  │ ▌ yes        best  EU  22.5  │   ← best row: tinted, bold, "best" tag, 3 px left bar
  │   no               EU  20    │
  ╰──────────────────────────────╯
```

- **The shape:** the compiled card (`NodeStyle.card`, `CARD_RADIUS`) with the chance-node card's
  header and row metrics (`HEADER_HEIGHT`, `STATE_ROW_HEIGHT`, `CARD_PADDING_X`). Its height is
  `NodeStyle.cardHeight(options)`. The decision badge in the header keeps the type readable.
- **Each row:**
  - the option name on the left;
  - the EU right-aligned in tabular figures, with the label `EU` in the secondary text colour before
    the number.
- **No bars.** EUs aren't probabilities: they can be negative, and they have no common scale across
  nodes. A bar from zero would mislead, and a bar normalised to the node would draw the worst option
  as "nothing". Numbers and a best mark say it plainly.
- **The best option** (highest EU; all tied options when they're equal to the displayed precision):
  - its row fill is the decision badge colour at alpha 28 (light) or 40 (dark);
  - it has a 3 px left bar in the full badge colour;
  - its name and number are bold;
  - it carries the word `best` in the secondary colour.

  Four cues, so colour isn't the only one.
- **A decision fixed by evidence** (the user chose an option):
  - that row gets the evidence treatment chance nodes already use: the `evidence()` tint, a check
    and the evidence border;
  - the other rows show `—` instead of an EU, in the secondary colour;
  - the `best` mark is dropped, because the user decided.
- **Number format:** the evidence tree's formatter, at most 2 decimals with trailing zeros trimmed
  (`22.5`, `20`, `-3.25`). Use the locale's grouping and decimal sign, and a true minus sign (U+2212)
  for negatives.
- **Width:** the widest of the header (§3) and `option + "best" + "EU " + number`, plus padding.
  Capped like chance cards at 250 px, with the option name ellipsised before the number is.

### 2. Compiled utility node: a one-row card

```
  ╭──────────────────────────────╮
  │ ⬥ Payoff                     │   ← pink utility badge, full name
  ├──────────────────────────────┤
  │   Expected utility      …    │
  ╰──────────────────────────────╯
```

- One row, labelled `Expected utility` (PT: `Utilidade esperada`), with the value given the
  current evidence and policy.
- The diamond stays the edit-mode shape. In compiled mode the badge carries the type, as for
  decision nodes. A 30 px diamond can't hold a number at a readable size.
- **A network with several utility nodes:** each shows its own EU. There's no total row on the
  canvas: the evidence tree keeps the total.

### 3. Full node names, in every mode

The rule, in this order:

1. **Fit the width.** On load (every format), on compile, on rename and on a language change, each
   node's width becomes `max(Node.DEFAULT_SIZE.x, NodeStyle.widthToFitLabel(nameWidth))`. Today's
   `resizeToFitText()` is the rule, run in more places.
2. **Cap the width** at 200 px in edit mode, and at the card's 250 px in compiled mode.
3. **Wrap to two lines** when the name is still too wide. Break at a space, `_`, `-` or a
   lower-to-upper case change (`SeismicResult` → `Seismic` / `Result`), else at the width. The
   node's height grows by one line.
4. **Ellipsis only past two lines,** and then the **tooltip shows the whole name** (it shows the
   name and description on every node already, where one exists).

- A width the user set by dragging the size handles wins over steps 1–2: keep it, and wrap.
- Files keep loading at the stored positions. Nodes grow from their **centre**, so arcs keep their
  direction. If two nodes then overlap, leave it: the user or auto-layout (#1729 on the Assistant
  side, a desktop action later) fixes it, and a load never moves nodes.

### 4. States

| State | Decision node | Utility node |
|---|---|---|
| Edit mode | unchanged: rectangle, full name (§3) | unchanged: diamond, full name |
| Compiled, no evidence | card with EUs, best marked | card with EU |
| Compiled, evidence elsewhere | EUs updated after each propagation, best re-marked | EU updated |
| Decision fixed by evidence | chosen row with evidence tint and check, others `—` | EU given that choice |
| EU not available (an option can't be reached, an inference error) | `—` in the row; the tooltip says why ("No expected utility: this option has zero probability under the evidence") | `—`, with the same tooltip |
| Compiling | the edit-mode shape stays until compile finishes; no spinner on the node (compile is synchronous today) | same |
| Selected, hovered | today's accent border and halo (`paintNodeCard`) | same |

### 5. Light and dark

Every colour comes from `CanvasPalette`; there's no raw hex in the shapes.

| Part | Light | Dark |
|---|---|---|
| Card surface, border, text | `nodeFill()`, `nodeBorder()`, `text()` | same roles |
| Decision badge, best bar | `0x7C3AED` (violet badge) | `0xA78BFA` |
| Best row fill | violet at alpha 28 | violet at alpha 40 |
| Utility badge | `0xDB2777` | `0xF472B6` |
| Evidence row | `evidence()`: `0x16A34A` tint | `0x4ADE80` tint |
| `EU`, `best`, `—` | the secondary text role (add `textSecondary()` if the palette lacks one) | same |

- **Contrast check (part of done-when):** bold text on the best-row tint is 4.5:1 or more in both
  themes. The 3 px bar against the card is 3:1 or more.
- The dark values follow today's `DARK` palette. When the dark-theme colours are redone (Rommel's
  feedback), these roles move with it, with no change here.

### 6. Web editor

- The same two cards, from the web editor's tokens (`web-editor-ux.md`, "The look"):
  - the decision card uses the decision accent;
  - the best row uses the same four cues;
  - the EU comes from the server's `expected_utilities` result, the MCP output schema's shape
    (`options`, `expectedUtilities`, `best`, `fixedByEvidence`).
- The same full-name rule, with CSS: `max-width`, a two-line clamp, then an ellipsis and a `title`.

### 7. Copy

| Key | EN | PT |
|---|---|---|
| EU label | `EU` | `UE` |
| best tag | `best` | `melhor` |
| utility row | `Expected utility` | `Utilidade esperada` |
| EU tooltip (on a decision row) | `Expected utility of choosing "{option}", given the current evidence` | `Utilidade esperada de escolher "{option}", dada a evidência atual` |
| no-EU tooltip | `No expected utility: this option has zero probability under the evidence` | `Sem utilidade esperada: esta opção tem probabilidade zero com a evidência atual` |

The strings go in the desktop's resource bundles, not in the shapes.

### 8. Accessibility

- The best option is marked by the word, the bold weight, the bar and the tint, never by colour alone.
- The canvas isn't reachable by a screen reader today. The evidence tree, which is, keeps the same
  numbers. The node tooltips carry the full name and the EU sentence.

## Key decisions

- **D1. Numbers, no bars, for EUs.** EUs have no zero or shared scale, and a bar implies one.
- **D2. Compiled decision and utility nodes become cards,** like chance nodes. One compiled-view
  language, and the badge keeps the type.
- **D3. Widen, then wrap, then ellipsise.** A name is identity: cutting it at six letters loses it.
  Widening alone breaks layouts with long names, so wrap at a cap.
- **D4. Never move nodes on load.** Positions belong to the file and the user.

## Done when

- `oil-wildcatter.net` and `car_buyer.net` compiled: every decision node shows each option's EU,
  matching the evidence tree, and the best is marked. Every utility node shows its EU. Painted
  screenshots (`printAll`) in light and dark, on desktop; browser screenshots on web.
- Setting `Test = yes` updates the EUs on `Drill`. Setting `Drill = no` as evidence shows the
  fixed-decision row and `—` on the others.
- `Seismic` and `Payoff` are drawn in full in edit and compiled mode, on load, with no manual resize.
  A test name of 40 characters wraps to two lines, and a 120-character one ellipsises with a tooltip.
- Unit tests:
  - the width rule;
  - the wrap points;
  - the best-option choice, including ties;
  - the EU formatter (negative values, trimmed zeros, locale).
- The contrast check in §5, recorded in the PR.
