package unbbayes.prs.bn.cpt.impl;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * <p>
 * This is a regression test to verify that the following issue is not returning
 * again:
 * </p>
 * <p>
 * When we add a new state to a parent node, the CPT of the child was
 * automatically converted to a constant CPT (i.e., the conditional
 * probabilities were not numerically dependent to the value of the parents
 * anymore).
 * </p>
 * 
 * @author Shou Matsumoto
 */
public class AddStateToParentRegressionTest {

	private static boolean debugMode = true;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	@Before
	public void setUp() throws Exception {
	}

	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Main regression test that creates a simple network X->Z<-Y, adds a state
	 * to X and verifies that the CPT of Z was not modified to a "constant" CPT.
	 * The CPT of Y will look like the following:
	 * 
	 * <pre>
	 * --------------------------
	 * | -- | y1 | y1 | y2 | y2 |
	 * | -- | x1 | x2 | x1 | x2 |
	 * --------------------------
	 * | z1 | .9 | .4 | .7 | .5 |
	 * | z2 | .1 | .6 | .3 | .5 |
	 * --------------------------
	 * </pre>
	 * 
	 * <pre>
	 * -----------
	 * | x1 | .8 |
	 * | x2 | .2 |
	 * -----------
	 * </pre>
	 * 
	 * <pre>
	 * -----------
	 * | y1 | .6 |
	 * | y2 | .4 |
	 * -----------
	 * </pre>
	 * 
	 * The CPT of Z after appending a new state to X should look like:
	 * 
	 * <pre>
	 * ------------------------------------
	 * | -- | y1 | y1 | y1 | y2 | y2 | y2 |
	 * | -- | x1 | x2 | x3 | x1 | x2 | x3 |
	 * ------------------------------------
	 * | z1 | .9 | .4 | .? | .7 | .5 | .? |
	 * | z2 | .1 | .6 | .? | .3 | .5 | .? |
	 * ------------------------------------
	 * </pre>
	 * 
	 * The value of ? should be the average (sum-normalization) of the other
	 * states of X.
	 * 
	 * @throws Exception
	 */
	@Test
	public final void test() throws Exception {

		// create a network with 2 nodes X->Z<-Y with 2 states
		ProbabilisticNetwork net = new ProbabilisticNetwork(
				getClass().getSimpleName());

		// Create node X
		ProbabilisticNode nodeX = new ProbabilisticNode();
		nodeX.setName("X");
		// append states until we reach 2
		for (int suffixNumber = 1; nodeX.getStatesSize() < 2; suffixNumber++) {
			nodeX.appendState("newState" + suffixNumber);
		}
		assertEquals(2, nodeX.getStatesSize());
		// make sure the CPT is initialized
		if (nodeX.getProbabilityFunction().getVariablesSize() < 1) {
			nodeX.getProbabilityFunction().addVariable(nodeX);
		}
		// 1st & only variable in the table must be the node itself
		assertEquals(1, nodeX.getProbabilityFunction().getVariablesSize());
		assertEquals(nodeX, nodeX.getProbabilityFunction().getVariableAt(0));
		// actual insert the node to the network
		net.addNode(nodeX);

		// Create node Y
		ProbabilisticNode nodeY = new ProbabilisticNode();
		nodeY.setName("Y");
		// append states until we reach 2
		for (int suffixNumber = 1; nodeY.getStatesSize() < 2; suffixNumber++) {
			nodeY.appendState("newState" + suffixNumber);
		}
		assertEquals(2, nodeY.getStatesSize());
		// make sure the CPT is initialized
		if (nodeY.getProbabilityFunction().getVariablesSize() < 1) {
			nodeY.getProbabilityFunction().addVariable(nodeY);
		}
		// 1st & only variable in the table must be the node itself
		assertEquals(1, nodeY.getProbabilityFunction().getVariablesSize());
		assertEquals(nodeY, nodeY.getProbabilityFunction().getVariableAt(0));
		// actual insert the node to the network
		net.addNode(nodeY);

		// Create node Z
		ProbabilisticNode nodeZ = new ProbabilisticNode();
		nodeZ.setName("Z");
		// append states until we reach 2
		for (int suffixNumber = 1; nodeZ.getStatesSize() < 2; suffixNumber++) {
			nodeZ.appendState("newState" + suffixNumber);
		}
		assertEquals(2, nodeZ.getStatesSize());
		// make sure the CPT is initialized
		if (nodeZ.getProbabilityFunction().getVariablesSize() < 1) {
			nodeZ.getProbabilityFunction().addVariable(nodeZ);
		}
		// 1st & only variable in the table must be the node itself
		assertEquals(1, nodeZ.getProbabilityFunction().getVariablesSize());
		assertEquals(nodeZ, nodeZ.getProbabilityFunction().getVariableAt(0));
		// actual insert the node to the network
		net.addNode(nodeZ);

		// add arc X->Z
		net.addEdge(new Edge(nodeX, nodeZ));
		// add arc Y->Z
		net.addEdge(new Edge(nodeY, nodeZ));

		// check table sizes
		assertEquals(2, nodeX.getProbabilityFunction().tableSize());
		assertEquals(2, nodeY.getProbabilityFunction().tableSize());
		assertEquals(8, nodeZ.getProbabilityFunction().tableSize());

		/**
		 * Set CPT of X as:
		 * 
		 * <pre>
		 * -----------
		 * | x1 | .8 |
		 * | x2 | .2 |
		 * -----------
		 * </pre>
		 */
		nodeX.getProbabilityFunction().setValue(0, .8f);
		nodeX.getProbabilityFunction().setValue(1, .2f);

		/**
		 * Set CPT of Y as:
		 * 
		 * <pre>
		 * -----------
		 * | y1 | .6 |
		 * | y2 | .4 |
		 * -----------
		 * </pre>
		 */
		nodeY.getProbabilityFunction().setValue(0, .6f);
		nodeY.getProbabilityFunction().setValue(1, .4f);

		/**
		 * Set CPT of Z as:
		 * 
		 * <pre>
		 * --------------------------
		 * | -- | y1 | y1 | y2 | y2 |
		 * | -- | x1 | x2 | x1 | x2 |
		 * --------------------------
		 * | z1 | .9 | .4 | .7 | .5 |
		 * | z2 | .1 | .6 | .3 | .5 |
		 * --------------------------
		 * </pre>
		 */
		nodeZ.getProbabilityFunction().setValue(0, .9f);
		nodeZ.getProbabilityFunction().setValue(1, .1f);
		nodeZ.getProbabilityFunction().setValue(2, .4f);
		nodeZ.getProbabilityFunction().setValue(3, .6f);
		nodeZ.getProbabilityFunction().setValue(4, .7f);
		nodeZ.getProbabilityFunction().setValue(5, .3f);
		nodeZ.getProbabilityFunction().setValue(6, .5f);
		nodeZ.getProbabilityFunction().setValue(7, .5f);

		// append new state to X
		nodeX.appendState("x3");

		/**
		 * Make sure the resulting table looks like this:
		 * 
		 * <pre>
		 * ------------------------------------
		 * | -- | y1 | y1 | y1 | y2 | y2 | y2 |
		 * | -- | x1 | x2 | x3 | x1 | x2 | x3 |
		 * ------------------------------------
		 * | z1 | .9 | .4 | p1 | .7 | .5 | p3 |
		 * | z2 | .1 | .6 | p2 | .3 | .5 | p4 |
		 * ------------------------------------
		 * </pre>
		 * 
		 * Note:
		 * <ul>
		 * <li>p1 = (.9 + .4)/((.9 + .4) + (.1 + .6))</li>
		 * <li>p2 = (.1 + .6)/((.9 + .4) + (.1 + .6))</li>
		 * <li>p3 = (.7 + .5)/((.7 + .5) + (.3 + .5))</li>
		 * <li>p4 = (.3 + .5)/((.7 + .5) + (.3 + .5))</li>
		 * </ul>
		 */

		float p1 = (.9f + .4f) / ((.9f + .4f) + (.1f + .6f));
		float p2 = (.1f + .6f) / ((.9f + .4f) + (.1f + .6f));
		float p3 = (.7f + .5f) / ((.7f + .5f) + (.3f + .5f));
		float p4 = (.3f + .5f) / ((.7f + .5f) + (.3f + .5f));

		// values in the same column must sum up to 1
		assertEquals(1f, p1 + p2, 0.00005f);
		assertEquals(1f, p3 + p4, 0.00005f);

		// check the values in all 12 cells
		assertEquals(12, nodeZ.getProbabilityFunction().tableSize());
		assertEquals(.9f, nodeZ.getProbabilityFunction().getValue(0), 0.00005f);
		assertEquals(.1f, nodeZ.getProbabilityFunction().getValue(1), 0.00005f);
		assertEquals(.4f, nodeZ.getProbabilityFunction().getValue(2), 0.00005f);
		assertEquals(.6f, nodeZ.getProbabilityFunction().getValue(3), 0.00005f);
		assertEquals(p1, nodeZ.getProbabilityFunction().getValue(4), 0.00005f);
		assertEquals(p2, nodeZ.getProbabilityFunction().getValue(5), 0.00005f);
		assertEquals(.7f, nodeZ.getProbabilityFunction().getValue(6), 0.00005f);
		assertEquals(.3f, nodeZ.getProbabilityFunction().getValue(7), 0.00005f);
		assertEquals(.5f, nodeZ.getProbabilityFunction().getValue(8), 0.00005f);
		assertEquals(.5f, nodeZ.getProbabilityFunction().getValue(9), 0.00005f);
		assertEquals(p3, nodeZ.getProbabilityFunction().getValue(10), 0.00005f);
		assertEquals(p4, nodeZ.getProbabilityFunction().getValue(11), 0.00005f);

	}

}
