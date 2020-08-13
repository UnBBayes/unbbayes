package unbbayes.prs.bn.inference.extension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.gui.option.extension.MutualInfoEdgeStrengthOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.IMutualInformationAlgorithm;

/**
 * This is an extension to {@link IMutualInformationAlgorithm} which will set up
 * a metric that represents the arc strength by using the value returned by
 * {@link #getMutualInformation(unbbayes.prs.INode, unbbayes.prs.INode)}. This
 * is also a wrapper that delegates methods to objects of
 * {@link IMutualInformationAlgorithm}.
 * 
 * @author cardialfly
 * 
 * @see #FILL_EDGE_STRENGTH_LISTENER
 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
 * @see #setStrength(Graph, Edge, float)
 */
public class MutualInfoEdgeStrengthAlgorithm implements IMutualInformationAlgorithm {

	private IMutualInformationAlgorithm wrappedObject;

	/**
	 * {@link Graph#getProperty(String)} with this key will return a {@link Map}
	 * from {@link Edge} to {@link Float} indicating the strength of the influence
	 * of the arc.
	 * 
	 * @see #setStrength(Graph, Edge, float)
	 */
	public static final String EDGE_TO_STRENGTH_MAP_PROPERTY_NAME = MutualInfoEdgeStrengthAlgorithm.class.getName()
			+ "#EDGE_TO_STRENGTH_MAP_PROPERTY_NAME";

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
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Same of {@link #onAfterPropagate(IInferenceAlgorithm)}
		 */
		public void onAfterRun(IInferenceAlgorithm algorithm) {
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
			if (algorithm instanceof IMutualInformationAlgorithm) {
				IMutualInformationAlgorithm mutualInfo = (IMutualInformationAlgorithm) algorithm;
				for (Edge edge : edges) {
					setStrength(net, edge,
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

	private MutualInfoEdgeStrengthOptionPanel optionPanel;

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param wrappedObject : calls to methods will be delegated to this object.
	 * 
	 * @see #FILL_EDGE_STRENGTH_LISTENER
	 */
	public MutualInfoEdgeStrengthAlgorithm(IMutualInformationAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
		this.wrappedObject.addInferencceAlgorithmListener(FILL_EDGE_STRENGTH_LISTENER);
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
	 */
	public static Map<Edge, Float> setStrength(Graph net, Edge edge, float strength) {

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
			return map;

		} catch (Exception e) {
			Debug.println(MutualInfoEdgeStrengthAlgorithm.class, "Failed to set strength of arc " + edge, e);
		}

		return null;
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
		wrappedObject.run();
	}

	public String getName() {
		return wrappedObject.getName();
	}

	public String getDescription() {
		return wrappedObject.getDescription();
	}

	public double getEntropy(INode node) {
		return wrappedObject.getEntropy(node);
	}

	public void reset() {
		wrappedObject.reset();
	}

	public void propagate() {
		wrappedObject.propagate();
	}

	public void addInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		wrappedObject.addInferencceAlgorithmListener(listener);
	}

	public void removeInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		wrappedObject.removeInferencceAlgorithmListener(listener);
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

	/**
	 * @param optionPanel : the panel that was used to configure this algorithm in
	 *                    GUI.
	 */
	public void setOptionPanel(MutualInfoEdgeStrengthOptionPanel optionPanel) {
		this.optionPanel = optionPanel;
	}

	/**
	 * @return the panel that was used to configure this algorithm in GUI.
	 */
	public MutualInfoEdgeStrengthOptionPanel getOptionPanel() {
		return optionPanel;
	}

}
