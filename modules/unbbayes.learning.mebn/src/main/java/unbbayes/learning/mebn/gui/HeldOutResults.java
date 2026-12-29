package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The {@code report.json} of a run on the user's own data (#3021), as python/mebn-learning/docs/learn-data.md describes it: how well the model predicts
 * rows it hadn't seen. It only reads; every number and label is the program's.
 */
final class HeldOutResults {

	static final String FORMAT = "mebn-learning/own-data-report/1";

	/** The program's own limits: separate days or groups for a firm label, for a range, and rows for a test at all (heldout.py). */
	static final int FIRM = 30, FEW = 10, LEAST_ROWS = 20;

	enum Label {
		BETTER, WORSE, NOT_CLEAR, NO_BETTER, UNTESTED;

		static Label of(String name) {
			try {
				return valueOf(name.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
			} catch (IllegalArgumentException e) {
				throw new JSONException("unknown label " + name);
			}
		}
	}

	/** A link that the program only proposes. */
	static final class ProposedLink {
		/** For example <i>Object.Location</i>, or <i>Flight.origin+hour</i>, and the table that it names a row of. */
		final String link, references;
		/** The columns that aren't learned until the user decides, as <i>Table.Column</i>; those of a key aren't among them. */
		final List<String> notLearned;

		ProposedLink(JSONObject k) {
			link = k.getString("link");
			references = k.getString("references");
			notLearned = strings(k.getJSONArray("not_learned"));
		}
	}

	/** A gain with its range, which is missing below {@link #FEW} days or groups. */
	static final class Gain {
		final double mean;
		final Double low, high;

		private Gain(JSONObject g) {
			mean = g.getDouble("mean");
			low = number(g, "low");
			high = number(g, "high");
		}

		private static Gain of(JSONObject in, String key) {
			JSONObject g = in.optJSONObject(key);
			return g == null ? null : new Gain(g);
		}
	}

	/** What the rows that the model ranks highest for one value have. */
	static final class Pick {
		final String value;
		final long rows;
		/** How many of them have the value, or null when the rounds cut the numbers into other groups. */
		final Long found;
		final double atRandom;
		/** Whether the value is a group of numbers: more than {@link #over} and not more than {@link #upTo}, null where it is open. */
		final boolean group;
		final Double over, upTo;
		final boolean years;

		private Pick(JSONObject p) {
			value = p.getString("value");
			rows = p.getLong("rows");
			found = p.isNull("found") ? null : p.getLong("found");
			atRandom = p.getDouble("at_random");
			JSONObject g = p.optJSONObject("group");
			group = g != null;
			over = g == null ? null : number(g, "over");
			upTo = g == null ? null : number(g, "up_to");
			years = g != null && g.optBoolean("years");
		}
	}

	/** A column and its test. */
	static final class Column {
		/** The table and the column: {@code Region.Weather}. */
		final String name;
		final Label label, fromParents;
		final boolean byDay;
		final long rows, groups;
		final List<String> groupOf;
		final boolean otherPaths;
		/** The tables whose few rows the hidden rows share with the others: their number of rows, and of groups or null. */
		final Map<String, Long[]> passedOver = new LinkedHashMap<String, Long[]>();
		final Gain given, overOneRow;
		final List<Pick> picks = new ArrayList<Pick>();

		private Column(JSONObject c) {
			name = c.getString("column");
			label = Label.of(c.getString("label"));
			fromParents = Label.of(c.getString("label_from_parents"));
			byDay = "day".equals(c.optString("unit"));
			rows = c.getLong("rows");
			groups = c.getLong("groups");
			groupOf = strings(c.optJSONArray("group_of"));
			otherPaths = c.optLong("other_paths") > 0;
			for (JSONObject t : objects(c.optJSONArray("passed_over"))) {
				passedOver.put(t.getString("table"), new Long[] { t.getLong("rows"), t.isNull("groups") ? null : Long.valueOf(t.getLong("groups")) });
			}
			given = Gain.of(c, "given_all");
			overOneRow = Gain.of(c, "over_one_row");
			for (JSONObject p : objects(c.optJSONArray("picks"))) {
				picks.add(new Pick(p));
			}
		}

