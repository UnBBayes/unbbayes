package unbbayes.prs.bn;

import org.apache.commons.math3.random.RandomGenerator;
import org.apache.commons.math3.random.Well19937c;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.apache.commons.math3.stat.descriptive.SummaryStatistics;
import org.apache.log4j.Logger;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.DirichletSampler;
import unbbayes.util.ResourceController;
import unbbayes.prs.bn.resources.BnResources;
import java.text.MessageFormat;
import java.util.ResourceBundle;

/**
 * This is an extension to {@link JunctionTreeAlgorithm} in order to support
 * inference (calculation of joint probability and evidence propagation) of
 * second order Bayes net (Bayes net with CPTs representing a probability
 * distribution instead of a single conditional probability). This version only
 * supports discrete variables, and the higher order CPTs are expected to be
 * count tables (parameters of Dirichlet-multinomial distribution) which should
 * be accessible from
 * {@link unbbayes.prs.bn.ProbabilisticNetwork#getProperty(String)}, with the
 * property name being {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} +
 * {@link unbbayes.prs.INode#getName()}. Means and standard deviations of
 * marginals will be stored in {@link Node#setMean(double[])} and
 * {@link Node#setStandardDeviation(double[])}.
 * 
 * @author Shou Matsumoto
 * @see CountCompatibleNetIO
 */
