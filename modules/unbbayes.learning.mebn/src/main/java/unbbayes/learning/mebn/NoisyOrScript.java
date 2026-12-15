package unbbayes.learning.mebn;

import java.util.List;
import java.util.Locale;

/**
 * The local distribution script of a noisy-or over a count (#1756, the research lead's ruling, point 3): inside
 * <code>if any x have (P = v)</code>, with c = <code>CARDINALITY(x)</code> the number of related instances in state v and
 * f(c) = 1 - (1 - leak)(1 - q)^c,
 * <pre>f(1) + (f(2) - f(1)) * MIN(MAX(c - 1; 0); 1) + ... + (f(K) - f(K-1)) * MIN(MAX(c - (K-1); 0); 1)</pre>
 * written with the sum nested in parentheses, because the stock compiler's grammar takes one "+" per expression:
 * <code>((f(1) + d2 * M2) + d3 * M3)</code> (found by running it, #1756).
 * because for a whole number c, MIN(MAX(c - j; 0); 1) is 1 when c is greater than j and 0 otherwise. The else row is the leak
 * (c = 0). Beyond K the value stays at f(K): the difference from the learner's is at most (1 - leak)(1 - q)^K.
 */
public final class NoisyOrScript {

	private NoisyOrScript() {
	}

	private static String num(double v) {
		return String.format(Locale.ROOT, "%.9f", v);
	}

	/** f(c) as the learner computes it. */
	public static double f(double leak, double q, int c) {
		return 1.0 - (1.0 - leak) * Math.pow(1.0 - q, c);
	}

	/** The bound on the difference from the learner's value beyond K related instances. */
	public static double boundBeyond(double leak, double q, int k) {
		return (1.0 - leak) * Math.pow(1.0 - q, k);
	}

	/**
	 * @param var the ordinary variable of the related instances
	 * @param parent the parent node and its state that is counted
	 * @param states the child's states; {@code on} is the index of the one the noisy-or turns on
	 * @param weights the share of the other states, in order, of what is not "on" (sums to one)
	 */
	public static String script(String var, String parent, String parentState, List<String> states, int on, double leak,
			double q, int k, double[] weights) {
		if (k < 1 || weights.length != states.size() - 1) {
			throw new IllegalArgumentException("K must be at least 1 and there is one weight for every state but the on state");
		}
		StringBuilder expr = new StringBuilder(num(f(leak, q, 1)));
		// the compiler's "expression" takes one addop (no loop over [addop term]*), so the sum is nested in parentheses
		for (int j = 1; j < k; j++) {
			expr.insert(0, "(").append(" + ").append(num(f(leak, q, j + 1) - f(leak, q, j))).append(" * MIN(MAX(CARDINALITY(")
					.append(var).append(") - ").append(j).append("; 0); 1))");
		}
		return "if any " + var + " have ( " + parent + " = " + parentState + " ) [\n" + rows(states, on, expr.toString(), weights)
				+ "\n]\nelse [\n" + rows(states, on, num(leak), weights) + "\n]";
	}

	private static String rows(List<String> states, int on, String pOn, double[] weights) {
		StringBuilder sb = new StringBuilder();
		int w = 0;
		for (int i = 0; i < states.size(); i++) {
			if (i > 0) {
				sb.append(",\n");
			}
			sb.append("   ").append(states.get(i)).append(" = ");
			if (i == on) {
				sb.append(pOn);
			} else {
				sb.append("(1 - (").append(pOn).append(")) * ").append(num(weights[w++]));
			}
		}
		return sb.toString();
	}
}
