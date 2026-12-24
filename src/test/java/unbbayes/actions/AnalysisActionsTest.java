package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of d_separated and expected_utilities (issue #486), with the values the MCP prototype's
 * tests (#186) checked against the GUI.
 */
public class AnalysisActionsTest extends ActionTestSupport {

	private void open(String path) {
		ok("open_network", "{'path': '" + new File(path).getAbsolutePath() + "'}");
	}

	/** asia: A and S are d-separated with no evidence, and not given their common effect E. */
	@Test
	public void dSeparationOnAsia() {
		open("examples/bn/net/asia.net");
		JSONObject r = ok("d_separated", "{'x': ['A'], 'y': ['S']}");
		assertTrue(r.getBoolean("dSeparated"));
		assertEquals(new JSONArray("[\"B\",\"S\",\"L\"]").toString(), r.getJSONArray("dSeparatedFromX").toString());
		assertFalse(ok("d_separated", "{'x': 'A', 'y': 'S', 'z': ['E']}").getBoolean("dSeparated"));
		assertTrue(ok("d_separated", "{'x': ['A']}").isNull("dSeparated"));
		fails(ActionException.INVALID_ARGUMENTS, "d_separated", "{'x': ['A'], 'z': ['A']}");
		fails(ActionException.UNKNOWN_NODE, "d_separated", "{'x': ['Nope']}");
		// lists sent as text, as llama3.2 did in the first live run (issue #651)
		JSONObject asText = new JSONObject().put("x", "['A']").put("y", "['S']").put("z", "[]");
		ActionResult result = actions.run(session, "d_separated", asText);
		assertTrue(result.toString(), result.isOk());
		assertTrue(result.getData().getBoolean("dSeparated"));
	}

	/** Explaining away on a built network: two causes become dependent given the effect. */
	@Test
	public void explainingAway() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'Rain', 'states': ['y', 'n']}");
		ok("add_node", "{'name': 'Sprinkler', 'states': ['y', 'n']}");
		ok("add_node", "{'name': 'Wet', 'states': ['y', 'n']}");
		ok("add_edge", "{'from': 'Rain', 'to': 'Wet'}");
		ok("add_edge", "{'from': 'Sprinkler', 'to': 'Wet'}");
		assertTrue(ok("d_separated", "{'x': 'Rain', 'y': 'Sprinkler'}").getBoolean("dSeparated"));
		assertFalse(ok("d_separated", "{'x': 'Rain', 'y': 'Sprinkler', 'z': 'Wet'}").getBoolean("dSeparated"));
	}

	/** car_buyer: the expected utilities the GUI shows (28, 32.6, 32.87, 42.8 for D1). */
	@Test
	public void expectedUtilitiesOfCarBuyer() {
		open("examples/bn/net/car_buyer.net");
		JSONObject r = ok("expected_utilities", null);
		JSONObject d1 = decision(r, "D1");
		JSONArray eu = d1.getJSONArray("expectedUtilities");
		assertEquals(28, eu.getDouble(0), 1e-4);
		assertEquals(32.6, eu.getDouble(1), 1e-4);
		assertEquals(32.866722, eu.getDouble(2), 1e-4);
		assertEquals(42.8, eu.getDouble(3), 1e-4);
		assertEquals("transmission", d1.getString("best"));
		assertFalse(d1.getBoolean("fixedByEvidence"));
		assertEquals("buy", decision(r, "D3").getString("best"));
		// fixing a decision
		JSONObject fixed = decision(ok("expected_utilities", "{'evidence': {'D1': 'steering'}}"), "D1");
		assertTrue(fixed.getBoolean("fixedByEvidence"));
		assertEquals("steering", fixed.getString("best"));
		// ruling one out: the others keep their numbers (#3675)
		JSONObject without = decision(ok("expected_utilities", "{'evidence': {'D1': {'not': 'steering'}}}"), "D1");
		assertFalse(without.getBoolean("fixedByEvidence"));
		assertEquals("[\"steering\"]", without.getJSONArray("impossible").toString());
		for (int i = 0; i < eu.length(); i++) {
			if ("steering".equals(d1.getJSONArray("options").getString(i))) {
				assertTrue(without.getJSONArray("expectedUtilities").isNull(i));
			} else {
				assertEquals(eu.getDouble(i), without.getJSONArray("expectedUtilities").getDouble(i), 1e-4);
			}
		}
		assertEquals("transmission", without.getString("best"));
		fails(ActionException.INVALID_EVIDENCE, "expected_utilities", "{'evidence': {'D1': {'likelihood': [1, 1, 1, 0.5]}}}");
		// query on an influence diagram reports P(evidence) too (#936)
		JSONObject q = ok("query", "{'evidence': {'C7': 'peach'}}");
		assertFalse(q.isNull("probabilityOfEvidence"));
	}

	/** A plain Bayesian network has no decisions. */
	@Test
	public void notAnInfluenceDiagram() {
		buildDiseaseTest();
		fails(ActionException.UNSUPPORTED_NODE, "expected_utilities", null);
	}

	private static JSONObject decision(JSONObject result, String name) {
		JSONArray decisions = result.getJSONArray("decisions");
		for (int i = 0; i < decisions.length(); i++) {
			if (decisions.getJSONObject(i).getString("node").equals(name)) {
				return decisions.getJSONObject(i);
			}
		}
		throw new AssertionError(name);
	}
}
