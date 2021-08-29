package unbbayes.prs.bn.inference.extension.edge;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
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
public class MutualInfoEdgeStrengthAlgorithm extends AbstractEdgeStrengthAlgorithm
		implements IMutualInformationAlgorithm {

	private IMutualInformationAlgorithm wrappedObject;

	/**
	 * Instances of {@link MutualInfoEdgeStrengthAlgorithm} will contain this
	 * listener in
	 * {@link MutualInfoEdgeStrengthAlgorithm#getInferenceAlgorithmListeners()} by
	 * default. Adding listeners to {@link IInferenceAlgorithm} is one way to add
	 * new features without recompiling the original algorithm.
	 * 
	 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
	 * @see #setStrength(Edge, Float)
	 */
	public static final IInferenceAlgorithmListener FILL_EDGE_STRENGTH_LISTENER = new IInferenceAlgorithmListener() {

		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						false);
			}
		}

		/** Moralize network */
		public void onAfterRun(IInferenceAlgorithm algorithm) {

			Graph g = algorithm.getNetwork();
			if (!(g instanceof ProbabilisticNetwork)) {
				Debug.println(getClass(), "Network was " + ((g == null) ? "null" : ("an instance of ") + g.getClass()));
				return;
			}

			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) g, false);
			}

			// extract the network again (after backup)
			g = algorithm.getNetwork();
			if (!(g instanceof ProbabilisticNetwork)) {
				Debug.println(getClass(), "Network was " + ((g == null) ? "null" : ("an instance of ") + g.getClass()));
				return;
			}

			Network net = (Network) g;
			Collection<Edge> moralizationArcs = new HashSet<>();
			for (Node node : net.getNodes()) {
				List<Node> parents = node.getParents();
				// iterate on pairs of parents
				for (int parentInd1 = 0; parentInd1 < parents.size() - 1; parentInd1++) {
					Node parent1 = parents.get(parentInd1);
					for (int parentInd2 = parentInd1 + 1; parentInd2 < parents.size(); parentInd2++) {
						Node parent2 = parents.get(parentInd2);
						Edge edge = net.getEdge(parent1, parent2);
						if (edge == null) {
							// connect parents
							// try to preserve variable ordering
							Node from = parent1;
							Node to = parent2;
							if (net.getNodeIndex(parent1.getName()) > net.getNodeIndex(parent2.getName())) {
								// let nodes with lower indexes to be parents, in general
								// (some algorithms require this type of variable ordering)
								from = parent2;
								to = parent1;
							}
							edge = new Edge(from, to);
							edge.setDirection(false);
							moralizationArcs.add(edge);
						} // else no need to connect these parents
					} // end of iteration on second parent
				} // end of iteration on first parent
			} // end of iteration on children
			
			// Actually add all the moralization arcs at once now,
			// so that moralization arcs won't cause creation of other arcs
			// -- avoid the situation when one parent became child due to moralization 
			// arc and it causes another moralization arc.
			for (Edge edge : moralizationArcs) {
				try {
					net.addEdge(edge);
					Debug.println(getClass(), "Added moralization arc: " + edge);
				} catch (InvalidParentException e) {
					throw new UnsupportedOperationException("Could not add moralization arc: " + edge, e);
				}
				if (algorithm instanceof IEdgeStrengthAlgorithm) {
					// indicate that the strength of moral arcs are 0 by default
					((IEdgeStrengthAlgorithm) algorithm).setStrength(edge, 0f);
				}
			}
			
			Debug.println(getClass(),
					"Moralized parents before calculating arc strength. Net hash = " + net.hashCode());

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

	private INetworkMediator mediator;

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
		super.setNetwork(g);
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

	public void setMediator(INetworkMediator mediator) {
		this.mediator = mediator;
	}

	public INetworkMediator getMediator() {
		return this.mediator;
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
	public void setMainStates(Map<INode, Integer> mainStates) {
	}
}
