package unbbayes.prs.bn.inference.extension;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.gui.option.extension.MutualInfoEdgeStrengthOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.IMutualInformationAlgorithm;

/**
 * This is an extension to {@link IMutualInformationAlgorithm} which will set up
 * a metric that represents the arc strength by using the value returned by
 * {@link #getMutualInformation(unbbayes.prs.INode, unbbayes.prs.INode)}. This
 * is also a wrapper that delegates methods to objects of
 * {@link IMutualInformationAlgorithm}. Note: the arc strength will be populated
 * at {@link #propagate()}.
 * 
 * @author cardialfly
 * 
 * @see #FILL_EDGE_STRENGTH_LISTENER
 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
 * @see #setStrength(Graph, Edge, float)
 */
public class MutualInfoEdgeStrengthAlgorithm implements IMutualInformationAlgorithm, IEdgeStrengthAlgorithm {

	/**
	 * {@link Graph#getProperty(String)} with this key will return a {@link Map}
	 * from {@link Edge} to {@link Float} indicating the strength of the influence
	 * of the arc.
	 * 
	 * @see #setStrength(Graph, Edge, float)
	 */
	public static final String EDGE_TO_STRENGTH_MAP_PROPERTY_NAME = MutualInfoEdgeStrengthAlgorithm.class.getName()
			+ "#EDGE_TO_STRENGTH_MAP_PROPERTY_NAME";

	private IMutualInformationAlgorithm wrappedObject;

	private MutualInfoEdgeStrengthOptionPanel optionPanel;

	private Collection<Edge> moralizationArcs = new HashSet<Edge>();

	private List<IInferenceAlgorithmListener> inferenceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>();

	/**
	 * Instances of {@link MutualInfoEdgeStrengthAlgorithm} will contain this
	 * listener in
	 * {@link MutualInfoEdgeStrengthAlgorithm#getInferenceAlgorithmListeners()} by
	 * default. Adding listeners to {@link IInferenceAlgorithm} is one way to add
	 * new features without recompiling the original algorithm.
	 * 
	 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
	 * @see #setStrength(Graph, Edge, float)
	 */
	public static final IInferenceAlgorithmListener FILL_EDGE_STRENGTH_LISTENER = new IInferenceAlgorithmListener() {
		/**
		 * Moralize network
		 */
		public void onBeforeRun(IInferenceAlgorithm algorithm) {

			Graph g = algorithm.getNetwork();
			if (g == null || !(g instanceof Network)) {
				return;
			}
			Network net = (Network) g;
			for (Node node : net.getNodes()) {
				List<Node> parents = node.getParents();
				// iterate on pairs of parents
				for (int parentInd1 = 0; parentInd1 < parents.size() - 1; parentInd1++) {
					Node parent1 = parents.get(parentInd1);
					if (algorithm instanceof MutualInfoEdgeStrengthAlgorithm) {
						if (((MutualInfoEdgeStrengthAlgorithm) algorithm)
								.hasMoralizationArc(net.getEdge(parent1, node))) {
							// this parent was created by previously generated moralization arc. Ignore it
							continue;
						}
					}
					for (int parentInd2 = parentInd1 + 1; parentInd2 < parents.size(); parentInd2++) {
						Node parent2 = parents.get(parentInd2);
						Edge edge = net.getEdge(parent1, parent2);
						if (edge == null) {
							// connect parents
							edge = new Edge(parent1, parent2);
							edge.setDirection(false);
							if (algorithm instanceof MutualInfoEdgeStrengthAlgorithm) {
								MutualInfoEdgeStrengthAlgorithm alg = (MutualInfoEdgeStrengthAlgorithm) algorithm;
								if (alg.hasMoralizationArc(net.getEdge(parent2, node))) {
									// this parent was created by previously generated moralization arc. Ignore it
									continue;
								}
								alg.addMoralizationArcToCollection(edge);
							}
							try {
								net.addEdge(edge);
							} catch (InvalidParentException e) {
								throw new RuntimeException("Could not add moralization arc " + edge, e);
							}
							if (algorithm instanceof IEdgeStrengthAlgorithm) {
								// indicate that the strength of moral arcs are 0 by default
								((IEdgeStrengthAlgorithm) algorithm).setStrength(edge, 0f);
							}
						}
					}
				}
			}
			Debug.println(getClass(), "Moralized parents before calculating arc strength.");

		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {

		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Same of {@link #onAfterPropagate(IInferenceAlgorithm)}
		 */
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			this.onAfterPropagate(algorithm);
		}

		/**
		 * Fill {@link Edge#setStrength(float)} with
		 * {@link IMutualInformationAlgorithm#getMutualInformation(unbbayes.prs.INode, unbbayes.prs.INode)}
		 */
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {

			// basic assertion
			if (algorithm == null) {
				Debug.println(getClass(), "Skipping Edge#setStrength(float) because algorithm == null.");
				return;
			}

			// extract network
			Graph net = algorithm.getNetwork();
			if (net == null) {
				Debug.println(getClass(), "Skipping Edge#setStrength(float) because algorithm.getNetwork() == null.");
				return;
			}

			// extract arcs
			List<Edge> edges = net.getEdges();
			if (edges == null) {
				Debug.println(getClass(),
						"Skipping Edge#setStrength(float) because algorithm.getNetwork().getEdges() == null.");
				return;
			}

			// make sure we can calculate mutual information
			if (algorithm instanceof IMutualInformationAlgorithm && algorithm instanceof IEdgeStrengthAlgorithm) {
				IMutualInformationAlgorithm mutualInfo = (IMutualInformationAlgorithm) algorithm;
				for (Edge edge : edges) {
					((IEdgeStrengthAlgorithm) algorithm).setStrength(edge,
							// use mutual information (positive number) as strength
							(float) mutualInfo.getMutualInformation(
									// mutual info is symmetric,
									edge.getOriginNode(),
									// so we can pass nodes in any order
									edge.getDestinationNode()));
				}
			} else {
				Debug.println(getClass(),
						"Skipping Edge#setStrength(float) because of unknown algorithm class: " + algorithm.getClass());
				return;
			}

		}
	};

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param wrappedObject : calls to methods will be delegated to this object.
	 * 
	 * @see #FILL_EDGE_STRENGTH_LISTENER
	 */
	public MutualInfoEdgeStrengthAlgorithm(IMutualInformationAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
		this.addInferencceAlgorithmListener(FILL_EDGE_STRENGTH_LISTENER);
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
			// extract map
			return (Map<Edge, Float>) getNetwork().getProperty(EDGE_TO_STRENGTH_MAP_PROPERTY_NAME);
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
	 * Delete arcs in {@link #getMoralizationArcs()} from {@link #getNetwork()}.
	 */
	public void deleteMoralizationArcs() {
		Collection<Edge> arcs = getMoralizationArcs();
		Graph net = getNetwork();
		if (arcs == null || net == null) {
			Debug.println(getClass(), "No moralization arcs to delete.");
			return;
		}

		for (Edge edge : arcs) {
			net.removeEdge(edge);
		}
		Debug.println(getClass(), "Deleted " + arcs.size() + " moralization arcs...");
		arcs.clear();
	}

	/**
	 * @return calls to methods will be delegated to this object.
	 */
	public IMutualInformationAlgorithm getWrappedObject() {
		return wrappedObject;
	}

	/**
	 * @param wrappedObject : calls to methods will be delegated to this object.
	 */
	public void setWrappedObject(IMutualInformationAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
	}

	public double getMutualInformation(INode node1, INode node2) {
		return wrappedObject.getMutualInformation(node1, node2);
	}

	public void setNetwork(Graph g) throws IllegalArgumentException {
		wrappedObject.setNetwork(g);
	}

	public Graph getNetwork() {
		return wrappedObject.getNetwork();
	}

	public void run() throws IllegalStateException {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}
		wrappedObject.run();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
	}

	public String getName() {
		return "Entropy-based arc explanation (" + wrappedObject.getName() + ")";
	}

	public String getDescription() {
		return wrappedObject.getDescription();
	}

	public double getEntropy(INode node) {
		return wrappedObject.getEntropy(node);
	}

	public void reset() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}
		wrappedObject.reset();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterReset(this);
		}
	}

