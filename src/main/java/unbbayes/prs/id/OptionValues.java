package unbbayes.prs.id;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;

/**
 * The expected utility of each option of a decision, read from the junction tree after a propagation (#3531).
 * <p>
 * A junction tree of an influence diagram is made for one direction, towards its root: what isn't known yet is added up before the best
 * option is chosen (Jensen, Jensen and Dittmer, 1994). The messages back outwards are right as long as they only add up. For the only
 * open decision, and for the first of several, they do, so its own clique has its numbers.
 * <p>
 * For a later decision, a message back outwards would choose the best option of an earlier one before it adds up what is known only then.
 * So its number is the value at the root when it is settled on this option: <b>the best expected utility you can still reach if you
 * settle on this option now, whatever you learn before, and choose the best option everywhere else.</b> Only the messages from its clique
 * up to the root change with the option. They are calculated on copies: the tree and the findings stay as they are.
 */
final class OptionValues {

	/** What a clique tells its parent about the nodes that both have: their probabilities, and the expected utility under each. */
	private static final class Message {
		private final PotentialTable probabilities;
		private final PotentialTable utilities;
		/** The same if the two cliques have no node in common; the tables are empty then. */
		private double utility;

		Message(Clique clique, PotentialTable probabilities, PotentialTable utilities, List<Node> toRemove) {
			UtilityTable table = product(utilities, probabilities);
			if (toRemove.size() == probabilities.variableCount()) {
				utility = expectedUtility(table, toRemove, probabilities);
				this.probabilities = null;
				this.utilities = null;
				return;
			}
			this.probabilities = table.removeVariables(toRemove, probabilities);
			table.directOpTab(this.probabilities, PotentialTable.DIVISION_OPERATOR);
			this.utilities = table;
		}
	}

	private OptionValues() {
	}

	/**
	 * @param decision has its clique
	 * @return a number for each option; 0 for an option that the findings rule out, and for one that isn't chosen in a decision that is
	 *         made
	 */
	static float[] of(DecisionNode decision) {
		List<Clique> path = pathToRoot((Clique) decision.getAssociatedClique(), decision);
		// at the root, its own clique has the value at the root
		return path.size() > 1 && isAfterAnOpenOne(decision, path) ? atTheRoot(decision, path) : inItsClique(decision, path.get(0));
	}

	private static float[] inItsClique(DecisionNode decision, Clique clique) {
		PotentialTable probabilities = clique.getProbabilityFunction();
		List<INode> others = new ArrayList<INode>();
		for (int i = 0; i < probabilities.variableCount(); i++) {
			if (probabilities.getVariableAt(i) != decision) {
				others.add(probabilities.getVariableAt(i));
			}
		}
		// after the messages back outwards, the probabilities of an option don't add up to 1, so the division is always needed
		UtilityTable table = product(clique.getUtilityTable(), probabilities);
		table.directOpTab(table.removeVariables(others, probabilities), PotentialTable.DIVISION_OPERATOR);
		float[] values = new float[decision.getStatesSize()];
		for (int i = 0; i < values.length; i++) {
			if (!decision.hasEvidence() || decision.getEvidence() == i) {
				values[i] = table.getValue(i);
			}
		}
		return values;
	}

	/** @return the cliques from the one that is the nearest to the root among those with the decision, up to the root */
	private static List<Clique> pathToRoot(Clique clique, DecisionNode decision) {
		List<Clique> path = new ArrayList<Clique>();
		for (Clique next = clique; next != null; next = next.getParent()) {
			if (next.getNodesList().contains(decision)) {
				path.clear();
			}
			path.add(next);
		}
		return path;
	}

	/**
	 * What is known before an earlier decision can be further up than the decision itself, so it also counts when both are in one clique.
	 * @return whether an open decision on the way to the root is made before this one, or can be
	 */
	private static boolean isAfterAnOpenOne(DecisionNode decision, List<Clique> path) {
		Set<Node> later = new HashSet<Node>();
		collectDescendants(decision, later);
		for (Clique clique : path) {
			for (Node node : clique.getNodesList()) {
				if (node != decision && node instanceof DecisionNode && !((DecisionNode) node).hasEvidence() && !later.contains(node)) {
					return true;
				}
			}
		}
		return false;
	}

