package unbbayes.learning.score;

import unbbayes.learning.PublicApi;

/**
 * A network score that is the sum of its families' scores, over a fixed list of variables known by
 * index (issue #829). Structure searches ({@link unbbayes.learning.search.HillClimbingSearch},
 * {@link unbbayes.learning.search.TabuSearch}, and later GES and MMHC) work through this interface
 * only, so they do not care where the counts come from.
 * <p>
 * Implementations normally extend {@link CachedDecomposableScore}, which keeps every family score it
 * computes. {@link DataScore} scores a {@link DiscreteData} set with a {@link LocalScore}.
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 */
@PublicApi
public interface DecomposableScore {

	/** @return the number of variables; they are numbered from 0. */
	int getVariableCount();

	/**
	 * @param variable a variable's index.
	 * @return its name.
	 */
	String getVariableName(int variable);

	/**
	 * Scores one family.
	 *
	 * @param child the child's index.
	 * @param parents the parents' indexes, in any order and without repeats; may be empty.
	 * @return the family's score; larger is better.
	 */
	double familyScore(int child, int[] parents);

	/**
	 * @return a name for reports, e.g. {@code "BIC"}.
	 */
	String getName();

	/**
	 * Scores a whole network.
	 *
	 * @param parents {@code parents[i]} holds the parents of variable {@code i}.
	 * @return the sum of the family scores.
	 */
	default double score(int[][] parents) {
		double total = 0;
		for (int i = 0; i < parents.length; i++) {
			total += familyScore(i, parents[i]);
		}
		return total;
	}
}
