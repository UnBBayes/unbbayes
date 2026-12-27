# UnBBayes MCP server

A [Model Context Protocol](https://modelcontextprotocol.io) server for UnBBayes (issues #139, #186,
#487). MCP clients (Claude Code, Claude Desktop, IDEs, agents) start it as a child process and talk
to it over stdin/stdout; clients that take a URL (ChatGPT, claude.ai, through a tunnel) use the
Streamable HTTP transport with `--http PORT` (#724).
It lets them **build, open, query and save** Bayesian networks and influence diagrams. Every
number comes from UnBBayes (exact inference with the junction tree algorithm). The server makes no
network calls and calls no LLM.

Its tools are the actions of the core's **action layer** (`unbbayes.actions`, #486): the same
actions the UnBBayes Assistant uses, documented in
[`docs/developer/action-layer.md`](../docs/developer/action-layer.md). The how-to for users is
[`docs/developer/mcp-server.md`](../docs/developer/mcp-server.md).

## Tools

Every action is a tool: `new_network`, `create_network`, `open_network`, `save_network`,
`describe_network`, `add_node`, `remove_node`, `rename_node`, `set_states`, `add_edge`,
`remove_edge`, `move_node`, `layout_network`, `set_explanation`, `set_hierarchy`, `get_cpt`, `set_cpt`, `set_cpt_from_counts`, `compile`, `set_evidence`, `clear_evidence`,
`query`, `d_separated`, `expected_utilities`, `check_network`, `undo`, `redo`, `batch`, `set_node_color`,
`set_cpt_noisy_or`, `set_distribution`, `suggest_cpt`, `junction_tree`, `evidence_impact`, `query_scenarios`, `evaluate`,
`rename_network`, `bayes_update`, `bounds`.

- **A question-shaped tool.** `bayes_update` (#1494) takes a base rate and, for each test result, its
  sensitivity and false-positive rate, and answers "how likely is it now?" in one call. It builds a small
  network (the hypothesis, each test a child of it) and queries it, so the number is the junction tree's,
  and it leaves that network open with the findings entered. It returns the posterior after each result.
  Every number is required: a missing one is an error, never a default.
- **Learning from data** (#736): `load_data`, `learn_network` and `fit_cpts`, offered only when the UnBBayes Learning jar
  is on the class path. Every download has it, as `lib/unbbayes.learning.jar` (#1008); a build from the source gets it with
  `../tools/release/mcp/add-learning.sh target/lib`. Without it, `initialize`'s instructions say so. Details:
  [`docs/developer/mcp-server.md`](../docs/developer/mcp-server.md#learning-from-data).
- **Several networks at once.** `new_network`, `create_network` (a whole network from one spec,
  #734), `open_network` and `bayes_update` return the network's id as
  `network` (`n1`, `n2`, ...). Every other tool takes an optional `network` argument; without it,
  the tool works on the network used last.
- **Results** are the action layer's wire form, in `structuredContent` and as text (`add_node`, `add_edge`,
  `rename_node` and `move_node` also return an `inverse`: an action and arguments that take it back):
  `{"ok": true, "action", "summary", "data", "undoable", "network"}`, or
  `{"ok": false, "action", "error": {"code", "message", "hint"}, "network"}` with `isError: true`.
  Every tool lists the shape of its result as an `outputSchema` in `tools/list` (the envelope above, with the
  tool's own `data`), so a client can see it before the call (#1011). A failed call has the same envelope, so
  only `ok` is required; `data` holds what a success returns.
- **Annotations**: `readOnlyHint` is true for the tools that change nothing (`describe_network`,
  `get_cpt`, `compile`, `query`, `d_separated`, `expected_utilities`, `check_network`).
- **Resources**: `network://{id}` is `describe_network` of an open network.

## Build

A JDK 21 or later and Maven: MCP itself targets Java 17, but the core of `main` needs 21. From the repository root:

```sh
mvn -q -DskipTests install      # installs the UnBBayes core into the local Maven repository
cd mcp
mvn verify                      # builds target/unbbayes-mcp.jar (+ target/lib) and runs the tests
```

`mvn verify` runs the unit tests and an end-to-end test that starts the jar and speaks MCP over
pipes: it opens, queries, builds a network, and checks that stdout carries only JSON-RPC and that no
Swing user-interface class is loaded. With `-Dunbbayes.learning.jar=$(../tools/release/mcp/fetch-learning.sh /tmp/learning)`,
as in CI, `LearningIT` also runs the learning tools with the published Learning plug-in; without it that test is skipped. The module is a separate Maven project, not a module of the
root pom. CI runs these tests in `.github/workflows/mcp-tests.yml` on every push to main and on
pull requests that change `mcp/` or the core's action layer (`src/main/java/unbbayes/actions/`).

The jar needs the `lib/` folder next to it (the core and its dependencies). To install it somewhere
else, copy `target/unbbayes-mcp.jar` together with `target/lib/`.

## Downloads without Maven

`tools/release/mcp/` makes the release zips (issue #739): `package.sh zip` (jar, `lib/` with the published Learning plug-in, the
launchers, a README; needs Java 17+) and `package.sh jlink <platform>` (the same with a trimmed
Java runtime in `runtime/`, which the launchers use first). `smoke-test.sh` starts an unzipped
download and checks `initialize`, `tools/list`, `open_network`, `query`, `bounds` and the learning tools. The **MCP packages**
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
| `--create-roots` | off | make a `--root` folder that does not exist yet (the extension passes it, so its default folder `~/Documents/UnBBayes` exists on a first start) |
| `--read-only` | off | offer only the tools that change no network and write no file (as the first prototype) |
| `--max-file-mb N` | 20 | largest file `open_network` reads |
| `--max-nodes N` | 5000 | most nodes in a network |
| `--max-clique-entries N` | 20000000 | most entries in all clique tables after compiling |
| `--max-networks N` | 8 | networks kept open; the least recently used one is closed |
| `--timeout-seconds N` | 30 | time limit of each tool call; learning calls get the next one on top |
| `--learn-timeout-seconds N` | 120 | how long the learner may run in one `learn_network` or `fit_cpts` call (learning tools only, see below) |
| `--max-data-file-mb N` | 64 | largest data file `load_data` reads (learning tools only) |
| `--max-data-rows N` | 100000 | most rows in a data set (learning tools only) |
| `--max-data-cells N` | 20000000 | most cells, rows times columns, in all data sets of one open network (learning tools only) |
| `--http PORT` | off | serve Streamable HTTP at `http://HOST:PORT/mcp` instead of stdio (`0`: a free port) |
| `--host HOST` | `127.0.0.1` | address `--http` listens on |
| `--token TOKEN` | `UNBBAYES_MCP_TOKEN`, else generated | bearer token HTTP clients must send (16+ characters, 8+ different ones, printable ASCII, no spaces) |
| `--no-auth` | off | accept HTTP requests without a token; only with a loopback `--host`, and never behind a tunnel |
| `--allow-origin ORIGIN` | | a browser `Origin` to accept besides loopback ones (repeatable) |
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

**Learning calls** (`learn_network`, `fit_cpts`; offered only when the Learning jar is on the class path, #736)
have a limit of their own, `--learn-timeout-seconds`. Past it the call fails with `timeout`, but its network stays
open and unchanged and the other tools keep working: the learner works on a copy, with
inference buffers of its own (each thread has had its own since core 4.49.0). Another learning call gets `busy` until the stopped learner has ended. The server's
own limit for these calls comes later (`--timeout-seconds` plus `--learn-timeout-seconds` for each learning step of a
`batch`), so it acts only if the rest of the call hangs. `load_data` reads files only inside the `--root` folders,
over HTTP too, and no error or log line quotes a row of the data.

**Start-up:** on an Apple silicon Mac (Java 21), `initialize` answers about 0.08 s after the
process starts, and opening asia.net plus the first query take 0.03 s more (3 runs, measured with a
small Python client on 2026-12-04).

## Protocol notes

- Written against MCP revision 2025-06-18 (tools with `inputSchema` and `structuredContent`), and
  supports 2025-11-25 (#724). An `initialize` asking for 2025-11-25, 2025-06-18, 2025-03-26 or
  2024-11-05 is answered with that revision; any other request gets 2025-11-25.
- **Revision 2026-07-28 (stateless, #726)** is served on the same stdio and HTTP transports, per
  request: a request is stateless when `params._meta["io.modelcontextprotocol/protocolVersion"]`
  is `2026-07-28`, else legacy. Stateless clients skip `initialize` and may call `server/discover`
  (versions, capabilities, instructions, `ttlMs`, `cacheScope`); every result has
  `resultType: "complete"`, the list results also carry `ttlMs` and `cacheScope`, and each result's
  `_meta` names the server. `ping` and sessions are gone in that revision (`Mcp-Session-Id` is
  ignored and never issued). Over HTTP the `MCP-Protocol-Version` header must agree with `_meta`,
  `Mcp-Method` is required and must equal the method, and `Mcp-Name` must equal `params.name` (or
  `params.uri` for `resources/read`) on `tools/call`, `prompts/get` and `resources/read`: else `400`
  with error `-32020`. An unsupported revision is `400` with `-32022` (`data.supported`,
  `data.requested`; also for an unknown `MCP-Protocol-Version` header of a legacy client), an
  unknown method `404` with `-32601`. Legacy clients get exactly what they got before.
  A stateless request missing a required `_meta` field (the revision or `clientCapabilities`) is
  malformed: `-32602`, with `400` over HTTP; under a stateless header a batch (array) body is
  `400` with `-32600`. Spec pages: [versioning](https://modelcontextprotocol.io/specification/2026-07-28/basic/versioning),
  [Streamable HTTP](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http),
  [server/discover](https://modelcontextprotocol.io/specification/2026-07-28/server/discover),
  [changelog](https://modelcontextprotocol.io/specification/2026-07-28/changelog).
  Not done: the `Mcp-Param-*` headers, `subscriptions/listen` and multi round-trip requests are not
  used, because the server declares no such tool, subscription or server-initiated request.
- JSON-RPC 2.0 is handled by a small hand-written loop on `org.json` (already a dependency of the
  core), so the module adds no dependency.
- Supported methods: `initialize`, `ping`, `tools/list`, `tools/call`, `resources/list`,
  `resources/templates/list`, `resources/read`, `prompts/list`, `prompts/get` (three guided
  workflows, issue #1012: `build_network`, `explain_belief`, `compare_decisions`); notifications are accepted and ignored. Requests
  are handled one at a time.
- **Streamable HTTP** (`--http`, issue #724, `HttpTransport`): one endpoint, `POST /mcp`, served
  by the JDK's `com.sun.net.httpserver`. Each request gets one `application/json` response (no
  SSE stream: the server sends no requests or notifications); notifications get `202`;
  `GET`/`DELETE` get `405`. No sessions. Refusals: wrong path `404`, bad `Origin` `403` (checked
  first), missing token `401`, not JSON `415`, unsupported `MCP-Protocol-Version` `400`, body over
  4 MiB `413`. Tool calls run one at a time, as on stdio. A failed token is not throttled or locked
  out, on purpose: behind a tunnel every client looks the same, so a lock-out would let anyone
  shut the owner out; the defence is a long random token (the generated one has 256 bits).
  `HttpSecurityTest` (#1014) holds the checks: token near-misses, what a failure answers and logs,
  look-alike origins, no CORS headers. Design and decisions to revisit:
  [`docs/developer/mcp-server-design.md`](../docs/developer/mcp-server-design.md).

## Licence

LGPL-3.0-or-later, like UnBBayes.
