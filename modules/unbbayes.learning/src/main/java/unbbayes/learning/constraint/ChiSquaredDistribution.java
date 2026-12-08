package unbbayes.learning.constraint;

/**
 * The chi-squared distribution's upper tail, which turns a G-squared or Pearson chi-squared
 * statistic into a p-value.
 * <p>
 * The survival function is the regularized upper incomplete gamma function
 * {@code Q(df / 2, x / 2)}, computed with its series for small arguments and Lentz's continued
 * fraction otherwise (Press et al., <i>Numerical Recipes</i>, 3rd ed., section 6.2). Precision is
 * about 1e-14, well past what a significance test needs.
 */
public final class ChiSquaredDistribution {

	private static final int MAX_ITERATIONS = 10000;
	private static final double EPSILON = 1e-15;
	private static final double TINY = 1e-300;

	/** Lanczos coefficients (g = 7, n = 9). */
	private static final double[] LANCZOS = { 0.99999999999980993, 676.5203681218851,
			-1259.1392167224028, 771.32342877765313, -176.61502916214059, 12.507343278686905,
			-0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7 };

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
		return regularizedUpperGamma(df / 2, statistic / 2);
	}

	/**
	 * The regularized upper incomplete gamma function {@code Q(a, x) = Gamma(a, x) / Gamma(a)}.
	 *
	 * @param a shape, positive
	 * @param x argument, non-negative
	 * @return Q(a, x)
	 */
	static double regularizedUpperGamma(double a, double x) {
		if (x <= 0) {
			return 1;
		}
		if (x < a + 1) {
			return Math.max(0, 1 - lowerSeries(a, x));
		}
		return upperContinuedFraction(a, x);
	}

	/** P(a, x) by its power series; converges fast for x &lt; a + 1. */
	private static double lowerSeries(double a, double x) {
		double term = 1 / a;
		double sum = term;
		double denominator = a;
		for (int n = 0; n < MAX_ITERATIONS; n++) {
			denominator++;
			term *= x / denominator;
			sum += term;
			if (Math.abs(term) < Math.abs(sum) * EPSILON) {
				break;
			}
		}
		return sum * Math.exp(-x + a * Math.log(x) - lnGamma(a));
	}

	/** Q(a, x) by Lentz's continued fraction; converges fast for x &gt;= a + 1. */
	private static double upperContinuedFraction(double a, double x) {
		double b = x + 1 - a;
		double c = 1 / TINY;
		double d = 1 / b;
		double h = d;
		for (int i = 1; i < MAX_ITERATIONS; i++) {
			double an = -i * (i - a);
			b += 2;
			d = an * d + b;
			if (Math.abs(d) < TINY) {
				d = TINY;
			}
			c = b + an / c;
			if (Math.abs(c) < TINY) {
				c = TINY;
			}
			d = 1 / d;
			double delta = d * c;
			h *= delta;
			if (Math.abs(delta - 1) < EPSILON) {
				break;
			}
		}
		return Math.exp(-x + a * Math.log(x) - lnGamma(a)) * h;
	}

	/**
	 * The natural logarithm of the gamma function (Lanczos approximation), for positive arguments.
	 *
	 * @param x positive argument
	 * @return ln Gamma(x)
	 */
	static double lnGamma(double x) {
		if (x < 0.5) {
			// reflection formula
			return Math.log(Math.PI / Math.abs(Math.sin(Math.PI * x))) - lnGamma(1 - x);
		}
		double z = x - 1;
		double sum = LANCZOS[0];
		double t = z + 7.5;
		for (int i = 1; i < LANCZOS.length; i++) {
			sum += LANCZOS[i] / (z + i);
		}
		return 0.5 * Math.log(2 * Math.PI) + (z + 0.5) * Math.log(t) - t + Math.log(sum);
	}
}
