package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.testutil.RestoreGlobalState;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class TestNodeWithNoStates {

	private static boolean debugMode;
	private static boolean tableProxyFlagBackup;

	/** Restores the table factory and other global settings after each test, so that
	 * {@link #testWithProxy()} does not switch proxies on for the other tests of this class (issue #123). */
	@Rule
	public final RestoreGlobalState globalState = new RestoreGlobalState();

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);

		tableProxyFlagBackup = ((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).isUseProxy();
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(tableProxyFlagBackup);
		Debug.setDebug(debugMode);
	}

	@Test
	public final void test() throws Exception {
		
		// create network with a node with no states.
		
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		
		ProbabilisticNode parentWithoutState = new ProbabilisticNode();
		parentWithoutState.setName("parentWithoutState");
		parentWithoutState.getProbabilityFunction().addVariable(parentWithoutState);
		net.addNode(parentWithoutState);
		
		ProbabilisticNode child = new ProbabilisticNode();
		child.setName("child");
		child.appendState("false");
		child.appendState("true");
		child.getProbabilityFunction().addVariable(child);
		net.addNode(child);
		
		net.addEdge(new Edge(parentWithoutState, child));
		
		// make sure the size of the cpts are the expected values at this point
		assertEquals(0, parentWithoutState.getProbabilityFunction().tableSize());
		assertEquals(0, child.getProbabilityFunction().tableSize());
		
		// JT shall automatically fix empty nodes
		new JunctionTreeAlgorithm(net).run();
		
		assertTrue(child.getMarginalAt(0) >= -0.00005);
		assertTrue(child.getMarginalAt(0) <= 1.00005);
		assertTrue(child.getMarginalAt(1) >= -0.00005);
		assertTrue(child.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, child.getMarginalAt(0) + child.getMarginalAt(1), 0.00005);
		
		assertEquals(1, parentWithoutState.getStatesSize());
		assertEquals(1f, parentWithoutState.getMarginalAt(0), 0.00005);
		
		// make sure the size of the cpts are fine
		assertEquals(1, parentWithoutState.getProbabilityFunction().tableSize());
		assertEquals(2, child.getProbabilityFunction().tableSize());
		
	}
	
	@Test
	public final void testWithProxy() throws Exception {
		

		// enable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(true);
		
		// create network with a node with no states.
		
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		
		ProbabilisticNode parentWithoutState = new ProbabilisticNode();
		parentWithoutState.setName("parentWithoutState");
		parentWithoutState.getProbabilityFunction().addVariable(parentWithoutState);
		net.addNode(parentWithoutState);
		
		ProbabilisticNode child = new ProbabilisticNode();
		child.setName("child");
		child.appendState("false");
		child.appendState("true");
		child.getProbabilityFunction().addVariable(child);
		net.addNode(child);
		
		net.addEdge(new Edge(parentWithoutState, child));
		
		assertTrue(child.getProbabilityFunction() instanceof ProbabilisticTableProxy);
		assertTrue(parentWithoutState.getProbabilityFunction() instanceof ProbabilisticTableProxy);
		
		// make sure the size of the cpts are the expected values at this point
		assertEquals(0, parentWithoutState.getProbabilityFunction().tableSize());
		assertEquals(0, child.getProbabilityFunction().tableSize());
		
		// JT shall automatically fix empty nodes
		new JunctionTreeAlgorithm(net).run();
		
		assertTrue(child.getMarginalAt(0) >= -0.00005);
		assertTrue(child.getMarginalAt(0) <= 1.00005);
		assertTrue(child.getMarginalAt(1) >= -0.00005);
		assertTrue(child.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, child.getMarginalAt(0) + child.getMarginalAt(1), 0.00005);
		
		assertEquals(1, parentWithoutState.getStatesSize());
		assertEquals(1f, parentWithoutState.getMarginalAt(0), 0.00005);
		
		// make sure the size of the cpts are fine
		assertEquals(1, parentWithoutState.getProbabilityFunction().tableSize());
		assertEquals(2, child.getProbabilityFunction().tableSize());
		
	}

}
