package unbbayes.learning.mebn.gui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DateFormat;
import java.text.DateFormatSymbols;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.learning.mebn.gui.HeldOutResults.Arc;
import unbbayes.learning.mebn.gui.HeldOutResults.Column;
import unbbayes.learning.mebn.gui.HeldOutResults.Dates;
import unbbayes.learning.mebn.gui.HeldOutResults.Gain;
import unbbayes.learning.mebn.gui.HeldOutResults.Label;
import unbbayes.learning.mebn.gui.HeldOutResults.NewValues;
import unbbayes.learning.mebn.gui.HeldOutResults.Period;
import unbbayes.learning.mebn.gui.HeldOutResults.Pick;
import unbbayes.learning.mebn.gui.HeldOutResults.ProposedLink;

/**
 * Says what the held-out report says, in the user's language (#3021). {@link QualityPage} and {@link QualityExport} both show these sentences, so they
 * can't differ. It decides which sentence fits, as the program does for its own {@code report.md}, and works out no number.
 * <p>
 * Text can have parts in bold, between {@link #BOLD} and {@link #PLAIN}: {@link #html}, {@link #markdown} and {@link #plain} turn it into what is shown.
 */
final class QualityWords {

	/** Marks in a text. Control characters, so that no name in the user's tables can be taken for one. */
	static final char BOLD = '\u0002', PLAIN = '\u0003';

	/** How many untested columns, or links that wait, are named before <i>and 9 more</i>. */
	static final int NAMED = 6;

	/**
	 * How far from the one-row method is still about the same, for the whole range of every column. It is this window's own: report.md
	 * compares nothing with a limit.
	 */
	private static final double SAME = 0.01;
	/** A half is said to keep few rows below this part of them, as in report.md. */
	static final double SAID_KEPT = 0.4;
	/** How many arcs that were found less often are named. */
	private static final int LEAST = 3;

	/** A title, or null, and what is under it. */
	static final class Card {
		final String title;
		final List<String> text;

		Card(String title, List<String> text) {
			this.title = title;
			this.text = Collections.unmodifiableList(text);
		}
	}

	final HeldOutResults results;
	private final ResourceBundle words;
	private final Locale locale;
	/** The columns whose names are in more than one table: these are shown with the table. */
	private final Set<String> ambiguous = new HashSet<String>();
	private final List<Column> about;
	private final List<Column> better;
	/** The largest numbers of rows and of days or groups that a column was tested on. */
	private final long mostRows;
	private final Column mostGroups;

	QualityWords(ResourceBundle words, Locale locale, HeldOutResults results) {
		this.words = words;
		this.locale = locale;
		this.results = results;
		Set<String> seen = new HashSet<String>();
		for (Column c : results.columns) {
			if (!seen.add(alone(c.name))) {
				ambiguous.add(alone(c.name));
			}
		}
		Set<String> notLearned = new LinkedHashSet<String>(); // two links can leave out the same column
		for (ProposedLink k : results.linksProposed) {
			notLearned.addAll(k.notLearned);
		}
		for (String c : notLearned) {
			if (!seen.add(alone(c))) {
				ambiguous.add(alone(c));
			}
		}
		about = results.headlineColumns();
		better = with(about, Label.BETTER);
		long rows = 0;
		Column groups = null;
		for (Column c : about) {
			rows = Math.max(rows, c.rows);
			groups = groups == null || c.groups > groups.groups ? c : groups;
		}
		mostRows = rows;
		mostGroups = groups;
	}

	// ---- the page, from the top

	/** @return whether there were enough rows for a test */
	boolean isTested() {
		return !about.isEmpty() && mostRows >= HeldOutResults.LEAST_ROWS;
	}

	/** @return whether there were enough days or groups for a firm answer */
	private boolean isFirm() {
		return isTested() && mostGroups.groups >= HeldOutResults.FIRM;
	}

	/** @return whether the test was firm and no column is better: a result, and the page then says what to check next */
	boolean isNothingBetter() {
		return isFirm() && better.isEmpty();
	}

	String headline() {
		return isLater() || !hasUnusedDates() || mostRows == 0 ? answer() : say("headline.notLater");
	}

