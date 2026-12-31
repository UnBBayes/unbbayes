package unbbayes.util;

import org.apache.commons.math3.distribution.GammaDistribution;
import org.apache.commons.math3.random.RandomGenerator;
import org.apache.commons.math3.random.SynchronizedRandomGenerator;
import org.apache.commons.math3.random.Well19937c;


/**
 * Sampler of <a href="http://en.wikipedia.org/wiki/Dirichlet_distribution#Random_number_generation">Dirichlet distribution</a>
 * based on <a href="http://en.wikipedia.org/wiki/Gamma_distribution">Gamma distribution</a>:
 * for alphas a1, ..., ak, draws yi from Gamma(ai, 1) and returns yi divided by the sum.
 * <br/>
 * The draws are kept as logarithms until they are normalized. With small alphas (virtual counts near zero)
 * all of yi can be smaller than the smallest double, although nearly all the weight belongs to one state.
 * @author Shou Matsumoto
 * @see org.apache.commons.math3.distribution.GammaDistribution
 */
public class DirichletSampler {

	/** Used by {@link #sample()}. One for all samplers, because a generator is large and slow to seed. */
	private static final RandomGenerator SHARED = new SynchronizedRandomGenerator(new Well19937c());

	private double[] alphas;

	/**
	 * @param alphas : the alpha parameters of the Dirichlet distribution. None may be negative.
	 * A zero alpha stands for a state with probability zero; if all are zero, the states are equally likely.
	 */
	public DirichletSampler(double[] alphas) {
		setAlphas(alphas);
	}

	/**
	 * @return {@link #sample(RandomGenerator)} with a generator seeded from the clock.
	 */
	public double[] sample() {
		return sample(SHARED);
	}

	/**
	 * @param random : generator to draw from. A generator with the same seed gives the same samples.
	 * @return a sample of the Dirichlet distribution of {@link #getAlphas()}: one probability for each alpha.
	 */
	public double[] sample(RandomGenerator random) {
		double[] ret = new double[alphas.length];
		double max = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < alphas.length; i++) {
			ret[i] = logGamma(random, alphas[i]);
			max = Math.max(max, ret[i]);
		}
		if (max == Double.NEGATIVE_INFINITY) {
			// the alphas are zero, or so small that not even a logarithm can hold the draws
			return oneState(random);
		}
		double sum = 0;
		for (int i = 0; i < ret.length; i++) {
			ret[i] = Math.exp(ret[i] - max);
			sum += ret[i];
		}
		for (int i = 0; i < ret.length; i++) {
			ret[i] /= sum;
		}
		return ret;
	}

	/** @return the logarithm of a draw from Gamma(alpha, 1). */
	private static double logGamma(RandomGenerator random, double alpha) {
		if (alpha == 0) {
			return Double.NEGATIVE_INFINITY;
		}
		if (alpha >= 1) {
			return Math.log(new GammaDistribution(random, alpha, 1).sample());
		}
		// Gamma(a) has the distribution of Gamma(a + 1) * U^(1/a), with U uniform in (0, 1]
		return Math.log(new GammaDistribution(random, alpha + 1, 1).sample()) + Math.log(1 - random.nextDouble()) / alpha;
	}

	/**
	 * The limit of the distribution when all alphas go to zero: one state takes all the probability,
	 * chosen in proportion to the alphas. If all alphas are zero, the states are equally likely.
	 */
	private double[] oneState(RandomGenerator random) {
		double[] ret = new double[alphas.length];
		double total = 0;
		for (double alpha : alphas) {
			total += alpha;
		}
		if (total == 0) {
			java.util.Arrays.fill(ret, 1d / ret.length);
			return ret;
		}
		double point = random.nextDouble() * total;
		int chosen = 0;
		while (chosen < alphas.length - 1 && point >= alphas[chosen]) {
			point -= alphas[chosen++];
		}
		ret[chosen] = 1;
		return ret;
	}

	/**
	 * @return the alpha parameters of the Dirichlet distribution
	 */
	public double[] getAlphas() {
		return alphas;
	}

	/**
	 * @param alphas : the alpha parameters of the Dirichlet distribution. None may be negative.
	 */
	public void setAlphas(double[] alphas) {
		for (double alpha : alphas) {
			if (!(alpha >= 0) || Double.isInfinite(alpha)) {
				throw new IllegalArgumentException("Not an alpha of a Dirichlet distribution: " + alpha);
			}
		}
		this.alphas = alphas;
	}

}
