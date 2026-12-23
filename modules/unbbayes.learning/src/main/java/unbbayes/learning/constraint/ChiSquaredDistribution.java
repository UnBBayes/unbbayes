package unbbayes.learning.constraint;

import org.apache.commons.math3.special.Gamma;

/**
 * The chi-squared distribution's upper tail, which turns a G-squared or Pearson chi-squared
 * statistic into a p-value.
 * <p>
 * The survival function is the regularized upper incomplete gamma function
 * {@code Q(df / 2, x / 2)}, from commons-math3 ({@link Gamma#regularizedGammaQ(double, double)},
 * precision 1e-14), which the core already ships. The learning module's log-gamma comes from the
 * same place (#883), rather than from hand-written copies.
 */
public final class ChiSquaredDistribution {

	private ChiSquaredDistribution() {
	}

	/**
	 * The probability that a chi-squared variable with {@code df} degrees of freedom is at least
	 * {@code statistic}: the p-value of a test with that statistic.
	 *
	 * @param statistic the observed statistic; values at or below zero give 1
	 * @param df degrees of freedom, positive
	 * @return the upper-tail probability, in [0, 1]
	 * @throws IllegalArgumentException if {@code df} is not positive
	 */
	public static double survival(double statistic, double df) {
		if (!(df > 0)) {
			throw new IllegalArgumentException("degrees of freedom must be positive: " + df);
		}
		if (!(statistic > 0)) {
			return 1;
		}
		if (Double.isInfinite(statistic)) {
			return 0;
		}
		return Math.min(1, Math.max(0, Gamma.regularizedGammaQ(df / 2, statistic / 2)));
	}

	/**
	 * The natural logarithm of the gamma function, for positive arguments
	 * ({@link Gamma#logGamma(double)}).
	 *
	 * @param x positive argument
	 * @return ln Gamma(x)
	 */
	static double lnGamma(double x) {
		return Gamma.logGamma(x);
	}
}
