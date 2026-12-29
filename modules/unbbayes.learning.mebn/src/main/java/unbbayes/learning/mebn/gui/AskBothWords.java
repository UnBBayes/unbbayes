package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.learning.mebn.gui.AskBothModel.Answers;
import unbbayes.learning.mebn.gui.AskBothModel.Failure;
import unbbayes.learning.mebn.gui.AskBothModel.Question;
import unbbayes.learning.mebn.gui.AskProgram.Reply;

/** Every sentence and number of the page <i>Ask</i> of a check (#3024), from {@link AskBothModel}. */
final class AskBothWords extends PageWords {

	/** The program's codes for a question that is too large, and for an answer that couldn't be checked (compare.py). */
	private static final List<String> TOO_LARGE = Arrays.asList("CELL_CAP_EXCEEDED", "SSBN_FAILED", "NO_OUTPUT", "TIMEOUT"), UNCHECKED = Arrays.asList("NOT_CHECKED", "EVIDENCE_UNDERFLOW");

	final AskBothModel model;
	private final String source;

	/** @param source the name of the model that was checked with */
	AskBothWords(ResourceBundle words, Locale locale, AskBothModel model, String source) {
		super(words, locale, "compare.ask.");
		this.model = model;
		this.source = source;
	}

	String name(Question q) {
		return say("of", q.node, q.thing);
	}

	/** @return the question and how far apart its answers are when only the links are known */
	List<String> cells(Question q) {
		Answers a = q.getAlone();
		return Arrays.asList(name(q), a == null || a.isFailed() ? "–" : percent(a.apart, 0));
	}

	String apart(Answers a) {
		return say("apart", percent(a.apart, 0));
	}

	/** @return MEBN's words for each model whose answer can be wrong, or null */
	String leftOut(Answers a) {
		List<String> said = new ArrayList<String>();
		if (a.originalLeftOut != null) {
			said.add(say("reason", say("original"), a.originalLeftOut));
		}
		if (a.learnedLeftOut != null) {
			said.add(say("reason", say("learned"), a.learnedLeftOut));
		}
		return said.isEmpty() ? null : String.join("\n", said);
	}

	/** @return why there are no two answers to compare, or null */
	String none(Answers a) {
		return a.originalFailure != null && a.learnedFailure != null ? join(say("none.both"), why(a.originalFailure, a.learnedFailure)).replace(" \n", "\n")
				: a.originalFailure != null ? join(say("none.original"), why(a.originalFailure)) : a.learnedFailure != null ? join(say("none.learned"), why(a.learnedFailure)) : null;
	}

	/** @return the two reasons, each with its model in a line of its own, or the one that both have */
	private String why(Failure original, Failure learned) {
		String one = why(original), other = why(learned);
		return one.equals(other) ? one : "\n" + say("reason", say("original"), one) + "\n" + say("reason", say("learned"), other);
	}

	private String why(Failure f) {
		return join(TOO_LARGE.contains(f.code) ? say("tooLarge") : UNCHECKED.contains(f.code) ? say("unchecked") : "", say("programSays", f.message.isEmpty() ? f.code : f.message));
	}

	/** @return why the program gave no answer at all, or null */
	String failed(Question q) {
		Reply r = q.getFailed();
		return r == null ? null : r == Reply.NO_PROGRAM ? format(words, locale, "ask.noProgram") : format(words, locale, "ask.other", r.error);
	}

	/** @return what is known the second time; {@code all} also names those after the first few */
	String values(Question q, boolean all) {
		List<String> said = new ArrayList<String>();
		for (String[] v : q.getValues()) {
			said.add(say("value", say("of", v[0], v[1]), v[2]));
		}
		return all || said.size() <= NAMED ? String.join(" · ", said) : shared("andMore", String.join(" · ", said.subList(0, NAMED)), number(said.size() - NAMED));
	}

	/** @return what stands in the second card in place of the answers, or null */
	String noKnown(Question q) {
		return q == model.getWorking() ? say("wait") : !q.isAsked() ? say(model.canAsk(q) ? "press" : "cannot") : q.getValues().isEmpty() ? say("noValues") : null;
	}

	String status() {
		if (model.getWorking() != null) {
			return format(words, locale, "ask.working", number(model.getSeconds()));
		}
		Question q = model.getChosen();
		return q == null || !isAnswered(q) ? " " : say("status");
	}

	private static boolean isAnswered(Question q) {
		return q.getAlone() != null && !q.getAlone().isFailed() && (q.getKnown() == null || !q.getKnown().isFailed());
	}

	/** @return whether there is something to copy */
	boolean canCopy() {
		Question q = model.getChosen();
		return q != null && (q.getAlone() != null && !q.getAlone().isFailed() || q.getKnown() != null && !q.getKnown().isFailed());
	}

	/** @return the answers as plain text */
	String copy() {
		Question q = model.getChosen();
		List<String> all = new ArrayList<String>(Arrays.asList(name(q)));
		if (q.getAlone() != null) {
			all.add(say("alone"));
			add(all, q.getAlone());
		}
		if (q.getKnown() != null) {
			all.addAll(Arrays.asList("", say("known"), values(q, true)));
			add(all, q.getKnown());
		}
		all.add("");
		all.add(join(status().trim(), shared("export.from", source) + "."));
		return plain(String.join("\n", all).trim());
	}

	private void add(List<String> all, Answers a) {
		if (a.isFailed()) {
			all.add(none(a));
			return;
		}
		for (int i = 0; i < a.states.size(); i++) {
			all.add("- " + say("copy.line", a.states.get(i), percent(a.original.get(i), 1), percent(a.learned.get(i), 1)));
		}
		all.add(apart(a));
		if (leftOut(a) != null) {
			all.add(leftOut(a));
		}
	}
}
