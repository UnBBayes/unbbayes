package unbbayes.io;

import java.util.List;

/**
 * What a node of a .dne file was observed to be (#4119).
 * <ul>
 * <li>{@code evidence}: a state by its name, or by its number from 0, as {@code #1} or {@code 1}; a number with a point or an
 * exponent, such as 2.5, in one of the ranges of the node; or likelihoods such as {@code (0.5, 0.1)}.</li>
 * <li>{@code value}: what was measured, on a node with ranges or with a value for each state.</li>
 * </ul>
 * Anything else can't be used. Norsys describes both under EVIDENCE and VALUE.
 */
final class DneFinding {

	private static final String NUMBER = "[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?";
	private static final String INFINITY = "(?i)[+-]?inf(inity)?";

	private final List<String> words;
	private final boolean isValue;

	/**
	 * @param words the words and signs between "=" and ";"
	 * @param isValue whether it is a measured "value", not "evidence"
	 */
	DneFinding(List<String> words, boolean isValue) {
		this.words = words;
		this.isValue = isValue;
	}

	/** @return as in the file, such as "(0.5, 0.1)" */
	@Override
	public String toString() {
		return String.join("", words).replace(",", ", ");
	}

	/**
	 * @param states how many states the node has in the file
	 * @param names the names of the states, or an empty list if the file has none
	 * @param levels the "levels" of the node, or an empty list
	 * @param isDiscrete whether each of the levels is the value of a state, not an end of a range
	 * @param isDecision a decision takes one option, no likelihoods
	 * @return a weight for each state, or null if this can't be used
	 */
	float[] weights(int states, List<String> names, List<String> levels, boolean isDiscrete, boolean isDecision) {
		String word = words.get(0);
		if (word.equals("(")) {
			return isDecision || isValue ? null : likelihoods(states);
		}
		int state = -1;
		if (words.size() == 1) {
			boolean isMeasured = word.matches(NUMBER) && (isValue || !isDiscrete && !word.matches("[+-]?\\d+"));
			if (isMeasured) {
				state = stateOf(Double.parseDouble(word), states, levels, isDiscrete);
			} else if (!isValue) {
				state = word.matches("#?\\d{1,9}") ? Integer.parseInt(word.replace("#", "")) : names.indexOf(word);
			}
		}
		if (state < 0 || state >= states) {
			return null;
		}
		float[] weights = new float[states];
		weights[state] = 1;
		return weights;
	}

	private float[] likelihoods(int states) {
		if (words.size() != 2 * states + 1 || !words.get(words.size() - 1).equals(")")) {
			return null;
		}
		float[] weights = new float[states];
		float sum = 0;
		for (int i = 0; i < states; i++) {
			String word = words.get(2 * i + 1);
			if (!word.matches(NUMBER) || i > 0 && !words.get(2 * i).equals(",")) {
				return null;
			}
			weights[i] = Float.parseFloat(word);
			if (weights[i] < 0) {
				return null;
			}
			sum += weights[i];
		}
		return sum > 0 && !Float.isInfinite(sum) ? weights : null;
	}

	/** A number on the border of two ranges is in the upper one, as in {@link unbbayes.prs.bn.numeric.BinEdges#binOf(double)}. */
	private static int stateOf(double value, int states, List<String> levels, boolean isDiscrete) {
		if (levels.size() != (isDiscrete ? states : states + 1)
				|| !levels.stream().allMatch(each -> each.matches(NUMBER) || each.matches(INFINITY))) {
			return -1;
		}
		double[] ends = levels.stream().mapToDouble(DneFinding::parse).toArray();
		if (isDiscrete) {
			for (int i = 0; i < states; i++) {
				if (ends[i] == value) {
					return i;
				}
			}
			return -1;
		}
		boolean isDescending = ends[0] > ends[states];
		double highest = Math.max(ends[0], ends[states]);
		for (int i = 0; i < states; i++) {
			double low = isDescending ? ends[i + 1] : ends[i];
			double high = isDescending ? ends[i] : ends[i + 1];
			if (low <= value && (value < high || value == high && high == highest)) {
				return i;
			}
		}
		return -1;
	}

	private static double parse(String level) {
		return !level.matches(INFINITY) ? Double.parseDouble(level)
				: level.startsWith("-") ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
	}
}
