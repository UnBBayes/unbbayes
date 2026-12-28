package unbbayes.prs.bn.numeric;

/**
 * What was observed of a number: its value, or a range that it is in. Evidence on whole bins is an ordinary finding on the
 * node's states instead. Immutable.
 * @see NumericEvidence
 */
public final class NumericFinding {

	private final double low;
	private final double high;
	private final boolean point;

	private NumericFinding(double low, double high, boolean point) {
		this.low = low;
		this.high = high;
		this.point = point;
	}

	/** The node has this value. */
	public static NumericFinding value(double value) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw new NumericModelException(Numbers.text(value) + " isn't a value that can be observed.");
		}
		return new NumericFinding(value, value, true);
	}

	/**
	 * The node is somewhere from low to high, both included.
	 * @param low may be negative infinity
	 * @param high may be positive infinity
	 */
	public static NumericFinding range(double low, double high) {
		if (!(low <= high)) {
			throw new NumericModelException("A range goes from a number to one that isn't smaller, not from " + Numbers.text(low) + " to "
					+ Numbers.text(high) + ".");
		}
		return new NumericFinding(low, high, false);
	}

	public boolean isValue() {
		return point;
	}

	/** @return the value, or the lower end of the range */
	public double getLow() {
		return low;
	}

	/** @return the value, or the upper end of the range */
	public double getHigh() {
		return high;
	}

	/** @return {@code 85}, or {@code 80..92} */
	@Override
	public String toString() {
		return point ? Numbers.text(low) : Numbers.text(low) + ".." + Numbers.text(high);
	}
}
