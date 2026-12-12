package unbbayes.util.extension.bn.inference;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * This is an extension to {@link SimpleICICPTConverter} to support
 * distributions with probabilistic independence of causal influence, namely the
 * noisy-adder (i.e., average).
 * 
 * @author cardialfly
 */
public class WeightedAverageCPTConverter extends SimpleICICPTConverter {

	private Map<String, Float> weights = new HashMap<String, Float>();

	/**
	 * Default constructor.
	 */
	public WeightedAverageCPTConverter() {
		try {
			setSupportedDistributions(Collections.<Distribution>emptyList());
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to set supported distributions to empty list.", e);
		}
		try {
			setUseSuperclassNoisyMax(false);
		} catch (Exception e) {
			Debug.println(getClass(), "Could not disable flag 'useSuperclassNoisyMax'", e);
		}
	}

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param weights
	 */
	public WeightedAverageCPTConverter(Map<String, Float> weights) {
		this();
		this.weights = weights;
	}

	/**
	 * @return this is a map from parent's name to the weight to consider in the
	 *         weighted average. By default, they are 1 if not specified.
	 */
	public Map<String, Float> getWeights() {
		if (weights == null) {
			weights = new HashMap<String, Float>();
		}
		return weights;
	}

	/**
	 * @param weights : this is a map from parent's name to the weight to consider
	 *                in the weighted average. By default, they are 1 if not
	 *                specified.
	 */
	public void setWeights(Map<String, Float> weights) {
		this.weights = weights;
	}

	/**
	 * Disabled because it is not used.
	 */
	@Override
	public Distribution getDistributionType() {
		return null;
	}

	/**
	 * Disabled because it is not used.
	 */
	@Override
	public void setDistributionType(Distribution distributionType) {
		throw new UnsupportedOperationException("Distribution type cannot be changed in this class.");
	}

	/**
	 * Disabled because it is not used.
	 */
	@Override
	public boolean isUseSuperclassNoisyMax() {
		return false;
	}

	/**
	 * Disabled because it is not used.
	 */
	@Override
	public void setUseSuperclassNoisyMax(boolean useSuperclassNoisyMax) {
		if (useSuperclassNoisyMax == true) {
			throw new UnsupportedOperationException("This configuration cannot be changed in this class.");
		}
		super.setUseSuperclassNoisyMax(useSuperclassNoisyMax);
	}

	/**
	 * Disabled because it is not used.
	 */
	@Override
	public synchronized List<Distribution> getSupportedDistributions() {
		return Collections.emptyList();
	}

//	/**
//	 * Builds a weighted average model node instead of deterministic min/max/xor:
//	 * 
//	 * <pre>
//	 * P(M = m | L1,...,LN) = SUM_i[wi * I(Li = m)] / SUM_j[wj]
//	 * 	I(Li = m) = 1 if Li = m, and  
//	 * 	I(Li = m) = 0 if Li != m.
//	 * </pre>
//	 */
//	@Override
//	protected ProbabilisticNode buildModelNode(INode ownerNode, List<INode> leakNodes) {
//
//		// model node (weighted average) has same states of owner node
//		ProbabilisticNode modelNode = new ProbabilisticNode();
//		modelNode.setName("M");
//		modelNode.removeAllStates();
//		// add state until number of states is the same
//		for (int i = 0; i < Integer.MAX_VALUE; i++) {
//			if (modelNode.getStatesSize() >= ownerNode.getStatesSize()) {
//				break;
//			}
//			modelNode.appendState("i");
//		}
//
//		// initialize model table
//		PotentialTable modelTable = modelNode.getProbabilityFunction();
//		if (modelTable.getVariablesSize() < 1) {
//			modelTable.addVariable(modelNode);
//		}
//		for (INode leakNode : leakNodes) {
//			modelTable.addVariable(leakNode);
//		}
//
//		fillModelTable(modelNode);
//
//		return modelNode;
//	}

	/**
	 * Builds a weighted average model node instead of deterministic min/max/xor:
	 * 
	 * <pre>
	 * P(M = m | L1,...,LN) = SUM_i[wi * I(Li = m)] / SUM_j[wj]
	 * 	I(Li = m) = 1 if Li = m, and  
	 * 	I(Li = m) = 0 if Li != m.
	 * </pre>
	 */
	@Override
	protected void fillModelTable(ProbabilisticNode modelNode) {
		
		PotentialTable modelTable = modelNode.getProbabilityFunction();

		// extract the weights
		Map<String, Float> weights = getWeights();
		if (weights == null) {
			weights = Collections.emptyMap();
		}

		// Calculate the denominator SUM_j[wj]
		// of P(M = m | L1,...,LN) = SUM_i[wi * I(Li = m)] / SUM_j[wj].
		double denominator = 0d;
		// iterate on the parent nodes (variable index >= 1)
		for (int varIndex = 1; varIndex < modelTable.variableCount(); varIndex++) {

			// extract the current Li
			INode leak = modelTable.getVariableAt(varIndex);
			if (leak.getParentNodes() == null || leak.getParentNodes().size() != 1) {
				throw new RuntimeException("Leak node " + leak + " should have only 1 parent.");
			}

			// the parent node holding the weight is the parent of this leak
			INode parent = leak.getParentNodes().get(0);

			// extract the weight of the current node (get it by name)
			Float weight = weights.get(parent.getName());

			// use default weight if no valid weight was found
			if (weight == null || weight < 0) {
				weight = 1f;
			}

			// denominator is just the sum of all weights
			denominator += weight;
		}

		// fill value of cells: P(M = m | L1,...,LN) = SUM_i[wi * I(Li = m)] / SUM_j[wj]
		// = SUM_i[ wi * I(Li = m) / SUM_j[wj] ]
		for (int cellIndex = 0; cellIndex < modelTable.tableSize(); cellIndex++) {

			// the states of current cell
			int[] statesModelTable = modelTable.getMultidimensionalCoord(cellIndex);

			// calculate SUM_i[wi * I(Li = m) / SUM_j[wj]]
			double sum = 0d;
			// iterate on the parent nodes (variable index >= 1)
			for (int varIndex = 1; varIndex < modelTable.variableCount(); varIndex++) {

				// extract the current Li
				INode leak = modelTable.getVariableAt(varIndex);
				// no need to check number of parents 
				// because it was already checked when calculating the denominator

				// the parent node holding the weight is the parent of this leak
				// extract the weight of the current node (get it by name)
				Float weight = weights.get(leak.getParentNodes().get(0).getName());

				// use default weight if no valid weight was found
				if (weight == null || weight < 0) {
					weight = 1f;
				}

				// check if current state of current parent match with state of child
				// i.e., check if I(Li = m) = 1 or I(Li = m) = 0.
				// Note: the child is in index 0.
				if (statesModelTable[0] == statesModelTable[varIndex]) {
					// We have I(Li = m) = 1.
					// Add wi * I(Li = m) to the sum.
					// Already divide with denominator because
					// P(M = m | L1,...,LN) = SUM_i[ wi * I(Li = m) / denominator ]
					sum += weight / denominator;
				} // else I(Li = m) = 0, so no need to add to sum.
			} // end of estimation of SUM_i[wi * I(Li = m)]

			modelTable.setValue(cellIndex, (float) sum);

		} // end of fill cells of model table
		
	}
	
	

}
