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

	/**
	 * Quick, also for very many rows, because it needs no quantile. The probability between two values is at most their distance
	 * times the largest density. So quantiles that are this far apart in probability have a least distance, and it only has to be
	 * more than a double can lose at the size of these values.
	 *
	 * @param step a probability
	 * @return true if it is certain that {@link #quantile(double)} gives different values for all probabilities from step to
	 *         1 - step that are at least step apart; false if two may be the same
	 */
	boolean isApart(double step) {
		if (!(step > 100 * TOLERANCE)) {
			return false; // the quantiles themselves aren't that precise
		}
		double peak = 0;
		for (int i = 0; i < rows.length; i++) {
			peak += weights[i] * rows[i].peakDensity();
		}
		double distance = step / 2 / peak; // half of the step is left for what the quantiles are off by
		if (!(distance > (whole ? 1 : 0))) {
			return false; // a whole number may have more probability than a step
		}
		double farthest = distance * (1L << 49); // up to here, neighbouring doubles are at most an eighth of the distance apart
		return upTo(-farthest) < step / 2 && upTo(farthest) > 1 - step / 2;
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

	/**
	 * Newton's method, but only while each step is at most half as long as the one before; otherwise the interval is halved. So it
	 * can't jump to and fro between the same values. It needs no limit on the number of tries: each one makes the interval smaller,
	 * and at the latest it ends where no double is left in it.
	 */
	private double realQuantile(double p, double low, double high) {
		double x = low / 2 + high / 2;
		double lastStep = high - low;
		while (x > low && x < high) {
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
			if (!(next > low && next < high && Math.abs(next - x) <= lastStep / 2)) { // also if it is NaN
				next = low / 2 + high / 2;
			}
			lastStep = Math.abs(next - x);
			x = next;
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
