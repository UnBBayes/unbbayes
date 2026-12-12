package unbbayes.testutil;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.MainTest;
import unbbayes.example.TextModeRunnerTest;
import unbbayes.gui.LoadWarningsDialogTest;
import unbbayes.io.CountCompatibleNetIOTest;
import unbbayes.io.DneIOTest;
import unbbayes.io.GZIPNetIOTest;
import unbbayes.io.LoadWarningMessagesTest;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithmTest;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTableProxyTest;
import unbbayes.prs.bn.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithmTest;
import unbbayes.prs.bn.TestNodeWithNoStates;
import unbbayes.prs.bn.cpt.impl.AddStateToParentRegressionTest;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunctionTest;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.util.Debug;
import unbbayes.util.PositionAdjustmentUtilsTest;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithmTest;
import unbbayes.util.extension.bn.inference.ChainOfResponsibilityInferenceDelegatorTest;
import unbbayes.util.random.RandomNetworkGeneratorTest;

/**
 * Tests must not leak global state into the tests that run after them (issue #123). Runs each
 * test class that changes global state in this JVM, then checks that the {@link GlobalState} is
 * the same as before and that a fresh node still behaves as it does in a clean JVM.
 * <p>
 * Add a class here when it starts changing global state (static flags, singletons, default
 * locale, system properties, look and feel, windows); the
 * {@link GlobalStateLeakListener} prints the classes that leave something behind.
 */
@RunWith(Parameterized.class)
public class TestIsolationTest {

	/** Test classes known to change global state, directly or through the code they run. */
	@Parameters(name = "{0}")
	public static Collection<Object[]> classes() {
		List<Object[]> classes = new ArrayList<Object[]>();
		for (Class<?> c : Arrays.<Class<?>>asList(
				ProbabilisticTableProxyTest.class,
				TestNodeWithNoStates.class,
				TextModeRunnerTest.class,
				ChainOfResponsibilityInferenceDelegatorTest.class,
				LoadWarningsDialogTest.class,
				LoadWarningMessagesTest.class,
				MainTest.class,
				CountCompatibleNetIOTest.class,
				DneIOTest.class,
				GZIPNetIOTest.class,
				IterativeSecondOrderJunctionTreeAlgorithmTest.class,
				SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithmTest.class,
				AddStateToParentRegressionTest.class,
				NormalizeTableFunctionTest.class,
				PositionAdjustmentUtilsTest.class,
				CPTMutualInformationAlgorithmTest.class,
				RandomNetworkGeneratorTest.class)) {
			classes.add(new Object[] { c.getSimpleName(), c });
		}
		return classes;
	}

	/** Whatever the class under test leaves behind is put back, so that this test cannot leak either. */
	@Rule
	public final RestoreGlobalState globalState = new RestoreGlobalState();

	private final Class<?> testClass;

	public TestIsolationTest(String name, Class<?> testClass) {
		this.testClass = testClass;
	}

	@Test
	public void testLeavesNoGlobalState() {
		// start from the debug flag and table factory settings of a fresh JVM, in case a test that
		// ran earlier in this JVM leaked them (otherwise a leak of the same value would go unnoticed)
		Debug.setDebug(false);
		@SuppressWarnings("deprecation")
		ProbabilisticTableFactory fresh = new ProbabilisticTableFactory() {};
		ProbabilisticTableFactory factory = (ProbabilisticTableFactory) ProbabilisticTableFactory.getInstance();
		factory.setUseProxy(fresh.isUseProxy());
		factory.setAllZeroConstant(fresh.isAllZeroConstant());
		factory.setUniformMode(fresh.isUniformMode());

		GlobalState before = GlobalState.capture();
		new JUnitCore().run(testClass);
		List<String> diffs = before.diff(GlobalState.capture());
		assertTrue(testClass.getName() + " left global state behind: " + diffs, diffs.isEmpty());

		// ProbabilisticTableProxyTest used to switch table proxies on for good: a new two-state
		// table then read "1.0 0.0" instead of "0.0 0.0"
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
