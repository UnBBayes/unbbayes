package unbbayes.prs.bn.numeric;

import java.util.Arrays;

/**
 * Probabilities given per bin, {@code bins { ... }}. Nothing is known inside a bin, so everything that would need it is
 * refused: only whole bins have a probability. The last bin holds its upper end; for whole numbers, that end can't be told
 * apart from the rest of its bin.
 */
final class BinsDistribution implements NumericDistribution {

	private final double[] edges;
	private final double[] probabilities;
	private final double[] logs;
	private final boolean whole;

	/** For probabilities that a double can hold. */
	BinsDistribution(double[] edges, double[] probabilities, boolean whole) {
		this(edges, probabilities, Arrays.stream(probabilities).map(Math::log).toArray(), whole);
	}

	/**
	 * @param edges one more than the probabilities, ascending
	 * @param logs the logarithms of the probabilities, also of those that are too small for a double
	 */
	BinsDistribution(double[] edges, double[] probabilities, double[] logs, boolean whole) {
		Families.checkRow(probabilities, "The probabilities of the bins", NumericModelException.Reason.BINS_SUM);
		this.whole = whole;
		this.edges = edges.clone();
		this.probabilities = probabilities.clone();
		this.logs = logs.clone();
	}

	private NumericModelException unknown(String what) {
		return new NumericModelException(what + " isn't known: bins { ... } gives only the probability of each bin. Its edges are "
				+ edgeList() + ".");
	}

	private String edgeList() {
		StringBuilder text = new StringBuilder();
		for (double edge : edges) {
			text.append(text.length() == 0 ? "" : ", ").append(Numbers.text(edge));
		}
		return text.toString();
	}

	@Override
	public double getLow() {
		return edges[0];
	}

	@Override
	public double getHigh() {
		return edges[edges.length - 1];
	}

	@Override
	public double cumulative(double x) {
		if (x >= getHigh()) {
			return 1;
		}
		return probability(Double.NEGATIVE_INFINITY, whole ? Math.floor(x) + 1 : x); // X <= 3 is X < 4
	}

	@Override
	public double probability(double from, double to) {
		double sum = 0;
		for (int i = firstBin(from), end = endBin(to); i < end; i++) {
			sum += probabilities[i];
		}
		return sum;
	}

	@Override
	public double logProbability(double from, double to) {
		double log = Double.NEGATIVE_INFINITY;
		for (int i = firstBin(from), end = endBin(to); i < end; i++) {
			log = Expression.logOfSum(log, logs[i]);
		}
		return log;
	}

	private int firstBin(double from) {
		return from <= getLow() ? 0 : edge(from);
	}

	private int endBin(double to) {
		return isAbove(to) ? probabilities.length : to <= getLow() ? 0 : edge(to);
	}


	/** @return whether every value is below this number, or it is an end that has no probability itself: a real one, or infinity */
	private boolean isAbove(double value) {
		return whole && !Double.isInfinite(getHigh()) ? value > getHigh() : value >= getHigh();
	}

	private int edge(double value) {
		if (isAbove(value)) {
			return probabilities.length;
		}
		int i = Arrays.binarySearch(edges, value + 0.0);
		if (i < 0 || i == probabilities.length) {
			throw new NumericModelException(Numbers.text(value) + " isn't where a bin of bins { ... } starts, and nothing is known inside a bin."
					+ " Its edges are " + edgeList() + ".");
		}
		return i;
	}

	@Override
	public double logDensity(double x) {
		if (x < getLow() || x > getHigh()) {
			return Double.NEGATIVE_INFINITY;
		}
		throw unknown("The density at " + Numbers.text(x));
	}

	@Override
	public double quantile(double p) {
		throw unknown("A quantile");
	}

	@Override
	public double mean() {
		throw unknown("The mean");
	}

	@Override
	public NumericDistribution truncate(double low, double high) {
		throw new NumericModelException("bins { ... } can't be truncated: write the bins that are left.");
	}
}
