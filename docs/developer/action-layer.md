# Action layer

The action layer (package `unbbayes.actions`, issue
[#486](https://github.com/UnBBayes/unbbayes/issues/486)) is a small, GUI-free Java API for
building, editing and querying Bayesian networks. It is the shared foundation of the
[LLM plan](../project/llm-plan.md) (section 3): the UnBBayes Assistant, the UnBBayes MCP
server, scripts and tests all call the same actions, so they behave the same way and are
tested once.

It is useful without any LLM: it is also UnBBayes's scripting layer.

## Design

| Decision | Why |
|---|---|
| **Named actions with JSON in and out** (`org.json`, already a core dependency) | One definition serves three clients: the MCP tool list, the assistant's tool definitions and this page. JSON is what LLM tool calls and MCP speak. |
| **Validate everything, then change** | A failed action leaves the network as it was. Errors have a stable `code`, a `message` and a `hint` that says how to fix the call. |
| **The editor's own undoable edits** (`NodeEdit`, `NodeGroupEdit`, ADR-002) | An action in the editor is an ordinary edit: Edit → Undo takes it back, with the same name ("Undo Add Node"). |
| **Evidence lives in the session, not in the nodes** | Each query resets the network, enters the findings, propagates, reads and resets. Editing never leaves stale findings behind. |
| **Compilation is a cache** | A fingerprint of the structure and tables tells whether the junction tree is still good, so edits made in the editor are noticed too. `query` compiles by itself. |
| **Default tables are flagged** | `add_node`, `add_edge` and state changes leave tables the user did not set. They are flagged until `set_cpt` sets them, and `compile` and `query` warn about them (principle 4 of the plan: ask, don't invent). |
| **Small Bayesian networks first** (decision 6) | Chance nodes only for editing; decision and utility nodes in opened files are listed. Limits on nodes, states and junction-tree size. |
| **Java 8, no new dependency** | The core compiles for Java 8. |

## Using it from Java

```java
import org.json.JSONObject;
import unbbayes.actions.*;

ActionRegistry actions = ActionRegistry.standard();
NetworkSession session = new NetworkSession();

actions.run(session, "new_network", new JSONObject("{\"name\": \"DiseaseTest\"}"));
actions.run(session, "add_node", new JSONObject("{\"name\": \"Disease\", \"states\": [\"yes\", \"no\"]}"));
actions.run(session, "add_node", new JSONObject("{\"name\": \"Test\", \"states\": [\"positive\", \"negative\"]}"));
actions.run(session, "add_edge", new JSONObject("{\"from\": \"Disease\", \"to\": \"Test\"}"));
actions.run(session, "set_cpt", new JSONObject("{\"node\": \"Disease\", \"probabilities\": [0.01, 0.99]}"));
actions.run(session, "set_cpt", new JSONObject("{\"node\": \"Test\", \"probabilities\": [[0.9, 0.1], [0.05, 0.95]]}"));

ActionResult result = actions.run(session, "query",
        new JSONObject("{\"targets\": [\"Disease\"], \"evidence\": {\"Test\": \"positive\"}}"));
System.out.println(result.getSummary());
// P(Disease | Test = positive) = yes 0.153846, no 0.846154.
```

`ActionRegistry.run` never throws. It returns an `ActionResult`, whose `toJSON()` is the wire form:

```json
{"ok": true, "action": "add_node", "undoable": true,
 "summary": "Added node Disease with states yes, no; its table is uniform until set_cpt sets it.",
 "data": {"name": "Disease", "states": ["yes", "no"], "x": 100, "y": 80, "defaultTable": true}}

{"ok": false, "action": "add_edge",
 "error": {"code": "would_create_cycle",
           "message": "an arc from Test to Disease would make a cycle, because Test already depends on Disease",
           "hint": "A Bayesian network has no cycles. Reverse the arc, or remove another arc first."}}
```

### In the editor

Pass the editor's network, its undo manager and a refresh hook, and run actions on the event
dispatch thread:

```java
NetworkSession session = new NetworkSession(network, graphPane.getUndoManager(), graphPane::update);
```

`session.beginGroup("Build the flu model")` … `session.endGroup()` makes several actions one undo
step; the `batch` action does the same and is all-or-nothing.

### On a server

`session.setFileAccess(FileAccess.within(folders))` limits `open_network` and `save_network` to
those folders (after resolving symbolic links). `setMaxNodes`, `setMaxStates` and
`setMaxCliqueEntries` limit the network's size.

## Actions

| Action | Arguments | Does | Undo |
|---|---|---|---|
| `new_network` | `name` | Starts an empty network, replacing the session's (and its evidence and undo history). | — |
| `open_network` | `path` | Opens a `.net`, `.dne` or `.xml` (XMLBIF) file. Returns the overview and any load warnings. | — |
| `save_network` | `path` (optional) | Saves as `.net` or `.xml`, by extension; without a path, to the last file. | — |
| `describe_network` | — | Nodes (type, states, parents, children), arcs, evidence, default tables, compiled or not, what undo/redo would do. | read-only |
| `add_node` | `name`, `states`, `description`, `x`, `y` | Adds a chance node with a uniform, flagged table. | yes |
| `remove_node` | `name` | Removes the node and its arcs; its children's tables shrink. | yes |
| `rename_node` | `name`, `new_name`, `description` | Renames; arcs, tables and evidence follow. | yes |
| `set_states` | `name`, `states` | Replaces the states by position: renames keep the tables; adding or removing resizes and flags them. | yes |
| `add_edge` | `from`, `to` | Adds an arc; refuses cycles and duplicates. The child's table grows and is flagged. | yes |
| `remove_edge` | `from`, `to` | Removes the arc; the child's rows are averaged over the parent. | yes |
| `get_cpt` | `node` | The table as rows: `given` (the parents' states) and `probabilities`, with `provenance` where it was given. | read-only |
| `set_cpt` | `node`, `probabilities` or `rows`, `normalize`, `source`, `reference`, `range` | Sets the whole table. Rows must sum to 1 unless `normalize`. `source`, `reference` and `range` say where the numbers come from, for the table or per row. | yes |
| `set_cpt_from_counts` | `node`, `counts`, `prior_weight`, `reference` | Sets the table from counts (`{given, state, count}`, e.g. a SQL `GROUP BY`), optionally with pseudo-cases spread as the current table. Records `source: data` and the counts behind each row; lists rows with no counts. | yes |
| `compile` | — | Checks the network (cycles, tables, size) and builds the junction tree. | read-only |
| `set_evidence` | `evidence` | Keeps findings for later queries; refuses impossible evidence. | — |
| `clear_evidence` | `nodes` (optional) | Removes findings from the listed nodes, or all. | — |
| `query` | `targets`, `evidence` | Posteriors of chance nodes and the probability of the evidence; `evidence` here is a what-if for this query only. | read-only |
| `d_separated` | `x`, `y`, `z` | Whether `x` and `y` are d-separated given `z`, from the graph alone, and every node d-separated from `x`. | read-only |
| `expected_utilities` | `evidence` | For an influence diagram: the expected utility of each option of each decision, and the best one. | read-only |
| `undo`, `redo` | — | The session's undo history (in the editor, the editor's). | — |
| `batch` | `actions`, `name` | Runs several actions as one undo step; if one fails, nothing changes. | yes |

**Names.** Network and node names use letters, digits and `_`, starting with a letter (at most
64 characters), so every file format can save them; readable text goes in the description. State
names are any text up to 64 characters without double quotes.

**Tables.** A table has one row per combination of the parents' states. `get_cpt` lists the
parents so that the **last listed parent varies fastest**, the order of Hugin `.net` files.
`set_cpt` accepts the same order (`probabilities`: one list per row; a flat list for a node
without parents) or rows keyed by the parents' states (`rows`), in any order.

**Provenance** (issue #735): where a table's numbers came from. `source` is `data` (counts or
rates from the user's data), `literature` (published research), `llm` (the model's own
judgement) or `user` (numbers the user gave); `reference` is a query, a citation or a URL;
`range` is `[low, high]` for the probability of the node's first state, or one `[low, high]` per
state, and must contain the numbers. Given at the top level of `set_cpt`, it covers the whole
table; given in a row of `rows`, it overrides the table for that row (a row that gives only a
`range` or `reference` keeps the table's `source`). New numbers without a source drop the old
source, and undo restores it. `set_cpt_from_counts` computes each row as
`(count(s) + w * current(s)) / (total + w)`, with `w` = `prior_weight` (default 0); rows without
counts keep their numbers and their earlier source (`"provenance": null` in `get_cpt` if they had
none). `describe_network` counts the rows per source for each node (`{"data": 3, "none": 1}`).
After an arc or a state is added or removed, the rows mean something else, so the provenance is
no longer reported or saved (undoing the change brings it back).

`save_network` writes the provenance next to the network, in `<file>.provenance.json` (for
example `asia.net.provenance.json`), keyed by node name and by the parents' states; the network
file itself does not change, so other tools read it as before. `open_network` reads the side file
when it is there and reports parts that no longer fit as warnings with the code `provenance`. A
save without any provenance removes an earlier side file, which would describe old numbers. The
editor does not read or write the side file yet.

**Evidence** (`set_evidence`, and `evidence` in `query`): a state name (`"yes"`), a state ruled
out (`{"not": "yes"}`) or soft evidence (`{"likelihood": [0.8, 0.2]}`, one weight per state).

**Error codes**: `invalid_arguments`, `unknown_action`, `no_network`, `unknown_node`,
`unknown_state`, `duplicate_name`, `arc_exists`, `unknown_arc`, `would_create_cycle`,
`unsupported_node`, `invalid_table`, `invalid_evidence`, `impossible_evidence`,
`compile_failed`, `too_large`, `io_error`, `unsupported_format`, `path_not_allowed`,
`nothing_to_undo`, `internal`. Clients branch on the code, never on the message.

## Not yet

- Decision and utility nodes as editing targets (opened influence diagrams can be queried and
  `expected_utilities` works on them).
- Learning from data, sensitivity, value of information, most probable explanation (plan
  section 5.2) — as plug-in actions registered with `ActionRegistry.register`.
- MEBN (decision 6: later).
- Time limits: the core runs actions synchronously; a server wraps them with its own timeout.

## Tests

`src/test/java/unbbayes/actions/`: one test class per group of actions. The numbers are
checked against Bayes' rule by hand (the disease-test example) and against the asia network's
known priors.
