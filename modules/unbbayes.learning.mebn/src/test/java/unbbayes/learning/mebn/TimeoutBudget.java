package unbbayes.learning.mebn;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.junit.rules.TestRule;
import org.junit.rules.Timeout;
import org.junit.runner.Description;
import org.junit.runners.model.MultipleFailureException;
import org.junit.runners.model.Statement;
import org.junit.runners.model.TestTimedOutException;

/**
 * A per-test time limit read from a budget file, so a hang fails fast and names the test and the case it was on, instead of using up the
 * CI job (#2600). Use it as {@code @Rule public final TimeoutBudget budget = TimeoutBudget.of(MyTest.class);} and call {@link #at(String)}
 * as the test moves from case to case.
 * <p>
 * <b>The convention</b> (agreed with #2611, which adds a whole-class watchdog on top of this rule):
 * <ul>
 * <li>Budgets live in {@value #FILE} on the test class path, one key per class: {@code method.<FQCN>=<seconds>} is the limit of each test
 * method of that class (this rule); {@code class.<FQCN>} is #2611's whole-class limit and is not read here.</li>
 * <li>The system property {@value #SCALE_PROPERTY} (a float, default 1.0) multiplies every budget, for slower runners.</li>
 * <li>On a timeout the test, the case, the budget, the stuck thread's stack and a dump of every thread go to standard error and to
 * {@code target/surefire-reports/method-timeouts/<FQCN>.txt}, inside the folder CI uploads on a failure.</li>
 * </ul>
 * A class that uses the rule without a budget in the file fails every test, so a missing budget is seen at once.
 */
public final class TimeoutBudget implements TestRule {

	public static final String FILE = "test-timeouts.properties";
	public static final String SCALE_PROPERTY = "unbbayes.test.timeout.scale";
	/** Where the timeout reports go, relative to the module (surefire's working directory): inside the surefire-reports folder CI uploads on a failure, beside #2639's class-timeouts. */
	static final File REPORT_DIR = new File("target", "surefire-reports/method-timeouts");

	/** The case the running test said it is on; volatile because the timed test runs on its own thread. */
	private static volatile String current;

	private final Class<?> owner;
	private final double budgetSeconds;
	private final double scale;

	TimeoutBudget(Class<?> owner, double budgetSeconds, double scale) {
		this.owner = owner;
		this.budgetSeconds = budgetSeconds;
		this.scale = scale;
	}

	/** The rule for {@code owner}, with its budget from {@value #FILE} and the scale from {@value #SCALE_PROPERTY}. */
	public static TimeoutBudget of(Class<?> owner) {
		return new TimeoutBudget(owner, budget(owner, load()), scale(System.getProperty(SCALE_PROPERTY)));
	}

	/** Says which case the running test is on, for the timeout report: for example a world and a query. */
	public static void at(String what) {
		current = what;
	}

	static Properties load() {
		Properties p = new Properties();
		try (InputStream in = TimeoutBudget.class.getClassLoader().getResourceAsStream(FILE)) {
			if (in == null) {
				throw new IllegalStateException(FILE + " is not on the test class path");
			}
			p.load(in);
		} catch (IOException e) {
			throw new IllegalStateException("cannot read " + FILE, e);
		}
		return p;
	}

	static double budget(Class<?> owner, Properties p) {
		String key = "method." + owner.getName();
		String v = p.getProperty(key);
		if (v == null) {
			throw new IllegalStateException(FILE + " has no " + key + ": add the per-test budget of " + owner.getSimpleName());
		}
		double s = Double.parseDouble(v.trim());
		if (!(s > 0)) {
			throw new IllegalStateException(key + " must be a positive number of seconds, not " + v);
		}
		return s;
	}

	static double scale(String v) {
		if (v == null || v.trim().isEmpty()) {
			return 1.0;
		}
		double s = Double.parseDouble(v.trim());
		if (!(s > 0)) {
			throw new IllegalArgumentException(SCALE_PROPERTY + " must be a positive number, not " + v);
		}
		return s;
	}

	/** The limit of each test, in milliseconds: the budget times the scale. */
	public long millis() {
		return (long) Math.ceil(budgetSeconds * scale * 1000);
	}

	@Override
	public Statement apply(final Statement base, final Description d) {
		final Statement timed = Timeout.builder().withTimeout(millis(), TimeUnit.MILLISECONDS).withLookingForStuckThread(true).build().apply(base, d);
		return new Statement() {
			@Override
			public void evaluate() throws Throwable {
				current = null;
				long start = System.nanoTime();
				try {
					timed.evaluate();
				} catch (Throwable e) {
					if (!isTimeout(e)) {
						throw e;
					}
					String head = headline(d, (System.nanoTime() - start) / 1e9, current);
					report(head, e);
					throw new AssertionError(head, e);
				}
			}
		};
	}

	static boolean isTimeout(Throwable e) {
		if (e instanceof TestTimedOutException) {
			return true;
		}
		if (e instanceof MultipleFailureException) {
			for (Throwable t : ((MultipleFailureException) e).getFailures()) {
				if (t instanceof TestTimedOutException) {
					return true;
				}
			}
		}
		return false;
	}

	String headline(Description d, double elapsed, String atCase) {
		return String.format(java.util.Locale.ROOT, "[method-timeout] %s#%s exceeded %.1f s after %.1f s (budget %s s x scale %s); case: %s", owner.getName(),
				d.getMethodName(), millis() / 1000.0, elapsed, budgetSeconds, scale, atCase == null ? "(none set)" : atCase);
	}

	private void report(String head, Throwable e) {
		StringWriter s = new StringWriter();
		PrintWriter w = new PrintWriter(s);
		w.println(head);
		List<Throwable> parts = new ArrayList<Throwable>();
		if (e instanceof MultipleFailureException) {
			parts.addAll(((MultipleFailureException) e).getFailures());
		} else {
			parts.add(e);
		}
		for (Throwable t : parts) {
			t.printStackTrace(w); // the stuck-thread failure carries the stuck thread's stack
		}
		w.println("all threads:");
		for (Map.Entry<Thread, StackTraceElement[]> t : Thread.getAllStackTraces().entrySet()) {
			w.println("\"" + t.getKey().getName() + "\" " + t.getKey().getState());
			for (StackTraceElement el : t.getValue()) {
				w.println("\tat " + el);
			}
		}
		w.flush();
		System.err.println(s);
		try {
			Files.createDirectories(REPORT_DIR.toPath());
			Files.write(new File(REPORT_DIR, owner.getName() + ".txt").toPath(), (s + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
					StandardOpenOption.APPEND);
		} catch (IOException io) {
			System.err.println("[method-timeout] could not write " + REPORT_DIR + ": " + io);
		}
	}
}
