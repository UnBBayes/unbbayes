package unbbayes.learning.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A directed graph over variables numbered from 0, as an adjacency matrix (issue #829). The searches
 * keep it acyclic; {@link #isAcyclic()} and {@link #reachability()} check and help with that.
 */
public final class Dag {

	private final boolean[][] arc;
	private final int[] parentCount;
	private int arcCount;
	/** {@code added[from][to]}: when the arc was added, by {@link #clock}; 0 if absent (#889). */
	private final long[][] added;
	/** Counts arc additions, so parents can be listed in the order they were added. */
	private long clock;

	/**
	 * @param variables the number of variables; the graph starts without arcs.
	 */
	public Dag(int variables) {
		arc = new boolean[variables][variables];
		parentCount = new int[variables];
		added = new long[variables][variables];
	}

	/**
	 * @param parents {@code parents[i]} holds the parents of variable {@code i}.
	 * @return the graph with those arcs.
	 */
	public static Dag fromParents(int[][] parents) {
		Dag dag = new Dag(parents.length);
		for (int child = 0; child < parents.length; child++) {
			if (parents[child] != null) {
				for (int parent : parents[child]) {
					dag.addArc(parent, child);
				}
			}
		}
		return dag;
	}

	/** @return an independent copy. */
	public Dag copy() {
		Dag copy = new Dag(size());
		for (int i = 0; i < size(); i++) {
			copy.arc[i] = arc[i].clone();
			copy.added[i] = added[i].clone();
		}
		System.arraycopy(parentCount, 0, copy.parentCount, 0, parentCount.length);
		copy.arcCount = arcCount;
		copy.clock = clock;
		return copy;
	}

	/** @return the number of variables. */
	public int size() {
		return arc.length;
	}

	/** @return the number of arcs. */
	public int getArcCount() {
		return arcCount;
	}

	/**
	 * @param from a tail.
	 * @param to a head.
	 * @return whether the arc {@code from -> to} is there.
	 */
	public boolean hasArc(int from, int to) {
		return arc[from][to];
	}

	/**
	 * Adds {@code from -> to} if it is not there; does not check for cycles.
	 *
	 * @param from the parent.
	 * @param to the child.
	 */
	public void addArc(int from, int to) {
		if (from == to) {
			throw new IllegalArgumentException("self loop on " + from);
		}
		if (!arc[from][to]) {
			arc[from][to] = true;
			added[from][to] = ++clock;
			parentCount[to]++;
			arcCount++;
		}
	}

	/**
	 * Removes {@code from -> to} if it is there.
	 *
	 * @param from the parent.
	 * @param to the child.
	 */
	public void removeArc(int from, int to) {
		if (arc[from][to]) {
			arc[from][to] = false;
			added[from][to] = 0;
			parentCount[to]--;
			arcCount--;
		}
	}

	/**
	 * @param child a variable.
	 * @return how many parents it has.
	 */
	public int getParentCount(int child) {
		return parentCount[child];
	}

	/**
	 * @param child a variable.
	 * @return its parents, in increasing order.
	 */
	public int[] getParents(int child) {
		int[] parents = new int[parentCount[child]];
		int next = 0;
		for (int from = 0; from < arc.length; from++) {
			if (arc[from][child]) {
				parents[next++] = from;
			}
		}
		return parents;
	}

	/**
	 * The parents of a variable in the order their arcs were added: the order the old
	 * {@code unbbayes.learning.HillClimbing} gave them, appending each new parent (#889). A node's parent
	 * order is the variable order of its probability table, so it is visible to the user.
	 *
	 * @param child the variable.
	 * @return its parents, the earliest added first.
	 */
	public int[] getParentsInOrderAdded(int child) {
		Integer[] parents = new Integer[parentCount[child]];
		int next = 0;
		for (int from = 0; from < arc.length; from++) {
			if (arc[from][child]) {
				parents[next++] = from;
			}
		}
		Arrays.sort(parents, (a, b) -> Long.compare(added[a][child], added[b][child]));
		int[] ordered = new int[parents.length];
		for (int p = 0; p < parents.length; p++) {
			ordered[p] = parents[p];
		}
		return ordered;
	}

	/**
	 * @param child a variable.
	 * @param extra a variable that is not one of its parents.
	 * @return the parents with {@code extra} added, in increasing order.
	 */
	int[] getParentsWith(int child, int extra) {
		int[] parents = Arrays.copyOf(getParents(child), parentCount[child] + 1);
		parents[parentCount[child]] = extra;
		Arrays.sort(parents);
		return parents;
	}

	/**
	 * @param child a variable.
	 * @param removed one of its parents.
	 * @return the parents without {@code removed}, in increasing order.
	 */
	int[] getParentsWithout(int child, int removed) {
		int[] parents = new int[parentCount[child] - 1];
		int next = 0;
		for (int from = 0; from < arc.length; from++) {
			if (arc[from][child] && from != removed) {
				parents[next++] = from;
			}
		}
		return parents;
	}

	/** @return {@code parents[i]}, the parents of each variable. */
	public int[][] toParents() {
		int[][] parents = new int[size()][];
		for (int child = 0; child < size(); child++) {
			parents[child] = getParents(child);
		}
		return parents;
	}

	/**
	 * @return {@code reach[a][b]}: whether a directed path of one or more arcs goes from {@code a} to
	 *         {@code b}.
	 */
	public boolean[][] reachability() {
		int n = size();
		boolean[][] reach = new boolean[n][n];
		int[] stack = new int[n];
		for (int source = 0; source < n; source++) {
			boolean[] seen = reach[source];
			int top = 0;
			stack[top++] = source;
			while (top > 0) {
				int node = stack[--top];
				for (int child = 0; child < n; child++) {
					if (arc[node][child] && !seen[child]) {
						seen[child] = true;
						stack[top++] = child;
					}
				}
			}
		}
		return reach;
	}

	/** @return whether the graph has no directed cycle. */
	public boolean isAcyclic() {
		boolean[][] reach = reachability();
		for (int i = 0; i < size(); i++) {
			if (reach[i][i]) {
				return false;
			}
		}
		return true;
	}

	/** @return the arcs as {@code {from, to}} pairs, by tail then head. */
	public List<int[]> getArcs() {
		List<int[]> arcs = new ArrayList<int[]>(arcCount);
		for (int from = 0; from < size(); from++) {
			for (int to = 0; to < size(); to++) {
				if (arc[from][to]) {
					arcs.add(new int[] { from, to });
				}
			}
		}
		return arcs;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Dag && Arrays.deepEquals(arc, ((Dag) other).arc);
	}

	@Override
	public int hashCode() {
		return Arrays.deepHashCode(arc);
	}
}
