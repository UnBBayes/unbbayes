package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of get_cpt and set_cpt (issue #486): both input forms, the row order, validation,
 * normalising and undo.
 */
public class TableActionsTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	/** Two parents: the last listed parent varies fastest, in get_cpt and in set_cpt. */
	@Test
	public void rowOrderWithTwoParents() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		ok("add_node", "{'name': 'B', 'states': ['b1', 'b2', 'b3']}");
		ok("add_node", "{'name': 'C', 'states': ['c1', 'c2']}");
		ok("add_edge", "{'from': 'A', 'to': 'C'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		JSONObject cpt = ok("get_cpt", "{'node': 'C'}");
		JSONArray parents = cpt.getJSONArray("parents");
		assertEquals(2, parents.length());
		JSONArray rows = cpt.getJSONArray("rows");
		assertEquals(6, rows.length());
		String last = parents.getString(1);
		// consecutive rows differ in the last listed parent
		assertFalse(rows.getJSONObject(0).getJSONObject("given").getString(last)
				.equals(rows.getJSONObject(1).getJSONObject("given").getString(last)));
		// set by position, read back by configuration: row i gets [i/10, 1 - i/10]
		JSONArray probabilities = new JSONArray();
		for (int i = 0; i < 6; i++) {
			probabilities.put(new JSONArray().put(i / 10.0).put(1 - i / 10.0));
		}
		assertTrue(actions.run(session, "set_cpt", new JSONObject().put("node", "C").put("probabilities", probabilities))
				.isOk());
		JSONArray back = ok("get_cpt", "{'node': 'C'}").getJSONArray("rows");
		for (int i = 0; i < 6; i++) {
			assertEquals(i / 10.0, back.getJSONObject(i).getJSONArray("probabilities").getDouble(0), EPS);
		}
		// the keyed form, in any order, gives the same table
		JSONArray keyed = new JSONArray();
		for (int i = 5; i >= 0; i--) {
			keyed.put(new JSONObject().put("given", back.getJSONObject(i).getJSONObject("given"))
					.put("probabilities", back.getJSONObject(i).getJSONArray("probabilities")));
		}
		ok("set_cpt", "{'node': 'C', 'probabilities': [[1,0],[1,0],[1,0],[1,0],[1,0],[1,0]]}");
		assertTrue(actions.run(session, "set_cpt", new JSONObject().put("node", "C").put("rows", keyed)).isOk());
		JSONArray again = ok("get_cpt", "{'node': 'C'}").getJSONArray("rows");
		for (int i = 0; i < 6; i++) {
			assertEquals(i / 10.0, again.getJSONObject(i).getJSONArray("probabilities").getDouble(0), EPS);
		}
	}

	/** set_cpt clears the default flag and the query warning. */
	@Test
	public void setClearsTheDefaultFlag() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		assertTrue(ok("get_cpt", "{'node': 'A'}").getBoolean("defaultTable"));
		JSONObject set = ok("set_cpt", "{'node': 'A', 'probabilities': ['0.25', 0.75]}");
		assertFalse(set.getBoolean("defaultTable"));
		assertEquals(0, ok("query", null).getJSONArray("defaultTables").length());
	}

	/** Invalid tables are refused with the row named, and change nothing. */
	@Test
	public void validation() {
		buildDiseaseTest();
		ActionException sum = fails(ActionException.INVALID_TABLE, "set_cpt",
				"{'node': 'Test', 'probabilities': [[0.9, 0.2], [0.05, 0.95]]}");
		assertTrue(sum.getMessage(), sum.getMessage().contains("Disease=yes"));
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'probabilities': [[1.1, -0.1], [0.05, 0.95]]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'probabilities': [[0.5, 0.5]]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'probabilities': [[0.5, 0.3, 0.2], [0.5, 0.5]]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'probabilities': [0.5, 0.5]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt", "{'node': 'Test', 'probabilities': [['x', 0.5], [0.5, 0.5]]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt", "{'node': 'Test'}");
		fails(ActionException.INVALID_TABLE, "set_cpt",
				"{'node': 'Test', 'rows': [{'given': {'Disease': 'yes'}, 'probabilities': [0.5, 0.5]}]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.5, 0.5]},"
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.5, 0.5]}]}");
		fails(ActionException.UNKNOWN_STATE, "set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'maybe'}, 'probabilities': [0.5, 0.5]}]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Other': 'yes'}, 'probabilities': [0.5, 0.5]}]}");
		// nothing changed
		assertEquals(0.9, ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), EPS);
	}

	/** normalize divides rows by their sum; an all-zero row is still refused. */
	@Test
	public void normalize() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'probabilities': [[9, 1], [1, 19]], 'normalize': true}");
		JSONArray rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.05, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'probabilities': [[0, 0], [1, 1]], 'normalize': true}");
	}

	/** Undo of set_cpt gives back the previous values. */
	@Test
	public void undo() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.5, 0.5]}");
		ok("undo", null);
		assertEquals(0.01, ok("get_cpt", "{'node': 'Disease'}").getJSONArray("rows").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), EPS);
	}
}
