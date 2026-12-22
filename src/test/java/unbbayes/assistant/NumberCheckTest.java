package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Tests {@link NumberCheck} (issue #488). */
public class NumberCheckTest {

	private static final List<String> TOOL = Collections
			.singletonList("{\"posteriors\":[{\"node\":\"Disease\",\"probabilities\":[0.15384615384615385,0.8461538461538461]}]}");

	@Test
	public void roundedProbabilitiesAndPercentagesAreSupported() {
		assertEquals(Collections.emptyList(),
				NumberCheck.unsupported("P(Disease = yes | positive) is 0.1538, about 15.4% or 15 %.", TOOL));
		assertEquals(Collections.emptyList(), NumberCheck.unsupported("cerca de 15,38%", TOOL));
		assertEquals(Collections.emptyList(), NumberCheck.unsupported("so no is 0.846", TOOL));
	}

	@Test
	public void complementsAreSupported() {
		// 1 - 0.01 = 0.99 is stated often; the prior was only given as 0.01
		assertEquals(Collections.emptyList(),
				NumberCheck.unsupported("P(no) = 0.99", Collections.singletonList("[0.01]")));
	}

	@Test
	public void inventedNumbersAreFlagged() {
		assertEquals(Arrays.asList("0.42", "37%"), NumberCheck.unsupported("It is 0.42, so 37% overall.", TOOL));
		// a rounding that is wrong at its own precision
		assertEquals(Collections.singletonList("0.16"), NumberCheck.unsupported("about 0.16", TOOL));
	}

	@Test
	public void wholeNumbersAndWordsAreIgnored() {
		assertEquals(Collections.emptyList(),
				NumberCheck.unsupported("The network has 2 nodes and 1 arc; see step 3 of chapter 12, v4.37.", TOOL));
	}

	@Test
	public void userNumbersCount() {
		assertEquals(Collections.emptyList(),
				NumberCheck.unsupported("With a prior of 0.3, ...", Collections.singletonList("use a prior of 30%")));
	}

	/** 0, 0.5 and 1 (0%, 50%, 100%) are reference points, not claims; 51% still needs a source. */
	@Test
	public void referencePointsAreAllowed() {
		java.util.List<String> none = java.util.Collections.<String>emptyList();
		assertTrue(NumberCheck.unsupported("so the probability stays below 50%.", none).isEmpty());
		assertTrue(NumberCheck.unsupported("0.5 would be a coin flip; 100% is certainty.", none).isEmpty());
		assertEquals(java.util.Arrays.asList("51%"), NumberCheck.unsupported("about 51%", none));
	}

	/**
	 * #1726: "prior 0.5" was passed as a reference point, but the query said 0.55. 0.5 is a claim
	 * here, and 0.55 rounds (half up) to 0.6, not 0.5.
	 */
	@Test
	public void aPriorOfHalfNeedsAQueryBehindIt() {
		List<String> query = Collections
				.singletonList("{\"ok\":true,\"data\":{\"node\":\"Thunder\",\"probabilities\":{\"yes\":0.55,\"no\":0.45}}}");
		assertEquals(Collections.singletonList("0.5"),
				NumberCheck.unsupported("Thunder also shifts upward (CPT 0.7 vs prior 0.5).", Collections
						.singletonList(query.get(0).replace("0.55", "0.7").replace("0.45", "0.3") + query.get(0))));
		assertEquals(Collections.singletonList("50%"), NumberCheck.unsupported("its prior is about 50%", query));
		// the real values, and their roundings, still pass
		assertTrue(NumberCheck.unsupported("its prior is 0.55, about 0.6 or 55%; no is 0.45", query).isEmpty());
	}

	/** 0.5 stays a reference point next to a comparison or a coin, in English and Portuguese. */
	@Test
	public void halfIsAReferenceNextToAComparison() {
		List<String> none = Collections.<String>emptyList();
		for (String text : new String[] { "it is now more than 0.5", "still under 50%", "it crosses 50% here",
				"fica abaixo de 50%", "passa a ser mais de 0,5", "ultrapassa 50%", "0,5 seria cara ou coroa" }) {
			assertTrue(text, NumberCheck.unsupported(text, none).isEmpty());
		}
		assertEquals(Collections.singletonList("0,5"), NumberCheck.unsupported("a priori é 0,5", none));
	}

	/** Rounding is half up, and floating-point noise in a complement does not change it. */
	@Test
	public void roundingIsHalfUp() {
		assertTrue(NumberCheck.roundsTo(0.55, 0.6, 1));
		assertTrue(!NumberCheck.roundsTo(0.55, 0.5, 1));
		assertTrue(NumberCheck.roundsTo(0.45, 0.5, 1));
		// 1 - 0.45 is 0.5499999999999999 in floating point; it is still 0.55, so 0.6 at one place
		assertTrue(NumberCheck.roundsTo(1 - 0.45, 0.6, 1));
		assertTrue(NumberCheck.roundsTo(0.15384615384615385 * 100, 15.4, 1));
		assertTrue(!NumberCheck.roundsTo(Double.NaN, 0.5, 1));
	}
}
