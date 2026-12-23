# MEBN Learning 0.3.0: learn from your own data

**Status:** In review, direction approved by Rommel — **Issues:** #2852 (own data), #2578 (tracking) — **Updated:** 2026-12-23

**Context.** MEBN Learning learns a *multi-entity Bayesian network* (MEBN) theory, an **MTheory**, from tables that
point at each other. Version 0.2.0 can do it only as a test: it draws data from an MTheory you already have, learns a
model back and compares the two. Rommel asked for a much better interface, and then for the missing half: "we also need
a functionality and design for learning from data directly when we do not have an original MTheory to compare to"
([#2578](https://github.com/UnBBayes/unbbayes/issues/2578#issuecomment-8006381422)).

**Goal.** Someone with their own tables, and no MTheory, gets a model they can check, question, save and open in the MEBN
editor. Checking the learner against a known MTheory stays, as a second way to start.

**In short**

- **One window, two ways to start:** *Learn from your own data* (the main one) and *Check the learner*.
- **Own data has six steps:** Data, Columns, Learn, Quality, Review, Query. There is no original on this path, so nothing is
  compared with one.
- **Quality comes before the model.** The first result a user sees is whether the model predicts rows it has not seen
  better than each column's own frequencies. The page says so just as plainly when it doesn't.
- **An arc's support is never shown alone.** Next to it is whether the arc held up on hidden rows.
- **It ships on Core 4.x** with today's colours and node cards. It waits for neither MEBN 2.0 nor Core 5.0.
- **The pipeline needs work first:** [eight changes](#what-the-pipeline-must-do), three of them found while making these
  pictures.

## Two layouts, and the one Rommel chose

| | A. Steps (0.3.0) | B. One window (later, perhaps) |
|---|---|---|
| **What it is** | A start page with two choices, then one job per page, with the steps on the left | Tables on the left, the model in the middle, and quality, arc and query as tabs on the right |
| **For** | A first-time user always knows what comes next. The questions about keys and order can't be missed. Each page has room to explain its numbers | Everything is in view. Fast for someone who learns the same tables again and again |
| **Against** | More clicks to go back and change a column | Problems with keys, the column order and the quality result are easy to miss, and those decide whether the model means anything |
| **Fits** | 0.3.0, on Core 4.x | Later, on the MEBN 2.0 canvas, once people use this often |

Rommel chose the steps on 2026-12-23: "[guided for now](https://github.com/UnBBayes/unbbayes/pull/2850#issuecomment-8007508831)". Layout B stays here as an alternative for a later
version, and is not in 0.3.0's scope:

![Layout B: tables, model and results in one window](../assets/design/mebn-learning-0.3/light/20-layout-b.png#only-light)
![Layout B: tables, model and results in one window](../assets/design/mebn-learning-0.3/dark/20-layout-b.png#only-dark)

Everything below describes layout A.

## Start

![Start: learn from your own data, or check the learner](../assets/design/mebn-learning-0.3/light/01-start.png#only-light)
![Start: learn from your own data, or check the learner](../assets/design/mebn-learning-0.3/dark/01-start.png#only-dark)

- *Tools › MEBN Learning…* opens this page. The window is not modal, and it is an inner window like the MEBN editor, so
  UnBBayes' menu and tool bar stay as they are. Its icon is UnBBayes' own.
- **Learn from your own data** takes a folder of CSV files or one SQLite file. **Try example tables** copies a small set
  that ships with the plug-in.
- **Check the learner** takes an MTheory. If one is open and selected, it is proposed.
- **Recent** lists the run folders, newest first, for both ways. **Open** goes to Quality or Compare; for a run that failed
  or was cancelled, it goes to Learn. With no runs yet, the table is not shown.

When `mebn-learning` isn't installed, the page says so and gives the one command. Both cards stay visible, with their
buttons disabled:

![Start, when the learning program is not installed](../assets/design/mebn-learning-0.3/light/02-start-missing.png#only-light)
![Start, when the learning program is not installed](../assets/design/mebn-learning-0.3/dark/02-start-missing.png#only-dark)

## Learn from your own data

### 1. Data

![Data: the tables and how they link](../assets/design/mebn-learning-0.3/light/03-data.png#only-light)
![Data: the tables and how they link](../assets/design/mebn-learning-0.3/dark/03-data.png#only-dark)

The user checks that every table is there and that the links are right. Selecting a table, in the list or in the picture,
shows its links and first rows.

- **Keys** come from `database.json` or from SQLite. If neither states them, UnBBayes proposes keys from the column names
  and marks each as *proposed*, and **Edit keys…** opens before the user can continue. UnBBayes writes the answers to the run
  folder, never into the user's.
- **A key can have several columns.** **Edit keys…** opens the page below.
- **A relation with more than about 18 rows for one parent** gets a note, because UnBBayes can't build the table for some
  arcs that cross it.

**Edit keys…** answers two questions for one table: what names a row, and where its links go. It says at once whether the ticked columns tell
all rows apart, and how many rows each link matches. A link to a table with a key of several columns needs one column for each part.

![Edit keys: two columns that name a row together](../assets/design/mebn-learning-0.3/light/17-keys.png#only-light)
![Edit keys: two columns that name a row together](../assets/design/mebn-learning-0.3/dark/17-keys.png#only-dark)

**When something doesn't fit,** the list gives way to one card for each problem, with the usual choice already picked:

![Data, with three things to decide](../assets/design/mebn-learning-0.3/light/04-data-problems.png#only-light)
![Data, with three things to decide](../assets/design/mebn-learning-0.3/dark/04-data-problems.png#only-dark)

| Problem | Choices (first is picked) |
|---|---|
| Empty key | Leave those rows out · Keep them, and don't use this link at all |
| Key to a row that isn't there | Leave those rows out · Keep them, and don't use this link at all |
| Empty value | Learn "missing" as a state · Don't learn this column |
| No key can be found for a table | Choose the key columns · Leave the table out |

- **All problems are listed at once,** each with its count.
- **Who is left out** compares the rows left out with the rows kept, on the column where they differ most. When the difference
  is large, the card turns to the warning colours and names the group: *Almost all of the rows left out are …*. Leaving
  rows out is not neutral, and a count alone hides that.
- Rows that belong to a left-out row go too, and the table says how many.

### 2. Columns

![Columns: what to learn, and in what order](../assets/design/mebn-learning-0.3/light/05-columns.png#only-light)
![Columns: what to learn, and in what order](../assets/design/mebn-learning-0.3/dark/05-columns.png#only-dark)

- **The order is the user's decision,** and the page says so first. It starts with referenced tables before the tables that
  point at them, then the order in the file. Drag, or Alt+Up and Alt+Down, moves a row.
- **Treat as** offers Category, Number, Date and Leave out. A **number** shows its three groups and their cut points (*up to
  12, 12 to 40, over 40*), which can't be changed in 0.3.0. A **date** isn't learned, but it is used to test on later rows.
- Columns that look like identifiers or free text start unticked, with the reason.
- **Columns that give the answer away** can be left out here, and the panel on the right says when to. The user often notices only later, so
  Review offers it too: *TerrainType gives the answer away…* asks *Leave TerrainType out and learn again?*
- **What the learner can and can't find** states the limits before the user waits for a result.
- **Learning settings…** holds the most parents (2), the fewest cases before a warning (20) and the seed. The defaults suit
  a first run.

### 3. Learn

![Learn: four named steps](../assets/design/mebn-learning-0.3/light/06-learn.png#only-light)
![Learn: four named steps](../assets/design/mebn-learning-0.3/dark/06-learn.png#only-dark)

Four steps, each with its result and time. **Details** has the program's own output, and starts closed. When the last step
ends, Quality opens. **Cancel** stops the program and keeps what is finished.

![Learn, when a step fails](../assets/design/mebn-learning-0.3/light/07-learn-failed.png#only-light)
![Learn, when a step fails](../assets/design/mebn-learning-0.3/dark/07-learn-failed.png#only-dark)

A failure names the step, says in words what went wrong and what was kept, and offers the action that fixes it. **Run
again** starts from the step that failed.

### 4. Quality

![Quality: does it predict rows it has not seen?](../assets/design/mebn-learning-0.3/light/08-quality.png#only-light)
![Quality: does it predict rows it has not seen?](../assets/design/mebn-learning-0.3/dark/08-quality.png#only-dark)

**The headline is a count, in words:** *It predicts 5 of your 7 columns better than their overall frequencies.*

| Label | When | Drawn |
|---|---|---|
| **Better** | The whole range is above zero | Accent line and dot |
| **Not clear** | The range includes zero, or there are too few separate days or groups to give one | Grey line and dot; without a range, only the dot |
| **Worse** | The whole range is below zero | Warning line and dot |
| **No better** | The learner found no parents, so the two are equal | An empty ring |

- **Gain** is the drop in log-loss against each column's own frequencies, with its 95% range. Log-loss is explained in one
  line under the title.
- **What the range is over.** It resamples whole days, or whole groups of linked rows, never single rows. With **fewer than 10** of them in the
  test, the page shows the gain without a range, uses *Not clear*, and says *Too few separate days to give a range* (or *groups*).
- **How rows are hidden.** With no date, whole groups of linked rows are hidden at random, in five rounds, and the status line says so. With a
  date, see [below](#when-the-data-has-dates).
- **Would it help you pick?** The user names a column and a value. The answer is a count among the top 10% of rows, next to
  what picking at random would find.
- **Is it better than a simple rule?** The second comparison, against a method that looks at one linked row at a time.
- **Would it learn this again?** How many rounds found each arc, and what stays when the column order is reversed.
- The warning card names every column the user should not rely on. It is absent when there are none.

The same page on tables one seventh the size. This is a result users will often get, so it has to read as an answer
and not as an error:

![Quality, when the model is weak](../assets/design/mebn-learning-0.3/light/09-quality-weak.png#only-light)
![Quality, when the model is weak](../assets/design/mebn-learning-0.3/dark/09-quality-weak.png#only-dark)

#### When the data has dates

![Quality, tested on later months](../assets/design/mebn-learning-0.3/light/18-quality-dates.png#only-light)
![Quality, tested on later months](../assets/design/mebn-learning-0.3/dark/18-quality-dates.png#only-dark)

The question is no longer *does it predict hidden rows?* but *does it predict what comes next?* The headline, the labels and the chart are all
about the **later months**.

- **The strip** shows the periods in time order, with their rows. **Learn** may be used as often as needed. **Test** is used once, when
  every setting is fixed. Any change after seeing the result, followed by a new test, is a second use, and removing one arc
  counts. The strip then says *Test, used 2 times on this computer* in the warning colour, and the status line says that the score is no longer
  independent.
- **Where that count lives.** Every run has its own folder, so a count inside it would always start at 1. It is kept in UnBBayes' settings folder, by
  the data's fingerprint and the test period. It can only know the uses on this computer, and says so.
- **Few periods.** With only one, later data can't be tested: the page uses random rows, and the status line says *All your rows are from one
  month, so later data couldn't be tested.*
- **The saved model** is learned again on all the months, with the same choices, and the page says that the scores come from before that. If this
  brings an arc that the tested model didn't have, Review marks it **?** with *Not tested*.
- **Which date:** a date column in any table. A row without a date takes the date of the row it belongs to. With several date columns,
  the user picks one in Columns. The periods are proposed as whole months, weeks or days, and can be changed in **Learning settings…**.
- **Random rows** come second, in muted text and with no chart. *Similar days already seen* is why they can look better.
- **Not tested on later months** names the columns whose table has no date.
- In Review, ✓ and ? come from the later months.

In this example, *ImageTypeReport* looks useful on random rows (gain 0.25) and is clearly worse on later months (−0.53).

**Later, with tuning.** A third period sits between the two, as Rommel [asked](https://github.com/UnBBayes/unbbayes/issues/2852#issuecomment-8007290192):

![Later: Quality with learning, tuning and test months](../assets/design/mebn-learning-0.3/light/21-quality-dates-tuned.png#only-light)
![Later: Quality with learning, tuning and test months](../assets/design/mebn-learning-0.3/dark/21-quality-dates-tuned.png#only-dark)

**What tuning changed** names each change and compares it with the usual settings on the same test months. Tuning doesn't always win, so the
card has three endings:

| Result on the test months | The card says |
|---|---|
| Clearly better | *With the usual settings, its gain is 0.05. With tuning, it is 0.20.* |
| No clear difference | *With the usual settings, its gain is 0.15, which isn't clear either.* |
| Clearly worse | *Tuning made this worse: 0.05 instead of 0.20. The usual settings are the better choice here.* |

The numbers in this table are examples. With fewer than three periods, there is no tuning. Tuning stays a separate option until it
has been checked on other datasets, so 0.3.0 splits by time without it, as the PM recommends on
[#2852](https://github.com/UnBBayes/unbbayes/issues/2852).

#### When nothing can be predicted

![Quality, when no column is predicted better](../assets/design/mebn-learning-0.3/light/19-quality-none.png#only-light)
![Quality, when no column is predicted better](../assets/design/mebn-learning-0.3/dark/19-quality-none.png#only-dark)

This is a normal result, so nothing on the page is in the warning colours. It says what to check next, and the main button goes back to
Columns. The model can still be reviewed, saved and queried.

**Never shown here:** a "structure accuracy", missing or reversed arcs, repair effort, the fit on the rows it learned
from, or the word *verdict*. Without an original, none of them can be known.

### 5. Review

![Review: what it learned, and what supports each arc](../assets/design/mebn-learning-0.3/light/10-review.png#only-light)
![Review: what it learned, and what supports each arc](../assets/design/mebn-learning-0.3/dark/10-review.png#only-dark)

- **The picture** groups the columns by table and draws an arc from each parent to its child. It is read-only, and is drawn
  with Core's node cards and `CanvasPalette`. No arc may cross a group's title; the mockup program checks that.
- **Each arc carries two facts:** its support in the data, and a ✓ or a ? for whether its column was predicted better on
  hidden rows. An arc with ? is also dashed.
- **Selecting an arc** shows both facts in words, the table behind it with its number of cases, and any equal paths.
- **Two paths that fit equally well.** When two paths give the same value in every row, the learner splits the support
  between them (0.50 each). The page adds them up, says that the data can't choose, and lets the user pick.
- **Remove this arc** learns that column again without it, tests again, and adds a line to *Changes* in the run. To add an
  arc, or edit a table by hand, the user opens the model in the MEBN editor.
- **Save as…** writes a `.ubf`. **Open in the MEBN editor** opens it in the editor of the installed MEBN version.

On the small tables, *ObjectType → MTI* has support 0.97 and still doesn't clearly help on hidden rows:

![Review, when support is high but the arc did not hold up](../assets/design/mebn-learning-0.3/light/11-review-weak.png#only-light)
![Review, when support is high but the arc did not hold up](../assets/design/mebn-learning-0.3/dark/11-review-weak.png#only-dark)

### 6. Query

![Query: one row, one column, and what is known about it](../assets/design/mebn-learning-0.3/light/12-query.png#only-light)
![Query: one row, one column, and what is known about it](../assets/design/mebn-learning-0.3/dark/12-query.png#only-dark)

- The user picks a column and a row. **What is known** fills in from the tables: the row itself and the rows linked to it.
  A value can be left out, or changed to try a *what if*.
- **The question carries the links of that row,** and only the rows near it: those that the learned arcs connect to the asked row, directly or
  through other rows. No other row can change the answer. Without this rule, the question can't be answered at all on tables of this
  size (see [the pipeline](#what-the-pipeline-must-do), change 6).
- **If a limit cuts that set further,** the answer says so: *This answer leaves out 12 linked rows, because the question got too large.*
- When the tables already hold the value being asked for, the page says so and leaves it out.
- **Before any of them** shows what the evidence changed. **How much data is behind it** counts the cases, and marks
  a line under 20.
- If the asked column is *Not clear*, *Worse* or *No better* in Quality, a warning line above the answer says so.

## Check the learner

The same window and the same Learn page, with an original to compare with. The numbers are from a run with 400 objects.

![Check the learner: set up](../assets/design/mebn-learning-0.3/light/13-check-setup.png#only-light)
![Check the learner: set up](../assets/design/mebn-learning-0.3/dark/13-check-setup.png#only-dark)

**What more data buys** appears once there are two or more runs on the same model. It answers the first question people
have after a poor result.

![Check the learner: review, with differences](../assets/design/mebn-learning-0.3/light/14-check-review.png#only-light)
![Check the learner: review, with differences](../assets/design/mebn-learning-0.3/dark/14-check-review.png#only-dark)

| Result | Line | Mark | Colour role |
|---|---|---|---|
| Recovered | solid | none | `arc()` |
| Other path (right parent, reached another way) | solid | ≈ | `mutedText()` |
| Missed (in the original only) | dashed | – | `warning()` |
| Added (in the learned model only) | thick | + | `accent()` |
| Reversed | thick | ⇄ | `accent()` |
| Not learnable (the learner can't express it) | dotted | ∅ | `mutedText()` |

![Check the learner: one question to both models](../assets/design/mebn-learning-0.3/light/15-check-query.png#only-light)
![Check the learner: one question to both models](../assets/design/mebn-learning-0.3/dark/15-check-query.png#only-dark)

![Check the learner: how close it got](../assets/design/mebn-learning-0.3/light/16-check-compare.png#only-light)
![Check the learner: how close it got](../assets/design/mebn-learning-0.3/dark/16-check-compare.png#only-dark)

**Away** and **apart** are the total variation distance, as a percentage. The report explains the term; the page doesn't
need it. The separate report window of the earlier design is gone: Compare has its tables, and **Export report…** writes
HTML or Markdown.

## States

| Page | Empty | Working | Problem | Buttons off |
|---|---|---|---|---|
| Start | No runs: the table is hidden | Reading a folder: a line in the status bar | Program missing: `02`. A run folder that can't be read is listed with the reason | Both cards' buttons, while the program is missing |
| Data | A folder with no tables: *There are no CSV files in this folder.* and **Choose another…** | *Reading Report, 3 of 6…* | `04`. A file that can't be read: a card with its name, the line and the reason | **Continue** while a key is only proposed or a table has none |
| Columns | No column left: *Tick at least two columns.* | – | A column with one value: unticked, *Only one value* | **Learn** with fewer than two columns |
| Learn | – | `06` | `07`. Cancelled: *You stopped this run.* and **Run again** | – |
| Quality | Fewer than 20 rows in the main table: *Too few rows to test. The model below is untested.* Fewer than 10 days or groups in the test: the gain without a range | Changing the picked column: the card keeps its last answer | No column better is a result: `19` | – |
| Review | No arcs: *It found no arcs. Every column stands alone.* | Learning one column again: its node pulses once and the status bar says so | – | **Remove this arc** while it works |
| Query | No row chosen: the answer side says *Choose a row to see an answer* | *Working it out… 2 s* and **Cancel** | Too large to answer exactly: *This row is linked to too many others for an exact answer*, naming the link | **Ask** without a row |

## What ships when

| | 0.3.0, on Core 4.x | Later |
|---|---|---|
| **Look** | Today's palette and node cards | The new design, when the plug-in moves to Core 5.0 |
| **Own data** | All six steps, CSV and SQLite, keys of several columns, dates | Other databases; typing in a table |
| **Data with dates** | Learn on earlier rows, test on later ones | Tuning on a period in between |
| **Order** | The user sets it; the effect of reversing it is shown | Suggesting an order |
| **Review** | Read-only picture; remove an arc; choose between equal paths | Editing on the MEBN 2.0 canvas |
| **Query** | Its own small form, one row at a time | The MEBN 2.0 query panel; many rows at once |
| **Learner** | Two parents, paths of two steps, three groups for a number | More parents; previous time step (#2584, #2585) |
| **Layout** | A, steps | B, one window, if people ask for it |

## What the pipeline must do

A new command does the own-data run (#2852; called `learn-data` in the pictures). It reuses the learner's functions and
leaves `h5.py` and its published results alone. Changes 3, 5 and 6 come from running the tool for these pictures.

| # | Change | Why |
|---|---|---|
| 1 | **Progress events,** one JSON object a line on standard error, each with `"v": 1`. The last one is `done`, `failed` (with the step and exit code) or `cancelled`. They are also saved as `events.jsonl` in the run folder | The Learn page, and reopening a run that failed. Any other line goes to Details. A run with no last event is shown as failed |
| 2 | **Keys:** list every empty or unmatched key instead of dropping the relation or stopping at the first; accept the user's choice; accept keys of several columns | Today 3 empty keys in 400 rows drop the whole relation |
| 3 | **Real state names** in the exported MTheory and in answers. The exporter writes a legal, unique name for one that a table script can't hold (spaces, accents, a leading digit, a reserved word, two values that become the same name). The original value stays in `mapping.json`, and the window shows that one. No value reaches a script unescaped | Today *Tracked* is written `Object__ObjectType_s1`, so the user can't recognise their own data in the editor |
| 4 | **Held-out report:** per column against the frequencies and against the one-row method, with ranges; later rows when there is a date; hits in the top 10%; rounds that found each arc; the reversed order. With a date in any table: learning and test periods, and how often the test rows were used, by the data's fingerprint and the test period. Ranges resample days or groups, and are left out below 10. Learned, scored and exported with `VALUE` and `ANY` only | The Quality page. The window computes no measure itself |
| 5 | **A missing Java is reported as such** | Today the message is *cannot write the run folder*, with the exit code of a disk problem |
| 6 | **A question carries the row's links and only the rows near it,** on both paths. Near means connected to it by the learned arcs, directly or through other rows. If a limit cuts that set, the answer reports it | With 400 objects, 3 of the 5 questions of the check failed: a table of 2.7 billion cells. With the links and the near rows, the same questions took about 1.6 s |
| 7 | **`report.json` gains** `summary` (the two averages) and the names of the arcs that can't be learned. Existing fields don't change | Compare and Review |
| 8 | **Exclude an arc, and choose between equal paths,** as options that learn one column again | Review |

```json
{"v": 1, "event": "step", "step": "learn", "state": "done", "seconds": 0.01, "detail": {"arcs": 6}}
{"v": 1, "event": "step", "step": "test", "state": "running", "detail": {"round": 3, "of": 5}}
{"v": 1, "event": "run", "state": "failed", "step": "export", "exit": 3, "reason": "java-not-found"}
```

## The parts, and the patterns they use

```mermaid
classDiagram
    class LearningWindow {
      +open(RunFolder)
      +show(Step)
    }
    class LearningPath {
      <<interface>>
      +steps() Step[]
      +results(RunFolder) Results
    }
    class OwnDataPath
    class CheckPath
    class RunModel {
      +steps StepState[]
      +results Results
    }
    class PipelineRun {
      +start(Request)
      +cancel()
    }
    class ProgressListener {
      <<interface>>
      +step(name, state, seconds, detail)
      +finished(outcome)
    }
    class Results {
      <<interface>>
      +headline() String
      +arcs() ArcView[]
      +stateNames(column)
    }
    class HeldOutResults
    class OriginalResults
    class ModelPicture {
      <<read only>>
    }
    class ArcMarks {
      <<interface>>
      +mark(arc)
    }
    class RunFolders {
      +list() RunFolder[]
    }
    LearningWindow --> LearningPath
    LearningPath <|.. OwnDataPath
    LearningPath <|.. CheckPath
    LearningWindow --> RunModel
    PipelineRun --> ProgressListener : on the Swing thread
    ProgressListener <|.. RunModel
    RunModel --> Results
    Results <|.. HeldOutResults
    Results <|.. OriginalResults
    ModelPicture --> ArcMarks
    ArcMarks --> Results
    RunFolders --> RunModel : reopens
```

| Part | Pattern | Why |
|---|---|---|
| `LearningPath` | **Strategy** | The two ways differ in their steps and results. The window, the rail and Learn don't know which one runs |
| `Results` | **Adapter**, two implementations | No page tests for a missing original. `HeldOutResults` reads the held-out report; `OriginalResults` reads `report.json` and `mapping.json` |
| `PipelineRun` | **Command** and **Observer** | It reads the program's output on its own thread and hands every event over with `SwingUtilities.invokeLater`. Listeners are only ever called on the Swing thread |
| `ArcMarks` | **Decorator** on `ModelPicture` | The picture is the same on both paths. The marks (✓ and ?, or + and –) come from the results |
| `RunFolders` | **Repository** | *Recent* and *Open* read folders in one place |

## Words

The interface follows UnBBayes' language. Column, table and state names stay as they are in the data. Every string in
the pictures is in `tools/design-mockups/MebnLearningMockups.java` as `t("English", "Português")`, ready for the resource
bundles. The terms to keep the same everywhere:

| English | Português | Not |
|---|---|---|
| Learn from your own data | Aprender dos seus dados | Train, import |
| Check the learner | Testar o aprendiz | End-to-end, benchmark |
| Support in your data | Apoio nos seus dados | Probability that the arc is true, confidence, cause |
| Overall frequencies | Frequências gerais | Base rate, prior, marginal |
| Hidden rows, rows it has not seen | Linhas escondidas, linhas que ele não viu | Held-out set, test fold |
| Learn · Tune · Test, once | Aprender · Ajustar · Testar, uma vez | Train, validation, test set |
| Later months · Random rows | Meses seguintes · Linhas sorteadas | Out-of-time, cross-validation |
| Test, used 2 times on this computer | Teste, usado 2 vezes neste computador | Leakage, contaminated |
| Too few separate days to give a range | Poucos dias diferentes para dar uma faixa | Insufficient sample |
| Better · Not clear · Worse · No better | Melhor · Incerto · Pior · Não é melhor | Supported, significant |
| Don't rely on this model to predict … | Não confie neste modelo para prever … | Low quality |
| Cases | Casos | Support, n |
| Recovered · Missed · Added · Other path | Recuperado · Perdido · Adicionado · Outro caminho | In both, false negative |

Portuguese pictures: [Start](../assets/design/mebn-learning-0.3/light-pt/01-start.png),
[Quality](../assets/design/mebn-learning-0.3/light-pt/08-quality.png) and
[Quality with dates](../assets/design/mebn-learning-0.3/light-pt/18-quality-dates.png), and the same in `dark-pt/`.

## Keyboard and accessibility

- **Ctrl/⌘+1 to 6** opens a step that is available. **Ctrl/⌘+Enter** presses the main button. **Esc** never cancels a run.
- **Focus order:** header, steps, page, buttons at the bottom.
- **The picture has a list form** for screen readers and the keyboard: *TerrainType to GISReport, support 1.00, better on
  hidden rows*. Arrow keys move between arcs; Enter selects.
- **Steps** read *Step 4, Quality, done*. A row in Quality reads *GISReport, better, gain 0.60, from 0.52 to 0.69*.
- **Nothing depends on colour alone:** arcs have a mark and a line style, results have a word, and warnings have an icon.
- **Contrast:** text uses `text()` and `mutedText()`. Lines, rings and bars use `arc()`, `mutedText()` or `accent()`, which
  pass 3:1. `nodeBorder()` doesn't (1.4:1 in light, 1.6:1 in dark), so it only outlines cards that are recognisable without it.
  The new design fixes the role itself (#1768).

## Key decisions

- **D1. Own data first; the check second.** Rommel, 2026-12-23.
- **D2. Layout A, steps.** Rommel, 2026-12-23: "guided for now".
- **D3. Quality before Review.** A picture of arcs convinces people, true or not. The test comes first.
- **D4. The headline compares with the overall frequencies,** not with the one-row method. On columns with nothing to learn,
  the model and the one-row method tie, which looks like success (Research lead, #2578).
- **D5. Support never stands alone** (Research lead, #2578).
- **D6. No dependence on MEBN 2.0 or Core 5.0.** The picture and the query form are the plug-in's own, on Core 4.x (Uber TL).
- **D7. The run folder is the state.** Closing the window loses nothing, and the window computes no measure.

## Risks and open questions

- **First values, agreed with the Research lead and not measured limits:** 20 rows and 10 days or groups for a test, and 20 percentage points on any
  state as a large difference in *Who is left out*. The shares are always shown, so the user can judge.
- **Large models crowd the picture.** Above 30 columns, Review opens on a list of arcs, weakest first, and the picture
  is one click away.
- **Removing arcs until the score improves** fits the model to the test. From the first removal on,
  Quality says that the score is no longer an independent test.
- **Tuning, later.** The Research lead fixes its rules on #2852. The tuned page shows the simplest one: drop a link that doesn't
  help on the tuning months. More rules change only the card *What tuning changed*.

## Plan

The PM splits these rows into issues when this page merges; the [draft split](https://github.com/UnBBayes/unbbayes/issues/2852) has 16, and it wins where the two differ. Rows 1 to 3 are the pipeline (Python and its Java exporter) and can start first; 4 to 9 need only Core 4.x.

| # | Builds | Done when |
|---|---|---|
| 1 | Pipeline changes 1, 5 and 7 | A test reads the events of a good, a failed and a cancelled run; without Java, the reason is `java-not-found` |
| 2 | Pipeline changes 2 and 3 | A copy of the example with 12 empty and 3 unmatched keys gives the counts in `04`; the exported MTheory has a state called *Tracked*; a test has one of each name a script can't hold |
| 3 | Pipeline changes 4, 6 and 8, as the own-data command | The example gives the numbers in `08`, `09`, `10`, `12`, `18` and `19`; five questions at 400 objects all answer; on a small table, the answer with the near rows equals the answer with all rows. Three issues, in this order: 6, then 4, then 8 |
| 4 | The window: start page, both step rails, Recent, program missing | `01`, `02`; a unit test for each state of a step |
| 5 | Data, Edit keys, and Columns | `03`, `04`, `05`, `17`; order changed by keyboard alone |
| 6 | Learn, for both paths | A fake program drives done, running, failed and cancelled; `06`, `07` |
| 7 | Quality, with its export | `08`, `09`, `18`, `19` |
| 8 | Review and Query | `10`, `11`, `12`; a test fails if an arc crosses a group's title |
| 9 | Check the learner: set up, review, query, compare | `13` to `16`; nothing 0.2.0 checks is lost (Windows paths, a folder that isn't empty, exit codes) |
| 10 | Tutorial and pictures, EN and PT | Follows the six steps on one real dataset, with its true result |

**The smallest 0.3.0** is rows 1 to 8 and 10. If row 9 is late, *Check the learner* opens 0.2.0's dialog for one release.

## Done when

- Each PR has the product designer's `Design: ok`, with pictures in light and dark, and in Portuguese where there are words.
- The screens match the pictures' layout and words. Differences are listed in the PR and agreed.
- Someone who has never used MEBN Learning gets from a folder of tables to an answer without help.

## The pictures

Painted by `tools/design-mockups/MebnLearningMockups.java` on `DesignKit.java` (never shipped): real Swing components on
Core 4.50.0's theme and today's palette.

- **The data is an example, not a user's.** The tables were drawn from `examples/mebn/VehicleIdentification` with seed 7: 60
  regions, 400 objects, 400 reports and 2 time steps. The weak pages use 10 regions, 60 objects and 60 reports. The
  own-data pages treat those tables as if a user had brought them.
- **The results are real,** from `mebn-learning` on main at that date. The held-out comparison with the overall frequencies, the
  top-10% counts and the near-rows questions came from small scripts on top of it, because no command gives them yet.
- **The tables with dates** (`18`, `21`) are the first 60 objects and reports of that set, with a date I added: one report a day, on 10 days a month. The ranges
  resample days. I tried
  60, 120 and 180 reports and show 60, because it has a column that gets worse. With 120 and 180, no column was clearly worse. The random-rows gains use
  the usual settings, in five rounds.
- **The tables where nothing can be predicted** (`19`) are the first 120 objects and reports, with every column shuffled.
- **Problems on purpose:** the tables in `04` are a copy with 15 keys and 25 values spoiled by hand.
- **Illustrative:** the failed run, the moment shown in Learn, the text in Details, and the times in Recent.

To repaint them, from the repository root, with UnBBayes 4.50.0 or later unpacked in `$U`:

```bash
export JAVA_TOOL_OPTIONS="-javaagent:<dev-display>/window-placement.jar -Dapple.awt.UIElement=true"
javac -d /tmp/mock -cp "$U/unbbayes.jar:$U/lib/*" tools/design-mockups/DesignKit.java tools/design-mockups/MebnLearningMockups.java
for theme in light dark; do
  java -Dunbbayes.theme=$theme -Duser.language=en -cp "/tmp/mock:$U/unbbayes.jar:$U/lib/*" \
    MebnLearningMockups docs/assets/design/mebn-learning-0.3/$theme
done
```

`-Duser.language=pt` and a screen name (`01-start`) give the Portuguese ones.
