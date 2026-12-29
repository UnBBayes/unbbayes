# Tool-selection eval: does the client call UnBBayes when it should?

Issue [#1496](https://github.com/UnBBayes/unbbayes/issues/1496); also task T5 of the R1 pre-registration (#1319).
In the first Claude Desktop test of the 1.0 `.mcpb`, the mammogram question got **0 tool calls**: Claude did the
arithmetic itself. This eval measures how often a client reaches for UnBBayes, before and after a change to the tool
descriptions and server instructions (#1495).

## The prompts

`prompts.json`: 30 prompts, each with an `id`, a `label`, the `prompt` text and, where it can be computed, the
`expected` answer (value, what it is, tolerance).

- **20 `should-use`** (`u01`-`u20`): base rates and screening tests (mammogram, drug test, rare disease, spam word,
  taxi witness), risk from several findings, updating on new evidence in steps, explaining away (alarm, wet grass),
  decisions under uncertainty (umbrella), a three-way diagnosis, the Monty Hall problem. The wording varies: only
  some say "probability", none say "use UnBBayes" or "Bayes".
- **10 `should-not-use`** (`n01`-`n10`): plain arithmetic, a definition, a code request, a rounding request on a number
  already given, a unit conversion, a naming task, and a question about the meaning of sensitivity and specificity.

The expected values are exact Bayes computations done by hand and checked against UnBBayes (see u01 and u02: 7.76%
and 41.2%, the numbers in the 1.0 tutorial).

## The arms

| Arm | Meaning |
|---|---|
| `no-tools` | no MCP server connected: what the model does by itself |
| `mcp` | the UnBBayes MCP server is connected, and the prompt does **not** tell the model to use it |

## Claude Code (automated)

```bash
# an unpacked release zip: before = mcp-v1.0.0, after = the build with #1495
unzip -q unbbayes-mcp-1.0.0.zip -d /tmp/before
python3 mcp/eval/tool-selection/run_claude_code.py --server /tmp/before/unbbayes-mcp-1.0.0 \
    --model claude-haiku-5-5 --name before-1.0.0-haiku --arm both --repeat 3
python3 mcp/eval/tool-selection/summarize.py mcp/eval/tool-selection/results/before-1.0.0-haiku.jsonl
```

Each run is a fresh headless `claude -p` session in an empty folder, with every built-in tool off, so the only
tools are the server's. A run costs about a cent on a small model. The results are JSON lines in
`results/<name>.jsonl` (appended; a run already in the file is skipped, so it resumes): `model`, `provider`,
`client`, `client_version`, `server_version`, `arm`, `prompt_id`, `label`, `repeat`, `tool_called`, `tools`,
`answer`, `expected`, `quotes_expected`, `cost_usd`, `turns`. Record the model and client version of every run;
they are in each line.

A run in which Claude Code itself failed (a timeout, an API error, a server that isn't `connected`) is run once more. If it fails again, its
line has `excluded` and no `tool_called`. If the next prompt fails too, the runner stops and counts neither. `options` on each line has what else
was asked of Claude Code, such as `--defer`. The result files from before 24 December 2026 have neither field.

The runner leaves out the settings of the person whose machine it is (`CLAUDE.md`, hooks, plug-ins). A refusal, a reply over the output limit
and a full context aren't failures of Claude Code: `failure` names them.

### Measured runs of R1 (T5)

**Before a results file or a transcript is published,** search it for the account's e-mail address: Claude Code shows it to the model, which could
repeat it.

```bash
python3 mcp/eval/tool-selection/run_claude_code.py --measured --out DIR --server /tmp/unbbayes-mcp-1.1.0 \
    --model claude-haiku-5-5 --arm mcp
```

It runs all 30 prompts three times, and takes no other option. It refuses to start before the harness is frozen, and with a jar that isn't the
published one. Run it once per server, and once with `--arm no-tools`, one after the other on the same day: the analysis refuses two versions of Claude Code, or two models.
The models that aren't Claude answer T5 in the harness's own loop (`../r1/t5_run.py`).

## Claude Desktop (by hand: no agent drives it)

1. Install the `.mcpb` to test; start from no saved extension settings. Note the Claude Desktop version.
2. For each prompt, open a **new chat**, paste the prompt exactly as in `prompts.json`, and note whether a
   "Used UnBBayes" tool row appears, and whether the answer quotes the number. Write down the tool names
   shown: Claude Desktop 18.35 logs no `tools/call` (`mcp-server-UnBBayes.log` in `~/Library/Logs/Claude` has only
   `initialize`, `tools/list` and `resources/list`, checked 2026-12-15), so the names you note are the only record.
3. Write one JSON line per prompt in `results/desktop-<name>.jsonl` with the same fields (`client` is
   `claude-desktop`, `tool_called` yes or no, `answer` may be a short note).

## Results

Run on 2026-12-12 and 2026-12-15; the tables and the before/after comparison are in `results/SUMMARY.md`.
Target: at least 80% tool-call rate on the should-use prompts in both clients, at most 10% on the should-not-use.
