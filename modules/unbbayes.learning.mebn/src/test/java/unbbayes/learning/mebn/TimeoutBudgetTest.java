package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;

/** The per-test time limit of #2600: a hang fails within its budget and names the test and the case; budgets and the scale are read strictly. */
public class TimeoutBudgetTest {

	/**
	 * A test that hangs on a named case. It runs only when the test below arms it through {@link JUnitCore}; run any other way (CI's shards
	 * run nested classes too) it is skipped, so it never fails a build on its own.
	 */
	public static class Hangs {
		/** Set by {@link TimeoutBudgetTest#aHangFailsWithinItsBudgetAndNamesTheTestAndTheCase} just around its own run. */
		static volatile boolean armed;

		@Rule
		public final TimeoutBudget budget = new TimeoutBudget(Hangs.class, 0.5, 1.0);

		/** Set once the test has timed out, so the abandoned thread stops spinning. */
		static volatile boolean release;

		@Test
		public void spins() {
			Assume.assumeTrue("runs only from TimeoutBudgetTest", armed);
			TimeoutBudget.at("world-x A3(e7), query 4");
			long sink = 0;
			while (!release) { // ignores interrupts, like a busy engine loop
				sink++;
			}
			assertTrue(sink > 0);
		}
	}

	/** A test that ends in time: the rule must not get in its way. */
	public static class Quick {
		@Rule
		public final TimeoutBudget budget = new TimeoutBudget(Quick.class, 5, 1.0);

		@Test
		public void ends() {
			assertEquals(4, 2 + 2);
		}
	}

	@Test
	public void aHangFailsWithinItsBudgetAndNamesTheTestAndTheCase() throws Exception {
		File out = new File(TimeoutBudget.REPORT_DIR, Hangs.class.getName() + ".txt");
		Files.deleteIfExists(out.toPath());
		long start = System.nanoTime();
		Result r;
		Hangs.armed = true;
		try {
			r = JUnitCore.runClasses(Hangs.class);
		} finally {
			Hangs.armed = false;
			Hangs.release = true;
		}
		double seconds = (System.nanoTime() - start) / 1e9;
		assertEquals(1, r.getFailureCount());
		String message = r.getFailures().get(0).getMessage();
		assertTrue(message, message.startsWith("[method-timeout] " + Hangs.class.getName() + "#spins exceeded 0.5 s"));
		assertTrue(message, message.contains("case: world-x A3(e7), query 4"));
		assertTrue("took " + seconds + " s", seconds < 10);
		String report = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
		assertTrue(report, report.contains("case: world-x A3(e7), query 4"));
		assertTrue("the stuck thread's stack: " + report, report.contains("TimeoutBudgetTest$Hangs.spins"));
		assertTrue(report, report.contains("all threads:"));
	}

	@Test
	public void runOnItsOwnTheHangingTestIsSkipped() {
		Result r = JUnitCore.runClasses(Hangs.class);
		assertTrue(r.getFailures().toString(), r.wasSuccessful());
		assertEquals(1, r.getRunCount()); // JUnit 4.12 counts an assumption failure as a run that did not fail
	}

	@Test
	public void aTestThatEndsInTimePasses() {
		Result r = JUnitCore.runClasses(Quick.class);
		assertTrue(r.getFailures().toString(), r.wasSuccessful());
	}

	@Test
	public void theScaleMultipliesTheBudget() {
		assertEquals(1.0, TimeoutBudget.scale(null), 0);
		assertEquals(1.0, TimeoutBudget.scale(" "), 0);
		assertEquals(2.5, TimeoutBudget.scale("2.5"), 0);
		assertEquals(3000, new TimeoutBudget(Quick.class, 1.5, 2).millis());
		for (String bad : new String[] { "0", "-1", "abc" }) {
			try {
				TimeoutBudget.scale(bad);
				fail("accepted scale " + bad);
			} catch (IllegalArgumentException expected) {
				// NumberFormatException is one too
			}
		}
	}

	@Test
	public void aClassWithoutAMethodBudgetIsRefused() {
		Properties p = new Properties();
		p.setProperty("class." + Quick.class.getName(), "60"); // a class budget is #2611's, not a per-test one
		try {
			TimeoutBudget.budget(Quick.class, p);
			fail("no method budget, but accepted");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("method." + Quick.class.getName()));
		}
		p.setProperty("method." + Quick.class.getName(), "0");
		try {
			TimeoutBudget.budget(Quick.class, p);
			fail("a budget of 0 s was accepted");
		} catch (IllegalStateException expected) {
			// must be positive
		}
	}

	@Test
	public void theCommittedFileHasABudgetForEveryClassThatUsesTheRule() {
		Properties p = TimeoutBudget.load();
		assertTrue(TimeoutBudget.budget(RoundTripTest.class, p) > 0);
		assertTrue(TimeoutBudget.budget(H9Test.class, p) > 0);
	}
}
