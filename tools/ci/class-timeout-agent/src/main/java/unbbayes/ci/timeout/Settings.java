package unbbayes.ci.timeout;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The agent's settings, read from its argument string ({@code -javaagent:agent.jar=key=value,...})
 * and from system properties, which win when both are given.
 * <p>
 * Keys (all optional):
 * <ul>
 * <li>{@code budgets}: path of the budgets file ({@code class.<FQCN>=<seconds>}); classpath
 * resources named {@value Budgets#RESOURCE} are read too.</li>
 * <li>{@code floor}: seconds a test class gets when no budget names it (default
 * {@value #DEFAULT_FLOOR}).</li>
 * <li>{@code unknown}: seconds the fork may run tests without the agent naming a test class
 * before it fires with {@code <unknown>} (default {@value #DEFAULT_UNKNOWN}).</li>
 * <li>{@code grace}: seconds between the interrupt and the halt (default
 * {@value #DEFAULT_GRACE}).</li>
 * <li>{@code period}: milliseconds between two samples of the test thread's stack (default
 * {@value #DEFAULT_PERIOD_MS}).</li>
 * <li>{@code scale}: factor applied to every budget, floor and unknown budget, for slow runners
 * (default 1.0); system property {@value #SCALE_PROPERTY}.</li>
 * <li>{@code dir}: folder for the thread dumps, relative to the fork's working directory, which
 * Surefire sets to the module's base directory (default {@value #DEFAULT_DIR}).</li>
 * <li>{@code disabled}: {@code true} turns the agent off; system property
 * {@value #DISABLED_PROPERTY}.</li>
 * </ul>
 */
public final class Settings {

	/** System property with the budget scale, shared with any per-test rule (#2600). */
	public static final String SCALE_PROPERTY = "unbbayes.test.timeout.scale";
	/** System property that turns the agent off when {@code true}. */
	public static final String DISABLED_PROPERTY = "unbbayes.test.timeout.disabled";
	/** Prefix of the system properties that override the agent's argument keys. */
	public static final String PROPERTY_PREFIX = "unbbayes.test.timeout.";

	static final double DEFAULT_FLOOR = 900;
	static final double DEFAULT_UNKNOWN = 1800;
	static final double DEFAULT_GRACE = 30;
	static final long DEFAULT_PERIOD_MS = 1000;
	static final String DEFAULT_DIR = "target/surefire-reports/class-timeouts";

	/** Path of the budgets file, or null. */
	public final String budgetsFile;
	/** Seconds for a class no budget names, already scaled. */
	public final double floorSeconds;
	/** Seconds the fork may run tests with no class named, already scaled. */
	public final double unknownSeconds;
	/** Seconds between the interrupt and the halt (not scaled). */
	public final double graceSeconds;
	/** Milliseconds between two stack samples. */
	public final long periodMillis;
	/** Factor applied to every budget. */
	public final double scale;
	/** Folder for thread dumps. */
	public final String dumpDir;
	/** Whether the agent is switched off. */
	public final boolean disabled;

	private Settings(Map<String, String> v) {
		scale = positive(v, "scale", 1.0);
		budgetsFile = v.get("budgets");
		floorSeconds = positive(v, "floor", DEFAULT_FLOOR) * scale;
		unknownSeconds = positive(v, "unknown", DEFAULT_UNKNOWN) * scale;
		graceSeconds = positive(v, "grace", DEFAULT_GRACE);
		periodMillis = (long) positive(v, "period", DEFAULT_PERIOD_MS);
		dumpDir = v.containsKey("dir") ? v.get("dir") : DEFAULT_DIR;
		disabled = "true".equalsIgnoreCase(v.get("disabled"));
	}

	/**
	 * Parses the agent argument and overlays the {@code unbbayes.test.timeout.*} system properties.
	 *
	 * @param agentArgs the text after {@code =} in {@code -javaagent:jar=...}, or null
	 * @return the settings; never null
	 * @throws IllegalArgumentException when a number is not a positive number
	 */
	public static Settings parse(String agentArgs) {
		Map<String, String> v = new LinkedHashMap<String, String>();
		if (agentArgs != null) {
			for (String part : agentArgs.split(",")) {
				int eq = part.indexOf('=');
				if (eq > 0) {
					v.put(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
				}
			}
		}
		for (String key : new String[] { "budgets", "floor", "unknown", "grace", "period", "scale", "dir",
				"disabled" }) {
			String p = System.getProperty(PROPERTY_PREFIX + key);
			if (p != null) {
				v.put(key, p.trim());
			}
		}
		return new Settings(v);
	}

	private static double positive(Map<String, String> v, String key, double dflt) {
		String s = v.get(key);
		if (s == null || s.isEmpty()) {
			return dflt;
		}
		double d;
		try {
			d = Double.parseDouble(s);
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("class-timeout agent: " + key + "=" + s + " is not a number");
		}
		if (!(d > 0)) {
			throw new IllegalArgumentException("class-timeout agent: " + key + "=" + s + " must be positive");
		}
		return d;
	}
}
