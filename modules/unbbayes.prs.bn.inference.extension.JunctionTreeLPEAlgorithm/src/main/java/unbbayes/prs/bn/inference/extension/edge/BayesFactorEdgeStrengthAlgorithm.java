package unbbayes.prs.bn.inference.extension.edge;

import unbbayes.prs.bn.inference.extension.LPEText;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.cpt.IProbabilityFunctionFactory;
import unbbayes.prs.bn.cpt.impl.InCliqueConditionalProbabilityExtractor;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;
import unbbayes.util.Debug;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.extension.bn.inference.IClassVariableInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * This is an implementation of {@link IEdgeStrengthAlgorithm} which will set up
 * a metric that represents the arc strength by using Bayes factors. Note: the
 * arc strength will be populated at {@link #propagate()}.
 * 
 * @author cardialfly
 * 
 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
 */
public class BayesFactorEdgeStrengthAlgorithm extends AbstractEdgeStrengthAlgorithm
		implements IClassVariableInferenceAlgorithm {

	private IInferenceAlgorithm wrappedObject;

	private INode mainVariable = null;


	private IProbabilityFunctionFactory cptFactory;

	private InCliqueConditionalProbabilityExtractor conditionalProbabilityExtractor;

	private boolean useCliquePotentials = false;

	private float virtualZeroProb = 0.000001f;

	private boolean applyLikelihoodRatioToInterCausalRelation = true;

	private IInferenceAlgorithm abductionAlgorithm = null;

	/** Why there are no most probable states for the findings; null if there are. */
	private ImpossibleEvidenceException abductionProblem = null;
	
	private ApproximateMutualInformationAlgorithmWrapper approximateJointProbCalculator;

	/** Null represents uninitialized cache. */
	private Map<INode, Boolean> globalQualitativeInfluenceDirectionCache = null;

	/**
	 * This is an example of algorithm that can be used to calculate relevant states
	 * by abduction.
	 * 
	 * @see #getAbductionAlgorithm()
	 * @see #initMostProbableStates()
	 * @see JunctionTreeMAPAlgorithm
	 */
	public static final IInferenceAlgorithm MPE_ABDUCTION_ALGORITHM = new JunctionTreeMAPAlgorithm();

	/**
	 * Instances of {@link BayesFactorEdgeStrengthAlgorithm} will contain this
	 * listener in
	 * {@link BayesFactorEdgeStrengthAlgorithm#getInferenceAlgorithmListeners()} by
	 * default. Adding listeners to {@link IInferenceAlgorithm} is one way to add
	 * new features without recompiling the original algorithm.
	 * 
	 * @see #setStrength(Edge, Float)
	 */
	public static final IInferenceAlgorithmListener DEFAULT_BAYES_FACTOR_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {

		/** Reset the strength of all arcs */
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				((IEdgeStrengthAlgorithm) algorithm).clearStrength();
			}
			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				((BayesFactorEdgeStrengthAlgorithm) algorithm).initMostProbableStates(
						// force reset
						true);
			}
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				// restore to backup
				((IEdgeStrengthAlgorithm) algorithm).restoreNetBackup(false);

				// re-backup (because above code will delete the old backup)
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						false);
			}

			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				// reset cache
				((BayesFactorEdgeStrengthAlgorithm) algorithm).setGlobalQualitativeInfluenceDirectionCache(null);
			}
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						false);
			}

			// update most probable main states
			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				((BayesFactorEdgeStrengthAlgorithm) algorithm).initMostProbableStates(
						// do not force reset
						false);

				// reset cache
				((BayesFactorEdgeStrengthAlgorithm) algorithm).setGlobalQualitativeInfluenceDirectionCache(null);
			}
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				// backup current net structure
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						// do not overwrite existing backup
						false);
			}
		}

		/**
		 * Updates MPE and then performs the same of
		 * {@link #onAfterPropagate(IInferenceAlgorithm)}
		 */
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			// update most probable main states
			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				((BayesFactorEdgeStrengthAlgorithm) algorithm).initMostProbableStates(
						// do not force reset
						false);
			}
			
			this.onAfterPropagate(algorithm);
		}

		/**
		 * Fill {@link Edge#setStrength(float)} with log of Bayes factor.
		 */
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {

			// basic assertion
			if (algorithm == null) {
				Debug.println(getClass(), "Skipping Edge#setStrength(float) because algorithm == null.");
				return;
			}

			// extract network
			Graph net = algorithm.getNetwork();
			if (net == null) {
				Debug.println(getClass(), "Skipping Edge#setStrength(float) because algorithm.getNetwork() == null.");
				return;
			}

			// make sure we can calculate mutual information
			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				BayesFactorEdgeStrengthAlgorithm bfAlgorithm = (BayesFactorEdgeStrengthAlgorithm) algorithm;

				// obtain the arcs in the active path between evidence and main node
				bfAlgorithm.buildArcsToMainNode(true)
						// iterate on the values
						.values().stream().flatMap(Collection::stream)
						// avoid visiting the same edge twice
						.distinct()
						// updae the strength of this edge
						.forEach(edge -> bfAlgorithm.setStrength(edge, bfAlgorithm.calculateNewStrength(edge)));
			} else {
				Debug.println(getClass(),
						"Skipping Edge#setStrength(float) because of unknown algorithm class: " + algorithm.getClass());
				return;
			}

		}
	};

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param wrappedObject : calls to methods will be delegated to this object.
	 * 
	 * @see #addInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 */
	public BayesFactorEdgeStrengthAlgorithm(IInferenceAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
		this.addInferencceAlgorithmListener(DEFAULT_BAYES_FACTOR_ALGORITHM_LISTENER);
	}

	/**
	 * @return calls to methods will be delegated to this object.
	 */
	public IInferenceAlgorithm getWrappedObject() {
		return wrappedObject;
	}

	/**
	 * @param wrappedObject : calls to methods will be delegated to this object.
	 */
	public void setWrappedObject(IInferenceAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
	}

	public void setNetwork(Graph g) throws IllegalArgumentException {
		wrappedObject.setNetwork(g);
	}

	public Graph getNetwork() {
		return wrappedObject.getNetwork();
	}

	public String getName() {
		return LPEText.get("bayesFactorArcExplanationName", wrappedObject.getName());
	}

	public String getDescription() {
		return wrappedObject.getDescription();
	}

	public void run() throws IllegalStateException {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}
		wrappedObject.run();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
	}

	public void reset() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}
		wrappedObject.reset();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterReset(this);
		}
	}

	/** Passes it on to the wrapped algorithm: that one may have changed the network when it compiled. */
	@Override
	public void returnToEditing() {
		if (wrappedObject != null) {
			wrappedObject.returnToEditing();
		}
	}

	/**
	 * Calculates the probabilities, then the strength of each arc.
	 * 
	 * @throws ImpossibleEvidenceException if there is no answer for the findings, such as when they can't all be true. Then no
	 *                                     arc has a strength, the nodes have their probabilities without findings, and the
	 *                                     findings stay.
	 * @throws IllegalArgumentException    if a finding is uncertain. The Bayes factor of an arc compares two states, and the most
	 *                                     probable states are calculated from findings that are states (#4286).
	 */
	public void propagate() {
		for (Node node : getNetwork().getNodes()) {
			if (node instanceof TreeVariable
					&& (((TreeVariable) node).hasLikelihood() || ((TreeVariable) node).getVectorFinding() != null)) {
				clearStrength();
				throw new IllegalArgumentException(LPEText.get("bayesFactorUncertainFinding", node.getName()));
			}
		}
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}
		wrappedObject.propagate();
		try {
			// this algorithm isn't a junction tree algorithm, so its caller can't ask that (#4239)
			JunctionTreeAlgorithm.checkEvidence(wrappedObject);
			if (abductionProblem != null) {
				throw abductionProblem;
			}
		} catch (ImpossibleEvidenceException e) {
			clearStrength(); // the ones from before belong to other findings
			throw e;
		}
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
	}

	/**
	 * If this is set to null, the 1st node in {@link #getNetwork()} will be used by
	 * {@link #getMainVariable()}.
	 */
	public void setMainVariable(INode mainVariable) {
		this.mainVariable = mainVariable;
	}

	/**
	 * If this is null, the 1st node in {@link #getNetwork()} will be used.
	 */
	public INode getMainVariable() {
		if (mainVariable == null) {
			try {
				// use the 1st node of the net by default
				mainVariable = getNetwork().getNodes().stream().findFirst().get();
			} catch (Exception e) {
				Debug.println(getClass(), "Could not initialize main variable at getMainVariable()", e);
			}
		}
		return mainVariable;
	}

	/**
	 * This is equivalent to {@link #setMainVariable(INode)} with null argument.
	 */
	public void clearMainVariable() {
		mainVariable = null;
	}

	/**
	 * Calculate edge strength by accessing the conditional probability tables.
	 * Negative influence is represented as negative float values. An influence from
	 * node X to Y is represented in terms of an approximate Bayes factor:
	 * <p>
	 * P(Y|X,Z) / P(Y|not X,Z) <br/>
	 * = ( P(Y,X,Z)/P(X,Z) ) / ( P(Y,not X,Z)/P(not X,Z) ) <br/>
	 * = ( P(X|Y,Z)P(Y,Z)/P(X,Z) ) / ( P(not X|Y,Z)P(Y,Z)/P(not X,Z) ) <br/>
	 * = ( P(X|Y,Z)/P(X,Z) ) / ( P(not X|Y,Z)/P(not X,Z) ) <br/>
	 * = ( P(X|Y,Z)*P(not X,Z) ) / ( P(not X|Y,Z)*P(X,Z) ) <br/>
	 * ~ ( P(X|Y,Z)*P(not X)P(Z) ) / ( P(not X|Y,Z)*P(X)P(Z) ) <br/>
	 * </p>
	 * The last approximation becomes exact if the network is a polytree (i.e., if
	 * there is no loop).
	 * 
	 * @param edge : edge from node X to Y.
	 * 
	 * @return base 2 log of Bayes factor between the nodes in the edge. We use log
	 *         because Bayes factor = 1 means no influence, Bayes factor = [0, 1)
	 *         means negative influence, and Bayes factor > 1 means positive
	 *         influence. So, log(1) = 0 means no influence, log([0, 1)) < 0 means
	 *         negative influence, and log((1, Infinite)) > 0 means positive
	 *         influence.
	 */
	public Float calculateNewStrength(Edge edge) {

		// basic assertions
		if (edge == null) {
			return null;
		}

		// extract the nodes in this arc
		// note: arcs may have been inverted,
		// so origin != parent; destination != child
		ProbabilisticNode origin = (ProbabilisticNode) edge.getOriginNode();
		ProbabilisticNode destination = (ProbabilisticNode) edge.getDestinationNode();

		// extract the map of main states to consider
		Map<INode, Integer> mainStates = getMainStates();
		if (mainStates == null) {
			Debug.println(getClass(), "Mapping of main states were not initialized");
			return null;
		}

		// extract the main states of origin and destination
		Integer originState = mainStates.get(origin);
		Integer destinationState = mainStates.get(destination);

		// extract the same nodes from the backup (before any arc inversions)
		// so that we can extract original CPTs
		ProbabilisticNetwork backup = getNetBackup();
		if (backup == null) {
			Debug.println(getClass(), "No backup found when calculating Bayes factors. Will use current net.");
			backup = (ProbabilisticNetwork) getNetwork();
		}
		ProbabilisticNode originInBackup = (ProbabilisticNode) backup.getNode(origin.getName());
		ProbabilisticNode destinationInBackup = (ProbabilisticNode) backup.getNode(destination.getName());
		// extract CPTs in original net (before any arc inversions)
		PotentialTable cpt = null;
//		boolean isInterCausalRelation = false;
//		if (originInBackup.getProbabilityFunction().indexOfVariable(destinationInBackup) >= 0) {
//			// CPT of origin node contains both nodes
//			// (destination node was a parent in original network)
//			// Use a clone, so that original cpt is kept unchanged
//			cpt = (PotentialTable) originInBackup.getProbabilityFunction().clone();
//			// Marginalize out the other variables.
//			for (int varIndex = 0; varIndex < cpt.getVariablesSize(); varIndex++) {
//				// remove the nodes other than destination and origin
//				INode currentVar = cpt.getVariableAt(varIndex);
//				if (!currentVar.equals(destinationInBackup) && !currentVar.equals(originInBackup)) {
//					// remove node and normalize table
//					cpt.removeVariable(currentVar, true);
//					// back off 1 step because we have less nodes in CPT
//					varIndex--;
//				}
//			}
//			if (cpt.getVariablesSize() != 2) {
//				throw new RuntimeException(
//						"Failed to marginalize out variables other than origin and destination. Edge was " + edge);
//			}
//		} else if (destinationInBackup.getProbabilityFunction().indexOfVariable(originInBackup) >= 0) {
//			// CPT of destination node contains both nodes
//			// (destination node was a child in original network)
//			// Use a clone, so that original cpt is kept unchanged
//			cpt = (PotentialTable) destinationInBackup.getProbabilityFunction().clone();
//			// Marginalize out the other variables.
//			for (int varIndex = 0; varIndex < cpt.getVariablesSize(); varIndex++) {
//				// remove the nodes other than destination and origin
//				INode currentVar = cpt.getVariableAt(varIndex);
//				if (!currentVar.equals(destinationInBackup) && !currentVar.equals(originInBackup)) {
//					// remove node and normalize table
//					cpt.removeVariable(currentVar, true);
//					// back off 1 step because we have less nodes in CPT
//					varIndex--;
//				}
//			}
//			if (cpt.getVariablesSize() != 2) {
//				throw new RuntimeException(
//						"Failed to marginalize out variables other than origin and destination. Edge was " + edge);
//			}
//		} else {
//			cpt = getCPTfromCommonChild(originInBackup, destinationInBackup);
//			isInterCausalRelation = true;
//		}

		// true if the tables rule out the main state of the destination where the origin is in its main state (#4865)
		boolean isRuledOut = false;

		// use InCliqueConditionalProbabilityExtractor to get CPT instead
		InCliqueConditionalProbabilityExtractor extractor = getConditionalProbabilityExtractor();

		// check if we shall use approximation or clique potential
		if (isUseCliquePotentials() && extractor != null && (backup.getJunctionTree() != null)
				&& (originInBackup.getAssociatedClique() != null
						|| destinationInBackup.getAssociatedClique() != null)) {

			/*
			 * Use clique's prior probs (instead of current/posterior probs) if the origin
			 * node is an evidence (evidence are virtually constant, so there is no way to
			 * calculate Bayes factor)
			 */
			Clique cliqueToUse = null;
			if (origin.hasEvidence()) {
				try {
					// clone the clique
					cliqueToUse = (Clique) extractor
							.getCliqueContainingAllNodes(backup, Arrays.asList(originInBackup, destinationInBackup))
							.clone();
					// use the prior probability instead of posterior
					cliqueToUse.getProbabilityFunction().restoreData();
				} catch (Exception e) {
					Debug.println(getClass(), "Failed to clone a clique containing " + edge
							+ ". The original instance will be used instead.", e);
					cliqueToUse = null;
				}
			} // else cliqueToUse = null (force new search)

			// use the default method (exact calculation)
			cpt = (PotentialTable) extractor.buildCondicionalProbability(destinationInBackup,
					Collections.singletonList(originInBackup), backup, this.getWrappedObject(),
					InCliqueConditionalProbabilityExtractor.DEFAULT_CLIQUE_EVIDENCE_UPDATER,
					// Use the cloned instance that points to prior probabilities
					// (instead of original clique which uses posterior probabilities).
					// Note: if clique is null, a matching clique will be searched automatically.
					cliqueToUse);
		} else {
			// use approximation
			
			// check if there is a CPT that already contains both nodes
			PotentialTable exactMatchCPT = null;
			if (originInBackup.getProbabilityFunction().indexOfVariable(destinationInBackup) >= 0) {
				// Check CPT because child/parent reference is not so reliable when edge is being added
				// CPT of origin node contains both nodes
				PotentialTable childCPT = originInBackup.getProbabilityFunction();
				if (childCPT.variableCount() == 2) {
					// CPT has only the destination and origin nodes
					exactMatchCPT = childCPT;
				}
			} else if (destinationInBackup.getProbabilityFunction().indexOfVariable(originInBackup) >= 0) {
				// Check CPT because child/parent reference is not so reliable when edge is being added
				// CPT of destination node contains both nodes
				PotentialTable childCPT = destinationInBackup.getProbabilityFunction();
				if (childCPT.variableCount() == 2) {
					// CPT has only the destination and origin nodes
					exactMatchCPT = childCPT;
				}
			}

			if (exactMatchCPT != null) {
				// this is an exact match
				// i.e., CPT with origin and destination only.
				// we can use it directly
				cpt = exactMatchCPT;
			} else {
				// make an approximation by using a joint table

				// The following approximation will be used.
				// P(CHILD,PARENT,OTHER) = P(CHILD|PARENT,OTHERS)P(PARENT,OTHERS)
				// ~ P(CHILD|PARENT,OTHER)P(PARENT)PRODUCT[N in OTHERS][P(N)]
				// The last approximation is exact when B and Z are independent
				// (this can happen, for example, in polytrees)

				// reuse code from ApproximateMutualInformationAlgorithmWrapper
//				PotentialTable cliqueTable = new ApproximateMutualInformationAlgorithmWrapper(getWrappedObject())
//						.getApproximateJointProbability(originInBackup, destinationInBackup);
				ApproximateMutualInformationAlgorithmWrapper calculator = getApproximateJointProbCalculator();
				calculator.setWrappedAlgorithm(getWrappedObject());
				PotentialTable cliqueTable = calculator
						.getApproximateJointProbability(originInBackup, destinationInBackup);
				isRuledOut = isRuledOut(calculator, originInBackup, originState, destinationInBackup, destinationState);

				// conditional probability extractor requires
				// joint table to be inside a clique
				Clique clique = new Clique(cliqueTable);
				// add the nodes to the clique, for compatibility
				for (int i = 0; i < cliqueTable.variableCount(); i++) {
					clique.getNodesList().add((Node) cliqueTable.getVariableAt(i));
				}
				
				// Extract conditional probability from fake clique
//				cpt = (PotentialTable) extractor.buildCondicionalProbability(originInBackup,
//						Collections.singletonList(destinationInBackup), backup, this.getWrappedObject(),
//						InCliqueConditionalProbabilityExtractor.DEFAULT_CLIQUE_EVIDENCE_UPDATER, clique);
				cpt = (PotentialTable) extractor.buildCondicionalProbability(destinationInBackup,
						Collections.singletonList(originInBackup), backup, 
						// no need to use any complex reasoning to get conditional prob from joint prob.
						null,
						InCliqueConditionalProbabilityExtractor.DEFAULT_CLIQUE_EVIDENCE_UPDATER, clique);
			}

		}

		// get the coordinate to destination = destination state
		int[] mainStatesCoord = cpt.getMultidimensionalCoord(0);
		int varIndexDestination = cpt.getVariableIndex(destinationInBackup);
		mainStatesCoord[varIndexDestination] = destinationState;
		// ...and origin = origin state
		int varIndexOrigin = cpt.getVariableIndex(originInBackup);
		mainStatesCoord[varIndexOrigin] = originState;
		// .. so that we can obtain P(destination|origin) or P(origin|destination)

		// calculate numerator and denominator of Bayes factor
		float numerator = Float.NaN;
		float denominator = Float.NaN;

		// Given arc X->Y and {X,Y} are inter-causal influence given a common child C,
		// calculate numerator of
		// P(C|X,Y,Z) * P(C|not X, not Y, Z) / P(C|X, not Y, Z) * P(C|not X, Y,Z)
//		if (isInterCausalRelation) {
//			No need to consider inter causal relation if we used ConditionalProbabilityExtractor 
//		} else
		// Given arc X->Y, calculate numerator of P(Y | X, Z) / P(Y | not X, Z)
		// or numerator of = P(X| Y, Z)P(not X) / P(not X | Y, Z)P(X)
		if (cpt.getVariableAt(0).equals(originInBackup)) {
			// The owner of this cpt was the origin node
			// (i.e., origin node was a child in original network)
			// calculate numerator of P(X| Y)P(not X) / P(not X | Y)P(X)
			// P(X|Y)
			float cptValue = cpt.getValue(mainStatesCoord);
//			if (cptValue <= 0f) {
//				// again, avoid the singular point 0
//				cptValue = getVirtualZeroProb();
//			}
			// P(not X)
			float marginal = sumOfOtherStates(originInBackup, originState);
//			if (marginal <= 0f) {
//				// again, avoid the singular point 0
//				marginal = getVirtualZeroProb();
//			}
			// P(X| Y)P(not X)
			numerator = cptValue * marginal;
		} else if (cpt.getVariableAt(0).equals(destinationInBackup)) {
			// The owner of this cpt was the destination node
			// (i.e., origin node was a parent in original network)
			// calculate numerator of P(Y | X) / P(Y | not X)

			// P(Y | X)
			numerator = cpt.getValue(mainStatesCoord);
//			if (numerator <= 0f) {
//				// again, avoid the singular point 0
//				numerator = getVirtualZeroProb();
//			}
		} else {
			throw new RuntimeException(
					"Could not extract CPT containing node " + originInBackup + " and " + destinationInBackup);
		}

		// Given arc X->Y and {X,Y} are inter-causal influence given a common child C,
		// calculate denominator of
		// P(C|X,Y,Z) * P(C|not X, not Y, Z) / P(C|X, not Y, Z) * P(C|not X, Y,Z)
//		if (isInterCausalRelation) {
//			No need to consider inter causal relation if we used ConditionalProbabilityExtractor
//		} else
		// Given arc X->Y, calculate denominator of P(Y | X) / P(Y | not X)
		// or denominator of = P(X| Y)P(not X) / P(not X | Y)P(X)
		if (cpt.getVariableAt(0).equals(originInBackup)) {
			// The owner of this cpt was the origin node
			// (i.e., origin node was a child in original network)
			// calculate denominator of P(X| Y)P(not X) / P(not X | Y)P(X)
			// P(not X | Y)
			float conditional = sumOfOtherStates(cpt, mainStatesCoord, varIndexOrigin);
//			if (conditional <= 0f) {
//				// again, avoid the singular point 0
//				conditional = getVirtualZeroProb();
//			}
			// P(X)
			float marginal = originInBackup.getMarginalAt(originState);
//			if (marginal <= 0f) {
//				// again, avoid the singular point 0
//				marginal = getVirtualZeroProb();
//			}
			// P(not X | Y)P(X)
			denominator = conditional * marginal;
		} else if (cpt.getVariableAt(0).equals(destinationInBackup)) {
			// The owner of this cpt was the destination node
			// (i.e., origin node was a parent in original network).
			// If cpt has only X and Y, then
			// set denominator of P(Y | X) / P(Y | not X)
			// = P(Y | not X)
			// = P(Y , not X) / P(not X)
			// = SUM[x in X, s != x]{P(Y , s)} / P(not X)
			// = SUM[x in X, s != x]{P(Y | s)P(s)} / P(not X)
			// (moving division inside sum to avoid overflow/underflow)
			// = SUM[x in X, s != x]{P(Y | s)P(s) / P(not X)}

			// extract the combination of states in CPT to iterate
			int[] statesInCPT = cpt.getMultidimensionalCoord(0);
			// State of Y should be the main state (constant)
			statesInCPT[varIndexDestination] = destinationState;
			float sum = 0f;
			// iterate on X: SUM[x in X, s != x]
			for (int s = 0; s < originInBackup.getStatesSize(); s++) {
				if (s == originState) {
					// no need to iterate on s == x
					continue;
				}
				// set state of origin (i.e., X) to s
				statesInCPT[varIndexOrigin] = s;
				// Add (P(Y | s)P(s) / P(not X) ) to the sum
				// P(Y | s)
				float conditional = cpt.getValue(statesInCPT);
//				if (conditional <= 0f) {
//					// again, avoid the singular point 0
//					conditional = getVirtualZeroProb();
//				}
				// P(s)
				float marginalS = originInBackup.getMarginalAt(s);
//				if (marginalS <= 0f) {
//					// again, avoid the singular point 0
//					marginalS = getVirtualZeroProb();
//				}
				// P(not X)
				float marginal = sumOfOtherStates(originInBackup, originState);
//				if (marginal <= 0f) {
//					// again, avoid the singular point 0
//					marginal = getVirtualZeroProb();
//				}
				// P(Y | s) * P(s) / P(not X)
				sum += conditional * marginalS / marginal;
			}

			denominator = sum;

			// Note: if cpt has more nodes (nodes Z), then
			// given Y = destination, X = origin, and Z = other parents...
			// Obtain P(Y | not X)
			// = P(Y , not X) / P(not X)
			// = SUM[s in X, s != x]{P(y , s)} / P(not x)
			// (moving division inside sum to avoid overflow/underflow)
			// = SUM[s in X, s != x]{P(y , s) / P(not x) }
			// = SUM[s in X, s != x]{SUM[z in Z]{P(y , s, z)} / P(not x) }
			// (moving division inside sum to avoid overflow/underflow)
			// = SUM[s in X, s != x]{SUM[z in Z]{P(y , s, z) / P(not x) } }
			// = SUM[s in X, s != x]{SUM[z in Z]{P(y | s, z)P(s,z) / P(not x) } }
			// ~ SUM[s in X, s != x]{SUM[z in Z]{P(y | s, z)P(s)P(z) / P(not x) } }
			// (the last approximation becomes exact if net has no loop).
			// We can use unbbayes.util.Combination<Integer> to iterate on (z,s)
		} else {
			throw new RuntimeException(
					"Could not extract CPT containing node " + originInBackup + " and " + destinationInBackup);
		}

		// the Bayes factor
		float bayesFactor = numerator / denominator;
		if (isRuledOut) {
			// not the millionth that the approximation puts in the place of a zero
			numerator = 0f;
		}
		if (numerator == 0f) {
			bayesFactor = 0f;
		}

		// Return the log of Bayes factor.
		return (float) (Math.log(bayesFactor) / Math.log(2));
	}

	/**
	 * The approximate joint probability puts a millionth in the place of each zero, so that a condition that can't be
	 * still has a conditional probability. This asks the approximation again with the zeros left as they are.
	 *
	 * @return true if the joint probability of the two states is exactly 0 although the origin can be in its state and
	 *         the destination in its state. False also where the origin can't: then only the millionth says anything about
	 *         the arc. And where the destination can't, whatever the origin does: the origin makes no difference there
	 *         (0 / 0), which the millionths show.
	 */
	private static boolean isRuledOut(ApproximateMutualInformationAlgorithmWrapper calculator, ProbabilisticNode origin,
			int originState, ProbabilisticNode destination, int destinationState) {
		float virtualZero = calculator.getVirtualZeroProb();
		calculator.setVirtualZeroProb(0f);
		PotentialTable joint;
		try {
			joint = calculator.getApproximateJointProbability(origin, destination);
		} finally {
			calculator.setVirtualZeroProb(virtualZero);
		}
		int originIndex = joint.getVariableIndex(origin);
		int destinationIndex = joint.getVariableIndex(destination);
		double both = 0;
		double originOnly = 0;
		double destinationOnly = 0;
		for (int cell = 0; cell < joint.tableSize(); cell++) {
			int[] states = joint.getMultidimensionalCoord(cell);
			if (states[originIndex] == originState) {
				originOnly += joint.getValue(cell);
				both += states[destinationIndex] == destinationState ? joint.getValue(cell) : 0;
			}
			destinationOnly += states[destinationIndex] == destinationState ? joint.getValue(cell) : 0;
		}
		return both == 0 && originOnly > 0 && destinationOnly > 0;
	}

	/**
	 * @return the probability that the node is in any other state. It adds them up: in float, 1 minus a probability near 1
	 *         has few digits left (#4372).
	 */
	private static float sumOfOtherStates(TreeVariable node, int state) {
		double sum = 0;
		for (int i = 0; i < node.getStatesSize(); i++) {
			sum += i == state ? 0 : node.getMarginalAt(i);
		}
		return (float) sum;
	}

	/**
	 * @param states a cell of the table: the state of each variable
	 * @param index the place of the variable whose other states are added up
	 * @return the sum of the cells that differ only in that variable, see {@link #sumOfOtherStates(TreeVariable, int)}
	 */
	private static float sumOfOtherStates(PotentialTable table, int[] states, int index) {
		int[] cell = states.clone();
		double sum = 0;
		for (int i = 0; i < table.getVariableAt(index).getStatesSize(); i++) {
			cell[index] = i;
			sum += i == states[index] ? 0 : table.getValue(cell);
		}
		return (float) sum;
	}