	public void propagate() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}
		wrappedObject.propagate();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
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
	 */
	public List<IInferenceAlgorithmListener> getInferenceAlgorithmListeners() {
		return inferenceAlgorithmListeners;
	}

	/**
	 * @param inferenceAlgorithmListeners the inferenceAlgorithmListeners to set
	 */
	public void setInferenceAlgorithmListeners(List<IInferenceAlgorithmListener> inferenceAlgorithmListeners) {
		this.inferenceAlgorithmListeners = inferenceAlgorithmListeners;
	}

	public void setMediator(INetworkMediator mediator) {
		if (this.optionPanel != null) {
			this.optionPanel.setMediator(mediator);
		}
		wrappedObject.setMediator(mediator);
	}

	public INetworkMediator getMediator() {
		if (this.optionPanel != null) {
			return this.optionPanel.getMediator();
		}
		return wrappedObject.getMediator();
	}

	protected Collection<Edge> getMoralizationArcs() {
		return moralizationArcs;
	}

	protected void setMoralizationArcs(Collection<Edge> normalizationArcs) {
		this.moralizationArcs = normalizationArcs;
	}

	public void addMoralizationArcToCollection(Edge edge) {
		getMoralizationArcs().add(edge);
	}

	public void removeMoralizationArcFromCollection(Edge edge) {
		getMoralizationArcs().remove(edge);
	}

	public boolean hasMoralizationArc(Edge edge) {
		return getMoralizationArcs().contains(edge);
	}

	public void clearMoralizationArcCollection() {
		getMoralizationArcs().clear();
	}

	/**
	 * This method will return an empty map because mutual information is
	 * indifferent w.r.t. selected states of nodes, because it's a metric that
	 * considers all states together.
	 */
	public Map<INode, Integer> getMainStates() {
		return Collections.emptyMap();
	}

	/**
	 * This method be ignored because mutual information is indifferent w.r.t.
	 * selected states of nodes, because it's a metric that considers all states
	 * together.
	 */
	public void getMainStates(Map<INode, Integer> mainStates) {
	}

}
