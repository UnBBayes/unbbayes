package unbbayes.prs.undo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoableEdit;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.NodeGroupSnapshot;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.StateOrder;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * An undoable edit to one node's own properties (issue #12, ADR-002 slice 5): its name,
 * its description, its states (added, removed or renamed) and the values of its table.
 * <p>
 * The edit keeps the node as it was before and after, as two {@link State}s. A state holds
 * the name, the description, the state names, and the tables of the node and of its
 * children (adding or removing a state resizes the children's tables too). Undo and redo
 * write one of them back: they first add or remove states at the end until the count
 * matches, as the + and − buttons do, then rename the states, then write the saved values
 * over the tables. So the tables come back exactly, even when a state removal had thrown
 * values away.
 * <p>
 * Edits made with the same non-null burst key (e.g. cell edits while one table is shown)
 * coalesce into one step, see {@link #addEdit(UndoableEdit)}.
 * <p>
 * This is the undo backend (issue #528): it changes only the model, so the action layer,
 * the MCP server and the assistant use it without the GUI. Redrawing is the caller's job,
 * through the {@code refresh} hook. It moved here from {@code unbbayes.gui.undo}, where a
 * deprecated subclass keeps the old name for one release.
 */
public class NodeEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** A node's editable properties at one moment; see {@link #capture(Network, Node)}. */
	public static final class State {
		private final Network network;
		private final Node node;
		private final String name;
		private final String description;
		private final List<String> states;
		private final NodeGroupSnapshot.TableState tables;

		/** What the change after this state was taken does to the order of the states; null if it moves none. */
		private int[] order;
		/** What {@link #restore} has to do to the order of the states; null for none. */
		private int[] move;

		private State(Network network, Node node) {
			this.network = network;
			this.node = node;
			this.name = node.getName();
			this.description = node.getDescription();
			this.states = new ArrayList<String>(node.getStatesSize());
			for (int i = 0; i < node.getStatesSize(); i++) {
				states.add(node.getStateAt(i));
			}
			// the node's table, and its children's, which have a dimension per state of it
			List<Node> owners = new ArrayList<Node>();
			owners.add(node);
			owners.addAll(node.getChildren());
			this.tables = NodeGroupSnapshot.captureTables(owners);
		}

		/**
		 * Says that the change about to be made moves the node's states to other places (#2986). Only the names don't tell
		 * that from renaming them, which leaves the numbers, the counts and a finding where they are.
		 *
		 * @param order for each new place, the old place of its state, as for {@link StateOrder}
		 */
		public void moves(int[] order) {
			this.order = order.clone();
		}

		/** Whether {@link #moves} was called: the change keeps every state's name, so nothing that names one is renamed. */
		public boolean isMove() {
			return order != null;
		}

		/** The node this state belongs to. */
		public Node getNode() {
			return node;
		}

		/** The node's name. */
		public String getName() {
			return name;
		}

		/** The node's state names, in order. */
		public List<String> getStates() {
			return Collections.unmodifiableList(states);
		}

		/** True if nothing this class tracks differs between the two. */
		boolean sameAs(State other) {
			return node == other.node && equal(name, other.name)
					&& equal(description, other.description) && states.equals(other.states)
					&& tables.sameAs(other.tables);
		}

		private static boolean equal(Object a, Object b) {
			return a == null ? b == null : a.equals(b);
		}

		/**
		 * Writes this state back into the node.
		 *
		 * @throws IllegalStateException if the name is now used by another node, or the
		 *                               node will not take or drop a state (checked as it
		 *                               goes, so the node may be partly changed)
		 */
		void restore() {
			if (!equal(node.getName(), name)) {
				Node other = network.getNode(name);
				if (other != null && other != node) {
					throw new IllegalStateException("name already used: " + name);
				}
				node.setName(name);
			}
			String descriptionBefore = node.getDescription();
			node.setDescription(description);
			if (network instanceof SingleEntityNetwork && ((SingleEntityNetwork) network).getNodeHierarchy() != null) {
				// if its place among the folders followed the edit, it follows back (#2985)
				((SingleEntityNetwork) network).getNodeHierarchy().relabelLinked(node, descriptionBefore);
			}
			int countBefore = node.getStatesSize();
			// a finding follows its state by name when states come back or go (#2986)
			TreeVariable variable = node instanceof TreeVariable ? (TreeVariable) node : null;
			String observed = null;
			boolean negative = false;
			if (variable != null && countBefore != states.size() && variable.hasEvidence() && !variable.hasLikelihood()
					&& variable.getVectorFinding() == null) {
				observed = node.getStateAt(variable.getEvidence());
				negative = variable.isNegativeFinding();
			}
			// states that were moved are moved back, with their numbers and counts, instead of being renamed (#2986)
			if (move != null) {
				StateOrder.apply(network, variable, move);
			}
			// add or drop states at the end, as the + and − buttons do, so tables resize the
			// same way; a node that refuses (e.g. a utility node) would loop forever
			while (node.getStatesSize() > states.size()) {
				int count = node.getStatesSize();
				node.removeLastState();
				if (node.getStatesSize() == count) {
					throw new IllegalStateException("cannot remove a state of " + name);
				}
			}
			while (node.getStatesSize() < states.size()) {
				int count = node.getStatesSize();
				node.appendState(states.get(count));
				if (node.getStatesSize() == count) {
					throw new IllegalStateException("cannot add a state to " + name);
				}
			}
			for (int i = 0; i < states.size(); i++) {
				if (!equal(node.getStateAt(i), states.get(i))) {
					node.setStateAt(states.get(i), i);
				}
			}
			if (countBefore != states.size()) {
				// what SENController.insertState/removeState do for continuous children
				for (Node child : node.getChildren()) {
					if (child.getType() == Node.CONTINUOUS_NODE_TYPE) {
						((ContinuousNode) child).getCnNormalDistribution().refreshParents();
					}
				}
			}
			if (observed != null) {
				if (states.contains(observed)) {
					variable.addFinding(states.indexOf(observed), negative);
				} else {
					variable.resetEvidence();
				}
			}
			// now every table has the saved size again: put the saved values back
			tables.restoreTables();
			if (countBefore != states.size()) {
				// only then were the continuous children started again (#4974)
				tables.restoreDistributions();
			}
		}
	}

	/**
	 * The node's properties as they are now. Take it just before an edit and pass it to
	 * {@link #between} just after.
	 *
	 * @param network the network the node is in (to check names on undo)
	 * @param node    the node about to be edited
	 */
	public static State capture(Network network, Node node) {
		return new State(network, node);
	}

	private final State before;
	private State after;
	private final String name;
	private final transient Object burstKey;
	private final transient Runnable refresh;
	/** False once undone or redone: a new edit then starts a new step. */
	private boolean open = true;

	private NodeEdit(State before, State after, String name, Object burstKey, Runnable refresh) {
		this.before = before;
		this.after = after;
		this.name = name;
		this.burstKey = burstKey;
		this.refresh = refresh;
	}

	/**
	 * A copy of {@code other}, for subclasses that keep an old class name (the deprecated
	 * {@code unbbayes.gui.undo.NodeEdit}).
	 *
	 * @param other a new edit, not yet undone, redone or added to an undo manager
	 */
	protected NodeEdit(NodeEdit other) {
		this(other.before, other.after, other.name, other.burstKey, other.refresh);
	}

	/**
	 * The edit that takes the node from {@code before} to how it is now, or null if nothing
	 * changed (e.g. Enter in the name field without changing the name).
	 *
	 * @param before   {@link #capture} just before the edit
	 * @param name     the edit's name in the Edit menu, e.g. "Rename"
	 * @param burstKey edits with the same non-null key, made one after another, become one
	 *                 step; null to never coalesce
	 * @param refresh  run after each undo and redo, e.g. to redraw and show the node; may be
	 *                 null
	 */
	public static NodeEdit between(State before, String name, Object burstKey, Runnable refresh) {
		State now = new State(before.network, before.node);
		if (before.order != null) {
			// restoring the state before takes the states back, restoring the state after moves them again
			now.move = before.order;
			before.move = new int[before.order.length];
			for (int place = 0; place < before.order.length; place++) {
				before.move[before.order[place]] = place;
			}
		}
		if (now.sameAs(before)) {
			return null;
		}
		return new NodeEdit(before, now, name, burstKey, refresh);
	}

	/** The node edited. */
	public Node getNode() {
		return before.node;
	}

	/** The node as it was before the edit. */
	public State getBefore() {
		return before;
	}

	/** The node as it was after the edit (after the last edit coalesced into this one). */
	public State getAfter() {
		return after;
	}

	/**
	 * Coalescing (ADR-002: typing is one step): absorbs {@code anEdit} if it is a
	 * {@link NodeEdit} of the same node, with the same name and the same non-null burst key,
	 * and this edit has not been undone or redone since it was made. This step then goes
	 * from this edit's "before" to {@code anEdit}'s "after".
	 */
	@Override
	public boolean addEdit(UndoableEdit anEdit) {
		if (!open || burstKey == null || !(anEdit instanceof NodeEdit)) {
			return false;
		}
		NodeEdit next = (NodeEdit) anEdit;
		if (next.burstKey != burstKey || next.before.node != before.node || !name.equals(next.name)) {
			return false;
		}
		after = next.after;
		next.die();
		return true;
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		open = false;
		try {
			apply(before);
		} catch (IllegalStateException e) {
			CannotUndoException failure = new CannotUndoException();
			failure.initCause(e);
			throw failure;
		}
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		open = false;
		try {
			apply(after);
		} catch (IllegalStateException e) {
			CannotRedoException failure = new CannotRedoException();
			failure.initCause(e);
			throw failure;
		}
	}

	/** Writes {@code state} back, then refreshes. */
	private void apply(State state) {
		try {
			state.restore();
			// the step changed a continuous node's numbers, e.g. a typed mean (#4974)
			if (!before.tables.sameDistributions(after.tables)) {
				state.tables.restoreDistributions();
			}
		} finally {
			if (refresh != null) {
				refresh.run();
			}
		}
	}

	@Override
	public String getPresentationName() {
		return name;
	}
}
