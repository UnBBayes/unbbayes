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

	/** so many standard deviations out, the density is still far from the end of a double's range */
	private static final double FAR = 30;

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

	/** @return the natural logarithm of {@link #upperTail(double)}, for any z */
	static double logUpperTail(double z) {
		if (z < 10) {
			return Math.log(upperTail(z));
		}
		if (Double.isInfinite(z)) {
			return Double.NEGATIVE_INFINITY;
		}
		// the tail divided by the density, as Laplace's continued fraction: 1 / (z + 1 / (z + 2 / (z + 3 / ...)))
		double fraction = 0;
		for (int i = 30; i > 0; i--) {
			fraction = i / (z + fraction);
		}
		return logDensity(z) - Math.log(z + fraction);
	}

	/** @return the natural logarithm of {@link #between(double, double)}, also where that is too small for a double */
	static double logBetween(double a, double b) {
		if (!(a < b)) {
			return Double.NEGATIVE_INFINITY;
		}
		if (b <= 0) {
			return logBetween(-b, -a);
		}
		if (a <= 0) {
			return Math.log(between(a, b)); // it has the middle, so it isn't small
		}
		if (!isNarrow(a, b)) {
			double tail = logUpperTail(a);
			return tail + Math.log1p(-Math.exp(logUpperTail(b) - tail));
		}
		double half = (b - a) / 2;
		double sum = 0; // the integral of the density divided by the density at a
		for (int i = 0; i < NODE.length; i++) {
			for (int side = -1; side <= 1; side += 2) {
				double distance = half * (1 + side * NODE[i]);
				sum += WEIGHT[i] * Math.exp(-distance * (a + distance / 2));
			}
		}
		return logDensity(a) + Math.log(half * sum);
	}

	/** @return the mean of the values between a and b */
	static double meanBetween(double a, double b) {
		if (b < -FAR) {
			return -meanBetween(-b, -a);
		}
		if (a > FAR) { // a density is too small for a double there: everything is relative to the one at a
			if (isNarrow(a, b)) {
				return a + distanceFrom(a, b);
			}
			double log = logBetween(a, b);
			return Math.min(b, Math.max(a, Math.exp(logDensity(a) - log) - Math.exp(logDensity(b) - log)));
		}
		if (isNarrow(a, b)) {
			return a + integrate(a, b, true) / integrate(a, b, false);
		}
		double mean = (density(a) - density(b)) / between(a, b);
		return Math.min(b, Math.max(a, mean));
	}

	/** @return the mean distance of the values between a and b from a, for a narrow interval far out */
	private static double distanceFrom(double a, double b) {
		double half = (b - a) / 2;
		double all = 0;
		double sum = 0;
		for (int i = 0; i < NODE.length; i++) {
			for (int side = -1; side <= 1; side += 2) {
				double distance = half * (1 + side * NODE[i]);
				double each = WEIGHT[i] * Math.exp(-distance * (a + distance / 2));
				all += each;
				sum += each * distance;
			}
		}
		return sum / all;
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
