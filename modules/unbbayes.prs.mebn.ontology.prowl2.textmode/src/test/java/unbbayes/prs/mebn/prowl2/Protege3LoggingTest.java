package unbbayes.prs.mebn.prowl2;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.Test;

/**
 * The PR-OWL 2 text-mode plug-in keeps Protege 3's "Look and feel not found: ...Plastic..." warning off
 * the console, and its scan's missing JCalendar classes (#2112), and nothing else (#2179).
 */
public class Protege3LoggingTest {

	private static LogRecord record(Level level, String message) {
		return new LogRecord(level, message);
	}

	/** The missing Plastic look and feel is dropped; other warnings and errors pass. */
	@Test
	public void filterDropsOnlyTheMissingPlastic() {
		Protege3Logging.MissingPlasticFilter filter = new Protege3Logging.MissingPlasticFilter(null);
		assertFalse(filter.isLoggable(record(Level.WARNING,
				"Look and feel not found: com.jgoodies.looks.plastic.PlasticLookAndFeel")));
		assertTrue(filter.isLoggable(record(Level.WARNING, "Look and feel not found: com.example.OtherLookAndFeel")));
		assertFalse(filter.isLoggable(record(Level.WARNING, "java.lang.NoClassDefFoundError: com/toedter/calendar/JDateChooser")));
		assertTrue(filter.isLoggable(record(Level.WARNING, "java.lang.NoClassDefFoundError: org/example/Other")));
		assertTrue(filter.isLoggable(record(Level.SEVERE, "Exception Caught")));
		assertTrue(filter.isLoggable(record(Level.INFO, null)));
	}

	/** A filter the logger had before still decides the other records. */
	@Test
	public void previousFilterStillDecides() {
		Protege3Logging.MissingPlasticFilter filter = new Protege3Logging.MissingPlasticFilter(r -> false);
		assertFalse(filter.isLoggable(record(Level.WARNING, "something else")));
	}

	/**
	 * With the filter installed, loading Protege 3's SystemUtilities (whose initializer looks for Plastic,
	 * which the plug-in does not ship) logs no "Look and feel not found" record.
	 */
	@Test
	public void protegeInitializerLogsNoMissingLookAndFeel() throws Exception {
		Protege3Logging.install();
		Protege3Logging.install(); // a second call changes nothing
		final List<String> seen = new ArrayList<String>();
		Handler handler = new Handler() {
			public void publish(LogRecord r) {
				Logger logger = Logger.getLogger(Protege3Logging.LOGGER_NAME);
				if (logger.getFilter() == null || logger.getFilter().isLoggable(r)) {
					seen.add(String.valueOf(r.getMessage()));
				}
			}
			public void flush() {
			}
			public void close() {
			}
		};
		Logger logger = Logger.getLogger(Protege3Logging.LOGGER_NAME);
		logger.addHandler(handler);
		try {
			Class.forName("edu.stanford.smi.protege.util.SystemUtilities");
		} catch (Throwable ignored) {
			// a headless test may fail later in the initializer; only the log matters here
		} finally {
			logger.removeHandler(handler);
		}
		for (String message : seen) {
			assertFalse(message, message.startsWith("Look and feel not found") && message.contains("Plastic"));
			assertFalse(message, message.startsWith("java.lang.NoClassDefFoundError: com/toedter/calendar/"));
		}
		assertTrue(logger.getFilter() instanceof Protege3Logging.MissingPlasticFilter);
	}
}
