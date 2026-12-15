package unbbayes.assistant;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
 * answer's decimals (half up, so 0.55 reads as "0.6", never "0.5"; #1726), read either as a
 * probability or as a percentage. A bare "0.5" must match at two places: 0.45 and 0.55 both round
 * to it, and it is the value a guess takes.
 */
public final class NumberCheck {

	/** A decimal, optionally a percentage: 0.153846, .5, 15.38 %, 15,4% (Portuguese comma). */
	private static final Pattern DECIMAL = Pattern
			.compile("(?<![\\w.,])(\\d*[.,]\\d+|\\d+)(\\s?%)?(?![\\w])");
	/** Any number in tool results and user messages. */
	private static final Pattern ANY = Pattern.compile("-?\\d+(?:\\.\\d+)?(?:[eE]-?\\d+)?");
	/**
	 * Words just before 0.5 that make it a comparison, not a claim: "below 50%", "more than 0.5",
	 * "acima de 50%" (#1726). "About" and "around" are left out: "the prior is about 0.5" is a claim.
	 */
	private static final Pattern COMPARISON_BEFORE = Pattern.compile("(?:\\b(?:below|above|under|over|than|exceeds?|"
			+ "exceeding|cross(?:es|ing)?|past)|\\babaixo de|\\bacima de|\\b(?:mais|menos) (?:de|que|do que)|"
			+ "\\bultrapassa\\w*)\\s*$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
	/** Words just after 0.5 that make it the coin-flip reference: "0.5 would be a coin flip". */
	private static final Pattern COIN_AFTER = Pattern.compile("\\b(?:coin|moeda|cara ou coroa)",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
	/** How many characters around a number are read for those words. */
	private static final int CONTEXT = 30;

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
			String before = answer.substring(Math.max(0, m.start() - CONTEXT), m.start());
			String after = answer.substring(m.end(), Math.min(answer.length(), m.end() + CONTEXT));
			if (!percent && value == 0.5 && places < 2) {
				// "0.5" is what a guess looks like, and rounding 0.45 or 0.55 to it hides which side of
				// even the node is: it needs a known number that is 0.50 at two places (#1726)
				places = 2;
			}
			if (!referencePoint(value, percent, before, after) && !supported(value, places, percent, known)) {
				ret.add(m.group().trim());
			}
		}
		return ret;
	}

	/**
	 * Reference points an explanation may name without a tool computing them: "0%", "100%",
	 * "stays below 50%", "0.5 would mean a coin flip". (Haiku 5.5 wrote "stays below 50%" in task
	 * num-1 of the #661 evaluation, and was flagged.) 0 and 1 always are; 0.5 only next to a
	 * comparison or a coin, because "prior 0.5" is a claim about the network that needs a tool
	 * behind it (#1726: the real prior was 0.55).
	 *
	 * @param before the text just before the number
	 * @param after  the text just after it
	 */
	static boolean referencePoint(double value, boolean percent, String before, String after) {
		double asProbability = percent ? value / 100 : value;
		if (asProbability == 0 || asProbability == 1) {
			return true;
		}
		return asProbability == 0.5
				&& (COMPARISON_BEFORE.matcher(before).find() || COIN_AFTER.matcher(after).find());
	}

	private static boolean supported(double value, int places, boolean percent, List<Double> known) {
		for (double k : known) {
			if (roundsTo(k, value, places)) {
				return true;
			}
			// a probability written as a percentage, or a percentage the user gave as a probability
			if (roundsTo(k * 100, value, places) || (!percent && roundsTo(k / 100, value, places))) {
				return true;
			}
			// a complement: P(not A) = 1 - P(A) is fine to state
			if (roundsTo(1 - k, value, places) || roundsTo((1 - k) * 100, value, places)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * True if {@code known}, rounded half up to {@code places} decimals, is {@code written}. The known
	 * number is first rounded to 10 places so floating-point noise (1 - 0.45 = 0.5499999999999999)
	 * does not change the result. Half up is how people round: 0.55 is "0.6", so "0.5" is not 0.55.
	 */
	static boolean roundsTo(double known, double written, int places) {
		if (Double.isNaN(known) || Double.isInfinite(known)) {
			return false;
		}
		BigDecimal clean = BigDecimal.valueOf(known).setScale(10, RoundingMode.HALF_UP);
		return clean.setScale(places, RoundingMode.HALF_UP)
				.compareTo(BigDecimal.valueOf(written).setScale(places, RoundingMode.HALF_UP)) == 0;
	}
}
