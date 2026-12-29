# Web platform: a collaborative, AI-native UnBBayes

**Status:** In review — **Issue:** #525 (PR #526) — **Updated:** 2026-12-04 — **Part
of:** [modernization strategy](strategy.md)

## Problem

To use UnBBayes today, someone has to install Java and a desktop app. To share a network,
they send a file. Nobody can edit a network together with someone else, and LLM agents
can reach UnBBayes only through a local MCP server (#487).

The old Spring Boot module (`unbbayes.server.springframework.boot`) was a
skeleton: its endpoints logged their arguments and returned a failure message, and it was last
changed in September 2025. This design started fresh. Rommel retired the old module (#1561): it is
deprecated in Core 4.49.0 and removed in 4.50.0 (#1564); the replacement is the web server's REST API v1
(`/api/networks`, including `/query` and `/export`, #1329). The old code stays in the git history.

## Goals and non-goals

**Goals**

- **Runs in a browser.** There is nothing to install, and a network can be shared as a
  link.
- **Collaborative.** Several people edit one network and see each other's changes
  within about 200 ms.
- **AI-native.** An agent is a participant like a person: it uses the same operations,
  and its edits are attributed and can be undone. Every number it reports comes from the
  engine.
- **The same posteriors as the desktop app.**

**Non-goals**

- Replacing the desktop app.
- Offline editing (see D3).
- Inference in the browser.

## Design

```mermaid
flowchart TB
    subgraph Browser["Browser · React + TypeScript"]
        CV[Canvas · React Flow]
        SP[CPT grid · evidence]
        AP[Assistant panel]
    end
    EXT[External agents]
    subgraph JVM["One JVM service · Java 21 · Spring Boot"]
        WS[WebSocket]
        REST[REST · OpenAPI]
        MCP[MCP · HTTP]
        NS["NetworkService<br/>one executor per open network<br/>validate → apply → log → broadcast"]
        AL[Action layer] --> CORE[Core engine]
    end
    DB[(PostgreSQL<br/>op log · snapshots)]
    CV & SP --> WS
    AP --> NS
    Browser --> REST
    EXT --> MCP
    WS & REST & MCP --> NS
    NS --> AL
    NS --> DB
```

**Every edit is one action-layer action.** It can come from a click, a script, an MCP
agent or the assistant; in every case it runs through the same code, in the same order,
and goes into the same log. The action layer (#486, PR #495) already validates each
action against the whole network and changes nothing when an action fails.

### How an edit flows

```mermaid
sequenceDiagram
    participant A as Client A
    participant S as Network executor
    participant D as PostgreSQL
    participant B as Client B
    A->>A: apply optimistically
    A->>S: op {clientOpId, baseVersion, action, args}
    S->>S: check role, validate and apply (action layer)
    alt valid
        S->>D: insert op as version n+1
        S-->>A: accepted
        S-->>B: op, version n+1
        S-->>A: beliefs for version n+1 (debounced)
        S-->>B: beliefs for version n+1 (debounced)
    else invalid
        S-->>A: rejected {code, message, hint}
        A->>A: roll back, show the hint
    end
```

- **Ordering.** Each open network has one executor, so its ops run one at a time, and
  each accepted op gets the next version number.
- **Durability.** An op is acknowledged only after it is committed.
- **Idempotency.** The server keeps recent `clientOpId`s per author and network. A resent
  op returns its original result instead of being applied twice. Over the WebSocket an op with a known `clientOpId`, action
  and arguments is the same edit whoever sends it, and the log keeps its first author: a page that was left may have kept an
  edit that a new page, or the same person after signing in, sends again (#3809).
- **Which edits are there.** If `ready` has `logged: true`, a page may send `{type: "logged", clientOpId, ids}`. The answer is
  `accepted`, with those of the ids that are in the log in `result.data.logged`. It comes in order with the network's edits.
  Whoever may read the network may ask (#3809).
- **The largest message.** `ready` has `maxMessage`: the most characters the server takes in one message
  (`unbbayes.web.ws-max-message-size`, 1,048,576 by default). The page doesn't send a larger one. A client that does
  has its connection closed with 1009, and must not send that message again (#3670).
- **Long messages from the server come in pieces** (#3809), so that a large network also opens over a slow connection. A page
  asks for it with `pieces=1` in the connection's address. A message of more than 64 kB (65,536 bytes) then comes as several
  text messages: each starts with `+`, the last one with `.`, and what follows is the next part of the message. A whole message
  starts with `{`. The page answers every piece with `{type: "piece"}`, which is not an edit and counts towards no limit. The
  server has at most 8 pieces on their way, and closes the connection if none is confirmed for 60 seconds
  (`unbbayes.web.ws-confirm-limit-ms`). Without `pieces=1` everything comes whole, as from an older server.
- **A connection that went silent** (#3809). A page can't see a WebSocket ping, so it names itself with `page=<random id>` (16 to
  64 letters, digits or `-`) in the connection's address. The server then sends `{type: "alive"}` as soon as the connection is
  open and every 20 seconds (`unbbayes.web.ws-ping-ms`), before everything that waits and from a timer that never asks the
  database. `ready` has `alive: true`. After 45 seconds without any message, and a random 0 to 5 more, the page opens a new
  connection from its last version. Before the first message it waits 90 seconds, and after a `ready` without `alive` it
  doesn't count. It also connects again when the browser says that the computer is online, unless a network is loading.
- **A page has one place.** If the server still has a connection of the same page id, person and network, the new one takes
  over its place among the open editors in one step, and the old one is closed: nothing more is taken from it. From another
  address the place counts there, if there is room. The id lives only in the page's memory and is new at every load, so a
  duplicated tab has its own. For somebody without an account it decides alone; whoever knew it could end that page's
  connection, and the page would come back by itself.
- **Renaming with sign-in on.** `ready` may say `renameNeedsToken: true`: the network was made before accounts, and a
  rename op must then carry `ownerToken` (#2972).
- **The end of a link.** For a network made before accounts, `ready` has `legacy: true` while its link opens it, and
  `linkEnds`: when that stops, if the operator set a date. `/api/info` gives the same date to an editor whose network opens
  no more: `legacyLinks: {end, claimBy}`, where unclaimed networks are deleted from `claimBy` on (#1349).
- **Shared with me.** For someone who has the network by a share link or as a member, `ready` has `shared: {role,
  member, by, byProviders}`: `viewer` or `editor`, whether they joined it, and the owner's display name with the providers
  they sign in with, because anyone can choose any name. Somebody without an account gets neither of the last two: a link may
  be passed on to anyone (#3434). A viewer's edits are rejected with
  `forbidden_role`. When the role changes, the socket closes with 1013 and the next `ready` has the new one (#1349).
- **Class mode** (#3888). While the owner has switched editing off for everybody else, `ready` has `onlyOwnerEdits: true` for the
  owner, and for whoever could edit without that; for them `shared.role` is `viewer`. When the owner switches it, the same people
  get `{type: "editing", onlyOwnerEdits, role}`, without `role` for the owner, and **stay connected**: a class behind one address
  must not come back all at once. The message says how it is now. It is sent on the network's executor, so it stands between the
  ops accepted before the switch and those after it, and an edit that arrived before the switch but runs after it is refused.
  Whoever may only view is told nothing. A page that doesn't know the message goes on, and its edits are rejected with
  `forbidden_role`.
- **Conflicts** are ordinary validation failures. For example, an edit to a node someone
  else just deleted fails with a hint.
- **Kept out of the log.** Dragging is sent as presence, and a single `move_node` op is
  sent on drop. Cursors and selections are never logged.
- **Stale numbers.** Beliefs carry the version they were computed for, so the bars never
  show numbers for an older network.

??? note "Reconnect and failures"
    - **Reconnect.** The client reconnects with its last version. The server replays the
      ops after that version from the log; if the log has been compacted, it sends a
      snapshot and the ops after it. The client then resends its pending ops with the
      same `clientOpId`.
    - **Crash before commit.** The op was never acknowledged. The client resends it, and
      the network reloads from its snapshot and log.
    - **Database down.** Edits are refused and the network shows as read-only, because
      accepting edits that could be lost would split the history. Queries keep working.
    - **Two instances own one network.** The unique `(network, version)` key makes one
      insert fail, and that instance steps down.
    - **A slow client.** Its outbound buffer is bounded, so presence is dropped first,
      then the client is disconnected and catches up on reconnect. The network itself isn't counted, everybody who opens it
      at one version shares its text, and of the beliefs only the newest wait. Only a ping and `alive` overtake what waits. Whoever comes
      back and has missed so many edits that they would fill half the buffer gets the whole network instead (#3809).
    - **A full executor queue.** Ops are rejected with `busy` rather than letting latency
      grow.

### Findings in the core

- **Shared static buffers.** These are not safe when several networks propagate at the
  same time:
    - `ProbabilisticTable.temporarySingletonClone1/2`;
    - `PotentialTable.singletonArrayOfRemovedCellInDataPT`;
    - the singleton lists in `JunctionTree.absorb`.

  Two threads propagating different networks share these buffers and corrupt each
  other's results. Each buffer has a static setter that turns the reuse off, and the
  service turns all three off at start-up. **A test must prove this is enough.**
- **Headless.** `NetIO`, `SingleEntityNetwork` and `NodeHierarchy` use Swing tree classes
  (`unbbayes.gui.HierarchicTree`). The tests run under Xvfb today, so loading files with
  `java.awt.headless=true` is **unverified**.
- **Missing actions.** The action layer has no `move_node`. It produces undo only as Swing
  `UndoableEdit`s, not as inverse actions. It has no canonical JSON form of a network.

### Data

PostgreSQL holds users, projects and roles, plus each network's **append-only op log**
and periodic **snapshots** in a canonical JSON form. Loading a network means taking the
latest snapshot and replaying the ops after it. This gives history, attribution ("which
agent changed this CPT?") and version restore. The desktop formats (`.net`, `.xmlbif`)
are used only for import and export.

Ops are logged with their arguments as sent. So that a replay under newer code finds the same
nodes, the service's sessions find nodes **by exact name only** (`NetworkSession.setExactNodeNames`,
#749): looser lookups that help a model, such as by label (#693), never apply to logged ops.
Clients take names from `describe_network`. The service's action registry also leaves out the
actions it refuses (`ActionRegistry.standardWithout`), so not even a `batch` can reach them.

### Graph editor

React Flow renders each node as an ordinary component, so the UnBBayes node with its
belief bars is plain HTML/CSS. The client store holds the confirmed network, its own
pending ops, beliefs and presence. React Flow only renders what the store holds, so only
the op stream changes the network.

| Gesture | Op |
|---|---|
| Double-click the canvas | `add_node` |
| Drag a node, then drop | `move_node` (presence while dragging) |
| Connect two nodes | `add_edge` (cycle checked locally first, for instant feedback) |
| Delete | `remove_node` / `remove_edge`, several in one `batch` |
| Edit states / the CPT grid | `set_states` / `set_cpt` (columns must sum to 1) |
| Click a state's bar | `set_evidence` / `clear_evidence` |
| Ctrl+Z | the inverse of this author's latest op |

- **Presence.** People appear as named cursors and coloured selections. An agent appears
  as a badge on the node it last touched.
- **Suggestions.** The assistant's suggestions appear as dashed ghost nodes and edges
  with Accept and Reject buttons.
- **Layout.** ELK runs in a web worker, and its result is one `batch` of `move_node` ops.
- **Languages.** UI strings come in EN and PT.

??? note "Node component sketch"
    ```tsx
    function ChanceNode({ id, data }: NodeProps<ChanceData>) {
      const beliefs = useBeliefs(id);
      const evidence = useEvidence(id);
      const send = useSendOp();
      return (
        <div className="node">
          <Handle type="target" position={Position.Top} />
          <header>{data.name}</header>
          {data.states.map((s, i) => (
            <button key={s} className={evidence === s ? "state observed" : "state"}
                    onClick={() => send(evidence === s
                      ? { action: "clear_evidence", args: { nodes: [id] } }
                      : { action: "set_evidence", args: { node: id, state: s } })}>
              {s} <span className="bar" style={{ width: pct(beliefs?.[i]) }} />
            </button>
          ))}
          <Handle type="source" position={Position.Bottom} />
        </div>
      );
    }
    ```
    - **Rendering.** Nodes are memoized and each one subscribes only to its own slice of
      the store, so new beliefs re-render only the bars.
    - **Argument names** follow the action layer's schema; the ones above are
      illustrative.

## Key decisions

- **D1. Use the Java core as the engine.** It gives identical numbers and keeps MEBN,
  which exists nowhere else. A port would take years.
- **D2. One Spring Boot 4 service on Java 21.** (It said Spring Boot 3 until 2026-12-06; open-source support for 3.5, the last 3.x line, ended on 2026-06-30.) The network lives in the same process as
  the engine. Virtual threads keep blocking I/O cheap.
- **D3. The server orders and validates every op; no CRDT.** A CRDT guarantees that copies
  converge, not that the merged network is valid. The cost is no offline editing.
- **D4. Undo per author, by sending the inverse op.** A global undo would take back other
  people's edits. If an undo no longer applies, it fails like any op.
- **D5. WebSocket for editing, REST for everything else, MCP for agents.** All three call
  one `NetworkService`, which checks the role on every op.
- **D6. React + TypeScript + React Flow.** Nodes are rich components. ELK does the layout,
  and TanStack Table is the CPT grid.
- **D7. PostgreSQL with an op log and snapshots.** History and attribution come for free.
- **D8. One executor per network, with the static buffers turned off.** Ops on one network
  never run concurrently. Heavy jobs run in a bounded pool with time limits.
- **D9. Agents are participants.** Their ops are logged under an agent author and can be
  undone. Proposals can go to a suggestion layer that a person accepts. LLM keys stay on
  the server.
- **D10. OIDC login (GitHub, Google) with owner, editor and viewer roles.** There are no
  passwords to store.
- **D11. One container, with sticky routing by network.** Open networks live in memory.
  The `(network, version)` key keeps two instances from writing the same network.
- **D12. Start in a `web/` folder in this repository.** Phase 0 changes the action layer,
  so atomic PRs help. The web app depends on the core only through its Maven coordinates,
  so it can be split out later.
- **D13. Evidence per person, with shared named scenarios.** One person exploring doesn't
  move everyone's bars. Beliefs are cached by version and evidence set.

**Backend (D2)**

| Option | For | Against |
|---|---|---|
| **One JVM service** | Network and engine in one process; mature WebSocket, security and OpenAPI support; an official MCP Java SDK | Heavier framework |
| Node gateway (NestJS, Fastify) + Java engine | TypeScript everywhere; Yjs | Two copies of the network model to keep consistent; a network hop on every query; two runtimes |
| Python + JPype | The ML ecosystem | Calling Java from Python is fragile |

**Collaboration (D3)**

| Option | For | Against |
|---|---|---|
| **Server-ordered ops** | The whole network is validated before an op is accepted; one history | No offline editing |
| CRDT (Yjs, Automerge) | Offline editing; no server needed to merge | Concurrent A→B and B→A merge into a cycle, and a CRDT cannot reject an op afterwards |
| Operational transformation | Good for text | Made for character edits; these ops are coarse and semantic |

**Frontend (D6)**

| Option | For | Against |
|---|---|---|
| **React Flow** | Nodes are React components; MIT licence | DOM rendering gets slow in the thousands of nodes |
| Cytoscape.js | Handles very large graphs | Canvas-drawn nodes make interactive bars awkward |
| JointJS, tldraw | Polished diagramming | The useful parts are paid, or the licence needs checking; tldraw is built for free-form drawing |

**Where the code lives (D12)**

| Option | For | Against |
|---|---|---|
| **A `web/` folder here** | Atomic changes while the action layer changes; no publishing needed | Two toolchains; CI needs path filters (#424) |
| A separate repository | Its own CI and release cadence | Needs the core published (GitHub Packages needs a token even to read); two PRs per core change |

## Risks and open questions

- **Risk: other shared static state** in the core or the plug-ins, especially MEBN. Test
  each feature for it before exposing it on the server.
- **Risk: the action layer needs additions.** It is merged (#486, PR #495), but this design
  needs `move_node`, inverse actions and the canonical JSON form. Phase 0 adds them.
- **Risk: cost.** One busy network fans every op out to every client; batching broadcasts
  into frames helps. Recompute cost depends on clique size, so the action layer's
  `setMaxCliqueEntries` limit matters. These figures are estimates to measure in phase 1.
- **Risk: a public instance** brings abuse and privacy duties. It needs rate limits,
  authentication and no file access, and agent changes may need to go through
  suggestions.
- **Security:** text inside a network, such as a node description, is data and never
  instructions to an agent (prompt injection). Each agent session has its own rate
  limits.
- **Question:** failover. One instance is assumed for now. If the instance holding a
  network dies, another instance reloads the network from its snapshot and log, and
  clients resend their in-flight ops by `clientOpId`.
- **Question:** what to monitor. Likely op latency, rejections by code, propagation time
  and timeouts, and reconnects.
- **Decided (2026-12-08):** the web server is the hosted MCP endpoint (#444 decision 7). It
  serves `/mcp`, local only for now, with a bearer token from an environment variable until
  login exists (D10), and depends on the `mcp` module's artifact (D12). Order: #725, a
  McpServer refactor in `mcp/`, then phase 1 slice 7 (#851).
- **Question:** who is the first user? Learners in a classroom would match #444
  decision 1.
- **Resolved (2026-12-09):** `web/` is LGPL-3.0, like the root `LICENSE.txt`. **Question:** who pays?
- **Question: hosting is undecided** (Rommel approved the design for now, 2026-12-05). Options
  for a Spring Boot service plus PostgreSQL, with rough monthly costs that are estimates:
  one small VPS running Docker, about $5-15 (cheapest, but we run backups and updates);
  a managed platform with managed Postgres, about $20-50 (less upkeep, cost grows with
  traffic); or an institutional server, $0 in cash (needs an operator and an agreement).
  One instance is enough for phase 1. Decide before the public deploy. Before any public
  deploy, `GET /api/networks` (#904) must list only the caller's networks (login, D10): today it
  lists every network, which is fine only while the server is local.
- **Question:** how are old ops replayed after an action changes? Each op stores its
  action schema version.
- **Question:** what happens to the old server module and its issues (#313, #314, #315,
  #323)? That is Shou's call.

## Plan

| Phase | Builds | Done when |
|---|---|---|
| 0. Core prerequisites | Concurrency test with the buffers off; headless I/O test; inverse actions; `move_node`; canonical JSON | Parallel propagation matches sequential runs; a `.net` file loads headless |
| 1. Service | `NetworkService`, WebSocket, REST, op log, MCP over HTTP | Posteriors match the desktop app; a restart loses nothing |
| 2. Editor | Canvas, CPT grid, evidence, bars, import/export, layout | A learner builds and queries a textbook network in the browser |
| 3. Collaboration | Presence, per-author undo, roles, history | Two browsers and an MCP agent edit one network with no invalid state |
| 4. AI in the app | Assistant panel (#488, #489), suggestions | The assistant proposes a network, and the user accepts it op by op |
| 5. Breadth | Influence diagrams, learning, MEBN | Each runs within time limits |
