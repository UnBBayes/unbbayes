package unbbayes.simulation.sampling;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Several independent block-Gibbs chains over a Bayesian network with hard evidence, with convergence
 * diagnostics (issues #550 and #675). {@link GibbsSampling} uses it when it runs more than one chain.
 * <p>
 * <b>Why.</b> One single-site chain started from one likelihood-weighting sample is wrong on networks with
 * deterministic nodes: it cannot leave the region where it started (Asia, #550: P(L | X = yes) = 0 %).
 * Weighting the starts by likelihood (#556) fixes that only when the evidence is likely enough a priori; on
 * the MEBN Starship situation a few starts carried all the weight. This class does not weight anything:
 * <ol>
 * <li><b>Consistent starts.</b> Each chain starts from a state that agrees with the evidence, found by a
 * randomised search with constraint propagation ({@link #drawStart(int[])}): nodes are drawn in sampling
 * order from their tables, restricted to the states that can still be completed consistently with every
 * family of nodes with evidence. The chains start in different places, which the diagnostics need.</li>
 * <li><b>Block moves.</b> Each step draws a node <em>together with</em> its block from their joint
 * distribution given everything else (see {@link #buildBlocks()}): its children without evidence, and the
 * other parents of its children with evidence. A deterministic child (an OR, say) then changes with its
 * parent, and parents tied by evidence change together, so the chain can cross the states single-site Gibbs
 * cannot.</li>
 * <li><b>Rao-Blackwellised estimates.</b> The estimate of a node's distribution averages, over the steps,
 * its distribution given the rest (summed over the block's other nodes), not the sampled states.</li>
 * <li><b>Diagnostics.</b> The first half of every chain is burn-in. The rest is cut into batches; their
 * spread gives the standard error of every estimate, and the split R-hat of Gelman and Rubin
 * ({@link #getLargestRHat()}) compares the chains: near 1 when they agree, larger when they are stuck in
 * different places.</li>
 * </ol>
 */
class GibbsChains {

	/** The largest number of joint states of a block (a node and its children without evidence). */
	static final int MAX_BLOCK_STATES = 1024;

	/** How many batches a chain keeps before pairs are merged into batches twice as long. */
	static final int MAX_BATCHES = 64;

	/** Node visits of the start search before it begins again from the first node. */
	static final int MAX_SEARCH_STEPS = 100000;

	/** How many times the start search begins again before it gives up. */
	static final int MAX_SEARCH_RESTARTS = 100;

	// ---- the network, in sampling order ----

	/** Number of nodes. */
	private final int n;
	/** Number of states of each node. */
	private final int[] states;
	/** Table of each node, values in the {@link PotentialTable} layout. */
	private final double[][] cpt;
	/** Family of each node (the node and its parents, in table order), as indexes in sampling order. */
	private final int[][] family;
	/** Linear-index factor of each family member in the node's table. */
	private final int[][] factor;
	/** Evidence state of each node; -1 if none. Evidence that leaves states open doesn't count here: see {@link #strengths}. */
	private final int[] evidence;
	/** What the evidence multiplies each state by, already in {@link #cpt}; null if none. See {@link GibbsSampling#getStrengths(TreeVariable)}. */
	private final double[][] strengths;
	/** Children of each node, as indexes. */
	private final int[][] children;
	/** Nodes without evidence, in sampling order: the ones the chains move. */
	private final int[] free;
	/** Offset of each free node's states in an estimate vector; -1 for evidence nodes. */
	private final int[] offset;
	/** Length of an estimate vector: the states of every free node. */
	private final int dimension;

	// ---- blocks ----

	/** Per free node (index in {@link #free}): the block, the node first. */
	private int[][] blockNodes;
	/** Per free node: the tables that depend on the block (the block's families and its children's). */
	private int[][] blockTables;
	/** Per free node, per block member, per table of the block: the member's factor in that table (0 if absent). */
	private int[][][] blockStrides;
	/**
	 * Per block and odometer digit k: the first position in the block's tables whose family holds one of the block's
	 * members 0 to k. When digit k moves (and the lower ones go back to 0), the tables before that position keep their
	 * values, so their product is reused (#2745).
	 */
	private int[][] blockFirstChanged;
	/** Per block and odometer digit k: the positions of the tables whose family holds member k (non-zero stride). */
	private int[][][] blockMoved;

	private final Random random;

	// ---- chains ----

	/** Current state of each chain. */
	private final int[][] chainState;
	/** Per chain, batch sums of the estimate vectors and of their squares, [batch][dimension]. */
	private final double[][][] batchSums, batchSquares;
	/** Sweeps per batch (the same for every chain), completed batches, and sweeps in the current batch. */
	private int batchSize = 1, batches = 0, sweepsInBatch = 0;
	/** Sweeps done by each chain. */
	private int sweeps = 0;

	/**
	 * Builds the chains' view of a network.
	 * @param queue the nodes in sampling order (parents before children), as {@link ProbabilisticNode}s
	 * @param chains number of chains, at least 1
	 * @param random the generator of every draw
	 */
	GibbsChains(List<Node> queue, int chains, Random random) {
		this.random = random;
		n = queue.size();
		states = new int[n];
		cpt = new double[n][];
		family = new int[n][];
		factor = new int[n][];
		evidence = new int[n];
		strengths = new double[n][];
		Map<INode, Integer> index = new IdentityHashMap<INode, Integer>();
		Map<String, Integer> indexByName = new java.util.HashMap<String, Integer>();
		for (int i = 0; i < n; i++) {
			index.put(queue.get(i), i);
			indexByName.put(queue.get(i).getName(), i);
		}
		List<List<Integer>> childLists = new ArrayList<List<Integer>>();
		for (int i = 0; i < n; i++) {
			childLists.add(new ArrayList<Integer>());
		}
		int freeCount = 0;
		for (int i = 0; i < n; i++) {
			ProbabilisticNode node = (ProbabilisticNode) queue.get(i);
			states[i] = node.getStatesSize();
			PotentialTable table = node.getProbabilityFunction();
			cpt[i] = new double[table.tableSize()];
			for (int j = 0; j < cpt[i].length; j++) {
				cpt[i][j] = table.getValue(j);
			}
			int variables = table.variableCount();
			family[i] = new int[variables];
			factor[i] = new int[variables];
			int f = 1;
			for (int k = 0; k < variables; k++) {
				INode variable = table.getVariableAt(k);
				Integer at = index.get(variable);
				if (at == null) {
					at = indexByName.get(variable.getName());
				}
				if (at == null) {
					throw new IllegalArgumentException("The table of " + node.getName() + " names "
							+ variable.getName() + ", which is not in the network.");
				}
				family[i][k] = at;
				factor[i][k] = f;
				f *= variable.getStatesSize();
				if (at != i) {
					childLists.get(at).add(i);
				}
			}
			TreeVariable variable = node;
			evidence[i] = GibbsSampling.isObserved(variable) ? variable.getEvidence() : -1;
			strengths[i] = GibbsSampling.getStrengths(variable);
			if (strengths[i] != null) {
				// the chains only use proportions, and never enter a state of probability 0, so this is the evidence (#4260)
				int own = 0;
				while (family[i][own] != i) {
					own++;
				}
				for (int j = 0; j < cpt[i].length; j++) {
					cpt[i][j] *= strengths[i][j / factor[i][own] % states[i]];
				}
			}
			if (evidence[i] < 0) {
				freeCount++;
			}
		}
		children = new int[n][];
		for (int i = 0; i < n; i++) {
			children[i] = toArray(childLists.get(i));
		}
		free = new int[freeCount];
		offset = new int[n];
		int d = 0, k = 0;
		for (int i = 0; i < n; i++) {
			if (evidence[i] < 0) {
				free[k++] = i;
				offset[i] = d;
				d += states[i];
			} else {
				offset[i] = -1;
			}
		}
		dimension = d;
		buildBlocks();
		chainState = new int[chains][n];
		batchSums = new double[chains][MAX_BATCHES][dimension];
		batchSquares = new double[chains][MAX_BATCHES][dimension];
	}

	private static int[] toArray(List<Integer> list) {
		int[] array = new int[list.size()];
		for (int i = 0; i < array.length; i++) {
			array[i] = list.get(i);
		}
		return array;
	}

	/** @return P(node's state | its parents' states) in a full state */
	private double probability(int node, int[] x) {
		return cpt[node][linearIndex(node, x)];
	}

	/** @return the linear index in the node's table of the entry of a full state */
	private int linearIndex(int node, int[] x) {
		int[] members = family[node];
		int[] f = factor[node];
		int linear = 0;
		for (int k = 0; k < members.length; k++) {
			linear += x[members[k]] * f[k];
		}
		return linear;
	}

	/**
	 * Builds the block of every free node. A block holds the node and, as long as their joint states stay
	 * within {@link #MAX_BLOCK_STATES}, in this order:
	 * <ol>
	 * <li>its free children whose tables have zeros (deterministic or nearly): single-site moves cannot
	 * change a parent of a deterministic node without it (the OR of {@code or.ubf}, E in Asia);</li>
	 * <li>the free co-parents of its children that have evidence and zeros in their tables: such evidence
	 * ties its parents together (the starships of the Starship situation must leave one in the zone), so
	 * moving one of them alone is often impossible, and moving them together mixes much faster (#675);</li>
	 * <li>its other free children.</li>
	 * </ol>
	 * The tables a block's update reads are the families of its nodes and of their children. On the
	 * Starship situation a limit of 1024 states gave a standard error of 0.5 points in 5000 sweeps, where
	 * blocks of a node and its free children only gave 2.8 points.
	 */
	private void buildBlocks() {
		blockNodes = new int[free.length][];
		blockTables = new int[free.length][];
		blockStrides = new int[free.length][][];
		blockFirstChanged = new int[free.length][];
		blockMoved = new int[free.length][][];
		for (int b = 0; b < free.length; b++) {
			int node = free[b];
			List<Integer> block = new ArrayList<Integer>();
			block.add(node);
			long size = states[node];
			List<Integer> candidates = new ArrayList<Integer>();
			for (int c : children[node]) {
				if (evidence[c] < 0 && hasZero(c)) {
					candidates.add(c);
				}
			}
			for (int c : children[node]) {
				if (evidence[c] >= 0 && hasZero(c)) {
					for (int p : family[c]) {
						if (p != c && evidence[p] < 0) {
							candidates.add(p);
						}
					}
				}
			}
			for (int c : children[node]) {
				if (evidence[c] < 0 && !hasZero(c)) {
					candidates.add(c);
				}
			}
			for (int c : candidates) {
				if (!block.contains(c) && size * states[c] <= MAX_BLOCK_STATES) {
					block.add(c);
					size *= states[c];
				}
			}
			List<Integer> tables = new ArrayList<Integer>();
			for (int member : block) {
				if (!tables.contains(member)) {
					tables.add(member);
				}
				for (int c : children[member]) {
					if (!tables.contains(c)) {
						tables.add(c);
					}
				}
			}
			// tables whose lowest block member is a slow odometer digit first, the ones holding the node (digit 0,
			// the fastest) last, so a move reuses the product of the tables that did not change (#2745); a stable sort
			// keeps the order of tables with the same lowest member
			final List<Integer> blockList = block;
			Collections.sort(tables, new Comparator<Integer>() {
				public int compare(Integer t1, Integer t2) {
					return lowestMember(blockList, t2) - lowestMember(blockList, t1);
				}
			});
			blockNodes[b] = toArray(block);
			blockTables[b] = toArray(tables);
			blockStrides[b] = new int[block.size()][tables.size()];
			for (int k = 0; k < block.size(); k++) {
				for (int t = 0; t < tables.size(); t++) {
					int[] members = family[tables.get(t)];
					for (int m = 0; m < members.length; m++) {
						if (members[m] == block.get(k)) {
							blockStrides[b][k][t] = factor[tables.get(t)][m];
						}
					}
				}
			}
			blockFirstChanged[b] = new int[block.size()];
			blockMoved[b] = new int[block.size()][];
			for (int k = 0; k < block.size(); k++) {
				int first = tables.size();
				while (first > 0 && lowestMember(block, tables.get(first - 1)) <= k) {
					first--;
				}
				blockFirstChanged[b][k] = first;
				List<Integer> moved = new ArrayList<Integer>();
				for (int t = 0; t < tables.size(); t++) {
					if (blockStrides[b][k][t] != 0) {
						moved.add(t);
					}
				}
				blockMoved[b][k] = toArray(moved);
			}
		}
	}

	/** @return the position in {@code block} of the first member in the family of {@code table} */
	private int lowestMember(List<Integer> block, int table) {
		for (int k = 0; k < block.size(); k++) {
			for (int m : family[table]) {
				if (m == block.get(k)) {
					return k;
				}
			}
		}
		return block.size();
	}

	private boolean hasZero(int node) {
		for (double p : cpt[node]) {
			if (p <= 0) {
				return true;
			}
		}
		return false;
	}

	/** @return the number of free nodes: the steps of one sweep */
	int freeCount() {
		return free.length;
	}

	/** @return the number of chains */
	int chainCount() {
		return chainState.length;
	}

	/**
	 * Draws the start of every chain (see {@link #drawStart(int[])}).
	 * @throws IllegalStateException if no state agrees with the evidence
	 */
	void start() {
		for (int[] x : chainState) {
			drawStart(x);
		}
	}

	// ---------------------------------------------------------------- start search

	/**
	 * Fills a state that agrees with the evidence: every table gives it a positive probability. Free nodes
	 * are drawn in sampling order, each from its table given its parents, but only among the states left
	 * by constraint propagation: a state stays possible only if every family that holds a node with evidence
	 * (or an already drawn node) still has a positive entry that agrees with it and with the possible states
	 * of the others (generalised arc consistency). A dead end undoes the last choice and tries another state
	 * (backtracking). The search is not weighted: its starts need not follow the posterior, as the burn-in
	 * forgets them.
	 * @param x filled with the state, in sampling order
	 * @throws IllegalStateException if the evidence is impossible, or no consistent state was found
	 */
	void drawStart(int[] x) {
		for (int attempt = 0; attempt < MAX_SEARCH_RESTARTS; attempt++) {
			boolean[][] domain = new boolean[n][];
			for (int i = 0; i < n; i++) {
				domain[i] = new boolean[states[i]];
				if (evidence[i] >= 0) {
					domain[i][evidence[i]] = true;
				} else {
					Arrays.fill(domain[i], true);
					for (int s = 0; strengths[i] != null && s < states[i]; s++) {
						domain[i][s] = strengths[i][s] > 0;
					}
				}
			}
			if (!propagate(domain, allTables())) {
				throw impossible();
			}
			int[] steps = new int[1];
			Boolean found = search(0, domain, x, steps);
			if (found == null) {
				continue; // too many steps: begin again with other random choices
			}
			if (!found) {
				throw impossible();
			}
			return;
		}
		throw new IllegalStateException("Gibbs sampling found no state that agrees with the evidence in "
				+ MAX_SEARCH_RESTARTS + " searches. Use an exact algorithm (junction tree).");
	}

	private static IllegalStateException impossible() {
		return new IllegalStateException("Gibbs sampling found no state that agrees with the evidence: "
				+ "the evidence is impossible.");
	}

	private List<Integer> allTables() {
		List<Integer> all = new ArrayList<Integer>();
		for (int i = 0; i < n; i++) {
			all.add(i);
		}
		return all;
	}

	/**
	 * Depth-first search over the nodes in sampling order, from position {@code at}.
	 * @return true when every node has a state, false when none can be completed from here, null when the
	 * step budget ran out
	 */
	private Boolean search(int at, boolean[][] domain, int[] x, int[] steps) {
		if (at == n) {
			return Boolean.TRUE;
		}
		if (++steps[0] > MAX_SEARCH_STEPS) {
			return null;
		}
		if (evidence[at] >= 0) {
			x[at] = evidence[at];
			return search(at + 1, domain, x, steps);
		}
		// the parents come first in sampling order, so they have their states: weight by the table
		double[] weight = new double[states[at]];
		for (int s = 0; s < states[at]; s++) {
			if (domain[at][s]) {
				x[at] = s;
				weight[s] = probability(at, x);
			}
		}
		while (true) {
			int s = draw(weight);
			if (s < 0) {
				return Boolean.FALSE;
			}
			weight[s] = 0;
			boolean[][] copy = copy(domain);
			Arrays.fill(copy[at], false);
			copy[at][s] = true;
			x[at] = s;
			List<Integer> touched = new ArrayList<Integer>();
			touched.add(at);
			for (int c : children[at]) {
				touched.add(c);
			}
			if (propagate(copy, touched)) {
				Boolean found = search(at + 1, copy, x, steps);
				if (found == null || found) {
					return found;
				}
			}
		}
	}

	private static boolean[][] copy(boolean[][] domain) {
		boolean[][] copy = new boolean[domain.length][];
		for (int i = 0; i < domain.length; i++) {
			copy[i] = domain[i].clone();
		}
		return copy;
	}

	/**
	 * Removes the states without support: a state of a family member is kept only if the family's table has
	 * a positive entry with it and with possible states of the other members. Tables whose child can still
	 * take any state are skipped, as each of their rows has a positive entry. Revisits the families of every
	 * node whose possible states shrank, until nothing changes.
	 * @param domain the possible states of every node, changed in place
	 * @param tables the tables to check first (by their child's index)
	 * @return false if some node has no possible state left
	 */
	private boolean propagate(boolean[][] domain, List<Integer> tables) {
		java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<Integer>(tables);
		boolean[] queued = new boolean[n];
		for (int t : tables) {
			queued[t] = true;
		}
		while (!queue.isEmpty()) {
			int t = queue.poll();
			queued[t] = false;
			if (all(domain[t]) && allParentsFree(domain, t)) {
				continue; // nothing restricted: every row of a table has a positive entry, every state is supported
			}
			int[] members = family[t];
			boolean[][] supported = new boolean[members.length][];
			for (int k = 0; k < members.length; k++) {
				supported[k] = new boolean[states[members[k]]];
			}
			// odometer over the possible states of the family
			int[] s = new int[members.length];
			for (int k = 0; k < members.length; k++) {
				s[k] = next(domain[members[k]], -1);
				if (s[k] < 0) {
					return false;
				}
			}
			while (true) {
				int linear = 0;
				for (int k = 0; k < members.length; k++) {
					linear += s[k] * factor[t][k];
				}
				if (cpt[t][linear] > 0) {
					for (int k = 0; k < members.length; k++) {
						supported[k][s[k]] = true;
					}
				}
				int k = 0;
				while (k < members.length) {
					int following = next(domain[members[k]], s[k]);
					if (following >= 0) {
						s[k] = following;
						break;
					}
					s[k] = next(domain[members[k]], -1);
					k++;
				}
				if (k == members.length) {
					break;
				}
			}
			for (int k = 0; k < members.length; k++) {
				int member = members[k];
				boolean changed = false, any = false;
				for (int v = 0; v < states[member]; v++) {
					if (domain[member][v] && !supported[k][v]) {
						domain[member][v] = false;
						changed = true;
					}
					any |= domain[member][v];
				}
				if (!any) {
					return false;
				}
				if (changed) {
					// the tables that hold this member: its own and its children's
					if (!queued[member]) {
						queue.add(member);
						queued[member] = true;
					}
					for (int c : children[member]) {
						if (!queued[c]) {
							queue.add(c);
							queued[c] = true;
						}
					}
				}
			}
		}
		return true;
	}

	/** @return true if every parent of node {@code t} can still take every state */
	private boolean allParentsFree(boolean[][] domain, int t) {
		for (int member : family[t]) {
			if (member != t && !all(domain[member])) {
				return false;
			}
		}
		return true;
	}

	private static boolean all(boolean[] domain) {
		for (boolean b : domain) {
			if (!b) {
				return false;
			}
		}
		return true;
	}

	/** @return the next possible state after {@code after}, or -1 */
	private static int next(boolean[] domain, int after) {
		for (int v = after + 1; v < domain.length; v++) {
			if (domain[v]) {
				return v;
			}
		}
		return -1;
	}

	/** @return a state drawn in proportion to the weights, or -1 if they are all 0 */
	private int draw(double[] weight) {
		double total = 0;
		for (double w : weight) {
			total += w;
		}
		if (!(total > 0)) {
			return -1;
		}
		double u = random.nextDouble() * total;
		int last = -1;
		for (int s = 0; s < weight.length; s++) {
			if (weight[s] > 0) {
				last = s;
				u -= weight[s];
				if (u < 0) {
					return s;
				}
			}
		}
		return last; // rounding
	}

	// ---------------------------------------------------------------- moves

	/**
	 * Runs one sweep of every chain: each free node, in sampling order, is drawn with its block from their
	 * joint distribution given the rest; its distribution given the rest is added to the chain's estimate.
	 * @param rows if not null, receives the chain's state after every step, from row {@code firstRow} on,
	 * as long as there are rows
	 * @param firstRow the first row to fill
	 * @return the next row to fill
	 */
	int sweep(byte[][] rows, int firstRow) {
		int row = firstRow;
		boolean newBatch = sweepsInBatch == 0;
		double[] estimate = new double[dimension];
		for (int c = 0; c < chainState.length; c++) {
			int[] x = chainState[c];
			Arrays.fill(estimate, 0);
			for (int b = 0; b < free.length; b++) {
				move(b, x, estimate);
				if (rows != null && row < rows.length) {
					for (int i = 0; i < n; i++) {
						rows[row][i] = (byte) x[i];
					}
					row++;
				}
			}
			double[] sums = batchSums[c][batches];
			double[] squares = batchSquares[c][batches];
			if (newBatch) {
				Arrays.fill(sums, 0);
				Arrays.fill(squares, 0);
			}
			for (int d = 0; d < dimension; d++) {
				sums[d] += estimate[d];
				squares[d] += estimate[d] * estimate[d];
			}
		}
		sweeps++;
		if (++sweepsInBatch == batchSize) {
			sweepsInBatch = 0;
			batches++;
			if (batches == MAX_BATCHES) {
				mergeBatches();
			}
		}
		return row;
	}

	/** Merges pairs of batches into batches twice as long. */
	private void mergeBatches() {
		for (int c = 0; c < chainState.length; c++) {
			for (int b = 0; b < MAX_BATCHES / 2; b++) {
				for (int d = 0; d < dimension; d++) {
					batchSums[c][b][d] = batchSums[c][2 * b][d] + batchSums[c][2 * b + 1][d];
					batchSquares[c][b][d] = batchSquares[c][2 * b][d] + batchSquares[c][2 * b + 1][d];
				}
			}
		}
		batches = MAX_BATCHES / 2;
		batchSize *= 2;
	}

	/**
	 * One block move: draws free node {@code free[b]} and its block from their joint distribution given the
	 * rest of {@code x}, and writes the node's distribution given the rest into {@code estimate}.
	 */
	private void move(int b, int[] x, double[] estimate) {
		int[] block = blockNodes[b];
		int[] tables = blockTables[b];
		int node = block[0];
		// joint states of the block, odometer with the node first
		int size = 1;
		for (int member : block) {
			size *= states[member];
		}
		// each table's linear index with the block at state 0; the odometer then moves it by the strides
		int[][] strides = blockStrides[b];
		for (int member : block) {
			x[member] = 0;
		}
		int[] index = new int[tables.length];
		for (int t = 0; t < tables.length; t++) {
			index[t] = linearIndex(tables[t], x);
		}
		// prefix[t] is the product of the first t tables; after a step of digit k only the tables from
		// firstChanged[k] on hold a member that moved, so the product of the ones before is kept (#2745)
		int[] firstChanged = blockFirstChanged[b];
		int[][] moved = blockMoved[b];
		double[] prefix = new double[tables.length + 1];
		prefix[0] = 1;
		int from = 0;
		// the first t with prefix[t] == 0 (past the last table if none): a product from there on is 0, as in the
		// early stop the loop had before
		int zeroFrom = tables.length + 1;
		// span[k]: joint states of the digits below k, so digit k moves every span[k] states
		int[] span = new int[block.length + 1];
		span[0] = 1;
		for (int k = 0; k < block.length; k++) {
			span[k + 1] = span[k] * states[block[k]];
		}
		double[] joint = new double[size];
		double total = 0;
		int[] s = new int[block.length];
		for (int j = 0;;) {
			if (from < zeroFrom) {
				zeroFrom = tables.length + 1;
				for (int t = from; t < tables.length; t++) {
					if ((prefix[t + 1] = prefix[t] * cpt[tables[t]][index[t]]) == 0) {
						zeroFrom = t + 1;
						break;
					}
				}
			}
			double p = zeroFrom <= tables.length ? 0 : prefix[tables.length];
			joint[j] = p;
			total += p;
			// a zero in a table that digits 0 to top do not touch: every state left with the same higher digits is 0
			// too, so it stays 0 in joint and the odometer goes straight to the next step of digit top + 1
			int top = -1;
			while (top + 1 < block.length && firstChanged[top + 1] >= zeroFrom) {
				top++;
			}
			for (int k = 0; k <= top; k++) {
				int[] stride = strides[k];
				for (int t : moved[k]) {
					index[t] -= s[k] * stride[t];
				}
				s[k] = 0;
			}
			j += span[top + 1] - j % span[top + 1];
			if (j >= size) {
				break;
			}
			for (int k = top + 1; k < block.length; k++) {
				int[] stride = strides[k];
				if (++s[k] < states[block[k]]) {
					for (int t : moved[k]) {
						index[t] += stride[t];
					}
					from = firstChanged[k];
					break;
				}
				for (int t : moved[k]) {
					index[t] -= (s[k] - 1) * stride[t];
				}
				s[k] = 0;
			}
		}
		if (!(total > 0)) {
			throw new IllegalStateException("Gibbs sampling reached a state of probability 0 at node index "
					+ node + "; its block's distribution is all zeros.");
		}
		// the node is the fastest-changing digit: its state is j % states[node]
		int at = offset[node];
		for (int j = 0, state = 0; j < size; j++) {
			estimate[at + state] += joint[j] / total;
			if (++state == states[node]) {
				state = 0;
			}
		}
		int j = draw(joint);
		for (int k = 0; k < block.length; k++) {
			x[block[k]] = j % states[block[k]];
			j /= states[block[k]];
		}
	}

	// ---------------------------------------------------------------- estimates and diagnostics

	/** @return sweeps done by each chain */
	int sweeps() {
		return sweeps;
	}

	/** @return the first batch after the burn-in: the first half of every chain is discarded */
	private int firstKept() {
		return batches / 2;
	}

	/** @return how many batches per chain count, after the burn-in */
	int keptBatches() {
		return batches - firstKept();
	}

	/**
	 * @param node index of a free node, in sampling order
	 * @return its estimated distribution: the mean of its Rao-Blackwellised distributions over the steps after
	 * the burn-in, in every chain; the current chain states' average if no batch is complete
	 */
	double[] estimate(int node) {
		double[] p = new double[states[node]];
		int kept = keptBatches();
		if (kept <= 0) {
			for (int[] x : chainState) {
				p[x[node]] += 1.0 / chainState.length;
			}
			return p;
		}
		for (int s = 0; s < p.length; s++) {
			double sum = 0;
			for (int c = 0; c < chainState.length; c++) {
				for (int b = firstKept(); b < batches; b++) {
					sum += batchSums[c][b][offset[node] + s];
				}
			}
			p[s] = sum / ((double) chainState.length * kept * batchSize);
		}
		return p;
	}

	/**
	 * The standard error of an estimate, from the spread of the batch means of every chain around their
	 * common mean (batch means: batches long enough are nearly independent). Disagreement between chains
	 * raises it too.
	 * @return the standard error, as a probability; NaN with fewer than 2 batches in all
	 */
	double standardError(int node, int state) {
		int count = chainState.length * keptBatches();
		if (count < 2) {
			return Double.NaN;
		}
		int d = offset[node] + state;
		double mean = 0;
		for (int c = 0; c < chainState.length; c++) {
			for (int b = firstKept(); b < batches; b++) {
				mean += batchSums[c][b][d] / batchSize;
			}
		}
		mean /= count;
		double squares = 0;
		for (int c = 0; c < chainState.length; c++) {
			for (int b = firstKept(); b < batches; b++) {
				double m = batchSums[c][b][d] / batchSize - mean;
				squares += m * m;
			}
		}
		return Math.sqrt(squares / (count - 1) / count);
	}

	/**
	 * The split R-hat (potential scale reduction) of an estimate: every chain's kept part is cut in two
	 * halves, and the variance between the halves' means is compared with the variance within them.
	 * @return R-hat, 1 when the halves agree; NaN with fewer than 2 kept batches per chain; 1 if the
	 * estimate never changes
	 */
	double rHat(int node, int state) {
		int half = keptBatches() / 2;
		if (half < 1) {
			return Double.NaN;
		}
		int d = offset[node] + state;
		int m = 2 * chainState.length;
		double draws = (double) half * batchSize;
		double[] means = new double[m];
		double within = 0;
		int k = 0;
		for (int c = 0; c < chainState.length; c++) {
			for (int h = 0; h < 2; h++) {
				int from = firstKept() + (keptBatches() - 2 * half) + h * half;
				double sum = 0, squares = 0;
				for (int b = from; b < from + half; b++) {
					sum += batchSums[c][b][d];
					squares += batchSquares[c][b][d];
				}
				double mean = sum / draws;
				means[k++] = mean;
				within += draws > 1 ? Math.max(0, (squares - draws * mean * mean) / (draws - 1)) : 0;
			}
		}
		within /= m;
		double grand = 0;
		for (double mean : means) {
			grand += mean;
		}
		grand /= m;
		double between = 0;
		for (double mean : means) {
			between += (mean - grand) * (mean - grand);
		}
		between = between / (m - 1); // B / n
		if (within <= 1e-15) {
			return between <= 1e-15 ? 1 : Double.POSITIVE_INFINITY;
		}
		double pooled = (draws - 1) / draws * within + between;
		return Math.sqrt(pooled / within);
	}

	/** @return the largest {@link #rHat(int, int)} over every state of every free node */
	double getLargestRHat() {
		double largest = 0;
		for (int node : free) {
			for (int s = 0; s < states[node]; s++) {
				double r = rHat(node, s);
				if (Double.isNaN(r)) {
					return Double.NaN;
				}
				largest = Math.max(largest, r);
			}
		}
		return largest;
	}

	/** @return the largest {@link #standardError(int, int)} over every state of every free node */
	double getLargestStandardError() {
		double largest = 0;
		for (int node : free) {
			for (int s = 0; s < states[node]; s++) {
				double e = standardError(node, s);
				if (Double.isNaN(e)) {
					return Double.NaN;
				}
				largest = Math.max(largest, e);
			}
		}
		return largest;
	}

	/**
	 * The effective sample size of an estimate: the number of independent draws that would give its
	 * standard error, from the variance of the single steps' estimates.
	 * @return the effective sample size; NaN without enough batches; +infinity if the estimate never changes
	 */
	double effectiveSampleSize(int node, int state) {
		double error = standardError(node, state);
		if (Double.isNaN(error)) {
			return Double.NaN;
		}
		int d = offset[node] + state;
		double draws = (double) chainState.length * keptBatches() * batchSize;
		double sum = 0, squares = 0;
		for (int c = 0; c < chainState.length; c++) {
			for (int b = firstKept(); b < batches; b++) {
				sum += batchSums[c][b][d];
				squares += batchSquares[c][b][d];
			}
		}
		double mean = sum / draws;
		double variance = Math.max(0, squares / draws - mean * mean);
		if (error <= 1e-9 || variance <= 1e-12) {
			return Double.POSITIVE_INFINITY; // the estimate (nearly) never changes
		}
		return Math.min(draws, variance / (error * error));
	}

	/** @return the smallest {@link #effectiveSampleSize(int, int)} over every state of every free node */
	double getSmallestEffectiveSampleSize() {
		double smallest = Double.POSITIVE_INFINITY;
		for (int node : free) {
			for (int s = 0; s < states[node]; s++) {
				double e = effectiveSampleSize(node, s);
				if (Double.isNaN(e)) {
					return Double.NaN;
				}
				smallest = Math.min(smallest, e);
			}
		}
		return smallest;
	}

	/** @return the free nodes' indexes, in sampling order (a copy) */
	int[] freeNodes() {
		return free.clone();
	}
}
