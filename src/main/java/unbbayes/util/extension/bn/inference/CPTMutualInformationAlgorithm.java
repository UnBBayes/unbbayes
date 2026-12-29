package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;

/**
 * This is an implementation of {@link IMutualInformationAlgorithm} which
 * calculates {@link #getMutualInformation(INode, INode)} and
 * {@link #getEntropy(INode)} by using an approximation based on the conditional
 * probability tables of nodes and the current marginal probabilities. The
 * marginal probabilities are calculated based on delegator design pattern
 * (i.e., marginal calculation are re-passed to other objects).
 * 
 * @author cardialfly
 */
public class CPTMutualInformationAlgorithm
		implements IMutualInformationAlgorithm {

	private String name = getClass().getName();

	private String description = getClass().toString();

	private IInferenceAlgorithm wrappedObject;

	private ITableFunction normalizeCPTFunction = new NormalizeTableFunction();

	private float errorMargin = JunctionTreeAlgorithm.VIRTUAL_ZERO_PROBABILITY;

	/**
	 * Default constructor.
	 * 
	 * @see #CPTMutualInformationAlgorithm(IInferenceAlgorithm)
	 */
	public CPTMutualInformationAlgorithm() {
		this(null);
	}

	/**
	 * Default constructor initializing fields
	 * 
	 * @param wrappedObject
	 *            : the object to delegate operations marginal probability
	 *            calculation.
	 * 
	 * @see #getWrappedObject()
	 */
	public CPTMutualInformationAlgorithm(IInferenceAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
	}

	@Override
	public void setNetwork(Graph g) throws IllegalArgumentException {
		getWrappedObject().setNetwork(g);
	}

	@Override
	public Graph getNetwork() {
		return getWrappedObject().getNetwork();
	}

	@Override
	public void run() throws IllegalStateException {
		getWrappedObject().run();
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public String getDescription() {
		return description;
	}

	@Override
	public void reset() {
		getWrappedObject().reset();
	}

	@Override
	public void propagate() {
		getWrappedObject().propagate();
	}

	@Override
	public void addInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		getWrappedObject().addInferencceAlgorithmListener(listener);
	}

	@Override
	public void removeInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		getWrappedObject().removeInferencceAlgorithmListener(listener);
	}

	@Override
	public void setMediator(INetworkMediator mediator) {
		getWrappedObject().setMediator(mediator);
	}

	@Override
	public INetworkMediator getMediator() {
		return getWrappedObject().getMediator();
	}

	@Override
	public void returnToEditing() {
		getWrappedObject().returnToEditing();
	}

	/**
	 * This method will use
	 * {@link #getApproximateLocalJointProbability(INode, INode)} to obtain the
	 * approximate joint probabilities of nodes x and y and then it will return
	 * {@link PotentialTable#getMutualInformation(int, int)}.
	 * 
	 * @see #getApproximateLocalJointProbability(INode, INode)
	 * @see PotentialTable#getMutualInformation(int, int)
	 */
	@Override
	public double getMutualInformation(INode x, INode y) {

		// basic assertions
		if (!(x instanceof ProbabilisticNode)) {
			throw new IllegalArgumentException(
					x + " must be a " + ProbabilisticNode.class);
		}
		if (!(y instanceof ProbabilisticNode)) {
			throw new IllegalArgumentException(
					y + " must be a " + ProbabilisticNode.class);
		}

		// extract the approximate P(X,Y)
		PotentialTable jointTable = getApproximateLocalJointProbability(
				(ProbabilisticNode) x, (ProbabilisticNode) y);

		// return the mutual information:
		// expected log(P(X,Y) / P(X)P(Y)).
		return jointTable.getMutualInformation(
				jointTable.requireVariableIndex((Node) x),
				jointTable.requireVariableIndex((Node) y));
	}

	/**
	 * This method will instantiate a {@link PotentialTable} representing the
	 * approximate joint probabilities of nodes X and Y. If two nodes X and Y
	 * are directly connected, then one node is a child, and it has a
	 * Conditional Probability Table (CPT) that refers to the other node.
	 * Without loss of generality, let’s consider that Y is the child node
	 * (i.e., there is a direct arc from X to Y). Let’s also consider Z to be
	 * the set of other parents of Y. We can calculate the joint probability
	 * P(X,Y) in terms of the CPT P(Y|X,Z) as follows:
	 * 
	 * <pre>
	 * P(X,Y) = SUM_Z[P(X,Y,Z)] 
	 *        = SUM_Z[P(Y|X,Z)P(X,Z)] 
	 *        ≈ SUM_Z[ P(Y|X,Z)P(X) * PROD_Z[P(Z)] ]
	 * </pre>
	 * 
	 * The last approximation becomes exact when the parents X and Z are
	 * independent. <br/>
	 * <br/>
	 * If two nodes X and Y are not directly connected, but they share a common
	 * child C (with Z being all the other parents), then we can calculate the
	 * joint probability P(X,Y) in terms of the CPT P(C|Y,X,Z) as follows:
	 * 
	 * <pre>
	 * P(X,Y) = SUM_C[SUM_Z[P(C,X,Y,Z)]] 
	 *        = SUM_C[SUM_Z[P(C|X,Y,Z)P(X,Y,Z)]] 
	 *        ≈ SUM_C[ SUM_Z[ P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)] ] ]
	 * </pre>
	 * 
	 * Again, the last approximation becomes exact when the parents X and Z are
	 * independent. <br/>
	 * <br/>
	 * 
	 * @param x
	 *            : one of the node to consider. It must be a parent of Y or
	 *            child of Y or share a common child with Y.
	 * @param y
	 *            : the other node to consider. It must be a parent of X or
	 *            child of X or share a common child with X.
	 * 
	 * @return {@link PotentialTable} representing the joint probability P(X,Y).
	 * 
	 * @see #getMutualInformation(INode, INode)
	 */
	public PotentialTable getApproximateLocalJointProbability(
			ProbabilisticNode x, ProbabilisticNode y) {

		// basic assertions
		if (x == null || y == null) {
			throw new IllegalArgumentException(
					"Cannot calculate mutual information of null nodes");
		}

		// extract cpts
		PotentialTable cptX = x.getProbabilityFunction();
		PotentialTable cptY = y.getProbabilityFunction();

		/*
		 * If two nodes X and Y are directly connected, then one node is a
		 * child, and it has a Conditional Probability Table (CPT) that refers
		 * to the other node. Without loss of generality, let’s consider that Y
		 * is the child node.
		 */
		boolean isDirectlyConnected = false;
		if (cptX.indexOfVariable(y) >= 0) {
			// X is child of Y if CPT of X contains Y.
			// Swap x and y (force y to be the child)
			ProbabilisticNode temp = x;
			x = y;
			y = temp;
			// update tables
			cptX = x.getProbabilityFunction();
			cptY = y.getProbabilityFunction();
			isDirectlyConnected = true;
		} else if (cptY.indexOfVariable(x) >= 0) {
			// Y is child of X if CPT of Y contains X
			isDirectlyConnected = true;
			// no need to change the other vars
		}

		// The following is P(X).
		// We use PotentialTable so that we can later use it
		// in product or sum operations involving tables.
		PotentialTable marginalX = new ProbabilisticTable();
		marginalX.addVariable(x);
		for (int state = 0; state < x.getStatesSize(); state++) {
			marginalX.setValue(state, x.getMarginalAt(state));
		}

		// check if we should use SUM_Z[ P(Y|X,Z)P(X) * PROD_Z[P(Z)] ]
		// or SUM_C[ SUM_Z[ P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)] ] ]
		if (isDirectlyConnected) {
			// X & Y are connected (and Y is the child).
			// The approximate joint probability is
			// SUM_Z[ P(Y|X,Z)P(X) * PROD_Z[P(Z)] ]

			// The following is P(Y|X,Z):
			PotentialTable tableToReturn = (PotentialTable) cptY.clone();
			// Using a clone, so that original is kept untouched

//			if (y.hasEvidence()) {
			if (isToConsiderEvidence(y)) {
				/*
				 * if child has evidence, then CPT should be constant. Multiply
				 * with current marginal instead of setting cells to 0 or 1 to
				 * support soft evidence as well
				 */

				// The following is P(Y).
				PotentialTable marginalY = new ProbabilisticTable();
				marginalY.addVariable(y);
				for (int state = 0; state < y.getStatesSize(); state++) {
					marginalY.setValue(state, y.getMarginalAt(state));
				}

				tableToReturn.opTab(marginalY, PotentialTable.PRODUCT_OPERATOR);

//				// restore prior probability of Y
//				y.restoreMarginal();
//				// The following is the prior prob P(Y).
//				PotentialTable priorY = new ProbabilisticTable();
//				priorY.addVariable(y);
//				for (int state = 0; state < y.getStatesSize(); state++) {
//					priorY.setValue(state, y.getMarginalAt(state));
//					// restore to posterior marginal
//					y.setMarginalAt(state, marginalY.getValue(state));
//				}
//				tableToReturn.opTab(priorY, PotentialTable.DIVISION_OPERATOR);
//
//				// now, table is P(Y|X,Z)*P(Y|E)/P(Y)
//				// (computed with likelihood evidence E)
////				tableToReturn.normalize();
//				getNormalizeCPTFunction().applyFunction(tableToReturn);
			}

			// P(Z1), ... , P(Zn)
			List<PotentialTable> marginalsListZ = new ArrayList<PotentialTable>();
			// iterate on variables in CPT except nodes X and Y
			int varIndexY = cptY.getVariableIndex((Node) y);
			int varIndexX = cptY.getVariableIndex((Node) x);
			if (varIndexX < 0 || varIndexY < 0) {
				throw new RuntimeException("Table of " + y
						+ " is expected to contain nodes " + x + " and " + y);
			}
			for (int varIndex = 0; varIndex < cptY
					.getVariablesSize(); varIndex++) {
				// skip X and Y
				if (varIndex == varIndexX || varIndex == varIndexY) {
					continue;
				}

				// P(Zi)
				INode z = cptY.getVariableAt(varIndex);
				PotentialTable marginalZ = new ProbabilisticTable();
				marginalZ.addVariable(z);
				for (int state = 0; state < z.getStatesSize(); state++) {
					marginalZ.setValue(state,
							((TreeVariable) z).getMarginalAt(state));
				}

				marginalsListZ.add(marginalZ);
			} // end of retrieval of P(Z1), ... , P(Zn)

			// Obtain the product P(Y|X,Z)P(X)
			tableToReturn // P(Y|X,Z)
					.opTab(marginalX, // P(X)
							PotentialTable.PRODUCT_OPERATOR);

			// Obtain the product P(Y|X,Z)P(X) * PROD_Z[P(Z)]
			for (PotentialTable marginalZ : marginalsListZ) {
				tableToReturn // P(Y|X,Z)P(X)
						.opTab(marginalZ, // P(Zi)
								PotentialTable.PRODUCT_OPERATOR);
			}
			if (!marginalsListZ.isEmpty()) {
				tableToReturn.normalize();
			}

			// Obtain the sum: SUM_Z[ P(X|Y,Z)P(X) * PROD_Z[P(Z)] ]
			for (PotentialTable marginalZ : marginalsListZ) {
				tableToReturn // P(X|Y,Z)P(X) * PROD_Z[P(Z)]
						.removeVariable(
								// sum-out Zi
								marginalZ.getVariableAt(0), true);
			}

			tableToReturn.normalize();

			// Table is now P(X,Y).
			return tableToReturn;

		} else {
			/*
			 * If two nodes X and Y are not directly connected, but they share a
			 * common child C (with Z being all the other parents), we can still
			 * calculate approximate joint probability.
			 */

			// In this case, approximate joint probability is
			// SUM_C[ SUM_Z[ P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)] ] ]

			// get common children
			List<INode> commonChildren = new ArrayList<INode>(
					x.getChildNodes());
			commonChildren.retainAll(y.getChildNodes());

			// We can pick CPT of any valid common child
			// pick the one with smallest size
			PotentialTable tableToReturn = null;
			for (INode child : commonChildren) {
				if (child == null || !(child instanceof ProbabilisticNode)) {
					// ignore null or non-probabilistic nodes
					continue;
				}
				PotentialTable currentTable = ((ProbabilisticNode) child)
						.getProbabilityFunction();
				if (tableToReturn == null
						// the second comparison in OR is not executed if
						// tableToReturn == null
						|| currentTable.tableSize() < tableToReturn
								.tableSize()) {
					tableToReturn = currentTable;
				}
			}

			if (tableToReturn == null) {
				throw new IllegalArgumentException(x + " and " + y
						+ " are not connected and do not share any common "
						+ ProbabilisticNode.class + " as a child.");
			}

			// The following is P(C|X,Y,Z):
			tableToReturn = (PotentialTable) tableToReturn.clone();
			// Using a clone, so that original CPT is kept untouched

//			if (((TreeVariable) tableToReturn.getVariableAt(0)).hasEvidence()) {
			if (isToConsiderEvidence(
					((TreeVariable) tableToReturn.getVariableAt(0)))) {
				/*
				 * if child has evidence, then CPT should be constant. Multiply
				 * with current marginal instead of setting cells to 0 or 1 to
				 * support soft evidence as well
				 */
				TreeVariable child = (TreeVariable) tableToReturn
						.getVariableAt(0);

				// The following is current P(C).
				PotentialTable marginalC = new ProbabilisticTable();
				marginalC.addVariable(child);
				for (int state = 0; state < child.getStatesSize(); state++) {
					marginalC.setValue(state, child.getMarginalAt(state));
				}
				tableToReturn.opTab(marginalC, PotentialTable.PRODUCT_OPERATOR);

//				// restore prior probability of C
//				child.restoreMarginal();
//				// The following is the prior prob P(C).
//				PotentialTable priorC = new ProbabilisticTable();
//				priorC.addVariable(child);
//				for (int state = 0; state < child.getStatesSize(); state++) {
//					priorC.setValue(state, child.getMarginalAt(state));
//					// restore to posterior marginal
//					child.setMarginalAt(state, marginalC.getValue(state));
//				}
//				tableToReturn.opTab(priorC, PotentialTable.DIVISION_OPERATOR);
//
//				// now, table is P(C|X,Y,Z)*P(C|E)/P(C)
//				// (computed with likelihood evidence E)
////				tableToReturn.normalize();
//				getNormalizeCPTFunction().applyFunction(tableToReturn);
			}

			// The following is P(Y).
			PotentialTable marginalY = new ProbabilisticTable();
			marginalY.addVariable(y);
			for (int state = 0; state < y.getStatesSize(); state++) {
				marginalY.setValue(state, y.getMarginalAt(state));
			}

			// P(Z1), ... , P(Zn)
			List<PotentialTable> marginalsListZ = new ArrayList<PotentialTable>();
			// iterate on variables in CPT except nodes C, X and Y
			int varIndexX = tableToReturn.getVariableIndex((Node) x);
			int varIndexY = tableToReturn.getVariableIndex((Node) y);
			if (varIndexX < 0 || varIndexY < 0) {
				throw new RuntimeException("Table of "
						+ tableToReturn.getVariableAt(0)
						+ " is expected to contain parents " + x + " and " + y);
			}
			// skip index 0 because it is the index of child C
			for (int varIndex = 1; varIndex < tableToReturn
					.getVariablesSize(); varIndex++) {
				// skip X and Y
				if (varIndex == varIndexX || varIndex == varIndexY) {
					continue;
				}

				// P(Zi)
				INode z = tableToReturn.getVariableAt(varIndex);
				PotentialTable marginalZ = new ProbabilisticTable();
				marginalZ.addVariable(z);
				for (int state = 0; state < z.getStatesSize(); state++) {
					marginalZ.setValue(state,
							((TreeVariable) z).getMarginalAt(state));
				}

				marginalsListZ.add(marginalZ);

			} // end of retrieval of P(Z1), ... , P(Zn)

			// Obtain the product P(C|X,Y,Z)P(X)
			tableToReturn // P(C|X,Y,Z)
					.opTab(marginalX, // P(X)
							PotentialTable.PRODUCT_OPERATOR);

			// Obtain the product P(C|X,Y,Z)P(X)P(Y)
			tableToReturn // P(C|X,Y,Z)P(X)
					.opTab(marginalY, // P(Y)
							PotentialTable.PRODUCT_OPERATOR);

			// Obtain the product P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)]
			for (PotentialTable marginalZ : marginalsListZ) {
				tableToReturn // P(C|X,Y,Z)P(X)P(Y)
						.opTab(marginalZ, // P(Zi)
								PotentialTable.PRODUCT_OPERATOR);
			}

//			tableToReturn.normalize();

			// Obtain the sum: SUM_Z[ P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)] ]
			for (PotentialTable marginalZ : marginalsListZ) {
				tableToReturn // P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)]
						.removeVariable(
								// sum-out Zi
								marginalZ.getVariableAt(0), true);
			}

			// Obtain the sum:
			// SUM_C[ SUM_Z[ P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)] ] ]
			tableToReturn // SUM_Z[ P(C|X,Y,Z)P(X)P(Y) * PROD_Z[P(Z)] ]
					.removeVariable(
							// sum-out C
							tableToReturn.getVariableAt(0), true);

			tableToReturn.normalize();
			// Table is now P(X,Y).
			return tableToReturn;

		} // end of case: there is a common child C

	}

	/**
	 * @param node
	 *            : node to check
	 * @return true if this node should be considered as having or propagating
	 *         some evidence (e.g., hard evidence or likelihood evidence).
	 * 
	 * @see TreeVariable#hasEvidence()
	 * @see INode#getChildNodes()
	 */
	public boolean isToConsiderEvidence(INode node) {
		// basic assertion
		if (node == null) {
			return false;
		}
		// main condition to return true
		if (node instanceof TreeVariable) {
			TreeVariable var = (TreeVariable) node;
			for (int state = 0; state < var.getStatesSize(); state++) {
				float prob = var.getMarginalAt(state);
				if (prob >= (1f - getErrorMargin())) {
					// found a 100% probability
					return true;
				} else if (prob <= getErrorMargin()) {
					// found a 0% probability
					return true;
				}
			}
		}
		// recursively visit children
//		for (INode child : node.getChildNodes()) {
//			if (isToConsiderEvidence(child)) {
//				return true;
//			}
//		}
		// if reached this point, then no need to consider as evidence
		return false;
	}

	/**
	 * This method calculates the entropy of a node, which is
	 * -SUM[P(x)*log(P(x))] for each state x of the variable.
	 * 
	 * @param node
	 *            : {@link ProbabilisticNode} to calculate entropy. It is
	 *            assumed that {@link ProbabilisticNode#getMarginalAt(int)} has
	 *            its correct marginal probability.
	 * @return the entropy of the node
	 */
	@Override
	public double getEntropy(INode node) {

		// basic assertions
		if (node == null) {
			throw new IllegalArgumentException(
					"Cannot calculate entropy of null");
		}
		if (!(node instanceof TreeVariable)) {
			throw new IllegalArgumentException(
					node + " must be a " + TreeVariable.class);
		}

		// this will be the variable to be returned
		double sum = 0f;

		// calculate the SUM[P(x)*log(P(x))] for each state
		int numStates = ((TreeVariable) node).getStatesSize();
		for (int state = 0; state < numStates; state++) {
			// extract the marginal
			float marginal = ((TreeVariable) node).getMarginalAt(state);
			// Calculate probability of current state.
			// Ignore impossible states...
			if (marginal > 0f) {
				// P(x)*log(P(x))
				sum += marginal * Math.log(marginal);
			}
		}

		// entropy is -SUM[P(x)*log(P(x))]
		return -sum;
	}

	/**
	 * @return the object to delegate operations marginal probability
	 *         calculation. If null, {@link JunctionTreeAlgorithm} will be used
	 *         by default.
	 */
	public synchronized IInferenceAlgorithm getWrappedObject() {
		if (wrappedObject == null) {
			wrappedObject = new JunctionTreeAlgorithm();
			// make sure evidence to state with 0% is OK.
//			wrappedObject.addInferencceAlgorithmListener(
//					JunctionTreeAlgorithm.FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
		}
		return wrappedObject;
	}

	/**
	 * @param wrappedObject
	 *            : the object to delegate operations marginal probability
	 *            calculation.
	 */
	public synchronized void setWrappedObject(
			IInferenceAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
	}

	/**
	 * @return function to be used to normalize CPTs in
	 *         {@link #getApproximateLocalJointProbability(ProbabilisticNode, ProbabilisticNode)}
	 */
	public synchronized ITableFunction getNormalizeCPTFunction() {
		if (normalizeCPTFunction == null) {
			normalizeCPTFunction = new NormalizeTableFunction();
		}
		return normalizeCPTFunction;
	}

	/**
	 * @param normalizeCPTFunction
	 *            : function to be used to normalize CPTs in
	 *            {@link #getApproximateLocalJointProbability(ProbabilisticNode, ProbabilisticNode)}
	 */
	public synchronized void setNormalizeCPTFunction(
			ITableFunction normalizeCPTFunction) {
		this.normalizeCPTFunction = normalizeCPTFunction;
	}

	/**
	 * @return the errorMargin
	 */
	public float getErrorMargin() {
		return errorMargin;
	}

	/**
	 * @param errorMargin
	 *            the errorMargin to set
	 */
	public void setErrorMargin(float errorMargin) {
		this.errorMargin = errorMargin;
	}

	/** @return the answer of the algorithm that gets the evidence (#4289) */
	@Override
	public boolean takesNewProbabilities() {
		return getWrappedObject().takesNewProbabilities();
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public float[] getNewProbabilities(INode node) {
		return getWrappedObject().getNewProbabilities(node);
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public boolean propagationChangesNetwork() {
		return getWrappedObject().propagationChangesNetwork();
	}

	/** @return the answer of the algorithm that gets the evidence (#2989) */
	@Override
	public List<INode> getNodesToBeRemoved() {
		return getWrappedObject().getNodesToBeRemoved();
	}

	/** Passes it on to the algorithm that gets the evidence (#4294). */
	@Override
	public void evidenceRemoved(INode node) {
		getWrappedObject().evidenceRemoved(node);
	}
}
