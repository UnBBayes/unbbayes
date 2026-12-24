package unbbayes.prs.bn.numeric;

/** Numbers as the language writes them. */
final class Numbers {

	/** From 2^53 on, a double has no room for the next whole number: n + 1 comes out as n. */
	private static final double TOO_LARGE = 1L << 53;

	private Numbers() {
	}

	static boolean isWholeOrInfinite(double value) {
		return Double.isInfinite(value) || value == Math.rint(value);
	}

	/** Refuses a whole number whose neighbour can't be told apart from it; an infinite one is fine. */
	static void checkHasNeighbours(double value) {
		if (Double.isNaN(value) || !Double.isInfinite(value) && Math.abs(value) >= TOO_LARGE) {
			throw new NumericModelException(text(value) + " can't be used with an Int: its numbers must be between -2^53 and 2^53.");
		}
	}

	/** @return the shortest text that reads back as the same number: 85, 0.5, 1.0E-5, inf */
	static String text(double value) {
		if (Double.isInfinite(value)) {
			return value > 0 ? "inf" : "-inf";
		}
		if (value == Math.rint(value) && Math.abs(value) < 1e15) {
			return Long.toString((long) value);
		}
		return Double.toString(value);
	}
}
