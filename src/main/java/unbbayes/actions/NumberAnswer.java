package unbbayes.actions;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.DoubleStream;

import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericSummary.End;
import unbbayes.prs.bn.numeric.NumericType;

/**
 * What a window shows of the belief about a number (#4031, docs/design/numeric-nodes.md, <i>Beliefs</i>): the average, where 9 of 10
 * cases are, and a picture. The picture is a curve, bars for whole numbers, or flat steps if nothing is known inside them.
 * It never changes, and it knows no window.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next parts of #4031.
 */
public final class NumberAnswer {

	/** What the picture is made of. */
	public enum Kind {
		CURVE, BARS, STEPS
	}

	/** A curve has this many pieces. */
	private static final int PIECES = 240;
	/** With more whole numbers than this, a bar stands for several. */
	private static final int MOST_BARS = 60;
	/** The picture leaves out this much in all, half of it at each side. */
	private static final double TAILS = 0.002;

	private final NumericType type;
	private final Kind kind;
	private final boolean exact;
	private final double[] shown;
	private final double average;
	private final End[] ends;
	/** for a curve, the values; else where each bar or step begins, and at last where the last one ends */
	private final double[] at;
	private final double[] heights;
	private final double top;
	/** the ends of the most likely step, and how probable it is; null if there is an average */
	private final double[] likely;
	/** see {@link NumericSummary#getWideStep()} */
	private final double[] wideStep;

	private NumberAnswer(NumericType type, Kind kind, boolean exact, double[] shown, double average, End[] ends, double[] at,
			double[] heights, double[] likely, double[] wideStep) {
		this.type = type;
		this.kind = kind;
		this.exact = exact;
		this.shown = shown;
		this.average = average;
		this.ends = ends;
		this.at = at;
		this.top = Arrays.stream(heights).max().orElse(0);
		this.heights = highestIsOne(heights, top);
		this.likely = likely;
		this.wideStep = wideStep;
	}

	/** @return the average alone, for a number whose picture takes a while; {@link #isComplete()} is false */
	public static NumberAnswer averageOf(NumericSummary summary, NumericType type) {
		return new NumberAnswer(type, type.isWhole() ? Kind.BARS : Kind.CURVE, summary.getPrecision().isExact(), null, summary.average(),
				null, new double[0], new double[0], null, summary.getWideStep());
	}

	/**
	 * @param summary its {@link NumericSummary#isKnownInside()} is true; for another one, use {@link #ofSteps}
	 * @param usual the part of the scale to show, from {@link #shownBy}
	 */
	public static NumberAnswer of(NumericSummary summary, NumericType type, double[] usual) {
		return of(summary, type, usual, null);
	}

	/**
	 * @param range what was observed of this number, or null. A group of whole numbers ends where the range does: else its bar would
	 *            stand on numbers that can't be, and be too low
	 * @see #of(NumericSummary, NumericType, double[])
	 */
	public static NumberAnswer of(NumericSummary summary, NumericType type, double[] usual, NumericFinding range) {
		End[] ends = summary.between(0.9);
		double[] shown = usual;
		if (ends[0].getValue() < usual[0] || ends[1].getValue() > usual[1]) { // else the picture would leave out what is most likely
			double[] now = shownBy(summary, type);
			shown = new double[] { Math.min(usual[0], now[0]), Math.max(usual[1], now[1]) };
		}
		double[] at = type.isWhole() ? cut(bars(shown), range) : new double[PIECES + 1];
		double[] heights = new double[type.isWhole() ? at.length - 1 : at.length];
		for (int i = 0; i < at.length && !type.isWhole(); i++) {
			at[i] = i == PIECES ? shown[1] : shown[0] + (shown[1] - shown[0]) * i / PIECES;
		}
		double[] between = summary.drawnBetween(at);
		for (int i = 0; i < heights.length; i++) {
			int from = type.isWhole() ? i : Math.max(0, i - 1);
			int to = type.isWhole() ? i + 1 : Math.min(PIECES, i + 1);
			heights[i] = Arrays.stream(between, from, to).sum() / (at[to] - at[from]);
		}
		return new NumberAnswer(type, type.isWhole() ? Kind.BARS : Kind.CURVE, summary.getPrecision().isExact(), shown, summary.average(),
				ends, at, heights, null, summary.getWideStep());
	}

