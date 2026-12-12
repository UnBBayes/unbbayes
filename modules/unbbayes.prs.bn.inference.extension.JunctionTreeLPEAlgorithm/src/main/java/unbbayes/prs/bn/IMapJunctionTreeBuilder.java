package unbbayes.prs.bn;

import unbbayes.prs.bn.inference.extension.INodeFilterImplementation;

/**
 * 
 * Common interface for builders of junction trees that will be used for the
 * abductive reasoning with maximum a posteriori (MAP) algorithm.
 * 
 * @author Shou Matsumoto
 * 
 * @see MAPJunctionTreeBuilder
 * @see unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm
 * @see unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm
 * 
 */
public interface IMapJunctionTreeBuilder extends IJunctionTreeBuilder, INodeFilterImplementation {

	/**
	 * @return an instance of the default implementation of this interface.
	 * @see unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm
	 */
	public static IMapJunctionTreeBuilder getInstance() {
		return new MAPJunctionTreeBuilder();
	}

}