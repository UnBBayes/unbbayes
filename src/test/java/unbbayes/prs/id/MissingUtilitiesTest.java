package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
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

/** With two open decisions, a finding below one of them can make the numbers of the other wrong. Then it has none (#3528). */
public class MissingUtilitiesTest {

	private ProbabilisticNetwork net;

	@Before
	public void setUp() {
		net = new ProbabilisticNetwork("missing utilities");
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

	private void propagate(Node... entered) {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((ProbabilisticNode) net.getNode("Review")).addFinding(0);
		for (Node node : entered) {
			((TreeVariable) node).addFinding(0);
		}
		algorithm.propagate();
	}

	private String text(DecisionNode without, Locale locale) {
		return MissingUtilities.of(net).get(without).getText(without, Node::getName, locale);
	}

	/** The order is easy or hard; D2 sees it. A good review is entered. The engine gives D1 55.18 and 50.18; the most is 59.34 and 54.34. */
	@Test
	public void theFirstDecision() throws Exception {
		ProbabilisticNode order = add(new ProbabilisticNode(), "Order", 2);
		set(order, .5, .5);
		DecisionNode d1 = add(new DecisionNode(), "D1", 2);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1, order);
		set(add(new ProbabilisticNode(), "Review", 2, order, d2), .9, .1, .01, .99, .9, .1, .8, .2);
		set(add(new UtilityNode(), "U", 0, order, d2), 60, 0, 50, 40);
		set(add(new UtilityNode(), "V", 0, d1), 0, -5);
		propagate();
		assertEquals(Collections.singleton(d1), MissingUtilities.of(net).keySet());
		assertEquals("No expected utilities for D1 yet. Decide D2, add evidence on Order, or remove the evidence on Review.",
				text(d1, Locale.ROOT));
		assertEquals("Ainda não há utilidades esperadas para D1. Decida D2, adicione uma evidência em Order ou remova a evidência de Review.",
				text(d1, new Locale("pt")));

		propagate(order);
		assertTrue(MissingUtilities.of(net).isEmpty());
		assertArrayEquals(new double[] { 60, 55 }, numbers(d1), 1e-3);
	}

	/** The order is seen before D1, and the review depends on D1. The engine gives D2 45.55 and 47.59; the most is 59.34 and 49.89. */
	@Test
	public void theSecondDecision() throws Exception {
		ProbabilisticNode order = add(new ProbabilisticNode(), "Order", 2);
		set(order, .5, .5);
		DecisionNode d1 = add(new DecisionNode(), "D1", 2, order);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1, order);
		set(add(new ProbabilisticNode(), "Review", 2, order, d1), .9, .1, .01, .99, .9, .1, .8, .2);
		set(add(new UtilityNode(), "W", 0, order, d2), 60, 0, 50, 40);
		propagate();
		assertEquals(Collections.singleton(d2), MissingUtilities.of(net).keySet());
		assertEquals("No expected utilities for D2 yet. Decide D1, add evidence on Order, or remove the evidence on Review.", text(d2, Locale.ROOT));

