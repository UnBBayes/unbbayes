package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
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
 * The optional, labelled double-precision posterior of {@link HeadlessMebn} (#358, the research lead's point 2): the same
 * method as the learning module's {@code DoublePass} (#2391, R43 of #2076), copied here because the MEBN module cannot depend
 * on the learning module. If the two are merged into the core later, this copy goes.
 *
 * <p>Original description:</p>
 *
 * R43 (#2076): the posterior of one node in double precision, on the engine's own junction tree. The core keeps its tables as float32, and the
 * count chains of the hub form multiply many of them, so the float32 posterior of a query can sit a few float steps (2^-24) from the learner's
 * while the same network answered in double is within 1e-8 of it. This pass takes the network that the engine built and compiled (its cliques, the
 * tree between them, the nodes it associated with each clique) and sums it out in double, so no table is larger than a clique and nothing in the
 * core changes. It is a record beside the float32 posterior, never a replacement.
 *
 * <p>Method: each clique starts as 1 (double), is multiplied by the conditional tables of its associated nodes (their float32 values widened,
 * no other rounding) and by an indicator for each observed node, then the tree is collected towards a clique that holds the queried node: every
 * other clique sends its table, summed down to the nodes it shares with its parent, to the parent. The queried node's marginal is the result,
 * normalised.
 */
final class DoublePosterior {

	private DoublePosterior() {
	}

	/** A dense table over the variables {@code ids}, with cardinalities {@code card}; row-major, the first variable changes slowest. */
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
			}
			if (n > Integer.MAX_VALUE - 8) {
				throw new IllegalStateException("a clique with " + n + " cells does not fit in one array");
			}
			this.x = new double[(int) n];
		}

		int[] strides() {
			int[] s = new int[ids.length];
			int m = 1;
			for (int d = ids.length - 1; d >= 0; d--) {
				s[d] = m;
				m *= card[d];
			}
			return s;
		}
	}

	/** The position of each id of {@code part} in {@code whole}, which must have them all. */
	private static int[] positions(Table whole, int[] partIds) {
		int[] p = new int[partIds.length];
		for (int i = 0; i < partIds.length; i++) {
			p[i] = -1;
			for (int j = 0; j < whole.ids.length; j++) {
				if (whole.ids[j] == partIds[i]) {
					p[i] = j;
				}
			}
			if (p[i] < 0) {
				throw new IllegalStateException("variable " + partIds[i] + " is not in the table");
			}
		}
		return p;
	}

	/** {@code a *= b}, where the variables of {@code b} are among those of {@code a}. */
	private static void timesInto(Table a, Table b) {
		int[] pos = positions(a, b.ids);
		int[] sb = b.strides();
		int n = a.ids.length;
		int[] coord = new int[n];
		int offset = 0; // the index into b of the current coordinate of a
		int[] step = new int[n]; // how much the index into b moves when coordinate d of a moves by one
		for (int i = 0; i < pos.length; i++) {
			step[pos[i]] = sb[i];
		}
		for (int lin = 0; lin < a.x.length; lin++) {
			a.x[lin] *= b.x[offset];
			for (int d = n - 1; d >= 0; d--) { // odometer
				coord[d]++;
				offset += step[d];
				if (coord[d] < a.card[d]) {
					break;
				}
				offset -= step[d] * a.card[d];
				coord[d] = 0;
			}
		}
	}

	/** {@code a} summed down to the variables {@code keep} (in {@code a}'s order). */
	private static Table sumTo(Table a, Set<Integer> keep) {
		List<Integer> k = new ArrayList<Integer>();
		for (int i = 0; i < a.ids.length; i++) {
			if (keep.contains(a.ids[i])) {
				k.add(i);
			}
		}
		int[] ids = new int[k.size()], card = new int[k.size()];
		for (int i = 0; i < ids.length; i++) {
			ids[i] = a.ids[k.get(i)];
			card[i] = a.card[k.get(i)];
		}
		Table r = new Table(ids, card);
		int[] sr = r.strides();
		int n = a.ids.length;
		int[] step = new int[n];
		for (int i = 0; i < ids.length; i++) {
			step[k.get(i)] = sr[i];
		}
		int[] coord = new int[n];
		int offset = 0;
		for (int lin = 0; lin < a.x.length; lin++) {
			r.x[offset] += a.x[lin];
			for (int d = n - 1; d >= 0; d--) {
				coord[d]++;
				offset += step[d];
				if (coord[d] < a.card[d]) {
					break;
				}
				offset -= step[d] * a.card[d];
				coord[d] = 0;
			}
		}
		return r;
	}

	/** A node's conditional table, widened to double, over its own variables in the table's order. */
	private static Table cpt(PotentialTable t, Map<Node, Integer> id) {
		int n = t.variableCount();
		int[] ids = new int[n], card = new int[n];
		for (int i = 0; i < n; i++) {
			Node v = (Node) t.getVariableAt(i);
			ids[i] = id.get(v);
			card[i] = v.getStatesSize();
		}
		Table r = new Table(ids, card);
		int[] coord = new int[n];
		for (int lin = 0; lin < r.x.length; lin++) {
			coord = t.getMultidimensionalCoord(lin, coord);
			int p = 0, m = 1;
			for (int d = n - 1; d >= 0; d--) {
				p += coord[d] * m;
				m *= card[d];
			}
			r.x[p] = t.getValue(lin);
		}
		return r;
	}

	/**
	 * The marginal of {@code query} given the evidence of the network, in double, on its junction tree.
	 *
	 * @throws IllegalStateException when the network has no junction tree, or has soft evidence (a likelihood), which this pass does not read
	 */
	static double[] marginal(ProbabilisticNetwork net, ProbabilisticNode query) {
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
		Set<Node> observed = new HashSet<Node>();
		for (Node n : nodes) {
			if (n instanceof ProbabilisticNode) {
				ProbabilisticNode p = (ProbabilisticNode) n;
				if (p.hasLikelihood()) {
					throw new IllegalStateException("soft evidence on " + n.getName());
				}
				if (p.hasEvidence()) {
					observed.add(n);
				}
			}
		}
		for (Clique c : cliques) {
			List<Node> vars = c.getNodes();
			int[] ids = new int[vars.size()], card = new int[vars.size()];
			for (int i = 0; i < ids.length; i++) {
				ids[i] = id.get(vars.get(i));
				card[i] = vars.get(i).getStatesSize();
			}
			Table t = new Table(ids, card);
			java.util.Arrays.fill(t.x, 1.0);
			table.put(c, t);
		}
		Map<Node, Integer> placed = new HashMap<Node, Integer>();
		for (Clique c : cliques) {
			for (Node n : c.getAssociatedProbabilisticNodes()) {
				timesInto(table.get(c), cpt(((ProbabilisticNode) n).getProbabilityFunction(), id));
				placed.merge(n, 1, Integer::sum);
			}
		}
		// every probabilistic node's table must have been multiplied in exactly once, or the answer is not the network's
		for (Node n : nodes) {
			if (n instanceof ProbabilisticNode && !Integer.valueOf(1).equals(placed.get(n))) {
				throw new IllegalStateException("the table of " + n.getName() + " is in " + (placed.containsKey(n) ? placed.get(n) : 0)
						+ " cliques of the junction tree, not exactly one");
			}
		}
		for (Node n : observed) {
			boolean done = false;
			for (Clique c : cliques) {
				if (!done && c.getNodes().contains(n)) {
					Table ind = new Table(new int[] { id.get(n) }, new int[] { n.getStatesSize() });
					ind.x[((ProbabilisticNode) n).getEvidence()] = 1.0;
					timesInto(table.get(c), ind);
					done = true;
				}
			}
		}
		Clique root = null;
		for (Clique c : cliques) {
			if (root == null && c.getNodes().contains(query)) {
				root = c;
			}
		}
		if (root == null) {
			throw new IllegalStateException("no clique holds " + query.getName());
		}
		// collect towards the root, which is the clique that holds the query: the undirected tree of the engine (parent and children)
		Map<Clique, List<Clique>> adj = new HashMap<Clique, List<Clique>>();
		for (Clique c : cliques) {
			adj.put(c, new ArrayList<Clique>());
		}
		for (Clique c : cliques) {
			if (c.getParent() != null) {
				adj.get(c).add(c.getParent());
				adj.get(c.getParent()).add(c);
			}
		}
		collect(root, null, adj, table);
		Table r = table.get(root);
		Table m = sumTo(r, java.util.Collections.singleton(id.get(query)));
		double z = 0;
		for (double d : m.x) {
			z += d;
		}
		double[] out = new double[m.x.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = m.x[i] / z;
		}
		return out;
	}

	private static void collect(Clique c, Clique from, Map<Clique, List<Clique>> adj, Map<Clique, Table> table) {
		// iterative post-order: the tree can be deep
		List<Clique[]> stack = new ArrayList<Clique[]>();
		List<Clique> order = new ArrayList<Clique>();
		stack.add(new Clique[] { c, null });
		while (!stack.isEmpty()) {
			Clique[] top = stack.remove(stack.size() - 1);
			order.add(top[0]);
			for (Clique n : adj.get(top[0])) {
				if (n != top[1]) {
					stack.add(new Clique[] { n, top[0] });
				}
			}
		}
		Map<Clique, Clique> parent = new HashMap<Clique, Clique>();
		parent.put(c, from);
		for (Clique x : order) {
			for (Clique n : adj.get(x)) {
				if (!parent.containsKey(n)) {
					parent.put(n, x);
				}
			}
		}
		for (int i = order.size() - 1; i > 0; i--) { // leaves first, the root (order[0]) last
			Clique x = order.get(i), p = parent.get(x);
			Set<Integer> shared = new HashSet<Integer>();
			for (int v : table.get(p).ids) {
				shared.add(v);
			}
			Table msg = sumTo(table.get(x), shared);
			rescale(msg);
			timesInto(table.get(p), msg);
			rescale(table.get(p)); // a clique that receives many messages favouring different states would underflow too
			table.remove(x); // its table is no longer needed
		}
	}

	/**
	 * Divides a message, or a clique's table after a message is multiplied in, by its largest cell (#2792). The posterior does not change, since it is normalised at the end, but the
	 * product of many small messages no longer underflows double: the probability of the evidence can be far below 1e-308 and
	 * the answer is still exact. So a message that is zero everywhere is a true zero (impossible evidence), not underflow.
	 */
	static void rescale(Table t) {
		double max = 0;
		for (double d : t.x) {
			if (d > max) {
				max = d;
			}
		}
		if (max > 0 && max != 1.0 && !Double.isInfinite(max)) {
			for (int i = 0; i < t.x.length; i++) {
				t.x[i] /= max;
			}
		}
	}
}
