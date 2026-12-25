# MCP server changes

What changed for people using the UnBBayes MCP server (`mcp/`), one row per GitHub issue of
https://github.com/UnBBayes/unbbayes. The columns follow `web/CHANGELOG.md`. Changes that only touch
tests, CI or docs are listed in one line at the end of a section. A release puts its version and date
on the "Unreleased" heading.

## Unreleased (1.4.0)

### New features

| Issue | Summary |
|---|---|
| 1008 | Every download can learn from data, with nothing to add: the five zips and the Claude Desktop extension include UnBBayes Learning 1.17.0 (`lib/unbbayes.learning.jar`), so `load_data`, `learn_network` and `fit_cpts` are in the tool list. A server built from the source gets it with `tools/release/mcp/add-learning.sh`. |
| 736 | Learning calls get limits of their own, for a server with UnBBayes Learning beside it. `learn_network` and `fit_cpts` may take 120 s (`--learn-timeout-seconds`); past that the call fails with `timeout`, its network stays open and unchanged, and the other tools keep working. Before, the server cut such a call off after 30 s and closed the network. `--max-data-file-mb`, `--max-data-rows` and `--max-data-cells` limit the data that `load_data` takes. |
| 736 | `load_data`, `learn_network` and `fit_cpts` say when to use them and list the shape of their results, and `fit_cpts` warns that a high `prior_weight` on a wrong model makes the numbers worse. Without UnBBayes Learning, the server's instructions say that it isn't installed and how to add it. The MCP tutorial has a new step 11, in English and Portuguese. |
| 1981 | An optional call log: `--call-log FILE`, `UNBBAYES_MCP_CALL_LOG` or the extension's *Call log file* setting adds one JSON line per tool call (time, tool, status, duration, the arguments' names). Off by default. The answers are never written, and the arguments' values only with `--call-log-args`. A file that can't be written gives a warning and stops nothing. |
| 1010 | A worked example, EN and PT (`docs/tutorials/mcp-expert-data.md`): in this example, an expert's arcs and 100 deliveries together answer better than either alone. With about 1,000 deliveries, the data alone is almost as good. It also shows what a forgotten arc does. The tests run its calls and compare its numbers (`mcp/eval/demo_expert_data.py`). |
| 2228 | The MCP tutorial, EN and PT, has the steps it lacked: a second test result and one you aren't sure of (`bayes_update`), the skill, the ready-made requests, and the server behind a tunnel for the ChatGPT app. |
| 2803 | A node can be a number, such as a temperature or a price. The new tool `set_distribution` gives it a distribution, or calculates the table of a node with states from the numbers above it. `set_evidence` and `query` take a value, `{"value": 75}`, or a range, `{"range": [70, 80]}`, and an answer says whether it is exact or approximate. The MCP tutorial has a new step 12, in English and Portuguese. |

### Bugs fixed

| Issue | Summary |
|---|---|
| 3360 | The output schemas of `set_evidence`, `query` and `query_scenarios` allow `null` for `probabilityOfEvidence`, which these tools give when a number was observed exactly. |
| 3490 | `expected_utilities` no longer gives 0 to an option under which the evidence is impossible, or names it as the best one. Such an option has `null`, and the decision lists it in `impossible`. |
| 3491 | `expected_utilities` counts a utility that has no connection to the decision. Before, it was left out, and every option could have 0. |
| 3494 | Soft findings (`{"soft": [...]}`) on several nodes all end on the numbers given; before, they could end far from them, so these answers change. If no probabilities fit all the numbers, the call fails with `impossible_evidence` and names them. |
| 3531 | `expected_utilities`: in a diagram with several decisions, a utility is no longer left out, and the numbers of a decision after another open one are the best expected utility that can still be reached with each option. These numbers can change. `bestOptions` lists all the options that are equally good; `best` is the first of them. |
| 3528 | `expected_utilities` gives `null` instead of numbers that can be wrong because evidence depends on another open decision; `noUtilities` says what to decide, or which evidence to add or remove. While evidence depends on an open decision, `best` is `null` for it, and `noBest` says why: its numbers answer a what-if and don't say which option to choose. |
| 3675 | `{"not": option}` on a decision rules that option out and leaves the others open. Before, `query` refused it as impossible evidence and `expected_utilities` didn't accept it. The option has `null` in `expected_utilities`, in `bestPlan` too. A likelihood or soft evidence on a decision is refused, with what to do instead. |
| 3488 | In an influence diagram, `probabilityOfEvidence` and the posteriors are right while a decision is open and evidence depends on it. These numbers can change. The note says what they mean: the option counts as picked at random, and nobody was told which. |
| 3803 | `evaluate` with the exact method answers when a state of the target can't happen; it used to end in an internal error. Both methods leave such states out of the PCC, and the new field `impossibleStates` names them, so the PCC of such a target is higher than before. |
| 3886 | A call that is still fitting soft findings after 20 s stops with `timeout`, and the network stays open and unchanged. The scenarios of one `query_scenarios` call, or the actions of one `batch`, share the 20 s; the time that `fit_cpts` learns doesn't count. |
| 736 | A `batch` whose steps come as JSON text, as small models often write them, can no longer save into the read-only examples folder. MCP 1.3.0 has this bug: it checks only steps sent as a list. Such a batch also spaces its new nodes as any other. |

