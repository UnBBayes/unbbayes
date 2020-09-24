package unbbayes.draw;

import unbbayes.prs.Edge;

/**
 * Classes implementing this interface is a Shape carring an edge.
 * @author Shou Matsumoto
 *
 */
public interface IEdgeHolderShape {
	
	/**
	 * Obtains the edge carried by this object
	 * @return
	 */
	public Edge getEdge();
	
}
