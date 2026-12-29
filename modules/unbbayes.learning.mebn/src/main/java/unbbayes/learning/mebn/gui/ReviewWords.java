package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.learning.mebn.gui.HeldOutResults.Gain;
import unbbayes.learning.mebn.gui.ReviewModel.Joined;
import unbbayes.learning.mebn.gui.ReviewModel.Row;
import unbbayes.learning.mebn.gui.ReviewModel.States;
import unbbayes.learning.mebn.gui.ReviewModel.Table;
import unbbayes.learning.mebn.gui.ReviewModel.Way;

/** What the <i>Review</i> page says (#3022), in the user's language. */
final class ReviewWords extends PageWords {

	/** Of which part of the rows a random half has to keep less for the page to say so, as on the <i>Quality</i> page. */
	private static final double SAID_KEPT = QualityWords.SAID_KEPT;

	final ReviewModel model;

	ReviewWords(ResourceBundle words, Locale locale, ReviewModel model) {
		super(words, locale, "review.");
		this.model = model;
		tellApart(model.columns);
	}

	// ---- the page

	/** @return the line at the bottom of the window */
	String status() {
		List<Joined> arcs = model.arcs;
		String learned = arcs.isEmpty() ? say("status.none") : count("status", arcs.size());
		boolean tested = false, helps = false, few = true;
		for (Joined a : arcs) {
			tested |= a.isTested();
			helps |= a.helps();
			HeldOutResults.Column c = model.tested(a.child);
			few &= c == null || c.groups < HeldOutResults.FIRM;
		}
		return !tested || helps ? learned : join(learned, say(few ? "status.few" : "status.unclear"));
	}

	/** @return what a number was learned from, <i>learned from 32 to 99.7</i>, or null for a column that isn't a number in the model */
	String learnedFrom(String column) {
		States s = model.states(column);
		return s.smallest == null ? null : say("learnedFrom", exact(s.smallest, s.years, locale), exact(s.largest, s.years, locale));
	}

	/** @return {@link #learnedFrom} of each column that has it: the second line of its card */
	Map<String, String> cardLines() {
		Map<String, String> lines = new HashMap<String, String>();
		for (String c : model.columns) {
			if (learnedFrom(c) != null) {
				lines.put(c, learnedFrom(c));
			}
		}
		return lines;
	}

	/** @return which MEBN plug-in opens the model, or null when any that this window works with does. Somebody who only gets the file can't know (#3684) */
	String opensWith() {
		for (String c : model.columns) {
			if (model.states(c).groupNode != null) {
				return say("opensWith.numbers", model.states(c).groupNode);
			}
		}
		for (Joined a : model.arcs) {
			if (a.mostCommon()) {
				return say("opensWith");
			}
		}
		return null;
	}

	List<String> legend() {
		List<String> lines = new ArrayList<String>();
		boolean untested = false;
		for (Joined a : model.arcs) {
			untested |= !a.isTested();
		}
		lines.add(say(untested ? "legend.untested" : "legend"));
		for (Joined a : model.arcs) {
			if (a.atLeastOne()) {
				lines.add(say("legend.many"));
				break;
			}
		}
		for (Joined a : model.arcs) {
			if (a.mostCommon()) {
				lines.add(say("legend.most"));
				break;
			}
		}
		return lines;
	}

	/** @return what is on an arc: its support, whether it helps, and that it looks at many rows */
	String sign(Joined a) {
		return support(a.support()) + (a.helps() ? " ✓" : " ?") + (a.atLeastOne() ? "  ≥1" : "") + (a.mostCommon() ? "  " + say("sign.most") : "");
	}

	private String support(Double support) {
		return support == null ? "–" : decimal(support, 2, false);
	}

	// ---- the list

	/** @return the arcs in the order of the list: the weakest first */
	List<Integer> weakestFirst() {
		List<Integer> order = new ArrayList<Integer>();
		for (int i = 0; i < model.arcs.size(); i++) {
			order.add(i);
		}
		Collections.sort(order, new java.util.Comparator<Integer>() {
			public int compare(Integer a, Integer b) {
				Joined x = model.arcs.get(a), y = model.arcs.get(b);
				if (x.helps() != y.helps()) {
					return x.helps() ? 1 : -1;
				}
				int bySupport = Double.compare(x.support() == null ? 0 : x.support(), y.support() == null ? 0 : y.support());
				return bySupport != 0 ? bySupport : Double.compare(gain(x), gain(y));
			}

			private double gain(Joined a) {
				double least = Double.MAX_VALUE;
				for (Way w : a.ways) {
					least = Math.min(least, w.facts.ownGain == null ? Double.NEGATIVE_INFINITY : w.facts.ownGain.mean);
				}
				return least;
			}
		});
		return order;
	}