	private boolean isLater() {
		return results.isLater();
	}

	/** There are dates, and none of them could be used, or the user didn't want it. */
	private boolean hasUnusedDates() {
		return results.dates != null && ("not-used".equals(results.dates.split) || "no-column".equals(results.dates.split));
	}

	private String answer() {
		String later = isLater() ? unit("onLater") : null, within = isLater() ? lower(later) : null;
		if (about.isEmpty()) {
			return say("headline.noColumns");
		}
		if (mostRows == 0) {
			return isLater() ? say("headline.noValue", within) : say("headline.linked");
		}
		if (!isTested()) {
			return say(isLater() ? "headline.fewRowsLater" : "headline.fewRows", count("rows", mostRows), number(HeldOutResults.LEAST_ROWS), within);
		}
		if (!isFirm()) {
			return isLater() ? say("headline.fewLater", within) : say("headline.few");
		}
		if (better.isEmpty()) {
			return isLater() ? say("headline.noneLater", later) : say("headline.none");
		}
		if (about.size() == 1) {
			return isLater() ? say("headline.betterLaterOne", later) : say("headline.betterOne");
		}
		return say(isLater() ? "headline.betterLater" : "headline.better", number(better.size()), number(about.size()), later);
	}

	/** @return the line under the headline */
	String line() {
		if (isLater()) {
			Dates d = results.dates;
			boolean once = results.testUses != null && results.testUses == 1 && !results.arcRemoved;
			return say(once ? "lineOnce" : "lineLater", count("first." + d.unit, d.learn.size()), count("last." + d.unit, d.test.size()));
		}
		return hasUnusedDates() && mostRows > 0 ? say("onHidden", lower(answer())) + " " + say("gainIs") : say("line");
	}

	/** @return the two parts of the strip of periods, Learn and Test; empty when later rows weren't tested */
	List<Card> strip() {
		if (!isLater()) {
			return Collections.emptyList();
		}
		Dates d = results.dates;
		long rows = 0, days = 0;
		for (Period p : d.test) {
			rows += p.rows;
			days += p.days;
		}
		String test = results.testUses == null || results.testUses == 0 ? say("test") : results.testUses > 1 ? say("testUses", number(results.testUses)) : say("testOnce");
		return Arrays.asList(new Card(say("learn"), part(d.learn, d.learnedRows, d.learnedDays)), new Card(test, part(d.test, rows, days)));
	}

	private List<String> part(List<Period> periods, long rows, long days) {
		return Collections.singletonList(say("strip", named(periods), count("rows", rows), HeldOutResults.tableOf(results.dates.column), count("days", days)));
	}

	/** @return whether the score is no longer from the first use of the test rows */
	boolean isUsedAgain() {
		return mostRows > 0 && (results.testUses != null && results.testUses > 1 || results.arcRemoved);
	}

	/** @return the words over the table's columns; the chart has none in an export */
	String head(String column) {
		return "prediction".equals(column) && isLater() ? unit("later") : say(column);
	}

	String gainHead() {
		return say("gainRange", decimal(results.level, 1, true));
	}

	String label(Column c) {
		return say("label." + c.label.name().toLowerCase(Locale.ROOT));
	}

	String gain(Column c) {
		if (c.label == Label.NO_BETTER) {
			return say("none");
		}
		if (!c.isTested() || c.given == null) {
			return "–";
		}
		Gain g = c.given;
		return g.low == null || g.high == null ? two(g.mean) : say("range", two(g.mean), two(g.low), two(g.high));
	}

	/** @return the rows a column was tested on, with the days or groups */
	String testedOn(Column c) {
		if (c.rows == 0) {
			return say("noRows");
		}
		String rows = count("rows", c.rows);
		if (c.byDay || c.groupOf.isEmpty()) {
			return say("rowsDays", rows, count(c.byDay ? "days" : "groups", c.groups));
		}
		if (c.rows == c.groups && c.groupOf.equals(Collections.singletonList(c.table()))) { // each row is a group: "60 rows of Region"
			return say("rowsOf", rows, c.table());
		}
		return say("rowsGroups", rows, count("groups", c.groups), names(c.groupOf));
	}

