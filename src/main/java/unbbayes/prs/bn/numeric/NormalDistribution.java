package unbbayes.prs.bn.numeric;

/** The normal distribution, whole or between two limits. The second parameter is the standard deviation, not the variance. */
final class NormalDistribution implements NumericDistribution {

	/** Below this, dividing by the probability between the limits would lose digits. */
	private static final double LEAST_MASS = 1e-300;

	private final double mean;
	private final double sd;
	private final double low;
	private final double high;
	/** the limits in standard deviations from the mean, and the probability between them */
	private final double zLow;
	private final double zHigh;
	private final double mass;

	NormalDistribution(double mean, double sd) {
		this(mean, sd, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
	}

	private NormalDistribution(double mean, double sd, double low, double high) {
		if (Double.isNaN(mean) || Double.isInfinite(mean)) {
			throw new NumericModelException("The mean of a normal distribution must be a number, not " + Numbers.text(mean) + ".");
		}
		if (!(sd > 0) || Double.isInfinite(sd)) {
			throw new NumericModelException("The standard deviation of a normal distribution must be above 0, not "
					+ Numbers.text(sd) + ".", -1, sd <= 0 ? NumericModelException.Reason.DEVIATION : null, sd);
		}
		this.mean = mean;
		this.sd = sd;
		this.low = low;
		this.high = high;
		this.zLow = (low - mean) / sd;
		this.zHigh = (high - mean) / sd;
		this.mass = StandardNormal.between(zLow, zHigh);
		if (mass < LEAST_MASS) {
			throw new NumericModelException("normal(mean: " + Numbers.text(mean) + ", sd: " + Numbers.text(sd)
					+ ") has almost no probability from " + Numbers.text(low) + " to " + Numbers.text(high)
					+ ", so it can't be truncated to that.", -1, NumericModelException.Reason.FAR_AWAY, low, high);
		}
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
		return Double.isNaN(x) ? x : x >= high ? 1 : probability(Double.NEGATIVE_INFINITY, x);
	}

	@Override
	public double probability(double from, double to) {
		return Math.min(1, StandardNormal.between(Math.max(zLow, (from - mean) / sd), Math.min(zHigh, (to - mean) / sd)) / mass);
	}

	@Override
	public double logProbability(double from, double to) {
		double probability = probability(from, to);
		return probability > LEAST_MASS ? Math.log(probability)
				: StandardNormal.logBetween(Math.max(zLow, (from - mean) / sd), Math.min(zHigh, (to - mean) / sd)) - Math.log(mass);
	}

	@Override
	public double logDensity(double x) {
		return x < low || x > high ? Double.NEGATIVE_INFINITY
				: StandardNormal.logDensity((x - mean) / sd) - Math.log(sd) - Math.log(mass);
	}

	@Override
	public double peakDensity() {
		return density(Math.min(high, Math.max(low, mean)));
	}

	@Override
	public double quantile(double p) {
		Families.checkProbability(p);
		if (p == 0 || p == 1) {
			return p == 0 ? low : high;
		}
		// count from the nearer tail, where a probability keeps its digits
		double below = StandardNormal.upperTail(-zLow) + p * mass;
		double z = below <= 0.5 ? -StandardNormal.upperQuantile(below)
				: StandardNormal.upperQuantile(StandardNormal.upperTail(zHigh) + (1 - p) * mass);
		return Math.min(high, Math.max(low, mean + sd * z));
	}

	@Override
	public double mean() {
		return Double.isInfinite(low) && Double.isInfinite(high) ? mean : mean + sd * StandardNormal.meanBetween(zLow, zHigh);
	}

	@Override
	public double meanBetween(double from, double to) {
		Families.checkLimits(this, from, to);
		double a = Math.max(zLow, (from - mean) / sd);
		double b = Math.min(zHigh, (to - mean) / sd);
		return Math.min(high, Math.max(low, mean + sd * StandardNormal.meanBetween(a, b)));
	}

	@Override
	public NumericDistribution truncate(double from, double to) {
		Families.checkLimits(this, from, to);
		return new NormalDistribution(mean, sd, Math.max(low, from), Math.min(high, to));
	}
}
