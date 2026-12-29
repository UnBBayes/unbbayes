package unbbayes.prs.bn.inference.extension.edge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.exception.InvalidParentException;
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
	private ProbabilisticNetwork netBackup = null;
	
	private float strengthThreshold = DEFAULT_STRENGTH_THRESHOLD;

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
			Debug.println(AbstractEdgeStrengthAlgorithm.class,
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
			Debug.println(AbstractEdgeStrengthAlgorithm.class,
					"Failed to get strength of arc " + edge + " from net " + net, e);
		}

		return null;
	}
	
	@Override
	public Float getStrengthNormalized(Edge edge) {

		try {
			// extract map
			Map<Edge, Float> map = getAllStrength();
			if (map == null) {
				// nothing was found
				return null;
			}

			// get the smallest and the largest strength
			float smallest = Float.POSITIVE_INFINITY;
			float largest = Float.NEGATIVE_INFINITY;
			for (Float value : map.values()) {
				if (value == null || value.isNaN()) {
					continue;
				}
				if (value.floatValue() > largest) {
					largest = value.floatValue();
				}
				if (value.floatValue() < smallest) {
					smallest = value.floatValue();
				}
			}

			// extract the absolute strength
			Float strength = map.get(edge);

			// normalize
			if (strength != null && Float.isFinite(smallest)
					&& Float.isFinite(largest) && largest != smallest) {
				// normal = "distance from smallest" / "largest total distance"
				return (strength - smallest) / (largest - smallest);
			}

			// or else just return the value as-is
			return strength;

		} catch (Exception e) {
			Debug.println(AbstractEdgeStrengthAlgorithm.class,
					"Failed to get normalized strength of arc " + edge
							+ " from net " + net,
					e);
		}

		return null;
	}

	@SuppressWarnings("unchecked")
	public Map<Edge, Float> getAllStrength() {
		try {
			// return a copy of the map (do not allow changes to original map)
			return new HashMap<>(
					(Map<Edge, Float>) getNetwork().getProperty(EDGE_TO_STRENGTH_MAP_PROPERTY_NAME));
		} catch (Exception e) {
			Debug.println(getClass(), "Could not read the property " + EDGE_TO_STRENGTH_MAP_PROPERTY_NAME
					+ " from network " + getNetwork()
					//, e
					);
		}
		return Collections.emptyMap();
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
			Debug.println(AbstractEdgeStrengthAlgorithm.class,
					"Failed to clear strength metrics of arcs of net " + net, e);
		}
	}

	/**
	 * If null or empty, the evidence or last state or "true/yes" state will be
	 * used.
	 */
	public Map<INode, Integer> getMainStates() {
		Graph net = getNetwork();
		if (net != null) {
			if (mainStates == null) {
				// initialize the map
				mainStates = new HashMap<INode, Integer>();
			}
			if (mainStates.isEmpty()) {
				try {
					// iterate on all nodes to fill the map
					for (Node node : net.getNodes()) {
						// initialize with the last state by default
						int stateToUse = node.getStatesSize() - 1;
						// find the "true" state.
						for (int stateIndex = 0; stateIndex < node.getStatesSize(); stateIndex++) {
							String state = node.getStateAt(stateIndex);
							if (state.equalsIgnoreCase("true") || state.equalsIgnoreCase("yes")) {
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
			} // end of if mainStates == null

			// force main state to be the evidence, if present
			for (Node node : net.getNodes()) {
				// check if node has evidence
				if (node instanceof TreeVariable) {
					int evidence = ((TreeVariable) node).getEvidence();
					if (evidence >= 0) {
						// if node has evidence, use it
						mainStates.put(node, evidence);
					} // use old value if no evidence was found
				}
			}
		} // end of if net != null

		return mainStates;
	}

	/**
	 * If set to null, {@link #getMainStates()} will use the last state or "true"
	 * state.
	 */
	public void setMainStates(Map<INode, Integer> mainStates) {
		this.mainStates = mainStates;
	}

	/**
	 * Creates a clone of the network and set it as the backup.
	 * 
	 * @param original  network to backup
	 * @param overwrite : if true, existing backups will be overwritten. If false,
	 *                  existing backups will be kept
	 * 
	 * @see #restoreNetBackup()
	 * @see #getNetBackup()
	 */
	public synchronized void backupAndCloneNet(ProbabilisticNetwork original, boolean overwrite) {

		if (original == null) {
			Debug.println(getClass(), "Cannot backup a null network...");
			return;
		}

		if (!overwrite && getNetBackup() != null) {
			Debug.println(getClass(), "Backup is already set.");
			return;
		}

		Debug.println(getClass(), "Creating net backup.");

		// clone the original network
		ProbabilisticNetworkClone clonedNet = new ProbabilisticNetworkClone((ProbabilisticNetwork) original);

		// backup the clone instead
		setNetBackup(clonedNet);
		// algorithm shall still use the original
		this.setNetwork(original);

		// mediator shall also use the clone
//		INetworkMediator mediator = getMediator();
//		if (mediator != null) {
//
//			Debug.println(getClass(), "Using a cloned network in mediator. Hash = " + clonedNet.hashCode());
//			if (mediator instanceof NetworkController) {
//				((NetworkController) mediator).setNetwork(clonedNet);
//			}
//
//			// also make sure the GUI starts using the clone
//			mediator.getScreen().getGraphPane().setGraph(clonedNet);
//
//			// repaint GUI
//			mediator.getScreen().getGraphPane().resetGraph();
//			mediator.getScreen().getGraphPane().update();
//			mediator.getScreen().getGraphPane().repaint();
//			mediator.getScreen().getGraphPane().resizeAllToFitText();
//		}
	}

	/**
	 * Reverts the effect of {@link #backupAndCloneNet(Graph)}. Backups will be
	 * released/cleared if boolean argument is set.
	 */
	public synchronized void restoreNetBackup(boolean delete) {

		ProbabilisticNetwork backup = getNetBackup();
		if (backup == null) {
			Debug.println(getClass(), "Could not restore to backup. Backup is not set.");
			return;
		}

		// extract the net that is currently used
		Network currentNet = (Network) getNetwork();

		Debug.println(getClass(), "Restoring to backup.");

		restoreInto(currentNet, backup);

		// update mediator & notify GUI
		INetworkMediator mediator = getMediator();
		if (mediator != null) {

			Debug.println(getClass(), "Restoring mediator's net to backup.");

//			if (mediator instanceof NetworkController) {
//				((NetworkController) mediator).setNetwork(backup);
//			}
//
//			// also make sure the net in GUI is restored to backup
//			mediator.getScreen().getGraphPane().setGraph(backup);

			// repaint GUI
			mediator.getScreen().getGraphPane().resetGraph();
			mediator.getScreen().getGraphPane().update();
			mediator.getScreen().getGraphPane().repaint();
			mediator.getScreen().getGraphPane().resizeAllToFitText();
		}

		// clear caches and mappings
		clearStrength();
//		getMainStates().clear();

		// clear backup
		if (delete) {
			setNetBackup(null);
		}
	}

	/**
	 * Gives a copy of the network the arcs and tables from before this algorithm changed them (#2991). Nothing else changes,
	 * neither in the copy nor here. Does nothing if there is no backup.
	 * @param copy with nodes of the same names and states
	 */
	public synchronized void restoreCopy(Network copy) {
		if (getNetBackup() != null) {
			restoreInto(copy, getNetBackup());
		}
	}

	private static void restoreInto(Network network, ProbabilisticNetwork backup) {
		for (Edge edge : new ArrayList<Edge>(network.getEdges())) {
			network.removeEdge(edge);
		}
		for (Edge edge : backup.getEdges()) {
			Node origin = network.getNode(edge.getOriginNode().getName());
			Node destination = network.getNode(edge.getDestinationNode().getName());
			if (origin == null || destination == null) {
				continue; // a node that was added for uncertain evidence and is gone
			}
			try {
				network.addEdge(new Edge(origin, destination));
			} catch (InvalidParentException e) {
				throw new RuntimeException("Could not restore backup edge " + edge, e);
			}
		}
		for (Node node : network.getNodes()) {
			if (node instanceof ProbabilisticNode && backup.getNode(node.getName()) != null) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				PotentialTable backupTable = ((ProbabilisticNode) backup.getNode(node.getName())).getProbabilityFunction();
				for (int cell = 0; cell < backupTable.tableSize(); cell++) {
					// the arcs may have been added in another order
					table.setValue(table.translateTableIndex(backupTable, cell), backupTable.getValue(cell));
				}
			}
		}
	}

	/**
	 * @return a backup of network that is set at the last call to
	 *         {@link #backupAndCloneNet(Graph)}
	 */
	protected synchronized ProbabilisticNetwork getNetBackup() {
		return netBackup;
	}

	/**
	 * @param netBackup : a backup of network that is set at the last call to
	 *                  {@link #backupAndCloneNet(Graph)}
	 */
	protected synchronized void setNetBackup(ProbabilisticNetwork netBackup) {
		this.netBackup = netBackup;
	}

	@Override
	public float getStrengthThreshold() {
		return strengthThreshold;
	}

	@Override
	public void setStrengthThreshold(float strengthThreshold) {
		this.strengthThreshold = strengthThreshold;
	}

	/**
	 * This class represents a clone of a {@link ProbabilisticNetwork}, only in the
	 * context of the {@link AbstractEdgeStrengthAlgorithm} context (i.e. it only
	 * clones attributes necessary for the correct functionality of
	 * {@link AbstractEdgeStrengthAlgorithm}).
	 * 
	 * @author cardialfly
	 */
	public class ProbabilisticNetworkClone extends ProbabilisticNetwork {

		private static final long serialVersionUID = 1632420750182358271L;

		private final ProbabilisticNetwork originalNet;

		/**
		 * Instantiates a clone of a {@link ProbabilisticNetwork}
		 * 
		 * @param originalNet : net to be cloned
		 */
		public ProbabilisticNetworkClone(ProbabilisticNetwork originalNet) {
			super(originalNet.getName());
			this.originalNet = originalNet;
			setCreateLog(originalNet.isCreateLog());
			LearnedFromFile.setText(this, LearnedFromFile.textOf(originalNet)); // its numbers still come from the file (#3408)
			
			// also clone the builder of Junction tree, so that the junction trees generated
			// from the clone are also instances of the same class
			// (useful when JT is customized for some purpose)
			this.setJunctionTreeBuilder(originalNet.getJunctionTreeBuilder());

			// for the purpose of edge strength algorithm,
			// we don't need to clone a junction tree.
			// So, just add a reference to the original object,
			// simply to avoid some NullPointerException
			this.setJunctionTree(originalNet.getJunctionTree());

			// copy nodes
			for (Node node : originalNet.getNodes()) {
				if (!(node instanceof ProbabilisticNode)) {
					// ignore unknown nodes
					Debug.println(getClass(), node + " is not a ProbabilisticNode and will not be copied.");
					continue;
				}
				// ProbabilisticNode has a clone() method, but it keeps parents and children
				// pointing to old nodes (which may cause future problems)
				// so, use basicClone, which does not clone references
				ProbabilisticNode newNode = ((ProbabilisticNode) node).basicClone();
				// make sure the position is also cloned
				newNode.setPosition(node.getPosition().getX(), node.getPosition().getY());
				if (newNode.getProbabilityFunction().getVariablesSize() <= 0) {
					newNode.getProbabilityFunction().addVariable(newNode);
				}
				this.addNode(newNode);

				// for edge strength, a junction tree is not required to be cloned.
				// So just create references to original junction tree objects
				// simply to avoid a NullPointerException
				newNode.setAssociatedClique(((ProbabilisticNode) node).getAssociatedClique());
				
				// this is just to make sure the marginals match with clique potentials
				if (newNode.getAssociatedClique() != null) {
					newNode.updateMarginal();
					newNode.copyMarginal();
				}
			}

			// copy edges, but accordingly to CPT
			for (Node node : originalNet.getNodes()) {
				if (!(node instanceof ProbabilisticNode)) {
					// ignore unknown nodes
					Debug.println(getClass(), node + " is not a ProbabilisticNode and will not be copied.");
					continue;
				}
				ProbabilisticNode oldNode = (ProbabilisticNode) node;
				ProbabilisticNode newNode = ((ProbabilisticNode) this.getNode(oldNode.getName()));
				// variable at index 0 was supposedly handled already (it's the node itself, so
				// we don't have to handle it again), so handle other nodes (which are parents)
				for (int i = 1, varSize = oldNode.getProbabilityFunction().getVariablesSize(); i < varSize; i++) {
					Node newParent = this.getNode(oldNode.getProbabilityFunction().getVariableAt(i).getName());
					Edge newEdge = new Edge(newParent, newNode);
					try {
						this.addEdge(newEdge);
					} catch (InvalidParentException e) {
						throw new RuntimeException(
								"Could not clone edge from " + oldNode.getProbabilityFunction().getVariableAt(i)
										+ " to " + oldNode + " of network " + originalNet,
								e);
					}
				}

			}

			// copy cpt
			for (Node node : originalNet.getNodes()) {
				if (node instanceof ProbabilisticNode) {
					PotentialTable oldCPT = ((ProbabilisticNode) node).getProbabilityFunction();
					PotentialTable newCPT = ((ProbabilisticNode) this.getNode(node.getName())).getProbabilityFunction();
					// CAUTION: the following will throw
					// ArrayIndexOutouBoundException when oldCPT and newCPT have different sizes.
					newCPT.setValues(oldCPT.getValues()); // they supposedly have same size.
				}
			}


		}

		/**
		 * @return the network which was used as the basis for this cloned network
		 */
		public ProbabilisticNetwork getOriginalNet() {
			return originalNet;
		}

		/*
		 * (non-Javadoc)
		 * 
		 * @see java.lang.Object#equals(java.lang.Object)
		 */
		public boolean equals(Object obj) {
			if (super.equals(obj)) {
				return true;
			}
			if (this.getOriginalNet().equals(obj)) {
				return true;
			}
			if (obj instanceof ProbabilisticNetworkClone) {
				ProbabilisticNetworkClone probabilisticNetworkClone = (ProbabilisticNetworkClone) obj;
				return this.getOriginalNet().equals(probabilisticNetworkClone.getOriginalNet());
			}
			return false;
		}
	}

}
