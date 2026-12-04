package unbbayes.simulation.montecarlo.sampling;

import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.longtask.ILongTaskProgressObservable;

//TODO ROMMEL - BREAK INTO DIFFERENT INTERFACES - MC - MCCOMPACT - LW
/*
 * TODO : since unbbayes.evaluation package is using 
 * unbbayes.simulation.montecarlo.sampling package,
 * we could not refactor these classes as plugins yet (this
 * is because evaluation has no plugin support yet).
 */
public interface IMonteCarloSampling extends ILongTaskProgressObservable {

	/**
	 * The most states a sampled node may have. The sampled states are stored in bytes, read as
	 * unsigned values 0..255 by {@link #stateIndex(byte)}; a node with more states is rejected
	 * by {@link #start(ProbabilisticNetwork, int, long)} (#73).
	 */
	public static final int MAX_STATES = 256;

	/**
	 * Converts a state stored in a sampled matrix ({@link #getSampledStatesMatrix()},
	 * {@link #getSampledStatesCompactMatrix()}) to the index of the state in its node. The
	 * byte holds the index as an unsigned value, so states 128 to 255 are stored as negative
	 * bytes: always read them through this method (or <code>state &amp; 0xFF</code>), never
	 * by widening the byte to an int directly (#73).
	 * @param state a value of a sampled matrix.
	 * @return the index of the state, from 0 to {@link #MAX_STATES} - 1.
	 */
	public static int stateIndex(byte state) {
		return state & 0xFF;
	}
	
	/**
	 * Returns the generated sample matrix. The row represents the ith trial and the column 
	 * represents the jth node from the sampled order. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node in the ith trial, as an unsigned byte: read it with {@link #stateIndex(byte)}.
	 * @return The generated sample matrix.
	 */
	public byte[][] getSampledStatesMatrix();
	
	/**
	 * Returns the generated compact sample matrix. The row represents the ith sampled state set
	 * and the column represents the jth node from the sampled order. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node in the ith sampled state set, as an unsigned byte: read it with
	 * {@link #stateIndex(byte)}. To get the number of times the 
	 * ith set of states was sampled use <code>getStatesSetTimesSampled()</code>.
	 * @return The generated compact sample matrix.
	 * @deprecated use {@link #getSampledStatesMatrix()}
	 */
	public byte[][] getSampledStatesCompactMatrix();
	
	/**
	 * The number of times the ith set of states was sampled. 
	 * @return The number of times the ith set of states was sampled.
	 * @deprecated use {@link #getSampledStatesMatrix()}
	 */
	public int[] getStatesSetTimesSampled();
	
	/**
	 * Returns the generated sample map, with key = linear coord (representing the sates sampled) and 
	 * value = number of times this key was sampled.
	 * @return The generated sample map.
	 * @throws IllegalStateException if the network has more state configurations than
	 * Integer.MAX_VALUE, which an int key cannot index (#69).
	 * @deprecated use {@link #getSampledStatesMatrix()}
	 */
	public Map<Integer,Integer> getSampledStatesMap();
	
	/**
	 * Return the order the nodes are in the sampled matrix.
	 * @return The order the nodes are in the sampled matrix.
	 */
	public List<Node> getSamplingNodeOrderQueue();
	
	/**
	 * @deprecated use {@link #start(ProbabilisticNetwork, int, long)} instead.
	 */
	@Deprecated
	public void start(ProbabilisticNetwork pn , int nTrials);
	
	/**
	 * Generates the MC sample with the given size for the given probabilistic network.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param elapsedTimeMillis : milliseconds to stop sampling.
	 * @throws IllegalArgumentException if a node of the network has more than
	 * {@link #MAX_STATES} states, which a sampled byte cannot hold (#73).
	 */
	public void start(ProbabilisticNetwork pn , int nTrials, long elapsedTimeMillis);
	
	/**
	 * Get the linear coordinate from the multidimensional one.
	 * LinearCoord = SumOf(StateOf[i] * FactorOf[i]), for all 
	 * possible nodes (i).
	 * 
	 * @param multidimensionalCoord Multidimensional coordinate (represented by the state for
	 * each node).
	 * @return The corresponding linear coordinate.
	 * @deprecated
	 */
	public int getLinearCoord(int multidimensionalCoord[]);

	/**
	 * Get the multidimensional coordinate from the linear one.
	 * 
	 * @param linearCoord The linear coordinate.
	 * @return The corresponding multidimensional coordinate.
	 * @deprecated
	 */
	public byte[] getMultidimensionalCoord(int linearCoord);

}
