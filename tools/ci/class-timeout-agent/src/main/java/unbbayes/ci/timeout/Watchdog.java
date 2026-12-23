package unbbayes.ci.timeout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Watches the fork's test thread and stops a test class that runs past its budget.
 * <p>
 * Once a {@link Settings#periodMillis period} it samples the test thread's stack and asks the
 * {@link TestClassDetector} which test class is running. A new class starts its clock. When the
 * running class passes its budget (or the thread runs tests with no class named for longer than the
 * unknown budget), the watchdog:
 * <ol>
 * <li>prints {@code [class-timeout] <Class> ...} and a thread dump to standard error, which Surefire
 * shows in the build log, and writes the same to {@code target/surefire-reports/class-timeouts/<Class>-<time>.txt} (in the test-report artifact CI keeps for a failed job);</li>
 * <li>interrupts the test thread and waits the grace period;</li>
 * <li>halts the JVM with {@link #EXIT_CODE} if the thread is still in that class, so Surefire fails
 * the build with the fork crash and names the class in "Crashed tests";</li>
 * <li>otherwise (the test returned on the interrupt) lets the run go on, but makes the fork exit with
 * {@link #EXIT_CODE} at shutdown, so the build still fails.</li>
 * </ol>
 * The clock is injectable, and {@link #tick()} does one sample, so tests drive it without sleeping.
 */
public final class Watchdog implements Runnable {

	/** Exit code of a fork stopped by the watchdog. */
	public static final int EXIT_CODE = 86;

	/** Pause before the halt, so the last lines reach Surefire's output channel. */
	static final long HALT_FLUSH_MILLIS = 500;

	/** Time source, in milliseconds. */
	public interface Clock {
		/** @return the current time in milliseconds */
		long millis();
	}

	/** What the watchdog does to the JVM; replaced in tests. */
	public interface Exit {
		/** Stops the JVM at once with the code. */
		void halt(int code);
	}

	private final Thread testThread;
	private final Settings settings;
	private final Budgets budgets;
	private final TestClassDetector detector;
	private final Clock clock;
	private final Exit exit;

	private String current;
	private long since;
	private volatile boolean failed;
	/** Set once {@link Exit#halt} has been called; a real halt never returns, a test's does. */
	private volatile boolean halted;
	/** Name of the last class that timed out, for {@link #failedClass()}. */
	private volatile String failedClass;

	/**
	 * @param testThread the thread that runs the tests (the fork's main thread)
	 * @param settings the agent's settings
	 * @param budgets the class budgets
	 * @param detector names the running test class
	 * @param clock time source
	 * @param exit how to halt the JVM
	 */
	public Watchdog(Thread testThread, Settings settings, Budgets budgets, TestClassDetector detector, Clock clock,
			Exit exit) {
		this.testThread = testThread;
		this.settings = settings;
		this.budgets = budgets;
		this.detector = detector;
		this.clock = clock;
		this.exit = exit;
	}

	/** Samples until the test thread ends. Runs on the agent's daemon thread. */
	@Override
	public void run() {
		while (testThread.isAlive() && !halted) {
			try {
				Thread.sleep(settings.periodMillis);
				tick();
			} catch (InterruptedException e) {
				return;
			} catch (Throwable t) { // the watchdog must never take the fork down by itself
				Agent.log("warning: watchdog sample failed: " + t);
			}
		}
	}

	/**
	 * Takes one sample and acts on it.
	 *
	 * @throws InterruptedException when the watchdog thread is interrupted during the grace period
	 */
	void tick() throws InterruptedException {
		if (halted) {
			return;
		}
		String cls = sample();
		long now = clock.millis();
		if (cls == null) {
			current = null;
			return;
		}
		if (!cls.equals(current)) {
			current = cls;
			since = now;
			return;
		}
		double budget = TestClassDetector.UNKNOWN.equals(cls) ? settings.unknownSeconds : budgets.secondsFor(cls);
		double ran = (now - since) / 1000.0;
		if (ran > budget) {
			fire(cls, ran, budget);
		}
	}

	private String sample() {
		ClassLoader loader = testThread.getContextClassLoader();
		budgets.readClasspath(loader);
		return detector.detect(testThread.getStackTrace(), loader);
	}

	private void fire(String cls, double ran, double budget) throws InterruptedException {
		String file = dumpFile(cls);
		String head = "[class-timeout] " + cls + " exceeded its budget of " + Agent.secs(budget) + " (running for "
				+ Agent.secs(ran) + "); interrupting it, halting the fork in " + Agent.secs(settings.graceSeconds)
				+ " if it does not stop. Thread dump: " + file;
		String dump = threadDump();
		Agent.log(head.substring("[class-timeout] ".length()));
		System.err.println(dump);
		write(file, head + "\n\n" + dump);
		failed = true;
		failedClass = cls;
		testThread.interrupt();
		long deadline = clock.millis() + (long) (settings.graceSeconds * 1000);
		while (clock.millis() < deadline) {
			Thread.sleep(Math.min(settings.periodMillis, Math.max(1, deadline - clock.millis())));
			if (!cls.equals(sample())) {
				Agent.log(cls + " stopped after the interrupt; the fork will exit with " + EXIT_CODE
						+ " at the end so the build fails");
				current = null;
				return;
			}
		}
		Agent.log(cls + " did not stop within " + Agent.secs(settings.graceSeconds)
				+ " of the interrupt; halting the fork (exit " + EXIT_CODE + ")");
		System.err.flush();
		System.out.flush();
		// Surefire forwards the fork's output asynchronously; give the lines above time to reach the
		// build log before the halt cuts the channel.
		Thread.sleep(HALT_FLUSH_MILLIS);
		halted = true;
		exit.halt(EXIT_CODE);
	}

	/** @return whether a class timed out in this fork */
	public boolean failed() {
		return failed;
	}

	/** @return the last class that timed out, or null */
	public String failedClass() {
		return failedClass;
	}

	private String dumpFile(String cls) {
		String safe = cls.replaceAll("[^A-Za-z0-9._$-]", "_");
		String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
		return new File(settings.dumpDir, safe + "-" + stamp + ".txt").getPath();
	}

	private static void write(String path, String text) {
		File f = new File(path);
		File dir = f.getParentFile();
		if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
			Agent.log("warning: could not create " + dir);
			return;
		}
		try {
			Writer w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
			try {
				w.write(text);
			} finally {
				w.close();
			}
		} catch (IOException e) {
			Agent.log("warning: could not write " + path + ": " + e);
		}
	}

	/** A dump of every thread with its locks, as jstack prints it (stack depth not cut). */
	static String threadDump() {
		StringBuilder sb = new StringBuilder("Full thread dump (class-timeout agent):\n");
		for (ThreadInfo info : ManagementFactory.getThreadMXBean().dumpAllThreads(true, true)) {
			sb.append('"').append(info.getThreadName()).append("\" #").append(info.getThreadId()).append(' ')
					.append(info.getThreadState());
			if (info.getLockName() != null) {
				sb.append(" on ").append(info.getLockName());
			}
			if (info.getLockOwnerName() != null) {
				sb.append(" owned by \"").append(info.getLockOwnerName()).append('"');
			}
			sb.append('\n');
			for (StackTraceElement e : info.getStackTrace()) {
				sb.append("\tat ").append(e).append('\n');
			}
			sb.append('\n');
		}
		return sb.toString();
	}
}
