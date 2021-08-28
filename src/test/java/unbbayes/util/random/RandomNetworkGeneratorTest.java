package unbbayes.util.random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;
import unbbayes.util.Debug;

/**
 * Unit test for {@link RandomNetworkGenerator}
 * 
 * @author Shou Matsumoto
 */
public class RandomNetworkGeneratorTest {

	private static boolean debugMode;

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
	 * Test method for
	 * {@link unbbayes.util.random.RandomNetworkGenerator#generateRandomNet()}
	 * with default parameters.
	 */
	@Test
	public final void testGenerateRandomNetDefault() {

		long seed = System.currentTimeMillis();
		Debug.println("Seed = " + seed);

		// Test with all parameters at their default values
		IRandomNetworkGenerator generator = RandomNetworkGenerator
				.getInstance();
		assertNotNull("Seed = " + seed, generator);

		// use a controlled seed so that we can debug
		// when there's any error.
		generator.setRandom(new Random(seed));

		// generate the random net
		Graph graph = generator.generateRandomNet();
		assertNotNull("Seed = " + seed, graph);
		assertTrue("Seed = " + seed + ", graph = " + graph,
				graph instanceof ProbabilisticNetwork);

		// it must have at least 1 node
		assertFalse("Seed = " + seed + ", graph = " + graph,
				graph.getNodes().isEmpty());

		// sanity check on nodes
		for (Node node : graph.getNodes()) {

			// must have a name
			assertFalse("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node.getName().trim().isEmpty());

			// must have at least 1 state
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node.getStatesSize() >= 1);

			// all states must be 0, 1, 2, ...
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertEquals(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", state = " + node.getStateAt(state),
						Integer.toString(state), node.getStateAt(state));
			}

			// Nodes must be probabilistic
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node instanceof ProbabilisticNode);

			// CPTs must be consistent too
			PotentialTable table = ((ProbabilisticNode) node)
					.getProbabilityFunction();
			assertNotNull("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, table);

			// table must not be empty
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, table.getVariablesSize() > 0);
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, table.tableSize() > 0);

			// table should contain all parents and the node itself
			assertEquals(
					"Seed = " + seed + ", graph = " + graph + ", node = "
							+ node,
					table.variableCount(), node.getParentNodes().size() + 1);

			// variable at index 0 must be the node itself
			assertEquals("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node, table.getVariableAt(0));

			// expected table size is the product of states
			// of nodes in the table
			int expectedTableSize = node.getStatesSize();
			// parents in CPT must match with parents of node
			for (int varIndex = 1; varIndex < table
					.getVariablesSize(); varIndex++) {

				// extract the parent in the table
				INode parent = table.getVariableAt(varIndex);

				// parent in table must be in node.getParentNodes()
				assertTrue(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", parent = " + parent,
						node.getParentNodes().contains(parent));

				expectedTableSize *= parent.getStatesSize();

				// strict node ordering should apply
				assertTrue(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", parent = " + parent,
						// index of parent must be smaller
						// than index of child in the net
						((ProbabilisticNetwork) graph).getNodeIndex(parent
								.getName()) < ((ProbabilisticNetwork) graph)
										.getNodeIndex(node.getName()));

			}

			// table size must match
			assertEquals("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, expectedTableSize, table.tableSize());

			// columns in the CPT must be between [0,1] and sum up to 1
			for (int firstCellInColumn = 0; firstCellInColumn < table
					.tableSize(); firstCellInColumn += node.getStatesSize()) {

				// iterate on cells in current column
				// and calculate sum
				float sum = 0f;
				for (int stateOffset = 0; stateOffset < node
						.getStatesSize(); stateOffset++) {

					// the value of current cell
					float value = table
							.getValue(firstCellInColumn + stateOffset);

					sum += value;

					// value must be greater than or equal to 0
					// (with error margin 0.00005)
					assertTrue(
							"Seed = " + seed + ", graph = " + graph
									+ ", node = " + node + ", cell = "
									+ (firstCellInColumn + stateOffset),
							value >= -0.00005f);

					// value must be smaller than or equal to 1
					// (with error margin 0.00005)
					assertTrue(
							"Seed = " + seed + ", graph = " + graph
									+ ", node = " + node + ", cell = "
									+ (firstCellInColumn + stateOffset),
							value <= 1.00005f);
				}

				// sum must be 1 (with error margin)
				assertEquals(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", cell = " + firstCellInColumn,
						1f, sum, 0.00005f);

			} // end of test that checks the probability in the CPT

		} // end of sanity check on each node

	}

