# MEBN Learning 2.0: one workspace from data to comparison

**Status:** In review — **Issue:** #2578 (tracking), with #2582 — **Updated:** 2026-12-23

**Context.** MEBN Learning learns a *multi-entity Bayesian network* (MEBN) theory, an **MTheory**, from
relational data. Version 0.2.0 added a desktop path, *Tools › Learn MTheory from data… (preview)*. It
samples data from an original MTheory, learns an MTheory back from the data, and compares the two
(#2582, #2578). It works, but it looks and feels like a developer tool. Rommel asked for "a huge revamp
to make it much more modern and compelling" (2026-12-23).

**Goal.** One window that takes a user through the whole cycle (set up, learn, review, query, compare)
on Core's look: FlatLaf, the canvas palette, the node cards, light and dark, English and Portuguese.
This page specifies MEBN Learning 0.3.0's desktop interface. **0.2.0 ships as it is.**

**In short:** a non-modal *workspace* window per run, with a step rail; a setup page of cards instead of
path fields; a progress timeline instead of a console; a dependency overview that marks what the learner
added and missed; one question asked of both models; a scorecard; and a native report with export.
Every measure comes from the run's own files (`report.json`, `mapping.json`, `cost.json`); the interface
computes none itself, so two averages the scorecard needs are added to the report (issue 1 of the plan).

## Problem

The 0.2.0 path, as its tutorial pictures show it:

| Step | Today | What is wrong |
|---|---|---|
| Set up | A modal dialog of five path fields (`LearnMTheoryDialog`) | Raw paths cut from the left; the program's path printed under its own empty field; "Population file (.json)" with no hint of what a population is; a *Preview* note in jargon |
| Learn | The same dialog's *Output* box | A console log, wide enough to scroll sideways; the status is an exit code ("exit code 4") |
| Review | Two MEBN editor windows (`ResultsView`) | The 2008 editor chrome (letter icons, gradient shapes, *KB: Default*); the learned MTheory's MFrags have generated names; nothing marks what changed |
| Query | Not offered | The user must open each model's query dialog and compare the numbers by eye |
| Compare | The report as rendered Markdown in a third window | Grid tables; a sha256 in the first line; the three windows overlap |

![Before: the Learn MTheory dialog](../assets/tutorials/mebn-learning-gui/light/02-dialog.png#only-light)
![Before: the Learn MTheory dialog](../assets/tutorials/mebn-learning-gui/dark/02-dialog.png#only-dark)

![Before: the results, three overlapping windows](../assets/tutorials/mebn-learning-gui/light/04-results.png#only-light)
![Before: the results, three overlapping windows](../assets/tutorials/mebn-learning-gui/dark/04-results.png#only-dark)

## The user and the job

- **Who:** a modeller or a student who has an MTheory (or one of the examples) and wants to know whether
  MEBN Learning can recover it from data, and where it goes wrong. Often a first-time user of MEBN
  Learning, following the tutorial (#2583).
- **The job:** *"Show me what the learner learned, how far it is from the original, and why."* Then:
  *"Try again with another seed or a bigger population, and compare."*

## Goals and non-goals

**Goals** (each is checked by a picture or a test, see [Done when](#done-when)):

- **G1.** One non-modal workspace window per run, reachable from *Tools › MEBN Learning…*, with five steps
  on a rail; the UnBBayes frame stays usable during a run.
- **G2.** Setting up a run needs no path typing for the shipped examples: the MTheory, its population file
  and a run folder are proposed; only the seed is asked.
- **G3.** Progress shows each pipeline step by name with its state and time; a failure names the step,
  keeps the finished steps' files, and offers *Run again*.
- **G4.** The learned MTheory is shown with its differences from the original on one canvas, marked by
  glyph and line style as well as colour.
- **G5.** One question can be asked of both models at once, answered with paired bars under the
  original's state names.
- **G6.** A scorecard and a native report present the run's measures in plain words, with export to
  HTML and Markdown.
- **G7.** Light and dark, English and Portuguese, keyboard reach for every action, WCAG AA contrast.

**Non-goals:**

- **New measures.** The interface shows what `report.json` has: structure, repair effort, tables
  (parameters) and questions. Held-out log-loss and decision lift (#1912, #2530) appear in the scorecard
  when the report carries them; this page adds no tile for a measure the pipeline does not compute.
- **Editing the population.** The population is read from its file and summarised. A population editor
  needs a pipeline option to write one; it is a later issue if users ask.
- **Learning from the user's own data** (not sampled from an MTheory). That is the learner's next product
  step, not this redesign; the workspace's rail leaves room for a *Data* step in front of *Learn*.
- **The MEBN editor itself.** Review, Query and Compare reuse the MEBN editor 2.0 parts
  (`mebn-editor-2.md`, #2206); this page does not respecify them.

## Design

```mermaid
flowchart LR
    S[1 Set up<br/>model, population, seed] -->|Learn MTheory| L[2 Learn<br/>timeline of the pipeline's steps]
    L -->|done| R[3 Review<br/>overview with differences]
    R --> Q[4 Query<br/>one question, both models]
    Q --> C[5 Compare<br/>scorecard, side by side, report]
    L -. failed .-> F[[the step that failed,<br/>its log, Run again]]
    C -->|Learn again…| S
    RUNS[(Runs list)] -->|Open| C
```

### The workspace

*Tools › MEBN Learning…* (replaces *Learn MTheory from data… (preview)*) opens one internal window,
**MEBN Learning — ‹MTheory› · run ‹n›**, maximised by default. It is not modal: the user can open, edit
and query other networks while a run works. Each run is a folder; reopening the folder reopens the
workspace on its last step.

- **Header:** the title *Learn an MTheory from data*, the line *‹MTheory› · seed ‹s› · run ‹n›*, and on the
  right three chips/buttons: *Development data* (from Review on: the report's own label), the program
  chip (*mebn-learning 0.2.0* with a dot in the accent role, or *mebn-learning not found* in the warning
  role), and **Runs…**.
- **Step rail** (left, 210 px): five steps, each with a number, a name and one line. A step is **done**
  (filled accent circle with ✓), **current** (ring and a tinted row), **available** (accent ring with its
  number: a later step once the run has results), **locked** (muted ring, the line says *After Learn*),
  or **failed** (warning ring with *!*). Any done or available step is one click away.
- **Page** (centre): one per step, below.
- **Action bar** (bottom): a status line on the left in the muted-text role; the step's buttons on the
  right, the primary one last.

### 1 · Set up

![After: Set up](../assets/design/mebn-learning-2/light/01-setup.png#only-light)
![After: Set up](../assets/design/mebn-learning-2/dark/01-setup.png#only-dark)

- **Original MTheory** card: a small overview picture of the model (the same drawing as Review, in the
  original's arcs), its name, file and folder, and two counts: *6 MFrags · 10 resident nodes* and
  *7 attributes are learned; 3 relations are given*. **Change…** opens the file chooser on `.ubf`. When
  the workspace opens from a selected MTheory window (as 0.2.0 does), that MTheory is already chosen.
- **Population** card: a table of entity types and how many individuals each has, read from the
  population file, with the line *From ‹file›, with the given relations.* **Choose file…** picks another.
  The file next to the MTheory, `‹name›.population.json`, is proposed (0.2.0 already looks there).
- **Run options** card: **Seed** (a spinner, 0 or more) with **Randomize** and the line *The same seed
  gives the same data and the same result.*; **Learner** as a one-line summary of the defaults
  (*Up to 2 parents · aggregators VALUE, ANY · up to 10 questions*) with **Settings…**, which opens the
  options `e2e` takes (`--max-parents`, `--no-gates`, `--prior`, `--min-support`, `--aggregators`,
  `--max-queries`, `--max-cells`, `--timeout-ms`); **Run folder** proposed as
  `~/UnBBayes/MEBN runs/‹MTheory›/run-‹n›` (the next free number) with **Change…**.
- **Learn MTheory** is the primary button. It is enabled when the MTheory, the population and the
  program are set; otherwise the status line says what is missing, in the order the user fixes it.

**The program is missing:**

![After: Set up, with mebn-learning not installed](../assets/design/mebn-learning-2/light/02-setup-missing.png#only-light)
![After: Set up, with mebn-learning not installed](../assets/design/mebn-learning-2/dark/02-setup-missing.png#only-dark)

An inline card in the warning roles, above the form, not a modal: the install command for this release
in a read-only field, **Copy**, **Choose the program…** (today's file chooser, with 0.2.0's Windows
checks: `.exe` only, no `\\?\` paths) and **How to install** (the tutorial's section). The header chip reads
*mebn-learning not found*. The form stays editable, so the user can prepare the run while installing.

### 2 · Learn

![After: Learn, running](../assets/design/mebn-learning-2/light/03-learn.png#only-light)
![After: Learn, running](../assets/design/mebn-learning-2/dark/03-learn.png#only-dark)

A timeline of the pipeline's steps, in the user's words, each with its state icon (done, running,
failed, waiting), one line of detail and its time:

| Step (`cost.json` / progress event) | Label | Detail, from the run |
|---|---|---|
| `sample` | Sample data from the original | *25 of 34 ground nodes sampled (1 world)* |
| `import` | Read the data | *6 tables, 4 entity types* |
| `learn` | Learn the structure and the tables | *7 attributes, 2 arcs found* |
| `export` | Export to UnBBayes | *learned.ubf* |
| `compare` | Compare with the original | *Question 3 of 5 on both models: ObjectType(o1)*, with a progress bar |

The status line counts the elapsed time. **Cancel run** stops the program (0.2.0's `PipelineProcess`
already does) and leaves the finished steps' files. **▸ Show details** discloses the program's output,
as 0.2.0's *Output* box, in a monospaced, wrapping text area.

**It needs a pipeline change:** `mebn-learning e2e --progress json` writes one JSON line per event
on standard error, which `PipelineRun` reads (the stdout log stays as it is):

```json
{"event": "step", "step": "sample", "state": "done", "seconds": 1.317, "detail": {"ground_nodes": 34, "sampled_nodes": 25, "worlds": 1}}
{"event": "step", "step": "compare", "state": "running"}
{"event": "question", "index": 3, "of": 5, "node": "ObjectType", "arguments": ["o1"]}
```

The same issue adds two things to `report.json` that the pages need and it lacks today: a `summary` with
the two averages of the scorecard (`tables_tv_mean`, `answers_tv_mean`), and the **names** of the arcs the
learner's language cannot state (today only their count, `unstated_arcs`, and their reasons).

Without the option (an older program), the timeline falls back to 0.2.0's behaviour: one *Running…*
row and the output box open.

**A step failed:**

![After: Learn, stopped at Export](../assets/design/mebn-learning-2/light/04-learn-failed.png#only-light)
![After: Learn, stopped at Export](../assets/design/mebn-learning-2/dark/04-learn-failed.png#only-dark)

The failed step gets a ✕ in the warning role and a line of its own; the steps after it read *Not run*.
A card under the timeline says which step failed and its exit code, shows the last 5 lines of the step's
log (`logs/‹step›.log`) as the program wrote them, and explains the exit code in words (exit codes 2, 3
and 4 as `e2e.md` defines them; 0.2.0's strings `statusFailed2/3/4`). **Open log**, **Copy error**, and
**What the exit codes mean** (the doc). The action bar offers **Back to setup** and **Run again** (a new
run folder, the same options).

### 3 · Review

![After: Review, the learned MTheory with its differences](../assets/design/mebn-learning-2/light/05-review.png#only-light)
![After: Review, the learned MTheory with its differences](../assets/design/mebn-learning-2/dark/05-review.png#only-dark)

The entry view is a **dependency overview**: every resident node of the MTheory as a node card, grouped
in a frame per MFrag of the original, with an arc from each parent attribute to its child. It answers
the question users bring ("what did it learn?") in one picture; the MFrag-by-MFrag view is one click away
(**Overview | MFrags**), and **Open in the MEBN editor** opens `learned.ubf` as any MTheory.

- **Nodes** are the MEBN editor 2.0 resident cards (rounded rectangle, `nodeFill()`, the 3 px
  `badge(CHANCE)` bar, the name and its arguments), sized by `NodeCardSize`.
- **Arcs**, with **Show differences from the original** on (the default), take the status from
  `report.json` › `structure.arcs`:

  | Status | Line | Glyph at the midpoint | Colour role |
  |---|---|---|---|
  | in both | 1.6 px solid | none | `arc()` |
  | added | 2.6 px solid | **+** in a ring | `accent()` |
  | missing (in the original only) | 1.8 px dashed 7/5 | **−** in a ring | `warning()` |
  | reversed | 2.6 px solid | **⇄** in a ring | `accent()` |
  | other path | 1.6 px solid | **≈** in a ring | `mutedText()` |
  | can't be learned (in the original; the learner's language cannot state it) | 1.8 px dotted | **∅** in a ring | `mutedText()` |

  With it off, the canvas shows the learned model's arcs only, all in `arc()`.
- **Legend** under the canvas, with the counts in words: *Arcs: 1 in both · 1 added · 5 missing · 0 reversed · 2 can't be learned*. The last group matters: the
  original has 8 arcs, and the learner is compared on the 6 it can express. Leaving out `Speed → MTI` and
  `Speed → Speed` (its previous time step) would draw an original that isn't the user's.
- **Inspector** (right, 270 px) for the selected node: its MFrag; **Parents** and **Children**, each split
  into in both / missing / added; **States**, with a state the learner never saw marked *not in the data*
  (from `mapping.json` › `original_states` against `states`); **Table**: *Differs from the original by
  0.30 (mean total variation)* from `report.json` › `parameters`; and **Ask about it**, which opens Query
  on this node.
- **Names:** the learned model's generated MFrag names (`Object__Location_MFrag`) are never the main
  label: the overview groups by the original's MFrags through `mapping.json`.

### 4 · Query

![After: Query, one question asked of both models](../assets/design/mebn-learning-2/light/06-query.png#only-light)
![After: Query, one question asked of both models](../assets/design/mebn-learning-2/dark/06-query.png#only-dark)

- **Left:** *The report's questions*, the list from `queries.json`, each with how much the two answers
  differ (total variation); the selected one fills the form. **+ New question…** clears it.
- **Form:** *Ask ‹node› of ‹entity›*, *Given ‹findings›* with **+ Add a finding…**, as the MEBN editor 2.0
  query panel (two steps, Ctrl/⌘+Enter), with the entities of the run's population.
- **Answer:** for each of the **original's** states, two bars: *Original* in `arc()` and *Learned* in
  `accent()`, each labelled in words and with its percentage, so colour is never the only cue. A state the
  learned model does not have shows *Learned: not in the data* instead of a bar. Under it: *Differs by
  0.23 (total variation). Both answers are exact (junction tree on each SSBN).*
- **Ask both models** runs the question on both (the same headless query the report uses) and adds it to
  the list. **Copy answers** puts the table on the clipboard as text.

### 5 · Compare

![After: Compare, the scorecard and the two models side by side](../assets/design/mebn-learning-2/light/07-compare.png#only-light)
![After: Compare, the scorecard and the two models side by side](../assets/design/mebn-learning-2/dark/07-compare.png#only-dark)

- **Caution card** (warning roles), shown when the sample is small: *Small sample. 25 values from 1 world:
  expect large differences. Learn again with a bigger population to see the learner at work.* The
  threshold is the Research lead's call (pending, see [questions](#risks-and-open-questions)).
- **Scorecard:** one tile per measure the report has, each with a title, a large value, a one-line
  caption and **Details** (which scrolls the report to its section):

  | Tile | Value (this run) | Caption | From |
  |---|---|---|---|
  | Arcs recovered | 1 of 6, with a bar | +1 added · 2 more can't be learned | `structure.counts`, `repair_effort.unstated_arcs` |
  | Repair effort | 6 | edits to reach the original | `structure.repair_effort.distance` |
  | Tables differ by | 0.39 | mean total variation, 5 attributes | `summary.tables_tv_mean` (new) |
  | Answers differ by | 0.27 | mean total variation, 5 questions | `summary.answers_tv_mean` (new) |

  The two averages in the pictures were worked out by hand from this run's per-attribute and per-question
  values, because the report does not have them yet.
- **Side by side:** *Original* and *Learned*, each the overview at fit-to-pane, without diff glyphs (the
  two drawings are the difference). Selecting a node in one selects it in the other (linked selection).
- **Open the report** is the primary button; **Learn again…** goes back to Set up with the same model and
  population and the next run folder.

### The report

![After: the comparison report, native](../assets/design/mebn-learning-2/light/08-report.png#only-light)
![After: the comparison report, native](../assets/design/mebn-learning-2/dark/08-report.png#only-dark)

A native view of `report.json` (not the Markdown rendered as HTML): a title, then **In short**, one
sentence built from the measures (*the learner recovered 1 of the 6 arcs it can express and added 1; its answers differ
from the original's by 0.27 on average*); then *Structure*, *Tables*, *Answers* and *Repair effort*, each
a table in Core's table style (header in `tableHeader()`, no vertical lines, numbers right-aligned, status
cells with their glyph and role colour); then **Details**: the label (*Development data*), the seed,
`run.json`'s sha256 and the inputs' digests, moved out of the first line. **Export HTML…**, **Export
Markdown…** (the pipeline's own `report.md`) and **Open run folder** sit in the action bar.

### Runs

![After: the list of runs](../assets/design/mebn-learning-2/light/09-runs.png#only-light)
![After: the list of runs](../assets/design/mebn-learning-2/dark/09-runs.png#only-dark)

**Runs…** opens a list of the run folders under the runs root: run, MTheory, seed, when it finished, arcs
recovered, how much the answers differ, and its status (*done*, *cancelled*, *stopped at ‹step›*). **Open**
reopens the workspace on Compare (or on the failed step); **New run…** opens Set up; **Show in folder**.
A folder that is not a run (no `run.json`) is not listed.

## States

| Page | Default | Empty / first use | Loading | Error | Disabled |
|---|---|---|---|---|---|
| Set up | the proposed model, population, seed 1, next run folder | no MTheory window selected: the MTheory card says *Choose an MTheory (.ubf)* with **Choose…**; an example link opens `examples/mebn/VehicleIdentification` | — | each field's problem under the card (0.2.0's `problem*` strings, reworded below) | **Learn MTheory** until the three are set; the reason in the status line |
| Learn | the timeline | — | the running step | the failed-step card | **Cancel run** after the end |
| Review, Query, Compare | as pictured | a run without part (c) (`--no-queries`): Query says *This run asked no questions* with **Ask one now**; the Answers tile is left out | a question running: its row spins, the bars stay at the last answer | a question that fails: its row says why, in the warning role | the pages are *locked* before a run has results |
| Runs | the list, newest first | *No runs yet.* with **New run…** | reading the folders | a folder that can't be read: its row says so | — |

## Copy

The interface follows the UnBBayes language; the MTheory's own names stay as they are.

| | English | Português |
|---|---|---|
| Menu | Tools › MEBN Learning… | Ferramentas › Aprendizado MEBN… |
| Window | MEBN Learning — {mtheory} · run {n} | Aprendizado MEBN — {mtheory} · execução {n} |
| Header | Learn an MTheory from data | Aprender uma MTheory a partir de dados |
| Steps | Set up · Learn · Review · Query · Compare | Preparar · Aprender · Revisar · Consultar · Comparar |
| Step lines | Model, population, seed · Sample, learn, export · The learned MTheory · Ask both models · Scorecard and report | Modelo, população, semente · Amostrar, aprender, exportar · A MTheory aprendida · Pergunte aos dois modelos · Placar e relatório |
| Locked step | After Learn | Depois de Aprender |
| Set up | Set up the run · Original MTheory · Population · Seed · Randomize · Learner · Settings… · Run folder · Change… · Choose file… | Preparar a execução · MTheory original · População · Semente · Sortear · Aprendiz · Configurações… · Pasta da execução · Trocar… · Escolher arquivo… |
| Primary | Learn MTheory | Aprender MTheory |
| Missing program | UnBBayes needs the mebn-learning program to learn. Install it once: · Copy · Choose the program… · How to install | O UnBBayes precisa do programa mebn-learning para aprender. Instale uma vez: · Copiar · Escolher o programa… · Como instalar |
| Learn steps | Sample data from the original · Read the data · Learn the structure and the tables · Export to UnBBayes · Compare with the original | Amostrar dados da original · Ler os dados · Aprender a estrutura e as tabelas · Exportar para o UnBBayes · Comparar com a original |
| Learn buttons | Cancel run · Show details (the program's output) · Back to setup · Run again · Open log · Copy error | Cancelar execução · Mostrar detalhes (a saída do programa) · Voltar à preparação · Executar de novo · Abrir log · Copiar erro |
| Failed | {Step} failed (exit code {code}) · The last lines of {log} say why: | {Step} falhou (código de saída {code}) · As últimas linhas de {log} dizem por quê: |
| Review | Overview · MFrags · Show differences from the original · Open in the MEBN editor · In both · Added by the learner · Missing (in the original only) · Reversed · By another path · Can't be learned · not in the data | Visão geral · MFrags · Mostrar diferenças com a original · Abrir no editor MEBN · Nas duas · Adicionado pelo aprendiz · Faltando (só na original) · Invertido · Por outro caminho · Não pode ser aprendido · não aparece nos dados |
| Query | The report's questions · Ask {node} of {entity} · Given · + Add a finding… · Ask both models · Copy answers · Original · Learned · Differs by {tv} (total variation) | As perguntas do relatório · Perguntar {node} de {entity} · Dado · + Adicionar um achado… · Perguntar aos dois modelos · Copiar respostas · Original · Aprendida · Difere em {tv} (variação total) |
| Compare | Small sample. · Arcs recovered · {k} of {n} · Repair effort · Tables differ by · Answers differ by · Details · Open the report · Learn again… | Amostra pequena. · Arcos recuperados · {k} de {n} · Esforço de reparo · As tabelas diferem em · As respostas diferem em · Detalhes · Abrir o relatório · Aprender de novo… |
| Report | Comparison report: learned against original · In short: … · Export HTML… · Export Markdown… · Open run folder | Relatório de comparação: aprendida contra original · Em resumo: … · Exportar HTML… · Exportar Markdown… · Abrir pasta da execução |
| Runs | Runs · Open · New run… · Show in folder · done · cancelled · stopped at {step} · No runs yet. | Execuções · Abrir · Nova execução… · Mostrar na pasta · concluída · cancelada · parou em {step} · Nenhuma execução ainda. |

Counts use ICU plurals (*1 arc*, *2 arcs*). Numbers follow the locale (*0.27* / *0,27*). The mockups'
Portuguese pictures: [Set up](../assets/design/mebn-learning-2/light-pt/01-setup.png) and
[Compare](../assets/design/mebn-learning-2/light-pt/07-compare.png) (light), and the same in `dark-pt/`.

## Behaviour and keyboard

- **Ctrl/⌘+1…5** move between the steps a user can open; **Ctrl/⌘+Enter** runs the page's primary action
  (Learn MTheory, Ask both models); **Esc** in a running Learn asks nothing and cancels only after
  *Cancel run* is confirmed by a second Esc within 2 s (the status line says so).
- **Focus order:** header buttons, rail, page (top to bottom, left to right), action bar.
- **Undo** has no meaning here (a run is a folder); a cancelled or failed run keeps its folder.
- **The run folder is the state:** closing the workspace loses nothing; *Runs…* reopens any run.

## Accessibility

- Contrast: all text in `text()` / `mutedText()` on `nodeFill()` / `canvas()`, and the warning card's
  text on `warningFill()`, meet WCAG AA (4.5:1); the arc lines and glyph rings meet 3:1 against `canvas()`.
  Measured in both themes with `CanvasPalette.contrast` (the mockup program's `contrast` mode).
- **Two pairs do not pass** the 3:1 for interface parts: Core's `nodeBorder()` on `canvas()` (1.4:1 in light,
  1.6:1 in dark), and in light the chance badge bar on `canvas()` (2.97:1; dark is 11:1). A card is still
  found by its name and arguments, which pass as text. Both roles are Core's, so the product-wide design
  system decides them, not this page.
- No meaning by colour alone: diff arcs carry a glyph and a line style; paired bars carry *Original* /
  *Learned* labels; status cells carry ✓ / + / − / ! before the word.
- Screen-reader names: each rail step reads *Step {n}, {name}, {state}*; each arc in the overview's
  accessible table reads *{parent} to {child}, {status}*; each tile reads *{title}: {value}, {caption}*.
- Keyboard: every action above has a key path; the canvas offers its arcs as a list for screen readers
  (the inspector's Parents/Children).

## The parts, and the patterns they use

```mermaid
classDiagram
    class LearningWorkspace {
      +open(RunFolder)
      +show(Step)
    }
    class Step {
      <<enumeration>>
      SETUP LEARN REVIEW QUERY COMPARE
    }
    class RunModel {
      +request E2eRequest
      +state StepState[]
      +comparison Comparison
    }
    class PipelineRun {
      +start(E2eRequest)
      +cancel()
    }
    class ProgressListener {
      <<interface>>
      +step(name, state, seconds, detail)
      +question(index, of, node, args)
    }
    class Comparison {
      +arcs ArcStatus[]
      +parameters
      +questions
      +stateNames(attribute)
    }
    class DiffOverlay
    class LinkedSelection
    class RunsRepository {
      +list() RunFolder[]
    }
    LearningWorkspace --> RunModel : mediates pages
    LearningWorkspace --> Step
    PipelineRun --> ProgressListener : notifies
    RunModel ..|> ProgressListener
    RunModel --> Comparison : read from report.json, mapping.json
    DiffOverlay --> Comparison
    LinkedSelection --> DiffOverlay
    RunsRepository --> RunModel : reopens
```

| Part | Pattern | Why |
|---|---|---|
| `LearningWorkspace` | **Mediator** between the pages; **State** for the rail (done, current, available, locked, failed) | Pages never call each other; enabling a step is one rule in one place |
| `PipelineRun` + `ProgressListener` | **Command** (a run that can be cancelled) and **Observer** (progress events) | 0.2.0's `PipelineRun` already runs the program; the listener replaces parsing the console |
| `Comparison` | **Adapter** over `report.json` and `mapping.json` | The pages never read JSON; state names come from the mapping in one place |
| `DiffOverlay` | **Decorator** on the MEBN editor 2.0 canvas | The editor's canvas stays unaware of learning; the overlay draws status lines and glyphs on top |
| `LinkedSelection` | **Observer** shared by the two Compare canvases | Selecting in one selects in the other |
| `RunsRepository` | **Repository** over the runs root | The list and *Open* read folders through one class; a folder without `run.json` is skipped |

## Key decisions

- **D1. A non-modal workspace per run, not a modal dialog** (CoS, 2026-12-23). A run takes from seconds
  to minutes, and its results need a home; a modal blocks the editor for both.
- **D2. A dependency overview as the review entry, not two MFrag editors.** The learned MTheory's MFrags
  do not match the original's one to one (`Object__Location_MFrag`); an overview grouped by the
  original's MFrags shows the difference in one picture. The MFrag view stays one click away.
- **D3. Differences by glyph and line style as well as colour.** WCAG 1.4.1; and dashed alone already
  means something else in the Bayesian-network learning review (#1672).
- **D4. Every measure from the run's files.** The interface reads `report.json`, `mapping.json` and
  `cost.json` and computes no measure, averages included, so the GUI and the headless report cannot disagree.
- **D5. Answers under the original's state names.** `mapping.json` maps the learner's states
  (`Object__ObjectType_s0`) to the original's (`NonVehicle`); a state the data never showed is said in
  words.
- **D6. Show only the measures the report has.** No empty tiles for held-out log-loss or decision lift;
  they appear when the pipeline adds them.
- **D7. Reuse the MEBN editor 2.0 canvas and query panel** (Rommel, 2026-12-23, on #2206: "A"). The parts of
  this page that don't need them are built in parallel. Rommel also asked for a **new MEBN editor design
  first**, as part of a product-wide revamp, so the node cards, canvas and query panel pictured here follow
  that design when it is out, not the current `mebn-editor-2.md`.

| Option for Review's canvas (D7) | For | Against |
|---|---|---|
| **MEBN editor 2.0 canvas + `DiffOverlay`** | One look for MEBN everywhere; the overlay is small | Waits for #2206's canvas PR |
| A canvas of MEBN Learning's own | No dependency | Two MEBN canvases to keep in step; thrown away later |
| The 0.2.0 editor windows, restyled | Least work | Keeps the gradient shapes and letter icons; no diff |

## Risks and open questions

- **Risk: the product-wide design system changes the look pictured here.** Mitigation: the flow, the states
  and the copy don't depend on it; colours and shapes are palette roles, so the mockups can be repainted.
- **Question (Research lead):** the *Small sample* threshold. Proposed: show the card when the run sampled
  fewer than 200 ground nodes or one world only; the Research lead confirms or picks another rule.
- **Risk: the progress events change the pipeline's interface.** Mitigation: an option (`--progress json`)
  on standard error; without it, the workspace falls back to 0.2.0's single *Running…* row.
- **Risk: big MTheories crowd the overview.** Mitigation: the overview fits to the pane and zooms; above
  30 residents it opens on the MFrag view with a list of differences, and the overview is one click away.
- **Risk: the tutorial (#2583) and its pictures change.** Mitigation: the tutorial issue of this plan
  retakes them with `tools/docs-screenshots/LearnMTheoryTutorial`, EN and PT, light and dark.

## Plan

Each row is one issue for the PM to place in MEBN Learning 0.3.0, filed when this page merges. Rows 1–6
need nothing from the MEBN editor; rows 7–9 wait for its new design, canvas and query panel.

| # | Builds | Done when |
|---|---|---|
| 1 | Pipeline (Python): `e2e --progress json`, step and question events on standard error; `report.json` gains `summary` and the names of the unstated arcs | A test reads the events of a run of the example and finds the five steps in order, with `seconds` equal to `cost.json`'s; the example's report names `Speed → MTI` and `Speed → Speed` |
| 2 | The workspace shell: window, header, step rail, action bar, *Tools › MEBN Learning…* | A scenario test opens it on a run folder and on an empty one; the rail's five states have a unit test; pictures in both themes |
| 3 | Set up: the three cards, the proposed run folder, Settings…, the inline missing-program card | Pictures `01-setup` and `02-setup-missing` in EN and PT, light and dark, match this page; the 0.2.0 checks (Windows paths, non-empty folder) still hold |
| 4 | Learn: the timeline on the progress events, Cancel, Show details, the failed-step card | A fake program (`FakeMebnLearning`) drives done, running, failed and cancelled; pictures `03` and `04` |
| 5 | `Comparison` over `report.json` and `mapping.json`; the scorecard; the native report and its export | Unit tests on the example run's files reproduce every number on this page; `08-report` picture; exported HTML opens in a browser |
| 6 | Runs: the list, Open, New run…, Show in folder | A test lists three folders (done, cancelled, failed) and skips a non-run folder; `09-runs` picture |
| 7 | Review: the dependency overview with `DiffOverlay`, the legend, the inspector (after MEBN 2.0's canvas) | Arc styles and glyphs as the table above; a test checks that each status draws its glyph; `05-review` |
| 8 | Query: both models, paired bars, the report's questions (after MEBN 2.0's query panel) | The example's five questions give the report's numbers; `06-query` |
| 9 | Compare: side by side with `LinkedSelection`, the caution card | Selecting in one canvas selects in the other (test); `07-compare` |
| 10 | Tutorial and pictures, EN and PT (with #2583) | The GUI tutorial follows the five steps; every picture retaken with `LearnMTheoryTutorial` in both themes |

## Done when

- Each issue's PR has the product designer's `Design: ok`, with pictures in light and dark and, for the
  pages with words, Portuguese.
- The implemented screens match the mockups' layout and copy; differences are listed in the PR and agreed.
- No 0.2.0 behaviour is lost: the Windows program checks, the non-empty-folder refusal, the exit-code
  messages, Cancel.

## The mockups

The pictures under `docs/assets/design/mebn-learning-2/` are painted by
`tools/design-mockups/MebnLearning2Mockups.java` (never shipped): real Swing components on Core's FlatLaf
theme and `CanvasPalette`, painted with `printAll`, with the data of a real `mebn-learning e2e` run of
`examples/mebn/VehicleIdentification` with seed 1. **Illustrative, not from that run:** the failed export,
the moment shown while learning, and the other rows and the times in the runs list. To repaint them after a change, from the repository
root, with an UnBBayes 4.50.0 (or later) download unpacked in `$U`:

```bash
export JAVA_TOOL_OPTIONS="-javaagent:<dev-display>/window-placement.jar -Dapple.awt.UIElement=true"
javac -d /tmp/mock -cp "$U/unbbayes.jar:$U/lib/*" tools/design-mockups/MebnLearning2Mockups.java
for theme in light dark; do
  java -Dunbbayes.theme=$theme -Duser.language=en -cp "/tmp/mock:$U/unbbayes.jar:$U/lib/*" \
    MebnLearning2Mockups docs/assets/design/mebn-learning-2/$theme
done
```

Pass `-Duser.language=pt -Duser.country=BR` and a screen name (`01-setup`, `07-compare`) for the
Portuguese pictures. The program shows no window; the agent keeps any window off the main screen.