	/** @return the gain on random days, which has no range: the later rows are the ones to look at */
	String random(Column c) {
		Column r = results.randomDays.get(c.name);
		return r == null || r.rows == 0 || r.given == null ? "–" : r.label == Label.NO_BETTER ? say("none") : two(r.given.mean);
	}

	/** @return a row of the table for a screen reader: <i>GISReport, better, gain 0.62, from 0.49 to 0.75</i> */
	String spoken(Column c) {
		String name = name(c.name), label = lower(label(c));
		return c.label == Label.NO_BETTER || c.given == null ? say("spokenNone", name, label)
				: c.given.low == null ? say("spokenNoRange", name, label, two(c.given.mean))
						: say("spoken", name, label, two(c.given.mean), two(c.given.low), two(c.given.high));
	}

	/**
	 * @param all whether it names every link and column, or six and how many more there are
	 * @return the links that wait for the user's decision, or null. It comes first: without their columns, a model can look complete
	 */
	Card waiting(boolean all) {
		List<ProposedLink> links = results.linksProposed;
		if (links.isEmpty()) {
			return null;
		}
		Set<String> columns = new LinkedHashSet<String>();
		List<String> between = new ArrayList<String>();
		for (ProposedLink k : links) {
			for (String c : k.notLearned) {
				columns.add(name(c));
			}
			between.add(say("proposed.link", k.link, k.references));
		}
		String wait = say(one("proposed.links", links.size()), number(links.size()));
		String first = columns.isEmpty() ? say("proposed.none", wait) : say(one("proposed.columns", columns.size()), wait,
				columns.size() == 1 ? columns.iterator().next() : number(columns.size()), some(columns, all));
		String why = links.size() == 1 ? say("proposed.why.one", links.get(0).link, links.get(0).references)
				: say("proposed.why", all || between.size() <= NAMED ? String.join(", ", between) : some(between, false));
		return new Card(null, Collections.singletonList(join(first, why)));
	}


	/** @return what else the user should know before the cards, or null; see {@link #isWarning} */
	Card message() {
		List<String> text = new ArrayList<String>();
		List<Column> worse = with(about, Label.WORSE);
		if (isNothingBetter()) {
			boolean arcs = !results.arcs.isEmpty() || with(about, Label.NO_BETTER).size() < about.size();
			text.add(say("isResult") + " " + say(arcs ? "arcsNoHelp" : "noArcs"));
		} else if (isTested() && !isFirm()) {
			text.add(say(isLater() ? "fewDays" : "fewGroups", names(mostGroups.groupOf), number(mostGroups.groups), number(HeldOutResults.FIRM)) + " "
					+ (mostGroups.groups < HeldOutResults.FEW ? say("noRanges", number(HeldOutResults.FEW)) : say("ranges")));
		}
		if (!worse.isEmpty()) {
			text.add(join(say(one("worse", worse.size()), isLater() ? unit("these") : say("these.rows"), columnNames(worse)), lookedUseful(worse)));
		}
		if (!better.isEmpty()) {
			List<Column> alone = with(about, Label.NO_BETTER), unsure = with(about, Label.NOT_CLEAR), both = new ArrayList<Column>(alone);
			both.addAll(unsure);
			if (!both.isEmpty()) {
				text.add(join(say("dontRely", columnNames(both)), alone.isEmpty() ? "" : say("foundNothing", columnNames(alone)),
						unsure.isEmpty() ? "" : say(one("notShown", unsure.size()), columnNames(unsure))));
			}
		}
		return text.isEmpty() ? null : new Card(null, text);
	}

	private String lookedUseful(List<Column> worse) {
		List<Column> useful = new ArrayList<Column>();
		for (Column c : worse) {
			Column r = results.randomDays.get(c.name);
			if (r != null && r.label == Label.BETTER) {
				useful.add(c);
			}
		}
		if (!isLater() || useful.isEmpty()) {
			return "";
		}
		List<Period> learned = results.dates.learn;
		return say(worse.size() == 1 ? "lookedUseful.it" : one("lookedUseful", useful.size()), columnNames(useful), random(useful.get(0)), named(learned.subList(learned.size() - 1, learned.size())));
	}

