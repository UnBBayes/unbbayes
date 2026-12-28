package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;

/**
 * A sampler that stops early gives only the samples that it drew (#4259). The rows of the others were all 0, which reads as every
 * node in its first state.
 */
@RunWith(Parameterized.class)
public class EarlyStopSamplingTest {

	private static final File WET_GRASS = new File("src/test/resources/testCases/evaluation/WetGrass.xml");

	private static final int ASKED = 1000;

	/** So short that the sampler stops after one sample, on every computer. */
	private static final long NO_TIME = -1;

	@Parameters(name = "likelihood weighting: {0}")
	public static List<Object[]> samplers() {
		return Arrays.asList(new Object[] { false }, new Object[] { true });
	}

	private final boolean isWeighted;

	private final MatrixMonteCarloSampling sampler;

	public EarlyStopSamplingTest(boolean isWeighted) {
		this.isWeighted = isWeighted;
		this.sampler = isWeighted ? new LikelihoodWeightingSampling() : new MatrixMonteCarloSampling();
	}

	private byte[][] sample(int asked, long timeMillis) throws Exception {
		ProbabilisticNetwork network = new XMLBIFIO().load(WET_GRASS);
		if (isWeighted) {
			network.getNodes().forEach(node -> ((TreeVariable) node).initMarginalList());
			((TreeVariable) network.getNodeAt(network.getNodeCount() - 1)).addFinding(0);
		}
		sampler.setRandom(new Random(4259));
		sampler.start(network, asked, timeMillis);
		return sampler.getSampledStatesMatrix();
	}

	private float[] weights() {
		return isWeighted ? ((LikelihoodWeightingSampling) sampler).getFullStatesSetWeight() : new float[0];
	}

	private void assertFirst(int drawn, byte[][] all, float[] allWeights, byte[][] samples) {
		assertEquals(drawn, samples.length);
		for (int row = 0; row < drawn; row++) {
			assertArrayEquals("sample " + row, all[row], samples[row]);
		}
		if (isWeighted) {
			assertArrayEquals(Arrays.copyOf(allWeights, drawn), weights(), 0);
		}
	}

	@Test
	public void theTimeLimitLeavesTheSamplesThatWereDrawn() throws Exception {
		byte[][] all = sample(ASKED, Long.MAX_VALUE);
		float[] allWeights = weights();
		assertEquals(ASKED, all.length);
		assertFalse(sampler.isTimeLimitReached());
		assertFirst(1, all, allWeights, sample(ASKED, NO_TIME));
		assertTrue(sampler.isTimeLimitReached());
		assertEquals("the next one is whole again", ASKED, sample(ASKED, Long.MAX_VALUE).length);
		assertFalse(sampler.isTimeLimitReached());
	}

	@Test
	public void aListenerLeavesTheSamplesThatWereDrawn() throws Exception {
		byte[][] all = sample(ASKED, Long.MAX_VALUE);
		float[] allWeights = weights();
		sampler.addSampleGenerationListener((from, number) -> number < 99);
		int[] heard = new int[1];
		sampler.addSampleGenerationListener((from, number) -> {
			assertEquals("the number of the sample, also when another listener stops", heard[0]++, number);
			return true;
		});
		assertFirst(100, all, allWeights, sample(ASKED, Long.MAX_VALUE));
		assertEquals(100, heard[0]);
		assertFalse("it wasn't the time", sampler.isTimeLimitReached());
	}

	@Test
	public void aStopAfterTheLastSampleIsNotEarly() throws Exception {
		assertEquals(1, sample(1, NO_TIME).length);
		assertFalse(sampler.isTimeLimitReached());
	}
}
