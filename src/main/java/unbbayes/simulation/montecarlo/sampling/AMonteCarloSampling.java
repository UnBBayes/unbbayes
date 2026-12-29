package unbbayes.simulation.montecarlo.sampling;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

/*
 * TODO : since unbbayes.evaluation package is using 
 * unbbayes.simulation.montecarlo.sampling package,
 * we could not refactor these classes as plugins yet (this
 * is because evaluation has no plugin support yet).
 */
public abstract class AMonteCarloSampling implements IMonteCarloSampling {
	
	
	/* LONG TASK BEGIN */

	private List<ILongTaskProgressObserver> observers = new ArrayList<ILongTaskProgressObserver>();
	
	public void registerObserver(ILongTaskProgressObserver observer) {
		observers.add(observer); 
	}

	public void removeObserver(ILongTaskProgressObserver observer) {
		observers.remove(observer); 
	}

	public void notityObservers(LongTaskProgressChangedEvent event) {
		for(ILongTaskProgressObserver observer: observers){
			observer.update(event); 
		}
	}
	
	protected int maxProgress = 100;
	
	public int getMaxProgress() {
		return maxProgress;
	}
	
	protected int currentProgress = 0;
	
	public int getCurrentProgress() {
		return currentProgress;
	}
	
	public int getPercentageDone() {
		return Math.round((float)currentProgress / maxProgress * 10000);
	}
	
	protected String currentProgressStatus = "";
	
	public String getCurrentProgressStatus() {
		return currentProgressStatus;
	}
	
	protected void updateProgress(int progress, String progressStatus) {
		currentProgress = progress;
		currentProgressStatus = progressStatus;
		// Avoid updating too much. Just update every third of one percent (maxProgress * 0.01/3)
		int step = (int)(maxProgress * 0.01/3);
		if (step > 0 && currentProgress % step == 0 && getPercentageDone() < 9800) {
			LongTaskProgressChangedEvent event = new LongTaskProgressChangedEvent(getCurrentProgressStatus(), getPercentageDone()); 
			notityObservers(event); 
		}
	}
	
	protected void updateProgress(int progress){
		updateProgress(progress, ""); 
	}
	
	/* LONG TASK END */
	
	/**
	 * Returns the generated sample matrix. The row represents the ith trial and the column 
	 * represents the jth node from the sampled order. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node in the ith trial.
	 * @return The generated sample matrix.
	 */
	public abstract byte[][] getSampledStatesMatrix();
	
	/**
	 * Returns the generated compact sample matrix. The row represents the ith sampled state set
	 * and the column represents the jth node from the sampled order. The value matrix[i][j] 
	 * represents the sampled state index (respecting the node's states order) for the 
	 * jth node in the ith sampled state set. To get the number of times the 
	 * ith set of states was sampled use <code>getStatesSetTimesSampled()</code>.
	 * @return The generated compact sample matrix.
	 */
	public abstract byte[][] getSampledStatesCompactMatrix();
	
	/**
	 * The number of times the ith set of states was sampled. 
	 * @return The number of times the ith set of states was sampled.
	 */
	public abstract int[] getStatesSetTimesSampled();
	
	/**
	 * Returns the generated sample map, with key = linear coord (representing the sates sampled) and 
	 * value = number of times this key was sampled.
	 * @return The generated sample map.
	 */
	public abstract Map<Integer,Integer> getSampledStatesMap();
	
	
	
	/**
	 * Generates the MC sample with the given size for the given probabilistic network.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @deprecated use {@link #start(ProbabilisticNetwork, int, long)} instead.
	 */
	public abstract void start(ProbabilisticNetwork pn , int nTrials);

	/**
	 * Generates the MC sample with the given size for the given probabilistic network.
	 * This is implemented as {@link #start(ProbabilisticNetwork, int)} for backward compatibility,
	 * but implementations shall implement this method, and set {@link #start(ProbabilisticNetwork, int)}
	 * to simply delegate to {@link #start(ProbabilisticNetwork, int, long)}.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param elapsedTimeMillis : the sampling process will stop after executing this amount of time
	 * in milliseconds.
	 */
	public void start(ProbabilisticNetwork pn , int nTrials, long elapsedTimeMillis) {
		this.start(pn, nTrials);
	}
	
	protected ProbabilisticNetwork pn;
	protected int nTrials;
	protected List<Node> samplingNodeOrderQueue;
	protected Map<Integer,Integer> sampledStatesMap;
	
