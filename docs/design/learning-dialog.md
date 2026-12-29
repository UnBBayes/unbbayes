# Learning dialog flow

**Status:** Windows replaced by [Learning 2.0](learning-2.md); decisions D2, D4 and D6 still hold — **Issue:** #1082 (with #491, #492, #1083, #1084, #889, #391) —
**Updated:** 2026-12-16 (update with new data, #2207; look, from the UX audit #1811)

## Problem

*Tools > Learning* is a chain of separate windows, each written on its own between 2001 and 2006:

| Step today | Class | What is wrong |
|---|---|---|
| Pick a file | `LearningModule.triggerFileChooser` | `.txt` only, whitespace-separated, no header handling (#1084) |
| Pick variables | `ChooseVariablesWindow` | Hard-coded text, a typo ("believe network"), no owner window (#492) |
| Use a compacted file? | `CompactFileWindow` | A yes/no question most users can't answer; hard-coded text (#492) |
| Order, paradigm, algorithm, metric | `OrdenationWindow` (+ `OptionsWindow`, `RelationsWindow`) | Defaults to K2 + MDL with the file's column order (#1083); "Ordenation"; mixed EN/PT (#492) |
| Review the arcs | `LearningPNEditionDialog` (core) | Fixed 550 × 470, so most of the network is off screen and names are cut (#491) |
| Learn the numbers | `ProbabilisticController` | Runs without a step the user can see |

The default is the worst part. On the benchmark (`docs/developer/learning-benchmark-results.md`, 10,000
cases), K2 with the file's order scores a worse CPDAG SHD than **no arcs at all** on Asia, Child, Insurance
and Alarm. A user who clicks *Continue* through the defaults gets a network that is wrong in a way they
can't see.

Four issues in the Learning 1.15.0 release (#491, #492, #1083, #1084) change the same windows. Without
one flow to build toward, each fix lands in a different window and the next one undoes it.

## Goals and non-goals

**Goals** (each is checked by a test or a screenshot in the issue that builds it):

- **G1.** One owned, modal dialog with five steps: data, variables, learner, options, review. It opens
  over the UnBBayes frame and is sized to the screen.
- **G2.** The default learner is the benchmark's best: someone who accepts every default gets a CPDAG SHD
  no worse than pgmpy's best learner on 4 of the 5 benchmark networks (#1083).
- **G3.** K2 without a variable order shows a warning on the options step, before the run (#1083).
- **G4.** CSV with a header row loads, as does today's whitespace `.txt` (#1084).
- **G5.** Every text comes from the EN and PT bundles; none is hard-coded (#492, test).
- **G6.** The review step shows the whole learned network, fitted to the window, with full node names (#491).
- **G7.** Everything that worked in 1.14 still works: the `ConstructionController` entry points, TAN/BAN
  (they reuse the steps that apply to them), the compacted-file format, and the API.

**Non-goals:**

- **The Learning 2.0.0 wizard** (strategy, phase 7): a new public API and removing the 1.x windows. This
  flow is built so the wizard can host its steps later. It removes nothing now.
- **Arc review with bootstrap strength and constraints** (Learning 1.22, #1095, #1096). The review step
  leaves room for them and adds nothing here.
- **Continuous data.** The data step still reads discrete states only.
- **Learning as actions for MCP** (1.16.0, #736).

## Design

```mermaid
flowchart LR
    D[1 Data<br/>file, format, preview] --> V[2 Variables<br/>include, class for TAN/BAN]
    V --> L[3 Learner<br/>default: GES + BIC]
    L --> O[4 Options<br/>score, order, relations]
    O -->|Learn| R[5 Review<br/>whole network, edit arcs]
    R -->|Finish| N[Network with CPTs<br/>in a new window]
    O -. K2 without an order .-> W[[warning]]
```

**One dialog, five panels.** `LearningDialog` (a `JDialog`, owned by the UnBBayes frame, modal) shows
one panel at a time, with *Back*, *Next* and *Cancel*. The last two steps use *Learn* and *Finish*.
Each panel is a small class that reads and writes one shared object:

```java
/** What the user chose; the dialog's only state. Plain data, so a test can build one. */
final class LearningRequest {
    File dataFile; DataFormat format;            // step 1
    List<String> variables; String classVariable; // step 2 (class only for TAN/BAN)
    Learner learner;                              // step 3
    Score score; List<String> order;              // step 4
    StructureConstraints constraints;             // step 4 (today's RelationsWindow)
    Map<String, String> options;                  // step 4 (today's OptionsWindow)
}
```

`LearningRequest` is the **State/Memento** of the flow. The panels are **Strategy** objects behind
one interface (`LearningStep`: `title()`, `load(request)`, `save(request)`, `validate()`). The dialog is a
small **Mediator** that moves between them. A test drives the flow without showing a window: it builds a
`LearningRequest` and calls the runner directly.

**The run.** *Learn* calls one method,
`LearningRunner.learn(LearningRequest) → ProbabilisticNetwork`, on a `SwingWorker`. The step shows
progress and a working *Cancel*. The runner maps the request onto today's `AlgorithmController`
(the 4-string paradigm, algorithm, metric and parameter call), so no learner changes in this release.
The 2.0.0 API later replaces the runner's body, not the dialog.

**Steps in detail:**

1. **Data.** A file field with *Browse*. The format is detected and can be overridden: comma, tab or
   whitespace; header row yes or no; the default is from the first line. A preview of the first 10 rows,
   and the number of rows and variables. The compacted-file question (`CompactFileWindow`) becomes a
   check box, *"The last column counts repeated rows"*, ticked automatically when the file looks
   compacted. Load errors show here, not in a separate message box.
2. **Variables.** A table: include check box, name, number of states, first states. *Select all* and
   *Select none*. For TAN and BAN, a *Class variable* combo box at the top (today a separate window that
   errors in Portuguese).
3. **Learner.** A short list of learners with one line each on when to use it. The default is at the top,
   marked *Recommended*. The other choices come from the release's list (`OrdenationWindow` today: K2, B,
   hill climbing, tabu, GES, MMHC, PC-stable; CBL stays hidden, #391).
4. **Options.** Only what the chosen learner reads: the score (BIC, BDeu with its prior size, MDL, …), the
   variable order (the list with *Up* and *Down*, shown only for K2 and B), the required and forbidden
   arcs (today's *Relations*), and the advanced options (today's `OptionsWindow`). The K2 warning sits here.
5. **Review.** The learned structure in a graph pane that fits the network on open, with zoom and full
   node names. The arcs can be added, removed or reversed as in `LearningPNEditionDialog` today. A line
   above the graph says which learner and score made it. *Finish* learns the CPTs
   (`ProbabilisticController`) and opens the network in a new window, as today.

## Update with new data (incremental learning, #2207)

The Incremental Learning plug-in reaches the same goal by its own five dialogs: three file choosers
(network, *frontier set* `.obj`, training set), the structure window, then two save choosers. Nothing says what
a frontier set is. Its instructions sit in the choosers' *Files of Type* box, and after the update nothing
says what changed (UX audit, #1811). The fix: the same dialog gains a second way in.

- **Entry:** Incremental Learning imports Learning, not the reverse, so the update path plugs in through an
  extension point. Learning declares `LearningEntry` (a JPF extension point: a name, a description and a
  `LearningStep` list). Learning's own entry is **Learn a new network**. Incremental Learning contributes
  **Update a network with new data**.
  - With two or more entries, the data step starts with a choice between them.
  - With Incremental Learning not installed, there is one entry: the choice row isn't shown, and *Tools >
    Learning* looks exactly as in phases 1–4.
  - *Tools > Incremental Learning* opens the same dialog with its entry already selected.
- **Data step (update):** two file fields, **Network** and **New data**, plus the preview. The frontier set
  isn't a field the user fills in. It is the network's **learning state**, a file kept next to the network
  (`clinic.net` → `clinic.learning-state`; the reader still accepts `.obj`), found automatically.
  - State found: a line says *Uses the counts saved at the last update ({date}).*
  - No state: a line says *First update: UnBBayes stores the counts of this data; the next update compares
    with them.* The network is unchanged this time, which is how the algorithm works today; the tutorial
    says so.
  - A different `.obj` can still be chosen under **Advanced**.
- **Variables and learner steps:** skipped. The update keeps the network's variables and uses the plug-in's
  own learner.
- **Review step:** the same graph. In 1.15.0 a dashed arc already means *oriented for you, click to
  reverse* (#1672, #1906), so the update uses other cues:
  - an **added** arc is 2 px in the accent role, with a small **+** at its midpoint;
  - a **removed** arc is a thin line in the muted-text role at 50% opacity, with a small **✕** at its
    midpoint, and can't be clicked.
  - A summary line above the graph names them in words, so the colour isn't the only cue, e.g. *2 arcs added
    (into Asia, into Tuberculose), none removed.*
- **Finish:** one save step for both files. **Save as** proposes `clinic-updated.net`, and the learning state
  is saved beside it under the same name. No second chooser.

| | English | Português |
|---|---|---|
| Choice | Learn a new network · Update a network with new data | Aprender uma rede nova · Atualizar uma rede com dados novos |
| Fields | Network · New data | Rede · Dados novos |
| State found | Uses the counts saved at the last update ({date}). | Usa as contagens salvas na última atualização ({date}). |
| First update | First update: UnBBayes stores the counts of this data; the next update compares with them. | Primeira atualização: o UnBBayes guarda as contagens destes dados; a próxima atualização compara com elas. |
| Summary | {n} arcs added ({list}), {m} removed. | {n} arcos adicionados ({list}), {m} removidos. |

ICU plurals for the counts. A phase 5 builds this path (the `LearningEntry` extension point in Learning,
the contribution in Incremental Learning) after phase 3 (the dialog). It reuses the steps, and
its scenario test drives both updates of the incremental-learning tutorial.

## Look (from the UX audit, #1811)

What the current windows show, and the dialog must not repeat:

- 12 px padding inside every step; no text touching the frame.
- A step line under the title: *Step 2 of 5: Variables* / *Passo 2 de 5: Variáveis*.
- *Back* / *Next* / *Cancel* at the bottom right, the default button last; never a lone *OK* beside a list.
- Empty fields and zero progress bars are hidden until they mean something. Greyed controls say why in a
  tooltip, e.g. *Needs a variable order: choose K2 or B* for the order list.
- The review graph fits the window on open, with no node cut off (#491), in both themes.

## Key decisions

- **D1. One dialog with steps, not five windows.** The windows today open one after another with no owner,
  no *Back* and no shared state. One dialog fixes owner, size, *Back* and bundles in one place, and the
  2.0.0 wizard can reuse the panels.
- **D2. The default learner is GES with BIC.** It is the best single learner in the plug-in (finding 1
  of `docs/developer/learning-benchmark.md`). At 10,000 cases it is the only learner within 1 of the
  true-order upper bound on four of the five networks (Asia 0.7, Sachs 0.0, Child 0.0, Alarm 5.0), and it
  beats both pgmpy baselines on every network. Insurance is hard for every learner: in the
  benchmark of 12 December the bootstrap-averaged tabu search did better there (25.3 against GES's 29.3), in that of
  28 December it didn't (34.3, finding 2); it runs 50 searches and belongs to 1.22's review work. GES runs in under 1 s on Alarm. #1083 makes the change and
  pins it with a test. If a later benchmark picks another learner, only the default constant and that
  test change.
- **D3. Show the orientation GES could not decide.** GES learns an equivalence class: some arcs have no
  direction the data can tell. The review step draws those as undirected lines and keeps
  `GES_DAG`'s direction for the CPTs, with a note saying the data can't orient them. The user can reverse
  any of them before *Finish*.
- **D4. Warn on K2 without an order; don't block it.** K2 is still right when the user knows the order.
  The warning names the benchmark result, and offers *Use the recommended learner* as a one-click switch.
- **D5. Old entry points stay, and call the new runner.** `ConstructionController(File, MainController)`
  and the TAN/BAN controllers still work, so plug-ins and scripts built on 1.x don't break (versioning.md,
  section 4: a minor release can't remove public API).
- **D6. Steps hide what doesn't apply.** The order list appears only for learners that read it (K2, B);
  the class variable only for TAN and BAN. Fewer controls means fewer wrong runs.

| Option for the default (D2) | For | Against |
|---|---|---|
| **GES + BIC** | Best single learner: within 1 of the upper bound on 4 of 5 networks at 10,000 cases, ahead of pgmpy on all 5; under 1 s on Alarm | Returns an equivalence class: needs D3 |
| Tabu + BIC | A DAG, no undirected arcs; close on Sachs and Child | Worse on Insurance (38.0) and Alarm (25.3) |
| Tabu + BIC with bootstrap 50 | Best on Insurance (25.3) | 50 runs: about 50× slower (3.6 s on Sachs); bootstrap is 1.22's review work |
| K2 + MDL (today) | No change | Worse than no arcs on 4 of 5 networks |

## Risks and open questions

- **Risk: GES at 1,000 cases is weaker** (Sachs 14.0, Child 10.7). Small data sets are common in tutorials.
  Mitigation: #1083's test covers both 1,000 and 10,000 cases. If GES loses at 1,000, the default switches
  by size (GES at 5,000 rows or more, tabu below), and the review step shows which one ran.
- **Risk: the tutorial and its screenshots change** (#826, #1086). Mitigation: those issues come after
  this flow lands, and the page tests catch stale numbers.
- **Risk: TAN and BAN break.** They share `ChooseVariablesWindow` and the class prompt. Mitigation: their
  golden tests (`LearningAlgorithmsGoldenTest`) run the runner, not the windows. A scenario test drives
  the TAN path through the dialog.
- **Question: should the old windows be deprecated in 1.15.0** (`@Deprecated`, kept until 2.0.0)?
  Proposed yes. The Learning reviewer and the TL decide on this PR.
- **Question: does the review step keep the core's `LearningPNEditionDialog`** (fix its size, #491), or use
  a new panel in the Learning module? Proposed: keep the core class and make it resizable and fitted, since
  core 4.49.0 is out and a new core is a release of its own. #491 decides when it is built.

## Plan

Each phase is an issue of Learning 1.15.0. A phase merges on its own, and the old flow keeps working
until phase 3.

| Phase | Builds | Done when |
|---|---|---|
| 1 | `LearningRequest`, `LearningRunner` and its tests (#1083's default and warning logic lives here) | The runner reproduces today's K2 + MDL result from a request; the default is GES + BIC; a test pins Asia and Sachs at 10,000 cases |
| 2 | The data step and the CSV reader (#1084) | CSV with a header row and whitespace `.txt` load from the same step; tests on both formats and on a compacted file |
| 3 | `LearningDialog` with the five steps, EN/PT bundles (#492), owned and sized (#491) | An in-process scenario test drives it from file to network; a test finds no hard-coded dialog strings; printAll screenshots in EN and PT |
| 4 | Tutorials and screenshots (#826, #1086) | The page tests pass with the new default's numbers |
| 5 | Update with new data (#2207): the second way in, the learning state beside the network, the added/removed arcs on review | A scenario test runs the incremental-learning tutorial's two updates through the dialog; the tutorial (EN and PT) and its printAll pictures follow |
