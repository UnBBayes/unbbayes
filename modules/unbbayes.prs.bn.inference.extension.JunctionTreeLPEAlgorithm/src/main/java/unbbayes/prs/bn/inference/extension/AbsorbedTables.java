package unbbayes.prs.bn.inference.extension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * The arcs and tables with which a network holds evidence for good: compiled again, it gives the probabilities that it gave with
 * the evidence (#4306).
 * <p>
 * <b>Why new arcs.</b> Evidence on a node makes its parents depend on each other, and through them their ancestors. In
 * A1 &rarr; A &rarr; C &larr; B &larr; B1, a finding on C also connects A1 with B1. Without arcs for this, no tables can hold it.
 * <p>
 * <b>How.</b> The evidence is a set of messages; each gives a number for every combination of states of a few nodes. The nodes
 * are taken one at a time, each after its children. For node X, with M(X, U) the product of the messages about it:
 * <pre>
 * joint(X, parents, U) = P(X | parents) * M(X, U)
 * message(parents, U)  = sum of joint over the states of X
 * P'(X | parents, U)   = joint / message
 * </pre>
 * So X gets arcs from the nodes in U, and the message goes on to them and to its parents. All arcs that were there keep their
 * direction, and there can't be a cycle, because the nodes in U are taken later than X. This is arc reversal (Shachter, 1988),
 * only for the evidence. A node with an observed state is a constant: it leaves all tables, and P(state | parents) is a message.
 * <p>
 * The object only calculates. {@link #writeTo(ProbabilisticNetwork)} changes the network.
 */
class AbsorbedTables {

	/** No table gets more numbers than this (4 MB each). */
	static final int MAX_CELLS = 1 << 20;

	/** Numbers for the combinations of states of some nodes; the state of the first node changes fastest, as in a node's table. */
	private static final class Factor {
		private final List<Node> nodes;
		private final double[] values;

		private Factor(List<Node> nodes, double[] values) {
			this.nodes = nodes;
			this.values = values;
		}

		/** For each cell of a table over these nodes: the cell of this factor with the same states. */
		private int[] cellsFor(List<Node> others, int size) {
			int[] cells = new int[size];
			int repeat = 1; // how many cells in a row have the same state of the node
			for (Node node : others) {
				int step = stepOf(node);
				if (step > 0) {
					for (int i = 0; i < size; i++) {
						cells[i] += i / repeat % node.getStatesSize() * step;
					}
				}
				repeat *= node.getStatesSize();
			}
			return cells;
		}

		/** @return the distance between two cells that differ by one state of the node; 0 if the node isn't here */
		private int stepOf(Node wanted) {
			int step = 1;
			for (Node node : nodes) {
				if (node.equals(wanted)) {
					return step;
				}
				step *= node.getStatesSize();
			}
			return 0;
		}

		/** @return the numbers for the observed states only, without these nodes */
		private Factor given(Map<Node, Integer> observed) {
			if (Collections.disjoint(nodes, observed.keySet())) {
				return this;
			}
			int first = 0;
			List<Node> rest = new ArrayList<Node>();
			for (Node node : nodes) {
				Integer state = observed.get(node);
				if (state == null) {
					rest.add(node);
				} else {
					first += state * stepOf(node);
				}
			}
			double[] kept = new double[(int) cells(rest)];
			int[] cells = cellsFor(rest, kept.length);
			for (int i = 0; i < kept.length; i++) {
				kept[i] = values[first + cells[i]];
			}
			return new Factor(rest, kept);
		}
	}

	/** The new table of each node whose table changes, its parents behind it. */
	private final Map<Node, Factor> tables = new LinkedHashMap<Node, Factor>();

	/**
	 * @param network its tables are the probabilities before the evidence. It isn't changed
	 * @param observed the state of each node that will be deleted
	 * @param likelihoods for each node with other evidence: one number for each state of the node and, if there are any, for each
	 *            combination of states of its conditions
	 * @param conditions the conditions of these likelihoods, in the order of the numbers; a node without any may be missing
	 * @param maxCells no table may get more numbers than this
	 * @throws IllegalStateException if a table would get more. Its message is for the user
	 */
	AbsorbedTables(ProbabilisticNetwork network, Map<Node, Integer> observed, Map<Node, float[]> likelihoods,
			Map<Node, List<INode>> conditions, int maxCells) {
		Map<Node, Factor> before = new LinkedHashMap<Node, Factor>(); // the nodes that stay, for the observed states
		List<Factor> messages = new ArrayList<Factor>();
		for (Node node : network.getNodes()) {
			if (!(node instanceof ProbabilisticNode)) {
				continue;
			}
			Factor table = tableOf((ProbabilisticNode) node);
			Factor rest = table.given(observed);
			if (observed.containsKey(node)) {
				messages.add(rest);
			} else {
				before.put(node, rest);
				if (rest != table) {
					tables.put(node, rest); // a parent leaves it
				}
			}
		}
		for (Map.Entry<Node, float[]> entry : likelihoods.entrySet()) {
			List<Node> about = new ArrayList<Node>();
			about.add(entry.getKey());
			if (conditions.containsKey(entry.getKey())) {
				for (INode condition : conditions.get(entry.getKey())) {
					about.add((Node) condition);
				}
			}
			messages.add(new Factor(about, doubles(entry.getValue())).given(observed));
		}
		Set<Node> open = withAncestors(messages, before);
		while (!open.isEmpty()) {
			Node next = smallest(open, before, messages);
			List<Node> family = family(next, before, messages);
			if (cells(family) > maxCells) {
				throw new IllegalStateException(LPEText.get("absorptionTableTooLarge", next.getName(), family.size() - 1));
			}
			take(next, family, before.get(next), messages);
			open.remove(next);
		}
	}

	private static Factor tableOf(ProbabilisticNode node) {
		PotentialTable table = node.getProbabilityFunction();
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < table.variableCount(); i++) {
			nodes.add((Node) table.getVariableAt(i));
		}
		double[] values = new double[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = table.getValue(i);
		}
		return new Factor(nodes, values);
	}

	private static double[] doubles(float[] values) {
		double[] result = new double[values.length];
		for (int i = 0; i < result.length; i++) {
			result[i] = values[i];
		}
		return result;
	}

	/** @return how many combinations of states the nodes have */
	private static long cells(Collection<Node> nodes) {
		long cells = 1;
		for (Node node : nodes) {
			cells = Math.min(Integer.MAX_VALUE, cells * node.getStatesSize()); // more is too large anyway
		}
		return cells;
	}

	/** @return the nodes in the messages and all their ancestors: only these can get new tables from the messages */
	private static Set<Node> withAncestors(List<Factor> messages, Map<Node, Factor> before) {
		Set<Node> found = new LinkedHashSet<Node>();
		List<Node> waiting = new ArrayList<Node>();
		for (Factor message : messages) {
			waiting.addAll(message.nodes);
		}
		while (!waiting.isEmpty()) {
			Node node = waiting.remove(waiting.size() - 1);
			if (found.add(node)) {
				waiting.addAll(before.get(node).nodes);
			}
		}
		return found;
	}

	/** @return of the nodes that have no child left, the one that gets the smallest table */
	private static Node smallest(Set<Node> open, Map<Node, Factor> before, List<Factor> messages) {
		Set<Node> withChild = new HashSet<Node>();
		for (Node node : open) {
			for (Node parent : before.get(node).nodes) {
				if (!parent.equals(node)) {
					withChild.add(parent);
				}
			}
		}
		Node smallest = null;
		long cells = Long.MAX_VALUE;
		for (Node node : open) {
			if (!withChild.contains(node)) {
				long own = cells(family(node, before, messages));
				if (own < cells) {
					cells = own;
					smallest = node;
				}
			}
		}
		return smallest;
	}

	/** @return the node, its parents, and the nodes that the messages connect with it */
	private static List<Node> family(Node node, Map<Node, Factor> before, List<Factor> messages) {
		Set<Node> family = new LinkedHashSet<Node>(before.get(node).nodes);
		for (Factor message : messages) {
			if (message.nodes.contains(node)) {
				family.addAll(message.nodes);
			}
		}
		return new ArrayList<Node>(family);
	}

	/** Calculates the new table of the node and replaces the messages about it by one about the rest of its family. */
	private void take(Node node, List<Node> family, Factor table, List<Factor> messages) {
		double[] joint = new double[(int) cells(family)];
		Arrays.fill(joint, 1);
		List<Factor> factors = new ArrayList<Factor>();
		factors.add(table);
		for (Factor message : messages) {
			if (message.nodes.contains(node)) {
				factors.add(message);
			}
		}
		if (factors.size() == 1) {
			return; // the evidence says nothing about it
		}
		messages.removeAll(factors);
		for (Factor factor : factors) {
			int[] cells = factor.cellsFor(family, joint.length);
			for (int i = 0; i < joint.length; i++) {
				joint[i] *= factor.values[cells[i]];
			}
		}
		int states = node.getStatesSize(); // the node is the first of its family, so its states are side by side
		double[] sums = new double[joint.length / states];
		double largest = 0;
		for (int column = 0; column < sums.length; column++) {
			for (int state = 0; state < states; state++) {
				sums[column] += joint[column * states + state];
			}
			largest = Math.max(largest, sums[column]);
			for (int state = 0; state < states; state++) {
				int cell = column * states + state;
				// a combination of parents that the evidence rules out: any numbers are right, as long as they add up to 1
				joint[cell] = sums[column] > 0 ? joint[cell] / sums[column] : 1. / states;
			}
		}
		tables.put(node, new Factor(family, joint));
		if (family.size() > 1 && largest > 0) {
			for (int column = 0; column < sums.length; column++) {
				sums[column] /= largest; // only the ratios count, and long products would end at 0
			}
			messages.add(new Factor(new ArrayList<Node>(family.subList(1, family.size())), sums));
		}
	}

	/**
	 * Adds the new arcs and writes the new tables.
	 *
	 * @param network the network of the constructor, now without the nodes that had an observed state
	 */
	void writeTo(ProbabilisticNetwork network) {
		for (Map.Entry<Node, Factor> entry : tables.entrySet()) {
			Node node = entry.getKey();
			List<Node> family = entry.getValue().nodes;
			for (Node parent : family.subList(1, family.size())) {
				if (!node.getParents().contains(parent)) {
					try {
						network.addEdge(new Edge(parent, node));
					} catch (InvalidParentException e) {
						throw new IllegalStateException("No arc from " + parent + " to " + node, e);
					}
				}
			}
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			List<Node> order = new ArrayList<Node>();
			for (int i = 0; i < table.variableCount(); i++) {
				order.add((Node) table.getVariableAt(i));
			}
			int[] cells = entry.getValue().cellsFor(order, table.tableSize());
			for (int i = 0; i < cells.length; i++) {
				table.setValue(i, (float) entry.getValue().values[cells[i]]);
			}
		}
	}
}
