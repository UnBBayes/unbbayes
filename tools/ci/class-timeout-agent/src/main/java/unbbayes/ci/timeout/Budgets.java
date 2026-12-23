package unbbayes.ci.timeout;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Time budgets per test class, in seconds.
 * <p>
 * A budget is a line {@code class.<fully.qualified.ClassName>=<seconds>} in the budgets file named
 * by the agent's settings (written by {@code tools/ci/class_timeouts.py} from the CI baseline), or
 * in a classpath resource {@value #RESOURCE} of the module under test. A classpath entry wins over
 * the file, so a module can override its own classes. Keys of other kinds (such as
 * {@code method.*}) are ignored. Every budget is multiplied by the settings' scale. A class with
 * no budget gets the floor, and a warning is printed once for it.
 */
public final class Budgets {

	/** Name of the classpath resource a module may ship with its own budgets. */
	public static final String RESOURCE = "test-timeouts.properties";
	/** Prefix of a class budget key. */
	public static final String CLASS_PREFIX = "class.";

	private final Map<String, Double> seconds = new HashMap<String, Double>();
	private final Set<String> warned = Collections.synchronizedSet(new HashSet<String>());
	private final Settings settings;
	private volatile boolean classpathRead;

	/**
	 * Reads the budgets file named in the settings, if any. Classpath resources are read later,
	 * on the first lookup, when the test classpath is in place.
	 *
	 * @param settings the agent's settings
	 * @throws IOException when the named budgets file cannot be read
	 */
	public Budgets(Settings settings) throws IOException {
		this.settings = settings;
		if (settings.budgetsFile != null) {
			InputStream in = new FileInputStream(settings.budgetsFile);
			try {
				load(in);
			} finally {
				in.close();
			}
		}
	}

	/** Adds the class budgets in a properties stream; later loads replace earlier entries. */
	synchronized void load(InputStream in) throws IOException {
		Properties p = new Properties();
		p.load(in);
		for (String key : p.stringPropertyNames()) {
			if (!key.startsWith(CLASS_PREFIX)) {
				continue;
			}
			String value = p.getProperty(key).trim();
			try {
				double s = Double.parseDouble(value);
				if (s > 0) {
					seconds.put(key.substring(CLASS_PREFIX.length()), s);
				}
			} catch (NumberFormatException e) {
				Agent.log("warning: ignoring " + key + "=" + value + " (not a number of seconds)");
			}
		}
	}

	/**
	 * Reads every {@value #RESOURCE} the loader sees, once.
	 *
	 * @param loader the test thread's context class loader, or null for the system loader
	 */
	void readClasspath(ClassLoader loader) {
		if (classpathRead) {
			return;
		}
		classpathRead = true;
		try {
			Enumeration<URL> urls = loader != null ? loader.getResources(RESOURCE)
					: ClassLoader.getSystemResources(RESOURCE);
			while (urls.hasMoreElements()) {
				InputStream in = urls.nextElement().openStream();
				try {
					load(in);
				} finally {
					in.close();
				}
			}
		} catch (IOException e) {
			Agent.log("warning: could not read " + RESOURCE + " from the classpath: " + e);
		}
	}

	/**
	 * Returns the scaled budget of a test class, or the floor (with a one-time warning) when no
	 * budget names it.
	 *
	 * @param className the test class's fully qualified name
	 * @return seconds, already scaled
	 */
	public synchronized double secondsFor(String className) {
		Double s = seconds.get(className);
		if (s != null) {
			return s * settings.scale;
		}
		if (warned.add(className)) {
			Agent.log("warning: no budget for " + className + "; using the floor of "
					+ Agent.secs(settings.floorSeconds));
		}
		return settings.floorSeconds;
	}

	/** Returns whether a budget names the class (for tests). */
	synchronized boolean has(String className) {
		return seconds.containsKey(className);
	}
}
