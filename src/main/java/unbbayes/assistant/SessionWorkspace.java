package unbbayes.assistant;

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
		return registry.run(session, "batch", args);
	}
}