	/** @return whether {@link #message} is in the warning colours; that nothing is better is a normal result */
	boolean isWarning() {
		return !isNothingBetter();
	}

	/** @return the cards under the table but for {@link #pickCard}, in rows of up to three; {@code all} names every untested column, else the page says how many more there are */
	List<List<Card>> cards(boolean all) {
		List<List<Card>> rows = new ArrayList<List<Card>>();
		if (isLater() && !results.randomDays.isEmpty() && isTested()) {
			List<Card> dates = new ArrayList<Card>();
			dates.add(card("why.title", say("why." + results.dates.unit)));
			if (!with(about, Label.WORSE).isEmpty()) {
				dates.add(card("happen.title", say("happen")));
			}
			rows.add(dates);
		}
		Card untested = untested(all);
		if (untested != null && isTested()) {
			if (rows.isEmpty()) {
				rows.add(new ArrayList<Card>());
			}
			rows.get(0).add(untested);
		}
		if (isNothingBetter()) {
			rows.add(Arrays.asList(card("order.title", say("order")), card("links.title", say("links")), card("add.title", say("add"))));
		} else if (isTested()) {
			rows.add(Arrays.asList(rule(), again()));
		}
		return rows;
	}

	private Card card(String title, String... text) {
		return new Card(say(title), Arrays.asList(text));
	}

	/** @return how many untested columns {@link #cards} doesn't name when it isn't asked for all */
	int notNamed() {
		return Math.max(0, results.untested().size() - NAMED);
	}

	/** @return the columns that weren't tested and why, or null */
	private Card untested(boolean all) {
		List<Column> columns = results.untested();
		if (columns.isEmpty()) {
			return null;
		}
		List<String> names = new ArrayList<String>(), text = new ArrayList<String>();
		for (Column c : columns) {
			names.add(name(c.name));
		}
		text.add(say("untested.names", all || notNamed() == 0 ? names(names) : String.join(", ", names.subList(0, NAMED))));
		if (!isLater()) {
			text.add(say("untested.linked"));
			return card("untested.title", text.toArray(new String[0]));
		}
		Dates d = results.dates;
		Set<String> tables = new LinkedHashSet<String>();
		List<Column> noValue = new ArrayList<Column>();
		for (Column c : columns) {
			if (d.columnsWithout.contains(c.name)) {
				tables.add(c.table());
			} else {
				noValue.add(c);
			}
		}
		if (!tables.isEmpty()) {
			text.add(say(one("untested.noDate", tables.size()), names(tables)));
		}
		if (!noValue.isEmpty()) {
			text.add(say("untested.noValue", columnNames(noValue)));
		}
		for (String other : d.others) {
			if (tables.contains(HeldOutResults.tableOf(other))) {
				text.add(say("otherDate", HeldOutResults.tableOf(other), other));
			}
		}
		return new Card(unit("untested.title"), text);
	}

	private Card rule() {
		List<Column> above = new ArrayList<Column>(), below = new ArrayList<Column>();
		int compared = 0, unclear = 0;
		for (Column c : results.tested()) {
			Gain g = c.overOneRow;
			if (g == null || c.fromParents == Label.NO_BETTER || c.fromParents == Label.UNTESTED) {
				continue;
			}
			compared++;
			if (c.groups < HeldOutResults.FIRM || g.low == null) {
				unclear++;
			} else if (g.low < -SAME || g.high > SAME) { // the range decides: a small mean says little when it is wide
				if (g.low > 0) {
					above.add(c);
				} else if (g.high < 0) {
					below.add(c);
				} else {
					unclear++;
				}
			}
		}
		if (compared == 0) {
			return card("rule.title", say("rule.nothing"));
		}
		if (above.isEmpty() && below.isEmpty()) {
			return card("rule.title", unclear > 0 ? say("rule.unclear") : say("rule.same", decimal(SAME, 2, false)));
		}
		return card("rule.title", join(above.isEmpty() ? "" : say("rule.better", columnNames(above)), below.isEmpty() ? "" : say("rule.worse", columnNames(below)),
				say("rule.than"), above.size() + below.size() < compared ? say("rule.others") : ""));
	}

