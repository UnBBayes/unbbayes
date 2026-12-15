package unbbayes.learning.mebn;

import java.util.List;

/**
 * Writes the local distribution scripts of the MEBN compiler (the "if any ... have (...) [ ... ]" language) for
 * the tables of a learned theory.
 */
public final class LpdScript {

	/** Number of decimals written: the research lead asks for at least six significant digits (#1756). */
	static final int DECIMALS = 9;
	private static final long UNIT = 1_000_000_000L; // 10^DECIMALS

	private LpdScript() {
	}

	/**
	 * Rounds a row of probabilities to {@value #DECIMALS} decimals so that the rounded numbers sum to exactly one
	 * (the residual goes to the largest entry).
	 *
	 * @return the row as integers in units of 10^-9
	 */
	static long[] round(double[] row) {
		double sum = 0;
		for (double p : row) {
			if (!(p >= 0) || Double.isInfinite(p)) {
				throw new IllegalArgumentException("A probability must be a finite number in [0, 1]: " + p);
			}
			sum += p;
		}
		if (Math.abs(sum - 1.0) > 1e-6) {
			throw new IllegalArgumentException("A row of the table sums to " + sum + ", not to one");
		}
		long[] out = new long[row.length];
		long total = 0;
		int largest = 0;
		for (int i = 0; i < row.length; i++) {
			out[i] = Math.round(row[i] / sum * UNIT);
			total += out[i];
			if (out[i] > out[largest]) {
				largest = i;
			}
		}
		out[largest] += UNIT - total;
		return out;
	}

	static String number(long units) {
		String digits = String.format("%0" + (DECIMALS + 1) + "d", units);
		return digits.substring(0, digits.length() - DECIMALS) + "." + digits.substring(digits.length() - DECIMALS);
	}

	/** One table: <code>[ s0 = 0.1, s1 = 0.9 ]</code>. */
	public static String table(List<String> states, double[] row) {
		if (states.size() != row.length) {
			throw new IllegalArgumentException(states.size() + " states but a row of " + row.length);
		}
		long[] units = round(row);
		StringBuilder sb = new StringBuilder("[\n");
		for (int i = 0; i < units.length; i++) {
			sb.append("   ").append(states.get(i)).append(" = ").append(number(units[i]));
			sb.append(i + 1 < units.length ? ",\n" : "\n");
		}
		return sb.append("]").toString();
	}
}
