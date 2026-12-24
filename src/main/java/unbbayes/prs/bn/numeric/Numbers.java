package unbbayes.prs.bn.numeric;

/** Numbers as the language writes them. */
final class Numbers {

	private Numbers() {
	}

	static boolean isWholeOrInfinite(double value) {
		return Double.isInfinite(value) || value == Math.rint(value);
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
