package unbbayes.util;

import static org.junit.Assert.assertTrue;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.junit.Test;
import org.slf4j.LoggerFactory;

/**
 * Logging after log4j 1.2 was removed (issue #1735): the SLF4J API reaches Log4j 2, and code that still calls
 * {@code org.apache.log4j} (plug-ins, and two core classes whose public API names its Logger) is served by the
 * log4j-1.2-api bridge, not by a log4j 1.2 jar, and ends in the same backend.
 */
public class LoggingBackendTest {

	/** Collects the messages of the events it receives. */
	private static final class Collector extends AbstractAppender {
		final List<String> messages = new ArrayList<String>();

		Collector() {
			super("collector", null, null, true, org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent event) {
			messages.add(event.getLevel() + " " + event.getLoggerName() + " " + event.getMessage().getFormattedMessage());
		}
	}

	/** Runs {@code body} with a collector attached to the root logger, and returns what it collected. */
	private static List<String> collect(Runnable body) {
		LoggerContext context = (LoggerContext) LogManager.getContext(false);
		Configuration config = context.getConfiguration();
		Collector collector = new Collector();
		collector.start();
		LoggerConfig root = config.getRootLogger();
		root.addAppender(collector, null, null);
		try {
			body.run();
		} finally {
			root.removeAppender("collector");
			collector.stop();
		}
		return collector.messages;
	}

	/** SLF4J is bound to Log4j 2, and a message through it arrives with its level and logger name. */
	@Test
	public void slf4jReachesLog4j2() {
		assertTrue(LoggerFactory.getILoggerFactory().getClass().getName().startsWith("org.apache.logging.slf4j"));
		List<String> got = collect(new Runnable() {
			public void run() {
				LoggerFactory.getLogger("unbbayes.test.slf4j").warn("through slf4j");
			}
		});
		assertTrue(got.toString(), got.contains("WARN unbbayes.test.slf4j through slf4j"));
	}

	/** Old code calling org.apache.log4j.Logger still logs, to the same backend, through the bridge. */
	@Test
	public void log4j1CallsReachTheSameBackend() throws Exception {
		List<String> got = collect(new Runnable() {
			public void run() {
				org.apache.log4j.Logger.getLogger("unbbayes.test.old").error("through the 1.2 api");
			}
		});
		assertTrue(got.toString(), got.contains("ERROR unbbayes.test.old through the 1.2 api"));
		URL where = org.apache.log4j.Logger.class.getProtectionDomain().getCodeSource().getLocation();
		assertTrue("org.apache.log4j comes from " + where, where.toString().contains("log4j-1.2-api"));
	}

	/** The two core classes that kept a log4j-typed Logger in their API still log through the bridge. */
	@Test
	public void coreClassesWithLog4jTypedLoggersStillWork() {
		List<String> got = collect(new Runnable() {
			public void run() {
				new DefaultStateIntervalParser().getLogger().warn("from a core class");
			}
		});
		assertTrue(got.toString(), got.contains("WARN unbbayes.util.DefaultStateIntervalParser from a core class"));
	}

	/** No log4j 1.2 jar is on the classpath: its own configurator class is not in the bridge. */
	@Test(expected = ClassNotFoundException.class)
	public void noLog4j1Jar() throws Exception {
		Class.forName("org.apache.log4j.xml.DOMConfigurator$ParseAction");
	}
}
