package unbbayes.prs;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.draw.UCanvas;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.InCliqueConditionalProbabilityExtractor;
import unbbayes.util.SetToolkit;

/**
 * {@link SameName} and the places of the core that mean "the node with this name in the other network" (issue #37). In each test
 * the nodes are of two networks. Run with the variable of {@link EqualByName}, none of them may be a place in its list.
 */
public class SameNameTest {

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		return node;
	}

	private static PotentialTable table(float[] values, Node... variables) {
		PotentialTable table = new ProbabilisticTable();
		for (Node variable : variables) {
			table.addVariable(variable);
		}
		table.setValues(values);
		return table;
	}

	/** The table's numbers; its own array can be longer. */
	private static float[] values(PotentialTable table) {
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	/** a -> b, with numbers. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode a = node("a"), b = node("b");
		a.getProbabilityFunction().addVariable(a);
		b.getProbabilityFunction().addVariable(b);
		net.addNode(a);
		net.addNode(b);
		net.addEdge(new Edge(a, b));
		a.getProbabilityFunction().setValues(new float[] { 0.25f, 0.75f });
		b.getProbabilityFunction().setValues(new float[] { 0.5f, 0.5f, 0.125f, 0.875f });
		return net;
	}

	@Test
	public void twoNodesHaveTheSameNameOrNot() {
		Node a = node("a");
		assertTrue(SameName.same(a, a));
		assertTrue(SameName.same(a, node("a")));
		assertFalse(SameName.same(a, node("A")));
		assertFalse(SameName.same(a, null));
		assertFalse(SameName.same(null, a));
		assertTrue(SameName.same(null, null));
	}

	@Test
	public void theNodeItselfComesBeforeAnotherOneWithItsName() {
		Node first = node("a"), second = node("a"), b = node("b");
		List<Node> nodes = Arrays.asList(b, first, second);
		assertEquals(1, SameName.indexOf(nodes, first));
		assertEquals(2, SameName.indexOf(nodes, second));
		assertSame(second, SameName.find(nodes, second));
		assertEquals("a node of another network: the first with its name", 1, SameName.indexOf(nodes, node("a")));
		assertSame(first, SameName.find(nodes, node("a")));
		assertEquals(-1, SameName.indexOf(nodes, node("c")));
		assertNull(SameName.find(nodes, node("c")));
	}

	@Test
	public void collectionsOfTwoNetworksAreComparedByName() {
		Node a = node("a"), b = node("b"), c = node("c");
		List<Node> nodes = new ArrayList<Node>(Arrays.asList(a, b, c)), others = Arrays.<Node>asList(node("c"), node("a"));
		assertTrue(SameName.containsAll(nodes, others));
		assertFalse(SameName.containsAll(others, nodes));
		assertEquals("the first list's nodes, in its order", 2, SameName.intersection(nodes, others).size());
		assertSame(a, SameName.intersection(nodes, others).get(0));
		assertSame(c, SetToolkit.intersection(new ArrayList<Node>(nodes), new ArrayList<Node>(others)).get(1));
		assertTrue(SameName.removeAll(nodes, others));
		assertEquals(1, nodes.size());
		assertSame(b, nodes.get(0));
		assertFalse(SameName.removeAll(nodes, others));
	}

	@Test
	public void edgesOfTwoNetworksAreComparedByTheirNodesNames() {
		Edge ab = new Edge(node("a"), node("b")), copy = new Edge(node("a"), node("b")), ba = new Edge(node("b"), node("a"));
		assertTrue(SameName.sameEdge(ab, copy));
		assertFalse(SameName.sameEdge(ab, ba));
		assertFalse(SameName.sameEdge(ab, null));
		ab.setDirection(false);
		assertFalse("only one has no direction", SameName.sameEdge(ab, ba));
		ba.setDirection(false);
		assertTrue("neither has a direction", SameName.sameEdge(ab, ba));
	}

	@Test
	public void aTableFindsAVariableOfAnotherNetwork() {
		Node a = node("a"), b = node("b");
		PotentialTable table = table(new float[] { 1, 2, 3, 4 }, a, b);
		assertEquals(1, table.indexOfVariable(node("b")));
		assertEquals(1, table.getVariableIndex(node("b")));
		assertEquals(-1, table.indexOfVariable(node("c")));
		table.removeVariable(node("b"));
		assertArrayEquals(new float[] { 4, 6 }, values(table), 0f);
	}

	/** Without the names, the product would ignore the other table's variable: no error, and a wrong number. */
	@Test
	public void theProductOfTwoNetworksTablesFindsTheVariables() {
		PotentialTable table = table(new float[] { 1, 2, 3, 4 }, node("a"), node("b"));
		table.opTab(table(new float[] { 10, 100 }, node("b")), PotentialTable.PRODUCT_OPERATOR);
		assertArrayEquals(new float[] { 10, 20, 300, 400 }, values(table), 0f);
	}

	/** A table of a copy that has one parent more: the parent is summed out, and the order of the variables is this node's. */
	@Test
	public void aNodeTakesTheTableOfItsCopy() throws Exception {
		ProbabilisticNetwork net = network();
		ProbabilisticNode b = (ProbabilisticNode) net.getNode("b");
		b.loadProbabilityFunction(table(new float[] { 0.5f, 0.5f, 0.25f, 0.75f, 0.5f, 0.5f, 0.25f, 0.75f },
				node("b"), node("a"), node("other")));
		assertArrayEquals(new float[] { 0.5f, 0.5f, 0.25f, 0.75f }, values(b.getProbabilityFunction()), 1e-6f);
	}

	@Test
	public void theCliquesOfANetworkAreFoundWithTheNodesOfItsCopy() throws Exception {
		ProbabilisticNetwork net = network(), copy = network();
		new JunctionTreeAlgorithm(net).run();
		new JunctionTreeAlgorithm(copy).run();
		List<INode> wanted = new ArrayList<INode>(Arrays.asList(copy.getNode("a"), copy.getNode("b")));
		assertEquals(1, net.getJunctionTree().getCliquesContainingAllNodes(wanted, Integer.MAX_VALUE).size());

		InCliqueConditionalProbabilityExtractor extractor =
				(InCliqueConditionalProbabilityExtractor) InCliqueConditionalProbabilityExtractor.newInstance();
		Clique clique = net.getJunctionTree().getCliques().get(0);
		PotentialTable table = (PotentialTable) extractor.buildCondicionalProbability(copy.getNode("b"),
				Collections.<INode>singletonList(copy.getNode("a")), net, null, null, clique);
		assertArrayEquals(new float[] { 0.5f, 0.5f, 0.125f, 0.875f }, values(table), 1e-6f);
	}

	/** After a run the map of statistics can still have the nodes of an earlier copy; only names that are gone are removed. */
	@Test
	public void theStatisticsOfACopysNodeStay() throws Exception {
		ProbabilisticNetwork net = network();
		Map<ProbabilisticNode, List<?>> statistics = new HashMap<ProbabilisticNode, List<?>>();
		ProbabilisticNode ofACopy = node("a"), gone = node("gone");
		statistics.put(ofACopy, Collections.emptyList());
		statistics.put(gone, Collections.emptyList());
		net.addProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME, statistics);
		IterativeSecondOrderJunctionTreeAlgorithm.CLEAR_STATISTICS_OF_DELETED_NODES_LISTENER
				.onAfterPropagate(new JunctionTreeAlgorithm(net));
		assertEquals(1, statistics.size());
		assertSame(ofACopy, statistics.keySet().iterator().next());
	}

	@Test
	public void theCanvasFindsTheNodesOwnShapeAndOnlyThenOneByName() {
		UCanvas canvas = new UCanvas();
		ProbabilisticNode first = node("a"), second = node("a");
		UShapeProbabilisticNode ofFirst = new UShapeProbabilisticNode(canvas, first, 0, 0, 50, 50);
		UShapeProbabilisticNode ofSecond = new UShapeProbabilisticNode(canvas, second, 100, 0, 50, 50);
		canvas.addShape(ofFirst);
		canvas.addShape(ofSecond);
		assertSame(ofFirst, canvas.getNodeUShape(first));
		assertSame("its own shape, not the first with its name", ofSecond, canvas.getNodeUShape(second));
		assertTrue("the node of a network that was read again", canvas.getNodeUShape(node("a")) != null);
		assertNull(canvas.getNodeUShape(node("b")));
	}
}
