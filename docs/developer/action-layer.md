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
| **Small Bayesian networks first** (decision 6) | Chance, decision and utility nodes can be edited (influence diagrams since #908); `create_network` still builds chance nodes only. Limits on nodes, states and junction-tree size. |
| **No new dependency** | The core compiles for Java 21 (Java 8 until Core 4.x). |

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

**Inverse.** `add_node`, `add_edge`, `rename_node`, `move_node`, `set_explanation`, `set_hierarchy`,
`set_node_color`, `rename_network`, `remove_edge`, `set_cpt`, `set_states` and `remove_node` also return an `"inverse"`:
`{"action": "remove_node", "args": {"name": "Disease"}}`. Run next, it takes the action back:
names, positions, structure and table values come back. Two things stay: a table that `add_edge`
flagged as a default stays flagged, and a description that a rename set on a node that had none
stays set. The inverse is exact only if it runs next; a later edit of the same node can make it
fail or do more than it should.

The inverses of `remove_edge`, `set_cpt`, `set_states` and `remove_node` (#1209) are built from the
state captured before the change. `set_cpt` returns a `set_cpt` with the old table; the others
return a `batch` of existing actions: `remove_edge` adds the arc and writes the child's table
back; `set_states` sets the old states and, if the number of states changed, writes back the
tables of the node and its children; `remove_node` adds the node (type, states, description,
position), its arcs from its parents and to its children, then writes back its table and its
children's. Tables are written by `rows`, each named by the parents' states, so they come back
right even though an arc added again is the node's last parent (the order of a node's parents
may differ from before). Not brought back: a table's provenance, the flag that a table is a
default, evidence on a removed node, and its folder, colour and explanation. An action has no
inverse when a table it must write back is not valid.

**Numeric nodes (#2803).** A table that is calculated from a distribution is never part of an inverse: it follows by itself.
There is no inverse when a node with a distribution is removed, because no action sets one yet, or when the action moved the
bins of another number, because the inverse would name bins that are gone. Undo works in both cases.

A `batch` has an inverse too (#1210), but only when every action inside it has one: a `batch` of
the inner inverses in reverse order, so the last change is taken back first. A batch cannot hold
a batch, so an inner inverse that is itself a batch (`remove_node`'s) contributes its own calls.
If one inner action has none (`set_evidence`, for example), the batch has none.

**Canonical form (version 1).** `CanonicalJson.of(value)` and `CanonicalJson.call(action, args)` give one
text for one value. It follows RFC 8785 (JSON Canonicalization Scheme), with a narrower number range:
- no white space; object keys sorted by UTF-16 code unit; arrays keep their order;
- strings escape only the double quote, the backslash and the characters below U+0020; a lone
  surrogate is refused;
- numbers are doubles written as ECMAScript's `Number.toString` does (`2.0` is `2`, `-0` is `0`,
  `1e-7` below 1e-6); NaN, infinity, a `Float`, and any number above 2^53 in size are refused, so
  every number reads back as a number in any parser.

The web server uses it to compare, hash and replay operations byte for byte, and keeps
`CanonicalJson.VERSION` next to the text. Any change to a rule is a new version. This covers action
calls; the canonical form of a result (`ActionResult.toJSON`) is a later part of #613.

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
| `create_network` | `name`, `nodes`, `normalize` | Builds a whole network from one spec (each node: `name`, `states`, `description`, `parents`, `cpt` as `set_cpt` rows), replacing the session's. All or nothing; arcs that would make a cycle are refused and reported, missing tables and rows stay uniform and are listed; ends with a `check_network` report. | one step |
| `open_network` | `path` | Opens a `.net`, `.dne` or `.xml` (XMLBIF) file. Enters the evidence that a `.dne` file was saved with. Returns the overview and any load warnings. | — |
| `save_network` | `path` (optional) | Saves as `.net` or `.xml`, by extension; without a path, to the last file. | — |
| `describe_network` | — | Nodes (type, states, parents, children), arcs, evidence, default tables, compiled or not, what undo/redo would do. | read-only |
| `add_node` | `name`, `type`, `states`, `description`, `x`, `y` | Adds a node. `type` is `chance` (the default: a uniform, flagged table), `decision` (`states` are its options; no table) or `utility` (no `states`; a table of zeros, flagged). | yes |
| `remove_node` | `name` | Removes the node and its arcs; its children's tables shrink. | yes |
| `rename_node` | `name`, `new_name`, `description` | Renames; arcs, tables and evidence follow. | yes |
| `set_states` | `name`, `states` | Replaces the states of a chance node or the options of a decision by position: renames keep the tables; adding or removing resizes and flags them (a utility child's table goes back to zeros). | yes |
| `add_edge` | `from`, `to` | Adds an arc; refuses cycles and duplicates, and arcs out of a utility node. The child's table grows and is flagged; an arc into a decision is informational and touches no table. | yes |
| `remove_edge` | `from`, `to` | Removes the arc; the child's rows are averaged over the parent. | yes |
| `move_node` | `name`, `x`, `y` | Moves the node on the canvas; nothing else changes. | yes |
| `set_explanation` | `name`, `explanation`, `description`, `phrases` | Makes a chance node an explanation node (or a plain one again) with its explanation text and phrases (`{node, type, phrase}`, type `trigger`, `necessary`, `complementary`, `exclusive` or `na`, one per evidence node), saved in `.net`. `describe_network` lists `explanation` only for explanation nodes. Phrases stay keyed by node name, as in the core: one for a node since renamed or removed keeps the old name. Whatever `describe_network` lists is taken back; a name that is not a chance node gets a `warnings` entry, and only a phrase about the node itself is refused. | yes |
| `set_hierarchy` | `hierarchy` | Replaces the folders that group the chance nodes (the desktop's hierarchy, `tree` in `.net`): a list of node names and `{folder, items}`. Unlisted chance nodes go at the top level; explanation, decision and utility nodes are not in it; `[]` removes every folder. `describe_network` lists `hierarchy` only while it has a folder. Renaming a node keeps it in its folder; removing it or making it an explanation node takes it out (undo puts it back). | yes |
| `set_node_color` | `name`, `color` | Sets the colour the node is drawn in (`#rrggbb`, saved in `.net`); without `color` it gets its type's default again. `describe_network` lists `color` only for nodes with a picked colour. | yes |
| `rename_network` | `name` | Renames the network: trimmed, 1 to 100 characters, spaces and punctuation allowed, no control characters (an empty name is refused with a hint). Nodes, tables and evidence are untouched; undo puts the old name back; exported files take the new name. | yes |
| `get_cpt` | `node` | The table as rows: `given` (the parents' states) and `probabilities`, with `provenance` where it was given. For a utility node, one number per row and `"utility": true`. | read-only |
| `set_cpt` | `node`, `probabilities` or `rows`, `normalize`, `partial`, `source`, `reference`, `range` | Sets the whole table, or with `rows` and `partial` only the rows given. Rows must sum to 1 unless `normalize`. A utility node's rows hold one finite number each, with no sum; `normalize` and `range` are refused. `source`, `reference` and `range` say where the numbers come from, for the table or per row. | yes |
| `set_cpt_noisy_or` | `node`, `state`, `causes`, `leak` | Fills the table of a two-state node with noisy-OR, from one number per cause (a parent in one state) and a leak. | yes |
| `suggest_cpt` | `node`, `probabilities` or `rows`, `normalize` | Checks a whole table like `set_cpt` and returns it marked `suggested`, without writing it: the assistant offers numbers this way before asking the user (#919). | read-only |
| `set_cpt_from_counts` | `node`, `counts`, `prior_weight`, `reference` | Sets the table from counts (`{given, state, count}`, e.g. a SQL `GROUP BY`), optionally with pseudo-cases spread as the current table. Records `source: data` and the counts behind each row; lists rows with no counts. | yes |
| `set_distribution` | `node`, `distribution`, `type`, `unit`, `bins`, `edges` | With `type`, makes a chance node a number (#2803): its states become bins. Without it, calculates the table of a node with states from its parents. For a node that is a number already, what is left out stays. The language is in the [design](../design/lpd2.md). Refuses a change that gives any number more bins than the session's limit on states, also through the limits and intervals in the text, and a change that would move the bins under a child's hand-written table. | yes |
| `compile` | — | Checks the network (cycles, tables, size) and builds the junction tree. | read-only |
| `junction_tree` | — | Compiles with the log on and returns the desktop's compilation log (#965) and the junction tree: cliques and separators with their nodes and table sizes. Log cut at 200,000 characters. | read-only |
| `set_evidence` | `evidence` | Keeps findings for later queries; refuses impossible evidence. | — |
| `clear_evidence` | `nodes` (optional) | Removes findings from the listed nodes, or all. | — |
| `query` | `targets`, `evidence` | Posteriors of chance nodes and the probability of the evidence (for an influence diagram, each open decision counts as if its option had been picked at random and nobody had said which; #3488); `evidence` here is a what-if for this query only. | read-only |
| `evidence_impact` | `target`, `state`, `evidence` | Why a probability changed (#722): for each finding, the target's probability with all the evidence, without that finding and the difference, biggest first, and the active paths from the finding to the target given the other findings. | read-only |
| `query_scenarios` | `scenarios`, `targets` | One query per scenario (#962), each with only its own findings, like the desktop's CSV evidence scenarios (`CSVMultiEvidenceIO`): posteriors and P(evidence) per scenario, or an `error` for a scenario whose evidence is impossible. In an influence diagram with an undecided decision, `set_evidence`, `query` and `query_scenarios` add a note (in `notes` and the summary) what P(evidence) and the probabilities mean then; none when every decision has a finding (#936, #3488). The session's evidence is left out and not changed. At most 1000 scenarios. | read-only |
| `bounds` | `node` | The lower and upper probability of each state of a chance node (#2589, design [interval-answers.md](../design/interval-answers.md)), given the session's hard findings, over every choice of the rows inside the ranges of their provenance (`set_cpt`'s `range`). `method` is `exact` (every corner tried; at most 4096) or `outer` (a sound interval that may be wider), with `vertexCombinations`, `rowsDropped` and which tables were used, not needed or read as points. Refuses soft, likelihood and stale findings (`bounds_finding_not_hard`, `bounds_finding_stale`) and evidence that may have probability 0 (`bounds_refused`). | read-only |
| `d_separated` | `x`, `y`, `z` | Whether `x` and `y` are d-separated given `z`, from the graph alone, and every node d-separated from `x`. | read-only |
| `expected_utilities` | `evidence` | For an influence diagram: the expected utility of each option of each decision, and the best one: `best` is the first of `bestOptions`, which has more than one if they are equally good (`unbbayes.prs.id.BestOptions` decides it, #3531). For a decision after another open one, the number is the best expected utility that can still be reached if this option is settled on now, whatever is learned before. An option under which the evidence is impossible has `null`, its name is in the decision's `impossible`, and it is never the best one (#3490; `unbbayes.prs.bn.numeric.OptionWeights` decides it). A decision whose numbers can be wrong because evidence depends on another open decision, or because the network is too large, has `null` for every option, and `noUtilities` gives the `reason`, what to `decide`, and the evidence to `enter` or to `remove`. If evidence depends on this decision itself while it is open, its numbers answer a what-if: `best` is `null`, `bestOptions` is empty, and `noBest` gives the `reason` and the `evidence` (#3528; `unbbayes.prs.id.MissingUtilities` decides both). While a decision is open, `bestPlan` says what follows from the best choices (#627): the next decision's best choice for each result, the probabilities if those choices are made, or which decision comes first. In a diagram that is too large for it, every node has the status `too_large` and no numbers (#3531). With no open decision it is null. Calculated by `unbbayes.prs.id.BestPlan`, on a copy. | read-only Where decisions can be made in any order, `bestPlan.order` is a sentence that says so and names the one the plan starts with (`unbbayes.prs.id.DecisionOrder`, #4120). |
| `evaluate` | `target`, `evidence`, `method`, `sampleSize`, `seed`, `conditions`, `costs` | The desktop's network evaluation (#968): confusion matrix, PCC, and each evidence node's individual and marginal PCC, marginal improvement and cost rate, best first. Approximate (likelihood weighting; same numbers as the desktop for a seed) or exact (no `conditions`, at most 10,000 configurations). Conditions with probability 0 are refused (`impossible_evidence`). The PCC is the mean over the target's states, each with the same weight, without the states that can't happen under the conditions; `impossibleStates` names those (#3803). `unsampledStates` names the ones that can happen but that the sample missed. Runs on a copy; stopped after 60 s. | read-only |
| `check_network` | — | Lists problems, each with a suggested fix: default, uniform or invalid tables, parents with no effect, probabilities near 0 or 1, unnamed states, isolated or cut-off nodes, large tables or cliques, compile failures. | read-only |
| `undo`, `redo` | — | The session's undo history (in the editor, the editor's). | — |
| `batch` | `actions`, `name` | Runs several actions as one undo step; if one fails, nothing changes. | yes |

**Names.** Node names use letters, digits and `_`, starting with a letter (at most 64
characters), so every file format can save them; readable text goes in the description. A network's
name (`new_network`, `create_network`, `rename_network`) is any text of 1 to 100 characters, trimmed,
without control characters: "Sem título" is fine, and the `.net` and XMLBIF writers escape it (#1296). State
names are any text up to 64 characters without double quotes.

**Tables.** A table has one row per combination of the parents' states. `get_cpt` lists the
parents so that the **last listed parent varies fastest**, the order of Hugin `.net` files.
`set_cpt` accepts the same order (`probabilities`: one list per row; a flat list for a node
without parents) or rows keyed by the parents' states (`rows`), in any order. With `partial: true`,
`rows` may give only some rows and the others keep their values, so a table can be filled one row at a
time; it stays flagged as a default while a row not yet given is still uniform (#721).
With `NetworkSession.setNamedRowsOnly(true)`, a table with several different rows must come as `rows`, so that
nobody has to know the order. The Assistant works this way: a language model that guessed the order put the user's
numbers in the wrong rows (#4387).

**Noisy-OR** (`set_cpt_noisy_or`, #721) fills a big table from a few numbers. `state` is the node's state
that means the effect is present. Each cause is `{"parent": "Flu", "state": "yes", "probability": 0.8}`:
the chance of the effect when that is the only cause present. `leak` is the chance with no cause
(default 0). With `q = (1 - probability) / (1 - leak)` for each cause, a row with causes `C` present gets
`1 - (1 - leak) * product of q over C`, so the row with only one cause present gets exactly that cause's
number (Henrion's form). A parent may list several states, but must keep one state that is not a cause.
For effects with more than two states, use the Noisy-MAX plug-in ([tutorial](../tutorials/noisy-max.md)).

**Provenance** (issue #735): where a table's numbers came from. `source` is `data` (counts or
rates from the user's data), `literature` (published research), `llm` (the model's own
judgement) or `user` (numbers the user gave); `reference` is a query, a citation or a URL;
`range` is `[low, high]` for the probability of the node's first state, or one `[low, high]` per
state, and must contain the numbers. Given at the top level of `set_cpt`, it covers the whole
table; given in a row of `rows`, it overrides the table for that row (a row that gives only a
`range` or `reference` keeps the table's `source`). New numbers without a source drop the old
source, and undo restores it together with the numbers, as one step; `set_cpt_noisy_or` drops it the
same way. With `partial`, the rows given get the new source and the others keep theirs. These
actions have no `inverse` (see **Inverse**): they are taken back with `undo`. The `inverse` of
`add_edge` (`remove_edge`) gives back the table's layout, and with it the provenance.
`set_cpt_from_counts` computes each row as
`(count(s) + w * current(s)) / (total + w)`, with `w` = `prior_weight` (default 0); rows without
counts keep their numbers and their earlier source (`"provenance": null` in `get_cpt` if they had
none). `describe_network` counts the rows per source for each node (`{"data": 3, "none": 1}`),
and `check_network` adds the same counts as `provenance`, by node name.
After an arc or a state is added or removed, the rows mean something else, so the provenance is
no longer reported or saved (undoing the change brings it back).

`save_network` writes the provenance next to the network, in `<file>.provenance.json` (for
example `asia.net.provenance.json`), keyed by node name and by the parents' states; the network
file itself does not change, so other tools read it as before. `open_network` reads the side file
when it is there and reports parts that no longer fit as warnings with the code `provenance`. A
save without any provenance, and without a table still at its default, removes an earlier side
file, which would describe old numbers. The side file also lists the tables nobody has set yet
(`defaultTables`), because the `.net` format cannot: after `open_network`, those nodes are still
reported as defaults, as long as their numbers are still the uniform ones the file was saved with
(#1522). So `save_network` now writes a side file next to every network that still has a default table, even one
with no provenance at all, and its `provenanceFile` result is that file (the field names the file written, not
a promise that provenance is in it). A save with every table set removes the side file again. The editor does not
read or write the side file yet.

The side file also keeps each table's numbers. If another program (the editor, Hugin, a text
editor) changed a row since the save, `open_network` drops that row's source and says so, since a
wrong record is worse than none. The side file must be a regular file inside the allowed folders:
a symbolic link is never followed, so `save_network` refuses it (`path_not_allowed`, after the
network itself was saved) and `open_network` skips it with a `provenance` warning. A side file
over 8 MiB is not read. When an arc or a state changed since a table's provenance was recorded,
`save_network` leaves that provenance out and names the nodes in `provenanceNotSaved`.

**The note *learned from a file*** (#3408) belongs to the whole network, not to a table, and stays when an arc or a state
changes. `save_network` writes it inside the `.net` or `.xml` file and `open_network` reads it. No action shows it to a
model. See [File formats](../reference/file-formats.md#what-each-format-keeps).

**Evidence** (`set_evidence`, and `evidence` in `query`): a state name (`"yes"`), a state ruled
out (`{"not": "yes"}`), likelihood evidence (`{"likelihood": [0.8, 0.2]}`, one weight per state),
or soft evidence by Jeffrey's rule (`{"soft": [0.7, 0.3]}`, the probability each state should end
up with given the other findings; the desktop's junction tree option "use soft evidence instead of
likelihood evidence", #967). The other findings go in first. With several soft findings, each node
ends up on its target, within 0.00001, and the rest of the network changes as little as possible
(#3494). `probabilityOfEvidence` is that of the other findings. If no probabilities fit all targets,
the error is `impossible_evidence` and names them. If they only just fit, the answer is at most 0.001
away from them, and the summary says so. An action that is still fitting after 20 s stops with `timeout` and changes nothing
(#3886); `session.setSoftEvidenceLimit` sets another time, and `Duration.ZERO` means no limit. The time counts from the start of the
action, so all actions of a `batch`, or all scenarios of `query_scenarios`, share it.
A finding can also be a conditional likelihood (#966): `{"conditional": [{"given": {"Disease": "yes"},
"weights": [0.9, 0.1]}, {"given": {"Disease": "no"}, "weights": [0.3, 0.7]}]}`, one row per
combination of the given nodes' states. As in the desktop's dialog, it becomes a virtual node whose
parents are the node and the given nodes, so they must share a clique of the junction tree (e.g. the
node's parents); weights above 1 are divided by their sum.
For a node that is a number, a finding is also its value, `{"value": 75}`, or a range, `{"range": [70, 80]}` (`null` for an open end).

**Error codes**: `invalid_arguments`, `unknown_action`, `no_network`, `unknown_node`,
`unknown_state`, `duplicate_name`, `arc_exists`, `unknown_arc`, `would_create_cycle`,
`unsupported_node`, `invalid_table`, `invalid_evidence`, `impossible_evidence`,
`compile_failed`, `too_large`, `io_error`, `unsupported_format`, `path_not_allowed`,
`nothing_to_undo`, `timeout`, `busy`, `unknown_data`, `internal`, and the `bounds` refusals
`bounds_refused`, `bounds_finding_not_hard`, `bounds_finding_stale` (#2589). Clients branch on the code,
never on the message.

## Learning from data

`load_data`, `learn_network` and `fit_cpts` (#1088; design: [mcp-learning.md](../design/mcp-learning.md))
learn from data through a `DataLearner`, which the core does not have: the Learning plug-in provides
one and names it in `META-INF/services/unbbayes.actions.DataLearner`. `ActionRegistry.standard()`
registers the three actions only when `LearningActions.findLearner()` finds a learner on the class
path, so without the Learning jar they are simply absent. A program with its own learner registers
`LearningActions.all(learner)` itself.

| Action | Arguments | Does | Undo |
|---|---|---|---|
| `load_data` | `columns` and `rows`, or `path`; `missing`, `name` | Keeps a data set in the session: column names and one row of values per case (text; numbers are read as text), inline or from a file in the allowed folders (#1089): a `.csv` file with a header row, or the learning text format (a line of names, then one case per line, separated by tabs or spaces, `%` starts a comment). `null`, `""`, `"?"` and every value in `missing` are missing values. Returns each column's states and missing count. A data set of the same name is replaced; the network is not touched. | read-only |
| `learn_network` | `data`, `algorithm`, `required_arcs`, `forbidden_arcs`, `order`, `name`, `time_limit_seconds` | Learns a structure and every table from a data set and opens it in place of the network, as `open_network` does. `required_arcs` and `forbidden_arcs` are `[from, to]` pairs; `order` lists variables causes first. Tables are recorded as `source: data`. | — |
| `fit_cpts` | `data`, `prior_weight`, `pseudocount`, `reference` | Learns the tables of the network open now, keeping its structure: every chance node with a column of its name, with EM for missing values. `prior_weight` keeps the current tables as a prior worth that many cases per row. With no prior, `pseudocount` is the cases added to every cell (1, add-one smoothing, by default; a tiny value such as `1e-6` is near maximum likelihood; #2451), and the result names it. Records `source: data`. | one step |

`data` names a data set; without it the last one loaded is used (`unknown_data` when there is
none). Data sets belong to the session, not to the network: opening another network keeps them,
and undo does not touch them. `session.setMaxDataRows` and `setMaxDataVariables` (100,000 and 200 by
default) limit each one, and `setMaxDataCells` (20 million by default) all of them together; `load_data` refuses more with `too_large`, and an error names a row by its
number, never by its values. A file goes through the same `path_not_allowed` check as `open_network`,
must be UTF-8, and may have at most `setMaxDataFileBytes` (64 MiB by default); its size and rows are
checked while it is read, and a malformed file fails with `invalid_arguments` naming the line.

**Time limit.** `learn_network` and `fit_cpts` run the learner on a daemon thread for at most
`session.setLearnTimeoutSeconds` (120 by default). Past it the call fails with `timeout`, the
learner is asked to stop (a flag and an interrupt), and the session is as it was before the call.
Until the stopped learner has ended, the next learning call fails with `busy`; every other action
keeps working. The learner works on a copy of the network, so an abandoned one never changes the
session.
`learn_network` takes its own `time_limit_seconds` (#1090), at most the session's limit and that limit
by default; past it the call fails with `timeout`. It gives the search a deadline at 80% of it. A learner that supports it (the Learning plug-in's
does) stops there and keeps the best structure it has, so the call still returns a network, and
its result says `stopped_early`. `DataLearner.Request.getSearchSeconds()` carries the deadline; it is
new in core 4.51.0, and Learning 1.17.0 on an older core catches the `NoSuchMethodError` and searches with
no deadline.

With the Learning plug-in, the searches are GES (the default, run as GES_DAG so every edge is
oriented), `HillClimbing`, `Tabu`, `MMHC` and `K2`, all scored with BIC on the rows without
missing values; tables come from every row with add-one smoothing (one case per cell), and EM where
values are missing.

## Not yet

- Decision and utility nodes in `create_network` (the other actions edit them since #908).
- Sensitivity, value of information, most probable explanation (plan section 5.2) — as plug-in
  actions registered with `ActionRegistry.register`.
- MEBN (decision 6: later).
- Time limits: the core runs actions synchronously; a server wraps them with its own timeout.
  The learning actions are the exception: they have their own limit (above).

## Tests

`src/test/java/unbbayes/actions/`: one test class per group of actions. The numbers are
checked against Bayes' rule by hand (the disease-test example) and against the asia network's
known priors.
