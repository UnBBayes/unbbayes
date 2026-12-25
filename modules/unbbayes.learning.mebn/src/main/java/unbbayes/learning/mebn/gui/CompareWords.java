package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.TreeMap;

import unbbayes.learning.mebn.gui.CompareResults.Arc;
import unbbayes.learning.mebn.gui.CompareResults.Attribute;
import unbbayes.learning.mebn.gui.CompareResults.Average;
import unbbayes.learning.mebn.gui.CompareResults.NotLearnable;
import unbbayes.learning.mebn.gui.CompareResults.Question;
import unbbayes.learning.mebn.gui.CompareResults.Result;

/** Every sentence and number of the page <i>Compare</i> (#3024) and of its export, from {@link CompareResults}. */
final class CompareWords extends PageWords implements PageExport.Content {

	/** One of the four answers at the top. */
	static final class Card {
		final String title, value, text;
		/** Whether its number is a distance, which a tooltip explains. */
		final boolean distance;

		Card(String title, String value, String text, boolean distance) {
			this.title = title;
			this.value = value;
			this.text = text;
			this.distance = distance;
		}
	}

	final CompareResults results;
	private final String source;

	/** @param source the name of the model that was checked with */
	CompareWords(ResourceBundle words, Locale locale, CompareResults results, String source) {
		super(words, locale, "compare.");
		this.results = results;
		this.source = source;
	}

	// ---- the top

	String headline() {
		int all = results.toRecover();
		return all == 0 ? say("headline.none", results.differences()) : say("headline", results.count(Result.RECOVERED), all, results.differences());
	}

	/** Names every difference that the headline counts. */
	String line() {
		List<String> parts = new ArrayList<String>();
		for (Result r : new Result[] { Result.OTHER_PATH, Result.MISSED, Result.REVERSED, Result.ADDED }) {
			int n = results.count(r);
			if (n > 0) { // only the first one says what it counts
				parts.add(say("part." + key(r) + (parts.isEmpty() ? ".first" : ""), n));
			}
		}
		int conditions = results.conditionsMissed.size() + results.conditionsAdded.size();
		if (conditions > 0) {
			parts.add(say("part.condition", conditions));
		}
		return parts.isEmpty() ? say("line.none") : say("line", String.join(", ", parts));
	}

	List<Card> cards() {
		int all = results.toRecover();
		Average p = results.probabilities, a = results.answers;
		return Arrays.asList(new Card(say("arcs"), all == 0 ? "–" : say("of", results.count(Result.RECOVERED), all), say(all == 0 ? "arcs.none" : "arcs.text"), false),
				new Card(say("probabilities"), p == null || p.mean == null ? "–" : say("away.value", percent(p.mean, 0)),
						p == null ? say("notInReport") : p.mean == null ? say("probabilities.none") : say(one("probabilities.text", p.over), p.over, percent(p.worst, 0)), true),
				new Card(say("answers"), a == null || a.mean == null ? "–" : say("apart.value", percent(a.mean, 0)),
						results.notAsked != null ? say("answers.notAsked") : a == null ? say("notInReport") : a.mean == null ? say("answers.none") : say(one("answers.text", a.over), a.over, percent(a.worst, 0)), true),
				new Card(say("work"), say("work.value", results.changes), say("work.text", results.fromNothing), false));
	}

	/** @return a share as a percentage. A small one isn't shown as none */
	String percent(double share, int digits) {
		String said = decimal(share * 100, digits, false), least = decimal(Math.pow(10, -digits), digits, false);
		return share > 0 && said.equals(decimal(0, digits, false)) ? say("under", least) : say("percent", said);
	}

	// ---- the arcs

	static String arc(String parent, String child) {
		return parent + " → " + child;
	}

	static String arc(NotLearnable a) {
		return a.parent == null ? a.arc : arc(a.parent, a.child);
	}

	private static String key(Result r) {
		return r.name().toLowerCase(Locale.ROOT);
	}

	String result(Result r) {
		return (r.mark.isEmpty() ? "" : r.mark + " ") + say("result." + key(r));
	}

	/** @return for each row of the table the arc, what became of it, and what that means */
	List<List<String>> arcRows() {
		List<List<String>> rows = new ArrayList<List<String>>();
		for (Arc a : results.arcs) {
			rows.add(Arrays.asList(arc(a.parent, a.child), result(a.result), means(a)));
		}
		for (String child : results.conditionsMissed) {
			rows.add(Arrays.asList(say("condition", child), result(Result.MISSED), say("means.onlyOriginal")));
		}
		for (String child : results.conditionsAdded) {
			rows.add(Arrays.asList(say("condition", child), result(Result.ADDED), say("means.onlyLearned")));
		}
		return rows;
	}

	private String means(Arc a) {
		switch (a.result) {
		case RECOVERED:
			return say("means.recovered");
		case OTHER_PATH:
			return a.links < 0 || a.learnedLinks < 0 || a.links == a.learnedLinks ? say("means.otherWay") : say("means.other_path", a.learnedLinks, a.links);
		case REVERSED:
			return say("means.reversed", arc(a.child, a.parent));
		case MISSED:
			int values = valuesOf(a.child);
			return values == 0 ? say("means.onlyOriginal") : say("means.missed", values, a.child);
		default:
			List<String> parents = results.parentsInOriginal(a.child);
			return parents.contains(a.parent) ? say("means.added.again", a.parent) : !results.isWhole() || parents.isEmpty() && results.hasConditionInOriginal(a.child) ? say("means.onlyLearned")
					: parents.isEmpty() ? say("means.added.none", a.child) : say("means.added", a.child, names(parents));
		}
	}

