# Learn an MTheory from your own data in the UnBBayes window

<!-- #3025. Pictures and numbers: tools/docs-screenshots/MebnLearningOwnData.java, which presses the window's own buttons on python/mebn-learning/examples/flights.
     python/mebn-learning/tests/test_tutorial_own_data.py compares this page's numbers, and the Portuguese one's, with a run of the program.
     Part 7, and the picture of the settings: tools/docs-screenshots/MebnLearningMostCommon.java, on python/mebn-learning/examples/towns. -->

You have tables that point at each other, such as flights, the planes that flew them and the weather when they left. This
tutorial learns an **MTheory** from such tables: a probabilistic model of all of them together, which UnBBayes can open
and answer questions with. You don't need a model to start from, and you don't need to know MEBN.

*Em português: [Aprender uma MTheory dos seus dados na janela do UnBBayes](../pt/mebn-learning-seus-dados-na-janela.md).*

The question we'll work towards: **will a flight arrive 15 minutes late or more?**

You can do the same with commands: [Learn an MTheory from your own data, without a window](mebn-learning-own-data.md). Both give the
same model and the same numbers.

Did **Help** bring you here from *Check the learner*? That part has a page of its own: [Check the learner on a model you know](mebn-learning-gui.md).

## What you need

1. **UnBBayes** 4.53.0 or later (but not 5.0), with the MEBN plug-in [1.26.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.26.0) or later ([Install](../get-started/install.md)). If `plugins`
   has an older one, such as `unbbayes.prs.mebn-1.25.0`, unzip the new one there and delete the older folder.
2. **The MEBN Learning plug-in.** Download `unbbayes.learning.mebn-0.5.0-dist.zip` from [its release](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-learning-v0.5.0).
   Unzip it into the `plugins` folder of your UnBBayes folder, and start UnBBayes. If it already has a folder `unbbayes.learning.mebn-…` of an older version, delete it first.
