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

	/** The assistant's name for {@link #show}, the tool that works in the user's window. */
	String SHOW = "show_in_window";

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
	 * Shows a step of inference to the user, in their own network (issue #711: the assistant is
	 * hands-on): compiles it if needed, then clears the evidence of the nodes in {@code clear}
	 * (all of it with {@code clear_all}), enters {@code evidence} (node to observed state) and
	 * propagates. Evidence already there and not cleared stays. In the editor, the window
	 * switches to run mode and its probability bars move.
	 *
	 * @param args {@code {"evidence": {...}, "clear": [...], "clear_all": bool, "targets": [...]}}
	 * @return the evidence now in the network and the posteriors of {@code targets} (all nodes
	 *         if none), as {@code data.evidence} and {@code data.posteriors}
	 */
	ActionResult show(JSONObject args);

	/**
	 * Redoes {@code step} if it is the next edit the history would redo.
	 *
	 * @return true if it is done again
	 */
	boolean redo(UndoableEdit step);

	/**
	 * True if applied changes are allowed in this workspace now (edit mode). A change card asks
	 * the workspace its change ran in, which may not be the conversation's current one after
	 * {@code new_network_window} (#1368), so the card can say why an undo was refused. This
	 * default allows them; a host with a run mode that blocks edits answers false while it is in it.
	 */
	default boolean isEditable() {
		return true;
	}

	/**
	 * The network as .net text, for a saved conversation (#1724), or null if this workspace has
	 * none or cannot write it. It must not change the network. This default has none.
	 */
	default String networkText() {
		return null;
	}

	/**
	 * What the user sees in the window now, for a lesson's checkpoints (#914): whether the
	 * network is compiled, and the evidence entered, as {@code {"compiled": bool, "evidence":
	 * {"Node": "state" or a finding object}}}. This default reads them from describe_network;
	 * the editor answers from its window instead.
	 */
	default JSONObject windowState() {
		ActionResult described = read("describe_network", new JSONObject());
		JSONObject ret = new JSONObject().put("compiled", false).put("evidence", new JSONObject());
		if (described.isOk()) {
			ret.put("compiled", described.getData().optBoolean("compiled"));
			JSONObject evidence = described.getData().optJSONObject("evidence");
			if (evidence != null) {
				ret.put("evidence", evidence);
			}
		}
		return ret;
	}
}
