package unbbayes.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Writes a probability as a percentage that never rounds to certainty (Core 5.0, #2981). <i>0.0%</i> and <i>100.0%</i>
 * are only for exactly 0 and 1. What would round to them is <i>&lt;0.1%</i> and <i>&gt;99.9%</i>.
 * <p>
 * The engine rounds near 1, so a value within {@value #NEAR_ONE} of 1 counts as 1. There is no such allowance near 0,
 * because a very improbable state must not look impossible.
 * <p>
 * It can't change once it is made, so it can be kept and used from any thread.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class PercentText {

	/** How far from 1 a value may be and still count as 1. */
	public static final double NEAR_ONE = 0.000001;

	/** The most decimals that a user can choose. */
	public static final int MOST_DECIMALS = 4;

	private final int decimals;
	private final char separator;

	/** One decimal, with the decimal sign of the language that the program runs in. */
	public PercentText() {
		this(1, Locale.getDefault());
	}

	/**
	 * @param decimals from 0 to {@value #MOST_DECIMALS}
	 * @param locale   says which decimal sign to write
	 */
	public PercentText(int decimals, Locale locale) {
		if (decimals < 0 || decimals > MOST_DECIMALS) {
			throw new IllegalArgumentException("decimals must be from 0 to " + MOST_DECIMALS + ", not " + decimals);
		}
		this.decimals = decimals;
		this.separator = DecimalFormatSymbols.getInstance(locale).getDecimalSeparator();
	}

	/**
	 * @param probability a number from 0 to 1. One outside is written as it is, such as <i>150.0%</i>, and one just
	 *                    outside as <i>&gt;100.0%</i> or <i>&lt;0.0%</i>, so that a mistake shows
	 * @return the percentage, such as <i>55.6%</i>; <i>?</i> if it isn't a number
	 */
	public String format(double probability) {
		if (Double.isNaN(probability) || Double.isInfinite(probability)) {
			return "?";
		}
		if (Math.abs(probability - 1) <= NEAR_ONE) {
			return write(BigDecimal.valueOf(100));
		}
		BigDecimal step = BigDecimal.ONE.movePointLeft(decimals);
		BigDecimal hundred = BigDecimal.valueOf(100);
		// valueOf takes the digits that the number is written with, so 0.5555 is 55.55% and not a little less
		BigDecimal percent = round(BigDecimal.valueOf(probability).movePointRight(2));
		if (percent.signum() == 0 && probability != 0) {
			return probability > 0 ? "<" + write(step) : "<" + write(percent);
		}
		if (percent.compareTo(hundred) == 0) {
			return ">" + write(probability < 1 ? hundred.subtract(step) : hundred);
		}
		return write(percent);
	}

	/** @return the decimals that are written */
	public int getDecimals() {
		return decimals;
	}

	/** @return a number that isn't a probability, such as an expected value, with the same decimals and decimal sign */
	public String number(double value) {
		return String.format(Locale.ROOT, "%." + decimals + "f", value).replace('.', separator);
	}

	private BigDecimal round(BigDecimal percent) {
		return percent.setScale(decimals, RoundingMode.HALF_UP);
	}

	private String write(BigDecimal percent) {
		return round(percent).toPlainString().replace('.', separator) + "%";
	}
}
