package unbbayes.gui;

import java.text.MessageFormat;
import java.util.Locale;

import unbbayes.actions.NumberAnswer;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericSummary.End;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.util.PercentText;
import unbbayes.util.ResourceController;

/** The words for what is believed about a number, the same on its card and in the list of nodes (#4031). */
public final class NumberTexts {

	/** Stands before a number that is close, not exact. */
	public static final String CLOSE = "\u2248";
	/** Stands where a number comes later, because it takes a while. */
	static final String LATER = "\u2026";

	private NumberTexts() {
	}

	private static String word(String key, Object... values) {
		return MessageFormat.format(ResourceController.RS_GUI.getString(key), values);
	}

	private static Locale locale() {
		return Locale.getDefault();
	}

	private static String close(boolean exact) {
		return exact ? "" : CLOSE + " ";
	}

	/** @return the words after a number, such as {@code " kW"}; empty without a unit */
	private static String unit(NumberAnswer answer) {
		return answer.getType().getUnit() == null ? "" : " " + answer.getType().getUnit();
	}

	/** @return the line under the picture; the card has the sign for close in its title */
	public static String caption(NumberAnswer answer) {
		if (answer == null) {
			return LATER;
		}
		return answer.getLikelyStep() != null ? word("numberLikelyShort", step(answer), chance(answer))
				: word("curveAverage", answer.writeAverage(locale()) + unit(answer));
	}

	/** @return an end of the picture */
	public static String end(NumberAnswer answer, double value) {
		return answer.writeEnd(value, locale());
	}

	/** @return for the list of nodes, what the rows of a number are called and say: the name, a colon and the value */
	static String[] rows(NumberAnswer answer) {
		if (answer != null && answer.getLikelyStep() != null) {
			return new String[] { word("numberLikely") + ": " + close(answer.isExact()) + word("numberLikelyRow", step(answer), chance(answer)) };
		}
		String average = answer == null ? LATER : close(answer.isExact()) + answer.writeAverage(locale()) + unit(answer);
		return new String[] { word("numberAverage") + ": " + average, word("numberNineOfTen") + ": " + nineOfTen(answer) };
	}

	/** @return what was observed, as it was typed: <i>88 kW</i>, <i>80 to 92 kW</i>, or <i>80 kW or more</i> */
	public static String observed(NumericFinding finding, NumericType type) {
		String unit = type.getUnit() == null ? "" : " " + type.getUnit();
		if (Double.isInfinite(finding.getHigh())) {
			return Double.isInfinite(finding.getLow()) ? word("observedAnything") : word("numberOrMore", typed(finding.getLow()) + unit);
		}
		String high = typed(finding.getHigh()) + unit;
		return finding.isValue() ? high : Double.isInfinite(finding.getLow()) ? word("numberOrLess", high)
				: word("numberFromTo", typed(finding.getLow()), high);
	}

	/** @return the line under the picture of an observed number */
	public static String observedCaption(NumericFinding finding, NumericType type) {
		boolean between = !finding.isValue() && !Double.isInfinite(finding.getLow()) && !Double.isInfinite(finding.getHigh());
		return between ? word("observedFrom", observed(finding, type)) : observed(finding, type);
	}

	/** @param answer null for a value, which leaves nothing to believe */
	static String[] observedRows(NumericFinding finding, NumericType type, NumberAnswer answer) {
		String first = word("observedNumber") + ": " + observed(finding, type);
		return finding.isValue() ? new String[] { first } : new String[] { first, rows(answer)[0] };
	}

	/** All digits: evidence stays as it was typed. */
	static String typed(double value) {
		return unbbayes.actions.CaseLines.write(value, locale());
	}

	/** Stand around the words that are bold in {@link #sentence}. */
	static final String BOLD = "\u0001", PLAIN = "\u0002";

	private static String bold(String text) {
		return BOLD + text + PLAIN;
	}

	private static String average(NumberAnswer answer) {
		return answer.writeAverage(locale()) + unit(answer);
	}

