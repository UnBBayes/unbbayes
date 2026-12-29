package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.BestPlan.Entry;
import unbbayes.prs.id.BestPlan.Result;
import unbbayes.prs.id.BestPlan.Status;

/**
 * Tests of {@link BestPlan} (#627). The numbers are compared with a direct sum over every combination of states
 * ({@link #value} and {@link #probability}), which uses only the tables of the network and no junction tree.
 */
public class BestPlanTest {

	/** The junction tree has float numbers, and utilities here go up to 100. */
	private static final double UTILITY_DELTA = 2e-3;
	private static final double PROBABILITY_DELTA = 1e-5;

	// ---- oil-wildcatter: the numbers of the design page ----

	@Test
	public void oilWildcatterBeforeAnyDecision() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		BestPlan plan = BestPlan.of(net);
		assertEquals("Test", plan.getFirstOpenDecision());

		Entry test = plan.getEntry(net.getNode("Test"));
		assertEquals(Status.EXPECTED_UTILITIES, test.getStatus());
		assertArrayEquals(new double[] { 22.5, 20 }, test.getValues(), 1e-4);
		assertEquals(Arrays.asList("yes"), test.getBest());

		Entry seismic = plan.getEntry(net.getNode("Seismic"));
		assertEquals(Status.PROBABILITIES, seismic.getStatus());
		assertArrayEquals(new double[] { 0.24, 0.35, 0.41 }, seismic.getValues(), 1e-5);
		assertEquals(Collections.singletonMap("Test", "yes"), seismic.getAssumedChoices());

