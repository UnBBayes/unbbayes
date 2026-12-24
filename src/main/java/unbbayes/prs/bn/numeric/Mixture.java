package unbbayes.prs.bn.numeric;

import java.util.List;

/**
 * What a numeric node looks like over all rows of its table together: each row's distribution with the row's weight. It
 * places the automatic edges and says which value stands for a bin.
 */
final class Mixture {

	/** how far, in probability, an edge may be from where it should be: far less than any bin needs */
	private static final double TOLERANCE = 1e-10;

	private final NumericDistribution[] rows;
	private final double[] weights;
	private final boolean whole;

	/** @param weights they add up to 1 */
	Mixture(List<NumericDistribution> rows, List<Double> weights, boolean whole) {
		this.rows = rows.toArray(new NumericDistribution[0]);
		this.weights = weights.stream().mapToDouble(Double::doubleValue).toArray();
		this.whole = whole;
	}

	/** @return the probability from low, included, up to high, not included */
	double probability(double low, double high) {
		double sum = 0;
		for (int i = 0; i < rows.length; i++) {
			sum += weights[i] * rows[i].probability(low, high);
		}
		return sum;
	}

	private double upTo(double x) {
		double sum = 0;
		for (int i = 0; i < rows.length; i++) {
			sum += weights[i] * rows[i].cumulative(x);
		}
		return sum;
	}

	private double density(double x) {
		double sum = 0;
		for (int i = 0; i < rows.length; i++) {
			sum += weights[i] * rows[i].density(x);
		}
		return sum;
	}

	/** @return a value with this probability below it or at it; for whole numbers, the smallest one with at least that */
	double quantile(double p) {
		if (rows.length == 1) {
			return rows[0].quantile(p);
		}
		// where every row has reached p, all of them together have too
		double low = Double.POSITIVE_INFINITY;
		double high = Double.NEGATIVE_INFINITY;
		for (NumericDistribution row : rows) {
			double each = row.quantile(p);
			low = Math.min(low, each);
			high = Math.max(high, each);
		}
		return Double.isInfinite(low) || Double.isInfinite(high) || low == high ? low : whole ? wholeQuantile(p, low, high)
				: realQuantile(p, low, high);
	}

	private double wholeQuantile(double p, double low, double high) {
		while (low < high) {
			double middle = Math.floor(low + (high - low) / 2);
			if (upTo(middle) >= p - TOLERANCE) {
				high = middle;
			} else {
				low = middle + 1;
			}
		}
		return low;
	}

	/** Newton's method, halving the interval whenever a step would leave it. */
	private double realQuantile(double p, double low, double high) {
		double x = low + (high - low) / 2;
		for (int i = 0; i < 100 && x > low && x < high; i++) {
			double error = upTo(x) - p;
			if (Math.abs(error) <= TOLERANCE) {
				break;
			}
			if (error > 0) {
				high = x;
			} else {
				low = x;
			}
			double next = x - error / density(x);
			x = next > low && next < high ? next : low + (high - low) / 2; // NaN is in no interval either
		}
		return x;
	}

	/** @return the mean of the values from low up to high, not included, or NaN if they have no probability to speak of */
	double mean(double low, double high) {
		if (whole && high - low == 1) {
			return low; // the bin has one number
		}
		double mass = 0;
		double sum = 0;
		for (int i = 0; i < rows.length; i++) {
			double each = weights[i] * rows[i].probability(low, high);
			if (each > 0) {
				double mean = mean(rows[i], low, whole ? high - 1 : high);
				if (!Double.isNaN(mean)) {
					mass += each;
					sum += each * mean;
				}
			}
		}
		return sum / mass;
	}

	private static double mean(NumericDistribution row, double low, double high) {
		try {
			return row.truncate(low, high).mean();
		} catch (NumericModelException e) {
			return Double.NaN; // so far out in a tail that its probability is too small to divide by
		}
	}
}
