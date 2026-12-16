package unbbayes.io.prm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * PRM's IO with no PRMIO plug-in installed, as in every UnBBayes install (#2178): it opens and saves
 * through {@link DefaultSQLPRMIO}, also after the plug-ins are reloaded, and the core's warning that
 * PRM "will not be able to open or save" is not logged.
 */
public class PRMIODelegatorTest {

	private PrintStream originalErr;
	private ByteArrayOutputStream err;

	/** Captures the console's error stream, where the core's loader writes its warning. */
	@Before
	public void captureErr() {
		originalErr = System.err;
		err = new ByteArrayOutputStream();
		System.setErr(new PrintStream(err, true));
	}

	/** Restores the console's error stream. */
	@After
	public void restoreErr() {
		System.setErr(originalErr);
	}

	/** With no PRMIO plug-in, the only IO is the default one, and nothing is logged about PRMIO. */
	@Test
	public void noPluginMeansTheDefaultIOAndNoWarning() {
		PRMIODelegator io = PRMIODelegator.newInstance("unbbayes.prs.prm", "PRMIO");
		assertEquals(1, io.getDelegators().size());
		assertTrue(String.valueOf(io.getDelegators().get(0)), io.getDelegators().get(0) instanceof DefaultSQLPRMIO);
		assertFalse(err.toString(), err.toString().contains("PRMIO"));
	}

	/** Reloading the plug-ins (Plugins > Reload Plugins) keeps the default IO, silently. */
	@Test
	public void reloadKeepsTheDefaultIO() {
		PRMIODelegator io = PRMIODelegator.newInstance("unbbayes.prs.prm", "PRMIO");
		io.reloadPlugins();
		assertEquals(1, io.getDelegators().size());
		assertTrue(String.valueOf(io.getDelegators().get(0)), io.getDelegators().get(0) instanceof DefaultSQLPRMIO);
		assertFalse(err.toString(), err.toString().contains("will not be able to open or save"));
	}

	/** An extension point that no plug-in declares counts no extensions, instead of failing. */
	@Test
	public void unknownExtensionPointCountsNone() {
		PRMIODelegator io = PRMIODelegator.newInstance("no.such.plugin", "PRMIO");
		assertEquals(0, io.countConnectedExtensions());
		assertTrue(String.valueOf(io.getDelegators().get(0)), io.getDelegators().get(0) instanceof DefaultSQLPRMIO);
	}
}
