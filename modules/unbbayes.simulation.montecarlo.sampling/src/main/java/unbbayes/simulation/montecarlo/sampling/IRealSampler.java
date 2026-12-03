package unbbayes.simulation.montecarlo.sampling;

import java.util.List;

/**
 * Common interface for samplers that will sample
 * real numbers
 * @author Shou Matsumoto
 */
public interface IRealSampler {


	/**
	 * Returns the generated sample matrix. The row represents the ith trial and the column 
	 * represents the jth node/attribute from the sampled order. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node/attribute in the ith trial.
	 * @return The generated sample matrix.
	 */
	public float[][] getSampledNumbersMatrix();
	
	/**
	 * @return name of the columns read from input file
	 * when sampling was executed the last time.
	 */
	public List<String> getAttributeNames();
}
