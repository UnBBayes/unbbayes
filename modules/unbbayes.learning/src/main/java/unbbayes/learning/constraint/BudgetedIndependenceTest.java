package unbbayes.learning.constraint;

import unbbayes.learning.LearningBudget;
import unbbayes.learning.LearningCancelledException;

/**
 * A conditional-independence test that checks a {@link LearningBudget} before every test (#1090),
 * for learners whose unit of work is one test: MMHC's skeleton and PC-stable.
 * <p>
 * When the deadline has passed it throws {@link OutOfTime}, which the learner catches to stop with
 * what it has; a cancel throws {@link LearningCancelledException}. Otherwise it hands the call to the
 * wrapped test.
 */
public final class BudgetedIndependenceTest implements ConditionalIndependenceTest {

	private final ConditionalIndependenceTest test;
	private final LearningBudget budget;

	/**
	 * @param test the test to run.
	 * @param budget the budget to check before each test; null for unlimited.
	 */
	public BudgetedIndependenceTest(ConditionalIndependenceTest test, LearningBudget budget) {
		if (test == null) {
			throw new IllegalArgumentException("a test is required");
		}
		this.test = test;
		this.budget = budget == null ? LearningBudget.unlimited() : budget;
	}

	/**
	 * @throws OutOfTime if the budget's deadline has passed.
	 * @throws LearningCancelledException if the run was cancelled.
	 */
	@Override
	public IndependenceTestResult test(int x, int y, int[] z) {
		if (budget.shouldStop()) {
			throw new OutOfTime();
		}
		return test.test(x, y, z);
	}

	@Override
	public int getVariableCount() {
		return test.getVariableCount();
	}

	@Override
	public long getTestCount() {
		return test.getTestCount();
	}

	/** Thrown when the deadline passes; the learner catches it and stops with what it has. */
	public static final class OutOfTime extends RuntimeException {
		private static final long serialVersionUID = 1L;

		/** Creates it with no stack trace: it is control flow, not an error. */
		public OutOfTime() {
			super("the time budget ran out", null, false, false);
		}
	}
}
