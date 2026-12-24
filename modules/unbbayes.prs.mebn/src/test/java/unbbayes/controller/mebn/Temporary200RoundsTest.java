package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;

/** Temporary, for #3366: 200 rounds on the virtual display. The next commit takes it out. */
public class Temporary200RoundsTest {

	@Test
	public void rounds() {
		long start = System.nanoTime();
		for (int i = 0; i < 200; i++) {
			Result result = JUnitCore.runClasses(ImpossibleFindingsWindowTest.class);
			assertEquals(result.getFailures().toString(), 0, result.getFailureCount());
			assertEquals("skipped", 0, result.getIgnoreCount()); // an assumption counts as passed: the time shows whether the tests ran
			assertEquals(4, result.getRunCount());
		}
		System.out.println("@@ 200 rounds of ImpossibleFindingsWindowTest in " + (System.nanoTime() - start) / 1000000000 + " s");
	}
}
