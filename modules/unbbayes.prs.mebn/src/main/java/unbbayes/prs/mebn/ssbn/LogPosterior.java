package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The posterior of one node, summed out in natural logarithms on the engine's own junction tree (#2712). Findings of any probability fit, in any
 * order. The core's tables are floats, and even a pass in doubles that divides each table by its largest cell loses a state once findings push it
 * out of a double's range, although later findings would bring it back: the answer still sums to one and is wrong (#2926). In logarithms only a
 * true zero is a zero.
 *
 * <p>This class only calculates. It uses nothing but core classes, so that the MEBN plug-in can take it over (#2926); limits, warnings and messages
 * belong to the caller. The network is read, never changed.
 *
 * <p>Method: each clique starts as 1, is multiplied by the conditional tables of its associated nodes (their float values widened) and by an indicator
 * for each observed node; then every clique, leaves first, sends its table, summed down to the nodes it shares with its parent, towards a clique that
 * holds the queried node. No table is larger than a clique.
 */
final class LogPosterior {

	/** The posterior in the node's state order; all NaN when the findings are impossible. */
	final double[] posterior;
	/** The natural logarithm of the probability of the findings; minus infinity when they are impossible. */
	final double logWeight;

	private LogPosterior(double[] posterior, double logWeight) {
		this.posterior = posterior;
		this.logWeight = logWeight;
	}

	/**
	 * @param net a compiled network, with its findings entered
	 * @param query one of its nodes
	 * @throws IllegalStateException when the pass can't run: no junction tree, soft evidence (a likelihood), a clique too large for an array, or a node
	 *         whose table isn't in exactly one clique
	 */
	static LogPosterior of(ProbabilisticNetwork net, ProbabilisticNode query) {
		return of(net, query, java.util.Collections.<Node>emptySet());
	}

	/**
	 * As {@link #of(ProbabilisticNetwork, ProbabilisticNode)}, for a network that may have findings of the kind "not this state".
	 *
	 * @param negative the nodes whose finding rules out its state instead of the others
	 */
	static LogPosterior of(ProbabilisticNetwork net, ProbabilisticNode query, Set<Node> negative) {
		if (net.getJunctionTree() == null) {
			throw new IllegalStateException("the network has no junction tree");
		}
		List<Node> nodes = net.getNodes();
		Map<Node, Integer> id = new HashMap<Node, Integer>();
		for (int i = 0; i < nodes.size(); i++) {
			id.put(nodes.get(i), i);
		}
		List<Clique> cliques = net.getJunctionTree().getCliques();
		Map<Clique, Table> table = new HashMap<Clique, Table>();
		Map<Node, Integer> placed = new HashMap<Node, Integer>();
		Clique root = null;
		for (Clique c : cliques) {
			List<Node> vars = c.getNodes();
			int[] ids = new int[vars.size()], card = new int[vars.size()];
			for (int i = 0; i < ids.length; i++) {
				ids[i] = id.get(vars.get(i));
				card[i] = vars.get(i).getStatesSize();
			}
			Table t = new Table(ids, card); // all zeros: the logarithm of 1
			for (Node n : c.getAssociatedProbabilisticNodes()) {
				t.multiply(conditional(((ProbabilisticNode) n).getProbabilityFunction(), id));
				placed.merge(n, 1, Integer::sum);
			}
			table.put(c, t);
			if (root == null && vars.contains(query)) {
				root = c;
			}
		}
		if (root == null) {
			throw new IllegalStateException("no clique holds " + query.getName());
		}
		for (Node n : nodes) {
			if (!(n instanceof ProbabilisticNode)) {
				continue;
			}
			ProbabilisticNode p = (ProbabilisticNode) n;
			// every table must have been multiplied in exactly once, or the answer is not the network's
			if (!Integer.valueOf(1).equals(placed.get(n))) {
				throw new IllegalStateException("the table of " + n.getName() + " is in " + (placed.containsKey(n) ? placed.get(n) : 0)
						+ " cliques of the junction tree, not exactly one");
			}
			if (p.hasLikelihood()) {
				throw new IllegalStateException("soft evidence on " + n.getName());
			}
			if (p.hasEvidence()) {
				Table observed = new Table(new int[] { id.get(n) }, new int[] { n.getStatesSize() });
				boolean not = negative.contains(n);
				Arrays.fill(observed.x, not ? 0 : Double.NEGATIVE_INFINITY);
				observed.x[p.getEvidence()] = not ? Double.NEGATIVE_INFINITY : 0;
				for (Clique c : cliques) {
					if (c.getNodes().contains(n)) {
						table.get(c).multiply(observed);
						break;
					}
				}
			}
		}
		collect(root, cliques, table);
		double[] logs = table.get(root).sumTo(java.util.Collections.singleton(id.get(query))).x;
		double weight = logSum(logs);
		double[] posterior = new double[logs.length];
		for (int i = 0; i < posterior.length; i++) {
			posterior[i] = weight == Double.NEGATIVE_INFINITY ? Double.NaN : Math.exp(logs[i] - weight);
		}
		return new LogPosterior(posterior, weight);
	}

	/** Sends every clique's message towards {@code root}, leaves first; iterative, since the tree can be deep. */
	private static void collect(Clique root, List<Clique> cliques, Map<Clique, Table> table) {
		Map<Clique, List<Clique>> neighbours = new HashMap<Clique, List<Clique>>();
		for (Clique c : cliques) {
			neighbours.put(c, new ArrayList<Clique>());
		}
		for (Clique c : cliques) {
			if (c.getParent() != null) {
				neighbours.get(c).add(c.getParent());
				neighbours.get(c.getParent()).add(c);
			}
		}
		Map<Clique, Clique> towards = new HashMap<Clique, Clique>(); // the next clique on the way to the root
		List<Clique> order = new ArrayList<Clique>();
		List<Clique> starts = new ArrayList<Clique>(cliques);
		starts.add(0, root);
		for (Clique start : starts) { // a part of the network that isn't linked to the root's sends it only its weight
			if (!towards.containsKey(start)) {
				towards.put(start, start == root ? null : root);
				order.add(start);
				for (int i = order.size() - 1; i < order.size(); i++) {
					for (Clique n : neighbours.get(order.get(i))) {
						if (!towards.containsKey(n)) {
							towards.put(n, order.get(i));
							order.add(n);
						}
					}
				}
			}
		}
		for (int i = order.size() - 1; i > 0; i--) {
			Table to = table.get(towards.get(order.get(i)));
			Set<Integer> shared = new HashSet<Integer>();
			for (int v : to.ids) {
				shared.add(v);
			}
			to.multiply(table.remove(order.get(i)).sumTo(shared)); // the sent table is no longer needed
		}
	}

	/** A node's conditional table over its own variables. */
	private static Table conditional(PotentialTable t, Map<Node, Integer> id) {
		int n = t.variableCount();
		int[] ids = new int[n], card = new int[n];
		for (int i = 0; i < n; i++) {
			Node v = (Node) t.getVariableAt(i);
			ids[i] = id.get(v);
			card[i] = v.getStatesSize();
		}
		Table r = new Table(ids, card);
		// the core's first variable changes fastest, this table's first one slowest: count the coordinates along (#3628)
		int[] stride = new int[n], coord = new int[n];
		for (int d = n - 1, s = 1; d >= 0; s *= card[d--]) {
			stride[d] = s;
		}
		float value = 1; // neighbouring cells often hold the same number, whose logarithm is then known
		double log = 0;
		for (int lin = 0, at = 0; lin < r.x.length; lin++) {
			float v = t.getValue(lin);
			if (v != value) {
				value = v;
				log = Math.log(v);
			}
			r.x[at] = log;
			for (int d = 0; d < n; d++) {
				at += stride[d];
				if (++coord[d] < card[d]) {
					break;
				}
				at -= stride[d] * card[d];
				coord[d] = 0;
			}
		}
		return r;
	}

	/** The logarithm of the sum of the numbers whose logarithms are {@code logs}. */
	private static double logSum(double[] logs) {
		double max = Double.NEGATIVE_INFINITY;
		for (double d : logs) {
			max = Math.max(max, d);
		}
		if (max == Double.NEGATIVE_INFINITY) {
			return max;
		}
		double sum = 0;
		for (double d : logs) {
			sum += Math.exp(d - max);
		}
		return max + Math.log(sum);
	}

	/** A dense table of logarithms over the variables {@code ids}, with cardinalities {@code card}; the first variable changes slowest. */
	private static final class Table {
		final int[] ids;
		final int[] card;
		final double[] x;

		Table(int[] ids, int[] card) {
			this.ids = ids;
			this.card = card;
			long n = 1;
			for (int c : card) {
				n *= c;
				if (n > Integer.MAX_VALUE - 8) {
					throw new IllegalStateException("a clique with at least " + n + " cells does not fit in one array");
				}
			}
			this.x = new double[(int) n];
		}

		/** How far the index into {@code part}, whose variables are all in this table, moves when each variable of this table moves by one. */
		private int[] steps(Table part) {
			int[] step = new int[ids.length];
			int stride = 1;
			for (int i = part.ids.length - 1; i >= 0; i--) {
				int at = -1;
				for (int j = 0; j < ids.length; j++) {
					if (ids[j] == part.ids[i]) {
						at = j;
					}
				}
				if (at < 0) {
					throw new IllegalStateException("variable " + part.ids[i] + " is not in the table");
				}
				step[at] = stride;
				stride *= part.card[i];
			}
			return step;
		}

		/** How many cells a row has: the last variable's states, whose cells are next to each other. */
		private int rowLength() {
			return ids.length == 0 ? 1 : card[ids.length - 1];
		}

		/** Moves {@code coord} to this table's next row; returns the new index into the part whose {@link #steps} are given. */
		private int nextRow(int[] coord, int[] step, int offset) {
			for (int d = ids.length - 2; d >= 0; d--) {
				coord[d]++;
				offset += step[d];
				if (coord[d] < card[d]) {
					break;
				}
				offset -= step[d] * card[d];
				coord[d] = 0;
			}
			return offset;
		}

		/** Multiplies the numbers of {@code part} into this table: adds the logarithms. */
		void multiply(Table part) {
			int[] step = steps(part), coord = new int[ids.length];
			int row = rowLength(), inRow = ids.length == 0 ? 0 : step[ids.length - 1], offset = 0;
			for (int lin = 0; lin < x.length; offset = nextRow(coord, step, offset)) {
				for (int i = 0, at = offset; i < row; i++, at += inRow) {
					x[lin++] += part.x[at];
				}
			}
		}

		/** Sums this table's numbers down to the variables in {@code keep}, each sum relative to its largest term. */
		Table sumTo(Set<Integer> keep) {
			int[] keptIds = new int[ids.length], keptCard = new int[ids.length];
			int k = 0;
			for (int i = 0; i < ids.length; i++) {
				if (keep.contains(ids[i])) {
					keptIds[k] = ids[i];
					keptCard[k++] = card[i];
				}
			}
			Table r = new Table(Arrays.copyOf(keptIds, k), Arrays.copyOf(keptCard, k));
			int[] step = steps(r), coord = new int[ids.length];
			double[] max = new double[r.x.length];
			Arrays.fill(max, Double.NEGATIVE_INFINITY);
			int row = rowLength(), inRow = ids.length == 0 ? 0 : step[ids.length - 1], offset = 0;
			for (int lin = 0; lin < x.length; offset = nextRow(coord, step, offset)) {
				for (int i = 0, at = offset; i < row; i++, at += inRow) {
					max[at] = Math.max(max[at], x[lin++]);
				}
			}
			offset = 0;
			Arrays.fill(coord, 0);
			for (int lin = 0; lin < x.length; offset = nextRow(coord, step, offset)) {
				for (int i = 0, at = offset; i < row; i++, at += inRow) {
					double log = x[lin++];
					if (log == max[at]) {
						r.x[at] += log == Double.NEGATIVE_INFINITY ? 0 : 1; // the largest term itself: no exponential needed
					} else if (log != Double.NEGATIVE_INFINITY) { // a true zero adds nothing
						r.x[at] += Math.exp(log - max[at]);
					}
				}
			}
			for (int i = 0; i < r.x.length; i++) {
				r.x[i] = Math.log(r.x[i]) + max[i]; // stays minus infinity where every term is a true zero
			}
			return r;
		}
	}
}