	/**
	 * Test method for
	 * {@link unbbayes.util.random.RandomNetworkGenerator#generateRandomNet()}
	 * with non-default parameter values.
	 */
	@Test
	public final void testGenerateRandomNet() {

		long seed = System.currentTimeMillis();
		Debug.println("Seed = " + seed);

		// Test with all parameters at specific values
		int numNodes = 20;
		int numStatesMin = 2;
		int numStatesMax = 3;
		int treeWidth = 5;
		IRandomNetworkGenerator generator = RandomNetworkGenerator.getInstance(
				numNodes, numStatesMin, numStatesMax, treeWidth, new Random(seed),
				DefaultProbabilisticNetworkBuilder.newInstance());
		assertNotNull("Seed = " + seed, generator);

		// generate the random net
		Graph graph = generator.generateRandomNet();
		assertNotNull("Seed = " + seed, graph);
		assertTrue("Seed = " + seed + ", graph = " + graph,
				graph instanceof ProbabilisticNetwork);

		// number of nodes must match
		assertEquals("Seed = " + seed + ", graph = " + graph, numNodes,
				graph.getNodes().size());

		// make sure there is non-uniform CPT
		boolean hasNonUniormValue = false;
		// make sure there are values other than 0 and 1.
		boolean hasNonExtremeValue = false;
		// keep track of how many nodes (value) had this number of states (key)
		Map<Integer, Integer> numStatesOccurrenceMap = new HashMap<>();
		// sanity check on nodes
		for (Node node : graph.getNodes()) {

			// must have a name
			assertFalse("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node.getName().trim().isEmpty());

			// states must match
			assertTrue(
					"Seed = " + seed + ", graph = " + graph + ", node = "
							+ node,
					node.getStatesSize() >= numStatesMin
							&& node.getStatesSize() <= numStatesMax);

			// update the map that counts how many nodes
			// had this number of states
			Integer counter = numStatesOccurrenceMap.get(node.getStatesSize());
			if (counter == null) {
				counter = 1;
			} else {
				counter++;
			}
			numStatesOccurrenceMap.put(node.getStatesSize(), counter);

			// all states must be 0, 1, 2, ...
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertEquals(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", state = " + node.getStateAt(state),
						Integer.toString(state), node.getStateAt(state));
			}

			// Nodes must be probabilistic
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node instanceof ProbabilisticNode);

			// CPTs must be consistent too
			PotentialTable table = ((ProbabilisticNode) node)
					.getProbabilityFunction();
			assertNotNull("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, table);

			// table must not be empty
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, table.getVariablesSize() > 0);
			assertTrue("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, table.tableSize() > 0);

			// table should contain all parents and the node itself
			assertEquals(
					"Seed = " + seed + ", graph = " + graph + ", node = "
							+ node,
					table.variableCount(), node.getParentNodes().size() + 1);

			// variable at index 0 must be the node itself
			assertEquals("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, node, table.getVariableAt(0));

			// expected table size is the product of states
			// of nodes in the table
			int expectedTableSize = node.getStatesSize();
			// parents in CPT must match with parents of node
			for (int varIndex = 1; varIndex < table
					.getVariablesSize(); varIndex++) {

				// extract the parent in the table
				INode parent = table.getVariableAt(varIndex);

				// parent in table must be in node.getParentNodes()
				assertTrue(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", parent = " + parent,
						node.getParentNodes().contains(parent));

				expectedTableSize *= parent.getStatesSize();

				// strict node ordering should apply
				assertTrue(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", parent = " + parent,
						// index of parent must be smaller
						// than index of child in the net
						((ProbabilisticNetwork) graph).getNodeIndex(parent
								.getName()) < ((ProbabilisticNetwork) graph)
										.getNodeIndex(node.getName()));

			}

			// table size must match
			assertEquals("Seed = " + seed + ", graph = " + graph + ", node = "
					+ node, expectedTableSize, table.tableSize());

			// columns in the CPT must be between [0,1] and sum up to 1
			for (int firstCellInColumn = 0; firstCellInColumn < table
					.tableSize(); firstCellInColumn += node.getStatesSize()) {

				// iterate on cells in current column
				// and calculate sum
				float sum = 0f;
				for (int stateOffset = 0; stateOffset < node
						.getStatesSize(); stateOffset++) {

					// the value of current cell
					float value = table
							.getValue(firstCellInColumn + stateOffset);

					// if this cell differs from uniform distribution
					// by an error margin, then we found non-uniform
					if (Math.abs(
							value - (1f / node.getStatesSize())) > 0.005f) {
						hasNonUniormValue = true;
					}

					// if this cell differs from 0 or 1
					// by an error margin, then we found non extreme
					// probabilities
					if ((Math.abs(value) > 0.005f) // Non-zero
							// not 100% either
							&& (Math.abs(value - 1f) > 0.005f)) {
						hasNonExtremeValue = true;
					}

					sum += value;

					// value must be greater than or equal to 0
					// (with error margin 0.00005)
					assertTrue(
							"Seed = " + seed + ", graph = " + graph
									+ ", node = " + node + ", cell = "
									+ (firstCellInColumn + stateOffset),
							value >= -0.00005f);

					// value must be smaller than or equal to 1
					// (with error margin 0.00005)
					assertTrue(
							"Seed = " + seed + ", graph = " + graph
									+ ", node = " + node + ", cell = "
									+ (firstCellInColumn + stateOffset),
							value <= 1.00005f);
				}

				// sum must be 1 (with error margin)
				assertEquals(
						"Seed = " + seed + ", graph = " + graph + ", node = "
								+ node + ", cell = " + firstCellInColumn,
						1f, sum, 0.00005f);

			} // end of test that checks the probability in the CPT

		} // end of sanity check on each node

		// make sure there were nodes with different number of states
		assertTrue(
				"Seed = " + seed + ", graph = " + graph
						+ ", occurrences of states = " + numStatesOccurrenceMap,
				numStatesOccurrenceMap.size() > 1);
		assertFalse(
				"Seed = " + seed + ", graph = " + graph
						+ ", occurrences of states = " + numStatesOccurrenceMap,
				numStatesOccurrenceMap.values().contains(Integer.valueOf(0)));

		// make sure we found at least 1 non-uniform CPT
		assertTrue("Seed = " + seed + ", graph = " + graph, hasNonUniormValue);

		// make sure we found at least value that is neither 0 nor 1 in the CPT
		assertTrue("Seed = " + seed + ", graph = " + graph, hasNonExtremeValue);

	}

}