	/**
	 * For a number that has only the probability of each of its steps.
	 * @param edges where each step begins, and at last where the last one ends; for whole numbers, that isn't in the step
	 * @param chances the probability of each step
	 */
	public static NumberAnswer ofSteps(double[] edges, double[] chances, NumericType type, boolean exact) {
		int first = 0;
		int end = chances.length;
		// on a scale without an end, there is a step outside the ones that somebody wrote
		if (end > 1 && Double.isInfinite(edges[0]) && chances[0] == 0) {
			first++;
		}
		if (end - first > 1 && Double.isInfinite(edges[end]) && chances[end - 1] == 0) {
			end--;
		}
		return stepsBetween(Arrays.copyOfRange(edges, first, end + 1), Arrays.copyOfRange(chances, first, end), type, exact);
	}

	private static NumberAnswer stepsBetween(double[] edges, double[] chances, NumericType type, boolean exact) {
		double[] at = edges.clone();
		int last = at.length - 1;
		if (Double.isInfinite(at[0])) { // as wide as the step beside it
			at[0] = last > 1 && !Double.isInfinite(at[2]) ? 2 * at[1] - at[2] : Double.isInfinite(at[1]) ? -1 : at[1] - 1;
		}
		if (Double.isInfinite(at[last])) {
			at[last] = last > 1 ? 2 * at[last - 1] - at[last - 2] : at[0] + 1;
		}
		double[] heights = new double[last];
		int most = 0;
		for (int i = 0; i < last; i++) {
			heights[i] = chances[i] / (at[i + 1] - at[i]);
			most = chances[i] > chances[most] ? i : most;
		}
		return new NumberAnswer(type, Kind.STEPS, exact, new double[] { at[0], type.isWhole() ? at[last] - 1 : at[last] }, Double.NaN, null,
				at, heights, new double[] { edges[most], edges[most + 1], chances[most] }, null);
	}

	/**
	 * @param summary without evidence, so that the picture stays where it is while evidence is added
	 * @return the part of the scale where the values are: from the one with 0.1 % below it to the one with 0.1 % above it, rounded
	 *         outwards, inside the scale
	 */
	public static double[] shownBy(NumericSummary summary, NumericType type) {
		End[] ends = summary.between(1 - TAILS);
		double low = ends[0].getValue();
		double high = ends[1].getValue();
		double size = high - low > 0 ? high - low : Math.max(1, Math.abs(low) / 10);
		double step = Math.pow(10, Math.floor(Math.log10(size)));
		step = size / step < 2 ? step / 5 : size / step < 5 ? step / 2 : step;
		step = type.isWhole() ? Math.max(1, step) : step;
		low = tidy(Math.floor(low / step) * step);
		high = tidy(Math.ceil(high / step) * step);
		if (low == high) { // only one value is possible
			low -= size;
			high += size;
		}
		low = Math.max(type.getLow(), low);
		high = Math.min(type.getHigh(), high);
		return type.isWhole() ? new double[] { Math.ceil(low), Math.floor(high) } : new double[] { low, high };
	}

	/** Takes away what the calculation with doubles adds at the end, such as 0.30000000000000004. */
	private static double tidy(double value) {
		return new BigDecimal(value).round(new MathContext(12)).doubleValue();
	}

	/** One bar for each whole number, or for each group of as many. */
	private static double[] bars(double[] shown) {
		double count = shown[1] - shown[0] + 1;
		double each = Math.ceil(count / MOST_BARS);
		double[] at = new double[(int) Math.ceil(count / each) + 1];
		for (int i = 0; i < at.length; i++) {
			at[i] = Math.min(shown[1] + 1, shown[0] + i * each);
		}
		return at;
	}

