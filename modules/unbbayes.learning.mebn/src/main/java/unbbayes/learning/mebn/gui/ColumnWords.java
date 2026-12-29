package unbbayes.learning.mebn.gui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

/** Says how each column is learned, and how long learning takes (#3019). Every number comes from the program. */
final class ColumnWords {

	private static final Pattern NOT_ONE = Pattern.compile("choices: (.+) can't be a (number|date): '(.*)' isn't one", Pattern.DOTALL);
	private static final Pattern ONE_VALUE = Pattern.compile("choices: (.+) has only one value, so it can only be left out", Pattern.DOTALL);

	private final DataWords say;
	private final Locale locale;

	ColumnWords(DataWords say, Locale locale) {
		this.say = say;
		this.locale = locale;
	}

	// ---- one column

	/** @return for example <i>Category</i> */
	String kind(JSONObject column) {
		String treat = column.getString("treat");
		return say.get(TablesCheck.LEAVE_OUT.equals(treat) ? "kindLeftOut" : "treat." + treat);
	}

	/** As {@link #note(JSONObject, String)}, of a column whose values no other column has. */
	String note(JSONObject column) {
		return note(column, null);
	}

	/**
	 * @param instead the column with the same values that is learned in place of this one, or null
	 * @return what the user should know about how a column is learned, or why it isn't; null when there is nothing to say
	 */
	String note(JSONObject column, String instead) {
		if (!column.optBoolean("learn")) {
			if (TablesCheck.isPart(column)) {
				return part(column, instead);
			}
			return say.get("why." + column.getString("reason"));
		}
		JSONObject other = column.optJSONObject("other");
		if (other != null) {
			List<String> kept = new ArrayList<String>();
			for (JSONObject s : TablesCheck.objects(column.getJSONArray("states"))) {
				if ("value".equals(s.optString("is"))) {
					kept.add(s.getString("state"));
				}
			}
			return say.format("becomesOther", say.listed(kept), other.getInt("different"), say.rows(other.getInt("rows")));
		}
		if (column.has("cuts")) {
			List<String> groups = groups(column);
			return say.format(hasMissing(column) ? "groupsAndMissing" : "groupsAre", groups.size(), DataWords.join(groups, ", "));
		}
		return "few-numbers".equals(column.optString("reason")) ? say.get("fewNumbers") : null;
	}

	/** @return the smallest and the largest number in the rows, for example <i>32 to 99.7</i>, or null when it isn't learned as a number or an older program doesn't say */
	String range(JSONObject column) {
		if (!column.optBoolean("learn") || !column.has("cuts") || !column.has("smallest") || !column.has("largest")) {
			return null;
		}
		boolean years = column.optBoolean("years");
		return say.format("numberRange", PageWords.exact(column.getDouble("smallest"), years, locale), PageWords.exact(column.getDouble("largest"), years, locale));
	}

	/** @return whether the model will have the number itself, and not only its groups (TheoryExporter.cutsOf) */
	static boolean isNumberInModel(JSONObject column) {
		JSONArray edges = column.optJSONArray("edges");
		if (!column.optBoolean("learn") || !column.has("cuts") || edges == null || hasMissing(column)) {
			return false;
		}
		for (int i = 0; i < edges.length(); i++) {
			if (edges.isNull(i)) {
				return false; // a limit that is infinite
			}
		}
		return true;
	}

	/** @return why a column of numbers is a category in the model, or null when it isn't, or when an older program made the check */
	String staysCategory(JSONObject column) {
		return column.optBoolean("learn") && column.has("cuts") && column.has("edges") && hasMissing(column) ? say.get("staysCategory") : null;
	}

	private static boolean hasMissing(JSONObject column) {
		for (JSONObject s : TablesCheck.objects(column.optJSONArray("states"))) {
			if ("missing".equals(s.optString("is"))) {
				return true;
			}
		}
		return false;
	}

	/** Of a part of a key or a link that isn't learned: what it is, and what a tick does (#3315). */
	private String part(JSONObject column, String instead) {
		if (instead != null) {
			return say.format("part.same", instead);
		}
		JSONObject part = column.getJSONObject("part");
		List<String> here = TablesCheck.namesIn(column, "points_here");
		String what = say.get("part." + part.getString("of")), usual = part.optString("usual");
		if (!here.isEmpty()) {
			what += " " + say.format("part.here", say.listed(here), here.size());
		}
		boolean chosen = "chosen".equals(column.optString("reason"));
		String why = chosen ? "why.chosen" : TablesCheck.DATE.equals(column.getString("treat")) ? "why.date"
				: TablesCheck.NUMBER.equals(usual) || TablesCheck.CATEGORY.equals(usual) ? "part.tick." + usual : "why." + part.getString("why");
		return what + " " + say.get(why);
	}