	private long elapsedTimeMillis = Long.MAX_VALUE;

	/**
	 * Source of the uniform numbers used to pick sampled states in {@link #getState(double[])}.
	 * It is unseeded by default, so each run differs; use {@link #setRandom(Random)} with a
	 * seeded generator to make the sample reproducible (e.g. in tests, see #43).
	 */
	private Random random = new Random();

	/**
	 * @return the source of the uniform numbers used to pick sampled states.
	 * @see #setRandom(Random)
	 */
	public Random getRandom() {
		return random;
	}

	/**
	 * Sets the source of the uniform numbers used to pick sampled states. Passing a
	 * {@link Random} built with a fixed seed makes the generated sample reproducible,
	 * as long as the network and the number of trials are the same.
	 * @param random the generator to use; must not be null.
	 * @throws IllegalArgumentException if random is null.
	 */
	public void setRandom(Random random) {
		if (random == null) {
			throw new IllegalArgumentException("random must not be null");
		}
		this.random = random;
	}

	/**
	 * Return the order the nodes are in the sampled matrix.
	 * @return The order the nodes are in the sampled matrix.
	 */
	public List<Node> getSamplingNodeOrderQueue() {
		return samplingNodeOrderQueue;
	}

	protected byte[][] sampledStatesMatrix = null;
	protected int [] timesSampled = null;
	protected int[] factors;

	/**
	 * Creates the queue of the nodes that are going to be analyzed.
	 */
	protected void createSamplingOrderQueue() {
		// Keeps track of the nodes that have already been added to the queue (nodeAddedList[nodeIndex]=true). 
		boolean[] nodeAddedList = new boolean[pn.getNodeCount()];
		boolean allNodesInQueue = false; 
		
		initSamplingOrderQueue(nodeAddedList);		
		
//		//Note that when the nodes are evaluateds, the size of 
//		//samplingNodeOrderQueue grows. 
//		for(int i = 0; i < samplingNodeOrderQueue.size(); i++){
//			Node node = samplingNodeOrderQueue.get(i);
//			addToSamplingOrderQueue(node.getChildren(), nodeAddedList);			
//		}	
		
		while (!allNodesInQueue) {
			
			allNodesInQueue = true; 
			
			for(int i = 0 ; i < pn.getNodeCount(); i++){
				if(!nodeAddedList[i]) {
					Node node = pn.getNodeAt(i); 
					
					boolean allParentsInQueue = true; 
					
					for(Node parent: node.getParents()){
						
						for(int j = 0 ; j < pn.getNodeCount(); j++){
							Node testNode = pn.getNodeAt(j);
							if(parent.getName().equals(testNode.getName())){
								if(!nodeAddedList[j]){
									allParentsInQueue = false;
									break;
								}										
							}				
						}
						
						if (!allParentsInQueue) break; 
						
					}
					
					if (allParentsInQueue) {
						for(int j = 0 ; j < pn.getNodeCount(); j++){
							Node testNode = pn.getNodeAt(j);
							if(node.getName().equals(testNode.getName())){
								nodeAddedList[i]= true;					
								samplingNodeOrderQueue.add(node);									
							}				
						}
					} else {
						allNodesInQueue = false;
					}
				}
			} //for
		}
		
	}

	/**
	 * Checks that every node of the network fits in a sampled byte, i.e. has at most
	 * {@link IMonteCarloSampling#MAX_STATES} states. Call it before sampling, so that a network
	 * that cannot be sampled is rejected at once with a message naming the node, rather than
	 * failing (or wrapping states around) part way through (#73).
	 * @param pn the network to sample.
	 * @throws IllegalArgumentException if a node has more than {@link IMonteCarloSampling#MAX_STATES} states.
	 */
	protected void checkStatesFitInByte(ProbabilisticNetwork pn) {
		for (int i = 0; i < pn.getNodeCount(); i++) {
			Node node = pn.getNodeAt(i);
			if (node.getStatesSize() > MAX_STATES) {
				throw new IllegalArgumentException("Node \"" + node.getName() + "\" has "
						+ node.getStatesSize() + " states, but the Monte Carlo samplers support at most "
						+ MAX_STATES + " states per node.");
			}
		}
	}

