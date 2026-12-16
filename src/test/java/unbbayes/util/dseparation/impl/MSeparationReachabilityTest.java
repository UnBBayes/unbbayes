package unbbayes.util.dseparation.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import junit.framework.TestCase;
import unbbayes.prs.INode;

/**
 * #2069: the reachability search that replaces one route enumeration per node
 * ({@link MSeparationUtility#getAllNodesWithRouteTo(Set, Map, Set)}) answers exactly what
 * {@link MSeparationUtility#getRoutes(INode, Set, Map, Set, int)} with one route answers, and finishes where the enumeration does not.
 */
public class MSeparationReachabilityTest extends TestCase {

	public MSeparationReachabilityTest(String name) {
		super(name);
	}

	private static INode node(String name) {
		unbbayes.prs.bn.ProbabilisticNode ret = new unbbayes.prs.bn.ProbabilisticNode();
		ret.setName(name);
		return ret;
	}

	private static List<INode> nodes(int n) {
		List<INode> ret = new ArrayList<INode>();
		for (int i = 0; i < n; i++) {
			ret.add(node("N" + i));
		}
		return ret;
	}

	private static void link(Map<INode, Set<INode>> adjacency, INode a, INode b) {
		adjacency.get(a).add(b);
		adjacency.get(b).add(a);
	}

	private static Map<INode, Set<INode>> emptyGraph(List<INode> nodes) {
		Map<INode, Set<INode>> adjacency = new HashMap<INode, Set<INode>>();
		for (INode n : nodes) {
			adjacency.put(n, new HashSet<INode>());
		}
		return adjacency;
	}

	/** On random small graphs, with random targets and separators (a separator may be a target or the start of a route), the two agree for every node. */
	public void testTheSearchAnswersWhatOneRouteSearchPerNodeAnswers() {
		MSeparationUtility utility = MSeparationUtility.newInstance();
		Random random = new Random(2069);
		int compared = 0, connected = 0;
		for (int round = 0; round < 400; round++) {
			int size = 3 + random.nextInt(8);
			List<INode> nodes = nodes(size);
			Map<INode, Set<INode>> adjacency = emptyGraph(nodes);
			double density = 0.1 + random.nextDouble() * 0.5;
			for (int i = 0; i < size; i++) {
				for (int j = i + 1; j < size; j++) {
					if (random.nextDouble() < density) {
						link(adjacency, nodes.get(i), nodes.get(j));
					}
				}
			}
			Set<INode> targets = new HashSet<INode>();
			Set<INode> separators = new HashSet<INode>();
			for (INode n : nodes) {
				if (random.nextDouble() < 0.25) {
					targets.add(n);
				}
				if (random.nextDouble() < 0.3) {
					separators.add(n);
				}
			}
			if (targets.isEmpty()) {
				targets.add(nodes.get(0));
			}
			Set<INode> withRoute = utility.getAllNodesWithRouteTo(targets, adjacency, separators);
			for (INode n : nodes) {
				if (targets.contains(n)) {
					continue; // getRoutes refuses from == to
				}
				boolean old = !utility.getRoutes(n, targets, adjacency, separators, 1).isEmpty();
				assertEquals("round " + round + " node " + n.getName(), old, withRoute.contains(n));
				compared++;
				connected += old ? 1 : 0;
			}
		}
		assertTrue("the random graphs must have both kinds of answer: " + connected + " of " + compared, connected > 100 && compared - connected > 100);
	}

	/** No separators given (null) is the empty set. */
	public void testNullSeparators() {
		MSeparationUtility utility = MSeparationUtility.newInstance();
		List<INode> nodes = nodes(3);
		Map<INode, Set<INode>> adjacency = emptyGraph(nodes);
		link(adjacency, nodes.get(0), nodes.get(1));
		Set<INode> reached = utility.getAllNodesWithRouteTo(Collections.singleton(nodes.get(0)), adjacency, null);
		assertTrue(reached.contains(nodes.get(1)));
		assertFalse(reached.contains(nodes.get(2)));
	}

