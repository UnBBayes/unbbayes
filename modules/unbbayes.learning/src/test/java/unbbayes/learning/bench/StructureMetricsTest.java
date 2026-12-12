package unbbayes.learning.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Tests of {@link StructureMetrics} on small hand-made graphs (issue #828). */
public class StructureMetricsTest {

	private static final String[] ABCD = { "a", "b", "c", "d" };

	private static Dag dag(String... arcs) {
		Dag dag = new Dag(ABCD);
		for (String arc : arcs) {
			dag.addArc(arc.substring(0, 1), arc.substring(1, 2));
		}
		return dag;
	}

	@Test
	public void shdCountsMissingExtraAndReversedOnce() {
		Dag truth = dag("ab", "bc");
		assertEquals(0, StructureMetrics.shd(truth, dag("ab", "bc")));
		assertEquals(1, StructureMetrics.shd(truth, dag("ab"))); // missing
		assertEquals(1, StructureMetrics.shd(truth, dag("ab", "bc", "cd"))); // extra
		assertEquals(1, StructureMetrics.shd(truth, dag("ba", "bc"))); // reversed
		assertEquals(3, StructureMetrics.shd(truth, dag("ba", "cd"))); // reversed, missing, extra
	}

	@Test
	public void chainCpdagIsUndirected() {
		StructureMetrics.Pdag g = StructureMetrics.cpdag(dag("ab", "bc"));
		assertTrue(g.hasEdge(0, 1));
		assertTrue(g.hasEdge(1, 2));
		assertEquals(2, g.undirectedCount());
	}

	@Test
	public void vStructureIsCompelledAndPropagatesByRule1() {
		// a->c<-b is a v-structure; c->d is then compelled (else a new v-structure at c)
		StructureMetrics.Pdag g = StructureMetrics.cpdag(dag("ac", "bc", "cd"));
		assertTrue(g.hasArc(0, 2));
		assertTrue(g.hasArc(1, 2));
		assertTrue(g.hasArc(2, 3));
		assertEquals(0, g.undirectedCount());
	}

	@Test
	public void shieldedParentsStayUndirected() {
		// a->c<-d and b->c<-d are v-structures; a-b stays undirected (a and b are adjacent)
		StructureMetrics.Pdag g = StructureMetrics.cpdag(dag("ab", "bc", "ac", "dc"));
		assertTrue(g.hasArc(0, 2));
		assertTrue(g.hasArc(1, 2));
		assertTrue(g.hasArc(3, 2));
		assertTrue(g.hasEdge(0, 1));
	}

	@Test
	public void rule2OrientsAgainstCycles() {
		// a->b<-d is a v-structure; rule 1 gives b->c; then a->b->c forces a->c by rule 2
		StructureMetrics.Pdag g = StructureMetrics.cpdag(dag("ab", "db", "bc", "ac"));
		assertTrue(g.hasArc(0, 1));
		assertTrue(g.hasArc(1, 2));
		assertTrue(g.hasArc(0, 2));
		assertEquals(0, g.undirectedCount());
	}

	@Test
	public void markovEquivalentDagsHaveCpdagShdZero() {
		Dag truth = dag("ab", "bc");
		Dag reversed = dag("ba", "cb");
		assertEquals(2, StructureMetrics.shd(truth, reversed));
		assertEquals(0, StructureMetrics.shdCpdag(truth, reversed));
		// but breaking a v-structure is an error in the CPDAG too
		assertTrue(StructureMetrics.shdCpdag(dag("ac", "bc"), dag("ca", "bc")) > 0);
	}

	@Test
	public void skeletonPrecisionAndRecall() {
		Dag truth = dag("ab", "bc", "cd");
		Dag learned = dag("ba", "bd");
		assertEquals(0.5, StructureMetrics.skeletonPrecision(truth, learned), 1e-12);
		assertEquals(1.0 / 3, StructureMetrics.skeletonRecall(truth, learned), 1e-12);
		assertEquals(1.0, StructureMetrics.skeletonPrecision(truth, new Dag(ABCD)), 1e-12);
		assertEquals(0.0, StructureMetrics.skeletonRecall(truth, new Dag(ABCD)), 1e-12);
	}

	@Test
	public void undirectedEdgeCountsAsOneAdjacencyAndOneShdError() {
		Dag truth = dag("ab");
		Dag learned = new Dag(ABCD).addEdge(0, 1);
		assertFalse(learned.isAcyclic());
		assertTrue(learned.hasUndirectedEdges());
		assertEquals(1, StructureMetrics.adjacencyCount(learned));
		assertEquals(1, StructureMetrics.shd(truth, learned));
		assertEquals(1.0, StructureMetrics.skeletonRecall(truth, learned), 1e-12);
	}

	@Test
	public void extendsAPdagConsistently() {
		// a->c<-b with c-d undirected: the only consistent extension is c->d
		Dag pdag = dag("ac", "bc").addEdge(2, 3);
		StructureMetrics.Extension extension = StructureMetrics.extend(pdag);
		assertTrue(extension.consistent);
		assertEquals("[a->c, b->c, c->d]", extension.dag.toString());
		assertTrue(extension.dag.isAcyclic());
	}

	@Test
	public void extendFallsBackWhenNoConsistentExtensionExists() {
		// a-b-c-d-a, a 4-cycle of undirected edges, has no extension without a new v-structure
		Dag pdag = new Dag(ABCD).addEdge(0, 1).addEdge(1, 2).addEdge(2, 3).addEdge(3, 0);
		StructureMetrics.Extension extension = StructureMetrics.extend(pdag);
		assertFalse(extension.consistent);
		assertTrue(extension.dag.isAcyclic());
		assertEquals(4, extension.dag.arcCount());
	}

	@Test
	public void extendReturnsNullForADirectedCycle() {
		assertNull(StructureMetrics.extend(dag("ab", "bc", "ca")));
	}
}
