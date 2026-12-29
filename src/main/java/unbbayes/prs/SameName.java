package unbbayes.prs;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Finds the node that has the same name in another network, table or clique (issue #37).
 * <p>
 * A copy of a network, a section of an MSBN and a table that somebody else made have nodes of their own. Whoever means "the
 * node that is called the same over there" says so with this class, and not with {@link Node#equals(Object)}, {@code contains},
 * {@code indexOf} or a map with nodes as keys: from Core 5.0 on a node is to be equal only to itself.
 * <p>
 * <b>The node itself comes first.</b> Where a list has two nodes with one name, {@link #indexOf(List, INode)} finds the very node
 * that was asked for, and only if it isn't there the first one with its name.
 * <p>
 * Within one network, where the node itself is meant, use {@code ==} or the usual collections.
 *
 * <pre>
 * ProbabilisticNetwork copy = original.clone();
 * Node inTheCopy = SameName.find(copy.getNodes(), node);   // not copy.getNodes().indexOf(node)
 * </pre>
 */
public final class SameName {

	private SameName() {
	}

	/**
	 * @param a a node, or null
	 * @param b a node, or null
	 * @return true if both are the same object, or two nodes with the same {@linkplain INode#getName() name}
	 */
	public static boolean same(INode a, INode b) {
		if (a == b) {
			return true;
		}
		if (a == null || b == null) {
			return false;
		}
		String name = a.getName();
		return name != null && name.equals(b.getName());
	}

	/**
	 * @param nodes the nodes to search
	 * @param node the node to look for
	 * @return the position of the node itself; if it isn't in the list, of the first node with its name; if there is none, -1
	 */
	public static int indexOf(List<? extends INode> nodes, INode node) {
		int named = -1;
		for (int i = 0; i < nodes.size(); i++) {
			INode each = nodes.get(i);
			if (each == node) {
				return i;
			}
			if (named < 0 && same(each, node)) {
				named = i;
			}
		}
		return named;
	}

	/**
	 * @param nodes the nodes to search
	 * @param node the node to look for
	 * @return the node itself if it is there; if not, the first node with its name; if there is none, null
	 */
	public static <N extends INode> N find(Collection<N> nodes, INode node) {
		N named = null;
		for (N each : nodes) {
			if (each == node) {
				return each;
			}
			if (named == null && same(each, node)) {
				named = each;
			}
		}
		return named;
	}

	/**
	 * @param nodes the nodes to search
	 * @param node the node to look for
	 * @return true if the node itself or one with its name is there
	 */
	public static boolean contains(Collection<? extends INode> nodes, INode node) {
		for (INode each : nodes) {
			if (same(each, node)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @param nodes the nodes to search
	 * @param wanted the nodes to look for
	 * @return true if {@link #contains(Collection, INode)} finds each of them
	 */
	public static boolean containsAll(Collection<? extends INode> nodes, Collection<? extends INode> wanted) {
		for (INode each : wanted) {
			if (!contains(nodes, each)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @param nodes the nodes to choose from; they and their order are kept
	 * @param others the nodes to look for
	 * @return a new list with those of the first nodes that {@link #contains(Collection, INode)} finds among the others
	 */
	public static <N extends INode> ArrayList<N> intersection(Collection<N> nodes, Collection<? extends INode> others) {
		ArrayList<N> ret = new ArrayList<N>();
		for (N each : nodes) {
			if (contains(others, each)) {
				ret.add(each);
			}
		}
		return ret;
	}

	/**
	 * Removes from the first nodes those that {@link #contains(Collection, INode)} finds among the others.
	 * @param nodes the nodes to remove from
	 * @param others the nodes to look for
	 * @return true if a node was removed
	 */
	public static boolean removeAll(Collection<? extends INode> nodes, Collection<? extends INode> others) {
		return nodes.removeIf(each -> contains(others, each));
	}

	/**
	 * Whether two edges, for example of a network and of its copy, connect nodes with the same names.
	 * {@link Edge#equals(Object)} means the same two nodes. An edge without a direction connects them both ways if the other
	 * has no direction either.
	 * @param a an edge, or null
	 * @param b an edge, or null
	 * @return true if both are the same object, or connect nodes with the same names
	 */
	public static boolean sameEdge(Edge a, Edge b) {
		if (a == b) {
			return true;
		}
		if (a == null || b == null) {
			return false;
		}
		return (same(a.getOriginNode(), b.getOriginNode()) && same(a.getDestinationNode(), b.getDestinationNode()))
				|| (!a.hasDirection() && !b.hasDirection()
						&& same(a.getOriginNode(), b.getDestinationNode()) && same(a.getDestinationNode(), b.getOriginNode()));
	}
}