	/** @return the cells of an arc in the list: the arc, its support, whether it helps, and in how many halves it was found */
	List<String> cells(Joined a) {
		List<String> found = new ArrayList<String>();
		for (Way w : a.ways) {
			found.add(w.facts.found == null ? "–" : say("list.of", number(w.facts.found), number(model.results.halves)));
		}
		return Arrays.asList(title(a), support(a.support()), say(mark(a)), String.join(", ", found));
	}

	/** @return an arc for a screen reader: <i>Temperature to Stopped, whether at least one Reading is over 71.6, support 1.00, helps on hidden rows</i> */
	String spoken(Joined a) {
		List<String> parts = new ArrayList<String>(Arrays.asList(say("spoken", name(a.parent), name(a.child))));
		for (Way w : a.ways) {
			if (w.atLeastOne || w.mostCommon) {
				String s = plain(looksAt(w));
				parts.add(s.substring(0, 1).toLowerCase(Locale.ROOT) + s.substring(1, s.length() - 1)); // inside a sentence
			}
		}
		for (String c : new LinkedHashSet<String>(Arrays.asList(a.parent, a.child))) {
			if (learnedFrom(c) != null) {
				parts.add(name(c) + " " + learnedFrom(c));
			}
		}
		parts.add(say("spoken.support", support(a.support())));
		parts.add(say(mark(a) + ".spoken"));
		return String.join(", ", parts);
	}

	private static String mark(Joined a) {
		return a.helps() ? "helps" : a.isTested() ? "unclear" : "untested";
	}

	// ---- one arc

	String title(Joined a) {
		return shared("arc", name(a.parent), name(a.child));
	}

	/**
	 * @return what a path to many rows asks, for example <i>Whether at least one Reading linked to this Machine has a Temperature over 71.6.</i>, or
	 *         <i>The most common Paint of the House rows linked to this Town.</i>
	 */
	String looksAt(Way w) {
		List<String> links = w.facts.links;
		String child = HeldOutResults.tableOf(w.facts.child), parent = HeldOutResults.tableOf(w.facts.parent);
		if (w.mostCommon) {
			String of = name(w.facts.parent);
			if (isOthers(links)) {
				return say("looks.most.other", of, parent, columnsOf(links.get(0)));
			}
			String through = links.size() < 2 ? null : tableAfter(child, links.get(0));
			return through == null ? say("looks.most", of, parent, child) : say("looks.most.through", of, parent, child, through);
		}
		String value = say(isGroup(w) ? "has.group" : "has", name(w.facts.parent), value(w.facts.parent, w.state));
		if (isOthers(links)) {
			return say("looks.other", parent, columnsOf(links.get(0)), value);
		}
		String through = links.size() < 2 ? null : tableAfter(child, links.get(0));
		return through == null ? say("looks", parent, child, value) : say("looks.through", parent, child, through, value);
	}

	/** Whether a path leads to the other rows of the same table that share a row. */
	private static boolean isOthers(List<String> links) {
		return links.size() == 2 && links.get(1).equals("~" + links.get(0));
	}

	private boolean isGroup(Way w) {
		return model.states(w.facts.parent).isGroup(w.state);
	}

	/** The table that a link leads to; a link followed forwards doesn't name it. */
	private static String tableAfter(String child, String link) {
		return link.startsWith("~") ? HeldOutResults.tableOf(link.substring(1)) : columnsOf(link);
	}

	/** The columns of a link: {@code Alarm.Machine+Day} is <i>Machine+Day</i>. */
	private static String columnsOf(String link) {
		return link.substring(link.indexOf('.') + 1);
	}

	/** @return a path in words: <i>by ReportedObject, then Location</i> */
	String path(List<String> links) {
		return path(words, locale, links);
	}

