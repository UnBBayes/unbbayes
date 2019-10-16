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

	private boolean isToUseNetworkTopologyInWeight = true;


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
	 * This will result in triangulation 
	 * causing cliques to contain nodes with 
	 * similar number of states.
	 * This can be useful if states have different
	 * meaning (e.g., complexity), and
	 * triangulation is meant to keep
	 * complexity as close as possible in a
	 * clique. In traditional junction tree algorithm,
	 * complexity is proportional to joint state size
	 * (product of states), but if complexity is
	 * proportional to maximum state size, then
	 * we'd like to keep cliques containing nodes
	 * with similar state size.
	 * <br/>
	 * <br/>
	 * In addition to the number of states,
	 * complexity will be also proportional to 
	 * whether adjacent nodes are likely to be
	 * root (in whole network, or in subnet
	 * consisting of nodes in clique).
	 * Following criteria will be used:
	 * <ul>
	 * <li> If all adjacent nodes are root, then error is 0 </li>
	 * <li> If arcs adjacent nodes only have arcs going to (or from) , then error is 1 </li>
	 * <li> Otherwise, error is 2 </li>
	 * </ul>
	 * Then, these errors are used in a similar way to errors in state size
	 * (sum square error will be added to weight).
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
			// If all adjacent nodes are root, then error is 0
			boolean isAllRoot = true;
			// If arcs adjacent nodes only have arcs going to (or from) , then error is 1
			boolean isAllArcSameDirection = true;	
			for (Node adjacent : currentNode.getAdjacents()) {
				
				int error = (adjacent.getStatesSize() - desiredNumStates);
				sum += (error * error);	// square error
				
				// add error related to network topology
				if (isToUseNetworkTopologyInWeight) {
					if (!adjacent.getParents().isEmpty()) {
						isAllRoot = false;
					}
					
					// 1: from adjacent to other; -1: from other to adjacent
					int previousArcDirection = 0 ; 
					// Adjacent of adjacent are likely to be in neighbor clique
					for (Node other : adjacent.getAdjacents()) {
						if (other.equals(currentNode)) {
							continue;	// ignore current node
						}
						
						// check if there's an arc from/to this node
						int currentArcDirection = 0;
						if (adjacent.getParents().contains(other)) {
							currentArcDirection = -1;	// from other to adjacent
						} else if (other.getParents().contains(adjacent)) {
							currentArcDirection = 1;	// from adjacent to other
						}
						if (currentArcDirection == 0) {
							// no actual arc found 
							// (it's indirected arc added with moralization/triangulation)
							continue;
						}
						
						if (previousArcDirection == 0) {
							// no previous arc found. Just update
							previousArcDirection = currentArcDirection;
						} else if (previousArcDirection != currentArcDirection) {
							// other arcs were different from current
							isAllArcSameDirection = false;
							break;
						}
					}
				}
			}
			
			// If all adjacent nodes are root, then error is 0
			// If arcs adjacent nodes only have arcs going to (or from) , then error is 1
			// otherwise, error is 2
			if (!isAllRoot) {
				if (isAllArcSameDirection) {
					// error is 1, square error is 1^2 = 1, and this is for each adjacent
					sum += currentNode.getAdjacents().size();
				} else {
					// error is 2, square error is 2^2 = 4, and this is for each adjacent
					sum += 4 * currentNode.getAdjacents().size();
				}
			}	// else, error is 0
			
			// update best score & node
			if (sum < bestSumSquareError) {
				bestSumSquareError = sum;
				bestNode = currentNode;
			}
			
		}
		
		return bestNode;
	}

	/**
	 * @return if true, {@link #getMinWeightNode(List)}
	 * will consider network topology
	 * (namely, direction of arcs)
	 * in the calculation of weights.
	 */
	public boolean isToUseNetworkTopologyInWeight() {
		return isToUseNetworkTopologyInWeight;
	}

	/**
	 * @param isToUseNetworkTopologyInWeight :
	 * if true, {@link #getMinWeightNode(List)}
	 * will consider network topology
	 * (namely, direction of arcs)
	 * in the calculation of weights.
	 */
	public void setToUseNetworkTopologyInWeight(
			boolean isToUseNetworkTopologyInWeight) {
		this.isToUseNetworkTopologyInWeight = isToUseNetworkTopologyInWeight;
	}

}
