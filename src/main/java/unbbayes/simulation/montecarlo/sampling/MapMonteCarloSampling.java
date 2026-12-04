package unbbayes.simulation.montecarlo.sampling;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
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
 * <p>
 * Each distinct sampled configuration (the states of all nodes in one trial) is kept once,
 * with the number of times it was sampled. Configurations are told apart by their states, not
 * by an int index of the configuration, which overflowed when the network had more than
 * Integer.MAX_VALUE configurations, so that different configurations collided (#69). Read
 * them with {@link #getSampledStatesCompactMatrix()} and {@link #getStatesSetTimesSampled()}.
 * 
 * @author Danilo Custodio
 * @author Rommel Carvalho
 *
 */
public class MapMonteCarloSampling extends AMonteCarloSampling {
	
	// TODO - ROMMEL - Actually use observable methods stuff to update the progress!!!

	/**
	 * The states of all nodes in one trial, in the order of the sampling queue, compared by
	 * value so that it can be a key of a map.
	 */
	private static final class Configuration {
		private final byte[] states;
		private final int hash;

		Configuration(byte[] states) {
			this.states = states;
			this.hash = Arrays.hashCode(states);
		}

		@Override
		public int hashCode() {
			return hash;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Configuration
					&& Arrays.equals(states, ((Configuration) other).states);
		}
	}

	/**
	 * Every distinct sampled configuration with the number of times it was sampled (a one
	 * element array, so it can be incremented in place), in the order first sampled.
	 */
	private Map<Configuration, int[]> sampledConfigurations = new LinkedHashMap<Configuration, int[]>();
    
	/**
	 * Returns the generated sample matrix. The row represents the ith trial and the column 
	 * represents the jth node from the samplingNodeOrderQueue. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node in the ith trial.
	 * @return The generated sample matrix.
	 */
	public byte[][] getSampledStatesMatrix() {
		int trials = 0;
		for (int[] count : sampledConfigurations.values()) {
			trials += count[0];
		}
		byte [][] sampledStatesMatrix = new byte[trials][];
		int index = 0;
		for (Map.Entry<Configuration, int[]> entry : sampledConfigurations.entrySet()) {
			for (int i = 0; i < entry.getValue()[0]; i++) {
				sampledStatesMatrix[index++] = entry.getKey().states.clone();
			}
		}
		return sampledStatesMatrix;
	}
	
	/**
	 * Returns the generated compact sample matrix. The row represents the ith sampled state set
	 * and the column represents the jth node from the samplingNodeOrderQueue. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node in the ith sampled state set. To get the number of times the 
	 * ith set of states was sampled use <code>getStatesSetTimesSampled()</code>.
	 * This works whatever the number of possible configurations (#69).
	 * @return The generated compact sample matrix.
	 */
	public byte[][] getSampledStatesCompactMatrix() {
		if (sampledStatesMatrix == null) {
			sampledStatesMatrix = new byte[sampledConfigurations.size()][];
			timesSampled = new int[sampledConfigurations.size()];
			int index = 0;
			for (Map.Entry<Configuration, int[]> entry : sampledConfigurations.entrySet()) {
				sampledStatesMatrix[index] = entry.getKey().states.clone();
				timesSampled[index++] = entry.getValue()[0];
			}
		}
		return sampledStatesMatrix;
	}
	
	/**
	 * The number of times the ith set of states was sampled. 
	 * @return The number of times the ith set of states was sampled.
	 */
	public int[] getStatesSetTimesSampled() {
		if (sampledStatesMatrix == null) {
			getSampledStatesCompactMatrix();
		}
		return timesSampled;
	}
	
	/**
	 * Returns the generated sample map, with key = linear coord (representing the sates sampled) and 
	 * value = number of times this key was sampled.
	 * @return The generated sample map.
	 * @throws IllegalStateException if the network has more configurations than
	 * Integer.MAX_VALUE, so they cannot be keyed by an int linear coordinate (#69). Use
	 * {@link #getSampledStatesCompactMatrix()} and {@link #getStatesSetTimesSampled()} instead.
	 */
	public Map<Integer,Integer> getSampledStatesMap() {
		if (sampledStatesMap == null) {
			Map<Integer, Integer> map = new HashMap<Integer, Integer>();
			int[] coord = new int[samplingNodeOrderQueue.size()];
			for (Map.Entry<Configuration, int[]> entry : sampledConfigurations.entrySet()) {
				byte[] states = entry.getKey().states;
				for (int i = 0; i < coord.length; i++) {
					coord[i] = IMonteCarloSampling.stateIndex(states[i]);
				}
				map.put(getLinearCoord(coord), entry.getValue()[0]);
			}
			sampledStatesMap = map;
		}
		return sampledStatesMap;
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
	 * @param elapsedTimeMillis: time to finish execution
	 */
	public void start(ProbabilisticNetwork pn , int nTrials, long elapsedTimeMillis){
		checkStatesFitInByte(pn);
		this.pn = pn;
		this.nTrials = nTrials;
		sampledConfigurations = new LinkedHashMap<Configuration, int[]>();
		sampledStatesMap = null;
		sampledStatesMatrix = null;
		timesSampled = null;
		samplingNodeOrderQueue = new ArrayList<Node>();		
		createSamplingOrderQueue();
		int[] sampledStates = null;
		long timeBeforeExecution = System.currentTimeMillis();
		for(int i = 0; i < nTrials; i++){						
			sampledStates = simulate();
			byte[] states = new byte[sampledStates.length];
			for (int j = 0; j < states.length; j++) {
				// unsigned byte, see IMonteCarloSampling.stateIndex (#73)
				states[j] = (byte) sampledStates[j];
			}
			Configuration key = new Configuration(states);
			int[] count = sampledConfigurations.get(key);
			if (count != null) {
				count[0]++;
			} else {
				sampledConfigurations.put(key, new int[] { 1 });
			}
			if ((System.currentTimeMillis() - timeBeforeExecution) > elapsedTimeMillis) {
				Debug.println(getClass(), "Finished sampling, because exceeded " + elapsedTimeMillis + " ms.");
				break;
			}
		}
	}
	
	/**
	 * Responsible for simulating MC for sampling.
	 * @param sampledStatesMatrix The matrix containing the sampled states for every trial. 
	 * @param nTrial The trial number to simulate.
	 */
	protected int[] simulate(){
		List<Integer> parentsIndexes = new ArrayList<Integer>();
		double[] pmf;
		int[] sampledStates = new int[samplingNodeOrderQueue.size()];
		for(int i = 0 ; i < samplingNodeOrderQueue.size(); i++){			
			ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(i);									
			parentsIndexes = getParentsIndexesInQueue(node);
			pmf = getProbabilityMassFunction(sampledStates, parentsIndexes, node);													
			sampledStates[i] = getState(pmf);
		}	
		return sampledStates;
	}
	
}
