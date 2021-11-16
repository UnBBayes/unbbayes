package unbbayes.prs.bn.inference.extension;

import java.util.Collection;

import unbbayes.prs.INode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * This is a common interface for inference algorithms that can filter-out some
 * nodes (i.e., it can ignore some nodes during the inference).
 * 
 * @author Shou Matsumoto
 */
public interface INodeFilterAlgorithm extends IInferenceAlgorithm {

	/**
	 * @return a collection of the nodes that shall be ignored by this inference
	 *         algorithm.
	 */
	public Collection<INode> getNodesToIgnore();

	/**
	 * @param nodesToIgnore : a collection of the nodes that shall be ignored by
	 *                      this inference algorithm.
	 */
	public void setNodesToIgnore(Collection<INode> nodesToIgnore);

}