	static String path(ResourceBundle words, Locale locale, List<String> links) {
		if (links.isEmpty()) {
			return format(words, locale, "review.path.same");
		}
		List<String> steps = new ArrayList<String>();
		for (String link : links) {
			steps.add(link.startsWith("~") ? format(words, locale, "review.path.back", HeldOutResults.tableOf(link.substring(1)), columnsOf(link)) : columnsOf(link));
		}
		return format(words, locale, "review.path", String.join(format(words, locale, "review.path.then"), steps));
	}

	String supportTitle(Way w) {
		return w.facts.support == null ? say("support.unknown") : say("support", support(w.facts.support));
	}

	/** @return <i>On hidden rows: it helps</i>, or that it isn't clear or wasn't tested */
	String hiddenTitle(Way w) {
		return say(w.facts.tested ? w.facts.helps ? "hidden.helps" : "hidden.unclear" : "hidden.untested");
	}

	/** @return what is behind {@link #hiddenTitle}: the arc's own gain, its groups when they are few, and in how many random halves it was found */
	String hidden(Way w) {
		HeldOutResults.Arc a = w.facts;
		HeldOutResults.Column c = model.tested(a.child);
		List<String> said = new ArrayList<String>();
		if (!a.tested) {
			said.add(c == null || !c.isTested() ? say("untested.column", name(a.child)) : say("untested.arc"));
		} else {
			Gain g = a.ownGain;
			String gain = g.low == null || g.high == null ? say("gain.alone", two(g.mean)) : say("gain", two(g.mean), two(g.low), two(g.high));
			boolean few = c != null && c.groups < HeldOutResults.FIRM;
			said.add(few ? join(gain, c.byDay ? count("few.days", c.groups) : count("few.groups", c.groups)) : gain);
			if (!a.helps && a.support != null && a.support >= .9) {
				said.add(say("notEnough"));
			}
			if (a.within != null) {
				said.add(say("within", shared(one("rows", (int) a.withinRows), number(a.withinRows)), a.within));
			}
		}
		if (a.found == null) {
			said.add(say("found.none"));
		} else {
			String halves = a.ofDays ? shared("ofDays") : shared("ofTable", names(a.of));
			said.add(a.kept < SAID_KEPT ? say("found.kept", number(a.found), number(model.results.halves), halves, decimal(a.kept * 100, 0, false))
					: say("found", number(a.found), number(model.results.halves), halves));
		}
		return join(said.toArray(new String[0]));
	}

	/** @return that the arcs of a column say much the same thing, or help only together, or null */
	String together(Joined a) {
		boolean same = model.results.sameInformation.contains(a.child);
		if (!same && !model.results.onlyTogether.contains(a.child)) {
			return null;
		}
		LinkedHashSet<String> parents = new LinkedHashSet<String>();
		for (Way w : model.tableOf(a.child).parents) {
			parents.add(name(w.facts.parent));
		}
		return say(parents.size() == 1 ? same ? "together.same.one" : "together.only.one" : same ? "together.same" : "together.only", names(parents), name(a.child));
	}

	private String two(double x) {
		return decimal(x, 2, false);
	}

	// ---- its table

	/** @return what a column's value is called */
	String value(String column, int state) {
		States s = model.states(column);
		return s.isGroup(state) ? groupNames(s.limits, s.years).get(state) : s.names.get(state);
	}

	/** @return the child's values as short heads */
	List<String> heads(String column) {
		States s = model.states(column);
		List<String> heads = new ArrayList<String>(s.limits == null ? Collections.<String>emptyList() : shortGroups(s.limits, s.years));
		heads.addAll(s.names.subList(heads.size(), s.names.size()));
		return heads;
	}

	/** @return a parent as the table names it: with its path when the column has the same parent twice */
	String parent(Way w) {
		int same = 0;
		for (Way other : model.tableOf(w.facts.child).parents) {
			same += other.facts.parent.equals(w.facts.parent) ? 1 : 0;
		}
		String name = w.mostCommon ? say("parent.most", name(w.facts.parent)) : name(w.facts.parent);
		return same > 1 ? say("parent.path", name, path(w.facts.links)) : name;
	}

	/** @return the question that a parent's list answers: <i>When Type is</i> */
	String when(Way w) {
		return w.atLeastOne ? say(isGroup(w) ? "when.group" : "when.value", parent(w), value(w.facts.parent, w.state)) : say(w.mostCommon ? "when.most" : "when", parent(w));
	}

