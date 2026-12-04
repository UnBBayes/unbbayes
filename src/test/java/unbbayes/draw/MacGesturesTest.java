package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Tests for the report of a missing pinch-zoom export (issue #80). */
public class MacGesturesTest {

	private ByteArrayOutputStream bytes;
	private PrintStream log;

	@Before
	public void setUp() {
		MacGestures.resetWarning();
		bytes = new ByteArrayOutputStream();
		log = new PrintStream(bytes, true);
	}

	@After
	public void tearDown() {
		MacGestures.resetWarning();
	}

	private String logged() {
		return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
	}

	@Test
	public void missingExportIsReportedInOneLineOnce() {
		assertFalse(MacGestures.isUsable(Boolean.FALSE, log));
		assertFalse(MacGestures.isUsable(Boolean.FALSE, log));
		assertFalse(MacGestures.isUsable(Boolean.FALSE, log));
		String out = logged();
		assertEquals("one line", 1, out.split("\\R").length);
		assertTrue(out.contains("--add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED"));
	}

	@Test
	public void exportedOrUnknownIsUsableAndSilent() {
		assertTrue(MacGestures.isUsable(Boolean.TRUE, log));
		assertTrue("Java 8 has no modules", MacGestures.isUsable(null, log));
		assertEquals("", logged());
	}

	@Test
	public void theOptionMatchesTheManifest() {
		// pom.xml: <Add-Exports>java.desktop/com.apple.eawt.event</Add-Exports>
		assertEquals("--add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED", MacGestures.ADD_EXPORTS_OPTION);
	}

	@Test
	public void exportCheckAnswersOnModularJava() {
		// this build runs on Java 9 or later, so the check gives an answer
		assertNotNull(MacGestures.isExportedToUs());
	}
}
