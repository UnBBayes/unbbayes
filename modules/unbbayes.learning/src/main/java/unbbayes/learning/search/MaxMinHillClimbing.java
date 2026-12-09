package unbbayes.learning.search;

import java.util.Arrays;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.constraint.ContingencyTest;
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
 * Rows with a missing value ({@code -1}) are left out once, before both phases, so the tests and
 * the score use the same rows (as {@link DiscreteData} does).
 * <pre>
 * SearchResult result = new MaxMinHillClimbing(names, arities, rows, null)
 *         .setAlpha(0.05).setScore(Scores.parse("BDEU:10")).setTabu(true).learn();
 * int[][] parents = result.getParents();
 * </pre>
 */
public class MaxMinHillClimbing {

	private final String[] names;
	private final int[] arities;
	private final int[][] rows;
	private final int[] counts;
	private final int dropped;

	private double alpha = MaxMinParentsChildren.DEFAULT_ALPHA;
	private int maxConditioningSize = -1;
	private LocalScore score = new BicScore();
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
		int kept = 0;
		boolean[] complete = new boolean[rows.length];
		for (int r = 0; r < rows.length; r++) {
			complete[r] = true;
			for (int c = 0; c < names.length && c < rows[r].length; c++) {
				if (rows[r][c] == DiscreteData.MISSING) {
					complete[r] = false;
				}
			}
			if (complete[r]) {
				kept++;
			}
		}
		int[][] keptRows = new int[kept][];
		int[] keptCounts = counts == null ? null : new int[kept];
		int k = 0;
		for (int r = 0; r < rows.length; r++) {
			if (complete[r]) {
				if (keptCounts != null) {
					keptCounts[k] = counts[r];
				}
				keptRows[k++] = rows[r];
			}
		}
		this.names = names.clone();
		this.arities = arities.clone();
		this.rows = keptRows;
		this.counts = keptCounts;
		this.dropped = rows.length - kept;
		DiscreteData.withCounts(this.names, this.arities, this.rows, this.counts); // checks the values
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
	 * Runs both phases.
	 *
	 * @return the search's result; {@link #getSkeleton()} holds the skeleton it was limited to.
	 * @throws IllegalArgumentException if the constraints are invalid.
	 */
	public SearchResult learn() {
		ContingencyTest test = new ContingencyTest(rows, arities, counts, ContingencyTest.Statistic.G_SQUARED);
		MaxMinParentsChildren mmpc = new MaxMinParentsChildren(test, Arrays.asList(names)).setAlpha(alpha)
				.setMaxConditioningSize(maxConditioningSize);
		skeleton = mmpc.skeleton();
		testCount = mmpc.getTestCount();
		DataScore dataScore = new DataScore(DiscreteData.withCounts(names, arities, rows, counts), score);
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
		return search.setCandidateParents(skeleton).setConstraints(constraints).search();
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
		return dropped;
	}
}
