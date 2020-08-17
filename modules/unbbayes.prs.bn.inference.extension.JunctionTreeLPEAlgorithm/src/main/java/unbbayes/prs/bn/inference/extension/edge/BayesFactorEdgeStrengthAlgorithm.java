package unbbayes.prs.bn.inference.extension.edge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.cpt.IProbabilityFunctionFactory;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.util.Debug;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.extension.bn.inference.IClassVariableInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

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

	private INetworkMediator mediator = null;

	private IProbabilityFunctionFactory cptFactory;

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
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {

				// restore to backup
				((IEdgeStrengthAlgorithm) algorithm).restoreNetBackup();

				// re-backup (because above code will delete the old backup)
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						false);

			}
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						false);
			}
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				// backup current net structure
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						// do not overwrite existing backup
						false);
			}
		}

		/**
		 * Same of {@link #onAfterPropagate(IInferenceAlgorithm)}
		 */
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			this.onAfterPropagate(algorithm);
		}

		/**
		 * Fill {@link Edge#setStrength(float)} with log of Bayes factor.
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
		this.mediator = mediator;
		// do not delegate mediators (GUI controllers) to wrapped object
	}

	public INetworkMediator getMediator() {
		return this.mediator;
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
	 * 
	 * @return base 2 log of Bayes factor between the nodes in the edge. We use log
	 *         because Bayes factor = 1 means no influence, Bayes factor = [0, 1)
	 *         means negative influence, and Bayes factor > 1 means positive
	 *         influence. So, log(1) = 0 means no influence, log([0, 1)) < 0 means
	 *         negative influence, and log((1, Infinite)) > 0 means positive
	 *         influence.
	 */
	public Float calculateNewStrength(Edge edge) {

		// basic assertions
		if (edge == null) {
			return null;
		}

		// extract the nodes in this arc
		// note: arcs may have been inverted,
		// so origin != parent; destination != child
		ProbabilisticNode origin = (ProbabilisticNode) edge.getOriginNode();
		ProbabilisticNode destination = (ProbabilisticNode) edge.getDestinationNode();

		// extract the map of main states to consider
		Map<INode, Integer> mainStates = getMainStates();
		if (mainStates == null) {
			Debug.println(getClass(), "Mapping of main states were not initialized");
			return null;
		}

		// extract the main states of origin and destination
		Integer originState = mainStates.get(origin);
		Integer destinationState = mainStates.get(destination);

		// extract the same nodes from the backup (before any arc inversions)
		// so that we can extract original CPTs
		ProbabilisticNetwork backup = getNetBackup();
		if (backup == null) {
			Debug.println(getClass(), "No backup found when calculating Bayes factors. Will use current net.");
			backup = (ProbabilisticNetwork) getNetwork();
		}
		ProbabilisticNode originInBackup = (ProbabilisticNode) backup.getNode(origin.getName());
		ProbabilisticNode destinationInBackup = (ProbabilisticNode) backup.getNode(destination.getName());
		// extract CPTs in original net (before any arc inversions)
		PotentialTable cpt = null;
		if (destinationInBackup.getProbabilityFunction().indexOfVariable(originInBackup) >= 0) {
			// CPT of destination node contains both nodes
			// (destination node was a child in original network)
			// Use a clone, so that original cpt is kept unchanged
			cpt = destinationInBackup.getProbabilityFunction().getTemporaryClone();
		} else if (originInBackup.getProbabilityFunction().indexOfVariable(destinationInBackup) >= 0) {
			// CPT of origin node contains both nodes
			// (destination node was a parent in original network)
			// Use a clone, so that original cpt is kept unchanged
			cpt = originInBackup.getProbabilityFunction().getTemporaryClone();
		} else {
			// try to extract CPT from common child
			// and build a new CPT based on joint probability:
			// P(X|Y) = P(X,Y)/P(Y)
			// = for all z in Z, SUM{P(z,X,Y)}/P(Y)
			// = for all z in Z, SUM{P(z|X,Y)*P(X,Y)}/P(Y)
			// ~ for all z in Z, SUM{P(z|X,Y)*P(X)*P(Y)}/P(Y)
			// = for all z in Z, SUM{P(z|X,Y)*P(X)*P(Y) / P(Y)}
			// = for all z in Z, SUM{P(z|X,Y)*P(X)}

			// P(z|X,Y) is the CPT of a common child Z.
			// P(X) and P(Y) are marginals (calculated already).

			// The approximation "~" is OK because X and Y are independent
			// (only conditionally dependent given Z)

			List<INode> commonChildren = new ArrayList<INode>(originInBackup.getChildNodes());
			commonChildren.retainAll(destinationInBackup.getChildren());
			// use smallest CPT of common children
			PotentialTable childCPT = null;
			for (INode child : commonChildren) {
				if (child instanceof ProbabilisticNode) {
					PotentialTable current = ((ProbabilisticNode) child).getProbabilityFunction();
					if (childCPT == null || childCPT.tableSize() > current.tableSize()) {
						childCPT = current;
					}
				}
			}
			if (childCPT == null) {
				throw new IllegalArgumentException("Could not obtain CPT for the nodes in edge " + edge);
			}

			// Marginalize out the other variables.
			// Use a clone, so that original cpt is kept unchanged
			childCPT = childCPT.getTemporaryClone();
			// do not remove the common child (var at index 0)
			for (int varIndex = 1; varIndex < childCPT.getVariablesSize(); varIndex++) {
				// remove the nodes other than destination and origin
				INode currentVar = childCPT.getVariableAt(varIndex);
				if (!currentVar.equals(destinationInBackup) && !currentVar.equals(originInBackup)) {
					// remove node and normalize table
					childCPT.removeVariable(currentVar, true);
					// back off 1 step because we have less nodes in CPT
					varIndex--;
				}
			}
			if (childCPT.getVariablesSize() != 3) {
				throw new RuntimeException(
						"Failed to marginalize out variables other than origin, destination, and common child. Edge was "
								+ edge);
			}

			// create a new CPT representing P(X|Y)
			cpt = (PotentialTable) getCPTFactory().getProbabilityFunction();

			// We can use whichever node as parent.
			// Let's use parent (i.e., Y) = origin
			// and child (i.e., X) = destination
			ProbabilisticNode x = destinationInBackup;
			ProbabilisticNode y = originInBackup;
			ProbabilisticNode z = (ProbabilisticNode) childCPT.getVariableAt(0);
			cpt.addVariable(x);
			cpt.addVariable(y);
			// P(X|Y) = P(X,Y)/P(Y)
			// ~ for all z in Z, SUM{P(z|X,Y)*P(X)}
			for (int cell = 0; cell < cpt.tableSize(); cell++) {
				// get index of x and y at current cell in table
				int[] coordXY = cpt.getMultidimensionalCoord(cell);
				// get the respective coordinate (x,y,z))
				int[] fullCoord = childCPT.getMultidimensionalCoord(0);
				// set y in coordinate (x,y,z)
				fullCoord[childCPT.getVariableIndex(y)] = coordXY[cpt.getVariableIndex(y)];
				// set x in coordinate (x,y,z)
				int stateX = coordXY[cpt.getVariableIndex(x)];
				fullCoord[childCPT.getVariableIndex(x)] = stateX;
				// calculate for all z in Z, SUM{P(z|X,Y)*P(X)*P(Y)}/P(Y)
				float sum = 0f;
				for (int state = 0; state < z.getStatesSize(); state++) {
					// set z in coordinate (x,y,z)
					// z is the table owner, so index is 0
					fullCoord[0] = state;
					// get P(z|X,Y)
					float prob = childCPT.getValue(fullCoord);
					// add P(z|X,Y)*P(X)
					// Note: the division is inside the SUM to avoid overflow
					sum += prob * x.getMarginalAt(stateX);
				}
				// P(X|Y) is this sum
				cpt.setValue(cell, sum);
			}
		}

		// Marginalize out the other variables.
		for (int varIndex = 0; varIndex < cpt.getVariablesSize(); varIndex++) {
			// remove the nodes other than destination and origin
			INode currentVar = cpt.getVariableAt(varIndex);
			if (!currentVar.equals(destinationInBackup) && !currentVar.equals(originInBackup)) {
				// remove node and normalize table
				cpt.removeVariable(currentVar, true);
				// back off 1 step because we have less nodes in CPT
				varIndex--;
			}
		}
		if (cpt.getVariablesSize() != 2) {
			throw new RuntimeException(
					"Failed to marginalize out variables other than origin and destination. Edge was " + edge);
		}

		// get the coordinate to destination = destination state
		int[] coord = cpt.getMultidimensionalCoord(0);
		int varIndexDestination = cpt.getVariableIndex(destinationInBackup);
		coord[varIndexDestination] = destinationState;
		// ...and origin = origin state
		int varIndexOrigin = cpt.getVariableIndex(originInBackup);
		coord[varIndexOrigin] = originState;
		// .. so that we can obtain P(destination|origin) or P(origin|destination)

		// calculate numerator and denominator of Bayes factor
		float numerator = Float.NaN;
		float denominator = Float.NaN;

		// numerator = P(origin | destination )
		// or numerator = P(destination | origin ) * P(complement of destination)
		if (cpt.getVariableAt(0).equals(originInBackup)) {
			// The owner of this cpt was the origin node
			// (i.e., origin node was a child in original network)
			// calculate numerator = P(origin | destination )

			// use the coordinate to get P(origin | destination )
			numerator = cpt.getValue(coord);
		} else if (cpt.getVariableAt(0).equals(destinationInBackup)) {
			// The owner of this cpt was the destination node
			// (i.e., origin node was a parent in original network)
			// calculate numerator = P(destination | origin ) * P(complement of destination)

			// use the coordinate to get P(destination | origin) and
			// set numerator = P(destination | origin) * P(complement of destination)
			numerator = cpt.getValue(coord) * Math.abs(1f - destination.getMarginalAt(destinationState));
		} else {
			throw new RuntimeException(
					"Could not extract CPT containing node " + originInBackup + " and " + destinationInBackup);
		}

		// get denominator = P(origin | complement of destination)
		// or denominator = P(complement of destination | origin ) * P(destination)
		if (cpt.getVariableAt(0).equals(originInBackup)) {
			// The owner of this cpt was the origin node
			// (i.e., origin node was a child in original network)
			// calculate denominator = P(origin | complement of dest)

			// use the coordinate to get P(origin | complement of dest)
			// = P(origin , complement of dest) / P(complement of dest)
			// = for s != destination, SUM{P(origin , s)} / P(complement of dest)
			// = for s != destination, SUM{P(origin | s) * P(s)} / P(complement of dest)
			// = for s != destination, SUM{P(origin | s) * P(s) / P(complement of dest) }
			float sum = 0f;
			int[] tempCoord = cpt.getMultidimensionalCoord(0);
			tempCoord[varIndexOrigin] = originState;
			// calculate the sum for state != destination state
			for (int destState = 0; destState < destination.getStatesSize(); destState++) {
				if (destState == destinationState) {
					// the sum is for state != destination state
					continue;
				}
				// note: tempCoord[index of origin] is already at origin state,
				// so we just need to iterate on tempCoord[varIndexDestination]
				tempCoord[varIndexDestination] = destState;
				// P(origin | state) * P(state) / P(complement of destination)
				// Note: we're dividing inside the sum to avoid overflow
				sum += cpt.getValue(tempCoord) * destination.getMarginalAt(destState)
						/ Math.abs(1f - destination.getMarginalAt(destState));
			}
			denominator = sum;

		} else if (cpt.getVariableAt(0).equals(destinationInBackup)) {
			// The owner of this cpt was the destination node
			// (i.e., origin node was a parent in original network)
			// set denominator = P(complement of dest | origin ) * P(dest)
			denominator = Math.abs(1f - cpt.getValue(coord)) * destination.getMarginalAt(destinationState);
		} else {
			throw new RuntimeException(
					"Could not extract CPT containing node " + originInBackup + " and " + destinationInBackup);
		}

		// the Bayes factor
		float bayesFactor = numerator / denominator;

		// Return the log of Bayes factor.
		return (float) (Math.log(bayesFactor) / Math.log(2));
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
		ProbabilisticNetwork currentNet = (ProbabilisticNetwork) g;

		// retrieve the original net from backup
		ProbabilisticNetwork originalNet = getNetBackup();
		if (originalNet == null) {
			Debug.println(getClass(), "Attempting to build/modify arcs without making a backup of the network...");
			originalNet = currentNet;
		}

		// find the main variable in the backup (original network)
		INode origMainNode = originalNet.getNode(getMainVariable().getName());

		// Extract nodes in original net with hard evidence in current net
		Set<INode> evidenceNodesInOrigNet = new HashSet<INode>();
		// find hard evidence in current net
		for (Node node : currentNet.getNodes()) {
			if (node instanceof TreeVariable) {
				int evidenceState = ((TreeVariable) node).getEvidence();
				if (evidenceState >= 0) {
					// it has evidence
					// use the node from original net instead,
					// since we want to analyze the original net topology
					evidenceNodesInOrigNet.add(originalNet.getNode(node.getName()));
				}
			}
		}

		// get a map that represents original BN converted to markov net
		Map<INode, Set<INode>> originalAdjacencyMap = separationUtil.buildMarkovNetMap(
				// adjacency is from evidence...
				evidenceNodesInOrigNet,
				// ... to main node
				Collections.singleton(origMainNode),
				// with evidence blocking the active path
				evidenceNodesInOrigNet);

		// the collection to return
		Collection<Edge> ret = new HashSet<Edge>();

		// find shortest active paths from each evidence to main var
		for (INode origEvidence : evidenceNodesInOrigNet) {
			// skip if evidence is main node
			if (origEvidence.equals(getMainVariable())) {
				continue;
			}

			// get nodes in the active paths
			Set<List<INode>> routes = separationUtil.getRoutes(origEvidence, origMainNode, originalAdjacencyMap, null,
					Integer.MAX_VALUE);
			if (routes.isEmpty()) {
				Debug.println(getClass(), "There is no active path between evidence " + origEvidence
						+ " and class variable " + getMainVariable());
				continue;
			}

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
						// route has nodes from backup net.
						// translate to nodes in current net
						Node from = (Node) currentNet.getNode(shortestRoute.get(routeIndex).getName());
						Node to = (Node) currentNet.getNode(shortestRoute.get(routeIndex + 1).getName());
						// we want edges in current net
						// (not in original net anymore)
						Edge edge = currentNet.getEdge(from, to);
						if (edge == null) {
							// This is probably a moralization link (not explicitly created in BNs).
							// Create new edge to represent it.
							edge = new Edge(from, to);
							currentNet.addEdge(edge);
							// force strength to be zero at this point
							setStrength(edge, 0f);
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

	/**
	 * @return the factory to instantiate conditional probability tables in this
	 *         class.
	 * 
	 * @see #calculateNewStrength(Edge).
	 */
	public IProbabilityFunctionFactory getCPTFactory() {
		if (cptFactory == null) {
			cptFactory = ProbabilisticTableFactory.getInstance();
		}
		return cptFactory;
	}

	/**
	 * @param cptFactory : the factory to instantiate conditional probability tables
	 *                   in this class.
	 * 
	 * @see #calculateNewStrength(Edge).
	 */
	public void setCPTFactory(IProbabilityFunctionFactory cptFactory) {
		this.cptFactory = cptFactory;
	}

}
