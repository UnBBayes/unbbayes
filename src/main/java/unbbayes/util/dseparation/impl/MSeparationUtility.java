package unbbayes.util.dseparation.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.util.Debug;
import unbbayes.util.dseparation.IDSeparationUtility;

/**
 * @author Shou Matsumoto Checks d-separation criterion using moral separation
 *         (m-separation) criterion, proposed by Lauritzen, Dawid, Larsen and
 *         Leimer (1990), which is proven to be equivalent to d-separation
 *         criteria.
 * 
 *         Basic steps (given sets X, Y and the separator S):
 * 
 *         1 - generate a graph containing only X, Y, Z and their ancestors. 2 -
 *         turn the graph moral (connect/marry nodes having a common child) 3 -
 *         eliminate edge orientation 4 - if every single path connecting X to Y
 *         is blocked by S, then S d-separates X to Y
 * 
 */
public class MSeparationUtility implements IDSeparationUtility {

	/**
	 * Key to be used by {@link Network#getProperty(String)} of
	 * {@link #getShortestPathCacheHolder()}
	 */
	public static final String SHORTEST_PATH_CACHE_PROPERTY_KEY = MSeparationUtility.class
			.getName() + "#SHORTEST_PATH_CACHE_PROPERTY_KEY";

	private boolean isShortestPathOnly = false;
	private Network shortestPathCacheHolder;

	private boolean useDijkstra = false;

	/**
	 * Default constructor. It's protected in order to simplify inheritance.
	 */
	protected MSeparationUtility() {
		super();
	}

	/**
	 * Default constructor method.
	 * 
	 * @return a new instance of MSeparationutility
	 */
	public static MSeparationUtility newInstance() {
		return new MSeparationUtility();
	}

	/**
	 * Builds a map containing a temporally reference to all adjacent nodes,
	 * given a key node. It is used to represent a undirected graph.
	 * 
	 * <br/>
	 * <br/>
	 * 
	 * Mapping model: node (key) --<<mapped to>>--> set of all adjacent nodes
	 * obtained by {@link INode#getParentNodes()} and
	 * {@link INode#getChildNodes()}. Please, notice that
	 * {@link INode#getAdjacentNodes()} shall not be used, because this list
	 * will be changed during
	 * {@link unbbayes.prs.bn.JunctionTreeAlgorithm#run()} when moralization and
	 * triangulation is performed (so, using {@link INode#getAdjacentNodes()}
	 * during moralization and triangulation may cause unexpected behavior).
	 * 
	 * <br/>
	 * <br/>
	 * 
	 * It also guarantees that the map is "closed" (destination nodes are also
	 * keys). I.E. if "key" is mapped to "node", then "node" must be a key in
	 * this map too.
	 * 
	 * <br/>
	 * <br/>
	 * 
	 * It does not go down/up recursively (so that it guarantees only the nodes
	 * within the parameter is mapped).
	 * 
	 * @param allKeys
	 * 
	 * @see INode#getParentNodes()
	 * @see INode#getChildNodes()
	 */
	public Map<INode, Set<INode>> buildClosedAdjacentNodeMap(
			Set<INode> allKeys) {
		Map<INode, Set<INode>> ret = new HashMap<>();

		for (INode key : allKeys) {

			// build up the adjacent set
			Set<INode> adjacents = new HashSet<>();
			// add parents
			for (INode node : key.getParentNodes()) {
				// make sure only those nodes within allKeys are mapped
				if (allKeys.contains(node)) {
					adjacents.add(node);
				}
			}
			// add children
			for (INode node : key.getChildNodes()) {
				// make sure only those nodes within allKeys are mapped
				if (allKeys.contains(node)) {
					adjacents.add(node);
				}
			}
			ret.put(key, adjacents);
		}
		return ret;
	}

	/**
	 * If a node has a common child, make them adjacent (marry them - this is
	 * something moral).
	 * 
	 * It also guarantees that the map is "closed" (destination nodes are also
	 * keys). I.E. if "key" is mapped to "node", then "node" must be a key in
	 * this map too.
	 * 
	 * @param closedAdjacentNodeMap
	 *            : OBS. in/out parameter.
	 * @return same as closedAdjacentNodeMap
	 */
	public Map<INode, Set<INode>> makeItMoral(
			Map<INode, Set<INode>> closedAdjacentNodeMap) {

		// for each key (all nodes inside this "closed" map), marry the parents
		for (INode key : closedAdjacentNodeMap.keySet()) {

			// obtain all parents (Note: they might not be mapped by
			// closedAdjacentNodeMap)
			List<INode> parents = key.getParentNodes();

			// marries the parents 2-by-2
			for (int i = 0; i < parents.size() - 1; i++) {
				// extracts one of the parents and its mapping
				INode parent1 = parents.get(i);
				Set<INode> setForParent1 = closedAdjacentNodeMap.get(parent1);
				if (setForParent1 == null) {
					// if this parent is not mapped, no need to marry it (we
					// must retain the map "closed")
					continue;
				}
				// get the other pair
				for (int j = i + 1; j < parents.size(); j++) {
					// extracts the other the parent and its mapping
					INode parent2 = parents.get(j);
					Set<INode> setForParent2 = closedAdjacentNodeMap
							.get(parent2);
					if (setForParent2 == null) {
						// if this parent is not mapped, no need to marry
						continue;
					}
					// we are sure now that both parents are mapped, so the map
					// remains "closed"
					// make them adjacent each other
					setForParent1.add(parent2);
					setForParent2.add(parent1);
				}
			}
		}

		return closedAdjacentNodeMap;
	}

