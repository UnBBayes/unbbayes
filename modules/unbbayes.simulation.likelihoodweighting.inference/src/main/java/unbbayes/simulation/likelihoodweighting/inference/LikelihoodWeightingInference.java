package unbbayes.simulation.likelihoodweighting.inference;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.ILikelihoodWeightingSampling;
import unbbayes.simulation.likelihoodweighting.SampleWeights;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IAlgorithmChainEntry;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.StatusNotice;

/**
 * Inference algorithm that performs sampling/simulation
 * with samplers that are instances of {@link ILikelihoodWeightingSampling}
 * @author Shou Matsumoto
 * @see LikelihoodWeightingSampling
 * @see unbbayes.simulation.likelihoodweighting.sampling.SecondOrderLikelihoodWeightingSampling
 */
public class LikelihoodWeightingInference extends AbstractInferenceAlgorithm implements IAlgorithmChainEntry {

	/** What each node showed before the last evidence that no sample agrees with (#4153) */
	private final Map<Node, float[]> numbersBefore = new IdentityHashMap<Node, float[]>();
	
	private ILikelihoodWeightingSampling sampler;
	
	/** @deprecated use {@link #getLikelihoodWeightingSampler()} and {@link #setLikelihoodWeightingSampler(ILikelihoodWeightingSampling)} instead. */
	protected LikelihoodWeightingSampling lwSampling;
	
	/** @deprecated use {@link #getNTrials()} and {@link #setNTrials(int)} instead. */
	protected int nTrials;
	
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
	
	/**
	 * Default constructor created for plugin support
	 */
	public LikelihoodWeightingInference(){
		super();
//		this.lwSampling= new LikelihoodWeightingSampling();
		this.setNTrials(100000);
		// uncomment following line in order to start generating file backup of samples
//		this.addInferencceAlgorithmListener(DEFAULT_LIKELIHOOD_WEIGHTING_LISTENER);
	}

	public LikelihoodWeightingInference(ProbabilisticNetwork pn , int nTrials){		
		this();
		this.setNetwork(pn);
		this.nTrials = nTrials;	
	}
	
	/**
	 * @return
	 * Sampler used in this algorithm to simulate the distribution
	 * @deprecated use {@link #getLikelihoodWeightingSampler()} instead
	 */
	public LikelihoodWeightingSampling getLikelihoodWeightingSampling() {
		return (LikelihoodWeightingSampling) sampler;
	}
	
	/**
	 * @return Sampler to be used in this algorithm to simulate the distribution.
	 * If null, this will instantiate and return {@link LikelihoodWeightingSampling}
	 */
	public ILikelihoodWeightingSampling getLikelihoodWeightingSampler() {
		if (sampler == null) {
			// lazy initialization
			lwSampling = new LikelihoodWeightingSampling();	// updating lwSampling, for backward compatibility
			sampler = lwSampling;
		}
		return sampler;
	}
	
	/**
	 * @param sampler :
	 * Sampler to be used in this algorithm to simulate the distribution
	 */
	public void setLikelihoodWeightingSampler(ILikelihoodWeightingSampling sampler) {
		this.sampler = sampler;
		try {
			lwSampling = (LikelihoodWeightingSampling) sampler;
		} catch (Exception e) {
			Debug.println(getClass(), "Could not cast sampler to " + LikelihoodWeightingSampling.class
					+ ". Direct calls to it will be ignored: " + e.getMessage());
		}
	}
	
	/**
	 * @return
	 * {@link #getNetwork()} casted to {@link ProbabilisticNetwork}
	 * @deprecated use {@link #getNetwork()} instead
	 */
	protected ProbabilisticNetwork getProbabilisticNetwork() {
		return (ProbabilisticNetwork) getNetwork();
	}
	
