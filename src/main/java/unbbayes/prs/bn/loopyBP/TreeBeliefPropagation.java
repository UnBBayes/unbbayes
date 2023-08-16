package unbbayes.prs.bn.loopyBP;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * Implementation of classic belief propagation for tree structures (non-loopy
 * BN).
 * 
 * @author Shou Matsumoto
 * 
 * @see SimpleLoopyBeliefPropagation
 */
public class TreeBeliefPropagation implements IInferenceAlgorithm {

	private Graph graph;

	private List<IInferenceAlgorithmListener> listeners;

	private INetworkMediator mediator;

	/**
	 * Default constructor
	 */
	public TreeBeliefPropagation() {
		// Nothing to initialize (most attributes are lazy-loaded/initialized)
	}

	@Override
	public void setNetwork(Graph g) throws IllegalArgumentException {
		this.setGraph(g);

	}

	@Override
	public Graph getNetwork() {
		return graph;
	}

	/**
	 * likelihood(node) = PRODUCT_child[lambda(child, node)]
	 * 
	 * @param node
	 *            : node to calculate the likelihood vector -- sometimes
	 *            referred as lambda(node).
	 * 
	 * @return likelihood vector -- its size is equal to the number of possible
	 *         states.
	 * 
	 * @see #calculateBelief(TreeVariable)
	 */
	public float[] calculateLikelihoodVector(TreeVariable node) {

		if (node == null) {
			Debug.println(getClass(),
					"Cannot calculate likelihood of null node. Returning null/empty likelihood...");
			return new float[0];
		}

		// the likelihood vector to return
		float[] likelihood = new float[node.getStatesSize()];
		// initialize with identity of multiplication (i.e., 1)
		Arrays.fill(likelihood, 1f);

		// collect the lambda message from children
		for (INode child : node.getChildNodes()) {
			if (!(child instanceof TreeVariable)) {
				continue;
			}

			// get the lambda message
			float[] currentLambda = updateLambda((TreeVariable) child, node);
			if (currentLambda.length != likelihood.length) {
				throw new UnsupportedOperationException(
						"The size of the lambda messages arriving to node '"
								+ node + "' should be its state size = "
								+ likelihood.length);
			}

			// multiply the lambda message
			for (int state = 0; state < likelihood.length; state++) {
				likelihood[state] *= currentLambda[state];
			}

		}

		return likelihood;
	}

