package unbbayes.gui.undo;

import java.awt.geom.Rectangle2D;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Node;

/**
 * An undoable edit that moved and/or resized nodes: one drag of one or more selected
 * nodes, or one resize with a handle, is one step (issue #12, ADR-002 slice 4), however
 * many pixels the shapes went through on the way.
 * <p>
 * It only stores where each node was and where it ended up ({@link Node#getPosition()},
 * the shape's top-left corner, and {@link Node#getWidth()}/{@link Node#getHeight()}).
 * Undo and redo write those back into the nodes and run a refresh, which redraws the
 * shapes from the nodes.
 */
public class NodeBoundsEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient Map<Node, Rectangle2D.Double> before;
	private final transient Map<Node, Rectangle2D.Double> after;
	private final String name;
	private final transient Runnable refresh;

	private NodeBoundsEdit(Map<Node, Rectangle2D.Double> before, Map<Node, Rectangle2D.Double> after,
			String name, Runnable refresh) {
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * The position and size of each node now, keyed by the node object (not by name:
	 * {@link Node#equals} compares names).
	 */
	public static Map<Node, Rectangle2D.Double> capture(Collection<? extends Node> nodes) {
		Map<Node, Rectangle2D.Double> bounds = new IdentityHashMap<Node, Rectangle2D.Double>();
		for (Node node : nodes) {
			bounds.put(node, boundsOf(node));
		}
		return bounds;
	}

	private static Rectangle2D.Double boundsOf(Node node) {
		return new Rectangle2D.Double(node.getPosition().x, node.getPosition().y,
				node.getWidth(), node.getHeight());
	}

	/**
	 * The edit that takes the nodes from {@code before} to where they are now, or null if
	 * none of them moved or changed size (e.g. a plain click). Only nodes in both
	 * {@code before} and {@code now} and that changed are kept, so nodes added or removed
	 * during the gesture are left alone.
	 *
	 * @param before  {@link #capture} at the start of the gesture
	 * @param now     the nodes at the end of the gesture
	 * @param move    the edit's name when only positions changed, e.g. "Move"
	 * @param resize  the edit's name when a size changed, e.g. "Resize"
	 * @param refresh run after each undo and redo to redraw; may be null
	 */
	public static NodeBoundsEdit between(Map<Node, Rectangle2D.Double> before,
			Collection<? extends Node> now, String move, String resize, Runnable refresh) {
		Map<Node, Rectangle2D.Double> from = new IdentityHashMap<Node, Rectangle2D.Double>();
		Map<Node, Rectangle2D.Double> to = new IdentityHashMap<Node, Rectangle2D.Double>();
		boolean resized = false;
		for (Node node : now) {
			Rectangle2D.Double old = before.get(node);
			if (old == null) {
				continue;
			}
			Rectangle2D.Double current = boundsOf(node);
			if (!current.equals(old)) {
				from.put(node, old);
				to.put(node, current);
				resized |= current.width != old.width || current.height != old.height;
			}
		}
		if (from.isEmpty()) {
			return null;
		}
		return new NodeBoundsEdit(from, to, resized ? resize : move, refresh);
	}

	/** The nodes this edit moved or resized. */
	public Collection<Node> getNodes() {
		return Collections.unmodifiableSet(before.keySet());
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

	/** Writes the given bounds into the nodes, then refreshes. */
	private void apply(Map<Node, Rectangle2D.Double> bounds) {
		try {
			for (Map.Entry<Node, Rectangle2D.Double> entry : bounds.entrySet()) {
				Rectangle2D.Double r = entry.getValue();
				entry.getKey().setPosition(r.x, r.y);
				entry.getKey().setSize(r.width, r.height);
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
