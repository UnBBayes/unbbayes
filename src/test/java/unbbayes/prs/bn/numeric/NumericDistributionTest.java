package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import org.junit.Test;

import unbbayes.prs.bn.numeric.BinEdges.Origin;

/** The families against closed forms and direct integration, the types and the bin edges (#2803). */
public class NumericDistributionTest {

	private static final double INF = Double.POSITIVE_INFINITY;
	private static final List<Double> NONE = Collections.emptyList();

	/** Fails unless the two agree to this many parts of the expected number, so that a tail counts as much as the middle. */
	private static void close(String what, double expected, double actual, double relative) {
		assertEquals(what, 1, expected == 0 && actual == 0 ? 1 : actual / expected, relative);
	}

	/** Simpson's rule. */
	private static double integrate(DoubleUnaryOperator f, double from, double to) {
		int steps = 20000;
		double h = (to - from) / steps;
		double sum = f.applyAsDouble(from) + f.applyAsDouble(to);
		for (int i = 1; i < steps; i++) {
			sum += f.applyAsDouble(from + i * h) * (i % 2 == 1 ? 4 : 2);
		}
		return sum * h / 3;
	}

	static String refusal(Runnable action) {
		try {
			action.run();
		} catch (NumericModelException e) {
			return e.getMessage();
		}
		throw new AssertionError("not refused");
	}

	/** Known values of the normal distribution, from published tables, up to 37 standard deviations out. */
	@Test
	public void normalAgainstKnownValues() {
		NormalDistribution d = new NormalDistribution(0, 1);
		assertEquals(0.5, d.cumulative(0), 1e-16);
		close("1.96", 0.9750021048517795, d.cumulative(1.96), 1e-14);
		close("-5", 2.866515718791939e-7, d.cumulative(-5), 1e-12);
		close("-10", 7.619853024160527e-24, d.cumulative(-10), 1e-12);
		close("above 10", 7.619853024160527e-24, d.probability(10, INF), 1e-12);
		close("-37", 5.725571222524577e-300, d.cumulative(-37), 1e-10);
		close("density", 0.3989422804014327, d.density(0), 1e-15);
		NormalDistribution shifted = new NormalDistribution(85, 10);
		close("sd, not variance", 0.8413447460685429, shifted.cumulative(95), 1e-14);
		assertEquals(85, shifted.mean(), 0);
		assertEquals("a density too small for a number", -0.5 * 1e4 - 0.5 * Math.log(2 * Math.PI) - Math.log(10),
				shifted.logDensity(1085), 1e-9);
	}

	/** The quantile undoes the cumulative probability, in the middle and in both tails. */
	@Test
	public void quantiles() {
		NormalDistribution d = new NormalDistribution(3, 2);
		for (double p : new double[] { 1e-300, 1e-100, 1e-20, 1e-6, 0.01, 0.3, 0.5, 0.7, 0.99 }) {
			close("p = " + p, p, d.cumulative(d.quantile(p)), 1e-10);
		}
		assertEquals(3 + 2 * 1.959963984540054, d.quantile(0.975), 1e-12);
		assertEquals(-INF, d.quantile(0), 0);
		assertEquals(INF, d.quantile(1), 0);
		NumericDistribution cut = d.truncate(4, 5);
		for (double p = 0; p <= 1; p += 0.125) {
			assertEquals("cut, p = " + p, p, cut.cumulative(cut.quantile(p)), 1e-13);
		}
	}

