package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * How {@link MebnExampleGoldenTest} compares two answers (#2851): a scale factor that a core version leaves does not count, and
 * dividing by the sum hides neither a changed answer nor a wrong sum.
 */
public class GoldenCompareTest {

	private static final double[] STORED = { 0.2, 0.3, 0.5 };

	/** The case the issue is about: one core leaves a sum of 1.000002, the next rescales it to 1. */
	@Test
	public void aScaleFactorIsNotADifference() {
		MebnExampleGoldenTest.compare(result(0.4000008, 0.6000012), result(0.4, 0.6));
		MebnExampleGoldenTest.compare(result(0.4, 0.6), result(0.4000008, 0.6000012));
	}

	@Test
	public void aChangedAnswerWithTheRightSumFails() {
		assertFails(result(0.200002, 0.299998, 0.5), "P(s0)");
		assertFails(result(0.3, 0.2, 0.5), "P(s0)");
	}

	/** The states' ratios are right, so only the check of the sum can see it. */
	@Test
	public void aWrongSumFails() {
		assertFails(result(0.2 * 1.0001, 0.3 * 1.0001, 0.5 * 1.0001), "sums to 1.0001");
		assertFails(result(0.1, 0.15, 0.25), "sums to 0.5");
		assertFails(result(0, 0, 0), "sums to 0.0");
	}

	@Test
	public void aMissingProbabilityFails() {
		assertFails(result(0.4, 0.6).put("answers", answers(3, 0.4, 0.6)), "number of probabilities");
	}

	private static void assertFails(JSONObject actual, String message) {
		String failure = null;
		try {
			MebnExampleGoldenTest.compare(result(STORED), actual);
		} catch (AssertionError e) {
			failure = e.getMessage();
		}
		assertTrue("expected a failure with \"" + message + "\", got: " + failure, failure != null && failure.contains(message));
	}

	private static JSONObject result(double... marginals) {
		return new JSONObject().put("id", "case").put("model", "model.ubf").put("kb", JSONObject.NULL)
				.put("answers", answers(marginals.length, marginals));
	}

	private static JSONArray answers(int states, double... marginals) {
		JSONArray names = new JSONArray();
		for (int i = 0; i < states; i++) {
			names.put("s" + i);
		}
		JSONArray values = new JSONArray();
		for (double m : marginals) {
			values.put(m);
		}
		return new JSONArray().put(new JSONObject().put("node", "Node").put("args", new JSONArray()).put("ssbnNodes", 1)
				.put("states", names).put("marginals", values));
	}
}
