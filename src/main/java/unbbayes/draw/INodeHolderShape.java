package unbbayes.draw;

import unbbayes.prs.Node;

/**
 * Classes implementing this interface is a Shape carring a node.
 * @author Shou Matsumoto
 *
 */
public interface INodeHolderShape {

	/**
	 * Obtains the node carried by this object
	 * @return
	 */
	public Node getNode();
	
}
