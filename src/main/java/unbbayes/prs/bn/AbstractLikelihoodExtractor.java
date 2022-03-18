package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.cpt.IArbitraryConditionalProbabilityExtractor;
import unbbayes.prs.bn.cpt.impl.InCliqueConditionalProbabilityExtractor;
import unbbayes.util.Debug;

public abstract class AbstractLikelihoodExtractor
		implements ILikelihoodExtractor {

	private IArbitraryConditionalProbabilityExtractor conditionalProbabilityExtractor =
			// true: use multiple cliques if querying out-of-clique cond.prob.
			InCliqueConditionalProbabilityExtractor.newInstance(true);

	/**
	 * Overwrite this method if you want
	 * {@link #extractLikelihoodRatio(Graph, INode)} to obtain current
	 * probability in a different manner
	 * 
	 * @param graph
	 *            : graph containing node
	 * @param node
	 *            : node containing the likelihood
	 * @return : the current probability values. If this is not a conditional
	 *         soft evidence, then the value is built based on
	 *         {@link TreeVariable#getMarginalAt(int)}. Note that this value
	 *         will be used to fill the first row in a virtual node's CPT, so
	 *         the size of this return value is: - if this is an unconditional
	 *         evidence, then node.getStatesSize() - if this is a conditional
	 *         evidence, then it is the productory of the quantity of states of
	 *         all nodes (i.e. node.stateSize() *
	 *         node.getLikelihoodParents().get(0).stateSize() *
	 *         node.getLikelihoodParents().get(1).stateSize() * ...). It will
	 *         return null if {@link #getConditionalProbabilityExtractor()}
	 *         could not be used to build the current conditional probability
	 *         distribution.
	 * @see #extractLikelihoodParents(Graph, INode) : this is called in order to
	 *      get node.getLikelihoodParents().
	 */
	protected float[] getCurrentProbability(Graph graph, TreeVariable node) {
		float[] ret = null; // value to return

		if (node.getLikelihoodParents() == null
				|| node.getLikelihoodParents().isEmpty()) {
			ret = new float[node.getStatesSize()];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = node.getMarginalAt(i);
			}
		} else {
			IProbabilityFunction table = this
					.getConditionalProbabilityExtractor()
					.buildCondicionalProbability(node,
							this.extractLikelihoodParents(graph, node), graph,
							null);
			if (table instanceof PotentialTable) {
				PotentialTable potTable = (PotentialTable) table;
				ret = new float[potTable.tableSize()];
				for (int i = 0; i < ret.length; i++) {
					ret[i] = potTable.getValue(i);
				}
			}
		}

		return ret;
	}

	@Override
	public List<INode> extractLikelihoodParents(Graph graph, INode node) {
		List<INode> ret = null;
		try {
			ret = new ArrayList<>(
					((TreeVariable) node).getLikelihoodParents());
		} catch (ClassCastException e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		if (ret == null) {
			// return empty modifiable list instead of null
			ret = new ArrayList<>();
		}
		return ret;
	}

	/**
	 * This object is used in
	 * {@link #getCurrentProbability(int, Graph, TreeVariable)} in order to
	 * obtain what is the current probability distribution of the network, so
	 * that a ratio can be calculated between the current values and desired
	 * values.
	 * 
	 * @param conditionalProbabilityExtractor
	 *            the conditionalProbabilityExtractor to set
	 */
	public void setConditionalProbabilityExtractor(
			IArbitraryConditionalProbabilityExtractor conditionalProbabilityExtractor) {
		this.conditionalProbabilityExtractor = conditionalProbabilityExtractor;
	}

	/**
	 * This object is used in
	 * {@link #getCurrentProbability(int, Graph, TreeVariable)} in order to
	 * obtain what is the current probability distribution of the network, so
	 * that a ratio can be calculated between the current values and desired
	 * values.
	 * 
	 * @return the conditionalProbabilityExtractor
	 */
	public IArbitraryConditionalProbabilityExtractor getConditionalProbabilityExtractor() {
		return conditionalProbabilityExtractor;
	}

}