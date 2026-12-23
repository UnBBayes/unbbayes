package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;

import org.junit.Test;

public class LpdScriptTest {

	@Test
	public void theRoundedRowSumsToExactlyOne() {
		long[] units = LpdScript.round(new double[] { 1.0 / 3, 1.0 / 3, 1.0 / 3 });
		assertEquals(1_000_000_000L, Arrays.stream(units).sum());
	}

	@Test
	public void sixSignificantDigitsAreKept() {
		String script = LpdScript.table(Arrays.asList("a", "b"), new double[] { 0.0901639344262295, 0.9098360655737705 });
		assertTrue(script, script.contains("a = 0.090163934"));
		assertTrue(script, script.contains("b = 0.909836066"));
	}

	@Test
	public void aZeroAndAOneAreWrittenAsNumbers() {
		String script = LpdScript.table(Arrays.asList("a", "b"), new double[] { 0.0, 1.0 });
		assertTrue(script, script.contains("a = 0.000000000"));
		assertTrue(script, script.contains("b = 1.000000000"));
	}

	@Test
	public void aRowThatDoesNotSumToOneIsRefused() {
		try {
			LpdScript.table(Arrays.asList("a", "b"), new double[] { 0.5, 0.6 });
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("sums to"));
		}
	}

	@Test
	public void aNegativeOrNotANumberEntryIsRefused() {
		for (double bad : new double[] { -0.1, Double.NaN, Double.POSITIVE_INFINITY }) {
			try {
				LpdScript.table(Arrays.asList("a", "b"), new double[] { bad, 0.5 });
				fail("expected IllegalArgumentException for " + bad);
			} catch (IllegalArgumentException expected) {
				// ok
			}
		}
	}

	@Test
	public void theNumberOfStatesMustMatchTheRow() {
		try {
			LpdScript.table(Arrays.asList("a"), new double[] { 0.5, 0.5 });
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			// ok
		}
	}
}
