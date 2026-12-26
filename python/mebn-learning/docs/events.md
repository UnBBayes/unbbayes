# Progress events

`mebn-learning e2e` and [`learn-data`](learn-data.md) tell another program how far they are, one JSON object a line. The MEBN Learning window will read
them ([#3017](https://github.com/UnBBayes/unbbayes/issues/3017)); any other program can too.

- **While it runs:** with `--progress json`, on standard error. Without it, nothing is shown.
- **Afterwards:** in `events.jsonl` in the run folder, always. A run that is refused before its folder exists leaves none.

```json
{"v": 1, "event": "step", "step": "learn", "state": "running"}
{"v": 1, "event": "step", "step": "learn", "state": "done", "seconds": 0.01, "detail": {"arcs": 6}}
{"v": 1, "event": "step", "step": "compare", "state": "running", "detail": {"question": 3, "of": 5}}
{"v": 1, "event": "run", "state": "failed", "step": "check", "exit": 2, "reason": "java-not-found"}
```

`mebn-learning learn` has `--progress json` too, with the steps `estimate` and `learn`. It has no run folder, so its events are only shown.

Standard error also has the program's messages for people. A line that isn't a JSON object with `"v": 1` is one of them.

## The steps

Each step gives `running`, then `done` with its `seconds`. A step that can say how far it is gives `running` again, with
a `detail`. In a run that was continued, a step that was already finished gives only `kept`, with its `detail` from then. `detail` may gain fields, so ignore the ones you don't know.

| step | `detail` when done |
|---|---|
| `check` (the inputs and Java) | – |
| `copy` | – |
| `sample` | `ground_nodes`, `sampled_nodes` |
| `import` | `tables`, `rows`, `columns` |
| `estimate` (in `learn` and `learn-data`) | `max_parents`, `learnings`, `over` (the limits that would be passed: `time`, `memory`) and `parents`: for `2`, `3` and the chosen number, the `sets`, `seconds` and `bytes`, and `jobs`: how many processes learn at once. `seconds` and `bytes` are those of all of them together. `over_with` has the limits that each of these numbers would pass, and `computer_memory` the computer's memory in bytes, or `null`. In `learn-data`, `most_common_links` counts the pairs of a link and a column at its end where [the most common value](learn-data.md#the-most-common-value) can be tried, also when it is turned off. `seconds` is `null` when the memory is over its limit, because nothing is timed then ([estimate.md](estimate.md)) |
| `learn` | `arcs`. While the command `learn` runs: `column`, `of`, `seconds_left` |
| `export` | – |
| `record` | – |
| `compare` | `recovered` arcs, `of` the original's arcs that can be learned. While it runs: `question`, `of` |

`learn-data` has eight steps:

| step | `detail` when done |
|---|---|
| `check` (your tables, the choices and Java) | `tables`, `rows`, `columns` |
| `estimate` | as in `learn`; `learnings` has a number for each column: once for the saved model, and the parts of the rows that the rounds and the random halves learn from, and once with the column order reversed |
| `import` | – |
| `test` | –. While it runs: `round`, `of` (5 for each table that makes groups, or 6 with [dates](learn-data.md#when-your-tables-have-dates)), `seconds_left`, which counts the steps after it too |
| `learn` | `arcs` |
| `export` | – |
| `halves` | –. While it runs: `half`, `of` (20, and 20 more for each shared table), `seconds_left` |
| `report` | `better`, the number of columns that are predicted better |

[`describe`](e2e.md#before-a-run) has one step, `describe`. When done, its `detail` is the description.

`check-data` has one step, `check`. While it reads: `table`, its `number` from 1, and `of`. When done: `tables`, `rows` and `ready`, which is
`false` when something is left to settle. The last event is `done` then too, with exit code 2. These events are only shown: its folder has no `events.jsonl`.

## The last event

| `state` | also has |
|---|---|
| `done` | – |
| `failed` | `step`, `exit` (the exit code) and `reason` |
| `cancelled` | `step`, the one it stopped in |

**A continued run** ([e2e.md](e2e.md#going-on-after-a-stop)) adds its events to the same `events.jsonl`, after `{"v": 1, "event": "run", "state": "continued"}`. So the
file can have several `run` events, and only its last line says how the run ended. If that line isn't `done`, `failed` or `cancelled`, the run was killed or is still
going. A line cut short by a kill stays, so skip what isn't a JSON object.

| `reason` | when |
|---|---|
| `java-not-found` | there is no Java on the `PATH`, `--java` names none, or what is there doesn't start |
| `java-side-missing` | the Java side (the bridge jar) is missing, damaged or older than this `mebn-learning`: run `mebn-learning setup-java` |
| `bad-input` | an input is missing or can't be read, or the run folder isn't empty |
| `not-ready` | `learn-data` only: your tables have something to settle first; the message lists it |
| `date-to-pick` | `learn-data` only: several columns have dates, and `--date` must say which one orders the rows; the message lists them |
| `cannot-continue` | the folder's run isn't the same one, a file of it was changed, or it has no `state.json`; nothing in the folder changed |
| `cannot-write` | a file of the run can't be written, or can't be read back |
| `over-limit` | learning would pass a limit of time or memory (`over` in the step `estimate`), and nobody said to go ahead. Exit code 5; `--go-ahead` gives the answer in advance |
| `step-failed` | the step failed; if it is a Java step, its log is in `logs/` |
| `unexpected-error` | a defect in the program; the exit code is 1 |

The events hold no path and no message, because a run folder is made to be shared.

## Cancelling

Ctrl+C, or a request to end the process (`SIGTERM`), stops the run and the Java it started. The exit code is 130, and the
run folder keeps what was finished.

**A run whose last line isn't one of those was killed.** That is always so on Windows when another program ends it, because Windows has no
such request.

## When the program that started the run is gone

A window or another program can start `mebn-learning` so that nothing goes on without it (#3994):

- Set the environment variable `MEBN_LEARNING_ENDS_WITH_INPUT` to `1`, start the program with a pipe as its standard input, and keep that
  pipe open until the program has ended. Send nothing.
- When the starter ends, also by force, the system closes the pipe. The run and its Java then stop as after a cancel, on every system. If the
  program can't stop by itself, it ends by force after 5 seconds.
- The variable isn't passed on to the programs that `mebn-learning` starts.

UnBBayes' window does this from MEBN Learning 0.4.0 on. Without the variable nothing changes: a run in a terminal, in the background or
behind a pipe goes on when its input ends.
