package unbbayes.prs.mebn.ssbn.pruner.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.dseparation.impl.MSeparationUtilityIncludingSeparators;

/**
 * #2477: the MEBN pruner's d-separation utility removes exactly the nodes core's {@link MSeparationUtilityIncludingSeparators}
 * removes, and finishes where core 4.49.0's route search per node does not.
 *
 * <p>On core 4.49.0 the reference is the route search; on a core with #2069, as the one this plug-in builds on, it is core's own
 * breadth-first search. Either way the two must agree.</p>
 */
public class ReachabilityMSeparationUtilityTest {

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode ret = new ProbabilisticNode();
		ret.setName(name);
		return ret;
	}

	private static void arc(INode parent, INode child) {
		try {
			parent.addChildNode(child);
			child.addParentNode(parent);
		} catch (InvalidParentException e) {
			throw new IllegalStateException(e); // probabilistic nodes accept any parent
		}
	}

	/** The MEBN pruner's default is this utility. */
	@Test
	public void thePrunerUsesIt() {
		assertTrue(DSeparationPruner.newInstance().getDSeparationUtility() instanceof ReachabilityMSeparationUtility);
	}

	/**
	 * On random small DAGs, with random queries and findings, the nodes removed are core's. The rounds must give both answers
	 * often, or the comparison proves little.
	 */
	@Test
	public void removesWhatCoreRemoves() {
		MSeparationUtilityIncludingSeparators core = MSeparationUtilityIncludingSeparators.newInstance();
		ReachabilityMSeparationUtility mine = ReachabilityMSeparationUtility.newInstance();
		Random random = new Random(2477);
		int removed = 0, kept = 0;
		for (int round = 0; round < 400; round++) {
			int n = 3 + random.nextInt(9);
			List<INode> all = new ArrayList<INode>();
			for (int i = 0; i < n; i++) {
				all.add(node("N" + i));
			}
			for (int a = 0; a < n; a++) {
				for (int b = a + 1; b < n; b++) {
					if (random.nextInt(3) == 0) {
						arc(all.get(a), all.get(b)); // arcs go from lower to higher index: a DAG
					}
				}
			}
			Set<INode> queries = new HashSet<INode>();
			Set<INode> findings = new HashSet<INode>();
			for (INode x : all) {
				if (random.nextInt(5) == 0) {
					queries.add(x);
				} else if (random.nextInt(4) == 0) {
					findings.add(x);
				}
			}
			if (queries.isEmpty()) {
				queries.add(all.get(random.nextInt(n)));
			}
			Set<INode> considered = new HashSet<INode>(all);
			Set<INode> expected = core.getAllDSeparatedNodes(considered, queries, findings);
			Set<INode> actual = mine.getAllDSeparatedNodes(considered, queries, findings);
			assertEquals("round " + round, expected, actual);
			assertEquals("the arguments are not changed", new HashSet<INode>(all), considered);
			removed += actual.size();
			kept += n - actual.size();
		}
		assertTrue("both answers must be common: " + removed + " removed, " + kept + " kept", removed > 200 && kept > 200);
	}

	/** Null arguments are empty sets; queries that are all findings cut themselves off. */
	@Test
	public void edgeCases() {
		ReachabilityMSeparationUtility mine = ReachabilityMSeparationUtility.newInstance();
		INode a = node("a"), b = node("b");
		arc(a, b);
		Set<INode> both = new HashSet<INode>(java.util.Arrays.asList(a, b));
		assertTrue(mine.getAllDSeparatedNodes(null, Collections.singleton(a), null).isEmpty());
		assertTrue(mine.getAllDSeparatedNodes(both, null, null).isEmpty());
		assertEquals(Collections.singleton(b), mine.getAllDSeparatedNodes(both, Collections.singleton(a), Collections.singleton(a)));
		assertTrue(mine.getAllDSeparatedNodes(both, Collections.singleton(a), null).isEmpty());
	}

	/**
	 * The shape that made core 4.49.0 run for minutes (#2069; in LahoreBombing33, the pruning of {@code ExplosiveResidueReport(AD)}):
	 * a hub parent of many children that are all parents of one node, a clique in the moral graph with no route to the query.
	 * The route search visits every simple path of the clique; this utility answers at once.
	 */
	@Test
	public void aHubCliqueWithNoRouteToTheQueryIsSeparatedInTime() throws Exception {
		final INode query = node("query");
		arc(node("queryParent"), query);
		INode hub = node("hub"), bottom = node("bottom");
		final Set<INode> considered = new HashSet<INode>();
		considered.add(hub);
		considered.add(bottom);
		for (int i = 0; i < 26; i++) {
			INode child = node("child" + i);
			arc(hub, child);
			arc(child, bottom);
			considered.add(child);
		}
		final ReachabilityMSeparationUtility mine = ReachabilityMSeparationUtility.newInstance();
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			Future<Set<INode>> result = executor.submit(new Callable<Set<INode>>() {
				public Set<INode> call() {
					return mine.getAllDSeparatedNodes(considered, Collections.singleton(query), new HashSet<INode>());
				}
			});
			// core 4.49.0 took 24 s with 20 children, and 4.6 times more for each two more (#2069)
			assertEquals(considered, result.get(20, TimeUnit.SECONDS));
		} finally {
			executor.shutdownNow();
		}
	}
}
