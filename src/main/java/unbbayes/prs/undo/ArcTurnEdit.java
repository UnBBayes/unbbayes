package unbbayes.prs.undo;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.NodeGroupSnapshot;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * Turning an arc: the parent becomes the child (issue #3483). {@link #turn} checks it first, as if the arc were drawn the
 * other way, and gives back the step that undoes it.
 * <p>
 * {@link Edge#changeDirection()} averages the old child's table over the parent it loses, so turning the arc a second time
 * doesn't bring its numbers back. This edit keeps the tables of both ends, before and after. It holds the same {@link Edge}
 * object, so the lines and the selection of a canvas stay valid.
 * <p>
 * It changes only the model; redrawing is the caller's job, through the {@code refresh} hook (issue #528).
 */
public final class ArcTurnEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** Why an arc can't be turned. */
	public enum Refusal {
		/** The parent also reaches the child another way, so the turned arc would close a cycle. */
		CYCLE,
		/** There is an arc the other way already. */
		ARC_EXISTS,
		/** The old child can't be a parent of the old parent, for example because it is a utility node. */
		PARENT_NOT_ALLOWED
	}

	/** What turning the arc changes at its two ends, besides the arc. */
	private static final class Ends {
		private final NodeGroupSnapshot.TableState tables;
		private final Map<ContinuousNode, CNNormalDistribution.Functions> functions =
				new IdentityHashMap<ContinuousNode, CNNormalDistribution.Functions>();
		private final Map<String, Object> counts = new LinkedHashMap<String, Object>();

		Ends(Network network, Node one, Node other) {
			tables = NodeGroupSnapshot.captureTables(Arrays.asList(one, other));
			for (Node node : Arrays.asList(one, other)) {
				if (node instanceof ContinuousNode) {
					ContinuousNode continuous = (ContinuousNode) node;
					functions.put(continuous, continuous.getCnNormalDistribution().getFunctions());
				}
				String key = countsOf(node);
				counts.put(key, network.getProperty(key));
			}
		}

		void restore(Network network) {
			tables.restore();
			for (Map.Entry<ContinuousNode, CNNormalDistribution.Functions> entry : functions.entrySet()) {
				entry.getKey().getCnNormalDistribution().setFunctions(entry.getValue());
			}
			for (Map.Entry<String, Object> entry : counts.entrySet()) {
				if (entry.getValue() == null) {
					network.removeProperty(entry.getKey());
				} else {
					network.addProperty(entry.getKey(), entry.getValue());
				}
			}
		}
	}

	private final transient Network network;
	private final transient Edge edge;
	private final transient Ends before;
	private final transient Ends after;
	private final String name;
	private final transient Runnable refresh;

	private ArcTurnEdit(Network network, Edge edge, Ends before, Ends after, String name, Runnable refresh) {
		this.network = network;
		this.edge = edge;
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * @param edge an arc of the network
	 * @return why it can't be turned, or null if it can
	 */
	public static Refusal refusal(Network network, Edge edge) {
		Node parent = edge.getOriginNode();
		Node child = edge.getDestinationNode();
		for (Edge other : network.getEdges()) {
			if (other.getOriginNode() == child && other.getDestinationNode() == parent) {
				return Refusal.ARC_EXISTS;
			}
		}
		if (!mayBeParent(child, parent)) {
			return Refusal.PARENT_NOT_ALLOWED;
		}
		return reachesAnotherWay(parent, child) ? Refusal.CYCLE : null;
	}

	/**
	 * The same check for an arc that isn't in the network yet. It looks only at what this arc adds: a network that has a cycle
	 * elsewhere can still be edited, and so repaired.
	 *
	 * @return {@link Refusal#ARC_EXISTS} if there is an arc between the two nodes, whichever way; {@link Refusal#CYCLE} if the
	 *         child leads to the parent, or is the parent; null if the arc can be added
	 */
	public static Refusal refusalOfNew(Network network, Node parent, Node child) {
		for (Edge other : network.getEdges()) {
			Node from = other.getOriginNode();
			Node to = other.getDestinationNode();
			if (from == parent && to == child || from == child && to == parent) {
				return Refusal.ARC_EXISTS;
			}
		}
		// there is no arc between them, so any way from the child to the parent goes through other nodes
		return parent == child || reachesAnotherWay(child, parent) ? Refusal.CYCLE : null;
	}

	/** The rules the networks check when they are compiled, and those of {@link ContinuousNode#addParent(Node)}. */
	private static boolean mayBeParent(Node parent, Node child) {
		if (parent.getType() == Node.UTILITY_NODE_TYPE) {
			return false;
		}
		if (parent.getType() == Node.CONTINUOUS_NODE_TYPE) {
			return child.getType() == Node.CONTINUOUS_NODE_TYPE;
		}
		return child.getType() != Node.CONTINUOUS_NODE_TYPE || parent.getType() == Node.PROBABILISTIC_NODE_TYPE;
	}

	/** True if the child can be reached from the parent without the arc between them. */
	private static boolean reachesAnotherWay(Node parent, Node child) {
		Set<Node> seen = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		seen.add(parent);
		Deque<Node> todo = new ArrayDeque<Node>();
		for (Node next : parent.getChildren()) {
			if (next != child) {
				todo.add(next);
			}
		}
		while (!todo.isEmpty()) {
			Node node = todo.poll();
			if (node == child) {
				return true;
			}
			if (seen.add(node)) {
				todo.addAll(node.getChildren());
			}
		}
		return false;
	}

	/**
	 * Turns the arc.
	 *
	 * @param network the network that holds the arc
	 * @param edge    the arc to turn
	 * @param name    what the step is called in the Edit menu, e.g. "Invert Edge"
	 * @param refresh run after each undo and redo; may be null
	 * @return the step to record; it is done already
	 * @throws IllegalArgumentException if the arc can't be turned: see {@link #refusal}, and a node of a plug-in may refuse its
	 *                                  new parent by itself. Nothing has changed then
	 */
	public static ArcTurnEdit turn(Network network, Edge edge, String name, Runnable refresh) {
		Refusal refusal = edge.isChangeDirectionSupported() ? refusal(network, edge) : Refusal.PARENT_NOT_ALLOWED;
		if (refusal != null) {
			throw new IllegalArgumentException("cannot turn " + edge + ": " + refusal);
		}
		Node parent = edge.getOriginNode();
		Node child = edge.getDestinationNode();
		Ends before = new Ends(network, parent, child);
		try {
			edge.changeDirection();
		} catch (IllegalArgumentException e) {
			before.restore(network); // changeDirection put the arc back, but not the order of the parents
			throw e;
		}
		if (network.isClearCountTablePropertiesOnStructureChange()) {
			// the counts belong to the old tables; adding and removing an arc drops them too
			network.removeProperty(countsOf(parent));
			network.removeProperty(countsOf(child));
		}
		return new ArcTurnEdit(network, edge, before, new Ends(network, parent, child), name, refresh);
	}

	private static String countsOf(Node node) {
		return CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName();
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		turnTo(before);
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		turnTo(after);
	}

	private void turnTo(Ends ends) {
		edge.changeDirection();
		ends.restore(network);
		if (refresh != null) {
			refresh.run();
		}
	}

	@Override
	public String getPresentationName() {
		return name;
	}
}
