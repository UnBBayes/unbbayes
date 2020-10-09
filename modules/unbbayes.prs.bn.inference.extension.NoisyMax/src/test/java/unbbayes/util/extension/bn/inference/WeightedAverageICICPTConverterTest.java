package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.GZIPNetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * Basic tests for {@link WeightedAverageICICPTConverter}
 * 
 * @author cardialfly
 */
public class WeightedAverageICICPTConverterTest {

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
	 * Basic sanity check of {@link WeightedAverageICICPTConverter} with unspecified
	 * weights (i.e., all weights are the same).
	 */
	@Test
	public void testUnspecifiedWeights() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyAverage.net.gz").toURI());
		assertTrue(input.isFile());
		Network net = (Network) new GZIPNetIO().load(input);
		assertNotNull(net);
		assertEquals(4, net.getNodeCount());

		// retrieve the node to apply the distribution
		ProbabilisticNode child = (ProbabilisticNode) net.getNode("Child");
		assertNotNull(child);
		assertEquals(3, child.getParentNodes().size());
		assertEquals(0, child.getChildNodes().size());
		Map<INode, Integer> tableSizes = new HashMap<INode, Integer>();
		tableSizes.put(child, child.getProbabilityFunction().tableSize());
		for (INode parent : child.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			tableSizes.put(parent, ((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
			// they supposedly have the same number of states
			assertEquals("Parent = " + parent, child.getStatesSize(), parent.getStatesSize());
		}

		// set up the cpts.
		// noisy average with 1 and 0 and equal weights will be a simple average
		child.getProbabilityFunction().fillTable(0f);
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// check if current column has only 1 parent with non-zero value
			// how many parents were in a non-zero state
			int count = 0;
			// the last/only parent in the non-zero state
			int currentParentIndex = -1;
			for (int varIndex = 1; varIndex < coord.length; varIndex++) {
				if (coord[varIndex] != 0) {
					count++;
					currentParentIndex = varIndex;
				}
			}

			if (count == 0) {
				// this is the 1st column
				// set as [100%,0%,0%,0%,....]
				child.getProbabilityFunction().setValue(cellBase, 1f);
				for (int state = 1; state < child.getStatesSize(); state++) {
					child.getProbabilityFunction().setValue(cellBase + state, 0f);
				}
			} else if (count == 1) {
				// this is a column to specify user-defined parameters
				// extract the state of the parent
				int parentState = coord[currentParentIndex];
				if (parentState >= child.getStatesSize()) {
					// set to largest possible state
					parentState = child.getStatesSize() - 1;
				}
				for (int state = 0; state < child.getStatesSize(); state++) {
					// set equivalent state to 100%, everything else to 0%
					float value = ((state == parentState) ? 1f : 0f);
					child.getProbabilityFunction().setValue(cellBase + state, value);
				}
			} else {
				// anything else can have any value
				for (int state = 0; state < child.getStatesSize(); state++) {
					// use uniform
					child.getProbabilityFunction().setValue(cellBase + state, 1f / child.getStatesSize());
				}
			}

		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
		normalizer.applyFunction(child.getProbabilityFunction());

		// the object to test
		IIndependenceCausalInfluenceCPTConverter converter = new WeightedAverageICICPTConverter();

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// the distribution must be equal to simple average
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			// extract states of parents
			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// count the number of states that occurred in the parents
			// Note: parents were asserted to have the same number of states of child
			int stateCounter[] = new int[child.getStatesSize()];
			// initialize counter with zeros
			Arrays.fill(stateCounter, 0);
			for (int varIndex = 1; varIndex < stateCounter.length; varIndex++) {
				// coord[varIndex] is the state of the parent.
				// increment counter of corresponding state.
				stateCounter[coord[varIndex]]++;
			}

			// check if probabilities match with deterministic average
			for (int state = 0; state < child.getStatesSize(); state++) {
				// retrieve how many parents were in current state
				int count = stateCounter[state];
				// probability of this state is number of parents in the state
				// divided by total number of parents.
				float average = ((float) count) / (coord.length - 1f);
				assertEquals(
						"Cell base = " + cellBase + ", state = " + state + ", count = " + count + ", prob = " + average,
						average, child.getProbabilityFunction().getValue(cellBase + state), 0.00005f);
			}
		}

		// fill the CPTs with some random distribution
		for (int cell = 0; cell < child.getProbabilityFunction().tableSize(); cell++) {
			child.getProbabilityFunction().setValue(cell, rand.nextFloat());
		}

		// make sure the CPT is normalized
		normalizer.applyFunction(child.getProbabilityFunction());

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// make sure the parent/child structure was not changed
		assertEquals(3, child.getParentNodes().size());
		assertEquals(0, child.getChildNodes().size());
		assertEquals(tableSizes.get(child).intValue(), child.getProbabilityFunction().tableSize());
		for (INode parent : child.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			assertEquals(tableSizes.get(parent).intValue(),
					((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}

		// sanity check
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {
			// column must sum up to 1
			float sum = 0f;
			for (int state = 0; state < child.getStatesSize(); state++) {
				// cell must be between 0 and 1
				float value = child.getProbabilityFunction().getValue(cellBase + state);
				assertTrue("Cell = " + (cellBase + state) + ", seed = " + seed, value >= -0.00005f);
				assertTrue("Cell = " + (cellBase + state) + ", seed = " + seed, value <= 1.00005f);
				sum += value;
			}
			assertEquals("Seed = " + seed, 1f, sum, 0.00005f);
		}
	}

	/**
	 * Basic sanity check of {@link WeightedAverageICICPTConverter} with weights
	 * explicitly set to equal weights.
	 */
	@Test
	public void testEqualWeights() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyAverage.net.gz").toURI());
		assertTrue(input.isFile());
		Network net = (Network) new GZIPNetIO().load(input);
		assertNotNull(net);
		assertEquals(4, net.getNodeCount());

		// retrieve the node to apply the distribution
		ProbabilisticNode child = (ProbabilisticNode) net.getNode("Child");
		assertNotNull(child);
		assertEquals(3, child.getParentNodes().size());
		assertEquals(0, child.getChildNodes().size());
		Map<INode, Integer> tableSizes = new HashMap<INode, Integer>();
		tableSizes.put(child, child.getProbabilityFunction().tableSize());
		for (INode parent : child.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			tableSizes.put(parent, ((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
			// they supposedly have the same number of states
			assertEquals("Parent = " + parent, child.getStatesSize(), parent.getStatesSize());
		}

		// set up the cpts.
		// noisy average with 1 and 0 and equal weights will be a simple average
		child.getProbabilityFunction().fillTable(0f);
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// check if current column has only 1 parent with non-zero value
			// how many parents were in a non-zero state
			int count = 0;
			// the last/only parent in the non-zero state
			int currentParentIndex = -1;
			for (int varIndex = 1; varIndex < coord.length; varIndex++) {
				if (coord[varIndex] != 0) {
					count++;
					currentParentIndex = varIndex;
				}
			}

			if (count == 0) {
				// this is the 1st column
				// set as [100%,0%,0%,0%,....]
				child.getProbabilityFunction().setValue(cellBase, 1f);
				for (int state = 1; state < child.getStatesSize(); state++) {
					child.getProbabilityFunction().setValue(cellBase + state, 0f);
				}
			} else if (count == 1) {
				// this is a column to specify user-defined parameters
				// extract the state of the parent
				int parentState = coord[currentParentIndex];
				if (parentState >= child.getStatesSize()) {
					// set to largest possible state
					parentState = child.getStatesSize() - 1;
				}
				for (int state = 0; state < child.getStatesSize(); state++) {
					// set equivalent state to 100%, everything else to 0%
					float value = ((state == parentState) ? 1f : 0f);
					child.getProbabilityFunction().setValue(cellBase + state, value);
				}
			} else {
				// anything else can have any value
				for (int state = 0; state < child.getStatesSize(); state++) {
					// use uniform
					child.getProbabilityFunction().setValue(cellBase + state, 1f / child.getStatesSize());
				}
			}

		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
		normalizer.applyFunction(child.getProbabilityFunction());

		// the object to test
		WeightedAverageICICPTConverter converter = new WeightedAverageICICPTConverter();

		// use equal, but randomly generated weight
		float weightValue = rand.nextFloat() * (rand.nextInt(100) + 1);
		Map<String, Float> weights = new HashMap<String, Float>();
		for (int varIndex = 1; varIndex < child.getProbabilityFunction().variableCount(); varIndex++) {
			// weight is a mapping from variable name to value of weight
			weights.put(child.getProbabilityFunction().getVariableAt(varIndex).getName(), weightValue);
		}
		converter.setWeights(weights);

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// the distribution must be equal to simple average
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			// extract states of parents
			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// count the number of states that occurred in the parents
			// Note: parents were asserted to have the same number of states of child
			int stateCounter[] = new int[child.getStatesSize()];
			// initialize counter with zeros
			Arrays.fill(stateCounter, 0);
			for (int varIndex = 1; varIndex < stateCounter.length; varIndex++) {
				// coord[varIndex] is the state of the parent.
				// increment counter of corresponding state.
				stateCounter[coord[varIndex]]++;
			}

			// check if probabilities match with deterministic average
			for (int state = 0; state < child.getStatesSize(); state++) {
				// retrieve how many parents were in current state
				int count = stateCounter[state];
				// probability of this state is number of parents in the state
				// divided by total number of parents.
				float average = ((float) count) / (coord.length - 1f);
				assertEquals(
						"Seed = " + seed + ", cell base = " + cellBase + ", state = " + state + ", count = " + count
								+ ", prob = " + average,
						average, child.getProbabilityFunction().getValue(cellBase + state), 0.00005f);
			}
		}

		// fill the CPTs with some random distribution
		for (int cell = 0; cell < child.getProbabilityFunction().tableSize(); cell++) {
			child.getProbabilityFunction().setValue(cell, rand.nextFloat());
		}

		// make sure the CPT is normalized
		normalizer.applyFunction(child.getProbabilityFunction());

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// make sure the parent/child structure was not changed
		assertEquals(3, child.getParentNodes().size());
		assertEquals(0, child.getChildNodes().size());
		assertEquals(tableSizes.get(child).intValue(), child.getProbabilityFunction().tableSize());
		for (INode parent : child.getParentNodes()) {
			assertEquals("Seed = " + seed + ", parent = " + parent, 1, parent.getChildNodes().size());
			assertEquals(tableSizes.get(parent).intValue(),
					((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}

		// sanity check
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {
			// column must sum up to 1
			float sum = 0f;
			for (int state = 0; state < child.getStatesSize(); state++) {
				// cell must be between 0 and 1
				float value = child.getProbabilityFunction().getValue(cellBase + state);
				assertTrue("Cell = " + (cellBase + state) + ", seed = " + seed, value >= -0.00005f);
				assertTrue("Cell = " + (cellBase + state) + ", seed = " + seed, value <= 1.00005f);
				sum += value;
			}
			assertEquals("Seed = " + seed, 1f, sum, 0.00005f);
		}
	}

	/**
	 * Basic sanity check of {@link WeightedAverageICICPTConverter} with weights =
	 * [1,2,3].
	 */
	@Test
	public void testWeights123() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyAverage.net.gz").toURI());
		assertTrue(input.isFile());
		Network net = (Network) new GZIPNetIO().load(input);
		assertNotNull(net);
		assertEquals(4, net.getNodeCount());

		// retrieve the node to apply the distribution
		ProbabilisticNode child = (ProbabilisticNode) net.getNode("Child");
		assertNotNull(child);
		assertEquals(3, child.getParentNodes().size());
		assertEquals(0, child.getChildNodes().size());
		Map<INode, Integer> tableSizes = new HashMap<INode, Integer>();
		tableSizes.put(child, child.getProbabilityFunction().tableSize());
		for (INode parent : child.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			tableSizes.put(parent, ((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
			// they supposedly have the same number of states
			assertEquals("Parent = " + parent, child.getStatesSize(), parent.getStatesSize());
		}

		// set up the cpts.
		// noisy weighted average with 1 and 0 and equal weights will be a simple
		// weighted average
		child.getProbabilityFunction().fillTable(0f);
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// check if current column has only 1 parent with non-zero value
			// how many parents were in a non-zero state
			int count = 0;
			// the last/only parent in the non-zero state
			int currentParentIndex = -1;
			for (int varIndex = 1; varIndex < coord.length; varIndex++) {
				if (coord[varIndex] != 0) {
					count++;
					currentParentIndex = varIndex;
				}
			}

			if (count == 0) {
				// this is the 1st column
				// set as [100%,0%,0%,0%,....]
				child.getProbabilityFunction().setValue(cellBase, 1f);
				for (int state = 1; state < child.getStatesSize(); state++) {
					child.getProbabilityFunction().setValue(cellBase + state, 0f);
				}
			} else if (count == 1) {
				// this is a column to specify user-defined parameters
				// extract the state of the parent
				int parentState = coord[currentParentIndex];
				if (parentState >= child.getStatesSize()) {
					// set to largest possible state
					parentState = child.getStatesSize() - 1;
				}
				for (int state = 0; state < child.getStatesSize(); state++) {
					// set equivalent state to 100%, everything else to 0%
					float value = ((state == parentState) ? 1f : 0f);
					child.getProbabilityFunction().setValue(cellBase + state, value);
				}
			} else {
				// anything else can have any value
				for (int state = 0; state < child.getStatesSize(); state++) {
					// use uniform
					child.getProbabilityFunction().setValue(cellBase + state, 1f / child.getStatesSize());
				}
			}

		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
		normalizer.applyFunction(child.getProbabilityFunction());

		// the object to test
		WeightedAverageICICPTConverter converter = new WeightedAverageICICPTConverter();

		// use weight = [1,2,3]
		Map<String, Float> weights = new HashMap<String, Float>();
		for (int varIndex = 1; varIndex < child.getProbabilityFunction().variableCount(); varIndex++) {
			// weight is a mapping from variable name to value of weight
			weights.put(child.getProbabilityFunction().getVariableAt(varIndex).getName(), (float) varIndex);
		}
		converter.setWeights(weights);

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// calculate the sum of the weights
		// (this will be used for comparison and normalization)
		float sumWeights = 0f;
		for (int varIndex = 1; varIndex < child.getProbabilityFunction().variableCount(); varIndex++) {
			sumWeights += weights.get(child.getProbabilityFunction().getVariableAt(varIndex).getName()).floatValue();
		}

		// the distribution must be equal to weighted average
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			// extract states of parents
			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// count the number of states that occurred in the parents
			// Note: parents were asserted to have the same number of states of child
			int stateCounter[] = new int[child.getStatesSize()];
			// initialize counter with zeros
			Arrays.fill(stateCounter, 0);
			for (int varIndex = 1; varIndex < stateCounter.length; varIndex++) {
				// coord[varIndex] is the state of the parent.
				// increment counter of corresponding state proportionally to the weight.
				stateCounter[coord[varIndex]] += Math.round(
						weights.get(child.getProbabilityFunction().getVariableAt(varIndex).getName()).floatValue());
			}

			// check if probabilities match with deterministic average
			for (int state = 0; state < child.getStatesSize(); state++) {
				// retrieve how many parents were in current state
				int count = stateCounter[state];
				// probability of this state is number of parents in the state
				// divided by sum of weights.
				float average = ((float) count) / sumWeights;
				assertEquals(
						"Seed = " + seed + ", cell base = " + cellBase + ", state = " + state + ", count = " + count
								+ ", prob = " + average,
						average, child.getProbabilityFunction().getValue(cellBase + state), 0.00005f);
			}
		}

		// fill the CPTs with some random distribution
		for (int cell = 0; cell < child.getProbabilityFunction().tableSize(); cell++) {
			child.getProbabilityFunction().setValue(cell, rand.nextFloat());
		}

		// make sure the CPT is normalized
		normalizer.applyFunction(child.getProbabilityFunction());

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// make sure the parent/child structure was not changed
		assertEquals(3, child.getParentNodes().size());
		assertEquals(0, child.getChildNodes().size());
		assertEquals(tableSizes.get(child).intValue(), child.getProbabilityFunction().tableSize());
		for (INode parent : child.getParentNodes()) {
			assertEquals("Seed = " + seed + ", parent = " + parent, 1, parent.getChildNodes().size());
			assertEquals(tableSizes.get(parent).intValue(),
					((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}

		// sanity check
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {
			// column must sum up to 1
			float sum = 0f;
			for (int state = 0; state < child.getStatesSize(); state++) {
				// cell must be between 0 and 1
				float value = child.getProbabilityFunction().getValue(cellBase + state);
				assertTrue("Cell = " + (cellBase + state) + ", seed = " + seed, value >= -0.00005f);
				assertTrue("Cell = " + (cellBase + state) + ", seed = " + seed, value <= 1.00005f);
				sum += value;
			}
			assertEquals("Seed = " + seed, 1f, sum, 0.00005f);
		}
	}

}
