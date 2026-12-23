package unbbayes.learning.constraint;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.learning.constraint.ContingencyTest.Statistic;
import unbbayes.learning.score.DiscreteData;

/** The chi-squared p-values and the G-squared and chi-squared tests (#378). */
public class ContingencyTestTest {

	private static final int[] BINARY = { 2, 2, 2 };

	/** Rows with the given counts of (x, y) for x, y in {0, 1}, and z = 0. */
	private static int[][] table(int n00, int n01, int n10, int n11) {
		List<int[]> rows = new ArrayList<int[]>();
		int[][] cells = { { 0, 0, n00 }, { 0, 1, n01 }, { 1, 0, n10 }, { 1, 1, n11 } };
		for (int[] cell : cells) {
			for (int k = 0; k < cell[2]; k++) {
				rows.add(new int[] { cell[0], cell[1], 0 });
			}
		}
		return rows.toArray(new int[0][]);
	}

	@Test
	public void chiSquaredSurvivalMatchesKnownQuantiles() {
		assertEquals(0.05, ChiSquaredDistribution.survival(3.841458820694124, 1), 1e-12);
		assertEquals(0.05, ChiSquaredDistribution.survival(5.991464547107979, 2), 1e-12);
		assertEquals(0.01, ChiSquaredDistribution.survival(6.6348966010212145, 1), 1e-12);
		assertEquals(0.05, ChiSquaredDistribution.survival(31.410432844230918, 20), 1e-11);
		// with 2 degrees of freedom the tail is exp(-x / 2)
		for (double x : new double[] { 0.1, 1, 3, 10, 50 }) {
			assertEquals(Math.exp(-x / 2), ChiSquaredDistribution.survival(x, 2), 1e-13);
		}
		assertEquals(1, ChiSquaredDistribution.survival(0, 3), 0);
		assertEquals(0, ChiSquaredDistribution.survival(1e5, 3), 1e-300);
		assertEquals(Math.log(24), ChiSquaredDistribution.lnGamma(5), 1e-12);
		assertEquals(0.5 * Math.log(Math.PI), ChiSquaredDistribution.lnGamma(0.5), 1e-12);
	}

	@Test
	public void statisticsMatchTheirFormulas() {
		int[][] data = table(10, 20, 30, 40);
		// margins 30 / 70 and 40 / 60, n = 100: expected 12, 18, 28, 42
		double g2 = 2 * (10 * Math.log(10 / 12.0) + 20 * Math.log(20 / 18.0)
				+ 30 * Math.log(30 / 28.0) + 40 * Math.log(40 / 42.0));
		double x2 = 4 / 12.0 + 4 / 18.0 + 4 / 28.0 + 4 / 42.0;

		IndependenceTestResult g = new ContingencyTest(data, BINARY, null, Statistic.G_SQUARED)
				.test(0, 1, new int[0]);
		assertEquals(g2, g.getStatistic(), 1e-12);
		assertEquals(1, g.getDegreesOfFreedom());
		assertEquals(ChiSquaredDistribution.survival(g2, 1), g.getPValue(), 1e-15);
		assertEquals(100, g.getSampleSize(), 0);

		IndependenceTestResult c = new ContingencyTest(data, BINARY, null, Statistic.CHI_SQUARED)
				.test(0, 1, new int[0]);
		assertEquals(x2, c.getStatistic(), 1e-12);
		assertEquals(1, c.getDegreesOfFreedom());
		// symmetric in x and y
		assertEquals(g2, new ContingencyTest(data, BINARY, null, Statistic.G_SQUARED)
				.test(1, 0, new int[0]).getStatistic(), 1e-12);
	}

