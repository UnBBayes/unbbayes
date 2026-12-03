# unbbayes-mcp (prototype)

A read-only [Model Context Protocol](https://modelcontextprotocol.io) server for UnBBayes. MCP clients
(desktop assistants, IDEs, agents) start it as a child process and talk to it over stdin/stdout. It
lets them open a Bayesian network and ask UnBBayes for posterior probabilities. Every number comes
from UnBBayes' junction tree algorithm. The server makes no network calls and calls no LLM.

This is a **prototype** of step 1 of the design proposal in issue #138 (tracked in #139). The
proposal has not been approved by the maintainers yet; names, options and output shapes may change.

## Tools

| Tool | Arguments | Returns |
|---|---|---|
| `open_network` | `path`: a `.net` (Hugin), `.dne` (Netica) or `.xml` (XMLBIF) file inside an allowed folder; absolute, or relative to the first `--root` | `id`, `format`, `nodeCount`, `edgeCount`, `cliqueTableEntries`, `sha256` of the file, `warnings` (`code`, `node`, `line`, `message`), `alreadyOpen` |
| `list_nodes` | `id` | for each node: `name`, `type` (`chance`, `decision`, `utility`), `states`, `parents`, `children` |
| `query` | `id`, `evidence`, `targets` | `posteriors` (node → state → probability), `probabilityOfEvidence`, the `evidence` used, `algorithm`, `sha256` |

`evidence` maps node names to findings:

```json
{
  "A": "yes",
  "S": {"state": "no"},
  "D": {"not": "yes"},
  "X": {"likelihood": [0.8, 0.2]}
}
```

A plain string or `{"state": ...}` is hard evidence, `{"not": ...}` is negative evidence and
`{"likelihood": [...]}` is likelihood (virtual) evidence, one number >= 0 per state in the order of
`list_nodes`. `targets` lists chance nodes; omit it for all of them.

`query` is stateless: every call starts from the network without evidence. Impossible evidence,
unknown nodes or states, paths outside the allowed folders and exceeded limits are returned as tool
errors (`isError: true`) whose text is `{"error": {"code": "...", "message": "..."}}`.

Text that comes from the file (the network name, node descriptions, warning messages) is placed
under `untrusted` or flagged in `dataNotice`: it can contain prompt-injection text, so clients
should treat it as data.

Expected utilities, d-separation, CPTs and the other tools of #138 are later steps. Decision and
utility nodes are listed, but `query` returns posteriors of chance nodes only.

## Build

Java 17 or later and Maven. From the repository root:

```sh
mvn -q -DskipTests install      # installs the UnBBayes core into the local Maven repository
cd mcp
mvn verify                      # builds target/unbbayes-mcp.jar (+ target/lib) and runs the tests
```

`mvn verify` runs the unit tests and an end-to-end test that starts the jar and speaks MCP
(`initialize`, `tools/list`, `tools/call`) over pipes. The module is a separate Maven project, not a
module of the root pom.

The jar needs the `lib/` folder next to it (the core and its dependencies). To install it somewhere
else, copy `target/unbbayes-mcp.jar` together with `target/lib/`.

## Run

```sh
java -Djava.awt.headless=true -jar target/unbbayes-mcp.jar --root /path/to/networks
```

| Option | Default | Meaning |
|---|---|---|
| `--root DIR` | (required) | a folder the tools may read from; repeat for several. Symbolic links that leave it are refused. |
| `--max-file-mb N` | 20 | largest file `open_network` reads |
| `--max-nodes N` | 5000 | most nodes in a network |
| `--max-clique-entries N` | 20000000 | most entries in all clique tables after compiling |
| `--max-networks N` | 8 | networks kept open; the least recently used one is closed |
| `--timeout-seconds N` | 30 | time limit of `open_network` and `query` |
| `--debug` | off | turns on the core's debug output (on stderr) |

stdout carries only JSON-RPC messages, one per line. Logs, the core's console output and `--debug`
output go to stderr.

About the time limit: the core cannot cancel an inference yet (a cancel flag is planned for stage 2
of #54). A call that times out is reported as an error, and the work may go on in the background;
until it ends, other calls fail at once with a `timeout` error instead of running next to it.

## Register it in an MCP client

Most MCP clients take a JSON configuration with the command that starts a stdio server. Use
absolute paths for the jar and the folders:

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "java",
      "args": [
        "-Djava.awt.headless=true",
        "-jar", "/absolute/path/to/unbbayes/mcp/target/unbbayes-mcp.jar",
        "--root", "/absolute/path/to/your/networks"
      ]
    }
  }
}
```

Where this goes depends on the client (a settings file of the desktop app or the IDE, or a project
file such as `.mcp.json`); see the client's documentation. Then ask, for example: "Open
asia.net and tell me the probability of tuberculosis given a visit to Asia" (0.05).

## Protocol notes

- Written against MCP revision 2025-06-18 (tools with `inputSchema`, `outputSchema` and
  `structuredContent`; the stdio transport). An `initialize` asking for 2025-03-26 or 2024-11-05 is
  answered with that revision; any other request gets 2025-06-18.
- JSON-RPC 2.0 is handled by a small hand-written loop on `org.json` (already a dependency of the
  core), so the module adds no dependency.
- Supported methods: `initialize`, `ping`, `tools/list`, `tools/call`; notifications are accepted
  and ignored. Requests are handled one at a time.

## Licence

LGPL-3.0, like UnBBayes.
