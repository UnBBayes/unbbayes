package unbbayes.assistant;

import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * A {@link Workspace} on a {@link NetworkSession} (issue #488): reads and edits run on the
 * session directly, edits through the core's {@code batch} action.
 */
public class SessionWorkspace implements Workspace {

	private final NetworkSession session;
	private final ActionRegistry registry;
	private UndoableEdit lastApplied;

	/**
	 * @param session  the session, with a network
	 * @param registry the actions, usually {@link ActionRegistry#standard()}
	 */
	public SessionWorkspace(NetworkSession session, ActionRegistry registry) {
		this.session = session;
		this.registry = registry;
	}

	public NetworkSession getSession() {
		return session;
	}

	public ActionResult read(String action, JSONObject args) {
		return registry.run(session, action, args);
	}

	public ActionResult apply(JSONArray calls, String stepName) {
		JSONObject args = new JSONObject().put("actions", calls);
		if (stepName != null) {
			args.put("name", stepName);
		}
		ActionResult result = registry.run(session, "batch", args);
		lastApplied = result.isOk() ? session.getLastStep() : null;
		return result;
	}

	public UndoableEdit lastApplied() {
		return lastApplied;
	}

	public boolean undo(UndoableEdit step) {
		return session.undoStep(step);
	}

	public boolean redo(UndoableEdit step) {
		return session.redoStep(step);
	}
}
