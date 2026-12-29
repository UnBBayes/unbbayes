package unbbayes.learning.mebn.gui;

import java.math.BigDecimal;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.learning.mebn.gui.AskModel.Change;
import unbbayes.learning.mebn.gui.AskModel.Doing;
import unbbayes.learning.mebn.gui.AskProgram.Reply;
import unbbayes.learning.mebn.gui.AskResult.Cases;
import unbbayes.learning.mebn.gui.AskResult.Cell;
import unbbayes.learning.mebn.gui.AskResult.Other;
import unbbayes.learning.mebn.gui.AskResult.States;
import unbbayes.learning.mebn.gui.AskResult.Value;
import unbbayes.learning.mebn.gui.AskResult.When;
import unbbayes.learning.mebn.gui.AskTables.Matches;
import unbbayes.learning.mebn.gui.HeldOutResults.Column;
import unbbayes.learning.mebn.gui.HeldOutResults.Label;

/**
 * Says what the Ask page shows, in the user's language (#3023): the question, what is known, the answer, and how far to trust it. {@link AskPage} shows
 * these sentences and {@link #copy} puts them in a text, so the two can't differ. It works out no probability.
 */
final class AskWords extends PageWords {

	/** How many states of the answer have a line of their own. */
	static final int LINES = 8;

	private static final Pattern TOO_LARGE = Pattern.compile("the question is too large(?:\\. (.+?) of (.+) depends on (.+) in ([\\d,]+) linked rows \\(through (.+?)\\))?\\. UnBBayes said: .*", Pattern.DOTALL);
	private static final Pattern UNCHECKED = Pattern.compile("the check in double precision could not run: (.*)", Pattern.DOTALL);
	private static final Pattern EMPTY = Pattern.compile("(?:its key )?(.+) is empty"), NAMES = Pattern.compile("(.+) names (.+), which isn't in (.+)", Pattern.DOTALL),
			BELONGS = Pattern.compile("it belongs to a row of (.+) that is left out");

	/** A line of the answer. */
	static final class Line {
		final String name, percent;
		final double part;
		/** The most likely one; none is when two look the same. */
		final boolean first;

		Line(String name, String percent, double part, boolean first) {
			this.name = name;
			this.percent = percent;
			this.part = part;
			this.first = first;
		}
	}

	private final AskModel model;
	private final HeldOutResults quality;

	/** @param quality what the Quality page says, or null when it can't be read */
	AskWords(ResourceBundle words, Locale locale, AskModel model, HeldOutResults quality) {
		super(words, locale, "ask.");
		this.model = model;
		this.quality = quality;
		tellApart(model.tables.columns);
	}

	// ---- the row

	/** @return the line under the fields of the key: how many rows there are, or that there is none with this key */
	String rows() {
		AskTables.Table table = model.table();
		if (model.getRow() >= 0 || !model.isAnythingTyped()) {
			return count("rows", table.rows());
		}
		Matches found = model.matching();
		boolean cut = found.count > found.rows.size();
		String first = cut ? say("rows.first", number(found.rows.size()), number(found.count)) : null;
		AskTables.LeftOut out = model.leftOut();
		if (out != null) {
			String why = say("leftOut", because(out));
			return found.count == 0 ? why : why + " " + (cut ? first : say(one("leftOut.others", found.count), number(found.count)));
		} else if (cut) {
			return first;
		}
		return found.count > 0 ? say(one("rows.match", found.count), number(found.count)) : noRow();
	}

	private String noRow() {
		List<String> parts = new ArrayList<String>();
		for (int i = 0; i < model.getTyped().size(); i++) {
			String t = model.getTyped().get(i).trim();
			if (!t.isEmpty()) {
				parts.add(model.table().keyColumns.get(i) + " " + t);
			}
		}
		return say("noRow", model.table().name, names(parts));
	}

	/** @return whether the typed key is that of a row that was left out in Data */
	boolean isLeftOut() {
		return model.leftOut() != null;
	}