	private Card again() {
		if (results.arcs.isEmpty()) {
			return card("again.title", say("again.noArcs"));
		}
		List<Arc> counted = new ArrayList<Arc>(), less = new ArrayList<Arc>();
		Set<String> of = new LinkedHashSet<String>();
		for (Arc a : results.arcs) {
			if (a.found != null) {
				counted.add(a);
				of.add(halvesOf(a));
				if (a.found < results.halves) {
					less.add(a);
				}
			}
		}
		List<String> text = new ArrayList<String>();
		if (!counted.isEmpty()) {
			int always = counted.size() - less.size();
			String whose = of.size() == 1 ? of.iterator().next() : say("ofRows"), halves = number(results.halves), n = number(counted.size());
			if (counted.size() == 1) {
				text.add(say("again.only", number(counted.get(0).found), halves, whose));
			} else {
				String found = less.isEmpty() ? say("again.all", n, halves, whose)
						: say(always == 0 ? "again.no" : one("again.some", always), number(always), halves, whose, n);
				text.add(join(found, least(less)));
			}
		}
		int uncounted = results.arcs.size() - counted.size();
		if (uncounted > 0) {
			text.add(count("again.noCount", uncounted));
		}
		if (results.ofReversed > 0) {
			text.add(say(one("reversed", (int) results.joinedReversed), number(results.joinedReversed), number(results.ofReversed)));
		}
		return card("again.title", text.toArray(new String[0]));
	}

	private String halvesOf(Arc a) {
		return a.ofDays ? say("ofDays") : say("ofTable", names(a.of));
	}

	/** The arcs that were found least often. */
	private String least(List<Arc> less) {
		if (less.isEmpty()) {
			return "";
		}
		List<Arc> sorted = new ArrayList<Arc>(less);
		Collections.sort(sorted, new Comparator<Arc>() {
			public int compare(Arc a, Arc b) {
				return a.found.compareTo(b.found);
			}
		});
		if (sorted.size() == 1) {
			return say("again.one", arc(sorted.get(0)), foundIn(sorted.get(0)));
		}
		List<String> named = new ArrayList<String>();
		for (Arc a : sorted.subList(0, Math.min(LEAST, sorted.size()))) {
			named.add(say("again.count", arc(a), foundIn(a)));
		}
		return say("again.least", names(named));
	}

	private String arc(Arc a) {
		return say("arc", name(a.parent), name(a.child));
	}

	/** The count, and the part of the rows that a half keeps when it is small: counts with different parts can't be compared. */
	private String foundIn(Arc a) {
		return a.kept < SAID_KEPT ? say("again.kept", number(a.found), decimal(a.kept * 100, 0, false)) : number(a.found);
	}

	// ---- would it help you pick?

	/** @return the columns with something to pick by, in the order of the table */
	List<Column> pickColumns() {
		List<Column> all = new ArrayList<Column>();
		if (!isTested()) {
			return all;
		}
		for (Column c : results.tested()) {
			if (!c.picks.isEmpty()) {
				all.add(c);
			}
		}
		return all;
	}

	/** @return what the column's values are called: a group of numbers in words */
	List<String> values(Column c) {
		List<String> names = new ArrayList<String>();
		List<Double> limits = new ArrayList<Double>();
		boolean years = false, groups = false;
		for (Pick p : c.picks) {
			names.add(p.value);
			if (p.group) {
				groups = true;
				years |= p.years;
				if (p.upTo != null || limits.size() + 1 < c.picks.size()) {
					limits.add(p.upTo);
				}
			}
		}
		if (!groups) {
			return names;
		}
		if (limits.isEmpty()) {
			return Collections.singletonList(say("anyNumber"));
		}
		List<String> edges = edges(limits, years);
		List<String> said = new ArrayList<String>();
		for (int i = 0; i < c.picks.size(); i++) {
			said.add(!c.picks.get(i).group ? names.get(i) : i == 0 ? say("upTo", edges.get(0)) : i == edges.size() ? say("over", edges.get(i - 1))
					: say("between", edges.get(i - 1), edges.get(i)));
		}
		return said;
	}

