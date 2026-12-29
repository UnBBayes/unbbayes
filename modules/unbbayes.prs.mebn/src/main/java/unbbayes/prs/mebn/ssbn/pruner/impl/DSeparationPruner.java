/**
 * 
 */
package unbbayes.prs.mebn.ssbn.pruner.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unbbayes.prs.INode;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.pruner.IPruner;
import unbbayes.util.Debug;
import unbbayes.util.dseparation.IDSeparationUtility;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.dseparation.impl.MSeparationUtilityIncludingSeparators;

/**
 * @author Shou Matsumoto
 * Prunes a SSBN using d-separation concept.
 * A node will be removed if it is d-separated to the query node
 * given evidence nodes as separators.
 * Nothing is removed if a node has a likelihood, because such a node doesn't separate.
 * The behavior of this class can be customized by using different 
 * d-separation utility.
 * @see {@link IDSeparationUtility}}
 */
public class DSeparationPruner implements IPruner {

	private IDSeparationUtility dSeparationUtility = null;
	
	/**
	 * default constructor is made protected in order to make it easy to extend
	 */
	protected DSeparationPruner() {
		super();
	}
	
	/**
	 * Construction method.
	 * Sets a default d-separation utility as {@link ReachabilityMSeparationUtility}: core's
	 * {@link MSeparationUtilityIncludingSeparators} with one breadth-first search instead of a route search per node (#2477).
	 * @return new instance
	 * @see {@link MSeparationUtility}
	 */
	public static DSeparationPruner newInstance() {
		DSeparationPruner pruner = new DSeparationPruner();
		pruner.setDSeparationUtility(ReachabilityMSeparationUtility.newInstance());
		return pruner;
	}
	
	/**
	 * Construction method initializing a d-separation utility to be used.
	 * @param dSeparationUtility
	 * @return new instance
	 */
	public static DSeparationPruner newInstance(IDSeparationUtility dSeparationUtility) {
		DSeparationPruner pruner = new DSeparationPruner();
		pruner.setDSeparationUtility(dSeparationUtility);
		return pruner;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.pruner.IPruner#prune(unbbayes.prs.mebn.ssbn.SSBN)
	 */
	public void prune(SSBN ssbn) {
		if (hasLikelihood(ssbn)) {
			Debug.println("Not pruning D-Separated nodes: a node with a likelihood isn't known");
			return;
		}
		Debug.println("Pruning D-Separated nodes");
		// converts a list of findings into a list of INodes
		List<INode> findingNodes = new ArrayList<INode>(ssbn.getFindingList());
		Set<INode> findingSet = new HashSet<INode>(findingNodes);
		
		// converts a list of queries into a list of INodes
		List<INode> queryNodes = new ArrayList<INode>();
		for (Query query : ssbn.getQueryList()) {
			queryNodes.add(query.getSSBNNode());
		}
		Set<INode> querySet =  new HashSet<INode>(queryNodes);
		
		// stores the nodes to be removed and find d-separated nodes
		Set<INode> nodesToPrune = this.getDSeparationUtility().getAllDSeparatedNodes(new HashSet<INode>(ssbn.getSimpleSsbnNodeList()), querySet, findingSet);
		
		for (INode node : nodesToPrune) {
			Debug.println(this.getClass(), "Removing node: " + node.toString());
		}
		
		// remove d-separated nodes from ssbn
		// TODO check if it is OK to retain the edges
		ssbn.removeAll(nodesToPrune);
	}

	/**
	 * A likelihood on a node doesn't make its value known, so the evidence behind the node still says something about the query (#3481).
	 * Its finding also connects the node's parents, and a separation utility needn't know that, so nothing is pruned then.
	 * <p>
	 * New probabilities (Jeffrey's rule) are another matter, so don't treat the two alike. Say that node X must end on given numbers and
	 * separates the question Q from other evidence E. Then P(Q | x, E) = P(Q | x), and the answer is the sum over x of (the given number of
	 * x) * P(Q | x): E isn't in it. With a likelihood E still changes X, and so the answer.
	 * @return true if a node of the network has a likelihood
	 */
	private static boolean hasLikelihood(SSBN ssbn) {
		Set<SimpleSSBNNode> nodes = new HashSet<SimpleSSBNNode>(ssbn.getSimpleSsbnNodeList());
		for (SimpleSSBNNode finding : ssbn.getFindingList()) {
			if (finding.getState() instanceof SoftEvidenceEntity && nodes.contains(finding) // the list keeps those that were pruned
					&& !(((SoftEvidenceEntity) finding.getState()).getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor)) {
				return true;
			}
		}
		return false;
	}

	/**
	 *  The behavior of this class can be customized by using different 
	 * d-separation utility.
	 * @see {@link IDSeparationUtility}}
	 * @return the dSeparationUtility
	 */
	public IDSeparationUtility getDSeparationUtility() {
		return dSeparationUtility;
	}

	/**
	 *  The behavior of this class can be customized by using different 
	 * d-separation utility.
	 * @see {@link IDSeparationUtility}}
	 * @param separationUtility the dSeparationUtility to set
	 */
	public void setDSeparationUtility(IDSeparationUtility separationUtility) {
		dSeparationUtility = separationUtility;
	}

}
