package unbbayes.gui.undo;

import unbbayes.prs.Network;
import unbbayes.prs.bn.NodeGroupSnapshot;

/**
 * The old name of {@link unbbayes.prs.undo.NodeGroupEdit}, kept so plug-ins and open branches
 * still compile (issue #528).
 *
 * @deprecated since 4.37.57; use {@link unbbayes.prs.undo.NodeGroupEdit}. To be removed in
 *             the release after.
 */
@Deprecated
public class NodeGroupEdit extends unbbayes.prs.undo.NodeGroupEdit {

	private static final long serialVersionUID = 1L;

	/** See {@link unbbayes.prs.undo.NodeGroupEdit#NodeGroupEdit(NodeGroupSnapshot, Network, boolean, String, Runnable)}. */
	public NodeGroupEdit(NodeGroupSnapshot snapshot, Network network, boolean removedByEdit, String name,
			Runnable refresh) {
		super(snapshot, network, removedByEdit, name, refresh);
	}

	/**
	 * See
	 * {@link unbbayes.prs.undo.NodeGroupEdit#NodeGroupEdit(NodeGroupSnapshot, Network, boolean, String, Runnable, NodeGroupSnapshot.TableState)}.
	 */
	public NodeGroupEdit(NodeGroupSnapshot snapshot, Network network, boolean removedByEdit, String name,
			Runnable refresh, NodeGroupSnapshot.TableState removedState) {
		super(snapshot, network, removedByEdit, name, refresh, removedState);
	}
}