	/** Between limits: wide, narrow, on one side, across the mean and far out in a tail, against direct integration. */
	@Test
	public void truncatedNormalAgainstIntegration() {
		double[][] limits = { { -1, 2 }, { 0, 0.001 }, { 0.5, 0.500001 }, { 2, 3 }, { 8, 9 }, { -9, -8 }, { 20, 20.01 }, { 30, 31 },
				{ -0.2, 0.2 }, { -30, 1 }, { -31, -30.5 } };
		for (double[] ab : limits) {
			NumericDistribution d = new NormalDistribution(0, 1).truncate(ab[0], ab[1]);
			String name = Arrays.toString(ab);
			assertEquals(name + " adds up to 1", 1, integrate(d::density, ab[0], ab[1]), 1e-9);
			// the distance from the nearer limit, so that a mean that is only somewhere between them is not enough
			double middle = (ab[0] + ab[1]) / 2;
			close(name + " mean", integrate(x -> (x - ab[0]) * d.density(x), ab[0], ab[1]), d.mean() - ab[0], 1e-6);
			close(name + " lower half", integrate(d::density, ab[0], middle), d.probability(ab[0], middle), 1e-9);
			assertEquals(name, 1, d.cumulative(ab[1]), 0);
			assertEquals(name, 0, d.cumulative(ab[0]), 0);
			assertEquals(name, 0, d.density(ab[1] + 1), 0);
		}
		double hazard = 1 / Math.sqrt(2 * Math.PI) * Math.exp(-2) / 0.022750131948179212;
		assertEquals("one limit, closed form", hazard, new NormalDistribution(0, 1).truncate(2, INF).mean(), 1e-12);
		assertTrue(refusal(() -> new NormalDistribution(0, 1).truncate(40, 50)).contains("almost no probability"));
	}

	/** A width above the largest double is infinite, and every probability would be NaN (#3852). */
	@Test
	public void aUniformWiderThanADoubleIsRefused() {
		assertTrue(refusal(() -> new UniformDistribution(-1.7e308, 1.7e308, false)).contains("too wide"));
		assertTrue(refusal(() -> new UniformDistribution(-1.7e308, 1.7e308, true)).contains("too wide"));
		// a wide range whose width still is a number
		NumericDistribution wide = new UniformDistribution(-8e307, 8e307, false);
		assertEquals(0.5, wide.probability(0, 8e307), 1e-15);
		assertEquals(0, wide.mean(), 0);
	}

	@Test
	public void uniform() {
		NumericDistribution real = new UniformDistribution(2, 6, false);
		assertEquals(0.25, real.cumulative(3), 0);
		assertEquals(0.25, real.density(6), 1e-16);
		assertEquals(0, real.density(6.1), 0);
		assertEquals(4, real.mean(), 0);
		assertEquals(5, real.quantile(0.75), 0);
		NumericDistribution whole = new UniformDistribution(1, 10, true);
		assertEquals("3 is one of the first three", 0.3, whole.cumulative(3), 1e-16);
		assertEquals(0.3, whole.cumulative(3.9), 1e-16);
		assertEquals("4 is not below 4", 0.3, whole.probability(1, 4), 1e-16);
		assertEquals(0.1, whole.density(4), 1e-16);
		assertEquals(0, whole.density(4.5), 0);
		assertEquals(5.5, whole.mean(), 0);
		for (int i = 1; i <= 10; i++) {
			assertEquals(i, whole.quantile(i / 10.0), 0);
		}
		NumericDistribution cut = whole.truncate(2.5, 6);
		assertEquals(3, cut.getLow(), 0);
		assertEquals(0.25, cut.density(6), 1e-16);
	}

	@Test
	public void binsKnowOnlyTheirEdges() {
		NumericDistribution d = new BinsDistribution(new double[] { 0, 10, 20, INF }, new double[] { 0.2, 0.5, 0.3 }, false);
		assertEquals(0.7, d.cumulative(20), 1e-15);
		assertEquals(0.5, d.probability(10, 20), 0);
		assertEquals(0.8, d.probability(10, INF), 1e-15);
		assertTrue(refusal(() -> d.cumulative(15)).contains("Its edges are 0, 10, 20, inf"));
		assertTrue(refusal(d::mean).contains("isn't known"));
		assertTrue(refusal(() -> d.density(15)).contains("isn't known"));
		assertTrue(refusal(() -> new BinsDistribution(new double[] { 0, 1, 2 }, new double[] { 0.5, 0.4 }, false)).contains("add up to 1"));
		NumericDistribution whole = new BinsDistribution(new double[] { 0, 5, 10 }, new double[] { 0.4, 0.6 }, true);
		assertEquals("4 is the last number of the first bin", 0.4, whole.cumulative(4), 0);
		assertTrue("5 is inside the second bin", refusal(() -> whole.cumulative(5)).contains("6 isn't where a bin"));
		assertEquals(1, whole.cumulative(10), 0);
		assertTrue("10 shares its bin", refusal(() -> whole.probability(0, 10)).contains("10 isn't where a bin"));
		assertEquals(0.6, whole.probability(5, 11), 0);
	}

