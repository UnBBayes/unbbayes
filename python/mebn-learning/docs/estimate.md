# How long learning will take

`mebn-learning learn` says it before it starts, for 2 and for 3 parents (#3030). With 3 parents, learning can take many times as long as with 2.

```bash
uv run mebn-learning learn /tmp/run/data --estimate-only          # the numbers, and nothing is learned
uv run mebn-learning learn /tmp/run/data --max-parents 3          # asks first when it will pass a limit
uv run mebn-learning learn /tmp/run/data --max-parents 3 --go-ahead   # the answer, given in advance
```

```text
With 2 parents: 15,111 sets of parents to check, less than a minute, about 8 MB of memory
With 3 parents: 262,510 sets of parents to check, less than a minute, about 139 MB of memory
```

## The limits

It asks before learning when that would take more than **10 minutes**, or need more than **half of the computer's memory**. These two numbers were
chosen, not measured; `--limit-minutes` and `--limit-memory` (a share, such as `0.7`) change them. Without a terminal, or with `--progress json`,
it can't ask: it stops with exit code 5 and says which limit it is. It never changes 3 parents to 2 by itself. On a system that
doesn't say how much memory it has, only the time is checked.

**The memory is checked first.** Timing a few sets needs some of the memory that learning needs. So when the memory is over its limit, nothing is timed,
and the message says so. At a terminal, after a *yes*, the time is measured, and it asks again if that is over its limit too.

**[`learn-data`](learn-data.md) says it too,** with the same limits. `learn-data TABLES --estimate-only` says only that, and writes nothing. It learns each column 27 times or more: in five rounds that test it, from about 80% of the
rows; on 20 random halves; once for the saved model; and once with the column order reversed. A column that may depend on one with other groups is also learned in the five rounds of those. The time counts all of them, preparing the tables again each time, and the one-row method. Learning from half of the rows takes more than half as long, up to nearly the same when there are few. The time leaves out what isn't known
before the arcs are: learning a column again without one of them, and halves of the tables that many rows share. The memory is that of one
learning and 200 bytes for each cell of your tables, to prepare them. In the measured tables that took 56 to 186.

On one Mac with other programs running (2026-12-24), estimated and real seconds for the steps that test and learn, with made-up tables:

| Columns | Rows | Most parents | Estimated | Real |
|---:|---:|---:|---:|---:|
| 40 | 20,000 | 2 | 32 | 36 |
| 10 | 300,000 | 2 | 118 | 88 |
| 60 | 2,000 | 3 | 36 | 41 |

## How it is worked out

- **The sets are counted, exactly.** The learner scores every set of at most 2 or 3 parents, with every aggregator and subclass condition. How many there
  are follows from the columns, their order and the links, so counting them takes no learning. A test compares the count with the sets scored.
- **The time of a set is measured on your computer.** The learner counts many sets at once: all that share their subclass condition and all parents but the
  last two (#3031). For each column, up to 40 sets of 2 and of 3 parents are drawn at random, for about 0.01 seconds each size. The learner's own code
  counts each one together with its neighbours, and the set gets its share of the time. Listing the sets and computing their probabilities is timed once.
- **The memory comes from a formula.** One column is learned at a time, so the column that needs most counts. It adds up:
  - **the sets of the column:** 240 bytes a set, plus 1 for each candidate link;
  - **the rows:** 2 bytes a row for each candidate link and aggregator, 4 for each of its states but one, 64 more a row while sets are counted, the
    counts for one link, and which rows each path of links leads to. The paths are kept until the last column. The candidates are counted in blocks of up
    to 128 columns, one number of states at a time, and each block counts as the largest;
  - **what was freed, but the process still has:** 80 bytes for every set of the columns before, and 15% more for the rows. Learning doesn't hold it, but
    other programs can't have it.
- **While it learns,** the time left is corrected by how long the finished columns really took.

It is not a promise. It leaves out the noisy-or candidate (`--noisy-or`), writing the files, and what other programs do to the computer meanwhile, so the time is
rounded down and called *at least*.

## Several at once

`learn` learns several columns at once, and `learn-data` several rounds and halves, each in a process of its own (#3031). **The result is the same byte for byte
with any number.** Without `--jobs`:

- **up to 4 processes,** and no more than the computer has cores;
- **one** when learning takes less than about 2 seconds, because starting the others takes 0.2 to 0.6 seconds;
- **only as many as the memory limit has room for,** also when `--jobs` asks for more. Each process is counted with about 60 MB for
  Python, two copies of the tables, and the memory of learning one column. With one process nothing is copied.

The numbers that it says before learning are those of all these processes together. The program that starts them, with its own copy of the tables, comes on top.
*Cancel*, an error, or the end of the program itself leaves none of them running.

Seconds on one Mac that other programs were using too (2026-12-24, the median of three runs). The numbers of jobs were set by hand, also where the program itself would
use one:

| What | 1 job | 2 | 4 | 8 |
|---|---:|---:|---:|---:|
| `learn`, 10 columns, 500 rows, 2 parents | 0.01 | 0.19 | 0.20 | 0.24 |
| `learn`, 12 columns, 100,000 rows, 2 parents | 0.19 | 0.45 | 0.78 | – |
| `learn`, the bundled example, 3 parents | 1.6 | 1.1 | 0.9 | 1.0 |
| `learn`, 60 columns, 2,000 rows, 3 parents | 1.4 | 1.0 | 0.9 | 1.4 |
| `learn`, 41 columns, 200,000 rows, 2 parents | 2.8 | 1.9 | 1.5 | 1.8 |
| `learn-data`, 2,000 rows in the largest table | 0.9 | 0.8 | 0.9 | 1.6 |
| `learn-data`, 20,000 rows | 6.2 | 3.7 | 2.5 | 2.6 |
| `learn-data`, 100,000 rows | 29.5 | 14.8 | 9.6 | 9.0 |

For `learn-data` these are the learning parts only, without Java and the files. 8 jobs were hardly ever faster than 4 and need about twice the memory, so 4 is the most
without `--jobs`.

## How good it is

On one Mac (2026-12-24), estimated and real seconds for learning once:

| Data | Parents | Sets | Estimated | Took |
|---|---:|---:|---:|---:|
| 20 columns, 20,000 rows | 3 | 6,194 | 0.17 | 0.19 |
| 12 columns, 100,000 rows | 3 | 792 | 0.22 | 0.23 |
| 60 columns, 2,000 rows | 3 | 523,684 | 0.95 | 1.11 |
| Generated, 4 tables with subclasses | 3 | 885,469 | 1.81 | 1.86 |
| The bundled example | 3 | 977,635 | 1.76 | 1.45 |

Below a tenth of a second it can be off by a third, which doesn't matter: it says *less than a minute*.

The memory that a process gained at its peak, every value with 3 states (2026-12-24, two or three runs each). `learn` always estimates first, so the last
column is what it needs:

| Data | Parents | Sets | Formula, MB | Mac: learning alone, MB | Mac: estimate, then learning, MB | Linux: both, MB |
|---|---:|---:|---:|---:|---:|---:|
| 41 columns, 200,000 rows | 2 | 11,520 | 116 | 120 to 123 | 137 to 145 | 121 |
| 41 columns, 1,000,000 rows | 2 | 11,520 | 576 | 529 to 544 | 622 to 637 | 509 |
| 12 columns, 1,000,000 rows | 3 | 792 | 242 | 191 to 198 | 204 to 206 | 178 |
| 60 columns, 2,000 rows | 3 | 523,684 | 51 | 18 to 25 | 21 to 22 | 13 |
| 100 columns, 2,000 rows | 3 | 4,087,974 | 372 | 354 to 365 | 358 to 359 | – |
| 4 linked tables, the largest with 1,000,000 rows | 2 | 1,159 | 538 | 495 to 498 | 580 to 586 | 345 |
| The same with 6 states | 2 | 2,413 | 1,049 | 924 to 927 | 1,123 to 1,137 | – |
| The same with 200,000 rows and more columns | 2 | 3,014 | 136 | 136 to 149 | 155 to 161 | 93 |
| The same with 200,000 rows and a subclass | 2 | 2,275 | 108 | 141 to 152 | 147 to 149 | 70 |
| The same with 20,000 rows | 3 | 26,334 | 17 | 22 to 27 | 30 to 31 | 11 |

So it can say two to three times as much as a small learning takes. With the estimate before it, learning took up to 11% more than the formula says in the
three tables that need over 500 MB, and up to 80% more in the small ones. The estimate asks for about as much memory as learning does, but on a Mac not all that it frees
is used again. On Linux (one run each, in Docker) it is, and nothing took more than 4% over the formula. It hasn't been measured on Windows.

The sets of a single column with 3 parents and few rows:

| Links of the column | Sets | Bytes a set | Formula |
|---:|---:|---:|---:|
| 60 | 36,051 | 292 | 300 |
| 100 | 166,751 | 320 | 340 |
| 150 | 562,626 | 372 to 376 | 390 |

## For a program

The step `estimate` of the [events](events.md) has the numbers. `estimate.json`, beside `theory.json`, has them for each column too, with the
seconds learning really took. Its times differ from run to run; `theory.json` and `report.md` don't.

In Python, `estimate.estimate(...)` takes the settings of `learn_theory`. `learnings` is how many times the caller will learn, for a command that also tests the model.
