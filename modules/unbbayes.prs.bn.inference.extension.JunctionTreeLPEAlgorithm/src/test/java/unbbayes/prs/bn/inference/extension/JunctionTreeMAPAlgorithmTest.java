package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.GZIPNetIO;
import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.util.Debug;

/**
 * JUnit tests for
 * {@link unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm}.
 * 
 * @author Shou Matsumoto
 *
 */
public class JunctionTreeMAPAlgorithmTest {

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

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm#propagate()}.
	 */
	@Test
	public void testPropagate() throws Exception {

		// load the chest clinic example
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		assertNotNull(net);
		assertEquals(8, net.getNodeCount());

		// "manually" calculate the joint probability distribution of all nodes
		ProbabilisticTable jointProb = new ProbabilisticTable();
		for (Node node : net.getNodes()) {
			jointProb.addVariable(node);
		}

		// initialize with 1 (null value of multiplication)
		jointProb.fillTable(1f);

		// calculate the joint probability (product of conditional probabilities)
		for (Node node : net.getNodes()) {
			assertTrue("Node = " + node, node instanceof ProbabilisticNode);
			jointProb.opTab(((ProbabilisticNode) node).getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}
		// normalize the table after the multiplications
		jointProb.normalize();

		// make sure the sum is 1
		assertEquals(1d, jointProb.getSum(), 0.00005d);

		// find the most probable state from the joint probability table
		int maxIndex = 0;
		for (int currentIndex = 1; currentIndex < jointProb.tableSize(); currentIndex++) {
			if (jointProb.getValue(currentIndex) > jointProb.getValue(maxIndex)) {
				maxIndex = currentIndex;
			}
		}
		// translate the table index to states of nodes
		int[] mpeJoint = jointProb.getMultidimensionalCoord(maxIndex);

		// run the Most Probable Explanation Algorithm (MPE)
		// for comparison
		JunctionTreeMAPAlgorithm algorithm = new JunctionTreeMAPAlgorithm();
		algorithm.setNet(net);
		// initialize the algorithm
		algorithm.run();

		// make sure the clique potentials match with the joint probabilities
		for (Clique clique : algorithm.getJunctionTree().getCliques()) {

			// marginalize out the variables that are not present in the clique
			ProbabilisticTable jointProbClone = (ProbabilisticTable) jointProb.clone();
			Collection<INode> nodesToRemove = new ArrayList<>();
			for (int varIndex = 0; varIndex < jointProbClone.variableCount(); varIndex++) {
				Node node = (Node) jointProbClone.getVariableAt(varIndex);
				if (!clique.getNodesList().contains(node)) {
					nodesToRemove.add(node);
				}
			}
			for (INode node : nodesToRemove) {
				jointProbClone.removeVariable(node);
			}

			// compare with the clique table
			PotentialTable cliqueTable = clique.getProbabilityFunction();
			assertEquals(cliqueTable.toString(), cliqueTable.tableSize(), jointProbClone.tableSize());
			for (int cliqueCell = 0; cliqueCell < cliqueTable.tableSize(); cliqueCell++) {
				// convert the cell index of clique table to cell index of joint table
				int jointCell = jointProbClone.translateTableIndex(cliqueTable, cliqueCell);
				assertTrue("Clique = " + cliqueTable + ", joint = " + jointProbClone + ", cell = " + cliqueCell,
						jointCell >= 0);
				// make sure the values in that cell are the same
				assertEquals("Clique = " + cliqueTable + ", joint = " + jointProbClone + ", cell = " + cliqueCell,
						jointProbClone.getValue(jointCell), cliqueTable.getValue(cliqueCell), 0.00005f);
			}
		}

		// calculate the MPE without evidence
		algorithm.propagate();

		// marginal probabilities of the MPE were set to 100%.
		// make sure they match with the ones obtained from the joint probability
		for (int varIndex = 0; varIndex < mpeJoint.length; varIndex++) {

			// extract the node associated with the current index
			ProbabilisticNode node = (ProbabilisticNode) jointProb.getVariableAt(varIndex);

			// the most probable state
			int mpeState = mpeJoint[varIndex];

			// assert that the MPE state is set to 100% by the algorithm
			assertEquals("Node = " + node + ", marginal = " + node.getMarginalAt(mpeState), 1f,
					node.getMarginalAt(mpeState), 0.00005f);
		}

		// find the MPE state given Asia,Xray = state 1.
		((ProbabilisticNode) net.getNode("Asia")).addFinding(1);
		((ProbabilisticNode) net.getNode("Xray")).addFinding(1);
		algorithm.propagate();

		// find the MPE and respective probability from the joint prob.
		maxIndex = -1;
		float maxProb = Float.NaN;
		for (int currentIndex = 0; currentIndex < jointProb.tableSize(); currentIndex++) {
			if (maxIndex < 0 || jointProb.getValue(currentIndex) > jointProb.getValue(maxIndex)) {
				// check the states of the given nodes
				int[] states = jointProb.getMultidimensionalCoord(currentIndex);
				// check that Asia = state 1
				if (states[jointProb.getVariableIndex(net.getNode("Asia"))] == 1
						// check that Xray = state 1
						&& states[jointProb.getVariableIndex(net.getNode("Xray"))] == 1) {
					maxIndex = currentIndex;
					maxProb = jointProb.getValue(maxIndex);
				}
			}
		}
		// translate the table index to states of nodes
		mpeJoint = jointProb.getMultidimensionalCoord(maxIndex);

		// make sure the MPE match
		for (int varIndex = 0; varIndex < mpeJoint.length; varIndex++) {

			// extract the node associated with the current index
			ProbabilisticNode node = (ProbabilisticNode) jointProb.getVariableAt(varIndex);

			// the most probable state
			int mpeState = mpeJoint[varIndex];

			// assert that the MPE state is set to 100% by the algorithm
			assertEquals("Node = " + node + ", marginal = " + node.getMarginalAt(mpeState), 1f,
					node.getMarginalAt(mpeState), 0.00005f);
		}

		// make sure the joint probability of the MPE
		// is present in the root clique.
		float maxProbCliqueTable = algorithm.getJunctionTree().getN();
		assertEquals(maxProb, maxProbCliqueTable, 0.000005f);

	}

	/**
	 * Regression test for
	 * {@link unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm#propagate()}
	 * to check for underflows that were happening to a large network.
	 */
	@Test
	public void testRegressionUnderflow() throws Exception {

		ProbabilisticNetwork net = (ProbabilisticNetwork) new GZIPNetIO()
				.load(new File(getClass().getResource("/underflowTest.net.gz").toURI()));

		assertFalse(net.getNodes().isEmpty());
		assertFalse(net.getEdges().isEmpty());

		// run the junction tree MPE algorithm
		JunctionTreeMAPAlgorithm algorithm = new JunctionTreeMAPAlgorithm(net);
		algorithm.run();
		algorithm.propagate();

		// make sure the marginals are not infinite nor NaN
		for (Node node : net.getNodes()) {
			// make sure at least 1 state is at 100%
			boolean hasMPE = false;
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertFalse("Node = " + node + ", state = " + state,
						Float.isInfinite(((ProbabilisticNode) node).getMarginalAt(state)));
				assertFalse("Node = " + node + ", state = " + state,
						Float.isNaN(((ProbabilisticNode) node).getMarginalAt(state)));
				if (((ProbabilisticNode) node).getMarginalAt(state) >= (1f - 0.00005f)) {
					hasMPE = true;
				}
			}
			assertTrue("Node = " + node, hasMPE);
		}
	}
}
