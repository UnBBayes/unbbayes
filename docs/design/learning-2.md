# Learning 2.0: UX spec

**Status:** Approved: the direction by Rommel on 2026-12-23, the page by the [independent review](https://github.com/UnBBayes/unbbayes/issues/1153#issuecomment-8168034961) on 2026-12-28, and the parts added on 2026-12-30 by [their own review](https://github.com/UnBBayes/unbbayes/pull/4869). Ships with Core 5.0 — **Issues:** #1153 (this design), #1155 to #1157 (the build), #2207 (update with new data), #1095 (arc review) — **Updated:** 2026-12-30 — **Owner:** Org · Product designer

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
- **Every arc says how often it came back.** UnBBayes learns again from 200 resamples of the rows, without being asked, when the
  data have no gaps. The number is the *share of resamples*. It isn't the chance that the arc is true.
- **What the data can't tell is shown, not hidden:** an arc with an open direction is dashed, and two arcs that compete are named.
- **It needs the windows of Core 5.0** ([Core 5.0 windows](core-5.md)) and uses the steps of
  [MEBN Learning 0.3.0](mebn-learning-0.3.md).

**Added on 2026-12-30:** the pictures of [More settings](#more-settings) and of [Save the settings…](#save-the-settings), and what comes with Core 5.0 and what waits for 2.1 ([the ruling](https://github.com/UnBBayes/unbbayes/issues/1438#issuecomment-8225893337)). *Compare…* is one of those that wait, so its button left the pictures of step 4.

**Settled while steps 1 to 3 were built (2026-12-30):** the rules and words of *Data*, *Variables*, *Learn* and *While it learns* now say what the design reviews of [#4956](https://github.com/UnBBayes/unbbayes/pull/4956), [#4976](https://github.com/UnBBayes/unbbayes/pull/4976), [#4951](https://github.com/UnBBayes/unbbayes/pull/4951) and [#4972](https://github.com/UnBBayes/unbbayes/pull/4972) agreed. The largest change: a column with many numbers can be learned, with each number as a state.

## What Rommel decided

"Yes to all three" (2026-12-23, [#1768](https://github.com/UnBBayes/unbbayes/issues/1768)):

1. **Direction:** this design is the direction for Learning 2.0, with one tab, four steps and a start page.
2. **How often each arc comes back:** checked every time, without being asked, when the data have no gaps. On large data the person can
   stop it and keep what is done.
3. **One entry:** Learning, TAN, BAN, Virtual Evidence Learning and Incremental Learning become *Learning*.

This page takes the place of the windows in [Learning dialog flow](learning-dialog.md). Three decisions of that page stay: the
default method (D2), the warning for K2 without an order (D4), and hiding what doesn't apply (D6).

## Rules for every page

- The tab is named *Learning: {file}*. Its steps are at the left, each with one line about what was chosen, such as *5 of 10 variables*. A step that is done has a check mark and opens with a click.
- **Changing an earlier step** keeps every later choice that still makes sense. A result that no longer matches the choices stays visible, with the line *These arcs are from before your last change.* and the button **Learn again**.
- The status line says what is true now. The buttons are at the bottom right: **Back**, then the next step by its name (*Continue to Variables*). The first step has no **Back**; **Start page** is there for that.
- **Start page** goes back to the four tasks. **Help** opens this plug-in's page on the site.
- **Save on the tool bar is off** in a learning tab, with the tooltip *Open the network first, then save it.* The learned network is saved from its own tab, and an update with **Save as…** on its page.
- Closing the tab while it learns, or with a network that was not opened or saved, asks as Core does (*Closing and quitting*). Before that it asks only when a choice was changed: *Leave Learn a network?*
- **Another data file while a task is open** asks only when something would be lost: *Learn from another file?* **Start page** loses nothing: the page has **Back to {file}** then.
- **The panel at the right** is 280 px wide and scrolls when its text doesn't fit. In *Data* it stays beside the table in the smallest window too.
- Names and states appear as they are in the file. The numbers follow Core's rule for beliefs. Percentages of resamples are whole numbers, with *<1%* and *>99%*; *0%* and *100%* only when it is exactly none or all.

## Start

![Start: four things to do](../assets/design/learning-2/light/01-start.png#only-light)
![Start: four things to do](../assets/design/learning-2/dark/01-start.png#only-dark)

- *Tools › Learning* opens this page, and so does **Learn** on Core's start page. A data file opened with *File › Open…* or dropped on the window goes straight to **Data**.
- **Try the example** opens an example that comes with the plug-in, with names in the language of the window: `Chest_Clinic_en.txt` has *Smoking*, and `Chest_Clinic.txt` has *Fumante*. The two files have the same rows and the same order of columns, and only the first line differs. Today there is only the Portuguese one, and an English reader has to guess what *Fumante* means. It keeps its name, so links and tutorials still work.
- **The update gets English files too:** `Chest_Clinic_learned_en.net` and `Chest_Clinic_new_cases_en.txt`. The columns of the new rows have to match the nodes.
- **Recent** lists the last ten results that were opened or saved. With none, the table is not shown.
- **Update a network with new data** is there only when the Incremental Learning plug-in is installed.

## 1. Data

![Data: the first rows, and how the file was read](../assets/design/learning-2/light/02-data.png#only-light)
![Data: the first rows, and how the file was read](../assets/design/learning-2/dark/02-data.png#only-dark)

- The file is read at once, and **How it was read** shows what was assumed: the separator (spaces or tabs, comma, semicolon or tab), whether the first row has the names, and the values that mean *missing*. `?` and an empty cell always count, and the person can add codes such as -99. A change reads the file again. Enter in a box that wasn't changed does nothing.
- **One column counts repeated rows** is a box, not a question. Ticked, a list next to it names the column. It is ticked by itself when the last column has only whole numbers and is named `count`, `freq` or `frequency`, and looked for again after another separator or other names. The line below the table then says *200 rows, which count as 1,000*.
- **An error stays on this page,** with the line and the reason: *Line 14 has 7 values, but there are 8 columns.* The separator box shows what the file was read by, so it can be changed. A column that can't be the count keeps the table in view, and only the next step is off.
- **The table shows up to 100 rows.** Tab leaves it, and doesn't go from cell to cell.
- **A column of numbers** can be learned, with each number as a state. With more than 10 different numbers it starts unticked in the next step, with the reason. Groups of numbers are made in the file: making them here is outside 2.0.

![Data with missing values](../assets/design/learning-2/light/03-gaps.png#only-light)
![Data with missing values](../assets/design/learning-2/dark/03-gaps.png#only-dark)

**Missing values** are marked in the table and counted by column: the panel lists the five columns with the most, and says *and 3 more*. It also says that the recommended method still uses every row, and that how often
each arc comes back can't be checked, because resampling needs complete rows. In step 3, *Keep only the arcs that keep coming back* is off, with that reason. *Test for independence* and MMHC stay on, with the line *Each test skips the rows with a gap in its columns*.

## 2. Variables

![Variables: what to learn](../assets/design/learning-2/light/04-variables.png#only-light)
![Variables: what to learn](../assets/design/learning-2/dark/04-variables.png#only-dark)

- One row for each column: a box, the name, the states and their share of the rows. The panel shows the selected one.
- **The bar and the states have the same order.** The most common state has the accent colour, in the bar, beside its name and in the panel; the others are grey, with a small space between them. The row names as many states as fit, up to three, and says *and 4 more*. The tooltip has up to 30 states with their share, and the panel 12.
- **A bar stays honest with rare states.** Up to three states narrower than 3 px get 3 px, and the widest state gives up that width. With more narrow states than that, every part has its true place, without spaces, and the most common one is at least 1 px wide.
- **Worth knowing** has at most one line for each variable, the first that applies. The panel says what it means for the selected one:

| Line | When | Its box |
|---|---|---|
| *Has no values* | no row has a value | can't be ticked: grey, with a dash |
| *Has only one state* | every row says the same | starts unticked |
| *Many numbers: 73* | numbers, more than 10 different ones | starts unticked |
| *Every row is different* | more than 10 different values, and each appears once | starts unticked |
| *Only 10 rows with Visit* | fewer than 30 rows | ticked |

- **Select all** ticks everything that can be ticked, also what starts unticked. With nothing ticked, the next step is off, and the status line says *Tick at least one variable.*
- **Many numbers** is a warning, not a stop: *Each number becomes a state of its own: 73 states. The more states, the fewer rows for each. Groups such as 20-29 often work better: make them in the file, then choose it again.* When the panel has more than 12 states, this sentence stands above them.
- **In a window too narrow for the panel** (the step has less than 700 px), its sentence stands under the table, and the shares are in the tooltips.
- A rare state is not an error. The panel says what it means: *10 of the 1,000 rows say Visit. With so few, an arc here can be missed even if it is real.* When the column has gaps, it counts only *the rows with a value*.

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

- **The score** says what it does in words. BIC is the default. A score that doesn't suit the method isn't offered: with K2, GH or GHS, the open directions that GES shows would be wrong, because those scores don't rate them equally.
- **The line under the title** says where the person stands: *The recommended choices are already set*, *Your choices are set*, or, in the warning colour, what stops the run. **Learn the network** can be pressed in the first two cases.
- **Check how often each arc comes back** is ticked, and stays as the person leaves it. It is off, with the reason beside it, when values are missing, and not shown for the averaged method, which has its own resamples.

#### More settings

![More settings, for the recommended method](../assets/design/learning-2/light/19-more-settings.png#only-light)
![More settings, for the recommended method](../assets/design/learning-2/dark/19-more-settings.png#only-dark)

**More settings** opens the rest in the same card, and **Fewer settings** closes it. It stays as the person leaves it. A method shows only the settings it uses:

| Setting | Starts at | Takes | Methods |
|---|---|---|---|
| **Most parents for one variable** | 10 | a whole number, 0 or more | GES, Tabu, averaged Tabu, hill climbing, MMHC, K2 |
| **Most steps** | empty: until nothing gets better | empty, or a whole number, 0 or more | GES, Tabu, averaged Tabu, hill climbing, MMHC |
| **Resamples** | 200; 50 for averaged Tabu | a whole number, 1 or more | All |
| **Seed** | 1 | any whole number, also below 0 | All. The same data, settings and seed always give the same result |
| **Also try turning arcs** | ticked | — | GES |
| **Networks not to go back to** | 10 | a whole number, 0 or more | Tabu, averaged Tabu |
| **Steps without a better one** | 10 | a whole number, 1 or more | Tabu, averaged Tabu |
| **New starts** | 0 | a whole number, 0 or more | Hill climbing, MMHC |
| **Arcs changed at each start** | 1; only when *New starts* isn't 0 | a whole number, 1 or more | Hill climbing, MMHC |
| **Most variables in one test** | empty: no limit | empty, or a whole number, 0 or more | MMHC |
| **Rows that the prior is worth** | 1 | a number more than 0 | Every method with a score, only when the score is BDeu |
| In the card: **Significance level** | 0.05 | a number more than 0 and less than 1 | PC-stable, MMHC |
| In the card: **Share to keep** | 50% | 0% or more, and less than 100% | Averaged Tabu |
| In the card: **Least gain for one more parent** | 1 | a number, 0 or more | K2 |

- *Share to keep*, *Least gain for one more parent*, *Significance level* and *No limit (may be slow)* belong to the choice of the method, so they stand in the card without opening *More settings*. MMHC shows its *Significance level* there too.
- **A setting that was changed** shows when the card is closed: *More settings (2 changed)*. **Use the recommended settings** is there only then, also for the settings that stand in the card of the method. It sets them all back, keeps the method, the score and the order, and the focus goes to **Fewer settings**.
- ***Resamples* keeps two numbers:** one for the check (200) and one for the averaged method (50).
- **Thousands are written without a comma or a point,** because the two languages use them differently. The reason beside the field shows how: *Write thousands without a comma or a point: 1000.* In Portuguese, a comma may also be the decimal one, so for `1,500` no number is proposed: *Escreva os milhares sem ponto nem vírgula.*
- **A number that can't be used** keeps its field red, with the reason in place of the line beside it. The reason is the *Takes* of its row, in the [words](#words): *A whole number, 1 or more.* **Learn the network** is off until it is right, and its tooltip names the field.
- ***Resamples* is off while nothing is checked:** when *Check how often each arc comes back* isn't ticked, or is off because values are missing. It keeps its number. That box says whether to check, so the field doesn't take 0, although the program does: there, 0 means no check.

#### What you already know

**Add what you know…** opens the page below. Each line is a sentence: *must point to*, *can't point to*, *comes before*, and *every other variable* can be either side.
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

Lines that can't all hold are marked before the run: *These three lines form a circle: Asia, Tuberculosis, TbOrCa.*

#### The order

It appears only for K2, and the line under the title says that this method needs it. While nobody has set it, the page says so and offers **Use the recommended method**. **This order is right**
takes the note away. The keys ⌥↑ and ⌥↓ move the selected variable, as the buttons do. One variable is always selected: bold, with the accent line and the pale fill. The focus stays on the button that was pressed, and goes to the variable when that button turns off. After **Use the recommended method** it goes to that method. A move counts as setting the order. The order stays while it has every variable that is ticked: ticking one that it doesn't have asks again.

![The method that needs an order](../assets/design/learning-2/light/07-order.png#only-light)
![The method that needs an order](../assets/design/learning-2/dark/07-order.png#only-dark)

### While it learns

![While it learns](../assets/design/learning-2/light/08-running.png#only-light)
![While it learns](../assets/design/learning-2/dark/08-running.png#only-dark)

- The four parts are listed with their time, *under 0.1 s* for the fastest. The time that is left is shown only in the third part, from the resamples that are done: *About 40 seconds left*.
- **Look at the arcs now** comes as soon as the arcs are found, and opens Review without waiting for the rest. The percentages come in there when they are ready, and the person's changes stay. Until then the status line says *Resample 120 of 200*, with **Stop here and use the 120** beside it, and *Leave out arcs* is off. The averaged method doesn't have this button, because its arcs are known only at the end.
- **Stop here and use the {n}** keeps the arcs and the resamples that are done. It shows from the 20th resample on. Later, the percentages say *of 120 resamples*.
- **Cancel** goes back to step 3, with nothing learned and every choice kept.
- **A line under the buttons** says how the three differ, because the first one doesn't stop the run: *Looking at the arcs doesn't stop the check. Stop here keeps the arcs and the 120 resamples that are done. Cancel keeps only your choices.* It names only the buttons that are there. For the averaged method: *Stop here finds the arcs from the 30 resamples that are done.*
- The tab can be left while it works. When it ends, its name gets a dot, and the status line of the other tab says *Learning: Chest_Clinic is ready.*
- **If it fails,** the title is *The run stopped*, and the part that failed says why in one sentence, with **Try again**, **Copy the details** and **Back to the choices**. The choices are kept. Without enough memory, it says that and not the error.
- **Afterwards,** the title is *The network is learned*, and this view stays until **Back to the choices** is pressed or step 3 is opened again. Both show the choices as they were.
- **If some resamples fail,** the percentages count the others, and the legend on Review says so: *connected in 73% of 197 resamples; 3 failed*. If all of them fail, the arcs stay and there are no percentages, as below.

## 4. Review

![Review: the arcs, and how often each one came back](../assets/design/learning-2/light/09-review.png#only-light)
![Review: the arcs, and how often each one came back](../assets/design/learning-2/dark/09-review.png#only-dark)

**What is drawn.** The arcs are what the method found in *all* the rows. The number on an arc is the share of resamples that
**connected the two variables, in either direction** (`ArcStrength.getStrength()`). Its name is **share of resamples**. The two are different things, so a weak arc stays in the picture and shows its number, until the person leaves it out.

- **The number says nothing about the direction.** *Cancer → Smoking, 73%* means that 73% of the resamples connected the two; only about 44% had the arc in that direction. The page never shows the second number: a dashed arc says it in a way that is harder to misread.
- **An arc that the person required** shows *required* and no number, because it would always be 100%. A pair ruled out in both directions is never in **Left out**.
- **Leave out arcs** starts at *None*, and has *Below 50%*, *Below 80%* and *Below 95%*. So the network doesn't depend on whether the arcs were checked, and no arc goes while the person is looking at it. The arcs that go move to the list **Left out**, and **Add** there brings one back. An arc that is required, or that the person added or chose a direction for, always stays.
- **An arc's panel** has its number, what competes with it, and the buttons **Use {other arc}**, **Turn this arc** and **Remove this arc**. A dashed arc has the question under [Directions](#directions) in the place of **Turn this arc**. With *Arc*, the person draws a new one. An arc that the person added, turned or brought back has *you* after its number.
- **Two arcs compete** when another variable was left out as a parent of the same node, and the resamples connected it to that node, in either direction, at least 25% of the time. If the two starting columns agree in at least 95% of the rows, the panel says so, with the count: *TbOrCa and Cancer differ in only 6 of the 1,000 rows.*
- **Left out** lists the three pairs that were connected most often but have no arc in the network, from 5% on, and *All {n}…* opens the rest. **Add** draws the arc in the direction that was more frequent, dashed if the data can't tell.
- **Without resamples,** there are no numbers and no *Leave out arcs*. The panel says why: nobody asked for them, the data have gaps, it was stopped before the first one, or all of them failed.
- **When it found no arcs,** the page says *No arcs found*, and that the columns look independent in this data. It names what may help: more rows, another method, or what you already know.
- **The sentence under the title** is always there: an arc means that two variables go together in the data, not that one causes the other.
- Every change here can be undone. An arc that would close a circle can't be drawn, and the status line says which nodes form it.

### Directions

![An arc whose direction the data can't tell](../assets/design/learning-2/light/10-direction.png#only-light)
![An arc whose direction the data can't tell](../assets/design/learning-2/dark/10-direction.png#only-dark)

- **A dashed arc** could point either way: both fit the data equally well. A click selects it, as it does any arc, and changes nothing. The panel then asks which direction makes sense and lists the others that are open. Neither choice is marked until the person makes one, although the arc has to be drawn in one of the two directions: so the direction that is drawn can be chosen too.
- **Choosing a direction in the panel** is what turns the arc. It makes the arc solid, with *you* after its number, and the panel keeps the question, so the choice can be changed. Other dashed arcs that then have only one direction left turn solid too, and the status line says how many.
- **An open direction can stay open.** The panel says what happens then: *If you leave them, the network keeps the directions that are drawn. What it calculates hardly changes.* It says *hardly*, because the learned tables are smoothed a little differently.
- **When the choices together stop fitting,** because they point two arcs at one node that weren't both there before, the page says so at once and offers a set of directions that fits. **Keep my choices** is allowed: the person may know more than the data.

![Two directions that no longer fit](../assets/design/learning-2/light/11-conflict.png#only-light)
![Two directions that no longer fit](../assets/design/learning-2/dark/11-conflict.png#only-dark)

### Compare

![Two networks learned from the same rows](../assets/design/learning-2/light/12-compare.png#only-light)
![Two networks learned from the same rows](../assets/design/learning-2/dark/12-compare.png#only-dark)

**Comes in 2.1** ([#1156](https://github.com/UnBBayes/unbbayes/issues/1156)). Until then step 4 has no such button.

**Compare…** asks for a second method, or a network file with the same variables, learns with the same rows and settings, and shows both. Nodes stay in the same
places. Dashed arcs count as the same in either direction. The table has one row for each pair of variables where they differ. **Save the comparison…** writes that table and both pictures.

## The learned network

![The learned network, with an observation](../assets/design/learning-2/light/13-learned.png#only-light)
![The learned network, with an observation](../assets/design/learning-2/dark/13-learned.png#only-dark)

**Open the network** learns the probabilities and opens the network in a tab of its own, in *Beliefs*, all of it in view. It has no file yet, so closing it asks. With nothing or one node selected, the panel has **Learned from**: the file, the number of rows and the
method. **Learn again…** goes back to the steps with the same choices. The learning tab stays open until the person closes it.

### Save the settings

**Save the settings…** writes a small text file, so that somebody else gets the same network ([#1304](https://github.com/UnBBayes/unbbayes/issues/1304)). The link stands under *Learned from*, in the picture above. It opens the usual window for saving, beside the data file.

- **When it shows:** in the tab that **Open the network** opened, until that tab is closed, also after the network is saved. The choices and the changes in Review are known only there. A network that is opened from a file has no **Learned from**, so no link either.
- **Not after *Fill in the tables* or *Update*.** They start from a network that the person already has, which the file doesn't hold.
- **A classifier has the link too.** Its file also says which variable to predict, which clues are in, and the kind: *Each on at most one other*, *As the data say*, or that the clues are scores. Only *As the data say* has a method and its settings. Opening the file shows *Learn a classifier*, at step 3.
- **Its name** is `Chest_Clinic_en.learning-settings`. With `.txt`, *File › Open…* would take it for data.
- **What it has:**
    - how the data were read, the columns, the method and its settings, the seed, and what the person already knew;
    - **the person's changes in Review:** directions that were chosen, arcs that were added, turned or removed, and the level of *Leave out arcs*;
    - the version of Learning, because a later one can find other arcs ([#4114](https://github.com/UnBBayes/unbbayes/issues/4114));
    - the name of the data file, its number of rows, and a fingerprint (SHA-256) of the rows as they were read. The rows themselves aren't in it.
- **Opening it** with *File › Open…* reads the data beside it, or asks for them, and shows step 3 with every choice made. After **Learn the network**, the changes are made again in Review, each with *you*. One that isn't possible any more is left out, and the status line names it.

![Step 3 after a settings file was opened beside other rows](../assets/design/learning-2/light/18-from-settings.png#only-light)
![Step 3 after a settings file was opened beside other rows](../assets/design/learning-2/dark/18-from-settings.png#only-dark)

- **The line under the title** says where the choices come from: *The choices come from Chest_Clinic_en.learning-settings.* It goes when the person changes one of them.
- **Your changes in Review** counts what will be made again. The card is there only when the file has changes.
- **When something differs,** a note in step 3 says so, and learning still works. With both, there are two notes, the rows first:
    - **Other rows,** by the fingerprint: *These aren't the rows that the settings were saved with, so the network can be another one.* The same rows with another separator have the same fingerprint. In another order they don't, because the resamples depend on the order.
    - **Another version:** *The settings were saved with Learning 2.0.0. This is 2.1.0, which can find other arcs.*
- **When it can't be opened,** nothing changes, and the message says why: *This file isn't a settings file of Learning.* · *These data have no column {0}, which the settings need. Choose other data.* The second one has **Choose the data…**.

## Update a network with new data

![Update: the network, the new rows and how they match](../assets/design/learning-2/light/14-update.png#only-light)
![Update: the network, the new rows and how they match](../assets/design/learning-2/dark/14-update.png#only-dark)

- Two files, no *frontier set*. The counts of the earlier data are kept beside the network under the same name (`clinic.learning-state`), as [Learning dialog flow](learning-dialog.md) proposes. **Use other counts…** opens another file, also today's `.obj`.
- **With no saved counts,** the page asks for the data the network was learned from, makes the counts and then goes on with the new rows. If the person doesn't have those data, this first update keeps the arcs, learns the tables from the new rows alone and saves their counts for the next time, as today. The page says so before it runs: *Without the earlier data, the tables will come from the 500 new rows only.*
- **A column that doesn't match** is marked, with the choices *Is this node: …* and *Leave it out*. A new state is an error with its line, because the network has no place for it.
- **The new tables come from the new rows only.** The page says so as long as that is how the calculation works ([#567](https://github.com/UnBBayes/unbbayes/issues/567)).

![Update: what changed](../assets/design/learning-2/light/15-update-review.png#only-light)
![Update: what changed](../assets/design/learning-2/dark/15-update-review.png#only-dark)

An added arc is blue with **+**, a removed one is thin and grey with **×**. The table has the beliefs before and now, with a change of more than 5 points in bold. **Save as…** proposes `clinic-updated.net`, saves
the counts beside it, and opens the new network in a tab of its own. The file that was updated never changes. **Back** goes to the files. **Discard** goes to the start page and saves nothing.

## Fill in the tables of a network

The arcs stay. The page is the one of the update, without the counts, and the button is **Learn the probabilities**. The data can also be scores from 0 to 1, one column for each clue, as in *Learn a classifier*: this is how *Virtual Evidence Learning* trains a network that the person already has. The result opens as the learned network does. A state that has no rows gets the message *No rows with {state}: its numbers are only a guess.* in the panel of its node.

## Learn a classifier

![Learn a classifier](../assets/design/learning-2/light/16-classifier.png#only-light)
![Learn a classifier](../assets/design/learning-2/dark/16-classifier.png#only-dark)

- The same four steps. Step 2 asks what to predict, and the picture shows the shape the network will have.
- **The variable to predict is always in.** Its box is ticked and off, with the tooltip *To leave this one out, choose another variable to predict.* Leaving out other columns never changes which one is predicted ([#3432](https://github.com/UnBBayes/unbbayes/issues/3432)).
- **Each on at most one other** is TAN. Step 3 then has no method, score or order to choose. It says *The clues are connected by a tree: each one depends on what you predict and on at most one other clue.* and has the button **Learn the network**. No method means no **More settings** either.
- **As the data say** is BAN, and step 3 asks for the method and the score, with that method's own **More settings**. With both, *What you already know* is off, with the reason, because a classifier can't obey it.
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
| The box *Absolute frequency* under a node's table, with *Update CPT* | Stays, in the learned network and not on this page. In Core 5.0 it is a tab on [the table's title line](core-5.md), like every plug-in's. Its texts get Portuguese ([#1667](https://github.com/UnBBayes/unbbayes/issues/1667)). The new classes don't keep the counts yet: number 10 under [How it is built](#how-it-is-built) |
| The file type *NET (Dirichlet dist.)*, which keeps those counts | Goes as a choice. From Core 5.0, a plain `.net` keeps the counts when it is opened and saved ([File formats](../reference/file-formats.md#hugin-net)), so nobody has to answer *NET or NET (Dirichlet dist.)?* any more. The class stays for Java programs |
| The options of the iterative second-order junction tree | Stay, in Core's [Options](core-5.md#options), page *Calculation*, below the name of the algorithm. Their texts get Portuguese ([#1666](https://github.com/UnBBayes/unbbayes/issues/1666)) |

## Where the planned functions go

Every planned function of Learning has a place here, or the reason why it has none. Checked against the open issues on 2026-12-28, and against the ruling for Core 5.0 on 2026-12-30.

**In 2.0, with Core 5.0**

| Function | Where it goes |
|---|---|
| The result doesn't depend on the order of the columns ([#4114](https://github.com/UnBBayes/unbbayes/issues/4114)) | No control. In 2.0 the page says it; in 2.1 the methods are repaired. A method that still depends on it says so under its name in step 3: *With the columns in another order, this method can find other arcs.* K2 needs no such line: its order is on the page |
| Repeat somebody else's result ([#1304](https://github.com/UnBBayes/unbbayes/issues/1304)) | [Save the settings…](#save-the-settings) in *Learned from* |
| The class variable when columns are left out ([#3432](https://github.com/UnBBayes/unbbayes/issues/3432)) | Step 2 of [Learn a classifier](#learn-a-classifier) |
| Counts that add up from one update to the next ([#567](https://github.com/UnBBayes/unbbayes/issues/567)) | No control. The note *The new tables will come from the 500 new rows only* goes, and *How it decides* says how many rows the tables stand for |
| Update, fill in the tables ([#2207](https://github.com/UnBBayes/unbbayes/issues/2207), [#3139](https://github.com/UnBBayes/unbbayes/issues/3139)) | Their own sections |
| An arc drawn behind a node ([#2484](https://github.com/UnBBayes/unbbayes/issues/2484)) | Review places its nodes with Core's *Arrange*, which keeps arcs away from other nodes where it can. The person can move them |

**In 2.1**

| Function | Where it goes |
|---|---|
| Compare two networks ([#1156](https://github.com/UnBBayes/unbbayes/issues/1156)) | [Compare](#compare) |
| A range for each learned probability ([#4115](https://github.com/UnBBayes/unbbayes/issues/4115)) | Beside the number, in the network's table and in the node's panel, not on this page. The Research lead first says what the range means; it gets a design of its own then. It says nothing about the arcs, so it never stands beside a share of resamples |
| Where each arc came from ([#1097](https://github.com/UnBBayes/unbbayes/issues/1097)) | In 2.0, Review already says *you* on an arc, and *required* for one that had to be there. In 2.1 the learned network keeps it: an arc's panel in *Model* says *From the data*, *From you* or *Suggested by the Assistant, accepted by you* |

**Later**

| Function | Where it goes |
|---|---|
| Arcs and an order that an agent suggests, as a hint ([#1094](https://github.com/UnBBayes/unbbayes/issues/1094)) | A fourth kind of line in *What you already know*: *probably points to*. The data can overrule it, and the page says so. The other three kinds are always obeyed |
| PC-stable obeys what the person knows ([#885](https://github.com/UnBBayes/unbbayes/issues/885)) | No control. The method isn't off any more while there are lines |
| More methods: H2PC and conservative PC, BOSS and GRaSP, exact search ([#1139](https://github.com/UnBBayes/unbbayes/issues/1139), [#1144](https://github.com/UnBBayes/unbbayes/issues/1144), [#1145](https://github.com/UnBBayes/unbbayes/issues/1145)) | Rows under *more methods*. The link then has only their number, and no names. Exact search is off above 20 variables, and says why |
| More scores: BDs, eBIC, qNML ([#1136](https://github.com/UnBBayes/unbbayes/issues/1136)) | The list *Score*, each with its line in words |
| Learning the arcs when values are missing ([#1146](https://github.com/UnBBayes/unbbayes/issues/1146)) | A method that is offered first when the data have gaps. The panel of step 1 then names it. Whether the arcs can be checked with resamples is decided there |
| A cause that isn't in the data ([#1140](https://github.com/UnBBayes/unbbayes/issues/1140), [#1141](https://github.com/UnBBayes/unbbayes/issues/1141)) | A method under *more methods*, and a new end for an arc in Review: a small circle, *the data can't tell what this end is*. Its result isn't a Bayesian network, so **Open the network** is off and says why. It needs a page of its own first |
| Networks over time ([#1182](https://github.com/UnBBayes/unbbayes/issues/1182)) | A fifth card on the start page. It needs a page of its own first |
| Learning from the Assistant ([its page](assistant.md)) | **Go on in Learning** opens step 3 with the file and what the person said, already in *What you already know* |

**Small repairs in today's windows**

| Issue | With 2.0 |
|---|---|
| *No limit* sends two values ([#2279](https://github.com/UnBBayes/unbbayes/issues/2279)), and *CSV data files* is only in English ([#2386](https://github.com/UnBBayes/unbbayes/issues/2386)) | Both go with their windows. They are worth repairing only in a 1.x release |
| *Incremental Learning* stays in English in the Portuguese menu ([#4316](https://github.com/UnBBayes/unbbayes/issues/4316)) | Goes with the menu entry, in Core 5.0 |

**Outside this page:** groups made from columns of numbers, benchmarks, speed, faults without a screen, and the issues that only prepare a release.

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

**It needed eight things without a window.** Six of them are built, in [#3131](https://github.com/UnBBayes/unbbayes/issues/3131) and [#3132](https://github.com/UnBBayes/unbbayes/issues/3132), as a preview in the package `unbbayes.learning.api`: stop and keep (1), one result for every method (2), a set of directions that fits (3), two arcs that compete (4), facts that contradict each other (5), and resamples that obey what the person knows (8).

**Still to build:**

- **The learning state as a text file (6),** beside the network. Today's `.obj` is a serialized Java object. It stays readable, but isn't written any more.
- **A network of clues from scores (7),** made from the header of the file. Today the person must bring the network.
- **The settings as a text file (9),** written from a `LearningRequest` and the changes in its `ReviewModel`, and read back, for [Save the settings…](#save-the-settings).
- **The counts in the learned network (10).** Today's window keeps them beside each table, and *Absolute frequency* and the second-order algorithm use them. `createNetwork()` leaves them out.

## Building order

Small pull requests, in this order. Each one that changes a screen gets a design review. Learning 2.0 comes out together with Core 5.0 and asks for Core 5.0.0; until then it is built inside the new window.

| # | Piece | Needs | From Core 5.0's shared parts ([#2981](https://github.com/UnBBayes/unbbayes/issues/2981)) |
|---|---|---|---|
| 1 | Built: the request, the run and the result, with stop and keep, and resamples that obey the facts (1, 2 and 8) | — | None |
| 2 | Built: directions, competing arcs and contradicting facts (3, 4 and 5) | 1 | None |
| 3 | Built: the page in a tab, with the start page, steps at the left, title, buttons and status line | Core 5.0's tabs | Status line. **New:** the steps |
| 4 | Built: steps 1 and 2, Data and Variables | 1, 3 | None. The table with boxes and small bars is built here, in Learning |
| 5 | Built: step 3, with method, settings, order and *While it learns* | 1, 3 | None |
| 6 | *What you already know* | 2, 5 | Canvas with *Arc*, as in Core's *Model* |
| 7 | Step 4: Review with directions | 2, 5 | Tool with a word, right panel, number formatter. **New:** arc labels and dashed arcs |
| 8 | Opening the network, and *Learned from* in its panel, with **Save the settings…** and its text file (9), and the counts (10) | 7 | A section that a plug-in adds to the right panel |
| 9 | Classifiers, and clues as scores (7) | 4, 5 | None |
| 10 | Fill in the tables | 4, 8 | None |
| 11 | Update with new data, in Incremental Learning (6) | 4, 7 | None |
| 12 | Compare, in 2.1 | 7 | None |
| 13 | Tutorials, pictures and the migration guide, in English and Portuguese | What ships | None |

**Comes with Core 5.0:** 1 to 11, and 13 ([the ruling](https://github.com/UnBBayes/unbbayes/issues/1438#issuecomment-8225893337)). There is one *Learning* entry then, and the four entries of today leave the *Tools* menu, so filling in the tables (10) and updating (11) can't be late. If the design of *Save the settings…* isn't approved when 8 is ready, only that link waits for 2.1.

**What Learning needs from Core** ([#3133](https://github.com/UnBBayes/unbbayes/issues/3133)):

| Part | What Learning needs |
|---|---|
| **Steps at the left** | 4 to 6 steps, each with a name and one line; done, current and not yet; done steps open with a click or Enter. MEBN Learning uses the same |
| **Arc labels** | Text on an arc, in a rounded box that stays readable over other arcs; one style for selected |
| **Dashed arcs** | A dashed line that can be selected with a click and with the keyboard |
| **A section in the right panel** | A plug-in adds one titled section to the panel of a node or of the network |

**The table with boxes** is Learning's own: rows with a box, text, a small bar and a warning line; the arrow keys move, Space ticks.

## Words

The words of [Core 5.0](core-5.md#words) hold here. New ones:

| English | Português |
|---|---|
| Learn a network · Update a network with new data | Aprender uma rede · Atualizar uma rede com dados novos |
| Fill in the tables of a network · Learn a classifier | Preencher as tabelas de uma rede · Aprender um classificador |
| Data · Variables · Learn · Review | Dados · Variáveis · Aprender · Revisar |
| One column counts repeated rows | Uma coluna conta linhas repetidas |
| Your data · Check that the columns came out right. | Seus dados · Confira se as colunas saíram certas. |
| Some values are missing. Check that they really are. | Alguns valores estão faltando. Confira se faltam mesmo. |
| Only one column came out. Is the separator right? | Saiu só uma coluna. O separador está certo? |
| Choose another… | Escolher outro… |
| Other values that mean “missing” · ? and an empty cell count already. Add codes such as -99, with commas between them. | Outros valores que significam “faltando” · ? e uma célula vazia já contam. Acrescente códigos como -99, separados por vírgulas. |
| The recommended method still uses every row. How often each arc comes back can't be checked: that needs complete rows. | O método recomendado ainda usa todas as linhas. Não dá para conferir quantas vezes cada arco se repete: para isso, as linhas precisam estar completas. |
| {0} rows, which count as {1} | {0} linhas, que contam como {1} |
| {0} rows, {1} variables. Nothing to fix. · {0} values are missing, in {1} columns. | {0} linhas, {1} variáveis. Nada a corrigir. · {0} valores estão faltando, em {1} colunas. |
| {0} can't be read. Check that the file is still there and that you can open it. | Não foi possível ler {0}. Veja se o arquivo ainda está lá e se você pode abri-lo. |
| Leave {0}? · The choices you made there will be lost. · Leave | Sair de {0}? · As escolhas que você fez ali serão perdidas. · Sair |
| The run will stop, and the choices you made there will be lost. | O aprendizado vai parar, e as escolhas que você fez ali serão perdidas. |
| Learn from another file? · Your choices for {0} will be lost. · Choose a file… | Aprender com outro arquivo? · Suas escolhas para {0} serão perdidas. · Escolher um arquivo… |
| Back to {0} | Voltar para {0} |
| Has no values · Has only one state · Every row is different · Many numbers: {0} · Only {0} rows with {1} | Não tem valores · Tem um estado só · Cada linha é diferente · Muitos números: {0} · Só {0} linhas com {1} |
| No row has a value here, so there is nothing to learn from. | Nenhuma linha tem valor aqui, então não há com o que aprender. |
| A column that never changes says nothing about the others. | Uma coluna que nunca muda não diz nada sobre as outras. |
| Each value appears only once, so it can't show what goes with what. | Cada valor aparece uma vez só, então não mostra o que anda junto com o quê. |
| Each number becomes a state of its own: {0} states. The more states, the fewer rows for each. Groups such as 20-29 often work better: make them in the file, then choose it again. | Cada número vira um estado: {0} estados. Quanto mais estados, menos linhas para cada um. Faixas como 20-29 costumam funcionar melhor: crie-as no arquivo e escolha-o de novo. |
| {0} of the {1} rows say {2}. With so few, an arc here can be missed even if it is real. | {0} das {1} linhas dizem {2}. Com tão poucas, um arco aqui pode passar despercebido mesmo que exista. |
| {0} of the {1} rows with a value say {2}. | {0} das {1} linhas com valor dizem {2}. |
| Tick at least one variable. · No column of this file has a value. | Marque pelo menos uma variável. · Nenhuma coluna deste arquivo tem valores. |
| The recommended choices are already set. You can press Learn the network now. · Your choices are set. You can press Learn the network now. | As escolhas recomendadas já estão feitas. Você já pode apertar Aprender a rede. · Suas escolhas estão feitas. Você já pode apertar Aprender a rede. |
| Method · Score · More settings · Fewer settings | Método · Pontuação · Mais ajustes · Menos ajustes |
| More settings ({0} changed) · Use the recommended settings | Mais ajustes ({0} mudados) · Usar os ajustes recomendados |
| Most parents for one variable · more parents need many more rows | Máximo de pais por variável · mais pais precisam de muito mais linhas |
| Most steps · empty: until nothing gets better | Máximo de passos · vazio: até nada mais melhorar |
| Resamples · for how often each arc comes back | Reamostras · para quantas vezes cada arco se repete |
| Seed · the same seed gives the same result | Semente · a mesma semente dá o mesmo resultado |
| Also try turning arcs | Tentar também inverter arcos |
| Networks not to go back to · Steps without a better one | Redes às quais não voltar · Passos sem uma melhor |
| New starts · Arcs changed at each start | Novos começos · Arcos mudados em cada começo |
| Most variables in one test · empty: no limit | Máximo de variáveis em um teste · vazio: sem limite |
| Rows that the prior is worth | Linhas que a distribuição a priori vale |
| A whole number, {0} or more. · Empty, or a whole number, {0} or more. · A whole number. | Um número inteiro, {0} ou mais. · Vazio, ou um número inteiro, {0} ou mais. · Um número inteiro. |
| A number more than 0. · A number, 0 or more. · A number more than 0 and less than 1. · 0% or more, and less than 100%. | Um número maior que 0. · Um número, 0 ou mais. · Um número maior que 0 e menor que 1. · 0% ou mais, e menos de 100%. |
| Ready to learn from {0} rows. | Pronto para aprender com {0} linhas. |
| Write thousands without a comma or a point: {0}. | Escreva os milhares sem ponto nem vírgula: {0}. |
| Write thousands without a comma or a point. | Escreva os milhares sem ponto nem vírgula. |
| Significance level · a lower number leaves out more arcs | Nível de significância · um número menor deixa mais arcos de fora |
| Share to keep · an arc stays when more than this share of the runs has it | Parcela a manter · um arco fica quando aparece em mais do que esta parcela das vezes |
| Least gain for one more parent · a higher number leaves out more arcs | Ganho mínimo por um pai a mais · um número maior deixa mais arcos de fora |
| BIC: rewards fit, and charges for every extra number in a table | BIC: premia o ajuste e cobra por cada número a mais em uma tabela |
| AIC: rewards fit, and charges less than BIC for every extra number | AIC: premia o ajuste e cobra menos que o BIC por cada número a mais |
| BDeu: how likely the data are, after a prior that is spread evenly | BDeu: quão prováveis são os dados, com uma distribuição a priori repartida por igual |
| K2: how likely the data are, after a prior that counts every state once | K2: quão prováveis são os dados, com uma distribuição a priori que conta cada estado uma vez |
| MDL: the same formula as BIC, in logarithms of base 10 | MDL: a mesma fórmula do BIC, em logaritmos de base 10 |
| GH: the same formula as K2, in logarithms of base 10 · GHS: like GH, with a quick approximation for counts above 100 | GH: a mesma fórmula do K2, em logaritmos de base 10 · GHS: como o GH, com uma aproximação rápida para contagens acima de 100 |
| Find the arcs from the data | Encontrar os arcos a partir dos dados |
| Keep only the arcs that keep coming back | Manter só os arcos que se repetem |
| I know the order of the variables | Eu sei a ordem das variáveis |
| Test for independence | Testar independência |
| Check how often each arc comes back | Conferir quantas vezes cada arco se repete |
| Learns again from 200 resamples of your rows, and counts how often each pair of columns was connected. | Aprende de novo com 200 reamostras das suas linhas e conta quantas vezes cada par de colunas ficou ligado. |
| How often each arc came back | Quantas vezes cada arco se repetiu |
| Share of resamples: connected in 73% of 200 resamples | Parcela das reamostras: ligados em 73% de 200 reamostras |
| connected in 73% of 197 resamples; 3 failed | ligados em 73% de 197 reamostras; 3 falharam |
| This says how steady the arc is in data like yours. It isn't the chance that the arc is true. | Isto diz se o arco se mantém em dados como os seus. Não é a chance de o arco ser verdadeiro. |
| This method needs you to put the variables in order first. | Este método precisa que você ponha as variáveis em ordem antes. |
| and 4 more | e mais 4 |
| What you already know | O que você já sabe |
| must point to · can't point to · comes before | precisa apontar para · não pode apontar para · vem antes de |
| Look at the arcs now · Stop here and use the 120 | Ver os arcos agora · Parar aqui e usar as 120 |
| Looking at the arcs doesn't stop the check. Stop here keeps the arcs and the 120 resamples that are done. Cancel keeps only your choices. | Ver os arcos não interrompe a conferência. Parar aqui mantém os arcos e as 120 reamostras já feitas. Cancelar mantém só as suas escolhas. |
| Stop here finds the arcs from the 30 resamples that are done. Cancel keeps only your choices. | Parar aqui encontra os arcos com as 30 reamostras já feitas. Cancelar mantém só as suas escolhas. |
| The network is learned · The run stopped · Back to the choices · under 0.1 s | A rede foi aprendida · O aprendizado parou · Voltar às escolhas · menos de 0,1 s |
| An error stopped this part: {0}. Your choices are kept. If it happens again, copy the details and report it. | Um erro interrompeu esta parte: {0}. Suas escolhas foram mantidas. Se acontecer de novo, copie os detalhes e relate o problema. |
| There isn't enough memory for this run. Your choices are kept. | Não há memória suficiente para este aprendizado. Suas escolhas foram mantidas. |
| Open the network first, then save it. | Abra a rede primeiro e depois salve. |
| required · either way | exigido · qualquer lado |
| Leave out arcs · None · Below 50% | Deixar arcos de fora · Nenhum · Abaixo de 50% |
| Left out · Add · Turn this arc · Remove this arc | Ficaram de fora · Adicionar · Inverter este arco · Remover este arco |
| the data can't tell the direction; click to choose | os dados não dizem a direção; clique para escolher |
| The data fit both equally well. If you know which one comes first, let it point to the other. | Os dados se ajustam igualmente às duas. Se você sabe qual vem primeiro, faça-a apontar para a outra. |
| If you leave them, the network keeps the directions that are drawn. What it calculates hardly changes. | Se você deixar assim, a rede fica com as direções desenhadas. O que ela calcula quase não muda. |
| Two arcs compete here | Dois arcos competem aqui |
| These two directions no longer fit the data equally well. | Estas duas direções não se ajustam mais tão bem aos dados. |
| Point both away from Smoking · Keep my choices | Apontar os dois para fora de Fumante · Manter minhas escolhas |
| Open the network · Learned from · Learn again… | Abrir a rede · Aprendido de · Aprender de novo… |
| These arcs are from before your last change. | Estes arcos são de antes da sua última mudança. |
| No arcs found | Nenhum arco encontrado |
| What do you want to predict? · Clue | O que você quer prever? · Pista |
| To leave this one out, choose another variable to predict. | Para deixar esta de fora, escolha outra variável a prever. |
| The clues are connected by a tree: each one depends on what you predict and on at most one other clue. | As pistas são ligadas por uma árvore: cada uma depende do que você quer prever e de no máximo uma outra pista. |
| Nothing is saved yet. Save as… writes a new file and opens it in its own tab. Your clinic.net stays as it is. | Nada foi salvo ainda. Salvar como… grava um arquivo novo e o abre em uma aba própria. Seu clinic.net fica como está. |
| Save the settings… | Salvar os ajustes… |
| The choices come from {0}. | As escolhas vêm de {0}. |
| Your changes in Review · They are made again after learning. You can still change them. | Suas mudanças em Revisar · Elas são feitas de novo depois do aprendizado. Você ainda pode mudá-las. |
| Directions you chose · Arcs you added · Arcs you removed | Direções que você escolheu · Arcos que você adicionou · Arcos que você removeu |
| This file isn't a settings file of Learning. | Este arquivo não é um arquivo de ajustes da Aprendizagem. |
| These data have no column {0}, which the settings need. Choose other data. · Choose the data… | Estes dados não têm a coluna {0}, de que os ajustes precisam. Escolha outros dados. · Escolher os dados… |
| These aren't the rows that the settings were saved with, so the network can be another one. | Estas não são as linhas com que os ajustes foram salvos, então a rede pode ser outra. |
| The settings were saved with Learning 2.0.0. This is 2.1.0, which can find other arcs. | Os ajustes foram salvos com a Aprendizagem 2.0.0. Esta é a 2.1.0, que pode encontrar outros arcos. |
| With the columns in another order, this method can find other arcs. | Com as colunas em outra ordem, este método pode encontrar outros arcos. |

![Review in Portuguese](../assets/design/learning-2/light/17-review-pt.png#only-light)
![Review in Portuguese](../assets/design/learning-2/dark/17-review-pt.png#only-dark)

## Accessibility

- **Keyboard:** F6 goes between the steps, the page, the panel and the buttons. On the canvas, Tab goes from arc to arc and selects it. Enter goes to its panel, where the arrow keys choose a direction, and Esc comes back. Delete removes the arc and selects the next one, or the one before it, so the next Delete goes on from there; with none left, the canvas has the focus. Everything on the canvas is also in the panel.
- **Screen readers:** an arc reads *From Cancer to Dyspnoea; share of resamples: connected in 51% of 200 resamples*, then *direction not certain* if it is dashed, and *changed by you*. The progress is announced once for each part, and every 25%.
- **Never colour alone:** dashed, **+**, **×**, *you*, *only here* and the warning sign all have a shape or a word.
- **Contrast** follows Core's colours: 4.5:1 for text and 3:1 for lines. A left-out arc in the update is the only thing below that, and the list names it.
- **Below 1000 px** the panel opens over the canvas. **Below 800 px** the steps become one line, *Step 4 of 4: Review*, that opens the list.

## Risks

- **Resampling is slow on wide data.** 200 runs of a method that takes 2 seconds is about 7 minutes. The arcs show as soon as they are found, the percentages fill in while the person already looks, and the person can stop. The classes of piece 1 already do this.
- **A percentage looks like the chance that an arc is right.** It isn't: it says how often this method connects the two in data like these. The legend and the tooltip always say *connected in … of 200 resamples*. No text on the page says *sure*, *certain* or *probability* about an arc.
- **People may read arcs as causes.** The sentence under the title stays on every review page.
- **Update and tables from the last rows only** (#567) can surprise. The note stays until that is fixed.

## Done when

- `Chest_Clinic.txt` goes from *Choose a data file…* to an open network with four clicks, and gives the arcs and probabilities of [Learn a network from data](../tutorials/learning.md).
- The English and the Portuguese example give the same arcs, probabilities and percentages. A test compares them.
- The percentages on Review are `ArcStrength.getStrength()`, either direction, from `BootstrapArcStrength` with 200 resamples and seed 1: 73% for Cancer and Smoking.
- With *Asia must point to Tuberculosis*, every resample has that arc, and no pair that was ruled out in both directions appears under *Left out*.
- *Stop here* after 120 resamples shows percentages *of 120 resamples*.
- With and without *Check how often each arc comes back*, an unchanged review opens the same network.
- A click on a dashed arc changes nothing: *Undo* stays off.
- Settings that were saved after a direction was chosen and an arc removed give the same arcs and probabilities on another computer. With one row changed, step 3 says so.
- *Absolute frequency* shows the counts of the learned network, as today.
- The two updates of [the incremental learning tutorial](../tutorials/incremental-learning.md) give the same arcs and beliefs.
- Every row of [Where every function goes](#where-every-function-goes) has been tried.
- Pictures in light and dark, English and Portuguese, match these, and the design review says ok.

## About the pictures

They are Swing components painted off screen, not a working program. In the built steps, the line of *Variables* at the left says how many are ticked, in place of *What to learn*, and the line of *Learn* names the method. The data are the plug-in's own examples. The file of today has Portuguese names. The English pictures already show the
English files, which are still to be made: *Tuberculosis, Smoking, Cancer, TbOrCa* (tuberculosis or cancer), *Bronchitis* and *Dyspnoea* (short breath). Learning 1.17.0 calculated the arcs, probabilities and percentages: GES and MMHC with BIC on the 1,000 rows of `Chest_Clinic.txt`, and 200 resamples with seed 1. The update has the numbers of the incremental learning tutorial. *contact-lenses_missing.txt* really has the 12 gaps in 10 rows.
Illustrative: the state of the running page, the recent list, and the wait. Source: `tools/design-mockups/LearningMockups.java`.
