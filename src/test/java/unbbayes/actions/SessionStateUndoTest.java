package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.json.JSONObject;
import org.junit.Test;

/**
 * Undo, redo and failed calls give back the state the session keeps beside the network: the
 * "default table" flags and the evidence (issue #810). Each of the first four tests is one of
 * the repro cases of the issue, and failed on {@code main} before the fix.
 */
public class SessionStateUndoTest extends ActionTestSupport {

	/** A network with one node A (yes, no) whose table is still the default. */
	private void nodeA() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['yes', 'no']}");
	}

	/** As {@link #nodeA()}, with A's table set and the evidence A = yes. */
	private void nodeAWithEvidence() {
		nodeA();
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		ok("set_evidence", "{'evidence': {'A': 'yes'}}");
	}

	private boolean defaultTable(String node) {
		return ok("get_cpt", "{'node': '" + node + "'}").getBoolean("defaultTable");
	}

	/** The evidence as "node=state" pairs, for readable failures. */
	private String evidence() {
		StringBuilder ret = new StringBuilder();
		for (java.util.Map.Entry<String, Finding> entry : session.getEvidence().entrySet()) {
			ret.append(entry.getKey()).append('=').append(entry.getValue().getState()).append(';');
		}
		return ret.toString();
	}

	/** Case 1: a failed batch puts the table back, and with it the default flag. */
	@Test
	public void failedBatchKeepsDefaultFlag() {
		nodeA();
		fails(ActionException.UNKNOWN_NODE, "batch", "{'actions': ["
				+ "{'action': 'set_cpt', 'args': {'node': 'A', 'probabilities': [0.3, 0.7]}},"
				+ "{'action': 'add_edge', 'args': {'from': 'A', 'to': 'Nope'}}]}");
		JSONObject cpt = ok("get_cpt", "{'node': 'A'}");
		assertEquals(0.5, cpt.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-9);
		assertTrue(cpt.toString(), cpt.getBoolean("defaultTable"));
		assertEquals(Collections.singletonList("A"), session.nodesWithDefaultTables());
	}

	/** Case 2: remove_node, then undo, brings the node back with its table still a default. */
	@Test
	public void removeThenUndoKeepsDefaultFlag() {
		nodeA();
		ok("remove_node", "{'name': 'A'}");
		ok("undo", null);
		assertTrue(defaultTable("A"));
		ok("redo", null);
		ok("undo", null);
		assertTrue(defaultTable("A"));
	}

	/** Case 3: rename_node, then undo, keeps the evidence on the node, under its old name. */
	@Test
	public void renameThenUndoKeepsEvidence() {
		nodeAWithEvidence();
		ok("rename_node", "{'name': 'A', 'new_name': 'B'}");
		assertEquals("B=yes;", evidence());
		ActionResult undone = actions.run(session, "undo", null);
		assertTrue(undone.toString(), undone.isOk());
		assertFalse(undone.getSummary(), undone.getSummary().contains("gone"));
		assertEquals("A=yes;", evidence());
		ok("redo", null);
		assertEquals("B=yes;", evidence());
	}

	/** Case 4: remove_node, then undo, puts back the evidence the removal dropped. */
	@Test
	public void removeThenUndoKeepsEvidence() {
		nodeAWithEvidence();
		ok("remove_node", "{'name': 'A'}");
		assertEquals("", evidence());
		ok("undo", null);
		assertEquals("A=yes;", evidence());
		ok("redo", null);
		assertEquals("", evidence());
		ok("undo", null);
		assertEquals("A=yes;", evidence());
	}

	/** Undo of add_edge takes back the default flag add_edge put on the child. */
	@Test
	public void addEdgeThenUndoGivesBackFlag() {
		nodeA();
		ok("add_node", "{'name': 'B', 'states': ['yes', 'no']}");
		ok("set_cpt", "{'node': 'B', 'probabilities': [0.4, 0.6]}");
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		assertTrue(defaultTable("B"));
		ok("undo", null);
		assertFalse(defaultTable("B"));
		ok("redo", null);
		assertTrue(defaultTable("B"));
	}

	/**
	 * A group the assistant opens and then cancels takes back the flags of the calls in it, as a
	 * failed batch does.
	 */
	@Test
	public void cancelGroupGivesBackFlags() {
		nodeA();
		session.beginGroup("Proposal");
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		assertFalse(defaultTable("A"));
		session.cancelGroup();
		assertTrue(defaultTable("A"));
	}

	/** Evidence set after an edit is not touched by undoing the edit. */
	@Test
	public void undoKeepsLaterEvidence() {
		nodeA();
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		ok("add_node", "{'name': 'C', 'states': ['on', 'off']}");
		ok("set_evidence", "{'evidence': {'A': 'no'}}");
		ok("undo", null); // takes back add_node C
		assertEquals("A=no;", evidence());
	}

	/**
	 * Undo of a batch in which a flag changed several times gives back the flag as it was before
	 * the batch, not as it was half-way (found by the invariant tests, #861): set_states flags A,
	 * set_cpt clears it, and set_cpt's own undo would put back the half-way flag.
	 */
	@Test
	public void undoOfBatchGivesBackFlagsFromBeforeIt() {
		nodeA();
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		ok("batch", "{'actions': ["
				+ "{'action': 'set_states', 'args': {'name': 'A', 'states': ['lo', 'mid', 'hi']}},"
				+ "{'action': 'set_states', 'args': {'name': 'A', 'states': ['yes', 'no']}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'A', 'probabilities': [0.35, 0.65]}}]}");
		assertFalse(defaultTable("A"));
		ok("undo", null);
		assertFalse(defaultTable("A"));
		ok("redo", null);
		assertFalse(defaultTable("A"));
	}

	/**
	 * set_cpt with the values the default table already has records a step that only clears the
	 * flag, so undoing it, or a batch around it, flags the table again (found by the invariant
	 * tests, #861).
	 */
	@Test
	public void settingTheDefaultValuesIsAnUndoableStep() {
		nodeA();
		JSONObject result = actions.run(session, "set_cpt", json("{'node': 'A', 'probabilities': [0.5, 0.5]}"))
				.toJSON();
		assertTrue(result.toString(), result.getBoolean("undoable"));
		assertFalse(defaultTable("A"));
		ok("undo", null);
		assertTrue(defaultTable("A"));
		ok("redo", null);
		assertFalse(defaultTable("A"));
		ok("undo", null);
		ok("batch", "{'actions': [{'action': 'set_cpt', 'args': {'node': 'A', 'probabilities': [0.5, 0.5]}},"
				+ "{'action': 'move_node', 'args': {'name': 'A', 'x': 300, 'y': 300}}]}");
		ok("undo", null);
		assertTrue(defaultTable("A"));
	}
}
