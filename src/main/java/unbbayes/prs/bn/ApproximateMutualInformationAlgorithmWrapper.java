package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.List;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.IMutualInformationAlgorithm;

/**
 * This class wrapps another {@link IInferenceAlgorithm} so that algorithms that
 * don't implement {@link IMutualInformationAlgorithm} natively can be also used
 * to estimate an approximate value for mutual information and entropy. The
 * approximation is calculated by using the CPTs and assuming independence of
 * parents (the approximation converges to true value in polytrees).
 * 
 * @author Shou Matsumoto
 */
public class ApproximateMutualInformationAlgorithmWrapper
		implements IMutualInformationAlgorithm {

	private float virtualZeroProb = 0.000001f;

	private IInferenceAlgorithm wrappedAlgorithm;

	/**
	 * Default constructor is public to allow plug-ins
	 */
	public ApproximateMutualInformationAlgorithmWrapper() {
	}

	/**
	 * Constructor initializing fields
	 */
	public ApproximateMutualInformationAlgorithmWrapper(
			IInferenceAlgorithm wrappedAlgorithm) {
		this();
		this.wrappedAlgorithm = wrappedAlgorithm;
	}

	/**
	 * <p>
	 * I(X,Y) = SUM[P(X,Y)log(P(X,Y) / P(X)P(Y))].
	 * </p>
	 * <p>
	 * P(X,Y) will be approximated with CPTs (assuming independent parents).
	 * P(X) and P(Y) will be obtained from
	 * {@link TreeVariable#getMarginalAt(int)}, so
	 * {@link #getWrappedAlgorithm()} is expected to have ran already.
	 * </p>
	 */
	@Override
	public double getMutualInformation(INode node1, INode node2) {
		if (!(node1 instanceof ProbabilisticNode)
				|| !((ProbabilisticNode) node1).isMarginalList()) {
			throw new IllegalArgumentException(
					node1 + " does not have associated marginal probability");
		}
		if (!(node2 instanceof ProbabilisticNode)
				|| !((ProbabilisticNode) node2).isMarginalList()) {
			throw new IllegalArgumentException(
					node2 + " does not have associated marginal probability");
		}
		
		// shortcut: if one of the nodes has positive hard evidence,
		// then it is considered as a constant and has no mutual information
		if (hasPositiveHardEvidence((ProbabilisticNode) node1)
				|| hasPositiveHardEvidence((ProbabilisticNode) node2)) {
			return 0d;
		}

		PotentialTable jointTable = getApproximateJointProbability(
				(ProbabilisticNode) node1, (ProbabilisticNode) node2);

		double sum = 0d;
		for (int cell = 0; cell < jointTable.tableSize(); cell++) {

			float jointProb = jointTable.getValue(cell);

			// extract the states of nodes X and Y
			int[] coord = jointTable.getMultidimensionalCoord(cell);
			int stateNode1 = coord[jointTable.requireVariableIndex((Node) node1)];
			int stateNode2 = coord[jointTable.requireVariableIndex((Node) node2)];

			// P(X,Y)log(P(X,Y) / P(X)P(Y))
			float probNode1 = ((ProbabilisticNode) node1)
					.getMarginalAt(stateNode1);
			float probNode2 = ((ProbabilisticNode) node2)
					.getMarginalAt(stateNode2);

			double factorCurrentState = jointProb * (Math.log(jointProb)
					// use a subtraction outside log instead of division 
					// inside log, to avoid underflow
					- Math.log(probNode1) - Math.log(probNode2));
			if (!Double.isNaN(factorCurrentState)) {
				// ignore zero probabilities which will cause log to be NaN
				sum += factorCurrentState;
			}
		}

		return Math.abs(sum);
	}

	/**
	 * @param node
	 * @return true if there is a hard evidence to node setting only
	 * one of its states to 100% probability.
	 */
	public boolean hasPositiveHardEvidence(ProbabilisticNode node) {
		if (node == null) {
			return false;
		}
		
		if (!node.hasEvidence()) {
			return false;
		}
		
		// do not consider likelihood evidence
		// TODO likelihood evidence setting all but 1 state to 0 is positive hard evidence
		if (node.hasLikelihood()) {
			return false;
		}
		
		// evidence can be negative or positive
		
		// if sum exceeds 1, then its negative
		// (because more than 1 state was set to 1).
		float sum = 0;
		for (int i = 0; i < node.getStatesSize(); i++) {
			sum += Math.abs(node.getMarginalAt(i));
		}
		
		if (sum > 1.00005f) {
			return false;
		}
		
		return true;
	}

	/**
	 * <p>
	 * Obtains an approximate joint probability distributions of 2 connected
	 * nodes (or sharing a common child).
	 * </p>
	 * If nodes are connected (with Y being the child and Z the other parents of
	 * Y):
	 * 
	 * <pre>
	 * P(X,Y) = SUM_Z[P(X,Y,Z)] = SUM_Z[P(Y|X,Z)P(X,Z)] 
	 * 		  ~ SUM_Z[P(Y|X,Z)P(X)PROD_Z[P(Z)]]
	 * </pre>
	 * 
	 * If nodes share the same child C (with Z the other parents of C):
	 * 
	 * <pre>
	 * P(X,Y) = SUM_C[SUM_Z[]]
	 * </pre>
	 * 
	 * @param node1
	 * @param node2
	 * 
	 * @return joint probability table estimated from conditional probability
	 *         tables adn
	 */
	public PotentialTable getApproximateJointProbability(
			ProbabilisticNode node1, ProbabilisticNode node2) {

		boolean isInterCausalRelation = false;

		// extract cpt containing both nodes and its owner (child)
		PotentialTable childCPT = null;
		ProbabilisticNode child = null;
		List<ProbabilisticNode> parents = new ArrayList<ProbabilisticNode>();
		if (node1.getProbabilityFunction().indexOfVariable(node2) >= 0) {
			// CPT of node1 contains both nodes
			child = node1;
			childCPT = child.getProbabilityFunction();
			// iterate on parents (starting from index 1 because index 0 is the
			// child).
			for (int varIndex = 1; varIndex < childCPT
					.getVariablesSize(); varIndex++) {
				INode currentVar = childCPT.getVariableAt(varIndex);
				// ignore null and non-probabilistic nodes
				if (!(currentVar instanceof ProbabilisticNode)) {
					continue;
				}
				parents.add((ProbabilisticNode) currentVar);
			}
		} else if (node2.getProbabilityFunction().indexOfVariable(node1) >= 0) {
			// CPT of node2 contains both nodes
			child = node2;
			childCPT = child.getProbabilityFunction();
			// iterate on parents (starting from index 1 because index 0 is the
			// child).
			for (int varIndex = 1; varIndex < childCPT
					.getVariablesSize(); varIndex++) {
				INode currentVar = childCPT.getVariableAt(varIndex);
				// ignore null and non-probabilistic nodes
				if (!(currentVar instanceof ProbabilisticNode)) {
					continue;
				}
				parents.add((ProbabilisticNode) currentVar);
			}
		} else {
			// This is intercausal relation. Get common child
			isInterCausalRelation = true;
			childCPT = getCPTfromCommonChild(node1, node2);
			child = (ProbabilisticNode) childCPT.getVariableAt(0);
			// iterate on parents (starting from index 1 because index 0 is the
			// child).
			for (int varIndex = 1; varIndex < childCPT
					.getVariablesSize(); varIndex++) {
				INode currentVar = childCPT.getVariableAt(varIndex);
				// ignore and non-probabilistic nodes
				if (!(currentVar instanceof ProbabilisticNode)) {
					continue;
				}
				parents.add((ProbabilisticNode) currentVar);
			}
		}

		// make an approximation by using a joint table

		// The following approximation will be used.
		// P(CHILD,PARENT,OTHER) = P(CHILD|PARENT,OTHERS)P(PARENT,OTHERS)
		// ~ P(CHILD|PARENT,OTHER)P(PARENT)PRODUCT[N in OTHERS][P(N)]
		// The last approximation is exact when B and Z are independent
		// (this can happen, for example, in polytrees)

		// create a fake clique and clique table
		// use a clone of childCPT just to ensure indexes are in sync.
		// Contents (probs) will be overwritten later, though.
		PotentialTable cliqueTable = (PotentialTable) childCPT.clone();

		// fill clique table with
		// P(CHILD|PARENT,OTHER)P(PARENT)PRODUCT[N in OTHERS][P(N)]
		// = P(CHILD|PARENTS)*PRODUCT[N in PARENTS][P(N)]
		for (int cell = 0; cell < childCPT.tableSize(); cell++) {

			// P(CHILD|PARENTS)
			float product = childCPT.getValue(cell);
			if (product <= 0f) {
				// zero is a singular point we want to avoid.
				// add a small probability to avoid zero
				product = getVirtualZeroProb();
			}

			// extract states associated with current cell
			// so that we can access parents' states
			int[] states = childCPT.getMultidimensionalCoord(cell);

			// Calculate PRODUCT[N in PARENTS][P(N)]
			// Index 0 is the child, index >= 1 are the parents
			for (int parentIndex = 1; parentIndex < childCPT
					.getVariablesSize(); parentIndex++) {
				// extract current parent
				INode parent = childCPT.getVariableAt(parentIndex);
				if (!(parent instanceof ProbabilisticNode)) {
					continue;
				}
				// get state of current parent
				int state = states[parentIndex];
				// P(N)
				float value = ((ProbabilisticNode) parent).getMarginalAt(state);
				if (value <= 0f) {
					// avoid the singular point zero again
					value = getVirtualZeroProb();
				}
				product *= value;
			}

			// Set current cell in clique to
			// P(CHILD|PARENTS)*PRODUCT[N in PARENTS][P(N)]
			cliqueTable.setValue(cell, product);
			// note: cell in child cpt and clique table are in sync,
			// so we can use same cell index
		}

		// if this is intercausal relation,
		// there is evidence from descendant.
		// Activate intercausal conditional dependence
		// by virtually adding soft evidence to common child
		if (isInterCausalRelation) {
			// extract child node in current net
			// because child is instance in backup net
			TreeVariable currentChild = (TreeVariable) ((Network) getNetwork())
					.getNode(child.getName());
			// calculate ratio between previous and current marginal
			float[] marginalRatio = new float[child.getStatesSize()];
			for (int state = 0; state < marginalRatio.length; state++) {
				float newProb = currentChild.getMarginalAt(state);
				float oldProb = child.getMarginalAt(state);
				if (newProb == oldProb) {
					// this should work with zeros, infinity...
					marginalRatio[state] = 1f;
				} else {
					marginalRatio[state] = newProb / oldProb;
				}
			}

			// multiply ratio to clique
			for (int cell = 0; cell < cliqueTable.tableSize(); cell++) {
				int[] states = cliqueTable.getMultidimensionalCoord(cell);
				// multiply ratio to current cell
				cliqueTable.setValue(cell, cliqueTable.getValue(cell)
						// the index of child is 0 because we cloned child's CPT
						* marginalRatio[states[0]]);
			}
		}

		// ensure the table is normalized
		cliqueTable.normalize();

		return cliqueTable;

	}

	/**
	 * Try to extract CPT from common child.
	 * 
	 * @param parent1
	 *            : first parent with common child. The parents are not directly
	 *            connected.
	 * @param parent2
	 *            : second parent with common child.
	 * 
	 * @return a cloned instance
	 */
	public PotentialTable getCPTfromCommonChild(ProbabilisticNode parent1,
			ProbabilisticNode parent2) {

		List<INode> commonChildren = new ArrayList<>(parent1.getChildNodes());
		commonChildren.retainAll(parent2.getChildren());
		// use smallest CPT of common children
		PotentialTable childCPT = null;
		for (INode child : commonChildren) {
			if (child instanceof ProbabilisticNode) {
				PotentialTable current = ((ProbabilisticNode) child)
						.getProbabilityFunction();
				if (childCPT == null
						|| childCPT.tableSize() > current.tableSize()) {
					childCPT = current;
				}
			}
		}
		if (childCPT == null) {
			Debug.println(getClass(),
					"Could not obtain CPT for the nodes in edge " + parent1
							+ " -> " + parent2);
			return null;
		}

		// return a clone to avoid modifications to original
		return (PotentialTable) childCPT.clone();
	}

	@Override
	public double getEntropy(INode node) {
		return getMutualInformation(node, node);
	}

	/**
	 * @return the wrapped object
	 */
	public IInferenceAlgorithm getWrappedAlgorithm() {
		return wrappedAlgorithm;
	}

	/**
	 * @param wrappedAlgorithm
	 *            : the wrapped object
	 */
	public void setWrappedAlgorithm(IInferenceAlgorithm wrappedAlgorithm) {
		this.wrappedAlgorithm = wrappedAlgorithm;
	}

	@Override
	public void setNetwork(Graph g) throws IllegalArgumentException {
		if (wrappedAlgorithm != null) {
			wrappedAlgorithm.setNetwork(g);
		}
	}

	@Override
	public Graph getNetwork() {
		if (wrappedAlgorithm != null) {
			return wrappedAlgorithm.getNetwork();
		}
		return null;
	}

	@Override
	public void run() throws IllegalStateException {
		if (wrappedAlgorithm != null) {
			wrappedAlgorithm.run();
		}
	}

	@Override
	public String getName() {
		if (wrappedAlgorithm != null) {
			return wrappedAlgorithm.getName();
		}
		return getClass().getSimpleName();
	}

	@Override
	public String getDescription() {
		if (wrappedAlgorithm != null) {
			return wrappedAlgorithm.getDescription();
		}
		return "";
	}

	@Override
	public void reset() {
		if (wrappedAlgorithm != null) {
			wrappedAlgorithm.reset();
		}
	}

	@Override
	public void propagate() {
		if (wrappedAlgorithm != null) {
			wrappedAlgorithm.propagate();
		}
	}

	@Override
	public void addInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		if (wrappedAlgorithm != null) {
			wrappedAlgorithm.addInferencceAlgorithmListener(listener);
		}
	}

	@Override
	public void removeInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		if (wrappedAlgorithm != null) {
			wrappedAlgorithm.removeInferencceAlgorithmListener(listener);
		}
	}

	@Override
	public void setMediator(INetworkMediator mediator) {
		if (wrappedAlgorithm == null) {
			throw new UnsupportedOperationException(
					"Wrapped object must be initialized first.");
		}
		wrappedAlgorithm.setMediator(mediator);
	}

	@Override
	public INetworkMediator getMediator() {
		if (wrappedAlgorithm != null) {
			return wrappedAlgorithm.getMediator();
		}
		return null;
	}

	/**
	 * @return the value to be added to zero probabilities in
	 *         {@link #calculateNewStrength(Edge)} to avoid singular points that
	 *         will cause {@link Float#NaN}, {@link Float#NEGATIVE_INFINITY}, or
	 *         {@link Float#POSITIVE_INFINITY}
	 */
	public float getVirtualZeroProb() {
		return virtualZeroProb;
	}

	/**
	 * @param virtualZeroProb
	 *            : the value to be added to zero probabilities in
	 *            {@link #calculateNewStrength(Edge)} to avoid singular points
	 *            that will cause {@link Float#NaN},
	 *            {@link Float#NEGATIVE_INFINITY}, or
	 *            {@link Float#POSITIVE_INFINITY}
	 */
	public void setVirtualZeroProb(float virtualZeroProb) {
		this.virtualZeroProb = virtualZeroProb;
	}

	/** @return the answer of the algorithm that gets the evidence (#4289) */
	@Override
	public boolean takesNewProbabilities() {
		return getWrappedAlgorithm().takesNewProbabilities();
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public float[] getNewProbabilities(INode node) {
		return getWrappedAlgorithm().getNewProbabilities(node);
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public boolean propagationChangesNetwork() {
		return getWrappedAlgorithm().propagationChangesNetwork();
	}

	/** @return the answer of the algorithm that gets the evidence (#2989) */
	@Override
	public List<INode> getNodesToBeRemoved() {
		return getWrappedAlgorithm().getNodesToBeRemoved();
	}

	/** Passes it on to the algorithm that gets the evidence (#4294). */
	@Override
	public void evidenceRemoved(INode node) {
		getWrappedAlgorithm().evidenceRemoved(node);
	}

	@Override
	public void returnToEditing() {
		wrappedAlgorithm.returnToEditing();
	}
}
