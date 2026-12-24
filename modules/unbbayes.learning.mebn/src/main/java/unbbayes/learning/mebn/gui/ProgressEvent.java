package unbbayes.learning.mebn.gui;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One line of the program's progress (#3012, python/mebn-learning/docs/events.md), read by {@link #parse}. A line that isn't an
 * event of version 1 is text for people.
 */
public final class ProgressEvent {

	/** The states of a step and of a run. */
	public static final String RUNNING = "running", DONE = "done", FAILED = "failed", CANCELLED = "cancelled";

	/** The state of a step that a continued run took over from the run before it (#3153). */
	public static final String KEPT = "kept";

	/** The state of a run that goes on after an earlier one in the same folder (#3153). */
	static final String CONTINUED = "continued";

	private final boolean run;
	private final String step;
	private final String state;
	private final JSONObject json;

	private ProgressEvent(boolean run, JSONObject json) {
		this.run = run;
		this.json = json;
		step = json.optString("step", null);
		state = json.optString("state", "");
	}

	/** @return the event a line holds, or null when the line is something else */
	public static ProgressEvent parse(String line) {
		String text = line.trim();
		if (!text.startsWith("{") || !text.endsWith("}")) {
			return null;
		}
		try {
			JSONObject json = new JSONObject(text);
			String event = json.optString("event");
			if (json.optInt("v") != 1 || json.optString("state").isEmpty()) {
				return null;
			}
			if ("run".equals(event)) {
				return new ProgressEvent(true, json);
			}
			return "step".equals(event) && json.has("step") ? new ProgressEvent(false, json) : null;
		} catch (JSONException e) {
			return null;
		}
	}

	/** @return whether this is the run's last event, not a step's */
	public boolean isRun() {
		return run;
	}

	/** @return the step's name; for a run, the step it stopped in, or null */
	public String getStep() {
		return step;
	}

	/** @return whether this event says how the run ended: {@link #DONE}, {@link #FAILED} or {@link #CANCELLED} */
	public boolean isEnd() {
		return run && (DONE.equals(state) || FAILED.equals(state) || CANCELLED.equals(state));
	}

	/** @return {@link #RUNNING}, {@link #DONE}, {@link #KEPT}, {@link #FAILED} or {@link #CANCELLED} */
	public String getState() {
		return state;
	}

	/** @return how long the step took, or -1 when the event doesn't say */
	public double getSeconds() {
		return json.optDouble("seconds", -1);
	}

	/** @return what else the step says about itself; empty when it says nothing */
	public JSONObject getDetail() {
		JSONObject detail = json.optJSONObject("detail");
		return detail == null ? new JSONObject() : detail;
	}

	/** @return why the run failed, one of the reasons in events.md, or null */
	public String getReason() {
		return json.optString("reason", null);
	}
}
