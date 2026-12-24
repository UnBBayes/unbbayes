package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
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

	/** What comes after an open decision follows the best plan (#627), for every client of the action layer. */
	@Test
	public void bestPlanWhileADecisionIsOpen() {
		buildOilWildcatter();
		JSONObject data = ok("expected_utilities", null);
		JSONObject plan = data.getJSONObject("bestPlan");
		assertEquals("Test", plan.getString("firstOpenDecision"));
		JSONObject byName = new JSONObject();
		for (int i = 0; i < plan.getJSONArray("nodes").length(); i++) {
			JSONObject node = plan.getJSONArray("nodes").getJSONObject(i);
			byName.put(node.getString("node"), node);
		}
		assertEquals("[\"yes\"]", byName.getJSONObject("Test").getJSONArray("best").toString());
		JSONObject seismic = byName.getJSONObject("Seismic");
		assertEquals("probabilities", seismic.getString("status"));
		assertEquals(0.24, seismic.getJSONArray("probabilities").getDouble(0), 1e-5);
		assertEquals("yes", seismic.getJSONObject("assumes").getString("Test"));
		JSONObject drill = byName.getJSONObject("Drill");
		assertEquals("best_for_each_result", drill.getString("status"));
		JSONObject diffuse = drill.getJSONArray("results").getJSONObject(2);
		assertEquals("diffuse", diffuse.getJSONObject("given").getString("Seismic"));
		assertEquals("[\"no\"]", diffuse.getJSONArray("best").toString());
		assertEquals(-10, diffuse.getJSONArray("expectedUtilities").getDouble(1), 1e-3);

		data = ok("expected_utilities", "{'evidence': {'Test': 'yes', 'Seismic': 'diffuse', 'Drill': 'no'}}");
		assertTrue("no decision is open", data.isNull("bestPlan"));
	}

	/** The plan starts from the evidence that the other numbers use (review of #3044). */
	@Test
	public void bestPlanWithUncertainEvidence() {
		buildOilWildcatter();
		ok("compile", null);
		String[] evidence = { "{'Oil': {'likelihood': [0.8, 0.5, 0.2]}}", "{'Oil': {'soft': [0.2, 0.3, 0.5]}}" };
		double[][] test = { { -4.152542, 0 }, { 91, 101 } };
		for (int i = 0; i < evidence.length; i++) {
			JSONObject data = ok("expected_utilities", "{'evidence': " + evidence[i] + "}");
			JSONArray usual = data.getJSONArray("decisions").getJSONObject(0).getJSONArray("expectedUtilities");
			JSONObject first = data.getJSONObject("bestPlan").getJSONArray("nodes").getJSONObject(0);
			assertEquals("Test", first.getString("node"));
			for (int option = 0; option < 2; option++) {
				assertEquals(evidence[i], test[i][option], usual.getDouble(option), 1e-2);
				assertEquals(evidence[i], test[i][option],
						first.getJSONArray("expectedUtilities").getDouble(option), 1e-2);
			}
		}
	}

	/** Conditional likelihood needs virtual nodes, which influence diagrams don't have: refused, with no numbers (the message is #3049's). */
	@Test
	public void conditionalEvidenceIsRefused() {
		buildOilWildcatter();
		fails(ActionException.IMPOSSIBLE_EVIDENCE, "expected_utilities", "{'evidence': {'Test': 'yes', 'Seismic': {'conditional': ["
				+ "{'given': {'Oil': 'dry'}, 'weights': [0.8, 0.5, 0.2]}, {'given': {'Oil': 'wet'}, 'weights': [0.1, 0.9, 0.3]},"
				+ "{'given': {'Oil': 'soaking'}, 'weights': [0.4, 0.4, 0.7]}]}}}");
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

	/** The size of a node's table: the product of the state counts when it is in step. */
	private int tableSize(String node) {
		return ((unbbayes.prs.bn.PotentialTable) ((unbbayes.prs.bn.IRandomVariable) session.getNetwork().getNode(node))
				.getProbabilityFunction()).tableSize();
	}

	private double[] utilities(String node) {
		JSONArray rows = ok("get_cpt", "{'node': '" + node + "'}").getJSONArray("rows");
		double[] ret = new double[rows.length()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = rows.getJSONObject(i).getJSONArray("probabilities").getDouble(0);
		}
		return ret;
	}

	/**
	 * Undo and redo of a decision's options, one step at a time (#954 review): the tables of its
	 * utility child and of a chance child that has it as a middle parent are resized with it and
	 * get their values back, and the expected utilities stay right.
	 */
	@Test
	public void undoAndRedoOfDecisionOptions() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'B', 'states': ['b1', 'b2']}");
		ok("add_node", "{'name': 'D', 'type': 'decision', 'states': ['go', 'stay']}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		ok("add_node", "{'name': 'C', 'states': ['c1', 'c2']}");
		ok("add_node", "{'name': 'U', 'type': 'utility'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		ok("add_edge", "{'from': 'D', 'to': 'C'}");
		ok("add_edge", "{'from': 'A', 'to': 'C'}");
		ok("add_edge", "{'from': 'D', 'to': 'U'}");
		ok("set_cpt", "{'node': 'U', 'probabilities': [5, 7]}");
		ok("set_cpt", "{'node': 'C', 'probabilities': [[0.1, 0.9], [0.2, 0.8], [0.3, 0.7], [0.4, 0.6],"
				+ " [0.5, 0.5], [0.6, 0.4], [0.7, 0.3], [0.8, 0.2]]}");
		String cBefore = ok("get_cpt", "{'node': 'C'}").getJSONArray("rows").toString();
		assertEquals("stay", decisionBest("D"));

		// add an option: both tables grow; the utility rows start again from 0
		ok("set_states", "{'name': 'D', 'states': ['go', 'stay', 'wait']}");
		assertEquals(3, tableSize("U"));
		assertEquals(2 * 3 * 2 * 2, tableSize("C"));
		assertEquals(12, ok("get_cpt", "{'node': 'C'}").getJSONArray("rows").length());
		assertArrayEquals(new double[] { 0, 0, 0 }, utilities("U"), 0);
		ok("expected_utilities", null);

		// one undo: sizes and values back
		ok("undo", null);
		assertEquals(2, tableSize("U"));
		assertEquals(2 * 2 * 2 * 2, tableSize("C"));
		assertArrayEquals(new double[] { 5, 7 }, utilities("U"), 1e-6);
		assertEquals(cBefore, ok("get_cpt", "{'node': 'C'}").getJSONArray("rows").toString());
		assertEquals("stay", decisionBest("D"));

		// one redo: the three options again
		ok("redo", null);
		assertEquals(3, tableSize("U"));
		assertEquals(24, tableSize("C"));
		ok("set_cpt", "{'node': 'U', 'probabilities': [1, 2, 3]}");
		assertEquals("wait", decisionBest("D"));

		// remove an option, then undo it
		ok("set_states", "{'name': 'D', 'states': ['go', 'stay']}");
		assertEquals(2, tableSize("U"));
		ok("expected_utilities", null);
		ok("undo", null);
		assertEquals(3, tableSize("U"));
		assertArrayEquals(new double[] { 1, 2, 3 }, utilities("U"), 1e-6);
		assertEquals("wait", decisionBest("D"));
		ok("redo", null);
		assertEquals(2, tableSize("U"));
		ok("get_cpt", "{'node': 'C'}");
		ok("expected_utilities", null);
	}

	private String decisionBest(String decision) {
		JSONArray decisions = ok("expected_utilities", null).getJSONArray("decisions");
		for (int i = 0; i < decisions.length(); i++) {
			if (decisions.getJSONObject(i).getString("node").equals(decision)) {
				return decisions.getJSONObject(i).getString("best");
			}
		}
		throw new AssertionError(decision);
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

	/** An option under which the evidence is impossible has no expected utility and is never the best one (#3490). */
	@Test
	public void optionsThatTheEvidenceRulesOut() {
		ok("new_network", "{'name': 'Drug'}");
		ok("add_node", "{'name': 'Drug', 'type': 'decision', 'states': ['yes', 'no', 'half']}");
		ok("add_node", "{'name': 'Sick', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Reaction', 'states': ['seen', 'none']}");
		ok("add_node", "{'name': 'Cost', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Drug', 'to': 'Reaction'}");
		ok("add_edge", "{'from': 'Drug', 'to': 'Cost'}");
		ok("add_edge", "{'from': 'Sick', 'to': 'Cost'}");
		ok("set_cpt", "{'node': 'Sick', 'probabilities': [0.5, 0.5]}");
		ok("set_cpt", "{'node': 'Reaction', 'rows': [{'given': {'Drug': 'yes'}, 'probabilities': [0.5, 0.5]},"
				+ "{'given': {'Drug': 'no'}, 'probabilities': [0, 1]}, {'given': {'Drug': 'half'}, 'probabilities': [0.2, 0.8]}]}");
		JSONArray rows = new JSONArray();
		for (String drug : new String[] { "yes", "no", "half" }) {
			rows.put(new JSONObject("{'given': {'Drug': '" + drug + "', 'Sick': 'yes'}, 'probabilities': [-50]}"));
			rows.put(new JSONObject("{'given': {'Drug': '" + drug + "', 'Sick': 'no'}, 'probabilities': [-10]}"));
		}
		ok("set_cpt", new JSONObject().put("node", "Cost").put("rows", rows).toString());

		JSONObject drug = expectedUtilities().getJSONObject("Drug");
		assertEquals("[-30,-30,-30]", drug.getJSONArray("expectedUtilities").toString());
		assertEquals(0, drug.getJSONArray("impossible").length());

		ok("set_evidence", "{'evidence': {'Reaction': 'seen'}}");
		drug = expectedUtilities().getJSONObject("Drug");
		assertEquals("[-30,null,-30]", drug.getJSONArray("expectedUtilities").toString());
		assertEquals("[\"no\"]", drug.getJSONArray("impossible").toString());
		assertEquals("yes", drug.getString("best"));
		ActionResult result = actions.run(session, "expected_utilities", null);
		assertTrue(result.getSummary(), result.getSummary().startsWith(
				"Equally good best options for Drug: yes, half. Impossible with this evidence, so without an expected utility: Drug = no."));

		ok("remove_edge", "{'from': 'Drug', 'to': 'Reaction'}");
		ok("add_edge", "{'from': 'Drug', 'to': 'Reaction'}");
		ok("set_cpt", "{'node': 'Reaction', 'rows': [{'given': {'Drug': 'yes'}, 'probabilities': [0, 1]},"
				+ "{'given': {'Drug': 'no'}, 'probabilities': [0, 1]}, {'given': {'Drug': 'half'}, 'probabilities': [0.2, 0.8]}]}");
		result = actions.run(session, "expected_utilities", null);
		assertTrue(result.getSummary(), result.getSummary().startsWith("Only option left for Drug: half. "
				+ "Impossible with this evidence, so without an expected utility: Drug = yes, Drug = no."));
	}

	/** A utility that has no connection to the only decision counts for every option. Core 4.52.0 left it out, and gave 0 and 0 (#3491). */
	@Test
	public void aUtilityWithNoConnectionToTheDecision() {
		ok("new_network", "{'name': 'Drug'}");
		ok("add_node", "{'name': 'Drug', 'type': 'decision', 'states': ['give', 'wait']}");
		ok("add_node", "{'name': 'Sick', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Cost', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Sick', 'to': 'Cost'}");
		ok("set_cpt", "{'node': 'Sick', 'probabilities': [0.5, 0.5]}");
		ok("set_cpt", "{'node': 'Cost', 'rows': [{'given': {'Sick': 'yes'}, 'probabilities': [-50]},"
				+ "{'given': {'Sick': 'no'}, 'probabilities': [-10]}]}");
		assertDrug(null, -30, -30);

		// a second utility depends on the decision: both count
		ok("add_node", "{'name': 'Price', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Drug', 'to': 'Price'}");
		ok("set_cpt", "{'node': 'Price', 'probabilities': [-5, 0]}");
		assertDrug(null, -35, -30);
		assertDrug("{'evidence': {'Sick': 'yes'}}", -55, -50);
	}

	private void assertDrug(String arguments, double give, double wait) {
		JSONArray values = ok("expected_utilities", arguments).getJSONArray("decisions").getJSONObject(0).getJSONArray("expectedUtilities");
		assertEquals(give, values.getDouble(0), 1e-4);
		assertEquals(wait, values.getDouble(1), 1e-4);
	}
}
