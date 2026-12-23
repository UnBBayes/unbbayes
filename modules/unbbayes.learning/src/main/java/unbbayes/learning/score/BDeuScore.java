package unbbayes.learning.score;

import unbbayes.learning.PublicApi;

/**
 * Bayesian Dirichlet equivalent uniform (Heckerman, Geiger and Chickering 1995): a uniform prior
 * whose total weight, the equivalent sample size, is spread evenly over the {@code q * r} cells of
 * a family's table (issue #829). Score-equivalent: Markov-equivalent networks score the same. It
 * equals the BDEU metric of {@link unbbayes.learning.ScoringToolkit} (#377) times {@code ln 10}.
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 */
@PublicApi
public class BDeuScore extends BayesianDirichletScore {

	/** The name {@link Scores#parse(String)} reads; {@code "BDEU:10"} sets the equivalent sample size. */
	public static final String NAME = "BDEU";

	/** The equivalent sample size when none is given, as bnlearn's {@code iss}. */
	public static final double DEFAULT_EQUIVALENT_SAMPLE_SIZE = 1.0;

	private final double equivalentSampleSize;

	/** BDeu with an equivalent sample size of {@value #DEFAULT_EQUIVALENT_SAMPLE_SIZE}. */
	public BDeuScore() {
		this(DEFAULT_EQUIVALENT_SAMPLE_SIZE);
	}

	/**
	 * @param equivalentSampleSize the prior's total weight, in cases; must be positive.
	 * @throws IllegalArgumentException if it is not positive.
	 */
	public BDeuScore(double equivalentSampleSize) {
		if (!(equivalentSampleSize > 0) || Double.isInfinite(equivalentSampleSize)) {
			throw new IllegalArgumentException("the equivalent sample size must be positive: " + equivalentSampleSize);
		}
		this.equivalentSampleSize = equivalentSampleSize;
	}

	/** @return the prior's total weight, in cases. */
	public double getEquivalentSampleSize() {
		return equivalentSampleSize;
	}

	@Override
	protected double pseudoCount(int parentConfigurations, int childStates) {
		return equivalentSampleSize / ((double) parentConfigurations * childStates);
	}

	@Override
	public String getName() {
		return NAME + Scores.PARAMETER_SEPARATOR + equivalentSampleSize;
	}
}
