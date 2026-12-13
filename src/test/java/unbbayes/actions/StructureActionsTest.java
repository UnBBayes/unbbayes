package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of add_node, remove_node, rename_node, set_states, add_edge and remove_edge, and of
 * undoing each (issue #486).
 */
public class StructureActionsTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	/** Actions on a session without a network fail with no_network. */
	@Test
	public void needsANetwork() {
		fails(ActionException.NO_NETWORK, "add_node", "{'name': 'A', 'states': ['a', 'b']}");
		fails(ActionException.NO_NETWORK, "describe_network", null);
	}

	/** add_node makes a uniform, flagged table, placed on a free grid cell. */
	@Test
	public void addNode() {
		ok("new_network", "{'name': 'N'}");
		JSONObject a = ok("add_node", "{'name': 'A', 'states': ['a1', 'a2', 'a3'], 'description': 'The A'}");
		assertTrue(a.getBoolean("defaultTable"));
		JSONObject b = ok("add_node", "{'name': 'B', 'states': ['b1', 'b2']}");
		assertFalse("nodes are not stacked", a.getDouble("x") == b.getDouble("x") && a.getDouble("y") == b.getDouble("y"));
		JSONObject cpt = ok("get_cpt", "{'node': 'A'}");
		assertEquals(1.0 / 3, cpt.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		JSONObject d = ok("describe_network", null);
		assertEquals("The A", d.getJSONArray("nodes").getJSONObject(0).getString("description"));
		assertEquals(2, d.getJSONArray("defaultTables").length());
		assertEquals("Add Node", d.getString("undo"));
	}

	/** Names and states are checked. */
	@Test
	public void addNodeValidation() {
		ok("new_network", "{'name': 'N'}");
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'Has Fever', 'states': ['y', 'n']}");
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'A', 'states': ['only']}");
		fails(ActionException.DUPLICATE_NAME, "add_node", "{'name': 'A', 'states': ['y', 'y']}");
		ActionResult quoted = actions.run(session, "add_node",
				new JSONObject().put("name", "A").put("states", new JSONArray().put("say \"hi\"").put("n")));
		assertEquals(ActionException.INVALID_ARGUMENTS, quoted.getError().getCode());
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'A'}");
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'A', 'states': ['y', 'n'], 'colour': 'red'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		fails(ActionException.DUPLICATE_NAME, "add_node", "{'name': 'A', 'states': ['y', 'n']}");
		session.setMaxNodes(1);
		fails(ActionException.TOO_LARGE, "add_node", "{'name': 'B', 'states': ['y', 'n']}");
	}

	/** move_node changes only the position; undo and redo move it back and forth. */
	@Test
	public void moveNode() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n'], 'x': 100, 'y': 100}");
		ok("move_node", "{'name': 'A', 'x': 250.5, 'y': 40}");
		assertEquals(250.5, session.getNetwork().getNode("A").getPosition().getX(), EPS);
		assertEquals(40, session.getNetwork().getNode("A").getPosition().getY(), EPS);
		assertEquals("Move Node", ok("describe_network", null).getString("undo"));
		ok("undo", null);
		assertEquals(100, session.getNetwork().getNode("A").getPosition().getX(), EPS);
		ok("redo", null);
		assertEquals(250.5, session.getNetwork().getNode("A").getPosition().getX(), EPS);
	}

	/**
	 * describe_network gives each node's position (#1274), so an assistant adding nodes can
	 * place them clear of the existing cards; rounded to whole pixels.
	 */
	@Test
	public void describeGivesPositions() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n'], 'x': 120.4, 'y': 300.6}");
		JSONObject a = ok("describe_network", null).getJSONArray("nodes").getJSONObject(0);
		assertEquals(120, a.getLong("x"));
		assertEquals(301, a.getLong("y"));
	}

	/** A move to where the node already is records no step, and says so: undo would take back the wrong one. */
	@Test
	public void moveNodeToTheSameSpot() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n'], 'x': 100, 'y': 100}");
		ActionResult r = actions.run(session, "move_node", new JSONObject("{'name': 'A', 'x': 100, 'y': 100}"));
		assertTrue(r.isOk());
		assertFalse(r.isUndoable());
		assertEquals("Add Node", ok("describe_network", null).getString("undo"));
	}

	/** move_node needs both coordinates and an existing node. */
	@Test
	public void moveNodeValidation() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		fails(ActionException.INVALID_ARGUMENTS, "move_node", "{'name': 'A', 'x': 5}");
		fails(ActionException.UNKNOWN_NODE, "move_node", "{'name': 'Z', 'x': 5, 'y': 5}");
	}

	/** The inverse of add_node, add_edge, rename_node and move_node takes the action back exactly. */
	@Test
	public void inverses() {
		ok("new_network", "{'name': 'N'}");
		ActionResult a = actions.run(session, "add_node", new JSONObject("{'name': 'A', 'states': ['y', 'n'], 'x': 10, 'y': 20}"));
		actions.run(session, "add_node", new JSONObject("{'name': 'B', 'states': ['y', 'n']}"));
		ActionResult edge = actions.run(session, "add_edge", new JSONObject("{'from': 'A', 'to': 'B'}"));
		ActionResult move = actions.run(session, "move_node", new JSONObject("{'name': 'A', 'x': 99, 'y': 98}"));
		ActionResult rename = actions.run(session, "rename_node", new JSONObject("{'name': 'A', 'new_name': 'C', 'description': 'See'}"));
		for (ActionResult r : new ActionResult[] { rename, move, edge, a }) {
			JSONObject inverse = r.getInverse();
			assertNotNull(r.getAction(), inverse);
			ActionResult back = actions.run(session, inverse.getString("action"), inverse.getJSONObject("args"));
			assertTrue(back.toString(), back.isOk());
		}
		assertNull(session.getNetwork().getNode("A"));
		assertNull(session.getNetwork().getNode("C"));
		assertNotNull(session.getNetwork().getNode("B"));
		assertEquals(0, session.getNetwork().getEdges().size());
	}

	/** The inverse of add_edge puts the child's table values back (the default flag stays set, as documented). */
	@Test
	public void addEdgeInverseRestoresTheTable() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'P', 'states': ['a', 'b', 'c']}");
		ok("add_node", "{'name': 'C', 'states': ['y', 'n']}");
		ok("set_cpt", "{'node': 'C', 'probabilities': [[0.1, 0.9]]}");
		JSONArray before = ok("get_cpt", "{'node': 'C'}").getJSONArray("rows");
		ActionResult edge = actions.run(session, "add_edge", new JSONObject("{'from': 'P', 'to': 'C'}"));
		assertEquals(3, ok("get_cpt", "{'node': 'C'}").getJSONArray("rows").length());
		ActionResult back = actions.run(session, edge.getInverse().getString("action"), edge.getInverse().getJSONObject("args"));
		assertTrue(back.toString(), back.isOk());
		JSONArray after = ok("get_cpt", "{'node': 'C'}").getJSONArray("rows");
		assertEquals(before.length(), after.length());
		assertEquals(0.1, after.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.9, after.getJSONObject(0).getJSONArray("probabilities").getDouble(1), EPS);
		// documented: the table stays flagged as a default
		assertTrue(ok("describe_network", null).getJSONArray("defaultTables").toString().contains("\"C\""));
	}

	/** Moving, renaming and adding an arc put the old values back through the inverse. */
	@Test
	public void inverseRestoresValues() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n'], 'x': 10, 'y': 20, 'description': 'Old'}");
		ActionResult move = actions.run(session, "move_node", new JSONObject("{'name': 'A', 'x': 99, 'y': 98}"));
		actions.run(session, move.getInverse().getString("action"), move.getInverse().getJSONObject("args"));
		assertEquals(10, session.getNetwork().getNode("A").getPosition().getX(), EPS);
		assertEquals(20, session.getNetwork().getNode("A").getPosition().getY(), EPS);
		ActionResult rename = actions.run(session, "rename_node", new JSONObject("{'name': 'A', 'new_name': 'C', 'description': 'New'}"));
		actions.run(session, rename.getInverse().getString("action"), rename.getInverse().getJSONObject("args"));
		assertEquals("Old", session.getNetwork().getNode("A").getDescription());
		assertNull(session.getNetwork().getNode("C"));
	}

	/** Actions that cannot be undone by another action alone have no inverse. */
	@Test
	public void noInverseWhenNotExact() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ok("set_evidence", "{'evidence': {'A': 'y'}}");
		// evidence is not undoable by another action alone (remove_node has an inverse since #1209)
		ActionResult r = actions.run(session, "clear_evidence", null);
		assertNull(r.getInverse());
		assertFalse(r.toJSON().has("inverse"));
	}

	/** Undo and redo of add_node remove and restore the node. */
	@Test
	public void undoAddNode() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ok("undo", null);
		assertNull(session.getNetwork().getNode("A"));
		fails(ActionException.NOTHING_TO_UNDO, "undo", null);
		ok("redo", null);
		assertNotNull(session.getNetwork().getNode("A"));
		fails(ActionException.NOTHING_TO_UNDO, "redo", null);
	}

	/** remove_node takes its arcs with it; undo restores the child's table exactly. */
	@Test
	public void removeNodeAndUndo() {
		buildDiseaseTest();
		ok("remove_node", "{'name': 'Disease'}");
		assertEquals(1, session.getNetwork().getNodeCount());
		assertEquals(0, session.getNetwork().getEdges().size());
		JSONObject test = ok("get_cpt", "{'node': 'Test'}");
		assertEquals(0, test.getJSONArray("parents").length());
		ok("undo", null);
		JSONObject restored = ok("get_cpt", "{'node': 'Test'}");
		assertEquals("Disease", restored.getJSONArray("parents").getString(0));
		assertEquals(0.9, firstValue(restored, 0), EPS);
		assertEquals(0.05, firstValue(restored, 1), EPS);
	}

	/** rename_node keeps arcs, tables and evidence; a default description follows the name. */
	@Test
	public void renameNode() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		ok("rename_node", "{'name': 'Test', 'new_name': 'Lab_Test'}");
		assertEquals("Lab_Test", session.getNetwork().getNode("Lab_Test").getDescription());
		assertTrue(session.getEvidence().containsKey("Lab_Test"));
		assertEquals(0.009 / 0.0585, posterior(ok("query", null), "Disease")[0], 1e-5);
		fails(ActionException.DUPLICATE_NAME, "rename_node", "{'name': 'Lab_Test', 'new_name': 'Disease'}");
		fails(ActionException.INVALID_ARGUMENTS, "rename_node", "{'name': 'Lab_Test', 'new_name': '1st'}");
		ok("undo", null);
		assertNotNull(session.getNetwork().getNode("Test"));
	}

	/** Renaming states keeps the tables; adding one resizes and flags them. */
	@Test
	public void setStates() {
		buildDiseaseTest();
		JSONObject r = ok("set_states", "{'name': 'Disease', 'states': ['present', 'absent']}");
		assertEquals(0, r.getJSONArray("tablesToReview").length());
		assertEquals(0.01, firstValue(ok("get_cpt", "{'node': 'Disease'}"), 0), EPS);
		JSONObject grow = ok("set_states", "{'name': 'Disease', 'states': ['present', 'absent', 'unknown']}");
		assertEquals(2, grow.getJSONArray("tablesToReview").length());
		JSONObject child = ok("get_cpt", "{'node': 'Test'}");
		assertEquals(3, child.getJSONArray("rows").length());
		// every row is a distribution again, so the network still compiles
		ok("compile", null);
		assertTrue(session.hasDefaultTable(session.getNetwork().getNode("Test")));
		// undo gives back the two-state tables exactly
		ok("undo", null);
		JSONObject back = ok("get_cpt", "{'node': 'Test'}");
		assertEquals(2, back.getJSONArray("rows").length());
		assertEquals(0.9, firstValue(back, 0), EPS);
		// shrinking drops evidence on a state that is gone
		ok("set_evidence", "{'evidence': {'Disease': 'absent'}}");
		ok("set_states", "{'name': 'Disease', 'states': ['present', 'gone']}");
		assertTrue(session.getEvidence().isEmpty());
		fails(ActionException.INVALID_ARGUMENTS, "set_states", "{'name': 'Disease', 'states': ['one']}");
	}

	/** add_edge refuses self-loops, duplicates and cycles, and grows the child's table. */
	@Test
	public void addEdge() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		ok("add_node", "{'name': 'B', 'states': ['b1', 'b2', 'b3']}");
		ok("add_node", "{'name': 'C', 'states': ['c1', 'c2']}");
		JSONObject ab = ok("add_edge", "{'from': 'A', 'to': 'B'}");
		assertEquals(2, ab.getInt("rows"));
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		fails(ActionException.ARC_EXISTS, "add_edge", "{'from': 'A', 'to': 'B'}");
		fails(ActionException.WOULD_CREATE_CYCLE, "add_edge", "{'from': 'C', 'to': 'A'}");
		fails(ActionException.WOULD_CREATE_CYCLE, "add_edge", "{'from': 'A', 'to': 'A'}");
		fails(ActionException.UNKNOWN_NODE, "add_edge", "{'from': 'A', 'to': 'Z'}");
		JSONObject ac = ok("add_edge", "{'from': 'A', 'to': 'C'}");
		assertEquals(2 * 3, ac.getInt("rows"));
		assertEquals(2, session.getNetwork().getNode("C").getParents().size());
	}

	/** remove_edge and its undo, which restores the exact table. */
	@Test
	public void removeEdgeAndUndo() {
		buildDiseaseTest();
		ActionException wrongWay = fails(ActionException.UNKNOWN_ARC, "remove_edge", "{'from': 'Test', 'to': 'Disease'}");
		assertTrue(wrongWay.getHint(), wrongWay.getHint().contains("other way"));
		ok("remove_edge", "{'from': 'Disease', 'to': 'Test'}");
		JSONObject cpt = ok("get_cpt", "{'node': 'Test'}");
		assertEquals(1, cpt.getJSONArray("rows").length());
		double sum = 0;
		JSONArray row = cpt.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities");
		for (int i = 0; i < row.length(); i++) {
			sum += row.getDouble(i);
		}
		assertEquals(1, sum, 1e-5);
		ok("compile", null);
		ok("undo", null);
		assertEquals(0.9, firstValue(ok("get_cpt", "{'node': 'Test'}"), 0), EPS);
		assertEquals(0.009 / 0.0585, posterior(ok("query", "{'evidence': {'Test': 'positive'}}"), "Disease")[0], 1e-5);
	}

	/** Undo of add_edge gives back the child's table from before the arc. */
	@Test
	public void undoAddEdgeRestoresTable() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		ok("add_node", "{'name': 'B', 'states': ['b1', 'b2']}");
		ok("set_cpt", "{'node': 'B', 'probabilities': [0.3, 0.7]}");
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("set_cpt", "{'node': 'B', 'probabilities': [[0.1, 0.9], [0.8, 0.2]]}");
		ok("undo", null); // the table
		ok("undo", null); // the arc
		JSONObject b = ok("get_cpt", "{'node': 'B'}");
		assertEquals(1, b.getJSONArray("rows").length());
		assertEquals(0.3, firstValue(b, 0), EPS);
	}

	/** The first probability of a row of a get_cpt result. */
	private static double firstValue(JSONObject cpt, int row) {
		return cpt.getJSONArray("rows").getJSONObject(row).getJSONArray("probabilities").getDouble(0);
	}
}
