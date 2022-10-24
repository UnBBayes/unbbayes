package unbbayes.prs.sbn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IMarginalOpinionEstimator.IOpinionDTO;
import unbbayes.util.Debug;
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
 * posterior marginal opinions, and invoke GUI classes/methods to display such
 * beliefs in GUI.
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

	private static Logger logger = LoggerFactory.getLogger(IterativeJunctionTreeSBNAlgorithm.class);

	private String uncertaintyStateName = "uncertainty";

	private AncestorListener returnToEditModeListener;

	private IMarginalOpinionEstimator marginalOpinionEstimator = IMarginalOpinionEstimator.getInstance();

	/**
	 * Default constructor made visible for easy inheritance
	 */
	public IterativeJunctionTreeSBNAlgorithm() {
		init();
	}

	/**
	 * Constructor initializing fields from superclass.
	 * 
	 * @param net
	 * @param maxIterations
	 * @param maxTimeMillis
	 */
	public IterativeJunctionTreeSBNAlgorithm(ProbabilisticNetwork net, int maxIterations, long maxTimeMillis) {
		super(net, maxIterations, maxTimeMillis);
		init();
	}

	/**
	 * This is called in the constructor in order to initialize attributes
	 */
	protected void init() {

		List<IInferenceAlgorithmListener> algorithmListeners = getInferenceAlgorithmListeners();
		if (algorithmListeners == null) {
			// make sure it is initialized, if it's not initialized yet
			algorithmListeners = new ArrayList<>();
			setInferenceAlgorithmListeners(algorithmListeners);
		}

		// include listeners that will be called before compilation
		algorithmListeners.add(new IInferenceAlgorithmListener() {

			/**
			 * Includes an additional state called "uncertainty" (it's from subjective
			 * logic's opinion)
			 */
			@Override
			public void onAfterPropagate(IInferenceAlgorithm algorithm) {

				// extract the network
				Graph graph = algorithm.getNetwork();
				if (!(graph instanceof Network)) {
					logger.warn("Current implementation only supports {}. Obtained: {}.", Network.class, graph);
					return;
				}
				Network net = (Network) algorithm.getNetwork();

				// actually add the uncertainty state for all nodes in the network
				addUncertaintyStates(net);

				// extract map of node to summary statistics of states
				@SuppressWarnings({ "rawtypes", "unchecked" })
				Map<ProbabilisticNode, List<StatisticalSummary>> mapNodeStateStatistics = (Map) net
						.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
				if (mapNodeStateStatistics == null || mapNodeStateStatistics.isEmpty()) {
					logger.warn("No statistics found for the marginals of the nodes in the network: {}", net);
					return;
				}

				// Use IMarginalOpinionEstimator to calculate opinion and call
				// TreeVariable#setMarginalAt to set the values.
				IMarginalOpinionEstimator estimator = getMarginalOpinionEstimator();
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
						int uncertaintyStateIndex = node.getStateIndex(getUncertaintyStateName());
						if (uncertaintyStateIndex >= 0) {
							((TreeVariable) node).setMarginalAt(uncertaintyStateIndex,
									opinion.getEpistemicUncertainty());
						} else {
							logger.warn("Node {} did not have the opinion uncertainty state {}", node,
									getUncertaintyStateName());
						}
					} else {
						logger.warn("Node {} was not a variable with marginals. Ignoring...", node);
					}
				}

				// Clean the statistics of the marginals
				// so that GUI won't display the red interval bar.
				net.removeProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
			}

			/**
			 * Add a listener that will reset the network when returning to edit mode
			 */
			@Override
			public void onAfterRun(IInferenceAlgorithm algorithm) {
				if (getMediator() != null) {
					try {
						getMediator().getScreen().getNetWindowEdition()
								.removeAncestorListener(getReturnToEditModeListener()); // avoid double insertion
						getMediator().getScreen().getNetWindowEdition()
								.addAncestorListener(getReturnToEditModeListener());
					} catch (Exception e) {
						Debug.println(getClass(),
								"Could not add GUI listener to undo factorization when returning to edit mode.", e);
					}
				}

			}

			/**
			 * Remove the uncertainty states.
			 * 
			 * @see IterativeJunctionTreeSBNAlgorithm#removeUncertaintyStates(Graph)
			 */
			@Override
			public void onBeforeReset(IInferenceAlgorithm algorithm) {
				removeUncertaintyStates(algorithm.getNetwork());
			}

			@Override
			public void onBeforePropagate(IInferenceAlgorithm algorithm) {
				// do nothing
			}

			@Override
			public void onBeforeRun(IInferenceAlgorithm algorithm) {
				// do nothing
			}

			@Override
			public void onAfterReset(IInferenceAlgorithm algorithm) {
				// do nothing
			}
		});

	}

	public AncestorListener getReturnToEditModeListener() {
		if (returnToEditModeListener == null) {
			returnToEditModeListener = new AncestorListener() {
				@Override
				public void ancestorRemoved(AncestorEvent event) {
					// Nothing to perform
				}

				@Override
				public void ancestorMoved(AncestorEvent event) {
					// Nothing to perform
				}

				/**
				 * This is called when the card layout sets the edit mode pane visible. So, it
				 * is being used to undo factorization when user goes from compiled mode to edit
				 * mode
				 */
				@Override
				public void ancestorAdded(AncestorEvent event) {
					removeUncertaintyStates(getNet());
				}
			};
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
			// Duplicates are acceptable
			node.appendState(stateToAppend);
			logger.debug("Added state '{}' to node '{}'", stateToAppend, node);
		}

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

}
