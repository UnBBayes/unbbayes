package unbbayes.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Flags numbers in an answer that no tool result or user message produced (issue #488; the
 * "numbers come from UnBBayes" rule, section 4.2 of the LLM plan). A model can round a
 * posterior; it must not invent one. The check is deliberately simple: it looks at decimals
 * ({@code 0.15}, {@code 15.4%}) and treats whole numbers as safe (counts, years, list items).
 * <p>
 * A number in the answer is supported if some known number equals it after rounding to the
 * answer's decimals, read either as a probability or as a percentage.
 */
public final class NumberCheck {

	/** A decimal, optionally a percentage: 0.153846, .5, 15.38 %, 15,4% (Portuguese comma). */
	private static final Pattern DECIMAL = Pattern
			.compile("(?<![\\w.,])(\\d*[.,]\\d+|\\d+)(\\s?%)?(?![\\w])");
	/** Any number in tool results and user messages. */
	private static final Pattern ANY = Pattern.compile("-?\\d+(?:\\.\\d+)?(?:[eE]-?\\d+)?");

	private NumberCheck() {
	}

	/**
	 * The numbers in {@code answer} that {@code sources} do not support, as written.
	 *
	 * @param answer  the model's text
	 * @param sources tool results and user messages, as text
	 */
	public static List<String> unsupported(String answer, List<String> sources) {
		List<Double> known = new ArrayList<Double>();
		for (String source : sources) {
			Matcher m = ANY.matcher(source);
			while (m.find()) {
				try {
					known.add(Double.parseDouble(m.group()));
				} catch (NumberFormatException e) {
					// not a number after all
				}
			}
		}
		List<String> ret = new ArrayList<String>();
		Matcher m = DECIMAL.matcher(answer);
		while (m.find()) {
			String digits = m.group(1);
			boolean percent = m.group(2) != null;
			boolean decimal = digits.contains(".") || digits.contains(",");
			if (!decimal && !percent) {
				continue; // whole numbers: counts, years, list items
			}
			String normal = digits.replace(',', '.');
			int places = normal.contains(".") ? normal.length() - normal.indexOf('.') - 1 : 0;
			double value = Double.parseDouble(normal.startsWith(".") ? "0" + normal : normal);
			if (!supported(value, places, percent, known)) {
				ret.add(m.group().trim());
			}
		}
		return ret;
	}

	/**
	 * Reference points an explanation may name without a tool computing them: "below 50%",
	 * "0.5 would mean a coin flip", "0%", "100%". (Haiku 5.5 wrote "stays below 50%" in task
	 * num-1 of the #661 evaluation, and was flagged.)
	 */
	static boolean referencePoint(double value, boolean percent) {
		double asProbability = percent ? value / 100 : value;
		return asProbability == 0 || asProbability == 0.5 || asProbability == 1;
	}

	private static boolean supported(double value, int places, boolean percent, List<Double> known) {
		if (referencePoint(value, percent)) {
			return true;
		}
		// half a unit in the last place written, plus a little for floating point
		double tolerance = 0.5 * Math.pow(10, -places) + 1e-9;
		for (double k : known) {
			if (Math.abs(k - value) <= tolerance) {
				return true;
			}
			// a probability written as a percentage, or a percentage the user gave as a probability
			if (Math.abs(k * 100 - value) <= tolerance || (!percent && Math.abs(k / 100 - value) <= tolerance)) {
				return true;
			}
			// a complement: P(not A) = 1 - P(A) is fine to state
			if (Math.abs((1 - k) - value) <= tolerance || Math.abs((1 - k) * 100 - value) <= tolerance) {
				return true;
			}
		}
		return false;
	}
}
