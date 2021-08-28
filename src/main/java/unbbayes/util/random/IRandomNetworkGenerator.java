package unbbayes.util.random;

import java.util.Random;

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
	 * Forces the random number generator
	 * to use the specified object (for reproducebility).
	 * 
	 * @param rand
	 */
	public void setRandom(Random rand);

}
