package unbbayes.learning.score;

/**
 * A family's maximum log-likelihood minus a penalty per free parameter (issue #829). The family has
 * {@code q * (r - 1)} free parameters for {@code q} parent configurations and {@code r} child
 * states, counted over every configuration, seen in the data or not, as bnlearn and pgmpy do.
 *
 * @see BicScore
 * @see AicScore
 */
public abstract class PenalizedLikelihoodScore implements LocalScore {

	/**
	 * @param counts the family's counts, as in {@link LocalScore#score(double[][])}.
	 * @return the maximum log-likelihood of the family's child given its parents:
	 *         {@code sum_jk N_ijk ln(N_ijk / N_ij)}.
	 */
	public static double logLikelihood(double[][] counts) {
		double total = 0;
		for (double[] row : counts) {
			double nij = 0;
			for (double nijk : row) {
				nij += nijk;
			}
			if (nij <= 0) {
				continue;
			}
			for (double nijk : row) {
				if (nijk > 0) {
					total += nijk * Math.log(nijk / nij);
				}
			}
		}
		return total;
	}

	/**
	 * @param counts the family's counts.
	 * @return the number of free parameters, {@code q * (r - 1)}.
	 */
	public static int freeParameters(double[][] counts) {
		return counts.length == 0 ? 0 : counts.length * (counts[0].length - 1);
	}

	/**
	 * @param counts the family's counts.
	 * @return the number of cases they hold.
	 */
	public static double sampleSize(double[][] counts) {
		double total = 0;
		for (double[] row : counts) {
			for (double nijk : row) {
				total += nijk;
			}
		}
		return total;
	}

	/**
	 * @param sampleSize the number of cases behind the counts.
	 * @return the penalty for each free parameter.
	 */
	protected abstract double penaltyPerParameter(double sampleSize);

	@Override
	public double score(double[][] counts) {
		return logLikelihood(counts) - penaltyPerParameter(sampleSize(counts)) * freeParameters(counts);
	}

	@Override
	public String toString() {
		return getName();
	}
}
