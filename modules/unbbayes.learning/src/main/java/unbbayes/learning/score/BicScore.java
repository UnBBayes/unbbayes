package unbbayes.learning.score;

/**
 * Bayesian information criterion (Schwarz 1978): log-likelihood minus {@code (ln N) / 2} per free
 * parameter, where {@code N} is the number of cases behind the family's counts (issue #829). It is
 * score-equivalent and consistent. With complete data it equals the old MDL metric of
 * {@link unbbayes.learning.ScoringToolkit} times {@code ln 10}, since MDL is BIC in base-10
 * logarithms.
 */
public class BicScore extends PenalizedLikelihoodScore {

	/** The name {@link Scores#parse(String)} reads. */
	public static final String NAME = "BIC";

	@Override
	protected double penaltyPerParameter(double sampleSize) {
		return sampleSize > 1 ? 0.5 * Math.log(sampleSize) : 0;
	}

	@Override
	public String getName() {
		return NAME;
	}
}
