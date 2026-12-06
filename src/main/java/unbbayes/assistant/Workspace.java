package unbbayes.assistant;

import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionResult;

/**
 * Where the assistant's tools run (issue #488). The engine needs only two things: run a
 * read-only action, and apply a group of edits the user accepted as one undo step. The editor
 * (issue #489) implements this on the open network, running edits on the Swing thread with the
 * editor's undo manager; {@link SessionWorkspace} implements it on a plain
 * {@link unbbayes.actions.NetworkSession}, for tests and tools.
 */
public interface Workspace {

	/**
	 * Runs a read-only action ({@code describe_network}, {@code query}, ...). It must not change
	 * the user's network, evidence or undo history.
	 */
	ActionResult read(String action, JSONObject args);

	/**
	 * Applies edits as one undo step named {@code stepName}, all or nothing (the core's
	 * {@code batch} action).
	 *
	 * @param calls {@code [{"action": ..., "args": {...}}, ...]}
	 */
	ActionResult apply(JSONArray calls, String stepName);

	/**
	 * The undo step the last successful {@link #apply} recorded, or null (nothing was recorded,
	 * e.g. the edits changed nothing). The assistant's change card keeps it (issue #702).
	 */
	UndoableEdit lastApplied();

	/**
	 * Undoes {@code step} if it is the next edit the history would undo; see {@link unbbayes.actions.StepUndo}.
	 *
	 * @return true if it is now undone
	 */
	boolean undo(UndoableEdit step);

	/**
	 * Redoes {@code step} if it is the next edit the history would redo.
	 *
	 * @return true if it is done again
	 */
	boolean redo(UndoableEdit step);
}
