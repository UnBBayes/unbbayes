package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/** The automatic edges of a number stand where they should (#3723). */
public class MixtureTest {

	private final List<NumericDistribution> rows = new ArrayList<NumericDistribution>();
	private final List<Double> weights = new ArrayList<Double>();

	private void row(NumericDistribution row, double weight) {
		rows.add(row);
		weights.add(weight);
	}

	private Mixture mixture() {
		double sum = weights.stream().mapToDouble(Double::doubleValue).sum();
		weights.replaceAll(weight -> weight / sum);
		return new Mixture(rows, weights, false);
	}

	private double upTo(double x) {
		double sum = 0;
		for (int i = 0; i < rows.size(); i++) {
			sum += weights.get(i) * rows.get(i).cumulative(x);
		}
		return sum;
	}

	/** Newton's method jumps to and fro between -2.76 and 5.06 here, where 0.744 is below. */
	@Test
	public void aSearchThatWentInCircles() {
		row(new NormalDistribution(16.6, 0.53157765), 0.066795096);
		row(new NormalDistribution(0.8, 3.4206018), 0.31109437);
		row(new UniformDistribution(3.4, 4.2810993, false), 0.6019509);
		row(new UniformDistribution(4.4, 7.8581347, false), 0.60291773);
		row(new NormalDistribution(0.4, 0.8777033), 0.7146538);
		assertEquals(0.09375, upTo(mixture().quantile(0.09375)), 1e-9);
	}

	/** Each edge of a node has the right probability below it, and is above the one before. */
	@Test
	public void theEdgesOfRandomMixtures() {
		Random random = new Random(3723);
		for (int network = 0; network < 6000; network++) {
			rows.clear();
			weights.clear();
			double apart = 1 + random.nextInt(9); // the widths differ by up to 9 powers of ten
			for (int i = 2 + random.nextInt(5); i > 0; i--) {
				double at = 10 * random.nextGaussian();
				double width = 5 * Math.pow(10, -apart * random.nextDouble());
				row(random.nextInt(3) == 0 ? new UniformDistribution(at, at + width, false) : new NormalDistribution(at, width),
						0.05 + random.nextDouble());
			}
			Mixture mixture = mixture();
			double before = Double.NEGATIVE_INFINITY;
			for (int bin = 1; bin < 32; bin++) {
				double edge = mixture.quantile(bin / 32.0);
				String where = "network " + network + ", edge " + bin + " at " + edge;
				assertTrue(where + " isn't above " + before, edge > before);
				// what lies between the neighbouring doubles counts as right: a very narrow row can have more there than the tolerance
				assertTrue(where, upTo(Math.nextDown(edge)) <= bin / 32.0 + 1e-9 && upTo(Math.nextUp(edge)) >= bin / 32.0 - 1e-9);
				before = edge;
			}
		}
	}

	/** Nearly all of the probability in a width that a double can hardly tell apart, and numbers of very different sizes. */
	@Test(timeout = 10000)
	public void theSearchAlwaysEnds() {
		double[][] cases = { { 1, 1e-15, 0, 1 }, { 1e300, 1, -1e300, 1 }, { 1e300, 1e290, 1e-300, 1e-310 }, { 1e-300, 1e-305, 1, 1e-14 } };
		for (double[] each : cases) {
			rows.clear();
			weights.clear();
			row(new NormalDistribution(each[0], each[1]), 0.5);
			row(new NormalDistribution(each[2], each[3]), 0.5);
			Mixture mixture = mixture();
			for (double p : new double[] { 0.1, 0.3, 0.5, 0.7, 0.9 }) {
				double edge = mixture.quantile(p);
				assertTrue(each[0] + " at " + p + ": " + edge,
						upTo(Math.nextDown(edge)) <= p + 1e-9 && upTo(Math.nextUp(edge)) >= p - 1e-9);
			}
		}
	}

	/** With 32 bins, each has 1/32 of the probability. One of them had none, and another one two shares. */
	@Test
	public void allBinsAreEquallyProbable() {
		row(new NormalDistribution(16.6, 0.53157765), 0.066795096);
		row(new NormalDistribution(0.8, 3.4206018), 0.31109437);
		row(new UniformDistribution(3.4, 4.2810993, false), 0.6019509);
		row(new UniformDistribution(4.4, 7.8581347, false), 0.60291773);
		row(new NormalDistribution(0.4, 0.8777033), 0.7146538);
		Mixture mixture = mixture();
		List<Double> edges = new ArrayList<Double>();
		for (int bin = 1; bin < 32; bin++) {
			edges.add(mixture.quantile(bin / 32.0));
		}
		List<Double> sorted = new ArrayList<Double>(edges);
		Collections.sort(sorted);
		assertEquals(sorted, edges);
		for (int i = 1; i < edges.size(); i++) {
			assertEquals(1 / 32.0, mixture.probability(edges.get(i - 1), edges.get(i)), 1e-9);
		}
	}
}
