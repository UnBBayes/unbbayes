package unbbayes.gui.undo;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Network;
import unbbayes.prs.Node;

/**
 * An undoable change of one text property of a node: its name or its description (issue #12,
 * ADR-002 slice 5). One edit per committed change (Enter in the field, or finishing in-place
 * editing on the canvas), not per keystroke.
 * <p>
 * Undo and redo set the value with {@link Node#setName(String)} or
 * {@link Node#setDescription(String)}. Renaming fires the node's name-change event, which
 * keeps the network's name index current, so {@link Network#getNode(String)} finds the node
 * under its restored name.
 */
public class NodePropertyEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** Which property was changed. */
	public enum Property {
		/** {@link Node#getName()}; must stay unique in the network. */
		NAME,
		/** {@link Node#getDescription()}; free text. */
		DESCRIPTION
	}

	private final transient Node node;
	private final transient Network network;
	private final Property property;
	private final String before;
	private final String after;
	private final String presentationName;
	private final transient Runnable refresh;

	/**
	 * @param node             the node changed
	 * @param network          its network; used to check that a restored name is still free
	 *                         (may be null to skip the check)
	 * @param property         which property changed
	 * @param before           the value before the change
	 * @param after            the value after it
	 * @param presentationName the edit's name in the Edit menu, e.g. "Rename"
	 * @param refresh          run after each undo and redo, e.g. to redraw; may be null
	 */
	public NodePropertyEdit(Node node, Network network, Property property, String before,
			String after, String presentationName, Runnable refresh) {
		this.node = node;
		this.network = network;
		this.property = property;
		this.before = before;
		this.after = after;
		this.presentationName = presentationName;
		this.refresh = refresh;
	}

	/** True if the value really changed; callers record nothing otherwise. */
	public static boolean isChange(String before, String after) {
		return before == null ? after != null : !before.equals(after);
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		try {
			set(before);
		} catch (IllegalStateException e) {
			CannotUndoException failure = new CannotUndoException();
			failure.initCause(e);
			throw failure;
		}
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		try {
			set(after);
		} catch (IllegalStateException e) {
			CannotRedoException failure = new CannotRedoException();
			failure.initCause(e);
			throw failure;
		}
	}

	/**
	 * Sets the property to {@code value}, then refreshes.
	 *
	 * @throws IllegalStateException if {@code value} is a name another node now has (e.g.
	 *                               a node added later, which undo does not undo first);
	 *                               nothing changes then
	 */
	private void set(String value) {
		if (property == Property.NAME && network != null) {
			Node holder = network.getNode(value);
			if (holder != null && holder != node) {
				throw new IllegalStateException("name already used: " + value);
			}
		}
		try {
			if (property == Property.NAME) {
				node.setName(value);
			} else {
				node.setDescription(value);
			}
		} finally {
			if (refresh != null) {
				refresh.run();
			}
		}
	}

	@Override
	public String getPresentationName() {
		return presentationName;
	}
}
