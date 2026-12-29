# Learn from your own tables (`learn-data`)

`mebn-learning learn-data <source> <run>` checks your tables, tests on hidden rows how well each column is predicted, learns
the model and exports it for UnBBayes. New in 0.3.0 ([#3014](https://github.com/UnBBayes/unbbayes/issues/3014)).

```bash
uv run mebn-learning setup-java          # once
uv run mebn-learning learn-data docs/evidence/design-0.3.0-pictures/vehicle-400 my-run
```

```
It predicts 6 of your 7 columns better than their overall frequencies.
wrote my-run (report.md, report.json, learned/learned.ubf)
```

| File in `<run>` | What it is |
|---|---|
| `report.md`, `report.json` | how well the model predicts rows it hasn't seen, and its arcs |
| `learned/learned.ubf` | the model, to open in UnBBayes. `learned/theory.json` is the one that [`ask`](ask.md) reads |
| `check/` | what [`check-data`](own-data.md) writes: the problems, how each column is treated, and the rows left out |
| `scores.json`, `uses.json`, `halves.json`, `reversed.json`, `events.jsonl`, `state.json`, `logs/` | the scores without labels, [how often the test rows were used](#how-often-the-test-rows-were-used), how often each arc was found again, how many are left with the column order reversed, the [progress](events.md), what is [finished](#going-on-after-a-stop) and the export's log |

`check/` has your rows, with their keys and exact numbers: see [before you share a run folder](own-data.md#what-it-writes). Only `report.md`, `report.json` and `learned/` are for others.

| Option | What it is |
|---|---|
| `--choices` | your choices for the problems in your tables: `choices.json` of a `check-data` run, changed ([how](own-data.md#problems-and-choices)). It can also say [how columns are treated and their order](own-data.md#how-columns-are-treated-and-their-order). Without it, the usual choices are used |
| `--continue` | go on with the run that stopped in `<run>` ([below](#going-on-after-a-stop)) |
| `--date` | the column of dates that orders the rows, such as `Flight.day`, to [test on later rows](#when-your-tables-have-dates). Needed only when there are several. `none` tests on random rows |
| `--period`, `--test-periods` | test on whole months, weeks or days (`month`, `week`, `day`), and how many of them, the last ones, are the test |
| `--max-parents` | 2 (the default) or 3. 3 can predict better, but makes bigger tables |
| `--no-most-common` | don't try [the most common value of the related rows](#the-most-common-value) as a parent. By default it is tried |
| `--prior` | [how small counts are treated](#how-the-learner-treats-small-counts): `BDeu1` (the default) or `CELL1` |
| `--seed` | which rows are hidden in each round (default 0). The same seed gives the same report, except for the count of uses |
| `--min-support` | mark table rows learned from fewer cases (default 20) |
| `--limit-minutes`, `--limit-memory`, `--go-ahead` | when to ask before a long run, and the answer in advance ([how](estimate.md#the-limits)) |
| `--jobs` | how many processes learn at once ([how](estimate.md#several-at-once)). Without it, up to 4 when that is worth it. The report is the same with any number |
| `--estimate-only` | say how long the whole run would take with 2 and with 3 parents, and stop. Give no `<run>`: nothing is written, and no Java is needed |
| `--progress json` | also write the progress to standard error |
| `--classpath`, `--java` | as for [`export`](export-mtheory.md) |

The exit code is 0 when it's done, 2 for something you can settle, such as a repeated key or a missing Java, 3 when a file can't
be written, 4 when a step fails and 5 when it would take longer or need more memory than the limit and nobody said to go ahead. `<run>` must be a new or empty folder, or with `--continue` that of a run that stopped.

## The most common value

A row can be linked to several rows: a town has houses. A column of the town, such as its style, can then depend on whether *any* house is red. Since 0.4.0 it can also depend
on the paint that *most* of the houses have:

- **Of several values that are equally common, the first counts,** in the order of the column's values.
- **A town without houses is a case of its own.** A row never counts itself.
- **It is tried only where UnBBayes can hold it.** Its table has (values + 1) × values^rows numbers, where *rows* is the most related rows that any row has, known or not. With more than
  1,048,576 numbers it isn't tried on that link. So a column of 2 values can have up to 18 related rows, one of 3 values 11, 4 values 8, 5 values 7 and 6 values 6. The limit is the same on every computer.
- **On the other links, *any* is still tried,** and the report names each of them with its numbers. In `report.json`, `most_common.too_large` has them, with an entry for each pair of columns.
- **It takes longer,** because there are more parents to try. The estimate counts them.

**A new model of the same tables can differ from one that 0.3.0 or 0.3.1 learned.** With `--no-most-common`, it is the same as before. In the window, untick
*Also try the most common value of linked rows* under **Learning settings…** on *Columns*. A model that you saved before stays as it is, also
when you ask it. On made-up tables, the choice finds a cause that the learner missed before; on the flights of the tutorial it changes nothing
([how that was measured](evidence/most-common-3684/README.md)).

**A model with such a parent needs the MEBN plug-in 1.25.0 or later.** `report.md` says so above the arcs, and `most_common.used` in `report.json` is `true`. Version 1.24.0 opens the file, but a question ends with `'if' or '[' expected, but found 'l'`. If somebody opens the model in
UnBBayes and adds linked rows, the answer stays right while the table fits in memory. With more rows, UnBBayes refuses the question at once and says how large the table would be.

## How the learner treats small counts

With few rows, a table has cells with hardly any cases. The **prior** decides how the learner fills them, and so also which links it accepts. Since 0.5.0 you can choose it with `--prior`:

- **`BDeu1` (usual):** more cautious with few rows. It may miss a link that is really there.
- **`CELL1`:** often accepts a link with fewer rows. That can find more of the real links when you have little data, but it can also accept a link that isn't there.

**Several rows for each person, customer or patient? Keep `BDeu1`.** The learner counts every row as separate evidence, although the rows of one person are alike. `CELL1` can then
take something that only tells the people in your table apart for a real influence, such as a favourite colour. For new people, the model can then be wrong.
`BDeu1` makes this mistake less often, but it can make it too, above all when the rows of one person are much alike. So check a link from a column about the person before you rely on it.

**With a lot of data, and rows that aren't grouped by person,** the two often give nearly the same model. If you aren't sure, learn with both, each in its own folder, and compare how well each predicts the rows it hasn't seen.
If the gains of the two runs are close, keep `BDeu1`. Each gain has a range, but there is none for the difference between two runs.
Use one or the other, and say in your report that you tried both. The second run counts as [another use of the test rows](#how-often-the-test-rows-were-used).

**With several rows for each person, that comparison only helps if whole people are held out.** Otherwise a person's rows are on both sides, and a model that only knows
the people looks good. Look under *Tested on* in `report.md`, at the line of the column that has several rows for each person, such as `Rating.Score`. A column of Person itself can have other groups:

| *Tested on* says | Are whole people held out? |
|---|---|
| groups **by Person**, or by a table that only Person points to, such as City | Yes |
| groups by another table, such as Restaurant | No, a person rates several restaurants. The [fewest groups that are at least 30](#which-rows-are-a-group) make the test, and here those are the restaurants |
| groups by the table with the rows itself, such as Rating, because the people aren't a table of their own, or there are fewer than 10 of them | No. If they have no table, give them one with a key, link the rows to it, and then look here again |
| days | No. The test is on [later rows](#when-your-tables-have-dates), also of people it knows. `--date none` tests on groups |

Where the answer is *No*, the comparison can't tell you which one is better for new people. Keep `BDeu1`.

The prior is used for the saved model, in the test and in the halves. The overall frequencies and the one-row method don't change with it, so you can compare the gains of two runs.
`report.md` names the prior above the arcs, and `prior` in `report.json` has it. A model that you saved before stays as it is. How the two are calculated: [cell-prior.md](cell-prior.md).

## Going on after a stop

A run that failed, was cancelled or was killed can go on in its folder: give the same command again with `--continue`. It keeps the finished steps and starts at the
first one that isn't finished, so after a failed export nothing is learned again. The results are the same as without the stop.

- **It has to be the same run:** the same tables, choices, options and versions. Otherwise it stops with exit code 2 and says what differs, and nothing in the
  folder changes.
- **Java and the Java part may be others,** because that can be the fix. Only the step `export` uses the Java part. If it had finished with the old one, it is done again
  and the run says so; nothing is learned again.
- **The estimate is for what is left,** and the limits are checked again for that.
- The rest is as for [`e2e`](e2e.md#going-on-after-a-stop).

## How it is tested

There is no original model to compare with, so nobody can say which arcs are right. What can be measured is how well the
model predicts rows it hasn't seen.

1. **Your rows are put in groups that belong together,** such as a region with its objects and their reports. Rows of the same
   region are alike, so hiding single rows would make every column look too good.
2. **In each of five rounds, a fifth of the groups is hidden.** Everything is learned from the other rows, including the groups of
   numbers, the frequent values and which columns are kept. Learning reads no hidden cell, through any link. Only the list of a category's
   values is known in advance: a value that only hidden rows have is a possible one from the start.
3. **The hidden rows are predicted,** and compared with the column's overall frequencies in the rows that were learned from.
4. **The model that is saved is learned again from all the rows,** with the same choices. It isn't one of the five that were
   tested. An arc that none of them had is marked *not tested*.

The **gain** is the drop in log-loss: how much more probability the model gives to the values that were there. Confident mistakes
cost most. There are two scores, for two questions:

- **Can it predict this column, given what is known?** This is the main score, with the labels below and the headline. The column is predicted given **everything else that is
  known** about the row and the rows linked to it: its parents, and the columns that depend on it. Nothing points at a region's terrain, but a report about the
  region says a lot about it.
- **What do its parents alone say?** This score is lower for a column that others depend on. It is compared with the **one-row method**, a simpler one that looks at one linked row at
  a time, because that one reads only parents too.

| Label | When |
|---|---|
| *Better*, *Worse* | at least 30 groups, and the range is wholly on one side of zero |
| *Not clear* | anything else. With 10 to 29 groups there is a range, and below 10 there is none |
| *No better* | the model found no arc to or from the column, so it predicts the overall frequencies |
| *Not tested* | all the rows with a known value are in one group, or, with dates, its table has no date in the test. The whole model is untested when no column has 20 such rows |

The range resamples whole groups, and is wider with more columns, so that many columns don't bring many chances of a false alarm.
More than 1,000 groups are first put together at random into 1,000 batches, which are resampled in their place.

**Would it help you pick?** For each value of a column, the report ranks the tested rows by how likely the model says the value is, and counts how many of the top 10% have it. Next to
it is how many a random 10% would have. For numbers, the value is a group of the saved model, such as *over 71.6*, and its limits decide which rows have it. A number that is exactly a limit belongs to the lower group. The rounds cut the numbers
themselves, at slightly different points, so the ranking is a little less sharp. When a round has another number of groups, a group in the middle has no count.
When many rows are equally likely, they share the places in the top 10%. A column that is *No better* has no counts, because its model ranks nothing.

## When your tables have dates

The question is then whether the model predicts *what comes next*. It learns from the earlier months and is tested once on the later ones, and the report's
headline is about those: *On later months, it predicts 4 of 5 columns better than their overall frequencies.*

- **Which date.** A column of dates in any table, written as `2024-01-31`, with or without a time. With several, name one with `--date`: only you know which one orders the
  rows. `check.json` lists them all, with the split that each would give. Name the one that says when the things that you want to predict happened. If you want to predict flights
  and their planes have the date of their registration, `--date planes.registered` would order the *flights* by the age of their plane: the test would no longer be on later
  flights, and nothing would say so.
- **A row without a date takes the date of the row it points to,** directly or through others: an item is from the day of its order. If it points to several, the latest counts.
- **The periods** are whole months, if the first two thirds of them hold at least half of the rows. If not, they are weeks, and then days. The last third is the test. `--period` and
  `--test-periods` change this. It is decided by the dates alone.
- **A column that you treat as a category or leave out** in your [choices](own-data.md#how-columns-are-treated-and-their-order) isn't a column of dates, so it can't order the rows.
- **Learning sees nothing of the test period.** The groups of numbers, the frequent values and the columns that are kept come from the earlier rows, and no link is followed to
  a later row: a flight doesn't read later flights of the same plane. The 20 random halves are halves of the days to learn from.
- **One thing is known in advance: which values a column can have.** A code that first appears in the test period is a possible value from the start, for the model and for the
  overall frequencies alike. Learning doesn't see how often or where it appears. The report names such codes, with their number of rows, because no model can predict them.
- **To test one value, the model may read the other rows of the same months,** because the question is to fill in this value, given the others.
- **Ranges resample whole days,** and *Better* and *Worse* need at least 30 days in the test. Rows of one day are alike. The test is one period, so the range
  doesn't say how much other months would differ.
- **Random days come second.** The report also hides random days of all the months, in five rounds. They have similar days around them that the model has already seen, so they can look
  better than real use. A column that is better on random days and worse on later ones has probably changed.
- **A table with no date that leads to none,** such as the planes, isn't tested on later rows. Its rows are used in every period: *We assume these values were known from the start.*
  The report names its columns. If the table has another column of dates, it says what may be wrong: the model may have learned from later rows of it. The more important
  question is whether you will know its values when you use the model. If not, leave its columns out.
- **An empty date, or one that can't be read,** could be from any period. Such a row, and those that point to it, is neither learned from nor scored in the test, and the report counts them. The
  saved model still learns from it.
- **An early row that points to a later one,** or to one without a readable date, isn't learned from either. If each flight points to the one before, a single empty date early on
  hides all the flights after it. The report counts these rows, and the number of rows that the test learned from is without them.
- **With all the rows from one period,** later data can't be tested. The hidden rows are then picked at random, and the report says so.

Look at the test once, when your choices are made. If you change something because of what it says and test again, the score is no longer independent.

## What supports each arc

The report has two more numbers for each arc of the saved model.

**Its own gain: does this arc help, beyond the column's other arcs?** In each round the column is learned again from its other arcs only, and
both are scored on the same hidden rows. **✓ Helps** needs at least 30 groups and a range wholly above zero. Anything else is **? Not clear**.

- The learner isn't asked to find a replacement for the arc. Another column could sometimes take its place.
- **Two arcs that carry the same information** both get a **?**, because either one is enough. The report says that they *say much the same thing* when the column
  is *Better* from its parents, none of its arcs gets a ✓, and their own gains add up to less than half of the column's gain from its parents.
- **Two weak causes** can both get a **?** too, when there is too little data to see what each one adds. Their own gains add up to more, so the report says that
  they *help together, but it isn't clear how much each one adds*.
- A round whose model didn't have the arc counts as a gain of zero.

**Would the learner find it again?** It runs on **20 random halves** of the groups, and the report counts in how many it found the arc: *14 of 20 random
halves of Region*. No group is drawn twice. The five rounds would overstate this, because any two of them share 75% of their rows.

- **A table that many rows share is halved too.** Sixty flights of one plane say the same thing about that plane sixty times. So for an arc that goes
  through the planes, the learner also runs on halves of the planes, and the lowest count is shown. "Many" is two or more rows for each one, on average.
  Tables of which fewer than 10 rows are used aren't halved: half of 3 countries is one country, and nothing can be learned from that.
- **With several links to the halved table, a half keeps fewer rows,** so an arc is found again less often. A flight from one airport to another stays only when both are in the half,
  which leaves about a quarter of the flights. The report says so: *13 of 20 random halves of Airport, each with about 25% of the rows*. Counts with different shares can't be compared.
- **A column with fewer than 10 groups of its own has no count,** for the same reason. The report shows a dash.
- **Two paths that lead every row to the same rows are one arc.** When each report names the region its object is in, an object's region can be reached by its own link or by
  its report's. The learner may take either one.

**What if the columns were in another order?** An arc always goes from an earlier column to a later one. The model is learned once more with the order reversed, and the report says how many
of the arcs still join the same two columns. The direction may change, which is no reason to doubt an arc.

## Leaving out an arc, or choosing a path

When an arc makes no sense to you, or gives the answer away, learn again without it. Copy the run's `check/choices.json`, add `arcs`, and learn into a new folder with `--choices`:

```json
{"v": 1, "choices": [],
 "arcs": [{"child": "Object.ObjectType", "parent": "Region.TerrainType", "links": ["Object.Location"], "choice": "remove"}]}
```

`child`, `parent` and `links` are as in the arcs of `report.json`. Look at the arc's own gain first: that is about what the column loses without it, or less when another
parent can take its place.

- **`remove`:** that column is learned without this arc, in the test, in the random halves and in the saved model. The one-row method doesn't get it either, so that comparison still shows only
  what reading several linked rows adds. Another path that leads every row to the same rows goes too, because it would only
  bring the arc back. The learner may put another arc in its place.
  Another path to *other* rows of the same column stays. To take the column away altogether, remove each path, or leave the column out.
- **`use`:** when several paths lead every row to the same rows, the data can't tell which one is right, and the learner splits their support. The report lists these paths under *More than one path fits equally well*. This picks the one that the saved model has. What the arc says stays the same.
- **The other columns are learned as before.** Their score given everything else can change a little, because a column's children say something about it too.
- **It counts as another use of the test rows** ([below](#how-often-the-test-rows-were-used)). The report lists your changes, and `report.json` has them as `arc_choices`.
- **New or corrected rows can overtake a choice,** because the rows decide which paths are equal. Give each arc its `same_rows` from `report.json` too, as the window does.
  Then the run goes on, and the report says what happened to your choice (`not_used` or `no_longer_same` in `arc_choices`):
  a path that you chose has no equal one any more, so there is nothing to choose; or two of your choices are now about one arc, and the path that you chose
  last stays. Without `same_rows`, such a `use` is refused, because it may be a mistake in the file. Two removed paths that become equal are simply one removal.
- **An arc that the learner could never find is refused,** such as one from a later column. To add an arc or to edit a table, open the model in the MEBN editor.

## How often the test rows were used

A score is independent only the first time. If you see it, change something and test again, your choices begin to fit the test rows. So `learn-data` counts with how many different
choices the same rows were tested, and from the second on, the report says: *These rows were used for 2 tests on this computer, each with different choices. The score is no longer independent.* It also says what that means, and what would help.

- **What counts as another use:** another key or link, another choice for a problem, a column treated in another way or left out, another order of the columns, another `--seed` or another `--max-parents`, with or without `--no-most-common`, another `--prior`, an arc removed or a path chosen. With dates, also another column of dates, another test period, or random rows
  instead of later ones: the test is always the last periods, so any two tests share rows.
- **What doesn't:** the same run again, a run that is continued, another order of the rows in the file, and `--min-support`, which changes no score. Another order of the rows hides other rows in the random
  rounds, so the score can move a little, as with another `--seed`.
- **The same rows** means the same tables, columns and cells. If you change a cell, or take a column out of the file instead of leaving it out in your choices, the count starts at 1 again. If you only corrected a few cells, the score isn't independent either.
- **It only knows the uses on this computer.** The count is kept in UnBBayes' settings folder, `~/.unbbayes/mebn-learning-test-uses`, or in the folder that `UNBBAYES_CONFIG_DIR` names. The files there are
  empty, and their names are fingerprints, so they say nothing about your data. When the folder can't be written, the run goes on and the report says that this use wasn't counted.

## Which rows are a group

A group is a row of a table that points to no other table, with the rows that point to it, directly or through others.

- **When there are several such tables,** each column has its own groups: the fewest that are at least 30, because fewer and larger groups
  are the stricter test. If none has 30, it's the one with the most. Only groups with a known value of the column count.
- **A small lookup table is passed over.** When flights land at 40 airports in 3 countries, the countries would make only 3 groups. A table that gives
  fewer than 10 groups, however many rows it has itself, is left out of this choice, as if it weren't there, so the airports make the groups. This goes on down the links, as far as the column's own
  table, whose rows are then the groups. The learner still reads the lookup table, and its own columns are tested on its own rows.
- **What that means for the result:** it is about new airports *in the same 3 countries*, and says nothing about a fourth one. An effect of the country itself can look
  like an effect of one of its columns. So the report names each table that was passed over, and marks every arc from one or through one: *tested only within the same 3 rows of Country*.
- **Two links to the same table are two ways to group.** A flight can be grouped by the airport it leaves from or by the one where it lands.
  On a tie, the first in the order of your links is taken. The report names the link.
- **Tables that point at each other or at themselves** can also make the groups: employees who are linked through their managers are one
  group. Only those links count for this, so two teams at the same airport stay apart. With one director above everybody there is a
  single group, so none of their rows can be hidden, and their own columns may be untested.
- **For the columns of other tables, such a table can be a lookup table too.** Forty categories in one tree are a single group. The products in them are
  still tested, on new products within the same 40 categories, and the report says so.
- **A row that points to a hidden row by another link** is hidden from learning too. It is scored in the round of its own group, so every row
  is scored once.

The choice uses the keys and which cells are empty, never a score. For each column, `report.json` has the links that lead to its groups (`path`), how
many groups there are, the share of the tested rows in the largest one, and how many rows each round learned from.

## What to know

- **Rows in different groups can share a row of another table.** Two flights that land at different airports may have had the same plane. The ranges can
  then be somewhat too narrow, and the report says so.
- **Empty cells aren't scored.** While learning, they are the state *missing*. An empty cell in another column counts as known to be empty, as in [`ask`](ask.md). If a cell is empty because
  of the value you ask for, such as a delay reason that is only filled in for late flights, the score is better than it would be before that is known.
- **The list of a category's values comes from all your rows,** and nothing else does. A value that only hidden rows have would otherwise have
  probability zero. The overall frequencies use the same list.
- **The halves take longer than the rest.** They are 20 more learnings, each from about half of the rows or fewer, and 20 more for each shared table. The [estimate](estimate.md) counts those
  of the groups only, because the shared tables aren't known before the arcs are.
- **An arc isn't a cause.** It says that one column helps to predict another in your data.

## `report.json`

```json
{"format": "mebn-learning/own-data-report/1", "seed": 0, "max_parents": 2, "prior": "BDeu1",
 "check": {"rows_left_out": 0, "links_not_used": []},
 "score": "given-all-known", "test_uses": 1, "level": 99.2857,
 "columns": [{"column": "Object.ObjectType", "unit": "group", "label": "better", "label_from_parents": "better", "rows": 400, "groups": 60,
              "group_of": ["Region"], "path": ["Object.Location"], "other_paths": 0, "largest_group": 0.0325, "passed_over": [],
              "learned_from": [322, 317, 320, 313, 328],
              "picks": [{"value": "NonVehicle", "rows": 40, "found": 24, "at_random": 3.9}, …],
              "given_all": {"mean": 0.566099, "low": 0.388263, "high": 0.717407},
              "parents": {"mean": 0.332076, "low": 0.241233, "high": 0.421676},
              "over_one_row": {"mean": 0.002714, "low": -0.006516, "high": 0.012367}}],
 "arcs": [{"parent": "Region.TerrainType", "links": ["Report.ReportedRegion"], "child": "Report.GISReport", "support": 1.0,
           "same_rows": [["Report.ReportedObject", "Object.Location"]], "tested": true, "within": null,
           "own_gain": {"mean": 0.624499, "low": 0.485237, "high": 0.753098}, "helps": true,
           "found": 20, "halves": [{"unit": "group", "of": ["Region"], "found": 20, "kept": 0.5018}]}],
 "halves": 20, "same_information": [], "only_together": [], "reversed_order": {"joined": 3, "of": 6},
 "dates": null, "random_days": null,
 "says": {"headline": "It predicts 6 of your 7 columns better than their overall frequencies.", "notes": ["…"]}}
```

`check.links_proposed` is only there when a link waits for your decision: its columns aren't in the model (`not_learned`). `check.link_choices` has, for each
such table, the entry of `choices.json` that confirms its links and the one that gives them up. See [own-data.md](own-data.md).

`label` is `better`, `worse`, `not-clear`, `no-better` or `untested`. `low` and `high` are `null` below 10 groups. `level` is the range's, in
percent. `score` says which gain `label` is about: `given_all`, given everything else that is known. `parents` is the gain from the parents only, with `label_from_parents`, and `over_one_row` compares that
with the one-row method. The three gains are missing when no row was tested. `picks` has, for each value, the top 10% of the rows, how many of those have it (`found`, or `null` for a group of numbers that the rounds don't have), and how many a random 10% would have.
For numbers, a pick also has its `group`: the limits, [rounded](own-data.md#what-it-writes), more than `over` and not more than `up_to` (`null` where it is open), and `years` when they are shown without a comma. `value` is what the saved model calls it.
`columns` and `arcs` are in the order of your columns. `report.md` shows them with the largest gain first, and those that weren't tested at the end.
`reversed_order` says how many `of` the arcs still join the same two columns with the order reversed.
`test_uses` is how often the test rows were used, `0` when nothing could be tested, or `null` when this use couldn't be counted.
`passed_over` lists the lookup tables that didn't make the groups, such as `{"table": "Country", "rows": 3, "groups": null}`, and an arc from one of them or through one has it as `within`: the one with the fewest rows, if there are several.
`rows` counts the rows that the column's known values lead to, so it is 3 also when the table lists 200 countries.
`groups` is `null`, or for a table that points at itself, how many separate groups those rows make.

`dates` is `null` when the tables have none. Otherwise its `split` is `later`, `one-period`, `no-column` (no learned column has a date) or `not-used` (`--date none`). With `later`:

```json
{"split": "later", "column": "Object.Seen", "others": [], "unit": "month", "test_from": "2023-05",
 "periods": [{"period": "2023-01", "rows": 62, "days": 31, "use": "learn"}, "…", {"period": "2023-06", "rows": 58, "days": 29, "use": "test"}],
 "learned": {"rows": 240, "days": 120}, "not_read": {}, "links_later": {}, "new_values": [],
 "tables_without": ["Region", "TimeStep"], "columns_without": ["Region.TerrainType", "Region.Weather"]}
```

`others` are the columns of dates that weren't used, and `not_read` counts the rows by table whose date is empty or can't be read. `learned` counts what the test learned from, in the table of the date. `links_later` counts, by table, the
other rows with an early date: they lead to a row that is hidden. `new_values` has, for each column with values that no earlier row has, how many `values` those are, how many
`rows` have them, and the three most frequent ones as `examples`. In `columns` and in an arc's `halves`, `unit` is then `day`
instead of `group`, `groups` counts days, and `group_of` and `of` are empty. The columns of `columns_without` are `untested`. `random_days` has each column's label and gains on random days. A week has the
date of its Monday as its name.

For each arc, `links` are the ones to follow from the child's row to the parent's; `~` marks a link followed backwards, from a row to those that point to
it. `same_rows` has the other paths of links that lead every row to the same rows, also after you chose one of them. `support` is the arc's support in your data, from 0 to 1. The
learner splits it between such paths, so it is their sum. `own_gain` is `null` when no tested model had the arc, `helps` is the ✓, and `found` is the lowest count in `halves`, or `null` when there was nothing to
halve. `kept` is the share of the column's rows that a half learns from, on average. `same_information` lists the columns whose arcs say much the same thing, and `only_together` those whose arcs help together
while it isn't clear how much each one adds.