	/** The limits with six digits, or as many as it takes to tell two of them apart (owndata.py's {@code group_names}). */
	private List<String> edges(List<Double> limits, boolean years) {
		List<String> edges = new ArrayList<String>();
		for (int digits = 6; digits < 18; digits++) {
			edges.clear();
			for (Double x : limits) {
				edges.add(x == null ? say("infinity") : limit(x, years, digits));
			}
			if (new HashSet<String>(edges).size() == edges.size()) {
				break;
			}
		}
		return edges;
	}

	private String limit(double x, boolean year, int digits) {
		BigDecimal exact = new BigDecimal(x);
		boolean whole = x == Math.rint(x);
		if (x != 0 && (Math.abs(x) < 1e-6 || Math.abs(x) >= 1e15)) {
			return exact.round(new MathContext(digits, RoundingMode.HALF_EVEN)).stripTrailingZeros().toString().replace('.', separator());
		}
		int room = Math.max(digits, exact.precision() - exact.scale());
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setGroupingUsed(!year);
		f.setMaximumFractionDigits(30);
		return f.format(whole ? exact : exact.round(new MathContext(room, RoundingMode.HALF_EVEN)));
	}

	private char separator() {
		return new java.text.DecimalFormatSymbols(locale).getDecimalSeparator();
	}

	/** @return the answer for one value of a column */
	String pick(Column c, int value) {
		Pick p = c.picks.get(value);
		String about = about(p);
		String said = p.found == null ? say("pick.none", null, null, null, number(p.rows), about)
				: say(p.rows != 1 ? "pick" : p.found > 0 ? "pick.one" : "pick.one.not", count("rows", p.rows), number(p.found), values(c).get(value), number(p.rows), about);
		return c.groups < HeldOutResults.FIRM && p.found != null ? say("pick.few") + " " + said : said;
	}

	private String about(Pick p) {
		return decimal(p.atRandom, p.atRandom >= 10 ? 0 : 1, true);
	}

	/** @return a line of the export's table: the rows ranked highest, how many have the value, and how many at random */
	List<String> pickCells(Column c, int value) {
		Pick p = c.picks.get(value);
		return Arrays.asList(name(c.name), values(c).get(value), number(p.rows), p.found == null ? say("pick.notThere") : number(p.found), say("pick.about", about(p)));
	}

	/** @return whether a value of the column is a group of numbers */
	static boolean hasGroups(Column c) {
		for (Pick p : c.picks) {
			if (p.group) {
				return true;
			}
		}
		return false;
	}

	// ---- below the cards

	/** @return the status line: how the hidden rows were chosen, or that the score isn't independent any more */
	String status() {
		if (mostRows == 0) {
			return " ";
		}
		return results.testUses != null && results.testUses > 1 ? say("usedAgain", number(results.testUses)) : results.arcRemoved ? say("removedStatus")
				: results.testUses == null ? say("notCounted") : isLater() ? unit("usedOnce") : hidden();
	}

	/** How the hidden rows were chosen, without a test on later ones. */
	private String hidden() {
		Dates d = results.dates;
		return d == null ? say("noDates") : "not-used".equals(d.split) ? say("notUsed", String.join(", ", d.others))
				: "no-column".equals(d.split) ? say("noColumn", d.column) : d.unit == null ? say("noDateRead", d.column) : say("onePeriod." + d.unit);
	}

