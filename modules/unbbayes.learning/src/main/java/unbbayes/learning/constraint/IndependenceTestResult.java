package unbbayes.learning.constraint;

/**
 * The outcome of one conditional-independence test: the statistic, its degrees of freedom, the
 * p-value and the number of rows used.
 * <p>
 * A test with zero degrees of freedom carries no evidence either way (for example, when the
 * conditioning set determines one of the variables). Such a result is {@link #isTestable() not
 * testable}; {@link #isIndependent(double)} then answers "dependent", so that a learner never
 * removes an edge without evidence. The one exception is an unconditional test: a variable with a
 * single observed value is independent of everything, so that test reports p = 1.
 */
public final class IndependenceTestResult {

	private final double statistic;
	private final int degreesOfFreedom;
	private final double pValue;
	private final double sampleSize;
	private final boolean testable;

	/**
	 * @param statistic the G-squared or chi-squared statistic
	 * @param degreesOfFreedom degrees of freedom, adjusted for empty rows and columns
	 * @param pValue the p-value, in [0, 1]
	 * @param sampleSize the (weighted) number of rows the test used
	 * @param testable false when the test carries no evidence (see the class comment)
	 */
	public IndependenceTestResult(double statistic, int degreesOfFreedom, double pValue,
			double sampleSize, boolean testable) {
		this.statistic = statistic;
		this.degreesOfFreedom = degreesOfFreedom;
		this.pValue = pValue;
		this.sampleSize = sampleSize;
		this.testable = testable;
	}

	/** @return the test statistic */
	public double getStatistic() {
		return statistic;
	}

	/** @return the degrees of freedom, after removing empty rows and columns in each stratum */
	public int getDegreesOfFreedom() {
		return degreesOfFreedom;
	}

	/** @return the p-value; 0 for an untestable conditional test */
	public double getPValue() {
		return pValue;
	}

	/** @return the (weighted) number of rows without missing values in the tested columns */
	public double getSampleSize() {
		return sampleSize;
	}

	/** @return false if the test had zero degrees of freedom and a non-empty conditioning set */
	public boolean isTestable() {
		return testable;
	}

	/**
	 * @param alpha the significance level
	 * @return true if the test does not reject independence at {@code alpha}
	 */
	public boolean isIndependent(double alpha) {
		return testable && pValue > alpha;
	}

	@Override
	public String toString() {
		return String.format(java.util.Locale.ROOT, "stat=%.4f df=%d p=%.4g n=%.0f%s", statistic,
				degreesOfFreedom, pValue, sampleSize, testable ? "" : " (untestable)");
	}
}
