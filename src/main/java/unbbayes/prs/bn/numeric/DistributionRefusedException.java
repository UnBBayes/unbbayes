package unbbayes.prs.bn.numeric;

import java.text.MessageFormat;
import java.util.ResourceBundle;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.resources.UtilResources;

/**
 * An algorithm can't calculate a network, because the table of a node comes from a distribution (#3847). It would take the
 * table's steps for the node's real states, and its answer would look as good as any other.
 * <p>
 * The window, the assistant and the text mode ask {@link #check(Graph, IInferenceAlgorithm)} before they calculate. A
 * program that calls {@link IInferenceAlgorithm#run()} itself isn't stopped, and has to ask it first.
 */
public class DistributionRefusedException extends NumericModelException {

	private static final long serialVersionUID = 1L;

	private final String nodeName;

	private DistributionRefusedException(String message, String nodeName) {
		super(message);
		this.nodeName = nodeName;
	}

	/** @return a node whose table comes from a distribution */
	public String getNodeName() {
		return nodeName;
	}

	/**
	 * Changes nothing, whatever it finds.
	 * @param network what is to be calculated; may be null
	 * @param algorithm what is to calculate it; may be null
	 * @throws DistributionRefusedException if a table of the network comes from a distribution and the algorithm doesn't say
	 * that it {@linkplain IInferenceAlgorithm#canCalculateDistributions() can calculate} with that
	 */
	public static void check(Graph network, IInferenceAlgorithm algorithm) {
		if (network == null || algorithm == null || algorithm.canCalculateDistributions()) {
			return;
		}
		Node found = null;
		for (Node node : network.getNodes()) {
			NumericPart part = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
			if (part != null && part.isNumeric()) {
				found = node;
				break; // the number explains it better than a node with states below it
			}
			if (part != null && found == null) {
				found = node;
			}
		}
		if (found == null) {
			return;
		}
		ResourceBundle texts = ResourceController.newInstance().getBundle(UtilResources.class.getName());
		String name = algorithm.getName();
		boolean named = name != null && !name.trim().isEmpty();
		throw new DistributionRefusedException(MessageFormat.format(
				texts.getString(named ? "distributionRefused" : "distributionRefusedNoName"), name, found.getName(),
				texts.getString("junctionTreeAlgorithmName")), found.getName());
	}
}