	@Test
	public void degreesOfFreedomSkipEmptyRowsAndColumns() {
		// x has 3 states, y has 3, z has 2; in stratum z = 0 only x in {0, 1} and y in {0, 1}
		// occur (df 1); in z = 1 all of them occur (df 4); total 5 instead of 8
		int[] arities = { 3, 3, 2 };
		List<int[]> rows = new ArrayList<int[]>();
		Random random = new Random(1);
		for (int r = 0; r < 400; r++) {
			rows.add(new int[] { random.nextInt(2), random.nextInt(2), 0 });
			rows.add(new int[] { random.nextInt(3), random.nextInt(3), 1 });
		}
		ContingencyTest test = new ContingencyTest(rows.toArray(new int[0][]), arities, null,
				Statistic.G_SQUARED);
		assertEquals(5, test.test(0, 1, new int[] { 2 }).getDegreesOfFreedom());
	}

	@Test
	public void independentDataIsAcceptedAndDependentDataRejected() {
		Random random = new Random(1);
		int[][] data = new int[2000][3];
		for (int[] row : data) {
			row[2] = random.nextInt(2);
			// x and y both copy z with noise: dependent, but independent given z
			row[0] = random.nextDouble() < 0.9 ? row[2] : 1 - row[2];
			row[1] = random.nextDouble() < 0.9 ? row[2] : 1 - row[2];
		}
		for (Statistic statistic : Statistic.values()) {
			ContingencyTest test = new ContingencyTest(data, BINARY, null, statistic);
			assertFalse(statistic.name(), test.test(0, 1, new int[0]).isIndependent(0.01));
			assertTrue(statistic.name(), test.test(0, 1, new int[] { 2 }).isIndependent(0.01));
			assertEquals(2, test.getTestCount());
		}
	}

	@Test
	public void weightsCountAsRepeatedRows() {
		int[][] compact = { { 0, 0, 0 }, { 0, 1, 0 }, { 1, 0, 0 }, { 1, 1, 0 } };
		int[] weights = { 10, 20, 30, 40 };
		IndependenceTestResult weighted = new ContingencyTest(compact, BINARY, weights,
				Statistic.G_SQUARED).test(0, 1, new int[0]);
		IndependenceTestResult expanded = new ContingencyTest(table(10, 20, 30, 40), BINARY, null,
				Statistic.G_SQUARED).test(0, 1, new int[0]);
		assertEquals(expanded.getStatistic(), weighted.getStatistic(), 1e-12);
		assertEquals(100, weighted.getSampleSize(), 0);
	}

	@Test
	public void rowsMissingATestedValueAreSkipped() {
		int[][] data = { { 0, 0, -1 }, { 1, 1, -1 }, { 0, -1, 0 }, { 0, 0, 1 }, { 1, 1, 1 },
				{ 0, 1, 1 } };
		ContingencyTest test = new ContingencyTest(data, BINARY, null, Statistic.G_SQUARED);
		assertEquals(5, test.test(0, 1, new int[0]).getSampleSize(), 0);
		assertEquals(3, test.test(0, 1, new int[] { 2 }).getSampleSize(), 0);
	}

	@Test
	public void deterministicConditioningIsUntestableAndCountsAsDependence() {
		// y = x, z = x: given z, neither x nor y varies
		int[][] data = new int[100][];
		for (int r = 0; r < data.length; r++) {
			int v = r % 2;
			data[r] = new int[] { v, v, v };
		}
		ContingencyTest test = new ContingencyTest(data, BINARY, null, Statistic.G_SQUARED);
		IndependenceTestResult result = test.test(0, 1, new int[] { 2 });
		assertFalse(result.isTestable());
		assertEquals(0, result.getDegreesOfFreedom());
		assertFalse(result.isIndependent(0.05));

		// a constant variable is independent of anything
		int[][] constant = new int[50][];
		for (int r = 0; r < constant.length; r++) {
			constant[r] = new int[] { 0, r % 2, 0 };
		}
		IndependenceTestResult marginal = new ContingencyTest(constant, BINARY, null,
				Statistic.G_SQUARED).test(0, 1, new int[0]);
		assertTrue(marginal.isTestable());
		assertTrue(marginal.isIndependent(0.05));
	}

