package unbbayes.learning.api;

import static unbbayes.learning.api.LearningSetting.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import unbbayes.learning.AlgorithmController;
import unbbayes.learning.AlgorithmController.PARADIGMS;
import unbbayes.learning.AlgorithmController.SCORING_ALGORITHMS;

/**
 * How the arcs are found.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public enum LearningMethod {
	/** Greedy equivalence search, the recommended method. */
	GES(SCORING_ALGORITHMS.GES, true, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, MOST_STEPS, TURNING, RESAMPLES, SEED),
	/** Tabu search: like hill climbing, but it can go through a worse network to a better one. */
	TABU(SCORING_ALGORITHMS.Tabu, true, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, MOST_STEPS, TABU_LENGTH, STEPS_WITHOUT_GAIN,
			RESAMPLES, SEED),
	/** Hill climbing: adds, removes and turns one arc at a time while the score gets better. */
	HILL_CLIMBING(SCORING_ALGORITHMS.HillClimbing, true, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, MOST_STEPS, RESTARTS,
			CHANGES_AT_RESTART, RESAMPLES, SEED),
	/** {@link #TABU} on each resample of the rows; keeps the arcs that keep coming back. It can't obey facts yet (#3131). */
	AVERAGED_TABU(SCORING_ALGORITHMS.Tabu, false, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, MOST_STEPS, TABU_LENGTH,
			STEPS_WITHOUT_GAIN, RESAMPLES, SHARE_TO_KEEP, SEED),
	/** {@link #HILL_CLIMBING} on each resample of the rows, as {@link #AVERAGED_TABU}. It can't obey facts yet (#3131). */
	AVERAGED_HILL_CLIMBING(SCORING_ALGORITHMS.HillClimbing, false, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, MOST_STEPS,
			RESTARTS, CHANGES_AT_RESTART, RESAMPLES, SHARE_TO_KEEP, SEED),
	/** K2, for when the order of the variables is known. */
	K2(SCORING_ALGORITHMS.K2, true, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, ORDER, LEAST_GAIN, RESAMPLES, SEED),
	/** PC-stable: tests for independence instead of a score. */
	PC_STABLE(null, false, SIGNIFICANCE, LIMIT_SPARSE_TESTS, RESAMPLES, SEED),
	/** Max-min hill climbing: tests first say which arcs are possible, then hill climbing chooses. */
	MMHC(SCORING_ALGORITHMS.MMHC, true, SCORE, EQUIVALENT_ROWS, MOST_PARENTS, MOST_STEPS, SIGNIFICANCE, MOST_CONDITIONS,
			RESTARTS, CHANGES_AT_RESTART, RESAMPLES, SEED),
	/** B: adds the best arc while the score gets better. */
	B(SCORING_ALGORITHMS.B, false, SCORE, EQUIVALENT_ROWS, RESAMPLES, SEED);

	private final SCORING_ALGORITHMS algorithm;
	private final boolean obeysKnowledge;
	private final Set<LearningSetting> settings;

	LearningMethod(SCORING_ALGORITHMS algorithm, boolean obeysKnowledge, LearningSetting... settings) {
		this.algorithm = algorithm;
		this.obeysKnowledge = obeysKnowledge;
		this.settings = Collections.unmodifiableSet(EnumSet.copyOf(Arrays.asList(settings)));
	}

	/** @return the settings this method uses; a request reports the others, see {@link LearningRequest#check()} */
	public Set<LearningSetting> getSettings() {
		return settings;
	}

	/** @return whether the method can obey required and forbidden arcs and an order of the variables */
	public boolean obeysKnowledge() {
		return obeysKnowledge;
	}

	/** @return whether the method can learn from rows with a missing value */
	public boolean learnsWithGaps() {
		return !isAveraged();
	}

	/** @return whether the arcs come from the resamples, and not from one search on all the rows */
	public boolean isAveraged() {
		return this == AVERAGED_TABU || this == AVERAGED_HILL_CLIMBING;
	}

	String paradigm() {
		return algorithm == null ? PARADIGMS.IC.name() : PARADIGMS.Scoring.name();
	}

	String algorithm() {
		return algorithm == null ? AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE : algorithm.name();
	}
}
