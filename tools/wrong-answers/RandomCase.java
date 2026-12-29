import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * A small random network, and its right answers as the sum over all combinations of states (#4275). Nothing here uses UnBBayes, so a
 * fault there can't hide by being in both places.
 * <p>
 * The parents of a node have smaller numbers than the node, so an arc from a smaller to a larger number never closes a circle.
 */
final class RandomCase {

	/** How many states each node has. */
	final int[] states;
	/** The parents of each node, in the order in which they are connected. */
	final int[][] parents;
	/** The table of each node: its own state changes fastest, then the state of its first parent, and so on. */
	final float[][] tables;

	RandomCase(int[] states, int[][] parents, float[][] tables) {
		this.states = states;
		this.parents = parents;
		this.tables = tables;
	}

	/**
	 * Up to 3 parents for each node. One table in four has zeros, and one in four has very small numbers.
	 * @param most 0 for 3 to 7 nodes with 2 to 4 states; otherwise the largest number of nodes, two less than it at least, with 2 or 3
	 *            states. All combinations are added up, so 12 nodes are up to 530,000 of them
	 */
	static RandomCase random(Random random, int most) {
		int nodes = most == 0 ? 3 + random.nextInt(5) : most - random.nextInt(3);
		RandomCase ret = new RandomCase(new int[nodes], new int[nodes][], new float[nodes][]);
		for (int i = 0; i < nodes; i++) {
			ret.states[i] = 2 + random.nextInt(most == 0 ? 3 : 2);
			List<Integer> before = new ArrayList<>();
			for (int j = 0; j < i; j++) {
				before.add(j);
			}
			java.util.Collections.shuffle(before, random);
			int count = Math.min(i, random.nextInt(4));
			ret.parents[i] = before.subList(0, count).stream().mapToInt(Integer::intValue).toArray();
			ret.tables[i] = ret.randomTable(i, random);
		}
		return ret;
	}

	private float[] randomTable(int node, Random random) {
		int size = states[node];
		for (int parent : parents[node]) {
			size *= states[parent];
		}
		return randomTable(states[node], size, random);
	}

	/** @return a table with this many cells for a node with this many states */
	static float[] randomTable(int states, int size, Random random) {
		int kind = random.nextInt(4); // 0 has zeros, 1 has very small numbers
		float[] table = new float[size];
		for (int column = 0; column < size; column += states) {
			double[] numbers = new double[states];
			int kept = random.nextInt(numbers.length); // never 0, so that the column has a sum
			for (int s = 0; s < numbers.length; s++) {
				numbers[s] = 0.05 + random.nextDouble();
				if (s != kept && random.nextInt(3) == 0) {
					numbers[s] *= kind == 0 ? 0 : kind == 1 ? 1e-3 : 1;
				}
			}
			double sum = Arrays.stream(numbers).sum();
			for (int s = 0; s < numbers.length; s++) {
				table[column + s] = (float) (numbers[s] / sum);
			}
		}
		return table;
	}

	/** @return the same network with another table for one node */
	RandomCase withAnotherTable(Random random) {
		RandomCase ret = copy();
		int node = random.nextInt(states.length);
		ret.tables[node] = ret.randomTable(node, random);
		return ret;
	}

	/** @return the same network with one arc more or less, and a new table for the node where it ends */
	RandomCase withAnotherArc(Random random) {
		RandomCase ret = copy();
		int child = 1 + random.nextInt(states.length - 1);
		int parent = random.nextInt(child);
		List<Integer> left = new ArrayList<>();
		for (int each : parents[child]) {
			left.add(each);
		}
		if (!left.remove((Integer) parent)) {
			left.add(parent);
		}
		ret.parents[child] = left.stream().mapToInt(Integer::intValue).toArray();
		ret.tables[child] = ret.randomTable(child, random);
		return ret;
	}

	/** @return the same network with the tables that are expected if each column was counted: (count + 1) / (all + states) */
	RandomCase expectedFromCounts(double[][] counts) {
		RandomCase ret = copy();
		for (int i = 0; i < states.length; i++) {
			for (int column = 0; column < tables[i].length; column += states[i]) {
				double sum = states[i];
				for (int s = 0; s < states[i]; s++) {
					sum += counts[i][column + s];
				}
				for (int s = 0; s < states[i]; s++) {
					ret.tables[i][column + s] = (float) ((counts[i][column + s] + 1) / sum);
				}
			}
		}
		return ret;
	}

	RandomCase copy() {
		int[][] sameParents = new int[parents.length][];
		float[][] sameTables = new float[tables.length][];
		for (int i = 0; i < parents.length; i++) {
			sameParents[i] = parents[i].clone();
			sameTables[i] = tables[i].clone();
		}
		return new RandomCase(states.clone(), sameParents, sameTables);
	}

	/** What is known about a node. */
	static final class Evidence {
		/** The number of each state: 1 and 0 for a state or "not this state". For new probabilities, the numbers that the node must have. */
		final double[] numbers;
		final boolean isNewProbabilities;

		Evidence(double[] numbers, boolean isNewProbabilities) {
			this.numbers = numbers;
			this.isNewProbabilities = isNewProbabilities;
		}

		@Override
		public String toString() {
			return (isNewProbabilities ? "new " : "") + Arrays.toString(numbers);
		}
	}

	/** The right answer. */
	static final class Answer {
		/** The probability of each state of each node; null if the findings can't all be true. */
		double[][] probabilities;
		/** The probability of each combination, without dividing by their sum; {@link #stateOf} gives its states. */
		double[] joint;
		/** The probability of the findings. */
		double total;
		/** For likelihood weighting: how far a number from one sample is from the right one, squared and on average, for each state. */
		double[][] variance;
		/** The largest weight that a sample can have, divided by the average weight. */
		double largestWeight;
		/** How many samples are worth one unweighted one. */
		double samplesForOne;
	}

	/** @param evidence for each node, null where nothing is known */
	Answer answer(Evidence[] evidence) {
		int size = 1;
		for (int each : states) {
			size *= each;
		}
		double[] joint = new double[size];
		double[] weight = new double[size]; // of a sample with this combination, in likelihood weighting
		int[] state = new int[states.length];
		double total = 0;
		double largest = 0;
		double squares = 0;
		for (int c = 0; c < size; c++) {
			decode(c, state);
			double probability = 1;
			double w = 1;
			for (int i = 0; i < states.length; i++) {
				int column = 0;
				int step = states[i];
				for (int parent : parents[i]) {
					column += step * state[parent];
					step *= states[parent];
				}
				probability *= tables[i][column + state[i]];
				if (evidence[i] != null && !evidence[i].isNewProbabilities) {
					probability *= evidence[i].numbers[state[i]];
					double sum = 0;
					for (int s = 0; s < states[i]; s++) {
						sum += tables[i][column + s] * evidence[i].numbers[s];
					}
					w *= sum;
				}
			}
			joint[c] = probability;
			weight[c] = w;
			total += probability;
			squares += probability * w;
			largest = probability > 0 ? Math.max(largest, w) : largest;
		}
		Answer ret = new Answer();
		ret.total = total;
		if (total == 0) {
			return ret;
		}
		if (!fit(joint, evidence)) {
			ret.total = 0;
			return ret;
		}
		ret.joint = joint;
		ret.probabilities = sums(joint);
		ret.largestWeight = largest / total;
		ret.samplesForOne = squares / (total * total);
		ret.variance = new double[states.length][];
		for (int i = 0; i < states.length; i++) {
			ret.variance[i] = new double[states[i]];
		}
		for (int c = 0; c < size; c++) {
			decode(c, state);
			for (int i = 0; i < states.length; i++) {
				for (int s = 0; s < states[i]; s++) {
					double distance = (state[i] == s ? 1 : 0) - ret.probabilities[i][s];
					ret.variance[i][s] += joint[c] * weight[c] * distance * distance / (total * total);
				}
			}
		}
		return ret;
	}

	/** Changes the joint table as little as possible, until each node with new probabilities has them. @return false if none fits */
	private boolean fit(double[] joint, Evidence[] evidence) {
		boolean isAny = false;
		for (Evidence each : evidence) {
			isAny |= each != null && each.isNewProbabilities;
		}
		int[] state = new int[states.length];
		for (int round = 0; isAny && round < 2000; round++) {
			double miss = 0;
			for (int i = 0; i < states.length; i++) {
				if (evidence[i] == null || !evidence[i].isNewProbabilities) {
					continue;
				}
				double[] now = sums(joint)[i];
				for (int s = 0; s < states[i]; s++) {
					if (Double.isNaN(now[s]) || now[s] == 0 && evidence[i].numbers[s] > 0) {
						return false;
					}
					miss = Math.max(miss, Math.abs(now[s] - evidence[i].numbers[s]));
				}
				for (int c = 0; c < joint.length; c++) {
					decode(c, state);
					joint[c] *= now[state[i]] == 0 ? 0 : evidence[i].numbers[state[i]] / now[state[i]];
				}
			}
			if (miss < 1e-10) {
				return true;
			}
		}
		return !isAny;
	}

	private double[][] sums(double[] joint) {
		double[][] ret = new double[states.length][];
		for (int i = 0; i < states.length; i++) {
			ret[i] = new double[states[i]];
		}
		int[] state = new int[states.length];
		double total = 0;
		for (int c = 0; c < joint.length; c++) {
			decode(c, state);
			total += joint[c];
			for (int i = 0; i < states.length; i++) {
				ret[i][state[i]] += joint[c];
			}
		}
		for (double[] each : ret) {
			for (int s = 0; s < each.length; s++) {
				each[s] /= total;
			}
		}
		return ret;
	}

	private void decode(int combination, int[] state) {
		for (int i = 0; i < states.length; i++) {
			state[i] = combination % states[i];
			combination /= states[i];
		}
	}

	@Override
	public String toString() {
		StringBuilder ret = new StringBuilder();
		for (int i = 0; i < states.length; i++) {
			ret.append("  N").append(i).append(" | ").append(Arrays.toString(parents[i])).append(" = ").append(Arrays.toString(tables[i])).append('\n');
		}
		return ret.toString();
	}

	/** @return the state of each node in this combination */
	int[] stateOf(int combination) {
		int[] ret = new int[states.length];
		decode(combination, ret);
		return ret;
	}
}
