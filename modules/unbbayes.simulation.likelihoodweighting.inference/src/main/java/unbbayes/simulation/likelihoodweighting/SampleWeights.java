package unbbayes.simulation.likelihoodweighting;

import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.montecarlo.sampling.AMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.PluginTexts;
import unbbayes.util.extension.bn.inference.StatusNotice;

/**
 * What the likelihood weighting algorithms do when no sample agrees with the evidence (#4153). Every sample then has the
 * weight 0, and dividing by the sum of the weights gave NaN, without a message.
 * <p>
 * Likelihood weighting can't tell impossible evidence from evidence that is only too rare for the number of samples, so
 * there is one message for both, {@link #refusal()}. Nothing is left to show after it, see {@link #clearNumbers(Graph)}.
 */
public final class SampleWeights {

	private static final String PLUGIN = "unbbayes.simulation.likelihoodweighting.inference";

	private SampleWeights() {}

	/** @return whether at least one sample agrees with the evidence, so that there is an answer */
	public static boolean isAnyAboveZero(float[] weights) {
		for (float weight : weights) {
			if (weight > 0) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Adds up the weights of the samples by the state of one node. The sums are <code>double</code>: a <code>float</code> has about
	 * 7 digits, so with millions of samples each small weight was rounded when it was added (#4317).
	 * @param samples the states of the nodes in each sample
	 * @param node the place of the node in a sample
	 * @param weights the weight of each sample
	 * @param states how many states the node has
	 * @return the sum for each state, not normalized
	 */
	public static float[] addUp(byte[][] samples, int node, float[] weights, int states) {
		double[] sums = new double[states];
		for (int i = 0; i < samples.length; i++) {
			sums[samples[i][node]] += weights[i];
		}
		float[] ret = new float[states];
		for (int state = 0; state < states; state++) {
			ret[state] = (float) sums[state];
		}
		return ret;
	}

	/**
	 * Where the counting of {@link #rowsPerSample(float[], double)} starts for the file of one algorithm. It is drawn from the
	 * sampler's random numbers, so the same seed writes the same file, and it is kept until there are new samples.
	 */
	public static final class FileStart {
		/** the weights of the samples that {@link #start} was drawn for: each run has its own */
		private float[] weights;
		private double start;

		/** @return a number from 0 to below 1; 0.5 from a sampler that has no random numbers to give */
		public double of(Object sampler, float[] weights) {
			if (weights != this.weights) {
				start = sampler instanceof AMonteCarloSampling ? ((AMonteCarloSampling) sampler).getRandom().nextDouble() : 0.5;
				this.weights = weights;
			}
			return start;
		}
	}

	/**
	 * How often each sample goes into a file of samples, so that the file has one row for each sample that was drawn and each
	 * sample has, on average, as many rows as its weight says (#4350). The weights are added up, and a sample gets one row for
	 * each whole number that the sum passes, counted in rows. Rounding each weight by itself left out every sample below half of
	 * the average weight. With equal weights, each sample is written once.
	 * @param weights the weight of each sample, as drawn
	 * @param start where the counting starts, from 0 to below 1
	 * @return the number of rows of each sample; their sum is the number of samples
	 * @throws IllegalStateException {@link #refusal()} if all weights are 0
	 */
	public static int[] rowsPerSample(float[] weights, double start) {
		double total = 0;
		for (float weight : weights) {
			total += weight;
		}
		if (total == 0) {
			throw refusal();
		}
		int[] rows = new int[weights.length];
		double sum = 0;
		int written = 0;
		for (int i = 0; i < weights.length; i++) {
			sum += weights[i];
			// multiplied before it is divided, so that equal weights give whole numbers
			double passed = sum * weights.length / total;
			// the start is added to the fraction only: added to a large number, a start near 1 would round up to one row more
			int upTo = (int) passed + (passed - (int) passed + start >= 1 ? 1 : 0);
			if (i == weights.length - 1) {
				upTo = weights.length; // the sum is the total here, whatever the rounding says
			}
			rows[i] = upTo - written;
			written = upTo;
		}
		return rows;
	}

	/**
	 * Divides the numbers by their sum.
	 * @throws IllegalStateException {@link #refusal()} if their sum is 0. The numbers are unchanged then.
	 */
	public static void normalize(float[] numbers) {
		double total = 0;
		for (float number : numbers) {
			total += number;
		}
		if (total == 0) {
			throw refusal();
		}
		for (int i = 0; i < numbers.length; i++) {
			numbers[i] /= total;
		}
	}

	/** @return what tells the user, in the language of UnBBayes, that no sample agrees with the evidence */
	public static IllegalStateException refusal() {
		return new IllegalStateException(PluginTexts.text(SampleWeights.class.getClassLoader(), PLUGIN, "noSampleAgrees", "message",
				"No sample agrees with the evidence.", ResourceController.newInstance().getDefaultLocale()));
	}

	/**
	 * @param sampler after a sampling with this time limit
	 * @param limitMillis the time limit
	 * @param startMillis when the sampling started
	 * @return whether the time limit ended it. A sampler that can't say so is asked for the time it took
	 */
	public static boolean isTimeLimitReached(ILikelihoodWeightingSampling sampler, long limitMillis, long startMillis) {
		return sampler instanceof MatrixMonteCarloSampling ? ((MatrixMonteCarloSampling) sampler).isTimeLimitReached()
				: System.currentTimeMillis() - startMillis > limitMillis;
	}

	/**
	 * @param isTimeOver true if the time limit ended the sampling, false if a listener of the sampler did
	 * @param limitMillis the time limit
	 * @param drawn how many samples were drawn
	 * @param asked how many samples were asked for
	 * @return what tells the user, in the language of UnBBayes, that the sampling ended early (#4259); null if all samples were
	 *         drawn
	 */
	public static StatusNotice stoppedEarly(boolean isTimeOver, long limitMillis, long drawn, long asked) {
		if (drawn >= asked) {
			return null;
		}
		String text = isTimeOver
				? text("stoppedAtLimit", "Sampling stopped after {0} seconds, with {1} of {2} samples", seconds(limitMillis), drawn, asked)
				: text("stoppedEarly", "Sampling stopped early, with {0} of {1} samples", drawn, asked);
		return new StatusNotice(text, text("stoppedExplanation",
				"The numbers come from these samples, so they are less exact than you asked for."));
	}

	/** @return what tells the user, in the language of UnBBayes, that the time was over before there was a sample (#4259) */
	public static IllegalStateException noSampleInTime(long limitMillis) {
		return new IllegalStateException(text("noSampleInTime", "The time limit of {0} seconds was over before the first sample was "
				+ "complete, so there is no answer. Use another algorithm, such as the junction tree.", seconds(limitMillis)));
	}

	private static double seconds(long millis) {
		return millis / 1000.0;
	}

	/** @param numbers for the places in the text, with the separators of the language of UnBBayes */
	private static String text(String key, String fallback, Number... numbers) {
		Locale locale = ResourceController.newInstance().getDefaultLocale();
		String pattern = PluginTexts.text(SampleWeights.class.getClassLoader(), PLUGIN, key, "message", fallback, locale);
		Object[] written = Arrays.stream(numbers).map(NumberFormat.getInstance(locale)::format).toArray();
		return new MessageFormat(pattern, locale).format(written);
	}

	/**
	 * Sets every probability to 0, also those of the observed nodes, so that nobody takes the numbers of an earlier answer for
	 * this one. The findings stay entered.
	 * @param before gets the numbers that each node had, for {@link #restoreFindings(Graph, Map)}. Those of a node that has none
	 *            now, because of an earlier refusal, stay
	 */
	public static void clearNumbers(Graph network, Map<Node, float[]> before) {
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable) {
				TreeVariable variable = (TreeVariable) node;
				if (!isCleared(variable)) {
					float[] numbers = new float[variable.getStatesSize()];
					for (int state = 0; state < numbers.length; state++) {
						numbers[state] = variable.getMarginalAt(state);
					}
					before.put(node, numbers);
				}
				variable.initMarginalList();
			}
		}
	}

	/**
	 * To call before sampling: the observed nodes that {@link #clearNumbers(Graph, Map)} left without numbers get some again,
	 * because the algorithms calculate only the other nodes. A finding on a state shows as 1 and 0. A node with an uncertain
	 * finding shows what it did before the refusal, as it does when nothing was refused.
	 */
	public static void restoreFindings(Graph network, Map<Node, float[]> before) {
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable) {
				TreeVariable variable = (TreeVariable) node;
				if (!variable.hasEvidence() || !isCleared(variable)) {
					continue;
				}
				if (!variable.hasLikelihood()) {
					variable.addFinding(variable.getEvidence(), variable.isNegativeFinding());
				} else if (before.containsKey(node) && before.get(node).length == variable.getStatesSize()) {
					variable.initMarginalList();
					variable.setMarginalProbabilities(before.get(node));
				}
			}
		}
	}

	private static boolean isCleared(TreeVariable variable) {
		for (int state = 0; state < variable.getStatesSize(); state++) {
			if (variable.getMarginalAt(state) != 0) {
				return false;
			}
		}
		return true;
	}
}
