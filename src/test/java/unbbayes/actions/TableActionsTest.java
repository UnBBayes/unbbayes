package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of get_cpt and set_cpt (issue #486): both input forms, the row order, validation,
 * normalising and undo; of set_cpt_noisy_or (issue #721), against values worked out by hand; and of
 * suggest_cpt (issue #919).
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

	/**
	 * Float noise below zero (#844): the web table panel sends exact values such as -1.1920929E-7 (Pathfinder's
	 * FOLLICLE table), and editing any row used to be refused as a whole. A value within the tolerance is
	 * stored as 0; a real negative number is still refused, and the refusal changes nothing.
	 */
	@Test
	public void tinyNegativeValuesAreFloatNoiseStoredAsZero() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'probabilities': [[1.0, -1.1920929E-7], [0.05, 0.95]]}");
		JSONArray rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals(1.0, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.0, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(1), 0.0);
		assertEquals(0.95, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(1), EPS);
		// the same through the keyed form and with normalize
		ok("set_cpt", "{'node': 'Test', 'rows': [{'given': {'Disease': 'yes'}, 'probabilities': [-1.0E-7, 1.0]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.5, 0.5]}]}");
		ok("set_cpt", "{'node': 'Test', 'probabilities': [[9, 1], [-1.0E-7, 19]], 'normalize': true}");
		rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals(0.0, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), 0.0);
		assertEquals(1.0, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(1), EPS);
		// a real negative value is still refused, and nothing changes
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Test', 'probabilities': [[1.00001, -0.00001], [0.05, 0.95]]}");
		rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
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

	/**
	 * partial writes one row at a time (#721): the other rows keep their values, and a default
	 * table stays flagged until no row is left at the uniform default.
	 */
	@Test
	public void partialRows() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Wet', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Rain', 'to': 'Wet'}");
		JSONObject first = ok("set_cpt", "{'node': 'Wet', 'partial': true, 'rows': ["
				+ "{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}]}");
		assertTrue(first.getBoolean("defaultTable"));
		JSONArray rows = first.getJSONArray("rows");
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.5, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		JSONObject second = ok("set_cpt", "{'node': 'Wet', 'partial': true, 'rows': ["
				+ "{'given': {'Rain': 'no'}, 'probabilities': [0.2, 0.8]}]}");
		assertFalse(second.getBoolean("defaultTable"));
		assertEquals(0.9, second.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.2, second.getJSONArray("rows").getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		// still refused: a missing row without partial, partial with 'probabilities', a repeated row
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Wet', 'rows': ["
				+ "{'given': {'Rain': 'no'}, 'probabilities': [0.2, 0.8]}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt", "{'node': 'Wet', 'partial': true, 'probabilities': [[1, 0], [0, 1]]}");
		fails(ActionException.INVALID_TABLE, "set_cpt", "{'node': 'Wet', 'partial': true, 'rows': ["
				+ "{'given': {'Rain': 'no'}, 'probabilities': [0.2, 0.8]}, {'given': {'Rain': 'no'}, 'probabilities': [0.3, 0.7]}]}");
	}

	/** Fever with three causes; every one has states yes and no, in that order. */
	private void buildFever() {
		ok("new_network", "{'name': 'N'}");
		for (String cause : new String[] { "Cold", "Flu", "Malaria" }) {
			ok("add_node", "{'name': '" + cause + "', 'states': ['yes', 'no']}");
		}
		ok("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		for (String cause : new String[] { "Cold", "Flu", "Malaria" }) {
			ok("add_edge", "{'from': '" + cause + "', 'to': 'Fever'}");
		}
	}

	private static final String FEVER_CAUSES = "'causes': [{'parent': 'Cold', 'state': 'yes', 'probability': 0.4},"
			+ " {'parent': 'Flu', 'state': 'yes', 'probability': 0.8},"
			+ " {'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]";

	/**
	 * P(Fever = yes) for the causes present, keyed by which are present: "CFM" all three, "C" only
	 * Cold, "" none. Checks each row sums to 1.
	 */
	private java.util.Map<String, Double> feverYes() {
		JSONArray rows = ok("get_cpt", "{'node': 'Fever'}").getJSONArray("rows");
		assertEquals(8, rows.length());
		java.util.Map<String, Double> ret = new java.util.HashMap<String, Double>();
		for (int r = 0; r < rows.length(); r++) {
			JSONObject given = rows.getJSONObject(r).getJSONObject("given");
			String key = "";
			for (String cause : new String[] { "Cold", "Flu", "Malaria" }) {
				key += "yes".equals(given.getString(cause)) ? cause.substring(0, 1) : "";
			}
			JSONArray p = rows.getJSONObject(r).getJSONArray("probabilities");
			assertEquals(1, p.getDouble(0) + p.getDouble(1), EPS);
			ret.put(key, p.getDouble(0));
		}
		return ret;
	}

	/**
	 * Noisy-OR without a leak. By hand: all three 1 - 0.6*0.2*0.1 = 0.988; Cold and Flu
	 * 1 - 0.6*0.2 = 0.88; Cold and Malaria 1 - 0.6*0.1 = 0.94; Flu and Malaria 1 - 0.2*0.1 = 0.98;
	 * each alone its own number; none 0.
	 */
	@Test
	public void noisyOrWithoutLeak() {
		buildFever();
		JSONObject set = ok("set_cpt_noisy_or", "{'node': 'Fever', 'state': 'yes', " + FEVER_CAUSES + "}");
		assertFalse(set.getBoolean("defaultTable"));
		java.util.Map<String, Double> yes = feverYes();
		String[] keys = { "CFM", "CF", "CM", "FM", "C", "F", "M", "" };
		double[] hand = { 0.988, 0.88, 0.94, 0.98, 0.4, 0.8, 0.9, 0 };
		for (int k = 0; k < keys.length; k++) {
			assertEquals(keys[k], hand[k], yes.get(keys[k]), EPS);
		}
	}

	/**
	 * With a leak of 0.05, a cause's number is the chance with only that cause (Henrion's form),
	 * so q = (1 - p) / 0.95. By hand: only Cold 0.4, only Flu 0.8, none 0.05; Cold and Flu
	 * 1 - 0.95 * (0.6/0.95) * (0.2/0.95) = 1 - 0.12/0.95 = 0.873684; all three
	 * 1 - 0.012/0.95^2 = 0.986704.
	 */
	@Test
	public void noisyOrWithLeak() {
		buildFever();
		ok("set_cpt_noisy_or", "{'node': 'Fever', 'state': 'yes', 'leak': 0.05, " + FEVER_CAUSES + "}");
		java.util.Map<String, Double> yes = feverYes();
		assertEquals(0.986704, yes.get("CFM"), 1e-6);
		assertEquals(0.873684, yes.get("CF"), 1e-6);
		assertEquals(0.4, yes.get("C"), EPS);
		assertEquals(0.8, yes.get("F"), EPS);
		assertEquals(0.9, yes.get("M"), EPS);
		assertEquals(0.05, yes.get(""), EPS);
	}

	/** 'state' may be the node's second state; a three-state parent may list two causes. */
	@Test
	public void noisyOrOtherStateAndManyStateParent() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Smoking', 'states': ['none', 'light', 'heavy']}");
		ok("add_node", "{'name': 'Cough', 'states': ['absent', 'present']}");
		ok("add_edge", "{'from': 'Smoking', 'to': 'Cough'}");
		ok("set_cpt_noisy_or", "{'node': 'Cough', 'state': 'present', 'leak': 0.1, 'causes': ["
				+ "{'parent': 'Smoking', 'state': 'light', 'probability': 0.3},"
				+ "{'parent': 'Smoking', 'state': 'heavy', 'probability': 0.6}]}");
		JSONArray rows = ok("get_cpt", "{'node': 'Cough'}").getJSONArray("rows");
		double[] present = new double[3];
		for (int r = 0; r < 3; r++) {
			present[r] = rows.getJSONObject(r).getJSONArray("probabilities").getDouble(1);
		}
		assertEquals(0.1, present[0], EPS);
		assertEquals(0.3, present[1], EPS);
		assertEquals(0.6, present[2], EPS);
	}

	/** Bad input is refused and leaves the table alone. */
	@Test
	public void noisyOrValidation() {
		buildFever();
		String yes = "{'node': 'Fever', 'state': 'yes', ";
		// a parent without a cause
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'causes': ["
				+ "{'parent': 'Cold', 'state': 'yes', 'probability': 0.4}, {'parent': 'Flu', 'state': 'yes', 'probability': 0.8}]}");
		// a cause below the leak, above 1, and a leak of 1
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'leak': 0.5, " + FEVER_CAUSES + "}");
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'causes': [{'parent': 'Cold', 'state': 'yes', "
				+ "'probability': 1.4}, {'parent': 'Flu', 'state': 'yes', 'probability': 0.8},"
				+ " {'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]}");
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'leak': 1, " + FEVER_CAUSES + "}");
		// both states of a parent, a repeated cause, a node that is not a parent
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'causes': ["
				+ "{'parent': 'Cold', 'state': 'yes', 'probability': 0.4}, {'parent': 'Cold', 'state': 'no', 'probability': 0.1},"
				+ "{'parent': 'Flu', 'state': 'yes', 'probability': 0.8}, {'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]}");
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'causes': ["
				+ "{'parent': 'Cold', 'state': 'yes', 'probability': 0.4}, {'parent': 'Cold', 'state': 'yes', 'probability': 0.5},"
				+ "{'parent': 'Flu', 'state': 'yes', 'probability': 0.8}, {'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]}");
		ok("add_node", "{'name': 'Other', 'states': ['yes', 'no']}");
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", yes + "'causes': ["
				+ "{'parent': 'Other', 'state': 'yes', 'probability': 0.4}]}");
		// unknown states, no causes, a node without parents, a node with three states
		fails(ActionException.UNKNOWN_STATE, "set_cpt_noisy_or", "{'node': 'Fever', 'state': 'maybe', " + FEVER_CAUSES + "}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt_noisy_or", yes + "'causes': []}");
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", "{'node': 'Cold', 'state': 'yes', "
				+ "'causes': [{'parent': 'Flu', 'state': 'yes', 'probability': 0.4}]}");
		ok("set_states", "{'name': 'Fever', 'states': ['none', 'mild', 'high']}");
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", "{'node': 'Fever', 'state': 'high', " + FEVER_CAUSES + "}");
		assertTrue(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
	}

	/** A cause repeated with the leak's own probability is still a repeat (review of #785). */
	@Test
	public void noisyOrRepeatAtTheLeak() {
		buildFever();
		fails(ActionException.INVALID_TABLE, "set_cpt_noisy_or", "{'node': 'Fever', 'state': 'yes', 'leak': 0.05, "
				+ "'causes': [{'parent': 'Cold', 'state': 'yes', 'probability': 0.05},"
				+ " {'parent': 'Cold', 'state': 'yes', 'probability': 0.05}]}");
	}

	/** One undo gives back the default table and its flag. */
	@Test
	public void noisyOrUndo() {
		buildFever();
		ok("set_cpt_noisy_or", "{'node': 'Fever', 'state': 'yes', 'leak': 0.05, " + FEVER_CAUSES + "}");
		assertFalse(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
		ok("undo", null);
		JSONObject cpt = ok("get_cpt", "{'node': 'Fever'}");
		assertEquals(0.5, cpt.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertTrue("the flag is back (review of #785)", cpt.getBoolean("defaultTable"));
		ok("redo", null);
		assertEquals(0.986704, feverYes().get("CFM"), 1e-6);
		assertFalse(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
	}

	/** Undo of a partial set_cpt gives the flag back too; redo keeps it while rows are missing. */
	@Test
	public void partialSetUndoKeepsTheFlag() {
		buildFever();
		ok("set_cpt", "{'node': 'Fever', 'partial': true, 'rows': [{'given': {'Cold': 'yes', 'Flu': 'yes', "
				+ "'Malaria': 'yes'}, 'probabilities': [0.99, 0.01]}]}");
		assertTrue("rows still missing", ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
		ok("undo", null);
		assertTrue(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
		ok("redo", null);
		assertTrue(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
	}

	/**
	 * suggest_cpt checks a table like set_cpt and returns it marked as a suggestion, but writes
	 * nothing: the stored table, its default flag and the undo history stay as they were (#919).
	 */
	@Test
	public void suggestChecksAndWritesNothing() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Wet', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Rain', 'to': 'Wet'}");
		boolean couldUndo = session.getUndoManager().canUndo();
		String before = session.getUndoManager().getUndoPresentationName();
		JSONObject suggested = ok("suggest_cpt", "{'node': 'Wet', 'rows': ["
				+ "{'given': {'Rain': 'no'}, 'probabilities': [0.15, 0.85]},"
				+ "{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}]}");
		assertTrue(suggested.getBoolean("suggested"));
		JSONArray rows = suggested.getJSONArray("rows");
		assertEquals(2, rows.length());
		for (int r = 0; r < 2; r++) { // in get_cpt's order, whatever order they came in
			String rain = rows.getJSONObject(r).getJSONObject("given").getString("Rain");
			assertEquals("yes".equals(rain) ? 0.9 : 0.15, rows.getJSONObject(r).getJSONArray("probabilities").getDouble(0), EPS);
		}
		// nothing written
		JSONObject stored = ok("get_cpt", "{'node': 'Wet'}");
		assertTrue(stored.getBoolean("defaultTable"));
		assertEquals(0.5, stored.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(couldUndo, session.getUndoManager().canUndo());
		assertEquals(before, session.getUndoManager().getUndoPresentationName());
	}

	/** A suggestion is checked like set_cpt: bad rows, partial tables and unknown nodes are refused (#919). */
	@Test
	public void suggestRefusesWhatSetCptRefuses() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		fails(ActionException.INVALID_TABLE, "suggest_cpt", "{'node': 'Rain', 'probabilities': [0.3, 0.3]}");
		fails(ActionException.INVALID_ARGUMENTS, "suggest_cpt", "{'node': 'Rain'}");
		assertFalse(actions.run(session, "suggest_cpt", json("{'node': 'Nope', 'probabilities': [0.3, 0.7]}")).isOk());
		// normalize works as in set_cpt
		JSONObject normalized = ok("suggest_cpt", "{'node': 'Rain', 'probabilities': [1, 3], 'normalize': true}");
		assertEquals(0.25, normalized.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		// a suggestion is a whole table: no 'partial' in its schema
		assertFalse(actions.get("suggest_cpt").getInputSchema().getJSONObject("properties").has("partial"));
		assertTrue(actions.get("set_cpt").getInputSchema().getJSONObject("properties").has("partial"));
		assertTrue(actions.get("suggest_cpt").isReadOnly());
	}

	/**
	 * suggest_cpt's description names only arguments its schema takes (#1457): it used to say
	 * "same arguments as set_cpt", so models passed set_cpt's 'source' and the call failed.
	 * Every set_cpt argument suggest_cpt refuses must be named in the description as set_cpt-only.
	 */
	@Test
	public void suggestDescriptionNamesOnlyItsOwnArguments() {
		String description = actions.get("suggest_cpt").getDescription();
		assertFalse(description, description.contains("Same arguments as set_cpt"));
		JSONObject own = actions.get("suggest_cpt").getInputSchema().getJSONObject("properties");
		JSONObject setCpt = actions.get("set_cpt").getInputSchema().getJSONObject("properties");
		for (String key : own.keySet()) {
			assertTrue("description names '" + key + "'", description.contains("'" + key + "'"));
		}
		for (String key : setCpt.keySet()) {
			if (!own.has(key)) {
				assertTrue("description says '" + key + "' is set_cpt's", description.contains("'" + key + "'")
						&& description.contains("set_cpt only"));
			}
		}
	}

	/**
	 * A set_cpt-only argument gets an error that says why and points to set_cpt (#1457); an
	 * argument neither tool knows still gets the usual "has no argument" error.
	 */
	@Test
	public void suggestExplainsSetCptOnlyArguments() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		for (String key : new String[] { "source", "reference", "range", "partial" }) {
			ActionResult result = actions.run(session, "suggest_cpt",
					json("{'node': 'Rain', 'probabilities': [0.3, 0.7], '" + key + "': 'llm'}"));
			assertFalse(key, result.isOk());
			String text = result.toJSON().toString();
			assertTrue(text, text.contains(ActionException.INVALID_ARGUMENTS));
			assertTrue(text, text.contains("give '" + key + "' to set_cpt"));
		}
		ActionResult other = actions.run(session, "suggest_cpt", json("{'node': 'Rain', 'probabilities': [0.3, 0.7], 'colour': 1}"));
		assertFalse(other.isOk());
		assertTrue(other.toJSON().toString(), other.toJSON().toString().contains("has no argument 'colour'"));
		assertFalse(other.toJSON().toString().contains("set_cpt"));
	}

	/** Builds Rain → Grass, two rows of two states, for the #1457 shape tests. */
	private void rainAndGrass() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Grass', 'states': ['wet', 'dry']}");
		ok("add_edge", "{'from': 'Rain', 'to': 'Grass'}");
	}

	/**
	 * A flat list of every number, row after row, fills a node with parents (#1457): the shape
	 * nemotron sent twice in Rommel's alpha 2 test, which was refused before.
	 */
	@Test
	public void flatListFillsATableWithParents() {
		rainAndGrass();
		ok("set_cpt", "{'node': 'Grass', 'probabilities': [0.9, 0.1, 0.2, 0.8]}");
		JSONArray rows = ok("get_cpt", "{'node': 'Grass'}").getJSONArray("rows");
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.8, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(1), EPS);
		// suggest_cpt takes the same shape and returns the nested table
		JSONObject suggested = ok("suggest_cpt", "{'node': 'Grass', 'probabilities': [0.7, 0.3, 0.4, 0.6]}");
		assertEquals(0.4, suggested.getJSONArray("rows").getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		// and a flat list that does not sum per row is still refused by row
		ActionResult bad = actions.run(session, "set_cpt", json("{'node': 'Grass', 'probabilities': [0.9, 0.2, 0.1, 0.8]}"));
		assertFalse(bad.isOk());
		assertTrue(bad.toJSON().toString(), bad.toJSON().toString().contains("Rain=yes"));
	}

	/**
	 * A flat list of the wrong length is refused with a worked example of the nested shape,
	 * naming the rows (#1457), and writes nothing.
	 */
	@Test
	public void wrongShapeShowsTheNestedExample() {
		rainAndGrass();
		for (String tool : new String[] { "set_cpt", "suggest_cpt" }) {
			ActionResult result = actions.run(session, tool, json("{'node': 'Grass', 'probabilities': [0.9, 0.1, 0.2]}"));
			assertFalse(tool, result.isOk());
			String text = result.toJSON().toString();
			assertTrue(text, text.contains("needs 2 rows of 2 numbers (4 in a flat list)"));
			assertTrue(text, text.contains("[[p1, p2], [p1, p2]]"));
			assertTrue(text, text.contains("the first is the row given Rain=yes, the second the row given Rain=no"));
		}
		// a nested list with too few rows gets the same example
		ActionResult rows = actions.run(session, "set_cpt", json("{'node': 'Grass', 'probabilities': [[0.9, 0.1]]}"));
		assertTrue(rows.toJSON().toString(), rows.toJSON().toString().contains("[[p1, p2], [p1, p2]]"));
		assertTrue(ok("get_cpt", "{'node': 'Grass'}").getBoolean("defaultTable"));
	}

	/** Giving both or neither of the table forms gets a hint that says how to give one (#1457). */
	@Test
	public void bothOrNeitherFormGetsAHint() {
		rainAndGrass();
		ActionResult neither = actions.run(session, "suggest_cpt", json("{'node': 'Grass'}"));
		assertFalse(neither.isOk());
		assertTrue(neither.toJSON().toString(), neither.toJSON().toString().contains("Give the table once"));
	}

	/**
	 * The schema types the items of 'probabilities' (#1457): a number or a list of numbers, not
	 * the empty schema that left models guessing.
	 */
	@Test
	public void probabilitiesItemsAreTyped() {
		JSONObject items = TableActions.cptSchema(true, true).toJSON().getJSONObject("properties")
				.getJSONObject("probabilities").getJSONObject("items");
		JSONArray anyOf = items.getJSONArray("anyOf");
		assertEquals("number", anyOf.getJSONObject(0).getString("type"));
		assertEquals("array", anyOf.getJSONObject(1).getString("type"));
		assertEquals("number", anyOf.getJSONObject(1).getJSONObject("items").getString("type"));
	}
}
