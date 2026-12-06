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

**Claude Desktop and other clients** take a JSON entry like this one, in their MCP settings file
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
  The model calls `new_network`, `add_node`, `add_edge`, `set_cpt` and `query`, and should answer
  about 15.4%, the number UnBBayes returns.
- "Open asia.net. What is the probability of tuberculosis for someone who visited Asia?" (5%)
- "In car_buyer.net, which test should I do first?" (`expected_utilities`: transmission, 42.8)
- "Are smoking and a visit to Asia independent in asia.net? And if we know the X-ray result?"
  (`d_separated`)
- "Save the network as disease.net." Then open it in the UnBBayes editor.

The model sees each tool's description, which tells it to use the numbers UnBBayes returns and to
ask you for probabilities it doesn't have. A table it had to leave at its default is flagged in
every result ("still defaults"), so you can tell when numbers are not yet yours.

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
  counts the rows per source for each node.
- `save_network` keeps it next to the network in `<file>.provenance.json`; `open_network` reads it
  back. The `.net` file itself is unchanged.

Try: "Build a network for click-through rate by device. Here are the counts by device and click:
mobile/yes 30, mobile/no 970, desktop/yes 50, desktop/no 950. Use set_cpt_from_counts, then tell me
where each number came from."

The [action layer page](action-layer.md) has the details.

## Tools

The tools are the actions of the [action layer](action-layer.md), one each, with an optional
`network` argument (the id that `new_network` and `open_network` return; without it, the network
used last). See the action layer page for the arguments, and the
[server's README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/README.md) for the options,
limits and protocol details.

## Troubleshooting

- **The client says the server failed to start.** Run the `java ... --root ...` command yourself in
  a terminal: errors (a wrong path, a missing `lib/` folder, an old Java) are printed on stderr.
- **`path_not_allowed`.** The file is outside the `--root` folders. Move it in, or add another
  `--root`.
- **`timeout`.** The network is too big for the time limit (`--timeout-seconds`, 30 by default).
