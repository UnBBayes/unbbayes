package unbbayes.learning.constraint;

import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.junit.Test;

/**
 * The array count of {@link ContingencyTest} (#2694) gives bit-for-bit the results of its map count: the same statistic,
 * degrees of freedom, p-value and sample size, for both statistics, with missing cells and with weights.
 */
public class ContingencyTestDenseStrataTest {

	private static final int[] ARITIES = { 2, 3, 2, 4, 3, 2 };

	/** {@code rows} rows of dependent values, about 5% of the cells missing. */
	private static int[][] data(int rows, long seed) {
		Random random = new Random(seed);
		int[][] data = new int[rows][ARITIES.length];
		for (int r = 0; r < rows; r++) {
			for (int v = 0; v < ARITIES.length; v++) {
				// each variable copies the previous one half of the time, so the tests have something to find
				int value = v > 0 && random.nextBoolean() ? data[r][v - 1] % ARITIES[v] : random.nextInt(ARITIES[v]);
				data[r][v] = random.nextInt(20) == 0 ? ContingencyTest.MISSING : value;
			}
		}
		return data;
	}

	private static void assertSameResults(int[][] data, int[] weights, ContingencyTest.Statistic statistic) {
		ContingencyTest dense = new ContingencyTest(data, ARITIES, weights, statistic);
		ContingencyTest map = new ContingencyTest(data, ARITIES, weights, statistic);
		map.denseStrata = false;
		int[][] conditions = { {}, { 2 }, { 2, 3 }, { 1, 4, 5 }, { 2, 3, 4, 5 } };
		for (int[] z : conditions) {
			int x = other(-1, z);
			int y = other(x, z);
			assertSame(dense, map, x, y, z, statistic);
			assertSame(dense, map, y, x, z, statistic);	// and the other way round
		}
	}

	private static void assertSame(ContingencyTest dense, ContingencyTest map, int x, int y, int[] z,
			ContingencyTest.Statistic statistic) {
		IndependenceTestResult a = dense.test(x, y, z);
		IndependenceTestResult b = map.test(x, y, z);
		String where = statistic + " x=" + x + " y=" + y + " z=" + java.util.Arrays.toString(z);
		assertEquals(where, Double.doubleToLongBits(b.getStatistic()), Double.doubleToLongBits(a.getStatistic()));
		assertEquals(where, b.getDegreesOfFreedom(), a.getDegreesOfFreedom());
		assertEquals(where, Double.doubleToLongBits(b.getPValue()), Double.doubleToLongBits(a.getPValue()));
		assertEquals(where, Double.doubleToLongBits(b.getSampleSize()), Double.doubleToLongBits(a.getSampleSize()));
	}

	/** The first variable that is neither {@code x} nor in {@code z}. */
	private static int other(int x, int[] z) {
		next: for (int v = 0; v < ARITIES.length; v++) {
			if (v == x) {
				continue;
			}
			for (int c : z) {
				if (c == v) {
					continue next;
				}
			}
			return v;
		}
		throw new IllegalArgumentException();
	}

	@Test
	public void theArrayCountGivesTheMapCountsResults() {
		int[][] data = data(2000, 2694L);
		for (ContingencyTest.Statistic statistic : ContingencyTest.Statistic.values()) {
			assertSameResults(data, null, statistic);
		}
	}

	@Test
	public void withWeights() {
		int[][] data = data(500, 7L);
		int[] weights = new int[data.length];
		Random random = new Random(3L);
		for (int r = 0; r < weights.length; r++) {
			weights[r] = 1 + random.nextInt(5);
		}
		for (ContingencyTest.Statistic statistic : ContingencyTest.Statistic.values()) {
			assertSameResults(data, weights, statistic);
		}
	}
}
