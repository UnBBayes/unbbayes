package unbbayes.prs.undo;

import java.awt.Color;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Node;

/**
 * An undoable edit that changed one node's colour (issue #964), with no widget: it keeps the
 * colour before and after, writes one of them back on undo and redo, then runs an optional
 * refresh so a frontend can redraw. Like {@link NodePositionEdit}.
 */
public class NodeColorEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient Node node;
	private final Color before;
	private final Color after;
	private final String name;
	private final transient Runnable refresh;

	private NodeColorEdit(Node node, Color before, Color after, String name, Runnable refresh) {
		this.node = node;
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * The edit that took {@code node} from {@code before} to its colour now, or null if the colour
	 * did not change.
	 *
	 * @param node    the node, already recoloured
	 * @param before  its colour before
	 * @param name    the edit's name in the Edit menu, e.g. "Node Colour"
	 * @param refresh run after each undo and redo; may be null
	 */
	public static NodeColorEdit between(Node node, Color before, String name, Runnable refresh) {
		Color after = node.getColor();
		if (after == null ? before == null : after.equals(before)) {
			return null;
		}
		return new NodeColorEdit(node, before, after, name, refresh);
	}

	/** The node recoloured. */
	public Node getNode() {
		return node;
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

	private void apply(Color color) {
		try {
			node.setColor(color);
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
