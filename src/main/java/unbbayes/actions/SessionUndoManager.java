package unbbayes.actions;

import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

/**
 * The undo manager of a session that is not in the editor (issue #486). It tells the names of
 * the edits undo and redo would take back without going through {@code UIManager}, as
 * {@link UndoManager#getUndoPresentationName()} does, so a headless server (the MCP server)
 * loads no Swing user-interface class.
 */
public class SessionUndoManager extends UndoManager {

	private static final long serialVersionUID = 1L;

	/** The name of the edit undo would take back ("Add Node"), or null if none. */
	public synchronized String getUndoName() {
		UndoableEdit edit = canUndo() ? editToBeUndone() : null;
		return edit == null ? null : edit.getPresentationName();
	}

	/** The name of the edit redo would do again, or null if none. */
	public synchronized String getRedoName() {
		UndoableEdit edit = canRedo() ? editToBeRedone() : null;
		return edit == null ? null : edit.getPresentationName();
	}
}
