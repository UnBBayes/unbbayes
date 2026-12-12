package unbbayes.gui.undo;

import unbbayes.prs.Network;
import unbbayes.prs.Node;

/**
 * The old name of {@link unbbayes.prs.undo.NodeEdit}, kept so plug-ins and open branches still
 * compile (issue #528). {@code NodeEdit.State} and {@code NodeEdit.capture} still resolve here
 * through inheritance; {@link #between} is redeclared so it keeps returning this type.
 *
 * @deprecated since 4.37.57; use {@link unbbayes.prs.undo.NodeEdit}. To be removed in the
 *             release after.
 */
@Deprecated
public class NodeEdit extends unbbayes.prs.undo.NodeEdit {

	private static final long serialVersionUID = 1L;

	private NodeEdit(unbbayes.prs.undo.NodeEdit edit) {
		super(edit);
	}

	/** See {@link unbbayes.prs.undo.NodeEdit#capture(Network, Node)}. */
	public static State capture(Network network, Node node) {
		return unbbayes.prs.undo.NodeEdit.capture(network, node);
	}

	/**
	 * See {@link unbbayes.prs.undo.NodeEdit#between(unbbayes.prs.undo.NodeEdit.State, String, Object, Runnable)};
	 * the same edit, under the old class name.
	 *
	 * @return the edit, or null if nothing changed
	 */
	public static NodeEdit between(State before, String name, Object burstKey, Runnable refresh) {
		unbbayes.prs.undo.NodeEdit edit = unbbayes.prs.undo.NodeEdit.between(before, name, burstKey, refresh);
		return edit == null ? null : new NodeEdit(edit);
	}
}
