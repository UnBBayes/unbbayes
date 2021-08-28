package unbbayes.util.random;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Random;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.builder.IProbabilisticNetworkBuilder;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * Default implementation of {@link IRandomNetworkGenerator} which generates
 * random {@link ProbabilisticNetwork} with the specified size (number of nodes)
 * and treewidth (parents per node). CPTs will also be randomly generated and
 * normalized with {@link #setNormalizationFunction(ITableFunction)}. The name
 * of nodes are NodeX (with X being an integer starting from 0). The name of the
 * states are 0, 1, 2, 3, .... Strict ordering of parents is imposed (i.e.,
 * NodeX can be parent of NodeY only when X < Y).
 * 
 * @author Shou Matsumoto
 */
public class RandomNetworkGenerator implements IRandomNetworkGenerator {

	private ITableFunction normalizationFunction = null;

	private Random rand = new Random();

	private int numNodes = 30;

	private int minNumStates = 2;

	private int maxNumStates = 3;

	private int maxTreeWidth = 5;

	private IProbabilisticNetworkBuilder networkBuilder;

	/**
	 * Default constructor is not public. Use {@link #getInstance()} instead. It
	 * is protected to allow easy extension and inheritance.
	 */
	protected RandomNetworkGenerator() {
	}

	/**
	 * Default static constructor method with default arguments.
	 * 
	 * @return a new instance of {@link RandomNetworkGenerator} with default
	 *         parameters:
	 *         <ul>
	 *         <li>number of variables = 30,</li>
	 *         <li>number of states = 2 to 3,</li>
	 *         <li>treewidth = 5,</li>
	 *         <li>seed = current time,</li>
	 *         <li>{@link IProbabilisticNetworkBuilder} =
	 *         {@link DefaultProbabilisticNetworkBuilder}.</li>
	 *         </ul>
	 * 
	 * @see #getNumNodes()
	 * @see #getMaxTreeWidth()
	 * @see #getRandomSeed()
	 * @see #getNetworkBuilder()
	 * @see #getInstance(int, int)
	 * @see #getInstance(int, int, long, IProbabilisticNetworkBuilder)
	 */
	public static IRandomNetworkGenerator getInstance() {
		return RandomNetworkGenerator.getInstance(30, 5);
	}

	/**
	 * This is equivalent to
	 * {@link #getInstance(int, int, long, IProbabilisticNetworkBuilder)} with
	 * {@link System#currentTimeMillis()} as the random seed and null for the
	 * {@link IProbabilisticNetworkBuilder}. Nodes will have 2 to 3 states.
	 * 
	 * @param numNodes
	 *            : number of nodes to create in the network
	 * @param maxTreeWidth
	 *            : maximum number of parents per node.
	 * 
	 * @return a new instance of {@link RandomNetworkGenerator} with the
	 *         specified parameters.
	 * 
	 * @see #setNumNodes(int)
	 * @see #setMaxTreeWidth(int)
	 * @see #setRandomSeed(long)
	 * @see #setNetworkBuilder(IProbabilisticNetworkBuilder)
	 */
	public static IRandomNetworkGenerator getInstance(int numNodes,
			int maxTreeWidth) {
		return RandomNetworkGenerator.getInstance(numNodes, 2, 3, maxTreeWidth,
				new Random(System.currentTimeMillis()), null);
	}

	/**
	 * @param numNodes
	 *            : number of nodes to create in the network
	 * @param minNumStates
	 *            : minimum number of states in the nodes.
	 * @param maxNumStates
	 *            : maximum number of states in the nodes.
	 * @param maxTreeWidth
	 *            : maximum number of parents per node.
	 * @param random
	 *            : random number generator (for reproducibility).
	 * @param builder
	 *            : the builder to instantiate empty instances of
	 *            {@link ProbabilisticNetwork}. If set to null, a default
	 *            builder will be used.
	 * 
	 * @return a new instance of {@link RandomNetworkGenerator} with the
	 *         specified parameters.
	 * 
	 * @see #setNumNodes(int)
	 * @see #setMaxTreeWidth(int)
	 * @see #setRandomSeed(long)
	 * @see #setNetworkBuilder(IProbabilisticNetworkBuilder)
	 */
	public static IRandomNetworkGenerator getInstance(int numNodes,
			int minNumStates, int maxNumStates, int maxTreeWidth, Random random,
			IProbabilisticNetworkBuilder builder) {
		RandomNetworkGenerator ret = new RandomNetworkGenerator();
		ret.setNumNodes(numNodes);
		ret.setMaxTreeWidth(maxTreeWidth);
		ret.setRandom(random);
		ret.setNetworkBuilder(builder);
		ret.setMinNumStates(minNumStates);
		ret.setMaxNumStates(maxNumStates);
		return ret;
	}

	/**
	 * The name of generated nodes are NodeX (with X being an integer starting
	 * from 0). The name of the states are 0, 1, 2, 3, .... Strict ordering of
	 * parents is imposed (i.e., NodeX can be parent of NodeY only when X < Y).
	 */
	@Override
	public Graph generateRandomNet() {

		// extract/initialize the parameters and utility objects

		// the default random number generator
		Random rand = getRandom();

		// the object responsible for instantiating the network and nodes
		IProbabilisticNetworkBuilder builder = getNetworkBuilder();

		// The object that will normalize values within randomly-generated CPTs.
		ITableFunction cptNormalizer = getNormalizationFunction();

		// instantiate the network
		ProbabilisticNetwork net = builder.buildNetwork(
				getClass().getSimpleName() + System.currentTimeMillis());

		// the number of nodes to create
		int totalNodes = getNumNodes();
		if (totalNodes <= 0) {
			// just return the network with no nodes.
			return net;
		}

		// limit the number of parents to this value
		int treeWidth = getMaxTreeWidth();

		// min/max number of states to generate for each node
		int minStates = getMinNumStates();
		int maxStates = getMaxNumStates();
		if (minStates < 1) {
			throw new IllegalArgumentException(
					"Invalid minimum number of states: " + minStates);
		}
		if (maxStates < minStates) {
			throw new IllegalArgumentException(
					"Maximum number of states must be larger than minimum. Min was "
							+ minStates + ", max was " + maxStates);
		}

		// create the nodes only
		// (arcs will be created after all nodes are ready)
		for (int currentNodeIndex = 0; currentNodeIndex < totalNodes; currentNodeIndex++) {

			// instantiate the node
			ProbabilisticNode node = (ProbabilisticNode) builder
					.getProbabilisticNodeBuilder().buildNode();
			node.setName("Node" + currentNodeIndex);

			// just to make sure the builder didn't create unnecessary states
			while (node.getStatesSize() > maxStates) {
				node.removeLastState();
			}

			// generate this number of states
			int numStatesToCreate = minStates
					// append more states randomly until we reach the max
					+ rand.nextInt(maxStates - minStates
					// nextInt is exclusive on the bound, so +1
							+ 1);

			// Append more states if it's not enough.
			// Also rename existing states to make them standard
			for (int currentStateIndex = 0; currentStateIndex < numStatesToCreate; currentStateIndex++) {
				if (currentStateIndex < node.getStatesSize()) {
					// State is already there. Set to standard name.
					node.setStateAt(Integer.toString(currentStateIndex),
							currentStateIndex);
				} else {
					// create new state if current index is out of bound
					node.appendState(Integer.toString(currentStateIndex));
				}
			}

			// initialize the CPT
			PotentialTable cpt = node.getProbabilityFunction();
			if (cpt.getVariableIndex(node) < 0) {
				// the node itself must e at index 0 in the CPT
				if (cpt.getVariablesSize() < 1) {
					// CPT is empty. Just add variable at index 0
					cpt.addVariable(node);
				} else {
					// replace what's currently at index 0
					cpt.setVariableAt(0, node);
				}
			}

			// add node to network
			net.addNode(node);

			Debug.println(getClass(), "Created node " + node + " with "
					+ node.getStatesSize() + " states.");

		} // end of loop that creates all nodes

		// Create the arcs.
		// Strict variable ordering is imposed
		// (i.e., NodeX can be parent of NodeY if X < Y).
		for (int currentNodeIndex = 0; currentNodeIndex < totalNodes; currentNodeIndex++) {

			// pick the node at current index
			// (it will become a child node)
			ProbabilisticNode child = (ProbabilisticNode) net
					.getNodeAt(currentNodeIndex);

			// decide the number of parents to connect
			int numParents = Math.min(
					// number of parents is limited by treeWidth
					rand.nextInt(treeWidth
							// add 1 because Random#nextInt does not
							// include the upper bound
							+ 1),
					// Strict variable ordering is imposed
					// (NodeX can be parent of NodeY if X < Y).
					currentNodeIndex);

			// Retrieve the candidates for parent.
			// Use a new ArrayList to ensure we won't change the original list
			// (we never know when subclasses are implementing subList with
			// references to the original)
			List<Node> parentCandidates = new ArrayList<>(
					// Strict variable ordering applies,
					// so parents can only be nodes at smaller indexes
					net.getNodes().subList(0, currentNodeIndex));

			if (parentCandidates.size() < numParents) {
				// some thread might have changed the list of parents or
				// numParents in the middle of current operation...
				throw new ConcurrentModificationException("Attempted to create "
						+ numParents + " parents for " + child
						+ ", but there were only " + parentCandidates.size()
						+ " possible parents for this node, given strict variable ordering.");
			}

			// Randomly pick the parents for current child.
			for (int sampleIndex = 0; sampleIndex < numParents; sampleIndex++) {

				// pull a parent at random index (no substitution)
				Node selectedParent = parentCandidates
						.remove(rand.nextInt(parentCandidates.size()));

				try {
					// Create the arc.
					// This should automatically update Node#getParents(),
					// Node#getChildren() and the CPT
					net.addEdge(new Edge(selectedParent, child));
				} catch (InvalidParentException e) {
					throw new UnsupportedOperationException(
							"Could not add arc from " + selectedParent
									+ " to child " + child,
							e);
				}

				Debug.println(getClass(), "Added parent " + selectedParent
						+ " to child " + child);

			} // end of random pickup of parent nodes

			// Randomly populate the CPT
			PotentialTable table = child.getProbabilityFunction();

			// just add random values to cell in table
			// and normalize them later so that they look like
			// conditional probabilities
			for (int cell = 0; cell < table.tableSize(); cell++) {
				table.setValue(cell, rand.nextFloat());
			}

			// Normalize it, so that columns sum up to 1.
			cptNormalizer.applyFunction(table);

		} // end of loop that creates arcs and populates CPT

		return net;
	}

	@Override
	public void setRandom(Random rand) {
		this.rand = rand;
	}

	/**
	 * @return the random number generator set with {@link #setRandom(Random)}
	 */
	public Random getRandom() {
		if (rand == null) {
			rand = new Random();
		}
		return this.rand;
	}

	/**
	 * @return the function to be used to normalize the automatically-generated
	 *         Conditional Probability Tables. If null, a
	 *         {@link NormalizeTableFunction} will be instantiated.
	 */
	public synchronized ITableFunction getNormalizationFunction() {
		if (normalizationFunction == null) {
			normalizationFunction = new NormalizeTableFunction();
		}
		return normalizationFunction;
	}

	/**
	 * @param normalizer
	 *            : the function to be used to normalize the
	 *            automatically-generated Conditional Probability Tables. If
	 *            null, a {@link NormalizeTableFunction} will be instantiated.
	 */
	public synchronized void setNormalizationFunction(
			ITableFunction normalizer) {
		this.normalizationFunction = normalizer;
	}

	/**
	 * @return the number of nodes to be created in the network.
	 */
	public int getNumNodes() {
		return numNodes;
	}

	/**
	 * @param numNodes
	 *            : the number of nodes to be created in the network.
	 */
	public void setNumNodes(int numNodes) {
		this.numNodes = numNodes;
	}

	/**
	 * @return the maximum number of parents per node.
	 */
	public int getMaxTreeWidth() {
		return maxTreeWidth;
	}

	/**
	 * @param treeWidth
	 *            : the maximum number of parents per node.
	 */
	public void setMaxTreeWidth(int treeWidth) {
		this.maxTreeWidth = treeWidth;
	}

	/**
	 * @return the builder that instantiates {@link ProbabilisticNetwork}. If
	 *         set to null, a new {@link DefaultProbabilisticNetworkBuilder}
	 *         will be instantiated.
	 * 
	 * @see #generateRandomNet()
	 */
	public synchronized IProbabilisticNetworkBuilder getNetworkBuilder() {
		if (networkBuilder == null) {
			networkBuilder = DefaultProbabilisticNetworkBuilder.newInstance();
		}
		return networkBuilder;
	}

	/**
	 * @param networkBuilder
	 *            : the builder that instantiates {@link ProbabilisticNetwork}.
	 *            If set to null, a new
	 *            {@link DefaultProbabilisticNetworkBuilder} will be
	 *            instantiated.
	 * 
	 * @see #generateRandomNet()
	 */
	public synchronized void setNetworkBuilder(
			IProbabilisticNetworkBuilder networkBuilder) {
		this.networkBuilder = networkBuilder;
	}

	/**
	 * @return the minimum number of states of nodes generated by this class.
	 */
	public int getMinNumStates() {
		return minNumStates;
	}

	/**
	 * @param minNumStates
	 *            : the minimum number of states of nodes generated by this
	 *            class.
	 */
	public void setMinNumStates(int minNumStates) {
		this.minNumStates = minNumStates;
	}

	/**
	 * @return the maximum number of states of nodes generated by this class.
	 */
	public int getMaxNumStates() {
		return maxNumStates;
	}

	/**
	 * @param maxNumStates
	 *            : the maximum number of states of nodes generated by this
	 *            class.
	 */
	public void setMaxNumStates(int maxNumStates) {
		this.maxNumStates = maxNumStates;
	}
}