	/**
	 * prior(node) = SUM_p[P(node|p)*PRODUCT_q[pi(q,node)]]
	 * 
	 * @param node
	 *            : node to calculate the prior probability vector -- sometimes
	 *            referred as pi(node).
	 * 
	 * @return likelihood vector -- its size is equal to the number of possible
	 *         states.
	 * 
	 * @see #calculateBelief(TreeVariable)
	 */
	public float[] calculatePriorVector(TreeVariable node) {

		if (!(node instanceof ProbabilisticNode)) {
			Debug.println(getClass(), "Non-probabilistic node '" + node
					+ "' was provided to prior vector. Returning empty prior vector...");
			return new float[0];
		}

		// extract the Conditional Probability Table of node given its parents
		PotentialTable cpt = ((ProbabilisticNode) node)
				.getProbabilityFunction();
		if (cpt == null || cpt.tableSize() <= 0) {
//			throw new IllegalArgumentException("No valid CPT found for node: " + node);
			Debug.println(getClass(), "No valid CPT found for node '" + node
					+ "'. Returning empty prior...");
			return new float[0];
		}

		// the array to return
		float[] prior = new float[node.getStatesSize()];

		// calculate dot product (sum of products)
		// initialize with identity of sum
		Arrays.fill(prior, 0f);
		
		for (Node parent : node.getParents()) {
			
			// obtain the pi message from parent to this node
			float[] pi = updatePi((TreeVariable) parent, node);
			
			
		}

		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * belief(node) = NORMALIZE[ likelihood(node) * prior(node) ]
	 * 
	 * @param node
	 *            : node to calculate the marginal probability (current belief).
	 * 
	 * @return likelihood vector -- its size is equal to the number of possible
	 *         states.
	 * 
	 * @see #calculatePriorVector(TreeVariable)
	 * @see #calculateLikelihoodVector(TreeVariable)
	 */
	public float[] calculateBelief(TreeVariable node) {
		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * lambda(child, parent) = SUM[likelihood(child) * SUM_s[ P(child|parent,q)
	 * * PROD_q[pi(q, child)] ] ]
	 * 
	 * ...with q != parent; s := states of parent
	 * 
	 * @param child
	 *            : origin of the message
	 * @param parent
	 *            : destination of the message
	 * 
	 * @return The lambda message that is propagated from a child node to the
	 *         parent node.
	 */
	public float[] updateLambda(TreeVariable child, TreeVariable parent) {
		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * <pre>
	 * pi(parent, child) = NORMALIZE[belief(parent) / lambda(child, parent)]
	 * </pre>
	 * <p>
	 * Zero divided by zero is defined as zero in this case.
	 * </p>
	 * 
	 * @param parent
	 *            : origin of the message
	 * @param child
	 *            : destination of the message
	 * 
	 * @return The pi message that is propagated from a parent node to its
	 *         child.
	 */
	public float[] updatePi(TreeVariable parent, TreeVariable child) {
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void run() throws IllegalStateException {

		// set up nodes that fulfill boundary conditions
		reset();

		// propagate messages to initialize the likelihood arrays
		propagate();

	}

	/**
	 * <p>
	 * Initialize nodes satisfying boundary conditions: based on prior
	 * probabilities of root nodes, initialize the lambda values, pi values, and
	 * the likelihood vectors.
	 * </p>
	 * 
	 * <p>
	 * This is separate from {@link #reset()} because subclasses may implement
	 * {@link #reset()} with cached values instead.
	 * </p>
	 * 
	 * <p>
	 * The Boundary Conditions are:
	 * </p>
	 * 
	 * <ul>
	 * 
	 * <li>Root nodes: If X is a node with no parents, we set the value equal to
	 * the prior probabilities of P(x).</li>
	 * 
	 * <li>Anticipatory nodes: If X is a childless node that has not been
	 * instantiated, we set the value as a vector of all 1's.</li>
	 * 
	 * </ul>
	 * 
	 * Steps:
	 * 
	 * <pre>
	 * 1. Set all lambda (likelihood vector) to unit vectors: [1,1,1,...,1]
	 * 2. Set pi (prior vector) of root nodes to its CPT.
	 * 3. Set belief of root nodes to pi.
	 * 4. Propagate pi message down (from root to leaves).
	 * </pre>
	 * 
	 */
	public void initialize() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void propagate() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void reset() {
		// set up nodes that fulfill boundary conditions
		this.initialize();
		// subclasses may extend this method with caching mechanism instead.
	}

	@Override
	public String getName() {
		return "Ordinary Belief Propagation";
	}

	@Override
	public String getDescription() {
		return "Classic belief propagation in tree structure.";
	}

	@Override
	public void addInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		getListeners().add(listener);
	}

	@Override
	public void removeInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		if (listener == null) {
			getListeners().clear();
		} else {
			getListeners().remove(listener);
		}
	}

	@Override
	public void setMediator(INetworkMediator mediator) {
		this.mediator = mediator;
	}

	@Override
	public INetworkMediator getMediator() {
		return mediator;
	}

	/**
	 * @return the graph
	 */
	public Graph getGraph() {
		return graph;
	}

	/**
	 * @param graph
	 *            the graph to set
	 */
	public void setGraph(Graph graph) {
		this.graph = graph;
	}

	/**
	 * @return the listeners
	 */
	public synchronized List<IInferenceAlgorithmListener> getListeners() {
		if (listeners == null) {
			listeners = new ArrayList<>();
		}
		return listeners;
	}

	/**
	 * @param listeners
	 *            the listeners to set
	 */
	public synchronized void setListeners(
			List<IInferenceAlgorithmListener> listeners) {
		this.listeners = listeners;
	}

}