	/**
	 * Performs a simple depth-first search.
	 * 
	 * @param processedPath
	 *            (input): registers the already visited nodes, in order to
	 *            prevent cycle. Not null.
	 * @param nodesNotToContain
	 *            : nodes that a returned path should not contain. The algorithm
	 *            will ignore It is concatenated to the return list, as a
	 *            prefix.
	 * @param maxRoutes
	 *            : maximum number of routes to obtain.
	 * @param deadNodes
	 *            : nodes that we are certain that there is no route to setTo,
	 *            for the upper scope.
	 */
	private List<List<INode>> getRoutesRec(INode from, Set<INode> setTo,
			Map<INode, Set<INode>> closedAdjacentNodeMap,
			List<INode> processedPath, Set<INode> nodesNotToContain,
			int maxRoutes, Set<INode> deadNodes) {

		// Initialize the return value
		List<List<INode>> ret = new ArrayList<>();

		// no routes to find
		if (maxRoutes <= 0) {
			return ret;
		}

		// mark the current node as "evaluated", but don't use processedPath
		// directly, since we don't want it to be an output parameter
		List<INode> processingPath = new ArrayList<>(processedPath);
		processingPath.add(from);

		// initialize the set of adjacent nodes
		Collection<INode> adjacents = null;
		if (closedAdjacentNodeMap != null) {
			// if we have a pre-defined adjacency map, use it.
			// use a new collection, so that we won't change the original.
			// we can use an array list for fast iteration
			// because the adjacency map won't contain duplicates
			adjacents = new ArrayList<>(closedAdjacentNodeMap.get(from));
		} else {
			// since we don't have an adjacency map, assume as a directed graph
			// (use only children).
			// use a set because it may contain duplicates
			adjacents = new HashSet<>(from.getChildNodes());
		}
		// adjacents in the processingPath causes a cycle. Ignore them.
		adjacents.removeAll(processingPath);
		// since no path should contain nodes within nodesNotToContain,
		// we should ignore such adjacent nodes
		adjacents.removeAll(nodesNotToContain);

		// initialize a set of dead nodes for my scope
		// note that if a node is dead for my scope (currently processing path),
		// it may not be dead for my upper scope (another path)
		// that's why I must create deadNodes for my scope
		Set<INode> deadNodesForMyScope = new HashSet<>(deadNodes);
		adjacents.removeAll(deadNodesForMyScope);

		// iterate on adjacent nodes first to find short paths
		// before trying recursive calls
		for (INode adjacent : adjacents) {
			if (setTo.contains(adjacent)) {
				// path found!
				List<INode> path = new ArrayList<>(processingPath);
				path.add(adjacent);
				ret.add(path);
				maxRoutes--;
			} else {
				// run recursive
				List<List<INode>> rec = this.getRoutesRec(adjacent, setTo,
						closedAdjacentNodeMap, processingPath, nodesNotToContain,
						maxRoutes, deadNodesForMyScope);

				if (rec.isEmpty()) {
					// we recursively know that there is no path from adjacent to
					// setTo, so, it is dead
					deadNodesForMyScope.add(adjacent);
				} else {
					ret.addAll(rec);
					maxRoutes -= rec.size();
				}
			}
			// maxRoutes has exceeded
			if (maxRoutes <= 0) {
				break;
			}
		}

		return ret;
	}
	

