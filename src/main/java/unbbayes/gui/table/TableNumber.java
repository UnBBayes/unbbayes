package unbbayes.gui.table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The numbers of a table as text: how a cell shows them, and how typed or pasted text is read (issue #4426). Every table uses
 * the same rules, those of "Large numbers" in {@code docs/design/core-5.md}:
 * <ul>
 * <li>A cell never groups the digits: 250000, not 250,000.</li>
 * <li>A comma and a point both work as the decimal sign, and groups of three digits from a spreadsheet are understood.</li>
 * <li>The language's own decimal sign always counts as one. The other sign before exactly three digits can be read in two ways
 * (250,000 in English: 250000 or 250), so that text isn't a number here: {@link #getProblem()} names both.</li>
 * </ul>
 * What {@link #show} and {@link #exact} write is always read back in the same language.
 */
public final class TableNumber {

	/** How many decimals a cell shows. */
	private static final int DECIMALS = 4;

	/** Digits without a sign, a group or a decimal sign other than the point. */
	private static final Pattern PLAIN = Pattern.compile("\\d+\\.?\\d*|\\.\\d+");
	/** A group has three digits, and one to three stand before the first; a group never starts with 0. */
	private static final Pattern GROUPED = Pattern.compile("[1-9]\\d{0,2}(,\\d{3})+");
	private static final Pattern GROUPED_WITH_DECIMALS = Pattern.compile("[1-9]\\d{0,2}(,\\d{3})+\\.\\d+");
	private static final Pattern EXPONENT = Pattern.compile("[eE][+-]?\\d{1,4}$");

	private final float value;
	private final String problem;

	private TableNumber(float value, String problem) {
		this.value = value;
		this.problem = problem;
	}

	/**
	 * Reads what was typed or pasted.
	 *
	 * @param text   the text of a cell
	 * @param locale the language, which decides the decimal sign
	 */
	public static TableNumber read(String text, Locale locale) {
		String trimmed = text == null ? "" : text.trim();
		String sign = trimmed.startsWith("-") || trimmed.startsWith("+") ? trimmed.substring(0, 1) : "";
		String digits = trimmed.substring(sign.length());
		java.util.regex.Matcher end = EXPONENT.matcher(digits);
		String exponent = end.find() ? end.group() : "";
		digits = digits.substring(0, digits.length() - exponent.length());

		int comma = digits.lastIndexOf(','), point = digits.lastIndexOf('.');
		if (comma >= 0 && point >= 0) {
			// both signs: the last one is the decimal one
			String pointed = comma > point ? swapSigns(digits) : digits;
			return GROUPED_WITH_DECIMALS.matcher(pointed).matches()
					? number(sign + pointed.replace(",", "") + exponent, trimmed) : notANumber(trimmed);
		}
		char used = comma >= 0 ? ',' : '.';
		String grouped = digits.replace(used, ',');
		boolean once = digits.indexOf(used) == digits.lastIndexOf(used);
		if (!once) {
			return GROUPED.matcher(grouped).matches() ? number(sign + grouped.replace(",", "") + exponent, trimmed) : notANumber(trimmed);
		}
		String pointed = digits.replace(used, '.');
		if (!PLAIN.matcher(pointed).matches()) {
			return notANumber(trimmed);
		}
		TableNumber decimal = number(sign + pointed + exponent, trimmed);
		if (used != decimalSign(locale) && GROUPED.matcher(grouped).matches() && decimal.isNumber()) {
			TableNumber large = number(sign + grouped.replace(",", "") + exponent, trimmed);
			return new TableNumber(0, message("tableNumberTwoReadings", trimmed, exact(large.value, locale), exact(decimal.value, locale)));
		}
		return decimal;
	}

	private static String swapSigns(String text) {
		return text.replace(',', ' ').replace('.', ',').replace(' ', '.');
	}

	private static TableNumber number(String pointed, String text) {
		float value = Float.parseFloat(pointed);
		// larger than a table can hold
		return Float.isInfinite(value) ? notANumber(text) : new TableNumber(value, null);
	}

	private static TableNumber notANumber(String text) {
		return new TableNumber(0, message("tableNumberNone", text));
	}

	/** @return a sentence of the table, in the user's language */
	static String message(String key, Object... arguments) {
		return MessageFormat.format(CptTableModel.resource(key), arguments);
	}

	/** @return whether the text is a number that can be read in one way only */
	public boolean isNumber() {
		return problem == null;
	}

	/** @return the number; only if {@link #isNumber()} */
	public float getValue() {
		if (problem != null) {
			throw new IllegalStateException(problem);
		}
		return value;
	}

	/** @return why the text can't be used, as a sentence in the user's language, or null if it is a number */
	public String getProblem() {
		return problem;
	}

	/**
	 * What a cell shows: up to four decimals. A number that would round to 0 without being 0 keeps up to three digits instead
	 * (1.23E-5), so that it isn't taken for 0.
	 */
	public static String show(float value, Locale locale) {
		if (Float.isNaN(value) || Float.isInfinite(value)) {
			return String.valueOf(value);
		}
		// from the shortest text of the float: as a double, 0.1f is 0.10000000149
		BigDecimal number = new BigDecimal(Float.toString(value));
		BigDecimal rounded = number.setScale(DECIMALS, RoundingMode.HALF_EVEN);
		if (rounded.signum() == 0 && number.signum() != 0) {
			BigDecimal digits = number.round(new java.math.MathContext(3, RoundingMode.HALF_EVEN)).stripTrailingZeros();
			int power = digits.precision() - digits.scale() - 1;
			return withSign(digits.scaleByPowerOfTen(-power).toPlainString() + "E" + power, locale);
		}
		return withSign(plain(rounded), locale);
	}

	/** The whole number, digit for digit: what is copied, and what is edited. {@link #read} gives the same float back. */
	public static String exact(float value, Locale locale) {
		if (Float.isNaN(value) || Float.isInfinite(value)) {
			return String.valueOf(value);
		}
		BigDecimal number = new BigDecimal(Float.toString(value)).stripTrailingZeros();
		return withSign(Math.abs(value) < 1e-6f && value != 0 ? number.toString() : plain(number), locale);
	}

	private static String plain(BigDecimal number) {
		return number.signum() == 0 ? "0" : number.stripTrailingZeros().toPlainString();
	}

	private static String withSign(String pointed, Locale locale) {
		return pointed.replace('.', decimalSign(locale));
	}

	/** A comma or a point, the only two signs that can be typed in every language. */
	private static char decimalSign(Locale locale) {
		return DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? ',' : '.';
	}
}
