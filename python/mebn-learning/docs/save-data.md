# Your rows in the MEBN editor (`save-data`)

`learn-data` saves a model that UnBBayes opens, but the model alone knows none of your rows. `save-data` (0.5.0) writes them for it. Then you can ask
about your rows in the MEBN editor.

```bash
mebn-learning save-data my-run my-rows.plm
```

`my-run` is the folder of a finished [`learn-data`](learn-data.md) run. This needs no Java. In UnBBayes:

1. Open `my-run/learned/learned.ubf`.
2. Choose **Load Knowledge Base** and pick `my-rows.plm`.
3. Ask about a node and a row.

**These are your rows.** Look through the file before you share it. Its first lines say what it has.

## What is in the file

- **Every row** of the tables that you learned from, by its key, and **every link**.
- **Every value** of the learned columns. A [column of numbers](export-mtheory.md#columns-of-numbers) is saved with the number itself, if it is a number in the model.
- **An empty cell is there as `missing`,** because the model learned it as a value of its own.
- **A rare value is there as `other`.** The first lines say which values that can be.

Not in it: columns that you didn't learn, and rows that the check left out.

## Ask about a value that is known

The editor takes what it knows as certain: the rent of house 7 is *high* with 100 %, because the file says so. To see what the model would have
said, take that one finding out first. The same goes for an empty cell, which is there as *missing*. Then the answer is the same as that of
[`ask`](ask.md), which leaves the asked value out by itself.

## The names of the rows

A row is called what its key says, such as `N10156`, `ST 5` or `São Paulo`. A key of several columns has a comma between its parts: `EWR, 2013-01-01 05:00:00`.
In two cases, **all rows of a table get the table before their name**, and the command and the first lines of the file say so:

- A name of the table is in another table too, such as house `7` and town `7`. The rows are then `House 7`, `House 8` and `Town 7`.
- A name of the table is one that UnBBayes can't use: a word it has for itself, such as `type`, `true` or `Unknown`, a name with `$` in front, or one with a `#`
  or a `?` in it. These two signs become `_`: `a#7` is `House a_7`. So does a `$` at the start of the table's own name.

UnBBayes doesn't tell capitals from small letters in a name. So of two rows `a7` and `A7`, the second one is `A7 (2)`. The same goes for `Izmir` and `İzmir`. The first lines of the file list such rows.

A name with a space, an accent or a sign, or one that starts with a digit, needs **the MEBN plug-in 1.26.0 or later**. So does a model with numbers. The command says so.

## How many rows

The editor reads the whole file into memory and looks through it for each question. These are times from two example models, with 1 GB of memory, on an
Apple computer that was busy with other work:

| Rows in all tables | Opening the file | One question |
|---|---|---|
| 3,000 | about 2 seconds | 3 to 5 seconds |
| 10,000 | about 8 seconds | 20 to 50 seconds; up to 3½ minutes with 8 more columns |
| 20,000 | about 20 seconds | about a minute in one model; the other one failed |

So `save-data` stops at more than **10,000 rows**. `--all-rows` writes the file all the same. With larger tables, use [`ask`](ask.md): it takes only the rows
that matter for a question, and in one of these models it answered in about a second with 20,000 rows.
