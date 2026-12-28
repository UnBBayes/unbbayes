package unbbayes.learning.mebn.gui;

import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.json.JSONObject;

/** Says what {@code check.json} holds in the user's language (#3019). Every number comes from the program. */
final class DataWords {

	/** Fewer rows left out than this, and a difference to the rows kept can be chance. */
	private static final int FEW = 30;

	private final ResourceBundle words;
	private final Locale locale;

	DataWords(ResourceBundle words, Locale locale) {
		this.words = words;
		this.locale = locale;
	}

	/** @return the words of <i>Compare</i> about a run */
	CompareWords compare(CompareResults results, String source) {
		return new CompareWords(words, locale, results, source);
	}

	String get(String key) {
		return words.getString(key);
	}

	String format(String key, Object... values) {
		return new MessageFormat(words.getString(key), locale).format(values);
	}

	String rows(int n) {
		return format("rowsOf", n);
	}

	String number(int n) {
		return NumberFormat.getIntegerInstance(locale).format(n);
	}

	/** @return for example <i>airport, day and hour</i> */
	String listed(List<String> names) {
		int last = names.size() - 1;
		return last < 1 ? join(names, "") : format("and", join(names.subList(0, last), ", "), names.get(last));
	}

	static String join(List<String> names, String between) {
		StringBuilder s = new StringBuilder();
		for (String n : names) {
			s.append(s.length() == 0 ? "" : between).append(n);
		}
		return s.toString();
	}

	/** @return which table the program reads now */
	String reading(TablesCheck tables) {
		JSONObject at = tables.getProgress();
		return at == null ? get("readingTables") : format("readingTable", at.optString("table"), at.optInt("number"), at.optInt("of"));
	}

	/** @return for example <i>6 tables, 2,462 rows</i> */
	String size(TablesCheck.Reading reading) {
		int rows = 0;
		List<JSONObject> tables = reading.list("tables");
		for (JSONObject t : tables) {
			rows += t.getInt("rows");
		}
		return format("tablesAndRows", format("tablesOf", tables.size()), rows(rows));
	}

	/** @return a path of links in words, as the page Review says it: <i>by ReportedObject, then Location</i> */
	String path(List<String> links) {
		return ReviewWords.path(words, locale, links);
	}

	// ---- problems

	String title(JSONObject p) {
		int n = p.getInt("rows");
		String kind = p.getString("problem"), table = p.getString("table"), columns = listed(TablesCheck.strings(p.optJSONArray("columns")));
		if (TablesCheck.NO_KEY.equals(kind)) {
			JSONObject proposed = p.optJSONObject("proposed");
			return proposed == null ? format("noKeyTitle", table) : format("noKeyProposedTitle", table, listed(TablesCheck.strings(proposed.getJSONArray("key"))));
		}
		String key = TablesCheck.EMPTY_KEY.equals(kind) ? "emptyKeyTitle" : TablesCheck.UNMATCHED_KEY.equals(kind) ? "unmatchedTitle"
				: TablesCheck.EMPTY_VALUE.equals(kind) ? "emptyValueTitle" : "emptyRowKeyTitle";
		return format(key, rows(n), table, n, TablesCheck.UNMATCHED_KEY.equals(kind) ? p.getString("references") : columns);
	}

	String text(JSONObject p, TablesCheck.Reading reading) {
		int n = p.getInt("rows");
		String kind = p.getString("problem"), columns = listed(TablesCheck.strings(p.optJSONArray("columns"))), of = rows(p.getInt("of"));
		if (TablesCheck.NO_KEY.equals(kind)) {
			return noKey(p, reading);
		}
		if (TablesCheck.UNMATCHED_KEY.equals(kind)) {
			List<JSONObject> examples = TablesCheck.objects(p.getJSONArray("examples"));
			List<String> named = new ArrayList<String>();
			for (JSONObject e : examples) {
				named.add(e.getString("value"));
			}
			String text = p.getInt("different") == 1 ? format("unmatchedText", columns, named.get(0), rows(n), p.getString("references"))
					: format("unmatchedTexts", columns, p.getInt("different"), p.getString("references"), join(named, ", ") + (p.getInt("different") > named.size() ? "\u2026" : ""));
			JSONObject near = p.optJSONObject("as_numbers");
			return near == null ? text : text + " " + format("asNumbers", near.getInt("rows"), near.getString("value"), near.getString("key"));
		}
		String text = TablesCheck.EMPTY_KEY.equals(kind) ? format("emptyKeyText", columns, n, of)
				: TablesCheck.EMPTY_VALUE.equals(kind) ? get("emptyValueText") : format("emptyRowKeyText", n);
		List<String> odd = new ArrayList<String>();
		for (JSONObject e : TablesCheck.objects(p.optJSONArray("written_as"))) {
			if (!e.getString("value").isEmpty()) {
				odd.add(e.getString("value"));
			}
		}
		return odd.isEmpty() ? text : text + " " + format("writtenAs", join(odd, ", "));
	}

