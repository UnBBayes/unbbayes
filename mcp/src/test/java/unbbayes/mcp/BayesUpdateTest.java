package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

/**
 * {@code bayes_update} (issue #1494): the mammogram question in one call. Every expected number is
 * Bayes' rule written out here; the tool's own number comes from the junction tree.
 */
public class BayesUpdateTest {

	/** Rounding of the tool's doubles (they travel as floats through the core's tables). */
	private static final double EPS = 1e-6;

	private McpTools tools;

	@Before
	public void setUp() {
		tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));
	}

	private static JSONObject result(String result, double sensitivity, double falsePositiveRate) {
		return new JSONObject().put("sensitivity", sensitivity).put("false_positive_rate", falsePositiveRate)
				.put("result", result);
	}

	private JSONObject call(double prior, JSONObject... results) {
		JSONArray list = new JSONArray();
		for (JSONObject r : results) {
			list.put(r);
		}
		return tools.call("bayes_update", new JSONObject().put("prior", prior).put("results", list));
	}

	/** P(H | results) by Bayes' rule, for independent tests given H. */
	private static double bayes(double prior, double[][] testsAndPositive) {
		double h = prior;
		double notH = 1 - prior;
		for (double[] t : testsAndPositive) {
			boolean positive = t[2] == 1;
			h *= positive ? t[0] : 1 - t[0];
			notH *= positive ? t[1] : 1 - t[1];
		}
		return h / (h + notH);
	}

	/** The issue's case: 1% base rate, 80% sensitivity, 9.6% false positives, one positive: about 7.8%. */
	@Test
	public void mammogramOnePositive() {
		JSONObject r = call(0.01, result("positive", 0.8, 0.096));
		assertTrue(r.toString(), r.getBoolean("ok"));
		JSONObject data = r.getJSONObject("data");
		assertEquals(bayes(0.01, new double[][] {{0.8, 0.096, 1}}), data.getDouble("posterior"), EPS);
		assertEquals(0.0776, data.getDouble("posterior"), 5e-4);
		assertEquals(1, data.getJSONArray("steps").length());
		// P(positive) = 0.01 * 0.8 + 0.99 * 0.096
		assertEquals(0.01 * 0.8 + 0.99 * 0.096, data.getDouble("probabilityOfEvidence"), EPS);
	}

	/** A second independent positive: the posterior after each result is reported, the last is the answer. */
	@Test
	public void twoPositivesInARow() {
		JSONObject r = call(0.01, result("positive", 0.8, 0.096), result("positive", 0.8, 0.096));
		assertTrue(r.toString(), r.getBoolean("ok"));
		JSONObject data = r.getJSONObject("data");
		JSONArray steps = data.getJSONArray("steps");
		assertEquals(2, steps.length());
		assertEquals(bayes(0.01, new double[][] {{0.8, 0.096, 1}}), steps.getJSONObject(0).getDouble("posterior"), EPS);
		assertEquals(bayes(0.01, new double[][] {{0.8, 0.096, 1}, {0.8, 0.096, 1}}),
				steps.getJSONObject(1).getDouble("posterior"), EPS);
		assertEquals(0.412, data.getDouble("posterior"), 1e-3);
		assertEquals(steps.getJSONObject(1).getDouble("posterior"), data.getDouble("posterior"), 0);
	}

	/** A negative result lowers the probability; names and a mix of results work. */
	@Test
	public void negativeResultAndNames() {
		JSONObject first = result("negative", 0.8, 0.096).put("name", "Mammogram");
		JSONObject second = result("positive", 0.9, 0.2).put("name", "Ultrasound");
		JSONObject r = tools.call("bayes_update", new JSONObject().put("prior", 0.01).put("hypothesis", "Cancer")
				.put("results", new JSONArray().put(first).put(second)));
		assertTrue(r.toString(), r.getBoolean("ok"));
		JSONObject data = r.getJSONObject("data");
		assertEquals("Cancer", data.getString("hypothesis"));
		assertEquals(bayes(0.01, new double[][] {{0.8, 0.096, 0}}),
				data.getJSONArray("steps").getJSONObject(0).getDouble("posterior"), EPS);
		assertEquals(bayes(0.01, new double[][] {{0.8, 0.096, 0}, {0.9, 0.2, 1}}), data.getDouble("posterior"), EPS);
		assertEquals("Mammogram", data.getJSONArray("steps").getJSONObject(0).getString("test"));
		assertEquals("negative", data.getJSONArray("steps").getJSONObject(0).getString("result"));
	}

	/** The result says where the number came from, what it assumes, and quotes it in the summary. */
	@Test
	public void sayingWhereTheNumberCameFrom() {
		JSONObject r = call(0.01, result("positive", 0.8, 0.096));
		assertTrue(r.getString("summary").contains("UnBBayes exact inference"));
		assertTrue(r.getString("summary"), r.getString("summary").contains("7.7")); // 7.76% to 4 digits
		JSONObject data = r.getJSONObject("data");
		assertTrue(data.getString("source").contains("UnBBayes"));
		assertTrue(data.getString("assumption").contains("independent"));
	}

	/** It starts a network session: the id comes back and the findings are in it, so the model can go on. */
	@Test
	public void leavesANetworkToGoOnWith() {
		JSONObject r = call(0.01, result("positive", 0.8, 0.096));
		String id = r.getString("network");
		assertNotNull(id);
		JSONObject query = tools.call("query", new JSONObject().put("network", id));
		assertTrue(query.toString(), query.getBoolean("ok"));
		assertEquals(r.getJSONObject("data").getDouble("posterior"), posterior(query, "Hypothesis"), EPS);
		// and another call starts another network
		assertFalse(id.equals(call(0.5, result("negative", 0.9, 0.1)).getString("network")));
	}

	private static double posterior(JSONObject query, String node) {
		JSONArray posteriors = query.getJSONObject("data").getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			if (node.equals(posteriors.getJSONObject(i).getString("node"))) {
				return posteriors.getJSONObject(i).getJSONArray("probabilities").getDouble(0);
			}
		}
		throw new AssertionError(node);
	}

	/** A missing number is an error that says which one; nothing is assumed. */
	@Test
	public void missingNumbersAreRefused() {
		JSONObject noPrior = tools.call("bayes_update",
				new JSONObject().put("results", new JSONArray().put(result("positive", 0.8, 0.096))));
		assertFalse(noPrior.getBoolean("ok"));
		assertTrue(noPrior.toString(), noPrior.getJSONObject("error").getString("message").contains("prior is missing"));

		JSONObject noResults = tools.call("bayes_update", new JSONObject().put("prior", 0.01));
		assertFalse(noResults.getBoolean("ok"));
		assertTrue(noResults.getJSONObject("error").getString("message").contains("results is missing"));

		JSONObject noFalseRate = tools.call("bayes_update", new JSONObject().put("prior", 0.01).put("results",
				new JSONArray().put(new JSONObject().put("sensitivity", 0.8).put("result", "positive"))));
		assertFalse(noFalseRate.getBoolean("ok"));
		assertTrue(noFalseRate.getJSONObject("error").getString("message").contains("results[0].false_positive_rate"));

		JSONObject noSensitivity = tools.call("bayes_update", new JSONObject().put("prior", 0.01).put("results",
				new JSONArray().put(new JSONObject().put("false_positive_rate", 0.1).put("result", "positive"))));
		assertTrue(noSensitivity.getJSONObject("error").getString("message").contains("results[0].sensitivity"));

		JSONObject noResult = tools.call("bayes_update", new JSONObject().put("prior", 0.01).put("results",
				new JSONArray().put(new JSONObject().put("sensitivity", 0.8).put("false_positive_rate", 0.1))));
		assertTrue(noResult.getJSONObject("error").getString("message").contains("results[0].result"));
		// and no network was left open by any of them
		assertTrue(tools.openIds().toString(), tools.openIds().isEmpty());
	}

	/** Probabilities outside [0, 1], the wrong type, a bad result word, bad and repeated names. */
	@Test
	public void invalidValuesAreRefused() {
		assertRefused(call(1.5, result("positive", 0.8, 0.096)), "prior is 1.5");
		assertRefused(call(-0.1, result("positive", 0.8, 0.096)), "prior is -0.1");
		assertRefused(call(0.01, result("positive", 80, 0.096)), "results[0].sensitivity is 80.0");
		assertRefused(call(0.01, result("positive", 0.8, -0.2)), "results[0].false_positive_rate");
		assertRefused(call(0.01, result("maybe", 0.8, 0.096)), "results[0].result");
		assertRefused(call(0.01, result("positive", 0.8, 0.096).put("name", "bad name")), "not a valid name");
		assertRefused(tools.call("bayes_update", new JSONObject().put("prior", 0.01).put("hypothesis", "Hypothesis")
				.put("results", new JSONArray().put(result("positive", 0.8, 0.096).put("name", "Hypothesis")))),
				"already used");
		assertRefused(call(0.01, result("positive", 0.8, 0.096).put("name", "A"),
				result("positive", 0.8, 0.096).put("name", "A")), "already used");
		assertRefused(tools.call("bayes_update", new JSONObject().put("prior", "high").put("results",
				new JSONArray().put(result("positive", 0.8, 0.096)))), "prior");
		assertRefused(tools.call("bayes_update", new JSONObject().put("prior", 0.01).put("extra", 1).put("results",
				new JSONArray().put(result("positive", 0.8, 0.096)))), "extra");
		assertTrue(tools.openIds().toString(), tools.openIds().isEmpty());
	}

	/** One call takes at most 20 results: the work grows with the square of the list. */
	@Test
	public void tooManyResultsAreRefused() {
		JSONObject[] many = new JSONObject[BayesUpdate.MAX_RESULTS + 1];
		for (int i = 0; i < many.length; i++) {
			many[i] = result("positive", 0.8, 0.096);
		}
		assertRefused(call(0.01, many), "at most 20");
		JSONObject[] enough = new JSONObject[BayesUpdate.MAX_RESULTS];
		for (int i = 0; i < enough.length; i++) {
			enough[i] = result("positive", 0.8, 0.096);
		}
		assertTrue(call(0.01, enough).getBoolean("ok"));
		// a default name collides with an explicit one
		assertRefused(call(0.01, result("positive", 0.8, 0.096), result("positive", 0.8, 0.096).put("name", "Test1")),
				"default name");
	}

	/** Evidence that cannot happen (a test that never fires, yet fired) is refused, not answered with NaN. */
	@Test
	public void impossibleResultIsRefused() {
		JSONObject r = call(0.01, result("positive", 0, 0));
		assertFalse(r.toString(), r.getBoolean("ok"));
		assertTrue(tools.openIds().isEmpty());
	}

	/** A certain test (sensitivity 1, no false alarms) gives certainty. */
	@Test
	public void perfectTest() {
		JSONObject r = call(0.01, result("positive", 1, 0));
		assertTrue(r.toString(), r.getBoolean("ok"));
		assertEquals(1.0, r.getJSONObject("data").getDouble("posterior"), EPS);
	}

	/** The tool is listed with its schema, starts a network (no network argument), and --read-only keeps it. */
	@Test
	public void listedWithItsSchema() {
		JSONObject tool = null;
		JSONArray definitions = tools.definitions();
		for (int i = 0; i < definitions.length(); i++) {
			if ("bayes_update".equals(definitions.getJSONObject(i).getString("name"))) {
				tool = definitions.getJSONObject(i);
			}
		}
		assertNotNull("bayes_update is not listed", tool);
		JSONObject schema = tool.getJSONObject("inputSchema");
		assertEquals("[\"prior\",\"results\"]", schema.getJSONArray("required").toString());
		assertFalse(schema.getJSONObject("properties").has("network"));
		assertTrue(tool.getString("description").contains("Returns the new network's id"));
		assertTrue(tool.getString("description").contains("Always quote the numbers"));
		McpTools readOnly = Fixtures.tools(ServerConfig.of(Fixtures.root()).withReadOnly(true));
		assertTrue(readOnly.has("bayes_update"));
		assertTrue(readOnly.call("bayes_update", new JSONObject().put("prior", 0.01).put("results",
				new JSONArray().put(result("positive", 0.8, 0.096)))).getBoolean("ok"));
	}

	/** Inside a batch it is refused, like create_network: it starts a network of its own. */
	@Test
	public void notInsideABatch() {
		JSONObject start = tools.call("new_network", new JSONObject().put("name", "N"));
		assertTrue(start.toString(), start.getBoolean("ok"));
		JSONObject r = tools.call("batch", new JSONObject().put("actions", new JSONArray().put(new JSONObject()
				.put("action", "bayes_update").put("args", new JSONObject().put("prior", 0.01).put("results",
						new JSONArray().put(result("positive", 0.8, 0.096)))))));
		assertFalse(r.toString(), r.getBoolean("ok"));
	}

	private static void assertRefused(JSONObject r, String messagePart) {
		assertFalse(r.toString(), r.getBoolean("ok"));
		String message = r.getJSONObject("error").getString("message");
		assertTrue(message + " should contain " + messagePart, message.contains(messagePart));
	}
}
