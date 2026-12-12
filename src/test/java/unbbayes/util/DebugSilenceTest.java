package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Tests of the switch that keeps {@link Debug} quiet in CI (#1508): with {@link Debug#SILENCE_VARIABLE} set,
 * {@code setDebug(true)} leaves debug printing off, so the module tests that call it print nothing and
 * still run every assertion; without it, debug printing works as before.
 */
public class DebugSilenceTest {

	private PrintStream originalOut;
	private ByteArrayOutputStream captured;

	@Before
	public void captureOutput() {
		originalOut = System.out;
		captured = new ByteArrayOutputStream();
		System.setOut(new PrintStream(captured));
	}

	@After
	public void restore() {
		System.setOut(originalOut);
		System.clearProperty(Debug.SILENCE_VARIABLE);
		Debug.setDebug(false);
	}

	/** Without the switch, setDebug(true) turns printing on and the message is printed. */
	@Test
	public void debugPrintsWhenNotSilenced() {
		System.clearProperty(Debug.SILENCE_VARIABLE);
		org.junit.Assume.assumeFalse("the CI environment silences debug output", Boolean.parseBoolean(System.getenv(Debug.SILENCE_VARIABLE)));
		Debug.setDebug(true);
		Debug.println("hello");
		assertTrue(Debug.isDebugMode());
		assertEquals("hello", captured.toString().trim());
	}

	/** With the switch, setDebug(true) is ignored: nothing is printed and the mode stays off. */
	@Test
	public void silenceSwitchKeepsDebugOffEvenWhenAskedToTurnItOn() {
		System.setProperty(Debug.SILENCE_VARIABLE, "true");
		Debug.setDebug(true);
		Debug.println("hello");
		Debug.println(Debug.class, "world");
		assertFalse(Debug.isDebugMode());
		assertEquals("", captured.toString());
	}

	/** A value other than "true" does not silence. */
	@Test
	public void otherValuesDoNotSilence() {
		org.junit.Assume.assumeFalse("the CI environment silences debug output", Boolean.parseBoolean(System.getenv(Debug.SILENCE_VARIABLE)));
		System.setProperty(Debug.SILENCE_VARIABLE, "no");
		Debug.setDebug(true);
		assertTrue(Debug.isDebugMode());
	}
}
