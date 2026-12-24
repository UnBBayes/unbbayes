package unbbayes.prs.undo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.undo.ArcTurnEdit.Refusal;

/** Turning an arc and back, on the model alone (issue #3483). The tables are worked out by hand. */
public class ArcTurnEditTest {

	private static final float EPS = 1e-6f;
	private static final float[] OF_C = { .9f, .1f, .8f, .2f, .3f, .7f, .4f, .6f };

	private ProbabilisticNetwork net;
	private ProbabilisticNode a;
	private ProbabilisticNode b;
	private ProbabilisticNode c;
	private Edge fromA;
	private Edge fromB;
	private int refreshed;

	/** A and B are the parents of C, in this order. */
	@Before
	public void buildNetwork() throws Exception {
		net = new ProbabilisticNetwork("net");
		a = add(new ProbabilisticNode(), "A");
		b = add(new ProbabilisticNode(), "B");
		c = add(new ProbabilisticNode(), "C");
		fromA = arc(a, c);
		fromB = arc(b, c);
		fill(a, .25f, .75f);
		fill(b, .5f, .5f);
		fill(c, OF_C);
	}

	@Test
	public void undoBringsBackBothTablesAndTheOrderOfTheParents() {
		ArcTurnEdit edit = turn(fromA);
		assertSame("the same arc, the other way", c, fromA.getOriginNode());
		assertEquals(Collections.singletonList(c), a.getParents());
		assertEquals(Collections.singletonList(b), c.getParents());
		// A gets a column per state of C; C is averaged over A: (.9+.8)/2 for B's first state, (.3+.4)/2 for its second
		assertArrayEquals(new float[] { .25f, .75f, .25f, .75f }, values(a), EPS);
		assertArrayEquals(new float[] { .85f, .15f, .35f, .65f }, values(c), EPS);
		assertEquals("Invert Edge", edit.getPresentationName());
		assertEquals("only undo and redo refresh", 0, refreshed);

		edit.undo();
		assertEquals(Arrays.asList(a, b), c.getParents());
		assertTrue(a.getParents().isEmpty());
		assertFalse(a.getChildren().isEmpty());
		assertArrayEquals(new float[] { .25f, .75f }, values(a), 0);
		assertArrayEquals(OF_C, values(c), 0);
		assertSame("the first parent is A again", a, c.getProbabilityFunction().getVariableAt(1));

		edit.redo();
		assertArrayEquals(new float[] { .25f, .75f, .25f, .75f }, values(a), EPS);
		assertArrayEquals(new float[] { .85f, .15f, .35f, .65f }, values(c), EPS);
		assertEquals(2, refreshed);
		assertEquals("no arc was added or lost", 2, net.getEdges().size());
	}

	@Test
	public void refusesACycleAndChangesNothing() throws Exception {
		Edge fromAToB = arc(a, b);
		assertEquals(Refusal.CYCLE, ArcTurnEdit.refusal(net, fromA));
		assertNull("B to C stays possible", ArcTurnEdit.refusal(net, fromB));
		assertNull("and so does A to B", ArcTurnEdit.refusal(net, fromAToB));
		assertRefused(fromA);
		assertArrayEquals(OF_C, values(c), 0);
		assertFalse(net.hasCycle());

		turn(fromB);
		assertFalse("A to B, A to C and C to B make no cycle", net.hasCycle());
	}

	/** A file may have a cycle already. Only the turned arc counts, so turning one of its arcs can repair it. */
	@Test
	public void turningAnArcRepairsANetworkThatHasACycle() throws Exception {
		arc(a, b);
		Edge back = arc(c, a); // A to B to C to A, and A to C the other way
		net.removeEdge(fromA);
		fill(c, .9f, .1f, .8f, .2f);
		ProbabilisticNode d = add(new ProbabilisticNode(), "D");
		Edge elsewhere = arc(b, d);
		assertTrue(net.hasCycle());

		assertNull("a cycle elsewhere is no reason", ArcTurnEdit.refusal(net, elsewhere));
		ArcTurnEdit edit = turn(back);
		assertFalse("A to B, B to C and A to C", net.hasCycle());
		edit.undo();
		assertTrue("as it was", net.hasCycle());
		assertEquals(Collections.singletonList(c), a.getParents());
	}

