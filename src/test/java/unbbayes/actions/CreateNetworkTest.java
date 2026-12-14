package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Node;

/**
 * Tests of {@code create_network} (issue #734): a whole network from one spec, all or nothing,
 * one undo step, with refused arcs, default tables and rows, and the check report in the result.
 */
public class CreateNetworkTest extends ActionTestSupport {

	/** The disease-test network of {@link ActionTestSupport#buildDiseaseTest()} as one spec. */
	private static final String DISEASE_TEST = "{'name': 'DiseaseTest', 'nodes': ["
			+ "{'name': 'Test', 'states': ['positive', 'negative'], 'parents': ['Disease'], 'cpt': ["
			+ "  {'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1]},"
			+ "  {'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]},"
			+ "{'name': 'Disease', 'states': ['yes', 'no'], 'description': 'Has the disease',"
			+ "  'cpt': [{'probabilities': [0.01, 0.99]}]}]}";

	/** The spec builds the same network as the step-by-step calls; the answer is the textbook one. */
	@Test
	public void buildsTheDiseaseTest() throws Exception {
		ActionResult result = actions.run(session, "create_network", json(DISEASE_TEST));
		assertTrue(result.toString(), result.isOk());
		assertTrue(result.isUndoable());
		JSONObject data = result.getData();
		assertEquals("DiseaseTest", data.getString("name"));
		assertEquals(2, data.getInt("nodes"));
		assertEquals(1, data.getInt("arcs"));
		assertEquals(0, data.getJSONArray("refusedArcs").length());
		assertEquals(0, data.getJSONArray("defaultTables").length());
		assertEquals(0, data.getJSONArray("defaultRows").length());
		assertEquals(0, data.getJSONObject("check").getInt("count"));
		assertTrue(data.getJSONObject("check").getBoolean("compiles"));
		assertEquals("Created network DiseaseTest with 2 nodes and 1 arc. Check: No problems found.",
				result.getSummary());

		assertEquals("Has the disease", session.node("Disease").getDescription());
		assertTrue(session.nodesWithDefaultTables().isEmpty());
		JSONObject query = ok("query", "{'evidence': {'Test': 'positive'}, 'targets': ['Disease']}");
		assertEquals(0.009 / (0.009 + 0.0495), posterior(query, "Disease")[0], 1e-5);
	}

	/** Parents are placed above their children, whatever the order of the spec. */
	@Test
	public void placesParentsAboveChildren() throws Exception {
		ok("create_network", DISEASE_TEST);
		Node disease = session.node("Disease");
		Node test = session.node("Test");
		assertTrue(disease.getPosition().getY() < test.getPosition().getY());
	}

	/** One undo takes the whole build back to an empty network; redo builds it again. */
	@Test
	public void oneUndoStep() throws Exception {
		ok("create_network", DISEASE_TEST);
		assertEquals("Create Network", session.getUndoName());
		ok("undo", null);
		assertEquals(0, session.getNetwork().getNodeCount());
		assertEquals("DiseaseTest", session.getNetwork().getName());
		ok("redo", null);
		assertEquals(2, session.getNetwork().getNodeCount());
		JSONObject query = ok("query", "{'evidence': {'Test': 'positive'}, 'targets': ['Disease']}");
		assertEquals(0.153846, posterior(query, "Disease")[0], 1e-5);
	}

