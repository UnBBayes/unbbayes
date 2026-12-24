# Learning 2.0: UX spec

**Status:** In review; the direction was approved by Rommel on 2026-12-23 — **Issues:** #1153 (this design), #1155 to #1157 (the build), #2207 (update with new data), #1095 (arc review) — **Updated:** 2026-12-23 — **Owner:** Org · Product designer

**Context.** The Learning plug-in builds a Bayesian network from a table with one case per row: first the arcs, then the
probabilities. Today it opens four small windows one after another, with no way back, and *TAN*, *BAN*, *Virtual Evidence
Learning* and *Incremental Learning* are four more entries in the *Tools* menu.

**Goal.** Someone with a table, and no knowledge of learning algorithms, gets a network, knows how far to trust each arc,
and can correct it. Someone who knows the algorithms still finds every setting.

**In short**

- **One entry, *Learning*,** opens a page that asks what you want to do: learn a network, update one with new data, fill in the
  tables of one, or learn a classifier.
- **One tab with four steps:** Data, Variables, Learn, Review. You can always go back, and nothing is lost when you do.
- **The recommended choices are already set.** *Learn the network* works at once.
- **Every arc says how sure it is.** UnBBayes learns again from 200 resamples of the rows, without being asked, when the data
  have no gaps.
- **What the data can't tell is shown, not hidden:** an arc with an open direction is dashed, and two arcs that compete are named.
- **It needs the windows of Core 5.0** ([Core 5.0 windows](core-5.md)) and uses the steps of
  [MEBN Learning 0.3.0](mebn-learning-0.3.md).

## What Rommel decided