## 1.3.0 (2026-12-24)

Two new tools, and the core moves from 4.49.0 to 4.51.0. The learning tools once planned as 1.3.0 are now 1.4.0.

### New features

| Issue | Summary |
|---|---|
| 2589 | A new tool, `bounds`: when the tables' numbers were entered with ranges (`set_cpt`'s `range`), it gives the lowest and highest probability of each state of a node, given the findings, with `method` `exact` (every corner of the ranges tried) or `outer` (a sound interval that may be wider), and which tables it used. It refuses a soft or likelihood finding by name. Needs core 4.51.0, which the downloads include. The MCP tutorial has a new step 9 with the example. |
| 1729 | A new tool, `layout_network`: it arranges the whole network in layers, causes above effects, with room for compiled cards, in one step that `undo` takes back. The MCP tutorial has a new step 10 with the example. |

### Bugs fixed

These come with the core, from 4.49.0 to 4.51.0; each was tried on the published 1.2.3 and on this version.

| Issue | Summary |
|---|---|
| 1522 | A table that nobody filled in is still known as a default table after `save_network` and `open_network`, and `query` warns about it. Before, the reopened network said "Every table is set" and gave the default numbers with no warning. |
| 2109 | Larger networks compile: triangulation uses the min-fill heuristic, so the clique tables are smaller. A 15 by 15 grid of two-state nodes, refused before as too large, compiles in about half a second. |
| 1296 | `new_network` and `create_network` take names with spaces and accents, up to 100 characters, the same names as `rename_network`. |
| 1457 | `set_cpt` and `suggest_cpt` take the whole table as one flat list, row after row, also when the node has parents. |
| 1200 | A `.dne` file that is not a network is refused, with the reason. Before, it opened as an empty network. |
| 1684 | A `.net` file with numbers in exponent form, such as `0.000e+00`, opens. |
| 844 | `set_cpt` stores rounding noise just below zero, such as -1e-10, as 0 instead of refusing the table. |

### Evaluation (not in the release files)