	private String noKey(JSONObject p, TablesCheck.Reading reading) {
		if (p.has("proposed")) {
			return get("noKeyProposedText");
		}
		JSONObject table = reading.table(p.getString("table")), tried = table == null ? null : table.optJSONObject("tried");
		if (tried != null) {
			return format("keyRepeatsText", listed(TablesCheck.strings(tried.getJSONArray("key"))), tried.getInt("different_keys"), rows(table.getInt("rows")));
		}
		String closest = closest(p);
		return closest == null ? get("noKeyText") : get("noKeyText") + " " + closest;
	}

	/** @return which columns come closest to a key, or null */
	String closest(JSONObject problem) {
		JSONObject c = problem == null ? null : problem.optJSONObject("closest");
		return c == null ? null : format("keyClosest", listed(TablesCheck.strings(c.getJSONArray("key"))), number(c.optInt("repeats") + c.optInt("empty")), rows(problem.getInt("of")), c.getJSONArray("key").length());
	}

	/** @return a choice for a problem with this many rows; not each one names them */
	String choice(String choice, int rows) {
		String text = get("choice." + choice);
		return text.contains("{0") ? format("choice." + choice, rows) : text;
	}

	// ---- reasons

	/** @return why a file couldn't be read or a link isn't used, in the window's language when the program says it as a code, or else in the program's own words */
	String reason(JSONObject of) {
		JSONObject why = of.optJSONObject("why");
		String code = why == null ? "" : why.optString("code"), key = "because." + code;
		if (why == null || !words.containsKey(key)) {
			return of.optString("reason");
		}
		switch (code) {
		case "no-name":
			return format(key, why.optInt("column"));
		case "same-name":
			return format(key, why.optString("name"));
		case "not-csv":
			return format(key, why.optString("said"));
		case "cells":
			return format(key, why.optInt("cells"), why.optInt("header"));
		case "leave-table-out":
		case "table-not-read":
			return format(key, why.optString("table"));
		case "other-key":
			List<String> columns = TablesCheck.strings(why.optJSONArray("key"));
			return format(key, why.optInt("columns"), String.join(" + ", columns), columns.size());
		case "key-repeats":
			return format(key, why.optString("table"), String.join(" + ", TablesCheck.strings(why.optJSONArray("columns"))), why.optInt("rows"));
		default:
			return get(key);
		}
	}

	// ---- links

	/** @return what a link is like: how many rows meet in one, or why it isn't used */
	String about(JSONObject link, TablesCheck.Reading reading) {
		String table = link.getString("table"), to = link.getString("references"), columns = listed(TablesCheck.strings(link.getJSONArray("columns")));
		if (isWaiting(link)) {
			return waits(link);
		}
		if (!link.optBoolean("used")) {
			return isDropped(link, reading) ? get("linkDropped") : format("linkUnused", reason(link));
		}
		JSONObject there = reading.table(to);
		int match = link.optInt("match"), most = link.optInt("most_rows"), rows = there == null ? 0 : there.getInt("rows");
		String text = most <= 1 || rows == 0 ? format("linkOne", table, to) : format("linkMany", decimal(match / (double) rows), table, to, number(most));
		return match == link.getInt("rows") ? text : format("linkMatches", match, rows(link.getInt("rows")), to) + " " + text;
	}

	/** @return whether the user still has to confirm a proposed link or give it up; until then its columns aren't learned */
	static boolean isWaiting(JSONObject link) {
		return link.has("if_not_a_link");
	}

