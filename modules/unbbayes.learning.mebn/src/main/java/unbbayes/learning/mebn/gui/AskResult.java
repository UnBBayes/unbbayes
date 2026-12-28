package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What {@code mebn-learning ask} wrote (#3023), as python/mebn-learning/docs/ask.md describes it: with {@code --list} what is known near a row, else the
 * answer. It only reads; every number is the program's. The keys of the rows are {@link AskTables}': JSON has no order for the columns of one.
 */
final class AskResult {

	static final String KNOWN = "mebn-learning/known/1", ANSWER = "mebn-learning/answer/1";

	/** The states of a column, in order, and for groups of numbers where each ends. */
	static final class States {
		final List<String> names;
		/** Whether a state is a group of numbers: more than {@link #over} and not more than {@link #upTo}, null where it is open. */
		final List<Boolean> group = new ArrayList<Boolean>();
		final List<Double> over = new ArrayList<Double>(), upTo = new ArrayList<Double>();

		private States(JSONObject json) {
			names = AskTables.strings(json.getJSONArray("states"));
			JSONArray limits = json.optJSONArray("limits");
			for (int i = 0; i < names.size(); i++) {
				JSONObject of = limits == null ? null : limits.optJSONObject(i);
				group.add(of != null);
				over.add(of == null || of.isNull("over") ? null : of.getDouble("over"));
				upTo.add(of == null || of.isNull("up_to") ? null : of.getDouble("up_to"));
			}
		}

		boolean isNumbers() {
			return group.contains(true);
		}

		/** @return the group that a number is in, or -1 */
		int of(double number) {
			for (int i = 0; i < names.size(); i++) {
				if (group.get(i) && (over.get(i) == null || number > over.get(i)) && (upTo.get(i) == null || number <= upTo.get(i))) {
					return i;
				}
			}
			return -1;
		}
	}

	/** The rare values of a column that share one state. */
	static final class Other {
		final int state;
		/** How many there are; {@link #values} has the most frequent ones first, at most 100. */
		final int different;
		final List<String> values;

		private Other(JSONObject json) {
			state = json.getInt("state_number");
			different = json.getInt("different");
			values = AskTables.strings(json.getJSONArray("values"));
		}
	}

	/** What the tables have in one place. */
	static final class Cell {
		final int state;
		/** Whether {@link #text} is what the table itself says, which the state doesn't show; null then is an empty cell. */
		final boolean own;
		final String text;

		private Cell(JSONObject json) {
			state = json.getInt("state_number");
			own = json.has("cell");
			text = json.isNull("cell") ? null : String.valueOf(json.get("cell"));
		}
	}

	/** A value near the asked row. */
	static final class Value {
		final String column;
		final int row;
		final Cell inTables;
		/** Whether the answer rests on it. */
		final boolean used;

		private Value(JSONObject json) {
			column = json.getString("node");
			row = json.getInt("row");
			inTables = new Cell(json.has("in_tables") ? json.getJSONObject("in_tables") : json);
			used = json.optBoolean("used", true);
		}

		String id() {
			return column + "#" + row;
		}
	}

	/** One condition of a line of the model: {@code is}, {@code some}, {@code none}, {@code most} (the most common value) or {@code empty} (no linked row, so no state). */
	static final class When {
		final String column, how, state;

		private When(JSONObject json) {
			column = json.getString("node");
			how = json.getString("is");
			state = String.valueOf(json.get("state"));
		}
	}

	/** A line of the model that the answer comes from, and the rows it was learned from: null when it hangs on a value that isn't known. */
	static final class Cases {
		final String column;
		final List<When> when = new ArrayList<When>();
		final Long cases;
		final boolean low;

		private Cases(JSONObject json) {
			column = json.getString("node");
			for (Object w : json.getJSONArray("when")) {
				when.add(new When((JSONObject) w));
			}
			cases = json.isNull("cases") ? null : json.getLong("cases");
			low = json.optBoolean("low");
		}
	}

	final String column;
	final int row;
	final Cell inTables;
	/** What is known near the row, in the program's order; in an answer, only what it rests on. */
	final List<Value> known = new ArrayList<Value>();
	/** The states of each column in a list; an answer has only those of the asked one. */
	final Map<String, States> states = new LinkedHashMap<String, States>();
	final Map<String, Other> other = new LinkedHashMap<String, Other>();
	/** The answer, state by state, or null in a list. */
	final double[] probabilities;
	/** How many linked rows the answer had to leave out. */
	final long leftOut;
	/** The answer when only the links are known, or null; then {@link #noBefore} says why, if it was asked for. */
	final double[] before;
	final String noBefore;
	/** Null for a model without these counts. */
	final List<Cases> cases;
	final List<String> warnings = new ArrayList<String>();

	AskResult(JSONObject json) {
		String schema = json.optString("schema");
		boolean answer = ANSWER.equals(schema);
		if (!answer && !KNOWN.equals(schema)) {
			throw new JSONException("unknown schema " + schema);
		}
		column = json.getString("node");
		row = json.getInt("row");
		inTables = new Cell(json.getJSONObject("in_tables"));
		for (Object k : json.getJSONArray("known")) {
			known.add(new Value((JSONObject) k));
		}
		if (answer) {
			states.put(column, new States(json));
		} else {
			JSONObject columns = json.getJSONObject("columns");
			for (String c : columns.keySet()) {
				states.put(c, new States(columns.getJSONObject(c)));
			}
		}
		JSONObject merged = json.optJSONObject("other");
		if (merged != null) {
			for (String c : merged.keySet()) {
				other.put(c, new Other(merged.getJSONObject(c)));
			}
		}
		probabilities = answer ? numbers(json.getJSONArray("probabilities")) : null;
		leftOut = answer ? json.getJSONObject("rows").getLong("left_out") : 0;
		JSONObject alone = json.optJSONObject("before");
		before = alone == null || alone.has("no_answer") ? null : numbers(alone.getJSONArray("probabilities"));
		noBefore = alone == null || !alone.has("no_answer") ? null : alone.getString("no_answer");
		if (json.isNull("cases")) {
			cases = null;
		} else {
			List<Cases> all = new ArrayList<Cases>();
			for (Object c : json.getJSONArray("cases")) {
				all.add(new Cases((JSONObject) c));
			}
			cases = Collections.unmodifiableList(all);
		}
		if (json.optJSONArray("warnings") != null) {
			warnings.addAll(AskTables.strings(json.getJSONArray("warnings")));
		}
	}

	private static double[] numbers(JSONArray array) {
		double[] all = new double[array.length()];
		for (int i = 0; i < all.length; i++) {
			all[i] = array.getDouble(i);
		}
		return all;
	}
}
