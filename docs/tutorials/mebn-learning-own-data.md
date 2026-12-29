# Learn an MTheory from your own data, without a window

<!-- #3540. python/mebn-learning/tests/test_tutorial_own_data.py runs the commands of this page and of the Portuguese one, and
     compares every output and table row with the run. Not in the test: the 122 under "What to take with you", from a run
     without the choice for flights.dep_delay. -->

You have tables that point at each other, such as flights, the planes that flew them and the weather when they left. This
tutorial learns an **MTheory** from such tables: a probabilistic model of all of them together, which UnBBayes can open
and answer questions with. You don't need a model to start from, and you don't need to know MEBN.

The same in the UnBBayes window: [Learn an MTheory from your own data in the UnBBayes window](mebn-learning-own-data-window.md).

*Em português: [Aprender uma MTheory dos seus dados, sem janela](../pt/mebn-learning-seus-dados.md).*

The question we'll work towards: **will a flight arrive 15 minutes late or more?**

## What you need

- [Git](https://git-scm.com/) and [uv](https://docs.astral.sh/uv/), a free installer for Python programs. From step 5 on, also Java 8 or later.
- UnBBayes' repository at the tag of this release, which has the program and the example's tables. Git's note about a "detached HEAD" is normal:

```text
git clone --depth 1 --branch mebn-learning-v0.5.0 https://github.com/UnBBayes/unbbayes.git
cd unbbayes/python/mebn-learning
```

Run every command below in that folder. The first one takes a little longer, because uv fetches what the program needs.

## 1. The tables

The folder `examples/flights` has three CSV files. They are real: flights that left New York's three airports in 2013.

| File | One row is | Columns we'll use |
|---|---|---|
| `flights.csv` | a flight | its airline, destination, distance and hour, and whether it was `late` |
| `planes.csv` | a plane | its year, maker, model, seats and engines |
| `weather.csv` | one hour at one airport | temperature, humidity, wind, rain, pressure and visibility |

??? info "Where the tables come from"
    They are part of the R package [nycflights13](https://cran.r-project.org/package=nycflights13) 1.0.2 (licence CC0): one
    flight in 50, with the planes and the hours of weather that those flights name. We added two columns to the flights: `id`,
    a number for each flight, and `late`, which is `yes` when it arrived 15 minutes late or more. Nothing was repaired, so
    the tables have the gaps that real data has. `examples/make_flights.py` makes them again.

**For your own tables,** make a folder with one CSV file for each kind of thing:

- the first line has the names of the columns, and the file is saved as UTF-8 with commas;
- each table has a column that names its rows, like `id`. If yours has none, add one and number the rows;
- a table points at another by holding the value that names the other's row, like a flight's `tailnum`;
- dates are written as `2013-01-31`, with or without a time.

## 2. Check the tables

`check-data` reads the tables, lists everything that needs a decision and never changes your files. The second name is a new
folder for what it finds.

```sh
uv run mebn-learning check-data examples/flights flights-check
```

```text title="Output"
flights: no key is stated. Proposed key: id. Proposed links: tailnum to planes and origin + time_hour to weather. Choice: to decide.
planes: no key is stated. Proposed key: tailnum. Choice: to decide.
weather: no key is stated. Proposed key: origin + time_hour. Choice: to decide.
flights.tailnum is empty in 59 of 6,736 rows. Counted as empty: NA. Choice: leave-rows-out.
flights.tailnum names a row that isn't in planes in 975 of 6,736 rows (N722MQ, N528MQ, N723MQ, N725MQ, N504MQ, ...). Choice: leave-rows-out.
flights.origin + time_hour names a row that isn't in weather in 33 of 6,736 rows (EWR + 2013-08-22 20:00:00, EWR + 2013-09-02 16:00:00, JFK + 2013-12-30 20:00:00, LGA + 2013-12-31 09:00:00, EWR + 2013-01-01 12:00:00, ...). Choice: leave-rows-out.
flights.dep_time is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.dep_delay is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.arr_time is empty in 176 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.arr_delay is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.air_time is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.late is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
planes.year is empty in 38 of 2,009 rows. Counted as empty: NA. Choice: learn-missing.
planes.speed is empty in 2,000 of 2,009 rows. Counted as empty: NA. Choice: learn-missing.
weather.wind_dir is empty in 157 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
weather.wind_gust is empty in 4,720 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
weather.pressure is empty in 683 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
TO DECIDE We think flights.tailnum names a row of planes. Until you decide, the link isn't used and tailnum isn't learned. Confirm the link, or say that it isn't one to learn tailnum as an ordinary column. If it isn't a link: tailnum is learned with its 5 most frequent values. The 1,998 others become "other".
TO DECIDE We think flights.origin + time_hour names a row of weather. Until you decide, the link isn't used and origin isn't learned. Confirm the link, or say that it isn't one to learn origin as an ordinary column. If it isn't a link: origin is learned with its 3 values. time_hour still isn't learned. A date isn't learned. It can order the rows, to test on later ones.
TO SETTLE flights: no key is stated (id is proposed); choose its key columns or leave the table out
TO SETTLE planes: no key is stated (tailnum is proposed); choose its key columns or leave the table out
TO SETTLE weather: no key is stated (origin + time_hour is proposed); choose its key columns or leave the table out
wrote flights-check (3 tables, 1,061 rows left out); not ready to learn
To confirm the proposed links or give them up: flights-check/import-report.md has the lines for your choices
Next: copy flights-check/choices.json, fill in what is to settle, and check again with --choices and your copy (docs/own-data.md). To accept a proposed key, delete "by": "proposed" from its entry
```

That looks like a lot, but only the three lines with `TO SETTLE` stop us, and the two with `TO DECIDE` ask
about links. The next step answers all five. The program found out by itself which columns name the rows
(the **key** of a table) and which columns point at another table (its **links**):

- a flight is named by its `id`, and a plane by its tail number, `tailnum`;
- an hour of weather is named by **two** columns together, the airport and the time: `origin + time_hour`;
- a flight finds its plane by `tailnum`, and its weather by `origin + time_hour`.

These are guesses from the names and the values. A wrong key or link gives a wrong model, so nothing is learned until you
confirm them.

## 3. Write down your choices

Your answers go in a small text file. The one for this example is ready, in `examples/flights-choices.json`:

```json title="examples/flights-choices.json"
{"v": 1,
 "choices": [
  {"problem": "no-key", "table": "planes", "columns": [], "choice": "choose-key", "key": ["tailnum"]},
  {"problem": "no-key", "table": "weather", "columns": [], "choice": "choose-key", "key": ["origin", "time_hour"]},
  {"problem": "no-key", "table": "flights", "columns": [], "choice": "choose-key", "key": ["id"],
   "links": [{"columns": ["tailnum"], "references": "planes"},
             {"columns": ["origin", "time_hour"], "references": "weather"}]}
 ],
 "columns": [
  {"table": "flights", "column": "dep_time", "treat": "leave-out"},
  {"table": "flights", "column": "dep_delay", "treat": "leave-out"},
  {"table": "flights", "column": "arr_time", "treat": "leave-out"},
  {"table": "flights", "column": "arr_delay", "treat": "leave-out"},
  {"table": "flights", "column": "air_time", "treat": "leave-out"},
  {"table": "flights", "column": "sched_dep_time", "treat": "leave-out"},
  {"table": "flights", "column": "sched_arr_time", "treat": "leave-out"},
  {"table": "flights", "column": "minute", "treat": "leave-out"},
  {"table": "flights", "column": "flight", "treat": "leave-out"},
  {"table": "flights", "column": "month", "treat": "leave-out"},
  {"table": "flights", "column": "day", "treat": "leave-out"},
  {"table": "weather", "column": "month", "treat": "leave-out"},
  {"table": "weather", "column": "day", "treat": "leave-out"},
  {"table": "weather", "column": "hour", "treat": "leave-out"},
  {"table": "weather", "column": "wind_gust", "treat": "leave-out"},
  {"table": "planes", "column": "speed", "treat": "leave-out"}
 ]}
```

**`choices`** confirms the three keys and the two links that the program proposed. Every problem you don't mention gets the
usual choice, which the output above names.

**`columns`** says which columns to leave out. This is the most important decision of all, and only you can make it:

- **They give the answer away.** `dep_time`, `dep_delay`, `arr_time`, `arr_delay` and `air_time` are known only once the plane
  has left or landed. With them, the model would look excellent and be useless, because you want the answer before that.
- **They say the same as another column,** or only number something: `sched_dep_time` and `minute` (we keep `hour`),
  `sched_arr_time`, and `flight`, the flight's number.
- **They are parts of the date:** `month`, `day` and the weather's `hour`. The model will be tested on later months, and it can't
  have learned anything about a month it has never seen.
- **They are mostly empty:** `wind_gust` in 4,720 of 6,178 rows, and the planes' `speed` in almost all.

**For your own tables,** copy `choices.json` from the check's folder, because it already has the proposed keys and links. To
accept a proposal, delete its `"by": "proposed"`. Then add your `columns`.

A proposed link isn't used until you accept it, and the columns it is made of aren't learned either. So decide each one. In a
table's `links`, keep the links you want and delete the others: a column of a deleted link becomes an ordinary column.
The part *Proposed links* of `import-report.md` has the lines to copy if you want all the links of a table, or none.

## 4. Check again

```sh
uv run mebn-learning check-data examples/flights flights-check --choices examples/flights-choices.json
```

```text title="Output"
flights: no key is stated. Choice: choose-key.
planes: no key is stated. Choice: choose-key.
weather: no key is stated. Choice: choose-key.
flights.tailnum is empty in 59 of 6,736 rows. Counted as empty: NA. Choice: leave-rows-out.
flights.tailnum names a row that isn't in planes in 975 of 6,736 rows (N722MQ, N528MQ, N723MQ, N725MQ, N504MQ, ...). Choice: leave-rows-out.
flights.origin + time_hour names a row that isn't in weather in 33 of 6,736 rows (EWR + 2013-08-22 20:00:00, EWR + 2013-09-02 16:00:00, JFK + 2013-12-30 20:00:00, LGA + 2013-12-31 09:00:00, EWR + 2013-01-01 12:00:00, ...). Choice: leave-rows-out.
flights.dep_time is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.dep_delay is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.arr_time is empty in 176 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.arr_delay is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.air_time is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.late is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
planes.year is empty in 38 of 2,009 rows. Counted as empty: NA. Choice: learn-missing.
planes.speed is empty in 2,000 of 2,009 rows. Counted as empty: NA. Choice: you left the column out.
weather.wind_dir is empty in 157 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
weather.wind_gust is empty in 4,720 of 6,178 rows. Counted as empty: NA. Choice: you left the column out.
weather.pressure is empty in 683 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
wrote flights-check (3 tables, 1,061 rows left out)
Next: mebn-learning learn-data examples/flights NEW_FOLDER --choices examples/flights-choices.json --date COLUMN
COLUMN is the column of dates that orders the rows: flights.time_hour, weather.time_hour. Or none, to test on random rows
```

The tables are ready to learn from. Before you go on, open `flights-check/import-report.md` and read three of its parts.

### Who is left out

The usual choice for a flight whose plane isn't in `planes.csv`, or whose weather isn't in `weather.csv`, is to leave the flight out. That
costs us 1,061 of the 6,736 flights: 1,034 have no plane, and the other 27 have no weather. They aren't just any flights:

<!-- from import-report.md -->

| carrier | left out (1,061) | kept (5,675) |
|---|---:|---:|
| B6 | 3% | 19% |
| DL | 1% | 16% |
| EV | 0% | 18% |
| UA | 3% | 21% |
| US | 2% | 7% |
| other | 91% | 18% |

Almost all of them are in *other*, the smaller airlines of our tables. Most are flights of Envoy (`MQ`) and American (`AA`), whose planes
are mostly missing from `planes.csv`: of Envoy's 519 flights, only 18 stay. So **this model can't say much about Envoy**. We
accept that here and remember it.

If those flights mattered more to you than the planes, you would keep them and not use the link to the planes. Add this to
`choices`:

```json
{"problem": "unmatched-key", "table": "flights", "columns": ["tailnum"], "references": "planes", "choice": "drop-link"}
```

### How each column is treated

The model works with a few values for each column, not with every number. The report's table says what becomes of each column. Some of its rows:

<!-- from import-report.md -->

| table | column | treated as | learned | why |
|---|---|---|---|---|
| planes | seats | number | yes | 3 groups: up to 140, 140 to 179, over 179. |
| planes | manufacturer | category | yes | Keeps AIRBUS, AIRBUS INDUSTRIE, BOEING, BOMBARDIER INC and EMBRAER. The 22 other values, in 179 rows, become "other". |
| weather | temp | number | yes | 3 groups: up to 46.94, 46.94 to 66.92, over 66.92. |
| weather | precip | number | yes | 2 groups: up to 0, over 0. |
| flights | arr_delay | leave out | no | You chose it. |
| flights | carrier | category | yes | Keeps B6, DL, EV, UA and US. The 10 other values, in 1,024 rows, become "other". |
| flights | origin | leave out | no | It finds the row in weather. It can be learned as weather.origin. |
| flights | hour | number | yes | 3 groups: up to 10, 10 to 16, over 16. |
| flights | late | category | yes | 2 different values, and each is a state. Empty in 97 rows, which is the state "missing". |

- **A number** is cut into up to three groups with about as many rows each.
- **A category with many values** keeps the five most frequent, and the rest become *other*. The model can't tell the values in *other* apart.
- **An empty cell** can be a value of its own, *missing*. The 97 flights without a value for `late` never left, or have no recorded arrival delay.
- **`origin` isn't learned at first,** because it is part of the link to the weather. If you want the model to use the airport, add
  `{"table": "weather", "column": "origin", "treat": "category"}` to your `columns`. Columns of `flights` can then depend on it too.

The order counts too: **a column can only depend on those above it.** `late` is last, so it can depend on everything else. That's
what we want.

### The dates

`time_hour` is a date, so it isn't learned. It does something better: it lets us test the model on **later** flights than those it
learned from, as in real use. The report says how the year would be split:

<!-- from import-report.md -->

- flights.time_hour: from 2013-01-01 to 2013-12-30. The test is on the last 4 of 12 months: 1,906 rows on 121 days, from 2013-09 on.
- weather.time_hour: from 2013-01-01 to 2013-12-30. The test is on the last 4 of 12 months: 2,056 rows on 121 days, from 2013-09 on.

The model will learn from January to August, and then be tested on September to December. Both lines describe the same column of
dates, once for each table that has it. For our question, the flight's own date counts: `flights.time_hour`.

## 5. Learn the model

From here on you need Java 8 or later, because UnBBayes writes the model and calculates the answers. This command fetches
UnBBayes' part once, about 38 MB:

```sh
uv run mebn-learning setup-java
```

Now learn. The command is the one that the last check printed. In place of `COLUMN`, name the column of dates that says what came first. Only you
know which one that is: here, the flight's own.

```sh
uv run mebn-learning learn-data examples/flights flights-model --choices examples/flights-choices.json --date flights.time_hour
```

```text title="Last lines"
On later months, it predicts 4 of 5 columns better than their overall frequencies.
wrote flights-model (report.md, report.json, learned/learned.ubf)
```

It takes well under a minute on a recent laptop. The program did two different things:

1. **It tested.** It learned from January to August only, and predicted the flights of September to December.
2. **It learned again from the whole year,** and saved that model in `flights-model/learned/learned.ubf`. The test's scores are the
   best guess of how well it will do.

**How long will your own tables take?** Ask before you learn. The same command without the run folder and with `--estimate-only` says it, and learns nothing:

```sh
uv run mebn-learning learn-data examples/flights --choices examples/flights-choices.json --date flights.time_hour --estimate-only
```

```text title="On one Mac"
With 2 parents: 10,757 sets of parents to check, 4 at a time, less than a minute, about 598 MB of memory
With 3 parents: 131,487 sets of parents to check, 4 at a time, less than a minute, about 657 MB of memory
Nothing was learned or written.
```

A column may depend on at most 2 others, its *parents*, unless you allow 3 with `--max-parents 3`. The time and the memory are those of your computer. The
program also asks you before it learns when it would take more than 10 minutes or half of the memory ([estimate.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/estimate.md)).

**Did it stop before the end?** After Ctrl+C, a crash or a restart, give the same command again with `--continue`:

```sh
uv run mebn-learning learn-data examples/flights flights-model --choices examples/flights-choices.json --date flights.time_hour --continue
```

It keeps the steps that were finished, and the results are the same as without the stop. The tables, the choices and the options have to be the same, otherwise
it says what differs and changes nothing.

## 6. Read how good it is

Open `flights-model/report.md`. Read it **before** you look at the model: a model can look sensible and still predict badly. Its title says:

> On later months, it predicts 4 of 5 columns better than their overall frequencies

That sounds good. But our question is about one column, `late`, and a few lines further down is the sentence that matters:

> Don't rely on this model to predict flights.late. For flights.late, the test doesn't show that it does better than the column's overall frequencies.

The table shows it column by column:

<!-- from report.md -->

| Column | Later months | Gain (99% range) | Tested on | Gain on random days |
|---|---|---|---|---|
| flights.carrier | Better | 1.12 (1.07 to 1.16) | 1,906 rows, 121 days | 1.15 |
| flights.distance | Better | 0.41 (0.38 to 0.45) | 1,906 rows, 121 days | 0.42 |
| flights.dest | Better | 0.40 (0.35 to 0.46) | 1,906 rows, 121 days | 0.42 |
| flights.hour | Better | 0.06 (0.03 to 0.09) | 1,906 rows, 121 days | 0.07 |
| flights.late | Not clear | 0.00 (-0.01 to 0.02) | 1,883 rows, 121 days | 0.03 |

- **The gain** says how much better the model predicts the column than somebody who only knows how often each value occurs. Zero is no better.
- **The range** in brackets says how sure that is. For `late` it goes from below zero to above it, so the model may help a little or not at
  all. That's why it says *Not clear*.
- **Better isn't the same as useful.** The model is good at the airline (`carrier`), because it knows the plane's maker and model. But you
  always know a flight's airline, so nobody needs that prediction.

Another table shows what that means if you wanted to pick out the late flights:

<!-- from report.md -->

| Column | Value | Ranked highest | Have the value | At random |
|---|---|---|---|---|
| flights.late | yes | 188 | 56 | about 41.5 |

Of the 188 flights that the model thinks most likely to be late, 56 were. If you had picked 188 flights at random, about 42 would have been. The
other 132 weren't late.

**So the answer to our question is: not from these columns.** That is a real result, and a common one. Without the test on later months you
wouldn't know it.

You may want to change something now and try again. You can, but **a test is only fair the first time.** If you keep changing until the score looks
good, you have fitted the model to the test. The report counts how often the same rows were used, and tells you.

## 7. Look at what it found

The report lists the model's **arcs**: which column helps to predict which. Four of them:

<!-- from report.md -->

| Arc | Does it help? | Own gain (99% range) | Found again in |
|---|---|---|---|
| planes.model → flights.carrier, over flights.tailnum | ✓ Helps | 0.31 (0.27 to 0.34) | 20 of 20 random halves of the days to learn from |
| planes.seats → flights.dest, over flights.tailnum | ✓ Helps | 0.08 (0.06 to 0.11) | 16 of 20 random halves of planes |
| flights.hour → flights.late | ? Not clear | 0.01 (-0.01 to 0.02) | 19 of 20 random halves of the days to learn from |
| weather.precip → flights.late, over flights.origin+time_hour | **Not tested**: only the saved model has it | – | 7 of 20 random halves of the days to learn from |

- **✓ Helps:** without this arc, the flights of the later months are predicted worse. A plane's model says a lot about its airline.
- **? Not clear:** the test can't tell. Here that's the arc from the hour to `late`.
- **Not tested:** only the model of the whole year has the arc. The one that was tested, from January to August, didn't have it.
- **Found again in** says in how many of 20 random halves of the data the same arc came up. An arc that is found in 7 of 20 could be chance.

Below the arcs, the report says that *the most common value wasn't tried on every link*: a flight has up to 12 other flights of its plane here, too many for a table with a place for each.
What this value is for, and an example where it helps: [When most of the rows matter](mebn-learning-own-data-window.md#7-when-most-of-the-rows-matter). With `--no-most-common`, the learner doesn't try it at all.

The two arcs into `late` do make sense: later in the day, and in the rain, more flights are late. An arc says that one column helps to predict another, and
never that it is the cause.

You can open `learned.ubf` in UnBBayes, with the MEBN plug-in. Keep `learned.owl` beside it, because the two files belong together.
A column of numbers without empty cells, such as `seats`, has two nodes there: `planes__seats` takes the number itself, such as 149, and
`planes__seats_group` its group. If you know only the group, use the second one.

If you add a row there by hand, **give it every link that you know.** What happens with a flight without a plane:

- **Nobody knows its plane,** so UnBBayes counts every plane that it could be. Planes that explain the other findings better count more. The answer comes
  with a message that starts with *Nobody knows*.
- **With many planes, UnBBayes can stop** and say that a table would be too large. Then ask once for each plane that it could be.
- **It doesn't mean that the flight has no plane.** The model has no answer for such a flight, because it learned only from flights with a plane.

This needs the MEBN plug-in 1.26.0 or later. Earlier versions could give a wrong answer without a message, so ask again if you saved any. More about it:
[When nobody knows a link in MEBN](../user-guide/mebn-unknown-links.md).

## 8. Leave out what makes no sense

The test can't tell you whether an arc makes sense. Only you can. This one got a ✓:

<!-- from report.md -->

| Arc | Does it help? | Own gain (99% range) | Found again in |
|---|---|---|---|
| weather.humid → flights.hour, over flights.origin+time_hour | ✓ Helps | 0.05 (0.02 to 0.08) | 20 of 20 random halves of the days to learn from |

The humidity does help to guess a flight's hour, because evenings and mornings differ. But the weather doesn't make the timetable. If you would
rather not have such arcs in your model, remove them and learn again.

Copy `examples/flights-choices.json` to a new file, `my-choices.json`. Its last line is ` ]}`. Put a comma between `]` and `}`, and then these lines before the `}`:

```json title="arcs"
 "arcs": [
  {"child": "flights.hour", "parent": "weather.humid", "links": ["flights.origin+time_hour"], "choice": "remove"},
  {"child": "flights.hour", "parent": "weather.temp", "links": ["flights.origin+time_hour"], "choice": "remove"}
 ]
```

The second arc is there too because the weather's temperature is no better reason for a flight's hour. The report lists it as *Not tested*.

`child` is the column that the arc goes to, and `links` says over which link. The report names both. Then learn into a new folder:

```sh
uv run mebn-learning learn-data examples/flights flights-model-2 --choices my-choices.json --date flights.time_hour
```

```text title="Last lines, second model"
On later months, it predicts 3 of 5 columns better than their overall frequencies.
wrote flights-model-2 (report.md, report.json, learned/learned.ubf)
```

The new report ends with *Your changes*, which lists the two arcs. Three things to notice:

- **`flights.hour` is now *Not clear*.** You gave up a prediction for a model that makes more sense to you. That is your decision, and the program doesn't make it.
- **The learner found another arc in their place,** from the wind speed. To keep all of the weather away from the hour, you would remove that one as well.
- **The test isn't fair any more,** because you had already seen its result. The report says so:

> These rows were used for 2 tests on this computer, each with different choices. The score is no longer independent: choices made after seeing a score can fit these rows, and then it looks better than on new ones. For an independent score, test on rows that weren't used yet.

The other columns are learned as before, so the answers in the next step are the same with either model. We go on with the first one.

## 9. Ask about one flight

`ask` answers a question about one row of your tables. You name the column and the row's key: any `id` of `flights.csv` that wasn't left out in step 4. Flight 33401 was due to leave JFK at
18:20 on a day in October, and no rain was recorded at that hour:

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 33401 --out answer.json
```

```text title="Answer"
flights.late of id 33401: no: 0.6462, yes: 0.3348, missing: 0.0189 (calculated exactly from the learned model)
```

The model gives it a 33% chance of being late. Flight 287351 was due to leave JFK at 18:00 on a day in August, and it rained:

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 287351 --out answer.json
```

```text title="Answer"
flights.late of id 287351: no: 0.2736, yes: 0.6577, missing: 0.0688 (calculated exactly from the learned model)
```

Now it is 66%. For the answer, the value you ask about is hidden. But both flights are among the rows that this model learned from, so this
isn't a test. `answer.json` lists the values that the answer rests on: here only the hour and
the rain.

Both flights were in fact late, by 170 and 119 minutes. A 33% chance doesn't mean *on time*: it means one in three. And *calculated exactly* is about the
arithmetic, not about the model. Remember what the report said: don't rely on this model for `late`.

**What if it had rained?** You can change a value for one question. First list what the model knows about flight 33401:

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 33401 --list --out known.json
```

In `known.json`, the rain is `weather.precip`: `row` 3780 of the weather table, with the state *up to 0*, whose `state_number` is 0. The other state, *over 0*, is number 1.
Write that into a new file, `rain.json`, and ask again with `--known`:

```json title="rain.json"
[{"node": "weather.precip", "row": 3780, "state_number": 1}]
```

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 33401 --known rain.json --out rain-answer.json
```

```text title="Answer"
flights.late of id 33401: no: 0.2736, yes: 0.6577, missing: 0.0688 (calculated exactly from the learned model)
```

With rain, its chance of being late goes from 33% to 66%. Your tables don't change. This is what the model expects of a flight with rain, not proof that
the rain causes the delay. With `null` as the `state_number`, the model answers as if the value were unknown
([ask.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/ask.md#what-if)).

??? info "The warning about Ask in import-report.md"
    The report of step 4 says that Ask may not be able to answer questions that use `carrier`, because one plane has 13 flights.
    That can happen when the airlines of many flights of the same plane are unknown. Our question doesn't use the airline.

## What to take with you

1. **Leave out what you wouldn't know in time.** We tried it: with the departure delay left in, 122
   of the 188 flights were late, not 56. That model is useless, because it needs to know how late the plane left.
   Ask the same about the weather: we used what was measured at the hour of departure. The day before, you would only have a forecast.
   The report asks this too.
2. **Look at who is left out.** Ours knows almost nothing about Envoy.
3. **Read the test before the model,** and look for the column that you care about, not at the title.
4. **A weak result is a result.** Better columns, such as the airport or the delay of the plane's flight before, may do more than another try with
   the same ones.

More about each step:
[your tables](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/own-data.md),
[learning and the report](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/learn-data.md) and
[asking](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/ask.md).