	/** @return a parent's values, for its list and the first cell of its lines */
	List<String> values(Way w) {
		if (w.atLeastOne) {
			return Arrays.asList(say("none.any"), say("some"));
		}
		List<String> values = new ArrayList<String>();
		for (int i = 0; i < model.states(w.facts.parent).names.size(); i++) {
			values.add(value(w.facts.parent, i));
		}
		if (w.mostCommon) {
			values.add(say("empty", HeldOutResults.tableOf(w.facts.parent)));
		}
		return values;
	}

	/** @return the values for the first cell of its lines, where <i>no House</i> has little room */
	List<String> shortValues(Way w) {
		List<String> values = new ArrayList<String>(values(w));
		if (w.mostCommon) {
			values.set(values.size() - 1, say("empty.short", HeldOutResults.tableOf(w.facts.parent)));
		}
		return values;
	}

	String tableTitle(Way w) {
		return w.atLeastOne ? say(isGroup(w) ? "table.group" : "table.value", name(w.facts.child), parent(w), value(w.facts.parent, w.state))
				: say(w.mostCommon ? "table.most" : "table", name(w.facts.child), parent(w));
	}

	/** @return <i>Temperature also depends on Type, so choose one:</i>, or null when it has no other parent */
	String others(Way w) {
		List<String> names = new ArrayList<String>();
		for (Way other : model.tableOf(w.facts.child).parents) {
			if (other != w) {
				names.add(parent(other));
			}
		}
		return names.isEmpty() ? null : say(one("others", names.size()), name(w.facts.child), names(names));
	}

	/** @return for a path to many rows, that a row with no linked row counts as <i>none</i>, or which of several most common values counts; null for a path to one row */
	String noneCounts(Way w) {
		return w.mostCommon ? say("most.equal") : w.atLeastOne ? say("none.counts", HeldOutResults.tableOf(w.facts.child), HeldOutResults.tableOf(w.facts.parent)) : null;
	}

	// ---- where the most common value wasn't tried

	/** @return <i>The most common value wasn't tried on every link. Show where</i>, or null when it was, or when the user turned it off */
	String notTried() {
		return model.results.tooLarge.isEmpty() ? null : say("notTried");
	}

	/** @return the links that {@link #notTried} speaks of with their numbers, one line for each column at their end. The columns that would read it stand together. */
	List<String> notTriedLinks() {
		Map<String, List<String>> children = new LinkedHashMap<String, List<String>>();
		Map<String, HeldOutResults.TooLarge> alike = new HashMap<String, HeldOutResults.TooLarge>();
		for (HeldOutResults.TooLarge x : model.results.tooLarge) {
			String of = x.table + " " + x.links + " " + x.parent;
			if (!children.containsKey(of)) {
				children.put(of, new ArrayList<String>());
				alike.put(of, x);
			}
			children.get(of).add(name(x.child));
		}
		List<String> lines = new ArrayList<String>();
		for (Map.Entry<String, List<String>> of : children.entrySet()) {
			HeldOutResults.TooLarge x = alike.get(of.getKey());
			Set<String> links = new LinkedHashSet<String>();
			for (String link : x.links) {
				links.add(link.startsWith("~") ? link.substring(1) : link);
			}
			lines.add(say(x.grouped ? "notTried.link.groups" : "notTried.link", name(x.parent), names(of.getValue()), names(links), x.table, number(x.mostRows), HeldOutResults.tableOf(x.parent), number(x.states),
					number(x.rowsThatFit)));
		}
		return lines;
	}

	/** @return how many lines of the whole table have few cases, or null */
	String few(Table table) {
		return table.low == 0 ? null : say(table.rows.size() == 1 ? "few.only" : one("few", table.low), number(table.low), number(table.rows.size()), number(model.minSupport));
	}

	String cases(Row r) {
		return r.low ? say("cases.low", number(r.cases)) : number(r.cases);
	}

	/** In whole percent. What isn't impossible or certain never looks as if it were. */
	String percent(double p) {
		return p > 0 && p < .005 ? "<" + whole(1) : p < 1 && p >= .995 ? ">" + whole(99) : whole(p * 100);
	}

	private String whole(double x) {
		return say("percent", decimal(x, 0, false));
	}
}
