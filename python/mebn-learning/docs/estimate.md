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

**[`learn-data`](learn-data.md) says it too,** with the same limits. It learns each column 27 times or more: in five rounds that test it, from about 80% of the
rows; on 20 random halves; once for the saved model; and once with the column order reversed. A column that may depend on one with other groups is also learned in the five rounds of those. The time counts all of them, preparing the tables again each time, and the one-row method. Learning from half of the rows takes more than half as long, up to nearly the same when there are few. The time leaves out what isn't known
before the arcs are: learning a column again without one of them, and halves of the tables that many rows share. The memory is that of one
learning and 200 bytes for each cell of your tables, to prepare them. In the measured tables that took 56 to 186.

On one Mac (2026-12-24), estimated and real seconds for the steps that test and learn, with made-up tables:

| Columns | Rows | Most parents | Estimated | Real |
|---:|---:|---:|---:|---:|
| 40 | 20,000 | 2 | 43 | 45 |
| 10 | 300,000 | 2 | 71 | 83 |
| 60 | 2,000 | 3 | 279 | 298 |

## How it is worked out

- **The sets are counted, exactly.** The learner scores every set of at most 2 or 3 parents, with every aggregator and subclass condition. How many there
  are follows from the columns, their order and the links, so counting them takes no learning. A test compares the count with the sets scored.
- **The time of a set is measured on your computer.** For each column, up to 40 sets drawn at random from the largest size are scored by the
  learner's own code, for about 0.05 seconds. The first sets would give too low a number, because small sets come first and are cheaper.
- **The memory comes from a formula.** One column is learned at a time, so the column that needs most counts. It adds up:
  - **the sets of the column:** 375 bytes a set, plus 9.7 for each candidate link;
  - **the rows:** 8 bytes a row for each candidate link and aggregator, 64 more a row while sets are scored, the counts for one link, and which rows each
    path of links leads to. The paths are kept until the last column;
  - **what was freed, but the process still has:** 420 bytes for every set of the columns before, and a quarter more for the rows. Each column needs
    arrays of other sizes than the one before, so little of the freed memory is used again. Learning doesn't hold it, but other programs can't have it.
- **While it learns,** the time left is corrected by how long the finished columns really took.

It is not a promise. It leaves out the noisy-or candidate (`--noisy-or`), writing the files, and what other programs do to the computer meanwhile, so the time is
rounded down and called *at least*.

## How good it is

On one Mac (2026-12-23), estimated and real seconds for learning once. A set has become cheaper since (#3031); the estimate follows, because it times
the same code:

| Data | Parents | Sets | Estimated | Took |
|---|---:|---:|---:|---:|
| 20 columns, 20,000 rows | 3 | 6,194 | 0.43 | 0.43 |
| 12 columns, 100,000 rows | 3 | 792 | 0.29 | 0.28 |
| `financial-like`, 21 columns in several tables | 3 | 262,510 | 2.46 | 2.43 |
| Generated, 4 tables with subclasses | 3 | 885,469 | 9.27 | 9.07 |
| 60 columns, 2,000 rows | 3 | 523,684 | 7.35 | 7.65 |

Below a tenth of a second it can be off by a third, which doesn't matter: it says *less than a minute*.

The memory that a process gained at its peak in one whole learning, every value with 3 states (2026-12-24, one or two runs each):

| Data | Parents | Sets | Formula, MB | Gained, MB |
|---|---:|---:|---:|---:|
| 41 columns, 200,000 rows | 2 | 11,520 | 110 | 115 to 156 |
| 41 columns, 1,000,000 rows | 2 | 11,520 | 530 | 368 |
| 12 columns, 1,000,000 rows | 3 | 792 | 235 | 134 |
| 60 columns, 2,000 rows | 3 | 523,684 | 239 | 207 to 211 |
| 100 columns, 2,000 rows | 3 | 4,087,974 | 1,868 | 1,166 to 1,422 |
| 4 linked tables, the largest with 1,000,000 rows | 2 | 1,159 | 458 | 460 |
| The same with 6 states | 2 | 2,413 | 609 | 596 to 609 |
| The same with 200,000 rows and more columns | 2 | 3,014 | 117 | 111 to 138 |
| The same with 20,000 rows | 3 | 26,334 | 24 | 16 to 18 |
| `financial-like`, 21 columns in several tables | 3 | 262,510 | 124 | 69 to 72 |

So it can say up to about twice as much as learning takes, and it was once 30% too low. Freed memory is what makes it uncertain, and it can differ on Windows
and Linux, where it hasn't been measured.

The sets of a single column with 3 parents and few rows:

| Links of the column | Sets | Bytes a set | Formula |
|---:|---:|---:|---:|
| 60 | 36,051 | 944 | 957 |
| 100 | 166,751 | 1,345 to 1,367 | 1,345 |
| 150 | 562,626 | 1,827 to 1,830 | 1,830 |

The scored sets alone take 157 to 247 bytes each. The rest is needed for a moment, when their probabilities are computed.

## For a program

The step `estimate` of the [events](events.md) has the numbers. `estimate.json`, beside `theory.json`, has them for each column too, with the
seconds learning really took. Its times differ from run to run; `theory.json` and `report.md` don't.

In Python, `estimate.estimate(...)` takes the settings of `learn_theory`. `learnings` is how many times the caller will learn, for a command that also tests the model.
