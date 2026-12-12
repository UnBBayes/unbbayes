package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * The medical base-rate demo (#741) as a test: the published textbook answers, computed through
 * the MCP tools. Each case builds Disease, Test1 and Test2 (the tests independent given the
 * disease, the assumption the demo states) with {@code new_network}, {@code add_node},
 * {@code add_edge} and {@code set_cpt}, then asks {@code query} for the chance of disease after
 * one positive test, after two, and under other base rates. The expected values are Bayes' rule
 * written out by hand in {@link #posterior(double, double, double, int)}, so the test fails if
 * the engine and the textbook ever disagree; the published figures are checked against the same
 * numbers within the rounding the sources use. The same scenarios run end to end, with sources
 * and the safety text, in {@code mcp/eval/demo_medical.py}.
 */
public class MedicalDemoTest {

	/** The engine stores floats, so a posterior is exact to about 1e-7; this leaves room. */
	private static final double ENGINE = 1e-5;

	private final McpTools tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));

	/** Eddy (1982): 1% prevalence, 80% sensitivity, 9.6% false positives; the textbook says about 7.7%. */
	@Test
	public void testEddyMammography() throws Exception {
		build(0.01, 0.80, 0.096);
		double one = chanceOfDisease("Test1");
		assertEquals(posterior(0.01, 0.80, 0.096, 1), one, ENGINE);
		assertEquals("published: about 7.7%", 0.077, one, 0.002);
		double two = chanceOfDisease("Test1", "Test2");
		assertEquals(posterior(0.01, 0.80, 0.096, 2), two, ENGINE);
		assertEquals("a second positive: about 41%", 0.41, two, 0.005);
		// what-ifs: only the base rate changes
		setPrevalence(0.005);
		assertEquals(posterior(0.005, 0.80, 0.096, 1), chanceOfDisease("Test1"), ENGINE);
		setPrevalence(0.02);
		assertEquals(posterior(0.02, 0.80, 0.096, 1), chanceOfDisease("Test1"), ENGINE);
	}

	/** Gigerenzer et al. (2007): 1%, 90%, 9%; the answer is "about 1 in 10". */
	@Test
	public void testGigerenzerNaturalFrequencies() throws Exception {
		build(0.01, 0.90, 0.09);
		double one = chanceOfDisease("Test1");
		assertEquals(posterior(0.01, 0.90, 0.09, 1), one, ENGINE);
		assertEquals("published: about 1 in 10", 0.10, one, 0.01);
	}

	/** BCSC digital mammography (sensitivity 86.9%, specificity 88.9%) at an illustrative 0.5% risk. */
	@Test
	public void testBcscSensitivitySpecificity() throws Exception {
		build(0.005, 0.869, 1 - 0.889);
		assertEquals(posterior(0.005, 0.869, 1 - 0.889, 1), chanceOfDisease("Test1"), ENGINE);
	}

	/** Cochrane rapid antigen tests (2025): sensitivity 55.0%, specificity 99.5%; at 0.5% about 60% of positives are false. */
	@Test
	public void testCochraneAntigen() throws Exception {
		build(0.005, 0.55, 1 - 0.995);
		double one = chanceOfDisease("Test1");
		assertEquals(posterior(0.005, 0.55, 1 - 0.995, 1), one, ENGINE);
		assertEquals("published: about 60% of positives are false", 0.60, 1 - one, 0.05);
	}

	/** Bayes' rule by hand: P(disease | n positive tests) with the tests independent given the disease. */
	static double posterior(double prevalence, double sensitivity, double falsePositive, int positives) {
		double sick = prevalence * Math.pow(sensitivity, positives);
		double well = (1 - prevalence) * Math.pow(falsePositive, positives);
		return sick / (sick + well);
	}

	/** Builds Disease -> Test1 and Disease -> Test2 through the tools. */
	private void build(double prevalence, double sensitivity, double falsePositive) {
		ok(tools.call("new_network", new JSONObject().put("name", "MedicalDemo")));
		ok(tools.call("add_node", new JSONObject().put("name", "Disease").put("states", new JSONArray().put("yes").put("no"))));
		for (String test : new String[] { "Test1", "Test2" }) {
			ok(tools.call("add_node", new JSONObject().put("name", test).put("states", new JSONArray().put("positive").put("negative"))));
			ok(tools.call("add_edge", new JSONObject().put("from", "Disease").put("to", test)));
			JSONArray rows = new JSONArray()
					.put(row("yes", sensitivity))
					.put(row("no", falsePositive));
			ok(tools.call("set_cpt", new JSONObject().put("node", test).put("rows", rows)));
		}
		setPrevalence(prevalence);
	}

	/** One CPT row: given the disease state, P(positive) and P(negative). */
	private static JSONObject row(String disease, double pPositive) {
		return new JSONObject().put("given", new JSONObject().put("Disease", disease))
				.put("probabilities", new JSONArray().put(pPositive).put(1 - pPositive));
	}

	private void setPrevalence(double prevalence) {
		ok(tools.call("set_cpt", new JSONObject().put("node", "Disease")
				.put("probabilities", new JSONArray().put(prevalence).put(1 - prevalence))));
	}

	/** P(Disease = yes) with each named test positive. */
	private double chanceOfDisease(String... positiveTests) {
		JSONObject evidence = new JSONObject();
		for (String test : positiveTests) {
			evidence.put(test, "positive");
		}
		ok(tools.call("clear_evidence", new JSONObject()));
		ok(tools.call("set_evidence", new JSONObject().put("evidence", evidence)));
		JSONObject query = tools.call("query", new JSONObject().put("targets", new JSONArray().put("Disease")));
		ok(query);
		JSONArray posteriors = query.getJSONObject("data").getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			if ("Disease".equals(posteriors.getJSONObject(i).getString("node"))) {
				return posteriors.getJSONObject(i).getJSONArray("probabilities").getDouble(0);
			}
		}
		throw new AssertionError("no posterior for Disease in " + query);
	}

	private static void ok(JSONObject result) {
		assertTrue(result.toString(), result.getBoolean("ok"));
	}
}
