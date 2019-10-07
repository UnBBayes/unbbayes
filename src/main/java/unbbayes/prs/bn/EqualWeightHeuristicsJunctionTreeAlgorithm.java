package unbbayes.prs.bn;

import java.util.List;

import unbbayes.prs.Node;

/**
 * This is a simple extension for {@link JunctionTreeAlgorithm}
 * which will attempt to perform triangulation based on a
 * heuristics which gives higher priority to those nodes
 * whose adjacent nodes have similar number of states, instead
 * of the default minimum weight (higher priority to nodes
 * whose number of joint states of adjacents is small).
 * Sum of square error is used to estimate
 * divergence of number of states.
 * @author Shou Matsumoto
 */
public class EqualWeightHeuristicsJunctionTreeAlgorithm
		extends JunctionTreeAlgorithm {

	/**
	 * Default constructor is kept public in order to allow
	 * instantiation from reflection, and
	 * also without specifying network in advance.
	 * {@link #setNet(ProbabilisticNetwork)} can be
	 * used to set fields later.
	 */
	public EqualWeightHeuristicsJunctionTreeAlgorithm() {}

	/**
	 * Default constructor initializing fields
	 * @param net
	 */
	public EqualWeightHeuristicsJunctionTreeAlgorithm(
			ProbabilisticNetwork net) {
		super(net);
	}
	

	/**
	 * Extends implementation in superclass so that
	 * smaller weights will be given to those whose
	 * adjacent nodes have similar number of states,
	 * instead of the original heuristics.
	 * Sum of square error will be used to estimate
	 * divergence of number of states.
	 */
	@Override
	protected Node getMinWeightNode(List<Node> nodes) {
		
		// basic assertions
		if (nodes == null) {
			return null;
		}

		// this will be a score which is larger when adjacent nodes have
		// different number of states
		int bestSumSquareError = Integer.MAX_VALUE;
		Node bestNode = null;	// node which yields best score

		// find node which minimizes divergence score
		for (Node currentNode : nodes) {
			
			// divergence will be high if differs from this value
			int desiredNumStates = currentNode.getStatesSize();
			
			// calculate sum of square error
			// with states of adjacent nodes
			int sum = 0; 
			for (Node adjacent : currentNode.getAdjacents()) {
				int error = Math.abs(adjacent.getStatesSize() - desiredNumStates);
				sum += (error * error);	// square error
			}
			
			// update best score & node
			if (sum < bestSumSquareError) {
				bestSumSquareError = sum;
				bestNode = currentNode;
			}
			
		}
		
		return bestNode;
	}

}
