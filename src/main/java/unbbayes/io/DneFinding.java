package unbbayes.io;

import java.util.List;

/**
 * The value of an {@code evidence} attribute of a .dne file (#4119): a state by its name or as {@code #1}, a number on a node
 * with ranges or with a value for each state, or likelihoods such as {@code (0.5, 0.1)}. Anything else can't be used.
 */
final class DneFinding {

	private static final String NUMBER = "[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?";
	private static final String INFINITY = "(?i)[+-]?inf(inity)?";

	private final List<String> words;

	/** @param words the words and signs between "=" and ";" */
	DneFinding(List<String> words) {
		this.words = words;
	}

	/** @return as in the file, such as "(0.5, 0.1)" */
	@Override
	public String toString() {
		return String.join("", words).replace(",", ", ");
	}

	/**
	 * @param names the names of the states in the file
	 * @param levels the "levels" of the node, or an empty list
	 * @param isDiscrete whether each of the levels is the value of a state, not an end of a range
	 * @param isDecision a decision takes one option, no likelihoods
	 * @return a weight for each state, or null if this can't be used
	 */
	float[] weights(List<String> names, List<String> levels, boolean isDiscrete, boolean isDecision) {
		if (words.get(0).equals("(")) {
			return isDecision ? null : likelihoods(names.size());
		}
		int state = -1;
		if (words.size() == 1) {
			state = names.indexOf(words.get(0));
			if (state < 0 && words.get(0).matches(NUMBER)) {
				state = stateOf(Double.parseDouble(words.get(0)), names.size(), levels, isDiscrete);
			}
		} else if (words.size() == 2 && words.get(0).equals("#") && words.get(1).matches("\\d{1,9}")) {
			state = Integer.parseInt(words.get(1));
		}
		if (state < 0 || state >= names.size()) {
			return null;
		}
		float[] weights = new float[names.size()];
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
