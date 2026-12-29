import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;
import unbbayes.util.extension.bn.inference.ICIFactorizationJunctionTreeAlgorithm;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;
import unbbayes.util.extension.bn.inference.WeightedAverageCPTConverter;

/**
 * The plug-in <i>NoisyMax</i> (#4275): the tables that it fills, and its own junction tree. The right tables are calculated here from the
 * definition. Not tried: <i>Noisy-ADD</i> and <i>Noisy OR+/OR-</i>.
 */
final class NoisyMethods {

	private NoisyMethods() {
	}

	/** What a filled table means. Each parent gives a state of its own, by chance; the function makes the node's state from them. */
	enum Function {
		MAX, MIN, XOR, AVERAGE
	}

	/** The weight of a parent in {@link Function#AVERAGE}. */
	private static float weight(int parent) {
		return 1 + parent % 3;
	}

	/**
	 * @param table the numbers for each parent are in the columns where all other parents have their first state
	 * @return the whole table. A parent in its first state gives the first state for certain
	 */
	private static float[] filled(RandomCase of, int node, float[] table, Function function) {
		int states = of.states[node];
		int[] parents = of.parents[node];
		float[] ret = new float[table.length];
		for (int column = 0; column < table.length; column += states) {
			double[][] each = new double[parents.length][states]; // the state that each parent gives
			int rest = column / states;
			int step = states;
			for (int p = 0; p < parents.length; p++) {
				int state = rest % of.states[parents[p]];
				for (int s = 0; s < states; s++) {
					each[p][s] = state == 0 ? s == 0 ? 1 : 0 : table[step * state + s];
				}
				rest /= of.states[parents[p]];
				step *= of.states[parents[p]];
			}
			double weights = 0;
			for (int parent : parents) {
				weights += weight(parent);
			}
			for (int s = 0; s < states; s++) {
				double number = 0;
				if (function == Function.MAX) {
					number = product(each, 0, s) - product(each, 0, s - 1);
				} else if (function == Function.MIN) {
					number = product(each, s, states - 1) - product(each, s + 1, states - 1);
				} else if (function == Function.XOR) {
					double difference = 1; // the probability of an even number of parents that give something, less that of an odd one
					for (double[] numbers : each) {
						difference *= 2 * numbers[0] - 1;
					}
					number = s == 0 ? (1 + difference) / 2 : s == 1 ? (1 - difference) / 2 : 0;
				} else {
					for (int p = 0; p < parents.length; p++) {
						number += each[p][s] * weight(parents[p]) / weights;
					}
				}
				ret[column + s] = (float) Math.max(0, number);
			}
		}
		return ret;
	}

	/** @return the probability that every parent gives a state from first to last */
	private static double product(double[][] each, int first, int last) {
		double ret = 1;
		for (double[] numbers : each) {
			double sum = 0;
			for (int s = first; s <= last; s++) {
				sum += numbers[s];
			}
			ret *= sum;
		}
		return ret;
	}

	/** The plug-in's junction tree. It takes a Noisy-MAX table of three or more parents apart, and puts it together for the edit mode. */
	static final class JunctionTree extends JunctionTreeMethod {

		/** Less than the plug-in's limit of 0.00005, up to which a table counts as Noisy-MAX. */
		private static final float LITTLE = 0.00003f;
		private final boolean isAlmost;

		/** @param isAlmost all parents in their first state give the last state with a very small probability, so it isn't quite Noisy-MAX */
		JunctionTree(boolean isAlmost) {
			super(isAlmost ? "noisy-max-junction-tree-almost" : "noisy-max-junction-tree");
			this.isAlmost = isAlmost;
		}

