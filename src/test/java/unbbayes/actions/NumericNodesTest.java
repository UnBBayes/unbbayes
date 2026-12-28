package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * The actions on a network with numbers (#2803, part 3b): calculated tables follow every change in the same undo step, and
 * nobody edits them by hand. {@link SetDistributionTest} has the action that makes a number.
 */
public class NumericNodesTest extends ActionTestSupport {

	private static final List<String> YES_NO = Arrays.asList("yes", "no");

	/** Hot (yes, no) is above Temp, a number; Alarm says whether Temp is above 5. Extra is on its own. */
	@Before
	public void build() {
		ok("new_network", "{'name': 'Numbers'}");
		ok("add_node", "{'name': 'Hot', 'states': ['yes', 'no']}");
		ok("set_cpt", "{'node': 'Hot', 'probabilities': [0.5, 0.5]}");
		ok("add_node", "{'name': 'Temp', 'states': ['a', 'b']}");
		ok("add_node", "{'name': 'Alarm', 'states': ['on', 'off']}");
		ok("add_node", "{'name': 'Extra', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Hot', 'to': 'Temp'}");
		ok("add_edge", "{'from': 'Temp', 'to': 'Alarm'}");
		node("Temp").setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(
				"case { Hot = yes -> normal(10, 1); else -> normal(0, 1) }", NumericType.REAL,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.singletonMap("Hot", YES_NO))),
				Collections.<Double>emptyList(), 4));
		node("Alarm").setNumericPart(NumericPart.discrete(NumericParser.discrete("case { Temp > 5 -> on; else -> off }",
				Arrays.asList("on", "off"), ParentTypes.of(Collections.singletonMap("Temp", NumericType.REAL),
						Collections.<String, List<String>>emptyMap()))));
		NumericTables.compute(session.getNetwork());
		session.getUndoManager().discardAllEdits();
	}

	private ProbabilisticNode node(String name) {
		return (ProbabilisticNode) session.getNetwork().getNode(name);
	}

	private String text(String name) {
		return node(name).getNumericPart().getDistribution().toString();
	}

	private float[] table(String name) {
		return Arrays.copyOf(node(name).getProbabilityFunction().getValues(), node(name).getProbabilityFunction().tableSize());
	}

	/** every node's name, states, distribution and table, and the evidence and the flags */
	private String all() {
		// sorted: undoing remove_node puts the node at the end of the list
		Map<String, String> all = new TreeMap<String, String>();
		for (Node node : session.getNetwork().getNodes()) {
			NumericPart part = ((ProbabilisticNode) node).getNumericPart();
			all.put(node.getName(), NetworkSession.states(node) + " " + NetworkSession.names(node.getParents()) + " "
					+ Arrays.toString(table(node.getName())) + (part == null ? "" : part.getDistribution() + " " + part.getEdges()));
		}
		return all + " " + session.getEvidence().keySet() + " " + new TreeSet<String>(session.nodesWithDefaultTables());
	}

	/** Runs an action, and checks that one undo and one redo give exactly the network before and after it. */
	private JSONObject step(String action, String args) {
		String before = all();
		JSONObject data = ok(action, args);
		String after = all();
		assertFalse(action + " changed nothing", before.equals(after));
		ok("undo", null);
		assertEquals(before, all());
		ok("redo", null);
		assertEquals(after, all());
		return data;
	}

	/** Runs an action that must fail, and checks that nothing changed, not even what undo does next. */
	private ActionException refused(String code, String action, String args) {
		String before = all();
		boolean undo = session.getUndoManager().canUndo();
		ActionException error = fails(code, action, args);
		assertEquals(before, all());
		assertEquals(undo, session.getUndoManager().canUndo());
		return error;
	}

	/** The bins follow a table further up, and evidence on a bin that is gone is removed with a note. */
	@Test
	public void aTableFurtherUp() {
		String bin = node("Temp").getStateAt(0);
		ok("set_evidence", "{'evidence': {'Temp': '" + bin + "'}}");
		JSONObject data = step("set_cpt", "{'node': 'Hot', 'probabilities': [0.9, 0.1]}");
		assertFalse(bin.equals(node("Temp").getStateAt(0)));
		assertTrue(data.toString(), data.getJSONArray("notes").getString(0).startsWith("Removed the evidence on Temp"));
		assertEquals(0.9, posterior(ok("query", "{'targets': ['Alarm']}"), "Alarm")[0], 1e-5);
	}

	/** Evidence with one weight per bin means the bins it was entered for: it goes when they move, also by undo and redo. */
	@Test
	public void weightsBelongToTheirBins() {
		String weights = "'weights': [0, 1, 0, 0]}";
		for (String finding : new String[] { "{'likelihood': [0, 1, 0, 0]}", "{'soft': [0.1, 0.7, 0.1, 0.1]}",
				"{'conditional': [{'given': {'Hot': 'yes'}, " + weights + ", {'given': {'Hot': 'no'}, " + weights + "]}" }) {
			String evidence = "{'evidence': {'Temp': " + finding + "}}";
			ok("set_evidence", evidence);
			ok("rename_node", "{'name': 'Hot', 'new_name': 'Summer'}");
			ok("rename_node", "{'name': 'Summer', 'new_name': 'Hot'}");
			assertEquals("the bins are the same", 1, session.getEvidence().size());
			JSONObject data = step("set_cpt", "{'node': 'Hot', 'probabilities': [0.9, 0.1]}");
			assertTrue(finding, session.getEvidence().isEmpty());
			assertTrue(data.toString(), data.getJSONArray("notes").getString(0).contains("(it was entered for other bins of Temp)"));

			ok("set_evidence", evidence); // for the new bins
			ok("undo", null);
			assertTrue(finding + " after undo", session.getEvidence().isEmpty());
		}
	}

	@Test
	public void arcs() {
		JSONObject data = step("add_edge", "{'from': 'Extra', 'to': 'Temp'}");
		assertEquals(4, data.getInt("rows"));
		assertFalse("nobody has to set it", session.nodesWithDefaultTables().contains("Temp"));
		step("remove_edge", "{'from': 'Extra', 'to': 'Temp'}");
		ActionException used = refused(ActionException.UNSUPPORTED_NODE, "remove_edge", "{'from': 'Hot', 'to': 'Temp'}");
		assertTrue(used.getMessage(), used.getMessage().startsWith("the distribution of Temp uses Hot"));
		step("add_edge", "{'from': 'Temp', 'to': 'Extra'}");
		assertTrue("this table is written by hand", session.nodesWithDefaultTables().contains("Extra"));
		step("set_cpt", "{'node': 'Hot', 'probabilities': [0.9, 0.1]}");
	}

	@Test
	public void nodes() {
		refused(ActionException.UNSUPPORTED_NODE, "remove_node", "{'name': 'Hot'}");
		refused(ActionException.UNSUPPORTED_NODE, "remove_node", "{'name': 'Temp'}");
		step("add_node", "{'name': 'Another', 'states': ['1', '2']}");
		step("remove_node", "{'name': 'Alarm'}");
		step("remove_node", "{'name': 'Temp'}");
		step("remove_node", "{'name': 'Hot'}");
	}

	/** A parent's new name goes into the text; its evidence goes with it. */
	@Test
	public void names() {
		ok("set_evidence", "{'evidence': {'Temp': '" + node("Temp").getStateAt(0) + "'}}");
		float[] cells = table("Alarm");
		step("rename_node", "{'name': 'Temp', 'new_name': 'Temperature'}");
		assertEquals("case { Temperature > 5 -> on; else -> off }", text("Alarm"));
		assertArrayEquals(cells, table("Alarm"), 0);
		assertEquals(Collections.singleton("Temperature"), session.getEvidence().keySet());
		step("rename_node", "{'name': 'Hot', 'new_name': 'Summer'}");
		assertTrue(text("Temperature"), text("Temperature").startsWith("case { Summer = yes ->"));
	}

	/** New names of a parent's states and of the node's own; both may swap. A state that is used can't go. */
	@Test
	public void states() {
		float[] cells = table("Temp");
		step("set_states", "{'name': 'Hot', 'states': ['no', 'yes']}");
		assertTrue(text("Temp"), text("Temp").startsWith("case { Hot = no ->"));
		assertArrayEquals(cells, table("Temp"), 0);
		step("set_states", "{'name': 'Hot', 'states': ['no', 'yes', 'maybe']}");
		assertEquals(3 * 4, table("Temp").length);
		assertFalse(session.nodesWithDefaultTables().contains("Temp"));
		step("set_states", "{'name': 'Alarm', 'states': ['ringing', 'off']}");
		assertEquals("case { Temp > 5 -> ringing; else -> off }", text("Alarm"));
		refused(ActionException.UNSUPPORTED_NODE, "set_states", "{'name': 'Temp', 'states': ['low', 'high']}");

		ok("add_node", "{'name': 'Three', 'states': ['a', 'b', 'c']}");
		ok("add_edge", "{'from': 'Three', 'to': 'Temp'}");
		node("Temp").setNumericPart(node("Temp").getNumericPart().withDistribution(NumericParser.numeric(
				"case { Three = c -> normal(5, 1); else -> normal(0, 1) }", NumericType.REAL, ParentTypes.of(
						Collections.<String, NumericType>emptyMap(), Collections.singletonMap("Three", Arrays.asList("a", "b", "c"))))));
		NumericTables.compute(session.getNetwork());
		ActionException gone = refused(ActionException.INVALID_TABLE, "set_states", "{'name': 'Three', 'states': ['a', 'b']}");
		assertEquals("Temp: Three has no state c.", gone.getMessage());
	}

	@Test
	public void calculatedTablesAreNotWritten() {
		for (String action : new String[] { "set_cpt", "suggest_cpt" }) {
			ActionException error = refused(ActionException.UNSUPPORTED_NODE, action,
					"{'node': 'Alarm', 'probabilities': [[1, 0], [1, 0], [1, 0], [1, 0]]}");
			assertTrue(error.getMessage(), error.getMessage().contains("calculated from its distribution, case { Temp > 5"));
		}
		refused(ActionException.UNSUPPORTED_NODE, "set_cpt_noisy_or",
				"{'node': 'Alarm', 'state': 'on', 'leak': 0.1, 'causes': [{'parent': 'Temp', 'state': '" + node("Temp").getStateAt(0)
						+ "', 'probability': 0.5}]}");
		assertNotNull(ok("get_cpt", "{'node': 'Alarm'}"));
	}

	/** Under a number, a decision and a utility node are refused, and the arc is gone again. */
	@Test
	public void decisionsAndUtilities() {
		ok("add_node", "{'name': 'Act', 'type': 'decision', 'states': ['go', 'stay']}");
		ok("add_node", "{'name': 'Cost', 'type': 'utility'}");
		int arcs = session.getNetwork().getEdges().size();
		assertTrue(fails(ActionException.INVALID_TABLE, "add_edge", "{'from': 'Temp', 'to': 'Act'}").getMessage()
				.startsWith("Act: a decision can't use the number Temp yet"));
		assertTrue(fails(ActionException.INVALID_TABLE, "add_edge", "{'from': 'Temp', 'to': 'Cost'}").getMessage()
				.startsWith("Cost: a utility node can't use the number Temp yet"));
		assertEquals(arcs, session.getNetwork().getEdges().size());
		ok("add_edge", "{'from': 'Act', 'to': 'Temp'}");
	}

	/** A batch is one step, and a refusal in it takes back what came before. */
	@Test
	public void batches() {
		step("batch", "{'actions': [{'action': 'set_cpt', 'args': {'node': 'Hot', 'probabilities': [0.9, 0.1]}},"
				+ " {'action': 'rename_node', 'args': {'name': 'Hot', 'new_name': 'Summer'}},"
				+ " {'action': 'add_edge', 'args': {'from': 'Extra', 'to': 'Temp'}}]}");
		refused(ActionException.UNSUPPORTED_NODE, "batch", "{'actions': [{'action': 'set_cpt', 'args': {'node': 'Summer',"
				+ " 'probabilities': [0.2, 0.8]}}, {'action': 'remove_node', 'args': {'name': 'Temp'}}]}");
	}

	/** An inverse gives the same network back; removing a node with a distribution has none: undo gives it back. */
	@Test
	public void inverses() {
		ok("set_cpt", "{'node': 'Hot', 'probabilities': [0.6, 0.4]}"); // the first change clears the calculated tables' flags
		for (String[] call : new String[][] { { "set_cpt", "{'node': 'Hot', 'probabilities': [0.9, 0.1]}" },
				{ "add_edge", "{'from': 'Extra', 'to': 'Temp'}" }, { "rename_node", "{'name': 'Temp', 'new_name': 'T'}" },
				{ "set_states", "{'name': 'Hot', 'states': ['no', 'yes']}" }, { "set_states", "{'name': 'Hot', 'states': ['yes', 'no', 'x']}" } }) {
			String before = all();
			JSONObject inverse = actions.run(session, call[0], json(call[1])).getInverse();
			ActionResult back = actions.run(session, inverse.getString("action"), inverse.getJSONObject("args"));
			assertTrue(back.toString(), back.isOk());
			assertEquals(before, all());
		}
		assertNull(actions.run(session, "remove_node", json("{'name': 'Alarm'}")).getInverse());
		// Extra's table holds the bins of Temp; without it they move, and the inverse would name bins that are gone
		ok("add_edge", "{'from': 'Temp', 'to': 'Extra'}");
		ok("set_cpt", "{'node': 'Extra', 'probabilities': [[0.3, 0.7], [0.5, 0.5], [0.5, 0.5], [0.5, 0.5]]}");
		ok("set_cpt", "{'node': 'Hot', 'probabilities': [0.9, 0.1]}");
		assertNull(actions.run(session, "remove_edge", json("{'from': 'Temp', 'to': 'Extra'}")).getInverse());
	}
}
