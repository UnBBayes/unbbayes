package unbbayes.simulation.sampling;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * 
 * Gibbs sampling: approximate inference by a Markov chain over the states of all nodes.
 * <p>
 * The first trial draws one sample with {@link LikelihoodWeightingSampling} as the starting point,
 * drawn again until it agrees with the evidence (has a positive weight, see
 * {@link #drawStartingState(int[])}). Each later trial copies the previous trial's states and resamples
 * one non-evidence node (the nodes take turns in sampling order) from its distribution given its Markov
 * blanket: its parents, its children and its children's parents. Evidence nodes keep their evidence state.
 * <p>
 * The marginals are not counts of sampled states: every trial adds each non-evidence node's
 * Markov-blanket distribution to {@link #marginalMap} (a Rao-Blackwellised estimate), and
 * {@link #fillMarginals()} normalizes the sums. There is no burn-in by default: every trial counts.
 * <p>
 * <b>Deterministic nodes (#550, #556).</b> One chain changes one node at a time, so it cannot leave a
 * state when a child is a deterministic function of its parents (an OR, say): the chain is not ergodic
 * and its marginals depend on where it started. {@link #setSweepsPerChain(int)} makes the sampler run
 * many short chains instead, each started from a new importance sample and weighted by that sample's
 * importance weight (see {@link #drawWeightedStart(int[])}). A Gibbs step leaves the posterior unchanged,
 * so a weighted start that represents the posterior still represents it after any number of steps
 * (importance sampling followed by MCMC moves). The estimate is then consistent as the number of chains
 * grows, whether or not one chain can reach every state; when it can, the Gibbs steps also lower the
 * variance. Because the chains are independent, their spread gives an honest standard error
 * ({@link #getStandardError(Node, int)}), and the spread of their weights an effective number of chains
 * ({@link #getEffectiveChainCount()}): callers can tell when the estimate is not to be trusted.
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 *
 */
// TODO ROMMEL - CREATE ONE SAMPLING THAT USES MAPMCSAMPLING
public class GibbsSampling extends MatrixMonteCarloSampling implements IInferenceAlgorithm {
	
	protected ProbabilisticNetwork pn;
	protected int sampleSize;
	
	protected List<Node> evidenceNodeList;
	
	protected Map<Node, Float[]> marginalMap;
	
	/** Load resource file from util */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.util.resources.UtilResources.class.getName());
	private INetworkMediator mediator;

	/** Listeners notified by {@link #run()}, {@link #reset()} and {@link #propagate()} (issue #326). */
	private final List<IInferenceAlgorithmListener> inferenceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>();

	/**
	 * Number of initial trials whose probabilities are not counted in the marginals (issue #336).
	 * Each trial resamples one node, in sampling order. 0 (the default) counts every trial, as before.
	 */
	private int burnIn = 0;

	/**
	 * Length of each chain in sweeps (a sweep resamples every node once); 0 runs one chain (#556).
	 * @see #setSweepsPerChain(int)
	 */
	private int sweepsPerChain = 0;

	/** Trials per chain in the current run: {@link #sweepsPerChain} times the number of nodes; 0 is one chain. */
	private int trialsPerChain = 0;

	/**
	 * Importance weight of the current chain's start; 1 with one chain. 0 marks a chain that found no start
	 * before the time limit: it is skipped.
	 */
	private double chainWeight = 1.0;

	/** Unweighted sums of the current chain's Markov-blanket distributions, per node (restarts only). */
	private Map<Node, double[]> chainSums;

	/** Counted trials of the current chain (restarts only). */
	private int chainTrials = 0;

	/** Chains that counted, their weights summed, and their squared weights summed (restarts only). */
	private int chainCount = 0;
	private double weightSum = 0, squaredWeightSum = 0;

	/**
	 * Per node and state, over the chains (m = a chain's mean, w = its weight): the sums of w*m, w*w*m and
	 * w*w*m*m. They give the estimate sum(w*m)/sum(w) and its between-chain standard error (restarts only).
	 */
	private Map<Node, double[]> weightedMeanSums, squaredWeightMeanSums, squaredWeightSquaredMeanSums;

	/** When the current run started, for the time limit of the start search. */
	private long runStartMillis;

	/** Cached queue indexes, rebuilt for every run: index of each node, of its parents and of its children. */
	private Map<Node, Integer> indexCache;
	private Map<Node, List<Integer>> parentsCache, childrenCache;

	/**
	 * For the start proposal (restarts only), per queue index of a non-evidence node: the evidence children
	 * whose other parents all come earlier in the queue or are evidence, so that their evidence can be taken
	 * into account when this node is sampled. Each evidence node is in at most one list.
	 */
	private List<List<Integer>> lookaheadChildren;

	/** Per queue index: true if an evidence node is taken into account by a parent's lookahead. */
	private boolean[] absorbedEvidence;

	/** How many samples a start search tries before giving up (see {@link #drawStartingState(int[])}). */
	public static final int MAX_START_ATTEMPTS = 100000;
	
	public GibbsSampling() {
		this.sampleSize = 100000;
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
	 * Runs Gibbs sampling on the network and stores the estimated marginals in its nodes.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param ellapsedTimeMillis : the sampling process will stop after executing this amount of time
	 * in milliseconds
	 */
	public void start(ProbabilisticNetwork pn , int nTrials, long ellapsedTimeMillis){
		this.setNetwork(pn);
		this.sampleSize = nTrials;
		this.marginalMap = new HashMap<Node, Float[]>();
		this.chainSums = new HashMap<Node, double[]>();
		this.weightedMeanSums = new HashMap<Node, double[]>();
		this.squaredWeightMeanSums = new HashMap<Node, double[]>();
		this.squaredWeightSquaredMeanSums = new HashMap<Node, double[]>();
		Float[] marginal;
		for (Node node : pn.getNodes()) {
			marginal = new Float[node.getStatesSize()];
			for (int i = 0; i < marginal.length; i++) {
				marginal[i] = 0.0f;
			}
			marginalMap.put(node, marginal);
			chainSums.put(node, new double[node.getStatesSize()]);
			weightedMeanSums.put(node, new double[node.getStatesSize()]);
			squaredWeightMeanSums.put(node, new double[node.getStatesSize()]);
			squaredWeightSquaredMeanSums.put(node, new double[node.getStatesSize()]);
		}
		this.trialsPerChain = sweepsPerChain * pn.getNodeCount();
		this.chainWeight = 1.0;
		this.chainTrials = 0;
		this.chainCount = 0;
		this.weightSum = 0;
		this.squaredWeightSum = 0;
		this.indexCache = null;
		this.parentsCache = null;
		this.childrenCache = null;
		this.lookaheadChildren = null;
		this.runStartMillis = System.currentTimeMillis();
		super.start(pn, nTrials, ellapsedTimeMillis);
		closeChain();
		fillMarginals();
	}
	
	/**
	 * Uses the weighted sums of the sampled Markov-blanket distributions in order to update the
	 * marginal probabilities of all non-evidence nodes.
	 */
	public void fillMarginals() {
		float[] marginal;
		for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
			TreeVariable node = (TreeVariable)samplingNodeOrderQueue.get(i);
			if (!node.hasEvidence()) {
				marginal = new float[node.getStatesSize()];
				// One chain: the sums of the node's Markov-blanket distributions, in float, as before #556
				// (the same numbers to the last digit). Restarts: the chains' means weighted by their starts.
				double[] sums = new double[marginal.length];
				for (int j = 0; j < marginal.length; j++) {
					sums[j] = trialsPerChain > 0 ? weightedMeanSums.get(node)[j] : marginalMap.get(node)[j];
				}
				double sum = 0.0;
				for (int j = 0; j < marginal.length; j++) {
					// NOTE dividing by nTrials can also normalize, but it is not certain whether we really executed nTrials samples in an anytime inference
					// because we may have had aborted execution, so it is unsafe to divide by nTrials
					sum += sums[j];
				}
				if (sum <= 0.0f) {
					// number of samples was not enough to fill this marginal. Fill with uniform by default
					for (int j = 0; j < marginal.length; j++) {
						marginal[j] = 1f/marginal.length;
					}
				} else {
					// just normalize 
					for (int j = 0; j < marginal.length; j++) {
						marginal[j] = (float) (sums[j]/sum);
					}
				}
				node.initMarginalList();
//				node.addLikeliHood(marginal);
				node.setMarginalProbabilities(marginal);
			}
		}
	}

	@Override
	/**
	 * One Gibbs step: resamples one non-evidence node given its Markov blanket, then adds every
	 * non-evidence node's Markov-blanket distribution to the marginal sums.
	 * The first trial of a chain draws its starting state instead (see {@link #drawStartingState(int[])}).
	 */
	protected void simulate(int nTrial) {
		double[] pmf;
		
		// trial number inside the current chain; with one chain (sweepsPerChain 0) it is nTrial (#556)
		int step = trialsPerChain > 0 ? nTrial % trialsPerChain : nTrial;
		int nodeIndex = step % samplingNodeOrderQueue.size();
		ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(nodeIndex);
		
		// Define sampledStates
		int[] sampledStates = new int[pn.getNodeCount()];
		// trials in the burn-in still move the chain, but do not count toward the marginals (#336)
		boolean counted = nTrial >= burnIn;
		if (step == 0) {
			// A new chain starts from a sample that agrees with the evidence
			if (trialsPerChain > 0) {
				closeChain();
				chainWeight = drawWeightedStart(sampledStates);
			} else {
				drawStartingState(sampledStates);
			}
		// Use previous sampledStates for every other trial
		} else {
			for (int i = 0; i < sampledStates.length; i++) {
				sampledStates[i] = IMonteCarloSampling.stateIndex(sampledStatesMatrix[nTrial-1][i]);
			}
			
			// Compute pmf and sample state of the nth node (one node sampled per trial - in order).
			// A chain without a start (weight 0, time limit reached) does not move.
			if (!node.hasEvidence() && chainWeight > 0) {
				pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), getChildrenIndexesInQueue(node), node);
				
				sampledStates[nodeIndex] = getState(pmf);
				
				if (counted) {
					addToMarginals(node, pmf);
				}
			// If it is an evidence node, then we do not need to sample it.
			} else if (node.hasEvidence()) {
				sampledStates[nodeIndex] = node.getEvidence();
			}
			
		}
		
		counted &= chainWeight > 0;
		for(int i = 0 ; i < samplingNodeOrderQueue.size(); i++){
			// For every other non-evidence node, compute and 
			// store its pmf (to compute expectation) based on the new sampledStates
			node = (ProbabilisticNode)samplingNodeOrderQueue.get(i);
			if (counted && !node.hasEvidence() && (step == 0 || i != nodeIndex)) {
				pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), getChildrenIndexesInQueue(node), node);
				addToMarginals(node, pmf);
			}
			// For every node, stores the sampled state
			sampledStatesMatrix[nTrial][i] = (byte)sampledStates[i];
		}	
		if (counted) {
			chainTrials++;
		}
		
	}

	/**
	 * Adds a node's Markov-blanket distribution to its marginal sums: the float sums of
	 * {@link #marginalMap}, as before #556 ({@link #fillMarginals()} uses them when there is one chain),
	 * and the current chain's sums.
	 * @param node a non-evidence node
	 * @param pmf its distribution given its Markov blanket in the current state
	 */
	private void addToMarginals(Node node, double[] pmf) {
		double[] sums = chainSums.get(node);
		Float[] unweighted = marginalMap.get(node);
		for (int j = 0; j < pmf.length; j++) {
			sums[j] += pmf[j];
			unweighted[j] += (float)pmf[j];
		}
	}

	/**
	 * Ends the current chain (restarts only): adds its mean distributions, with its weight, to the sums
	 * behind the estimate and its standard error, and clears its sums. A chain with no counted trial or
	 * with weight 0 adds nothing.
	 */
	private void closeChain() {
		if (trialsPerChain <= 0) {
			return;
		}
		if (chainTrials > 0 && chainWeight > 0) {
			double w = chainWeight;
			chainCount++;
			weightSum += w;
			squaredWeightSum += w * w;
			for (Map.Entry<Node, double[]> entry : chainSums.entrySet()) {
				double[] sums = entry.getValue();
				double[] wm = weightedMeanSums.get(entry.getKey());
				double[] wwm = squaredWeightMeanSums.get(entry.getKey());
				double[] wwmm = squaredWeightSquaredMeanSums.get(entry.getKey());
				for (int j = 0; j < sums.length; j++) {
					double mean = sums[j] / chainTrials;
					wm[j] += w * mean;
					wwm[j] += w * w * mean;
					wwmm[j] += w * w * mean * mean;
				}
			}
		}
		for (double[] sums : chainSums.values()) {
			java.util.Arrays.fill(sums, 0);
		}
		chainTrials = 0;
	}

	/**
	 * Draws the starting state of the only chain (one chain, {@link #getSweepsPerChain()} 0): one
	 * likelihood-weighting sample (evidence nodes keep their evidence, the others are sampled from their
	 * tables given their parents), drawn again while it has probability 0: while its evidence is
	 * impossible given the sampled parents, or, through rounding, a sampled state has a table entry of 0.
	 * Before #556 the chain started there anyway; a node's Markov-blanket distribution could then be all
	 * zeros, normalising it gave NaN, the sampled state became -1, and the next table lookup failed with a
	 * negative index. A sample that agrees with the evidence draws the same random numbers as before, so
	 * seeded results that did not fail are unchanged.
	 * @param sampledStates filled with the starting state, in sampling order
	 * @throws IllegalStateException if {@link #MAX_START_ATTEMPTS} samples all have probability 0: the
	 * evidence is impossible, or too unlikely to reach by sampling
	 */
	protected void drawStartingState(int[] sampledStates) {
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
		throw noStartFound();
	}

	/** @return the error for evidence that no start search could reach */
	private IllegalStateException noStartFound() {
		return new IllegalStateException("Gibbs sampling found no state that agrees with the evidence in "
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

	/**
	 * Draws the starting state of a chain when there are restarts, with its importance weight.
	 * <p>
	 * The proposal is likelihood weighting with a one-step lookahead: nodes are sampled in sampling order;
	 * when a non-evidence node X is the last unsampled parent of an evidence node E, X is sampled from
	 * P(X | parents) * P(E = e | X, E's other parents), normalised, and the weight is multiplied by the
	 * normaliser; every other evidence node multiplies the weight by P(E = e | parents), as in likelihood
	 * weighting. The weight is then P(state, evidence) / proposal(state), so the weighted starts represent the
	 * posterior. On MEBN situations, where evidence often has probability 0 for most states of its parents,
	 * plain likelihood weighting almost never agrees with the evidence (the Starship situation of #556: 11
	 * in 300000 samples); the lookahead avoids most of those dead ends.
	 * <p>
	 * A sample of weight 0 is dropped and drawn again; that does not bias the weighted estimate. After the
	 * first chain, the search stops at the time limit ({@link #getElapsedTimeMillis()}) and returns 0: that
	 * chain is skipped.
	 * @param sampledStates filled with the starting state, in sampling order
	 * @return the importance weight of the start, positive; 0 if the time limit stopped the search
	 * @throws IllegalStateException if the first chain finds no start in {@link #MAX_START_ATTEMPTS} samples
	 */
	protected double drawWeightedStart(int[] sampledStates) {
		buildLookahead();
		int size = samplingNodeOrderQueue.size();
		for (int attempt = 0; attempt < MAX_START_ATTEMPTS; attempt++) {
			if (chainCount > 0 && attempt % 64 == 63
					&& System.currentTimeMillis() - runStartMillis > getElapsedTimeMillis()) {
				return 0;
			}
			// evidence nodes first, as a lookahead may read an evidence parent that comes later in the queue
			for (int i = 0; i < size; i++) {
				TreeVariable node = (TreeVariable)samplingNodeOrderQueue.get(i);
				if (node.hasEvidence()) {
					sampledStates[i] = node.getEvidence();
				}
			}
			double weight = 1.0;
			for (int i = 0; i < size && weight > 0; i++) {
				ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(i);
				double[] pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), node);
				if (node.hasEvidence()) {
					if (!absorbedEvidence[i]) {
						weight *= pmf[sampledStates[i]];
					}
					continue;
				}
				List<Integer> children = lookaheadChildren.get(i);
				if (!children.isEmpty()) {
					for (int s = 0; s < pmf.length; s++) {
						if (pmf[s] > 0) {
							sampledStates[i] = s;
							for (int c : children) {
								ProbabilisticNode child = (ProbabilisticNode)samplingNodeOrderQueue.get(c);
								pmf[s] *= getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(child), child)[sampledStates[c]];
							}
						}
					}
				}
				double total = 0;
				for (int s = 0; s < pmf.length; s++) {
					total += pmf[s];
				}
				if (!(total > 0)) {
					weight = 0;
					break;
				}
				for (int s = 0; s < pmf.length; s++) {
					pmf[s] /= total;
				}
				sampledStates[i] = getState(pmf);
				if (sampledStates[i] < 0 || !(pmf[sampledStates[i]] > 0)) {
					weight = 0; // rounding picked a state of probability 0
					break;
				}
				if (!children.isEmpty()) {
					weight *= total;
				}
			}
			if (weight > 0) {
				return weight;
			}
		}
		if (chainCount > 0) {
			return 0;
		}
		throw noStartFound();
	}

	/** Fills {@link #lookaheadChildren} and {@link #absorbedEvidence} for the current queue, once per run. */
	private void buildLookahead() {
		if (lookaheadChildren != null) {
			return;
		}
		int size = samplingNodeOrderQueue.size();
		lookaheadChildren = new ArrayList<List<Integer>>(size);
		for (int i = 0; i < size; i++) {
			lookaheadChildren.add(new ArrayList<Integer>());
		}
		absorbedEvidence = new boolean[size];
		for (int c = 0; c < size; c++) {
			TreeVariable child = (TreeVariable)samplingNodeOrderQueue.get(c);
			if (!child.hasEvidence()) {
				continue;
			}
			// the last non-evidence parent in sampling order sees every other parent already sampled
			int last = -1;
			for (int p : getParentsIndexesInQueue((ProbabilisticNode)child)) {
				if (!((TreeVariable)samplingNodeOrderQueue.get(p)).hasEvidence()) {
					last = Math.max(last, p);
				}
			}
			if (last >= 0) {
				lookaheadChildren.get(last).add(c);
				absorbedEvidence[c] = true;
			}
		}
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
		pmfNode = getProbabilityMassFunction(sampledStatesCopy, parentsIndexes, node);
		System.arraycopy(pmfNode, 0, pmf, 0, pmfNode.length);
		ProbabilisticNode child;
		double probChild;
		for (int j = 0; j < childrenIndexes.size(); j++) {
			childIndex = childrenIndexes.get(j);
			child = (ProbabilisticNode)samplingNodeOrderQueue.get(childIndex);
			for (int i = 0; i < node.getStatesSize(); i++) {
				sampledStatesCopy[nodeIndex] = i;
				probChild = getProbabilityMassFunction(sampledStatesCopy, getParentsIndexesInQueue(child), child)[sampledStatesCopy[childIndex]];
				pmf[i] *= probChild;
			}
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
		/*
		 * System.out.println("Node " + node.getName()); for (int i = 0; i <
		 * pmf.length; i++) { System.out.print(node.getStateAt(i) + " = " +
		 * pmf[i] + " "); } System.out.println();
		 */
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
	}

	/**
	 * Runs the sampling, without notifying the listeners.
	 * @see #run()
	 * @see #reset()
	 * @see #propagate()
	 */
	protected void sample() {
		start(pn, sampleSize, getElapsedTimeMillis());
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
	 * @param sampleSize the sampleSize to set
	 */
	public void setSampleSize(int sampleSize) {
		this.sampleSize = sampleSize;
	}

	/**
	 * @return the number of initial trials not counted in the marginals (0 by default).
	 * @see #setBurnIn(int)
	 */
	public int getBurnIn() {
		return burnIn;
	}

	/**
	 * Sets how many initial trials are discarded (burn-in) before the sampled probabilities count
	 * toward the marginals. Burn-in trials are part of {@link #getSampleSize()}: with a sample size
	 * of 1000 and a burn-in of 200, the marginals come from the last 800 trials. Each trial resamples
	 * a single node, so a burn-in of {@code k * nodeCount} discards {@code k} full sweeps.
	 * If the burn-in is not smaller than the sample size, no trial counts and the marginals are uniform.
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
	 * @return the length of each chain in sweeps; 0 (the default) runs one chain.
	 * @see #setSweepsPerChain(int)
	 */
	public int getSweepsPerChain() {
		return sweepsPerChain;
	}

	/**
	 * Runs many short chains instead of one (#556). Each chain starts from a new likelihood-weighting sample
	 * that agrees with the evidence, runs this many sweeps (a sweep is one trial per node, so a chain is
	 * {@code sweepsPerChain * nodeCount} trials of {@link #getSampleSize()}), and counts with the weight of
	 * its start. Use it when the network has deterministic nodes (tables with 0 and 1 entries): one chain
	 * cannot leave a state there, so its marginals depend on where it started, while weighted restarts give
	 * the right marginals as the number of chains grows. Short chains mean more chains for the same sample
	 * size; on networks where one chain mixes well, longer chains lower the variance.
	 * @param sweepsPerChain sweeps per chain; 0 (the default) runs one chain for the whole sample, as before.
	 * @throws IllegalArgumentException if sweepsPerChain is negative.
	 */
	public void setSweepsPerChain(int sweepsPerChain) {
		if (sweepsPerChain < 0) {
			throw new IllegalArgumentException("sweeps per chain must not be negative: " + sweepsPerChain);
		}
		this.sweepsPerChain = sweepsPerChain;
	}

	/**
	 * @return how many chains counted in the last run (restarts only; 0 with one chain)
	 * @see #setSweepsPerChain(int)
	 */
	public int getChainCount() {
		return chainCount;
	}

	/**
	 * @return the effective number of chains of the last run, (sum of weights)^2 / sum of squared weights:
	 * the number of equally weighted chains that would give the same precision. Much smaller than
	 * {@link #getChainCount()} when a few starts carry most of the weight. 0 with one chain.
	 */
	public double getEffectiveChainCount() {
		return squaredWeightSum > 0 ? weightSum * weightSum / squaredWeightSum : 0;
	}

	/**
	 * The standard error of an estimated marginal, from the spread of the independent chains of the last
	 * run (the delta-method error of a weighted mean). It holds whether or not one chain can reach every
	 * state, but it is itself unreliable when {@link #getEffectiveChainCount()} is small.
	 * @param node a node of the network
	 * @param state a state index of the node
	 * @return the standard error, as a probability; NaN with one chain or fewer than two chains, 0 for
	 * evidence nodes
	 */
	public double getStandardError(Node node, int state) {
		if (trialsPerChain <= 0 || chainCount < 2) {
			return Double.NaN;
		}
		if (((TreeVariable)node).hasEvidence()) {
			return 0;
		}
		double estimate = weightedMeanSums.get(node)[state] / weightSum;
		double variance = squaredWeightSquaredMeanSums.get(node)[state]
				- 2 * estimate * squaredWeightMeanSums.get(node)[state]
				+ estimate * estimate * squaredWeightSum;
		return Math.sqrt(Math.max(0, variance)) / weightSum;
	}

	/**
	 * @return the largest {@link #getStandardError(Node, int)} over every state of every node; NaN with one
	 * chain or fewer than two chains
	 */
	public double getLargestStandardError() {
		double largest = trialsPerChain > 0 && chainCount >= 2 ? 0 : Double.NaN;
		for (Node node : pn.getNodes()) {
			for (int j = 0; j < node.getStatesSize(); j++) {
				largest = Math.max(largest, getStandardError(node, j));
			}
		}
		return largest;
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
