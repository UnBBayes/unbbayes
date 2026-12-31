package unbbayes.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.apache.commons.math3.random.Well19937c;
import org.junit.Test;

/**
 * Compares {@link DirichletSampler} with the exact means and variances of the Dirichlet distribution:
 * for alphas ai with sum s, state i has mean ai / s and variance ai (s - ai) / (s^2 (s + 1)).
 * The seeds are fixed, so a run is always the same.
 *
 * @author src-shou.matsumoto
 */
public class DirichletSamplerTest {

	private static final int DRAWS = 100000;

	private static void assertMoments(double... alphas) {
		DirichletSampler sampler = new DirichletSampler(alphas);
		Well19937c random = new Well19937c(5008);
		double[] sum = new double[alphas.length];
		double[] squares = new double[alphas.length];
		for (int draw = 0; draw < DRAWS; draw++) {
			double[] sample = sampler.sample(random);
			double total = 0;
			for (int i = 0; i < sample.length; i++) {
				assertTrue("not a probability: " + sample[i], sample[i] >= 0 && sample[i] <= 1);
				total += sample[i];
				sum[i] += sample[i];
				squares[i] += sample[i] * sample[i];
			}
			assertEquals(1, total, 1e-9);
		}
		double s = 0;
		for (double alpha : alphas) {
			s += alpha;
		}
		for (int i = 0; i < alphas.length; i++) {
			double mean = sum[i] / DRAWS;
			assertEquals("mean of state " + i, alphas[i] / s, mean, 0.006);
			assertEquals("variance of state " + i, alphas[i] * (s - alphas[i]) / (s * s * (s + 1)),
					squares[i] / DRAWS - mean * mean, 0.004);
		}
	}

	@Test
	public void meansAndVariancesAreTheExactOnes() {
		assertMoments(1, 3);
		assertMoments(2, 5, 3);
		assertMoments(200, 50);
		assertMoments(0.1, 0.3);
		assertMoments(0.01, 0.03);
		assertMoments(0.5, 2, 0.2, 1);
	}

	/** Here nearly every draw of the gamma distribution is smaller than the smallest double (#5008). */
	@Test
	public void verySmallCountsPutTheWeightOnOneState() {
		assertMoments(0.001, 0.003);
		assertMoments(0.0005, 0.0015);
	}

	@Test
	public void sameSeedSameSamples() {
		DirichletSampler sampler = new DirichletSampler(new double[] { 2, 0.5, 1 });
		Well19937c first = new Well19937c(7);
		Well19937c second = new Well19937c(7);
		for (int draw = 0; draw < 100; draw++) {
			assertArrayEquals(sampler.sample(first), sampler.sample(second), 0);
		}
		assertEquals(3, sampler.sample().length);
	}

	@Test
	public void zeroAndVanishingAlphas() {
		Well19937c random = new Well19937c(1);
		assertEquals(0, new DirichletSampler(new double[] { 0, 2, 3 }).sample(random)[0], 0);
		assertArrayEquals(new double[] { 0.5, 0.5 }, new DirichletSampler(new double[] { 0, 0 }).sample(random), 0);
		double[] vanishing = new DirichletSampler(new double[] { 1e-320, 1e-320 }).sample(random);
		assertEquals(1, vanishing[0] + vanishing[1], 0);
		assertEquals(1, Math.max(vanishing[0], vanishing[1]), 0);
	}

	@Test(expected = IllegalArgumentException.class)
	public void negativeAlphaIsRefused() {
		new DirichletSampler(new double[] { 1, -1 });
	}

	@Test(expected = IllegalArgumentException.class)
	public void alphaThatIsNoNumberIsRefused() {
		new DirichletSampler(new double[] { 1, 1 }).setAlphas(new double[] { 1, Double.NaN });
	}

}
