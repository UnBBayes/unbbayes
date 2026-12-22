package unbbayes.learning.score;

import unbbayes.learning.PublicApi;
import org.apache.commons.math3.special.Gamma;

/**
 * The Bayesian Dirichlet family of scores (Cooper and Herskovits 1992; Heckerman, Geiger and
 * Chickering 1995): the log marginal likelihood of a family's data under a Dirichlet prior with
 * pseudo-counts {@code alpha_ijk},
 * <pre>
 * sum_j [ lnGamma(alpha_ij) - lnGamma(alpha_ij + N_ij) + sum_k (lnGamma(alpha_ijk + N_ijk) - lnGamma(alpha_ijk)) ]
 * </pre>
 * with {@code alpha_ij = sum_k alpha_ijk}. Subclasses choose the pseudo-count (issue #829).
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 *
 * @see BDeuScore
 * @see K2Score
 */
@PublicApi
public abstract class BayesianDirichletScore implements LocalScore {

	/**
	 * @param parentConfigurations {@code q}, the number of rows of the count table.
	 * @param childStates {@code r}, the number of columns.
	 * @return the pseudo-count of each cell.
	 */
	protected abstract double pseudoCount(int parentConfigurations, int childStates);

	@Override
	public double score(double[][] counts) {
		int q = counts.length;
		if (q == 0) {
			return 0;
		}
		int r = counts[0].length;
		double alphaIjk = pseudoCount(q, r);
		double alphaIj = alphaIjk * r;
		double lnGammaAlphaIjk = lnGamma(alphaIjk);
		double lnGammaAlphaIj = lnGamma(alphaIj);
		double score = 0;
		for (double[] row : counts) {
			double nij = 0;
			for (double nijk : row) {
				if (nijk > 0) {
					nij += nijk;
					score += lnGamma(alphaIjk + nijk) - lnGammaAlphaIjk;
				}
			}
			if (nij > 0) {
				score += lnGammaAlphaIj - lnGamma(alphaIj + nij);
			}
		}
		return score;
	}

	@Override
	public String toString() {
		return getName();
	}

	/**
	 * Natural logarithm of the gamma function, for x &gt; 0, from Apache Commons Math
	 * ({@link Gamma#logGamma(double)}). The one helper every learning score uses.
	 *
	 * @param x the argument, positive.
	 * @return {@code ln(Gamma(x))}.
	 */
	public static double lnGamma(double x) {
		return Gamma.logGamma(x);
	}
}