	/**
	 * The shape of a hub count in an exported MTheory: a hub parent of many children that are all parents of one node, so the moral graph has
	 * a clique, and nothing links it to the query. The route enumeration visits every simple path of the clique; the search finishes at once.
	 */
	public void testAHubCliqueWithNoRouteToTheQueryIsSeparatedInTime() throws Exception {
		final int children = 26;
		final MSeparationUtilityIncludingSeparators utility = (MSeparationUtilityIncludingSeparators) MSeparationUtilityIncludingSeparators.newInstance();
		final INode query = node("query");
		final INode queryParent = node("queryParent");
		queryParent.addChildNode(query);
		query.addParentNode(queryParent);
		final INode hub = node("hub");
		final INode bottom = node("bottom");
		final Set<INode> considered = new HashSet<INode>();
		considered.add(hub);
		considered.add(bottom);
		for (int i = 0; i < children; i++) {
			INode child = node("child" + i);
			hub.addChildNode(child);
			child.addParentNode(hub);
			child.addChildNode(bottom);
			bottom.addParentNode(child);
			considered.add(child);
		}
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			Future<Set<INode>> result = executor.submit(new Callable<Set<INode>>() {
				public Set<INode> call() {
					return utility.getAllDSeparatedNodes(considered, Collections.singleton(query), new HashSet<INode>());
				}
			});
			Set<INode> separated = result.get(20, TimeUnit.SECONDS); // the route enumeration took 24 s with 20 children, and 4.6 times more for each two more
			assertEquals(considered, separated);
		} finally {
			executor.shutdownNow();
		}
	}

	/**
	 * The MEBN learning plug-in's H9 harness decides that the core has this pruner by looking up this exact method by reflection
	 * (RoundTrip.pruner(), #2175). A rename must break this test, not the engine line of a registered run.
	 */
	public void testTheMethodTheLearningHarnessLooksUpExists() throws Exception {
		java.lang.reflect.Method m = MSeparationUtility.class.getMethod("getAllNodesWithRouteTo", java.util.Set.class, java.util.Map.class, java.util.Set.class);
		assertEquals(java.util.Set.class, m.getReturnType());
	}

	/** Lauritzen's test, written here and sharing no code with either pruner: the moral graph of the ancestors of the query and the evidence, evidence removed. */
	private static Set<INode> notSeparatedFromQuery(List<INode> all, INode query, Set<INode> evidence) {
		Set<INode> ancestors = new HashSet<INode>();
		java.util.ArrayDeque<INode> stack = new java.util.ArrayDeque<INode>();
		stack.push(query);
		for (INode e : evidence) {
			stack.push(e);
		}
		while (!stack.isEmpty()) {
			INode n = stack.pop();
			if (ancestors.add(n)) {
				for (INode p : n.getParentNodes()) {
					stack.push(p);
				}
			}
		}
		Map<INode, Set<INode>> moral = new HashMap<INode, Set<INode>>();
		for (INode n : ancestors) {
			moral.put(n, new HashSet<INode>());
		}
		for (INode n : ancestors) {
			List<INode> parents = new ArrayList<INode>(n.getParentNodes());
			for (int a = 0; a < parents.size(); a++) {
				moral.get(n).add(parents.get(a));
				moral.get(parents.get(a)).add(n);
				for (int b = a + 1; b < parents.size(); b++) {
					moral.get(parents.get(a)).add(parents.get(b));
					moral.get(parents.get(b)).add(parents.get(a));
				}
			}
		}
		Set<INode> reached = new HashSet<INode>();
		stack.push(query);
		while (!stack.isEmpty()) {
			INode n = stack.pop();
			if ((evidence.contains(n) && n != query) || !reached.add(n)) {
				continue;
			}
			for (INode m : moral.get(n)) {
				stack.push(m);
			}
		}
		return reached;
	}

	/**
	 * Every node the d-separation pruner's utility removes is separated from the query by the evidence in Lauritzen's sense (it may keep a separated node; the old route search kept the same ones), on
	 * random small networks and on the shape that hung the enumeration: a hub whose children are all parents of one node, with the query among the children.
	 */
	public void testEveryRemovedNodeIsSeparatedByLauritzensMoralAncestralGraph() throws Exception {
		MSeparationUtilityIncludingSeparators utility = MSeparationUtilityIncludingSeparators.newInstance();
		Random random = new Random(2069);
		for (int round = 0; round < 300; round++) {
			int n = 3 + random.nextInt(9);
			List<INode> all = nodes(n);
			for (int a = 0; a < n; a++) {
				for (int b = a + 1; b < n; b++) {
					if (random.nextInt(3) == 0) {
						((unbbayes.prs.bn.ProbabilisticNode) all.get(a)).addChildNode(all.get(b));
						((unbbayes.prs.bn.ProbabilisticNode) all.get(b)).addParentNode(all.get(a));
					}
				}
			}
			checkRemoved(utility, all, all.get(random.nextInt(n)), random);
		}
		// the hub: H -> C0..C11 -> S, query C0, evidence on S's descendant and on a few children
		List<INode> all = nodes(15);
		INode hub = all.get(0), sink = all.get(13), below = all.get(14);
		for (int c = 1; c <= 12; c++) {
			((unbbayes.prs.bn.ProbabilisticNode) hub).addChildNode(all.get(c));
			((unbbayes.prs.bn.ProbabilisticNode) all.get(c)).addParentNode(hub);
			((unbbayes.prs.bn.ProbabilisticNode) all.get(c)).addChildNode(sink);
			((unbbayes.prs.bn.ProbabilisticNode) sink).addParentNode(all.get(c));
		}
		((unbbayes.prs.bn.ProbabilisticNode) sink).addChildNode(below);
		((unbbayes.prs.bn.ProbabilisticNode) below).addParentNode(sink);
		for (int round = 0; round < 50; round++) {
			checkRemoved(utility, all, all.get(1 + random.nextInt(12)), random);
		}
	}

	private void checkRemoved(MSeparationUtilityIncludingSeparators utility, List<INode> all, INode query, Random random) {
		Set<INode> evidence = new HashSet<INode>();
		for (INode e : all) {
			if (e != query && random.nextInt(4) == 0) {
				evidence.add(e);
			}
		}
		Set<INode> removed = utility.getAllDSeparatedNodes(new HashSet<INode>(all), Collections.singleton(query), evidence);
		Set<INode> connected = notSeparatedFromQuery(all, query, evidence);
		for (INode node : all) {
			if (evidence.contains(node)) {
				continue;
			}
			// the utility is allowed to keep a separated node (it keeps some the old route search kept too); it is never allowed to remove a connected one
			if (removed.contains(node)) {
				assertFalse("node " + node.getName() + " of " + all.size() + ", query " + query.getName() + ", " + evidence.size()
						+ " evidence nodes: removed but not separated by Lauritzen's test", connected.contains(node));
			}
		}
	}
}
