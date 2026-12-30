package unbbayes.simulation.likelihoodweighting;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.apache.commons.math3.stat.descriptive.SummaryStatistics;

import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.likelihoodweighting.sampling.SecondOrderLikelihoodWeightingSampling;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IAlgorithmChainEntry;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.StatusNotice;

/**
 * Implementation of {@link LikelihoodWeightingInference}
 * which uses {@link SecondOrderLikelihoodWeightingSampling}
 * by default as the underlying sampler/simulator.
 * The network property ({@link Network#getProperty(String)})
 * of {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}
 * will be filled with {@link SummaryStatistics}.
 * @author Shou Matsumoto
 */
public class SecondOrderLikelihoodWeighting extends SecondOrderLikelihoodWeightingSampling implements IInferenceAlgorithm, IAlgorithmChainEntry {

	/** The sum of the sample weights of the round that {@link #updateMarginal(TreeVariable)} is adding */
	private double roundWeight = 1;

	/** What each node showed before the last evidence that no sample agrees with (#4153) */
	private final Map<Node, float[]> numbersBefore = new IdentityHashMap<Node, float[]>();

	private Graph network;
	
	
	private List<IInferenceAlgorithmListener> inferenceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>(0);

	private ILikelihoodWeightingSampling sampler;
	
	private int nTrials;
	
	private long timeMillis = 60000;
	
	/** see {@link #getStatusNotice()} */
	private StatusNotice statusNotice;
	
	private String dataSplitter = "\t";
	

