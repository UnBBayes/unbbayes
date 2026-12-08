package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Influence diagrams through the action layer (issue #908): add_node makes decision and utility
 * nodes, add_edge links them, get_cpt and set_cpt read and write utility tables, and
 * expected_utilities solves a diagram built that way exactly as it solves the same diagram read
 * from a file.
 */
public class InfluenceDiagramActionsTest extends ActionTestSupport {

	/** The oil wildcatter of examples/bn/net/oil-wildcatter.net, built one action at a time. */
	private void buildOilWildcatter() {
		ok("new_network", "{'name': 'Oil_wildcatter'}");
		ok("add_node", "{'name': 'Oil', 'states': ['dry', 'wet', 'soaking']}");
		ok("add_node", "{'name': 'Test', 'type': 'decision', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Seismic', 'states': ['closed', 'open', 'diffuse']}");
		ok("add_node", "{'name': 'Drill', 'type': 'decision', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Cost', 'type': 'utility'}");
		ok("add_node", "{'name': 'Payoff', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Oil', 'to': 'Seismic'}");
		ok("add_edge", "{'from': 'Test', 'to': 'Seismic'}");
		ok("add_edge", "{'from': 'Seismic', 'to': 'Drill'}");
		ok("add_edge", "{'from': 'Test', 'to': 'Drill'}");
		ok("add_edge", "{'from': 'Test', 'to': 'Cost'}");
		ok("add_edge", "{'from': 'Drill', 'to': 'Payoff'}");
		ok("add_edge", "{'from': 'Oil', 'to': 'Payoff'}");
		ok("set_cpt", "{'node': 'Oil', 'probabilities': [0.5, 0.3, 0.2]}");
		ok("set_cpt", "{'node': 'Seismic', 'rows': ["
				+ "{'given': {'Oil': 'dry', 'Test': 'yes'}, 'probabilities': [0.1, 0.3, 0.6]},"
				+ "{'given': {'Oil': 'dry', 'Test': 'no'}, 'probabilities': [1, 1, 1]},"
				+ "{'given': {'Oil': 'wet', 'Test': 'yes'}, 'probabilities': [0.3, 0.4, 0.3]},"
				+ "{'given': {'Oil': 'wet', 'Test': 'no'}, 'probabilities': [1, 1, 1]},"
				+ "{'given': {'Oil': 'soaking', 'Test': 'yes'}, 'probabilities': [0.5, 0.4, 0.1]},"
				+ "{'given': {'Oil': 'soaking', 'Test': 'no'}, 'probabilities': [1, 1, 1]}], 'normalize': true}");
		ok("set_cpt", "{'node': 'Cost', 'probabilities': [-10, 0]}");
		ok("set_cpt", "{'node': 'Payoff', 'rows': ["
				+ "{'given': {'Drill': 'yes', 'Oil': 'dry'}, 'probabilities': [-70]},"
				+ "{'given': {'Drill': 'yes', 'Oil': 'wet'}, 'probabilities': [50]},"
				+ "{'given': {'Drill': 'yes', 'Oil': 'soaking'}, 'probabilities': [200]},"
				+ "{'given': {'Drill': 'no', 'Oil': 'dry'}, 'probabilities': [0]},"
				+ "{'given': {'Drill': 'no', 'Oil': 'wet'}, 'probabilities': [0]},"
				+ "{'given': {'Drill': 'no', 'Oil': 'soaking'}, 'probabilities': [0]}]}");
	}

	/** The expected utilities of every decision, by name, as one string to compare. */
	private JSONObject expectedUtilities() {
		JSONObject ret = new JSONObject();
		JSONArray decisions = ok("expected_utilities", null).getJSONArray("decisions");
		for (int i = 0; i < decisions.length(); i++) {
			JSONObject d = decisions.getJSONObject(i);
			ret.put(d.getString("node"), d);
		}
		return ret;
	}

	@Test
	public void builtDiagramSolvesLikeTheFile() {
		buildOilWildcatter();
		JSONObject built = expectedUtilities();
		ok("open_network", "{'path': '" + new File("examples/bn/net/oil-wildcatter.net").getAbsolutePath() + "'}");
		JSONObject read = expectedUtilities();
		assertEquals(read.keySet(), built.keySet());
		for (String decision : read.keySet()) {
			JSONArray a = read.getJSONObject(decision).getJSONArray("expectedUtilities");
			JSONArray b = built.getJSONObject(decision).getJSONArray("expectedUtilities");
			assertEquals(decision, a.length(), b.length());
			for (int i = 0; i < a.length(); i++) {
				assertEquals(decision + "[" + i + "]", a.getDouble(i), b.getDouble(i), 1e-4);
			}
			assertEquals(decision, read.getJSONObject(decision).getString("best"),
					built.getJSONObject(decision).getString("best"));
		}
	}

	@Test
	public void addsDecisionAndUtilityNodes() {
		ok("new_network", "{'name': 'N'}");
		JSONObject d = ok("add_node", "{'name': 'D', 'type': 'decision', 'states': ['go', 'stay']}");
		assertEquals("decision", d.getString("type"));
		JSONObject u = ok("add_node", "{'name': 'U', 'type': 'utility'}");
		assertEquals("utility", u.getString("type"));
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'U2', 'type': 'utility', 'states': ['a', 'b']}");
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'D2', 'type': 'decision'}");
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 'X', 'type': 'banana', 'states': ['a', 'b']}");
		// nothing leaves a utility node
		ok("add_node", "{'name': 'C', 'states': ['a', 'b']}");
		fails(ActionException.UNSUPPORTED_NODE, "add_edge", "{'from': 'U', 'to': 'C'}");
		ok("add_edge", "{'from': 'D', 'to': 'U'}");
		ok("add_edge", "{'from': 'C', 'to': 'D'}");
		// a decision has no table
		fails(ActionException.UNSUPPORTED_NODE, "get_cpt", "{'node': 'D'}");
	}

	@Test
	public void utilityTables() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'D', 'type': 'decision', 'states': ['go', 'stay']}");
		ok("add_node", "{'name': 'U', 'type': 'utility'}");
		ok("add_edge", "{'from': 'D', 'to': 'U'}");
		JSONObject table = ok("get_cpt", "{'node': 'U'}");
		assertTrue(table.getBoolean("utility"));
		assertEquals(2, table.getJSONArray("rows").length());
		assertEquals(0, table.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 0);
		// one flat list, one utility per row; any finite number, no sum
		ok("set_cpt", "{'node': 'U', 'probabilities': [120.5, -3]}");
		JSONArray rows = ok("get_cpt", "{'node': 'U'}").getJSONArray("rows");
		assertEquals(120.5, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
		assertEquals(-3, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), 1e-4);
		assertFalse(ok("get_cpt", "{'node': 'U'}").getBoolean("defaultTable"));
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt", "{'node': 'U', 'probabilities': [1, 2], 'normalize': true}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt",
				"{'node': 'U', 'probabilities': [1, 2], 'source': 'user', 'range': [0, 1]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'U', 'probabilities': [[1, 2], [3, 4]]}");
		ok("set_cpt", "{'node': 'U', 'probabilities': [1, 2], 'source': 'user'}");
		// the table holds floats: a double too large for one is refused, not stored as Infinity
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'U', 'probabilities': [1e300, 1]}");
		assertEquals(1, ok("get_cpt", "{'node': 'U'}").getJSONArray("rows").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), 0);
		// a chance table still has to sum to 1
		ok("add_node", "{'name': 'C', 'states': ['a', 'b']}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'C', 'probabilities': [3, 4]}");
	}

	/** Two decisions with no order between them: a plain message and a hint, no Java exception. */
	@Test
	public void unorderedDecisionsSayWhatToDo() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'type': 'decision', 'states': ['a1', 'a2']}");
		ok("add_node", "{'name': 'B', 'type': 'decision', 'states': ['b1', 'b2']}");
		ok("add_node", "{'name': 'U', 'type': 'utility'}");
		ok("add_edge", "{'from': 'A', 'to': 'U'}");
		ok("add_edge", "{'from': 'B', 'to': 'U'}");
		ActionException error = fails(ActionException.COMPILE_FAILED, "expected_utilities", null);
		assertEquals("could not compile: the decisions A and B are not in one order", error.getMessage());
		assertTrue(error.getHint(), error.getHint().contains("informational arc"));
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("expected_utilities", null);
	}

	/** Undo takes back a utility node, its arcs and its table. */
	@Test
	public void undoRestoresUtilityTables() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'D', 'type': 'decision', 'states': ['go', 'stay']}");
		ok("add_node", "{'name': 'U', 'type': 'utility'}");
		ok("add_edge", "{'from': 'D', 'to': 'U'}");
		ok("set_cpt", "{'node': 'U', 'probabilities': [5, 7]}");
		ok("set_cpt", "{'node': 'U', 'probabilities': [1, 1]}");
		ok("undo", null);
		JSONArray rows = ok("get_cpt", "{'node': 'U'}").getJSONArray("rows");
		assertEquals(5, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
		ok("remove_node", "{'name': 'U'}");
		ok("undo", null);
		rows = ok("get_cpt", "{'node': 'U'}").getJSONArray("rows");
		assertEquals(7, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), 1e-4);
		// adding a state to the decision grows the utility table
		ok("set_states", "{'name': 'D', 'states': ['go', 'stay', 'wait']}");
		assertEquals(3, ok("get_cpt", "{'node': 'U'}").getJSONArray("rows").length());
		assertTrue(ok("get_cpt", "{'node': 'U'}").getBoolean("defaultTable"));
		ok("set_states", "{'name': 'D', 'states': ['go']}".replace("['go']", "['go', 'stay']"));
		assertEquals(2, ok("get_cpt", "{'node': 'U'}").getJSONArray("rows").length());
		ok("undo", null);
		ok("undo", null);
		rows = ok("get_cpt", "{'node': 'U'}").getJSONArray("rows");
		assertEquals(2, rows.length());
		assertEquals(5, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
		assertEquals(7, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), 1e-4);
	}
}