	/** @return what else there is to know about the test, in small text */
	List<String> notes() {
		List<String> notes = new ArrayList<String>();
		if (mostRows > 0) {
			if (results.testUses == null) {
				notes.add(say("notCountedNote"));
			} else if (results.testUses > 1) {
				notes.add(say("usesNote", number(results.testUses)));
			}
			if (results.arcRemoved) {
				notes.add(say("removedNote"));
			}
			notes.add(isLater() ? say("gainIs") : hidden());
			if (isLater()) {
				datesNotes(notes);
			}
			passedOver(notes);
			for (Column c : about) {
				if (c.otherPaths && c.rows > 0) {
					notes.add(say("otherPaths"));
					break;
				}
			}
		}
		if (results.rowsLeftOut > 0) {
			notes.add(results.rowsLeftOut == 1 ? say("leftOut.one") : say("leftOut", count("rows", results.rowsLeftOut)));
		}
		if (!results.linksNotUsed.isEmpty()) {
			notes.add(say("linksUnused", String.join(", ", results.linksNotUsed)));
		}
		if (mostRows > 0) {
			notes.add(isLater() ? unit("learnedAgain") : say("learnedAgain"));
			if (isLater()) {
				notes.add(unit("sameRows"));
			}
		}
		return notes;
	}

	private void datesNotes(List<String> notes) {
		Dates d = results.dates;
		if (!d.newValues.isEmpty()) {
			List<String> said = new ArrayList<String>();
			for (NewValues n : d.newValues) {
				List<String> values = new ArrayList<String>(n.examples);
				String named = n.values > values.size() ? say("andMore", String.join(", ", values), number(n.values - values.size())) : names(values);
				said.add(say("newValue", named, name(n.column), count("rows", n.rows)));
			}
			notes.add(say("newValues." + d.unit, String.join("; ", said)));
		}
		if (!d.notRead.isEmpty()) {
			notes.add(say("notRead", rowsOf(d.notRead)));
		}
		if (!d.linksLater.isEmpty()) {
			notes.add(say("linksLater", rowsOf(d.linksLater)));
		}
	}

	private String rowsOf(Map<String, Long> tables) {
		List<String> said = new ArrayList<String>();
		for (Map.Entry<String, Long> t : tables.entrySet()) {
			said.add(say("rowsOf", count("rows", t.getValue()), t.getKey()));
		}
		return names(said);
	}

	/** Tables with too few rows to test on others: what the test says nothing about. Of several columns, the largest numbers. */
	private void passedOver(List<String> notes) {
		Map<String, Long[]> tables = new LinkedHashMap<String, Long[]>();
		Map<String, Set<String>> within = new LinkedHashMap<String, Set<String>>();
		for (Column c : about) {
			for (Map.Entry<String, Long[]> t : c.rows == 0 ? Collections.<String, Long[]>emptyMap().entrySet() : c.passedOver.entrySet()) {
				Long[] now = t.getValue(), before = tables.containsKey(t.getKey()) ? tables.get(t.getKey()) : now;
				tables.put(t.getKey(), new Long[] { Math.max(now[0], before[0]), now[1] == null || before[1] == null ? null : Long.valueOf(Math.max(now[1], before[1])) });
				if (!within.containsKey(t.getKey())) {
					within.put(t.getKey(), new LinkedHashSet<String>());
				}
				within.get(t.getKey()).addAll(c.groupOf);
			}
		}
		for (Map.Entry<String, Long[]> t : tables.entrySet()) {
			Long groups = t.getValue()[1];
			notes.add(say(groups == null ? "passedFew" : groups == 1 ? "passedOne" : "passedGroups", count("rows", t.getValue()[0]), t.getKey(),
					names(within.get(t.getKey())), groups == null ? "" : number(groups)));
		}
	}

	// ---- names and numbers

	/** @return the column's name as the page shows it: with its table only when another table has a column of that name */
	String name(String column) {
		return ambiguous.contains(alone(column)) ? column : alone(column);
	}

	private static String alone(String column) {
		return column.substring(column.indexOf('.') + 1);
	}

	private String columnNames(List<Column> columns) {
		List<String> names = new ArrayList<String>();
		for (Column c : columns) {
			names.add(name(c.name));
		}
		return names(names);
	}

	/** @return for example <i>A, B and C</i> */
	private String names(Collection<String> names) {
		List<String> all = new ArrayList<String>(names);
		int last = all.size() - 1;
		return last < 1 ? String.join("", all) : say("and", String.join(", ", all.subList(0, last)), all.get(last));
	}

