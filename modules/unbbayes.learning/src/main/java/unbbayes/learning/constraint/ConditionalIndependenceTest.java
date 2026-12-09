package unbbayes.learning.constraint;

/**
 * A test of whether two variables are independent given a set of others, used by constraint-based
 * structure learners such as {@link PCStable} and {@link MaxMinParentsChildren} (MMHC).
 * <p>
 * Variables are identified by their column index, from 0 to {@link #getVariableCount()} - 1.
 * Implementations must be deterministic: the same call gives the same result, so that the
 * learners built on them are reproducible.
 */
public interface ConditionalIndependenceTest {

	/**
	 * Tests whether {@code x} and {@code y} are independent given {@code z}.
	 *
	 * @param x a variable index
	 * @param y another variable index
	 * @param z the conditioning set (may be empty, never null); must not contain x or y
	 * @return the statistic, its degrees of freedom and the p-value
	 */
	IndependenceTestResult test(int x, int y, int[] z);

	/** @return the number of variables (columns) the test knows */
	int getVariableCount();

	/** @return how many times {@link #test(int, int, int[])} has run, for reports and benchmarks */
	long getTestCount();
}
