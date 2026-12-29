package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.Locale;

import org.junit.Test;

/** The one way to write a probability in the new windows (#2981). */
public class PercentTextTest {

	private static final Locale PORTUGUESE = new Locale("pt", "BR");

	private final PercentText english = new PercentText(1, Locale.ENGLISH);
	private final PercentText portuguese = new PercentText(1, PORTUGUESE);

	@Test
	public void oneDecimal() {
		assertEquals("55.6%", english.format(0.556));
		assertEquals("50.0%", english.format(0.5));
		assertEquals("55.6%", english.format(0.5555));
		assertEquals("a float of the engine", "44.4%", english.format(0.4436f));
	}

	@Test
	public void onlyZeroIsZero() {
		assertEquals("0.0%", english.format(0));
		assertEquals("0.0%", english.format(-0.0));
		assertEquals("<0.1%", english.format(Double.MIN_VALUE));
		assertEquals("<0.1%", english.format(Float.MIN_VALUE));
		assertEquals("<0.1%", english.format(0.00007));
		assertEquals("<0.1%", english.format(0.000499));
		assertEquals("0.1%", english.format(0.0005));
	}

	@Test
	public void onlyOneIsAHundred() {
		assertEquals("100.0%", english.format(1));
		assertEquals(">99.9%", english.format(0.9999));
		assertEquals(">99.9%", english.format(0.9995));
		assertEquals("99.9%", english.format(0.9994));
		assertEquals(">99.9%", english.format(0.999998));
	}

	@Test
	public void theEnginesRoundingNearOneCountsAsOne() {
		assertEquals("100.0%", english.format(0.99999994f));
		assertEquals("100.0%", english.format(1.0000001f));
		assertEquals("100.0%", english.format(0.9999995));
	}

	@Test
	public void portugueseHasADecimalComma() {
		assertEquals("55,6%", portuguese.format(0.556));
		assertEquals("<0,1%", portuguese.format(0.0001));
		assertEquals(">99,9%", portuguese.format(0.9999));
		assertEquals("0,0%", portuguese.format(0));
		assertEquals("100,0%", portuguese.format(1));
	}

	@Test
	public void fromNoneToFourDecimals() {
		PercentText none = new PercentText(0, Locale.ENGLISH);
		assertEquals("56%", none.format(0.556));
		assertEquals("<1%", none.format(0.004));
		assertEquals(">99%", none.format(0.996));
		assertEquals("100%", none.format(1));
		assertEquals("0%", none.format(0));

		PercentText four = new PercentText(4, PORTUGUESE);
		assertEquals("12,3457%", four.format(0.123456789));
		assertEquals("<0,0001%", four.format(0.0000004));
		assertEquals("99,9998%", four.format(0.999998));
		assertEquals("100,0000%", four.format(1));
	}

	@Test
	public void aMistakeShows() {
		assertEquals("150.0%", english.format(1.5));
		assertEquals(">100.0%", english.format(1.0004));
		assertEquals("<0.0%", english.format(-0.0004));
		assertEquals("-20.0%", english.format(-0.2));
		assertEquals("?", english.format(Double.NaN));
	}

	@Test
	public void otherDecimalsAreRefused() {
		for (int decimals : new int[] {-1, 5}) {
			try {
				new PercentText(decimals, Locale.ENGLISH);
				fail(decimals + " decimals");
			} catch (IllegalArgumentException expected) {
				// as it should
			}
		}
	}
}