	/** It replaces the network open in the session, like new_network: evidence and history go. */
	@Test
	public void replacesTheOpenNetwork() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/asia.net").getAbsolutePath() + "'}");
		ok("add_node", "{'name': 'Noise', 'states': ['yes', 'no']}");
		ok("set_evidence", "{'evidence': {'A': 'yes'}}");
		ok("create_network", DISEASE_TEST);
		assertEquals(2, session.getNetwork().getNodeCount());
		assertTrue(session.getEvidence().isEmpty());
		assertEquals("Create Network", session.getUndoName());
		ok("undo", null);
		fails(ActionException.NOTHING_TO_UNDO, "undo", null);
	}

	/** A spec with an error changes nothing, and the error names the node. */
	@Test
	public void anErrorChangesNothing() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/asia.net").getAbsolutePath() + "'}");
		ok("add_node", "{'name': 'Noise', 'states': ['yes', 'no']}");
		String before = ok("describe_network", null).toString();

		ActionException e = fails(ActionException.INVALID_TABLE, "create_network", DISEASE_TEST.replace("0.05, 0.95", "0.05, 0.9"));
		assertTrue(e.getMessage(), e.getMessage().startsWith("nodes[0] (Test): "));
		assertTrue(e.getMessage(), e.getMessage().contains("sums to 0.95"));
		assertEquals(before, ok("describe_network", null).toString());
		assertEquals("Add Node", session.getUndoName());
	}

	/**
	 * If the real build fails although the scratch build passed (here the editor's refresh hook
	 * throws once), the old network, its evidence and its undo history are put back (#881).
	 */
	@Test
	public void aFailedSecondBuildKeepsTheOldNetwork() throws Exception {
		ok("open_network", "{'path': '" + new File("examples/bn/net/asia.net").getAbsolutePath() + "'}");
		ok("add_node", "{'name': 'Noise', 'states': ['yes', 'no']}");
		ok("set_evidence", "{'evidence': {'A': 'yes'}}");
		// the compiled tree is a cache, dropped on restore and rebuilt by the next query
		JSONObject described = ok("describe_network", null);
		described.remove("compiled");
		String before = described.toString();
		final boolean[] thrown = { false };
		session.setRefresh(new Runnable() {
			public void run() {
				if (!thrown[0]) {
					thrown[0] = true;
					throw new IllegalStateException("refresh failed");
				}
			}
		});

		ActionException e = fails(ActionException.INTERNAL, "create_network", DISEASE_TEST);
		assertTrue(e.getMessage(), e.getMessage().contains("refresh failed"));
		assertTrue(thrown[0]);
		JSONObject after = ok("describe_network", null);
		after.remove("compiled");
		assertEquals(before, after.toString());
		assertEquals("Add Node", session.getUndoName());
		assertTrue(session.hasDefaultTable(session.node("Noise")));
		assertEquals("yes", session.getEvidence().get("A").toJSON());
		ok("undo", null);
		assertEquals(8, session.getNetwork().getNodeCount());
	}

	/** Errors found while reading the spec, before anything is built. */
	@Test
	public void malformedSpecs() {
		fails(ActionException.INVALID_ARGUMENTS, "create_network", "{'name': 'X', 'nodes': []}");
		fails(ActionException.INVALID_ARGUMENTS, "create_network", "{'name': 'X'}");
		fails(ActionException.INVALID_ARGUMENTS, "create_network", "{'name': '" + "x".repeat(101) + "', 'nodes': [{'name': 'A', 'states': ['y', 'n']}]}");
		fails(ActionException.INVALID_ARGUMENTS, "create_network", "{'name': 'X', 'nodes': ['A']}");
		ActionException unknownField = fails(ActionException.INVALID_ARGUMENTS, "create_network",
				"{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n'], 'parent': ['B']}]}");
		assertTrue(unknownField.getMessage(), unknownField.getMessage().contains("'parent'"));
		ActionException unknownParent = fails(ActionException.UNKNOWN_NODE, "create_network",
				"{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n'], 'parents': ['B']}]}");
		assertTrue(unknownParent.getMessage(), unknownParent.getMessage().startsWith("nodes[0] (A) has the parent B"));
		fails(ActionException.ARC_EXISTS, "create_network", "{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n']},"
				+ "{'name': 'B', 'states': ['y', 'n'], 'parents': ['A', 'A']}]}");
		fails(ActionException.DUPLICATE_NAME, "create_network", "{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n']},"
				+ "{'name': 'A', 'states': ['y', 'n']}]}");
		fails(ActionException.DUPLICATE_NAME, "create_network", "{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'y']}]}");
		fails(ActionException.INVALID_ARGUMENTS, "create_network", "{'name': 'X', 'nodes': [{'name': 'A'}]}");
		assertEquals(null, session.getNetwork());
	}

	/** Rows that name the wrong parents or states, repeat, or have the wrong length. */
	@Test
	public void badRows() {
		String head = "{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n']},"
				+ "{'name': 'B', 'states': ['y', 'n'], 'parents': ['A'], 'cpt': [";
		fails(ActionException.UNKNOWN_STATE, "create_network", head + "{'given': {'A': 'maybe'}, 'probabilities': [0.5, 0.5]}]}]}");
		fails(ActionException.INVALID_TABLE, "create_network", head + "{'given': {'C': 'y'}, 'probabilities': [0.5, 0.5]}]}]}");
		fails(ActionException.INVALID_TABLE, "create_network", head + "{'probabilities': [0.5, 0.5]}]}]}");
		fails(ActionException.INVALID_TABLE, "create_network", head + "{'given': {'A': 'y'}, 'probabilities': [0.5, 0.5]},"
				+ "{'given': {'A': 'y'}, 'probabilities': [0.5, 0.5]}]}]}");
		ActionException e = fails(ActionException.INVALID_TABLE, "create_network",
				head + "{'given': {'A': 'y'}, 'probabilities': [1]}]}]}");
		assertTrue(e.getMessage(), e.getMessage().startsWith("nodes[1] (B): "));
		fails(ActionException.INVALID_TABLE, "create_network", head + "{'given': {'A': 'y'}}]}]}");
	}

	/** normalize divides each row by its sum, as set_cpt does. */
	@Test
	public void normalize() throws Exception {
		ok("create_network", "{'name': 'X', 'normalize': true, 'nodes': [{'name': 'A', 'states': ['y', 'n'], "
				+ "'cpt': [{'probabilities': [2, 8]}]}]}");
		JSONArray row = ok("get_cpt", "{'node': 'A'}").getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities");
		assertEquals(0.2, row.getDouble(0), 1e-6);
	}

	/** set_cpt's 'probabilities' form is accepted too: numbers for a root, lists in get_cpt's order. */
	@Test
	public void probabilitiesForm() throws Exception {
		ok("create_network", "{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n'], 'cpt': [0.3, 0.7]},"
				+ "{'name': 'B', 'states': ['y', 'n'], 'parents': ['A'], 'cpt': [[0.9, 0.1], [0.2, 0.8]]}]}");
		JSONArray rows = ok("get_cpt", "{'node': 'B'}").getJSONArray("rows");
		assertEquals("y", rows.getJSONObject(0).getJSONObject("given").getString("A"));
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertTrue(session.nodesWithDefaultTables().isEmpty());
	}

	/** An arc that would make a cycle is refused and reported; its child keeps a default table. */
	@Test
	public void refusesCycles() throws Exception {
		ActionResult result = actions.run(session, "create_network", json("{'name': 'Loop', 'nodes': ["
				+ "{'name': 'A', 'states': ['y', 'n'], 'parents': ['B'], 'cpt': ["
				+ "  {'given': {'B': 'y'}, 'probabilities': [0.9, 0.1]}, {'given': {'B': 'n'}, 'probabilities': [0.1, 0.9]}]},"
				+ "{'name': 'B', 'states': ['y', 'n'], 'parents': ['A'], 'cpt': ["
				+ "  {'given': {'A': 'y'}, 'probabilities': [0.8, 0.2]}, {'given': {'A': 'n'}, 'probabilities': [0.3, 0.7]}]},"
				+ "{'name': 'C', 'states': ['y', 'n'], 'parents': ['C']}]}"));
		assertTrue(result.toString(), result.isOk());
		JSONObject data = result.getData();
		JSONArray refused = data.getJSONArray("refusedArcs");
		assertEquals(2, refused.length());
		assertEquals("A", refused.getJSONObject(0).getString("from"));
		assertEquals("B", refused.getJSONObject(0).getString("to"));
		assertEquals(ActionException.WOULD_CREATE_CYCLE, refused.getJSONObject(0).getString("code"));
		assertEquals("C", refused.getJSONObject(1).getString("to"));
		assertEquals(1, data.getInt("arcs"));
		assertTrue(result.getSummary(), result.getSummary().contains("Refused 2 arcs that would make a cycle: A -> B, C -> C."));
		JSONArray defaults = data.getJSONArray("defaultTables");
		assertEquals(2, defaults.length());
		assertEquals("B", defaults.getJSONObject(0).getString("node"));
		assertTrue(defaults.getJSONObject(0).getString("reason").contains("refused"));
		assertEquals("C", defaults.getJSONObject(1).getString("node"));
		// A's table, with the arc B -> A that was kept, was set
		assertFalse(session.hasDefaultTable(session.node("A")));
	}

	/** Rows left out get uniform values and are listed; the node is flagged as a default table. */
	@Test
	public void missingRowsAreDefaults() throws Exception {
		ActionResult result = actions.run(session, "create_network", json("{'name': 'X', 'nodes': ["
				+ "{'name': 'A', 'states': ['y', 'n'], 'cpt': [{'probabilities': [0.5, 0.5]}]},"
				+ "{'name': 'B', 'states': ['y', 'n'], 'cpt': [{'probabilities': [0.5, 0.5]}]},"
				+ "{'name': 'C', 'states': ['y', 'n', 'm'], 'parents': ['A', 'B'], 'cpt': ["
				+ "  {'given': {'A': 'y', 'B': 'y'}, 'probabilities': [0.7, 0.2, 0.1]}]}]}"));
		assertTrue(result.toString(), result.isOk());
		JSONArray rows = result.getData().getJSONArray("defaultRows");
		assertEquals(1, rows.length());
		JSONObject c = rows.getJSONObject(0);
		assertEquals("C", c.getString("node"));
		assertEquals(3, c.getInt("missing"));
		assertEquals(4, c.getInt("rows"));
		assertEquals(3, c.getJSONArray("given").length());
		assertTrue(result.getSummary(), result.getSummary().contains("C (3 of 4 rows)"));
		assertTrue(session.hasDefaultTable(session.node("C")));
		assertTrue(result.getData().getJSONObject("check").toString().contains(CheckActions.DEFAULT_TABLE));

		JSONArray table = ok("get_cpt", "{'node': 'C'}").getJSONArray("rows");
		assertEquals(0.7, table.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertEquals(1.0 / 3, table.getJSONObject(1).getJSONArray("probabilities").getDouble(0), 1e-6);
	}

	/** A node without cpt keeps its default table, listed in the result. */
	@Test
	public void noCptIsADefault() {
		ActionResult result = actions.run(session, "create_network",
				json("{'name': 'X', 'nodes': [{'name': 'A', 'states': ['y', 'n']}]}"));
		assertTrue(result.toString(), result.isOk());
		JSONArray defaults = result.getData().getJSONArray("defaultTables");
		assertEquals("A", defaults.getJSONObject(0).getString("node"));
		assertEquals("no cpt was given", defaults.getJSONObject(0).getString("reason"));
		assertTrue(result.getSummary(), result.getSummary().contains("Uniform defaults, to ask the user about: A."));
		assertEquals(1, session.nodesWithDefaultTables().size());
	}

	/** The check report flags probabilities near 0 or 1. */
	@Test
	public void reportsExtremeProbabilities() {
		JSONObject data = ok("create_network", DISEASE_TEST.replace("0.01, 0.99", "0.0001, 0.9999"));
		JSONArray problems = data.getJSONObject("check").getJSONArray("problems");
		assertEquals(1, problems.length());
		assertEquals(CheckActions.EXTREME_PROBABILITY, problems.getJSONObject(0).getString("kind"));
		assertEquals("Disease", problems.getJSONObject(0).getString("node"));
	}

	/** Inside a batch it is refused, and the batch changes nothing. */
	@Test
	public void notInsideABatch() {
		buildDiseaseTest();
		ActionException e = fails(ActionException.INVALID_ARGUMENTS, "batch", "{'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'Extra', 'states': ['y', 'n']}},"
				+ "{'action': 'create_network', 'args': " + DISEASE_TEST + "}]}");
		assertTrue(e.getMessage(), e.getMessage().contains("cannot run inside a batch"));
		assertEquals(2, session.getNetwork().getNodeCount());
	}

	/** The session's limits apply: too many nodes is refused before anything is built. */
	@Test
	public void limits() {
		session.setMaxNodes(1);
		fails(ActionException.TOO_LARGE, "create_network", DISEASE_TEST);
		session.setMaxNodes(10);
		session.setMaxStates(2);
		fails(ActionException.TOO_LARGE, "create_network",
				"{'name': 'X', 'nodes': [{'name': 'A', 'states': ['a', 'b', 'c']}]}");
	}

	/** The tool's schema describes the node spec. */
	@Test
	public void schema() {
		JSONObject schema = actions.get("create_network").getInputSchema();
		assertEquals("[\"name\",\"nodes\"]", schema.getJSONArray("required").toString());
		JSONObject node = schema.getJSONObject("properties").getJSONObject("nodes").getJSONObject("items");
		assertTrue(node.getJSONObject("properties").has("cpt"));
		assertFalse(node.getBoolean("additionalProperties"));
		assertFalse(actions.get("create_network").isReadOnly());
	}
}
