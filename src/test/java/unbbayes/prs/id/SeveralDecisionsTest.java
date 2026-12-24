package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Influence diagrams with several decisions, where each utility depends on only some of them (#3531). No evidence comes after a
 * decision that is still open.
 */
public class SeveralDecisionsTest {

	private ProbabilisticNetwork net;

	@Before
	public void setUp() {
		net = new ProbabilisticNetwork("several decisions");
	}

	private <T extends Node> T add(T node, String name, int states, Node... parents) throws Exception {
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		if (!(node instanceof DecisionNode)) {
			table(node).addVariable(node);
		}
		net.addNode(node);
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		return node;
	}

	private static PotentialTable table(Node node) {
		return (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
	}

	private static void set(Node node, double... cells) {
		assertEquals(table(node).tableSize(), cells.length);
		for (int i = 0; i < cells.length; i++) {
			table(node).setValue(i, (float) cells[i]);
		}
	}

	private static double[] numbers(Node node) {
		return new double[] { ((TreeVariable) node).getMarginalAt(0), ((TreeVariable) node).getMarginalAt(1) };
	}

	/**
	 * X says nothing about A, so U is 20 on average whatever D2 is. With V, D1 = s0 gives 20 + 20 (D2 = s1) and D1 = s1 gives
	 * 20 + 30 (D2 = s0).
	 */
	@Test
	public void noUtilityIsLost() throws Exception {
		ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
		ProbabilisticNode x = add(new ProbabilisticNode(), "X", 2, a);
		DecisionNode d0 = add(new DecisionNode(), "D0", 2);
		DecisionNode d1 = add(new DecisionNode(), "D1", 2, d0);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1, x);
		set(a, .5, .5);
		set(x, .5, .5, .5, .5);
		set(add(new UtilityNode(), "U", 0, a, d2), 40, 0, 0, 40);
		set(add(new UtilityNode(), "V", 0, d1, d2), -30, 30, 20, -60);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		algorithm.propagate();
		assertArrayEquals(new double[] { 50, 50 }, numbers(d0), 1e-4);
		assertArrayEquals(new double[] { 40, 50 }, numbers(d1), 1e-4);
		assertArrayEquals(new double[] { 50, 40 }, numbers(d2), 1e-4);

		// BestPlan, before each decision
		assertPlan(d0, 50, 50, "s0", "s1");
		d0.addFinding(0);
		assertPlan(d1, 40, 50, "s1");
		d1.addFinding(1);
		assertPlan(d2, 50, -40, "s0");
	}

	private void assertPlan(DecisionNode decision, double first, double second, String... best) {
		BestPlan.Entry entry = BestPlan.of(net).getEntry(decision);
		assertArrayEquals(new double[] { first, second }, entry.getValues(), 1e-4);
		assertEquals(Arrays.asList(best), entry.getBest());
	}

	/** D0 is open, D1 is made and D2 is open. The evidence rules out an option of D2, which the engine shows as 0 (#3490). */
	@Test
	public void evidenceAfterALaterOpenDecision() throws Exception {
		DecisionNode d0 = add(new DecisionNode(), "D0", 2);
		DecisionNode d1 = add(new DecisionNode(), "D1", 2, d0);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1);
		ProbabilisticNode f = add(new ProbabilisticNode(), "F", 2, d2);
		set(f, 0, 1, .5, .5);
		set(add(new UtilityNode(), "U", 0, d0, d2), -10, -20, -30, -40);
		new JunctionTreeAlgorithm(net).run();
		d1.addFinding(0);
		f.addFinding(0);
		BestPlan plan = BestPlan.of(net);
		for (Node node : new Node[] { d0, d2 }) {
			assertEquals(BestPlan.Status.DECIDE_FIRST, plan.getEntry(node).getStatus());
			assertEquals("D0", plan.getEntry(node).getDecision());
		}
	}

	// ---- the size of the junction tree ----

	/**
	 * Decisions in a row, each with its own utility. The decision i sees the score i, which matters again for the decision
	 * <code>i + scores</code>. The links between a decision's neighbours put all the scores into one clique.
	 */
	private DecisionNode[] scores(int scores) throws Exception {
		return scores(scores, 1);
	}

	/** @param seen the number of scores that the first decision sees */
	private DecisionNode[] scores(int scores, int seen) throws Exception {
		ProbabilisticNode[] score = new ProbabilisticNode[scores];
		for (int i = 0; i < scores; i++) {
			score[i] = add(new ProbabilisticNode(), "S" + i, 4);
			set(score[i], .25, .25, .25, .25);
		}
		DecisionNode[] row = new DecisionNode[2 * scores];
		for (int i = 0; i < row.length; i++) {
			Node own = score[i % scores];
			row[i] = i == 0 ? add(new DecisionNode(), "D0", 2, own) : add(new DecisionNode(), "D" + i, 2, row[i - 1], own);
			set(add(new UtilityNode(), "U" + i, 0, row[i], own), 1, 2, 3, 4, 5, 6, 7, 8);
		}
		for (int i = 1; i < seen; i++) {
			net.addEdge(new Edge(score[i], row[0]));
		}
		return row;
	}

	/** With the links, the largest clique would have more than four million cells. */
	@Test(timeout = 20000)
	public void tooLargeWithTheLinks() throws Exception {
		scores(11);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertTrue(algorithm.isDecisionLinksLeftOut());
		assertTrue(algorithm.getLastTriangulationReport().getChosenLargestCliqueCells() < 1000);
		List<BestPlan.Entry> entries = BestPlan.of(net).getEntries();
		assertEquals(33, entries.size());
		for (BestPlan.Entry entry : entries) {
			assertEquals(BestPlan.Status.TOO_LARGE, entry.getStatus());
			assertNull(entry.getDecision());
			assertEquals(0, entry.getValues().length);
		}
	}

	/** Four states for each of 8 scores and two for each of two decisions are 262,144 cells: the limit. One score more is too large. */
	@Test(timeout = 20000)
	public void theLimit() throws Exception {
		scores(8);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertFalse(algorithm.isDecisionLinksLeftOut());
		assertEquals(262144, algorithm.getLastTriangulationReport().getChosenLargestCliqueCells());
		// it took 50 s while the largest cell was found in quadratic time
		assertEquals(BestPlan.Status.BEST_FOR_EACH_RESULT, BestPlan.of(net).getEntry(net.getNode("D0")).getStatus());

		setUp();
		scores(9);
		algorithm.setNetwork(net);
		algorithm.run();
		assertTrue(algorithm.isDecisionLinksLeftOut());

		// the same instance, with a network that has no decision
		setUp();
		set(add(new ProbabilisticNode(), "A", 2), .5, .5);
		algorithm.setNetwork(net);
		algorithm.run();
		assertFalse(algorithm.isDecisionLinksLeftOut());
	}

	/**
	 * {@link BestPlan} has a limit of its own, for the cells times the results: 262,144 cells with 16 results are just inside. With 64
	 * results it says at once that the diagram is too large, and entering one of the scores brings the numbers.
	 */
	@Test(timeout = 60000)
	public void manyResultsInALargeDiagram() throws Exception {
		DecisionNode first = scores(8, 3)[0];
		for (BestPlan.Entry entry : BestPlan.of(net).getEntries()) {
			assertEquals(BestPlan.Status.TOO_LARGE, entry.getStatus());
		}
		new JunctionTreeAlgorithm(net).run(); // the window still has its numbers
		assertArrayEquals(new double[] { 79, 80 }, numbers(first), 1e-3);
		((ProbabilisticNode) net.getNode("S2")).addFinding(0);
		BestPlan.Entry entry = BestPlan.of(net).getEntry(first);
		assertEquals(BestPlan.Status.BEST_FOR_EACH_RESULT, entry.getStatus());
		assertEquals(16, entry.getResults().size());

		// the first decision has 4 results, and the second one 64
		setUp();
		DecisionNode second = scores(8)[1];
		net.addEdge(new Edge(net.getNode("S2"), second));
		assertEquals(BestPlan.Status.TOO_LARGE, BestPlan.of(net).getEntry(second).getStatus());
	}

	/** The utility alone has 524,288 cells. Leaving the links out makes nothing smaller, so they stay, with the right numbers. */
	@Test(timeout = 20000)
	public void largeWithAndWithoutTheLinks() throws Exception {
		Node[] parents = new Node[10];
		for (int i = 0; i < 9; i++) {
			parents[i] = add(new ProbabilisticNode(), "A" + i, 4);
			set(parents[i], .25, .25, .25, .25);
		}
		DecisionNode decision = add(new DecisionNode(), "D", 2);
		parents[9] = decision;
		Node utility = add(new UtilityNode(), "U", 0, parents);
		for (int i = 0; i < table(utility).tableSize(); i++) {
			table(utility).setValue(i, i < table(utility).tableSize() / 2 ? 1 : 3); // the decision is the last variable
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertFalse(algorithm.isDecisionLinksLeftOut());
		assertArrayEquals(new double[] { 1, 3 }, numbers(decision), 1e-4);
	}

	/** The action passes the status on, and its text doesn't send the reader to numbers that aren't there. */
	@Test(timeout = 20000)
	public void theActionSaysThatTheDiagramIsTooLarge() throws Exception {
		scores(11);
		NetworkSession session = new NetworkSession(net, new UndoManager(), null);
		ActionResult result = ActionRegistry.standard().run(session, "expected_utilities", null);
		assertTrue(result.toString(), result.isOk());
		JSONArray nodes = result.getData().getJSONObject("bestPlan").getJSONArray("nodes");
		assertEquals(33, nodes.length());
		for (int i = 0; i < nodes.length(); i++) {
			assertEquals("too_large", nodes.getJSONObject(i).getString("status"));
			assertFalse(nodes.getJSONObject(i).has("decision"));
		}
		assertTrue(result.getSummary(), result.getSummary().endsWith("The diagram is too large for bestPlan, which has no numbers."));
	}

	/** The same diagram with fewer decisions keeps the links, and the first decision has every utility. */
	@Test
	public void smallEnoughWithTheLinks() throws Exception {
		DecisionNode first = scores(3)[0];
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertFalse(algorithm.isDecisionLinksLeftOut());
		// the second option is never worse: 2, 4, 6 or 8 for each decision; the first option costs 1 once
		assertArrayEquals(new double[] { 29, 30 }, numbers(first), 1e-3);
	}

	/** Without decisions, the elimination order and the cliques are those from before #3531. */
	@Test
	public void nothingChangesWithoutDecisions() throws Exception {
		Random random = new Random(7);
		Node[] nodes = new Node[14];
		for (int i = 0; i < nodes.length; i++) {
			List<Node> parents = new ArrayList<Node>();
			for (int k = Math.max(0, i - 5); k < i; k++) {
				if (random.nextInt(3) == 0) {
					parents.add(nodes[k]);
				}
			}
			nodes[i] = add(new ProbabilisticNode(), "N" + i, 2 + random.nextInt(2), parents.toArray(new Node[0]));
			PotentialTable table = table(nodes[i]);
			for (int c = 0; c < table.tableSize(); c++) {
				table.setValue(c, 1f / nodes[i].getStatesSize());
			}
		}
		final StringBuilder order = new StringBuilder();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net) {
			@Override
			public List<INode> triangulate(ProbabilisticNetwork network) {
				List<INode> nodes = super.triangulate(network);
				order.append(nodes);
				return nodes;
			}
		};
		algorithm.run();
		StringBuilder cliques = new StringBuilder();
		for (Clique clique : net.getJunctionTree().getCliques()) {
			cliques.append(clique.getNodesList());
		}
		assertEquals("[ (N13),  (N12),  (N10),  (N9),  (N0),  (N1),  (N11),  (N2),  (N8),  (N7),  (N6),  (N5),  (N4),  (N3"
				+ ")] [ (N3),  (N4),  (N5),  (N6),  (N7)][ (N3),  (N4),  (N6),  (N7),  (N8)][ (N2),  (N3),  (N4),  (N5)"
				+ ",  (N6)][ (N11),  (N6),  (N7),  (N8)][ (N1),  (N2),  (N3),  (N4),  (N5)][ (N0),  (N1),  (N2),  (N4)]"
				+ "[ (N11),  (N12),  (N7),  (N8),  (N9)][ (N10),  (N7),  (N9)][ (N10),  (N13)]",
				order + " " + cliques);
		assertFalse(algorithm.isDecisionLinksLeftOut());
	}

	// ---- random networks, against the full tables ----

	private ProbabilisticNode[] chance;
	private DecisionNode[] decisions;
	private UtilityNode[] utilities;
	/** the decision before which X and Y are seen; the number of decisions if never */
	private int[] seenBefore;

	/** For the first open decision and the next one, {@link BestPlan} gives what the best choices later on lead to. */
	@Test
	public void bestPlanAgreesWithTheFullTables() throws Exception {
		int checked = 0;
		for (int run = 0; run < 1500; run++) {
			Random random = new Random(run);
			setUp();
			build(random, run % 10 == 0 ? 4 : 2 + run % 2, run % 4 > 1);
			new JunctionTreeAlgorithm(net).run();
			Map<Node, Integer> entered = new IdentityHashMap<Node, Integer>();
			int made = random.nextInt(decisions.length);
			for (int i = 0; i < made; i++) {
				entered.put(decisions[i], random.nextInt(2));
				decisions[i].addFinding(entered.get(decisions[i]));
			}
			for (int k = 0; k < 2; k++) { // evidence that can come after a decision already made
				if (seenBefore[k] <= made && random.nextInt(3) == 0) {
					entered.put(chance[k + 1], 0);
					chance[k + 1].addFinding(0);
				}
			}
			if (total(entered)[0] == 0) {
				continue; // with the zeros, the evidence can be impossible
			}
			for (BestPlan.Entry entry : BestPlan.of(net).getEntries()) {
				int index = Arrays.asList(decisions).indexOf(entry.getNode());
				Map<Node, Integer> given = with(entered, entry.getAssumedChoices());
				if (entry.getStatus() == BestPlan.Status.EXPECTED_UTILITIES) {
					assertArrayEquals("run " + run + ", " + entry.getNode(),
							new double[] { average(given, index, 0), average(given, index, 1) }, entry.getValues(), .01);
					checked++;
				}
				for (BestPlan.Result result : entry.getResults()) {
					Map<Node, Integer> then = with(given, result.getGiven());
					assertArrayEquals("run " + run + ", " + entry.getNode() + " after " + result.getGiven(),
							new double[] { utility(then, index, 0), utility(then, index, 1) }, result.getExpectedUtilities(), .01);
					checked++;
				}
			}
		}
		assertTrue("only " + checked, checked > 2000);
	}

	/** @param zeros whether some rows of the tables have a certain state */
	private void build(Random random, int count, boolean zeros) throws Exception {
		ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
		ProbabilisticNode x = add(new ProbabilisticNode(), "X", 2, a);
		ProbabilisticNode y = add(new ProbabilisticNode(), "Y", 2, a);
		chance = new ProbabilisticNode[] { a, x, y };
		decisions = new DecisionNode[count];
		seenBefore = new int[] { random.nextInt(count + 1), random.nextInt(count + 1) };
		for (int i = 0; i < count; i++) {
			List<Node> parents = new ArrayList<Node>();
			if (i > 0) {
				parents.add(decisions[i - 1]);
			}
			for (int k = 0; k < 2; k++) {
				if (seenBefore[k] == i) {
					parents.add(chance[k + 1]);
				} else if (seenBefore[k] > i - 1 && i > 0 && random.nextInt(3) == 0) {
					net.addEdge(new Edge(decisions[i - 1], chance[k + 1]));
				}
			}
			decisions[i] = add(new DecisionNode(), "D" + i, 2, parents.toArray(new Node[0]));
		}
		utilities = new UtilityNode[] { add(new UtilityNode(), "U", 0, a, decisions[random.nextInt(count)]),
				add(new UtilityNode(), "V", 0, decisions[random.nextInt(count)], y),
				add(new UtilityNode(), "W", 0, decisions[0], decisions[1 + random.nextInt(count - 1)]) };
		for (Node node : chance) {
			for (int i = 0; i < table(node).tableSize(); i += 2) {
				double p = zeros && random.nextInt(3) == 0 ? random.nextInt(2) : .1 + .8 * random.nextDouble();
				table(node).setValue(i, (float) p);
				table(node).setValue(i + 1, (float) (1 - p));
			}
		}
		for (Node node : utilities) {
			for (int i = 0; i < table(node).tableSize(); i++) {
				table(node).setValue(i, random.nextInt(100) - 50);
			}
		}
	}

	private Map<Node, Integer> with(Map<Node, Integer> states, Map<String, String> more) {
		Map<Node, Integer> all = new IdentityHashMap<Node, Integer>(states);
		more.forEach((name, state) -> all.put(net.getNode(name), Integer.valueOf(state.substring(1))));
		return all;
	}

	private static Map<Node, Integer> with(Map<Node, Integer> states, Node node, int state) {
		Map<Node, Integer> all = new IdentityHashMap<Node, Integer>(states);
		all.put(node, state);
		return all;
	}

	/** @return the expected utility of an option, averaged over what is known then and not entered */
	private double average(Map<Node, Integer> states, int decision, int option) {
		Node unknown = unknown(states, decision);
		if (unknown == null) {
			return utility(states, decision, option);
		}
		double sum = 0;
		for (int i = 0; i < 2; i++) {
			Map<Node, Integer> more = with(states, unknown, i);
			double probability = total(more)[0];
			sum += probability == 0 ? 0 : probability / total(states)[0] * average(more, decision, option);
		}
		return sum;
	}

	private double utility(Map<Node, Integer> states, int decision, int option) {
		Map<Node, Integer> chosen = with(states, decisions[decision], option);
		return best(chosen, decision + 1) / total(chosen)[0];
	}

	/** @return the probability times the utility if the best choice is made for each result, from a decision on */
	private double best(Map<Node, Integer> states, int decision) {
		if (decision == decisions.length) {
			return total(states)[1];
		}
		Node unknown = unknown(states, decision);
		if (unknown != null) {
			return best(with(states, unknown, 0), decision) + best(with(states, unknown, 1), decision);
		}
		return Math.max(best(with(states, decisions[decision], 0), decision + 1), best(with(states, decisions[decision], 1), decision + 1));
	}

	private Node unknown(Map<Node, Integer> states, int decision) {
		for (int k = 0; k < 2; k++) {
			if (seenBefore[k] <= decision && !states.containsKey(chance[k + 1])) {
				return chance[k + 1];
			}
		}
		return null;
	}

	/** @return the probability of these states, and the same times the utility; an open decision counts as its first option */
	private double[] total(Map<Node, Integer> states) {
		double[] total = new double[2];
		for (int i = 0; i < 8; i++) {
			Map<Node, Integer> all = new IdentityHashMap<Node, Integer>(states);
			boolean fits = true;
			for (int k = 0; k < 3; k++) {
				int state = i >> k & 1;
				fits &= states.getOrDefault(chance[k], state) == state;
				all.put(chance[k], state);
			}
			for (DecisionNode decision : decisions) {
				all.putIfAbsent(decision, 0);
			}
			if (fits) {
				double probability = cell(chance[0], all) * cell(chance[1], all) * cell(chance[2], all);
				total[0] += probability;
				total[1] += probability * (cell(utilities[0], all) + cell(utilities[1], all) + cell(utilities[2], all));
			}
		}
		return total;
	}

	private static double cell(Node node, Map<Node, Integer> states) {
		PotentialTable table = table(node);
		int[] position = new int[table.variableCount()];
		for (int i = 0; i < position.length; i++) {
			Node variable = (Node) table.getVariableAt(i);
			position[i] = variable instanceof UtilityNode ? 0 : states.get(variable);
		}
		return table.getValue(position);
	}
}
