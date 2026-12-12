package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests that {@link MapMonteCarloSampling} keeps every distinct sampled configuration apart, also
 * when the number of possible configurations does not fit in an int (#69).
 */
public class MapMonteCarloSamplingTest {

	/** Number of binary nodes in the chain: 2^40 configurations, more than 2^31. */
	private static final int NODES = 40;

	/**
	 * A chain N0 -> N1 -> ... of binary nodes, each in its second state with probability 1, so
	 * every trial samples the configuration (1, 1, ..., 1). The sampler used to store it as the
	 * int sum of 2^i over the nodes, which overflows past 31 nodes: the factors of the later
	 * nodes became 0, so their states were lost, and decoding the sum divided by 0.
	 */
	@Test
	public void testConfigurationSpaceLargerThanInt() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
		ProbabilisticNode previous = null;
		for (int i = 0; i < NODES; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + i);
			node.appendState("off");
			node.appendState("on");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			if (previous != null) {
				net.addEdge(new Edge(previous, node));
			}
			PotentialTable table = node.getProbabilityFunction();
			int[] coord = new int[table.getVariablesSize()];
			for (int parentState = 0; parentState < (previous == null ? 1 : 2); parentState++) {
				if (previous != null) {
					coord[table.indexOfVariable(previous)] = parentState;
				}
				coord[0] = 0;
				table.setValue(coord, 0f);
				coord[0] = 1;
				table.setValue(coord, 1f);
			}
			previous = node;
		}

		MapMonteCarloSampling sampling = new MapMonteCarloSampling();
		sampling.setRandom(new Random(69L));
		sampling.start(net, 10);

		byte[][] configurations = sampling.getSampledStatesCompactMatrix();
		assertEquals("distinct configurations", 1, configurations.length);
		byte[] allOn = new byte[NODES];
		java.util.Arrays.fill(allOn, (byte) 1);
		assertArrayEquals(allOn, configurations[0]);
		assertArrayEquals(new int[] { 10 }, sampling.getStatesSetTimesSampled());
		assertEquals(10, sampling.getSampledStatesMatrix().length);
		assertArrayEquals(allOn, sampling.getSampledStatesMatrix()[9]);

		// The int linear coordinate cannot represent this sample: fail clearly, never collide.
		try {
			sampling.getSampledStatesMap();
			fail("expected an IllegalStateException");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Integer.MAX_VALUE"));
		}
	}

	/**
	 * On a small network the compact matrix and the int-keyed map describe the same sample:
	 * the same configurations, sampled the same number of times in all.
	 */
	@Test
	public void testCompactMatrixMatchesMapOnSmallNetwork() throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(
				new File("src/test/resources/testCases/evaluation/WetGrass.xml"));
		MapMonteCarloSampling sampling = new MapMonteCarloSampling();
		sampling.setRandom(new Random(69L));
		sampling.start(net, 1000);

		byte[][] configurations = sampling.getSampledStatesCompactMatrix();
		int[] times = sampling.getStatesSetTimesSampled();
		Map<Integer, Integer> map = sampling.getSampledStatesMap();
		assertEquals(map.size(), configurations.length);
		int total = 0;
		for (int k = 0; k < configurations.length; k++) {
			int[] states = new int[configurations[k].length];
			for (int i = 0; i < states.length; i++) {
				states[i] = configurations[k][i];
			}
			int key = sampling.getLinearCoord(states);
			assertEquals(Integer.valueOf(times[k]), map.get(key));
			assertArrayEquals(configurations[k], sampling.getMultidimensionalCoord(key));
			total += times[k];
		}
		assertEquals(1000, total);
	}
}
