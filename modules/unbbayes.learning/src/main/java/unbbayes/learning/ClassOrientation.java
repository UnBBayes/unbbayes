package unbbayes.learning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Node;
import unbbayes.util.Debug;

/**
 * Gives a direction to the edges a learner leaves undirected, so the learned structure is a DAG of its Markov
 * equivalence class (#391, #1672), and tells whether a DAG changed afterwards is still in that class (#1906).
 * <p>
 * GES, PC-stable and CBL-B return an edge whose direction the data cannot tell as <em>mutual parents</em>: each
 * end lists the other as a parent. A probability table needs one direction, so before the tables are learned one
 * of the two parents is dropped. The direction comes from {@link #acyclicOrientation(List)} (Dor and Tarsi's
 * extension, {@link Pdag#toDag()}): every one-way arc is kept, no cycle is closed and, when the graph is a class
 * (a CPDAG), no v-structure is added, so the DAG is in the same class.
 * <p>
 * Both ways to learn use it, so they give the same network: the Java API
 * ({@link TextModeLearningToolkit#instantiateProbabilisticNetwork(List)}, #1672) and Tools &gt; Learning
 * ({@link ProbabilisticController}, #1906).
 */
public final class ClassOrientation {

	private ClassOrientation() {
	}

	/**
	 * Directions for the learned arcs that keep the network acyclic (#391).
	 * <p>
	 * IC learners and GES return an edge they cannot orient as mutual parents: CBL-B always, PC-stable and GES
	 * for their CPDAG. Keeping whichever parent was visited first could close a directed cycle together with the
	 * arcs the learner did orient (CBL-B on contact-lenses: age -&gt; contact -&gt; astigmatism -&gt; age), and the
	 * network then failed to compile; on Chest_Clinic it made Fumante a common effect of Cance and Bronquite,
	 * a v-structure the class does not have (#1672). Here the graph is extended to a DAG with {@link Pdag#toDag()}
	 * (Dor and Tarsi), which keeps every one-way arc and orients the mutual pairs without a cycle and without a
	 * new v-structure; if the graph has no consistent extension it still returns a DAG, and the steps it took
	 * are logged.
	 *
	 * @param nodes the learned variables, with their parents
	 * @return the DAG to follow, or null when no pair of nodes are mutual parents (nothing to choose)
	 */
	static Pdag acyclicOrientation(List<? extends Node> nodes) {
		Pdag graph = new Pdag(names(nodes));
		boolean mutual = false;
		for (Node child : nodes) {
			if (child == null) {
				continue;
			}
			for (Node parent : child.getParents()) {
				if (graph.indexOf(parent.getName()) < 0 || parent.getName().equals(child.getName())) {
					continue;
				}
				if (parent.getParents().contains(child)) {
					graph.addUndirected(parent.getName(), child.getName());
					mutual = true;
				} else {
					graph.addDirected(parent.getName(), child.getName());
				}
			}
		}
		if (!mutual) {
			return null;
		}
		Pdag.DagExtension extension = graph.toDag();
		for (String warning : extension.getWarnings()) {
			Debug.println(ClassOrientation.class, "Orienting the learned edges: " + warning);
		}
		return extension.getDag();
	}

	/**
	 * Gives every pair of mutual parents the direction of {@link #acyclicOrientation(List)}: of the two parent
	 * links, the one against that direction is removed from the parent list. Nothing else changes; the children
	 * lists are not touched (the learners leave them empty; the network builders fill them).
	 *
	 * @param nodes the learned variables, with their parents; changed in place
	 * @return the edges the learner left undirected, each as {@code {parent, child}} in the direction now kept:
	 *         the arcs a DAG of the class may point either way (as long as no v-structure is added). Empty when
	 *         there were no mutual parents.
	 */
	public static List<Node[]> orientMutualParents(List<? extends Node> nodes) {
		Pdag orientation = acyclicOrientation(nodes);
		if (orientation == null) {
			return Collections.emptyList();
		}
		List<Node[]> reversible = new ArrayList<Node[]>();
		for (Node child : nodes) {
			if (child == null) {
				continue;
			}
			List<Node> parents = child.getParents();
			for (int j = 0; j < parents.size(); j++) {
				Node parent = parents.get(j);
				if (parent == child || !parent.getParents().contains(child)) {
					continue;
				}
				// mutual parents: keep the link the orientation keeps, drop the other one
				if (orientation.isDirected(child.getName(), parent.getName())) {
					parents.remove(j);
					j--;
					reversible.add(new Node[] { child, parent });
				} else {
					parent.getParents().remove(child);
					reversible.add(new Node[] { parent, child });
				}
			}
		}
		return reversible;
	}

	/**
	 * @param nodes variables with their parents
	 * @return the graph of their parent links, every one an arc (mutual parents give two arcs, which
	 *         {@link Pdag} keeps as the last one added); nodes not in the list are left out
	 */
	public static Pdag graphOf(List<? extends Node> nodes) {
		Pdag graph = new Pdag(names(nodes));
		for (Node child : nodes) {
			if (child == null) {
				continue;
			}
			for (Node parent : child.getParents()) {
				if (graph.indexOf(parent.getName()) >= 0 && !parent.getName().equals(child.getName())) {
					graph.addDirected(parent.getName(), child.getName());
				}
			}
		}
		return graph;
	}

	/**
	 * Whether reversing arcs took a DAG out of its equivalence class (#1906): the two graphs join the same
	 * pairs of nodes, both are acyclic, and their classes differ, that is a reversal added or removed a
	 * v-structure (two arcs into one node from two nodes that are not joined), or reversed an arc every DAG of
	 * the class points the same way.
	 * <p>
	 * Graphs that join different pairs (an arc was added or removed, which changes the class on purpose) and a
	 * graph with a cycle (which does not compile, and says so) are not reported here: the answer is false.
	 *
	 * @param proposed the DAG the learner proposed, from {@link #graphOf(List)}
	 * @param changed  the same variables after the user's changes, from {@link #graphOf(List)}
	 * @return true when only the directions changed and the result is no longer in the proposed DAG's class
	 * @throws IllegalArgumentException if the graphs do not have the same variables
	 */
	public static boolean leftTheClass(Pdag proposed, Pdag changed) {
		if (!proposed.getNames().equals(changed.getNames())) {
			throw new IllegalArgumentException(proposed.getNames() + " and " + changed.getNames());
		}
		for (int i = 0; i < proposed.size(); i++) {
			for (int j = i + 1; j < proposed.size(); j++) {
				if (proposed.isAdjacent(i, j) != changed.isAdjacent(i, j)) {
					return false;
				}
			}
		}
		if (proposed.hasDirectedCycle() || changed.hasDirectedCycle()) {
			return false;
		}
		return !proposed.toCpdag().getEdges().equals(changed.toCpdag().getEdges());
	}

	/** @return the names of the nodes, in order, skipping nulls */
	private static List<String> names(List<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			if (node != null) {
				names.add(node.getName());
			}
		}
		return names;
	}
}
