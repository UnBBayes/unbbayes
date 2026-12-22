package unbbayes.learning.search;

import java.util.Arrays;

import unbbayes.learning.LearningBudget;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.constraint.ConditionalIndependenceTest;
import unbbayes.learning.constraint.ContingencyTest;
import unbbayes.learning.constraint.IndependenceTestResult;
import unbbayes.learning.constraint.MaxMinParentsChildren;
import unbbayes.learning.score.BicScore;
import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DiscreteData;
import unbbayes.learning.score.LocalScore;

/**
 * Max-min hill climbing (MMHC; Tsamardinos, Brown and Aliferis, Machine Learning 65, 2006), the
 * hybrid structure learner of issue #832. It runs in two phases:
 * <ol>
 * <li><b>Skeleton.</b> {@link MaxMinParentsChildren} finds each variable's candidate parents and
 * children with G-squared conditional-independence tests ({@link ContingencyTest}), and keeps the
 * edges both ends agree on.</li>
 * <li><b>Search.</b> {@link HillClimbingSearch} or {@link TabuSearch} with a decomposable score
 * (BIC by default) may only add an arc between variables the skeleton joins, in either direction.
 * Required arcs of the {@link StructureConstraints} are kept even outside the skeleton, and
 * forbidden arcs and the order hold as in the searches.</li>
 * </ol>
 * The skeleton makes the search much smaller than a search over every arc, and usually more
 * accurate on small samples. The skeleton depends only on the data and the variable names; the
 * search, like {@link HillClimbingSearch}, breaks ties between moves by column, so with a
 * score that gives equivalent networks the same score, the column order can change which arcs it
 * orients first and the local optimum it reaches.
 * <p>
 * Rows with a missing value ({@code -1}) are left out once, before both phases: both are built
 * from one {@link DiscreteData} ({@link ContingencyTest#fromData}, #888), so the tests and the
 * score use the same rows.
 * <pre>
 * SearchResult result = new MaxMinHillClimbing(names, arities, rows, null)
 *         .setAlpha(0.05).setScore(Scores.parse("BDEU:10")).setTabu(true).learn();
 * int[][] parents = result.getParents();
 * </pre>
 */
public class MaxMinHillClimbing {

	private final String[] names;
	/** The one data table of both phases (#888): the tests and the score count the same rows. */
	private final DiscreteData data;

	private double alpha = MaxMinParentsChildren.DEFAULT_ALPHA;
	private int maxConditioningSize = -1;
	private LocalScore score = new BicScore();
	private LearningBudget budget = LearningBudget.unlimited();
	private boolean tabu;
	private int tabuSize = TabuSearch.DEFAULT_TABU_SIZE;
	private int maxNoImprovement = TabuSearch.DEFAULT_MAX_NO_IMPROVEMENT;
	private int restarts;
	private int perturbation = HillClimbingSearch.DEFAULT_PERTURBATION;
	private long seed;
	private int maxParents = -1;
	private StructureConstraints constraints;

	private boolean[][] skeleton;
	private long testCount;

	/**
	 * @param names the variables' names, one per column, unique.
	 * @param arities each variable's number of states.
	 * @param rows the cases; {@code rows[r][c]} is a state index, or -1 if missing.
	 * @param counts how many times each row repeats, or null for once each.
	 * @throws IllegalArgumentException if the sizes do not agree or a value is out of range.
	 */
	public MaxMinHillClimbing(String[] names, int[] arities, int[][] rows, int[] counts) {
		if (counts != null && counts.length != rows.length) {
			throw new IllegalArgumentException(rows.length + " rows but " + counts.length + " counts");
		}
		this.names = names.clone();
		this.data = DiscreteData.withCounts(this.names, arities.clone(), rows, counts);
	}

	/**
	 * @param alpha the significance level of the skeleton's tests, in (0, 1); 0.05 by default.
	 * @return this
	 */
	public MaxMinHillClimbing setAlpha(double alpha) {
		if (!(alpha > 0 && alpha < 1)) {
			throw new IllegalArgumentException("alpha must be in (0, 1): " + alpha);
		}
		this.alpha = alpha;
		return this;
	}

	/**
	 * @param size the largest conditioning set of the skeleton's tests; negative for no limit (the
	 *        default).
	 * @return this
	 */
	public MaxMinHillClimbing setMaxConditioningSize(int size) {
		this.maxConditioningSize = size;
		return this;
	}

	/**
	 * @param score the score of the search, e.g. {@code Scores.parse("BDEU:10")}; BIC by default.
	 * @return this
	 */
	public MaxMinHillClimbing setScore(LocalScore score) {
		if (score == null) {
			throw new IllegalArgumentException("a score is required");
		}
		this.score = score;
		return this;
	}

	/**
	 * @param tabu true for {@link TabuSearch}, false (the default) for {@link HillClimbingSearch}.
	 * @return this
	 */
	public MaxMinHillClimbing setTabu(boolean tabu) {
		this.tabu = tabu;
		return this;
	}