	private static double[] cut(double[] at, NumericFinding range) {
		return range == null ? at : DoubleStream.concat(Arrays.stream(at), DoubleStream.of(Math.ceil(range.getLow()), Math.floor(range.getHigh()) + 1)
				.filter(end -> end > at[0] && end < at[at.length - 1])).sorted().distinct().toArray();
	}

	private static double[] highestIsOne(double[] heights, double top) {
		return top > 0 ? Arrays.stream(heights).map(each -> Math.max(0, each) / top).toArray() : heights;
	}

	/**
	 * @return the step that holds more than half of the belief, while other answers use the number's value: then this can be far off.
	 *         Null if there is none. For whole numbers, too, the second end is in the step
	 */
	public double[] getWideStep() {
		return wideStep == null ? null : new double[] { wideStep[0], type.isWhole() ? wideStep[1] - 1 : wideStep[1] };
	}

	/** @return whether there are a picture and <i>9 of 10</i>; until then, only the average is there */
	public boolean isComplete() {
		return shown != null;
	}

	public Kind getKind() {
		return kind;
	}

	public NumericType getType() {
		return type;
	}

	/** @return whether the average, or the probability of the step, is exact; the ends of <i>9 of 10</i> each say it for themselves */
	public boolean isExact() {
		return exact;
	}

	/** @return the average; NaN if nothing is known inside the steps */
	public double getAverage() {
		return average;
	}

	/** @return the lower and the upper end of where 9 of 10 cases are; null if nothing is known inside the steps */
	public End[] getNineOfTen() {
		return ends == null ? null : ends.clone();
	}

	/** @return the lowest value of the picture */
	public double getLow() {
		return shown[0];
	}

	/** @return the highest value of the picture; a whole number is still in it */
	public double getHigh() {
		return shown[1];
	}

	/** @return for a curve, its values; else where each bar or step begins, and at last where the last one ends */
	public double[] getValues() {
		return at.clone();
	}

	/** @return the height at each value, or of each bar or step; the highest one is 1 */
	public double[] getHeights() {
		return heights.clone();
	}

	/** @return how probable a stretch of length 1 is where the picture is highest: with it, two pictures can have the same scale */
	public double getTop() {
		return top;
	}

	/** @return whether another answer says the same, as far as a person can see */
	public boolean isLike(NumberAnswer other) {
		if (other == this) {
			return true;
		}
		if (!isComplete() || !other.isComplete() || !Arrays.equals(at, other.at) || Math.abs(top - other.top) > 0.002 * top) {
			return false;
		}
		for (int i = 0; i < heights.length; i++) {
			if (Math.abs(heights[i] - other.heights[i]) > 0.002) {
				return false;
			}
		}
		return true;
	}

	/** @return where the most likely step begins and ends; for whole numbers, the second isn't in the step. Null if there is an average */
	public double[] getLikelyStep() {
		return likely == null ? null : new double[] { likely[0], likely[1] };
	}

	/** @return the probability of {@link #getLikelyStep()} */
	public double getLikelyChance() {
		return likely[2];
	}

	/** @return the average with as many digits as the picture can show, without the unit */
	public String writeAverage(Locale locale) {
		return write(average, places(), locale);
	}

	/** @return an end of <i>9 of 10</i>, or of the picture: with one digit less than the average */
	public String writeEnd(double value, Locale locale) {
		return write(value, Math.max(0, places() - 1), locale);
	}

	private int places() {
		double size = isComplete() ? shown[1] - shown[0] : Math.max(1, Math.abs(average));
		int places = size > 0 ? (int) Math.floor(3 - Math.log10(size)) : 2;
		return Math.max(0, type.isWhole() ? Math.min(1, places) : places);
	}

	private static String write(double value, int places, Locale locale) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return "?";
		}
		if (Math.abs(value) >= 1e15) {
			return CaseLines.write(value, locale);
		}
		// 60.0 beside 59.8: the digits don't come and go while evidence is added
		String text = new BigDecimal(value).setScale(places, RoundingMode.HALF_EVEN).toPlainString();
		return DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? text.replace('.', ',') : text;
	}
}
