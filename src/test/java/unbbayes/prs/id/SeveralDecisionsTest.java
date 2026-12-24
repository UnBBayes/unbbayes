package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Influence diagrams with several decisions, where each utility depends on only some of them (#3531). No evidence comes after a
 * decision here.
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

		d0.addFinding(0);
		BestPlan.Entry entry = BestPlan.of(net).getEntry(d1);
		assertArrayEquals(new double[] { 40, 50 }, entry.getValues(), 1e-4);
		assertEquals(Collections.singletonList("s1"), entry.getBest());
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
			build(random, 2 + run % 2);
			new JunctionTreeAlgorithm(net).run();
			Map<Node, Integer> entered = new IdentityHashMap<Node, Integer>();
			int made = random.nextInt(decisions.length);
			for (int i = 0; i < made; i++) {
				entered.put(decisions[i], random.nextInt(2));
				decisions[i].addFinding(entered.get(decisions[i]));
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

	private void build(Random random, int count) throws Exception {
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
				double p = .1 + .8 * random.nextDouble();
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
			sum += total(more)[0] / total(states)[0] * average(more, decision, option);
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