	/**
	 * Does the {@link #getRoutes(INode, INode, Map)} recursively
	 * with depth-first search.
	 * {@link #isShortestPathOnly()} will be considered.
	 * 
	 * @param processedPath
	 *            (input): registers the already visited nodes, in order to
	 *            prevent cycle. Not null.
	 * @param nodesNotToContain
	 *            : nodes that a returned path should not contain. The algorithm
	 *            will ignore It is concatenated to the return list, as a
	 *            prefix.
	 * @param maxRoutes
	 *            : maximum number of routes to obtain.
	 * @param deadNodes
	 *            : nodes that we are certain that there is no route to setTo,
	 *            for the upper scope.
	 * @deprecated use {@link #getRoutesRec(INode, Set, Map, List, Set, int, Set)}
	 * and {@link #buildDijkstraAdjacencyMap(Map, INode, Set, Set)}
	 */
	private List<List<INode>> getShortestRoutesDFSRec(INode from, Set<INode> setTo,
			Map<INode, Set<INode>> closedAdjacentNodeMap,
			List<INode> processedPath, Set<INode> nodesNotToContain,
			int maxRoutes, Set<INode> deadNodes) {

		// Initialize the return value
		List<List<INode>> ret = new ArrayList<>();

		// no routes to find
		if (maxRoutes <= 0) {
			return ret;
		}

		// mark the current node as "evaluated", but don't use processedPath
		// directly, since we don't want it to be an output parameter
		List<INode> processingPath = new ArrayList<>(processedPath);
		processingPath.add(from);

		// initialize the set of adjacent nodes
		Collection<INode> adjacents = null;
		if (closedAdjacentNodeMap != null) {
			// if we have a pre-defined adjacency map, use it.
			// use a new collection, so that we won't change the original.
			// we can use an array list for fast iteration
			// because the adjacency map won't contain duplicates
			adjacents = new ArrayList<>(closedAdjacentNodeMap.get(from));
		} else {
			// since we don't have an adjacency map, assume as a directed graph
			// (use only children).
			// use a set because it may contain duplicates
			adjacents = new HashSet<>(from.getChildNodes());
		}
		// adjacents in the processingPath causes a cycle. Ignore them.
		adjacents.removeAll(processingPath);
		// since no path should contain nodes within nodesNotToContain,
		// we should ignore such adjacent nodes
		adjacents.removeAll(nodesNotToContain);

		// initialize a set of dead nodes for my scope
		// note that if a node is dead for my scope (currently processing path),
		// it may not be dead for my upper scope (another path)
		// that's why I must create deadNodes for my scope
		Set<INode> deadNodesForMyScope = new HashSet<>(deadNodes);
		adjacents.removeAll(deadNodesForMyScope);

		// iterate on adjacent nodes first to find short paths
		// before trying recursive calls
		for (INode adjacent : adjacents) {
			if (setTo.contains(adjacent)) {
				// path found!
				List<INode> path = new ArrayList<>(processingPath);
				path.add(adjacent);
				ret.add(path);
				maxRoutes--;

				// maxRoutes has exceeded
				if (maxRoutes <= 0) {
					break;
				}
			}
		} // end of immediate adjacent

		// no more routes to find
		if (maxRoutes <= 0) {
			return ret;
		}

		// Check if we should only consider shortest paths
		if (isShortestPathOnly()
				// check if we found something already
				&& !ret.isEmpty()) {
			// Found some path with length 1 from current node.
			// Following depth-first search won't find paths shorter than 1,
			// so just return current path.
			return ret;
		}

		// we already handled direct adjacents.
		// remove them from the scope of depth-first recursive calls
		adjacents.removeAll(setTo);

		// Run depth-first recursive calls.
		// I'm using a separate loop for a better control of
		// shortest path and max routes
		for (INode adjacent : adjacents) {
			// Note: there's no need to check for dead nodes again
			// because we already removed them from adjacents
			// and adjacents has no duplicates.

			// run recursive
			List<List<INode>> rec = this.getShortestRoutesDFSRec(adjacent, setTo,
					closedAdjacentNodeMap, processingPath, nodesNotToContain,
					maxRoutes, deadNodesForMyScope);

			if (rec.isEmpty()) {
				// we recursively know that there is no path from adjacent to
				// setTo, so, it is dead
				deadNodesForMyScope.add(adjacent);
			} else {
				ret.addAll(rec);
			}
		}

		// consider the shortest paths if flag is on
		// or if exceeded the max.
		if (!ret.isEmpty() // ignore if empty
				&& (isShortestPathOnly() || (ret.size() > maxRoutes))) {

			// sort the list to get the shortest paths first
			Collections.sort(ret, Comparator.comparing(List::size));

			if (isShortestPathOnly()) {
				// 1st path is the shortest.
				// Note: ret cannot be empty here.
				int shortestSize = ret.get(0).size();
				// remove all paths that are larger than the shortest.
				// i.e., keep only the paths with size equal to the shortest
				return ret.stream()
						// filter out those with larger sizes
						.filter(path -> path.size() <= shortestSize)
						// return the filtered list
						.collect(Collectors.toList());
			} else {
				// just return the N shortest paths
				return ret.subList(0, maxRoutes);
			}
		}

		return ret;
	}

	/**
	 * Obtains a set of path/routes between two nodes, including themselves.
	 * Cycles and auto-relationships are not counted as new routes.
	 * 
	 * @param from
	 *            : a node to start from
	 * @param to
	 *            : a destination node
	 * @param closedAdjacentNodeMap
	 *            : a map indicating all node's adjacency.
	 * @param nodesNotToContain
	 *            : nodes that a returned path should not contain. The algorithm
	 *            will ignore a path if it contains any node within it. If set
	 *            to null, this method will start using
	 *            {@link INode#getChildren()} to build a directed path.
	 * @param maxRoutes
	 *            : maximum number of routes to obtain.
	 * @return : a set of all path from "from" to "to". The path is represented
	 *         as a list containing all nodes included in the path. Since it is
	 *         a list, it stores the visit order as well.
	 */
	public Set<List<INode>> getRoutes(INode from, INode to,
			Map<INode, Set<INode>> closedAdjacentNodeMap,
			Set<INode> nodesNotToContain, int maxRoutes) {
		Set<INode> singleSet = new HashSet<>(1);
		singleSet.add(to);
		return this.getRoutes(from, singleSet, closedAdjacentNodeMap,
				nodesNotToContain, maxRoutes);
	}

	/**
	 * Obtains a set of path/routes between two nodes, including themselves.
	 * Cycles are not counted as new routes.
	 * 
	 * @param from
	 *            : a node to start from
	 * @param setTo
	 *            : a set of possible destination node. A returning path will
	 *            contain (only) one node within setTo at the end of path.
	 * @param closedAdjacentNodeMap
	 *            : a map indicating all node's adjacency. If set to null, this
	 *            method will start using {@link INode#getChildren()} to build a
	 *            directed path.
	 * @param nodesNotToContain
	 *            : nodes that a returned path should not contain. The algorithm
	 *            will ignore a path if it contains any node within it.
	 * @param maxRoutes
	 *            : maximum number of routes to obtain.
	 * @return : a set of all path from "from" to "to". The path is represented
	 *         as a list containing all nodes included in the path. Since it is
	 *         a list, it stores the visit order as well.
	 * @see #isShortestPathOnly()
	 * @see #buildShortestPathAdjacencyMap(INode, Set, Map, Set)
	 */
	public Set<List<INode>> getRoutes(INode from, Set<INode> setTo,
			Map<INode, Set<INode>> closedAdjacentNodeMap,
			Set<INode> nodesNotToContain, int maxRoutes) {

		// treating special case: auto-relationship ("from" is adjacent to
		// itself and from == to)
		if (setTo.contains(from)) {
			throw new IllegalArgumentException("from == to");
		}

		// the method should not throw null pointer exception because of nodes
		// to be ignored
		// so, initialize it
		if (nodesNotToContain == null) {
			nodesNotToContain = new HashSet<>();
		}

		if (isShortestPathOnly() && isUseDijkstra()) {
			/*
			 * Run Dijkstra algorithm to create an adjacency map that represents
			 * the network containing only the arcs that leads to the shortest
			 * path. Then, run depth-first search to find all the paths from the
			 * origin to the target in such network.
			 */
			closedAdjacentNodeMap = buildDijkstraAdjacencyMap(
					closedAdjacentNodeMap, from, setTo, nodesNotToContain);

			// recursive depth-first search
			return this
					.getRoutesRec(from, setTo, closedAdjacentNodeMap,
							new ArrayList<>(), nodesNotToContain, maxRoutes,
							new HashSet<>())
					.stream().collect(Collectors.toSet());
		}

		// recursive depth-first search with "current path" set to empty.
		// this is an old implementation that tries to find shortest path
		// with depth-first-search (inefficient).
		return this.getShortestRoutesDFSRec(from, setTo, closedAdjacentNodeMap,
				new ArrayList<>(), nodesNotToContain, maxRoutes,
				new HashSet<>()).stream().collect(Collectors.toSet());
	}