	/** @return which tables have columns that a part of a key can explain, or null when it is as with any other column */
	String explains(JSONObject column) {
		List<String> tables = new ArrayList<String>();
		tables.add(column.getString("table"));
		for (JSONObject c : TablesCheck.objects(TablesCheck.isPart(column) ? column.getJSONObject("part").optJSONArray("points_here") : null)) {
			if (!tables.contains(c.getString("table"))) {
				tables.add(c.getString("table"));
			}
		}
		return tables.size() < 2 ? null : say.format("part.explains", say.listed(tables));
	}

	/** @return the values that become <i>other</i>, or null; the program lists only the first ones of many */
	String merged(JSONObject column) {
		JSONObject other = column.optJSONObject("other");
		if (other == null) {
			return null;
		}
		List<String> values = new ArrayList<String>();
		for (Object v : other.getJSONArray("values")) {
			values.add(String.valueOf(v));
		}
		return say.format("becomeOther", DataWords.join(values, ", ") + (values.size() < other.getInt("different") ? "\u2026" : ""));
	}

	/** @return the names of a column's states, with its groups of numbers in words */
	List<String> states(JSONObject column) {
		List<String> groups = column.has("cuts") ? groups(column) : new ArrayList<String>(), names = new ArrayList<String>();
		int g = 0;
		for (JSONObject s : TablesCheck.objects(column.optJSONArray("states"))) {
			names.add("group".equals(s.optString("is")) && g < groups.size() ? groups.get(g++) : s.getString("state"));
		}
		return names;
	}

	/** As the program names them (owndata.group_names), in the user's language. */
	private List<String> groups(JSONObject column) {
		JSONArray cuts = column.getJSONArray(column.has("limits") ? "limits" : "cuts"); // rounded as in the report, or an older program's
		List<String> groups = new ArrayList<String>(), edges = new ArrayList<String>();
		if (cuts.length() == 0) {
			groups.add(say.get("groupAny"));
			return groups;
		}
		List<Double> limits = new ArrayList<Double>();
		for (int i = 0; i < cuts.length(); i++) {
			limits.add(cuts.isNull(i) ? null : cuts.getDouble(i));
		}
		for (int digits = PageWords.digits(limits); digits < 18; digits++) { // as many as it takes to tell two limits apart
			edges.clear();
			for (int i = 0; i < cuts.length(); i++) {
				edges.add(cuts.isNull(i) ? "\u221e" : limit(cuts.getDouble(i), column.optBoolean("years"), digits));
			}
			Set<String> different = new LinkedHashSet<String>(edges);
			if (different.size() == edges.size()) {
				break;
			}
		}
		groups.add(say.format("groupUpTo", edges.get(0)));
		for (int i = 1; i < edges.size(); i++) {
			groups.add(say.format("groupBetween", edges.get(i - 1), edges.get(i)));
		}
		groups.add(say.format("groupOver", edges.get(edges.size() - 1)));
		return groups;
	}

	private String limit(double x, boolean year, int digits) {
		boolean whole = x == Math.rint(x);
		if (Math.abs(x) >= 1e15 || !whole && Math.abs(x) < 1e-6) {
			DecimalFormat f = new DecimalFormat("0.#################E0", DecimalFormatSymbols.getInstance(locale));
			f.setMaximumFractionDigits(digits - 1);
			return f.format(x);
		}
		int before = Long.toString((long) Math.abs(x)).length();
		BigDecimal rounded = whole ? new BigDecimal(x) : new BigDecimal(x).round(new MathContext(Math.max(digits, before), RoundingMode.HALF_EVEN));
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setGroupingUsed(!year);
		f.setMaximumFractionDigits(Math.max(0, rounded.stripTrailingZeros().scale()));
		return f.format(rounded);
	}

	/** @return how much of a column a state has, for example <i>47.3%</i> */
	String share(int rows, int of) {
		NumberFormat f = NumberFormat.getPercentInstance(locale);
		f.setMinimumFractionDigits(1);
		f.setMaximumFractionDigits(1);
		return f.format(of == 0 ? 0 : rows / (double) of);
	}

