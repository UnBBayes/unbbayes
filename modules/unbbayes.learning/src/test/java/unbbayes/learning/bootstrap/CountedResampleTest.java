package unbbayes.learning.bootstrap;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.junit.Test;

/** Drawing from counts is drawing from the rows written out in full (#3131). */
public class CountedResampleTest {

	@Test
	public void aSeedDrawsTheCasesOfTheRowsWrittenOut() {
		int[] counts = { 3, 0, 1, 996 };
		int[] rowOf = new int[1000];
		for (int i = 0; i < 1000; i++) {
			rowOf[i] = i < 3 ? 0 : i < 4 ? 2 : 3;
		}
		int[] expected = new int[4];
		Random random = new Random(7);
		for (int i = 0; i < 1000; i++) {
			expected[rowOf[random.nextInt(1000)]]++;
		}
		assertArrayEquals(expected, CountedResample.draw(counts, 1000, new Random(7)));
	}

	@Test
	public void aLargeNumberOfCasesIsDrawnInOneGo() {
		int[] counts = { 500000000, 0, 1500000000, 1 };
		long[] sums = new long[4];
		for (int i = 0; i < 200; i++) {
			int[] drawn = CountedResample.draw(counts, 2000000001, new Random(i));
			long all = 0;
			for (int row = 0; row < 4; row++) {
				all += drawn[row];
				sums[row] += drawn[row];
			}
			assertEquals(2000000001, all);
		}
		assertEquals(0, sums[1]);
		// the mean of 200 numbers with a standard deviation of 19,365; the limit is five times that of the mean
		assertEquals(500000000, sums[0] / 200.0, 6850);
		assertEquals("one case is drawn about once each time", 200, sums[3], 71);
	}

	/** Mean and variance of a binomial distribution: n p, and n p (1 - p). */
	@Test
	public void theSplittingGivesABinomialDistribution() {
		Random random = new Random(1);
		int tries = 40000;
		for (double p : new double[] { 0.02, 0.5, 0.9 }) {
			int n = 1000;
			double sum = 0, squares = 0;
			for (int i = 0; i < tries; i++) {
				double x = CountedResample.binomial(n, p, random);
				sum += x;
				squares += x * x;
			}
			double mean = sum / tries, variance = squares / tries - mean * mean;
			assertEquals(n * p, mean, 5 * Math.sqrt(n * p * (1 - p) / tries));
			assertEquals(1, variance / (n * p * (1 - p)), 0.04);
		}
		assertEquals(0, CountedResample.binomial(1000, 0, random));
		assertEquals(1000, CountedResample.binomial(1000, 1, random));
	}
}
