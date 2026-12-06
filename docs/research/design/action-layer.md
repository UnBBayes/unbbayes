# The action layer: one set of operations behind every front end

**Status:** Reviewed — **Issue:** [#806](https://github.com/UnBBayes/unbbayes/issues/806) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-06 —
**Code:** [`ActionRegistry`](../../../src/main/java/unbbayes/actions/ActionRegistry.java),
[`NetworkSession`](../../../src/main/java/unbbayes/actions/NetworkSession.java),
[`StructureActions`](../../../src/main/java/unbbayes/actions/StructureActions.java),
[`ActionResult`](../../../src/main/java/unbbayes/actions/ActionResult.java),
[`unbbayes.prs.undo`](../../../src/main/java/unbbayes/prs/undo/),
[`McpTools`](../../../mcp/src/main/java/unbbayes/mcp/McpTools.java),
[`EditorWorkspace`](../../../src/main/java/unbbayes/gui/assistant/EditorWorkspace.java)

## Summary

UnBBayes now has four front ends that change networks: the Swing editor, the UnBBayes Assistant,
the MCP server for LLM clients, and a planned web platform. They must agree on what "add a node" or
"set a table" means, how it is checked, how it is undone and what it reports. The **action layer**
(`unbbayes.actions`) is the answer: 22 named actions with JSON in and JSON out, validated before
they change anything, recorded as the editor's own undoable edits. The main trade-off is that some
state lives *beside* the model, in the session (evidence, "default table" flags, the compiled
junction tree), and every path that changes the model without going through an action must
reconcile it by hand. Bug [#789](https://github.com/UnBBayes/unbbayes/issues/789) is one case of
that; the drifts in [#810](https://github.com/UnBBayes/unbbayes/issues/810) are others. The first
improvement we would make is to fix those drifts, then guard them with invariant tests over random
action sequences: a failed call changes nothing, edit + undo gives the state before, undo + redo
gives the state after, and no call returns `internal`.

## Context

**What had to work.** In early December 2026 the LLM plan
([#444](https://github.com/UnBBayes/unbbayes/issues/444), [`llm-plan.md`](../../project/llm-plan.md))
set two directions at once: an assistant *inside* UnBBayes, and UnBBayes as a tool *for* LLMs
through MCP. Both need to build and query networks without a mouse. The plan's principle 3 says it
directly: "one action layer for everyone". Two other principles shape the layer:

- **Principle 1, numbers come from inference.** A model must never state a probability that no tool
  returned. So every result carries structured data, not only prose.
- **Principle 4, ask, don't invent.** A table the user never set must stay visibly unset. So the
  layer flags default tables.

The same week, the web platform design ([#525](https://github.com/UnBBayes/unbbayes/issues/525),
[`web-platform.md`](../../design/web-platform.md)) made the same layer its op format: "every edit is
one action-layer action", stored in an op log and replayed.

**Constraints.**

- **An old core.** UnBBayes has been in development since 2001. The model classes
  (`ProbabilisticNetwork`, `ProbabilisticNode`, `PotentialTable`) are mutable and changed directly in
  many places, by the core and by plug-ins. The editor's controllers, such as
  [`SENController`](../../../src/main/java/unbbayes/controller/SENController.java), mix model
  changes with Swing dialogs (`insertEdge` shows a `JOptionPane` on an invalid parent).
- **Plug-ins** load through the Java Plug-in Framework (JPF), and headless use of the core was
  unverified when the layer started.
- **Java 8 target, no new dependency.** The core compiles for Java 8 and builds with JDK 21
  ([`AGENTS.md`](../../../AGENTS.md)). `org.json` was already a core dependency, so the layer uses it.
- **Undo had just landed.** ADR-002 (the undo/redo design of the editor, issue #12) chose one
  `javax.swing.undo.UndoableEdit` per operation over whole-network snapshots or model events.
  `NodeEdit` records one node's name, description, states and table; `NodeGroupEdit` records nodes
  and arcs added or removed, with the children's tables. The action layer reuses these.
- **Speed of delivery.** The layer ([#486](https://github.com/UnBBayes/unbbayes/issues/486),
  PR [#495](https://github.com/UnBBayes/unbbayes/pull/495)), the MCP server
  ([#487](https://github.com/UnBBayes/unbbayes/issues/487), PR
  [#497](https://github.com/UnBBayes/unbbayes/pull/497)) and the assistant (PRs
  [#499](https://github.com/UnBBayes/unbbayes/pull/499),
  [#508](https://github.com/UnBBayes/unbbayes/pull/508)) were written and reviewed by AI agents in
  one stack, with a maintainer directing, and merged on 2026-12-04. Later additions came as
  small PRs (#592, #615, #624, #794).

## The design

```mermaid
flowchart TB
    subgraph Clients
        ED["Swing editor<br/>GraphPane, SENController"]
        AS["UnBBayes Assistant<br/>Assistant → EditorWorkspace"]
        MCP["MCP server<br/>McpServer → McpTools"]
        WEB["Web platform (open PRs)<br/>NetworkService"]
        SC["Scripts and tests"]
    end
    subgraph AL["Action layer · unbbayes.actions"]
        REG["ActionRegistry<br/>name → Action, run() never throws"]
        ACT["Actions<br/>Network/Structure/Table/<br/>Inference/Analysis/History"]
        SES["NetworkSession<br/>evidence · default-table flags ·<br/>compiled cache · undo manager"]
        RES["ActionResult / ActionException<br/>summary + data, or code + message + hint"]
    end
    UNDO["unbbayes.prs.undo<br/>NodeEdit · NodeGroupEdit · NodePositionEdit"]
    CORE["Core model and inference<br/>ProbabilisticNetwork · JunctionTreeAlgorithm"]

    AS --> REG
    MCP --> REG
    WEB --> REG
    SC --> REG
    REG --> ACT --> SES
    ACT --> RES
    SES --> CORE
    ACT --> UNDO
    UNDO --> CORE
    ED -. "mouse edits: model calls,<br/>then the same edit records" .-> UNDO
    ED -.-> CORE
```

Solid arrows are calls through the layer. The dotted arrows matter: the editor's own mouse and
keyboard edits **do not** go through the action layer. They call the 2003-era controllers and then
record the same `UndoableEdit` types (see [Key decision 1](#1-command-objects-or-direct-model-calls)).

### The parts

| Part | Owns | Code |
|---|---|---|
| `Action`, `AbstractAction` | A name, a one-paragraph description written for an LLM, a JSON Schema for the arguments, a read-only flag. `execute` rejects unknown argument names, then calls `run`. | [`Action.java`](../../../src/main/java/unbbayes/actions/Action.java), [`AbstractAction.java`](../../../src/main/java/unbbayes/actions/AbstractAction.java) |
| `ActionRegistry` | The actions by name; `standard()` registers all 22, `batch` included (it is defined here); `run(session, name, args)` synchronises on the session, catches everything and returns a result; `toolDefinitions()` gives MCP's `tools/list`. | [`ActionRegistry.java`](../../../src/main/java/unbbayes/actions/ActionRegistry.java) |
| `NetworkSession` | One network, its file, the evidence (by node name), the default-table flags, the compiled junction tree (a cache keyed by a fingerprint), the undo manager and an open undo group, the limits and the file sandbox. | [`NetworkSession.java`](../../../src/main/java/unbbayes/actions/NetworkSession.java) |
| Action groups | `NetworkActions` (new, open, save, describe), `StructureActions` (nodes, states, arcs, moves), `TableActions` (`get_cpt`, `set_cpt`), `InferenceActions` (compile, evidence, query), `AnalysisActions` (d-separation, expected utilities), [`HistoryActions`](../../../src/main/java/unbbayes/actions/HistoryActions.java) (undo, redo). | [`unbbayes/actions/`](../../../src/main/java/unbbayes/actions/) |
| `ActionResult`, `ActionException` | The wire form: `{ok, action, summary, data, undoable}` or `{ok: false, action, error: {code, message, hint}}`. Twenty stable error codes. | [`ActionResult.java`](../../../src/main/java/unbbayes/actions/ActionResult.java), [`ActionException.java`](../../../src/main/java/unbbayes/actions/ActionException.java) |
| `CanonicalJson` | One text per action call (RFC 8785, narrowed to doubles up to 2^53), so the web server can hash and replay ops byte for byte. | [`CanonicalJson.java`](../../../src/main/java/unbbayes/actions/CanonicalJson.java) |
| Undo backend | `NodeEdit`, `NodeGroupEdit`, `NodePositionEdit`: model-only edits that redraw through a `Runnable` hook. Moved out of `unbbayes.gui.undo` by #592 so the layer has no GUI import. | [`unbbayes/prs/undo/`](../../../src/main/java/unbbayes/prs/undo/) |

Size, from `wc -l src/main/java/unbbayes/actions/*.java src/test/java/unbbayes/actions/*.java` on
`main` at `1efe0a42d`: 3,907 lines of main code in 19 files (`NetworkSession` alone is 727), and
1,240 lines of tests with 62 test methods. All 62 pass
(`mvn -q test -Dtest='unbbayes.actions.*Test'`, JDK 21, headless).

### Adding an action

What a contributor touches today to add one editing action, and what checks it. "Nothing" means a
mistake there ships silently.

| # | Place | Checked by |
|---|---|---|
| 1 | The class, and its line in its group's `all()` (e.g. `StructureActions.all()`) | `ActionRegistryTest.toolDefinitions`, if the author adds the name to its hard-coded list |
| 2 | Validate every argument before the first change | Nothing (review) |
| 3 | Record the change with `session.record(edit)`, so the tree is dropped and undo works | Nothing; a missing call leaves a stale compiled tree |
| 4 | Session bookkeeping: `markDefaultTable`/`markTableSet`, `pruneEvidence`, `renameEvidence` | Nothing ([#810](https://github.com/UnBBayes/unbbayes/issues/810)) |
| 5 | Return `ok(..., edit != null)`, so `undoable` is true only if a step was recorded | A test per action, if written (PR #615 forgot it) |
| 6 | The undo step's name in `ActionResources` and `ActionResources_pt` | Nothing; a missing key fails only when the action runs |
| 7 | [`Assistant.READ_TOOLS` or `EDIT_TOOLS`](../../../src/main/java/unbbayes/assistant/Assistant.java) | Nothing; an action in neither is invisible to the assistant |
| 8 | `McpTools.READ_ONLY_EXTRAS`, if it should run under `--read-only` | Nothing |
| 9 | `ActionRegistry.Batch`'s exclusion list (`new_network`, `open_network`, `undo`, `redo`), if it must not run in a batch | Nothing |
| 10 | The MCP extension's `manifest.json` | `ExtensionManifestTest` |
| 11 | The table in [`action-layer.md`](../../developer/action-layer.md) and the list in [`mcp/README.md`](../../../mcp/README.md) | Nothing |

Two of the eleven are enforced by a shared test, and a third only if the author writes one. The
rest depend on the author knowing the list.

### One request, end to end: an LLM adds a node and sets its table

The user asks Claude, through the MCP server, to model a disease test. The model sends
`tools/call` for `add_node` with `{"name": "Disease", "states": ["yes", "no"]}`.

1. **Transport.** [`McpServer.serve`](../../../mcp/src/main/java/unbbayes/mcp/McpServer.java)
   reads stdin one line at a time and answers each before reading the next. `handleLine`
   dispatches `tools/call` to `callTool`, which calls `McpTools.call("add_node", args)`.
2. **Session by id.** [`McpTools.call`](../../../mcp/src/main/java/unbbayes/mcp/McpTools.java)
   removes the optional `network` argument (an id like `n1`; without it, the network used last)
   and finds that `NetworkSession`. The MCP server, not the layer, owns several sessions and closes
   the least recently used one past `--max-networks`.
3. **Time limit.** `McpTools.run` submits the call to a single worker thread and waits up to
   `--timeout-seconds`, for every tool. On a timeout it calls `shutdownNow`, closes that network and
   starts a new worker. The old thread is not stopped: the core's inference does not check for
   interruption.
4. **Registry.** `ActionRegistry.run(session, "add_node", args)` finds the action, takes the
   session's lock, wraps the arguments in [`Args`](../../../src/main/java/unbbayes/actions/Args.java)
   and calls `execute`.
5. **Argument names.** `AbstractAction.execute` calls `args.allowOnly(schema.names())`, so a
   misspelt argument (`state` instead of `states`) fails as `invalid_arguments` instead of being
   ignored.
6. **Validation.** `StructureActions.AddNode.run` checks, before changing anything: a network is
   open; the name is an identifier (`NetworkActions.checkName`); no node has that name; the states
   pass `checkStates` (at least two, no repeats, no double quotes, at most `maxStates`); the network
   is under `maxNodes`.
7. **Change.** It builds a `ProbabilisticNode`, appends the states, puts the node first in its own
   table, picks a free grid cell if no `x`/`y` was given, calls `net.addNode`, makes the table
   uniform with `CptLayout.setUniform`, and marks it with `session.markDefaultTable`.
8. **Record.** It captures a `NodeGroupSnapshot` of the new node and calls
   `session.record(new NodeGroupEdit(...))`. `record` calls `invalidate()` (drop the compiled
   tree), adds the edit to the open group or to the undo manager, and runs the refresh hook.
9. **Result.** It returns `ActionResult.ok` with the summary "Added node Disease with states yes,
   no; its table is uniform until set_cpt sets it." and `data` with the position and
   `defaultTable: true`.
10. **Back on the wire.** `callTool` puts `result.toJSON()` into `structuredContent`, a text copy
    into `content`, and `isError: !ok`, as the
    [MCP tools specification](https://modelcontextprotocol.io/specification/2025-06-18/server/tools)
    asks for tool execution errors.

Then `set_cpt` takes the same path into `TableActions.SetCpt.run`: it parses the rows against a
[`CptLayout`](../../../src/main/java/unbbayes/actions/CptLayout.java) (last listed parent varies
fastest, as in Hugin `.net` files), checks the sums, captures `NodeEdit.capture` before writing,
clears the default flag and records `NodeEdit.between`. A later `query` compiles through
`ensureCompiled()`, enters the session's findings plus any what-if ones, propagates, reads and
resets, so evidence never stays in the nodes between calls.

### The same request from the editor

There are two editor paths, and only one uses the layer.

- **The assistant's Apply.** The assistant never runs an edit itself.
  [`Assistant`](../../../src/main/java/unbbayes/assistant/Assistant.java) sends the model the
  schemas of a fixed list of read tools (`READ_TOOLS`) and edit tools (`EDIT_TOOLS`). Read calls run
  at once; edit calls become a `Proposal` card. When the user clicks Apply,
  `EditorWorkspace.apply` runs on the Swing thread, refuses if the window is compiled, wraps the
  window's own network and the canvas's `UndoManager` in a new `NetworkSession`, and runs the calls
  as one `batch`. Edit → Undo then shows "Undo" with the batch's name, and takes the whole proposal
  back like a mouse edit. Reads run on a **copy** of the network, made by saving and loading a
  temporary `.net` file, so a query never resets the user's window.
- **The mouse.** Clicking with the node tool runs `SENController.insertProbabilisticNode`, which
  makes a node with two default states and writes 1 into the first table cell, then
  [`GraphPane`](../../../src/main/java/unbbayes/gui/GraphPane.java)`.recordAddedNode` records the same `NodeGroupEdit` type that `add_node` records. Drawing
  an arc runs `GraphPane.onDrawConnectLineReleased` → `insertEdge` → `recordAddedArc`. So the
  undo records are shared, but the validation, the defaults and the messages are not.

## Key decisions

### 1. Command objects or direct model calls

**Chosen:** named command objects (`Action`) with a JSON Schema, run through one registry. New
front ends call the registry. The editor's existing mouse paths were left alone and only share the
undo records.

| Option | For | Against |
|---|---|---|
| **Named actions, JSON in and out, in the core** | One definition gives the MCP tool list, the assistant's tool definitions and the reference page. JSON is what MCP and tool-calling LLMs speak. Usable from scripts and tests with no GUI. | A second path beside the editor's controllers, until the editor is moved over. JSON is weakly typed inside Java (`Args` does the checking by hand). |
| A typed Java facade (`addNode(String, List<String>)`) | Compile-time types; IDE help. | Needs a separate schema for MCP and LLMs, which drifts from the Java signatures. The MCP prototype had such a facade (`NetworkFacade`) and PR #497 deleted it. |
| Route every front end through the editor's controllers | One path, already used by people. | The controllers open dialogs, assume a window, and are hard to run headless; the MCP server would load Swing. |
| Move the editor onto the actions now | Principle 3 fully met: one path. | A large change to `GraphPane` (3,182 lines) and to plug-ins that extend the canvas, before the layer was proven. |

**Why:** the plan needed a headless path fast, and the JSON schema had to exist anyway for MCP.
**Cost:** see [Trade-offs](#trade-offs-in-practice), item 1. The MCP side gained most: PR #497 was
+590 / −2,708 lines, because the prototype's own model code went away.

### 2. Where validation lives

**Chosen:** inside each action, before the first change ("validate everything, then change"),
plus a generic check of argument names in `AbstractAction.execute`.

| Option | For | Against |
|---|---|---|
| **In each action, before any change** | Errors can name the fix ("Its states are [positive, negative]."). A failed call leaves the network as it was, which an LLM agent relies on when it retries. | A discipline, not a mechanism: nothing enforces that the checks come first, and nothing rolls back if an unexpected exception fires after a change. |
| JSON Schema validation only, at the edge | Generic, the same in every client. | Cannot check the network: cycles, duplicate names, row counts, impossible evidence. |
| In the model classes | One place for every caller, the editor included. | The model is 20 years old and changed directly in many places; many setters cannot refuse. |
| Snapshot before each action, restore on any failure | A real transaction, even for bugs. | A copy of the network per call; the editor's object identity (selections, open panels) breaks on restore. ADR-002 rejected this for undo. |

**Why:** the actions know the network and can write the hint. **Cost:** the guarantee holds for
the cases the authors foresaw. For a `RuntimeException`, `ActionRegistry.run` returns `internal`
but undoes nothing. Inside a `batch`, `cancelGroup()` undoes the earlier actions' recorded edits,
not a half-done current one.

### 3. How results and errors are reported

**Chosen:** `ActionRegistry.run` never throws. Every outcome is an `ActionResult` whose wire form
has a one-sentence `summary` for people and models, structured `data` for numbers, an `undoable`
flag, and on failure a stable `code`, a `message` and a `hint`.

| Option | For | Against |
|---|---|---|
| **Result object, never throw; code + message + hint** | Any client can hand any outcome straight to a model. Clients branch on 20 stable codes, never on text. The hint lets an LLM fix its call without a human. | The `undoable` flag and the summary must stay true to what happened, by hand. |
| Java exceptions to the caller | Idiomatic Java. | Every client writes the same catch-and-convert code; MCP needs a result, not a stack trace. |
| Prose only | Simple. | Breaks principle 1: numbers must be read from data, not from text. |

**Evidence that the flag matters:** in PR #615 a no-op `move_node` said `undoable: true` but
recorded nothing, so an agent trusting it and calling `undo` would have deleted the previous node.
It was fixed before merge.

### 4. Synchronous or asynchronous

**Chosen:** actions are synchronous and single-threaded per session. Time limits and threading
belong to the host.

| Option | For | Against |
|---|---|---|
| **Synchronous core; host adds threads and time limits** | Simple to test; the core's inference is not interruptible anyway. Each host picks its model: the Swing thread in the editor, one worker with a timeout in MCP, one executor per network on the web (design D8). | A slow query blocks its caller. In MCP, calls are serial because stdio is read one line at a time with one worker, so a slow query on one network delays calls on all the others (`McpTools.call` is also `synchronized`, which only matters with a concurrent transport such as HTTP, #724). A timed-out thread keeps running; the server can only abandon it (#812). |
| Async API (futures, callbacks) | Natural for servers. | Java 8 core, Swing editor, and nothing to gain while the inference itself cannot be cancelled. |
| Cooperative cancellation inside inference | True time limits. | Changes the junction-tree code; out of scope for the layer. |

The core also has shared static buffers that make two networks propagating at once unsafe
([`web-platform.md`, "Findings in the core"](../../design/web-platform.md#findings-in-the-core)).
So "synchronous per session" is also "one propagation at a time per process" until the web work
(open PR [#713](https://github.com/UnBBayes/unbbayes/pull/713)) proves the buffers can be turned
off safely. The MCP timeout breaks that rule today: see trade-off 6.

### 5. How undo is integrated

**Chosen:** each editing action records the same `UndoableEdit` the editor records (ADR-002), into
the session's `UndoManager`. In the editor the session is given the canvas's manager, so actions
and mouse edits share one history. `batch` and `beginGroup`/`endGroup` wrap several edits in one
`CompoundEdit`.

| Option | For | Against |
|---|---|---|
| **Reuse the editor's undoable edits** | One undo history in the editor: Edit → Undo takes back an assistant proposal like a drag. No new undo code. | Undo restores the *model* only. Session state (flags, evidence keys) is not in the edit, so it drifts on undo. Swing's `javax.swing.undo` in the core (no widgets, but the name says Swing). |
| Snapshot per action | Exact by construction. | Memory and identity costs (ADR-002, option A). |
| Inverse actions (`add_node` ↔ `remove_node`) | Fits an op log and per-author undo on the web (design D4); one kind of thing in the log. | Not every action has an exact inverse from public actions: `remove_node`, `remove_edge`, `set_states` and `set_cpt` destroy data (PR [#623](https://github.com/UnBBayes/unbbayes/pull/623), open). |

**Why:** it was there, tested, and the editor needed a shared history. **Cost:** two undo models
are now growing in parallel: `UndoableEdit` for the desktop and MCP, inverse actions for the web
(#623). The #592 split kept the first one GUI-free.

### 6. Compiled state: a cache, invalidated on every edit

**Chosen:** compilation is a cache in the session. `record()` calls `invalidate()` on every
edit. `isCompiled()` also compares a **fingerprint** (node identities, names, states, parents and a
hash of each table) with the one saved at compile time, so changes made outside the actions are
noticed. `query` compiles by itself.

| Option | For | Against |
|---|---|---|
| **Cache + invalidate on edit + fingerprint** | The caller never says "compile"; an edit can never leave a stale tree used for numbers. Edits made directly to the model are caught by the fingerprint. | Must drop *every* piece of compiled state, including what the core keeps on the network itself (#789). Every edit, even a move, costs a full recompile ([#633](https://github.com/UnBBayes/unbbayes/issues/633)). The fingerprint walks every table cell on each check. |
| Explicit compile and edit modes, as the desktop | Matches the desktop; the user sees the mode. | LLMs forget to compile; an agent would need to track the mode. |
| Incremental update of the junction tree | Fast edits on big networks. | Hard, and risky in a 20-year-old engine. |

**Evidence: bug #789.** While recording fixtures for the web client, an agent found that this
sequence failed: build a 3-node network, `set_evidence` (which compiles), `rename_node`,
`clear_evidence`, `remove_edge`, `set_states` (3 states on `Sprinkler`), then `remove_node` →
`internal: ArrayIndexOutOfBoundsException: Index 9 out of bounds for length 8`. PR #794 found two
causes, both stale compiled state:

1. `invalidate()` forgot the algorithm but left the junction tree on the network.
   `ProbabilisticNetwork.removeNode` purges the removed node from *whatever tree the network still
   holds*, and that tree's tables had the old number of states. The fix added
   `network.setJunctionTree(null)` to `invalidate()`.
2. `compile()` did not reset `firstInitialization`, so the first `reset()` restored marginals
   saved by the *previous* compile, of the wrong size after `set_states`. This one also broke a
   plain `query` → `set_states` → `query`. The fix calls `net.setFirstInitialization(true)`, as the
   desktop does when it compiles.

The desktop never hit this, because leaving compiled mode resets everything; the action layer
was the first caller to keep a tree *across* edits. The core keeps compiled state in several places
(the algorithm, the network's tree, the nodes' saved marginals), and the session's cache only
covers what it knows about.

### 7. Evidence and default flags live in the session

**Chosen:** evidence is a map from node *name* to `Finding` in the session, entered for each
query and reset after. Default-table flags are an identity set of nodes in the session.

| Option | For | Against |
|---|---|---|
| **In the session, beside the model** | Editing never leaves stale findings in nodes. What-if evidence per query is easy. Flags need no file format change. | Not part of undo records or saved files. Each path that changes the model outside an action must reconcile them: `pruneEvidence()` after undo, `renameEvidence()` after a rename. Nothing reconciles the flags. |
| In the undo record, or a transient field on the node | Undo, redo and `cancelGroup()` restore flags and evidence for free, because they travel with the edit or the node object. No file format change. | Every edit type must capture the extra state; a transient node field is invisible to the fingerprint and lost by the assistant's `.net` copies. |
| In the nodes, as the desktop does | One source of truth; survives a new session. | Edits must clear and re-enter findings; the session could not offer what-if queries without side effects. |
| Flags in the file (provenance) | Survive save and load; visible in every client. | A file format change; proposed for provenance in [#735](https://github.com/UnBBayes/unbbayes/issues/735) (open PR [#772](https://github.com/UnBBayes/unbbayes/pull/772)). |

## Trade-offs in practice

Facts are linked or reproduced. Opinions are marked *(opinion)*.

**1. The editor is a second path.** Fact: under `src/main/java/unbbayes/gui`, only the assistant's
classes (`EditorWorkspace`, `AssistantPanel`, `AssistantWindow`) use `unbbayes.actions`
(`grep -rln "unbbayes\.actions" src/main/java`). Mouse edits run `SENController` and `GraphPane` code and record the same edit
types. The two paths differ in validation (the editor shows a `JOptionPane` for an invalid parent;
`add_edge` returns `would_create_cycle` with a hint) and in defaults (a node added with the mouse
gets 1 in its first table cell; `add_node` gets a uniform, flagged table). The strategy page says
"every interface changes networks through `unbbayes.actions`"
([`strategy.md`](../../design/strategy.md)); for the desktop's own menus that is a goal, not yet the
code. *(Opinion: this is the right order — prove the layer on new clients first — but the gap
should be written down where readers of the strategy will see it.)*

**2. Session state drifts on undo, redo and failed batches**
([#810](https://github.com/UnBBayes/unbbayes/issues/810)). Reproduced on `main` at `1efe0a42d`
with `ActionRegistry.standard()` on a fresh `NetworkSession`:

| Sequence | Result | Expected |
|---|---|---|
| `add_node A` → `batch [set_cpt A [0.3, 0.7], add_edge A→Nope]` → `get_cpt A` | The batch fails and the table goes back to [0.5, 0.5], but `defaultTable: false` | `defaultTable: true` |
| `add_node A` → `remove_node A` → `undo` → `get_cpt A` | Uniform table, `defaultTable: false` | `defaultTable: true` |
| `add_node A`, `set_cpt`, `set_evidence {A: yes}` → `rename_node A→B` → `undo` | "Undid Rename Node. Removed the evidence on B (the node is gone)." The node is not gone, and `redo` does not bring the evidence back | Evidence back on A |
| `add_node A`, `set_cpt`, `set_evidence {A: yes}` → `remove_node A` → `undo` | A is back; `evidence: {}` | Evidence back on A: the tool description an LLM reads says "Undo puts it all back" |

The first two break principle 4 silently: a table nobody set is reported as set. PR #495's Revisit
note already said undo does not re-flag tables ("the flag is advisory"), and the review of PR #623
found the same gap for `add_edge`'s inverse. The common cause is decision 7: state beside the model,
outside the edit records.

**3. The assistant cannot see default flags.** Fact, from
[`EditorWorkspace`](../../../src/main/java/unbbayes/gui/assistant/EditorWorkspace.java): each read
runs on a new `NetworkSession` over a fresh copy, and each Apply on a new session over the window's
network. The flags set during one Apply are gone before the next read, so `describe_network` and
`query` in the assistant always report `defaultTables: []`. Each read also pays a `.net` save and
load and a full compile, because the cache lives in a session that is thrown away. *(Opinion: the
flags matter most in the assistant, where a model proposes tables; this is the most user-visible
gap in the layer today.)*

**4. Layout edits drop the compiled tree.** `move_node` records a `NodePositionEdit` through
`record()`, which calls `invalidate()`. Reproduced: after `query`, `session.isCompiled()` is true;
after `move_node`, false. Positions are not in the fingerprint, so this is pure cost: one ELK layout
of a web network is a batch of moves and then a full recompile. Filed as
[#633](https://github.com/UnBBayes/unbbayes/issues/633).

**5. Tool lists are copied by hand.** Fact: `Assistant.READ_TOOLS` and `EDIT_TOOLS` are fixed
lists, not derived from `Action.isReadOnly()`. `move_node` (added in #615) is in neither, so the
assistant cannot move nodes. The MCP server derives its list from the registry, with a hand-made
`READ_ONLY_EXTRAS` set for `--read-only`. More broadly, the [checklist above](#adding-an-action) has
eleven places to touch and shared tests for two. *(Opinion: the hand lists will drift again with the
next action, e.g. `create_network` in open PR [#773](https://github.com/UnBBayes/unbbayes/pull/773).)*

**6. A timed-out MCP call keeps running**
([#812](https://github.com/UnBBayes/unbbayes/issues/812), found by code reading, not reproduced).
`McpTools.run` calls `shutdownNow` and starts a new worker, but inference ignores interrupts. The
next call, perhaps on another network, can propagate while the old thread still does, which the
static buffers do not allow (decision 4). Also, `ServerConfig`'s help says `--timeout-seconds` is
the "time limit of open_network and query", but `run` applies it to every tool.

**7. Hints are text, and text drifts.** Fact: `NetworkSession.compile()` tells the caller to
"Remove one of the arcs of the cycle with remove_arc", but the action is `remove_edge`
([#811](https://github.com/UnBBayes/unbbayes/issues/811)). No test
reads the hints, so this cannot fail a build. (Only a cyclic network opened from a file reaches it,
because `add_edge` refuses cycles.)

**8. Plug-ins don't bring actions yet.** The plan says plug-ins register actions through JPF
extension points ([`llm-plan.md`, section 3](../../project/llm-plan.md#3-the-shared-foundation-an-action-layer)).
`ActionRegistry.register` exists, but nothing outside the core calls it, and there is no JPF
extension point for actions (`grep -rn "\.register(" src/main/java mcp/src/main`; no hit in
`modules/` or `plugins/`). MEBN, learning and sampling are not reachable from MCP or the assistant.

**9. What worked.** The layer did what it was built for:

- One schema serves MCP and the assistant; the MCP server is 841 lines of Java around it
  (`wc -l mcp/src/main/java/unbbayes/mcp/*.java`).
- Bugs found by one client were fixed once for all: #789 was found by the web client's fixtures and
  fixed in `NetworkSession`, which MCP and the assistant share.
- The `internal` catch-all turned the #789 crash into a clean error for the client instead of a
  dead MCP server.

## How others do it

**The Language Server Protocol: one engine, many clients.** LSP standardises how editors talk to a
language server over JSON-RPC, so that, in its overview's words, "a single Language Server can be
re-used in multiple development tools"
([LSP overview](https://microsoft.github.io/language-server-protocol/overviews/lsp/overview/)).
That is the action layer's goal. The difference: an LSP server is always out of process and the
protocol *is* the contract. Our desktop calls the Java API in process, and only MCP and the web see
JSON. *Lesson:* treat the JSON wire form as the contract, versioned, as `CanonicalJson.VERSION`
already does for calls; results (`ActionResult.toJSON`) have no version yet. *(The LSP point is
verified from the overview page; the lesson is our opinion.)*

**The HUGIN API: edits uncompile the domain.** The HUGIN API reference manual (version 9.8, §7.5
"Uncompilation") says that many editing functions "automatically perform an 'uncompile' operation"
when a change invalidates the compiled structure, and that references to cliques and junction trees
become invalid after it. §9 adds that an uncompile does not remove evidence already entered. That
is our decision 6, with one difference: HUGIN's uncompile is part of each editing function, so no
caller can forget it, while ours lives in `record()` and had to be extended after #789 to drop the
network's tree too. HUGIN keeps evidence across uncompiles in the domain; we keep it in the session.
*(Verified in the manual's text; we did not test HUGIN.)*

**pyAgrum: the inference engine is a separate object.** In pyAgrum, `LazyPropagation(bn)` is built
from a Bayesian network, and evidence is entered on the engine (`addEvidence`,
`eraseAllEvidence`), not on the network. The engine also has `invalidateTensors()`, to tell it "that
the values of tensors of its model changed in place"
([pyAgrum inference reference](https://pyagrum.readthedocs.io/en/latest/BNInference.html)). So
pyAgrum makes the cache invalidation explicit and the caller's job; we made it automatic (record +
fingerprint), which suits LLM callers that will not remember. *(Verified from the reference page;
the page does not say what happens if the structure changes after the engine is built, so we
don't claim it.)*

**The command pattern and `javax.swing.undo`.** Our edits are the classic command-with-undo design
(Gamma et al., *Design Patterns*, 1994, "Command"), on Java's own `UndoManager` and `CompoundEdit`.
The actions themselves are *not* the commands that get undone; the `UndoableEdit` records are. This
is why an action and its undo can disagree about session state (trade-off 2): the command that
knows about flags and evidence is not the one stored in the history.

## Improvements

Ranked by value for cost. Each has a check that would show it worked.

1. **Fix the drifts and the hint, and test the names** ([#810](https://github.com/UnBBayes/unbbayes/issues/810),
   [#811](https://github.com/UnBBayes/unbbayes/issues/811)). Capture the default flags and evidence
   of the touched nodes with each recorded edit, so undo, redo and `cancelGroup()` restore them;
   stop `remove_node` from clearing the flag of the node it removes; fix the `remove_arc` hint; add
   a test that every action name in a hint or description is registered; derive the assistant's
   tool lists from `isReadOnly()` plus a deny list. *Cost:* hours to a day. *Risk:* medium for the
   edit change, since the editor shares the history. *Check:* the four sequences in trade-off 2
   give the expected column; the name test fails on today's hint; `move_node` appears in the
   assistant's tools.
2. **Invariant tests over random action sequences.** Seeded sequences on small networks (with
   evidence, compiles and `set_states`), checking after every call, against `describe_network`,
   `get_cpt` of every node, evidence and default flags:
   - **(a)** a failed call changes nothing: catches the failed-batch flag drift;
   - **(b)** edit + undo gives the state before: catches remove + undo (flag and evidence) and
     rename + undo;
   - **(c)** undo + redo gives the state after the edit: catches rename + redo;
   - **(d)** no call returns `internal`: catches #789, a forward crash no undo check would see.

   *Cost:* 2–3 days. *Risk:* low (tests only). *Check:* with PR #794 reverted, (d) fails; on
   today's `main`, (a)–(c) fail on the sequences of trade-off 2, and pass after improvement 1.
3. **Make an MCP timeout safe** ([#812](https://github.com/UnBBayes/unbbayes/issues/812)). Refuse
   new propagations while an abandoned worker is alive, or restart the process after a timeout; fix
   the `--timeout-seconds` help text. *Cost:* a day. *Risk:* low. *Check:* a test with a slow
   network shows no second propagation starts before the first thread ends.
4. **One session per editor window for the assistant.** Keep a `NetworkSession` per
   `NetworkWindow` (on the window's network and undo manager) and run reads on a copy that carries
   the flags. *Fixes:* trade-off 3, and the per-read save, load and compile. *Cost:* 1–2 days.
   *Risk:* medium (Swing thread, copies). *Check:* after Apply of an `add_node`, the assistant's
   next `describe_network` lists the node in `defaultTables`; time per read on `asia.net` drops.
5. **Layout-only edits keep the compiled tree** ([#633](https://github.com/UnBBayes/unbbayes/issues/633)).
   A `record` path that does not call `invalidate()` for `NodePositionEdit`. *Cost:* hours.
   *Risk:* low. *Check:* after `query` → `move_node`, `isCompiled()` stays true and the next query
   reports `compiledNow: false`.
6. **Settle one undo model for the web.** Finish inverse actions (#623) with a `restore` action for
   the destructive ones, or decide that the web uses snapshots for those. *Cost:* days. *Risk:*
   medium; it is the base of per-author undo (design D4). *Check:* invariant (b) of improvement 2,
   run with the inverse in place of `undo`, passes for every action that claims an inverse.
7. **Move the editor's menus and tools onto the actions**, one operation at a time (add node, add
   arc, delete). *Fixes:* trade-off 1 and principle 3 for the desktop. *Cost:* weeks. *Risk:* high:
   `GraphPane` is 3,182 lines and plug-ins extend it. *Check:* per operation, the editor and the
   action give the same network and undo name in a test (as `UndoNodeEditsTest` does for undo).

## Questions for discussion

1. **Should the desktop editor go through the action layer at all?** It would make principle 3
   true everywhere and remove a second set of defaults. It would also put JSON between a mouse click
   and the model, and touch code that plug-ins extend. Is a shared undo record enough sharing?
2. **Should "this table is still a default" be saved in the file?** In the session it is cheap and
   needs no format change, but it is lost on save, on a new session, and (today) on undo. With
   provenance (#735) it would survive, at the cost of a format change and of two kinds of
   "unreviewed" markers.
3. **One undo model or two?** `UndoableEdit` records are exact and already shared with the editor.
   Inverse actions fit an op log and per-author undo. Keeping both doubles the tests; dropping one
   costs either the web design or the editor's shared history.
4. **Should an `internal` failure roll back?** Today "a failed action changes nothing" is true for
   foreseen failures only. A snapshot per action would make it true for bugs as well, at the cost of
   a copy per call. Is that worth it for the MCP server, where an agent retries blindly?
5. **Fingerprint or dirty flag?** The fingerprint catches edits made outside the actions, but every
   current caller already goes through `record()`, and the assistant throws its sessions away. Is
   the fingerprint still pulling its weight, or is it a safety net for a case we no longer have?

## References

- Issues: [#444](https://github.com/UnBBayes/unbbayes/issues/444) (LLM plan),
  [#486](https://github.com/UnBBayes/unbbayes/issues/486) (action layer),
  [#487](https://github.com/UnBBayes/unbbayes/issues/487) (MCP server),
  [#525](https://github.com/UnBBayes/unbbayes/issues/525) (web platform),
  [#528](https://github.com/UnBBayes/unbbayes/issues/528) (undo split),
  [#613](https://github.com/UnBBayes/unbbayes/issues/613) (web phase 0),
  [#633](https://github.com/UnBBayes/unbbayes/issues/633) (layout edits),
  [#735](https://github.com/UnBBayes/unbbayes/issues/735) (provenance),
  [#789](https://github.com/UnBBayes/unbbayes/issues/789) (remove_node after set_states).
- Pull requests: [#495](https://github.com/UnBBayes/unbbayes/pull/495),
  [#497](https://github.com/UnBBayes/unbbayes/pull/497),
  [#499](https://github.com/UnBBayes/unbbayes/pull/499),
  [#508](https://github.com/UnBBayes/unbbayes/pull/508),
  [#592](https://github.com/UnBBayes/unbbayes/pull/592),
  [#615](https://github.com/UnBBayes/unbbayes/pull/615),
  [#623](https://github.com/UnBBayes/unbbayes/pull/623) (open),
  [#624](https://github.com/UnBBayes/unbbayes/pull/624),
  [#794](https://github.com/UnBBayes/unbbayes/pull/794).
- Project docs: [Action layer (developer page)](../../developer/action-layer.md),
  [MCP server](../../developer/mcp-server.md), [LLM plan](../../project/llm-plan.md),
  [Strategy](../../design/strategy.md), [Web platform design](../../design/web-platform.md).
- ADR-002, "Undo/redo in the UnBBayes network editor" (issue #12), accepted 2026-12-03.
- Language Server Protocol, [overview](https://microsoft.github.io/language-server-protocol/overviews/lsp/overview/).
- Hugin Expert, *HUGIN API Reference Manual*, version 9.8, August 2026, §7.5 and chapter 9
  ([PDF](https://download.hugin.com/webdocs/manuals/api-manual.pdf)).
- pyAgrum, [inference in Bayesian networks](https://pyagrum.readthedocs.io/en/latest/BNInference.html)
  (`LazyPropagation`).
- Model Context Protocol, [tools specification, 2025-06-18](https://modelcontextprotocol.io/specification/2025-06-18/server/tools).
- E. Gamma, R. Helm, R. Johnson, J. Vlissides, *Design Patterns: Elements of Reusable
  Object-Oriented Software*, Addison-Wesley, 1994 (Command).
