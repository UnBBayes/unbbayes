# UnBBayes MCP server

A [Model Context Protocol](https://modelcontextprotocol.io) server for UnBBayes (issues #139, #186,
#487). MCP clients (Claude Code, Claude Desktop, IDEs, agents) start it as a child process and talk
to it over stdin/stdout. It lets them **build, open, query and save** Bayesian networks and influence
diagrams. Every number comes from UnBBayes (exact inference with the junction tree algorithm). The
server makes no network calls and calls no LLM.

Its tools are the actions of the core's **action layer** (`unbbayes.actions`, #486): the same
actions the UnBBayes Assistant uses, documented in
[`docs/developer/action-layer.md`](../docs/developer/action-layer.md). The how-to for users is
[`docs/developer/mcp-server.md`](../docs/developer/mcp-server.md).

## Tools

Every action is a tool: `new_network`, `create_network`, `open_network`, `save_network`,
`describe_network`, `add_node`, `remove_node`, `rename_node`, `set_states`, `add_edge`,
`remove_edge`, `move_node`, `get_cpt`, `set_cpt`, `compile`, `set_evidence`, `clear_evidence`,
`query`, `d_separated`, `expected_utilities`, `check_network`, `undo`, `redo`, `batch`.

- **Several networks at once.** `new_network`, `create_network` (a whole network from one spec,
  #734) and `open_network` return the network's id as
  `network` (`n1`, `n2`, ...). Every other tool takes an optional `network` argument; without it,
  the tool works on the network used last.
- **Results** are the action layer's wire form, in `structuredContent` and as text (`add_node`, `add_edge`,
  `rename_node` and `move_node` also return an `inverse`: an action and arguments that take it back):
  `{"ok": true, "action", "summary", "data", "undoable", "network"}`, or
  `{"ok": false, "action", "error": {"code", "message", "hint"}, "network"}` with `isError: true`.
- **Annotations**: `readOnlyHint` is true for the tools that change nothing (`describe_network`,
  `get_cpt`, `compile`, `query`, `d_separated`, `expected_utilities`, `check_network`).
- **Resources**: `network://{id}` is `describe_network` of an open network.

## Build

Java 17 or later and Maven. From the repository root:

```sh
mvn -q -DskipTests install      # installs the UnBBayes core into the local Maven repository
cd mcp
mvn verify                      # builds target/unbbayes-mcp.jar (+ target/lib) and runs the tests
```

`mvn verify` runs the unit tests and an end-to-end test that starts the jar and speaks MCP over
pipes: it opens, queries, builds a network, and checks that stdout carries only JSON-RPC and that no
Swing user-interface class is loaded. The module is a separate Maven project, not a module of the
root pom.

The jar needs the `lib/` folder next to it (the core and its dependencies). To install it somewhere
else, copy `target/unbbayes-mcp.jar` together with `target/lib/`.

## Downloads without Maven

`tools/release/mcp/` makes the release zips (issue #739): `package.sh zip` (jar, `lib/`, the
launchers, a README; needs Java 17+) and `package.sh jlink <platform>` (the same with a trimmed
Java runtime in `runtime/`, which the launchers use first). `smoke-test.sh` starts an unzipped
download and checks `initialize`, `tools/list`, `open_network` and `query`. The **MCP packages**
workflow builds them all. Details: [`docs/developer/mcp-server.md`](../docs/developer/mcp-server.md#making-the-downloads).

## Claude Desktop extension

`extension/` packs the server as a Claude Desktop extension (`.mcpb`, issue #679):
`manifest.json`, a launcher that finds Java 17+ (`server/unbbayes-mcp`, `.cmd` on Windows) and
`build.sh`, which stages the jar and `lib/` and runs the MCPB tool (needs Node.js):

```sh
mvn verify && extension/build.sh   # writes target/unbbayes.mcpb
```

`ExtensionManifestTest` checks that the manifest lists the server's tools and the pom's version;
`ExtensionLauncherIT` tests the launcher's Java search with a fake `java`, and starts the real jar.

## Run

```sh
java -Djava.awt.headless=true -jar target/unbbayes-mcp.jar --root /path/to/networks
```

| Option | Default | Meaning |
|---|---|---|
| `--root DIR` | (required) | a folder the tools may open and save networks in; repeat for several. Paths outside, and symbolic links that leave it, are refused. |
| `--read-only` | off | offer only the tools that change no network and write no file (as the first prototype) |
| `--max-file-mb N` | 20 | largest file `open_network` reads |
| `--max-nodes N` | 5000 | most nodes in a network |
| `--max-clique-entries N` | 20000000 | most entries in all clique tables after compiling |
| `--max-networks N` | 8 | networks kept open; the least recently used one is closed |
| `--timeout-seconds N` | 30 | time limit of each tool call |
| `--debug` | off | turns on the core's debug output (on stderr) |

stdout carries only JSON-RPC messages, one per line. Logs, the core's console output and `--debug`
output go to stderr.

**Time limit:** the limit applies to every tool call. The core cannot cancel an inference, so a call
that times out is reported as a `timeout` error, the network it ran on is closed (the abandoned
thread may still be using it), and until that thread ends every call, on any network, is refused
with a `busy` error: junction-tree propagation shares buffers within the process, so two inferences
at once could corrupt each other's results (issue #812). Retry later; if `busy` persists, restart
the server (most MCP clients restart it when it exits or on reconnect) and use a smaller network or
a longer `--timeout-seconds`.

**Start-up:** on an Apple silicon Mac (Java 21), `initialize` answers about 0.08 s after the
process starts, and opening asia.net plus the first query take 0.03 s more (3 runs, measured with a
small Python client on 2026-12-04).

## Protocol notes

- Written against MCP revision 2025-06-18 (tools with `inputSchema` and `structuredContent`; the
  stdio transport). An `initialize` asking for 2025-03-26 or 2024-11-05 is answered with that
  revision; any other request gets 2025-06-18.
- JSON-RPC 2.0 is handled by a small hand-written loop on `org.json` (already a dependency of the
  core), so the module adds no dependency.
- Supported methods: `initialize`, `ping`, `tools/list`, `tools/call`, `resources/list`,
  `resources/templates/list`, `resources/read`; notifications are accepted and ignored. Requests
  are handled one at a time.
- HTTP (decision 7 of the LLM plan) comes later; stdio first.

## Licence

LGPL-3.0, like UnBBayes.
