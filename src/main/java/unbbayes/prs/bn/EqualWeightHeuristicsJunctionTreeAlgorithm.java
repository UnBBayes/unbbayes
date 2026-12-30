package unbbayes.prs.bn;

import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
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
	
	private float allSeparatorRootPenaltyFactor = 0;

	private float separatorConsistentArcDirectionPenaltyFactor = 1;

	private float separatorInconsistentArcDirectionPenaltyFactor = 2;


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
	 * Keeps this class's own rule (see {@link #getMinWeightNode(List)}) instead of
	 * the min-fill default of {@link JunctionTreeAlgorithm#getEliminationNode(List)}.
	 */
	@Override
	protected Node getEliminationNode(List<Node> nodes) {
		return getMinWeightNode(nodes);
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
	 * <li> If common adjacent nodes (which are likely to become separators) are root, then error is 0 </li>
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
		float bestSumSquareError = Float.POSITIVE_INFINITY;
		Node bestNode = null;	// node which yields best score

		// find node which minimizes divergence score
		for (Node currentNode : nodes) {
			
			// get average number of states.
			// divergence will be high if differs from this value
			float numAdjacents = currentNode.getAdjacents().size();
			float averageNumStates = currentNode.getStatesSize() / (numAdjacents + 1f);
			for (Node adjacent : currentNode.getAdjacents()) {
				// divide with number of nodes (current node and its adjacents) now, 
				// instead of dividing after loop, to avoid overflow
				averageNumStates += adjacent.getStatesSize() / (numAdjacents + 1f);
			}
			
			// calculate sum of square error
			// with states of adjacent nodes
			float error = currentNode.getStatesSize() - averageNumStates;
			float sum = (error * error); 
			for (Node adjacent : currentNode.getAdjacents()) {
				
				error = (adjacent.getStatesSize() - averageNumStates);
				sum += (error * error);	// square error
				
			}	// end loop for each adjacent of current node
			
			// also add error related to network topology if applicable
			if (isToUseNetworkTopologyInWeight) {
				
				// if current node is selected in variable elimination, this will be likely the resulting clique,
				// because nodes already in different cliques were supposedly eliminated already
				Collection<Node> tentativeClique = new LinkedHashSet<Node>(currentNode.getAdjacents());
				tentativeClique.add(currentNode);
				
				// extract tentative separators of this clique and iterate on them
				for (Collection<Node> tentativeSep : getTentativeSeparators(tentativeClique)) {
					
					if (tentativeSep.isEmpty()) {
						// empty separators won't influence the complexity factor
						continue;
					}
					
					// keep track of directions of arcs to/from nodes in clique:
					// 1 = from clique to sep
					// -1 = from sep to clique
					// 0 = unspecified
					int direction = 0;
					boolean consistentArcs = true;	// whether all separators have same direction of arcs to/from nodes in clique
					boolean allRoot = true;	// whether all separators are root nodes
					for (Node nodeInSep : tentativeSep) {
						
						if (nodeInSep == null) {
							continue;	// just ignore null entries
						}
						
						// first condition: If separator nodes are root, then error is small/none
						if (allRoot	// don't re-check if condition failed already
								&& nodeInSep.getParents() != null
								&& !nodeInSep.getParents().isEmpty()) {
							// found separator node which is not a root
							allRoot = false;
							// keep iterating, so that we can check for arc direction
						}
						
						// Next condition: If arcs to/from separator nodes always have consistent (same) direction from/to nodes in clique , then error is medium;
						
						
						// check if arcs are still consistent (don't re-check if we know they are inconsistent).
						if (consistentArcs) {
							// check direction of arcs between clique and separator
							for (Node nodeInClique : tentativeClique) {
								if (nodeInClique == null) {
									continue;	// just ignore null entries
								}
								if (nodeInClique.equals(nodeInSep)
										|| tentativeSep.contains(nodeInClique)) {
									// do not assume there is an arc to/from same node,
									// and also do not consider arcs within the separator
									continue;	
								}
								
								int currentArcDirection = 0;
								if (nodeInSep.getParents().contains(nodeInClique)) {
									currentArcDirection = 1;	// from clique to sep
								} else if (nodeInClique.getParents().contains(nodeInSep)) {
									currentArcDirection = -1;	// from sep to clique
								}  // else direction is unspecified (e.g., moralization or triangulation arc)
								
								// update global/previous direction
								if (direction == 0) {
									direction = currentArcDirection;
								}
								
								if (currentArcDirection == 0) {
									// check if they have common child in network.
									// if so, this indirected arc is for moralization.
									// if not, then this indirected arc is for triangulation
									Collection<Node> commonChildren = new LinkedHashSet<Node>(nodeInClique.getChildren());
									commonChildren.retainAll(nodeInSep.getChildren());
									if (commonChildren.isEmpty()) {
										// consider that indirected arc created with triangulation 
										// will not propagate any info, so it's OK to consider as if its direction was the same of previous
										continue;
									}
								}
								
								// if different from previous direction, then broke the condition
								if (direction != currentArcDirection
										// also consider undirected arc as a break of direction, regardless of other arcs
										|| direction == 0 ) {
									consistentArcs = false;
									break;
								}
								
							}
						}
						
						if (!allRoot && !consistentArcs) {
							// don't need to iterate on other nodes anymore, if both conditions failed already
							break;
						}
						
					}
					
					if (allRoot) {
						// If separator nodes are root, then error is small/none
						error = getAllSeparatorRootPenaltyFactor();
					} else if (consistentArcs) {
						// If arcs to/from separator nodes have consistent (same) direction from/to nodes in clique , then error is medium;
						error = getSeparatorConsistentArcDirectionPenaltyFactor();
					} else {
						// Otherwise, arcs of separator nodes are mixture (some going to, some coming from). In this case, error is high;
						error = getSeparatorInconsistentArcDirectionPenaltyFactor();
					}
					
					sum += ( error * error );	// sum of square error
				
				}	// end of loop for each potential separator
				
			} // end if to use network topology in weight
			
			// update best score & node
			if (sum < bestSumSquareError) {
				bestSumSquareError = sum;
				bestNode = currentNode;
			}
			
		}
		
		return bestNode;
	}

	/**
	 * Builds a collection of tentative separators
	 * that are likely to be neighbours of specified tentative clique 
	 * @param clique : neighbors of these nodes will be considered
	 * @return
	 */
	protected Collection<Collection<Node>> getTentativeSeparators(Collection<Node> clique) {
		
		// basic assertion
		if (clique == null || clique.isEmpty()) {
			// no separator to return if there is no node
			return Collections.emptySet();
		}
		
		// extract neighbor nodes that are not part of the clique
		Collection<Node> neighborNodes = new LinkedHashSet<Node>();
		for (Node node : clique) {
			Collection<Node> adjacents = new LinkedHashSet<Node>(node.getAdjacents());
			adjacents.removeAll(clique);
			neighborNodes.addAll(adjacents);
		}
		
		Collection<Collection<Node>> ret = new ArrayList<Collection<Node>>();
		
		// Following is equivalent to while (!neighborNodes.isEmpty()), but it won't loop forever
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (neighborNodes.isEmpty()) {
				// main condition to end loop
				break;
			}
			
			Node neighbor = neighborNodes.iterator().next();
			
			// given variable elimination order, 
			// consider that a tentative clique containing neighbor is the neighbor + its adjacent nodes
			Collection<Node> neighborClique = new LinkedHashSet<Node>(neighbor.getAdjacents());
			neighborClique.add(neighbor);
			
			// don't consider this neighbor and its adjacent nodes in next iteration
			neighborNodes.removeAll(neighborClique);	
			
			// separator shall contain nodes in common with clique
			neighborClique.retainAll(clique);
			if (!neighborClique.isEmpty()) {
				ret.add(neighborClique);
			}
			
		}
		
		return ret;
		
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

	/**
	 * @return the penalty factor (or error in sum-square error calculated
	 * in {@link #getMinWeightNode(List)}) to be used when
	 * all potential separator nodes associated with clique
	 * potentially including given node are root nodes.
	 * 
	 */
	public float getAllSeparatorRootPenaltyFactor() {
		return allSeparatorRootPenaltyFactor;
	}

	/**
	 * @param allSeparatorRootPenaltyFactor :
	 * the penalty factor (or error in sum-square error calculated
	 * in {@link #getMinWeightNode(List)}) to be used when
	 * all potential separator nodes associated with clique
	 * potentially including given node are root nodes.
	 */
	public void setAllSeparatorRootPenaltyFactor(
			float allSeparatorRootPenaltyFactor) {
		this.allSeparatorRootPenaltyFactor = allSeparatorRootPenaltyFactor;
	}

	/**
	 * @return the penalty factor (or error in sum-square error calculated
	 * in {@link #getMinWeightNode(List)}) to be used when
	 * all tentative separator nodes associated with clique
	 * have arcs only going to or going from nodes in tentative clique
	 * (i.e. whether nodes in separator will look like a root
	 * node from one of the cliques).
	 */
	public float getSeparatorConsistentArcDirectionPenaltyFactor() {
		return separatorConsistentArcDirectionPenaltyFactor;
	}

	/**
	 * @param separatorConsistentArcDirectionPenaltyFactor :
	 * the penalty factor (or error in sum-square error calculated
	 * in {@link #getMinWeightNode(List)}) to be used when
	 * all tentative separator nodes associated with clique
	 * have arcs only going to or going from nodes in tentative clique
	 * (i.e. whether nodes in separator will look like a root
	 * node from one of the cliques).
	 */
	public void setSeparatorConsistentArcDirectionPenaltyFactor(
			float separatorConsistentArcDirectionPenaltyFactor) {
		this.separatorConsistentArcDirectionPenaltyFactor = separatorConsistentArcDirectionPenaltyFactor;
	}

	/**
	 * @return  the penalty factor (or error in sum-square error calculated
	 * in {@link #getMinWeightNode(List)}) to be used when
	 * the condition of {@link #getSeparatorConsistentArcDirectionPenaltyFactor()}
	 * is broken.
	 */
	public float getSeparatorInconsistentArcDirectionPenaltyFactor() {
		return separatorInconsistentArcDirectionPenaltyFactor;
	}

	/**
	 * @param separatorInconsistentArcDirectionPenaltyFactor :
	 * the penalty factor (or error in sum-square error calculated
	 * in {@link #getMinWeightNode(List)}) to be used when
	 * the condition of {@link #getSeparatorConsistentArcDirectionPenaltyFactor()}
	 * is broken.
	 */
	public void setSeparatorInconsistentArcDirectionPenaltyFactor(
			float separatorInconsistentArcDirectionPenaltyFactor) {
		this.separatorInconsistentArcDirectionPenaltyFactor = separatorInconsistentArcDirectionPenaltyFactor;
	}

}
