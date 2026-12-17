package unbbayes.learning.constraint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * The PC-stable structure learner (Colombo and Maathuis, "Order-independent constraint-based causal
 * structure learning", JMLR 15, 2014), with a pluggable {@link ConditionalIndependenceTest}.
 * <p>
 * It runs in three phases:
 * <ol>
 * <li><b>Skeleton.</b> Start from the complete undirected graph. For conditioning sets of size
 * 0, 1, 2, ... remove the edge x - y as soon as x and y test independent given some set S of size
 * l taken from x's or y's neighbours, and record S as their separating set. The neighbour sets
 * are frozen at the start of each size, which is what makes the skeleton independent of the
 * order the edges are visited (the "stable" part).</li>
 * <li><b>V-structures.</b> For each unshielded triple x - z - y (x and y not adjacent), orient
 * x -&gt; z &lt;- y when z is not in the separating set of x and y. All triples are decided
 * first and applied together; an edge that two v-structures would point both ways is left
 * undirected and listed in {@link #getConflicts()}. So is an arc that would close a directed
 * cycle with the arcs already placed, which errors in the tests can cause (#1444).</li>
 * <li><b>Meek's rules</b> R1 to R3 (Meek 1995), applied until nothing changes, orient the edges
 * every DAG of the class shares. Without background knowledge R4 is never needed. A rule never
 * orients an edge that would close a directed cycle.</li>
 * </ol>
 * The result is a {@link Pdag} holding the CPDAG, whose arcs never form a directed cycle;
 * {@link Pdag#toDag()} extends it to a DAG.
 * <p>
 * <b>Order independence.</b> Beyond the stable skeleton, the separating set recorded for a pair
 * depends on which set is tested first. Here neighbours and candidate sets are always visited in
 * the order of the variable names, so the whole output depends only on the data and the names,
 * not on the column order.
 *
 * <pre>
 * ContingencyTest test = new ContingencyTest(rows, arities, null, ContingencyTest.Statistic.G_SQUARED);
 * Pdag cpdag = new PCStable(test, names).setAlpha(0.01).learn();
 * Pdag dag = cpdag.toDag().getDag();
 * </pre>
 */
public class PCStable {

	/** The default significance level. */
	public static final double DEFAULT_ALPHA = 0.05;

	/**
	 * The rows per degree of freedom that {@link #learnInto} needs before a test can show a
	 * dependence (see {@link #setMinRowsPerDegreeOfFreedom}). Without it, PC-stable on 10,000 rows
	 * of the 56-variable hailfinder network ran for more than 38 minutes; with it, 5 seconds (#884,
	 * docs/developer/learning-benchmark.md).
	 */
	public static final double TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM = 5;

	/** Where {@link #learnInto} reports v-structure conflicts and DAG-extension fallbacks. */
	static final Logger LOGGER = Logger.getLogger(PCStable.class.getName());

	private final ConditionalIndependenceTest test;
	private final List<String> names;
	private double alpha = DEFAULT_ALPHA;
	private int maxConditioningSize = -1;
	private double minRowsPerDegreeOfFreedom;

	private int[][] sepsets;
	private List<String> conflicts = Collections.emptyList();
	private int levelsRun;

	/**
	 * @param test the independence test; its variable i is {@code names.get(i)}
	 * @param names the variable names, unique, one per test variable
	 */
	public PCStable(ConditionalIndependenceTest test, List<String> names) {
		if (test.getVariableCount() != names.size()) {
			throw new IllegalArgumentException("the test has " + test.getVariableCount()
					+ " variables but " + names.size() + " names were given");
		}
		this.test = test;
		this.names = new ArrayList<String>(names);
		new Pdag(names); // validates uniqueness
	}

	/**
	 * @param alpha the significance level, in (0, 1): independence is accepted when the p-value is
	 *        above it. Smaller values keep more edges.
	 * @return this
	 */
	public PCStable setAlpha(double alpha) {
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
	 *        default). A limit makes learning faster and needs less data per test, at the cost of
	 *        extra edges where larger sets were needed.
	 * @return this
	 */
	public PCStable setMaxConditioningSize(int size) {
		this.maxConditioningSize = size;
		return this;
	}

	/** @return the largest conditioning set tested, negative for no limit */
	public int getMaxConditioningSize() {
		return maxConditioningSize;
	}

	/**
	 * A test with fewer rows than this many per degree of freedom does not have enough data to
	 * show a dependence, so it is taken as independence, as pcalg's discrete G-squared test does
	 * with 10 (#884). Without the rule a sparse test keeps its edge, the edge's endpoints keep
	 * their neighbours, and the number of tests can grow combinatorially on wide, sparse data.
	 * Degrees of freedom count only the strata and states that occur.
	 *
	 * @param rows the rows needed per degree of freedom; 0 (the default) for no rule
	 * @return this
	 * @throws IllegalArgumentException if {@code rows} is negative, infinite or not a number
	 */
	public PCStable setMinRowsPerDegreeOfFreedom(double rows) {
		if (!(rows >= 0) || Double.isInfinite(rows)) {
			throw new IllegalArgumentException("rows per degree of freedom must be finite and at least 0: " + rows);
		}
		this.minRowsPerDegreeOfFreedom = rows;
		return this;
	}

	/** @return the rows needed per degree of freedom, 0 for no rule */
	public double getMinRowsPerDegreeOfFreedom() {
		return minRowsPerDegreeOfFreedom;
	}

	/** Whether a test's result separates x and y: independence, or too little data to tell. */
	private boolean separates(IndependenceTestResult result) {
		if (result.isIndependent(alpha)) {
			return true;
		}
		return minRowsPerDegreeOfFreedom > 0 && result.getDegreesOfFreedom() > 0
				&& result.getSampleSize() < minRowsPerDegreeOfFreedom * result.getDegreesOfFreedom();
	}

	/**
	 * Runs the three phases.
	 *
	 * @return the learned CPDAG
	 */
	public Pdag learn() {
		int n = names.size();
		Integer[] byName = new Pdag(names).sortedByName();
		sepsets = new int[n * n][];
		Pdag graph = new Pdag(names);
		for (int i = 0; i < n; i++) {
			for (int j = i + 1; j < n; j++) {
				graph.addUndirected(i, j);
			}
		}
		learnSkeleton(graph, byName);
		conflicts = orientVStructures(graph, byName);
		applyMeekRules(graph, byName);
		return graph;
	}

	// ------------------------------------------------------------------ phase 1

	private void learnSkeleton(Pdag graph, Integer[] byName) {
		int n = names.size();
		levelsRun = 0;
		for (int level = 0; maxConditioningSize < 0 || level <= maxConditioningSize; level++) {
			// neighbours frozen at the start of the level, in name order
			int[][] frozen = new int[n][];
			for (int i = 0; i < n; i++) {
				frozen[i] = inNameOrder(graph.adjacents(i), byName);
			}
			boolean anyTested = false;
			for (int a = 0; a < n; a++) {
				for (int b = a + 1; b < n; b++) {
					int x = byName[a];
					int y = byName[b];
					if (!graph.isAdjacent(x, y)) {
						continue;
					}
					int[] sepset = null;
					for (int side = 0; side < 2 && sepset == null; side++) {
						int from = side == 0 ? x : y;
						int to = side == 0 ? y : x;
						int[] candidates = without(frozen[from], to);
						if (candidates.length < level) {
							continue;
						}
						anyTested = true;
						sepset = findSepset(x, y, candidates, level);
					}
					if (sepset != null) {
						graph.removeEdge(x, y);
						sepsets[x * n + y] = sepset;
						sepsets[y * n + x] = sepset;
					}
				}
			}
			levelsRun = level + 1;
			if (!anyTested) {
				break;
			}
		}
	}

	/** Tests the subsets of {@code candidates} of size {@code size}, in order; the first independent one. */
	private int[] findSepset(int x, int y, int[] candidates, int size) {
		int[] indices = new int[size];
		for (int i = 0; i < size; i++) {
			indices[i] = i;
		}
		while (true) {
			int[] subset = new int[size];
			for (int i = 0; i < size; i++) {
				subset[i] = candidates[indices[i]];
			}
			if (separates(test.test(x, y, subset))) {
				return subset;
			}
			// next combination in lexicographic order
			int i = size - 1;
			while (i >= 0 && indices[i] == candidates.length - size + i) {
				i--;
			}
			if (i < 0) {
				return null;
			}
			indices[i]++;
			for (int k = i + 1; k < size; k++) {
				indices[k] = indices[k - 1] + 1;
			}
		}
	}

	// ------------------------------------------------------------------ phase 2

	private List<String> orientVStructures(Pdag graph, Integer[] byName) {
		int n = names.size();
		boolean[][] head = new boolean[n][n]; // head[x][z]: x -> z wanted
		for (int z : byName) {
			int[] neighbours = inNameOrder(graph.adjacents(z), byName);
			for (int a = 0; a < neighbours.length; a++) {
				for (int b = a + 1; b < neighbours.length; b++) {
					int x = neighbours[a];
					int y = neighbours[b];
					if (graph.isAdjacent(x, y)) {
						continue;
					}
					int[] sepset = sepsets[x * n + y];
					if (sepset != null && !contains(sepset, z)) {
						head[x][z] = true;
						head[y][z] = true;
					}
				}
			}
		}
		List<String> found = new ArrayList<String>();
		for (int a = 0; a < n; a++) {
			for (int b = a + 1; b < n; b++) {
				int x = byName[a];
				int y = byName[b];
				if (head[x][y] && head[y][x]) {
					found.add(names.get(x) + " -- " + names.get(y));
				} else if (head[x][y]) {
					orientUnlessCycle(graph, x, y, found);
				} else if (head[y][x]) {
					orientUnlessCycle(graph, y, x, found);
				}
			}
		}
		return Collections.unmodifiableList(found);
	}

	/**
	 * Orients the edge as {@code from -> to} unless the arcs already placed lead from {@code to}
	 * back to {@code from}. With perfect tests the v-structures never form a cycle; with errors in
	 * the separating sets they can (#1444: 10 of 45 benchmark runs). The skipped edge stays
	 * undirected and is listed among the conflicts. Arcs are placed in the order of the variable
	 * names, so which one is skipped does not depend on the column order.
	 */
	private void orientUnlessCycle(Pdag graph, int from, int to, List<String> found) {
		if (graph.hasDirectedPath(to, from)) {
			found.add(names.get(from) + " -> " + names.get(to) + " (would close a directed cycle)");
		} else {
			graph.addDirected(from, to);
		}
	}

	// ------------------------------------------------------------------ phase 3

	/**
	 * Applies Meek's rules R1 to R3 until no undirected edge changes. Public so that graphs built
	 * elsewhere (for example with background knowledge) can be completed the same way.
	 *
	 * @param graph the graph to complete, changed in place
	 */
	public static void applyMeekRules(Pdag graph) {
		applyMeekRules(graph, graph.sortedByName());
	}

	private static void applyMeekRules(Pdag graph, Integer[] byName) {
		boolean changed = true;
		while (changed) {
			changed = false;
			for (int a : byName) {
				for (int b : byName) {
					// Never orient a -> b when b already reaches a: on a PDAG learned from noisy
					// tests, R1 or R3 can otherwise close a directed cycle (#1444). The edge then
					// stays undirected. On a consistent PDAG this check never fires.
					if (a != b && graph.isUndirected(a, b) && shouldOrient(graph, a, b)
							&& !graph.hasDirectedPath(b, a)) {
						graph.addDirected(a, b);
						changed = true;
					}
				}
			}
		}
	}

	/** True if one of R1, R2 or R3 orients the undirected edge a - b as a -&gt; b. */
	static boolean shouldOrient(Pdag g, int a, int b) {
		int n = g.size();
		for (int c = 0; c < n; c++) {
			if (c == a || c == b) {
				continue;
			}
			// R1: c -> a - b, c and b not adjacent
			if (g.isDirected(c, a) && !g.isAdjacent(c, b)) {
				return true;
			}
			// R2: a -> c -> b
			if (g.isDirected(a, c) && g.isDirected(c, b)) {
				return true;
			}
		}
		// R3: a - c -> b and a - d -> b, c and d not adjacent
		for (int c = 0; c < n; c++) {
			if (c == a || c == b || !g.isUndirected(a, c) || !g.isDirected(c, b)) {
				continue;
			}
			for (int d = c + 1; d < n; d++) {
				if (d != a && d != b && g.isUndirected(a, d) && g.isDirected(d, b)
						&& !g.isAdjacent(c, d)) {
					return true;
				}
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ results

	/**
	 * @param a a variable name
	 * @param b another
	 * @return the names in the set that separated them, or null if they are adjacent (or
	 *         {@link #learn()} has not run)
	 */
	public List<String> getSepset(String a, String b) {
		if (sepsets == null) {
			return null;
		}
		int i = names.indexOf(a);
		int j = names.indexOf(b);
		if (i < 0 || j < 0) {
			throw new IllegalArgumentException("unknown variable: " + (i < 0 ? a : b));
		}
		int[] set = sepsets[i * names.size() + j];
		if (set == null) {
			return null;
		}
		List<String> result = new ArrayList<String>();
		for (int v : set) {
			result.add(names.get(v));
		}
		return result;
	}

	/**
	 * The edges two v-structures wanted to point both ways ({@code "A -- B"}), and the v-structure
	 * arcs that would have closed a directed cycle ({@code "A -> B (would close a directed cycle)"},
	 * #1444). Both are left undirected by the v-structure phase; Meek's rules, which run afterwards,
	 * may still orient some of them, never into a cycle.
	 *
	 * @return the conflicting edges of the last run
	 */
	public List<String> getConflicts() {
		return conflicts;
	}

	/** @return the conditioning-set sizes the last run went through (the largest is this minus 1) */
	public int getLevelsRun() {
		return levelsRun;
	}

	/** @return the number of independence tests run so far by the underlying test */
	public long getTestCount() {
		return test.getTestCount();
	}

	// ------------------------------------------------------------------ learning-toolkit bridge

	/**
	 * Copies a graph onto learning variables: for each arc x -&gt; y, x becomes a parent of y; for
	 * each undirected edge, each variable becomes a parent of the other, the way CBL-B returns
	 * undirected edges (see {@code TextModeLearningToolkit.instantiateProbabilisticNetwork}).
	 *
	 * @param graph the graph; its variable i is {@code variables.get(i)}
	 * @param variables the nodes, in the graph's order
	 */
	public static void applyTo(Pdag graph, List<? extends Node> variables) {
		if (graph.size() != variables.size()) {
			throw new IllegalArgumentException(
					graph.size() + " graph variables for " + variables.size() + " nodes");
		}
		for (int i = 0; i < graph.size(); i++) {
			for (int j = 0; j < graph.size(); j++) {
				if (graph.isDirected(i, j) || graph.isUndirected(i, j)) {
					addParent(variables.get(j), variables.get(i));
				}
			}
		}
	}

	private static void addParent(Node child, Node parent) {
		if (child instanceof LearningNode && parent instanceof LearningNode) {
			((LearningNode) child).adicionaPai((LearningNode) parent);
		} else {
			try {
				child.addParent(parent);
			} catch (InvalidParentException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	/**
	 * Runs PC-stable with a G-squared test on the learning toolkit's data and copies the result onto
	 * the variables. This is what the "PC-stable" entries of
	 * {@link unbbayes.learning.AlgorithmController} call.
	 * <p>
	 * Callers there see only the nodes, so conflicting v-structures and DAG-extension fallbacks
	 * (a DAG outside the learned equivalence class) are logged at {@link Level#WARNING}.
	 * <p>
	 * A test needs {@link #TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM} rows per degree of freedom to
	 * show a dependence, so that wide, sparse data cannot make the number of tests explode;
	 * {@code rows=K} after the significance level sets another K, and {@code rows=0} removes the
	 * limit (the learning dialog's "no limit" option, #2266).
	 *
	 * @param variables the learning variables; each one's data column is its {@code getPos()}
	 * @param matrix the data, {@code -1} for missing
	 * @param vector repetition counts of the rows when {@code compacted}
	 * @param caseNumber the number of rows to use
	 * @param param {@code alpha[, rows=K]}: the significance level (blank means {@link #DEFAULT_ALPHA})
	 *        and, optionally, the rows per degree of freedom
	 * @param compacted whether {@code vector} holds row counts
	 * @param extendToDag true to orient every edge (a DAG for inference), false to keep the CPDAG
	 * @return the learned graph (the CPDAG, or its DAG extension)
	 * @throws IllegalArgumentException if the significance level is not a number in (0, 1), or the
	 *         option is not {@code rows=K} with K at least 0
	 */
	public static Pdag learnInto(List<? extends Node> variables, int[][] matrix, int[] vector,
			long caseNumber, String param, boolean compacted, boolean extendToDag) {
		double alpha = parseAlpha(param);
		parseRowsPerDegreeOfFreedom(param); // fail before counting
		int rows = (int) Math.min(caseNumber, matrix.length);
		int[][] data = rows == matrix.length ? matrix : Arrays.copyOf(matrix, rows);
		ContingencyTest test = ContingencyTest.fromNodes(variables, data, compacted ? vector : null,
				ContingencyTest.Statistic.G_SQUARED);
		List<String> names = new ArrayList<String>();
		for (Node node : variables) {
			names.add(node.getName());
		}
		PCStable pc = new PCStable(test, names).setAlpha(alpha)
				.setMinRowsPerDegreeOfFreedom(parseRowsPerDegreeOfFreedom(param));
		Pdag graph = pc.learn();
		if (!pc.getConflicts().isEmpty()) {
			LOGGER.log(Level.WARNING, "PC-stable: conflicting v-structures, edges left undirected: {0}",
					pc.getConflicts());
		}
		if (extendToDag) {
			Pdag.DagExtension extension = graph.toDag();
			if (!extension.isConsistent()) {
				LOGGER.log(Level.WARNING,
						"PC-stable-DAG: the learned graph has no consistent DAG extension, so the DAG is"
								+ " outside the learned equivalence class: {0}",
						extension.getWarnings());
			}
			graph = extension.getDag();
		}
		applyTo(graph, variables);
		return graph;
	}

	/**
	 * @param param the toolkit parameter, {@code alpha[, rows=K]}; a blank or null alpha means
	 *        {@link #DEFAULT_ALPHA}
	 * @return the significance level
	 * @throws IllegalArgumentException if it is not a number in (0, 1)
	 */
	public static double parseAlpha(String param) {
		String text = param == null ? "" : param.split(",", -1)[0].trim();
		if (text.isEmpty()) {
			return DEFAULT_ALPHA;
		}
		double alpha;
		try {
			alpha = Double.parseDouble(text);
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException(
					"the PC-stable parameter is the significance level, e.g. 0.05: " + param, e);
		}
		if (!(alpha > 0 && alpha < 1)) {
			throw new IllegalArgumentException(String.format(Locale.ROOT,
					"the significance level must be in (0, 1): %s", param));
		}
		return alpha;
	}

	/**
	 * @param param the toolkit parameter, {@code alpha[, rows=K]}
	 * @return K, the rows per degree of freedom a test needs (0 for no limit), or
	 *         {@link #TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM} without {@code rows=} (#2266)
	 * @throws IllegalArgumentException for another option, or a K that is negative, infinite or not a
	 *         number
	 */
	public static double parseRowsPerDegreeOfFreedom(String param) {
		double rows = TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM;
		if (param == null) {
			return rows;
		}
		String[] parts = param.split(",", -1);
		for (int i = 1; i < parts.length; i++) {
			String[] option = parts[i].trim().split("=", 2);
			if (option.length != 2 || !option[0].trim().equalsIgnoreCase("rows")) {
				throw new IllegalArgumentException("unknown PC-stable option, use rows=K: " + parts[i].trim());
			}
			try {
				rows = Double.parseDouble(option[1].trim());
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("rows must be a number: " + parts[i].trim(), e);
			}
			if (!(rows >= 0) || Double.isInfinite(rows)) {
				throw new IllegalArgumentException("rows must be a finite number, at least 0: " + parts[i].trim());
			}
		}
		return rows;
	}

	// ------------------------------------------------------------------ helpers

	private static int[] inNameOrder(int[] indices, Integer[] byName) {
		int[] sorted = new int[indices.length];
		int k = 0;
		for (int r = 0; r < byName.length; r++) {
			int v = byName[r];
			if (contains(indices, v)) {
				sorted[k++] = v;
			}
		}
		return sorted;
	}

	private static int[] without(int[] values, int removed) {
		int[] result = new int[values.length];
		int k = 0;
		for (int v : values) {
			if (v != removed) {
				result[k++] = v;
			}
		}
		return Arrays.copyOf(result, k);
	}

	private static boolean contains(int[] values, int value) {
		for (int v : values) {
			if (v == value) {
				return true;
			}
		}
		return false;
	}
}
