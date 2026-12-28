package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.OptionWeights;

/**
 * Evidence that rules out one option of a decision, "D is not a" (#3675). The other options stay open, so every number is the one of a
 * network where the decision never had that option. If only one option is left, it is the one that was chosen.
 */
public class RuledOutOptionTest {

	/** A network with its junction tree, whose decisions can lack an option. */
	private static final class Diagram {
		private final ProbabilisticNetwork net = new ProbabilisticNetwork("diagram");
		private final JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);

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

		private TreeVariable get(int i) {
			return (TreeVariable) net.getNode("N" + i);
		}
	}

	private final Diagram d = new Diagram();

	private static PotentialTable table(Node node) {
		return (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
	}

	private static void set(Node node, double... cells) {
		assertEquals(table(node).tableSize(), cells.length);
		for (int i = 0; i < cells.length; i++) {
			table(node).setValue(i, (float) cells[i]);
		}
	}

	private static double[] numbers(TreeVariable node) {
		double[] numbers = new double[node.getStatesSize()];
		for (int i = 0; i < numbers.length; i++) {
			numbers[i] = node.getMarginalAt(i);
		}
		return numbers;
	}

	/** The issue's example, with two options and with three. */
	@Test
	public void theOtherOptionsStayOpen() throws Exception {
		DecisionNode two = d.add(new DecisionNode(), "D", 2);
		ProbabilisticNode x = d.add(new ProbabilisticNode(), "X", 2, two);
		set(x, .9, .1, .5, .5);
		d.algorithm.run();
		two.addFinding(0, true);
		d.algorithm.propagate();
		assertEquals(1, d.net.PET(), 1e-6);
		assertArrayEquals(new double[] { .5, .5 }, numbers(x), 1e-6);

		Diagram other = new Diagram();
		DecisionNode three = other.add(new DecisionNode(), "D", 3);
		ProbabilisticNode y = other.add(new ProbabilisticNode(), "X", 2, three);
		set(y, .9, .1, .5, .5, .2, .8);
		other.algorithm.run();
		three.addFinding(0, true);
		other.algorithm.propagate();
		assertEquals(1, other.net.PET(), 1e-6);
		assertArrayEquals(new double[] { .35, .65 }, numbers(y), 1e-6);
		y.addFinding(0);
		other.algorithm.propagate();
		assertEquals(.35, other.net.PET(), 1e-6);
	}

	/** The reviewer's example, whose right numbers come from a program that goes through every rule for D1 and D2. */
	@Test
	public void expectedUtilitiesOfTwoDecisions() throws Exception {
		ProbabilisticNode order = d.add(new ProbabilisticNode(), "Order", 2);
		set(order, .5, .5);
		DecisionNode first = d.add(new DecisionNode(), "D1", 3);
		DecisionNode second = d.add(new DecisionNode(), "D2", 2, first, order);
		set(d.add(new UtilityNode(), "U", 0, order, first), 60, 0, 50, 40, 20, 30);
		set(d.add(new UtilityNode(), "V", 0, order, second), 10, 0, 0, 20);
		d.algorithm.run();

		first.addFinding(0, true);
		d.algorithm.propagate();
		assertArrayEquals(new double[] { 0, 60, 40 }, numbers(first), 1e-4);
		assertArrayEquals(new double[] { 50, 55 }, numbers(second), 1e-4);
		assertArrayEquals(new double[] { .5, .5 }, numbers(order), 1e-6);
		assertEquals(Collections.singletonMap(first, Collections.singleton(0)), OptionWeights.impossible(d.net));

		d.algorithm.reset();
		second.addFinding(0, true);
		d.algorithm.propagate();
		assertArrayEquals(new double[] { 40, 55, 35 }, numbers(first), 1e-4);
		assertEquals(55, second.getMarginalAt(1), 1e-4);
		assertArrayEquals(new double[] { .5, .5 }, numbers(order), 1e-6);
	}

	/** Findings that can't be true under any option that is left are still refused. */
	@Test
	public void impossibleFindingsAreStillRefused() throws Exception {
		DecisionNode drug = d.add(new DecisionNode(), "Drug", 3);
		ProbabilisticNode reaction = d.add(new ProbabilisticNode(), "Reaction", 2, drug);
		set(reaction, .1, .9, 0, 1, 0, 1);
		d.algorithm.run();
		drug.addFinding(0, true);
		reaction.addFinding(0);
		try {
			d.algorithm.propagate();
		} catch (RuntimeException e) {
			return; // as with any other impossible finding, it may only say so with the 0
		}
		assertEquals("only the first option can cause it", 0, d.net.PET(), 0);
	}

	/** An option is chosen or ruled out, but isn't more or less probable. */
	@Test
	public void aLikelihoodOnADecisionIsRefused() throws Exception {
		DecisionNode decision = d.add(new DecisionNode(), "D", 2);
		ProbabilisticNode x = d.add(new ProbabilisticNode(), "X", 2, decision);
		set(x, .9, .1, .5, .5);
		d.algorithm.run();
		decision.addLikeliHood(new float[] { .2f, .8f });
		try {
			d.algorithm.propagate();
			fail("a likelihood on a decision");
		} catch (RuntimeException e) {
			assertTrue(e.toString(), e.getMessage().contains("D"));
		}
		decision.resetEvidence();
		d.algorithm.reset();
		d.algorithm.propagate();
		assertArrayEquals(new double[] { .7, .3 }, numbers(x), 1e-6);
	}

	/** With two findings, an option counts as much as it makes both of them probable: (.5 * .4 + .2 * .1) / 2. */
	@Test
	public void twoFindings() throws Exception {
		DecisionNode decision = d.add(new DecisionNode(), "D", 3);
		ProbabilisticNode x = d.add(new ProbabilisticNode(), "X", 2, decision);
		ProbabilisticNode y = d.add(new ProbabilisticNode(), "Y", 2, decision);
		set(x, .9, .1, .5, .5, .2, .8);
		set(y, .7, .3, .4, .6, .1, .9);
		d.algorithm.run();
		decision.addFinding(0, true);
		x.addFinding(0);
		y.addFinding(0);
		d.algorithm.propagate();
		assertEquals(.11, d.net.PET(), 1e-6);
	}

	/** The second option is possible, but a float loses its findings: no answer then, as without the ruled-out option (#3520). */
	@Test
	public void anOptionThatAFloatLost() throws Exception {
		DecisionNode decision = d.add(new DecisionNode(), "D", 3);
		ProbabilisticNode a = d.add(new ProbabilisticNode(), "A", 2);
		set(a, .5, .5);
		set(d.add(new UtilityNode(), "U", 0, decision, a), 1, 2, 3, 4, 5, 6);
		List<ProbabilisticNode> findings = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < 4; i++) {
			ProbabilisticNode finding = d.add(new ProbabilisticNode(), "F" + i, 2, a, decision);
			double first = i < 2 ? 1 : 1e-30; // under s1, two findings say that A is s0 and two that it is s1
			set(finding, .5, .5, .5, .5, first, 1 - first, 1e-30 / first, 1 - 1e-30 / first, .5, .5, .5, .5);
			findings.add(finding);
		}
		d.algorithm.run();
		decision.addFinding(0, true);
		findings.forEach(finding -> finding.addFinding(0));
		try {
			d.algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(d.algorithm);
			fail("no message");
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		}
	}

	/** A table of probabilities without the decision is the mean over the options that are left. */
	@Test
	public void aTableWithoutTheDecision() throws Exception {
		DecisionNode decision = d.add(new DecisionNode(), "D", 3);
		ProbabilisticNode x = d.add(new ProbabilisticNode(), "X", 2, decision);
		set(x, .9, .1, .5, .5, .2, .8);
		decision.addFinding(0, true);
		for (boolean normalize : new boolean[] { false, true }) {
			PotentialTable left = (PotentialTable) table(x).clone();
			if (normalize) {
				left.removeVariable(decision, true);
			} else {
				left.removeVariable(decision);
			}
			assertEquals(.35, left.getValue(0), 1e-6);
			assertEquals(.65, left.getValue(1), 1e-6);
		}
	}

	/** The number that a clique is divided by is the mean over the options that are left, also if the decision is its first node. */
	@Test
	public void aCliqueThatStartsWithTheDecision() throws Exception {
		DecisionNode decision = d.add(new DecisionNode(), "D", 3);
		ProbabilisticTable table = new ProbabilisticTable();
		table.addVariable(decision);
		table.setValue(0, 0);
		table.setValue(1, .5f);
		table.setValue(2, .2f);
		Clique clique = new Clique(table);
		clique.getNodesList().add(decision);
		decision.addFinding(0, true);
		assertEquals(.35, clique.normalizeTogether(), 1e-6);
		assertEquals(.5 / .35, table.getValue(1), 1e-6);
	}

	/** D1, D2 and D3 are made in this order. While D2 and D3 have two options left each, they aren't made. */
	@Test
	public void laterDecisionsAreStillOpen() throws Exception {
		DecisionNode d1 = d.add(new DecisionNode(), "D1", 2);
		ProbabilisticNode x = d.add(new ProbabilisticNode(), "X", 2, d1);
		set(x, .9, .1, .5, .5);
		DecisionNode d2 = d.add(new DecisionNode(), "D2", 3, d1, x);
		ProbabilisticNode y = d.add(new ProbabilisticNode(), "Y", 2, d2);
		set(y, .8, .2, .5, .5, .3, .7);
		DecisionNode d3 = d.add(new DecisionNode(), "D3", 3, d2, y);
		ProbabilisticNode z = d.add(new ProbabilisticNode(), "Z", 2, d3);
		set(z, .8, .2, .6, .4, .3, .7);
		set(d.add(new UtilityNode(), "U", 0, x, d2, y, d3), new double[36]);
		set(d.add(new UtilityNode(), "V", 0, d1), 1, 2);
		d2.addFinding(0, true);
		d3.addFinding(0, true);
		BestPlan plan = BestPlan.of(d.net);
		assertEquals("D1", plan.getFirstOpenDecision());
		assertEquals(BestPlan.Status.DECIDE_FIRST, plan.getEntry(d3).getStatus());
		assertEquals(BestPlan.Status.DECIDE_FIRST, plan.getEntry(z).getStatus());

		z.addFinding(0);
		assertEquals(Collections.singletonList(z), MissingUtilities.findingsBelow(d1));
		d3.addFinding(1);
		assertEquals("behind a decision that is made", Collections.emptyList(), MissingUtilities.findingsBelow(d1));
	}

	/** Every number, the best plan included, is the same as without the option. */
	@Test
	public void asIfTheOptionHadNeverBeenThere() throws Exception {
		int compared = 0;
		int refused = 0;
		int plans = 0;
		int[] openAfter = new int[3];
		for (int run = 0; run < 1500; run++) {
			Diagram whole = random(run, -1, -1);
			Random random = new Random(~run);
			int decision = run % 3 > 0 && random.nextBoolean() ? 3 : 1;
			int option = random.nextInt(whole.get(decision).getStatesSize());
			Diagram less = random(run, decision, option);
			boolean isMade = less.get(decision).getStatesSize() == 1;
			openAfter[less.get(decision).getStatesSize() - 1]++;
			for (int i = 0; i < 6; i++) {
				int kind = random.nextInt(4);
				int state = random.nextInt(whole.get(i).getStatesSize());
				if (i == decision) {
					whole.get(i).addFinding(option, true);
					if (isMade) {
						less.get(i).addFinding(0);
					}
				} else if (kind == 0) {
					whole.get(i).addFinding(state);
					less.get(i).addFinding(state);
				} else if (kind == 1 && whole.get(i) instanceof ProbabilisticNode) {
					whole.get(i).addLikeliHood(new float[] { .3f, .8f, .5f });
					less.get(i).addLikeliHood(new float[] { .3f, .8f, .5f });
				}
			}
			String text = "run " + run + ", N" + decision + " is not s" + option;
			boolean isPossible = propagate(less);
			assertEquals(text, isPossible, propagate(whole));
			if (!isPossible) {
				refused++;
				continue;
			}
			assertEquals(text, 1, whole.net.PET() / less.net.PET(), 1e-4);
			assertEquals(text, names(MissingUtilities.of(less.net).keySet()), names(MissingUtilities.of(whole.net).keySet()));
			assertEquals(text, impossible(less, decision, isMade ? -1 : option), impossible(whole, decision, -1));
			assertEquals(text, less.get(decision).getStatesSize() == 1, ((DecisionNode) whole.get(decision)).isMade());
			for (int i = 0; i < 6; i++) {
				if (MissingUtilities.of(whole.net).containsKey(whole.get(i))) {
					continue; // nobody shows these numbers, because they can be wrong (#3528)
				}
				double[] expected = with(numbers(less.get(i)), i == decision ? option : -1);
				assertArrayEquals(text + ": N" + i, expected, numbers(whole.get(i)), whole.get(i) instanceof DecisionNode ? 1e-2 : 1e-5);
				compared += expected.length;
			}
			plans += comparePlans(text, less, whole, decision, option);
		}
		assertTrue(compared + " numbers, " + refused + " refused, " + plans + " entries of plans",
				compared > 15000 && refused > 50 && plans > 1000 && openAfter[0] > 300 && openAfter[1] > 300);
	}

	/** @param without the option that this diagram lacks, which the whole one names; -1 for none */
	private static Set<String> impossible(Diagram diagram, int decision, int without) {
		Set<String> names = new TreeSet<String>();
		OptionWeights.impossible(diagram.net).forEach((node, options) -> options.forEach(i -> names.add(node.getName() + " " + node.getStateAt(i))));
		if (without >= 0) {
			names.add("N" + decision + " s" + without);
		}
		return names;
	}

	private static List<String> names(Iterable<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		nodes.forEach(node -> names.add(node.getName()));
		return names;
	}

	/** Puts a 0 in the place of the option that isn't there. */
	private static double[] with(double[] numbers, int option) {
		if (option < 0) {
			return numbers;
		}
		double[] result = new double[numbers.length + 1];
		for (int i = 0; i < numbers.length; i++) {
			result[i < option ? i : i + 1] = numbers[i];
		}
		return result;
	}

	private static int comparePlans(String text, Diagram less, Diagram whole, int decision, int option) {
		List<BestPlan.Entry> expected = BestPlan.of(less.net).getEntries();
		List<BestPlan.Entry> actual = BestPlan.of(whole.net).getEntries();
		assertEquals(text, expected.size(), actual.size());
		for (int i = 0; i < expected.size(); i++) {
			BestPlan.Entry entry = actual.get(i);
			String name = text + ", plan for " + entry.getNode();
			boolean isIt = entry.getNode() == whole.get(decision);
			assertEquals(name, expected.get(i).getNode().getName(), entry.getNode().getName());
			assertEquals(name, expected.get(i).getStatus(), entry.getStatus());
			assertEquals(name, expected.get(i).getBest(), entry.getBest());
			compareWithoutOption(name, expected.get(i).getValues(), entry.getValues(), isIt ? option : -1);
			assertEquals(name, expected.get(i).getResults().size(), entry.getResults().size());
			for (int k = 0; k < entry.getResults().size(); k++) {
				BestPlan.Result result = entry.getResults().get(k);
				assertEquals(name, expected.get(i).getResults().get(k).getBest(), result.getBest());
				compareWithoutOption(name, expected.get(i).getResults().get(k).getExpectedUtilities(), result.getExpectedUtilities(),
						isIt ? option : -1);
			}
		}
		return expected.size();
	}

	/** In a plan, an option that is ruled out has no number. */
	private static void compareWithoutOption(String text, double[] expected, double[] actual, int option) {
		double[] numbers = expected.length == 0 ? expected : with(expected, option);
		if (option >= 0 && numbers.length > 0) {
			numbers[option] = Double.NaN;
		}
		assertArrayEquals(text, numbers, actual, 1e-2);
	}

	private static boolean propagate(Diagram diagram) {
		try {
			diagram.algorithm.propagate();
		} catch (RuntimeException e) {
			return false;
		}
		return diagram.net.PET() > 0;
	}

	/**
	 * Six nodes with one or two decisions, N1 and N3, and zeros in the tables; compiled.
	 * @param without a decision that lacks an option; negative for none. Its other options have the same names and numbers
	 */
	private static Diagram random(int run, int without, int option) throws Exception {
		Random random = new Random(run);
		Diagram diagram = new Diagram();
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < 6; i++) {
			List<Node> parents = new ArrayList<Node>();
			for (Node node : nodes) {
				if (random.nextInt(5) < 2) {
					parents.add(node);
				}
			}
			boolean isDecision = i == 1 || i == 3 && run % 3 > 0;
			if (isDecision && i == 3) {
				parents.remove(nodes.get(1)); // the order of the decisions needs an arc
				parents.add(nodes.get(1));
			}
			int states = isDecision ? 2 + random.nextInt(2) : 3;
			Node node = isDecision ? new DecisionNode() : new ProbabilisticNode();
			diagram.add(node, "N" + i, i == without ? states - 1 : states, parents.toArray(new Node[0]));
			for (int s = 0; i == without && s < states - 1; s++) {
				node.setStateAt("s" + (s < option ? s : s + 1), s);
			}
			nodes.add(node);
			if (!isDecision) {
				fill(node, random, without < 0 ? null : diagram.get(without), option, false);
			}
		}
		for (int i = 0; i < 2; i++) {
			UtilityNode utility = diagram.add(new UtilityNode(), "U" + i, 0, nodes.get(i == 0 ? 1 : random.nextInt(2) + 2), nodes.get(4 + i));
			fill(utility, random, without < 0 ? null : diagram.get(without), option, true);
		}
		diagram.algorithm.run();
		return diagram;
	}

	/** Draws the cells also for the option that isn't there, so that the others are the same as in the whole diagram. */
	private static void fill(Node node, Random random, Node without, int option, boolean isUtility) {
		PotentialTable table = table(node);
		int states = isUtility ? 1 : node.getStatesSize();
		int index = without == null ? -1 : table.indexOfVariable(without);
		int block = 1; // cells before the state of that decision changes
		for (int i = 0; i < index; i++) {
			block *= i == 0 && isUtility ? 1 : table.getVariableAt(i).getStatesSize();
		}
		int options = without == null ? 0 : without.getStatesSize() + 1;
		for (int cell = 0, drawn = 0; cell < table.tableSize(); drawn += states) {
			double[] row = new double[states];
			double sum = 0;
			for (int s = 0; s < states; s++) {
				row[s] = isUtility ? random.nextInt(200) - 100 : random.nextInt(4) == 0 ? 0 : random.nextDouble();
				sum += row[s];
			}
			if (index >= 0 && drawn / block % options == option) {
				continue;
			}
			for (int s = 0; s < states; s++) {
				table.setValue(cell++, (float) (isUtility ? row[s] : sum == 0 ? 1. / states : row[s] / sum));
			}
		}
		// the rest of the numbers after the last option, so that the next node draws the same
		if (index >= 0 && option == options - 1) {
			int rest = block / states;
			for (int i = 0; i < rest * states; i++) {
				if (isUtility) {
					random.nextInt(200);
				} else if (random.nextInt(4) != 0) {
					random.nextDouble();
				}
			}
		}
	}

	/** What the decision itself says about its options. */
	@Test
	public void theOptionsThatAreLeft() throws Exception {
		DecisionNode decision = d.add(new DecisionNode(), "D", 3);
		assertEquals(3, decision.countOpenOptions());
		assertFalse(decision.isMade());
		assertEquals(-1, decision.getChoice());
		decision.addFinding(1, true);
		assertEquals(2, decision.countOpenOptions());
		assertTrue(decision.isOpen(0) && !decision.isOpen(1) && decision.isOpen(2));
		assertFalse(decision.isMade());
		decision.addFinding(1);
		assertEquals(1, decision.countOpenOptions());
		assertTrue(decision.isMade());
		assertEquals(1, decision.getChoice());
		DecisionNode two = d.add(new DecisionNode(), "E", 2);
		two.addFinding(0, true);
		assertTrue(two.isMade());
		assertEquals(1, two.getChoice());
		assertEquals("only D has an open option less", Collections.emptyMap(), OptionWeights.impossible(d.net));
		decision.addFinding(1, true);
		assertTrue(OptionWeights.of(d.net).isImpossible(Collections.singletonMap(decision, 1)));
		assertFalse(OptionWeights.of(d.net).isImpossible(Collections.singletonMap(decision, 0)));
	}
}