	/** Load resource file from util */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.util.resources.UtilResources.class.getName(),
  			Locale.getDefault(), LikelihoodWeightingInference.class.getClassLoader());
  	
  	/**
  	 * This is the default instance that will be added to {@link #addInferencceAlgorithmListener(IInferenceAlgorithmListener)}
  	 * on {@link #LikelihoodWeightingInference()}.
  	 * It will perform backup of samples in a file.
  	 * Remove it in order to disable file backup.
  	 */
  	public static final IInferenceAlgorithmListener DEFAULT_LIKELIHOOD_WEIGHTING_LISTENER = new IInferenceAlgorithmListener() {
		public void onBeforeRun(IInferenceAlgorithm algorithm) { Debug.println(getClass(), "Started run"); }
		public void onBeforeReset(IInferenceAlgorithm algorithm) { Debug.println(getClass(), "Started reset"); }
		public void onBeforePropagate(IInferenceAlgorithm algorithm) { Debug.println(getClass(), "Started propagate"); }
		public void onAfterReset(IInferenceAlgorithm algorithm) { Debug.println(getClass(), "Finished reset"); }
		public void onAfterPropagate(IInferenceAlgorithm algorithm) { Debug.println(getClass(), "Finished propagate"); }
		public void onAfterRun(IInferenceAlgorithm algorithm) { 
			try {
				((LikelihoodWeightingInference)algorithm).backupSamplesToFile(new File("samples.txt"));
			} catch (Throwable t) {
				Debug.println(getClass(), "Failed to backup samples in a file", t);
			}
			Debug.println(getClass(), "Finished run"); 
		}
	};
	
	
	private Map<ProbabilisticNode, List<DescriptiveStatistics>> mapStatisticsByState = new HashMap<ProbabilisticNode, List<DescriptiveStatistics>>();


	/** JunctionTreeAlgorithm#resetEvidences(SingleEntityNetwork) is called in {@link #reset()} to reset evidence of nodes */
	static private final JunctionTreeAlgorithm EVIDENCE_INITIALIZER = new JunctionTreeAlgorithm();
	
	
	/**
	 * Default constructor is not private,
	 * to make inheritance easy.
	 * However, public access should be with {@link #getInstance()}
	 */
	protected SecondOrderLikelihoodWeighting() {
//		try {
//			setLikelihoodWeightingSampler(this);
//			setSampleCPTFrequency(100);
//		} catch (Exception e) {
//			Debug.println(getClass(), "Exception initializing fields with defaults. Please use setters instead.", e);
//		}
	}
	
	/**
	 * Default constructor method
	 * @return new instance of {@link SecondOrderLikelihoodWeighting}
	 */
	public static IInferenceAlgorithm getAlgorithmInstance() {
		SecondOrderLikelihoodWeighting ret = new SecondOrderLikelihoodWeighting();
		ret.setNTrials(100);		// 100 iterations on sampler
		ret.setTimeMillis(30000);	// 30 seconds max
		ret.setSampleCPTFrequency(100);	// 100 samples of hyper parameter
		ret.setLikelihoodWeightingSampler(ret);	// use itself as the sampler
		return ret;
	}
	
	/**
	 * Default constructor method for this sampler
	 * @return : a new instance of {@link SecondOrderLikelihoodWeighting} as 
	 * {@link ILikelihoodWeightingSampling}
	 */
	public static ILikelihoodWeightingSampling getInstance() {
		return (ILikelihoodWeightingSampling) getAlgorithmInstance();
	}

	/**
	 * Performs the actual sampling.
	 * This is a method in common between {@link #run()}
	 * and {@link #propagate()}.
	 * <p>
	 * A round of sampled tables in which no sample agrees with the evidence is left out of the statistics (#4153).
	 * @throws IllegalStateException if that is so in every round: the evidence is impossible, or too unlikely for this number of
	 *         samples. The network has no numbers and no statistics then.
	 */
	public void runSampler() {
		statusNotice = null;
		long drawn = 0; // in all rounds together
		boolean isTimeOver = false;
		// reset/initialize statistics of marginal prob
		getMapStatisticsByState().clear();
		for (Node node : getNetwork().getNodes()) {
			List<DescriptiveStatistics> statisticsByState = new ArrayList<DescriptiveStatistics>(node.getStatesSize());
			for (int state = 0; state < node.getStatesSize(); state++) {
				statisticsByState.add(new WeightedStatistics());
			}
			getMapStatisticsByState().put((ProbabilisticNode) node, statisticsByState);
		}
		
		// Current version only supports ProbabilisticNetwork
		Graph graph = getNetwork();
		if ( !( graph instanceof ProbabilisticNetwork ) ) {
			throw new ClassCastException("Current algorithm only supports networks of type: " + ProbabilisticNetwork.class.getName());
		}
		ProbabilisticNetwork probNet = (ProbabilisticNetwork) graph;
		
		SampleWeights.restoreFindings(probNet, numbersBefore);
		boolean isAnswered = false;
		boolean isRefused = false;
		
		// get current time stamp so that we can stop on timeout.
		long startTime = System.currentTimeMillis();
		
		for (int iteration = 0; iteration < getNumTrialsHyperParam(); iteration++) {
			
			// run sampler normally
			long startOfRound = System.currentTimeMillis();
			getLikelihoodWeightingSampler().start(probNet, getNTrials(), getTimeMillis());
			isTimeOver |= SampleWeights.isTimeLimitReached(getLikelihoodWeightingSampler(), getTimeMillis(), startOfRound);
			drawn += getLikelihoodWeightingSampler().getSampledStatesMatrix().length;
			if (SampleWeights.isAnyAboveZero(getLikelihoodWeightingSampler().getFullStatesSetWeight())) {
				isAnswered = true;
				double weight = 0;
				for (float sampleWeight : getLikelihoodWeightingSampler().getFullStatesSetWeight()) {
					weight += sampleWeight;
				}
				roundWeight = weight;
				for (int i = 0; i < probNet.getNodeCount(); i++) {
					updateMarginal((TreeVariable) probNet.getNodeAt(i));
				}
			} else {
				isRefused = true;
			}
			
			// check timeout
			if ( (System.currentTimeMillis() - startTime) > getTimeMillis()) {
				Debug.println(getClass(), "Sampling of hyperparameter has timed out. Will use the results available so far.");
				isTimeOver = true;
				break;
			}
		}
		
		// restore backup of cpt
		for (Node node : getNetwork().getNodes()) {
			if (node instanceof ProbabilisticNode) {
				PotentialTable cpt = ((ProbabilisticNode) node).getProbabilityFunction();
				try {
					cpt.restoreData();
				} catch (Exception e) {
					Debug.println(getClass(), "Failed to restore backup of CPT: " + e.getMessage() + ". Ignoring backup...");
				}
			}
		}
		

		if (isRefused && !isAnswered) {
			clearAnswer(probNet);
			throw drawn == 0 && isTimeOver ? SampleWeights.noSampleInTime(getTimeMillis()) : SampleWeights.refusal();
		}

		// update the means and standard deviations of marginals of all nodes;
		for (Node node : probNet.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				
				// extract statistics of marginal prob
				List<DescriptiveStatistics> statisticsByState = getMapStatisticsByState().get(node);
				// allocate array of mean and standard deviation of the marginals
				double[] means = new double[statisticsByState.size()];	// for backward compatibility
				double[] stdev = new double[statisticsByState.size()];
				// fill mean and standard deviation of the marginals
				for (int state = 0; state < statisticsByState.size(); state++) {
					means[state] = statisticsByState.get(state).getMean();
					stdev[state] = statisticsByState.get(state).getStandardDeviation();
				}
				// update the values in the nodes
				node.setMean(means);	// we know this is equal to marginal, but we keep it for backward compatibility
				node.setStandardDeviation(stdev);
				// the node shows the answer of all tables together, not the one of the last table (#4325)
				if (isOpen((TreeVariable) node)) {
					float[] marginal = new float[means.length];
					for (int state = 0; state < means.length; state++) {
						marginal[state] = (float) means[state];
					}
					((TreeVariable) node).initMarginalList();
					((TreeVariable) node).setMarginalProbabilities(marginal);
				}
			}
		}
		
		// push the statistics to network property
		probNet.addProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME, getMapStatisticsByState());
		statusNotice = SampleWeights.stoppedEarly(isTimeOver, getTimeMillis(), drawn, (long) getNumTrialsHyperParam() * getNTrials());
	}

	/**
	 * @return that the last sampling ended early, at the time limit or by a listener, and with how many samples in all rounds
	 *         together (#4259); null if it didn't
	 */
	@Override
	public StatusNotice getStatusNotice() {
		return statusNotice;
	}

	/** Takes away the probabilities and the statistics, which belong to an earlier answer. The findings stay entered. */
	private void clearAnswer(ProbabilisticNetwork network) {
		SampleWeights.clearNumbers(network, numbersBefore);
		for (Node node : network.getNodes()) {
			node.setMean(null);
			node.setStandardDeviation(null);
		}
		getMapStatisticsByState().clear();
		network.removeProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
	}

	/** @return true if the evidence of the node, if any, leaves more than one state possible */
	private static boolean isOpen(TreeVariable node) {
		return !node.hasEvidence() || node.isNegativeFinding() || node.hasLikelihood();
	}

	/**
	 * Updates marginal of referenced node.
	 * This is called within {@link #runSampler()}.
	 * It will also updates network property of {@link #getNetwork()}
	 * with key {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}
	 * with a {@link Map} of {@link ProbabilisticNode} to {@link List} of {@link DescriptiveStatistics}
	 * @param node : node to update marginal
	 */
	protected void updateMarginal(TreeVariable node) {
		
		// calculate marginal from samples if not evidence; "not this state" and uncertain evidence leave states open (#4260)
		if (isOpen(node)) {
			
			// extract the marginal from samples
			ILikelihoodWeightingSampling lwSampling = getLikelihoodWeightingSampler();
			byte[][] sampledMatrix = lwSampling.getSampledStatesMatrix();
			float[] probEvdGivenPar = lwSampling.getFullStatesSetWeight();
			int nodeIndex = lwSampling.getSamplingNodeOrderQueue().indexOf(node);
			float[] marginal = SampleWeights.addUp(sampledMatrix, nodeIndex, probEvdGivenPar, node.getStatesSize());
			
			// set the marginal after normalization
			normalize(marginal);
			node.initMarginalList();
			node.setMarginalProbabilities(marginal);
		}
		
		// get statistics of marginal prob
		List<DescriptiveStatistics> statisticsByState = getMapStatisticsByState().get(node);
		if (statisticsByState == null) {
			statisticsByState = new ArrayList<DescriptiveStatistics>();
			getMapStatisticsByState().put((ProbabilisticNode) node, statisticsByState);
		}
		// add marginal prob of each state to respective statistics
		for (int state = 0; state < node.getStatesSize(); state++) {
			double value = ((ProbabilisticNode) node).getMarginalAt(state);
			DescriptiveStatistics statistics = statisticsByState.get(state);
			if (statistics instanceof WeightedStatistics) {
				((WeightedStatistics) statistics).add(value, roundWeight);
			} else {
				statistics.addValue(value);
			}
		}
		// lists are supposedly references, changes in this list will be supposedly visible to map 
		// (so we don't have to re-insert the list to the mapping)
	
	}
	
	


	/**
	 * Delegates to {@link #start(ProbabilisticNetwork, int, long)}
	 * @deprecated use {@link #start(ProbabilisticNetwork, int, long)} instead
	 */
	public void start(ProbabilisticNetwork pn , int nTrials){
		this.start(pn, nTrials, getElapsedTimeMillis());
	}
	
	/**
	 * Responsible for setting the initial variables for Likelihood Weighting.
	 * Besides sampling (like MC), it calculates P(E|Par(E)) for each trial.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param timeMillis : timeout in milliseconds
	 */
	@Override
	public void start(ProbabilisticNetwork pn , int nTrials, long timeMillis){
		// Prepare P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings).
		float[] fullStatesSetWeight = new float[nTrials];
		// Init all values as 1, because we are going to multiply these numbers for 
		Arrays.fill(fullStatesSetWeight, 1f);
		setFullStatesSetWeight(fullStatesSetWeight);
		super.start(pn, nTrials, timeMillis);
	}
	

	/**
	 * Not implemented in this version.
	 */
	@Override
	public float[] getCompactStatesSetWeight() {
		throw new UnsupportedOperationException("Not supported in this version.");
	}

	/**
	 * Not implemented in this version.
	 */
	@Override
	public Map<Integer, Float> getMapStatesSetWeight() {
		throw new UnsupportedOperationException("Not supported in this version.");
	}
	
	
	// Following methods were copied from AbstractInferenceAlgorithm 
	// (could not extend, because multiple inheritance is not supported in Java directly)


	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#setNetwork(unbbayes.prs.Graph)
	 */
	public void setNetwork(Graph g) throws IllegalArgumentException {
		network = g;
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getNetwork()
	 */
	public Graph getNetwork() {
		return network;
	}


	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#addInferencceAlgorithmListener(unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener)
	 */
	public void addInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		// TODO use some kind of proxy, so that events are intercepted and listeners are automatically called by subclasses
		getInferenceAlgorithmListeners().add(listener);
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#removeInferencceAlgorithmListener(unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener)
	 */
	public void removeInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		// TODO use some kind of proxy, so that events are intercepted and listeners are automatically called by subclasses
		getInferenceAlgorithmListeners().remove(listener);
	}


	/**
	 * @return the inferenceAlgorithmListeners
	 */
	public List<IInferenceAlgorithmListener> getInferenceAlgorithmListeners() {
		return inferenceAlgorithmListeners;
	}

	/**
	 * @param inferenceAlgorithmListeners the inferenceAlgorithmListeners to set
	 */
	public void setInferenceAlgorithmListeners(
			List<IInferenceAlgorithmListener> inferenceAlgorithmListeners) {
		this.inferenceAlgorithmListeners = inferenceAlgorithmListeners;
	}

	// End of methods copied from AbstractInferenceAlgorithm
	
	// Following methods were copied from LikelihoodWeightingInference
	// (could not extend, because multiple inheritance is not supported in Java directly)
	

	/**
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#run()
	 * @see #runSampler()
	 */
	public void run() {
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}

		// the network to update
		Graph net = getNetwork();

		// dispose default junction tree
		try {
			if (net instanceof SingleEntityNetwork) {
				((SingleEntityNetwork) net).setJunctionTree(null);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not dispose default junction tree. Junction tree will be ignored instead.",
					e);
		}

		// backup initial cpt
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				PotentialTable cpt = ((ProbabilisticNode) node).getProbabilityFunction();
				cpt.copyData();

				// also dispose associated clique/separator of junction tree
				try {
					((ProbabilisticNode) node).setAssociatedClique(null);
				} catch (Exception e) {
					Debug.println(getClass(), "Could not dispose clique/separator of " + node
							+ ". Clique/separator will be ignored instead.", e);
				}
			}
		}

		this.runSampler();

		// backup initial marginal
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).copyMarginal();
			}
		}

		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
	}
	
	

	/**
	 * Normalizes an array so that sum will be 1.
	 * @param floatList
	 * array to be normalized
	 * @throws IllegalStateException if the sum is 0: no sample agrees with the evidence (#4153)
	 */
	protected void normalize(float[] floatList) {
		SampleWeights.normalize(floatList);
	}
	

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#reset()
	 */
	public void reset() {
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}
		
		// reuse method from Junction tree algorithm
		EVIDENCE_INITIALIZER.resetEvidences((SingleEntityNetwork) getNetwork());
		
		this.run();
		
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterReset(this);
		}
	}

	/**
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#propagate()
	 * @see #runSampler()
	 */
	public void propagate() {
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}
		
		this.runSampler();
		
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
	}
	
	/**
	 * Creates a file containing samples generated by this class: about as many as were drawn, also after an early stop (#4259).
	 * @param file
	 * @throws IllegalStateException if there are no samples, or none agrees with the evidence (#4153). No file is written then.
	 * @throws FileNotFoundException 
	 */
	public void backupSamplesToFile(File file) throws IOException {
		
		Debug.println(getClass(), "Saving backup of samples to " + file.getName());
		
		ILikelihoodWeightingSampling sampler = this.getLikelihoodWeightingSampler();
		if (sampler == null) {
			throw new IllegalStateException("Likelihood weighting sampler not initialized yet.");
		}
		
		// extract samples
		byte[][] sampledMatrix = sampler.getSampledStatesMatrix();
		if (sampledMatrix == null || sampledMatrix.length <= 0) {
			throw new IllegalStateException("Samples were not generated yet.");
		}
		if (sampledMatrix[0].length != getNetwork().getNodeCount()) {
			throw new IllegalStateException("Number of nodes in network is " + getNetwork().getNodeCount()
					 + ", but number of columns in samples is " + sampledMatrix[0].length);
		}
		
		float[] normalizedWeights = null;
		{
			// extract weights
			float[] originalWeights = sampler.getFullStatesSetWeight();
			if (originalWeights == null || originalWeights.length <= 0) {
				throw new IllegalStateException("Weights were not generated yet.");
			}
			normalizedWeights = Arrays.copyOf(originalWeights, originalWeights.length);
		}
		
		// normalize weights, so that we can multiply with number of samples in order to get proper number of samples
		normalize(normalizedWeights);
		

		// prepare to generate file backup
		PrintStream out = new PrintStream(new FileOutputStream(file));
		
		
		// write header;
		for (int i = 0; i < getNetwork().getNodeCount(); i++) {
			out.print(getNetwork().getNodes().get(i).getName());
			if ( (i + 1) < getNetwork().getNodeCount() ) {
				out.print(getDataSplitter());
			}
		}
		out.println();
		
		// write rows;
		for (int row = 0; row < sampledMatrix.length; row++) {
			
			// calculate how many times current sample should repeat, 
			// based on the likelihood weight
			int numRepetition = Math.round(normalizedWeights[row] * sampledMatrix.length);
			
			// current sample should repeat this number of times
			for (int i = 0; i < numRepetition; i++) {
				
				// each column represent a node in network
				for (int column = 0; column < getNetwork().getNodeCount(); column++) {
					
					Node node = getNetwork().getNodes().get(column);
					
					// extract index of current node in sample matrix
					int columnInSampleMatrix = sampler.getSamplingNodeOrderQueue().indexOf(node);
					
					// get the value of the sample
					byte stateIndex = sampledMatrix[row][columnInSampleMatrix];
					
					// print the sample (use name of the state instead of index)
					out.print(node.getStateAt(stateIndex));
					
					if ( (column + 1) < getNetwork().getNodeCount() ) {
						out.print(getDataSplitter());
					}
					
				}
				
				// will print next sample/repetition
				out.println();
			
			}	// end loop on repetition
			
		}	// end loop on samples
		
		out.close();
	}
	
	/**
	 * 
	 */
	public boolean supports(Graph g) {
		if (!(g instanceof ProbabilisticNetwork)) {
			return false;
		}
		
		// only probabilistic nodes are supported
		for (Node node : g.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				if (node.getStatesSize() <= 0) {
					// no support for empty prob node
					return false;
				}
				PotentialTable cpt = ((ProbabilisticNode) node).getProbabilityFunction();
				if (cpt == null
						|| cpt.tableSize() <= 0) {
					// cannot support invalid cpts
					return false;
				}
			} else {
				return false;
			}
		}
		
		return true;
	
	}
	
	/**
	 * Returns the own instance
	 */
	public IInferenceAlgorithm getInferenceAlgorithm() {
		return this;
	}
	

	/**
	 * @return Sampler to be used in this algorithm to simulate the distribution.
	 * If null, this will instantiate and return {@link LikelihoodWeightingSampling}
	 */
	public ILikelihoodWeightingSampling getLikelihoodWeightingSampler() {
		if (sampler == null) {
			// lazy initialization
			sampler = new LikelihoodWeightingSampling();	
		}
		return sampler;
	}
	
	/**
	 * @param sampler :
	 * Sampler to be used in this algorithm to simulate the distribution
	 */
	public void setLikelihoodWeightingSampler(ILikelihoodWeightingSampling sampler) {
		this.sampler = sampler;
	}
	
	
	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getDescription()
	 */
	public String getDescription() {
		return resource.getString("likelihoodWeightingAlgorithmDescription");
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getName()
	 */
	public String getName() {
		return resource.getString("likelihoodWeightingAlgorithmName");
	}

	/**
	 * @return 
	 * number of simulations to perform
	 */
	public int getNTrials() {
		return nTrials;
	}

	/**
	 * @param trials 
	 * number of simulations to perform
	 */
	public void setNTrials(int trials) {
		nTrials = trials;
	}
	
	
	/**
	 * @return 
	 * string to be used to split data entry in backup data
	 * generated by {@link #backupSamplesToFile(File)}
	 */
	public String getDataSplitter() {
		return dataSplitter;
	}

	/**
	 * @param dataSplitter 
	 * string to be used to split data entry in backup data
	 * generated by {@link #backupSamplesToFile(File)}
	 */
	public void setDataSplitter(String dataSplitter) {
		this.dataSplitter = dataSplitter;
	}


	/**
	 * @return the timeMillis
	 */
	public long getTimeMillis() {
		return timeMillis;
	}

	/**
	 * @param timeMillis the timeMillis to set
	 */
	public void setTimeMillis(long timeMillis) {
		this.timeMillis = timeMillis;
	}


	
	// End of methods copied from LikelihoodWeightingInference
	
	

	/**
	 * @return the mapping which is inserted to 
	 * property of {@link #getNetwork()}
	 * with key {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}.
	 * This mapping connects a node to statistics of the marginals of each possible state.
	 * @see #runSampler()
	 */
	public Map<ProbabilisticNode, List<DescriptiveStatistics>> getMapStatisticsByState() {
		return mapStatisticsByState;
	}

	/**
	 * @param mapStatisticsByState :
	 * the mapping which is inserted to 
	 * property of {@link #getNetwork()}
	 * with key {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}.
	 * This mapping connects a node to statistics of the marginals of each possible state.
	 * @see #runSampler()
	 */
	public void setMapStatisticsByState(Map<ProbabilisticNode, List<DescriptiveStatistics>> mapStatisticsByState) {
		this.mapStatisticsByState = mapStatisticsByState;
	}

	/**
	 * @return the number of iterations to sample the CPT.
	 * Different from {@link #getNTrials()}, this is
	 * the number of iterations to sample the hyperparameters
	 * relevant for sampling the CPT.
	 * In other words how many samples of the 
	 * dirichlet distribution shall be created.
	 * The total number of likelihood weighting samples
	 * is therefore this number times {@link #getNTrials()}
	 * The number of datapoints in the {@link #getMapStatisticsByState()}
	 * will be likely to be this number (given that timeout is not reached).
	 * @see #getSampleCPTFrequency()
	 */
	public int getNumTrialsHyperParam() {
		return getSampleCPTFrequency();
	}

	/**
	 * @param numIterations :
	 * the number of iterations to sample the CPT.
	 * Different from {@link #getNTrials()}, this is
	 * the number of iterations to sample the hyperparameters
	 * relevant for sampling the CPT.
	 * In other words how many samples of the 
	 * dirichlet distribution shall be created.
	 * The total number of likelihood weighting samples
	 * is therefore this number times {@link #getNTrials()}
	 * The number of datapoints in the {@link #getMapStatisticsByState()}
	 * will be likely to be this number (given that timeout is not reached).
	 * @see #setSampleCPTFrequency(int)
	 */
	public void setNumTrialsHyperParam(int numIterations) {
		setSampleCPTFrequency(numIterations);
	}


}
