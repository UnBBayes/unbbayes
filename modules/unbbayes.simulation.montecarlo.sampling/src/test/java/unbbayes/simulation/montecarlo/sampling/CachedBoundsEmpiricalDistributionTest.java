package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.apache.commons.math3.random.EmpiricalDistribution;
import org.junit.Test;

/**
 * The cached-bounds distribution of {@link EmpiricalDistributionFunctionSampler} (#2694) gives the same bin bounds and the
 * same draws as the library's own {@link EmpiricalDistribution}, also after a second load replaces the data.
 */
public class CachedBoundsEmpiricalDistributionTest {

	private static final int BINS = 3000;	// the sampler's default bin count
	private static final long SEED = 2694L;

	/** {@code n} values, normal around {@code mean}, from a fixed seed. */
	private static double[] data(int n, double mean, long seed) {
		Random random = new Random(seed);
		double[] values = new double[n];
		for (int i = 0; i < n; i++) {
			values[i] = mean + random.nextGaussian();
		}
		return values;
	}

	/** Same bounds, and the same 2,000 draws from the same seed. */
	private static void assertSame(EmpiricalDistribution plain, EmpiricalDistribution cached, String when) {
		assertArrayEquals(when + ": upper bounds", plain.getUpperBounds(), cached.getUpperBounds(), 0d);
		plain.reSeed(SEED);
		cached.reSeed(SEED);
		for (int i = 0; i < 2000; i++) {
			assertEquals(when + ": draw " + i, plain.getNextValue(), cached.getNextValue(), 0d);
		}
		// the cached array is the same object on every call, and still equal to the library's after the draws
		assertArrayEquals(when + ": bounds after drawing", plain.getUpperBounds(), cached.getUpperBounds(), 0d);
	}

	@Test
	public void sameBoundsAndDrawsAsTheLibraryAfterEachLoad() {
		EmpiricalDistribution plain = new EmpiricalDistribution(BINS);
		EmpiricalDistribution cached = new EmpiricalDistributionFunctionSampler.CachedBoundsEmpiricalDistribution(BINS);

		double[] first = data(3245, 0, 1L);
		plain.load(first);
		cached.load(first);
		assertSame(plain, cached, "first load");

		// a second load with other data: the cached bounds must be those of the new data, not the first
		double[] second = data(500, 10, 2L);
		plain.load(second);
		cached.load(second);
		assertSame(plain, cached, "second load");
	}
}