		/** The same network with Noisy-MAX tables. One node in four keeps its table, so that a table also changes from one to the other. */
		@Override
		public RandomCase expected(RandomCase of) {
			RandomCase ret = of.copy();
			for (int i = 0; i < of.states.length; i++) {
				if (of.parents[i].length >= 2 && (int) (of.tables[i][0] * 10000) % 4 != 0) {
					ret.tables[i] = filled(of, i, of.tables[i], Function.MAX);
					if (isAlmost) {
						ret.tables[i][0] = 1 - LITTLE;
						ret.tables[i][of.states[i] - 1] = LITTLE;
					}
				}
			}
			return ret;
		}

		@Override
		public void open(RandomCase newCase, Random newRandom) throws Exception {
			super.open(expected(newCase), newRandom);
		}

		@Override
		protected void compile() throws Exception {
			algorithm = new ICIFactorizationJunctionTreeAlgorithm();
			algorithm.setNetwork(network);
			algorithm.run();
		}

		/** The window puts the network together when it shows the edit mode. */
		private void edit() {
			((ICIFactorizationJunctionTreeAlgorithm) algorithm).defactorize();
		}

		/** Edits, compiles, goes back to the edit mode without a change, and compiles again. */
		@Override
		public void change(RandomCase to) throws Exception {
			edit();
			super.change(expected(to));
			edit();
			compileAgain();
		}
	}

	/** The tables that the plug-in fills. They are compared number by number; nothing is compiled. */
	static final class Table extends UnBBayesMethod {

		private final Function function;

		Table(Function function) {
			super("noisy-" + function.name().toLowerCase(java.util.Locale.ROOT) + "-table");
			this.function = function;
		}

		@Override
		public boolean takes(Kind kind) {
			return false;
		}

		@Override
		public boolean has(Situation situation) {
			return situation == Situation.NOTHING || situation == Situation.TABLE || situation == Situation.ARC;
		}

		@Override
		protected void compile() throws Exception {
			Map<String, Float> weights = new HashMap<>();
			for (int i = 0; i < of.states.length; i++) {
				weights.put("N" + i, weight(i));
			}
			for (int i = 0; i < of.states.length; i++) {
				if (of.parents[i].length >= 2) { // the window needs two parents for it
					fill(i); // the plug-in may have replaced the numbers of the parents
					(function == Function.AVERAGE ? new WeightedAverageCPTConverter(weights) : new SimpleICICPTConverter(Distribution.valueOf("NOISY_" + function)))
							.forceCPTToIndependenceCausalInfluence(node(i).getProbabilityFunction());
				}
			}
		}

		@Override
		protected void compileAgain() throws Exception {
			compile();
		}

		@Override
		public void clear() {
			// there are no findings
		}

		/** For each node its table, in place of the probabilities of its states. */
		@Override
		public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
			RandomCase.Answer ret = new RandomCase.Answer();
			ret.total = 1;
			ret.probabilities = new double[now.states.length][];
			for (int i = 0; i < now.states.length; i++) {
				float[] table = now.parents[i].length >= 2 ? filled(now, i, now.tables[i], function) : now.tables[i];
				ret.probabilities[i] = new double[table.length];
				for (int cell = 0; cell < table.length; cell++) {
					ret.probabilities[i][cell] = table[cell];
				}
			}
			return ret;
		}

		@Override
		public Shown calculate(long samples) {
			double[][] ret = new double[of.states.length][];
			for (int i = 0; i < ret.length; i++) {
				PotentialTable table = node(i).getProbabilityFunction();
				ret[i] = new double[of.tables[i].length];
				int[] coordinate = new int[of.parents[i].length + 1];
				for (int cell = 0; cell < ret[i].length; cell++) {
					int rest = cell;
					coordinate[table.indexOfVariable(variable(i))] = rest % of.states[i];
					rest /= of.states[i];
					for (int parent : of.parents[i]) {
						coordinate[table.indexOfVariable(variable(parent))] = rest % of.states[parent];
						rest /= of.states[parent];
					}
					ret[i][cell] = table.getValue(coordinate);
				}
			}
			return new Shown(ret, null, 0);
		}
	}
}
