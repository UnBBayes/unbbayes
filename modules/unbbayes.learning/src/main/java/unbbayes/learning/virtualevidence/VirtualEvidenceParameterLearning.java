package unbbayes.learning.virtualevidence;

import java.io.InputStream;

import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;

/**
 * This is a common interface for parameter learning based on virtual evidence
 * (likelihood evidence) that generates virtual nodes and then absorbs such
 * nodes in the Bayes net.
 * 
 * @author Shou Matsumoto
 */
public interface VirtualEvidenceParameterLearning {

	/**
	 * @param graph : the network to perform parameter learning.
	 */
	public void setNet(Graph graph);

	/**
	 * @return the network to perform parameter learning, or the network after
	 *         parameter learning if {@link #run()} was executed.
	 */
	public Graph getNet();

	/**
	 * @param input : tells an implementation of this interface to read training
	 *              data from this input
	 */
	public void setTrainingData(InputStream input);

	/**
	 * Actually performs the parameter learning in the network at
	 * {@link #setNet(Graph)}, by consuming the data at
	 * {@link #setTrainingData(InputStream)}. The result can be accessed from
	 * {@link #getNet()}
	 */
	public void run();

	/**
	 * @return I/O class responsible for loading networks.
	 */
	public BaseIO getNetworkIO();

}
