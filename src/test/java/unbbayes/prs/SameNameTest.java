package unbbayes.prs;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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
import unbbayes.prs.bn.JunctionTree;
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

	/** JUnit 4.12 has no assertThrows. */
	private static IllegalArgumentException refused(Runnable action) {
		try {
			action.run();
		} catch (IllegalArgumentException e) {
			return e;
		}
		fail("no error");
		return null;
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

	/** The table of b given c goes into one of a and b: only the numbers of c's first state would be used. */
	@Test
	public void aProductThatLosesAVariableIsAnError() {
		for (int operator : new int[] { PotentialTable.PRODUCT_OPERATOR, PotentialTable.PLUS_OPERATOR, PotentialTable.DIVISION_OPERATOR }) {
			Node c = node("c");
			PotentialTable table = table(new float[] { 1, 2, 3, 4 }, node("a"), node("b"));
			PotentialTable other = table(new float[] { 1, 2, 4, 8 }, node("b"), c);
			IllegalArgumentException lost = refused(() -> table.opTab(other, operator));
			assertTrue(lost.getMessage(), lost.getMessage().contains("no variable c"));
			assertArrayEquals("nothing has changed", new float[] { 1, 2, 3, 4 }, values(table), 0f);
			refused(() -> table.opTab(other, operator, node("c"))); // another node is left out
			table.opTab(other, operator, c);
		}
	}

	@Test
	public void aPositionThatIsUsedIsNeverMinusOne() {
		PotentialTable table = table(new float[] { 1, 2, 3, 4 }, node("a"), node("b"));
		assertEquals(1, table.requireVariableIndex(node("b")));
		refused(() -> table.requireVariableIndex(node("c")));
		refused(() -> table.removeVariable(node("c")));
		table.removeVariable(node("c"), false); // this one ignores it
		assertArrayEquals(new float[] { 1, 2, 3, 4 }, values(table), 0f);
	}

	@Test
	public void aTableKeepsTheVariablesOfAnotherNetwork() {
		PotentialTable table = table(new float[] { 1, 2, 3, 4 }, node("a"), node("b"));
		table.retainVariables(Collections.<INode>singletonList(node("a")));
		assertEquals(1, table.getVariablesSize());
		assertArrayEquals(new float[] { 4, 6 }, values(table), 0f);
	}

	/** a -> b, and c alone: three functions of the junction tree, and two of the algorithm, with the nodes of a copy. */
	@Test
	public void theJunctionTreeAnswersForTheNodesOfACopy() throws Exception {
		ProbabilisticNetwork net = network(), copy = network();
		ProbabilisticNode c = node("c");
		c.getProbabilityFunction().addVariable(c);
		c.getProbabilityFunction().setValues(new float[] { 0.5f, 0.5f });
		net.addNode(c);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		new JunctionTreeAlgorithm(copy).run();
		JunctionTree tree = (JunctionTree) net.getJunctionTree();
		ProbabilisticNode a = (ProbabilisticNode) copy.getNode("a"), b = (ProbabilisticNode) copy.getNode("b");
		List<INode> both = Arrays.<INode>asList(a, b);

		List<Clique> most = tree.getCliquesContainingMostOfNodes(both);
		assertEquals(1, most.size());
		assertEquals(2, most.get(0).getNodesList().size());
		assertEquals(most, new ArrayList<Clique>(tree.getCliquesConnectedToNodes(both, null)));

		Map<ProbabilisticNode, Integer> states = new HashMap<ProbabilisticNode, Integer>();
		states.put(a, 1);
		states.put(b, 0);
		algorithm.setToCalculateJointProbabilityLocally(true);
		assertEquals(0.75f * 0.125f, algorithm.getJointProbability(states), 1e-6f);
		assertEquals("a node with itself: its entropy", algorithm.getEntropy(net.getNode("a")),
				algorithm.getMutualInformation(net.getNode("a"), a), 1e-6);
	}

	/** a -> b -> c: the cliques {a, b} and {b, c}, with the separator {b}. */
	@Test
	public void aPathBetweenCliquesIsFoundWithTheNodesOfACopy() throws Exception {
		ProbabilisticNetwork net = network();
		ProbabilisticNode c = node("c");
		c.getProbabilityFunction().addVariable(c);
		net.addNode(c);
		net.addEdge(new Edge(net.getNode("b"), c));
		c.getProbabilityFunction().setValues(new float[] { 0.5f, 0.5f, 0.25f, 0.75f });
		new JunctionTreeAlgorithm(net).run();
		JunctionTree tree = (JunctionTree) net.getJunctionTree();
		assertEquals(2, tree.getCliques().size());
		Clique first = tree.getCliques().get(0), last = tree.getCliques().get(1);
		assertEquals(2, tree.getPathContainingNodes(first, last, Collections.<INode>singletonList(node("b"))).size());
		assertEquals(0, tree.getPathContainingNodes(first, last, Collections.<INode>singletonList(node("a"))).size());
	}

	/** The node, its edges and its place in the tables go, also if the caller has only the node of a copy. */
	@Test
	public void theNodeOfACopyRemovesTheOneWithItsName() throws Exception {
		ProbabilisticNetwork net = network(), copy = network();
		new JunctionTreeAlgorithm(net).run();
		net.removeNode(copy.getNode("a"));
		assertNull(net.getNode("a"));
		assertEquals(0, net.getEdges().size());
		assertEquals(0, net.getNode("b").getParents().size());
		assertEquals(1, ((ProbabilisticNode) net.getNode("b")).getProbabilityFunction().getVariablesSize());
		assertEquals(1, net.getJunctionTree().getCliques().get(0).getNodesList().size());
		assertEquals("the copy stays as it was", 1, copy.getEdges().size());
		assertEquals(1, copy.getNode("a").getChildren().size());
	}

	/** Evidence for good, named by the node of a copy: this network's node is absorbed, and the other keeps its number. */
	@Test
	public void permanentEvidenceForTheNodeOfACopyAbsorbsThisNetworksNode() throws Exception {
		ProbabilisticNetwork net = network(), copy = network();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		Map<INode, List<Float>> evidence = new HashMap<INode, List<Float>>();
		evidence.put(copy.getNode("a"), new ArrayList<Float>(Arrays.asList(0f, 1f)));
		algorithm.setAsPermanentEvidence(evidence, true);
		assertEquals(1, net.getNodeCount());
		assertEquals(0, net.getEdges().size());
		assertEquals(0.125f, ((ProbabilisticNode) net.getNode("b")).getMarginalAt(0), 1e-6f);
		assertEquals(1, copy.getEdges().size());
	}

	@Test
	public void theUnionOfTwoNetworksNodesHasEachNameOnce() {
		Node a = node("a"), b = node("b");
		assertEquals(Arrays.asList(a, b), SetToolkit.union(new ArrayList<Node>(Arrays.asList(a)),
				new ArrayList<Node>(Arrays.asList(node("a"), b))));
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
