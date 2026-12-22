package unbbayes.learning.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.constraint.PCStable;
import unbbayes.learning.constraint.Pdag;
import unbbayes.learning.score.CachedDecomposableScore;
import unbbayes.learning.score.DecomposableScore;

/**
 * Greedy equivalence search, GES (Chickering 2002, "Optimal structure identification with greedy
 * search", JMLR 3), issue #830. Unlike hill climbing and tabu search, which move between DAGs, GES
 * moves between Markov equivalence classes, each held as a CPDAG ({@link Pdag}):
 * <ol>
 * <li><b>Forward phase.</b> Starting from the empty graph, apply the best Insert(X, Y, T) while it
 * raises the score: add the arc X -&gt; Y and orient the undirected edges T - Y as T -&gt; Y.</li>
 * <li><b>Backward phase.</b> Then apply the best Delete(X, Y, H) while it raises the score: remove
 * the edge between X and Y and orient Y - H as Y -&gt; H (and X - H as X -&gt; H).</li>
 * </ol>
 * After every step the graph is turned back into a CPDAG ({@link Pdag#toCpdag()}). The validity
 * conditions and score changes of the operators are those of Chickering's Theorems 15 and 17, so
 * each step needs only one or two family scores; {@link CachedDecomposableScore} keeps them.
 * <p>
 * With a score-equivalent score (BIC, AIC, BDeu; MDL in the learning window) and enough data, GES
 * finds the true equivalence class. K2 (and GH) are not score equivalent: GES still runs, but the
 * score of a class then depends on the DAG used to compute it.
 * <p>
 * <b>Background knowledge</b> ({@link StructureConstraints}, #737) is respected where an
 * equivalence class allows it: required arcs are in the start graph and never deleted; no operator
 * adds a forbidden arc, orients an edge into a forbidden direction, or leads to a class in which a
 * required arc or a forbidden direction is compelled (the next best operator is taken instead); and
 * at the end, an undirected
 * edge that the constraints allow in only one direction is oriented that way, followed by Meek's
 * rules R1 to R3. Meek's rule R4, which background knowledge can also need, is not applied (#885),
 * so a few edges may stay undirected.
 * <p>
 * Ties are broken by variable name, so the result does not depend on the order of the columns.
 * <pre>
 * DecomposableScore bic = new DataScore(data, Scores.parse("BIC"));
 * GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(bic).search();
 * Pdag cpdag = result.getCpdag();          // e.g. [A -- T, B -&gt; D, ...]
 * Pdag dag = result.getDag();              // one DAG of the class
 * </pre>
 */
public class GreedyEquivalenceSearch {

	/** The smallest score gain that counts as an improvement. */
	public static final double MIN_GAIN = LocalSearch.MIN_GAIN;

	private final DecomposableScore score;
	private final int n;
	private final List<String> names;
	/** Variable indices ordered by name: the enumeration order, so ties do not depend on columns. */
	private final Integer[] byName;
	private StructureConstraints constraints;
	private final int[] maxParents;
	private int maxSteps = LocalSearch.DEFAULT_MAX_MOVES;

	// per search
	private boolean[][] allowed;
	private boolean[][] required;
	private long operatorsScored;

	/**
	 * @param score the score to maximize; its variables are the graph's.
	 */
	public GreedyEquivalenceSearch(DecomposableScore score) {
		if (score == null) {
			throw new IllegalArgumentException("a score is required");
		}
		this.score = score;
		this.n = score.getVariableCount();
		List<String> list = new ArrayList<String>(n);
		for (int i = 0; i < n; i++) {
			list.add(score.getVariableName(i));
		}
		this.names = Collections.unmodifiableList(list);
		this.byName = new Integer[n];
		for (int i = 0; i < n; i++) {
			byName[i] = i;
		}
		Arrays.sort(byName, (a, b) -> names.get(a).compareTo(names.get(b)));
		this.maxParents = new int[n];
		Arrays.fill(maxParents, -1);
		new Pdag(names); // checks that the names are unique
	}

	/**
	 * @param constraints required and forbidden arcs and an order, by variable name; null for none.
	 * @return this
	 */
	public GreedyEquivalenceSearch setConstraints(StructureConstraints constraints) {
		this.constraints = constraints == null || constraints.isEmpty() ? null : constraints;
		return this;
	}

	/**
	 * Limits every variable's parents in the DAGs GES considers: an Insert that would give the child
	 * more parents (including those joined to it by undirected edges) is skipped. A limit makes
	 * GES faster on wide data and can stop it from finding the true class.
	 *
	 * @param limit the largest number of parents; negative for no limit (the default).
	 * @return this
	 */
	public GreedyEquivalenceSearch setMaxParents(int limit) {
		Arrays.fill(maxParents, limit);
		return this;
	}

