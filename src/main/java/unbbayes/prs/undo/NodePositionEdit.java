package unbbayes.prs.undo;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Node;

/**
 * An undoable edit that moved one node on the canvas (issue #613), with no widget: it keeps
 * where the node was and where it went, and writes one of them back on undo and redo, then
 * runs an optional refresh so a frontend can redraw. The editor's drag edit
 * ({@code unbbayes.gui.undo.NodeBoundsEdit}) does the same for shapes and sizes.
 */
public class NodePositionEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient Node node;
	private final double oldX;
	private final double oldY;
	private final double newX;
	private final double newY;
	private final String name;
	private final transient Runnable refresh;

	private NodePositionEdit(Node node, double oldX, double oldY, double newX, double newY, String name,
			Runnable refresh) {
		this.node = node;
		this.oldX = oldX;
		this.oldY = oldY;
		this.newX = newX;
		this.newY = newY;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * The edit that took {@code node} from the given position to where it is now, or null if
	 * it did not move.
	 *
	 * @param node    the node, already moved
	 * @param oldX    its x before
	 * @param oldY    its y before
	 * @param name    the edit's name in the Edit menu, e.g. "Move Node"
	 * @param refresh run after each undo and redo; may be null
	 */
	public static NodePositionEdit between(Node node, double oldX, double oldY, String name, Runnable refresh) {
		double newX = node.getPosition().getX();
		double newY = node.getPosition().getY();
		if (newX == oldX && newY == oldY) {
			return null;
		}
		return new NodePositionEdit(node, oldX, oldY, newX, newY, name, refresh);
	}

	/** The node moved. */
	public Node getNode() {
		return node;
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		apply(oldX, oldY);
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		apply(newX, newY);
	}

	private void apply(double x, double y) {
		try {
			node.setPosition(x, y);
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
