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
}
