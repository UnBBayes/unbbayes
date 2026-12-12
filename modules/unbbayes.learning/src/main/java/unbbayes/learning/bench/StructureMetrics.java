package unbbayes.learning.bench;

/**
 * Structural distances between a true and a learned graph over the same nodes (issue #828).
 * <ul>
 * <li><b>SHD</b> (structural Hamming distance): the number of node pairs whose connection differs,
 * where a pair is "none", "a-&gt;b", "b-&gt;a" or (in a CPDAG) "a-b". A missing, an extra and a
 * reversed arc each count 1. This is the definition used by bnlearn's {@code shd()} and by
 * Tsamardinos et al. (2006).</li>
 * <li><b>CPDAG SHD</b>: the same count between the CPDAGs (essential graphs) of the two DAGs, so
 * arcs whose direction the data cannot tell apart (Markov equivalence) are not counted as
 * errors.</li>
 * <li><b>Skeleton precision and recall</b>: of the adjacencies, ignoring direction.</li>
 * </ul>
 * The two graphs must list the same nodes in the same order.
 */
public final class StructureMetrics {

	private StructureMetrics() {
	}

	/**
	 * A partially directed graph: each pair of nodes is unconnected, joined by an arc, or joined
	 * by an undirected edge. CPDAGs are built with {@link #cpdag(Dag)}.
	 */
	public static final class Pdag {
		/** {@code directed[a][b]}: there is an arc a-&gt;b. */
		final boolean[][] directed;
		/** {@code undirected[a][b] == undirected[b][a]}: there is an edge a-b. */
		final boolean[][] undirected;

		Pdag(int n) {
			directed = new boolean[n][n];
			undirected = new boolean[n][n];
		}

		/** @return the number of nodes. */
		public int size() {
			return directed.length;
		}

		/** @return whether there is an arc {@code a -> b}. */
		public boolean hasArc(int a, int b) {
			return directed[a][b];
		}

		/** @return whether there is an undirected edge between {@code a} and {@code b}. */
		public boolean hasEdge(int a, int b) {
			return undirected[a][b];
		}

		/** @return whether {@code a} and {@code b} are connected in any way. */
		public boolean adjacent(int a, int b) {
			return directed[a][b] || directed[b][a] || undirected[a][b];
		}

		/** 0 none, 1 a-&gt;b, 2 b-&gt;a, 3 a-b (both arcs at once count as 4). */
		int kind(int a, int b) {
			if (undirected[a][b]) {
				return 3;
			}
			if (directed[a][b] && directed[b][a]) {
				return 4;
			}
			if (directed[a][b]) {
				return 1;
			}
			return directed[b][a] ? 2 : 0;
		}

		/** @return the number of undirected edges. */
		public int undirectedCount() {
			int count = 0;
			for (int a = 0; a < size(); a++) {
				for (int b = a + 1; b < size(); b++) {
					if (undirected[a][b]) {
						count++;
					}
				}
			}
			return count;
		}

		private void orient(int a, int b) {
			undirected[a][b] = undirected[b][a] = false;
			directed[a][b] = true;
		}
	}

	/**
	 * @return the graph as a PDAG: arcs stay arcs, and a pair of opposite arcs becomes an
	 *         undirected edge (see {@link Dag}).
	 */
	public static Pdag asPdag(Dag dag) {
		Pdag ret = new Pdag(dag.size());
		for (int[] a : dag.arcs()) {
			if (dag.hasEdge(a[0], a[1])) {
				ret.undirected[a[0]][a[1]] = ret.undirected[a[1]][a[0]] = true;
			} else {
				ret.directed[a[0]][a[1]] = true;
			}
		}
		return ret;
	}

	/** The DAG made from a partially directed graph by {@link StructureMetrics#extend(Dag)}. */
	public static final class Extension {
		/** The DAG: every arc of the input kept, every undirected edge oriented. */
		public final Dag dag;
		/**
		 * Whether the DAG is a consistent extension: no new v-structure and no cycle (Dor and Tarsi
		 * 1992). If false, the edges were oriented along a topological order of the arcs, which
		 * may add v-structures.
		 */
		public final boolean consistent;

		Extension(Dag dag, boolean consistent) {
			this.dag = dag;
			this.consistent = consistent;
		}
	}

