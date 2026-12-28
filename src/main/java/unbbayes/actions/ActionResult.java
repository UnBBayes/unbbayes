package unbbayes.actions;

import java.util.List;

import org.json.JSONArray;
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
	private final JSONObject inverse;

	private ActionResult(String action, String summary, JSONObject data, boolean undoable,
			ActionException error) {
		this(action, summary, data, undoable, error, null);
	}

	private ActionResult(String action, String summary, JSONObject data, boolean undoable,
			ActionException error, JSONObject inverse) {
		this.inverse = inverse;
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

	/**
	 * This result with an inverse: an action and arguments that, run next on the same network,
	 * take this action back: structure, names, positions and table values come back. A table
	 * that {@code set_cpt} had set and that {@code add_edge} then flagged as a default stays
	 * flagged, and a node whose description was null and was renamed with a description keeps
	 * that description. Only actions that another action alone can undo have an inverse (see
	 * docs/developer/action-layer.md); the others have none.
	 *
	 * @param inverseAction the inverse action's name
	 * @param inverseArgs   its arguments
	 */
	public ActionResult withInverse(String inverseAction, JSONObject inverseArgs) {
		JSONObject call = new JSONObject().put("action", inverseAction).put("args", inverseArgs);
		return new ActionResult(action, summary, data, undoable, error, call);
	}

	/** This result with more notes, such as evidence that was removed: in the summary, and in the data's "notes". */
	ActionResult withNotes(List<String> notes) {
		if (notes.isEmpty()) {
			return this;
		}
		JSONArray all = data.optJSONArray("notes") == null ? new JSONArray() : data.getJSONArray("notes");
		notes.forEach(all::put);
		data.put("notes", all);
		return new ActionResult(action, summary + " " + String.join(" ", notes), data, undoable, error, inverse);
	}

	/** The inverse, as {"action": name, "args": {...}}; null if there is none. */
	public JSONObject getInverse() {
		return inverse;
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
			if (inverse != null) {
				ret.put("inverse", inverse);
			}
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