	/** What {@code check-data} says about a link that waits (#3560), a paragraph on each line. */
	private String waits(JSONObject link) {
		List<String> learned = new ArrayList<String>();
		StringBuilder free = new StringBuilder();
		for (JSONObject c : TablesCheck.objects(link.getJSONArray("if_not_a_link"))) {
			if (c.getBoolean("learn") && !c.has("also_in")) { // saying no to this link alone is enough
				learned.add(c.getString("column"));
			}
			free.append(free.length() == 0 ? "" : " ").append(asColumn(c));
		}
		String waits = learned.isEmpty() ? get("linkWaits") : format(learned.size() == 1 ? "linkWaitsOne" : "linkWaitsMany", listed(learned));
		String text = format("linkProposed", link.getString("table") + "." + join(TablesCheck.strings(link.getJSONArray("columns")), " + "), link.getString("references")) + "\n" + waits;
		return free.length() == 0 ? text : text + "\n" + format("ifNotLink", free);
	}

	/** @return what learning a column means once the user says that its link isn't one */
	private String asColumn(JSONObject c) {
		String name = c.getString("column");
		if (!c.getBoolean("learn")) {
			return format("stillNotLearned", name, get("why." + c.getString("reason")));
		}
		if (c.has("also_in")) {
			List<JSONObject> also = TablesCheck.objects(c.getJSONArray("also_in"));
			List<String> to = new ArrayList<String>();
			for (JSONObject k : also) {
				if (!to.contains(k.getString("references"))) {
					to.add(k.getString("references"));
				}
			}
			JSONObject alone = new JSONObject(c.toString());
			alone.remove("also_in");
			return format(also.size() == 1 ? "alsoInOne" : "alsoInMany", name, listed(to), asColumn(alone));
		}
		int other = c.optInt("other"), different = c.getInt("different");
		return "number".equals(c.getString("treat")) ? format("learnedNumber", name) : other > 0 ? format("learnedOther", name, different - other, other) : format("learnedValues", name, different);
	}

	static boolean isProposed(JSONObject link) {
		return TablesCheck.PROPOSED.equals(link.optString("by"));
	}

	static boolean isDropped(JSONObject link, TablesCheck.Reading reading) {
		for (JSONObject p : reading.list("problems")) {
			if (TablesCheck.DROP_LINK.equals(p.optString("choice")) && p.getString("table").equals(link.getString("table")) && p.getString("references").equals(link.getString("references"))
					&& TablesCheck.strings(p.getJSONArray("columns")).equals(TablesCheck.strings(link.getJSONArray("columns")))) {
				return true;
			}
		}
		return false;
	}

	/** @return whether Ask may not be able to use a link, because too many rows meet in one */
	static boolean isAbove(JSONObject link) {
		return link.optInt("above_limit") > 0;
	}

	String tooMany(JSONObject link, TablesCheck.Reading reading) {
		return format("manyTitle", link.getInt("above_limit"), rows(reading.table(link.getString("references")).getInt("rows")), link.getString("references"), link.getInt("ask_limit"),
				link.getString("table"), link.getInt("most_rows"));
	}

	// ---- who is left out

	/** @return the column where the rows left out differ most from those kept, says the program: the first one */
	static JSONObject mostDifferent(JSONObject who) {
		return who.getJSONArray("columns").length() == 0 ? null : who.getJSONArray("columns").getJSONObject(0);
	}

	/** @return whether the rows left out are like the rows kept; a difference that the program calls large names the group */
	String who(JSONObject who) {
		JSONObject column = mostDifferent(who);
		if (!column.optBoolean("large")) {
			return get("whoAlike");
		}
		JSONObject most = null;
		for (JSONObject s : TablesCheck.objects(column.getJSONArray("states"))) {
			if (most == null || s.getDouble("left_out") - s.getDouble("kept") > most.getDouble("left_out") - most.getDouble("kept")) {
				most = s;
			}
		}
		String name = column.getString("column"), state = most.getString("state"), out = percent(most.getDouble("left_out")), kept = percent(most.getDouble("kept"));
		String text = most.getDouble("left_out") >= 90 ? format("whoLargeMost", name, state, kept) : format("whoLarge", out, name, state, kept);
		return who.getInt("left_out") >= FEW ? text : text + " " + get("whoFew");
	}

	String percent(double of100) {
		return NumberFormat.getPercentInstance(locale).format(of100 / 100);
	}

	private String decimal(double x) {
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setMaximumFractionDigits(1);
		return f.format(x);
	}
}
