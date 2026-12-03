package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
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
 * Basic tests for {@link NoisyORPlusMinusCPTConverter}
 * 
 * @author cardialfly
 *
 */
public class NoisyORPlusMinusCPTConverterTest {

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
	 * Basic sanity check of {@link NoisyORPlusMinusCPTConverter} with unspecified
	 * weights and all nodes have positive influence.
	 */
	@Test
	public void testNoNegativeInfluence() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyOr.net").toURI());
		assertTrue(input.isFile());

		// network to apply NoisyMaxCPTConverter
		Network net1 = (Network) new NetIO().load(input);
		assertNotNull(net1);
		assertEquals(4, net1.getNodeCount());

		// network to apply NoisyORPlusMinusCPTConverter
		Network net2 = (Network) new NetIO().load(input);
		assertNotNull(net2);
		assertEquals(4, net2.getNodeCount());

		// retrieve the node to apply NoisyMaxCPTConverter
		ProbabilisticNode child1 = (ProbabilisticNode) net1.getNode("Child");
		assertNotNull(child1);

		// retrieve the node to apply NoisyORPlusMinusCPTConverter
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

		// instantiate NoisyMaxCPTConverter and NoisyORPlusMinusCPTConverter
		IIndependenceCausalInfluenceCPTConverter converter1 = new NoisyMaxCPTConverter();
		NoisyORPlusMinusCPTConverter converter2 = new NoisyORPlusMinusCPTConverter();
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
	 * Basic sanity check of {@link NoisyORPlusMinusCPTConverter} with single
	 * negative influence and random weights.
	 */
	@Test
	public void testSingleNegativeInfluence() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyOr.net").toURI());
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

		// the object to test
		IIndependenceCausalInfluenceCPTConverter converter = new NoisyORPlusMinusCPTConverter(
				// This node has negative influence
				Collections.singletonList((INode) net.getNode("Parent3")),
				// random weight
				rand.nextFloat());

		// fill the CPTs with some random distribution
		for (int cell = 0; cell < child.getProbabilityFunction().tableSize(); cell++) {
			child.getProbabilityFunction().setValue(cell, rand.nextFloat());
		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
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
	 * Basic sanity check of {@link NoisyORPlusMinusCPTConverter} with 2 negative
	 * influence and random weights.
	 */
	@Test
	public void testMultipleNegativeInfluence() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyOr.net").toURI());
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

		// the nodes to consider with negative influence
		List<INode> negativeInfluenceNodes = new ArrayList<INode>();
		negativeInfluenceNodes.add(net.getNode("Parent2"));
		negativeInfluenceNodes.add(net.getNode("Parent3"));

		// the object to test
		IIndependenceCausalInfluenceCPTConverter converter = new NoisyORPlusMinusCPTConverter(
				// This node has negative influence
				negativeInfluenceNodes,
				// random weight
				rand.nextFloat());

		// fill the CPTs with some random distribution
		for (int cell = 0; cell < child.getProbabilityFunction().tableSize(); cell++) {
			child.getProbabilityFunction().setValue(cell, rand.nextFloat());
		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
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
	 * Basic sanity check of {@link NoisyORPlusMinusCPTConverter} with all negative
	 * influence and random weights.
	 */
	@Test
	public void testAllNegativeInfluence() throws Exception {

		// random number generator to generate random CPTs
		long seed = System.currentTimeMillis();
		Random rand = new Random(seed);

		// the network to load
		File input = new File(getClass().getResource("/NoisyOr.net").toURI());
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

		// the nodes to consider with negative influence
		List<INode> negativeInfluenceNodes = new ArrayList<INode>();
		negativeInfluenceNodes.add(net.getNode("Parent1"));
		negativeInfluenceNodes.add(net.getNode("Parent2"));
		negativeInfluenceNodes.add(net.getNode("Parent3"));

		// the object to test
		IIndependenceCausalInfluenceCPTConverter converter = new NoisyORPlusMinusCPTConverter(
				// This node has negative influence
				negativeInfluenceNodes,
				// random weight
				rand.nextFloat());

		// fill the CPTs with some random distribution
		for (int cell = 0; cell < child.getProbabilityFunction().tableSize(); cell++) {
			child.getProbabilityFunction().setValue(cell, rand.nextFloat());
		}

		// make sure the CPT is normalized
		ITableFunction normalizer = new NormalizeTableFunction();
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
