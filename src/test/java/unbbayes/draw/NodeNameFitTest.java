package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Font;
import java.awt.FontMetrics;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Unit tests for {@link NodeNameFit}: grow, then two lines, then an ellipsis. */
public class NodeNameFitTest {

	/** 10 px a character, so the results don't depend on the fonts of the machine. */
	private static final FontMetrics TEN = new FontMetrics(new Font(Font.DIALOG, Font.PLAIN, 12)) {
		private static final long serialVersionUID = 1L;

		@Override
		public int stringWidth(String text) {
			return 10 * text.codePointCount(0, text.length());
		}
	};

	/** 50 px of insets leave 200 px, 20 characters, in the widest node. */
	private static NodeNameFit fit(String name) {
		return NodeNameFit.of(name, TEN, 100, 50);
	}

	private static void assertLines(NodeNameFit fit, String... lines) {
		assertEquals(Arrays.asList(lines), fit.getLines());
	}

	@Test
	public void theNodeGrowsWithItsName() {
		assertEquals("a short name keeps the minimum", 100, fit("abc").getWidth());
		assertEquals(150, fit("abcdefghij").getWidth());
		NodeNameFit widest = fit("abcdefghijklmnopqrst");
		assertEquals(NodeNameFit.MAX_WIDTH, widest.getWidth());
		assertLines(widest, "abcdefghijklmnopqrst");
		assertNull("shown whole", widest.getTooltip());
	}

	@Test
	public void aLongerNameWrapsWhereAReaderWouldBreakIt() {
		assertLines(fit("DangerToOthers(someship, time)"), "DangerToOthers", "(someship, time)");
		assertLines(fit("DangerTo(st, someTime, zone)"), "DangerTo(st,", "someTime, zone)");
		assertLines(fit("CyclicOperatorSpeedMeasured"), "CyclicOperatorSpeed", "Measured");
		assertLines(fit("operator_speed_measured_now"), "operator_speed_", "measured_now");
		NodeNameFit fit = fit("DangerToOthers(someship, time)");
		assertEquals(NodeNameFit.MAX_WIDTH, fit.getWidth());
		assertNull("shown whole", fit.getTooltip());
	}

	@Test
	public void aNameWithNoGoodPlaceIsStillShownWhole() {
		// no place to break at all
		assertLines(fit("abcdefghijklmnopqrstuvwxyz"), "abcdefghijklmnopqrst", "uvwxyz");
		// the only good place would push the second line past its end
		assertLines(fit("ab_cdefghijklmnopqrstuvwxyz"), "ab_cdefghijklmnopqrs", "tuvwxyz");
	}

	@Test
	public void aNameTooLongForTwoLinesEndsInAnEllipsis() {
		String name = "ProbabilityOfDanger(starship, sensorReport, timeStep)";
		NodeNameFit fit = fit(name);
		assertLines(fit, "ProbabilityOfDanger", "(starship, sensorRe\u2026");
		assertEquals("the tooltip has it whole", name, fit.getTooltip());
		assertEquals(NodeNameFit.MAX_WIDTH, fit.getWidth());
	}

	/** Two lines at most, none wider than its room, for names of any length. */
	@Test
	public void theLinesAlwaysFit() {
		String pattern = "HarmPotential(st, t) with_a-long Name";
		StringBuilder name = new StringBuilder();
		for (int length = 0; length < 120; length++) {
			NodeNameFit fit = fit(name.toString());
			assertTrue(name + ": " + fit.getLines(), fit.getLines().size() <= 2);
			for (String line : fit.getLines()) {
				assertTrue(line, TEN.stringWidth(line) + 50 <= fit.getWidth());
			}
			if (fit.getTooltip() == null) {
				assertEquals("nothing is lost", name.toString().replace(" ", ""),
						String.join("", fit.getLines()).replace(" ", ""));
			}
			name.append(pattern.charAt(length % pattern.length()));
		}
	}

	@Test
	public void unusualInput() {
		assertLines(fit(null), "");
		assertLines(fit("  "), "");
		assertEquals("a wider minimum stays", 400, NodeNameFit.of("abc", TEN, 400, 50).getWidth());
		assertLines(NodeNameFit.of("abc", TEN, 100, 250), "\u2026");
		// a character outside the basic plane is never cut in half
		String wide = new String(Character.toChars(0x1D4D0));
		NodeNameFit fit = fit(String.join("", Collections.nCopies(60, wide)));
		assertLines(fit, String.join("", Collections.nCopies(20, wide)),
				String.join("", Collections.nCopies(19, wide)) + "\u2026");
	}
}
