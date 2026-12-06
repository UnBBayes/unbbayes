package unbbayes.prs.sbn;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IJunctionTreeBuilder;
import unbbayes.prs.bn.ILikelihoodExtractor;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IMarginalOpinionEstimator.IOpinionDTO;
import unbbayes.util.Debug;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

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
 * For instance, this class will append a new state called "uncertainty" (see
 * {@link #getUncertaintyStateName()}) to all nodes after belief propagation,
 * and populate the marginals (i.e.,
 * {@link TreeVariable#setMarginalAt(int, float)}) with the respective
 * subjective opinions. This approach would also need to remove such states
 * before delegating to the superclass (because the additional "uncertainty"
 * state should be removed before running the stochastic simulation and junction
 * tree algorithm).
 * </p>
 * 
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 * 
 * @see org.apache.commons.math3.stat.descriptive.StatisticalSummary
 * @see IterativeSecondOrderJunctionTreeAlgorithm#propagate(boolean)
 * @see IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME
 * 
 * @deprecated use {@link IterativeJunctionTreeSBNAlgorithm} instead
 */
@Deprecated(forRemoval = true, since = "0.0.1")
public class IterativeJunctionTreeStateAppendSBNAlgorithm extends IterativeSecondOrderJunctionTreeAlgorithm {

	private IterativeSecondOrderJunctionTreeAlgorithm delegate;

	private static Logger logger = LoggerFactory.getLogger(IterativeJunctionTreeStateAppendSBNAlgorithm.class);

	private String uncertaintyStateName = "uncertainty";

	private AncestorListener returnToEditModeListener;

	private IMarginalOpinionEstimator marginalOpinionEstimator = IMarginalOpinionEstimator.getInstance();

	public static final IInferenceAlgorithmListener DEFAULT_SBN_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {

		/**
		 * Includes an additional state called "uncertainty" (it's from subjective
		 * logic's opinion)
		 */
		@Override
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {

			// this listener only supports IterativeJunctionTreeStateAppendSBNAlgorithm
			if (!(algorithm instanceof IterativeJunctionTreeStateAppendSBNAlgorithm)) {
				logger.warn("Incompatible algorithm '{}'. Skipping onAfterPropagate event...", algorithm);
				return;
			}
			IterativeJunctionTreeStateAppendSBNAlgorithm sbnAlgorithm = (IterativeJunctionTreeStateAppendSBNAlgorithm) algorithm;

			// extract the network
			ProbabilisticNetwork net = sbnAlgorithm.getNet();

			// actually add the uncertainty state for all nodes in the network
			sbnAlgorithm.addUncertaintyStates(net);

			// extract map of node to summary statistics of states
			@SuppressWarnings({ "rawtypes", "unchecked" })
			Map<ProbabilisticNode, List<StatisticalSummary>> mapNodeStateStatistics = (Map) net
					.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
			if (mapNodeStateStatistics == null || mapNodeStateStatistics.isEmpty()) {
				logger.warn("No statistics found for the marginals of the nodes in the network: {}", net);
				return;
			}

			// extract the name of the state representing the subjective uncertainty
			String uncertaintyState = sbnAlgorithm.getUncertaintyStateName();

			// Use IMarginalOpinionEstimator to calculate opinion and call
			// TreeVariable#setMarginalAt to set the values.
			IMarginalOpinionEstimator estimator = sbnAlgorithm.getMarginalOpinionEstimator();
			for (Entry<ProbabilisticNode, List<StatisticalSummary>> entry : mapNodeStateStatistics.entrySet()) {

				IOpinionDTO opinion = estimator.getOpinion(entry.getKey(), entry.getValue());

				// Extract the respective node.
				// Search by name, since they might be different objects.
				Node node = net.getNode(entry.getKey().getName());

				// extract the new marginals and epistemic uncertainty
				List<Float> newMarginals = opinion.getMarginals();
				if (node.getStatesSize() < newMarginals.size()) {
					logger.warn(
							"Marginal of node {} is expected to have the length '{}', but the node only had {} states.",
							node, opinion.getMarginals().size(), node.getStatesSize());
				} else if (node instanceof TreeVariable) {

					// actually overwrite the marginals
					for (int stateIndex = 0; stateIndex < newMarginals.size(); stateIndex++) {
						((TreeVariable) node).setMarginalAt(stateIndex, newMarginals.get(stateIndex).floatValue());
					}
					// also overwrite the uncertainty value
					int uncertaintyStateIndex = node.getStateIndex(uncertaintyState);
					if (uncertaintyStateIndex >= 0) {
						((TreeVariable) node).setMarginalAt(uncertaintyStateIndex, opinion.getEpistemicUncertainty());
					} else {
						logger.warn("Node {} did not have the opinion uncertainty state {}", node, uncertaintyState);
					}
				} else {
					logger.warn("Node {} was not a variable with marginals. Ignoring...", node);
				}
			}

			// Clean the statistics of the marginals
			// so that GUI won't display the red interval bar.
			sbnAlgorithm.clearStatistics(net);
		}

		/**
		 * Add a listener that will reset the network when returning to edit mode
		 */
		@Override
		public void onAfterRun(IInferenceAlgorithm algorithm) {

			// this listener only supports IterativeJunctionTreeStateAppendSBNAlgorithm
			if (!(algorithm instanceof IterativeJunctionTreeStateAppendSBNAlgorithm)) {
				logger.warn("Incompatible algorithm '{}'. Skipping listener event...", algorithm);
				return;
			}
			IterativeJunctionTreeStateAppendSBNAlgorithm sbnAlgorithm = (IterativeJunctionTreeStateAppendSBNAlgorithm) algorithm;

			if (sbnAlgorithm.getMediator() != null) {
				try {

					// remove first to avoid double insertion
					sbnAlgorithm.getMediator().getScreen().getNetWindowEdition()
							.removeAncestorListener(sbnAlgorithm.getReturnToEditModeListener());

					// add the listener to be triggered when returning to edit mode
					sbnAlgorithm.getMediator().getScreen().getNetWindowEdition()
							.addAncestorListener(sbnAlgorithm.getReturnToEditModeListener());

					logger.debug(
							"Included ancestor listener to screen so that it resets the network when exiting compilation mode");
				} catch (Exception e) {
					Debug.println(getClass(),
							"Could not add GUI listener to undo factorization when returning to edit mode.", e);
				}
			}

		}

		/**
		 * Remove the uncertainty states.
		 * 
		 * @see IterativeJunctionTreeStateAppendSBNAlgorithm#removeUncertaintyStates(Graph)
		 */
		@Override
		public void onBeforeReset(IInferenceAlgorithm algorithm) {

			// this listener only supports IterativeJunctionTreeStateAppendSBNAlgorithm
			if (!(algorithm instanceof IterativeJunctionTreeStateAppendSBNAlgorithm)) {
				logger.warn("Incompatible algorithm '{}'. Skipping listener event...", algorithm);
				return;
			}
			IterativeJunctionTreeStateAppendSBNAlgorithm sbnAlgorithm = (IterativeJunctionTreeStateAppendSBNAlgorithm) algorithm;

			sbnAlgorithm.removeUncertaintyStates(sbnAlgorithm.getNetwork());
		}

		@Override
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			// perform the same of onBeforeReset
			onBeforeReset(algorithm);
		}

		@Override
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			// do nothing
		}

		@Override
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			// do nothing
		}
	};

	/**
	 * Default constructor made visible for easy inheritance
	 */
	public IterativeJunctionTreeStateAppendSBNAlgorithm() {
		this(new IterativeSecondOrderJunctionTreeAlgorithm());
	}

	/**
	 * Constructor initializing fields from superclass.
	 * 
	 * @param delegate : the object to delegate the operations.
	 */
	public IterativeJunctionTreeStateAppendSBNAlgorithm(IterativeSecondOrderJunctionTreeAlgorithm delegate) {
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

	public AncestorListener getReturnToEditModeListener() {
		if (returnToEditModeListener == null) {
			returnToEditModeListener = new AncestorListener() {
				@Override
				public void ancestorRemoved(AncestorEvent event) {
					// Nothing to perform
					logger.debug("ancestorRemoved: {}", event);
				}

				@Override
				public void ancestorMoved(AncestorEvent event) {
					// Nothing to perform
					logger.debug("ancestorMoved: {}", event);
				}

				/**
				 * This is called when the card layout sets the edit mode pane visible. So, it
				 * is being used to undo factorization when user goes from compiled mode to edit
				 * mode
				 */
				@Override
				public void ancestorAdded(AncestorEvent event) {
					logger.debug("ancestorAdded: {}", event);
					removeUncertaintyStates(getNet());
				}
			};

			logger.debug("Created new ancestor listener that removes the uncertainty states from the nodes.");
		}
		return returnToEditModeListener;
	}

	/**
	 * @param graph : the "uncertainty" state will be included at the end of all
	 *              nodes in this graph.
	 */
	public void addUncertaintyStates(Graph graph) {

		if (graph == null) {
			throw new IllegalArgumentException("A null network was provided.");
		}

		// extract the name of the state to append: "uncertainty"
		String stateToAppend = getUncertaintyStateName();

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
				double[] origstdev = node.getStandardDeviation();
				double[] stdev = new double[node.getStatesSize()];
				Arrays.fill(stdev, 0d);
				System.arraycopy(origstdev, 0, stdev, 0, Math.min(origstdev.length, stdev.length));
				node.setStandardDeviation(stdev);

				// make sure the backup list of marginals is also initialized
				((TreeVariable) node).copyMarginal();
			}
		}

		logger.debug("Added state '{}' to nodes in network '{}'", stateToAppend, graph);
	}

	/**
	 * Performs the inverse of {@link #addUncertaintyStates(Graph)}
	 * 
	 * @param graph : the "uncertainty" state will be removed from this network. We
	 *              expect the "uncertainty" state to be the last states of each
	 *              nodes.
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

		// Clean the statistics of the marginals
		// so that GUI won't display the red interval bar.
		clearStatistics(graph);

		logger.debug("Removed the state '{}' from network {}", stateToRemove, graph);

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

		delegate.run();

		for (IInferenceAlgorithmListener listener : this.getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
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
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setNetwork(unbbayes.prs.Graph)
	 * @see #getDelegate()
	 */
	@Override
	public void setNetwork(Graph g) throws IllegalArgumentException {
		delegate.setNetwork(g);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getNetwork()
	 * @see #getDelegate()
	 */
	@Override
	public Graph getNetwork() {
		return delegate.getNetwork();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getNet()
	 * @see #getDelegate()
	 */
	@Override
	public ProbabilisticNetwork getNet() {
		return delegate.getNet();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setNet(unbbayes.prs.bn.ProbabilisticNetwork)
	 * @see #getDelegate()
	 */
	@Override
	public void setNet(ProbabilisticNetwork net) {
		delegate.setNet(net);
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
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getOptionPanel()
	 * @see #getDelegate()
	 */
	@Override
	public InferenceAlgorithmOptionPanel getOptionPanel() {
		return delegate.getOptionPanel();
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setOptionPanel(unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel)
	 * @see #getDelegate()
	 */
	@Override
	public void setOptionPanel(InferenceAlgorithmOptionPanel optionPanel) {
		delegate.setOptionPanel(optionPanel);
	}

	/**
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getMediator()
	 * @see #getDelegate()
	 */
	@Override
	public INetworkMediator getMediator() {
		return delegate.getMediator();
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
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setMediator(unbbayes.controller.INetworkMediator)
	 * @see #getDelegate()
	 */
	@Override
	public void setMediator(INetworkMediator mediator) {
		delegate.setMediator(mediator);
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

}
