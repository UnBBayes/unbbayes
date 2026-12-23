package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;

/**
 * The wiring of the interval answers (#2588, C3): the bounds use the session's current findings, so setting a
 * finding changes them, and a finding they cannot use is refused instead of skipped. This is the Uber TL's
 * acceptance criterion from the #2660 review.
 */
public class IntervalBoundsTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	private void rangedDiseaseTest() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'literature', "
				+ "'reference': 'doi:10.1/prev', 'range': [0.005, 0.02]}");
		ok("set_cpt", "{'node': 'Test', 'source': 'llm', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'source': 'literature', "
				+ "'reference': 'doi:10.1000/182', 'range': [0.85, 0.95]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
	}

	/** Setting a finding changes the bounds: with no finding they are the prior range, with a positive test they move up. */
	@Test
	public void settingAFindingChangesTheBounds() throws Exception {
		rangedDiseaseTest();
		JSONObject before = IntervalBounds.answer(session, "Disease");
		assertEquals(0.005, before.getJSONArray("lower").getDouble(0), 1e-4);
		assertEquals(0.02, before.getJSONArray("upper").getDouble(0), 1e-4);
		assertEquals(0, before.getJSONObject("evidence").length());

		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		JSONObject after = IntervalBounds.answer(session, "Disease");
		assertTrue(after.toString(), after.getJSONArray("lower").getDouble(0) > before.getJSONArray("upper").getDouble(0));
		// around P(Disease | positive) = 0.1538 for the point tables
		assertTrue(after.toString(), after.getJSONArray("lower").getDouble(0) < 0.1538
				&& after.getJSONArray("upper").getDouble(0) > 0.1538);
		assertEquals("positive", after.getJSONObject("evidence").getString("Test"));

		ok("clear_evidence", "{}");
		JSONObject cleared = IntervalBounds.answer(session, "Disease");
		assertEquals(before.getJSONArray("lower").getDouble(0), cleared.getJSONArray("lower").getDouble(0), EPS);
		assertEquals(before.getJSONArray("upper").getDouble(0), cleared.getJSONArray("upper").getDouble(0), EPS);
	}

	/** The answer carries the provenance report, so a reader sees which tables the numbers rest on. */
	@Test
	public void theAnswerNamesTheTablesItUsed() throws Exception {
		rangedDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		JSONObject answer = IntervalBounds.answer(session, "Disease");
		assertEquals(answer.toString(), 2, answer.getJSONArray("tablesUsed").length());
		assertEquals(answer.toString(), 0, answer.getJSONArray("tablesAsPoints").length());
	}

	/** A finding that is not "node is in state S" is refused with its name, never skipped. */
	@Test
	public void aFindingTheBoundsCannotUseIsRefused() throws Exception {
		rangedDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': {'likelihood': [0.8, 0.2]}}}");
		try {
			IntervalBounds.answer(session, "Disease");
			fail("a likelihood finding must be refused");
		} catch (ActionException refused) {
			assertEquals("bounds_finding_not_hard", refused.getCode());
			assertTrue(refused.getMessage(), refused.getMessage().contains("Test"));
		}
	}

	/** A node that is not a chance node, or does not exist, is an action error. */
	@Test
	public void anUnknownNodeIsAnActionError() {
		rangedDiseaseTest();
		try {
			IntervalBounds.answer(session, "Nope");
			fail();
		} catch (ActionException expected) {
			// the same error every action gives for an unknown node
		}
	}
}