	private int valuesOf(String child) {
		for (Attribute a : results.attributes) {
			if (a.name.equals(child)) {
				return a.drawn;
			}
		}
		return 0;
	}

	/** @return what is under the arcs: those that the learner can't express, by reason, and relations that weren't given */
	List<String> arcNotes() {
		List<String> notes = new ArrayList<String>();
		if (results.notLearnableCount > 0) {
			StringBuilder all = new StringBuilder(say("cannot", results.notLearnableCount));
			Map<String, List<String>> by = new TreeMap<String, List<String>>();
			for (NotLearnable a : results.notLearnable) {
				String why = SetupPage.REASONS.contains(a.code) ? words.getString("cannot." + a.code) : a.reason; // a later program may have more
				if (!by.containsKey(why)) {
					by.put(why, new ArrayList<String>());
				}
				by.get(why).add(arc(a).replace(' ', '\u00A0')); // no line ends inside an arc
			}
			for (Map.Entry<String, List<String>> one : by.entrySet()) {
				all.append(' ').append(BOLD).append(String.join(", ", one.getValue())).append(PLAIN).append(": ").append(one.getKey());
			}
			notes.add(all.toString());
		}
		if (!results.notGiven.isEmpty()) {
			notes.add(format(words, locale, "setup.notGiven", names(results.notGiven), results.notGiven.size()));
		}
		return notes;
	}

	// ---- the probabilities

	List<Attribute> compared() {
		List<Attribute> all = new ArrayList<Attribute>();
		for (Attribute a : results.attributes) {
			if (a.mean != null) {
				all.add(a);
			}
		}
		return all;
	}

	String worst(Attribute a) {
		return say("worst", percent(a.worst == null ? a.mean : a.worst, 1), a.values);
	}

	/** @return why some attributes aren't in the list, and what a distance alone doesn't say */
	List<String> probabilityNotes() {
		List<String> several = new ArrayList<String>(), notLearned = new ArrayList<String>(), noValues = new ArrayList<String>(), never = new ArrayList<String>();
		for (Attribute a : results.attributes) {
			if (a.neverForPossible) {
				never.add(a.name);
			}
			if (a.mean == null) {
				(a.notLearned ? notLearned : a.ofSeveral ? several : noValues).add(a.name);
			}
		}
		List<String> notes = new ArrayList<String>();
		note(notes, "note.several", several);
		note(notes, "note.notLearned", notLearned);
		note(notes, "note.noValues", noValues);
		note(notes, "note.never", never);
		note(notes, "note.onlyLearned", results.onlyLearned);
		note(notes, "note.onlyOriginal", results.onlyOriginal);
		return notes;
	}

	private void note(List<String> notes, String key, List<String> names) {
		if (!names.isEmpty()) {
			notes.add(say(key, names(names), names.size()));
		}
	}

	// ---- the answers

	static String question(Question q) {
		return q.node + "(" + String.join(", ", q.of) + ")";
	}

	/** @return why a question has no distance */
	String noAnswer(Question q) {
		return q.originalError != null && q.learnedError != null ? say("noAnswer.both", q.originalError, q.learnedError) : q.originalError != null ? say("noAnswer.original", q.originalError)
				: q.learnedError != null ? say("noAnswer.learned", q.learnedError) : say("noAnswer.values");
	}

	List<String> answerNotes() {
		return results.notAsked == null ? new ArrayList<String>() : new ArrayList<String>(Arrays.asList(say("notAsked", results.notAsked)));
	}

	String status() {
		return results.seed == null ? say("status.none") : say("status", String.valueOf(results.seed));
	}

	// ---- the export

	@Override
	public String title() {
		return headline();
	}

	@Override
	public void write(PageExport.Format out) {
		out.heading(1, headline());
		out.paragraph(join(shared("export.from", source) + ".", status()));
		out.paragraph(line());
		List<List<String>> rows = new ArrayList<List<String>>();
		for (Card c : cards()) {
			rows.add(Arrays.asList(c.title, c.value, c.text));
		}
		out.table(Arrays.asList(say("head.measure"), say("head.result"), say("head.about")), rows);
		out.paragraph(say("measure"));
		if (!arcRows().isEmpty()) {
			out.heading(2, say("section.arcs"));
			out.table(Arrays.asList(say("head.arc"), say("head.result"), say("head.means")), arcRows());
		}
		paragraphs(out, arcNotes());
		if (!compared().isEmpty()) {
			out.heading(2, say("probabilities"));
			rows = new ArrayList<List<String>>();
			for (Attribute a : compared()) {
				rows.add(Arrays.asList(a.name, percent(a.mean, 1), a.worst == null ? "–" : percent(a.worst, 1), number(a.values)));
			}
			out.table(Arrays.asList(say("head.attribute"), say("head.away"), say("head.worst"), say("head.values")), rows);
		}
		paragraphs(out, probabilityNotes());
		if (!results.questions.isEmpty()) {
			out.heading(2, say("answers"));
			rows = new ArrayList<List<String>>();
			for (Question q : results.questions) {
				rows.add(Arrays.asList(question(q), q.apart == null ? noAnswer(q) : percent(q.apart, 1)));
			}
			out.table(Arrays.asList(say("head.question"), say("head.apart")), rows);
		}
		paragraphs(out, answerNotes());
	}

	private static void paragraphs(PageExport.Format out, List<String> notes) {
		for (String note : notes) {
			out.paragraph(note);
		}
	}
}
