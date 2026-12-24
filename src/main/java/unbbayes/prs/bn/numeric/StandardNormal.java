package unbbayes.prs.bn.numeric;

import org.apache.commons.math3.special.Erf;

/** The normal distribution with mean 0 and standard deviation 1, precise relative to the result also far out in a tail. */
final class StandardNormal {

	private static final double LOG_SQRT_2_PI = 0.5 * Math.log(2 * Math.PI);

	/** Nodes and weights of Gauss-Legendre integration with 10 points on -1..1, the positive half. */
	private static final double[] NODE = { 0.1488743389816312, 0.4333953941292472, 0.6794095682990244, 0.8650633666889845,
			0.9739065285171717 };
	private static final double[] WEIGHT = { 0.2955242247147529, 0.2692667193099963, 0.2190863625159820, 0.1494513491505806,
			0.0666713443086881 };

	private StandardNormal() {
	}

	static double logDensity(double z) {
		return -0.5 * z * z - LOG_SQRT_2_PI;
	}

	private static double density(double z) {
		return Math.exp(logDensity(z));
	}

	/** @return the probability of a value above z */
	static double upperTail(double z) {
		return 0.5 * Erf.erfc(z / Math.sqrt(2));
	}

	/** @return the probability of a value between a and b */
	static double between(double a, double b) {
		if (!(a < b)) {
			return 0;
		}
		if (b <= 0) {
			return between(-b, -a); // the upper tail keeps its digits, the cumulative probability near 1 doesn't
		}
		if (isNarrow(a, b)) {
			return integrate(a, b, false);
		}
		return a >= 0 ? upperTail(a) - upperTail(b) : 1 - upperTail(-a) - upperTail(b);
	}

	/** @return the mean of the values between a and b */
	static double meanBetween(double a, double b) {
		if (isNarrow(a, b)) {
			return a + integrate(a, b, true) / integrate(a, b, false);
		}
		double mean = (density(a) - density(b)) / between(a, b);
		return Math.min(b, Math.max(a, mean));
	}

	/** Whether the density changes so little from a to b that a difference of two tails would lose digits. */
	private static boolean isNarrow(double a, double b) {
		return (b - a) * (1 + Math.max(Math.abs(a), Math.abs(b))) < 1;
	}

	/** The integral of the density from a to b or, for the mean, of the density times the distance from a. */
	private static double integrate(double a, double b, boolean timesDistance) {
		double half = (b - a) / 2;
		double sum = 0;
		for (int i = 0; i < NODE.length; i++) {
			for (int side = -1; side <= 1; side += 2) {
				double distance = half * (1 + side * NODE[i]);
				sum += WEIGHT[i] * density(a + distance) * (timesDistance ? distance : 1);
			}
		}
		return half * sum;
	}

	/** @return the value that has probability q above it */
	static double upperQuantile(double q) {
		if (q <= 0) {
			return Double.POSITIVE_INFINITY;
		}
		if (q >= 1) {
			return Double.NEGATIVE_INFINITY;
		}
		if (q > 0.5) {
			return -upperQuantile(1 - q);
		}
		// Abramowitz and Stegun 26.2.23 is within 4.5e-4; each step below about triples the correct digits (Halley)
		double t = Math.sqrt(-2 * Math.log(q));
		double z = t - (2.515517 + t * (0.802853 + t * 0.010328)) / (1 + t * (1.432788 + t * (0.189269 + t * 0.001308)));
		for (int i = 0; i < 3; i++) {
			double error = (upperTail(z) - q) / density(z);
			z += error / (1 - 0.5 * z * error);
		}
		return z;
	}
}
