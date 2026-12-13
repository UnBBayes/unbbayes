package unbbayes.learning.constraint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A partially directed acyclic graph over named variables: each pair of variables is either not
 * adjacent, joined by a directed arc, or joined by an undirected edge. {@link PCStable} returns its
 * result as a {@code Pdag} holding the CPDAG (completed partially directed acyclic graph) that
 * represents the learned Markov equivalence class: directed arcs are the ones every DAG in the class
 * shares, undirected edges can point either way.
 * <p>
 * {@link #toDag()} extends it to one DAG of the class, for inference.
 * {@link PCStable#applyTo(Pdag, List)} copies it onto learning nodes, keeping undirected edges as a
 * pair of mutual parents, the way CBL-B returns them.
 */
public class Pdag {

	private final List<String> names;
	/** adjacent[i][j] == adjacent[j][i] */
	private final boolean[][] adjacent;
	/** arrow[i][j]: an arrowhead at j on the edge i - j, i.e. i -> j when only that one is set */
	private final boolean[][] arrow;

	/**
	 * An empty graph (no edges) over the given variables.
	 *
	 * @param names the variable names, unique
	 */
	public Pdag(List<String> names) {
		if (names.size() != new java.util.HashSet<String>(names).size()) {
			throw new IllegalArgumentException("variable names must be unique: " + names);
		}
		this.names = Collections.unmodifiableList(new ArrayList<String>(names));
		int n = names.size();
		adjacent = new boolean[n][n];
		arrow = new boolean[n][n];
	}

	/** A copy of {@code other}. */
	public Pdag(Pdag other) {
		this(other.names);
		for (int i = 0; i < size(); i++) {
			adjacent[i] = other.adjacent[i].clone();
			arrow[i] = other.arrow[i].clone();
		}
	}

	/** @return the variable names, in index order */
	public List<String> getNames() {
		return names;
	}

	/** @return the number of variables */
	public int size() {
		return names.size();
	}

	/**
	 * @param name a variable name
	 * @return its index
	 * @throws IllegalArgumentException if there is no such variable
	 */
	public int indexOf(String name) {
		int index = names.indexOf(name);
		if (index < 0) {
			throw new IllegalArgumentException("no variable named " + name);
		}
		return index;
	}

	// ------------------------------------------------------------------ queries by index

	/** @return true if i and j are joined by any edge */
	public boolean isAdjacent(int i, int j) {
		return adjacent[i][j];
	}

	/** @return true if the edge is the directed arc i -&gt; j */
	public boolean isDirected(int i, int j) {
		return adjacent[i][j] && arrow[i][j] && !arrow[j][i];
	}

	/** @return true if i and j are joined by an undirected edge */
	public boolean isUndirected(int i, int j) {
		return adjacent[i][j] && !arrow[i][j] && !arrow[j][i];
	}

	/** @return the indices adjacent to i, ascending */
	public int[] adjacents(int i) {
		int count = 0;
		for (int j = 0; j < size(); j++) {
			count += adjacent[i][j] ? 1 : 0;
		}
		int[] result = new int[count];
		int k = 0;
		for (int j = 0; j < size(); j++) {
			if (adjacent[i][j]) {
				result[k++] = j;
			}
		}
		return result;
	}

	/**
	 * Whether a path of directed arcs leads from {@code from} to {@code to}; undirected edges are
	 * not followed. {@link PCStable} asks this before adding an arc {@code to -> from}, which would
	 * close a directed cycle if the answer is true (#1444).
	 *
	 * @param from the start variable
	 * @param to the end variable
	 * @return true if {@code from == to} or some chain {@code from -> ... -> to} exists
	 */
	public boolean hasDirectedPath(int from, int to) {
		boolean[] seen = new boolean[size()];
		List<Integer> stack = new ArrayList<Integer>();
		stack.add(from);
		seen[from] = true;
		while (!stack.isEmpty()) {
			int v = stack.remove(stack.size() - 1);
			if (v == to) {
				return true;
			}
			for (int w = 0; w < size(); w++) {
				if (!seen[w] && isDirected(v, w)) {
					seen[w] = true;
					stack.add(w);
				}
			}
		}
		return false;
	}

	/**
	 * @return true if the directed arcs alone form a cycle (undirected edges are ignored). A
	 *         partially directed graph is a PDAG only when this is false.
	 */
	public boolean hasDirectedCycle() {
		for (int i = 0; i < size(); i++) {
			for (int j = 0; j < size(); j++) {
				// an arc i -> j closes a cycle exactly when j already reaches i
				if (isDirected(i, j) && hasDirectedPath(j, i)) {
					return true;
				}
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ queries by name

	/** @return true if the two named variables are joined by any edge */
	public boolean isAdjacent(String a, String b) {
		return isAdjacent(indexOf(a), indexOf(b));
	}

	/** @return true if the edge between the two named variables is the arc from -&gt; to */
	public boolean isDirected(String from, String to) {
		return isDirected(indexOf(from), indexOf(to));
	}

	/** @return true if the two named variables are joined by an undirected edge */
	public boolean isUndirected(String a, String b) {
		return isUndirected(indexOf(a), indexOf(b));
	}

	/** @return the names of the variables with an arc into {@code name}, in index order */
	public List<String> getParents(String name) {
		int i = indexOf(name);
		List<String> parents = new ArrayList<String>();
		for (int j = 0; j < size(); j++) {
			if (isDirected(j, i)) {
				parents.add(names.get(j));
			}
		}
		return parents;
	}

	/** @return the number of adjacent pairs */
	public int getEdgeCount() {
		int count = 0;
		for (int i = 0; i < size(); i++) {
			for (int j = i + 1; j < size(); j++) {
				count += adjacent[i][j] ? 1 : 0;
			}
		}
		return count;
	}

	/** @return true if no undirected edge is left */
	public boolean isFullyDirected() {
		for (int i = 0; i < size(); i++) {
			for (int j = i + 1; j < size(); j++) {
				if (isUndirected(i, j)) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * The edges as text, sorted, one per pair: {@code "A -> B"} or {@code "A -- B"} (names in
	 * alphabetical order for undirected edges). Equal lists mean equal graphs, whatever the
	 * variable order; tests and reports compare these.
	 *
	 * @return the sorted edge list
	 */
	public List<String> getEdges() {
		List<String> edges = new ArrayList<String>();
		for (int i = 0; i < size(); i++) {
			for (int j = 0; j < size(); j++) {
				if (isDirected(i, j)) {
					edges.add(names.get(i) + " -> " + names.get(j));
				} else if (i < j && adjacent[i][j] && !isDirected(j, i)) {
					String a = names.get(i);
					String b = names.get(j);
					edges.add(a.compareTo(b) <= 0 ? a + " -- " + b : b + " -- " + a);
				}
			}
		}
		Collections.sort(edges);
		return edges;
	}

	@Override
	public String toString() {
		return getEdges().toString();
	}

	// ------------------------------------------------------------------ changes

	/** Joins i and j with an undirected edge (replacing any edge between them). */
	public void addUndirected(int i, int j) {
		checkPair(i, j);
		adjacent[i][j] = adjacent[j][i] = true;
		arrow[i][j] = arrow[j][i] = false;
	}

	/** Joins i and j with the arc i -&gt; j (replacing any edge between them). */
	public void addDirected(int i, int j) {
		checkPair(i, j);
		adjacent[i][j] = adjacent[j][i] = true;
		arrow[i][j] = true;
		arrow[j][i] = false;
	}

	/** Removes the edge between i and j, if any. */
	public void removeEdge(int i, int j) {
		adjacent[i][j] = adjacent[j][i] = false;
		arrow[i][j] = arrow[j][i] = false;
	}

	/** Joins the two named variables with an undirected edge. */
	public void addUndirected(String a, String b) {
		addUndirected(indexOf(a), indexOf(b));
	}

	/** Joins the two named variables with the arc from -&gt; to. */
	public void addDirected(String from, String to) {
		addDirected(indexOf(from), indexOf(to));
	}

	private void checkPair(int i, int j) {
		if (i == j) {
			throw new IllegalArgumentException("no self loops: " + names.get(i));
		}
	}

	// ------------------------------------------------------------------ DAG extension

	/**
	 * Extends this graph to a DAG by orienting its undirected edges without creating a cycle or a
	 * new v-structure (Dor and Tarsi 1992). For a CPDAG the result is a member of its equivalence
	 * class, ready for parameter learning and inference.
	 * <p>
	 * Learned graphs can contain errors that make an exact extension impossible. Then the method
	 * still returns a DAG with the same skeleton: when no variable qualifies, it takes the first one
	 * (by name) with no outgoing arc, or failing that the one with the fewest, and points all its
	 * remaining edges into it. Each such step is listed in {@link DagExtension#getWarnings()}.
	 *
	 * @return the DAG and any warnings
	 */
	public DagExtension toDag() {
		Pdag dag = new Pdag(this);
		Pdag rest = new Pdag(this);
		boolean[] removed = new boolean[size()];
		List<String> warnings = new ArrayList<String>();
		Integer[] byName = sortedByName();
		for (int step = 0; step < size(); step++) {
			int chosen = -1;
			for (int x : byName) {
				if (!removed[x] && isExtensionSink(rest, removed, x)) {
					chosen = x;
					break;
				}
			}
			if (chosen < 0) {
				chosen = fewestOutgoing(rest, removed, byName);
				warnings.add("no consistent extension at " + names.get(chosen)
						+ "; its remaining edges were pointed into it");
			}
			for (int y = 0; y < size(); y++) {
				if (!removed[y] && rest.adjacent[chosen][y]) {
					dag.addDirected(y, chosen);
				}
			}
			removed[chosen] = true;
		}
		return new DagExtension(dag, warnings);
	}

	/**
	 * Dor and Tarsi's condition: x has no outgoing arc in the remaining graph, and every variable
	 * joined to x by an undirected edge is adjacent to all of x's other neighbours.
	 */
	private boolean isExtensionSink(Pdag g, boolean[] removed, int x) {
		for (int y = 0; y < size(); y++) {
			if (!removed[y] && g.isDirected(x, y)) {
				return false;
			}
		}
		for (int y = 0; y < size(); y++) {
			if (removed[y] || !g.isUndirected(x, y)) {
				continue;
			}
			for (int w = 0; w < size(); w++) {
				if (w != y && !removed[w] && g.adjacent[x][w] && !g.adjacent[y][w]) {
					return false;
				}
			}
		}
		return true;
	}

	private int fewestOutgoing(Pdag g, boolean[] removed, Integer[] byName) {
		int best = -1;
		int bestCount = Integer.MAX_VALUE;
		for (int x : byName) {
			if (removed[x]) {
				continue;
			}
			int count = 0;
			for (int y = 0; y < size(); y++) {
				count += !removed[y] && g.isDirected(x, y) ? 1 : 0;
			}
			if (count < bestCount) {
				best = x;
				bestCount = count;
			}
		}
		return best;
	}

	/**
	 * The CPDAG of this graph's Markov equivalence class (Meek 1995; Chickering 1995): the skeleton,
	 * the v-structures as arcs, and the arcs Meek's rules R1 to R3 then force. A fully directed graph
	 * must be acyclic; otherwise the graph is first extended with {@link #toDag()}. Greedy
	 * equivalence search (#830) calls this after every step to keep its state a CPDAG.
	 *
	 * @return a new graph; this one is not changed
	 */
	public Pdag toCpdag() {
		Pdag dag = isFullyDirected() ? this : toDag().getDag();
		Pdag cpdag = new Pdag(names);
		int n = size();
		for (int i = 0; i < n; i++) {
			for (int j = i + 1; j < n; j++) {
				if (dag.adjacent[i][j]) {
					cpdag.addUndirected(i, j);
				}
			}
		}
		for (int child = 0; child < n; child++) {
			for (int a = 0; a < n; a++) {
				if (!dag.isDirected(a, child)) {
					continue;
				}
				for (int b = a + 1; b < n; b++) {
					if (dag.isDirected(b, child) && !dag.adjacent[a][b]) {
						cpdag.addDirected(a, child);
						cpdag.addDirected(b, child);
					}
				}
			}
		}
		PCStable.applyMeekRules(cpdag);
		return cpdag;
	}

	/** @return the variable indices, ordered by name */
	Integer[] sortedByName() {
		Integer[] order = new Integer[size()];
		for (int i = 0; i < order.length; i++) {
			order[i] = i;
		}
		Arrays.sort(order, (a, b) -> names.get(a).compareTo(names.get(b)));
		return order;
	}

	/** A DAG extension of a {@link Pdag}, with the steps that could not keep the equivalence class. */
	public static final class DagExtension {
		private final Pdag dag;
		private final List<String> warnings;

		DagExtension(Pdag dag, List<String> warnings) {
			this.dag = dag;
			this.warnings = Collections.unmodifiableList(warnings);
		}

		/** @return the DAG (every edge directed) */
		public Pdag getDag() {
			return dag;
		}

		/** @return empty when the DAG is in the input's equivalence class */
		public List<String> getWarnings() {
			return warnings;
		}

		/** @return true when no fallback step was needed */
		public boolean isConsistent() {
			return warnings.isEmpty();
		}
	}
}