	/** @return the column that the program refused to treat as asked, or null when it doesn't name one */
	static String refusedColumn(String why) {
		Matcher m = NOT_ONE.matcher(why == null ? "" : why), one = ONE_VALUE.matcher(why == null ? "" : why);
		return m.matches() ? m.group(1) : one.matches() ? one.group(1) : null;
	}

	/** @param why what the program said when it refused to treat a column in another way */
	String refused(String why) {
		Matcher m = NOT_ONE.matcher(why == null ? "" : why);
		if (m.matches()) {
			return say.format("number".equals(m.group(2)) ? "notANumber" : "notADate", m.group(3));
		}
		return why == null || why.isEmpty() ? say.get("checkFailedText") : ONE_VALUE.matcher(why).matches() ? say.get("onlyOneValue") : say.format("notPossible", why);
	}

	/** @return a choice about an arc: <i>Type → Temperature by Machine: left out</i> */
	String arc(JSONObject arc, List<JSONObject> all) {
		String key = TablesCheck.USE.equals(arc.getString("choice")) ? "arcUsed" : "arcLeftOut";
		return say.format(key, name(arc.getString("parent"), all), name(arc.getString("child"), all), say.path(TablesCheck.strings(arc.getJSONArray("links"))));
	}

	/** @return why a choice about an arc isn't used now, or null when it is */
	String hindered(JSONObject arc, TablesCheck tables) {
		String why = tables.hinders(arc);
		if (why == null) {
			return null;
		}
		List<JSONObject> all = tables.getReading().columns();
		String parent = name(arc.getString("parent"), all), child = name(arc.getString("child"), all);
		if (TablesCheck.NOT_LEARNED.equals(why)) {
			for (JSONObject c : tables.getReading().learned()) {
				if (TablesCheck.nameOf(c).equals(arc.getString("child"))) {
					return say.format("arcWaits.column", parent);
				}
			}
			return say.format("arcWaits.column", child);
		}
		return TablesCheck.BELOW.equals(why) ? say.format("arcWaits.order", parent, child)
				: TablesCheck.NO_LINK.equals(why) ? say.format("arcWaits.link", tables.missingLink(TablesCheck.strings(arc.getJSONArray("links")))) : say.get("arcWaits.path");
	}

	/** @return a column's name, with its table when another column in the list has the same one */
	static String name(String full, List<JSONObject> all) {
		int same = 0;
		String name = full;
		for (JSONObject c : all) {
			if (TablesCheck.nameOf(c).equals(full)) {
				name = c.getString("column");
			}
		}
		for (JSONObject c : all) {
			same += c.getString("column").equals(name) ? 1 : 0;
		}
		return same > 1 ? full : name;
	}

	// ---- how long, and how large

	/** Rounded down, never exact, as the program rounds it (estimate.time_text): <i>less than a minute</i>, <i>at least 1 hour 20 minutes</i>. */
	String time(double seconds) {
		long minutes = (long) (seconds / 60);
		if (minutes < 1) {
			return say.get("timeUnder");
		}
		if (minutes > 10) {
			minutes -= minutes % 5; // 1 hour 23 minutes would sound measured
		}
		long hours = minutes / 60, left = minutes % 60;
		String h = say.format("timeHours", hours), m = say.format("timeMinutes", left);
		return say.format("timeAtLeast", hours == 0 ? m : left == 0 ? h : say.format("timeHoursMinutes", h, m));
	}

	/** @return for example <i>12 GB</i> */
	String memory(double bytes) {
		return bytes >= 9.5e8 ? say.number((int) Math.round(bytes / 1e9)) + " GB" : say.number((int) Math.max(1, Math.round(bytes / 1e6))) + " MB";
	}

	/** @return how long learning takes, as a sentence of the status line */
	String takes(TimeCheck time, int parents) {
		double seconds = time.getEstimate() == null ? -1 : time.getEstimate().seconds(parents);
		return time.isBusy() ? say.get("timeWorking") : seconds < 0 ? say.get("timeUnknown") + "." : say.format("timeTakes", time(seconds));
	}

	/** @return a choice of <i>Most parents</i>, with its own time */
	String parents(TimeCheck time, int parents) {
		double seconds = time.getEstimate() == null ? -1 : time.getEstimate().seconds(parents);
		return time.isBusy() ? say.format("parentsIs", parents, say.get("timeWorking")) : seconds < 0 ? say.format("parentsIs", parents, say.get("timeUnknown")) : say.format("parentsTake", parents, time(seconds));
	}
}
