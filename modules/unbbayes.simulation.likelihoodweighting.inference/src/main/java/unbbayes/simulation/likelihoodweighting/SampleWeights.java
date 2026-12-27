package unbbayes.simulation.likelihoodweighting;

import java.util.Map;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.PluginTexts;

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
