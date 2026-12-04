package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;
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
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * Basic tests of {@link SimpleICICPTConverter}
 * 
 * @author cardialfly
 *
 */
public class SimpleICICPTConverterTest {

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
	 * Compares the result of {@link SimpleICICPTConverter} (with the distribution
	 * type {@link SimpleICICPTConverter#getDistributionType()} ==
	 * {@link SimpleICICPTConverter.Distribution#NOISY_MAX}) with the results from
	 * {@link NoisyMaxCPTConverter}.
	 */
	@Test
	public void testNoisyMax() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyMax.net").toURI());
		assertTrue(input.isFile());

		// network to apply NoisyMaxCPTConverter
		Network net1 = (Network) new NetIO().load(input);
		assertNotNull(net1);
		assertEquals(4, net1.getNodeCount());

		// network to apply SimpleICICPTConverter
		Network net2 = (Network) new NetIO().load(input);
		assertNotNull(net2);
		assertEquals(4, net2.getNodeCount());

		// retrieve the node to apply NoisyMaxCPTConverter
		ProbabilisticNode child1 = (ProbabilisticNode) net1.getNode("Child");
		assertNotNull(child1);

		// retrieve the node to apply SimpleICICPTConverter
		ProbabilisticNode child2 = (ProbabilisticNode) net2.getNode("Child");
		assertNotNull(child2);

		assertEquals(3, child1.getParentNodes().size());
		assertEquals(3, child2.getParentNodes().size());
		assertEquals(0, child1.getChildNodes().size());
		assertEquals(0, child2.getChildNodes().size());
		Map<INode, Integer> tableSizes1 = new HashMap<INode, Integer>();
		tableSizes1.put(child1, child1.getProbabilityFunction().tableSize());
		Map<INode, Integer> tableSizes2 = new HashMap<INode, Integer>();
		tableSizes2.put(child2, child2.getProbabilityFunction().tableSize());
		for (INode parent : child1.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			tableSizes1.put(parent, ((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}
		for (INode parent : child2.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			tableSizes2.put(parent, ((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}

		// initialize the CPTs with some random distribution
		assertEquals(child1.getProbabilityFunction().tableSize(), child2.getProbabilityFunction().tableSize());
		for (int cell = 0; cell < child1.getProbabilityFunction().tableSize(); cell++) {
			float value = rand.nextFloat();
			child1.getProbabilityFunction().setValue(cell, value);
			child2.getProbabilityFunction().setValue(cell, value);
		}

		// make sure the CPTs are normalized
		ITableFunction normalizer = new NormalizeTableFunction();
		normalizer.applyFunction(child1.getProbabilityFunction());
		normalizer.applyFunction(child2.getProbabilityFunction());

		// make sure the cpts are the same before we apply noisy-max
		for (int cell = 0; cell < child1.getProbabilityFunction().tableSize(); cell++) {
			assertEquals("Cell = " + cell + ", seed = " + seed, child1.getProbabilityFunction().getValue(cell),
					child2.getProbabilityFunction().getValue(cell), 0.00005f);
		}

		// instantiate NoisyMaxCPTConverter and SimpleICICPTConverter
		IIndependenceCausalInfluenceCPTConverter converter1 = new NoisyMaxCPTConverter();
		SimpleICICPTConverter converter2 = new SimpleICICPTConverter(ICIDistributionTypeHandler.Distribution.NOISY_MAX);
		// do not reuse methods from NoisyMaxCPTConverter
		converter2.setUseSuperclassNoisyMax(false);

		// apply noisy max to the nodes
		converter1.forceCPTToIndependenceCausalInfluence(child1.getProbabilityFunction());
		converter2.forceCPTToIndependenceCausalInfluence(child2.getProbabilityFunction());

		// make sure the parent/child structure was not changed
		assertEquals(3, child1.getParentNodes().size());
		assertEquals(3, child2.getParentNodes().size());
		assertEquals(0, child1.getChildNodes().size());
		assertEquals(0, child2.getChildNodes().size());
		assertEquals(tableSizes1.get(child1).intValue(), child1.getProbabilityFunction().tableSize());
		assertEquals(tableSizes2.get(child2).intValue(), child2.getProbabilityFunction().tableSize());
		for (INode parent : child1.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			assertEquals(tableSizes1.get(parent).intValue(),
					((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}
		for (INode parent : child2.getParentNodes()) {
			assertEquals("Parent = " + parent, 1, parent.getChildNodes().size());
			assertEquals(tableSizes2.get(parent).intValue(),
					((ProbabilisticNode) parent).getProbabilityFunction().tableSize());
		}

		// compare the results
		for (int cell = 0; cell < child1.getProbabilityFunction().tableSize(); cell++) {
			assertEquals("Cell = " + cell + ", seed = " + seed, child1.getProbabilityFunction().getValue(cell),
					child2.getProbabilityFunction().getValue(cell), 0.00005f);
		}

	}

	/**
	 * Basic sanity check of {@link SimpleICICPTConverter} with the distribution
	 * type {@link SimpleICICPTConverter#getDistributionType()} ==
	 * {@link SimpleICICPTConverter.Distribution#NOISY_MIN}.
	 */
	@Test
	public void testNoisyMin() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyMax.net").toURI());
		assertTrue(input.isFile());
		Network net = (Network) new NetIO().load(input);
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
		}

		// make sure that a noisy min with 1 and 0 equals to deterministic min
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
		IIndependenceCausalInfluenceCPTConverter converter = new SimpleICICPTConverter(
				ICIDistributionTypeHandler.Distribution.NOISY_MIN);

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// the distribution must be equal to deterministic min
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			// extract states of parents
			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// find min state in parents
			int minState = Integer.MAX_VALUE;
			for (int varIndex = 1; varIndex < coord.length; varIndex++) {
				int state = coord[varIndex];
				if (state < minState) {
					minState = state;
				}
			}
			if (minState >= child.getStatesSize()) {
				minState = child.getStatesSize() - 1;
			}

			// check if probabilities match with deterministic min
			for (int state = 0; state < child.getStatesSize(); state++) {
				assertEquals("Cell base = " + cellBase + ", state = " + state + ", minState = " + minState,
						// make sure the min state is at 100% and all others are in 0%
						((state == minState) ? 1f : 0f), child.getProbabilityFunction().getValue(cellBase + state),
						0.00005f);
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
	 * Basic sanity check of {@link SimpleICICPTConverter} with the distribution
	 * type {@link SimpleICICPTConverter#getDistributionType()} ==
	 * {@link SimpleICICPTConverter.Distribution#NOISY_XOR}.
	 */
	@Test
	public void testNoisyXOR() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyMax.net").toURI());
		assertTrue(input.isFile());
		Network net = (Network) new NetIO().load(input);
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
		}

		// make sure that a noisy XOR with 1 and 0 equals to deterministic XOR
		child.getProbabilityFunction().fillTable(0f);
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {
			// set all columns to [0%, 100%, 0%, 0%, ...]
			child.getProbabilityFunction().setValue(cellBase + 1, 1f);
		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
		normalizer.applyFunction(child.getProbabilityFunction());

		// the object to test
		IIndependenceCausalInfluenceCPTConverter converter = new SimpleICICPTConverter(
				ICIDistributionTypeHandler.Distribution.NOISY_XOR);

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// the distribution must be equal to deterministic XOR
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			// extract states of parents
			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// find number of parents in non-false states
			int count = 0;
			for (int varIndex = 1; varIndex < coord.length; varIndex++) {
				int state = coord[varIndex];
				if (state != 0) {
					// parent is in false state
					count++;
				}
			}

			// xor is true when the number of parents in non-false state is odd
			int xorState = 0; // initialize to false
			if (count % 2 == 1) {
				// count is odd.
				// Set xor state to true
				xorState = 1;
			}

			// check if probabilities match with deterministic XOR
			for (int state = 0; state < child.getStatesSize(); state++) {
				assertEquals("Cell base = " + cellBase + ", state = " + state + ", xorState = " + xorState,
						// make sure the XOR state is at 100% and all others are in 0%
						((state == xorState) ? 1f : 0f), child.getProbabilityFunction().getValue(cellBase + state),
						0.00005f);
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
	 * Basic sanity check of {@link SimpleICICPTConverter} with the distribution
	 * type {@link SimpleICICPTConverter#getDistributionType()} ==
	 * {@link SimpleICICPTConverter.Distribution#NOISY_ADD}.
	 */
	@Test
	public void testNoisyAdd() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyMax.net").toURI());
		assertTrue(input.isFile());
		Network net = (Network) new NetIO().load(input);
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
		}

		// make sure that a noisy add with 1 and 0 equals to deterministic sum/add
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

			if (count == 1) {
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
		SimpleICICPTConverter converter = new SimpleICICPTConverter(
				ICIDistributionTypeHandler.Distribution.NOISY_ADD);

		// check some internal functions
		for (int state = 0; state < child.getStatesSize(); state++) {
			assertEquals((double)state, converter.getNumberFromStateIndex(child, state), 0.00005d);
			assertEquals(state, converter.getStateIndexFromNumber(child, (double)state));
		}
		

		// apply the distribution
		converter.forceCPTToIndependenceCausalInfluence(child.getProbabilityFunction());

		// the distribution must be equal to deterministic sum/add
		for (int cellBase = 0; cellBase < child.getProbabilityFunction().tableSize(); cellBase += child
				.getStatesSize()) {

			// extract states of parents
			int[] coord = child.getProbabilityFunction().getMultidimensionalCoord(cellBase);

			// find sum of states in parents
			int sumState = 0;
			for (int varIndex = 1; varIndex < coord.length; varIndex++) {
				sumState += coord[varIndex];
			}
			// if sum exceeded child state, just set it to largest state
			if (sumState >= child.getStatesSize()) {
				sumState = child.getStatesSize() - 1;
			}

			// check if probabilities match with deterministic sum
			for (int state = 0; state < child.getStatesSize(); state++) {
				assertEquals("Cell base = " + cellBase + ", state = " + state + ", sum = " + sumState,
						// make sure the sum state is at 100% and all others are in 0%
						((state == sumState) ? 1f : 0f), child.getProbabilityFunction().getValue(cellBase + state),
						0.00005f);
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

}
