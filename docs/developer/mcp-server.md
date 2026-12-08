# UnBBayes MCP server: use UnBBayes from an LLM

The UnBBayes MCP server lets an LLM app that speaks the
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Code, Claude Desktop, IDE
assistants, agents) build and query Bayesian networks with UnBBayes. When a question needs a
probability ("I tested positive; how likely is the disease?"), the model builds or opens a network,
enters the evidence and quotes the numbers UnBBayes computes, instead of guessing them.

It runs on your machine, reads and writes files only in the folders you give it, and sends nothing
anywhere. (Decision 7 of the [LLM plan](../project/llm-plan.md): local first; a hosted server comes
later.)

## 1. Build it

You need Java 17 or later (21 recommended) and Maven, and a clone of the repository:

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -q -DskipTests install
cd mcp
mvn -q -DskipTests package
```

This makes `mcp/target/unbbayes-mcp.jar` with its libraries in `mcp/target/lib/`. Keep the two
together.

## 2. Pick a folder for your networks

The server only opens and saves files inside the folders you name with `--root`. Make one, and
copy some examples into it if you like:

```sh
mkdir -p ~/bayes-networks
cp ../examples/bn/net/asia.net ../examples/bn/net/car_buyer.net ~/bayes-networks/
```

## 3. Register it in your client

**Claude Code.** Add it with the `claude mcp add` command (check `claude mcp add --help` for the
options of your version), using absolute paths:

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

Claude Desktop shows an install dialog. Pick your networks folder there (the default is
`Documents`), and turn on **Read-only** if the model should never edit or save a network. You
change both later under Settings → Extensions → UnBBayes. The extension uses the Claude plan you
are signed in with: no API key.

It still needs Java 17 or later on your computer (it does not ship one). Its launcher looks in
`UNBBAYES_JAVA`, `JAVA_HOME`, `/usr/libexec/java_home` (macOS), SDKMAN, Homebrew and the `PATH`, in
that order; if it finds none, the extension's log says what to install. To use a particular Java,
set `UNBBAYES_JAVA` to its `java` program.

**Claude Desktop by hand, and other clients,** take a JSON entry like this one, in their MCP settings file
(see the client's documentation for where it goes):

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

## 4. Ask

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
  - `defaultTables`: nodes without a `cpt`. Their tables stay uniform.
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
  back. The `.net` file itself is unchanged.

Try: "Build a network for click-through rate by device. Here are the counts by device and click:
mobile/yes 30, mobile/no 970, desktop/yes 50, desktop/no 950. Use set_cpt_from_counts, then tell me
where each number came from."

The [action layer page](action-layer.md) has the details.

## Tools

The tools are the actions of the [action layer](action-layer.md), one each, with an optional
`network` argument (the id that `new_network`, `create_network` and `open_network` return; without
it, the network used last). See the action layer page for the arguments, and the
[server's README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/README.md) for the options,
limits and protocol details.

## Troubleshooting

- **The client says the server failed to start.** Run the `java ... --root ...` command yourself in
  a terminal: errors (a wrong path, a missing `lib/` folder, an old Java) are printed on stderr.
- **The extension does not start in Claude Desktop.** Open Settings → Extensions → UnBBayes and
  read its log. "no Java 17 or later found" means the launcher found no Java; install one or set
  `UNBBAYES_JAVA`. To try the launcher yourself, unzip the `.mcpb` file and run
  `server/unbbayes-mcp --help`.
- **`path_not_allowed`.** The file is outside the `--root` folders. Move it in, or add another
  `--root`.
- **`timeout`.** The network is too big for the time limit (`--timeout-seconds`, 30 by default).
