package unbbayes.learning.mebn.sample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Draws one world from a ground network by forward (ancestral) sampling (#1911, slice 2).
 * <p>
 * Nodes are visited parents first; each node's state is drawn from its row of the table given its parents' drawn states. The table is the one
 * UnBBayes filled in while grounding ({@link Grounder}), so the data follow the engine's semantics. A given relation is data, not something to
 * sample: its node keeps the population's value ({@link Grounder#givenStates}). The grounding does not enter the population's findings as
 * evidence (no junction tree is compiled), so they are passed here by name; a node with evidence keeps its evidence too.
 * <p>
 * A kept node (given or with evidence) must have only kept parents. Keeping the value of a node whose parent is drawn would cut it from its
 * parents: the world would follow do() (intervention) semantics instead of P(world | given), and the node's own table would generate no data,
 * so learn-back would score that table against nothing. Such a node is refused, by name (reviewer and TL on #2608).
 * <p>
 * Evidence that leaves more than one state open ("not this state", or a number for each state) is refused too, by name (#4288). The node would
 * have to be drawn among the open states and the world weighted, and a world here has no weight. So is a finding that a propagation showed to be
 * impossible, because there is no such world. The networks of {@link Grounder} have no
 * evidence at all, so only a program that enters evidence itself can meet this.
 * <p>
 * The draw is reproducible: the visiting order depends only on the network (ties go by node name), and every random number comes from the
 * {@link Random} given, one per sampled node in that order (a kept node draws none).
 */
public final class ForwardSampler {

	/** A row whose cells sum to less than this is refused, since it has no distribution to draw from. */
	static final double MIN_ROW_SUM = 1e-9;

	private ForwardSampler() {
	}

	/**
	 * The nodes of {@code net}, every parent before its children. Among the nodes that are ready at the same time the one with the smallest name
	 * goes first, so the order does not depend on how the network stores its nodes.
	 *
	 * @param net the ground network
	 * @return the nodes in a topological order
	 * @throws IllegalArgumentException when the network has a directed cycle
	 */
	static List<Node> order(ProbabilisticNetwork net) {
		Map<Node, Integer> missing = new HashMap<Node, Integer>(); // parents not yet placed
		Map<Node, List<Node>> children = new HashMap<Node, List<Node>>();
		TreeMap<String, Node> ready = new TreeMap<String, Node>();
		for (Node n : net.getNodes()) {
			missing.put(n, n.getParentNodes().size());
			children.put(n, new ArrayList<Node>());
		}
		for (Node n : net.getNodes()) {
			for (INode p : n.getParentNodes()) {
				children.get((Node) p).add(n);
			}
			if (n.getParentNodes().isEmpty()) {
				ready.put(n.getName(), n);
			}
		}
		List<Node> out = new ArrayList<Node>();
		while (!ready.isEmpty()) {
			Node n = ready.pollFirstEntry().getValue();
			out.add(n);
			for (Node c : children.get(n)) {
				int left = missing.get(c) - 1;
				missing.put(c, left);
				if (left == 0) {
					ready.put(c.getName(), c);
				}
			}
		}
		if (out.size() != net.getNodes().size()) {
			throw new IllegalArgumentException("The ground network has a directed cycle; it cannot be sampled forward");
		}
		return out;
	}

	/**
	 * One world: a state for every node of {@code net}.
	 *
	 * @param net   the ground network, with its tables filled in
	 * @param given node name (compared without case) to the state it keeps: the given relations; may be empty
	 * @param rng   the source of randomness; seed it for a reproducible world
	 * @return node name to the name of its drawn state, in the visiting order
	 * @throws IllegalArgumentException when a node is not a probabilistic node, a row of its table has no mass, a given state is not one of its
	 *                                  node's states, a node's evidence isn't one observed state that is possible, or a kept node has a parent that is
	 *                                  drawn
	 */
	public static Map<String, String> sample(ProbabilisticNetwork net, Map<String, String> given, Random rng) {
		Map<String, String> fixed = new HashMap<String, String>();
		for (Map.Entry<String, String> e : given.entrySet()) {
			fixed.put(e.getKey().toUpperCase(), e.getValue()); // PowerLoom upper-cases some instance names, so names are compared without case
		}
		Map<Node, Integer> drawn = new HashMap<Node, Integer>();
		Map<String, String> world = new LinkedHashMap<String, String>();
		for (Node n : order(net)) {
			if (!(n instanceof ProbabilisticNode)) {
				throw new IllegalArgumentException(n.getName() + " is not a probabilistic node and cannot be sampled");
			}
			ProbabilisticNode node = (ProbabilisticNode) n;
			int state;
			String kept = fixed.get(n.getName().toUpperCase());
			requireOneState(node);
			if (kept != null || node.hasEvidence()) {
				requireKeptParents(node, fixed);
			}
			if (kept != null) {
				state = stateIndex(node, kept); // a given relation is data: keep it
			} else if (node.hasEvidence()) {
				state = node.getEvidence(); // a finding is data: keep it
			} else {
				state = draw(node, drawn, rng);
			}
			drawn.put(n, state);
			world.put(n.getName(), n.getStateAt(state));
		}
		return world;
	}

	/**
	 * Refuses evidence other than one observed state: {@link ProbabilisticNode#getEvidence()} is then the excluded state, or just the first one.
	 * An observed state has a marginal above 0, from the finding on and after a propagation. An excluded state has 0, and so has every state when a
	 * propagation showed that the finding is impossible. This is read from the marginals because {@code isNegativeFinding()} came with core
	 * 4.51.1, and the plug-in works from 4.50.0 on.
	 */
	private static void requireOneState(ProbabilisticNode node) {
		if (node.hasEvidence() && (node.hasLikelihood() || !(node.getMarginalAt(node.getEvidence()) > 0))) {
			throw new IllegalArgumentException(node.getName() + " has evidence that isn't one observed state (\"not this state\", a number for each "
					+ "state, or a finding that is impossible in this network): a sampled world can't count it, so it is refused");
		}
	}

	/** Refuses a kept node with a parent that is drawn: keeping it would be an intervention, not a condition (see the class comment). */
	private static void requireKeptParents(ProbabilisticNode node, Map<String, String> fixed) {
		for (INode p : node.getParentNodes()) {
			boolean parentKept = fixed.containsKey(p.getName().toUpperCase()) || (p instanceof ProbabilisticNode && ((ProbabilisticNode) p).hasEvidence());
			if (!parentKept) {
				throw new IllegalArgumentException(node.getName() + " is given or has evidence, but its parent " + p.getName()
						+ " is drawn: keeping it would sample do(" + node.getName() + "), not the world given it, so it is refused");
			}
		}
	}

	/** The index of the state named {@code name} (compared without case) of {@code node}. */
	private static int stateIndex(ProbabilisticNode node, String name) {
		for (int s = 0; s < node.getStatesSize(); s++) {
			if (node.getStateAt(s).equalsIgnoreCase(name)) {
				return s;
			}
		}
		throw new IllegalArgumentException(node.getName() + " has no state " + name + " for its given value");
	}

	/** Draws a state of {@code node} from its table's row for the parents' drawn states. */
	private static int draw(ProbabilisticNode node, Map<Node, Integer> drawn, Random rng) {
		double[] row = tableRow(node, drawn);
		double sum = 0;
		for (double v : row) {
			sum += v;
		}
		if (!(sum >= MIN_ROW_SUM)) {
			throw new IllegalArgumentException(node.getName() + " has a table row with no mass (sum " + sum + ")");
		}
		int states = row.length;
		double u = rng.nextDouble() * sum; // the row is normalised by its sum, so float rounding cannot leave the last state out
		double cumulative = 0;
		for (int s = 0; s < states - 1; s++) {
			cumulative += row[s];
			if (u < cumulative) {
				return s;
			}
		}
		return states - 1;
	}

	/**
	 * The row of {@code node}'s table for the states its parents have in {@code world}, in the node's state order: the distribution the node was
	 * drawn from. The conditionals file of the table writer is made of these rows.
	 *
	 * @param node  a node of the ground network
	 * @param world a world from {@link #sample}: node name to state name
	 * @return the row, as the table stores it (not renormalised)
	 * @throws IllegalArgumentException when a parent of the node has no state in the world
	 */
	public static double[] row(ProbabilisticNode node, Map<String, String> world) {
		Map<Node, Integer> drawn = new HashMap<Node, Integer>();
		for (INode p : node.getParentNodes()) {
			String state = world.get(p.getName());
			if (state == null) {
				throw new IllegalArgumentException(p.getName() + ", a parent of " + node.getName() + ", has no state in the world");
			}
			drawn.put((Node) p, stateIndex((ProbabilisticNode) p, state));
		}
		return tableRow(node, drawn);
	}

	/** The row of {@code node}'s table for the parents' states in {@code drawn}. */
	private static double[] tableRow(ProbabilisticNode node, Map<Node, Integer> drawn) {
		PotentialTable table = node.getProbabilityFunction();
		int[] coord = new int[table.getVariablesSize()];
		int self = -1;
		for (int i = 0; i < coord.length; i++) {
			INode v = table.getVariableAt(i);
			if (v == node) {
				self = i;
			} else {
				Integer s = drawn.get(v);
				if (s == null) {
					throw new IllegalStateException(node.getName() + "'s table names " + v.getName() + ", which has not been drawn");
				}
				coord[i] = s;
			}
		}
		if (self < 0) {
			throw new IllegalArgumentException(node.getName() + "'s table does not contain the node itself");
		}
		double[] row = new double[node.getStatesSize()];
		for (int s = 0; s < row.length; s++) {
			coord[self] = s;
			row[s] = table.getValue(coord);
		}
		return row;
	}

	/**
	 * Several independent worlds from one seed: world {@code k} uses {@code new Random(worldSeed(seed, k))}, so a world does not depend on how
	 * many come before it.
	 *
	 * @param net   the ground network
	 * @param given the given relations, as for {@link #sample(ProbabilisticNetwork, Map, Random)}
	 * @param seed  the run's seed
	 * @param count how many worlds
	 * @return the worlds, in order
	 */
	public static List<Map<String, String>> sample(ProbabilisticNetwork net, Map<String, String> given, long seed, int count) {
		List<Map<String, String>> worlds = new ArrayList<Map<String, String>>();
		for (int k = 0; k < count; k++) {
			worlds.add(sample(net, given, new Random(worldSeed(seed, k))));
		}
		return Collections.unmodifiableList(worlds);
	}

	/**
	 * The seed of world {@code k}: SplitMix64's finaliser of {@code seed + (k + 1) * golden gamma}. Seeding {@link Random} with {@code seed + k}
	 * is wrong: its first draws for nearby seeds are strongly correlated (a fair coin came out at 0.24 over 4,000 worlds), so the seeds are
	 * scrambled first.
	 *
	 * @param seed the run's seed
	 * @param k    the world's index, from 0
	 * @return the world's seed
	 */
	static long worldSeed(long seed, int k) {
		long z = seed + (k + 1L) * 0x9E3779B97F4A7C15L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}
}
