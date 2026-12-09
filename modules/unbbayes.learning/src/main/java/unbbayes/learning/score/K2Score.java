package unbbayes.learning.score;

/**
 * The K2 score (Cooper and Herskovits 1992): Bayesian Dirichlet with a pseudo-count of one in every
 * cell (issue #829),
 * <pre>
 * sum_j [ ln((r - 1)! / (N_ij + r - 1)!) + sum_k ln(N_ijk!) ]
 * </pre>
 * It is not score-equivalent. It equals the GH metric of {@link unbbayes.learning.ScoringToolkit}
 * times {@code ln 10}. The K2 <em>algorithm</em> ({@link unbbayes.learning.K2}) can use any score.
 */
public class K2Score extends BayesianDirichletScore {

	/** The name {@link Scores#parse(String)} reads. */
	public static final String NAME = "K2";

	@Override
	protected double pseudoCount(int parentConfigurations, int childStates) {
		return 1;
	}

	@Override
	public String getName() {
		return NAME;
	}
}