3. **[uv](https://docs.astral.sh/uv/getting-started/installation/),** a free installer for Python programs. The learning runs in a small separate
   program, which UnBBayes installs with it.
4. **The example's tables.** Make a folder named `flights` and save these three files in it:
   [flights.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/flights/flights.csv),
   [planes.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/flights/planes.csv) and
   [weather.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/flights/weather.csv).
   If your browser shows the text instead of saving it, use *Save page as*, and keep the name.

The tables are real: flights that left New York's three airports in 2013.

| File | One row is | Columns we'll use |
|---|---|---|
| `flights.csv` | a flight | its airline, destination, distance and hour, and whether it was `late` |
| `planes.csv` | a plane | its year, maker, model, seats and engines |
| `weather.csv` | one hour at one airport | temperature, humidity, wind, rain, pressure and visibility |

??? info "Where the tables come from"
    They are part of the R package [nycflights13](https://cran.r-project.org/package=nycflights13) 1.0.2 (licence CC0): one
    flight in 50, with the planes and the hours of weather that those flights name. We added two columns to the flights: `id`,
    a number for each flight, and `late`, which is `yes` when it arrived 15 minutes late or more. Nothing was repaired, so
    the tables have the gaps that real data has.

**For your own tables,** make a folder with one CSV file for each kind of thing, or use one SQLite file. The
[page with the commands](mebn-learning-own-data.md#1-the-tables) says how the files should look.

## Open the window

Choose **Tools > MEBN Learning...**.

![The start page: Learn from your own data, and Check the learner](../assets/tutorials/mebn-learning-own-data/light/01-start.png#only-light)
![The start page: Learn from your own data, and Check the learner](../assets/tutorials/mebn-learning-own-data/dark/01-start.png#only-dark)

The first time, a card says that the learning program is missing. Click **Install** and wait until the card goes away.
If you have an older program, such as 0.3.1, the card says *mebn-learning can be updated*, and the button is **Update to 0.5.0**.

**Do you only want to look around?** Click **Try example tables**. It copies a small set of tables to the folder `.unbbayes/mebn-learning-examples/vehicles` in
your home folder, and opens them: 400 objects, with the regions they are in and the reports about them. A program made them up from the *Vehicle
Identification* model. They aren't the flights of this tutorial, so your numbers will differ from the ones below.

Then click **Choose a folder of tables…** and choose your `flights` folder. Six steps appear on the left. We'll go through them in order.

## 1. Data: check the tables

### What names a row, and what points where

The files don't say which column names a row (the **key** of a table), or which columns point at another table (its **links**). UnBBayes
proposes both, and asks you about one table at a time. A wrong key or link gives a wrong model, so look before you agree.

For **flights**, the key is `id`. Scroll down to see the links:

![The links of flights: tailnum to planes, and origin with time_hour to weather](../assets/tutorials/mebn-learning-own-data/light/02-links.png#only-light)
![The links of flights: tailnum to planes, and origin with time_hour to weather](../assets/tutorials/mebn-learning-own-data/dark/02-links.png#only-dark)

- a flight finds its plane by the tail number, `tailnum`;
- a flight finds its weather by **two** columns together, the airport and the time: `origin + time_hour`.

Both are right, so click **Use this key**. The key and the links are now confirmed. Do the same for **planes** (key `tailnum`) and **weather**
(key `origin` and `time_hour`).

If a proposed link were wrong, you would click **Remove** beside it first.

### What doesn't fit

![The Data page: rows without a plane, and who is left out](../assets/tutorials/mebn-learning-own-data/light/03-data.png#only-light)
![The Data page: rows without a plane, and who is left out](../assets/tutorials/mebn-learning-own-data/dark/03-data.png#only-dark)

Real tables have gaps, and each card is about one of them. The usual choice is already picked, and we keep them all. An empty value, for
instance, becomes a value of its own, *missing*.

Do read the card on the right, **Who is left out of flights**. A flight is left out when its plane isn't in `planes.csv` or its weather isn't in
`weather.csv`. That costs us 1,061 of the 6,736 flights: 1,034 have no plane, and the other 27 have no weather. They aren't just any flights: 91% of them have the airline *other*, which stands for the smaller airlines of our tables. Most are
flights of Envoy (`MQ`) and American (`AA`). So **this model can't say much about Envoy**. We accept that here and remember it.

Click **Continue to Columns**.

## 2. Columns: choose what to learn

**First choose the dates.** Under **Dates to use**, choose `flights.time_hour`. The model will then learn from the earlier months and be tested on
the **later** ones, as in real use. Two tables have dates, and for our question the flight's own date counts.

**Then untick what the model shouldn't use.** This is the most important decision of all, and only you can make it. Untick **Learn** for
these 16 columns:

| Table | Untick | Why |
|---|---|---|
| flights | `dep_time`, `dep_delay`, `arr_time`, `arr_delay`, `air_time` | **They give the answer away.** They are known only once the plane has left or landed |
| flights | `sched_dep_time`, `minute`, `sched_arr_time`, `flight` | They say the same as another column (we keep `hour`), or only number something |
| flights | `month`, `day` | Parts of the date. The model can't have learned anything about a month it has never seen |
| weather | `month`, `day`, `hour` | The same |
| weather | `wind_gust` | Mostly empty: 4,720 of 6,178 rows |
| planes | `speed` | Almost empty |

With the first five, the model would look excellent and be useless, because you want the answer before the plane leaves.

![The Columns page, with the dates chosen and 20 columns to learn](../assets/tutorials/mebn-learning-own-data/light/04-columns.png#only-light)
![The Columns page, with the dates chosen and 20 columns to learn](../assets/tutorials/mebn-learning-own-data/dark/04-columns.png#only-dark)

At the bottom it now says *20 columns to learn, from 3 tables*. If your number differs, compare your ticks with the table above.

- **The order counts:** a column can only depend on those above it. `late` is last, so it can depend on everything else. That's what we want.
  In your own tables, drag a row to move it.
- **The model works with a few values for each column,** not with every number. The line under each column says which. A number is cut into up to three
  groups, and a category with many values keeps the five most frequent. The rest become *other*.
- **A column of a key starts unticked.** Scroll to the first rows of `weather`. Under `origin`, the airport, it says *Part of the key. flights.origin points here.*
  A tick there would also let the flights depend on the airport. We leave it unticked here, so that your numbers match this page.

### A column of numbers

*New in version 0.5.0. The MEBN editor needs the MEBN plug-in 1.26.0 or later for it.*

Click the row `seats`. It is a number of seats, from 2 to 400:

![Columns: the seats, in three groups, and the note that the model can be given any number](../assets/tutorials/mebn-learning-own-data/light/11-number.png#only-light)
![Columns: the seats, in three groups, and the note that the model can be given any number](../assets/tutorials/mebn-learning-own-data/dark/11-number.png#only-dark)

- **Which columns become numbers:** those of kind *Number* that have no empty cell. A column with few different numbers, such as `engines`, is a *Category*. A number with empty cells, such as `year`, keeps only its groups, because no number stands for *missing*.
- **The groups:** up to three, cut so that each has about a third of the rows: up to 140, 140 to 179 and over 179.
- **In the saved model, such a column is a numeric node.** `planes__seats` takes the number itself, such as 149. A second node, `planes__seats_group`, holds its group, and the rest of the model reads that one. If you know only the group, enter it there.
- **The answers are those of the groups.** 149 and 170 give the same answer, because the learner looked only at groups. So the model gives no average number of seats, and a number beyond everything in your tables counts as the first or the last group.

Click **Learn**.

## 3. Learn: wait a little

The page shows what the program is doing. On a recent laptop it takes about a minute. It does two different things:

1. **It tests.** It learns from January to August only, and predicts the flights of September to December.
2. **It learns again from the whole year,** and saves that model. The test's scores are the best guess of how well it will do.

Everything is saved in a new folder next to your tables, here `flights-learned`. Your own files are never changed. At the end, the next page opens by itself.

## 4. Quality: read how good it is

Read this page **before** you look at the model: a model can look sensible and still predict badly.

![The Quality page: 4 of 5 columns better, and late not clear](../assets/tutorials/mebn-learning-own-data/light/06-quality.png#only-light)
![The Quality page: 4 of 5 columns better, and late not clear](../assets/tutorials/mebn-learning-own-data/dark/06-quality.png#only-dark)

The title says that it predicts 4 of 5 columns better than their overall frequencies. That sounds good. But our question is about one column, `late`, and the card in the warning
colour is the one that matters: **Don't rely on this model to predict late.**

| Column | Later months | Gain (99% range) |
|---|---|---|
| carrier | Better | 1.12 (1.07 to 1.16) |
| distance | Better | 0.41 (0.38 to 0.45) |
| dest | Better | 0.40 (0.35 to 0.46) |
| hour | Better | 0.06 (0.03 to 0.09) |
| late | Not clear | 0.00 (−0.01 to 0.02) |

- **The gain** says how much better the model predicts the column than somebody who only knows how often each value occurs. Zero is no better.
- **The range** in brackets says how sure that is. For `late` it goes from below zero to above it, so the model may help a little or not at
  all. That's why it says *Not clear*.
- **Better isn't the same as useful.** The model is good at the airline (`carrier`), because it knows the plane's maker and model. But you
  always know a flight's airline, so nobody needs that prediction.

What if you wanted to pick out the late flights? Scroll down to **Would it help you pick?** and choose `late` and `yes`:

![Would it help you pick: of the 188 rows it ranked highest, 56 had yes](../assets/tutorials/mebn-learning-own-data/light/06-quality-pick.png#only-light)
![Would it help you pick: of the 188 rows it ranked highest, 56 had yes](../assets/tutorials/mebn-learning-own-data/dark/06-quality-pick.png#only-dark)

Of the 188 flights that the model thinks most likely to be late, 56 were. If you had picked 188 at random, about 42 would have been.

**So the answer to our question is: not from these columns.** That is a real result, and a common one. Without the test on later months you
wouldn't know it.

The card **Not tested on later months** asks something too: will you know the weather when you use the model? We used what was measured at the hour
of departure. The day before, you would only have a forecast.

Click **Review the model**.

## 5. Review: look at what it found

The model has 33 **arcs**. An arc says that one column helps to predict another, and never that it is the cause. With this many, the page opens as a list. **Picture** draws
them:

![The learned model as a picture, with the arc from model to carrier selected](../assets/tutorials/mebn-learning-own-data/light/07-review-picture.png#only-light)
![The learned model as a picture, with the arc from model to carrier selected](../assets/tutorials/mebn-learning-own-data/dark/07-review-picture.png#only-dark)

Select an arc to see what supports it. Three to look at:

| Arc | On hidden rows | Found again | What it means |
|---|---|---|---|
| model → carrier | ✓ Helps | 20 of 20 | Without it, the flights of the later months are predicted worse. A plane's model says a lot about its airline |
| hour → late | ? Not clear | 19 of 20 | The test can't tell whether it helps |
| precip → late | ? Not tested | 7 of 20 | Only the model of the whole year has it, not the one that was tested |

**Found again** says in how many of 20 random halves of the data the same arc came up. An arc that is found in 7 of 20 could be chance.

![The arc from hour to late: high support, but not clear that it helps](../assets/tutorials/mebn-learning-own-data/light/07-review-not-clear.png#only-light)
![The arc from hour to late: high support, but not clear that it helps](../assets/tutorials/mebn-learning-own-data/dark/07-review-not-clear.png#only-dark)

The table on the right shows what the model learned. When there was no rain, 13% of the flights up to 10 o'clock were late, and 33% of those after 16 o'clock. That makes
sense, and so does the arc from the rain. But the page says that **high support alone isn't enough**, and it's right: the test didn't confirm it.

Below the arcs it says *The most common value wasn't tried on every link. Show where* Click it to see the reason: a flight has up to 12 other flights of its plane here, too many for a
table with a place for each. [Part 7](#7-when-most-of-the-rows-matter) shows what this value is for.

![Review: the link on which the most common value wasn't tried, and why](../assets/tutorials/mebn-learning-own-data/light/07-review-not-tried.png#only-light)
![Review: the link on which the most common value wasn't tried, and why](../assets/tutorials/mebn-learning-own-data/dark/07-review-not-tried.png#only-dark)

**Save as…** writes the model to a `.ubf` file, and **Open in the MEBN editor** opens it in UnBBayes' editor. [Part 9](#9-take-your-rows-to-the-mebn-editor) shows how to take your rows along.

??? tip "Remove an arc that makes no sense"
    The test can't tell you whether an arc makes sense. Only you can. *humid → hour* got a ✓, because evenings and mornings differ in humidity. But the
    weather doesn't make the timetable.

    To take such an arc out, select it, click **Remove this arc**, and then **Learn again**. Three things to know:

    - Another arc may take its place, so look at the list again. Here it is *dewp → hour*.
    - You may give up a prediction for a model that makes more sense to you. Here, `hour` is then *Not clear* too. That is your decision.
    - **The test isn't fair any more,** because you had already seen its result. Quality then says *Test, used 2 times on this computer*. If you keep changing until
      the score looks good, you have fitted the model to the test.

    The first run stays as it is. You find both on the start page, under **Recent**.

Click **Ask a question**.

## 6. Ask about one flight

Flight 33401 was due to leave JFK at 18:20 on a day in October, and no rain was recorded at that hour. Choose the column `late`, type `33401` under `id`, press Enter, and
click **Ask**:

![Ask: flight 33401 is late with 33.5%](../assets/tutorials/mebn-learning-own-data/light/08-ask.png#only-light)
![Ask: flight 33401 is late with 33.5%](../assets/tutorials/mebn-learning-own-data/dark/08-ask.png#only-dark)

The model gives it a 33.5% chance of being late. Before it knew anything about the flight, it was 24.8%.

Now ask the same about flight `287351`. It was due to leave JFK at 18:00 on a day in August, and it rained. The chance is now 65.8%.

- **What is known** comes from your tables. Only the hour and the rain count here. The values in grey can't change the answer.
- **Try a "what if":** change a value, or untick it, and click **Ask** again.
- **How far to trust it** says that both flights are among the rows that the model learned from, so this isn't a test.

Both flights were in fact late. A 33.5% chance doesn't mean *on time*: it means one in three. And *Calculated exactly* is about the arithmetic, not about the model. The
card at the top repeats what Quality said about `late`.

**Type any number.** *New in version 0.5.0.* For a column of numbers, you can write a number of your own in **Value**. The model finds its group and answers for it. Here, flight `1` got a temperature of 120:

![Ask: a temperature of 120, more than any the model learned from, counts as over 66.92](../assets/tutorials/mebn-learning-own-data/light/13-ask-number.png#only-light)
![Ask: a temperature of 120, more than any the model learned from, counts as over 66.92](../assets/tutorials/mebn-learning-own-data/dark/13-ask-number.png#only-dark)

The window says that 120 is more than any temperature the model learned from (10.94 to 100.04), and counts it as *over 66.92*. **Use my tables again** takes back what you changed. The answer stays at 86.1% here: the value of `temp` is in grey, so this column can't change this answer.

## 7. When most of the rows matter

*New in version 0.4.0.*

One plane has one maker. But one town has many houses, and then "the paint of its houses" isn't one value. The learner has two ways to look at them: whether **at least one**
house is blue, and what the **most common** paint is. A small example shows the difference. Make a folder named `towns` and save these two files in it:
[town.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/towns/town.csv) and
[house.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/towns/house.csv). They are made up, so we know the rule: in a cold climate, a town has the style
of the paint that most of its houses have. In a hot one, it is white.

1. Click **Start page**, and open the folder `towns` under **Learn from your data**. Two tables need a key. Click **Use this key** for both: `id` is right, and so is the link from `house` to `town`.
2. On **Columns**, drag `paint` to the top. A column can only depend on those above it, and here the paint of the houses comes before the style of the town.
3. Click **Learning settings…**. *Also try the most common value of linked rows* is ticked already. Click **Cancel**, and then **Learn**.

![Learning settings, with the most common value of linked rows ticked](../assets/tutorials/mebn-learning-own-data/light/09-settings.png#only-light)
![Learning settings, with the most common value of linked rows ticked](../assets/tutorials/mebn-learning-own-data/dark/09-settings.png#only-dark)

On **Review**, select the arc from `paint` to `style`:

![Review: the style of a town for each most common paint of its houses](../assets/tutorials/mebn-learning-own-data/light/10-most-common.png#only-light)
![Review: the style of a town for each most common paint of its houses](../assets/tutorials/mebn-learning-own-data/dark/10-most-common.png#only-dark)

- **The sign *most*** says that this arc takes the most common value of many rows. An arc that asks for *at least one* has the sign *≥1*.
- **The table has a row for each most common paint.** In a cold town where most houses are red, the style is red with 94%.
- **The last row is for a town without houses.** This data has none, so the model knows nothing about them: 0 cases, and 33% for each style.
- **If two paints are equally common, the first in the table counts.** On **Ask**, choose `style` and type `t12`: it has three blue houses, three white ones and a red one. The model takes blue, and says *blue, 99.8%*.

**Would *at least one* have done?** Go back to **Columns**, untick the box under **Learning settings…** and learn again. The model now asks whether at least one house is blue. When one is, a cold town is blue with only 69%. On **Quality**, the gain of
`style` falls from 0.83 to 0.44.

Your own tables rarely come with a known rule. So compare on **Quality**, and expect no difference when the most common value doesn't matter, as with our flights.

!!! note "Learned with an earlier version?"
    A new model from the same tables can differ from one that version 0.3 learned, because the learner now has more to choose from. A model that you saved stays as it is. To learn as before, untick
    *Also try the most common value of linked rows*.

!!! note "When you open such a model in the MEBN editor"
    - **It needs the MEBN plug-in 1.25.0 or later.** Version 1.24.0 opens the file, but a question ends with *'if' or '[' expected, but found 'l'*. Update the plug-in then. If you give the file to somebody else, tell them, too: *Review* says it beside **Save as…**, and so does `report.md`.
    - **You can add houses to a town, up to a limit.** With 3 paints, the learner uses the most common value for up to 11 houses in a town. With a few more, UnBBayes may still answer, and rightly. With many
      more, it says at once that the table *would have* too many *cells*, and gives no answer.

## 8. When you have little data: the prior

*New in version 0.5.0.*

With few rows, a table has cells with hardly any cases. The **prior** decides how the learner fills them, and so also which links it accepts. You choose it on **Columns**, under **Learning settings…** ([picture](#7-when-most-of-the-rows-matter)):

- **BDeu1 (usual):** more cautious with few rows. It may miss a link that is really there.
- **CELL1:** often accepts a link with fewer rows. That can find more of the real links when you have little data, but it can also accept a link that isn't there.

**Several rows for each person, customer or patient? Keep BDeu1.** The learner counts every row as separate evidence, although the rows of one person are alike. `CELL1` can then
take something that only tells the people in your table apart for a real influence, such as a favourite colour. For new people, the model can then be wrong.
`BDeu1` makes this mistake less often, but it can make it too, above all when the rows of one person are much alike. So check a link from a column about the person before you rely on it.

**With a lot of data, and rows that aren't grouped by person,** the two often give nearly the same model. If you aren't sure, learn with both and compare on **Quality** how well each predicts the rows it hasn't seen.
If the gains of the two runs are close, keep `BDeu1`. Each gain has a range, but there is none for the difference between two runs.
Use one or the other, and say in your report that you tried both. The second run counts as another use of the test rows.

**With several rows for each person, that comparison only helps if whole people are held out.** Otherwise a person's rows are on both sides, and a model that only knows
the people looks good. Look on **Quality** under *Tested on*, at the line of the column that has several rows for each person, such as the score of a rating. A column of the person itself can have other groups:

| *Tested on* says | Are whole people held out? |
|---|---|
| groups **by Person**, or by a table that only Person points to, such as City | Yes |
| groups by another table, such as Restaurant | No, a person rates several restaurants. The fewest groups that are at least 30 make the test, and here those are the restaurants |
| only the rows of that table, such as *300 rows of Rating*, because the people aren't a table of their own, or there are fewer than 10 of them | No. If they have no table, give them one with a key, link the rows to it, and then look here again |
| days | No. The test is on later rows, also of people it knows. *None: test on random rows* under **Dates to use** tests on groups |

Where the answer is *No*, the comparison can't tell you which one is better for new people. Keep `BDeu1`.

The start page and **Quality** name `CELL1` when a run used it. If you remove an arc from such a run and learn again, the new run uses `CELL1` too. A model that you learned before stays as it is.

## 9. Take your rows to the MEBN editor

*New in version 0.5.0. The editor needs the MEBN plug-in 1.26.0 or later for most tables.*

The model alone knows none of your rows. **Save as…** can write them into a second file, and then you can ask about them in the MEBN editor. We go on with the towns of part 7.

**Did you try *at least one* at the end of part 7?** That model gives another answer. Go back to **Columns**, tick *Also try the most common value of linked rows* again under **Learning settings…**, and click **Learn**.

1. On **Review**, click **Save as…** and tick **Also save the data**. Below the tick you see what the file gets: 907 rows, 160 of `town` and 747 of `house`. Save as `towns.ubf`. The rows are then in `towns.plm`, beside it.

    ![The dialog Save the learned model, with Also save the data ticked: 907 rows](../assets/tutorials/mebn-learning-own-data/light/12-save-data.png#only-light)
    ![The dialog Save the learned model, with Also save the data ticked: 907 rows](../assets/tutorials/mebn-learning-own-data/dark/12-save-data.png#only-dark)

2. In UnBBayes, open `towns.ubf`. In the editor's toolbar, click **Load Knowledge Base** and choose `towns.plm`.
3. Click **Show findings editing pane** and select `town__style`. The list below has the style of every town. Select `town__style(t12 (town))=blue`, and click **Remove selected finding**. Your file stays as it is.
4. Click **Execute Query**. Select `town__style`, click the button that goes on, choose `t12`, and start the question.

The editor says *blue, 99.81%*, the same as **Ask** in part 7. It also shows where the answer comes from: the seven houses of the town, their most common paint, and the climate.

**Why step 3?** The file says that `t12` is blue, so without that step the editor answers *blue, 100%*. It takes what it is told as certain. **Ask** leaves the value out by itself.

!!! warning "These are your rows"
    `towns.plm` is a text file with the keys, the links and the learned values of all your rows. Look through it before you share it. Its first lines say what it has, and `;` marks them as notes.

??? note "The flights are too many"
    With the flights of this tutorial, the tick is off: they have 13,862 rows, and the MEBN editor gets slow with more than about 10,000. A single question can then take minutes. **Ask** works with larger tables too, because it takes only the rows that matter.
    To write the file all the same, use the command [`save-data`](https://github.com/UnBBayes/unbbayes/blob/main/python/mebn-learning/docs/save-data.md) with `--all-rows`.

## What to take with you

1. **Leave out what you wouldn't know in time.** With the departure delay left in, the model would look good at finding late flights, and be useless.
2. **Look at who is left out.** Ours knows almost nothing about Envoy.
3. **Read Quality before Review,** and look for the column that you care about, not at the title.
4. **A weak result is a result.** Better columns, such as the airport or the delay of the plane's flight before, may do more than another try with
   the same ones. For the airport, go back to **Columns**, tick `origin` of `weather` and learn again.

More about each step: [the same tutorial with commands](mebn-learning-own-data.md) explains the files of a run and its report.
