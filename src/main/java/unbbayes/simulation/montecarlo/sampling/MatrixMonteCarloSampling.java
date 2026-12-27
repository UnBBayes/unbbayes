package unbbayes.simulation.montecarlo.sampling;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;
/*
 * TODO : since unbbayes.evaluation package is using 
 * unbbayes.simulation.montecarlo.sampling package,
 * we could not refactor these classes as plugins yet (this
 * is because evaluation has no plugin support yet).
 */
/**
 * 
 * Class that implements the Monte Carlo simulation.
 * It uses forward sampling to calculate a RV's probability mass function. Based on its pmf, it then 
 * calculates the cumulative density function. Finally, a random number between 0 and 1 is generated 
 * and the sampled state is defined by the state the random number relates based on its cdf. 
 * 
 * @author Danilo Custodio
 * @author Rommel Carvalho
 *
 */
public class MatrixMonteCarloSampling extends AMonteCarloSampling {
	
	private List<SampleGenerationListener> sampleGenerationListener = null;
	
	public byte[][] getSampledStatesCompactMatrix() {
		return null;
	}
	
	/**
	 * Not implemented. 
	 * @return null.
	 */
	public int[] getStatesSetTimesSampled() {
		return null;
	}
	
	/**
	 * Not implemented. 
	 * @return null.
	 */
	public Map<Integer,Integer> getSampledStatesMap() {
		return null;
	}
	
	
	/**
	 * Returns the generated sample matrix. It has a row for each sample that was drawn, which are fewer than asked for
	 * if the time limit or a {@link SampleGenerationListener} ended the sampling early (#4259).
	 * @return The generated sample matrix.
	 */
	public byte[][] getSampledStatesMatrix() {
		return sampledStatesMatrix;
	}
	
	/**
	 * Just delegates to {@link #start(ProbabilisticNetwork, int, long)} by setting {@link Long#MAX_VALUE} as the time to wait.
	 * @deprecated use {@link #start(ProbabilisticNetwork, int, long)} instead.
	 */
	public void start(ProbabilisticNetwork pn , int nTrials){
		this.start(pn, nTrials, Long.MAX_VALUE);
	}
	
	/**
	 * Generates the MC sample with the given size for the given probabilistic network.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param elapsedTimeMillis : the sampling process will stop after executing this amount of time
	 * in milliseconds. {@link #getSampledStatesMatrix()} then has only the samples that were drawn.
	 */
	public void start(ProbabilisticNetwork pn , int nTrials, long elapsedTimeMillis){
		checkStatesFitInByte(pn);
		this.pn = pn;
		this.nTrials = nTrials;
		// set max value allowed for the progress
		this.maxProgress = nTrials; 
		samplingNodeOrderQueue = new ArrayList<Node>();		
		createSamplingOrderQueue();
		sampledStatesMatrix = new byte[nTrials][pn.getNodeCount()];		
		long startingTimeMillis = System.currentTimeMillis();	// the time when the sampling has started
		timeLimitReached = false;
		int drawn = 0;
		boolean stopped = false;
		while (drawn < nTrials && !stopped) {
			// update the current value of the progress
			updateProgress(drawn);
			simulate(drawn);
			drawn++;
			// check if we shall stop execution due to elapsed time
			if ((System.currentTimeMillis() - startingTimeMillis) > elapsedTimeMillis) {
				Debug.println(getClass(), "Stopping simulation because it exeeded time limit of " + elapsedTimeMillis + " ms.");
				timeLimitReached = drawn < nTrials;
				break;
			}
			if (sampleGenerationListener != null) {
				for (SampleGenerationListener listener : sampleGenerationListener) {
					// every listener hears of this sample, also when an earlier one stops the sampling
					stopped |= !listener.onSampleGenerated(this, drawn - 1);
				}
			}
		}
		if (drawn < nTrials) {
			keepDrawnSamples(drawn);
		}
	}

	private boolean timeLimitReached = false;

	/** @return true if the time limit ended the last sampling before all samples were drawn (#4259) */
	public boolean isTimeLimitReached() {
		return timeLimitReached;
	}

	/**
	 * Called when the sampling ended early. Cuts the table to the samples that were drawn: the other rows are all 0, which
	 * reads as a sample with every node in its first state (#4259). A subclass that keeps more numbers for each sample cuts
	 * them too.
	 * @param drawn how many samples were drawn
	 */
	protected void keepDrawnSamples(int drawn) {
		sampledStatesMatrix = Arrays.copyOf(sampledStatesMatrix, drawn);
	}
	
	/**
	 * Responsible for simulating MC for sampling.
	 * @param nTrial The trial number to simulate.
	 */
	protected void simulate(int nTrial){
		// Parents and table strides are computed once per run, and the buffers are reused, so a
		// sample costs no lookups and no allocation (#839). The random draws are the same, in the
		// same order, as with the per-sample lookups this replaced.
		int size = samplingNodeOrderQueue.size();
		int[] sampledStates = getSampledStatesBuffer(size);
		byte[] row = sampledStatesMatrix[nTrial];
		for(int i = 0 ; i < size; i++){
			sampledStates[i] = getState(getProbabilityMassFunction(i, sampledStates));
			// unsigned byte, see IMonteCarloSampling.stateIndex (#73)
			row[i] = (byte)sampledStates[i];
		}
	}

	/** States of the sample being drawn, indexed by position in the queue; reused by every sample. */
	private int[] sampledStatesBuffer = null;

	/**
	 * Returns a buffer for the states of one sample, reused across samples (#839). Every entry
	 * is written, in queue order, before it is read, so it needs no clearing.
	 * @param size number of nodes in the queue.
	 * @return an array of that length, owned by this sampler.
	 */
	protected int[] getSampledStatesBuffer(int size) {
		if (sampledStatesBuffer == null || sampledStatesBuffer.length != size) {
			sampledStatesBuffer = new int[size];
		}
		return sampledStatesBuffer;
	}
	

	/**
	 * Returns a copy of the list of {@link SampleGenerationListener},
	 * which is a listener called in {@link #start(ProbabilisticNetwork, int, long)}
	 * when a sample is generated.
	 * @return the sampleGenerationListener
	 */
	public List<SampleGenerationListener> getSampleGenerationListener() {
		if (sampleGenerationListener == null) {
			return Collections.emptyList();
		}
		return new ArrayList<SampleGenerationListener>(sampleGenerationListener);
	}
	
	/**
	 * Includes a new {@link SampleGenerationListener} to {@link #getSampleGenerationListener()}
	 * @param listener
	 */
	public void addSampleGenerationListener(SampleGenerationListener listener) {
		if (sampleGenerationListener == null) {
			sampleGenerationListener = new ArrayList<SampleGenerationListener>();
		}
		sampleGenerationListener.add(listener);
	}
	
	/**
	 * Removes a listener from {@link #getSampleGenerationListener()}
	 * @param listener : listener to remove
	 * @return : true if the content of the list was changed.
	 * @see #getSampleGenerationListener()
	 */
	public boolean removeSampleGenerationListener(SampleGenerationListener listener) {
		if (sampleGenerationListener != null) {
			return sampleGenerationListener.remove(listener);
		}
		return false;
	}

	/**
	 * @param sampleGenerationListener the sampleGenerationListener to set
	 */
	protected void setSampleGenerationListener(List<SampleGenerationListener> sampleGenerationListener) {
		this.sampleGenerationListener = sampleGenerationListener;
	}
	
}
