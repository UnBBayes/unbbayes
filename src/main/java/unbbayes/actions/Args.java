package unbbayes.actions;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The arguments of one action call, with typed getters that fail with a helpful
 * {@link ActionException#INVALID_ARGUMENTS} error instead of a JSON exception (issue #486).
 * <p>
 * Inputs are forgiving where it costs nothing: a number given as a numeric string is read as
 * a number, and a single string is accepted where a list of strings is expected.
 */
public final class Args {

	private final String action;
	private final JSONObject json;

	/**
	 * @param action the action's name, for error messages
	 * @param json   the arguments; null for none
	 */
	public Args(String action, JSONObject json) {
		this.action = action;
		this.json = json == null ? new JSONObject() : json;
	}

	/** The raw arguments. */
	public JSONObject json() {
		return json;
	}

	/** True if the argument is present and not JSON null. */
	public boolean has(String key) {
		return json.has(key) && !json.isNull(key);
	}

	/**
	 * Fails if any argument is not one of {@code allowed}, so a misspelt optional argument
	 * ("parent" for "parents") is reported instead of silently ignored.
	 */
	public void allowOnly(Set<String> allowed) throws ActionException {
		Iterator<String> keys = json.keys();
		while (keys.hasNext()) {
			String key = keys.next();
			if (!allowed.contains(key)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						action + " has no argument '" + key + "'",
						"Its arguments are " + allowed + ".");
			}
		}
	}

	/** A required, non-empty string. */
	public String string(String key) throws ActionException {
		String ret = optString(key);
		if (ret == null || ret.trim().isEmpty()) {
			throw missing(key, "a non-empty string");
		}
		return ret;
	}

	/** An optional string; null when absent. */
	public String optString(String key) throws ActionException {
		if (!has(key)) {
			return null;
		}
		Object value = json.get(key);
		if (!(value instanceof String)) {
			throw wrongType(key, "a string", value);
		}
		return (String) value;
	}

	/** An optional boolean, {@code fallback} when absent. */
	public boolean optBoolean(String key, boolean fallback) throws ActionException {
		if (!has(key)) {
			return fallback;
		}
		Object value = json.get(key);
		if (!(value instanceof Boolean)) {
			throw wrongType(key, "true or false", value);
		}
		return (Boolean) value;
	}

	/** An optional finite number, {@code fallback} when absent. */
	public double optNumber(String key, double fallback) throws ActionException {
		if (!has(key)) {
			return fallback;
		}
		return number(json.get(key), key);
	}

	/** A required list of non-empty strings; a single string counts as a list of one. */
	public List<String> strings(String key) throws ActionException {
		List<String> ret = optStrings(key);
		if (ret == null || ret.isEmpty()) {
			throw missing(key, "a non-empty list of strings");
		}
		return ret;
	}

	/** An optional list of non-empty strings; null when absent. */
	public List<String> optStrings(String key) throws ActionException {
		if (!has(key)) {
			return null;
		}
		Object value = parsedText(key, json.get(key), '[');
		List<String> ret = new ArrayList<String>();
		if (value instanceof String) {
			ret.add((String) value);
			return ret;
		}
		if (!(value instanceof JSONArray)) {
			throw wrongType(key, "a list of strings", value);
		}
		JSONArray array = (JSONArray) value;
		for (int i = 0; i < array.length(); i++) {
			Object item = array.get(i);
			if (!(item instanceof String) || ((String) item).trim().isEmpty()) {
				throw wrongType(key + "[" + i + "]", "a non-empty string", item);
			}
			ret.add((String) item);
		}
		return ret;
	}

	/** An optional JSON object; null when absent. */
	public JSONObject optObject(String key) throws ActionException {
		if (!has(key)) {
			return null;
		}
		Object value = parsedText(key, json.get(key), '{');
		if (!(value instanceof JSONObject)) {
			throw wrongType(key, "an object", value);
		}
		return (JSONObject) value;
	}

	/** An optional JSON array; null when absent. */
	public JSONArray optArray(String key) throws ActionException {
		if (!has(key)) {
			return null;
		}
		Object value = parsedText(key, json.get(key), '[');
		if (!(value instanceof JSONArray)) {
			throw wrongType(key, "a list", value);
		}
		return (JSONArray) value;
	}

	/**
	 * A list or object sent as JSON text, parsed (issue #651). Language models, small ones
	 * above all, often write {@code "x": "['A', 'S']"} instead of {@code "x": ["A", "S"]}.
	 * When {@code value} is a string that starts with {@code open} ('[' or '{'), it is parsed
	 * (org.json also takes single quotes); any other value is returned as it is.
	 *
	 * @throws ActionException if the text starts like a list or object but does not parse
	 */
	private Object parsedText(String key, Object value, char open) throws ActionException {
		if (!(value instanceof String)) {
			return value;
		}
		String text = ((String) value).trim();
		if (text.isEmpty() || text.charAt(0) != open) {
			return value;
		}
		try {
			return open == '[' ? new JSONArray(text) : new JSONObject(text);
		} catch (org.json.JSONException e) {
			throw wrongType(key, open == '[' ? "a list" : "an object", value);
		}
	}

	/**
	 * Reads a finite number from a JSON value: a number, or a string holding one.
	 *
	 * @param value the value
	 * @param where where it was found, for the error message, e.g. "rows[2].probabilities[0]"
	 */
	public static double number(Object value, String where) throws ActionException {
		double ret;
		if (value instanceof Number) {
			ret = ((Number) value).doubleValue();
		} else if (value instanceof String) {
			try {
				ret = Double.parseDouble(((String) value).trim());
			} catch (NumberFormatException e) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						where + " must be a number, not \"" + value + "\"");
			}
		} else {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					where + " must be a number, not " + describe(value));
		}
		if (Double.isNaN(ret) || Double.isInfinite(ret)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, where + " must be a finite number");
		}
		return ret;
	}

	private ActionException missing(String key, String expected) {
		return new ActionException(ActionException.INVALID_ARGUMENTS,
				action + " needs '" + key + "': " + expected);
	}

	private ActionException wrongType(String key, String expected, Object value) {
		return new ActionException(ActionException.INVALID_ARGUMENTS,
				"'" + key + "' must be " + expected + ", not " + describe(value));
	}

	private static String describe(Object value) {
		if (value instanceof JSONArray) {
			return "a list";
		}
		if (value instanceof JSONObject) {
			return "an object";
		}
		if (value == null || JSONObject.NULL.equals(value)) {
			return "null";
		}
		return value.getClass().getSimpleName().toLowerCase() + " " + value;
	}
}