		boolean isTested() {
			return label != Label.UNTESTED;
		}

		String table() {
			return tableOf(name);
		}
	}

	/** A link with too many linked rows for the most common value, and the two columns that it would join (#3684). */
	static final class TooLarge {
		final String parent, child;
		/** The table that the links start from, and the links as an {@link Arc} has them. */
		final String table;
		final List<String> links;
		/** How many linked rows one row has at most, how many values the parent has, and how many rows would fit with those. */
		final long mostRows, states, rowsThatFit;
		final boolean grouped;

		private TooLarge(JSONObject x) {
			parent = x.getString("parent");
			child = x.getString("child");
			table = x.getString("table");
			links = strings(x.getJSONArray("links"));
			mostRows = x.getLong("most_rows");
			states = x.getLong("states");
			rowsThatFit = x.getLong("rows_that_fit");
			grouped = x.getBoolean("grouped");
		}
	}

	/** An arc of the saved model, with what supports it. */
	static final class Arc {
		final String parent, child;
		/** The links to follow from the child's row to the parent's; {@code ~} marks one that is followed backwards. */
		final List<String> links;
		/** The other paths that lead every row to the same rows. */
		final List<List<String>> sameRows = new ArrayList<List<String>>();
		/** Its support in the data, from 0 to 1, or null in a run from before #3022. */
		final Double support;
		/** Whether a model of the test had it, and then what it adds to the column's other arcs. */
		final boolean tested, helps;
		final Gain ownGain;
		/** The table with few rows that all its tested rows share, and how many those are, or null. */
		final String within;
		final long withinRows;
		// in how many of the random halves it was found again: the lowest count when several tables were halved
		/** Null when no table had enough rows to halve. */
		final Long found;
		final boolean ofDays;
		final List<String> of;
		/** The part of the rows that a half keeps. */
		final double kept;

		private Arc(JSONObject a) {
			parent = a.getString("parent");
			child = a.getString("child");
			links = strings(a.optJSONArray("links"));
			JSONArray same = a.optJSONArray("same_rows");
			for (int i = 0; same != null && i < same.length(); i++) {
				sameRows.add(strings(same.getJSONArray(i)));
			}
			support = number(a, "support");
			tested = a.optBoolean("tested");
			helps = a.optBoolean("helps");
			ownGain = Gain.of(a, "own_gain");
			JSONObject few = a.optJSONObject("within");
			within = few == null ? null : few.getString("table");
			withinRows = few == null ? 0 : few.getLong("rows");
			JSONObject least = null;
			for (JSONObject h : objects(a.optJSONArray("halves"))) {
				least = least == null || h.getLong("found") < least.getLong("found") ? h : least;
			}
			found = least == null ? null : least.getLong("found");
			ofDays = least != null && "day".equals(least.optString("unit"));
			of = least == null ? Collections.<String>emptyList() : strings(least.optJSONArray("of"));
			kept = least == null ? 1 : least.optDouble("kept", 1);
		}
	}

	/** One month, week or day of the test on later rows. */
	static final class Period {
		final String name;
		final long rows, days;
		final boolean test;

		private Period(JSONObject p) {
			name = p.getString("period");
			rows = p.getLong("rows");
			days = p.getLong("days");
			test = "test".equals(p.getString("use"));
		}
	}

	/** New values that a column first has in the test. */
	static final class NewValues {
		final String column;
		final List<String> examples;
		final long values, rows;

		private NewValues(JSONObject n) {
			column = n.getString("column");
			examples = strings(n.getJSONArray("examples"));
			values = n.getLong("values");
			rows = n.getLong("rows");
		}
	}

