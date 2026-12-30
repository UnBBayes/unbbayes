package unbbayes.gui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import unbbayes.draw.ChoiceRows;

/**
 * What the panel says about a decision whose options have numbers (#2993): a heading, one sentence, and what the numbers assume. In the
 * sentences, the parts between two {@link #BOLD} marks are written in bold.
 */
final class DecisionWords {

	/** Opens and closes a part in bold. */
	static final char BOLD = '\u0001';

	/** Nothing to say: a row for each result, or no numbers. */
	static final DecisionWords NONE = new DecisionWords("", "");

	final String heading;
	final String sentence;

	private DecisionWords(String heading, String sentence) {
		this.heading = heading;
		this.sentence = sentence;
	}

	/**
	 * @param rows the options of the decision with their expected values, as its card shows them
	 * @param decided the option the user chose, or -1
	 */
	static DecisionWords of(List<ChoiceRows.Row> rows, int decided, ResourceBundle words) {
		if (decided >= 0) {
			ChoiceRows.Row row = rows.get(decided);
			return Double.isNaN(row.getValue()) ? NONE : say(words, "decisionYouDecided", row.getLabel(), "decisionValue", bold(row.getValue()));
		}
		List<ChoiceRows.Row> best = new ArrayList<ChoiceRows.Row>(), others = new ArrayList<ChoiceRows.Row>();
		for (ChoiceRows.Row row : rows) {
			if (!Double.isNaN(row.getValue())) { // the evidence rules out an option without a number
				(row.isBest() ? best : others).add(row);
			}
		}
		if (best.isEmpty()) {
			return NONE;
		}
		String value = bold(best.get(0).getValue());
		if (best.size() == 2) {
			return say(words, "decisionNoBest", "", "decisionTwoEqual", best.get(0).getLabel(), best.get(1).getLabel(), value);
		}
		if (best.size() > 2) {
			return say(words, "decisionNoBest", "", "decisionManyEqual", String.valueOf(best.size()), value);
		}
		String option = best.get(0).getLabel();
		if (others.isEmpty()) {
			return say(words, "decisionOnlyChoice", option, "decisionOthersRuledOut", value);
		}
		ChoiceRows.Row next = others.stream().max((a, b) -> Double.compare(a.getValue(), b.getValue())).get();
		// the difference of the two numbers as they are shown, so that it can be checked by eye
		BigDecimal less = shown(best.get(0).getValue()).subtract(shown(next.getValue()));
		String difference = less.signum() == 0 ? "<" + number(0.1) : number(less.doubleValue());
		String second = bold(next.getValue());
		if (others.stream().filter(each -> shown(each.getValue()).equals(shown(next.getValue()))).count() > 1) {
			return say(words, "decisionBest", option, "decisionSeveralSecond", value, second, difference);
		}
		return say(words, "decisionBest", option, rows.size() == 2 ? "decisionOther" : "decisionNext", value, next.getLabel(), second, difference);
	}

	/** As on the card. */
	private static String number(double value) {
		return String.format("%.1f", value);
	}

	private static BigDecimal shown(double value) {
		return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP);
	}

	private static String bold(double value) {
		return BOLD + number(value) + BOLD;
	}

	private static DecisionWords say(ResourceBundle words, String heading, String option, String sentence, String... parts) {
		return new DecisionWords(MessageFormat.format(words.getString(heading), option), MessageFormat.format(words.getString(sentence), (Object[]) parts));
	}
}
