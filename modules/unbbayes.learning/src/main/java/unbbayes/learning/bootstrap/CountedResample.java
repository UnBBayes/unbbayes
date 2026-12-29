package unbbayes.learning.bootstrap;

import java.util.Random;

/**
 * Draws a resample of data with counts (#3131) without writing the rows out: only how often each row was drawn.
 */
final class CountedResample {

	/** Up to this many cases, each one is drawn, which gives the resample of the rows written out in full. */
	static final int MOST_SINGLE_DRAWS = 10000000;

	private CountedResample() {
	}

	/**
	 * @param counts how many cases each row stands for
	 * @param size   how many cases to draw
	 * @return how many of them fell on each row
	 */
	static int[] draw(int[] counts, int size, Random random) {
		long cases = 0;
		for (int count : counts) {
			cases += count;
		}
		if (cases < 1 || cases > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("the counts must add up to 1 to " + Integer.MAX_VALUE + ", not " + cases);
		}
		return Math.max(cases, size) <= MOST_SINGLE_DRAWS ? drawEach(counts, (int) cases, size, random)
				: drawTogether(counts, cases, size, random);
	}

	/** Uses the random numbers as the rows written out in full do, so that a seed gives the same cases. */
	private static int[] drawEach(int[] counts, int cases, int size, Random random) {
		int[] rowOf = new int[cases];
		for (int row = 0, at = 0; row < counts.length; row++) {
			for (int i = 0; i < counts[row]; i++) {
				rowOf[at++] = row;
			}
		}
		int[] drawn = new int[counts.length];
		for (int i = 0; i < size; i++) {
			drawn[rowOf[random.nextInt(cases)]]++;
		}
		return drawn;
	}

	/** Row by row: how many of the cases that are left fall on this row, and not on a later one. */
	private static int[] drawTogether(int[] counts, long cases, int size, Random random) {
		int[] drawn = new int[counts.length];
		long casesLeft = cases;
		int left = size;
		for (int row = 0; row < counts.length && left > 0; row++) {
			drawn[row] = counts[row] == casesLeft ? left : binomial(left, (double) counts[row] / casesLeft, random);
			left -= drawn[row];
			casesLeft -= counts[row];
		}
		return drawn;
	}

	/**
	 * How many of n tries succeed, each with probability p. It isn't an approximation: the i-th smallest of n random numbers
	 * has a beta distribution, which tells on which side of p at least half of the tries fall (Devroye 1986, X.4.3).
	 */
	static int binomial(int n, double p, Random random) {
		int successes = 0;
		while (n > 30) {
			int middle = n / 2 + 1;
			double x = gamma(middle, random);
			double y = gamma(n + 1 - middle, random);
			double number = x / (x + y); // the middle one of n random numbers
			if (number <= p) {
				successes += middle;
				n -= middle;
				p = Math.min(1, (p - number) / (1 - number));
			} else {
				n = middle - 1;
				p = Math.min(1, p / number);
			}
		}
		for (int i = 0; i < n; i++) {
			successes += random.nextDouble() < p ? 1 : 0;
		}
		return successes;
	}

	/** A random number with a gamma distribution of this shape, 1 or more (Marsaglia and Tsang 2000). */
	private static double gamma(double shape, Random random) {
		double d = shape - 1.0 / 3;
		double c = 1 / Math.sqrt(9 * d);
		while (true) {
			double normal = random.nextGaussian();
			double v = 1 + c * normal;
			if (v > 0) {
				v = v * v * v;
				if (Math.log(1 - random.nextDouble()) < normal * normal / 2 + d - d * v + d * Math.log(v)) {
					return d * v;
				}
			}
		}
	}
}