	/**
	 * Initializes the queue with the nodes that are root. In other words. 
	 * It will put in the queue the nodes that do not have parents.
	 * @param nodeAddedList Keeps track of the nodes that have already been 
	 * added to the queue (nodeAddedList[nodeIndex]=true).
	 */
	protected void initSamplingOrderQueue(boolean[] nodeAddedList) {
		for(int i = 0 ; i < pn.getNodeCount(); i++){
			if(pn.getNodeAt(i).getParents().size() == 0 ){
				nodeAddedList[i]= true;					
				samplingNodeOrderQueue.add(pn.getNodeAt(i));
//				System.out.println(pn.getNodeAt(i));
			}
		}			
	}

	/**
	 * Take the children of a node that have already been added to the queue. Analyze them
	 * one by one and add the child that is not in the queue yet. 
	 * @param children Children of a node that is already in the queue.
	 * @param nodeAddedList Nodes that have already been added to the queue.
	 */
	protected void addToSamplingOrderQueue(ArrayList<Node> children, boolean[] nodeAddedList) {
	
		for(int i = 0 ; i < children.size(); i++){
			Node n1 = children.get(i);
			for(int j = 0 ; j < pn.getNodeCount(); j++){
				Node n2 = pn.getNodeAt(j);
				if(n1.getName().equals(n2.getName())){
					if(!nodeAddedList[j]){
						samplingNodeOrderQueue.add(n1);
						nodeAddedList[j] = true;
						break;						
					}										
				}				
			}	
		}	
	}

	/**
	 * Return the indexes (sampling order) in the queue for the parents of a given node. 
	 * @param node The node to retrieve the parents for finding the indexes.
	 * @return List of indexes (sampling order) of a node's parents in the queue.
	 */
	protected List<Integer> getParentsIndexesInQueue(ProbabilisticNode node) {
		List<Integer> indexes = new ArrayList<Integer>();
		ArrayList<Node> parents = node.getParents();		
		for(int i = 0 ; i < parents.size();i++){
			Node parentNode = parents.get(i);
			indexes.add(getIndexInQueue(parentNode));						
		}	
		return indexes;		
	}

	/**
	 * Retrieves the node's index in the queue.  
	 * @param node
	 * @return
	 */
	protected Integer getIndexInQueue(Node node) {
		// Subclasses that sample on their own (Gibbs, second order) call this per node per sample;
		// use the name index built for this run while it still describes the queue (#839).
		Map<String, Integer> byName = getQueueIndexByName();
		if (byName != null) {
			return byName.get(node.getName());
		}
		for(int i = 0 ; i <samplingNodeOrderQueue.size();i++){
			if(node.getName().equals(samplingNodeOrderQueue.get(i).getName())){				
				return i;				
			}			
		}	
		return null;	
	}

	/**
	 * Uses the pmf to retrieve the cdf to choose a state from a random generated number (between 0 and 1).
	 * @param pmf The probability mass function for the node RV that we want to sample the state for.
	 * @return The sampled state for a given RV (based on its pmf). It is an int, as states past
	 * 127 do not fit in a signed byte (#73); store it with <code>(byte)</code> and read it back
	 * with {@link IMonteCarloSampling#stateIndex(byte)}.
	 */
	protected int getState(double[] pmf) {
		// Draw from the configurable generator (not Math.random()) so samples can be seeded (#43).
		double numero = random.nextDouble();
		// Walk the cumulative distribution without building it (#839). The bounds are summed in
		// the same order as getCumulativeDistributionFunction(pmf) and compared in the same way
		// (lower bound excluded, upper bound included, the last state unbounded above), so the
		// state drawn for a given number is exactly the one the cdf table gave.
		int last = pmf.length - 1;
		double lower = 0.0d;
		for(int i = 0; i < pmf.length; i++) {
			double upper = pmf[i] + lower;
			if(i == 0) {
				if (numero <= upper) {
					return i;
				}
			} else if (i == last) {
				if (numero > lower) {
					return i;
				}
			} else if (numero <= upper && numero > lower) {
				return i;
			}
			lower = upper;
		}
		return -1;
	}

	/* PRECOMPUTED SAMPLING CONSTANTS (#839) */