	/** Why the row was left out: from the code, or from the program's words when the run has no codes. */
	private String because(AskTables.LeftOut row) {
		String code = row.why == null ? "" : row.why.optString("code");
		if (code.equals("empty-key") || code.equals("empty")) {
			return say("leftOut.empty", listed(row.why));
		} else if (code.equals("not-there")) {
			return say("leftOut.names", listed(row.why), row.why.optString("value"), row.why.optString("table"));
		} else if (code.equals("belongs")) {
			return say("leftOut.belongs", row.why.optString("table"));
		}
		Matcher empty = EMPTY.matcher(row.reason), names = NAMES.matcher(row.reason), belongs = BELONGS.matcher(row.reason);
		return belongs.matches() ? say("leftOut.belongs", belongs.group(1)) : names.matches() ? say("leftOut.names", columns(names.group(1)), names.group(2), names.group(3))
				: empty.matches() ? say("leftOut.empty", columns(empty.group(1))) : row.reason;
	}

	private String listed(JSONObject why) {
		List<String> all = new ArrayList<String>();
		JSONArray columns = why.optJSONArray("columns");
		for (int i = 0; columns != null && i < columns.length(); i++) {
			all.add(columns.optString(i));
		}
		return names(all);
	}

	/** The program joins the columns of a key with a plus sign. */
	private String columns(String joined) {
		return names(java.util.Arrays.asList(joined.split(" \\+ ")));
	}

	String key(String column, int row) {
		return String.join(", ", model.tables.tableOf(column).key(row));
	}

	/** @return a column of a row, for example <i>Load (m3, d3)</i> */
	String place(Value v) {
		return say("place", name(v.column), key(v.column, v.row));
	}

	// ---- what is known

	/** @return the line under <i>What is known</i> */
	String knownLine() {
		if (model.getKnown().known.isEmpty()) {
			return say("known.nothing");
		}
		for (Value v : model.getKnown().known) {
			if (states(v.column).isNumbers()) {
				return say("known.line") + " " + say("known.number");
			}
		}
		return say("known.line");
	}

	private States states(String column) {
		return model.getKnown().states.get(column);
	}

	/** @return what the states of a column are called, in order */
	List<String> stateNames(String column) {
		States s = states(column);
		if (s == null || !s.isNumbers()) {
			return s == null ? Collections.<String>emptyList() : s.names;
		}
		List<Double> limits = new ArrayList<Double>();
		for (int i = 0; i + 1 < s.names.size() && s.group.get(i + 1); i++) {
			limits.add(s.upTo.get(i));
		}
		List<String> groups = groupNames(limits, model.tables.isYears(column)), said = new ArrayList<String>();
		for (int i = 0; i < s.names.size(); i++) {
			said.add(s.group.get(i) ? groups.get(i) : s.names.get(i));
		}
		return said;
	}

	/** @return a value as the user has it now, and in their tables when they changed it */
	String value(Value v) {
		Change c = model.changeOf(v);
		if (c.state == null) {
			return cell(v.column, v.inTables);
		}
		String now = stateNames(v.column).get(c.state);
		return say("instead", c.number == null ? now : say("group", number(v.column, plainNumber(c.number)), now), own(v.column, v.inTables));
	}

