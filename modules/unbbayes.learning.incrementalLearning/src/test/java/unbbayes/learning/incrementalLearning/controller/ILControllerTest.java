package unbbayes.learning.incrementalLearning.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.learning.AlgorithmController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Incremental structure learning must use the new data set (LEARN-01, issue #359).
 */
public class ILControllerTest {

	private ProbabilisticNetwork net;
	private ArrayList<Node> variables;

	@Before
	public void setUp() {
		// prior network: A and B, both binary, no arc
		net = new ProbabilisticNetwork("prior");
		net.addNode(newNode("A"));
		net.addNode(newNode("B"));
		variables = new ArrayList<Node>();
		variables.add(newLearningNode("A", 0));
		variables.add(newLearningNode("B", 1));
	}

	private static ProbabilisticNode newNode(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static LearningNode newLearningNode(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.setDescription(name);
		node.appendState("s0");
		node.appendState("s1");
		return node;
	}

	/** Rows of (A, B): {@code counts[a][b]} copies of each combination. */
	private static int[][] data(int[][] counts) {
		List<int[]> rows = new ArrayList<int[]>();
		for (int a = 0; a < 2; a++) {
			for (int b = 0; b < 2; b++) {
				for (int i = 0; i < counts[a][b]; i++) {
					rows.add(new int[] { a, b });
				}
			}
		}
		return rows.toArray(new int[rows.size()][]);
	}

	/** The same data as {@link #data(int[][])}, one row per combination plus a repetition vector. */
	private static Object[] compactedData(int[][] counts) {
		int[][] rows = { { 0, 0 }, { 0, 1 }, { 1, 0 }, { 1, 1 } };
		int[] vector = { counts[0][0], counts[0][1], counts[1][0], counts[1][1] };
		return new Object[] { rows, vector };
	}

	private static long totalCounts(List<Object> frontierSet) {
		long total = 0;
		for (Object family : frontierSet) {
			for (Object frontier : (List<?>) family) {
				for (int[] row : (int[][]) ((Object[]) frontier)[2]) {
					for (int count : row) {
						total += count;
					}
				}
			}
		}
		return total;
	}

	private static List<String> parentNames(Node node) {
		List<String> names = new ArrayList<String>();
		for (Node parent : node.getParents()) {
			names.add(parent.getName());
		}
		return names;
	}

	// A and B independent and uniform, 200 cases
	private static final int[][] INDEPENDENT = { { 50, 50 }, { 50, 50 } };
	// A still uniform; B = A for A = s0, and s1 in 60% of the cases with A = s1
	private static final int[][] DEPENDENT = { { 100, 0 }, { 40, 60 } };

	@Test
	public void testFirstUpdateStoresCountsOfTheData() {
		List<Object> frontierSet = new ArrayList<Object>();
		ILController controller = new ILController(net, frontierSet, variables, data(INDEPENDENT), null, 200,
				false);

		// one family per node; each frontier holds the counts of the 200 cases
		assertEquals(2, controller.getFrontierSet().size());
		assertTrue("frontier counts must come from the data", totalCounts(controller.getFrontierSet()) > 0);
		for (Object family : controller.getFrontierSet()) {
			for (Object frontier : (List<?>) family) {
				long sum = 0;
				for (int[] row : (int[][]) ((Object[]) frontier)[2]) {
					for (int count : row) {
						sum += count;
					}
				}
				assertEquals("cases in frontier " + ((Object[]) frontier)[1], 200, sum);
			}
		}
		// no previous statistics: the structure does not change
		assertTrue(net.getNode("A").getParents().isEmpty());
		assertTrue(net.getNode("B").getParents().isEmpty());
	}

	@Test
	public void testNewDependencyAddsTheArc() {
		List<Object> frontierSet = new ArrayList<Object>();
		new ILController(net, frontierSet, variables, data(INDEPENDENT), null, 200, false);

		new ILController(net, frontierSet, variables, data(DEPENDENT), null, 200, false);

		assertEquals(parentNames(net.getNode("B")).toString(), 1, net.getNode("B").getParents().size());
		assertEquals("A", net.getNode("B").getParents().get(0).getName());
		// A's distribution did not change, so its family is kept
		assertTrue(parentNames(net.getNode("A")).toString(), net.getNode("A").getParents().isEmpty());
	}

	@Test
	public void testCompactedDataGivesTheSameStructure() {
		List<Object> frontierSet = new ArrayList<Object>();
		Object[] first = compactedData(INDEPENDENT);
		new ILController(net, frontierSet, variables, (int[][]) first[0], (int[]) first[1], 4, true);
		assertEquals(2 * 2 * 200, totalCounts(frontierSet)); // 2 nodes x (null + add) frontiers x 200 cases
		Object[] second = compactedData(DEPENDENT);
		new ILController(net, frontierSet, variables, (int[][]) second[0], (int[]) second[1], 4, true);

		assertEquals(1, net.getNode("B").getParents().size());
		assertEquals("A", net.getNode("B").getParents().get(0).getName());
	}

	@Test
	public void testIndependentNewDataKeepsTheStructure() {
		List<Object> frontierSet = new ArrayList<Object>();
		new ILController(net, frontierSet, variables, data(INDEPENDENT), null, 200, false);
		new ILController(net, frontierSet, variables, data(INDEPENDENT), null, 200, false);

		assertTrue(net.getNode("A").getParents().isEmpty());
		assertTrue(net.getNode("B").getParents().isEmpty());
	}

	/**
	 * When the distributions of both A and B change, each may want the other as a parent; the update must not
	 * give both arcs, a directed cycle (#543).
	 */
	@Test
	public void testNeverCreatesADirectedCycle() {
		List<Object> frontierSet = new ArrayList<Object>();
		new ILController(net, frontierSet, variables, data(INDEPENDENT), null, 200, false);

		// A and B now both mostly s0, and always equal
		new ILController(net, frontierSet, variables, data(new int[][] { { 180, 0 }, { 0, 20 } }), null, 200, false);

		Node a = net.getNode("A"), b = net.getNode("B");
		assertFalse("A <- " + parentNames(a) + " and B <- " + parentNames(b) + " is a cycle",
				a.getParents().contains(b) && b.getParents().contains(a));
		// the child lists follow the parent lists, so later updates see the arcs
		for (Node node : net.getNodes()) {
			for (Node parent : node.getParents()) {
				assertTrue(parent.getName() + " must list its child " + node.getName(),
						parent.getChildren().contains(node));
			}
			for (Node child : node.getChildren()) {
				assertTrue(child.getName() + " must list its parent " + node.getName(),
						child.getParents().contains(node));
			}
		}
	}

	/** The number of arcs of Tabu with MDL, which has the same score as the update, when it gets all the rows at once. */
	private int arcsLearnedAtOnce(int[][]... parts) {
		List<int[]> rows = new ArrayList<int[]>();
		for (int[][] part : parts) {
			rows.addAll(Arrays.asList(data(part)));
		}
		ArrayList<Node> nodes = new ArrayList<Node>();
		nodes.add(newLearningNode("A", 0));
		nodes.add(newLearningNode("B", 1));
		new AlgorithmController(nodes, rows.toArray(new int[0][]), null, rows.size(),
				new String[] { "Scoring", "Tabu", "MDL", "" }, false);
		return nodes.get(0).getParents().size() + nodes.get(1).getParents().size();
	}

	/**
	 * The penalty counts the old cases too, and each case of a row with a count (#3518). A and B go together a little in
	 * the 10,000 old cases: enough for an arc if there were 100 cases, but not if there are 10,100.
	 */
	@Test
	public void testThePenaltyCountsAllTheCases() {
		int[][] old = { { 2560, 2440 }, { 2440, 2560 } };
		int[][] few = { { 45, 5 }, { 45, 5 } };
		assertEquals(0, arcsLearnedAtOnce(old));
		assertEquals(0, arcsLearnedAtOnce(old, few));
		for (boolean compacted : new boolean[] { false, true }) {
			setUp();
			List<Object> frontierSet = new ArrayList<Object>();
			for (int[][] part : new int[][][] { old, few }) {
				Object[] counted = compactedData(part);
				int[][] rows = compacted ? (int[][]) counted[0] : data(part);
				new ILController(net, frontierSet, variables, rows, (int[]) counted[1], rows.length, compacted);
			}
			assertTrue("compacted: " + compacted + ", B has the parents " + parentNames(net.getNode("B")),
					net.getNode("B").getParents().isEmpty());
			assertTrue(net.getNode("A").getParents().isEmpty());
		}
	}

	/** With enough data, the arc is still added, as when all the rows are learned at once. */
	@Test
	public void testAStrongerDependencyStillAddsTheArc() {
		int[][] old = { { 2600, 2400 }, { 2400, 2600 } };
		int[][] few = { { 45, 5 }, { 45, 5 } };
		assertEquals(1, arcsLearnedAtOnce(old, few));
		List<Object> frontierSet = new ArrayList<Object>();
		new ILController(net, frontierSet, variables, data(old), null, 10000, false);
		new ILController(net, frontierSet, variables, data(few), null, 100, false);
		assertEquals(Arrays.asList("A"), parentNames(net.getNode("B")));
	}

	/**
	 * A frontier's counts have the size that its list of parents gives. The counts without one parent are made by
	 * taking the learning variable of that parent off a list, though the parent is named by the network's node (#37).
	 */
	@Test
	public void testTheCountsFitTheParentsOfEachFrontier() {
		List<Object> frontierSet = new ArrayList<Object>();
		for (int[][] counts : new int[][][] { INDEPENDENT, DEPENDENT, DEPENDENT }) {
			new ILController(net, frontierSet, variables, data(counts), null, 200, false);
		}

		assertEquals(Arrays.asList("A"), parentNames(net.getNode("B")));
		for (Object family : frontierSet) {
			for (Object frontier : (List<?>) family) {
				List<?> parents = (List<?>) ((Object[]) frontier)[1];
				int cells = 0;
				for (int[] row : (int[][]) ((Object[]) frontier)[2]) {
					cells += row.length;
				}
				assertEquals("cells of " + ((Object[]) frontier)[0] + " with parents " + parents,
						2 << parents.size(), cells);
			}
		}
	}

	@Test
	public void testRejectsMissingData() {
		try {
			new ILController(net, new ArrayList<Object>(), variables, null, null, 0, false);
			fail("null data set accepted");
		} catch (IllegalArgumentException expected) {
			assertFalse(expected.getMessage().isEmpty());
		}
		try {
			new ILController(net, new ArrayList<Object>(), variables, new int[1][2], null, 1, true);
			fail("compacted data without a repetition vector accepted");
		} catch (IllegalArgumentException expected) {
			assertFalse(expected.getMessage().isEmpty());
		}
	}
}
