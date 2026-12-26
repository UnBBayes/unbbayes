package unbbayes.learning.mebn;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

	/** The words of the new table language that a name can't have without back-quotes (docs/design/lpd2.md); "absurd" is a state there. */
	private static final Set<String> WORDS = new HashSet<String>(Arrays.asList("let", "case", "else", "normalize", "rest", "noisy_or", "noisy_max", "for",
			"where", "in", "bins", "any", "all", "and", "or", "not", "true", "false", "parent_count"));

	private static String name(String s) {
		return WORDS.contains(s) ? "`" + s + "`" : s;
	}

	/**
	 * The most common state of a parent's instances, in the new table language (LPD 2, MEBN 1.25.0; #3684). An arm for each state says that it is there and
	 * no other state comes more often; one that comes first in the order must even come less often, so a tie gives the first. The last arm is for no instance.
	 *
	 * @param variable the ordinary variable that goes over the instances
	 * @param parentStates the parent's states in the learner's order
	 * @param states what each of them is called in the node that gets the table, and then its state for no instance at all
	 */
	static String mostCommon(String parent, String variable, List<String> parentStates, List<String> states) {
		int r = parentStates.size();
		StringBuilder sb = new StringBuilder("lpd2\n// the most common value of ").append(parent).append("; the first one when several are equally common\n");
		for (int s = 0; s < r; s++) {
			sb.append("let n").append(s).append(" = count { ").append(name(variable)).append(" : ").append(name(parent)).append('(').append(name(variable)).append(") = ")
					.append(name(parentStates.get(s))).append(" };\n");
		}
		sb.append("case {\n");
		for (int s = 0; s < r; s++) {
			sb.append("  n").append(s).append(" >= 1");
			for (int other = 0; other < r; other++) {
				if (other != s) {
					sb.append(" and n").append(s).append(other < s ? " > n" : " >= n").append(other);
				}
			}
			sb.append(" -> { ").append(name(states.get(s))).append(": 1 };\n");
		}
		return sb.append("  else -> { ").append(name(states.get(r))).append(": 1 }\n}").toString();
	}
}
