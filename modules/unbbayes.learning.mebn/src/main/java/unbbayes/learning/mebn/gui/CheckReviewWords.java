package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.learning.mebn.gui.CheckReview.Drawn;
import unbbayes.learning.mebn.gui.CompareResults.Attribute;
import unbbayes.learning.mebn.gui.CompareResults.NotLearnable;
import unbbayes.learning.mebn.gui.CompareResults.Result;

/** Every sentence of the page <i>Review</i> of a check (#3024), from {@link CheckReview}. What it says about an arc is what <i>Compare</i> says. */
final class CheckReviewWords extends PageWords {

	/** What an attribute has under one heading: names, each with a sentence about it, which can be empty, and with the name inside a sentence if that is another. */
	static final class Part {
		final String title;
		final List<String[]> lines = new ArrayList<String[]>();

		private Part(String title) {
			this.title = title;
		}
	}

	final CheckReview model;
	final CompareWords compare;
	private final String source;

	CheckReviewWords(ResourceBundle words, Locale locale, CompareResults results, Map<String, String> tables, String source) {
		super(words, locale, "compare.review.");
		this.model = new CheckReview(results, tables, say("attributes"));
		this.compare = new CompareWords(words, locale, results, source);
		this.source = source;
	}

	String title() {
		int all = model.results.toRecover(), recovered = model.results.count(Result.RECOVERED);
		return all == 0 ? say("title.none") : say(one("title", all), recovered, all);
	}

	String line() {
		return model.results.differences() == 0 ? compare.say("line.none") : say("line");
	}

	String status() {
		return say("status", source);
	}

	/** @return the result's name with its sign; {@code null} is for an arc that can't be learned */
	String result(Result r) {
		return r == null ? "∅ " + say("notLearnable") : compare.result(r);
	}

	/** @return the results that the picture has, with how many arcs each; {@code null} is for those that can't be learned */
	Map<Result, String> legend() {
		Map<Result, String> all = new java.util.LinkedHashMap<Result, String>();
		for (Result r : Result.values()) {
			int n = model.results.count(r);
			if (n > 0) {
				all.put(r, say("legend", compare.say("result." + r.name().toLowerCase(Locale.ROOT)), n));
			}
		}
		int drawn = 0;
		for (Drawn a : model.arcs) {
			drawn += a.arc == null ? 1 : 0;
		}
		if (drawn > 0) {
			all.put(null, say("legend", say("notLearnable"), drawn));
		}
		return all;
	}

	/** @return what became of an attribute's arcs and of its condition */
	List<Part> parts(String key) {
		String name = CheckReview.name(key);
		Map<Result, List<Drawn>> arcs = model.arcsOf(key);
		List<Part> parts = new ArrayList<Part>();
		for (Result r : Result.values()) {
			Part part = new Part(result(r));
			if (arcs.containsKey(r)) {
				for (Drawn a : arcs.get(r)) {
					boolean turnedHere = r == Result.REVERSED && a.to.equals(key);
					part.lines.add(new String[] { CheckReview.name(a.to.equals(key) ? a.from : a.to),
							r == Result.RECOVERED ? "" : turnedHere ? say("reversed", CompareWords.arc(a.arc.parent, a.arc.child)) : compare.means(a.arc) });
				}
			}
			if (r == Result.MISSED && model.results.conditionsMissed.contains(name)) {
				part.lines.add(new String[] { say("condition"), compare.say("means.onlyOriginal"), say("condition.inList") });
			}
			if (r == Result.ADDED && model.results.conditionsAdded.contains(name)) {
				part.lines.add(new String[] { say("condition"), compare.say("means.onlyLearned"), say("condition.inList") });
			}
			if (!part.lines.isEmpty()) {
				parts.add(part);
			}
		}
		Part cannot = new Part(result(null));
		if (arcs.containsKey(null)) {
			for (Drawn a : arcs.get(null)) {
				cannot.lines.add(a.from.equals(key) ? new String[] { say("itself"), "", say("itself.inList") } : new String[] { CheckReview.name(a.from), "" });
			}
		}
		for (NotLearnable a : model.notDrawn) {
			if (a.child.equals(name)) {
				cannot.lines.add(new String[] { a.parent == null ? CompareWords.arc(a) : a.parent, "" });
			}
		}
		if (!cannot.lines.isEmpty()) {
			parts.add(cannot);
		}
		return parts;
	}

	/** @return what the learner can't express or the population didn't give, and which of these arcs the picture doesn't have */
	List<String> notes() {
		List<String> notes = new ArrayList<String>(compare.arcNotes());
		if (!model.notDrawn.isEmpty()) {
			notes.add(1, say("notDrawn", model.notDrawn.size())); // right after these arcs
		}
		return notes;
	}

	/** @return what it says about an attribute that no arc leads to */
	String noArcs(String key) {
		return say(model.results.isWhole() && !model.results.hasConditionInOriginal(CheckReview.name(key)) ? "noArcs.either" : "noArcs");
	}

	/** @return how far the attribute's probabilities are from the original's, or why they weren't compared */
	String probabilities(String key) {
		String name = CheckReview.name(key);
		for (Attribute a : model.results.attributes) {
			if (a.name.equals(name)) {
				return a.mean == null ? say(a.notLearned ? "notLearned" : a.ofSeveral ? "several" : "noValues")
						: join(say(one("away", a.values), compare.percent(a.mean, 0), a.values, compare.percent(a.worst == null ? a.mean : a.worst, 0)), a.neverForPossible ? say("never") : "");
			}
		}
		return say(model.results.onlyLearned.contains(name) ? "onlyLearned" : model.results.onlyOriginal.contains(name) ? "notLearned" : "noValues");
	}

	/** @return a row of the list: the attribute, how far its probabilities are away, and what became of its arcs */
	List<String> cells(String key) {
		List<String> all = new ArrayList<String>();
		for (Part p : parts(key)) {
			List<String> names = new ArrayList<String>();
			for (String[] line : p.lines) {
				names.add(line[line.length > 2 ? 2 : 0]);
			}
			all.add(say("list.part", p.title, String.join(", ", names)));
		}
		String away = "–";
		for (Attribute a : model.results.attributes) {
			away = a.name.equals(CheckReview.name(key)) && a.mean != null ? compare.percent(a.mean, 1) : away;
		}
		return Arrays.asList(CheckReview.name(key), away, all.isEmpty() ? noArcs(key) : String.join("; ", all));
	}
}
