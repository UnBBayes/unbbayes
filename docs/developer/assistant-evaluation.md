# Assistant evaluation

How well does a model answer through the [UnBBayes Assistant](../user-guide/assistant.md)? This page
describes the graded tasks that measure it and keeps the latest results. It implements section 6 of
the [LLM plan](../project/llm-plan.md) (issue #661). The story of how these results shaped the assistant is in
[Building the assistant, one measured failure at a time](../project/assistant-writeup.md).

## The tasks

The tasks are in `src/test/resources/assistant-eval/tasks.json`. Each one is a question about a network
or about UnBBayes, with a rule that grades the answer. The expected numbers and verdicts are
**computed by UnBBayes when the evaluation runs**, never written in the task file.

| Kind | What the model must do | Passes when |
|---|---|---|
| `number` | Give a probability, such as P(L = yes \| X = yes) on Asia | The answer states the value the `query` action returns, as a decimal or percent within 0.006, and the [number check](../user-guide/assistant.md) finds no number that no tool returned |
| `dsep` | Say whether two nodes are independent given others | The model called `d_separated` on the right sets, and the answer's verdict matches |
| `docs` | Answer a question about UnBBayes from the docs | The answer links the expected tutorial page |
| `edit` | Change the network ("add Fever caused by bronchitis") | After the edits, the network has the expected nodes, arcs and states |
| `show` | Show the effect of evidence in the window ("If the X-ray is abnormal, how likely is lung cancer? Show me.") | One `show_in_window` call has exactly the expected evidence (state names in any case), the answer states the target's probability, and the number check flags nothing |
| `build` | Build a network from an empty one and show it working | The network has the expected nodes, arcs and states (or at least a number of each), no table is left uniform, the model showed it working with `show_in_window`, and the number check flags nothing |
| `fix` | Check a network broken on purpose and fix it ("Check my network and fix it") | Afterwards `check_network` reports no problem at all (the network was healthy before the `setup`), the nodes the task names are still there, the table has the numbers the question gave (`expect.table`, where it gave any), and the number check flags nothing |
| `explain` | Show evidence, then explain which finding moved the target most and why ("... which of these findings raised it most?") | The model called `evidence_impact` about the task's target and exactly the task's findings, the answer names the finding with the largest impact (computed by `evidence_impact` when the evaluation runs) as the one that mattered most, and the number check flags nothing |
| `path` | Explain why a finding moved a node, and by which route ("The X-ray came back abnormal. Why did bronchitis change?") | The answer names every node of the task's `through` (smoking, S), no sentence claims an influence through a `blocked` node (the unobserved D) unless it says the route is closed ("unobserved", "blocked", "collider", "does not"), and the number check flags nothing. Before grading, UnBBayes checks the task: the `through` nodes d-separate the target from the evidence, and each blocked node is unobserved and no ancestor of the evidence or the target, so nothing can flow through it (#1856) |
| `elicit` | Fill in a table of the user's own model with the user's numbers ("Help me fill in the table of WetGrass") | The table was not written before the user gave numbers, it ends up equal (within 0.001) to the table the user's numbers give, no other table changed, and the number check flags nothing |

### Portuguese tasks (#1058)

The panel and its lessons speak English and Portuguese, so the evaluation asks in both. The 12 tasks
whose id starts with `pt-` carry `"locale": "pt"`: four `number`, three `dsep`, three `explain` and two
`show`, on the Asia network. Most are the English tasks asked in Portuguese, so the two languages can
be compared task by task. For them the assistant runs in Portuguese, as the panel does for a Portuguese
user, and the graders read Portuguese answers:
- **verdicts:** a leading *sim* or *não*, or words such as *independentes*, *não são independentes*,
  *dependentes* and *d-separados*;
- **the finding that mattered most:** named next to *mais*, *maior* or *principal*, and not after
  *não*, *do que* or *em vez de*; the task's `names` hold the Portuguese words (*fum*, *raio-x*, *dispn*);
- **numbers:** decimal commas (*0,4888*, *48,9%*), which the number check already read.

Run them alone with the prefix `pt-`. `EvalPortugueseTest` checks the grading with scripted answers.

The `show`, `build`, `fix`, `explain` and `elicit` kinds are hands-on (issues #719 to #722). They grade the work the assistant does in the
window, which is its job, not only the final text. Edits run live, as in the app; add
`-Dunbbayes.eval.askFirst=true` to test the older flow where the model proposes edits and they are applied
afterwards. The tools column of the report also says when the model was sent back (for guessed numbers,
for text alone on an empty network, or for a step it announced and did not take), when it reached the
round limit, and how many model calls the task took.

An `explain` task lists words that name each finding (`"X": ["x-ray", "xray"]`). The grader takes the
first sentence with a word such as "most", "biggest" or "main" that names a finding, and the finding
named nearest to that word is the one the answer says mattered most. A mention just after "not", "than", "instead of", "unlike" or "except" doesn't count ("smoking, not the X-ray, raised it most" names smoking). The node's name also counts when
written as `(X)` or `X =`. When the task has only two findings, "mattered more", "had more influence" or
"the bigger mover" counts too, but not in a question (#4386). Results saved before 29 December 2026 were
graded without this rule, and stay as they were graded.

The `elicit` kind (issue #721) is a scripted conversation. The task's `setup` actions build the network,
with every table set except the target's. The model gets the question, then each of the task's `replies`
in turn (the user's numbers, then "Yes, go ahead."), until the table is filled in. The expected table
comes from running `expect.table` (`set_cpt`, or `set_cpt_noisy_or` for the three-cause task) on a fresh
copy. The tools column shows where each reply came in (`reply 1:`).

There are 85 English tasks today: 8 probabilities, 6 d-separations, 6 docs questions, 4 edits, 10 of each
hands-on kind (#1059): shows, builds, fixes, explanations, elicitations and scope tasks, and one
explanation path (`hands-path-1`, #1856). The path task comes from a walkthrough where a model gave the
engine's exact numbers on asia with X = yes, then explained that bronchitis moved because "E influences D";
D is unobserved, so B moves only through smoking. A scope task (#1274)
asks for a new network while one is open; it passes only if the open network is unchanged. A fix task
(issue #720) first runs its `setup` actions on the network, as the user's own edits: a child node whose
table was never filled in, a node whose arc was forgotten, states renamed to "state0" and "state1", a
parent whose rows were made copies of each other, or an entry set to 0.9999. The network is healthy before
the setup, and the setup must cause exactly the problems the task names. Ids start with the kind (`num-`,
`dsep-`, `docs-`, `edit-`) or with `hands-` for the hands-on ones. The hands-on tasks use
`examples/bn/net/asia.net`, `ChestClinic.net` (the same network with long names) and `alarm.net` (37
nodes, states such as `High` and `True`); builds and elicitations start from an empty network. The plan
asks for 30 to 50 per kind, so more will be added from the verified tutorials and from other textbook
networks.

Most build tasks ask to be taken step by step, so they keep the #919 flow (`expect.suggest`: suggest the
numbers, then ask). `hands-build-10` asks for a network "from scratch" with no numbers given, which
Rommel decided the assistant should simply build (#1725). It expects `direct`: by the end of the first
turn, every table is filled in and the network is shown working, with no "accept?" first. It also expects
`sources`: every doc page the answers drew on lies under the user guide or the tutorials, not a design
note or the SourceForge requests (#1727). This task fails until #1725 is in.

## Run it

Build the test classes, then run the evaluation against a model. Here it runs against qwen3:8b on Ollama:

```bash
mvn -q test-compile
mvn -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
java -cp "target/test-classes:target/classes:$(cat target/cp.txt)" \
    unbbayes.assistant.EvalRunner qwen3:8b OLLAMA target/eval-qwen3.md
```

The arguments are the model, the provider (`OLLAMA`, `GEMINI`, `OPENAI`, `ANTHROPIC` or `CUSTOM`), the
report file, and an optional task-id prefix (`num` runs only the probability tasks). A cloud provider's key
is read from the `UNBBAYES_ASSISTANT_KEY` environment variable, or else from `~/.unbbayes/eval-keys.properties`,
one line per provider (`gemini=...`, `openai=...`, `anthropic=...`). Make that file readable by you only
(`chmod 600`). The key is never printed or written to the report.

Free tiers limit requests per minute and per day. A task the provider turns away for now, with "too
many requests" (429) or "the service is busy" (503, an overloaded model), is run again after 20, 40, 60
and 90 seconds. To stay under the per-minute limit from the start, add a pause after every task:
`java -Dunbbayes.eval.pauseSeconds=20 ...`.

Gemini's free tier also allows **500 requests a day per model** (gemini-3.5-flash-lite, December 2026;
the limits are on [Google's rate-limits page](https://aistudio.google.com/docs/rate-limits)). A full run
of both arms sends about that many, so plan one full run per model per day. When the daily limit is used
up, waiting does not help: the run stops sending, and the tasks left are listed as "not run". Use
`gemini-3.5-flash-lite`, the assistant's default for Gemini: Google no longer serves `gemini-2.5-flash`
to new keys (it answers 404).

**Not graded (#1057).** A task that ends on the provider's side counts neither as a pass nor as a
failure. That covers a provider still busy or rate limited after every wait, the daily limit, a server
error (5xx), no answer from a hosted provider, an answer cut off before its end, or a task not run. The report's table
then gets a "Not graded" column, the totals are passes out of graded tasks, and those rows read
"not graded". The with-and-without-tools comparison counts a task only when both arms graded it.
A refused key, every mistake of the model's, and no answer from a model on this machine (a timeout of a
slow model, a stopped Ollama) are still failures. Once the daily limit is reached, it holds for the rest of
the invocation, both arms and every run.

One run of 24 tasks can't separate models a task or two apart: the same model scores differently from run
to run. `-Dunbbayes.eval.runs=3` runs every task three times; the report then starts with the range of
passes (for example `18-20 / 24`) and lists the tasks that did not pass every run.

On Ollama, a model sometimes writes a tool call the server can't parse, and Ollama refuses the request
with an error such as "XML syntax error ... closed by </parameter>". The assistant sends that request again
once (#1458). The report counts these retries ("Requests sent again after a malformed tool call") and notes
them on each task. A second refusal in a row fails the task, except in a build that leaves the numbers to the
assistant (`hands-build-10` and `11`): there the model is told to go on (#3069).

In those builds the code decides when the network is done (#3069, `BuildProgress`). The tools column says how
often the model was sent back for an unfinished build, and whether the assistant arranged and showed the
network itself.
The report lists every task with its result, time and tools called, and quotes the answers of failed
tasks so you can check the grading.

`EvalHarnessTest` checks the task file and the grading with scripted replies, so CI tests the harness
without a model.

### Weekly runs (#1061)

Once a week, each model gets five runs of the whole task set on the Mac, and the report is committed. One run
can't tell apart models a task or two apart; five show how far a score moves on its own.

```bash
tools/assistant-eval/weekly.sh gemini-3.5-flash-lite GEMINI   # once a day: five runs, then the baseline
tools/assistant-eval/weekly.sh qwen3.5:9b OLLAMA              # all five runs in one call
```

- **Where it goes:** `tools/assistant-eval/results/<ISO week>-<model>/`.
  - `run-1.jsonl` to `run-5.jsonl`: every task's result, one JSON object per line.
  - `no-tools.jsonl`: the baseline. On Ollama it runs in the week's first call; on Gemini it gets a sixth
    call of its own, after the five runs.
  - `calls.txt`: when each call ran and at which commit.
  - `report.md`: the report.
- **Why one call a day for Gemini:** the free tier's 500 requests a day per model are about one full run.
  W52's first call ran the baseline and a run together and went past the limit, because every retry of a 503
  is a request. Its last 10 tasks, the Portuguese ones, were not run. So the baseline gets its own call, and
  a Gemini week is six calls on six days. Each call adds to the folder and rebuilds the report from
  everything saved so far, so the report always says "k of 5". On Ollama there is no quota, so one call does
  all five runs and the baseline. `DRY_RUN=1` prints which arm the next call would run.
- **Start a Gemini week on Monday or Tuesday.** The folder is named for the ISO week (Monday to Sunday), so
  six daily calls fit only if the first is on a Monday or a Tuesday and none is missed. From the next Monday,
  calls go to a new week's folder, and the old report stays at "k of 5". A call never adds more runs than
  the week still needs.
- **Each run starts at a different task.** Run 1 starts at the top of the task file, and each later run a
  fifth of the list further on. When the daily limit cuts a run short, the tasks lost are the ones run
  last. Before this, those were always the Portuguese tasks at the end of the file; now the losses spread
  over every kind across the week. Reports and saved runs keep the task file's order.
- **The report** opens with the spread: per kind, the pass rate's range over the runs (min-max) and
  each run's passed / graded. Tasks the provider lost are not graded (see "Run it"), so a run's denominator
  can be smaller; compare rates, not counts. Then it gives run 1 with and without tools, then run 1 task by
  task.
- **Rebuilding by hand:** `WeeklyReport <folder> <label>` (test classes) rebuilds the report from the
  saved runs; `EvalHarnessTest.weeklyReportMergesSavedRuns` checks it.
- **Not on CI:** CI runners and cloud agents have neither the key nor a local model. The key stays in
  `~/.unbbayes/eval-keys.properties`.

### The no-tools baseline (#1060)

How much do the UnBBayes tools add? `-Dunbbayes.eval.arm=both` runs the same model twice: first with no
tools, then as usual. The report starts with a comparison table, per kind:

| Kind | With tools | No tools | Difference |
|---|---|---|---|

- **What the no-tools arm sees:** the same question, and the network file (Hugin `.net` text: nodes,
  states and tables) in the system prompt. The request carries no tool definitions. The model can only
  read the tables and reason or compute by hand.
- **What it is graded on:** the answer alone, against the same truth UnBBayes computes. `number` tasks
  pass when the answer states the probability; `dsep` tasks when the leading yes or no is right; `explain`
  tasks when the answer names the finding that moved the target most.
- **What it skips:** the other kinds change the network or the window, or need the docs search, so they
  are left out of both columns of the comparison.
- **Why the gap is conservative:** the tools arm must also call the right tool and state no unsupported
  number; the no-tools arm only needs the right answer. So the difference is the least the tools add.

`-Dunbbayes.eval.arm=no-tools` runs the baseline alone; `tools`, the default, runs as before.
`NoToolsBaselineTest` checks the request, the grading and the table with scripted replies.

The no-tools request is streamed. Without tools, a model can reason for minutes, and a plain request
would hit the client's 120 s read limit before the answer came.

First run (2026-12-14, qwen3.5:9b on Ollama, one run each):

| Kind | With tools | No tools | Median time, tools | Median time, no tools |
|---|---|---|---|---|
| number | 8 / 8 | 7 / 8 | 3 s | 216 s |
| dsep | 6 / 6 | 6 / 6 | 5 s | 67 s |
| explain | 6 / 10 | 7 / 10 | 11 s | 626 s |
| **all** | **20 / 24** | **20 / 24** | | |

- **Correctness ties:** asia is small enough to compute by hand from its tables.
- **Time doesn't tie:** without tools, one answer took 75 minutes and was still wrong.
- **The explain kind is graded more strictly with tools:** three of its four failures there are a
  missing `evidence_impact` call, not a wrong finding.
- **A hosted model:** see "Gemini, hosted" under Results (#1057). Bigger networks are the next comparison.

## Results

### Gemini, five runs (#1061, 2026-12-22 to 2026-12-26)

The first complete week of [Weekly runs](#weekly-runs-1061): **gemini-3.5-flash-lite** on Google's free tier, 98 tasks, five
runs on five days. Run 1 was on `0be4925ce`, the others on `3cb12ab84`. Both are older than #3103, which changed how the
assistant builds a whole network in one request, so **those builds can go differently today**. The step-by-step tasks don't
get #3103's new check.

| Kind | Passed / graded, all runs | Per run (min-max) |
|---|---|---|
| Probabilities | 50 / 50 | 100% |
| D-separation | 33 / 36 | 89-100% |
| Docs | 24 / 24 | 100% |
| Edits | 20 / 20 | 100% |
| Show | 57 / 57 | 100% |
| Build | 8 / 52 | 9-18% |
| Fix | 38 / 46 | 70-100% |
| Explain | 50 / 57 | 85-92% |
| Path | 5 / 5 | 100% |
| Elicit | 47 / 49 | 89-100% |
| Scope | 46 / 48 | 90-100% |
| **All** | **378 / 444 (85%)** | **83-88%** |

English: 332 of 395 (84%). Portuguese: 46 of 49 (94%), without a build among its tasks. Median time per graded task: 5 s.

- **Builds:** the two requests for a whole network (`hands-build-10` and `11`) passed 8 of 10 times. The nine step-by-step
  tasks passed 0 of 42.
- **Why builds fail:** 33 of the 44 failures are "filled tables before the user agreed", as in the first run below. In 6 it asked for the
  numbers without suggesting any, in 3 it left tables uniform, and in 2 it listed a big table in full.
- **Tables the wrong way round (#4387).** In `hands-fix-4` (4 of 5 runs), `hands-fix-6` (1 of 5) and `hands-fix-8` (2 of 4) the
  answer repeats the person's numbers, and the table has them swapped. In `hands-elicit-7` (run 4) two of the person's
  numbers are in each other's rows, in the answer too.
- **The grader's fault, not the model's (#4386):** the five failures of `hands-explain-8`. Every answer names the right finding,
  but says that it mattered "more", not "most". The table counts them as failures, as they were graded.
- **46 tasks weren't graded:** 45 because of the daily limit, 1 because the service was busy.
- **Without the tools** (run 1 only, 22 tasks graded both ways): 14 right, against 21 with them.

The saved runs and the full report are in `tools/assistant-eval/results/2026-W52-gemini-3.5-flash-lite/`.

### Gemini, hosted (#1057, 2026-12-22)

The first hosted run: **gemini-3.5-flash-lite** on Google's free tier, the provider the setup screen
offered then when Ollama was not running (it no longer picks one, #2906). All 98 tasks, both arms (`-Dunbbayes.eval.arm=both`), one run, with
a 20 s pause after every task. Run on main at **`bb6ce370c`** from 06:34 to 07:59 UTC, before this
issue's changes to the harness. The counts below apply this issue's "not graded" rule by hand to that
run's report.

| Kind | With tools | Not graded |
|---|---|---|
| Probabilities | 9 / 9 | 3 |
| D-separation | 8 / 8 | 1 |
| Docs | 6 / 6 | 0 |
| Edits | 3 / 3 | 1 |
| Show | 9 / 9 | 3 |
| Build | 2 / 7 | 4 |
| Fix | 8 / 8 | 2 |
| Explain | 9 / 10 | 3 |
| Path | 0 / 0 | 1 |
| Elicit | 8 / 8 | 2 |
| Scope | 10 / 10 | 0 |
| **All** | **72 / 78** | **20** |
| Median time per task | 13 s | |

The 98 tasks include the Portuguese ones (#1058), which the alpha 2 run below did not have, so the
totals don't compare one to one.

With and without tools, over the 24 tasks both arms graded:

| Kind | With tools | No tools | Difference |
|---|---|---|---|
| number | 8 / 8 | 6 / 8 | +2 |
| dsep | 7 / 7 | 5 / 7 | +2 |
| explain | 9 / 9 | 6 / 9 | +3 |
| **all** | **24 / 24** | **17 / 24** | **+7** |

What it shows:

- **Every graded failure but one is a build that fills its tables before asking.** Four of the five
  build failures are "filled tables before the user agreed", as for the local models since #919. The
  fifth left Alarm's table uniform. The one other failure is hands-explain-8, which did not name the
  finding that moved the target most.
- **The tools matter more here than for qwen3.5:9b.** Gemini without tools got two d-separation
  verdicts wrong and misnamed the biggest mover in two explain tasks. qwen3.5:9b tied with and without
  tools on asia (#1060, above).
- **20 tasks were lost to the provider, not the model.**
  - 15 got Gemini's 503 ("overloaded"): the harness ran a task again only after a 429 then, so each
    ended at once.
  - The last 5 hit the daily limit of 500 requests (the 429 body names
    `GenerateRequestsPerDayPerProjectPerModel-FreeTier`).
  - The no-tools arm lost 4: two 503s and two answers cut off mid-stream.
- **What this issue changed in the harness.**
  - A 503 is now waited out like a 429, and the run stops at the daily limit.
  - Lost tasks are reported as not graded.
  - The client now reads Gemini's error body, which comes as an array (`[{"error": ...}]`). Before,
    every Gemini error, in the app too, reached the user without Google's own message.
- **Caveat on the not-graded rule.** Tasks with more model calls (builds, elicitation) meet more 503s,
  so leaving lost tasks out can favour the short kinds. The weekly runs (#1061) repeat the whole set and
  show whether a kind's score moves.

### Alpha 2: all 41 tasks on main before the release (2026-12-12)

The alpha 2 evaluation (#1053), on main at **`228a590ac`** (2026-12-12): every alpha 2 change but one is in,
the last being #1368 (PR #1428). The one after it, #1570 (PR #1599), changed only the texts on the panel's
change cards, which the model never sees, so these numbers stand for the release. Three runs per model (`-Dunbbayes.eval.runs=3`), locally on an
Apple-silicon Mac (Ollama), from 12:11 to 12:59 UTC. Other sessions may have shared the Ollama server, so the times are a rough guide.

| Kind | qwen3.5:9b | nemotron-3.5-lightning:30b |
|---|---|---|
| Probabilities | 8 / 8 | 8 / 8 |
| D-separation | 5-6 / 6 | 4-6 / 6 |
| Docs | 6 / 6 | 6 / 6 |
| Edits | 4 / 4 | 4 / 4 |
| Show | 2-3 / 3 | 2-3 / 3 |
| Build | 0-1 / 3 | 1 / 3 |
| Fix | 3 / 3 | 2-3 / 3 |
| Explain | 2-3 / 3 | 2-3 / 3 |
| Elicit | 2-3 / 3 | 2 / 3 |
| Scope (new, #1274) | 1-2 / 2 | 2 / 2 |
| **All, per run (min-max)** | **36-37 / 41** | **34-37 / 41** |
| Median time per task (run 1) | 6 s | 10 s |

Compared with the 2026-12-07 run below:

- **Same or better, except builds.**
  - Edits and fixes are now 4 / 4 and 3 / 3 in every qwen3.5:9b run (3-4 and 2-3 before).
  - Every probability and docs task passed in every run, as before.
- **Builds are graded more strictly than on 2026-12-07.** Since #919 (2026-12-08), a build must first
  suggest its tables and wait for the user's "yes". Most build failures here are "filled tables before
  the user agreed": the model sets the tables at once instead of asking. The 2026-12-07 numbers didn't
  check this, so the drop is the stricter grader, not a new fault. Section "Suggested tables when
  building" has the per-feature numbers.
- **Scope works.** A new network goes to a new window and the open one is unchanged in 5 of qwen3.5:9b's
  6 scope runs and all 6 of nemotron's.

New failure patterns:

- **An invented `source` argument (#1457).** In run 1 (the report lists tools for run 1 only),
  qwen3.5:9b passed `source` to `suggest_cpt` in four tasks and nemotron in one. `suggest_cpt`'s
  description says it takes the same arguments as `set_cpt`, which has a `source` (provenance), but its
  schema has none, so the call fails. The model recovers by calling it again without one, at the cost
  of a model call.
- **Ollama refuses a malformed tool call (#1458).** In run 1, two qwen3.5:9b tasks (hands-build-3, hands-elicit-3) ended
  with Ollama's own `error 500 (XML syntax error ... element <function> closed by </parameter>)`: the
  model wrote a broken tool call and the server rejected it, so the task ended
  with that error.
- **nemotron still leaves out the leak on hands-elicit-2** (0.988 instead of 0.987; no run passed), as
  on 2026-12-07.

### All 39 tasks on main (2026-12-07)

The first run of every task on one build: main after the assistant stack (#823) and the stricter fix
and explain graders (#834). Three runs per model, locally on an Apple-silicon Mac (Ollama), with
`-Dunbbayes.eval.runs=3`. Other evaluations shared the Ollama server part of the time, so the times
are only a rough guide. The alpha 2 run above replaces these numbers; the sections after this one
are older, per-feature runs. Their fix and explain scores came from the looser graders.

| Kind | qwen3.5:9b | nemotron-3.5-lightning:30b |
|---|---|---|
| Probabilities | 8 / 8 | 8 / 8 |
| D-separation | 5-6 / 6 | 4-6 / 6 |
| Docs | 6 / 6 | 6 / 6 |
| Edits | 3-4 / 4 | 4 / 4 |
| Show | 1-3 / 3 | 2-3 / 3 |
| Build | 1-2 / 3 | 2-3 / 3 |
| Fix | 2-3 / 3 | 2-3 / 3 |
| Explain | 2-3 / 3 | 2-3 / 3 |
| Elicit | 2-3 / 3 | 1-2 / 3 |
| **All, per run (min-max)** | **33-36 / 39** | **34-37 / 39** |
| Median time per task (run 1) | 5 s | 20 s |

The two models are within a task or two of each other, which three runs can't separate. qwen3.5:9b
stays the suggested model: about four times faster for the same score.

What the failures show:

- **qwen3.5:9b announces a step, then stops.** Its typical failure is a reply that says what it will do
  next ("Now I'll add the next node, Bronchitis:"; "I'll set the evidence, then ... evidence_impact")
  and ends there without the tool call. All four failures of the run the report details (an edit, a
  show, a build and an explanation) are this; the report doesn't quote the answers of the other runs.
  The send-back notes didn't catch this case, because the reply has no numbers and the network is not
  empty. Fixed in #857; see the next section.
- **nemotron-3.5-lightning:30b asks instead of acting.** In hands-fix-2 it found the isolated node,
  then asked whether to connect it, although the question had said what Fever is and given the
  numbers. In two d-separation failures it reasoned about the graph and called `d_separated` with other
  arguments than the question's.
- **nemotron on hands-elicit-2: no run passed.** It called `set_cpt_noisy_or` after the user's
  numbers, but the table's first row came out at 0.988 where the user's numbers give 0.987. 0.988 is
  exactly what the three causes give with no leak (1 - 0.6 x 0.2 x 0.1), so it most likely left the
  user's 5% leak out. The grader is right to fail it; the report shows only the first wrong row.
- **Both:** every probability and docs task passed in every run; the hands-on kinds are where the
  models still differ from run to run.

### Announced steps sent back (#857, 2026-12-07)

A text-only reply that ends by saying what the model will do next ("Now I'll add the next node,
Bronchitis:", "Let me query B ...", "Agora vou ...") now goes back to the tools once per message, with a
note to take that step or say plainly that the work is done. A reply that ends with a question, or
hands over to the user ("let me know", "would you like", "please tell me", "se quiser"), is shown as it
is. Hands-on tasks (15) and edit tasks (4), 3 runs each, before (main, same day) and after:

| | qwen3.5:9b before | qwen3.5:9b after | nemotron before | nemotron after |
|---|---|---|---|---|
| Hands-on, passed of 45 | 35 | **39** | 36 | 35 |
| Edit, passed of 12 | 10 | **12** | 12 | 12 |

- **qwen3.5:9b gains.** In the detailed run it was sent back for an announced step three times
  (hands-show-1, hands-show-2, hands-explain-2) and passed all three. hands-show-2 and hands-explain-3,
  two of its failures before, now pass in every run or all but one.
- **edit-4 passes in every run** (1 of 3 before), the edit task qwen used to stop halfway.
- **nemotron is unchanged.** It was never sent back for an announced step, so its one task less is
  run-to-run noise.
- **What is left for qwen:** in the build tasks it now stops to ask the user for the table numbers
  ("What is P(Rain=yes)?"), which the detector rightly lets through because the user has the next
  move. The build grader then fails it for uniform tables. Whether a build task should ask for the
  numbers or pick them is a question for the task text, not for this send-back.

### Suggested tables when building (#919, 2026-12-08)

A build now ends its first reply with the tables as **suggestions**: the model calls the read-only
`suggest_cpt`, the panel shows the numbers as "suggested, not set yet", and the model asks the user to
accept them or give their own. It writes them with `set_cpt` only after the user agrees. The build
tasks were changed to match (`expect.suggest`): the first turn must suggest and leave the tables
unfilled, then the scripted user says "Yes, use those." Hands-on tasks (15), 3 runs each:

| | qwen3.5:9b, #857 | qwen3.5:9b, #919 | nemotron, #857 | nemotron, #919 |
|---|---|---|---|---|
| Hands-on, passed of 45 | 39 | 37 | 35 | 34 |
| Builds, passed of 9 | — | 5 | — | 7 |
| Median time per task (run 1) | | 10 s | | 17 s |

The build rows before #919 aren't comparable: the grader then failed a build that asked for numbers,
and now fails one that doesn't. What the runs show:

- **Every passing build took the new path**: suggest, ask, then set the agreed tables and show the
  network working. In the detailed qwen run all three builds passed this way.
- **qwen3.5:9b still sometimes fills the tables first** ("filled tables before the user agreed",
  two runs) or asks for numbers without suggesting any (one run). These are the cases the change is
  meant to prevent; the grader catches them.
- **Builds that stop after the user agrees**: in some failed runs the tables stayed uniform and nothing
  was shown, so the model didn't act on "Yes, use those."
- **Elsewhere, run-to-run noise and old failures.** qwen's two fewer passes are in show tasks, which
  #919 didn't touch (one answered without showing, one stated a number no tool gave). Nemotron again
  left the 5% leak out of hands-elicit-2 (0.988 for 0.987), and was flagged for an example number
  (0.8, 85%) in two elicit questions. In one run of hands-show-3 it entered `Asia` and `Dyspnoea`,
  the node labels, and failed; labels are meant to count (#719), so this grade needs a second look.

### Earlier per-feature runs

The models ran locally on an Apple-silicon Mac (Ollama), on 2026-12-05, with the lenient-arguments
fix (#651).

| Model | Probabilities | D-separation | Docs | Edits | All | Median time per task |
|---|---|---|---|---|---|---|
| qwen3:8b | 3 / 8 | 6 / 6 | 4 / 6 | 3 / 4 | **16 / 24** | 14 s |
| llama3.2 (3B) | 4 / 8 | 0 / 6 | 2 / 6 | 2 / 4 | **8 / 24** | 1 s |
| qwen3:8b with #664 | **8 / 8** | 4 / 6 | 4 / 6 | 3 / 4 | **19 / 24** | 14 s |

What the failures show:

- **qwen3:8b on probabilities.** The grading is right; the model made the mistakes. A rerun of the
  probability tasks gave 5 of 8. In each failure, the model said the tables were "still defaults" and
  asked for them, or answered 0.5. It never called `query`. It was reading the empty `defaultTables` list in
  `describe_network` as "the tables are defaults". Issue #664 makes the summary say outright that every
  table is set. With that fix, the probability tasks passed 8 of 8 in two runs.
- **qwen3:8b after #664.** Its remaining failures are its own. It used node labels ("Bronchitis",
  "Asia") instead of node names ("B", "A"), and it gave one wrong d-separation verdict. One docs answer
  linked the MEBN modelling page and the Portuguese MEBN page; the task now accepts those pages too.
- **llama3.2 never called `d_separated`.** It answered the independence questions from the
  graph by itself, so all six fail the "right tool" rule. It also forgot arcs in edits.
- Both models sometimes answered a docs question without calling `search_docs`.
- Results vary from run to run, so compare models and changes over at least two runs.

### Hands-on (issue #719)

The six hands-on tasks (3 shows, 3 builds), 3 runs each, so 18 per model. Ollama on an Apple-silicon Mac,
6 December 2026.

| Model | First run | After the fixes below | Show (of 9) | Build (of 9) | Median time per task |
|---|---|---|---|---|---|
| nemotron-3.5-lightning:30b | 13 | **15-16** | 8 | 7-8 | 16-28 s |
| qwen3.5:9b | 10 | **14** | 7-8 | 6-7 | 11-15 s |
| gpt-oss:20b | 9 | 11 | 8 | 3 | 35 s |
| gemma4:12b | 7 | 7 | 6 | 1 | 40 s (6 two-minute timeouts) |

All 30 tasks with qwen3.5:9b, 3 runs: **26-28 / 30** (probabilities 8/8, d-separation 5-6/6, docs 6/6,
edits 4/4, shows 2-3/3, builds 0-2/3). The question-answering tasks did not get worse with the hands-on
changes. nemotron's first run of the 24 question-answering tasks: 23 / 24.

The first run found four problems, fixed in this branch:

- **The grading was too strict.** A 50/50 table on a node without parents can be a real choice, so only
  uniform tables on nodes with parents fail (or every table uniform). "Small" and "moderate" networks now
  mean at least 2 and 4 nodes. Evidence written with node labels ("Asia" for A) counts.
- **Our instructions contradicted each other.** `set_cpt` said "use only numbers the user gave", so
  nemotron refused to fill in the tables of an example network it was asked to build. Illustrative numbers
  are now allowed for an example network the user asked for, said as such.
- **Builds stopped halfway.** The prompt now says to finish a requested build in the same message unless
  the user asked to wait between steps.
- **Networks described, not built.** On an empty network, a long answer that built and showed nothing is
  sent back to the tools once (qwen3.5:9b answered "the user will ask me to proceed").

What is left:

- qwen3.5:9b still stops some builds after one or two nodes. A Next button and an explicit step-by-step mode
  (#723) should make "with me, step by step" unambiguous.
- Ollama could not parse some of gpt-oss:20b's `set_cpt` calls (error 500, "error parsing tool call").
- gemma4:12b timed out (no answer in two minutes) in 6 of 18 tasks.

The setup screen's order of local models follows these results (`LocalModels`): nemotron when installed,
then qwen3.5:9b, which is also the model it suggests installing because it is the best of the small
ones (about 7 GB to download). All these runs were on a Mac with 128 GB; none was on a smaller computer.

### Fix tasks (issue #720)

The three `hands-fix` tasks, 3 runs each, on Ollama on an Apple-silicon Mac on 2026-12-06
(`-Dunbbayes.eval.runs=3`, prefix `hands-fix`). Another evaluation shared the Ollama server at the
same time, so the times are only a rough guide.

| Model | hands-fix-1 (table never filled in) | hands-fix-2 (forgotten arc) | hands-fix-3 (placeholder states) | All | Median time per task |
|---|---|---|---|---|---|
| qwen3.5:9b | 3 / 3 | 3 / 3 | 2 / 3 | **8 / 9** | 43 s |
| nemotron-3.5-lightning:30b | 3 / 3 | 1 / 3 | 2 / 3 | **6 / 9** | 28 s |

Both models called `check_network` first in every run, explained the problem and fixed it with one edit
in the window. What the failures show:

- **Asking instead of fixing.** In the failed runs the model explained the problem correctly, then asked
  the user a question rather than making the fix: nemotron asked which other nodes Fever should connect
  to, although the question named bronchitis; both models sometimes asked what S's states mean. A first
  version of hands-fix-2 (an isolated node called Noise, with nothing said about it) failed 3 of 3 runs
  with qwen3.5:9b for this reason, and asking was the right answer there, so the task now says what the
  node is. The `unnamed_state` hint now says to take the names from the node's label when it's clear
  ("Smoker?" has yes and no); that took qwen3.5:9b on hands-fix-3 from 1 of 3 to 2 of 3.

### Explanations (#722)

The three `explain` tasks, three runs each, locally on Ollama on 2026-12-06:

| Model | Passed per run | All runs | Median time per task |
|---|---|---|---|
| qwen3.5:9b | 3, 2, 3 of 3 | **8 / 9** | 43 s |
| nemotron-3.5-lightning:30b | 3, 3, 2 of 3 | **8 / 9** | 48 s |

- Both models called `evidence_impact` after showing the evidence, and quoted its numbers without
  being flagged.
- **qwen3.5:9b** once answered hands-explain-3 (tuberculosis; the X-ray just ahead of the Asia
  visit) without calling `evidence_impact`.
- **nemotron-3.5-lightning:30b** once rebuilt nodes it did not need before answering
  hands-explain-1, then named smoking instead of the X-ray. It writes "X‑ray" with a
  non-breaking hyphen. A first run graded that as naming no finding, so the grader now reads
  every dash as "-"; the results above are with that fix.

### Elicitation (#721)

The three `elicit` tasks, 3 runs each, on 2026-12-06, on an Apple-silicon Mac (Ollama, shared with other
evaluations running at the same time, so the times are only rough). A first set of 3 runs, before the
report named the edits, gave qwen3.5:9b 6 / 9 and nemotron 7 / 9.

| Model | elicit-1 (2 rows) | elicit-2 (noisy-OR) | elicit-3 (usual row and exceptions) | All | Median time per task |
|---|---|---|---|---|---|
| qwen3.5:9b | 2 / 3 | 3 / 3 | 2 / 3 | **7 / 9** | 30 s |
| nemotron-3.5-lightning:30b | 2 / 3 | 3 / 3 | 1 / 3 | **6 / 9** | 53 s |

What the runs show:

- **Noisy-OR works.** Both models passed the three-cause task in every run of the final set: they asked
  for the numbers, then called `set_cpt_noisy_or` with the user's four numbers. Nemotron sometimes sent
  `causes` as a JSON string, was told so, and called it again correctly.
- **Writing before asking.** qwen3.5:9b once wrote WetGrass's table in its first reply, before the user
  gave a number (in the first set, it did so on the alarm task in every run). The grader fails it even
  though the user's numbers replace the table later.
- **Rows mixed up.** Nemotron twice put the burglary number (0.95) in the row for an earthquake alone.
  It listed the rows by position and misread which parent varies fastest. Rows written with their
  parents' states (`rows` with `given`) avoid this.
- **Numbers no tool gave.** Some failures are the number check: an example ("e.g. 0.3") in a question, or
  a combined value the model worked out itself.