	/** The check of an arc that is about to be drawn. */
	@Test
	public void anArcThatIsNotThereYet() throws Exception {
		ProbabilisticNode d = add(new ProbabilisticNode(), "D");
		arc(c, d);
		assertEquals("A to C to D", Refusal.CYCLE, ArcTurnEdit.refusalOfNew(net, d, a));
		assertNull(ArcTurnEdit.refusalOfNew(net, a, d));
		assertEquals(Refusal.CYCLE, ArcTurnEdit.refusalOfNew(net, a, a));
		assertEquals("the same arc", Refusal.ARC_EXISTS, ArcTurnEdit.refusalOfNew(net, a, c));
		assertEquals("the other way", Refusal.ARC_EXISTS, ArcTurnEdit.refusalOfNew(net, c, a));
		arc(d, b);
		assertTrue(net.hasCycle());
		assertNull("B, C and D make a cycle, but not with this arc", ArcTurnEdit.refusalOfNew(net, a, b));
	}

	@Test
	public void refusesASecondArcTheSameWay() throws Exception {
		arc(c, a);
		assertEquals(Refusal.ARC_EXISTS, ArcTurnEdit.refusal(net, fromA));
		assertRefused(fromA);
	}

	@Test
	public void aUtilityNodeNeverBecomesAParent() throws Exception {
		UtilityNode u = new UtilityNode();
		u.setName("U");
		u.getProbabilityFunction().addVariable(u);
		net.addNode(u);
		Edge toU = arc(a, u);
		assertEquals(Refusal.PARENT_NOT_ALLOWED, ArcTurnEdit.refusal(net, toU));
		assertRefused(toU);
	}

	@Test
	public void continuousNodesKeepTheirRulesAndTheirNumbers() throws Exception {
		ContinuousNode x = new ContinuousNode();
		x.setName("X");
		net.addNode(x);
		ContinuousNode y = new ContinuousNode();
		y.setName("Y");
		net.addNode(y);
		Edge toX = arc(a, x);
		Edge toY = arc(x, y);
		assertEquals("a continuous node has no discrete child", Refusal.PARENT_NOT_ALLOWED, ArcTurnEdit.refusal(net, toX));

		x.getCnNormalDistribution().setMean(3, new int[] { 1 });
		y.getCnNormalDistribution().setMean(5, new int[0]);
		y.getCnNormalDistribution().setConstantAt(0, 2, new int[0]);
		ArcTurnEdit edit = turn(toY);
		assertEquals(Collections.singletonList(x), y.getChildren());
		edit.undo();
		assertEquals(3, x.getCnNormalDistribution().getMean(new int[] { 1 }), 0);
		assertEquals(5, y.getCnNormalDistribution().getMean(new int[0]), 0);
		assertEquals(2, y.getCnNormalDistribution().getConstantAt(0, new int[0]), 0);
	}

	/** A node of a plug-in can have rules of its own; the arc must not stay without a parent. */
	@Test
	public void aNodeThatRefusesItsNewParentLeavesTheArcAsItWas() throws Exception {
		ProbabilisticNode picky = add(new ProbabilisticNode() {
			private static final long serialVersionUID = 1L;

			@Override
			public void addParent(Node parent) throws InvalidParentException {
				throw new InvalidParentException("no parents here");
			}
		}, "Picky");
		Edge toC = arc(picky, c);
		float[] before = values(c);
		assertNull(ArcTurnEdit.refusal(net, toC));
		assertRefused(toC);
		assertEquals(Arrays.asList(a, b, picky), c.getParents());
		assertEquals(Collections.singletonList(c), picky.getChildren());
		assertTrue(c.getChildren().isEmpty());
		assertArrayEquals(before, values(c), 0);
	}

	@Test
	public void countsOfTheOldTablesGoAndComeBack() {
		String key = CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "C";
		Object counts = new Object();
		net.addProperty(key, counts);
		ArcTurnEdit edit = turn(fromA);
		assertNull(net.getProperty(key));
		edit.undo();
		assertSame(counts, net.getProperty(key));
		edit.redo();
		assertNull(net.getProperty(key));
	}

	private ArcTurnEdit turn(Edge edge) {
		return ArcTurnEdit.turn(net, edge, "Invert Edge", () -> refreshed++);
	}

	private void assertRefused(Edge edge) {
		Node parent = edge.getOriginNode();
		try {
			turn(edge);
			fail("turned " + edge);
		} catch (IllegalArgumentException expected) {
			assertSame(parent, edge.getOriginNode());
		}
	}

	private ProbabilisticNode add(ProbabilisticNode node, String name) {
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private Edge arc(Node from, Node to) throws Exception {
		Edge edge = new Edge(from, to);
		net.addEdge(edge);
		return edge;
	}

	private static void fill(ProbabilisticNode node, float... values) {
		for (int i = 0; i < values.length; i++) {
			node.getProbabilityFunction().setValue(i, values[i]);
		}
	}

	private static float[] values(ProbabilisticNode node) {
		PotentialTable table = node.getProbabilityFunction();
		float[] values = new float[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = table.getValue(i);
		}
		return values;
	}
}
