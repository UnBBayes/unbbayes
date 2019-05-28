package unbbayes.datamining.discretize.sample;

import unbbayes.datamining.datamanipulation.Attribute;

/**
 * Listener that will interrupt a sampling
 * when a specific state is found.
 * @author Shou Matsumoto
 * @see UniformDistributionSampler#transformAttribute(unbbayes.datamining.datamanipulation.Attribute, int)
 * @see UniformDistributionSampler#generateSample(String)
 */
public interface ISamplerStateListener {
	
	/**
	 * Checks whether this state is supported
	 * by this sampler.
	 * @param stateLabel : state to sample
	 * @param attribute : attribute to consider
	 * @param dataIndex : index (row) of current data
	 * @return if true, then {@link #generateSample(String)}
	 * can properly handle stateLabel. False otherwise.
	 */
	boolean supportsState(Attribute attribute, String stateLabel, int dataIndex);
	
	/**
	 * Template method to sample a value from a bin
	 * identified in {@link #supportsState(String)}
	 * @param stateLabel
	 * @return a numeric sample from state
	 */
	public float generateSample(String stateLabel);
	
}