	/** What was done with the dates of the tables. */
	static final class Dates {
		/** {@code later}, or why later rows weren't tested: {@code not-used}, {@code one-period}, {@code no-column}. */
		final String split;
		/** The column that orders the rows, and the other ones with dates. */
		final String column;
		final List<String> others;
		/** {@code month}, {@code week} or {@code day}; null when no date can be read. */
		final String unit;
		final List<Period> learn = new ArrayList<Period>(), test = new ArrayList<Period>();
		/** What the test learned from, which can be less than the rows of its periods. */
		final long learnedRows, learnedDays;
		final List<String> columnsWithout;
		final List<NewValues> newValues = new ArrayList<NewValues>();
		final Map<String, Long> notRead, linksLater;

		private Dates(JSONObject d) {
			split = d.getString("split");
			column = d.isNull("column") ? null : d.getString("column");
			others = strings(d.optJSONArray("others"));
			unit = d.isNull("unit") ? null : d.getString("unit");
			for (JSONObject p : objects(d.optJSONArray("periods"))) {
				Period period = new Period(p);
				(period.test ? test : learn).add(period);
			}
			JSONObject learned = d.optJSONObject("learned");
			learnedRows = learned == null ? 0 : learned.getLong("rows");
			learnedDays = learned == null ? 0 : learned.getLong("days");
			columnsWithout = strings(d.optJSONArray("columns_without"));
			for (JSONObject n : objects(d.optJSONArray("new_values"))) {
				newValues.add(new NewValues(n));
			}
			notRead = counts(d.optJSONObject("not_read"));
			linksLater = counts(d.optJSONObject("links_later"));
			if (isLater() && (unit == null || learn.isEmpty() || test.isEmpty())) {
				throw new JSONException("the test on later rows has no periods");
			}
		}

		boolean isLater() {
			return "later".equals(split);
		}
	}

	/** Null when the tables have no dates. */
	final Dates dates;
	/** The level of the ranges, in percent. */
	final double level;
	/** How many tests used these rows on this computer, or null when it couldn't be counted. */
	final Long testUses;
	/** In the order of the user's columns. */
	final List<Column> columns = new ArrayList<Column>();
	/** The columns on random days, beside the test on later ones. */
	final Map<String, Column> randomDays = new LinkedHashMap<String, Column>();
	final List<Arc> arcs = new ArrayList<Arc>();
	/** The columns that are predicted better although no arc of theirs has a tick: their arcs say much the same thing, or help only together. */
	final List<String> sameInformation, onlyTogether;
	/** How many random halves there were. */
	final long halves;
	final long joinedReversed, ofReversed;
	/** The links on which the most common value wasn't tried (#3684). */
	final List<TooLarge> tooLarge = new ArrayList<TooLarge>();
	/** Whether the user left out an arc after seeing a result. */
	final boolean arcRemoved;
	/** Whether the model was learned with the prior CELL1. A report from before there was the choice names none (#3399). */
	final boolean cell1;
	final long rowsLeftOut;
	/** The links that weren't used, but for {@link #linksProposed}. */
	final List<String> linksNotUsed;
	/** The links that wait for the user's decision: without it, their columns aren't in the model. */
	final List<ProposedLink> linksProposed = new ArrayList<ProposedLink>();

