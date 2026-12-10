# MCP server: design

Status: **superseded** by the [MCP server design](../design/mcp-server.md) (#730), which keeps its
decisions and adds the case for the server and an evaluation. Written 2026-12-05 for #724. Builds on the [LLM plan](../project/llm-plan.md)
(direction B, decision 7) and on what is already merged: the stdio server (#139, #186) and its
action-layer tools (#487). The user guide is [MCP server](mcp-server.md).

## Goal

People who use a chat or coding app (Claude Desktop, claude.ai, Claude Code, ChatGPT, IDE
assistants) can ask a question that needs a probability and get UnBBayes's answer: open or build a
network, look at nodes and tables, enter evidence, run exact inference, and explain the result with
numbers that come from UnBBayes, not from the model.

## Where we are

| Piece | State |
|---|---|
| `mcp/` module: stdio server, 34 tools (21 when this was written) (every action of the [action layer](action-layer.md)), `network://` resources | merged (#141, #191, #497) |
| `--root` allow-list, `--read-only`, size and time limits | merged |
| Claude Desktop extension (`.mcpb`, one click) | PR #680 (#679) |
| Streamable HTTP transport | this design, slice 1 (#724) |
| Hosted, multi-user endpoint | web platform, #715 slice 7 |

## Clients and the transport each needs

Checked against the vendors' pages on 2026-12-05.

| Client | Transport | Notes |
|---|---|---|
| Claude Code | stdio (also remote HTTP) | `claude mcp add ...` |
| Claude Desktop | stdio, or a `.mcpb` extension | uses the user's Claude plan; no API key |
| claude.ai custom connectors | remote Streamable HTTP | reached from Anthropic's cloud: public HTTPS on port 443; OAuth, API key or no sign-in |
| ChatGPT ("Add custom MCP server") | remote Streamable HTTP | public HTTPS, or OpenAI's Secure MCP Tunnel; full MCP is for Business/Enterprise/Edu on the web |

So stdio covers the local apps, and one HTTP transport covers the rest. A remote client also needs
the server to be **reachable** (public HTTPS) and **protected** (a token or OAuth).

## Decisions

### D1. One jar, two transports

`java -jar unbbayes-mcp.jar --root DIR` serves stdio, as today. Adding `--http PORT` serves the
**Streamable HTTP** transport on `POST /mcp` instead. Both use the same request handler
(`McpServer.handleLine`), so tools, limits and file rules are identical.

The HTTP side is the JDK's built-in `com.sun.net.httpserver.HttpServer`: no new dependency, no
servlet container. It answers each POST with one `application/json` response (the spec lets a server
choose JSON over an SSE stream; this server sends no server-to-client requests or progress, so it
needs no stream). Notifications get `202 Accepted`. `GET` and `DELETE` get `405`, which the spec
allows when there is no stream and no session.

*Revisit* if we add progress notifications for long inferences or learning (they need SSE).

### D2. Keep the hand-written protocol code; don't adopt the Java MCP SDK yet

The official Java SDK (`io.modelcontextprotocol.sdk:mcp`, v2.2.0, Java 17+) brings Jackson, Project
Reactor, a JSON-schema validator, SLF4J and, for HTTP, Jakarta Servlet. Its API for the newest
revision (2026-07-28) is marked as subject to change until 3.0. Our server needs about 300 lines of
protocol code on `org.json`, which the core already ships, and starts in about 0.1 s.

*Revisit* when the SDK reaches 3.0, or when we need a feature that is costly to write by hand
(SSE streams, OAuth resource-server metadata, tasks).

### D3. Protocol revisions

The server answers `2025-11-25` (newly supported), `2025-06-18`, `2025-03-26` and `2024-11-05`,
echoing the client's choice. Over HTTP it checks the `MCP-Protocol-Version` header against the same
list and does not use sessions (`Mcp-Session-Id` is optional in those revisions and removed in the
next).

The latest revision, **2026-07-28**, is stateless: no `initialize`, a mandatory `server/discover`,
`resultType` on every result and new headers. It is served too (#726), next to the older ones on the
same transports: a request is stateless when its `params._meta` names the revision, so one server
speaks both eras without a mode switch. Details and the few things not done are in
[`mcp/README.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/README.md#protocol-notes).

### D4. Security

The file rules don't change with the transport: only `--root` folders, symbolic links that leave
them are refused, size, node, clique and time limits apply.

HTTP adds:

- **Bind to loopback by default** (`127.0.0.1`). `--host 0.0.0.0` must be asked for.
- **Bearer token by default.** `--token`, or the `UNBBAYES_MCP_TOKEN` environment variable (better:
  it stays out of the process list); otherwise the server makes a random one and prints it on
  stderr. Compared in constant time. `--no-auth` is refused unless the host is loopback.
- **Origin check** against DNS rebinding: a request with an `Origin` header that is not a loopback
  address or one named with `--allow-origin` gets `403`, as the spec requires.
- **Body limit** of 4 MiB (`413`), `Content-Type: application/json` required (`415`).
- One request at a time (the tools share state), like stdio.

For a remote client, the advice in the guide is: a scratch folder as `--root`, `--read-only` unless
the model must build networks, a long random token, and HTTPS through a tunnel (cloudflared, ngrok,
Tailscale Funnel, or OpenAI's Secure MCP Tunnel).

*Revisit:* OAuth 2.1 (protected resource metadata, Client ID Metadata Documents). The spec makes
authorization optional, claude.ai accepts an API key or no sign-in, and ChatGPT recommends OAuth. A
per-user hosted endpoint needs it; a person exposing their own server through a tunnel can use a
token. Decide with #715.

### D5. Tools

The tools stay one-to-one with the action layer, so the menus, the UnBBayes Assistant and MCP never
drift apart. The common requests map onto them: open a file (`open_network`), list nodes
(`describe_network`), a CPT (`get_cpt`), marginals (`query`), evidence (`set_evidence`,
`clear_evidence`), propagate (`query` compiles and propagates as needed).

"Explain the result" comes from new **actions**, not MCP-only tools: evidence impact
(#722, being designed for the Assistant) and the most probable explanation (the LPE plug-in). Once
they are in the action layer, the MCP server lists them with no MCP code.

### D6. Packaging and install

| Who | How |
|---|---|
| Claude Desktop | `.mcpb` extension (#679) |
| Claude Code, other stdio clients | `java -jar ... --root ...` (documented) |
| ChatGPT, claude.ai | `--http` + a tunnel, documented step by step (follow-up issue) |
| Everyone, later | a jlink bundle with its own Java, an MCP registry listing |

### D7. Relation to the web platform (#715)

The web platform's slice 7 plans "MCP over HTTP, reusing the action registry". That service is
multi-user, with its own network store and sign-in. This jar is single-user and local. To avoid two
protocol implementations, the web server can depend on `unbbayes-mcp` and call `McpServer` (or a
session-aware variant of it); the question is noted on #715.

## Decisions to revisit

1. Adopt the Java MCP SDK (D2): at SDK 3.0, or when SSE/OAuth are needed.
2. MCP revision 2026-07-28 (D3).
3. OAuth for remote clients, and who hosts a public endpoint (D4, D7).
4. SSE streams for progress on long calls (D1).
5. Bundling a Java runtime (D6).
