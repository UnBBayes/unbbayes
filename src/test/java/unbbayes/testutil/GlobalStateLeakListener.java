package unbbayes.testutil;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.runner.Description;
import org.junit.runner.Result;
import org.junit.runner.notification.RunListener;

/**
 * Surefire run listener (see pom.xml) that prints the {@link GlobalState} still changed at the end
 * of the run, with the test class after which each change was first seen, so that new leaks are
 * noticed (issue #123). It only reports; it does not restore anything or fail the build.
 * {@link TestIsolationTest} is the check that fails.
 * <p>
 * JUnit 4.12 tells listeners when the first test of a class starts, not when the class starts, so
 * the state is compared after the next class's {@code @BeforeClass}. Changes undone later in the
 * run (typically {@code Debug.setDebug(true)} in {@code @BeforeClass}, restored in
 * {@code @AfterClass}) are therefore not reported.
 */
public class GlobalStateLeakListener extends RunListener {

	/** Prefix of every line printed by this listener. */
	public static final String PREFIX = "[global-state-leak] ";

	private GlobalState start;
	private String currentClass;
	/** Keys of the differences from {@link #start}, with where each was first seen. */
	private final Map<String, String> seen = new LinkedHashMap<String, String>();

	/** The window setting that the build gave the tests, see {@code .mvn/maven.config}; null if none. */
	private String window;

	@Override
	public void testRunStarted(Description description) {
		start = GlobalState.capture();
		window = System.getProperty("unbbayes.window");
	}

	/**
	 * Puts the window setting back after every test (#2995). A test that sets it in {@code @Before} and puts it back in
	 * {@code @After} clears it instead when {@code @Before} skips, as without a display, and then the tests after it would
	 * run with the other window.
	 */
	@Override
	public void testFinished(Description description) {
		if (window == null) {
			System.clearProperty("unbbayes.window");
		} else {
			System.setProperty("unbbayes.window", window);
		}
	}

	@Override
	public void testStarted(Description description) {
		String className = description.getClassName();
		if (className != null && !className.equals(currentClass)) {
			check("after " + (currentClass == null ? "start of run" : currentClass)
					+ " or in @BeforeClass of " + className);
			currentClass = className;
		}
	}

	@Override
	public void testRunFinished(Result result) {
		Map<String, String> now = check("after " + currentClass + " (end of run)");
		for (Map.Entry<String, String> entry : seen.entrySet()) {
			System.err.println(PREFIX + now.get(entry.getKey()) + " (first seen " + entry.getValue() + ")");
		}
	}

	/** @return the current differences from {@link #start}, by key */
	private Map<String, String> check(String where) {
		if (start == null) {
			start = GlobalState.capture();
		}
		Map<String, String> now = new HashMap<String, String>();
		for (String diff : start.diff(GlobalState.capture())) {
			int colon = diff.indexOf(": ");
			now.put(diff.startsWith("Window left open") || diff.startsWith("File left") ? diff
					: diff.substring(0, colon), diff);
		}
		seen.keySet().retainAll(now.keySet());
		for (Map.Entry<String, String> entry : now.entrySet()) {
			if (!seen.containsKey(entry.getKey())) {
				seen.put(entry.getKey(), where);
			}
		}
		return now;
	}
}
