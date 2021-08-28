package unbbayes.util.random;

import unbbayes.prs.Graph;

/**
 * General interface for classes that generates Bayes nets randomly
 * 
 * @author Shou Matsumoto
 */
public interface IRandomNetworkGenerator {

	/**
	 * Generates a random Bayes net with. Implementations may specify arguments
	 * in the constructor with respect to configuration parameters like the
	 * number of nodes, the treewidth, etc.
	 * 
	 * @return a new network.
	 */
	public Graph generateRandomNet();

	/**
	 * Forces the random seed to the specified value (for reproducebility).
	 * 
	 * @param seed
	 */
	public void setRandomSeed(long seed);

}
