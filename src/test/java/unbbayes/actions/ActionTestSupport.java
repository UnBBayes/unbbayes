package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Helpers shared by the action layer's tests (issue #486): run an action and expect success or
 * a given error code, and build the textbook disease-test network.
 */
abstract class ActionTestSupport {

	/** Every test uses the standard registry. */
	protected final ActionRegistry actions = ActionRegistry.standard();
	/** A fresh session per test. */
	protected final NetworkSession session = new NetworkSession();

	/** Parses JSON written with single quotes, to keep test arguments short. */
	protected static JSONObject json(String singleQuoted) {
		return new JSONObject(singleQuoted.replace('\'', '"'));
	}

	/** Runs an action and fails the test if it did not succeed. */
	protected JSONObject ok(String action, String args) {
		ActionResult result = actions.run(session, action, args == null ? null : json(args));
		assertTrue(action + " failed: " + result, result.isOk());
		return result.getData();
	}

	/** Runs an action and checks it failed with {@code code}; returns the error. */
	protected ActionException fails(String code, String action, String args) {
		ActionResult result = actions.run(session, action, args == null ? null : json(args));
		assertFalse(action + " should have failed: " + result, result.isOk());
		assertEquals(result.toString(), code, result.getError().getCode());
		return result.getError();
	}

	/**
	 * The disease-test example: P(Disease = yes) = 0.01, the test detects the disease 90% of the
	 * time and gives a false positive 5% of the time. P(Disease = yes | Test = positive) =
	 * 0.009 / (0.009 + 0.0495) = 0.153846...
	 */
	protected void buildDiseaseTest() {
		ok("new_network", "{'name': 'DiseaseTest'}");
		ok("add_node", "{'name': 'Disease', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Test', 'states': ['positive', 'negative']}");
		ok("add_edge", "{'from': 'Disease', 'to': 'Test'}");
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99]}");
		ok("set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
	}

	/** The posterior probabilities of {@code node} in a query result. */
	protected static double[] posterior(JSONObject query, String node) {
		JSONArray posteriors = query.getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject entry = posteriors.getJSONObject(i);
			if (entry.getString("node").equals(node)) {
				JSONArray values = entry.getJSONArray("probabilities");
				double[] ret = new double[values.length()];
				for (int s = 0; s < ret.length; s++) {
					ret[s] = values.getDouble(s);
				}
				return ret;
			}
		}
		throw new AssertionError("no posterior for " + node + " in " + query);
	}
}