	/**
	 * Orients the undirected edges of a partially directed graph into a DAG, so it can be fitted
	 * and scored. It tries Dor and Tarsi's (1992) algorithm first: repeatedly take a node with no
	 * outgoing arc whose undirected neighbours are adjacent to all its other neighbours, point its
	 * undirected edges at it, and remove it. If that gets stuck (the input has no consistent
	 * extension), the edges are oriented along a topological order of the arcs instead.
	 * 
	 * @return the extension, or null if the arcs alone already form a cycle.
	 */
	public static Extension extend(Dag pdag) {
		int n = pdag.size();
		Pdag g = asPdag(pdag);
		// a topological order of the directed part, or null
		int[] order = directedOrder(g);
		if (order == null) {
			return null;
		}
		Dag result = new Dag(pdag.getNames());
		boolean[] removed = new boolean[n];
		boolean consistent = true;
		for (int step = 0; step < n && consistent; step++) {
			int sink = -1;
			for (int x = 0; x < n && sink < 0; x++) {
				if (!removed[x] && isRemovableSink(g, x, removed)) {
					sink = x;
				}
			}
			if (sink < 0) {
				consistent = false;
				break;
			}
			for (int y = 0; y < n; y++) {
				if (removed[y] || y == sink) {
					continue;
				}
				if (g.directed[y][sink] || g.undirected[y][sink]) {
					result.addArc(y, sink);
				}
			}
			removed[sink] = true;
		}
		if (consistent) {
			return new Extension(result, true);
		}
		// fallback: arcs as given, edges from earlier to later in the order
		int[] rank = new int[n];
		for (int k = 0; k < n; k++) {
			rank[order[k]] = k;
		}
		Dag fallback = new Dag(pdag.getNames());
		for (int a = 0; a < n; a++) {
			for (int b = 0; b < n; b++) {
				if (g.directed[a][b] || (g.undirected[a][b] && rank[a] < rank[b])) {
					fallback.addArc(a, b);
				}
			}
		}
		return new Extension(fallback, false);
	}

	/** Dor and Tarsi's condition for x among the nodes not yet removed. */
	private static boolean isRemovableSink(Pdag g, int x, boolean[] removed) {
		int n = g.size();
		for (int y = 0; y < n; y++) {
			if (!removed[y] && g.directed[x][y]) {
				return false; // x has an outgoing arc
			}
		}
		for (int y = 0; y < n; y++) {
			if (removed[y] || !g.undirected[x][y]) {
				continue;
			}
			for (int z = 0; z < n; z++) {
				if (z != y && !removed[z] && z != x && g.adjacent(x, z) && !g.adjacent(y, z)) {
					return false;
				}
			}
		}
		return true;
	}

	/** @return a topological order of the arcs of g (undirected edges ignored), or null. */
	private static int[] directedOrder(Pdag g) {
		int n = g.size();
		Dag directed = new Dag(names(n));
		for (int a = 0; a < n; a++) {
			for (int b = 0; b < n; b++) {
				if (g.directed[a][b]) {
					directed.addArc(a, b);
				}
			}
		}
		return directed.topologicalOrder();
	}

	private static String[] names(int n) {
		String[] ret = new String[n];
		for (int i = 0; i < n; i++) {
			ret[i] = "v" + i;
		}
		return ret;
	}

	/**
	 * The CPDAG (completed partially directed graph, or essential graph) of a DAG: its skeleton,
	 * with the arcs of every v-structure a-&gt;b&lt;-c (a, c not adjacent) directed, and then the
	 * arcs those force, by Meek's rules 1 to 3 applied until nothing changes (Meek 1995 shows that
	 * these rules complete the pattern of a DAG).
	 *
	 * @param dag an acyclic graph.
	 */
	public static Pdag cpdag(Dag dag) {
		int n = dag.size();
		Pdag g = new Pdag(n);
		for (int[] a : dag.arcs()) {
			g.undirected[a[0]][a[1]] = g.undirected[a[1]][a[0]] = true;
		}
		// v-structures
		for (int b = 0; b < n; b++) {
			int[] parents = dag.parents(b);
			for (int i = 0; i < parents.length; i++) {
				for (int j = i + 1; j < parents.length; j++) {
					if (!dag.adjacent(parents[i], parents[j])) {
						g.orient(parents[i], b);
						g.orient(parents[j], b);
					}
				}
			}
		}
		// Meek's rules
		boolean changed = true;
		while (changed) {
			changed = false;
			for (int b = 0; b < n; b++) {
				for (int c = 0; c < n; c++) {
					if (!g.undirected[b][c]) {
						continue;
					}
					if (rule1(g, b, c) || rule2(g, b, c) || rule3(g, b, c)) {
						g.orient(b, c);
						changed = true;
					}
				}
			}
		}
		return g;
	}