	/**
	 * @param variable a variable's index.
	 * @param limit the largest number of parents of that variable; negative for no limit.
	 * @return this
	 */
	public GreedyEquivalenceSearch setMaxParents(int variable, int limit) {
		maxParents[variable] = limit;
		return this;
	}

	/**
	 * @param limit the most Insert and Delete steps, together (default
	 *        {@value LocalSearch#DEFAULT_MAX_MOVES}).
	 * @return this
	 */
	public GreedyEquivalenceSearch setMaxSteps(int limit) {
		if (limit < 0) {
			throw new IllegalArgumentException("the step limit must not be negative: " + limit);
		}
		this.maxSteps = limit;
		return this;
	}

	/** @return the score being maximized. */
	public DecomposableScore getScore() {
		return score;
	}

	/**
	 * Runs both phases.
	 *
	 * @return the learned equivalence class and its score.
	 * @throws IllegalArgumentException if the constraints are invalid (see
	 *         {@link StructureConstraints#check}).
	 */
	public Result search() {
		prepareConstraints();
		operatorsScored = 0;
		Pdag graph = startGraph();
		List<Double> trace = new ArrayList<Double>();
		trace.add(scoreOf(graph));
		int inserts = 0;
		int deletes = 0;
		while (inserts + deletes < maxSteps) {
			Pdag next = bestStep(graph, inserts(graph));
			if (next == null) {
				break;
			}
			graph = next;
			trace.add(scoreOf(graph));
			inserts++;
		}
		while (inserts + deletes < maxSteps) {
			Pdag next = bestStep(graph, deletes(graph));
			if (next == null) {
				break;
			}
			graph = next;
			trace.add(scoreOf(graph));
			deletes++;
		}
		List<String> oriented = applyKnowledge(graph);
		double[] scores = new double[trace.size()];
		for (int i = 0; i < scores.length; i++) {
			scores[i] = trace.get(i);
		}
		return new Result(graph, scoreOf(graph), scores, inserts, deletes, operatorsScored, oriented, score);
	}

	// ------------------------------------------------------------------ constraints

	private void prepareConstraints() {
		allowed = new boolean[n][n];
		required = new boolean[n][n];
		if (constraints != null) {
			constraints.check(names);
		}
		for (int from = 0; from < n; from++) {
			for (int to = 0; to < n; to++) {
				if (from != to) {
					allowed[from][to] = constraints == null || constraints.isAllowed(names.get(from), names.get(to));
					required[from][to] = constraints != null && constraints.isRequired(names.get(from), names.get(to));
				}
			}
		}
	}

	/** The CPDAG of the required arcs (empty without constraints). */
	private Pdag startGraph() {
		Pdag graph = new Pdag(names);
		for (int from = 0; from < n; from++) {
			for (int to = 0; to < n; to++) {
				if (required[from][to]) {
					graph.addDirected(from, to);
				}
			}
		}
		return graph.toCpdag();
	}

	/**
	 * Orients each undirected edge that the constraints allow one way only (or require), unless that
	 * would close a directed cycle, then applies Meek's rules R1 to R3.
	 *
	 * @return the edges oriented by the constraints, as "A -&gt; B"
	 */
	private List<String> applyKnowledge(Pdag graph) {
		List<String> oriented = new ArrayList<String>();
		if (constraints == null) {
			return oriented;
		}
		for (int a : byName) {
			for (int b : byName) {
				if (a != b && graph.isUndirected(a, b)
						&& (required[a][b] || (allowed[a][b] && !allowed[b][a]))
						&& !directedPath(graph, b, a)) {
					graph.addDirected(a, b);
					oriented.add(names.get(a) + " -> " + names.get(b));
				}
			}
		}
		if (!oriented.isEmpty()) {
			PCStable.applyMeekRules(graph);
		}
		return oriented;
	}

	// ------------------------------------------------------------------ forward phase