	@Test
	public void types() {
		for (String text : new String[] { "Real", "Int", "Real[0..200]", "Int[-3..inf]", "Real[-inf..0.5]" }) {
			assertEquals(text, NumericType.parse(text).toString());
		}
		NumericType type = NumericType.parse("Int[0..10]").withUnit("km");
		assertEquals("km", type.getUnit());
		assertTrue(type.contains(10));
		assertFalse(type.contains(2.5));
		assertFalse(type.contains(11));
		assertTrue(refusal(() -> NumericType.parse("Real[5..5]")).contains("empty"));
		assertTrue(refusal(() -> NumericType.parse("Int[0.5..5]")).contains("whole"));
		assertTrue(refusal(() -> NumericType.parse("Float")).contains("Real or Int"));
	}

	/** Bins hold their lower edge; the last one holds both. An edge keeps the first of its reasons. */
	@Test
	public void edges() {
		BinEdges edges = BinEdges.of(NumericType.real(0, 10), Arrays.asList(7.0, 3.5, 300.0), Arrays.asList(3.5, 5.0),
				Arrays.asList(5.0, 1.0));
		assertEquals("0, 1, 3.5, 5, 7, 10", edges.toString());
		assertEquals(Arrays.asList(3.5, 7.0), edges.getEdges(Origin.THRESHOLD));
		assertEquals(Collections.singletonList(5.0), edges.getEdges(Origin.USER));
		assertEquals(Collections.singletonList(1.0), edges.getEdges(Origin.AUTOMATIC));
		assertEquals(Origin.RANGE, edges.getOrigin(5));
		assertEquals(2, edges.binOf(3.5));
		assertEquals(1, edges.binOf(3.4999));
		assertEquals(4, edges.binOf(10));
		assertTrue(refusal(() -> edges.binOf(10.1)).contains("not a value"));
		assertTrue(refusal(() -> BinEdges.of(NumericType.real(0, 10), NONE, Arrays.asList(11.0), NONE)).contains("can't be an edge"));
		BinEdges open = BinEdges.of(NumericType.REAL, NONE, Arrays.asList(-0.0, 0.0), NONE);
		assertEquals("0 is one edge", 2, open.getBinCount());
		assertEquals(0, open.binOf(-1e300));
		assertEquals(1, open.binOf(0));
		assertTrue(open.isEdge(-0.0));
	}

	/** With the edges of a comparison, every whole number in a bin is on the same side of it. */
	@Test
	public void thresholdsMakeAComparisonExact() {
		NumericType type = NumericType.whole(0, 10);
		assertEquals("X <= 3 is X < 4", Arrays.asList(4.0), BinEdges.thresholds(type, Comparison.AT_MOST, 3));
		for (Comparison comparison : Comparison.values()) {
			for (double constant : new double[] { 0, 3, 3.5, 9, 10 }) {
				BinEdges edges = BinEdges.of(type, BinEdges.thresholds(type, comparison, constant), NONE, NONE);
				Boolean[] side = new Boolean[edges.getBinCount()];
				for (int x = 0; x <= 10; x++) {
					boolean now = comparison.test(x, constant);
					int bin = edges.binOf(x);
					if (side[bin] != null) {
						assertEquals("X " + comparison + " " + constant + " at " + x, side[bin], now);
					}
					side[bin] = side[bin] == null ? now : side[bin];
				}
			}
		}
		double large = 1L << 53; // large + 1 is large, so X <= large can't become X < large + 1
		assertEquals(Arrays.asList(large), BinEdges.thresholds(NumericType.INT, Comparison.AT_MOST, large - 1));
		for (Comparison comparison : Comparison.values()) {
			for (double constant : new double[] { large, -large, 1e300, Double.NaN }) {
				assertTrue(refusal(() -> BinEdges.thresholds(NumericType.INT, comparison, constant)).contains("2^53"));
			}
		}
		assertTrue(refusal(() -> NumericType.whole(0, large)).contains("2^53"));
		assertTrue(refusal(() -> BinEdges.of(NumericType.REAL, Arrays.asList(Double.NaN), NONE, NONE)).contains("NaN"));
		assertTrue(Double.isNaN(new NormalDistribution(0, 1).cumulative(Double.NaN)));
		assertTrue(refusal(() -> BinEdges.thresholds(NumericType.REAL, Comparison.EQUAL, 3)).contains("probability 0"));
	}

