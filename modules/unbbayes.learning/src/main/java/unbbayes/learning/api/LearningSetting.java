package unbbayes.learning.api;

/**
 * A setting of a {@link LearningRequest}. {@link LearningMethod#getSettings()} says which ones a method uses.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public enum LearningSetting {
	/** What the search compares networks by; {@link LearningScore#BIC} by default. */
	SCORE,
	/** How many rows the prior of {@link LearningScore#BDEU} is worth; 1 by default. */
	EQUIVALENT_ROWS,
	/** The most parents that the search gives to a variable; 10 by default. Required arcs don't count. */
	MOST_PARENTS,
	/** The order of the variables: only an earlier one can be a parent. The file's order by default. */
	ORDER,
	/** What one more parent must add to the score, in the score's own units; 1 by default. */
	LEAST_GAIN,
	/** The significance level of the independence tests; 0.05 by default. */
	SIGNIFICANCE,
	/** Whether a test without enough rows counts as no dependence; true by default. False can be slow. */
	LIMIT_SPARSE_TESTS,
	/** The most other variables that one independence test looks at; no limit by default. */
	MOST_CONDITIONS,
	/** The most steps of the search; no limit by default for GES. */
	MOST_STEPS,
	/** Whether GES also turns arcs, after adding and removing them; true by default. */
	TURNING,
	/** How many of the last networks a tabu search doesn't go back to; 10 by default. */
	TABU_LENGTH,
	/** After how many steps without a better network a tabu search stops; 10 by default. */
	STEPS_WITHOUT_GAIN,
	/** How often hill climbing starts again from a changed network; 0 by default. */
	RESTARTS,
	/** How many arcs each new start changes; 1 by default. Used only with {@link #RESTARTS}. */
	CHANGES_AT_RESTART,
	/** How many resamples of the rows to learn from; 200 by default, 50 for the averaged methods. */
	RESAMPLES,
	/** The share of the resamples that must have an arc for an averaged method to keep it; 0.5 by default. */
	SHARE_TO_KEEP,
	/** The seed of the random numbers; 1 by default. */
	SEED
}
