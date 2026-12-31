package unbbayes.prs.undo;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Network;
import unbbayes.prs.bn.NodeGroupSnapshot;

/**
 * An undoable edit that took a group of nodes and arcs out of a network (delete, cut) or
 * put one in (paste). Undo and redo swap the two states with {@link NodeGroupSnapshot},
 * then run a refresh so the canvas shows the result (issue #12, ADR-002).
 * <p>
 * This is the undo backend (issue #528): it changes only the model. It moved here from
 * {@code unbbayes.gui.undo}, where a deprecated subclass keeps the old name for one release.
 */
public class NodeGroupEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient NodeGroupSnapshot snapshot;
	private final transient Network network;
	private final boolean removedByEdit;
	private final String name;
	private final transient Runnable refresh;
	/** Tables to write back after removing the group; null to keep what removal leaves. */
	private final transient NodeGroupSnapshot.TableState removedState;

	/**
	 * @param snapshot      the group, captured while it was in the network
	 * @param network       the network edited
	 * @param removedByEdit true if the edit removed the group (delete, cut), false if it
	 *                      added it (paste)
	 * @param name          what the edit is called in the Edit menu, e.g. "Delete"
	 * @param refresh       run after each undo and redo, e.g. to redraw the canvas; may be null
	 */
	public NodeGroupEdit(NodeGroupSnapshot snapshot, Network network, boolean removedByEdit,
			String name, Runnable refresh) {
		this(snapshot, network, removedByEdit, name, refresh, null);
	}

	/**
	 * Like {@link #NodeGroupEdit(NodeGroupSnapshot, Network, boolean, String, Runnable)},
	 * and also puts {@code removedState} back each time the group is removed. Use it for
	 * edits that added something (an arc, a node), passing the tables from before the add,
	 * so undo gives back exactly those tables instead of averaged ones.
	 *
	 * @param removedState tables as they were without the group; may be null
	 */
	public NodeGroupEdit(NodeGroupSnapshot snapshot, Network network, boolean removedByEdit,
			String name, Runnable refresh, NodeGroupSnapshot.TableState removedState) {
		this.removedState = removedState;
		this.snapshot = snapshot;
		this.network = network;
		this.removedByEdit = removedByEdit;
		this.name = name;
		this.refresh = refresh;
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		try {
			apply(!removedByEdit);
		} catch (IllegalStateException e) {
			// e.g. a node's name was taken by a later edit that undo does not track yet
			CannotUndoException failure = new CannotUndoException();
			failure.initCause(e);
			throw failure;
		}
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		if (removedState != null && !removedByEdit) {
			removedState.takeDistributions(); // what was typed while the group was out
		}
		try {
			apply(removedByEdit);
		} catch (IllegalStateException e) {
			CannotRedoException failure = new CannotRedoException();
			failure.initCause(e);
			throw failure;
		}
	}

	/** Removes the group if {@code remove}, otherwise restores it; then refreshes. */
	private void apply(boolean remove) {
		try {
			if (remove) {
				snapshot.removeFrom(network);
				if (removedState != null) {
					removedState.restore();
				}
			} else {
				snapshot.restoreInto(network);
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
