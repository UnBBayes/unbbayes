package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.BestPlan;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** Which options of the open decisions the findings rule out: {@link OptionWeights#impossible} (#3490). */
public class ImpossibleOptionsTest {

	private ProbabilisticNetwork net;

	@Before
	public void setUp() {
		net = new ProbabilisticNetwork("impossible options");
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

	/** The ruled-out options by the name of their decision, which must be the same before and after the propagation. */
	private Map<String, Set<Integer>> impossible() {
		Map<String, Set<Integer>> result = byName();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		Map<ProbabilisticNode, Integer> findings = new LinkedHashMap<ProbabilisticNode, Integer>();
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).hasEvidence()) {
				findings.put((ProbabilisticNode) node, ((ProbabilisticNode) node).getEvidence());
			}
		}
		algorithm.run();
		algorithm.reset();
		findings.forEach((node, state) -> node.addFinding(state));
		algorithm.propagate();
		assertEquals(result, byName());
		return result;
	}

	private Map<String, Set<Integer>> byName() {
		Map<String, Set<Integer>> result = new TreeMap<String, Set<Integer>>();
		OptionWeights.impossible(net).forEach((decision, options) -> result.put(decision.getName(), options));
		return result;
	}

	private static Set<Integer> options(Integer... options) {
		return new TreeSet<Integer>(Arrays.asList(options));
	}

	/** The example of the issue: a reaction that is never seen without the drug. */
	@Test
	public void theDrug() throws Exception {
		DecisionNode drug = add(new DecisionNode(), "Drug", 2);
		ProbabilisticNode sick = add(new ProbabilisticNode(), "Sick", 2);
		ProbabilisticNode reaction = add(new ProbabilisticNode(), "Reaction", 2, drug);
		UtilityNode cost = add(new UtilityNode(), "Cost", 0, drug, sick);
		set(sick, .5, .5);
		set(reaction, .5, .5, 0, 1);
		set(cost, -50, -50, -10, -10);
		assertTrue(OptionWeights.impossible(net).isEmpty());
		reaction.addFinding(1);
		assertTrue(OptionWeights.impossible(net).isEmpty());
		reaction.addFinding(0);
		assertEquals(Collections.singletonMap("Drug", options(1)), impossible());
	}

	/** An expected utility of 0 is an ordinary number. */
	@Test
	public void aRealZero() throws Exception {
		DecisionNode act = add(new DecisionNode(), "Act", 2);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "Seen", 2, act);
		UtilityNode cost = add(new UtilityNode(), "Cost", 0, act);
		set(seen, .5, .5, .1, .9);
		set(cost, -10, 0);
		seen.addFinding(0);
		assertTrue(impossible().isEmpty());
	}

	/** A finding that is only very improbable under an option doesn't rule it out, even far below what a float can hold. */
	@Test
	public void improbableIsNotImpossible() throws Exception {
		DecisionNode act = add(new DecisionNode(), "Act", 2);
		ProbabilisticNode never = add(new ProbabilisticNode(), "Never", 2); // makes a row with an impossible finding
		set(never, 1, 0);
		for (int i = 0; i < 4; i++) {
			ProbabilisticNode seen = add(new ProbabilisticNode(), "Seen" + i, 2, act, never);
			set(seen, .5, .5, 1e-30, 1, 0, 1, 0, 1);
			seen.addFinding(0);
		}
		assertTrue(byName().isEmpty());
	}

	/** With exact logarithms, a cell that is 0 for a float only is not impossible; a real 0 is. */
	@Test
	public void aCellThatAFloatLost() throws Exception {
		DecisionNode act = add(new DecisionNode(), "Act", 3);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "Seen", 2, act);
		set(seen, .5, .5, 0, 1, 0, 1);
		seen.addFinding(0);
		double none = Double.NEGATIVE_INFINITY;
		Map<Node, double[]> logs = Collections.<Node, double[]>singletonMap(seen,
				new double[] { Math.log(.5), Math.log(.5), -2000, 0, none, 0 });
		assertEquals(Collections.singletonMap(act, options(2)), OptionWeights.impossible(net, logs));
		assertEquals(Collections.singletonMap(act, options(1, 2)), OptionWeights.impossible(net));
	}

	/** The finding is after a decision that is made, so the open one before it can't rule it out; and a made one has no such options. */
	@Test
	public void aDecisionThatIsMade() throws Exception {
		DecisionNode first = add(new DecisionNode(), "First", 2);
		DecisionNode second = add(new DecisionNode(), "Second", 2, first);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "Seen", 2, second);
		set(seen, 0, 1, .5, .5);
		seen.addFinding(0);
		assertEquals(Collections.singletonMap("Second", options(0)), byName());
		second.addFinding(1);
		assertTrue(byName().isEmpty());
	}

	/** Findings that can't all be true whatever is decided have a message of their own. */
	@Test
	public void everyOptionIsRuledOut() throws Exception {
		DecisionNode act = add(new DecisionNode(), "Act", 2);
		ProbabilisticNode one = add(new ProbabilisticNode(), "One", 2, act);
		ProbabilisticNode two = add(new ProbabilisticNode(), "Two", 2, act);
		set(one, 0, 1, .5, .5);
		set(two, .5, .5, 0, 1);
		one.addFinding(0);
		assertEquals(Collections.singletonMap("Act", options(0)), byName());
		two.addFinding(0);
		assertTrue(byName().isEmpty());
	}

	/** Likelihood evidence that gives a state 0; propagating it adds a virtual node to the network. */
	@Test
	public void likelihood() throws Exception {
		DecisionNode act = add(new DecisionNode(), "Act", 3);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "Seen", 3, act);
		set(seen, 1, 0, 0, .5, .5, 0, 0, .5, .5);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		seen.addLikeliHood(new float[] { 0, 0, .7f });
		assertEquals(Collections.singletonMap("Act", options(0, 1)), byName());
		algorithm.propagate();
		assertEquals(Collections.singletonMap("Act", options(0, 1)), byName());
	}

	/** Random diagrams with two decisions and many zeros, against adding up every combination of states. */
	@Test
	public void randomNetworks() throws Exception {
		Random random = new Random(3490);
		int found = 0;
		int onlyTogether = 0;
		for (int run = 0; run < 400; run++) {
			setUp();
			DecisionNode first = add(new DecisionNode(), "First", 3);
			ProbabilisticNode a = add(new ProbabilisticNode(), "A", 2, first);
			DecisionNode second = add(new DecisionNode(), "Second", 2, first, a);
			ProbabilisticNode b = add(new ProbabilisticNode(), "B", 3, a, second);
			ProbabilisticNode c = add(new ProbabilisticNode(), "C", 2, first, b);
			UtilityNode value = add(new UtilityNode(), "Value", 0, second, b);
			for (Node node : Arrays.asList(a, b, c)) {
				PotentialTable cells = table(node);
				int states = node.getStatesSize();
				for (int row = 0; row < cells.tableSize(); row += states) {
					int sure = random.nextInt(states);
					double total = 0;
					double[] weights = new double[states];
					for (int i = 0; i < states; i++) {
						total += weights[i] = i == sure ? 1 : random.nextInt(3) == 0 ? random.nextDouble() : 0;
					}
					for (int i = 0; i < states; i++) {
						cells.setValue(row + i, (float) (weights[i] / total));
					}
				}
			}
			for (int i = 0; i < table(value).tableSize(); i++) {
				table(value).setValue(i, random.nextInt(20) - 10);
			}
			int seenB = random.nextInt(4) - 1;
			int seenC = random.nextInt(2);
			Set<Integer> firstPossible = new TreeSet<Integer>();
			Set<Integer> secondPossible = new TreeSet<Integer>();
			boolean[][] together = new boolean[3][2];
			for (int f = 0; f < 3; f++) {
				for (int s = 0; s < 2; s++) {
					for (int i = 0; i < 2; i++) {
						for (int j = 0; j < 3; j++) {
							if ((seenB < 0 || seenB == j) && cell(a, i, f) * cell(b, j, i, s) * cell(c, seenC, f, j) > 0) {
								firstPossible.add(f);
								secondPossible.add(s);
								together[f][s] = true;
							}
						}
					}
				}
			}
			if (seenB >= 0) {
				b.addFinding(seenB);
			}
			c.addFinding(seenC);
			Map<String, Set<Integer>> expected = new TreeMap<String, Set<Integer>>();
			if (!firstPossible.isEmpty()) {
				Set<Integer> no = options(0, 1, 2);
				no.removeAll(firstPossible);
				if (!no.isEmpty()) {
					expected.put("First", no);
				}
				no = options(0, 1);
				no.removeAll(secondPossible);
				if (!no.isEmpty()) {
					expected.put("Second", no);
				}
			}
			assertEquals("run " + run, expected, byName());
			found += expected.size();
			// the same rule for both decisions together: the combination can be impossible though each option is possible
			OptionWeights weights = OptionWeights.of(net);
			for (int f = 0; f < 3; f++) {
				for (int s = 0; s < 2; s++) {
					Map<DecisionNode, Integer> choices = new LinkedHashMap<DecisionNode, Integer>();
					choices.put(second, s);
					choices.put(first, f);
					assertEquals("run " + run + ", " + f + " and " + s, !together[f][s], weights.isImpossible(choices));
					onlyTogether += !together[f][s] && firstPossible.contains(f) && secondPossible.contains(s) ? 1 : 0;
				}
			}
		}
		assertTrue("only " + onlyTogether, onlyTogether > 50);
		assertTrue("only " + found, found > 100);
	}

	private static float cell(Node node, int state, int... parents) {
		int[] coordinates = new int[parents.length + 1];
		coordinates[0] = state;
		System.arraycopy(parents, 0, coordinates, 1, parents.length);
		return table(node).getValue(coordinates);
	}

	/** The best plan has no numbers either if the finding is after a later decision that a made one separates from the first. */
	@Test
	public void theBestPlanBehindAMadeDecision() throws Exception {
		DecisionNode first = add(new DecisionNode(), "First", 2);
		DecisionNode second = add(new DecisionNode(), "Second", 2, first);
		DecisionNode third = add(new DecisionNode(), "Third", 2, second);
		ProbabilisticNode seen = add(new ProbabilisticNode(), "Seen", 2, third);
		UtilityNode cost = add(new UtilityNode(), "Cost", 0, first, third);
		set(seen, .5, .5, 0, 1);
		set(cost, -30, -40, -10, -20);
		second.addFinding(0);
		seen.addFinding(0);
		BestPlan plan = BestPlan.of(net);
		for (BestPlan.Entry entry : plan.getEntries()) {
			assertEquals(entry.getNode().getName(), BestPlan.Status.DECIDE_FIRST, entry.getStatus());
		}
	}
}