	/**
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#run()
	 * @see #runSampler()
	 */
	public void run() {
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}
		this.runSampler();
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
	}
	
	/**
	 * Runs the actual sampling. If it ends early, the numbers come from the samples that were drawn (#4259), see
	 * {@link #getStatusNotice()}.
	 * @throws IllegalStateException if no sample agrees with the evidence: it is impossible, or too unlikely for this number of
	 *         samples. No node has numbers then (#4153). The same if the time was over before there was a sample.
	 * @see #run()
	 * @see #propagate()
	 */
	public void runSampler() {
		statusNotice = null;
		SampleWeights.restoreFindings(getProbabilisticNetwork(), numbersBefore);
		long startTime = System.currentTimeMillis();
		getLikelihoodWeightingSampler().start(getProbabilisticNetwork(), getNTrials(), getTimeMillis());
		boolean isTimeOver = SampleWeights.isTimeLimitReached(getLikelihoodWeightingSampler(), getTimeMillis(), startTime);
		int drawn = getLikelihoodWeightingSampler().getSampledStatesMatrix().length;
		if (drawn == 0 && isTimeOver) {
			SampleWeights.clearNumbers(getProbabilisticNetwork(), numbersBefore);
			throw SampleWeights.noSampleInTime(getTimeMillis());
		}
		if (!SampleWeights.isAnyAboveZero(getLikelihoodWeightingSampler().getFullStatesSetWeight())) {
			SampleWeights.clearNumbers(getProbabilisticNetwork(), numbersBefore);
			throw SampleWeights.refusal();
		}
		for (int i = 0; i < getProbabilisticNetwork().getNodeCount(); i++) {
			TreeVariable node = (TreeVariable)getProbabilisticNetwork().getNodeAt(i);
			if (!node.hasEvidence() || node.isNegativeFinding() || node.hasLikelihood()) {
				updateMarginal(node); // "not this state" and uncertain evidence leave states open (#4260)
			}
		}
		statusNotice = SampleWeights.stoppedEarly(isTimeOver, getTimeMillis(), drawn, getNTrials());
	}
	
	/** @return that the last sampling ended early, at the time limit or by a listener, and with how many samples (#4259); null if it didn't */
	@Override
	public StatusNotice getStatusNotice() {
		return statusNotice;
	}
	
	/**
	 * Updates marginal of referenced node
	 * @param node
	 */
	protected void updateMarginal(Node node) {
		float[] marginal = new float[node.getStatesSize()];
		
		ILikelihoodWeightingSampling lwSampling = getLikelihoodWeightingSampler();
		byte[][] sampledMatrix = lwSampling.getSampledStatesMatrix();
		float[] probEvdGivenPar = lwSampling.getFullStatesSetWeight();
		int nodeIndex = lwSampling.getSamplingNodeOrderQueue().indexOf(node);
		int state;
		for (int i = 0; i < sampledMatrix.length; i++) {
			// Get the corresponding state for this trial.
			state = sampledMatrix[i][nodeIndex];
			// Add this trial associated probability for its corresponding state. 
			marginal[state] += probEvdGivenPar[i];
		}
		
		normalize(marginal);
		
		((TreeVariable)node).initMarginalList();
		
		// TODO check if inclusion of likelihood evidence is really necessary...
//		((TreeVariable)node).addLikeliHood(marginal);
		
		((TreeVariable)node).setMarginalProbabilities(marginal);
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

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#reset()
	 */
	public void reset() {
		// TODO use interceptors or proxies in order to automatically invoke listeners.
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}
		getProbabilisticNetwork().resetEvidences();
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
		
		LikelihoodWeightingSampling sampler = this.getLikelihoodWeightingSampling();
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

	private static ProbabilisticNetwork loadNetwork(String netFileName) {
		File netFile = new File(netFileName);
		String fileExt = netFileName.substring(netFileName.length() - 3);
		ProbabilisticNetwork pn = null;

		try {
			BaseIO io = null;
			if (fileExt.equalsIgnoreCase("xml")) {
				io = new XMLBIFIO();
			} else if (fileExt.equalsIgnoreCase("net")) {
				io = new NetIO();
			} else {
				throw new Exception(
						"The network must be in XMLBIF 0.4 or NET format!");
			}
			pn = (ProbabilisticNetwork)io.load(netFile);
		} catch (Exception e) {
			e.printStackTrace();
			System.exit(1);
		}
		
		return pn;
	}
	
	public static void main(String[] args) throws Exception {

		NumberFormat nf = NumberFormat.getInstance(Locale.US);
		nf.setMaximumFractionDigits(2);
		
		String netFileName = "../UnBBayes/examples/asia.net";
		
		int sampleSize = 100000;
		
		ProbabilisticNetwork pn = loadNetwork(netFileName);
		
		LikelihoodWeightingInference lw = new LikelihoodWeightingInference(pn, sampleSize);
		
		lw.run();
		
		for (Node node : pn.getNodes()) {
			System.out.println(node.getDescription());
			for (int i = 0; i < node.getStatesSize(); i++) {
				System.out.println("	" + node.getStateAt(i) + ": " + nf.format(((TreeVariable)node).getMarginalAt(i) * 100) );
			}
			System.out.println();
		}
		
		((TreeVariable)pn.getNodeAt(0)).addFinding(0);
		
		lw.run();
		
		for (Node node : pn.getNodes()) {
			System.out.println(node.getDescription());
			for (int i = 0; i < node.getStatesSize(); i++) {
				System.out.println("	" + node.getStateAt(i) + ": " + nf.format(((TreeVariable)node).getMarginalAt(i) * 100) );
			}
			System.out.println();
		}
	}
	
	/**
	 * Checks whether the graph is a {@link ProbabilisticNetwork}
	 * and all nodes are valid {@link ProbabilisticNode}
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

	
	

}
