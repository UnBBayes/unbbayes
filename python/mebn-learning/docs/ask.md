# Ask about one row of your tables (`ask`)

`mebn-learning ask` answers a question such as *what type is object 194?* with a theory learned from your tables. UnBBayes
calculates the answer. New in 0.3.0 ([#3015](https://github.com/UnBBayes/unbbayes/issues/3015)).

```bash
uv run mebn-learning import docs/evidence/design-0.3.0-pictures/vehicle-400 tables
uv run mebn-learning learn tables --out learned --aggregators VALUE,ANY
uv run mebn-learning setup-java
uv run mebn-learning ask tables learned/theory.json --node Object.ObjectType --row 194 \
  --observe Region.TerrainType,Region.Weather,Report.GISReport,Report.ImageTypeReport --out answer.json
```

It prints one line, and `answer.json` has the details:

```
Object.ObjectType of Objectx194: NonVehicle: 0.0087, Tracked: 0.9728, Wheeled: 0.0185 (calculated exactly from the learned model)
```

| option | what it is |
|---|---|
| `--node` | the column to ask about, as `Table.Column` |
| `--key` | the row, by its own key in your tables. For a key of several columns, give `--key` once for each, in the key's order: `--key JFK --key 2` |
| `--row` | or the row by its number in the data folder's table, from 0 |
| `--observe` | the columns whose values are known, with commas between them; `""` for none. Without it, every column is known |
| `--known` | a file with single values to leave out or to change: see [What if](#what-if) |
| `--before` | also give the answer when only the links are known |
| `--max-rows` | use at most this many rows |
| `--list` | ask nothing, and write what is known near the row: see [What is known](#what-is-known-near-a-row) |
| `--out` | the answer file, or the list |
| `--classpath`, `--java` | as for [`query`](export-mtheory.md) |

The value you ask about is never given to the model, also when its column is in `--observe`.

**Use `--key` with your own tables.** [`check-data`](own-data.md) can leave rows out, and then the row numbers aren't those of your file:

```bash
uv run mebn-learning check-data docs/evidence/design-0.3.0-pictures/vehicle-400 run
uv run mebn-learning learn run/data --out learned --aggregators VALUE,ANY
uv run mebn-learning ask run/data learned/theory.json --node Object.ObjectType --key 0:o195 \
  --observe Region.TerrainType,Region.Weather,Report.GISReport,Report.ImageTypeReport --out answer.json
```

```
Object.ObjectType of id 0:o195: NonVehicle: 0.0087, Tracked: 0.9728, Wheeled: 0.0185 (calculated exactly from the learned model)
```

Keys are compared [as `check-data` compares them](own-data.md#how-keys-are-compared). `import` doesn't write them, so `--key` doesn't work on its folders.
It never leaves a row out, so there `--row 0` is the first row of your file.

## The answer file

```json
{"schema": "mebn-learning/answer/1",
 "node": "Object.ObjectType", "entity": "Objectx194", "row": 194, "key": {"id": "0:o195"},
 "states": ["NonVehicle", "Tracked", "Wheeled"],
 "probabilities": [0.0087, 0.9728, 0.0185],
 "calculation": "exact",
 "rows": {"used": 3, "left_out": 0},
 "known": [{"node": "Region.TerrainType", "entity": "Regionx0", "row": 0, "key": {"id": "0:r1"}, "state": "VeryRough", "state_number": 2},
           {"node": "Report.ImageTypeReport", "entity": "Reportx194", "row": 194, "key": {"id": "0:p195"}, "state": "Tracked", "state_number": 1}],
 "warnings": [], "context_failures": [],
 "in_tables": {"state": "Tracked", "state_number": 1},
 "other": {},
 "cases": [{"node": "Object.ObjectType", "values": 1, "cases": 226, "low": false,
            "when": [{"node": "Region.TerrainType", "link": "~Report.ReportedObject . Report.ReportedRegion", "is": "none", "state": "Road"}]},
           {"node": "Report.ImageTypeReport", "values": 1, "cases": 200, "low": false,
            "when": [{"node": "Object.ObjectType", "link": "Report.ReportedObject", "is": "is", "state": "Tracked"}]}],
 "before": {"probabilities": [0.0978, 0.4788, 0.4234], "calculation": "exact", "rows": {"used": 2, "left_out": 0}}}
```

The answer to the question with `--key` above. `import` gives the same one with every `key` as `null`.

- `key` is the row's own key, column by column, and `null` when the data folder doesn't have it. `entity` is the row's name in UnBBayes, and `row` its number.
- **A group of numbers** is named in words, such as `711 to 1,076`. When the node has numbers, `limits` has the limits of each of its `states`, more than `over` and not more than
  `up_to`: `{"over": 711.0, "up_to": 1076.0}`. An open side is `null`, and so is the entry of `missing`. A known value has its own `limits`. They are rounded as in the report, and a new number is compared with these.
- **The words and the number of a state.** `state` is what the tables call it, and `state_number` its place among the states of its column, from 0. Two states can have the same
  words, for example a value called *other* beside the state for rare values, so `--known` takes the number.
- **The cell itself.** A number is only known by its group, and a rare value only as *other*. For such a column, `cell` has what your table says (`null`: it's empty). Only `check-data` and
  `learn-data` write the file for it, `cells.json`. It has the exact numbers of the columns that are learned, so see [what to know before you share a run folder](own-data.md#what-it-writes).
- `in_tables` is what your tables have for the value you ask about. The model isn't told.
- `other` has, for each column here with rare values in one state, how many `different` values there are and their names, the most frequent first (at most 100). `state_number` says which state it is.
- `cases` says how many rows of your tables the numbers behind the answer were learned from: see [The cases behind an answer](#the-cases-behind-an-answer).
- `before` is only there with `--before`. When that question has no answer, it is `{"no_answer": "…"}` with the reason, and the answer itself stands.
- `calculation` is `exact` or `approximate`. It is `approximate` exactly when `rows.left_out` isn't 0.
- `known` lists the known values that the answer rests on. The others can't change it.
- `rows.used` counts the rows that UnBBayes gets. It can be smaller than the number of rows in `known`: see below.
- *Exact* is about the calculation. How good the learned theory is, is another question.

## What is known near a row

`--list` writes the known values near the row, for a program that shows them before it asks. It needs no Java.

```bash
uv run mebn-learning ask run/data learned/theory.json --node Object.ObjectType --key 0:o195 --list --out known.json
```

The file has the `schema` `mebn-learning/known/1`, the row and its `in_tables` as above, and:

- `known`: the values that the answer would rest on, and the others in the same rows. `used` is true for the first. `left_out` is true for a value that isn't given to the
  model, because you left it out or because `--observe` doesn't name its column.
- `columns`: for each column in the list, its `states` in order, and their `limits` when it has groups of numbers;
- `other`, as in the answer.

**Leaving a value out can bring others in.** When the terrain of a region is known, a report about that terrain says nothing more. Without it, that report counts, and so do the other objects
of the region. So make the list again with the same `--known` file after each change.

## What if

`--known` takes a JSON file with single values. `state_number` is the state to use instead of the one in the tables, and `null` leaves the value out. `row` is the number in the data folder's
table, as in the list:

```json
[{"node": "Report.ImageTypeReport", "row": 194, "state_number": 2},
 {"node": "Region.TerrainType", "row": 0, "state_number": null}]
```

All other values are as in the tables, or as `--observe` says. In the answer, a value that you changed has `"changed": true`, and `in_tables` with what your tables say. Your tables don't
change. The value you ask about can't be in the file.

## The cases behind an answer

Each number in the model was learned from some rows of your tables. `cases` lists the lines of its tables that the answer comes from, the asked column's own first, on the assumption that the
**most likely answer** is true:

- `when` says which line: the linked value `is` this state, or a linked row has it (`some`), or no linked row has it (`none`), or it is the `most` common value of the linked rows, or there is no linked row (`empty`, and `state` is `null`). `link` is the path to those rows; `~` goes from a row to the
  rows that point at it.
- `cases` is how many rows it was learned from, and `low` is true below the theory's `min_support`, usually 20.
- `values` is how many values near the row are read from this line.
- **`cases` is `null`** when the line depends on a value that isn't known.
- A known value that says nothing about the answer isn't there.

`cases` itself is `null` for a theory without these counts.

## Which rows

A question carries every link of its rows, and only the rows that can change the answer:

- the rows that the learned links join to the asked row, directly or through other rows;
- up to the known values that stop their influence. When the type of an object is known, for example, its other reports say nothing
  more about one of its reports.

The answer is the same as with all rows. A row that only stands between two others, or that a used row points to, is given with its
links, because UnBBayes needs it to follow a link. It isn't counted in `rows`.

**Known rows that change nothing over a link stay out.** Take *is any flight of this airport late?* with 200 flights. When you know that
none is late, the answer to that is *no*, with or without those flights in the question. When you know that some are late, one of them is
enough. So UnBBayes gets at most one of the 200, and the answer is still exact. All 200 are in `known`, because the answer would change
if one of them weren't known. A known row stays in when something else needs it: a flight that isn't late can say something about its airline.

## When a question is too large

UnBBayes builds a table over the rows that one row depends on, except the known ones that change nothing. *Is any flight of this airport
late?* over 20 flights that you don't know about has more cells than 4 GB of memory for Java allows. `ask` then leaves rows out, the farthest first, and only rows that nothing depends on. The same
happens with `--max-rows`. Such an answer is `approximate`, and the number of linked rows it leaves out is beside it. Don't use it to
measure how good a theory is.

A row that another row depends on is never left out: without the one late flight, the answer would be that of an airport where no
flight is late. When the question is still too large, there is **no answer**. The error names the link:

```
mebn-learning: error: no answer: the question is too large. Airport.Busy of code JFK depends on Flight.Late in 20 linked rows (through Flight.airport). UnBBayes said: …
```

Rows are left out only when UnBBayes says that the question is too large. When it can't build it for another reason, there is no answer, and
the error gives that reason.

More memory for Java helps a little (`JAVA_TOOL_OPTIONS=-Xmx8g`): each doubling allows one more row with two states.

## Stopping it

Ctrl+C, or a request to end the program (SIGTERM), also stops the Java that `ask` started. The exit code is 130, and there is no answer file.

## Every answer is checked

UnBBayes' tables hold single-precision numbers. Many findings that pull opposite ways can leave them with a wrong answer that looks
normal. So the numbers in the answer file come from a second calculation in logarithms on the same network. When that can't run, there
is an error with the reason and no answer.

## Limits

- A theory that `learn` made with the *most common value* of linked rows (`MODE`) is refused, because its tables can be too large for UnBBayes
  ([export-mtheory.md](export-mtheory.md)). Learn with `--aggregators VALUE,ANY`. A model of `learn-data` uses it only where it fits, and can be asked.
- `theory.json` must have been learned from the same tables, links and columns; another one is refused.
- The states have the names in the data folder's `labels.json`, which `import` writes. Without that file, a state is its number.
  Groups of numbers are in words when `check-data` or `learn-data` wrote the folder. `import` doesn't write `groups.json`, so its folders give the names in `labels.json`, such as `(711, 1076]`.
- It answers one question per call, in about a second.
