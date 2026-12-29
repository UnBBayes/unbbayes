package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * {@code create_network} (issue #734): builds a whole Bayesian network from one spec, instead of
 * the dozens of {@code add_node}, {@code add_edge} and {@code set_cpt} calls a model makes
 * today (way (a) of the MCP design, docs/design/mcp-server.md section 6.3).
 * <p>
 * The spec:
 * <pre>
 * {"name": "Flu", "normalize": false, "nodes": [
 *   {"name": "Flu", "states": ["yes", "no"], "cpt": [{"probabilities": [0.1, 0.9]}]},
 *   {"name": "Fever", "states": ["yes", "no"], "description": "Has a fever", "parents": ["Flu"],
 *    "cpt": [{"given": {"Flu": "yes"}, "probabilities": [0.8, 0.2]},
 *            {"given": {"Flu": "no"},  "probabilities": [0.1, 0.9]}]}]}
 * </pre>
 * <b>Reuse:</b> every node, arc and table is made by the {@code add_node}, {@code add_edge} and
 * {@code set_cpt} actions themselves, so names, states, tables and limits are checked exactly
 * as they are one call at a time, and each records its usual undoable edit.
 * <p>
 * <b>All or nothing:</b> the spec is first built in a scratch session. Only if that succeeds is
 * the network built again in the session, inside one undo group, so one {@code undo} takes the
 * whole build back to an empty network and {@code redo} builds it again. Once that build
 * succeeds the old network is gone, as with {@code new_network} (its evidence and undo history
 * too); if it fails anyway, the old network, evidence and undo history are put back (#881). A spec with an error
 * (a bad name, a parent not in the spec, a row of the wrong length, a row that doesn't sum to 1
 * without {@code normalize}) changes nothing, and the error says which node it is in.
 * <p>
 * <b>Forgiving where a model needs to know rather than fail:</b>
 * <ul>
 * <li>an arc that would make a cycle is refused and reported, and the child's table, whose rows
 * name that parent, is left at its default;</li>
 * <li>a node without {@code cpt} keeps the default (uniform) table;</li>
 * <li>a {@code cpt} that lists only some rows gets uniform rows for the others, and the node is
 * flagged as having a default table.</li>
 * </ul>
 * The result lists all three, plus the report of {@code check_network} ({@link CheckActions}) on
 * the new network: probabilities near 0 or 1, parents that make no difference, parts cut off
 * from the rest, very large cliques.
 * <p>
 * Nodes are placed in layers: roots on top, each node one layer below its lowest parent.
 */
final class CreateNetwork extends AbstractAction {

	/** The fields a node of the spec may have. */
	static final Set<String> NODE_FIELDS = new HashSet<String>(
			Arrays.asList("name", "states", "description", "parents", "cpt"));
	/** At most this many configurations are listed per node in {@code defaultRows}. */
	static final int MAX_LISTED_ROWS = 10;
	/** Distance between placed nodes, in canvas pixels: add_node's grid (a card's width, #1843). */
	private static final int GRID_X = StructureActions.GRID_X;
	private static final int GRID_Y = StructureActions.GRID_Y;

	CreateNetwork() {
		super("create_network",
				"Builds a whole Bayesian network in one call from a spec: its nodes, each with states, "
						+ "parents and conditional probability table. Replaces the network open here, like "
						+ "new_network. A spec with an error changes nothing and says which node is wrong. "
						+ "Arcs that would make a cycle are refused, and nodes without a table (or with "
						+ "rows missing) keep uniform defaults; the result lists both, and a check_network "
						+ "report. One undo takes the whole build back. Use only numbers the user gave or "
						+ "agreed to, and ask for the ones the report lists as defaults.",
				Schema.object()
						.required("name", Schema.string("The network's name: 1 to "
								+ NetworkActions.MAX_NETWORK_NAME + " characters, trimmed; it may hold spaces and accents (as rename_network)"))
						.required("nodes", Schema.list("The nodes, in any order", nodeSchema()))
						.optional("normalize", Schema.bool(
								"Divide each row by its sum instead of refusing rows that do not sum to 1")),
				false);
	}

	/** The JSON Schema of one node of the spec. */
	static JSONObject nodeSchema() {
		JSONObject row = new JSONObject().put("type", "object")
				.put("properties", new JSONObject()
						.put("given", Schema.anyObject("Parent name to state name; omit for a node without parents"))
						.put("probabilities", Schema.list("One number per state of the node, in order",
								new JSONObject().put("type", "number"))))
				.put("required", new JSONArray().put("probabilities"));
		return new JSONObject().put("type", "object")
				.put("properties", new JSONObject()
						.put("name", Schema.string("The node's name: letters, digits and _, starting with a letter"))
						.put("states", Schema.strings("Its states, at least two, e.g. [\"yes\", \"no\"]"))
						.put("description", Schema.string("A readable label or explanation"))
						.put("parents", Schema.strings("The names of its parents (causes), other nodes of the spec"))
						.put("cpt", Schema.list("Its table: one row per combination of the parents' states, each "
								+ "with 'given' and 'probabilities' (as set_cpt's rows); rows left out stay uniform",
								row)))
				.put("required", new JSONArray().put("name").put("states"))
				.put("additionalProperties", false);
	}

	@Override
	protected ActionResult run(NetworkSession session, Args args) throws ActionException {
		if (session.isGroupOpen()) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "create_network cannot run inside a batch",
					"Call it on its own.");
		}
		String name = NetworkActions.checkNetworkName(args.string("name"));
		boolean normalize = args.optBoolean("normalize", false);
		List<NodeSpec> specs = parse(session, args.optArray("nodes"));

		// 1. build in a scratch session: any error stops here, with the session untouched
		NetworkSession scratch = new NetworkSession();
		scratch.setNamedRowsOnly(session.isNamedRowsOnly());
		scratch.setMaxNodes(session.getMaxNodes());
		scratch.setMaxStates(session.getMaxStates());
		scratch.setMaxCliqueEntries(session.getMaxCliqueEntries());
		scratch.replaceNetwork(new ProbabilisticNetwork(name), null);
		build(scratch, specs, normalize);

		// 2. build for real, as one undo step. The old network, its evidence and its undo
		// history are kept until the build succeeds: if it fails anyway (an unexpected error,
		// a limit changed since step 1), they are put back and the error is passed on (#881)
		NetworkSession.Saved before = session.save();
		session.switchNetwork(new ProbabilisticNetwork(name), null);
		session.beginGroup(StructureActions.RESOURCES.getString("createNetworkEdit"));
		Report report;
		try {
			report = build(session, specs, normalize);
		} catch (ActionException e) {
			session.cancelGroup();
			session.restore(before);
			throw e;
		} catch (RuntimeException e) {
			session.cancelGroup();
			session.restore(before);
			throw e;
		}
		// the new network replaces the old one: the old undo history goes, as with new_network
		session.getUndoManager().discardAllEdits();
		session.endGroup();
		session.refresh();

		ActionResult check = new CheckActions.CheckNetwork().execute(session, new Args("check_network", null));
		ProbabilisticNetwork net = session.requireNetwork();
		JSONObject data = new JSONObject().put("name", name).put("nodes", net.getNodeCount())
				.put("arcs", net.getEdges().size()).put("refusedArcs", report.refusedArcs)
				.put("defaultTables", report.defaultTables).put("defaultRows", report.defaultRows)
				.put("check", check.getData());
		return ok(summary(name, net, report, check), data, true);
	}

	/** One node of the spec, checked for shape. */
	static final class NodeSpec {
		final int index;
		final String name;
		final JSONObject json;
		final List<String> parents;
		final JSONArray cpt;

		NodeSpec(int index, String name, JSONObject json, List<String> parents, JSONArray cpt) {
			this.index = index;
			this.name = name;
			this.json = json;
			this.parents = parents;
			this.cpt = cpt;
		}

		/** "nodes[2] (Fever)", for error messages. */
		String where() {
			return "nodes[" + index + "] (" + name + ")";
		}
	}

	/**
	 * Checks the shape of the spec: a non-empty list of objects with known fields only, a name
	 * each, parents that are other nodes of the spec, each listed once. Everything else (names,
	 * states, tables) is checked by the actions that build it.
	 */
	static List<NodeSpec> parse(NetworkSession session, JSONArray nodes) throws ActionException {
		if (nodes == null || nodes.length() == 0) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "create_network needs a non-empty 'nodes' list",
					"Give each node as {\"name\", \"states\", \"parents\", \"cpt\"}.");
		}
		if (nodes.length() > session.getMaxNodes()) {
			throw new ActionException(ActionException.TOO_LARGE,
					"the spec has " + nodes.length() + " nodes; the limit here is " + session.getMaxNodes());
		}
		List<NodeSpec> ret = new ArrayList<NodeSpec>();
		Set<String> names = new HashSet<String>();
		for (int i = 0; i < nodes.length(); i++) {
			Object item = nodes.get(i);
			if (!(item instanceof JSONObject)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "nodes[" + i + "] must be an object",
						"Give each node as {\"name\", \"states\", \"parents\", \"cpt\"}.");
			}
			Args node = new Args("nodes[" + i + "]", (JSONObject) item);
			node.allowOnly(NODE_FIELDS);
			String name = node.string("name");
			names.add(name);
			List<String> parents = node.optStrings("parents");
			ret.add(new NodeSpec(i, name, (JSONObject) item,
					parents == null ? new ArrayList<String>() : parents, node.optArray("cpt")));
		}
		for (NodeSpec spec : ret) {
			Set<String> seen = new HashSet<String>();
			for (String parent : spec.parents) {
				if (!names.contains(parent)) {
					throw new ActionException(ActionException.UNKNOWN_NODE,
							spec.where() + " has the parent " + parent + ", which is not a node of the spec",
							"The nodes are " + NetworkSession.abbreviate(new ArrayList<String>(names))
									+ "; add the parent as a node, or fix its name.");
				}
				if (!seen.add(parent)) {
					throw new ActionException(ActionException.ARC_EXISTS,
							spec.where() + " lists the parent " + parent + " twice");
				}
			}
		}
		return ret;
	}

	/** What a build did besides what the spec asked for. */
	static final class Report {
		/** {@code [{from, to, code, reason}]}: arcs refused. */
		final JSONArray refusedArcs = new JSONArray();
		/** {@code [{node, reason}]}: whole tables left at their default. */
		final JSONArray defaultTables = new JSONArray();
		/** {@code [{node, missing, rows, given: [...]}]}: tables given in part. */
		final JSONArray defaultRows = new JSONArray();
	}

	/**
	 * Builds the spec into the session's (empty) network with add_node, add_edge and set_cpt.
	 *
	 * @throws ActionException the first error, naming the node it is in
	 */
	static Report build(NetworkSession session, List<NodeSpec> specs, boolean normalize) throws ActionException {
		Report report = new Report();
		Map<String, Integer> levels = levels(specs);
		Map<Integer, Integer> perLevel = new HashMap<Integer, Integer>();
		Action addNode = new StructureActions.AddNode();
		Action addEdge = new StructureActions.AddEdge();
		Action setCpt = new TableActions.SetCpt();

		for (NodeSpec spec : specs) {
			int level = levels.get(spec.name);
			int column = perLevel.containsKey(level) ? perLevel.get(level) : 0;
			perLevel.put(level, column + 1);
			JSONObject args = new JSONObject().put("name", spec.name).put("states", spec.json.opt("states"))
					.put("x", 100 + GRID_X * column).put("y", 80 + GRID_Y * level);
			if (spec.json.has("description")) {
				args.put("description", spec.json.get("description"));
			}
			call(addNode, session, args, spec);
		}

		Set<String> refusedInto = new HashSet<String>();
		for (NodeSpec spec : specs) {
			for (String parent : spec.parents) {
				try {
					addEdge.execute(session, new Args("add_edge", new JSONObject().put("from", parent).put("to", spec.name)));
				} catch (ActionException e) {
					if (!ActionException.WOULD_CREATE_CYCLE.equals(e.getCode())) {
						throw in(spec, e);
					}
					refusedInto.add(spec.name);
					report.refusedArcs.put(new JSONObject().put("from", parent).put("to", spec.name)
							.put("code", e.getCode()).put("reason", e.getMessage()));
				}
			}
		}

		for (NodeSpec spec : specs) {
			if (spec.cpt == null || spec.cpt.length() == 0) {
				report.defaultTables.put(new JSONObject().put("node", spec.name).put("reason", "no cpt was given"));
				continue;
			}
			if (refusedInto.contains(spec.name)) {
				report.defaultTables.put(new JSONObject().put("node", spec.name).put("reason",
						"an arc into it was refused, so its rows could not be matched to its parents"));
				continue;
			}
			Node node = session.node(spec.name);
			JSONObject args = new JSONObject().put("node", spec.name).put("normalize", normalize);
			if (!(spec.cpt.get(0) instanceof JSONObject)) {
				// numbers, or lists of numbers in get_cpt's order: set_cpt's 'probabilities' form
				args.put("probabilities", spec.cpt);
				call(setCpt, session, args, spec);
				continue;
			}
			JSONArray rows = new JSONArray(spec.cpt.toString());
			List<Integer> missing = missingRows(new CptLayout(node), rows, spec);
			CptLayout layout = new CptLayout(node);
			JSONArray listed = new JSONArray();
			for (int r : missing) {
				JSONArray uniform = new JSONArray();
				for (int s = 0; s < layout.getStateCount(); s++) {
					uniform.put(1.0 / layout.getStateCount());
				}
				rows.put(new JSONObject().put("given", layout.configuration(r)).put("probabilities", uniform));
				if (listed.length() < MAX_LISTED_ROWS) {
					listed.put(layout.configuration(r));
				}
			}
			call(setCpt, session, args.put("rows", rows), spec);
			if (!missing.isEmpty()) {
				session.markDefaultTable(node);
				report.defaultRows.put(new JSONObject().put("node", spec.name).put("missing", missing.size())
						.put("rows", layout.getRowCount()).put("given", listed));
			}
		}
		return report;
	}

	/**
	 * The rows of the table that {@code rows} does not give, after checking that every given
	 * row names exactly the node's parents, with known states, at most once.
	 */
	private static List<Integer> missingRows(CptLayout layout, JSONArray rows, NodeSpec spec) throws ActionException {
		boolean[] given = new boolean[layout.getRowCount()];
		for (int i = 0; i < rows.length(); i++) {
			Object item = rows.get(i);
			if (!(item instanceof JSONObject) || !(((JSONObject) item).opt("probabilities") instanceof JSONArray)) {
				throw in(spec, new ActionException(ActionException.INVALID_TABLE,
						"cpt[" + i + "] must be an object with 'given' and 'probabilities'"));
			}
			JSONObject configuration = ((JSONObject) item).optJSONObject("given");
			Map<String, String> map = new LinkedHashMap<String, String>();
			if (configuration != null) {
				for (Iterator<String> keys = configuration.keys(); keys.hasNext();) {
					String parent = keys.next();
					map.put(parent, String.valueOf(configuration.get(parent)));
				}
			}
			int row;
			try {
				row = layout.rowOf(map);
			} catch (ActionException e) {
				throw in(spec, new ActionException(e.getCode(), "cpt[" + i + "]: " + e.getMessage(), e.getHint(), e));
			}
			if (given[row]) {
				throw in(spec, new ActionException(ActionException.INVALID_TABLE,
						"cpt[" + i + "] repeats " + layout.describeRow(row)));
			}
			given[row] = true;
		}
		List<Integer> ret = new ArrayList<Integer>();
		for (int r = 0; r < given.length; r++) {
			if (!given[r]) {
				ret.add(r);
			}
		}
		return ret;
	}

	/** Runs one building action, naming the spec's node in any error. */
	private static ActionResult call(Action action, NetworkSession session, JSONObject args, NodeSpec spec)
			throws ActionException {
		try {
			return action.execute(session, new Args(action.getName(), args));
		} catch (ActionException e) {
			throw in(spec, e);
		}
	}

	/** {@code e} with "nodes[i] (Name): " in front of its message. */
	private static ActionException in(NodeSpec spec, ActionException e) {
		if (e.getMessage() != null && e.getMessage().startsWith(spec.where())) {
			return e;
		}
		return new ActionException(e.getCode(), spec.where() + ": " + e.getMessage(), e.getHint(), e);
	}

	/**
	 * The layer of each node: 0 for a node without parents, else one more than its lowest
	 * parent. A cycle in the spec is cut where it is found (its arc is refused later anyway).
	 */
	static Map<String, Integer> levels(List<NodeSpec> specs) {
		Map<String, NodeSpec> byName = new HashMap<String, NodeSpec>();
		for (NodeSpec spec : specs) {
			byName.put(spec.name, spec);
		}
		Map<String, Integer> ret = new HashMap<String, Integer>();
		for (NodeSpec spec : specs) {
			level(spec, byName, ret, new HashSet<String>());
		}
		return ret;
	}

	private static int level(NodeSpec spec, Map<String, NodeSpec> byName, Map<String, Integer> done,
			Set<String> visiting) {
		Integer known = done.get(spec.name);
		if (known != null) {
			return known;
		}
		if (!visiting.add(spec.name)) {
			return 0; // a cycle: placed as if this arc were not there
		}
		int level = 0;
		for (String parent : spec.parents) {
			NodeSpec p = byName.get(parent);
			if (p != null && !visiting.contains(parent)) {
				level = Math.max(level, level(p, byName, done, visiting) + 1);
			}
		}
		visiting.remove(spec.name);
		done.put(spec.name, level);
		return level;
	}

	/** "Created network Flu with 3 nodes and 2 arcs. Refused ... Left at defaults ... Check: ..." */
	private static String summary(String name, ProbabilisticNetwork net, Report report, ActionResult check) {
		StringBuilder ret = new StringBuilder("Created network ").append(name).append(" with ")
				.append(net.getNodeCount()).append(net.getNodeCount() == 1 ? " node and " : " nodes and ")
				.append(net.getEdges().size()).append(net.getEdges().size() == 1 ? " arc." : " arcs.");
		if (report.refusedArcs.length() > 0) {
			ret.append(" Refused ").append(report.refusedArcs.length())
					.append(report.refusedArcs.length() == 1 ? " arc" : " arcs").append(" that would make a cycle:");
			for (int i = 0; i < report.refusedArcs.length(); i++) {
				JSONObject arc = report.refusedArcs.getJSONObject(i);
				ret.append(i == 0 ? " " : ", ").append(arc.getString("from")).append(" -> ").append(arc.getString("to"));
			}
			ret.append('.');
		}
		List<String> defaults = new ArrayList<String>();
		for (int i = 0; i < report.defaultTables.length(); i++) {
			defaults.add(report.defaultTables.getJSONObject(i).getString("node"));
		}
		for (int i = 0; i < report.defaultRows.length(); i++) {
			JSONObject rows = report.defaultRows.getJSONObject(i);
			defaults.add(rows.getString("node") + " (" + rows.getInt("missing") + " of " + rows.getInt("rows") + " rows)");
		}
		if (!defaults.isEmpty()) {
			ret.append(" Uniform defaults, to ask the user about: ").append(String.join(", ", defaults)).append('.');
		}
		return ret.append(" Check: ").append(check.getSummary()).toString();
	}
}