	/** Rule 1: a-&gt;b, b-c and a, c not adjacent: orient b-&gt;c (else a new v-structure). */
	private static boolean rule1(Pdag g, int b, int c) {
		for (int a = 0; a < g.size(); a++) {
			if (a != c && g.directed[a][b] && !g.adjacent(a, c)) {
				return true;
			}
		}
		return false;
	}

	/** Rule 2: b-&gt;a-&gt;c and b-c: orient b-&gt;c (else a cycle). */
	private static boolean rule2(Pdag g, int b, int c) {
		for (int a = 0; a < g.size(); a++) {
			if (g.directed[b][a] && g.directed[a][c]) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Rule 3: b-x, b-y, x-&gt;c, y-&gt;c, x and y not adjacent, and b-c: orient b-&gt;c.
	 */
	private static boolean rule3(Pdag g, int b, int c) {
		int n = g.size();
		for (int x = 0; x < n; x++) {
			if (!(g.undirected[b][x] && g.directed[x][c])) {
				continue;
			}
			for (int y = x + 1; y < n; y++) {
				if (g.undirected[b][y] && g.directed[y][c] && !g.adjacent(x, y)) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return the number of node pairs whose connection differs between the two graphs. */
	public static int shd(Pdag truth, Pdag learned) {
		check(truth.size(), learned.size());
		int count = 0;
		for (int a = 0; a < truth.size(); a++) {
			for (int b = a + 1; b < truth.size(); b++) {
				if (truth.kind(a, b) != learned.kind(a, b)) {
					count++;
				}
			}
		}
		return count;
	}

	/** @return the SHD between two DAGs (a reversed arc counts 1). */
	public static int shd(Dag truth, Dag learned) {
		return shd(asPdag(truth), asPdag(learned));
	}

	/** @return the SHD between the CPDAGs of two DAGs. */
	public static int shdCpdag(Dag truth, Dag learned) {
		return shd(cpdag(truth), cpdag(learned));
	}

	/**
	 * @return the share of the learned adjacencies that are true adjacencies; 1 if nothing was
	 *         learned (no false claims; recall shows the loss).
	 */
	public static double skeletonPrecision(Dag truth, Dag learned) {
		int[] counts = skeletonCounts(truth, learned);
		return counts[1] == 0 ? 1 : (double) counts[0] / counts[1];
	}

	/** @return the number of adjacent pairs (an undirected edge counts once). */
	public static int adjacencyCount(Dag graph) {
		int count = 0;
		for (int a = 0; a < graph.size(); a++) {
			for (int b = a + 1; b < graph.size(); b++) {
				if (graph.adjacent(a, b)) {
					count++;
				}
			}
		}
		return count;
	}

	/** @return the share of the true adjacencies that were learned; 1 if there are none. */
	public static double skeletonRecall(Dag truth, Dag learned) {
		int[] counts = skeletonCounts(truth, learned);
		return counts[2] == 0 ? 1 : (double) counts[0] / counts[2];
	}

	/** @return {true positives, learned adjacencies, true adjacencies}. */
	private static int[] skeletonCounts(Dag truth, Dag learned) {
		check(truth.size(), learned.size());
		int both = 0, inLearned = 0, inTruth = 0;
		for (int a = 0; a < truth.size(); a++) {
			for (int b = a + 1; b < truth.size(); b++) {
				boolean t = truth.adjacent(a, b), l = learned.adjacent(a, b);
				if (t) {
					inTruth++;
				}
				if (l) {
					inLearned++;
				}
				if (t && l) {
					both++;
				}
			}
		}
		return new int[] { both, inLearned, inTruth };
	}

	private static void check(int a, int b) {
		if (a != b) {
			throw new IllegalArgumentException("graphs of " + a + " and " + b + " nodes");
		}
	}
}