	/** @return the number that the user typed, or that the tables have, or null when only a state is known */
	private Double numberOf(Value v) {
		Change c = model.changeOf(v);
		if (c.state != null) {
			return c.number;
		}
		if (!v.inTables.own || v.inTables.text == null || !states(v.column).isNumbers()) {
			return null;
		}
		try {
			return Double.valueOf(v.inTables.text.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** @return 1 for a number above everything that the model learned from, -1 for one below, else 0 */
	private int beyond(Value v) {
		double[] range = model.tables.rangeOf(v.column);
		Double x = range == null || !model.isUsed(v) ? null : numberOf(v);
		return x == null ? 0 : x > range[1] ? 1 : x < range[0] ? -1 : 0;
	}

	/** @return a sentence for each known number that is beyond the data, for example <i>120 is more than any Load the model learned from (5 to 100). It counts as over 65.97.</i> */
	List<String> beyondData() {
		return beyondData("");
	}

	/** @param copy <code>"copy."</code> for a text that can be given to others: without the smallest and the largest, which are numbers of other rows */
	private List<String> beyondData(String copy) {
		Set<String> lines = new LinkedHashSet<String>();
		for (Value v : model.getKnown().known) {
			int side = beyond(v);
			if (side != 0) {
				boolean years = model.tables.isYears(v.column);
				double[] range = model.tables.rangeOf(v.column);
				lines.add(say(copy + (side > 0 ? "beyond.more" : "beyond.less"), exact(numberOf(v), years, locale), name(v.column), stateNames(v.column).get(model.stateOf(v)),
						exact(range[0], years, locale), exact(range[1], years, locale)));
			}
		}
		return new ArrayList<String>(lines);
	}

	/**
	 * @return that none of the cases behind the answer has a number like the one that is known, for example <i>None of them has a Load over 100.</i> Only
	 *         where the asked column depends on that number itself: null when it doesn't, or when it could be the number of another row
	 */
	String noCaseLikeIt(Cases c) {
		if (!c.column.equals(model.getColumn()) || c.cases == null || c.cases == 0) {
			return null;
		}
		Set<String> lines = new LinkedHashSet<String>();
		for (When w : c.when) {
			States s = states(w.column);
			if (!"is".equals(w.how) || s == null) {
				continue;
			}
			boolean mine = model.tables.tableOf(w.column) == model.table(), more = false, less = false, within = false;
			for (Value v : model.getKnown().known) {
				boolean own = mine && v.row == model.getRow();
				if (v.column.equals(w.column) && model.isUsed(v) && s.names.get(model.stateOf(v)).equals(w.state)) {
					if (own) {
						more = less = within = false; // the asked row's own number is meant, whatever the others are
					}
					more |= beyond(v) > 0;
					less |= beyond(v) < 0;
					within |= beyond(v) == 0;
					if (own) {
						break;
					}
				}
			}
			if (!within && more != less) {
				lines.add(say(more ? "cases.noneOver" : "cases.noneUnder", name(w.column), exact(model.tables.rangeOf(w.column)[more ? 1 : 0], model.tables.isYears(w.column), locale)));
			}
		}
		return lines.isEmpty() ? null : String.join(" ", lines);
	}

	/** A cell with what the model knows of it: the group of a number, and <i>other</i> for a rare value. */
	private String cell(String column, Cell cell) {
		String state = stateNames(column).get(cell.state);
		if (!cell.own || state.equals(cell.text)) {
			return state;
		}
		return states(column).group.get(cell.state) ? say("group", own(column, cell), state) : isOther(column, cell.state) ? say("learnedAs", own(column, cell), state) : state;
	}

	/** What the table itself says. */
	private String own(String column, Cell cell) {
		return !cell.own ? stateNames(column).get(cell.state) : cell.text == null ? say("empty") : states(column).isNumbers() ? number(column, cell.text) : cell.text;
	}

	private boolean isOther(String column, int state) {
		Other o = model.getKnown().other.get(column);
		return o != null && o.state == state;
	}

	/** A number of the tables with all its digits, in the user's language. */
	private String number(String column, String text) {
		try {
			BigDecimal x = new BigDecimal(text.trim());
			if (x.scale() > 20 || x.precision() - x.scale() > 15) {
				return text;
			}
			NumberFormat f = NumberFormat.getNumberInstance(locale);
			f.setGroupingUsed(!model.tables.isYears(column));
			f.setMinimumFractionDigits(Math.max(0, x.scale()));
			f.setMaximumFractionDigits(Math.max(0, x.scale()));
			return f.format(x);
		} catch (NumberFormatException e) {
			return text;
		}
	}

	private static String plainNumber(double x) {
		return new BigDecimal(Double.toString(x)).stripTrailingZeros().toPlainString();
	}

	/** @return a number as people write it in this language, or null. Where the point separates thousands, 46.1 still is a number with a decimal */
	Double typedNumber(String text) {
		DecimalFormatSymbols s = new DecimalFormatSymbols(locale);
		String t = text.trim().replace('−', '-'), group = Pattern.quote(String.valueOf(s.getGroupingSeparator())), point = Pattern.quote(String.valueOf(s.getDecimalSeparator()));
		if (t.matches("-?\\d{1,3}(" + group + "\\d{3})+(" + point + "\\d+)?")) {
			t = t.replace(String.valueOf(s.getGroupingSeparator()), "");
		}
		t = t.replace(s.getDecimalSeparator(), '.');
		return t.matches("-?(\\d+(\\.\\d*)?|\\.\\d+)") ? Double.valueOf(t) : null;
	}

	/** @return what the tables have for the value that is asked for, which the model isn't told */
	String inTables() {
		AskResult k = model.getKnown();
		if (k.inTables.own && k.inTables.text == null) {
			return say("inTables.empty", name(k.column), key(k.column, k.row));
		}
		String mine = states(k.column).isNumbers() ? own(k.column, k.inTables) : cell(k.column, k.inTables);
		return say("inTables", name(k.column), key(k.column, k.row), mine);
	}

	// ---- the answer

	/** @return the title of the answer: the column and the row */
	String asked() {
		return say("of", name(model.getColumn()), key(model.getColumn(), model.getRow()));
	}

	/** @return the most likely state and its probability */
	String headline() {
		Line first = lines(model.getAnswer().probabilities).get(0);
		return say(states(model.getColumn()).isNumbers() ? "answer.group" : "answer", first.name, first.percent);
	}

	/** @return the lines of the answer, the most likely first */
	List<Line> lines() {
		return lines(model.getAnswer().probabilities);
	}

	/** @return the lines of the answer without any known value, in the order of {@link #lines()}, or null */
	List<Line> before() {
		AskResult b = model.getBefore();
		return b == null || b.before == null || !isAnythingUsed() ? null : lines(b.before);
	}

	/** @return why there is no answer without the known values, or null */
	String noBefore() {
		AskResult b = model.getBefore();
		return b == null || b.noBefore == null || !isAnythingUsed() ? null : say("before.none", noAnswer(b.noBefore));
	}

	private List<Line> lines(double[] parts) {
		final double[] answer = model.getAnswer().probabilities;
		List<String> names = stateNames(model.getColumn());
		List<Integer> order = new ArrayList<Integer>();
		int most = 0;
		for (int i = 0; i < parts.length; i++) {
			order.add(i);
			most = parts[i] > parts[most] ? i : most;
		}
		Collections.sort(order, new Comparator<Integer>() {
			public int compare(Integer a, Integer b) {
				return Double.compare(answer[b], answer[a]);
			}
		});
		boolean tie = false;
		for (int i = 0; i < parts.length; i++) {
			tie |= i != most && percent(parts[i]).equals(percent(parts[most]));
		}
		List<Line> lines = new ArrayList<Line>();
		int own = parts.length <= LINES ? parts.length : LINES - 1; // never "the 1 other"
		double rest = 0;
		for (int i = 0; i < parts.length; i++) {
			int state = order.get(i);
			if (i < own) {
				lines.add(new Line(names.get(state), percent(parts[state]), parts[state], state == most && !tie));
			} else {
				rest += parts[state];
			}
		}
		if (own < parts.length) {
			lines.add(new Line(say("rest", number(parts.length - own)), percent(rest), rest, false));
		}
		return lines;
	}

	/** One decimal. What isn't impossible or certain never looks as if it were. */
	String percent(double p) {
		return p > 0 && p < 0.0005 ? say("percent.least", decimal(0.1, 1, false)) : p < 1 && p >= 0.9995 ? say("percent.most", decimal(99.9, 1, false)) : say("percent", decimal(p * 100, 1, false));
	}

	private boolean isAnythingUsed() {
		return used() > 0;
	}

	private int used() {
		int n = 0;
		for (Value v : model.getKnown().known) {
			n += model.isUsed(v) ? 1 : 0;
		}
		return n;
	}

	/** @return the line under the answer: what it was given, and what a state stands for */
	List<String> answerLines() {
		return answerLines("");
	}

	/** @param copy <code>"copy."</code> for a text that is read without the page, where nothing is on the left or in grey */
	private List<String> answerLines(String copy) {
		int used = used(), idle = 0;
		for (Value v : model.getKnown().known) {
			idle += model.isUsed(v) && !v.used ? 1 : 0;
		}
		String with = used == 0 ? say(copy + "with.none") : count(copy + "with", used);
		if (idle > 0) {
			with += " " + (idle == used ? say(one(copy + "idle.all", used)) : count(copy + "idle", idle));
		}
		States s = states(model.getColumn());
		if (s.isNumbers()) {
			with += " " + say("groups", number(Collections.frequency(s.group, true)));
		}
		List<String> lines = new ArrayList<String>();
		lines.add(with);
		Other o = model.getKnown().other.get(model.getColumn());
		if (o != null) {
			lines.add(say("other.is", s.names.get(o.state), few(o.values, o.different)));
		}
		lines.addAll(countAsOther());
		return lines;
	}

	/** <i>SFO counts as "other" here, together with DEN, JFK and SEA.</i> One line for each column. */
	private List<String> countAsOther() {
		Map<String, Set<String>> mine = new LinkedHashMap<String, Set<String>>();
		for (Value v : model.getKnown().known) {
			if (v.used && model.isUsed(v) && model.changeOf(v).state == null && v.inTables.own && v.inTables.text != null && isOther(v.column, v.inTables.state)) {
				if (!mine.containsKey(v.column)) {
					mine.put(v.column, new LinkedHashSet<String>());
				}
				mine.get(v.column).add(v.inTables.text);
			}
		}
		List<String> lines = new ArrayList<String>();
		for (Map.Entry<String, Set<String>> e : mine.entrySet()) {
			Other o = model.getKnown().other.get(e.getKey());
			List<String> others = new ArrayList<String>(o.values);
			others.removeAll(e.getValue());
			int left = o.different - e.getValue().size();
			String as = states(e.getKey()).names.get(o.state), who = few(new ArrayList<String>(e.getValue()), e.getValue().size());
			lines.add(say(one(left > 0 ? "counts" : "counts.alone", e.getValue().size()), who, as, few(others, left)));
		}
		return lines;
	}

	/** Up to six names, else the first five and how many more there are. */
	private String few(List<String> names, int different) {
		return different <= NAMED && names.size() <= NAMED ? names(names) : shared("andMore", String.join(", ", names.subList(0, Math.min(NAMED - 1, names.size()))), number(different - Math.min(NAMED - 1, names.size())));
	}

	/** @return all names of the asked column's <i>other</i>, for a tooltip, or null when the line has them all */
	String allOthers() {
		Other o = model.getKnown().other.get(model.getColumn());
		return o == null || o.different <= NAMED ? null : o.different > o.values.size() ? shared("andMore", String.join(", ", o.values), number(o.different - o.values.size())) : names(o.values);
	}

	// ---- how far to trust it

	/** @return what the test found about the asked column, or null when the report can't be read or doesn't have it */
	private Column tested() {
		for (Column c : quality == null ? Collections.<Column>emptyList() : quality.columns) {
			if (c.name.equals(model.getColumn())) {
				return c;
			}
		}
		return null;
	}

	/** @return what Quality says about the column */
	String quality() {
		Column c = tested();
		return c == null ? say("quality.unknown", name(model.getColumn()))
				: say("quality." + c.label.name().toLowerCase(Locale.ROOT), name(c.name), c.given == null ? "" : decimal(c.given.mean, 2, false));
	}

	/** @return whether the test doesn't show that the model predicts the column. That is said before the answer */
	boolean isDoubted() {
		Column c = tested();
		return c != null && c.label != Label.BETTER;
	}

	/** @return a line of the cases behind the answer */
	String cases(Cases c) {
		List<String> when = new ArrayList<String>();
		for (When w : c.when) {
			States s = states(w.column);
			int at = s == null ? -1 : s.names.indexOf(w.state);
			when.add("empty".equals(w.how) ? say("when.empty", HeldOutResults.tableOf(w.column)) : say("when." + w.how, name(w.column), at < 0 ? w.state : stateNames(w.column).get(at)));
		}
		String of = when.isEmpty() ? name(c.column) : say("when", name(c.column), names(when));
		return c.cases == null ? say("cases.unknown", name(c.column)) : say(c.low ? "cases.low" : "cases.line", of, number(c.cases), number(model.tables.minSupport));
	}

	/** @return what UnBBayes itself warned of, or null */
	String warnings() {
		List<String> all = model.getAnswer().warnings;
		return all.isEmpty() ? null : say("warnings", String.join(" ", all));
	}

	// ---- no answer

	/** @return what the answer's side says while there is none */
	String nothingYet() {
		Doing doing = model.getDoing();
		return model.getRow() < 0 ? say("choose") : doing == Doing.ASKING || model.getKnown() == null ? say("wait") : say(model.isChangedSince() ? "again" : "press");
	}

	/** @return why the last question has no answer, or null */
	String failed() {
		Reply r = model.getFailed();
		return r == null ? null : r == Reply.NO_PROGRAM ? say("noProgram") : noAnswer(r.error);
	}

	private String noAnswer(String error) {
		Matcher large = TOO_LARGE.matcher(error), unchecked = UNCHECKED.matcher(error);
		if (large.find()) {
			String said = say("tooLarge");
			if (large.group(1) != null) {
				said += " " + say("tooLarge.link", name(large.group(1)), large.group(2), name(large.group(3)), large.group(4), large.group(5));
			}
			return isAnythingLeftOut() ? said + " " + say("tooLarge.tick") : said;
		}
		return unchecked.find() ? say("unchecked", unchecked.group(1)) : say("other", error);
	}

	private boolean isAnythingLeftOut() {
		return model.getKnown() != null && used() < model.getKnown().known.size();
	}

	// ---- the bottom of the window

	String status() {
		switch (model.getDoing()) {
		case ASKING:
			return say("working", number(model.getSeconds()));
		case LISTING:
			return say("listing", number(model.getSeconds()));
		default:
			AskResult a = model.getAnswer();
			return a == null ? " " : a.leftOut > 0 ? count("status.leftOut", a.leftOut) : say("status.exact");
		}
	}

	/**
	 * @param source the name of the run
	 * @return the answer as plain text. Of the tables it has only the values that the page shows as given to the model
	 */
	String copy(String source) {
		List<String> all = new ArrayList<String>();
		if (isDoubted()) {
			all.add(quality());
		}
		all.add(asked());
		add(all, lines());
		all.addAll(answerLines("copy."));
		if (isAnythingUsed()) {
			all.add("");
			all.add(say("known"));
		}
		for (Value v : model.getKnown().known) {
			if (model.isUsed(v)) {
				all.add("- " + say("copy.line", place(v), value(v)));
			}
		}
		all.addAll(beyondData("copy."));
		if (before() != null) {
			all.add("");
			all.add(say("before"));
			add(all, before());
			all.add(say("before.line"));
		}
		all.add("");
		all.add(say("trust"));
		if (!isDoubted()) {
			all.add(quality());
		}
		all.add(say("notTest"));
		if (model.getAnswer().cases != null) {
			for (Cases c : model.getAnswer().cases) {
				all.add("- " + cases(c));
			}
		}
		if (warnings() != null) {
			all.add(warnings());
		}
		all.add("");
		all.add(status());
		all.add(shared("export.from", source));
		return plain(String.join("\n", all)) + "\n";
	}

	private void add(List<String> all, List<Line> lines) {
		for (Line l : lines) {
			all.add("- " + say("copy.line", l.name, l.percent));
		}
	}
}
