package unbbayes.actions;

import org.json.JSONObject;

/**
 * What an action returns: either success, with a one-sentence {@link #getSummary() summary}
 * and structured {@link #getData() data}, or failure, with an {@link ActionException error}
 * (issue #486).
 * <p>
 * The summary is written so a person and an LLM can follow along ("Added node Fever with
 * states yes, no."). Numbers a client shows must come from {@link #getData()}, never from the
 * summary or from a model's text (principle 1 of the LLM plan).
 * <p>
 * {@link #toJSON()} gives the wire form used by the MCP server and the assistant:
 * <pre>
 * {"ok": true,  "action": "add_node", "summary": "...", "data": {...}, "undoable": true}
 * {"ok": false, "action": "add_node", "error": {"code": "...", "message": "...", "hint": "..."}}
 * </pre>
 */
public final class ActionResult {

	private final String action;
	private final String summary;
	private final JSONObject data;
	private final boolean undoable;
	private final ActionException error;

	private ActionResult(String action, String summary, JSONObject data, boolean undoable,
			ActionException error) {
		this.action = action;
		this.summary = summary;
		this.data = data;
		this.undoable = undoable;
		this.error = error;
	}

	/**
	 * A successful result.
	 *
	 * @param action   the action's name
	 * @param summary  one sentence saying what happened
	 * @param data     the structured result; null for none
	 * @param undoable true if the action recorded an undoable edit
	 */
	public static ActionResult ok(String action, String summary, JSONObject data, boolean undoable) {
		return new ActionResult(action, summary, data == null ? new JSONObject() : data, undoable, null);
	}

	/** A failed result carrying {@code error}. */
	public static ActionResult failed(String action, ActionException error) {
		return new ActionResult(action, null, null, false, error);
	}

	/** True if the action succeeded. */
	public boolean isOk() {
		return error == null;
	}

	/** The action's name. */
	public String getAction() {
		return action;
	}

	/** One sentence saying what happened; null on failure. */
	public String getSummary() {
		return summary;
	}

	/** The structured result (never null on success); null on failure. */
	public JSONObject getData() {
		return data;
	}

	/** True if the action recorded an edit that {@code undo} can take back. */
	public boolean isUndoable() {
		return undoable;
	}

	/** The error; null on success. */
	public ActionException getError() {
		return error;
	}

	/** The wire form; see the class comment. */
	public JSONObject toJSON() {
		JSONObject ret = new JSONObject();
		ret.put("ok", isOk());
		ret.put("action", action);
		if (isOk()) {
			ret.put("summary", summary);
			ret.put("data", data);
			ret.put("undoable", undoable);
		} else {
			ret.put("error", error.toJSON());
		}
		return ret;
	}

	@Override
	public String toString() {
		return toJSON().toString();
	}
}