	/** @return the names, or the first {@link #NAMED} and how many more there are */
	private String some(Collection<String> names, boolean all) {
		List<String> first = new ArrayList<String>(names);
		return all || first.size() <= NAMED ? names(first) : say("andMore", String.join(", ", first.subList(0, NAMED)), number(first.size() - NAMED));
	}

	/** @return for example <i>January to April 2024</i> */
	private String named(List<Period> periods) {
		String first = periods.get(0).name, last = periods.get(periods.size() - 1).name, unit = results.dates.unit;
		boolean sameYear = first.substring(0, 4).equals(last.substring(0, 4));
		String said = periods.size() == 1 ? period(first, true)
				: say(periods.size() == 2 ? "period.and" : "period.to", period(first, !sameYear), period(last, true));
		return "week".equals(unit) ? say(periods.size() == 1 ? "period.week" : "period.weeks", said) : said;
	}

	/** A month is {@code 2024-01}; a week is the date of its Monday, and a day its own. */
	private String period(String name, boolean withYear) {
		String[] parts = name.split("-");
		int year = Integer.parseInt(parts[0]), month = Integer.parseInt(parts[1]) - 1;
		if (parts.length > 2) {
			return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(new GregorianCalendar(year, month, Integer.parseInt(parts[2])).getTime());
		}
		String said = DateFormatSymbols.getInstance(locale).getMonths()[month + Calendar.JANUARY];
		return !withYear ? said : "pt".equals(locale.getLanguage()) ? said + " de " + parts[0] : said + " " + parts[0];
	}

	private static List<Column> with(List<Column> columns, Label label) {
		List<Column> all = new ArrayList<Column>();
		for (Column c : columns) {
			if (c.label == label) {
				all.add(c);
			}
		}
		return all;
	}

	private String unit(String key) {
		return say(key + "." + results.dates.unit);
	}

	private String count(String key, long n) {
		return n == 1 ? say(key + ".one") : say(key, number(n));
	}

	private static String one(String key, int n) {
		return n == 1 ? key + ".one" : key;
	}

	private String number(long n) {
		return NumberFormat.getIntegerInstance(locale).format(n);
	}

	private String two(double x) {
		return decimal(x, 2, false);
	}

	/** Rounded as Python rounds, from the exact value, so that the page has the numbers of report.md. No minus before a zero; else a real minus sign. */
	private String decimal(double x, int digits, boolean strip) {
		BigDecimal rounded = new BigDecimal(x).setScale(digits, RoundingMode.HALF_EVEN);
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setMinimumFractionDigits(strip ? 0 : digits);
		f.setMaximumFractionDigits(digits);
		return (rounded.signum() < 0 ? "−" : "") + f.format(rounded.abs());
	}

	/** Names start as they are; only the sentences of this class are put inside another. */
	private static String lower(String sentence) {
		return sentence.substring(0, 1).toLowerCase(Locale.ROOT) + sentence.substring(1);
	}

	private static String join(String... sentences) {
		StringBuilder all = new StringBuilder();
		for (String s : sentences) {
			all.append(all.length() == 0 || s.isEmpty() ? "" : " ").append(s);
		}
		return all.toString();
	}

	String say(String key, Object... values) {
		return say(words, locale, key, values);
	}

	static String say(ResourceBundle words, Locale locale, String key, Object... values) {
		String pattern = words.getString("quality." + key).replace("<b>", String.valueOf(BOLD)).replace("</b>", String.valueOf(PLAIN));
		return new MessageFormat(pattern, locale).format(values);
	}

	// ---- the text with its bold parts

	static String html(String text) {
		return MarkdownHtml.escape(text).replace(String.valueOf(BOLD), "<b>").replace(String.valueOf(PLAIN), "</b>");
	}

	static String plain(String text) {
		return text.replace(String.valueOf(BOLD), "").replace(String.valueOf(PLAIN), "");
	}

	/** Every sign that Markdown could take for its own gets a backslash. */
	static String markdown(String text) {
		return text.replaceAll("([\\\\`*_\\[\\]<>|#~&])", "\\\\$1").replaceAll("[\\r\\n]+", " ").replace(String.valueOf(BOLD), "**").replace(String.valueOf(PLAIN), "**");
	}
}