public class IterativeSecondOrderJunctionTreeAlgorithm
		extends JunctionTreeAlgorithm {

	/**
	 * Invoking {@link #getNet()} and {@link Network#getProperty(String)} with
	 * this parameter will return {@link Map} of {@link ProbabilisticNode} to
	 * {@link List} (in which index is node's possible state) of
	 * {@link org.apache.commons.math3.stat.descriptive.StatisticalSummary}
	 * 
	 * @see #propagate()
	 * @see Node#getStandardDeviation()
	 * @see Node#getMean()
	 */
	public static final String STATE_SUMMARY_STATISTICS_PROPERTY_NAME = IterativeSecondOrderJunctionTreeAlgorithm.class
			.getName() + "node.state.summaryStatistics";

	private int maxIterations = 100;

	private long maxTimeMillis = 60000;

	private float initialVirtualCounts = 1;

	private boolean isToPropagateOnFirstRun = false;

	private Logger logger = Logger.getLogger(getClass());

	private boolean isToPropagateOriginalTableAfterSecondOrderPropagation = true;

	private float virtualCountMultiplier = 1f;

	/** Seed of the CPT sampling; null means a non-reproducible, clock-based seed. */
	private Integer seed = null;

	/** Random generator of the current propagation; null when {@link #seed} is null. */
	private RandomGenerator random = null;

	/**
	 * True while {@link #propagate(boolean)} runs. {@link #run()} and
	 * {@link #reset()} check it so that they do not start a nested second order
	 * propagation (#178).
	 */
	private transient boolean isInSecondOrderPropagation = false;

	/** True while the network is compiled with the random tables of a sample. */
	private transient boolean isCompilingSample = false;

	/**
	 * The junction tree that the last full compilation in
	 * {@link #resampleCPTs(boolean, ProbabilisticNetwork, Map, Map, Set, Map)}
	 * built during the current second order propagation, or null before it
	 * (#840). Later iterations of the same propagation put their sampled CPTs
	 * into this tree instead of compiling the network again.
	 * 
	 * @see #reuseCompiledJunctionTree()
	 */
	private transient IJunctionTree compiledJunctionTree = null;

	/**
	 * The nodes of the network when {@link #compiledJunctionTree} was
	 * compiled, to detect a change of structure (a virtual node, say) that
	 * calls for a new compilation (#840).
	 */
	private transient List<Node> compiledNodes = null;

	/**
	 * This listener can be used if you want the algorithm to remove entries in
	 * the summary statistics (see {@link Network#getProperty(String)}
	 * {@link #STATE_SUMMARY_STATISTICS_PROPERTY_NAME}) related to nodes that
	 * are not in {@link #getNet()} anymore.
	 * 
	 * @see JunctionTreeAlgorithm#CLEAR_VIRTUAL_NODES_ALGORITHM_LISTENER
	 */
	public static final IInferenceAlgorithmListener CLEAR_STATISTICS_OF_DELETED_NODES_LISTENER = new IInferenceAlgorithmListener() {

		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
			// also clear the wrong entries
			this.onAfterPropagate(algorithm);
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Delete keys in summary statistics map (see
		 * {@link Network#getProperty(String)}
		 * {@link #STATE_SUMMARY_STATISTICS_PROPERTY_NAME}) if node is not
		 * present in the algorithm ({@link IInferenceAlgorithm#getNetwork()}).
		 */
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {

			if (algorithm == null) {
				// nothing to update
				return;
			}

			// extract the network
			Graph graph = algorithm.getNetwork();
			if (graph == null) {
				// nothing to update
				return;
			}

			// extract map of node to summary statistics of states
			@SuppressWarnings({ "rawtypes", "unchecked" })
			Map<ProbabilisticNode, List<StatisticalSummary>> mapNodeStateStatistics = (Map) graph
					.getProperty(
							IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
			if (mapNodeStateStatistics == null) {
				// nothing to update
				return;
			}

			// access the nodes in the map
			// iterate on a clone, because map will be modified in the loop
			for (ProbabilisticNode nodeInMap : new LinkedHashSet<ProbabilisticNode>(
					mapNodeStateStatistics.keySet())) {
				if (nodeInMap == null || nodeInMap.getName() == null) {
					// remove invalid entries immediately
					mapNodeStateStatistics.remove(nodeInMap);
					continue;
				}
				// check if node is in the net.
				if ((graph instanceof Network) && ((Network) graph)
						.getNodeIndex(nodeInMap.getName()) < 0) {
					// node is not in the net. Remove it
					mapNodeStateStatistics.remove(nodeInMap);
				} else {
					// find node by name
					boolean found = false;
					for (Node node : graph.getNodes()) {
						// the map can have the nodes of an earlier copy of the network
						if (SameName.same(nodeInMap, node)) {
							found = true;
							break;
						}
					}
					if (!found) {
						// node is not in the net. Remove it
						mapNodeStateStatistics.remove(nodeInMap);
					}
				}
			} // end of iteration on mapped nodes
		} // end of onAfterPropagate
	};

	/**
	 * Default constructor made visible for easy inheritance
	 */
	public IterativeSecondOrderJunctionTreeAlgorithm() {
		super();
	}

	/**
	 * Constructor initializing fields
	 * 
	 * @param net
	 *            : second order Bayes net to be compiled
	 * @param maxIterations
	 *            : maximum number of samples to generate. The sampling process
	 *            will stop if this number of iterations or maxTimeMillis is
	 *            reached.
	 * @param maxTimeMillis
	 *            : maximum time (milliseconds) to wait before stopping
	 *            samplings. The sampling process will stop if this time is
	 *            reached, or maxIterations numbers of simulations is reached.
	 * @see #run()
	 * @see #setNet(ProbabilisticNetwork)
	 * @see #setMaxIterations(int)
	 * @see #setMaxTimeMillis(long)
	 */
	public IterativeSecondOrderJunctionTreeAlgorithm(ProbabilisticNetwork net,
			int maxIterations, long maxTimeMillis) {
		this();
		this.setNet(net);
		this.maxIterations = maxIterations;
		this.maxTimeMillis = maxTimeMillis;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getName()
	 */
	public String getName() {
		return getClass().getSimpleName();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getDescription()
	 */
	public String getDescription() {
		return "Second order Bayes net inference algorithm which samples a CPT and then runs Junction Tree algorithm normally.";
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#run()
	 */
	public void run() throws IllegalStateException {
		super.run();
		if (isToPropagateOnFirstRun && !isInSecondOrderPropagation) {
			propagateWithoutListeners();
		}
	}

	/** Not for a sample: {@link #reset()} goes back to the probabilities of the network's own tables (#3365). */
	@Override
	void keepProbabilitiesWithoutFindings() {
		if (!isCompilingSample) {
			super.keepProbabilitiesWithoutFindings();
		}
	}

	/** Also true in the middle of a propagation, which compiles each sampled network and then enters the findings again. */
	@Override
	protected boolean isToKeepVirtualNodes() {
		return isInSecondOrderPropagation || super.isToKeepVirtualNodes();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#reset()
	 */
	public void reset() {
		super.reset();
		// The default listener calls reset() before each propagation with
		// evidence, including the ones done by propagate(boolean) itself. Do
		// not start a nested second order propagation then: it would back up
		// a sampled CPT as the original one (#178).
		if (isToPropagateOnFirstRun && !isInSecondOrderPropagation) {
			propagateWithoutListeners();
		}
	}

	/**
	 * Calls {@link #propagate()} with the listeners temporarily disabled.
	 * 
	 * @see #run()
	 * @see #reset()
	 */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	private void propagateWithoutListeners() {
		List<IInferenceAlgorithmListener> backup = getInferenceAlgorithmListeners();
		setInferenceAlgorithmListeners((List) Collections.emptyList());
		try {
			this.propagate();
		} finally {
			setInferenceAlgorithmListeners(backup);
		}
	}

	@Override
	public void propagate() {
		this.propagate(true);
	}

	/**
	 * This is a direct call to
	 * {@link JunctionTreeAlgorithm#propagate(Clique, boolean)}
	 */
	@Override
	public void propagate(Clique rootOfSubtree, boolean isToUpdateMarginals) {
		// must call the one in superclass, or else there will be a loop
		super.propagate(rootOfSubtree, isToUpdateMarginals);
	}

	/**
	 * Performs sampling of first-order CPTs and delegate to superclass. This
	 * will be iterated {@link #getMaxIterations()} times or until
	 * {@link #getMaxTimeMillis()} is reached.
	 * 
	 * @param resampleCPT
	 *            : if true, CPTs will be resampled based on dirichlet
	 *            distribution
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#propagate()
	 * @see #initStatMappings(boolean, ProbabilisticNetwork, Map, Map, Map, Set,
	 *      Map)
	 * @see #resampleCPTs(boolean, ProbabilisticNetwork, Map, Map, Set, Map)
	 * @see #fillStateStatistics(ProbabilisticNetwork, Map)
	 * @see #postProcess(ProbabilisticNetwork, Map, Map, Set, Map)
	 * @see ProbabilisticNetwork#getProperty(String)
	 * @see #STATE_SUMMARY_STATISTICS_PROPERTY_NAME
	 */
	public void propagate(boolean resampleCPT) {
		boolean wasInSecondOrderPropagation = isInSecondOrderPropagation;
		isInSecondOrderPropagation = true;
		try {
			doPropagate(resampleCPT);
		} finally {
			isInSecondOrderPropagation = wasInSecondOrderPropagation;
		}
	}

	/**
	 * The body of {@link #propagate(boolean)}, which runs with
	 * {@link #isInSecondOrderPropagation} set.
	 * 
	 * @see #propagate(boolean)
	 */
	private void doPropagate(boolean resampleCPT) {

		// with a seed, every propagation draws the same sequence of samples
		random = (seed != null) ? new Well19937c(seed.intValue()) : null;

		// initialize maps of objects that calculate statistics associated with
		// each node
		Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState = new LinkedHashMap<ProbabilisticNode, List<StatisticalSummary>>();
		Map<ProbabilisticNode, List<DirichletSampler>> mapDirichletCPT = new LinkedHashMap<ProbabilisticNode, List<DirichletSampler>>();

		// backup the list of evidences, because they will be reset when
		// JunctionTreeAlgorithm#run() is called
		Map<String, Integer> evidenceMap = new HashMap<String, Integer>();
		// name of nodes in evidenceMap whose evidences are negative (indicate
		// evidence NOT in a given state)
		Set<String> negativeEvidenceNodeNames = new HashSet<String>();
		// backup plan for cases when we could not create virtual nodes
		Map<String, float[]> likelihoodMap = new HashMap<String, float[]>();

		// backup original cpt values,
		// initialize statistics of marginals of each node,
		// and initialize dirichlet distribution for each parents' state in cpt
		initStatMappings(resampleCPT, getNet(), mapStatisticsByState,
				mapDirichletCPT, evidenceMap, negativeEvidenceNodeNames,
				likelihoodMap);

		getLogger().debug("Starting " + getMaxIterations()
				+ " iterations of monte-carlo simulation or for "
				+ getMaxTimeMillis() + " milliseconds.");

		// track start time of sampling process
		long startTime = System.currentTimeMillis();

		// start sampling cpts and calculating respective marginals
		for (int iteration = 0; iteration < getMaxIterations(); iteration++) {

			// generate CPTs from dirichlet distribution
			if (resampleCPT) {
				resampleCPTs(true, getNet(), mapDirichletCPT, evidenceMap,
						negativeEvidenceNodeNames, likelihoodMap);
			}

			// now force global consistency and propagate the evidences
			super.propagate();

			// update statistics of marginals of each node
			fillStateStatistics(getNet(), mapStatisticsByState);

			// stop sampling if reached time limit
			if ((System.currentTimeMillis() - startTime) > getMaxTimeMillis()) {
				getLogger().debug(
						"Halting iteration because max time was reached: "
								+ (System.currentTimeMillis() - startTime));
				break;
			}
		}

		// restore original cpts,
		// update the old means and standard deviations fields,
		// and run propagation with original table if prompted
		postProcess(getNet(), mapStatisticsByState, evidenceMap,
				negativeEvidenceNodeNames, likelihoodMap);

		// finally, backup the summary statistics
		getNet().addProperty(STATE_SUMMARY_STATISTICS_PROPERTY_NAME,
				mapStatisticsByState);
	}

	/**
	 * Restore original cpts, update the old means and standard deviations
	 * fields, and run propagation with original table if
	 * {@link #isToPropagateOriginalTableAfterSecondOrderPropagation()} is true.
	 * 
	 * @param net
	 *            : net with nodes with cpts to restore
	 * @param mapStatisticsByState
	 *            : will be used to populate old fields of mean and stdev
	 *            (backward compatibility).
	 * @param evidenceMap
	 *            : will be used to restore backup after {@link #run()} if
	 *            {@link #isToPropagateOriginalTableAfterSecondOrderPropagation()}
	 *            is true.
	 * @param negativeEvidenceNodeNames
	 *            : will be used to restore backup after {@link #run()} if
	 *            {@link #isToPropagateOriginalTableAfterSecondOrderPropagation()}
	 *            is true.
	 * @param likelihoodMap
	 *            : will be used to restore backup after {@link #run()} if
	 *            {@link #isToPropagateOriginalTableAfterSecondOrderPropagation()}
	 *            is true.
	 * @see #propagate(boolean)
	 */
	protected void postProcess(ProbabilisticNetwork net,
			Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState,
			Map<String, Integer> evidenceMap,
			Set<String> negativeEvidenceNodeNames,
			Map<String, float[]> likelihoodMap) {
		// restore original cpts;
		// also update the old fields of means and stdev
		for (Node node : getNet().getNodes()) {
			if (node instanceof ProbabilisticNode) {
				// restore cpt
				((ProbabilisticNode) node).getProbabilityFunction()
						.restoreData();

				// this is just to make sure array of marginals are allocated
				// probably, this is not needed if ran after super.run()
//				((ProbabilisticNode) node).initMarginalList();	

				// extract statistics of marginal prob
				List<StatisticalSummary> statisticsByState = mapStatisticsByState
						.get(node);
				// allocate array of mean and standard deviation of the
				// marginals, for backward compatibility
				double[] means = new double[statisticsByState.size()];
				double[] stdev = new double[statisticsByState.size()];
				// fill mean and standard deviation of the marginals
				for (int state = 0; state < statisticsByState.size(); state++) {
					means[state] = statisticsByState.get(state).getMean();
					stdev[state] = statisticsByState.get(state)
							.getStandardDeviation();
				}
				// update the values in the nodes
				// we know this is equal to marginal, but
				// we keep it for backward compatibility
				node.setMean(means);
				node.setStandardDeviation(stdev);
			}
		}

		// run propagation with original table if prompted
		if (isToPropagateOriginalTableAfterSecondOrderPropagation()) {
			super.run();

			// re-insert the evidences, because the above compilation
			// has reset the evidences;
			for (String name : evidenceMap.keySet()) {
				// if name is in negativeEvidenceNodeNames, add as negative
				// finding. Add as normal finding otherwise
				((TreeVariable) getNet().getNode(name)).addFinding(
						evidenceMap.get(name),
						negativeEvidenceNodeNames.contains(name));

				if (likelihoodMap.containsKey(name)) {
					// if name is in likelihoodMap, this was a likelihood/soft
					// evidence with no virtual node (the virtual node has
					// failed) so, use old routine for likelihood evidence
					((TreeVariable) getNet().getNode(name))
							.addVectorFinding(likelihoodMap.get(name));
				}
			}

			super.propagate();
		}

		requireSomeSample(mapStatisticsByState);
	}

	/**
	 * A column of a count table that has no counts, with no virtual count either, says nothing about its states: every
	 * draw would give them the same probability, and the answer would look certain (#5008).
	 */
	private void requireCounts() {
		for (Node node : getNet().getNodes()) {
			Object counts = getNet().getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName());
			if (!(node instanceof ProbabilisticNode) || !(counts instanceof PotentialTable)
					|| ((PotentialTable) counts).tableSize() != ((ProbabilisticNode) node).getProbabilityFunction().tableSize()) {
				continue; // as below: a node without a table of its size keeps its CPT
			}
			PotentialTable table = (PotentialTable) counts;
			for (int column = 0; column < table.tableSize(); column += node.getStatesSize()) {
				float sum = 0;
				for (int state = 0; state < node.getStatesSize(); state++) {
					sum += (getInitialVirtualCounts() + table.getValue(column + state)) * getVirtualCountMultiplier();
				}
				if (sum == 0) {
					throw new IllegalStateException(noCountsMessage(node.getName()));
				}
			}
		}
	}

	/** Without a sample that allows the evidence, every marginal of every sample is zero: that is no answer (#5008). */
	private void requireSomeSample(Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState) {
		for (List<StatisticalSummary> states : mapStatisticsByState.values()) {
			double sum = 0;
			for (StatisticalSummary state : states) {
				sum += state.getMean();
			}
			if (sum == 0) {
				throw new IllegalStateException(words().getString("secondOrderNoSample"));
			}
		}
	}

	/**
	 * @return the sentence that refuses a column without any counts, virtual ones included (#5008), in the user's language.
	 *         The second-order samplings of the plug-ins say the same.
	 */
	public static String noCountsMessage(String nodeName) {
		return MessageFormat.format(words().getString("secondOrderNoCounts"), nodeName);
	}

	private static ResourceBundle words() {
		return ResourceController.newInstance().getBundle(BnResources.class.getName());
	}

	/**
	 * Updates the StatisticalSummary.
	 * 
	 * @param net
	 *            : (input) net to access nodes and states
	 * @param mapStatisticsByState
	 *            : (output) this map will be updated
	 * @see #propagate(boolean)
	 */
	protected void fillStateStatistics(ProbabilisticNetwork net,
			Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState) {

		// update statistics of marginals of each node
		for (Node node : getNet().getNodes()) {
			if (node instanceof ProbabilisticNode) {
				// get statistics of marginal prob
				List<StatisticalSummary> statisticsByState = mapStatisticsByState
						.get(node);
				// add marginal prob of each state to respective statistics
				for (int state = 0; state < node.getStatesSize(); state++) {
					StatisticalSummary stat = statisticsByState.get(state);
					if (stat == null) {
						// there is an explicit null entry in list.
						// substitute with statistics object
						stat = new DescriptiveStatistics();
						statisticsByState.set(state, stat);
					}
					if (stat instanceof DescriptiveStatistics) {
						((DescriptiveStatistics) stat)
								.addValue(((ProbabilisticNode) node)
										.getMarginalAt(state));
					} else if (stat instanceof SummaryStatistics) {
						((SummaryStatistics) stat)
								.addValue(((ProbabilisticNode) node)
										.getMarginalAt(state));
					} else {
						throw new IllegalArgumentException(
								"Could not add new marginal to "
										+ stat.getClass());
					}
				}
			}
		}

	}

	/**
	 * Generate CPTs from dirichlet distribution
	 * 
	 * @param compileNet
	 *            : if true, the clique tables are rebuilt from the sampled
	 *            CPTs after they were generated, and the evidence is entered
	 *            again. The first call of a propagation compiles the network
	 *            ({@link JunctionTreeAlgorithm#run()}); later calls reuse that
	 *            junction tree (see {@link #reuseCompiledJunctionTree()}).
	 * @param net
	 *            : net with nodes to generate CPTs.
	 * @param mapDirichletCPT
	 *            : dirichlet distributions to use. These were generated by
	 *            {@link #initStatMappings(boolean, ProbabilisticNetwork, Map, Map, Map, Set, Map)}
	 * @param evidenceMap
	 *            : backup of evidence ({@link #run()} usually resets evidence).
	 *            These shall be generated with
	 *            {@link #initStatMappings(boolean, ProbabilisticNetwork, Map, Map, Map, Set, Map)}.
	 * @param negativeEvidenceNodeNames
	 *            : backup of negative evidence ({@link #run()} usually resets
	 *            evidence). These shall be generated with
	 *            {@link #initStatMappings(boolean, ProbabilisticNetwork, Map, Map, Map, Set, Map)}.
	 * @param likelihoodMap
	 *            : backup of likelihood evidence ({@link #run()} usually resets
	 *            evidence). These shall be generated with
	 *            {@link #initStatMappings(boolean, ProbabilisticNetwork, Map, Map, Map, Set, Map)}.
	 * @see #propagate(boolean)
	 */
	protected void resampleCPTs(boolean compileNet, ProbabilisticNetwork net,
			Map<ProbabilisticNode, List<DirichletSampler>> mapDirichletCPT,
			Map<String, Integer> evidenceMap,
			Set<String> negativeEvidenceNodeNames,
			Map<String, float[]> likelihoodMap) {
		// sample CPTs with dirichlet distribution;
		for (Node node : getNet().getNodes()) {
			if (node instanceof ProbabilisticNode) {

				// extract cpt to overwrite with new sample
				PotentialTable table = ((ProbabilisticNode) node)
						.getProbabilityFunction();

				// extract dirichlet objects
				List<DirichletSampler> dirichletByParentState = mapDirichletCPT
						.get(node);

				// iterate on combination of states of parent nodes
				// (this number is equal to number of Dirichlet objects
				// in the list)
				if (dirichletByParentState != null) {
					for (int dirichletListIndex = 0; dirichletListIndex < dirichletByParentState
							.size(); dirichletListIndex++) {

						// sample a conditional probability from
						// respective dirichlet dist
						DirichletSampler dirichlet = dirichletByParentState
								.get(dirichletListIndex);
						double[] sampleConditionalProb = (random != null)
								? dirichlet.sample(random)
								: dirichlet.sample();

						// corresponding cell in table is the base cell
						// index (see code below) + offset
						int baseCellIndex = dirichletListIndex
								* node.getStatesSize();
						for (int stateOffset = 0; stateOffset < sampleConditionalProb.length; stateOffset++) {
							// overwrite cpt by accessing cells
							// by base + offset
							table.setValue(baseCellIndex + stateOffset,
									(float) sampleConditionalProb[stateOffset]);
						}

					} // end of iteration on parents' joint states
				}

			} // end of if (node instanceof ProbabilisticNode)

		} // end of iteration for each node

		// compile/propagate with sampled cpt;
		if (compileNet) {
			// Compiling (moralization, triangulation, building the junction
			// tree) took 40-70% of each iteration, yet the structure is the
			// same in every iteration: only the CPTs change. So compile once
			// per propagation and afterwards only recompute the clique tables
			// from the sampled CPTs (#840).
			getNet().setFirstInitialization(false); // a reset now must not keep the numbers of the sample either
			if (!reuseCompiledJunctionTree()) {
				isCompilingSample = true;
				try {
					super.run();
				} finally {
					isCompilingSample = false;
				}
				compiledJunctionTree = getNet().getJunctionTree();
				compiledNodes = new ArrayList<Node>(getNet().getNodes());
			}

			// re-insert the evidences, because the above compilation has
			// reset the evidences;
			for (String name : evidenceMap.keySet()) {
				// if name is in negativeEvidenceNodeNames, add as negative
				// finding. Add as normal finding otherwise
				((TreeVariable) getNet().getNode(name)).addFinding(
						evidenceMap.get(name),
						negativeEvidenceNodeNames.contains(name));

				if (likelihoodMap.containsKey(name)) {
					// if name is in likelihoodMap, this was a
					// likelihood/soft evidence with no virtual node (the
					// virtual node has failed)
					// so, use old routine for likelihood evidence
					((TreeVariable) getNet().getNode(name))
							.addVectorFinding(likelihoodMap.get(name));
				}
			}
		}
	}

	/**
	 * Puts the CPTs sampled by
	 * {@link #resampleCPTs(boolean, ProbabilisticNetwork, Map, Map, Set, Map)}
	 * into the junction tree compiled earlier in the same propagation, instead
	 * of compiling the network again (#840).
	 * <p>
	 * It does what {@link JunctionTreeAlgorithm#run()} does to the CPTs and
	 * after building the tree, on the same tree: it normalizes the CPTs
	 * ({@link #ensureState(unbbayes.prs.Graph)}), removes the findings,
	 * recomputes every clique
	 * and separator table from the current CPTs
	 * ({@link IJunctionTree#initBeliefs()} on a tree marked as not
	 * initialized), makes them consistent, stores them as the tables that
	 * {@link #reset()} restores, and updates the marginals. The cliques, and
	 * which CPT goes to which clique, depend only on the structure, which is
	 * the same, so the tables, and the means and standard deviations for a
	 * fixed seed, are the same as with a compilation. Unlike
	 * {@link JunctionTreeAlgorithm#run()}, it does not notify the listeners
	 * of a run: the first iteration's compilation does.
	 * 
	 * @return false, and changes nothing, when there is no such tree: no
	 *         compilation yet in this propagation, the network has another
	 *         junction tree or other nodes (a virtual node of likelihood
	 *         evidence, say), or the tree is not a {@link JunctionTree}. The
	 *         caller must compile then.
	 */
	protected boolean reuseCompiledJunctionTree() {
		IJunctionTree tree = getNet().getJunctionTree();
		if (compiledJunctionTree == null || tree != compiledJunctionTree
				|| !(tree instanceof JunctionTree)
				|| !isSameNodes(compiledNodes, getNet().getNodes())) {
			return false;
		}
		// JunctionTreeAlgorithm#run normalizes every CPT (ensureState). The
		// sampled CPTs, cast from double to float, may be a few ulps off, so
		// this changes their last bits: do it too, for the same tables.
		ensureState(getNet());
		// as JunctionTreeAlgorithm#buildJunctionTree does before initBeliefs
		resetEvidences(getNet());
		// initBeliefs only restores the stored tables of an initialized tree:
		// make it compute them again from the sampled CPTs
		((JunctionTree) tree).setInitialized(false);
		try {
			tree.initBeliefs();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		updateMarginals(getNet());
		return true;
	}

	/**
	 * @return true if both lists hold the same node objects in the same
	 *         order. {@link Node#equals(Object)} compares names, which is not
	 *         enough to tell that the network still has the nodes the junction
	 *         tree was built from.
	 */
	private static boolean isSameNodes(List<Node> expected, List<Node> actual) {
		if (expected == null || actual == null
				|| expected.size() != actual.size()) {
			return false;
		}
		for (int i = 0; i < expected.size(); i++) {
			if (expected.get(i) != actual.get(i)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Initializes the collections that are used to temporary store statistics,
	 * sampled CPTs, and evidence
	 * 
	 * @param resampleCPT
	 *            : (input) if false, CPTs won't be resampled
	 * @param net
	 *            : (input) Bayes net to consider
	 * @param mapStatisticsByState
	 *            : (output) mapping that will be used later to store statistics
	 *            of marginal probabilities
	 * @param mapDirichletCPT
	 *            : (output) Dirichlet distributions that shall be used later to
	 *            sample CPTs
	 * @param evidenceMap
	 *            : (output) backup of hard evidence in net
	 * @param negativeEvidenceNodeNames
	 *            : (output) backup of negative hard evidence in net
	 * @param likelihoodMap
	 *            : (output) backup of likelihood evidence in net
	 * @see #propagate(boolean)
	 */
	protected void initStatMappings(boolean resampleCPT,
			ProbabilisticNetwork net,
			Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState,
			Map<ProbabilisticNode, List<DirichletSampler>> mapDirichletCPT,
			Map<String, Integer> evidenceMap,
			Set<String> negativeEvidenceNodeNames,
			Map<String, float[]> likelihoodMap) {

		// A new second order propagation starts here (propagate(boolean) and
		// the subclasses call this first): its first resampleCPTs compiles the
		// network, whose structure may have changed since the last one (#840).
		compiledJunctionTree = null;
		compiledNodes = null;

		if (resampleCPT) {
			requireCounts(); // before anything changes
		}

		// iterate on a copy, because new virtual nodes may be inserted
		for (Node node : new ArrayList<Node>(getNet().getNodes())) {

			if (node instanceof ProbabilisticNode) {

				// backup cpt
				((ProbabilisticNode) node).getProbabilityFunction().copyData();

				// initialize statistics of marginal prob
				List<StatisticalSummary> statisticsByState = new ArrayList<StatisticalSummary>(
						node.getStatesSize());
				for (int state = 0; state < node.getStatesSize(); state++) {
					statisticsByState.add(new DescriptiveStatistics());
				}
				mapStatisticsByState.put((ProbabilisticNode) node,
						statisticsByState);

				// keep track of evidences (note: at this point we know node is
				// a ProbabilisticNode)
				if (((ProbabilisticNode) node).hasEvidence()) {
					if (((ProbabilisticNode) node).hasLikelihood()) {
						// the following code was added here because we need
						// current marginal to calculate soft evidence
						// Enter the likelihood as virtual nodes
						try {
							// prepare list of nodes to add soft/likelihood
							// evidence
							List<INode> evidenceNodes = new ArrayList<INode>();
							// the main node is the one with likelihood ratio
							evidenceNodes.add(node);
							// if conditional soft evidence, add all condition
							// nodes (if non-conditional, then this will add an
							// empty list)
							evidenceNodes.addAll(this.getLikelihoodExtractor()
									.extractLikelihoodParents(this.getNetwork(),
											node));
							// create the virtual node
							INode virtual = null;
							try {
								virtual = this.addVirtualNode(this.getNetwork(),
										evidenceNodes);
								if (virtual != null) {
									// store the hard evidence of the new
									// virtual node, so that it can be retrieved
									// after reset
									// hard evidence of virtual node is never a
									// "NOT" evidence (evidence is always about
									// a given particular state, and never about
									// values "NOT" in a given state)
									evidenceMap.put(virtual.getName(),
											((TreeVariable) virtual)
													.getEvidence());
								}
							} catch (Exception e) {
								Debug.println(getClass(),
										"Could not create virtual node for "
												+ node,
										e);
								// backup plan: use old routine (although it is
								// not entirely correct)
								// backup the likelihood values
								likelihoodMap.put(node.getName(),
										((ProbabilisticNode) node)
												.getLikelihood());
								// putting in evidenceMap will mark this node as
								// evidence (no matter what kind of evidence it
								// is actually)
								evidenceMap.put(node.getName(), 0);
							}
						} catch (Exception e) {
							throw new RuntimeException(e);
						}

					} else {
						// store hard evidence, so that it can be retrieved
						// after reset
						int evidenceIndex = ((ProbabilisticNode) node)
								.getEvidence();
						if (((ProbabilisticNode) node).getVectorFinding() != null) {
							// a likelihood that was propagated without a virtual node: enter it again (#3049)
							likelihoodMap.put(node.getName(), ((ProbabilisticNode) node).getVectorFinding());
						} else if (((ProbabilisticNode) node).isNegativeFinding()) {
							// this is a "NOT" evidence (evidence about "NOT" in
							// a given state)
							negativeEvidenceNodeNames.add(node.getName());
						}
						evidenceMap.put(node.getName(), evidenceIndex);
					}
				}

				// start instantiating dirichlet distribution for cells in cpt
				if (resampleCPT) {
					// extract count table
					PotentialTable countTable = (PotentialTable) getNet()
							.getProperty(
									CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
											+ node.getName());
					if (countTable == null) {
						getLogger().debug("Count table not found for node "
								+ node.getName()
								+ ". Counts will be ignored for this node.");
						continue;
					}
					if (node instanceof ProbabilisticNode) {
						// compare with current cpt. If count table is
						// different, then it is outdated
						PotentialTable cpt = ((ProbabilisticNode) node)
								.getProbabilityFunction();
						if (countTable.tableSize() != cpt.tableSize()
								|| countTable.getVariablesSize() != cpt
										.getVariablesSize()) {
							getLogger().debug("Count table of node "
									+ node.getName()
									+ " is out of date. Counts will be ignored for this node.");
							continue;
						}
					}

					// code block following lines below assumes that the
					// variable at index 0 of PotentialTable is the node (owner)
					// itself,
					// and other variables are the parents of such node.
					if (countTable.indexOfVariable(node) != 0) {
						throw new IllegalArgumentException(
								"Current version assumes that the node which owns a potential/count table is associated with index 0 of such potential/count table,"
										+ " but index was "
										+ countTable.indexOfVariable(node));
					}

					// initialize list to be filled with dirichlet distribution
					// of CPT (separated by each combination of states of parent
					// nodes)
					List<DirichletSampler> dirichletByParentState = new ArrayList<DirichletSampler>();

					// iterate on cells of the count table as cell = base cell +
					// offset (the offset is relative to states of owner node).
					// Count table contains absolute frequency (as opposed to
					// probabilities -- relative frequencies)
					// of states of owner node given states of parents
					for (int baseCellIndex = 0; baseCellIndex < countTable
							.tableSize();) {

						// instantiate dirichlet distribution with the counts we
						// found in current table
						// parameters of a dirichlet distribution are usually
						// represented with greek alphas in the literature
						// number of parameters of dirichlet is equal to number
						// of states of the associated random variable
						double[] alphas = new double[node.getStatesSize()];
						for (int stateOffset = 0; stateOffset < alphas.length; stateOffset++) {
							alphas[stateOffset] = (getInitialVirtualCounts()
									+ countTable.getValue(
											baseCellIndex + stateOffset))
									* getVirtualCountMultiplier();
						}
						DirichletSampler dirichlet = new DirichletSampler(alphas);
						dirichletByParentState.add(dirichlet);

						// skip to next cell in which the state of CPT owner
						// (current node) is 0 again
						baseCellIndex += node.getStatesSize();
					}

					// keep track of the dirichlet object, because we'll use it
					// during the sampling process
					mapDirichletCPT.put((ProbabilisticNode) node,
							dirichletByParentState);

				} // end of if resample cpt

			} // end of if (node instanceof ProbabilisticNode)

		} // end of iteration for each node

	}

	/**
	 * @return maximum number of samples to generate. The sampling process will
	 *         stop if this number of iterations or maxTimeMillis is reached.
	 * @see #propagate()
	 */
	public int getMaxIterations() {
		return maxIterations;
	}

	/**
	 * @param maxIterations
	 *            maximum number of samples to generate. The sampling process
	 *            will stop if this number of iterations or maxTimeMillis is
	 *            reached.
	 * @see #propagate()
	 */
	public void setMaxIterations(int maxIterations) {
		this.maxIterations = maxIterations;
	}

	/**
	 * @return maximum time (milliseconds) to wait before stopping samplings.
	 *         The sampling process will stop if this time is reached, or
	 *         maxIterations numbers of simulations is reached.
	 * @see #propagate()
	 */
	public long getMaxTimeMillis() {
		return maxTimeMillis;
	}

	/**
	 * @param maxTimeMillis
	 *            : maximum time (milliseconds) to wait before stopping
	 *            samplings. The sampling process will stop if this time is
	 *            reached, or maxIterations numbers of simulations is reached.
	 * @see #propagate()
	 */
	public void setMaxTimeMillis(long maxTimeMillis) {
		this.maxTimeMillis = maxTimeMillis;
	}

	/**
	 * @return initial value of parameters of dirichlet distribution. The actual
	 *         parameters of dirichlet distribution to be used in the sampling
	 *         process (to sample a "first order" CPT which will be used by the
	 *         superclass Junction tree algorithm) will be this value plus the
	 *         counts stored at {@link ProbabilisticNetwork#getProperty(String)}
	 *         with name {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX}
	 *         + {@link Node#getName()}.
	 */
	public float getInitialVirtualCounts() {
		return initialVirtualCounts;
	}

	/**
	 * @param initialVirtualCounts
	 *            : initial value of parameters of dirichlet distribution. The
	 *            actual parameters of dirichlet distribution to be used in the
	 *            sampling process (to sample a "first order" CPT which will be
	 *            used by the superclass Junction tree algorithm) will be this
	 *            value plus the counts stored at
	 *            {@link ProbabilisticNetwork#getProperty(String)} with name
	 *            {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} +
	 *            {@link Node#getName()}.
	 */
	public void setInitialVirtualCounts(float initialVirtualCounts) {
		this.initialVirtualCounts = initialVirtualCounts;
	}

	/**
	 * @return if true, {@link #run()} and {@link #reset()} will call
	 *         {@link #propagate()} at the end.
	 */
	public boolean isToPropagateOnFirstRun() {
		return isToPropagateOnFirstRun;
	}

	/**
	 * @param isToPropagateOnFirstRun
	 *            : if true, {@link #run()} and {@link #reset()} will call
	 *            {@link #propagate()} at the end.
	 */
	public void setToPropagateOnFirstRun(boolean isToPropagateOnFirstRun) {
		this.isToPropagateOnFirstRun = isToPropagateOnFirstRun;
	}

	public Logger getLogger() {
		return logger;
	}

	public void setLogger(Logger logger) {
		this.logger = logger;
	}

	/**
	 * @return if true, then {@link #propagate()} will run ordinary propagation
	 *         with original CPTs at the end.
	 */
	public boolean isToPropagateOriginalTableAfterSecondOrderPropagation() {
		return isToPropagateOriginalTableAfterSecondOrderPropagation;
	}

	/**
	 * @param isToPropagateOriginalTableAfterSecondOrderPropagation
	 *            : if true, then {@link #propagate()} will run ordinary
	 *            propagation with original CPTs at the end.
	 */
	public void setToPropagateOriginalTableAfterSecondOrderPropagation(
			boolean isToPropagateOriginalTableAfterSecondOrderPropagation) {
		this.isToPropagateOriginalTableAfterSecondOrderPropagation = isToPropagateOriginalTableAfterSecondOrderPropagation;
	}

	/**
	 * @return value to be multiplied to virtual counts in order to artificially
	 *         adjust variance of the Dirichlet distribution. Default is 1.
	 */
	public float getVirtualCountMultiplier() {
		return virtualCountMultiplier;
	}

	/**
	 * @param virtualCountMultiplier
	 *            : value to be multiplied to virtual counts in order to
	 *            artificially adjust variance of the Dirichlet distribution.
	 *            Default is 1.
	 */
	public void setVirtualCountMultiplier(float virtualCountMultiplier) {
		this.virtualCountMultiplier = virtualCountMultiplier;
	}

	/**
	 * @return seed of the random generator that samples the CPTs, or null (the
	 *         default) if the sampling is not reproducible.
	 */
	public Integer getSeed() {
		return seed;
	}

	/**
	 * @param seed
	 *            : if not null, each call to {@link #propagate(boolean)} samples
	 *            the CPTs from a generator initialized with this seed, so the
	 *            same net and evidence give the same result. If null (the
	 *            default), the generator is seeded from the clock.
	 */
	public void setSeed(Integer seed) {
		this.seed = seed;
	}

}
