package unbbayes.simulation.sampling;

import java.awt.GraphicsEnvironment;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.SampleGenerationListener;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * Gibbs sampling: approximate inference by Markov chains over the states of all nodes.
 * <p>
 * <b>Several chains (the default, #550, #675).</b> {@link #getChains()} independent chains (see
 * {@link GibbsChains}) each start from a state that agrees with the evidence, found by a randomised search
 * with constraint propagation, not weighted. Each step draws a node together with its block (its children
 * without evidence, and the other parents of its children with evidence and zeros in their tables) from
 * their joint distribution given the rest, so the chains can cross deterministic nodes, where single-site
 * moves are stuck. The first half of every chain is burn-in. The estimates average each node's distribution
 * given the rest (Rao-Blackwellised). The chains also give the diagnostics: the split R-hat of Gelman and
 * Rubin ({@link #getLargestRHat()}) and batch-means standard errors ({@link #getLargestStandardError()}).
 * Inference ({@link #run()}, {@link #propagate()}) stops early once the chains agree and the standard error
 * is below {@link #getTargetStandardError()}; {@link #isReliable()} says whether the answer can be trusted,
 * and the editor shows a warning when it cannot.
 * <p>
 * <b>One chain ({@code setChains(1)}).</b> The sampler of version 1.1.0, kept for comparison: one
 * single-site chain started from one likelihood-weighting sample. It gives the same numbers as before,
 * and the same wrong answers on networks with deterministic nodes (Asia: P(L | X = yes) = 0 %), with no
 * diagnostics. Its marginals are Rao-Blackwellised too, and every trial counts unless
 * {@link #setBurnIn(int)} says otherwise.
 * <p>
 * A trial resamples one node; a sweep resamples every node once. The sample size is the number of trials
 * of all chains together.
 *
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 *
 */
public class GibbsSampling extends MatrixMonteCarloSampling implements IInferenceAlgorithm {

	/**
	 * Default sample size: at most a million trials. Inference usually stops much earlier, once the chains
	 * agree and every standard error is at most {@link #DEFAULT_TARGET_STANDARD_ERROR} (Asia with X = yes:
	 * about 8500 sweeps of each chain, 240000 trials, a few hundredths of a second).
	 */
	public static final int DEFAULT_SAMPLE_SIZE = 1000000;

	/** Default number of chains: enough for the R-hat to compare them, as in common MCMC practice. */
	public static final int DEFAULT_CHAINS = 4;

	/** Default target standard error of inference: half a percentage point. */
	public static final double DEFAULT_TARGET_STANDARD_ERROR = 0.005;

	/** Inference stops early only when the largest R-hat is at most this, besides the target standard error. */
	public static final double CONVERGED_R_HAT = 1.01;

	/** Above this largest R-hat the chains disagree and the answer is not reliable ({@link #isReliable()}). */
	public static final double MAX_RELIABLE_R_HAT = 1.05;

	/** Above this largest standard error (2 percentage points) the answer is not reliable. */
	public static final double MAX_RELIABLE_STANDARD_ERROR = 0.02;

	/** Sweeps each chain runs, at least, before inference may stop early. */
	public static final int MIN_SWEEPS = 200;

	protected ProbabilisticNetwork pn;
	protected int sampleSize;

	protected List<Node> evidenceNodeList;

	/** Sums of the sampled Markov-blanket distributions of the one-chain sampler. */
	protected Map<Node, Float[]> marginalMap;
	/** The sums behind {@link #marginalMap}. A <code>float</code> rounded each addend when there were millions of samples (#4317). */
	private Map<Node, double[]> marginalSums;

	/** Load resource file from util */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.util.resources.UtilResources.class.getName());
	private INetworkMediator mediator;

	/** Listeners notified by {@link #run()}, {@link #reset()} and {@link #propagate()} (issue #326). */
	private final List<IInferenceAlgorithmListener> inferenceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>();

	/**
	 * Number of initial trials whose probabilities are not counted in the marginals of the one-chain sampler
	 * (issue #336). 0 (the default) counts every trial. The chains discard their first half instead.
	 */
	private int burnIn = 0;

	/** Number of chains; 1 is the one-chain sampler of version 1.1.0. */
	private int chains = DEFAULT_CHAINS;

	/** Inference stops early when every standard error is at most this, and the chains agree. */
	private double targetStandardError = DEFAULT_TARGET_STANDARD_ERROR;

	/** The chains of the last run; null after a one-chain run. */
	private GibbsChains lastChains;

	/** Whether the editor shows a warning after an unreliable run (when it has a mediator). */
	private boolean warningShown = true;

	/** Cached queue indexes of the one-chain sampler, rebuilt for every run. */
	private Map<Node, Integer> indexCache;
	private Map<Node, List<Integer>> parentsCache, childrenCache;

	/** How many samples the one-chain start search tries before giving up (see {@link #drawStartingState(int[])}). */
	public static final int MAX_START_ATTEMPTS = 100000;

	public GibbsSampling() {
		this.sampleSize = DEFAULT_SAMPLE_SIZE;
	}

	public GibbsSampling(ProbabilisticNetwork pn,
			int sampleSize) {
		this.setNetwork(pn);
		this.sampleSize = sampleSize;
	}

	/**
	 * Just delegates to {@link #start(ProbabilisticNetwork, int, long)} by setting {@link Long#MAX_VALUE} as the time to wait.
	 * @deprecated use {@link #start(ProbabilisticNetwork, int, long)} instead.
	 */
	public void start(ProbabilisticNetwork pn , int nTrials){
		this.start(pn, nTrials, Long.MAX_VALUE);
	}

	/**
	 * Draws {@code nTrials} samples and stores the estimated marginals in the network's nodes. This is what
	 * the Sampling window runs: with several chains it runs every trial (it does not stop early), and the
	 * sampled states matrix has one row per trial, the chains one after the other in each sweep.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param ellapsedTimeMillis : the sampling process will stop after executing this amount of time
	 * in milliseconds
	 */
	public void start(ProbabilisticNetwork pn , int nTrials, long ellapsedTimeMillis){
		if (chains > 1) {
			runChains(pn, nTrials, ellapsedTimeMillis, false, true);
		} else {
			startOneChain(pn, nTrials, ellapsedTimeMillis);
		}
	}

	/** The sampler of version 1.1.0: one single-site chain. */
	private void startOneChain(ProbabilisticNetwork pn, int nTrials, long ellapsedTimeMillis) {
		this.setNetwork(pn);
		this.sampleSize = nTrials;
		this.lastChains = null;
		this.marginalMap = new HashMap<Node, Float[]>();
		this.marginalSums = new HashMap<Node, double[]>();
		Float[] marginal;
		for (Node node : pn.getNodes()) {
			marginal = new Float[node.getStatesSize()];
			for (int i = 0; i < marginal.length; i++) {
				marginal[i] = 0.0f;
			}
			marginalMap.put(node, marginal);
			marginalSums.put(node, new double[marginal.length]);
		}
		this.indexCache = null;
		this.parentsCache = null;
		this.childrenCache = null;
		super.start(pn, nTrials, ellapsedTimeMillis);
		fillMarginals();
	}

	/**
	 * Runs the chains (see {@link GibbsChains}) and stores their estimates in the network's nodes.
	 * @param pn the network, with its evidence
	 * @param nTrials trials of all chains together; a sweep of every chain is (free nodes x chains) trials
	 * @param timeLimitMillis no new sweep starts after this time
	 * @param stopWhenPrecise stop once the chains agree and every standard error is at most the target
	 * @param keepRows keep the sampled states, one row per trial (for the Sampling window's file)
	 */
	private void runChains(ProbabilisticNetwork pn, int nTrials, long timeLimitMillis, boolean stopWhenPrecise,
			boolean keepRows) {
		long started = System.currentTimeMillis();
		this.setNetwork(pn);
		this.sampleSize = nTrials;
		this.nTrials = nTrials;
		this.maxProgress = Math.max(1, nTrials);
		checkStatesFitInByte(pn);
		// the sampling order is built from the superclass's field, which this class's pn hides
		super.pn = pn;
		samplingNodeOrderQueue = new ArrayList<Node>();
		createSamplingOrderQueue();
		GibbsChains run = new GibbsChains(samplingNodeOrderQueue, chains, getRandom());
		lastChains = run;
		run.start();
		int trialsPerSweep = Math.max(1, run.freeCount() * chains);
		// a file of samples gets every row asked for (the last sweep may be cut); inference whole sweeps
		int maxSweeps = run.freeCount() == 0 ? 0 : keepRows ? (int) ((nTrials + (long) trialsPerSweep - 1) / trialsPerSweep)
				: Math.max(1, nTrials / trialsPerSweep);
		byte[][] rows = keepRows ? new byte[Math.max(0, nTrials)][pn.getNodeCount()] : null;
		int row = 0;
		List<SampleGenerationListener> listeners = getSampleGenerationListener();
		for (int sweep = 0; sweep < maxSweeps; sweep++) {
			row = run.sweep(rows, row);
			updateProgress((sweep + 1) * trialsPerSweep);
			boolean stop = System.currentTimeMillis() - started > timeLimitMillis;
			for (SampleGenerationListener listener : listeners) {
				stop |= !listener.onSampleGenerated(this, (sweep + 1) * trialsPerSweep - 1);
			}
			if (!stop && stopWhenPrecise && sweep + 1 >= MIN_SWEEPS && isPrecise(run, sweep + 1)) {
				stop = true;
			}
			if (stop) {
				break;
			}
		}
		if (rows == null) {
			sampledStatesMatrix = new byte[0][pn.getNodeCount()];
		} else {
			sampledStatesMatrix = row < rows.length ? Arrays.copyOf(rows, row) : rows;
		}
		fillMarginalsFromChains(run);
	}

	/** Stores the chains' current estimates in the nodes without evidence. */
	private void fillMarginalsFromChains(GibbsChains run) {
		for (int node : run.freeNodes()) {
			TreeVariable variable = (TreeVariable) samplingNodeOrderQueue.get(node);
			double[] estimate = run.estimate(node);
			float[] marginal = new float[estimate.length];
			for (int s = 0; s < marginal.length; s++) {
				marginal[s] = (float) estimate[s];
			}
			variable.initMarginalList();
			variable.setMarginalProbabilities(marginal);
		}
	}

	/**
	 * Whether the chains have converged to the target precision; checked when a batch completes, as the
	 * diagnostics only change then.
	 */
	private boolean isPrecise(GibbsChains run, int sweeps) {
		if (run.keptBatches() < 8 || (sweeps & (sweeps - 1)) != 0 && sweeps % 64 != 0) {
			return false;
		}
		double error = run.getLargestStandardError();
		double rHat = run.getLargestRHat();
		return error <= targetStandardError && rHat <= CONVERGED_R_HAT;
	}

	/**
	 * Updates the marginal probabilities of all non-evidence nodes from the samples so far. With several chains
	 * these are the chains' current estimates (before any sample is kept, the share of chains in each state);
	 * with one chain, the normalised sums of the sampled Markov-blanket distributions. A
	 * {@link SampleGenerationListener} may call it during a run, e.g. to stop when the marginals are close
	 * enough to known ones.
	 */
	public void fillMarginals() {
		if (lastChains != null) {
			fillMarginalsFromChains(lastChains);
			return;
		}
		float[] marginal;
		for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
			TreeVariable node = (TreeVariable)samplingNodeOrderQueue.get(i);
			if (!isObserved(node)) {
				marginal = new float[node.getStatesSize()];
				double[] sums = marginalSums.get(node);
				double sum = 0;
				for (int j = 0; j < marginal.length; j++) {
					// NOTE dividing by nTrials can also normalize, but it is not certain whether we really executed nTrials samples in an anytime inference
					// because we may have had aborted execution, so it is unsafe to divide by nTrials
					sum += sums[j];
				}
				if (sum <= 0) {
					// number of samples was not enough to fill this marginal. Fill with uniform by default
					for (int j = 0; j < marginal.length; j++) {
						marginal[j] = 1f/marginal.length;
					}
				} else {
					// just normalize
					for (int j = 0; j < marginal.length; j++) {
						marginal[j] = (float) (sums[j] / sum);
					}
				}
				node.initMarginalList();
				node.setMarginalProbabilities(marginal);
			}
		}
	}

	@Override
	/**
	 * One step of the one-chain sampler: resamples one non-evidence node given its Markov blanket, then adds
	 * every non-evidence node's Markov-blanket distribution to the marginal sums. The first trial draws the
	 * starting state instead (see {@link #drawStartingState(int[])}).
	 */
	protected void simulate(int nTrial) {
		double[] pmf;

		int nodeIndex = nTrial % samplingNodeOrderQueue.size();
		ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(nodeIndex);

		// Define sampledStates
		int[] sampledStates = new int[pn.getNodeCount()];
		// trials in the burn-in still move the chain, but do not count toward the marginals (#336)
		boolean counted = nTrial >= burnIn;
		if (nTrial == 0) {
			// The chain starts from a sample that agrees with the evidence
			drawStartingState(sampledStates);
		// Use previous sampledStates for every other trial
		} else {
			for (int i = 0; i < sampledStates.length; i++) {
				sampledStates[i] = IMonteCarloSampling.stateIndex(sampledStatesMatrix[nTrial-1][i]);
			}

			// Compute pmf and sample state of the nth node (one node sampled per trial - in order)
			if (!isObserved(node)) {
				pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), getChildrenIndexesInQueue(node), node);

				sampledStates[nodeIndex] = getState(pmf);

				if (counted) {
					addToMarginals(node, pmf);
				}
			// If it is an evidence node, then we do not need to sample it.
			} else {
				sampledStates[nodeIndex] = node.getEvidence();
			}

		}

		for(int i = 0 ; i < samplingNodeOrderQueue.size(); i++){
			// For every other non-evidence node, compute and
			// store its pmf (to compute expectation) based on the new sampledStates
			node = (ProbabilisticNode)samplingNodeOrderQueue.get(i);
			if (counted && !isObserved(node) && (nTrial == 0 || i != nodeIndex)) {
				pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), getChildrenIndexesInQueue(node), node);
				addToMarginals(node, pmf);
			}
			// For every node, stores the sampled state
			sampledStatesMatrix[nTrial][i] = (byte)sampledStates[i];
		}

	}

	/**
	 * @return true if the evidence gives the state of the node, so that nothing is left to sample. False for "not this state"
	 *         and for uncertain evidence, which leave states open (#4260)
	 */
	static boolean isObserved(TreeVariable node) {
		return node.hasEvidence() && !node.isNegativeFinding() && !node.hasLikelihood();
	}

	/**
	 * What the evidence of a node that isn't observed multiplies the probability of each state by (#4260): its number in
	 * uncertain evidence; 0 for the excluded state of "not this state", and 1 for the others.
	 * @return null if the node has no such evidence
	 * @throws IllegalStateException if the numbers depend on other nodes, which the chains can't count
	 */
	static double[] getStrengths(TreeVariable node) {
		if (!node.isNegativeFinding() && !node.hasLikelihood()) {
			return null;
		}
		if (node.hasLikelihood() && node.getLikelihoodParents() != null && !node.getLikelihoodParents().isEmpty()) {
			throw new IllegalStateException(MessageFormat.format(resources().getString("gibbsDependentEvidence"), node.getName()));
		}
		double[] strengths = new double[node.getStatesSize()];
		for (int state = 0; state < strengths.length; state++) {
			strengths[state] = node.hasLikelihood() ? node.getLikelihood()[state] : state == node.getEvidence() ? 0 : 1;
		}
		return strengths;
	}

	/**
	 * Adds a node's Markov-blanket distribution to its marginal sums (one-chain sampler).
	 * @param node a non-evidence node
	 * @param pmf its distribution given its Markov blanket in the current state
	 */
	private void addToMarginals(Node node, double[] pmf) {
		Float[] unweighted = marginalMap.get(node); // for subclasses
		double[] sums = marginalSums.get(node);
		for (int j = 0; j < pmf.length; j++) {
			sums[j] += pmf[j];
			unweighted[j] = (float) sums[j];
		}
	}

	/**
	 * Draws the starting state of the one-chain sampler: one likelihood-weighting sample (evidence nodes keep
	 * their evidence, the others are sampled from their tables given their parents), drawn again while it
	 * has probability 0: while its evidence is impossible given the sampled parents, or, through rounding, a
	 * sampled state has a table entry of 0. Before #556 the chain started there anyway; a node's
	 * Markov-blanket distribution could then be all zeros, normalising it gave NaN, the sampled state became
	 * -1, and the next table lookup failed with a negative index. A sample that agrees with the evidence
	 * draws the same random numbers as before, so seeded results that did not fail are unchanged.
	 * @param sampledStates filled with the starting state, in sampling order
	 * @throws IllegalStateException if {@link #MAX_START_ATTEMPTS} samples all have probability 0: the
	 * evidence is impossible, or too unlikely to reach by sampling
	 */
	protected void drawStartingState(int[] sampledStates) {
		for (Node node : samplingNodeOrderQueue) {
			getStrengths((TreeVariable) node); // refuses evidence that the chain can't count, before it starts
		}
		for (int attempt = 0; attempt < MAX_START_ATTEMPTS; attempt++) {
			LikelihoodWeightingSampling lw = new LikelihoodWeightingSampling();
			// share the generator, so a seeded Gibbs run is reproducible (#336)
			lw.setRandom(getRandom());
			lw.start(pn, 1);
			for (int i = 0; i < sampledStates.length; i++) {
				sampledStates[i] = IMonteCarloSampling.stateIndex(lw.getSampledStatesMatrix()[0][i]);
			}
			if (hasPositiveProbability(sampledStates)) {
				return;
			}
		}
		throw new IllegalStateException("Gibbs sampling found no state that agrees with the evidence in "
				+ MAX_START_ATTEMPTS + " samples: the evidence is impossible, or too unlikely for sampling. "
				+ "Use an exact algorithm (junction tree).");
	}

	/**
	 * @param sampledStates a state of every node, in sampling order, evidence nodes at their evidence
	 * @return true if every node's table gives its state a positive probability given its parents' states
	 */
	private boolean hasPositiveProbability(int[] sampledStates) {
		for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
			ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(i);
			double[] pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), node);
			if (sampledStates[i] < 0 || sampledStates[i] >= pmf.length || !(pmf[sampledStates[i]] > 0)) {
				return false;
			}
		}
		return true;
	}

	/** Builds the index caches of the current queue, once per run. */
	private void buildIndexCache() {
		if (indexCache != null) {
			return;
		}
		indexCache = new IdentityHashMap<Node, Integer>();
		for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
			indexCache.put(samplingNodeOrderQueue.get(i), i);
		}
		parentsCache = new IdentityHashMap<Node, List<Integer>>();
		childrenCache = new IdentityHashMap<Node, List<Integer>>();
	}

	/**
	 * Cached for each run: the queue does not change while sampling, and the uncached lookup compares node
	 * names across the whole queue, many times per trial.
	 */
	@Override
	protected Integer getIndexInQueue(Node node) {
		buildIndexCache();
		Integer index = indexCache.get(node);
		return index != null ? index : super.getIndexInQueue(node);
	}

	/** Cached for each run, see {@link #getIndexInQueue(Node)}. A copy, so callers may change it. */
	@Override
	protected List<Integer> getParentsIndexesInQueue(ProbabilisticNode node) {
		buildIndexCache();
		List<Integer> indexes = parentsCache.get(node);
		if (indexes == null) {
			indexes = super.getParentsIndexesInQueue(node);
			parentsCache.put(node, indexes);
		}
		return new ArrayList<Integer>(indexes);
	}

	/**
	 * Return the indexes (sampling order) in the queue for the children of a given node; cached for each
	 * run, see {@link #getIndexInQueue(Node)}.
	 * @param node The node to retrieve the children for finding the indexes.
	 * @return List of indexes (sampling order) of a node's children in the queue; a copy, so callers may change it.
	 */
	protected List<Integer> getChildrenIndexesInQueue(ProbabilisticNode node) {
		buildIndexCache();
		List<Integer> indexes = childrenCache.get(node);
		if (indexes == null) {
			indexes = computeChildrenIndexesInQueue(node);
			childrenCache.put(node, indexes);
		}
		return new ArrayList<Integer>(indexes);
	}

	/**
	 * Creates the probability mass function based on the markov blanket of the given node.
	 * @param sampledStates The states (sampledStates[nodeIndex]) sampled for the nodes (nodeIndex).
	 * @param parentsIndexes The index for each parent of node.
	 * @param childrenIndexes The index for each child of node.
	 * @param node The node/RV to calculate the pmf.
	 * @return The probability mass function (pmf) of the node RV, given its markov blanket.
	 */
	protected double[] getProbabilityMassFunction(int[] sampledStates,
			List<Integer> parentsIndexes, List<Integer> childrenIndexes, ProbabilisticNode node) {
		int[] sampledStatesCopy = new int[sampledStates.length];
		System.arraycopy(sampledStates, 0, sampledStatesCopy, 0, sampledStates.length);
		int statesSize = node.getStatesSize();
		int childIndex;
		int nodeIndex = getIndexInQueue(node);
		double[] pmf = new double[statesSize];
		double[] pmfNode = new double[statesSize];
		// the fast, precomputed pmf of the superclass reads the same cells without name lookups or allocation (#2694);
		// its array is a buffer, so it is copied here and read at once for the children
		pmfNode = getProbabilityMassFunction(nodeIndex, sampledStatesCopy);
		System.arraycopy(pmfNode, 0, pmf, 0, pmfNode.length);
		ProbabilisticNode child;
		double probChild;
		for (int j = 0; j < childrenIndexes.size(); j++) {
			childIndex = childrenIndexes.get(j);
			child = (ProbabilisticNode)samplingNodeOrderQueue.get(childIndex);
			for (int i = 0; i < node.getStatesSize(); i++) {
				sampledStatesCopy[nodeIndex] = i;
				probChild = getProbabilityMassFunction(childIndex, sampledStatesCopy)[sampledStatesCopy[childIndex]];
				pmf[i] *= probChild;
			}
		}
		double[] strengths = getStrengths(node);
		for (int i = 0; strengths != null && i < pmf.length; i++) {
			pmf[i] *= strengths[i];
		}
		double total = 0;
		for (int i = 0; i < pmf.length; i++) {
			total += pmf[i];
		}
		if (!(total > 0)) {
			// the current state has probability 0; drawStartingState prevents it, so this is a bug (#556)
			throw new IllegalStateException("Gibbs sampling reached a state of probability 0 at node "
					+ node.getName() + "; its Markov-blanket distribution is all zeros.");
		}
		normalize(pmf);
		return pmf;
	}

	protected void normalize(double[] doubleList) {

		double total = 0;
		for (int i = 0; i < doubleList.length; i++) {
			total += doubleList[i];
		}

		for (int i = 0; i < doubleList.length; i++) {
			doubleList[i] /= total;
		}

	}

	/**
	 * Return the indexes (sampling order) in the queue for the children of a given node.
	 * @param node The node to retrieve the children for finding the indexes.
	 * @return List of indexes (sampling order) of a node's children in the queue.
	 */
	private List<Integer> computeChildrenIndexesInQueue(ProbabilisticNode node) {
		List<Integer> indexes = new ArrayList<Integer>();
		ArrayList<Node> children = node.getChildren();
		for(int i = 0 ; i < children.size();i++){
			Node childNode = children.get(i);
			indexes.add(getIndexInQueue(childNode));
		}
		return indexes;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#run()
	 */
	public void run() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}
		sample();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
		showWarningIfUnreliable();
	}

	/**
	 * Runs the sampling for inference, without notifying the listeners. With several chains it stops early
	 * once the chains agree and every standard error is at most {@link #getTargetStandardError()}, and keeps
	 * no sampled states matrix.
	 * @see #run()
	 * @see #reset()
	 * @see #propagate()
	 */
	protected void sample() {
		if (chains > 1) {
			runChains(pn, sampleSize, getElapsedTimeMillis(), true, false);
		} else {
			startOneChain(pn, sampleSize, getElapsedTimeMillis());
		}
	}

	/**
	 * Shows {@link #getReliabilityWarning()} in a dialog over the network window, if the last run is not
	 * reliable, the algorithm has a mediator (it runs in the editor) and there is a display.
	 */
	protected void showWarningIfUnreliable() {
		if (!warningShown || mediator == null || GraphicsEnvironment.isHeadless()) {
			return;
		}
		String warning = getReliabilityWarning();
		if (warning != null) {
			JOptionPane.showMessageDialog(mediator.getScreen(), warning,
					resources().getString("gibbsUnreliableTitle"), JOptionPane.WARNING_MESSAGE);
		}
	}

	/** @return this plug-in's texts, loaded with its class loader (the core's default loader cannot see them) */
	public static ResourceBundle resources() {
		unbbayes.util.ResourceController controller = unbbayes.util.ResourceController.newInstance();
		Locale locale = controller.getDefaultLocale();
		return controller.getBundle(unbbayes.simulation.sampling.resources.GibbsResources.class.getName(),
				locale, GibbsSampling.class.getClassLoader());
	}

	/**
	 * @return null if the last run is reliable (or ran one chain, which has no diagnostics); otherwise a
	 * message for the user, in the current language, with the largest R-hat and standard error
	 * @see #isReliable()
	 */
	public String getReliabilityWarning() {
		if (lastChains == null || isReliable()) {
			return null;
		}
		double rHat = getLargestRHat();
		double error = getLargestStandardError();
		return MessageFormat.format(resources().getString("gibbsUnreliable"),
				Double.isNaN(rHat) ? "?" : String.format("%.2f", rHat),
				Double.isNaN(error) ? "?" : String.format("%.1f", error * 100),
				String.format("%.2f", MAX_RELIABLE_R_HAT),
				String.format("%.0f", MAX_RELIABLE_STANDARD_ERROR * 100));
	}

	/**
	 * @return true if the last run had several chains that agree (largest R-hat at most
	 * {@link #MAX_RELIABLE_R_HAT}) and every standard error is at most {@link #MAX_RELIABLE_STANDARD_ERROR};
	 * false otherwise, also when the run was too short to tell, or ran one chain
	 */
	public boolean isReliable() {
		if (lastChains == null) {
			return false;
		}
		double rHat = getLargestRHat();
		double error = getLargestStandardError();
		return rHat <= MAX_RELIABLE_R_HAT && error <= MAX_RELIABLE_STANDARD_ERROR;
	}


	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#setNetwork(unbbayes.prs.Graph)
	 */
	public void setNetwork(Graph g) throws IllegalArgumentException {
		this.pn = (ProbabilisticNetwork)g;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getNetwork()
	 */
	public Graph getNetwork() {
		return this.pn;
	}


	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getDescription()
	 */
	public String getDescription() {
		return this.resource.getString("gibbsAlgorithmDescription");
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getName()
	 */
	public String getName() {
		return this.resource.getString("gibbsAlgorithmName");
	}

	/**
	 * @return the sampleSize
	 */
	public int getSampleSize() {
		return sampleSize;
	}

	/**
	 * @param sampleSize the largest number of trials of all chains together (inference may stop earlier)
	 */
	public void setSampleSize(int sampleSize) {
		this.sampleSize = sampleSize;
	}

	/**
	 * @return the number of initial trials of the one-chain sampler not counted in the marginals (0 by default).
	 * @see #setBurnIn(int)
	 */
	public int getBurnIn() {
		return burnIn;
	}

	/**
	 * Sets how many initial trials the one-chain sampler ({@code setChains(1)}) discards (burn-in) before
	 * the sampled probabilities count toward the marginals. Burn-in trials are part of
	 * {@link #getSampleSize()}: with a sample size of 1000 and a burn-in of 200, the marginals come from the
	 * last 800 trials. Each trial resamples a single node, so a burn-in of {@code k * nodeCount} discards
	 * {@code k} full sweeps. If the burn-in is not smaller than the sample size, no trial counts and the
	 * marginals are uniform. Several chains ignore it: they discard the first half of every chain.
	 * @param burnIn number of trials to discard; 0 (the default) keeps every trial.
	 * @throws IllegalArgumentException if burnIn is negative.
	 */
	public void setBurnIn(int burnIn) {
		if (burnIn < 0) {
			throw new IllegalArgumentException("burn-in must not be negative: " + burnIn);
		}
		this.burnIn = burnIn;
	}

	/**
	 * @return the number of chains; {@link #DEFAULT_CHAINS} by default
	 * @see #setChains(int)
	 */
	public int getChains() {
		return chains;
	}

	/**
	 * Sets the number of independent chains (#550, #675). Two or more: block-Gibbs chains from consistent
	 * starts, with diagnostics, right on networks with deterministic nodes (see the class comment). 1: the
	 * one single-site chain of version 1.1.0, kept for comparison; it gives wrong answers on networks with
	 * deterministic nodes and has no diagnostics.
	 * @param chains the number of chains, at least 1
	 * @throws IllegalArgumentException if chains is less than 1
	 */
	public void setChains(int chains) {
		if (chains < 1) {
			throw new IllegalArgumentException("there must be at least one chain: " + chains);
		}
		this.chains = chains;
	}

	/** @return the target standard error of inference, as a probability */
	public double getTargetStandardError() {
		return targetStandardError;
	}

	/**
	 * Inference ({@link #run()}, {@link #propagate()}) with several chains stops before the sample size once
	 * every standard error is at most this and the largest R-hat at most {@link #CONVERGED_R_HAT}.
	 * @param targetStandardError as a probability; 0 runs every trial
	 * @throws IllegalArgumentException if negative
	 */
	public void setTargetStandardError(double targetStandardError) {
		if (!(targetStandardError >= 0)) {
			throw new IllegalArgumentException("target standard error must not be negative: " + targetStandardError);
		}
		this.targetStandardError = targetStandardError;
	}

	/** @return whether the editor shows a warning after an unreliable run (true by default) */
	public boolean isWarningShown() {
		return warningShown;
	}

	/** @param warningShown whether the editor shows a warning after an unreliable run */
	public void setWarningShown(boolean warningShown) {
		this.warningShown = warningShown;
	}

	/** @return the sweeps each chain ran in the last run; 0 after a one-chain run */
	public int getSweepsPerChain() {
		return lastChains == null ? 0 : lastChains.sweeps();
	}

	/**
	 * The largest split R-hat of the last run, over every state of every node without evidence: about 1 when
	 * the chains agree; above {@link #MAX_RELIABLE_R_HAT} they disagree.
	 * @return the largest R-hat; NaN after a one-chain run or a run too short to tell
	 */
	public double getLargestRHat() {
		return lastChains == null ? Double.NaN : lastChains.getLargestRHat();
	}

	/**
	 * The standard error of an estimated marginal in the last run, from batch means of every chain.
	 * @param node a node of the network
	 * @param state a state index of the node
	 * @return the standard error, as a probability; 0 for evidence nodes; NaN after a one-chain run or a run
	 * too short to tell
	 */
	public double getStandardError(Node node, int state) {
		if (lastChains == null) {
			return Double.NaN;
		}
		if (isObserved((TreeVariable) node)) {
			return 0;
		}
		return lastChains.standardError(samplingNodeOrderQueue.indexOf(node), state);
	}

	/**
	 * @return the largest {@link #getStandardError(Node, int)} of the last run; NaN after a one-chain run or
	 * a run too short to tell
	 */
	public double getLargestStandardError() {
		return lastChains == null ? Double.NaN : lastChains.getLargestStandardError();
	}

	/**
	 * @return the smallest effective sample size of the last run, over every state of every node without
	 * evidence: how many independent draws would give the same standard error; NaN after a one-chain run
	 */
	public double getSmallestEffectiveSampleSize() {
		return lastChains == null ? Double.NaN : lastChains.getSmallestEffectiveSampleSize();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#reset()
	 */
	public void reset() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}
		this.pn.resetEvidences();
		this.sample();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterReset(this);
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#propagate()
	 */
	public void propagate() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}
		this.sample();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
		showWarningIfUnreliable();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#addInferencceAlgorithmListener(unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener)
	 */
	public void addInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		if (listener != null && !inferenceAlgorithmListeners.contains(listener)) {
			inferenceAlgorithmListeners.add(listener);
		}
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#removeInferencceAlgorithmListener(unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener)
	 */
	public void removeInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		inferenceAlgorithmListeners.remove(listener);
	}

	/**
	 * @return the listeners notified before and after {@link #run()}, {@link #reset()} and
	 * {@link #propagate()}, in the order they were added. A copy: changing it changes nothing.
	 */
	public List<IInferenceAlgorithmListener> getInferenceAlgorithmListeners() {
		return new ArrayList<IInferenceAlgorithmListener>(inferenceAlgorithmListeners);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#setMediator(unbbayes.controller.INetworkMediator)
	 */
	public void setMediator(INetworkMediator mediator) {
		this.mediator = mediator;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getMediator()
	 */
	public INetworkMediator getMediator() {
		return mediator;
	}

}