	@Test(expected = IllegalArgumentException.class)
	public void outOfRangeStatesAreRejected() {
		new ContingencyTest(new int[][] { { 0, 2, 0 } }, BINARY, null, Statistic.G_SQUARED);
	}

	@Test(expected = IllegalArgumentException.class)
	public void conditioningOnXIsRejected() {
		new ContingencyTest(table(1, 1, 1, 1), BINARY, null, Statistic.G_SQUARED).test(0, 1,
				new int[] { 0 });
	}

	/** #888: a test built from DiscreteData counts the same weighted rows as the int[] form. */
	@Test
	public void fromDataMatchesTheRowsAndWeights() {
		// the compacted table of statisticsMatchTheirFormulas: one row per cell, weighted by its count
		int[][] rows = { { 0, 0, 0 }, { 0, 1, 0 }, { 1, 0, 0 }, { 1, 1, 0 } };
		int[] counts = { 10, 20, 30, 40 };
		DiscreteData data = DiscreteData.withCounts(new String[] { "X", "Y", "Z" }, BINARY, rows, counts);
		for (Statistic statistic : Statistic.values()) {
			IndependenceTestResult want = new ContingencyTest(table(10, 20, 30, 40), BINARY, null, statistic)
					.test(0, 1, new int[0]);
			IndependenceTestResult got = ContingencyTest.fromData(data, statistic).test(0, 1, new int[0]);
			assertEquals(want.getStatistic(), got.getStatistic(), 1e-12);
			assertEquals(want.getPValue(), got.getPValue(), 1e-15);
			assertEquals(100, got.getSampleSize(), 0);
		}
		// fractional weights, which only DiscreteData can carry, count as they are
		DiscreteData half = new DiscreteData(new String[] { "X", "Y", "Z" }, BINARY, rows,
				new double[] { 5, 10, 15, 20 });
		assertEquals(50, ContingencyTest.fromData(half, Statistic.G_SQUARED).test(0, 1, new int[0])
				.getSampleSize(), 0);
	}

	/**
	 * #888: DiscreteData's missing-value policy (complete cases) holds for the test too. A row
	 * whose untested column is missing counts in the int[] form (test-wise deletion) but not in a
	 * test built from DiscreteData, so the tests and the scores of one learner use the same rows.
	 */
	@Test
	public void fromDataUsesTheCompleteCases() {
		int[][] complete = table(10, 20, 30, 40);
		List<int[]> rows = new ArrayList<int[]>();
		for (int[] row : complete) {
			rows.add(row);
		}
		for (int k = 0; k < 25; k++) {
			rows.add(new int[] { 1, 1, DiscreteData.MISSING }); // Z missing: dropped once
		}
		rows.add(new int[] { DiscreteData.MISSING, 0, 0 });
		int[][] all = rows.toArray(new int[0][]);
		DiscreteData data = new DiscreteData(new String[] { "X", "Y", "Z" }, BINARY, all, null);
		assertEquals(26, data.getDroppedRowCount());

		IndependenceTestResult got = ContingencyTest.fromData(data, Statistic.G_SQUARED).test(0, 1, new int[0]);
		IndependenceTestResult want = new ContingencyTest(complete, BINARY, null, Statistic.G_SQUARED)
				.test(0, 1, new int[0]);
		assertEquals(100, got.getSampleSize(), 0);
		assertEquals(want.getStatistic(), got.getStatistic(), 1e-12);
		// the int[] form keeps the 25 rows for a test of X and Y alone
		assertEquals(125, new ContingencyTest(all, BINARY, null, Statistic.G_SQUARED).test(0, 1, new int[0])
				.getSampleSize(), 0);
	}

	@Test(expected = IllegalArgumentException.class)
	public void fromDataNeedsData() {
		ContingencyTest.fromData(null, Statistic.G_SQUARED);
	}
}
