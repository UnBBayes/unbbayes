package unbbayes.prs.bn.inference.extension.edge;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.extension.bn.inference.IClassVariableInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.IMutualInformationAlgorithm;

/**
 * This is an implementation of {@link IEdgeStrengthAlgorithm} which will set up
 * a metric that represents the arc strength by using Bayes factors. Note: the
 * arc strength will be populated at {@link #propagate()}.
 * 
 * @author cardialfly
 * 
 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
 */
public class BayesFactorEdgeStrengthAlgorithm extends AbstractEdgeStrengthAlgorithm
		implements IClassVariableInferenceAlgorithm {

	private IInferenceAlgorithm wrappedObject;

	private INode mainVariable = null;

	/**
	 * Instances of {@link BayesFactorEdgeStrengthAlgorithm} will contain this
	 * listener in
	 * {@link BayesFactorEdgeStrengthAlgorithm#getInferenceAlgorithmListeners()} by
	 * default. Adding listeners to {@link IInferenceAlgorithm} is one way to add
	 * new features without recompiling the original algorithm.
	 * 
	 * @see #setStrength(Edge, Float)
	 */
	public static final IInferenceAlgorithmListener DEFAULT_BAYES_FACTOR_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {

		/** Reset the strength of all arcs */
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				((IEdgeStrengthAlgorithm) algorithm).clearStrength();
			}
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

			// make sure we can calculate mutual information
			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				BayesFactorEdgeStrengthAlgorithm bfAlgorithm = (BayesFactorEdgeStrengthAlgorithm) algorithm;
				for (Edge edge : bfAlgorithm.buildArcsToMainNode()) {
					bfAlgorithm.setStrength(edge, bfAlgorithm.calculateNewStrength(edge));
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
	 * @see #addInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 */
	public BayesFactorEdgeStrengthAlgorithm(IInferenceAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
		this.addInferencceAlgorithmListener(DEFAULT_BAYES_FACTOR_ALGORITHM_LISTENER);
	}

	/**
	 * @return calls to methods will be delegated to this object.
	 */
	public IInferenceAlgorithm getWrappedObject() {
		return wrappedObject;
	}

	/**
	 * @param wrappedObject : calls to methods will be delegated to this object.
	 */
	public void setWrappedObject(IInferenceAlgorithm wrappedObject) {
		this.wrappedObject = wrappedObject;
	}

	public void setNetwork(Graph g) throws IllegalArgumentException {
		wrappedObject.setNetwork(g);
	}

	public Graph getNetwork() {
		return wrappedObject.getNetwork();
	}

	public String getName() {
		return "Bayes factor arc explanation (" + wrappedObject.getName() + ")";
	}

	public String getDescription() {
		return wrappedObject.getDescription();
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
		wrappedObject.setMediator(mediator);
	}

	public INetworkMediator getMediator() {
		return wrappedObject.getMediator();
	}

	/**
	 * If edge was not found in {@link #getAllStrength()}, then this method will run
	 * {@link #calculateNewStrength(Edge)} to fill it with new strength.
	 */
	@Override
	public Float getStrength(Edge edge) {
		Float ret = super.getStrength(edge);
		if (ret == null) {
			ret = calculateNewStrength(edge);
			setStrength(edge, ret);
		}
		return ret;
	}

	/**
	 * The mapping of strength will be cleared and strength of {@link #getNetwork()}
	 * {@link Graph#getEdges()} will be set to zero.
	 */
	@Override
	public void clearStrength() {
		super.clearStrength();

		// set the strength of existing arcs to zero

		Graph net = getNetwork();
		if (net == null) {
			return;
		}

		List<Edge> edges = net.getEdges();
		if (edges == null) {
			return;
		}

		for (Edge edge : edges) {
			try {
				setStrength(edge, 0f);
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to initialize strength of " + edge + " to zero.", e);
			}
		}
	}

	/**
	 * If this is set to null, the 1st node in {@link #getNetwork()} will be used by
	 * {@link #getMainVariable()}.
	 */
	public void setMainVariable(INode mainVariable) {
		this.mainVariable = mainVariable;
	}

	/**
	 * If this is null, the 1st node in {@link #getNetwork()} will be used.
	 */
	public INode getMainVariable() {
		if (mainVariable == null) {
			try {
				// use the 1st node of the net by default
				mainVariable = getNetwork().getNodes().stream().findFirst().get();
			} catch (Exception e) {
				Debug.println(getClass(), "Could not initialize main variable at getMainVariable()", e);
			}
		}
		return mainVariable;
	}

	/**
	 * This is equivalent to {@link #setMainVariable(INode)} with null argument.
	 */
	public void clearMainVariable() {
		mainVariable = null;
	}

	/**
	 * Calculate edge strength by accessing the conditional probability tables.
	 * Negative influence is represented as negative float values.
	 * 
	 * @param edge
	 * @return Bayes factor between the nodes in the edge
	 */
	public Float calculateNewStrength(Edge edge) {
		// TODO implement
		return new Random().nextFloat();
	}

	/**
	 * @return edges (can be new instances) in the path connecting the
	 *         {@link #getMainVariable()} to variables with evidence.
	 */
	public Collection<Edge> buildArcsToMainNode() {

		// the utility to extract active paths
		MSeparationUtility separationUtil = MSeparationUtility.newInstance();

		// make sure the network is a Bayes net
		Graph g = getNetwork();
		if (!(g instanceof ProbabilisticNetwork)) {
			Debug.println(getClass(), g + " is not a ProbabilisticNetwork. Ignoring...");
			return Collections.emptyList();
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) g;

		// Extract nodes in net with hard evidence
		Set<INode> evidenceNodes = new HashSet<INode>();
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				int evidenceState = ((TreeVariable) node).getEvidence();
				if (evidenceState >= 0) {
					// this node has evidence.
					evidenceNodes.add(node);
				}
			}
		}

		// get a map that represents this BN converted to markov net
		Map<INode, Set<INode>> adjacencyMap = separationUtil.buildMarkovNetMap(Collections.singleton(getMainVariable()),
				evidenceNodes, evidenceNodes);

		// the collection to return
		Collection<Edge> ret = new HashSet<Edge>();

		// find shortest active paths from each evidence to main var
		for (INode evidence : evidenceNodes) {

			// get nodes in the active paths
			Set<List<INode>> routes = separationUtil.getRoutes(evidence, getMainVariable(), adjacencyMap, null,
					Integer.MAX_VALUE);

			// iterate on active paths
			Collection<Edge> currentArcs = null;
			while (currentArcs == null) {
				try {
					// find shortest path
					List<INode> shortestRoute = null;
					for (List<INode> route : routes) {
						if (shortestRoute == null || shortestRoute.size() > route.size()) {
							shortestRoute = route;
						}
					}
					// do not consider this route in next iteration (if any)
					routes.remove(shortestRoute);

					// get edges in the shortest path
					currentArcs = new HashSet<Edge>();
					for (int routeIndex = 0; routeIndex < shortestRoute.size() - 1; routeIndex++) {
						Node from = (Node) shortestRoute.get(routeIndex);
						Node to = (Node) shortestRoute.get(routeIndex + 1);
						Edge edge = net.getEdge(from, to);
						if (edge == null) {
							// This is probably a moralization link (not explicitly created in BNs).
							// Create new edge to represent it.
							edge = new Edge(from, to);
							edge.setDirection(false);
							net.addEdge(edge);
						} else if (!edge.getOriginNode().equals(from)) {
							// arc is inverted
							edge.changeDirection();
						}
						currentArcs.add(edge);
					}
				} catch (Exception e) {
					Debug.println(getClass(),
							"Failed when obtaining arcs in active path [" + currentArcs + "]. Trying another path...",
							e);
					currentArcs = null;
				}
			}
			if (currentArcs != null) {
				ret.addAll(currentArcs);
			}
		}

		return ret;
	}

}
