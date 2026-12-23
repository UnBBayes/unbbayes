package unbbayes.learning.score;

import unbbayes.learning.PublicApi;

/**
 * The score of one family (a variable and its parents) computed from its count table (issue
 * #829). A network's score is the sum of its families' scores, so a structure search only rescores
 * the families a move changes. Scores are natural logarithms and larger is better, as in bnlearn
 * and pgmpy, so the numbers can be compared with theirs.
 * <p>
 * Implementations: {@link BicScore}, {@link AicScore}, {@link BDeuScore} and {@link K2Score};
 * {@link Scores#parse(String)} makes one from its name. A local score is stateless and can be
 * shared between threads.
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 */
@PublicApi
public interface LocalScore {

	/**
	 * Scores one family.
	 *
	 * @param counts the family's counts, {@code counts[j][k]} for parent configuration {@code j} and
	 *        child state {@code k}. Every row has the child's number of states; there is one row per
	 *        parent configuration (one row when there are no parents). Counts may be fractional
	 *        (weighted or expected counts).
	 * @return the family's score, a natural logarithm; larger is better.
	 */
	double score(double[][] counts);

	/**
	 * @return the score's name as {@link Scores#parse(String)} reads it, e.g. {@code "BIC"} or
	 *         {@code "BDEU:10"}.
	 */
	String getName();
}
