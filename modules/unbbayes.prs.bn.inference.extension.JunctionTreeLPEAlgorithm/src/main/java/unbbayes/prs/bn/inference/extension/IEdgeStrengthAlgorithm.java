package unbbayes.prs.bn.inference.extension;

import java.util.Map;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * This is a common interface for algorithms that calculate edge strength.
 * 
 * @author cardialfly
 */
public interface IEdgeStrengthAlgorithm extends IInferenceAlgorithm {

	/**
	 * Obtain the arc strength from {@link #getNetwork()}.
	 * 
	 * @param edge : arc to get to strength
	 * 
	 * @return a number representing the edge strength (obtained from the value of
	 *         the map). Null if not found.
	 * 
	 * @see #setStrength(Edge, float)
	 */
	public Float getStrength(Edge edge);

	/**
	 * Sets the arc strength at {@link #getNetwork()}.
	 * 
	 * @param edge     : arc to set the strength
	 * @param strength : metric for the strength of influence.
	 * 
	 * @see #getStrength(Edge)
	 * @see #clearStrength()
	 */
	public void setStrength(Edge edge, Float strength);

	/**
	 * This is equivalent to {@link #getStrength(Graph, Edge)} with all arcs in the
	 * {@link #getNetwork()}
	 */
	public Map<Edge, Float> getAllStrength();

}
