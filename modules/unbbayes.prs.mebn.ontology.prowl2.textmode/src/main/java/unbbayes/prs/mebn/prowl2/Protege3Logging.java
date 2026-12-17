package unbbayes.prs.mebn.prowl2;

import java.util.logging.Filter;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Keeps two expected lines of Protege 3.2 off the console (#2179, #2112).
 * <p>
 * The first use of a Protege 3 class runs {@code SystemUtilities}'s static initializer, which tries to
 * switch Swing to Protege's look and feel, JGoodies Plastic (the {@code swing.defaultlaf} property, Plastic
 * by default). The plug-in does not ship JGoodies on purpose: Plastic would replace UnBBayes's look and
 * feel and its light and dark themes. So the class is never found, and Protege logs
 * "Look and feel not found: com.jgoodies.looks.plastic.PlasticLookAndFeel" as a WARNING on its
 * {@code protege.system} logger, which the first-use check counts as a defect, although nothing is wrong.
 * <p>
 * The same initializer then scans the manifests of the Protege 3 jars that MEBN ships for Protege's own
 * plug-ins, and loads each to check it (PluginUtilities.isLoadableClass). protege-owl-3.2.jar declares the
 * date and date-time slot widgets (OWLDateWidget and its editors), which need JCalendar
 * ({@code com.toedter.calendar}), which is not shipped: Protege logs a {@code NoClassDefFoundError} for
 * {@code com/toedter/calendar/JDateChooser} as a WARNING, twice (#2112). Those widgets belong to Protege 3's
 * own forms, which UnBBayes never shows, so nothing the user does needs them.
 * <p>
 * {@link #install()} puts a filter on that logger that drops these two records (a Plastic look and feel not
 * found, a JCalendar class not found) and lets every other record through, including other classes that
 * fail to load.
 */
public final class Protege3Logging {

	/** The logger of Protege 3's {@code edu.stanford.smi.protege.util.Log}. */
	public static final String LOGGER_NAME = "protege.system";

	/** How the dropped look-and-feel record starts; it must also name Plastic. */
	static final String MISSING_LOOK_AND_FEEL = "Look and feel not found:";

	/** How the dropped plug-in scan record starts: a JCalendar class, which only the date widgets need. */
	static final String MISSING_JCALENDAR = "java.lang.NoClassDefFoundError: com/toedter/calendar/";

	private static boolean installed = false;

	/**
	 * Holds the logger. LogManager keeps loggers only weakly: without this reference the logger, and the
	 * filter set on it, could be collected before Protege asks for it, and Protege would get a new one with
	 * no filter.
	 */
	private static Logger protegeLogger;

	private Protege3Logging() {
	}

	/**
	 * Installs the filter on {@link #LOGGER_NAME}, once; calls after the first do nothing. A filter that
	 * was there before keeps deciding every other record.
	 */
	public static synchronized void install() {
		if (installed) {
			return;
		}
		protegeLogger = Logger.getLogger(LOGGER_NAME);
		protegeLogger.setFilter(new MissingPlasticFilter(protegeLogger.getFilter()));
		installed = true;
	}

	/**
	 * Drops "Look and feel not found: ...Plastic..." and "java.lang.NoClassDefFoundError:
	 * com/toedter/calendar/..." and defers every other record to the filter that was installed before, if any.
	 */
	static final class MissingPlasticFilter implements Filter {

		private final Filter previous;

		/**
		 * @param previous the logger's filter before this one; may be {@code null}
		 */
		MissingPlasticFilter(Filter previous) {
			this.previous = previous;
		}

		/**
		 * @param record a record of the Protege 3 logger
		 * @return false for the missing Plastic look and feel and for a missing JCalendar class; else what the
		 *         previous filter says, or true
		 */
		public boolean isLoggable(LogRecord record) {
			String message = record == null ? null : record.getMessage();
			if (message != null && message.startsWith(MISSING_LOOK_AND_FEEL) && message.contains("Plastic")) {
				return false;
			}
			if (message != null && message.startsWith(MISSING_JCALENDAR)) {
				return false;
			}
			return previous == null || previous.isLoggable(record);
		}
	}
}
