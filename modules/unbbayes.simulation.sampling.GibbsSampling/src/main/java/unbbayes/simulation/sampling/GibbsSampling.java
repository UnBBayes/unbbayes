package unbbayes.simulation.sampling;

import java.util.ArrayList;
import java.util.HashMap;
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
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * 
 * Gibbs sampling: approximate inference by a Markov chain over the states of all nodes.
 * <p>
 * The first trial draws one sample with {@link LikelihoodWeightingSampling} as the starting point.
 * Each later trial copies the previous trial's states and resamples one non-evidence node (the
 * nodes take turns in sampling order) from its distribution given its Markov blanket: its parents,
 * its children and its children's parents. Evidence nodes keep their evidence state.
 * <p>
 * The marginals are not counts of sampled states: every trial adds each non-evidence node's
 * Markov-blanket distribution to {@link #marginalMap} (a Rao-Blackwellised estimate), and
 * {@link #fillMarginals()} normalizes the sums. There is no burn-in: every trial counts.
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
		Float[] marginal;
		for (Node node : pn.getNodes()) {
			marginal = new Float[node.getStatesSize()];
			for (int i = 0; i < marginal.length; i++) {
				marginal[i] = 0.0f;
			}
			marginalMap.put(node, marginal);
		}
		super.start(pn, nTrials, ellapsedTimeMillis);
		fillMarginals();
	}
	
	/**
	 * Uses the sample data in {@link #marginalMap} in order to update the
	 * marginal probabilities of all nodes.
	 */
	public void fillMarginals() {
		float[] marginal;
		for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
			TreeVariable node = (TreeVariable)samplingNodeOrderQueue.get(i);
			if (!node.hasEvidence()) {
				marginal = new float[node.getStatesSize()];
				double sum = 0.0;	// get the sum of values obtained in marginalMap for current node
				for (int j = 0; j < marginal.length; j++) {
					try {
						marginal[j] = marginalMap.get(node)[j];
						sum += marginal[j];
						// NOTE dividing by nTrials can also normalize, but it is not certain whether we really executed nTrials samples in an anytime inference
						// because we may have had aborted execution, so it is unsafe to divide by nTrials
					} catch (Exception e) {
						Debug.println(getClass(), "Unable to get sampled marginal of " + node, e);
					}
				}
				if (sum <= 0.0f) {
					// number of samples was not enough to fill this marginal. Fill with uniform by default
					for (int j = 0; j < marginal.length; j++) {
						marginal[j] = 1f/marginal.length;
					}
				} else {
					// just normalize 
					for (int j = 0; j < marginal.length; j++) {
						marginal[j] = (float) (marginal[j]/sum);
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
	 * non-evidence node's Markov-blanket distribution to {@link #marginalMap}.
	 */
	protected void simulate(int nTrial) {
		double[] pmf;
		
		int nodeIndex = nTrial % samplingNodeOrderQueue.size();
		ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(nodeIndex);
		
		// Define sampledStates
		int[] sampledStates = new int[pn.getNodeCount()];
		// trials in the burn-in still move the chain, but do not count toward the marginals (#336)
		boolean counted = nTrial >= burnIn;
		// Use Likelihood Weighting for the first trial (guess)
		if (nTrial == 0) {
			LikelihoodWeightingSampling lw = new LikelihoodWeightingSampling();
			// share the generator, so a seeded Gibbs run is reproducible (#336)
			lw.setRandom(getRandom());
			lw.start(pn, 1);
			for (int i = 0; i < sampledStates.length; i++) {
				sampledStates[i] = lw.getSampledStatesMatrix()[0][i];
			}
		// Use previous sampledStates for every other trial
		} else {
			for (int i = 0; i < sampledStates.length; i++) {
				sampledStates[i] = sampledStatesMatrix[nTrial-1][i];
			}
			
			// Compute pmf and sample state of the nth node (one node sampled per trial - in order)
			if (!node.hasEvidence()) {
				pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), getChildrenIndexesInQueue(node), node);
				
				sampledStates[nodeIndex] = getState(pmf);
				
				for (int j = 0; counted && j < pmf.length; j++) {
					marginalMap.get(node)[j] += (float)pmf[j];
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
			if (counted && (nTrial == 0 || (i != nodeIndex && !node.hasEvidence()))) {							
				pmf = getProbabilityMassFunction(sampledStates, getParentsIndexesInQueue(node), getChildrenIndexesInQueue(node), node);
				
				for (int j = 0; j < pmf.length; j++) {
					marginalMap.get(node)[j] += (float)pmf[j];
				}
			}
			// For every node, stores the sampled state
			sampledStatesMatrix[nTrial][i] = (byte)sampledStates[i];
		}	
		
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
	protected List<Integer> getChildrenIndexesInQueue(ProbabilisticNode node) {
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
