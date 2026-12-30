package unbbayes.actions;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * An estimate of how many table cells a network's junction tree needs, worked out <em>before</em>
 * compiling, so a server can refuse a network whose compile would exhaust its memory instead of
 * allocating the tables first (issue #1263).
 * <p>
 * It marries the parents of every node (the moral graph) and eliminates the nodes one at a time,
 * always the one whose clique (the node and its remaining neighbours) has the fewest cells, the
 * min-weight heuristic. Each elimination clique's cells are added up. That is an upper bound on the
 * real tree's total (the core's own heuristic may find a better order; cliques inside one already
 * counted are skipped, as the real tree keeps only the maximal ones), so the estimate may refuse a network that would just fit, never one that
 * is small. The work stops as soon as the total passes the limit.
 */
public final class CompileCost {

	/** Cells are counted up to here, so a huge clique cannot overflow a long. */
	private static final long SATURATE = Long.MAX_VALUE / 4;

	private final long cells;
	private final boolean overLimit;
	private final List<String> largest;
	private final long largestCells;

	private CompileCost(long cells, boolean overLimit, List<String> largest, long largestCells) {
		this.cells = cells;
		this.overLimit = overLimit;
		this.largest = largest;
		this.largestCells = largestCells;
	}

	/** The estimated cells in all cliques, or just over the limit if it stopped early. */
	public long getCells() {
		return cells;
	}

	/** True if the estimate passed the limit given to {@link #of}. */
	public boolean isOverLimit() {
		return overLimit;
	}

	/** The names of the nodes in the largest clique seen, sorted. */
	public List<String> getLargestClique() {
		return largest;
	}

	/** The cells of the largest clique seen. */
	public long getLargestCells() {
		return largestCells;
	}

	/**
	 * Estimates the cost of compiling {@code net}.
	 *
	 * @param net   the network
	 * @param limit stop once the total passes this many cells
	 */
	public static CompileCost of(ProbabilisticNetwork net, long limit) {
		Map<Node, Set<Node>> neighbours = new LinkedHashMap<Node, Set<Node>>();
		for (Node node : net.getNodes()) {
			neighbours.put(node, new LinkedHashSet<Node>());
		}
		for (Node node : net.getNodes()) {
			List<Node> parents = new ArrayList<Node>(node.getParents());
			for (Node parent : parents) {
				if (neighbours.containsKey(parent)) {
					link(neighbours, node, parent);
				}
			}
			for (int i = 0; i < parents.size(); i++) { // marry the parents
				for (int j = i + 1; j < parents.size(); j++) {
					if (neighbours.containsKey(parents.get(i)) && neighbours.containsKey(parents.get(j))) {
						link(neighbours, parents.get(i), parents.get(j));
					}
				}
			}
		}
		long total = 0;
		List<Set<Node>> counted = new ArrayList<Set<Node>>(); // the cliques added up so far
		long largestCells = 0;
		List<String> largest = new ArrayList<String>();
		while (!neighbours.isEmpty()) {
			Node best = null;
			long bestCells = Long.MAX_VALUE;
			for (Map.Entry<Node, Set<Node>> entry : neighbours.entrySet()) {
				long weight = weight(entry.getKey(), entry.getValue());
				if (weight < bestCells || (weight == bestCells && best != null && entry.getKey().getName().compareTo(best.getName()) < 0)) {
					best = entry.getKey();
					bestCells = weight;
				}
			}
			Set<Node> clique = neighbours.remove(best);
			if (bestCells > largestCells) {
				largestCells = bestCells;
				largest = new ArrayList<String>();
				largest.add(best.getName());
				for (Node n : clique) {
					largest.add(n.getName());
				}
				java.util.Collections.sort(largest);
			}
			// an elimination clique inside one already counted is not a clique of the tree
			Set<Node> members = new LinkedHashSet<Node>(clique);
			members.add(best);
			boolean inside = false;
			for (Set<Node> earlier : counted) {
				if (earlier.containsAll(members)) {
					inside = true;
					break;
				}
			}
			if (!inside) {
				counted.add(members);
				total = Math.min(SATURATE, total + bestCells);
			}
			if (total > limit) {
				return new CompileCost(total, true, largest, largestCells);
			}
			// the neighbours become a clique, and the node leaves the graph
			List<Node> rest = new ArrayList<Node>(clique);
			for (Node n : rest) {
				neighbours.get(n).remove(best);
			}
			for (int i = 0; i < rest.size(); i++) {
				for (int j = i + 1; j < rest.size(); j++) {
					link(neighbours, rest.get(i), rest.get(j));
				}
			}
		}
		return new CompileCost(total, false, largest, largestCells);
	}

	private static void link(Map<Node, Set<Node>> neighbours, Node a, Node b) {
		if (a != b) {
			neighbours.get(a).add(b);
			neighbours.get(b).add(a);
		}
	}

	/** The cells of the clique made of {@code node} and its neighbours, saturating. */
	private static long weight(Node node, Set<Node> others) {
		long cells = Math.max(1, node.getStatesSize());
		for (Node other : others) {
			long states = Math.max(1, other.getStatesSize());
			cells = cells > SATURATE / states ? SATURATE : cells * states;
		}
		return cells;
	}
}