	/**
	 * What the small window says about a number, in one or two sentences.
	 * @param now null while it is calculated, and for a value that was observed
	 * @param before the answer before any evidence; null if it is the same, or while it is calculated
	 */
	static String sentence(NumberAnswer now, NumberAnswer before, NumericFinding observed, NumericType type) {
		boolean was = before != null && before.getLikelyStep() == null;
		if (observed != null && observed.isValue()) {
			return was ? word("knownIs", bold(observed(observed, type)), average(before)) : word("knownIsOnly", bold(observed(observed, type)));
		}
		if (now == null) {
			return LATER;
		}
		if (now.getLikelyStep() != null) {
			return word("knownLikely", bold(step(now) + unit(now)), chance(now));
		}
		String average = bold(average(now));
		if (observed != null && was) {
			return Double.isInfinite(observed.getLow()) || Double.isInfinite(observed.getHigh())
					? word("knownWith", observed(observed, type), average, average(before))
					: word("knownBetween", typed(observed.getLow()), typed(observed.getHigh()) + unit(now), average, average(before));
		}
		if (!now.isComplete()) {
			return word("knownAverageOnly", average);
		}
		End[] ends = now.getNineOfTen();
		boolean one = ends[0].isFirm() != ends[1].isFirm();
		return word(was ? "knownAverageNow" : "knownAverage", average, close(!one || ends[0].isFirm()) + end(now, ends[0].getValue()),
				close(!one || ends[1].isFirm()) + end(now, ends[1].getValue()) + unit(now), was ? average(before) : "");
	}

	/** @return why ends of <i>9 of 10</i> aren't firm, a title and its sentences; null if they are */
	static String[] looseEnds(NumberAnswer answer) {
		End[] ends = answer == null ? null : answer.getNineOfTen();
		if (ends == null || ends[0].isFirm() && ends[1].isFirm()) {
			return null;
		}
		StringBuilder why = new StringBuilder();
		for (End end : ends) {
			if (!end.isFirm()) {
				why.append(why.length() == 0 ? "" : " ").append(word(answer.getType().isWhole() ? "knownEndWhole" : "knownEndReal",
						end(answer, end.getLowest()), end(answer, end.getHighest()) + unit(answer)));
			}
		}
		return new String[] { word(ends[0].isFirm() || ends[1].isFirm() ? "knownEndOne" : "knownEndTwo"), why.toString() };
	}

	private static String nineOfTen(NumberAnswer answer) {
		if (answer == null || !answer.isComplete()) {
			return LATER;
		}
		End[] ends = answer.getNineOfTen();
		boolean none = !ends[0].isExact() && !ends[1].isExact();
		// one sign for both; if only one end is close, the sign stands there
		return (none ? close(false) : close(ends[0].isExact())) + word("numberFromTo", end(answer, ends[0].getValue()),
				(none ? "" : close(ends[1].isExact())) + end(answer, ends[1].getValue())) + unit(answer);
	}

	private static String chance(NumberAnswer answer) {
		return new PercentText(1, locale()).format(answer.getLikelyChance());
	}

	/** @return the most likely step: <i>5 to 10</i>, <i>4</i> for one whole number, or with one end only */
	private static String step(NumberAnswer answer) {
		double[] step = answer.getLikelyStep();
		double last = answer.getType().isWhole() ? step[1] - 1 : step[1];
		if (Double.isInfinite(step[0]) || Double.isInfinite(step[1])) {
			return Double.isInfinite(step[1]) ? word("numberOrMore", written(step[0])) : word("numberLessThan", written(step[1]));
		}
		return step[0] == last ? written(last) : word("numberFromTo", written(step[0]), written(last));
	}

	/** An end of a step can have many digits, if UnBBayes chose it. */
	static String written(double value) {
		return unbbayes.actions.CaseLines.write(new java.math.BigDecimal(value).round(new java.math.MathContext(4)).doubleValue(), locale());
	}
}
