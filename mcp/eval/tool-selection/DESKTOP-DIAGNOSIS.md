# Why Claude Desktop answered the mammogram question by hand (#1496)

Rommel's hand run of the 1.1.0-SNAPSHOT `.mcpb` (2026-12-14): the mammogram prompt and a follow-up with a second
independent positive test were answered correctly (7.76%, 41.2%) with **no tool call**. `mcp-server-UnBBayes.log` shows
`initialize`, `tools/list`, `prompts/list` and `resources/list` answered and no `tools/call`: the server was installed
and listed, the model chose not to use it.

## What the model can see

| Piece | What it says | Reaches the model when |
|---|---|---|
| `instructions` in the `initialize` result | "Use UnBBayes whenever a question needs a probability, and do not work it out yourself: ..." | the client puts it in the system prompt (Claude Code does; not known for Claude Desktop) |
| tool descriptions | `bayes_update`: "Use for a base-rate question with one or more test results ..."; `query`: "Use for any probability question ... Do not work it out by hand." | the tools are loaded into the prompt, not deferred behind a tool search |
| tool names | `bayes_update`, `create_network`, `query` ... | always, if the client lists them |

`tools/list` is 81 KB (about 20,000 tokens): 41 KB of descriptions and schemas plus 40 KB of `outputSchema` (#1011).

## A harness that reproduces it

`run_claude_code.py` gained three switches, so that Claude Code can stand in for a chat client that behaves in the
ways Claude Desktop may: `--chat` (a chat assistant's system prompt, not Claude Code's coding one), `--defer true|auto`
(the MCP tools sit behind Claude Code's ToolSearch: the model sees names and the server's instructions, and has to ask
for a tool before using it), `--key` (the name the client gives the server) and `--extra-system` (text added to the
system prompt, like a user preference). A test proxy removed the server's `instructions` where marked. 1.1.0-SNAPSHOT
macOS bundle; 6 should-use prompts (u01, u02, u03, u08, u13, u17) unless noted; temperature as the CLI default.

| Tools | Server instructions | Extra | Haiku 5.5 | Sonnet 5.5 | Opus 5.5 |
|---|---|---|---|---|---|
| loaded | shown | | 4/4 | 4/4 | |
| loaded | **hidden** | | 6/6 | 6/6 | |
| deferred (ToolSearch) | shown | | | 16/16 (8 prompts x 2) | 16/16 |
| deferred (`auto`: 20k tokens is under Claude Code's 10% threshold, so not deferred) | hidden | | | 6/6 | |
| **deferred** | **hidden** | | **0/6** | **0/6** | |
| deferred | hidden | descriptive server name | | 0/6 | |
| deferred | hidden | only 8 of the 36 tools, no `outputSchema` | | 0/6 | |
| deferred | hidden | **the preference text below** | **6/6** | **6/6** | |

False calls (should-not-use prompts n01, n02, n04, n10): 0 in every row that ran them.

## Reading it

- Either piece of text alone is enough: the descriptions when the tools are loaded, the instructions when they are
  deferred. **When the tools are deferred and the instructions are not shown, the model never reaches for UnBBayes
  (0 of 6, for both models), and answers by hand, correctly**: the symptom Rommel saw.
- Nothing the server puts in its tools helps in that case: a descriptive server name and a short list of 8 tools both
  stay at 0. What does help is text the user controls (the preference below: 6 of 6, no false calls).
- This is **not proof** that Claude Desktop defers its tools and drops `instructions`; it is the one combination the
  harness found that matches. Two checks in Claude Desktop settle it (see the recommendation on #1496).

## The preference text

> When a question needs a probability (base rates, screening or diagnostic tests, updating a belief on new evidence, risk
> from several factors, a decision under uncertainty), use the UnBBayes tools instead of calculating it yourself, and
> quote the numbers they return. Load the tools first if they are not available yet.

Raw results: `results/chat-*.jsonl` and `results/defer-*.jsonl`.

## The fix: the `unbbayes-probability` skill (#1778)

A skill's name and description are always in Claude's context, whether or not the extension's tools are visible. The skill
(`mcp/extension/skill/unbbayes-probability/SKILL.md`, packed by `extension/build.sh` as `unbbayes-probability-skill.zip`)
tells Claude to use UnBBayes on a probability question, to load the tools if they are hidden, and to quote their numbers.

The run sheet's 12 prompts (8 should-use u01, u02, u03, u06, u08, u09, u13, u17; 4 should-not-use n01, n02, n04, n10), tools
deferred, server instructions hidden (the failing combination), one run each:

| | Haiku 5.5 should-use | Sonnet 5.5 should-use | should-not-use calls |
|---|---|---|---|
| before (no skill) | **0/8** | **0/8** | 0/4, 0/4 |
| after (skill) | **7/8** (u09 missed) | **8/8** | 0/4, 0/4 |

Raw: `results/before-noinstr-defer-*.jsonl`, `results/fix-skill-noinstr-defer-*.jsonl`. The harness reads the skill from
`.claude/skills` and has no Claude Desktop skill upload, so Rommel's second hand run is what shows it works there.
