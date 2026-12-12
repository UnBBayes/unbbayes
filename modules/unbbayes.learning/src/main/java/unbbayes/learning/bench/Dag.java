package unbbayes.learning.bench;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A directed graph over the variables of a {@link Dataset}, by column index: the structure a
 * {@link StructureLearner} returns. It is meant to be acyclic; {@link #isAcyclic()} checks, since
 * the benchmark must report a learner that returns a cycle rather than fail on it.
 * <p>
 * A pair of opposite arcs a-&gt;b and b-&gt;a stands for an <b>undirected edge</b> a-b: learners
 * that cannot orient every edge (CBL-B, PC) return a partially directed graph this way, as the
 * Learning plug-in's CBL-B does with its parent lists. {@link #isAcyclic()} is false for such a
 * graph; {@link #hasUndirectedEdges()} and {@link StructureMetrics#extend(Dag)} handle it.
 */
public class Dag {

	private final String[] names;
	private final boolean[][] arc;

	/** An empty graph (no arcs) over these variables. */
	public Dag(String[] names) {
		this.names = names.clone();
		this.arc = new boolean[names.length][names.length];
	}

	/** @return the number of nodes. */
	public int size() {
		return names.length;
	}

	/** @return the name of node {@code i}. */
	public String getName(int i) {
		return names[i];
	}

	/** @return a copy of the node names. */
	public String[] getNames() {
		return names.clone();
	}

	/** @return the index of the node with this name, or -1. */
	public int indexOf(String name) {
		return Arrays.asList(names).indexOf(name);
	}

	/** Adds the arc {@code from -> to} (no effect if present). Self-loops are refused. */
	public Dag addArc(int from, int to) {
		if (from == to) {
			throw new IllegalArgumentException("self-loop on " + names[from]);
		}
		arc[from][to] = true;
		return this;
	}

	/** Adds the arc between the named nodes. */
	public Dag addArc(String from, String to) {
		int f = indexOf(from), t = indexOf(to);
		if (f < 0 || t < 0) {
			throw new IllegalArgumentException("unknown node in " + from + " -> " + to);
		}
		return addArc(f, t);
	}

	/** Removes the arc {@code from -> to}, if present. */
	public void removeArc(int from, int to) {
		arc[from][to] = false;
	}

	/** @return whether the arc {@code from -> to} exists. */
	public boolean hasArc(int from, int to) {
		return arc[from][to];
	}

	/** @return whether the two nodes are joined, in either direction. */
	public boolean adjacent(int a, int b) {
		return arc[a][b] || arc[b][a];
	}

	/** @return the parents of node {@code i}, in increasing index order. */
	public int[] parents(int i) {
		int count = 0;
		for (int p = 0; p < names.length; p++) {
			if (arc[p][i]) {
				count++;
			}
		}
		int[] ret = new int[count];
		count = 0;
		for (int p = 0; p < names.length; p++) {
			if (arc[p][i]) {
				ret[count++] = p;
			}
		}
		return ret;
	}

	/** @return the number of arcs. */
	public int arcCount() {
		int count = 0;
		for (boolean[] row : arc) {
			for (boolean b : row) {
				if (b) {
					count++;
				}
			}
		}
		return count;
	}

	/** @return the arcs as {@code {from, to}} pairs, sorted by {@code from} then {@code to}. */
	public List<int[]> arcs() {
		List<int[]> ret = new ArrayList<int[]>();
		for (int f = 0; f < names.length; f++) {
			for (int t = 0; t < names.length; t++) {
				if (arc[f][t]) {
					ret.add(new int[] { f, t });
				}
			}
		}
		return ret;
	}

	/** @return whether there is no directed cycle (including two arcs between the same pair). */
	public boolean isAcyclic() {
		return topologicalOrder() != null;
	}

	/** Adds an undirected edge a-b (two opposite arcs). */
	public Dag addEdge(int a, int b) {
		addArc(a, b);
		return addArc(b, a);
	}

	/** @return whether a and b are joined by an undirected edge (two opposite arcs). */
	public boolean hasEdge(int a, int b) {
		return arc[a][b] && arc[b][a];
	}

	/** @return whether some pair is joined by an undirected edge. */
	public boolean hasUndirectedEdges() {
		for (int a = 0; a < names.length; a++) {
			for (int b = a + 1; b < names.length; b++) {
				if (hasEdge(a, b)) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return a copy of this graph. */
	public Dag copy() {
		Dag ret = new Dag(names);
		for (int[] a : arcs()) {
			ret.addArc(a[0], a[1]);
		}
		return ret;
	}

	/**
	 * @return the nodes with every parent before its children (Kahn's algorithm, smallest index
	 *         first among ready nodes, so the order is deterministic), or null if there is a cycle.
	 */
	public int[] topologicalOrder() {
		int n = names.length;
		int[] inDegree = new int[n];
		for (int f = 0; f < n; f++) {
			for (int t = 0; t < n; t++) {
				if (arc[f][t]) {
					inDegree[t]++;
				}
			}
		}
		int[] order = new int[n];
		boolean[] placed = new boolean[n];
		for (int k = 0; k < n; k++) {
			int next = -1;
			for (int i = 0; i < n && next < 0; i++) {
				if (!placed[i] && inDegree[i] == 0) {
					next = i;
				}
			}
			if (next < 0) {
				return null;
			}
			placed[next] = true;
			order[k] = next;
			for (int t = 0; t < n; t++) {
				if (arc[next][t]) {
					inDegree[t]--;
				}
			}
		}
		return order;
	}

	/** @return the arcs as "From->To" strings, sorted; for messages and tests. */
	public List<String> arcNames() {
		List<String> ret = new ArrayList<String>();
		for (int[] a : arcs()) {
			ret.add(names[a[0]] + "->" + names[a[1]]);
		}
		Collections.sort(ret);
		return ret;
	}

	@Override
	public String toString() {
		return arcNames().toString();
	}
}
