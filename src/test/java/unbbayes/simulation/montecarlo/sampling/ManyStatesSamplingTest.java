package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collection;
import java.util.Random;
import java.util.function.Supplier;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;

/**
 * #73: the Monte Carlo samplers store each sampled state in a byte. A node with more than 128
 * states used to wrap around: the loop that picks the state counted with a byte, so drawing a
 * state past 127 read cdf[-128] and failed, and a state stored as a negative byte could not be
 * read back. States are now stored as unsigned bytes (read them with
 * {@link IMonteCarloSampling#stateIndex(byte)}), which covers up to
 * {@link IMonteCarloSampling#MAX_STATES} = 256 states; a node with more states is rejected
 * before sampling with a message that names it.
 * <p>
 * The tests read the states with {@code & 0xFF} rather than with stateIndex, so that they also
 * compile, and fail, on the code before the fix.
 */
@RunWith(Parameterized.class)
public class ManyStatesSamplingTest {

	@Parameters(name = "{0}")
	public static Collection<Object[]> samplers() {
		return Arrays.asList(new Object[][] {
			{ "Matrix", (Supplier<AMonteCarloSampling>) MatrixMonteCarloSampling::new },
			{ "Map", (Supplier<AMonteCarloSampling>) MapMonteCarloSampling::new },
			{ "LikelihoodWeighting", (Supplier<AMonteCarloSampling>) LikelihoodWeightingSampling::new },
		});
	}

	@Parameter(0)
	public String name;

	@Parameter(1)
	public Supplier<AMonteCarloSampling> factory;

	/**
	 * X has 200 states and is in state 150 with probability 1; its child Y is "on" only when X
	 * is in state 150. Every trial must read back X = 150 and Y = on: the state is past 127, so
	 * it must be drawn, stored and used as a parent coordinate without wrapping.
	 */
	@Test
	public void testStateAbove127IsSampledAndUsedAsParent() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("many");
		ProbabilisticNode x = newNode(net, "X", 200);
		PotentialTable px = x.getProbabilityFunction();
		for (int i = 0; i < 200; i++) {
			px.setValue(i, i == 150 ? 1f : 0f);
		}
		ProbabilisticNode y = newNode(net, "Y", 2);
		net.addEdge(new Edge(x, y));
		PotentialTable py = y.getProbabilityFunction();
		int[] coord = new int[2];
		for (int xs = 0; xs < 200; xs++) {
			coord[py.indexOfVariable(x)] = xs;
			coord[0] = 0;
			py.setValue(coord, xs == 150 ? 0f : 1f);
			coord[0] = 1;
			py.setValue(coord, xs == 150 ? 1f : 0f);
		}

		AMonteCarloSampling sampling = factory.get();
		sampling.setRandom(new Random(73L));
		sampling.start(net, 20);
		byte[][] sample = sampling.getSampledStatesMatrix();
		int posX = sampling.getSamplingNodeOrderQueue().indexOf(x);
		int posY = sampling.getSamplingNodeOrderQueue().indexOf(y);
		assertEquals(20, sample.length);
		for (byte[] trial : sample) {
			assertEquals("X", 150, trial[posX] & 0xFF);
			assertEquals("Y", 1, trial[posY] & 0xFF);
		}
	}

	/**
	 * A uniform node with 256 states, the most a byte holds: every sampled state is one of its
	 * states, the states past 127 are drawn about half of the time, and the highest one is drawn.
	 */
	@Test
	public void testUniformNodeWith256States() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("uniform");
		ProbabilisticNode x = newNode(net, "X", 256);
		PotentialTable px = x.getProbabilityFunction();
		for (int i = 0; i < 256; i++) {
			px.setValue(i, 1f / 256);
		}

		int trials = 20000;
		AMonteCarloSampling sampling = factory.get();
		sampling.setRandom(new Random(73L));
		sampling.start(net, trials);
		byte[][] sample = sampling.getSampledStatesMatrix();
		assertEquals(trials, sample.length);
		int[] counts = new int[256];
		for (byte[] trial : sample) {
			counts[trial[0] & 0xFF]++;
		}
		int upperHalf = 0;
		for (int i = 128; i < 256; i++) {
			upperHalf += counts[i];
		}
		// Binomial(20000, 1/2): standard deviation about 71, so 4 of them is about 0.014.
		assertEquals("share of states 128..255", 0.5, upperHalf / (double) trials, 0.015);
		assertTrue("state 255 drawn", counts[255] > 0);
	}

	/** A node with more states than a byte holds is rejected before sampling, by name. */
	@Test
	public void testMoreThan256StatesIsRejected() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("too many");
		ProbabilisticNode x = newNode(net, "Huge", 257);
		PotentialTable px = x.getProbabilityFunction();
		for (int i = 0; i < 257; i++) {
			px.setValue(i, 1f / 257);
		}

		AMonteCarloSampling sampling = factory.get();
		sampling.setRandom(new Random(73L));
		try {
			sampling.start(net, 1000);
			fail("expected an IllegalArgumentException");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Huge"));
			assertTrue(e.getMessage(), e.getMessage().contains("257"));
			assertTrue(e.getMessage(), e.getMessage().contains("256"));
		}
	}

	private static ProbabilisticNode newNode(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState(name + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}
}
