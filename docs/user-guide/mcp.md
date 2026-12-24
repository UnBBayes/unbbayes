# The UnBBayes MCP server: user guide

The MCP server lets an AI assistant use UnBBayes. It runs on your computer and the assistant calls its
**38 tools** to open, build, edit, save and query Bayesian networks and influence diagrams, and from 1.4.0
three more to [learn them from data](#learning-from-data). Every
probability in an answer comes from UnBBayes' exact inference, not from the language model. This page is
the reference for using it; if you are new, start with the [tutorial](../tutorials/mcp.md). Installing and
connecting each client is on the [install page](../developer/mcp-server.md).

*Em português: [Guia do servidor MCP](../pt/guia-mcp.md).*

The tool names below are what the assistant calls, and what you see when you click "Used UnBBayes" in
Claude Desktop. You rarely type them: you ask in plain words and the assistant picks the tools. Each
example shows a real call and the summary the server returned (shortened).

Every tool takes an optional `network` argument, the id that `new_network`, `create_network` or
`open_network` returns. Without it, the tool works on the network used last. Up to eight networks stay open
at once.

## Open, create and save

| Tool | What it does |
|---|---|
| `open_network` | opens a `.net`, `.xml` or `.ubf` file from the networks folder |
| `save_network` | saves the network to a file in the networks folder (and a `.provenance.json` next to it if the assistant recorded sources) |
| `new_network` | an empty network |
| `create_network` | a whole network (nodes, parents, tables) from one description, with a check report |
| `describe_network` | the nodes, states, parents and tables |
| `rename_network` | changes the network's name |

Example: *"Open asia.net."* The assistant calls `open_network` `{"path": "asia.net"}` and gets "Opened asia.net:
8 nodes and 8 arcs. Every table is set: query gives exact probabilities." Paths are relative to the networks
folder; a path outside it is refused (`path_not_allowed`).

## Build the structure

| Tool | What it does |
|---|---|
| `add_node` | a chance, decision or utility node, with its states |
| `remove_node`, `rename_node` | removes a node with its edges, or changes its name or label |
| `set_states` | sets the states of a node |
| `add_edge`, `remove_edge` | adds or removes an arrow from a parent to a child |
| `move_node` | moves a node on the canvas |
| `layout_network` | arranges the whole network in layers, causes above effects; from MCP 1.3.0 ([tutorial, step 10](../tutorials/mcp.md#10-a-tidy-drawing)) |
| `set_explanation` | makes a node an explanation node, with text and phrases |
| `set_hierarchy` | groups chance nodes into folders |
| `set_node_color` | colours a node |

Example: *"Add a Cough node that depends on bronchitis."*
`add_node` `{"name": "Cough", "states": ["yes", "no"]}`, then `add_edge` `{"from": "B", "to": "Cough"}`:
"Added an arc from B to Cough. The table of Cough now has 2 rows (copies of the old one); set it with set_cpt."
A new node starts with a uniform table, and every result flags tables still at their defaults.

## Probability tables

| Tool | What it does |
|---|---|
| `get_cpt` | reads a table |
| `set_cpt` | writes a table (rows or a flat list); `source`, `reference` and `range` record where the numbers came from |
| `suggest_cpt` | checks a proposed table **without** writing it, so the assistant can show you numbers before using them |
| `set_cpt_noisy_or` | fills a two-state node's table from one number per cause and a leak |
| `set_cpt_from_counts` | builds a table from counts, for example the result of a SQL `GROUP BY`, with a prior weight |

Example: *"Cough is caused by bronchitis (80%) and happens 10% of the time without it."*
`set_cpt_noisy_or` `{"node": "Cough", "state": "yes", "causes": [{"parent": "B", "state": "yes", "probability": 0.8}], "leak": 0.1}`:
"Set the table of Cough (2 rows) with noisy-OR from 1 cause and a leak." The rows: B = yes gives 0.8 / 0.2,
B = no gives 0.1 / 0.9.

The assistant should not make up numbers. When it lacks one it asks you, and `suggest_cpt` is how it shows
a proposal first.

## Evidence and questions

| Tool | What it does |
|---|---|
| `compile` | compiles the network into a junction tree (queries do it when needed) |
| `junction_tree` | the compilation log, with cliques and separators |
| `set_evidence`, `clear_evidence` | enters or removes findings (hard or soft evidence) |
| `query` | exact posterior probabilities of the nodes you ask about, given the evidence |
| `query_scenarios` | one query per scenario, each on its own, like the desktop's CSV scenarios |
| `evidence_impact` | explains why a probability moved: how much each finding contributes |
| `bounds` | when tables have ranges (`set_cpt`'s `range`), the lowest and highest probability of each state, exact or a labelled outer interval; from MCP 1.3.0 ([tutorial, step 9](../tutorials/mcp.md#9-how-sure-is-the-answer-ranges-and-bounds)) |
| `bayes_update` | the whole "base rate, test, result" question in one call: how likely is it now? |

Example: *"What do we know about tuberculosis, lung cancer and bronchitis if the X-ray is positive?"*
`query` `{"evidence": {"X": "yes"}, "targets": ["T", "L", "B"]}`:
"P(T | X = yes) = yes 0.092411, no 0.907589; P(L | X = yes) = yes 0.488711, no 0.511289; P(B | X = yes) = yes
0.506326, no 0.493674." The data also holds `probabilityOfEvidence` (0.110290).

Example: *"My mammogram came back positive. 1% of women screened have cancer, it finds 80% of cancers, and 9.6%
of healthy women also test positive. How likely is cancer? And with a second positive test?"* `bayes_update`
`{"prior": 0.01, "hypothesis": "Cancer", "results": [{"name": "Mammogram", "sensitivity": 0.8,
"false_positive_rate": 0.096, "result": "positive"}, {"name": "Second", "sensitivity": 0.8,
"false_positive_rate": 0.096, "result": "positive"}]}`: "P(Cancer) starts at 1%; after Mammogram positive: 7.764%;
after Second positive: 41.23%. So P(Cancer | results) = 41.23%, computed by UnBBayes exact inference (junction
tree)." Every number is required (ask, don't guess), and the tests count as independent given the
hypothesis: the answer says so. The tool leaves the small network open (its id is in `network`), so you can go on
with `query`, `evidence_impact` or `save_network`.

Example: *"Compare a person who visited Asia with a smoker."* `query_scenarios`
`{"targets": ["T"], "scenarios": [{"A": "yes"}, {"S": "yes"}]}` runs both: P(T = yes) is 0.05 and 0.0104.

Example: *"Why does a positive X-ray matter so much for lung cancer?"* `evidence_impact`
`{"target": "L", "state": "yes", "evidence": {"X": "yes", "S": "yes"}}`: "P(L = yes | S = yes, X = yes) = 0.645991
(prior 0.055). Biggest mover: X = yes (without it 0.1, difference 0.545991), via X <- E <- L."

## Learning from data

From MCP 1.4.0. The downloads and the Claude Desktop extension include UnBBayes Learning, which these three tools need
([tutorial, step 11](../tutorials/mcp.md#11-learn-from-data)).

| Tool | What it does |
|---|---|
| `load_data` | keeps a data set with the open network, from rows in the call or from a file in the networks folder (a `.csv` whose first line names the columns, or UnBBayes' learning text format) |
| `learn_network` | learns the arcs and the tables from the data and opens the result in place of the current network; `order`, `required_arcs` and `forbidden_arcs` say what you already know |
| `fit_cpts` | keeps the arcs and learns only the tables, also when values are missing; one `undo` takes it back |

`fit_cpts`' `prior_weight` says how many cases the current tables are worth. The default is 0: the data decides. A high weight
on a wrong model makes the numbers worse, so raise it only for tables you trust.

## Reasoning about structure and decisions

| Tool | What it does |
|---|---|
| `d_separated` | whether two sets of nodes are independent given a third |
| `expected_utilities` | the expected utility of each decision option in an influence diagram |
| `evaluate` | how well evidence nodes identify a target: confusion matrix, PCC and the value of each node |
| `check_network` | lists problems (default tables, extreme probabilities, cut-off nodes) with a fix for each |

Example: `d_separated` `{"x": ["A"], "y": ["S"], "z": []}`: "[A] and [S] are d-separated." With `"z": ["X"]`:
"[A] and [S] are not d-separated given [X]." (Visiting Asia and smoking are independent, until you know the
X-ray result.)

Example, in `oil-wildcatter.net`: `expected_utilities` `{}` gives "Best option for Test: yes. Best option for
Drill: yes." with the utilities 22.5 (test) and 20.0 (no test). With `{"evidence": {"Test": "yes", "Seismic": "diffuse"}}`
the best Drill option is no (−10 against −40.49). While a decision is open, read what comes after it in `bestPlan`:
here, drill if Seismic is closed or open and not if it is diffuse, assuming the test is made. While a decision is open, all
probabilities, also that of the evidence, are those you'd have if its option had been picked at random, each one equally likely,
and you hadn't been told which (#3488).

An option can be impossible with the evidence, for example a patient who had a reaction to a drug can't be one who
didn't get it. It then has `null` instead of a number, the decision lists it in `impossible`, and it is never the best
option.

While a decision is open, evidence that depends on it can leave another decision without numbers. Its options then have
`null`, `best` is `null`, and `noUtilities` says what to decide, or which evidence to add or remove. For the open decision
itself, `noBest` says that its numbers answer a what-if: no option is the best. Make the decision first, then enter what you
see after it.

## Undo, redo and batch

| Tool | What it does |
|---|---|
| `undo`, `redo` | undo or redo the last change to a network (the desktop editor's history) |
| `batch` | runs several actions as one step, which `undo` reverts all at once |

Example: after `add_node` and `add_edge`, `undo` answers "Undid Add Arc.", and `undo` again "Undid Add Node."
A `batch` `{"name": "Add Cough", "actions": [...]}` does both in one step, so a single `undo` removes both.

## Settings

| Setting | Claude Desktop extension | Zip or Claude Code |
|---|---|---|
| **Networks folder** | Settings → Extensions → UnBBayes → *Networks folder*. Default `~/Documents/UnBBayes`, made on first start | `--root DIR` (repeat for several folders). The folder must exist, unless you add `--create-roots` |
| **Read-only** | the *Read-only* switch in the same place | `--read-only` |
| **Call log** (from MCP 1.4.0) | *Call log file*, in the same place. Empty, the default, keeps no log | `--call-log FILE`, or the variable `UNBBAYES_MCP_CALL_LOG` |
| **HTTP mode** | not for the extension | `--http PORT` serves Streamable HTTP for ChatGPT, claude.ai and other remote clients; a bearer token is required (`UNBBAYES_MCP_TOKEN` or `--token`), and the server listens on this computer only unless you give `--host`. See [Over HTTP](../developer/mcp-server.md#5-over-http-chatgpt-claudeai-and-other-remote-clients) |

**Read-only** offers only the tools that change no network and write no file: open, describe, query and
the like. Use it when the assistant should never edit or save.

**Call log** keeps a record of the tools that the assistant called, for example to check that an answer came from UnBBayes.
It is off unless you name a file. Each call adds one line, and what is already in the file stays:

```json
{"time":"2026-12-24T16:20:05.123Z","tool":"query","status":"ok","ms":12,"args":["evidence","targets"]}
```

- **It never has the answers.** A line has the time (UTC), the tool, *ok* or *error*, the milliseconds it took and the
  arguments' names. After an error, `error` has its code. A name that the tool doesn't have is only counted, in
  `unknownArgs`, because it can be a name from your network.
- **The arguments' values are left out,** because they can hold private names and numbers. To add them, start the server with
  `--call-log-args`. The extension doesn't offer that.
- **Give a full path,** or one that starts with `~/`. The folder must exist. If the file can't be written, the server says
  so in its own log and works without it.

The server reads and writes only inside the networks folder, and follows no symbolic link that leaves it. The extension
also bundles a few example networks, read-only, that open **by name**: `asia.net`, `alarm.net`, `car_buyer.net`,
`oil-wildcatter.net`, `ChestClinic.net` and the gallery's five (`child.net`, `hailfinder.net`, `insurance.net`,
`sachs.net`, `win95pts.net`). Any other file has to be in the networks folder: copy it there. Asking the assistant for
access to another folder does not help, because the server cannot widen its folders; if it cannot open a file, its
error lists the networks folder and the bundled names.
It makes no network calls and calls no language model.

## ChatGPT and claude.ai through a tunnel

> **Tried live on 2026-12-15** with UnBBayes MCP 1.1.0. ChatGPT (Plus, web): the screening question came back as
> 9.1743% from the UnBBayes tool. claude.ai: the same question gave "about 9.2%" and the chat showed the connector
> as used. Screens change often; if one differs, the field names above are what to look for.

ChatGPT and claude.ai connect to a public **HTTPS** address, not to a program on your computer. So you
start UnBBayes in HTTP mode and put a tunnel in front of it.

1. **Make a folder with only the networks you want to share**, and a long random token:

   ```sh
   export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"
   java -Djava.awt.headless=true -jar /absolute/path/to/unbbayes-mcp.jar \
     --root /absolute/path/to/shared-networks --read-only --http 8765
   ```

   Leave `--read-only` on unless the assistant must build or save networks.
2. **Start a tunnel** to port 8765 in another terminal. Either one works:

   ```sh
   cloudflared tunnel --url http://127.0.0.1:8765     # Cloudflare: prints https://<random>.trycloudflare.com
   ngrok http 8765                                    # ngrok: prints https://<random>.ngrok-free.app
   ```

   Your server's address is the printed URL followed by `/mcp`. If `cloudflared` answers `status 429`, the free
   quick tunnels are rate-limited for now: wait, or use a free Cloudflare account and a named tunnel
   (`cloudflared tunnel login`, `cloudflared tunnel create NAME`, then `cloudflared tunnel run --url http://127.0.0.1:8765 NAME`
   with a DNS name on your own domain).
3. **Add it in the app**, with the address from step 2 and the token from step 1:
   - **claude.ai:** Settings → Connectors → Add custom connector (you do this yourself in the app). Paste the
     address. claude.ai detects the sign-in method **API key** by itself: paste only the token into the *API
     key* field (*Send as* is `Authorization: Bearer` by default; no extra header is needed). Claude cannot
     change a connector's authentication afterwards: to change it, remove the connector and add it again. In a
     new chat, the connector is under + → Plugins → Connectors; the answer shows "Used <connector name>".
   - **ChatGPT:** Plugins → Add → **Add custom MCP server** (seen on a Plus account on 2026-12-15; OpenAI's
     [help page](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)
     documents it for Business, Enterprise and Edu). The form asks for a name and description, then a
     **Connection**: *Server URL* (paste the address from step 2) or *Tunnel* (OpenAI's own tunnel, which needs a
     tunnel ID and an API key from the OpenAI Platform and OpenAI's `tunnel-client` program, so it is more work
     than the Cloudflare route). Then **Authentication**: *OAuth*, *No authentication* or *OAuth or no
     authentication*. There is no field for a fixed token or header, and UnBBayes' HTTP mode does not do OAuth
     yet, so for ChatGPT start the server with `--no-auth` instead of a token and choose *No authentication*.
     Do that only for a short test with read-only mode and a folder of example networks, and stop the tunnel
     right after: anyone who learns the address can call the tools while it is up.
4. **Ask a question** such as "A screening test is 90% sensitive and 91% specific, and the condition affects
   1% of people. If someone tests positive, what is the chance they have it?" and look for the UnBBayes tool
   call in the answer.
   ![ChatGPT's Add custom MCP server form: Server URL, No authentication](../assets/mcp-tunnel/chatgpt-add-custom-mcp-server.png)
   ![claude.ai's Add custom connector dialog with the API key sign-in detected and the token field empty (the address shown is the example one used for the test)](../assets/mcp-tunnel/claudeai-add-custom-connector.png)

   What you should see: ChatGPT's answer comes with a result card from UnBBayes, and claude.ai's shows
   "Used <connector name>". The test question named UnBBayes ("Use the screening.net network in UnBBayes"), so
   it shows that the connection works and the numbers come from UnBBayes; whether an app picks UnBBayes on
   its own is a different question, measured in the [tool-selection eval](https://github.com/UnBBayes/unbbayes/issues/1496).

   ![ChatGPT answering the screening question with 9.1743% from the UnBBayes tool](../assets/mcp-tunnel/chatgpt-answer.png)
   ![claude.ai answering "about 9.2% (0.0917)" with the connector's tool row shown](../assets/mcp-tunnel/claudeai-answer.png)

5. **When you are done,** press Ctrl-C in both terminals. The tunnel and the token stop working.

Anyone who has the address and the token can open every network in the folder, so share only what you
mean to. If the app says it cannot connect, see "`401` or `403` over HTTP" under Troubleshooting.

## Will the assistant use UnBBayes on its own?

Not always, and we measured it. The **tool-selection eval** asks 30 questions in a fresh chat with UnBBayes connected,
never saying "use UnBBayes": 20 that need a probability (a screening test, a base rate, a decision under uncertainty)
and 10 that don't (arithmetic, a definition, a code request). It counts how often the assistant calls UnBBayes on
each kind.

| Client (UnBBayes 1.1) | Needs a probability: called UnBBayes | Doesn't: called it anyway |
|---|---|---|
| Claude Code, Haiku 5.5 | 59 of 60 runs (98%) | 0 of 30 |
| Claude Code, Sonnet 5.5 | 60 of 60 runs (100%) | 0 of 30 |
| Claude Desktop (by hand, 12 of the 30 questions, with the skill) | 8 of 8 | 0 of 4 |

Our target was at least 80% and at most 10%. What to take from it:

- **Claude Desktop needs the skill.** Without it, Desktop answered the mammogram question by hand and made no tool
  call; the `unbbayes-probability` skill (in the release downloads) fixes that. See "Settings" above.
- **If an assistant still answers by hand,** say "use UnBBayes", or add one line to your preferences.
- **ChatGPT and claude.ai** were tried with a question that named UnBBayes, so they show the connection works, not
  unprompted use.
- **Run it yourself** or read every question and result:
  [`mcp/eval/tool-selection`](https://github.com/UnBBayes/unbbayes/tree/main/mcp/eval/tool-selection).

## Limits

These keep a runaway request from hanging your computer. Each has an option; the defaults are:

| Limit | Default | Option |
|---|---|---|
| Largest file `open_network` reads | 20 MiB | `--max-file-mb` |
| Most nodes in a network | 5,000 | `--max-nodes` |
| Most entries in all clique tables after compiling | 20,000,000 | `--max-clique-entries` |
| Networks kept open (the least recently used closes) | 8 | `--max-networks` |
| Time limit of every tool call | 30 seconds | `--timeout-seconds` |
| Time limit of the learner in `learn_network` and `fit_cpts` | 120 seconds | `--learn-timeout-seconds` |
| Largest data file `load_data` reads | 64 MiB | `--max-data-file-mb` |
| Most rows in a data set | 100,000 | `--max-data-rows` |
| Most cells (rows × columns) in all data sets of one network | 20,000,000 | `--max-data-cells` |

The last four are for the learning tools, which the server offers only when UnBBayes Learning is installed beside it.

A network too big to compile within the limits is refused with a message that says which limit.

## Troubleshooting

- **Claude did not use UnBBayes** (no "Used UnBBayes" row, no `[tool]` lines). Claude decides when to call a
  tool. For a well-known question (the mammogram, a drug test) it can answer from memory, and some chat apps keep an
  extension's tools out of sight until the model asks for them. The answer is usually right, but it did not come from
  UnBBayes. **Fix: install the `unbbayes-probability` skill** (`unbbayes-probability-skill.zip`, on the release page
  next to the `.mcpb`): in Claude Desktop, Settings > Capabilities > Skills > Upload skill. Claude always sees a
  skill's name and description, so a probability question sends it to UnBBayes, and it loads the tools if they are
  hidden (#1778). Without the skill you can ask ("use UnBBayes to ..."), or add this to your preferences
  (Settings > Profile) or a Project's instructions: *"When a question needs a probability (base rates, screening or
  diagnostic tests, updating a belief on new evidence, risk from several factors, a decision under uncertainty), use
  the UnBBayes tools instead of calculating it yourself, and quote the numbers they return. Load the tools first if
  they are not available yet."*
- **macOS says it cannot open the file because it came from the internet** (the zips are not signed or
  notarized yet). Run `xattr -dr com.apple.quarantine <folder>` once, then start the launcher again. The
  `.mcpb` goes through Claude Desktop's own check instead.
- **The extension does not start in Claude Desktop.** It needs Java 17 or later on your computer; the
  extension does not carry one. Open Settings → Extensions → UnBBayes and read its log: "no Java 17 or later
  found" means install one (for example [Temurin](https://adoptium.net)) or set `UNBBAYES_JAVA` to a `java`
  program. The per-system zips carry their own Java, so this applies to the `.mcpb` and the plain zip only.
- **`path_not_allowed`.** The file is outside the networks folder. Move it in, or add another `--root`.
- **The extension's folder is empty.** That is normal on a first start: the folder `~/Documents/UnBBayes` is
  made then. Copy your networks into it, or ask the assistant to build and save one.
- **`"network": null` is refused as an unknown network** (#1202). Fixed in 1.1: `null` now means the last
  network used, like leaving the argument out. In 1.0, leave the argument out.
- **`timeout` or `busy`.** The network is too big for the time limit, or an earlier call is still running in the
  background. Retry later, raise `--timeout-seconds`, or restart the server.
- **`401` or `403` over HTTP.** The token is missing or wrong (`Authorization: Bearer <token>`), or the request
  came from a web page on another site; see the install page.
- **Which version is installed?** Run `unbbayes-mcp --version` in the unzipped folder (1.2.1 and later); it prints
  the version and exits. A misspelt option is named in the error: `unknown option: --x`.
- **The client says the server failed to start.** Run the launcher in a terminal: errors are printed on stderr.
  It looks for Java in `UNBBAYES_JAVA`, `runtime/` next to it, `JAVA_HOME`, the usual install places and
  the `PATH`.
- **Still stuck.** Open an [issue](https://github.com/UnBBayes/unbbayes/issues) with the client you use, the
  zip or extension version, and the stderr text.

## Privacy

The server sends nothing anywhere and calls no model. The assistant (Claude, ChatGPT or another) sees the
tool results, which include node names, states and the numbers. Network files are data, not instructions: names and descriptions
in a file you open are never treated as commands. Use the Read-only setting, and a folder that holds only
the networks you want to share.
