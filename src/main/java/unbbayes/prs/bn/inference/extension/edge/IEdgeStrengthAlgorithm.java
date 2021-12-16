package unbbayes.prs.bn.inference.extension.edge;

import java.util.Map;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * This is a common interface for algorithms that calculate edge strength.
 * 
 * @author cardialfly
 */
public interface IEdgeStrengthAlgorithm extends IInferenceAlgorithm {

	/**
	 * {@link Graph#getProperty(String)} with this key will return a {@link Map}
	 * from {@link Edge} to {@link Float} indicating the strength of the influence
	 * of the arc.
	 * 
	 * @see #setStrength(Edge, Float)
	 */
	public static final String EDGE_TO_STRENGTH_MAP_PROPERTY_NAME = IEdgeStrengthAlgorithm.class.getName()
			+ "#EDGE_TO_STRENGTH_MAP_PROPERTY_NAME";
	

	/**
	 * Default threshold to be considered a negligible influence.
	 */
	public static final float DEFAULT_STRENGTH_THRESHOLD = 0.00001f;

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
	 * Obtain a normalized arc strength from {@link #getNetwork()}.
	 * 
	 * @param edge
	 *            : arc to get to strength
	 * 
	 * @return the {@link #getStrength(Edge)}, but normalized to a value between
	 *         0 and 1 accordingly to the strength of all arcs.
	 * 
	 * @see #getAllStrength()
	 */
	public Float getStrengthNormalized(Edge edge);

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
	 * Clears all the configurations previously set by
	 * {@link #setStrength(Edge, Float)}.
	 */
	public void clearStrength();

	/**
	 * This is equivalent to {@link #getStrength(Graph, Edge)} with all arcs in the
	 * {@link #getNetwork()}
	 */
	public Map<Edge, Float> getAllStrength();

	/**
	 * @return a map from a node in the BN to the index of the state that influences
	 *         the arc strength. Some metrics (like Bayes factors) are sensitive to
	 *         what state we choose, because they can be positive to a state and
	 *         negative to its complement. Other metrics like mutual information
	 *         aree indiferent to the chosen state.
	 */
	public Map<INode, Integer> getMainStates();

	/**
	 * @param mainStates : a map from a node in the BN to the index of the state
	 *                   that influences the arc strength. Some metrics (like Bayes
	 *                   factors) are sensitive to what state we choose, because
	 *                   they can be positive to a state and negative to its
	 *                   complement. Other metrics like mutual information aree
	 *                   indiferent to the chosen state.
	 */
	public void setMainStates(Map<INode, Integer> mainStates);

	/**
	 * Creates a clone of the network, sets the network of the algorithm and
	 * mediator, and backup the original network.
	 * 
	 * @param original  network to backup
	 * @param overwrite : if true, existing backups will be overwritten. If false,
	 *                  existing backups will be kept.
	 * 
	 * @return clone of the original.
	 * 
	 * @see #restoreNetBackup()
	 */
	public void backupAndCloneNet(ProbabilisticNetwork original, boolean overwrite);

	/**
	 * Reverts the effect of {@link #backupAndCloneNet(Graph)}.
	 * 
	 * @param delete : if true, backup will be removed after restored.
	 */
	public void restoreNetBackup(boolean delete);


	/** Strength below this value will be considered as negligible. 
	 * @see #DEFAULT_STRENGTH_THRESHOLD*/
	public float getStrengthThreshold();

	/** Strength below this value will be considered as negligible. 
	 * @see #DEFAULT_STRENGTH_THRESHOLD*/
	public void setStrengthThreshold(float strengthThreshold);

}
