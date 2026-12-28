# MEBN Learning 0.3.0: learn from your own data

**Status:** Approved (#2850), direction approved by Rommel — **Issues:** #2852 (own data), #2578 (tracking) — **Updated:** 2026-12-24

**Context.** MEBN Learning learns a *multi-entity Bayesian network* (MEBN) theory, an **MTheory**, from tables that
point at each other. Version 0.2.0 can do it only as a test: it draws data from an MTheory you already have, learns a
model back and compares the two. Rommel asked for a much better interface, and then for the missing half: "we also need
a functionality and design for learning from data directly when we do not have an original MTheory to compare to"
([#2578](https://github.com/UnBBayes/unbbayes/issues/2578#issuecomment-8006381422)).

**Goal.** Someone with their own tables, and no MTheory, gets a model they can check, question, save and open in the MEBN
editor. Checking the learner against a known MTheory stays, as a second way to start.

**In short**

- **One window, two ways to start:** *Learn from your own data* (the main one) and *Check the learner*.
- **Own data has six steps:** Data, Columns, Learn, Quality, Review, Ask. There is no original on this path, so nothing is
  compared with one.
- **Quality comes before the model.** The first result a user sees is whether the model predicts rows it has not seen
  better than each column's own frequencies. The page says so just as plainly when it doesn't.
- **An arc's support is never shown alone.** Next to it is whether the arc held up on hidden rows.
- **It ships on Core 4.x** with today's colours and node cards. It waits for neither MEBN 2.0 nor Core 5.0.
- **The pipeline needs work first:** [nine changes](#what-the-pipeline-must-do), three of them found while making these
  pictures.

## Two layouts, and the one Rommel chose

| | A. Steps (0.3.0) | B. One window (later, perhaps) |
|---|---|---|
| **What it is** | A start page with two choices, then one job per page, with the steps on the left | Tables on the left, the model in the middle, and quality, arc and questions as tabs on the right |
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
- **Recent** lists the run folders, newest first, for both ways. A check reads *Check: 60 rows of Object, seed 7*, or only *Check* when
  it stopped before that was known. **Open** goes to Quality or Compare; for a run that failed
  or was cancelled, it goes to Learn. With no runs yet, the table is not shown.

When `mebn-learning` isn't installed, the page says so, and **Install** does it without a terminal. Both cards stay visible, with their
buttons disabled and the words *After you install it* beside them:

![Start, when the learning program is not installed](../assets/design/mebn-learning-0.3/light/02-start-missing.png#only-light)
![Start, when the learning program is not installed](../assets/design/mebn-learning-0.3/dark/02-start-missing.png#only-dark)

- **The card names both files before the click:** *The learning runs in a small separate program, mebn-learning, which has a part in Java. UnBBayes can
  install both for you, from the UnBBayes release on GitHub. The program's own libraries come from PyPI.* (The picture has earlier words.)
- **Install** takes two files, the program and its Java part, both attached to UnBBayes' own GitHub release of the same version. The plug-in has
  their addresses and their SHA-256 (a fingerprint of the file) built in. It downloads the program, checks it, and only then hands it to `uv`. Then
  the program just installed fetches its Java part, which must have the built-in fingerprint too. It starts only after the click, shows its progress
  in the card, and then the card goes away, the buttons work, and the status line says *mebn-learning is installed.*
- **If the program isn't the published file,** nothing is installed, and the card says *The download isn't the file we published. Nothing was installed.*
  with **Try again** and **Copy the details**.
- **If only the Java part is missing,** after a failure or an install in a terminal, the card is about that alone. Title: *One part is still missing*.
  Text: *mebn-learning is installed, but its Java part isn't. UnBBayes can install it for you, from the UnBBayes release on GitHub.* Blue button:
  **Install the Java part**, or **Try again** after a failure. Line for the terminal: `mebn-learning setup-java`. It needs no `uv`, and it leaves out
  *I have it: choose the program…*. A wrong file is *The Java part we downloaded isn't the file we published, so it wasn't installed.*
- **The Java that runs it** is the one UnBBayes runs on, since many users of the desktop packages have none on the `PATH`.
- **Never from PyPI** (the public Python package index) under the name `mebn-learning`: UnBBayes doesn't publish there, so anyone could take that name.
  The program's own libraries do come from PyPI, and the card says so.
- **The line for the terminal** installs the same file from the release on GitHub:
  `uv tool install https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.0/mebn_learning-0.3.0-py3-none-any.whl`.
  Not from the source: that needs Git, and on Windows Git stops at the repository's longest paths ("Filename too long").
- **For the release:** the program's file and the Java part are built before the plug-in, so that the plug-in can carry their SHA-256.
- **Without `uv`** (the installer for Python programs), UnBBayes doesn't install that too: the button is disabled, and the card says *Installing needs uv, a free
  installer for Python programs.* with **Get uv…**, which opens its page in the browser.
- **If a download fails,** the card says *The download didn't work. Check your internet connection and try again.* If `uv` fails, it shows the last line
  of the output. Both have **Try again** and **Copy the details**.
- **When an older program is there** ([#3252](https://github.com/UnBBayes/unbbayes/issues/3252)), the same card says *mebn-learning can be updated*, with **Update to 0.3.0**, **Go on with 0.2.0** and **Choose another program…**. With 0.2.0 the user can check the learner, but not learn from
  their own data. After *Go on*, one line stays in its place, with **Update…**. If the old file stays where it was, the card says so. All words, also for a copy from `pipx`, are in
  [the spec](https://github.com/UnBBayes/unbbayes/issues/3252#issuecomment-8022123353).
- **The keyboard** goes to **Try again** when the install ends, or to **Choose a folder of tables…** if it worked, unless the user has moved it.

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
- **A relation with too many rows for one parent** gets a note: *The learner may still find an arc across that link. Ask may not be able to use it for a row with more than about 12 linked rows whose values aren't known.*
  Most linked rows with a known value don't count, once [#3230](https://github.com/UnBBayes/unbbayes/issues/3230) is in. If 0.3.0 ships without it, the last sentence is *Above about 12 rows, Ask may not be able to answer questions that use it.* The learner doesn't look at the number of rows, so such an arc is learned, scored and shown in Review like any other. The limit is in the table that UnBBayes builds, and it depends
  on the states of the column at the far end: about 18 rows with two states, and about 12 with three. The note gives the limit for the tables at hand. The way to lift it later is `export --any-as chain`,
  which writes an `ANY` over many rows without the big table ([measured up to 500 rows](https://github.com/UnBBayes/unbbayes/blob/main/python/mebn-learning/docs/scaling-related-instances.md), with one feature).

**Edit keys…** answers two questions for one table: what names a row, and where its links go. It says at once whether the ticked columns tell
all rows apart, and how many rows each link matches. A link to a table with a key of several columns needs one column for each part.
Under such a link stands a note ([#3313](https://github.com/UnBBayes/unbbayes/issues/3313)): *The columns airport, day and hour are used to find the row in Weather, so they aren't learned at first. If one of them matters, tick it on Columns, where it is listed with Weather. A date, or a column that is a link by itself, can't be learned.*
Until 0.3.1 it asked for a copy of the column instead. When the file already states the link, the note is on the *Data* page, under the link.

![Edit keys: two columns that name a row together](../assets/design/mebn-learning-0.3/light/17-keys.png#only-light)
![Edit keys: two columns that name a row together](../assets/design/mebn-learning-0.3/dark/17-keys.png#only-dark)

**Add a link…** opens the steps in the same page, under the key:

![Add a link: two columns of Alarm find one row of Reading](../assets/design/mebn-learning-0.3/light/24-add-link.png#only-light)
![Add a link: two columns of Alarm find one row of Reading](../assets/design/mebn-learning-0.3/dark/24-add-link.png#only-dark)

1. **Which table?** *Each row of Alarm finds one row of …*
2. **One line for each part of that table's key,** with a column of this table to choose. UnBBayes picks the column with the same name, if there is one, and says how many of its values it finds.
3. **How many rows match** stands below, at once. With none, **Add this link** is off, and the text says *No row matches. Is it the right column?*
4. **Add this link** puts it in the list of links, and **Remove** beside a link takes it out again. The note about columns that aren't learned stands in the form, before the user decides.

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
  rows out is not neutral, and a count alone hides that. *missing* counts as a state here, like any other.
- Rows that belong to a left-out row go too, and the table says how many.

### 2. Columns

![Columns: what to learn, and in what order](../assets/design/mebn-learning-0.3/light/05-columns.png#only-light)
![Columns: what to learn, and in what order](../assets/design/mebn-learning-0.3/dark/05-columns.png#only-dark)

- **The order is the user's decision,** and the page says so first. It starts with referenced tables before the tables that
  point at them, then the order in the file. Drag, or Alt+Up and Alt+Down, moves a row.
- **Treat as** offers Category, Number, Date and Leave out. A **number** shows its groups, up to three, and their cut points (*up to
  12, 12 to 40, over 40*), which can't be changed in 0.3.0. A group that no learning row is in is merged into its neighbour, so some
  columns have two: *up to 28.67, over 28.67* ([#3250](https://github.com/UnBBayes/unbbayes/issues/3250)). A **date** isn't learned, but it is used to test on later rows.
- **A category with more than 6 different values is merged:** the 5 most frequent stay, and the rest become one state, *other*. The row says so before the user
  continues: *Keeps ATL, BOS, LAX, MCO and ORD. The 4 other values, in 31 rows, become “other”.* A tooltip lists the merged values. This can't be changed in 0.3.0.
- **A column of numbers with at most 6 different values is a category,** with one state for each number, and the row says *Few different numbers, so each is a state.*
  An empty value learned as *missing* is a state of its own, on top of these limits.
- Columns that look like identifiers or free text start unticked, with the reason.
- **A column that is part of a key or a link of several columns** starts unticked, from 0.4.0 on ([#3315](https://github.com/UnBBayes/unbbayes/issues/3315)). It is listed once, with the table that the link points at, before that table's other columns. The row says
  *Part of the key. Flight.hour points here. Tick it to learn it as a number.* The panel on the right says what it can explain.
  When two tables have the same values, only one of them can be learned. A tick on the second one moves it there, and the status line says *Staff.hour is learned instead of Weather.hour.*
- **Columns that give the answer away** can be left out here, and the panel on the right says when to. The user often notices only later, so
  Review offers it too: *TerrainType gives the answer away…* asks *Leave TerrainType out and learn again?*

![Columns with parts of keys: the hour is learned with the staff, so the one of the weather is unticked](../assets/design/mebn-learning-0.3/light/26-key-columns.png#only-light)
![Columns with parts of keys: the hour is learned with the staff, so the one of the weather is unticked](../assets/design/mebn-learning-0.3/dark/26-key-columns.png#only-dark)

- **What the learner can and can't find** states the limits before the user waits for a result.
- **Learning settings…** holds **Most parents**, the fewest cases before a warning (20) and the seed. The defaults suit
  a first run.
- **Prior** ([#3399](https://github.com/UnBBayes/unbbayes/issues/3399), in 0.5.0) is a choice in the same card: *BDeu1 (usual)* or *CELL1*, with two lines below *CELL1*: *Often accepts a link with fewer rows.* and *Several rows for each person? BDeu1 is safer.*
  (*Muitas vezes aceita uma ligação com menos linhas.* and *Várias linhas para cada pessoa? BDeu1 é mais seguro.*). Only *CELL1* is named elsewhere: *Prior: CELL1* among the limits on *Columns*, *· CELL1* in *Recent*, and *Learned with the prior CELL1.* on *Quality*. Removing an arc keeps the prior of the run.
- **Most parents** is a choice of 2 or 3 and starts at 2. The text beside it says *3 can predict better, but makes bigger tables.* The line
  *At most two parents for each column* in the picture follows this setting.

**How long it will take** is said before it starts ([#3030](https://github.com/UnBBayes/unbbayes/issues/3030)). With 3 parents, learning took about 20 times as long as with 2 on small generated data, and many columns make the difference larger:

![Learning settings, with the time beside each choice, and the question before a long run](../assets/design/mebn-learning-0.3/light/21-time.png#only-light)
![Learning settings, with the time beside each choice, and the question before a long run](../assets/design/mebn-learning-0.3/dark/21-time.png#only-dark)

- **Beside each choice of *Most parents*,** its own time. The status line of Columns has the time of the current choice: *7 columns to learn, from 5 tables. Takes at least 4 minutes.*
- **The time is for everything:** learning, the test on hidden rows, the 20 random halves, the reversed order and the final model. It says *at least*, because the time to score the hidden rows and to test each arc is added only later.
- **Rounded down,** never exact: *less than a minute*, *at least 4 minutes*, *at least 1 hour 20 minutes*. While it is being worked out, *Working out the time…*; when it can't be, *Time not known*.
- **Learn can be pressed before the time is known.** The question then comes as soon as it is, before learning starts. If the time can't be worked out, the page says so, and learning starts.
- **The question** comes after **Learn** and before anything runs, when the whole run would take over 10 minutes or need over half of the computer's memory. Both limits are the Research lead's choice, not measured.
    - **Learn with 3** goes on. **Use 2 parents** changes the setting and starts, and isn't there when the setting is already 2: then the button is **Learn anyway**, and the text says *Learning fewer columns takes less time.* If 2 parents are over a limit too, **Use 2 parents** asks again with the new numbers.
    - **Back to Columns,** or Esc, starts nothing.
    - For memory, the title is *This needs about 12 GB of memory*, and the text says *This computer has 16 GB. Other programs may become slow, or learning may stop.* When both limits are passed, the title gives the time and the text adds the memory.
- UnBBayes never changes 3 to 2 by itself.

### 3. Learn

![Learn: four named steps](../assets/design/mebn-learning-0.3/light/06-learn.png#only-light)
![Learn: four named steps](../assets/design/mebn-learning-0.3/dark/06-learn.png#only-dark)

Four steps, each with its result and time. The step that runs shows what is left, *About 6 minutes left*, and the number is corrected as columns finish. **Details** has the program's own output, and starts closed. When the last step
ends, Quality opens. **Cancel** stops the program and keeps what is finished.

![Learn, when a step fails](../assets/design/mebn-learning-0.3/light/07-learn-failed.png#only-light)
![Learn, when a step fails](../assets/design/mebn-learning-0.3/dark/07-learn-failed.png#only-dark)

A failure names the step, says in words what went wrong and what was kept, and offers the action that fixes it. **Run
again** starts from the step that failed.

### 4. Quality

![Quality: does it predict rows it has not seen?](../assets/design/mebn-learning-0.3/light/08-quality.png#only-light)
![Quality: does it predict rows it has not seen?](../assets/design/mebn-learning-0.3/dark/08-quality.png#only-dark)

**The headline is a count, in words:** *It predicts 6 of your 7 columns better than their overall frequencies.*

**Two questions, two scores** (the Research lead's
[ruling](https://github.com/UnBBayes/unbbayes/pull/2850), after an independent design review):

| Question | Score | Where |
|---|---|---|
| Can it predict this column in **Ask**, given what is known? | The column given **all the other known values** in the linked rows: its parents, and the columns that depend on it | The headline, table and warnings of Quality; the warning in Ask |
| Does this **arc** help? | The column with the arc, against the column learned again with only its other arcs | The ✓ and ? in Review |

The first one isn't a forecast from nothing, and the line under the title says so: *Each column given everything else that is known about the row.*
In this example nothing points at *TerrainType*, so its parents say nothing about it. But a report of the terrain does, and with it the gain is 1.11.

| Label | When | Drawn |
|---|---|---|
| **Better** | At least 30 separate days or groups, and the whole range is above zero | Accent line and dot |
| **Worse** | At least 30, and the whole range is below zero | Warning line and dot |
| **Not clear** | The range includes zero, or there are fewer than 30 | Grey line and dot; below 10, only the dot |
| **No better** | The learner found no arc to or from the column, so the two are equal | An empty ring |

- **Gain** is the drop in log-loss against each column's own frequencies. Log-loss is explained in one line under the title.
- **The range** resamples whole days, or whole groups of linked rows, never single rows. It is 95% for one column. With several, each uses
  100% − 5% ÷ (number of columns), so that seven columns don't bring seven chances of a false alarm: 99.3% for seven, 99% for five. The table's
  title gives the level, and **Tested on** gives the rows and the groups.
- **Between 10 and 29** days or groups, the page shows the range, and the label stays *Not clear*: *Too few separate days for a firm answer* (or
  *regions*, by name). **Below 10,** there is no range.
- **How rows are hidden.** With no date, whole groups of linked rows are hidden at random, in five rounds, and the status line says so. Here a group is
  a region with its objects and reports. With a date, see [below](#when-the-data-has-dates).
- **Would it help you pick?** The user names a column and a value. The answer is a count among the top 10% of rows, next to
  what picking at random would find.
- **Is it better than a simple rule?** The second comparison, against a method that looks at one linked row at a time. That method reads only parents, so it is compared with the score from the parents alone.
- **Would it learn this again?** The learner runs again on **20 random halves** of the days, or of the groups: *Found in 14 of 20 random halves of
  your regions.* Rounds would overstate it, because any two of them share 75% of their rows. When an arc goes through a table with many
  rows for each parent, halves of those parents are taken too, and the lower count is shown. The card also says what stays when the column order is reversed.
- The warning card names every column the user should not rely on. It is absent when there are none.

**If the first score isn't ready for 0.3.0,** the page uses the score from the parents alone, says *from its parents* wherever it appears, and
never says *Don't rely on this model to predict…*. It says instead: *Its parents don't predict it better than its overall frequencies. Evidence about other columns may
still help.*

The same page on tables one seventh the size, with 10 regions. This is a result users will often get, so it has to read as an answer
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
- **Random days** come second, in muted text and with no chart. *Similar days already seen* is why they can look better.
- **Not tested on later months** names the columns whose table has no date. If that table also points to no table with a date, its rows may be read in every period, and the card adds: *We assume these values were known from the start.*
- **What the test may read:** learning reads no row of the test months, not even through a link. The test itself fills in one value given the others, so it may read other rows of those months. The page says so in one line:
  *To test one value, the model may read the other rows of the same months.*
- In Review, ✓ and ? come from the later months.
- **Worse says what happened, not what the model is:** *On these months, ImageTypeReport did worse than its overall frequencies.* The card *What can make this happen?*
  gives the user something to check.

In this made-up example, two codes of the image report were swapped in May. *ImageTypeReport* looks useful on random days (gain 0.15) and is worse on the later months (−0.59).

**Tuning is on hold.** Rommel [asked](https://github.com/UnBBayes/unbbayes/issues/2852#issuecomment-8007290192) for a third period, *Tune*, between the two. The Research
lead [tested it](https://github.com/UnBBayes/unbbayes/issues/2852#issuecomment-8009160893) on a year of flights the learner hadn't seen: it did no better than allowing a third parent.
So 0.3.0 offers that choice in **Learning settings…** and has no tuning. If tuning comes back, its card must compare it with the usual settings on the same test
months, and say so when it isn't better.

#### When nothing can be predicted

![Quality, when no column is predicted better](../assets/design/mebn-learning-0.3/light/19-quality-none.png#only-light)
![Quality, when no column is predicted better](../assets/design/mebn-learning-0.3/dark/19-quality-none.png#only-dark)

The page is the same when the learner kept an arc by chance, with two differences. That column is *Not clear* instead of *No better*, or *Worse* when its range is wholly below zero. And the card says
*The arcs it found didn't help on hidden rows.* It says that it *found no column that helps predict another* only when there are no arcs.

This is a normal result, so the headline and the cards are never in the warning colours. Only a *Worse* column has them, on its word, line and dot, as on every Quality page. It says what to check next, and the main button goes back to
Columns. The model can still be reviewed, saved and queried.

**Never shown here:** a "structure accuracy", missing or reversed arcs, repair effort, the fit on the rows it learned
from, or the word *verdict*. Without an original, none of them can be known.

### 5. Review

![Review: what it learned, and what supports each arc](../assets/design/mebn-learning-0.3/light/10-review.png#only-light)
![Review: what it learned, and what supports each arc](../assets/design/mebn-learning-0.3/dark/10-review.png#only-dark)

- **The picture** groups the columns by table and draws an arc from each parent to its child. It is read-only, and is drawn
  with Core's node cards and `CanvasPalette`. No arc may cross a group's title; the mockup program checks that.
- **Each arc carries two facts:** its support in the data, and a mark for whether **this arc** helps on hidden rows. **✓** means *Helps, beyond the
  column's other arcs*; **?** means *Not clear that it adds anything*, and the arc is also dashed. The ✓ needs the arc's own range to be wholly above
  zero, and at least 30 days or groups. A useless second parent of a well-predicted column gets a **?**.
- **An arc is compared only with the column's other arcs.** The learner isn't asked to find a replacement for it, so **Help** on this page adds: *Another
  column could sometimes take this arc's place.*
- **When no arc of a *Better* column gets a ✓,** and it has two or more, the panel of each of them has one more sentence. If the arcs' own gains add up to less than half of
  the column's gain from its parents: *The arcs from A and B to C say much the same thing: together they help, and either one may be enough.* Otherwise: *The arcs from
  A and B to C help together, but it isn't clear how much each one adds.*
- **Selecting an arc** shows both facts in words, how many of the 20 random halves found it, the table behind it with its number of cases, and any equal paths.
- **An arc over many rows** and **an arc into a column with several parents** have their own panel, [below](#an-arc-over-many-rows).
- **Two paths that fit equally well.** When two paths give the same value in every row, the learner splits the support
  between them (0.50 each). The page adds them up, says that the data can't choose, and lets the user pick.
- **Remove this arc** learns that column again without it, tests again, and adds a line to *Changes* in the run. To add an
  arc, or edit a table by hand, the user opens the model in the MEBN editor.
- **Save as…** writes a `.ubf`. **Open in the MEBN editor** opens it in the editor of the installed MEBN version. The file has the arcs and the probabilities. The support, the ✓ and ? and the cases aren't in it: they stay in the run folder, and *Recent* opens them again. A line under
  the file dialog says so: *Support and cases stay with this run.*

On the small tables, *ObjectType → MTI* has support 0.97, and only 8 of 20 random halves found it. With 10 regions, no arc can get a ✓:

![Review, when support is high but the arc did not hold up](../assets/design/mebn-learning-0.3/light/11-review-weak.png#only-light)
![Review, when support is high but the arc did not hold up](../assets/design/mebn-learning-0.3/dark/11-review-weak.png#only-dark)

#### An arc over many rows

A machine has many readings. So an arc from a reading's column to the machine's can't say *the* temperature. It asks whether **at least one** linked row has a value:

![Review: Stopped depends on whether at least one Reading has a Temperature over 71.6](../assets/design/mebn-learning-0.3/light/22-many-rows.png#only-light)
![Review: Stopped depends on whether at least one Reading has a Temperature over 71.6](../assets/design/mebn-learning-0.3/dark/22-many-rows.png#only-dark)

- **The arc has the sign ≥1** beside its support, and the legend explains it.
- **The panel says it in a sentence,** in this form: *Whether **at least one** Reading linked to this Machine has a Temperature **over 71.6**.* The names are the user's own tables and columns. When the link goes through another table, the sentence adds *through Order*. When a row depends on the other rows of its own table, the row itself doesn't count, and the sentence says so: *Whether **at least one other** Reading of the same Machine has…*
- **The table has two rows,** *at least one* and *none*. A line says that a machine with no readings counts as *none*.
- **The same column through two links** can be in the model twice, such as an object's own region and the region it was reported in. There is still one arc in the picture. The panel has one sentence, support and mark for each link, and **Remove** is beside each. The arc shows the lower support, and **?** if either of them has it. Through one link the learner takes at most one value of a column.
- **As the parent chosen in a list,** where a node has two parents, it reads *When a Temperature over 71.6 is in: at least one* or *none*.
- **The list form** reads *Temperature to Stopped, whether at least one Reading is over 71.6, support 1.00, helps on hidden rows*.
- **Room for 0.5.0:** the same sentence takes *how many* ([#4048](https://github.com/UnBBayes/unbbayes/issues/4048)). Its sign is **#**, and the table's rows are *0, 1, 2 or more*.

**The most common value** ([#3684](https://github.com/UnBBayes/unbbayes/issues/3684), from 0.4.0). On links with few enough rows, an arc can take the most common value of all linked rows instead:

| Where | English | Português |
|---|---|---|
| Sign on the arc, in the place of *≥1* | most | + comum |
| Legend | **most** looks at many rows, and takes their most common value | **+ comum** olha muitas linhas e usa o valor mais comum delas |
| What it looks at | The **most common** Paint of the House rows linked to this Town. | O valor **mais comum** de Paint nas linhas de House ligadas a esta linha de Town. |
| … through another table | … linked to this Town through Street. | … ligadas a esta linha de Town por Street. |
| … the other rows of the same table | The **most common** Paint of the other House rows with the same town. | O valor **mais comum** de Paint nas outras linhas de House com o mesmo town. |
| Title of the table | Style for each most common Paint | Style para cada valor mais comum de Paint |
| Its rows | the values in their order, then *no House* | os valores na sua ordem, depois *sem House*, com *nenhuma linha de House* na dica |
| Line below it | If several values are equally common, the first of them in this table counts. | Se vários valores forem igualmente comuns, vale o primeiro deles nesta tabela. |
| As the parent chosen in a list | When the most common Paint is | Quando o valor mais comum de Paint é |
| Ask, *Cases behind it* | when the most common Paint is red · when there is no House | quando o valor mais comum de Paint é red · quando não há linha de House |
| Below the arcs, when a link has too many rows for it | The most common value wasn't tried on every link. Show where | O valor mais comum não foi tentado em todas as ligações. Mostrar onde |
| On a line of its own above *Save as…*, when the model uses it | On another computer, this model needs the MEBN plug-in 1.25.0 or later. | Em outro computador, este modelo precisa do plug-in MEBN 1.25.0 ou mais novo. |
| Its list, a line for each column at a link's end | Paint to Style, over House.town: one row of Town has up to 12 linked rows of House. With 3 values, at most 11 fit. | Paint para Style, por House.town: uma linha de Town tem até 12 linhas de House ligadas. Com 3 valores, cabem no máximo 11. |
| Learning settings, below *Most parents*, ticked | Also try the most common value of linked rows | Tentar também o valor mais comum das linhas ligadas |
| The limits on *Columns*, when it is off | Without the most common value of linked rows | Sem o valor mais comum das linhas ligadas |

- **The line below the arcs opens the reason and the links,** and it is a fact and not a warning, so it has no ⚠.
- **When the box changes,** the time beside *Most parents* is worked out again. If no link in the data can use it, the box is off and says why: *No link in your data can use it.*

#### The table when a column has several parents

*Temperature* depends on *Load* and *Type*, so its table has 9 rows. With three parents of three states it has 27. The panel stays small:

![Review: Temperature for each Load, when Type is Press](../assets/design/mebn-learning-0.3/light/23-two-parents.png#only-light)
![Review: Temperature for each Load, when Type is Press](../assets/design/mebn-learning-0.3/dark/23-two-parents.png#only-dark)

- **It shows the rows of the selected arc,** with one list for each other parent: *When Type is Press*. It starts at the choice with the most cases.
- **All 9 rows…** opens the whole table in a window, with a column for each parent and the number of cases. It can be sorted, copied and searched.
- **Few cases:** if any row of the whole table has under 20 cases, a line says how many: *⚠ 4 of 27 rows have under 20 cases.*
- **Groups of numbers** are short in the header: *≤62.33*, *≤71.6*, *>71.6*. The tooltip and the screen reader have the long form, *62.33 to 71.6*.

### 6. Ask

![Ask: one row, one column, and what is known about it](../assets/design/mebn-learning-0.3/light/12-query.png#only-light)
![Ask: one row, one column, and what is known about it](../assets/design/mebn-learning-0.3/dark/12-query.png#only-dark)

- The user picks a column and a row. **What is known** fills in from the tables: the row itself and the rows linked to it.
  A value can be left out, or changed to try a *what if*.
- **The question carries the links of that row,** and only the rows near it: those that the learned arcs connect to the asked row, directly or
  through other rows. No other row can change the answer. Without this rule, the question can't be answered at all on tables of this
  size (see [the pipeline](#what-the-pipeline-must-do), change 6).
- **If a limit cuts that set further,** the status line says *Leaves out 12 linked rows, because the question got too large. The answer can differ.* It takes the place of *Calculated exactly…*,
  and such an answer is never used for a quality number. Only rows that no remaining row depends on can be left out: that loses information, but says nothing false. Leaving out a flight
  that another row reads could turn *some flight is late* into *none is*. If the question is still too large, there is no answer, and the page gives the reason.
- **Naming the row** ([#3239](https://github.com/UnBBayes/unbbayes/issues/3239)). There is one field for each column of the key, with its name. Typing a part of a key lists the rows that match, 50 at most, with *50 of 2,210 rows. Type more to find yours.*
  When one field is filled, the others list only the values that go with it. The numbers of rows in the tables are never shown.
    - **No such row:** *No row of Reading has Machine m3 and Day d9.*
    - **Left out in Data:** *This row was left out in Data, because its Machine is empty. So the model can't answer about it.* with **Back to Data**.
- **Most linked rows with a known value don't count,** once [#3230](https://github.com/UnBBayes/unbbayes/issues/3230) is in. A known row stays in the question when its value is the one the arc asks about, or when something else in the answer needs it. In the picture, without *Type* the answer needs all four readings of *m3*, because their temperatures now say something about the type. So a machine with many readings can still be too large.
- When the tables already hold the value being asked for, the page says so and leaves it out.
- **Before any of them** shows what the evidence changed.
- **How far to trust it** stays beside every answer: the column's label and gain from Quality, whether the row was used for learning (then the answer *isn't a
  test*), and the cases behind it. A line under 20 cases is marked.
- **A merged value says so, and names what it is merged with.** In **What is known**, *SFO* shows as *SFO, learned as “other”*, and the line under the answer says *SFO counts
  as “other” here, together with DEN, JFK and SEA.* When the asked column has merged values, the answer has one line for them, *other*, never one for *SFO* alone, and under it *“other” is
  DEN, JFK, SEA and SFO.* Above six names, it gives the five most frequent and *and 12 more*, with all of them in the tooltip.
- **A number shows its group too:** *66.7 · 62.33 to 71.6*, because the model learned only the groups. The answer names groups, never one number, and says so. For a *what if*, the user types another number or picks a group; the number's group then shows beside it.

![Ask: a row with a key of two columns, and numbers](../assets/design/mebn-learning-0.3/light/25-ask-number.png#only-light)
![Ask: a row with a key of two columns, and numbers](../assets/design/mebn-learning-0.3/dark/25-ask-number.png#only-dark)

- **≈ isn't used in 0.3.0.** A group is a state like any other, so the calculation is exact. In 0.5.0 a number becomes a numeric node, and an answer about it can be *≈ Close, not exact*, as in [Core](https://github.com/UnBBayes/unbbayes/pull/3386). That is about steps. *Leaves out 12 linked rows* is about rows. The two sentences
  are different on purpose, and both can be true at once.
- **Calculated exactly from the learned model** is the status line. It doesn't say *exact answer*: the calculation is exact, and the model may still be wrong.
  It shows only for an answer that left out no linked row and passed the check in logarithms (change 6). When that check can't run, there is no answer, and the page gives the reason.
- If the asked column is *Not clear*, *Worse* or *No better* in Quality, that card is in the warning colour and moves above the answer.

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

The title counts every difference: *4 of 6 arcs recovered, 3 differences*, and the line below names them (another path, missed, added).

**Away** and **apart** are the total variation distance, as a percentage: half the sum of the differences between the two sets of probabilities, so 0% is the same and 100% is
nothing in common. A tooltip on both words says *How much probability would have to move to make the two equal*, and the report names the measure. The separate report window of the earlier design is gone: Compare has its tables, and **Export report…** writes
HTML or Markdown.

## States

| Page | Empty | Working | Problem | Buttons off |
|---|---|---|---|---|
| Start | No runs: the table is hidden | Reading a folder: a line in the status bar | Program missing: `02`. No `uv`, or a failed install: the same card with the reason. A run folder that can't be read is listed with the reason | Both cards' buttons, while the program is missing |
| Data | A folder with no tables: *There are no CSV files in this folder.* and **Choose another…** | *Reading Report, 3 of 6…* | `04`. A file that can't be read: a card with its name, the line and the reason | **Continue** while a key is only proposed or a table has none |
| Columns | No column left: *Tick at least two columns.* | – | A column with one value: unticked, *Only one value* | **Learn** with fewer than two columns |
| Learn | – | `06` | `07`. Cancelled: *You stopped this run.* and **Run again** | – |
| Quality | Fewer than 20 rows in the main table: *Too few rows to test. The model below is untested.* Fewer than 30 days or groups in the test: every label is *Not clear* (`09`). Fewer than 10: also no range | Changing the picked column: the card keeps its last answer | No column better is a result: `19` | – |
| Review | No arcs: *It found no arcs. Every column stands alone.* | Learning one column again: its node pulses once and the status bar says so | – | **Remove this arc** while it works |
| Ask | No row chosen: the answer side says *Choose a row to see an answer*. No such row, or one left out in Data: the message under the fields | *Working it out… 2 s* and **Cancel** | Too large to answer exactly: *This row is linked to too many others for an exact answer*, naming the link. Not checked: *This answer couldn't be checked, so it isn't shown*, with the reason | **Ask** without a row |

## What ships when

| | 0.3.0, on Core 4.x | Later |
|---|---|---|
| **Look** | Today's palette and node cards | The new design, when the plug-in moves to Core 5.0 |
| **Own data** | All six steps, CSV and SQLite, keys of several columns, dates | Other databases; typing in a table |
| **Data with dates** | Learn on earlier rows, test on later ones | Tuning on a period in between, on hold |
| **Order** | The user sets it; the effect of reversing it is shown | Suggesting an order |
| **Review** | Read-only picture; remove an arc; choose between equal paths | Editing on the MEBN 2.0 canvas |
| **Ask** | Its own small form, one row at a time | The MEBN 2.0 panel *Ask a question*; many rows at once |
| **Learner** | Two parents, or three if the user chooses; paths of two steps; up to three groups for a number | Paths of three steps, and three parents from the start if they hold up (#2585); previous time step (#2584) |
| **Layout** | A, steps | B, one window, if people ask for it |

## Where the planned functions go

Checked by the Learning team's reviewer on 24 December 2026, who didn't draw this page, against every open issue and the releases up to 0.10.0. The six steps can hold all of them. Each later release gets its own pictures and its own independent review before anybody builds it.

| Release | Function | Where it goes |
|---|---|---|
| **0.3.0** | More than 19 known rows on one link (#3230) | No control. The note in *Data* counts only rows whose values aren't known. A known row still counts when something else in the answer needs it |
| **0.4.0** | Learn a column that is part of a link (#3315, Rommel: "Add it") | [Columns](#2-columns) lists it, unticked, with the table that the link points at. If two tables have the same values, a tick moves from one to the other. The note of #3313 sends the user there, and no copy is needed. When the user changes such a value on *Ask*, a note says *Changing hour doesn't change which rows are linked, so the other values stay the same.* |
| **0.4.0** | The most common value ([#3684](https://github.com/UnBBayes/unbbayes/issues/3684)) | The sentence, sign and table of [an arc over many rows](#an-arc-over-many-rows), and a box in **Learning settings…** |
| **0.5.0** | Counts, and links with many rows ([#4048](https://github.com/UnBBayes/unbbayes/issues/4048)) | The same places. The note in *Data* on too many rows goes away where it no longer holds |
| **0.5.0** | Numeric columns ([#3398](https://github.com/UnBBayes/unbbayes/issues/3398), [#3400](https://github.com/UnBBayes/unbbayes/issues/3400)) | *Columns* says that the column becomes a number and shows the learner's groups, which stay as they are, with the first and the last one open. A column with *missing* as a value of its own stays a category. *Review*: the same groups with their limits, and no average, because the outer ones have no end. *Ask* takes a typed number, and says *87 is more than any value in the data (31 to 84)* when it lies beyond the data, and still answers. A short addition to this page comes first |
| **0.5.0** | The new usual prior, CELL1 ([#3399](https://github.com/UnBBayes/unbbayes/issues/3399), decided in #2002) | *Learn*, in **Learning settings…**: **Prior**, with *CELL1 (usual)* and *The one before 0.5.0*. *Recent* and the report name the prior of a run. Repeating a run made with an older version says that the usual prior has changed and how to get the old one |
| **0.6.0** | Inside the MEBN 2.0 editor ([#3402](https://github.com/UnBBayes/unbbayes/issues/3402) to [#3405](https://github.com/UnBBayes/unbbayes/issues/3405)) | The six steps open as a tab of that window, and can start from the model that is open there. Support, ✓ and ? and cases stand on its canvas and in its details, read from the run. The result opens as a new model. *Check the learner* draws its differences on the canvas, with a list beside it; one difference at a time can be taken over into the open model, with *Undo*. One question goes to both models, with the answers side by side. It gets a page of its own first (#3402) |
| **0.7.0** | An ontology as input; PR-OWL 2 as output; proposed axioms | *Start* and *Data* take an ontology file, with a list of what was entailed and what contradicts it. **Save as…** gets the format. Proposed axioms are a list in *Review*; each one needs the user's own **Add** |
| **0.8.0** | Statements as a prior, with learned trust | *Review* shows two numbers, never one: *Support in your data: 0.62* and *With your statements: 0.91*. An arc that only statements hold gets a mark of its own. *Quality* says how far the statements were trusted |
| **0.9.0** | Statements from a person or a language model; questions in order of value | A step *What you know* between *Columns* and *Learn*. The questions come one at a time there. Before names or descriptions go to an online model, the card of the [Assistant](https://github.com/UnBBayes/unbbayes/pull/3381) shows them and asks |
| **0.10.0** | Learning as actions, for AI tools and the web | Each step is an action with a preview and *Undo*. The web shows a run, read-only |
| None yet | A column that depends on its previous step (#2584) | *Review*: an arc from a column to itself, with *previous TimeStep* in its sentence. *Columns*: the rule about the order gets this one exception, in words |
| None yet | A fixed table limit (#3180) | No control. *Details* in *Learn* and *too large to answer* name the limit |
| None yet | A row whose subclass isn't known (#2077) | *Check the learner*, Ask: *The type of this row isn't known, so the usual probabilities were used.* It can be said before #2077 is built |
| None yet | An empty key that means something (#2810) | A third choice in the table of problems: *No row there, and that means something* |
| None yet | A narrower window (#3317) | Every page works from 1000 px wide without a horizontal scroll bar. Below 1100 px the steps on the left show only their numbers, with their names in tooltips |

## What the pipeline must do

A new command does the own-data run (#2852; called `learn-data` in the pictures). `check-data` comes before it: it lists the problems of the
*Data* page and applies the choices (#3009). The own-data run reuses the learner's functions and
leaves `h5.py` and its published results alone. It takes `--max-parents` (2 or 3), as `learn` does today. Changes 3, 5 and 6 come from running the tool for these pictures.

| # | Change | Why |
|---|---|---|
| 1 | **Progress events,** one JSON object a line on standard error, each with `"v": 1`. The last one is `done`, `failed` (with the step and exit code) or `cancelled`. They are also saved as `events.jsonl` in the run folder | The Learn page, and reopening a run that failed. Any other line goes to Details. A run with no last event is shown as failed |
| 2 | **Keys:** list every empty or unmatched key instead of dropping the relation or stopping at the first; accept the user's choice; accept keys of several columns | Today 3 empty keys in 400 rows drop the whole relation |
| 3 | **Real state names** in the exported MTheory and in answers. The exporter writes a legal, unique name for one that a table script can't hold (spaces, accents, a leading digit, a reserved word, two values that become the same name, a value already called *other* or *missing* beside the learner's own state). The original value stays in `mapping.json`, and the window shows that one. No value reaches a script unescaped | Today *Tracked* is written `Object__ObjectType_s1`, so the user can't recognise their own data in the editor |
| 4 | **Held-out report:** per column, given all other known values, against the frequencies; the same from its parents alone, under another name, compared with the frequencies and with the one-row method; each arc's own gain, with the column learned again from its other arcs only; all with ranges adjusted for the number of columns, their level, rows and days or groups; later rows when there is a date; hits in the top 10%; how many of 20 random halves found each arc; the reversed order. No *Better* or *Worse* below 30 days or groups. With a date in any table: learning and test periods, and how often the test rows were used, by the data's fingerprint and the test period. Ranges resample days or groups, and are left out below 10. A test: a second parent that is a copy of the first gets no ✓. Learned, scored and exported with `VALUE` and `ANY` only | The Quality page. The window computes no measure itself |
| 5 | **A missing Java is reported as such, however it is missing:** the reason `java-not-found` and exit code 2 | Without Java on the `PATH`, the message is right today, with exit code 2. When `--java` names a file that isn't there, it is *cannot write the run folder*, with exit code 3, a disk problem's. The window will pass `--java`, so its users would get the wrong one |
| 6 | **A question carries the row's links and only the rows near it,** on both paths. Near means connected to it by the learned arcs, directly or through other rows. If a limit cuts that set, it leaves out only rows that no remaining row reads as a parent, and the answer is marked *approximate* with the number of rows left out. If that isn't enough, there is an error and no answer. **Every answer comes from a calculation that is checked in logarithms:** the one `query` gets in #2915, or MEBN's own once #2926 is fixed. If the check can't run, there is an error and no answer | With 400 objects, 3 of the 5 questions of the check failed: a table of 2.7 billion cells. With the links and the near rows, the same questions took about 1.6 s. With many findings that contradict each other, MEBN 1.23.0 can answer 0 and 1 where 0.004 and 0.996 is right, with no error (#2926), and the check's questions go through `compare`, which doesn't notice |
| 7 | **`report.json` gains** `summary` (the two averages) and the names of the arcs that can't be learned. Existing fields don't change | Compare and Review |
| 8 | **Exclude an arc, and choose between equal paths,** as options that learn one column again | Review |
| 9 | **The time and memory for 2 and for 3 parents, before learning,** for the whole command, as an event and in `report.json`, corrected as columns finish. Past a limit, the command stops before it learns, with a reason that says what is needed; an option gives the answer in advance (#3030) | With 3 parents and many columns, a run can take over an hour, and nothing says so today |

```json
{"v": 1, "event": "step", "step": "learn", "state": "done", "seconds": 0.01, "detail": {"arcs": 6}}
{"v": 1, "event": "step", "step": "test", "state": "running", "detail": {"round": 3, "of": 5}}
{"v": 1, "event": "run", "state": "failed", "step": "export", "exit": 2, "reason": "java-not-found"}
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
bundles. The terms to keep the same everywhere (evidence, arc, ask and beliefs are the same words as in the other new designs, [#1768](https://github.com/UnBBayes/unbbayes/issues/1768)):

| English | Português | Not |
|---|---|---|
| Learn from your own data | Aprender dos seus dados | Train, import |
| Check the learner | Testar o aprendiz | End-to-end, benchmark |
| Support in your data | Apoio nos seus dados | Probability that the arc is true, confidence, cause |
| Overall frequencies | Frequências gerais | Base rate, prior, marginal |
| Hidden rows, rows it has not seen | Linhas escondidas, linhas que ele não viu | Held-out set, test fold |
| Helps, beyond the column's other arcs · Not clear that it adds anything | Ajuda, além dos outros arcos da coluna · Não está claro se acrescenta algo | Significant, redundant |
| Another column could sometimes take this arc's place | Às vezes, outra coluna poderia ocupar o lugar deste arco | Redundant, replaceable |
| The arcs from A and B to C say much the same thing: together they help, and either one may be enough. | Os arcos de A e B para C dizem quase a mesma coisa: juntos eles ajudam, e um só pode bastar. | Redundant, collinear |
| The arcs from A, B and C to D say much the same thing: together they help, and fewer of them may be enough. | Os arcos de A, B e C para D dizem quase a mesma coisa: juntos eles ajudam, e menos arcos podem bastar. | Redundant, collinear |
| The arcs from A and B to C help together, but it isn't clear how much each one adds. | Os arcos de A e B para C ajudam juntos, mas não está claro quanto cada um acrescenta. | Weak, not significant |
| Most parents: 3 can predict better, but makes bigger tables | Máximo de pais: 3 pode prever melhor, mas cria tabelas maiores | Max fan-in, complexity |
| Takes at least 4 minutes · less than a minute · Working out the time… · Time not known · About 6 minutes left | Leva pelo menos 4 minutos · menos de um minuto · Calculando o tempo… · Tempo desconhecido · Faltam cerca de 6 minutos | ETA, estimated |
| This will take at least 1 hour 20 minutes · Learn with 3 · Use 2 parents · Learn anyway · Learning fewer columns takes less time. | Isto vai levar pelo menos 1 hora e 20 minutos · Aprender com 3 · Usar 2 pais · Aprender mesmo assim · Aprender menos colunas leva menos tempo. | Limit exceeded, budget |
| This needs about 12 GB of memory. This computer has 16 GB. Other programs may become slow, or learning may stop. | Isto precisa de cerca de 12 GB de memória. Este computador tem 16 GB. Outros programas podem ficar lentos, ou o aprendizado pode parar. | Out of memory, heap |
| Found in 14 of 20 random halves of your regions | Achado em 14 de 20 metades sorteadas das regiões | Stable, 5 of 5 rounds, bootstrap |
| Calculated exactly from the learned model | Calculada exatamente a partir do modelo aprendido | Exact answer |
| Leaves out 12 linked rows, because the question got too large. The answer can differ. | Deixa de fora 12 linhas ligadas, porque a pergunta ficou grande demais. A resposta pode ser outra. | Approximate, pruned, truncated |
| Whether at least one Reading linked to this Machine has a Temperature over 71.6 · at least one · none | Se ao menos uma linha de Reading ligada a esta Machine tem Temperature acima de 71,6 · ao menos uma · nenhuma | ANY, exists |
| Whether at least one other Reading of the same Machine has a Temperature over 71.6 · When a Temperature over 71.6 is in: at least one | Se ao menos uma outra linha de Reading da mesma Machine tem Temperature acima de 71,6 · Quando Temperature acima de 71,6 está em: ao menos uma | ANY, exists |
| up to 62.33 · 62.33 to 71.6 · over 71.6 | até 62,33 · 62,33 a 71,6 · acima de 71,6 | Bin, interval |
| No row of Reading has Machine m3 and Day d9 · This row was left out in Data | Nenhuma linha de Reading tem Machine m3 e Day d9 · Esta linha foi deixada de fora em Dados | Key error, not found |
| Support and cases stay with this run | O apoio e os casos ficam nesta execução | Metadata |
| Learn · Test, once | Aprender · Testar, uma vez | Train, validation, test set |
| Later months · Random days | Meses seguintes · Dias sorteados | Out-of-time, cross-validation |
| Test, used 2 times on this computer | Teste, usado 2 vezes neste computador | Leakage, contaminated |
| Too few separate days for a firm answer | Poucos dias diferentes para uma resposta firme | Insufficient sample |
| We assume these values were known from the start | Supomos que estes valores já eram conhecidos desde o início | Static, time-invariant |
| To test one value, the model may read the other rows of the same months | Para testar um valor, o modelo pode ler as outras linhas dos mesmos meses | Transductive, leakage |
| The arcs it found didn't help on hidden rows | Os arcos que ele achou não ajudaram nas linhas escondidas | Spurious arcs |
| Better · Not clear · Worse · No better | Melhor · Incerto · Pior · Não é melhor | Supported, significant |
| Don't rely on this model to predict … | Não confie neste modelo para prever … | Low quality |
| For Speed, the test doesn't show that it does better than the column's overall frequencies. | Para Speed, o teste não mostra que ele se sai melhor do que as frequências gerais da coluna. | Not significant |
| For Speed and Delay, the test doesn't show that it does better than their overall frequencies. | Para Speed e Delay, o teste não mostra que ele se sai melhor do que as frequências gerais delas. | Not significant |
| mebn-learning can be updated · Update to 0.3.0 · Go on with 0.2.0 | O mebn-learning pode ser atualizado · Atualizar para o 0.3.0 · Continuar com o 0.2.0 | Upgrade, outdated |
| The columns … are used to find the row in Weather, so they aren't learned themselves. | As colunas … servem para encontrar a linha em Weather, por isso elas não são aprendidas. | Foreign key |
| Ask, question | Perguntar, pergunta | Query, run |
| Cases | Casos | Support, n |
| SFO, learned as “other” · SFO counts as “other” here, together with DEN, JFK and SEA · “other” is DEN, JFK, SEA and SFO | SFO, aprendido como “outros” · Aqui, SFO conta como “outros”, junto com DEN, JFK e SEA · “outros” são DEN, JFK, SEA e SFO | Rare, unknown, misc |
| This answer couldn't be checked, so it isn't shown | Não foi possível conferir esta resposta, por isso ela não aparece | Numerical underflow |
| Recovered · Missed · Added · Other path | Recuperado · Perdido · Adicionado · Outro caminho | In both, false negative |

Portuguese pictures: [Start](../assets/design/mebn-learning-0.3/light-pt/01-start.png),
[the time before a run](../assets/design/mebn-learning-0.3/light-pt/21-time.png),
[an arc over many rows](../assets/design/mebn-learning-0.3/light-pt/22-many-rows.png),
[numbers in Ask](../assets/design/mebn-learning-0.3/light-pt/25-ask-number.png),
[Quality](../assets/design/mebn-learning-0.3/light-pt/08-quality.png) and
[Quality with dates](../assets/design/mebn-learning-0.3/light-pt/18-quality-dates.png), and the same in `dark-pt/`.

## Keyboard and accessibility

- **Ctrl/⌘+1 to 6** opens a step that is available. **Ctrl/⌘+Enter** presses the main button. **Esc** never cancels a run.
- **Focus order:** header, steps, page, buttons at the bottom.
- **The picture has a list form** for screen readers and the keyboard: *TerrainType to GISReport, support 1.00, helps on
  hidden rows*. Arrow keys move between arcs; Enter selects.
- **Steps** read *Step 4, Quality, done*. A row in Quality reads *GISReport, better, gain 0.62, from 0.49 to 0.75*.
- **Nothing depends on colour alone:** arcs have a mark and a line style, results have a word, and warnings have an icon.
- **Contrast:** text uses `text()` and `mutedText()`. Lines, rings and bars use `arc()`, `mutedText()` or `accent()`, which
  pass 3:1. **What a user must find to use a control** has an outline of at least 3:1 too: fields, lists, check boxes and radio buttons (3.6:1 in light, 3.5:1 in dark; the theme gives
  1.4:1 and less today). `nodeBorder()` doesn't pass (1.4:1 in light, 1.6:1 in dark), so it only outlines cards that are recognisable without it.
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

- **First values, agreed with the Research lead and not measured limits:** 20 rows for a test, and 20 percentage points on any
  state as a large difference in *Who is left out*. The shares are always shown, so the user can judge.
- **30 days or groups for a firm label** comes from the Research lead's check on the 2013 flights: with no real gain, a 95% range over 10 days was wrongly called *Worse* 10.6% of
  the time, and 6.0% over 30. It is one dataset, so read it as a guide.
- **Large models crowd the picture.** Above 30 columns, Review opens on a list of arcs, weakest first, and the picture
  is one click away.
- **Removing arcs until the score improves** fits the model to the test. From the first removal on,
  Quality says that the score is no longer an independent test.
- **Three parents** did better on one kind of data, so 2 stays the start value until other datasets, small ones above all, have been checked
  ([#2585](https://github.com/UnBBayes/unbbayes/issues/2585)).
- **Tuning is on hold.** The rule drawn earlier, dropping an arc that didn't help on the tuning months, isn't the one to build: it predicted lateness worse than
  today's settings in both years the Research lead tried.

## Plan

The PM splits these rows into issues when this page merges; the [draft split](https://github.com/UnBBayes/unbbayes/issues/2852) has 16, and it wins where the two differ. Rows 1 to 3 are the pipeline (Python and its Java exporter) and can start first; 4 to 9 need only Core 4.x.

| # | Builds | Done when |
|---|---|---|
| 1 | Pipeline changes 1, 5 and 7 | A test reads the events of a good, a failed and a cancelled run; without Java on the `PATH`, and with a `--java` that names no file, the reason is `java-not-found` and the exit code 2 |
| 2 | Pipeline changes 2 and 3 | A copy of the example with 12 empty and 3 unmatched keys gives the counts in `04`; the exported MTheory has a state called *Tracked*; a test has one of each name a script can't hold. That copy is `Report-problems.csv` in [the example's folder](#the-pictures) |
| 3 | Pipeline changes 4, 6, 8 and 9, as the own-data command | On the tables and splits in `python/mebn-learning/docs/evidence/design-0.3.0-pictures`, the command gives the numbers in its `results`, which are those in `08` to `12`, `18` and `19`; five questions at 400 objects all answer; on a small table, the answer with the near rows equals the answer with all rows; on both paths, with 400 findings for each of two states, in blocks and alternating, the answer equals the closed form, for a node of two states and one of three. In this order: 6, then 4, then 8. Change 9 (#3030) can come at any time after change 1 |
| 4 | The window: start page, both step rails, Recent, program missing | `01`, `02`; a unit test for each state of a step |
| 5 | Data, Edit keys, and Columns | `03`, `04`, `05`, `17`, `21`, `24`; order changed by keyboard alone; a column with 9 different values names the 5 it keeps and counts the rows in *other* |
| 6 | Learn, for both paths | A fake program drives done, running, failed and cancelled; `06`, `07` |
| 7 | Quality, with its export | `08`, `09`, `18`, `19` |
| 8 | Review and Ask | `10`, `11`, `12`, `22`, `23`, `25`; an arc over many rows says so in the panel, the table and the list; a row is found by a key of two columns; a test fails if an arc crosses a group's title; a merged value shows as *learned as “other”*, and the answer names the values in *other* |
| 9 | Check the learner: set up, learn, review, ask, compare | `13` to `16`; nothing 0.2.0 checks is lost (Windows paths, a folder that isn't empty, exit codes) |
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
- **The tables, the splits, the scripts and their output are in the repository,** in [`python/mebn-learning/docs/evidence/design-0.3.0-pictures`](https://github.com/UnBBayes/unbbayes/tree/main/python/mebn-learning/docs/evidence/design-0.3.0-pictures).
  The tables are made up: they are drawn from UnBBayes' own example.
  Its README has each file's SHA-256 and the commands that give the numbers again.
- **The tables with dates** (`18`) are the first 360 objects and reports of that set, with a date I added: two reports a day, on 30 days a month. **The change in
  May is made up:** the image report's codes *Tracked* and *Wheeled* are swapped from then on. The data, the change and the split were written down before the run, and it was run once.
- **The gains** in `08` and `09` hide whole regions with their objects and reports, in five rounds. In `18`, the random days are also in five rounds.
- **The tables where nothing can be predicted** (`19`) are the first 120 objects and reports, with every column shuffled.
- **The factory tables** (`22` to `25`) are made up: 400 machines, 2,210 readings and 783 alarms. `factory.py` in the same folder draws them. `mebn-learning` learned the arcs, supports and tables. The same script gave the gains, the 20 halves and the answer in `25`, because no command gives them yet; the answer wasn't run through `ask`.
- **Problems on purpose:** the tables in `04` are a copy with 15 keys and 25 values spoiled by hand.
- **Illustrative:** the times in `21`, the failed run, the moment shown in Learn, the text in Details, and the times in Recent.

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
