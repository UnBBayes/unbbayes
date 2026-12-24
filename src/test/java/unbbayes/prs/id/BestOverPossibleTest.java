package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTree;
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
	 * D0, D1 and D2 in a row, each with an arc only from the one before, so that the junction tree has two cliques. The findings are
	 * impossible with D1 = a and D2 = a. So D1 = a goes with D2 = b: -10 - 3 or -20 - 3. D1 = b goes with D2 = a: -15 - 2 or -25 - 2.
	 */
	@Test
	public void threeDecisionsInARow() throws Exception {
		for (int more : new int[] { 0, 40 }) { // positive utilities had wrong numbers too
			setUp();
			DecisionNode d0 = add(new DecisionNode(), "D0", 2);
			DecisionNode d1 = add(new DecisionNode(), "D1", 2, d0);
			DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1);
			ProbabilisticNode seen = add(new ProbabilisticNode(), "F", 2, d1, d2);
			set(seen, 0, 1, .5, .5, .5, .5, .5, .5);
			set(add(new UtilityNode(), "U0", 0, d0, d1), more - 10, more - 20, more - 15, more - 25);
			set(add(new UtilityNode(), "U1", 0, d1, d2), -1, -2, -3, -5);
			observeFirstStates(seen);
			assertEquals(2, net.getJunctionTree().getCliques().size());
			assertArrayEquals(new double[] { more - 13, more - 23 }, numbers(d0), 1e-4);
			assertArrayEquals(new double[] { more - 13, more - 17 }, numbers(d1), 1e-4);
			assertArrayEquals("a: only with D1 = b", new double[] { more - 17, more - 13 }, numbers(d2), 1e-4);

			net.initialize(); // without the evidence, D2 = a is possible again
			assertArrayEquals(new double[] { more - 11, more - 21 }, numbers(d0), 1e-4);
			assertArrayEquals(new double[] { more - 11, more - 17 }, numbers(d1), 1e-4);
		}
	}

	/** Two to five decisions in a row, with a utility and a finding on each two neighbours, against adding up all combinations. */
	@Test
	public void randomRows() throws Exception {
		int withImpossible = 0;
		for (int run = 0; run < 400; run++) {
			Random random = new Random(run);
			setUp();
			int count = 2 + run % 4;
			DecisionNode[] row = new DecisionNode[count];
			ProbabilisticNode[] seen = new ProbabilisticNode[count - 1];
			UtilityNode[] utilities = new UtilityNode[count - 1];
			for (int i = 0; i < count; i++) {
				row[i] = i == 0 ? add(new DecisionNode(), "D0", 2) : add(new DecisionNode(), "D" + i, 2, row[i - 1]);
			}
			for (int i = 0; i < count - 1; i++) {
				seen[i] = add(new ProbabilisticNode(), "F" + i, 2, row[i], row[i + 1]);
				fill(random, seen[i], .25);
				utilities[i] = add(new UtilityNode(), "U" + i, 0, row[i], row[i + 1]);
				for (int k = 0; k < 4; k++) {
					table(utilities[i]).setValue(k, random.nextInt(100) - 50);
				}
			}
			double[][] best = new double[count][2];
			for (double[] options : best) {
				Arrays.fill(options, Double.NEGATIVE_INFINITY);
			}
			int possible = 0;
			for (int choices = 0; choices < 1 << count; choices++) {
				Map<Node, Integer> state = new IdentityHashMap<Node, Integer>();
				for (int i = 0; i < count; i++) {
					state.put(row[i], choices >> i & 1);
				}
				double probability = 1;
				double utility = 0;
				for (int i = 0; i < count - 1; i++) {
					state.put(seen[i], 0);
					probability *= cell(seen[i], state);
					utility += cell(utilities[i], state);
				}
				if (probability > 0) {
					possible++;
					for (int i = 0; i < count; i++) {
						int option = state.get(row[i]);
						best[i][option] = Math.max(best[i][option], utility);
					}
				}
			}
			if (possible == 0) {
				continue;
			}
			withImpossible += possible < 1 << count ? 1 : 0;
			observeFirstStates(seen);
			for (int i = 0; i < count; i++) {
				for (int option = 0; option < 2; option++) {
					if (best[i][option] > Double.NEGATIVE_INFINITY) {
						assertEquals("run " + run + ", D" + i + " = " + option, best[i][option], row[i].getMarginalAt(option), .01);
					}
				}
			}
		}
		assertTrue("only " + withImpossible, withImpossible > 200);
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

	/** With y already decided, x isn't an option any more, so it doesn't matter that its findings were lost. */
	@Test
	public void aCombinationThatIsNoLongerOpen() throws Exception {
		four(1e-30);
		DecisionNode d1 = (DecisionNode) net.getNode("D1");
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((DecisionNode) net.getNode("D2")).addFinding(1);
		for (int i = 0; i < 4; i++) {
			((ProbabilisticNode) net.getNode("F" + i)).addFinding(0);
		}
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		assertArrayEquals(new double[] { -30, -40 }, numbers(d1), 1e-4);
	}

	/**
	 * Where nothing is ruled out, the numbers are the products of the tables to the last bit: a division by a probability that isn't
	 * exactly 1 could make one of two equal options look better. That also holds for a decision that is made, whose other options are
	 * 0 in the tables, and after findings that did rule something out are taken back.
	 */
	@Test
	public void nothingIsDividedWhenNothingIsRuledOut() throws Exception {
		int different = 0;
		for (int run = 0; run < 50; run++) {
			Random random = new Random(run);
			setUp();
			DecisionNode d1 = add(new DecisionNode(), "D1", 3);
			DecisionNode d2 = add(new DecisionNode(), "D2", 3, d1);
			ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
			ProbabilisticNode seen = add(new ProbabilisticNode(), "F", 2, a, d1, d2);
			ProbabilisticNode rulesOut = add(new ProbabilisticNode(), "G", 2, d2);
			UtilityNode u = add(new UtilityNode(), "U", 0, a, d1, d2);
			fill(random, a, 0);
			fill(random, seen, 0);
			set(rulesOut, 0, 1, .3, .7, .6, .4);
			for (int i = 0; i < table(u).tableSize(); i++) {
				table(u).setValue(i, random.nextInt(100) - 100);
			}
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			double[] compiled = numbers(d1);

			seen.addFinding(0);
			algorithm.propagate();
			different += productsOfTheTable(d1);

			net.initialize();
			d2.addFinding(1);
			seen.addFinding(0);
			algorithm.propagate();
			different += productsOfTheTable(d1);

			net.initialize();
			rulesOut.addFinding(0);
			algorithm.propagate();
			assertTrue(((Clique) d1.getAssociatedClique()).hasUnevenOptions());
			net.initialize();
			assertFalse(((Clique) d1.getAssociatedClique()).hasUnevenOptions());
			assertArrayEquals("run " + run, compiled, numbers(d1), 0);

			seen.addFinding(0);
			algorithm.propagate();
			different += productsOfTheTable(d1);
		}
		assertTrue("the division would change no bit in these networks", different > 0);
	}

	/**
	 * Checks that the numbers of an open decision are the largest products, not divided by anything.
	 * @return how many of them the division would change
	 */
	private static int productsOfTheTable(DecisionNode decision) {
		Clique clique = (Clique) decision.getAssociatedClique();
		PotentialTable products = (PotentialTable) clique.getUtilityTable().clone();
		products.directOpTab(clique.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		UtilityTable divided = (UtilityTable) products.clone();
		List<Node> others = new ArrayList<Node>(clique.getNodesList());
		others.remove(decision);
		for (Node other : others) {
			products.removeVariable(other);
		}
		divided.directOpTab(divided.removeVariables(others, clique.getProbabilityFunction()), PotentialTable.DIVISION_OPERATOR);
		int different = 0;
		for (int i = 0; i < decision.getStatesSize(); i++) {
			assertEquals(products.getValue(i), decision.getMarginalAt(i), 0);
			different += divided.getValue(i) != products.getValue(i) ? 1 : 0;
		}
		return different;
	}

	@Test
	public void theSameFindingsWithARealZero() throws Exception {
		assertArrayEquals(new double[] { -30, -40 }, observeFour(0), 1e-4);
	}

	@Test
	public void theSameFindingsWhenTheyAreOnlyImprobable() throws Exception {
		assertArrayEquals("x counts", new double[] { -10, -20 }, observeFour(1e-6), 1e-4);
	}

	/** A 0 in the table that is only too small for a float: the exact logarithm says that the finding is possible with x. */
	@Test
	public void aCombinationThatOnlyTheLogarithmsKnow() throws Exception {
		for (boolean isKnown : new boolean[] { false, true }) {
			setUp();
			DecisionNode d1 = add(new DecisionNode(), "D1", 2);
			DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1);
			ProbabilisticNode seen = add(new ProbabilisticNode(), "F", 2, d2);
			set(seen, 0, 1, .5, .5);
			set(add(new UtilityNode(), "U", 0, d1, d2), -10, -20, -30, -40);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			if (isKnown) {
				((JunctionTree) net.getJunctionTree()).setLogTables(
						Collections.<Node, double[]>singletonMap(seen, new double[] { -200, 0, Math.log(.5), Math.log(.5) }));
			}
			seen.addFinding(0);
			algorithm.propagate();
			boolean isTooImprobable = false;
			try {
				JunctionTreeAlgorithm.checkEvidence(algorithm);
				assertArrayEquals(new double[] { -30, -40 }, numbers(d1), 1e-4);
			} catch (ImpossibleEvidenceException e) {
				isTooImprobable = e.isTooImprobable();
			}
			assertEquals(isKnown, isTooImprobable);
		}
	}

	/**
	 * Every option of D2 but the first is impossible. A = s1 is lost in a float, so each 0 has to be asked about. That is done for up
	 * to 1000 combinations; with more, there is no answer.
	 */
	@Test(timeout = 20000)
	public void tooManyCombinationsToAsk() throws Exception {
		for (int options : new int[] { 10, 1100 }) {
			setUp();
			DecisionNode d1 = add(new DecisionNode(), "D1", 2);
			DecisionNode d2 = add(new DecisionNode(), "D2", options, d1);
			ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
			set(a, .5, .5);
			ProbabilisticNode[] seen = new ProbabilisticNode[2];
			for (int i = 0; i < 2; i++) {
				seen[i] = add(new ProbabilisticNode(), "F" + i, 2, a, d2);
				double[] cells = new double[4 * options];
				for (int k = 0; k < cells.length; k += 2) {
					cells[k] = k == 0 ? 1 : k == 2 ? 1e-30 : 0;
					cells[k + 1] = 1 - cells[k];
				}
				set(seen[i], cells);
			}
			double[] utilities = new double[2 * options];
			Arrays.fill(utilities, -1);
			utilities[0] = -10;
			utilities[1] = -20;
			set(add(new UtilityNode(), "U", 0, d1, d2), utilities);
			boolean isTooImprobable = false;
			try {
				observeFirstStates(seen);
				assertArrayEquals(new double[] { -10, -20 }, numbers(d1), 1e-4);
			} catch (ImpossibleEvidenceException e) {
				isTooImprobable = e.isTooImprobable();
			}
			assertEquals(options + " options", options > 1000, isTooImprobable);
		}
	}

	private double[] observeFour(double other) throws Exception {
		ProbabilisticNode[] seen = four(other);
		observeFirstStates(seen);
		return numbers(net.getNode("D1"));
	}

	private ProbabilisticNode[] four(double other) throws Exception {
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
		return seen;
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