	/** The queue the constants below were computed for; null before the first run. */
	private List<Node> precomputedQueue = null;
	/** Size of {@link #precomputedQueue} when the constants were computed. */
	private int precomputedQueueSize = -1;
	/** Position in the queue of each node name (the first one, as the linear search found). */
	private Map<String, Integer> queueIndexByName;
	/** The queue {@link #queueIndexByName} was built for, and its size then. */
	private List<Node> indexedQueue = null;
	private int indexedQueueSize = -1;
	/** For each position in the queue, the positions in the queue of the node's parents. */
	private int[][] parentQueueIndexes;
	/** For each position in the queue, the step in the node's table of one state of each parent. */
	private int[][] parentStrides;
	/** For each position in the queue, the step in the node's table of one state of the node itself. */
	private int[] stateStrides;
	/** For each position in the queue, the table the strides above were computed from. */
	private PotentialTable[] precomputedTables;
	/** For each position in the queue, a pmf buffer reused by every sample. */
	private double[][] pmfBuffers;

	/**
	 * Computes, once per run, what every sample needs for every node: the positions of its
	 * parents in {@link #getSamplingNodeOrderQueue()}, the steps (strides) in its table for its
	 * own states and for each parent, and a reusable pmf buffer. Before #839 these were found
	 * again for every node of every sample, by looking each parent up by name in the queue and
	 * allocating a list and three arrays.
	 * <p>
	 * The strides come from the table's own {@link PotentialTable#getLinearCoord(int[])} on unit
	 * coordinates, so a cell is found exactly as {@link PotentialTable#getValue(int[])} finds it.
	 * Call it after the queue is built; {@link #getProbabilityMassFunction(int, int[])} calls it
	 * by itself when the queue changed.
	 * @throws ClassCastException if a node in the queue is not a {@link ProbabilisticNode}, as the
	 * per-sample code did before.
	 */
	protected void precomputeSamplingConstants() {
		int size = samplingNodeOrderQueue.size();
		Map<String, Integer> byName = getQueueIndexByName();
		parentQueueIndexes = new int[size][];
		parentStrides = new int[size][];
		stateStrides = new int[size];
		precomputedTables = new PotentialTable[size];
		pmfBuffers = new double[size][];
		for (int i = 0; i < size; i++) {
			ProbabilisticNode node = (ProbabilisticNode) samplingNodeOrderQueue.get(i);
			List<Node> parents = node.getParents();
			int[] indexes = new int[parents.size()];
			for (int j = 0; j < indexes.length; j++) {
				Integer index = byName.get(parents.get(j).getName());
				if (index == null) {
					throw new IllegalStateException("Parent \"" + parents.get(j).getName() + "\" of node \""
							+ node.getName() + "\" is not in the sampling queue.");
				}
				indexes[j] = index;
			}
			parentQueueIndexes[i] = indexes;
			pmfBuffers[i] = new double[node.getStatesSize()];
			computeStrides(i, node);
		}
		precomputedQueue = samplingNodeOrderQueue;
		precomputedQueueSize = size;
	}

	/**
	 * Returns the position in {@link #getSamplingNodeOrderQueue()} of each node name, built once
	 * per queue (#839). The Gibbs and second-order samplers find parents through
	 * {@link #getIndexInQueue(Node)} for every node of every sample, so they gain from it too.
	 * It is rebuilt when the queue is replaced or its size changes.
	 * @return the map, or null if there is no queue yet.
	 */
	protected Map<String, Integer> getQueueIndexByName() {
		if (samplingNodeOrderQueue == null) {
			return null;
		}
		int size = samplingNodeOrderQueue.size();
		if (indexedQueue != samplingNodeOrderQueue || indexedQueueSize != size) {
			Map<String, Integer> byName = new HashMap<String, Integer>();
			for (int i = 0; i < size; i++) {
				String name = samplingNodeOrderQueue.get(i).getName();
				// keep the first position, as the linear search in getIndexInQueue did
				if (!byName.containsKey(name)) {
					byName.put(name, i);
				}
			}
			queueIndexByName = byName;
			indexedQueue = samplingNodeOrderQueue;
			indexedQueueSize = size;
		}
		return queueIndexByName;
	}

	/**
	 * Computes the strides of the node at a position of the queue from its current table.
	 * @param queueIndex position of the node in the queue.
	 * @param node the node at that position.
	 */
	private void computeStrides(int queueIndex, ProbabilisticNode node) {
		PotentialTable pt = node.getProbabilityFunction();
		int[] unit = new int[pt.getVariablesSize()];
		// The node is the table's first variable: the old code put its state in coordinate 0.
		unit[0] = 1;
		stateStrides[queueIndex] = pt.getLinearCoord(unit);
		unit[0] = 0;
		List<Node> parents = node.getParents();
		int[] strides = new int[parents.size()];
		for (int j = 0; j < strides.length; j++) {
			int position = pt.requireVariableIndex(parents.get(j));
			unit[position] = 1;
			strides[j] = pt.getLinearCoord(unit);
			unit[position] = 0;
		}
		parentStrides[queueIndex] = strides;
		precomputedTables[queueIndex] = pt;
	}

