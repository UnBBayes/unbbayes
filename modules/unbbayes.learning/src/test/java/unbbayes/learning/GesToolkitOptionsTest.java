package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** GES's turning option in the learning parameter (#1091). */
public class GesToolkitOptionsTest {

	@Test
	public void turningIsReadAndRemovedFromTheOtherOptions() {
		assertEquals(Boolean.FALSE, GesToolkit.turningOption("turning=0"));
		assertEquals(Boolean.TRUE, GesToolkit.turningOption("maxMoves=5, Turning=1"));
		assertEquals("maxMoves=5", GesToolkit.withoutTurning("maxMoves=5 turning=0"));
		assertEquals("", GesToolkit.withoutTurning("turning=1"));
	}

	@Test
	public void noTurningOptionLeavesTheDefault() {
		assertNull(GesToolkit.turningOption(null));
		assertNull(GesToolkit.turningOption(""));
		// the old default parameter, a lone number, still means "no options"
		assertNull(GesToolkit.turningOption("1"));
		assertEquals("1", GesToolkit.withoutTurning("1"));
		assertEquals("maxMoves=3", GesToolkit.withoutTurning("maxMoves=3"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void turningTakesOnlyZeroOrOne() {
		GesToolkit.turningOption("turning=yes");
	}
}
