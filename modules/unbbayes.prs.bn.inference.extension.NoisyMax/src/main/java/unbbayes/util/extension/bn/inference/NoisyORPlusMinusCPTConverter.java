package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * This is an extension to {@link SimpleICICPTConverter} to support
 * distributions with probabilistic independence of causal influence, namely the
 * Noisy OR+/OR- distribution specified in
 * <a href="http://d-scholarship.pitt.edu/6542/"> Adam Zagorecki's doctoral
 * thesis: "Local Probability Distributions in Bayesian Networks: Knowledge
 * Elicitation and Inference". </a>
 * 
 * @author cardialfly
 */
public class NoisyORPlusMinusCPTConverter extends SimpleICICPTConverter {

	private Collection<INode> negativeInfluenceNodes = new HashSet<INode>();
	private float negativeInfluenceWeight = .5f;

	/**
	 * Default constructor.
	 * 
	 * @see #setNegativeInfluenceNodes(Collection)
	 */
	public NoisyORPlusMinusCPTConverter() {
		// disable some configurations in the superclass
		try {
			setSupportedDistributions(Collections.<Distribution>singletonList(Distribution.NOISY_MAX));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to set supported distributions to NOISY_MAX.", e);
		}
		try {
			setDistributionType(Distribution.NOISY_MAX);
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to set distribution type to NOISY_MAX.", e);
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
	 * @param negativeInfluenceNodes  : nodes that influences negatively to the
	 *                                noisy-OR.
	 * @param negativeInfluenceWeight : weight between [0,1] of negative influence.
	 *                                Use default = 0.5.
	 * 
	 * @see #setNegativeInfluenceNodes(Collection)
	 * @see #getNegativeInfluenceNodes()
	 */
	public NoisyORPlusMinusCPTConverter(Collection<INode> negativeInfluenceNodes, float negativeInfluenceWeight) {
		this();
		this.negativeInfluenceNodes = negativeInfluenceNodes;
		this.negativeInfluenceWeight = negativeInfluenceWeight;
	}

	/**
	 * @return nodes that influences negatively to the noisy-OR. This collection
	 *         will be initialized with a {@link HashSet} if it was set to null.
	 */
	public synchronized Collection<INode> getNegativeInfluenceNodes() {
		if (negativeInfluenceNodes == null) {
			negativeInfluenceNodes = new HashSet<INode>();
		}
		return negativeInfluenceNodes;
	}

	/**
	 * @param negativeInfluenceNodes : nodes that influences negatively to the
	 *                               noisy-OR. This collection will be initialized
	 *                               with a {@link HashSet} if this is set to null.
	 */
	public synchronized void setNegativeInfluenceNodes(Collection<INode> negativeInfluenceNodes) {
		this.negativeInfluenceNodes = negativeInfluenceNodes;
	}

	/**
	 * It will return {@link Distribution#NOISY_MAX}.
	 */
	@Override
	public Distribution getDistributionType() {
		return Distribution.NOISY_MAX;
	}

	/**
	 * Only allow {@link Distribution#NOISY_MAX}
	 */
	@Override
	public void setDistributionType(Distribution distributionType) {
		if (!Distribution.NOISY_MAX.equals(distributionType)) {
			throw new UnsupportedOperationException("Distribution type cannot be changed in this class.");
		}
		super.setDistributionType(distributionType);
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
	 * Return a clone, so that the original is kept unchanged.
	 */
	@Override
	public synchronized List<Distribution> getSupportedDistributions() {
		return new ArrayList<ICIDistributionTypeHandler.Distribution>(super.getSupportedDistributions());
	}

	/**
	 * Builds the ICI table of the following model:
	 * 
	 * <pre>
	 * (Combination)<--(OR+)<--(Leak1+)<--(Parent1+)
	 *       ^           ^-----(Leak2+)<--(Parent2+)
	 *       |           .
	 *       |           .
	 *       |           .
	 *       |           ^-----(LeakN+)<--(ParentN+)
	 *       |
	 *       ----------(OR-)<--(Leak1-)<--(Parent1-)
	 *                   ^-----(Leak2-)<--(Parent2-)
	 *                   .
	 *                   .
	 *                   .
	 *                   ^-----(LeakM-)<--(ParentM-)
	 * </pre>
	 * 
	 * Whose (Leak+) are created in the same way of leak nodes of conventional
	 * Noisy-OR. <br/>
	 * <br/>
	 * On the other hand, (Leak-) are defined as:
	 * 
	 * <pre>
	 * P(Leak = present | Parent) = {p if Parent != 0; 1 if Parent = 0}
	 * </pre>
	 * 
	 * The (OR-) is the negated deterministic OR, that takes the value false only
	 * when all the causes are present.
	 */
	protected PotentialTable buildICITable(PotentialTable originalTable) {
		// ICI table is the same of original
		// if number of parents is smaller than 2
		if (originalTable == null
				// if table has 2 nodes, then table contain only the owner and 1 parent
				|| originalTable.getVariablesSize() <= 2) {
			return originalTable;
		}

		// extract owner of table
		INode ownerNode = originalTable.getVariableAt(0);
		if (ownerNode.getStatesSize() != 2) {
			throw new IllegalArgumentException(
					"Noisy OR+/OR- cannot be applied to non-boolean nodes. Node = " + ownerNode);
		}

		// prepare the nodes that were tagged as having negative influence
		Collection<INode> negativeInfluenceNodes = getNegativeInfluenceNodes();
		if (negativeInfluenceNodes == null) {
			negativeInfluenceNodes = Collections.emptySet();
		}

		// build the leak nodes (direct children of the parents in the ICI BN structure)
		List<INode> leakNodesPositive = new ArrayList<INode>();
		List<INode> leakNodesNegative = new ArrayList<INode>();
		for (int varIndex = 1; varIndex < originalTable.variableCount(); varIndex++) {
			INode leakNode = buildLeakNode(originalTable.getVariableAt(varIndex), originalTable.getVariableAt(0));
			if (negativeInfluenceNodes.contains(leakNode.getParentNodes().get(0))) {
				// add to leak nodes with negative influence
				leakNodesNegative.add(leakNode);
			} else {
				// add to leak nodes with normal (positive) influence
				leakNodesPositive.add(leakNode);
			}
		}

		// model node (deterministic or) has same states of owner node
		ProbabilisticNode modelNodePositive = buildModelNode(ownerNode, leakNodesPositive);
		ProbabilisticNode modelNodeNegative = buildModelNode(ownerNode, leakNodesNegative);
		if (modelNodePositive == null && modelNodeNegative == null) {
			throw new RuntimeException("OR+ and OR- nodes could not be generated. Owner node " + ownerNode + " has "
					+ ownerNode.getParentNodes().size() + " parents.");
		}

		// the combination node is equivalent to the OR+ if there's no OR-
		ProbabilisticNode combinationNode = modelNodePositive;
		if (modelNodePositive == null) {
			// the combination node is equivalent to the OR- if there's no OR+
			combinationNode = modelNodeNegative;
		} else if (modelNodeNegative != null) {
			// build the probabilistic combination node
			combinationNode = buildCombinationNode(modelNodePositive, modelNodeNegative, ownerNode);
		}

		// create a table that will join the model table and leak tables
		ProbabilisticTable joinedTable = new ProbabilisticTable();
		// the joined table shall contain the combination node
		joinedTable.addVariable(combinationNode);
		// the joined table shall contain the model nodes
		if (modelNodePositive != null && modelNodeNegative != null) {
			joinedTable.addVariable(modelNodePositive);
			joinedTable.addVariable(modelNodeNegative);
		}
		// the joined table shall contain the leak nodes too
		for (INode leak : leakNodesPositive) {
			joinedTable.addVariable(leak);
		}
		for (INode leak : leakNodesNegative) {
			joinedTable.addVariable(leak);
		}
		// the joined table shall contain the original parent nodes too
		for (int varIndex = 1; varIndex < originalTable.variableCount(); varIndex++) {
			INode parent = originalTable.getVariableAt(varIndex);
			if (parent.getStatesSize() != 2) {
				throw new IllegalArgumentException(
						"Noisy OR+/OR- cannot be applied to non-boolean nodes. Node = " + parent);
			}
			joinedTable.addVariable(parent);
		}

		// initialize with null value of multiplication
		joinedTable.fillTable(1f);

		// joined table is the product of tables
		joinedTable.opTab(combinationNode.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		if (modelNodePositive != null && modelNodeNegative != null) {
			joinedTable.opTab(modelNodePositive.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
			joinedTable.opTab(modelNodeNegative.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}
		for (INode leak : leakNodesPositive) {
			joinedTable.opTab(((ProbabilisticNode) leak).getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}
		for (INode leak : leakNodesNegative) {
			joinedTable.opTab(((ProbabilisticNode) leak).getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}

		// marginalize out the leak nodes and model nodes
		// (to obtain table with only combination node and parents)
		if (modelNodePositive != null && modelNodeNegative != null) {
			joinedTable.removeVariable(modelNodePositive);
			joinedTable.removeVariable(modelNodeNegative);
		}
		for (INode leak : leakNodesPositive) {
			joinedTable.removeVariable(leak);
		}
		for (INode leak : leakNodesNegative) {
			joinedTable.removeVariable(leak);
		}

		// normalize table
		joinedTable.normalize();

		// normalize by model node to get P(model | parents)
		new NormalizeTableFunction().applyFunction(joinedTable);

		// just to make sure the name of table owner matches with original
		joinedTable.getVariableAt(0).setName(ownerNode.getName());

		// the resulting table is equivalent to P(owner | parents)
		return joinedTable;
	}

	/**
	 * Builds a node that combines the OR+ and OR- nodes. The combination node has
	 * the following property:
	 * <ol>
	 * <li>If all positive causes are absent, the output is guaranteed to be in the
	 * state false.</li>
	 * <li>If all negative causes are absent and there is at least one positive
	 * influence present, the output is guaranteed to be true.</li>
	 * <li>if positive and negative causes are present, the output is defined by the
	 * user with {@link #getNegativeInfluenceWeight()}.</li>
	 * </ol>
	 * 
	 * An example of this CPT is:
	 * 
	 * <pre>
	 * ----------------------------------------------
	 * |  OR-  | false | false | true  |   true     |
	 * |  OR+  | false | true  | false |   true     |
	 * ----------------------------------------------
	 * | false |   1   |   0   |   1   | 1 - weight |
	 * | true  |   0   |   1   |   0   |   weight   |
	 * ----------------------------------------------
	 * </pre>
	 * 
	 * @param positiveNode: the OR+ node (simple boolean OR of positive influence
	 *                      nodes).
	 * @param negativeNode: the OR- node (negated boolean OR of negative influence
	 *                      nodes).
	 * @param ownerNode:    just a reference to the original owner of the noisy
	 *                      OR+/OR- node.
	 * 
	 * @return the combination node.
	 * 
	 * @see #getNegativeInfluenceWeight()
	 * @see #buildModelNode(INode, List)
	 * @see #buildICITable(PotentialTable)
	 */
	protected ProbabilisticNode buildCombinationNode(ProbabilisticNode positiveNode, ProbabilisticNode negativeNode,
			INode ownerNode) {

		// basic assertion
		if (ownerNode == null || ownerNode.getStatesSize() != 2) {
			throw new IllegalArgumentException("Invalid (non-boolean) owner node found: " + ownerNode);
		}
		if (positiveNode == null || positiveNode.getStatesSize() != 2) {
			throw new IllegalArgumentException("Invalid (non-boolean) 'OR+' found: " + positiveNode);
		}
		if (negativeNode == null || negativeNode.getStatesSize() != 2) {
			throw new IllegalArgumentException("Invalid (non-boolean) 'OR-' node found: " + negativeNode);
		}

		// combination node has same states of owner node
		ProbabilisticNode combinationNode = new ProbabilisticNode();
		combinationNode.setName("Combination_OR");
		combinationNode.removeAllStates();
		// add state until number of states is the same
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (combinationNode.getStatesSize() >= ownerNode.getStatesSize()) {
				break;
			}
			combinationNode.appendState("" + i);
		}

		// build model potential table
		PotentialTable combinationTable = combinationNode.getProbabilityFunction();
		if (combinationTable.getVariablesSize() < 1) {
			combinationTable.addVariable(combinationNode);
		}
		combinationTable.addVariable(positiveNode);
		combinationTable.addVariable(negativeNode);

		// a table with 3 boolean nodes must have size 2*2*2 = 8
		if (combinationTable.tableSize() != 8) {
			throw new RuntimeException("Generated a CPT of combination node " + combinationNode + " of " + positiveNode
					+ " and " + negativeNode);
		}

		// prepare the weight
		float weight = getNegativeInfluenceWeight();
		// make sure weight is between [0,1]
		if (weight < 0f) {
			weight = 0f;
		} else if (weight > 1f) {
			weight = 1f;
		}

		/**
		 * Fill value of cells:
		 * 
		 * <pre>
		 * ----------------------------------------------
		 * |  OR-  | false | false | true  |   true     |
		 * |  OR+  | false | true  | false |   true     |
		 * ----------------------------------------------
		 * | false |   1   |   0   |   1   | 1 - weight |
		 * | true  |   0   |   1   |   0   |   weight   |
		 * ----------------------------------------------
		 * </pre>
		 */
		// P(Comb = false | OR+ = false, OR- = false) = 1
		combinationTable.setValue(0, 1f);
		// P(Comb = true | OR+ = false, OR- = false) = 0
		combinationTable.setValue(1, 0f);
		// P(Comb = false | OR+ = true , OR- = false) = 0
		combinationTable.setValue(2, 0f);
		// P(Comb = true | OR+ = true , OR- = false) = 1
		combinationTable.setValue(3, 1f);
		// P(Comb = false | OR+ = false, OR- = true ) = 1
		combinationTable.setValue(4, 1f);
		// P(Comb = true | OR+ = false, OR- = true ) = 0
		combinationTable.setValue(5, 0f);
		// P(Comb = false | OR+ = true , OR- = true ) = 1 - weight
		combinationTable.setValue(6, 1f - weight);
		// P(Comb = true | OR+ = true , OR- = true ) = weight
		combinationTable.setValue(7, weight);

		return combinationNode;
	}

	/**
	 * Build a leak node of those with negative influence, or delegates to
	 * superclass for those with positive influence.
	 * 
	 * @see #getNegativeInfluenceNodes()
	 * @see #buildICITable(PotentialTable)
	 * @see #buildModelNode(INode, List)
	 */
	@Override
	protected INode buildLeakNode(INode parent, INode owner) {

		// basic assertions
		if (parent == null || parent.getStatesSize() != 2) {
			throw new IllegalArgumentException("Invalid (non-boolean) parent found: " + parent);
		}
		if (owner == null || owner.getStatesSize() != 2) {
			throw new IllegalArgumentException("Invalid (non-boolean) owner node found: " + owner);
		}

		// extract the collection of nodes with negative influence
		Collection<INode> negativeInfluenceNodes = getNegativeInfluenceNodes();
		if (negativeInfluenceNodes == null) {
			negativeInfluenceNodes = Collections.emptySet();
		}

		// reuse superclass' method
		INode leakNode = super.buildLeakNode(parent, owner);
		PotentialTable leakTable = ((ProbabilisticNode) leakNode).getProbabilityFunction();
		if (leakTable.tableSize() != 4) {
			// a table with 2 boolean nodes should have size = 2 * 2 = 4
			throw new IllegalArgumentException(
					"Invalid (non-boolean) potential table was generated. Owner = " + owner + ", parent = " + parent);
		}

		// check if parent has negative influence
		if (negativeInfluenceNodes.contains(parent)) {
			// if negative influence, invert 1st column
			// i.e., set P(L=true|Parent) = {p for Parent = true, 1 for Parent = false}.
			// we assume 1st state is false, 2nd state is true for all nodes.
			// Index 0: P(leak = false | Parent = false) = 0%
			leakTable.setValue(0, 0f);
			// Index 1: P(leak = true | Parent = false) = 100%
			leakTable.setValue(1, 1f);
		}

		return leakNode;
	}

	/**
	 * Build a boolean OR node for leak nodes with positive influence (OR+), or a
	 * negated boolean OR node for leak nodes with negative influence (OR-).
	 * 
	 * @see #getNegativeInfluenceNodes()
	 * @see #buildLeakNode(INode, INode)
	 * @see #buildModelNode(INode, List)
	 */
	@Override
	protected ProbabilisticNode buildModelNode(INode ownerNode, List<INode> leakNodes) {

		// basic assertions
		if (ownerNode == null || ownerNode.getStatesSize() != 2) {
			throw new IllegalArgumentException("Invalid (non-boolean) owner node found: " + ownerNode);
		}
		if (leakNodes == null) {
			leakNodes = Collections.emptyList();
		}

		// no need to create model node if there is no such node
		if (leakNodes.isEmpty()) {
			return null;
		}

		// extract the collection of nodes with negative influence
		Collection<INode> negativeInfluenceNodes = getNegativeInfluenceNodes();
		if (negativeInfluenceNodes == null) {
			negativeInfluenceNodes = Collections.emptySet();
		}

		// check if any leak node has negative influence
		int negativeCount = 0;
		for (INode leak : leakNodes) {
			if (leak == null || leak.getStatesSize() != 2) {
				throw new IllegalArgumentException("Invalid (non-boolean) leak node found: " + leak);
			}
			// leak has negative influence if its only parent
			// is in the collection of negative influence nodes
			INode parent = leak.getParentNodes().get(0);
			if (parent == null || parent.getStatesSize() != 2) {
				throw new IllegalArgumentException("Invalid (non-boolean) parent node found: " + parent);
			}
			if (negativeInfluenceNodes.contains(parent)) {
				negativeCount++;
			}
		}

		// either all nodes must be negative, or no node must be negative
		if (negativeCount > 0 && negativeCount != leakNodes.size()) {
			throw new IllegalArgumentException("There are " + negativeCount
					+ " nodes with negative influence in the provided set with " + leakNodes.size() + " leak nodes.");
		}

		// obtain boolean OR node.
		ProbabilisticNode modelNode = super.buildModelNode(ownerNode, leakNodes);
		modelNode.setName("OR");
		PotentialTable modelTable = modelNode.getProbabilityFunction();
		if (negativeCount > 0) {
			// convert to negated boolean OR
			modelNode.setName("OR_Minus");
			// everything is true, except that the last column is false
			for (int cellIndex = 0; cellIndex < modelTable.tableSize();) {
				if (cellIndex + 2 >= modelTable.tableSize()) {
					// this is the last column
					// P(Model=false | Leak = true) = 1
					modelTable.setValue(cellIndex, 1f);
					cellIndex++;
					// P(Model=true | Leak = true) = 0
					modelTable.setValue(cellIndex, 0f);
					cellIndex++;
				} else {
					// P(Model=false | Leak = false) = 0
					modelTable.setValue(cellIndex, 0f);
					cellIndex++;
					// P(Model=true | Leak = false) = 1
					modelTable.setValue(cellIndex, 1f);
					cellIndex++;
				}
			}
		} // or else, return the boolean OR node with no translation

		return modelNode;
	}

	/**
	 * @return the negativeInfluenceWeight
	 */
	public float getNegativeInfluenceWeight() {
		return negativeInfluenceWeight;
	}

	/**
	 * @param negativeInfluenceWeight the negativeInfluenceWeight to set. Values
	 *                                below 0 will be converted to 0. Values above 1
	 *                                will be converted to 1.
	 */
	public void setNegativeInfluenceWeight(float negativeInfluenceWeight) {
		if (negativeInfluenceWeight < 0f) {
			negativeInfluenceWeight = 0f;
		}
		if (negativeInfluenceWeight > 1f) {
			negativeInfluenceWeight = 1f;
		}
		this.negativeInfluenceWeight = negativeInfluenceWeight;
	}

}
