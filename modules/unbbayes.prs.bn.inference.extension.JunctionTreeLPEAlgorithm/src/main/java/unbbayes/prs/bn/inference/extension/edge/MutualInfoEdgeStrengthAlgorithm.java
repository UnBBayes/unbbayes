package unbbayes.prs.bn.inference.extension.edge;

import unbbayes.prs.bn.inference.extension.LPEText;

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
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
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

		@Override
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		/** Moralize network */
		@Override
		public void onAfterRun(IInferenceAlgorithm algorithm) {

			Graph g = algorithm.getNetwork();
			if (!(g instanceof ProbabilisticNetwork)) {
				Debug.println(getClass(), "Network was " + ((g == null) ? "null" : ("an instance of ") + g.getClass()));
				return;
			}

			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) g, true);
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

		@Override
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			if ((algorithm.getNetwork() instanceof ProbabilisticNetwork)
					&& (algorithm instanceof IEdgeStrengthAlgorithm)) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) algorithm.getNetwork(),
						false);
			}
		}

		/**
		 * Fill {@link Edge#setStrength(float)} with
		 * {@link IMutualInformationAlgorithm#getMutualInformation(unbbayes.prs.INode, unbbayes.prs.INode)}
		 */
		@Override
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
			}
		}

		@Override
		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Same of {@link #onAfterPropagate(IInferenceAlgorithm)}
		 */
		@Override
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			this.onAfterPropagate(algorithm);
		}

	};

	/**
	 * This is similar to {@link #FILL_EDGE_STRENGTH_LISTENER}, but moralization
	 * arcs will be removed before {@link #run()}, {@link #propagate()}, and
	 * {@link #reset()} operations so that wrapped algorithms won't consider the
	 * moralization arcs in the computation. Replace
	 * {@link #FILL_EDGE_STRENGTH_LISTENER} with this when the wrapped algorithm is
	 * sensitive to the moralization arcs.
	 * 
	 * @see #EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
	 * @see #setStrength(Edge, Float)
	 */
	public static final IInferenceAlgorithmListener FILL_EDGE_STRENGTH_LISTENER_RESTORE_MORALIZATION = new IInferenceAlgorithmListener() {

		private Collection<Edge> moralizationArcs = Collections.emptySet();
		
		@Override
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			// Nothing to do
		}
		
		/** Moralize network */
		@Override
		public void onAfterRun(IInferenceAlgorithm algorithm) {
			
			Graph g = algorithm.getNetwork();
			if (!(g instanceof ProbabilisticNetwork)) {
				Debug.println(getClass(), "Network was " + ((g == null) ? "null" : ("an instance of ") + g.getClass()));
				return;
			}
			
			// backup the network before moralization
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				((IEdgeStrengthAlgorithm) algorithm).backupAndCloneNet((ProbabilisticNetwork) g, true);
			}
			
			// extract the network again (after backup)
			g = algorithm.getNetwork();
			if (!(g instanceof ProbabilisticNetwork)) {
				Debug.println(getClass(), "Network was " + ((g == null) ? "null" : ("an instance of ") + g.getClass()));
				return;
			}
			Network net = (Network) g;
			
			// Create the moralization arcs only 1 time after compilation.
			if (algorithm instanceof MutualInfoEdgeStrengthAlgorithm) {
				/*
				 * Actually create all the moralization arcs at once now, instead of
				 * incrementally adding arcs one-by-one, so that moralization arcs won't cause
				 * creation of other moralization arcs -- avoid the situation when one parent
				 * became child due to moralization arc and it causes another moralization arc.
				 */
				moralizationArcs = ((MutualInfoEdgeStrengthAlgorithm) algorithm).buildMoralizationArcs(net);
				
				// make the moralization arcs accessible from callers
				((MutualInfoEdgeStrengthAlgorithm) algorithm).addMoralizationArcsToNet(moralizationArcs, net);
			}
			
		}
		
		@Override
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			// Restore to compiled network before moralization,
			// so that inference algorithms won't consider the moralization arcs
			// while doing the computation
			if (algorithm instanceof MutualInfoEdgeStrengthAlgorithm) {
				((MutualInfoEdgeStrengthAlgorithm) algorithm).restoreNetBackup(false);
			}
		}
		
		/**
		 * Fill {@link Edge#setStrength(float)} with
		 * {@link IMutualInformationAlgorithm#getMutualInformation(unbbayes.prs.INode, unbbayes.prs.INode)}
		 */
		@Override
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
			
			// basic assertion
			if (algorithm == null) {
				Debug.println(getClass(), "Skipping Edge#setStrength(float) because algorithm == null.");
				return;
			}
			
			// extract network
			// (this is supposedly the propagated network *without* the moralization arcs)
			Graph net = algorithm.getNetwork();
			if (net == null) {
				Debug.println(getClass(), "Skipping Edge#setStrength(float) because algorithm.getNetwork() == null.");
				return;
			}
			
			// re-add the moralization arcs
			// so that callers can access them again
			if (algorithm instanceof MutualInfoEdgeStrengthAlgorithm) {
				((MutualInfoEdgeStrengthAlgorithm) algorithm).addMoralizationArcsToNet(moralizationArcs, net);
			}
			
			// extract arcs (including the moralization arcs)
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
			}
		}
		
		/**
		 * Same of {@link #onBeforePropagate(IInferenceAlgorithm)} (i.e., restore to
		 * backup before moralization arcs were created)
		 */
		@Override
		public void onBeforeReset(IInferenceAlgorithm algorithm) {
			this.onBeforePropagate(algorithm);
		}
		
		/**
		 * Same of {@link #onAfterRun(IInferenceAlgorithm)} (i.e., re-create backup and
		 * add moralization arcs again)
		 */
		@Override
		public void onAfterReset(IInferenceAlgorithm algorithm) {
			this.onAfterRun(algorithm);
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
	 * @param net
	 * 
	 * @return a set of moralization arcs (arcs that connects unconnected parents of
	 *         common child), without actually inserting them to the network.
	 * 
	 * @see #addMoralizationArcsToNet(Collection, Network)
	 * @see #FILL_EDGE_STRENGTH_LISTENER
	 */
	public Collection<Edge> buildMoralizationArcs(Network net) {

		if (net == null) {
			return Collections.emptySet();
		}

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

		return moralizationArcs;
	}

	/**
	 * Actually add a moralization arc to the specified net.
	 * 
	 * @param moralizationArcs
	 * @param net
	 * 
	 * @see #buildMoralizationArcs(Network)
	 * @see #FILL_EDGE_STRENGTH_LISTENER
	 */
	public void addMoralizationArcsToNet(Collection<Edge> moralizationArcs, Graph net) {
		if (moralizationArcs == null || net == null) {
			return;
		}
		for (Edge edge : moralizationArcs) {
			try {
				net.addEdge(edge);
				Debug.println(getClass(), "Added moralization arc: " + edge);
			} catch (Exception e) {
				throw new UnsupportedOperationException("Could not add moralization arc: " + edge, e);
			}
			// indicate that the strength of moral arcs are 0 by default
			this.setStrength(edge, 0f);
		}

		Debug.println(getClass(), "Moralized parents before calculating arc strength. Net hash = " + net.hashCode());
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
		// TODO make sure the wrapped algorithm runs/propagates on original net structure, not the one after moralization
		wrappedObject.run();
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
	}

	public String getName() {
		return LPEText.get("entropyArcExplanationName", wrappedObject.getName());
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

	/**
	 * Calculates the probabilities, then the strength of each arc.
	 * 
	 * @throws ImpossibleEvidenceException if there is no answer for the findings, such as when they can't all be true. Then no
	 *                                     arc has a strength, the nodes have their probabilities without findings, and the
	 *                                     findings stay.
	 */
	public void propagate() {
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onBeforePropagate(this);
		}
		wrappedObject.propagate();
		try {
			// this algorithm isn't a junction tree algorithm, so its caller can't ask that (#4239)
			JunctionTreeAlgorithm.checkEvidence(wrappedObject);
		} catch (ImpossibleEvidenceException e) {
			clearStrength(); // the ones from before belong to other findings
			checkWithoutAddedArcs();
			throw e;
		}
		for (IInferenceAlgorithmListener listener : getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
	}

	/** Passes it on to the wrapped algorithm: that one may have changed the network when it compiled. */
	@Override
	public void returnToEditing() {
		if (wrappedObject != null) {
			wrappedObject.returnToEditing();
		}
	}

	/**
	 * The arcs between parents, which the listeners add for the strengths, change the tables of their children. The check
	 * reads these tables to tell "impossible" from "too improbable", so this asks again on a copy without the arcs (#4239).
	 * 
	 * @throws ImpossibleEvidenceException if the copy has no answer for the states that were found
	 */
	private void checkWithoutAddedArcs() {
		if (getNetBackup() == null) {
			return;
		}
		ProbabilisticNetwork copy = new ProbabilisticNetworkClone(getNetBackup());
		JunctionTreeAlgorithm onCopy = new JunctionTreeAlgorithm(copy);
		onCopy.run();
		for (Node node : getNetwork().getNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasEvidence() && !((TreeVariable) node).hasLikelihood()
					&& copy.getNode(node.getName()) != null) {
				TreeVariable found = (TreeVariable) node;
				((TreeVariable) copy.getNode(node.getName())).addFinding(found.getEvidence(), found.isNegativeFinding());
			}
		}
		onCopy.propagate();
		JunctionTreeAlgorithm.checkEvidence(onCopy);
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

	/** @return the answer of the algorithm that gets the evidence (#4289) */
	@Override
	public boolean takesNewProbabilities() {
		return wrappedObject.takesNewProbabilities();
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public float[] getNewProbabilities(INode node) {
		return wrappedObject.getNewProbabilities(node);
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public boolean propagationChangesNetwork() {
		return wrappedObject.propagationChangesNetwork();
	}

	/** Passes it on to the algorithm that gets the evidence (#4294). */
	@Override
	public void evidenceRemoved(INode node) {
		wrappedObject.evidenceRemoved(node);
	}
}