	/** The probabilities of the bins add up to 1, also with open tails, whole numbers and tiny bins. */
	@Test
	public void probabilitiesOfTheBins() {
		BinEdges open = BinEdges.of(NumericType.REAL, NONE, Arrays.asList(-1.0, 0.0, 1.0), NONE);
		double tail = 0.15865525393145707;
		assertArrayEquals(new double[] { tail, 0.5 - tail, 0.5 - tail, tail }, open.probabilities(new NormalDistribution(0, 1)), 1e-15);
		BinEdges whole = BinEdges.of(NumericType.whole(0, 10), NONE, Arrays.asList(4.0), NONE);
		assertArrayEquals("10 counts", new double[] { 4 / 11.0, 7 / 11.0 }, whole.probabilities(new UniformDistribution(0, 10, true)),
				1e-15);
		BinEdges six = BinEdges.of(NumericType.whole(1, 6), BinEdges.thresholds(NumericType.whole(1, 6), Comparison.EQUAL, 6), NONE,
				NONE);
		assertArrayEquals("a six has its own bin", new double[] { 5 / 6.0, 1 / 6.0 },
				six.probabilities(new UniformDistribution(1, 6, true)), 1e-15);
		assertTrue(refusal(() -> whole.probabilities(new UniformDistribution(0, 11, true))).contains("leave the range"));
	}

	/** The logarithm of a tail agrees with the tail as long as a double can hold it, and goes on smoothly after that. */
	@Test
	public void logarithmsOfTails() {
		for (double z = -8; z < 37; z += 0.37) {
			assertEquals("" + z, Math.log(StandardNormal.upperTail(z)), StandardNormal.logUpperTail(z), 1e-11);
			for (double width : new double[] { 1e-6, 0.001, 0.02, 0.5, 3, Double.POSITIVE_INFINITY }) {
				double log = Math.log(StandardNormal.between(z, z + width));
				assertEquals(z + " to " + (z + width), log, StandardNormal.logBetween(z, z + width), 1e-9);
				assertEquals("the other side", log, StandardNormal.logBetween(-z - width, -z), 1e-9);
			}
		}
		// the tail divided by the density is 1/z - 1/z^3 + 3/z^5, within 15/z^7
		for (double z : new double[] { 50, 300, 1000 }) {
			double ratio = 1 / z - Math.pow(z, -3) + 3 * Math.pow(z, -5);
			assertEquals(1, Math.exp(StandardNormal.logUpperTail(z) - StandardNormal.logDensity(z)) / ratio, 15 * Math.pow(z, -6) + 1e-9);
			double narrow = 0.1 / z;
			assertEquals(1, Math.exp(StandardNormal.logBetween(z, z + narrow) - StandardNormal.logUpperTail(z)) / -Math.expm1(-0.1), 1e-3);
		}
		assertEquals(Double.NEGATIVE_INFINITY, StandardNormal.logUpperTail(Double.POSITIVE_INFINITY), 0);
		assertEquals(Double.NEGATIVE_INFINITY, StandardNormal.logBetween(3, 3), 0);
	}

	@Test
	public void theLargestDensityIsTheOneAtThePeak() {
		NormalDistribution normal = new NormalDistribution(3, 2);
		assertEquals(1 / (2 * Math.sqrt(2 * Math.PI)), normal.peakDensity(), 1e-15);
		// cut off on one side of the mean, the peak is at the nearest limit
		assertEquals(normal.truncate(5, 9).density(5), normal.truncate(5, 9).peakDensity(), 0);
		assertEquals(normal.truncate(-4, 1).density(1), normal.truncate(-4, 1).peakDensity(), 0);
		assertEquals(0.25, new UniformDistribution(1, 5, false).peakDensity(), 0);
		assertEquals(0.2, new UniformDistribution(1, 5, true).peakDensity(), 0);
	}
}
