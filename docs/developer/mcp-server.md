# UnBBayes MCP server: use UnBBayes from an LLM

The UnBBayes MCP server lets an LLM app that speaks the
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Code, Claude Desktop, IDE
assistants, agents) build and query Bayesian networks with UnBBayes. When a question needs a
probability ("I tested positive; how likely is the disease?"), the model builds or opens a network,
enters the evidence and quotes the numbers UnBBayes computes, instead of guessing them.

It runs on your machine, reads and writes files only in the folders you give it, and sends nothing
anywhere. (Decision 7 of the [LLM plan](../project/llm-plan.md): local first; a hosted server comes
later.)

**New here?** The [tutorial](../tutorials/mcp.md) goes from install to your first question, and the
[user guide](../user-guide/mcp.md) covers every tool, setting and limit. This page is the install and
reference page.

## What's new in 1.3.0

Two new tools (38 in all), and UnBBayes core 4.51.0 inside the downloads.

- **`bounds`: how sure is the answer?** When a table's numbers were entered with ranges ("between 0.85 and 0.95"),
  it gives the lowest and the highest probability of each state, and says whether they are exact or an outer
  interval. The [tutorial's step 9](../tutorials/mcp.md#9-how-sure-is-the-answer-ranges-and-bounds) has an example.
- **`layout_network`: a tidy drawing in one step.** It arranges the network in layers, causes above effects, so the
  file is readable when you open it in the UnBBayes window. `undo` puts every node back
  ([step 10](../tutorials/mcp.md#10-a-tidy-drawing)).
- **A table nobody filled in is no longer forgotten.** After saving and reopening a network, 1.2.3 said that every table
  was set, and gave the default 50/50 numbers without a warning. Now `open_network` names those tables and `query` warns.
- **Network names can have spaces and accents,** such as "Triagem do câncer", in `new_network` and `create_network`.
- **`set_cpt` and `suggest_cpt` take one flat list of numbers,** row after row. Before, a table with parents needed one
  list per row and the call failed otherwise.
- **Larger networks fit.** A better elimination order makes smaller tables: a 15 by 15 grid that 1.2.3 refused as too
  large now compiles in about half a second.
- **Files:** `.net` files with numbers such as `0.000e+00` open, and a `.dne` file that isn't a network is refused with
  the reason, not opened as an empty network.

## What's new in 1.2.3

A patch: the server's tools are the same as 1.2.2 (36).

- **Nodes the server places by default no longer overlap.** `add_node` without `x` and `y`, `create_network` and
  `bayes_update` now put nodes 300 px apart across and 254 px down, enough for a belief card (250 px wide) once the
  network is compiled. Before, they were 160 px apart and a second test's card was drawn over the first's. Positions
  you give with `x` and `y` are unchanged. The server places them itself, so the fix does not wait for a core release.

## What's new in 1.2.2

A patch: the server's tools are the same as 1.2.1 (36).

- **`create_network` works in Claude Desktop.** Its result no longer fails the output schema that Claude Desktop
  checks: `defaultTables` lists plain node names again, as the schema says, and the new `defaultTableReasons` says
  why each table was left at its default. A failed `create_network` leaves the open network as it was.
- **The gallery's networks open by name in the extension.** `child`, `hailfinder`, `insurance`, `sachs` and
  `win95pts` are bundled with it, read-only, with their attribution, and open by name, with or without `.net`
  (`insurance` is enough). When a file cannot be opened, the error names
  the networks folder and the bundled networks and says to copy the file into the networks folder.
- **The publish job runs at a release tag.** Its condition no longer skips `mcp-v1.2.1`-style tags.

## What's new in 1.2.1

A small release: the server's tools are the same as 1.2.0 (36).

- **`unbbayes-mcp --version`** prints the server's version and exits, and a misspelt option is named in the error
  (`unknown option: --x`) instead of "missing value after".
- **Every download is on the release page.** The zips with their own Java for Linux, Windows and macOS with Intel
  are attached, with `SHA256SUMS`, as the Apple-silicon one is. They were missing from the 1.2.0 page and have been
  added there too (`SHA256SUMS-platforms`).
- **A worked gallery demo.** [Ask a gallery network a question through Claude](../tutorials/mcp-gallery.md) opens the
  Insurance network, enters a teenager's severe accident and checks the answer against pgmpy.
- **Registry listing, prepared.** The entry for the official MCP registry is in the repository
  (see [Registry listings](#registry-listings)); nothing is listed until its owner approves.

## What's new in 1.2.0

UnBBayes now works from ChatGPT and claude.ai as well. The server's behaviour is the same as 1.1.0.

- **Remote clients, tried live.** [Section 5](#5-over-http-chatgpt-claudeai-and-other-remote-clients) says what each app
  asks for. claude.ai detects the *API key* sign-in and sends your token as `Authorization: Bearer`; ChatGPT's custom
  MCP server form has *No authentication* or OAuth only. The [user guide](../user-guide/mcp.md) has the steps and screenshots.
- **The tool-selection eval is done.** With the released 1.1.0, Claude Code calls UnBBayes on 119 of 120 should-use
  runs and on none of 60 should-not-use runs; by hand in Claude Desktop, 8 of 8 and 0 of 4
  (`mcp/eval/tool-selection/results/SUMMARY.md`).

## What's new in 1.1.0

An assistant now reaches for UnBBayes on its own, and says what it used.

- **It picks UnBBayes for probability questions.** Every tool's description opens with when to use it, and the server's
  instructions name the shortest path. A new tool, `bayes_update`, answers the "base rate, test, result" question in one
  call (36 tools now).
- **Ready-made starts.** Clients that show MCP prompts (Claude Desktop's "+" menu) offer *build_network*,
  *explain_belief* and *compare_decisions*.
- **Results with a declared shape.** Every tool lists an `outputSchema`, and a finding can be a Jeffrey-rule target,
  `{"soft": [0.7, 0.3]}`.
- **Fewer ways to get stuck.** A Java agent in `JAVA_TOOL_OPTIONS` no longer reads as "no Java 17"; `"network": null`
  means the last network; the Claude Desktop extension has the UnBBayes icon; `--http` tokens are checked
  (at least 8 different characters, printable ASCII).
- **Tried with a local model.** `mcp/eval/ollama-e2e/` runs the zip against an Ollama model (see below).

Every change, with its issue: [changelog](https://github.com/UnBBayes/unbbayes/blob/main/mcp/CHANGELOG.md).

## 1. Get it

**Download (no Maven).** Release `mcp-v1.0.0` and later have these zips on the
[releases page](https://github.com/UnBBayes/unbbayes/releases) (issue #739):

> **Status (2026-12-12):** `mcp-v1.0.0` is published with these files, checked against `SHA256SUMS`.

| File | For | Needs Java? |
|---|---|---|
| `unbbayes-mcp-<version>-macos-aarch64.zip` | Mac with Apple silicon (M1 and later) | no, Java is inside |
| `unbbayes-mcp-<version>-macos-x64.zip` | Mac with Intel | no |
| `unbbayes-mcp-<version>-linux-x64.zip` | Linux, 64-bit Intel/AMD | no |
| `unbbayes-mcp-<version>-windows-x64.zip` | Windows, 64-bit | no |
| `unbbayes-mcp-<version>.zip` | any system with Java 17 or later | yes |

Unzip it somewhere that stays (for example `~/Applications/unbbayes-mcp` or
`C:\Program Files\unbbayes-mcp`). The folder holds the launcher (`unbbayes-mcp` on macOS and
Linux, `unbbayes-mcp.cmd` on Windows), the server (`unbbayes-mcp.jar` and `lib/`), a `README.txt`
and, in the per-system zips, `runtime/`, the Java the server runs on. Check that it starts:

```sh
~/Applications/unbbayes-mcp/unbbayes-mcp --help
~/Applications/unbbayes-mcp/unbbayes-mcp --version   # prints the version (1.2.1 and later), for example "unbbayes-mcp 1.2.1"
```

A misspelt option is named in the error (`unknown option: --x`), followed by the same help text.

On macOS, if the system refuses to run it because it was downloaded from the internet, run
`xattr -dr com.apple.quarantine ~/Applications/unbbayes-mcp` once.

**Or build it from the source.** You need Java 17 or later (21 recommended) and Maven, and a clone
of the repository:

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -q -DskipTests install
cd mcp
mvn -q -DskipTests package
```

This makes `mcp/target/unbbayes-mcp.jar` with its libraries in `mcp/target/lib/`. Keep the two
together. To make the zips yourself, see [Making the downloads](#making-the-downloads).

## 2. Pick a folder for your networks

The server only opens and saves files inside the folders you name with `--root`. Make one, and
copy some examples into it if you like:

```sh
mkdir -p ~/bayes-networks
cp ../examples/bn/net/asia.net ../examples/bn/net/car_buyer.net ~/bayes-networks/
```

## 3. Register it in your client

**Claude Code.** Add it with the `claude mcp add` command (check `claude mcp add --help` for the
options of your version), using absolute paths. With a download, give the launcher:

```sh
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --root ~/bayes-networks
```

(on Windows, `C:\path\to\unbbayes-mcp\unbbayes-mcp.cmd --root C:\Users\you\bayes-networks`).
With a build from the source, give `java` and the jar:

```sh
claude mcp add unbbayes -- java -Djava.awt.headless=true \
  -jar /absolute/path/to/unbbayes/mcp/target/unbbayes-mcp.jar \
  --root /absolute/path/to/bayes-networks
```

**Claude Desktop, as an extension (one click).** Build the extension file, then open it:

```sh
cd mcp
mvn -q verify            # builds the server and runs its tests
extension/build.sh       # needs Node.js; writes target/unbbayes.mcpb
open target/unbbayes.mcpb   # macOS; on Windows or Linux, double-click the file
```

Claude Desktop shows an install dialog. The extension uses the folder `~/Documents/UnBBayes` by
default (the server makes it on the first start if it is not there), so the assistant sees only
that folder, not all of Documents. Change it under Settings → Extensions → UnBBayes → **Networks
folder**. The **Read-only** switch next to it keeps the model from editing or saving a network. The extension uses the Claude plan you
are signed in with: no API key.

It still needs Java 17 or later on your computer (it does not ship one). Its launcher looks in
`UNBBAYES_JAVA`, `JAVA_HOME`, `/usr/libexec/java_home` (macOS), SDKMAN, Homebrew and the `PATH`, in
that order; if it finds none, the extension's log says what to install. To use a particular Java,
set `UNBBAYES_JAVA` to its `java` program.

**Claude Desktop by hand, and other clients,** take a JSON entry in their MCP settings file (in
Claude Desktop: Settings → Developer → Edit Config, which opens `claude_desktop_config.json`; for
other clients see their documentation). With a download:

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "/Users/you/Applications/unbbayes-mcp/unbbayes-mcp",
      "args": ["--root", "/Users/you/bayes-networks"]
    }
  }
}
```

On Windows, `"command"` is the `.cmd` file, with doubled backslashes in JSON
(`"C:\\Program Files\\unbbayes-mcp\\unbbayes-mcp.cmd"`). Restart Claude Desktop afterwards.
With a build from the source:

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "java",
      "args": [
        "-Djava.awt.headless=true",
        "-jar", "/absolute/path/to/unbbayes/mcp/target/unbbayes-mcp.jar",
        "--root", "/absolute/path/to/bayes-networks"
      ]
    }
  }
}
```

Add `--read-only` to the arguments if the model should only open and query networks, never edit or
save one.

**Ollama (models on your own computer).** Ollama itself is not an MCP client: pick one that is (for
example the open-source `ollmcp` or Open WebUI, see their documentation for the setting that adds a
server) and give it the same command as above; we have not tested those clients, only the script below. The model must support tool calling. We check the
download with a small script, `mcp/eval/ollama-e2e/run_ollama.py` in the source: it starts the unzipped
server, offers its tools to an Ollama model, runs the tool calls the model asks for and checks that
the answer quotes the 5% that UnBBayes computes for P(T = yes | A = yes) in `asia.net`:

```bash
python3 mcp/eval/ollama-e2e/run_ollama.py --server /path/to/unbbayes-mcp-1.0.0/unbbayes-mcp --model qwen3:8b
```

What we saw (Ollama on a Mac, temperature 0; `qwen3:8b` twice, the others once): `qwen3:8b` and `gpt-oss:20b` open the
network, run the query and quote 0.05. `llama3.2` (3B) opened the network but skipped the query and
answered 0.5, which is wrong: small models often skip tools, so for numbers that matter use a larger
one, or look for the `query` call in the client's tool log.

## 4. Ask

Claude decides when to call a tool, and it may answer a probability question from its own
knowledge without using UnBBayes. To make it use UnBBayes, ask for it ("use UnBBayes"), or add this
line to your Claude preferences or to a project's instructions: *For probability questions, use the
UnBBayes tools.*

Clients that list MCP prompts offer three ready-made starts: *build_network* (describe a situation,
get a network, asked for the numbers it lacks), *explain_belief* (why a node has the probability it
has) and *compare_decisions* (choices ranked by expected utility). They only phrase the request; every
number still comes from the tools.

Some things to try:

- "1% of people have the disease. The test detects it 90% of the time and gives a false positive 5%
  of the time. I tested positive: what is the chance I have it? Build the network in UnBBayes."
  The model calls `create_network` (or `new_network`, `add_node`, `add_edge` and `set_cpt`) and
  `query`, and should answer about 15.4%, the number UnBBayes returns.
- "Open asia.net. What is the probability of tuberculosis for someone who visited Asia?" (5%)
- "In car_buyer.net, which test should I do first?" (`expected_utilities`: transmission, 42.8)
- "Are smoking and a visit to Asia independent in asia.net? And if we know the X-ray result?"
  (`d_separated`)
- "Save the network as disease.net." Then open it in the UnBBayes editor.

The model sees each tool's description, which tells it to use the numbers UnBBayes returns and to
ask you for probabilities it doesn't have. A table it had to leave at its default is flagged in
every result ("still defaults"), so you can tell when numbers are not yet yours.

## Build a whole network in one call

A model that knows the domain can draw a whole network at once. `create_network` takes it as one
spec, so the model doesn't need dozens of `add_node`, `add_edge` and `set_cpt` calls:

```json
{"name": "DiseaseTest", "nodes": [
  {"name": "Disease", "states": ["yes", "no"], "cpt": [{"probabilities": [0.01, 0.99]}]},
  {"name": "Test", "states": ["positive", "negative"], "parents": ["Disease"],
   "description": "Result of the screening test",
   "cpt": [{"given": {"Disease": "yes"}, "probabilities": [0.9, 0.1]},
           {"given": {"Disease": "no"},  "probabilities": [0.05, 0.95]}]}]}
```

- It starts a new network and returns its id as `network`, like `new_network`.
- Nodes, arcs and tables are made by the same actions as one call at a time, so they are checked
  the same way. If something in the spec is wrong (a parent that isn't a node, a row that doesn't
  sum to 1, a state the node doesn't have), nothing is created and the error names the node, e.g.
  `nodes[1] (Test): the row given Disease=no sums to 0.95, not 1`. Add `"normalize": true` to have
  each row divided by its sum instead.
- Some things are reported rather than refused, so the model knows what to fix:
  - `refusedArcs`: arcs that would make a cycle. The child's table is left at its default.
  - `defaultTables`: the names of nodes without a `cpt` (or whose table could not be matched to its parents); their
    tables stay uniform. `defaultTableReasons` says why, per node.
  - `defaultRows`: tables where some rows were left out. Those rows are uniform, and they are
    listed.
- The result ends with a `check_network` report on the new network (`check`).
- `undo` takes the whole build back in one step.

`check_network` can be called at any time. It changes nothing and lists problems, each with a
suggested fix:

| Kind | Means |
|---|---|
| `default_table` | a node with parents whose table was never filled in (or only in part) |
| `uniform_table` | every row of a table with parents is uniform, so the parents do nothing |
| `rows_not_summing` | rows with a negative value or a sum other than 1 |
| `duplicate_rows` | a parent that makes no difference: its states all give the same rows, as `add_edge` leaves them |
| `extreme_probability` | probabilities within 0.001 of 0 or 1 (exact 0 and 1 are taken as deliberate) |
| `unnamed_state` | states named "state0", "State 1" and the like |
| `isolated_node` | a node with no arcs |
| `large_table` | five or more parents, or more than 64 rows |
| `unreachable_nodes` | a group of nodes cut off from the rest, so evidence on one side never changes the other |
| `does_not_compile` | the network doesn't compile, for a reason not listed above |
| `large_clique` | the compiled network has a clique of more than 100,000 entries, so queries are slow |

The UnBBayes Assistant runs the same check (#720).

## 5. Over HTTP: ChatGPT, claude.ai and other remote clients

Some apps don't start a program on your computer: they connect to a URL. ChatGPT ("Add custom MCP
server") and claude.ai custom connectors are like that. For them, start the server with `--http`:
it then serves MCP's Streamable HTTP transport at `http://127.0.0.1:PORT/mcp` instead of stdio.

```sh
export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"   # a long random token; keep it secret
java -Djava.awt.headless=true -jar /absolute/path/to/unbbayes-mcp.jar \
  --root /absolute/path/to/bayes-networks --http 8765
```

The server prints its address on stderr. Every request must carry the header
`Authorization: Bearer <token>`. Without `UNBBAYES_MCP_TOKEN` or `--token`, the server makes a
token and prints it. It listens on this computer only (`127.0.0.1`) unless you give `--host`.

**Claude Code** can use it directly:

```sh
claude mcp add --transport http unbbayes http://127.0.0.1:8765/mcp \
  --header "Authorization: Bearer $UNBBAYES_MCP_TOKEN"
```

**ChatGPT** can't start a local server itself ("Not directly. ChatGPT connects to remote MCP
servers", [OpenAI](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)).
Where your workspace offers it, OpenAI's
[Secure MCP Tunnel](https://developers.openai.com/api/docs/guides/secure-mcp-tunnels) is the
simplest route. Its `tunnel-client` runs on your computer and starts the stdio server itself
(`--mcp-command "java -Djava.awt.headless=true -jar ... --root ..."`), so you don't need `--http`
or a public URL.

**claude.ai and ChatGPT's *Server URL* option** reach your server from their own computers, so it
needs a public **HTTPS** address. What each app asks for (tried live on 2026-12-15 with 1.1.0): **claude.ai**'s
*Add custom connector* detects the sign-in method *API key* and sends the token as `Authorization: Bearer`, so the
token mode works as is. **ChatGPT**'s *Add custom MCP server* form offers *OAuth*, *No authentication* or *OAuth or no
authentication*, with no field for a fixed token or header; HTTP mode has no OAuth yet (#1989), so a short test on the
example networks uses `--no-auth` (loopback only, read-only), with the tunnel stopped right after. If Cloudflare's
free quick tunnel answers `429`, use a named tunnel on your own Cloudflare account. Put a tunnel in front of it (for example Cloudflare Tunnel, ngrok or Tailscale
Funnel; ChatGPT also offers its own secure tunnel), and give the app the tunnel's URL ending in
`/mcp` and the token. Before you do:

- Use a folder with only the networks you want to share as `--root`: whoever has the URL and the
  token can open every network in it.
- Add `--read-only` unless the model must build or save networks.
- Use the generated token or `openssl rand -hex 24`, never a word or a password you use elsewhere:
  a wrong token is refused and logged, but never locks anyone out, so a guessable one can be tried
  without limit.
- Stop the server (Ctrl-C) when you are done.

| Option | Default | Meaning |
|---|---|---|
| `--http PORT` | off (stdio) | serve Streamable HTTP on this port; `0` picks a free one |
| `--host HOST` | `127.0.0.1` | address to listen on; `0.0.0.0` lets other computers connect |
| `--token TOKEN` | `UNBBAYES_MCP_TOKEN`, else a new one | bearer token, at least 16 characters, 8 different ones, printable ASCII, no spaces; `openssl rand -hex 24` makes a good one |
| `--no-auth` | off | no token; only allowed when the host is a loopback address. Never combine it with a tunnel: a tunnel forwards to `127.0.0.1`, so anyone with its address could use the server |
| `--allow-origin ORIGIN` | loopback origins only | a browser origin to accept (repeatable); others get 403 |

`--call-log FILE` (or `UNBBAYES_MCP_CALL_LOG`) and `--call-log-args` work in HTTP mode too. They are in the
[user guide](../user-guide/mcp.md#settings), with what a line has. `CallLog` writes the lines, and only `McpMain` turns it on: a
server that embeds `McpServer`, such as the web server, keeps no log.

How it is built, and the decisions behind it, are in the [design](mcp-server-design.md).

## Where the numbers come from

When the model fills tables from several kinds of evidence (your data, published studies and its
own judgement), it can record where each number came from, so you can see which rest on data,
which on research and which on a guess:

- `set_cpt` takes `source` (`data`, `literature`, `llm` or `user`), an optional `reference` (a
  query, a citation or a URL) and an optional `range` (`[low, high]`), for the whole table or per
  row.
- `set_cpt_from_counts` builds a table from counts, such as the result of a SQL `GROUP BY` the
  model ran through another connector: `counts: [{given, state, count}]`. With `prior_weight`, the
  current table counts as that many pseudo-cases per row, so a handful of cases does not override a
  sensible estimate. It records `source: data` and the counts behind each row, and lists the rows it
  found no counts for.
- `get_cpt` shows the provenance of the table and of each row that differs; `describe_network`
  and `check_network` count the rows per source for each node.
- `save_network` keeps it next to the network in `<file>.provenance.json`; `open_network` reads it
  back. The `.net` file itself is unchanged. The side file also remembers which tables you have not set
  yet, so a saved network that still has default tables does not come back as "every table is set".

Try: "Build a network for click-through rate by device. Here are the counts by device and click:
mobile/yes 30, mobile/no 970, desktop/yes 50, desktop/no 950. Use set_cpt_from_counts, then tell me
where each number came from."

The [action layer page](action-layer.md) has the details.

## Tools

The tools are the actions of the [action layer](action-layer.md), one each, with an optional
`network` argument (the id that `new_network`, `create_network`, `open_network` and `bayes_update` return; without
it, the network used last). See the action layer page for the arguments, and the
[server's README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/README.md) for the options,
limits and protocol details.

## Learning from data

`load_data`, `learn_network` and `fit_cpts` need the UnBBayes Learning plug-in. The server offers them when its jar is on the
class path. Without it they aren't in the tool list, and the server's instructions tell the assistant why.

**The downloads include it from 1.4.0:** every zip and the Claude Desktop extension have it as `lib/unbbayes.learning.jar`,
and there is nothing to set up. A server you built from the source doesn't have it. Add it to the build's `lib` folder (this
downloads the published plug-in and checks its SHA-256), then start the server as usual:

```sh
tools/release/mcp/add-learning.sh mcp/target/lib
```

By hand, take `unbbayes.learning-1.17.0-dist.zip` from the
[Learning release](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v1.17.0) and save its
`unbbayes.learning-1.17.0.jar` as `unbbayes.learning.jar` in the `lib` folder next to `unbbayes-mcp.jar`. The name matters:
`unbbayes-mcp.jar` looks for that file. To run without the learning tools, delete it.

[Step 11 of the tutorial](../tutorials/mcp.md#11-learn-from-data) has an example.

## Troubleshooting

- **The client says the server failed to start.** Run the same command (the launcher, or
  `java ... --root ...`) yourself in a terminal: errors (a wrong path, a missing `lib/` folder, an
  old Java) are printed on stderr. The launcher uses, in order, `UNBBAYES_JAVA`, the `runtime/`
  folder next to it, `JAVA_HOME`, then the usual install places and the `PATH`.
- **The extension does not start in Claude Desktop.** Open Settings → Extensions → UnBBayes and
  read its log. "no Java 17 or later found" means the launcher found no Java; install one or set
  `UNBBAYES_JAVA`. To try the launcher yourself, unzip the `.mcpb` file and run
  `server/unbbayes-mcp --help`.
- **`path_not_allowed`.** The file is outside the `--root` folders. Move it in, or add another
  `--root`.
- **`401` over HTTP.** The token is missing or wrong: the header must be exactly
  `Authorization: Bearer <token>`.
- **`403` over HTTP.** The request came from a web page on another site (its `Origin` header).
  Add that origin with `--allow-origin` if you trust it.
- **`timeout`.** The network is too big for the time limit (`--timeout-seconds`, 30 by default),
  which applies to every tool call. `learn_network` and `fit_cpts` (offered when learning is installed) have
  their own limit, `--learn-timeout-seconds` (120 by default); past it the network stays open and unchanged.
  So it does when soft evidence isn't on its numbers after 20 s: give it to fewer nodes, or ask for less in one call.
- **`busy`.** An earlier call timed out and its inference is still running in the background; the
  server refuses every call until it ends, because two inferences at once could corrupt each
  other. Retry later, or restart the server.

## Making the downloads

`tools/release/mcp/` builds the zips from a built server (`mvn -DskipTests install` at the root,
then `mvn package` in `mcp/`):

```sh
tools/release/mcp/package.sh zip                   # unbbayes-mcp-<version>.zip (needs Java 17+)
tools/release/mcp/package.sh jlink macos-aarch64   # with a Java runtime for this machine
tools/release/mcp/smoke-test.sh target/mcp-release/unbbayes-mcp-<version>-macos-aarch64 --no-system-java
```

The zips land in `target/mcp-release/`. `jlink` copies only the Java modules the server needs:
those `jdeps` finds in the jar, in `lib/` and in the Learning plug-in (`java.base`, `java.desktop`, `java.management`,
`java.naming`, `java.prefs`, `java.rmi`, `java.sql`, `jdk.xml.dom`), plus `jdk.localedata` for
English and Portuguese formats. The runtime is about 50 MB. To build for another system, give that
system's JDK as a third argument, of exactly the same release as the JDK that runs `jlink`.
`fetch-jdk.sh` downloads one of the JDKs pinned in `tools/release/mcp/jdks.txt` (Temurin
release, URL and SHA-256 per platform) and checks its SHA-256:

```sh
jdk=$(tools/release/mcp/fetch-jdk.sh windows x64 /tmp/jdks)
tools/release/mcp/package.sh jlink windows-x64 "$jdk"
```

`smoke-test.sh` unpacks nothing: give it an unzipped folder. It starts the launcher, sends
`initialize`, `tools/list`, `open_network` (asia.net) and `query` over stdin, then the tutorial's step 9 up to
`bounds`, then `load_data`, `learn_network` and `fit_cpts` on 20 rows, and checks the answers; `--no-system-java` hides the system's Java and checks that the server ran on the bundled
`runtime/`. The **MCP packages** workflow (`.github/workflows/mcp-packages.yml`) builds every zip
on Linux and runs the smoke test on Linux, Windows and macOS, on every change to the server;
on `main` and when started by hand (`workflow_dispatch`) it also keeps the zips as workflow
artifacts, together with the Claude Desktop extension (`unbbayes-mcp-1.0.0.mcpb`; the release also carries `unbbayes-probability-skill.zip`, the skill that sends Claude to UnBBayes on a probability question, #1778; built by
`extension/build.sh` and checked by unpacking it and starting its launcher; #1021). On a tag `mcp-v*` the workflow attaches
every file to a draft release.

**UnBBayes Learning in the downloads (#1008).** `package.sh` and `extension/build.sh` both call `add-learning.sh`, which
puts the published plug-in into `lib/` as `unbbayes.learning.jar`. Its version, URL and SHA-256 are in
`tools/release/mcp/learning.txt`; the build stops if the file has another SHA-256. The manifest of `unbbayes-mcp.jar` names
`lib/unbbayes.learning.jar` in its `Class-Path`, so the launchers need no change, and Java skips the file where it is missing.

**Release checklist** (besides the [checks every release makes](docs-on-release.md#release-checklist-line)):

- [ ] `tools/release/mcp/learning.txt` names a **published** Learning release, the newest one that works with the core in
      `mcp/pom.xml`. After changing it, run `mvn -f mcp/pom.xml verify -Dunbbayes.learning.jar=<its jar>`.
- [ ] `smoke-test.sh` passed on the zip that needs Java, on the four with Java inside and on the unpacked `.mcpb`. Its last
      line says "learning from data" for each. The Apple-silicon zip isn't started on a pull request, and the workflow
      doesn't fail when a macOS check does, so read those jobs on the release branch.
- [ ] `lib/unbbayes.learning.jar` is in all six files on the draft release.
- [ ] The [worked example](../tutorials/mcp-expert-data.md) passes on the zip that needs Java, unzipped from the draft release:
      `python3 mcp/eval/demo_expert_data.py --server <its folder>` ends with "All checks passed."
- [ ] The "Learning from data" section above is on the live site **before** the release is published: the server's
      instructions link to it.

## Registry listings

**Status: prepared, not listed.** Listing is under Rommel's accounts, so each registry waits for his OK (#1313).
Searched on 2026-12-16: the official registry's API (names containing "bayes", "bayesian": one unrelated
energy-modelling server, no discrete Bayesian-network server), the search pages of Glama and mcp.so (no UnBBayes
listing), and web searches for the three others. None
turned up a discrete-BN server, but only the official registry's list could be queried by program; Glama,
Smithery and mcp.so were checked through search results, so say "the first" only after looking at their sites by hand.

| Registry | What it takes | What is in the repository | Who does the last step |
|---|---|---|---|
| **Official MCP registry** | A `server.json` (schema `2025-12-11`) with an `mcpb` package: the release URL of the `.mcpb` and its `fileSha256` (the registry doesn't check the hash, clients do). Namespace **`org.unbbayes/*`** (Rommel, 2026-12-16), verified by a TXT record on the apex of `unbbayes.org`; the publish signs in with the matching private key. | `mcp/registry/server.json`, `tools/release/mcp/registry.py`, `.github/workflows/mcp-registry.yml`; one-time setup below | Rommel: the TXT record, the `mcp-registry` environment and its secret, approving each run |
| **Glama** | The repository is indexed on its own; a `glama.json` at the repository root names the maintainers who may claim it (organization repositories must use the file). Claiming signs in on glama.ai. | `glama.json` (maintainer `rommelnc`) | Rommel: claim the listing |
| **Smithery** | **Not possible now.** smithery.ai's notice (read 2026-12-16): its accounts, API keys, CLI and API stopped on 2026-10-31; it stays only as a public directory of curated, verified servers, now run by Arcade, and `smithery.ai/new` and its docs return 404. There is nothing for us to publish to; if its directory later takes submissions, list it then. | nothing | nobody (Rommel's yes to Smithery is moot) |
| **mcp.so** | A GitHub issue "Submit MCP Server: ..." in `chatmcp/mcpso` with the name, repository, website, licence, install command and a config snippet. | the text below | Rommel: file the issue, or tell us to |

The same icon goes everywhere: the UnBBayes mark (`src/main/resources/icons/brand/unbbayes-512.png`), as the `.mcpb` already has (#1674).

**The entry and its hash.** `mcp/registry/server.json` holds the entry of the last release. Do not edit its
version, URL or hash by hand: `registry.py generate` writes them from the built `.mcpb`, and the **MCP packages**
workflow does that on every build, checks the result against the registry's JSON Schema and keeps it as
`server.json` next to the packages. At a release:

```sh
python3 tools/release/mcp/registry.py generate --version 1.2.1 --mcpb target/mcp-release/unbbayes-mcp-1.2.1.mcpb \
    --out mcp/registry/server.json            # the file name must be the name uploaded to the release
python3 tools/release/mcp/registry.py check mcp/registry/server.json --mcpb target/mcp-release/unbbayes-mcp-1.2.1.mcpb --require-schema
mcp-publisher validate mcp/registry/server.json     # the registry's own validator
```

Publishing is the **MCP Registry** workflow (`mcp-registry.yml`), run by hand on the release tag after the GitHub
release exists: `gh workflow run mcp-registry.yml --ref mcp-v1.2.1`. It builds the entry from the `.mcpb` on that
release (checked against the release's `SHA256SUMS`), validates it, signs in with the DNS key and publishes once. It
waits in the `mcp-registry` environment for Rommel's approval.

(`--require-schema` needs `pip install jsonschema`.) **After listing**, test the listing itself, not our files:

```sh
python3 tools/release/mcp/registry.py smoke --name org.unbbayes/unbbayes-mcp --version 1.2.1 --run-server
```

It asks the registry for that name and version, downloads the `.mcpb` the entry points to, compares its SHA-256 with
the listed one, unpacks it and starts the server through `smoke-test.sh`. The other registries have no stable
programmatic listing, so each is checked once by hand, from its own page: install from the listing in Claude Desktop
and ask a probability question, and note the result on #1313.

**One-time setup of the official registry (Rommel).** The registry's
[DNS authentication](https://modelcontextprotocol.io/registry/authentication) proves that we control `unbbayes.org`:
a TXT record holds the *public* key, and the publish step signs in with the *private* key. Rommel makes the key on his
Mac, so the private key never goes through a chat, a log, a commit or an agent. The record format and the commands
below are the registry's own (its authentication page, "DNS Authentication", and its
[GitHub Actions page](https://modelcontextprotocol.io/registry/github-actions), "DNS authentication"), checked on
2026-12-16 against the registry's docs at `modelcontextprotocol/registry` and tried with a throwaway key
(public key 44 base64 characters, private key 64 hex characters).

1. **OpenSSL that has Ed25519.** The Mac's own `/usr/bin/openssl` (LibreSSL) does not: it says `Algorithm Ed25519 not found`.
   Use Homebrew's: `brew install openssl`, and call `/opt/homebrew/bin/openssl` below.
2. **Make the key pair in a private, empty folder, and print only the public record:**

   ```sh
   O=/opt/homebrew/bin/openssl
   umask 077; cd "$(mktemp -d)"
   $O genpkey -algorithm Ed25519 -out key.pem
   echo "unbbayes.org. IN TXT \"v=MCPv1; k=ed25519; p=$($O pkey -in key.pem -pubout -outform DER | tail -c 32 | base64)\""
   ```

3. **Add the record in Cloudflare** (the DNS of `unbbayes.org`): type `TXT`, name `@` (the **apex**: a record under
   `_mcp-auth` or any other name is not seen), content `v=MCPv1; k=ed25519; p=<the 44 characters printed above>`
   (Cloudflare adds the quotes itself). The apex already has other TXT records (Maven Central's); keep them. Check it:
   `dig +short TXT unbbayes.org | grep MCPv1`. If the key is ever replaced, **delete the old record**: a stale one is tried first and the sign-in fails.
4. **Make the environment.** GitHub, `UnBBayes/unbbayes` > Settings > Environments > New environment `mcp-registry`:
   Required reviewers: Rommel; Deployment branches and tags: tag rule `mcp-v*`. Without this the secret would be open to
   every repository writer (the registry's docs warn about the same).
5. **Store the private key as a secret of that environment, without showing it** (still in the same folder):

   ```sh
   $O pkey -in key.pem -noout -text | sed -n '/priv:/,/pub:/p' | sed '1d;$d' | tr -d ' :\n' \
     | gh secret set MCP_PRIVATE_KEY --env mcp-registry --repo UnBBayes/unbbayes
   ```

6. **Delete the key file:** `rm -P key.pem` (the secret is the only copy; if it is lost, make a new pair, replace the
   TXT record and the secret). Keep a copy in a password manager if you prefer, never in the repository.

The workflow reads only `MCP_PRIVATE_KEY`, passes it to `mcp-publisher login dns --domain unbbayes.org` through the
environment (never a command line), and that is the only secret of this workflow.

**Click-through steps once mcp-1.2.1 is published** (Rommel's yes to the official registry, Glama and mcp.so is on #1313,
2026-12-16; nobody but Rommel submits anything under his accounts). Do them in this order; each takes a few minutes.

*Official registry* (needs the one-time setup above): `gh workflow run mcp-registry.yml --ref mcp-v1.2.1`, approve the
`mcp-registry` environment in the Actions run, then check:
`python3 tools/release/mcp/registry.py smoke --name org.unbbayes/unbbayes-mcp --version 1.2.1 --run-server`.

*Glama* ([claim FAQ](https://glama.ai/mcp/faq): free, no form; access comes from the GitHub repository):
1. `glama.json` (already at the repository root, maintainer `rommelnc`) must be on `main` before this.
2. Sign in at glama.ai with GitHub (`rommelnc`) and connect the account.
3. Open `https://glama.ai/mcp/servers/UnBBayes/unbbayes` (the listing appears after Glama indexes the repository; on
   2026-12-16 it answered 404 and a search for "unbbayes" found nothing). If it is still 404 a week after the
   release, add the server with the "Add server" button on glama.ai/mcp/servers and give the repository URL.
4. Open the listing's `/admin` page. Because an organization owns the repository, access comes from `glama.json` at
   the next repository sync (a few minutes to hours); reload `/admin` until it shows the edit options.
5. In the admin pages: check the description, set the icon (`src/main/resources/icons/brand/unbbayes-512.png`), and
   note anything its "Discovery score" checklist asks for. Tell us the listing URL: it goes on #1313 and the docs.

*mcp.so* (a GitHub issue in [`chatmcp/mcpso`](https://github.com/chatmcp/mcpso), as other submitters do; I
could not find a formal template, so this follows the pattern of recent "Submit MCP Server: ..." issues):
1. Open https://github.com/chatmcp/mcpso/issues/new while signed in as `rommelnc`.
2. Title: `Submit MCP Server: UnBBayes (org.unbbayes/unbbayes-mcp)`.
3. Body (paste, then replace `<version>` once):

   ```text
   Submitting a new MCP server for mcp.so listing.

   - **Name**: UnBBayes
   - **GitHub**: https://github.com/UnBBayes/unbbayes (folder `mcp`)
   - **Website**: https://unbbayes.org/unbbayes/developer/mcp-server/
   - **Install**: download unbbayes-mcp-<version>.mcpb from https://github.com/UnBBayes/unbbayes/releases/tag/mcp-v<version> and open it in Claude Desktop (needs Java 17+); or unzip unbbayes-mcp-<version>.zip and run its unbbayes-mcp launcher (see its README.txt)
   - **License**: LGPL-3.0
   - **Official MCP Registry**: org.unbbayes/unbbayes-mcp

   **Description**: Build, edit and query Bayesian networks with exact inference (junction tree) from Claude, ChatGPT or any MCP client. Open and save .net/.xml/.ubf files, set evidence, query posteriors, d-separation, expected utilities, learn tables from counts. stdio and Streamable HTTP. Runs on your computer, no network calls, no language model inside: the numbers come from exact inference.
   ```

4. Submit, and note the issue link on #1313. Check the listing on mcp.so after it appears (search "unbbayes"), install
   it from there in Claude Desktop and ask a probability question; note the result on #1313.

A Portuguese version of the install steps is [Usar o UnBBayes a partir de um chat com IA](../pt/servidor-mcp.md).
