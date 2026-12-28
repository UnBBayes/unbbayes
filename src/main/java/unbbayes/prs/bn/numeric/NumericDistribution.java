package unbbayes.prs.bn.numeric;

/**
 * A distribution of a numeric node with all its parameters known: one row of its table before the bins. Immutable.
 * For whole numbers, the density is the probability of the value.
 * <p>
 * For reading only: a program shouldn't implement it, as later versions can add methods without a default.
 */
public interface NumericDistribution {

	/** @return the smallest value it can have, or negative infinity */
	double getLow();

	/** @return the largest value it can have, or positive infinity */
	double getHigh();

	/** @return the probability of a value up to x, x included */
	double cumulative(double x);

	/** @return the probability of a value from low, included, up to high, not included; precise far out in a tail too */
	double probability(double low, double high);

	/**
	 * @return the natural logarithm of {@link #probability(double, double)}, also where the probability itself is too small for a
	 *         double and reads 0; negative infinity only if there is no such value
	 */
	default double logProbability(double low, double high) {
		return Math.log(probability(low, high));
	}

	/** @return the natural logarithm of the density at x: it keeps values that are too small for a number; negative infinity for 0 */
	double logDensity(double x);

	/** @return the density at x or, for whole numbers, the probability of x */
	default double density(double x) {
		return Math.exp(logDensity(x));
	}

	/** @return the largest density of any value, or a larger number; infinity if it isn't known */
	default double peakDensity() {
		return Double.POSITIVE_INFINITY;
	}

	/**
	 * @param p from 0 to 1
	 * @return the smallest value whose {@link #cumulative(double)} is at least p. For a truncated distribution whose limits
	 *         have a tiny probability themselves, p times that may be too small for a double; it is then the lower limit
	 */
	double quantile(double p);

	double mean();

	/** @return the mean of the values from low to high, both included, also where they have almost no probability */
	default double meanBetween(double low, double high) {
		return truncate(low, high).mean();
	}

	/**
	 * @return this distribution given that the value is from low to high, both included
	 * @throws NumericModelException if there is no such value, or its probability is too small to divide by
	 */
	NumericDistribution truncate(double low, double high);
}
