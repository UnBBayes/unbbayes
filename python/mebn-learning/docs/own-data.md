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

| Exit code | Meaning |
|---|---|
| 0 | Ready to learn |
| 2 | Something to settle first, which is listed; or a choice that doesn't exist |
| 3 | The run folder can't be written, or has files of yours |

## Problems and choices

| `problem` | What it is | `choice` (the first is the default) |
|---|---|---|
| `empty-key` | A link's cell is empty | `leave-rows-out`, `drop-link` |
| `unmatched-key` | A link names a row that isn't there | `leave-rows-out`, `drop-link` |
| `empty-value` | A column to learn has empty cells | `learn-missing`, `leave-column-out` |
| `empty-row-key` | A row's own key is empty | `leave-rows-out` |
| `no-key` | A table states no key, or its key is the same in several rows | `choose-key` with `key`, or `leave-table-out`. No default: nothing is learned until you choose |

- **`leave-rows-out`** also leaves out the rows that belong to a left-out row, through any number of tables, and counts them.
- **`drop-link`** keeps every row and doesn't use the link at all, even if the link's other problem has another choice.
- **`learn-missing`** adds a state called *missing*, on top of the limit of 6 values.

To choose, copy the run folder's `choices.json`, change the `choice`, remove `"by": "default"`, and give the file with `--choices`:

```json
{"v": 1, "choices": [
  {"problem": "empty-key", "table": "Report", "columns": ["ReportedRegion"], "references": "Region", "choice": "drop-link"},
  {"problem": "no-key", "table": "Weather", "columns": [], "choice": "choose-key", "key": ["airport", "day"]}
]}
```

A choice for a problem that the tables don't have does nothing, and is listed. A choice marked `"by": "default"` is ignored.

## What it writes

| File | What it has |
|---|---|
| `check.json` | Everything below, for a program to read. `ready` says whether `data/` was written, and `to_settle` why not |
| `choices.json` | The choice in force for each problem, and whether you made it (`"by": "user"`) |
| `left-out.csv` | Each row left out: table, row (from 1, without the header and blank lines), key and reason |
| `import-report.md` | The same in words, and how each column will be treated |
| `data/` | The tables to learn from. Only when nothing is left to settle |

**Who is left out.** Leaving rows out can change what a model learns. For each table, `who_is_left_out` compares the rows left out with
the rows kept: the share of each value, column by column. The column where they differ most comes first. A difference of 20 percentage
points or more on any value is `large`. With only a few rows left out, a large difference can be chance, so look at the counts too.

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
| `other` | A category with more than 6 different values: how many became *other*, in how many rows, and which. It names the 100 most frequent of them |

| `reason` | `treat` | When |
|---|---|---|
| `values` | `category` | Text. With more than 6 different values, the 5 most frequent are kept |
| `few-numbers` | `category` | At most 6 different numbers, so each is a state |
| `numbers` | `number` | More than 6 different numbers |
| `date` | `date` | Dates written as `2024-01-31`, with or without a time |
| `identifier`, `free-text` | `leave-out` | Every row has a different value; or the text is 40 characters long or more on average |
| `one-value`, `one-group`, `all-empty` | `leave-out` | Nothing to learn: one value, numbers that are nearly all the same, or no value at all |
| `key`, `link` | `leave-out` | It names the table's rows, or a row of another table |
| `chosen` | `leave-out` | You chose `leave-column-out` |
| `declared` | any | `columns` in `database.json` says so |

**The groups of a number.** A number gets up to three groups, cut so that each has about a third of the rows. When many rows have the same value, a
group can end up with no row in it. Such a group is merged into its neighbour, so that the model has no state that was never seen. For example, when
half of the rows have the largest value, 40, there are two groups: *up to 28.67* and *over 28.67*. When most rows have the largest value, there is one cut,
just below it. Only the rows learned from count: a row kept back for a test gets the group that its value belongs to. *missing* is always a state of its own.

**The order.** The columns are listed in the order to start with, and the ones with `learn` are in the order that `data/` gives the learner: tables
that others point at come first, then the order of the tables and columns in your file. A column can only depend on those above it. An `order`
in `database.json` wins. (`import` puts tables by name where no link decides.)

## How keys are compared

- As text, with the spaces around them removed. `5` and `5.0` are the same key; `007` and `7` are not. When unmatched keys would match as numbers,
  the report says so, for example *388 of them would match if 007 and 7 were the same key* (`as_numbers` in `check.json`). It changes nothing.
- An empty cell is a blank, NULL, or one of the words `null`, `na`, `n/a`, `nan`, `none` and `?`. A word counts as empty only when no row has it
  as its key, so a country called `NA` works. `written_as` lists the words that were counted as empty.
- A key of several columns can name a table's rows, but a link can't use one yet (#3010). Such a link is listed as not used.

## Files that can't be read

Each is listed with its name, the first line that is wrong, and the reason; the other files are still read. CSV files are UTF-8, with
commas and a header row. Blank lines are skipped. A CSV file that `database.json` doesn't name isn't read, and is listed in `files_not_listed`.

## Not the evaluation's import

`mebn-learning import` ([loaders.md](loaders.md)) follows the evaluation plan: it drops a relation for one empty key and stops at the first
unmatched one. It doesn't change. On tables without problems, listed by name, both write the same data, which a test checks.
The one exception is a group of numbers that no row is in: `import` keeps it, as the evaluation's rules say.
