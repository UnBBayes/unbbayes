package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * Everything needed to take a group of nodes (and/or arcs) out of a network and put them
 * back exactly as they were: the basis of undo and redo for delete, cut and paste (issue
 * #12, ADR-002).
 * <p>
 * Removing a node from a {@link Network} does more than drop it from the node list: every
 * arc touching it goes, each child's table loses the node as a variable (its values are
 * averaged away), and the node's own table loses its parents. So the snapshot keeps, taken
 * <em>before</em> the removal:
 * <ul>
 * <li>the node objects themselves (so selections and other references stay valid after
 * undo; positions, names, states and descriptions live on them and are untouched by
 * removal);</li>
 * <li>every arc that touches the group, in network order;</li>
 * <li>the table (variable order and values) of every node in the group and of every node
 * outside it whose table includes a group node, i.e. its children;</li>
 * <li>the means, variances and constants of every old continuous node ({@link ContinuousNode}) among those, which has no table:
 * a change of its parents, or of their number of states, starts them again (#4974).</li>
 * </ul>
 * {@link #restoreInto(Network)} adds the nodes and arcs back, then writes each saved table
 * into the node's current table, mapping values by variable (arcs come back in a different
 * order than they were first drawn, so the variable order can differ).
 * <p>
 * Plain model code: no Swing, so it is tested without a display.
 */
public final class NodeGroupSnapshot {

	/** A table as it was: its variables in order, and its values. */
	private static final class SavedTable {
		final Node owner;
		final List<INode> variables;
		final float[] values;
		/** owner.getParents() as it was; not always in table order (e.g. after loading NET) */
		final List<Node> parents;

		SavedTable(Node owner, PotentialTable table) {
			this.owner = owner;
			this.parents = new ArrayList<Node>(owner.getParents());
			this.variables = new ArrayList<INode>(table.variableCount());
			for (int i = 0; i < table.variableCount(); i++) {
				variables.add(table.getVariableAt(i));
			}
			this.values = new float[table.tableSize()];
			for (int i = 0; i < values.length; i++) {
				values[i] = table.getValue(i);
			}
		}
	}

	/** The distribution of an old continuous node as it was. */
	private static final class SavedFunctions {
		final ContinuousNode owner;
		CNNormalDistribution.Functions functions;

		SavedFunctions(ContinuousNode owner) {
			this.owner = owner;
			this.functions = owner.getCnNormalDistribution().getFunctions();
		}

		/** Writes the numbers back, if the node has the parents it had ({@link CNNormalDistribution#setFunctions}). */
		void restore() {
			owner.getCnNormalDistribution().setFunctions(functions);
		}
	}

	/**
	 * The tables of some nodes, saved so they can be put back later; see
	 * {@link #captureTables(Collection)}.
	 */
	public static final class TableState {
		private final List<SavedTable> tables;

		private final List<SavedFunctions> functions;

		private TableState(List<SavedTable> tables, List<SavedFunctions> functions) {
			this.tables = tables;
			this.functions = functions;
		}

		/**
		 * Writes the saved tables back, with the saved variable order, values and parent
		 * order. A node whose table no longer has exactly the saved variables is left as it
		 * is (see {@link NodeGroupSnapshot#restoreInto(Network)}).
		 */
		public void restore() {
			restoreTables();
			// last, because a change of the parents starts these numbers again
			restoreDistributions();
		}

		/** Writes back the tables only, not the distributions of the old continuous nodes. */
		public void restoreTables() {
			for (SavedTable saved : tables) {
				restoreTable(saved);
			}
		}

		/**
		 * Writes back the distributions of the old continuous nodes. Only for an edit that had started them again: a mean or variance
		 * typed since isn't a step of its own, so writing them back at any other time would lose it (#4974).
		 */
		public void restoreDistributions() {
			for (SavedFunctions saved : functions) {
				saved.restore();
			}
		}

		/** @return whether {@code other} holds the same distributions for the same continuous nodes */
		public boolean sameDistributions(TableState other) {
			if (functions.size() != other.functions.size()) {
				return false;
			}
			for (int i = 0; i < functions.size(); i++) {
				if (functions.get(i).owner != other.functions.get(i).owner
						|| !functions.get(i).functions.sameAs(other.functions.get(i).functions)) {
					return false;
				}
			}
			return true;
		}

		/**
		 * Takes the distributions again, as they are now. For a step that goes back and forth: call it when leaving the state that this
		 * one holds, so that a mean or variance typed there, which is no step of its own, comes back with it (#4974).
		 */
		public void takeDistributions() {
			for (SavedFunctions saved : functions) {
				saved.functions = saved.owner.getCnNormalDistribution().getFunctions();
			}
		}

		/**
		 * True if {@code other} saved the same tables and distributions with the same content: the same owners
		 * (the same objects, in the same order), variables, values and parent order. Used to
		 * tell whether an edit changed any table (issue #12, slice 5).
		 */
		public boolean sameAs(TableState other) {
			if (other == null || other.tables.size() != tables.size() || !sameDistributions(other)) {
				return false;
			}
			for (int i = 0; i < tables.size(); i++) {
				SavedTable a = tables.get(i);
				SavedTable b = other.tables.get(i);
				if (a.owner != b.owner || !sameObjects(a.variables, b.variables)
						|| !sameObjects(a.parents, b.parents)
						// compares bits, so NaN equals NaN and the check is exact
						|| !Arrays.equals(a.values, b.values)) {
					return false;
				}
			}
			return true;
		}

		/** True if both lists hold the same objects in the same order (not {@code equals}). */
		private static boolean sameObjects(List<?> a, List<?> b) {
			if (a.size() != b.size()) {
				return false;
			}
			for (int i = 0; i < a.size(); i++) {
				if (a.get(i) != b.get(i)) {
					return false;
				}
			}
			return true;
		}
	}

	/**
	 * Saves the tables of {@code owners} as they are now. Used where removing a group alone
	 * would not give back the earlier tables exactly: undoing an added arc removes the
	 * parent from the child's table by averaging, which is not the table the child had
	 * before (e.g. if the user edited the bigger table meanwhile). Nodes without a table we
	 * can copy are skipped.
	 *
	 * @param owners nodes whose tables to save; duplicates are saved once
	 */
	public static TableState captureTables(Collection<? extends Node> owners) {
		Set<Node> seen = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		List<SavedTable> tables = new ArrayList<SavedTable>();
		for (Node owner : owners) {
			PotentialTable table = SelectionSnapshot.tableOf(owner);
			if (table != null && seen.add(owner)) {
				tables.add(new SavedTable(owner, table));
			}
		}
		return new TableState(tables, functionsOf(owners));
	}

	/** @return the distributions of the old continuous nodes among these, each once */
	private static List<SavedFunctions> functionsOf(Collection<? extends Node> owners) {
		Set<Node> seen = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		List<SavedFunctions> functions = new ArrayList<SavedFunctions>();
		for (Node owner : owners) {
			if (owner instanceof ContinuousNode && seen.add(owner)) {
				functions.add(new SavedFunctions((ContinuousNode) owner));
			}
		}
		return functions;
	}

	private final List<Node> nodes;
	private final List<Edge> edges;
	private final List<Edge> explicitEdges;
	private final List<SavedTable> tables;

	/** The nodes whose tables or distributions the removal changes. */
	private final List<Node> owners;
	/** Taken again at each removal, so that putting back gives what was there then. */
	private List<SavedFunctions> functions;

	private NodeGroupSnapshot(List<Node> nodes, List<Edge> edges, List<Edge> explicitEdges,
			List<SavedTable> tables, List<Node> owners) {
		this.owners = owners;
		this.functions = functionsOf(owners);
		this.nodes = nodes;
		this.edges = edges;
		this.explicitEdges = explicitEdges;
		this.tables = tables;
	}

	/**
	 * Captures {@code nodes} and {@code arcs} of {@code network} as they are now.
	 *
	 * @param network the network they belong to
	 * @param nodes   nodes to capture (with every arc touching them); may be empty
	 * @param arcs    arcs to capture on their own, e.g. arcs selected for deletion whose ends
	 *                stay; arcs already touching {@code nodes} are fine too; may be empty
	 */
	public static NodeGroupSnapshot capture(Network network, Collection<? extends Node> nodes,
			Collection<Edge> arcs) {
		Set<Node> group = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		group.addAll(nodes);
		Set<Edge> explicit = Collections.newSetFromMap(new IdentityHashMap<Edge, Boolean>());
		explicit.addAll(arcs);

		// every arc touching the group, plus the explicit ones, in network order
		List<Edge> touching = new ArrayList<Edge>();
		for (Edge edge : network.getEdges()) {
			if (group.contains(edge.getOriginNode()) || group.contains(edge.getDestinationNode())
					|| explicit.contains(edge)) {
				touching.add(edge);
			}
		}

		// tables that removal changes: the group's own, and the destinations of those arcs
		Map<Node, SavedTable> saved = new IdentityHashMap<Node, SavedTable>();
		List<SavedTable> tables = new ArrayList<SavedTable>();
		List<Node> owners = new ArrayList<Node>(nodes);
		for (Edge edge : touching) {
			owners.add(edge.getDestinationNode());
		}
		for (Node owner : owners) {
			PotentialTable table = SelectionSnapshot.tableOf(owner);
			if (table != null && !saved.containsKey(owner)) {
				SavedTable entry = new SavedTable(owner, table);
				saved.put(owner, entry);
				tables.add(entry);
			}
		}
		return new NodeGroupSnapshot(new ArrayList<Node>(nodes), touching,
				new ArrayList<Edge>(arcs), tables, owners);
	}

	/** The captured nodes, in the order given to {@link #capture}. */
	public List<Node> getNodes() {
		return Collections.unmodifiableList(nodes);
	}

	/** Every captured arc, in network order. */
	public List<Edge> getEdges() {
		return Collections.unmodifiableList(edges);
	}

	/**
	 * Removes the captured nodes and arcs from {@code network}, as deleting them in the
	 * editor would. Used to redo a delete and to undo a paste.
	 */
	public void removeFrom(Network network) {
		// a mean or variance typed since isn't a step of its own: keep what is there now (#4974)
		functions = functionsOf(owners);
		for (Edge edge : explicitEdges) {
			if (network.getEdges().contains(edge)) {
				network.removeEdge(edge);
			}
		}
		for (Node node : nodes) {
			network.removeNode(node);
		}
	}

	/**
	 * Puts the captured nodes, arcs and tables back into {@code network}. Used to undo a
	 * delete and to redo a paste.
	 *
	 * @throws IllegalStateException if a node's name is now taken by another node (checked
	 *                               before anything changes), or an arc can no longer be
	 *                               added (the network may then be partly restored)
	 */
	public void restoreInto(Network network) {
		// check every name first, so a conflict changes nothing
		for (Node node : nodes) {
			if (network.getNode(node.getName()) != null) {
				throw new IllegalStateException("name already used: " + node.getName());
			}
		}
		for (Node node : nodes) {
			// Network.removeNode leaves the removed node's own parent and child lists as they
			// were; clear them, or re-adding the arcs below would list each one twice
			for (Node parent : new ArrayList<Node>(node.getParents())) {
				node.removeParent(parent);
			}
			for (Node child : new ArrayList<Node>(node.getChildren())) {
				node.removeChild(child);
			}
			network.addNode(node);
		}
		Set<Node> present = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		present.addAll(network.getNodes());
		for (Edge edge : edges) {
			if (!present.contains(edge.getOriginNode()) || !present.contains(edge.getDestinationNode())) {
				continue; // the other end has gone since (e.g. deleted later): skip this arc
			}
			try {
				network.addEdge(edge);
			} catch (InvalidParentException e) {
				throw new IllegalStateException("cannot restore arc " + edge, e);
			}
		}
		for (SavedTable saved : tables) {
			restoreTable(saved);
		}
		for (SavedFunctions saved : functions) {
			saved.restore();
		}
	}

	/**
	 * Puts a saved table back: the same variables in the same order (arcs re-added above
	 * appended their parent at the end, so the order can differ), the same values, and the
	 * owner's parent list in its saved order. Skipped if the table no longer has exactly the
	 * saved variables (e.g. an arc could not be restored), or not the saved size (a
	 * variable has another number of states now): better a default table than values in
	 * the wrong cells.
	 */
	private static void restoreTable(SavedTable saved) {
		PotentialTable table = SelectionSnapshot.tableOf(saved.owner);
		if (table == null || table.variableCount() != saved.variables.size()) {
			return;
		}
		Set<INode> now = Collections.newSetFromMap(new IdentityHashMap<INode, Boolean>());
		for (int i = 0; i < table.variableCount(); i++) {
			now.add(table.getVariableAt(i));
		}
		for (INode variable : saved.variables) {
			if (!now.contains(variable)) {
				return;
			}
		}
		// A variable's number of states can differ from when the table was saved (e.g. a state
		// added since): the values would not fit, so leave the table as it is
		if (table.tableSize() != saved.values.length) {
			return;
		}
		// Same variables and size: relabel the columns in the saved order
		// (setVariableAt does not move data) and write the saved values over all of them.
		for (int i = 0; i < saved.variables.size(); i++) {
			table.setVariableAt(i, saved.variables.get(i));
		}
		for (int i = 0; i < saved.values.length; i++) {
			table.setValue(i, saved.values[i]);
		}
		// Node.getParents() in its saved order too (re-adding arcs appended them)
		Set<Node> parentsNow = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		parentsNow.addAll(saved.owner.getParents());
		if (!parentsNow.containsAll(saved.parents) || parentsNow.size() != saved.parents.size()) {
			return; // a parent could not be restored; leave the order as it is
		}
		for (Node parent : saved.parents) {
			saved.owner.removeParent(parent);
			try {
				saved.owner.addParent(parent);
			} catch (InvalidParentException e) {
				throw new IllegalStateException("cannot restore parent " + parent, e);
			}
		}
	}
}
