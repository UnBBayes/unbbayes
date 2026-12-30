package unbbayes.prs.sbn;

import java.util.HashMap;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;


import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IJunctionTreeBuilder;
import unbbayes.prs.bn.ILikelihoodExtractor;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IMarginalOpinionEstimator.IOpinionDTO;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * <p>
 * Provides minor extensions to
 * {@link IterativeSecondOrderJunctionTreeAlgorithm} so that:
 * </p>
 * <ol>
 * <li>Posterior Beta/Dirichlet parameters are estimated, after belief
 * propagation, based on statistics
 * ({@link org.apache.commons.math3.stat.descriptive.StatisticalSummary}) about
 * the marginal probabilities of each node (see
 * {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}).</li>
 * <li>Posterior opinions should be calculated back from the estimated
 * Beta/Dirichlet parameters either by solving a system of equations (exact
 * method) or by using maximum likelihood estimation methods (approximate
 * method, for nodes with large number of possible states).</li>
 * <li>Posterior opinions should be stored in-memory for later quick reference
 * (useful when retrieving posterior opinion in non-GUI context/API).</li>
 * <li>Posterior opinions should be shown/displayed in GUI if GUI is
 * enabled.</li>
 * </ol>
 * 
 * <p>
 * Note: a quick and dirty way to display the marginal posterior opinions would
 * be to model the epistemic uncertainty as an additional state of nodes.
 * </p>
 * <p>
 * For instance, we can clone the original network, add 1 state (epistemic
 * uncertainty) to each node, use {@link TreeVariable#setMarginalAt(int, float)}
 * to set the beliefs (and epistemic uncertainty values) based on estimated
 * posterior marginal opinions.
 * </p>
 * <p>
 * Most of the above logic is implemented in
 * {@link #DEFAULT_SBN_ALGORITHM_LISTENER}.
 * </p>
 * 
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 * 
 * @see org.apache.commons.math3.stat.descriptive.StatisticalSummary
 * @see IterativeSecondOrderJunctionTreeAlgorithm#propagate(boolean)
 * @see IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME
 */
public class IterativeJunctionTreeSBNAlgorithm extends IterativeSecondOrderJunctionTreeAlgorithm {

	private IterativeSecondOrderJunctionTreeAlgorithm delegate;

	private static Logger logger = LoggerFactory.getLogger(IterativeJunctionTreeSBNAlgorithm.class);

	private String uncertaintyStateName = "uncertainty";

	/** The network whose nodes have the uncertainty state now, or null. */
	private Graph netWithUncertaintyStates;

	private IMarginalOpinionEstimator marginalOpinionEstimator = IMarginalOpinionEstimator.getInstance();

	// Error = 1/2 precision = 0.0001/2 = 0.00005
	private float probErrorMargin = 5E-5f;

	/** The opinions that the nodes showed after the last {@link #run()}, for {@link #reset()}. */
	private Map<TreeVariable, float[]> opinionsAtCompile = new HashMap<TreeVariable, float[]>();

	public static final IInferenceAlgorithmListener DEFAULT_SBN_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {

		/**
		 * <p>
		 * This method clones the network and passes it to the
		 * {@link IterativeJunctionTreeSBNAlgorithm#getDelegate()} at the startup of the
		 * inference algorithm. Also, it appends the uncertainty state
		 * ({@link IterativeJunctionTreeSBNAlgorithm#getUncertaintyStateName()}) to all
		 * nodes in the original network, so that the marginals of the nodes in the
		 * original network (that is shown in the GUI) will contain values of subjective
		 * opinions.
		 * </p>
		 * <p>
		 * The subjective opinions (marginals) above will be filled when
		 * {@link #onAfterPropagate(IInferenceAlgorithm)} is invoked.
		 * </p>
		 * <p>
		 * Also adds the ancestor listener at
		 * {@link IterativeJunctionTreeSBNAlgorithm#getReturnToEditModeListener()} so
		 * that the uncertainty states are removed when returning to BN edit mode.
		 * </p>
		 */
		@Override
		public void onBeforeRun(IInferenceAlgorithm alg) {

			// current version only supports this class
			if (!(alg instanceof IterativeJunctionTreeSBNAlgorithm)) {
				logger.warn("Current version only supports instances of '{}'. Got '{}'.",
						IterativeJunctionTreeSBNAlgorithm.class, alg);
				return;
			}
			// cast the algorithm
			IterativeJunctionTreeSBNAlgorithm algorithm = (IterativeJunctionTreeSBNAlgorithm) alg;

			// extract the original network
			ProbabilisticNetwork originalNet = algorithm.getNet();

			// generates a clone
			ProbabilisticNetworkClone cloneNet = algorithm.new ProbabilisticNetworkClone(originalNet);

			// also copy the count tables (without cloning)
			for (Node origNode : originalNet.getNodes()) {
				// just copy the property (key-value map) that stores the count tables.
				String propertyName = CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + origNode.getName();
				cloneNet.addProperty(propertyName, originalNet.getProperty(propertyName));
			}

			// pass the clone to the delegator
			algorithm.getDelegate().setNetwork(cloneNet);

			// append the new "uncertainty" states to the original network
			algorithm.addUncertaintyStates(originalNet);
		}

		/** @return true if there is more than one state and the samples of some state differ */
		private boolean isVarying(List<StatisticalSummary> statList) {
			if (statList.size() < 2) {
				return false;
			}
			for (StatisticalSummary state : statList) {
				if (state.getVariance() >= MarginalOpinionEstimatorImpl.ERROR_MARGIN) {
					return true;
				}
			}
			return false;
		}

		/** @return false if a belief or the uncertainty is not a finite number */
		private boolean isNumber(IOpinionDTO opinion) {
			for (Float belief : opinion.getMarginals()) {
				if (!Float.isFinite(belief)) {
					return false;
				}
			}
			return Float.isFinite(opinion.getEpistemicUncertainty());
		}

		/**
		 * This method reads the
		 * {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}
		 * (i.e., the sufficient statistics) of the cloned network (the one passed to
		 * {@link IterativeJunctionTreeSBNAlgorithm#getDelegate()}), uses
		 * {@link IterativeJunctionTreeSBNAlgorithm#getMarginalOpinionEstimator()} to
		 * calculate the opinions, and fills the marginals of the original network
		 * (expected to contain the uncertain state -- see
		 * {@link IterativeJunctionTreeSBNAlgorithm#getUncertaintyStateName()}) so that
		 * such opinion values can be displayed in the GUI by the UnBBayes framework.
		 * 
		 * @see #onBeforeRun(IInferenceAlgorithm)
		 */
		@Override
		public void onAfterPropagate(IInferenceAlgorithm alg) {

			// current version only supports this class
			if (!(alg instanceof IterativeJunctionTreeSBNAlgorithm)) {
				logger.warn("Current version only supports instances of '{}'. Got '{}'.",
						IterativeJunctionTreeSBNAlgorithm.class, alg);
				return;
			}
			// cast the algorithm
			IterativeJunctionTreeSBNAlgorithm algorithm = (IterativeJunctionTreeSBNAlgorithm) alg;

			// extract the network with posterior probabilities
			// (i.e., the clone generated at onBeforeRun)
			ProbabilisticNetwork posteriorNet = algorithm.getDelegate().getNet();
			if (posteriorNet == null) {
				throw new IllegalStateException(
						"No network with posterior probability distribution was found. This might be a desync or class incompatibility.");
			}

			// also extract the original network
			ProbabilisticNetwork originalNet = algorithm.getNet();
			if (originalNet == null) {
				throw new IllegalStateException(
						"No network was found for the algorithm '" + algorithm + "'. The network must be specified.");
			}

			// extract map of node to summary statistics of states
			@SuppressWarnings({ "rawtypes", "unchecked" })
			Map<ProbabilisticNode, List<StatisticalSummary>> mapNodeStateStatistics = (Map) posteriorNet
					.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
			if (mapNodeStateStatistics == null || mapNodeStateStatistics.isEmpty()) {
				logger.warn("No statistics found for the marginals of the nodes in the network: {}", posteriorNet);

				// just fill with "normal" (classic) marginals
				for (Node nodeInOrigNet : originalNet.getNodes()) {

					// search the respective node in cloned net, by its name
					Node nodeInPosterior = posteriorNet.getNode(nodeInOrigNet.getName());

					if ((nodeInOrigNet instanceof TreeVariable) && (nodeInPosterior instanceof TreeVariable)) {
						// just copy the current marginals
						for (int state = 0; state < nodeInPosterior.getStatesSize(); state++) {
							((TreeVariable) nodeInOrigNet).setMarginalAt(state,
									((TreeVariable) nodeInPosterior).getMarginalAt(state));
						}
						// the uncertainty would be zero by default
					} else {
						logger.debug("Ignoring node '{}'. It was not an instance of '{}'", nodeInOrigNet,
								TreeVariable.class);
					}
				}

				return;
			}

			// the object that calculates the opinion from the statistics
			IMarginalOpinionEstimator opinionEstimator = algorithm.getMarginalOpinionEstimator();

			// fill the opinions as marginals in the original network
			for (Node nodeInOrigNet : originalNet.getNodes()) {
				if (nodeInOrigNet instanceof TreeVariable) {

					// search the respective node in cloned net, by its name
					Node nodeInPosterior = posteriorNet.getNode(nodeInOrigNet.getName());

					// extract the statistics of this node
					List<StatisticalSummary> statList = mapNodeStateStatistics.get(
							// the key should be the node in the cloned net
							nodeInPosterior);
					if (statList == null) {
						logger.warn("Posterior statistics of node '{}' was not found.", nodeInOrigNet);
						continue;
					}

					// Samples that don't vary (a node without counts, or with a great many) hold no opinion to estimate, and
					// the estimator reads them as evidence or gives no number (#562). Such a node shows its average.
					IOpinionDTO opinion = isVarying(statList) ? opinionEstimator.getOpinion(nodeInOrigNet, statList) : null;
					if (opinion == null || !isNumber(opinion)) {
						for (int state = 0; state < statList.size(); state++) {
							((TreeVariable) nodeInOrigNet).setMarginalAt(state, (float) statList.get(state).getMean());
						}
						((TreeVariable) nodeInOrigNet).setMarginalAt(
								nodeInOrigNet.getStateIndex(algorithm.getUncertaintyStateName()), 0f);
						continue;
					}

					// fill marginals with the above opinion
					List<Float> opinionMarginals = opinion.getMarginals();
					// the size of the marginal list should match with the number of states
					// (without the uncertainty state, though)
					for (int state = 0; state < opinionMarginals.size(); state++) {
						((TreeVariable) nodeInOrigNet).setMarginalAt(state, opinionMarginals.get(state));
					}

					// fill the uncertainty state
					((TreeVariable) nodeInOrigNet).setMarginalAt(
							// It's expected to be the last state,
							// but let's search by its name,
							// for precaution.
							nodeInOrigNet.getStateIndex(algorithm.getUncertaintyStateName()),
							// getEpistemicUncertainty is the "uncertainty" value
							opinion.getEpistemicUncertainty());

				} else {
					logger.debug("Ignoring node '{}'. It was not an instance of '{}'", nodeInOrigNet,
							TreeVariable.class);
				}
			}
		}

		/**
		 * Perform the same of {@link #onAfterPropagate(IInferenceAlgorithm)} (i.e.,
		 * fill the marginals with subjective opinions found at
		 * {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}).
		 * Then, also make sure the {@link TreeVariable#copyMarginal()} so that the
		 * prior probabilities/opinions are backed-up.
		 */
		@Override
		public void onAfterRun(IInferenceAlgorithm algorithm) {

			this.onAfterPropagate(algorithm);

			// backup prior opinions/probabilities
			for (Node node : algorithm.getNetwork().getNodes()) {
				if (node instanceof TreeVariable) {
					((TreeVariable) node).copyMarginal();
				}
			}
		}

		/**
		 * Make sure to reset the evidence of original and cloned networks.
		 */
		@Override
		public void onBeforeReset(IInferenceAlgorithm algorithm) {

			// reset the evidence on original net
			// regardless of the clone
			for (Node node : algorithm.getNetwork().getNodes()) {
				if (node instanceof TreeVariable) {
					((TreeVariable) node).resetEvidence();
					((TreeVariable) node).restoreMarginal();
				}
			}

			// now handle the clone
			if (algorithm instanceof IterativeJunctionTreeSBNAlgorithm) {
				// reset the evidence on clone net
				for (Node clonedNode : ((IterativeJunctionTreeSBNAlgorithm) algorithm).getDelegate().getNet()
						.getNodes()) {
					if (clonedNode instanceof TreeVariable) {
						// reset the evidence of the clone node
						((TreeVariable) clonedNode).resetEvidence();
					}
				}
			}

		}

		/**
		 * Make sure the evidence in the original network is copied to the cloned
		 * network
		 */
		@Override
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			if (algorithm instanceof IterativeJunctionTreeSBNAlgorithm) {

				// extract the cloned net
				ProbabilisticNetwork clonedNet = ((IterativeJunctionTreeSBNAlgorithm) algorithm).getDelegate().getNet();

				// extract the original net too
				ProbabilisticNetwork origNet = ((IterativeJunctionTreeSBNAlgorithm) algorithm).getNet();

				// extract the error margin to use when comparing probabilities
				float errorMargin = ((IterativeJunctionTreeSBNAlgorithm) algorithm).getProbErrorMargin();

				// copy the evidence in original network to the cloned network
				for (Node origNode : origNet.getNodes()) {

					// find the node in the cloned network, by name
					Node clonedNode = clonedNet.getNode(origNode.getName());

					// copy the evidence, likelihood vector,
					// and array of parents in the likelihood vector
					if ((origNode instanceof TreeVariable) && (clonedNode instanceof TreeVariable)) {

						// copy hard evidence
						if (((TreeVariable) origNode).hasEvidence()) {

							// if marginal at the evidence state is zero (with some error margin),
							// then this was a negative evidence
							boolean isNegative = Math.abs(((TreeVariable) origNode)
									.getMarginalAt(((TreeVariable) origNode).getEvidence())) < errorMargin;

							((TreeVariable) clonedNode).addFinding(((TreeVariable) origNode).getEvidence(), isNegative);

						}

						// also copy virtual evidence
						if (((TreeVariable) origNode).hasLikelihood()) {
							((TreeVariable) clonedNode).addLikeliHood(((TreeVariable) origNode).getLikelihood(),
									((TreeVariable) origNode).getLikelihoodParents());
						}
					} else {
						logger.warn("Could not copy evidence: node {} expected to be a {}", origNode,
								TreeVariable.class);
					}
				}
			}
		}

		@Override
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			// Nothing to run
		}

	};

	/**
	 * Default constructor made visible for easy inheritance
	 */
	public IterativeJunctionTreeSBNAlgorithm() {
		this(new IterativeSecondOrderJunctionTreeAlgorithm());
	}

	/**
	 * Constructor initializing fields from superclass.
	 * 
	 * @param delegate : the object to delegate the operations.
	 */
	public IterativeJunctionTreeSBNAlgorithm(IterativeSecondOrderJunctionTreeAlgorithm delegate) {
		this.delegate = delegate;
		init();
	}

	/**
	 * @return the delegate
	 */
	public IterativeSecondOrderJunctionTreeAlgorithm getDelegate() {
		return delegate;
	}

	/**
	 * @param delegate the delegate to set
	 */
	public void setDelegate(IterativeSecondOrderJunctionTreeAlgorithm delegate) {
		this.delegate = delegate;
	}

	/**
	 * This is called in the constructor in order to initialize attributes
	 */
	protected void init() {

		if (this.delegate == null) {
			this.delegate = new IterativeSecondOrderJunctionTreeAlgorithm();
		}

		// reset listeners -- clear "garbage"
		this.removeInferencceAlgorithmListener(null);

		// include listeners that will be called before compilation.
		this.addInferencceAlgorithmListener(DEFAULT_SBN_ALGORITHM_LISTENER);

		logger.debug("Initiated algorithm {}", this);
	}

	/**
	 * Takes the uncertainty state off the nodes again, also after a compile that failed. Does nothing if they don't have it
	 * now (#54).
	 */
	@Override
	public void returnToEditing() {
		if (netWithUncertaintyStates != null) {
			removeUncertaintyStates(netWithUncertaintyStates);
		}
		delegate.returnToEditing();
	}

	/**
	 * @param graph : the "uncertainty" state will be included at the end of all
	 *              nodes in this graph. The CPTs will be also backed-up by invoking
	 *              {@link PotentialTable#copyData()}.
	 */
	public void addUncertaintyStates(Graph graph) {

		if (graph == null) {
			throw new IllegalArgumentException("A null network was provided.");
		}

		// extract the name of the state to append: "uncertainty"
		String stateToAppend = getUncertaintyStateName();

		// Backup the values in the CPT before appending any state.
		// We must run this in the beginning because appending a state
		// to a parent will affect its children's CPTs.
		logger.debug("Making a backup of the CPTs...");
		for (Node node : graph.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				((ProbabilisticNode) node).getProbabilityFunction().copyData();
			}
		}

		netWithUncertaintyStates = graph; // before the first change, so that a failure halfway is undone too

		// Append as the last state of all nodes
		for (Node node : graph.getNodes()) {
			if (node instanceof TreeVariable) {

				if (node.getStateAt(node.getStatesSize() - 1).equals(stateToAppend)) {
					// Duplicates should not be included at the end
					continue;
				}
				node.appendState(stateToAppend);

				// ensure the array of marginals can handle the size of
				// new marginals + the uncertainty state
				((TreeVariable) node).initMarginalList();

				// also make sure the list of standard deviation is clean
				double[] stdev = new double[node.getStatesSize()];
				double[] origstdev = node.getStandardDeviation();
				if (origstdev != null) {
					System.arraycopy(origstdev, 0, stdev, 0, Math.min(origstdev.length, stdev.length));
				} else {
					Arrays.fill(stdev, 0d);
				}
				node.setStandardDeviation(stdev);

				// make sure the backup list of marginals is also initialized
				// TODO Check for collateral effects.
				((TreeVariable) node).copyMarginal();
			}
		}

		logger.debug("Added state '{}' to nodes in network '{}'", stateToAppend, graph);
	}

	/**
	 * Performs the inverse of {@link #addUncertaintyStates(Graph)}.
	 * 
	 * @param graph : the "uncertainty" state will be removed from this network. We
	 *              expect the "uncertainty" state to be the last states of each
	 *              nodes. The CPTs will be restored with
	 *              {@link PotentialTable#restoreData()}.
	 */
	public void removeUncertaintyStates(Graph graph) {

		if (graph == null) {
			throw new IllegalArgumentException("A null network was provided.");
		}

		// extract the name of the state to append: "uncertainty"
		String stateToRemove = getUncertaintyStateName();

		// Append as the last state of all nodes
		for (Node node : graph.getNodes()) {
			// assume that the uncertainty state is the last state
			if (node.getStateAt(node.getStatesSize() - 1).equalsIgnoreCase(stateToRemove)) {
				node.removeLastState();
			} else {
				// log the problem, but keep running
				logger.warn("The last state of the node '{}' was expected to be '{}', but was '{}'.", node,
						stateToRemove, node.getStateAt(node.getStatesSize() - 1));
			}
		}

		if (graph == netWithUncertaintyStates) {
			netWithUncertaintyStates = null;
		}

		// Clean the statistics of the marginals
		// so that GUI won't display the red interval bar.
		clearStatistics(graph);

		logger.debug("Removed the state '{}' from network {}", stateToRemove, graph);

		// Revert the CPTs, because removing the states may have
		// changed its content automatically
		// (depending on the marginalization algorithm).
		logger.debug("Restoring the CPTs...");
		for (Node node : graph.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				((ProbabilisticNode) node).getProbabilityFunction().restoreData();
			}
		}
	}

	/**
	 * Clears the sufficient statistics used to calculate intervals in second-order
	 * Bayes nets.
	 * 
	 * @param graph : the network to clear the statistics
	 * 
	 * @see IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME
	 * @see TreeVariable#setStandardDeviation(double[])
	 */
	public void clearStatistics(Graph graph) {

		if (graph == null) {
			logger.warn("A null network was provided");
			return;
		}

		// remove the summary statistics
		graph.removeProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);

		// also clean the legacy array of standard deviations
		// (for backward compatibility)
		for (Node node : graph.getNodes()) {
			if (node instanceof TreeVariable) {
				node.setMean(null);
				node.setStandardDeviation(null);
			}
		}
	}

	@Override
	public String getName() {
		return "Monte-Carlo SBN";
	}

	/**
	 * @return the name to be used for the subjective opinion's uncertainty
	 *         parameter. Default is "uncertainty".
	 */
	public String getUncertaintyStateName() {
		return uncertaintyStateName;
	}

	/**
	 * @param uncertaintyStateName : the name to be used for the subjective
	 *                             opinion's uncertainty parameter. Default is
	 *                             "uncertainty".
	 */
	public void setUncertaintyStateName(String uncertaintyStateName) {
		this.uncertaintyStateName = uncertaintyStateName;
	}

	/**
	 * @return the object that will calculate posterior opinions based on statistics
	 *         at
	 *         {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME})
	 * 
	 * 
	 * @see org.apache.commons.math3.stat.descriptive.DescriptiveStatistics
	 * 
	 */
	public IMarginalOpinionEstimator getMarginalOpinionEstimator() {
		return marginalOpinionEstimator;
	}

	/**
	 * @param marginalOpinionEstimator : the object that will calculate posterior
	 *                                 opinions based on statistics at
	 *                                 {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME})
	 * 
	 * 
	 * @see org.apache.commons.math3.stat.descriptive.DescriptiveStatistics
	 */
	public void setMarginalOpinionEstimator(IMarginalOpinionEstimator marginalOpinionEstimator) {
		this.marginalOpinionEstimator = marginalOpinionEstimator;
	}

	/**
	 * @see java.lang.Object#hashCode()
	 * @see #getDelegate()
	 */
	@Override
	public int hashCode() {
		return delegate.hashCode();
	}

	/**
	 * @see java.lang.Object#equals(java.lang.Object)
	 * @see #getDelegate()
	 */
	@Override
	public boolean equals(Object obj) {
		return delegate.equals(obj);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getDescription()
	 * @see #getDelegate()
	 */
	@Override
	public String getDescription() {
		return delegate.getDescription();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#run()
	 * @see #getDelegate()
	 */
	@Override
	public void run() throws IllegalStateException {
		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}

		// asked before run(), which propagates with what the nodes have
		boolean hadEvidence = hasAnyEvidence(false);
		boolean hadLikelihood = hasAnyEvidence(true);

		delegate.run();

		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}

		// The opinions come from sampling, which only a propagation does: without one, every node shows no uncertainty (#562)
		// The sampling can't take a likelihood yet: such a compile shows the answer of the junction tree, as before
		if (!hadLikelihood) {
			this.propagate();
		}
		// what reset() goes back to is the answer without evidence, which this isn't if there was some
		opinionsAtCompile = hadEvidence ? null : opinionsOnScreen();
	}

	/** @return true if a node of the network has a likelihood or, unless only those count, a finding */
	private boolean hasAnyEvidence(boolean likelihoodsOnly) {
		if (getNet() == null) {
			return false;
		}
		for (Node node : getNet().getNodes()) {
			if (node instanceof TreeVariable
					&& (((TreeVariable) node).hasLikelihood() || !likelihoodsOnly && ((TreeVariable) node).hasEvidence())) {
				return true;
			}
		}
		return false;
	}

	/** @return what each node of the network shows now */
	private Map<TreeVariable, float[]> opinionsOnScreen() {
		Map<TreeVariable, float[]> ret = new HashMap<TreeVariable, float[]>();
		for (Node node : getNet().getNodes()) {
			if (node instanceof TreeVariable) {
				float[] values = new float[node.getStatesSize()];
				for (int state = 0; state < values.length; state++) {
					values[state] = ((TreeVariable) node).getMarginalAt(state);
				}
				ret.put((TreeVariable) node, values);
			}
		}
		return ret;
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#reset()
	 * @see #getDelegate()
	 */
	@Override
	public void reset() {
		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}

		delegate.reset();

		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onAfterReset(this);
		}

		if (opinionsAtCompile == null) {
			// Compiled with evidence: sample once without it, and keep that for the next resets
			propagate();
			opinionsAtCompile = opinionsOnScreen();
			return;
		}

		// Back to what Compile showed (#562). Sampling again would give other numbers each time.
		for (Map.Entry<TreeVariable, float[]> each : opinionsAtCompile.entrySet()) {
			for (int state = 0; state < each.getValue().length; state++) {
				each.getKey().setMarginalAt(state, each.getValue()[state]);
			}
		}
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#propagate()
	 * @see #getDelegate()
	 */
	@Override
	public void propagate() {
		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}

		delegate.propagate();

		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#propagate(unbbayes.prs.bn.Clique,
	 *      boolean @see #getDelegate()
	 */
	@Override
	public void propagate(Clique rootOfSubtree, boolean isToUpdateMarginals) {
		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}

		delegate.propagate(rootOfSubtree, isToUpdateMarginals);

		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}

	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#propagate(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void propagate(boolean resampleCPT) {
		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}

		delegate.propagate(resampleCPT);

		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
	}

	/**
	 * @see java.lang.Object#toString()
	 * @see #getDelegate()
	 */
	@Override
	public String toString() {
		return delegate.toString();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getMaxIterations()
	 * @see #getDelegate()
	 */
	@Override
	public int getMaxIterations() {
		return delegate.getMaxIterations();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setMaxIterations(int)
	 * @see #getDelegate()
	 */
	@Override
	public void setMaxIterations(int maxIterations) {
		delegate.setMaxIterations(maxIterations);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getSeed()
	 * @see #getDelegate()
	 */
	@Override
	public Integer getSeed() {
		return delegate.getSeed();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setSeed(Integer)
	 * @see #getDelegate()
	 */
	@Override
	public void setSeed(Integer seed) {
		delegate.setSeed(seed);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getMaxTimeMillis()
	 * @see #getDelegate()
	 */
	@Override
	public long getMaxTimeMillis() {
		return delegate.getMaxTimeMillis();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setMaxTimeMillis(long)
	 * @see #getDelegate()
	 */
	@Override
	public void setMaxTimeMillis(long maxTimeMillis) {
		delegate.setMaxTimeMillis(maxTimeMillis);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getInitialVirtualCounts()
	 * @see #getDelegate()
	 */
	@Override
	public float getInitialVirtualCounts() {
		return delegate.getInitialVirtualCounts();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setInitialVirtualCounts(float)
	 * @see #getDelegate()
	 */
	@Override
	public void setInitialVirtualCounts(float initialVirtualCounts) {
		delegate.setInitialVirtualCounts(initialVirtualCounts);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#isToPropagateOnFirstRun()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToPropagateOnFirstRun() {
		return delegate.isToPropagateOnFirstRun();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setToPropagateOnFirstRun(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToPropagateOnFirstRun(boolean isToPropagateOnFirstRun) {
		delegate.setToPropagateOnFirstRun(isToPropagateOnFirstRun);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getLogger()
	 * @see #getDelegate()
	 */
	@Override
	public org.apache.log4j.Logger getLogger() {
		return delegate.getLogger();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setLogger(org.apache.log4j.Logger)
	 * @see #getDelegate()
	 */
	@Override
	public void setLogger(org.apache.log4j.Logger logger) {
		delegate.setLogger(logger);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#isToPropagateOriginalTableAfterSecondOrderPropagation()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToPropagateOriginalTableAfterSecondOrderPropagation() {
		return delegate.isToPropagateOriginalTableAfterSecondOrderPropagation();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setToPropagateOriginalTableAfterSecondOrderPropagation(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToPropagateOriginalTableAfterSecondOrderPropagation(
			boolean isToPropagateOriginalTableAfterSecondOrderPropagation) {
		delegate.setToPropagateOriginalTableAfterSecondOrderPropagation(
				isToPropagateOriginalTableAfterSecondOrderPropagation);
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#getVirtualCountMultiplier()
	 * @see #getDelegate()
	 */
	@Override
	public float getVirtualCountMultiplier() {
		return delegate.getVirtualCountMultiplier();
	}

	/**
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#setVirtualCountMultiplier(float)
	 * @see #getDelegate()
	 */
	@Override
	public void setVirtualCountMultiplier(float virtualCountMultiplier) {
		delegate.setVirtualCountMultiplier(virtualCountMultiplier);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#initInternalIdentificators()
	 * @see #getDelegate()
	 */
	@Override
	public void initInternalIdentificators() {
		delegate.initInternalIdentificators();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#sortDecisionNodes(unbbayes.prs.Graph)
	 * @see #getDelegate()
	 */
	@Override
	public List<INode> sortDecisionNodes(Graph graph) throws Exception {
		return delegate.sortDecisionNodes(graph);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#ensureState(unbbayes.prs.Graph)
	 * @see #getDelegate()
	 */
	@Override
	public void ensureState(Graph net) {
		delegate.ensureState(net);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#updateCliqueAndSeparatorInternalIdentificators(unbbayes.prs.bn.IJunctionTree)
	 * @see #getDelegate()
	 */
	@Override
	public void updateCliqueAndSeparatorInternalIdentificators(IJunctionTree junctionTree) {
		delegate.updateCliqueAndSeparatorInternalIdentificators(junctionTree);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#moralize(unbbayes.prs.bn.ProbabilisticNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public void moralize(ProbabilisticNetwork net) {
		delegate.moralize(net);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#triangulate(unbbayes.prs.bn.ProbabilisticNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public List<INode> triangulate(ProbabilisticNetwork net) {
		return delegate.triangulate(net);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#resetEvidences(unbbayes.prs.bn.SingleEntityNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public void resetEvidences(SingleEntityNetwork net) {
		delegate.resetEvidences(net);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#updateMarginals(unbbayes.prs.bn.ProbabilisticNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public void updateMarginals(ProbabilisticNetwork net) {
		delegate.updateMarginals(net);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#makeAdjacents(unbbayes.prs.bn.ProbabilisticNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public void makeAdjacents(ProbabilisticNetwork net) {
		delegate.makeAdjacents(net);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#addVirtualNode(unbbayes.prs.Graph,
	 *      java.util.List)
	 * @see #getDelegate()
	 */
	@Override
	public INode addVirtualNode(Graph graph, List<INode> parentNodes) throws Exception {
		return delegate.addVirtualNode(graph, parentNodes);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#clearVirtualNodes()
	 * @see #getDelegate()
	 */
	@Override
	public void clearVirtualNodes() {
		delegate.clearVirtualNodes();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getJointProbability(java.util.Map)
	 * @see #getDelegate()
	 */
	@Override
	public float getJointProbability(Map<ProbabilisticNode, Integer> nodesAndStatesToConsider) {
		return delegate.getJointProbability(nodesAndStatesToConsider);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isUnspecifiedProb(java.lang.Float)
	 * @see #getDelegate()
	 */
	@Override
	public boolean isUnspecifiedProb(Float value) {
		return delegate.isUnspecifiedProb(value);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getResolvedState(java.util.List)
	 * @see #getDelegate()
	 */
	@Override
	public Integer getResolvedState(List<Float> prob) {
		return delegate.getResolvedState(prob);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setAsPermanentEvidence(java.util.Map,
	 *      boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setAsPermanentEvidence(Map<INode, List<Float>> evidences, boolean isToDeleteNode) {
		delegate.setAsPermanentEvidence(evidences, isToDeleteNode);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getJunctionTree()
	 * @see #getDelegate()
	 */
	@Override
	public IJunctionTree getJunctionTree() {
		return delegate.getJunctionTree();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getJunctionTreeBuilder()
	 * @see #getDelegate()
	 */
	@Override
	public IJunctionTreeBuilder getJunctionTreeBuilder() {
		return delegate.getJunctionTreeBuilder();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setJunctionTreeBuilder(unbbayes.prs.bn.IJunctionTreeBuilder)
	 * @see #getDelegate()
	 */
	@Override
	public void setJunctionTreeBuilder(IJunctionTreeBuilder junctionTreeBuilder) {
		delegate.setJunctionTreeBuilder(junctionTreeBuilder);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getVerifyConsistencyCommandList()
	 * @see #getDelegate()
	 */
	@Override
	public List<IJunctionTreeCommand> getVerifyConsistencyCommandList() {
		return delegate.getVerifyConsistencyCommandList();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setVerifyConsistencyCommandList(java.util.List)
	 * @see #getDelegate()
	 */
	@Override
	public void setVerifyConsistencyCommandList(List<IJunctionTreeCommand> verifyConsistencyCommandList) {
		if (delegate == null) {
			logger.warn("Setter called before initializing delegate object. Ignoring...");
			return;
		}
		delegate.setVerifyConsistencyCommandList(verifyConsistencyCommandList);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getSortedDecisionNodes()
	 * @see #getDelegate()
	 */
	@Override
	public List<INode> getSortedDecisionNodes() {
		return delegate.getSortedDecisionNodes();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setSortedDecisionNodes(java.util.List)
	 * @see #getDelegate()
	 */
	@Override
	public void setSortedDecisionNodes(List<INode> orderedDecisionNodes) {
		delegate.setSortedDecisionNodes(orderedDecisionNodes);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getVirtualNodePrefix()
	 * @see #getDelegate()
	 */
	@Override
	public String getVirtualNodePrefix() {
		return delegate.getVirtualNodePrefix();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setVirtualNodePrefix(java.lang.String)
	 * @see #getDelegate()
	 */
	@Override
	public void setVirtualNodePrefix(String virtualNodePrefix) {
		delegate.setVirtualNodePrefix(virtualNodePrefix);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getVirtualNodesToCliquesAndSeparatorsMap()
	 * @see #getDelegate()
	 */
	@Override
	public Map<INode, Collection<IRandomVariable>> getVirtualNodesToCliquesAndSeparatorsMap() {
		return delegate.getVirtualNodesToCliquesAndSeparatorsMap();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setVirtualNodesToCliquesAndSeparatorsMap(java.util.Map)
	 * @see #getDelegate()
	 */
	@Override
	public void setVirtualNodesToCliquesAndSeparatorsMap(Map<INode, Collection<IRandomVariable>> virtualNodes) {
		delegate.setVirtualNodesToCliquesAndSeparatorsMap(virtualNodes);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getVirtualNodePositionRandomness()
	 * @see #getDelegate()
	 */
	@Override
	public float getVirtualNodePositionRandomness() {
		return delegate.getVirtualNodePositionRandomness();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setVirtualNodePositionRandomness(float)
	 * @see #getDelegate()
	 */
	@Override
	public void setVirtualNodePositionRandomness(float virtualNodePositionRandomness) {
		delegate.setVirtualNodePositionRandomness(virtualNodePositionRandomness);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setLikelihoodExtractor(unbbayes.prs.bn.ILikelihoodExtractor)
	 * @see #getDelegate()
	 */
	@Override
	public void setLikelihoodExtractor(ILikelihoodExtractor likelihoodExtractor) {
		delegate.setLikelihoodExtractor(likelihoodExtractor);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getLikelihoodExtractor()
	 * @see #getDelegate()
	 */
	@Override
	public ILikelihoodExtractor getLikelihoodExtractor() {
		return delegate.getLikelihoodExtractor();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isAlgorithmWithNormalization()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isAlgorithmWithNormalization() {
		return delegate.isAlgorithmWithNormalization();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#cloneProbabilisticNetwork(unbbayes.prs.bn.ProbabilisticNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public ProbabilisticNetwork cloneProbabilisticNetwork(ProbabilisticNetwork originalProbabilisticNetwork) {
		return delegate.cloneProbabilisticNetwork(originalProbabilisticNetwork);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setToCalculateJointProbabilityLocally(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToCalculateJointProbabilityLocally(boolean isToCalculateJointProbabilityLocally) {
		delegate.setToCalculateJointProbabilityLocally(isToCalculateJointProbabilityLocally);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isToCalculateJointProbabilityLocally()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToCalculateJointProbabilityLocally() {
		return delegate.isToCalculateJointProbabilityLocally();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setToUseEstimatedTotalProbability(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToUseEstimatedTotalProbability(boolean isToUseEstimatedTotalProbability) {
		delegate.setToUseEstimatedTotalProbability(isToUseEstimatedTotalProbability);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isToUseEstimatedTotalProbability()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToUseEstimatedTotalProbability() {
		return delegate.isToUseEstimatedTotalProbability();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#updateCPTBasedOnCliques()
	 * @see #getDelegate()
	 */
	@Override
	public ProbabilisticNetwork updateCPTBasedOnCliques() {
		return delegate.updateCPTBasedOnCliques();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getMutualInformation(unbbayes.prs.INode,
	 *      unbbayes.prs.INode)
	 * @see #getDelegate()
	 */
	@Override
	public double getMutualInformation(INode node1, INode node2) {
		return delegate.getMutualInformation(node1, node2);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getEntropy(unbbayes.prs.INode)
	 * @see #getDelegate()
	 */
	@Override
	public double getEntropy(INode node) {
		return delegate.getEntropy(node);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isToConnectParentsWhenAbsorbingNode()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToConnectParentsWhenAbsorbingNode() {
		return delegate.isToConnectParentsWhenAbsorbingNode();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setToConnectParentsWhenAbsorbingNode(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToConnectParentsWhenAbsorbingNode(boolean isToConnectParentsWhenAbsorbingNode) {
		delegate.setToConnectParentsWhenAbsorbingNode(isToConnectParentsWhenAbsorbingNode);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getMSeparationUtility()
	 * @see #getDelegate()
	 */
	@Override
	public MSeparationUtility getMSeparationUtility() {
		return delegate.getMSeparationUtility();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setMSeparationUtility(unbbayes.util.dseparation.impl.MSeparationUtility)
	 * @see #getDelegate()
	 */
	@Override
	public void setMSeparationUtility(MSeparationUtility mseparationUtility) {
		delegate.setMSeparationUtility(mseparationUtility);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isToDeleteEmptyCliques()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToDeleteEmptyCliques() {
		return delegate.isToDeleteEmptyCliques();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setToDeleteEmptyCliques(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToDeleteEmptyCliques(boolean isToDeleteEmptyCliques) {
		delegate.setToDeleteEmptyCliques(isToDeleteEmptyCliques);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isDecisionTotalOrderRequired()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isDecisionTotalOrderRequired() {
		return delegate.isDecisionTotalOrderRequired();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setDecisionTotalOrderRequired(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setDecisionTotalOrderRequired(boolean isDecisionTotalOrderRequired) {
		delegate.setDecisionTotalOrderRequired(isDecisionTotalOrderRequired);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#supports(unbbayes.prs.Graph)
	 * @see #getDelegate()
	 */
	@Override
	public boolean supports(Graph g) {
		return delegate.supports(g);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getInferenceAlgorithm()
	 * @see #getDelegate()
	 */
	@Override
	public IInferenceAlgorithm getInferenceAlgorithm() {
		return delegate.getInferenceAlgorithm();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#isToUsePotentialTableEntropy()
	 * @see #getDelegate()
	 */
	@Override
	public boolean isToUsePotentialTableEntropy() {
		return delegate.isToUsePotentialTableEntropy();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setToUsePotentialTableEntropy(boolean)
	 * @see #getDelegate()
	 */
	@Override
	public void setToUsePotentialTableEntropy(boolean isToUsePotentialTableEntropy) {
		delegate.setToUsePotentialTableEntropy(isToUsePotentialTableEntropy);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getTranslatedFormat()
	 * @see #getDelegate()
	 */
	@Override
	public Graph getTranslatedFormat() {
		return delegate.getTranslatedFormat();
	}

	/**
	 * @return the error margin to be used when comparing probabilities. Default is:
	 *         error = 1/2 precision = 0.0001/2 = 0.00005.
	 */
	public float getProbErrorMargin() {
		return probErrorMargin;
	}

	/**
	 * @param probErrorMargin : the error margin to be used when comparing
	 *                        probabilities. Default is: error = 1/2 precision =
	 *                        0.0001/2 = 0.00005.
	 */
	public void setProbErrorMargin(float probErrorMargin) {
		this.probErrorMargin = probErrorMargin;
	}

}
