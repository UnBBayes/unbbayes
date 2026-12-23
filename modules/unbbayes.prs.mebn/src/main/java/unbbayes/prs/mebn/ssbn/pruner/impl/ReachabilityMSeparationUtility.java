package unbbayes.prs.mebn.ssbn.pruner.impl;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import unbbayes.prs.INode;
import unbbayes.util.dseparation.impl.MSeparationUtilityIncludingSeparators;

/**
 * The d-separation utility of the MEBN pruner ({@link DSeparationPruner#newInstance()}): {@link MSeparationUtilityIncludingSeparators}
 * with one breadth-first search in place of a route search per node (#2477).
 *
 * <p>Core's {@link MSeparationUtilityIncludingSeparators#getAllDSeparatedNodes(Set, Set, Set)} asks, for each candidate node, for one
 * route to the query nodes in the moral graph. When there is none it visits every simple path of the component, which is exponential
 * where nodes share neighbours: on LahoreBombing33 with its situation file, the pruning of one query ({@code ExplosiveResidueReport(AD)})
 * ran for minutes and could not be stopped. Core fixed this on main (#2069, {@code getAllNodesWithRouteTo}), after core 4.49.0, which is
 * the core this plug-in builds and ships on. This class is that fix for the plug-in: the same steps 1 to 3 as core (the ancestral
 * moral graph and optimizations #2 to #4), then one search from the query nodes, O(V+E), that gives every node with a route not
 * blocked by a separator. The nodes it returns are the ones core's route search returns (the route search asks the same question of
 * one node at a time; {@code ReachabilityMSeparationUtilityTest} compares the two).</p>
 *
 * <p>Delete it once the plug-in builds on a core with #2069 (4.50.0 or later): there core's own method gives the same answer.</p>
 */
public class ReachabilityMSeparationUtility extends MSeparationUtilityIncludingSeparators {

	/** Use {@link #newInstance()}. */
	protected ReachabilityMSeparationUtility() {
		super();
	}

	/** @return a new instance */
	public static ReachabilityMSeparationUtility newInstance() {
		return new ReachabilityMSeparationUtility();
	}

	/**
	 * The nodes of {@code consideredNodes} that are m-separated from {@code from} given {@code separators}, separators included as
	 * candidates (the difference between {@link MSeparationUtilityIncludingSeparators} and its superclass). Steps 1 to 3 are core's
	 * own; step 4 is one breadth-first search instead of a route search per candidate.
	 *
	 * @param consideredNodes the candidates; null is the empty set
	 * @param from            the query nodes; null is the empty set
	 * @param separators      the findings; null is the empty set
	 * @return the candidates with no route to {@code from} that avoids the separators; none of the arguments is changed
	 */
	@Override
	public Set<INode> getAllDSeparatedNodes(Set<INode> consideredNodes, Set<INode> from, Set<INode> separators) {
		Set<INode> ret = new HashSet<INode>();
		// copies, so the arguments are not changed
		from = (from == null) ? new HashSet<INode>(0) : new HashSet<INode>(from);
		consideredNodes = (consideredNodes == null) ? new HashSet<INode>(0) : new HashSet<INode>(consideredNodes);
		separators = (separators == null) ? new HashSet<INode>(0) : new HashSet<INode>(separators);
		if (from.isEmpty() || consideredNodes.isEmpty()) {
			return ret;
		}
		// query nodes that are all findings are already cut off from the rest
		if (separators.containsAll(from)) {
			consideredNodes.removeAll(from);
			return consideredNodes;
		}

		// steps 1 to 3, as in core: the query nodes, the candidates, the separators and their ancestors, as a moral non-oriented graph
		Set<INode> usedNodes = new HashSet<INode>();
		usedNodes.addAll(from);
		usedNodes.addAll(consideredNodes);
		usedNodes.addAll(separators);
		usedNodes.addAll(this.getAllAncestors(from));
		usedNodes.addAll(this.getAllAncestors(consideredNodes));
		usedNodes.addAll(this.getAllAncestors(separators));
		Map<INode, Set<INode>> moralGraph = this.makeItMoral(this.buildClosedAdjacentNodeMap(usedNodes));

		// core's optimizations #2 and #4: ancestors and descendants of a query node reached without a finding are connected to it
		from.addAll(this.getAllAncestors(from, separators));
		Set<INode> reachableSeparators = new HashSet<INode>();
		from.addAll(this.getAllDescendants(from, separators, new MSeparationUtilityNodeVisitor<Set<INode>>(reachableSeparators) {
			public Collection<INode> visit(INode... param) {
				// a finding below a query node: its parents are married, so its ancestors are connected too (optimization #3)
				this.attribute.add(param[0]);
				return Collections.emptyList();
			}
		}));
		from.addAll(this.getAllAncestors(reachableSeparators, separators));
		consideredNodes.removeAll(from);

		// step 4: one search from "from" (#2069) instead of a route search per candidate, which does not finish when there is no route
		Set<INode> withRoute = nodesWithRouteTo(from, moralGraph, separators);
		for (INode consideredNode : consideredNodes) {
			if (!withRoute.contains(consideredNode)) {
				ret.add(consideredNode);
			}
		}
		return ret;
	}

	/**
	 * The nodes with a route to one of {@code targets} in the non-oriented {@code graph}, where no node after the first is a
	 * separator: one breadth-first search, O(V+E). A separator is reached (so it is not returned as separated when it is adjacent
	 * to a reached node) but the search does not go through it. Core's {@code getAllNodesWithRouteTo} of #2069.
	 *
	 * @param targets    where the routes end; separators among them are not targets
	 * @param graph      node to its neighbours; a node absent from it has none
	 * @param separators nodes no route goes through
	 * @return the targets that are not separators and every node with a route to one of them
	 */
	static Set<INode> nodesWithRouteTo(Set<INode> targets, Map<INode, Set<INode>> graph, Set<INode> separators) {
		Set<INode> reached = new HashSet<INode>();
		Queue<INode> queue = new LinkedList<INode>();
		for (INode target : targets) {
			if (!separators.contains(target) && reached.add(target)) {
				queue.add(target);
			}
		}
		while (!queue.isEmpty()) {
			Set<INode> neighbours = graph.get(queue.poll());
			if (neighbours == null) {
				continue;
			}
			for (INode neighbour : neighbours) {
				if (reached.add(neighbour) && !separators.contains(neighbour)) {
					queue.add(neighbour);
				}
			}
		}
		return reached;
	}
}
