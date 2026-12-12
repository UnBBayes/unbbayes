package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Invariants of the action layer over seeded random sequences of calls (issue #861, following
 * #810). After every call it checks, comparing the whole session state (nodes, descriptions,
 * states, positions, arcs, every table, the evidence and the default-table flags):
 * <ol type="a">
 * <li>a failed call leaves the state unchanged;</li>
 * <li>an edit followed by {@code undo} gives the state before the edit;</li>
 * <li>{@code undo} followed by {@code redo} gives the state after the edit;</li>
 * <li>no call fails with {@link ActionException#INTERNAL}.</li>
 * </ol>
 * The seeds are fixed and the sequences short, so the test is deterministic and runs in the
 * normal build in a few seconds. A failure names the seed and lists the calls that led to it,
 * so it can be replayed by running {@link #run(long)} with that seed.
 */
public class ActionInvariantsTest {

	/**
	 * How many sequences, each with its own seed: 60 in the normal build; set the system property
	 * {@code unbbayes.invariants.sequences} for a deeper run, e.g. {@code -Dunbbayes.invariants.sequences=5000}.
	 */
	private static final int SEQUENCES = Integer.getInteger("unbbayes.invariants.sequences", 60);
	/** Calls per sequence (not counting the undo and redo of checks (b) and (c)). */
	private static final int CALLS = 60;

	private static final String[] NAMES = { "A", "B", "C", "D", "E" };
	private static final String[][] STATES = { { "yes", "no" }, { "lo", "mid", "hi" }, { "t", "f" },
			{ "yes", "no", "maybe" } };
	/** The actions that change the network and so are checked with undo and redo. */
	private static final String[] EDITS = { "add_node", "remove_node", "rename_node", "set_states", "add_edge",
			"remove_edge", "move_node", "set_cpt" };

	private final ActionRegistry actions = ActionRegistry.standard();

	/** Every seed of {@link #SEQUENCES}. */
	@Test
	public void invariantsHold() {
		for (long seed = 1; seed <= SEQUENCES; seed++) {
			run(seed);
		}
	}

	/** The state compared includes the default-table flags (what #810 lost). */
	@Test
	public void stateIncludesTheDefaultFlags() {
		NetworkSession session = new NetworkSession();
		actions.run(session, "new_network", new JSONObject().put("name", "N"));
		actions.run(session, "add_node", new JSONObject().put("name", "A").put("states", new JSONArray().put("y").put("n")));
		String before = state(session);
		session.markTableSet(session.getNetwork().getNode("A"));
		assertNotEquals(before, state(session));
	}

	/**
	 * Renaming a node to its own name records no step, so it must not say it can be undone: an
	 * undo would take back the edit before it (found by these invariants).
	 */
	@Test
	public void renameToTheSameNameIsNotUndoable() {
		NetworkSession session = new NetworkSession();
		actions.run(session, "new_network", new JSONObject().put("name", "N"));
		actions.run(session, "add_node", new JSONObject().put("name", "A").put("states", new JSONArray().put("y").put("n")));
		ActionResult result = actions.run(session, "rename_node", new JSONObject().put("name", "A").put("new_name", "A"));
		assertTrue(result.toString(), result.isOk());
		assertFalse(result.isUndoable());
	}

	/** Likewise set_cpt with the values a table that is not a default already has. */
	@Test
	public void setCptToTheSameValuesIsNotUndoable() {
		NetworkSession session = new NetworkSession();
		actions.run(session, "new_network", new JSONObject().put("name", "N"));
		actions.run(session, "add_node", new JSONObject().put("name", "A").put("states", new JSONArray().put("y").put("n")));
		JSONObject args = new JSONObject().put("node", "A").put("probabilities", new JSONArray().put(0.3).put(0.7));
		assertTrue(actions.run(session, "set_cpt", args).isUndoable());
		ActionResult again = actions.run(session, "set_cpt", args);
		assertTrue(again.toString(), again.isOk());
		assertFalse(again.isUndoable());
	}

	/** One sequence: a fresh session, then {@link #CALLS} random calls, checking after each. */
	void run(long seed) {
		Random random = new Random(seed);
		NetworkSession session = new NetworkSession();
		List<String> log = new ArrayList<String>();
		call(session, log, seed, "new_network", new JSONObject().put("name", "N"));
		for (int i = 0; i < CALLS; i++) {
			String name;
			JSONObject args;
			int pick = random.nextInt(100);
			if (pick < 55) {
				name = EDITS[random.nextInt(EDITS.length)];
				args = argsFor(name, session, random);
			} else if (pick < 63) {
				name = "batch";
				JSONArray calls = new JSONArray();
				int size = 2 + random.nextInt(3);
				for (int c = 0; c < size; c++) {
					String inner = EDITS[random.nextInt(EDITS.length)];
					calls.put(new JSONObject().put("action", inner).put("args", argsFor(inner, session, random)));
				}
				args = new JSONObject().put("actions", calls);
			} else if (pick < 75) {
				name = "set_evidence";
				args = evidence(session, random);
			} else if (pick < 80) {
				name = "clear_evidence";
				args = new JSONObject();
				if (random.nextBoolean()) {
					args.put("nodes", new JSONArray().put(someName(session, random)));
				}
			} else if (pick < 85) {
				name = "query";
				args = new JSONObject();
			} else if (pick < 88) {
				name = "compile";
				args = new JSONObject();
			} else if (pick < 94) {
				name = "undo";
				args = new JSONObject();
			} else {
				name = "redo";
				args = new JSONObject();
			}
			step(session, log, seed, name, args);
		}
	}

	/** One call and the checks after it. */
	private void step(NetworkSession session, List<String> log, long seed, String name, JSONObject args) {
		String before = state(session);
		ActionResult result = call(session, log, seed, name, args);
		if (!result.isOk()) {
			check(seed, log, "(a) a failed call changed the state", before, state(session));
			return;
		}
		if (!result.isUndoable() || name.equals("undo") || name.equals("redo")) {
			return;
		}
		String after = state(session);
		ActionResult undone = call(session, log, seed, "undo", new JSONObject());
		if (!undone.isOk()) {
			fail(report(seed, log, "(b) undo after an undoable edit failed: " + undone));
		}
		check(seed, log, "(b) undo did not give back the state before the edit", before, state(session));
		ActionResult redone = call(session, log, seed, "redo", new JSONObject());
		if (!redone.isOk()) {
			fail(report(seed, log, "(c) redo after undo failed: " + redone));
		}
		check(seed, log, "(c) redo did not give back the state after the edit", after, state(session));
	}

	/** Runs a call, logs it, and checks (d). */
	private ActionResult call(NetworkSession session, List<String> log, long seed, String name, JSONObject args) {
		ActionResult result = actions.run(session, name, args);
		log.add(name + " " + args + (result.isOk() ? "" : "  -> " + result.getError().getCode()));
		if (!result.isOk() && ActionException.INTERNAL.equals(result.getError().getCode())) {
			fail(report(seed, log, "(d) internal error: " + result));
		}
		return result;
	}

	private static void check(long seed, List<String> log, String what, String expected, String actual) {
		if (!expected.equals(actual)) {
			assertEquals(report(seed, log, what), expected, actual);
		}
	}

	private static String report(long seed, List<String> log, String what) {
		StringBuilder ret = new StringBuilder(what).append("; seed ").append(seed).append(", calls:");
		for (String line : log) {
			ret.append("\n  ").append(line);
		}
		return ret.toString();
	}

	// ------------------------------------------------------------------------------------
	// random arguments: mostly valid, sometimes not, so failures are exercised too

	private JSONObject argsFor(String name, NetworkSession session, Random random) {
		JSONObject ret = new JSONObject();
		if (name.equals("add_node")) {
			return ret.put("name", NAMES[random.nextInt(NAMES.length)]).put("states", states(random));
		}
		if (name.equals("remove_node")) {
			return ret.put("name", someName(session, random));
		}
		if (name.equals("rename_node")) {
			return ret.put("name", someName(session, random)).put("new_name", NAMES[random.nextInt(NAMES.length)]);
		}
		if (name.equals("set_states")) {
			return ret.put("name", someName(session, random)).put("states", states(random));
		}
		if (name.equals("add_edge")) {
			return ret.put("from", someName(session, random)).put("to", someName(session, random));
		}
		if (name.equals("remove_edge")) {
			List<Edge> edges = session.getNetwork().getEdges();
			if (!edges.isEmpty() && random.nextInt(4) > 0) {
				Edge edge = edges.get(random.nextInt(edges.size()));
				return ret.put("from", edge.getOriginNode().getName()).put("to", edge.getDestinationNode().getName());
			}
			return ret.put("from", someName(session, random)).put("to", someName(session, random));
		}
		if (name.equals("move_node")) {
			return ret.put("name", someName(session, random)).put("x", random.nextInt(800)).put("y",
					random.nextInt(600));
		}
		// set_cpt
		String node = someName(session, random);
		ret.put("node", node);
		Node target = session.getNetwork().getNode(node);
		int rows = 1;
		int states = 2;
		if (target != null) {
			states = target.getStatesSize();
			for (Node parent : target.getParents()) {
				rows *= parent.getStatesSize();
			}
		}
		if (random.nextInt(8) == 0) {
			rows++; // the wrong number of rows: set_cpt must refuse it and change nothing
		}
		JSONArray table = new JSONArray();
		for (int r = 0; r < rows; r++) {
			table.put(distribution(states, random));
		}
		return ret.put("probabilities", rows == 1 ? table.getJSONArray(0) : table);
	}

	/** A distribution in hundredths, sometimes with zeros (which can make evidence impossible). */
	private static JSONArray distribution(int states, Random random) {
		int[] parts = new int[states];
		int left = 100;
		for (int s = 0; s < states - 1; s++) {
			parts[s] = random.nextInt(4) == 0 ? 0 : random.nextInt(left + 1);
			left -= parts[s];
		}
		parts[states - 1] = left;
		JSONArray ret = new JSONArray();
		for (int part : parts) {
			ret.put(part / 100.0);
		}
		return ret;
	}

	private static JSONArray states(Random random) {
		JSONArray ret = new JSONArray();
		for (String state : STATES[random.nextInt(STATES.length)]) {
			ret.put(state);
		}
		return ret;
	}

	private static JSONObject evidence(NetworkSession session, Random random) {
		String node = someName(session, random);
		Node target = session.getNetwork().getNode(node);
		String state = target == null || random.nextInt(10) == 0 ? "nope"
				: target.getStateAt(random.nextInt(target.getStatesSize()));
		Object finding = random.nextInt(4) == 0 ? new JSONObject().put("not", state) : state;
		return new JSONObject().put("evidence", new JSONObject().put(node, finding));
	}

	/** A node of the network, or now and then a name that is not one. */
	private static String someName(NetworkSession session, Random random) {
		List<Node> nodes = session.getNetwork().getNodes();
		if (nodes.isEmpty() || random.nextInt(10) == 0) {
			return NAMES[random.nextInt(NAMES.length)];
		}
		return nodes.get(random.nextInt(nodes.size())).getName();
	}

	// ------------------------------------------------------------------------------------

	/**
	 * The session's whole state as text: every node (by name) with its description, states,
	 * position, parents and table (variables in the table's order, values to 1e-6), then the
	 * evidence and the nodes whose tables are defaults. The compiled tree is a cache and left out.
	 */
	static String state(NetworkSession session) {
		ProbabilisticNetwork net = session.getNetwork();
		if (net == null) {
			return "no network";
		}
		Map<String, String> nodes = new TreeMap<String, String>();
		for (Node node : net.getNodes()) {
			StringBuilder line = new StringBuilder();
			line.append(NetworkSession.typeOf(node)).append(" '").append(node.getDescription()).append("' ")
					.append(NetworkSession.states(node)).append(" at (").append(node.getPosition().getX()).append(", ")
					.append(node.getPosition().getY()).append(")");
			List<String> parents = NetworkSession.names(node.getParents());
			Collections.sort(parents);
			line.append(" parents ").append(parents);
			if (node instanceof ProbabilisticNode) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				List<String> variables = new ArrayList<String>();
				for (int v = 0; v < table.getVariablesSize(); v++) {
					variables.add(table.getVariableAt(v).getName());
				}
				line.append(" table ").append(variables).append(" [");
				for (int i = 0; i < table.tableSize(); i++) {
					// rounded to 1e-6: compile rewrites tables in the last float bits (#863)
					line.append(i == 0 ? "" : ", ").append(Math.round(table.getValue(i) * 1e6) / 1e6);
				}
				line.append(']');
			}
			nodes.put(node.getName(), line.toString());
		}
		List<String> arcs = new ArrayList<String>();
		for (Edge edge : net.getEdges()) {
			arcs.add(edge.getOriginNode().getName() + "->" + edge.getDestinationNode().getName());
		}
		Collections.sort(arcs);
		Map<String, String> evidence = new TreeMap<String, String>();
		for (Map.Entry<String, Finding> entry : session.getEvidence().entrySet()) {
			evidence.put(entry.getKey(), entry.getValue().describe());
		}
		List<String> defaults = new ArrayList<String>(session.nodesWithDefaultTables());
		Collections.sort(defaults);
		StringBuilder ret = new StringBuilder();
		for (Map.Entry<String, String> entry : nodes.entrySet()) {
			ret.append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
		}
		return ret.append("arcs ").append(arcs).append("\nevidence ").append(evidence).append("\ndefault tables ")
				.append(defaults).toString();
	}
}
