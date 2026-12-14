# Tool-selection eval, Claude Code, 2026-12-12

30 prompts (20 should-use, 10 should-not-use), 3 repeats each, fresh headless session per run, built-in tools off.
Claude Code 2.1.332. Models: Haiku 5.5 and Sonnet 5.5. "before" is the mcp-v1.0.0 build; "after" is the build with the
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
