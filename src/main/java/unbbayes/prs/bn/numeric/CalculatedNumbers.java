package unbbayes.prs.bn.numeric;

import java.util.Collections;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * What is believed about the numbers of a network that is compiled already, such as the one of a window. It reads the beliefs from
 * the network's own junction tree, so nothing is calculated a second time, and it changes nothing there.
 * <p>
 * Make it once after each compilation, and ask for a {@link #summary} after each propagation. The findings are the ones in the
 * network: states of its nodes, and the nodes that a propagation adds for likelihood evidence. For a value or a range of a number
 * use {@link NumericEvidence}, which calculates on a copy.
 */
public final class CalculatedNumbers {

	private final NumericEvidence prepared;

	private CalculatedNumbers(ProbabilisticNetwork network) {
		this.prepared = NumericEvidence.of(network, Collections.<ProbabilisticNode, NumericFinding>emptyMap());
	}

	/**
	 * @param network its calculated tables are up to date
	 * @throws NumericModelException if the network has a type of node that this can't be used with
	 */
	public static CalculatedNumbers of(ProbabilisticNetwork network) {
		return new CalculatedNumbers(network);
	}

	/**
	 * @param node a number that was in the network when this was made
	 * @return what is believed about it now, also inside its bins; it stays the same when the network is calculated again
	 * @throws NumericModelException if there is no junction tree, or no answer because the findings are impossible
	 */
	public NumericSummary summary(ProbabilisticNode node) {
		if (prepared.copyOf(node) == null || node.getNumericPart() == null || !node.getNumericPart().isNumeric()) {
			throw new NumericModelException(node.getName() + ": it isn't a number of this network.");
		}
		return prepared.summaryInNetwork(node);
	}
}