		propagate(d1);
		assertTrue(MissingUtilities.of(net).isEmpty());
		propagate(d2); // made, and its number would be wrong all the same
		assertEquals(Collections.singleton(d2), MissingUtilities.of(net).keySet());
	}

	/** What the text says with one, two and three nodes, and with two decisions in the way of a third. */
	@Test
	public void theText() throws Exception {
		ProbabilisticNode[] seen = new ProbabilisticNode[3];
		ProbabilisticNode[] found = new ProbabilisticNode[3];
		DecisionNode d1 = add(new DecisionNode(), "D1", 2);
		for (int i = 0; i < 3; i++) {
			seen[i] = add(new ProbabilisticNode(), "S" + i, 2);
		}
		DecisionNode d3 = add(new DecisionNode(), "D3", 2); // the network has them in another order than they are made
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1, seen[0], seen[1], seen[2]);
		net.addEdge(new Edge(d2, d3));
		for (int i = 0; i < 3; i++) {
			found[i] = add(new ProbabilisticNode(), "F" + i, 2, d2);
			found[i].addFinding(0);
		}
		assertEquals("No expected utilities for D1 yet. Decide D2, add evidence on everything that is known at D2, or remove the evidence that"
				+ " depends on D2.", text(d1, Locale.ROOT));
		assertEquals("Ainda não há utilidades esperadas para D1. Decida D2, adicione evidências em tudo o que se sabe em D2 ou remova as"
				+ " evidências que dependem de D2.", text(d1, new Locale("pt")));
		seen[0].addFinding(0);
		found[0].resetEvidence();
		assertEquals("No expected utilities for D1 yet. Decide D2, add evidence on S1 and S2, or remove the evidence on F1 and F2.",
				text(d1, Locale.ROOT));

		ProbabilisticNode late = add(new ProbabilisticNode(), "Late", 2, d3);
		late.addFinding(0);
		Map<DecisionNode, MissingUtilities> missing = MissingUtilities.of(net);
		assertEquals("in the order in which they are made", Arrays.asList(d1, d2, d3), new ArrayList<DecisionNode>(missing.keySet()));
		assertEquals("the earlier one", Arrays.asList(d2, d3, d2),
				Arrays.asList(missing.get(d1).getDecision(), missing.get(d2).getDecision(), missing.get(d3).getDecision()));

		assertEquals("No best option for D3: the evidence on Late depends on this decision. The numbers answer a what-if. They don't say which"
				+ " option to choose.", MissingUtilities.getNoBestText(d3, MissingUtilities.findingsBelow(d3), Node::getName, Locale.ROOT));
		assertEquals("Sem melhor opção para D2: parte das evidências depende desta decisão. Os números respondem a um \"e se\". Eles não dizem"
				+ " qual opção escolher.", MissingUtilities.getNoBestText(d2, MissingUtilities.findingsBelow(d2), Node::getName, new Locale("pt")));
	}

	/** Only one certain state counts as entered, and evidence behind a decision that is made doesn't depend on what comes before it. */
	@Test
	public void whatCounts() throws Exception {
		ProbabilisticNode order = add(new ProbabilisticNode(), "Order", 3);
		DecisionNode d1 = add(new DecisionNode(), "D1", 2);
		DecisionNode d2 = add(new DecisionNode(), "D2", 2, d1, order);
		ProbabilisticNode review = add(new ProbabilisticNode(), "Review", 2, d2);
		review.addLikeliHood(new float[] { 1, .5f });
		assertEquals("a likelihood below", Collections.singletonList(review), MissingUtilities.findingsBelow(d1));
		order.addFinding(0, true); // one state is ruled out, and two are left
		assertEquals(Collections.singletonList(order), MissingUtilities.of(net).get(d1).getUnknown());
		order.resetEvidence();
		order.addLikeliHood(new float[] { 1, .5f, .5f });
		assertEquals(Collections.singletonList(order), MissingUtilities.of(net).get(d1).getUnknown());
		order.resetEvidence();
		order.addFinding(0);
		assertTrue(MissingUtilities.of(net).isEmpty());

		order.resetEvidence();
		d2.addFinding(0);
		assertTrue(MissingUtilities.findingsBelow(d1).isEmpty());
		assertTrue("a decision that is made", MissingUtilities.findingsBelow(d2).isEmpty());
	}

	/** The passes to the root for D2, with 64 options, would go through 26 million cells: over the limit of about 16.8 million. */
	@Test
	public void aNetworkThatIsTooLarge() throws Exception {
		ProbabilisticNode known = add(new ProbabilisticNode(), "Known", 2);
		DecisionNode d1 = add(new DecisionNode(), "D1", 3, known);
		add(new UtilityNode(), "U", 0, known, d1);
		ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
		ProbabilisticNode[] seen = new ProbabilisticNode[10];
		DecisionNode d2 = add(new DecisionNode(), "D2", 64);
		net.addEdge(new Edge(d1, d2));
		for (int i = 0; i < seen.length; i++) {
			seen[i] = add(new ProbabilisticNode(), "X" + i, 2, a, d1);
			set(seen[i], .5, .5, .5, .5, .5, .5, .5, .5, .5, .5, .5, .5);
			net.addEdge(new Edge(seen[i], d2));
		}
		add(new UtilityNode(), "V", 0, a, d2);
		for (int i = 0; i < 128; i++) {
			table(net.getNode("V")).setValue(i, i);
		}
		set(known, .5, .5);
		set(a, .5, .5);
		assertTrue("not compiled yet", MissingUtilities.of(net).isEmpty());
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		algorithm.propagate();
		assertEquals(Collections.singleton(d2), MissingUtilities.of(net).keySet());
		assertEquals(0, d2.getMarginalAt(63), 0);
		assertEquals(126.5, d1.getMarginalAt(0), 1e-3);
		assertEquals("No expected utilities for D2 yet. This network is too large to calculate them while D1 is open, so decide D1 first.",
				text(d2, Locale.ROOT));
		assertEquals("Ainda não há utilidades esperadas para D2. Esta rede é grande demais para calculá-las enquanto D1 estiver em aberto,"
				+ " por isso decida D1 primeiro.", text(d2, new Locale("pt")));

		// with two of three options left, D1 is still to be decided (#3675)
		d1.addFinding(2, true);
		algorithm.propagate();
		assertEquals(d1, MissingUtilities.of(net).get(d2).getDecision());

		algorithm.reset();
		d1.addFinding(0);
		algorithm.propagate();
		assertTrue("the advice helps", MissingUtilities.of(net).isEmpty());
		assertEquals(126.5, d2.getMarginalAt(63), 1e-3);
	}

	private DecisionNode[] decisions;
	private ProbabilisticNode[] chance;
	private UtilityNode[] utilities;
	/** X and Y are seen before this decision; the number of decisions if never */
	private int[] seenBefore;
	/** what is entered; -1 for nothing */
	private int[] options;
	private int[] states;
	private float[][] likelihoods;

	/**
	 * Every number that is left is right: the largest expected utility that an option gets with any rules for the other open decisions, by
	 * adding up all combinations. Random diagrams with two or three decisions, some of them made, and evidence anywhere.
	 */
	@Test
	public void everyNumberThatIsLeftIsRight() throws Exception {
		int[] left = new int[2];
		int[] leftOut = new int[2];
		int wrongAndMade = 0;
		for (int run = 0; run < 4000; run++) {
			setUp();
			JunctionTreeAlgorithm algorithm = build(new Random(run), run % 2 == 0);
			double[][][] sums = sums();
			if (Arrays.stream(sums[0]).flatMapToDouble(Arrays::stream).sum() == 0) {
				continue;
			}
			algorithm.propagate();
			Map<DecisionNode, MissingUtilities> missing = MissingUtilities.of(net);
			for (int i = 0; i < decisions.length; i++) {
				for (int option = 0; option < 2; option++) {
					double best = options[i] >= 0 && options[i] != option ? Double.NaN : best(0, i, option, new int[decisions.length][], sums);
					if (Double.isNaN(best) || best == Double.NEGATIVE_INFINITY) {
						continue; // not chosen, or impossible
					}
					boolean right = Math.abs(best - decisions[i].getMarginalAt(option)) < .01;
					if (missing.containsKey(decisions[i])) {
						leftOut[right ? 0 : 1]++;
						wrongAndMade += right || options[i] < 0 ? 0 : 1;
					} else {
						left[right ? 0 : 1]++;
						assertTrue("run " + run + ", " + decisions[i] + " = s" + option + ": " + best + ", not "
								+ decisions[i].getMarginalAt(option), right);
					}
				}
			}
		}
		assertTrue("left " + Arrays.toString(left) + ", left out " + Arrays.toString(leftOut) + ", made " + wrongAndMade,
				left[0] > 10000 && leftOut[1] > leftOut[0] && wrongAndMade > 100);
	}

	private JunctionTreeAlgorithm build(Random random, boolean zeros) throws Exception {
		int count = 2 + random.nextInt(2);
		ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2);
		chance = new ProbabilisticNode[] { a, add(new ProbabilisticNode(), "X", 2, a), add(new ProbabilisticNode(), "Y", 2, a), null };
		seenBefore = new int[] { random.nextInt(count + 1), random.nextInt(count + 1) };
		decisions = new DecisionNode[count];
		for (int i = 0; i < count; i++) {
			List<Node> parents = new ArrayList<Node>();
			if (i > 0) {
				parents.add(decisions[i - 1]);
			}
			for (int k = 0; k < 2; k++) {
				if (seenBefore[k] == i) {
					parents.add(chance[k + 1]);
				} else if (seenBefore[k] > i && i > 0 && random.nextInt(3) == 0) {
					net.addEdge(new Edge(decisions[i - 1], chance[k + 1]));
				}
			}
			decisions[i] = add(new DecisionNode(), "D" + i, 2, parents.toArray(new Node[0]));
		}
		List<Node> above = new ArrayList<Node>();
		for (Node node : net.getNodes()) {
			if (random.nextInt(node instanceof DecisionNode ? 3 : 2) == 0) {
				above.add(node);
			}
		}
		chance[3] = add(new ProbabilisticNode(), "F", 2, above.toArray(new Node[0]));
		utilities = new UtilityNode[] { add(new UtilityNode(), "U", 0, a, decisions[random.nextInt(count)]),
				add(new UtilityNode(), "V", 0, decisions[random.nextInt(count)], chance[2]),
				add(new UtilityNode(), "W", 0, decisions[0], decisions[1 + random.nextInt(count - 1)]) };
		for (Node node : chance) {
			for (int i = 0; i < table(node).tableSize(); i += 2) {
				double p = zeros && random.nextInt(3) == 0 ? random.nextInt(2) : .05 + .9 * random.nextDouble();
				table(node).setValue(i, (float) p);
				table(node).setValue(i + 1, (float) (1 - p));
			}
		}
		for (Node node : utilities) {
			for (int i = 0; i < table(node).tableSize(); i++) {
				table(node).setValue(i, random.nextInt(100) - 50);
			}
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		options = new int[count];
		states = new int[4];
		likelihoods = new float[4][];
		for (int i = 0; i < count; i++) {
			options[i] = random.nextInt(3) == 0 ? random.nextInt(2) : -1;
			if (options[i] >= 0) {
				decisions[i].addFinding(options[i]);
			}
		}
		for (int k = 0; k < 4; k++) {
			int kind = random.nextInt(k == 3 ? 3 : 6);
			states[k] = kind == 0 ? random.nextInt(2) : -1;
			likelihoods[k] = new float[] { 1, kind == 1 ? .25f : 1 };
			if (kind == 0) {
				chance[k].addFinding(states[k]);
			} else if (kind == 1) {
				chance[k].addLikeliHood(likelihoods[k]);
			}
		}
		return algorithm;
	}

	/** @return the probability, and the same times the utility, for each combination of options and of X and Y */
	private double[][][] sums() {
		double[][][] sums = new double[2][1 << decisions.length][4];
		for (int choice = 0; choice < sums[0].length; choice++) {
			for (int state = 0; state < 16; state++) {
				Map<Node, Integer> all = new IdentityHashMap<Node, Integer>();
				for (int i = 0; i < decisions.length; i++) {
					all.put(decisions[i], choice >> i & 1);
				}
				double probability = 1;
				for (int k = 0; k < 4; k++) {
					all.put(chance[k], state >> k & 1);
				}
				for (int k = 0; k < 4; k++) {
					int is = all.get(chance[k]);
					probability *= states[k] >= 0 && states[k] != is ? 0 : cell(chance[k], all) * likelihoods[k][is];
				}
				sums[0][choice][state >> 1 & 3] += probability;
				sums[1][choice][state >> 1 & 3] += probability * (cell(utilities[0], all) + cell(utilities[1], all) + cell(utilities[2], all));
			}
		}
		return sums;
	}

	/** @param rules the option of each decision before this one, for each combination of X and Y */
	private double best(int decision, int given, int option, int[][] rules, double[][][] sums) {
		if (decision == decisions.length) {
			double probability = 0;
			double utility = 0;
			for (int seen = 0; seen < 4; seen++) {
				int choice = 0;
				for (int i = 0; i < rules.length; i++) {
					choice |= rules[i][seen] << i;
				}
				probability += sums[0][choice][seen];
				utility += sums[1][choice][seen];
			}
			return probability > 0 ? utility / probability : Double.NEGATIVE_INFINITY;
		}
		if (decision == given || options[decision] >= 0) {
			rules[decision] = new int[4];
			Arrays.fill(rules[decision], decision == given ? option : options[decision]);
			return best(decision + 1, given, option, rules, sums);
		}
		double best = Double.NEGATIVE_INFINITY;
		for (int rule = 0; rule < 16; rule++) {
			rules[decision] = new int[4];
			for (int seen = 0; seen < 4; seen++) {
				int known = (seenBefore[0] <= decision ? 1 : 0) | (seenBefore[1] <= decision ? 2 : 0);
				rules[decision][seen] = rule >> (seen & known) & 1; // it can't depend on what isn't known
			}
			best = Math.max(best, best(decision + 1, given, option, rules, sums));
		}
		return best;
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
