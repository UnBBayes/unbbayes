package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * Unit test for {@link CPTMutualInformationAlgorithm}
 * 
 * @author cardialfly
 */
public class CPTMutualInformationAlgorithmTest {

	private long seed = 1604111527706L;//System.currentTimeMillis(); // 1604110896614L

	private Random rand = new Random(seed);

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
	 * {@link unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm#getMutualInformation(unbbayes.prs.INode, unbbayes.prs.INode)}.
	 */
	@Test
	public void testGetMutualInformation() throws Exception {

		// the Bayes net to test
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic3.net").toURI()));
		assertNotNull(net);
		assertTrue(net.getNodeCount() > 0);

		// same net, but different object instance
		// (to avoid collateral effects when comparing algorithms)
		ProbabilisticNetwork netToTest = (ProbabilisticNetwork) new NetIO()
				.load(new File(
						getClass().getResource("/ChestClinic3.net").toURI()));
		assertNotNull(netToTest);
		assertEquals(net.getNodeCount(), netToTest.getNodeCount());
		assertEquals(net.getEdges().size(), netToTest.getEdges().size());

		// the object to test
		CPTMutualInformationAlgorithm algorithmToTest = new CPTMutualInformationAlgorithm(
				new JunctionTreeAlgorithm(netToTest));
//		algorithmToTest.addInferencceAlgorithmListener(
//				JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		algorithmToTest.run();

		// just compare with junction tree algorithm
		JunctionTreeAlgorithm jtAlgorithm = new JunctionTreeAlgorithm(net);
//		jtAlgorithm.addInferencceAlgorithmListener(
//				JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		jtAlgorithm.run();

		// test prior prob
		for (Node child : net.getNodes()) {

			// extract the child in respective net
			Node childToTest = netToTest.getNode(child.getName());
			assertNotNull("Seed = " + seed + ", Child = " + child, childToTest);

			assertEquals("Seed = " + seed + ", Child = " + child,
					child.getParentNodes().size(),
					childToTest.getParentNodes().size());

			for (INode parent1 : child.getParentNodes()) {

				// extract the parent in respective net
				Node parent1ToTest = netToTest.getNode(parent1.getName());
				assertNotNull("Seed = " + seed + ", Parent1 = " + parent1,
						parent1ToTest);

				// mutual info to test
				// randomly switch argument order
				double mutualInfoToTest = Double.NaN;
				double mutualInfo = Double.NaN;
				if (rand.nextBoolean()) {
					mutualInfo = jtAlgorithm.getMutualInformation(child,
							parent1);
					mutualInfoToTest = algorithmToTest
							.getMutualInformation(childToTest, parent1ToTest);
				} else {
					mutualInfo = jtAlgorithm.getMutualInformation(parent1,
							child);
					mutualInfoToTest = algorithmToTest
							.getMutualInformation(parent1ToTest, childToTest);
				}
				assertFalse("Seed = " + seed + ", child = " + child
						+ ", parent1 = " + parent1, Double.isNaN(mutualInfo));
				assertFalse("Seed = " + seed + ", child = " + child
						+ ", parent1 = " + parent1,
						Double.isNaN(mutualInfoToTest));

				// compare mutual info
				assertEquals("Seed = " + seed + ", child = " + child
						+ ", parent1 = " + parent1, mutualInfo,
						mutualInfoToTest, 0.05f);

				for (INode parent2 : child.getParentNodes()) {
					if (parent1.equals(parent2)) {
						continue;
					}
					// extract the parent in respective net
					Node parent2ToTest = netToTest.getNode(parent2.getName());
					assertNotNull("Seed = " + seed + ", Parent2 = " + parent2,
							parent2ToTest);

					// calculate mutual info of parents with common child
					if (rand.nextBoolean()) {
						mutualInfo = jtAlgorithm.getMutualInformation(parent1,
								parent2);
						mutualInfoToTest = algorithmToTest.getMutualInformation(
								parent1ToTest, parent2ToTest);
					} else {
						mutualInfo = jtAlgorithm.getMutualInformation(parent2,
								parent1);
						mutualInfoToTest = algorithmToTest.getMutualInformation(
								parent2ToTest, parent1ToTest);
					}
					assertFalse(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1,
							Double.isNaN(mutualInfo));
					assertFalse(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1,
							Double.isNaN(mutualInfoToTest));

					// compare mutual info
					assertEquals(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1 + ", parent2 = "
									+ parent2,
							mutualInfo, mutualInfoToTest, 0.05f);
				}
			}
		}

		// add evidence randomly
		for (Node node : net.getNodes()) {
			if (rand.nextBoolean()) {
				continue;
			}
			ProbabilisticNode evidenceNode = (ProbabilisticNode) node;
			assertNotNull("Seed = " + seed, evidenceNode);
			ProbabilisticNode evidenceNodeToTest = (ProbabilisticNode) netToTest
					.getNode(node.getName());
			assertNotNull("Seed = " + seed, evidenceNodeToTest);

			assertEquals("Seed = " + seed, evidenceNode.getName(),
					evidenceNodeToTest.getName());

			int evidenceIndex = rand.nextInt(evidenceNode.getStatesSize());
			evidenceNode.addFinding(evidenceIndex);
			evidenceNodeToTest.addFinding(evidenceIndex);
		}

		// propagate the evidence
		algorithmToTest.propagate();
		jtAlgorithm.propagate();

		// test posterior prob
		for (Node child : net.getNodes()) {

			// extract the child in respective net
			Node childToTest = netToTest.getNode(child.getName());
			assertNotNull("Seed = " + seed + ", Child = " + child, childToTest);

			assertEquals("Seed = " + seed + ", Child = " + child,
					child.getParentNodes().size(),
					childToTest.getParentNodes().size());

			for (INode parent1 : child.getParentNodes()) {

				// extract the parent in respective net
				Node parent1ToTest = netToTest.getNode(parent1.getName());
				assertNotNull("Seed = " + seed + ", Parent1 = " + parent1,
						parent1ToTest);

				// mutual info to test
				// randomly switch argument order
				double mutualInfoToTest = Double.NaN;
				double mutualInfo = Double.NaN;
				if (rand.nextBoolean()) {
					mutualInfo = jtAlgorithm.getMutualInformation(child,
							parent1);
					mutualInfoToTest = algorithmToTest
							.getMutualInformation(child, parent1);
				} else {
					mutualInfo = jtAlgorithm.getMutualInformation(parent1,
							child);
					mutualInfoToTest = algorithmToTest
							.getMutualInformation(parent1, child);
				}
				assertFalse("Seed = " + seed + ", child = " + child
						+ ", parent1 = " + parent1, Double.isNaN(mutualInfo));
				assertFalse("Seed = " + seed + ", child = " + child
						+ ", parent1 = " + parent1,
						Double.isNaN(mutualInfoToTest));

				// compare mutual info
				assertEquals("Seed = " + seed + ", child = " + child
						+ ", parent1 = " + parent1, mutualInfo,
						mutualInfoToTest, 0.2f);

				for (INode parent2 : child.getParentNodes()) {
					if (parent1.equals(parent2)) {
						continue;
					}
					// extract the parent in respective net
					Node parent2ToTest = netToTest.getNode(parent2.getName());
					assertNotNull("Seed = " + seed + ", Parent2 = " + parent2,
							parent2ToTest);

					// calculate mutual info of parents with common child
					if (rand.nextBoolean()) {
						mutualInfo = jtAlgorithm.getMutualInformation(parent1,
								parent2);
						mutualInfoToTest = algorithmToTest
								.getMutualInformation(parent1, parent2);
					} else {
						mutualInfo = jtAlgorithm.getMutualInformation(parent2,
								parent1);
						mutualInfoToTest = algorithmToTest
								.getMutualInformation(parent2, parent1);
					}
					assertFalse(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1,
							Double.isNaN(mutualInfo));
					assertFalse(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1,
							Double.isNaN(mutualInfoToTest));

					// compare mutual info
					assertEquals(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1 + ", parent2 = "
									+ parent2,
							mutualInfo, mutualInfoToTest, 0.25f);
				}
			}
		}
	}

	/**
	 * Test method for
	 * {@link unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm#getApproximateLocalJointProbability(unbbayes.prs.bn.ProbabilisticNode, unbbayes.prs.bn.ProbabilisticNode)}.
	 */
	@Test
	public void testGetApproximateLocalJointProbability() throws Exception {

		// the Bayes net to test
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic3.net").toURI()));
		assertNotNull(net);
		assertTrue(net.getNodeCount() > 0);

		// same net, but different object instance
		// (to avoid collateral effects when comparing algorithms)
		ProbabilisticNetwork netToTest = (ProbabilisticNetwork) new NetIO()
				.load(new File(
						getClass().getResource("/ChestClinic3.net").toURI()));
		assertNotNull(netToTest);
		assertEquals(net.getNodeCount(), netToTest.getNodeCount());
		assertEquals(net.getEdges().size(), netToTest.getEdges().size());

		// the object to test
		CPTMutualInformationAlgorithm algorithmToTest = new CPTMutualInformationAlgorithm(
				new JunctionTreeAlgorithm(netToTest));
//		algorithmToTest.addInferencceAlgorithmListener(
//				JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		algorithmToTest.run();

		// just compare with junction tree algorithm
		JunctionTreeAlgorithm jtAlgorithm = new JunctionTreeAlgorithm(net);
//		jtAlgorithm.addInferencceAlgorithmListener(
//				JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		jtAlgorithm.run();

		// test prior prob
		for (Node child : net.getNodes()) {

			// extract the child in respective net
			Node childToTest = netToTest.getNode(child.getName());
			assertNotNull("Seed = " + seed + ", Child = " + child, childToTest);

			assertEquals("Seed = " + seed + ", Child = " + child,
					child.getParentNodes().size(),
					childToTest.getParentNodes().size());

			for (INode parent1 : child.getParentNodes()) {

				// extract the parent in respective net
				Node parent1ToTest = netToTest.getNode(parent1.getName());
				assertNotNull("Seed = " + seed + ", Parent1 = " + parent1,
						parent1ToTest);

				// calculate joint probability of child and parent
				PotentialTable jointTable = null;
				// randomly switch order of args
				if (rand.nextBoolean()) {
					jointTable = algorithmToTest
							.getApproximateLocalJointProbability(
									(ProbabilisticNode) parent1ToTest,
									(ProbabilisticNode) childToTest);
				} else {
					jointTable = algorithmToTest
							.getApproximateLocalJointProbability(
									(ProbabilisticNode) childToTest,
									(ProbabilisticNode) parent1ToTest);
				}
				assertNotNull("Seed = " + seed + ", Parent1 = " + parent1,
						jointTable);
				assertEquals("Seed = " + seed + ", Parent1 = " + parent1, 2,
						jointTable.getVariablesSize());

				// compare with joint probability calculated by junction tree
				for (int cell = 0; cell < jointTable.tableSize(); cell++) {

					// extract the states of nodes in current cell
					int[] coord = jointTable.getMultidimensionalCoord(cell);

					// create a map representing the nodes and states of current
					// cell in joint table
					Map<ProbabilisticNode, Integer> nodeStateMap = new HashMap<ProbabilisticNode, Integer>();
					nodeStateMap.put(
							(ProbabilisticNode) net.getNode(
									jointTable.getVariableAt(0).getName()),
							coord[0]);
					nodeStateMap.put(
							(ProbabilisticNode) net.getNode(
									jointTable.getVariableAt(1).getName()),
							coord[1]);

					// use JT to calculate joint prob
					float prob = jtAlgorithm.getJointProbability(nodeStateMap);

					// compare joint probs
					assertEquals(
							"Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1,
							prob, jointTable.getValue(cell), 0.05f);
				}

				for (INode parent2 : child.getParentNodes()) {
					if (parent1.equals(parent2)) {
						continue;
					}
					// extract the parent in respective net
					Node parent2ToTest = netToTest.getNode(parent2.getName());
					assertNotNull("Seed = " + seed + ", Parent2 = " + parent2,
							parent2ToTest);

					// calculate joint probability of parents with common child
					jointTable = null;
					// randomly switch order of args
					if (rand.nextBoolean()) {
						jointTable = algorithmToTest
								.getApproximateLocalJointProbability(
										(ProbabilisticNode) parent1ToTest,
										(ProbabilisticNode) parent2ToTest);
					} else {
						jointTable = algorithmToTest
								.getApproximateLocalJointProbability(
										(ProbabilisticNode) parent2ToTest,
										(ProbabilisticNode) parent1ToTest);
					}
					assertNotNull("Seed = " + seed + ", Parent1 = " + parent1
							+ ", Parent2 = " + parent2, jointTable);
					assertEquals(
							"Seed = " + seed + ", Parent1 = " + parent1
									+ ", Parent2 = " + parent2,
							2, jointTable.getVariablesSize());
					assertTrue("Seed = " + seed + ", Parent1 = " + parent1,
							jointTable.getVariableIndex(parent1ToTest) >= 0);
					assertTrue("Seed = " + seed + ", Parent2 = " + parent2,
							jointTable.getVariableIndex(parent2ToTest) >= 0);

					// compare with joint probability calculated by junction
					// tree
					for (int cell = 0; cell < jointTable.tableSize(); cell++) {

						// extract the states of nodes in current cell
						int[] coord = jointTable.getMultidimensionalCoord(cell);

						// create a map representing the nodes and states of
						// current cell in joint table
						Map<ProbabilisticNode, Integer> nodeStateMap = new HashMap<ProbabilisticNode, Integer>();
						nodeStateMap.put(
								(ProbabilisticNode) net.getNode(
										jointTable.getVariableAt(0).getName()),
								coord[0]);
						nodeStateMap.put(
								(ProbabilisticNode) net.getNode(
										jointTable.getVariableAt(1).getName()),
								coord[1]);

						// use JT to calculate joint prob
						float prob = jtAlgorithm
								.getJointProbability(nodeStateMap);

						// compare joint probs
						assertEquals(
								"Seed = " + seed + ", child = " + child
										+ ", parent1 = " + parent1
										+ ", parent2 = " + parent2,
								prob, jointTable.getValue(cell), 0.05f);
					}

				}
			}

		}

		// add evidence randomly
		for (Node node : net.getNodes()) {
			if (rand.nextBoolean()) {
				continue;
			}
			ProbabilisticNode evidenceNode = (ProbabilisticNode) node;
			assertNotNull("Seed = " + seed, evidenceNode);
			ProbabilisticNode evidenceNodeToTest = (ProbabilisticNode) netToTest
					.getNode(node.getName());
			assertNotNull("Seed = " + seed, evidenceNodeToTest);

			assertEquals("Seed = " + seed, evidenceNode.getName(),
					evidenceNodeToTest.getName());

			int evidenceIndex = rand.nextInt(evidenceNode.getStatesSize());
			evidenceNode.addFinding(evidenceIndex);
			evidenceNodeToTest.addFinding(evidenceIndex);
		}

		// propagate the evidence
		algorithmToTest.propagate();
		jtAlgorithm.propagate();

		// test posterior prob
		for (Node child : net.getNodes()) {

			// extract the child in respective net
			Node childToTest = netToTest.getNode(child.getName());
			assertNotNull("Seed = " + seed + ", Child = " + child, childToTest);

			assertEquals("Seed = " + seed + ", Child = " + child,
					child.getParentNodes().size(),
					childToTest.getParentNodes().size());

			for (INode parent1 : child.getParentNodes()) {

				// extract the parent in respective net
				Node parent1ToTest = netToTest.getNode(parent1.getName());
				assertNotNull("Seed = " + seed + ", Parent1 = " + parent1,
						parent1ToTest);

				// calculate joint probability of child and parent
				PotentialTable jointTable = null;
				// randomly switch order of args
				if (rand.nextBoolean()) {
					jointTable = algorithmToTest
							.getApproximateLocalJointProbability(
									(ProbabilisticNode) parent1,
									(ProbabilisticNode) child);
				} else {
					jointTable = algorithmToTest
							.getApproximateLocalJointProbability(
									(ProbabilisticNode) child,
									(ProbabilisticNode) parent1);
				}
				assertNotNull("Seed = " + seed + ", Parent1 = " + parent1,
						jointTable);
				assertEquals("Seed = " + seed + ", Parent1 = " + parent1, 2,
						jointTable.getVariablesSize());

				// compare with joint probability calculated by junction tree
				for (int cell = 0; cell < jointTable.tableSize(); cell++) {

					// extract the states of nodes in current cell
					int[] coord = jointTable.getMultidimensionalCoord(cell);

					// create a map representing the nodes and states of current
					// cell in joint table
					Map<ProbabilisticNode, Integer> nodeStateMap = new HashMap<ProbabilisticNode, Integer>();
					nodeStateMap.put(
							(ProbabilisticNode) net.getNode(
									jointTable.getVariableAt(0).getName()),
							coord[0]);
					nodeStateMap.put(
							(ProbabilisticNode) net.getNode(
									jointTable.getVariableAt(1).getName()),
							coord[1]);

					// use JT to calculate joint prob
					float prob = jtAlgorithm.getJointProbability(nodeStateMap);

					// compare joint probs
					assertEquals(
							"Posterior. Seed = " + seed + ", child = " + child
									+ ", parent1 = " + parent1,
							prob, jointTable.getValue(cell), 0.3f);
				}

				for (INode parent2 : child.getParentNodes()) {
					if (parent1.equals(parent2)) {
						continue;
					}
					// extract the parent in respective net
					Node parent2ToTest = netToTest.getNode(parent2.getName());
					assertNotNull("Seed = " + seed + ", Parent2 = " + parent2,
							parent2ToTest);

					// calculate joint probability of parents with common child
					jointTable = null;
					// randomly switch order of args
					if (rand.nextBoolean()) {
						jointTable = algorithmToTest
								.getApproximateLocalJointProbability(
										(ProbabilisticNode) parent1,
										(ProbabilisticNode) parent2);
					} else {
						jointTable = algorithmToTest
								.getApproximateLocalJointProbability(
										(ProbabilisticNode) parent2,
										(ProbabilisticNode) parent1);
					}
					assertNotNull("Seed = " + seed + ", Parent1 = " + parent1
							+ ", Parent2 = " + parent2, jointTable);
					assertEquals(
							"Seed = " + seed + ", Parent1 = " + parent1
									+ ", Parent2 = " + parent2,
							2, jointTable.getVariablesSize());
					assertTrue("Seed = " + seed + ", Parent1 = " + parent1,
							jointTable.getVariableIndex(parent1ToTest) >= 0);
					assertTrue("Seed = " + seed + ", Parent2 = " + parent2,
							jointTable.getVariableIndex(parent2ToTest) >= 0);

					// compare with joint probability calculated by junction
					// tree
					for (int cell = 0; cell < jointTable.tableSize(); cell++) {

						// extract the states of nodes in current cell
						int[] coord = jointTable.getMultidimensionalCoord(cell);

						// create a map representing the nodes and states of
						// current cell in joint table
						Map<ProbabilisticNode, Integer> nodeStateMap = new HashMap<ProbabilisticNode, Integer>();
						nodeStateMap.put(
								(ProbabilisticNode) net.getNode(
										jointTable.getVariableAt(0).getName()),
								coord[0]);
						nodeStateMap.put(
								(ProbabilisticNode) net.getNode(
										jointTable.getVariableAt(1).getName()),
								coord[1]);

						// use JT to calculate joint prob
						float prob = jtAlgorithm
								.getJointProbability(nodeStateMap);

						// compare joint probs
						assertEquals(
								"Posterior. Seed = " + seed + ", child = "
										+ child + ", parent1 = " + parent1
										+ ", parent2 = " + parent2,
								prob, jointTable.getValue(cell), 0.25f);
					}

				}
			}

		}

	}

	/**
	 * Test method for
	 * {@link unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm#getEntropy(unbbayes.prs.INode)}.
	 */
	@Test
	public void testGetEntropy() throws Exception {

		// the Bayes net to test
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic3.net").toURI()));
		assertNotNull(net);
		assertTrue(net.getNodeCount() > 0);

		// same net, but different object instance
		// (to avoid collateral effects when comparing algorithms)
		ProbabilisticNetwork netToTest = (ProbabilisticNetwork) new NetIO()
				.load(new File(
						getClass().getResource("/ChestClinic3.net").toURI()));
		assertNotNull(netToTest);
		assertEquals(net.getNodeCount(), netToTest.getNodeCount());
		assertEquals(net.getEdges().size(), netToTest.getEdges().size());

		// the object to test
		CPTMutualInformationAlgorithm algorithmToTest = new CPTMutualInformationAlgorithm(
				new JunctionTreeAlgorithm(netToTest));
		algorithmToTest.addInferencceAlgorithmListener(
				JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		algorithmToTest.run();

		// just compare with junction tree algorithm
		JunctionTreeAlgorithm jtAlgorithm = new JunctionTreeAlgorithm(net);
		jtAlgorithm.addInferencceAlgorithmListener(
				JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		jtAlgorithm.run();

		// test prior prob
		for (Node node : net.getNodes()) {
			// extract the node in respective net
			Node nodeToTest = netToTest.getNode(node.getName());
			assertNotNull("Node = " + node, nodeToTest);

			float sum = 0f;
			// make sure the marginals are the same
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertEquals("Node = " + node,
						((TreeVariable) node).getMarginalAt(state),
						((TreeVariable) nodeToTest).getMarginalAt(state),
						0.00005f);
				sum += ((TreeVariable) node).getMarginalAt(state);
			}
			// marginals should sum up to 1 at this point.
			assertEquals("Node = " + node, 1f, sum, 0.00005f);

			double expected = jtAlgorithm.getEntropy(node);
			double obtained = algorithmToTest.getEntropy(nodeToTest);
			assertEquals("Node = " + node, expected, obtained, 0.00005d);
		}

		// add evidence randomly
		for (Node node : net.getNodes()) {
			if (rand.nextBoolean()) {
				continue;
			}
			ProbabilisticNode evidenceNode = (ProbabilisticNode) node;
			assertNotNull("Seed = " + seed, evidenceNode);
			ProbabilisticNode evidenceNodeToTest = (ProbabilisticNode) netToTest
					.getNode(node.getName());
			assertNotNull("Seed = " + seed, evidenceNodeToTest);

			assertEquals("Seed = " + seed, evidenceNode.getName(),
					evidenceNodeToTest.getName());

			int evidenceIndex = rand.nextInt(evidenceNode.getStatesSize());
			evidenceNode.addFinding(evidenceIndex);
			evidenceNodeToTest.addFinding(evidenceIndex);
		}

		// propagate the evidence
		algorithmToTest.propagate();
		jtAlgorithm.propagate();

		// test posterior prob
		for (Node node : net.getNodes()) {
			// extract the node in respective net
			Node nodeToTest = netToTest.getNode(node.getName());
			assertNotNull("Seed = " + seed + ", node = " + node, nodeToTest);

			float sum = 0f;
			// make sure the marginals are the same
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertEquals("Seed = " + seed + ", node = " + node,
						((TreeVariable) node).getMarginalAt(state),
						((TreeVariable) nodeToTest).getMarginalAt(state),
						0.00005f);
				sum += ((TreeVariable) node).getMarginalAt(state);
			}
			// marginals should sum up to 1 at this point.
			assertEquals("Seed = " + seed + ", node = " + node, 1f, sum,
					0.00005f);

			double expected = jtAlgorithm.getEntropy(node);
			double obtained = algorithmToTest.getEntropy(nodeToTest);
			assertEquals("Seed = " + seed + ", node = " + node, expected,
					obtained, 0.00005d);
		}
	}

}