"Yes to all three" (2026-12-23, [#1768](https://github.com/UnBBayes/unbbayes/issues/1768)):

1. **Direction:** this design is the direction for Learning 2.0, with one tab, four steps and a start page.
2. **How sure each arc is:** checked every time, without being asked, when the data have no gaps. On large data the person can
   stop it and keep what is done.
3. **One entry:** Learning, TAN, BAN, Virtual Evidence Learning and Incremental Learning become *Learning*.

This page takes the place of the windows in [Learning dialog flow](learning-dialog.md). Three decisions of that page stay: the
default method (D2), the warning for K2 without an order (D4), and hiding what doesn't apply (D6).

## Rules for every page

- The tab is named *Learning: {file}*. Its steps are at the left, each with one line about what was chosen. A step that is done has a check mark and opens with a click.
- **Changing an earlier step** keeps every later choice that still makes sense. A result that no longer matches the choices stays visible, with the line *These arcs are from before your last change.* and the button **Learn again**.
- The status line says what is true now. The buttons are at the bottom right: **Back**, then the next step by its name (*Continue to Variables*).
- **Start page** goes back to the four tasks. **Help** opens this plug-in's page on the site.
- Closing the tab while it learns, or with a network that was not opened or saved, asks as Core does (*Closing and quitting*).
- Names and states appear as they are in the file. The numbers follow Core's rule for beliefs. Percentages of resamples are whole numbers, with *<1%* and *>99%*; *0%* and *100%* only when it is exactly none or all.

## Start

![Start: four things to do](../assets/design/learning-2/light/01-start.png#only-light)
![Start: four things to do](../assets/design/learning-2/dark/01-start.png#only-dark)

- *Tools › Learning* opens this page, and so does **Learn** on Core's start page. A data file opened with *File › Open…* or dropped on the window goes straight to **Data**.
- **Try the example** opens `Chest_Clinic.txt`, which comes with the plug-in.
- **Recent** lists the last ten results that were opened or saved. With none, the table is not shown.
- **Update a network with new data** is there only when the Incremental Learning plug-in is installed.

## 1. Data

![Data: the first rows, and how the file was read](../assets/design/learning-2/light/02-data.png#only-light)
![Data: the first rows, and how the file was read](../assets/design/learning-2/dark/02-data.png#only-dark)

- The file is read at once, and **How it was read** shows what was assumed: the separator, whether the first row has the names, and the
  values that mean *missing* (`?`, an empty cell, and any code the person adds, such as -99). A change reads the file again.
- **One column counts repeated rows** is a box, not a question. Ticked, a list next to it names the column. It is ticked by itself when the last column has only whole numbers and is named `count`, `freq` or `frequency`.
- **An error stays on this page,** with the line and the reason: *Line 14 has 7 values, but there are 8 columns.*
- **A column of numbers** with more than 10 different values can't be learned yet. It starts unticked in the next step, with *Too many different numbers: 412*. Learning from numbers is outside 2.0.

![Data with missing values](../assets/design/learning-2/light/03-gaps.png#only-light)
![Data with missing values](../assets/design/learning-2/dark/03-gaps.png#only-dark)

**Missing values** are marked in the table and counted by column. The panel says that the recommended method still uses every row, and that how sure each
arc is can't be shown, because resampling needs complete rows. In step 3, *Keep only the arcs that keep coming back* is off, with that reason. *Test for independence* and MMHC stay on, with the line *Each test skips the rows with a gap in its columns*.

## 2. Variables

![Variables: what to learn](../assets/design/learning-2/light/04-variables.png#only-light)
![Variables: what to learn](../assets/design/learning-2/dark/04-variables.png#only-dark)

- One row for each column: a box, the name, the states and their share of the rows. The panel shows the selected one.
- **Worth knowing** has at most one line for each variable, the first that applies: *Has only one state* (starts unticked), *Every row is different* (starts unticked),
  *Too many different numbers* (starts unticked), *Only {n} rows with {state}* (fewer than 30 rows).
- A rare state is not an error. The panel says what it means: *10 of the 1,000 rows say Visit. With so few, an arc here can be missed even if it is real.*

## 3. Learn

![Learn: the method, and what you already know](../assets/design/learning-2/light/05-learn.png#only-light)
![Learn: the method, and what you already know](../assets/design/learning-2/dark/05-learn.png#only-dark)

| On the screen | Method today | Settings it shows |
|---|---|---|
| **Find the arcs from the data** (recommended) | GES | Score; under *More settings*: the most steps, and the turning phase |
| **Keep only the arcs that keep coming back** | Tabu, averaged | Score, resamples (50), share to keep (50%), seed |
| **I know the order of the variables** | K2 | Order, score, least gain for one more parent |
| **Test for independence** | PC-stable | Significance level (0.05), and *No limit (may be slow)* for sparse tests |
| Four more methods | MMHC, Tabu, Hill climbing, B | Their own settings |

- **The score** says what it does in words. BIC is the default. A score that doesn't suit the method isn't offered: with K2 or GH, the open directions that GES shows would be wrong, because those scores don't rate them equally.
- **Show how sure each arc is** is ticked, and stays as the person leaves it. It is off, with the reason beside it, when values are missing, and not shown for the averaged method, which has its own resamples.
- **Most parents for one variable** is one number under *More settings*, for GES, Tabu, hill climbing, MMHC and K2, which all obey it. It starts at 10, as today. PC-stable, B and the classifiers don't have it.
- The seed and the number of resamples (200) are under *More settings*. The same data, settings and seed always give the same result.

**What you already know** opens the page below. Each line is a sentence: *must point to*, *can't point to*, *comes before*, and *every other variable* can be either side.
The same facts can be drawn on the picture. The methods obey them, whatever the data say. A method that can't obey them (PC-stable, B and all the classifiers) is off while there are lines, and says why.

![What you already know](../assets/design/learning-2/light/06-known.png#only-light)
![What you already know](../assets/design/learning-2/dark/06-known.png#only-dark)

**What a line means:**

| Line | The learner |
|---|---|
| *A must point to B* | always has that arc |
| *A can't point to B* | never has that arc; the other direction is still possible |
| *A comes before B* | never has an arc from B to A. An arc from A to B is possible, not required. Nothing is said about other variables, or about a path from B to A through them |

*Comes before* is stored for each pair, with `StructureConstraints.comesBefore(A, B)`, which forbids the arc from B to A. Its list of tiers isn't used: *A before B* and *C before D* would then also rule out an arc from D to A, which nobody said.

Lines that can't all hold are marked before the run: *These three lines form a circle: Asia, Tuberculose, TbOrca.*

**The order** appears only for K2. While nobody has set it, the page says so and offers **Use the recommended method**. **This order is right**
takes the note away. The keys ⌥↑ and ⌥↓ move the selected variable, as the buttons do.

![The method that needs an order](../assets/design/learning-2/light/07-order.png#only-light)
![The method that needs an order](../assets/design/learning-2/dark/07-order.png#only-dark)

### While it learns

![While it learns](../assets/design/learning-2/light/08-running.png#only-light)
![While it learns](../assets/design/learning-2/dark/08-running.png#only-dark)

- The four parts are listed with their time. The time that is left is shown only in the third part, from the resamples that are done: *About 40 seconds left*.
- **Stop here and use the {n}** keeps the arcs and the resamples that are done. It shows from the 20th resample on. Later, the percentages say *of 120 resamples*.
- **Cancel** goes back to step 3, with nothing learned and every choice kept.
- The tab can be left while it works. When it ends, its name gets a dot, and the status line of the other tab says *Learning: Chest_Clinic is ready.*
- **If it fails,** the part that failed says why in one sentence, with **Try again** and **Copy the details**.

## 4. Review

![Review: how sure each arc is](../assets/design/learning-2/light/09-review.png#only-light)
![Review: how sure each arc is](../assets/design/learning-2/dark/09-review.png#only-dark)

**What is drawn.** The arcs are what the method found in *all* the rows. The number on an arc is the share of resamples that
**connected the two variables, in either direction** (`ArcStrength.getStrength()`). The two are different things, so a weak arc stays in the picture and shows its number.

- **The number says nothing about the direction.** *Cance → Fumante, 73%* means that 73% of the resamples connected the two; only about 44% had the arc in that direction. The page never shows the second number: a dashed arc says it in a way that is harder to misread.
- **An arc that the person required** shows *required* and no number, because it would always be 100%. A pair ruled out in both directions is never in **Left out**.
- **Leave out arcs below** starts at *50%*, and has *Keep all*, *50%*, *80%* and *95%*. The arcs that go move to the list **Left out**, and a click there brings one back.
- **An arc's panel** has its number, what competes with it, and the buttons **Use {other arc}** and **Remove this arc**. With *Arc*, the person draws a new one. An arc that the person added, turned or brought back has *you* after its number.
- **Two arcs compete** when another variable was left out as a parent of the same node, and the resamples connected it to that node, in either direction, at least 25% of the time. If the two starting columns agree in at least 95% of the rows, the panel says so, with the count: *TbOrca and Cance differ in only 6 of the 1,000 rows.*
- **Left out** lists the three pairs that were connected most often but have no arc in the network, from 5% on, and *All {n}…* opens the rest. A click adds the arc in the direction that was more frequent, dashed if the data can't tell.
- **Without resamples,** there are no numbers and no *Leave out arcs below*. The panel says why.
- **When it found no arcs,** the page says *No arcs found*, and that the columns look independent in this data. It names what may help: more rows, another method, or what you already know.
- **The sentence under the title** is always there: an arc means that two variables go together in the data, not that one causes the other.
- Every change here can be undone. An arc that would close a circle can't be drawn, and the status line says which nodes form it.

### Directions

![An arc whose direction the data can't tell](../assets/design/learning-2/light/10-direction.png#only-light)
![An arc whose direction the data can't tell](../assets/design/learning-2/dark/10-direction.png#only-dark)

- **A dashed arc** could point either way: both fit the data equally well. A click on it, or Enter, turns it. The panel asks which one makes sense and lists the others that are open.
- **Choosing a direction** makes the arc solid. Other dashed arcs that then have only one direction left turn solid too, and the status line says how many.
- **When the choices together stop fitting,** because they point two arcs at one node that weren't both there before, the page says so at once and offers a set of directions that fits. **Keep my choices** is allowed: the person may know more than the data.

![Two directions that no longer fit](../assets/design/learning-2/light/11-conflict.png#only-light)
![Two directions that no longer fit](../assets/design/learning-2/dark/11-conflict.png#only-dark)

### Compare

![Two networks learned from the same rows](../assets/design/learning-2/light/12-compare.png#only-light)
![Two networks learned from the same rows](../assets/design/learning-2/dark/12-compare.png#only-dark)

**Compare…** asks for a second method, or a network file with the same variables, learns with the same rows and settings, and shows both. Nodes stay in the same
places. Dashed arcs count as the same in either direction. The table has one row for each pair of variables where they differ. **Save the comparison…** writes that table and both pictures.

## The learned network

![The learned network, with an observation](../assets/design/learning-2/light/13-learned.png#only-light)
![The learned network, with an observation](../assets/design/learning-2/dark/13-learned.png#only-dark)

**Open the network** learns the probabilities and opens the network in a tab of its own, in *Beliefs*, all of it in view. It has no file yet, so closing it asks. With nothing or one node selected, the panel has **Learned from**: the file, the number of rows and the
method. **Learn again…** goes back to the steps with the same choices. The learning tab stays open until the person closes it.

## Update a network with new data

![Update: the network, the new rows and how they match](../assets/design/learning-2/light/14-update.png#only-light)
![Update: the network, the new rows and how they match](../assets/design/learning-2/dark/14-update.png#only-dark)

- Two files, no *frontier set*. The counts of the earlier data are kept beside the network under the same name (`clinic.learning-state`), as [Learning dialog flow](learning-dialog.md) proposes. **Use other counts…** opens another file, also today's `.obj`.
- **With no saved counts,** the page asks for the data the network was learned from, makes the counts and then goes on with the new rows. If the person doesn't have those data, this first update keeps the arcs, learns the tables from the new rows alone and saves their counts for the next time, as today. The page says so before it runs: *Without the earlier data, the tables will come from the 500 new rows only.*
- **A column that doesn't match** is marked, with the choices *Is this node: …* and *Leave it out*. A new state is an error with its line, because the network has no place for it.
- **The new tables come from the new rows only.** The page says so as long as that is how the calculation works ([#567](https://github.com/UnBBayes/unbbayes/issues/567)).

![Update: what changed](../assets/design/learning-2/light/15-update-review.png#only-light)
![Update: what changed](../assets/design/learning-2/dark/15-update-review.png#only-dark)

An added arc is blue with **+**, a removed one is thin and grey with **×**. The table has the beliefs before and now, with a change of more than 5 points in bold. **Save as…** proposes `clinic-updated.net` and saves
the counts beside it. **Discard** leaves both files as they were.

## Fill in the tables of a network

The arcs stay. The page is the one of the update, without the counts, and the button is **Learn the probabilities**. The data can also be scores from 0 to 1, one column for each clue, as in *Learn a classifier*: this is how *Virtual Evidence Learning* trains a network that the person already has. The result opens as the learned network does. A state that has no rows gets the message *No rows with {state}: its numbers are only a guess.* in the panel of its node.

## Learn a classifier

![Learn a classifier](../assets/design/learning-2/light/16-classifier.png#only-light)
![Learn a classifier](../assets/design/learning-2/dark/16-classifier.png#only-dark)

- The same four steps. Step 2 asks what to predict, and the picture shows the shape the network will have.
- **Each on at most one other** is TAN. **As the data say** is BAN, and only then does step 3 ask for a method.
- **When the clues are scores** (numbers from 0 to 1, one column for each clue), step 2 says *These columns are scores. Each one is read as the chance that its clue is true.* The clues can't depend on each other then. This is today's *Virtual Evidence Learning*.

## Where every function goes

| Today | Learning 2.0 |
|---|---|
| *Tools › Learning*; opening a `.txt` or `.csv` | *Tools › Learning*, the start page of Core, or opening the file |
| *Tools › TAN*, *Tools › BAN* | *Learn a classifier*, step 2 |
| *Tools › Virtual Evidence Learning* | *Learn a classifier*, when the clues are scores. *Open network to train*: *Fill in the tables of a network*, which also takes scores |
| *Training data: {n} cells were skipped* | On the data page, before learning: *3 cells aren't numbers from 0 to 1 and will be left out*, with **Show them** |
| *Tools › Incremental Learning* | *Update a network with new data* |
| *Is this a compacted file?* and *Select the column that has the frequencies* | *One column counts repeated rows*, step 1 |
| *Check the variables to include*; *Choose the class variable* | Step 2 |
| *Paradigm* and *Algorithm* | *Method*, step 3. The paradigm goes: each method belongs to one |
| *GES_DAG*, *PC-stable-DAG* | Gone as choices. Every network opens with all its arcs directed, and Review shows which directions are open |
| *CBL-A*, *CBL-B*: only in the Java API, they left the window with #391 | PC-stable does the same job without needing an order. #1158 removes them from the API |
| *Metric* | *Score* |
| *Parameter* | A named setting for each thing it could hold. K2's threshold is *Least gain for one more parent* |
| *Variable order*, *Up*, *Down* | *Order*, only for K2. B used it only to break ties, and now takes the file's order |
| *Maximum parents* of one variable (a double-click in the order list opens *Name*, *States* and *Maximum parents*) | *Most parents for one variable*, one number for all, in *More settings*. A limit for a single variable goes from the window and stays in the Java API. The states are in step 2 |
| *Relations* (*Parents*, *Children*) | *What you already know*. **Goes for BAN and B:** they take those arcs only as a starting point and can't obey the other lines |
| *Average over bootstrap resamples*, its three settings | *Keep only the arcs that keep coming back*, with Tabu. **Averaging with hill climbing goes** from the window: Tabu does the same search and also gets out of dead ends. It stays in the Java API |
| *PC-stable: rows per degree of freedom*, *No limit* | Settings of *Test for independence* |
| Progress bar, *Cancel run* | *While it learns* |
| *Edit the Learned Network*: add, turn and remove arcs | *Review* |
| *Rebuild net structure and return to edit mode* | *Open the network* |

## How it is built

The plug-in's page is one component that Core puts in a tab. Its parts take what they need as arguments and never look for the main window.

```mermaid
classDiagram
    class LearningPage {
        <<Mediator>>
        +show(Step)
    }
    class LearningStep {
        <<Strategy>>
        +load(LearningRequest)
        +save(LearningRequest.Builder)
        +problems()
    }
    class LearningRequest {
        <<Memento>>
        data, variables, method, settings, knowledge
    }
    class LearningRun {
        <<Observer>>
        +learn() LearningResult
        +stopAndKeep()
        +cancel()
    }
    class LearningResult {
        arcs, open directions, arc strengths, left out
    }
    class ReviewModel {
        <<Command>>
        +direct(from, to)
        +add(from, to)
        +remove(from, to)
        +checkDirections()
    }
    LearningPage o-- LearningStep
    LearningStep --> LearningRequest
    LearningPage --> LearningRun
    LearningRun --> LearningResult
    ReviewModel --> LearningResult
```

`LearningRequest`, `LearningRun`, `LearningResult` and `ReviewModel` have no window, so tests, Java programs and the MCP server can use them. [Learning 2.0: the API without windows](learning-2-api.md) describes them, and its names are the ones to build. Incremental Learning adds its task to the
start page through the extension point `LearningEntry`, as the older page proposes: it needs Learning, and Learning doesn't need it.

**Today's code already has** GES as the default, arc strength with progress and cancel (`BootstrapArcStrength`), required and forbidden arcs and an order (`StructureConstraints`), missing values in the tables (`ParameterFitter`), CSV files with codes for missing (`CsvDataSet`), and the check that chosen directions still fit.

**It needs, without any window:**

1. **Stop and keep.** `BootstrapArcStrength` already keeps the finished resamples when its time budget ends, but a cancel throws them away. A click must take the first path.
2. **One result object.** Arcs, open directions, strengths and the arcs left out, for every method.
3. **A set of directions that fits,** given the ones the person chose, and which nodes are in the way when none does. `Pdag.toDag()` already completes a graph with some directions fixed. It returns its problems as text, not as nodes.
4. **Two arcs that compete,** with the count of rows where two columns differ.
5. **Facts that contradict each other,** found before the run, with the nodes of the circle. `StructureConstraints.check` already finds a circle of required arcs, but returns text, and it doesn't see a circle that mixes *must point to* with *comes before*.
6. **The learning state as a text file,** beside the network. Today's `.obj` is a serialized Java object. It stays readable, but isn't written any more.
7. **A network of clues from scores,** made from the header of the file. Today the person must bring the network.
8. **Resamples that obey what the person knows.** `BootstrapArcStrength` learns each resample without the `StructureConstraints`, so today a required arc could show a tiny percentage. Each resample must get the same facts and the same limit on parents as the run on all the rows.

## Building order

Small pull requests, in this order. Each one that changes a screen gets a design review. Learning 2.0 doesn't delay the current priorities: no team starts it before the PM opens the release.

| # | Piece | Needs | From Core 5.0's shared parts ([#2981](https://github.com/UnBBayes/unbbayes/issues/2981)) |
|---|---|---|---|
| 1 | The request, the run and the result, with stop and keep, and resamples that obey the facts (needs 1, 2 and 8 above) | #1154, the public API | None |
| 2 | Directions, competing arcs and contradicting facts (3, 4 and 5) | 1 | None |
| 3 | The page in a tab: start page, steps at the left, title, buttons and status line | Core 5.0's tabs | Status line. **New:** the steps |
| 4 | Steps 1 and 2: Data and Variables | 1, 3 | **New:** the table with boxes and small bars |
| 5 | Step 3: method, settings, order, and *While it learns* | 1, 3 | None |
| 6 | *What you already know* | 2, 5 | Canvas with *Arc*, as in Core's *Model* |
| 7 | Step 4: Review with directions | 2, 5 | Tool with a word, right panel, number formatter. **New:** arc labels and dashed arcs |
| 8 | Opening the network, and *Learned from* in its panel | 7 | A section that a plug-in adds to the right panel |
| 9 | Classifiers, and clues as scores (7) | 4, 5 | None |
| 10 | Fill in the tables | 4, 8 | None |
| 11 | Update with new data, in Incremental Learning (6) | 4, 7 | None |
| 12 | Compare | 7 | None |
| 13 | Tutorials, pictures and the migration guide, in English and Portuguese | What ships | None |

**Smallest version to release:** 1 to 9, and 13. The four entries of today leave the *Tools* menu only when their task is in the new page: if 11 is late, *Incremental Learning* keeps its entry and its windows. If 10 or 12 is late, its card or button isn't shown.

**What Learning needs from Core and nobody has asked for yet:**

| Part | What Learning needs |
|---|---|
| **Steps at the left** | 4 to 6 steps, each with a name and one line; done, current and not yet; done steps open with a click or Enter. MEBN Learning uses the same |
| **Arc labels** | Text on an arc, in a rounded box that stays readable over other arcs; one style for selected |
| **Dashed arcs** | A dashed line that can be clicked and reached with the keyboard |
| **A section in the right panel** | A plug-in adds one titled section to the panel of a node or of the network |
| **Table with boxes** | Rows with a box, text, a small bar and a warning line; the arrow keys move, Space ticks |

## Words

The words of [Core 5.0](core-5.md#words) hold here. New ones:

| English | Português |
|---|---|
| Learn a network · Update a network with new data | Aprender uma rede · Atualizar uma rede com dados novos |
| Fill in the tables of a network · Learn a classifier | Preencher as tabelas de uma rede · Aprender um classificador |
| Data · Variables · Learn · Review | Dados · Variáveis · Aprender · Revisar |
| One column counts repeated rows | Uma coluna conta linhas repetidas |
| Values that mean “missing” | Valores que significam “faltando” |
| Method · Score · More settings | Método · Pontuação · Mais ajustes |
| Find the arcs from the data | Encontrar os arcos a partir dos dados |
| Keep only the arcs that keep coming back | Manter só os arcos que se repetem |
| I know the order of the variables | Eu sei a ordem das variáveis |
| Test for independence | Testar independência |
| Show how sure each arc is | Mostrar a certeza de cada arco |
| What you already know | O que você já sabe |
| must point to · can't point to · comes before | precisa apontar para · não pode apontar para · vem antes de |
| Stop here and use the 120 | Parar aqui e usar as 120 |
| connected in 73% of 200 resamples · required | ligados em 73% de 200 reamostras · exigido |
| Leave out arcs below · Left out | Deixar de fora arcos abaixo de · Ficaram de fora |
| the data can't tell the direction | os dados não dizem a direção |
| Two arcs compete here | Dois arcos competem aqui |
| These two directions no longer fit the data equally well. | Estas duas direções não se ajustam mais tão bem aos dados. |
| Point both away from Fumante · Keep my choices | Apontar os dois para fora de Fumante · Manter minhas escolhas |
| Open the network · Learned from · Learn again… | Abrir a rede · Aprendido de · Aprender de novo… |
| These arcs are from before your last change. | Estes arcos são de antes da sua última mudança. |
| No arcs found | Nenhum arco encontrado |
| What do you want to predict? · Clue | O que você quer prever? · Pista |

![Review in Portuguese](../assets/design/learning-2/light/17-review-pt.png#only-light)
![Review in Portuguese](../assets/design/learning-2/dark/17-review-pt.png#only-dark)

## Accessibility

- **Keyboard:** F6 goes between the steps, the page, the panel and the buttons. On the canvas, Tab goes from arc to arc, Enter turns a dashed one, Delete removes one. Everything on the canvas is also in the panel.
- **Screen readers:** an arc reads *From Cance to Dispneia; the two were connected in 51% of 200 resamples*, then *direction not certain* if it is dashed, and *changed by you*. The progress is announced once for each part, and every 25%.
- **Never colour alone:** dashed, **+**, **×**, *you*, *only here* and the warning sign all have a shape or a word.
- **Contrast** follows Core's colours: 4.5:1 for text and 3:1 for lines. A left-out arc in the update is the only thing below that, and the list names it.
- **Below 1000 px** the panel opens over the canvas. **Below 800 px** the steps become one line, *Step 4 of 4: Review*, that opens the list.

## Risks

- **Resampling is slow on wide data.** 200 runs of a method that takes 2 seconds is about 7 minutes. The arcs show as soon as they are found, the percentages fill in while the person already looks, and the person can stop. If piece 1 can't do that, the page stays on *While it learns*.
- **A percentage looks like the chance that an arc is right.** It isn't: it says how often this method connects the two in data like these. The legend and the tooltip always say *connected in … of 200 resamples*, never *sure 73%*.
- **People may read arcs as causes.** The sentence under the title stays on every review page.
- **Update and tables from the last rows only** (#567) can surprise. The note stays until that is fixed.

## Done when

- `Chest_Clinic.txt` goes from *Choose a data file…* to an open network with four clicks, and gives the arcs and probabilities of [Learn a network from data](../tutorials/learning.md).
- The percentages on Review are `ArcStrength.getStrength()`, either direction, from `BootstrapArcStrength` with 200 resamples and seed 1: 73% for Cance and Fumante.
- With *Asia must point to Tuberculose*, every resample has that arc, and no pair that was ruled out in both directions appears under *Left out*.
- *Stop here* after 120 resamples shows percentages *of 120 resamples*.
- The two updates of [the incremental learning tutorial](../tutorials/incremental-learning.md) give the same arcs and beliefs.
- Every row of [Where every function goes](#where-every-function-goes) has been tried.
- Pictures in light and dark, English and Portuguese, match these, and the design review says ok.

## About the pictures

They are Swing components painted off screen, not a working program. The data are the plug-in's own examples, with names in Portuguese: *Cance* is lung cancer, *Fumante* is
smoker, *Dispneia* is short breath. Learning 1.17.0 calculated the arcs, probabilities and percentages: GES and MMHC with BIC on the 1,000 rows of `Chest_Clinic.txt`, and 200 resamples with seed 1. The update has the numbers of the incremental learning tutorial. *contact-lenses_missing.txt* really has the 12 gaps in 10 rows.
Illustrative: the state of the running page, the recent list, and the wait. Source: `tools/design-mockups/LearningMockups.java`.