	/**
	 * @return true if the constants from {@link #precomputeSamplingConstants()} were computed for
	 * the current {@link #getSamplingNodeOrderQueue()} (same list, same size).
	 */
	protected boolean isSamplingConstantsCurrent() {
		return precomputedQueue != null && precomputedQueue == samplingNodeOrderQueue
				&& precomputedQueueSize == samplingNodeOrderQueue.size();
	}

	/**
	 * Returns the linear index, in the table of the node at a position of the queue, of the cell
	 * for state 0 of that node and the states already sampled for its parents.
	 * The table is checked against the one the strides were computed from, so a CPT replaced
	 * between runs (or during one) is still read correctly.
	 */
	private int baseCell(int queueIndex, int[] sampledStates) {
		if (!isSamplingConstantsCurrent()) {
			precomputeSamplingConstants();
		}
		ProbabilisticNode node = (ProbabilisticNode) samplingNodeOrderQueue.get(queueIndex);
		if (node.getProbabilityFunction() != precomputedTables[queueIndex]) {
			computeStrides(queueIndex, node);
		}
		int[] indexes = parentQueueIndexes[queueIndex];
		int[] strides = parentStrides[queueIndex];
		int cell = 0;
		for (int j = 0; j < indexes.length; j++) {
			cell += sampledStates[indexes[j]] * strides[j];
		}
		return cell;
	}

	/**
	 * Fast version of {@link #getProbabilityMassFunction(int[], List, ProbabilisticNode)} for the
	 * node at a position of the queue, using the constants from
	 * {@link #precomputeSamplingConstants()}: no name lookups and no allocation. It returns the
	 * same values, read from the same cells.
	 * @param queueIndex position of the node in {@link #getSamplingNodeOrderQueue()}.
	 * @param sampledStates states sampled so far, indexed by position in the queue; the node's
	 * parents must already be sampled.
	 * @return the node's pmf given its parents' states. The array is a buffer owned by this
	 * sampler and is overwritten the next time this is called for the same node: copy it to keep it.
	 */
	protected double[] getProbabilityMassFunction(int queueIndex, int[] sampledStates) {
		int cell = baseCell(queueIndex, sampledStates);
		PotentialTable pt = precomputedTables[queueIndex];
		int stride = stateStrides[queueIndex];
		double[] pmf = pmfBuffers[queueIndex];
		for (int state = 0; state < pmf.length; state++) {
			pmf[state] = pt.getValue(cell + state * stride);
		}
		return pmf;
	}

	/**
	 * The probability of one state of the node at a position of the queue given its parents'
	 * sampled states: element <code>state</code> of {@link #getProbabilityMassFunction(int, int[])},
	 * without computing the others (used for evidence nodes in likelihood weighting).
	 * @param queueIndex position of the node in {@link #getSamplingNodeOrderQueue()}.
	 * @param sampledStates states sampled so far, indexed by position in the queue.
	 * @param state the node's state.
	 * @return P(node = state | parents' sampled states).
	 */
	protected double getProbabilityOfState(int queueIndex, int[] sampledStates, int state) {
		int cell = baseCell(queueIndex, sampledStates);
		return precomputedTables[queueIndex].getValue(cell + state * stateStrides[queueIndex]);
	}

	/**
	 * Creates the cumulative distribution function (cdf) based on the node RV's pmf.
	 * @param pmf The probability mass function of the RV to calculate the cdf.
	 * @return The cumulative distribution function (cdf) for the given pmf.
	 */
	protected double[][] getCumulativeDistributionFunction(double[] pmf) {
		// Instead of using [statesSize][2] we could only use [statesSize]
		// and the upper value for the interval would be the lower value of 
		// the following state. In the last state the upper value would be 1.
		double[][] cdf = new double[pmf.length][2];		
		double atual = 0.0d;
		for(int i = 0 ; i < pmf.length; i++){
			// Lower value
			cdf[i][0] = atual;
			// Upper value
			cdf[i][1] = pmf[i] + atual;
			
			// Next lower value is equal to the previous upper value
			atual = cdf[i][1];
		}
		return cdf;
	}

