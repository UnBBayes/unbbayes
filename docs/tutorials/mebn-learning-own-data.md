# Learn an MTheory from your own data, without a window

<!-- #3540. python/mebn-learning/tests/test_tutorial_own_data.py runs the commands of this page and of the Portuguese one, and
     compares every output, table row and count with the run. First half: the data and the columns. -->

!!! note "Coming in MEBN Learning 0.3.0"
    This page describes a version that isn't released yet. It covers the first two of six steps, *Data* and *Columns*. The
    others, from learning to asking a question, will be added here. The numbers may still change before the release.

You have tables that point at each other, such as flights, the planes that flew them and the weather when they left. This
tutorial prepares such tables for learning an **MTheory**: a probabilistic model of all of them together, which UnBBayes can open
and answer questions with. You don't need a model to start from, and you don't need to know MEBN.

*Em português: [Aprender uma MTheory dos seus dados, sem janela](../pt/mebn-learning-seus-dados.md).*

The question we'll work towards: **will a flight arrive 15 minutes late or more?**

## What you need

- [Git](https://git-scm.com/) and [uv](https://docs.astral.sh/uv/), a free installer for Python programs. This half needs no Java.
- UnBBayes' repository, which has the program and the example's tables:

```text
git clone --depth 1 https://github.com/UnBBayes/unbbayes.git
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
- **They are almost empty:** `wind_gust` and the planes' `speed`.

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

The usual choice for a flight whose plane isn't in `planes.csv` is to leave the flight out. That costs us 1,061 of the 6,736
flights, and they aren't just any flights:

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
| flights | origin | leave out | no | It is a link to another table, so it isn't learned. |
| flights | hour | number | yes | 3 groups: up to 10, 10 to 16, over 16. |
| flights | late | category | yes | 2 different values, and each is a state. Empty in 97 rows, which is the state "missing". |

- **A number** is cut into up to three groups with about as many rows each.
- **A category with many values** keeps the five most frequent, and the rest become *other*. The model can't tell the values in *other* apart.
- **An empty cell** can be a value of its own, *missing*. The 97 flights without a value for `late` never left, or have no recorded arrival delay.
- **`origin` isn't learned,** because it is part of the link to the weather. If you want the model to use the airport, add a copy
  of the column to `flights.csv` under another name, such as `leaves_from`.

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

## What comes next

You now have tables that are ready to learn from, and you know what the model won't be able to tell you. The next steps of this
tutorial come with MEBN Learning 0.3.0:

- learn the model, with `learn-data`;
- read how well it predicts the later months, also if the answer is *not well*;
- look at what it found, leave out what makes no sense, and open it in UnBBayes;
- ask it about one flight.

All the problems and choices are in
[Check your own tables before learning](https://github.com/UnBBayes/unbbayes/blob/main/python/mebn-learning/docs/own-data.md).
