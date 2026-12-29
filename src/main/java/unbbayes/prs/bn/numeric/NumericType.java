package unbbayes.prs.bn.numeric;

import java.util.Objects;

/**
 * The type of a numeric node: real or whole numbers, the range they are in, and an optional unit. The range is a hard
 * limit: a distribution that can leave it is refused, never cut off silently (docs/design/lpd2.md, Part A).
 */
public final class NumericType {

	/** Any real number, without a unit. */
	public static final NumericType REAL = real(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);

	/** Any whole number, without a unit. */
	public static final NumericType INT = whole(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);

	private final boolean whole;
	private final double low;
	private final double high;
	private final String unit;

	private NumericType(boolean whole, double low, double high, String unit) {
		if (!(low < high)) {
			throw new NumericModelException("The range " + Numbers.text(low) + ".." + Numbers.text(high)
					+ " is empty: its first number must be below the second.");
		}
		if (whole && !(Numbers.isWholeOrInfinite(low) && Numbers.isWholeOrInfinite(high))) {
			throw new NumericModelException("The range of an Int must have whole numbers, not " + Numbers.text(low) + ".."
					+ Numbers.text(high) + ".");
		}
		if (whole) {
			Numbers.checkHasNeighbours(low);
			Numbers.checkHasNeighbours(high);
		}
		this.whole = whole;
		this.low = low;
		this.high = high;
		this.unit = unit == null || unit.trim().isEmpty() ? null : unit.trim();
	}

	/** Real numbers from low to high, both included; either may be infinite. */
	public static NumericType real(double low, double high) {
		return new NumericType(false, low, high, null);
	}

	/** Whole numbers from low to high, both included; either may be infinite. */
	public static NumericType whole(double low, double high) {
		return new NumericType(true, low, high, null);
	}

	/** Reads a type as it is written in a model: {@code Real}, {@code Int}, {@code Real[0..200]}, {@code Int[0..inf]}. */
	public static NumericType parse(String text) {
		return NumericParser.type(text);
	}

	/** @return this type with a unit, or without one for null or blank */
	public NumericType withUnit(String newUnit) {
		return new NumericType(whole, low, high, newUnit);
	}

	public boolean isWhole() {
		return whole;
	}

	/** @return the smallest value, or negative infinity */
	public double getLow() {
		return low;
	}

	/** @return the largest value, or positive infinity */
	public double getHigh() {
		return high;
	}

	/** @return the unit, or null */
	public String getUnit() {
		return unit;
	}

	/** @return whether a node of this type can have the value */
	public boolean contains(double value) {
		return !Double.isNaN(value) && !Double.isInfinite(value) && value >= low && value <= high
				&& (!whole || Numbers.isWholeOrInfinite(value));
	}

	/** @return the type as {@link #parse(String)} reads it; the unit is not part of that text */
	@Override
	public String toString() {
		boolean open = Double.isInfinite(low) && Double.isInfinite(high);
		return (whole ? "Int" : "Real") + (open ? "" : "[" + Numbers.text(low) + ".." + Numbers.text(high) + "]");
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof NumericType && toString().equals(other.toString())
				&& Objects.equals(unit, ((NumericType) other).unit);
	}

	@Override
	public int hashCode() {
		return Objects.hash(toString(), unit);
	}
}
