package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import org.json.JSONObject;
import org.junit.Test;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The inverses of {@code remove_edge}, {@code set_cpt}, {@code set_states} and
 * {@code remove_node} (issue #1209): for each action, apply it, run the inverse it returned, and
 * the network is equal to the one before, in structure, states, descriptions, positions and
 * tables. Tables are compared by what each row says about the parents' states, not by row
 * position, since an arc added again is its node's last parent.
 */
public class ActionInverseTest extends ActionTestSupport {

	/**
	 * A small network with a chain, a node with two parents and a decision with a utility:
	 * A -> B, A -> C, B -> C, D (decision) -> C, and C -> U (utility). Every table is set to
	 * numbers that make a mistake visible.
	 */
	private void build() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2'], 'x': 10, 'y': 20, 'description': 'The A'}");
		ok("add_node", "{'name': 'B', 'states': ['b1', 'b2', 'b3'], 'x': 110, 'y': 20}");
		ok("add_node", "{'name': 'C', 'states': ['c1', 'c2'], 'x': 60, 'y': 120}");
		ok("add_node", "{'name': 'D', 'type': 'decision', 'states': ['go', 'stop'], 'x': 160, 'y': 120}");
		ok("add_node", "{'name': 'U', 'type': 'utility', 'x': 60, 'y': 220}");
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("add_edge", "{'from': 'A', 'to': 'C'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		ok("add_edge", "{'from': 'D', 'to': 'C'}");
		ok("add_edge", "{'from': 'C', 'to': 'U'}");
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		StringBuilder b = new StringBuilder("{'node': 'B', 'rows': [");
		b.append("{'given': {'A': 'a1'}, 'probabilities': [0.1, 0.2, 0.7]},");
		b.append("{'given': {'A': 'a2'}, 'probabilities': [0.5, 0.25, 0.25]}]}");
		ok("set_cpt", b.toString());
		StringBuilder c = new StringBuilder("{'node': 'C', 'rows': [");
		double v = 0.05;
		for (String a : new String[] { "a1", "a2" }) {
			for (String bs : new String[] { "b1", "b2", "b3" }) {
				for (String d : new String[] { "go", "stop" }) {
					c.append("{'given': {'A': '" + a + "', 'B': '" + bs + "', 'D': '" + d + "'}, 'probabilities': ["
							+ v + ", " + (1 - v) + "]},");
					v += 0.07;
				}
			}
		}
		c.setLength(c.length() - 1);
		ok("set_cpt", c.append("]}").toString());
		ok("set_cpt", "{'node': 'U', 'rows': [{'given': {'C': 'c1'}, 'probabilities': [5.5]},"
				+ "{'given': {'C': 'c2'}, 'probabilities': [-2]}]}");
	}

	/** Everything the inverse must bring back, as text: nodes sorted by name, tables by parent state. */
	private String snapshot() throws ActionException {
		ProbabilisticNetwork net = session.getNetwork();
		TreeMap<String, String> nodes = new TreeMap<String, String>();
		for (Node node : net.getNodes()) {
			StringBuilder s = new StringBuilder();
			s.append(node.getClass().getSimpleName()).append(" states=").append(NetworkSession.states(node));
			s.append(" description=").append(node.getDescription());
			s.append(" at=").append(node.getPosition().getX()).append(',').append(node.getPosition().getY());
			s.append(" parents=").append(new TreeSet<String>(NetworkSession.names(node.getParents())));
			s.append(" children=").append(new TreeSet<String>(NetworkSession.names(node.getChildren())));
			if (StructureActions.hasTable(node)) {
				CptLayout layout = new CptLayout(node);
				List<String> rows = new ArrayList<String>();
				for (int r = 0; r < layout.getRowCount(); r++) {
					StringBuilder row = new StringBuilder(new TreeMap<String, Object>(layout.configuration(r).toMap()).toString());
					for (int st = 0; st < layout.getStateCount(); st++) {
						row.append(' ').append(layout.get(r, st));
					}
					rows.add(row.toString());
				}
				Collections.sort(rows);
				s.append(" table=").append(rows);
			}
			nodes.put(node.getName(), s.toString());
		}
		return nodes.toString();
	}

	/** Runs the inverse a result carries; fails the test if it has none or it fails. */
	private void undoWith(ActionResult result) {
		JSONObject inverse = result.getInverse();
		assertNotNull(result.getAction() + " has no inverse: " + result, inverse);
		assertTrue(result.toJSON().has("inverse"));
		ActionResult back = actions.run(session, inverse.getString("action"), inverse.getJSONObject("args"));
		assertTrue(result.getAction() + " inverse failed: " + back, back.isOk());
	}

	/** Runs an action, then its inverse, and checks the network is as before. */
	private ActionResult roundTrip(String action, String args) throws ActionException {
		String before = snapshot();
		ActionResult result = actions.run(session, action, json(args));
		assertTrue(action + " failed: " + result, result.isOk());
		assertTrue("the action changed nothing: " + args, !before.equals(snapshot()));
		undoWith(result);
		assertEquals(action + " then its inverse", before, snapshot());
		return result;
	}

	/** remove_edge, then its inverse: the arc and the child's table come back (two parents, so rows matter). */
	@Test
	public void removeEdge() throws ActionException {
		build();
		roundTrip("remove_edge", "{'from': 'B', 'to': 'C'}");
		roundTrip("remove_edge", "{'from': 'A', 'to': 'C'}"); // the first parent: the table's row order changes
		roundTrip("remove_edge", "{'from': 'A', 'to': 'B'}");
	}

	/** An arc into a decision (informational) has no table to write back. */
	@Test
	public void removeInformationalEdge() throws ActionException {
		build();
		ok("add_node", "{'name': 'E', 'type': 'decision', 'states': ['x', 'y']}");
		ok("add_edge", "{'from': 'A', 'to': 'E'}");
		roundTrip("remove_edge", "{'from': 'A', 'to': 'E'}");
	}

	/** set_cpt, then its inverse: the old table, for a root, a node with parents and a utility. */
	@Test
	public void setCpt() throws ActionException {
		build();
		roundTrip("set_cpt", "{'node': 'A', 'probabilities': [0.6, 0.4]}");
		roundTrip("set_cpt", "{'node': 'B', 'rows': [{'given': {'A': 'a1'}, 'probabilities': [0.9, 0.05, 0.05]},"
				+ "{'given': {'A': 'a2'}, 'probabilities': [0.2, 0.3, 0.5]}]}");
		roundTrip("set_cpt", "{'node': 'U', 'probabilities': [1, 2]}");
		// a partial set changes one row; the inverse writes the whole table back
		roundTrip("set_cpt", "{'node': 'B', 'partial': true, 'rows': [{'given': {'A': 'a2'}, 'probabilities': [0.8, 0.1, 0.1]}]}");
	}

	/** The inverse of set_cpt is a plain set_cpt on the same node. */
	@Test
	public void setCptInverseIsSetCpt() throws ActionException {
		build();
		ActionResult r = actions.run(session, "set_cpt", json("{'node': 'A', 'probabilities': [0.6, 0.4]}"));
		assertEquals("set_cpt", r.getInverse().getString("action"));
		assertEquals("A", r.getInverse().getJSONObject("args").getString("node"));
		assertEquals(0.3, r.getInverse().getJSONObject("args").getJSONArray("probabilities").getDouble(0), 0);
	}

	/** set_states that only renames: the names and the tables come back. */
	@Test
	public void setStatesRename() throws ActionException {
		build();
		roundTrip("set_states", "{'name': 'B', 'states': ['x', 'y', 'z']}");
	}

	/** set_states that adds or removes states resizes the node's table and its children's: all come back. */
	@Test
	public void setStatesResize() throws ActionException {
		build();
		roundTrip("set_states", "{'name': 'B', 'states': ['b1', 'b2']}");
		roundTrip("set_states", "{'name': 'B', 'states': ['b1', 'b2', 'b3', 'b4']}");
		roundTrip("set_states", "{'name': 'A', 'states': ['a1', 'a2', 'a3']}");
		roundTrip("set_states", "{'name': 'C', 'states': ['c1', 'c2', 'c3']}");
		// a decision's options size the tables of the nodes that depend on it
		roundTrip("set_states", "{'name': 'D', 'states': ['go', 'stop', 'wait']}");
	}

	/** remove_node, then its inverse: the node, both kinds of arcs and the children's tables come back. */
	@Test
	public void removeNode() throws ActionException {
		build();
		roundTrip("remove_node", "{'name': 'B'}"); // a parent and a child, with a table
		roundTrip("remove_node", "{'name': 'A'}"); // a root with two children
		roundTrip("remove_node", "{'name': 'C'}"); // two parents... and a utility child
		roundTrip("remove_node", "{'name': 'D'}"); // a decision
		roundTrip("remove_node", "{'name': 'U'}"); // a utility
	}

	/** The inverse of remove_node, run as a batch, restores the network. */
	@Test
	public void inverseRunsAsABatch() throws ActionException {
		build();
		String before = snapshot();
		ActionResult removed = actions.run(session, "remove_node", json("{'name': 'B'}"));
		ActionResult back = actions.run(session, "batch", removed.getInverse().getJSONObject("args"));
		assertTrue(back.toString(), back.isOk());
		assertEquals(before, snapshot());
	}

	/** The inverse is one undo step: a single undo takes the restoration back. */
	@Test
	public void inverseIsOneUndoStep() throws ActionException {
		build();
		String start = snapshot();
		ActionResult removed = actions.run(session, "remove_node", json("{'name': 'B'}"));
		String removedState = snapshot();
		undoWith(removed);
		ok("undo", null);
		assertEquals("undo takes back the restoration, not more", removedState, snapshot());
		ok("undo", null);
		assertEquals(start, snapshot());
	}

	/** The wire form carries the inverse of the four actions. */
	@Test
	public void wireForm() throws ActionException {
		build();
		assertTrue(actions.run(session, "remove_edge", json("{'from': 'B', 'to': 'C'}")).toJSON().has("inverse"));
		assertTrue(actions.run(session, "set_states", json("{'name': 'B', 'states': ['p', 'q']}")).toJSON().has("inverse"));
		assertTrue(actions.run(session, "remove_node", json("{'name': 'A'}")).toJSON().has("inverse"));
	}

	/** A batch whose inner actions all have inverses gets one: applying it restores the network (#1210). */
	@Test
	public void batchInverse() throws ActionException {
		build();
		// a mix: a new node and arc, a table, a rename, and removing a node (whose inverse is itself a batch)
		ActionResult r = roundTrip("batch", "{'name': 'Edit', 'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'E', 'states': ['e1', 'e2']}},"
				+ "{'action': 'add_edge', 'args': {'from': 'E', 'to': 'B'}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'A', 'probabilities': [0.9, 0.1]}},"
				+ "{'action': 'set_states', 'args': {'name': 'B', 'states': ['b1', 'b2']}},"
				+ "{'action': 'remove_node', 'args': {'name': 'C'}},"
				+ "{'action': 'rename_node', 'args': {'name': 'A', 'new_name': 'A2'}}]}");
		assertEquals("batch", r.getInverse().getString("action"));
		// the inner inverses are in reverse order and none is a batch (a batch cannot nest)
		org.json.JSONArray calls = r.getInverse().getJSONObject("args").getJSONArray("actions");
		assertEquals("rename_node", calls.getJSONObject(0).getString("action"));
		for (int i = 0; i < calls.length(); i++) {
			assertTrue(!"batch".equals(calls.getJSONObject(i).getString("action")));
		}
	}

	/** The inverse of a batch is one undo step. */
	@Test
	public void batchInverseIsOneUndoStep() throws ActionException {
		build();
		String start = snapshot();
		ActionResult r = actions.run(session, "batch", json("{'actions': ["
				+ "{'action': 'remove_edge', 'args': {'from': 'A', 'to': 'B'}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'B', 'probabilities': [[0.2, 0.3, 0.5]]}}]}"));
		assertTrue(r.toString(), r.isOk());
		String changed = snapshot();
		undoWith(r);
		assertEquals(start, snapshot());
		ok("undo", null);
		assertEquals(changed, snapshot());
	}

	/** A batch with an inner action that has no inverse has none either. */
	@Test
	public void batchWithoutInverse() throws ActionException {
		build();
		ActionResult r = actions.run(session, "batch", json("{'actions': ["
				+ "{'action': 'set_cpt', 'args': {'node': 'A', 'probabilities': [0.6, 0.4]}},"
				+ "{'action': 'set_evidence', 'args': {'evidence': {'A': 'a1'}}}]}"));
		assertTrue(r.toString(), r.isOk());
		assertNull(r.getInverse());
		assertTrue(!r.toJSON().has("inverse"));
	}
}
