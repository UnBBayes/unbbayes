package unbbayes.learning.api;

import unbbayes.learning.AlgorithmController.METRICS;

/**
 * What a search compares networks by.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public enum LearningScore {
	/** Bayesian information criterion, the recommended one. */
	BIC(METRICS.BIC, true),
	/** Akaike information criterion; it keeps more arcs than BIC. */
	AIC(METRICS.AIC, true),
	/** Bayesian Dirichlet, equivalent and uniform; see {@link LearningSetting#EQUIVALENT_ROWS}. */
	BDEU(METRICS.BDEU, true),
	/** Minimum description length. */
	MDL(METRICS.MDL, true),
	/** Cooper and Herskovits' score, in natural logarithms. */
	K2(METRICS.K2, false),
	/** Cooper and Herskovits' score, in logarithms of base 10. */
	GH(METRICS.GH, false),
	/** {@link #GH}, with Stirling's approximation for counts above 100. */
	GHS(METRICS.GHS, false);

	private final METRICS metric;
	private final boolean equalForBothDirections;

	LearningScore(METRICS metric, boolean equalForBothDirections) {
		this.metric = metric;
		this.equalForBothDirections = equalForBothDirections;
	}

	/**
	 * @return whether two networks that the data can't tell apart have the same score. If not, the score chooses
	 *         directions that the data say nothing about, so no arc is called open
	 */
	public boolean ratesBothDirectionsEqually() {
		return equalForBothDirections;
	}

	String metric() {
		return metric.name();
	}
}