//	/**
//	 * Try to extract CPT from common child.
//	 * 
//	 * @param parent1 : first parent with common child. The parents are not directly
//	 *                connected.
//	 * @param parent2 : second parent with common child.
//	 * 
//	 * @return a cloned instance
//	 */
//	public PotentialTable getCPTfromCommonChild(ProbabilisticNode parent1, ProbabilisticNode parent2) {
//
//		List<INode> commonChildren = new ArrayList<INode>(parent1.getChildNodes());
//		commonChildren.retainAll(parent2.getChildren());
//		// use smallest CPT of common children
//		PotentialTable childCPT = null;
//		for (INode child : commonChildren) {
//			if (child instanceof ProbabilisticNode) {
//				PotentialTable current = ((ProbabilisticNode) child).getProbabilityFunction();
//				if (childCPT == null || childCPT.tableSize() > current.tableSize()) {
//					childCPT = current;
//				}
//			}
//		}
//		if (childCPT == null) {
////			throw new IllegalArgumentException(
////					"Could not obtain CPT for the nodes in edge " + parent1 + " -> " + parent2);
//			return null;
//		}
//
//		// return a clone to avoid modifications to original
//		return (PotentialTable) childCPT.clone();
//	}

	/**
	 * @param resetStrength : if true, strength of retrieved edge will be initialized/reset to zero.
	 * 
	 * @return map from an evidence node to edges (can be new instances) in the path connecting the
	 *         {@link #getMainVariable()} to/from the variables with evidence.
	 */
	public Map<INode, Collection<Edge>> buildArcsToMainNode(boolean resetStrength) {

		// the utility to extract active paths
		MSeparationUtility separationUtil = MSeparationUtility.newInstance();

		// make sure the network is a Bayes net
		Graph g = getNetwork();
		if (!(g instanceof ProbabilisticNetwork)) {
			Debug.println(getClass(), g + " is not a ProbabilisticNetwork. Ignoring...");
			return Collections.emptyMap();
		}
		ProbabilisticNetwork currentNet = (ProbabilisticNetwork) g;

		// retrieve the original net from backup
		ProbabilisticNetwork originalNet = getNetBackup();
		if (originalNet == null) {
			Debug.println(getClass(), "Attempting to build/modify arcs without making a backup of the network...");
			originalNet = currentNet;
		}

		// find the main variable in the backup (original network)
		INode origMainNode = originalNet.getNode(getMainVariable().getName());

		// Extract nodes in original net with hard evidence in current net
		Set<INode> evidenceNodesInOrigNet = new HashSet<INode>();
		// find hard evidence in current net
		for (Node node : currentNet.getNodes()) {
			if (node instanceof TreeVariable) {
				int evidenceState = ((TreeVariable) node).getEvidence();
				if (evidenceState >= 0) {
					// it has evidence
					// use the node from original net instead,
					// since we want to analyze the original net topology
					evidenceNodesInOrigNet.add(originalNet.getNode(node.getName()));
				}
			}
		}

		// get a map that represents original BN converted to markov net
		Map<INode, Set<INode>> originalAdjacencyMap = separationUtil.buildMarkovNetMap(
				// adjacency is from evidence...
				evidenceNodesInOrigNet,
				// ... to main node
				Collections.singleton(origMainNode),
				// with evidence blocking the active path
				evidenceNodesInOrigNet);

		// the collection to return
		Map<INode, Collection<Edge>> ret = new HashMap<>();

		// find shortest active paths from each evidence to main var
		separationUtil.setShortestPathOnly(true, originalNet);
		for (INode origEvidence : evidenceNodesInOrigNet) {
			// skip if evidence is main node
			if (origEvidence == origMainNode) {
				continue;
			}

			// get nodes in the active paths
			Set<List<INode>> routes = separationUtil.getRoutes(origEvidence, origMainNode, originalAdjacencyMap, null,
					Integer.MAX_VALUE);
			if (routes.isEmpty()) {
				Debug.println(getClass(), "There is no active path between evidence " + origEvidence
						+ " and class variable " + getMainVariable());
				continue;
			}

			// iterate on active paths
			Collection<Edge> currentArcs = null;
			while (currentArcs == null) {
				try {
					// find shortest path
					List<INode> shortestRoute = null;
					for (List<INode> route : routes) {
						if (shortestRoute == null || shortestRoute.size() > route.size()) {
							shortestRoute = route;
						}
					}
					// do not consider this route in next iteration (if any)
					routes.remove(shortestRoute);

					// get edges in the shortest path
					currentArcs = new HashSet<Edge>();
					for (int routeIndex = 0; routeIndex < shortestRoute.size() - 1; routeIndex++) {
						// route has nodes from backup net.
						// translate to nodes in current net
						Node from = (Node) currentNet.getNode(shortestRoute.get(routeIndex).getName());
						Node to = (Node) currentNet.getNode(shortestRoute.get(routeIndex + 1).getName());
						// we want edges in current net
						// (not in original net anymore)
						Edge edge = currentNet.getEdge(from, to);
						if (edge == null) {
							// This is probably a moralization link (not explicitly created in BNs).
							// Create new edge to represent it.
							edge = new Edge(from, to);
							currentNet.addEdge(edge);
							if (resetStrength) {
								// force strength to be zero at this point
								setStrength(edge, 0f);
							}
						} else if (!edge.getOriginNode().equals(from)) {
							// arc is inverted
							edge.changeDirection();
						}
						currentArcs.add(edge);
					}
				} catch (Exception e) {
					Debug.println(getClass(),
							"Failed when obtaining arcs in active path [" + currentArcs + "]. Trying another path...",
							e);
					currentArcs = null;
				}
			}
			if (currentArcs != null) {
				ret.put(origEvidence, currentArcs);
			}
		}

		return ret;
	}

	/**
	 * This is {@link #initMostProbableStates(boolean)} with true as argument (i.e.,
	 * the {@link #getAbductionAlgorithm()} will be initialized).
	 */
	public void initMostProbableStates() {
		this.initMostProbableStates(true);
	}

	/**
	 * Initializes the main states. If {@link #getAbductionAlgorithm()} is non-null,
	 * then {@link #getAbductionAlgorithm()} will be used to extract the most
	 * relevant states. If {@link #setAbductionAlgorithm(IInferenceAlgorithm)} is
	 * set to null, then it is going to initialize to the default value. The most
	 * probable (high marginal) states after running
	 * {@link IInferenceAlgorithm#run()} of {@link #getAbductionAlgorithm()} (if
	 * non-null) will be used as main states.
	 * 
	 * @param resetAlgorithm : if true, {@link IInferenceAlgorithm#run()} of
	 *                       {@link #getAbductionAlgorithm()} will be executed in
	 *                       order to reset its configuration and status. If false,
	 *                       then some internal data (such as
	 *                       {@link IInferenceAlgorithm#getNetwork()} and evidence)
	 *                       will be reused.
	 * 
	 * @see #getMainStates()
	 * @see #setMainStates(Map)
	 */
	public void initMostProbableStates(boolean resetAlgorithm) {

		IInferenceAlgorithm abduction = getAbductionAlgorithm();
		if (abduction == null) {
			// Setting to empty will fill it with defaults.
			return;
		}

		// backup evidence, because abduction.run() may clean them,
		// and getNetwork() is not be the same java object of abduction.getNetwork()
		Map<String, Integer> evidenceBackup = new HashMap<String, Integer>();
		for (Node nodeInOriginalNet : getNetwork().getNodes()) {
			if (nodeInOriginalNet == null || !(nodeInOriginalNet instanceof TreeVariable)) {
				continue;
			}
			int evidence = ((TreeVariable) nodeInOriginalNet).getEvidence();
			if (evidence >= 0) {
				// we map by name, because abduction algorithm is using a cloned net
				// (cloned nets are not using the same node instances)
				evidenceBackup.put(nodeInOriginalNet.getName(), evidence);
			}
		}

		if (resetAlgorithm) {
			// use a clone so that we don't change original nodes
			ProbabilisticNetworkClone netClone = new ProbabilisticNetworkClone((ProbabilisticNetwork) getNetwork());
			abduction.setNetwork(netClone);

			// init the abduction algorithm
			abduction.run();
			// fill MPE states
			abduction.propagate();
		}

		// Make sure evidence are propagated:
		// 1. If we did not reset algorithm, propagate.
		// 2. If we reset the algorithm, but evidence was non-empty, propagate too.
		if (!resetAlgorithm || !evidenceBackup.isEmpty()) {
			// restore evidence to abduction.getNetwork()
			for (Node nodeInAbductionNet : abduction.getNetwork().getNodes()) {
				if (nodeInAbductionNet == null || !(nodeInAbductionNet instanceof TreeVariable)) {
					continue;
				}
				Integer evidence = evidenceBackup.get(nodeInAbductionNet.getName());
				if (evidence != null && evidence.intValue() >= 0) {
					((TreeVariable) nodeInAbductionNet).addFinding(evidence);
				}
			}
			// propagate the evidence with abduction algorithm
			abduction.propagate();
		}

		// all states would look equally probable, so propagate() must not calculate strengths with them (#4239)
		abductionProblem = null;
		try {
			JunctionTreeAlgorithm.checkEvidence(abduction);
		} catch (ImpossibleEvidenceException e) {
			abductionProblem = e;
		}

		// set main states to states with highest probabilities
		Map<INode, Integer> mainStates = getMainStates();
		for (Node node : abduction.getNetwork().getNodes()) {
			// ignore invalid nodes
			if (node == null || !(node instanceof ProbabilisticNode)) {
				continue;
			}
			// extract the node to check for marginals
			ProbabilisticNode nodeInAbductionNet = (ProbabilisticNode) node;
			// find state with highest marginal
			// (MPE algorithms set the most likely states to 100%)
			int mainStateToSet = -1;
			float highestMarginal = -1;
			if (!nodeInAbductionNet.hasEvidence()) {
				for (int state = 0; state < nodeInAbductionNet.getStatesSize(); state++) {
					float marginal = nodeInAbductionNet.getMarginalAt(state);
					if (mainStateToSet < 0
							// prioritize states in larger index if there is some tie
							|| marginal >= highestMarginal) {
						mainStateToSet = state;
						highestMarginal = marginal;
					}
				}
			} else {
				// use evidence state if evidence is set
				mainStateToSet = nodeInAbductionNet.getEvidence();
			}
			if (mainStateToSet >= 0) {
				mainStates.put(((Network) getNetwork()).getNode(nodeInAbductionNet.getName()), mainStateToSet);
			}

			// reset evidence, so that next call will have clean set of evidence
			nodeInAbductionNet.resetEvidence();
		}
		// set the attribute, just in case getMainStates isn't a reference
		setMainStates(mainStates);
	}

	/**
	 * @param nodesToConsider : set of nodes to be included in the return. Nodes
	 *                        with no evidence ({@link TreeVariable#hasEvidence()}
	 *                        == false) will be ignored.
	 * 
	 * @return map indicating whether the influence of each evidence influences
	 *         positively (true) or negatively (false) to the main target node
	 *         {@link #getMainVariable()}. The keys are the nodes of {@link #getNetwork()}, not those of its backup.
	 */
	public Map<INode, Boolean> getGlobalQualitativeInfluenceDirection() {

		// check cache
		Map<INode, Boolean> ret = getGlobalQualitativeInfluenceDirectionCache();
		// Return the cache if the cache was found.
		if (ret != null) {
			// return a different instance, so that changes won't affect original cache
			return new HashMap<>(ret);
		} else {
			ret = new HashMap<>();
		}

		// With no strength at all (before propagate(), or after restoreNetBackup cleared them), the influences are
		// unknown. Do not call buildArcsToMainNode then: it adds the missing (moralization) arcs to the network and
		// changes the direction of arcs, so calling it from the GUI listener would change the restored network
		// (#168).
		Map<Edge, Float> allStrength = getAllStrength();
		if (allStrength == null || allStrength.isEmpty()) {
			return ret;
		}

		// reuse the method that retrieves active arcs
		Map<INode, Collection<Edge>> activeArcs = this.buildArcsToMainNode(false);
		// whether all the arcs had a strength, so that the result can be cached
		boolean isComplete = true;
		for (Entry<INode, Collection<Edge>> entry : activeArcs.entrySet()) {
			// An arc may have no strength yet (getStrength returns null), e.g. when restoreNetBackup has just
			// re-created the arcs and repaints the graph before it clears the strengths. The influence of such a path
			// is unknown: leave the node out, and do not cache the result (#168).
			if (entry.getValue().stream().anyMatch(edge -> getStrength(edge) == null)) {
				isComplete = false;
				continue;
			}
			// if there is any arc with zero influence,
			// then global influence is also zero
			if (entry.getValue().stream().anyMatch(edge -> Math.abs(getStrength(edge)) < getStrengthThreshold())) {
				// map to Boolean null to indicate that
				// there is active path, but with negligible influence
				ret.put(((ProbabilisticNetwork) getNetwork()).getNode(entry.getKey().getName()), null);
			} else {
				// if there are odd number of negative arc strength,
				// then the influence is globally negative.
				long count = entry.getValue().stream()
						// pick those with negative strength
						// only consider arc strength with absolute values above the threshold
						.filter(edge -> getStrength(edge) < 0f).count();
				// zero or even numbers indicate positive global influence,
				// and odd numbers indicate negative global influence
				ret.put(((ProbabilisticNetwork) getNetwork()).getNode(entry.getKey().getName()), Boolean.valueOf((count % 2) == 0));
			}
		}

		// update cache
		if (isComplete) {
			setGlobalQualitativeInfluenceDirectionCache(
					// use a different instance, so that changes to ret won't affect the cache
					new HashMap<>(ret));
		}

		return ret;
	}

	/**
	 * @return the factory to instantiate conditional probability tables in this
	 *         class.
	 * 
	 * @see #calculateNewStrength(Edge).
	 */
	public IProbabilityFunctionFactory getCPTFactory() {
		if (cptFactory == null) {
			cptFactory = ProbabilisticTableFactory.getInstance();
		}
		return cptFactory;
	}

	/**
	 * @param cptFactory : the factory to instantiate conditional probability tables
	 *                   in this class.
	 * 
	 * @see #calculateNewStrength(Edge).
	 */
	public void setCPTFactory(IProbabilityFunctionFactory cptFactory) {
		this.cptFactory = cptFactory;
	}

	/**
	 * @return the object to be used in {@link #calculateNewStrength(Edge)} to
	 *         obtain conditional probabilities of pairs of nodes.
	 */
	public InCliqueConditionalProbabilityExtractor getConditionalProbabilityExtractor() {
		if (conditionalProbabilityExtractor == null) {
			conditionalProbabilityExtractor = (InCliqueConditionalProbabilityExtractor) InCliqueConditionalProbabilityExtractor
					.newInstance(false);
		}
		return conditionalProbabilityExtractor;
	}

	/**
	 * @param extractor : the object to be used in
	 *                  {@link #calculateNewStrength(Edge)} to obtain conditional
	 *                  probabilities of pairs of nodes.
	 */
	public void setConditionalProbabilityExtractor(InCliqueConditionalProbabilityExtractor extractor) {
		this.conditionalProbabilityExtractor = extractor;
	}

	/**
	 * @return if true, {@link #calculateNewStrength(Edge)} will assume that
	 *         Junction tree algorithm was used and will attempt to use clique
	 *         potentials at {@link ProbabilisticNode#getAssociatedClique()}.
	 */
	public boolean isUseCliquePotentials() {
		return useCliquePotentials;
	}

	/**
	 * @param useCliquePotentials : if true, {@link #calculateNewStrength(Edge)}
	 *                            will assume that Junction tree algorithm was used
	 *                            and will attempt to use clique potentials at
	 *                            {@link ProbabilisticNode#getAssociatedClique()}.
	 */
	public void setUseCliquePotentials(boolean useCliquePotentials) {
		this.useCliquePotentials = useCliquePotentials;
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
	 * @param virtualZeroProb : the value to be added to zero probabilities in
	 *                        {@link #calculateNewStrength(Edge)} to avoid singular
	 *                        points that will cause {@link Float#NaN},
	 *                        {@link Float#NEGATIVE_INFINITY}, or
	 *                        {@link Float#POSITIVE_INFINITY}
	 */
	public void setVirtualZeroProb(float virtualZeroProb) {
		this.virtualZeroProb = virtualZeroProb;
	}

	/**
	 * @return if true, {@link #calculateNewStrength(Edge)} will try to adjust bayes
	 *         factor of inter causal relation with likelihood ratios calculated
	 *         from the ratio of probabilities between the current and backup
	 *         network.
	 */
	public boolean isApplyLikelihoodRatioToInterCausalRelation() {
		return applyLikelihoodRatioToInterCausalRelation;
	}

	/**
	 * @param useRatio : if true, {@link #calculateNewStrength(Edge)} will try to
	 *                 adjust bayes factor of inter causal relation with likelihood
	 *                 ratios calculated from the ratio of probabilities between the
	 *                 current and backup network.
	 */
	public void setApplyLikelihoodRatioToInterCausalRelation(boolean useRatio) {
		this.applyLikelihoodRatioToInterCausalRelation = useRatio;
	}

	/**
	 * @return this algorithm will be used to set the main states of the current
	 *         network to the most relevant states. Set this to null to use default
	 *         behavior (e.g., last state or true/yes). Default is null.
	 * 
	 * @see #initMostProbableStates()
	 * @see #MPE_ABDUCTION_ALGORITHM
	 */
	public IInferenceAlgorithm getAbductionAlgorithm() {
		return abductionAlgorithm;
	}

	/**
	 * @param abductionAlgorithm : this algorithm will be used to set the main
	 *                           states of the current network to the most relevant
	 *                           states. Set this to null to use default behavior
	 *                           (e.g., last state or true/yes). Default is null.
	 * 
	 * @see #initMostProbableStates()
	 * @see #MPE_ABDUCTION_ALGORITHM
	 */
	public void setAbductionAlgorithm(IInferenceAlgorithm abductionAlgorithm) {
		this.abductionAlgorithm = abductionAlgorithm;
	}

	/**
	 * @return the approximateJointProbCalculator
	 */
	public synchronized ApproximateMutualInformationAlgorithmWrapper getApproximateJointProbCalculator() {
		if (approximateJointProbCalculator == null) {
			approximateJointProbCalculator = new ApproximateMutualInformationAlgorithmWrapper(getWrappedObject());
		}
		return approximateJointProbCalculator;
	}

	/**
	 * @param approximateJointProbCalculator the approximateJointProbCalculator to
	 *                                       set
	 */
	public synchronized void setApproximateJointProbCalculator(
			ApproximateMutualInformationAlgorithmWrapper approximateJointProbCalculator) {
		this.approximateJointProbCalculator = approximateJointProbCalculator;
	}

	/**
	 * While the arcs are restored, {@link #getGlobalQualitativeInfluenceDirection()} returns an empty map. The
	 * superclass repaints the graph before it clears the strengths, so the GUI listener (see
	 * BayesFactorEdgeStrengthOptionPanel) asks for the influences in the middle of the restore. Without a cache,
	 * that call used to add arcs back to the restored network or fail with a NullPointerException, depending on the
	 * iteration order of hash sets (#168). {@link #clearStrength()} resets the cache at the end of the restore.
	 * 
	 * @see unbbayes.prs.bn.inference.extension.edge.AbstractEdgeStrengthAlgorithm#restoreNetBackup(boolean)
	 */
	@Override
	public synchronized void restoreNetBackup(boolean delete) {
		setGlobalQualitativeInfluenceDirectionCache(Collections.emptyMap());
		try {
			super.restoreNetBackup(delete);
		} finally {
			// in case the superclass did not reach clearStrength()
			setGlobalQualitativeInfluenceDirectionCache(null);
		}
	}

	/**
	 * Also resets the cache of {@link #getGlobalQualitativeInfluenceDirection()}, which is computed from the
	 * strengths (e.g. {@link #restoreNetBackup(boolean)} clears the strengths, #168).
	 * 
	 * @see unbbayes.prs.bn.inference.extension.edge.AbstractEdgeStrengthAlgorithm#clearStrength()
	 */
	@Override
	public void clearStrength() {
		super.clearStrength();
		setGlobalQualitativeInfluenceDirectionCache(null);
	}

	/**
	 * The cache of {@link #getGlobalQualitativeInfluenceDirection()}. This cache is
	 * reset by {@link #DEFAULT_BAYES_FACTOR_ALGORITHM_LISTENER} in the method
	 * {@link IInferenceAlgorithmListener#onBeforePropagate(IInferenceAlgorithm)}
	 * and {@link IInferenceAlgorithmListener#onBeforeReset(IInferenceAlgorithm)}.
	 * 
	 * @return the cache. Set it to null to reset the cache.
	 */
	protected Map<INode, Boolean> getGlobalQualitativeInfluenceDirectionCache() {
		return globalQualitativeInfluenceDirectionCache;
	}

	/**
	 * The cache of {@link #getGlobalQualitativeInfluenceDirection()}. This cache is
	 * reset by {@link #DEFAULT_BAYES_FACTOR_ALGORITHM_LISTENER} in the method
	 * {@link IInferenceAlgorithmListener#onBeforePropagate(IInferenceAlgorithm)}
	 * and {@link IInferenceAlgorithmListener#onBeforeReset(IInferenceAlgorithm)}.
	 * 
	 * @param cache : the cache to set. Set it to null to reset the cache.
	 */
	protected void setGlobalQualitativeInfluenceDirectionCache(Map<INode, Boolean> cache) {
		this.globalQualitativeInfluenceDirectionCache = cache;
	}

	/** Passes it on to the algorithm that gets the evidence (#4294). */
	@Override
	public void evidenceRemoved(INode node) {
		wrappedObject.evidenceRemoved(node);
	}
}
