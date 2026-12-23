package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/**
 * The {@code bounds} action (#2589, C4 of the interval answers): the known-answer example of the design note
 * ({@code docs/design/interval-answers.md}, section "Known-answer example"), the summary a reader quotes, and the
 * refusals it shares with the desktop display through {@link IntervalBounds#answer}.
 */
public class BoundsTest extends ActionTestSupport {

	/** The design note's reporting precision (D6: float tables). */
	private static final double EPS = 1e-6;

	/**
	 * The disease and test of the design note: prevalence in [0.005, 0.02], sensitivity in [0.85, 0.95] and
	 * false-positive rate in [0.03, 0.08], each range on the first state ("yes", "positive") of its row.
	 */
	static final String[][] KNOWN_ANSWER = {
			{ "set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'literature', "
					+ "'reference': 'doi:10.1/prev', 'range': [0.005, 0.02]}" },
			{ "set_cpt", "{'node': 'Test', 'source': 'literature', 'reference': 'doi:10.1/test', 'rows': ["
					+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'range': [0.85, 0.95]},"
					+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95], 'range': [0.03, 0.08]}]}" } };

	private void knownAnswer() {
		buildDiseaseTest();
		for (String[] call : KNOWN_ANSWER) {
			ok(call[0], call[1]);
		}
	}

	/**
	 * P(Disease = yes | Test = positive) lies in [0.050686, 0.392562]: Bayes' rule at two corners of the ranges,
	 * and the oracle's 0.0506857483602 and 0.3925619834711. Eight corners, so the method is exact.
	 */
	@Test
	public void theKnownAnswerExample() {
		knownAnswer();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		JSONObject data = ok("bounds", "{'node': 'Disease'}");
		assertEquals(0.0506857483602, data.getJSONArray("lower").getDouble(0), EPS);
		assertEquals(0.3925619834711, data.getJSONArray("upper").getDouble(0), EPS);
		// the other state is the complement
		assertEquals(1 - 0.3925619834711, data.getJSONArray("lower").getDouble(1), EPS);
		assertEquals(1 - 0.0506857483602, data.getJSONArray("upper").getDouble(1), EPS);
		assertEquals("exact", data.getString("method"));
		assertEquals(8, data.getLong("vertexCombinations"));
		assertEquals(0, data.getInt("rowsDropped"));
		assertEquals(2, data.getJSONArray("tablesUsed").length());
		assertEquals("positive", data.getJSONObject("evidence").getString("Test"));
	}

	/** The summary quotes the first state's interval, the evidence and the method. */
	@Test
	public void theSummaryNamesTheIntervalTheEvidenceAndTheMethod() {
		knownAnswer();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		ActionResult result = actions.run(session, "bounds", json("{'node': 'Disease'}"));
		assertTrue(result.toString(), result.isOk());
		assertEquals("Disease = yes: between 0.0507 and 0.393 given Test = positive (exact; 2 tables' ranges used)",
				result.getSummary());
		assertFalse("bounds changes nothing", result.isUndoable());
	}

	/** With no range anywhere, the answer is the ordinary posterior, and the summary says so. */
	@Test
	public void withNoRangesTheSummarySaysItIsTheOrdinaryProbability() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99]}");
		ok("set_cpt", "{'node': 'Test', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		ActionResult result = actions.run(session, "bounds", json("{'node': 'Disease'}"));
		assertTrue(result.toString(), result.isOk());
		JSONObject data = result.getData();
		double p = 0.01 * 0.9 / (0.01 * 0.9 + 0.99 * 0.05);
		assertEquals(p, data.getJSONArray("lower").getDouble(0), EPS);
		assertEquals(p, data.getJSONArray("upper").getDouble(0), EPS);
		assertTrue(result.getSummary(), result.getSummary().startsWith("Disease = yes: 0.154 given Test = positive"));
		assertTrue(result.getSummary(), result.getSummary().contains("ordinary probability"));
	}

	/** A likelihood finding is refused with the same code the desktop display gets. */
	@Test
	public void aSoftFindingIsRefused() {
		knownAnswer();
		ok("set_evidence", "{'evidence': {'Test': {'likelihood': [0.8, 0.2]}}}");
		ActionException refused = fails("bounds_finding_not_hard", "bounds", "{'node': 'Disease'}");
		assertTrue(refused.getMessage(), refused.getMessage().contains("Test"));
	}

	/** The node argument is required, and must name a chance node. */
	@Test
	public void theNodeIsRequired() {
		knownAnswer();
		fails(ActionException.INVALID_ARGUMENTS, "bounds", "{}");
	}
}