	/**
	 * Applies the operator with the largest gain that is valid and whose result keeps the
	 * constraints: no required arc and no forbidden direction may become compelled (Meek's rules
	 * can orient edges far from the operator).
	 *
	 * @param candidates operators that raise the score, in enumeration (name) order
	 * @return the CPDAG after the chosen operator, or null if there is none
	 */
	private Pdag bestStep(Pdag g, List<Operator> candidates) {
		// the largest gain first; gains within MIN_GAIN of each other keep the name order, so noise in
		// the score cannot choose between them (#883; a sort cannot use a tolerance, it is not transitive)
		List<Operator> left = new ArrayList<Operator>(candidates);
		while (!left.isEmpty()) {
			int best = 0;
			for (int i = 1; i < left.size(); i++) {
				if (LocalSearch.clearlyBetter(left.get(i).gain, left.get(best).gain)) {
					best = i;
				}
			}
			Operator candidate = left.remove(best);
			if (candidate.insert && !noSemiDirectedPath(g, candidate.y, candidate.x, candidate.blocking)) {
				continue;
			}
			Pdag next = candidate.apply(g);
			if (keepsConstraints(next)) {
				return next;
			}
		}
		return null;
	}

	/** @return false if a required arc or a forbidden direction is compelled in the graph */
	private boolean keepsConstraints(Pdag g) {
		if (constraints == null) {
			return true;
		}
		for (int a = 0; a < n; a++) {
			for (int b = 0; b < n; b++) {
				if (a != b && g.isDirected(a, b) && !mayOrient(a, b)) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * The Insert(X, Y, T) operators that raise the score (Chickering 2002, Theorem 15). NA is the set
	 * of Y's undirected neighbours adjacent to X; T is a subset of Y's other undirected neighbours.
	 * The operator is valid when NA and T together form a clique, checked here, and every
	 * semi-directed path from Y to X goes through them, checked by {@link #bestStep} for the
	 * operators it tries.
	 */
	private List<Operator> inserts(Pdag g) {
		List<Operator> found = new ArrayList<Operator>();
		for (int y : byName) {
			int[] parents = directedParents(g, y, -1);
			for (int x : byName) {
				if (x == y || g.isAdjacent(x, y) || !allowed[x][y]) {
					continue;
				}
				int[] na = undirectedNeighbours(g, y, x, true);
				if (!isClique(g, na)) {
					continue;
				}
				int[] t0 = undirectedNeighbours(g, y, x, false);
				// keep only the T candidates that may be oriented into y
				int[] candidates = filter(t0, t -> mayOrient(t, y));
				insertsFrom(g, x, y, parents, na, candidates, 0, new int[0], found);
			}
		}
		return found;
	}

	/** Tries T, then every clique extension of it by later candidates. */
	private void insertsFrom(Pdag g, int x, int y, int[] parents, int[] na, int[] candidates, int start,
			int[] t, List<Operator> found) {
		int[] withoutX = union(parents, na, t);
		if (maxParents[y] >= 0 && withoutX.length + 1 > maxParents[y]) {
			return; // supersets of T are larger still
		}
		double gain = score.familyScore(y, append(withoutX, x)) - score.familyScore(y, withoutX);
		operatorsScored++;
		if (gain > MIN_GAIN) {
			found.add(new Operator(true, x, y, t, union(na, t), gain));
		}
		for (int k = start; k < candidates.length; k++) {
			int c = candidates[k];
			if (adjacentToAll(g, c, na) && adjacentToAll(g, c, t)) {
				insertsFrom(g, x, y, parents, na, candidates, k + 1, append(t, c), found);
			}
		}
	}

	// ------------------------------------------------------------------ backward phase

	/**
	 * The valid Delete(X, Y, H) operators that raise the score (Chickering 2002, Theorem 17). X and Y
	 * are joined by X - Y or X -&gt; Y; H is a subset of NA, Y's undirected neighbours adjacent to X,
	 * and the operator is valid when NA without H is a clique. Here the enumeration runs over the
	 * cliques C = NA \ H.
	 */
	private List<Operator> deletes(Pdag g) {
		List<Operator> found = new ArrayList<Operator>();
		for (int y : byName) {
			for (int x : byName) {
				if (x == y || !g.isAdjacent(x, y) || g.isDirected(y, x) || required[x][y] || required[y][x]) {
					continue;
				}
				int[] parents = directedParents(g, y, x);
				int[] na = undirectedNeighbours(g, y, x, true);
				deletesFrom(g, x, y, parents, na, 0, new int[0], found);
			}
		}
		return found;
	}

	/** Tries the clique C (H = NA \ C), then every clique extension of it by later members of NA. */
	private void deletesFrom(Pdag g, int x, int y, int[] parents, int[] na, int start, int[] c,
			List<Operator> found) {
		int[] h = minus(na, c);
		if (orientationsAllowed(g, x, y, h)) {
			int[] withoutX = union(parents, c);
			double gain = score.familyScore(y, withoutX) - score.familyScore(y, append(withoutX, x));
			operatorsScored++;
			if (gain > MIN_GAIN) {
				found.add(new Operator(false, x, y, h, null, gain));
			}
		}
		for (int k = start; k < na.length; k++) {
			if (adjacentToAll(g, na[k], c)) {
				deletesFrom(g, x, y, parents, na, k + 1, append(c, na[k]), found);
			}
		}
	}

	/** @return whether the constraints let an edge be oriented from -&gt; to */
	private boolean mayOrient(int from, int to) {
		return allowed[from][to] && !required[to][from];
	}

	/** Delete orients Y - H as Y -&gt; H and X - H as X -&gt; H; the constraints must allow it. */
	private boolean orientationsAllowed(Pdag g, int x, int y, int[] h) {
		for (int v : h) {
			if (!mayOrient(y, v) || (g.isUndirected(x, v) && !mayOrient(x, v))) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ operators

	/** An Insert or Delete with its score gain. */
	private static final class Operator {
		final boolean insert;
		final int x;
		final int y;
		/** T for Insert, H for Delete. */
		final int[] set;
		/** For Insert, NA and T: every semi-directed path from Y to X must pass through them. */
		final int[] blocking;
		final double gain;

		Operator(boolean insert, int x, int y, int[] set, int[] blocking, double gain) {
			this.insert = insert;
			this.x = x;
			this.y = y;
			this.set = set;
			this.blocking = blocking;
			this.gain = gain;
		}

		/** @return the CPDAG after the operator */
		Pdag apply(Pdag graph) {
			Pdag g = new Pdag(graph);
			if (insert) {
				g.addDirected(x, y);
				for (int t : set) {
					g.addDirected(t, y);
				}
			} else {
				g.removeEdge(x, y);
				for (int h : set) {
					g.addDirected(y, h);
					if (g.isUndirected(x, h)) {
						g.addDirected(x, h);
					}
				}
			}
			return g.toCpdag();
		}
	}

	// ------------------------------------------------------------------ graph helpers

	/** The score of a class: the score of one of its DAGs. */
	private double scoreOf(Pdag cpdag) {
		Pdag dag = cpdag.isFullyDirected() ? cpdag : cpdag.toDag().getDag();
		double total = 0;
		for (int child = 0; child < n; child++) {
			total += score.familyScore(child, directedParents(dag, child, -1));
		}
		return total;
	}

	/** The variables with an arc into y, except {@code except}. */
	private int[] directedParents(Pdag g, int y, int except) {
		int[] result = new int[n];
		int k = 0;
		for (int v = 0; v < n; v++) {
			if (v != except && g.isDirected(v, y)) {
				result[k++] = v;
			}
		}
		return Arrays.copyOf(result, k);
	}

	/** Y's undirected neighbours (other than x) that are, or are not, adjacent to x; in name order. */
	private int[] undirectedNeighbours(Pdag g, int y, int x, boolean adjacentToX) {
		int[] result = new int[n];
		int k = 0;
		for (int v : byName) {
			if (v != x && g.isUndirected(v, y) && g.isAdjacent(v, x) == adjacentToX) {
				result[k++] = v;
			}
		}
		return Arrays.copyOf(result, k);
	}

	private static boolean isClique(Pdag g, int[] set) {
		for (int i = 0; i < set.length; i++) {
			for (int j = i + 1; j < set.length; j++) {
				if (!g.isAdjacent(set[i], set[j])) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean adjacentToAll(Pdag g, int v, int[] set) {
		for (int w : set) {
			if (!g.isAdjacent(v, w)) {
				return false;
			}
		}
		return true;
	}

	/** @return true if arcs alone lead from {@code from} to {@code to} */
	private boolean directedPath(Pdag g, int from, int to) {
		boolean[] seen = new boolean[n];
		int[] stack = new int[n];
		int top = 0;
		stack[top++] = from;
		seen[from] = true;
		while (top > 0) {
			int v = stack[--top];
			if (v == to) {
				return true;
			}
			for (int w = 0; w < n; w++) {
				if (!seen[w] && g.isDirected(v, w)) {
					seen[w] = true;
					stack[top++] = w;
				}
			}
		}
		return false;
	}

	/**
	 * @return true if no semi-directed path (each edge undirected or pointing forward) leads from y
	 *         to x without passing through {@code blocked}
	 */
	private boolean noSemiDirectedPath(Pdag g, int y, int x, int[] blocked) {
		boolean[] seen = new boolean[n];
		for (int b : blocked) {
			seen[b] = true;
		}
		int[] stack = new int[n];
		int top = 0;
		stack[top++] = y;
		seen[y] = true;
		while (top > 0) {
			int v = stack[--top];
			for (int w = 0; w < n; w++) {
				if (!seen[w] && (g.isDirected(v, w) || g.isUndirected(v, w))) {
					if (w == x) {
						return false;
					}
					seen[w] = true;
					stack[top++] = w;
				}
			}
		}
		return true;
	}

	private interface IntPredicate {
		boolean test(int value);
	}

	private static int[] filter(int[] values, IntPredicate keep) {
		int[] result = new int[values.length];
		int k = 0;
		for (int v : values) {
			if (keep.test(v)) {
				result[k++] = v;
			}
		}
		return Arrays.copyOf(result, k);
	}

	private static int[] append(int[] values, int value) {
		int[] result = Arrays.copyOf(values, values.length + 1);
		result[values.length] = value;
		return result;
	}

	/** The union of disjoint sets. */
	private static int[] union(int[]... sets) {
		int length = 0;
		for (int[] set : sets) {
			length += set.length;
		}
		int[] result = new int[length];
		int k = 0;
		for (int[] set : sets) {
			System.arraycopy(set, 0, result, k, set.length);
			k += set.length;
		}
		return result;
	}

	private static int[] minus(int[] values, int[] removed) {
		int[] result = new int[values.length];
		int k = 0;
		outer: for (int v : values) {
			for (int r : removed) {
				if (r == v) {
					continue outer;
				}
			}
			result[k++] = v;
		}
		return Arrays.copyOf(result, k);
	}

	// ------------------------------------------------------------------ result

	/** What a run of GES found. */
	public static final class Result {
		private final Pdag cpdag;
		private final double score;
		private final double[] trace;
		private final int inserts;
		private final int deletes;
		private final long operatorsScored;
		private final List<String> orientedByConstraints;
		private final String scoreName;
		private final long cacheHits;
		private final long cacheMisses;

		Result(Pdag cpdag, double score, double[] trace, int inserts, int deletes, long operatorsScored,
				List<String> orientedByConstraints, DecomposableScore scorer) {
			this.cpdag = cpdag;
			this.score = score;
			this.trace = trace;
			this.inserts = inserts;
			this.deletes = deletes;
			this.operatorsScored = operatorsScored;
			this.orientedByConstraints = Collections.unmodifiableList(orientedByConstraints);
			this.scoreName = scorer.getName();
			if (scorer instanceof CachedDecomposableScore) {
				this.cacheHits = ((CachedDecomposableScore) scorer).getCacheHits();
				this.cacheMisses = ((CachedDecomposableScore) scorer).getCacheMisses();
			} else {
				this.cacheHits = -1;
				this.cacheMisses = -1;
			}
		}

		/**
		 * @return the learned equivalence class as a CPDAG; with constraints, the edges they allow
		 *         in one direction only are oriented (see {@link #getOrientedByConstraints()}).
		 */
		public Pdag getCpdag() {
			return cpdag;
		}

		/** @return one DAG of the class ({@link Pdag#toDag()}), for parameter learning and inference. */
		public Pdag getDag() {
			return cpdag.toDag().getDag();
		}

		/** @return the score of the class (of one of its DAGs). */
		public double getScore() {
			return score;
		}

		/** @return the score after the start and after every step; it rises at every step. */
		public double[] getTrace() {
			return trace.clone();
		}

		/** @return the Insert steps of the forward phase. */
		public int getInserts() {
			return inserts;
		}

		/** @return the Delete steps of the backward phase. */
		public int getDeletes() {
			return deletes;
		}

		/** @return how many operators were scored, a measure of the work done. */
		public long getOperatorsScored() {
			return operatorsScored;
		}

		/** @return the edges the constraints oriented at the end, as "A -&gt; B". */
		public List<String> getOrientedByConstraints() {
			return orientedByConstraints;
		}

		/** @return the score's name, e.g. {@code "BIC"}. */
		public String getScoreName() {
			return scoreName;
		}

		/** @return family scores found in the cache, or -1 if the score has no cache. */
		public long getCacheHits() {
			return cacheHits;
		}

		/** @return family scores computed, or -1 if the score has no cache. */
		public long getCacheMisses() {
			return cacheMisses;
		}

		@Override
		public String toString() {
			return String.format(Locale.ROOT, "GES (%s): score %.4f, %d inserts, %d deletes, %d edges %s",
					scoreName, score, inserts, deletes, cpdag.getEdgeCount(), cpdag.getEdges());
		}
	}
}
