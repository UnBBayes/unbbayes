package unbbayes.learning.score;

/**
 * The Bayesian Dirichlet family of scores (Cooper and Herskovits 1992; Heckerman, Geiger and
 * Chickering 1995): the log marginal likelihood of a family's data under a Dirichlet prior with
 * pseudo-counts {@code alpha_ijk},
 * <pre>
 * sum_j [ lnGamma(alpha_ij) - lnGamma(alpha_ij + N_ij) + sum_k (lnGamma(alpha_ijk + N_ijk) - lnGamma(alpha_ijk)) ]
 * </pre>
 * with {@code alpha_ij = sum_k alpha_ijk}. Subclasses choose the pseudo-count (issue #829).
 *
 * @see BDeuScore
 * @see K2Score
 */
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
	 * Natural logarithm of the gamma function, for x &gt; 0 (Lanczos approximation, g = 7, n = 9;
	 * relative error below 1e-13).
	 *
	 * @param x the argument.
	 * @return {@code ln(Gamma(x))}.
	 */
	public static double lnGamma(double x) {
		if (x < 0.5) {
			// reflection formula
			return Math.log(Math.PI / Math.abs(Math.sin(Math.PI * x))) - lnGamma(1 - x);
		}
		x -= 1;
		double a = LANCZOS[0];
		double t = x + 7.5;
		for (int i = 1; i < LANCZOS.length; i++) {
			a += LANCZOS[i] / (x + i);
		}
		return 0.5 * Math.log(2 * Math.PI) + (x + 0.5) * Math.log(t) - t + Math.log(a);
	}

	private static final double[] LANCZOS = { 0.99999999999980993, 676.5203681218851, -1259.1392167224028,
			771.32342877765313, -176.61502916214059, 12.507343278686905, -0.13857109526572012,
			9.9843695780195716e-6, 1.5056327351493116e-7 };
}
