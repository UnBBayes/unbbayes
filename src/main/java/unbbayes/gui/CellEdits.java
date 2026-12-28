package unbbayes.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoableEdit;

/**
 * The edits of a table's cells while it is shown, as one undo step (ADR-002), in a network where calculated tables follow each of
 * them (issue #3483). {@link unbbayes.prs.undo.NodeEdit} joins the edits of cells by itself, but not with those tables.
 */
final class CellEdits extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient List<UndoableEdit> edits = new ArrayList<UndoableEdit>();
	private final transient Object burstKey;

	/** @param burstKey edits with the same key, one after another, become one step; the window has a new one after each undo and redo */
	CellEdits(UndoableEdit first, Object burstKey) {
		this.edits.add(first);
		this.burstKey = burstKey;
	}

	@Override
	public boolean addEdit(UndoableEdit next) {
		if (!(next instanceof CellEdits) || ((CellEdits) next).burstKey != burstKey) {
			return false;
		}
		return edits.addAll(((CellEdits) next).edits);
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		List<UndoableEdit> backwards = new ArrayList<UndoableEdit>(edits);
		Collections.reverse(backwards);
		backwards.forEach(UndoableEdit::undo);
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		edits.forEach(UndoableEdit::redo);
	}

	@Override
	public String getPresentationName() {
		return edits.get(0).getPresentationName();
	}
}
