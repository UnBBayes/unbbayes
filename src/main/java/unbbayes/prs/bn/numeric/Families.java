package unbbayes.prs.bn.numeric;

/** Checks that the families share. */
final class Families {

	/** How far from 1 the sum of a row may be, as in the rest of the language. */
	static final double ROW_TOLERANCE = 1e-6;

	private Families() {
	}

	static void checkProbability(double p) {
		if (!(p >= 0 && p <= 1)) {
			throw new NumericModelException("A probability must be from 0 to 1, not " + Numbers.text(p) + ".");
		}
	}

	/** Checks a row; it is never changed to make it fit. */
	static void checkRow(double[] row, String what) {
		checkRow(row, what, null);
	}

	/** @param reason what is wrong if they don't add up to 1, or null */
	static void checkRow(double[] row, String what, NumericModelException.Reason reason) {
		double sum = 0;
		for (double p : row) {
			checkProbability(p);
			sum += p;
		}
		if (Math.abs(sum - 1) > ROW_TOLERANCE) {
			throw new NumericModelException(what + " must add up to 1, but they add up to " + Numbers.text(sum) + ".", -1, reason, sum);
		}
	}

	static void checkLimits(NumericDistribution distribution, double low, double high) {
		if (!(low < high) || low > distribution.getHigh() || high < distribution.getLow()) {
			throw new NumericModelException("A distribution can't be truncated to " + Numbers.text(low) + ".." + Numbers.text(high)
					+ (low < high ? ": it has no value there." : ": the first number must be below the second."));
		}
	}
}