	private static void collectDescendants(Node node, Set<Node> found) {
		for (Node child : node.getChildren()) {
			if (found.add(child)) {
				collectDescendants(child, found);
			}
		}
	}

	private static float[] atTheRoot(DecisionNode decision, List<Clique> path) {
		// what each clique has told its parent already, which is in the parent's tables
		List<Message> told = new ArrayList<Message>();
		for (int i = 0; i < path.size() - 1; i++) {
			Clique clique = path.get(i);
			told.add(new Message(clique, clique.getProbabilityFunction(), clique.getUtilityTable(), notIn(path.get(i + 1), clique)));
		}
		float[] values = new float[decision.getStatesSize()];
		for (int option = 0; option < values.length; option++) {
			if (decision.hasEvidence() && decision.getEvidence() != option) {
				continue;
			}
			PotentialTable probabilities = (PotentialTable) path.get(0).getProbabilityFunction().clone();
			settle(probabilities, decision, option);
			PotentialTable utilities = path.get(0).getUtilityTable();
			for (int i = 0; i < told.size(); i++) {
				Clique parent = path.get(i + 1);
				Message now = new Message(path.get(i), probabilities, utilities, notIn(parent, path.get(i)));
				Message before = told.get(i);
				probabilities = (PotentialTable) parent.getProbabilityFunction().clone();
				utilities = (PotentialTable) parent.getUtilityTable().clone();
				if (now.probabilities == null) {
					for (int k = 0; k < utilities.tableSize(); k++) {
						utilities.setValue(k, (float) (utilities.getValue(k) + now.utility - before.utility));
					}
				} else {
					now.probabilities.directOpTab(before.probabilities, PotentialTable.DIVISION_OPERATOR);
					probabilities.opTab(now.probabilities, PotentialTable.PRODUCT_OPERATOR);
					now.utilities.directOpTab(before.utilities, PotentialTable.MINUS_OPERATOR);
					utilities.opTab(now.utilities, PotentialTable.PLUS_OPERATOR);
				}
			}
			values[option] = (float) expectedUtility(product(utilities, probabilities), path.get(path.size() - 1).getNodesList(), probabilities);
		}
		return values;
	}

	private static void settle(PotentialTable probabilities, DecisionNode decision, int option) {
		int index = probabilities.indexOfVariable(decision);
		for (int i = 0; i < probabilities.tableSize(); i++) {
			if (probabilities.getMultidimensionalCoord(i)[index] != option) {
				probabilities.setValue(i, 0);
			}
		}
	}

	private static List<Node> notIn(Clique parent, Clique clique) {
		List<Node> nodes = new ArrayList<Node>(clique.getNodesList());
		nodes.removeAll(parent.getNodesList());
		return nodes;
	}

	private static UtilityTable product(PotentialTable utilities, PotentialTable probabilities) {
		UtilityTable table = (UtilityTable) utilities.clone();
		table.directOpTab(probabilities, PotentialTable.PRODUCT_OPERATOR);
		return table;
	}

	/** @return the expected utility of a clique, with the best options of its open decisions; 0 if its findings are impossible */
	static double expectedUtility(Clique clique) {
		return expectedUtility(product(clique.getUtilityTable(), clique.getProbabilityFunction()), clique.getNodesList(),
				clique.getProbabilityFunction());
	}

	private static double expectedUtility(UtilityTable products, List<Node> nodes, PotentialTable probabilities) {
		Node last = nodes.get(nodes.size() - 1);
		PotentialTable left = products.removeVariables(nodes.subList(0, nodes.size() - 1), probabilities);
		boolean isChoice = last instanceof DecisionNode;
		double best = Double.NEGATIVE_INFINITY;
		double sum = 0;
		double all = 0;
		for (int i = 0; i < left.tableSize(); i++) {
			if (left.getValue(i) > 0) {
				best = Math.max(best, (double) products.getValue(i) / left.getValue(i));
				sum += products.getValue(i);
				all += left.getValue(i);
			}
		}
		return all == 0 ? 0 : isChoice ? best : sum / all;
	}
}
