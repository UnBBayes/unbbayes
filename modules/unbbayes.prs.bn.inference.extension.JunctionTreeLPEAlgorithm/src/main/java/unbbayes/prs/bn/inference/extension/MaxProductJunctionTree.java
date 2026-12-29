package unbbayes.prs.bn.inference.extension;


import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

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
public class MaxProductJunctionTree extends JunctionTree implements IPropagationOperationHolder, IExplanationJunctionTree, INodeFilterImplementation {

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

	/**
	 * Goes through the tree from the root. In each clique it takes the best cell of those that agree with the states already
	 * chosen, so the states are always one combination. The best cell of each clique by itself could be of another combination
	 * that ties, and then the result had states of both (#4429).
	 * @return a list with one explanation: the index of the state of each node
	 */
	public List<Map<INode, Integer>> calculateExplanation(Graph graph,
			IInferenceAlgorithm algorithm) {
		// TODO return more than 1 MPE
		Debug.println("Current version returns only 1 MPE");
		if (hasNodesToSumOut()) {
			// the explanation of the other nodes only: the cliques take maxima and sums in an order that is wrong (#3105)
			return Collections.singletonList(exactMap().explanation());
		}
		Map<INode, Integer> stateMap = new HashMap<INode, Integer>();
		for (Clique clique : getCliquesFromRoot()) {
			PotentialTable table = clique.getProbabilityFunction();
			if (table.tableSize() <= 0) {
				throw new IllegalArgumentException(clique + "- table size: " + table.tableSize());
			}
			int best = -1;
			for (int i = 0; i < table.tableSize(); i++) {
				if (agrees(table, i, stateMap)
						&& (best < 0 || this.getTableExplanationComparator().compare(table.getValue(i), table.getValue(best)) > 0)) {
					best = i;
				}
			}
			int[] states = table.getMultidimensionalCoord(best);
			for (int i = 0; i < states.length; i++) {
				stateMap.put(table.getVariableAt(i), states[i]);
			}
		}
		
		List<Map<INode, Integer>> ret = new ArrayList<Map<INode,Integer>>();
		ret.add(stateMap);
		return ret;
	}

	/** @return true if the cell has the states that were already chosen for the nodes of the table */
	private static boolean agrees(PotentialTable table, int cell, Map<INode, Integer> chosen) {
		int step = 1; // of two cells next to each other in this variable
		for (int i = 0; i < table.getVariablesSize(); i++) {
			INode node = table.getVariableAt(i);
			Integer state = chosen.get(node);
			if (state != null && cell / step % node.getStatesSize() != state) {
				return false;
			}
			step *= node.getStatesSize();
		}
		return true;
	}

