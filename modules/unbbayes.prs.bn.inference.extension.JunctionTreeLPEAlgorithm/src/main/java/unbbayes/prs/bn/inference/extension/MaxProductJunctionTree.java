package unbbayes.prs.bn.inference.extension;


import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.PotentialTable.ISumOperation;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.Separator;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * This is a junction tree which does max-value search in {@link #absorb(unbbayes.prs.bn.Clique, unbbayes.prs.bn.Clique)}
 * instead of marginalization.
 * 
 * @author Shou Matsumoto
 */
public class MaxProductJunctionTree extends JunctionTree implements IPropagationOperationHolder, IExplanationJunctionTree, INodeFilterAlgorithm {

	private static final long serialVersionUID = -1578552075553635178L;

	/** Instance called when doing marginalization. This instance max-out values in {@link PotentialTable#removeVariable(INode)}
	 * @see #setMaxOperation(ISumOperation) */
	public static final ISumOperation DEFAULT_MAX_OUT_OPERATION = new ProbabilisticTable().new MaxOperation();
	
	/** Instance called when doing marginalization. This instance sum-out values in {@link PotentialTable#removeVariable(INode)} 
	 * @see #setMaxOperation(ISumOperation)*/
	public static final ISumOperation DEFAULT_SUM_OUT_OPERATION = new ProbabilisticTable().new SumOperation();

	private PotentialTable.ISumOperation maxOperation;

	private Comparator tableExplanationComparator;
	
	private boolean isToNormalize = true;
	
	/** If true, {@link #absorb(Clique, Clique)} will use singleton temporary lists in order to reduce garbage */
	private static boolean isToUseSingletonListsInAbsorb = true;
	/** This is the singleton temporary list used by {@link #absorb(Clique, Clique)} when {@link #isToUseSingletonListsInAbsorb()} == true */
	private static List<Node> singletonListForAbsorb = new ArrayList<Node>(7);

	private Collection<INode> nodesToIgnore;

	/**
	 * Default constructor
	 */
	public MaxProductJunctionTree() {
		setMaxOperation(DEFAULT_MAX_OUT_OPERATION);	// init default Max operation
		try {
			this.setTableExplanationComparator(new Comparator() {
				public int compare(Object o1, Object o2) {
					return Float.compare((Float)o1, (Float)o2);
				}
			});
		} catch (Throwable t) {
			t.printStackTrace();
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTree#absorb(unbbayes.prs.bn.Clique, unbbayes.prs.bn.Clique)
	 */
	@Override
	protected void absorb(Clique clique1, Clique clique2) {
		Separator sep = getSeparator(clique1, clique2);
		if (sep == null) {
			// cliques are disconnected (they are separated subnets of a disconnected network)
			return;
		}
		
		// table of separator
		PotentialTable sepTab = sep.getProbabilityFunction();
		if (sepTab.tableSize() <= 0) {
			// cliques are disconnected (they are separated subnets of a disconnected network)
			return;	// there is nothing to propagate
		}
		// who are going to be removed 
//		ArrayList<Node> maxOut = SetToolkit.clone(clique2.getNodes());
//		
//		// variables in the separator are not going to be removed, so remove from maxOut
//		for (int i = 0; i < sepTab.variableCount(); i++) {
//			maxOut.remove(sepTab.getVariableAt(i));			
//		}
		List<Node> maxOut = null;
		if (isToUseSingletonListsInAbsorb) {
			maxOut = singletonListForAbsorb;
			maxOut.clear();
			maxOut.addAll(clique2.getNodes());
			maxOut.removeAll(sep.getNodes());
		} else {
			maxOut = new ArrayList<Node>(clique2.getNodes());
			maxOut.removeAll(sep.getNodes());
		}

		// temporary table for ratio calculation
		PotentialTable dummyTable = clique2.getProbabilityFunction().getTemporaryClone();

		// extract the nodes NOT to max-out
		// (default sum-out operation will be used instead)
		Collection<INode> nodesToSumOut = getNodesToIgnore();

		for (int i = 0; i < maxOut.size(); i++) {
			// extract the node to sum/max out
			Node nodeToRemove = maxOut.get(i);

			// backup original operation
			PotentialTable.ISumOperation backupOp = dummyTable.getSumOperation();

			// substitute w/ operator for comparison (max) instead of sum (marginal)
			// if it is applicable for the current node
			if (!nodesToSumOut.contains(nodeToRemove)) {
				dummyTable.setSumOperation(getMaxOperation());
			} // else use default sum-out operation (default marginalization)

			// Remove node (this will automatically marginalize).
			// No normalization is required because: if max-out then no normalization
			// required, and if sum-out then it will be normal 
			// given that it was previously normalized.
			dummyTable.removeVariable(nodeToRemove);

			// restore backup
			dummyTable.setSumOperation(backupOp);
		}

		PotentialTable originalSeparatorTable = sepTab.getTemporaryClone();
		for (int i = sepTab.tableSize() - 1; i >= 0; i--) {
			sepTab.setValue(i, dummyTable.getValue(i));
		}

		dummyTable.directOpTab(
			originalSeparatorTable,
			PotentialTable.DIVISION_OPERATOR);

		clique1.getProbabilityFunction().opTab(dummyTable, PotentialTable.PRODUCT_OPERATOR);
	}

//	/* (non-Javadoc)
//	 * @see unbbayes.prs.bn.JunctionTree#coleteEvidencia(unbbayes.prs.bn.Clique)
//	 */
//	protected void coleteEvidencia(Clique clique) throws Exception {
//		Clique auxClique;
//		int sizeFilhos = clique.getChildrenSize();
//		for (int c = 0; c < sizeFilhos; c++) {
//			auxClique = clique.getChildAt(c);
//			if (auxClique.getChildrenSize() != 0) {
//				this.coleteEvidencia(auxClique);
//			}
//			
//			absorb(clique, auxClique);
//		}
//		// do not normalize
//	}

//	/* (non-Javadoc)
//	 * @see unbbayes.prs.bn.JunctionTree#distributeEvidences(unbbayes.prs.bn.Clique)
//	 */
//	@Override
//	protected void distributeEvidences(Clique clique) {
//		// TODO Auto-generated method stub
//		super.distributeEvidences(clique);
//	}

//	/**
//	 * This method was overridden because
//	 * we need to use {@link PotentialTable.SumOperation} as {@link #getMaxOperation()}
//	 * in {@link #absorb(Clique, Clique)} (which is called
//	 * indirectly by this method) during belief initialization.
//	 * @see unbbayes.prs.bn.JunctionTree#initBeliefs()
//	 */
//	public void initBeliefs() throws Exception {
//		// backup previous one
//		PotentialTable.ISumOperation backup = this.getMaxOperation();
//		// use PotentialTable.SumOperation instead of the backup
//		this.setMaxOperation(new ProbabilisticTable().new SumOperation());
//		super.initBeliefs();
//		// restore pervious one
//		this.setMaxOperation(backup);
//	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.inference.extension.IPropagationOperationHolder#setMaxOperation(unbbayes.prs.bn.PotentialTable.ISumOperation)
	 */
	public void setMaxOperation(PotentialTable.ISumOperation maxOperation) {
		this.maxOperation = maxOperation;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.inference.extension.IPropagationOperationHolder#getMaxOperation()
	 */
	public PotentialTable.ISumOperation getMaxOperation() {
		return maxOperation;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.inference.extension.IExplanationJunctionTree#calculateExplanation(unbbayes.prs.Graph, unbbayes.util.extension.bn.inference.IInferenceAlgorithm)
	 */
	public List<Map<INode, Integer>> calculateExplanation(Graph graph,
			IInferenceAlgorithm algorithm) {
		// TODO return more than 1 MPE
		System.err.println("Current version returns only 1 MPE");
		Map<INode, Integer> stateMap = new HashMap<INode, Integer>();
		Map<INode, Float> valueMap = new HashMap<INode, Float>();
		for (Clique clique : this.getCliques()) {
			PotentialTable table = clique.getProbabilityFunction();
			if (table.tableSize() <= 0) {
				throw new IllegalArgumentException(clique + "- table size: " + table.tableSize());
			}
			// find index of the maximum value in clique
			int indexOfMaximumInClique = 0;
			float valueOfMaximumInClique = Float.NaN;
			for (int i = 1; i < table.tableSize(); i++) {
				if (this.getTableExplanationComparator().compare(table.getValue(i), table.getValue(indexOfMaximumInClique)) > 0) {
					indexOfMaximumInClique = i;
					valueOfMaximumInClique = table.getValue(i);
				}
			}
			// the indexes of the states can be obtained from the index of the linearized table by doing the following operation:
			// indexOfMPEOfNthNode = mod(indexOfMaximumInClique / prodNumberOfStatesPrevNodes, numberOfStates). 
			// prodNumberOfStatesPrevNodes is the product of the number of states for all previous nodes. If this is the first node, then prodNumberOfStatesPrevNodes = 1.
			// e.g. suppose there are 2 nodes A(w/ 4 states), B(w/ 3 states) and C (w/ 2 states). If the maximum probability occurs at index 5, then
			// the state of A is mod(5/1 , 4) = 1, and the state of B is mod(5/4, 3) = 1, and state of C is mod(5/(4*3),2) = 0.
			// I.e.
			//      |                             c0                            |                             c1                            |
			//      |         b0        |         b1        |         b2        |         b0        |         b1        |         b2        |
			//      | a0 | a1 | a2 | a3 | a0 | a1 | a2 | a3 | a0 | a1 | a2 | a3 | a0 | a1 | a2 | a3 | a0 | a1 | a2 | a3 | a0 | a1 | a2 | a3 |
			//index:| 0  |  1 |  2 |  3 | 4  | 5  | 6  | 7  |  8 | 9  | 10 | 11 | 12 | 13 | 14 | 15 | 16 | 17 | 18 | 19 | 20 | 21 | 22 | 23 |
			int prodNumberOfStatesPrevNodes = 1;
			for (int i = 0; i < table.getVariablesSize(); i++) {
				INode node = table.getVariableAt(i);
				int numberOfStates = node.getStatesSize();
				// number of states must be strictly positive
				if (numberOfStates <= 0) {
					try {
						Debug.println(getClass(), "[Warning] Size of " + table.getVariableAt(i) + " is " + numberOfStates);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue;
				}
				// calculate most probable state
				int indexOfMPEOfNthNode = (indexOfMaximumInClique / prodNumberOfStatesPrevNodes) % numberOfStates;
//				String state = node.getStateAt(indexOfMPEOfNthNode);
				// add to states if it was not already added
				if (!stateMap.containsKey(node)) {
					// this is the first time we add this entry. Add it
					stateMap.put(node, indexOfMPEOfNthNode);
					valueMap.put(node, valueOfMaximumInClique);
				} else {
					// check consistency (max state should be unique between cliques)
					if (!stateMap.get(node).equals(indexOfMPEOfNthNode)) {
						if (this.getTableExplanationComparator().compare(valueMap.get(node), valueOfMaximumInClique) < 0) {
							// new value is greater. Update
							stateMap.put(node, indexOfMPEOfNthNode);
							valueMap.put(node, valueOfMaximumInClique);
						}
//						throw new IllegalStateException( "Obtained states differ between cliques (clique inconsistency)... The current clique is: " 
//								+ clique + "; previous state: " + stateMap.get(node) + "; index of state found in current clique: " + indexOfMPEOfNthNode);
						try {
							Debug.println(getClass(), "Obtained states differ between cliques (clique inconsistency)... The current clique is: " 
									+ clique + "; node is " + node + "; previous state: " + stateMap.get(node) + "; index of state found in current clique: " + indexOfMPEOfNthNode);
						} catch (Throwable t) {
							t.printStackTrace();
						}
					}
				}
				prodNumberOfStatesPrevNodes *= numberOfStates;
			}
		}
		
		List<Map<INode, Integer>> ret = new ArrayList<Map<INode,Integer>>();
		ret.add(stateMap);
		return ret;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.inference.extension.IExplanationJunctionTree#calculateJointProbability(java.util.Map, unbbayes.prs.Graph, unbbayes.util.extension.bn.inference.IInferenceAlgorithm)
	 */
	public float calculateJointProbability(Map<INode, Integer> states,
			Graph graph, IInferenceAlgorithm algorithm) {
		// TODO implement it
		throw new RuntimeException("Not implemented yet");
	}

	/**
	 * This comparator is used by {@link #calculateExplanation(Graph, IInferenceAlgorithm)} in order
	 * to obtain the maximum value in a clique table.
	 * @return the tableExplanationComparator
	 */
	public Comparator getTableExplanationComparator() {
		return tableExplanationComparator;
	}

	/**
	 * This comparator is used by {@link #calculateExplanation(Graph, IInferenceAlgorithm)} in order
	 * to obtain the maximum value in a clique table.
	 * @param tableExplanationComparator the tableExplanationComparator to set
	 */
	public void setTableExplanationComparator(Comparator tableExplanationComparator) {
		this.tableExplanationComparator = tableExplanationComparator;
	}

	/**
	 * @return If set to true, {@link #coleteEvidencia(Clique)} will normalize
	 *         clique potential table. If false, {@link #coleteEvidencia(Clique)}
	 *         will not normalize clique potential table. Setting this to false will
	 *         speed up the computation, but may cause underflows/overflows. Default
	 *         is true.
	 * @see #collectEvidence(Clique, boolean)
	 * @see #getN()
	 */
	public boolean isToNormalize() {
		return isToNormalize;
	}

	/**
	 * @param isToNormalize : If set to true, {@link #coleteEvidencia(Clique)} will
	 *                      normalize clique potential table. If false,
	 *                      {@link #coleteEvidencia(Clique)} will not normalize
	 *                      clique potential table. Setting this to false will speed
	 *                      up the computation, but may cause underflows/overflows.
	 *                      Default is true.
	 * @see #collectEvidence(Clique, boolean)
	 * @see #getN()
	 */
	public void setToNormalize(boolean isToNormalize) {
		this.isToNormalize = isToNormalize;
	}

	/**
	 * Simply delegates to {@link #collectEvidence(Clique, boolean)} passing true in its second argument
	 * @param clique
	 * @throws Exception
	 * @deprecated use {@link #collectEvidence(Clique, boolean)} instead
	 */
	@Deprecated
	protected void coleteEvidencia(Clique clique) throws Exception {
		this.collectEvidence(clique, true);
	}

	/**
	 * This is the same of the superclass's method. However,
	 * if {@link #isToNormalize()} is false, it will not normalize the clique table.
	 * @see unbbayes.prs.bn.JunctionTree#collectEvidence(Clique, boolean)
	 */
	protected void collectEvidence(Clique clique, boolean isToContinueOnEmptySep) throws Exception {
		if (isToNormalize()) {
			this.collectEvidenceNormalized(clique, isToContinueOnEmptySep);
		} else {
			// this is the same of super.collectEvidence(clique),
			// but without normalizing the clique
			for (Clique auxClique : clique.getChildren()) {
				if (!auxClique.getChildren().isEmpty()) {
					this.collectEvidence(auxClique, isToContinueOnEmptySep);
				}
				absorb(clique, auxClique);
			}
		}
	}

	/**
	 * Processes the propagation of evidence (absortion of clique potentials from
	 * leaves to root clique). Normalization will be performed eagerly because we do
	 * not need to calculate normalization factor (to calculate joint probability)
	 * when using max-product propagation (since the normalization factor won't be
	 * proportional to the joint probability anymore in a max-product propagation).
	 * 
	 * @param clique                 : the root clique to start propagation
	 * @param isToContinueOnEmptySep : if false, propagation will stop on separators
	 *                               with no nodes.
	 * @throws Exception
	 */
	private void collectEvidenceNormalized(Clique clique, boolean isToContinueOnEmptySep) throws Exception {
		for (Clique auxClique : clique.getChildren()) {
			if (isToContinueOnEmptySep) {
				// call recursive regardless of separator
				this.collectEvidenceNormalized(auxClique, isToContinueOnEmptySep);
				absorb(clique, auxClique);
				// not normalizing now may cause underflow
				// if there are many child cliques
				clique.normalize();
			} else {
				// call recursive only if separator can propagate evidence 
				// (non-empty and more than 1 state)
				Separator sep = getSeparator(clique, auxClique);
				if (sep.getProbabilityFunction().tableSize() > 1) {
					this.collectEvidenceNormalized(auxClique, isToContinueOnEmptySep);
					absorb(clique, auxClique);
					// not normalizing now may cause underflow
					// if there are many child cliques
					// during initBelief
					clique.normalize();
				}
			}
		}
		if (clique.getChildren().isEmpty()) {
			// leaf cliques may not have been normalized in initialization
			clique.normalize();
		}
	}
	
	/**
	 * The first run must use sum-out instead of
	 * max-out.
	 */
	@Override
	protected void initConsistency() throws Exception {
		ISumOperation backup = getMaxOperation();
		try {
			setMaxOperation(DEFAULT_SUM_OUT_OPERATION);
			super.initConsistency();
		} finally {
			setMaxOperation(backup);
		}
	}

	/**
	 * @return the max value in root clique, instead
	 * of the estimated total probability
	 * @see #calculateMPEJointProb()
	 * @see #isToNormalize()
	 */
	public float getN() {
		// initial assertion
		if (getCliques() == null) {
			throw new IllegalStateException("Cliques == null");
		}

		// if normalization is forced,
		// then the root clique may not contain the correct joint probability.
		if (isToNormalize()) {
			// re-calculate using a specialized method
			return (float) calculateMPEJointProb();
		} // else it's faster to just get the value in root clique

		// obtain root clique
		Clique rootClique = null;
		for (Clique clique : getCliques()) {
			if (clique.getParent() == null) {
				rootClique = clique;
				break;
			}
		}
		if (rootClique == null) {
			throw new IllegalStateException("rootClique == null");
		}
		if (rootClique.getProbabilityFunction() == null) {
			throw new IllegalStateException("rootClique.getProbabilityFunction() == null");
		}
		// obtain the max value in clique
		float ret = Float.NaN;
		PotentialTable table = rootClique.getProbabilityFunction();
		if (table.tableSize() <= 0) {
			throw new IllegalArgumentException(rootClique + " == []");
		}
		for (int i = 0; i < table.tableSize(); i++) {
			float value = table.getValue(i);
			if (Float.isNaN(ret) || getMaxOperation().operate(value, ret) == value) {
				ret = value;
			}
		}
		return ret;
	}

	/**
	 * @return the joint probability of the MPE calculated from the product of
	 *         clique potentials divided by the separator potentials.
	 *         {@link TreeVariable#getMarginalAt(int)} == 100% will be used as the
	 *         MPE state of a node, and {@link PotentialTable#restoreData()} will be
	 *         used to obtain the original joint probabilities.
	 */
	public double calculateMPEJointProb() {

		// prepare a map from node name to its MPE state
		Map<String, Integer> nodeToMPEStateMap = new HashMap<>();

		// obtain the MPE states of all nodes
		getCliques().stream()
				// extract all nodes
				.flatMap(clique -> clique.getNodesList().stream())
				// do not consider duplicates
				.distinct()
				// map a node name to its MPE state, which is marked with marginal = 100%
				.forEach(node -> nodeToMPEStateMap.put(node.getName(), getMPEState(node)));

		// calculate the product of clique potentials
		// divided by separator potentials...
		double product = 1f;

		// multiply 1 clique and divide with 1 separator iteratively
		// to avoid underflow/overflow of long products.
		Iterator<Clique> cliqueIterator = getCliques().iterator();
		Iterator<Separator> sepIterator = getSeparators().iterator();
		while (cliqueIterator.hasNext() || sepIterator.hasNext()) {

			// multiply clique potential
			if (cliqueIterator.hasNext()) {
				Clique clique = cliqueIterator.next();
				// extract potential.
				// use a clone to keep the original untouched
				PotentialTable table = (PotentialTable) clique.getProbabilityFunction().clone();
				// use the prior joint probability instead of posteriors
				table.restoreData();
				// obtain the cell that matches with the MPE
				int[] mpeCoord = table.getMultidimensionalCoord(0);
				for (int nodeIndex = 0; nodeIndex < mpeCoord.length; nodeIndex++) {
					mpeCoord[nodeIndex] =
							// get the MPE state of current node
							nodeToMPEStateMap.get(
									// the key is the node's name
									table.getVariableAt(nodeIndex).getName()).intValue();
				}
				// multiply the probability at the cell that matches with MPE
				product *= table.getValue(mpeCoord);
			}

			// divide separator potential
			if (sepIterator.hasNext()) {
				Separator sep = sepIterator.next();
				// extract potential.
				// use a clone to keep the original untouched
				PotentialTable table = (PotentialTable) sep.getProbabilityFunction().clone();
				// use the prior joint probability instead of posterior probabilities
				table.restoreData();
				// obtain the cell that matches with the MPE
				int[] mpeCoord = table.getMultidimensionalCoord(0);
				for (int nodeIndex = 0; nodeIndex < mpeCoord.length; nodeIndex++) {
					mpeCoord[nodeIndex] =
							// get the MPE state of current node
							nodeToMPEStateMap.get(
									// the key is the node's name
									table.getVariableAt(nodeIndex).getName()).intValue();
				}
				// divide the probability at the cell that matches with MPE
				product /= table.getValue(mpeCoord);
			}
		}

		return product;
	}

	/**
	 * @param node
	 * @return a state whose marginal is 100% or the state
	 * with greatest marginal if such marginal was not found.
	 */
	public Integer getMPEState(Node node) {
		int maxState = 0;
		if (node instanceof TreeVariable) {
			float maxMarginal = Float.NEGATIVE_INFINITY;
			for (int state = 0; state < node.getStatesSize(); state++) {
				float marginal = ((TreeVariable) node).getMarginalAt(state);
				if (marginal >= .999995f) {
					// if we found a 100%, immediately return.
					return state;
				}
				if (marginal > maxMarginal) {
					maxMarginal = marginal;
					maxState = state;
				}
			}
		}
		return maxState;
	}



	/**
	 * If true, {@link #absorb(Clique, Clique)} will use singleton temporary lists in order to reduce garbage
	 * Turn this to false in concurrent calls of {@link #absorb(Clique, Clique)}
	 * @return the isToUseSingletonListsInAbsorb
	 */
	public static boolean isToUseSingletonListsInAbsorb() {
		return isToUseSingletonListsInAbsorb;
	}

	/**
	 * If true, {@link #absorb(Clique, Clique)} will use singleton temporary lists in order to reduce garbage.
	 * Turn this to false in concurrent calls of {@link #absorb(Clique, Clique)}
	 * @param isToUseSingletonListsInAbsorb the isToUseSingletonListsInAbsorb to set
	 */
	public static void setToUseSingletonListsInAbsorb(
			boolean isToUseSingletonListsInAbsorb) {
		MaxProductJunctionTree.isToUseSingletonListsInAbsorb = isToUseSingletonListsInAbsorb;
	}



	@Override
	public void setNetwork(Graph g) throws IllegalArgumentException {
		// TODO Auto-generated method stub
		
	}



	@Override
	public Graph getNetwork() {
		// TODO Auto-generated method stub
		return null;
	}



	@Override
	public void run() throws IllegalStateException {
		// TODO Auto-generated method stub
		
	}



	@Override
	public String getName() {
		// TODO Auto-generated method stub
		return null;
	}



	@Override
	public String getDescription() {
		// TODO Auto-generated method stub
		return null;
	}



	@Override
	public void reset() {
		// TODO Auto-generated method stub
		
	}



	@Override
	public void propagate() {
		// TODO Auto-generated method stub
		
	}



	@Override
	public void addInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		// TODO Auto-generated method stub
		
	}



	@Override
	public void removeInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		// TODO Auto-generated method stub
		
	}



	@Override
	public void setMediator(INetworkMediator mediator) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public INetworkMediator getMediator() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public synchronized Collection<INode> getNodesToIgnore() {
		if (nodesToIgnore == null) {
			nodesToIgnore = new HashSet<>();
		}
		return nodesToIgnore;
	}

	@Override
	public synchronized void setNodesToIgnore(Collection<INode> nodesToIgnore) {
		this.nodesToIgnore = nodesToIgnore;
	}
}
