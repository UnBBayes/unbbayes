package unbbayes.actions;

import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

/**
 * Undoes or redoes one particular step of an undo history (issue #702). The assistant's change
 * card has its own Undo button, but the change lives in the editor's history, shared with
 * Edit &gt; Undo and the user's own edits, so the button must take back that step and nothing
 * else. {@link UndoManager} does not say which edit is next (that method is protected), so
 * this asks it to undo, checks that the step it undid is ours, and puts the history back if
 * not. Everything happens in one call, on the thread that owns the history.
 */
public final class StepUndo {

	private StepUndo() {
	}

	/**
	 * Undoes {@code step} if it is the next edit {@code history} would undo.
	 *
	 * @return true if the step is now undone; false if it was not next (other changes came after
	 *         it, or it is already undone), in which case nothing changed
	 */
	public static boolean undo(UndoManager history, UndoableEdit step) {
		if (step == null || !step.canUndo() || !history.canUndo()) {
			return false;
		}
		history.undo();
		if (step.canRedo()) {
			return true;
		}
		history.redo(); // we took back someone else's edit: put it back
		return false;
	}

	/**
	 * Redoes {@code step} if it is the next edit {@code history} would redo.
	 *
	 * @return true if the step is now done again; false if it was not next, with nothing changed
	 */
	public static boolean redo(UndoManager history, UndoableEdit step) {
		if (step == null || !step.canRedo() || !history.canRedo()) {
			return false;
		}
		history.redo();
		if (step.canUndo()) {
			return true;
		}
		history.undo();
		return false;
	}

	/**
	 * True if {@code step} is undone now (by the card or by Edit &gt; Undo). A
	 * {@link NetworkSession.Step} the history dropped tells how it was then; any other dropped
	 * edit counts as not undone.
	 */
	public static boolean isUndone(UndoableEdit step) {
		if (step instanceof NetworkSession.Step) {
			return ((NetworkSession.Step) step).isUndone();
		}
		return step != null && step.canRedo() && !step.canUndo();
	}

	/**
	 * True if the history dropped {@code step}: it can be neither undone nor redone any more
	 * (an edit made after it was undone, the history's size limit, or the history was cleared).
	 */
	public static boolean isGone(UndoableEdit step) {
		return step == null || (!step.canUndo() && !step.canRedo());
	}
}
