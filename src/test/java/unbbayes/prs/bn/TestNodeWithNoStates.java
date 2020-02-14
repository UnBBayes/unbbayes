/**
 * 
 */
package unbbayes.prs.bn;

import static org.junit.Assert.*;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class TestNodeWithNoStates {

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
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
		
		new JunctionTreeAlgorithm(net).run();
		
		assertTrue(child.getMarginalAt(0) >= -0.00005);
		assertTrue(child.getMarginalAt(0) <= 1.00005);
		assertTrue(child.getMarginalAt(1) >= -0.00005);
		assertTrue(child.getMarginalAt(1) <= 1.00005);
		assertEquals(1f, child.getMarginalAt(0) + child.getMarginalAt(1), 0.00005);
		
		assertEquals(1, parentWithoutState.getStatesSize());
		assertEquals(1f, parentWithoutState.getMarginalAt(0), 0.00005);
	}

}
