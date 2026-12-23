package unbbayes.ci.timeout;

import java.lang.instrument.Instrumentation;
import java.util.Locale;

/**
 * Entry point of the class-timeout agent (UnBBayes#2611): {@code -javaagent:class-timeout-agent.jar[=args]},
 * usually through {@code JAVA_TOOL_OPTIONS} so that every Surefire fork of every module gets it.
 * <p>
 * It acts only in a Surefire (or Failsafe) fork: {@link #isSurefireFork(String)} checks the JVM's
 * main command. In any other JVM that {@code JAVA_TOOL_OPTIONS} reaches (Maven itself, the web and
 * end-to-end JVMs, a {@code java} a test spawns) {@link #premain} returns at once and prints
 * nothing. In a fork it starts one daemon thread, the {@link Watchdog}, and a shutdown hook that
 * makes the fork exit with {@link Watchdog#EXIT_CODE} if a class timed out but returned on the
 * interrupt. See {@link Settings} for the arguments.
 */
public final class Agent {

	/** Prefix of every line the agent prints. */
	public static final String PREFIX = "[class-timeout] ";

	private Agent() {
	}

	/**
	 * Called by the JVM before {@code main}.
	 *
	 * @param args the agent argument string, or null
	 * @param inst unused
	 */
	public static void premain(String args, Instrumentation inst) {
		if (!isSurefireFork(System.getProperty("sun.java.command"))) {
			return;
		}
		start(args, Thread.currentThread());
	}

	/** Starts the watchdog for the given test thread; package-private for tests. */
	static Watchdog start(String args, Thread testThread) {
		Settings settings;
		Budgets budgets;
		try {
			settings = Settings.parse(args);
			if (settings.disabled) {
				return null;
			}
			budgets = new Budgets(settings);
		} catch (Exception e) {
			// a bad setting must not break the build; say so and do nothing
			log("warning: agent not started: " + e.getMessage());
			return null;
		}
		final Watchdog dog = new Watchdog(testThread, settings, budgets, new TestClassDetector(),
				new Watchdog.Clock() {
					@Override
					public long millis() {
						return System.nanoTime() / 1000000L;
					}
				}, new Watchdog.Exit() {
					@Override
					public void halt(int code) {
						Runtime.getRuntime().halt(code);
					}
				});
		Thread t = new Thread(dog, "class-timeout-watchdog");
		t.setDaemon(true);
		t.start();
		Runtime.getRuntime().addShutdownHook(new Thread("class-timeout-exit") {
			@Override
			public void run() {
				if (dog.failed()) {
					log("failing the fork (exit " + Watchdog.EXIT_CODE + ") because " + dog.failedClass()
							+ " timed out");
					System.err.flush();
					try {
						Thread.sleep(Watchdog.HALT_FLUSH_MILLIS);
					} catch (InterruptedException ignored) {
						// halting anyway
					}
					Runtime.getRuntime().halt(Watchdog.EXIT_CODE);
				}
			}
		});
		return dog;
	}

	/**
	 * Returns whether the JVM's command (system property {@code sun.java.command}) is a Surefire or
	 * Failsafe fork: its main class {@code org.apache.maven.surefire.booter.ForkedBooter}, or the
	 * manifest-only {@code surefirebooter*.jar} Surefire launches it with by default.
	 *
	 * @param command the command, or null
	 * @return true in a test fork
	 */
	static boolean isSurefireFork(String command) {
		if (command == null) {
			return false;
		}
		String first = command.trim().split("\\s+")[0];
		if (first.equals("org.apache.maven.surefire.booter.ForkedBooter")) {
			return true;
		}
		String name = first.replace('\\', '/');
		name = name.substring(name.lastIndexOf('/') + 1);
		return name.startsWith("surefirebooter") && name.endsWith(".jar");
	}

	/** Prints one line with the agent's prefix to standard error. */
	static void log(String message) {
		System.err.println(PREFIX + message);
	}

	/** Formats seconds for messages. */
	static String secs(double s) {
		return String.format(Locale.ROOT, s < 10 ? "%.1fs" : "%.0fs", s);
	}
}
