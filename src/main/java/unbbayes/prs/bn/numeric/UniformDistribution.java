package unbbayes.prs.bn.numeric;

/** Every value from low to high, both included, is equally likely: real numbers, or whole numbers. */
final class UniformDistribution implements NumericDistribution {

	private final double low;
	private final double high;
	private final boolean whole;

	UniformDistribution(double low, double high, boolean whole) {
		if (Double.isNaN(low) || Double.isNaN(high) || Double.isInfinite(low) || Double.isInfinite(high)
				|| (whole ? low > high : low >= high)) {
			throw new NumericModelException("A uniform distribution needs a low number below its high one, not "
					+ Numbers.text(low) + " and " + Numbers.text(high) + ".");
		}
		if (whole && !(Numbers.isWholeOrInfinite(low) && Numbers.isWholeOrInfinite(high))) {
			throw new NumericModelException("A uniform distribution of an Int needs whole numbers, not " + Numbers.text(low)
					+ " and " + Numbers.text(high) + ".");
		}
		this.low = low;
		this.high = high;
		this.whole = whole;
		// every probability divides by the width: an infinite one gave a table of NaN (#3852)
		if (Double.isInfinite(size())) {
			throw new NumericModelException("The range from " + Numbers.text(low) + " to " + Numbers.text(high)
					+ " is too wide to calculate with: its width is above the largest number. Use a narrower range.",
					-1, NumericModelException.Reason.TOO_WIDE);
		}
	}

	/** @return the length of the range or, for whole numbers, how many there are */
	private double size() {
		return whole ? high - low + 1 : high - low;
	}

	@Override
	public double getLow() {
		return low;
	}

	@Override
	public double getHigh() {
		return high;
	}

	@Override
	public double cumulative(double x) {
		return probability(low, whole ? Math.floor(x) + 1 : x);
	}

	@Override
	public double probability(double from, double to) {
		double first = Math.max(low, whole ? Math.ceil(from) : from);
		double end = Math.min(whole ? high + 1 : high, whole ? Math.ceil(to) : to);
		return Math.max(0, end - first) / size();
	}

	@Override
	public double logDensity(double x) {
		return x < low || x > high || whole && !Numbers.isWholeOrInfinite(x) ? Double.NEGATIVE_INFINITY : -Math.log(size());
	}

	@Override
	public double peakDensity() {
		return 1 / size();
	}

	@Override
	public double quantile(double p) {
		Families.checkProbability(p);
		if (!whole) {
			return Math.min(high, low + p * (high - low));
		}
		double steps = p * size();
		double near = Math.rint(steps);
		// p = 0.3 of ten numbers is the third one, although 0.3 * 10 may come out just above 3
		double count = Math.abs(steps - near) < 1e-9 * Math.max(1, near) ? near : Math.ceil(steps);
		return low + Math.max(1, Math.min(size(), count)) - 1;
	}

	@Override
	public double mean() {
		return low + (high - low) / 2;
	}

	@Override
	public NumericDistribution truncate(double from, double to) {
		Families.checkLimits(this, from, to);
		return new UniformDistribution(Math.max(low, whole ? Math.ceil(from) : from), Math.min(high, whole ? Math.floor(to) : to),
				whole);
	}
}
