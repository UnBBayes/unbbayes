package unbbayes.actions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.prs.bn.numeric.NodeDistribution;
import unbbayes.prs.bn.numeric.NumericDistribution;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentReference;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.bn.numeric.ParentValues;

/**
 * What the user fills in for a node that is a number: its scale and its distribution, as they are typed, also while something in
 * them is wrong (#2804, docs/design/numeric-nodes.md). It can't be changed: each step makes a new one. It knows no window.
 * <p>
 * So far it has one line, for a distribution that doesn't depend on another node.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class CaseLines {

	/** The shape of a line. */
	public enum Shape {
		NORMAL, UNIFORM
	}

	/** A field that the user types in. */
	public enum Field {
		LOWEST, HIGHEST, UNIT,
		/** the average of a normal, or where a uniform starts */
		FIRST,
		/** the standard deviation of a normal, or where a uniform ends */
		SECOND
	}

	/** What is wrong in a field. */
	public enum Problem {
		EMPTY, NOT_A_NUMBER,
		/** 1,000 where a comma separates thousands: it could be 1 or 1000 */
		TWO_WAYS, NOT_WHOLE, ENDS_ORDER, DEVIATION_NOT_POSITIVE, UNIFORM_ORDER, OUTSIDE_THE_ENDS
	}

	private static final String NUMBER = "(-?[0-9.]+(?:E-?[0-9]+)?|-?inf)";
	private static final Pattern NORMAL = Pattern.compile("normal\\(mean: " + NUMBER + ", sd: " + NUMBER + "\\)");
	private static final Pattern KEPT = Pattern.compile("truncate\\(" + NORMAL.pattern() + ", " + NUMBER + ", " + NUMBER + "\\)");
	private static final Pattern UNIFORM = Pattern.compile("uniform\\(low: " + NUMBER + ", high: " + NUMBER + "\\)");
	private static final ParentTypes NO_PARENTS = ParentTypes.of(new HashMap<String, NumericType>(), new HashMap<String, List<String>>());

	private static final ParentValues NO_VALUES = new ParentValues() {
		@Override
		public double number(ParentReference parent) {
			throw new IllegalStateException("One line uses no parent");
		}

		@Override
		public String state(ParentReference parent) {
			throw new IllegalStateException("One line uses no parent");
		}
	};

	private final Map<Field, String> texts;
	private final boolean whole;
	private final Shape shape;
	private final Locale locale;

	private CaseLines(Map<Field, String> texts, boolean whole, Shape shape, Locale locale) {
		this.texts = texts;
		this.whole = whole;
		this.shape = shape;
		this.locale = locale;
	}

	/** @return what a node starts with when it becomes a number: 0 to 100, normal, average 50, standard deviation 20 */
	public static CaseLines starting(Locale locale) {
		return of(0, 100, null, false, Shape.NORMAL, 50, 20, locale);
	}

	/** @return what the user sees of this number, or null if one line can't show its distribution */
	public static CaseLines from(NumericPart part, Locale locale) {
		if (!part.isNumeric()) {
			return null;
		}
		NumericType type = part.getType();
		String text = part.getDistribution().toString();
		Matcher uniform = UNIFORM.matcher(text);
		if (uniform.matches()) {
			return of(type, Shape.UNIFORM, uniform, locale);
		}
		Matcher normal = NORMAL.matcher(text);
		if (normal.matches()) { // without ends nothing is cut off
			return Double.isInfinite(type.getLow()) && Double.isInfinite(type.getHigh()) ? of(type, Shape.NORMAL, normal, locale) : null;
		}
		Matcher kept = KEPT.matcher(text);
		return kept.matches() && value(kept.group(3)) == type.getLow() && value(kept.group(4)) == type.getHigh()
				? of(type, Shape.NORMAL, kept, locale) : null;
	}

	private static CaseLines of(NumericType type, Shape shape, Matcher numbers, Locale locale) {
		return of(type.getLow(), type.getHigh(), type.getUnit(), type.isWhole(), shape, value(numbers.group(1)), value(numbers.group(2)),
				locale);
	}

	private static double value(String text) {
		return text.endsWith("inf") ? text.startsWith("-") ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY : Double.parseDouble(text);
	}

	private static CaseLines of(double low, double high, String unit, boolean whole, Shape shape, double first, double second,
			Locale locale) {
		Map<Field, String> texts = new EnumMap<Field, String>(Field.class);
		texts.put(Field.LOWEST, write(low, locale));
		texts.put(Field.HIGHEST, write(high, locale));
		texts.put(Field.UNIT, unit == null ? "" : unit);
		texts.put(Field.FIRST, write(first, locale));
		texts.put(Field.SECOND, write(second, locale));
		return new CaseLines(texts, whole, shape, locale);
	}

	/** @return the number with all its digits and a comma where the language has one, else a point: both can be typed; empty for an end that isn't there */
	public static String write(double value, Locale locale) {
		if (Double.isInfinite(value)) {
			return "";
		}
		double size = Math.abs(value);
		String text = size != 0 && (size < 1e-6 || size >= 1e15) ? Double.toString(value)
				: value == 0 ? "0" : new BigDecimal(Double.toString(value)).stripTrailingZeros().toPlainString();
		return DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? text.replace('.', ',') : text;
	}

	public String getText(Field field) {
		return texts.get(field);
	}

	public Shape getShape() {
		return shape;
	}

	public boolean isWhole() {
		return whole;
	}

	/** @return these lines with another text in this field */
	public CaseLines with(Field field, String text) {
		Map<Field, String> changed = new EnumMap<Field, String>(texts);
		changed.put(field, text.trim());
		return new CaseLines(changed, whole, shape, locale);
	}

	/** @return these lines for whole numbers only, or not; a normal distribution has none */
	public CaseLines withWhole(boolean only) {
		return new CaseLines(texts, only && shape != Shape.NORMAL, shape, locale);
	}

	/**
	 * @return these lines with another shape, whose numbers stand for about the same values. A uniform goes from the lowest to the
	 *         highest, or, where there is no end, two standard deviations from the average.
	 */
	public CaseLines withShape(Shape other) {
		if (other == shape || other == Shape.NORMAL && whole) {
			return this;
		}
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		double first = number(Field.FIRST);
		double second = number(Field.SECOND);
		double[] numbers;
		if (other == Shape.UNIFORM) {
			// the ends as they are: rounded, they could lie outside themselves
			numbers = new double[] { Double.isInfinite(low) ? tidy(first - 2 * second) : low,
					Double.isInfinite(high) ? tidy(first + 2 * second) : high };
		} else {
			numbers = new double[] { tidy((first + second) / 2), tidy((second - first) / 5) };
		}
		CaseLines changed = new CaseLines(texts, whole, other, locale);
		for (int i = 0; i < 2; i++) { // what can't be read stays as it is
			if (!Double.isNaN(numbers[i])) {
				changed = changed.with(i == 0 ? Field.FIRST : Field.SECOND, write(numbers[i], locale));
			}
		}
		return changed;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof CaseLines && texts.equals(((CaseLines) other).texts) && whole == ((CaseLines) other).whole
				&& shape == ((CaseLines) other).shape;
	}

	@Override
	public int hashCode() {
		return texts.hashCode();
	}

	/** @return whether the average and the standard deviation are the ones that a scale starts with */
	public boolean hasStartingNumbers() {
		CaseLines starting = following();
		return starting != null && texts.equals(starting.texts);
	}

	/** @return these lines with the starting numbers for their scale, or null if there are none: an end is empty or wrong */
	public CaseLines following() {
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		if (shape != Shape.NORMAL || !(low < high) || Double.isInfinite(low) || Double.isInfinite(high)) {
			return null;
		}
		return with(Field.FIRST, write(tidy(low / 2 + high / 2), locale)).with(Field.SECOND, write(tidy(high / 5 - low / 5), locale));
	}

	/** 0.1 + 0.2 is 0.3 for a user. */
	private static double tidy(double value) {
		return Double.isNaN(value) || Double.isInfinite(value) ? value
				: new BigDecimal(value).round(new java.math.MathContext(12, RoundingMode.HALF_EVEN)).doubleValue();
	}

	/** @return what is wrong, by field, in the order of the fields; empty if nothing is */
	public Map<Field, Problem> getProblems() {
		Map<Field, Problem> problems = new EnumMap<Field, Problem>(Field.class);
		for (Field field : new Field[] { Field.LOWEST, Field.HIGHEST, Field.FIRST, Field.SECOND }) {
			String text = texts.get(field);
			boolean end = field == Field.LOWEST || field == Field.HIGHEST;
			if (text.isEmpty()) {
				if (!end) {
					problems.put(field, Problem.EMPTY);
				}
			} else if (isTwoWays(text)) {
				problems.put(field, Problem.TWO_WAYS);
			} else if (Double.isNaN(number(field))) {
				problems.put(field, Problem.NOT_A_NUMBER);
			} else if (whole && number(field) != Math.rint(number(field))) {
				problems.put(field, Problem.NOT_WHOLE);
			}
		}
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		if (low >= high) {
			problems.putIfAbsent(Field.HIGHEST, Problem.ENDS_ORDER);
		}
		double first = number(Field.FIRST);
		double second = number(Field.SECOND);
		if (shape == Shape.NORMAL) {
			if (second <= 0) {
				problems.putIfAbsent(Field.SECOND, Problem.DEVIATION_NOT_POSITIVE);
			}
			return problems;
		}
		if (whole ? first > second : first >= second) {
			problems.putIfAbsent(Field.SECOND, Problem.UNIFORM_ORDER);
		}
		if (first < low || first > high) {
			problems.putIfAbsent(Field.FIRST, Problem.OUTSIDE_THE_ENDS);
		}
		if (second < low || second > high) {
			problems.putIfAbsent(Field.SECOND, Problem.OUTSIDE_THE_ENDS);
		}
		return problems;
	}

	/** @return the end, infinite if the field is empty, NaN if it can't be read */
	private double end(Field field) {
		return !texts.get(field).isEmpty() ? number(field) : field == Field.LOWEST ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
	}

	/** @return the number in the field, typed with a point or a comma; NaN if there is none */
	private double number(Field field) {
		String text = texts.get(field).replace(',', '.');
		return isTwoWays(texts.get(field)) || !text.matches("[-+]?([0-9]+\\.?[0-9]*|\\.[0-9]+)([eE][-+]?[0-9]+)?")
				|| Double.isInfinite(Double.parseDouble(text)) ? Double.NaN : Double.parseDouble(text) + 0.0;
	}

	/** Whether it looks like thousands in the user's language, such as 1,000 in English and 1.000 in Portuguese. */
	private boolean isTwoWays(String text) {
		char thousands = DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? '.' : ',';
		return text.matches("[-+]?[1-9][0-9]{0,2}(" + Pattern.quote(String.valueOf(thousands)) + "[0-9]{3})+");
	}

	/**
	 * @param before the number as it is now, whose steps stay as many and as fixed; null for a new one
	 * @return what the node's table is calculated from
	 * @throws NumericModelException if something is wrong, see {@link #getProblems()}
	 */
	public NumericPart toPart(NumericPart before) {
		if (!getProblems().isEmpty()) {
			throw new NumericModelException("The fields have problems: " + getProblems());
		}
		NumericType type = type();
		return NumericPart.numeric(type, distribution(type), before == null ? Collections.<Double>emptyList() : before.getUserEdges(),
				before == null ? NumericPart.DEFAULT_BINS : before.getWantedBins());
	}

	private NumericType type() {
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		return (whole ? NumericType.whole(low, high) : NumericType.real(low, high)).withUnit(texts.get(Field.UNIT));
	}

	private NodeDistribution distribution(NumericType type) {
		String numbers = "(" + number(Field.FIRST) + ", " + number(Field.SECOND) + ")";
		String text = shape == Shape.UNIFORM ? "uniform" + numbers
				: Double.isInfinite(type.getLow()) && Double.isInfinite(type.getHigh()) ? "normal" + numbers
						: "truncate(normal" + numbers + ", " + limit(type.getLow()) + ", " + limit(type.getHigh()) + ")";
		return NumericParser.numeric(text, type, NO_PARENTS);
	}

	private static String limit(double value) {
		return Double.isInfinite(value) ? value < 0 ? "-inf" : "inf" : String.valueOf(value);
	}

	/** @return the values as they come out, with what the ends cut off; null if something is wrong or no value is left */
	private NumericDistribution kept() {
		if (!getProblems().isEmpty()) {
			return null;
		}
		try {
			NumericType type = type();
			return distribution(type).numeric(type, NO_VALUES);
		} catch (NumericModelException e) { // an average far outside the ends
			return null;
		}
	}

	/**
	 * @return the average that comes out, if the ends move it by more than 1 % of the scale; else, and with an open end or a
	 *         problem, null
	 */
	public String getMovedAverage() {
		double length = end(Field.HIGHEST) - end(Field.LOWEST);
		NumericDistribution kept = kept();
		if (shape != Shape.NORMAL || kept == null || Double.isInfinite(length)) {
			return null;
		}
		double average = kept.mean();
		return Math.abs(average - number(Field.FIRST)) > length / 100 ? round(average, length / 1000) : null;
	}

	/** @return the two values between which about 2 in 3 fall, or null if the shape isn't normal or something is wrong */
	public String[] getTwoInThree() {
		NumericDistribution kept = kept();
		if (shape != Shape.NORMAL || kept == null) {
			return null;
		}
		double low = kept.quantile(0.158655);
		double high = kept.quantile(0.841345);
		return new String[] { round(low, (high - low) / 20), round(high, (high - low) / 20) };
	}

	/** @return the value, rounded to the first decimal place that is smaller than this distance */
	private String round(double value, double distance) {
		int places = (int) Math.max(0, Math.ceil(-Math.log10(distance)));
		return write(new BigDecimal(value).setScale(places, RoundingMode.HALF_EVEN).doubleValue(), locale);
	}
}