	/** @return all cliques, each one after its parent */
	private List<Clique> getCliquesFromRoot() {
		List<Clique> ordered = new ArrayList<Clique>();
		for (Clique clique : getCliques()) {
			if (clique.getParent() == null) {
				ordered.add(clique);
			}
		}
		for (int i = 0; i < ordered.size(); i++) { // it grows on the way
			ordered.addAll(ordered.get(i).getChildren());
		}
		return ordered;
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
	 * @return the joint probability of the combination that {@link #calculateExplanation(Graph, IInferenceAlgorithm)} names:
	 *         the product of the clique potentials divided by the separator potentials, both as they were before the findings
	 *         ({@link PotentialTable#restoreData()}). The states at 100% on the nodes can't be used for this: with a tie, they
	 *         are of more than one combination (#4429).
	 */
	public double calculateMPEJointProb() {
		Map<INode, Integer> explanation = calculateExplanation(null, null).get(0);
		if (hasNodesToSumOut()) {
			return probabilityOfSome(explanation);
		}
		double product = 1;
		// multiply 1 clique and divide with 1 separator iteratively
		// to avoid underflow/overflow of long products.
		Iterator<Clique> cliqueIterator = getCliques().iterator();
		Iterator<Separator> sepIterator = getSeparators().iterator();
		while (cliqueIterator.hasNext() || sepIterator.hasNext()) {
			if (cliqueIterator.hasNext()) {
				product *= getPriorValue(cliqueIterator.next().getProbabilityFunction(), explanation);
			}
			if (sepIterator.hasNext()) {
				PotentialTable table = sepIterator.next().getProbabilityFunction();
				if (table.getVariablesSize() > 0) { // it has no nodes between two parts of a network that aren't connected
					product /= getPriorValue(table, explanation);
				}
			}
		}
		return product;
	}

	/** @return true if the explanation is of some of the nodes only, so the others are summed out */
	boolean hasNodesToSumOut() {
		if (getClass() != MaxProductJunctionTree.class) {
			return false; // the other trees have no nodes to ignore
		}
		for (Clique clique : getCliques()) {
			PotentialTable table = clique.getProbabilityFunction();
			for (int i = 0; i < table.getVariablesSize(); i++) {
				if (getNodesToIgnore().contains(table.getVariableAt(i))) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return the calculation over some nodes, with the tables as they are */
	ExactMap exactMap() {
		return new ExactMap(getCliques(), getSeparators(), getNodesToIgnore(), false, findings(), canceled);
	}

	/** True when the user wants to stop the calculation over some nodes. */
	private transient BooleanSupplier canceled = () -> false;

	/** @param canceled : true when the user wants to stop; null if nobody can */
	void setCanceled(BooleanSupplier canceled) {
		this.canceled = canceled != null ? canceled : () -> false;
	}

	/** @return the states that each node's finding leaves possible; likelihood evidence isn't a finding */
	private Map<INode, double[]> findings() {
		Map<INode, double[]> findings = new HashMap<INode, double[]>();
		for (Clique clique : getCliques()) {
			for (Node node : clique.getNodesList()) {
				TreeVariable variable = node instanceof TreeVariable ? (TreeVariable) node : null;
				if (variable == null || !variable.hasEvidence() || variable.hasLikelihood() || variable.getVectorFinding() != null) {
					continue;
				}
				double[] possible = new double[variable.getStatesSize()];
				if (variable.isNegativeFinding()) {
					Arrays.fill(possible, 1);
					possible[variable.getEvidence()] = 0;
				} else {
					possible[variable.getEvidence()] = 1;
				}
				findings.put(node, possible);
			}
		}
		return findings;
	}

	/**
	 * @return the probability of the states of the explanation and of the findings on the other nodes; as for all nodes,
	 *         likelihood is left out
	 */
	private double probabilityOfSome(Map<INode, Integer> explanation) {
		Map<INode, double[]> known = findings(); // of the nodes that are summed out
		for (Map.Entry<INode, Integer> named : explanation.entrySet()) {
			double[] only = new double[named.getKey().getStatesSize()];
			only[named.getValue()] = 1;
			known.put(named.getKey(), only);
		}
		return new ExactMap(getCliques(), getSeparators(), getNodesToIgnore(), true, known, canceled).probability();
	}

	/** @return the value, before the findings, of the cell with these states */
	private static float getPriorValue(PotentialTable current, Map<INode, Integer> states) {
		PotentialTable table = (PotentialTable) current.clone(); // the original keeps its numbers
		table.restoreData();
		int[] coordinate = new int[table.getVariablesSize()];
		for (int i = 0; i < coordinate.length; i++) {
			coordinate[i] = states.get(table.getVariableAt(i));
		}
		return table.getValue(coordinate);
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

	/**
	 * After a propagation: true if no combination of states is left, so a clique's table has only zeros. The findings can't
	 * all be true then, or they are too improbable for a float (#4239). Trees that extend this one can have other numbers in
	 * their tables, where 0 says nothing.
	 */
	@Override
	protected boolean isEvidenceImpossible() {
		if (getClass() != MaxProductJunctionTree.class && getClass() != MinProductJunctionTree.class) {
			return false;
		}
		for (Clique clique : getCliques()) {
			PotentialTable table = clique.getProbabilityFunction();
			boolean isEmpty = table.tableSize() > 0;
			for (int i = 0; i < table.tableSize() && isEmpty; i++) {
				isEmpty = !(table.getValue(i) > 0); // NaN isn't an answer either
			}
			if (isEmpty) {
				return true;
			}
		}
		return false;
	}
}
