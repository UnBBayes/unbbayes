# Design: a collaborative, AI-native web version of UnBBayes

Status: **proposal**, for Rommel and the maintainers to review (#525). Nothing here is
built yet.

## 1. Goal

A web version of UnBBayes with three properties the desktop application lacks:

- **It runs in a browser.** There is nothing to install, and a network can be shared
  as a link.
- **It is collaborative.** Several people edit the same network at the same time and see
  each other's changes live.
- **It is AI-native.** An LLM agent is a participant like a person. It works through the
  same operations a person uses, its edits are visible and attributed, and they can be
  undone. Every number it reports comes from the inference engine.

The existing Spring Boot module (`modules/unbbayes.server.springframework.boot`) is a
skeleton: its endpoints log their arguments and return a failure message, and it was
last changed in September 2025. This design starts from scratch and does not build on
that module (section 11).

## 2. What already exists

| Piece | State | Use here |
|---|---|---|
| Core engine (`src/main/java`, ~113k lines) | Mature: junction tree, I/O, influence diagrams | The engine, unchanged in behaviour |
| Plug-in modules (`modules/`, ~398k lines) | MEBN/PR-OWL, learning, sampling, … | Later phases |
| **Action layer** `unbbayes.actions` (#486, PR #495, open) | 19 validated, undoable actions with JSON schemas; GUI-free; file-access and size limits for servers | **The operation set of the web app** |
| **MCP server** `mcp/` (#487, PR #497, open) | The action layer's actions as MCP tools; stdio, HTTP planned | Reused for agents |
| LLM plan (#444, PR #445, open) | Decisions on providers, tutor mode, MCP hosting | Constraints for section 9 |

The action layer matters most. It already gives a single, validated, undoable set of
operations, and the web app's collaboration model (section 6) is built directly on it.

## 3. Requirements

Functional:

1. Build and edit a Bayesian network in the browser: nodes, states, arcs and CPTs.
   Compile it, enter evidence and see the posteriors.
2. Several people edit one network at once: changes appear for everyone within about
   200 ms, and each person sees who else is there and what they have selected.
3. Agents edit through the same operations, both from the in-app assistant and from
   external clients over MCP. Their edits are attributed and can be undone.
4. Every edit is in a history: who changed what and when. Users can undo their own
   edits, and named versions can be restored.
5. Files can be imported and exported in the desktop formats (`.net`, `.xmlbif`), so the
   web and desktop applications can exchange networks.
6. Later: influence diagrams, learning from data, MEBN.

Non-functional:

- **The same numbers as the desktop application.** The web app uses the same engine,
  with no reimplementation.
- Networks are mostly small to medium: textbook and classroom size, up to a few hundred
  nodes. The cost of inference depends on clique size, so size limits and time limits
  are needed.
- Untrusted users (a public instance, external agents) must not be able to exhaust the
  server.

## 4. Architecture

```
 Browser (React + TypeScript)          External agents (Claude, ChatGPT, …)
  canvas · CPT grid · assistant panel      │ MCP (streamable HTTP)
        │ WebSocket: ops, presence         │
        │ REST: projects, files, auth      │
        ▼                                  ▼
 ┌──────────────── one JVM service (Java 21, Spring Boot) ───────────────┐
 │  Adapters:   WebSocket hub   ·   REST (OpenAPI)   ·   MCP server       │
 │                          │                                             │
 │  NetworkService: one serial executor per open network                  │
 │    validate → apply → append to op log → broadcast                     │
 │                          │                                             │
 │  unbbayes.actions (action layer)  →  unbbayes core (inference, I/O)    │
 │                                                                        │
 │  Assistant: LLM provider client, server-side (keys never in browser)   │
 └────────────────────────────┬───────────────────────────────────────────┘
                              ▼
                PostgreSQL: users, projects, snapshots, op log
```

Every edit, whether it comes from a person's click, a REST script, an MCP agent or the
in-app assistant, becomes **one action-layer action**. It is applied by the same code,
in the same order, and ends up in the same log. The four adapters translate their
protocol into that call and nothing else.

## 5. Decisions

Each decision lists the options considered and the technical reason for the choice.

### 5.1 Engine: keep the Java core

| Option | For | Against |
|---|---|---|
| **Use the Java core as a library** | Identical numbers; 20 years of tested algorithms; MEBN and learning come with it | Ties the backend to the JVM |
| Port the engine to TypeScript/Rust | One language on the server, or inference in the browser | Hundreds of thousands of lines; numerical regressions; MEBN and learning would be years of work |
| Another engine (pgmpy, SMILE) | Existing libraries | Different numbers and features; MEBN/PR-OWL exists only in UnBBayes |

**Decision: use the Java core.** This decides the backend runtime: the service that
holds a network in memory has to be a JVM process.

### 5.2 Backend: one JVM service

The question is whether the backend is a single JVM service or a JVM engine behind a
gateway in another runtime.

| Option | For | Against |
|---|---|---|
| **Single JVM service (Spring Boot 3)** | The network object lives in the same process as the core: no translation, no network hop per query. Mature WebSocket, security and OpenAPI (springdoc) support. An official MCP Java SDK exists, with Spring integration | Heavier framework; slower start-up (irrelevant for a long-running server) |
| Single JVM service (Javalin, Helidon SE) | Small and explicit | Security, persistence and OpenAPI have to be assembled by hand |
| Single JVM service (Quarkus, Micronaut) | Fast start-up; native images | Native images fight the core's reflection-based plug-in loading; no benefit for a long-running server |
| Node/TS gateway (NestJS, Fastify) + JVM engine | The TypeScript ecosystem; Yjs runs natively | **The network model is duplicated**: one copy as gateway state, one as the core's `ProbabilisticNetwork`. Every edit needs translating and keeping consistent, every query is a network hop, and two runtimes have to be deployed and debugged |
| Python (FastAPI) + JPype | The ML ecosystem | Calling Java from Python is fragile; it is still two runtimes in one process |

**Decision: a single Spring Boot 3 service on Java 21.**
- Holding the network in the same process as the engine is the deciding argument.
- Java 21 virtual threads keep blocking I/O (database, LLM calls) cheap without reactive
  code.
- A gateway in another runtime would only pay off with CRDT-based collaboration, and
  section 5.3 rejects that for technical reasons.

### 5.3 Collaboration: a server-authoritative operation log, not CRDTs

| Option | For | Against |
|---|---|---|
| **Server-authoritative ops** (as in Figma's multiplayer, as Figma has described it) | The server validates every op against the whole network before accepting it; there is one total order; the history comes for free | Needs a connection to edit (no offline editing) |
| CRDT (Yjs, Automerge) | Offline editing; merges without a server | **Guarantees that copies converge, not that the result is valid.** A Bayesian network has global invariants: no cycles, each CPT's shape matching the parents' states, each column summing to 1. Two concurrent edits, each valid on its own, can merge into an invalid network. Examples: arcs A→B and B→A added at the same time make a cycle; one user adds a state while another sets the CPT. A merged CRDT cannot reject an op afterwards. |
| Operational transformation | Fine for text | Built for character-level edits; the ops here are coarse and semantic, so there is nothing to transform |

**Decision: server-authoritative ops, using action-layer actions as the ops.**
- **The invariants are global**, and only a single point that orders and validates the
  ops can keep them.
- The action layer already validates every action against the whole network and applies
  nothing when it fails.
- Inference needs one authoritative copy of the network anyway.
- Offline editing is not a requirement for this product.

How it works:

- The client sends `{action, args, baseVersion, clientOpId}`.
- The network's executor runs the action through the action layer:
  - On success, it gives the op the next version number, appends it to the log and
    broadcasts it to every client.
  - On failure, only the sender gets the action layer's error `{code, message, hint}`.
- Ops that touch different parts of the network don't interfere. An op whose target has
  gone, such as a node deleted by someone else, fails validation with a clear hint. The
  client shows the error and the user retries.
- **Clients apply their own op optimistically** and correct it when the broadcast
  arrives. The round trip is one server hop, well within the 200 ms target.
- **High-rate, low-value updates stay out of the log.** Node positions while dragging
  are sent throttled and committed as one `move_node` op on drop. Presence (cursors,
  selection, who is viewing) is ephemeral and never logged.
- **Free-text fields** (node descriptions, notes) use last-writer-wins per field.
  Collaborative text editing can be added later if users ask.

### 5.4 Undo with several people

The desktop application has one undo stack, and #495 keeps that model. With several
editors, a global undo would take back someone else's edit. **Undo is per author:** it
reverts that author's most recent op that can still be reverted, by issuing its inverse
as a new op. This is how multi-user editors usually behave.

This needs one change in the action layer: an action has to be able to produce its
inverse as an action, not only as a Swing `UndoableEdit` (phase 0).

### 5.5 Transport and APIs

| Channel | Protocol | Why |
|---|---|---|
| Editing session | WebSocket (JSON messages) | Two-way and low-latency; ops, broadcasts and presence share one connection |
| Projects, files, auth, scripts | REST with an OpenAPI description (springdoc) | Cacheable, easy to script; the TypeScript client is generated from the OpenAPI description, so the client's types follow the server |
| External agents | MCP over streamable HTTP | Reuses the #497 tool definitions, which come from the action schemas |

### 5.6 Frontend

| Option | For | Against |
|---|---|---|
| **React + TypeScript + React Flow (xyflow)** | Nodes are ordinary components, so the UnBBayes node with belief bars is plain HTML/CSS. Built-in pan, zoom, selection, handles and edge routing. MIT licence; widely used for node editors | Hand-written DOM nodes get slow in the thousands; not a concern at the expected sizes |
| Cytoscape.js | Strong for large-graph analysis and layouts | Nodes are drawn on a canvas, so rich interactive nodes (bars, inline editing) are awkward |
| JointJS (+ commercial JointJS+) | Diagramming features | The useful parts are paid |
| tldraw SDK | A polished canvas with multiplayer | Licence terms for production use need checking; it is built for free-form drawing, not typed graphs |
| Svelte/Vue + a graph library | Smaller bundles | Fewer node-editor libraries |

**Decision: React + TypeScript + React Flow, built with Vite.**
- **Automatic layout:** ELK.js (layered layout, as for DAGs).
- **CPT editor:** a grid component; TanStack Table is headless and MIT-licensed.
- **Server state:** TanStack Query for REST. The editing session's state is applied
  from the op stream into a small client store.

### 5.6.1 The graph editor in detail

**Components**

```
EditorPage
├── Toolbar            add node · layout · compile status · undo/redo (own ops)
├── Canvas             <ReactFlow> with custom node and edge types
│   ├── ChanceNode     name, states with belief bars, evidence marker
│   ├── DecisionNode / UtilityNode   (phase 5)
│   ├── GhostNode / GhostEdge        suggestion layer (section 5.9)
│   └── PresenceLayer  other people's and agents' cursors and selections
├── SidePanel          tabs: Node (states, description) · CPT grid · Evidence
├── AssistantPanel     chat; proposals appear on the canvas as ghosts
└── HistoryPanel       the op log: who, what, when; restore a version
```

**Client state and data flow**

The client keeps one store per open network (Zustand or a similar small store), holding:
- `version`: the last op the server confirmed;
- `nodes`, `edges`, `cpts`: the network as confirmed by the server;
- `pending`: this client's ops the server hasn't confirmed yet;
- `beliefs`: posteriors, tagged with the network version and evidence they were
  computed for;
- `presence`: everyone else's cursor and selection.

React Flow does not own the data. Its `nodes` and `edges` props are derived from the
store, so only the op stream changes the network.

```
user gesture ──► op {action, args, clientOpId} ──► pending (applied optimistically)
                         │ WebSocket
                         ▼
                 server validates and applies
     ┌───────────────────┴──────────────────────┐
  accepted: broadcast {version, op, author}   rejected: {clientOpId, code, message, hint}
     │                                              │
  every client applies it;                      the sender drops it from pending,
  the sender removes it from pending            rolls back and shows the hint
     │
  server recomputes posteriors (debounced) ──► beliefs {version, evidenceId, values}
```

A beliefs message for an older version is ignored, so bars never show numbers for a
network that has since changed.

**Gestures and the ops they send**

| Gesture | Op | Client check before sending (the server still decides) |
|---|---|---|
| Double-click on empty canvas | `add_node` with `x`, `y` | unique default name |
| Drag a node | none while dragging (positions go out as presence); `move_node` on drop | — |
| Drag from a handle to a node | `add_edge` | cycle check on the local graph, so a bad arc is refused instantly |
| Select and press Delete | `remove_node` / `remove_edge` (several at once go in one `batch`) | — |
| Rename in place | `rename_node` | name not already used |
| Edit states in the side panel | `set_states` | at least one state, no duplicates |
| Edit cells in the CPT grid | `set_cpt` for the whole table on commit | each column sums to 1, or the grid offers to normalize |
| Click a state's bar | `set_evidence`, or `clear_evidence` when clicked again | — |
| Ctrl/Cmd+Z | the inverse of this author's latest op (section 5.4) | — |

The action layer has no `move_node` yet: phase 0 adds it, as an action that changes
layout only and leaves the model alone.

**The node component**

```tsx
function ChanceNode({ id, data, selected }: NodeProps<ChanceData>) {
  const beliefs = useBeliefs(id);          // undefined while recomputing
  const evidence = useEvidence(id);
  const send = useSendOp();
  return (
    <div className={cx("node", selected && "selected", data.flagged && "flagged")}>
      <Handle type="target" position={Position.Top} />
      <header>{data.name}</header>
      {data.states.map((s, i) => (
        <button key={s} className={cx("state", evidence === s && "observed")}
                onClick={() => send(evidence === s
                  ? { action: "clear_evidence", args: { nodes: [id] } }
                  : { action: "set_evidence", args: { node: id, state: s } })}>
          <span className="label">{s}</span>
          <span className="bar" style={{ width: pct(beliefs?.[i]) }} />
          <span className="value">{fmt(beliefs?.[i])}</span>
        </button>
      ))}
      <Handle type="source" position={Position.Bottom} />
    </div>
  );
}
```

Node components are memoized, and each one subscribes only to its own slice of the store.
A new set of beliefs therefore re-renders only the bars, which animate their width with
CSS. For large networks, React Flow's `onlyRenderVisibleElements` skips off-screen nodes.

The node in this sketch names the state it sets evidence on (`args: { node, state }`).
The real argument names follow the action layer's schema.

**Evidence: personal or shared**

The structure and the CPTs are shared. **Evidence is per person by default**, because each
viewer explores their own what-if scenario without moving the bars on everyone else's
screen. A person can **share a scenario**: a named set of findings that anyone can apply.
The server computes beliefs per evidence set and caches them by network version and
evidence set. At the expected sizes, that cost is small.

This differs from the action layer, which keeps evidence in its `NetworkSession`. The
service keeps one evidence set per person and passes it to `query` as what-if evidence,
which the action layer already supports.

**Presence**

- Presence messages carry `{author, color, cursor, selection, dragging}`. They are
  ephemeral (section 5.3) and throttled to about 20 per second. The cursor is in
  network coordinates, so each client places it correctly at its own zoom and pan.
- **People** appear as named cursors, and the nodes they have selected get a ring in
  their colour.
- **Agents** have no mouse. Their badge sits on the node their latest op touched, and
  the node briefly flashes when an op lands, so the people watching can see what the agent
  is doing.

**Suggestions on the canvas**

The assistant's proposed ops (section 5.9) are drawn as ghost nodes and edges, with dashed
outlines and the agent's colour. Each ghost has Accept and Reject buttons, and a proposal
made of several ops has Accept all. Accepting sends the ops as the person's own edits,
with the agent recorded as the source.

**Layout**

ELK's layered layout runs in a web worker, so the canvas stays responsive. The result is
sent as one `batch` of `move_node` ops, so it is a single undo step and everyone sees the
same layout.

**Language and accessibility**

- UI strings come from EN and PT message files, as in the desktop application.
- Nodes and states can be reached by keyboard, and the bars have text values for screen
  readers.

**Testing**

Playwright end-to-end tests open two browser contexts and one MCP client on the same
network. They check three things:
- every client converges to the same version;
- a conflicting edit, such as a concurrent arc that would close a cycle, is rejected for
  exactly one of the two clients;
- the bars show the same posteriors as the desktop application.

### 5.7 Persistence

**PostgreSQL**, with:

- **The op log**: one row per accepted op, stored as JSONB with author, time and version.
- **Snapshots**: the whole network in a canonical JSON form, every N ops and at each
  named version. Loading a network means taking the latest snapshot and replaying the
  ops after it.
- **Users, projects and memberships.**

The log gives history, attribution ("which agent changed this CPT?") and version
restore with no extra design.

PostgreSQL rather than a document database, for three reasons:
- appending to the log and updating the snapshot pointer must happen in one transaction;
- JSONB covers the document-shaped data;
- it is the most common relational database to host.

A **canonical JSON form** for a network is needed for snapshots and for the frontend. The
desktop formats stay as import and export only. The action layer's `describe_network` is
a starting point.

### 5.8 Concurrency and isolation in the engine

**Shared static scratch buffers.** The core reuses static mutable buffers to save
allocations, which is safe only with one thread:

- `ProbabilisticTable.temporarySingletonClone1/2`
- `PotentialTable.singletonArrayOfRemovedCellInDataPT`
- `JunctionTree` singleton lists in `absorb`

Two threads propagating **different** networks at the same time would share these
buffers and corrupt each other's results. Each has a static setter that turns the reuse
off (`setToUseSingletonInstanceAsTemporaryClone`,
`setToUseSingletonArrayOfRemovedCellInDataPT`, `setToUseSingletonListsInAbsorb`). The
service turns all three off at start-up.

**Phase 0 must prove this with a test:** many networks propagated in parallel must give
the same posteriors as sequential runs. The test must also look for any other shared
static state.

**One executor per network.** Each open network gets a single-threaded executor (an
actor), so ops on one network never run concurrently. Different networks run in parallel
on virtual threads.

**Heavy jobs** (large compiles, learning, MEBN/SSBN generation) go to a bounded pool with
time limits. Java cannot safely kill a running thread, so #497 closes a network whose
call timed out. If jobs that cannot be stopped become a problem, they move to a separate
worker JVM that can be killed. That is deferred until it is needed.

**Headless.** Classes in `prs` and `io` import AWT and Swing types:
- `java.awt.Color` and `java.awt.Point`, which work with `java.awt.headless=true`;
- `javax.swing.tree` and `unbbayes.gui.HierarchicTree`, used in `NetIO`,
  `SingleEntityNetwork` and `NodeHierarchy`.

Today the tests run under Xvfb, so loading and saving with no display is **unverified**.
Phase 0 adds a test with `-Djava.awt.headless=true`.

### 5.9 AI-native

- **An agent is a participant.** Each agent session gets an author id such as
  `agent:assistant/<user>` or `agent:mcp/<client>`. Its ops go into the same log, it
  shows up in presence, and users can undo its edits.
- **Suggestions.** Following the #138/#444 principle that the user accepts proposals,
  the assistant can write to a **suggestion layer** instead of the network: pending ops
  that are shown highlighted and that a person accepts or rejects. This reuses the op
  format: a suggestion is an op that has not been applied yet.
- **Numbers only from inference.** The assistant reads posteriors through `query` and
  never computes them in the model's text (principle 1 of #444).
- **Keys stay on the server.** LLM calls are made server-side through the provider
  client from #488, so API keys never reach the browser.
- **MCP over HTTP** reuses #497. When an agent connects to a shared network it becomes a
  participant; a network not in a project works as in #497.

### 5.10 Authentication and permissions

- **Login:** OpenID Connect (GitHub, Google) through Spring Security.
- **Roles per project:** owner, editor, viewer.
- **MCP over HTTP:** follows the MCP specification's authorization flow, with personal
  access tokens as a fallback. The current specification needs checking before this is
  built.

### 5.11 Deployment

- **One container:** the Spring Boot jar, which also serves the built frontend as static
  files.
- **Database:** PostgreSQL.
- **Local and small deployments:** Docker Compose.
- **Scaling:** open networks live in memory, so a network's sessions are routed to the
  instance that holds it (sticky routing by network id). One instance is enough for a
  long time.

## 6. Where the code lives

Decision 8 of #444 puts the engine, the action layer and the MCP server in this
repository. The question here is only the web application: the service and the
frontend.

| Option | For | Against |
|---|---|---|
| **A `web/` folder in this repository** | A change to the action layer and its first web user land in one PR. Phase 0 needs action-layer changes (inverse ops, canonical JSON, concurrency), so this is the period when atomic changes matter most. No artifact publishing needed | Two toolchains (Maven, Node) in one repository; CI must use path filters so a frontend change doesn't run the ~13-minute module tests (#424) |
| A separate repository `UnBBayes/unbbayes-web` | Its own CI, release cadence and contributors; the web can deploy continuously while the desktop release waits on its gate (#408) | Needs the core and action layer published as Maven artifacts. GitHub Packages requires a token even to read public Maven packages; Maven Central needs a namespace and signing. Every core change becomes two PRs in two repositories, and versions can drift |

**Recommendation: start in `web/`, and split it out once the action layer's API is
stable and the core is published to Maven Central.** The split is cheap if `web/`
depends on the core only through its Maven coordinates from the start, never through
source paths.

## 7. Phases

Each phase ends with a check that can be tested.

| Phase | Builds | Done when |
|---|---|---|
| 0. Core prerequisites | Concurrency test with the static buffers off; headless I/O test; inverse actions; a `move_node` action; canonical JSON form | A parallel propagation test matches sequential results; a `.net` file loads and saves with `java.awt.headless=true` |
| 1. Service, single user | `NetworkService`, WebSocket and REST, Postgres op log and snapshots, MCP over HTTP | A network built through the API gives the same posteriors as the desktop application (the Asia network, for example); restarting the service loses nothing |
| 2. Web editor, single user | Canvas, CPT grid, evidence, belief bars, import/export, ELK layout | A learner builds and queries a textbook network in the browser |
| 3. Collaboration | Presence, broadcast, per-author undo, roles, version history | Two browsers and one MCP agent edit one network concurrently, with no invalid state and full attribution |
| 4. AI in the app | Assistant panel (from #488/#489), suggestion layer | The assistant proposes a network from a description; the user accepts it op by op |
| 5. Breadth | Influence diagrams, learning from data, MEBN | Each runs within time limits, in a worker pool or worker process |

## 8. Risks

- **Other shared static state** in the core or the plug-ins, especially MEBN. Phase 0
  tests the core; each later feature needs the same test before it is exposed on the
  server.
- **The action layer isn't merged yet** (#495). This design depends on its shape. The
  changes it needs (inverse actions, canonical JSON) should be agreed with its author.
- **A public instance** brings hosting cost, abuse and privacy duties. Size limits, time
  limits and authentication come before any public deployment (decision 7 of #444).
- **Maintainer capacity.** This is a large product. The phases are meant so that each
  one is useful on its own: phase 1 alone gives a hosted MCP endpoint.

## 9. Open questions

1. Is this direction agreed, and does phase 1 replace the plan for a hosted MCP server
   (decision 7 of #444)?
2. Who is the first user of the web app? Learners in a classroom would match decision 1
   of #444.
3. Which licence for `web/`? Using the LGPL core as a library is compatible with most
   choices.
4. Who hosts it, and where?
5. When to split it into its own repository (section 6)?
6. What happens to `modules/unbbayes.server.springframework.boot` and its issues (#313,
   #314, #315, #323)? See section 11.

## 10. Not in scope

- Rewriting the desktop application. It stays, and the file formats keep the two
  interchangeable.
- Offline editing.
- Running inference in the browser.

## 11. The existing server module

The Spring Boot module is Shou's. This design does not change or remove it. If the
design is agreed, Shou decides whether to retire the module and close or redirect its
issues (#313, #314, #315, #323) to the new service.

## Related

#444 and PR #445 (LLM plan), #486 and PR #495 (action layer), #487 and PR #497 (MCP
server), #488 and #489 (assistant), #138 (earlier design), #408 (release gate), #424
(build times).
