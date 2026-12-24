package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * With several open decisions, the best option of the others is chosen only among combinations that the findings leave possible
 * (#3520). Nothing is seen between the decisions here.
 */
public class BestOverPossibleTest {

	private ProbabilisticNetwork net;

	@Before
	public void setUp() {
		net = new ProbabilisticNetwork("best over possible");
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
		double[] numbers = new double[node.getStatesSize()];
		for (int i = 0; i < numbers.length; i++) {
			numbers[i] = ((TreeVariable) node).getMarginalAt(i);
		}
		return numbers;
	}

	private void observeFirstStates(ProbabilisticNode... nodes) {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (ProbabilisticNode node : nodes) {
			node.addFinding(0);
		}
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
	}

	/** x is impossible whatever D1 is, so D1 is worth what it is with y. */
	@Test
	public void anOptionThatIsImpossible() throws Exception {
		DecisionNode d1 = add(new DecisionNode(), "D1", 2);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "F", 2, d2);
		set(seen, 0, 1, .5, .5);
		set(add(new UtilityNode(), "U", 0, d1, d2), -10, -20, -30, -40);
		observeFirstStates(seen);
		assertArrayEquals(new double[] { -30, -40 }, numbers(d1), 1e-4);
		assertEquals(-30, d2.getMarginalAt(1), 1e-4);
	}

	/** x is impossible with D1 = a and possible with D1 = b, so no option is ruled out by itself. */
	@Test
	public void aCombinationThatIsImpossible() throws Exception {
		DecisionNode d1 = add(new DecisionNode(), "D1", 2);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "F", 2, d1, d2);
		set(seen, 0, 1, .5, .5, .5, .5, .5, .5);
		set(add(new UtilityNode(), "U", 0, d1, d2), -10, -20, -30, -40);
		observeFirstStates(seen);
		assertArrayEquals("a: only y, -30; b: x, -20", new double[] { -30, -20 }, numbers(d1), 1e-4);
		assertArrayEquals("x: only b, -20; y: a, -30", new double[] { -20, -30 }, numbers(d2), 1e-4);
	}

	/**
	 * With x, two findings say that A is s0 and two that it is s1, so all four together have a probability of about 1e-60, which is 0 in
	 * a float. That isn't impossible, so there is no answer instead of a wrong one.
	 */
	@Test
	public void aCombinationThatAFloatLost() throws Exception {
		try {
			observeFour(1e-30);
			fail("no message");
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		}
	}

	@Test
	public void theSameFindingsWithARealZero() throws Exception {
		assertArrayEquals(new double[] { -30, -40 }, observeFour(0), 1e-4);
	}

	@Test
	public void theSameFindingsWhenTheyAreOnlyImprobable() throws Exception {
		assertArrayEquals("x counts", new double[] { -10, -20 }, observeFour(1e-6), 1e-4);
	}

	private double[] observeFour(double other) throws Exception {
		DecisionNode d1 = add(new DecisionNode(), "D1", 2);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1);
		ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
		set(a, .5, .5);
		ProbabilisticNode[] seen = new ProbabilisticNode[4];
		for (int i = 0; i < 4; i++) {
			seen[i] = add(new ProbabilisticNode(), "F" + i, 2, a, d2);
			double withS0 = i < 2 ? 1 : other;
			double withS1 = i < 2 ? other : 1;
			set(seen[i], withS0, 1 - withS0, withS1, 1 - withS1, .5, .5, .5, .5);
		}
		set(add(new UtilityNode(), "U", 0, d1, d2), -10, -20, -30, -40);
		observeFirstStates(seen);
		return numbers(d1);
	}

	/** Random networks with two or three decisions, against adding up all combinations. */
	@Test
	public void randomNetworks() throws Exception {
		int withImpossible = 0;
		for (int run = 0; run < 600; run++) {
			Random random = new Random(run);
			setUp();
			List<DecisionNode> decisions = new ArrayList<DecisionNode>();
			for (int i = 0; i < 2 + run % 2; i++) {
				decisions.add(add(new DecisionNode(), "D" + i, 2 + random.nextInt(2), decisions.toArray(new Node[0])));
			}
			ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
			ProbabilisticNode b = add(new ProbabilisticNode(), "B", 2, pick(random, a, decisions));
			ProbabilisticNode first = add(new ProbabilisticNode(), "F", 2, pick(random, a, decisions));
			ProbabilisticNode second = add(new ProbabilisticNode(), "G", 2, pick(random, b, decisions));
			UtilityNode u = add(new UtilityNode(), "U", 0, pick(random, a, decisions));
			UtilityNode v = add(new UtilityNode(), "V", 0, pick(random, b, decisions));
			fill(random, a, 0);
			fill(random, b, 0);
			fill(random, first, .4);
			fill(random, second, .2);
			for (Node utility : Arrays.<Node>asList(u, v)) {
				for (int i = 0; i < table(utility).tableSize(); i++) {
					table(utility).setValue(i, random.nextInt(100) - (run % 3 == 0 ? 0 : 100));
				}
			}

			double[][] best = new double[decisions.size()][];
			for (int i = 0; i < best.length; i++) {
				best[i] = new double[decisions.get(i).getStatesSize()];
				Arrays.fill(best[i], Double.NEGATIVE_INFINITY);
			}
			int combinations = 1;
			for (DecisionNode decision : decisions) {
				combinations *= decision.getStatesSize();
			}
			boolean isAnyImpossible = false;
			boolean isAnyPossible = false;
			for (int combination = 0; combination < combinations; combination++) {
				Map<Node, Integer> state = new IdentityHashMap<Node, Integer>();
				for (int i = 0, rest = combination; i < best.length; rest /= best[i].length, i++) {
					state.put(decisions.get(i), rest % best[i].length);
				}
				double probability = 0;
				double utility = 0;
				for (int chance = 0; chance < 4; chance++) {
					state.put(a, chance % 2);
					state.put(b, chance / 2);
					state.put(first, 0);
					state.put(second, 0);
					double weight = cell(a, state) * cell(b, state) * cell(first, state) * cell(second, state);
					probability += weight;
					utility += weight * (cell(u, state) + cell(v, state));
				}
				isAnyImpossible |= probability == 0;
				isAnyPossible |= probability > 0;
				for (int i = 0; i < best.length && probability > 0; i++) {
					int option = state.get(decisions.get(i));
					best[i][option] = Math.max(best[i][option], utility / probability);
				}
			}
			if (!isAnyPossible) {
				continue;
			}
			withImpossible += isAnyImpossible ? 1 : 0;
			observeFirstStates(first, second);
			for (int i = 0; i < best.length; i++) {
				for (int option = 0; option < best[i].length; option++) {
					if (best[i][option] > Double.NEGATIVE_INFINITY) {
						assertEquals("run " + run + ", " + decisions.get(i) + " = " + option, best[i][option],
								decisions.get(i).getMarginalAt(option), .01);
					}
				}
			}
		}
		assertTrue("only " + withImpossible, withImpossible > 200);
	}

	/** @return one or two of the decisions, and the chance node in half of the cases */
	private static Node[] pick(Random random, Node chance, List<DecisionNode> decisions) {
		List<Node> parents = new ArrayList<Node>();
		int from = random.nextInt(decisions.size());
		parents.add(decisions.get(from));
		if (random.nextBoolean()) {
			parents.add(decisions.get((from + 1) % decisions.size()));
		}
		if (random.nextBoolean()) {
			parents.add(chance);
		}
		return parents.toArray(new Node[0]);
	}

	private static void fill(Random random, Node node, double zeros) {
		for (int i = 0; i < table(node).tableSize(); i += 2) {
			double p = random.nextDouble() < zeros ? 0 : .1 + .8 * random.nextDouble();
			table(node).setValue(i, (float) p);
			table(node).setValue(i + 1, (float) (1 - p));
		}
	}

	private static double cell(Node node, Map<Node, Integer> state) {
		PotentialTable table = table(node);
		int[] position = new int[table.variableCount()];
		for (int i = 0; i < position.length; i++) {
			Node variable = (Node) table.getVariableAt(i);
			position[i] = variable instanceof UtilityNode ? 0 : state.get(variable);
		}
		return table.getValue(position);
	}
}
