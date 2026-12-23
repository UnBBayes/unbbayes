package unbbayes.util;

import java.util.Map;

import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.ConfigurationSource;
import org.apache.logging.log4j.core.config.xml.XmlConfiguration;
import org.apache.logging.log4j.core.config.xml.XmlConfigurationFactory;

/**
 * Reads {@code log4j2.xml} as Log4j does, but keeps Log4j from looking up this computer's name on the network (#2903).
 * <p>
 * When a configuration is put in place, Log4j Core calls {@code InetAddress.getLocalHost()} to fill in the property
 * {@code hostName}, whether or not a log pattern uses it. A Mac's name ends in {@code .local}, so that look-up can go
 * out to the local network, and macOS then asks the user to let UnBBayes find devices there. Log4j skips the look-up
 * when the property already has a value. A {@code <Property>} in {@code log4j2.xml} comes too late for that, so this
 * factory sets it when the configuration is created. A pattern with <code>${hostName}</code> prints {@value #HOST_NAME}.
 * <p>
 * Log4j creates it by name (see {@link #install()}), so the class and its constructor are public; nothing else
 * should use it. It covers XML configurations, which is what the launchers and the desktop app pass. Started without
 * any configuration file, or with one in another format, Log4j still looks the name up. So does a reload while
 * UnBBayes runs, which happens only if the file sets {@code monitorInterval}; the one in the download does not.
 */
public class LocalHostNameConfigurationFactory extends XmlConfigurationFactory {

	/** The system property that names a configuration factory for Log4j to try before its own. */
	static final String FACTORY_PROPERTY = "log4j2.configurationFactory";

	/** The value given to {@code hostName}: the name every computer has for itself. */
	static final String HOST_NAME = "localhost";

	/** Called by Log4j. */
	public LocalHostNameConfigurationFactory() {
	}

	/**
	 * Makes Log4j use this factory. Call it before anything logs, because Log4j reads the property only once. A factory
	 * that the user chose on the command line stays.
	 */
	public static void install() {
		if (System.getProperty(FACTORY_PROPERTY) == null) {
			System.setProperty(FACTORY_PROPERTY, LocalHostNameConfigurationFactory.class.getName());
		}
	}

	/**
	 * XML files only. The parent also takes {@code *}, and as Log4j asks this factory first, it would read a
	 * {@code .properties} file as XML.
	 */
	@Override
	public String[] getSupportedTypes() {
		return new String[] { ".xml" };
	}

	@Override
	public Configuration getConfiguration(LoggerContext loggerContext, ConfigurationSource source) {
		XmlConfiguration configuration = new XmlConfiguration(loggerContext, source);
		Map<String, String> properties = configuration.getComponent(Configuration.CONTEXT_PROPERTIES);
		properties.put("hostName", HOST_NAME);
		return configuration;
	}
}
