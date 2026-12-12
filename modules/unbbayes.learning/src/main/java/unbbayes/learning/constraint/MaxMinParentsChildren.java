package unbbayes.learning.constraint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Max-min parents and children (MMPC; Tsamardinos, Brown and Aliferis, "The max-min hill-climbing
 * Bayesian network structure learning algorithm", Machine Learning 65, 2006), the skeleton phase of
 * MMHC (issue #832), with a pluggable {@link ConditionalIndependenceTest}.
 * <p>
 * For a target T, MMPC grows a set CPC of candidate parents and children:
 * <ol>
 * <li><b>Forward.</b> Each other variable X has an association with T: the weakest dependence
 * found over the tests of X and T given a subset of CPC (the largest p-value). A variable found
 * independent of T given some subset is dropped for good. The variable whose weakest association
 * is strongest (smallest p-value; ties go to the larger statistic, then to the name) joins CPC.
 * This repeats until no variable is left. When a variable joins, only the subsets that contain it
 * are new, so only those are tested.</li>
 * <li><b>Backward.</b> A member X of CPC is removed if it tests independent of T given a subset of
 * the rest of CPC. This removes the false positives the forward phase let in early.</li>
 * </ol>
 * The skeleton keeps the edge X - T only if X is in MMPC(T) and T is in MMPC(X) (the symmetry
 * correction of the paper).
 * <p>
 * A test with no evidence ({@link IndependenceTestResult#isTestable()} false) neither drops a
 * variable nor weakens its association. Variables are visited in name order, so the result depends
 * only on the data and the names, not on the column order.
 * <pre>
 * ContingencyTest test = new ContingencyTest(rows, arities, null, ContingencyTest.Statistic.G_SQUARED);
 * boolean[][] skeleton = new MaxMinParentsChildren(test, names).setAlpha(0.05).skeleton();
 * </pre>
 */
public class MaxMinParentsChildren {

	/** The default significance level, as bnlearn's {@code mmpc}. */
	public static final double DEFAULT_ALPHA = 0.05;

	private final ConditionalIndependenceTest test;
	private final List<String> names;
	private final Integer[] byName;
	private double alpha = DEFAULT_ALPHA;
	private int maxConditioningSize = -1;

	/**
	 * @param test the independence test; its variable i is {@code names.get(i)}
	 * @param names the variable names, unique, one per test variable
	 */
	public MaxMinParentsChildren(ConditionalIndependenceTest test, List<String> names) {
		if (test.getVariableCount() != names.size()) {
			throw new IllegalArgumentException("the test has " + test.getVariableCount()
					+ " variables but " + names.size() + " names were given");
		}
		this.test = test;
		this.names = new ArrayList<String>(names);
		this.byName = new Pdag(names).sortedByName(); // also checks that the names are unique
	}

	/**
	 * @param alpha the significance level, in (0, 1): independence is accepted when the p-value is
	 *        above it. Smaller values keep more variables out of the skeleton.
	 * @return this
	 */
	public MaxMinParentsChildren setAlpha(double alpha) {
		if (!(alpha > 0 && alpha < 1)) {
			throw new IllegalArgumentException("alpha must be in (0, 1): " + alpha);
		}
		this.alpha = alpha;
		return this;
	}

	/** @return the significance level */
	public double getAlpha() {
		return alpha;
	}

	/**
	 * @param size the largest conditioning set to test, or a negative value for no limit (the
	 *        default). A limit makes learning faster, at the cost of extra edges where larger sets
	 *        were needed.
	 * @return this
	 */
	public MaxMinParentsChildren setMaxConditioningSize(int size) {
		this.maxConditioningSize = size;
		return this;
	}

	/** @return the largest conditioning set tested, negative for no limit */
	public int getMaxConditioningSize() {
		return maxConditioningSize;
	}

	/** @return how many tests the test object has run so far */
	public long getTestCount() {
		return test.getTestCount();
	}

	/**
	 * Runs MMPC for one target, without the symmetry correction.
	 *
	 * @param target a variable index
	 * @return its candidate parents and children, in name order
	 */
	public int[] parentsAndChildren(int target) {
		int n = names.size();
		if (target < 0 || target >= n) {
			throw new IllegalArgumentException("no variable " + target);
		}
		List<Integer> cpc = new ArrayList<Integer>();
		boolean[] dropped = new boolean[n];
		boolean[] inCpc = new boolean[n];
		IndependenceTestResult[] weakest = new IndependenceTestResult[n];
		dropped[target] = true;
		// forward: the empty set first, then the subsets that contain each new member
		for (int x : byName) {
			if (!dropped[x]) {
				note(x, test.test(x, target, new int[0]), weakest, dropped);
			}
		}
		while (true) {
			int chosen = -1;
			for (int x : byName) {
				if (!dropped[x] && !inCpc[x] && (chosen < 0 || stronger(weakest[x], weakest[chosen]))) {
					chosen = x;
				}
			}
			if (chosen < 0) {
				break;
			}
			List<Integer> before = new ArrayList<Integer>(cpc);
			cpc.add(chosen);
			inCpc[chosen] = true;
			for (int x : byName) {
				if (dropped[x] || inCpc[x]) {
					continue;
				}
				// z = subset + chosen, so the subset has at most limit - 1 members
				for (int[] subset : subsets(before, limit(cpc.size()) - 1)) {
					int[] z = Arrays.copyOf(subset, subset.length + 1);
					z[subset.length] = chosen;
					if (note(x, test.test(x, target, z), weakest, dropped)) {
						break;
					}
				}
			}
		}
		// backward: drop members that a subset of the others separates from the target
		for (int x : new ArrayList<Integer>(sortByName(cpc))) {
			List<Integer> others = new ArrayList<Integer>(cpc);
			others.remove(Integer.valueOf(x));
			for (int[] subset : subsets(others, limit(others.size()))) {
				if (test.test(x, target, subset).isIndependent(alpha)) {
					cpc.remove(Integer.valueOf(x));
					break;
				}
			}
		}
		List<Integer> result = sortByName(cpc);
		int[] ret = new int[result.size()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = result.get(i);
		}
		return ret;
	}

	/**
	 * Runs MMPC for every variable and keeps the edges both ends agree on.
	 *
	 * @return {@code skeleton[x][y]}: whether x - y is an edge; symmetric
	 */
	public boolean[][] skeleton() {
		int n = names.size();
		boolean[][] found = new boolean[n][n];
		for (int t = 0; t < n; t++) {
			for (int x : parentsAndChildren(t)) {
				found[t][x] = true;
			}
		}
		boolean[][] skeleton = new boolean[n][n];
		for (int x = 0; x < n; x++) {
			for (int y = 0; y < n; y++) {
				skeleton[x][y] = found[x][y] && found[y][x];
			}
		}
		return skeleton;
	}

	/**
	 * Records a test of x: drops x if it found independence, else keeps the weakest association.
	 *
	 * @return whether x was dropped
	 */
	private boolean note(int x, IndependenceTestResult result, IndependenceTestResult[] weakest, boolean[] dropped) {
		if (result.isIndependent(alpha)) {
			dropped[x] = true;
			return true;
		}
		if (result.isTestable() && (weakest[x] == null || stronger(weakest[x], result))) {
			weakest[x] = result;
		}
		return false;
	}

	/** @return whether association a is stronger than b: smaller p-value, then larger statistic */
	private static boolean stronger(IndependenceTestResult a, IndependenceTestResult b) {
		if (b == null) {
			return a != null;
		}
		if (a == null) {
			return false;
		}
		if (a.getPValue() != b.getPValue()) {
			return a.getPValue() < b.getPValue();
		}
		return a.getStatistic() > b.getStatistic();
	}

	/** @return the largest subset size to test out of {@code available} variables */
	private int limit(int available) {
		return maxConditioningSize < 0 ? available : Math.min(available, maxConditioningSize);
	}

	private List<Integer> sortByName(List<Integer> indices) {
		List<Integer> sorted = new ArrayList<Integer>();
		for (int x : byName) {
			if (indices.contains(x)) {
				sorted.add(x);
			}
		}
		return sorted;
	}

	/**
	 * @param from the variables to choose from
	 * @param maxSize the largest subset; negative for none
	 * @return every subset of {@code from} with at most {@code maxSize} members, smallest first
	 */
	static List<int[]> subsets(List<Integer> from, int maxSize) {
		List<int[]> ret = new ArrayList<int[]>();
		for (int size = 0; size <= Math.min(maxSize, from.size()); size++) {
			addCombinations(from, size, 0, new int[size], 0, ret);
		}
		return ret;
	}

	private static void addCombinations(List<Integer> from, int size, int start, int[] current, int filled,
			List<int[]> out) {
		if (filled == size) {
			out.add(current.clone());
			return;
		}
		for (int i = start; i <= from.size() - (size - filled); i++) {
			current[filled] = from.get(i);
			addCombinations(from, size, i + 1, current, filled + 1, out);
		}
	}
}
