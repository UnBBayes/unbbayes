# Check your own tables before learning

`mebn-learning check-data <source> <run> [--choices FILE]` reads your tables, lists every problem at once, applies your
choices (or the usual ones) and writes what `mebn-learning learn` reads. **It never changes your files.** It is the first
step of learning from your own data ([design](../../../docs/design/mebn-learning-0.3.md), #3009).

```bash
uv run mebn-learning check-data my-tables /tmp/run      # list the problems, with the usual choices
uv run mebn-learning learn /tmp/run/data                # when it says nothing is left to settle
```

`<source>` is a folder of CSV files, with the keys in `database.json` ([format](loaders.md#sources)), or a SQLite file.
`<run>` is a new or empty folder, or the folder of an earlier check, which is replaced.

`--progress json` also writes which table is being read to standard error, for another program ([events](events.md)).

| Exit code | Meaning |
|---|---|
| 0 | Ready to learn |
| 2 | Something to settle first, which is listed; a choice that doesn't exist; or a `--choices` file that can't be read |
| 3 | The run folder can't be written, has files of yours, holds the source, or has a damaged earlier run |

## Problems and choices

| `problem` | What it is | `choice` (the first is the default) |
|---|---|---|
| `empty-key` | A link's cell is empty | `leave-rows-out`, `drop-link` |
| `unmatched-key` | A link names a row that isn't there | `leave-rows-out`, `drop-link` |
| `empty-value` | A column to learn has empty cells | `learn-missing`, `leave-column-out` |
| `empty-row-key` | A row's own key is empty | `leave-rows-out` |
| `no-key` | A table states no key, or its key is the same in several rows | `choose-key` with `key` (and `links`), or `leave-table-out`. No default: nothing is learned until you choose |

- **`leave-rows-out`** also leaves out the rows that belong to a left-out row, through any number of tables, and counts them.
- **`drop-link`** keeps every row and doesn't use the link at all, even if the link's other problem has another choice.
- **`learn-missing`** adds a state called *missing*, on top of the limit of 6 values.

To choose, copy the run folder's `choices.json`, change the `choice`, remove `"by": "default"` (or `"proposed"`), and give the file with `--choices`:

```json
{"v": 1, "choices": [
  {"problem": "empty-key", "table": "Report", "columns": ["ReportedRegion"], "references": "Region", "choice": "drop-link"},
  {"problem": "no-key", "table": "Weather", "columns": [], "choice": "choose-key", "key": ["airport", "day"]}
]}
```

A table without a key that nothing was proposed for has an entry with an empty `key`, marked `"by": "to-decide"`: write the columns in it. A choice for a problem that the tables don't have does nothing, and is listed. A choice marked `"by": "default"` or `"by": "proposed"` is ignored.

### How columns are treated, and their order

`check.json` says how each column will be treated, and why. To change that, add `columns` or `order` to the file, or both:

```json
{"v": 1, "choices": [],
 "columns": [{"table": "Object", "column": "Size", "treat": "number"},
             {"table": "Object", "column": "Note", "treat": "leave-out"}],
 "order": ["Region.TerrainType", "Object.ObjectType", "Object.Size"]}
```

- **`treat`** is `category`, `number`, `date` or `leave-out`. A date isn't learned. A column that isn't listed keeps its usual treatment.
- **`order`** has every column that is learned. A column can only depend on those before it. Columns that aren't learned may be in it too, and are passed over. `"order_v": 2` beside it is the window's own mark, for an order that was made with the columns of keys in the list. It changes nothing here.
- **`arcs`** is for the learned model: [leaving out an arc, or choosing a path](learn-data.md#leaving-out-an-arc-or-choosing-a-path). `check-data` only passes it on.
- **What can't be done is said, and nothing is learned:** a number for a column with text, a date for one with something else, or learning a column with only one value, or one that is a key or a link by itself. A part of a key or a link of several columns [can be learned](#keys-and-links).

`order` can also be in `database.json`, and the one with your choices wins.

## Keys and links

A key can have several columns, on both sides of a link. In `database.json`:

```json
{"tables": {"Weather": {"primary_key": ["airport", "day", "hour"]}, "Flight": {"primary_key": ["id"]}},
 "foreign_keys": [{"table": "Flight", "columns": ["airport", "day", "hour"], "references": "Weather"}]}
```

The columns go in the order of the other table's key, or of `ref_columns`. In a SQLite file it is `PRIMARY KEY (airport, day, hour)` and
`FOREIGN KEY (airport, day, hour) REFERENCES Weather`. The model names such a link `Flight.airport+day+hour`.

**When nothing is stated**, `check-data` proposes a key, and links if the table states none either. It goes by the names of the columns and
keeps a proposal only if the values fit: a proposed key tells all rows apart, and a proposed link finds at least half of its rows. A
column whose name says nothing gets a link if all its values are keys of exactly one other table, and none of them is a plain number. A
proposal is a guess: **nothing is learned until you confirm it.** To confirm, delete `"by": "proposed"` from its choice in `choices.json`, or
write another key or other links there:

```json
{"problem": "no-key", "table": "Flight", "columns": [], "choice": "choose-key", "key": ["id"],
 "links": [{"columns": ["airport", "day", "hour"], "references": "Weather"}]}
```

**A link that is only proposed waits for you, and its columns aren't learned until you decide** (#3560). `check-data` says so for each one, on the
screen and in `import-report.md`, and so does the report of `learn-data`:

> We think Object.Location names a row of Region. Until you decide, the link isn't used and Location isn't learned. Confirm the link, or say that it
> isn't one to learn Location as an ordinary column. If it isn't a link: Location is learned with its 5 most frequent values. The 55 others become "other".

A column can be in two proposed links, such as `origin` alone to Airport, and `origin` with `time_hour` to Weather. It is then learned only if you give up
both, and the text says so.

Both reports have the lines to put in `choices.json`. `links` replaces all the links of a table, so you decide link by link: name the ones you
confirm, and the others are given up. For example, when two links are proposed for Flight, `tailnum` to Plane and `origin` to Airport, this confirms the first, and `origin` is
learned as an ordinary column:

```json
{"problem": "no-key", "table": "Flight", "columns": [], "choice": "choose-key", "key": ["id"],
 "links": [{"columns": ["tailnum"], "references": "Plane"}]}
```

**When no key fits,** `check-data` names the columns that come closest, if at most 5% of the rows are in the way. It says in how many rows they
are the same or empty, with one example, so that you can repair those rows. A table without a key has no
proposed links yet. The report says that they can only be proposed once it has one.

- `links` replaces all the links of that table; `[]` means none. Without `links`, stated links stay, and proposed ones are listed but not used.
- The same choice changes a key or the links of a table that does state them.
- When tables state their keys but no table states a link, as in many SQLite files, the links are proposed too, listed and not used. The data
  is ready, but its tables aren't connected until you name the links: choose the same key again, with `links`. When some link is stated, none is proposed
  for a table with a stated key.
- A link from a table to itself is never proposed. You can still state one.

`check.json` has what you need to judge a key and a link:

| Field | What it has |
|---|---|
| `tables[].key`, `key_by` | The key, and where it is from: `stated`, `proposed` or `user` |
| `tables[].rows`, `different_keys` | The key tells all rows apart when the two are equal |
| `tables[].columns` | For each column, how many `different` values it has and an `example` |
| `tables[].first` | The first 5 rows, with a cell for each column: `null` when it is empty, and cut after 60 characters. These are whole rows, also with the columns that you leave out or that aren't learned. Only `check-data` writes them: the copy that `learn-data` keeps in its run folder doesn't have them |
| `tables[].tried` | Only when a key was stated or chosen and doesn't tell all rows apart: that `key`, and how many `different_keys` it has |
| `problems[].closest` | When no key fits: the columns that come closest (`key`), in how many rows they are the same (`repeats`) or empty (`empty`), and one `example` |
| `problems[].links_later` | True when links from or to this table can only be proposed once it has a key |
| `links[].by`, `match`, `rows` | Where the link is from, and how many of the table's rows find their row, for example 800 of 800 |
| `links[].parts` | For each column of the link and its `ref_column`, how many `different` values it has, and how many of them are `found` in the other table. Not there when the link couldn't be checked |
| `links[].if_not_a_link` | Only for a link that waits for your decision: for each of its columns, how it would be treated if you gave up the link (`treat`, `learn`, `reason`, how many `different` values, and how many of those become `other`). A column that is in other waiting links too names them in `also_in`: it is learned only if you give up all of them. Without the columns of the key and those you left out |
| `links[].reason`, `why` | Why a link isn't used, in words and [as a code](#reasons-as-codes) |
| `links[].most_rows` | The most rows that point at one row of the other table |
| `links[].ask_limit`, `ask_limit_column`, `above_limit` | See below. Only when nothing is left to settle |

**The columns of a link aren't learned at first, but you can choose them.** When a flight finds its weather by airport, day and hour, those three columns
connect the two tables. If the hour matters in its own right, name it under `columns`, in the table that the link **points at**:

```json
{"v": 1, "choices": [], "columns": [{"table": "Weather", "column": "hour", "treat": "category"}]}
```

- **It is learned once, in Weather,** and columns of both tables can depend on it. The flight's own hour has the same values, so `Flight.hour` is refused, and the
  message names `Weather.hour`. Flights with the same weather all have the same hour, so in Flight the learner could take the hour of the other flights
  for the flight's own.
- **When Weather points on to a third table** with the same column, it is learned in the last one.
- **When one column finds a row in two tables,** such as the weather and the staff of an hour, choose one of them. Both together are refused, because they have the same values.
- **When the link isn't used,** `Flight.hour` can be learned itself.
- **What can't be learned:** a date, a column with only one value, and a column that is a key or a link **by itself**, because it only names a row. The columns of a link
  that is only proposed wait for your decision.
- **It must stand above what it should explain.** Without an `order`, it comes before the other columns of its table. An `order` in your choices is taken as written.
  One in `database.json` that doesn't name it gets it before the other columns of its table.

**Did you add a copy of such a column for version 0.3.0?** Leave the copy out (`"treat": "leave-out"`), or take it out of the file, before you choose the column
itself. Otherwise the same values are learned twice, and each gets about half of the support.

`import-report.md` says for each of these columns where it can be learned.

**Many rows for one parent.** When many rows point at one row, the learner can still find an arc across the link, and it is scored and shown. But
UnBBayes builds a table over the rows whose values aren't known to answer a question, so above `ask_limit` such rows Ask may not be able to answer: about 18 rows for a
column with two states, and about 12 with three. The limit given is that of the learned column with the most states, `ask_limit_column`. `above_limit`
says how many rows of the other table are over it. See [scaling-related-instances.md](scaling-related-instances.md).

## What it writes

| File | What it has |
|---|---|
| `check.json` | Everything below, for a program to read. `ready` says whether `data/` was written, and `to_settle` why not |
| `choices.json` | The choice in force for each problem, and whether you made it (`"by": "user"`) |
| `left-out.csv` | Each row left out: table, row (from 1, without the header and blank lines), key and reason, in words and as a code (`why`, JSON) |
| `import-report.md` | The same in words, and how each column will be treated |
| `data/` | The tables to learn from. Only when nothing is left to settle. `data/keys.json` has the key of each row, for [`ask --key`](ask.md), `data/groups.json` the limits of the groups of each column of numbers, exact and rounded, and `data/cells.json` the cells of the columns with groups or with *other*, for [`ask`](ask.md) |

**Before you share a run folder:** `data/` has your rows, with their keys and exact numbers. `check.json`, `left-out.csv` and `import-report.md` can have some of them too. After
[`learn-data`](learn-data.md), all of these are in `check/`. What you can give to others is `report.md`, `report.json` and the folder `learned/`. Keep everything else in the run folder to yourself. The three have no keys and none of your rows, but they do have
the names of your tables and columns, the values of your categories, and the limits of the groups of numbers. Values in *other* aren't named there.

**A limit can be a number of your table.** The limits are rounded to six digits, or to more if two values are very close. So a longer number, such as 66.97233, isn't in these files. Two kinds can appear as they are:
- **a number that is as short as that,** such as 72.5 or 52,317;
- **a whole number next to another one of your table,** such as 5,980,757 beside 5,980,758, because nothing lies between them.

**Who is left out.** Leaving rows out can change what a model learns. For each table, `who_is_left_out` compares the rows left out with
the rows kept: the share of each value, column by column. The column where they differ most comes first. A difference of 20 percentage
points or more on any value is `large`. `is` says what each state is, as in `columns` below. With only a few rows left out, a large difference can be chance, so look at the counts too.

### Reasons as codes

`files_not_read`, `links` and `left-out.csv` say why in English (`reason`), and the same in `why`, with a `code` and its values, for a program that speaks
another language: `{"code": "not-there", "columns": ["ReportedObject"], "value": "o999", "table": "Object"}`. A `reason` without a `why` is only in English.

| Where | `code` and its values |
|---|---|
| `files_not_read` | `empty-file`, `not-utf-8`, `no-commas`, `no-name` (`column`, from 1), `same-name` (`name`), `cells` (`cells` in the line, and in the `header`), `not-csv` (`said`, the parser's words), `no-file`, `file-name` (the table's name can't be one), `no-csv` (in the folder), `no-tables` (in the SQLite file) |
| `links` | `only-proposed`, `drop-link`, `leave-table-out` (`table`), `table-not-read` (`table`), `no-key-yet`, `other-key` (`columns`, how many the link has, and the `key`), `same-column`, `key-repeats` (`table`, `columns`, `rows`) |
| `left-out.csv` | `empty` (`columns`), `empty-key` (`columns`), `not-there` (`columns`, `value`, `table`), `belongs` (`table`: the row belongs to one of that table that is left out) |

## How each column will be treated

When nothing is left to settle, `columns` in `check.json` says it for every column of the tables used, before anything is learned. It is read off
the data that `learn` gets, so the saved model has the same groups and states.

```json
{"table": "Flight", "column": "dest", "treat": "category", "reason": "values", "learn": true,
 "rows": 330, "empty": 0, "different": 9,
 "states": [{"state": "ATL", "is": "value", "rows": 80}, "...", {"state": "other", "is": "other", "rows": 31}],
 "other": {"different": 4, "rows": 31, "values": ["SEA", "SFO", "JFK", "DEN"]}}
```

| Field | What it has |
|---|---|
| `treat` | `category`, `number`, `date` or `leave-out` |
| `reason` | Why, as a code (below) |
| `learn` | Whether it starts ticked. Only categories and numbers do |
| `rows`, `empty`, `different` | The rows kept, how many of them are empty, and how many different values the others have |
| `states` | What is learned. `is` says what each one is: a `value`, a `group` of numbers, `other` or `missing`. So a value of yours called *other* isn't mistaken for the rest |
| `cuts` | A number: its cut points. Each group holds the values over `over` and up to `up_to`; `null` is no limit. There are up to three groups (below) |
| `limits` | A number: the cut points as the words, the report and [`ask`](ask.md) have them, rounded up to six digits, or to more if two values are very close. No row changes its group |
| `edges`, `whole` | A number: where each group but the first begins in [the model](export-mtheory.md#columns-of-numbers), and whether all numbers are whole |
| `smallest`, `largest` | A number: the smallest and the largest in the rows kept |
| `can_depend_on` | Only for what is learned: the columns that it could depend on, as `Table.column`, at most two links away. The order still decides: only those above it count |
| `years` | `true` when the numbers are years, so that they are shown without a comma (below) |
| `other` | A category with more than 6 different values: how many became *other*, in how many rows, and which. It names the 100 most frequent of them |
| `part` | Only for a part of a key or a link of several columns that you can choose to learn ([how](#keys-and-links)). `of` is `key`, or `link` for a link that isn't used. `points_here` has the columns that point at it, and `same_values` those of other tables that can't be learned beside it. `usual` is how it would be treated, and `why` the reason, as a code |
| `learned_as` | Only for a column of a used link: the column of the other table that can be learned in its place, or several to choose from |

| `reason` | `treat` | When |
|---|---|---|
| `values` | `category` | Text. With more than 6 different values, the 5 most frequent are kept |
| `few-numbers` | `category` | At most 6 different numbers, so each is a state |
| `numbers` | `number` | More than 6 different numbers |
| `date` | `date` | At least 90% of the values are dates written as `2024-01-31`, with or without a time. See [below](#dates) |
| `identifier`, `free-text` | `leave-out` | Every row has a different value; or the text is 40 characters long or more on average |
| `one-value`, `one-group`, `all-empty` | `leave-out` | Nothing to learn: one value, numbers that are nearly all the same, or no value at all |
| `key`, `link` | `leave-out` | It names the table's rows, or a row of another table, and you didn't choose to learn it |
| `chosen` | `leave-out` | You chose `leave-column-out` |
| `declared` | any | `columns` in `database.json` says so |

### Dates

A date isn't learned. It can order the rows, so that `learn-data` [tests on later ones](learn-data.md#when-your-tables-have-dates). `dates` in `check.json` has every column of dates, also one that is part of a
key, with its empty cells, the ones that can't be read, and the test that each kind of period would give:

```json
{"table": "Order", "column": "day", "rows": 360, "empty": 2, "unreadable": 4,
 "examples": [{"value": "2023-02-30", "rows": 2}, {"value": "31/01/2023", "rows": 2}],
 "first": "2023-01-01", "last": "2023-06-29", "proposed": "month",
 "by": {"month": {"periods": 6, "test": 2, "test_from": "2023-05", "test_rows": 120, "test_days": 60}, "week": "…", "day": "…"}}
```

A unit is missing from `by` when all the rows are from one period of it, and `proposed` is `null` when they are all from one day. If fewer than 90% of a column's values look like dates, it is a category or an identifier, unless `columns` in
`database.json` says `date`.

**The groups of a number.** A number gets up to three groups, cut so that each has about a third of the rows. When many rows have the same value, a
group can end up with no row in it. Such a group is merged into its neighbour, so that the model has no state that was never seen. For example, when
half of the rows have the largest value, 40, there are two groups: *up to 28.67* and *over 28.67*. When most rows have the largest value, there is one cut,
just below it. Only the rows learned from count: a row kept back for a test gets the group that its value belongs to. *missing* is always a state of its own.

**Which numbers become numeric nodes.** In the model that `learn-data` saves, a column treated as a `number` that has no empty cell is a numeric node,
and beside it a second node holds its group, which the rest of the model reads. A column with empty cells keeps only its groups, with *missing* as
a state. The answers are approximate inside a group: the learner sees only which group a number is in, so two numbers of one group give the same
answer, and a number beyond all your data counts in the first or last group. More: [columns of numbers in the exported model](export-mtheory.md#columns-of-numbers).

**Years are shown without a comma:** *up to 1999*, and not *up to 1,999*. A column holds years when its name has *year* in it, or the word *ano* or
*anos* (also at the end, as in *NascAno*), and all its numbers are whole and from 1000 to 2999. Any other number keeps its comma, such as 1,250 seats. Only the text changes: the groups and
the saved files are the same.

**The order.** The columns are listed in the order to start with, and the ones with `learn` are in the order that `data/` gives the learner: tables
that others point at come first, then the order of the tables and columns in your file. A column can only depend on those above it. An `order`
in `database.json` wins. (`import` puts tables by name where no link decides.)

## How keys are compared

- As text, with the spaces around them removed. `5` and `5.0` are the same key; `007` and `7` are not. When unmatched keys would match as numbers,
  the report says so, for example *388 of them would match if 007 and 7 were the same key* (`as_numbers` in `check.json`). It changes nothing.
- An empty cell is a blank, NULL, or one of the words `null`, `na`, `n/a`, `nan`, `none` and `?`. A word counts as empty only when no row has it
  as its key, so a country called `NA` works. `written_as` lists the words that were counted as empty. An `empty-value` of a column that you leave out under `columns` has `"treat": "leave-out"`, whatever its choice.
- A key of several columns is compared part by part. If any part is empty, the whole key is empty.

## Files that can't be read

Each is listed with its name, the first line that is wrong, and the reason; the other files are still read. CSV files are UTF-8, with
commas and a header row. Blank lines are skipped. A CSV file that `database.json` doesn't name isn't read, and is listed in `files_not_listed`.

## Not the evaluation's import

`mebn-learning import` ([loaders.md](loaders.md)) follows the evaluation plan: it drops a relation for one empty key and stops at the first
unmatched one. It doesn't change. On tables without problems, listed by name, both write the same data, which a test checks; only `check-data` also writes `keys.json`, `groups.json` and `cells.json`.
The one exception is a group of numbers that no row is in: `import` keeps it, as the evaluation's rules say.