	/**
	 * Creates the probability mass function based on the states sampled for the parents.
	 * @param sampledStates The states (sampledStates[nodeIndex]) sampled for the nodes (nodeIndex).
	 * @param parentsIndexes The nodeIndex for each parent.
	 * @param node The node/RV to calculate the pmf.
	 * @return The probability mass function (pmf) of the node RV.
	 */
	protected double[] getProbabilityMassFunction(int[] sampledStates, List<Integer> parentsIndexes,
			ProbabilisticNode node) {
				PotentialTable pt = node.getProbabilityFunction();
				int statesSize = node.getStatesSize();
				int nodeIndex;
				double[] pmf = new double[statesSize];
				int[] coordinates = new int[parentsIndexes.size() + 1];
				for(int i = 0; i < node.getStatesSize(); i++){				
					coordinates[0] = i;
					if(i == 0){
						for(int j = 0 ; j < parentsIndexes.size(); j++){				
							nodeIndex = parentsIndexes.get(j);
							coordinates[pt.requireVariableIndex(samplingNodeOrderQueue.get(nodeIndex))] = sampledStates[nodeIndex];								
						}
					}
					pmf[i] = pt.getValue(coordinates);
				}
				/*System.out.println("Node " + node.getName());
				for (int i = 0; i < pmf.length; i++) {
					System.out.print(node.getStateAt(i) + " = " + pmf[i] + " ");
				}
				System.out.println();*/
				return pmf;
			}

	/**
	 * Calculate the factors necessary to transform the linear coordinate into a multidimensional 
	 * one (which is the the state for each possible node - target and evidence).
	 * FactorForNode[i + 1] = ProductOf(NumberOfStates[i]), for all previous nodes (i).
	 * @throws IllegalStateException if the number of configurations of the sampled nodes (the
	 * product of their numbers of states) exceeds Integer.MAX_VALUE, so that the int linear
	 * coordinate would overflow and different configurations would share it (#69).
	 */
	protected void computeFactors() {
		int size = samplingNodeOrderQueue.size();
		int[] newFactors = new int[size];
		int product = 1;
		for (int i = 0; i < size; i++) {
			newFactors[i] = product;
			try {
				product = Math.multiplyExact(product, samplingNodeOrderQueue.get(i).getStatesSize());
			} catch (ArithmeticException e) {
				throw new IllegalStateException("The sampled network has more state configurations than "
						+ "Integer.MAX_VALUE, so they cannot be indexed by an int linear coordinate.", e);
			}
		}
		factors = newFactors;
	}

	/**
	 * Get the linear coordinate from the multidimensional one.
	 * LinearCoord = SumOf(StateOf[i] * FactorOf[i]), for all 
	 * possible nodes (i).
	 * 
	 * @param multidimensionalCoord Multidimensional coordinate (represented by the state for
	 * each node).
	 * @return The corresponding linear coordinate.
	 */
	public  int getLinearCoord(int multidimensionalCoord[]) {
		computeFactors();
		int coordLinear = 0;
		int size = samplingNodeOrderQueue.size();
		for (int v = 0; v < size; v++) {
			coordLinear += multidimensionalCoord[v] * factors[v];
		}
		return coordLinear;
	}

	/**
	 * Get the multidimensional coordinate from the linear one.
	 * 
	 * @param linearCoord The linear coordinate.
	 * @return The corresponding multidimensional coordinate.
	 */
	public  byte[] getMultidimensionalCoord(int linearCoord) {
		computeFactors();
		int factorI;
		int size = samplingNodeOrderQueue.size();
		byte multidimensionalCoord[] = new byte[size];
		int i = size - 1;
		while (linearCoord != 0) {
			factorI = factors[i];
			// unsigned byte, see IMonteCarloSampling.stateIndex (#73)
			multidimensionalCoord[i--] = (byte)(linearCoord / factorI);
			linearCoord %= factorI;
		}
		return multidimensionalCoord;
	}

	/**
	 * @return the maximum amount of time for the sampling process to stop.
	 * @see #start(ProbabilisticNetwork, int, long)
	 */
	public long getElapsedTimeMillis() {
		return elapsedTimeMillis;
	}

	/**
	 * @param elapsedTimeMillis : the maximum amount of time for the sampling process to stop.
	 * @see #start(ProbabilisticNetwork, int, long)
	 */
	public void setElapsedTimeMillis(long elapsedTimeMillis) {
		this.elapsedTimeMillis = elapsedTimeMillis;
	}


}