		Entry drill = plan.getEntry(net.getNode("Drill"));
		assertEquals(Status.BEST_FOR_EACH_RESULT, drill.getStatus());
		assertEquals(Collections.singletonMap("Test", "yes"), drill.getAssumedChoices());
		assertEquals(3, drill.getResults().size());
		String[] results = { "closed", "open", "diffuse" };
		String[] best = { "yes", "yes", "no" };
		double[] values = { 77.5, 22.857143, -10 };
		for (int i = 0; i < results.length; i++) {
			Result result = drill.getResults().get(i);
			assertEquals(Collections.singletonMap("Seismic", results[i]), result.getGiven());
			assertEquals(Collections.singletonList(best[i]), result.getBest());
			double[] utilities = result.getExpectedUtilities();
			assertEquals(values[i], Math.max(utilities[0], utilities[1]), 1e-3);
		}
		assertNull("Oil comes before every decision", plan.getEntry(net.getNode("Oil")));
	}

	@Test
	public void oilWildcatterWithoutTheTest() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		((TreeVariable) net.getNode("Test")).addFinding(1);
		BestPlan plan = BestPlan.of(net);
		assertEquals("Drill", plan.getFirstOpenDecision());
		assertNull(plan.getEntry(net.getNode("Test")));
		// without a test every result of Seismic says nothing, so there is one answer
		Entry drill = plan.getEntry(net.getNode("Drill"));
		assertEquals(Status.EXPECTED_UTILITIES, drill.getStatus());
		assertArrayEquals(new double[] { 20, 0 }, drill.getValues(), 1e-3);
		assertEquals(Arrays.asList("yes"), drill.getBest());
		assertTrue(drill.getAssumedChoices().isEmpty());
	}

	// ---- compared with the direct sum ----

	/** One to three decisions, with and without findings, and some impossible results. */
	@Test
	public void randomNetworksGiveTheDirectSum() throws Exception {
		int[] statuses = new int[Status.values().length];
		for (int seed = 0; seed < 300; seed++) {
			Random random = new Random(seed);
			ProbabilisticNetwork net = randomNetwork(random, 1 + seed % 3);
			// findings follow the order of the decisions: a choice, and sometimes what is seen after it
			if (seed % 4 == 1) {
				((TreeVariable) net.getNode("D0")).addFinding(0);
				if (net.getNode("O1") != null && random.nextBoolean()) {
					((TreeVariable) net.getNode("O1")).addFinding(1); // state 0 can be impossible
				}
			} else if (seed % 4 == 2) {
				((TreeVariable) net.getNode("H")).addFinding(0);
			} else if (seed % 4 == 3) {
				((TreeVariable) net.getNode("H")).addFinding(0, true);
			}
			for (Entry entry : checkAgainstDirectSum("seed " + seed, net).getEntries()) {
				statuses[entry.getStatus().ordinal()]++;
			}
		}
		for (Status status : new Status[] { Status.EXPECTED_UTILITIES, Status.BEST_FOR_EACH_RESULT,
				Status.PROBABILITIES, Status.DECIDE_FIRST }) {
			assertTrue(status + " was never checked", statuses[status.ordinal()] > 20);
		}
	}

	@Test
	public void threeDecisionsFillInOnlyTheNextOne() throws Exception {
		ProbabilisticNetwork net = randomNetwork(new Random(5), 3);
		BestPlan plan = checkAgainstDirectSum("three decisions", net);
		assertEquals(Status.EXPECTED_UTILITIES, plan.getEntry(net.getNode("D0")).getStatus());
		assertEquals(Status.PROBABILITIES, plan.getEntry(net.getNode("O1")).getStatus());
		assertEquals(Status.BEST_FOR_EACH_RESULT, plan.getEntry(net.getNode("D1")).getStatus());
		// O2 follows D1, so its numbers assume the best D1 for each result
		Entry o2 = plan.getEntry(net.getNode("O2"));
		assertEquals(Status.PROBABILITIES, o2.getStatus());
		assertEquals("D1", o2.getDecision());
		Entry last = plan.getEntry(net.getNode("D2"));
		assertEquals(Status.DECIDE_FIRST, last.getStatus());
		assertEquals("D0", last.getDecision());
		assertEquals(0, last.getValues().length);
	}

	/** A likelihood on the hidden node, or on what is seen after a decision that was made, is not a certain finding. */
	@Test
	public void likelihoodEvidenceGivesTheDirectSum() throws Exception {
		for (int seed = 0; seed < 100; seed++) {
			Random random = new Random(seed);
			ProbabilisticNetwork net = randomNetwork(random, 1 + seed % 3);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			addLikelihood(net.getNode("H"), random);
			boolean seen = net.getNode("O1") != null && seed % 2 == 0;
			if (seen) {
				((TreeVariable) net.getNode("D0")).addFinding(0);
				addLikelihood(net.getNode("O1"), random);
			}
			algorithm.propagate();
			BestPlan plan = checkAgainstDirectSum("seed " + seed, net);
			assertTrue("seed " + seed, plan.getEntry(net.getNode(seen ? "D1" : "D0")).getStatus() != Status.DECIDE_FIRST);
		}
	}

	/** The first state can have likelihood 0: this is not a finding "not this state". */
	private static void addLikelihood(Node node, Random random) {
		float[] likelihood = new float[node.getStatesSize()];
		for (int i = 0; i < likelihood.length; i++) {
			likelihood[i] = i == 0 && random.nextInt(3) == 0 ? 0 : 0.05f + 0.9f * random.nextFloat();
		}
		((TreeVariable) node).addLikeliHood(likelihood);
	}

	/** The numbers of the review of #3044: 77.5, as if Seismic were closed for certain, was wrong. */
	@Test
	public void anUncertainResultIsNotObserved() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((TreeVariable) net.getNode("Test")).addFinding(0);
		((TreeVariable) net.getNode("Seismic")).addLikeliHood(new float[] { 0.8f, 0.5f, 0.2f });
		algorithm.propagate();
		Entry drill = BestPlan.of(net).getEntry(net.getNode("Drill"));
		assertEquals(Status.BEST_FOR_EACH_RESULT, drill.getStatus());
		assertEquals(3, drill.getResults().size());
		assertEquals(0.192 / 0.449, drill.getResults().get(0).getProbability(), 1e-5);
		assertEquals(77.5, drill.getResults().get(0).getExpectedUtilities()[0], 1e-3);
		assertEquals(Arrays.asList("no"), drill.getResults().get(2).getBest());
	}

	@Test
	public void likelihoodThatWasNotPropagatedIsRefused() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		((TreeVariable) net.getNode("Oil")).addLikeliHood(new float[] { 0.8f, 0.5f, 0.2f });
		try {
			BestPlan.of(net);
			fail("likelihood evidence that was not propagated");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("Propagate"));
		}
	}

	// ---- ties, limits and what is not supported ----

	@Test
	public void aTieGivesNoNumbersForWhatFollows() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		PotentialTable cost = ((UtilityNode) net.getNode("Cost")).getProbabilityFunction();
		for (int i = 0; i < cost.tableSize(); i++) {
			if (cost.getValue(i) != 0) {
				cost.setValue(i, -12.5f); // the test is worth 32.5 - 20 = 12.5
			}
		}
		BestPlan plan = BestPlan.of(net);
		Entry test = plan.getEntry(net.getNode("Test"));
		assertArrayEquals(new double[] { 20, 20 }, test.getValues(), 1e-4);
		assertEquals(Arrays.asList("yes", "no"), test.getBest());
		for (String name : new String[] { "Seismic", "Drill" }) {
			Entry entry = plan.getEntry(net.getNode(name));
			assertEquals(name, Status.TIE, entry.getStatus());
			assertEquals("Test", entry.getDecision());
			assertEquals(0, entry.getValues().length);
			assertTrue(entry.getResults().isEmpty());
		}
	}

	/** With nothing to gain after D0, D1 has equally good options: O2, which follows D1, gets no numbers. */
	@Test
	public void aTieInTheNextDecisionStopsThere() throws Exception {
		ProbabilisticNetwork net = randomNetwork(new Random(5), 3);
		for (String name : new String[] { "U1", "U2" }) {
			PotentialTable table = ((UtilityNode) net.getNode(name)).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, 0);
			}
		}
		BestPlan plan = BestPlan.of(net);
		assertEquals(1, plan.getEntry(net.getNode("D0")).getBest().size());
		assertEquals(Status.PROBABILITIES, plan.getEntry(net.getNode("O1")).getStatus());
		for (Result result : plan.getEntry(net.getNode("D1")).getResults()) {
			assertEquals(net.getNode("D1").getStatesSize(), result.getBest().size());
		}
		assertEquals(Status.BEST_FOR_EACH_RESULT, plan.getEntry(net.getNode("D1")).getStatus());
		assertEquals(Status.TIE, plan.getEntry(net.getNode("O2")).getStatus());
		assertEquals("D1", plan.getEntry(net.getNode("O2")).getDecision());
	}

	@Test
	public void tooManyResultsAreNotListed() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		Entry drill = BestPlan.of(net, 2).getEntry(net.getNode("Drill"));
		assertEquals(Status.TOO_MANY_RESULTS, drill.getStatus());
		assertTrue(drill.getResults().isEmpty());
		assertEquals(Status.BEST_FOR_EACH_RESULT, BestPlan.of(net, 3).getEntry(net.getNode("Drill")).getStatus());
	}

	/**
	 * The 2,000 results aren't listed, so the junction tree isn't calculated for each of them. They don't count for the limit of cells
	 * times results, and the first decision keeps its numbers.
	 */
	@Test
	public void resultsThatAreNotListedDoNotMakeTheDiagramTooLarge() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("many results");
		int results = 2000;
		Node first = add(net, new DecisionNode(), "First", 2);
		Node seen = add(net, new ProbabilisticNode(), "Seen", results);
		Node second = add(net, new DecisionNode(), "Second", 2);
		Node utility = add(net, new UtilityNode(), "U", 0);
		net.addEdge(new Edge(first, seen));
		net.addEdge(new Edge(first, second));
		net.addEdge(new Edge(seen, second));
		net.addEdge(new Edge(first, utility));
		net.addEdge(new Edge(second, utility));
		PotentialTable chances = ((ProbabilisticNode) seen).getProbabilityFunction();
		for (int i = 0; i < chances.tableSize(); i++) {
			chances.setValue(i, 1f / results);
		}
		PotentialTable utilities = ((UtilityNode) utility).getProbabilityFunction();
		for (int i = 0; i < 4; i++) {
			utilities.setValue(i, 10 * (i + 1));
		}
		BestPlan plan = BestPlan.of(net);
		assertEquals(Status.EXPECTED_UTILITIES, plan.getEntry(first).getStatus());
		assertArrayEquals(new double[] { 30, 40 }, plan.getEntry(first).getValues(), UTILITY_DELTA);
		assertEquals(Status.TOO_MANY_RESULTS, plan.getEntry(second).getStatus());
	}

	@Test
	public void aFindingAfterAnOpenDecisionAsksForTheDecision() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		((TreeVariable) net.getNode("Seismic")).addFinding(0);
		BestPlan plan = BestPlan.of(net);
		for (String name : new String[] { "Test", "Drill", "Oil" }) {
			assertEquals(name, Status.DECIDE_FIRST, plan.getEntry(net.getNode(name)).getStatus());
			assertEquals("Test", plan.getEntry(net.getNode(name)).getDecision());
		}
	}

	@Test
	public void withoutAnOpenDecisionThereIsNothingToSay() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		((TreeVariable) net.getNode("Test")).addFinding(0);
		((TreeVariable) net.getNode("Drill")).addFinding(0);
		assertTrue(BestPlan.of(net).getEntries().isEmpty());
		assertNull(BestPlan.of(net).getFirstOpenDecision());
	}

	// ---- a decision in the middle is made already (#3806) ----

	/** D0, D1, D2, D3 in this order, and D2 is made. D3 is reached only through D2, but it is still open. */
	@Test
	public void anOpenDecisionAfterOneThatIsMadeIsInThePlan() throws Exception {
		for (boolean below : new boolean[] { false, true }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("D2 is made");
			Node[] decisions = new Node[4];
			for (int i = 0; i < decisions.length; i++) {
				decisions[i] = add(net, new DecisionNode(), "D" + i, 2);
				if (i > 0) {
					net.addEdge(new Edge(decisions[i - 1], decisions[i]));
				}
			}
			Node both = add(net, new UtilityNode(), "U", 0);
			net.addEdge(new Edge(decisions[0], both));
			net.addEdge(new Edge(decisions[3], both));
			((UtilityNode) both).getProbabilityFunction().setValues(new float[] { 10, 40, 30, 20 }); // D0 changes first
			Node second = add(net, new UtilityNode(), "V", 0);
			net.addEdge(new Edge(decisions[1], second));
			((UtilityNode) second).getProbabilityFunction().setValues(new float[] { 10, 40 });
			Node chance = null;
			if (below) {
				chance = add(net, new ProbabilisticNode(), "Z0", 2);
				net.addEdge(new Edge(decisions[3], chance));
				((ProbabilisticNode) chance).getProbabilityFunction().setValues(new float[] { .9f, .1f, .2f, .8f });
			}
			((TreeVariable) decisions[2]).addFinding(0);

			BestPlan plan = BestPlan.of(net);
			assertEquals(Arrays.asList("s1"), plan.getEntry(decisions[0]).getBest());
			assertArrayEquals(new double[] { 70, 80 }, plan.getEntry(decisions[0]).getValues(), 1e-4);
			assertEquals(Arrays.asList("s1"), plan.getEntry(decisions[1]).getBest());
			assertNull(plan.getEntry(decisions[2]));
			// only the next decision is filled in, so what comes later waits
			for (Node later : below ? new Node[] { decisions[3], chance } : new Node[] { decisions[3] }) {
				assertEquals(later.getName(), Status.DECIDE_FIRST, plan.getEntry(later).getStatus());
				assertEquals("D0", plan.getEntry(later).getDecision());
			}

			((TreeVariable) decisions[0]).addFinding(1); // now D3 is the next one after D1
			plan = BestPlan.of(net);
			assertEquals(Status.EXPECTED_UTILITIES, plan.getEntry(decisions[3]).getStatus());
			assertEquals(Arrays.asList("s0"), plan.getEntry(decisions[3]).getBest());
			assertArrayEquals(new double[] { 80, 60 }, plan.getEntry(decisions[3]).getValues(), 1e-4);
			if (below) {
				assertEquals(Status.PROBABILITIES, plan.getEntry(chance).getStatus());
				assertArrayEquals(new double[] { .9, .1 }, plan.getEntry(chance).getValues(), 1e-6);
			}
		}
	}

	/** Four decisions, any of them made, with more arrows between them and nodes below them that nobody sees. */
	@Test
	public void anyDecisionsMadeGiveTheDirectSum() throws Exception {
		int behind = 0; // plans with an open decision that the first one reaches only through one that is made
		for (int seed = 0; seed < 150; seed++) {
			Random random = new Random(seed);
			ProbabilisticNetwork net = randomNetworkOfFour(random);
			int made = 1 + random.nextInt(14); // not none and not all of the four
			List<Node> open = new ArrayList<Node>();
			for (int i = 0; i < 4; i++) {
				Node decision = net.getNode("D" + i);
				if ((made >> i & 1) != 0) {
					((TreeVariable) decision).addFinding(random.nextInt(decision.getStatesSize()));
				} else {
					open.add(decision);
				}
			}
			BestPlan plan = checkAgainstDirectSum("seed " + seed, net);
			for (Node decision : open) {
				String where = "seed " + seed + ", " + decision;
				Entry entry = plan.getEntry(decision);
				assertTrue(where + " is open, but not in the plan", entry != null);
				assertFalse(where, entry.getStatus() == Status.PROBABILITIES);
				for (INode child : decision.getChildNodes()) {
					if (child instanceof ProbabilisticNode) {
						assertTrue(where + ": " + child + " is not in the plan", plan.getEntry((Node) child) != null);
					}
				}
				behind += decision == open.get(0) || reaches(open.get(0), decision) ? 0 : 1;
			}
		}
		assertTrue("only " + behind + " plans had a decision behind one that is made", behind > 20);
	}

	/** @return true if arrows lead from one node to the other, but not through a decision that is made */
	private static boolean reaches(INode from, Node to) {
		for (INode child : from.getChildNodes()) {
			if (child == to || !(child instanceof DecisionNode && ((DecisionNode) child).isMade()) && reaches(child, to)) {
				return true;
			}
		}
		return false;
	}

	@Test
	public void decisionsWithoutAnOrderAreRefused() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("no order");
		add(net, new DecisionNode(), "A", 2);
		add(net, new DecisionNode(), "B", 2);
		assertEquals("their order makes no difference (#4120)", "A", BestPlan.of(net).getFirstOpenDecision());
		// A sees X and B doesn't, and a utility joins them
		add(net, new ProbabilisticNode(), "X", 2);
		net.addEdge(new Edge(net.getNode("X"), net.getNode("A")));
		Node utility = add(net, new UtilityNode(), "U", 0);
		net.addEdge(new Edge(net.getNode("A"), utility));
		net.addEdge(new Edge(net.getNode("B"), utility));
		try {
			BestPlan.of(net);
			fail("two decisions without an order");
		} catch (IllegalStateException expected) {
			assertFalse(String.valueOf(expected.getMessage()).isEmpty());
		}
	}

	/** The user's compiled network keeps its evidence, its numbers, its nodes and its arcs. */
	@Test
	public void theNetworkIsOnlyRead() throws Exception {
		ProbabilisticNetwork net = oilWildcatter();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((TreeVariable) net.getNode("Test")).addFinding(0);
		algorithm.propagate();
		String before = describe(net);
		BestPlan.of(net);
		assertEquals(before, describe(net));
	}

	private static String describe(ProbabilisticNetwork net) {
		StringBuilder text = new StringBuilder();
		for (Node node : net.getNodes()) {
			text.append(node.getName()).append(node.getParents()).append(node.getChildren()).append(node.getAdjacents());
			if (node instanceof TreeVariable) {
				text.append(((TreeVariable) node).getEvidence());
				for (int i = 0; i < node.getStatesSize(); i++) {
					text.append(' ').append(((TreeVariable) node).getMarginalAt(i));
				}
			}
			text.append('\n');
		}
		return text.append(net.getEdges()).toString();
	}

	// ---- the direct sum ----

	/** Checks every number of the plan, and returns the plan. */
	private static BestPlan checkAgainstDirectSum(String message, ProbabilisticNetwork net) {
		BestPlan plan = BestPlan.of(net);
		for (Entry entry : plan.getEntries()) {
			String where = message + ", " + entry.getNode() + " " + entry.getStatus();
			Map<Node, Integer> assumed = new HashMap<Node, Integer>();
			for (Map.Entry<String, String> choice : entry.getAssumedChoices().entrySet()) {
				assumed.put(net.getNode(choice.getKey()), state(net.getNode(choice.getKey()), choice.getValue()));
			}
			if (entry.getStatus() == Status.EXPECTED_UTILITIES) {
				assertArrayEquals(where, utilities(net, entry.getNode(), assumed), entry.getValues(), UTILITY_DELTA);
				assertBest(where, entry.getNode(), entry.getValues(), entry.getBest());
			} else if (entry.getStatus() == Status.BEST_FOR_EACH_RESULT) {
				double total = 0;
				for (Result result : entry.getResults()) {
					Map<Node, Integer> given = new HashMap<Node, Integer>(assumed);
					for (Map.Entry<String, String> seen : result.getGiven().entrySet()) {
						given.put(net.getNode(seen.getKey()), state(net.getNode(seen.getKey()), seen.getValue()));
					}
					double expected = probability(net, given) / probability(net, assumed);
					assertTrue(where + " lists an impossible result", expected > 0);
					assertEquals(where, expected, result.getProbability(), PROBABILITY_DELTA);
					assertArrayEquals(where, utilities(net, entry.getNode(), given), result.getExpectedUtilities(),
							UTILITY_DELTA);
					assertBest(where, entry.getNode(), result.getExpectedUtilities(), result.getBest());
					total += expected;
				}
				assertEquals(where + ": a result is missing", 1, total, 1e-6);
			} else if (entry.getStatus() == Status.PROBABILITIES) {
				double[] expected = new double[entry.getNode().getStatesSize()];
				// with a decision made for each result: the sum over the results that the decision's entry lists
				List<Map<Node, Integer>> cases = new ArrayList<Map<Node, Integer>>();
				if (entry.getDecision() == null) {
					cases.add(assumed);
				} else {
					Node decision = net.getNode(entry.getDecision());
					assertEquals(where, Status.BEST_FOR_EACH_RESULT, plan.getEntry(decision).getStatus());
					for (Result result : plan.getEntry(decision).getResults()) {
						Map<Node, Integer> given = new HashMap<Node, Integer>(assumed);
						for (Map.Entry<String, String> seen : result.getGiven().entrySet()) {
							given.put(net.getNode(seen.getKey()), state(net.getNode(seen.getKey()), seen.getValue()));
						}
						given.put(decision, state(decision, result.getBest().get(0)));
						cases.add(given);
					}
				}
				for (Map<Node, Integer> given : cases) {
					for (int i = 0; i < expected.length; i++) {
						Integer seen = given.get(entry.getNode());
						if (seen == null || seen == i) {
							Map<Node, Integer> more = new HashMap<Node, Integer>(given);
							more.put(entry.getNode(), i);
							expected[i] += probability(net, more) / probability(net, assumed);
						}
					}
				}
				assertArrayEquals(where, expected, entry.getValues(), PROBABILITY_DELTA);
			}
		}
		return plan;
	}

	private static void assertBest(String where, Node node, double[] utilities, List<String> best) {
		int highest = 0;
		for (int i = 1; i < utilities.length; i++) {
			highest = utilities[i] > utilities[highest] ? i : highest;
		}
		assertTrue(where, best.contains(node.getStateAt(highest)));
	}

	private static int state(Node node, String name) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(name)) {
				return i;
			}
		}
		throw new AssertionError(node + " has no state " + name);
	}

	/** The expected utility of each option of a decision, given what is known, with the best choices after it. */
	private static double[] utilities(ProbabilisticNetwork net, Node decision, Map<Node, Integer> given) {
		double[] ret = new double[decision.getStatesSize()];
		for (int i = 0; i < ret.length; i++) {
			Map<Node, Integer> more = new HashMap<Node, Integer>(given);
			more.put(decision, i);
			ret[i] = value(net, order(net), 0, more) / probability(net, given);
		}
		return ret;
	}

	/** D0, O1, D1, O2, D2, O3, D3, and then everything that is never seen: the order in which things are known. */
	private static List<Node> order(ProbabilisticNetwork net) {
		List<Node> ret = new ArrayList<Node>();
		for (int i = 0; i < 4; i++) {
			for (String name : new String[] { "O" + i, "D" + i }) {
				if (net.getNode(name) != null) {
					ret.add(net.getNode(name));
				}
			}
		}
		for (String name : new String[] { "H", "Z0", "Z1" }) {
			if (net.getNode(name) != null) {
				ret.add(net.getNode(name));
			}
		}
		return ret;
	}

	/** Sum over the chance nodes and maximum over the decisions of probability times utility, last node first. */
	private static double value(ProbabilisticNetwork net, List<Node> order, int index, Map<Node, Integer> states) {
		if (index == order.size()) {
			double utility = 0;
			for (Node node : net.getNodes()) {
				if (node instanceof UtilityNode) {
					utility += cell(((UtilityNode) node).getProbabilityFunction(), states);
				}
			}
			return joint(net, states) * utility;
		}
		Node node = order.get(index);
		if (states.containsKey(node)) {
			return value(net, order, index + 1, states);
		}
		boolean decision = node instanceof DecisionNode;
		double ret = decision ? Double.NEGATIVE_INFINITY : 0;
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (isAllowed(node, i)) {
				states.put(node, i);
				double value = value(net, order, index + 1, states);
				ret = decision ? Math.max(ret, value) : ret + value;
				states.remove(node);
			}
		}
		return ret;
	}

	/** The probability of these states and the findings; a decision that is not given has no influence on it. */
	private static double probability(ProbabilisticNetwork net, Map<Node, Integer> given) {
		return probability(net, order(net), 0, new HashMap<Node, Integer>(given));
	}

	private static double probability(ProbabilisticNetwork net, List<Node> order, int index, Map<Node, Integer> states) {
		if (index == order.size()) {
			return joint(net, states);
		}
		Node node = order.get(index);
		if (states.containsKey(node)) {
			return isAllowed(node, states.get(node)) ? probability(net, order, index + 1, states) : 0;
		}
		double ret = 0;
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (isAllowed(node, i)) {
				states.put(node, i);
				ret += probability(net, order, index + 1, states);
				states.remove(node);
				if (node instanceof DecisionNode) {
					break; // the same for every option
				}
			}
		}
		return ret;
	}

	private static double joint(ProbabilisticNetwork net, Map<Node, Integer> states) {
		double ret = 1;
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				ret *= cell(((ProbabilisticNode) node).getProbabilityFunction(), states);
				float[] likelihood = ((TreeVariable) node).getVectorFinding();
				ret *= likelihood == null ? 1 : likelihood[states.get(node)];
			}
		}
		return ret;
	}

	/** False if the user's finding excludes this state. */
	private static boolean isAllowed(Node node, int state) {
		TreeVariable variable = (TreeVariable) node;
		if (!variable.hasEvidence() || variable.getVectorFinding() != null) {
			return true;
		}
		boolean not = node instanceof ProbabilisticNode && variable.getMarginalAt(variable.getEvidence()) == 0;
		return not != (variable.getEvidence() == state);
	}

	private static double cell(PotentialTable table, Map<Node, Integer> states) {
		int[] coordinates = new int[table.getVariablesSize()];
		for (int i = 0; i < coordinates.length; i++) {
			INode variable = table.getVariableAt(i);
			coordinates[i] = variable instanceof UtilityNode ? 0 : states.get(variable);
		}
		return table.getValue(coordinates);
	}

	// ---- networks ----

	private static ProbabilisticNetwork oilWildcatter() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/oil-wildcatter.net"));
	}

	/**
	 * H is never seen. Each decision D1, D2 follows the one before it and sees O1, O2, which depends on H and on the
	 * decision before. One or two utilities depend on H and a decision.
	 */
	private static ProbabilisticNetwork randomNetwork(Random random, int decisions) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("random");
		Node hidden = add(net, new ProbabilisticNode(), "H", 3);
		List<Node> made = new ArrayList<Node>();
		for (int i = 0; i < decisions; i++) {
			Node decision = add(net, new DecisionNode(), "D" + i, 2 + random.nextInt(2));
			if (i > 0) {
				Node seen = add(net, new ProbabilisticNode(), "O" + i, 2 + random.nextInt(2));
				net.addEdge(new Edge(hidden, seen));
				net.addEdge(new Edge(made.get(i - 1), seen));
				net.addEdge(new Edge(made.get(i - 1), decision));
				net.addEdge(new Edge(seen, decision));
			}
			made.add(decision);
		}
		for (int i = 0; i < decisions; i++) {
			Node utility = add(net, new UtilityNode(), "U" + i, 0);
			net.addEdge(new Edge(made.get(i), utility));
			net.addEdge(new Edge(hidden, utility));
		}
		fillTables(net, random);
		return net;
	}

	/**
	 * D0 to D3. Some follow the one before directly and some see a node that depends on it; some have an arrow from an earlier
	 * decision. Z0 and Z1 are below a decision and are never seen.
	 */
	private static ProbabilisticNetwork randomNetworkOfFour(Random random) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("random, four decisions");
		Node hidden = add(net, new ProbabilisticNode(), "H", 2);
		Node[] made = new Node[4];
		for (int i = 0; i < made.length; i++) {
			made[i] = add(net, new DecisionNode(), "D" + i, 2);
			if (i > 0) {
				net.addEdge(new Edge(made[i - 1], made[i]));
				if (random.nextBoolean()) {
					Node seen = add(net, new ProbabilisticNode(), "O" + i, 2);
					net.addEdge(new Edge(hidden, seen));
					net.addEdge(new Edge(made[random.nextInt(i)], seen));
					net.addEdge(new Edge(seen, made[i]));
				}
			}
			if (i > 1 && random.nextInt(3) == 0) {
				net.addEdge(new Edge(made[random.nextInt(i - 1)], made[i]));
			}
		}
		for (int i = 0; i < 2; i++) {
			Node below = add(net, new ProbabilisticNode(), "Z" + i, 2);
			net.addEdge(new Edge(made[random.nextInt(4)], below));
			net.addEdge(new Edge(hidden, below));
		}
		for (int i = 0; i < 3; i++) {
			Node utility = add(net, new UtilityNode(), "U" + i, 0);
			int one = random.nextInt(4);
			net.addEdge(new Edge(made[one], utility));
			net.addEdge(new Edge(made[(one + 1 + random.nextInt(3)) % 4], utility));
			net.addEdge(new Edge(i == 0 ? net.getNode("Z0") : hidden, utility));
		}
		fillTables(net, random);
		return net;
	}

	private static void fillTables(ProbabilisticNetwork net, Random random) {
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				int size = node.getStatesSize();
				boolean impossible = !"H".equals(node.getName()) && random.nextInt(4) == 0; // state 0 never happens
				for (int row = 0; row < table.tableSize(); row += size) {
					float[] weights = new float[size];
					float sum = 0;
					for (int i = 0; i < size; i++) {
						weights[i] = impossible && i == 0 ? 0 : 0.05f + random.nextFloat();
						sum += weights[i];
					}
					for (int i = 0; i < size; i++) {
						table.setValue(row + i, weights[i] / sum);
					}
				}
			} else if (node instanceof UtilityNode) {
				PotentialTable table = ((UtilityNode) node).getProbabilityFunction();
				for (int i = 0; i < table.tableSize(); i++) {
					table.setValue(i, random.nextFloat() * 200 - 100);
				}
			}
		}
	}

	private static Node add(ProbabilisticNetwork net, Node node, String name, int states) {
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		PotentialTable table = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getProbabilityFunction()
				: node instanceof UtilityNode ? ((UtilityNode) node).getProbabilityFunction() : null;
		if (table != null && table.getVariablesSize() == 0) {
			table.addVariable(node);
		}
		net.addNode(node);
		return node;
	}
}
