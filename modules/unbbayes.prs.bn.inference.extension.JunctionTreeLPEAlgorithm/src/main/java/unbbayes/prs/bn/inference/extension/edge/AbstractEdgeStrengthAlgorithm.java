/**
 * 
 */
package unbbayes.prs.bn.inference.extension.edge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * Abstract class with default implementation of methods in
 * {@link IEdgeStrengthAlgorithm}
 * 
 * @author cardialfly
 */
public abstract class AbstractEdgeStrengthAlgorithm implements IEdgeStrengthAlgorithm {

	private Graph net;
	private List<IInferenceAlgorithmListener> inferenceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>();
	private INetworkMediator mediator;
	private Map<INode, Integer> mainStates;

	/**
	 * Default constructor
	 */
	public AbstractEdgeStrengthAlgorithm() {
	}

	public void setNetwork(Graph net) throws IllegalArgumentException {
		this.net = net;
	}

	public Graph getNetwork() {
		return net;
	}

	public void addInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		getInferenceAlgorithmListeners().add(listener);
	}

	public void removeInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		if (listener == null) {
			if (this.getInferenceAlgorithmListeners() == null) {
				this.setInferenceAlgorithmListeners(new ArrayList<IInferenceAlgorithmListener>());
			} else {
				this.getInferenceAlgorithmListeners().clear();
			}
		} else if (this.getInferenceAlgorithmListeners() != null) {
			this.getInferenceAlgorithmListeners().remove(listener);
		}
	}

	/**
	 * @return the inferenceAlgorithmListeners
	 * @see #addInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 * @see #removeInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 */
	public List<IInferenceAlgorithmListener> getInferenceAlgorithmListeners() {
		return inferenceAlgorithmListeners;
	}

	/**
	 * @param inferenceAlgorithmListeners the inferenceAlgorithmListeners to set
	 * @see #addInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 * @see #removeInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 */
	public void setInferenceAlgorithmListeners(List<IInferenceAlgorithmListener> inferenceAlgorithmListeners) {
		this.inferenceAlgorithmListeners = inferenceAlgorithmListeners;
	}

	public void setMediator(INetworkMediator mediator) {
		this.mediator = mediator;
	}

	public INetworkMediator getMediator() {
		return mediator;
	}

	/**
	 * A {@link Map} from {@link Edge} to {@link Float} (the strength of the
	 * influence of the arc) will be added to
	 * {@link Graph#addProperty(String, Object)} with the property key =
	 * {@link #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME}
	 * 
	 * @param net      : network to add the property
	 *                 {@link Graph#addProperty(String, Object)}
	 * @param edge     : arc to add to the mapping
	 * @param strength : metric for the strength of influence.
	 * 
	 * @see #getStrength(Edge)
	 * @see #clearStrength()
	 * @see #getNetwork()
	 */
	public void setStrength(Edge edge, Float strength) {
		Graph net = getNetwork();
		try {
			// extract map
			@SuppressWarnings("unchecked")
			Map<Edge, Float> map = (Map<Edge, Float>) net.getProperty(EDGE_TO_STRENGTH_MAP_PROPERTY_NAME);
			if (map == null) {
				// instantiate, if not created yet
				map = new HashMap<Edge, Float>();
			}

			// add the current value to the map
			map.put(edge, strength);

			// update the property
			net.addProperty(EDGE_TO_STRENGTH_MAP_PROPERTY_NAME, map);
			return;

		} catch (Exception e) {
			Debug.println(MutualInfoEdgeStrengthAlgorithm.class,
					"Failed to set strength of arc " + edge + " from net " + net, e);
		}

		return;
	}

	/**
	 * A {@link Map} from {@link Edge} to {@link Float} (the strength of the
	 * influence of the arc) will be extracted from
	 * {@link Graph#addProperty(String, Object)} with the property key =
	 * {@link #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME}
	 * 
	 * @param edge : arc to add to the mapping
	 * 
	 * @return a number representing the edge strength (obtained from the value of
	 *         the map). Null if not found.
	 * 
	 * @see #setStrength(Edge, float)
	 * @see #clearStrength()
	 * @see #getNetwork()
	 */
	public Float getStrength(Edge edge) {

		Graph net = getNetwork();

		try {
			// extract map
			Map<Edge, Float> map = getAllStrength();
			if (map == null) {
				// nothing was found
				return null;
			}

			// return the mapped value
			return map.get(edge);

		} catch (Exception e) {
			Debug.println(MutualInfoEdgeStrengthAlgorithm.class,
					"Failed to get strength of arc " + edge + " from net " + net, e);
		}

		return null;
	}

	@SuppressWarnings("unchecked")
	public Map<Edge, Float> getAllStrength() {
		try {
			// return a copy of the map (do not allow changes to original map)
			return new HashMap<Edge, Float>(
					(Map<Edge, Float>) getNetwork().getProperty(EDGE_TO_STRENGTH_MAP_PROPERTY_NAME));
		} catch (Exception e) {
			Debug.println(getClass(), "Could not read the property " + EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
					+ " from network " + getNetwork(), e);
		}
		return null;
	}

	/**
	 * Clears the {@link Map} from {@link Edge} to {@link Float} (the strength of
	 * the influence of the arc) extracted from
	 * {@link Graph#addProperty(String, Object)} with the property key =
	 * {@link #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME}.
	 * 
	 * @see #setStrength(Edge, float)
	 * @see #getStrength(Edge)
	 * @see #getNetwork()
	 */
	public void clearStrength() {
		Graph net = getNetwork();
		try {
			// extract map
			@SuppressWarnings("unchecked")
			Map<Edge, Float> map = (Map<Edge, Float>) net.getProperty(EDGE_TO_STRENGTH_MAP_PROPERTY_NAME);
			if (map == null) {
				// nothing was found
				return;
			}
			// clear the map
			map.clear();
		} catch (Exception e) {
			Debug.println(MutualInfoEdgeStrengthAlgorithm.class,
					"Failed to clear strength metrics of arcs of net " + net, e);
		}
	}

	/**
	 * If null, the last state or "true" state will be used.
	 */
	public Map<INode, Integer> getMainStates() {
		if (mainStates == null) {
			Graph net = getNetwork();
			if (net != null) {
				try {
					// initialize the map
					mainStates = new HashMap<INode, Integer>();
					// iterate on all nodes to fill the map
					for (Node node : net.getNodes()) {
						// use the last state by default
						int stateToUse = node.getStatesSize() - 1;
						// find the "true" state.
						for (int stateIndex = 0; stateIndex < node.getStatesSize(); stateIndex++) {
							String state = node.getStateAt(stateIndex);
							if (state.equalsIgnoreCase("true")) {
								// found the true state
								stateToUse = stateIndex;
								break;
							}
						}
						mainStates.put(node, stateToUse);
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Could not initialize map at getMainStates().", e);
					mainStates = null;
				}
			}
		}
		return mainStates;
	}

	/**
	 * If set to null, {@link #getMainStates()} will use the last state or "true"
	 * state.
	 */
	public void setMainStates(Map<INode, Integer> mainStates) {
		this.mainStates = mainStates;
	}

}
