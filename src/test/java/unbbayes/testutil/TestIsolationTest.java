package unbbayes.testutil;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTableProxyTest;

/**
 * Tests must not leak global state into the tests that run after them (issue #123).
 * Runs a test class in this JVM, then checks that a fresh node still behaves as it
 * does in a clean JVM.
 */
public class TestIsolationTest {

	/**
	 * {@link ProbabilisticTableProxyTest} switches table proxies on globally; afterwards a new
	 * table of two states reads {@code 1.0 0.0} instead of {@code 0.0 0.0}.
	 */
	@Test
	public void testProbabilisticTableProxyTestLeavesNewTablesEmpty() {
		Result result = JUnitCore.runClasses(ProbabilisticTableProxyTest.class);
		assertTrue(result.getFailures().toString(), result.wasSuccessful());

		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("a");
		node.appendState("b");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		assertEquals(table.getClass().getName(), 0.0, table.getValue(0), 0.0);
		assertEquals(table.getClass().getName(), 0.0, table.getValue(1), 0.0);
	}
}
