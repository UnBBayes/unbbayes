# Learn from your own tables (`learn-data`)

`mebn-learning learn-data <source> <run>` checks your tables, tests on hidden rows how well each column is predicted, learns
the model and exports it for UnBBayes. New in 0.3.0 ([#3014](https://github.com/UnBBayes/unbbayes/issues/3014)).

```bash
uv run mebn-learning setup-java          # once
uv run mebn-learning learn-data docs/evidence/design-0.3.0-pictures/vehicle-400 my-run
```

```
It predicts 5 of your 7 columns better than their overall frequencies, from their parents.
wrote my-run (report.md, report.json, learned/learned.ubf)
```

| File in `<run>` | What it is |
|---|---|
| `report.md`, `report.json` | how well the model predicts rows it hasn't seen, and its arcs |
| `learned/learned.ubf` | the model, to open in UnBBayes. `learned/theory.json` is the one that [`ask`](ask.md) reads |
| `check/` | what [`check-data`](own-data.md) writes: the problems, how each column is treated, and the rows left out |
| `scores.json`, `events.jsonl`, `state.json`, `logs/` | the scores without labels, the [progress](events.md) and the export's log |

| Option | What it is |
|---|---|
| `--choices` | your choices for the problems in your tables: `choices.json` of a `check-data` run, changed ([how](own-data.md#problems-and-choices)). Without it, the usual choices are used |
| `--max-parents` | 2 (the default) or 3. 3 can predict better, but makes bigger tables |
| `--seed` | which rows are hidden in each round (default 0). The same seed gives the same report |
| `--min-support` | mark table rows learned from fewer cases (default 20) |
| `--limit-minutes`, `--limit-memory`, `--go-ahead` | when to ask before a long run, and the answer in advance ([how](estimate.md#the-limits)) |
| `--progress json` | also write the progress to standard error |
| `--classpath`, `--java` | as for [`export`](export-mtheory.md) |

The exit code is 0 when it's done, 2 for something you can settle, such as a repeated key or a missing Java, 3 when a file can't
be written, 4 when a step fails and 5 when it would take longer or need more memory than the limit and nobody said to go ahead. `<run>` must be a new or empty folder.

## How it is tested

There is no original model to compare with, so nobody can say which arcs are right. What can be measured is how well the
model predicts rows it hasn't seen.

1. **Your rows are put in groups that belong together,** such as a region with its objects and their reports. Rows of the same
   region are alike, so hiding single rows would make every column look too good.
2. **In each of five rounds, a fifth of the groups is hidden.** Everything is learned from the other rows, including the groups of
   numbers, the frequent values and which columns are kept. Learning reads no hidden cell, through any link.
3. **The hidden rows are predicted,** and compared with the column's overall frequencies in the rows that were learned from.
4. **The model that is saved is learned again from all the rows,** with the same choices. It isn't one of the five that were
   tested. An arc that none of them had is marked *not tested*.

The **gain** is the drop in log-loss: how much more probability the model gives to the values that were there. Confident mistakes
cost most. Each column is predicted **from its parents** only, so evidence about other columns may help where the parents don't.

| Label | When |
|---|---|
| *Better*, *Worse* | at least 30 groups, and the range is wholly on one side of zero |
| *Not clear* | anything else. With 10 to 29 groups there is a range, and below 10 there is none |
| *No better* | the model found no parent for the column, so it predicts the overall frequencies |
| *Untested* | all the rows with a known value are in one group. The whole model is untested when no column has 20 such rows |

The range resamples whole groups, and is wider with more columns, so that many columns don't bring many chances of a false alarm.
More than 1,000 groups are first put together at random into 1,000 batches, which are resampled in their place.
The report also has the gain over the **one-row method**, a simpler one that looks at one linked row at a time.

## Which rows are a group

A group is a row of a table that points to no other table, with the rows that point to it, directly or through others.

- **When there are several such tables,** each column has its own groups: the fewest that are at least 30, because fewer and larger groups
  are the stricter test. If none has 30, it's the one with the most. Only groups with a known value of the column count.
- **A small lookup table is passed over.** When flights land at 40 airports in 3 countries, the countries would make only 3 groups. A table that gives
  fewer than 10 groups, however many rows it has itself, is left out of this choice, as if it weren't there, so the airports make the groups. This goes on down the links, as far as the column's own
  table, whose rows are then the groups. The learner still reads the lookup table, and its own columns are tested on its own rows.
- **What that means for the result:** it is about new airports *in the same 3 countries*, and says nothing about a fourth one. An effect of the country itself can look
  like an effect of one of its columns. So the report names each table that was passed over, and marks every arc from one: *tested only within the same 3 rows of Country*.
- **Two links to the same table are two ways to group.** A flight can be grouped by the airport it leaves from or by the one where it lands.
  On a tie, the first in the order of your links is taken. The report names the link.
- **Tables that point at each other or at themselves** can also make the groups: employees who are linked through their managers are one
  group. Only those links count for this, so two teams at the same airport stay apart. Such tables are never passed over: with one director above
  everybody, there is a single group, and the columns may be untested.
- **A row that points to a hidden row by another link** is hidden from learning too. It is scored in the round of its own group, so every row
  is scored once.

The choice uses the keys and which cells are empty, never a score. For each column, `report.json` has the links that lead to its groups (`path`), how
many groups there are, the share of the tested rows in the largest one, and how many rows each round learned from.

## What to know

- **Your tables have dates?** The hidden rows are still picked at random in this version, so the report says *Not tested on later rows* first. A
  model that predicts random days well may do worse on next month's.
- **Rows in different groups can share a row of another table.** Two flights that land at different airports may have had the same plane. The ranges can
  then be somewhat too narrow, and the report says so.
- **Empty cells aren't scored.** While learning, they are the state *missing*.
- **The list of a category's values comes from all your rows,** and nothing else does. A value that only hidden rows have would otherwise have
  probability zero. The overall frequencies use the same list.
- **An arc isn't a cause.** It says that one column helps to predict another in your data.

## `report.json`

```json
{"format": "mebn-learning/own-data-report/1", "seed": 0, "max_parents": 2,
 "check": {"rows_left_out": 0, "links_not_used": []},
 "score": "from-parents", "level": 99.2857,
 "columns": [{"column": "Object.ObjectType", "label": "better", "rows": 400, "groups": 60,
              "group_of": ["Region"], "path": ["Object.Location"], "other_paths": 0, "largest_group": 0.0325, "passed_over": [],
              "learned_from": [322, 317, 320, 313, 328],
              "parents": {"mean": 0.332076, "low": 0.241233, "high": 0.421676},
              "over_one_row": {"mean": 0.002714, "low": -0.006516, "high": 0.012367}}],
 "arcs": [{"parent": "Region.TerrainType", "links": ["Report.ReportedRegion"], "child": "Report.GISReport", "tested": true, "within": null}],
 "date_columns": [],
 "says": {"headline": "It predicts 5 of your 7 columns better …", "notes": ["…"]}}
```

`label` is `better`, `worse`, `not-clear`, `no-better` or `untested`. `low` and `high` are `null` below 10 groups. `level` is the range's, in
percent. `score` says what the gain is measured on. `parents` and `over_one_row` are missing when no row was tested.
`passed_over` lists the lookup tables that didn't make the groups, such as `{"table": "Country", "rows": 3}`, and an arc from one of them has it as `within`.
`rows` counts the rows that the column's known values lead to, so it is 3 also when the table lists 200 countries.
