package unbbayes.learning.score;

/**
 * Scores networks over a {@link DiscreteData} set with a {@link LocalScore}, caching every family
 * (issue #829). This is the score the headless searches use:
 * <pre>
 * DecomposableScore bic = new DataScore(data, Scores.parse("BIC"));
 * double total = bic.score(parents);
 * </pre>
 */
public class DataScore extends CachedDecomposableScore {

	private final DiscreteData data;
	private final LocalScore localScore;

	/**
	 * @param data the cases.
	 * @param localScore how each family's counts are scored.
	 */
	public DataScore(DiscreteData data, LocalScore localScore) {
		if (data == null || localScore == null) {
			throw new IllegalArgumentException("data and score are required");
		}
		this.data = data;
		this.localScore = localScore;
	}

	/** @return the cases. */
	public DiscreteData getData() {
		return data;
	}

	/** @return how each family is scored. */
	public LocalScore getLocalScore() {
		return localScore;
	}

	@Override
	protected double computeFamilyScore(int child, int[] sortedParents) {
		return localScore.score(data.counts(child, sortedParents));
	}

	@Override
	public int getVariableCount() {
		return data.getVariableCount();
	}

	@Override
	public String getVariableName(int variable) {
		return data.getName(variable);
	}

	@Override
	public String getName() {
		return localScore.getName();
	}
}
