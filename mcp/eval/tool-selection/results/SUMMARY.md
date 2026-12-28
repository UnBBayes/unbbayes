# Tool-selection eval, Claude Code, 2026-12-12

30 prompts (20 should-use, 10 should-not-use), 3 repeats each, fresh headless session per run, built-in tools off.
Claude Code 2.1.332. Models: Haiku 5.5 and Sonnet 5.5. "before" is a build of 1.0.0 made on
the Mac four hours before the release commit, with the same server classes as the source of mcp-v1.0.0 (checked 2026-12-24); "after" is the build with the
#1495 descriptions and instructions (PR #1549). The no-tools arm has no MCP server.

| run | arm | server | should-use called | should-not-use called | answers quote the number |
|---|---|---|---|---|---|
| before-1.0.0-claude-haiku-5-5 | no-tools | - | 0/60 (0%) | 0/30 (0%) | 58/60 |
| before-1.0.0-claude-haiku-5-5 | mcp | 1.0.0 | 56/60 (93%) | 0/30 (0%) | 59/60 |
| before-1.0.0-claude-sonnet-5-5 | no-tools | - | 0/60 (0%) | 0/30 (0%) | 57/60 |
| before-1.0.0-claude-sonnet-5-5 | mcp | 1.0.0 | 60/60 (100%) | 0/30 (0%) | 60/60 |
| after-1495-claude-haiku-5-5 | mcp | 1.0.0-SNAPSHOT | 60/60 (100%) | 0/30 (0%) | 60/60 |
| after-1495-claude-sonnet-5-5 | mcp | 1.0.0-SNAPSHOT | 60/60 (100%) | 0/30 (0%) | 60/60 |

Reading it:

- **A limit found on 2026-12-24:** in all runs on this page in Claude Code, the model could also read the `CLAUDE.md` of the machine's owner, which
  named UnBBayes in a rule about windows. The call rates may be too high for that reason. The runner now leaves such files out.
- **The Claude Code baseline is already high:** with 1.0.0, Sonnet 5.5 called UnBBayes on 60/60 should-use runs and
  Haiku 5.5 on 56/60 (the four misses: u09, the umbrella decision, three times, and u11, Monty Hall, once: the two prompts that don't read as a test result). No run
  called it on a should-not-use prompt. After #1495 both models reach 60/60 on should-use and 0/30 false calls.
- **So this run cannot show an improvement:** both clients' target (at least 80% called, at most 10% false calls) is met
  before and after, and the 0-call result that started #1496 was seen in **Claude Desktop**, which no agent can drive.
  Claude Desktop's before/after is therefore still to be measured, by hand, from the same prompts (see the README).
- Answers quote the computed number in 59-60 of 60 runs with the tool; without it, 57-58 of 60. The small models do
  these textbook base-rate problems correctly in their heads: what the tool adds is a number that comes from exact
  inference, which shows on harder problems (the compute experiment in ../../results/summary.md), not on these.
- Limits: the 540 runs cost about \$4 in all; one prompt set, temperature at the client's default, three repeats; no Claude Desktop, no other providers.

## mcp-1.2.0: the released 1.1.0, in Claude Code and in Claude Desktop (2026-12-15)

Same 30 prompts, 3 repeats, same harness (`run_claude_code.py --arm both`), against the server of the released 1.1.0
`.mcpb`. The Desktop rows are Rommel's hand run (12 of the 30 prompts) from `desktop-rommel.csv`.

| run | client | server | should-use called | should-not-use called | answers quote the number |
|---|---|---|---|---|---|
| release-1.1.0-claude-haiku-5-5 (no tools) | Claude Code | - | 0/60 (0%) | 0/30 (0%) | 57/60 |
| release-1.1.0-claude-haiku-5-5 | Claude Code | 1.1.0 | 59/60 (98%) | 0/30 (0%) | 60/60 |
| release-1.1.0-claude-sonnet-5-5 (no tools) | Claude Code | - | 0/60 (0%) | 0/30 (0%) | 57/60 |
| release-1.1.0-claude-sonnet-5-5 | Claude Code | 1.1.0 | 60/60 (100%) | 0/30 (0%) | 60/60 |
| desktop-1.1.0-rommel (skill installed) | Claude Desktop chat 18.35 | 1.1.0 | 8/8 (100%) | 0/4 (0%) | 8/8 |

**Before and after, both clients.** The target was at least 80% called on should-use and at most 10% false calls.

| client | before (1.0.0) | after (1.1.0) | target met |
|---|---|---|---|
| Claude Code, Haiku 5.5 | 56/60 (93%), 0/30 false | 59/60 (98%), 0/30 false | yes, before and after |
| Claude Code, Sonnet 5.5 | 60/60 (100%), 0/30 false | 60/60 (100%), 0/30 false | yes, before and after |
| Claude Desktop | 0 of 1 (mammogram, no skill, 2026-12-12) | 8/8 called, 0/4 false (with the `unbbayes-probability` skill) | yes after; the before is one prompt |

- **What changed it in Desktop was the skill, not the descriptions.** With tools deferred behind tool search and server
  `instructions` hidden, Desktop never loads UnBBayes' tools; the skill (#1778) names UnBBayes and loads them
  (`../DESKTOP-DIAGNOSIS.md`). Claude Code, which shows the instructions, was never the problem.
- **Haiku's one miss** in the new run is u09 (the umbrella decision), repeat 2: one of the prompts that does not read
  as a test result, and one of the same misses as before (3 of 3 repeats then, 1 of 3 now).
- **Desktop evidence is by observation.** Claude Desktop 18.35 writes no `tools/call` lines to
  `~/Library/Logs/Claude/mcp-server-UnBBayes.log` (only `initialize`, `tools/list`, `resources/list`), so the tool
  names for the 10 new prompts are not recorded; the result is Rommel's reading of the "Used UnBBayes" row and the
  quoted numbers. A server-side call log for later evals is #1981.
- **Limits:** the Desktop run covers 12 of the 30 prompts, once, one person, one model; the Claude Code runs are the
  full set. Both ChatGPT and claude.ai (web) were also tried by hand, with the prompt naming UnBBayes, so they show
  the connection works, not unprompted tool choice (#727).
