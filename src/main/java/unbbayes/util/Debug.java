package unbbayes.util;

public class Debug {
	
	private static boolean debug;
	
	/**
	 * Name of the environment variable (and of the system property) that keeps debug printing off.
	 * CI sets it for the module tests: many of them call {@code setDebug(true)}, and the 1.2 million
	 * lines of "[DEBUG]" output they print took a large share of a 30 minute job (#1508).
	 */
	public static final String SILENCE_VARIABLE = "UNBBAYES_DEBUG_OFF";

	/**
	 * Turns debug printing on or off. It stays off when {@value #SILENCE_VARIABLE} is "true" in the
	 * environment (or the system property of that name is), whatever the caller asks: the tests that
	 * call this keep all their assertions, they only stop printing.
	 */
	public static void setDebug(boolean debug) {
		Debug.debug = debug && !isSilenced();
	}

	/** True when {@value #SILENCE_VARIABLE} asks for no debug output; read on each call so a test can set it. */
	static boolean isSilenced() {
		return Boolean.parseBoolean(System.getenv(SILENCE_VARIABLE)) || Boolean.getBoolean(SILENCE_VARIABLE);
	}
	
	public static boolean isDebugMode(){
		return debug; 
	}
	
	public static void print(char message) {
		if (debug)
			System.out.print(message);
	}
	
	public static void print(String message) {
		if (debug)
			System.out.print(message);
	}
	
	public static void println(String message) {
		if (debug)
			System.out.println(message);
	}
	
	public static void print(String format, String message) {
		if (debug)
			System.out.printf(format, message);
	}
	
	public static void print(String format, Object ... message) {
		if (debug)
			System.out.printf(format, message);
	}

	public static void println(Class<?> classOrigin, String message) {
		if (debug)
			System.out.println("[DEBUG] " + classOrigin + ": " + message);
	}
	
	public static void println(Class<?> classOrigin, String message, Throwable t) {
		if (debug) {
			System.out.println("[DEBUG] " + classOrigin + ": " + message);
			if (t != null) {
				System.out.println("[DEBUG] \t " + t.getClass().getName());
				System.out.println("[DEBUG] \t " + t.getMessage() + ": ");
				if (t.getStackTrace() != null) {
					for (StackTraceElement element : t.getStackTrace()) {
						System.out.println("[DEBUG] \t \t" + element + "; ");
					}
				}
			}
		}
	}
}
// timing probe
// timing probe 2
