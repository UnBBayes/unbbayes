# R6 pilot: can local language models write MEBN local distributions?

**Status:** protocol, frozen with this commit. **Issue:** #2596. **Owner:** Org · Research lead.
**Kind:** a declared **pilot**. It informs the LPD 2 grammar (#2597) before that syntax is frozen
(MEBN 1.26.0). It confirms nothing; a preregistration follows only if the pilot shows something
worth confirming.
**Approved:** Rommel, "yes" to a local-only, $0 pilot (relayed on #2596). The Uber TL's conditions are
on #2596, and each one is met below.

## 1. Question

Given a written description of a local distribution, how often does a local open-weight model write a
script that (a) compiles and (b) gives the intended table, in **today's LPD script** and in **one draft
of LPD 2**?

## 2. Roles and separation (TL condition 1)

| Role | Who | Sees | Never sees before the runs |
|---|---|---|---|
| **Grammar writer** | the Research lead | the study's draft (`.state/notes/mebn-language-continuous-sota-study.md` §A.3) and today's compiler | — |
| **Reference author** | a separate Claude Sonnet subagent, started for this task only, that writes no prompt | this protocol, both grammars, the example models | the prompts |
| **Prompt writer** | the Research lead | the items' contexts and descriptions (`items/descriptions.json`) | the reference tables and the reference scripts (`references/`) |
| **Harness builder** | a separate Sonnet subagent | both grammars; the reference scripts, to validate the harness | — |

The Research lead doesn't open `references/` until the runs are done. The order is fixed, and each step is
a commit cited in the results:

1. **This protocol and `grammar/lpd2-draft0.md`** (commit A).
2. **The reference author's items, descriptions, reference tables and reference scripts in both
   languages** (commit B, the freeze). Nothing in `items/` or `references/` changes after B. A wrong
   item is reported and excluded, never edited.
3. **The prompts** (commit C).
4. **The harnesses, validated:** every reference script, in both languages, must reproduce its reference
   table to 1e-6 (§10, deviation 1) before any model runs (commit D). An item whose reference script fails is excluded
   and reported.
5. **The runs** (§6).

## 3. Items

- **30 items, discrete only.** Continuous distributions are out of scope, because today's script can't
  express them.
- **Each item has:**
  - a **context**: the child resident node with its states; its parent nodes with their states and
    ordinary variables; and a fixed **grounding**, the number of entities of each type (small enough that
    the table has at most 4,096 parent configurations);
  - a written **description** with every number stated, so the table is determined;
  - a **reference table**: one distribution over the child's states per parent configuration, in a stated
    canonical order;
  - two **reference scripts**, one per language, that produce the table.
- **Mix,** reworded from the example models in `examples/mebn` (no item copies a script):

  | Category | Items |
  |---|---|
  | if-any / if-all over parent instances, with a default | 8 |
  | counting thresholds (`at least n`, `exactly n`, `none`) | 6 |
  | min or max over parent instances, or an ordered comparison | 4 |
  | nested conditions and defaults over several parents | 6 |
  | combining rules (noisy-or, with a leak) | 3 |
  | single-parent and no-parent tables (controls) | 3 |

- **The reference author marks each item "expressible in today's script: yes or no".** It is yes only if
  a today's-syntax reference script reproduces the table. Items marked no stay in, and are reported
  apart: they show where today's language can't follow the description.

## 4. Languages and prompts

- **Today's script:** the grammar of `unbbayes.prs.mebn.compiler.Compiler` as documented in
  `docs/wiki/unbbayes-mebn-lpd-script.md`, summarised for the prompt in `grammar/lpd-today.md`.
- **LPD 2, draft 0:** `grammar/lpd2-draft0.md`, a subset of the study's illustrative syntax, fixed in
  commit A. It's not the final syntax; finding out where it fails is the point.
- **One prompt per language:**
  - a system message with that language's grammar summary and **two worked examples**, written by the
    prompt writer, that are not among the 30 items;
  - a user message with the item's context and description, asking for the script alone.
- **One repair turn:** if the script doesn't compile, the compiler's diagnostics are returned once, with
  a request to fix the script. If it compiles but the table differs, there is no repair turn, because
  telling the model would leak the reference.

## 5. Models (TL condition 2)

| Tier | Model (Ollama tag) | Run if |
|---|---|---|
| Small local | `qwen3:8b` | always |
| Mid-size open | `gpt-oss:20b` | always |
| Mid-size open | `muse-glimmer-1.5:30b` | the memory check passes |
| Large open | `llama3.3:70b` | the memory check passes |

- **Settings:** raw Ollama chat, temperature 0, seed 1, one run per item and language. Each model's digest
  is pinned in the run log, along with the Ollama version and each model's default settings.
- **No frontier or paid model.** A later frontier run goes back to Rommel with a dollar estimate first.
- **Reporting:** each model on its own, never pooled.

## 6. Runs (TL condition 4)

- Through `heavyrun` (one heavy job at a time, at most 4 workers), **one model at a time**. Before each
  model loads, check free memory against the model's size plus 8 GB.
- Raw replies, compiler output and tables are written **outside the repository**, to
  `agent-org/projects/unbbayes/.state/r6-results/`. They stay private until the Research lead clears
  them.

## 7. Measures (TL condition 3)

For each model and language, over the items each language's reference script can express:

- **M1, first-try compile rate:** scripts that compile with no error, out of the items.
- **M2, compile rate after one repair.**
- **M3, equal-table rate:** compiled scripts whose table equals the reference to 1e-6 in every cell (§10, deviation 1), out
  of the items. Reported at first try and after repair.

**Exploratory** (labelled as such):

- the paired difference between the languages per model (items where one language succeeds and the
  other fails, with an exact McNemar p-value, reported, not tested against a bar);
- an error taxonomy (syntax, unknown name or state, a non-distribution branch, a wrong table);
- the "today's script: no" items;
- output length.

**Intervals:** each rate with a 95% Wilson interval. With 30 items, a difference under about 25 points
isn't distinguishable, which is why this is a pilot.

## 8. What would change the grammar

The pilot reports; the #2597 design note decides. These readings are fixed in advance:

- **If LPD 2 draft 0's M3 is at or below today's on every model:** draft 0 brings no authoring gain.
  The note must say why LPD 2 is still worth it, or change the syntax.
- **If one construct accounts for most LPD 2 failures** (for example set comprehensions, or `case`
  ordering): the note revisits that construct.
- **If M1 is far above M3** (scripts compile but compute the wrong table): the checker and the compile
  report matter more than the syntax. Grammar-constrained decoding becomes a design requirement.

## 9. Known biases

- Today's script has been public since about 2008, and the models may have seen it. LPD 2 draft 0 is new.
  This favours today's script.
- The two worked examples per language shape the answers. Both languages get examples of the same kind.
- The reference author and the prompt writer are both Claude models, and none of the tested models is.
  The descriptions are Claude-written English.
- Today's compiler is the real one. LPD 2's is a pilot interpreter, validated only on the reference
  scripts.

## 10. Deviations (each recorded with what had been seen when it was made)

| # | Date | Change | Why |
|---|---|---|---|
| 1 | 2026-12-23 | **The tolerance for the harness gate (§2) and for M3 is 1e-6 per cell in both languages,** in place of 1e-12 and 1e-9 | Commit D found that today's compiler stores tables as 32-bit floats (`PotentialTable`), so a correct script such as `Quiet = 1 - Busy` lands up to 5e-8 from the stated number. 9 of the 29 today reference scripts, and worked example 2, matched only to that precision; none failed to compile. Every number in the items has at most four decimals, so a wrong table differs by 1e-4 or more, and 1e-6 separates the two cases. One tolerance for both languages keeps M3 comparable. The harness records the worst difference per item, in value and in float steps. Ruled by the Research lead after reading only the harness builder's report; no table values were seen |
| 2 | 2026-12-23 | **Every call gets `num_predict` 8192 (the most tokens a reply may have, thinking included) and a 1800 s timeout.** A reply that stops at the cap is scored as it stands. A call that passes the timeout gives an empty reply marked `timeout`, which is scored like any other reply, so it fails to compile and gets the one repair turn. Each line records why the reply stopped (`stop_first`, `stop_repair`). Models run at their Ollama default thinking level, recorded in `run.json`. The first qwen3:8b run is discarded, and every model runs from the start under these settings | The first qwen3:8b run answered four today items in 28 to 84 s each, then spent an hour on r6-05 without finishing, a reasoning loop at temperature 0, and the runner stopped. Without a cap, one item could hold the machine for hours, and a stopped run scores nothing. The settings are the same for every model and both languages. They were fixed when only four today results had been seen (three equal tables, one wrong) and no LPD 2 result, and they change no prompt, grammar, item or measure |
| 3 | 2026-12-23 | **Two harness defects are fixed (commit ae69230ed), and the runs are rescored from their stored first replies.** (A) An empty or whitespace-only script, in either language, is a compile failure with stage `empty` and gets the one repair turn, as deviation 2 already says. Before the fix, today's compiler accepted an empty script and gave it a uniform table, so it was scored as compiled with no repair. (B) The LPD 2 checker crashed when a `let`-bound `min`/`max` was compared with a state name; the grammar allows it and evaluates it by the declared state order. No script can crash the checker any more: an unexpected error is a one-line parse, compile or eval error. `--rescore` keeps every stored first reply and calls the model only for a repair turn whose first-try verdict changed. The harness gate passes with the same numbers | The Research lead found both defects after reading the first tallies of three models (M1, M2 and M3 per language, the stop reasons and the failure stages), **so results had been seen when this deviation was made.** Both fixes follow from text written before any run: deviation 2 (an empty reply fails to compile) and the draft-0 grammar (comparisons of a `min`/`max` result with a state name). Neither changes a prompt, item, grammar or measure. Defect A touched 12 today replies of qwen3:8b, 11 of them on counted items, and 7 of gpt-oss:20b. Defect B touched 2 LPD 2 replies of qwen3:8b. Both sets of tallies, before and after the rescore, are reported |

## 11. Known asymmetry found in commit D

Today's compiler takes a name that isn't a state of the node as a temporary variable, and spreads the leftover
probability over the undeclared states, so a misspelt state can compile and give a wrong table. Draft 0 rejects
it. This favours today's script on M1 and M2 and costs it on M3. It is reported with the results, and the
failure taxonomy counts it as its own category ("unknown state accepted").
