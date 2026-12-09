package unbbayes.learning.score;

/**
 * Akaike information criterion (Akaike 1974) as a score to maximize: log-likelihood minus one per
 * free parameter (issue #829), as bnlearn's {@code aic} and pgmpy's {@code AICScore}. Its penalty
 * does not grow with the data, so it keeps more arcs than {@link BicScore}.
 */
public class AicScore extends PenalizedLikelihoodScore {

	/** The name {@link Scores#parse(String)} reads. */
	public static final String NAME = "AIC";

	@Override
	protected double penaltyPerParameter(double sampleSize) {
		return 1;
	}

	@Override
	public String getName() {
		return NAME;
	}
}
