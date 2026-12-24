package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Tells whether findings can all be true, however improbable they are: is there a combination of states that has no 0 in
 * any probability table and agrees with every finding? It goes through the junction tree once, as the propagation does,
 * but with yes and no instead of numbers. So a product that is too small for a float can't look like a real 0 (#2923).
 * <p>
 * It is only needed after a propagation whose total is 0, so ordinary queries never pay for it.
 */
final class EvidenceSupport {

	private final JunctionTree tree;
	/** For each clique, by its position in the tree's list: the nodes whose tables and findings are looked at there. */
	private final List<List<Node>> nodesOfClique = new ArrayList<List<Node>>();

	private EvidenceSupport(JunctionTree tree) {
		this.tree = tree;
	}

	/**
	 * @return false only if the findings of the network can't all be true. True if they can, and also if this can't tell:
	 *         a table that is in no clique, or not enough memory.
	 */
	static boolean isPossible(SingleEntityNetwork network, JunctionTree tree) {
		try {
			EvidenceSupport support = new EvidenceSupport(tree);
			if (!support.assignNodes(network)) {
				return true;
			}
			// the root's table says for each of its cells whether the rest of the network allows it
			for (boolean possible : support.collect(tree.getCliques().get(0))) {
				if (possible) {
					return true;
				}
			}
			return false;
		} catch (OutOfMemoryError e) {
			return true;
		}
	}

	/** Gives each node to one clique that has all the variables of its table. False if a node has no such clique. */
	private boolean assignNodes(SingleEntityNetwork network) {
		for (int i = tree.getCliques().size(); i > 0; i--) {
			nodesOfClique.add(new ArrayList<Node>());
		}
		for (Node node : network.getNodes()) {
			if (!(node instanceof TreeVariable)) {
				continue; // a utility node says nothing about what is possible
			}
			List<INode> needed = new ArrayList<INode>();
			needed.add(node);
			PotentialTable table = tableOf(node);
			for (int i = 0; table != null && i < table.variableCount(); i++) {
				needed.add(table.getVariableAt(i));
			}
			int found = -1;
			for (int i = 0; i < tree.getCliques().size() && found < 0; i++) {
				if (tree.getCliques().get(i).getNodesList().containsAll(needed)) {
					found = i;
				}
			}
			if (found < 0) {
				return false;
			}
			nodesOfClique.get(found).add(node);
		}
		return true;
	}

	/** The conditional probability table of a chance node; null for other nodes, such as decisions. */
	private static PotentialTable tableOf(Node node) {
		return node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getProbabilityFunction() : null;
	}

	/** For each cell of the clique: true if the clique and everything below it allow that combination of states. */
	private boolean[] collect(Clique clique) {
		PotentialTable cells = clique.getProbabilityFunction();
		boolean[] possible = new boolean[cells.tableSize()];
		Arrays.fill(possible, true);
		for (Node node : nodesOfClique.get(tree.getCliques().indexOf(clique))) {
			PotentialTable table = tableOf(node);
			if (table != null) {
				boolean[] allowed = new boolean[table.tableSize()];
				for (int i = 0; i < allowed.length; i++) {
					allowed[i] = table.getValue(i) > 0;
				}
				keep(possible, cells, allowed, table);
			}
			boolean[] states = statesLeft((TreeVariable) node);
			if (states != null) {
				int[] position = positions(cells, Arrays.<INode>asList(node));
				for (int i = 0; i < possible.length; i++) {
					possible[i] = possible[i] && states[position[i]];
				}
			}
		}
		for (Clique child : clique.getChildren()) {
			boolean[] below = collect(child);
			Separator separator = tree.getSeparator(clique, child);
			PotentialTable shared = separator == null ? null : separator.getProbabilityFunction();
			// with nothing in common, the child only says whether it is possible at all
			boolean[] message = new boolean[shared == null || shared.variableCount() == 0 ? 1 : shared.tableSize()];
			int[] position = positions(child.getProbabilityFunction(), variables(shared));
			for (int i = 0; i < below.length; i++) {
				message[position[i]] |= below[i];
			}
			int[] here = positions(cells, variables(shared));
			for (int i = 0; i < possible.length; i++) {
				possible[i] = possible[i] && message[here[i]];
			}
		}
		return possible;
	}

	private static void keep(boolean[] possible, PotentialTable cells, boolean[] allowed, PotentialTable table) {
		int[] position = positions(cells, variables(table));
		for (int i = 0; i < possible.length; i++) {
			possible[i] = possible[i] && allowed[position[i]];
		}
	}

	private static List<INode> variables(PotentialTable table) {
		List<INode> variables = new ArrayList<INode>();
		for (int i = 0; table != null && i < table.variableCount(); i++) {
			variables.add(table.getVariableAt(i));
		}
		return variables;
	}

	/** The states that the finding of a node leaves; null if the node has none. */
	private static boolean[] statesLeft(TreeVariable node) {
		if (!node.hasEvidence()) {
			return null;
		}
		boolean[] left = new boolean[node.getStatesSize()];
		float[] vector = node.getVectorFinding();
		for (int i = 0; i < left.length; i++) {
			left[i] = vector != null ? vector[i] > 0 : (i == node.getEvidence()) != node.isNegativeFinding();
		}
		return left;
	}

	/**
	 * For each cell of a table: the position of its states in a smaller table over some of its variables, given in the
	 * order of the smaller table. The first variable of a table changes fastest.
	 */
	private static int[] positions(PotentialTable cells, List<INode> variables) {
		int count = cells.variableCount();
		int[] step = new int[count]; // how far one more state of this variable moves in the smaller table
		int size = 1;
		for (INode variable : variables) {
			step[cells.getVariableIndex((Node) variable)] = size;
			size *= variable.getStatesSize();
		}
		int[] ret = new int[cells.tableSize()];
		int[] state = new int[count];
		int position = 0;
		for (int i = 0; i < ret.length; i++) {
			ret[i] = position;
			for (int v = 0; v < count; v++) {
				position += step[v];
				if (++state[v] < cells.getVariableAt(v).getStatesSize()) {
					break;
				}
				position -= step[v] * state[v];
				state[v] = 0;
			}
		}
		return ret;
	}
}