	/**
	 * @param size the tabu list's length, see {@link TabuSearch#setTabuSize(int)}.
	 * @param maxNoImprovement see {@link TabuSearch#setMaxNoImprovement(int)}.
	 * @return this
	 */
	public MaxMinHillClimbing setTabuOptions(int size, int maxNoImprovement) {
		this.tabuSize = size;
		this.maxNoImprovement = maxNoImprovement;
		return this;
	}

	/**
	 * @param restarts random restarts of hill climbing, see {@link HillClimbingSearch#setRestarts(int)}.
	 * @param perturbation random moves per restart.
	 * @param seed the random seed.
	 * @return this
	 */
	public MaxMinHillClimbing setRestarts(int restarts, int perturbation, long seed) {
		this.restarts = restarts;
		this.perturbation = perturbation;
		this.seed = seed;
		return this;
	}

	/**
	 * @param limit the most parents a variable may get (not counting required ones); negative for
	 *        none (the default).
	 * @return this
	 */
	public MaxMinHillClimbing setMaxParents(int limit) {
		this.maxParents = limit;
		return this;
	}

	/**
	 * @param constraints required and forbidden arcs and an order, by variable name; null for none.
	 * @return this
	 */
	public MaxMinHillClimbing setConstraints(StructureConstraints constraints) {
		this.constraints = constraints;
		return this;
	}

	/**
	 * Sets one time limit and cancel switch for both phases (#1090). The skeleton checks it before
	 * every test and the search before every candidate move. If the time runs out during the
	 * skeleton, no arc may be added and the result is the start (the required arcs); during the
	 * search, the best structure so far. Either way {@link SearchResult#isStoppedEarly()} is true. A
	 * cancel throws {@link LearningCancelledException}.
	 *
	 * @param budget the budget; null for unlimited. Make a fresh one per run.
	 * @return this
	 */
	public MaxMinHillClimbing setBudget(LearningBudget budget) {
		this.budget = budget == null ? LearningBudget.unlimited() : budget;
		return this;
	}

	/**
	 * Runs both phases.
	 *
	 * @return the search's result; {@link #getSkeleton()} holds the skeleton it was limited to.
	 * @throws IllegalArgumentException if the constraints are invalid.
	 */
	public SearchResult learn() {
		ContingencyTest contingency = ContingencyTest.fromData(data, ContingencyTest.Statistic.G_SQUARED);
		BudgetedTest test = new BudgetedTest(contingency, budget);
		MaxMinParentsChildren mmpc = new MaxMinParentsChildren(test, Arrays.asList(names)).setAlpha(alpha)
				.setMaxConditioningSize(maxConditioningSize);
		try {
			skeleton = mmpc.skeleton();
		} catch (BudgetedTest.OutOfTime expired) {
			// no finished skeleton: allow no arc, so the search (whose budget has run out too) keeps the start
			skeleton = new boolean[names.length][names.length];
		}
		testCount = test.getTestCount();
		DataScore dataScore = new DataScore(data, score);
		LocalSearch<?> search;
		if (tabu) {
			search = new TabuSearch(dataScore).setTabuSize(tabuSize).setMaxNoImprovement(maxNoImprovement);
		} else {
			search = new HillClimbingSearch(dataScore).setRestarts(restarts).setPerturbation(perturbation)
					.setSeed(seed);
		}
		if (maxParents >= 0) {
			search.setMaxParents(maxParents);
		}
		return search.setCandidateParents(skeleton).setConstraints(constraints).setBudget(budget).search();
	}

	/** @return the skeleton of the last {@link #learn()}: {@code [x][y]} whether x - y; null before. */
	public boolean[][] getSkeleton() {
		return skeleton;
	}

	/** @return the number of skeleton edges of the last {@link #learn()}. */
	public int getSkeletonEdgeCount() {
		int edges = 0;
		for (int x = 0; skeleton != null && x < skeleton.length; x++) {
			for (int y = x + 1; y < skeleton.length; y++) {
				if (skeleton[x][y]) {
					edges++;
				}
			}
		}
		return edges;
	}

	/** @return how many independence tests the last {@link #learn()} ran. */
	public long getTestCount() {
		return testCount;
	}

	/** @return how many rows were left out because they had a missing value. */
	public int getDroppedRowCount() {
		return data.getDroppedRowCount();
	}

	/** The skeleton's test, checking the budget before each test (#1090). */
	private static final class BudgetedTest implements ConditionalIndependenceTest {
		private final ConditionalIndependenceTest test;
		private final LearningBudget budget;

		BudgetedTest(ConditionalIndependenceTest test, LearningBudget budget) {
			this.test = test;
			this.budget = budget;
		}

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

		/** Unwinds the skeleton when the time runs out; caught in {@link MaxMinHillClimbing#learn()}. */
		static final class OutOfTime extends RuntimeException {
			private static final long serialVersionUID = 1L;

			OutOfTime() {
				super(null, null, false, false); // control flow only: no stack trace
			}
		}
	}
}
