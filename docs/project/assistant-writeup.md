# Building the UnBBayes Assistant, one measured failure at a time

*December 2026. Part of [#444](https://github.com/UnBBayes/unbbayes/issues/444). The numbers
here come from the [evaluation page](../developer/assistant-evaluation.md), which has the full
tables and how to rerun them.*

The [UnBBayes Assistant](../user-guide/assistant.md) is a panel beside the network editor. You
ask it to show what an abnormal X-ray does to lung cancer, to build a small network with you,
to check a network and fix it, or to explain which finding mattered most, and it does the work
in your window, one step at a time, with an **Undo** on each change. It runs on a model on your
own computer (Ollama) or on a hosted one.

This page is about how it was built: a small set of design rules, and an evaluation that
UnBBayes itself grades. Each change to the assistant's behaviour below started as a failure
that the evaluation found, and was measured before and after.

## Three rules

**1. Every probability comes from UnBBayes.** The model never computes a probability. It calls
UnBBayes operations (query, d-separation, evidence impact, expected utilities) and quotes what
they return. The panel checks each reply: a number that no tool produced is flagged in red.
The checker allows for rounding and percentages.

**2. The model acts through an action layer, not on the editor.** Every operation is a named
action with a JSON schema, validation, and a one-line summary: add a node, set a table, compile,
set evidence. The same layer serves the assistant, the [MCP server](../developer/mcp-server.md)
(so Claude Desktop or another chat client can drive UnBBayes), and the tests. An action that
fails explains why in words the model can act on ("rows[2] must be an object with 'given' and
'probabilities'"), and nothing changes.

**3. Changes happen in your window, and one click takes them back.** Each batch of changes is
one step of the editor's own undo history, shown as a card ("Added node Fever", "Linked B ->
Fever") with **Undo** and **Redo**. Evidence the assistant shows is entered in the window and
propagated, so you watch the bars move, and **Clear** puts it back. The assistant works on
whichever window is selected; if you edited the network after its change, the card says so.

## An evaluation graded by UnBBayes

The evaluation has 39 tasks of nine kinds. Each task is a question with a rule; the expected
answer is computed by UnBBayes when the evaluation runs, never written in the task file.

| Kind | Example | Passes when |
|---|---|---|
| Probability (8) | P(L = yes \| X = yes) on Asia | the reply states the value `query` returns, and nothing is flagged |
| D-separation (6) | Are A and S independent given D? | the model called `d_separated` on the right sets and the verdict matches |
| Docs (6) | How do I learn a network from data? | the reply links the right tutorial |
| Edit (4) | Add Fever, caused by bronchitis | the network has the expected nodes, arcs and states |
| Show (3) | If the X-ray is abnormal, how likely is lung cancer? Show me. | the window shows exactly that evidence, and the reply states the result |
| Build (3) | Build a small network about rain and wet grass | the nodes and arcs are there, no table is a placeholder, and it was shown working |
| Fix (3) | Check my network and fix it (broken on purpose) | `check_network` finds nothing afterwards, and the user's numbers are in the table |
| Explain (3) | Which of these findings raised lung cancer most? | the model called `evidence_impact`, and names the finding that really moved it most |
| Elicit (3) | Help me fill in the table of WetGrass | nothing was written before the user gave numbers, and the table ends equal to theirs |

The hands-on kinds (show, build, fix, explain, elicit) grade what ends up in the window, not
only the text. Each task runs three times per model, because a small model's results vary from
run to run. The models are ones a learner can run on their own computer: qwen3.5:9b is about 7 GB to
download and takes about 10 seconds a task; nemotron-3.5-lightning:30b needs more memory and is two to
four times slower. All runs were on a Mac with 128 GB of memory; we haven't tried a smaller one.

On the first run of all 39 tasks (7 December 2026), qwen3.5:9b passed 33-36 per run and
nemotron 34-37. Every probability and docs task passed in every run. The failures were all in
the hands-on kinds, and that is where the work went.

## Failures, and what each one changed

| What the evaluation found | Change | Before | After |
|---|---|---|---|
| qwen3:8b answered "the tables are still defaults" and never queried: it read an empty `defaultTables` list as "these are defaults" ([#664](https://github.com/UnBBayes/unbbayes/issues/664)) | The network summary says outright that every table is set | probabilities 3 / 8 | 8 / 8 |
| Builds stopped after a node or two; on an empty network some replies described a network and built nothing ([#719](https://github.com/UnBBayes/unbbayes/issues/719)) | Finish a requested build in one message; a long text-only reply on an empty network goes back to the tools once | qwen3.5:9b, shows and builds: 10 / 18 | 14 / 18 |
| The prompt contradicted itself: "use only numbers the user gave" made nemotron refuse to fill in an example it was asked to build (#719) | Rewritten rules | nemotron 13 / 18 | 15-16 / 18 |
| Fixes stopped to ask what "state0" meant on a node labelled "Smoker?" ([#720](https://github.com/UnBBayes/unbbayes/issues/720)) | The check's hint says to take state names from a clear label | 1 / 3 | 2 / 3 |
| qwen3.5:9b announced its next step ("Now I'll add Bronchitis:") and stopped ([#857](https://github.com/UnBBayes/unbbayes/issues/857)) | A reply that ends by announcing a step goes back once, to take it or say the work is done; a question or hand-over to the user is shown as is | hands-on 35 / 45, edits 10 / 12 | 39 / 45, 12 / 12 |
| Builds then stopped to ask the user for every table number, or filled tables with numbers the user never saw ([#919](https://github.com/UnBBayes/unbbayes/issues/919)) | A read-only `suggest_cpt` tool: the model proposes tables, the panel shows them as "suggested, not set yet", and the model asks before writing | qwen3.5:9b builds: tables left uniform | 5 / 9 builds asked with a suggestion and finished (hands-on 37 / 45) |

The evaluation found bugs in itself, too, and those were fixed the same way: a grader that
failed a deliberate 50/50 table on a root node; one that missed "X‑ray" written with a
non-breaking hyphen. Each fix came with a test.

Two things this taught us:

- **Send-backs are cheap and narrow.** Each one fires at most once per message, for one
  pattern the evaluation found: guessed numbers, text alone on an empty network, an
  announced step. They raised the small model's scores without touching the larger one,
  which never triggered them.
- **"Ask" is a design decision, not a model failure.** After #857 the build tasks failed
  because qwen stopped to ask for numbers, which the detector rightly let through. The fix
  was to decide what the assistant should do (suggest, explain, ask), then write the task
  and the grader to match.

## Lessons: the part that doesn't need a good model

The assistant also runs **lessons** built from the verified tutorials: your first network,
building one by hand, noisy-OR, and a tour of the assistant. A lesson's text is written by
people, and whether a step is done is decided by code: **Check** reads the network and the
window (these nodes, this arrow, this table filled in, compiled, this evidence) and says what is
missing. The model only explains and answers questions, and is told that the Check button, not
the model, moves the lesson on. So a lesson goes the same on a 9-billion-parameter model, a
hosted one, or with no model at all. A test replays every lesson through the action layer and
checks that each checkpoint fails before its step and passes after it.

## What still fails

From the latest runs (three runs each, December 2026):

- **qwen3.5:9b sometimes answers without showing.** In a show task it quoted the right
  probability but never put the evidence in the window.
- **Elicitation slips.** Rows mixed up when a model lists them by position instead of by
  parent states; a combined value worked out by the model and flagged.
- **Run-to-run variance.** Most tasks that fail, fail one run in three. Three runs can't
  separate two models within a task or two of each other; the evaluation needs more tasks per
  kind (the plan asks for 30 to 50) before small differences mean anything.

## Not in the first alpha

Learning a network from data with a guide, a hosted model driving the open window through the
MCP server, influence diagrams and MEBN in show-in-window, and a small model fine-tuned on
UnBBayes tasks are planned for later versions.

## Try it, and tell us

The tutorial [Build and learn with the assistant](../tutorials/assistant.md) takes twenty
minutes. Problems and ideas go to the
[issue tracker](https://github.com/UnBBayes/unbbayes/issues).
