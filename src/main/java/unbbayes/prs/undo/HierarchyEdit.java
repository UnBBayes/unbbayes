package unbbayes.prs.undo;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.SingleEntityNetwork;

/**
 * An undoable edit to a network's hierarchy of folders (issue #969), with no widget: it keeps
 * copies of the hierarchy before and after and puts a copy of one back on undo and redo, then runs
 * an optional refresh so a frontend can redraw. Like {@link NodePositionEdit}.
 */
public class HierarchyEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient SingleEntityNetwork network;
	private final NodeHierarchy before;
	private final NodeHierarchy after;
	private final String name;
	private final transient Runnable refresh;

	private HierarchyEdit(SingleEntityNetwork network, NodeHierarchy before, NodeHierarchy after, String name,
			Runnable refresh) {
		this.network = network;
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/** A copy of the network's hierarchy now, to pass to {@link #between} after changing it. */
	public static NodeHierarchy capture(SingleEntityNetwork network) {
		return network.getNodeHierarchy().copy();
	}

	/**
	 * The edit that took the network's hierarchy from {@code before} to what it is now, or null if
	 * it did not change (same labels, same tree, same node links).
	 *
	 * @param network the network, already changed
	 * @param before  its hierarchy before, from {@link #capture(SingleEntityNetwork)}
	 * @param name    the edit's name in the Edit menu
	 * @param refresh run after each undo and redo; may be null
	 */
	public static HierarchyEdit between(SingleEntityNetwork network, NodeHierarchy before, String name,
			Runnable refresh) {
		NodeHierarchy after = capture(network);
		if (same(before.getRoot(), after.getRoot())) {
			return null;
		}
		return new HierarchyEdit(network, before, after, name, refresh);
	}

	private static boolean same(NodeHierarchy.Entry a, NodeHierarchy.Entry b) {
		if (!a.getLabel().equals(b.getLabel()) || a.getNode() != b.getNode() || a.getChildCount() != b.getChildCount()) {
			return false;
		}
		for (int i = 0; i < a.getChildCount(); i++) {
			if (!same(a.getChildAt(i), b.getChildAt(i))) {
				return false;
			}
		}
		return true;
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		apply(before);
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		apply(after);
	}

	private void apply(NodeHierarchy hierarchy) {
		try {
			network.setNodeHierarchy(hierarchy.copy());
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