	HeldOutResults(JSONObject r) {
		if (!FORMAT.equals(r.optString("format"))) {
			throw new JSONException("its format is \"" + r.optString("format") + "\"");
		}
		dates = r.isNull("dates") ? null : new Dates(r.getJSONObject("dates"));
		level = r.getDouble("level");
		testUses = r.isNull("test_uses") ? null : r.getLong("test_uses");
		for (JSONObject c : objects(r.getJSONArray("columns"))) {
			columns.add(new Column(c));
		}
		for (JSONObject c : objects(r.optJSONArray("random_days"))) {
			Column column = new Column(c);
			randomDays.put(column.name, column);
		}
		for (JSONObject a : objects(r.getJSONArray("arcs"))) {
			arcs.add(new Arc(a));
		}
		JSONObject most = r.optJSONObject("most_common");
		for (JSONObject x : objects(most == null ? null : most.optJSONArray("too_large"))) {
			tooLarge.add(new TooLarge(x));
		}
		sameInformation = strings(r.optJSONArray("same_information"));
		onlyTogether = strings(r.optJSONArray("only_together"));
		halves = r.getLong("halves");
		JSONObject reversed = r.optJSONObject("reversed_order");
		joinedReversed = reversed == null ? 0 : reversed.getLong("joined");
		ofReversed = reversed == null ? 0 : reversed.getLong("of");
		boolean removed = false;
		for (JSONObject a : objects(r.optJSONArray("arc_choices"))) {
			removed |= "remove".equals(a.optString("choice")) && !a.has("not_used"); // new rows can leave a choice nothing to say
		}
		arcRemoved = removed;
		cell1 = LearnSettings.CELL1.equals(r.optString("prior"));
		JSONObject check = r.optJSONObject("check");
		rowsLeftOut = check == null ? 0 : check.optLong("rows_left_out");
		List<String> notUsed = new ArrayList<String>(strings(check == null ? null : check.optJSONArray("links_not_used")));
		for (JSONObject k : objects(check == null ? null : check.optJSONArray("links_proposed"))) {
			linksProposed.add(new ProposedLink(k));
			notUsed.remove(k.getString("link"));
		}
		linksNotUsed = Collections.unmodifiableList(notUsed);
	}

	/**
	 * @throws IOException when the file can't be read
	 * @throws JSONException when it isn't a report that this window knows
	 */
	static HeldOutResults read(File reportJson) throws IOException {
		return new HeldOutResults(new JSONObject(new String(Files.readAllBytes(reportJson.toPath()), StandardCharsets.UTF_8)));
	}

	boolean isLater() {
		return dates != null && dates.isLater();
	}

	/** @return the columns that the headline is about: with dates, those that can be tested on later rows */
	List<Column> headlineColumns() {
		List<Column> all = new ArrayList<Column>();
		for (Column c : columns) {
			if (!isLater() || c.byDay) {
				all.add(c);
			}
		}
		return all;
	}

	/** @return the tested columns, the largest gain first, where <i>No better</i> counts as zero (the order of report.md) */
	List<Column> tested() {
		List<Column> all = new ArrayList<Column>();
		for (Column c : columns) {
			if (c.isTested()) {
				all.add(c);
			}
		}
		Collections.sort(all, new Comparator<Column>() { // it keeps the user's order of equal ones
			public int compare(Column a, Column b) {
				return Double.compare(place(b), place(a));
			}

			private double place(Column c) {
				return c.label == Label.NO_BETTER || c.given == null ? 0 : c.given.mean + 0.0; // no minus before a zero
			}
		});
		return all;
	}

	List<Column> untested() {
		List<Column> all = new ArrayList<Column>();
		for (Column c : columns) {
			if (!c.isTested()) {
				all.add(c);
			}
		}
		return all;
	}

	static String tableOf(String column) {
		int dot = column.indexOf('.');
		return dot < 0 ? column : column.substring(0, dot);
	}

	private static Double number(JSONObject in, String key) {
		return in.isNull(key) ? null : Double.valueOf(in.getDouble(key));
	}

	private static List<String> strings(JSONArray a) {
		List<String> all = new ArrayList<String>();
		for (int i = 0; a != null && i < a.length(); i++) {
			all.add(a.getString(i));
		}
		return all;
	}

	private static List<JSONObject> objects(JSONArray a) {
		List<JSONObject> all = new ArrayList<JSONObject>();
		for (int i = 0; a != null && i < a.length(); i++) {
			all.add(a.getJSONObject(i));
		}
		return all;
	}

	private static Map<String, Long> counts(JSONObject o) {
		Map<String, Long> all = new java.util.TreeMap<String, Long>();
		if (o != null) {
			for (String key : o.keySet()) {
				all.put(key, o.getLong(key));
			}
		}
		return all;
	}
}