	/**
	 * Runs Dijkstra's algorithm to associate each node with a metric of
	 * distance from the origin. These metrics will be stored in a cache if
	 * applicable (see {@link #getShortestPathCacheHolder()}). The pseudocode
	 * is:
	 * 
	 * <pre>
	 * 1  function Dijkstra(Graph, source):
	 * 2      dist[source] ← 0                           // Initialization
	 * 3
	 * 4      create vertex priority queue Q
	 * 5
	 * 6      for each vertex v in Graph:          
	 * 7          if v ≠ source
	 * 8              dist[v] ← INFINITY                 // Unknown distance from source to v
	 * 9              prev[v] ← UNDEFINED                // Predecessor of v
	 * 10
	 * 11         Q.add_with_priority(v, dist[v])
	 * 12
	 * 13
	 * 14     while Q is not empty:                      // The main loop
	 * 15         u ← Q.extract_min()                    // Remove and return best vertex
	 * 16         for each neighbor v of u:              // only v that are still in Q
	 * 17             alt ← dist[u] + length(u, v)
	 * 18             if alt < dist[v]
	 * 19                 dist[v] ← alt
	 * 20                 prev[v] ← u
	 * 21                 Q.decrease_priority(v, alt)
	 * 22
	 * 23     return dist, prev
	 * </pre>
	 * 
	 * @param originalAdjacencyMap
	 *            : a map indicating all node's adjacency.
	 * @param origin
	 *            : for each node, the distance to this node will be calculated.
	 * @param destinations
	 *            : a set of possible destination node. A returning path will
	 *            contain (only) one node within setTo at the end of path.
	 * @param nodesNotToContain
	 *            : nodes that a returned path should not contain. The algorithm
	 *            will ignore a path if it contains any node within it.
	 * @return a map from known nodes to a number indicating its distance to the
	 *         origin node.
	 * 
	 * @see #buildShortestPathAdjacencyMap(INode, Set, Map, Set)
	 * @see #getShortestPathCacheHolder()
	 * @see {@link #SHORTEST_PATH_CACHE_PROPERTY_KEY}
	 * @see #buildDirectedAdjacencyMap(Collection)
	 */
	protected Map<INode, Set<INode>> buildDijkstraAdjacencyMap(
			Map<INode, Set<INode>> originalAdjacencyMap, INode origin,
			Set<INode> destinations, Set<INode> nodesNotToContain) {
		

		if (originalAdjacencyMap == null) {
			// create an adjacency map based on INode#getChildNodes()
			originalAdjacencyMap = buildDirectedAdjacencyMap(
					Collections.singleton(origin));
		}

		// the object to return
		Map<INode, Set<INode>> ret = new HashMap<>();
		Map<INode, Float> distances = new HashMap<>();

		// check cache if applicable

		// 2 dist[source] ← 0
		// 4 create vertex priority queue Q
		// 6 for each vertex v in Graph:
		// ignore nodesNotToContain
		// 7 if v ≠ source
		// 8 dist[v] ← INFINITY
		// 9 prev[v] ← UNDEFINED
		// 11 Q.add_with_priority(v, dist[v])
		// 14 while Q is not empty:
		// 15 u ← Q.extract_min()
		// 16 for each neighbor v of u:
		// ignore nodesNotToContain
		// 17 alt ← dist[u] + length(u, v)
		// 18 if alt < dist[v]
		// 19 dist[v] ← alt
		// 20 prev[v] ← u
		// 21 Q.decrease_priority(v, alt)

		// 23 return dist, prev
		// save cache if applicable
		
		// TODO implement the method
		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * Builds an adjacency map (a map from a node to its adjacents -- i.e. other
	 * nodes connected by an arc) from {@link INode#getChildNodes()}. This is
	 * different from {@link #buildClosedAdjacentNodeMap(Set)} because
	 * {@link #buildClosedAdjacentNodeMap(Set)} represents an undirected graph,
	 * while this method will generate a directed graph.
	 * 
	 * @param nodes
	 *            : the nodes to consider
	 * @return a new adjacency map.
	 * @see #buildShortestPathAdjacencyMap(INode, Set, Map, Set)
	 */
	protected Map<INode, Set<INode>> buildDirectedAdjacencyMap(
			Collection<INode> nodes) {

		// basic assertion
		if (nodes == null || nodes.isEmpty()) {
			return Collections.emptyMap();
		}

		// prepare the map to return
		Map<INode, Set<INode>> ret = new HashMap<>();

		// keep track of unvisited nodes.
		// I'm using a set instead of a queue to avoid duplicates.
		Set<INode> unvisitedNodes = new HashSet<>(nodes);
		// iterate until there's no more unvisited nodes
		while (!unvisitedNodes.isEmpty()) {
			// pop a node from the queue
			INode currentNode = unvisitedNodes.iterator().next();
			unvisitedNodes.remove(currentNode);

			// extract the children
			Set<INode> children = new HashSet<>(currentNode.getChildNodes());

			// add the mapping to current node to all children
			ret.put(currentNode, children);

			// push all children to queue
			unvisitedNodes.addAll(children);
		}

		return ret;
	}

	/**
	 * Obtains a set of path/routes between two nodes, including themselves.
	 * Cycles are not counted as new routes. This is equals to
	 * {@link #getRoutesRec(INode, INode, Map, List, null)}
	 * 
	 * @param from
	 *            : a node to start from
	 * @param to
	 *            : a destination node
	 * @param closedAdjacentNodeMap
	 *            : a map indicating all node's adjacency. a path if it contains
	 *            any node within it. If set to null, this method will start
	 *            using {@link INode#getChildren()} to build a directed path.
	 * @return : a set of all path from "from" to "to". The path is represented
	 *         as a list containing all nodes included in the path. Since it is
	 *         a list, it stores the visit order as well.
	 */
	public Set<List<INode>> getRoutes(INode from, INode to,
			Map<INode, Set<INode>> closedAdjacentNodeMap) {
		return this.getRoutes(from, to, closedAdjacentNodeMap, null,
				Integer.MAX_VALUE);
	}

	/**
	 * Obtains a set of path/routes between two nodes, including themselves.
	 * This is the same as calling {@link #getRoutes(INode, INode, Map)} setting
	 * the Map as null. Cycles are not counted as new routes.
	 * 
	 * @param from
	 *            : a node to start from
	 * @param to
	 *            : a destination node If set to null, this method will start
	 *            using {@link INode#getChildren()} to build a directed path.
	 * @return : a set of all path from "from" to "to". The path is represented
	 *         as a list containing all nodes included in the path. Since it is
	 *         a list, it stores the visit order as well.
	 * @see #getRoutes(INode, INode, Map)
	 */
	public Set<List<INode>> getRoutes(INode from, INode to) {
		return this.getRoutes(from, to, null, null, Integer.MAX_VALUE);
	}

	/**
	 * Obtains recursively all ancestors of a given node. I just don't want a
	 * public method to be recursive... Don't ask me why.
	 * 
	 * @param node
	 * @param nodesToStop
	 *            : the recursive search for further ancestors will stop if any
	 *            of those nodes are detected as direct ancestor. Only the
	 *            current recursion will stop, so, only the nodes which are
	 *            exclusively ancestors of nodesToStop will be ignored.
	 * @param visited
	 *            : nodes that were visited already. This will be used to avoid
	 *            cycles.
	 * @return set of nodes
	 */
	private Set<INode> getAllAncestorsRec(INode node, Set<INode> nodesToStop,
			Set<INode> visited) {
		Set<INode> ret = new HashSet<>();
		try {
			if (visited.contains(node)) {
				throw new IllegalArgumentException(
						"Cycle found at " + node + ". Visited: " + visited);
			}
			visited.add(node);
			for (INode parent : node.getParentNodes()) {
				if (!nodesToStop.contains(parent)) {
					ret.add(parent);
					ret.addAll(this.getAllAncestorsRec(parent, nodesToStop,
							new HashSet<>(visited)));
				}
			}
		} catch (NullPointerException npe) {
			// we can assume that there is no parent...
			Debug.println(this.getClass(), npe.getMessage(), npe);
		}
		return ret;
	}

	/**
	 * Obtains recursively all descendants of a given node. I just don't want a
	 * public method to be recursive... Don't ask me why.
	 * 
	 * @param node
	 * @param nodesToStop
	 *            : the recursive search for further descendants will stop if
	 *            any of those nodes are detected. Only the current recursion
	 *            will stop, so, only the nodes which are exclusively
	 *            descendants of nodesToStop will be ignored.
	 * @param visitor
	 *            : visitor to be executed when any of nodesToStop is detected.
	 *            A node inside nodesToStop will be passed as argument. The
	 *            returned value will be added to return. Set it to null if
	 *            nothing must be done.
	 * @return set of nodes
	 */
	private Set<INode> getAllDescendantsRec(INode node, Set<INode> nodesToStop,
			MSeparationUtilityNodeVisitor<? extends Collection<INode>> visitor) {
		Set<INode> ret = new HashSet<>();
		try {
			for (INode child : node.getChildNodes()) {
				if (!nodesToStop.contains(child)) {
					ret.add(child);
					ret.addAll(this.getAllDescendantsRec(child, nodesToStop,
							visitor));
				} else if (visitor != null) {
					Collection<INode> c = visitor.visit(child);
					if (c != null) {
						ret.addAll(c);
					}
				}
			}
		} catch (NullPointerException npe) {
			// we can assume that there is no parent...
			Debug.println(this.getClass(), npe.getMessage(), npe);
		}
		return ret;
	}

	/**
	 * Method to get all ancestors of a given set of nodes. It is equivalent to
	 * {@link #getAllAncestors(Set, null)}
	 * 
	 * @see #getAllAncestors(Set, Set)
	 * @param nodes
	 *            : nodes to be analyzed.
	 * @return : a set of nodes
	 */
	public Set<INode> getAllAncestors(Set<INode> nodes) {
		return this.getAllAncestors(nodes, null);
	}

	/**
	 * Method to get all ancestors of a given set of nodes.
	 * 
	 * @param nodes
	 *            : nodes to be analyzed.
	 * @param nodesToStop
	 *            : the recursive search for further ancestors will stop if any
	 *            of those nodes are detected as direct ancestor. Only the
	 *            current recursion will stop, so, only the nodes which are
	 *            exclusively ancestors of nodesToStop will be ignored.
	 * @return : a set of nodes not including nodesToStop and their unique
	 *         ancestors (nodes which are ancestors of only nodesToStop)
	 */
	protected Set<INode> getAllAncestors(Set<INode> nodes,
			Set<INode> nodesToStop) {
		Set<INode> ret = new HashSet<>();
		if (nodesToStop == null) {
			nodesToStop = new HashSet<>(0);
		}
		for (INode node : nodes) {
			// searches recursivelly
			ret.addAll(this.getAllAncestorsRec(node, nodesToStop,
					new HashSet<>()));
		}
		return ret;
	}

	/**
	 * Method to get all descendants of a given set of nodes.
	 * 
	 * @param nodes
	 *            : nodes to be analyzed.
	 * @return : a set of nodes not including nodesToStop and their unique
	 *         descendants (nodes which are descendants of only nodesToStop)
	 */
	public Set<INode> getAllDescendants(Set<INode> nodes) {
		return this.getAllDescendants(nodes, null, null);
	}

	/**
	 * Method to get all descendants of a given set of nodes.
	 * 
	 * @param nodes
	 *            : nodes to be analyzed.
	 * @param nodesToStop
	 *            : the recursive search for further descendants will stop if
	 *            any of those nodes are detected. Only the current recursion
	 *            will stop, so, only the nodes which are exclusively
	 *            descendants of nodesToStop will be ignored. Using null to this
	 *            param will make this method to find all descendants
	 * @param visitor
	 *            : visitor to be executed when any of nodesToStop is detected.
	 *            A node inside nodesToStop will be passed as argument and its
	 *            return will be added to return. Set it to null if nothing must
	 *            be done.
	 * @return : a set of nodes not including nodesToStop and their unique
	 *         descendants (nodes which are descendants of only nodesToStop)
	 */
	protected Set<INode> getAllDescendants(Set<INode> nodes,
			Set<INode> nodesToStop,
			MSeparationUtilityNodeVisitor<? extends Collection<INode>> visitor) {
		Set<INode> ret = new HashSet<>();
		if (nodesToStop == null) {
			nodesToStop = new HashSet<>(0);
		}
		for (INode node : nodes) {
			// searches recursivelly
			ret.addAll(this.getAllDescendantsRec(node, nodesToStop, visitor));
		}
		return ret;
	}

	/**
	 * Checks if container contains at least one element in contents.
	 * 
	 * @param container
	 * @param content
	 * @return true if exists a element in contents which is in container. False
	 *         otherwise.
	 */
	private boolean containsAtLeastOneOf(Collection<INode> container,
			Collection<INode> contents) {
		for (Object content : contents) {
			if (container.contains(content)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Checks if the nodes within "from" are m-separated from nodes from "to",
	 * given a set of "separators".
	 * 
	 * Lauritzen, Dawid, Larsen and Leimer (1990), says that m-separation is
	 * equivalent to d-separation.
	 * 
	 * @param consideredNodes
	 *            : NOT USED BY THIS IMPLEMENTATION (since it uses only the
	 *            parents/children of the nodes)
	 * @param from
	 *            : set 1 of nodes which m-separation is going to be tested
	 * @param to
	 *            : set 2 of nodes which m-separation is going to be tested
	 * @param separators
	 *            : set of separators.
	 * @return : true if "from" is m-separated with "to" given "separators".
	 *         False otherwise.
	 */
	public boolean isDSeparated(Set<INode> consideredNodes, Set<INode> from,
			Set<INode> to, Set<INode> separators) {

		// lets guarantee that no input parameters are changed after method
		// execution
		if (from != null) {
			from = new HashSet<>(from);
		} else {
			from = new HashSet<>(0);
		}
		if (to != null) {
			to = new HashSet<>(to);
		} else {
			to = new HashSet<>(0);
		}
		if (separators != null) {
			separators = new HashSet<>(separators);
		} else {
			separators = new HashSet<>(0);
		}

		// initial check
		if (from.isEmpty()) {
			return false;
		}
		if (to.isEmpty()) {
			return false;
		}

		// start m-separation algorithm

		// step 1 - use only nodes within "from", "to", "separators" and their
		// ancestors.
		Map<INode, Set<INode>> mapRepresentingNonOrientedGraph = this
				.buildMarkovNetMap(from, to, separators);

		/*
		 * Optimization attempts: #1 - If a node n has the i-th adjacent node
		 * A(n,i) with no active path to query node, no adjacent node A(n,j) as
		 * j != i has an active path to query node passing by A(n,i). So, there
		 * is no need to test such path again. #2 - Ancestors and descendants of
		 * query nodes are not d-separated if they are not blocked by a finding.
		 * So, we do not have to test d-separation for a) ancestors of queries
		 * which are not ancestors of findings; b) descendants of queries which
		 * are not descendants of findings. #3 - If a child node is a query or a
		 * finding, its parent's moralyzed path will exist at any testing
		 * context (no matter what nodes are being tested; those nodes would be
		 * moralyzed). #4 - Since we are testing path existence (path with no
		 * findings blocking its way), we can assume that if a node n has an
		 * active path to query, any node having an active path to n has also an
		 * active path to query. In that case, n may be considered as query node
		 * as well (having a path to n means directly that there is a path to
		 * query too).
		 */

		// optimization attempt #2 and #4
		to.addAll(this.getAllAncestors(to, separators));

		// optimization attempt #2 and #4 and some initializations for #3
		Set<INode> reachableSeparators = new HashSet<>();
		to.addAll(this.getAllDescendants(to, separators,
				new MSeparationUtilityNodeVisitor<Set<INode>>(
						reachableSeparators) {
					public Collection<INode> visit(INode... param) {
						// we are just adding to set reachableSeparators the
						// findings that are reachable from query.
						// we assume param[0] is the finding which
						// getAllDescendants above has detected.
						// reachableSeparators will be used after this in order
						// to do optimization attempt #3
						this.attribute.add(param[0]);
						// attribute is reachableSeparators
						return Collections.emptyList(); // do nothing else
					}
				}));

		/*
		 * optimization attempt #3 Since param is a finding which is a
		 * descendant of query, this means that this finding has at least 1
		 * parent which has an active path to query. Since every ancestors of
		 * findings are present for every possible contexts at m-separation
		 * algorithm, and all parents of this finding are moralyzed (connected),
		 * all ancestors of this finding has an active path to query as well if
		 * they have an active path to any parent of this finding.
		 */
		to.addAll(this.getAllAncestors(reachableSeparators, separators));

		// we should not test a path going to itself. If there is, it is
		// obviously not d-separated
		if (this.containsAtLeastOneOf(to, from)) {
			return false;
		}

		// step 4 - if each path between "from" and "to" are blocked by any
		// "separator", the graph is m-separated
		// TODO optimize this, since this is becoming a very heavy procedure...
		for (INode nodeFrom : from) {
			if (!this.getRoutes(nodeFrom, to, mapRepresentingNonOrientedGraph,
					separators, 1).isEmpty()) {
				return false;
			}
		}

		// all paths between "from" and "to" are blocked by "separators", so, it
		// is m-separated
		return true;
	}

	/**
	 * 
	 * @param from
	 * @param to
	 * @param separators
	 * @return a non-oriented network representation (adjacency map) of this
	 *         graph containing nodes in from, to, separators, and all their
	 *         ancestors. The adjacency map will also consider moralization.
	 */
	public Map<INode, Set<INode>> buildMarkovNetMap(Set<INode> from,
			Set<INode> to, Set<INode> separators) {

		// we assume a Set will prevent adding same nodes
		Set<INode> usedNodes = new HashSet<>();
		usedNodes.addAll(from);
		usedNodes.addAll(to);
		usedNodes.addAll(separators);
		usedNodes.addAll(this.getAllAncestors(from));
		usedNodes.addAll(this.getAllAncestors(to));
		usedNodes.addAll(this.getAllAncestors(separators));

		// step 2 & 3 - create a non-oriented representation of this graph
		// (containing only usedNodes)
		Map<INode, Set<INode>> mapRepresentingNonOrientedGraph = this
				.buildClosedAdjacentNodeMap(usedNodes);

		// step 2 & 3 - make it moral: propose parents' marriage...
		return this.makeItMoral(mapRepresentingNonOrientedGraph);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.util.dseparation.IDSeparationUtility#getAllDSeparatedNodes(java.
	 * util.Set, java.util.Set, java.util.Set)
	 */
	public Set<INode> getAllDSeparatedNodes(Set<INode> consideredNodes,
			Set<INode> from, Set<INode> separators) {

		Set<INode> ret = new HashSet<>();

		// lets guarantee that no input parameters are changed after method
		// execution
		if (from != null) {
			from = new HashSet<>(from);
		} else {
			from = new HashSet<>(0);
		}
		if (consideredNodes != null) {
			consideredNodes = new HashSet<>(consideredNodes);
		} else {
			consideredNodes = new HashSet<>(0);
		}
		if (separators != null) {
			separators = new HashSet<>(separators);
		} else {
			separators = new HashSet<>(0);
		}

		// initial check
		if (from.isEmpty()) {
			return ret;
		}
		if (consideredNodes.isEmpty()) {
			return ret;
		}

		// start m-separation algorithm

		// step 1 - use only nodes within "from", "consideredNodes",
		// "separators" and their ancestors.
		// we assume a Set will prevent adding same nodes
		Set<INode> usedNodes = new HashSet<>(); 
		usedNodes.addAll(from);
		usedNodes.addAll(consideredNodes);
		usedNodes.addAll(separators);
		usedNodes.addAll(this.getAllAncestors(from));
		usedNodes.addAll(this.getAllAncestors(consideredNodes));
		usedNodes.addAll(this.getAllAncestors(separators));

		// step 2 & 3 - create a non-oriented representation of this graph
		// (containing only usedNodes)
		Map<INode, Set<INode>> mapRepresentingNonOrientedGraph = this
				.buildClosedAdjacentNodeMap(usedNodes);

		// step 2 & 3 - make it moral: propose parents' marriage...
		mapRepresentingNonOrientedGraph = this
				.makeItMoral(mapRepresentingNonOrientedGraph);

		/*
		 * Optimization attempts: #1 - If a node n has the i-th adjacent node
		 * A(n,i) with no active path to query node, no adjacent node A(n,j) as
		 * j != i has an active path to query node passing by A(n,i). So, there
		 * is no need to test such path again. #2 - Ancestors and descendants of
		 * query nodes are not d-separated if they are not blocked by a finding.
		 * So, we do not have to test d-separation for a) ancestors of queries
		 * which are not ancestors of findings; b) descendants of queries which
		 * are not descendants of findings. #3 - If a child node is a query or a
		 * finding, its parent's moralyzed path will exist at any testing
		 * context (no matter what nodes are being tested; those nodes would be
		 * moralyzed). #4 - Since we are testing path existence (path with no
		 * findings blocking its way), we can assume that if a node n has an
		 * active path to query, any node having an active path to n has also an
		 * active path to query. In that case, n may be considered as query node
		 * as well (having a path to n means directly that there is a path to
		 * query too).
		 */

		// optimization attempt #2 and #4
		from.addAll(this.getAllAncestors(from, separators));

		// optimization attempt #2 and #4 and some initializations for #3
		Set<INode> reachableSeparators = new HashSet<>();
		from.addAll(this.getAllDescendants(from, separators,
				new MSeparationUtilityNodeVisitor<Set<INode>>(
						reachableSeparators) {
					public Collection<INode> visit(INode... param) {
						// we are just adding to set reachableSeparators the
						// findings that are reachable from query.
						// we assume param[0] is the finding which
						// getAllDescendants above has detected.
						// reachableSeparators will be used after this in order
						// to do optimization attempt #3
						this.attribute.add(param[0]);
						// attribute is reachableSeparators
						return Collections.emptyList(); // do nothing else
					}
				}));

		/*
		 * optimization attempt #3 and #4 Since param is a finding which is a
		 * descendant of query, this means that this finding has at least 1
		 * parent which has an active path to query. Since every ancestors of
		 * findings are present for every possible contexts at m-separation
		 * algorithm, and all parents of this finding are moralyzed (connected),
		 * all ancestors of this finding has an active path to query as well if
		 * they have an active path to any parent of this finding.
		 */
		from.addAll(this.getAllAncestors(reachableSeparators, separators));

		// it is obvious that there is no self-d-separation, so, lets remove
		// from and separators from consideredNodes
		consideredNodes.removeAll(from);
		consideredNodes.removeAll(separators);

		// step 4 - if there is no path from the considered node to "from",
		// not-blocked by separator,
		// the considered node is m-separated from "from"
		for (INode consideredNode : consideredNodes) {
			// optimization attempt #1 is implemented by getRoutesRec within
			// this method.
			if (this.getRoutes(consideredNode, from,
					mapRepresentingNonOrientedGraph, separators, 1)
					.isEmpty()) {
				ret.add(consideredNode);
			} else {
				// optimization attempt #4
				from.add(consideredNode);
			}
		}

		return ret;
	}

	/**
	 * @return if true, only the shortest path (estimated with greedy algorithm)
	 *         will be considered. Use false as default.
	 * @see #getRoutes(INode, Set, Map, Set, int)
	 */
	public boolean isShortestPathOnly() {
		return isShortestPathOnly;
	}

	/**
	 * @param isShortestPathOnly
	 *            : if true, only the shortest path (estimated with greedy
	 *            algorithm) will be considered. Use false as default.
	 * @param object
	 *            to hold the cache of shortest paths.
	 * @see #getRoutes(INode, Set, Map, Set, int)
	 * @see #getShortestPathCacheHolder()
	 */
	public void setShortestPathOnly(boolean isShortestPathOnly, Network shortestPathCacheHolder) {
		this.isShortestPathOnly = isShortestPathOnly;
		this.setShortestPathCacheHolder(shortestPathCacheHolder);
	}

	/**
	 * @return object to hold the cache of shortest paths in
	 *         {@link Network#getProperties()} with the key
	 *         {@link #SHORTEST_PATH_CACHE_PROPERTY_KEY}
	 * @see #setShortestPathOnly(boolean, Network)
	 * @see #buildDijkstraAdjacencyMap(Map, INode, Set)
	 */
	protected Network getShortestPathCacheHolder() {
		return shortestPathCacheHolder;
	}

	/**
	 * @param shortestPathCacheHolder
	 *            : object to hold the cache of shortest paths in
	 *            {@link Network#getProperties()} with the key
	 *            {@link #SHORTEST_PATH_CACHE_PROPERTY_KEY}
	 * @see #setShortestPathOnly(boolean, Network)
	 * @see #buildDijkstraAdjacencyMap(Map, INode, Set)
	 */
	protected void setShortestPathCacheHolder(Network shortestPathCacheHolder) {
		this.shortestPathCacheHolder = shortestPathCacheHolder;
	}

	/**
	 * @return if true, {@link #getRoutes(INode, Set, Map, Set, int)} will use
	 *         {@link #buildDijkstraAdjacencyMap(Map, INode, Set, Set)}. If
	 *         false, an old implementation will be used.
	 */
	public boolean isUseDijkstra() {
		return useDijkstra;
	}

	/**
	 * @param useDijkstra
	 *            : if true, {@link #getRoutes(INode, Set, Map, Set, int)} will
	 *            use {@link #buildDijkstraAdjacencyMap(Map, INode, Set, Set)}.
	 *            If false, an old implementation will be used.
	 */
	public void setUseDijkstra(boolean useDijkstra) {
		this.useDijkstra = useDijkstra;
	}

	/**
	 * Visitor Pattern. Does some action triggered by some event during
	 * m-separation.
	 * 
	 * @author Shou Matsumoto
	 *
	 */
	public abstract class MSeparationUtilityNodeVisitor<T> {
		protected T attribute;

		public MSeparationUtilityNodeVisitor() {
			super();
		}

		public MSeparationUtilityNodeVisitor(T attribute) {
			this.attribute = attribute;
		}

		public abstract Collection<INode> visit(INode... nodes);
	}

}
