package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Tests that the Monte Carlo sampler can be made reproducible by giving it a seeded
 * {@link Random} through {@link AMonteCarloSampling#setRandom(Random)} (#43).
 */
public class MatrixMonteCarloSamplingTest {

	/** A small network whose CPTs are not deterministic, so samples do vary. */
	private static final File WET_GRASS = new File("src/test/resources/testCases/evaluation/WetGrass.xml");

	/** Number of trials: enough for two unseeded samples to differ in practice. */
	private static final int TRIALS = 1000;

	/**
	 * Draws a sample of {@link #TRIALS} trials from a freshly loaded WetGrass network.
	 * @param random generator for the sampler, or null to keep the sampler's default.
	 * @return the sampled states matrix.
	 */
	private byte[][] sample(Random random) throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(WET_GRASS);
		MatrixMonteCarloSampling sampling = new MatrixMonteCarloSampling();
		if (random != null) {
			sampling.setRandom(random);
		}
		sampling.start(net, TRIALS);
		return sampling.getSampledStatesMatrix();
	}

	/** The same seed gives exactly the same sample. */
	@Test
	public void testSameSeedGivesSameSample() throws Exception {
		byte[][] first = sample(new Random(43L));
		byte[][] second = sample(new Random(43L));
		assertEquals(TRIALS, first.length);
		for (int trial = 0; trial < TRIALS; trial++) {
			assertArrayEquals("trial " + trial, first[trial], second[trial]);
		}
	}

	/** Different seeds give different samples, i.e. the seed is really what drives sampling. */
	@Test
	public void testDifferentSeedsGiveDifferentSamples() throws Exception {
		byte[][] first = sample(new Random(1L));
		byte[][] second = sample(new Random(2L));
		assertFalse(Arrays.deepEquals(first, second));
	}

	/** The generator set is the one returned, and a null generator is rejected. */
	@Test(expected = IllegalArgumentException.class)
	public void testSetRandom() {
		MatrixMonteCarloSampling sampling = new MatrixMonteCarloSampling();
		Random random = new Random(0L);
		sampling.setRandom(random);
		assertSame(random, sampling.getRandom());
		sampling.setRandom(null);
	}

}