- 2561: R1 harness part 1 of 6, `mcp/eval/r1/`: the generator of task T1, the treewidth sweep (42 networks, 210 stratified queries, deterministic from one seed), with a cross-check of every answer against pgmpy. No model runs.
- 2562: R1 harness part 2 of 6: the arms (`mcp/eval/r1/arms.py`): no-tools, pgmpy-code, problog, mcp and engine, and the secondary arms, behind one interface on the same items, tested offline against a stub model. No model runs.
- 2564: R1 harness part 4 of 6: task T3's twins (`mcp/eval/r1/t3_generate.py`): random, plausible and renamed twins of Asia, Child, Insurance and Alarm, deterministic from the seed, with the 8 fixed queries of each version and UnBBayes's answers. No model runs.
- 2632: R1 harness, task T3: a fifth version of each network, the anonymized twin (variables V1 to Vn, no descriptions), and two model-free references beside every score (uniform tables, and the true original scored on the twin). Two of the 32 queries had impossible evidence and were replaced. No model runs.
- 2854: R1 harness, tasks T3 and T4: the two never-seen networks, written by `gemma4:12b`, run locally, from a fixed prompt and accepted by coded checks, and the T3 queries of the four never-seen baselines. No measured model runs.
- 2633: R1 harness: the arms that run model-written code (pgmpy-code, stdlib-code, problog, pgmpy-code-no-repair) now run in a real sandbox (`mcp/eval/r1/sandbox.py`, macOS `sandbox-exec`: no network, writes only in the working folder, no reads of the user's files), with tests. No model runs.
- 2566: R1 harness part 6 of 6: the frozen LLM-judge prompt for the error taxonomy (`mcp/eval/r1/judge-prompt.md`, SHA-256 recorded in `results.py`), result lines that pin model id, provider, access date, client and server version, task, arm, seed and model tier (a test rejects a line missing any), and per-tier reporting that never pools tiers. No model runs.
- 2563: R1 harness part 3 of 6: task T2 (`mcp/eval/r1/t2_generate.py`): 100 natural-language questions on renamed T1 networks, each with a gold mapping to variables and states, and a checker that scores a model's mapping against gold. No model runs.
- 2565: R1 harness part 5 of 6: task T4 (`mcp/eval/r1/t4_conversations.py`): the 12-turn what-if conversations on `ads` and `incident` for the `no-tools` and `mcp` arms, with the five identities scored per turn. No model runs.

## 1.2.3 (2026-12-23)

A patch for the default layout of the networks the server builds.

### Bugs fixed

| Issue | Summary |
|---|---|
| 1843 | Nodes that `add_node`, `create_network` and `bayes_update` place by default no longer overlap once the network is compiled: they are 300 px apart across (a belief card is 250 px wide, they were 160 apart, so a second test's card was drawn over the first's) and 254 px down (a card of eight states and a gap). The server places them itself, so the fix does not wait for a new core release. Positions given with `x` and `y` are unchanged. |

## 1.2.2 (2026-12-22)

A patch for two defects of 1.2.1 found in Claude Desktop. In `create_network`'s result, `defaultTables` went back to
plain node names, as the output schema and the other tools have it; the reasons are in the new `defaultTableReasons`.

### Bugs fixed

| Issue | Summary |
|---|---|
| 2287 | The gallery's networks open by name in the Claude Desktop extension: `child`, `hailfinder`, `insurance`, `sachs` and `win95pts` are bundled with it (read-only, with their attribution), next to the other examples, and a bare file name that is not in the networks folder, with or without its `.net`, opens from them. When a file cannot be opened, the error names the networks folder, lists the bundled networks and says to copy the file into the networks folder; before, the model could not tell the user what to do and asked for access to a folder the server cannot widen. |
| 2286 | `create_network` no longer fails the output schema in clients that validate it (Claude Desktop): `defaultTables` lists plain node names, as in every other tool, and the new `defaultTableReasons` says why each table was left at its default. Before, its entries were `{node, reason}` objects, the client rejected the result, and the model went on without UnBBayes. A test now runs a result of every tool, and the partly filled shape of `create_network`, against the declared schema. A `create_network` that fails leaves the network that was open as it was. |

## 1.2.1 (2026-12-16)

### Features

| Issue | Summary |
|---|---|
| 1314 | A worked gallery demo, EN and PT (`docs/tutorials/mcp-gallery.md`): Claude Code opens the Insurance network, enters a teenager's severe accident and quotes 92.9% for a repair bill of $10,000 or more; the engine's four numbers match pgmpy's. `mcp/eval/demo_gallery.py` and `demo_gallery_claude_code.py` repeat it. The Claude Desktop transcript and the screen capture follow. |
| 739 | The release page now carries all five zips: 1.2.0 listed Linux, Windows and Intel macOS downloads in the docs but only the Apple-silicon one was attached. The packages workflow now attaches every file it built and checked, with `SHA256SUMS`, when an `mcp-v*` tag is pushed. |
| 1313 | The entry for the official MCP registry is ready (`mcp/registry/server.json`, an `mcpb` package, checked against the registry's schema on every build; the release step writes its version, URL and SHA-256 from the built `.mcpb`), with a `glama.json`, the steps for Smithery and mcp.so, and a test of a listing after it is published. Nothing is listed yet: each registry waits for Rommel's account and OK. |

### Bugs fixed

| Issue | Summary |
|---|---|
| 2043 | `unbbayes-mcp --version` (and `-V`) prints the server's version, the one `initialize` reports, and exits; before, it failed with "missing value after --version". A misspelt option now says `unknown option: --x` with the help text, instead of "missing value after" or swallowing the next argument. `--help` lists `--version`. |

## 1.2.0 (2026-12-15)

UnBBayes now works from ChatGPT and claude.ai, not only Claude Desktop and Claude Code, and the tool-selection eval
is finished. The server's behaviour is the same as 1.1.0; this release is the guide, the evidence and a matching
version number.

### Features

| Issue | Summary |
|---|---|
| 727 | A step-by-step guide, EN and PT, for ChatGPT and claude.ai through a tunnel, tried live on 2026-12-15: `--http` with a token plus a Cloudflare tunnel. claude.ai takes the token as its *API key* sign-in (sent as `Authorization: Bearer`); ChatGPT's custom MCP server form offers OAuth or no authentication only, so a short read-only test uses `--no-auth`. Four screenshots. Follow-ups: OAuth in HTTP mode (#1989), per-session state (#1988). |
| 1496 | The tool-selection eval is complete: 30 prompts, the Claude Code runner, the Claude Desktop hand-run sheet and results. With the released 1.1.0, Claude Code calls UnBBayes on 119 of 120 should-use runs (Haiku 98%, Sonnet 100%) and on none of the 60 should-not-use runs; Claude Desktop with the `unbbayes-probability` skill, by hand: 8 of 8 and 0 of 4 false calls (the 2026-12-12 baseline was 0 of 1). Claude Desktop 18.35 writes no `tools/call` to its log, so the run sheet no longer relies on it (#1981). |

## 1.1.0 (2026-12-14)

An assistant now reaches for UnBBayes on its own. Every tool says when to use it, a new tool answers the
"base rate, test, result" question in one call, three prompts start the common jobs, and every tool declares the
shape of its result. 36 tools (1.0.0 had 35). Also: a brand icon for the Claude Desktop extension, a launcher that
survives a Java agent in `JAVA_TOOL_OPTIONS`, a security check of `--http`, and a check against a local Ollama model.

### Features

| Issue | Summary |
|---|---|
| 1778 | Claude Desktop answered probability questions by hand, without calling UnBBayes: a chat app can keep an extension's tools out of sight, and then the model never reaches for them. The release now ships a skill, `unbbayes-probability-skill.zip` (upload it in Claude Desktop: Settings > Capabilities > Skills), whose name and description Claude always sees: on a probability question it uses UnBBayes, loading the tools if they are hidden. In the test harness with the tools deferred and the server instructions hidden, calls on the 12-prompt sheet went from 0 of 8 should-use prompts to 15 of 16 (Haiku and Sonnet), with no calls on the should-not-use prompts. The user guide (EN, PT) says how to install it and gives a preference text as an alternative. |
| 1680 | `set_evidence`'s description now names the Jeffrey-rule finding, `{"soft": [0.7, 0.3]}` (the probability a node should end up with, given the other findings), so a model sees it in `tools/list`; it had worked since the core's #967 but no client could discover it. A parity case, `asia-jeffrey`, checks it against the desktop's propagation. |
| 1273 | The Claude Desktop extension uses the new UnBBayes brand mark as its icon (the pie with the Plano Piloto wings), taken from the repository's own brand files instead of the desktop app's old logo; the extension check fails a bundle whose icon is missing or not a 512 px PNG. |
| 1013 | A local-model check of the release zip: `mcp/eval/ollama-e2e/run_ollama.py` starts the unzipped server, lets an Ollama model use its tools and checks that the answer quotes the number UnBBayes computes; the install guide (EN and PT) says how to use Ollama and what to expect from small models. |
| 1012 | Three prompts (`prompts/list`, `prompts/get`): *build_network* (a situation in your words becomes a network, asking for the numbers it lacks), *explain_belief* (why a node has its probability, one finding at a time) and *compare_decisions* (the choices ranked by expected utility, with and without the evidence). Clients that show prompts (for example Claude Desktop's "+" menu) offer them as ready-made starts. |
| 1597 | A Java agent in `JAVA_TOOL_OPTIONS` (an APM or corporate tool) no longer makes the launcher say "no Java 17 or later found": the bundled runtime now carries `java.instrument`, and if Java still does not start with the options in your environment the launcher shows the JVM's own message and names `JAVA_TOOL_OPTIONS`. |
| 1495, 1254 | Every tool's description opens with when to use it, in the user's terms (a base rate, a screening test, a finding, a decision), so a model reaches for UnBBayes instead of working a probability out by hand. The server instructions say so plainly and name the shortest path (`create_network`, then `query`); the web server's `/mcp` has its own, without files. |
| 1011 | Every tool declares an `outputSchema` in `tools/list`: the shape of the result in `structuredContent` (the `ok` / `summary` / `data` / `error` envelope, with each tool's own `data`), so clients and models see what a call returns before making it. A test runs every tool and checks its real result, success and failure, against its schema. |
| 1494 | New tool `bayes_update`: the "base rate, test, result" question in one call. Give the prior and each test's sensitivity, false-positive rate and result; it returns the posterior after each result, computed by UnBBayes exact inference on a small network it builds, and leaves that network open. Missing numbers are an error, never a default. 36 tools. |
| 1477 | The module is ready for Maven Central: `mcp/pom.xml` has the same `release` profile as the core (released dependencies only, sources and javadoc jars, signatures), and a dry run (`tools/release/central/dry-run-mcp.sh`, in CI) builds and checks a signed bundle with a throwaway key and uploads nothing. The real publish waits for the release go and for the JPF jar to be on Central. |
| 1014 | Security check of `--http` before a public tunnel, as tests (`HttpSecurityTest`). Two changes came out of it: a token must now have at least 8 different characters and only printable ASCII with no spaces (a token like `aaaaaaaaaaaaaaaa` or one with a space at its end, which could never match, is refused at start-up, without printing it); and a request with a missing or wrong token is logged on stderr (without the token, and at most ten lines then one in a hundred) while a refused `Origin` is shortened in the log and no longer repeated in the answer. |

### Bugs fixed

| Issue | Summary |
|---|---|
| 1541 | The `.mcpb` and the zips keep an (otherwise empty) `lib/plugins` folder, with a note in it, so the core no longer prints "plug-in folder not found" on start. The package smoke test fails if it does. |
| 1202 | `"network": null` in a tool call now means "not given": the network used last, as when the argument is left out. It was refused as an unknown network called "null". Callers that send `null` for optional arguments, language models above all, no longer fail. |

Tests, CI and docs only: #1496 (the tool-selection eval, `mcp/eval/tool-selection/`: 30 prompts, a Claude Code runner,
a Claude Desktop hand-run sheet; Claude Code calls UnBBayes on 100% of the should-use prompts with the new
descriptions, Claude Desktop's numbers come from a hand run), #1673 (the `mcp-v*` publish trigger in
`maven-central.yml`), #1007 (design note: how learning reaches the MCP tools, input for 1.2.0).

## 1.0.0 (2026-12-12)

The first release. An AI assistant that speaks the Model Context Protocol (Claude Desktop, Claude Code,
ChatGPT, IDEs, agents) can open, build, query and save Bayesian networks with UnBBayes, and quote the
numbers UnBBayes computes. It runs on your computer and sends nothing anywhere.

### Features

| Issue | Summary |
|---|---|
| 139, 186, 487 | The server: 35 tools, one for every action of the core's action layer (open, build, edit, query, expected utilities, d-separation, learning from counts, undo and redo), plus the open networks as `network://` resources. |
| 724 | Two ways to run it: over stdio (`unbbayes-mcp --root DIR`) or as a Streamable HTTP server (`--http`) with a bearer token, for ChatGPT and claude.ai. |
| 726 | Speaks the protocol revision 2026-07-28 (stateless) as well as the earlier ones, on stdio and HTTP. |
| 739 | Install without Maven: five zips, one that needs Java 17 or later and one per system (macOS Apple silicon, macOS Intel, Linux, Windows) with its own Java inside. |
| 679, 1021 | A Claude Desktop extension, `unbbayes-mcp-1.0.0.mcpb`: install it by opening the file. It installs with no settings to fill in: the networks folder is optional and defaults to `~/Documents/UnBBayes` (made on the first start with the new `--create-roots` option), not all of Documents; change it under Settings → Extensions → UnBBayes. Five small example networks are always there to open, read-only (`--examples`). |
| 734, 735, 1262 | Create, check and rename networks through the tools; tables filled from counts say where their numbers came from. |
| 741 | A worked demo, medical base rates end to end, with sources and safety text (EN and PT pages). |
| 890 | Other servers can reuse the MCP server: it takes a `ToolBackend` and `handleLine` is public (the web editor's `/mcp` uses it). |

### Bugs fixed

| Issue | Summary |
|---|---|
| 936 | For an influence diagram, `probabilityOfEvidence` is now returned, with a note that it assumes the undecided decisions are chosen uniformly at random. |
| 812 | While a timed-out call is still running, new calls are refused instead of running beside it. |

### Known issues

- Claude decides when to call a tool, and may answer a probability question without UnBBayes. Ask
  for it ("use UnBBayes") or add a line to your Claude preferences; the guide says how. Fix planned
  for 1.1.0: #1494 (`bayes_update`, a question-shaped tool), #1495 (tool descriptions that say when
  to use each tool, sharper server instructions; folds in #1254) and #1496 (a tool-selection eval).
- `"network": null` in a tool call is refused as an unknown network instead of meaning the last network
  used (#1202). Leave the argument out. Fix planned for 1.1.0.

### Checks

Tests run in CI on every pull request (#848). They compare beliefs and expected utilities with the
desktop engine (#1018), against independent oracles for query, likelihood, scenarios, d-separation and
counts (#810), check that every tool is in `mcp/README.md` (#1019) and that the extension manifest lists
the server's tools (#679). The *MCP packages* workflow builds the five zips and the `.mcpb`, and starts
each one on its own system without a system Java (#1021).

Also in 1.0.0, without a row of their own: the read-only tool list in the tests follows the action layer
(#1017) and the docs' tool list and counts match the server (#1020).
